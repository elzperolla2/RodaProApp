# Overlay e resposta sobre desinstalação — APK 280 / 2.8.29

## Overlay: leitura de ofertas

Ajustes desta rodada:

- throttle por plataforma reduzido de **900 ms para 300 ms**; isso evita
  descartar uma oferta nova que chega logo depois de outra;
- o retry de leitura passou de uma para **duas releituras** (300 ms e 600 ms)
  quando o card ainda está montando ou o gate rejeita por dados incompletos;
- o dedupe por assinatura continua valendo por 60 s, então a mesma oferta não é
  registrada duas vezes;
- screenshot/JPEG/Base64 continuam fora da main thread e depois do card;
- baseline de 200 corridas não é mais consultado por oferta.

Se uma plataforma específica continuar sem leitura, os motivos prováveis são:

- texto do card exposto como imagem/canvas (acessibilidade não entrega texto);
- plataforma não habilitada no catálogo do motorista;
- filtro “só corridas boas” ligado (ofertas abaixo de BOA não mostram card);
- gate/bloqueio registrado na aba **Log** do Robô (`BLOQUEADA_GATE`,
  `OFERTA_FILTRADA`, `CARD_FALHOU`).

## Desinstalar e reinstalar

Com a 279/280, o app guarda no servidor:

- perfil do veículo;
- configurações de custos, avaliação e robô;
- jornadas;
- corridas REGISTRADAS;
- abastecimentos;
- despesas;
- bairros.

Ofertas TOCADAS **não** voltam para o histórico local: elas permanecem no painel
como base de aprendizado.

Para desinstalar com segurança:

1. esteja online;
2. abra o app e espere o ciclo de backup (ou registre uma corrida, que dispara
   backup imediato);
3. confira o feedback de sincronização;
4. só então desinstale.

Se a conta nunca teve snapshot, o servidor monta uma recuperação a partir das
tabelas do painel (corridas REGISTRADAS, jornadas e abastecimentos). Essa
recuperação não inclui configurações/perfil/despesas — para esses, é necessário
que o snapshot tenha sido enviado.

A restauração não devolve o estado exato de navegação/serviço: o app volta com
os dados, mas auto-aceite nasce desligado e GPS/overlay precisam ser reabertos
pelo motorista.

## Testes

- **92 testes JVM, 0 falhas**.
- `lint`, `assembleDebug` e `assembleRelease`: passaram.
- Restauração após reinstalação testada: R$ 42,72 / 2 corridas.
- Recuperação sem snapshot testada: mesmo resultado, direto das tabelas do
  painel.

## Release

- **280 / 2.8.29**
- `RodaNorte-280.apk` — 19.017.918 bytes
- SHA-256: `f3f514dbedf92215191b5f0e4f260e1a9edd1bd7125d821a48e526a6ad2de014`
- Publicada no painel em 07/12/2026.

## Limitação real do RápidoCar

Nos prints do RápidoCar o card da plataforma expõe apenas
`3,2 km (6 min)` para o embarque, sem o texto da rua. O app não inventa esse
dado. Agora ele:

- não mostra mais a distância como se fosse endereço;
- mostra o endereço quando a plataforma entrega (Uber/Urbano nos prints);
- mostra “Embarque a X km • endereço não exibido pela plataforma” quando não
  entrega;
- usa o endereço do embarque no ícone do Maps e no waypoint da rota quando ele
  existe.

Para extrair a rua do RápidoCar seria necessário OCR da imagem do card, uma
feature separada que ainda não foi implementada.
