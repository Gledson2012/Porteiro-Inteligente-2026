package br.com.porteirointeligente.ui.onboarding

import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.porteirointeligente.ui.theme.BrutalCyanLight
import br.com.porteirointeligente.ui.theme.BrutalInk
import br.com.porteirointeligente.ui.theme.BrutalMintLight
import br.com.porteirointeligente.ui.theme.BrutalYellow
import br.com.porteirointeligente.ui.theme.NeoBrutalButton
import br.com.porteirointeligente.ui.theme.NeoBrutalTagButton
import br.com.porteirointeligente.ui.theme.NeoBrutalTokens
import br.com.porteirointeligente.ui.theme.neoBrutalShadow
import kotlinx.coroutines.launch

private data class OnboardingPage(
    val badge: String,
    val icon: ImageVector,
    val title: String,
    val description: String,
    val blockColor: Color
)

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(
    onOnboardingFinished: () -> Unit
) {
    val scope = rememberCoroutineScope()

    val pages = listOf(
        OnboardingPage(
            badge = "PRIVACIDADE LGPD",
            icon = Icons.Outlined.QrCode2,
            title = "QR Code criptografado",
            description = "Seu código único abre o WhatsApp direto para entregas sem expor seu telefone em placas físicas.",
            blockColor = BrutalYellow
        ),
        OnboardingPage(
            badge = "LIVRO DIGITAL",
            icon = Icons.AutoMirrored.Outlined.FactCheck,
            title = "Controle de visitas ágil",
            description = "Registre entradas, saídas e placas Mercosul em segundos com busca instantânea e exportação em CSV.",
            blockColor = BrutalMintLight
        ),
        OnboardingPage(
            badge = "MODO AUSENTE",
            icon = Icons.Outlined.NotificationsOff,
            title = "Recados quando não estiver",
            description = "Ative o modo ausente por 1h, 4h ou até amanhã e oriente entregadores automaticamente ao escanear.",
            blockColor = BrutalCyanLight
        )
    )

    val pagerState = rememberPagerState(pageCount = { pages.size })
    val isLastPage = pagerState.currentPage == pages.size - 1
    val inkBorder = NeoBrutalTokens.borderColor

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PORTEIRO INTELIGENTE",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!isLastPage) {
                NeoBrutalTagButton(
                    onClick = onOnboardingFinished,
                    containerColor = MaterialTheme.colorScheme.surface,
                    borderColor = inkBorder
                ) {
                    Text(
                        text = "PULAR",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { pageIndex ->
            OnboardingPageContent(page = pages[pageIndex])
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 24.dp)
            ) {
                repeat(pages.size) { index ->
                    val selected = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .size(width = if (selected) 28.dp else 12.dp, height = 10.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                if (selected) BrutalYellow
                                else MaterialTheme.colorScheme.surface
                            )
                            .border(1.5.dp, inkBorder, RoundedCornerShape(3.dp))
                    )
                }
            }

            NeoBrutalButton(
                onClick = {
                    if (isLastPage) {
                        onOnboardingFinished()
                    } else {
                        scope.launch {
                            pagerState.animateScrollToPage(
                                page = pagerState.currentPage + 1,
                                animationSpec = tween(320)
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Text(
                    text = if (isLastPage) "COMEÇAR AGORA" else "PRÓXIMO",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

@Composable
private fun OnboardingPageContent(page: OnboardingPage) {
    val inkBorder = NeoBrutalTokens.borderColor

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier
                .padding(end = 5.dp, bottom = 5.dp)
                .size(116.dp)
                .neoBrutalShadow(
                    shadowColor = NeoBrutalTokens.shadowColor,
                    offsetX = 5.dp,
                    offsetY = 5.dp,
                    cornerRadius = 12.dp
                ),
            shape = RoundedCornerShape(12.dp),
            color = page.blockColor,
            border = BorderStroke(2.5.dp, BrutalInk)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = page.icon,
                    contentDescription = null,
                    modifier = Modifier.size(52.dp),
                    tint = BrutalInk
                )
            }
        }

        Spacer(Modifier.height(26.dp))

        Surface(
            modifier = Modifier
                .padding(end = 2.dp, bottom = 2.dp)
                .neoBrutalShadow(
                    shadowColor = NeoBrutalTokens.shadowColor,
                    offsetX = 2.dp,
                    offsetY = 2.dp,
                    cornerRadius = 6.dp
                ),
            shape = RoundedCornerShape(6.dp),
            color = page.blockColor,
            border = BorderStroke(1.5.dp, inkBorder)
        ) {
            Text(
                text = page.badge,
                style = MaterialTheme.typography.labelSmall,
                color = BrutalInk,
                fontWeight = FontWeight.Black,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = page.title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = page.description,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
