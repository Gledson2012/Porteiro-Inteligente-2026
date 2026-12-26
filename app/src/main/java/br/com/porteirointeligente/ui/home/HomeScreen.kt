package br.com.porteirointeligente.ui.home

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import br.com.porteirointeligente.ui.components.AppSignature
import br.com.porteirointeligente.ui.components.ConciergeEmptyState
import br.com.porteirointeligente.ui.components.ConciergeSectionHeader
import br.com.porteirointeligente.ui.components.ShimmerCard
import br.com.porteirointeligente.ui.components.VisitItem
import br.com.porteirointeligente.ui.theme.BrutalInk
import br.com.porteirointeligente.ui.theme.BrutalYellow
import br.com.porteirointeligente.ui.theme.NeoBrutalTokens
import br.com.porteirointeligente.ui.theme.neoBrutalShadow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigateToScanner: () -> Unit,
    onNavigateToRegisterVisit: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToOwners: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    when (val state = uiState) {
        is HomeUIState.Loading -> {
            HomeLoadingState(modifier = Modifier.fillMaxSize())
        }
        is HomeUIState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Erro ao carregar dados: ${state.message}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        is HomeUIState.Success -> {
            val greeting = remember { getGreeting() }
            val currentDate = remember {
                SimpleDateFormat("EEE, d 'de' MMM", Locale("pt", "BR"))
                    .format(Date())
                    .replaceFirstChar { it.titlecase(Locale("pt", "BR")) }
            }

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    Column {
                        TopAppBar(
                            title = {
                                Column {
                                    Text(
                                        text = "$greeting • $currentDate".uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Porteiro Inteligente",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Black,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            actions = {
                                Surface(
                                    onClick = onNavigateToScanner,
                                    shape = RoundedCornerShape(8.dp),
                                    color = BrutalYellow,
                                    border = BorderStroke(NeoBrutalTokens.BorderWidth, BrutalInk),
                                    modifier = Modifier
                                        .padding(end = 14.dp, bottom = 3.dp)
                                        .size(42.dp)
                                        .neoBrutalShadow(
                                            shadowColor = NeoBrutalTokens.shadowColor,
                                            offsetX = 3.dp,
                                            offsetY = 3.dp,
                                            cornerRadius = 8.dp
                                        )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.QrCodeScanner,
                                            contentDescription = "Escanear QR Code",
                                            tint = BrutalInk,
                                            modifier = Modifier.size(22.dp)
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
                }
            ) { padding ->
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        ConciergePortariaCard(
                            selectedOwner = state.selectedOwner,
                            allOwners = state.allOwners,
                            onSelectOwner = viewModel::selecionarMorador,
                            onSetOnline = viewModel::setOnline,
                            onRegisterVisit = onNavigateToRegisterVisit,
                            onScan = onNavigateToScanner,
                            onManageOwners = onNavigateToOwners
                        )
                    }

                    item {
                        StatsOverviewRow(
                            totalVisitsToday = state.totalVisitsToday,
                            activeVisitsCount = state.activeVisitsCount,
                            totalOwners = state.allOwners.size,
                            onViewHistory = onNavigateToHistory,
                            onManageOwners = onNavigateToOwners
                        )
                    }

                    item {
                        ConciergeSectionHeader(
                            title = "Visitas recentes",
                            subtitle = if (state.recentVisits.isEmpty()) "Nenhum registro recente"
                            else "${state.recentVisits.size} últimas entradas",
                            actionLabel = "Histórico",
                            onActionClick = onNavigateToHistory
                        )
                    }

                    if (state.recentVisits.isEmpty()) {
                        item {
                            ConciergeEmptyState(
                                icon = Icons.Outlined.Schedule,
                                title = "Nenhuma visita registrada",
                                description = "Registre a primeira entrada ou escaneie o QR Code de um morador.",
                                actionLabel = "Registrar visita",
                                onActionClick = onNavigateToRegisterVisit
                            )
                        }
                    } else {
                        items(items = state.recentVisits, key = { it.id }) { visit ->
                            VisitItem(
                                visit = visit,
                                onRegistrarSaida = viewModel::registrarSaida
                            )
                        }
                    }

                    item { AppSignature() }
                    item { Spacer(modifier = Modifier.height(8.dp)) }
                }
            }
        }
    }
}

@Composable
private fun HomeLoadingState(modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { ShimmerCard(modifier = Modifier.fillMaxWidth()) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(3) { ShimmerCard(modifier = Modifier.weight(1f)) }
            }
        }
        repeat(3) {
            item { ShimmerCard(modifier = Modifier.fillMaxWidth()) }
        }
    }
}

private fun getGreeting(): String {
    return when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 0..5 -> "Boa madrugada"
        in 6..11 -> "Bom dia"
        in 12..17 -> "Boa tarde"
        else -> "Boa noite"
    }
}
