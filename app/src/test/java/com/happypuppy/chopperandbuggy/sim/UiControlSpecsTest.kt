package com.happypuppy.chopperandbuggy.sim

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
    }
}
