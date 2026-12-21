package com.happypuppy.chopperandbuggy.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Zero-allocation ShapeRenderer vector iconography for Chopper & Buggy HUD,
 * touch action buttons, and modal controls.
 *
 * Caller must have an active ShapeRenderer.begin(ShapeType.Filled) pass
 * (with GameUiPrimitives.enableAlphaBlend() already called for translucent passes).
 */
object UiIcons {
    private const val DEG_TO_RAD = (PI / 180.0).toFloat()

    // Precomputed 8-tooth gear unit vectors (zero per-frame trig)
    private val GEAR_COS = FloatArray(8) { i -> cos(i * 45.0 * PI / 180.0).toFloat() }
    private val GEAR_SIN = FloatArray(8) { i -> sin(i * 45.0 * PI / 180.0).toFloat() }

    // Precomputed 5-point star unit vectors (10 alternating outer/inner vertices)
    private val STAR_COS = FloatArray(10) { i -> cos((90.0 + i * 36.0) * PI / 180.0).toFloat() }
    private val STAR_SIN = FloatArray(10) { i -> sin((90.0 + i * 36.0) * PI / 180.0).toFloat() }

    fun drawPauseIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        val barW = 5.4f * scale
        val barH = 18.5f * scale
        val gap = 6.4f * scale
        val corner = 2.0f * scale
        val bottomY = cy - barH * 0.5f
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - gap * 0.5f - barW, bottomY, barW, barH, corner, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx + gap * 0.5f, bottomY, barW, barH, corner, color)
    }

    fun drawPlayIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        val ox = cx + 1.8f * scale
        val halfH = 11.5f * scale
        val leftX = ox - 9.5f * scale
        val rightX = ox + 10.5f * scale
        shapes.color = color
        shapes.triangle(leftX, cy - halfH, leftX, cy + halfH, rightX, cy)
    }

    fun drawNextStageIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        val halfH = 10.5f * scale
        val triW = 11.5f * scale
        shapes.color = color
        // First chevron-play triangle
        val x1 = cx - triW * 0.92f
        shapes.triangle(x1, cy - halfH, x1, cy + halfH, x1 + triW, cy)
        // Second chevron-play triangle
        val x2 = cx + 0.5f * scale
        shapes.triangle(x2, cy - halfH, x2, cy + halfH, x2 + triW, cy)
    }

    fun drawRetryIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        val rMid = 10.4f * scale
        val halfThick = 2.1f * scale
        shapes.color = color
        // Clockwise 290-degree open ring (-20 deg clockwise around top to +50 deg)
        drawArcStroke(shapes, cx, cy, rMid - halfThick, rMid + halfThick, startDeg = -20f, endDeg = -310f, segments = 22)
        // Bold clockwise arrowhead at 50 deg pointing down-right into the open gap
        drawClockwiseArrowhead(shapes, cx, cy, rMid, angleDeg = 50f, tipLen = 7.0f * scale, backLen = 1.6f * scale, barbHalfW = 5.8f * scale)
    }

    fun drawHomeIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        // Gabled roof triangle
        shapes.triangle(
            cx - 13.5f * scale, cy + 0.5f * scale,
            cx + 13.5f * scale, cy + 0.5f * scale,
            cx, cy + 12.2f * scale,
        )
        // House body
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 9.6f * scale,
            cy - 11.2f * scale,
            19.2f * scale,
            12.8f * scale,
            2.0f * scale,
            color,
        )
        // Recessed doorway cutout
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 3.2f * scale,
            cy - 11.4f * scale,
            6.4f * scale,
            7.8f * scale,
            1.4f * scale,
            bgCutout,
        )
    }

    fun drawSettingsGearIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        // 8 radial gear teeth
        val innerR = 7.4f * scale
        val outerR = 12.6f * scale
        val halfW = 2.4f * scale
        for (i in 0 until 8) {
            val ux = GEAR_COS[i]
            val uy = GEAR_SIN[i]
            val px = -uy * halfW
            val py = ux * halfW
            val x1 = cx + ux * innerR
            val y1 = cy + uy * innerR
            val x2 = cx + ux * outerR
            val y2 = cy + uy * outerR
            drawQuad(
                shapes,
                x1 - px, y1 - py,
                x1 + px, y1 + py,
                x2 + px * 0.82f, y2 + py * 0.82f,
                x2 - px * 0.82f, y2 - py * 0.82f,
            )
        }
        // Main gear wheel + hollow center
        shapes.circle(cx, cy, 9.2f * scale, 22)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 4.3f * scale, 16)
    }

    fun drawHelpIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        // Outer circular badge ring
        shapes.color = color
        shapes.circle(cx, cy, 12.2f * scale, 24)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 9.8f * scale, 22)

        // Question mark top hook arc + vertical neck + dot
        shapes.color = color
        drawArcStroke(shapes, cx, cy + 2.8f * scale, 2.3f * scale, 4.9f * scale, startDeg = 175f, endDeg = -45f, segments = 14)
        drawThickLine(shapes, cx + 2.5f * scale, cy + 0.3f * scale, cx, cy - 1.7f * scale, 2.5f * scale)
        shapes.rect(cx - 1.35f * scale, cy - 4.4f * scale, 2.7f * scale, 3.0f * scale)
        shapes.circle(cx, cy - 6.8f * scale, 1.55f * scale, 12)
    }

    fun drawInfoIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        // Crisp circled 'i'
        shapes.color = color
        shapes.circle(cx, cy, 12.2f * scale, 24)
        shapes.color = bgCutout
        shapes.circle(cx, cy, 9.8f * scale, 22)

        shapes.color = color
        shapes.circle(cx, cy + 5.2f * scale, 1.85f * scale, 12)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 1.65f * scale,
            cy - 6.6f * scale,
            3.3f * scale,
            8.8f * scale,
            1.4f * scale,
            color,
        )
    }

    fun drawTrashIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        // Lid handle
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 3.6f * scale, cy + 8.6f * scale, 7.2f * scale, 3.0f * scale, 1.2f * scale, color)
        // Lid bar
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 10.6f * scale, cy + 5.8f * scale, 21.2f * scale, 3.2f * scale, 1.4f * scale, color)
        // Tapered bin body
        drawQuad(
            shapes,
            cx - 8.6f * scale, cy + 4.4f * scale,
            cx + 8.6f * scale, cy + 4.4f * scale,
            cx + 7.0f * scale, cy - 11.0f * scale,
            cx - 7.0f * scale, cy - 11.0f * scale,
        )
        // Three vertical rib cutouts for instant readability
        shapes.color = bgCutout
        shapes.rect(cx - 4.4f * scale, cy - 8.2f * scale, 1.8f * scale, 10.2f * scale)
        shapes.rect(cx - 0.9f * scale, cy - 8.2f * scale, 1.8f * scale, 10.2f * scale)
        shapes.rect(cx + 2.6f * scale, cy - 8.2f * scale, 1.8f * scale, 10.2f * scale)
    }

    fun drawCheckIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 3.4f * scale
        val x0 = cx - 9.4f * scale
        val y0 = cy + 0.4f * scale
        val xm = cx - 2.4f * scale
        val ym = cy - 6.8f * scale
        val x1 = cx + 10.2f * scale
        val y1 = cy + 7.6f * scale
        drawThickLine(shapes, x0, y0, xm, ym, thick)
        drawThickLine(shapes, xm, ym, x1, y1, thick)
        shapes.circle(xm, ym, thick * 0.5f, 10)
        shapes.circle(x0, y0, thick * 0.5f, 10)
        shapes.circle(x1, y1, thick * 0.5f, 10)
    }

    fun drawCloseIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val d = 8.4f * scale
        val thick = 3.2f * scale
        drawThickLine(shapes, cx - d, cy - d, cx + d, cy + d, thick)
        drawThickLine(shapes, cx - d, cy + d, cx + d, cy - d, thick)
        shapes.circle(cx - d, cy - d, thick * 0.5f, 8)
        shapes.circle(cx + d, cy + d, thick * 0.5f, 8)
        shapes.circle(cx - d, cy + d, thick * 0.5f, 8)
        shapes.circle(cx + d, cy - d, thick * 0.5f, 8)
    }

    fun drawBackArrowIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val thick = 3.2f * scale
        val leftX = cx - 9.2f * scale
        val rightX = cx + 9.8f * scale
        drawThickLine(shapes, leftX + 2.0f * scale, cy, rightX, cy, thick)
        drawThickLine(shapes, leftX, cy, cx - 1.2f * scale, cy + 7.8f * scale, thick)
        drawThickLine(shapes, leftX, cy, cx - 1.2f * scale, cy - 7.8f * scale, thick)
        shapes.circle(leftX, cy, thick * 0.5f, 8)
        shapes.circle(rightX, cy, thick * 0.5f, 8)
    }

    fun drawStarIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        val rOut = 12.6f * scale
        val rIn = 5.4f * scale
        for (i in 0 until 10) {
            val next = (i + 1) % 10
            val r1 = if (i % 2 == 0) rOut else rIn
            val r2 = if (next % 2 == 0) rOut else rIn
            shapes.triangle(
                cx, cy,
                cx + STAR_COS[i] * r1, cy + STAR_SIN[i] * r1,
                cx + STAR_COS[next] * r2, cy + STAR_SIN[next] * r2,
            )
        }
    }

    /**
     * Primary FIRE touch button icon: bold tactical crosshair + twin tracer shells.
     * When autoFire is enabled, wraps the reticle with dual clockwise continuous-fire loop arcs.
     */
    fun drawFireActionIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        primaryColor: Color,
        accentColor: Color,
        autoFire: Boolean,
        scale: Float = 1f,
    ) {
        val ringR = 14.5f * scale
        val thick = 2.6f * scale

        if (autoFire) {
            // Dual continuous-fire clockwise loop arcs around the barrel/crosshair
            shapes.color = accentColor
            drawArcStroke(shapes, cx, cy, ringR + 2.6f * scale, ringR + 5.6f * scale, startDeg = 158f, endDeg = 22f, segments = 12)
            drawClockwiseArrowhead(shapes, cx, cy, ringR + 4.1f * scale, angleDeg = 22f, tipLen = 5.2f * scale, backLen = 1.4f * scale, barbHalfW = 4.2f * scale)

            drawArcStroke(shapes, cx, cy, ringR + 2.6f * scale, ringR + 5.6f * scale, startDeg = 338f, endDeg = 202f, segments = 12)
            drawClockwiseArrowhead(shapes, cx, cy, ringR + 4.1f * scale, angleDeg = 202f, tipLen = 5.2f * scale, backLen = 1.4f * scale, barbHalfW = 4.2f * scale)
        }

        // Crisp tactical crosshair reticle
        shapes.color = primaryColor
        drawArcStroke(shapes, cx, cy, ringR - thick, ringR, startDeg = 0f, endDeg = 360f, segments = 24)
        // Four cardinal reticle ticks protruding outside and inside the ring
        val tickW = 2.8f * scale
        val tickLen = 8.0f * scale
        shapes.rect(cx - tickW * 0.5f, cy + ringR - 3.6f * scale, tickW, tickLen)
        shapes.rect(cx - tickW * 0.5f, cy - ringR - tickLen + 3.6f * scale, tickW, tickLen)
        shapes.rect(cx + ringR - 3.6f * scale, cy - tickW * 0.5f, tickLen, tickW)
        shapes.rect(cx - ringR - tickLen + 3.6f * scale, cy - tickW * 0.5f, tickLen, tickW)

        // Central twin-bullet / muzzle flash diamond
        shapes.color = accentColor
        val d = 5.4f * scale
        shapes.triangle(cx, cy + d, cx + d, cy, cx, cy - d)
        shapes.triangle(cx, cy + d, cx - d, cy, cx, cy - d)
        shapes.color = primaryColor
        shapes.circle(cx, cy, 2.4f * scale, 12)
    }

    /**
     * Buggy contextual JUMP button icon: bold upward launch arrow + stacked chevron above a ground spring arc.
     */
    fun drawJumpActionIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        primaryColor: Color,
        accentColor: Color,
        scale: Float = 1f,
    ) {
        // Curved launch pad / ground arc below
        shapes.color = accentColor
        drawArcStroke(shapes, cx, cy - 17.5f * scale, 10.0f * scale, 12.8f * scale, startDeg = 140f, endDeg = 40f, segments = 12)

        // Bold upward arrow shaft + arrowhead
        shapes.color = primaryColor
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            cx - 3.2f * scale,
            cy - 6.0f * scale,
            6.4f * scale,
            12.5f * scale,
            1.8f * scale,
            primaryColor,
        )
        shapes.triangle(
            cx - 11.4f * scale, cy + 4.4f * scale,
            cx + 11.4f * scale, cy + 4.4f * scale,
            cx, cy + 16.0f * scale,
        )
    }

    /**
     * Helicopter contextual FOCUS button icon: converging precision lock-on brackets + tight forward stream core.
     */
    fun drawFocusActionIcon(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        primaryColor: Color,
        accentColor: Color,
        scale: Float = 1f,
    ) {
        // Four inward-pointing converging triangles (narrow focus stream)
        shapes.color = primaryColor
        val out = 16.2f * scale
        val tip = 7.4f * scale
        val halfB = 4.6f * scale
        // Top pointing down
        shapes.triangle(cx - halfB, cy + out, cx + halfB, cy + out, cx, cy + tip)
        // Bottom pointing up
        shapes.triangle(cx - halfB, cy - out, cx + halfB, cy - out, cx, cy - tip)
        // Left pointing right
        shapes.triangle(cx - out, cy - halfB, cx - out, cy + halfB, cx - tip, cy)
        // Right pointing left
        shapes.triangle(cx + out, cy - halfB, cx + out, cy + halfB, cx + tip, cy)

        // Concentric tight inner focus ring + glowing core dot
        shapes.color = accentColor
        drawArcStroke(shapes, cx, cy, 4.2f * scale, 6.4f * scale, startDeg = 0f, endDeg = 360f, segments = 18)
        shapes.color = primaryColor
        shapes.circle(cx, cy, 2.8f * scale, 12)
    }

    /**
     * Settings row category icons (compact 18-22u glyphs).
     */
    fun drawSpeakerIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, muted: Boolean, scale: Float = 1f) {
        shapes.color = color
        // Speaker rear box
        shapes.rect(cx - 8.5f * scale, cy - 3.6f * scale, 4.2f * scale, 7.2f * scale)
        // Speaker flare cone
        drawQuad(
            shapes,
            cx - 4.6f * scale, cy - 3.6f * scale,
            cx + 1.0f * scale, cy - 8.2f * scale,
            cx + 1.0f * scale, cy + 8.2f * scale,
            cx - 4.6f * scale, cy + 3.6f * scale,
        )
        if (!muted) {
            drawArcStroke(shapes, cx + 1.6f * scale, cy, 3.2f * scale, 5.0f * scale, startDeg = 48f, endDeg = -48f, segments = 8)
            drawArcStroke(shapes, cx + 1.6f * scale, cy, 6.8f * scale, 8.6f * scale, startDeg = 52f, endDeg = -52f, segments = 10)
        } else {
            drawThickLine(shapes, cx + 3.6f * scale, cy - 4.0f * scale, cx + 9.6f * scale, cy + 4.0f * scale, 2.2f * scale)
            drawThickLine(shapes, cx + 3.6f * scale, cy + 4.0f * scale, cx + 9.6f * scale, cy - 4.0f * scale, 2.2f * scale)
        }
    }

    fun drawMusicIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, muted: Boolean, scale: Float = 1f) {
        shapes.color = color
        // Left & right note heads
        shapes.circle(cx - 5.2f * scale, cy - 5.2f * scale, 3.0f * scale, 12)
        shapes.circle(cx + 4.4f * scale, cy - 3.8f * scale, 3.0f * scale, 12)
        // Stems
        shapes.rect(cx - 3.2f * scale, cy - 5.2f * scale, 2.2f * scale, 12.2f * scale)
        shapes.rect(cx + 6.4f * scale, cy - 3.8f * scale, 2.2f * scale, 12.6f * scale)
        // Slanted top beam
        drawQuad(
            shapes,
            cx - 3.2f * scale, cy + 7.0f * scale,
            cx + 8.6f * scale, cy + 9.2f * scale,
            cx + 8.6f * scale, cy + 6.4f * scale,
            cx - 3.2f * scale, cy + 4.2f * scale,
        )
        if (muted) {
            drawThickLine(shapes, cx - 9.0f * scale, cy - 8.0f * scale, cx + 9.0f * scale, cy + 8.5f * scale, 2.4f * scale)
        }
    }

    fun drawHapticsIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, enabled: Boolean, scale: Float = 1f) {
        shapes.color = color
        // Phone handset silhouette
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 4.6f * scale, cy - 8.2f * scale, 9.2f * scale, 16.4f * scale, 2.0f * scale, color)
        GameUiPrimitives.drawRoundedRectFilled(shapes, cx - 3.0f * scale, cy - 5.4f * scale, 6.0f * scale, 10.8f * scale, 1.0f * scale, bgCutout)
        if (enabled) {
            // Left and right vibration bars
            shapes.color = color
            shapes.rect(cx - 7.8f * scale, cy - 5.2f * scale, 1.8f * scale, 10.4f * scale)
            shapes.rect(cx + 6.0f * scale, cy - 5.2f * scale, 1.8f * scale, 10.4f * scale)
            shapes.rect(cx - 10.6f * scale, cy - 2.8f * scale, 1.6f * scale, 5.6f * scale)
            shapes.rect(cx + 9.0f * scale, cy - 2.8f * scale, 1.6f * scale, 5.6f * scale)
        }
    }

    fun drawMotionIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, reduced: Boolean, scale: Float = 1f) {
        shapes.color = color
        // Diamond / motion trail lines
        val r = 5.4f * scale
        shapes.triangle(cx + 3.0f * scale, cy + r, cx + 3.0f * scale + r, cy, cx + 3.0f * scale, cy - r)
        shapes.triangle(cx + 3.0f * scale, cy + r, cx + 3.0f * scale - r, cy, cx + 3.0f * scale, cy - r)
        if (!reduced) {
            shapes.rect(cx - 9.4f * scale, cy + 3.2f * scale, 6.6f * scale, 2.0f * scale)
            shapes.rect(cx - 10.8f * scale, cy - 1.0f * scale, 7.6f * scale, 2.0f * scale)
            shapes.rect(cx - 8.4f * scale, cy - 5.2f * scale, 5.6f * scale, 2.0f * scale)
        } else {
            // Calm horizontal stabilizer line
            shapes.rect(cx - 9.2f * scale, cy - 1.0f * scale, 5.8f * scale, 2.0f * scale)
        }
    }

    fun drawPilotModeIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, wingman: Boolean, scale: Float = 1f) {
        shapes.color = color
        if (!wingman) {
            // Single flight chevron / solo wing emblem
            shapes.triangle(cx - 8.0f * scale, cy - 5.2f * scale, cx + 9.2f * scale, cy, cx - 3.0f * scale, cy)
            shapes.triangle(cx - 8.0f * scale, cy + 5.2f * scale, cx + 9.2f * scale, cy, cx - 3.0f * scale, cy)
        } else {
            // Dual staggered formation chevrons (leader + AI wingman)
            val lx = cx + 2.4f * scale
            val ly = cy + 3.4f * scale
            shapes.triangle(lx - 6.4f * scale, ly - 4.0f * scale, lx + 7.2f * scale, ly, lx - 2.2f * scale, ly)
            shapes.triangle(lx - 6.4f * scale, ly + 4.0f * scale, lx + 7.2f * scale, ly, lx - 2.2f * scale, ly)

            val wx = cx - 3.0f * scale
            val wy = cy - 4.2f * scale
            shapes.triangle(wx - 5.8f * scale, wy - 3.6f * scale, wx + 6.4f * scale, wy, wx - 2.0f * scale, wy)
            shapes.triangle(wx - 5.8f * scale, wy + 3.6f * scale, wx + 6.4f * scale, wy, wx - 2.0f * scale, wy)
        }
    }

    fun drawSwapArrowsIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        // Top arrow pointing right
        shapes.rect(cx - 7.4f * scale, cy + 2.2f * scale, 10.0f * scale, 2.2f * scale)
        shapes.triangle(cx + 2.4f * scale, cy + 6.6f * scale, cx + 2.4f * scale, cy + 0.0f * scale, cx + 7.8f * scale, cy + 3.3f * scale)
        // Bottom arrow pointing left
        shapes.rect(cx - 2.6f * scale, cy - 4.4f * scale, 10.0f * scale, 2.2f * scale)
        shapes.triangle(cx - 2.4f * scale, cy - 0.0f * scale, cx - 2.4f * scale, cy - 6.6f * scale, cx - 7.8f * scale, cy - 3.3f * scale)
    }

    /**
     * Compact HUD status glyphs (weapon bolt, shield crest, boss/goose alert diamond).
     */
    fun drawWeaponBoltIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.triangle(
            cx + 2.4f * scale, cy + 8.0f * scale,
            cx - 4.6f * scale, cy - 0.6f * scale,
            cx + 1.4f * scale, cy - 0.6f * scale,
        )
        shapes.triangle(
            cx - 2.4f * scale, cy - 8.0f * scale,
            cx + 4.6f * scale, cy + 0.6f * scale,
            cx - 1.4f * scale, cy + 0.6f * scale,
        )
    }

    fun drawShieldIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, scale: Float = 1f) {
        shapes.color = color
        // Upper shield crest rectangle + pointed lower kite
        shapes.rect(cx - 5.6f * scale, cy - 0.2f * scale, 11.2f * scale, 6.2f * scale)
        shapes.triangle(cx - 5.6f * scale, cy - 0.2f * scale, cx + 5.6f * scale, cy - 0.2f * scale, cx, cy - 7.6f * scale)
        shapes.triangle(cx - 5.6f * scale, cy + 6.0f * scale, cx + 5.6f * scale, cy + 6.0f * scale, cx, cy + 8.0f * scale)
    }

    fun drawWarningIcon(shapes: ShapeRenderer, cx: Float, cy: Float, color: Color, bgCutout: Color, scale: Float = 1f) {
        shapes.color = color
        shapes.triangle(
            cx - 7.6f * scale, cy - 6.0f * scale,
            cx + 7.6f * scale, cy - 6.0f * scale,
            cx, cy + 7.6f * scale,
        )
        shapes.color = bgCutout
        shapes.rect(cx - 1.0f * scale, cy - 1.2f * scale, 2.0f * scale, 5.2f * scale)
        shapes.circle(cx, cy - 3.6f * scale, 1.15f * scale, 8)
    }

    /**
     * Modern pill toggle switch (replaces ON/OFF text labels on boolean setting rows).
     */
    fun drawToggleSwitch(
        shapes: ShapeRenderer,
        rightX: Float,
        cy: Float,
        enabled: Boolean,
        activeColor: Color = GameUiPalette.ACCENT_PRIMARY,
    ) {
        val w = 48f
        val h = 26f
        val x = rightX - w
        val y = cy - h * 0.5f
        val trackColor = if (enabled) activeColor else GameUiPalette.TOGGLE_OFF_TRACK
        GameUiPrimitives.drawRoundedRectFilled(shapes, x, y, w, h, h * 0.5f, trackColor)

        val thumbR = 9.5f
        val thumbCx = if (enabled) x + w - h * 0.5f else x + h * 0.5f
        shapes.color = if (enabled) GameUiPalette.BG_CANVAS else GameUiPalette.TEXT_PRIMARY
        shapes.circle(thumbCx, cy, thumbR, 18)
    }

    /**
     * Directional cardinal chevrons on the analog stick ring.
     */
    fun drawStickCardinalArrows(shapes: ShapeRenderer, cx: Float, cy: Float, radius: Float, color: Color) {
        shapes.color = color
        val tip = radius - 7f
        val base = radius - 14f
        val hw = 4.6f
        // Up
        shapes.triangle(cx - hw, cy + base, cx + hw, cy + base, cx, cy + tip)
        // Down
        shapes.triangle(cx - hw, cy - base, cx + hw, cy - base, cx, cy - tip)
        // Right
        shapes.triangle(cx + base, cy - hw, cx + base, cy + hw, cx + tip, cy)
        // Left
        shapes.triangle(cx - base, cy - hw, cx - base, cy + hw, cx - tip, cy)
    }

    private fun drawArcStroke(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        rIn: Float,
        rOut: Float,
        startDeg: Float,
        endDeg: Float,
        segments: Int,
    ) {
        val step = (endDeg - startDeg) / segments
        var prevRad = startDeg * DEG_TO_RAD
        var prevCos = cos(prevRad)
        var prevSin = sin(prevRad)
        for (i in 1..segments) {
            val nextRad = (startDeg + step * i) * DEG_TO_RAD
            val nextCos = cos(nextRad)
            val nextSin = sin(nextRad)
            drawQuad(
                shapes,
                cx + prevCos * rIn, cy + prevSin * rIn,
                cx + prevCos * rOut, cy + prevSin * rOut,
                cx + nextCos * rOut, cy + nextSin * rOut,
                cx + nextCos * rIn, cy + nextSin * rIn,
            )
            prevCos = nextCos
            prevSin = nextSin
        }
    }

    private fun drawClockwiseArrowhead(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        rMid: Float,
        angleDeg: Float,
        tipLen: Float,
        backLen: Float,
        barbHalfW: Float,
    ) {
        val rad = angleDeg * DEG_TO_RAD
        val ux = cos(rad)
        val uy = sin(rad)
        // Clockwise tangent at angle theta is (sin(theta), -cos(theta))
        val tx = uy
        val ty = -ux
        val ax = cx + ux * rMid
        val ay = cy + uy * rMid
        shapes.triangle(
            ax + tx * tipLen, ay + ty * tipLen,
            ax - tx * backLen + ux * barbHalfW, ay - ty * backLen + uy * barbHalfW,
            ax - tx * backLen - ux * barbHalfW, ay - ty * backLen - uy * barbHalfW,
        )
    }

    private fun drawThickLine(shapes: ShapeRenderer, x1: Float, y1: Float, x2: Float, y2: Float, thickness: Float) {
        val dx = x2 - x1
        val dy = y2 - y1
        val len = sqrt(dx * dx + dy * dy)
        if (len < 1e-4f) return
        val nx = -dy / len * (thickness * 0.5f)
        val ny = dx / len * (thickness * 0.5f)
        drawQuad(
            shapes,
            x1 - nx, y1 - ny,
            x1 + nx, y1 + ny,
            x2 + nx, y2 + ny,
            x2 - nx, y2 - ny,
        )
    }

    private fun drawQuad(
        shapes: ShapeRenderer,
        x1: Float, y1: Float,
        x2: Float, y2: Float,
        x3: Float, y3: Float,
        x4: Float, y4: Float,
    ) {
        shapes.triangle(x1, y1, x2, y2, x3, y3)
        shapes.triangle(x1, y1, x3, y3, x4, y4)
    }
}
