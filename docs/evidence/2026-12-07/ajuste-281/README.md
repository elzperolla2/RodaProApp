# Endereço de embarque do RápidoCar — APK 281 / 2.8.30

## O que estava errado

O card do RápidoCar expõe a rota em pares: primeiro a distância, depois o
endereço.

```
2,4 km (4 min)
R. Uruguaí, 1642 - Mario Andreazza, Ji-Paraná - RO, 76913-078, Brasil
2,5 km (5 min)
Rua Camaçari - Jorge Teixeira de Oliveira, Ji-Paraná - RO
```

O parser tratava `2,4 km (4 min)` como candidato a endereço porque a linha tem
vírgula decimal e mais de 10 caracteres. Resultado: o embarque virava
`2,4 km (4 min)` e o ícone do Maps apontava para lugar nenhum.

## Correção

- `isLikelyStreetAddress` passou a descartar qualquer texto que seja só
  distância (`2,4 km (4 min)`, `800 m`, `(667m)`).
- `isDistanceOnly` centraliza essa checagem e é usada também em `extractRoute`.
- O embarque e o destino agora saem dos dois endereços reais do card.
- O mesmo vale quando o aparelho entrega distância e endereço no mesmo nó,
  separados por quebra de linha.

## Testes adicionados

- `rapidocar card with two addresses keeps pickup and destination`
  - nós separados (um texto por nó);
  - nós combinados (`2,4 km (4 min)\nR. Uruguaí...`);
  - valida `originText` com `Uruguaí` e `destinationText` com `Camaçari`.

## Tela de Corridas

- Embarque mostra o **endereço** com o **ícone do Maps na frente**, clicável.
- Se a plataforma não entregar endereço, mostra
  `Embarque a X km • endereço não exibido pela plataforma` — nunca finge que a
  distância é uma rua.
- Botão **Rota**: origem = localização atual do motorista, waypoint = embarque,
  destino = desembarque.

## Overlay

- Throttle por plataforma: 300 ms (era 900 ms).
- Até duas releituras (300 ms e 600 ms) quando o card ainda está montando.
- Dedupe por assinatura mantido em 60 s.

## Verificação

- **93 testes JVM, 0 falhas**.
- `lint`, `assembleDebug` e `assembleRelease`: passaram.
- APK servido por `/api/v1/app/latest.apk` confere em tamanho e SHA-256.

## Release

- **281 / 2.8.30**
- `RodaNorte-281.apk` — 19.017.918 bytes
- SHA-256: `980e37c268b147a9d7011c7a331fd8080db237de9d5cf4e10c88f5f479f02e38`
- Publicada no painel em 07/12/2026.
