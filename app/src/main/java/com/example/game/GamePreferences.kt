package com.example.game

import android.content.Context
import android.content.SharedPreferences

class GamePreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("metro_chaos_prefs", Context.MODE_PRIVATE)

    var totalCash: Int
        get() = prefs.getInt("total_cash", 0)
        set(value) = prefs.edit().putInt("total_cash", value).apply()

    var bestFreeRoamScore: Int
        get() = prefs.getInt("best_free_roam", 0)
        set(value) = prefs.edit().putInt("best_free_roam", value).apply()

    var bestBlitzScore: Int
        get() = prefs.getInt("best_blitz", 0)
        set(value) = prefs.edit().putInt("best_blitz", value).apply()

    var bestRaceSeconds: Float
        get() = prefs.getFloat("best_race_sec", 0f)
        set(value) = prefs.edit().putFloat("best_race_sec", value).apply()

    var bestKingpinScore: Int
        get() = prefs.getInt("best_kingpin", 0)
        set(value) = prefs.edit().putInt("best_kingpin", value).apply()

    var bestSwagDeliveries: Int
        get() = prefs.getInt("best_swag", 0)
        set(value) = prefs.edit().putInt("best_swag", value).apply()

    var bestBrawlKos: Int
        get() = prefs.getInt("best_brawl", 0)
        set(value) = prefs.edit().putInt("best_brawl", value).apply()

    var bestConquestScore: Int
        get() = prefs.getInt("best_conquest", 0)
        set(value) = prefs.edit().putInt("best_conquest", value).apply()

    var paintId: Int
        get() = prefs.getInt("paint_id", 0)
        set(value) = prefs.edit().putInt("paint_id", value).apply()

    var timeOfDay: TimeOfDay
        get() = runCatching {
            TimeOfDay.valueOf(prefs.getString("time_of_day", TimeOfDay.SUNSET.name) ?: TimeOfDay.SUNSET.name)
        }.getOrDefault(TimeOfDay.SUNSET)
        set(value) = prefs.edit().putString("time_of_day", value.name).apply()

    var cameraMode: CameraMode
        get() = runCatching {
            CameraMode.valueOf(prefs.getString("camera_mode", CameraMode.CHASE.name) ?: CameraMode.CHASE.name)
        }.getOrDefault(CameraMode.CHASE)
        set(value) = prefs.edit().putString("camera_mode", value.name).apply()

    var steeringStyle: SteeringStyle
        get() = runCatching {
            SteeringStyle.valueOf(prefs.getString("steering_style", SteeringStyle.BUTTONS.name) ?: SteeringStyle.BUTTONS.name)
        }.getOrDefault(SteeringStyle.BUTTONS)
        set(value) = prefs.edit().putString("steering_style", value.name).apply()

    var trafficDensity: TrafficDensity
        get() = runCatching {
            TrafficDensity.valueOf(prefs.getString("traffic_density", TrafficDensity.NORMAL.name) ?: TrafficDensity.NORMAL.name)
        }.getOrDefault(TrafficDensity.NORMAL)
        set(value) = prefs.edit().putString("traffic_density", value.name).apply()

    var heatStart: HeatStartPreset
        get() = runCatching {
            HeatStartPreset.valueOf(prefs.getString("heat_start", HeatStartPreset.CALM.name) ?: HeatStartPreset.CALM.name)
        }.getOrDefault(HeatStartPreset.CALM)
        set(value) = prefs.edit().putString("heat_start", value.name).apply()

    var startingVehicle: VehicleKind
        get() = runCatching {
            VehicleKind.valueOf(prefs.getString("starting_vehicle", VehicleKind.SPORTS.name) ?: VehicleKind.SPORTS.name)
        }.getOrDefault(VehicleKind.SPORTS)
        set(value) = prefs.edit().putString("starting_vehicle", value.name).apply()

    var soundEnabled: Boolean
        get() = prefs.getBoolean("sound_enabled", true)
        set(value) = prefs.edit().putBoolean("sound_enabled", value).apply()

    fun getBestScore(mode: GameMode): Int = when (mode) {
        GameMode.FREE_ROAM -> bestFreeRoamScore
        GameMode.BLITZ -> bestBlitzScore
        GameMode.RACE -> bestRaceSeconds.toInt()
        GameMode.KINGPIN -> bestKingpinScore
        GameMode.SWAG -> bestSwagDeliveries
        GameMode.BRAWL -> bestBrawlKos
        GameMode.CONQUEST -> bestConquestScore
    }
}
