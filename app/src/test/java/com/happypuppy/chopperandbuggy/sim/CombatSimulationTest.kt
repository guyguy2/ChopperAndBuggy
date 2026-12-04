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
}
