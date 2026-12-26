package br.com.porteirointeligente.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import br.com.porteirointeligente.ui.theme.BrutalInk
import br.com.porteirointeligente.ui.theme.BrutalYellow
import br.com.porteirointeligente.ui.theme.NeoBrutalButton
import br.com.porteirointeligente.ui.theme.NeoBrutalTagButton
import br.com.porteirointeligente.ui.theme.NeoBrutalTokens
import br.com.porteirointeligente.ui.theme.neoBrutalShadow
import br.com.porteirointeligente.util.PhotoSaver
import coil.compose.AsyncImage

/**
 * Superfície padrão Neobrutalista: fundo sólido + borda grossa 2dp + sombra dura deslocada 4dp.
 * Quando clicável, afunda mecanicamente sobre a própria sombra ao toque.
 */
@Composable
fun ConciergeCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = NeoBrutalTokens.borderColor,
    shape: Shape = MaterialTheme.shapes.large,
    shadowOffset: Dp = NeoBrutalTokens.CardShadowOffset,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shadowColor = NeoBrutalTokens.shadowColor

    if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val shift by animateDpAsState(
            targetValue = if (isPressed) 2.5.dp else 0.dp,
            animationSpec = tween(durationMillis = 80),
            label = "brutal_card_shift"
        )
        val activeShadow = (shadowOffset - shift).coerceAtLeast(1.dp)

        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            modifier = modifier
                .fillMaxWidth()
                .padding(end = shadowOffset, bottom = shadowOffset)
                .offset { IntOffset(shift.roundToPx(), shift.roundToPx()) }
                .neoBrutalShadow(
                    shadowColor = shadowColor,
                    offsetX = activeShadow,
                    offsetY = activeShadow,
                    cornerRadius = 10.dp
                ),
            shape = shape,
            color = containerColor,
            border = BorderStroke(NeoBrutalTokens.BorderWidth, borderColor),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .padding(end = shadowOffset, bottom = shadowOffset)
                .neoBrutalShadow(
                    shadowColor = shadowColor,
                    offsetX = shadowOffset,
                    offsetY = shadowOffset,
                    cornerRadius = 10.dp
                ),
            shape = shape,
            color = containerColor,
            border = BorderStroke(NeoBrutalTokens.BorderWidth, borderColor),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

/**
 * Cabeçalho de seção Neobrutalista com marcador geométrico amarelo e botão-etiqueta com borda dura.
 */
@Composable
fun ConciergeSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val inkBorder = NeoBrutalTokens.borderColor
    val shadowColor = NeoBrutalTokens.shadowColor

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(8.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(BrutalYellow)
                    .border(NeoBrutalTokens.ThinBorderWidth, inkBorder, RoundedCornerShape(3.dp))
            )
            Column {
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            NeoBrutalTagButton(
                onClick = onActionClick,
                containerColor = BrutalYellow,
                borderColor = BrutalInk,
                shadowColor = shadowColor
            ) {
                Text(
                    text = actionLabel.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = BrutalInk
                )
            }
        }
    }
}

/**
 * Etiqueta quadrada Neobrutalista de status com borda sólida e sombra dura 2dp.
 */
@Composable
fun ConciergeStatusPill(
    label: String,
    accentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
    showDot: Boolean = true
) {
    val inkBorder = NeoBrutalTokens.borderColor
    val shadowColor = NeoBrutalTokens.shadowColor

    Surface(
        modifier = modifier
            .padding(end = 2.dp, bottom = 2.dp)
            .neoBrutalShadow(
                shadowColor = shadowColor,
                offsetX = NeoBrutalTokens.PillShadowOffset,
                offsetY = NeoBrutalTokens.PillShadowOffset,
                cornerRadius = 6.dp
            ),
        shape = RoundedCornerShape(6.dp),
        color = containerColor,
        border = BorderStroke(NeoBrutalTokens.ThinBorderWidth, inkBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(accentColor)
                        .border(1.dp, inkBorder, RoundedCornerShape(2.dp))
                )
            }
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                color = accentColor,
                maxLines = 1
            )
        }
    }
}

/**
 * Bloco de ação rápida Neobrutalista com carimbo quadrado de ícone.
 */
@Composable
fun ConciergeQuickAction(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    accentContainer: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val inkBorder = NeoBrutalTokens.borderColor
    ConciergeCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .neoBrutalShadow(
                    shadowColor = NeoBrutalTokens.shadowColor,
                    offsetX = 2.dp,
                    offsetY = 2.dp,
                    cornerRadius = 6.dp
                )
                .clip(MaterialTheme.shapes.small)
                .background(accentContainer)
                .border(NeoBrutalTokens.ThinBorderWidth, inkBorder, MaterialTheme.shapes.small),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Cartão compacto de métrica Neobrutalista com faixa superior cromática e tipografia Black.
 */
@Composable
fun ConciergeMetricCard(
    value: String,
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface
) {
    ConciergeCard(
        modifier = modifier,
        containerColor = containerColor,
        shadowOffset = 3.dp,
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .background(accentColor)
        )
        HorizontalDivider(
            thickness = NeoBrutalTokens.ThinBorderWidth,
            color = NeoBrutalTokens.borderColor
        )
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Avatar quadrado Neobrutalista com moldura preta grossa, sombra sólida e fundo Amarelo Solar.
 */
@Composable
fun ConciergeAvatar(
    name: String,
    photoUri: String?,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp
) {
    val context = LocalContext.current
    val resolvedUri = remember(photoUri) {
        if (!photoUri.isNullOrBlank()) PhotoSaver.resolvePhotoUri(context, photoUri) else null
    }
    val initials = remember(name) {
        name.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifBlank { "P" }
    }
    val avatarShape = RoundedCornerShape(8.dp)
    val inkBorder = NeoBrutalTokens.borderColor

    Box(
        modifier = modifier
            .padding(end = 2.dp, bottom = 2.dp)
            .size(size)
            .neoBrutalShadow(
                shadowColor = NeoBrutalTokens.shadowColor,
                offsetX = 2.5.dp,
                offsetY = 2.5.dp,
                cornerRadius = 8.dp
            )
            .clip(avatarShape)
            .background(BrutalYellow)
            .border(NeoBrutalTokens.BorderWidth, inkBorder, avatarShape),
        contentAlignment = Alignment.Center
    ) {
        if (!resolvedUri.isNullOrBlank()) {
            AsyncImage(
                model = resolvedUri,
                contentDescription = "Foto de $name",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(avatarShape)
            )
        } else {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = BrutalInk
            )
        }
    }
}

/**
 * Estado vazio Neobrutalista com selo quadrado sombreado e botão mecânico amarelo.
 */
@Composable
fun ConciergeEmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val inkBorder = NeoBrutalTokens.borderColor
    ConciergeCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .padding(end = 3.dp, bottom = 3.dp)
                    .size(58.dp)
                    .neoBrutalShadow(
                        shadowColor = NeoBrutalTokens.shadowColor,
                        offsetX = 3.dp,
                        offsetY = 3.dp,
                        cornerRadius = 8.dp
                    )
                    .clip(RoundedCornerShape(8.dp))
                    .background(BrutalYellow)
                    .border(NeoBrutalTokens.BorderWidth, inkBorder, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = BrutalInk,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (!actionLabel.isNullOrBlank() && onActionClick != null) {
                Spacer(modifier = Modifier.height(20.dp))
                NeoBrutalButton(onClick = onActionClick) {
                    Text(
                        text = actionLabel.uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }
    }
}

/**
 * Linha clicável Neobrutalista com ícone em bloco quadrado contornado e sombreado.
 */
@Composable
fun ConciergeListRow(
    title: String,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingTint: Color = BrutalInk,
    leadingContainer: Color = BrutalYellow,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val inkBorder = NeoBrutalTokens.borderColor
    val effectiveTint = if (leadingContainer == BrutalYellow) BrutalInk else leadingTint

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Box(
                modifier = Modifier
                    .padding(end = 2.dp, bottom = 2.dp)
                    .size(40.dp)
                    .neoBrutalShadow(
                        shadowColor = NeoBrutalTokens.shadowColor,
                        offsetX = 2.dp,
                        offsetY = 2.dp,
                        cornerRadius = 6.dp
                    )
                    .clip(MaterialTheme.shapes.small)
                    .background(leadingContainer)
                    .border(NeoBrutalTokens.ThinBorderWidth, inkBorder, MaterialTheme.shapes.small),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = effectiveTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(12.dp))
            trailing()
        }
    }
}
