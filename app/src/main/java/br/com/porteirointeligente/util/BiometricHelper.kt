package br.com.porteirointeligente.util

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Utilitário de autenticação biométrica forte vinculada a um [BiometricPrompt.CryptoObject]
 * protegido pelo Android Keystore.
 *
 * A chave exige autenticação biométrica forte a cada uso e é invalidada automaticamente caso
 * novas biometrias sejam cadastradas no dispositivo (API 24+), exigindo novo login por senha
 * para reativar o desbloqueio biométrico.
 */
object BiometricHelper {

    private const val KEY_ALIAS = "porteiro_inteligente_biometric_key"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private val CHALLENGE_BYTES = "porteiro_inteligente_biometric_auth".toByteArray(StandardCharsets.UTF_8)

    /**
     * Verifica se o aparelho possui sensor biométrico forte suportado e cadastrado.
     */
    fun isBiometricAvailable(context: Context): Boolean {
        val biometricManager = BiometricManager.from(context)
        val canAuth = biometricManager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG
        )
        return canAuth == BiometricManager.BIOMETRIC_SUCCESS
    }

    /**
     * Exibe o diálogo nativo do sistema vinculado a um [BiometricPrompt.CryptoObject].
     * O callback [onSuccess] só é chamado após o Keystore desbloquear e executar o [Cipher].
     */
    fun showBiometricPrompt(
        activity: FragmentActivity,
        title: String = "Acesso Rápido",
        subtitle: String = "Autentique com biometria para entrar",
        negativeButtonText: String = "Usar Senha",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val cipher = when (val prepared = prepareBiometricCipher()) {
            is CipherPreparation.Ready -> prepared.cipher
            CipherPreparation.KeyInvalidated -> {
                onError("Biometria alterada no aparelho. Entre com sua senha para reativar o acesso biométrico.")
                return
            }
            CipherPreparation.Unavailable -> {
                onError("Biometria criptográfica indisponível neste dispositivo. Use sua senha.")
                return
            }
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                if (verifyAuthenticatedCipher(result.cryptoObject?.cipher)) {
                    onSuccess()
                } else {
                    onError("Falha na validação criptográfica da biometria. Use sua senha.")
                }
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                if (errorCode != BiometricPrompt.ERROR_USER_CANCELED && errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                    onError(errString.toString())
                }
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                onError("Biometria não reconhecida. Tente novamente.")
            }
        }

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .setNegativeButtonText(negativeButtonText)
            .build()

        BiometricPrompt(activity, executor, callback)
            .authenticate(promptInfo, BiometricPrompt.CryptoObject(cipher))
    }

    /**
     * Remove a chave biométrica do Keystore. Chamado após login bem-sucedido por senha
     * (permitindo reativar a biometria caso tenha sido invalidada) e na exclusão da conta.
     */
    fun resetKey() {
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) {
                keyStore.deleteEntry(KEY_ALIAS)
            }
        }
    }

    internal fun verifyAuthenticatedCipher(cipher: Cipher?): Boolean {
        if (cipher == null) return false
        return try {
            val encrypted = cipher.doFinal(CHALLENGE_BYTES)
            encrypted.isNotEmpty() && cipher.iv?.isNotEmpty() == true
        } catch (_: Exception) {
            false
        }
    }

    private sealed interface CipherPreparation {
        data class Ready(val cipher: Cipher) : CipherPreparation
        object KeyInvalidated : CipherPreparation
        object Unavailable : CipherPreparation
    }

    private fun prepareBiometricCipher(): CipherPreparation {
        return try {
            val secretKey = getOrCreateBiometricKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            CipherPreparation.Ready(cipher)
        } catch (_: KeyPermanentlyInvalidatedException) {
            // Mantém a chave invalidada até que o usuário confirme a identidade via senha.
            CipherPreparation.KeyInvalidated
        } catch (_: Exception) {
            CipherPreparation.Unavailable
        }
    }

    private fun getOrCreateBiometricKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (keyStore.containsAlias(KEY_ALIAS)) {
            return keyStore.getKey(KEY_ALIAS, null) as SecretKey
        }

        val builder = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            builder.setInvalidatedByBiometricEnrollment(true)
        }

        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE).apply {
            init(builder.build())
        }.generateKey()
    }
}
