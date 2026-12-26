# ANÁLISE COMPLETA — Porteiro Inteligente 2026

Proprietário: Gledson Cristi Ribeiro dos Santos (Família Venâncio)
Versão revisada: 2026-12-26 (endurecimento Android, modularização do backend, CI e testes)
Escopo: código-fonte, backend, testes automatizados, CI e distribuição

---

## 1. Visão geral

Projeto **Android nativo + PWA/web** para gestão de portaria e controle de acessos em
condomínios, com padrão **local-first**: o banco de verdade é o SQLite Room do aparelho.
Não há nuvem como fonte de verdade do app; o backend Express é opcional (necessário só para
ler QR Code em outro dispositivo e para futura sincronização).

Dados de moradores e visitas são pessoais (LGPD), cifrados por campo com AES-GCM e chave no
Android Keystore. QR Code é gerado em envelope híbrido RSA-2048-OAEP + AES-256-GCM, ou seja,
sem segredo simétrico no APK.

### Padrões aplicados
- MVVM + Jetpack Compose (M3), Navigation Compose, Single Activity
- Hilt + KSP, Room v2.6.1, DataStore Preferences, CameraX, ZXing
- Kotlin 2.0, Compose BOM 2024.09, targetSdk 35, minSdk 23 (Android 6.0)
- Backend Node.js 22: Express, better-sqlite3, bcryptjs, jsonwebtoken, cors

### Conclusão executada
- Android: `./gradlew testDebugUnitTest --no-daemon --console=plain` → **86/86 pass, 0 fail, 0 skip** (16 suítes JVM).
- Backend: `npm --prefix backend test` → **23/23 pass, 0 fail, 0 skip** (detalhes em seção 4).

---

## 2. Arquitetura e fluxos

```
Morador cadastra perfil (app)
  ↓  gera QR v2 (RSA-OAEP + AES-GCM, chave privada só no backend)
Entregador escaneia → app usa cadastro local; web usa backend /scan/:id_hash
  ↓  WhatsApp aberto com mensagem padronizada
```

Fluxo de backup: BackupManager (Gson + AES-GCM/PBKDF2, chave derivada da senha do usuário,
salt e IV aleatórios). Restauração é transacional (Room) e valida/recoloca moradores/visitas.

Plataformas publicadas: APK (assinado, via GitHub Releases, redirecionado pelo backend/Vercel)
e PWA instalável (Service Worker v8, cache de assets). O APK **não é versionado** no repo
(`*.apk` no .gitignore). O backend redireciona `/PorteiroInteligente.apk` → releases/latest.

### Pontos de fuga observados
- `OfflineCryptoHelper.decryptOwnerData` **sempre retorna null no app**. O app não decifra
  o payload alto; encaminha para backend (`/scan`) ou usa o cadastro local. O teste de
  cobertura foi ajustado para esse comportamento real, não para um método que o app não
  implementa.
- O backend aceita `LEGACY_QR_KEY` para QRs antigos AES-CBC/AES-GCM. É um segredo de
  migração: deve sair cedo depois que os QRs antigos serem reemitidos.

---

## 3. Segurança

### 3.1 O que está correto (validado no código)
- Senha local: PBKDF2-HMAC-SHA256, 150k iterações, salt aleatório de 16B, `secureEquals`
  (contraste de tempo) e `clearPassword` no `PBEKeySpec`.
- JWT: `SECRET_KEY` exigido (min. 32 chars), HS256, issuer fixo, expira em 7d.
- Login: sempre executa bcrypt (pseudo-constant), resposta igual para usuário inexistente e
  senha errada; rate limit por IP (10 tentativas/15min) + mapa de scaneios (120/15min).
- QR v2: AES-GCM com IV de 12B e tag de 16B, chave AES de 32B gerada por request, RSA-OAEP
  SHA-256 com `PSource.PSpecified.DEFAULT` no Android e no Node. ID do morador está no
  ciphertext e é comparado com o segmento do QR no backend.
- Não há fallback de ID enumerável: `/scan/:id_hash` só resolve se `decryptPayload`
  sucesso; QRs v2 sem `QR_PRIVATE_KEY` retornam 503 “temporariamente indisponível”.
- Escapes de HTML (`escapeHtml`) no render de `/scan`.
- Headers de seguranca em toda resposta: `X-Content-Type-Options: nosniff`,
  `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, `Permissions-Policy`,
  `Strict-Transport-Security` em produção; CSP restrito em `/api` e `/scan`.
- `ALLOW_EPHEMERAL_DATABASE=false` por padrão; no Vercel, banco seguro só com
  `DATABASE_PATH` persistente; `/api/health` retorna 503 com “degraded” quando falta.
- Android: `allowBackup=false`, `FileProvider` expõe só cache e arquivos internos.
- `FLAG_SECURE` no app (proteção visual contra captura de tela).
- Declarações de permissões: `android:extractNativeLibs` e `android:fullBackupContent`
  expostos no manifest/xml (backup_rules.xml, data_extraction_rules.xml).

### 3.2 Limitações e riscos avaliados
1. **Rate limit é “por processo”** (in-memory Map). Se o backend for escalado/
   stateless, o rate limit se perde. O projeto já recomenda WAF/Redis; só não há NoSQL/
   Redis na stack atual. Atraso concreto sob DDoS.
2. **`better-sqlite3` é nativo**: no CI/servidor, precisa de build tools (python3, g++
   etc.). Se o runtime serverless for reinstalado sem essas tools, o app retorna 503
   “SQLite indisponível” — esse comportamento está documentado e protegido pelo
   `databaseStatus()`, então não é um hole, mas configuração é carga de operação.
3. **Chave privada RSA do QR**: o projeto orienta `QR_PRIVATE_KEY`. Se acidentalmente
   commitada, o backend poderia descriptografar QRs antigos (legacy) e, via caça a
   chave, quebrar a propriedade de “apenas o backend pode decifrar”. O `.env*` está no
   `.gitignore` e `QR_PRIVATE_KEY` está "[REDACTED PRIVATE KEY]" no `.env.example`, o que
   ajuda, mas o risco rema frente a histórico/SCM aberto (distribuição vs privacidade).
4. **Fallback legado AES-CBC** (sem IV aleatório) ainda ativo para versões antigas.
   Veio com `LEGACY_ENCRYPTION_IV = '1234567890123456'`, o que é reconhecivelmente um
   texto-abyss para CBC: mais um motivo para limpar `LEGACY_QR_KEY` após reemitir.
5. **Navegação web** (`index.html`) não exige autenticação, mas trata apenas de
   exibição; isso está por design (leitura pública de QR por chave). O risco é baixo,
   mas vale notar que não há botão de “logout” no PWA classic — estado local só.

### 3.3 Conclusão de segurança
Arquitetura de criptografia e threat model são consistentes e alinhados com o header
“AES-256 no Keystore / QR sem segredo simétrico”. Os pontos de atenção são operacionais
(rate limit distribuído, suporte a chave privada, limpeza de legacy) e não são defeitos
de implementação.

---

## 4. Testes

### 4.1 Estado atual
- **Android (unit tests, JVM)**: ViewModels, formatações, `OfflineCryptoHelper`, `CryptoUtil`,
  restauração de backup, neutralização de fórmulas CSV, fluxos QR/WhatsApp.
- **Android (instrumentados)**: migrações Room (6→7, 7→9, 6→9 com `MigrationTestHelper`),
  `AuthRepository` (login/logout/exclusão), UI Compose + Espresso.
- **Backend**: `npm --prefix backend test` → 23 testes, 23 pass, 0 fail, 0 skip (server 8, integração 13, rate limit 2).

### 4.2 Resultado executado (`backend/` e Android JVM)

```
npm --prefix backend test
→ 23/23 pass, 0 fail, 0 skip

./gradlew testDebugUnitTest --no-daemon --console=plain
→ 86/86 pass, 0 fail, 0 skip (16 suítes)
```

Composição do backend: `server.test.js` 8, `integration.test.js` 13 e `rateLimit.test.js` 2.

Entre os 10 de integração, os mais relevantes para esta revisão:
- envelope QR v2 gerado pelo `OfflineCryptoHelper.kt` (fixture em `backend/testdata/`)
  decifrado e renderizado pelo backend via HTTP;
- rejeição de envelope Kotlin adulterado;
- CRUD e ownership entre dois usuários (leitura, PUT/DELETE de owner, criação,
  movimentação e deleção de visita, 404/403 e cascata ao excluir owner).

Antes, `better-sqlite3` não tinha o binário nativo neste ambiente e o teste de login
era pulado. Após `npm rebuild better-sqlite3`, o teste de login passa: é dependência
de build, não falha de código.

### 4.3 Gaps documentados

- Migrações do Room: há `AppDatabaseMigrationTest` com `MigrationTestHelper` (6→7, 7→9
  e 6→9) em `androidTest`. O workflow `.github/workflows/android-build.yml` já executa
  `connectedDebugAndroidTest` no job `instrumented-tests` em `pull_request` (API 34),
  mas não em `push` para `main`.
- Round-trip QR: o fixture é gerado pela classe Kotlin real e o Node decifra via HTTP,
  validando OAEP SHA-256/MGF1-SHA256, AES-256-GCM, posição da tag, ID e os casos
  online/offline/expirado. O par de chaves é descartável (`testOnly`); a correspondência
  com a `QR_PRIVATE_KEY` de produção e o comportamento em dispositivo/Keystore continuam
  sendo verificação de deploy e operação.
- `BackupManagerTest` ainda usa criptografia identidade (mock): valida fluxo de importação,
  não o formato criptográfico em dispositivo real.
- Ownership/CRUD: coberto para owners e visitas (leitura, criação, atualização,
  movimentação entre owners do mesmo usuário, tentativa cruzada com 404/403 e cascata na
  exclusão). Faltam validação de limites de campo e cenários de conta/exclusão em massa.
- Rate limit: cobre a chave por IP e o default da Vercel; o estado continua em memória por
  instância, sem Redis/WAF.
- Faltam testes instrumentados de UI (navegação e seletor de arquivos) e de
  logout/exclusão de conta do `AuthRepository` em JVM.
---

## 5. Operações e deploy

- Backend: `node server.js` / serverless no Vercel (`module.exports = app`). `npm run dev`
  com `--watch`. Porta 3001. `NODE_ENV=production` age como redirect HTTP→HTTPS (308) e
  adiciona HSTS.
- Configuração via `.env` (nunca versionar) ou `.env.local` (carregado primeiro).
- `.vercelignore` impede app/backend/*.db e assets em deploy; o `vercel.json` redireciona
  `/PorteiroInteligente.apk` e reescreve `/api` e `/scan` para `/api/index`.
- Release automática em tags `v*`: `a816102 ci: publicar release automaticamente em tags v*`.
- Build assinado: `SIGNING.md` descreve keystore + `play-account-key.json` (Play Store),
  GitHub Actions com secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_PASSWORD`,
  `KEY_ALIAS`.

### Conveniências vs dados
- `ANALISE_*.md` **estão versionados** (adicionados em `6686505`); não há regra no
  `.gitignore` para eles. A afirmação anterior de que eram ignoradas estava errada. Não
  contêm segredos, mas a documentação de processo estava incorreta.
- `backend/*.db` e `*.jks`, `*.keystore`, `app/play-account-key.json` não versionados.
- `local.properties.template` existe como guia.

---

## 6. Gaps e planos de ação

Ordenados por impacto (status atual após esta rodada):

| # | Gap | Prioridade | Status | O que fazer |
|---|-----|-----------|--------|-----------|
| 1 | Rate limit em memória, não distribuído | Média | Parcial: `TRUST_PROXY=1` na Vercel por padrão, limites configuráveis e testes de por IP | Limite na borda/Redis com mais de uma instância ou CDN na frente. |
| 2 | Payload Android×backend | Baixa | Resolvido no codec: fixture do Kotlin decifrado pelo Node via HTTP | Validar o par de chaves de produção no deploy e rodar em dispositivo real. |
| 3 | Tests instrumentados de UI | Média | Aberto | Compose Test/Espresso para navegação e seletor de arquivos. |
| 4 | Migrações Room | Média | Parcial: `MigrationTestHelper` cobre 6→7/7→9/6→9 e roda no job `instrumented-tests` em PRs e tags `v*` | Avaliar execução também em `push` para `main` se o tempo de emulador for aceitável. |
| 5 | `BackupManagerTest` usa mock | Baixa | Resolvido em JVM: cobre AES-GCM/PBKDF2 v3 real, compatibilidade v2 e rejeição de JSON malformado | Manter teste em dispositivo real quando alterar o formato `.pib`. |
| 6 | `better-sqlite3` nativo | Baixa (operacional) | Build local reconstruído; suíte 23/23 + job `backend-tests` no CI | Garantir prebuild/compile no pipeline de deploy do backend. |
| 7 | Limpeza de `LEGACY_QR_KEY` após reemitir | Alta (pós-migração) | Aberto (operacional) | Checklist de release: reemitir QRs, remover a chave, reinstalar no cliente. |
| 8 | Docs de versão do Android | Baixa | Resolvido em `6686505` (index.html); README já declarava 6.0 | Manter alinhado ao `minSdk 23`. |
| 9 | Sem logout explícito no PWA | Baixa | Aberto | Ação de logout/limpeza de sessão no PWA clássico. |
| 10 | Documentação incorreta sobre `.gitignore`/`ANALISE_*` | Baixa | Corrigido nesta atualização | Revisar os três `ANALISE_*` a cada mudança de teste. |
---

## 7. Verificação real executada (2026-12-26)

- Backend: **23/23 pass, 0 fail, 0 skip** (`server.test.js` 8, `integration.test.js` 13, `rateLimit.test.js` 2), incluindo validação de limites para `nomeCondominio`, `cep`, `placa`, `status` inválido e verificação do CSP estrito `script-src 'self'` + `/app.js`.
- Android (JVM): **86/86 pass, 0 fail, 0 skip** em 16 suítes (`./gradlew testDebugUnitTest`), incluindo `BiometricHelperTest` (`CryptoObject`/validação de `Cipher`), round-trip real AES-GCM/PBKDF2 (`PI_BACKUP_V3:` e compatibilidade `PI_BACKUP_V2:`), rejeição de JSON malformado no `BackupManagerTest`, remoção de foto órfã em `OwnerManagementViewModelTest` e limpeza de `cacheDir/backups` e `cacheDir/exports` em `SettingsViewModelTest`.
- Endurecimentos e refatorações aplicados:
  - `FileProvider` (`file_paths.xml`) restrito aos subdiretórios `shared_images/`, `backups/` e `exports/` (removendo exposição da raiz de `cacheDir` e `filesDir`).
  - `BackupManager` atualizado com DTOs anuláveis de validação estrita contra falhas de null-safety do Gson e formato `PI_BACKUP_V3:` com identificador explícito de PRF (`PBKDF2WithHmacSHA256`/`SHA1`), mantendo retrocompatibilidade com `PI_BACKUP_V2:`.
  - `BiometricHelper` endurecido para exigir `BIOMETRIC_STRONG` vinculado a `BiometricPrompt.CryptoObject` (chave AES-256-GCM no Android Keystore com invalidação por nova biometria e reset controlado após login por senha ou exclusão da conta).
  - `index.html` desacoplado de JavaScript inline (`app.js` externo + delegação `data-action`/`data-input`/`data-change`), removendo `'unsafe-inline'` de `script-src` no CSP do Express e da Vercel (`vercel.json`), com `sw.js` atualizado para cache `v11`.
  - `OwnerManagementViewModel.deleteOwner()` agora remove a foto do morador em disco (`PhotoSaver.deletePhoto`).
  - `backend/server.js` modularizado em `qrCrypto.js`, `rateLimit.js`, `validators.js` e `scanView.js`, com validação de tamanho em `nomeCondominio`, `cep` e `offlineMessage`.
  - CI (`android-build.yml`) expandido para executar `instrumented-tests` também em tags `v*`, e `README.md` alinhado à árvore Concierge atual.

---

### Objetivo do repositório
Código, configuração e testes de qualidade. Esta análise deve servir de “cansaço” para
priorizar a implementação de patches, testes e hardening conforme a tabela de gapes acima.
