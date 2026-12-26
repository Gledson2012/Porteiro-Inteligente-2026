# Análise de Cobertura de Testes — Porteiro Inteligente

## Cobertura existente

A suíte unitária do Android é executada com:

```bash
./gradlew testDebugUnitTest --no-daemon --console=plain
```

Ela cobre os ViewModels de início, moradores, gerenciamento (`OwnerManagementViewModel`), visitas,
scanner e ajustes; validações de formatação; `OfflineCryptoHelper`; `CryptoUtil`; restauração de
backup; neutralização de fórmulas no CSV; e os fluxos de QR/WhatsApp.

O backend possui testes de unidade e integração automatizados, executados com:

```bash
npm --prefix backend test
```

Eles verificam:
- Health check e detecção de disponibilidade do banco de dados SQLite.
- Exigência de token Bearer em rotas protegidas da API.
- Rejeição de enumeração de moradores por ID legado.
- Validação e decodificação do envelope híbrido QR v2 (RSA-OAEP SHA-256 + AES-256-GCM).
- Renderização de link do WhatsApp e mensagem de ausência offline (incluindo expiração via `offlineUntil`).
- Sanitização contra ataques XSS (escape de HTML em nome e mensagens).
- Rejeição de payloads adulterados (divergência entre ID da URL e payload criptografado, corrupção de bytes/tag).
- Comportamento de persistência segura e validação de caminhos efêmeros na Vercel.
- Resposta uniforme de login para usuário inexistente e senha incorreta.

## Lacunas conhecidas

- **Migrações do Room executam no CI em PRs e tags `v*`.** `AppDatabaseMigrationTest` usa
  `MigrationTestHelper` e cobre 6→7, 7→9 e 6→9 em `androidTest`; o workflow
  `.github/workflows/android-build.yml` executa o job `instrumented-tests` (emulator API 34)
  em `pull_request` e em tags `v*`, mas ainda não em `push` direto para `main`.
- **O codec QR está validado entre Kotlin e Node, mas não a chave de produção.** O fixture
  `backend/testdata/qr-v2-kotlin-fixture.json` foi gerado pela classe Kotlin real e o Node
  decifra via HTTP; usa um par descartável marcado `testOnly`. Falta verificar no deploy se a
  chave pública embarcada corresponde à `QR_PRIVATE_KEY` e testar o Keystore em dispositivo real.
- **Ciclos de conta em massa.** Ownership, CRUD e validação de limites (`nomeCondominio`, `cep`, `placa`, `status`) estão cobertos no backend; ainda faltam cenários de exclusão de conta/massa.
- Ainda faltam testes de migração da senha legada, logout e exclusão de conta do `AuthRepository` em
  JVM (já existem testes instrumentados em androidTest).
- Ainda faltam testes Compose/instrumentados de UI para navegação e seletor de arquivos.

## Concluído recentemente

- [x] Testes de integração do QR v2 (envelope híbrido RSA-OAEP + AES-GCM) entre o padrão do app e a API Node.js.
- [x] Testes de escape HTML, integridade criptográfica e expiração de modo offline.
- [x] Testes unitários para `OfflineCryptoHelper` e `OwnerManagementViewModel`.
- [x] Geração e pareamento de chaves RSA de ambiente local em `.env.local` e `OfflineCryptoHelper.kt`.
- [x] Teste de neutralização de fórmulas no relatório CSV.
- [x] Teste de resposta uniforme de login no backend.

## Concluído nesta rodada (2026-12-26)

- [x] Backend: **25/25 pass, 0 fail, 0 skip**, incluindo validação de limites (`nomeCondominio`, `cep`, `placa`, `status` inválido), CSP estrito `script-src 'self'` + `/app.js`, round-trip do envelope QR v2 gerado via Web Crypto API do `app.js` + neutralização de fórmulas CSV e verificação dos headers globais de `vercel.json` + alinhamento de `package-lock.json`.
- [x] Android (JVM): **87/87 pass, 0 fail, 0 skip** (16 suítes), com novos testes em `BiometricHelperTest` (validação criptográfica do `Cipher`/`CryptoObject`), `BackupManagerTest` (round-trip real AES-GCM/PBKDF2 `PI_BACKUP_V3:`, compatibilidade `PI_BACKUP_V2:`, rejeição de JSON malformado e saneamento de `photoUri` órfã / `qrCodePayload` desalinhado / `visit.ownerId` órfão), `OwnerManagementViewModelTest` (limpeza de foto órfã) e `SettingsViewModelTest` (limpeza de `backups/` e `exports/`).
- [x] Job `release` isolado no `.github/workflows/android-build.yml` com `needs: [build, instrumented-tests, backend-tests, lint]` e escape seguro de `keystore.properties`.
