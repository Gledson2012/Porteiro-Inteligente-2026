package br.com.porteirointeligente.ui.settings

import android.content.Context
import br.com.porteirointeligente.data.repository.OwnerRepository
import br.com.porteirointeligente.data.repository.VisitRepository
import br.com.porteirointeligente.data.local.LocalDataStore
import br.com.porteirointeligente.data.repository.AuthRepository
import br.com.porteirointeligente.domain.model.Owner
import br.com.porteirointeligente.util.AppTheme
import br.com.porteirointeligente.util.BackupManager
import br.com.porteirointeligente.util.OnboardingManager
import br.com.porteirointeligente.util.OwnerSelectionManager
import br.com.porteirointeligente.util.ThemeManager
import io.mockk.MockKAnnotations
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.just
import io.mockk.runs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    @MockK
    private lateinit var ownerRepository: OwnerRepository

    @MockK
    private lateinit var visitRepository: VisitRepository

    @MockK
    private lateinit var themeManager: ThemeManager

    @MockK
    private lateinit var backupManager: BackupManager

    @MockK
    private lateinit var ownerSelectionManager: OwnerSelectionManager

    @MockK
    private lateinit var localDataStore: LocalDataStore

    @MockK
    private lateinit var authRepository: AuthRepository

    @MockK
    private lateinit var onboardingManager: OnboardingManager

    @MockK
    private lateinit var context: Context

    private lateinit var viewModel: SettingsViewModel

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        MockKAnnotations.init(this)

        every { themeManager.themeFlow } returns flowOf(AppTheme.SYSTEM)
        every { themeManager.dynamicColorFlow } returns flowOf(false)
        every { themeManager.flagSecureFlow } returns flowOf(false)
        every { themeManager.biometricLoginFlow } returns flowOf(true)
        coEvery { themeManager.setTheme(any()) } just runs
        coEvery { themeManager.setDynamicColor(any()) } just runs
        coEvery { themeManager.setFlagSecure(any()) } just runs
        coEvery { themeManager.setBiometricLogin(any()) } just runs

        coEvery { ownerRepository.observeAllOwners() } returns flowOf(emptyList())
        coEvery { visitRepository.observeAllVisits() } returns flowOf(emptyList())
        every { ownerSelectionManager.selectedOwnerId } returns flowOf(null)
        coEvery { ownerSelectionManager.getSelectedOwnerId() } returns null
        coEvery { backupManager.generateBackupAndShare(any()) } just runs
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `themeState should default to SYSTEM`() {
        viewModel = SettingsViewModel(ownerRepository, visitRepository, themeManager, backupManager, ownerSelectionManager, onboardingManager, localDataStore, authRepository, context)
        assert(viewModel.themeState.value == AppTheme.SYSTEM) {
            "Expected SYSTEM but got ${viewModel.themeState.value}"
        }
    }

    @Test
    fun `dynamicColorState should default to false`() {
        viewModel = SettingsViewModel(ownerRepository, visitRepository, themeManager, backupManager, ownerSelectionManager, onboardingManager, localDataStore, authRepository, context)
        assert(!viewModel.dynamicColorState.value) {
            "Expected false but got ${viewModel.dynamicColorState.value}"
        }
    }

    @Test
    fun `setTheme should call themeManager setTheme`() {
        viewModel = SettingsViewModel(ownerRepository, visitRepository, themeManager, backupManager, ownerSelectionManager, onboardingManager, localDataStore, authRepository, context)
        viewModel.setTheme(AppTheme.DARK)
        coVerify { themeManager.setTheme(AppTheme.DARK) }
    }

    @Test
    fun `setDynamicColor should call themeManager setDynamicColor`() {
        viewModel = SettingsViewModel(ownerRepository, visitRepository, themeManager, backupManager, ownerSelectionManager, onboardingManager, localDataStore, authRepository, context)
        viewModel.setDynamicColor(true)
        coVerify { themeManager.setDynamicColor(true) }
    }

    @Test
    fun `backupState should be Idle initially`() {
        viewModel = SettingsViewModel(ownerRepository, visitRepository, themeManager, backupManager, ownerSelectionManager, onboardingManager, localDataStore, authRepository, context)
        assert(viewModel.backupState.value is SettingsViewModel.BackupState.Idle)
    }

    @Test
    fun `performBackup should call backupManager`() {
        viewModel = SettingsViewModel(ownerRepository, visitRepository, themeManager, backupManager, ownerSelectionManager, onboardingManager, localDataStore, authRepository, context)
        viewModel.performBackup("senha-segura")
        coVerify { backupManager.generateBackupAndShare("senha-segura") }
    }

    @Test
    fun `updateOfflineStatus should update owner`() {
        val testOwner = Owner(
            id = 1L,
            nome = "Teste",
            endereco = "Rua 1",
            apartamento = "42",
            telefone = "5511999998888",
            qrCodePayload = "teste"
        )

        coEvery { ownerRepository.observeAllOwners() } returns flowOf(listOf(testOwner))
        coEvery { ownerRepository.updateOwner(any()) } just runs
        coEvery { ownerSelectionManager.getSelectedOwnerId() } returns 1L

        viewModel = SettingsViewModel(ownerRepository, visitRepository, themeManager, backupManager, ownerSelectionManager, onboardingManager, localDataStore, authRepository, context)
        viewModel.updateOfflineStatus(true, "Estou ausente", 3600000L)

        coVerify { ownerRepository.updateOwner(match { it.isOffline && it.offlineMessage == "Estou ausente" }) }
    }

    @Test
    fun `clearVisitsHistory should call visitRepository clearAll`() {
        coEvery { visitRepository.clearAll() } just runs
        viewModel = SettingsViewModel(ownerRepository, visitRepository, themeManager, backupManager, ownerSelectionManager, onboardingManager, localDataStore, authRepository, context)
        viewModel.clearVisitsHistory()
        coVerify { visitRepository.clearAll() }
    }

    @Test
    fun `deleteAllData should remove cached csv and pib files and wipe stores`() {
        val tempDir = kotlin.io.path.createTempDirectory("porteiro_settings_test").toFile()
        val filesDir = java.io.File(tempDir, "files").apply { mkdirs() }
        val cacheDir = java.io.File(tempDir, "cache").apply { mkdirs() }
        val csvFile = java.io.File(cacheDir, "Relatorio_Visitas_20261218_1200.csv").apply { writeText("csv") }
        val pibFile = java.io.File(cacheDir, "Backup_Porteiro_20261218_1200.pib").apply { writeText("pib") }
        val exportsCsv = java.io.File(java.io.File(cacheDir, "exports").apply { mkdirs() }, "Relatorio.csv").apply { writeText("csv") }
        val backupsPib = java.io.File(java.io.File(cacheDir, "backups").apply { mkdirs() }, "Backup.pib").apply { writeText("pib") }
        val otherFile = java.io.File(cacheDir, "keep.tmp").apply { writeText("tmp") }

        try {
            every { context.filesDir } returns filesDir
            every { context.cacheDir } returns cacheDir
            coEvery { localDataStore.clearAll() } just runs
            coEvery { authRepository.deleteAccount() } just runs
            coEvery { ownerSelectionManager.clearSelection() } just runs
            coEvery { onboardingManager.resetOnboarding() } just runs
            coEvery { themeManager.clearAll() } just runs

            viewModel = SettingsViewModel(ownerRepository, visitRepository, themeManager, backupManager, ownerSelectionManager, onboardingManager, localDataStore, authRepository, context)
            viewModel.deleteAllData()

            coVerifyOrder {
                localDataStore.clearAll()
                ownerSelectionManager.clearSelection()
                onboardingManager.resetOnboarding()
                themeManager.clearAll()
                authRepository.deleteAccount()
            }
            assert(!csvFile.exists()) { "Expected cached CSV report to be deleted" }
            assert(!pibFile.exists()) { "Expected cached PIB backup to be deleted" }
            assert(!exportsCsv.exists()) { "Expected exports/ CSV report to be deleted" }
            assert(!backupsPib.exists()) { "Expected backups/ PIB backup to be deleted" }
            assert(otherFile.exists()) { "Unrelated cache files should remain untouched" }
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
