# Fixture criptográfico gerado pelo app

`qr-v2-kotlin-fixture.json` contém envelopes QR v2 gerados pela classe real
`OfflineCryptoHelper.encryptOwnerData` do app Android (Kotlin), não por uma
reimplementação Node.

## Para que serve

O `integration.test.js` usa este fixture para provar que o backend Node decifra um
envelope produzido pelo código Kotlin e o renderiza corretamente no `/scan`. Ele também
cobre o caso offline ativo e o expirado.

## Aviso importante

O fixture inclui um par de chaves RSA **descartável, apenas para testes**. A chave
privada aqui não corresponde a `QR_PRIVATE_KEY` de produção e não deve ser usada para
nada além desta suíte. O marcador `testOnly: true` existe para deixar isso explícito.

O teste valida o codec (formato `v2.id.chave.iv.ciphertext+tag`, OAEP SHA-256/MGF1-SHA256,
AES-256-GCM, posição da tag e confirmação do ID). Ele não substitui a verificação de que
a chave pública embarcada no app corresponde à chave privada configurada no backend —
isso é uma checagem de deploy/operação.

## Como foi gerado

1. Compilou-se `Base64Url.kt` e `OfflineCryptoHelper.kt` do app com o kotlinc 2.4.0.
2. Um `main` de teste gerou um par RSA-2048 e chamou
   `encryptOwnerData(...)` com `publicKeyDerBase64` da chave pública desse par.
3. Os três casos (online, offline ativa, offline expirada) foram gravados em JSON.

Se o algoritmo ou o formato mudarem, regenere o fixture com a classe atual e atualize o
teste. O teste unitário JVM `OfflineCryptoHelperRoundTripTest` continua cobrindo o caminho
app → app com um par gerado em tempo de execução.