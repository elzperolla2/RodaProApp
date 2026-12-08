# Validação no BlueStacks — financeiro e desempenho (307 / 2.9.21)

Data: 2026-12-08

Ambiente: BlueStacks 5, Android 9 (SDK 28), 720x1280 @ 240 dpi, ADB em `127.0.0.1:5555`.
APK debug **307 / 2.9.21** instalado por cima da instalação 263 (`adb install -r`, mesma
assinatura debug) — dados locais preservados antes do teste.

## Método

- Cópia do banco do painel com `VACUUM INTO` em `tmp-validation/painel-copy/rodapro.db`;
  `painel/data/rodapro.db` **não foi alterado**.
- Na cópia: senha de teste para `elzperolla`, device do BlueStacks
  (`HWID = SHA-256(ANDROID_ID ac8b8d460b4ccc24)`) e licença de teste `RA-RN696`.
- Snapshot editado apenas na cópia para reproduzir o cenário do bug: jornada 4 ativa há 28 min,
  corridas 232 e 237 dentro do turno, sem pausas.
- Segunda instância do painel em `:3200` com `RODAPRO_DATA_DIR` apontando para a cópia e túnel
  Cloudflare próprio; app configurado para esse túnel e `pm clear` para forçar o restore.
- Login sem chave + validação da licença; `GET /api/v1/backup` restaurou o snapshot completo
  (139 corridas) no banco local do app.

## Resultado financeiro

- Home, visão do turno aberto: bruto **R$ 22,04**, líquido real **+R$ 8,91**, 35 min,
  2 corridas, 16,4 km. Antes da correção o mesmo cenário exibia cerca de **−R$ 10,25**, porque o
  custo fixo do dia inteiro (R$ 26,15) era debitado no primeiro minuto.
- Aba Custos, janela do dia-calendário (4 corridas): lucro real **R$ 34,06**, custos totais
  **R$ 14,47**, margem **70,2%**, gastos extras R$ 0,00.
- Rateio visível: 35 min de 8 h ≈ **R$ 1,91** de custo fixo, em vez de R$ 26,15.

Evidências: `home-liquido-positivo.png` e `custos-hoje.png`.

## Desempenho

- Cold start (`am start -W`): `TotalTime` **1.923 ms**.
- Navegação Home → Métricas → Corridas → Financeiro → Home sob `dumpsys gfxinfo`:
  - 2.876 frames; p50 **5 ms**, p90 **6 ms**, p95 **8 ms**, p99 **38 ms**;
  - missed vsync 67, slow UI thread 104, slow bitmap uploads 2, slow draw commands 38.
- O percentual de “janky frames” (91,27%) e o `high input latency` (2.715) são artefatos do
  vsync do BlueStacks: quase todo frame é marcado, o que contradiz p50/p90 de 5–6 ms. Não usar
  esse percentual como métrica de aparelho.
- App em segundo plano com Chrome em foco: **0,0% de CPU** na segunda amostra do `top`
  (PID 7472). Não há sinal de o app starving outros apps.
- PSS total **163 MB** (Native 35 MB, Java 30 MB); crash buffer vazio e nenhum arquivo em
  `/data/anr`.

## Acessibilidade

- `settings put secure enabled_accessibility_services ...` foi aceito e o serviço apareceu por
  alguns instantes no `dumpsys accessibility`.
- Minutos depois o BlueStacks reverteu o estado: `enabled_accessibility_services=[]` e
  `accessibility_enabled=0`. Confirma a limitação conhecida do emulador: não é possível manter
  um serviço de acessibilidade de terceiros ativo, então parser, overlay e robô de aceite não
  foram validados nele.
- Validação do leitor continua pendente em aparelho físico.

## Limitações

- Google Maps não está instalado no BlueStacks; a troca de app foi testada com o Chrome.
- Sem root e com `run-as` bloqueado, não é possível injetar dados direto no Room; o cenário veio
  do snapshot restaurado pelo servidor.
- A cópia do banco, o túnel e a segunda instância do painel eram descartáveis e foram removidos
  ao fim da validação.
