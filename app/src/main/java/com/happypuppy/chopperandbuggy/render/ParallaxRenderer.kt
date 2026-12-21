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

        // Cover-aspect scaling across full extended viewport bounds + 10 u shake overscan
        val viewLeft = leftX - SHAKE_OVERSCAN
        val viewBottom = bottomY - SHAKE_OVERSCAN
        val viewW = worldW + SHAKE_OVERSCAN * 2f
        val viewH = worldH + SHAKE_OVERSCAN * 2f
        val viewRight = viewLeft + viewW

        val scale = max(viewW / bg.width.toFloat(), viewH / bg.height.toFloat())
        val drawW = bg.width * scale
        val drawH = bg.height * scale
        val rawShift = (scrollOffset * 0.08f) % drawW
        val parallaxShift = if (rawShift < 0f) rawShift + drawW else rawShift
        val bgX = viewLeft - parallaxShift
        val bgY = viewBottom + (viewH - drawH) * 0.5f

        batch.setColor(0.95f, 0.95f, 0.95f, 1f)
        var tileX = bgX
        while (tileX < viewRight) {
            batch.draw(bg, tileX, bgY, drawW, drawH)
            tileX += drawW
        }

        // Seamless unstretched roadbed strip along y = 0..GROUND_Y (74 u) across full extended width
        val tileW = 512f
        val roadH = CombatConstants.GROUND_Y
        val rawRoadOffset = scrollOffset % tileW
        val offset = if (rawRoadOffset < 0f) rawRoadOffset + tileW else rawRoadOffset
        var x = viewLeft - offset - tileW
        val endX = viewRight + tileW
        batch.setColor(1f, 1f, 1f, 1f)
        while (x < endX) {
            batch.draw(road, x, 0f, tileW, roadH)
            // Non-stretched lower road skirt below y = 0 (covers shake overscan and narrower-than-16:9 tablets)
            if (viewBottom < 0f) {
                batch.draw(
                    road,
                    x,
                    viewBottom,
                    tileW,
                    -viewBottom + 0.5f,
                    0,
                    road.height - 2,
                    road.width,
                    2,
                    false,
                    false,
                )
            }
            x += tileW
        }
    }

    companion object {
        const val SHAKE_OVERSCAN = 10f
    }
}
