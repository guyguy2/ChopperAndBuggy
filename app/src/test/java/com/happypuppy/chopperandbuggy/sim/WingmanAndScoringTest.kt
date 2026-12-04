package com.happypuppy.chopperandbuggy.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WingmanAndScoringTest {
    @Test
    fun wingmanSpawnsOppositeVehicleAndDealsFortyFivePercentDamage() {
        val sim = CombatSimulation(401L)
        sim.startMission(VehicleType.HELICOPTER, PlayMode.WINGMAN)

        assertTrue(sim.wingman.active)
        assertEquals(VehicleType.BUGGY, sim.wingman.vehicle)

        sim.spawnEnemy(EnemyType.BATTLE_TANK, 350f, CombatConstants.GROUND_Y)
        repeat(20) { sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP) }

        val wingmanShots = sim.projectiles.filter { it.fromPlayer && it.isWingman }
        assertTrue("Wingman fires at threats", wingmanShots.isNotEmpty())
        assertTrue(
            "Wingman fires straight forward",
            wingmanShots.any { it.vx > 600f && it.vy == 0f && !it.isAngledShot },
        )
        assertTrue(
            "Wingman fires 45 deg upward",
            wingmanShots.any { it.vx > 400f && it.vy > 400f && it.isAngledShot },
        )
        assertTrue(
            "Wingman damage is 45% of LVL 1 (4.5 dmg)",
            wingmanShots.all { it.damage <= 4.6f },
        )
    }

    @Test
    fun wingmanHitEntersRepairRetreatWithoutDeductingPlayerLivesAndCannotPopPods() {
        val sim = CombatSimulation(402L)
        sim.startMission(VehicleType.BUGGY, PlayMode.WINGMAN)
        assertEquals(VehicleType.HELICOPTER, sim.wingman.vehicle)

        val pod = sim.spawnOrangePod(280f)
        sim.projectiles.add(
            ProjectileEntity(fromPlayer = true, isWingman = true, x = 278f, y = pod.y + 12f, vx = 500f, vy = 0f, damage = 5f),
        )
        val livesBefore = sim.lives

        // Hit wingman with enemy bullet
        sim.projectiles.add(
            ProjectileEntity(fromPlayer = false, x = sim.wingman.x, y = sim.wingman.y, vx = -200f, vy = 0f, damage = 1f),
        )
        sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)

        assertFalse("Wingman shots must never crack Orange Pod", pod.cracked)
        assertEquals("Wingman hit must never deduct player lives", livesBefore, sim.lives)
        assertFalse(sim.wingman.isOperational)
        assertEquals(CombatConstants.WINGMAN_REPAIR_SEC, sim.wingman.repairTimer, 0.1f)

        // Wait 6+ seconds for repair return
        repeat(370) { sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP) }
        assertTrue("Wingman returns after repair", sim.wingman.isOperational)
    }

    @Test
    fun aiBuggyWingmanAutoJumpsIncomingRollingMine() {
        val sim = CombatSimulation(403L)
        sim.startMission(VehicleType.HELICOPTER, PlayMode.WINGMAN)
        assertEquals(VehicleType.BUGGY, sim.wingman.vehicle)
        sim.wingman.x = 200f

        sim.spawnEnemy(EnemyType.ROLLING_MINE, 250f, CombatConstants.GROUND_Y)
        sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)

        assertFalse("AI Buggy should jump over rolling mine ahead", sim.wingman.grounded)
        assertTrue(sim.wingman.vy > 300f)
    }

    @Test
    fun goldSquadronClearAwardsThousandPointBonusAndAdvancesGooseMeter() {
        val sim = CombatSimulation(404L)
        sim.startMission(VehicleType.HELICOPTER, PlayMode.SOLO)

        // Manually trigger a 4-unit Gold Squadron via stage wave clock
        // First Gold wave in stage 1 is step 3: t = 1.6 + 3 * 3.98 = ~13.54 s
        // Instead drive simulation via a clean helper or direct wave trigger:
        // Advance stageClock right to first gold wave
        repeat(1000) {
            sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
            if (sim.enemies.any { it.type == EnemyType.SCOUT_COPTER_GOLD }) return@repeat
        }
        val golds = sim.enemies.filter { it.type == EnemyType.SCOUT_COPTER_GOLD }.toList()
        assertEquals("Gold squadron spawns 4 units", 4, golds.size)

        val scoreBefore = sim.score
        val gooseKillsBefore = sim.killsSinceGoose
        for (g in golds) {
            g.hp = 5f
            sim.projectiles.add(
                ProjectileEntity(fromPlayer = true, x = g.x, y = g.centerY, vx = 100f, vy = 0f, damage = 20f),
            )
            sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
        }

        // 4 * 150 + 1000 bonus = 1600
        assertEquals(scoreBefore + 1600, sim.score)
        assertEquals(gooseKillsBefore + 4 + CombatConstants.GOLD_SQUAD_GOOSE_METER_BOOST, sim.killsSinceGoose)
        assertTrue(sim.events.any { it is CombatEvent.PlaySfx && it.cue == SoundCue.FORMATION_BONUS })
    }

    @Test
    fun extraLivesAwardedAtScoreThresholdsAndCappedAtFive() {
        val sim = CombatSimulation(405L)
        sim.startMission(VehicleType.HELICOPTER, PlayMode.SOLO)
        assertEquals(3, sim.lives)

        // Trigger high score bursts via boss core defeats
        repeat(4) {
            EnemyAndBossAi.spawnBoss(sim.boss, sim.stageConfig)
            sim.boss.x = 755f
            sim.boss.y = 295f
            val core = sim.boss.parts.first { it.isCore }
            core.hp = 5f
            sim.projectiles.add(
                ProjectileEntity(fromPlayer = true, x = sim.boss.x + core.offsetX, y = sim.boss.y + core.offsetY, vx = 100f, vy = 0f, damage = 20f),
            )
            sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
        }
        // Score >= 24,000 triggers 20k 1-UP (3 -> 4 lives)
        assertTrue(sim.score >= 20_000)
        assertEquals(4, sim.lives)

        // Award many more bosses to pass 60k, 110k, 160k and verify cap at MAX_LIVES (5)
        repeat(25) {
            EnemyAndBossAi.spawnBoss(sim.boss, sim.stageConfig)
            sim.boss.x = 755f
            sim.boss.y = 295f
            val core = sim.boss.parts.first { it.isCore }
            core.hp = 5f
            sim.projectiles.add(
                ProjectileEntity(fromPlayer = true, x = sim.boss.x + core.offsetX, y = sim.boss.y + core.offsetY, vx = 100f, vy = 0f, damage = 20f),
            )
            sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
        }
        assertEquals(CombatConstants.MAX_LIVES, sim.lives)
    }
}
