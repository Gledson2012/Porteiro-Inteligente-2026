package br.com.porteirointeligente.ui.visit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import br.com.porteirointeligente.domain.model.Visit
import br.com.porteirointeligente.ui.components.ConciergeEmptyState
import br.com.porteirointeligente.ui.components.ShimmerCard
import br.com.porteirointeligente.ui.components.VisitItem
import br.com.porteirointeligente.ui.theme.BrutalCoral
import br.com.porteirointeligente.ui.theme.BrutalInk
import br.com.porteirointeligente.ui.theme.NeoBrutalDialog
import br.com.porteirointeligente.ui.theme.NeoBrutalDialogButton
import br.com.porteirointeligente.ui.theme.NeoBrutalDialogCancelButton
import br.com.porteirointeligente.ui.theme.BrutalYellow
import br.com.porteirointeligente.ui.theme.NeoBrutalTokens
import br.com.porteirointeligente.ui.theme.neoBrutalShadow
import br.com.porteirointeligente.util.VisitReportExporter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VisitHistoryScreen(
    @Suppress("UNUSED_PARAMETER") onNavigateBack: () -> Unit,
    onNavigateToRegister: () -> Unit,
    viewModel: VisitHistoryViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val actionError by viewModel.actionError.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var searchQuery by remember { mutableStateOf("") }
    var showClearAllConfirm by remember { mutableStateOf(false) }
    var visitPendingDelete by remember { mutableStateOf<Visit?>(null) }

    LaunchedEffect(actionError) {
        actionError?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.clearActionError()
        }
    }

    val successState = uiState as? VisitHistoryUIState.Success
    val activeFilter = successState?.filter ?: VisitHistoryViewModel.Filter.ALL

    if (showClearAllConfirm && successState?.selectedOwnerId != null) {
        NeoBrutalDialog(
            onDismissRequest = { showClearAllConfirm = false },
            title = { Text("Limpar histórico") },
            text = {
                Text("Deseja apagar todas as visitas deste morador? O histórico dos demais moradores será preservado.")
            },
            confirmButton = {
                NeoBrutalDialogButton(
                    text = "Limpar visitas",
                    onClick = {
                        viewModel.clearAllVisits(successState.selectedOwnerId)
                        showClearAllConfirm = false
                    },
                    containerColor = BrutalCoral
                )
            },
            dismissButton = {
                NeoBrutalDialogCancelButton(onClick = { showClearAllConfirm = false })
            }
        )
    }

    visitPendingDelete?.let { visit ->
        NeoBrutalDialog(
            onDismissRequest = { visitPendingDelete = null },
            title = { Text("Excluir registro") },
            text = { Text("Remover a visita de ${visit.nome} (Apto ${visit.apartamento})?") },
            confirmButton = {
                NeoBrutalDialogButton(
                    text = "Excluir",
                    onClick = {
                        viewModel.deleteVisit(visit)
                        visitPendingDelete = null
                    },
                    containerColor = BrutalCoral
                )
            },
            dismissButton = {
                NeoBrutalDialogCancelButton(onClick = { visitPendingDelete = null })
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Histórico",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            if (successState != null) {
                                Text(
                                    text = "${successState.visits.size} REGISTRO(S)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    actions = {
                        if (successState?.visits?.isNotEmpty() == true) {
                            IconButton(
                                onClick = { VisitReportExporter.shareCsvReport(context, successState.visits) }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = "Exportar CSV",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (successState?.visits?.isNotEmpty() == true && successState.selectedOwnerId != null) {
                            IconButton(onClick = { showClearAllConfirm = true }) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteSweep,
                                    contentDescription = "Limpar histórico do morador",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        scrolledContainerColor = MaterialTheme.colorScheme.background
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
                Icon(Icons.Outlined.Add, contentDescription = "Registrar visita")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Buscar visitante, apto, documento ou placa...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Limpar busca")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = NeoBrutalTokens.borderColor,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .padding(end = 3.dp, bottom = 3.dp)
                    .neoBrutalShadow(
                        shadowColor = NeoBrutalTokens.shadowColor,
                        offsetX = 3.dp,
                        offsetY = 3.dp,
                        cornerRadius = 8.dp
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HistoryFilterChip(
                    label = "Todas",
                    selected = activeFilter == VisitHistoryViewModel.Filter.ALL,
                    onClick = { viewModel.setFilter(VisitHistoryViewModel.Filter.ALL) }
                )
                HistoryFilterChip(
                    label = "No local",
                    selected = activeFilter == VisitHistoryViewModel.Filter.ACTIVE,
                    onClick = { viewModel.setFilter(VisitHistoryViewModel.Filter.ACTIVE) }
                )
                HistoryFilterChip(
                    label = "Concluídas",
                    selected = activeFilter == VisitHistoryViewModel.Filter.COMPLETED,
                    onClick = { viewModel.setFilter(VisitHistoryViewModel.Filter.COMPLETED) }
                )
                HistoryFilterChip(
                    label = "Com veículo",
                    selected = activeFilter == VisitHistoryViewModel.Filter.WITH_PLATE,
                    onClick = { viewModel.setFilter(VisitHistoryViewModel.Filter.WITH_PLATE) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.DirectionsCar,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }

            when (val state = uiState) {
                is VisitHistoryUIState.Loading -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        repeat(4) { item { ShimmerCard() } }
                    }
                }
                is VisitHistoryUIState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Erro: ${state.message}",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                is VisitHistoryUIState.Success -> {
                    val query = searchQuery.trim().lowercase()
                    val filteredVisits = remember(state.visits, query) {
                        if (query.isBlank()) {
                            state.visits
                        } else {
                            state.visits.filter { visit ->
                                visit.nome.lowercase().contains(query) ||
                                    visit.apartamento.lowercase().contains(query) ||
                                    visit.documento.lowercase().contains(query) ||
                                    visit.motivo.lowercase().contains(query) ||
                                    (visit.placa?.lowercase()?.contains(query) == true)
                            }
                        }
                    }

                    if (filteredVisits.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 24.dp),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            ConciergeEmptyState(
                                icon = Icons.Outlined.History,
                                title = if (query.isNotBlank()) "Nenhum resultado" else "Nenhuma visita encontrada",
                                description = if (query.isNotBlank()) {
                                    "Tente ajustar os termos de busca ou trocar o filtro selecionado."
                                } else {
                                    "Registre entradas de visitantes, prestadores ou entregadores para acompanhar aqui."
                                },
                                actionLabel = if (query.isBlank()) "Registrar visita" else null,
                                onActionClick = if (query.isBlank()) onNavigateToRegister else null
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(items = filteredVisits, key = { it.id }) { visit ->
                                VisitItem(
                                    visit = visit,
                                    onRegistrarSaida = viewModel::registrarSaida,
                                    onDelete = { visitPendingDelete = it }
                                )
                            }
                            item { Spacer(modifier = Modifier.height(12.dp)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black
            )
        },
        leadingIcon = leadingIcon,
        shape = MaterialTheme.shapes.small,
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = NeoBrutalTokens.borderColor,
            selectedBorderColor = BrutalInk,
            borderWidth = NeoBrutalTokens.ThinBorderWidth,
            selectedBorderWidth = NeoBrutalTokens.BorderWidth
        ),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurface,
            selectedContainerColor = BrutalYellow,
            selectedLabelColor = BrutalInk,
            selectedLeadingIconColor = BrutalInk
        )
    )
}
