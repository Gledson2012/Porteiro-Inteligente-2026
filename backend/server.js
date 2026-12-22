const fs = require('fs');
const path = require('path');

function loadLocalEnvironment() {
  const envPath = path.join(__dirname, '..', '.env.local');
  if (!fs.existsSync(envPath)) return;

  for (const rawLine of fs.readFileSync(envPath, 'utf8').split(/\r?\n/)) {
    const line = rawLine.trim();
    if (!line || line.startsWith('#')) continue;

    const separator = line.indexOf('=');
    if (separator <= 0) continue;

    const name = line.slice(0, separator).trim();
    if (process.env[name] !== undefined) continue;

    let value = line.slice(separator + 1).trim();
    if ((value.startsWith('"') && value.endsWith('"')) || (value.startsWith("'") && value.endsWith("'"))) {
      value = value.slice(1, -1);
    }
    process.env[name] = value;
  }
}

loadLocalEnvironment();

const express = require('express');
const cors = require('cors');
const bcrypt = require('bcryptjs');
const jwt = require('jsonwebtoken');
const { getDatabase, databaseStatus } = require('./db');
const crypto = require('crypto');

// Mantida apenas para descriptografar QR Codes antigos. QR Codes novos usam envelope RSA.
const LEGACY_ENCRYPTION_KEY = process.env.LEGACY_QR_KEY || null;
const LEGACY_ENCRYPTION_IV = '1234567890123456'; // IV dos QR Codes antigos
const GCM_IV_LENGTH = 12;
const GCM_TAG_LENGTH = 16;
function loadQrPrivateKey() {
  if (process.env.QR_PRIVATE_KEY) {
    return process.env.QR_PRIVATE_KEY.replace(/\\n/g, '\n');
  }

  if (!process.env.QR_PRIVATE_KEY_FILE) return null;

  try {
    return fs.readFileSync(path.resolve(process.cwd(), process.env.QR_PRIVATE_KEY_FILE), 'utf8');
  } catch (_) {
    console.error('QR_PRIVATE_KEY_FILE não pôde ser lido.');
    return null;
  }
}

const QR_PRIVATE_KEY = loadQrPrivateKey();

function decodeBase64Url(text) {
  let base64 = String(text).replace(/-/g, '+').replace(/_/g, '/');
  while (base64.length % 4) base64 += '=';
  return Buffer.from(base64, 'base64');
}

function normalizePayload(json) {
  if (!json || typeof json.p !== 'string' || !json.p.trim()) return null;
  const numericOfflineUntil = Number(json.u);
  const offlineUntil = Number.isFinite(numericOfflineUntil) && numericOfflineUntil > 0
    ? numericOfflineUntil
    : null;
  const numericOwnerId = Number(json.i);
  return {
    phone: json.p,
    name: typeof json.n === 'string' ? json.n.slice(0, 128) : '',
    isOffline: json.o === 1 && (!offlineUntil || Date.now() < offlineUntil),
    offlineMessage: typeof json.m === 'string' ? json.m.slice(0, 1000) : '',
    offlineUntil,
    ownerId: Number.isInteger(numericOwnerId) && numericOwnerId > 0 ? numericOwnerId : null
  };
}

function decryptHybridPayload(text) {
  if (!QR_PRIVATE_KEY || !String(text).startsWith('v2.')) return null;

  try {
    const parts = String(text).split('.');
    if (parts.length !== 5 || !/^\d+$/.test(parts[1])) return null;

    const encryptedKey = decodeBase64Url(parts[2]);
    const iv = decodeBase64Url(parts[3]);
    const ciphertextWithTag = decodeBase64Url(parts[4]);
    if (encryptedKey.length === 0 || iv.length !== GCM_IV_LENGTH || ciphertextWithTag.length <= GCM_TAG_LENGTH) {
      return null;
    }

    const aesKey = crypto.privateDecrypt(
      {
        key: QR_PRIVATE_KEY,
        padding: crypto.constants.RSA_PKCS1_OAEP_PADDING,
        oaepHash: 'sha256'
      },
      encryptedKey
    );
    if (aesKey.length !== 32) return null;

    const authTag = ciphertextWithTag.subarray(ciphertextWithTag.length - GCM_TAG_LENGTH);
    const ciphertext = ciphertextWithTag.subarray(0, ciphertextWithTag.length - GCM_TAG_LENGTH);
    const decipher = crypto.createDecipheriv('aes-256-gcm', aesKey, iv);
    decipher.setAuthTag(authTag);
    const decrypted = Buffer.concat([decipher.update(ciphertext), decipher.final()]).toString('utf8');
    const normalized = normalizePayload(JSON.parse(decrypted));
    if (!normalized || normalized.ownerId !== Number(parts[1])) return null;
    return normalized;
  } catch (_) {
    return null;
  }
}

function decryptPayload(text) {
  const hybridPayload = decryptHybridPayload(text);
  if (hybridPayload) return hybridPayload;

  if (!LEGACY_ENCRYPTION_KEY) return null;
  const payload = decodeBase64Url(text);

  // Compatibilidade: AES-GCM com IV aleatório emitido por uma versão anterior.
  try {
    if (payload.length <= GCM_IV_LENGTH + GCM_TAG_LENGTH) throw new Error('Payload GCM inválido');
    const iv = payload.subarray(0, GCM_IV_LENGTH);
    const authTag = payload.subarray(payload.length - GCM_TAG_LENGTH);
    const ciphertext = payload.subarray(GCM_IV_LENGTH, payload.length - GCM_TAG_LENGTH);
    const decipher = crypto.createDecipheriv(
      'aes-256-gcm',
      Buffer.from(LEGACY_ENCRYPTION_KEY, 'utf8'),
      iv
    );
    decipher.setAuthTag(authTag);
    const decrypted = Buffer.concat([decipher.update(ciphertext), decipher.final()]).toString('utf8');
    const json = JSON.parse(decrypted);
    return normalizePayload(json);
  } catch (_) { /* tenta o formato legado abaixo */ }

  // Compatibilidade com QR Codes AES-CBC emitidos por versões anteriores.
  try {
    const decipher = crypto.createDecipheriv(
      'aes-256-cbc',
      Buffer.from(LEGACY_ENCRYPTION_KEY, 'utf8'),
      Buffer.from(LEGACY_ENCRYPTION_IV, 'utf8')
    );
    const decrypted = Buffer.concat([decipher.update(payload), decipher.final()]).toString('utf8');
    const json = JSON.parse(decrypted);
    return normalizePayload({ ...json, u: null });
  } catch (_) {
    return null;
  }
}

function escapeHtml(value) {
  return String(value ?? '').replace(/[&<>"']/g, character => ({
    '&': '&amp;',
    '<': '&lt;',
    '>': '&gt;',
    '"': '&quot;',
    "'": '&#39;'
  }[character]));
}

function formatBrazilWhatsAppPhone(rawPhone) {
  const digits = String(rawPhone || '').replace(/\D/g, '');
  if (!digits) return '';
  // Números brasileiros locais (DDD + 8 ou 9 dígitos, incluindo DDD 55/RS)
  // têm até 11 dígitos e precisam do DDI 55. Com 12+ dígitos já incluem DDI.
  return digits.length <= 11 ? `55${digits}` : digits;
}


const app = express();
const PORT = process.env.PORT || 3001;
const SECRET_KEY = process.env.SECRET_KEY;
const JWT_ISSUER = 'porteiro-inteligente';
const MAX_SCAN_PAYLOAD_LENGTH = 4096;
const DEFAULT_CORS_ORIGINS = ['https://porteiro-inteligente-2026.vercel.app'];
const PUBLIC_ORIGIN = process.env.PUBLIC_ORIGIN || DEFAULT_CORS_ORIGINS[0];
const RELEASES_URL = process.env.RELEASES_URL ||
  'https://github.com/Gledson2012/Porteiro-Inteligente-2026/releases/latest/download/PorteiroInteligente.apk';
const CORS_ORIGINS = new Set(
  (process.env.CORS_ORIGINS || DEFAULT_CORS_ORIGINS.join(','))
    .split(',')
    .map(origin => origin.trim())
    .filter(Boolean)
);

if (!SECRET_KEY) {
  console.error('SECRET_KEY não configurada; as rotas autenticadas ficarão indisponíveis.');
} else if (SECRET_KEY.length < 32) {
  throw new Error('SECRET_KEY deve ter pelo menos 32 caracteres.');
}

// Só confie em X-Forwarded-For quando a aplicação estiver atrás de um proxy
// controlado (Vercel, por exemplo). Sem isso, um cliente poderia forjar o IP
// usado pelo rate limit.
// Na Vercel a função é atrás de um proxy único; sem confiar no X-Forwarded-For
// todas as tentativas caem no IP do edge e a cota fica global. O operador pode
// desligar isso explicitamente com TRUST_PROXY=false.
const TRUST_PROXY = process.env.TRUST_PROXY ?? (process.env.VERCEL ? '1' : '');
if (TRUST_PROXY === 'true') {
  app.set('trust proxy', 1);
} else if (TRUST_PROXY && /^\d+$/.test(TRUST_PROXY)) {
  app.set('trust proxy', Number(TRUST_PROXY));
}
app.disable('x-powered-by');
app.use((req, res, next) => {
  res.setHeader('X-Content-Type-Options', 'nosniff');
  res.setHeader('X-Frame-Options', 'DENY');
  res.setHeader('Referrer-Policy', 'no-referrer');
  if (req.path.startsWith('/api') || req.path.startsWith('/scan')) {
    res.setHeader(
      'Content-Security-Policy',
      "default-src 'none'; style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; font-src https://fonts.gstatic.com; img-src 'self' data:; script-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'"
    );
  } else {
    res.setHeader(
      'Content-Security-Policy',
      "default-src 'self' https://fonts.googleapis.com https://fonts.gstatic.com; style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; font-src https://fonts.gstatic.com; img-src 'self' data:; script-src 'self' 'unsafe-inline'; base-uri 'self'"
    );
  }
  res.setHeader('Permissions-Policy', 'camera=(), microphone=(), geolocation=()');
  if (process.env.NODE_ENV === 'production') {
    res.setHeader('Strict-Transport-Security', 'max-age=31536000; includeSubDomains');
  }
  next();
});
if (process.env.NODE_ENV === 'production') {
  app.use((req, res, next) => {
    if (!req.secure) {
      return res.redirect(308, `${PUBLIC_ORIGIN}${req.originalUrl}`);
    }
    next();
  });
}
app.use(cors({
  origin: (origin, callback) => callback(null, !origin || CORS_ORIGINS.has(origin))
}));
app.use(express.json({ limit: '100kb', strict: true }));

function positiveIntEnv(name, fallback) {
  const parsed = Number.parseInt(process.env[name] ?? '', 10);
  return Number.isFinite(parsed) && parsed > 0 ? parsed : fallback;
}

const authAttempts = new Map();
const scanAttempts = new Map();
const RATE_LIMIT_WINDOW_MS = 15 * 60 * 1000;
const MAX_TRACKED_IPS = 10_000;
const AUTH_RATE_LIMIT_MAX = positiveIntEnv('AUTH_RATE_LIMIT_MAX', 10);
const SCAN_RATE_LIMIT_MAX = positiveIntEnv('SCAN_RATE_LIMIT_MAX', 120);

function cleanupRateLimitEntries(store, now) {
  for (const [key, entry] of store) {
    if (now - entry.startedAt >= RATE_LIMIT_WINDOW_MS) store.delete(key);
  }
  if (store.size <= MAX_TRACKED_IPS) return;

  const oldest = [...store.entries()]
    .sort((left, right) => left[1].startedAt - right[1].startedAt)
    .slice(0, store.size - MAX_TRACKED_IPS);
  for (const [key] of oldest) store.delete(key);
}

function ipRateLimit(store, maxAttempts, message) {
  return (req, res, next) => {
    const key = req.ip || req.socket.remoteAddress || 'unknown';
    const now = Date.now();
    cleanupRateLimitEntries(store, now);
    const current = store.get(key);
    if (!current || now - current.startedAt >= RATE_LIMIT_WINDOW_MS) {
      store.set(key, { startedAt: now, count: 1 });
      return next();
    }
    if (current.count >= maxAttempts) {
      res.setHeader('Retry-After', Math.ceil((RATE_LIMIT_WINDOW_MS - (now - current.startedAt)) / 1000));
      return res.status(429).json({ error: message });
    }
    current.count += 1;
    return next();
  };
}

const authRateLimit = ipRateLimit(
  authAttempts,
  AUTH_RATE_LIMIT_MAX,
  'Muitas tentativas. Tente novamente mais tarde.'
);
const scanRateLimit = ipRateLimit(
  scanAttempts,
  SCAN_RATE_LIMIT_MAX,
  'Muitas leituras. Tente novamente mais tarde.'
);

function requireDatabase(req, res, next) {
  const status = databaseStatus();
  if (!status.available) {
    return res.status(503).json({ error: status.reason });
  }
  try {
    getDatabase();
    return next();
  } catch (err) {
    console.error('Banco de dados indisponível:', err.message);
    return res.status(503).json({ error: 'Banco de dados indisponível' });
  }
}

function parsePositiveId(value) {
  return /^\d+$/.test(String(value)) && Number(value) > 0 ? Number(value) : null;
}

function validateScanPayload(req, res, next) {
  const payload = String(req.params.id_hash || '');
  if (!payload || payload.length > MAX_SCAN_PAYLOAD_LENGTH) {
    return res.status(400).send('QR Code inválido');
  }
  return next();
}

function validateCredentials(username, password) {
  if (typeof username !== 'string' || typeof password !== 'string') return 'Usuário e senha são obrigatórios';
  if (username.trim().length < 3 || username.trim().length > 64) return 'Usuário inválido';
  if (password.length < 8 || password.length > 128) return 'A senha deve ter entre 8 e 128 caracteres';
  return null;
}

function requiredText(value, field, maxLength = 256) {
  if (typeof value !== 'string' || !value.trim() || value.length > maxLength) {
    return `${field} inválido`;
  }
  return null;
}

function validateOwnerInput(body) {
  const fields = [
    ['nome', 'Nome'],
    ['endereco', 'Endereço'],
    ['apartamento', 'Apartamento'],
    ['telefone', 'Telefone']
  ];
  for (const [key, label] of fields) {
    const error = requiredText(body[key], label);
    if (error) return error;
  }
  const phoneDigits = body.telefone.replace(/\D/g, '');
  if (phoneDigits.length < 10 || phoneDigits.length > 15) return 'Telefone inválido';
  if (body.qrCodePayload != null &&
      (typeof body.qrCodePayload !== 'string' || body.qrCodePayload.length > MAX_SCAN_PAYLOAD_LENGTH)) {
    return 'QR Code inválido';
  }
  if (body.photoUri != null &&
      (typeof body.photoUri !== 'string' || body.photoUri.length > 4096)) {
    return 'Foto inválida';
  }
  return null;
}

function validateVisitInput(body) {
  if (!Number.isInteger(Number(body.ownerId)) || Number(body.ownerId) <= 0) return 'Morador inválido';
  for (const [key, label] of [['nome', 'Nome'], ['apartamento', 'Apartamento']]) {
    const error = requiredText(body[key], label);
    if (error) return error;
  }
  for (const [key, label] of [['documento', 'Documento'], ['telefone', 'Telefone'], ['motivo', 'Motivo']]) {
    if (body[key] != null && (typeof body[key] !== 'string' || body[key].length > 256)) {
      return `${label} inválido`;
    }
  }
  if (body.telefone) {
    const phoneDigits = body.telefone.replace(/\D/g, '');
    if (phoneDigits.length < 10 || phoneDigits.length > 15) return 'Telefone inválido';
  }
  if (body.placa != null && (typeof body.placa !== 'string' || body.placa.length > 16)) {
    return 'Placa inválida';
  }
  const validStatuses = new Set(['ENTRADA_REGISTRADA', 'SAIDA_REGISTRADA', 'CANCELADA']);
  if (body.status != null && !validStatuses.has(body.status)) return 'Status inválido';
  return null;
}

function integerOrNull(value) {
  return Number.isInteger(Number(value)) && Number(value) > 0 ? Number(value) : null;
}

// =====================
// Middleware de Autenticação
// =====================
function authenticateToken(req, res, next) {
  if (!SECRET_KEY) {
    return res.status(503).json({ error: 'Autenticação não configurada no servidor' });
  }
  const authHeader = req.headers['authorization'];
  const tokenMatch = typeof authHeader === 'string'
    ? authHeader.match(/^Bearer\s+([^\s]+)$/i)
    : null;
  const token = tokenMatch?.[1];

  if (token == null) {
    return res.status(401).json({ error: 'Token não fornecido' });
  }

  jwt.verify(token, SECRET_KEY, { algorithms: ['HS256'], issuer: JWT_ISSUER }, (err, user) => {
    if (err) {
      return res.status(403).json({ error: 'Token inválido' });
    }
    req.user = user;
    next();
  });
}

// =====================
// Rotas de Autenticação
// =====================

// Hash descartável usado quando o usuário não existe. Comparar contra ele
// mantém o tempo de resposta próximo ao de uma senha errada e reduz a
// enumeração de usuários por diferença de latência.
const DUMMY_PASSWORD_HASH = '$2b$10$WfsfLSj69GdAaJF2lVPZDuldPVuVZRC81W1FBxVvTtq.Vz2VfG/q.';

// POST /api/register - Registra um novo usuário
app.post('/api/register', authRateLimit, requireDatabase, async (req, res) => {
  try {
    if (!SECRET_KEY) {
      return res.status(503).json({ error: 'Autenticação não configurada no servidor' });
    }
    const { username, password } = req.body || {};
    const validationError = validateCredentials(username, password);
    if (validationError) {
      return res.status(400).json({ error: validationError });
    }
    const normalizedUsername = username.trim();

    const db = getDatabase();
    const existingUser = db.prepare('SELECT * FROM users WHERE username = ?').get(normalizedUsername);
    if (existingUser) {
      return res.status(409).json({ error: 'Usuário já existe' });
    }

    // Hash assíncrono não bloqueia o event loop durante o custo do bcrypt.
    const hashedPassword = await bcrypt.hash(password, 10);
    const stmt = db.prepare('INSERT INTO users (username, password) VALUES (?, ?)');
    const result = stmt.run(normalizedUsername, hashedPassword);

    res.status(201).json({ id: Number(result.lastInsertRowid), username: normalizedUsername });
  } catch (err) {
    console.error('Erro ao registrar usuário:', err);
    res.status(err.code === 'PERSISTENT_DATABASE_REQUIRED' ? 503 : 500)
      .json({ error: err.code === 'PERSISTENT_DATABASE_REQUIRED' ? err.message : 'Erro ao registrar usuário' });
  }
});

// POST /api/login - Efetua login e retorna um token
app.post('/api/login', authRateLimit, requireDatabase, async (req, res) => {
  try {
    if (!SECRET_KEY) {
      return res.status(503).json({ error: 'Autenticação não configurada no servidor' });
    }
    const { username, password } = req.body || {};
    const validationError = validateCredentials(username, password);
    if (validationError) {
      return res.status(400).json({ error: validationError });
    }
    const normalizedUsername = username.trim();
    const db = getDatabase();
    const user = db.prepare('SELECT * FROM users WHERE username = ?').get(normalizedUsername);

    // Sempre execute o bcrypt, mesmo sem usuário, e devolva a mesma mensagem.
    const passwordMatches = await bcrypt.compare(
      password,
      user ? user.password : DUMMY_PASSWORD_HASH
    );
    if (!user || !passwordMatches) {
      return res.status(401).json({ error: 'Credenciais inválidas' });
    }

    const token = jwt.sign(
      { id: user.id, username: user.username },
      SECRET_KEY,
      { expiresIn: '7d', algorithm: 'HS256', issuer: JWT_ISSUER }
    );
    res.json({ token });
  } catch (err) {
    console.error('Erro ao efetuar login:', err);
    res.status(err.code === 'PERSISTENT_DATABASE_REQUIRED' ? 503 : 500)
      .json({ error: err.code === 'PERSISTENT_DATABASE_REQUIRED' ? err.message : 'Erro ao efetuar login' });
  }
});


// =====================
// Landing Page e Recursos Públicos
// =====================

app.get('/', (req, res) => {
  res.sendFile(path.join(__dirname, '..', 'index.html'));
});

app.get('/qrcode.min.js', (req, res) => {
  res.sendFile(path.join(__dirname, '..', 'qrcode.min.js'));
});

// O APK de produção é assinado e publicado no GitHub Releases. Nunca sirva
// um build debug versionado no repositório.
app.get('/PorteiroInteligente.apk', (req, res) => {
  res.redirect(302, RELEASES_URL);
});

app.get('/app-version.json', (req, res) => {
  res.sendFile(path.join(__dirname, '..', 'app-version.json'));
});

// =====================
// QR Code Scan - Rota Pública
// =====================

app.get('/scan/:id_hash', scanRateLimit, validateScanPayload, (req, res) => {
  try {
    const { id_hash } = req.params;
    // O QR precisa ser autenticado criptograficamente. Nunca use um ID vindo
    // da URL como fallback, pois isso permitiria enumerar moradores.
    const decrypted = decryptPayload(id_hash);
    if (!decrypted) {
      if (id_hash.startsWith('v2.')) {
        return res
          .status(QR_PRIVATE_KEY ? 400 : 503)
          .send(QR_PRIVATE_KEY ? 'QR Code inválido' : 'QR Code temporariamente indisponível');
      }
      return res
        .status(400)
        .send(LEGACY_ENCRYPTION_KEY ? 'QR Code legado inválido' : 'QR Code legado não suportado');
    }

    const { name, phone, isOffline, offlineMessage } = decrypted;
    
    // Formata o número do WhatsApp preservando DDD 55 (RS)
    const cleanPhone = formatBrazilWhatsAppPhone(phone);
    
    if (cleanPhone.length < 10 || cleanPhone.length > 15) {
      return res.status(400).send('QR Code sem telefone válido');
    }

    res.setHeader('Cache-Control', 'no-store');

    const rawName = String(name || 'morador').trim();
    const messageText = `Olá ${rawName.split(/\s+/)[0]}, sou o entregador e estou na portaria.`;
    const waUrl = `https://wa.me/${cleanPhone}?text=${encodeURIComponent(messageText)}`;
    const displayName = escapeHtml(rawName);
    const displayOfflineMessage = escapeHtml(
      offlineMessage || 'Não posso atender no momento. Por favor, deixe a encomenda na portaria ou com o zelador.'
    );
    
    // Renderiza a página HTML premium intermediária (para apresentar as opções online/offline)
    const html = `<!DOCTYPE html>
<html lang="pt-BR">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Porteiro Inteligente - Contato</title>
    <link href="https://fonts.googleapis.com/css2?family=Outfit:wght@300;400;500;600;700;800;900&display=swap" rel="stylesheet">
    <style>
        :root {
            --bg-color: #0E1116;
            --card-bg: #151A22;
            --border-color: #262E3C;
            --primary: #E0A43B;
            --primary-glow: rgba(224, 164, 59, 0.14);
            --success: #2DBE88;
            --success-glow: rgba(45, 190, 136, 0.14);
            --danger: #E56B6F;
            --danger-glow: rgba(229, 107, 111, 0.14);
            --text: #F2F4F7;
            --text-secondary: #96A2B4;
            --gold: #E0A43B;
        }
        
        * {
            box-sizing: border-box;
            margin: 0;
            padding: 0;
        }

        body {
            font-family: 'Outfit', sans-serif;
            background-color: var(--bg-color);
            color: var(--text);
            min-height: 100vh;
            display: flex;
            align-items: center;
            justify-content: center;
            padding: 20px;
            overflow-x: hidden;
            position: relative;
        }

        /* Animated Soft Glow Lights */
        .glow-1 {
            position: absolute;
            top: -20%;
            right: -10%;
            width: 70%;
            height: 70%;
            border-radius: 50%;
            background: radial-gradient(circle, rgba(255, 215, 0, 0.08) 0%, transparent 70%);
            z-index: 1;
            pointer-events: none;
            animation: float1 10s infinite alternate ease-in-out;
        }

        .glow-2 {
            position: absolute;
            bottom: -20%;
            left: -10%;
            width: 70%;
            height: 70%;
            border-radius: 50%;
            background: radial-gradient(circle, rgba(99, 102, 241, 0.08) 0%, transparent 70%);
            z-index: 1;
            pointer-events: none;
            animation: float2 12s infinite alternate ease-in-out;
        }

        @keyframes float1 {
            0% { transform: translate(0px, 0px) scale(1); }
            50% { transform: translate(40px, -60px) scale(1.15); }
            100% { transform: translate(0px, 0px) scale(1); }
        }

        @keyframes float2 {
            0% { transform: translate(0px, 0px) scale(1.15); }
            50% { transform: translate(-50px, 40px) scale(0.9); }
            100% { transform: translate(0px, 0px) scale(1.15); }
        }

        .container {
            width: 100%;
            max-width: 440px;
            z-index: 10;
            display: flex;
            flex-direction: column;
            align-items: center;
        }

        /* App Logo Header */
        .logo-container {
            display: flex;
            align-items: center;
            gap: 12px;
            margin-bottom: 28px;
            animation: fadeInUp 0.8s ease-out;
        }

        .logo-icon {
            width: 44px;
            height: 44px;
            background: linear-gradient(135deg, #FFBF00, #FFD700);
            border-radius: 14px;
            display: flex;
            align-items: center;
            justify-content: center;
            box-shadow: 0 8px 24px rgba(255, 215, 0, 0.25);
        }

        .logo-icon svg {
            width: 24px;
            height: 24px;
            fill: #0A0B10;
        }

        .logo-text {
            font-size: 22px;
            font-weight: 900;
            letter-spacing: -0.5px;
            background: linear-gradient(135deg, #FFFFFF, #94A3B8);
            -webkit-background-clip: text;
            -webkit-text-fill-color: transparent;
        }

        /* Concierge Card */
        .card {
            width: 100%;
            background: var(--card-bg);
            border: 1px solid var(--border-color);
            border-radius: 24px;
            padding: 36px 26px;
            text-align: center;
            box-shadow: 0 20px 44px -16px rgba(0, 0, 0, 0.55);
            animation: cardEntrance 0.6s cubic-bezier(0.16, 1, 0.3, 1);
        }

        @keyframes cardEntrance {
            from {
                opacity: 0;
                transform: translateY(30px) scale(0.96);
            }
            to {
                opacity: 1;
                transform: translateY(0) scale(1);
            }
        }

        /* Delivery Welcome Tag */
        .welcome-badge {
            background: rgba(255, 255, 255, 0.04);
            border: 1px solid rgba(255, 255, 255, 0.05);
            padding: 6px 14px;
            border-radius: 100px;
            font-size: 11px;
            font-weight: 700;
            color: var(--text-secondary);
            text-transform: uppercase;
            letter-spacing: 1.5px;
            margin-bottom: 24px;
            display: inline-block;
        }

        /* Status Badge */
        .status-badge {
            display: inline-flex;
            align-items: center;
            gap: 8px;
            padding: 6px 16px;
            border-radius: 100px;
            font-size: 12px;
            font-weight: 700;
            margin-bottom: 24px;
            letter-spacing: 0.5px;
        }

        .status-badge.online {
            background-color: rgba(16, 185, 129, 0.08);
            color: var(--success);
            border: 1px solid rgba(16, 185, 129, 0.15);
        }

        .status-badge.offline {
            background-color: rgba(239, 68, 68, 0.08);
            color: var(--danger);
            border: 1px solid rgba(239, 68, 68, 0.15);
        }

        .status-dot {
            width: 8px;
            height: 8px;
            border-radius: 50%;
        }

        .status-badge.online .status-dot {
            background-color: var(--success);
            box-shadow: 0 0 10px var(--success);
            animation: pulseDot 2s infinite;
        }

        .status-badge.offline .status-dot {
            background-color: var(--danger);
        }

        @keyframes pulseDot {
            0% { box-shadow: 0 0 0 0 rgba(16, 185, 129, 0.5); }
            70% { box-shadow: 0 0 0 8px rgba(16, 185, 129, 0); }
            100% { box-shadow: 0 0 0 0 rgba(16, 185, 129, 0); }
        }

        h1 {
            font-size: 32px;
            font-weight: 800;
            margin-bottom: 8px;
            color: #FFFFFF;
            letter-spacing: -0.5px;
            line-height: 1.2;
        }

        .info-subtitle {
            font-size: 15px;
            color: var(--text-secondary);
            margin-bottom: 32px;
            line-height: 1.55;
            font-weight: 400;
        }

        /* Premium Buttons */
        .btn {
            display: inline-flex;
            align-items: center;
            justify-content: center;
            gap: 12px;
            width: 100%;
            padding: 18px 24px;
            border-radius: 20px;
            font-size: 16px;
            font-weight: 700;
            text-decoration: none;
            cursor: pointer;
            transition: all 0.25s cubic-bezier(0.4, 0, 0.2, 1);
            border: none;
            outline: none;
        }

        .btn-whatsapp {
            background: linear-gradient(135deg, #10B981, #059669);
            color: #FFFFFF;
            box-shadow: 0 10px 25px rgba(16, 185, 129, 0.3);
            animation: pulseBtn 3s infinite;
        }

        .btn-whatsapp:hover {
            transform: translateY(-3px);
            box-shadow: 0 15px 30px rgba(16, 185, 129, 0.45);
        }

        .btn-whatsapp:active {
            transform: translateY(-1px);
        }

        @keyframes pulseBtn {
            0% { transform: scale(1); }
            50% { transform: scale(1.02); }
            100% { transform: scale(1); }
        }

        /* Offline Instructions Box */
        .offline-box {
            background-color: rgba(255, 255, 255, 0.015);
            border: 1px dashed rgba(255, 255, 255, 0.08);
            border-radius: 22px;
            padding: 24px;
            margin-bottom: 12px;
            text-align: left;
            box-shadow: inset 0 2px 8px rgba(0, 0, 0, 0.2);
        }

        .offline-box-header {
            display: flex;
            align-items: center;
            gap: 8px;
            font-size: 12px;
            font-weight: 700;
            color: var(--text-secondary);
            margin-bottom: 10px;
            text-transform: uppercase;
            letter-spacing: 1px;
        }

        .offline-box-header svg {
            width: 14px;
            height: 14px;
            fill: var(--text-secondary);
        }

        .offline-box-content {
            font-size: 16px;
            color: #FFFFFF;
            line-height: 1.6;
            font-weight: 500;
            font-style: italic;
        }

        /* Staggered Entrance Animations */
        .animate-item {
            animation: fadeInUp 0.6s both;
        }

        .item-1 { animation-delay: 0.15s; }
        .item-2 { animation-delay: 0.25s; }
        .item-3 { animation-delay: 0.35s; }
        .item-4 { animation-delay: 0.45s; }
        .item-5 { animation-delay: 0.55s; }

        @keyframes fadeInUp {
            from {
                opacity: 0;
                transform: translateY(15px);
            }
            to {
                opacity: 1;
                transform: translateY(0);
            }
        }

        /* Footer */
        .footer {
            margin-top: 36px;
            font-size: 12px;
            color: rgba(255, 255, 255, 0.2);
            text-align: center;
            letter-spacing: 0.5px;
            line-height: 1.6;
            animation: fadeInUp 0.8s both 0.65s;
        }
    </style>
</head>
<body>
    <div class="glow-1"></div>
    <div class="glow-2"></div>
    <div class="container">
        <div class="logo-container">
            <div class="logo-icon">
                <svg viewBox="0 0 24 24">
                    <path d="M18 8h-1V6c0-2.76-2.24-5-5-5S7 3.24 7 6v2H6c-1.1 0-2 .9-2 2v10c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V10c0-1.1-.9-2-2-2zm-6 9c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2zm3.1-9H8.9V6c0-1.71 1.39-3.1 3.1-3.1 1.71 0 3.1 1.39 3.1 3.1v2z"/>
                </svg>
            </div>
            <span class="logo-text">Porteiro Inteligente</span>
        </div>

        <div class="card">
            <div class="welcome-badge animate-item item-1">ENTREGAS & PORTARIA</div>
            
            ${isOffline ? `
                <div class="status-badge offline animate-item item-2">
                    <div class="status-dot"></div>
                    <span>MORADOR INDISPONÍVEL</span>
                </div>
                <h1 class="animate-item item-3">${displayName}</h1>
                <p class="info-subtitle animate-item item-4">O morador configurou o status para indisponível no momento.</p>
                
                <div class="offline-box animate-item item-5">
                    <div class="offline-box-header">
                        <svg viewBox="0 0 24 24">
                            <path d="M20 2H4c-1.1 0-1.99.9-1.99 2L2 22l4-4h14c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zm-2 12H6v-2h12v2zm0-3H6V9h12v2zm0-3H6V6h12v2z"/>
                        </svg>
                        <span>Instruções Importantes</span>
                    </div>
                    <div class="offline-box-content">&quot;${displayOfflineMessage}&quot;</div>
                </div>
            ` : `
                <div class="status-badge online animate-item item-2">
                    <div class="status-dot"></div>
                    <span>MORADOR DISPONÍVEL</span>
                </div>
                <h1 class="animate-item item-3">${displayName}</h1>
                <p class="info-subtitle animate-item item-4">Para notificar sua chegada e realizar a entrega com segurança, clique no botão abaixo e fale direto com o morador no WhatsApp.</p>
                
                <a href="${waUrl}" class="btn btn-whatsapp animate-item item-5">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="currentColor" style="vertical-align: middle; margin-right: 8px;">
                        <path d="M.057 24l1.687-6.163c-1.041-1.804-1.588-3.849-1.587-5.946C.06 5.348 5.397.01 12.008.01c3.202.001 6.212 1.246 8.477 3.514 2.266 2.268 3.507 5.28 3.505 8.484-.004 6.657-5.34 11.997-11.953 11.997-2.005-.001-3.973-.502-5.724-1.455L0 24zm6.59-4.846c1.62.963 3.41 1.47 5.259 1.471h.005c5.479 0 9.934-4.455 9.938-9.94.002-2.656-1.03-5.153-2.906-7.03C17.068 1.779 14.578.749 11.921.75 6.444.75 1.99 5.201 1.987 10.686c-.001 1.918.504 3.791 1.464 5.422l-1.012 3.7 3.794-.995zm11.516-7.8c-.313-.156-1.85-.913-2.138-1.017-.288-.105-.497-.156-.706.156-.208.312-.806 1.017-.988 1.225-.182.208-.364.234-.677.078-.312-.156-1.32-.486-2.514-1.55-.928-.827-1.554-1.85-1.737-2.162-.182-.313-.02-.482.137-.637.14-.14.312-.364.469-.546.156-.182.208-.312.312-.52.105-.208.052-.39-.026-.546-.078-.156-.706-1.7-.967-2.327-.254-.61-.513-.526-.706-.536-.183-.01-.39-.011-.597-.011-.208 0-.547.078-.833.39-.286.312-1.094 1.067-1.094 2.602 0 1.536 1.12 3.018 1.276 3.226.156.208 2.2 3.36 5.33 4.715.744.322 1.326.515 1.78.659.748.237 1.429.204 1.968.123.6-.09 1.85-.755 2.11-1.485.26-.73.26-1.353.182-1.485-.078-.13-.286-.208-.6-.364z"/>
                    </svg>
                    <span>Iniciar conversa no WhatsApp</span>
                </a>
            `}
        </div>

        <div class="footer">
            Porteiro Inteligente &copy; 2026<br>
            By Família Venâncio
        </div>
    </div>
</body>
</html>`;
    
    res.setHeader('Content-Type', 'text/html; charset=UTF-8');
    res.send(html);

  } catch (err) {
    console.error('Erro ao processar scan:', err);
    res.status(500).send('Erro Interno');
  }
});

// =====================
// Rotas de Moradores (Protegidas)
// =====================

// GET /api/owners - Lista moradores do usuário logado
app.get('/api/owners', authenticateToken, requireDatabase, (req, res) => {
  try {
    const db = getDatabase();
    const owners = db.prepare('SELECT * FROM owners WHERE userId = ? ORDER BY nome ASC').all(req.user.id);
    res.json(owners);
  } catch (err) {
    res.status(500).json({ error: 'Erro ao buscar moradores' });
  }
});

// POST /api/owners - Cria um novo morador para o usuário logado
app.post('/api/owners', authenticateToken, requireDatabase, (req, res) => {
  try {
    const db = getDatabase();
    const body = req.body || {};
    const validationError = validateOwnerInput(body);
    if (validationError) return res.status(400).json({ error: validationError });
    const { nome, nomeCondominio, endereco, cep, apartamento, telefone, photoUri, qrCodePayload, dataCadastro, isOffline, offlineMessage, offlineUntil } = body;
    const normalizedDataCadastro = integerOrNull(dataCadastro) || Date.now();
    const normalizedOfflineUntil = integerOrNull(offlineUntil);
    const normalizedOfflineMessage = typeof offlineMessage === 'string' ? offlineMessage.trim().slice(0, 1000) : '';

    const stmt = db.prepare(`
      INSERT INTO owners (userId, nome, nomeCondominio, endereco, cep, apartamento, telefone, photoUri, qrCodePayload, dataCadastro, isOffline, offlineMessage, offlineUntil)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    `);

    const result = stmt.run(
      req.user.id, nome.trim(), typeof nomeCondominio === 'string' ? nomeCondominio.trim() : '',
      endereco.trim(), typeof cep === 'string' ? cep.trim() : '', apartamento.trim(), telefone.trim(),
      typeof photoUri === 'string' ? photoUri : null, typeof qrCodePayload === 'string' ? qrCodePayload : '',
      normalizedDataCadastro, isOffline === true || isOffline === 1 ? 1 : 0,
      normalizedOfflineMessage, normalizedOfflineUntil
    );

    res.status(201).json({ id: Number(result.lastInsertRowid) });
  } catch (err) {
    res.status(err.code === 'PERSISTENT_DATABASE_REQUIRED' ? 503 : 500)
      .json({ error: err.code === 'PERSISTENT_DATABASE_REQUIRED' ? err.message : 'Erro ao criar morador' });
  }
});

// PUT /api/owners/:id - Atualiza um morador do usuário logado
app.put('/api/owners/:id', authenticateToken, requireDatabase, (req, res) => {
    try {
      const db = getDatabase();
      const id = parsePositiveId(req.params.id);
      if (id == null) return res.status(400).json({ error: 'ID de morador inválido' });
      const body = req.body || {};
      const validationError = validateOwnerInput(body);
      if (validationError) return res.status(400).json({ error: validationError });
      const { nome, nomeCondominio, endereco, cep, apartamento, telefone, photoUri, qrCodePayload, dataCadastro, isOffline, offlineMessage, offlineUntil } = body;
      const normalizedOfflineUntil = integerOrNull(offlineUntil);
      const normalizedOfflineMessage = typeof offlineMessage === 'string' ? offlineMessage.trim().slice(0, 1000) : '';
  
      // Primeiro, verifique se o morador pertence ao usuário logado
      const owner = db.prepare('SELECT id, dataCadastro FROM owners WHERE id = ? AND userId = ?').get(id, req.user.id);
      if (!owner) {
        return res.status(404).json({ error: 'Morador não encontrado ou não pertence a este usuário' });
      }
      const normalizedDataCadastro = integerOrNull(dataCadastro) || owner.dataCadastro;
  
      const stmt = db.prepare(`
        UPDATE owners SET nome=?, nomeCondominio=?, endereco=?, cep=?, apartamento=?, telefone=?,
          photoUri=?, qrCodePayload=?, dataCadastro=?, isOffline=?, offlineMessage=?, offlineUntil=?
        WHERE id=? AND userId=?
      `);
  
      const result = stmt.run(
        nome.trim(), typeof nomeCondominio === 'string' ? nomeCondominio.trim() : '', endereco.trim(),
        typeof cep === 'string' ? cep.trim() : '', apartamento.trim(), telefone.trim(),
        typeof photoUri === 'string' ? photoUri : null, typeof qrCodePayload === 'string' ? qrCodePayload : '',
        normalizedDataCadastro, isOffline === true || isOffline === 1 ? 1 : 0,
        normalizedOfflineMessage, normalizedOfflineUntil,
        id, req.user.id
      );

      res.json({ id });
    } catch (err) {
      res.status(err.code === 'PERSISTENT_DATABASE_REQUIRED' ? 503 : 500)
        .json({ error: err.code === 'PERSISTENT_DATABASE_REQUIRED' ? err.message : 'Erro ao atualizar morador' });
    }
});

// DELETE /api/owners/:id - Exclui um morador do usuário logado
app.delete('/api/owners/:id', authenticateToken, requireDatabase, (req, res) => {
    try {
      const db = getDatabase();
      const id = parsePositiveId(req.params.id);
      if (id == null) return res.status(400).json({ error: 'ID de morador inválido' });
  
      // Primeiro, verifique se o morador pertence ao usuário logado
      const owner = db.prepare('SELECT id FROM owners WHERE id = ? AND userId = ?').get(id, req.user.id);
      if (!owner) {
        return res.status(404).json({ error: 'Morador não encontrado ou não pertence a este usuário' });
      }
  
      const result = db.prepare('DELETE FROM owners WHERE id = ? AND userId = ?').run(id, req.user.id);
  
      res.json({ message: 'Morador excluído com sucesso', id });
    } catch (err) {
      res.status(err.code === 'PERSISTENT_DATABASE_REQUIRED' ? 503 : 500)
        .json({ error: err.code === 'PERSISTENT_DATABASE_REQUIRED' ? err.message : 'Erro ao excluir morador' });
    }
});
  

// =====================
// Rotas de Visitas (Protegidas)
// =====================

// GET /api/visits - Lista visitas dos moradores do usuário logado
app.get('/api/visits', authenticateToken, requireDatabase, (req, res) => {
  try {
    const db = getDatabase();
    // Este join garante que apenas visitas de moradores do usuário logado sejam retornadas
    const visits = db.prepare(`
        SELECT v.* FROM visits v
        JOIN owners o ON v.ownerId = o.id
        WHERE o.userId = ?
        ORDER BY v.dataEntrada DESC
    `).all(req.user.id);
    res.json(visits);
  } catch (err) {
    res.status(500).json({ error: 'Erro ao buscar visitas' });
  }
});

// POST /api/visits - Cria uma nova visita
app.post('/api/visits', authenticateToken, requireDatabase, (req, res) => {
    try {
      const db = getDatabase();
      const body = req.body || {};
      const validationError = validateVisitInput(body);
      if (validationError) return res.status(400).json({ error: validationError });
      const { ownerId, nome, documento, apartamento, telefone, motivo, dataEntrada, dataSaida, status, placa } = body;
      const normalizedOwnerId = Number(ownerId);
      const normalizedDataEntrada = integerOrNull(dataEntrada) || Date.now();
      const normalizedDataSaida = integerOrNull(dataSaida);
      const normalizedStatus = status || 'ENTRADA_REGISTRADA';
      const normalizedPlaca = typeof placa === 'string' && placa.trim() ? placa.trim().toUpperCase() : null;
      
      // Verifique se o ownerId pertence ao usuário logado
      const owner = db.prepare('SELECT id FROM owners WHERE id = ? AND userId = ?').get(normalizedOwnerId, req.user.id);
      if (!owner) {
        return res.status(403).json({ error: 'Você não pode registrar visitas para este morador.' });
      }
  
      const stmt = db.prepare(`
        INSERT INTO visits (ownerId, nome, documento, apartamento, telefone, motivo, dataEntrada, dataSaida, status, placa)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
      `);
  
      const result = stmt.run(
        normalizedOwnerId, nome.trim(), typeof documento === 'string' ? documento.trim() : '', apartamento.trim(),
        typeof telefone === 'string' ? telefone.trim() : '', typeof motivo === 'string' ? motivo.trim() : '',
        normalizedDataEntrada, normalizedDataSaida, normalizedStatus, normalizedPlaca
      );

      res.status(201).json({ id: Number(result.lastInsertRowid) });
    } catch (err) {
      res.status(err.code === 'PERSISTENT_DATABASE_REQUIRED' ? 503 : 500)
        .json({ error: err.code === 'PERSISTENT_DATABASE_REQUIRED' ? err.message : 'Erro ao criar visita' });
    }
});
  

// PUT /api/visits/:id - Atualiza uma visita
app.put('/api/visits/:id', authenticateToken, requireDatabase, (req, res) => {
    try {
        const db = getDatabase();
        const id = parsePositiveId(req.params.id);
        if (id == null) return res.status(400).json({ error: 'ID de visita inválido' });
        const body = req.body || {};
        const validationError = validateVisitInput(body);
        if (validationError) return res.status(400).json({ error: validationError });
        const { ownerId, nome, documento, apartamento, telefone, motivo, dataEntrada, dataSaida, status, placa } = body;
        const normalizedOwnerId = Number(ownerId);
        const normalizedPlaca = typeof placa === 'string' && placa.trim() ? placa.trim().toUpperCase() : null;

        // Verificação de segurança: Garante que a visita a ser atualizada pertence a um morador do usuário logado
        const visit = db.prepare(`
            SELECT v.id, v.dataEntrada FROM visits v
            JOIN owners o ON v.ownerId = o.id
            WHERE v.id = ? AND o.userId = ?
        `).get(id, req.user.id);

        if (!visit) {
            return res.status(404).json({ error: 'Visita não encontrada ou não pertence a este usuário' });
        }

        const owner = db.prepare('SELECT id FROM owners WHERE id = ? AND userId = ?').get(normalizedOwnerId, req.user.id);
        if (!owner) {
            return res.status(403).json({ error: 'O novo morador não pertence a este usuário' });
        }

        const stmt = db.prepare(`
            UPDATE visits SET ownerId=?, nome=?, documento=?, apartamento=?, telefone=?, motivo=?, dataEntrada=?, dataSaida=?, status=?, placa=?
            WHERE id=?
        `);

        stmt.run(
          normalizedOwnerId, nome.trim(), typeof documento === 'string' ? documento.trim() : '', apartamento.trim(),
          typeof telefone === 'string' ? telefone.trim() : '', typeof motivo === 'string' ? motivo.trim() : '',
          integerOrNull(dataEntrada) || visit.dataEntrada, integerOrNull(dataSaida), status || 'ENTRADA_REGISTRADA', normalizedPlaca, id
        );

        res.json({ id });
    } catch (err) {
        console.error('Erro ao atualizar visita:', err);
        res.status(err.code === 'PERSISTENT_DATABASE_REQUIRED' ? 503 : 500)
          .json({ error: err.code === 'PERSISTENT_DATABASE_REQUIRED' ? err.message : 'Erro ao atualizar visita' });
    }
});

// DELETE /api/visits/:id - Exclui uma visita pertencente ao usuário logado
app.delete('/api/visits/:id', authenticateToken, requireDatabase, (req, res) => {
  try {
    const db = getDatabase();
    const id = parsePositiveId(req.params.id);
    if (id == null) return res.status(400).json({ error: 'ID de visita inválido' });

    const result = db.prepare(`
      DELETE FROM visits
      WHERE id = ?
        AND ownerId IN (SELECT id FROM owners WHERE userId = ?)
    `).run(id, req.user.id);

    if (result.changes === 0) {
      return res.status(404).json({ error: 'Visita não encontrada ou não pertence a este usuário' });
    }
    return res.json({ message: 'Visita excluída com sucesso', id });
  } catch (err) {
    console.error('Erro ao excluir visita:', err);
    return res.status(err.code === 'PERSISTENT_DATABASE_REQUIRED' ? 503 : 500)
      .json({ error: err.code === 'PERSISTENT_DATABASE_REQUIRED' ? err.message : 'Erro ao excluir visita' });
  }
});


// Health check
app.get('/api/health', (req, res) => {
  const database = databaseStatus();
  if (!database.available) {
    return res.status(503).json({
      status: 'degraded',
      database: 'unavailable',
      timestamp: new Date().toISOString()
    });
  }

  try {
    getDatabase();
    return res.status(200).json({
      status: 'ok',
      database: 'configured',
      timestamp: new Date().toISOString()
    });
  } catch (err) {
    console.error(
      'Health check não conseguiu acessar o banco de dados:',
      err.message.split('\n')[0]
    );
    return res.status(503).json({
      status: 'degraded',
      database: 'unavailable',
      timestamp: new Date().toISOString()
    });
  }
});

// Em Vercel/Serverless o runtime importa o Express como handler e não deve abrir
// uma porta própria. O listen continua disponível para execução local.
if (require.main === module) {
  app.listen(PORT, () => {
    console.log(`🏠 Porteiro Inteligente API rodando em http://localhost:${PORT}`);
  });
}

module.exports = app;
