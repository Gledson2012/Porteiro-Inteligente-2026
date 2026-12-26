package br.com.porteirointeligente.data.local

import androidx.room.withTransaction
import br.com.porteirointeligente.BuildConfig
import br.com.porteirointeligente.data.local.entity.OwnerEntity
import br.com.porteirointeligente.data.local.entity.VisitEntity
import br.com.porteirointeligente.util.LocalDataCrypto
import br.com.porteirointeligente.util.OfflineCryptoHelper
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Operações que precisam alterar moradores e visitas como uma única transação.
 */
@Singleton
class LocalDataStore @Inject constructor(
    private val database: AppDatabase,
    private val localDataCrypto: LocalDataCrypto
) {
    suspend fun clearAll() {
        database.withTransaction {
            database.visitDao().clearAll()
            database.ownerDao().deleteAll()
        }
    }

    suspend fun replaceAll(owners: List<OwnerEntity>, visits: List<VisitEntity>) {
        database.withTransaction {
            database.visitDao().clearAll()
            database.ownerDao().deleteAll()
            owners.forEach { owner ->
                if (owner.id == 0L) {
                    val assignedId = database.ownerDao().insertOwner(localDataCrypto.encryptOwner(owner))
                    val freshQr = OfflineCryptoHelper.encryptOwnerData(
                        ownerId = assignedId,
                        phone = owner.telefone,
                        name = owner.nome,
                        isOffline = owner.isOffline,
                        offlineMessage = owner.offlineMessage,
                        offlineUntil = owner.offlineUntil
                    )?.let { BuildConfig.PUBLIC_SCAN_BASE + it } ?: owner.qrCodePayload
                    database.ownerDao().updateOwner(
                        localDataCrypto.encryptOwner(owner.copy(id = assignedId, qrCodePayload = freshQr))
                    )
                } else {
                    database.ownerDao().insertOwner(localDataCrypto.encryptOwner(owner))
                }
            }
            database.visitDao().insertAll(visits.map(localDataCrypto::encryptVisit))
        }
    }
}
