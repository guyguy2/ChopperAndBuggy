package com.happypuppy.chopperandbuggy.input

import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.happypuppy.chopperandbuggy.sim.GamePhase
import com.happypuppy.chopperandbuggy.sim.InputFrame
import com.happypuppy.chopperandbuggy.sim.UiControlSpecs
import com.happypuppy.chopperandbuggy.sim.VehicleType
import com.happypuppy.chopperandbuggy.ui.GameUiPalette
import com.happypuppy.chopperandbuggy.ui.GameUiPrimitives
import com.happypuppy.chopperandbuggy.ui.HitRect
import com.happypuppy.chopperandbuggy.ui.UiIcons
import kotlin.math.sqrt

/**
 * Multi-touch pointer-isolated virtual analog stick + icon-based FIRE/AUTO and
 * contextual JUMP/FOCUS action buttons, hardware keyboard support, and strict modal
 * press/tap handling.
 */
class CombatInputController(
    private val viewport: ExtendViewport,
) : InputAdapter() {
    private val scratchVec = Vector2()
    private val scratchColor = Color()
    private val scratchIconAccent = Color()
    private val scratchInputFrame = InputFrame()

    // Strict pointer isolation
    private var stickPointerId = -1
    private var firePointerId = -1
    private var secondaryPointerId = -1
    private var pausePointerId = -1
    private var modalPointerId = -1

    private var stickVecX = 0f
    private var stickVecY = 0f
    private var fireTouchHeld = false
    private var secondaryTouchHeld = false
    private var secondaryJustPressedQueued = false

    // Press-state visual feedback for HUD pause and modal controls
    var pauseTouchHeld: Boolean = false
        private set
    var modalPressActive: Boolean = false
        private set
    var modalPressX: Float = 0f
        private set
    var modalPressY: Float = 0f
        private set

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
    private val stickMaxRadius = UiControlSpecs.TOUCH_STICK_RADIUS
    private val stickDeadzone = 0.12f

    private var fireCenterX = 858f
    private var fireCenterY = 114f
    private val fireRadius = UiControlSpecs.TOUCH_FIRE_RADIUS

    private var secCenterX = 752f
    private var secCenterY = 98f
    private val secRadius = UiControlSpecs.TOUCH_SECONDARY_RADIUS

    val pauseButtonRect = HitRect()

    // Callbacks wired by game coordinator
    var isGameplayControlsActive: () -> Boolean = { false }
    var isSplashActive: () -> Boolean = { false }
    var onModalTap: (Float, Float) -> Unit = { _, _ -> }
    var onPauseRequested: () -> Unit = {}
    var onBackRequested: () -> Unit = {}

    fun updateLayout(leftX: Float, rightX: Float, bottomY: Float, topY: Float) {
        stickCenterX = leftX + 122f
        stickCenterY = bottomY + 118f
        fireCenterX = rightX - UiControlSpecs.TOUCH_FIRE_RIGHT_OFFSET
        fireCenterY = bottomY + UiControlSpecs.TOUCH_FIRE_BOTTOM_OFFSET
        secCenterX = rightX - UiControlSpecs.TOUCH_SEC_RIGHT_OFFSET
        secCenterY = bottomY + UiControlSpecs.TOUCH_SEC_BOTTOM_OFFSET
        pauseButtonRect.set(
            UiControlSpecs.pauseButtonX(rightX),
            UiControlSpecs.pauseButtonY(topY),
            UiControlSpecs.HUD_PAUSE_W,
            UiControlSpecs.HUD_PAUSE_H,
        )
    }

    fun resetActiveTouches() {
        stickPointerId = -1
        firePointerId = -1
        secondaryPointerId = -1
        pausePointerId = -1
        modalPointerId = -1
        stickVecX = 0f
        stickVecY = 0f
        fireTouchHeld = false
        secondaryTouchHeld = false
        secondaryJustPressedQueued = false
        pauseTouchHeld = false
        modalPressActive = false
    }

    fun resetKeyboardState() {
        keyLeft = false
        keyRight = false
        keyUp = false
        keyDown = false
        keyFire = false
        keySecondary = false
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

        return scratchInputFrame.set(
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
            if (isSplashActive()) {
                onModalTap(wx, wy)
            } else {
                modalPointerId = pointer
                modalPressActive = true
                modalPressX = wx
                modalPressY = wy
            }
            return true
        }

        if (pauseButtonRect.containsPadded(wx, wy)) {
            pausePointerId = pointer
            pauseTouchHeld = true
            return true
        }

        // Check right action buttons first (FIRE, then JUMP/FOCUS) with non-overlapping padded hit circles
        val fireHitR = fireRadius + UiControlSpecs.TOUCH_ACTION_HIT_PAD
        if (distSq(wx, wy, fireCenterX, fireCenterY) <= fireHitR * fireHitR) {
            firePointerId = pointer
            fireTouchHeld = true
            return true
        }
        val secHitR = secRadius + UiControlSpecs.TOUCH_ACTION_HIT_PAD
        if (distSq(wx, wy, secCenterX, secCenterY) <= secHitR * secHitR) {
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
        unproject(screenX, screenY)
        val wx = scratchVec.x
        val wy = scratchVec.y

        if (pointer == modalPointerId && modalPressActive) {
            modalPressX = wx
            modalPressY = wy
            return true
        }
        if (pointer == pausePointerId) {
            pauseTouchHeld = pauseButtonRect.containsPadded(wx, wy)
            return true
        }
        if (!isGameplayControlsActive()) return true
        if (pointer == stickPointerId) {
            updateStickFromWorld(wx, wy)
        }
        return true
    }

    override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        unproject(screenX, screenY)
        val wx = scratchVec.x
        val wy = scratchVec.y

        if (pointer == modalPointerId) {
            modalPointerId = -1
            val wasActive = modalPressActive
            modalPressActive = false
            if (wasActive && !isGameplayControlsActive()) {
                onModalTap(wx, wy)
            }
            return true
        }
        if (pointer == pausePointerId) {
            pausePointerId = -1
            val trigger = pauseTouchHeld && pauseButtonRect.containsPadded(wx, wy)
            pauseTouchHeld = false
            if (trigger && isGameplayControlsActive()) {
                onPauseRequested()
            }
            return true
        }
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
        phase: GamePhase,
        vehicle: VehicleType,
        autoFire: Boolean,
        focusActive: Boolean = false,
    ) {
        if (phase != GamePhase.PLAYING) return

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Left Analog Stick Base + Directional Arrows + Knob
        scratchColor.set(GameUiPalette.SURFACE_CARD.r, GameUiPalette.SURFACE_CARD.g, GameUiPalette.SURFACE_CARD.b, 0.62f)
        shapes.color = scratchColor
        shapes.circle(stickCenterX, stickCenterY, stickMaxRadius, 28)

        scratchColor.set(
            GameUiPalette.ACCENT_PRIMARY.r,
            GameUiPalette.ACCENT_PRIMARY.g,
            GameUiPalette.ACCENT_PRIMARY.b,
            if (stickPointerId != -1) 0.34f else 0.22f,
        )
        shapes.color = scratchColor
        shapes.circle(stickCenterX, stickCenterY, stickMaxRadius - 3f, 24)

        scratchColor.set(
            GameUiPalette.TEXT_PRIMARY.r,
            GameUiPalette.TEXT_PRIMARY.g,
            GameUiPalette.TEXT_PRIMARY.b,
            if (stickPointerId != -1) 0.55f else 0.32f,
        )
        UiIcons.drawStickCardinalArrows(shapes, stickCenterX, stickCenterY, stickMaxRadius, scratchColor)

        val knobX = stickCenterX + stickVecX * (stickMaxRadius * 0.72f)
        val knobY = stickCenterY + stickVecY * (stickMaxRadius * 0.72f)
        scratchColor.set(
            GameUiPalette.ACCENT_PRIMARY.r,
            GameUiPalette.ACCENT_PRIMARY.g,
            GameUiPalette.ACCENT_PRIMARY.b,
            if (stickPointerId != -1) 0.92f else 0.68f,
        )
        shapes.color = scratchColor
        shapes.circle(knobX, knobY, 24f, 20)

        // Secondary Contextual Button (JUMP for Buggy, FOCUS toggle for Helicopter)
        val secAccent = if (vehicle == VehicleType.BUGGY) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.ACCENT_PRIMARY
        val secPressed = secondaryTouchHeld || keySecondary
        val secActive = vehicle == VehicleType.HELICOPTER && focusActive
        if (secActive) {
            scratchColor.set(secAccent.r, secAccent.g, secAccent.b, 0.42f)
            shapes.color = scratchColor
            shapes.circle(secCenterX, secCenterY, secRadius + 5.5f, 26)
        }
        // Outer accent rim ring
        scratchColor.set(
            secAccent.r,
            secAccent.g,
            secAccent.b,
            if (secPressed || secActive) 0.98f else 0.68f,
        )
        shapes.color = scratchColor
        shapes.circle(secCenterX, secCenterY, secRadius + if (secPressed) 3.0f else 1.5f, 26)
        // Dark translucent disc backing for high-contrast vector icon readability
        scratchColor.set(
            GameUiPalette.SURFACE_HUD.r,
            GameUiPalette.SURFACE_HUD.g,
            GameUiPalette.SURFACE_HUD.b,
            if (secPressed) 0.78f else 0.68f,
        )
        shapes.color = scratchColor
        shapes.circle(secCenterX, secCenterY, secRadius - 1.5f, 24)
        // Accent tint fill
        scratchColor.set(
            secAccent.r,
            secAccent.g,
            secAccent.b,
            when {
                secPressed -> 0.48f
                secActive -> 0.36f
                else -> 0.20f
            },
        )
        shapes.color = scratchColor
        shapes.circle(secCenterX, secCenterY, secRadius - 1.5f, 24)

        val secIconScale = when {
            secPressed -> 1.08f
            secActive -> 1.04f
            else -> 1.0f
        }
        scratchIconAccent.set(secAccent.r, secAccent.g, secAccent.b, 0.95f)
        if (vehicle == VehicleType.BUGGY) {
            UiIcons.drawJumpActionIcon(shapes, secCenterX, secCenterY, GameUiPalette.TEXT_PRIMARY, scratchIconAccent, secIconScale)
        } else {
            UiIcons.drawFocusActionIcon(shapes, secCenterX, secCenterY, GameUiPalette.TEXT_PRIMARY, scratchIconAccent, secIconScale)
        }

        // Primary FIRE / AUTO-FIRE Button
        val firePressed = fireTouchHeld || keyFire
        if (autoFire) {
            scratchColor.set(GameUiPalette.ACCENT_WARN.r, GameUiPalette.ACCENT_WARN.g, GameUiPalette.ACCENT_WARN.b, 0.42f)
            shapes.color = scratchColor
            shapes.circle(fireCenterX, fireCenterY, fireRadius + 6.5f, 28)
        }
        // Crisp amber rim ring
        scratchColor.set(GameUiPalette.ACCENT_WARN.r, GameUiPalette.ACCENT_WARN.g, GameUiPalette.ACCENT_WARN.b, if (firePressed || autoFire) 0.98f else 0.76f)
        shapes.color = scratchColor
        shapes.circle(fireCenterX, fireCenterY, fireRadius + if (firePressed) 2.5f else 1.5f, 28)
        // Dark backing + warm amber fill
        scratchColor.set(GameUiPalette.SURFACE_HUD.r, GameUiPalette.SURFACE_HUD.g, GameUiPalette.SURFACE_HUD.b, 0.72f)
        shapes.color = scratchColor
        shapes.circle(fireCenterX, fireCenterY, fireRadius - 2.0f, 26)
        scratchColor.set(
            GameUiPalette.ACCENT_WARN.r,
            GameUiPalette.ACCENT_WARN.g,
            GameUiPalette.ACCENT_WARN.b,
            when {
                firePressed -> 0.56f
                autoFire -> 0.34f
                else -> 0.22f
            },
        )
        shapes.color = scratchColor
        shapes.circle(fireCenterX, fireCenterY, fireRadius - 2.0f, 26)

        val fireIconScale = if (firePressed) 1.08f else 1.0f
        UiIcons.drawFireActionIcon(
            shapes = shapes,
            cx = fireCenterX,
            cy = fireCenterY,
            primaryColor = GameUiPalette.TEXT_PRIMARY,
            accentColor = GameUiPalette.ACCENT_WARN,
            autoFire = autoFire,
            scale = fireIconScale,
        )
        shapes.end()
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
