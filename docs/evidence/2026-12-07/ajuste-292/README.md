# Biometria removida — APK 292 / 2.9.6

Decisão de produto: o motorista não usa biometria. O recurso foi removido
por completo, sem mexer em licença, avaliação de ofertas, robô ou
sincronização.

## O que saiu

| Antes | Depois |
|---|---|
| `BiometricAuthHelper` + `BiometricHardwareStatus` | arquivo deletado |
| Oferta "Ativar biometria?" na Home | removida |
| Toggle de biometria em Configurações | removido |
| Fluxos `isBiometricEnabledFlow` / `biometricIdentifierFlow` | removidos |
| `unlockSessionWithBiometrics()`, `setBiometricEnabled()` | removidos |
| Diálogo de saída "Manter biometria / Limpar tudo" | um único "Sair" |
| `signOut(keepBiometricVault)` | `signOut()`, sempre limpa os tokens |
| Dependência `androidx.biometric` (catalog + build.gradle) | removida |
| Parâmetros biométricos em `LoginScreen`, `HomeScreen`, `SettingsScreen`, `ProfileScreen` e factories | removidos |

O login continua exatamente como antes: usuário (ou chave de licença) e
senha, sessão cifrada no Keystore, refresh token e estado offline.

## Compatibilidade com versões antigas

`SecureSessionStore.signOut()` e o login removem as chaves legadas
`biometric_enabled` e `enc_biometric_identifier` de quem já usou o recurso.
Ver AppDataStore: nada mais lê essas chaves. Nenhum aparelho perde sessão
por causa da atualização: só a opção de desbloquear por digital deixa de
existir.

## Verificação

- `.\gradlew.bat test` — **104 testes JVM, 0 falhas**.
- `:app:compileDebugKotlin` — sem avisos de referência biométrica restante
  (busca por `biometric` em `src/main` retorna só os nomes das chaves
  legadas, usadas para limpeza).
- `assembleDebug` + `assembleRelease` (R8) verdes.
- APK: **5.374.680 bytes** (2.9.5 era 5.992.532; a lib biométrica saiu).
- SHA-256: `67a5583c284ca538b4526f8831b5dbacbc9f169d76a7c9d4c5314b2b7e108c99`.
- Assinatura conferida com a trava: certificado
  `629893e23eddeba08a137321cbb7422852a1885b12e9e42b645714c34ca143a9`.
- Publicada no painel (versão 292) e conferida em
  `/api/v1/app/latest.apk`: mesmo tamanho e mesmo SHA-256.

## Documentação atualizada

`README.md`, `docs/ARQUITETURA.md`, `app/README.md` e
`app/docs/mapeamento-app-2.0.md` não listam mais biometria.
