package com.happypuppy.chopperandbuggy.audio

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.utils.TimeUtils
import com.happypuppy.chopperandbuggy.sim.CombatEvent
import com.happypuppy.chopperandbuggy.sim.GamePhase
import com.happypuppy.chopperandbuggy.sim.GameSettings
import com.happypuppy.chopperandbuggy.sim.MusicMode
import com.happypuppy.chopperandbuggy.sim.SoundCue
import java.util.EnumMap

/**
 * Pure-Kotlin haptic coalescer preventing shorter pulses from canceling longer active vibrations.
 */
class HapticCoalescer {
    private var activeUntilMs: Long = 0L

    fun consider(nowMs: Long, durationMs: Int): Int {
        val clamped = durationMs.coerceIn(10, 120)
        val candidateEnd = nowMs + clamped
        if (candidateEnd <= activeUntilMs) return 0
        activeUntilMs = candidateEnd
        return clamped
    }
}

/**
 * Cooldown-throttled SFX pool (22 WAVs), rotor_loop.wav lifecycle management,
 * 3-mode music controller (Full Arcade / Amiga Classic / Off), haptics, and trauma shake.
 */
class CombatAudioController {
    private val sounds = EnumMap<SoundCue, Sound>(SoundCue::class.java)
    private val lastPlayedMs = EnumMap<SoundCue, Long>(SoundCue::class.java)
    private val hapticCoalescer = HapticCoalescer()

    private val titleMusic: Music = loadMusic("music/title_theme.wav", looping = true)
    private val combatMusic: Music = loadMusic("music/combat_theme.wav", looping = true)
    private val bossMusic: Music = loadMusic("music/boss_theme.wav", looping = true)
    private val victoryMusic: Music = loadMusic("music/victory_fanfare.wav", looping = false)

    private var activeMusic: Music? = null
    private var rotorLoopId: Long = -1L
    var shakeTrauma: Float = 0f
        private set

    init {
        loadSound(SoundCue.HELI_GUN, "sfx/heli_gun.wav")
        loadSound(SoundCue.BUGGY_GUN, "sfx/buggy_gun.wav")
        loadSound(SoundCue.BUGGY_JUMP, "sfx/buggy_jump.wav")
        loadSound(SoundCue.BUGGY_LAND, "sfx/buggy_land.wav")
        loadSound(SoundCue.ROTOR_LOOP, "sfx/rotor_loop.wav")
        loadSound(SoundCue.RICOCHET_METAL, "sfx/ricochet_metal.wav")
        loadSound(SoundCue.GOOSE_KLAXON, "sfx/goose_klaxon.wav")
        loadSound(SoundCue.GOOSE_ASSEMBLE, "sfx/goose_assemble.wav")
        loadSound(SoundCue.ENEMY_HIT, "sfx/enemy_hit.wav")
        loadSound(SoundCue.EXPLOSION_SMALL, "sfx/explosion_small.wav")
        loadSound(SoundCue.EXPLOSION_LARGE, "sfx/explosion_large.wav")
        loadSound(SoundCue.BOSS_EXPLODE, "sfx/boss_explode.wav")
        loadSound(SoundCue.MISSILE_LAUNCH, "sfx/missile_launch.wav")
        loadSound(SoundCue.POD_POP, "sfx/pod_pop.wav")
        loadSound(SoundCue.SHIELD_PICKUP, "sfx/shield_pickup.wav")
        loadSound(SoundCue.SHRAPNEL_NUKE, "sfx/shrapnel_nuke.wav")
        loadSound(SoundCue.WEAPON_UPGRADE, "sfx/weapon_upgrade.wav")
        loadSound(SoundCue.FORMATION_BONUS, "sfx/formation_bonus.wav")
        loadSound(SoundCue.EXTRA_LIFE, "sfx/extra_life.wav")
        loadSound(SoundCue.PLAYER_DIE, "sfx/player_die.wav")
        loadSound(SoundCue.STAGE_CLEAR, "sfx/stage_clear.wav")
        loadSound(SoundCue.UI_CLICK, "sfx/ui_click.wav")
    }

    private fun loadSound(cue: SoundCue, path: String) {
        sounds[cue] = Gdx.audio.newSound(Gdx.files.internal(path))
    }

    private fun loadMusic(path: String, looping: Boolean): Music =
        Gdx.audio.newMusic(Gdx.files.internal(path)).apply {
            isLooping = looping
            volume = 0.65f
        }

    fun playCue(cue: SoundCue, settings: GameSettings) {
        if (!settings.soundEnabled || cue == SoundCue.ROTOR_LOOP) return
        val sound = sounds[cue] ?: return
        val now = TimeUtils.millis()
        val cooldown = cooldownFor(cue)
        val prev = lastPlayedMs[cue] ?: 0L
        if (now - prev < cooldown) return
        lastPlayedMs[cue] = now

        val vol = when (cue) {
            SoundCue.HELI_GUN, SoundCue.BUGGY_GUN -> 0.42f
            SoundCue.ENEMY_HIT -> 0.48f
            SoundCue.SHRAPNEL_NUKE, SoundCue.BOSS_EXPLODE -> 0.85f
            else -> 0.68f
        }
        sound.play(vol)
    }

    fun processEvents(
        events: List<CombatEvent>,
        settings: GameSettings,
        effectiveReducedMotion: Boolean,
        onSpawnSparks: (Float, Float) -> Unit,
    ) {
        var maxHapticMs = 0
        for (i in 0 until events.size) {
            when (val ev = events[i]) {
                is CombatEvent.PlaySfx -> playCue(ev.cue, settings)
                is CombatEvent.ScreenShake -> {
                    if (!effectiveReducedMotion) {
                        shakeTrauma = (shakeTrauma + ev.trauma).coerceAtMost(1f)
                    }
                }
                is CombatEvent.Haptic -> {
                    if (settings.hapticsEnabled && ev.durationMs > maxHapticMs) {
                        maxHapticMs = ev.durationMs
                    }
                }
                is CombatEvent.ScorePopup -> onSpawnSparks(ev.x, ev.y)
                else -> {}
            }
        }
        if (maxHapticMs > 0) {
            val triggerMs = hapticCoalescer.consider(TimeUtils.millis(), maxHapticMs)
            if (triggerMs > 0) {
                Gdx.input.vibrate(triggerMs)
            }
        }
    }

    fun stepShake(dt: Float, effectiveReducedMotion: Boolean) {
        if (effectiveReducedMotion) {
            shakeTrauma = 0f
        } else if (shakeTrauma > 0f) {
            shakeTrauma = (shakeTrauma - dt * 2.2f).coerceAtLeast(0f)
        }
    }

    fun resetShake() {
        shakeTrauma = 0f
    }

    fun syncState(
        phase: GamePhase,
        helicopterActive: Boolean,
        bossOrGooseActive: Boolean,
        settings: GameSettings,
        splashActive: Boolean,
    ) {
        // 1. rotor_loop.wav only plays during active PLAYING when a helicopter is onscreen and sound is on
        val wantRotor = !splashActive && phase == GamePhase.PLAYING && helicopterActive && settings.soundEnabled
        if (wantRotor) {
            if (rotorLoopId == -1L) {
                val loopSound = sounds[SoundCue.ROTOR_LOOP]
                if (loopSound != null) {
                    rotorLoopId = loopSound.loop(0.24f)
                }
            }
        } else {
            stopRotorLoop()
        }

        // 2. Music mode state machine (suppress music during INTRO splash)
        val desiredMusic: Music? = if (splashActive) {
            null
        } else when (settings.musicMode) {
            MusicMode.OFF -> null
            MusicMode.AMIGA_CLASSIC -> {
                when (phase) {
                    GamePhase.READY -> titleMusic
                    GamePhase.STAGE_CLEAR -> victoryMusic
                    else -> null // Pure SFX-only during combat, honoring 1989 Amiga Paula experience
                }
            }
            MusicMode.FULL_ARCADE -> {
                when (phase) {
                    GamePhase.READY -> titleMusic
                    GamePhase.PLAYING -> if (bossOrGooseActive) bossMusic else combatMusic
                    GamePhase.STAGE_CLEAR -> victoryMusic
                    else -> null
                }
            }
        }

        if (desiredMusic != activeMusic) {
            activeMusic?.stop()
            activeMusic = desiredMusic
            desiredMusic?.let {
                it.volume = 0.62f
                it.play()
            }
        }
    }

    fun stopRotorLoop() {
        if (rotorLoopId != -1L) {
            sounds[SoundCue.ROTOR_LOOP]?.stop(rotorLoopId)
            rotorLoopId = -1L
        }
    }

    fun stopAllLoopsAndMusic() {
        stopRotorLoop()
        activeMusic?.stop()
        activeMusic = null
    }

    private fun cooldownFor(cue: SoundCue): Long = when (cue) {
        SoundCue.HELI_GUN, SoundCue.BUGGY_GUN -> 50L
        SoundCue.ENEMY_HIT, SoundCue.RICOCHET_METAL -> 45L
        SoundCue.EXPLOSION_SMALL -> 55L
        else -> 0L
    }

    fun dispose() {
        stopAllLoopsAndMusic()
        for (s in sounds.values) s.dispose()
        sounds.clear()
        titleMusic.dispose()
        combatMusic.dispose()
        bossMusic.dispose()
        victoryMusic.dispose()
    }
}
