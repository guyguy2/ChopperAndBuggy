package com.happypuppy.chopperandbuggy.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShieldAndGooseTest {
    @Test
    fun shootingOrangeTriggerPodCracksItAndSpawnsShieldOrb() {
        val sim = CombatSimulation(201L)
        sim.startMission(VehicleType.HELICOPTER, PlayMode.SOLO)
        val pod = sim.spawnOrangePod(320f)

        sim.projectiles.add(
            ProjectileEntity(fromPlayer = true, x = 318f, y = CombatConstants.GROUND_Y + 12f, vx = 500f, vy = 0f, damage = 10f),
        )
        sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)

        assertTrue(pod.cracked)
        assertEquals(1, sim.shieldOrbs.size)
        assertEquals(CombatConstants.SHIELD_ORB_HITS_TO_SHATTER, sim.shieldOrbs.first().hitsRemaining)
        assertTrue(sim.events.any { it is CombatEvent.PlaySfx && it.cue == SoundCue.POD_POP })
    }

    @Test
    fun touchingShieldOrbGrantsEightSecondInvulnerabilityAbsorbingHits() {
        val sim = CombatSimulation(202L)
        sim.startMission(VehicleType.HELICOPTER, PlayMode.SOLO)
        sim.shieldOrbs.add(ShieldOrbEntity(id = 99, x = sim.player.x, y = sim.player.y, baseY = sim.player.y))
        sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)

        assertTrue(sim.shieldOrbs.isEmpty())
        assertEquals(CombatConstants.SHIELD_DURATION_SEC, sim.player.shieldTimer, 0.05f)

        // Incoming enemy shot should be absorbed without losing a life
        val livesBefore = sim.lives
        sim.projectiles.add(
            ProjectileEntity(fromPlayer = false, x = sim.player.x, y = sim.player.y, vx = -200f, vy = 0f, damage = 1f),
        )
        sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
        assertEquals(livesBefore, sim.lives)
    }

    @Test
    fun shootingShieldOrbFourTimesDetonatesShrapnelSmartBombWithDoubleScore() {
        val sim = CombatSimulation(203L)
        sim.startMission(VehicleType.HELICOPTER, PlayMode.SOLO)
        val orb = ShieldOrbEntity(id = 77, x = 420f, y = 260f, baseY = 260f, vx = 0f)
        sim.shieldOrbs.add(orb)

        // Place 2 regular enemies + 2 enemy bullets + active boss
        sim.spawnEnemy(EnemyType.SCOUT_COPTER, 620f, 300f)
        sim.spawnEnemy(EnemyType.BATTLE_TANK, 680f, CombatConstants.GROUND_Y)
        sim.projectiles.add(ProjectileEntity(fromPlayer = false, x = 500f, y = 260f, vx = -200f, vy = 0f, damage = 1f))
        sim.projectiles.add(ProjectileEntity(fromPlayer = false, x = 520f, y = 290f, vx = -200f, vy = 0f, damage = 1f))
        EnemyAndBossAi.spawnBoss(sim.boss, sim.stageConfig)
        val bossHpBefore = sim.boss.totalHp

        // Hit orb 4 times with player shots
        repeat(4) {
            sim.projectiles.add(
                ProjectileEntity(fromPlayer = true, x = orb.x, y = orb.y, vx = 600f, vy = 0f, damage = 10f),
            )
            sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
        }

        assertTrue("Shield orb shattered", sim.shieldOrbs.isEmpty())
        assertTrue("Enemy bullets cleared", sim.projectiles.none { !it.fromPlayer })
        assertTrue("Regular enemies wiped out", sim.enemies.isEmpty())
        assertEquals(
            "24 radial shrapnel bolts spawned",
            CombatConstants.SHRAPNEL_BOLT_COUNT,
            sim.projectiles.count { it.isShrapnel },
        )
        // Scout (150*2=300) + Tank (400*2=800) = 1100
        assertEquals(1100, sim.score)
        assertEquals(bossHpBefore - CombatConstants.SHRAPNEL_BOSS_DAMAGE, sim.boss.totalHp, 1f)
        assertTrue(sim.events.any { it is CombatEvent.ShrapnelNukeFlash })

        // Step 45 ticks so radial shrapnel bolts fly across the boss; boss must not take extra bolt damage
        sim.boss.x = 700f
        sim.boss.y = 260f
        repeat(45) { sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP) }
        assertEquals(
            "Radial shrapnel bolts must not stack extra damage onto boss beyond SHRAPNEL_BOSS_DAMAGE",
            bossHpBefore - CombatConstants.SHRAPNEL_BOSS_DAMAGE,
            sim.boss.totalHp,
            1f,
        )
    }

    @Test
    fun shrapnelBoltsDoNotStackExtraDamageOnActiveGoose() {
        val sim = CombatSimulation(206L)
        sim.startMission(VehicleType.HELICOPTER, PlayMode.SOLO)
        EnemyAndBossAi.triggerGoose(sim.goose, 1, sim.events)
        sim.goose.warningTimer = 0f
        sim.goose.assembled = true
        sim.goose.anchorX = 720f
        sim.goose.anchorY = 300f
        for (seg in sim.goose.segments) {
            seg.x = sim.goose.anchorX + seg.targetOffsetX
            seg.y = sim.goose.anchorY
            seg.locked = true
        }
        val gooseHpBefore = sim.goose.totalHp

        // Detonate Shrapnel Smart-Bomb right beside the Goose
        val orb = ShieldOrbEntity(id = 88, x = 650f, y = 300f, baseY = 300f, vx = 0f, hitsRemaining = 1)
        sim.shieldOrbs.add(orb)
        sim.projectiles.add(
            ProjectileEntity(fromPlayer = true, x = orb.x, y = orb.y, vx = 0f, vy = 0f, damage = 10f),
        )
        sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
        assertEquals(gooseHpBefore - CombatConstants.SHRAPNEL_BOSS_DAMAGE, sim.goose.totalHp, 1f)

        // Step 30 ticks while radial bolts pass through Goose segments
        repeat(30) { sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP) }
        assertEquals(
            "Radial shrapnel bolts must not stack extra damage onto Goose beyond SHRAPNEL_BOSS_DAMAGE",
            gooseHpBefore - CombatConstants.SHRAPNEL_BOSS_DAMAGE,
            sim.goose.totalHp,
            1f,
        )
    }

    @Test
    fun gooseTriggersAtThirtyKillsAndAssemblesThreeSegments() {
        val sim = CombatSimulation(204L)
        sim.startMission(VehicleType.HELICOPTER, PlayMode.SOLO)

        // Simulate 30 enemy kills via player shots
        repeat(30) { idx ->
            val e = sim.spawnEnemy(EnemyType.ROLLING_MINE, 300f + idx, CombatConstants.GROUND_Y)
            e.hp = 5f
            sim.projectiles.add(
                ProjectileEntity(fromPlayer = true, x = e.x, y = e.centerY, vx = 100f, vy = 0f, damage = 10f),
            )
            sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
        }

        assertTrue("Goose triggers at 30 kills", sim.goose.active)
        assertEquals(3, sim.goose.segments.size)
        assertFalse(sim.goose.assembled)

        // Step past warning + assembly flight
        repeat(200) { sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP) }
        assertTrue("Goose 3 segments lock together mid-air", sim.goose.assembled)
        assertTrue(sim.goose.segments.all { it.locked })
    }

    @Test
    fun gooseDefeatDropsWeaponCoreUpgradingAndOverdriveBonus() {
        val sim = CombatSimulation(205L)
        sim.startMission(VehicleType.HELICOPTER, PlayMode.SOLO)
        EnemyAndBossAi.triggerGoose(sim.goose, 1, sim.events)
        sim.goose.warningTimer = 0f
        sim.goose.assembled = true
        for (seg in sim.goose.segments) {
            seg.x = sim.goose.anchorX + seg.targetOffsetX
            seg.y = sim.goose.anchorY
            seg.hp = 5f
        }

        // Destroy all 3 Goose segments
        for (seg in sim.goose.segments) {
            sim.projectiles.add(
                ProjectileEntity(fromPlayer = true, x = seg.x, y = seg.y, vx = 100f, vy = 0f, damage = 20f),
            )
            sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
        }

        assertFalse(sim.goose.active)
        assertEquals(1, sim.weaponCores.size)

        // Collect Core at LVL 1 -> LVL 2
        val core1 = sim.weaponCores.first()
        core1.x = sim.player.x
        core1.y = sim.player.y
        core1.baseY = sim.player.y
        sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
        assertEquals(2, sim.player.weaponLevel)

        // Upgrade to LVL 3, then collect one more Core for +2,000 Overdrive Bonus
        sim.weaponCores.add(WeaponCoreEntity(id = 501, x = sim.player.x, y = sim.player.y, baseY = sim.player.y))
        sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
        assertEquals(3, sim.player.weaponLevel)

        val scoreBeforeOverdrive = sim.score
        sim.weaponCores.add(WeaponCoreEntity(id = 502, x = sim.player.x, y = sim.player.y, baseY = sim.player.y))
        sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
        assertEquals(3, sim.player.weaponLevel)
        assertEquals(scoreBeforeOverdrive + CombatConstants.OVERDRIVE_CORE_BONUS, sim.score)
    }

    @Test
    fun weaponCoreDropsOnStage8DoubleGooseSchedule() {
        val stage8 = StageCatalog.stageFor(8)
        assertEquals(2, stage8.gooseCheckpointTimes.size)
        assertEquals(BossType.MHC2_CITADEL, stage8.bossType)
    }
}
