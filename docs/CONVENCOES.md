# Convenções de trabalho

## Git

- `main` é a linha estável. Trabalhe em branches curtas:
  - `feat/<assunto>` — funcionalidade
  - `fix/<assunto>` — correção
  - `chore/<assunto>` — infraestrutura, dependências, docs
- Um assunto por branch. Evite misturar refatoração com mudança de comportamento.
- Rebase local antes de abrir PR; não reescreva histórico de `main`.
- **Nunca** commite `.env`, keystores (`.jks`), `local.properties`, `painel/data/` ou qualquer
  segredo. O `.gitignore` cobre esses casos — se algo escapar, rotacione a credencial.

### Commits

Conventional Commits, descrição em português:

```
feat(app): adiciona filtro de período nas métricas
fix(painel): corrige 403 no heartbeat de licença suspensa
chore(docs): documenta contrato /api/v1
```

Escopo sugerido: `app`, `painel`, `api`, `geo`, `docs`.

## Versionamento

- **App:** incremente `versionCode` (inteiro, sempre crescente) e `versionName` (SemVer) em
  `app/app/build.gradle.kts`. O `versionCode` é o que o auto-update compara — nunca reutilize.
- **Painel:** `version` em `painel/package.json` (SemVer).
- Releases do APK são publicadas pelo painel e servidas em `/api/v1/app/latest.apk`.

## Estilo de código

| Item | Regra |
|---|---|
| Kotlin | 4 espaços, pacotes `com.example.*`, Compose com estado elevado e ViewModel |
| TypeScript | 2 espaços, `strict` (ver `painel/tsconfig.json`), sem `any` gratuito |
| Nomes de código | inglês (`RideRepository`, `licenseKey`) |
| Textos de UI e docs | português do Brasil |
| Formatação | `.editorconfig` na raiz; mantenha o estilo do arquivo ao editar |

## Testes e qualidade

Antes de considerar qualquer tarefa pronta:

```powershell
# app
cd app; .\gradlew.bat test

# painel
cd painel; npm test; npm run lint
```

Regras:

- Regra de domínio nova (cálculo financeiro, semáforo, parser de oferta) → teste em
  `app/app/src/test/java/com/example/`.
- Rota ou regra de licença nova → teste em `painel/tests/rodapro.test.ts`.
- Não desative testes (`@Disabled`, `.skip`) sem justificar no commit.

## Documentação

- Toda decisão estrutural (novo serviço, mudança de contrato, migração de banco) vira uma seção
  em `docs/` no mesmo PR.
- Contrato de API: atualize `docs/API.md` junto com a rota.
- Passo de ambiente novo: atualize `docs/AMBIENTE.md` e `.env.example` correspondente.
- Comandos e caminhos: sempre relativos à raiz do repositório.

## Segurança

- Licenças, tokens e chaves existem apenas no servidor; o app recebe token de sessão.
- Não logue credenciais, tokens, chaves de licença completas ou dados pessoais.
- Captura de ofertas exige `diagnostic_on` por aparelho — mantenha o padrão desligado.
- Credenciais de debug (`master`/`admin`) são só para desenvolvimento; remova/rotacione antes de
  release pública.

## Definição de pronto

Uma mudança está pronta quando:

1. Compila (`assembleDebug` ou `npm run build`).
2. Testes e lint passam.
3. Docs afetadas foram atualizadas.
4. Nenhum segredo ou artefato de build entrou no commit (`git status` limpo do que é ignorado).
5. O comportamento foi verificado no emulador (app) ou no navegador (painel).
