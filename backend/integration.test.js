const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const http = require('node:http');
const path = require('node:path');
const crypto = require('node:crypto');

// Fixture gerado pelo OfflineCryptoHelper.kt do app (ver backend/testdata/README.md).
// Ele contém um par de chaves descartável apenas para testes e permite provar que o
// Node decifra um envelope produzido pelo código Kotlin, e não apenas por ele mesmo.
const cryptoFixture = JSON.parse(
  fs.readFileSync(path.join(__dirname, 'testdata', 'qr-v2-kotlin-fixture.json'), 'utf8')
);
if (!cryptoFixture.testOnly) throw new Error('Fixture QR não marcado como testOnly');

process.env.QR_PRIVATE_KEY = cryptoFixture.privateKeyPem;
process.env.SECRET_KEY = 'super-test-secret-with-more-than-32-chars-long';
process.env.ALLOW_EPHEMERAL_DATABASE = 'true';
process.env.DATABASE_PATH = ':memory:';

const app = require('./server.js');
const fixturePublicKeyDerBase64 = cryptoFixture.publicKeyDerBase64;

function base64UrlEncode(buffer) {
  return buffer.toString('base64').replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

function createV2Payload(
  ownerId,
  { phone, name, isOffline, offlineMessage, offlineUntil },
  publicKeyDerBase64Value = fixturePublicKeyDerBase64
) {
  const json = JSON.stringify({
    i: ownerId,
    p: phone,
    n: name || '',
    o: isOffline ? 1 : 0,
    m: offlineMessage || '',
    u: offlineUntil || null
  });

  const aesKey = crypto.randomBytes(32);
  const iv = crypto.randomBytes(12);
  const cipher = crypto.createCipheriv('aes-256-gcm', aesKey, iv);
  const ciphertext = Buffer.concat([cipher.update(json, 'utf8'), cipher.final()]);
  const tag = cipher.getAuthTag();
  const ciphertextWithTag = Buffer.concat([ciphertext, tag]);

  const encryptedKey = crypto.publicEncrypt({
    key: crypto.createPublicKey({
      key: Buffer.from(publicKeyDerBase64Value, 'base64'),
      format: 'der',
      type: 'spki'
    }),
    padding: crypto.constants.RSA_PKCS1_OAEP_PADDING,
    oaepHash: 'sha256'
  }, aesKey);

  return [
    'v2',
    ownerId.toString(),
    base64UrlEncode(encryptedKey),
    base64UrlEncode(iv),
    base64UrlEncode(ciphertextWithTag)
  ].join('.');
}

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
        const contentType = res.headers['content-type'] || '';
        let parsed = responseBody;
        if (contentType.includes('application/json') && responseBody) {
          try { parsed = JSON.parse(responseBody); } catch (_) { parsed = responseBody; }
        }
        resolve({ status: res.statusCode, headers: res.headers, body: parsed });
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

test('QR v2 - Decodifica envelope híbrido RSA/AES e exibe link do WhatsApp', async () => {
  await withServer(async server => {
    const payload = createV2Payload(42, {
      phone: '11987654321',
      name: 'Carlos Oliveira',
      isOffline: false
    });

    const res = await request(server, 'GET', `/scan/${payload}`);
    assert.equal(res.status, 200);
    assert.match(res.body, /wa\.me\/5511987654321/);
    assert.match(res.body, /Carlos/);
  });
});

test('QR v2 - Exibe mensagem de ausência quando morador está offline', async () => {
  await withServer(async server => {
    const payload = createV2Payload(43, {
      phone: '11987654321',
      name: 'Ana Pereira',
      isOffline: true,
      offlineMessage: 'Estou em reunião no momento, favor deixar na portaria.'
    });

    const res = await request(server, 'GET', `/scan/${payload}`);
    assert.equal(res.status, 200);
    assert.match(res.body, /Estou em reunião no momento, favor deixar na portaria\./);
  });
});

test('QR v2 - Ignora modo offline quando offlineUntil está expirado', async () => {
  await withServer(async server => {
    const pastTime = Date.now() - 3600000;
    const payload = createV2Payload(44, {
      phone: '11987654321',
      name: 'Marcos Silva',
      isOffline: true,
      offlineMessage: 'Mensagem antiga expirada',
      offlineUntil: pastTime
    });

    const res = await request(server, 'GET', `/scan/${payload}`);
    assert.equal(res.status, 200);
    // Como expirou, não deve renderizar a mensagem de ausência como offline ativo
    assert.match(res.body, /wa\.me\/5511987654321/);
    assert.doesNotMatch(res.body, /Mensagem antiga expirada/);
  });
});

test('QR v2 - Protege contra XSS fazendo escape do nome e mensagem', async () => {
  await withServer(async server => {
    const payload = createV2Payload(45, {
      phone: '11987654321',
      name: '<script>alert(1)</script>João',
      isOffline: true,
      offlineMessage: '<img src=x onerror=evil()>'
    });

    const res = await request(server, 'GET', `/scan/${payload}`);
    assert.equal(res.status, 200);
    assert.doesNotMatch(res.body, /<script>alert\(1\)<\/script>/);
    assert.doesNotMatch(res.body, /<img src=x/);
    assert.match(res.body, /&lt;script&gt;alert\(1\)&lt;\/script&gt;/);
    assert.match(res.body, /&lt;img src=x/);
  });
});

test('QR v2 - Rejeita payload com ID externo divergente do JSON cifrado', async () => {
  await withServer(async server => {
    const validPayload = createV2Payload(50, { phone: '11987654321', name: 'Teste' });
    const parts = validPayload.split('.');
    parts[1] = '999'; // Forja ID diferente no prefixo
    const tamperedPayload = parts.join('.');

    const res = await request(server, 'GET', `/scan/${tamperedPayload}`);
    assert.equal(res.status, 400);
    assert.match(res.body, /QR Code inv&#225;lido|QR Code inválido/);
  });
});

test('QR v2 - Preserva DDI 55 em números do DDD 55 (RS) e não duplica quando já possui DDI', async () => {
  await withServer(async server => {
    const ddd55Payload = createV2Payload(52, {
      phone: '55991234567',
      name: 'Morador RS',
      isOffline: false
    });
    const resDdd55 = await request(server, 'GET', `/scan/${ddd55Payload}`);
    assert.equal(resDdd55.status, 200);
    assert.match(resDdd55.body, /wa\.me\/5555991234567/);

    const withDdiPayload = createV2Payload(53, {
      phone: '5511987654321',
      name: 'Morador SP',
      isOffline: false
    });
    const resWithDdi = await request(server, 'GET', `/scan/${withDdiPayload}`);
    assert.equal(resWithDdi.status, 200);
    assert.match(resWithDdi.body, /wa\.me\/5511987654321/);
  });
});

test('QR v2 - Rejeita payload quando ownerId está ausente no JSON cifrado', async () => {
  await withServer(async server => {
    const json = JSON.stringify({ p: '11987654321', n: 'Sem ID', o: 0, m: '' });
    const aesKey = crypto.randomBytes(32);
    const iv = crypto.randomBytes(12);
    const cipher = crypto.createCipheriv('aes-256-gcm', aesKey, iv);
    const ciphertextWithTag = Buffer.concat([cipher.update(json, 'utf8'), cipher.final(), cipher.getAuthTag()]);
    const encryptedKey = crypto.publicEncrypt({
      key: crypto.createPublicKey({
        key: Buffer.from(fixturePublicKeyDerBase64, 'base64'),
        format: 'der',
        type: 'spki'
      }),
      padding: crypto.constants.RSA_PKCS1_OAEP_PADDING,
      oaepHash: 'sha256'
    }, aesKey);
    const payload = ['v2', '77', base64UrlEncode(encryptedKey), base64UrlEncode(iv), base64UrlEncode(ciphertextWithTag)].join('.');

    const res = await request(server, 'GET', `/scan/${payload}`);
    assert.equal(res.status, 400);
  });
});

test('QR v2 - Rejeita payload com dados corrompidos', async () => {
  await withServer(async server => {
    const validPayload = createV2Payload(51, { phone: '11987654321', name: 'Teste' });
    const parts = validPayload.split('.');
    parts[4] = parts[4].slice(0, -4) + 'AAAA'; // Adulteração do ciphertext/tag
    const corruptedPayload = parts.join('.');

    const res = await request(server, 'GET', `/scan/${corruptedPayload}`);
    assert.equal(res.status, 400);
    assert.match(res.body, /QR Code inv&#225;lido|QR Code inválido/);
  });
});

test('Segurança - Rotas protegidas recusam acesso sem token Bearer', async () => {
  await withServer(async server => {
    const resOwners = await request(server, 'GET', '/api/owners');
    assert.equal(resOwners.status, 401);

    const resVisits = await request(server, 'GET', '/api/visits');
    assert.equal(resVisits.status, 401);
  });
});

function uniqueUsername(prefix) {
  return `${prefix}_${process.pid}_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;
}

function authHeader(token) {
  return { Authorization: `Bearer ${token}` };
}

async function registerAndLogin(server, username, password = 'SenhaTeste123') {
  const registered = await request(server, 'POST', '/api/register', { username, password });
  assert.equal(registered.status, 201, registered.body);
  const login = await request(server, 'POST', '/api/login', { username, password });
  assert.equal(login.status, 200, login.body);
  return login.body.token;
}

function ownerPayload(overrides = {}) {
  return {
    nome: 'Morador Teste',
    endereco: 'Rua Teste, 1',
    apartamento: '42',
    telefone: '11999998888',
    ...overrides
  };
}

function visitPayload(overrides = {}) {
  return {
    ownerId: 1,
    nome: 'Visitante Teste',
    apartamento: '42',
    telefone: '11988887777',
    motivo: 'Entrega',
    status: 'ENTRADA_REGISTRADA',
    ...overrides
  };
}

test('QR v2 - decifra envelope gerado pelo OfflineCryptoHelper do Android', async () => {
  const cases = Object.fromEntries(cryptoFixture.cases.map(c => [c.label, c]));
  const online = cases['online'];
  const offline = cases['offline-ativa'];
  const expired = cases['offline-expirada'];

  for (const c of cryptoFixture.cases) {
    assert.equal(c.payload.split('.')[0], 'v2');
    assert.equal(c.payload.split('.')[1], String(c.ownerId));
  }

  await withServer(async server => {
    const resOnline = await request(server, 'GET', `/scan/${online.payload}`);
    assert.equal(resOnline.status, 200);
    assert.match(resOnline.body, /Maria Oliveira/);
    assert.match(resOnline.body, /wa\.me\/5511999998888/);
    assert.doesNotMatch(resOnline.body, /MORADOR INDISPONÍVEL/);

    const resOffline = await request(server, 'GET', `/scan/${offline.payload}`);
    assert.equal(resOffline.status, 200);
    assert.match(resOffline.body, /Joao Souza/);
    assert.match(resOffline.body, /Deixar a encomenda na portaria/);
    assert.match(resOffline.body, /MORADOR INDISPONÍVEL/);

    const resExpired = await request(server, 'GET', `/scan/${expired.payload}`);
    assert.equal(resExpired.status, 200);
    assert.match(resExpired.body, /Carlos Lima/);
    assert.match(resExpired.body, /wa\.me\/5511977776666/);
    assert.doesNotMatch(resExpired.body, /Mensagem que deve expirar/);
  });
});

test('QR v2 - rejeita envelope Kotlin adulterado na rota pública', async () => {
  const online = cryptoFixture.cases.find(c => c.label === 'online');
  const parts = online.payload.split('.');
  parts[4] = parts[4].slice(0, -4) + 'AAAA';

  await withServer(async server => {
    const res = await request(server, 'GET', `/scan/${parts.join('.')}`);
    assert.equal(res.status, 400);
    assert.match(res.body, /QR Code inválido|QR Code inv&#225;lido/i);
  });
});

test('CRUD e ownership: usuários não acessam dados de outros', async () => {
  await withServer(async server => {
    const tokenA = await registerAndLogin(server, uniqueUsername('dono_a'));
    const tokenB = await registerAndLogin(server, uniqueUsername('dono_b'));

    const postOwner = (token, body) => request(server, 'POST', '/api/owners', body, authHeader(token));
    const putOwner = (token, id, body) => request(server, 'PUT', `/api/owners/${id}`, body, authHeader(token));
    const deleteOwner = (token, id) => request(server, 'DELETE', `/api/owners/${id}`, undefined, authHeader(token));
    const getOwners = token => request(server, 'GET', '/api/owners', undefined, authHeader(token));

    const postVisit = (token, body) => request(server, 'POST', '/api/visits', body, authHeader(token));
    const putVisit = (token, id, body) => request(server, 'PUT', `/api/visits/${id}`, body, authHeader(token));
    const deleteVisit = (token, id) => request(server, 'DELETE', `/api/visits/${id}`, undefined, authHeader(token));
    const getVisits = token => request(server, 'GET', '/api/visits', undefined, authHeader(token));

    const ownerA = await postOwner(tokenA, ownerPayload({ nome: 'Alice A', dataCadastro: 1700000000000 }));
    const ownerA2 = await postOwner(tokenA, ownerPayload({ nome: 'Alice B' }));
    const ownerB = await postOwner(tokenB, ownerPayload({ nome: 'Bob B' }));
    assert.equal(ownerA.status, 201);
    assert.equal(ownerA2.status, 201);
    assert.equal(ownerB.status, 201);

    const updatedOwnerA = await putOwner(tokenA, ownerA.body.id, ownerPayload({ nome: 'Alice Atualizada' }));
    assert.equal(updatedOwnerA.status, 200);
    const ownersAfterPut = await getOwners(tokenA);
    assert.equal(
      ownersAfterPut.body.find(o => o.id === ownerA.body.id)?.dataCadastro,
      1700000000000
    );

    const visit = await postVisit(
      tokenA,
      visitPayload({ ownerId: ownerA.body.id, nome: 'Visitante 1', dataEntrada: 1700000001000, placa: 'abc1d23' })
    );
    assert.equal(visit.status, 201);
    const visitId = visit.body.id;

    const ownersA = await getOwners(tokenA);
    assert.equal(ownersA.status, 200);
    assert.ok(ownersA.body.some(o => o.id === ownerA.body.id));
    assert.ok(ownersA.body.some(o => o.id === ownerA2.body.id));

    const visitsA = await getVisits(tokenA);
    assert.equal(visitsA.status, 200);
    assert.ok(visitsA.body.some(v => v.id === visitId && v.ownerId === ownerA.body.id));

    const ownersB = await getOwners(tokenB);
    assert.ok(!ownersB.body.some(o => o.id === ownerA.body.id));
    const visitsB = await getVisits(tokenB);
    assert.ok(!visitsB.body.some(v => v.id === visitId));

    const putOwnerByB = await putOwner(tokenB, ownerA.body.id, ownerPayload({ nome: 'Hackeado' }));
    assert.equal(putOwnerByB.status, 404);
    const deleteOwnerByB = await deleteOwner(tokenB, ownerA.body.id);
    assert.equal(deleteOwnerByB.status, 404);

    const visitByB = await postVisit(tokenB, visitPayload({ ownerId: ownerA.body.id }));
    assert.equal(visitByB.status, 403);

    const putVisitByB = await putVisit(tokenB, visitId, visitPayload({ ownerId: ownerA.body.id }));
    assert.equal(putVisitByB.status, 404);
    const deleteVisitByB = await deleteVisit(tokenB, visitId);
    assert.equal(deleteVisitByB.status, 404);

    const movedVisit = await putVisit(
      tokenA,
      visitId,
      visitPayload({ ownerId: ownerA2.body.id, nome: 'Visitante 2', placa: 'xyz9k88' })
    );
    assert.equal(movedVisit.status, 200);
    const visitsAfterMove = await getVisits(tokenA);
    const movedVisitRecord = visitsAfterMove.body.find(v => v.id === visitId);
    assert.ok(movedVisitRecord && movedVisitRecord.ownerId === ownerA2.body.id);
    assert.equal(movedVisitRecord.dataEntrada, 1700000001000);
    assert.equal(movedVisitRecord.placa, 'XYZ9K88');

    const putVisitToB = await putVisit(
      tokenA,
      visitId,
      visitPayload({ ownerId: ownerB.body.id, nome: 'Visitante 3' })
    );
    assert.equal(putVisitToB.status, 403);

    const deleteOwnerA2 = await deleteOwner(tokenA, ownerA2.body.id);
    assert.equal(deleteOwnerA2.status, 200);
    const visitsAfterCascade = await getVisits(tokenA);
    assert.ok(!visitsAfterCascade.body.some(v => v.id === visitId));

    const ownersAFinal = await getOwners(tokenA);
    assert.ok(ownersAFinal.body.some(o => o.id === ownerA.body.id));
    assert.ok(!ownersAFinal.body.some(o => o.id === ownerA2.body.id));
    const ownersBFinal = await getOwners(tokenB);
    assert.ok(ownersBFinal.body.some(o => o.id === ownerB.body.id));
  });
});

test('Validação de limites: rejeita nomeCondominio/cep longos, placa longa e status inválido', async () => {
  await withServer(async server => {
    const token = await registerAndLogin(server, uniqueUsername('validacao'));
    const headers = authHeader(token);

    const longCondo = await request(
      server,
      'POST',
      '/api/owners',
      ownerPayload({ nomeCondominio: 'A'.repeat(257) }),
      headers
    );
    assert.equal(longCondo.status, 400);

    const longCep = await request(
      server,
      'POST',
      '/api/owners',
      ownerPayload({ cep: '1'.repeat(33) }),
      headers
    );
    assert.equal(longCep.status, 400);

    const owner = await request(server, 'POST', '/api/owners', ownerPayload(), headers);
    assert.equal(owner.status, 201);

    const invalidStatus = await request(
      server,
      'POST',
      '/api/visits',
      visitPayload({ ownerId: owner.body.id, status: 'INVALIDO' }),
      headers
    );
    assert.equal(invalidStatus.status, 400);

    const longPlate = await request(
      server,
      'POST',
      '/api/visits',
      visitPayload({ ownerId: owner.body.id, placa: 'A'.repeat(17) }),
      headers
    );
    assert.equal(longPlate.status, 400);
  });
});
