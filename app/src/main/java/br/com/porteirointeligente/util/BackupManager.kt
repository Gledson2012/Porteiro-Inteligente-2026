package br.com.porteirointeligente.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import br.com.porteirointeligente.BuildConfig
import br.com.porteirointeligente.data.local.LocalDataStore
import br.com.porteirointeligente.data.repository.OwnerRepository
import br.com.porteirointeligente.data.repository.VisitRepository
import br.com.porteirointeligente.data.local.entity.OwnerEntity
import br.com.porteirointeligente.data.local.entity.VisitEntity
import br.com.porteirointeligente.domain.model.Owner
import br.com.porteirointeligente.domain.model.Visit
import br.com.porteirointeligente.domain.model.VisitStatus
import com.google.gson.GsonBuilder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.*
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ownerRepository: OwnerRepository,
    private val visitRepository: VisitRepository,
    private val cryptoUtil: CryptoUtil,
    private val localDataStore: LocalDataStore
) {
    private val gson = GsonBuilder().setPrettyPrinting().create()

    data class BackupData(
        val version: Int = 2,
        val exportDate: String = "",
        val owner: Owner? = null,
        val owners: List<Owner>? = emptyList(),
        val visits: List<Visit>? = emptyList()
    )

    suspend fun generateBackupAndShare(passphrase: String) {
        require(passphrase.length >= MIN_PASSPHRASE_LENGTH) {
            "A senha do backup deve ter no mínimo $MIN_PASSPHRASE_LENGTH caracteres"
        }

        val owners = ownerRepository.observeAllOwners().first()
        val visits = visitRepository.observeAllVisits().first()

        val backup = BackupData(
            exportDate = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date()),
            owner = owners.firstOrNull(),
            owners = owners,
            visits = visits
        )

        val jsonString = gson.toJson(backup)
        val encryptedBackup = PortableBackupCrypto.encrypt(jsonString, passphrase)
            ?: throw IllegalStateException("Não foi possível criptografar o backup")
        val fileName = "Backup_Porteiro_${SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())}.pib"
        val backupsDir = File(context.cacheDir, "backups").apply { mkdirs() }
        val file = File(backupsDir, fileName)

        try {
            FileOutputStream(file).use { it.write(encryptedBackup.toByteArray(StandardCharsets.UTF_8)) }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_SUBJECT, "Backup Porteiro Inteligente")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(intent, "Salvar Backup")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)

        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }

    /**
     * Restaura os dados a partir de um arquivo de backup JSON selecionado.
     */
    suspend fun restoreBackup(uri: Uri, passphrase: String? = null): Boolean {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return false
            val reader = BufferedReader(InputStreamReader(inputStream))
            val jsonString = reader.use { it.readText() }

            val decryptedJson = when {
                jsonString.startsWith(PortableBackupCrypto.PREFIX_V3) ||
                    jsonString.startsWith(PortableBackupCrypto.PREFIX_V2) -> {
                    PortableBackupCrypto.decrypt(jsonString, passphrase) ?: return false
                }
                else -> {
                    // Compatibilidade com backups antigos do mesmo aparelho e JSON legado.
                    cryptoUtil.decrypt(jsonString)
                        ?: jsonString.takeIf { it.trimStart().startsWith("{") }
                        ?: return false
                }
            }
            val rawBackup = gson.fromJson(decryptedJson, RawBackupData::class.java) ?: return false
            val rawVisits = rawBackup.visits ?: return false

            val rawOwners = if ((rawBackup.version ?: 1) >= 2 && !rawBackup.owners.isNullOrEmpty()) {
                rawBackup.owners
            } else {
                rawBackup.owner?.let { listOf(it) } ?: emptyList()
            }

            val ownersToRestore = rawOwners.map { raw ->
                val parsed = raw?.toValidOwner() ?: return false
                sanitizeRestoredOwner(parsed)
            }
            val validOwnerIds = ownersToRestore.mapNotNull { owner ->
                owner.id.takeIf { it > 0L }
            }.toSet()
            val visitsToRestore = rawVisits.map { raw ->
                val parsed = raw?.toValidVisit() ?: return false
                parsed.copy(ownerId = parsed.ownerId?.takeIf { it in validOwnerIds })
            }

            // A substituição ocorre em uma única transação; falhas não apagam o banco atual.
            localDataStore.replaceAll(
                owners = ownersToRestore.map(OwnerEntity::fromDomain),
                visits = visitsToRestore.map(VisitEntity::fromDomain)
            )

            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private data class RawBackupData(
        val version: Int? = null,
        val exportDate: String? = null,
        val owner: RawOwner? = null,
        val owners: List<RawOwner?>? = null,
        val visits: List<RawVisit?>? = null
    )

    private data class RawOwner(
        val id: Long? = null,
        val nome: String? = null,
        val nomeCondominio: String? = null,
        val endereco: String? = null,
        val cep: String? = null,
        val apartamento: String? = null,
        val telefone: String? = null,
        val photoUri: String? = null,
        val qrCodePayload: String? = null,
        val dataCadastro: Long? = null,
        val isOffline: Boolean? = null,
        val offlineMessage: String? = null,
        val offlineUntil: Long? = null
    ) {
        fun toValidOwner(): Owner? {
            val validNome = nome?.takeIf { it.isNotBlank() && it.length <= 256 } ?: return null
            val validEndereco = endereco?.takeIf { it.length <= 512 } ?: return null
            val validApartamento = apartamento?.takeIf { it.length <= 128 } ?: return null
            val validTelefone = telefone?.takeIf { it.isNotBlank() && it.length <= 64 } ?: return null
            val validQr = qrCodePayload?.takeIf { it.length <= 4096 } ?: ""
            return Owner(
                id = id?.takeIf { it >= 0L } ?: 0L,
                nome = validNome,
                nomeCondominio = nomeCondominio?.take(256) ?: "",
                endereco = validEndereco,
                cep = cep?.take(32) ?: "",
                apartamento = validApartamento,
                telefone = validTelefone,
                photoUri = photoUri?.take(4096),
                qrCodePayload = validQr,
                dataCadastro = dataCadastro ?: System.currentTimeMillis(),
                isOffline = isOffline ?: false,
                offlineMessage = offlineMessage?.take(1000) ?: "",
                offlineUntil = offlineUntil
            )
        }
    }

    private data class RawVisit(
        val id: Long? = null,
        val ownerId: Long? = null,
        val nome: String? = null,
        val documento: String? = null,
        val apartamento: String? = null,
        val telefone: String? = null,
        val motivo: String? = null,
        val dataEntrada: Long? = null,
        val dataSaida: Long? = null,
        val status: String? = null,
        val placa: String? = null
    ) {
        fun toValidVisit(): Visit? {
            val validNome = nome?.takeIf { it.isNotBlank() && it.length <= 256 } ?: return null
            val validApartamento = apartamento?.takeIf { it.isNotBlank() && it.length <= 128 } ?: return null
            val validDataEntrada = dataEntrada?.takeIf { it > 0L } ?: return null
            val rawStatus = status
            val validStatus = if (rawStatus == null) {
                VisitStatus.ENTRADA_REGISTRADA
            } else {
                runCatching { VisitStatus.valueOf(rawStatus) }.getOrNull() ?: return null
            }
            return Visit(
                id = id?.takeIf { it >= 0L } ?: 0L,
                ownerId = ownerId?.takeIf { it > 0L },
                nome = validNome,
                documento = documento?.take(256) ?: "",
                apartamento = validApartamento,
                telefone = telefone?.take(64) ?: "",
                motivo = motivo?.take(256) ?: "",
                dataEntrada = validDataEntrada,
                dataSaida = dataSaida?.takeIf { it > 0L },
                status = validStatus,
                placa = placa?.trim()?.takeIf { it.isNotBlank() }?.take(16)
            )
        }
    }

    private fun sanitizeRestoredOwner(owner: Owner): Owner {
        val safePhotoUri = owner.photoUri?.takeIf { PhotoSaver.hasInternalPhoto(context, it) }
        val embeddedQrOwnerId = extractV2OwnerId(owner.qrCodePayload)
        val needsFreshQr = owner.id > 0L && (
            owner.qrCodePayload.isBlank() ||
                (embeddedQrOwnerId != null && embeddedQrOwnerId != owner.id)
            )
        val safeQrPayload = if (needsFreshQr) {
            OfflineCryptoHelper.encryptOwnerData(
                ownerId = owner.id,
                phone = owner.telefone,
                name = owner.nome,
                isOffline = owner.isOffline,
                offlineMessage = owner.offlineMessage,
                offlineUntil = owner.offlineUntil
            )?.let { BuildConfig.PUBLIC_SCAN_BASE + it } ?: owner.qrCodePayload
        } else {
            owner.qrCodePayload
        }
        return owner.copy(photoUri = safePhotoUri, qrCodePayload = safeQrPayload)
    }

    private fun extractV2OwnerId(qrCodePayload: String): Long? {
        val scanMarkerIndex = qrCodePayload.indexOf("/scan/v2.")
        val v2Segment = when {
            scanMarkerIndex >= 0 -> qrCodePayload.substring(scanMarkerIndex + "/scan/".length)
            qrCodePayload.startsWith("v2.") -> qrCodePayload
            else -> return null
        }
        return v2Segment.split('.', limit = 3).getOrNull(1)?.toLongOrNull()
    }

    companion object {
        const val MIN_PASSPHRASE_LENGTH = 8
    }
}

/**
 * Formato portátil de backup: PRF explícita (v3), salt e IV aleatórios + AES/GCM derivado
 * de uma senha escolhida pelo usuário. A senha nunca é gravada no dispositivo nem no arquivo.
 */
internal object PortableBackupCrypto {
    const val PREFIX_V3 = "PI_BACKUP_V3:"
    const val PREFIX_V2 = "PI_BACKUP_V2:"
    private const val PRF_SHA256: Byte = 1
    private const val PRF_SHA1: Byte = 2
    private const val SALT_LENGTH = 16
    private const val IV_LENGTH = 12
    private const val TAG_LENGTH = 128

    fun encrypt(plainText: String, passphrase: String): String? {
        return try {
            val algorithm = KeyDerivation.defaultAlgorithm()
            val prfByte = when (algorithm) {
                KeyDerivation.ALGORITHM_SHA256 -> PRF_SHA256
                KeyDerivation.ALGORITHM_SHA1 -> PRF_SHA1
                else -> return null
            }
            val salt = KeyDerivation.newSalt()
            val key = SecretKeySpec(
                KeyDerivation.derive(passphrase.toCharArray(), salt, algorithm),
                "AES"
            )
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val encrypted = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
            val payload = byteArrayOf(prfByte) + salt + cipher.iv + encrypted
            PREFIX_V3 + KeyDerivation.encode(payload)
        } catch (_: Exception) {
            null
        }
    }

    internal fun encryptV2ForTest(plainText: String, passphrase: String): String? {
        return try {
            val salt = KeyDerivation.newSalt()
            val key = SecretKeySpec(
                KeyDerivation.derive(passphrase.toCharArray(), salt),
                "AES"
            )
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val encrypted = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
            val payload = salt + cipher.iv + encrypted
            PREFIX_V2 + KeyDerivation.encode(payload)
        } catch (_: Exception) {
            null
        }
    }

    fun decrypt(value: String, passphrase: String?): String? {
        if (passphrase.isNullOrBlank()) return null
        return try {
            val (algorithm, payload, offset) = when {
                value.startsWith(PREFIX_V3) -> {
                    val decoded = KeyDerivation.decode(value.removePrefix(PREFIX_V3))
                    require(decoded.size > 1 + SALT_LENGTH + IV_LENGTH)
                    val alg = when (decoded[0]) {
                        PRF_SHA256 -> KeyDerivation.ALGORITHM_SHA256
                        PRF_SHA1 -> KeyDerivation.ALGORITHM_SHA1
                        else -> return null
                    }
                    Triple(alg, decoded, 1)
                }
                value.startsWith(PREFIX_V2) -> {
                    val decoded = KeyDerivation.decode(value.removePrefix(PREFIX_V2))
                    require(decoded.size > SALT_LENGTH + IV_LENGTH)
                    Triple(KeyDerivation.defaultAlgorithm(), decoded, 0)
                }
                else -> return null
            }

            val salt = payload.copyOfRange(offset, offset + SALT_LENGTH)
            val ivStart = offset + SALT_LENGTH
            val iv = payload.copyOfRange(ivStart, ivStart + IV_LENGTH)
            val encrypted = payload.copyOfRange(ivStart + IV_LENGTH, payload.size)
            val key = SecretKeySpec(
                KeyDerivation.derive(passphrase.toCharArray(), salt, algorithm),
                "AES"
            )
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_LENGTH, iv))
            String(cipher.doFinal(encrypted), StandardCharsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }
}
