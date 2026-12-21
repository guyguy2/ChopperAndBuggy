package com.happypuppy.chopperandbuggy.sim

import com.happypuppy.chopperandbuggy.ui.StartupSplashController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CombatSimulationTest {
    @Test
    fun fixedTimestepSimulationIsDeterministicWithIdenticalSeedAndInputs() {
        val engA = CombatEngine(9999L)
        val engB = CombatEngine(9999L)
        engA.startMission(VehicleType.HELICOPTER, PlayMode.WINGMAN, seed = 9999L)
        engB.startMission(VehicleType.HELICOPTER, PlayMode.WINGMAN, seed = 9999L)

        repeat(360) { i ->
            val input = InputFrame(
                moveX = if (i % 60 < 30) 0.6f else -0.4f,
                moveY = if (i % 40 < 20) 0.5f else -0.5f,
                fireHeld = true,
                secondaryHeld = i % 90 < 30,
                secondaryJustPressed = i % 90 == 0,
            )
            engA.update(0.02f, input)
            engB.update(0.02f, input)
        }

        assertEquals(engA.sim.score, engB.sim.score)
        assertEquals(engA.sim.player.x, engB.sim.player.x, 0.0001f)
        assertEquals(engA.sim.player.y, engB.sim.player.y, 0.0001f)
        assertEquals(engA.sim.enemies.size, engB.sim.enemies.size)
        assertEquals(engA.sim.scrollOffset, engB.sim.scrollOffset, 0.0001f)
    }

    @Test
    fun engineClampsDtAndPauseBlocksSimulationProgress() {
        val eng = CombatEngine(123L)
        eng.startMission(VehicleType.HELICOPTER, PlayMode.SOLO, seed = 123L)
        // Massive raw dt (2.0 s) is clamped to MAX_RAW_DT (0.05 s -> max 3 substeps)
        eng.update(2.0f, InputFrame(moveX = 1f))
        assertTrue("Clamped dt should advance <= 0.05 s", eng.sim.stageClock <= 0.051f)

        val clockBeforePause = eng.sim.stageClock
        assertTrue(eng.pause())
        assertEquals(GamePhase.PAUSED, eng.hudSnapshot.phase)
        eng.update(0.5f, InputFrame(moveX = 1f, fireHeld = true))
        assertEquals(clockBeforePause, eng.sim.stageClock, 0.0001f)
        assertTrue(eng.resume())
        assertEquals(GamePhase.PLAYING, eng.hudSnapshot.phase)
    }

    @Test
    fun playerHitClearsNearbyBulletsStepsWeaponDownAndTriggersGameOverAtZeroLives() {
        val sim = CombatSimulation(501L)
        sim.startMission(VehicleType.HELICOPTER, PlayMode.SOLO)
        sim.player.respawnInvulnTimer = 0f
        sim.player.weaponLevel = 3

        // Enemy bullet right near spawn (within 140 u) and far bullet (> 140 u)
        sim.projectiles.add(ProjectileEntity(fromPlayer = false, x = 200f, y = 260f, vx = -100f, vy = 0f, damage = 1f))
        sim.projectiles.add(ProjectileEntity(fromPlayer = false, x = 500f, y = 260f, vx = -100f, vy = 0f, damage = 1f))

        sim.hitPlayer()
        assertEquals(2, sim.lives)
        assertEquals(2, sim.player.weaponLevel)
        assertEquals(CombatConstants.RESPAWN_INVULN_SEC, sim.player.respawnInvulnTimer, 0.01f)
        assertTrue("Nearby bullets cleared around spawn", sim.projectiles.none { !it.fromPlayer && it.x < 290f })
        assertTrue("Far bullets remain", sim.projectiles.any { !it.fromPlayer && it.x >= 490f })

        // Lose remaining 2 lives -> GAME_OVER
        sim.player.respawnInvulnTimer = 0f
        sim.hitPlayer()
        assertEquals(1, sim.lives)
        sim.player.respawnInvulnTimer = 0f
        sim.hitPlayer()
        assertEquals(0, sim.lives)
        assertEquals(GamePhase.GAME_OVER, sim.phase)
    }

    @Test
    fun saveCodecRoundTripsAndRecoversSafelyFromCorruption() {
        val original = SavedProfile(
            highScores = HighScoreTable(heliSolo = 12300, heliWingman = 45000, buggySolo = 9800, buggyWingman = 22100),
            settings = GameSettings(
                soundEnabled = false,
                musicMode = MusicMode.AMIGA_CLASSIC,
                hapticsEnabled = false,
                autoFire = true,
                defaultPlayMode = PlayMode.WINGMAN,
                reducedMotion = true,
            ),
            lastVehicle = VehicleType.BUGGY,
        )
        val encoded = CombatSaveCodec.encode(original)
        val decoded = CombatSaveCodec.decode(encoded)
        assertEquals(original, decoded)

        // Verify legacy v1 Jeep save tokens decode cleanly into Buggy fields
        val legacyDecoded = CombatSaveCodec.decode("v=1;hs=500;hw=900;js=4200;jw=7700;veh=JEEP")
        assertEquals(4200, legacyDecoded.highScores.buggySolo)
        assertEquals(7700, legacyDecoded.highScores.buggyWingman)
        assertEquals(VehicleType.BUGGY, legacyDecoded.lastVehicle)

        val corrupted = CombatSaveCodec.decode("v=bad;hs=oops;mus=UNKNOWN;snd=0;af=1")
        assertEquals(0, corrupted.highScores.heliSolo)
        assertEquals(MusicMode.FULL_ARCADE, corrupted.settings.musicMode)
        assertFalse(corrupted.settings.soundEnabled)
        assertTrue(corrupted.settings.autoFire)
    }

    @Test
    fun startupSplashControllerClampsSpikesSupportsSkipAndReducedMotion() {
        val splash = StartupSplashController()
        assertTrue(splash.isActive)
        // Cold-start 1.5s frame spike clamped to 0.05s
        splash.step(1.5f, reducedMotion = false)
        assertTrue(splash.isActive)

        val rmSplash = StartupSplashController()
        rmSplash.step(0.1f, reducedMotion = true)
        assertEquals(1f, rmSplash.contentAlpha, 0.001f)
        assertEquals(1f, rmSplash.contentScale, 0.001f)

        assertTrue(splash.skip())
        assertFalse(splash.isActive)
    }

    @Test
    fun secondaryJustPressedIsLatchedAcrossZeroSubstepHighRefreshFrames() {
        // 120 Hz Buggy jump: frame 1 accumulates half a fixed step (0 substeps), frame 2 runs 1 substep
        val buggyEng = CombatEngine(601L)
        buggyEng.startMission(VehicleType.BUGGY, PlayMode.SOLO, seed = 601L)
        buggyEng.update(1f / 120f, InputFrame(secondaryHeld = true, secondaryJustPressed = true))
        assertEquals("Frame 1 at 120 Hz should run zero substeps", 0f, buggyEng.sim.stageClock, 0.0001f)
        buggyEng.update(1f / 120f, InputFrame(secondaryHeld = true, secondaryJustPressed = false))
        assertFalse("Latched Buggy jump must execute on next substep", buggyEng.sim.player.grounded)
        assertTrue("Latched Buggy jump must impart upward velocity", buggyEng.sim.player.vy > 0f)

        // 120 Hz Helicopter Focus toggle
        val heliEng = CombatEngine(602L)
        heliEng.startMission(VehicleType.HELICOPTER, PlayMode.SOLO, seed = 602L)
        assertFalse(heliEng.sim.player.focusing)
        heliEng.update(1f / 120f, InputFrame(secondaryHeld = true, secondaryJustPressed = true))
        heliEng.update(1f / 120f, InputFrame(secondaryHeld = false, secondaryJustPressed = false))
        assertTrue("Latched Helicopter focus tap must toggle focus on next substep", heliEng.sim.player.focusing)

        // Pause/resume clears latched tap so stale input does not fire later
        heliEng.update(1f / 120f, InputFrame(secondaryHeld = true, secondaryJustPressed = true))
        assertTrue(heliEng.pause())
        assertTrue(heliEng.resume())
        heliEng.update(CombatConstants.FIXED_STEP, InputFrame(secondaryHeld = false, secondaryJustPressed = false))
        assertTrue("Pause/resume must clear pending latched secondary tap", heliEng.sim.player.focusing)
    }

    @Test
    fun returnToReadyClearsRunScoreAndHudSnapshotScore() {
        val eng = CombatEngine(603L)
        eng.startMission(VehicleType.HELICOPTER, PlayMode.SOLO, existingHighScore = 0, seed = 603L)
        val enemy = eng.sim.spawnEnemy(EnemyType.ROLLING_MINE, 320f, CombatConstants.GROUND_Y)
        enemy.hp = 5f
        eng.sim.projectiles.add(
            ProjectileEntity(fromPlayer = true, x = enemy.x, y = enemy.centerY, vx = 0f, vy = 0f, damage = 20f),
        )
        eng.update(CombatConstants.FIXED_STEP, InputFrame())
        assertTrue("Run score should be non-zero after destroying enemy", eng.sim.score > 0)
        assertTrue("HUD score should reflect non-zero score", eng.hudSnapshot.score > 0)

        eng.returnToReady()
        assertEquals(GamePhase.READY, eng.sim.phase)
        assertEquals(0, eng.sim.score)
        assertEquals(0, eng.hudSnapshot.score)
        assertFalse(eng.sim.isNewBest)
        assertFalse(eng.hudSnapshot.isNewBest)
    }

    @Test
    fun respawnAndMissionOrStageResetsClearTransientTimersAndState() {
        // 1. Respawn resets jump buffer, coyote timer, jumpCutApplied, and fireCooldown
        val sim = CombatSimulation(604L)
        sim.startMission(VehicleType.BUGGY, PlayMode.SOLO, seed = 604L)
        sim.player.respawnInvulnTimer = 0f
        sim.player.jumpBufferTimer = 0.07f
        sim.player.coyoteTimer = 0.05f
        sim.player.jumpCutApplied = true
        sim.player.fireCooldown = 0.14f

        sim.hitPlayer()

        assertEquals(0f, sim.player.jumpBufferTimer, 0.0001f)
        assertEquals(0f, sim.player.coyoteTimer, 0.0001f)
        assertFalse(sim.player.jumpCutApplied)
        assertEquals(0f, sim.player.fireCooldown, 0.0001f)

        // 2. Stage advance resets scrollOffset, animClock, events, and wingman repairTimer
        val stageSim = CombatSimulation(605L)
        stageSim.startMission(VehicleType.HELICOPTER, PlayMode.WINGMAN, seed = 605L)
        repeat(30) { stageSim.stepFixed(InputFrame(fireHeld = true), CombatConstants.FIXED_STEP) }
        WingmanAi.damageWingman(stageSim.wingman, stageSim.events)
        assertTrue(stageSim.scrollOffset > 0f)
        assertTrue(stageSim.player.animClock > 0f)
        assertTrue(stageSim.wingman.animClock > 0f)
        assertTrue(stageSim.wingman.repairTimer > 0f)
        assertTrue(stageSim.events.isNotEmpty())

        stageSim.advanceToNextStage()

        assertEquals(0f, stageSim.scrollOffset, 0.0001f)
        assertEquals(0f, stageSim.player.animClock, 0.0001f)
        assertEquals(0f, stageSim.wingman.animClock, 0.0001f)
        assertEquals(0f, stageSim.wingman.repairTimer, 0.0001f)
        assertEquals(0f, stageSim.player.fireCooldown, 0.0001f)
        assertTrue("Stage reset must clear stale events", stageSim.events.isEmpty())

        // 3. Re-starting a mission on the same CombatSimulation resets nextFormationId and all state identically
        val freshSim = CombatSimulation(606L)
        freshSim.startMission(VehicleType.HELICOPTER, PlayMode.WINGMAN, seed = 606L)
        stageSim.startMission(VehicleType.HELICOPTER, PlayMode.WINGMAN, seed = 606L)
        repeat(600) {
            freshSim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
            stageSim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
        }
        assertEquals(freshSim.scrollOffset, stageSim.scrollOffset, 0.0001f)
        assertEquals(freshSim.player.animClock, stageSim.player.animClock, 0.0001f)
        assertEquals(freshSim.wingman.animClock, stageSim.wingman.animClock, 0.0001f)
        assertEquals(
            freshSim.enemies.map { it.formationId },
            stageSim.enemies.map { it.formationId },
        )
    }
}
