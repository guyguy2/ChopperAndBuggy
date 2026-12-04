package com.happypuppy.chopperandbuggy.input

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.happypuppy.chopperandbuggy.sim.GamePhase
import com.happypuppy.chopperandbuggy.sim.InputFrame
import com.happypuppy.chopperandbuggy.sim.VehicleType
import com.happypuppy.chopperandbuggy.ui.GameUiPalette
import com.happypuppy.chopperandbuggy.ui.GameUiPrimitives
import com.happypuppy.chopperandbuggy.ui.HitRect
import kotlin.math.sqrt

/**
 * Multi-touch pointer-isolated virtual analog stick + FIRE + contextual JUMP/FOCUS buttons,
 * plus hardware keyboard support and strict modal input consumption.
 */
class CombatInputController(
    private val viewport: ExtendViewport,
) : InputAdapter() {
    private val scratchVec = Vector2()
    private val scratchLayout = GlyphLayout()
    private val scratchColor = Color()

    // Strict pointer isolation
    private var stickPointerId = -1
    private var firePointerId = -1
    private var secondaryPointerId = -1

    private var stickVecX = 0f
    private var stickVecY = 0f
    private var fireTouchHeld = false
    private var secondaryTouchHeld = false
    private var secondaryJustPressedQueued = false

    // Keyboard state
    private var keyLeft = false
    private var keyRight = false
    private var keyUp = false
    private var keyDown = false
    private var keyFire = false
    private var keySecondary = false

    // Dynamic viewport-safe anchor geometry (updated each frame before input/render)
    private var stickCenterX = 122f
    private var stickCenterY = 122f
    private val stickMaxRadius = 62f
    private val stickDeadzone = 0.12f

    private var fireCenterX = 858f
    private var fireCenterY = 114f
    private val fireRadius = 46f

    private var secCenterX = 752f
    private var secCenterY = 98f
    private val secRadius = 38f

    val pauseButtonRect = HitRect()

    // Callbacks wired by game coordinator
    var isGameplayControlsActive: () -> Boolean = { false }
    var onModalTap: (Float, Float) -> Unit = { _, _ -> }
    var onPauseRequested: () -> Unit = {}
    var onBackRequested: () -> Unit = {}

    fun updateLayout(leftX: Float, rightX: Float, bottomY: Float, topY: Float) {
        stickCenterX = leftX + 122f
        stickCenterY = bottomY + 118f
        fireCenterX = rightX - 96f
        fireCenterY = bottomY + 112f
        secCenterX = rightX - 202f
        secCenterY = bottomY + 94f
        pauseButtonRect.set(rightX - 104f, topY - 50f, 92f, 48f)
    }

    fun resetActiveTouches() {
        stickPointerId = -1
        firePointerId = -1
        secondaryPointerId = -1
        stickVecX = 0f
        stickVecY = 0f
        fireTouchHeld = false
        secondaryTouchHeld = false
        secondaryJustPressedQueued = false
    }

    fun sampleInput(autoFire: Boolean): InputFrame {
        var mx = stickVecX
        var my = stickVecY
        if (keyLeft) mx -= 1f
        if (keyRight) mx += 1f
        if (keyDown) my -= 1f
        if (keyUp) my += 1f
        val mag = sqrt(mx * mx + my * my)
        if (mag > 1f) {
            mx /= mag
            my /= mag
        }

        val fire = fireTouchHeld || keyFire || autoFire
        val sec = secondaryTouchHeld || keySecondary
        val secPressed = secondaryJustPressedQueued
        secondaryJustPressedQueued = false

        return InputFrame(
            moveX = mx.coerceIn(-1f, 1f),
            moveY = my.coerceIn(-1f, 1f),
            fireHeld = fire,
            secondaryHeld = sec,
            secondaryJustPressed = secPressed,
        )
    }

    override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        unproject(screenX, screenY)
        val wx = scratchVec.x
        val wy = scratchVec.y

        if (!isGameplayControlsActive()) {
            resetActiveTouches()
            onModalTap(wx, wy)
            return true
        }

        if (pauseButtonRect.contains(wx, wy)) {
            onPauseRequested()
            return true
        }

        // Check right action buttons first (FIRE, then JUMP/FOCUS)
        if (distSq(wx, wy, fireCenterX, fireCenterY) <= (fireRadius + 16f) * (fireRadius + 16f)) {
            firePointerId = pointer
            fireTouchHeld = true
            return true
        }
        if (distSq(wx, wy, secCenterX, secCenterY) <= (secRadius + 16f) * (secRadius + 16f)) {
            if (!secondaryTouchHeld) {
                secondaryJustPressedQueued = true
            }
            secondaryPointerId = pointer
            secondaryTouchHeld = true
            return true
        }

        // Left half of playfield binds to virtual analog stick
        val midX = (stickCenterX + secCenterX) * 0.5f
        if (wx <= midX && stickPointerId == -1) {
            stickPointerId = pointer
            updateStickFromWorld(wx, wy)
            return true
        }
        return true
    }

    override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
        if (!isGameplayControlsActive()) return true
        unproject(screenX, screenY)
        if (pointer == stickPointerId) {
            updateStickFromWorld(scratchVec.x, scratchVec.y)
        }
        return true
    }

    override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        if (pointer == stickPointerId) {
            stickPointerId = -1
            stickVecX = 0f
            stickVecY = 0f
        }
        if (pointer == firePointerId) {
            firePointerId = -1
            fireTouchHeld = false
        }
        if (pointer == secondaryPointerId) {
            secondaryPointerId = -1
            secondaryTouchHeld = false
        }
        return true
    }

    override fun keyDown(keycode: Int): Boolean {
        when (keycode) {
            Input.Keys.LEFT, Input.Keys.A -> keyLeft = true
            Input.Keys.RIGHT, Input.Keys.D -> keyRight = true
            Input.Keys.UP, Input.Keys.W -> keyUp = true
            Input.Keys.DOWN, Input.Keys.S -> keyDown = true
            Input.Keys.SPACE, Input.Keys.Z -> keyFire = true
            Input.Keys.X, Input.Keys.SHIFT_LEFT, Input.Keys.SHIFT_RIGHT -> {
                if (!keySecondary) secondaryJustPressedQueued = true
                keySecondary = true
            }
            Input.Keys.P, Input.Keys.ESCAPE -> onPauseRequested()
            Input.Keys.BACK -> onBackRequested()
        }
        return true
    }

    override fun keyUp(keycode: Int): Boolean {
        when (keycode) {
            Input.Keys.LEFT, Input.Keys.A -> keyLeft = false
            Input.Keys.RIGHT, Input.Keys.D -> keyRight = false
            Input.Keys.UP, Input.Keys.W -> keyUp = false
            Input.Keys.DOWN, Input.Keys.S -> keyDown = false
            Input.Keys.SPACE, Input.Keys.Z -> keyFire = false
            Input.Keys.X, Input.Keys.SHIFT_LEFT, Input.Keys.SHIFT_RIGHT -> keySecondary = false
        }
        return true
    }

    fun renderControls(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        phase: GamePhase,
        vehicle: VehicleType,
        autoFire: Boolean,
    ) {
        if (phase != GamePhase.PLAYING) return

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Left Analog Stick Base + Knob
        scratchColor.set(0.08f, 0.12f, 0.22f, 0.56f)
        shapes.color = scratchColor
        shapes.circle(stickCenterX, stickCenterY, stickMaxRadius, 28)

        scratchColor.set(0.13f, 0.83f, 0.93f, 0.22f)
        shapes.color = scratchColor
        shapes.circle(stickCenterX, stickCenterY, stickMaxRadius - 3f, 24)

        val knobX = stickCenterX + stickVecX * (stickMaxRadius * 0.72f)
        val knobY = stickCenterY + stickVecY * (stickMaxRadius * 0.72f)
        scratchColor.set(0.13f, 0.83f, 0.93f, if (stickPointerId != -1) 0.85f else 0.60f)
        shapes.color = scratchColor
        shapes.circle(knobX, knobY, 24f, 20)

        // Secondary Contextual Button (JUMP for Buggy, FOCUS for Helicopter)
        val secAccent = if (vehicle == VehicleType.BUGGY) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.ACCENT_PRIMARY
        scratchColor.set(secAccent.r, secAccent.g, secAccent.b, if (secondaryTouchHeld) 0.55f else 0.28f)
        shapes.color = scratchColor
        shapes.circle(secCenterX, secCenterY, secRadius, 24)

        // Primary FIRE Button (with Auto-Fire glow ring)
        if (autoFire) {
            scratchColor.set(GameUiPalette.ACCENT_WARN.r, GameUiPalette.ACCENT_WARN.g, GameUiPalette.ACCENT_WARN.b, 0.45f)
            shapes.color = scratchColor
            shapes.circle(fireCenterX, fireCenterY, fireRadius + 5f, 26)
        }
        scratchColor.set(GameUiPalette.ACCENT_WARN.r, GameUiPalette.ACCENT_WARN.g, GameUiPalette.ACCENT_WARN.b, if (fireTouchHeld) 0.62f else 0.32f)
        shapes.color = scratchColor
        shapes.circle(fireCenterX, fireCenterY, fireRadius, 24)
        shapes.end()

        batch.begin()
        val secLabel = if (vehicle == VehicleType.BUGGY) "JUMP" else "FOCUS"
        GameUiPrimitives.drawCenteredText(
            batch = batch,
            font = font,
            layout = scratchLayout,
            text = secLabel,
            centerX = secCenterX,
            centerY = secCenterY,
            scale = 0.44f,
            color = GameUiPalette.TEXT_PRIMARY,
        )
        GameUiPrimitives.drawCenteredText(
            batch = batch,
            font = font,
            layout = scratchLayout,
            text = if (autoFire) "AUTO" else "FIRE",
            centerX = fireCenterX,
            centerY = fireCenterY,
            scale = 0.50f,
            color = GameUiPalette.TEXT_PRIMARY,
        )
        font.data.setScale(1f)
        batch.end()
    }

    private fun updateStickFromWorld(wx: Float, wy: Float) {
        val dx = wx - stickCenterX
        val dy = wy - stickCenterY
        val dist = sqrt(dx * dx + dy * dy)
        val norm = (dist / stickMaxRadius).coerceIn(0f, 1f)
        if (norm < stickDeadzone || dist < 1e-4f) {
            stickVecX = 0f
            stickVecY = 0f
        } else {
            val scaled = (norm - stickDeadzone) / (1f - stickDeadzone)
            stickVecX = (dx / dist) * scaled
            stickVecY = (dy / dist) * scaled
        }
    }

    private fun unproject(screenX: Int, screenY: Int) {
        scratchVec.set(screenX.toFloat(), screenY.toFloat())
        viewport.unproject(scratchVec)
    }

    private fun distSq(ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = ax - bx
        val dy = ay - by
        return dx * dx + dy * dy
    }
}
