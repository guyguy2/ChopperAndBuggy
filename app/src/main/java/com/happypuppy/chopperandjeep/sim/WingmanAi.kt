package com.happypuppy.chopperandjeep.sim

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Deterministic AI Wingman partner controlling the complementary vehicle.
 * Deals 45% player damage, never pops Orange Pods or collects player pickups,
 * and never deducts player lives (enters a 6.0 s repair retreat if hit).
 */
object WingmanAi {
    fun stepWingman(
        wingman: WingmanState,
        player: PlayerState,
        enemies: List<EnemyEntity>,
        goose: GooseState,
        boss: BossState,
        projectiles: MutableList<ProjectileEntity>,
        events: MutableList<CombatEvent>,
        dt: Float,
    ) {
        if (!wingman.active) return
        wingman.animClock += dt
        if (wingman.fireCooldown > 0f) {
            wingman.fireCooldown = (wingman.fireCooldown - dt).coerceAtLeast(0f)
        }
        if (wingman.repairTimer > 0f) {
            wingman.repairTimer = (wingman.repairTimer - dt).coerceAtLeast(0f)
            // Retreat offscreen left while repairing
            wingman.x += (-60f - wingman.x) * (dt * 3f).coerceAtMost(1f)
            if (wingman.repairTimer <= 0f) {
                wingman.x = 120f
                wingman.y = if (wingman.vehicle == VehicleType.HELICOPTER) 310f else CombatConstants.GROUND_Y
                wingman.vy = 0f
                wingman.grounded = wingman.vehicle == VehicleType.JEEP
            }
            return
        }

        when (wingman.vehicle) {
            VehicleType.HELICOPTER -> stepAiHelicopter(wingman, enemies, goose, boss, projectiles, events, dt)
            VehicleType.JEEP -> stepAiJeep(wingman, player, enemies, goose, boss, projectiles, events, dt)
        }
    }

    private fun stepAiHelicopter(
        wingman: WingmanState,
        enemies: List<EnemyEntity>,
        goose: GooseState,
        boss: BossState,
        projectiles: MutableList<ProjectileEntity>,
        events: MutableList<CombatEvent>,
        dt: Float,
    ) {
        // Orbit upper-mid left/center airspace (y ~ 260..390)
        val patrolX = 220f + sin(wingman.animClock * 0.9f) * 55f
        val patrolY = 325f + sin(wingman.animClock * 1.5f) * 58f
        var steerX = (patrolX - wingman.x) * 2.2f
        var steerY = (patrolY - wingman.y) * 2.2f

        // Simple repulsion vector away from incoming enemy projectiles
        for (p in projectiles) {
            if (p.fromPlayer) continue
            val dx = wingman.x - p.x
            val dy = wingman.y - p.y
            val distSq = dx * dx + dy * dy
            if (distSq in 1f..9000f) {
                val dist = sqrt(distSq)
                val push = (95f - dist) * 4.5f
                steerX += (dx / dist) * push
                steerY += (dy / dist) * push
            }
        }

        wingman.vx = steerX.coerceIn(-CombatConstants.HELI_SPEED_X * 0.85f, CombatConstants.HELI_SPEED_X * 0.85f)
        wingman.vy = steerY.coerceIn(-CombatConstants.HELI_SPEED_Y * 0.85f, CombatConstants.HELI_SPEED_Y * 0.85f)
        wingman.x = (wingman.x + wingman.vx * dt).coerceIn(72f, 440f)
        wingman.y = (wingman.y + wingman.vy * dt).coerceIn(220f, 440f)

        val hasThreat = enemies.any { it.x > wingman.x - 40f } || goose.active || boss.active
        if (hasThreat && wingman.fireCooldown <= 0f) {
            val proxy = PlayerState(
                vehicle = VehicleType.HELICOPTER,
                x = wingman.x,
                y = wingman.y,
                weaponLevel = 1,
                focusing = false,
            )
            VehicleController.fireHelicopterWeapons(
                player = proxy,
                projectiles = projectiles,
                events = events,
                damageScale = CombatConstants.WINGMAN_DAMAGE_MULT,
                isWingman = true,
            )
            wingman.fireCooldown = 0.24f
        }
    }

    private fun stepAiJeep(
        wingman: WingmanState,
        player: PlayerState,
        enemies: List<EnemyEntity>,
        goose: GooseState,
        boss: BossState,
        projectiles: MutableList<ProjectileEntity>,
        events: MutableList<CombatEvent>,
        dt: Float,
    ) {
        // Patrol lower-left highway (x ~ 110..340)
        val patrolX = (210f + sin(wingman.animClock * 0.75f) * 95f).coerceIn(110f, 340f)
        wingman.vx = ((patrolX - wingman.x) * 2.4f).coerceIn(-CombatConstants.JEEP_SPEED_X * 0.8f, CombatConstants.JEEP_SPEED_X * 0.8f)
        wingman.x = (wingman.x + wingman.vx * dt).coerceIn(80f, 380f)

        // Lookahead check for ground hazards (ROLLING_MINE, DIGGER_TRUCK) & low shells
        var hazardAhead = false
        for (e in enemies) {
            if (e.type == EnemyType.ROLLING_MINE || e.type == EnemyType.DIGGER_TRUCK) {
                val dx = e.x - wingman.x
                if (dx in -18f..92f) {
                    hazardAhead = true
                    break
                }
            }
        }
        if (!hazardAhead) {
            for (p in projectiles) {
                if (!p.fromPlayer && p.y < CombatConstants.GROUND_Y + 34f && abs(p.x - wingman.x) < 75f) {
                    hazardAhead = true
                    break
                }
            }
        }

        if (hazardAhead && wingman.grounded) {
            wingman.vy = CombatConstants.JEEP_JUMP_IMPULSE
            wingman.grounded = false
        }

        if (!wingman.grounded) {
            wingman.vy -= CombatConstants.JEEP_GRAVITY * dt
            wingman.y += wingman.vy * dt
            if (wingman.y <= CombatConstants.GROUND_Y) {
                wingman.y = CombatConstants.GROUND_Y
                wingman.vy = 0f
                wingman.grounded = true
            }
        } else {
            wingman.y = CombatConstants.GROUND_Y
        }

        // Aim turret toward nearest threat using the 5 discrete turret angles
        val target = findNearestThreat(wingman.x, wingman.centerY, enemies, goose, boss)
        if (target != null) {
            val angleDeg = (atan2(target.second - wingman.centerY, target.first - wingman.x) * 180.0 / Math.PI).toFloat()
            wingman.turretAngleDeg = snapToFiveAngles(angleDeg)
            if (wingman.fireCooldown <= 0f) {
                val proxy = PlayerState(
                    vehicle = VehicleType.JEEP,
                    x = wingman.x,
                    y = wingman.y,
                    turretAngleDeg = wingman.turretAngleDeg,
                    weaponLevel = 1,
                )
                VehicleController.fireJeepWeapons(
                    player = proxy,
                    projectiles = projectiles,
                    events = events,
                    damageScale = CombatConstants.WINGMAN_DAMAGE_MULT,
                    isWingman = true,
                )
                wingman.fireCooldown = 0.25f
            }
        } else {
            wingman.turretAngleDeg = if (player.x > wingman.x) 35f else 0f
        }
    }

    fun damageWingman(wingman: WingmanState, events: MutableList<CombatEvent>) {
        if (!wingman.isOperational) return
        wingman.repairTimer = CombatConstants.WINGMAN_REPAIR_SEC
        events.add(CombatEvent.PlaySfx(SoundCue.EXPLOSION_SMALL))
    }

    private fun findNearestThreat(
        x: Float,
        y: Float,
        enemies: List<EnemyEntity>,
        goose: GooseState,
        boss: BossState,
    ): Pair<Float, Float>? {
        var bestDistSq = Float.MAX_VALUE
        var bestPos: Pair<Float, Float>? = null
        for (e in enemies) {
            val dx = e.x - x
            val dy = e.centerY - y
            val d2 = dx * dx + dy * dy
            if (d2 < bestDistSq) {
                bestDistSq = d2
                bestPos = e.x to e.centerY
            }
        }
        if (bestPos != null) return bestPos
        if (goose.active && !goose.segments.isEmpty()) {
            return goose.anchorX to goose.anchorY
        }
        if (boss.active) {
            return boss.x to boss.y
        }
        return null
    }

    private fun snapToFiveAngles(deg: Float): Float {
        val candidates = floatArrayOf(0f, 35f, 80f, 145f, 180f)
        var best = 0f
        var bestDiff = Float.MAX_VALUE
        for (c in candidates) {
            val diff = abs(deg - c)
            if (diff < bestDiff) {
                bestDiff = diff
                best = c
            }
        }
        return best
    }
}
