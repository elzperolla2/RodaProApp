# Relatório de Segurança — RodaPro / RodaNorte

**Data:** 05/12/2026  
**Versão do app:** 2.0.x (debug)  
**Versão do painel:** 2.0.0  
**Escopo:** app Android (motorista) + painel web/API (operação)  
**Ambiente:** local + túnel Cloudflare (`trycloudflare.com`) até definição de domínio definitivo

---

## 1. Visão geral

Este relatório documenta as proteções de segurança aplicadas ao app+painel antes da publicação. O objetivo é endurecer autenticação, autorização, comunicação, armazenamento e uploads contra ataques comuns (força bruta, sequestro de sessão, upload malicioso, acesso de outro aparelho, etc.).

---

## 2. Autenticação e controle de acesso

### 2.1 Login de motorista (app → painel)

- **Endpoint:** `POST /api/v1/auth/login`
- **Login sem chave:** quando `licenseKey` não é enviada, o servidor só aceita se o HWID já estiver vinculado ao mesmo motorista. Caso contrário → `409 LICENSE_REQUIRED`; a chave continua obrigatória para ativar aparelho novo/desvinculado.
- **Rate limit:** `v1Limiter` + `authLimiter` (20 tentativas / 5 min por IP).
- **Bloqueio por força bruta:** 5 falhas em 15 min bloqueiam o identificador+IP por 15 min. Chave de bloqueio = `ip + identificador`.
- **HWID obrigatório:** todo login deve enviar o identificador de hardware do aparelho. Sem HWID → `400 HWID_REQUIRED`.
- **Single device:** uma conta só pode estar ativa em um aparelho por vez. Se o HWID já estiver vinculado a outra conta → `403 DEVICE_MISMATCH`. Se o aparelho estiver vinculado a outra conta → `403 DEVICE_MISMATCH`.
- **Log de auditoria:** falhas de login são registradas em `panel_logs` com flag `SECURITY`, IP e user-agent.
- **Token:** access token Ed25519 assinado (1h de validade) + refresh token rotativo (30 dias) vinculado ao HWID.
- **Refresh:** recusa se o HWID do token difere do HWID da requisição (`DEVICE_MISMATCH`).

### 2.2 Cadastro / registro de motorista

- **Endpoint:** `POST /api/v1/auth/register`
- **Campos obrigatórios e validados:** `fullName` (mín. 3), `email` (formato válido), `phone` (DDD + número, só dígitos), `username` (3–32 alfanumérico/ponto/hífen/_), `senha` (mín. 8 com letra+número), `hwid`, `licenseKey`.
- **Senha forte:** imposta por `isStrongPassword()` (8+ caracteres, letra + número).
- **Email único:** impede cadastro com email já existente (`EMAIL_TAKEN`).
- **HWID único:** impede vincular um aparelho já preso a outra conta (`DEVICE_MISMATCH`).
- **Licença:** exige chave de licença válida (`RA-...`) com checksum Crockford Base32. A chave vincula o aparelho e cria/reativa a conta do motorista.

### 2.3 Login do administrador (painel)

- **Endpoint:** `POST /api/admin/login`
- **Sessão:** cookie `ra_admin` (HttpOnly, SameSite=Lax, Secure em HTTPS, 8h).
- **CSRF:** token obrigatório em rotas de mutação admin (`verifyCsrf` reforçado com `sec-fetch-site`, `Origin`/`Referer`).
- **Rate limit:** `loginLimiter`.
- **Bootstrap:** admin inicial criado com senha forte (`Password123!` no seed, rotacionar antes do release).

### 2.4 RBAC (painel)

- Matriz de permissões por role (`admin`, `whitelabel`, etc.) via `canManageLicenses`, `canManageAdmins`, `canEditDrivers`, `canAccessSection`, etc.
- Rotas admin exigem `requireAdmin` + `requireAdminPermission(...)`.

---

## 3. Comunicação e rede

### 3.1 HTTPS e redirect

- O servidor redireciona HTTP → HTTPS quando detectado proxy reverso (`x-forwarded-proto`).
- Cookie `ra_admin` marca `secure` em produção/HTTPS.
- O app se conecta via URL configurada em `RODANORTE_API_BASE_URL` (variável de ambiente no build; sem default hardcoded).

### 3.2 CORS

- `CORS_ALLOWED_ORIGINS` allowlist. Requisições sem Origin (app Android nativo) são permitidas.
- Origens não autorizadas → `403`.
- Preflight `OPTIONS` responde com métodos e cabeçalhos restritos.

### 3.3 Headers de segurança

- `Content-Security-Policy` (dev relaxado, produção restrita).
- `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`.
- `Cache-Control: no-store` no download de APK (evita instalação de versão antiga em cache).

---

## 4. Uploads e validação de arquivos

### 4.1 Imagens (ofertas, logos, capturas)

- `decodeImageBase64()`: decodifica base64 validando **magic bytes** (JPEG `0xFFD8FF`, PNG `0x89PNG`). Impede HTML/SVG/executáveis disfarçados.
- Tamanho máximo imposto por tipo de upload (ofertas ~4 MB, logos ~200 KB).
- Apenas `image/jpeg` e `image/png` são aceitos.

### 4.2 APK (releases)

- `isApkBuffer()`: valida assinatura ZIP (`PK\x03\x04` ou `PK\x05\x06`). Recusa arquivos que não são APK válidos.
- SHA-256 calculado sobre o buffer real e armazenado na release.

### 4.3 Limites de corpo

- `express.json({ limit: '45mb' })` para permitir uploads de imagem/APK base64.

---

## 5. Armazenamento e dados sensíveis

### 5.1 Banco de runtime

- **SQLite local** é o banco principal (painel e app via Room).
- Supabase é **apenas backup** (snapshot a cada 60s), não usado em runtime.
- `painel/data/` (SQLite, uploads, releases) **não é versionado** (gitignored).

### 5.2 Senhas

- Hash com **scrypt** (`painel/server/crypto.ts:hashPassword`).
- Nunca armazenado texto puro.

### 5.3 Tokens e segredos

- `SESSION_SECRET` e chaves Ed25519 persistidos no SQLite via `ensureServerSecrets()`; sobrevivem a reinícios.
- Refresh tokens armazenados com hash SHA-256; revogados no logout e rotação.
- Access tokens assinados com Ed25519 contêm `sub`, `hwid`, `portalType`, `keyPrefix`.

### 5.4 Logs de auditoria

- Tabela `panel_logs` com: `actorId`, `actorName`, `actorRole`, `action`, `flag` (ex.: `SECURITY`), `meta` (IP, user-agent, dados sensíveis truncados).
- Eventos auditados: login falho, login outro dispositivo, refresh outro dispositivo, geração de licença trial, revogação, reset de acesso, upload de logo/APK, etc.

---

## 6. Licenciamento e single device

### 6.1 Chave de licença (RA-...)

- Formato Crockford Base32 com checksum (detecta transposições e erros de digitação).
- Gerada via `generateLicenseKey()` com prefixo identificado.
- Vínculo a dispositivo: `bound_devices` armazena lista de HWIDs hasheados.
- `seats` controla quantos aparelhos podem usar a mesma chave.

### 6.2 Rota trial (teste de licença)

- **Endpoint:** `POST /api/admin/licenses/trial`
- Requer autenticação admin + permissão `canManageLicenses`.
- Gera chave de teste com `plan`, `durationDays` (1–365), `seats`, dados do cliente.
- Auditada com flag `SECURITY`.

### 6.3 Reset de acesso

- **Endpoint:** `POST /api/auth/reset-access`
- Permite ao motorista trocar de aparelho informando a chave RA-... (revoga sessões antigas, libera o slot).

---

## 7. Proteções adicionais

### 7.1 Error handler genérico

- Último recurso no Express: nunca vaza stack traces internos nem detalhes do banco.
- 404 para rotas não mapeadas.

### 7.2 Kill-switch

- `resolveAppAccess()` pode bloquear um motorista (`blocked: true`) com código e mensagem. O app trava a interface quando bloqueado.

### 7.3 Cobertura de testes

- 12 testes passando (`npm test`) cobrindo: bootstrap, RBAC, licenças, sync idempotente, isolamento, kill-switch, login com chave, resgate, uploads de prints, release com/sem APK, cache do APK.

---

## 8. Itens pendentes antes do release

| Item | Status | Observação |
|---|---|---|
| Rotacionar senha do admin bootstrap | Pendente | `Password123!` é só seed |
| Remover credenciais de debug (`master`/`admin` sob `BuildConfig.DEBUG`) | Pendente | Candidato a remover no release |
| Número de WhatsApp do administrador | Pendente | Placeholder configurável no app; usuário ainda não informou |
| Domínio definitivo na Cloudflare | Pendente | Até lá, túnel `trycloudflare.com` (URL muda a cada run) |
| Revogar token GitHub exposto em chat anterior | Pendente | Token de acesso exposto deve ser revogado |
| Auditar `signingConfigs`/`applicationId` | OK | Não alterados (regras invioláveis) |

---

## 9. Como verificar

```powershell
# Painel
cd painel
npm run dev        # porta 3000
npm run tunnel     # trycloudflare.com
npm test           # 12 testes passando
npm run lint       # tsc --noEmit limpo

# App
cd app
$env:RODANORTE_API_BASE_URL="<url do túnel>"
java -classpath "gradle\wrapper\gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain :app:assembleDebug
adb install app/app/build/outputs/apk/debug/app-debug.apk
```
