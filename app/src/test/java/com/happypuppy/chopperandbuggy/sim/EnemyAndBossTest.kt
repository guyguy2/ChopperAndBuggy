package com.happypuppy.chopperandbuggy.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EnemyAndBossTest {
    @Test
    fun clamshellAaDeflectsShotsWhenClosedAndTakesDamageWhenOpen() {
        val sim = CombatSimulation(301L)
        sim.startMission(VehicleType.BUGGY, PlayMode.SOLO)
        val aa = sim.spawnEnemy(EnemyType.CLAMSHELL_AA, 420f, CombatConstants.GROUND_Y)
        aa.clamshellOpen = false
        val initialHp = aa.hp

        sim.projectiles.add(
            ProjectileEntity(fromPlayer = true, x = aa.x, y = aa.centerY, vx = 500f, vy = 0f, damage = 20f),
        )
        sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
        assertEquals("Closed Clamshell must take zero damage", initialHp, aa.hp, 0.01f)
        assertTrue(sim.events.any { it is CombatEvent.PlaySfx && it.cue == SoundCue.RICOCHET_METAL })

        aa.clamshellOpen = true
        sim.projectiles.add(
            ProjectileEntity(fromPlayer = true, x = aa.x, y = aa.centerY, vx = 500f, vy = 0f, damage = 20f),
        )
        sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
        assertTrue("Open Clamshell must take damage", aa.hp < initialHp)
    }

    @Test
    fun rollingMineCanBeShotOrJumpedOverByBuggy() {
        val sim = CombatSimulation(302L)
        sim.startMission(VehicleType.BUGGY, PlayMode.SOLO)
        val mine = sim.spawnEnemy(EnemyType.ROLLING_MINE, sim.player.x + 8f, CombatConstants.GROUND_Y)

        // Jump over the mine cleanly
        sim.player.y = CombatConstants.GROUND_Y + 46f
        sim.player.grounded = false
        val livesBefore = sim.lives
        sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
        assertEquals(livesBefore, sim.lives)

        // Shoot the mine
        mine.hp = 10f
        sim.projectiles.add(
            ProjectileEntity(fromPlayer = true, x = mine.x, y = mine.centerY, vx = 400f, vy = 0f, damage = 15f),
        )
        sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
        assertTrue(sim.enemies.none { it.id == mine.id })
    }

    @Test
    fun diggerTruckDeflectsFlatHorizontalBuggyFireFromAfarButFallsToAngledFire() {
        val sim = CombatSimulation(303L)
        sim.startMission(VehicleType.BUGGY, PlayMode.SOLO)
        val digger = sim.spawnEnemy(EnemyType.DIGGER_TRUCK, 450f, CombatConstants.GROUND_Y)
        val hpBefore = digger.hp

        // Flat horizontal shot from afar (isAngledShot = false) ricochets
        sim.projectiles.add(
            ProjectileEntity(fromPlayer = true, x = 420f, y = digger.centerY, vx = 600f, vy = 0f, damage = 20f, isAngledShot = false),
        )
        sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
        assertEquals(hpBefore, digger.hp, 0.01f)

        // Angled air/turret shot penetrates
        sim.projectiles.add(
            ProjectileEntity(fromPlayer = true, x = digger.x, y = digger.centerY + 4f, vx = 490f, vy = -410f, damage = 20f, isAngledShot = true),
        )
        sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
        assertTrue(digger.hp < hpBefore)
    }

    @Test
    fun allFourBiomesHaveDistinctMultiPartBosses() {
        val expected = listOf(
            1 to BossType.GOLIATH_GUNSHIP,
            2 to BossType.IRON_CRAWLER_TRAIN,
            3 to BossType.VALKYRIE_CARRIER,
            4 to BossType.MHC2_CITADEL,
        )
        for ((stageNum, bossType) in expected) {
            val cfg = StageCatalog.stageFor(stageNum)
            assertEquals(bossType, cfg.bossType)
            val boss = BossState()
            EnemyAndBossAi.spawnBoss(boss, cfg)
            assertTrue(boss.active)
            assertTrue("Boss $bossType has multiple parts", boss.parts.size >= 3)
            assertEquals(bossType.totalHp, boss.totalHp, 1f)
        }
    }

    @Test
    fun citadelPylonsShieldCoreUntilCrackedDuringOpenWindows() {
        val sim = CombatSimulation(304L)
        sim.startMission(VehicleType.HELICOPTER, PlayMode.SOLO, startStage = 4)
        EnemyAndBossAi.spawnBoss(sim.boss, sim.stageConfig)
        sim.boss.x = 780f
        sim.boss.y = 225f

        val core = sim.boss.parts.first { it.isCore }
        val pylon = sim.boss.parts.first { it.isShieldPylon }

        // Closed pylon deflects shot (citadel cycle >= 2.1s is closed)
        sim.boss.citadelCycleTimer = 2.4f
        pylon.openWindow = false
        val pylonHpBefore = pylon.hp
        sim.projectiles.add(
            ProjectileEntity(fromPlayer = true, x = sim.boss.x + pylon.offsetX, y = sim.boss.y + pylon.offsetY, vx = 500f, vy = 0f, damage = 40f),
        )
        sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
        assertEquals(pylonHpBefore, pylon.hp, 0.01f)

        // Core takes reduced 25% damage while pylons survive
        val coreHpBefore = core.hp
        sim.projectiles.add(
            ProjectileEntity(fromPlayer = true, x = sim.boss.x + core.offsetX, y = sim.boss.y + core.offsetY, vx = 500f, vy = 0f, damage = 40f),
        )
        sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP)
        assertEquals(coreHpBefore - 10f, core.hp, 0.5f)
    }

    @Test
    fun destroyingBossCoreTriggersStageClearAndAdvancesToNextBiome() {
        val sim = CombatSimulation(305L)
        sim.startMission(VehicleType.HELICOPTER, PlayMode.SOLO, startStage = 1)
        EnemyAndBossAi.spawnBoss(sim.boss, sim.stageConfig)
        sim.boss.x = 755f
        sim.boss.y = 295f
        val core = sim.boss.parts.first { it.isCore }
        core.hp = 5f

        sim.projectiles.add(
            ProjectileEntity(fromPlayer = true, x = sim.boss.x + core.offsetX, y = sim.boss.y + core.offsetY, vx = 500f, vy = 0f, damage = 20f),
        )
        repeat(90) { sim.stepFixed(InputFrame(), CombatConstants.FIXED_STEP) }

        assertFalse(sim.boss.active)
        assertEquals(GamePhase.STAGE_CLEAR, sim.phase)
        assertTrue(sim.stageClearBonus > 0)

        sim.advanceToNextStage()
        assertEquals(GamePhase.PLAYING, sim.phase)
        assertEquals(2, sim.stageConfig.stageNumber)
        assertEquals(BiomeType.CITY, sim.stageConfig.biome)
    }

    @Test
    fun veteranLoopTwoEscalatesProjectileSpeedAndScoreMultiplier() {
        val stage1 = StageCatalog.stageFor(1)
        val stage9 = StageCatalog.stageFor(9) // Loop 2 Stage 1

        assertEquals(1, stage1.loopNumber)
        assertEquals(2, stage9.loopNumber)
        assertEquals(BiomeType.DESERT, stage9.biome)
        assertEquals(1.20f, stage9.enemyProjectileSpeedMult, 0.01f)
        assertEquals(1.50f, stage9.scoreMultiplier, 0.01f)
    }
}
