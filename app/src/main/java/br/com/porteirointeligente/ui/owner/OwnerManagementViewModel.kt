package br.com.porteirointeligente.ui.owner

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.porteirointeligente.data.repository.OwnerRepository
import br.com.porteirointeligente.domain.model.Owner
import br.com.porteirointeligente.util.OwnerSelectionManager
import br.com.porteirointeligente.util.PhotoSaver
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OwnerManagementViewModel @Inject constructor(
    private val ownerRepository: OwnerRepository,
    private val ownerSelectionManager: OwnerSelectionManager,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow<OwnerUIState>(OwnerUIState.Loading)
    val uiState: StateFlow<OwnerUIState> = _uiState

    init {
        loadOwners()
    }

    fun loadOwners() {
        viewModelScope.launch {
            _uiState.value = OwnerUIState.Loading
            try {
                ownerRepository.observeAllOwners().collect { owners ->
                    _uiState.value = OwnerUIState.Success(owners)
                }
            } catch (e: Exception) {
                _uiState.value = OwnerUIState.Error(e.message ?: "Erro ao carregar moradores")
            }
        }
    }

    fun deleteOwner(owner: Owner) {
        viewModelScope.launch {
            try {
                ownerRepository.deleteOwner(owner)
                owner.photoUri?.let { photoPath ->
                    runCatching { PhotoSaver.deletePhoto(context, photoPath) }
                }
                if (ownerSelectionManager.getSelectedOwnerId() == owner.id) {
                    runCatching { ownerSelectionManager.clearSelection() }
                }
            } catch (e: Exception) {
                _uiState.value = OwnerUIState.Error(e.message ?: "Erro ao excluir morador")
            }
        }
    }
}

sealed interface OwnerUIState {
    object Loading : OwnerUIState
    data class Success(val owners: List<Owner>) : OwnerUIState
    data class Error(val message: String) : OwnerUIState
}
