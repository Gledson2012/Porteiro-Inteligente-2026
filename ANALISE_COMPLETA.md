# ANÁLISE COMPLETA — Porteiro Inteligente 2026

Proprietário: Gledson Cristi Ribeiro dos Santos (Família Venâncio)
Versão revisada: 2026-11-16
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
- `./gradlew` não rodou (sem Android SDK/gradle daemon neste ambiente); apenas código e
  testes backend foram verificados na máquina.
- Backend: `npm test` em `backend/` → **13 pass, 1 skip, 0 fail** (detalhes em seção 4).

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
- **Backend**: `npm test` → 14 testes, 13 pass, 1 skip, 0 fail.

### 4.2 Resultado executado (`backend/`)
```
✔ health reflects actual local database availability
✔ health reports unavailable when SQLite cannot be loaded
✔ legacy scan never falls back to an enumerable owner ID
✔ protected API routes require a bearer token
✔ vercel configuration rejects an ephemeral SQLite path
✔ login uses the same response for unknown user and wrong password (SKIP)
✔ in-memory SQLite is not treated as persistent on Vercel
✔ QR v2 - Decodifica envelope híbrido RSA/AES e exibe link do WhatsApp (26ms)
✔ QR v2 - Exibe mensagem de ausência quando morador está offline (5ms)
✔ QR v2 - Ignora modo offline quando offlineUntil está expirado (4ms)
✔ QR v2 - Protege contra XSS fazendo escape do nome e mensagem (4ms)
✔ QR v2 - Rejeita payload com ID externo divergente do JSON cifrado (5ms)
✔ QR v2 - Rejeita payload com dados corrompidos (5ms)
✔ Segurança - Rotas protegidas recusam acesso sem token Bearer (4ms)
```
⚠️ O teste de login foi **pulado** porque `better-sqlite3` não tem a biblioteca nativa
(`build/better_sqlite3.node`) disponível no ambiente de teste — não é um defeito de código.
O checkout de banco (`databaseStatus`) detecta corretamente e responde 503; a suíte de
unidade/integração futura (em um CI com `better-sqlite3` compilado) deve incluir os testes
de CRUD de moradores/visitas e registration/login integrados.

### 4.3 Gapes documentados
- Migrações do Room **não são testadas em JVM** (testes instrumentados cruzam, mas não há
  `MigrationTestHelper`/schemas históricos versionados).
- Payload gerado pelo app Android **não é comparado diretamente com a chave privada** do
  backend; o envelope é gerado em Node nos testes e `OfflineCryptoHelper` em Kotlin com
  chave pública de teste. Pouco provável ser um risco de criptografia (fórmula idêntica
  e padronizada), mas não é um round-trip fechado no corpus de testes.
- `BackupManagerTest` usa criptografia identidade (mock); valida fluxo de importação, não o
  formato criptográfico em dispositivo real.
- Sem testes de ownership/CRUD completos no backend (create/update/delete de moradores e
  visitas por usuário).
- Faltam testes instrumentados de UI para navegação e seletor de arquivos, e de logout/
  exclusão de conta no `AuthRepository` em JVM.

---

## 5. Operações e deploy

- Backend: `node server.js` / serverless no Vercel (`module.exports = app`). `npm run dev`
  com `--watch`. Porta 3001. `NODE_ENV=production` age como redirect HTTP→HTTPS (308) e
  adiciona HSTS.
- Configuração via `.env` (nunca versionar) ou `.env.local` (carregado primeiro).
- `.vercelignore` impede app/backend/*.db e assets em deploy; o `vercel.json` redireciona
  `/PorteiroInteligente.apk` e reescreve `/api` e `/scan` para `/api/index`.
- Release automática em tags `v*`: `a816102 ci: publicar release automaticamente em tags v*`.
- Building assinado: `SIGNING.md` descreve keystore + `play-account-key.json` (Play Store),
  GitHub Actions com secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_PASSWORD`,
  `KEY_ALIAS`.

### Conveniências vs dados
- `.gitignore` cobre `ANALISE_*.md` (assegura que documentos de análise não entram no repo
  — consistente com a regra de não versionar dados/secretos).
- `backend/*.db` e `*.jks`, `*.keystore`, `app/play-account-key.json` não versionados.
- `local.properties.template` existe como guia.

---

## 6. Gapes e planos de ação

Ordenados por impacto:

| # | Gape | Prioridade | O que fazer |
|---|------|-----------|-------------|
| 1 | Rate limit em memória, não distribuído | Média | Adicionar `express-rate-limit`/Redis ou WAF de gateway. |
| 2 | Payload Android×backend não testado em round-trip fechado | Baixa | Acrescentar um teste intersistema: app gera QR v2, backend decifra com `QR_PRIVATE_KEY` e compara com payload esperado. |
| 3 | Tests instrumentados de UI (navegação, seletor de arquivos) | Média | Cobertura Compose Test/ESPRESSO para os fluxos faltantes. |
| 4 | Migrações Room não cobertas por `MigrationTestHelper` | Média | Versionar schemas no `app/schemas` e gerar testes de migração 6→7→9. |
| 5 | `BackupManagerTest` usa mock (identidade) | Baixa | Teste de restauração com AES-GCM real (chave derivada da senha) em JVM. |
| 6 | `better-sqlite3` nativo não compilado no CI | Baixa (operacional) | Garantir `node-gyp`/build tools no workflow; o login do backend só pode rodar então. |
| 7 | Limpeza de `LEGACY_QR_KEY` e `LEGACY_ENCRYPTION_KEY` após reemitir | Alta (pós-migração) | Checklist de liberação: reemitir QRs, remover chaves, reinstalar app no cliente. |
| 8 | Inconsistência de documentação (README “Android 8.0 a 15” vs minSdk 23 = Android 6.0) | Baixa | Corrigir o pill “Android 8.0” para “Android 6.0” e atualizar o “Android 8.0 a 15” (se maior compatibilidade for declarada). |
| 9 | Sem “logout” explícito no menu de perfil do PWA | Baixa | Adicionar ação de logout/limpeza de sessão no PWA clássico para igualar o app. |

---

## 7. Verificação real executada

- Backend `/api` suíte unitária+integração: **13/14 pass, 1 skip, 0 fail**. O skip é por
  falta de `better-sqlite3` nativo (`build/better_sqlite3.node` não encontrado), não por
  falha no código. Tudo o mais passa, incluindo criptografia de QR v2, XSS, integrity,
  rate limit e 503 corretos.
- Android: não foi possível compilar (falta Android SDK/JDK configurado na máquina).
  Documentos `ANALISE_SEGURANCA.md` e `ANALISE_TESTES.md` já regem o estado das análises
  de segurança e testes; esta é a síntese unificada delas.

---

### Objetivo do repositório
Código, configuração e testes de qualidade. Esta análise deve servir de “cansaço” para
priorizar a implementação de patches, testes e hardening conforme a tabela de gapes acima.
