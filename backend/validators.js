const MAX_SCAN_PAYLOAD_LENGTH = 4096;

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

function optionalText(value, field, maxLength = 256) {
  if (value != null && (typeof value !== 'string' || value.length > maxLength)) {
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
  const optionalFields = [
    ['nomeCondominio', 'Condomínio', 256],
    ['cep', 'CEP', 32],
    ['offlineMessage', 'Mensagem de ausência', 1000]
  ];
  for (const [key, label, maxLength] of optionalFields) {
    const error = optionalText(body[key], label, maxLength);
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
    const error = optionalText(body[key], label, 256);
    if (error) return error;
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

module.exports = {
  MAX_SCAN_PAYLOAD_LENGTH,
  parsePositiveId,
  validateScanPayload,
  validateCredentials,
  validateOwnerInput,
  validateVisitInput,
  integerOrNull
};
