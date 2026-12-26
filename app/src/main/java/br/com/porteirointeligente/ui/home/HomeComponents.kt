package br.com.porteirointeligente.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.porteirointeligente.domain.model.Owner
import br.com.porteirointeligente.ui.components.ConciergeAvatar
import br.com.porteirointeligente.ui.components.ConciergeCard
import br.com.porteirointeligente.ui.components.ConciergeMetricCard
import br.com.porteirointeligente.ui.components.ConciergeStatusPill
import br.com.porteirointeligente.ui.theme.BrutalCoral
import br.com.porteirointeligente.ui.theme.BrutalCyan
import br.com.porteirointeligente.ui.theme.BrutalInk
import br.com.porteirointeligente.ui.theme.BrutalMint
import br.com.porteirointeligente.ui.theme.BrutalYellow
import br.com.porteirointeligente.ui.theme.NeoBrutalButton
import br.com.porteirointeligente.ui.theme.NeoBrutalTagButton
import br.com.porteirointeligente.ui.theme.NeoBrutalTokens
import br.com.porteirointeligente.ui.theme.neoBrutalShadow

@Composable
internal fun ConciergePortariaCard(
    selectedOwner: Owner?,
    allOwners: List<Owner>,
    onSelectOwner: (Long) -> Unit,
    onSetOnline: () -> Unit,
    onRegisterVisit: () -> Unit,
    onScan: () -> Unit,
    onManageOwners: () -> Unit
) {
    var ownerMenuExpanded by remember { mutableStateOf(false) }
    val isOffline = selectedOwner?.isCurrentlyOffline() == true
    val inkBorder = NeoBrutalTokens.borderColor

    ConciergeCard(contentPadding = PaddingValues(0.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .background(if (isOffline) BrutalCoral else BrutalYellow)
        )
        HorizontalDivider(
            thickness = NeoBrutalTokens.ThinBorderWidth,
            color = inkBorder
        )

        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ConciergeStatusPill(
                    label = if (isOffline) "Ausente" else "Portaria ativa",
                    accentColor = if (isOffline) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                    containerColor = if (isOffline) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer
                )

                if (allOwners.size > 1) {
                    Box {
                        NeoBrutalTagButton(
                            onClick = { ownerMenuExpanded = true },
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            borderColor = inkBorder
                        ) {
                            Text(
                                text = "TROCAR",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Icon(
                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                contentDescription = "Trocar morador",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        DropdownMenu(
                            expanded = ownerMenuExpanded,
                            onDismissRequest = { ownerMenuExpanded = false }
                        ) {
                            allOwners.forEach { owner ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(owner.nome, fontWeight = FontWeight.Bold)
                                            Text(
                                                text = "Apto ${owner.apartamento}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    leadingIcon = {
                                        if (owner.id == selectedOwner?.id) {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    },
                                    onClick = {
                                        onSelectOwner(owner.id)
                                        ownerMenuExpanded = false
                                    }
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Gerenciar moradores", fontWeight = FontWeight.Bold) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Groups, contentDescription = null)
                                },
                                onClick = {
                                    ownerMenuExpanded = false
                                    onManageOwners()
                                }
                            )
                        }
                    }
                } else if (selectedOwner != null) {
                    NeoBrutalTagButton(
                        onClick = onManageOwners,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        borderColor = inkBorder
                    ) {
                        Text(
                            text = "MORADORES",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (selectedOwner != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onManageOwners)
                ) {
                    ConciergeAvatar(
                        name = selectedOwner.nome,
                        photoUri = selectedOwner.photoUri,
                        size = 48.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedOwner.nome,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val unitInfo = buildString {
                            if (selectedOwner.apartamento.isNotBlank()) {
                                append("Apto ${selectedOwner.apartamento}")
                            }
                            if (selectedOwner.nomeCondominio.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(selectedOwner.nomeCondominio)
                            }
                        }.ifBlank { "Morador ativo" }
                        Text(
                            text = unitInfo,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Text(
                    text = "Configure o primeiro morador",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Cadastre um perfil para emitir o QR Code criptografado e vincular visitas.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isOffline) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 2.dp, bottom = 2.dp)
                        .neoBrutalShadow(
                            shadowColor = NeoBrutalTokens.shadowColor,
                            offsetX = 2.dp,
                            offsetY = 2.dp,
                            cornerRadius = 8.dp
                        ),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(NeoBrutalTokens.ThinBorderWidth, inkBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = selectedOwner?.offlineMessage?.takeIf { it.isNotBlank() }
                                    ?: "Recado de ausência ativo nas leituras do QR.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        NeoBrutalTagButton(
                            onClick = onSetOnline,
                            containerColor = BrutalYellow,
                            borderColor = BrutalInk
                        ) {
                            Text(
                                text = "ONLINE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = BrutalInk
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (selectedOwner == null) {
                NeoBrutalButton(
                    onClick = onManageOwners,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "CADASTRAR MORADOR",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Black
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NeoBrutalButton(
                        onClick = onRegisterVisit,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "NOVA VISITA",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                    }

                    NeoBrutalButton(
                        onClick = onScan,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "LER QR",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun StatsOverviewRow(
    totalVisitsToday: Int,
    activeVisitsCount: Int,
    totalOwners: Int,
    onViewHistory: () -> Unit,
    onManageOwners: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ConciergeMetricCard(
            value = "$totalVisitsToday",
            label = "Hoje",
            accentColor = BrutalYellow,
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onViewHistory)
        )
        ConciergeMetricCard(
            value = "$activeVisitsCount",
            label = "No local",
            accentColor = BrutalMint,
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onViewHistory)
        )
        ConciergeMetricCard(
            value = "$totalOwners",
            label = "Perfis",
            accentColor = BrutalCyan,
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onManageOwners)
        )
    }
}
