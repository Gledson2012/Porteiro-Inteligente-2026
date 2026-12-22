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

- **Migrações do Room executam no CI apenas em PRs.** `AppDatabaseMigrationTest` usa
  `MigrationTestHelper` e cobre 6→7, 7→9 e 6→9 em `androidTest`; o workflow
  `.github/workflows/android-build.yml` executa o job `instrumented-tests` (emulator API 34)
  em `pull_request`, mas ainda não em `push` para `main`/tags.
- **O codec QR está validado entre Kotlin e Node, mas não a chave de produção.** O fixture
  `backend/testdata/qr-v2-kotlin-fixture.json` foi gerado pela classe Kotlin real e o Node
  decifra via HTTP; usa um par descartável marcado `testOnly`. Falta verificar no deploy se a
  chave pública embarcada corresponde à `QR_PRIVATE_KEY` e testar o Keystore em dispositivo real.
- **`BackupManagerTest` usa criptografia identidade (mock).** Ele valida o fluxo de importação, não o
  formato criptográfico completo em um dispositivo real.
- **Validação de campos/limites e ciclos de conta.** O novo teste cobre ownership/CRUD básico
  (incluindo movimentação de visita e cascata), mas não valida limites de tamanho/status inválido
  nem exclusão em massa/conta.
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

## Concluído nesta rodada (2026-12-18)

- [x] Backend: **21/21 pass, 0 fail, 0 skip**, incluindo testes de DDD 55/RS, rejeição de `ownerId` ausente no QR v2, preservação de `dataCadastro`/`dataEntrada` em `PUT` e persistência de `placa`.
- [x] Android (JVM): **79/79 pass, 0 fail, 0 skip** (15 suítes), com novos testes para DDD 55 no `ScannerViewModelTest` e limpeza de `.csv`/`.pib` no `SettingsViewModelTest`.
- [x] Teste instrumentado adicionado em `LocalDataCryptoTest` para entradas iniciadas por `"v1:"`.
- [x] Job `backend-tests` adicionado ao GitHub Actions (`.github/workflows/android-build.yml`).
