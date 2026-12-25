package com.happypuppy.chopperandbuggy.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UiControlSpecsTest {

    private val repoRoot: File by lazy {
        var dir: File = File(requireNotNull(System.getProperty("user.dir"))).canonicalFile
        while (dir.parentFile != null && !File(dir, "settings.gradle.kts").exists()) {
            dir = requireNotNull(dir.parentFile)
        }
        dir
    }

    @Test
    fun allInteractiveTargetsMeetPhysical48dpTouchTargetAndCoverAllControls() {
        val targets = UiControlSpecs.allInteractiveTargets()
        assertTrue("Expected at least 33 interactive targets (including vehicle cards, mode toggle, settings rows, and stick)", targets.size >= 33)
        val expectedIds = setOf(
            "touch_stick",
            "title_heli_card",
            "title_buggy_card",
            "title_mode_toggle",
            "settings_sfx",
            "settings_music",
            "settings_haptics",
            "settings_auto_fire",
            "settings_default_mode",
            "settings_reduced_motion",
        )
        val actualIds = targets.map { it.id }.toSet()
        for (id in expectedIds) {
            assertTrue("Missing interactive target '$id' in UiControlSpecs.allInteractiveTargets()", id in actualIds)
        }
        // Pixel_10 landscape is ~411dp tall -> 540u maps to 411dp -> 1u ~= 0.761dp -> 48dp requires >= 64u
        val minWorldFor48dp = 64f
        assertTrue("MIN_TOUCH_TARGET must be >= 64u for physical 48dp on Pixel_10", UiControlSpecs.MIN_TOUCH_TARGET >= minWorldFor48dp)
        for (target in targets) {
            assertTrue(
                "${target.id} hitWidth ${target.hitWidth} < $minWorldFor48dp",
                target.hitWidth >= minWorldFor48dp,
            )
            assertTrue(
                "${target.id} hitHeight ${target.hitHeight} < $minWorldFor48dp",
                target.hitHeight >= minWorldFor48dp,
            )
        }
    }

    @Test
    fun paddedFireAndSecondaryActionCirclesDoNotOverlap() {
        val fireX = 960f - UiControlSpecs.TOUCH_FIRE_RIGHT_OFFSET
        val fireY = UiControlSpecs.TOUCH_FIRE_BOTTOM_OFFSET
        val secX = 960f - UiControlSpecs.TOUCH_SEC_RIGHT_OFFSET
        val secY = UiControlSpecs.TOUCH_SEC_BOTTOM_OFFSET
        val dx = fireX - secX
        val dy = fireY - secY
        val centerDist = kotlin.math.sqrt(dx * dx + dy * dy)
        val fireHitR = UiControlSpecs.TOUCH_FIRE_RADIUS + UiControlSpecs.TOUCH_ACTION_HIT_PAD
        val secHitR = UiControlSpecs.TOUCH_SECONDARY_RADIUS + UiControlSpecs.TOUCH_ACTION_HIT_PAD
        assertTrue(
            "Padded FIRE ($fireHitR) and JUMP/FOCUS ($secHitR) circles overlap (dist=$centerDist)",
            centerDist > fireHitR + secHitR,
        )
    }

    @Test
    fun safeAreaInsetConversionOffsetsHudAndControlsInward() {
        val rawLeft = -120f
        val rawBottom = 0f
        val worldW = 1200f
        val worldH = 540f
        val screenW = 2400f
        val screenH = 1080f
        val cutout = SafeAreaInsets(leftPx = 120f, topPx = 40f, rightPx = 80f, bottomPx = 20f)
        val bounds = UiControlSpecs.computeSafeAreaBounds(
            leftX = rawLeft,
            bottomY = rawBottom,
            worldW = worldW,
            worldH = worldH,
            screenW = screenW,
            screenH = screenH,
            insets = cutout,
        )
        assertEquals(-60f, bounds.leftX, 0.01f)
        assertEquals(1040f, bounds.rightX, 0.01f)
        assertEquals(10f, bounds.bottomY, 0.01f)
        assertEquals(520f, bounds.topY, 0.01f)
        assertTrue("Pause button must stay inside safe right edge", UiControlSpecs.pauseButtonX(bounds.rightX) + UiControlSpecs.HUD_PAUSE_W <= bounds.rightX)
        assertTrue("Pause button must stay below safe top edge", UiControlSpecs.pauseButtonY(bounds.topY) + UiControlSpecs.HUD_PAUSE_H <= bounds.topY)
    }

    private data class GlyphMetric(val width: Int, val xOffset: Int, val xAdvance: Int)

    private val arcadeFontMetrics: Map<Int, GlyphMetric> by lazy {
        val fontFile = File(repoRoot, "app/src/main/assets/fonts/arcade_ui.fnt")
        assertTrue("arcade_ui.fnt must exist", fontFile.exists())
        val map = HashMap<Int, GlyphMetric>()
        val charLineRegex = Regex("""char id=(\d+)\s+.*width=(\d+)\s+.*xoffset=(-?\d+)\s+.*xadvance=(-?\d+)""")
        for (line in fontFile.readLines()) {
            val match = charLineRegex.find(line) ?: continue
            map[match.groupValues[1].toInt()] = GlyphMetric(
                width = match.groupValues[2].toInt(),
                xOffset = match.groupValues[3].toInt(),
                xAdvance = match.groupValues[4].toInt(),
            )
        }
        assertTrue("Expected parsed glyphs from arcade_ui.fnt", map.size >= 90)
        map
    }

    private fun measureArcadeTextWidth(text: String, scale: Float): Float {
        if (text.isEmpty()) return 0f
        var total = 0
        for (i in text.indices) {
            val m = arcadeFontMetrics[text[i].code] ?: GlyphMetric(10, 0, 10)
            total += if (i == text.lastIndex) maxOf(m.xAdvance, m.width + m.xOffset) else m.xAdvance
        }
        return total * scale
    }

    @Test
    fun tacticalBriefingLinesFitWithinHowToPlayCardUsingArcadeFontMetrics() {
        assertTrue("HOW_TO_TEXT_SCALE must be >= 0.44f", UiControlSpecs.HOW_TO_TEXT_SCALE >= 0.44f)
        assertTrue("HOW_TO_CARD_W must fit inside WORLD_W with side margins", UiControlSpecs.HOW_TO_CARD_W <= CombatConstants.WORLD_W - 80f)
        val maxInnerWidth = UiControlSpecs.HOW_TO_CARD_W - UiControlSpecs.HOW_TO_CARD_PAD_X * 2f
        val scale = UiControlSpecs.HOW_TO_TEXT_SCALE
        for (briefing in UiControlSpecs.HOW_TO_BRIEFING_LINES) {
            val width = measureArcadeTextWidth(briefing, scale)
            assertTrue(
                "Tactical briefing line overflows card inner width ($width > $maxInnerWidth): $briefing",
                width + 2f <= maxInnerWidth,
            )
        }
    }

    @Test
    fun settingsRowsLabelsAndValuesFitWithinWidenedSettingsCard() {
        val cardW = UiControlSpecs.SETTINGS_CARD_W
        val rowW = UiControlSpecs.SETTINGS_ROW_W
        val colGap = UiControlSpecs.SETTINGS_COL_GAP
        val labelScale = UiControlSpecs.SETTINGS_ROW_LABEL_SCALE
        val valueScale = UiControlSpecs.SETTINGS_ROW_VALUE_SCALE

        assertTrue("SETTINGS_CARD_W must fit inside WORLD_W", cardW <= CombatConstants.WORLD_W - 80f)
        val sideMargin = (cardW - (rowW * 2f + colGap)) * 0.5f
        assertTrue("Settings two-column grid must fit inside card with >= 20u side margins (got $sideMargin)", sideMargin >= 20f)
        assertTrue("SETTINGS_ROW_LABEL_SCALE must be in 0.50..0.54", labelScale in 0.50f..0.54f)
        assertTrue("SETTINGS_ROW_VALUE_SCALE must be in 0.48..0.50", valueScale in 0.48f..0.50f)

        val toggleLeftInRow = rowW - UiControlSpecs.SETTINGS_ROW_RIGHT_PAD - UiControlSpecs.SETTINGS_TOGGLE_W
        val maxToggleLabelW = toggleLeftInRow - UiControlSpecs.SETTINGS_ROW_LABEL_X_OFFSET
        val toggleLabels = listOf(
            "SOUND EFFECTS",
            "HAPTICS",
            "AUTO-FIRE",
            "REDUCED MOTION",
            "REDUCED MOTION (SYS)",
        )
        for (label in toggleLabels) {
            val w = measureArcadeTextWidth(label, labelScale)
            assertTrue(
                "Settings toggle row label '$label' ($w) must clear toggle switch ($maxToggleLabelW) by >= 20u",
                maxToggleLabelW - w >= 20f,
            )
        }

        val valueSpan = rowW - UiControlSpecs.SETTINGS_ROW_LABEL_X_OFFSET - UiControlSpecs.SETTINGS_ROW_RIGHT_PAD
        val labelValuePairs = listOf(
            "MUSIC" to "FULL ARCADE",
            "MUSIC" to "AMIGA CLASSIC",
            "LAUNCH MODE" to "SOLO",
            "LAUNCH MODE" to "+ AI WINGMAN",
        )
        for ((label, value) in labelValuePairs) {
            val lw = measureArcadeTextWidth(label, labelScale)
            val vw = measureArcadeTextWidth(value, valueScale)
            val gap = valueSpan - lw - vw
            assertTrue(
                "Settings row '$label' ($lw) + '$value' ($vw) gap ($gap) must be >= 20u inside $valueSpan",
                gap >= 20f,
            )
        }
    }

    @Test
    fun hudBossAndGooseLabelsFitAboveAlertBarAndClearLivesIndicator() {
        val labelScale = UiControlSpecs.HUD_ALERT_LABEL_SCALE
        assertTrue("HUD_ALERT_LABEL_SCALE must be in 0.40..0.42", labelScale in 0.40f..0.42f)

        val alertLabels = BossType.entries.map { it.displayName } + "THE GOOSE"
        val livesLeft16x9 = UiControlSpecs.pauseButtonX(CombatConstants.WORLD_W) - 94f - 4f
        for (label in alertLabels) {
            val w = measureArcadeTextWidth(label, labelScale)
            assertTrue(
                "HUD alert label '$label' width ($w) must fit above HUD_ALERT_BAR_W (${UiControlSpecs.HUD_ALERT_BAR_W})",
                w <= UiControlSpecs.HUD_ALERT_BAR_W,
            )
            val labelRight = UiControlSpecs.HUD_ALERT_BAR_X_OFFSET + w
            assertTrue(
                "HUD alert label '$label' right ($labelRight) must clear 16:9 lives indicator ($livesLeft16x9) by >= 40u",
                livesLeft16x9 - labelRight >= 40f,
            )
        }
    }

    @Test
    fun titleConfirmAndAboutModalTypographyFitsWithinCards() {
        // Title vehicle cards & mode toggle
        assertTrue("TITLE_UNIT_NAME_SCALE must be >= 0.52f", UiControlSpecs.TITLE_UNIT_NAME_SCALE >= 0.52f)
        assertTrue("TITLE_UNIT_DESC_SCALE must be >= 0.44f", UiControlSpecs.TITLE_UNIT_DESC_SCALE >= 0.44f)
        val cardInnerW = UiControlSpecs.TITLE_VEHICLE_CARD_W - 24f
        for (name in listOf("WASP-9 HELICOPTER", "DUSTER-4 BUGGY")) {
            val w = measureArcadeTextWidth(name, UiControlSpecs.TITLE_UNIT_NAME_SCALE)
            assertTrue("Title unit name '$name' ($w) exceeds card inner width ($cardInnerW)", w <= cardInnerW)
        }
        for (desc in listOf("8-Way Flight + Focus Stream", "Variable Jump + Dual 0/45-Deg Fire")) {
            val w = measureArcadeTextWidth(desc, UiControlSpecs.TITLE_UNIT_DESC_SCALE)
            assertTrue("Title unit desc '$desc' ($w) exceeds card inner width ($cardInnerW)", w <= cardInnerW)
        }
        val bestW = measureArcadeTextWidth("BEST 999999", UiControlSpecs.TITLE_UNIT_BEST_SCALE)
        assertTrue("Title BEST score ($bestW) exceeds card inner width ($cardInnerW)", bestW <= cardInnerW)
        // Mode toggle centered text must stay between left pilot icon (x+38) and right swap icon (x+w-34)
        val modeCenteredInnerW = UiControlSpecs.TITLE_MODE_TOGGLE_W - 84f
        for (modeLabel in listOf("SOLO", "+ AI WINGMAN")) {
            val w = measureArcadeTextWidth(modeLabel, UiControlSpecs.TITLE_MODE_TEXT_SCALE)
            assertTrue("Title mode '$modeLabel' ($w) exceeds icon-free span ($modeCenteredInnerW)", w <= modeCenteredInnerW)
        }

        // Confirm Reset modal
        assertTrue("CONFIRM_TITLE_SCALE must be >= 0.66f", UiControlSpecs.CONFIRM_TITLE_SCALE >= 0.66f)
        val confirmInnerW = UiControlSpecs.CONFIRM_CARD_W - 32f
        val confirmTitleW = measureArcadeTextWidth("RESET HIGH SCORES?", UiControlSpecs.CONFIRM_TITLE_SCALE)
        val confirmBodyW = measureArcadeTextWidth("Clears all Wasp-9 & Duster-4 records.", UiControlSpecs.CONFIRM_BODY_SCALE)
        assertTrue("Confirm title ($confirmTitleW) exceeds card inner width ($confirmInnerW)", confirmTitleW <= confirmInnerW)
        assertTrue("Confirm body ($confirmBodyW) exceeds card inner width ($confirmInnerW)", confirmBodyW <= confirmInnerW)
        val resetContentW = 20f + UiControlSpecs.CONFIRM_BTN_ICON_GAP + measureArcadeTextWidth("RESET", UiControlSpecs.CONFIRM_BTN_LABEL_SCALE)
        val cancelContentW = 18f + UiControlSpecs.CONFIRM_BTN_ICON_GAP + measureArcadeTextWidth("CANCEL", UiControlSpecs.CONFIRM_BTN_LABEL_SCALE)
        assertTrue("Confirm RESET icon+label ($resetContentW) exceeds button width (${UiControlSpecs.CONFIRM_BTN_W})", resetContentW <= UiControlSpecs.CONFIRM_BTN_W - 20f)
        assertTrue("Confirm CANCEL icon+label ($cancelContentW) exceeds button width (${UiControlSpecs.CONFIRM_BTN_W})", cancelContentW <= UiControlSpecs.CONFIRM_BTN_W - 20f)

        // About modal
        assertTrue("ABOUT_TRUST_SCALE must be in 0.45..0.46", UiControlSpecs.ABOUT_TRUST_SCALE in 0.45f..0.46f)
        assertTrue("ABOUT_FOOTER_SCALE must be in 0.45..0.46", UiControlSpecs.ABOUT_FOOTER_SCALE in 0.45f..0.46f)
        val aboutInnerW = UiControlSpecs.ABOUT_CARD_W - 40f
        val trustPillInnerW = UiControlSpecs.ABOUT_TRUST_PILL_W - 32f
        val aboutVersionW = measureArcadeTextWidth("v99.99.99 (999)  |  Happy Puppy Apps", UiControlSpecs.ABOUT_VERSION_SCALE)
        val aboutTrustW = measureArcadeTextWidth("Offline - Ad-free - No data collected", UiControlSpecs.ABOUT_TRUST_SCALE)
        val aboutFooterW = measureArcadeTextWidth("16-Bit Air-Ground Arcade Action  |  MIT License", UiControlSpecs.ABOUT_FOOTER_SCALE)
        assertTrue("About version ($aboutVersionW) exceeds card inner width ($aboutInnerW)", aboutVersionW <= aboutInnerW)
        assertTrue("About trust copy ($aboutTrustW) exceeds trust pill inner width ($trustPillInnerW)", aboutTrustW <= trustPillInnerW)
        assertTrue("About footer ($aboutFooterW) exceeds card inner width ($aboutInnerW)", aboutFooterW <= aboutInnerW)
        val rateContentW = 22f + UiControlSpecs.ABOUT_BTN_ICON_GAP + measureArcadeTextWidth("RATE", UiControlSpecs.ABOUT_BTN_LABEL_SCALE)
        assertTrue("About RATE icon+label ($rateContentW) exceeds button width (${UiControlSpecs.ABOUT_BTN_W})", rateContentW <= UiControlSpecs.ABOUT_BTN_W - 20f)
    }

    @Test
    fun settingsTwoColumnRowsHaveNonOverlapping64uHitTargets() {
        val cardH = UiControlSpecs.SETTINGS_CARD_H
        val rowH = UiControlSpecs.SETTINGS_ROW_H
        val pitch = UiControlSpecs.SETTINGS_ROW_PITCH
        val padY = ((UiControlSpecs.MIN_TOUCH_TARGET - rowH) * 0.5f).coerceAtLeast(0f)
        assertTrue("Settings row hit height must be >= 64u", rowH + padY * 2f >= 64f)
        assertTrue("Settings row pitch ($pitch) must exceed padded hit height (${rowH + padY * 2f})", pitch >= rowH + padY * 2f)
        assertTrue("Settings card height ($cardH) must fit comfortably inside WORLD_H", cardH <= CombatConstants.WORLD_H - 40f)
    }

    @Test
    fun hapticCoalescerPrefersLongestPulseAndBlocksShorterCancels() {
        val coalescer = com.happypuppy.chopperandbuggy.audio.HapticCoalescer()
        assertEquals(60, coalescer.consider(nowMs = 1000L, durationMs = 60))
        // Shorter pulse while 60ms is still active is ignored
        assertEquals(0, coalescer.consider(nowMs = 1010L, durationMs = 20))
        // Longer pulse that extends beyond 1060ms is allowed
        assertEquals(100, coalescer.consider(nowMs = 1020L, durationMs = 100))
        // After end time (1120ms), a new short pulse is allowed
        assertEquals(25, coalescer.consider(nowMs = 1130L, durationMs = 25))
    }

    @Test
    fun replacedActionButtonTextLabelsAreRemovedFromHudAndInputControllers() {
        val hudSrc = File(
            repoRoot,
            "app/src/main/java/com/happypuppy/chopperandbuggy/ui/CombatHudAndModals.kt",
        ).readText()
        val inputSrc = File(
            repoRoot,
            "app/src/main/java/com/happypuppy/chopperandbuggy/input/CombatInputController.kt",
        ).readText()

        val legacyHudLabels = listOf(
            "\"PAUSE\"",
            "\"LAUNCH MISSION\"",
            "\"HOW TO PLAY\"",
            "\"RESUME\"",
            "\"RETRY MISSION\"",
            "\"VEHICLE SELECT\"",
            "\"NEXT BIOME\"",
            "\"GOT IT\"",
            "\"RESET SCORES\"",
            "\"RATE ON PLAY\"",
            "\"DONE\"",
            "\"BACK\"",
        )
        for (legacy in legacyHudLabels) {
            assertFalse("Legacy button label $legacy still present in CombatHudAndModals.kt", hudSrc.contains(legacy))
        }
        // Tier 3 safety & store link labels paired with icons on Confirm Reset and About modals
        for (required in listOf("\"RESET\"", "\"CANCEL\"", "\"RATE\"")) {
            assertTrue("Expected Tier 3 label $required paired with icon in CombatHudAndModals.kt", hudSrc.contains(required))
        }

        val legacyTouchLabels = listOf("\"FIRE\"", "\"AUTO\"", "\"JUMP\"", "\"FOCUS\"")
        for (legacy in legacyTouchLabels) {
            assertFalse("Legacy touch control label $legacy still present in CombatInputController.kt", inputSrc.contains(legacy))
        }
    }

    @Test
    fun simPackageHasZeroAndroidOrGdxImports() {
        val simDir = File(repoRoot, "app/src/main/java/com/happypuppy/chopperandbuggy/sim")
        val files = simDir.listFiles { f -> f.extension == "kt" }.orEmpty()
        assertTrue("Expected sim Kotlin files", files.isNotEmpty())
        for (file in files) {
            val src = file.readText()
            assertFalse("${file.name} must not import android.*", src.contains("import android."))
            assertFalse("${file.name} must not import com.badlogic.gdx.*", src.contains("import com.badlogic.gdx."))
        }
        val splashSrc = File(
            repoRoot,
            "app/src/main/java/com/happypuppy/chopperandbuggy/ui/StartupSplashController.kt",
        ).readText()
        assertFalse("StartupSplashController.kt must not import android.*", splashSrc.contains("import android."))
        assertFalse("StartupSplashController.kt must not import com.badlogic.gdx.*", splashSrc.contains("import com.badlogic.gdx."))
    }

    @Test
    fun androidLauncherCachesSystemReducedMotionAndHudDoesNotRequeryProvider() {
        val launcherSrc = File(
            repoRoot,
            "app/src/main/java/com/happypuppy/chopperandbuggy/AndroidLauncher.kt",
        ).readText()
        val hudSrc = File(
            repoRoot,
            "app/src/main/java/com/happypuppy/chopperandbuggy/ui/CombatHudAndModals.kt",
        ).readText()

        assertFalse(
            "AndroidLauncher must not bind Settings IPC directly to systemReducedMotionProvider",
            launcherSrc.contains("systemReducedMotionProvider = ::readSystemReducedMotion"),
        )
        assertTrue(
            "AndroidLauncher must cache systemReducedMotion in a @Volatile field",
            launcherSrc.contains("cachedSystemReducedMotion"),
        )
        assertTrue(
            "AndroidLauncher must refresh cachedSystemReducedMotion in onResume()",
            launcherSrc.contains("override fun onResume()"),
        )
        assertFalse(
            "CombatHudAndModals must receive sysRm as a parameter instead of calling systemReducedMotionProvider()",
            hudSrc.contains("buildInfo.systemReducedMotionProvider()"),
        )
    }

    @Test
    fun topHudDoesNotMutatePauseButtonRectAndClearsShieldToWarningSpacing() {
        val hudSrc = File(
            repoRoot,
            "app/src/main/java/com/happypuppy/chopperandbuggy/ui/CombatHudAndModals.kt",
        ).readText()
        assertFalse(
            "renderTopHud must not overwrite pauseBtnRect; CombatInputController.updateLayout is the single source of truth",
            hudSrc.contains("pauseBtnRect.set("),
        )

        // F19: Shield bar right edge must clear Boss/Goose warning triangle left vertex (even at 1.05x Goose warning scale)
        val shieldBarRight = UiControlSpecs.HUD_SHIELD_BAR_X_OFFSET + UiControlSpecs.HUD_SHIELD_BAR_W
        val warningLeftVertex = UiControlSpecs.HUD_ALERT_ICON_X_OFFSET - UiControlSpecs.HUD_WARNING_ICON_HALF_W * 1.05f
        assertTrue(
            "Shield bar right ($shieldBarRight) must clear warning triangle left ($warningLeftVertex)",
            warningLeftVertex - shieldBarRight >= 10f,
        )

        // Boss/Goose HP bar right edge must clear Lives sprite on 16:9 (worldW = 960)
        val alertBarRight = UiControlSpecs.HUD_ALERT_BAR_X_OFFSET + UiControlSpecs.HUD_ALERT_BAR_W
        val livesLeft16x9 = UiControlSpecs.pauseButtonX(CombatConstants.WORLD_W) - 94f - 4f
        assertTrue(
            "Boss/Goose HP bar right ($alertBarRight) must clear 16:9 lives indicator ($livesLeft16x9)",
            livesLeft16x9 - alertBarRight >= 40f,
        )

        // F18: Top HUD bar stays fixed height (52 u) and pause button stays aligned on 16:9 and 4:3 tablets
        assertEquals(CombatConstants.HUD_TOP_Y, UiControlSpecs.hudBarBottomY(540f), 0.001f)
        assertEquals(490f, UiControlSpecs.pauseButtonY(540f), 0.001f)

        val tabletTopY = 630f
        val tabletHudY = UiControlSpecs.hudBarBottomY(tabletTopY)
        val tabletPauseY = UiControlSpecs.pauseButtonY(tabletTopY)
        assertEquals(CombatConstants.HUD_HEIGHT, tabletTopY - tabletHudY, 0.001f)
        assertTrue("Tablet pause button must sit inside top HUD bar", tabletPauseY >= tabletHudY && tabletPauseY + UiControlSpecs.HUD_PAUSE_H <= tabletTopY)
    }

    @Test
    fun backPressKeyboardResetPaletteAndReducedMotionGuardsHold() {
        val gameSrc = File(repoRoot, "app/src/main/java/com/happypuppy/chopperandbuggy/ChopperAndBuggyGdxGame.kt").readText()
        val inputSrc = File(repoRoot, "app/src/main/java/com/happypuppy/chopperandbuggy/input/CombatInputController.kt").readText()
        val rendererSrc = File(repoRoot, "app/src/main/java/com/happypuppy/chopperandbuggy/render/CombatRenderer.kt").readText()
        val hudSrc = File(repoRoot, "app/src/main/java/com/happypuppy/chopperandbuggy/ui/CombatHudAndModals.kt").readText()

        // F22: Back on READY exits and STAGE_CLEAR returns cleanly
        assertTrue("READY back press must exit app", gameSrc.contains("engine.sim.phase == GamePhase.READY") && gameSrc.contains("Gdx.app.exit()"))
        assertTrue("STAGE_CLEAR back press must be handled", gameSrc.contains("engine.sim.phase == GamePhase.STAGE_CLEAR"))

        // F24: No inline scratchColor RGB literals in virtual controls or renderer overlays
        val inlineRgb = Regex("""scratchColor\.set\(\s*\d""")
        assertFalse("CombatInputController must use GameUiPalette RGB components", inlineRgb.containsMatchIn(inputSrc))
        assertFalse("CombatRenderer must use GameUiPalette RGB components", inlineRgb.containsMatchIn(rendererSrc))

        // F25: System-locked Reduced Motion ignores taps; reducedMotion avoids respawn/shield strobes and rotation
        assertTrue("Settings Reduced Motion row tap must guard on !systemReducedMotion", hudSrc.contains("!systemReducedMotion"))
        assertTrue("CombatRenderer drawPlayer must accept reducedMotion", rendererSrc.contains("fun drawPlayer(batch: SpriteBatch, sim: CombatSimulation, reducedMotion: Boolean)"))

        // F26: Keyboard flags cleared on pause()
        assertTrue("CombatInputController must expose resetKeyboardState()", inputSrc.contains("fun resetKeyboardState()"))
        assertTrue("ChopperAndBuggyGdxGame.pause() must call inputController.resetKeyboardState()", gameSrc.contains("inputController.resetKeyboardState()"))
    }
}
