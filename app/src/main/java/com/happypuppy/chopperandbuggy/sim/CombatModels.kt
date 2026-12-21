package com.happypuppy.chopperandbuggy.sim

import kotlin.math.pow

/**
 * Pure-Kotlin constants, entity state structs, events, HUD snapshot, and WCAG color tokens
 * for Chopper & Buggy. Zero android.* or com.badlogic.gdx.* imports.
 */
object CombatConstants {
    const val WORLD_W = 960f
    const val WORLD_H = 540f
    const val GROUND_Y = 74f
    const val HUD_TOP_Y = 488f
    const val HUD_HEIGHT = WORLD_H - HUD_TOP_Y
    const val PLAY_MIN_X = 44f
    const val PLAY_MAX_X = 916f
    const val HELI_MIN_Y = 104f
    const val HELI_MAX_Y = 466f

    // Widened off-screen horizontal bounds to prevent pop-in/out on 20:9+ displays
    const val OFFSCREEN_LEFT_DESPAWN_X = -200f
    const val OFFSCREEN_RIGHT_SPAWN_X = WORLD_W + 190f
    const val OFFSCREEN_RIGHT_DESPAWN_X = WORLD_W + 460f
    const val PROJECTILE_DESPAWN_LEFT_X = -180f
    const val PROJECTILE_DESPAWN_RIGHT_X = WORLD_W + 180f

    const val FIXED_STEP = 1f / 60f
    const val MAX_RAW_DT = 0.05f
    const val MAX_SUBSTEPS = 4

    const val HELI_SPEED_X = 260f
    const val HELI_SPEED_Y = 230f
    const val HELI_FOCUS_SPEED_MULT = 0.82f
    const val HELI_HITBOX_W = 26f
    const val HELI_HITBOX_H = 16f

    const val BUGGY_SPEED_X = 245f
    const val BUGGY_HITBOX_W = 24f
    const val BUGGY_HITBOX_H = 18f
    const val BUGGY_JUMP_IMPULSE = 430f
    const val BUGGY_GRAVITY = 1150f
    const val BUGGY_JUMP_CUT_FACTOR = 0.55f
    const val BUGGY_JUMP_BUFFER_SEC = 0.08f
    const val BUGGY_COYOTE_SEC = 0.06f
    const val BUGGY_TURRET_ANGLE_DEG = 45f

    const val WINGMAN_DAMAGE_MULT = 0.45f
    const val WINGMAN_REPAIR_SEC = 6.0f

    const val SHIELD_DURATION_SEC = 8.0f
    const val SHIELD_ORB_HITS_TO_SHATTER = 4
    const val SHRAPNEL_BOLT_COUNT = 24
    const val SHRAPNEL_BOSS_DAMAGE = 120f

    const val RESPAWN_INVULN_SEC = 2.5f
    const val RESPAWN_BULLET_CLEAR_RADIUS = 140f

    const val INITIAL_LIVES = 3
    const val MAX_LIVES = 5
    const val GOOSE_KILL_THRESHOLD = 30
    const val GOOSE_WARNING_SEC = 1.4f
    const val GOLD_SQUAD_BONUS = 1000
    const val GOLD_SQUAD_GOOSE_METER_BOOST = 6
    const val OVERDRIVE_CORE_BONUS = 2000
}

enum class VehicleType {
    HELICOPTER,
    BUGGY,
}

enum class PlayMode {
    SOLO,
    WINGMAN,
}

enum class GamePhase {
    INTRO,
    READY,
    PLAYING,
    PAUSED,
    STAGE_CLEAR,
    GAME_OVER,
}

enum class BiomeType {
    DESERT,
    CITY,
    SNOW,
    FORTRESS,
}

enum class EnemyType(
    val isGround: Boolean,
    val baseHp: Float,
    val baseScore: Int,
    val halfW: Float,
    val halfH: Float,
) {
    SCOUT_COPTER(false, 20f, 150, 22f, 14f),
    SCOUT_COPTER_GOLD(false, 22f, 150, 22f, 14f),
    HOMING_MISSILE(false, 10f, 100, 14f, 8f),
    CLAMSHELL_AA(true, 45f, 300, 22f, 18f),
    BATTLE_TANK(true, 70f, 400, 32f, 18f),
    ROCKET_TRUCK(true, 55f, 350, 30f, 18f),
    DIGGER_TRUCK(true, 45f, 250, 28f, 16f),
    ROLLING_MINE(true, 18f, 100, 14f, 14f),
}

enum class BossType(
    val displayName: String,
    val totalHp: Float,
) {
    GOLIATH_GUNSHIP("GOLIATH GUNSHIP", 650f),
    IRON_CRAWLER_TRAIN("IRON CRAWLER TRAIN", 820f),
    VALKYRIE_CARRIER("VALKYRIE CARRIER", 960f),
    MHC2_CITADEL("MH-C2 CITADEL", 1200f),
}

enum class MusicMode {
    FULL_ARCADE,
    AMIGA_CLASSIC,
    OFF,
}

enum class SoundCue {
    HELI_GUN,
    BUGGY_GUN,
    BUGGY_JUMP,
    BUGGY_LAND,
    ROTOR_LOOP,
    RICOCHET_METAL,
    GOOSE_KLAXON,
    GOOSE_ASSEMBLE,
    ENEMY_HIT,
    EXPLOSION_SMALL,
    EXPLOSION_LARGE,
    BOSS_EXPLODE,
    MISSILE_LAUNCH,
    POD_POP,
    SHIELD_PICKUP,
    SHRAPNEL_NUKE,
    WEAPON_UPGRADE,
    FORMATION_BONUS,
    EXTRA_LIFE,
    PLAYER_DIE,
    STAGE_CLEAR,
    UI_CLICK,
}

/** Deterministic SplitMix64 PRNG in pure Kotlin. */
class SplitMix64(seed: Long) {
    private var state: Long = if (seed == 0L) 0x9E3779B97F4A7C15UL.toLong() else seed

    fun nextLong(): Long {
        state += 0x9E3779B97F4A7C15UL.toLong()
        var z = state
        z = (z xor (z ushr 30)) * 0xBF58476D1CE4E5B9UL.toLong()
        z = (z xor (z ushr 27)) * 0x94D049BB133111EBUL.toLong()
        return z xor (z ushr 31)
    }

    fun nextFloat(): Float {
        val bits = (nextLong() ushr 40) and 0xFFFFFFL
        return bits.toFloat() / 16777216f
    }

    fun nextRange(min: Float, max: Float): Float = min + (max - min) * nextFloat()

    fun nextInt(bound: Int): Int {
        require(bound > 0) { "bound must be positive" }
        val r = (nextLong() ushr 1) % bound.toLong()
        return r.toInt()
    }
}

data class InputFrame(
    var moveX: Float = 0f,
    var moveY: Float = 0f,
    var fireHeld: Boolean = false,
    var secondaryHeld: Boolean = false,
    var secondaryJustPressed: Boolean = false,
) {
    fun set(
        moveX: Float = 0f,
        moveY: Float = 0f,
        fireHeld: Boolean = false,
        secondaryHeld: Boolean = false,
        secondaryJustPressed: Boolean = false,
    ): InputFrame {
        this.moveX = moveX
        this.moveY = moveY
        this.fireHeld = fireHeld
        this.secondaryHeld = secondaryHeld
        this.secondaryJustPressed = secondaryJustPressed
        return this
    }
}

data class PlayerState(
    var vehicle: VehicleType = VehicleType.HELICOPTER,
    var x: Float = 150f,
    var y: Float = 260f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var grounded: Boolean = false,
    var pitchDeg: Float = 0f,
    var turretAngleDeg: Float = CombatConstants.BUGGY_TURRET_ANGLE_DEG,
    var focusing: Boolean = false,
    var weaponLevel: Int = 1,
    var fireCooldown: Float = 0f,
    var shieldTimer: Float = 0f,
    var respawnInvulnTimer: Float = 0f,
    var jumpBufferTimer: Float = 0f,
    var coyoteTimer: Float = 0f,
    var jumpCutApplied: Boolean = false,
    var animClock: Float = 0f,
) {
    val halfW: Float
        get() = if (vehicle == VehicleType.HELICOPTER) CombatConstants.HELI_HITBOX_W * 0.5f else CombatConstants.BUGGY_HITBOX_W * 0.5f

    val halfH: Float
        get() = if (vehicle == VehicleType.HELICOPTER) CombatConstants.HELI_HITBOX_H * 0.5f else CombatConstants.BUGGY_HITBOX_H * 0.5f

    val centerY: Float
        get() = if (vehicle == VehicleType.HELICOPTER) y else y + 16f
}

data class WingmanState(
    var active: Boolean = false,
    var vehicle: VehicleType = VehicleType.BUGGY,
    var x: Float = 110f,
    var y: Float = CombatConstants.GROUND_Y,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var grounded: Boolean = true,
    var turretAngleDeg: Float = CombatConstants.BUGGY_TURRET_ANGLE_DEG,
    var fireCooldown: Float = 0f,
    var repairTimer: Float = 0f,
    var animClock: Float = 0f,
) {
    val isOperational: Boolean
        get() = active && repairTimer <= 0f

    val centerY: Float
        get() = if (vehicle == VehicleType.HELICOPTER) y else y + 16f
}

data class EnemyEntity(
    val id: Int,
    val type: EnemyType,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var hp: Float,
    var maxHp: Float,
    var age: Float = 0f,
    var fireTimer: Float = 1.1f,
    var clamshellOpen: Boolean = false,
    var clamshellTimer: Float = 1.6f,
    var baseY: Float = y,
    var formationId: Int = 0,
    var hitFlashTimer: Float = 0f,
) {
    val centerY: Float
        get() = if (type.isGround) y + type.halfH else y
}

enum class GooseSlot {
    FRONT,
    MID,
    TAIL,
}

data class GooseSegment(
    val slot: GooseSlot,
    var x: Float,
    var y: Float,
    var targetOffsetX: Float,
    var hp: Float,
    var maxHp: Float,
    var locked: Boolean = false,
    var hitFlashTimer: Float = 0f,
)

data class GooseState(
    var active: Boolean = false,
    var warningTimer: Float = 0f,
    var assembled: Boolean = false,
    var anchorX: Float = 740f,
    var anchorY: Float = 320f,
    var fireTimer: Float = 1.0f,
    var missileTimer: Float = 2.4f,
    var age: Float = 0f,
    val segments: MutableList<GooseSegment> = mutableListOf(),
) {
    val totalHp: Float
        get() {
            var sum = 0f
            for (i in 0 until segments.size) {
                val hp = segments[i].hp
                if (hp > 0f) sum += hp
            }
            return sum
        }

    val maxTotalHp: Float
        get() {
            var sum = 0f
            for (i in 0 until segments.size) {
                sum += segments[i].maxHp
            }
            return sum.coerceAtLeast(1f)
        }
}

data class BossPart(
    val label: String,
    var offsetX: Float,
    var offsetY: Float,
    var halfW: Float,
    var halfH: Float,
    var hp: Float,
    var maxHp: Float,
    var isCore: Boolean = false,
    var isShieldPylon: Boolean = false,
    var openWindow: Boolean = true,
    var hitFlashTimer: Float = 0f,
) {
    val alive: Boolean
        get() = hp > 0f
}

data class BossState(
    var active: Boolean = false,
    var type: BossType = BossType.GOLIATH_GUNSHIP,
    var x: Float = 1120f,
    var y: Float = 280f,
    var age: Float = 0f,
    var phaseTimer: Float = 0f,
    var fireTimer: Float = 1.2f,
    var specialTimer: Float = 3.0f,
    var citadelCycleTimer: Float = 0f,
    val parts: MutableList<BossPart> = mutableListOf(),
) {
    val totalHp: Float
        get() {
            var sum = 0f
            for (i in 0 until parts.size) {
                val hp = parts[i].hp
                if (hp > 0f) sum += hp
            }
            return sum
        }

    val maxTotalHp: Float
        get() {
            var sum = 0f
            for (i in 0 until parts.size) {
                sum += parts[i].maxHp
            }
            return sum.coerceAtLeast(1f)
        }
}

data class OrangePodEntity(
    val id: Int,
    var x: Float,
    var y: Float = CombatConstants.GROUND_Y,
    var cracked: Boolean = false,
)

data class ShieldOrbEntity(
    val id: Int,
    var x: Float,
    var y: Float,
    var baseY: Float,
    var vx: Float = -38f,
    var age: Float = 0f,
    var hitsRemaining: Int = CombatConstants.SHIELD_ORB_HITS_TO_SHATTER,
)

data class WeaponCoreEntity(
    val id: Int,
    var x: Float,
    var y: Float,
    var baseY: Float,
    var vx: Float = -42f,
    var age: Float = 0f,
)

data class ProjectileEntity(
    val fromPlayer: Boolean,
    val isWingman: Boolean = false,
    val isShrapnel: Boolean = false,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var damage: Float,
    var bossBonusMult: Float = 1f,
    var radius: Float = 5f,
    var isAngledShot: Boolean = false,
    var age: Float = 0f,
    var dead: Boolean = false,
)

data class ExplosionFx(
    var x: Float,
    var y: Float,
    var scale: Float = 1f,
    var age: Float = 0f,
    var duration: Float = 0.38f,
)

data class FloatingScorePopup(
    var x: Float,
    var y: Float,
    val text: String,
    val isBonus: Boolean = false,
    var age: Float = 0f,
    var duration: Float = 0.95f,
)

data class GoldFormationTracker(
    val formationId: Int,
    var spawned: Int = 0,
    var killed: Int = 0,
    var escaped: Boolean = false,
)

sealed interface CombatEvent {
    data class PlaySfx(val cue: SoundCue) : CombatEvent
    data class ScreenShake(val trauma: Float) : CombatEvent
    data class Haptic(val durationMs: Int) : CombatEvent
    data class ScorePopup(val x: Float, val y: Float, val text: String, val isBonus: Boolean = false) : CombatEvent
    data object ShrapnelNukeFlash : CombatEvent
    data object GooseWarning : CombatEvent
    data class StageCleared(val stageNumber: Int, val bonusPoints: Int) : CombatEvent
    data class ExtraLifeAwarded(val lives: Int) : CombatEvent
    data class GameOver(val finalScore: Int, val stageNumber: Int) : CombatEvent
}

data class HudSnapshot(
    val phase: GamePhase = GamePhase.INTRO,
    val vehicle: VehicleType = VehicleType.HELICOPTER,
    val playMode: PlayMode = PlayMode.SOLO,
    val biome: BiomeType = BiomeType.DESERT,
    val stageNumber: Int = 1,
    val loopNumber: Int = 1,
    val score: Int = 0,
    val highScore: Int = 0,
    val lives: Int = CombatConstants.INITIAL_LIVES,
    val weaponLevel: Int = 1,
    val shieldTimer: Float = 0f,
    val gooseWarning: Boolean = false,
    val gooseActive: Boolean = false,
    val gooseHpRatio: Float = 0f,
    val bossActive: Boolean = false,
    val bossName: String = "",
    val bossHpRatio: Float = 0f,
    val stageClearBonus: Int = 0,
    val isNewBest: Boolean = false,
)

data class GameSettings(
    val soundEnabled: Boolean = true,
    val musicMode: MusicMode = MusicMode.FULL_ARCADE,
    val hapticsEnabled: Boolean = true,
    val autoFire: Boolean = false,
    val defaultPlayMode: PlayMode = PlayMode.SOLO,
    val reducedMotion: Boolean = false,
)

/**
 * Pure-Kotlin Option A dark-first palette tokens and WCAG contrast math.
 * Used by both runtime UI rendering and JVM ThemeContrastTest.
 */
object UiThemeTokens {
    const val BG_CANVAS_HEX = 0x0B1020
    const val SURFACE_HUD_HEX = 0x11182C
    const val SURFACE_CARD_HEX = 0x11182C
    const val SURFACE_ELEVATED_HEX = 0x18223D
    const val SURFACE_ELEVATED_PRESSED_HEX = 0x24345C
    const val BORDER_SUBTLE_HEX = 0x2B3A5C
    const val TOGGLE_OFF_TRACK_HEX = 0x64748B
    const val SCRIM_MODAL_HEX = 0x070B16

    const val TEXT_PRIMARY_HEX = 0xF8FAFC
    const val TEXT_SECONDARY_HEX = 0x94A3B8

    const val ACCENT_PRIMARY_HEX = 0x22D3EE
    const val ACCENT_PRIMARY_PRESSED_HEX = 0x67E8F9
    const val ACCENT_WARN_HEX = 0xF59E0B
    const val ACCENT_DANGER_HEX = 0xFB7185
    const val ACCENT_SUCCESS_HEX = 0x34D399
    const val ACCENT_SUCCESS_PRESSED_HEX = 0x6EE7B7

    fun relativeLuminance(rgbHex: Int): Double {
        val r = linearize(((rgbHex ushr 16) and 0xFF) / 255.0)
        val g = linearize(((rgbHex ushr 8) and 0xFF) / 255.0)
        val b = linearize((rgbHex and 0xFF) / 255.0)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    fun contrastRatio(fgHex: Int, bgHex: Int): Double {
        val l1 = relativeLuminance(fgHex)
        val l2 = relativeLuminance(bgHex)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun linearize(channel: Double): Double =
        if (channel <= 0.03928) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)
}
