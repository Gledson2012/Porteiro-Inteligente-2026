const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');
const { spawnSync } = require('node:child_process');

process.env.SECRET_KEY='rate-limit-test-secret-with-32-chars-min';
process.env.DATABASE_PATH=':memory:';
process.env.ALLOW_EPHEMERAL_DATABASE='true';
process.env.NODE_ENV='test';
process.env.AUTH_RATE_LIMIT_MAX=3
process.env.TRUST_PROXY='1';
delete process.env.QR_PRIVATE_KEY;

const app = require('./server.js');

function request(server, method, path, body, headers = {}) {
  return new Promise((resolve, reject) => {
    const payload = body === undefined ? '' : JSON.stringify(body);
    const reqHeaders = { ...headers };
    if (body !== undefined) {
      reqHeaders['content-type'] = 'application/json';
      reqHeaders['content-length'] = Buffer.byteLength(payload);
    }
    const req = http.request({
      host: '127.0.0.1',
      port: server.address().port,
      path,
      method,
      headers: reqHeaders
    }, res => {
      let responseBody = '';
      res.setEncoding('utf8');
      res.on('data', chunk => { responseBody += chunk; });
      res.on('end', () => {
        let parsed = responseBody;
        if (res.headers['content-type']?.includes('application/json') && responseBody) {
          try { parsed = JSON.parse(responseBody); } catch (_) { parsed = responseBody; }
        }
        resolve({ status: res.statusCode, body: parsed });
      });
    });
    req.on('error', reject);
    if (payload) req.write(payload);
    req.end();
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

test('na Vercel o proxy é confiável por padrão', () => {
  const result = spawnSync(process.execPath, ['-e', `
    process.env.VERCEL = '1';
    delete process.env.TRUST_PROXY;
    process.env.SECRET_KEY = 'rate-limit-test-secret-with-32-chars-min';
    const app = require('./server.js');
    process.stdout.write(String(app.get('trust proxy')));
  `], {
    cwd: __dirname,
    env: { ...process.env, VERCEL: '1' },
    encoding: 'utf8'
  });

  assert.equal(result.status, 0, result.stderr);
  assert.equal(result.stdout.trim(), '1');
});

test('limite de login por IP e chave independente por cliente', async () => {
  await withServer(async server => {
    const username = `limite_${Date.now()}`;
    const password = 'SenhaTeste123';

    const registered = await request(
      server,
      'POST',
      '/api/register',
      { username, password },
      { 'x-forwarded-for': '9.9.9.9' }
    );
    assert.equal(registered.status, 201, registered.body);

    // 3 tentativas são permitidas no IP 1.1.1.1; a 4ª deve ser bloqueada.
    for (let i = 0; i < 3; i += 1) {
      const failed = await request(
        server,
        'POST',
        '/api/login',
        { username, password: 'senha-errada' },
        { 'x-forwarded-for': '1.1.1.1' }
      );
      assert.equal(failed.status, 401);
    }

    const blocked = await request(
      server,
      'POST',
      '/api/login',
      { username, password: 'senha-errada' },
      { 'x-forwarded-for': '1.1.1.1' }
    );
    assert.equal(blocked.status, 429);
    assert.ok(blocked.body.error);

    // Outro IP não herda a cota do primeiro.
    const otherIp = await request(
      server,
      'POST',
      '/api/login',
      { username, password: 'senha-errada' },
      { 'x-forwarded-for': '2.2.2.2' }
    );
    assert.equal(otherIp.status, 401);

    const ok = await request(
      server,
      'POST',
      '/api/login',
      { username, password },
      { 'x-forwarded-for': '2.2.2.2' }
    );
    assert.equal(ok.status, 200);
    assert.equal(typeof ok.body.token, 'string');
  });
});