package br.com.porteirointeligente.ui.splash

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.porteirointeligente.BuildConfig
import br.com.porteirointeligente.R
import br.com.porteirointeligente.ui.theme.BrutalInk
import br.com.porteirointeligente.ui.theme.BrutalMintLight
import br.com.porteirointeligente.ui.theme.BrutalYellow
import br.com.porteirointeligente.ui.theme.SurfaceLight
import br.com.porteirointeligente.ui.theme.neoBrutalShadow
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onSplashFinished: () -> Unit
) {
    var started by remember { mutableStateOf(false) }

    val logoScale by animateFloatAsState(
        targetValue = if (started) 1f else 0.90f,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "logoScale"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 450),
        label = "contentAlpha"
    )
    val progress by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
        label = "splashProgress"
    )

    LaunchedEffect(Unit) {
        started = true
        delay(1350)
        onSplashFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceLight)
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 28.dp)
                .alpha(contentAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                modifier = Modifier
                    .padding(end = 6.dp, bottom = 6.dp)
                    .size(112.dp)
                    .scale(logoScale)
                    .neoBrutalShadow(
                        shadowColor = BrutalInk,
                        offsetX = 6.dp,
                        offsetY = 6.dp,
                        cornerRadius = 12.dp
                    ),
                shape = RoundedCornerShape(12.dp),
                color = BrutalYellow,
                border = BorderStroke(3.dp, BrutalInk)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_foreground),
                        contentDescription = "Porteiro Inteligente",
                        modifier = Modifier.size(82.dp)
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            Text(
                text = "Porteiro Inteligente",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Black,
                color = BrutalInk,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Gestão de Portaria Simplificada",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = BrutalInk.copy(alpha = 0.8f),
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(14.dp))

            Surface(
                modifier = Modifier
                    .padding(end = 2.dp, bottom = 2.dp)
                    .neoBrutalShadow(
                        shadowColor = BrutalInk,
                        offsetX = 2.dp,
                        offsetY = 2.dp,
                        cornerRadius = 6.dp
                    ),
                shape = RoundedCornerShape(6.dp),
                color = BrutalMintLight,
                border = BorderStroke(2.dp, BrutalInk)
            ) {
                Text(
                    text = "QR Code • Visitas • Offline",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Black,
                    color = BrutalInk,
                    textAlign = TextAlign.Center,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            Spacer(Modifier.height(36.dp))

            Box(
                modifier = Modifier
                    .padding(end = 3.dp, bottom = 3.dp)
                    .width(180.dp)
                    .height(14.dp)
                    .neoBrutalShadow(
                        shadowColor = BrutalInk,
                        offsetX = 3.dp,
                        offsetY = 3.dp,
                        cornerRadius = 4.dp
                    )
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White)
                    .border(2.dp, BrutalInk, RoundedCornerShape(4.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress)
                        .background(BrutalYellow)
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp)
                .alpha(contentAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "Gledson Cristi Ribeiro dos Santos • Família Venâncio",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = BrutalInk.copy(alpha = 0.75f),
                textAlign = TextAlign.Center
            )
            Text(
                text = "v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = BrutalInk.copy(alpha = 0.55f)
            )
        }
    }
}
