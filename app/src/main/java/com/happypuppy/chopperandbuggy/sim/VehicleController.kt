package com.happypuppy.chopperandbuggy.sim

import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure-Kotlin vehicle physics, weapon tiers, Helicopter Focus, and Buggy Jump + simultaneous forward & 45-deg upward roof turret.
 */
object VehicleController {
    private const val DEG_TO_RAD = (Math.PI / 180.0).toFloat()

    fun stepPlayer(
        player: PlayerState,
        input: InputFrame,
        dt: Float,
        projectiles: MutableList<ProjectileEntity>,
        events: MutableList<CombatEvent>,
    ) {
        player.animClock += dt
        if (player.fireCooldown > 0f) player.fireCooldown = (player.fireCooldown - dt).coerceAtLeast(0f)
        if (player.shieldTimer > 0f) player.shieldTimer = (player.shieldTimer - dt).coerceAtLeast(0f)
        if (player.respawnInvulnTimer > 0f) player.respawnInvulnTimer = (player.respawnInvulnTimer - dt).coerceAtLeast(0f)

        when (player.vehicle) {
            VehicleType.HELICOPTER -> stepHelicopter(player, input, dt, projectiles, events)
            VehicleType.BUGGY -> stepBuggy(player, input, dt, projectiles, events)
        }
    }

    private fun stepHelicopter(
        player: PlayerState,
        input: InputFrame,
        dt: Float,
        projectiles: MutableList<ProjectileEntity>,
        events: MutableList<CombatEvent>,
    ) {
        player.grounded = false
        if (input.secondaryJustPressed) {
            player.focusing = !player.focusing
            events.add(CombatEvent.PlaySfx(SoundCue.UI_CLICK))
        }
        val focusMult = if (player.focusing) CombatConstants.HELI_FOCUS_SPEED_MULT else 1f
        val mx = input.moveX.coerceIn(-1f, 1f)
        val my = input.moveY.coerceIn(-1f, 1f)

        player.vx = mx * CombatConstants.HELI_SPEED_X * focusMult
        player.vy = my * CombatConstants.HELI_SPEED_Y
        player.x = (player.x + player.vx * dt).coerceIn(CombatConstants.PLAY_MIN_X, CombatConstants.PLAY_MAX_X)
        player.y = (player.y + player.vy * dt).coerceIn(CombatConstants.HELI_MIN_Y, CombatConstants.HELI_MAX_Y)

        val targetPitch = (-mx * 10f).coerceIn(-10f, 10f)
        player.pitchDeg += (targetPitch - player.pitchDeg) * (dt * 12f).coerceAtMost(1f)

        if (input.fireHeld && player.fireCooldown <= 0f) {
            fireHelicopterWeapons(player, projectiles, events)
        }
    }

    private fun stepBuggy(
        player: PlayerState,
        input: InputFrame,
        dt: Float,
        projectiles: MutableList<ProjectileEntity>,
        events: MutableList<CombatEvent>,
    ) {
        player.focusing = false
        player.pitchDeg = 0f

        val mx = input.moveX.coerceIn(-1f, 1f)

        player.vx = mx * CombatConstants.BUGGY_SPEED_X
        player.x = (player.x + player.vx * dt).coerceIn(CombatConstants.PLAY_MIN_X, CombatConstants.PLAY_MAX_X)

        // Update coyote & jump buffer timers
        if (player.grounded) {
            player.coyoteTimer = CombatConstants.BUGGY_COYOTE_SEC
            player.jumpCutApplied = false
        } else if (player.coyoteTimer > 0f) {
            player.coyoteTimer = (player.coyoteTimer - dt).coerceAtLeast(0f)
        }

        if (input.secondaryJustPressed) {
            player.jumpBufferTimer = CombatConstants.BUGGY_JUMP_BUFFER_SEC
        } else if (player.jumpBufferTimer > 0f) {
            player.jumpBufferTimer = (player.jumpBufferTimer - dt).coerceAtLeast(0f)
        }

        if (player.jumpBufferTimer > 0f && player.coyoteTimer > 0f) {
            player.vy = CombatConstants.BUGGY_JUMP_IMPULSE
            player.grounded = false
            player.coyoteTimer = 0f
            player.jumpBufferTimer = 0f
            player.jumpCutApplied = false
            events.add(CombatEvent.PlaySfx(SoundCue.BUGGY_JUMP))
        }

        // Variable jump height cut on early release while ascending
        if (!input.secondaryHeld && player.vy > 0f && !player.jumpCutApplied) {
            player.vy *= CombatConstants.BUGGY_JUMP_CUT_FACTOR
            player.jumpCutApplied = true
        }

        // Apply gravity & ground contact
        if (!player.grounded || player.vy > 0f) {
            player.vy -= CombatConstants.BUGGY_GRAVITY * dt
            player.y += player.vy * dt
            if (player.y <= CombatConstants.GROUND_Y) {
                player.y = CombatConstants.GROUND_Y
                if (player.vy < -60f) {
                    events.add(CombatEvent.PlaySfx(SoundCue.BUGGY_LAND))
                }
                player.vy = 0f
                player.grounded = true
                player.jumpCutApplied = false
            }
        } else {
            player.y = CombatConstants.GROUND_Y
        }

        player.turretAngleDeg = CombatConstants.BUGGY_TURRET_ANGLE_DEG

        if (input.fireHeld && player.fireCooldown <= 0f) {
            fireBuggyWeapons(player, projectiles, events)
        }
    }

    fun weaponInterval(level: Int): Float = when (level) {
        1 -> 0.15f
        2 -> 0.12f
        else -> 0.11f
    }

    private fun weaponDamage(level: Int): Float = when (level) {
        1 -> 10f
        else -> 12f
    }

    private fun weaponSpeedMult(level: Int): Float = if (level >= 2) 1.12f else 1f
    private fun bossArmorPierce(level: Int): Float = if (level >= 3) 1.15f else 1f

    fun fireHelicopterWeapons(
        player: PlayerState,
        projectiles: MutableList<ProjectileEntity>,
        events: MutableList<CombatEvent>,
        damageScale: Float = 1f,
        isWingman: Boolean = false,
    ) {
        val lvl = player.weaponLevel.coerceIn(1, 3)
        player.fireCooldown = weaponInterval(lvl)
        val dmg = weaponDamage(lvl) * damageScale
        val spd = weaponSpeedMult(lvl)
        val pierce = bossArmorPierce(lvl)
        val noseX = player.x + 28f
        val noseY = player.y + 2f

        if (player.focusing) {
            // Focus concentrates all barrels straight forward in a tight high-DPS stream
            when (lvl) {
                1 -> {
                    projectiles.add(
                        ProjectileEntity(
                            fromPlayer = true,
                            isWingman = isWingman,
                            x = noseX,
                            y = noseY + 4f,
                            vx = 720f * spd,
                            vy = 0f,
                            damage = dmg,
                            bossBonusMult = pierce,
                            radius = 5f,
                        ),
                    )
                    projectiles.add(
                        ProjectileEntity(
                            fromPlayer = true,
                            isWingman = isWingman,
                            x = noseX,
                            y = noseY - 4f,
                            vx = 720f * spd,
                            vy = 0f,
                            damage = dmg,
                            bossBonusMult = pierce,
                            radius = 5f,
                        ),
                    )
                }
                2 -> {
                    projectiles.add(
                        ProjectileEntity(
                            fromPlayer = true,
                            isWingman = isWingman,
                            x = noseX + 2f,
                            y = noseY + 3.5f,
                            vx = 720f * spd,
                            vy = 0f,
                            damage = dmg,
                            bossBonusMult = pierce,
                            radius = 5f,
                        ),
                    )
                    projectiles.add(
                        ProjectileEntity(
                            fromPlayer = true,
                            isWingman = isWingman,
                            x = noseX + 2f,
                            y = noseY - 3.5f,
                            vx = 720f * spd,
                            vy = 0f,
                            damage = dmg,
                            bossBonusMult = pierce,
                            radius = 5f,
                        ),
                    )
                    projectiles.add(
                        ProjectileEntity(
                            fromPlayer = true,
                            isWingman = isWingman,
                            x = noseX - 4f,
                            y = noseY + 10.5f,
                            vx = 720f * spd,
                            vy = 0f,
                            damage = dmg,
                            bossBonusMult = pierce,
                            radius = 5f,
                        ),
                    )
                    projectiles.add(
                        ProjectileEntity(
                            fromPlayer = true,
                            isWingman = isWingman,
                            x = noseX - 4f,
                            y = noseY - 10.5f,
                            vx = 720f * spd,
                            vy = 0f,
                            damage = dmg,
                            bossBonusMult = pierce,
                            radius = 5f,
                        ),
                    )
                }
                else -> {
                    projectiles.add(
                        ProjectileEntity(
                            fromPlayer = true,
                            isWingman = isWingman,
                            x = noseX + 4f,
                            y = noseY,
                            vx = 735f * spd,
                            vy = 0f,
                            damage = dmg,
                            bossBonusMult = pierce,
                            radius = 5f,
                        ),
                    )
                    projectiles.add(
                        ProjectileEntity(
                            fromPlayer = true,
                            isWingman = isWingman,
                            x = noseX,
                            y = noseY + 5.5f,
                            vx = 720f * spd,
                            vy = 0f,
                            damage = dmg,
                            bossBonusMult = pierce,
                            radius = 5f,
                        ),
                    )
                    projectiles.add(
                        ProjectileEntity(
                            fromPlayer = true,
                            isWingman = isWingman,
                            x = noseX,
                            y = noseY - 5.5f,
                            vx = 720f * spd,
                            vy = 0f,
                            damage = dmg,
                            bossBonusMult = pierce,
                            radius = 5f,
                        ),
                    )
                    projectiles.add(
                        ProjectileEntity(
                            fromPlayer = true,
                            isWingman = isWingman,
                            x = noseX - 4f,
                            y = noseY + 11f,
                            vx = 720f * spd,
                            vy = 0f,
                            damage = dmg,
                            bossBonusMult = pierce,
                            radius = 5f,
                        ),
                    )
                    projectiles.add(
                        ProjectileEntity(
                            fromPlayer = true,
                            isWingman = isWingman,
                            x = noseX - 4f,
                            y = noseY - 11f,
                            vx = 720f * spd,
                            vy = 0f,
                            damage = dmg,
                            bossBonusMult = pierce,
                            radius = 5f,
                        ),
                    )
                }
            }
        } else {
            // Forward horizontal stream
            when (lvl) {
                1 -> projectiles.add(
                    ProjectileEntity(
                        fromPlayer = true,
                        isWingman = isWingman,
                        x = noseX,
                        y = noseY,
                        vx = 680f * spd,
                        vy = 0f,
                        damage = dmg,
                        bossBonusMult = pierce,
                        radius = 5f,
                    ),
                )
                2 -> {
                    projectiles.add(
                        ProjectileEntity(
                            fromPlayer = true,
                            isWingman = isWingman,
                            x = noseX,
                            y = noseY + 5f,
                            vx = 680f * spd,
                            vy = 0f,
                            damage = dmg,
                            bossBonusMult = pierce,
                            radius = 5f,
                        ),
                    )
                    projectiles.add(
                        ProjectileEntity(
                            fromPlayer = true,
                            isWingman = isWingman,
                            x = noseX,
                            y = noseY - 5f,
                            vx = 680f * spd,
                            vy = 0f,
                            damage = dmg,
                            bossBonusMult = pierce,
                            radius = 5f,
                        ),
                    )
                }
                else -> {
                    projectiles.add(
                        ProjectileEntity(
                            fromPlayer = true,
                            isWingman = isWingman,
                            x = noseX,
                            y = noseY,
                            vx = 690f * spd,
                            vy = 0f,
                            damage = dmg,
                            bossBonusMult = pierce,
                            radius = 5f,
                        ),
                    )
                    projectiles.add(
                        ProjectileEntity(
                            fromPlayer = true,
                            isWingman = isWingman,
                            x = noseX - 2f,
                            y = noseY + 6f,
                            vx = 680f * spd,
                            vy = 55f,
                            damage = dmg,
                            bossBonusMult = pierce,
                            radius = 5f,
                        ),
                    )
                    projectiles.add(
                        ProjectileEntity(
                            fromPlayer = true,
                            isWingman = isWingman,
                            x = noseX - 2f,
                            y = noseY - 6f,
                            vx = 680f * spd,
                            vy = -55f,
                            damage = dmg,
                            bossBonusMult = pierce,
                            radius = 5f,
                        ),
                    )
                }
            }

            // Downward-angled ground cannon (-40 deg: vx = +490, vy = -410)
            projectiles.add(
                ProjectileEntity(
                    fromPlayer = true,
                    isWingman = isWingman,
                    x = player.x + 12f,
                    y = player.y - 10f,
                    vx = 490f * spd,
                    vy = -410f * spd,
                    damage = dmg,
                    bossBonusMult = pierce,
                    radius = 5f,
                    isAngledShot = true,
                ),
            )
            if (lvl >= 2) {
                projectiles.add(
                    ProjectileEntity(
                        fromPlayer = true,
                        isWingman = isWingman,
                        x = player.x + 6f,
                        y = player.y - 12f,
                        vx = 460f * spd,
                        vy = -435f * spd,
                        damage = dmg,
                        bossBonusMult = pierce,
                        radius = 5f,
                        isAngledShot = true,
                    ),
                )
            }
        }
        if (!isWingman) {
            events.add(CombatEvent.PlaySfx(SoundCue.HELI_GUN))
        }
    }

    fun fireBuggyWeapons(
        player: PlayerState,
        projectiles: MutableList<ProjectileEntity>,
        events: MutableList<CombatEvent>,
        damageScale: Float = 1f,
        isWingman: Boolean = false,
    ) {
        val lvl = player.weaponLevel.coerceIn(1, 3)
        player.fireCooldown = weaponInterval(lvl)
        val dmg = weaponDamage(lvl) * damageScale
        val spd = weaponSpeedMult(lvl)
        val baseSpeed = 660f * spd
        val pierce = bossArmorPierce(lvl)

        // Stream 1: Straight-forward cannon (0 deg)
        val fwdX = player.x + 26f
        val fwdY = player.y + 25f
        when (lvl) {
            1 -> projectiles.add(
                ProjectileEntity(
                    fromPlayer = true,
                    isWingman = isWingman,
                    x = fwdX,
                    y = fwdY,
                    vx = baseSpeed,
                    vy = 0f,
                    damage = dmg,
                    bossBonusMult = pierce,
                    radius = 5f,
                    isAngledShot = false,
                ),
            )
            2 -> {
                projectiles.add(
                    ProjectileEntity(
                        fromPlayer = true,
                        isWingman = isWingman,
                        x = fwdX,
                        y = fwdY + 4.5f,
                        vx = baseSpeed,
                        vy = 0f,
                        damage = dmg,
                        bossBonusMult = pierce,
                        radius = 5f,
                        isAngledShot = false,
                    ),
                )
                projectiles.add(
                    ProjectileEntity(
                        fromPlayer = true,
                        isWingman = isWingman,
                        x = fwdX,
                        y = fwdY - 4.5f,
                        vx = baseSpeed,
                        vy = 0f,
                        damage = dmg,
                        bossBonusMult = pierce,
                        radius = 5f,
                        isAngledShot = false,
                    ),
                )
            }
            else -> {
                projectiles.add(
                    ProjectileEntity(
                        fromPlayer = true,
                        isWingman = isWingman,
                        x = fwdX,
                        y = fwdY,
                        vx = 670f * spd,
                        vy = 0f,
                        damage = dmg,
                        bossBonusMult = pierce,
                        radius = 5f,
                        isAngledShot = false,
                    ),
                )
                projectiles.add(
                    ProjectileEntity(
                        fromPlayer = true,
                        isWingman = isWingman,
                        x = fwdX - 2f,
                        y = fwdY + 5f,
                        vx = baseSpeed,
                        vy = 50f * spd,
                        damage = dmg,
                        bossBonusMult = pierce,
                        radius = 5f,
                        isAngledShot = false,
                    ),
                )
                projectiles.add(
                    ProjectileEntity(
                        fromPlayer = true,
                        isWingman = isWingman,
                        x = fwdX - 2f,
                        y = fwdY - 5f,
                        vx = baseSpeed,
                        vy = -50f * spd,
                        damage = dmg,
                        bossBonusMult = pierce,
                        radius = 5f,
                        isAngledShot = false,
                    ),
                )
            }
        }

        // Stream 2: Simultaneous 45-degree upward roof turret (+45 deg)
        val rad = CombatConstants.BUGGY_TURRET_ANGLE_DEG * DEG_TO_RAD
        val dirX = cos(rad)
        val dirY = sin(rad)
        val turretX = player.x - 2f + dirX * 18f
        val turretY = player.y + 38f + dirY * 18f
        if (lvl == 1) {
            projectiles.add(
                ProjectileEntity(
                    fromPlayer = true,
                    isWingman = isWingman,
                    x = turretX,
                    y = turretY,
                    vx = dirX * baseSpeed,
                    vy = dirY * baseSpeed,
                    damage = dmg,
                    bossBonusMult = pierce,
                    radius = 5f,
                    isAngledShot = true,
                ),
            )
        } else {
            val perpX = -dirY * 4.5f
            val perpY = dirX * 4.5f
            projectiles.add(
                ProjectileEntity(
                    fromPlayer = true,
                    isWingman = isWingman,
                    x = turretX + perpX,
                    y = turretY + perpY,
                    vx = dirX * baseSpeed,
                    vy = dirY * baseSpeed,
                    damage = dmg,
                    bossBonusMult = pierce,
                    radius = 5f,
                    isAngledShot = true,
                ),
            )
            projectiles.add(
                ProjectileEntity(
                    fromPlayer = true,
                    isWingman = isWingman,
                    x = turretX - perpX,
                    y = turretY - perpY,
                    vx = dirX * baseSpeed,
                    vy = dirY * baseSpeed,
                    damage = dmg,
                    bossBonusMult = pierce,
                    radius = 5f,
                    isAngledShot = true,
                ),
            )
        }

        if (!isWingman) {
            events.add(CombatEvent.PlaySfx(SoundCue.BUGGY_GUN))
        }
    }
}
