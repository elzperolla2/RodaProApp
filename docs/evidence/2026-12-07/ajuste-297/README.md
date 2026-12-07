# Hora calculada igual entre as plataformas + histórico não é oferta — APK 297 / 2.9.11

Pedido do motorista: verificar se a **Urbano Norte** calcula o R$/h diferente das
outras plataformas.

## O que a comparação mostrou

Analisando as capturas reais do aparelho (print + valores gravados), a Urbano
Norte **não estava errada**: é uma das que mostram o tempo das **duas pernas**
(embarque + viagem). La Move e Urban66 mostram só o tempo da viagem (ou nenhum),
e o app tratava esse tempo como se já fosse o total. Resultado: o R$/h dessas
plataformas saía inflado e a comparação ficava injusta.

| Plataforma | Oferta real | Tempo lido | Antes (R$/h) | Agora (R$/h) |
|---|---|---|---|---|
| Urbano Norte | R$ 15,97 • 10,42 km | 5 min + 16 min = 21 | 45,6 | **45,6** |
| RápidoCar | R$ 11,79 • 8,5 km | 9 min + 5 min = 15 | 47,2 | **47,2** |
| La Move | R$ 11,67 • 4,58 km | 6 min (só viagem) | 116,7 | **77,8** (6 + 3 do embarque) |
| Urban66 | R$ 15,80 • 8,6 km | 12 min (só viagem) | 79,0 | **52,7** (12 + 6 do embarque) |

Velocidade média implícita (km ÷ tempo): Urbano ~27 km/h (realista), RápidoCar
~34 km/h, La Move ~68 km/h e Urban66 ~48 km/h — as duas últimas denunciavam o
tempo faltando.

Prints usados: `docs/evidence/2026-12-07/analise-urbano/`.

## O que mudou

1. **Tempo total normalizado.** Quando o card mostra **um único tempo**, ele é
   tratado como o da viagem e o embarque entra estimado a 30 km/h (marcado como
   estimado). Cards com as duas pernas (Urbano Norte, RápidoCar) continuam sem
   soma extra.
2. **R$/h e R$/km brutos no card.** O R$/h agora é `valor ÷ tempo total`, igual
   ao R$/km e à conta que o motorista faz na plataforma. O campo **Lucro**
   continua líquido (combustível, desgaste, custo fixo) e é o que define nota,
   travas e filtros do robô.
3. **Tela de histórico/ganhos não é oferta.** "Histórico de ganhos", "Seus
   ganhos neste dia", "Tempo online", "Horas trabalhadas" etc. passam a ser
   bloqueados como tela inicial/carteira. Antes, a tela de ganhos da Urbano Norte
   foi lida como oferta (R$ 21,00 / 37 min), gerando um R$/h sem sentido.

## O que continua igual

- Fórmula da nota, travas de segurança, filtros do robô e regras financeiras:
  continuam usando os valores **líquidos**.
- Auto-aceite, Hard-Lock, `applicationId`, assinatura e R8 intactos.
- Pausa/retomada do GPS (correção da 296) preservada.

## Verificação

- `gradlew.bat test` — **106 testes JVM, 0 falhas** (novos: histórico não é
  oferta; tempo só de viagem recebe o embarque; Urbano não soma duas vezes).
- `lint`, `assembleDebug` e `assembleRelease` (R8) — BUILD SUCCESSFUL.
- APK: **5.374.952 bytes**.
- SHA-256: `68bb12c8da5e47c4c221b7ba2616659dd4b23ed1e9d2512810b572d2c9d5442d`.
- Assinatura: `629893e23eddeba08a137321cbb7422852a1885b12e9e42b645714c34ca143a9`.
- Publicado no painel como versão 297 e conferido em `/api/v1/app/latest.apk`.

## Pendência

Confirmar no aparelho: a mesma oferta da Urbano Norte deve mostrar o mesmo R$/h
de antes (ela já estava certa) e La Move/Urban66 devem cair para um valor
comparável; a tela de histórico de ganhos não deve mais gerar card.
