package com.happypuppy.chopperandjeep.sim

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
    fun helicopterNormalFireShootsForwardAndDownwardWhileFocusConcentratesForward() {
        val sim = CombatSimulation(102L)
        sim.startMission(VehicleType.HELICOPTER, PlayMode.SOLO)

        sim.stepFixed(InputFrame(fireHeld = true, secondaryHeld = false), CombatConstants.FIXED_STEP)
        assertTrue("Normal fire emits forward projectile", sim.projectiles.any { it.fromPlayer && it.vy == 0f && it.vx > 0f })
        assertTrue("Normal fire emits downward ground cannon", sim.projectiles.any { it.fromPlayer && it.vy < -200f && it.vx > 0f })

        sim.projectiles.clear()
        sim.player.fireCooldown = 0f
        sim.stepFixed(InputFrame(moveX = 1f, fireHeld = true, secondaryHeld = true), CombatConstants.FIXED_STEP)
        assertTrue(sim.player.focusing)
        assertEquals(CombatConstants.HELI_SPEED_X * CombatConstants.HELI_FOCUS_SPEED_MULT, sim.player.vx, 0.1f)
        assertTrue("Focus mode keeps all barrels forward", sim.projectiles.all { it.vy >= 0f })
        assertTrue("Focus mode increases forward projectile speed", sim.projectiles.any { it.vx >= 715f })
    }

    @Test
    fun jeepJumpSupportsFullArcAndEarlyReleaseCut() {
        val fullSim = CombatSimulation(103L)
        fullSim.startMission(VehicleType.JEEP, PlayMode.SOLO)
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
        shortSim.startMission(VehicleType.JEEP, PlayMode.SOLO)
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
    fun jeepJumpHonorsInputBufferBeforeLanding() {
        val sim = CombatSimulation(104L)
        sim.startMission(VehicleType.JEEP, PlayMode.SOLO)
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
    fun jeepJumpHonorsCoyoteGraceWindow() {
        val player = PlayerState(
            vehicle = VehicleType.JEEP,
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
    fun jeepFiveAngleTurretMappingAndStickyNeutral() {
        assertEquals(0f, VehicleController.resolveJeepTurretAngle(0.8f, 0.0f, 80f), 0.01f)
        assertEquals(35f, VehicleController.resolveJeepTurretAngle(0.6f, 0.6f, 0f), 0.01f)
        assertEquals(80f, VehicleController.resolveJeepTurretAngle(0.0f, 0.95f, 0f), 0.01f)
        assertEquals(145f, VehicleController.resolveJeepTurretAngle(-0.6f, 0.6f, 0f), 0.01f)
        assertEquals(180f, VehicleController.resolveJeepTurretAngle(-0.9f, 0.0f, 0f), 0.01f)
        // Neutral stick keeps previous turret angle
        assertEquals(145f, VehicleController.resolveJeepTurretAngle(0.05f, 0.05f, 145f), 0.01f)
    }

    @Test
    fun jeepTurretFiresAlongSelectedAngle() {
        val sim = CombatSimulation(105L)
        sim.startMission(VehicleType.JEEP, PlayMode.SOLO)

        // Aim straight up (80 deg) and fire
        sim.stepFixed(InputFrame(moveX = 0f, moveY = 0.9f, fireHeld = true), CombatConstants.FIXED_STEP)
        val shot = sim.projectiles.first { it.fromPlayer }
        assertTrue("80 deg turret shot moves strongly upward", shot.vy > 550f && shot.vx > 0f && shot.vx < 200f)
    }
}
