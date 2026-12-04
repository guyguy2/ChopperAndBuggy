package com.happypuppy.chopperandbuggy.render

import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.happypuppy.chopperandbuggy.sim.BiomeType
import com.happypuppy.chopperandbuggy.sim.CombatConstants
import kotlin.math.max

/**
 * Cover-aspect parallax biome backdrop and seamlessly scrolling ground roadbed renderer.
 * Ensures zero black pillarboxes across ultra-wide displays (e.g., 20:9 Pixel_10).
 */
class ParallaxRenderer(private val sprites: CombatSprites) {
    fun renderBackdropAndRoad(
        batch: SpriteBatch,
        biome: BiomeType,
        scrollOffset: Float,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val bg = when (biome) {
            BiomeType.DESERT -> sprites.bgDesert
            BiomeType.CITY -> sprites.bgCity
            BiomeType.SNOW -> sprites.bgSnow
            BiomeType.FORTRESS -> sprites.bgFortress
        }
        val road = when (biome) {
            BiomeType.DESERT -> sprites.roadDesert
            BiomeType.CITY -> sprites.roadCity
            BiomeType.SNOW -> sprites.roadSnow
            BiomeType.FORTRESS -> sprites.roadFortress
        }

        // Cover-aspect scaling across full extended viewport bounds, wrapped continuously so edges never clip
        val scale = max(worldW / bg.width.toFloat(), worldH / bg.height.toFloat())
        val drawW = bg.width * scale
        val drawH = bg.height * scale
        val parallaxShift = (scrollOffset * 0.08f) % drawW
        val bgX = leftX - parallaxShift
        val bgY = bottomY + (worldH - drawH) * 0.5f

        batch.setColor(0.95f, 0.95f, 0.95f, 1f)
        batch.draw(bg, bgX, bgY, drawW, drawH)
        if (bgX + drawW < leftX + worldW) {
            batch.draw(bg, bgX + drawW, bgY, drawW, drawH)
        }

        // Seamless roadbed strip along y = 0..GROUND_Y (74 u) across full extended width
        val tileW = 512f
        val roadH = CombatConstants.GROUND_Y
        val offset = scrollOffset % tileW
        var x = leftX - offset - tileW
        val endX = leftX + worldW + tileW
        batch.setColor(1f, 1f, 1f, 1f)
        while (x < endX) {
            batch.draw(road, x, bottomY, tileW, roadH - bottomY)
            x += tileW
        }
    }
}
