# OTA do DEV com paridade da versão final (458)

Pedido de Eliezer (27/12/2026): a atualização tem que chegar no aplicativo
DEV igual chega na final, aparecendo em Atualizações, sempre via OTA —
sem link de download manual.

## Causas encontradas no código

1. `MainActivity.onStart` retornava cedo sem permissão de sobreposição,
   antes da checagem de atualização: sem overlay, abrir o app não checava.
2. O comentário "re-verifica ao voltar ao foreground" em `RodaNorteApp`
   era só uma segunda checagem na abertura; não havia observador de
   foreground. Com o app aberto, só a checagem de 15 min.
3. O card de Atualizações (grupo 7) checava só ao entrar na tela;
   `ON_RESUME` só relia a permissão de instalação.
4. A notificação tinha dedupe permanente por versão: avisou uma vez,
   nunca mais — mesmo dispensada ou com permissão concedida depois.
5. Sem aviso dentro do app: se a notificação não aparecesse, nada em
   Ajustes indicava versão nova.
6. Fallback de download era `/api/v1/app/latest.apk` (produção) mesmo
   no DEV, se `downloadUrl` viesse vazio.
7. Endereço do servidor velho/ausente fazia a checagem desistir sem
   tentar redescobrir o endereço vigente.
8. A versão nova era exibida só pelo número interno (ex.: 457), sem o
   nome da versão (3.7.33).

## Correções

- Checagem ao abrir e ao voltar ao foreground, incondicional, e a cada
  2 min com o app aberto (JSON pequeno); 15 min em segundo plano para
  poupar bateria/rede. Trava de 30 s evita rajada ao navegar.
- Estado de atualização compartilhado (`AppUpdateManager.updateStatus`):
  banner em Ajustes + selo "Atualizar x.y.z" no grupo 7 quando há
  versão nova, levando ao card de Atualizações.
- Card recheca ao entrar e ao voltar (ON_RESUME) e tem botão
  "Verificar atualização" que força nova consulta.
- Notificação reavisa a mesma versão depois de 6 h sem instalar.
- Download nunca cruza canal: DEV só baixa `latest-dev.apk`, final só
  `latest.apk`, mesmo com URL vazia ou errada do painel. SHA-256
  continua exigido quando informado.
- Endereço ausente/inválido tenta redescobrir o servidor antes de
  mostrar erro; erros na tela dizem o que fazer.
- Nome da versão exibido junto do número interno.

Regras puras em `core/update/AppUpdatePolicy.kt`, testadas em
`AppUpdatePolicyTest`. Sem mudança de tema, schema, applicationId,
assinatura ou contratos da API (só leitura do `versionName` que o
painel já mandava).

## Limite honesto

DEV anterior à 455, sem canal dev, não se atualiza sozinho para esta
versão: a paridade vale a partir de um DEV com canal dev instalado.
