package com.happypuppy.chopperandbuggy.data

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Preferences
import com.happypuppy.chopperandbuggy.sim.CombatSaveCodec
import com.happypuppy.chopperandbuggy.sim.GameSettings
import com.happypuppy.chopperandbuggy.sim.HighScoreTable
import com.happypuppy.chopperandbuggy.sim.PlayMode
import com.happypuppy.chopperandbuggy.sim.SavedProfile
import com.happypuppy.chopperandbuggy.sim.VehicleType

/**
 * Local Preferences persistence backed by CombatSaveCodec.
 * 100% offline-first; corruption-safe defaults.
 */
class GameRepository {
    private val prefs: Preferences by lazy {
        Gdx.app.getPreferences(PREFS_NAME)
    }

    var profile: SavedProfile = load()
        private set

    private fun load(): SavedProfile {
        val raw = try {
            prefs.getString(KEY_PROFILE, "")
        } catch (e: Exception) {
            Gdx.app?.error(TAG, "Failed to load saved profile", e)
            ""
        }
        return CombatSaveCodec.decode(raw)
    }

    fun saveProfile(next: SavedProfile) {
        profile = next
        try {
            prefs.putString(KEY_PROFILE, CombatSaveCodec.encode(next))
            prefs.flush()
        } catch (e: Exception) {
            Gdx.app?.error(TAG, "Failed to persist saved profile", e)
        }
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        saveProfile(profile.copy(settings = transform(profile.settings)))
    }

    fun recordScore(vehicle: VehicleType, mode: PlayMode, score: Int) {
        val updatedScores = profile.highScores.withUpdated(vehicle, mode, score)
        if (updatedScores != profile.highScores || profile.lastVehicle != vehicle) {
            saveProfile(profile.copy(highScores = updatedScores, lastVehicle = vehicle))
        }
    }

    fun setLastVehicle(vehicle: VehicleType) {
        if (profile.lastVehicle != vehicle) {
            saveProfile(profile.copy(lastVehicle = vehicle))
        }
    }

    fun resetHighScores() {
        saveProfile(profile.copy(highScores = HighScoreTable()))
    }

    companion object {
        private const val TAG = "GameRepository"
        private const val PREFS_NAME = "chopper_and_buggy_prefs"
        private const val KEY_PROFILE = "profile_v1"
    }
}
