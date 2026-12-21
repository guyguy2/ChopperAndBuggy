package com.happypuppy.chopperandbuggy

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.happypuppy.chopperandbuggy.audio.CombatAudioController
import com.happypuppy.chopperandbuggy.data.GameRepository
import com.happypuppy.chopperandbuggy.input.CombatInputController
import com.happypuppy.chopperandbuggy.render.CombatRenderer
import com.happypuppy.chopperandbuggy.render.CombatSprites
import com.happypuppy.chopperandbuggy.render.ParallaxRenderer
import com.happypuppy.chopperandbuggy.sim.CombatConstants
import com.happypuppy.chopperandbuggy.sim.CombatEngine
import com.happypuppy.chopperandbuggy.sim.CombatEvent
import com.happypuppy.chopperandbuggy.sim.GamePhase
import com.happypuppy.chopperandbuggy.sim.MusicMode
import com.happypuppy.chopperandbuggy.sim.PlayMode
import com.happypuppy.chopperandbuggy.sim.SafeAreaBounds
import com.happypuppy.chopperandbuggy.sim.SafeAreaInsets
import com.happypuppy.chopperandbuggy.sim.SoundCue
import com.happypuppy.chopperandbuggy.sim.UiControlSpecs
import com.happypuppy.chopperandbuggy.sim.VehicleType
import com.happypuppy.chopperandbuggy.ui.AppBuildInfo
import com.happypuppy.chopperandbuggy.ui.CombatHudAndModals
import com.happypuppy.chopperandbuggy.ui.GameUiPalette
import com.happypuppy.chopperandbuggy.ui.StartupSplashController
import com.happypuppy.chopperandbuggy.ui.SubModal
import kotlin.math.sin

/**
 * Thin libGDX ApplicationAdapter coordinating pure-Kotlin CombatEngine,
 * allocation-free rendering, pointer-isolated multi-touch input, audio, and Option A UI.
 */
class ChopperAndBuggyGdxGame(
    private val buildInfo: AppBuildInfo,
    private val onRateApp: () -> Unit = {},
    private val onFirstFrameRendered: () -> Unit = {},
    private val onReadSafeAreaInsets: (SafeAreaInsets) -> Unit = {},
) : ApplicationAdapter() {
    private lateinit var viewport: ExtendViewport
    private lateinit var batch: SpriteBatch
    private lateinit var shapes: ShapeRenderer

    private lateinit var repository: GameRepository
    private lateinit var engine: CombatEngine
    private lateinit var sprites: CombatSprites
    private lateinit var parallax: ParallaxRenderer
    private lateinit var renderer: CombatRenderer
    private lateinit var inputController: CombatInputController
    private lateinit var audio: CombatAudioController
    private lateinit var hudModals: CombatHudAndModals
    private lateinit var splash: StartupSplashController

    private val eventScratch = ArrayList<CombatEvent>(16)
    private val safeAreaInsetsScratch = SafeAreaInsets()
    private val safeAreaBoundsScratch = SafeAreaBounds()
    private val onSpawnSparks: (Float, Float) -> Unit = { sx, sy ->
        renderer.spawnBurstSparks(sx, sy, 8)
    }
    private var firstFrameSignaled = false
    private var lastScoreRecorded = 0
    private var scorePersistenceInvalidated = false

    override fun create() {
        viewport = ExtendViewport(CombatConstants.WORLD_W, CombatConstants.WORLD_H)
        batch = SpriteBatch()
        shapes = ShapeRenderer()

        repository = GameRepository()
        engine = CombatEngine(seed = 1988L)
        sprites = CombatSprites()
        parallax = ParallaxRenderer(sprites)
        renderer = CombatRenderer(sprites, parallax)
        inputController = CombatInputController(viewport)
        audio = CombatAudioController()
        splash = StartupSplashController()
        hudModals = CombatHudAndModals(sprites, buildInfo).apply {
            selectedVehicle = repository.profile.lastVehicle
            selectedMode = repository.profile.settings.defaultPlayMode
        }

        Gdx.input.setCatchKey(Input.Keys.BACK, true)
        Gdx.input.inputProcessor = inputController

        wireInputCallbacks()
    }

    private fun wireInputCallbacks() {
        inputController.isGameplayControlsActive = {
            !splash.isActive &&
                hudModals.subModal == SubModal.NONE &&
                engine.sim.phase == GamePhase.PLAYING
        }
        inputController.isSplashActive = { splash.isActive }

        inputController.onPauseRequested = {
            if (!splash.isActive && hudModals.subModal == SubModal.NONE) {
                if (engine.sim.phase == GamePhase.PLAYING) {
                    persistScoreIfHigher()
                    engine.pause()
                    audio.stopRotorLoop()
                } else if (engine.sim.phase == GamePhase.PAUSED) {
                    engine.resume()
                }
            }
        }

        inputController.onBackRequested = {
            when {
                splash.isActive -> splash.skip()
                hudModals.subModal == SubModal.CONFIRM_RESET || hudModals.subModal == SubModal.ABOUT -> {
                    hudModals.subModal = SubModal.SETTINGS
                }
                hudModals.subModal != SubModal.NONE -> {
                    hudModals.subModal = SubModal.NONE
                }
                engine.sim.phase == GamePhase.PLAYING -> {
                    persistScoreIfHigher()
                    engine.pause()
                    audio.stopRotorLoop()
                }
                engine.sim.phase == GamePhase.PAUSED -> {
                    engine.resume()
                }
                engine.sim.phase == GamePhase.STAGE_CLEAR -> {
                    persistScoreIfHigher()
                    audio.stopRotorLoop()
                    engine.returnToReady()
                    lastScoreRecorded = 0
                    scorePersistenceInvalidated = false
                }
                engine.sim.phase == GamePhase.GAME_OVER -> {
                    persistScoreIfHigher()
                    engine.returnToReady()
                    lastScoreRecorded = 0
                    scorePersistenceInvalidated = false
                }
                engine.sim.phase == GamePhase.READY -> {
                    Gdx.app.exit()
                }
            }
        }

        inputController.onModalTap = { wx, wy ->
            if (splash.isActive) {
                splash.skip()
            } else {
                hudModals.handleTap(
                    wx = wx,
                    wy = wy,
                    phase = engine.sim.phase,
                    onClickSfx = { audio.playCue(SoundCue.UI_CLICK, repository.profile.settings) },
                    onLaunchMission = { vehicle, mode ->
                        lastScoreRecorded = 0
                        scorePersistenceInvalidated = false
                        audio.resetShake()
                        repository.setLastVehicle(vehicle)
                        val hi = repository.profile.highScores.getFor(vehicle, mode)
                        engine.startMission(vehicle, mode, existingHighScore = hi, seed = System.nanoTime())
                    },
                    onResume = { engine.resume() },
                    onNextStage = { engine.nextStage() },
                    onRetry = {
                        persistScoreIfHigher()
                        lastScoreRecorded = 0
                        scorePersistenceInvalidated = false
                        audio.resetShake()
                        val hi = repository.profile.highScores.getFor(hudModals.selectedVehicle, hudModals.selectedMode)
                        engine.startMission(hudModals.selectedVehicle, hudModals.selectedMode, existingHighScore = hi, seed = System.nanoTime())
                    },
                    onReturnToTitle = {
                        persistScoreIfHigher()
                        audio.stopRotorLoop()
                        engine.returnToReady()
                        lastScoreRecorded = 0
                        scorePersistenceInvalidated = false
                    },
                    onToggleSfx = {
                        repository.updateSettings { it.copy(soundEnabled = !it.soundEnabled) }
                    },
                    onCycleMusic = {
                        repository.updateSettings { s ->
                            val next = when (s.musicMode) {
                                MusicMode.FULL_ARCADE -> MusicMode.AMIGA_CLASSIC
                                MusicMode.AMIGA_CLASSIC -> MusicMode.OFF
                                MusicMode.OFF -> MusicMode.FULL_ARCADE
                            }
                            s.copy(musicMode = next)
                        }
                    },
                    onToggleHaptics = {
                        repository.updateSettings { it.copy(hapticsEnabled = !it.hapticsEnabled) }
                    },
                    onToggleAutoFire = {
                        repository.updateSettings { it.copy(autoFire = !it.autoFire) }
                    },
                    onToggleDefaultMode = {
                        repository.updateSettings { s ->
                            val next = if (s.defaultPlayMode == PlayMode.SOLO) PlayMode.WINGMAN else PlayMode.SOLO
                            hudModals.selectedMode = next
                            s.copy(defaultPlayMode = next)
                        }
                    },
                    onToggleReducedMotion = {
                        repository.updateSettings { it.copy(reducedMotion = !it.reducedMotion) }
                    },
                    systemReducedMotion = buildInfo.systemReducedMotionProvider(),
                    onResetScores = {
                        repository.resetHighScores()
                        lastScoreRecorded = engine.sim.score
                        scorePersistenceInvalidated = true
                    },
                    onSelectVehicle = { vehicle ->
                        repository.setLastVehicle(vehicle)
                    },
                    onRateApp = onRateApp,
                )
            }
        }
    }

    override fun render() {
        val rawDt = Gdx.graphics.deltaTime
        val settings = repository.profile.settings
        val systemReducedMotion = buildInfo.systemReducedMotionProvider()
        val effectiveReducedMotion = settings.reducedMotion || systemReducedMotion

        if (splash.isActive) {
            splash.step(rawDt, reducedMotion = effectiveReducedMotion)
        }
        if ((!splash.isActive || splash.isRevealingUnderlying) && engine.sim.phase == GamePhase.INTRO) {
            engine.finishIntro()
        }

        val worldW = viewport.worldWidth
        val worldH = viewport.worldHeight
        val leftX = (CombatConstants.WORLD_W - worldW) * 0.5f
        val bottomY = (CombatConstants.WORLD_H - worldH) * 0.5f
        val rightX = leftX + worldW
        val topY = bottomY + worldH

        onReadSafeAreaInsets(safeAreaInsetsScratch)
        val safeBounds = UiControlSpecs.computeSafeAreaBounds(
            leftX = leftX,
            bottomY = bottomY,
            worldW = worldW,
            worldH = worldH,
            screenW = viewport.screenWidth.toFloat(),
            screenH = viewport.screenHeight.toFloat(),
            insets = safeAreaInsetsScratch,
            out = safeAreaBoundsScratch,
        )

        inputController.updateLayout(safeBounds.leftX, safeBounds.rightX, safeBounds.bottomY, safeBounds.topY)

        if (!splash.isActive && hudModals.subModal == SubModal.NONE && engine.sim.phase == GamePhase.PLAYING) {
            val inputFrame = inputController.sampleInput(settings.autoFire)
            engine.update(rawDt, inputFrame)
            renderer.stepParticles(rawDt.coerceIn(0f, CombatConstants.MAX_RAW_DT))
            eventScratch.clear()
            engine.drainEvents(eventScratch)
            audio.processEvents(
                events = eventScratch,
                settings = settings,
                effectiveReducedMotion = effectiveReducedMotion,
                onSpawnSparks = onSpawnSparks,
            )
            if (engine.sim.phase != GamePhase.PLAYING) {
                persistScoreIfHigher()
            }
        }

        val isPlayingActive = !splash.isActive && hudModals.subModal == SubModal.NONE && engine.sim.phase == GamePhase.PLAYING
        if (isPlayingActive) {
            audio.stepShake(rawDt, effectiveReducedMotion)
        } else if (engine.sim.phase == GamePhase.READY || engine.sim.phase == GamePhase.INTRO) {
            audio.resetShake()
        }

        val heliActive = engine.sim.player.vehicle == VehicleType.HELICOPTER ||
            (engine.sim.wingman.active && engine.sim.wingman.vehicle == VehicleType.HELICOPTER && engine.sim.wingman.isOperational)
        val bossOrGoose = engine.sim.boss.active || (engine.sim.goose.active && engine.sim.goose.warningTimer <= 0f)
        audio.syncState(
            phase = engine.sim.phase,
            helicopterActive = heliActive,
            bossOrGooseActive = bossOrGoose,
            settings = settings,
            splashActive = splash.isActive,
        )

        // Apply camera trauma shake only during active PLAYING frames
        val cam = viewport.camera
        val shakeMag = if (isPlayingActive) audio.shakeTrauma * audio.shakeTrauma * 9f else 0f
        val shakeX = if (shakeMag > 0.05f) sin(engine.sim.stageClock * 65f) * shakeMag else 0f
        val shakeY = if (shakeMag > 0.05f) sin(engine.sim.stageClock * 83f) * shakeMag else 0f
        cam.position.set(CombatConstants.WORLD_W * 0.5f + shakeX, CombatConstants.WORLD_H * 0.5f + shakeY, 0f)
        cam.update()

        Gdx.gl.glClearColor(GameUiPalette.BG_CANVAS.r, GameUiPalette.BG_CANVAS.g, GameUiPalette.BG_CANVAS.b, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

        batch.projectionMatrix = cam.combined
        shapes.projectionMatrix = cam.combined

        val showWorldEntities = engine.sim.phase != GamePhase.INTRO && engine.sim.phase != GamePhase.READY
        renderer.render(
            batch = batch,
            shapes = shapes,
            sim = engine.sim,
            leftX = leftX,
            bottomY = bottomY,
            worldW = worldW,
            worldH = worldH,
            reducedMotion = effectiveReducedMotion,
            drawEntities = showWorldEntities,
        )

        if (!splash.isActive && hudModals.subModal == SubModal.NONE) {
            inputController.renderControls(
                shapes = shapes,
                phase = engine.sim.phase,
                vehicle = engine.sim.player.vehicle,
                autoFire = settings.autoFire,
                focusActive = engine.sim.player.focusing,
            )
        }

        hudModals.render(
            batch = batch,
            shapes = shapes,
            hud = engine.hudSnapshot,
            settings = settings,
            highScores = repository.profile.highScores,
            splash = splash,
            pauseBtnRect = inputController.pauseButtonRect,
            leftX = leftX,
            bottomY = bottomY,
            worldW = worldW,
            worldH = worldH,
            systemReducedMotion = systemReducedMotion,
            pausePressed = inputController.pauseTouchHeld,
            modalPressActive = inputController.modalPressActive,
            modalPressX = inputController.modalPressX,
            modalPressY = inputController.modalPressY,
            safeLeft = safeBounds.leftX,
            safeRight = safeBounds.rightX,
            safeTop = safeBounds.topY,
        )

        if (!firstFrameSignaled) {
            firstFrameSignaled = true
            onFirstFrameRendered()
        }
    }

    override fun resize(width: Int, height: Int) {
        viewport.update(width, height, true)
    }

    override fun pause() {
        persistScoreIfHigher()
        inputController.resetActiveTouches()
        inputController.resetKeyboardState()
        audio.stopAllLoopsAndMusic()
        if (engine.sim.phase == GamePhase.PLAYING) {
            engine.pause()
        }
    }

    override fun dispose() {
        persistScoreIfHigher()
        audio.dispose()
        sprites.dispose()
        batch.dispose()
        shapes.dispose()
    }

    private fun persistScoreIfHigher() {
        val phase = engine.sim.phase
        if (scorePersistenceInvalidated || phase == GamePhase.READY || phase == GamePhase.INTRO) return
        if (engine.sim.score > lastScoreRecorded) {
            repository.recordScore(engine.sim.player.vehicle, engine.sim.playMode, engine.sim.score)
            lastScoreRecorded = engine.sim.score
        }
    }
}
