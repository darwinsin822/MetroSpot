/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BrandThemeSchemeTest {
    @Test
    fun everyFixedBrandSchemePassesTheRepoLegibilityGuard() {
        BrandTheme.entries.filter { it != BrandTheme.METRO }.forEach { theme ->
            val dark = brandThemeIsDark(theme, darkTheme = false)
            val scheme = assertNotNull(brandColorScheme(theme, dark), "missing scheme for $theme")
            assertTrue(scheme.isLegible(dark), "$theme must pass ColorScheme.isLegible($dark)")
        }
    }

    @Test
    fun appleMusicExposesBothLightAndDarkSchemes() {
        val light = assertNotNull(brandColorScheme(BrandTheme.APPLE_MUSIC, isDark = false))
        val dark = assertNotNull(brandColorScheme(BrandTheme.APPLE_MUSIC, isDark = true))
        assertTrue(light.isLegible(isDark = false))
        assertTrue(dark.isLegible(isDark = true))
        assertFalse(light.isLegible(isDark = true))
    }

    @Test
    fun metroKeepsTheDynamicPipelineWithoutAFixedScheme() {
        assertNull(brandColorScheme(BrandTheme.METRO, isDark = true))
        assertNull(brandColorScheme(BrandTheme.METRO, isDark = false))
        assertNull(resolveBrandColorScheme(BrandTheme.METRO, darkTheme = true, pureBlack = true))
    }
}

class BrandThemeContrastTest {
    @Test
    fun verifiedBrandPairsKeepTheirContrastRatio() {
        assertRatio(Color(0xFF1DB954), Color(0xFF121212), 7.24)
        assertRatio(Color(0xFF00FFFF), Color(0xFF000000), 16.75)
        assertRatio(Color(0xFFD4213B), Color(0xFFFFFFFF), 5.15)
        assertRatio(Color(0xFFFA2D48), Color(0xFF000000), 5.53)
        assertRatio(Color(0xFFB3B3B3), Color(0xFF121212), 8.93)
        assertRatio(Color(0xFFA29CB0), Color(0xFF0F0D13), 7.28)
    }

    @Test
    fun documentedNegativePairsStayBelowTheTextThreshold() {
        assertTrue(contrast(Color(0xFFFFFFFF), Color(0xFF1DB954)) < 4.0)
        assertTrue(contrast(Color(0xFFFFFFFF), Color(0xFFFF0092)) < 4.0)
        assertTrue(contrast(Color(0xFFFA2D48), Color(0xFFFFFFFF)) < 4.0)
    }

    private fun assertRatio(
        first: Color,
        second: Color,
        expected: Double,
    ) {
        assertEquals(expected, contrast(first, second), 0.02)
    }

    private fun contrast(
        first: Color,
        second: Color,
    ): Double {
        val a = first.luminance().toDouble()
        val b = second.luminance().toDouble()
        return (max(a, b) + 0.05) / (min(a, b) + 0.05)
    }
}

class BrandThemeResolutionTest {
    @Test
    fun darkOnlyBrandsStayDarkEvenWhenTheSystemIsLight() {
        listOf(BrandTheme.SPOTIFY, BrandTheme.DEEZER, BrandTheme.TIDAL).forEach { theme ->
            assertTrue(brandThemeIsDark(theme, darkTheme = false))
            val scheme = assertNotNull(resolveBrandColorScheme(theme, darkTheme = false, pureBlack = false))
            assertTrue(scheme.isLegible(isDark = true))
        }
    }

    @Test
    fun pureBlackAppliesToEveryBrandExceptDeezer() {
        val spotify = assertNotNull(resolveBrandColorScheme(BrandTheme.SPOTIFY, darkTheme = true, pureBlack = true))
        assertEquals(Color.Black, spotify.surface)
        assertEquals(Color.Black, spotify.surfaceContainerHighest)

        val tidal = assertNotNull(resolveBrandColorScheme(BrandTheme.TIDAL, darkTheme = true, pureBlack = true))
        assertEquals(Color.Black, tidal.surface)
        assertEquals(Color.Black, tidal.surfaceContainerHighest)

        val apple = assertNotNull(resolveBrandColorScheme(BrandTheme.APPLE_MUSIC, darkTheme = true, pureBlack = true))
        assertEquals(Color.Black, apple.surface)
        assertEquals(Color.Black, apple.surfaceContainerHighest)

        val deezer = assertNotNull(resolveBrandColorScheme(BrandTheme.DEEZER, darkTheme = true, pureBlack = true))
        assertEquals(Color(0xFF0F0D13), deezer.background)
        assertEquals(Color(0xFF17121F), deezer.surfaceContainer)
    }

    @Test
    fun appleMusicFollowsTheThemeMode() {
        val light = assertNotNull(resolveBrandColorScheme(BrandTheme.APPLE_MUSIC, darkTheme = false, pureBlack = false))
        assertEquals(Color(0xFFFFFFFF), light.background)
        assertEquals(Color(0xFFD4213B), light.primary)

        val dark = assertNotNull(resolveBrandColorScheme(BrandTheme.APPLE_MUSIC, darkTheme = true, pureBlack = false))
        assertEquals(Color(0xFF000000), dark.background)
        assertEquals(Color(0xFFFA2D48), dark.primary)
    }

    @Test
    fun previewColorsExposeBackgroundSurfaceAndAccent() {
        val spotify = brandPreviewColors(BrandTheme.SPOTIFY)
        assertEquals(listOf(Color(0xFF121212), Color(0xFF121212), Color(0xFF1DB954)), spotify)

        val metroLight = brandPreviewColors(BrandTheme.METRO, isDark = false)
        val metroDark = brandPreviewColors(BrandTheme.METRO, isDark = true)
        assertEquals(listOf(Color(0xFFF5FBF7), Color.White, DefaultThemeColor), metroLight)
        assertEquals(listOf(Color.Black, Color(0xFF121212), DefaultThemeColor), metroDark)

        val appleLight = brandPreviewColors(BrandTheme.APPLE_MUSIC, isDark = false)
        val appleDark = brandPreviewColors(BrandTheme.APPLE_MUSIC, isDark = true)
        assertEquals(Color(0xFFFFFFFF), appleLight[0])
        assertEquals(Color(0xFF000000), appleDark[0])
        assertEquals(Color(0xFFD4213B), appleLight[2])
        assertEquals(Color(0xFFFA2D48), appleDark[2])
    }
}

class BrandThemeSettingsTest {
    @Test
    fun brandThemeRoundTripsThroughThePreferenceStore() {
        val backing = MapSettings()
        Settings(backing).brandTheme = BrandTheme.DEEZER
        assertEquals(BrandTheme.DEEZER, Settings(backing).brandTheme)
    }

    @Test
    fun unknownStoredValueFallsBackToMetro() {
        val backing = MapSettings()
        backing.putInt("brandTheme", 99)
        assertEquals(BrandTheme.METRO, Settings(backing).brandTheme)
    }

    @Test
    fun brandThemeIsIncludedInPortableBackups() {
        val settings = Settings(MapSettings())
        settings.brandTheme = BrandTheme.APPLE_MUSIC
        val exported = settings.exportBackupSettings()
        assertTrue(exported.entries.any { it.key == "brandTheme" })
    }
}
