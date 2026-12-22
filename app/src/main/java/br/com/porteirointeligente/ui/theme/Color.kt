package br.com.porteirointeligente.ui.theme

import androidx.compose.ui.graphics.Color

// ═══════════════════════════════════════════════════════════════
// 🏛️ CONCIERGE MODERNO — Design System 2026
// Base grafite / off-white quente, acento âmbar sóbrio e esmeralda
// ═══════════════════════════════════════════════════════════════

// ── Acento Primário: Âmbar Concierge (Elegante, alto contraste) ──
val ConciergeAmberLight        = Color(0xFFA87114) // AA+ sobre off-white
val ConciergeAmberDark         = Color(0xFFE0A43B) // AA+ sobre grafite
val ConciergeAmberContainerL   = Color(0xFFF6EBD5)
val ConciergeAmberOnContainerL = Color(0xFF472E04)
val ConciergeAmberContainerD   = Color(0xFF2D2312)
val ConciergeAmberOnContainerD = Color(0xFFF6DFB2)

// ── Acento Secundário: Esmeralda Sóbria (Disponível / Ativo) ──
val ConciergeEmeraldLight        = Color(0xFF0F8A62)
val ConciergeEmeraldDark         = Color(0xFF2DBE88)
val ConciergeEmeraldContainerL   = Color(0xFFDDF3EB)
val ConciergeEmeraldOnContainerL = Color(0xFF07422E)
val ConciergeEmeraldContainerD   = Color(0xFF102A21)
val ConciergeEmeraldOnContainerD = Color(0xFFB5EED8)

// ── Acento Terciário: Ardósia Azul (Metadados / Veículos) ──
val ConciergeSlateBlueLight        = Color(0xFF2E628F)
val ConciergeSlateBlueDark         = Color(0xFF72A9D8)
val ConciergeSlateBlueContainerL   = Color(0xFFE2EEF8)
val ConciergeSlateBlueOnContainerL = Color(0xFF13334F)
val ConciergeSlateBlueContainerD   = Color(0xFF142536)
val ConciergeSlateBlueOnContainerD = Color(0xFFC4E0F7)

// ── Superfícies & Neutros — Modo Claro (Off-white arquitetural) ──
val SurfaceLight            = Color(0xFFF6F5F0)
val SurfaceContainer        = Color(0xFFFFFFFF)
val SurfaceContainerLowL    = Color(0xFFFBFAF7)
val SurfaceElevatedLight    = Color(0xFFECEAE2)
val OutlineLight            = Color(0xFFC8C5BB)
val OutlineVariantLight     = Color(0xFFE1DFD6)

// ── Superfícies & Neutros — Modo Escuro (Grafite profundo) ──
val SurfaceDark             = Color(0xFF0E1116)
val SurfaceContainerDark    = Color(0xFF151A22)
val SurfaceContainerLowD    = Color(0xFF12171F)
val SurfaceElevated         = Color(0xFF1D2430)
val OutlineDark             = Color(0xFF3E4859)
val OutlineVariantDark      = Color(0xFF262E3C)

// ── Textos ──
val TextOnLight             = Color(0xFF16191F)
val TextOnDark              = Color(0xFFF2F4F7)
val TextSecondaryLight      = Color(0xFF5A6372)
val TextSecondaryDark       = Color(0xFF96A2B4)
val TextSecondary           = Color(0xFF6B7485)
val TextMuted               = Color(0xFF8C96A6)

// ── Escala Neutra de Suporte ──
val Slate50  = Color(0xFFF8F8F5)
val Slate100 = Color(0xFFF1F0EA)
val Slate200 = Color(0xFFE2E0D8)
val Slate300 = Color(0xFFCBC8BE)
val Slate400 = Color(0xFF96A2B4)
val Slate500 = Color(0xFF6B7485)
val Slate600 = Color(0xFF4B5565)
val Slate700 = Color(0xFF323B49)
val Slate800 = Color(0xFF1D2430)
val Slate900 = Color(0xFF12171F)

// ── Semânticas de Estado ──
val Emerald      = ConciergeEmeraldDark
val EmeraldDark  = ConciergeEmeraldLight
val EmeraldLight = ConciergeEmeraldContainerL
val Rose         = Color(0xFFD9535F)
val RoseDark     = Color(0xFFB53642)
val RoseLight    = Color(0xFFFCE6E8)
val Amber        = ConciergeAmberDark
val AmberDark    = ConciergeAmberLight
val AmberLight   = ConciergeAmberContainerL

// ── Tons Sóbrios de Destaque (substituem gradientes neon/roxo) ──
val GradientPrimary = listOf(Color(0xFF232A36), Color(0xFF151A22))
val GradientHero    = listOf(Color(0xFF1B212C), Color(0xFF12171F))
val GradientGold    = listOf(ConciergeAmberDark, ConciergeAmberLight)
val GradientTeal    = listOf(ConciergeEmeraldDark, ConciergeEmeraldLight)
val GradientRose    = listOf(Rose, RoseDark)
val GradientNeon    = listOf(ConciergeAmberDark, ConciergeAmberLight)
val SplashGradient  = listOf(Color(0xFF12171F), Color(0xFF0E1116))

// ── Scanner Overlay ──
val ScannerOverlay  = Color(0xCC0A0D12)
