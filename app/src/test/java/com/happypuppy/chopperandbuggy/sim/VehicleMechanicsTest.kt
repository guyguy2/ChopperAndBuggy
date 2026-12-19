package com.happypuppy.chopperandbuggy.sim

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleMechanicsTest {
    @Test
    fun helicopterMovesWithinClampedPlayfieldBounds() {
        val sim = CombatSimulation(101L)
        sim.startMission(VehicleType.HELICOPTER, PlayMode.SOLO)
        sim.player.shieldTimer = 30f

        // Fly hard up-left for 3 seconds
        val inputUpLeft = InputFrame(moveX = -1f, moveY = 1f)
        repeat(180) { sim.stepFixed(inputUpLeft, CombatConstants.FIXED_STEP) }
        assertEquals(CombatConstants.PLAY_MIN_X, sim.player.x, 0.01f)
        assertEquals(CombatConstants.HELI_MAX_Y, sim.player.y, 0.01f)

        // Fly hard down-right for 5 seconds
        val inputDownRight = InputFrame(moveX = 1f, moveY = -1f)
        repeat(300) { sim.stepFixed(inputDownRight, CombatConstants.FIXED_STEP) }
        assertEquals(CombatConstants.PLAY_MAX_X, sim.player.x, 0.01f)
        assertEquals(CombatConstants.HELI_MIN_Y, sim.player.y, 0.01f)
    }

    @Test
    fun helicopterNormalFireShootsForwardAndDownwardWhileFocusTogglesAndConcentratesForward() {
        val sim = CombatSimulation(102L)
        sim.startMission(VehicleType.HELICOPTER, PlayMode.SOLO)

        sim.stepFixed(InputFrame(fireHeld = true, secondaryHeld = false), CombatConstants.FIXED_STEP)
        assertTrue("Normal fire emits forward projectile", sim.projectiles.any { it.fromPlayer && it.vy == 0f && it.vx > 0f })
        assertTrue("Normal fire emits downward ground cannon", sim.projectiles.any { it.fromPlayer && it.vy < -200f && it.vx > 0f })

        // Tap toggles Focus ON and emits UI_CLICK
        sim.projectiles.clear()
        sim.player.fireCooldown = 0f
        sim.events.clear()
        sim.stepFixed(
            InputFrame(moveX = 1f, fireHeld = true, secondaryHeld = true, secondaryJustPressed = true),
            CombatConstants.FIXED_STEP,
        )
        assertTrue("Tap toggles Focus ON", sim.player.focusing)
        assertTrue("Toggle emits UI click SFX", sim.events.any { it == CombatEvent.PlaySfx(SoundCue.UI_CLICK) })
        assertEquals(CombatConstants.HELI_SPEED_X * CombatConstants.HELI_FOCUS_SPEED_MULT, sim.player.vx, 0.1f)
        assertTrue("Focus mode keeps all barrels forward", sim.projectiles.all { it.vy == 0f && it.vx > 0f })
        assertTrue("Focus mode increases forward projectile speed", sim.projectiles.any { it.vx >= 715f })

        // Releasing the button keeps Focus ON
        sim.projectiles.clear()
        sim.player.fireCooldown = 0f
        sim.stepFixed(InputFrame(moveX = 1f, fireHeld = true, secondaryHeld = false), CombatConstants.FIXED_STEP)
        assertTrue("Focus stays active after button release", sim.player.focusing)
        assertEquals(CombatConstants.HELI_SPEED_X * CombatConstants.HELI_FOCUS_SPEED_MULT, sim.player.vx, 0.1f)
        assertTrue("Focus continues firing straight forward", sim.projectiles.all { it.vy == 0f && it.vx > 0f })

        // Second tap toggles Focus OFF and emits UI_CLICK
        sim.projectiles.clear()
        sim.player.fireCooldown = 0f
        sim.events.clear()
        sim.stepFixed(
            InputFrame(moveX = 1f, fireHeld = true, secondaryHeld = true, secondaryJustPressed = true),
            CombatConstants.FIXED_STEP,
        )
        assertFalse("Second tap toggles Focus OFF", sim.player.focusing)
        assertTrue("Toggle off emits UI click SFX", sim.events.any { it == CombatEvent.PlaySfx(SoundCue.UI_CLICK) })
        assertEquals(CombatConstants.HELI_SPEED_X, sim.player.vx, 0.1f)
        assertTrue("Normal downward cannon resumes after toggling off", sim.projectiles.any { it.vy < -200f })
    }

    @Test
    fun helicopterFocusRedirectsAllBarrelsForwardAcrossAllWeaponLevels() {
        val sim = CombatSimulation(107L)
        sim.startMission(VehicleType.HELICOPTER, PlayMode.SOLO)

        // Toggle Focus ON
        sim.stepFixed(InputFrame(secondaryJustPressed = true), CombatConstants.FIXED_STEP)
        assertTrue(sim.player.focusing)

        // LVL 1: 2 tight forward bolts (mirrors normal 1 fwd + 1 down)
        sim.projectiles.clear()
        sim.player.fireCooldown = 0f
        sim.player.weaponLevel = 1
        sim.stepFixed(InputFrame(fireHeld = true), CombatConstants.FIXED_STEP)
        val lvl1Shots = sim.projectiles.filter { it.fromPlayer }
        assertEquals("LVL 1 Focus fires 2 bolts", 2, lvl1Shots.size)
        assertTrue(lvl1Shots.all { it.vy == 0f && !it.isAngledShot && it.vx >= 715f })

        // LVL 2: 4 tight forward bolts (mirrors normal 2 fwd + 2 down)
        sim.projectiles.clear()
        sim.player.fireCooldown = 0f
        sim.player.weaponLevel = 2
        sim.stepFixed(InputFrame(fireHeld = true), CombatConstants.FIXED_STEP)
        val lvl2Shots = sim.projectiles.filter { it.fromPlayer }
        assertEquals("LVL 2 Focus fires 4 bolts", 4, lvl2Shots.size)
        assertTrue(lvl2Shots.all { it.vy == 0f && !it.isAngledShot && it.vx >= 715f })

        // LVL 3: 5 tight forward bolts (mirrors normal 3 fwd + 2 down)
        sim.projectiles.clear()
        sim.player.fireCooldown = 0f
        sim.player.weaponLevel = 3
        sim.stepFixed(InputFrame(fireHeld = true), CombatConstants.FIXED_STEP)
        val lvl3Shots = sim.projectiles.filter { it.fromPlayer }
        assertEquals("LVL 3 Focus fires 5 bolts", 5, lvl3Shots.size)
        assertTrue(lvl3Shots.all { it.vy == 0f && !it.isAngledShot && it.vx >= 715f })
    }

    @Test
    fun buggyJumpSupportsFullArcAndEarlyReleaseCut() {
        val fullSim = CombatSimulation(103L)
        fullSim.startMission(VehicleType.BUGGY, PlayMode.SOLO)
        assertTrue(fullSim.player.grounded)

        // Hold jump continuously
        fullSim.stepFixed(InputFrame(secondaryHeld = true, secondaryJustPressed = true), CombatConstants.FIXED_STEP)
        assertFalse(fullSim.player.grounded)
        var fullPeak = fullSim.player.y
        repeat(45) {
            fullSim.stepFixed(InputFrame(secondaryHeld = true), CombatConstants.FIXED_STEP)
            if (fullSim.player.y > fullPeak) fullPeak = fullSim.player.y
        }

        // Release jump early after 3 frames
        val shortSim = CombatSimulation(103L)
        shortSim.startMission(VehicleType.BUGGY, PlayMode.SOLO)
        shortSim.stepFixed(InputFrame(secondaryHeld = true, secondaryJustPressed = true), CombatConstants.FIXED_STEP)
        var shortPeak = shortSim.player.y
        repeat(2) {
            shortSim.stepFixed(InputFrame(secondaryHeld = true), CombatConstants.FIXED_STEP)
            if (shortSim.player.y > shortPeak) shortPeak = shortSim.player.y
        }
        repeat(40) {
            shortSim.stepFixed(InputFrame(secondaryHeld = false), CombatConstants.FIXED_STEP)
            if (shortSim.player.y > shortPeak) shortPeak = shortSim.player.y
        }

        assertTrue("Full hold peak ($fullPeak) must exceed short-hop peak ($shortPeak)", fullPeak > shortPeak + 20f)
    }

    @Test
    fun buggyJumpHonorsInputBufferBeforeLanding() {
        val sim = CombatSimulation(104L)
        sim.startMission(VehicleType.BUGGY, PlayMode.SOLO)
        sim.player.grounded = false
        sim.player.y = CombatConstants.GROUND_Y + 6f
        sim.player.vy = -220f

        // Press jump 2 frames (33 ms) before touching ground; within 80 ms buffer
        sim.stepFixed(InputFrame(secondaryHeld = true, secondaryJustPressed = true), CombatConstants.FIXED_STEP)
        sim.stepFixed(InputFrame(secondaryHeld = true), CombatConstants.FIXED_STEP)
        sim.stepFixed(InputFrame(secondaryHeld = true), CombatConstants.FIXED_STEP)

        assertTrue("Buffered jump should launch upward upon landing", sim.player.vy > 300f)
    }

    @Test
    fun buggyJumpHonorsCoyoteGraceWindow() {
        val player = PlayerState(
            vehicle = VehicleType.BUGGY,
            x = 200f,
            y = CombatConstants.GROUND_Y,
            grounded = true,
        )
        val proj = mutableListOf<ProjectileEntity>()
        val events = mutableListOf<CombatEvent>()
        // Grounded frame sets coyote timer
        VehicleController.stepPlayer(player, InputFrame(), CombatConstants.FIXED_STEP, proj, events)
        // Simulate walking off a lip (ungrounded for 2 frames < 60 ms coyote window)
        player.grounded = false
        VehicleController.stepPlayer(player, InputFrame(), CombatConstants.FIXED_STEP, proj, events)
        VehicleController.stepPlayer(player, InputFrame(secondaryHeld = true, secondaryJustPressed = true), CombatConstants.FIXED_STEP, proj, events)

        assertTrue("Coyote window should allow jump", player.vy > 350f)
    }

    @Test
    fun buggyFireShootsStraightForwardAndFortyFiveDegreesUpSimultaneously() {
        val sim = CombatSimulation(105L)
        sim.startMission(VehicleType.BUGGY, PlayMode.SOLO)

        // Neutral / forward fire
        sim.stepFixed(InputFrame(fireHeld = true), CombatConstants.FIXED_STEP)
        assertEquals(CombatConstants.BUGGY_TURRET_ANGLE_DEG, sim.player.turretAngleDeg, 0.01f)
        val shots = sim.projectiles.filter { it.fromPlayer }
        assertEquals("LVL 1 Buggy emits 2 simultaneous shots", 2, shots.size)

        val forwardShot = shots.first { it.vy == 0f }
        assertTrue("Forward shot moves straight right", forwardShot.vx > 600f)
        assertFalse("Forward shot is horizontal", forwardShot.isAngledShot)

        val turretShot = shots.first { it.vy > 0f }
        assertTrue("45 deg turret shot moves right and up", turretShot.vx > 400f && turretShot.vy > 400f)
        assertTrue("45 deg turret shot has equal vx and vy", abs(turretShot.vx - turretShot.vy) < 1f)
        assertTrue("45 deg turret shot is flagged angled", turretShot.isAngledShot)

        // Continues firing straight forward + 45 deg up while reversing and jumping
        sim.projectiles.clear()
        sim.player.fireCooldown = 0f
        sim.stepFixed(
            InputFrame(moveX = -1f, moveY = -0.5f, fireHeld = true, secondaryHeld = true, secondaryJustPressed = true),
            CombatConstants.FIXED_STEP,
        )
        assertFalse("Buggy jumped", sim.player.grounded)
        assertEquals(CombatConstants.BUGGY_TURRET_ANGLE_DEG, sim.player.turretAngleDeg, 0.01f)
        val airShots = sim.projectiles.filter { it.fromPlayer }
        assertEquals(2, airShots.size)
        assertTrue(airShots.any { it.vx > 600f && it.vy == 0f && !it.isAngledShot })
        assertTrue(airShots.any { it.vx > 400f && it.vy > 400f && abs(it.vx - it.vy) < 1f && it.isAngledShot })
    }

    @Test
    fun buggyWeaponLevelsScaleBothForwardAndUpwardTurretStreams() {
        val sim = CombatSimulation(106L)
        sim.startMission(VehicleType.BUGGY, PlayMode.SOLO)

        // LVL 1: 1 forward + 1 upward 45 deg = 2 bolts
        sim.stepFixed(InputFrame(fireHeld = true), CombatConstants.FIXED_STEP)
        assertEquals(1, sim.projectiles.count { it.fromPlayer && !it.isAngledShot })
        assertEquals(1, sim.projectiles.count { it.fromPlayer && it.isAngledShot })

        // LVL 2: 2 forward + 2 upward 45 deg = 4 bolts
        sim.projectiles.clear()
        sim.player.fireCooldown = 0f
        sim.player.weaponLevel = 2
        sim.stepFixed(InputFrame(fireHeld = true), CombatConstants.FIXED_STEP)
        assertEquals(2, sim.projectiles.count { it.fromPlayer && !it.isAngledShot })
        assertEquals(2, sim.projectiles.count { it.fromPlayer && it.isAngledShot })

        // LVL 3: 3 forward + 2 upward 45 deg = 5 bolts
        sim.projectiles.clear()
        sim.player.fireCooldown = 0f
        sim.player.weaponLevel = 3
        sim.stepFixed(InputFrame(fireHeld = true), CombatConstants.FIXED_STEP)
        assertEquals(3, sim.projectiles.count { it.fromPlayer && !it.isAngledShot })
        assertEquals(2, sim.projectiles.count { it.fromPlayer && it.isAngledShot })
    }
}
