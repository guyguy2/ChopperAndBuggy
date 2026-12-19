package com.happypuppy.chopperandbuggy

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.hypot

class LauncherIconAssetTest {

    private val repoRoot: File by lazy {
        var dir: File = File(requireNotNull(System.getProperty("user.dir"))).canonicalFile
        while (dir.parentFile != null && !File(dir, "settings.gradle.kts").exists()) {
            dir = requireNotNull(dir.parentFile)
        }
        dir
    }

    private val resDir: File get() = File(repoRoot, "app/src/main/res")

    @Test
    fun adaptiveLauncherIconsReferenceRedesignedLayers() {
        for (name in listOf("ic_launcher.xml", "ic_launcher_round.xml")) {
            val xml = File(resDir, "mipmap-anydpi-v26/$name").readText()
            assertTrue("$name missing drawable background", xml.contains("@drawable/ic_launcher_background"))
            assertTrue("$name missing foreground", xml.contains("@drawable/ic_launcher_foreground"))
            assertTrue("$name missing monochrome", xml.contains("@drawable/ic_launcher_monochrome"))
        }
    }

    @Test
    fun foregroundAndMonochromeFocalArtworkStayWithin66dpSafeZone() {
        val safeRadius = 33.0
        for (name in listOf("ic_launcher_foreground.xml", "ic_launcher_monochrome.xml")) {
            val file = File(resDir, "drawable/$name")
            assertTrue("Missing $name", file.exists())
            val maxRadius = computeMaxFocalRadius(file)
            assertTrue(
                "$name focal artwork exceeds 66dp safe radius (33.0): got $maxRadius",
                maxRadius <= safeRadius,
            )
            assertTrue(
                "$name focal artwork is unexpectedly tiny: maxRadius=$maxRadius",
                maxRadius >= 24.0,
            )
        }
    }

    @Test
    fun allIconVectorsUse108dpViewport() {
        val vectors = listOf(
            "ic_launcher_background.xml",
            "ic_launcher_foreground.xml",
            "ic_launcher_monochrome.xml",
            "ic_splash.xml",
        )
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        for (name in vectors) {
            val doc = factory.newDocumentBuilder().parse(File(resDir, "drawable/$name"))
            val root = doc.documentElement
            assertEquals("vector", root.tagName)
            assertEquals("108", root.getAttributeNS(ANDROID_NS, "viewportWidth"))
            assertEquals("108", root.getAttributeNS(ANDROID_NS, "viewportHeight"))
        }
    }

    @Test
    fun storeAndPlaystoreIconsMatchOpaque512x512PngUnderOneMegabyte() {
        val storeIcon = File(repoRoot, "docs/store-assets/icon_512.png")
        val appStoreIcon = File(repoRoot, "app/src/main/ic_launcher-playstore.png")
        assertTrue("Missing docs/store-assets/icon_512.png", storeIcon.exists())
        assertTrue("Missing app/src/main/ic_launcher-playstore.png", appStoreIcon.exists())
        assertTrue("icon_512.png exceeds 1 MB", storeIcon.length() <= 1_048_576L)
        assertArrayEquals(
            "docs/store-assets/icon_512.png and app/src/main/ic_launcher-playstore.png must match",
            storeIcon.readBytes(),
            appStoreIcon.readBytes(),
        )

        val image = ImageIO.read(storeIcon)
        assertEquals(512, image.width)
        assertEquals(512, image.height)
        assertFalse("icon_512.png must not have an alpha channel", image.colorModel.hasAlpha())
    }

    private fun computeMaxFocalRadius(file: File): Double {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val root = factory.newDocumentBuilder().parse(file).documentElement
        var maxR = 0.0

        val children = root.childNodes
        for (idx in 0 until children.length) {
            val child = children.item(idx) as? org.w3c.dom.Element ?: continue
            if (child.tagName != "path") continue
            val d = child.getAttributeNS(ANDROID_NS, "pathData")
            val tokens = PATH_TOKEN_REGEX.findAll(d).map { it.value }.toList()
            var i = 0
            var cmd = ""
            while (i < tokens.size) {
                val tok = tokens[i]
                if (tok.length == 1 && tok[0].isLetter()) {
                    cmd = tok
                    i++
                    continue
                }
                when (cmd) {
                    "M", "L", "T" -> {
                        val x = tokens[i].toDouble()
                        val y = tokens[i + 1].toDouble()
                        maxR = maxOf(maxR, hypot(x - 54.0, y - 54.0))
                        i += 2
                    }
                    "A" -> {
                        // A rx ry x-axis-rotation large-arc-flag sweep-flag x y
                        val rx = tokens[i].toDouble()
                        val ry = tokens[i + 1].toDouble()
                        val x = tokens[i + 5].toDouble()
                        val y = tokens[i + 6].toDouble()
                        maxR = maxOf(maxR, hypot(x - 54.0, y - 54.0))
                        // Check approximate arc bounding extent for circles (two half-arcs)
                        maxR = maxOf(maxR, hypot(x - 54.0, (y - ry) - 54.0).coerceAtMost(hypot(x - 54.0, y - 54.0) + ry * 0.25))
                        if (rx > 0.0 && ry > 0.0) {
                            // Endpoint already checked above
                        }
                        i += 7
                    }
                    "C" -> {
                        for (k in 0..2) {
                            val x = tokens[i + k * 2].toDouble()
                            val y = tokens[i + k * 2 + 1].toDouble()
                            maxR = maxOf(maxR, hypot(x - 54.0, y - 54.0))
                        }
                        i += 6
                    }
                    "Q" -> {
                        for (k in 0..1) {
                            val x = tokens[i + k * 2].toDouble()
                            val y = tokens[i + k * 2 + 1].toDouble()
                            maxR = maxOf(maxR, hypot(x - 54.0, y - 54.0))
                        }
                        i += 4
                    }
                    else -> i++
                }
            }
        }
        return maxR
    }

    companion object {
        private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
        private val PATH_TOKEN_REGEX = Regex("[A-Za-z]|[-+]?(?:\\d+\\.?\\d*|\\.\\d+)")
    }
}
