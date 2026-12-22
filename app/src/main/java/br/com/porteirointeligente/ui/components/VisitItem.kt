package br.com.porteirointeligente.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(statusContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(6.dp))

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
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Icon(
                imageVector = Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Recolher" else "Expandir",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = rotationAngle }
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (canCheckout) {
                            Button(
                                onClick = { onRegistrarSaida?.invoke(visit) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp),
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Registrar saída", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        if (onDelete != null) {
                            OutlinedButton(
                                onClick = { onDelete.invoke(visit) },
                                modifier = Modifier.height(42.dp),
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = "Excluir visita",
                                    modifier = Modifier.size(16.dp)
                                )
                                if (!canCheckout) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Excluir", style = MaterialTheme.typography.labelMedium)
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
        modifier = modifier.border(1.dp, Color(0xFF1E293B), RoundedCornerShape(4.dp)),
        shape = RoundedCornerShape(4.dp),
        color = Color.White
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .background(Color(0xFF003399))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "BRASIL",
                    color = Color.White,
                    fontSize = 6.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
            }
            Text(
                text = plate.uppercase(),
                color = Color(0xFF111827),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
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
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = "$label:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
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
