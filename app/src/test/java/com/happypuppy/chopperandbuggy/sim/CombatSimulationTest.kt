package com.happypuppy.chopperandbuggy.sim

import com.happypuppy.chopperandbuggy.ui.AppBuildInfo
import com.happypuppy.chopperandbuggy.ui.StartupSplashController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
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

    @Test
    fun hudSnapshotDirtyCachingAvoidsReallocationWhenScalarsAreUnchanged() {
        val eng = CombatEngine(607L)
        eng.startMission(VehicleType.HELICOPTER, PlayMode.SOLO, seed = 607L)
        val initial = eng.hudSnapshot

        // Calling refreshSnapshot with no state change must keep the exact same instance
        assertTrue("Unchanged simulation must match current HudSnapshot", eng.sim.matchesHudSnapshot(initial))
        assertFalse("Unchanged state must not mark snapshot dirty", eng.refreshSnapshot())
        assertSame("Unchanged state must preserve HudSnapshot reference", initial, eng.hudSnapshot)

        // Zero-substep 120 Hz frame and pure movement frame without HUD scalar change
        eng.update(1f / 120f, InputFrame(moveX = 0.5f))
        assertSame("Zero-substep frame must not allocate new HudSnapshot", initial, eng.hudSnapshot)

        eng.update(CombatConstants.FIXED_STEP, InputFrame(moveX = 1f, moveY = 0.25f))
        assertTrue("Pure movement must still match initial HudSnapshot", eng.sim.matchesHudSnapshot(initial))
        assertSame("Movement without HUD scalar change must not allocate new HudSnapshot", initial, eng.hudSnapshot)

        // Changing a scalar field (shieldTimer) must publish a new HudSnapshot
        eng.sim.player.shieldTimer = CombatConstants.SHIELD_DURATION_SEC
        assertFalse("Shield activation must invalidate matchesHudSnapshot", eng.sim.matchesHudSnapshot(initial))
        assertTrue("Shield activation must mark snapshot dirty", eng.refreshSnapshot())
        val shielded = eng.hudSnapshot
        assertNotSame(initial, shielded)
        assertEquals(CombatConstants.SHIELD_DURATION_SEC, shielded.shieldTimer, 0.001f)

        // Destroying an enemy changes score and must publish a new HudSnapshot
        val target = eng.sim.spawnEnemy(EnemyType.ROLLING_MINE, 320f, CombatConstants.GROUND_Y)
        target.hp = 5f
        eng.sim.projectiles.add(
            ProjectileEntity(fromPlayer = true, x = target.x, y = target.centerY, vx = 0f, vy = 0f, damage = 20f),
        )
        eng.update(CombatConstants.FIXED_STEP, InputFrame())
        assertNotSame(shielded, eng.hudSnapshot)
        assertTrue(eng.hudSnapshot.score > 0)
    }

    @Test
    fun startupSplashEntersRevealStateWhileStillActiveBeforeFinishing() {
        val splash = StartupSplashController()
        val eng = CombatEngine(608L)
        assertEquals(GamePhase.INTRO, eng.hudSnapshot.phase)

        var sawRevealWhileActive = false
        var revealBackdropAlpha = 1f
        var steps = 0
        while (splash.isActive && steps < 100) {
            splash.step(0.04f, reducedMotion = false)
            steps++
            if (splash.isRevealingUnderlying && splash.isActive) {
                sawRevealWhileActive = true
                revealBackdropAlpha = splash.backdropAlpha
                assertEquals("Splash content must be faded out during backdrop reveal", 0f, splash.contentAlpha, 0.001f)
                assertTrue("Backdrop must be fading out during reveal", revealBackdropAlpha in 0f..1f)
                // Mirror game coordinator: transition INTRO -> READY on reveal while input stays gated on !isActive
                if (eng.sim.phase == GamePhase.INTRO) {
                    eng.finishIntro()
                }
                assertEquals(GamePhase.READY, eng.hudSnapshot.phase)
            }
        }

        assertTrue("Splash must enter isRevealingUnderlying while isActive is still true", sawRevealWhileActive)
        assertFalse("Splash must finish after totalDuration", splash.isActive)
        assertFalse("isRevealingUnderlying must be false once inactive", splash.isRevealingUnderlying)

        // Reduced motion skips fade-out reveal entirely
        val rmSplash = StartupSplashController()
        var rmSawReveal = false
        repeat(40) {
            rmSplash.step(0.04f, reducedMotion = true)
            if (rmSplash.isRevealingUnderlying) rmSawReveal = true
        }
        assertFalse("Reduced motion splash should not enter fade-out reveal", rmSawReveal)
        assertFalse(rmSplash.isActive)
    }

    @Test
    fun twentyByNineOffscreenSpawnAndDespawnBoundsPreventPopInAndPopOut() {
        // 20:9 viewport with ExtendViewport(960, 540): worldW = 1200, leftX = -120, rightX = 1080
        val left20x9 = -120f
        val right20x9 = 1080f

        val sim = CombatSimulation(609L)
        sim.startMission(VehicleType.HELICOPTER, PlayMode.SOLO, seed = 609L)

        // Advance until first wave spawns (t = 1.6s -> ~97 ticks)
        var ticks = 0
        while (sim.enemies.isEmpty() && ticks < 150) {
            sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
            ticks++
        }
        assertTrue("First scripted wave must spawn", sim.enemies.isNotEmpty())
        val firstSpawnedMinX = sim.enemies.minOf { it.x }
        assertTrue(
            "Wave enemy spawned at $firstSpawnedMinX must be off-screen beyond 20:9 right edge ($right20x9)",
            firstSpawnedMinX > right20x9 + 30f,
        )

        // Entities just outside 16:9 but still visible on 20:9 (e.g. x = -100) must NOT despawn yet
        sim.enemies.clear()
        val enemy = sim.spawnEnemy(EnemyType.BATTLE_TANK, left20x9 + 15f, CombatConstants.GROUND_Y)
        val pod = sim.spawnOrangePod(left20x9 + 15f)
        val orb = ShieldOrbEntity(id = 901, x = left20x9 + 15f, y = 260f, baseY = 260f, vx = -30f)
        sim.shieldOrbs.add(orb)
        val core = WeaponCoreEntity(id = 902, x = left20x9 + 15f, y = 300f, baseY = 300f, vx = -30f)
        sim.weaponCores.add(core)
        sim.projectiles.add(ProjectileEntity(fromPlayer = false, x = left20x9 + 15f, y = 240f, vx = -50f, vy = 0f, damage = 1f))
        sim.projectiles.add(ProjectileEntity(fromPlayer = true, x = right20x9 - 10f, y = 240f, vx = 50f, vy = 0f, damage = 10f))

        sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)

        assertTrue("Enemy visible near 20:9 left edge must not pop out", sim.enemies.any { it.id == enemy.id })
        assertTrue("Pod visible near 20:9 left edge must not pop out", sim.orangePods.any { it.id == pod.id })
        assertTrue("Shield orb visible near 20:9 left edge must not pop out", sim.shieldOrbs.any { it.id == orb.id })
        assertTrue("Weapon core visible near 20:9 left edge must not pop out", sim.weaponCores.any { it.id == core.id })
        assertEquals("Projectiles inside 20:9 viewport must not pop out", 2, sim.projectiles.size)

        // Entities well past 20:9 offscreen bounds must despawn cleanly
        sim.enemies.first { it.id == enemy.id }.x = -250f
        sim.orangePods.first { it.id == pod.id }.x = -250f
        sim.shieldOrbs.first { it.id == orb.id }.x = -250f
        sim.weaponCores.first { it.id == core.id }.x = -250f
        sim.projectiles.clear()
        sim.projectiles.add(ProjectileEntity(fromPlayer = false, x = -220f, y = 240f, vx = -50f, vy = 0f, damage = 1f))
        sim.projectiles.add(ProjectileEntity(fromPlayer = true, x = CombatConstants.WORLD_W + 220f, y = 240f, vx = 50f, vy = 0f, damage = 10f))

        sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)

        assertTrue("Enemy past offscreen left bound must despawn", sim.enemies.none { it.id == enemy.id })
        assertTrue("Pod past offscreen left bound must despawn", sim.orangePods.none { it.id == pod.id })
        assertTrue("Shield orb past offscreen left bound must despawn", sim.shieldOrbs.none { it.id == orb.id })
        assertTrue("Weapon core past offscreen left bound must despawn", sim.weaponCores.none { it.id == core.id })
        assertTrue("Projectiles past offscreen bounds must despawn", sim.projectiles.isEmpty())
    }

    @Test
    fun appBuildInfoSystemReducedMotionProviderReadsCachedValueWithoutRequeryingSource() {
        var systemSetting = false
        var ipcReads = 0
        var cachedValue = false

        fun refreshFromLifecycle() {
            ipcReads++
            cachedValue = systemSetting
        }

        refreshFromLifecycle()
        val info = AppBuildInfo(
            versionName = "1.1.1",
            versionCode = 3L,
            systemReducedMotion = cachedValue,
            systemReducedMotionProvider = { cachedValue },
        )

        // 120 simulated frames read the provider without triggering additional IPC reads
        repeat(120) {
            assertFalse(info.systemReducedMotionProvider())
        }
        assertEquals("Per-frame reads must not trigger additional IPC lookups", 1, ipcReads)

        // Returning from Settings (onResume) refreshes the cached value
        systemSetting = true
        refreshFromLifecycle()
        assertTrue(info.systemReducedMotionProvider())
        assertEquals(2, ipcReads)
    }
}
