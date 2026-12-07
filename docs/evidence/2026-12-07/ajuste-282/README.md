# Ícone do Maps no destino — APK 282 / 2.8.31

## Mudança

O ícone do mapa deixou de existir só no embarque. Agora o card de Corridas
mostra o ícone na frente dos **dois** endereços:

| Linha | Ícone | Ação |
|---|---|---|
| Embarque | mapa verde | abre o ponto de embarque no Maps |
| Destino | mapa verde | abre o ponto de desembarque no Maps |

- Ícone com 18 dp, alinhado ao texto, `contentDescription` "Abrir embarque no
  Maps" / "Abrir destino no Maps".
- O ícone só aparece quando existe endereço real. Distância (`2,4 km (4 min)`)
  não gera ícone nem é usada como consulta.

## Destino sem endereço

Antes, quando a plataforma não mandava o destino, o card repetia o endereço do
embarque como se fosse destino. Agora:

1. usa `destinationNeighborhood` → `Bairro X`;
2. senão, mostra `Destino não exibido pela plataforma`.

## Botão Rota

- Com embarque e destino: localização atual → embarque (waypoint) → destino.
- Com apenas embarque: navega direto até o embarque.
- Sem nenhum dos dois: botão não abre nada (não gera URL inválida).

## Verificação

- **93 testes JVM, 0 falhas**.
- `lint`, `assembleDebug` e `assembleRelease`: passaram.

## Release

- **282 / 2.8.31**
- `RodaNorte-282.apk` — 19.017.918 bytes
- SHA-256: `f41aa89b09837c20e6a926c18a7025ce403624bbd93822b375a4b0fb30905d0d`
- Publicada no painel em 07/12/2026.
