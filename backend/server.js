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
const {
  loadQrPrivateKey,
  createQrDecryptor,
  escapeHtml,
  formatBrazilWhatsAppPhone
} = require('./qrCrypto');
const { positiveIntEnv, createIpRateLimit } = require('./rateLimit');
const {
  parsePositiveId,
  validateScanPayload,
  validateCredentials,
  validateOwnerInput,
  validateVisitInput,
  integerOrNull
} = require('./validators');
const { renderScanPage } = require('./scanView');

// Mantida apenas para descriptografar QR Codes antigos. QR Codes novos usam envelope RSA.
const LEGACY_ENCRYPTION_KEY = process.env.LEGACY_QR_KEY || null;
const QR_PRIVATE_KEY = loadQrPrivateKey();
const { decryptPayload } = createQrDecryptor({
  qrPrivateKey: QR_PRIVATE_KEY,
  legacyEncryptionKey: LEGACY_ENCRYPTION_KEY
});

const app = express();
const PORT = process.env.PORT || 3001;
const SECRET_KEY = process.env.SECRET_KEY;
const JWT_ISSUER = 'porteiro-inteligente';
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
      "default-src 'self' https://fonts.googleapis.com https://fonts.gstatic.com; style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; font-src https://fonts.gstatic.com; img-src 'self' data:; script-src 'self'; base-uri 'self'; frame-ancestors 'none'"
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

const authRateLimit = createIpRateLimit({
  maxAttempts: positiveIntEnv('AUTH_RATE_LIMIT_MAX', 10),
  message: 'Muitas tentativas. Tente novamente mais tarde.'
});
const scanRateLimit = createIpRateLimit({
  maxAttempts: positiveIntEnv('SCAN_RATE_LIMIT_MAX', 120),
  message: 'Muitas leituras. Tente novamente mais tarde.'
});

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

// Hash descartável usado quando o usuário não existe para reduzir enumeração por latência.
const DUMMY_PASSWORD_HASH = '$2b$10$WfsfLSj69GdAaJF2lVPZDuldPVuVZRC81W1FBxVvTtq.Vz2VfG/q.';

// =====================
// Rotas de Autenticação
// =====================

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

app.get('/app.js', (req, res) => {
  res.sendFile(path.join(__dirname, '..', 'app.js'));
});

app.get('/qrcode.min.js', (req, res) => {
  res.sendFile(path.join(__dirname, '..', 'qrcode.min.js'));
});

app.get('/sw.js', (req, res) => {
  res.sendFile(path.join(__dirname, '..', 'sw.js'));
});

app.get('/manifest.webmanifest', (req, res) => {
  res.sendFile(path.join(__dirname, '..', 'manifest.webmanifest'));
});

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

    const html = renderScanPage({
      displayName,
      isOffline,
      displayOfflineMessage,
      waUrl
    });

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

app.get('/api/owners', authenticateToken, requireDatabase, (req, res) => {
  try {
    const db = getDatabase();
    const owners = db.prepare('SELECT * FROM owners WHERE userId = ? ORDER BY nome ASC').all(req.user.id);
    res.json(owners);
  } catch (err) {
    res.status(500).json({ error: 'Erro ao buscar moradores' });
  }
});

app.post('/api/owners', authenticateToken, requireDatabase, (req, res) => {
  try {
    const db = getDatabase();
    const body = req.body || {};
    const validationError = validateOwnerInput(body);
    if (validationError) return res.status(400).json({ error: validationError });
    const {
      nome, nomeCondominio, endereco, cep, apartamento, telefone,
      photoUri, qrCodePayload, dataCadastro, isOffline, offlineMessage, offlineUntil
    } = body;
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

app.put('/api/owners/:id', authenticateToken, requireDatabase, (req, res) => {
  try {
    const db = getDatabase();
    const id = parsePositiveId(req.params.id);
    if (id == null) return res.status(400).json({ error: 'ID de morador inválido' });
    const body = req.body || {};
    const validationError = validateOwnerInput(body);
    if (validationError) return res.status(400).json({ error: validationError });
    const {
      nome, nomeCondominio, endereco, cep, apartamento, telefone,
      photoUri, qrCodePayload, dataCadastro, isOffline, offlineMessage, offlineUntil
    } = body;
    const normalizedOfflineUntil = integerOrNull(offlineUntil);
    const normalizedOfflineMessage = typeof offlineMessage === 'string' ? offlineMessage.trim().slice(0, 1000) : '';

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

    stmt.run(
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

app.delete('/api/owners/:id', authenticateToken, requireDatabase, (req, res) => {
  try {
    const db = getDatabase();
    const id = parsePositiveId(req.params.id);
    if (id == null) return res.status(400).json({ error: 'ID de morador inválido' });

    const owner = db.prepare('SELECT id FROM owners WHERE id = ? AND userId = ?').get(id, req.user.id);
    if (!owner) {
      return res.status(404).json({ error: 'Morador não encontrado ou não pertence a este usuário' });
    }

    db.prepare('DELETE FROM owners WHERE id = ? AND userId = ?').run(id, req.user.id);
    res.json({ message: 'Morador excluído com sucesso', id });
  } catch (err) {
    res.status(err.code === 'PERSISTENT_DATABASE_REQUIRED' ? 503 : 500)
      .json({ error: err.code === 'PERSISTENT_DATABASE_REQUIRED' ? err.message : 'Erro ao excluir morador' });
  }
});

// =====================
// Rotas de Visitas (Protegidas)
// =====================

app.get('/api/visits', authenticateToken, requireDatabase, (req, res) => {
  try {
    const db = getDatabase();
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

// =====================
// Health check
// =====================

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

if (require.main === module) {
  app.listen(PORT, () => {
    console.log(`🏠 Porteiro Inteligente API rodando em http://localhost:${PORT}`);
  });
}

module.exports = app;
