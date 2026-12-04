package com.happypuppy.chopperandbuggy.sim

/**
 * Corruption-safe serialization for per-(vehicle, playMode) high scores and GameSettings.
 * Pure Kotlin; zero Android or libGDX imports.
 */
data class HighScoreTable(
    val heliSolo: Int = 0,
    val heliWingman: Int = 0,
    val buggySolo: Int = 0,
    val buggyWingman: Int = 0,
) {
    fun getFor(vehicle: VehicleType, mode: PlayMode): Int = when (vehicle) {
        VehicleType.HELICOPTER -> if (mode == PlayMode.SOLO) heliSolo else heliWingman
        VehicleType.BUGGY -> if (mode == PlayMode.SOLO) buggySolo else buggyWingman
    }

    fun withUpdated(vehicle: VehicleType, mode: PlayMode, score: Int): HighScoreTable {
        val current = getFor(vehicle, mode)
        if (score <= current) return this
        return when (vehicle) {
            VehicleType.HELICOPTER -> if (mode == PlayMode.SOLO) copy(heliSolo = score) else copy(heliWingman = score)
            VehicleType.BUGGY -> if (mode == PlayMode.SOLO) copy(buggySolo = score) else copy(buggyWingman = score)
        }
    }
}

data class SavedProfile(
    val highScores: HighScoreTable = HighScoreTable(),
    val settings: GameSettings = GameSettings(),
    val lastVehicle: VehicleType = VehicleType.HELICOPTER,
)

object CombatSaveCodec {
    private const val CURRENT_VERSION = 1

    fun encode(profile: SavedProfile): String = buildString {
        append("v=").append(CURRENT_VERSION)
        append(";hs=").append(profile.highScores.heliSolo.coerceAtLeast(0))
        append(";hw=").append(profile.highScores.heliWingman.coerceAtLeast(0))
        append(";bs=").append(profile.highScores.buggySolo.coerceAtLeast(0))
        append(";bw=").append(profile.highScores.buggyWingman.coerceAtLeast(0))
        append(";snd=").append(if (profile.settings.soundEnabled) 1 else 0)
        append(";mus=").append(profile.settings.musicMode.name)
        append(";hap=").append(if (profile.settings.hapticsEnabled) 1 else 0)
        append(";af=").append(if (profile.settings.autoFire) 1 else 0)
        append(";pm=").append(profile.settings.defaultPlayMode.name)
        append(";rm=").append(if (profile.settings.reducedMotion) 1 else 0)
        append(";veh=").append(profile.lastVehicle.name)
    }

    fun decode(raw: String?): SavedProfile {
        if (raw.isNullOrBlank()) return SavedProfile()
        val map = HashMap<String, String>()
        for (token in raw.split(';')) {
            val idx = token.indexOf('=')
            if (idx > 0 && idx < token.length - 1) {
                map[token.substring(0, idx).trim()] = token.substring(idx + 1).trim()
            }
        }
        val hs = (map["hs"]?.toIntOrNull() ?: 0).coerceAtLeast(0)
        val hw = (map["hw"]?.toIntOrNull() ?: 0).coerceAtLeast(0)
        val bs = ((map["bs"] ?: map["js"])?.toIntOrNull() ?: 0).coerceAtLeast(0)
        val bw = ((map["bw"] ?: map["jw"])?.toIntOrNull() ?: 0).coerceAtLeast(0)
        val sound = map["snd"]?.let { it != "0" } ?: true
        val music = map["mus"]?.let { name -> MusicMode.entries.firstOrNull { it.name == name } } ?: MusicMode.FULL_ARCADE
        val haptics = map["hap"]?.let { it != "0" } ?: true
        val autoFire = map["af"] == "1"
        val playMode = map["pm"]?.let { name -> PlayMode.entries.firstOrNull { it.name == name } } ?: PlayMode.SOLO
        val reducedMotion = map["rm"] == "1"
        val vehicle = when (val rawVeh = map["veh"]) {
            "JEEP" -> VehicleType.BUGGY
            null -> VehicleType.HELICOPTER
            else -> VehicleType.entries.firstOrNull { it.name == rawVeh } ?: VehicleType.HELICOPTER
        }

        return SavedProfile(
            highScores = HighScoreTable(hs, hw, bs, bw),
            settings = GameSettings(
                soundEnabled = sound,
                musicMode = music,
                hapticsEnabled = haptics,
                autoFire = autoFire,
                defaultPlayMode = playMode,
                reducedMotion = reducedMotion,
            ),
            lastVehicle = vehicle,
        )
    }
}
