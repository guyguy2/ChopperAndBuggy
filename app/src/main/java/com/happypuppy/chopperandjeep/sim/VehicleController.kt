package com.happypuppy.chopperandjeep.sim

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin vehicle physics, weapon tiers, Helicopter Focus, and Jeep Jump + 5-angle turret aiming.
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
            VehicleType.JEEP -> stepJeep(player, input, dt, projectiles, events)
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
        player.focusing = input.secondaryHeld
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

    private fun stepJeep(
        player: PlayerState,
        input: InputFrame,
        dt: Float,
        projectiles: MutableList<ProjectileEntity>,
        events: MutableList<CombatEvent>,
    ) {
        player.focusing = false
        player.pitchDeg = 0f

        val mx = input.moveX.coerceIn(-1f, 1f)
        val my = input.moveY.coerceIn(-1f, 1f)

        player.vx = mx * CombatConstants.JEEP_SPEED_X
        player.x = (player.x + player.vx * dt).coerceIn(CombatConstants.PLAY_MIN_X, CombatConstants.PLAY_MAX_X)

        // Update coyote & jump buffer timers
        if (player.grounded) {
            player.coyoteTimer = CombatConstants.JEEP_COYOTE_SEC
            player.jumpCutApplied = false
        } else if (player.coyoteTimer > 0f) {
            player.coyoteTimer = (player.coyoteTimer - dt).coerceAtLeast(0f)
        }

        if (input.secondaryJustPressed) {
            player.jumpBufferTimer = CombatConstants.JEEP_JUMP_BUFFER_SEC
        } else if (player.jumpBufferTimer > 0f) {
            player.jumpBufferTimer = (player.jumpBufferTimer - dt).coerceAtLeast(0f)
        }

        if (player.jumpBufferTimer > 0f && player.coyoteTimer > 0f) {
            player.vy = CombatConstants.JEEP_JUMP_IMPULSE
            player.grounded = false
            player.coyoteTimer = 0f
            player.jumpBufferTimer = 0f
            player.jumpCutApplied = false
            events.add(CombatEvent.PlaySfx(SoundCue.JEEP_JUMP))
        }

        // Variable jump height cut on early release while ascending
        if (!input.secondaryHeld && player.vy > 0f && !player.jumpCutApplied) {
            player.vy *= CombatConstants.JEEP_JUMP_CUT_FACTOR
            player.jumpCutApplied = true
        }

        // Apply gravity & ground contact
        if (!player.grounded || player.vy > 0f) {
            player.vy -= CombatConstants.JEEP_GRAVITY * dt
            player.y += player.vy * dt
            if (player.y <= CombatConstants.GROUND_Y) {
                player.y = CombatConstants.GROUND_Y
                if (player.vy < -60f) {
                    events.add(CombatEvent.PlaySfx(SoundCue.JEEP_LAND))
                }
                player.vy = 0f
                player.grounded = true
                player.jumpCutApplied = false
            }
        } else {
            player.y = CombatConstants.GROUND_Y
        }

        player.turretAngleDeg = resolveJeepTurretAngle(mx, my, player.turretAngleDeg)

        if (input.fireHeld && player.fireCooldown <= 0f) {
            fireJeepWeapons(player, projectiles, events)
        }
    }

    /**
     * Exact 5-angle turret aiming from stick (aimX, aimY): 0, 35, 80, 145, 180 deg.
     * Persists cleanly when stick returns to neutral, snaps to 0 deg when driving forward flat.
     */
    fun resolveJeepTurretAngle(aimX: Float, aimY: Float, previousAngleDeg: Float): Float {
        val mag = sqrt(aimX * aimX + aimY * aimY)
        if (mag < 0.25f) return previousAngleDeg
        return when {
            abs(aimX) < 0.35f && aimY >= 0.55f -> 80f
            aimX >= 0.15f && aimY >= 0.30f -> 35f
            aimX <= -0.25f && aimY >= 0.30f -> 145f
            aimX < -0.35f && aimY < 0.30f -> 180f
            else -> 0f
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
            if (lvl >= 3) {
                projectiles.add(
                    ProjectileEntity(
                        fromPlayer = true,
                        isWingman = isWingman,
                        x = noseX + 4f,
                        y = noseY,
                        vx = 735f * spd,
                        vy = 22f,
                        damage = dmg,
                        bossBonusMult = pierce,
                        radius = 5f,
                    ),
                )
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

    fun fireJeepWeapons(
        player: PlayerState,
        projectiles: MutableList<ProjectileEntity>,
        events: MutableList<CombatEvent>,
        damageScale: Float = 1f,
        isWingman: Boolean = false,
    ) {
        val lvl = player.weaponLevel.coerceIn(1, 3)
        player.fireCooldown = weaponInterval(lvl)
        val dmg = weaponDamage(lvl) * damageScale
        val baseSpeed = 660f * weaponSpeedMult(lvl)
        val pierce = bossArmorPierce(lvl)
        val rad = player.turretAngleDeg * DEG_TO_RAD
        val dirX = cos(rad)
        val dirY = sin(rad)
        val muzzleX = player.x + dirX * 20f
        val muzzleY = player.centerY + 8f + dirY * 18f
        val angled = player.turretAngleDeg > 10f && player.turretAngleDeg < 170f

        when (lvl) {
            1 -> projectiles.add(
                ProjectileEntity(
                    fromPlayer = true,
                    isWingman = isWingman,
                    x = muzzleX,
                    y = muzzleY,
                    vx = dirX * baseSpeed,
                    vy = dirY * baseSpeed,
                    damage = dmg,
                    bossBonusMult = pierce,
                    radius = 5f,
                    isAngledShot = angled,
                ),
            )
            2 -> {
                val perpX = -dirY * 4.5f
                val perpY = dirX * 4.5f
                projectiles.add(
                    ProjectileEntity(
                        fromPlayer = true,
                        isWingman = isWingman,
                        x = muzzleX + perpX,
                        y = muzzleY + perpY,
                        vx = dirX * baseSpeed,
                        vy = dirY * baseSpeed,
                        damage = dmg,
                        bossBonusMult = pierce,
                        radius = 5f,
                        isAngledShot = angled,
                    ),
                )
                projectiles.add(
                    ProjectileEntity(
                        fromPlayer = true,
                        isWingman = isWingman,
                        x = muzzleX - perpX,
                        y = muzzleY - perpY,
                        vx = dirX * baseSpeed,
                        vy = dirY * baseSpeed,
                        damage = dmg,
                        bossBonusMult = pierce,
                        radius = 5f,
                        isAngledShot = angled,
                    ),
                )
            }
            else -> {
                for (spreadDeg in listOf(-6f, 0f, 6f)) {
                    val sRad = (player.turretAngleDeg + spreadDeg) * DEG_TO_RAD
                    val sx = cos(sRad)
                    val sy = sin(sRad)
                    projectiles.add(
                        ProjectileEntity(
                            fromPlayer = true,
                            isWingman = isWingman,
                            x = muzzleX,
                            y = muzzleY,
                            vx = sx * baseSpeed,
                            vy = sy * baseSpeed,
                            damage = dmg,
                            bossBonusMult = pierce,
                            radius = 5f,
                            isAngledShot = angled,
                        ),
                    )
                }
            }
        }
        if (!isWingman) {
            events.add(CombatEvent.PlaySfx(SoundCue.JEEP_GUN))
        }
    }
}
