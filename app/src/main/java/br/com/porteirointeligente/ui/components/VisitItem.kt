package br.com.porteirointeligente.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Schedule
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.porteirointeligente.domain.model.Visit
import br.com.porteirointeligente.domain.model.VisitStatus
import br.com.porteirointeligente.ui.theme.BrutalCoralLight
import br.com.porteirointeligente.ui.theme.BrutalInk
import br.com.porteirointeligente.ui.theme.BrutalMint
import br.com.porteirointeligente.ui.theme.NeoBrutalButton
import br.com.porteirointeligente.ui.theme.NeoBrutalTokens
import br.com.porteirointeligente.ui.theme.neoBrutalShadow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VisitItem(
    visit: Visit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    initiallyExpanded: Boolean = false,
    onRegistrarSaida: ((Visit) -> Unit)? = null,
    onDelete: ((Visit) -> Unit)? = null
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }

    val statusAccent = when (visit.status) {
        VisitStatus.ENTRADA_REGISTRADA -> MaterialTheme.colorScheme.secondary
        VisitStatus.SAIDA_REGISTRADA -> MaterialTheme.colorScheme.onSurfaceVariant
        VisitStatus.CANCELADA -> MaterialTheme.colorScheme.error
    }
    val statusContainer = when (visit.status) {
        VisitStatus.ENTRADA_REGISTRADA -> MaterialTheme.colorScheme.secondaryContainer
        VisitStatus.SAIDA_REGISTRADA -> MaterialTheme.colorScheme.surfaceVariant
        VisitStatus.CANCELADA -> MaterialTheme.colorScheme.errorContainer
    }
    val statusLabel = visit.status.displayName()
    val inkBorder = NeoBrutalTokens.borderColor

    val rotationAngle by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "visit_expand_rotation"
    )
    val relativeTime = remember(visit.dataEntrada) { formatRelativeTime(visit.dataEntrada) }
    val initials = remember(visit.nome) { extractInitials(visit.nome) }

    val accessibilityLabel = remember(visit, expanded, statusLabel) {
        buildString {
            append("Visita de ${visit.nome}, Apartamento ${visit.apartamento}. ")
            append("Status: $statusLabel. ")
            if (visit.motivo.isNotBlank()) append("Motivo: ${visit.motivo}. ")
            append(if (expanded) "Toque para recolher detalhes." else "Toque para expandir detalhes.")
        }
    }

    ConciergeCard(
        modifier = modifier
            .animateContentSize(animationSpec = tween(220))
            .semantics {
                contentDescription = accessibilityLabel
                role = Role.Button
            },
        onClick = {
            expanded = !expanded
            onClick()
        },
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val badgeShape = RoundedCornerShape(8.dp)
            Box(
                modifier = Modifier
                    .padding(end = 2.dp, bottom = 2.dp)
                    .size(44.dp)
                    .neoBrutalShadow(
                        shadowColor = NeoBrutalTokens.shadowColor,
                        offsetX = 2.dp,
                        offsetY = 2.dp,
                        cornerRadius = 8.dp
                    )
                    .clip(badgeShape)
                    .background(statusContainer)
                    .border(NeoBrutalTokens.ThinBorderWidth, inkBorder, badgeShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = statusAccent
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = visit.nome,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    visit.placa?.takeIf { it.isNotBlank() }?.let { plate ->
                        MercosulPlateBadge(plate = plate)
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))

                val subtitle = buildString {
                    append("Apto ${visit.apartamento}")
                    if (visit.motivo.isNotBlank()) {
                        append(" • ${visit.motivo}")
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(7.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConciergeStatusPill(
                        label = statusLabel,
                        accentColor = statusAccent,
                        containerColor = statusContainer
                    )
                    Text(
                        text = relativeTime,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, inkBorder, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "Recolher" else "Expandir",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { rotationZ = rotationAngle }
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HorizontalDivider(thickness = NeoBrutalTokens.ThinBorderWidth, color = inkBorder)
                Spacer(modifier = Modifier.height(2.dp))

                VisitDetailRow(
                    icon = Icons.Outlined.Home,
                    label = "Destino",
                    value = "Apartamento ${visit.apartamento}"
                )
                if (visit.documento.isNotBlank()) {
                    VisitDetailRow(
                        icon = Icons.Outlined.Badge,
                        label = "Documento",
                        value = visit.documento
                    )
                }
                if (visit.telefone.isNotBlank()) {
                    VisitDetailRow(
                        icon = Icons.Outlined.Phone,
                        label = "Telefone",
                        value = visit.telefone
                    )
                }
                if (!visit.placa.isNullOrBlank()) {
                    VisitDetailRow(
                        icon = Icons.Outlined.DirectionsCar,
                        label = "Placa",
                        value = visit.placa.uppercase()
                    )
                }
                if (visit.motivo.isNotBlank()) {
                    VisitDetailRow(
                        icon = Icons.Outlined.Description,
                        label = "Motivo",
                        value = visit.motivo
                    )
                }
                VisitDetailRow(
                    icon = Icons.Outlined.Schedule,
                    label = "Entrada",
                    value = formatDateTime(visit.dataEntrada)
                )
                visit.dataSaida?.let { exitTime ->
                    VisitDetailRow(
                        icon = Icons.Outlined.CheckCircle,
                        label = "Saída",
                        value = formatDateTime(exitTime)
                    )
                }

                val canCheckout = visit.status == VisitStatus.ENTRADA_REGISTRADA && onRegistrarSaida != null
                if (canCheckout || onDelete != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (canCheckout) {
                            NeoBrutalButton(
                                onClick = { onRegistrarSaida?.invoke(visit) },
                                containerColor = BrutalMint,
                                contentColor = BrutalInk,
                                shadowOffset = 2.5.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "REGISTRAR SAÍDA",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                        if (onDelete != null) {
                            NeoBrutalButton(
                                onClick = { onDelete.invoke(visit) },
                                containerColor = BrutalCoralLight,
                                contentColor = BrutalInk,
                                shadowOffset = 2.5.dp,
                                modifier = Modifier.height(44.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = "Excluir visita",
                                    modifier = Modifier.size(16.dp)
                                )
                                if (!canCheckout) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "EXCLUIR",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MercosulPlateBadge(plate: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .padding(end = 2.dp, bottom = 2.dp)
            .neoBrutalShadow(
                shadowColor = BrutalInk,
                offsetX = 2.dp,
                offsetY = 2.dp,
                cornerRadius = 4.dp
            )
            .border(1.5.dp, BrutalInk, RoundedCornerShape(4.dp)),
        shape = RoundedCornerShape(4.dp),
        color = Color.White
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .background(Color(0xFF003399))
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "BRASIL",
                    color = Color.White,
                    fontSize = 6.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.8.sp
                )
            }
            Text(
                text = plate.uppercase(),
                color = BrutalInk,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
private fun VisitDetailRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = "$label:",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

fun extractInitials(name: String): String {
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        words.isEmpty() -> "V"
        words.size == 1 -> words[0].take(1).uppercase()
        else -> "${words[0].first()}${words[1].first()}".uppercase()
    }
}

fun VisitStatus.displayName(): String = when (this) {
    VisitStatus.ENTRADA_REGISTRADA -> "No local"
    VisitStatus.SAIDA_REGISTRADA -> "Concluída"
    VisitStatus.CANCELADA -> "Cancelada"
}

fun formatRelativeTime(timestamp: Long, now: Long = System.currentTimeMillis()): String {
    val diff = now - timestamp
    val minutes = diff / (60 * 1000L)
    val hours = diff / (3600 * 1000L)
    val days = diff / (24 * 3600 * 1000L)

    return when {
        diff <= 0L -> "Agora"
        minutes < 1L -> "Agora há pouco"
        minutes < 60L -> "Há $minutes min"
        hours < 24L -> "Há ${hours}h"
        days == 1L -> "Ontem"
        days < 7L -> "Há $days dias"
        else -> formatDateTime(timestamp)
    }
}

fun formatDateTime(timestamp: Long): String {
    val formatter = SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt", "BR"))
    return formatter.format(Date(timestamp))
}
