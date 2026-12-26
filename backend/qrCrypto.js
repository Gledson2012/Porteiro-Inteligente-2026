const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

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

function createQrDecryptor({ qrPrivateKey, legacyEncryptionKey }) {
  function decryptHybridPayload(text) {
    if (!qrPrivateKey || !String(text).startsWith('v2.')) return null;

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
          key: qrPrivateKey,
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

    if (!legacyEncryptionKey) return null;
    const payload = decodeBase64Url(text);

    // Compatibilidade: AES-GCM com IV aleatório emitido por uma versão anterior.
    try {
      if (payload.length <= GCM_IV_LENGTH + GCM_TAG_LENGTH) throw new Error('Payload GCM inválido');
      const iv = payload.subarray(0, GCM_IV_LENGTH);
      const authTag = payload.subarray(payload.length - GCM_TAG_LENGTH);
      const ciphertext = payload.subarray(GCM_IV_LENGTH, payload.length - GCM_TAG_LENGTH);
      const decipher = crypto.createDecipheriv(
        'aes-256-gcm',
        Buffer.from(legacyEncryptionKey, 'utf8'),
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
        Buffer.from(legacyEncryptionKey, 'utf8'),
        Buffer.from(LEGACY_ENCRYPTION_IV, 'utf8')
      );
      const decrypted = Buffer.concat([decipher.update(payload), decipher.final()]).toString('utf8');
      const json = JSON.parse(decrypted);
      return normalizePayload({ ...json, u: null });
    } catch (_) {
      return null;
    }
  }

  return { decryptHybridPayload, decryptPayload };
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

module.exports = {
  loadQrPrivateKey,
  createQrDecryptor,
  escapeHtml,
  formatBrazilWhatsAppPhone
};
