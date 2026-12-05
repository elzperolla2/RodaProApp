# Deploy do Painel RodaPro 2.0 no Render

## Serviço

- **URL pública:** https://painel-rodapro.onrender.com
- **Blueprint:** `painel/render.yaml` deste repositório (branch `main`). O serviço no Render ainda
  aponta para o repositório antigo `Painel-RodaPro`, que foi apagado — é preciso reconectar ao
  repositório novo assim que ele for publicado.
- **Plano atual:** Free (sem cartão)

## Login do painel

A senha mestra fica na variável `ADMIN_PASSCODE` em
**Render → painel-rodapro → Environment**. Guarde em local seguro e troque se
necessário (a alteração dispara um novo deploy).

Para entrar: usuário `admin` (ou `super`) + essa senha. O acesso é **Super Admin**
e permite criar motoristas, gerar licenças RA-..., revogar e acompanhar aparelhos.

## Limitação do plano Free (mitigada com backup automático)

O plano free **não tem disco persistente**: o arquivo SQLite (`data/rodapro.db`)
é apagado em **deploy, restart ou spin-down por inatividade**.

Para não perder licenças e motoristas, o servidor agora faz:

1. a cada **30 s** gera um snapshot consistente (`VACUUM INTO`) do SQLite;
2. envia o snapshot para uma tabela privada no **Postgres do Supabase**
   (`rodapro_private.backups`, acesso por role dedicada);
3. no boot (com `RESTORE_ON_BOOT=true`) baixa o snapshot mais recente **antes**
   de abrir o banco e o restaura;
4. em `SIGTERM`/`SIGINT` faz um último flush.

Variáveis (configuradas no Render, **não** no repositório):

| Variável | Exemplo |
|---|---|
| `BACKUP_DATABASE_URL` | `postgresql://usuario:senha@aws-1-sa-east-1.pooler.supabase.com:5432/postgres` |
| `RESTORE_ON_BOOT` | `true` |
| `BACKUP_INTERVAL_SECONDS` | `30` |

Sem `BACKUP_DATABASE_URL` o backup fica desativado e o servidor funciona
normalmente (útil no desenvolvimento local).

> Ainda assim, o ideal para produção é o plano **starter + disco** (US$ 7/mês),
> que elimina o spin-down e dispensa o backup externo.

## Download do app pelo painel

- **Tela de login:** link **“Baixar app Android (APK)”** abaixo do formulário.
- **Dentro do painel:** botão **“Baixar app”** no cabeçalho e **“Baixar APK”** em
  *Config do App & OTA*.
- URL direta: `https://painel-rodapro.onrender.com/api/v1/app/latest.apk`.
- O APK também é guardado no Postgres (`rodapro_private.apk_releases`), então o
  download continua funcionando depois de deploy/restart/spin-down.

Para publicar uma nova versão: *Config do App & OTA* → informe `versionCode`,
arquivo APK, changelog → **Publicar**. O upload já persiste o APK no Supabase.

## Auto-atualização no app

Em **Configurações → Sistema → Atualizações do App**:

1. o app consulta `GET /api/v1/app/latest`;
2. compara com o `versionCode` instalado;
3. se houver versão nova, mostra changelog/tamanho e o botão **Baixar e instalar**;
4. baixa por HTTPS, valida o **SHA-256** e abre o instalador do Android.

Na primeira vez o Android pede para permitir **“Instalar apps desconhecidos”**
para o RodaNorte — o card tem o atalho para essa permissão.

## Zerar os dados do painel

Em *Config do App & OTA* → **Zona de perigo** → digite `ZERAR` → **Zerar todos
os dados**. Apaga motoristas, licenças, dispositivos, corridas, ofertas, mural,
notificações e logs. Mantém as **7 plataformas**, a **configuração global** e as
**releases OTA**. O reset é gravado no backup na hora.

## Ligar o app 2.0 ao painel

No app: **Configurações → Conexão Backend HTTPS** → cole
`https://painel-rodapro.onrender.com` → testar/salvar.

Depois entre com:

- **Usuário** e **senha** do motorista (criados no painel);
- **Chave de licença** (`RA-XXXXX-XXXXX-XXXXX-XXXXX-XXXXX`) gerada no painel.

## Fluxo de bloqueio (kill-switch)

1. Painel → Licenças → **Revogar** (ou desativar o motorista).
2. O app recebe `blocked: true` no heartbeat (`/api/v1/report`) em até ~1 min.
3. O app trava na tela **ACESSO BLOQUEADO**.
4. Ao **reativar** no painel, o app se desbloqueia sozinho no próximo heartbeat.

## Observações

- Primeira requisição depois do spin-down pode levar ~50 s (limite do free).
- O heartbeat de 1 min mantém o serviço acordado enquanto o app estiver aberto.
- HTTPS é obrigatório (o app não aceita `http://`).
