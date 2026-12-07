# Ajuste do consultor financeiro — APK 279 / 2.8.28

## Pesos oficiais aplicados

| Indicador | Peso |
|---|---:|
| Rentabilidade por km | 25 |
| Ganho líquido por hora | 20 |
| Lucro líquido da corrida | 20 |
| Distância de embarque | 15 |
| Tempo total | 10 |
| Margem de lucro | 10 |

Nota 0–100: 0–24 PÉSSIMA, 25–47 RUIM, 48–66 MÉDIA, 67–81 BOA,
82–91 EXCELENTE, 92–100 EXTRAORDINÁRIA.

## Por que a oferta do print apareceu como MÉDIA com nota 78

A oferta tinha:

- R$ 21,17;
- embarque 3,2 km;
- viagem 6,1 km;
- total 9,3 km;
- 17 min;
- R$ 2,28/km;
- R$ 49,44/h líquido;
- nota 78/100.

A nota 78, isoladamente, cai na faixa BOA (67–81). Porém o embarque de
**3,2 km passou do limite de 3,0 km**, e a trava de segurança rebaixa a
categoria para **MÉDIA**. O motivo exibido é exatamente “MÉDIA: embarque
distante”. Isso é o novo motor funcionando, não o antigo.

A partir de 279 a pílula mostra **“MÉDIA • ATENÇÃO”**, deixando claro que a
categoria é uma das seis e que houve atenção/limite aplicado.

## Correções desta rodada

- Pesos alterados para 25/20/20/15/10/10.
- Categoria deixa de usar “ATENÇÃO” como se fosse o nome da faixa.
- Embarque na tela de Corridas:
  - mostra o **endereço** quando a plataforma fornece;
  - adiciona **ícone do Maps** na frente do endereço, clicável;
  - quando não há endereço, mostra bairro ou “Embarque a X km • endereço não
    exibido pela plataforma”.
- Parser ignora `Embarque: 3,2 km (6 min)` como se fosse endereço e tenta o
  endereço ancorado na linha.
- Botão Rota usa embarque como origem A e desembarque como destino B.
- Ofertas tocadas só são limpas após encerrar turno + confirmar pacote e
  snapshot.
- Backup imediato após corrida registrada e ao sair do app.
- Servidor recupera contas antigas sem snapshot a partir de `rides`
  REGISTRADAS, `journeys` e `fuelings`.

## Testes

- **92 testes JVM, 0 falhas**.
- `lint`, `assembleDebug` e `assembleRelease` passaram.
- Painel: 15 testes, `tsc` e build passaram.
- Restauração testada após reinstalação: R$ 42,72 / 2 corridas.
- Recuperação sem snapshot testada: mesmo resultado, direto das tabelas do
  painel.

## Release

- **279 / 2.8.28**
- `RodaNorte-279.apk` — 19.017.918 bytes
- SHA-256: `44d930d61a07f7575696a9b3f4a736d0bbb7818b87a378a2d0405105c2469367`
- Publicada no painel em 07/12/2026.
