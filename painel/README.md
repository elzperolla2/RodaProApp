# Painel Administrativo RodaPro 2.0 (RodaNorte)

Centro de administração web e API REST para operação da frota de motoristas **RodaNorte** (`com.aistudio.rodanorte.jiparana`) em Ji-Paraná / Rondônia (UTC-4).

## Arquitetura Implementada

- **Frontend**: React 19 + TypeScript + Tailwind CSS v4 (tema escuro *Midnight* `#0a0d14` / `#141a2a`, tipografia *Plus Jakarta Sans*, *DM Sans* e *JetBrains Mono* com `tabular-nums`).
- **Backend**: Express + API REST completa (`/api/admin/*` para o painel e `/api/v1/*` para o App Android).
- **Banco de Dados**:
  - Migração PostgreSQL oficial completa em `/db/migrations/001_initial_schema.sql` e `/db/seed.sql` (modelo multi-tenant em base única com `driver_id`).
  - Persistência embarcada em runtime via `node:sqlite` (`data/rodapro.db`) espelhando exatamente o schema PostgreSQL para execução imediata zero-configuração.
- **Criptografia & Segurança**:
  - Chaves de licença `RA-XXXXX-XXXXX-XXXXX-XXXXX-XXXXX` em Crockford Base32 (115 bits de entropia + checksum mod 1024); apenas `key_hash` (SHA-256) e `key_sealed` (AES-256-GCM) são persistidos.
  - Tokens rolantes Ed25519 para o App Android (`/api/v1/public-key`, `/api/v1/report`, `/api/v1/auth/refresh`).
  - Senhas com `scrypt` + salt aleatório de 16 bytes.
  - Sessão do painel via cookie `httpOnly` (`ra_admin`), verificação CSRF, rate limiting, auditoria integral (`panel_logs`) e RBAC (`super`, `admin`, `operator`, `finance`, `support`, `whitelabel`).
  - Captura de prints (`POST /api/v1/offer`) bloqueada por padrão (`diagnostic_on = false`) com retorno HTTP `403` até autorização explícita por aparelho em `/devices`.

## Variáveis de Ambiente

Consulte `.env.example`:

- `ADMIN_PASSCODE` *(opcional)*: senha mestra administrativa. Se vazia no primeiro acesso, a tela `/login` exibe o formulário de configuração inicial do Super Administrador.
- `LICENSE_SEAL_KEY` *(opcional)*: chave para cifragem AES-256-GCM de `key_sealed`.
- `ED25519_PRIVATE_KEY_PEM` *(opcional)*: chave privada Ed25519 em PEM para assinar tokens do app Android.

## Executando Localmente e Testes

```bash
npm install
npm run dev       # Servidor Express + Vite na porta 3000
npm test          # Testes unitários e de integração (checksum, rentabilidade, RBAC, sync/isolamento)
npm run lint      # Verificação TypeScript (tsc --noEmit)
npm run build     # Build de produção em dist/
```

## Decisões de Engenharia Documentadas

1. **Unidades de `min_allowed_fare` e `max_allowed_fare`**: mantidas em centavos conforme §2.2 e §13 (padrão `10` e `5000`), exibidas explicitamente com rótulo de unidade em `/app-config`.
2. **Isolamento Multi-Tenant**: todas as rotas `/api/v1/*` obtêm o `driver_id` exclusivamente do token Ed25519 verificado (`req.appUser.sub`), impedindo qualquer acesso cruzado entre motoristas.
