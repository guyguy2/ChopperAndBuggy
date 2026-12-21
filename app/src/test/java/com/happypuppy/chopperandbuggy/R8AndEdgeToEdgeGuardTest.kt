package com.happypuppy.chopperandbuggy

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class R8AndEdgeToEdgeGuardTest {
    private fun resolveAppDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (File(cwd, "proguard-rules.pro").exists()) cwd else File(cwd, "app")
    }

    @Test
    fun proguardRulesAvoidBlanketLibgdxKeepWildcards() {
        val proguardRules = File(resolveAppDir(), "proguard-rules.pro").readText()
        val activeLines = proguardRules.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .joinToString("\n")

        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.backends.android.**",
            !activeLines.contains("com.badlogic.gdx.backends.android.**"),
        )
        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.graphics.**",
            !activeLines.contains("com.badlogic.gdx.graphics.**"),
        )
        assertTrue(
            "proguard-rules.pro must not keep com.badlogic.gdx.utils.**",
            !activeLines.contains("com.badlogic.gdx.utils.**"),
        )
        assertTrue(
            "proguard-rules.pro must not suppress all libGDX warnings with -dontwarn com.badlogic.gdx.**",
            !activeLines.contains("-dontwarn com.badlogic.gdx.**"),
        )
        assertTrue(
            "proguard-rules.pro must preserve JNI native methods and descriptors",
            activeLines.contains("-keepclasseswithmembernames,includedescriptorclasses") &&
                activeLines.contains("native <methods>;"),
        )
    }

    @Test
    fun api35StylesOmitDeprecatedBarColorsAndUseAlwaysCutout() {
        val stylesV35File = File(resolveAppDir(), "src/main/res/values-v35/styles.xml")
        assertTrue("values-v35/styles.xml must exist", stylesV35File.exists())
        val stylesV35Xml = stylesV35File.readText()

        assertTrue(
            "values-v35/styles.xml must override ChopperAndBuggyTheme.Base",
            stylesV35Xml.contains("ChopperAndBuggyTheme.Base"),
        )
        assertTrue(
            "values-v35/styles.xml must set windowBackground",
            stylesV35Xml.contains("android:windowBackground"),
        )
        assertTrue(
            "values-v35/styles.xml must set always cutout mode",
            stylesV35Xml.contains("always"),
        )
        assertTrue(
            "values-v35/styles.xml must omit deprecated statusBarColor",
            !stylesV35Xml.contains("android:statusBarColor"),
        )
        assertTrue(
            "values-v35/styles.xml must omit deprecated navigationBarColor",
            !stylesV35Xml.contains("android:navigationBarColor"),
        )
    }

    @Test
    fun manifestDeclaresGameCategoryAndSmallestScreenSize() {
        val manifestXml = File(resolveAppDir(), "src/main/AndroidManifest.xml").readText()
        assertTrue(
            "AndroidManifest.xml <application> must declare android:appCategory=\"game\" for Android 16 large screens",
            manifestXml.contains("android:appCategory=\"game\""),
        )
        assertTrue(
            "AndroidLauncher android:configChanges must include smallestScreenSize",
            Regex("""android:configChanges="[^"]*smallestScreenSize[^"]*"""").containsMatchIn(manifestXml),
        )
    }

    @Test
    fun androidLauncherFollowsApi35EdgeToEdgeAndPlayStoreGuards() {
        val launcherSrc = File(
            resolveAppDir(),
            "src/main/java/com/happypuppy/chopperandbuggy/AndroidLauncher.kt",
        ).readText()

        assertTrue(
            "setDecorFitsSystemWindows(false) must be restricted to API 30-34",
            launcherSrc.contains("UPSIDE_DOWN_CAKE") &&
                launcherSrc.contains("setDecorFitsSystemWindows(false)"),
        )
        assertTrue(
            "useImmersiveMode must only be enabled below API 30",
            launcherSrc.contains("useImmersiveMode = Build.VERSION.SDK_INT < Build.VERSION_CODES.R"),
        )
        val initIdx = launcherSrc.indexOf("initialize(")
        val configIdx = launcherSrc.indexOf("configureEdgeToEdgeSystemBars()")
        assertTrue(
            "configureEdgeToEdgeSystemBars() must be invoked after initialize(...)",
            initIdx in 0 until configIdx,
        )
        assertTrue(
            "AndroidLauncher must attach an OnApplyWindowInsetsListener for display cutout insets",
            launcherSrc.contains("setOnApplyWindowInsetsListener") &&
                launcherSrc.contains("displayCutout"),
        )
        assertTrue(
            "openPlayStore must guard against finishing/destroyed Activity",
            launcherSrc.contains("if (isFinishing || isDestroyed) return@runOnUiThread"),
        )
        assertTrue(
            "openPlayStore must catch SecurityException on startActivity calls",
            Regex("""catch \(_: SecurityException\)""").findAll(launcherSrc).count() >= 2,
        )
    }
}
