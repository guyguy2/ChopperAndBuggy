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

    @Test
    fun offToggleTrackAndThumbMeetWcagNonTextAndContrastFloors() {
        val trackOnElevated = UiThemeTokens.contrastRatio(
            UiThemeTokens.TOGGLE_OFF_TRACK_HEX,
            UiThemeTokens.SURFACE_ELEVATED_HEX,
        )
        val thumbOnTrack = UiThemeTokens.contrastRatio(
            UiThemeTokens.TEXT_PRIMARY_HEX,
            UiThemeTokens.TOGGLE_OFF_TRACK_HEX,
        )
        assertTrue(
            "OFF toggle track contrast $trackOnElevated < 3.0 on SURFACE_ELEVATED",
            trackOnElevated >= 3.0,
        )
        assertTrue(
            "OFF toggle thumb contrast $thumbOnTrack < 4.5 on TOGGLE_OFF_TRACK",
            thumbOnTrack >= 4.5,
        )
    }

    @Test
    fun pressedTokensAndAccentTextMeetWcagAaContrast() {
        val surfaces = listOf(
            UiThemeTokens.BG_CANVAS_HEX,
            UiThemeTokens.SURFACE_HUD_HEX,
            UiThemeTokens.SURFACE_CARD_HEX,
            UiThemeTokens.SURFACE_ELEVATED_HEX,
            UiThemeTokens.SURFACE_ELEVATED_PRESSED_HEX,
        )
        val accents = listOf(
            UiThemeTokens.ACCENT_PRIMARY_HEX,
            UiThemeTokens.ACCENT_WARN_HEX,
            UiThemeTokens.ACCENT_DANGER_HEX,
            UiThemeTokens.ACCENT_SUCCESS_HEX,
        )
        for (accent in accents) {
            for (bg in surfaces) {
                val ratio = UiThemeTokens.contrastRatio(accent, bg)
                assertTrue(
                    "Accent text 0x${accent.toString(16)} contrast $ratio < 4.5 on 0x${bg.toString(16)}",
                    ratio >= 4.5,
                )
            }
        }
        val primaryPressed = UiThemeTokens.contrastRatio(
            UiThemeTokens.BG_CANVAS_HEX,
            UiThemeTokens.ACCENT_PRIMARY_PRESSED_HEX,
        )
        val successPressed = UiThemeTokens.contrastRatio(
            UiThemeTokens.BG_CANVAS_HEX,
            UiThemeTokens.ACCENT_SUCCESS_PRESSED_HEX,
        )
        val textPrimaryPressed = UiThemeTokens.contrastRatio(
            UiThemeTokens.TEXT_PRIMARY_HEX,
            UiThemeTokens.SURFACE_ELEVATED_PRESSED_HEX,
        )
        val textSecondaryPressed = UiThemeTokens.contrastRatio(
            UiThemeTokens.TEXT_SECONDARY_HEX,
            UiThemeTokens.SURFACE_ELEVATED_PRESSED_HEX,
        )
        assertTrue("Dark label on pressed primary $primaryPressed < 4.5", primaryPressed >= 4.5)
        assertTrue("Dark label on pressed success $successPressed < 4.5", successPressed >= 4.5)
        assertTrue("Primary text on pressed elevated $textPrimaryPressed < 4.5", textPrimaryPressed >= 4.5)
        assertTrue("Secondary text on pressed elevated $textSecondaryPressed < 4.5", textSecondaryPressed >= 4.5)
    }
}
