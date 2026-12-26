package br.com.porteirointeligente.ui.theme

import androidx.compose.ui.graphics.Color

// ═══════════════════════════════════════════════════════════════
// ⚡ NEOBRUTALISMO — Design System 2026
// Bordas sólidas em tinta preta, sombras duras deslocadas (0 blur),
// blocos cromáticos vibrantes (Amarelo Solar, Menta Ácida, Cobalto e Coral)
// sobre papel creme quente (Light) ou carvão profundo (Dark).
// ═══════════════════════════════════════════════════════════════

// ── Tinta & Sombras Duras ──
val BrutalInk          = Color(0xFF111111)
val BrutalInkSoft      = Color(0xFF262626)
val BrutalChalk        = Color(0xFFF4F1E8)
val BrutalShadowLight  = Color(0xFF111111)
val BrutalShadowDark   = Color(0xFF000000)

// ── Blocos Cromáticos Neobrutalistas ──
val BrutalYellow       = Color(0xFFFFD400) // Amarelo Solar — CTA principal
val BrutalYellowLight  = Color(0xFFFFF099) // Container amarelo suave
val BrutalYellowDark   = Color(0xFF3A3000)
val BrutalCobalt       = Color(0xFF1E40FF) // Primário textual AA+ no modo claro
val BrutalMint         = Color(0xFF00E599) // Menta Ácida — Disponível / Ativo
val BrutalMintDeep     = Color(0xFF007A52) // Verde escuro AA+ sobre papel claro
val BrutalMintLight    = Color(0xFFB8FCE3)
val BrutalMintDark     = Color(0xFF0B2E22)
val BrutalCyan         = Color(0xFF38BDF8) // Ciano — Veículos / Placas / Metadados
val BrutalCyanDeep     = Color(0xFF035388)
val BrutalCyanLight    = Color(0xFFCFFafe)
val BrutalCyanDark     = Color(0xFF0F293A)
val BrutalCoral        = Color(0xFFFF5252) // Coral — Ausente / Alerta / Destrutivo
val BrutalCoralDeep    = Color(0xFFB81D24)
val BrutalCoralLight   = Color(0xFFFFD6D6)
val BrutalCoralDark    = Color(0xFF3B1216)

// ── Compatibilidade com referências existentes ──
val ConciergeAmberLight        = BrutalCobalt
val ConciergeAmberDark         = BrutalYellow
val ConciergeAmberContainerL   = BrutalYellow
val ConciergeAmberOnContainerL = BrutalInk
val ConciergeAmberContainerD   = BrutalYellowDark
val ConciergeAmberOnContainerD = BrutalYellow

val ConciergeEmeraldLight        = BrutalMintDeep
val ConciergeEmeraldDark         = BrutalMint
val ConciergeEmeraldContainerL   = BrutalMintLight
val ConciergeEmeraldOnContainerL = BrutalInk
val ConciergeEmeraldContainerD   = BrutalMintDark
val ConciergeEmeraldOnContainerD = BrutalMint

val ConciergeSlateBlueLight        = BrutalCyanDeep
val ConciergeSlateBlueDark         = BrutalCyan
val ConciergeSlateBlueContainerL   = BrutalCyanLight
val ConciergeSlateBlueOnContainerL = BrutalInk
val ConciergeSlateBlueContainerD   = BrutalCyanDark
val ConciergeSlateBlueOnContainerD = BrutalCyan

// ── Superfícies & Neutros — Modo Claro (Papel Creme Arquitetural) ──
val SurfaceLight            = Color(0xFFF6F1E3) // Creme papel editorial
val SurfaceContainer        = Color(0xFFFFFFFF) // Cartão branco puro de alto contraste
val SurfaceContainerLowL    = Color(0xFFFFFDF7)
val SurfaceElevatedLight    = Color(0xFFEBE4D1)
val OutlineLight            = BrutalInk         // Borda neobrutalista preta sólida
val OutlineVariantLight     = BrutalInk

// ── Superfícies & Neutros — Modo Escuro (Carvão Brutalista) ──
val SurfaceDark             = Color(0xFF111217)
val SurfaceContainerDark    = Color(0xFF1B1D26)
val SurfaceContainerLowD    = Color(0xFF161820)
val SurfaceElevated         = Color(0xFF252834)
val OutlineDark             = BrutalChalk       // Borda clara de alto contraste no modo escuro
val OutlineVariantDark      = Color(0xFFD8D3C5)

// ── Textos ──
val TextOnLight             = BrutalInk
val TextOnDark              = Color(0xFFF7F5EE)
val TextSecondaryLight      = Color(0xFF3D3B36)
val TextSecondaryDark       = Color(0xFFC2BEB2)
val TextSecondary           = Color(0xFF4A4842)
val TextMuted               = Color(0xFF7A766D)

// ── Escala Neutra de Suporte ──
val Slate50  = Color(0xFFFFFDF7)
val Slate100 = Color(0xFFF6F1E3)
val Slate200 = Color(0xFFE6DEC8)
val Slate300 = Color(0xFFC9BFA6)
val Slate400 = Color(0xFF9E9580)
val Slate500 = Color(0xFF6B6557)
val Slate600 = Color(0xFF4A463C)
val Slate700 = Color(0xFF2D2B26)
val Slate800 = Color(0xFF1B1D26)
val Slate900 = Color(0xFF111217)

// ── Semânticas de Estado ──
val Emerald      = BrutalMint
val EmeraldDark  = BrutalMintDeep
val EmeraldLight = BrutalMintLight
val Rose         = BrutalCoral
val RoseDark     = BrutalCoralDeep
val RoseLight    = BrutalCoralLight
val Amber        = BrutalYellow
val AmberDark    = BrutalCobalt
val AmberLight   = BrutalYellowLight

// ── Paletas Sólidas ──
val GradientPrimary = listOf(SurfaceContainerDark, SurfaceDark)
val GradientHero    = listOf(SurfaceElevated, SurfaceDark)
val GradientGold    = listOf(BrutalYellow, BrutalYellow)
val GradientTeal    = listOf(BrutalMint, BrutalMintDeep)
val GradientRose    = listOf(BrutalCoral, BrutalCoralDeep)
val GradientNeon    = listOf(BrutalYellow, BrutalMint)
val SplashGradient  = listOf(SurfaceDark, SurfaceDark)

// ── Scanner Overlay ──
val ScannerOverlay  = Color(0xD90B0C10)
