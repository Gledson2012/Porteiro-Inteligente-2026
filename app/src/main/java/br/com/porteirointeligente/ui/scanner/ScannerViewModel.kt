package br.com.porteirointeligente.ui.scanner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.porteirointeligente.BuildConfig
import br.com.porteirointeligente.data.repository.OwnerRepository
import br.com.porteirointeligente.util.CryptoUtil
import com.google.gson.JsonParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ScannerViewModel @Inject constructor(
    private val ownerRepository: OwnerRepository,
    private val cryptoUtil: CryptoUtil
) : ViewModel() {

    private val _uiEvent = MutableSharedFlow<ScannerUiEvent>()
    val uiEvent: SharedFlow<ScannerUiEvent> = _uiEvent

    fun onQrCodeDetected(content: String) {
        viewModelScope.launch {
            var finalUrl: String? = null
            var targetOwnerId: Long? = null
            var checkLocalOwnerStatus = false

            when {
                // ============================================================
                // FORMATO QR V2
                // URL com identificador do morador e payload híbrido criptografado
                // Suporta tanto o domínio legado web.app quanto o novo vercel.app
                // ============================================================
                content.startsWith("https://porteiro-inteligente.web.app/scan/") ||
                content.startsWith("https://project-v6x0x.vercel.app/scan/") ||
                content.startsWith(BuildConfig.PUBLIC_SCAN_BASE) -> {
                    val idPart = when {
                        content.startsWith("https://porteiro-inteligente.web.app/scan/") -> {
                            content.substringAfter("https://porteiro-inteligente.web.app/scan/")
                        }
                        content.startsWith("https://project-v6x0x.vercel.app/scan/") -> {
                            content.substringAfter("https://project-v6x0x.vercel.app/scan/")
                        }
                        else -> {
                            content.substringAfter(BuildConfig.PUBLIC_SCAN_BASE)
                        }
                    }
                    
                    // O app não guarda a chave privada do QR. Só usamos o cadastro
                    // local quando o conteúdo inteiro bate com o QR salvo; caso
                    // contrário, encaminhamos a URL para o backend validar.
                    val ownerId = if (idPart.startsWith("v2.")) {
                        idPart.split('.', limit = 3).getOrNull(1)?.toLongOrNull()
                    } else {
                        idPart.substringBefore("_").toLongOrNull()
                    }
                    if (ownerId != null) {
                        val owner = ownerRepository.getOwnerById(ownerId)
                        if (owner != null && owner.qrCodePayload == content) {
                            targetOwnerId = ownerId
                            checkLocalOwnerStatus = true
                            val formattedPhone = formatBrazilWhatsAppPhone(owner.telefone)
                            finalUrl = "https://wa.me/$formattedPhone?text=Olá,%20sou%20o%20entregador%20e%20estou%20na%20portaria."
                        } else if (idPart.isNotBlank()) {
                            finalUrl = content
                        }
                    } else if (idPart.isNotBlank()) {
                        // Outro aparelho ou QR legado: encaminha ao backend.
                        finalUrl = content
                    }
                }

                // ============================================================
                // FORMATO LEGADO 1: wa.me (texto puro, sem criptografia)
                // ============================================================
                content.startsWith("https://wa.me/") -> {
                    val validWhatsAppLink = Regex(
                        "^https://wa\\.me/\\d{10,15}(?:\\?.*)?$"
                    ).matches(content)
                    if (validWhatsAppLink) {
                        finalUrl = content
                        targetOwnerId = null // Link direto não é associado a morador local.
                    }
                }

                // ============================================================
                // FORMATO LEGADO 2: Criptografado (AES/GCM no Android Keystore)
                // Mantido para compatibilidade com QR Codes antigos
                // ============================================================
                content.startsWith("https://porteirointeligente.com/scan?data=") -> {
                    val encryptedData = content.substringAfter("https://porteirointeligente.com/scan?data=")
                    val decryptedJson = cryptoUtil.decrypt(encryptedData)
                    if (decryptedJson != null) {
                        try {
                            val json = JsonParser.parseString(decryptedJson).asJsonObject
                            val rawPhone = json.get("phone").asString
                            val phone = formatBrazilWhatsAppPhone(rawPhone)
                            finalUrl = "https://wa.me/$phone?text=Olá,%20sou%20o%20entregador%20e%20estou%20na%20portaria."
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                }
            }

            if (finalUrl == null) {
                _uiEvent.emit(ScannerUiEvent.InvalidQrCode)
                return@launch
            }

            // Verifica status offline do proprietário
            val owner = if (checkLocalOwnerStatus && targetOwnerId != null) {
                ownerRepository.getOwnerById(targetOwnerId)
            } else {
                null
            }

            if (owner != null && owner.isCurrentlyOffline()) {
                _uiEvent.emit(ScannerUiEvent.ShowOfflineMessage(owner.offlineMessage, finalUrl))
            } else {
                _uiEvent.emit(ScannerUiEvent.OpenWhatsApp(finalUrl))
            }
        }
    }

    private fun formatBrazilWhatsAppPhone(rawPhone: String): String {
        val digitsOnly = rawPhone.replace(Regex("\\D"), "")
        // Números brasileiros locais (DDD + 8 ou 9 dígitos, inclusive DDD 55/RS)
        // têm até 11 dígitos e precisam do DDI 55; com 12+ dígitos já incluem DDI.
        return if (digitsOnly.length <= 11) "55$digitsOnly" else digitsOnly
    }

    sealed class ScannerUiEvent {
        data class OpenWhatsApp(val url: String) : ScannerUiEvent()
        data class ShowOfflineMessage(val message: String, val url: String) : ScannerUiEvent()
        object InvalidQrCode : ScannerUiEvent()
    }
}
