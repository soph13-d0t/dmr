package com.s0ph13.drm.ui

import androidx.compose.ui.graphics.Color
import com.s0ph13.drm.data.AppTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeCatalogTest {
    @Test
    fun systemFollowsNightMode() {
        assertFalse(AppTheme.SYSTEM.isDark(false))
        assertTrue(AppTheme.SYSTEM.isDark(true))
    }

    @Test
    fun dynamicFollowsNightMode() {
        assertFalse(AppTheme.DYNAMIC.isDark(false))
        assertTrue(AppTheme.DYNAMIC.isDark(true))
    }

    @Test
    fun fixedThemesReportExpectedDarkness() {
        assertFalse(AppTheme.LIGHT.isDark(true))
        assertFalse(AppTheme.SUNSET.isDark(true))
        listOf(AppTheme.DARK, AppTheme.AMOLED, AppTheme.OCEAN, AppTheme.FOREST)
            .forEach { assertTrue(it.name, it.isDark(false)) }
    }

    @Test
    fun everyThemeHasAScheme() {
        AppTheme.entries.forEach { theme ->
            assertNotEquals(theme.name, Color.Unspecified, theme.colorScheme().primary)
        }
    }

    @Test
    fun handAuthoredThemesUseDistinctBackgrounds() {
        val ocean = AppTheme.OCEAN.colorScheme().background
        val forest = AppTheme.FOREST.colorScheme().background
        val sunset = AppTheme.SUNSET.colorScheme().background

        assertNotEquals(ocean, forest)
        assertNotEquals(forest, sunset)
        assertNotEquals(ocean, sunset)
    }
}
