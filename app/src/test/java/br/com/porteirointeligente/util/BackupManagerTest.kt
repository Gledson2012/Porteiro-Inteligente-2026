package br.com.porteirointeligente.util

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import br.com.porteirointeligente.data.repository.OwnerRepository
import br.com.porteirointeligente.data.repository.VisitRepository
import br.com.porteirointeligente.data.local.LocalDataStore
import br.com.porteirointeligente.data.local.entity.OwnerEntity
import br.com.porteirointeligente.data.local.entity.VisitEntity
import br.com.porteirointeligente.domain.model.Owner
import br.com.porteirointeligente.domain.model.Visit
import io.mockk.MockKAnnotations
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.just
import io.mockk.runs
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkAll
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.After
import org.junit.Test
import java.io.ByteArrayInputStream

@OptIn(ExperimentalCoroutinesApi::class)
class BackupManagerTest {

    @MockK
    private lateinit var context: Context

    @MockK
    private lateinit var contentResolver: ContentResolver

    @MockK
    private lateinit var ownerRepository: OwnerRepository

    @MockK
    private lateinit var visitRepository: VisitRepository

    @MockK
    private lateinit var cryptoUtil: CryptoUtil

    @MockK
    private lateinit var localDataStore: LocalDataStore

    private lateinit var backupManager: BackupManager

    @Before
    fun setUp() {
        MockKAnnotations.init(this)
        mockkStatic(Uri::class)
        val mockUri = mockk<Uri>()
        every { Uri.parse(any()) } returns mockUri

        every { context.contentResolver } returns contentResolver
        every { cryptoUtil.encrypt(any()) } answers { firstArg() }
        every { cryptoUtil.decrypt(any()) } answers { firstArg() }

        val testOwner = Owner(
            id = 1L,
            nome = "João Silva",
            endereco = "Rua 1",
            apartamento = "42",
            telefone = "5511999998888",
            qrCodePayload = "teste"
        )

        val testVisit = Visit(
            id = 1L,
            nome = "Carlos",
            documento = "RG123",
            apartamento = "42",
            telefone = "11999999999",
            motivo = "Entrega",
            dataEntrada = System.currentTimeMillis(),
            status = br.com.porteirointeligente.domain.model.VisitStatus.ENTRADA_REGISTRADA
        )

        coEvery { ownerRepository.observeAllOwners() } returns flowOf(listOf(testOwner))
        coEvery { visitRepository.observeAllVisits() } returns flowOf(listOf(testVisit))
        coEvery { localDataStore.replaceAll(any(), any()) } just runs

        backupManager = BackupManager(context, ownerRepository, visitRepository, cryptoUtil, localDataStore)
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `restoreBackup with invalid URI should return false`() = runTest {
        coEvery { contentResolver.openInputStream(any()) } returns null

        val result = backupManager.restoreBackup(Uri.parse("content://invalid"))
        assert(!result) { "Expected false but got $result" }
    }

    @Test
    fun `restoreBackup with valid JSON should return true`() = runTest {
        val json = """
            {
                "version": 2,
                "exportDate": "2026-01-20 14:30:00",
                "owner": null,
                "owners": [
                    {
                        "id": 1,
                        "nome": "João Silva",
                        "nomeCondominio": "",
                        "endereco": "Rua 1",
                        "cep": "",
                        "apartamento": "42",
                        "telefone": "5511999998888",
                        "photoUri": null,
                        "qrCodePayload": "teste",
                        "dataCadastro": 1700000000000,
                        "isOffline": false,
                        "offlineMessage": "",
                        "offlineUntil": null
                    }
                ],
                "visits": [
                    {
                        "id": 1,
                        "nome": "Carlos",
                        "documento": "RG123",
                        "apartamento": "42",
                        "telefone": "11999999999",
                        "motivo": "Entrega",
                        "dataEntrada": 1700000000000,
                        "dataSaida": null,
                        "status": "ENTRADA_REGISTRADA"
                    }
                ]
            }
        """.trimIndent()

        coEvery { contentResolver.openInputStream(any()) } returns ByteArrayInputStream(json.toByteArray())

        val result = backupManager.restoreBackup(Uri.parse("content://teste"))
        assert(result) { "Expected true but got $result" }
    }

    @Test
    fun `restoreBackup with invalid JSON should return false`() = runTest {
        val invalidJson = "invalid json content"

        coEvery { contentResolver.openInputStream(any()) } returns ByteArrayInputStream(invalidJson.toByteArray())

        val result = backupManager.restoreBackup(Uri.parse("content://teste"))
        assert(!result) { "Expected false but got $result" }
    }

    @Test
    fun `restoreBackup with encrypted JSON should decrypt and return true`() = runTest {
        val encryptedJson = "ENCRYPTED_DATA"
        val plainJson = """
            {
                "version": 2,
                "exportDate": "2026-01-20 14:30:00",
                "owner": null,
                "owners": [],
                "visits": []
            }
        """.trimIndent()

        every { cryptoUtil.decrypt(encryptedJson) } returns plainJson
        coEvery { contentResolver.openInputStream(any()) } returns ByteArrayInputStream(encryptedJson.toByteArray())

        val result = backupManager.restoreBackup(Uri.parse("content://teste"))
        assert(result) { "Expected true but got $result" }
    }

    @Test
    fun `restoreBackup with real PortableBackupCrypto v3 AES-GCM should decrypt and restore`() = runTest {
        val plainJson = """
            {
                "version": 2,
                "exportDate": "2026-12-26 09:00:00",
                "owner": null,
                "owners": [
                    {
                        "id": 7,
                        "nome": "Ana Maria",
                        "nomeCondominio": "Solar",
                        "endereco": "Rua A, 10",
                        "cep": "01000000",
                        "apartamento": "101",
                        "telefone": "55991234567",
                        "qrCodePayload": "https://porteiro-inteligente-2026.vercel.app/scan/v2.7.abc",
                        "dataCadastro": 1700000000000,
                        "isOffline": false,
                        "offlineMessage": ""
                    }
                ],
                "visits": []
            }
        """.trimIndent()

        val encrypted = PortableBackupCrypto.encrypt(plainJson, "SenhaForte123")
        assert(encrypted != null && encrypted.startsWith(PortableBackupCrypto.PREFIX_V3))

        coEvery { contentResolver.openInputStream(any()) } returns ByteArrayInputStream(encrypted!!.toByteArray())
        assert(backupManager.restoreBackup(Uri.parse("content://v3"), "SenhaForte123"))

        coEvery { contentResolver.openInputStream(any()) } returns ByteArrayInputStream(encrypted.toByteArray())
        assert(!backupManager.restoreBackup(Uri.parse("content://v3"), "SenhaErrada123"))
    }

    @Test
    fun `restoreBackup keeps compatibility with legacy PortableBackupCrypto v2`() = runTest {
        val plainJson = """{"version":2,"owners":[],"visits":[]}"""
        val encryptedV2 = PortableBackupCrypto.encryptV2ForTest(plainJson, "SenhaLegada123")
        assert(encryptedV2 != null && encryptedV2.startsWith(PortableBackupCrypto.PREFIX_V2))

        coEvery { contentResolver.openInputStream(any()) } returns ByteArrayInputStream(encryptedV2!!.toByteArray())
        assert(backupManager.restoreBackup(Uri.parse("content://v2"), "SenhaLegada123"))
    }

    @Test
    fun `restoreBackup rejects malformed JSON with null required fields or invalid visit status`() = runTest {
        val missingOwnerName = """
            {
                "version": 2,
                "owners": [
                    {
                        "id": 1,
                        "nome": null,
                        "endereco": "Rua 1",
                        "apartamento": "42",
                        "telefone": "11999998888"
                    }
                ],
                "visits": []
            }
        """.trimIndent()
        coEvery { contentResolver.openInputStream(any()) } returns ByteArrayInputStream(missingOwnerName.toByteArray())
        assert(!backupManager.restoreBackup(Uri.parse("content://null-name")))

        val invalidStatus = """
            {
                "version": 2,
                "owners": [],
                "visits": [
                    {
                        "id": 1,
                        "nome": "Visitante",
                        "apartamento": "42",
                        "dataEntrada": 1700000000000,
                        "status": "STATUS_INEXISTENTE"
                    }
                ]
            }
        """.trimIndent()
        coEvery { contentResolver.openInputStream(any()) } returns ByteArrayInputStream(invalidStatus.toByteArray())
        assert(!backupManager.restoreBackup(Uri.parse("content://invalid-status")))
    }

    @Test
    fun `restoreBackup strips orphaned photoUri, regenerates mismatched QR and clears unknown visit ownerId`() = runTest {
        val tempDir = kotlin.io.path.createTempDirectory("porteiro_backup_test").toFile()
        every { context.filesDir } returns tempDir
        val mockFileUri = mockk<Uri>()
        every { mockFileUri.path } returns "/data/user/0/other.device/files/profile_photos/missing.jpg"
        every { Uri.parse(match { it.contains("missing.jpg") }) } returns mockFileUri

        val ownersSlot = slot<List<OwnerEntity>>()
        val visitsSlot = slot<List<VisitEntity>>()
        coEvery { localDataStore.replaceAll(capture(ownersSlot), capture(visitsSlot)) } just runs

        val backupWithOrphans = """
            {
                "version": 2,
                "owners": [
                    {
                        "id": 10,
                        "nome": "Morador Migrado",
                        "endereco": "Rua Nova, 100",
                        "apartamento": "12",
                        "telefone": "11999998888",
                        "photoUri": "file:///data/user/0/other.device/files/profile_photos/missing.jpg",
                        "qrCodePayload": "https://porteiro-inteligente-2026.vercel.app/scan/v2.999.a.b.c"
                    }
                ],
                "visits": [
                    {
                        "id": 5,
                        "ownerId": 999,
                        "nome": "Entregador",
                        "apartamento": "12",
                        "dataEntrada": 1700000000000,
                        "status": "ENTRADA_REGISTRADA"
                    }
                ]
            }
        """.trimIndent()

        try {
            coEvery { contentResolver.openInputStream(any()) } returns ByteArrayInputStream(backupWithOrphans.toByteArray())
            assert(backupManager.restoreBackup(Uri.parse("content://orphans")))
            coVerify(exactly = 1) { localDataStore.replaceAll(any(), any()) }

            val restoredOwner = ownersSlot.captured.single()
            assert(restoredOwner.photoUri == null) { "Expected orphaned photoUri to be cleared" }
            assert(restoredOwner.qrCodePayload.contains("/scan/v2.10.")) {
                "Expected mismatched v2 QR payload to be regenerated for owner 10, got ${restoredOwner.qrCodePayload}"
            }

            val restoredVisit = visitsSlot.captured.single()
            assert(restoredVisit.ownerId == null) { "Expected orphaned visit ownerId to be cleared to null" }
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
