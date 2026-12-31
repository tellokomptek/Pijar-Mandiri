package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Light Theme — Primary Emerald / Forest Teal
val EmeraldPrimary = Color(0xFF0B6B53)
val EmeraldOnPrimary = Color(0xFFFFFFFF)
val EmeraldPrimaryContainer = Color(0xFFD5F2E8)
val EmeraldOnPrimaryContainer = Color(0xFF04382B)

// Light Theme — Secondary Warm Amber Gold ("Pijar")
val AmberSecondary = Color(0xFFC9731D)
val AmberOnSecondary = Color(0xFFFFFFFF)
val AmberSecondaryContainer = Color(0xFFFDEBD3)
val AmberOnSecondaryContainer = Color(0xFF472500)

// Light Theme — Tertiary Slate Indigo
val SlateTertiary = Color(0xFF2F5588)
val SlateOnTertiary = Color(0xFFFFFFFF)
val SlateTertiaryContainer = Color(0xFFD9E6FA)
val SlateOnTertiaryContainer = Color(0xFF0E294D)

// Error (Light)
val ErrorRed = Color(0xFFB3261E)
val ErrorContainer = Color(0xFFF9DEDC)
val OnErrorContainer = Color(0xFF410E0B)

// Light Surfaces (Warm Alabaster)
val LightBackground = Color(0xFFF5F8F6)
val LightOnBackground = Color(0xFF14201C)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceContainerHigh = Color(0xFFEEF3F0)
val LightSurfaceVariant = Color(0xFFE7EFEC)
val LightOnSurface = Color(0xFF14201C)
val LightOnSurfaceVariant = Color(0xFF4A5D56)
val LightOutline = Color(0xFF72877F)
val LightOutlineVariant = Color(0xFFD2DDD8)

// Dark Theme — Deep Pine Obsidian with crisp luminous contrast
val DarkPrimary = Color(0xFF5ED9B7)
val DarkOnPrimary = Color(0xFF00382B)
val DarkPrimaryContainer = Color(0xFF0E4D3C)
val DarkOnPrimaryContainer = Color(0xFFCFF7EA)

val DarkSecondary = Color(0xFFF6B96D)
val DarkOnSecondary = Color(0xFF472600)
val DarkSecondaryContainer = Color(0xFF5D3608)
val DarkOnSecondaryContainer = Color(0xFFFDE9CE)

val DarkTertiary = Color(0xFF9AC5F8)
val DarkOnTertiary = Color(0xFF0A2D57)
val DarkTertiaryContainer = Color(0xFF1B3F6B)
val DarkOnTertiaryContainer = Color(0xFFD8E8FC)

val DarkError = Color(0xFFF6B2AE)
val DarkOnError = Color(0xFF5C110E)
val DarkErrorContainer = Color(0xFF731E19)
val DarkOnErrorContainer = Color(0xFFFFDAD6)

val DarkBackground = Color(0xFF0C1210)
val DarkOnBackground = Color(0xFFE8F2EE)
val DarkSurface = Color(0xFF141E1B)
val DarkSurfaceContainerHigh = Color(0xFF1A2723)
val DarkSurfaceVariant = Color(0xFF1E2D28)
val DarkOnSurface = Color(0xFFE8F2EE)
val DarkOnSurfaceVariant = Color(0xFFA5BCB4)
val DarkOutline = Color(0xFF5F7770)
val DarkOutlineVariant = Color(0xFF283A34)

// Hero gradient stops (shared rich emerald identity)
val HeroGradientLightStart = Color(0xFF0B6B53)
val HeroGradientLightEnd = Color(0xFF084B3B)
val HeroGradientDarkStart = Color(0xFF125A48)
val HeroGradientDarkEnd = Color(0xFF0A3329)

// Calm web-style muted red for negative balance on dark emerald hero banner
val HeroNegativeMutedRed = Color(0xFFFDA8A6)

// Adaptive Accent Tokens — Light Palette
val AccentTealLight = Color(0xFF0B7A6F)
val AccentGoldLight = Color(0xFFC9731D)
val AccentBlueLight = Color(0xFF2B5D9E)
val AccentPlumLight = Color(0xFF7A4994)
val AccentCoralLight = Color(0xFFC44D36)
val AccentSageLight = Color(0xFF33784A)
val AccentSlateLight = Color(0xFF47606E)

// Adaptive Accent Tokens — Dark Palette (high contrast on #141E1B)
val AccentTealDark = Color(0xFF5BD7C8)
val AccentGoldDark = Color(0xFFF5B869)
val AccentBlueDark = Color(0xFF7DB8F9)
val AccentPlumDark = Color(0xFFD2A4EE)
val AccentCoralDark = Color(0xFFFF9680)
val AccentSageDark = Color(0xFF72D694)
val AccentSlateDark = Color(0xFF9FB8C7)

// Backwards-compatible aliases (prefer PijarTheme.accents inside Composables)
val AccentTeal = AccentTealLight
val AccentGold = AccentGoldLight
val AccentBlue = AccentBlueLight
val AccentPlum = AccentPlumLight
val AccentCoral = AccentCoralLight
val AccentSage = AccentSageLight
val AccentSlate = AccentSlateLight
