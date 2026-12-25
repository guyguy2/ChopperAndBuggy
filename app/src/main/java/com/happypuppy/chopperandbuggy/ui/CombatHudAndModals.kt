package com.happypuppy.chopperandbuggy.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.chopperandbuggy.render.CombatSprites
import com.happypuppy.chopperandbuggy.render.ParallaxRenderer
import com.happypuppy.chopperandbuggy.sim.CombatConstants
import com.happypuppy.chopperandbuggy.sim.GamePhase
import com.happypuppy.chopperandbuggy.sim.GameSettings
import com.happypuppy.chopperandbuggy.sim.HighScoreTable
import com.happypuppy.chopperandbuggy.sim.HudSnapshot
import com.happypuppy.chopperandbuggy.sim.MusicMode
import com.happypuppy.chopperandbuggy.sim.PlayMode
import com.happypuppy.chopperandbuggy.sim.UiControlSpecs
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
 * Replaces obvious button text labels with crisp vector icons while preserving >= 48 touch targets
 * and zero-GC rendering via pre-allocated HitRects and scratch objects.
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
    private val quaternaryBtnRect = HitRect()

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

    // Cached formatted HUD strings (dirty integer checks avoid per-frame allocations)
    private var cachedScore = Int.MIN_VALUE
    private var cachedScoreText = ""
    private var cachedHighScore = Int.MIN_VALUE
    private var cachedHighScoreText = ""
    private var cachedStage = Int.MIN_VALUE
    private var cachedStageText = ""
    private var cachedWeaponLevel = Int.MIN_VALUE
    private var cachedWeaponLevelText = ""
    private var cachedLives = Int.MIN_VALUE
    private var cachedLivesText = ""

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
        systemReducedMotion: Boolean = buildInfo.systemReducedMotion,
        pausePressed: Boolean = false,
        modalPressActive: Boolean = false,
        modalPressX: Float = 0f,
        modalPressY: Float = 0f,
        safeLeft: Float = leftX,
        safeRight: Float = leftX + worldW,
        safeTop: Float = bottomY + worldH,
    ) {
        val centerX = leftX + worldW * 0.5f
        val topY = bottomY + worldH

        // 1. Gameplay Top HUD Bar (shown during PLAYING / PAUSED / STAGE_CLEAR / GAME_OVER)
        if (hud.phase != GamePhase.INTRO && hud.phase != GamePhase.READY) {
            renderTopHud(batch, shapes, hud, pauseBtnRect, pausePressed, leftX, topY, worldW, safeLeft, safeTop)
        }

        // 2. Active modal overlays (or SubModal over READY / PAUSED)
        if (!splash.isActive || splash.isRevealingUnderlying) {
            when {
                subModal == SubModal.HOW_TO_PLAY -> renderHowToPlayModal(batch, shapes, leftX, bottomY, worldW, worldH, centerX, modalPressActive, modalPressX, modalPressY)
                subModal == SubModal.SETTINGS -> renderSettingsModal(batch, shapes, settings, systemReducedMotion, leftX, bottomY, worldW, worldH, centerX, modalPressActive, modalPressX, modalPressY)
                subModal == SubModal.CONFIRM_RESET -> renderConfirmResetModal(batch, shapes, leftX, bottomY, worldW, worldH, centerX, modalPressActive, modalPressX, modalPressY)
                subModal == SubModal.ABOUT -> renderAboutModal(batch, shapes, leftX, bottomY, worldW, worldH, centerX, modalPressActive, modalPressX, modalPressY)
                hud.phase == GamePhase.READY || (hud.phase == GamePhase.INTRO && splash.isRevealingUnderlying) ->
                    renderTitleLaunchModal(batch, shapes, highScores, leftX, bottomY, worldW, worldH, centerX, modalPressActive, modalPressX, modalPressY)
                hud.phase == GamePhase.PAUSED -> renderPauseModal(batch, shapes, hud, leftX, bottomY, worldW, worldH, centerX, modalPressActive, modalPressX, modalPressY)
                hud.phase == GamePhase.STAGE_CLEAR -> renderStageClearModal(batch, shapes, hud, leftX, bottomY, worldW, worldH, centerX, modalPressActive, modalPressX, modalPressY)
                hud.phase == GamePhase.GAME_OVER -> renderGameOverModal(batch, shapes, hud, leftX, bottomY, worldW, worldH, centerX, modalPressActive, modalPressX, modalPressY)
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
        pausePressed: Boolean,
        leftX: Float,
        topY: Float,
        worldW: Float,
        safeLeft: Float,
        safeTop: Float,
    ) {
        val hudY = UiControlSpecs.hudBarBottomY(safeTop)
        val hudH = topY - hudY
        val overscan = ParallaxRenderer.SHAKE_OVERSCAN

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = GameUiPalette.SURFACE_HUD
        shapes.rect(leftX - overscan, hudY, worldW + overscan * 2f, hudH + overscan)
        shapes.color = GameUiPalette.BORDER_SUBTLE
        shapes.rect(leftX - overscan, hudY, worldW + overscan * 2f, 2f)

        // Weapon tier chip with bolt glyph
        val wepX = safeLeft + UiControlSpecs.HUD_WEAPON_CHIP_X_OFFSET
        GameUiPrimitives.drawRoundedRectFilled(shapes, wepX, hudY + 12f, 64f, 28f, 8f, GameUiPalette.SURFACE_ELEVATED)
        UiIcons.drawWeaponBoltIcon(shapes, wepX + 16f, hudY + 26f, GameUiPalette.ACCENT_WARN, 0.95f)

        // Shield countdown bar with shield crest glyph when active
        if (hud.shieldTimer > 0f) {
            val ratio = (hud.shieldTimer / CombatConstants.SHIELD_DURATION_SEC).coerceIn(0f, 1f)
            val shieldIconX = safeLeft + UiControlSpecs.HUD_SHIELD_ICON_X_OFFSET
            val shieldBarX = safeLeft + UiControlSpecs.HUD_SHIELD_BAR_X_OFFSET
            val shieldBarW = UiControlSpecs.HUD_SHIELD_BAR_W
            UiIcons.drawShieldIcon(shapes, shieldIconX, hudY + 26f, GameUiPalette.ACCENT_PRIMARY, 1.0f)
            GameUiPrimitives.drawRoundedRectFilled(shapes, shieldBarX, hudY + 19f, shieldBarW, 14f, 6f, GameUiPalette.SURFACE_ELEVATED)
            GameUiPrimitives.drawRoundedRectFilled(shapes, shieldBarX + 2f, hudY + 21f, (shieldBarW - 4f) * ratio, 10f, 5f, GameUiPalette.ACCENT_PRIMARY)
        }

        // Boss or Goose HP bar in center-right HUD with alert triangle glyph
        val alertBarX = safeLeft + UiControlSpecs.HUD_ALERT_BAR_X_OFFSET
        val alertIconX = safeLeft + UiControlSpecs.HUD_ALERT_ICON_X_OFFSET
        if (hud.bossActive || hud.gooseActive) {
            val ratio = if (hud.bossActive) hud.bossHpRatio else hud.gooseHpRatio
            val alertColor = if (hud.bossActive) GameUiPalette.ACCENT_DANGER else GameUiPalette.ACCENT_WARN
            UiIcons.drawWarningIcon(shapes, alertIconX, hudY + 25f, alertColor, GameUiPalette.SURFACE_HUD, 1.0f)
            GameUiPrimitives.drawRoundedRectFilled(shapes, alertBarX, hudY + 11f, UiControlSpecs.HUD_ALERT_BAR_W, 14f, 6f, GameUiPalette.SURFACE_ELEVATED)
            GameUiPrimitives.drawRoundedRectFilled(shapes, alertBarX + 2f, hudY + 13f, (UiControlSpecs.HUD_ALERT_BAR_W - 4f) * ratio, 10f, 5f, GameUiPalette.ACCENT_DANGER)
        } else if (hud.gooseWarning) {
            UiIcons.drawWarningIcon(shapes, alertIconX, hudY + 26f, GameUiPalette.ACCENT_WARN, GameUiPalette.SURFACE_HUD, 1.05f)
        }

        // Pause icon button (single source of truth positioned in CombatInputController.updateLayout)
        GameUiPrimitives.drawButtonFramed(
            shapes = shapes,
            rect = pauseBtnRect,
            bg = GameUiPalette.SURFACE_ELEVATED,
            borderColor = GameUiPalette.BORDER_SUBTLE,
            radius = 10f,
            pressed = pausePressed,
        )
        UiIcons.drawPauseIcon(
            shapes = shapes,
            cx = pauseBtnRect.x + pauseBtnRect.w * 0.5f,
            cy = pauseBtnRect.y + pauseBtnRect.h * 0.5f,
            color = GameUiPalette.TEXT_PRIMARY,
            scale = if (pausePressed) 0.94f else 1.0f,
        )
        shapes.end()

        if (hud.score != cachedScore) {
            cachedScore = hud.score
            cachedScoreText = "SCR ${hud.score}"
        }
        if (hud.highScore != cachedHighScore) {
            cachedHighScore = hud.highScore
            cachedHighScoreText = "HI ${hud.highScore}"
        }
        if (hud.stageNumber != cachedStage) {
            cachedStage = hud.stageNumber
            cachedStageText = "STG ${hud.stageNumber}"
        }
        if (hud.weaponLevel != cachedWeaponLevel) {
            cachedWeaponLevel = hud.weaponLevel
            cachedWeaponLevelText = "L${hud.weaponLevel}"
        }
        if (hud.lives != cachedLives) {
            cachedLives = hud.lives
            cachedLivesText = "x${hud.lives}"
        }

        batch.begin()
        val font = sprites.uiFont
        val rowY = hudY + 28f
        GameUiPrimitives.drawLeftText(batch, font, layout, cachedScoreText, safeLeft + 16f, rowY, 0.50f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, cachedHighScoreText, safeLeft + 142f, rowY, 0.46f, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, cachedStageText, safeLeft + 260f, rowY, 0.48f, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, cachedWeaponLevelText, wepX + 28f, rowY, 0.48f, GameUiPalette.ACCENT_WARN)

        if (hud.gooseWarning) {
            GameUiPrimitives.drawLeftText(batch, font, layout, "GOOSE!", alertBarX, rowY, 0.46f, GameUiPalette.ACCENT_WARN)
        } else if (hud.bossActive) {
            GameUiPrimitives.drawLeftText(batch, font, layout, hud.bossName, alertBarX, hudY + 39f, UiControlSpecs.HUD_ALERT_LABEL_SCALE, GameUiPalette.TEXT_PRIMARY)
        } else if (hud.gooseActive) {
            GameUiPrimitives.drawLeftText(batch, font, layout, "THE GOOSE", alertBarX, hudY + 39f, UiControlSpecs.HUD_ALERT_LABEL_SCALE, GameUiPalette.ACCENT_WARN)
        }

        // Lives icon (vehicle sprite + multiplier)
        val livesX = pauseBtnRect.x - 94f
        GameUiPrimitives.drawLeftText(batch, font, layout, cachedLivesText, livesX + 34f, rowY, 0.48f, GameUiPalette.ACCENT_SUCCESS)
        val lifeTex = if (hud.vehicle == VehicleType.HELICOPTER) sprites.heli1 else sprites.buggy1
        batch.setColor(1f, 1f, 1f, 1f)
        batch.draw(lifeTex, livesX - 4f, hudY + 13f, 34f, 24f)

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
        pressActive: Boolean,
        pressX: Float,
        pressY: Float,
    ) {
        val cardW = UiControlSpecs.TITLE_CARD_W
        val cardH = 426f
        cardRect.set(centerX - cardW * 0.5f, bottomY + (worldH - cardH) * 0.5f, cardW, cardH)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect)

        val colW = UiControlSpecs.TITLE_VEHICLE_CARD_W
        val cardTop = cardRect.y + cardRect.h
        heliCardRect.set(centerX - colW - 14f, cardTop - 252f, colW, UiControlSpecs.TITLE_VEHICLE_CARD_H)
        buggyCardRect.set(centerX + 14f, cardTop - 252f, colW, UiControlSpecs.TITLE_VEHICLE_CARD_H)
        modeToggleRect.set(
            centerX - UiControlSpecs.TITLE_MODE_TOGGLE_W * 0.5f,
            cardTop - 318f,
            UiControlSpecs.TITLE_MODE_TOGGLE_W,
            UiControlSpecs.TITLE_MODE_TOGGLE_H,
        )

        // Unified icon-only action bar: [ ? ]  [   PLAY   ]  [ GEAR ]
        val actionY = cardTop - 392f
        val gap = 18f
        val sideW = UiControlSpecs.TITLE_SIDE_ICON_W
        val launchW = UiControlSpecs.TITLE_LAUNCH_W
        val actionH = UiControlSpecs.TITLE_ACTION_H
        launchBtnRect.set(centerX - launchW * 0.5f, actionY, launchW, actionH)
        howToBtnRect.set(launchBtnRect.x - gap - sideW, actionY, sideW, actionH)
        settingsBtnRect.set(launchBtnRect.x + launchBtnRect.w + gap, actionY, sideW, actionH)

        val modePressed = isRectPressed(modeToggleRect, pressActive, pressX, pressY)
        val launchPressed = isRectPressed(launchBtnRect, pressActive, pressX, pressY)
        val helpPressed = isRectPressed(howToBtnRect, pressActive, pressX, pressY)
        val settingsPressed = isRectPressed(settingsBtnRect, pressActive, pressX, pressY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        drawVehicleCardShape(shapes, heliCardRect, selectedVehicle == VehicleType.HELICOPTER, GameUiPalette.ACCENT_PRIMARY)
        drawVehicleCardShape(shapes, buggyCardRect, selectedVehicle == VehicleType.BUGGY, GameUiPalette.ACCENT_WARN)

        val modeBorder = if (selectedMode == PlayMode.WINGMAN) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.BORDER_SUBTLE
        GameUiPrimitives.drawButtonFramed(shapes, modeToggleRect, GameUiPalette.SURFACE_ELEVATED, modeBorder, 24f, modePressed)
        val modeIconColor = if (selectedMode == PlayMode.WINGMAN) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.ACCENT_PRIMARY
        UiIcons.drawPilotModeIcon(shapes, modeToggleRect.x + 28f, modeToggleRect.y + modeToggleRect.h * 0.5f, modeIconColor, selectedMode == PlayMode.WINGMAN, 1.05f)
        UiIcons.drawSwapArrowsIcon(shapes, modeToggleRect.x + modeToggleRect.w - 26f, modeToggleRect.y + modeToggleRect.h * 0.5f, GameUiPalette.TEXT_SECONDARY, 0.95f)

        // Help (?) icon button
        val helpBg = GameUiPrimitives.drawButtonFramed(shapes, howToBtnRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 14f, helpPressed)
        UiIcons.drawHelpIcon(shapes, howToBtnRect.x + howToBtnRect.w * 0.5f, howToBtnRect.y + howToBtnRect.h * 0.5f, GameUiPalette.TEXT_PRIMARY, helpBg, 1.05f)

        // Primary Play (triangle) icon button
        GameUiPrimitives.drawButtonFramed(shapes, launchBtnRect, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.ACCENT_PRIMARY, 14f, launchPressed)
        UiIcons.drawPlayIcon(shapes, launchBtnRect.x + launchBtnRect.w * 0.5f, launchBtnRect.y + launchBtnRect.h * 0.5f, GameUiPalette.BG_CANVAS, 1.32f)

        // Settings (gear) icon button
        val settingsBg = GameUiPrimitives.drawButtonFramed(shapes, settingsBtnRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 14f, settingsPressed)
        UiIcons.drawSettingsGearIcon(shapes, settingsBtnRect.x + settingsBtnRect.w * 0.5f, settingsBtnRect.y + settingsBtnRect.h * 0.5f, GameUiPalette.TEXT_PRIMARY, settingsBg, 1.05f)
        shapes.end()

        batch.begin()
        val font = sprites.uiFont
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CHOPPER & BUGGY", centerX, cardTop - 34f, 0.86f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SELECT COMBAT UNIT", centerX, cardTop - 66f, 0.44f, GameUiPalette.TEXT_SECONDARY)

        // Heli Card Content
        batch.setColor(1f, 1f, 1f, 1f)
        drawPreviewSprite(batch, sprites.heli2, heliCardRect.x + heliCardRect.w * 0.5f, heliCardRect.y + 114f, 118f)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "WASP-9 HELICOPTER", heliCardRect.x + heliCardRect.w * 0.5f, heliCardRect.y + 66f, UiControlSpecs.TITLE_UNIT_NAME_SCALE, GameUiPalette.ACCENT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "8-Way Flight + Focus Stream", heliCardRect.x + heliCardRect.w * 0.5f, heliCardRect.y + 42f, UiControlSpecs.TITLE_UNIT_DESC_SCALE, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "BEST ${highScores.getFor(VehicleType.HELICOPTER, selectedMode)}", heliCardRect.x + heliCardRect.w * 0.5f, heliCardRect.y + 20f, UiControlSpecs.TITLE_UNIT_BEST_SCALE, GameUiPalette.TEXT_PRIMARY)

        // Buggy Card Content
        drawPreviewSprite(batch, sprites.buggy1, buggyCardRect.x + buggyCardRect.w * 0.5f, buggyCardRect.y + 110f, 88f)
        drawPreviewSprite(batch, sprites.buggyTurret, buggyCardRect.x + buggyCardRect.w * 0.5f + 19f, buggyCardRect.y + 118f, 34f, 0f)
        drawPreviewSprite(batch, sprites.buggyTurret, buggyCardRect.x + buggyCardRect.w * 0.5f - 2f, buggyCardRect.y + 134f, 44f, CombatConstants.BUGGY_TURRET_ANGLE_DEG)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "DUSTER-4 BUGGY", buggyCardRect.x + buggyCardRect.w * 0.5f, buggyCardRect.y + 66f, UiControlSpecs.TITLE_UNIT_NAME_SCALE, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Variable Jump + Dual 0/45-Deg Fire", buggyCardRect.x + buggyCardRect.w * 0.5f, buggyCardRect.y + 42f, UiControlSpecs.TITLE_UNIT_DESC_SCALE, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "BEST ${highScores.getFor(VehicleType.BUGGY, selectedMode)}", buggyCardRect.x + buggyCardRect.w * 0.5f, buggyCardRect.y + 20f, UiControlSpecs.TITLE_UNIT_BEST_SCALE, GameUiPalette.TEXT_PRIMARY)

        // Concise mode text (kept because Solo vs AI Wingman is clearer paired with the formation icon)
        val modeText = if (selectedMode == PlayMode.SOLO) "SOLO" else "+ AI WINGMAN"
        val modeColor = if (selectedMode == PlayMode.WINGMAN) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.TEXT_PRIMARY
        GameUiPrimitives.drawCenteredText(batch, font, layout, modeText, centerX, modeToggleRect.y + modeToggleRect.h * 0.5f, UiControlSpecs.TITLE_MODE_TEXT_SCALE, modeColor)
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
        pressActive: Boolean,
        pressX: Float,
        pressY: Float,
    ) {
        val cardW = UiControlSpecs.HOW_TO_CARD_W
        cardRect.set(centerX - cardW * 0.5f, bottomY + 56f, cardW, 412f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect)
        val closeW = UiControlSpecs.HOW_TO_CLOSE_W
        val closeH = UiControlSpecs.HOW_TO_CLOSE_H
        closeSubModalBtnRect.set(centerX - closeW * 0.5f, cardRect.y + 22f, closeW, closeH)
        val closePressed = isRectPressed(closeSubModalBtnRect, pressActive, pressX, pressY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFramed(shapes, closeSubModalBtnRect, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.ACCENT_PRIMARY, 14f, closePressed)
        UiIcons.drawCheckIcon(shapes, centerX, closeSubModalBtnRect.y + closeSubModalBtnRect.h * 0.5f, GameUiPalette.BG_CANVAS, 1.15f)
        shapes.end()

        batch.begin()
        val font = sprites.uiFont
        val top = cardRect.y + cardRect.h
        GameUiPrimitives.drawCenteredText(batch, font, layout, "TACTICAL BRIEFING", centerX, top - 36f, 0.68f, GameUiPalette.ACCENT_PRIMARY)

        val lx = cardRect.x + UiControlSpecs.HOW_TO_CARD_PAD_X
        val lines = UiControlSpecs.HOW_TO_BRIEFING_LINES
        val scale = UiControlSpecs.HOW_TO_TEXT_SCALE
        for (i in 0 until lines.size) {
            val lineColor = when (i) {
                2 -> GameUiPalette.ACCENT_WARN
                4 -> GameUiPalette.ACCENT_SUCCESS
                3, 5 -> GameUiPalette.TEXT_SECONDARY
                else -> GameUiPalette.TEXT_PRIMARY
            }
            val lineY = when (i) {
                0 -> top - 92f
                1 -> top - 134f
                2 -> top - 178f
                3 -> top - 222f
                4 -> top - 266f
                else -> top - 310f
            }
            GameUiPrimitives.drawLeftText(batch, font, layout, lines[i], lx, lineY, scale, lineColor)
        }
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
        pressActive: Boolean,
        pressX: Float,
        pressY: Float,
    ) {
        val cardW = 420f
        val cardH = 248f
        cardRect.set(centerX - cardW * 0.5f, bottomY + (worldH - cardH) * 0.5f, cardW, cardH)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect)

        val top = cardRect.y + cardRect.h
        val btnW = UiControlSpecs.PAUSE_ICON_W
        val btnH = UiControlSpecs.PAUSE_ICON_H
        val gap = 14f
        val totalW = btnW * 4f + gap * 3f
        val startX = centerX - totalW * 0.5f
        val btnY = cardRect.y + 38f

        // [ PLAY (Resume) ] [ RETRY (Restart) ] [ GEAR (Settings) ] [ HOME (Title) ]
        primaryBtnRect.set(startX, btnY, btnW, btnH)
        quaternaryBtnRect.set(startX + (btnW + gap), btnY, btnW, btnH)
        secondaryBtnRect.set(startX + (btnW + gap) * 2f, btnY, btnW, btnH)
        tertiaryBtnRect.set(startX + (btnW + gap) * 3f, btnY, btnW, btnH)

        val p1 = isRectPressed(primaryBtnRect, pressActive, pressX, pressY)
        val p4 = isRectPressed(quaternaryBtnRect, pressActive, pressX, pressY)
        val p2 = isRectPressed(secondaryBtnRect, pressActive, pressX, pressY)
        val p3 = isRectPressed(tertiaryBtnRect, pressActive, pressX, pressY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFramed(shapes, primaryBtnRect, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.ACCENT_PRIMARY, 14f, p1)
        UiIcons.drawPlayIcon(shapes, primaryBtnRect.x + btnW * 0.5f, btnY + btnH * 0.5f, GameUiPalette.BG_CANVAS, 1.20f)

        GameUiPrimitives.drawButtonFramed(shapes, quaternaryBtnRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 14f, p4)
        UiIcons.drawRetryIcon(shapes, quaternaryBtnRect.x + btnW * 0.5f, btnY + btnH * 0.5f, GameUiPalette.TEXT_PRIMARY, 1.12f)

        val sBg = GameUiPrimitives.drawButtonFramed(shapes, secondaryBtnRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 14f, p2)
        UiIcons.drawSettingsGearIcon(shapes, secondaryBtnRect.x + btnW * 0.5f, btnY + btnH * 0.5f, GameUiPalette.TEXT_PRIMARY, sBg, 1.08f)

        val hBg = GameUiPrimitives.drawButtonFramed(shapes, tertiaryBtnRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_DANGER, 14f, p3)
        UiIcons.drawHomeIcon(shapes, tertiaryBtnRect.x + btnW * 0.5f, btnY + btnH * 0.5f, GameUiPalette.ACCENT_DANGER, hBg, 1.08f)
        shapes.end()

        batch.begin()
        val font = sprites.uiFont
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MISSION PAUSED", centerX, top - 48f, 0.72f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "STAGE ${hud.stageNumber}  |  SCORE ${hud.score}", centerX, top - 96f, 0.46f, GameUiPalette.TEXT_SECONDARY)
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
        pressActive: Boolean,
        pressX: Float,
        pressY: Float,
    ) {
        cardRect.set(centerX - 210f, bottomY + 115f, 420f, 294f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, GameUiPalette.ACCENT_SUCCESS)

        val top = cardRect.y + cardRect.h
        val nextW = UiControlSpecs.STAGE_CLEAR_NEXT_W
        val nextH = UiControlSpecs.STAGE_CLEAR_NEXT_H
        primaryBtnRect.set(centerX - nextW * 0.5f, cardRect.y + 34f, nextW, nextH)
        val pressed = isRectPressed(primaryBtnRect, pressActive, pressX, pressY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFramed(shapes, primaryBtnRect, GameUiPalette.ACCENT_SUCCESS, GameUiPalette.ACCENT_SUCCESS, 14f, pressed)
        UiIcons.drawNextStageIcon(shapes, centerX, primaryBtnRect.y + nextH * 0.5f, GameUiPalette.BG_CANVAS, 1.24f)
        shapes.end()

        batch.begin()
        val font = sprites.uiFont
        GameUiPrimitives.drawCenteredText(batch, font, layout, "STAGE ${hud.stageNumber} CLEAR!", centerX, top - 46f, 0.74f, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "CLEAR BONUS: +${hud.stageClearBonus}", centerX, top - 104f, 0.50f, GameUiPalette.ACCENT_WARN)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "TOTAL SCORE: ${hud.score}", centerX, top - 148f, 0.50f, GameUiPalette.TEXT_PRIMARY)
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
        pressActive: Boolean,
        pressX: Float,
        pressY: Float,
    ) {
        cardRect.set(centerX - 210f, bottomY + 112f, 420f, 300f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, GameUiPalette.ACCENT_DANGER)

        val top = cardRect.y + cardRect.h
        val btnW = UiControlSpecs.GAME_OVER_BTN_W
        val btnH = UiControlSpecs.GAME_OVER_BTN_H
        val gap = 20f
        primaryBtnRect.set(centerX - btnW - gap * 0.5f, cardRect.y + 34f, btnW, btnH)
        secondaryBtnRect.set(centerX + gap * 0.5f, cardRect.y + 34f, btnW, btnH)

        val p1 = isRectPressed(primaryBtnRect, pressActive, pressX, pressY)
        val p2 = isRectPressed(secondaryBtnRect, pressActive, pressX, pressY)

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawButtonFramed(shapes, primaryBtnRect, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.ACCENT_PRIMARY, 14f, p1)
        UiIcons.drawRetryIcon(shapes, primaryBtnRect.x + btnW * 0.5f, primaryBtnRect.y + btnH * 0.5f, GameUiPalette.BG_CANVAS, 1.24f)

        val hBg = GameUiPrimitives.drawButtonFramed(shapes, secondaryBtnRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.BORDER_SUBTLE, 14f, p2)
        UiIcons.drawHomeIcon(shapes, secondaryBtnRect.x + btnW * 0.5f, secondaryBtnRect.y + btnH * 0.5f, GameUiPalette.TEXT_PRIMARY, hBg, 1.18f)
        shapes.end()

        batch.begin()
        val font = sprites.uiFont
        GameUiPrimitives.drawCenteredText(batch, font, layout, "MISSION FAILED", centerX, top - 46f, 0.76f, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "FINAL SCORE: ${hud.score}", centerX, top - 102f, 0.54f, GameUiPalette.TEXT_PRIMARY)
        val hiText = if (hud.isNewBest) "NEW BEST RECORD!" else "HIGH SCORE: ${hud.highScore}"
        val hiColor = if (hud.isNewBest) GameUiPalette.ACCENT_WARN else GameUiPalette.TEXT_SECONDARY
        GameUiPrimitives.drawCenteredText(batch, font, layout, hiText, centerX, top - 144f, 0.48f, hiColor)
        font.data.setScale(1f)
        batch.end()
    }

    private fun renderSettingsModal(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        settings: GameSettings,
        systemReducedMotion: Boolean,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        centerX: Float,
        pressActive: Boolean,
        pressX: Float,
        pressY: Float,
    ) {
        val cardW = UiControlSpecs.SETTINGS_CARD_W
        val cardH = UiControlSpecs.SETTINGS_CARD_H
        cardRect.set(centerX - cardW * 0.5f, bottomY + (worldH - cardH) * 0.5f, cardW, cardH)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect)

        // Two-column grid so every row keeps a non-overlapping >= 64u (48dp on Pixel_10) hit target
        val top = cardRect.y + cardRect.h
        val rowW = UiControlSpecs.SETTINGS_ROW_W
        val rowH = UiControlSpecs.SETTINGS_ROW_H
        val pitch = UiControlSpecs.SETTINGS_ROW_PITCH
        val colGap = UiControlSpecs.SETTINGS_COL_GAP
        val leftColX = centerX - colGap * 0.5f - rowW
        val rightColX = centerX + colGap * 0.5f
        val r1Y = top - 122f
        val r2Y = r1Y - pitch
        val r3Y = r2Y - pitch
        sfxRowRect.set(leftColX, r1Y, rowW, rowH)
        musicRowRect.set(rightColX, r1Y, rowW, rowH)
        hapticsRowRect.set(leftColX, r2Y, rowW, rowH)
        autoFireRowRect.set(rightColX, r2Y, rowW, rowH)
        defaultModeRowRect.set(leftColX, r3Y, rowW, rowH)
        reducedMotionRowRect.set(rightColX, r3Y, rowW, rowH)

        // Centered icon-only footer buttons: [ TRASH ]  [ INFO ]  [ CHECK ]
        val footerY = top - 350f
        val footerH = UiControlSpecs.SETTINGS_FOOTER_H
        val resetW = UiControlSpecs.SETTINGS_RESET_W
        val aboutW = UiControlSpecs.SETTINGS_ABOUT_W
        val doneW = UiControlSpecs.SETTINGS_DONE_W
        val footerGap = 20f
        val footerTotal = resetW + aboutW + doneW + footerGap * 2f
        val footerStartX = centerX - footerTotal * 0.5f
        resetScoresBtnRect.set(footerStartX, footerY, resetW, footerH)
        aboutBtnRect.set(footerStartX + resetW + footerGap, footerY, aboutW, footerH)
        closeSubModalBtnRect.set(footerStartX + resetW + aboutW + footerGap * 2f, footerY, doneW, footerH)

        val sysRm = systemReducedMotion
        val rmActive = settings.reducedMotion || sysRm

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Setting rows with leading vector icons and visual pill toggles
        drawSettingRowCard(shapes, sfxRowRect, pressActive, pressX, pressY)
        UiIcons.drawSpeakerIcon(shapes, sfxRowRect.x + 26f, sfxRowRect.y + rowH * 0.5f, if (settings.soundEnabled) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY, !settings.soundEnabled, 1.0f)
        UiIcons.drawToggleSwitch(shapes, sfxRowRect.x + rowW - 14f, sfxRowRect.y + rowH * 0.5f, settings.soundEnabled)

        drawSettingRowCard(shapes, musicRowRect, pressActive, pressX, pressY)
        val musicOn = settings.musicMode != MusicMode.OFF
        UiIcons.drawMusicIcon(shapes, musicRowRect.x + 26f, musicRowRect.y + rowH * 0.5f, if (musicOn) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY, !musicOn, 1.0f)
        if (!musicOn) {
            UiIcons.drawToggleSwitch(shapes, musicRowRect.x + rowW - 14f, musicRowRect.y + rowH * 0.5f, false)
        }

        val hapBg = drawSettingRowCard(shapes, hapticsRowRect, pressActive, pressX, pressY)
        UiIcons.drawHapticsIcon(shapes, hapticsRowRect.x + 26f, hapticsRowRect.y + rowH * 0.5f, if (settings.hapticsEnabled) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY, hapBg, settings.hapticsEnabled, 1.0f)
        UiIcons.drawToggleSwitch(shapes, hapticsRowRect.x + rowW - 14f, hapticsRowRect.y + rowH * 0.5f, settings.hapticsEnabled)

        drawSettingRowCard(shapes, autoFireRowRect, pressActive, pressX, pressY)
        UiIcons.drawFireActionIcon(shapes, autoFireRowRect.x + 26f, autoFireRowRect.y + rowH * 0.5f, if (settings.autoFire) GameUiPalette.ACCENT_WARN else GameUiPalette.TEXT_SECONDARY, GameUiPalette.ACCENT_WARN, settings.autoFire, 0.54f)
        UiIcons.drawToggleSwitch(shapes, autoFireRowRect.x + rowW - 14f, autoFireRowRect.y + rowH * 0.5f, settings.autoFire, GameUiPalette.ACCENT_WARN)

        drawSettingRowCard(shapes, defaultModeRowRect, pressActive, pressX, pressY)
        val wingmanDefault = settings.defaultPlayMode == PlayMode.WINGMAN
        UiIcons.drawPilotModeIcon(shapes, defaultModeRowRect.x + 26f, defaultModeRowRect.y + rowH * 0.5f, if (wingmanDefault) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.ACCENT_PRIMARY, wingmanDefault, 1.0f)

        drawSettingRowCard(shapes, reducedMotionRowRect, pressActive && !sysRm, pressX, pressY)
        UiIcons.drawMotionIcon(shapes, reducedMotionRowRect.x + 26f, reducedMotionRowRect.y + rowH * 0.5f, if (rmActive) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.TEXT_SECONDARY, rmActive, 1.0f)
        UiIcons.drawToggleSwitch(shapes, reducedMotionRowRect.x + rowW - 14f, reducedMotionRowRect.y + rowH * 0.5f, rmActive)

        // Footer icon buttons
        val resetBg = GameUiPrimitives.drawButtonFramed(
            shapes,
            resetScoresBtnRect,
            GameUiPalette.SURFACE_ELEVATED,
            GameUiPalette.ACCENT_DANGER,
            12f,
            isRectPressed(resetScoresBtnRect, pressActive, pressX, pressY),
        )
        UiIcons.drawTrashIcon(shapes, resetScoresBtnRect.x + resetW * 0.5f, footerY + footerH * 0.5f, GameUiPalette.ACCENT_DANGER, resetBg, 1.02f)

        val aboutBg = GameUiPrimitives.drawButtonFramed(
            shapes,
            aboutBtnRect,
            GameUiPalette.SURFACE_ELEVATED,
            GameUiPalette.BORDER_SUBTLE,
            12f,
            isRectPressed(aboutBtnRect, pressActive, pressX, pressY),
        )
        UiIcons.drawInfoIcon(shapes, aboutBtnRect.x + aboutW * 0.5f, footerY + footerH * 0.5f, GameUiPalette.TEXT_PRIMARY, aboutBg, 1.02f)

        GameUiPrimitives.drawButtonFramed(
            shapes,
            closeSubModalBtnRect,
            GameUiPalette.ACCENT_PRIMARY,
            GameUiPalette.ACCENT_PRIMARY,
            12f,
            isRectPressed(closeSubModalBtnRect, pressActive, pressX, pressY),
        )
        UiIcons.drawCheckIcon(shapes, closeSubModalBtnRect.x + doneW * 0.5f, footerY + footerH * 0.5f, GameUiPalette.BG_CANVAS, 1.12f)
        shapes.end()

        batch.begin()
        val font = sprites.uiFont
        GameUiPrimitives.drawCenteredText(batch, font, layout, "SETTINGS", centerX, top - 34f, 0.70f, GameUiPalette.TEXT_PRIMARY)

        drawSettingRowLabel(batch, font, sfxRowRect, "SOUND EFFECTS")
        drawSettingRowLabel(batch, font, musicRowRect, "MUSIC")
        if (settings.musicMode != MusicMode.OFF) {
            val musicLabel = if (settings.musicMode == MusicMode.FULL_ARCADE) "FULL ARCADE" else "AMIGA CLASSIC"
            GameUiPrimitives.drawRightText(
                batch,
                font,
                layout,
                musicLabel,
                musicRowRect.x + rowW - UiControlSpecs.SETTINGS_ROW_RIGHT_PAD,
                musicRowRect.y + rowH * 0.5f,
                UiControlSpecs.SETTINGS_ROW_VALUE_SCALE,
                GameUiPalette.ACCENT_PRIMARY,
            )
        }
        drawSettingRowLabel(batch, font, hapticsRowRect, "HAPTICS")
        drawSettingRowLabel(batch, font, autoFireRowRect, "AUTO-FIRE")
        drawSettingRowLabel(batch, font, defaultModeRowRect, "LAUNCH MODE")
        GameUiPrimitives.drawRightText(
            batch,
            font,
            layout,
            if (wingmanDefault) "+ AI WINGMAN" else "SOLO",
            defaultModeRowRect.x + rowW - UiControlSpecs.SETTINGS_ROW_RIGHT_PAD,
            defaultModeRowRect.y + rowH * 0.5f,
            UiControlSpecs.SETTINGS_ROW_VALUE_SCALE,
            if (wingmanDefault) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.ACCENT_PRIMARY,
        )
        drawSettingRowLabel(
            batch,
            font,
            reducedMotionRowRect,
            if (sysRm) "REDUCED MOTION (SYS)" else "REDUCED MOTION",
        )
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
        pressActive: Boolean,
        pressX: Float,
        pressY: Float,
    ) {
        val cardW = UiControlSpecs.CONFIRM_CARD_W
        cardRect.set(centerX - cardW * 0.5f, bottomY + 135f, cardW, 244f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect, GameUiPalette.ACCENT_DANGER)

        val top = cardRect.y + cardRect.h
        val btnW = UiControlSpecs.CONFIRM_BTN_W
        val btnH = UiControlSpecs.CONFIRM_BTN_H
        val gap = 24f
        confirmResetYesRect.set(centerX - btnW - gap * 0.5f, cardRect.y + 30f, btnW, btnH)
        confirmResetCancelRect.set(centerX + gap * 0.5f, cardRect.y + 30f, btnW, btnH)

        val pYes = isRectPressed(confirmResetYesRect, pressActive, pressX, pressY)
        val pCancel = isRectPressed(confirmResetCancelRect, pressActive, pressX, pressY)

        val font = sprites.uiFont
        val btnLabelScale = UiControlSpecs.CONFIRM_BTN_LABEL_SCALE
        val btnIconGap = UiControlSpecs.CONFIRM_BTN_ICON_GAP
        val resetIconW = 20f
        val cancelIconW = 18f
        font.data.setScale(btnLabelScale)
        layout.setText(font, "RESET")
        val resetLabelW = layout.width
        layout.setText(font, "CANCEL")
        val cancelLabelW = layout.width
        val resetGroupW = resetIconW + btnIconGap + resetLabelW
        val cancelGroupW = cancelIconW + btnIconGap + cancelLabelW
        val resetStartX = confirmResetYesRect.x + (btnW - resetGroupW) * 0.5f
        val cancelStartX = confirmResetCancelRect.x + (btnW - cancelGroupW) * 0.5f
        val btnCenterY = confirmResetYesRect.y + btnH * 0.5f

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        val yesBg = GameUiPrimitives.drawButtonFramed(shapes, confirmResetYesRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_DANGER, 14f, pYes)
        UiIcons.drawTrashIcon(shapes, resetStartX + resetIconW * 0.5f, btnCenterY, GameUiPalette.ACCENT_DANGER, yesBg, 0.90f)

        GameUiPrimitives.drawButtonFramed(shapes, confirmResetCancelRect, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.ACCENT_PRIMARY, 14f, pCancel)
        UiIcons.drawCloseIcon(shapes, cancelStartX + cancelIconW * 0.5f, btnCenterY, GameUiPalette.BG_CANVAS, 0.90f)
        shapes.end()

        batch.begin()
        GameUiPrimitives.drawCenteredText(batch, font, layout, "RESET HIGH SCORES?", centerX, top - 48f, UiControlSpecs.CONFIRM_TITLE_SCALE, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Clears all Wasp-9 & Duster-4 records.", centerX, top - 102f, UiControlSpecs.CONFIRM_BODY_SCALE, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, "RESET", resetStartX + resetIconW + btnIconGap, btnCenterY, btnLabelScale, GameUiPalette.ACCENT_DANGER)
        GameUiPrimitives.drawLeftText(batch, font, layout, "CANCEL", cancelStartX + cancelIconW + btnIconGap, btnCenterY, btnLabelScale, GameUiPalette.BG_CANVAS)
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
        pressActive: Boolean,
        pressX: Float,
        pressY: Float,
    ) {
        val cardW = UiControlSpecs.ABOUT_CARD_W
        cardRect.set(centerX - cardW * 0.5f, bottomY + 70f, cardW, 398f)
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, cardRect)

        val top = cardRect.y + cardRect.h
        val btnW = UiControlSpecs.ABOUT_BTN_W
        val btnH = UiControlSpecs.ABOUT_BTN_H
        val gap = 22f
        aboutRateBtnRect.set(centerX - btnW - gap * 0.5f, cardRect.y + 24f, btnW, btnH)
        closeSubModalBtnRect.set(centerX + gap * 0.5f, cardRect.y + 24f, btnW, btnH)

        val pRate = isRectPressed(aboutRateBtnRect, pressActive, pressX, pressY)
        val pBack = isRectPressed(closeSubModalBtnRect, pressActive, pressX, pressY)

        val font = sprites.uiFont
        val rateLabelScale = UiControlSpecs.ABOUT_BTN_LABEL_SCALE
        val rateIconGap = UiControlSpecs.ABOUT_BTN_ICON_GAP
        val rateIconW = 22f
        font.data.setScale(rateLabelScale)
        layout.setText(font, "RATE")
        val rateGroupW = rateIconW + rateIconGap + layout.width
        val rateStartX = aboutRateBtnRect.x + (btnW - rateGroupW) * 0.5f
        val rateCenterY = aboutRateBtnRect.y + btnH * 0.5f

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        val pillW = UiControlSpecs.ABOUT_TRUST_PILL_W
        GameUiPrimitives.drawRoundedRectFilled(shapes, centerX - pillW * 0.5f, top - 270f, pillW, 34f, 17f, GameUiPalette.SURFACE_ELEVATED)

        GameUiPrimitives.drawButtonFramed(shapes, aboutRateBtnRect, GameUiPalette.SURFACE_ELEVATED, GameUiPalette.ACCENT_WARN, 14f, pRate)
        UiIcons.drawStarIcon(shapes, rateStartX + rateIconW * 0.5f, rateCenterY, GameUiPalette.ACCENT_WARN, 0.88f)

        GameUiPrimitives.drawButtonFramed(shapes, closeSubModalBtnRect, GameUiPalette.ACCENT_PRIMARY, GameUiPalette.ACCENT_PRIMARY, 14f, pBack)
        UiIcons.drawBackArrowIcon(shapes, closeSubModalBtnRect.x + btnW * 0.5f, closeSubModalBtnRect.y + btnH * 0.5f, GameUiPalette.BG_CANVAS, 1.12f)
        shapes.end()

        batch.begin()
        batch.setColor(1f, 1f, 1f, 1f)
        batch.draw(sprites.happyPuppyLogo, centerX - 52f, top - 144f, 104f, 104f)

        GameUiPrimitives.drawCenteredText(batch, font, layout, "CHOPPER & BUGGY", centerX, top - 172f, 0.68f, GameUiPalette.TEXT_PRIMARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "v${buildInfo.versionName} (${buildInfo.versionCode})  |  Happy Puppy Apps", centerX, top - 208f, UiControlSpecs.ABOUT_VERSION_SCALE, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "Offline - Ad-free - No data collected", centerX, top - 253f, UiControlSpecs.ABOUT_TRUST_SCALE, GameUiPalette.ACCENT_SUCCESS)
        GameUiPrimitives.drawCenteredText(batch, font, layout, "16-Bit Air-Ground Arcade Action  |  MIT License", centerX, top - 304f, UiControlSpecs.ABOUT_FOOTER_SCALE, GameUiPalette.TEXT_SECONDARY)
        GameUiPrimitives.drawLeftText(batch, font, layout, "RATE", rateStartX + rateIconW + rateIconGap, rateCenterY, rateLabelScale, GameUiPalette.ACCENT_WARN)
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
        systemReducedMotion: Boolean = buildInfo.systemReducedMotion,
    ) {
        when (subModal) {
            SubModal.HOW_TO_PLAY -> {
                if (closeSubModalBtnRect.containsPadded(wx, wy)) {
                    onClickSfx()
                    subModal = SubModal.NONE
                }
                return
            }
            SubModal.ABOUT -> {
                if (aboutRateBtnRect.containsPadded(wx, wy)) {
                    onClickSfx()
                    onRateApp()
                } else if (closeSubModalBtnRect.containsPadded(wx, wy)) {
                    onClickSfx()
                    subModal = SubModal.SETTINGS
                }
                return
            }
            SubModal.CONFIRM_RESET -> {
                if (confirmResetCancelRect.containsPadded(wx, wy)) {
                    onClickSfx()
                    subModal = SubModal.SETTINGS
                } else if (confirmResetYesRect.containsPadded(wx, wy)) {
                    onClickSfx()
                    onResetScores()
                    subModal = SubModal.SETTINGS
                }
                return
            }
            SubModal.SETTINGS -> {
                when {
                    sfxRowRect.containsPadded(wx, wy) -> { onClickSfx(); onToggleSfx() }
                    musicRowRect.containsPadded(wx, wy) -> { onClickSfx(); onCycleMusic() }
                    hapticsRowRect.containsPadded(wx, wy) -> { onClickSfx(); onToggleHaptics() }
                    autoFireRowRect.containsPadded(wx, wy) -> { onClickSfx(); onToggleAutoFire() }
                    defaultModeRowRect.containsPadded(wx, wy) -> { onClickSfx(); onToggleDefaultMode() }
                    reducedMotionRowRect.containsPadded(wx, wy) -> {
                        if (!systemReducedMotion) {
                            onClickSfx()
                            onToggleReducedMotion()
                        }
                    }
                    resetScoresBtnRect.containsPadded(wx, wy) -> { onClickSfx(); subModal = SubModal.CONFIRM_RESET }
                    aboutBtnRect.containsPadded(wx, wy) -> { onClickSfx(); subModal = SubModal.ABOUT }
                    closeSubModalBtnRect.containsPadded(wx, wy) -> { onClickSfx(); subModal = SubModal.NONE }
                }
                return
            }
            SubModal.NONE -> {}
        }

        when (phase) {
            GamePhase.READY -> {
                when {
                    heliCardRect.containsPadded(wx, wy) -> {
                        onClickSfx()
                        selectedVehicle = VehicleType.HELICOPTER
                        onSelectVehicle(VehicleType.HELICOPTER)
                    }
                    buggyCardRect.containsPadded(wx, wy) -> {
                        onClickSfx()
                        selectedVehicle = VehicleType.BUGGY
                        onSelectVehicle(VehicleType.BUGGY)
                    }
                    modeToggleRect.containsPadded(wx, wy) -> {
                        onClickSfx()
                        selectedMode = if (selectedMode == PlayMode.SOLO) PlayMode.WINGMAN else PlayMode.SOLO
                    }
                    launchBtnRect.containsPadded(wx, wy) -> {
                        onClickSfx()
                        onLaunchMission(selectedVehicle, selectedMode)
                    }
                    howToBtnRect.containsPadded(wx, wy) -> {
                        onClickSfx()
                        subModal = SubModal.HOW_TO_PLAY
                    }
                    settingsBtnRect.containsPadded(wx, wy) -> {
                        onClickSfx()
                        subModal = SubModal.SETTINGS
                    }
                }
            }
            GamePhase.PAUSED -> {
                when {
                    primaryBtnRect.containsPadded(wx, wy) -> { onClickSfx(); onResume() }
                    quaternaryBtnRect.containsPadded(wx, wy) -> { onClickSfx(); onRetry() }
                    secondaryBtnRect.containsPadded(wx, wy) -> { onClickSfx(); subModal = SubModal.SETTINGS }
                    tertiaryBtnRect.containsPadded(wx, wy) -> { onClickSfx(); onReturnToTitle() }
                }
            }
            GamePhase.STAGE_CLEAR -> {
                if (primaryBtnRect.containsPadded(wx, wy)) {
                    onClickSfx()
                    onNextStage()
                }
            }
            GamePhase.GAME_OVER -> {
                when {
                    primaryBtnRect.containsPadded(wx, wy) -> { onClickSfx(); onRetry() }
                    secondaryBtnRect.containsPadded(wx, wy) -> { onClickSfx(); onReturnToTitle() }
                }
            }
            else -> {}
        }
    }

    private fun isRectPressed(rect: HitRect, pressActive: Boolean, pressX: Float, pressY: Float): Boolean =
        pressActive && rect.containsPadded(pressX, pressY)

    private fun drawSettingRowCard(
        shapes: ShapeRenderer,
        rect: HitRect,
        pressActive: Boolean,
        pressX: Float,
        pressY: Float,
    ): Color = GameUiPrimitives.drawButtonFramed(
        shapes = shapes,
        rect = rect,
        bg = GameUiPalette.SURFACE_ELEVATED,
        borderColor = GameUiPalette.BORDER_SUBTLE,
        radius = 10f,
        pressed = isRectPressed(rect, pressActive, pressX, pressY),
    )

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

    private fun drawSettingRowLabel(
        batch: SpriteBatch,
        font: com.badlogic.gdx.graphics.g2d.BitmapFont,
        rect: HitRect,
        label: String,
        scale: Float = UiControlSpecs.SETTINGS_ROW_LABEL_SCALE,
    ) {
        GameUiPrimitives.drawLeftText(
            batch,
            font,
            layout,
            label,
            rect.x + UiControlSpecs.SETTINGS_ROW_LABEL_X_OFFSET,
            rect.y + rect.h * 0.5f,
            scale,
            GameUiPalette.TEXT_PRIMARY,
        )
    }
}
