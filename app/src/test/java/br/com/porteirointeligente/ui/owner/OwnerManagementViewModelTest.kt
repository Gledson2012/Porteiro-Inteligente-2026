package br.com.porteirointeligente.ui.owner

import android.content.Context
import br.com.porteirointeligente.data.repository.OwnerRepository
import br.com.porteirointeligente.domain.model.Owner
import br.com.porteirointeligente.util.OwnerSelectionManager
import br.com.porteirointeligente.util.PhotoSaver
import io.mockk.MockKAnnotations
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.just
import io.mockk.mockkObject
import io.mockk.runs
import io.mockk.unmockkObject
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OwnerManagementViewModelTest {

    @MockK
    private lateinit var ownerRepository: OwnerRepository

    @MockK
    private lateinit var ownerSelectionManager: OwnerSelectionManager

    @MockK
    private lateinit var context: Context

    private val testDispatcher = UnconfinedTestDispatcher()

    private val testOwner = Owner(
        id = 10L,
        nome = "Maria Santos",
        endereco = "Av. Brasil, 500",
        cep = "01000000",
        apartamento = "302",
        telefone = "11988887777",
        qrCodePayload = "v2.10.fake"
    )

    @Before
    fun setUp() {
        MockKAnnotations.init(this)
        Dispatchers.setMain(testDispatcher)
        mockkObject(PhotoSaver)
        every { PhotoSaver.deletePhoto(any(), any()) } just runs
        every { ownerRepository.observeAllOwners() } returns flowOf(listOf(testOwner))
        coEvery { ownerSelectionManager.getSelectedOwnerId() } returns 10L
        coEvery { ownerSelectionManager.clearSelection() } just runs
        coEvery { ownerRepository.deleteOwner(any()) } just runs
    }

    @After
    fun tearDown() {
        unmockkObject(PhotoSaver)
        Dispatchers.resetMain()
    }

    @Test
    fun `loadOwners loads owners into Success state`() {
        val viewModel = OwnerManagementViewModel(ownerRepository, ownerSelectionManager, context)
        assertTrue(viewModel.uiState.value is OwnerUIState.Success)
        val state = viewModel.uiState.value as OwnerUIState.Success
        assertEquals(1, state.owners.size)
        assertEquals("Maria Santos", state.owners[0].nome)
    }

    @Test
    fun `deleteOwner deletes owner and clears selection if selected`() {
        val viewModel = OwnerManagementViewModel(ownerRepository, ownerSelectionManager, context)
        viewModel.deleteOwner(testOwner)

        coVerify(exactly = 1) { ownerRepository.deleteOwner(testOwner) }
        coVerify(exactly = 1) { ownerSelectionManager.clearSelection() }
        verify(exactly = 0) { PhotoSaver.deletePhoto(any(), any()) }
    }

    @Test
    fun `deleteOwner removes owner photo file when photoUri is present`() {
        val ownerWithPhoto = testOwner.copy(photoUri = "file:///data/profile_photos/avatar.jpg")
        val viewModel = OwnerManagementViewModel(ownerRepository, ownerSelectionManager, context)
        viewModel.deleteOwner(ownerWithPhoto)

        coVerify(exactly = 1) { ownerRepository.deleteOwner(ownerWithPhoto) }
        verify(exactly = 1) { PhotoSaver.deletePhoto(context, "file:///data/profile_photos/avatar.jpg") }
    }

    @Test
    fun `deleteOwner does not clear selection if different owner is selected`() {
        coEvery { ownerSelectionManager.getSelectedOwnerId() } returns 999L
        val viewModel = OwnerManagementViewModel(ownerRepository, ownerSelectionManager, context)
        viewModel.deleteOwner(testOwner)

        coVerify(exactly = 1) { ownerRepository.deleteOwner(testOwner) }
        coVerify(exactly = 0) { ownerSelectionManager.clearSelection() }
    }
}
