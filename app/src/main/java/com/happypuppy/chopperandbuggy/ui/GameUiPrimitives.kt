package com.happypuppy.chopperandbuggy.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.chopperandbuggy.sim.UiControlSpecs

/**
 * HappyPuppyApps Option A dark-first UI primitives for libGDX (Y-up world coords).
 * Handles OpenGL alpha-blend restoration after SpriteBatch passes and provides
 * consistent HUD bars, modal cards, and >= 48dp (64u) touch-target buttons.
 */
object GameUiPalette {
    val BG_CANVAS: Color = Color.valueOf("0B1020")
    val SURFACE_HUD: Color = Color(0.067f, 0.094f, 0.173f, 0.95f)
    val SURFACE_CARD: Color = Color.valueOf("11182C")
    val SURFACE_ELEVATED: Color = Color.valueOf("18223D")
    val SURFACE_ELEVATED_PRESSED: Color = Color.valueOf("24345C")
    val BORDER_SUBTLE: Color = Color.valueOf("2B3A5C")
    val TOGGLE_OFF_TRACK: Color = Color.valueOf("64748B")
    val SCRIM_MODAL: Color = Color(0.027f, 0.043f, 0.086f, 0.72f)

    val TEXT_PRIMARY: Color = Color.valueOf("F8FAFC")
    val TEXT_SECONDARY: Color = Color.valueOf("94A3B8")

    val ACCENT_PRIMARY: Color = Color.valueOf("22D3EE")
    val ACCENT_PRIMARY_PRESSED: Color = Color.valueOf("67E8F9")
    val ACCENT_WARN: Color = Color.valueOf("F59E0B")
    val ACCENT_DANGER: Color = Color.valueOf("FB7185")
    val ACCENT_SUCCESS: Color = Color.valueOf("34D399")
    val ACCENT_SUCCESS_PRESSED: Color = Color.valueOf("6EE7B7")
}

data class HitRect(
    var x: Float = 0f,
    var y: Float = 0f,
    var w: Float = 0f,
    var h: Float = 0f,
) {
    fun set(nx: Float, ny: Float, nw: Float, nh: Float): HitRect {
        x = nx
        y = ny
        w = nw
        h = nh
        return this
    }

    fun contains(px: Float, py: Float): Boolean =
        px >= x && px <= x + w && py >= y && py <= y + h

    fun containsPadded(px: Float, py: Float, minSize: Float = UiControlSpecs.MIN_TOUCH_TARGET): Boolean {
        val padX = ((minSize - w) * 0.5f).coerceAtLeast(0f)
        val padY = ((minSize - h) * 0.5f).coerceAtLeast(0f)
        return px >= x - padX && px <= x + w + padX && py >= y - padY && py <= y + h + padY
    }
}

object GameUiPrimitives {
    /**
     * Always call before ShapeRenderer passes that use translucent colors,
     * because SpriteBatch.end() disables GL_BLEND.
     */
    fun enableAlphaBlend() {
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
    }

    fun drawRoundedRectFilled(
        shapes: ShapeRenderer,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        radius: Float,
        color: Color,
    ) {
        val r = radius.coerceAtMost(minOf(w, h) * 0.5f)
        shapes.color = color
        shapes.rect(x + r, y, w - 2f * r, h)
        shapes.rect(x, y + r, r, h - 2f * r)
        shapes.rect(x + w - r, y + r, r, h - 2f * r)
        shapes.circle(x + r, y + r, r, 14)
        shapes.circle(x + w - r, y + r, r, 14)
        shapes.circle(x + r, y + h - r, r, 14)
        shapes.circle(x + w - r, y + h - r, r, 14)
    }

    fun drawModalBackdropAndCard(
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        card: HitRect,
        accentBorder: Color = GameUiPalette.ACCENT_PRIMARY,
    ) {
        enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SCRIM_MODAL
        shapes.rect(leftX, bottomY, worldW, worldH)
        drawRoundedRectFilled(shapes, card.x - 2f, card.y - 2f, card.w + 4f, card.h + 4f, 18f, accentBorder)
        drawRoundedRectFilled(shapes, card.x, card.y, card.w, card.h, 16f, GameUiPalette.SURFACE_CARD)
        shapes.end()
    }

    fun drawButtonFilled(
        shapes: ShapeRenderer,
        rect: HitRect,
        bg: Color,
        radius: Float = 12f,
    ) {
        drawRoundedRectFilled(shapes, rect.x, rect.y, rect.w, rect.h, radius, bg)
    }

    fun drawButtonFramed(
        shapes: ShapeRenderer,
        rect: HitRect,
        bg: Color,
        borderColor: Color = GameUiPalette.BORDER_SUBTLE,
        radius: Float = 12f,
        pressed: Boolean = false,
    ): Color {
        val fill = when {
            !pressed -> bg
            bg === GameUiPalette.ACCENT_PRIMARY -> GameUiPalette.ACCENT_PRIMARY_PRESSED
            bg === GameUiPalette.ACCENT_SUCCESS -> GameUiPalette.ACCENT_SUCCESS_PRESSED
            else -> GameUiPalette.SURFACE_ELEVATED_PRESSED
        }
        val frame = if (pressed) GameUiPalette.TEXT_PRIMARY else borderColor
        drawRoundedRectFilled(shapes, rect.x - 1.5f, rect.y - 1.5f, rect.w + 3f, rect.h + 3f, radius + 1.5f, frame)
        drawRoundedRectFilled(shapes, rect.x, rect.y, rect.w, rect.h, radius, fill)
        return fill
    }

    fun drawCenteredText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: String,
        centerX: Float,
        centerY: Float,
        scale: Float = 1f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
    ) {
        font.data.setScale(scale)
        font.color = color
        layout.setText(font, text)
        font.draw(batch, layout, centerX - layout.width * 0.5f, centerY + layout.height * 0.5f)
    }

    fun drawLeftText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: String,
        x: Float,
        centerY: Float,
        scale: Float = 1f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
    ) {
        font.data.setScale(scale)
        font.color = color
        layout.setText(font, text)
        font.draw(batch, layout, x, centerY + layout.height * 0.5f)
    }

    fun drawRightText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: String,
        rightX: Float,
        centerY: Float,
        scale: Float = 1f,
        color: Color = GameUiPalette.TEXT_PRIMARY,
    ) {
        font.data.setScale(scale)
        font.color = color
        layout.setText(font, text)
        font.draw(batch, layout, rightX - layout.width, centerY + layout.height * 0.5f)
    }
}
