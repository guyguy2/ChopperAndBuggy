package com.happypuppy.chopperandbuggy.sim

import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {
    @Test
    fun primaryTextMeetsWcagAaContrastOnAllSurfaces() {
        val surfaces = listOf(
            UiThemeTokens.BG_CANVAS_HEX,
            UiThemeTokens.SURFACE_HUD_HEX,
            UiThemeTokens.SURFACE_CARD_HEX,
            UiThemeTokens.SURFACE_ELEVATED_HEX,
        )
        for (bg in surfaces) {
            val ratio = UiThemeTokens.contrastRatio(UiThemeTokens.TEXT_PRIMARY_HEX, bg)
            assertTrue("Primary text contrast $ratio < 4.5 on surface 0x${bg.toString(16)}", ratio >= 4.5)
        }
    }

    @Test
    fun secondaryTextMeetsWcagAaContrastOnAllSurfaces() {
        val surfaces = listOf(
            UiThemeTokens.BG_CANVAS_HEX,
            UiThemeTokens.SURFACE_HUD_HEX,
            UiThemeTokens.SURFACE_CARD_HEX,
            UiThemeTokens.SURFACE_ELEVATED_HEX,
        )
        for (bg in surfaces) {
            val ratio = UiThemeTokens.contrastRatio(UiThemeTokens.TEXT_SECONDARY_HEX, bg)
            assertTrue("Secondary text contrast $ratio < 4.5 on surface 0x${bg.toString(16)}", ratio >= 4.5)
        }
    }

    @Test
    fun uiAccentsMeetThreeToOneNonTextContrastOnSurfaces() {
        val accents = listOf(
            UiThemeTokens.ACCENT_PRIMARY_HEX,
            UiThemeTokens.ACCENT_WARN_HEX,
            UiThemeTokens.ACCENT_DANGER_HEX,
            UiThemeTokens.ACCENT_SUCCESS_HEX,
        )
        val surfaces = listOf(
            UiThemeTokens.BG_CANVAS_HEX,
            UiThemeTokens.SURFACE_HUD_HEX,
            UiThemeTokens.SURFACE_ELEVATED_HEX,
        )
        for (accent in accents) {
            for (bg in surfaces) {
                val ratio = UiThemeTokens.contrastRatio(accent, bg)
                assertTrue("Accent 0x${accent.toString(16)} contrast $ratio < 3.0 on 0x${bg.toString(16)}", ratio >= 3.0)
            }
        }
    }

    @Test
    fun darkTextOnPrimaryAndWarnButtonsMeetsWcagAaContrast() {
        val primaryRatio = UiThemeTokens.contrastRatio(UiThemeTokens.BG_CANVAS_HEX, UiThemeTokens.ACCENT_PRIMARY_HEX)
        val warnRatio = UiThemeTokens.contrastRatio(UiThemeTokens.BG_CANVAS_HEX, UiThemeTokens.ACCENT_WARN_HEX)
        val successRatio = UiThemeTokens.contrastRatio(UiThemeTokens.BG_CANVAS_HEX, UiThemeTokens.ACCENT_SUCCESS_HEX)
        assertTrue("Dark label on primary accent $primaryRatio < 4.5", primaryRatio >= 4.5)
        assertTrue("Dark label on warn accent $warnRatio < 4.5", warnRatio >= 4.5)
        assertTrue("Dark label on success accent $successRatio < 4.5", successRatio >= 4.5)
    }
}
