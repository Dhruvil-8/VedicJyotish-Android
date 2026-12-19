package com.example.vedicjyotish.theme

import androidx.compose.ui.graphics.Color

// Apple-Style Clean Light & Dark Tokens
val AppleBgLight = Color(0xFFF2F2F7)             // iOS Grouped Background
val AppleCardLight = Color(0xFFFFFFFF)           // Pure Elevated Card
val AppleSecondaryBgLight = Color(0xFFE5E5EA)    // Segmented Track / Pill Bg
val AppleHairlineLight = Color(0xFFE5E5EA)       // 0.5dp Crisp Hairline

val AppleBgDark = Color(0xFF000000)              // True OLED Dark Background
val AppleCardDark = Color(0xFF1C1C1E)            // iOS Dark Grouped Card
val AppleSecondaryBgDark = Color(0xFF2C2C2E)     // Dark Segmented Track
val AppleHairlineDark = Color(0xFF38383A)        // Dark Hairline

// Primary & Semantic Accents (Warm Vedic Saffron-Gold + iOS System Accents)
val AppleVedicAccent = Color(0xFFB86B11)         // Warm Saffron-Amber Primary
val AppleVedicGold = Color(0xFFC89228)           // Refined Gold Secondary
val AppleBlue = Color(0xFF007AFF)                // iOS System Blue
val AppleGreen = Color(0xFF248A3D)               // Auspicious Emerald
val AppleRed = Color(0xFFD70015)                 // Inauspicious Crimson
val AppleOrange = Color(0xFFFF9500)              // Warm Solar Orange

// Typography Inks
val AppleLabelLight = Color(0xFF1C1C1E)
val AppleSecondaryLabelLight = Color(0xFF636366)
val AppleTertiaryLabelLight = Color(0xFF8E8E93)

val AppleLabelDark = Color(0xFFF2F2F7)
val AppleSecondaryLabelDark = Color(0xFFAEAEB2)
val AppleTertiaryLabelDark = Color(0xFF8E8E93)

// Backward-compatible aliases mapped to the Apple-style palette
val ParchmentBg = AppleBgLight
val ParchmentCardBg = AppleCardLight
val ParchmentElevated = AppleCardLight
val VedicCharcoal = AppleLabelLight
val VedicTerracotta = AppleVedicAccent
val VedicGold = AppleVedicGold
val VedicBorder = AppleHairlineLight
val VedicMutedCharcoal = AppleSecondaryLabelLight
val VedicLightBorder = AppleHairlineLight

val AuspiciousGreen = AppleGreen
val InauspiciousRed = AppleRed
val VedicAmber = AppleOrange

val CosmicVoid = AppleBgLight
val CosmicCard = AppleCardLight
val GlassSurface = AppleCardLight
val GlassSurfaceHigh = AppleCardLight
val GlassBorder = AppleHairlineLight
val GlassBorderSubtle = AppleHairlineLight
val LiquidGold = AppleVedicAccent
val LiquidGoldDark = AppleVedicGold
val LiquidAmber = AppleOrange
val LiquidEmerald = AppleGreen
val LiquidRose = AppleRed
val AstralCyan = AppleBlue
val AstralIndigo = AppleVedicAccent

val TextPrimary = AppleLabelLight
val TextSecondary = AppleSecondaryLabelLight
val TextMuted = AppleTertiaryLabelLight
