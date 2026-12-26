package br.com.porteirointeligente.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import br.com.porteirointeligente.ui.theme.NeoBrutalTokens
import br.com.porteirointeligente.ui.theme.neoBrutalShadow

@Composable
fun ShimmerEffect(
    modifier: Modifier = Modifier,
    height: Dp = 16.dp,
    shape: RoundedCornerShape = RoundedCornerShape(4.dp)
) {
    val base = MaterialTheme.colorScheme.surfaceVariant
    val highlight = MaterialTheme.colorScheme.surface
    val shimmerColors = listOf(base, highlight, base)

    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_translate"
    )

    val brush = Brush.linearGradient(
        colors = shimmerColors,
        start = Offset.Zero,
        end = Offset(x = translateAnim, y = translateAnim)
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(brush)
    )
}

@Composable
fun ShimmerCard(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(end = 4.dp, bottom = 4.dp)
            .neoBrutalShadow(
                shadowColor = NeoBrutalTokens.shadowColor,
                offsetX = 4.dp,
                offsetY = 4.dp,
                cornerRadius = 10.dp
            ),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(NeoBrutalTokens.BorderWidth, NeoBrutalTokens.borderColor)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            ShimmerEffect(height = 14.dp, modifier = Modifier.fillMaxWidth(0.55f))
            Spacer(modifier = Modifier.height(10.dp))
            ShimmerEffect(height = 12.dp, modifier = Modifier.fillMaxWidth(0.35f))
            Spacer(modifier = Modifier.height(10.dp))
            ShimmerEffect(height = 12.dp, modifier = Modifier.fillMaxWidth(0.8f))
        }
    }
}

@Composable
fun ShimmerProfileCard() {
    Surface(
        modifier = modifierProfileShadow(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(NeoBrutalTokens.BorderWidth, NeoBrutalTokens.borderColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(NeoBrutalTokens.BorderWidth, NeoBrutalTokens.borderColor, RoundedCornerShape(8.dp))
            )
        }
    }
}

@Composable
private fun modifierProfileShadow(): Modifier = Modifier
    .fillMaxWidth()
    .padding(end = 4.dp, bottom = 4.dp)
    .neoBrutalShadow(
        shadowColor = NeoBrutalTokens.shadowColor,
        offsetX = 4.dp,
        offsetY = 4.dp,
        cornerRadius = 10.dp
    )
