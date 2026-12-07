# Correções da mega atualização — APK 278 / 2.8.27

## Corrigido

1. **Rota com embarque A e desembarque B**
   - `openFullRoute` usava o embarque como `waypoints`, o que fazia o Maps
     traçar rota da localização atual → embarque → destino.
   - Agora usa `origin=embarque` e `destination=desembarque`, no mesmo mapa.

2. **Ofertas tocadas apagadas sozinhas**
   - A limpeza era chamada em todo ciclo de sincronização.
   - Agora só acontece quando o motorista encerra um turno E o pacote do turno
     e o snapshot foram confirmados no servidor. Ofertas pendentes nunca são
     apagadas.

3. **Endereço de embarque em branco**
   - O parser passou a aceitar nomes de lugar ancorados por distância/tempo
     (praça, shopping, condomínio) além de ruas.
   - A tela de Corridas mostra o bairro de embarque ou “Embarque a X km •
     endereço não exibido pela plataforma” quando o card não traz o endereço.

4. **Classificação contraditória**
   - Ganho por hora abaixo do mínimo agora rebaixa a nota para MÉDIA. Uma
     oferta EXCELENTE não aparece mais com o motivo “ganho por hora abaixo do
     mínimo”.

5. **Backup e restauração**
   - Backup imediato após corrida registrada/aceita e ao sair do app.
   - Snapshot vazio não sobrescreve backup bom.
   - Se a conta antiga ainda não tem snapshot, o servidor monta um snapshot de
     recuperação a partir das tabelas canônicas (`rides` REGISTRADAS,
     `journeys`, `fuelings`) — ofertas TOCADAS não voltam, ficam na base de
     aprendizado.
   - Restauração testada de ponta a ponta:
     - corrida registrada gerou snapshot de 4.096 bytes (`accepted_ride`);
     - app desinstalado e instalado novamente;
     - login com `teste.emulador` / `Teste1234`;
     - dados restaurados: **R$ 42,72 e 2 corridas** na Home;
     - segundo teste com snapshot apagado: o servidor gerou recuperação das
       tabelas canônicas e o app voltou com **R$ 42,72 e 2 corridas**.

## Testes

- Android: **92 testes JVM, 0 falhas** (novo teste da resposta de backup).
- `lint`, `assembleDebug` e `assembleRelease`: passaram.
- Painel: 15 testes, `tsc` e build passaram.
- Emulador: restauração após reinstalação confirmada.

## Release

- **278 / 2.8.27**
- `RodaNorte-278.apk` — 19.017.918 bytes
- SHA-256: `c675dffcd639fbf4a12e6b2dccb86cb43c827c3927c6a3c647a3ab2d94a82b27`
- Publicada no painel em 07/12/2026.

## Pendências mantidas

- `clientId` UUID por registro para eliminar colisão de `localId` após
  reinstalação sem backup.
- Fechamento diário separado do turno.
- Outbox com múltiplos turnos offline.
- WorkManager para sincronizar com o app fechado.
- RLS/Postgres e banco de aprendizado separado no painel.
