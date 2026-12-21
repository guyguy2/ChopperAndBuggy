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
    fun allInteractiveIconButtonsMeetMinimum48UnitTouchTarget() {
        val targets = UiControlSpecs.allInteractiveTargets()
        assertTrue("Expected at least 20 interactive icon targets", targets.size >= 20)
        for (target in targets) {
            assertTrue(
                "${target.id} width ${target.width} < ${UiControlSpecs.MIN_TOUCH_TARGET}",
                target.width >= UiControlSpecs.MIN_TOUCH_TARGET,
            )
            assertTrue(
                "${target.id} height ${target.height} < ${UiControlSpecs.MIN_TOUCH_TARGET}",
                target.height >= UiControlSpecs.MIN_TOUCH_TARGET,
            )
        }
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
            "\"CANCEL\"",
            "\"BACK\"",
        )
        for (legacy in legacyHudLabels) {
            assertFalse("Legacy button label $legacy still present in CombatHudAndModals.kt", hudSrc.contains(legacy))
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
}
