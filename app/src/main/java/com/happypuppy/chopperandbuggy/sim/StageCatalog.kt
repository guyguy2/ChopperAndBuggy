package com.happypuppy.chopperandbuggy.sim

/**
 * 8 handcrafted stages across 4 biomes (Stages 1-4 establish biomes; Stages 5-8 escalate),
 * followed by endless Veteran Loop 2+ scaling. Pure Kotlin.
 */
data class WaveEvent(
    val triggerTime: Float,
    val enemyType: EnemyType,
    val count: Int = 1,
    val spawnPodAfter: Boolean = false,
)

data class StageConfig(
    val stageNumber: Int,
    val loopNumber: Int,
    val name: String,
    val biome: BiomeType,
    val scrollSpeed: Float,
    val durationSec: Float,
    val gooseCheckpointTimes: List<Float>,
    val bossType: BossType,
    val bossHpMultiplier: Float,
    val enemyProjectileSpeedMult: Float,
    val scoreMultiplier: Float,
    val waveCadenceMult: Float,
    val scriptedWaves: List<WaveEvent>,
)

object StageCatalog {
    fun stageFor(absoluteStageNumber: Int): StageConfig {
        val safeStage = absoluteStageNumber.coerceAtLeast(1)
        val loopNumber = ((safeStage - 1) / 8) + 1
        val indexInLoop = ((safeStage - 1) % 8) + 1
        val biome = when ((indexInLoop - 1) % 4) {
            0 -> BiomeType.DESERT
            1 -> BiomeType.CITY
            2 -> BiomeType.SNOW
            else -> BiomeType.FORTRESS
        }
        val bossType = when (biome) {
            BiomeType.DESERT -> BossType.GOLIATH_GUNSHIP
            BiomeType.CITY -> BossType.IRON_CRAWLER_TRAIN
            BiomeType.SNOW -> BossType.VALKYRIE_CARRIER
            BiomeType.FORTRESS -> BossType.MHC2_CITADEL
        }
        val baseName = when (indexInLoop) {
            1 -> "SUNSET DESERT HIGHWAY"
            2 -> "MIDNIGHT RUINED CITY"
            3 -> "ALPINE SNOW PASS"
            4 -> "OCEANSIDE FORTRESS"
            5 -> "RED CANYON BLITZ"
            6 -> "BLACKOUT SKYLINE"
            7 -> "GLACIER SIEGE LINE"
            else -> "MH-C2 CITADEL CORE"
        }
        val scrollSpeed = if (biome == BiomeType.FORTRESS) 130f else 115f
        val durationSec = 52f + indexInLoop * 2.5f
        val checkpoints = if (indexInLoop == 8) {
            listOf(durationSec * 0.34f, durationSec * 0.70f)
        } else {
            listOf(durationSec * 0.52f)
        }

        val loopIndex = loopNumber - 1
        val enemyProjMult = (1f + 0.20f * loopIndex) * (1f + 0.04f * (indexInLoop - 1))
        val bossHpMult = (1f + 0.25f * loopIndex) * (if (indexInLoop > 4) 1.25f else 1.0f)
        val scoreMult = 1f + 0.50f * loopIndex
        val cadenceMult = (1f + 0.14f * loopIndex) * (if (indexInLoop > 4) 1.15f else 1.0f)

        val waves = buildWaves(indexInLoop, durationSec)

        return StageConfig(
            stageNumber = safeStage,
            loopNumber = loopNumber,
            name = if (loopNumber > 1) "$baseName (LOOP $loopNumber)" else baseName,
            biome = biome,
            scrollSpeed = scrollSpeed,
            durationSec = durationSec,
            gooseCheckpointTimes = checkpoints,
            bossType = bossType,
            bossHpMultiplier = bossHpMult,
            enemyProjectileSpeedMult = enemyProjMult,
            scoreMultiplier = scoreMult,
            waveCadenceMult = cadenceMult,
            scriptedWaves = waves,
        )
    }

    private fun buildWaves(indexInLoop: Int, duration: Float): List<WaveEvent> {
        val list = mutableListOf<WaveEvent>()
        var t = 1.6f
        var step = 0
        val interval = (4.2f - indexInLoop * 0.22f).coerceAtLeast(2.4f)
        while (t < duration - 4f) {
            val type = when (indexInLoop % 4) {
                1 -> when (step % 6) {
                    0 -> EnemyType.SCOUT_COPTER
                    1 -> EnemyType.ROLLING_MINE
                    2 -> EnemyType.CLAMSHELL_AA
                    3 -> EnemyType.SCOUT_COPTER_GOLD
                    4 -> EnemyType.DIGGER_TRUCK
                    else -> EnemyType.BATTLE_TANK
                }
                2 -> when (step % 6) {
                    0 -> EnemyType.SCOUT_COPTER
                    1 -> EnemyType.BATTLE_TANK
                    2 -> EnemyType.ROCKET_TRUCK
                    3 -> EnemyType.SCOUT_COPTER_GOLD
                    4 -> EnemyType.CLAMSHELL_AA
                    else -> EnemyType.DIGGER_TRUCK
                }
                3 -> when (step % 6) {
                    0 -> EnemyType.SCOUT_COPTER
                    1 -> EnemyType.CLAMSHELL_AA
                    2 -> EnemyType.ROCKET_TRUCK
                    3 -> EnemyType.SCOUT_COPTER_GOLD
                    4 -> EnemyType.ROLLING_MINE
                    else -> EnemyType.BATTLE_TANK
                }
                else -> when (step % 6) {
                    0 -> EnemyType.SCOUT_COPTER_GOLD
                    1 -> EnemyType.CLAMSHELL_AA
                    2 -> EnemyType.ROCKET_TRUCK
                    3 -> EnemyType.BATTLE_TANK
                    4 -> EnemyType.DIGGER_TRUCK
                    else -> EnemyType.ROLLING_MINE
                }
            }
            val count = when (type) {
                EnemyType.SCOUT_COPTER -> 3
                EnemyType.SCOUT_COPTER_GOLD -> 4
                EnemyType.ROLLING_MINE -> if (indexInLoop >= 5) 2 else 1
                else -> 1
            }
            val spawnPod = (step % 3 == 1)
            list.add(WaveEvent(t, type, count, spawnPod))
            t += interval
            step++
        }
        return list
    }
}
