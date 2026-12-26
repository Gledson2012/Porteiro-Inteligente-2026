package br.com.porteirointeligente.ui.owner

import android.widget.Toast
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import br.com.porteirointeligente.domain.model.Owner
import br.com.porteirointeligente.ui.components.ConciergeAvatar
import br.com.porteirointeligente.ui.components.ConciergeCard
import br.com.porteirointeligente.ui.components.ConciergeEmptyState
import br.com.porteirointeligente.ui.components.ConciergeStatusPill
import br.com.porteirointeligente.ui.theme.BrutalCoral
import br.com.porteirointeligente.ui.theme.BrutalInk
import br.com.porteirointeligente.ui.theme.BrutalYellow
import br.com.porteirointeligente.ui.theme.BrutalYellowDark
import br.com.porteirointeligente.ui.theme.BrutalYellowLight
import br.com.porteirointeligente.ui.theme.LocalIsDarkBrutalTheme
import br.com.porteirointeligente.ui.theme.NeoBrutalDialog
import br.com.porteirointeligente.ui.theme.NeoBrutalDialogButton
import br.com.porteirointeligente.ui.theme.NeoBrutalDialogCancelButton
import br.com.porteirointeligente.ui.theme.NeoBrutalTokens
import br.com.porteirointeligente.ui.theme.neoBrutalShadow
import br.com.porteirointeligente.util.StringUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerManagementScreen(
    onNavigateBack: () -> Unit,
    onNavigateToRegister: () -> Unit,
    onNavigateToEdit: (Long) -> Unit,
    viewModel: OwnerDetailsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<Owner?>(null) }

    val ownerCount = (uiState as? OwnerDetailsViewModel.OwnerDetailsUiState.Success)?.allOwners?.size

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text("Moradores", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                            if (ownerCount != null) {
                                Text(
                                    text = "$ownerCount PERFIL(IS) • TOQUE PARA ATIVAR",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Voltar")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
                HorizontalDivider(
                    thickness = NeoBrutalTokens.BorderWidth,
                    color = NeoBrutalTokens.borderColor
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNavigateToRegister,
                containerColor = BrutalYellow,
                contentColor = BrutalInk,
                shape = MaterialTheme.shapes.medium,
                elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                modifier = Modifier
                    .padding(end = 4.dp, bottom = 4.dp)
                    .neoBrutalShadow(
                        shadowColor = NeoBrutalTokens.shadowColor,
                        offsetX = 4.dp,
                        offsetY = 4.dp,
                        cornerRadius = 8.dp
                    )
                    .border(NeoBrutalTokens.BorderWidth, BrutalInk, MaterialTheme.shapes.medium)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Novo morador")
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (val state = uiState) {
                is OwnerDetailsViewModel.OwnerDetailsUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is OwnerDetailsViewModel.OwnerDetailsUiState.Empty -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        ConciergeEmptyState(
                            icon = Icons.Outlined.PersonOff,
                            title = "Nenhum morador cadastrado",
                            description = "Cadastre o primeiro morador para emitir o QR Code e registrar visitas.",
                            actionLabel = "Cadastrar morador",
                            onActionClick = onNavigateToRegister
                        )
                    }
                }
                is OwnerDetailsViewModel.OwnerDetailsUiState.Success -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(items = state.allOwners, key = { it.id }) { owner ->
                            OwnerCard(
                                owner = owner,
                                isSelected = owner.id == state.owner.id,
                                onSelect = {
                                    viewModel.selecionarOwner(owner.id)
                                    Toast.makeText(context, "${owner.nome} selecionado", Toast.LENGTH_SHORT).show()
                                },
                                onEdit = { onNavigateToEdit(owner.id) },
                                onDelete = { pendingDelete = owner }
                            )
                        }
                        item { Spacer(Modifier.height(12.dp)) }
                    }
                }
            }
        }
    }

    pendingDelete?.let { owner ->
        NeoBrutalDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Excluir morador") },
            text = {
                Text("Tem certeza que deseja excluir ${owner.nome}? Esta ação não pode ser desfeita.")
            },
            confirmButton = {
                NeoBrutalDialogButton(
                    text = "Excluir",
                    onClick = {
                        viewModel.deleteOwner(owner.id)
                        pendingDelete = null
                        Toast.makeText(context, "${owner.nome} excluído", Toast.LENGTH_SHORT).show()
                    },
                    containerColor = BrutalCoral
                )
            },
            dismissButton = {
                NeoBrutalDialogCancelButton(onClick = { pendingDelete = null })
            }
        )
    }
}

@Composable
private fun OwnerCard(
    owner: Owner,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val selectedContainer = if (LocalIsDarkBrutalTheme.current) BrutalYellowDark else BrutalYellowLight
    ConciergeCard(
        onClick = onSelect,
        containerColor = if (isSelected) selectedContainer else MaterialTheme.colorScheme.surface,
        borderColor = NeoBrutalTokens.borderColor,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ConciergeAvatar(
                name = owner.nome,
                photoUri = owner.photoUri,
                size = 46.dp
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = owner.nome,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isSelected) {
                        ConciergeStatusPill(
                            label = "Ativo",
                            accentColor = MaterialTheme.colorScheme.secondary,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    }
                }
                val unit = buildString {
                    if (owner.apartamento.isNotBlank()) append("Apto ${owner.apartamento}")
                    if (owner.nomeCondominio.isNotBlank()) {
                        if (isNotEmpty()) append(" • ")
                        append(owner.nomeCondominio)
                    }
                }
                if (unit.isNotBlank()) {
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = StringUtils.formatPhone(owner.telefone),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = onEdit, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Editar morador",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(38.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Excluir morador",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}
