package br.com.porteirointeligente.ui.theme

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

object NeoBrutalTokens {
    val BorderWidth: Dp = 2.dp
    val ThinBorderWidth: Dp = 1.5.dp
    val CardShadowOffset: Dp = 4.dp
    val ButtonShadowOffset: Dp = 3.dp
    val PillShadowOffset: Dp = 2.dp

    val borderColor: Color
        @Composable
        @ReadOnlyComposable
        get() = if (LocalIsDarkBrutalTheme.current) BrutalChalk else BrutalInk

    val shadowColor: Color
        @Composable
        @ReadOnlyComposable
        get() = if (LocalIsDarkBrutalTheme.current) BrutalShadowDark else BrutalShadowLight

    val ctaContainerColor: Color
        @Composable
        @ReadOnlyComposable
        get() = BrutalYellow

    val ctaContentColor: Color
        @Composable
        @ReadOnlyComposable
        get() = BrutalInk
}

/**
 * Desenha a sombra sólida deslocada característica do Neobrutalismo (0% blur, 100% opaca).
 */
fun Modifier.neoBrutalShadow(
    shadowColor: Color = BrutalInk,
    offsetX: Dp = NeoBrutalTokens.CardShadowOffset,
    offsetY: Dp = NeoBrutalTokens.CardShadowOffset,
    cornerRadius: Dp = 10.dp
): Modifier = this.drawBehind {
    if (offsetX > 0.dp || offsetY > 0.dp) {
        val radiusPx = cornerRadius.toPx()
        drawRoundRect(
            color = shadowColor,
            topLeft = Offset(offsetX.toPx(), offsetY.toPx()),
            size = size,
            cornerRadius = CornerRadius(radiusPx, radiusPx)
        )
    }
}

/**
 * Botão Neobrutalista com borda grossa de tinta, sombra dura deslocada e
 * afundamento físico ao pressionar (efeito mecânico sobre a sombra).
 */
@Composable
fun NeoBrutalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = NeoBrutalTokens.ctaContainerColor,
    contentColor: Color = NeoBrutalTokens.ctaContentColor,
    borderColor: Color = NeoBrutalTokens.borderColor,
    shadowColor: Color = NeoBrutalTokens.shadowColor,
    shadowOffset: Dp = NeoBrutalTokens.ButtonShadowOffset,
    cornerRadius: Dp = 8.dp,
    height: Dp = 50.dp,
    shape: Shape = MaterialTheme.shapes.medium,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val shift by animateDpAsState(
        targetValue = if (isPressed && enabled) shadowOffset else 0.dp,
        animationSpec = tween(durationMillis = 80),
        label = "brutal_btn_shift"
    )
    val activeShadow = (shadowOffset - shift).coerceAtLeast(0.dp)
    val effectiveShadowColor = if (enabled) shadowColor else borderColor.copy(alpha = 0.25f)
    val effectiveBorderColor = if (enabled) borderColor else borderColor.copy(alpha = 0.4f)

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = shape,
        border = BorderStroke(NeoBrutalTokens.BorderWidth, effectiveBorderColor),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            disabledElevation = 0.dp
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        contentPadding = contentPadding,
        modifier = modifier
            .height(height)
            .offset { IntOffset(shift.roundToPx(), shift.roundToPx()) }
            .neoBrutalShadow(
                shadowColor = effectiveShadowColor,
                offsetX = activeShadow,
                offsetY = activeShadow,
                cornerRadius = cornerRadius
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            content = content
        )
    }
}

/**
 * Etiqueta/chip clicável compacta com sombra exata (sem expansão de 48dp do Surface M3).
 */
@Composable
fun NeoBrutalTagButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = BrutalYellow,
    borderColor: Color = NeoBrutalTokens.borderColor,
    shadowColor: Color = NeoBrutalTokens.shadowColor,
    cornerRadius: Dp = 6.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
    content: @Composable RowScope.() -> Unit
) {
    val tagShape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .padding(end = 2.dp, bottom = 2.dp)
            .neoBrutalShadow(
                shadowColor = shadowColor,
                offsetX = 2.dp,
                offsetY = 2.dp,
                cornerRadius = cornerRadius
            )
            .clip(tagShape)
            .background(containerColor)
            .border(NeoBrutalTokens.ThinBorderWidth, borderColor, tagShape)
            .clickable(onClick = onClick)
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            content = content
        )
    }
}


/**
 * Alternador (switch) Neobrutalista: trilho quadrado com borda grossa, sombra dura
 * e cursor que encaixa mecanicamente com um leve deslocamento.
 */
@Composable
fun NeoBrutalToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(5.dp)
    val inkBorder = NeoBrutalTokens.borderColor
    val trackColor = if (checked) BrutalMint else MaterialTheme.colorScheme.surfaceVariant
    val thumbColor = if (checked) BrutalInk else inkBorder.copy(alpha = if (enabled) 0.75f else 0.35f)

    Box(
        modifier = modifier
            .padding(end = 2.dp, bottom = 2.dp)
            .size(width = 52.dp, height = 28.dp)
            .neoBrutalShadow(
                shadowColor = NeoBrutalTokens.shadowColor,
                offsetX = 2.dp,
                offsetY = 2.dp,
                cornerRadius = 5.dp
            )
            .clip(shape)
            .background(if (enabled) trackColor else trackColor.copy(alpha = 0.35f))
            .border(NeoBrutalTokens.BorderWidth, if (enabled) inkBorder else inkBorder.copy(alpha = 0.4f), shape)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(thumbColor)
                .border(1.5.dp, if (enabled) inkBorder else inkBorder.copy(alpha = 0.4f), RoundedCornerShape(3.dp))
        )
    }
}

/**
 * Radio Button Neobrutalista: quadrado com borda dura e miolo quadrado preenchido.
 */
@Composable
fun NeoBrutalRadioButton(
    selected: Boolean,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(4.dp)
    val inkBorder = NeoBrutalTokens.borderColor
    val clickModifier = if (onClick != null && enabled) Modifier.clickable(onClick = onClick) else Modifier

    Box(
        modifier = modifier
            .padding(end = 2.dp, bottom = 2.dp)
            .size(24.dp)
            .neoBrutalShadow(
                shadowColor = NeoBrutalTokens.shadowColor,
                offsetX = 2.dp,
                offsetY = 2.dp,
                cornerRadius = 4.dp
            )
            .clip(shape)
            .background(if (selected) BrutalYellow else MaterialTheme.colorScheme.surface)
            .border(NeoBrutalTokens.BorderWidth, inkBorder, shape)
            .then(clickModifier),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(BrutalInk)
            )
        }
    }
}

/**
 * Diálogo Neobrutalista com cartão de borda grossa, sombra dura deslocada
 * e ações alinhadas à direita. Substitui o AlertDialog arredondado padrão.
 */
@Composable
fun NeoBrutalDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(end = 5.dp, bottom = 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .neoBrutalShadow(
                        shadowColor = NeoBrutalTokens.shadowColor,
                        offsetX = 5.dp,
                        offsetY = 5.dp,
                        cornerRadius = 10.dp
                    )
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(NeoBrutalTokens.BorderWidth, NeoBrutalTokens.borderColor, MaterialTheme.shapes.large)
                    .padding(20.dp)
            ) {
                if (icon != null) {
                    Box(modifier = Modifier.padding(bottom = 10.dp)) { icon() }
                }
                title()
                Spacer(modifier = Modifier.height(10.dp))
                text()
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dismissButton?.invoke()
                    confirmButton()
                }
            }
        }
    }
}


/** Ação principal compacta para diálogos neobrutalistas. */
@Composable
fun NeoBrutalDialogButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = BrutalYellow,
    contentColor: Color = BrutalInk
) {
    NeoBrutalButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = containerColor,
        contentColor = contentColor,
        height = 44.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Black
        )
    }
}

/** Ação secundária compacta (cancelar/fechar) para diálogos neobrutalistas. */
@Composable
fun NeoBrutalDialogCancelButton(
    onClick: () -> Unit,
    text: String = "Cancelar",
    modifier: Modifier = Modifier
) {
    NeoBrutalButton(
        onClick = onClick,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        height = 44.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
    }
}
