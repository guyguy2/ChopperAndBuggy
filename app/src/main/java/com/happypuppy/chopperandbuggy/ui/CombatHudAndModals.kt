package com.happypuppy.chopperandbuggy.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.chopperandbuggy.render.CombatSprites
import com.happypuppy.chopperandbuggy.sim.CombatConstants
import com.happypuppy.chopperandbuggy.sim.GamePhase
import com.happypuppy.chopperandbuggy.sim.GameSettings
import com.happypuppy.chopperandbuggy.sim.HighScoreTable
import com.happypuppy.chopperandbuggy.sim.HudSnapshot
import com.happypuppy.chopperandbuggy.sim.MusicMode
import com.happypuppy.chopperandbuggy.sim.PlayMode
import com.happypuppy.chopperandbuggy.sim.VehicleType

data class AppBuildInfo(
    val versionName: String,
    val versionCode: Long,
    val systemReducedMotion: Boolean = false,
    val systemReducedMotionProvider: () -> Boolean = { systemReducedMotion },
)

enum class SubModal {
    NONE,
    HOW_TO_PLAY,
    SETTINGS,
    CONFIRM_RESET,
    ABOUT,
}

/**
 * HappyPuppyApps Option A Dark-First HUD, Intro Splash, Title Vehicle Select,
 * Pause, Stage Clear, Game Over, How To Play, Settings, Confirm Reset, and About views.
 * Pre-allocates all HitRects and scratch objects for zero-GC rendering.
 */
class CombatHudAndModals(
    private val sprites: CombatSprites,
    private val buildInfo: AppBuildInfo,
) {
    private val layout = GlyphLayout()
    private val scratchColor = Color()
    private val cardRect = HitRect()

    // Title controls
    private val heliCardRect = HitRect()
    private val buggyCardRect = HitRect()
    private val modeToggleRect = HitRect()
    private val launchBtnRect = HitRect()
    private val howToBtnRect = HitRect()
    private val settingsBtnRect = HitRect()

    // Pause / Stage Clear / Game Over buttons
    private val primaryBtnRect = HitRect()
    private val secondaryBtnRect = HitRect()
    private val tertiaryBtnRect = HitRect()

    // Settings rows (>= 48 u touch targets)
    private val sfxRowRect = HitRect()
    private val musicRowRect = HitRect()
    private val hapticsRowRect = HitRect()
    private val autoFireRowRect = HitRect()
    private val defaultModeRowRect = HitRect()
    private val reducedMotionRowRect = HitRect()
    private val resetScoresBtnRect = HitRect()
    private val aboutBtnRect = HitRect()
    private val aboutRateBtnRect = HitRect()
    private val closeSubModalBtnRect = HitRect()

    // Confirm Reset buttons (Cancel safe default on right/primary)
    private val confirmResetYesRect = HitRect()
    private val confirmResetCancelRect = HitRect()

    var subModal: SubModal = SubModal.NONE
    var selectedVehicle: VehicleType = VehicleType.HELICOPTER
    var selectedMode: PlayMode = PlayMode.SOLO

    fun hasOverlay(phase: GamePhase, splashActive: Boolean): Boolean =
        splashActive || subModal != SubModal.NONE || phase != GamePhase.PLAYING

    fun render(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        hud: HudSnapshot,
        settings: GameSettings,
        highScores: HighScoreTable,
        splash: StartupSplashController,
        pauseBtnRect: HitRect,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
    ) {
        val centerX = leftX + worldW * 0.5f
        val topY = bottomY + worldH

        // 1. Gameplay Top HUD Bar (shown during PLAYING / PAUSED / STAGE_CLEAR / GAME_OVER)
        if (hud.phase != GamePhase.INTRO && hud.phase != GamePhase.READY) {
            renderTopHud(batch, shapes, hud, pauseBtnRect, leftX, topY, worldW)
        }

        // 2. Active modal overlays (or SubModal over READY / PAUSED)
        if (!splash.isActive || splash.isRevealingUnderlying) {
            when {
                subModal == SubModal.HOW_TO_PLAY -> renderHowToPlayModal(batch, shapes, leftX, bottomY, worldW, worldH, centerX)
                subModal == SubModal.SETTINGS -> renderSettingsModal(batch, shapes, settings, leftX, bottomY, worldW, worldH, centerX)
                subModal == SubModal.CONFIRM_RESET -> renderConfirmResetModal(batch, shapes, leftX, bottomY, worldW, worldH, centerX)
                subModal == SubModal.ABOUT -> renderAboutModal(batch, shapes, leftX, bottomY, worldW, worldH, centerX)
                hud.phase == GamePhase.READY -> renderTitleLaunchModal(batch, shapes, highScores, leftX, bottomY, worldW, worldH, centerX)
                hud.phase == GamePhase.PAUSED -> renderPauseModal(batch, shapes, hud, leftX, bottomY, worldW, worldH, centerX)
                hud.phase == GamePhase.STAGE_CLEAR -> renderStageClearModal(batch, shapes, hud, leftX, bottomY, worldW, worldH, centerX)
                hud.phase == GamePhase.GAME_OVER -> renderGameOverModal(batch, shapes, hud, leftX, bottomY, worldW, worldH, centerX)
            }
        }

        // 3. Startup Happy Puppy Intro Splash on top
        if (splash.isActive) {
            renderIntroSplash(batch, shapes, splash, leftX, bottomY, worldW, worldH, centerX)
        }
    }

    private fun renderTopHud(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        hud: HudSnapshot,
        pauseBtnRect: HitRect,
        leftX: Float,
        topY: Float,
        worldW: Float,
    ) {
        val hudY = CombatConstants.HUD_TOP_Y
        val hudH = topY - hudY

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SURFACE_HUD
        shapes.rect(leftX, hudY, worldW, hudH)
        shapes.color = GameUiPalette.BORDER_SUBTLE
        shapes.rect(leftX, hudY, worldW, 2f)

        // Weapon tier chip
        val wepX = leftX + 345f
        GameUiPrimitives.drawRoundedRectFilled(shapes, wepX, hudY + 12f, 56f, 28f, 8f, GameUiPalette.SURFACE_ELEVATED)

        // Shield countdown bar when active
        if (hud.shieldTimer > 0f) {
            val ratio = (hud.shieldTimer / CombatConstants.SHIELD_DURATION_SEC).coerceIn(0f, 1f)
            GameUiPrimitives.drawRoundedRectFilled(shapes, wepX + 66f, hudY + 18f, 86f, 14f, 6f, GameUiPalette.SURFACE_ELEVATED)
            GameUiPrimitives.drawRoundedRectFilled(shapes, wepX + 68f, hudY + 20f, 82f * ratio, 10f, 5f, GameUiPalette.ACCENT_PRIMARY)
        }

        // Boss or Goose HP bar in center-right HUD
        if (hud.bossActive || hud.gooseActive) {
            val ratio = if (hud.bossActive) hud.bossHpRatio else hud.gooseHpRatio
            val barX = leftX + 510f
            GameUiPrimitives.drawRoundedRectFilled(shapes, barX, hudY + 14f, 140f, 14f, 6f, GameUiPalette.SURFACE_ELEVATED)
            GameUiPrimitives.drawRoundedRectFilled(shapes, barX + 2f, hudY + 16f, 136f * ratio, 10f, 5f, GameUiPalette.ACCENT_DANGER)
        }

        // Pause button (>= 48 u height)
        pauseBtnRect.set(leftX + worldW - 104f, hudY + 2f, 92f, 48f)
        GameUiPrimitives.drawButtonFilled(shapes, pauseBtnRect, GameUiPalette.SURFACE_ELEVATED, 10f)
        shapes.end()

        batch.begin()
        val font = sprites.uiFont
        val rowY = hudY + 28f
        GameUiPrimitives.drawLeftText(batch, font, layout, "SCR ${hud.score}", leftX + 16f, rowY, 0.50f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, "HI ${hud.highScore}", leftX + 142f, rowY, 0.46f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, "STG ${hud.stageNumber}", leftX + 262f, rowY, 0.48f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "W${hud.weaponLevel}", wepX + 28f, rowY, 0.48f, GameUiPalette.ACCENT_WARN)

        if (hud.gooseWarning) {
            GameUiPrimitives.drawLeftText(batch, font, layout, "GOOSE INCOMING!", leftX + 505f, rowY, 0.44f, GameUiPalette.ACCENT_WARN)
        } else if (hud.bossActive) {
            GameUiPrimitives.drawLeftText(batch, font, layout, hud.bossName, leftX + 510f, hudY + 39f, 0.34f, GameUiPalette.TEXT_PRIMARY)
        } else if (hud.gooseActive) {
            GameUiPrimitives.drawLeftText(batch, font, layout, "THE GOOSE", leftX + 510f, hudY + 39f, 0.34f, GameUiPalette.ACCENT_WARN)
        }

        // Lives icons
        val livesX = leftX + worldW - 220f
        GameUiPrimitives.drawLeftText(batch, font, layout, "x${hud.lives}", livesX + 34f, rowY, 0.48f, GameUiPalette.ACCENT_SUCCESS)
        val lifeTex = if (hud.vehicle == VehicleType.HELICOPTER) sprites.heli1 else sprites.buggy1
        batch.setColor(1f, 1f, 1f, 1f)
        batch.draw(lifeTex, livesX - 4f, hudY + 13f, 34f, 24f)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "PAUSE", pauseBtnRect.x + pauseBtnRect.w * 0.5f, pauseBtnRect.y + pauseBtnRect.h * 0.5f, 0.44f, GameUiPalette.TEXT_PRIMARY)
        font.data.setScale(1f)
        batch.end()
    }

    private fun renderIntroSplash(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        splash: StartupSplashController,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        centerX: Float,
    ) {
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        scratchColor.set(GameUiPalette.BG_CANVAS.r, GameUiPalette.BG_CANVAS.g, GameUiPalette.BG_CANVAS.b, splash.backdropAlpha)
        shapes.color = scratchColor
        shapes.rect(leftX, bottomY, worldW, worldH)

        val cAlpha = splash.contentAlpha
        if (cAlpha > 0.01f) {
            val barW = 260f
            val barX = centerX - barW * 0.5f
            val barY = bottomY + 96f
            scratchColor.set(GameUiPalette.SURFACE_ELEVATED.r, GameUiPalette.SURFACE_ELEVATED.g, GameUiPalette.SURFACE_ELEVATED.b, cAlpha)
            GameUiPrimitives.drawRoundedRectFilled(shapes, barX, barY, barW, 8f, 4f, scratchColor)
            scratchColor.set(GameUiPalette.ACCENT_PRIMARY.r, GameUiPalette.ACCENT_PRIMARY.g, GameUiPalette.ACCENT_PRIMARY.b, cAlpha)
            GameUiPrimitives.drawRoundedRectFilled(shapes, barX, barY, (barW * splash.progress).coerceAtLeast(8f), 8f, 4f, scratchColor)
        }
        shapes.end()

        if (cAlpha > 0.01f) {
            batch.begin()
            val scale = splash.contentScale
            val logoSize = 144f * scale
            batch.setColor(1f, 1f, 1f, cAlpha)
            batch.draw(sprites.happyPuppyLogo, centerX - logoSize * 0.5f, bottomY + worldH * 0.50f, logoSize, logoSize)

            val font = sprites.uiFont
            scratchColor.set(GameUiPalette.TEXT_SECONDARY.r, GameUiPalette.TEXT_SECONDARY.g, GameUiPalette.TEXT_SECONDARY.b, cAlpha)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "HAPPY PUPPY APPS PRESENTS", centerX, bottomY + worldH * 0.43f, 0.48f * scale, scratchColor)

            scratchColor.set(GameUiPalette.ACCENT_PRIMARY.r, GameUiPalette.ACCENT_PRIMARY.g, GameUiPalette.ACCENT_PRIMARY.b, cAlpha)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "CHOPPER & BUGGY", centerX, bottomY + worldH * 0.34f, 0.90f * scale, scratchColor)

            scratchColor.set(GameUiPalette.TEXT_SECONDARY.r, GameUiPalette.TEXT_SECONDARY.g, GameUiPalette.TEXT_SECONDARY.b, cAlpha * 0.85f)
            GameUiPrimitives.drawCenteredText(batch, font, layout, "TAP TO SKIP", centerX, bottomY + 56f, 0.42f, scratchColor)
            font.data.setScale(1f)
            batch.setColor(1f, 1f, 1f, 1f)
            batch.end()
        }
    }

    private fun renderTitleLaunchModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        highScores: HighScoreTable,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        centerX: Float,
    ) {
        val cardW = 760f
        val cardH = 448f
        cardRect.set(centerX - cardW * 0.5f, bottomY + (worldH - cardH) * 0.5f, cardW, cardH)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect)

        // Layout child hit areas
        val colW = 340f
        val cardTop = cardRect.y + cardRect.h
        heliCardRect.set(centerX - colW - 14f, cardTop - 252f, colW, 166f)
        buggyCardRect.set(centerX + 14f, cardTop - 252f, colW, 166f)
        modeToggleRect.set(centerX - 185f, cardTop - 314f, 370f, 48f)
        launchBtnRect.set(centerX - 175f, cardTop - 376f, 350f, 52f)
        howToBtnRect.set(centerX - 246f, cardTop - 434f, 232f, 48f)
        settingsBtnRect.set(centerX + 14f, cardTop - 434f, 232f, 48f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        drawVehicleCardShape(shapes, heliCardRect, selectedVehicle == VehicleType.HELICOPTER, GameUiPalette.ACCENT_PRIMARY)
        drawVehicleCardShape(shapes, buggyCardRect, selectedVehicle == VehicleType.BUGGY, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawButtonFilled(shapes, modeToggleRect, GameUiPalette.SURFACE_ELEVATED, 24f)
        GameUiPrimitives.drawButtonFilled(shapes, launchBtnRect, GameUiPalette.ACCENT_PRIMARY, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, howToBtnRect, GameUiPalette.SURFACE_ELEVATED, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, settingsBtnRect, GameUiPalette.SURFACE_ELEVATED, 12f)
        shapes.end()

        batch.begin()
        val font = sprites.uiFont
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CHOPPER & BUGGY", centerX, cardTop - 34f, 0.86f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SELECT COMBAT UNIT", centerX, cardTop - 66f, 0.44f, GameUiPalette.TEXT_SECONDARY)

        // Heli Card Content
        batch.setColor(1f, 1f, 1f, 1f)
        drawPreviewSprite(batch, sprites.heli2, heliCardRect.x + heliCardRect.w * 0.5f, heliCardRect.y + 114f, 118f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "WASP-9 HELICOPTER", heliCardRect.x + heliCardRect.w * 0.5f, heliCardRect.y + 66f, 0.48f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "8-Way Flight + Focus Stream", heliCardRect.x + heliCardRect.w * 0.5f, heliCardRect.y + 42f, 0.38f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "BEST ${highScores.getFor(VehicleType.HELICOPTER, selectedMode)}", heliCardRect.x + heliCardRect.w * 0.5f, heliCardRect.y + 20f, 0.40f, GameUiPalette.TEXT_PRIMARY)

        // Buggy Card Content
        drawPreviewSprite(batch, sprites.buggy1, buggyCardRect.x + buggyCardRect.w * 0.5f, buggyCardRect.y + 110f, 88f)
        drawPreviewSprite(batch, sprites.buggyTurret, buggyCardRect.x + buggyCardRect.w * 0.5f + 19f, buggyCardRect.y + 118f, 34f, 0f)
        drawPreviewSprite(batch, sprites.buggyTurret, buggyCardRect.x + buggyCardRect.w * 0.5f - 2f, buggyCardRect.y + 134f, 44f, CombatConstants.BUGGY_TURRET_ANGLE_DEG)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "DUSTER-4 BUGGY", buggyCardRect.x + buggyCardRect.w * 0.5f, buggyCardRect.y + 66f, 0.48f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Variable Jump + Dual 0/45-Deg Fire", buggyCardRect.x + buggyCardRect.w * 0.5f, buggyCardRect.y + 42f, 0.38f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "BEST ${highScores.getFor(VehicleType.BUGGY, selectedMode)}", buggyCardRect.x + buggyCardRect.w * 0.5f, buggyCardRect.y + 20f, 0.40f, GameUiPalette.TEXT_PRIMARY)

        // Mode Pill + CTAs
        val modeText = if (selectedMode == PlayMode.SOLO) "MODE: SOLO CLASSIC  (TAP TO SWITCH)" else "MODE: + AI WINGMAN  (TAP TO SWITCH)"
        val modeColor = if (selectedMode == PlayMode.WINGMAN) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.TEXT_PRIMARY
        GameUiPrimitives.drawCenteredText(batch, font, layout, modeText, centerX, modeToggleRect.y + modeToggleRect.h * 0.5f, 0.40f, modeColor)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "LAUNCH MISSION", centerX, launchBtnRect.y + launchBtnRect.h * 0.5f, 0.58f, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "HOW TO PLAY", howToBtnRect.x + howToBtnRect.w * 0.5f, howToBtnRect.y + howToBtnRect.h * 0.5f, 0.44f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", settingsBtnRect.x + settingsBtnRect.w * 0.5f, settingsBtnRect.y + settingsBtnRect.h * 0.5f, 0.44f, GameUiPalette.TEXT_PRIMARY)
        font.data.setScale(1f)
        batch.end()
    }

    private fun renderHowToPlayModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        centerX: Float,
    ) {
        cardRect.set(centerX - 310f, bottomY + 56f, 620f, 412f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect)
        closeSubModalBtnRect.set(centerX - 120f, cardRect.y + 22f, 240f, 48f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, closeSubModalBtnRect, GameUiPalette.ACCENT_PRIMARY, 12f)
        shapes.end()

        batch.begin()
        val font = sprites.uiFont
        val top = cardRect.y + cardRect.h
        GameUiPrimitives.drawCenteredText(batch, font, layout, "TACTICAL BRIEFING", centerX, top - 36f, 0.68f, GameUiPalette.ACCENT_PRIMARY)

        val lx = cardRect.x + 28f
        GameUiPrimitives.drawLeftText(batch, font, layout, "WASP-9 HELI: 8-way flight + downward cannon. Hold FOCUS for tight forward stream.", lx, top - 92f, 0.39f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, "DUSTER-4 BUGGY: Variable JUMP over mines. Fires straight forward + 45-deg roof turret.", lx, top - 134f, 0.39f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, "ORANGE PODS -> SHIELD ORB: Touch orb for 8s Shield, OR shoot 4x for 2x Shrapnel Nuke!", lx, top - 178f, 0.39f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawLeftText(batch, font, layout, "CLAMSHELL AA: Deflects shots when closed. Wait for open cupola.", lx, top - 222f, 0.39f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, "THE GOOSE: Assembles from 3 parts every 30 kills. Drops WEAPON CORE (LVL 1-3).", lx, top - 266f, 0.39f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawLeftText(batch, font, layout, "GOLD SQUADRONS: Destroy all 4 gold copters for +1,000 bonus.", lx, top - 310f, 0.39f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "GOT IT", centerX, closeSubModalBtnRect.y + closeSubModalBtnRect.h * 0.5f, 0.50f, GameUiPalette.BG_CANVAS)
        font.data.setScale(1f)
        batch.end()
    }

    private fun renderPauseModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        hud: HudSnapshot,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        centerX: Float,
    ) {
        cardRect.set(centerX - 205f, bottomY + 95f, 410f, 340f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect)

        val top = cardRect.y + cardRect.h
        primaryBtnRect.set(centerX - 150f, top - 170f, 300f, 50f)
        secondaryBtnRect.set(centerX - 150f, top - 234f, 300f, 50f)
        tertiaryBtnRect.set(centerX - 150f, top - 298f, 300f, 50f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, primaryBtnRect, GameUiPalette.ACCENT_PRIMARY, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, secondaryBtnRect, GameUiPalette.SURFACE_ELEVATED, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, tertiaryBtnRect, GameUiPalette.SURFACE_ELEVATED, 12f)
        shapes.end()

        batch.begin()
        val font = sprites.uiFont
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MISSION PAUSED", centerX, top - 44f, 0.72f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "STAGE ${hud.stageNumber}  |  SCORE ${hud.score}", centerX, top - 88f, 0.46f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESUME", centerX, primaryBtnRect.y + primaryBtnRect.h * 0.5f, 0.52f, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", centerX, secondaryBtnRect.y + secondaryBtnRect.h * 0.5f, 0.48f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "VEHICLE SELECT", centerX, tertiaryBtnRect.y + tertiaryBtnRect.h * 0.5f, 0.48f, GameUiPalette.ACCENT_DANGER)
        font.data.setScale(1f)
        batch.end()
    }

    private fun renderStageClearModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        hud: HudSnapshot,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        centerX: Float,
    ) {
        cardRect.set(centerX - 210f, bottomY + 115f, 420f, 300f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, GameUiPalette.ACCENT_SUCCESS)

        val top = cardRect.y + cardRect.h
        primaryBtnRect.set(centerX - 155f, top - 252f, 310f, 52f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, primaryBtnRect, GameUiPalette.ACCENT_SUCCESS, 12f)
        shapes.end()

        batch.begin()
        val font = sprites.uiFont
        GameUiPrimitives.drawCenteredText(batch, font, layout, "STAGE ${hud.stageNumber} CLEAR!", centerX, top - 46f, 0.74f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CLEAR BONUS: +${hud.stageClearBonus}", centerX, top - 104f, 0.50f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "TOTAL SCORE: ${hud.score}", centerX, top - 148f, 0.50f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "NEXT BIOME", centerX, primaryBtnRect.y + primaryBtnRect.h * 0.5f, 0.54f, GameUiPalette.BG_CANVAS)
        font.data.setScale(1f)
        batch.end()
    }

    private fun renderGameOverModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        hud: HudSnapshot,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        centerX: Float,
    ) {
        cardRect.set(centerX - 210f, bottomY + 95f, 420f, 340f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, GameUiPalette.ACCENT_DANGER)

        val top = cardRect.y + cardRect.h
        primaryBtnRect.set(centerX - 150f, top - 236f, 300f, 52f)
        secondaryBtnRect.set(centerX - 150f, top - 302f, 300f, 50f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, primaryBtnRect, GameUiPalette.ACCENT_PRIMARY, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, secondaryBtnRect, GameUiPalette.SURFACE_ELEVATED, 12f)
        shapes.end()

        batch.begin()
        val font = sprites.uiFont
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MISSION FAILED", centerX, top - 46f, 0.76f, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "FINAL SCORE: ${hud.score}", centerX, top - 100f, 0.54f, GameUiPalette.TEXT_PRIMARY)
        val hiText = if (hud.isNewBest) "NEW BEST RECORD!" else "HIGH SCORE: ${hud.highScore}"
        val hiColor = if (hud.isNewBest) GameUiPalette.ACCENT_WARN else GameUiPalette.TEXT_SECONDARY
        GameUiPrimitives.drawCenteredText(batch, font, layout, hiText, centerX, top - 142f, 0.48f, hiColor)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RETRY MISSION", centerX, primaryBtnRect.y + primaryBtnRect.h * 0.5f, 0.52f, GameUiPalette.BG_CANVAS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "VEHICLE SELECT", centerX, secondaryBtnRect.y + secondaryBtnRect.h * 0.5f, 0.48f, GameUiPalette.TEXT_PRIMARY)
        font.data.setScale(1f)
        batch.end()
    }

    private fun renderSettingsModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        settings: GameSettings,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        centerX: Float,
    ) {
        val cardW = 640f
        val cardH = 472f
        cardRect.set(centerX - cardW * 0.5f, bottomY + (worldH - cardH) * 0.5f, cardW, cardH)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect)

        val top = cardRect.y + cardRect.h
        val rowW = 580f
        val rowX = centerX - rowW * 0.5f
        sfxRowRect.set(rowX, top - 108f, rowW, 48f)
        musicRowRect.set(rowX, top - 160f, rowW, 48f)
        hapticsRowRect.set(rowX, top - 212f, rowW, 48f)
        autoFireRowRect.set(rowX, top - 268f, rowW, 48f)
        defaultModeRowRect.set(rowX, top - 320f, rowW, 48f)
        reducedMotionRowRect.set(rowX, top - 372f, rowW, 48f)
        resetScoresBtnRect.set(rowX, top - 436f, 200f, 48f)
        aboutBtnRect.set(rowX + 212f, top - 436f, 180f, 48f)
        closeSubModalBtnRect.set(rowX + 404f, top - 436f, 176f, 48f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (r in listOf(sfxRowRect, musicRowRect, hapticsRowRect, autoFireRowRect, defaultModeRowRect, reducedMotionRowRect)) {
            GameUiPrimitives.drawButtonFilled(shapes, r, GameUiPalette.SURFACE_ELEVATED, 10f)
        }
        GameUiPrimitives.drawButtonFilled(shapes, resetScoresBtnRect, GameUiPalette.SURFACE_ELEVATED, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, aboutBtnRect, GameUiPalette.SURFACE_ELEVATED, 10f)
        GameUiPrimitives.drawButtonFilled(shapes, closeSubModalBtnRect, GameUiPalette.ACCENT_PRIMARY, 10f)
        shapes.end()

        batch.begin()
        val font = sprites.uiFont
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", centerX, top - 34f, 0.70f, GameUiPalette.TEXT_PRIMARY)

        drawSettingRowText(batch, font, sfxRowRect, "SOUND EFFECTS", if (settings.soundEnabled) "ON" else "OFF", settings.soundEnabled)
        val musicLabel = when (settings.musicMode) {
            MusicMode.FULL_ARCADE -> "FULL ARCADE"
            MusicMode.AMIGA_CLASSIC -> "AMIGA CLASSIC"
            MusicMode.OFF -> "OFF"
        }
        drawSettingRowText(batch, font, musicRowRect, "MUSIC MODE", musicLabel, settings.musicMode != MusicMode.OFF)
        drawSettingRowText(batch, font, hapticsRowRect, "HAPTIC FEEDBACK", if (settings.hapticsEnabled) "ON" else "OFF", settings.hapticsEnabled)
        drawSettingRowText(batch, font, autoFireRowRect, "AUTO-FIRE WEAPONS", if (settings.autoFire) "ON" else "OFF", settings.autoFire)
        drawSettingRowText(batch, font, defaultModeRowRect, "DEFAULT LAUNCH MODE", if (settings.defaultPlayMode == PlayMode.WINGMAN) "AI WINGMAN" else "SOLO CLASSIC", settings.defaultPlayMode == PlayMode.WINGMAN)
        val sysRm = buildInfo.systemReducedMotionProvider()
        val rmText = when {
            sysRm -> "ON (SYSTEM)"
            settings.reducedMotion -> "ON"
            else -> "OFF"
        }
        drawSettingRowText(batch, font, reducedMotionRowRect, "REDUCED MOTION / SHAKE", rmText, settings.reducedMotion || sysRm)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESET SCORES", resetScoresBtnRect.x + resetScoresBtnRect.w * 0.5f, resetScoresBtnRect.y + 24f, 0.42f, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "ABOUT", aboutBtnRect.x + aboutBtnRect.w * 0.5f, aboutBtnRect.y + 24f, 0.44f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "DONE", closeSubModalBtnRect.x + closeSubModalBtnRect.w * 0.5f, closeSubModalBtnRect.y + 24f, 0.48f, GameUiPalette.BG_CANVAS)
        font.data.setScale(1f)
        batch.end()
    }

    private fun renderConfirmResetModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        centerX: Float,
    ) {
        cardRect.set(centerX - 205f, bottomY + 135f, 410f, 250f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, GameUiPalette.ACCENT_DANGER)

        val top = cardRect.y + cardRect.h
        confirmResetYesRect.set(cardRect.x + 24f, cardRect.y + 28f, 168f, 50f)
        confirmResetCancelRect.set(cardRect.x + cardRect.w - 192f, cardRect.y + 28f, 168f, 50f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFilled(shapes, confirmResetYesRect, GameUiPalette.SURFACE_ELEVATED, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, confirmResetCancelRect, GameUiPalette.ACCENT_PRIMARY, 12f)
        shapes.end()

        batch.begin()
        val font = sprites.uiFont
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESET HIGH SCORES?", centerX, top - 48f, 0.60f, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Clears all Wasp-9 & Duster-4 records.", centerX, top - 102f, 0.42f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESET", confirmResetYesRect.x + confirmResetYesRect.w * 0.5f, confirmResetYesRect.y + 25f, 0.48f, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CANCEL", confirmResetCancelRect.x + confirmResetCancelRect.w * 0.5f, confirmResetCancelRect.y + 25f, 0.48f, GameUiPalette.BG_CANVAS)
        font.data.setScale(1f)
        batch.end()
    }

    private fun renderAboutModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        centerX: Float,
    ) {
        cardRect.set(centerX - 245f, bottomY + 70f, 490f, 398f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect)

        val top = cardRect.y + cardRect.h
        aboutRateBtnRect.set(cardRect.x + 24f, cardRect.y + 24f, 213f, 48f)
        closeSubModalBtnRect.set(cardRect.x + 24f + 213f + 16f, cardRect.y + 24f, 213f, 48f)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawRoundedRectFilled(shapes, centerX - 180f, top - 270f, 360f, 34f, 17f, GameUiPalette.SURFACE_ELEVATED)
        GameUiPrimitives.drawButtonFilled(shapes, aboutRateBtnRect, GameUiPalette.SURFACE_ELEVATED, 12f)
        GameUiPrimitives.drawButtonFilled(shapes, closeSubModalBtnRect, GameUiPalette.ACCENT_PRIMARY, 12f)
        shapes.end()

        batch.begin()
        batch.setColor(1f, 1f, 1f, 1f)
        batch.draw(sprites.happyPuppyLogo, centerX - 52f, top - 144f, 104f, 104f)

        val font = sprites.uiFont
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CHOPPER & BUGGY", centerX, top - 172f, 0.68f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "v${buildInfo.versionName} (${buildInfo.versionCode})  |  HappyPuppyApps", centerX, top - 208f, 0.44f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Offline-first - No data collected", centerX, top - 253f, 0.42f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "16-Bit Air-Ground Arcade Action  |  MIT License", centerX, top - 304f, 0.40f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RATE ON PLAY", aboutRateBtnRect.x + aboutRateBtnRect.w * 0.5f, aboutRateBtnRect.y + 24f, 0.44f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "BACK", closeSubModalBtnRect.x + closeSubModalBtnRect.w * 0.5f, closeSubModalBtnRect.y + 24f, 0.50f, GameUiPalette.BG_CANVAS)
        font.data.setScale(1f)
        batch.end()
    }

    fun handleTap(
        wx: Float,
        wy: Float,
        phase: GamePhase,
        onClickSfx: () -> Unit,
        onLaunchMission: (VehicleType, PlayMode) -> Unit,
        onResume: () -> Unit,
        onNextStage: () -> Unit,
        onRetry: () -> Unit,
        onReturnToTitle: () -> Unit,
        onToggleSfx: () -> Unit,
        onCycleMusic: () -> Unit,
        onToggleHaptics: () -> Unit,
        onToggleAutoFire: () -> Unit,
        onToggleDefaultMode: () -> Unit,
        onToggleReducedMotion: () -> Unit,
        onResetScores: () -> Unit,
        onSelectVehicle: (VehicleType) -> Unit,
        onRateApp: () -> Unit = {},
    ) {
        when (subModal) {
            SubModal.HOW_TO_PLAY -> {
                if (closeSubModalBtnRect.contains(wx, wy)) {
                    onClickSfx()
                    subModal = SubModal.NONE
                }
                return
            }
            SubModal.ABOUT -> {
                if (aboutRateBtnRect.contains(wx, wy)) {
                    onClickSfx()
                    onRateApp()
                } else if (closeSubModalBtnRect.contains(wx, wy)) {
                    onClickSfx()
                    subModal = SubModal.SETTINGS
                }
                return
            }
            SubModal.CONFIRM_RESET -> {
                if (confirmResetCancelRect.contains(wx, wy)) {
                    onClickSfx()
                    subModal = SubModal.SETTINGS
                } else if (confirmResetYesRect.contains(wx, wy)) {
                    onClickSfx()
                    onResetScores()
                    subModal = SubModal.SETTINGS
                }
                return
            }
            SubModal.SETTINGS -> {
                when {
                    sfxRowRect.contains(wx, wy) -> { onClickSfx(); onToggleSfx() }
                    musicRowRect.contains(wx, wy) -> { onClickSfx(); onCycleMusic() }
                    hapticsRowRect.contains(wx, wy) -> { onClickSfx(); onToggleHaptics() }
                    autoFireRowRect.contains(wx, wy) -> { onClickSfx(); onToggleAutoFire() }
                    defaultModeRowRect.contains(wx, wy) -> { onClickSfx(); onToggleDefaultMode() }
                    reducedMotionRowRect.contains(wx, wy) -> { onClickSfx(); onToggleReducedMotion() }
                    resetScoresBtnRect.contains(wx, wy) -> { onClickSfx(); subModal = SubModal.CONFIRM_RESET }
                    aboutBtnRect.contains(wx, wy) -> { onClickSfx(); subModal = SubModal.ABOUT }
                    closeSubModalBtnRect.contains(wx, wy) -> { onClickSfx(); subModal = SubModal.NONE }
                }
                return
            }
            SubModal.NONE -> {}
        }

        when (phase) {
            GamePhase.READY -> {
                when {
                    heliCardRect.contains(wx, wy) -> {
                        onClickSfx()
                        selectedVehicle = VehicleType.HELICOPTER
                        onSelectVehicle(VehicleType.HELICOPTER)
                    }
                    buggyCardRect.contains(wx, wy) -> {
                        onClickSfx()
                        selectedVehicle = VehicleType.BUGGY
                        onSelectVehicle(VehicleType.BUGGY)
                    }
                    modeToggleRect.contains(wx, wy) -> {
                        onClickSfx()
                        selectedMode = if (selectedMode == PlayMode.SOLO) PlayMode.WINGMAN else PlayMode.SOLO
                    }
                    launchBtnRect.contains(wx, wy) -> {
                        onClickSfx()
                        onLaunchMission(selectedVehicle, selectedMode)
                    }
                    howToBtnRect.contains(wx, wy) -> {
                        onClickSfx()
                        subModal = SubModal.HOW_TO_PLAY
                    }
                    settingsBtnRect.contains(wx, wy) -> {
                        onClickSfx()
                        subModal = SubModal.SETTINGS
                    }
                }
            }
            GamePhase.PAUSED -> {
                when {
                    primaryBtnRect.contains(wx, wy) -> { onClickSfx(); onResume() }
                    secondaryBtnRect.contains(wx, wy) -> { onClickSfx(); subModal = SubModal.SETTINGS }
                    tertiaryBtnRect.contains(wx, wy) -> { onClickSfx(); onReturnToTitle() }
                }
            }
            GamePhase.STAGE_CLEAR -> {
                if (primaryBtnRect.contains(wx, wy)) {
                    onClickSfx()
                    onNextStage()
                }
            }
            GamePhase.GAME_OVER -> {
                when {
                    primaryBtnRect.contains(wx, wy) -> { onClickSfx(); onRetry() }
                    secondaryBtnRect.contains(wx, wy) -> { onClickSfx(); onReturnToTitle() }
                }
            }
            else -> {}
        }
    }

    private fun drawVehicleCardShape(shapes: ShapeRenderer, rect: HitRect, selected: Boolean, accent: Color) {
        if (selected) {
            GameUiPrimitives.drawRoundedRectFilled(shapes, rect.x - 2f, rect.y - 2f, rect.w + 4f, rect.h + 4f, 14f, accent)
        }
        GameUiPrimitives.drawRoundedRectFilled(shapes, rect.x, rect.y, rect.w, rect.h, 12f, GameUiPalette.SURFACE_ELEVATED)
    }

    private fun drawPreviewSprite(batch: SpriteBatch, tex: Texture, cx: Float, cy: Float, targetW: Float, rotationDeg: Float = 0f) {
        val h = targetW * (tex.height.toFloat() / tex.width.toFloat().coerceAtLeast(1f))
        if (rotationDeg == 0f) {
            batch.draw(tex, cx - targetW * 0.5f, cy - h * 0.5f, targetW, h)
        } else {
            batch.draw(
                tex,
                cx - targetW * 0.5f,
                cy - h * 0.5f,
                targetW * 0.5f,
                h * 0.5f,
                targetW,
                h,
                1f,
                1f,
                rotationDeg,
                0,
                0,
                tex.width,
                tex.height,
                false,
                false,
            )
        }
    }

    private fun drawSettingRowText(batch: SpriteBatch, font: com.badlogic.gdx.graphics.g2d.BitmapFont, rect: HitRect, label: String, value: String, active: Boolean) {
        val cy = rect.y + rect.h * 0.5f
        GameUiPrimitives.drawLeftText(batch, font, layout, label, rect.x + 16f, cy, 0.43f, GameUiPalette.TEXT_PRIMARY)
        val valColor = if (active) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY
        GameUiPrimitives.drawRightText(batch, font, layout, value, rect.x + rect.w - 16f, cy, 0.43f, valColor)
    }
}
