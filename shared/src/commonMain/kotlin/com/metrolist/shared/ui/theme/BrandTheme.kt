/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.theme

/**
 * Fixed color palettes inspired by well-known music apps.
 *
 * [METRO] keeps the existing dynamic pipeline (seed color + materialkolor), so selecting it is
 * pixel-identical to the pre-brand-theme behavior. Every other entry resolves to an explicit
 * [androidx.compose.material3.ColorScheme] in `BrandColorSchemes.kt`; passing their colors through
 * the tonal generator would wash the brand colors into pale tonal palettes.
 */
enum class BrandTheme(
    /** Brands that only exist as a dark experience regardless of the system theme. */
    val isDarkOnly: Boolean = false,
    /** Deezer's identity forbids pure black, so `pureBlack()` must not be applied to it. */
    val supportsPureBlack: Boolean = true,
) {
    METRO,
    SPOTIFY(isDarkOnly = true),
    DEEZER(isDarkOnly = true, supportsPureBlack = false),
    TIDAL(isDarkOnly = true),
    APPLE_MUSIC,
}
