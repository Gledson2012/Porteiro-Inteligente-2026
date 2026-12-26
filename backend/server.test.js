const test = require('node:test');
const assert = require('node:assert/strict');
const { spawnSync } = require('node:child_process');
const fs = require('node:fs');
const http = require('node:http');
const path = require('node:path');
const vm = require('node:vm');

process.env.SECRET_KEY = 'test-secret-key-with-at-least-32-characters';
process.env.DATABASE_PATH = ':memory:';
delete process.env.QR_PRIVATE_KEY;
delete process.env.QR_PRIVATE_KEY_FILE;
delete process.env.LEGACY_QR_KEY;
delete process.env.VERCEL;

const app = require('./server.js');

function request(server, method, path, body) {
  return new Promise((resolve, reject) => {
    const payload = body === undefined ? '' : JSON.stringify(body);
    const request = http.request({
      host: '127.0.0.1',
      port: server.address().port,
      path,
      method,
      headers: body === undefined ? {} : {
        'content-type': 'application/json',
        'content-length': Buffer.byteLength(payload)
      }
    }, response => {
      let responseBody = '';
      response.setEncoding('utf8');
      response.on('data', chunk => { responseBody += chunk; });
      response.on('end', () => resolve({
        status: response.statusCode,
        headers: response.headers,
        body: responseBody
      }));
    });
    request.on('error', reject);
    if (payload) request.write(payload);
    request.end();
  });
}

async function withServer(callback) {
  const server = app.listen(0, '127.0.0.1');
  try {
    await new Promise(resolve => server.once('listening', resolve));
    return await callback(server);
  } finally {
    await new Promise(resolve => server.close(resolve));
  }
}

test('health reflects actual local database availability', async () => {
  let expectedStatus = 200;
  try {
    require('./db').getDatabase();
  } catch (_) {
    expectedStatus = 503;
  }

  await withServer(async server => {
    const response = await request(server, 'GET', '/api/health');
    assert.equal(response.status, expectedStatus);
    assert.equal(JSON.parse(response.body).status, expectedStatus === 200 ? 'ok' : 'degraded');
  });
});

test('health reports unavailable when SQLite cannot be loaded', () => {
  const script = `
    const Module = require('node:module');
    const originalLoad = Module._load;
    Module._load = function(request, parent, isMain) {
      if (request === 'better-sqlite3') throw new Error('simulated missing SQLite');
      return originalLoad.call(this, request, parent, isMain);
    };
    const app = require('./server');
    const server = app.listen(0, '127.0.0.1', () => {
      require('node:http').get({
        host: '127.0.0.1',
        port: server.address().port,
        path: '/api/health'
      }, response => {
        let body = '';
        response.setEncoding('utf8');
        response.on('data', chunk => { body += chunk; });
        response.on('end', () => {
          process.stdout.write(JSON.stringify({ status: response.statusCode, body }));
          server.close();
        });
      });
    });
  `;
  const result = spawnSync(process.execPath, ['-e', script], {
    cwd: __dirname,
    env: { ...process.env, DATABASE_PATH: ':memory:' },
    encoding: 'utf8'
  });

  assert.equal(result.status, 0, result.stderr);
  const response = JSON.parse(result.stdout);
  assert.equal(response.status, 503);
  assert.match(response.body, /"database":"unavailable"/);
});

test('legacy scan never falls back to an enumerable owner ID', async () => {
  await withServer(async server => {
    const response = await request(server, 'GET', '/scan/1_any-value');
    assert.equal(response.status, 400);
    assert.match(response.body, /não suportado|inválido/i);
  });
});

test('protected API routes require a bearer token', async () => {
  await withServer(async server => {
    const response = await request(server, 'GET', '/api/owners');
    assert.equal(response.status, 401);
  });
});

test('vercel configuration rejects an ephemeral SQLite path', () => {
  const result = spawnSync(process.execPath, ['-e',
    "process.stdout.write(JSON.stringify(require('./db').databaseStatus()))"
  ], {
    cwd: __dirname,
    env: {
      ...process.env,
      VERCEL: '1',
      DATABASE_PATH: '',
      ALLOW_EPHEMERAL_DATABASE: 'false'
    },
    encoding: 'utf8'
  });

  assert.equal(result.status, 0);
  assert.deepEqual(JSON.parse(result.stdout), {
    available: false,
    reason: 'Configure DATABASE_PATH persistente antes de habilitar o SQLite na Vercel.'
  });
});

test('login uses the same response for unknown user and wrong password', async (t) => {
  try {
    require('./db').getDatabase();
  } catch (_) {
    t.skip('SQLite indisponível neste ambiente');
    return;
  }
  await withServer(async server => {
    const username = `porteiro_${Date.now()}`;
    const password = 'senha-segura-123';

    const registered = await request(server, 'POST', '/api/register', { username, password });
    assert.equal(registered.status, 201);

    const wrongPassword = await request(server, 'POST', '/api/login', {
      username,
      password: 'senha-errada-123'
    });
    const unknownUser = await request(server, 'POST', '/api/login', {
      username: `${username}_inexistente`,
      password
    });

    assert.equal(wrongPassword.status, 401);
    assert.equal(unknownUser.status, 401);
    assert.deepEqual(JSON.parse(wrongPassword.body), JSON.parse(unknownUser.body));

    const success = await request(server, 'POST', '/api/login', { username, password });
    assert.equal(success.status, 200);
    assert.equal(typeof JSON.parse(success.body).token, 'string');
  });
});

test('in-memory SQLite is not treated as persistent on Vercel', () => {
  const result = spawnSync(process.execPath, ['-e',
    "process.stdout.write(JSON.stringify(require('./db').databaseStatus()))"
  ], {
    cwd: __dirname,
    env: {
      ...process.env,
      VERCEL: '1',
      DATABASE_PATH: ':memory:',
      ALLOW_EPHEMERAL_DATABASE: 'false'
    },
    encoding: 'utf8'
  });

  assert.equal(result.status, 0);
  assert.equal(JSON.parse(result.stdout).available, false);
});

test('landing page enforces strict script-src CSP and serves external app.js', async () => {
  await withServer(async server => {
    const landing = await request(server, 'GET', '/');
    assert.equal(landing.status, 200);
    const csp = landing.headers['content-security-policy'] || '';
    assert.match(csp, /script-src 'self'(?:;|$)/);
    assert.doesNotMatch(csp, /script-src[^;]*'unsafe-inline'/);
    assert.doesNotMatch(landing.body, /<script>/i);

    const script = await request(server, 'GET', '/app.js');
    assert.equal(script.status, 200);
    assert.match(script.body, /data-action/);
  });
});

test('app.js WebCrypto QR v2 payload decrypts in qrCrypto and escapeCsvCell neutralizes formulas', async () => {
  const { webcrypto, generateKeyPairSync } = require('node:crypto');
  const { createQrDecryptor } = require('./qrCrypto');
  const { publicKey, privateKey } = generateKeyPairSync('rsa', { modulusLength: 2048 });
  const publicDerBase64 = publicKey.export({ type: 'spki', format: 'der' }).toString('base64');
  const privatePem = privateKey.export({ type: 'pkcs8', format: 'pem' });

  const appJsSource = fs.readFileSync(path.join(__dirname, '..', 'app.js'), 'utf8')
    .replace(
      /const QR_PUBLIC_KEY_DER_BASE64 =\s*"[^"]+";/,
      `const QR_PUBLIC_KEY_DER_BASE64 = "${publicDerBase64}";`
    );

  const sandbox = {
    window: {
      crypto: webcrypto,
      location: { protocol: 'https:', origin: 'https://porteiro-inteligente-2026.vercel.app' },
      addEventListener: () => {}
    },
    document: {
      addEventListener: () => {},
      getElementById: () => null,
      querySelector: () => null,
      querySelectorAll: () => []
    },
    navigator: {},
    TextEncoder,
    Uint8Array,
    atob: b64 => Buffer.from(b64, 'base64').toString('binary'),
    btoa: bin => Buffer.from(bin, 'binary').toString('base64'),
    encodeURIComponent,
    setTimeout: () => 0,
    clearTimeout: () => {},
    setInterval: () => 0
  };
  vm.createContext(sandbox);
  vm.runInContext(appJsSource, sandbox);

  const generatedUrl = await sandbox.buildHybridQrV2Url({
    ownerId: 1,
    phone: '11999998888',
    name: 'Morador Web',
    isOffline: true,
    offlineMessage: 'Deixar na portaria'
  });
  assert.ok(generatedUrl && generatedUrl.startsWith('https://porteiro-inteligente-2026.vercel.app/scan/v2.1.'));

  const envelope = generatedUrl.split('/scan/')[1];
  const { decryptPayload } = createQrDecryptor({ qrPrivateKey: privatePem, legacyEncryptionKey: null });
  const decrypted = decryptPayload(envelope);
  assert.ok(decrypted);
  assert.equal(decrypted.ownerId, 1);
  assert.equal(decrypted.phone, '11999998888');
  assert.equal(decrypted.name, 'Morador Web');
  assert.equal(decrypted.isOffline, true);
  assert.equal(decrypted.offlineMessage, 'Deixar na portaria');

  assert.equal(sandbox.escapeCsvCell('=HYPERLINK("http://evil")'), `"'=HYPERLINK(""http://evil"")"`);
  assert.equal(sandbox.escapeCsvCell('+11999998888'), `"'+11999998888"`);
  assert.equal(sandbox.escapeCsvCell('Carlos Lima'), `"Carlos Lima"`);
});

test('vercel.json global headers and root package-lock.json stay aligned with backend', () => {
  const rootDir = path.join(__dirname, '..');
  const vercelConfig = JSON.parse(fs.readFileSync(path.join(rootDir, 'vercel.json'), 'utf8'));
  const globalRule = vercelConfig.headers.find(rule => rule.source === '/(.*)');
  assert.ok(globalRule, 'Expected global /(.*) security header rule in vercel.json');
  const headerKeys = new Set(globalRule.headers.map(h => h.key.toLowerCase()));
  for (const required of ['x-content-type-options', 'x-frame-options', 'referrer-policy', 'permissions-policy']) {
    assert.ok(headerKeys.has(required), `Missing ${required} in vercel.json`);
  }

  const rootPkg = JSON.parse(fs.readFileSync(path.join(rootDir, 'package.json'), 'utf8'));
  const backendPkg = JSON.parse(fs.readFileSync(path.join(__dirname, 'package.json'), 'utf8'));
  const rootLock = JSON.parse(fs.readFileSync(path.join(rootDir, 'package-lock.json'), 'utf8'));
  const backendLock = JSON.parse(fs.readFileSync(path.join(__dirname, 'package-lock.json'), 'utf8'));

  assert.deepEqual(rootPkg.dependencies, backendPkg.dependencies);
  assert.deepEqual(rootLock.packages[''].dependencies, backendLock.packages[''].dependencies);
});
