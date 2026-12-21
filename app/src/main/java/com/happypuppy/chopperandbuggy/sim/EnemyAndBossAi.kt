package com.happypuppy.chopperandbuggy.sim

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin enemy behaviors, Goose 3-segment assembly, and 4 multi-part boss AI machines.
 */
object EnemyAndBossAi {
    fun stepEnemies(
        enemies: MutableList<EnemyEntity>,
        player: PlayerState,
        scrollSpeed: Float,
        projSpeedMult: Float,
        dt: Float,
        projectiles: MutableList<ProjectileEntity>,
        events: MutableList<CombatEvent>,
        onEnemyEscaped: (EnemyEntity) -> Unit,
    ) {
        val it = enemies.iterator()
        while (it.hasNext()) {
            val e = it.next()
            e.age += dt
            if (e.hitFlashTimer > 0f) e.hitFlashTimer = (e.hitFlashTimer - dt).coerceAtLeast(0f)

            when (e.type) {
                EnemyType.SCOUT_COPTER,
                EnemyType.SCOUT_COPTER_GOLD -> {
                    e.x += e.vx * dt
                    e.y = (e.baseY + sin(e.age * 3.4f) * 46f)
                        .coerceIn(CombatConstants.HELI_MIN_Y, CombatConstants.HELI_MAX_Y)
                    e.fireTimer -= dt
                    if (e.fireTimer <= 0f && e.x in 120f..900f) {
                        e.fireTimer = 1.9f / projSpeedMult.coerceAtLeast(1f)
                        fireAimedBullet(e.x - 16f, e.centerY, player.x, player.centerY, 240f * projSpeedMult, projectiles)
                    }
                }
                EnemyType.HOMING_MISSILE -> {
                    val dx = player.x - e.x
                    val dy = player.centerY - e.y
                    val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                    val desiredVx = (dx / len) * 230f * projSpeedMult
                    val desiredVy = (dy / len) * 230f * projSpeedMult
                    val turnRate = (dt * 2.4f).coerceAtMost(1f)
                    e.vx += (desiredVx - e.vx) * turnRate
                    e.vy += (desiredVy - e.vy) * turnRate
                    e.x += e.vx * dt
                    e.y += e.vy * dt
                }
                EnemyType.CLAMSHELL_AA -> {
                    e.x -= scrollSpeed * dt
                    e.y = CombatConstants.GROUND_Y
                    e.clamshellTimer -= dt
                    if (e.clamshellTimer <= 0f) {
                        e.clamshellOpen = !e.clamshellOpen
                        e.clamshellTimer = if (e.clamshellOpen) 2.0f else 1.6f
                        if (e.clamshellOpen && e.x in 90f..920f) {
                            // Fire 3-way flak spread when opening
                            val spd = 225f * projSpeedMult
                            for (deg in listOf(125f, 148f, 170f)) {
                                val rad = (deg * Math.PI / 180.0).toFloat()
                                projectiles.add(
                                    ProjectileEntity(
                                        fromPlayer = false,
                                        x = e.x,
                                        y = e.y + 26f,
                                        vx = cos(rad) * spd,
                                        vy = sin(rad) * spd,
                                        damage = 1f,
                                        radius = 5f,
                                    ),
                                )
                            }
                        }
                    }
                }
                EnemyType.BATTLE_TANK -> {
                    e.x -= (scrollSpeed + 34f) * dt
                    e.y = CombatConstants.GROUND_Y
                    e.fireTimer -= dt
                    if (e.fireTimer <= 0f && e.x in 140f..920f) {
                        e.fireTimer = 2.0f / projSpeedMult.coerceAtLeast(1f)
                        val spd = 260f * projSpeedMult
                        // Horizontal low shell (Buggy must jump)
                        projectiles.add(
                            ProjectileEntity(
                                fromPlayer = false,
                                x = e.x - 24f,
                                y = e.y + 18f,
                                vx = -spd,
                                vy = 0f,
                                damage = 1f,
                                radius = 5f,
                            ),
                        )
                        // High parabolic arc toward air
                        projectiles.add(
                            ProjectileEntity(
                                fromPlayer = false,
                                x = e.x - 16f,
                                y = e.y + 28f,
                                vx = -spd * 0.72f,
                                vy = spd * 0.62f,
                                damage = 1f,
                                radius = 5f,
                            ),
                        )
                    }
                }
                EnemyType.ROCKET_TRUCK -> {
                    e.x -= (scrollSpeed + 26f) * dt
                    e.y = CombatConstants.GROUND_Y
                    e.fireTimer -= dt
                    if (e.fireTimer <= 0f && e.x in 160f..920f) {
                        e.fireTimer = 2.5f / projSpeedMult.coerceAtLeast(1f)
                        events.add(CombatEvent.PlaySfx(SoundCue.MISSILE_LAUNCH))
                        // Launch homing missile upward toward Helicopter altitude
                        enemies.addMissilePendingPlaceholder(e.x - 8f, e.y + 32f, projSpeedMult)
                    }
                }
                EnemyType.DIGGER_TRUCK -> {
                    e.x -= (scrollSpeed + 135f) * dt
                    e.y = CombatConstants.GROUND_Y
                }
                EnemyType.ROLLING_MINE -> {
                    e.x -= (scrollSpeed + 95f) * dt
                    e.y = CombatConstants.GROUND_Y
                }
            }

            if (e.x < CombatConstants.OFFSCREEN_LEFT_DESPAWN_X ||
                e.x > CombatConstants.OFFSCREEN_RIGHT_DESPAWN_X ||
                e.y < -40f ||
                e.y > CombatConstants.WORLD_H + 60f
            ) {
                onEnemyEscaped(e)
                it.remove()
            }
        }
    }

    fun triggerGoose(goose: GooseState, stageNumber: Int, events: MutableList<CombatEvent>) {
        if (goose.active) return
        val hpScale = 1f + 0.14f * (stageNumber - 1)
        val segHp = (260f * hpScale) / 3f
        goose.active = true
        goose.warningTimer = CombatConstants.GOOSE_WARNING_SEC
        goose.assembled = false
        goose.anchorX = 740f
        goose.anchorY = 320f
        goose.fireTimer = 1.1f
        goose.missileTimer = 2.6f
        goose.age = 0f
        goose.segments.clear()
        // 3 modular segments fly in from opposite edges before locking together
        goose.segments.add(GooseSegment(GooseSlot.FRONT, -90f, 390f, -64f, segHp, segHp))
        goose.segments.add(GooseSegment(GooseSlot.MID, 1060f, 320f, 0f, segHp, segHp))
        goose.segments.add(GooseSegment(GooseSlot.TAIL, 1040f, 180f, 64f, segHp, segHp))
        events.add(CombatEvent.GooseWarning)
        events.add(CombatEvent.PlaySfx(SoundCue.GOOSE_KLAXON))
    }

    fun stepGoose(
        goose: GooseState,
        player: PlayerState,
        projSpeedMult: Float,
        dt: Float,
        projectiles: MutableList<ProjectileEntity>,
        spawnHomingMissile: (Float, Float) -> Unit,
        events: MutableList<CombatEvent>,
    ) {
        if (!goose.active) return
        goose.age += dt

        if (goose.warningTimer > 0f) {
            goose.warningTimer = (goose.warningTimer - dt).coerceAtLeast(0f)
            return
        }

        if (!goose.assembled) {
            var allLocked = true
            for (seg in goose.segments) {
                if (seg.hp <= 0f) continue
                val tx = goose.anchorX + seg.targetOffsetX
                val ty = goose.anchorY
                val dx = tx - seg.x
                val dy = ty - seg.y
                val dist = sqrt(dx * dx + dy * dy)
                if (dist <= 6f) {
                    seg.x = tx
                    seg.y = ty
                    seg.locked = true
                } else {
                    allLocked = false
                    val stepDist = (420f * dt).coerceAtMost(dist)
                    seg.x += (dx / dist) * stepDist
                    seg.y += (dy / dist) * stepDist
                }
            }
            if (allLocked) {
                goose.assembled = true
                events.add(CombatEvent.PlaySfx(SoundCue.GOOSE_ASSEMBLE))
            }
            return
        }

        // Hover and sweep vertically once assembled
        goose.anchorX = 720f + sin(goose.age * 1.1f) * 70f
        goose.anchorY = 300f + sin(goose.age * 1.8f) * 95f
        for (seg in goose.segments) {
            if (seg.hitFlashTimer > 0f) seg.hitFlashTimer = (seg.hitFlashTimer - dt).coerceAtLeast(0f)
            if (seg.hp > 0f) {
                seg.x = goose.anchorX + seg.targetOffsetX
                seg.y = goose.anchorY
            }
        }

        goose.fireTimer -= dt
        if (goose.fireTimer <= 0f) {
            goose.fireTimer = (1.15f / projSpeedMult).coerceAtLeast(0.55f)
            val spd = 265f * projSpeedMult
            fireAimedBullet(goose.anchorX - 72f, goose.anchorY - 6f, player.x, player.centerY, spd, projectiles)
            fireAimedBullet(goose.anchorX - 10f, goose.anchorY - 14f, player.x, player.centerY - 30f, spd, projectiles)
        }

        goose.missileTimer -= dt
        if (goose.missileTimer <= 0f) {
            goose.missileTimer = (2.8f / projSpeedMult).coerceAtLeast(1.4f)
            events.add(CombatEvent.PlaySfx(SoundCue.MISSILE_LAUNCH))
            spawnHomingMissile(goose.anchorX - 40f, goose.anchorY - 18f)
        }
    }

    fun spawnBoss(boss: BossState, stage: StageConfig) {
        boss.active = true
        boss.type = stage.bossType
        boss.age = 0f
        boss.phaseTimer = 0f
        boss.fireTimer = 1.2f
        boss.specialTimer = 2.8f
        boss.citadelCycleTimer = 0f
        boss.parts.clear()

        val mult = stage.bossHpMultiplier
        when (stage.bossType) {
            BossType.GOLIATH_GUNSHIP -> {
                boss.x = 1080f
                boss.y = 300f
                boss.parts.add(BossPart("Nose Cannon", -74f, -6f, 26f, 20f, 180f * mult, 180f * mult))
                boss.parts.add(BossPart("Belly Rocket Bay", -10f, -34f, 34f, 20f, 210f * mult, 210f * mult))
                boss.parts.add(BossPart("Armored Core", 34f, 6f, 38f, 28f, 260f * mult, 260f * mult, isCore = true))
            }
            BossType.IRON_CRAWLER_TRAIN -> {
                boss.x = 1120f
                boss.y = CombatConstants.GROUND_Y + 34f
                boss.parts.add(BossPart("Lead Flak Car", -110f, 0f, 36f, 26f, 190f * mult, 190f * mult))
                boss.parts.add(BossPart("Mid Turret Car", -32f, 0f, 36f, 26f, 200f * mult, 200f * mult))
                boss.parts.add(BossPart("Rear Mortar Car", 46f, 0f, 36f, 26f, 200f * mult, 200f * mult))
                boss.parts.add(BossPart("Locomotive Reactor", 124f, 8f, 40f, 32f, 230f * mult, 230f * mult, isCore = true))
            }
            BossType.VALKYRIE_CARRIER -> {
                boss.x = 1090f
                boss.y = 315f
                boss.parts.add(BossPart("Forward Missile Pod", -78f, 14f, 28f, 22f, 240f * mult, 240f * mult))
                boss.parts.add(BossPart("Ventral Drone Bay", -6f, -32f, 42f, 22f, 280f * mult, 280f * mult))
                boss.parts.add(BossPart("Carrier Bridge", 56f, 8f, 44f, 30f, 440f * mult, 440f * mult, isCore = true))
            }
            BossType.MHC2_CITADEL -> {
                boss.x = 1060f
                boss.y = 215f
                boss.parts.add(BossPart("Upper Power Pylon", -46f, 88f, 26f, 24f, 280f * mult, 280f * mult, isShieldPylon = true, openWindow = true))
                boss.parts.add(BossPart("Lower Power Pylon", -46f, -88f, 26f, 24f, 280f * mult, 280f * mult, isShieldPylon = true, openWindow = true))
                boss.parts.add(BossPart("MH-C2 AI Core", 24f, 0f, 46f, 48f, 640f * mult, 640f * mult, isCore = true))
            }
        }
    }

    fun stepBoss(
        boss: BossState,
        player: PlayerState,
        projSpeedMult: Float,
        dt: Float,
        projectiles: MutableList<ProjectileEntity>,
        spawnDrone: (Float, Float) -> Unit,
        spawnMissile: (Float, Float) -> Unit,
        events: MutableList<CombatEvent>,
    ) {
        if (!boss.active) return
        boss.age += dt
        for (part in boss.parts) {
            if (part.hitFlashTimer > 0f) part.hitFlashTimer = (part.hitFlashTimer - dt).coerceAtLeast(0f)
        }

        val targetX = when (boss.type) {
            BossType.IRON_CRAWLER_TRAIN -> 720f + sin(boss.age * 0.9f) * 55f
            BossType.MHC2_CITADEL -> 780f
            else -> 755f + sin(boss.age * 1.1f) * 55f
        }
        boss.x += (targetX - boss.x) * (dt * 2.2f).coerceAtMost(1f)

        boss.y = when (boss.type) {
            BossType.IRON_CRAWLER_TRAIN -> CombatConstants.GROUND_Y + 34f
            BossType.MHC2_CITADEL -> 225f
            BossType.GOLIATH_GUNSHIP -> 295f + sin(boss.age * 1.5f) * 85f
            BossType.VALKYRIE_CARRIER -> 310f + sin(boss.age * 1.25f) * 75f
        }

        if (boss.type == BossType.MHC2_CITADEL) {
            boss.citadelCycleTimer += dt
            val open = (boss.citadelCycleTimer % 3.6f) < 2.1f
            for (p in boss.parts) {
                if (p.isShieldPylon) p.openWindow = open
            }
        }

        boss.fireTimer -= dt
        if (boss.fireTimer <= 0f && boss.x < 910f) {
            boss.fireTimer = (1.1f / projSpeedMult).coerceAtLeast(0.55f)
            val spd = 250f * projSpeedMult
            for (part in boss.parts) {
                if (!part.alive) continue
                val px = boss.x + part.offsetX - part.halfW * 0.5f
                val py = boss.y + part.offsetY
                if (part.isCore) {
                    for (angleDeg in listOf(155f, 180f, 205f)) {
                        val rad = (angleDeg * Math.PI / 180.0).toFloat()
                        projectiles.add(
                            ProjectileEntity(
                                fromPlayer = false,
                                x = px,
                                y = py,
                                vx = cos(rad) * spd,
                                vy = sin(rad) * spd,
                                damage = 1f,
                                radius = 5.5f,
                            ),
                        )
                    }
                } else {
                    fireAimedBullet(px, py, player.x, player.centerY, spd, projectiles)
                }
            }
        }

        boss.specialTimer -= dt
        if (boss.specialTimer <= 0f && boss.x < 910f) {
            boss.specialTimer = (3.1f / projSpeedMult).coerceAtLeast(1.5f)
            when (boss.type) {
                BossType.GOLIATH_GUNSHIP,
                BossType.IRON_CRAWLER_TRAIN -> {
                    events.add(CombatEvent.PlaySfx(SoundCue.MISSILE_LAUNCH))
                    spawnMissile(boss.x - 40f, boss.y - 10f)
                }
                BossType.VALKYRIE_CARRIER -> {
                    spawnDrone(boss.x - 20f, boss.y - 36f)
                    events.add(CombatEvent.PlaySfx(SoundCue.MISSILE_LAUNCH))
                    spawnMissile(boss.x - 60f, boss.y + 18f)
                }
                BossType.MHC2_CITADEL -> {
                    events.add(CombatEvent.PlaySfx(SoundCue.MISSILE_LAUNCH))
                    spawnMissile(boss.x - 50f, boss.y + 65f)
                    spawnMissile(boss.x - 50f, boss.y - 65f)
                }
            }
        }
    }

    fun fireAimedBullet(
        fromX: Float,
        fromY: Float,
        targetX: Float,
        targetY: Float,
        speed: Float,
        projectiles: MutableList<ProjectileEntity>,
    ) {
        val angle = atan2(targetY - fromY, targetX - fromX)
        projectiles.add(
            ProjectileEntity(
                fromPlayer = false,
                x = fromX,
                y = fromY,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed,
                damage = 1f,
                radius = 4.5f,
            ),
        )
    }

    // Internal marker list handled inside stepEnemies via helper callback pattern
    private val pendingMissiles = mutableListOf<Triple<Float, Float, Float>>()

    private fun MutableList<EnemyEntity>.addMissilePendingPlaceholder(x: Float, y: Float, mult: Float) {
        pendingMissiles.add(Triple(x, y, mult))
    }

    fun drainPendingRocketTruckMissiles(out: MutableList<Triple<Float, Float, Float>>) {
        if (pendingMissiles.isEmpty()) return
        out.addAll(pendingMissiles)
        pendingMissiles.clear()
    }
}
