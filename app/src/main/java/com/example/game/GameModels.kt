package com.example.game

import androidx.compose.runtime.Immutable

enum class ScreenState {
    MENU,
    PLAYING,
    PAUSED,
    RESULTS
}

enum class GameMode(val displayLabel: String) {
    FREE_ROAM("FREE ROAM"),
    BLITZ("RAMPAGE 90s"),
    RACE("STREET RACE"),
    KINGPIN("KINGPIN"),
    SWAG("CAPTURE SWAG"),
    BRAWL("KNOCKOUT"),
    CONQUEST("TURF WARS")
}

enum class TrafficDensity(val label: String, val count: Int) {
    LOW("LOW", 5),
    NORMAL("MED", 10),
    HEAVY("HEAVY", 18)
}

enum class HeatStartPreset(val label: String, val stars: Int) {
    CALM("CALM", 0),
    PURSUIT("CHASE", 2),
    CHAOS("CHAOS", 4)
}

@Immutable
data class MatchConfig(
    val trafficDensity: TrafficDensity = TrafficDensity.NORMAL,
    val heatStart: HeatStartPreset = HeatStartPreset.CALM,
    val startingVehicle: VehicleKind = VehicleKind.SPORTS
)

enum class TimeOfDay(val label: String) {
    SUNSET("SUNSET"),
    DAY("DAY"),
    NIGHT("NIGHT")
}

enum class CameraMode(val label: String) {
    CHASE("CHASE 3D"),
    ACTION("HIGH ACTION")
}

enum class SteeringStyle(val label: String) {
    BUTTONS("BUTTONS"),
    JOYSTICK("JOYSTICK")
}

enum class WeaponKind(
    val displayName: String,
    val shortName: String,
    val cooldown: Float,
    val accentHex: Long
) {
    PULSE("PULSE PISTOL", "PULSE", 0.34f, 0xFF00E5FF),
    ARC_SMG("ARC SMG", "SMG", 0.14f, 0xFF38BDF8),
    SCATTER("SCATTER BLASTER", "SCAT", 0.56f, 0xFFFFC933),
    ROCKET("SHOCK ROCKET", "RCKT", 0.92f, 0xFFFF6D1F),
    EMP_GRENADE("EMP GRENADE", "EMP", 0.98f, 0xFFC084FC)
}

enum class ProjectileKind {
    PULSE,
    ROCKET,
    EMP_ORB,
    ENEMY_PULSE
}

enum class VehicleKind(
    val displayName: String,
    val shortName: String,
    val halfWidth: Float,
    val halfLength: Float,
    val height: Float,
    val maxSpeed: Float,
    val accel: Float,
    val turnRate: Float,
    val maxHealth: Float,
    val mass: Float,
    val isHeli: Boolean = false
) {
    SPORTS("APEX GT", "GT", 1.15f, 2.35f, 1.18f, 44f, 28f, 2.55f, 120f, 1.1f),
    MUSCLE("VIPER V8", "V8", 1.22f, 2.45f, 1.28f, 40f, 30f, 2.25f, 150f, 1.45f),
    PATROL("INTERCEPTOR", "COP", 1.18f, 2.40f, 1.38f, 42f, 27f, 2.40f, 145f, 1.35f),
    BUGGY("DUNE STALKER", "BUGGY", 1.12f, 2.15f, 1.25f, 39f, 32f, 2.80f, 115f, 0.95f),
    VAN("METRO VAN", "VAN", 1.28f, 2.75f, 2.10f, 31f, 18f, 1.80f, 210f, 2.4f),
    CYCLE("STRIKE BIKE", "BIKE", 0.62f, 1.55f, 1.15f, 48f, 38f, 3.15f, 85f, 0.6f),
    SWAT("SWAT ENFORCER", "SWAT", 1.40f, 2.95f, 2.35f, 32f, 19f, 1.68f, 320f, 3.6f),
    AMBULANCE("RESCUE UNIT", "MEDIC", 1.30f, 2.80f, 2.25f, 35f, 22f, 1.95f, 210f, 2.5f),
    TANK("TITAN TANK", "TANK", 1.75f, 3.15f, 2.15f, 19f, 14f, 1.45f, 650f, 9.5f),
    RC_CAR("RC NITRO", "RC", 0.56f, 0.92f, 0.58f, 42f, 42f, 3.60f, 65f, 0.4f),
    CHOPPER_NEWS("SKY NEWS", "CHOP", 1.45f, 3.20f, 2.55f, 42f, 26f, 2.10f, 190f, 2.2f, isHeli = true),
    CHOPPER_POLICE("AIR PATROL", "A-COP", 1.50f, 3.30f, 2.65f, 44f, 28f, 2.20f, 230f, 2.5f, isHeli = true),
    CHOPPER_GUNSHIP("WARHAWK", "GUNSH", 1.65f, 3.65f, 2.75f, 46f, 30f, 2.00f, 360f, 3.8f, isHeli = true)
}

enum class VehicleRole {
    PLAYER_RIDE,
    PARKED,
    TRAFFIC,
    PATROL,
    RIVAL,
    BRAWL_BOT,
    SWAT_UNIT,
    EMERGENCY,
    AIR_PATROL
}

enum class BuildingStyle {
    SKYSCRAPER,
    MIDRISE,
    PLAZA,
    GARAGE,
    RESIDENTIAL
}

enum class TreeStyle {
    PALM,
    OAK
}

enum class PickupKind {
    CASH,
    NITRO,
    REPAIR,
    STAR
}

@Immutable
data class PaintColorOption(
    val id: Int,
    val name: String,
    val r: Float,
    val g: Float,
    val b: Float,
    val hex: Long
)

val PLAYER_PAINT_OPTIONS = listOf(
    PaintColorOption(0, "Blaze", 1.00f, 0.28f, 0.14f, 0xFFFF4724),
    PaintColorOption(1, "Cyan", 0.00f, 0.84f, 0.98f, 0xFF00D6FA),
    PaintColorOption(2, "Solar", 1.00f, 0.78f, 0.10f, 0xFFFFC71A),
    PaintColorOption(3, "Pulse", 1.00f, 0.16f, 0.56f, 0xFFFF298F),
    PaintColorOption(4, "Mint", 0.16f, 0.90f, 0.52f, 0xFF29E685),
    PaintColorOption(5, "Pearl", 0.94f, 0.96f, 1.00f, 0xFFF0F5FF)
)

data class Building(
    val id: Int,
    val x: Float,
    val z: Float,
    val width: Float,
    val depth: Float,
    val height: Float,
    val style: BuildingStyle,
    val r: Float,
    val g: Float,
    val b: Float,
    val accentR: Float,
    val accentG: Float,
    val accentB: Float,
    val neonBand: Boolean
)

data class Ramp(
    val x: Float,
    val z: Float,
    val width: Float,
    val length: Float,
    val height: Float,
    val yaw: Float
)

data class TreeProp(
    val x: Float,
    val z: Float,
    val scale: Float,
    val style: TreeStyle
)

data class LampProp(
    val x: Float,
    val z: Float,
    val yaw: Float
)

data class SidewalkBox(
    val x: Float,
    val z: Float,
    val width: Float,
    val depth: Float
)

data class RepairGarage(
    val x: Float,
    val z: Float,
    val radius: Float
)

data class Vehicle(
    val id: Int,
    val kind: VehicleKind,
    var role: VehicleRole,
    var x: Float,
    var y: Float = 0.06f,
    var z: Float,
    var yaw: Float = 0f,
    var vx: Float = 0f,
    var vz: Float = 0f,
    var vy: Float = 0f,
    var speed: Float = 0f,
    var steerVisual: Float = 0f,
    var wheelSpin: Float = 0f,
    var pitchTilt: Float = 0f,
    var rollTilt: Float = 0f,
    var health: Float = kind.maxHealth,
    var r: Float = 1f,
    var g: Float = 0.28f,
    var b: Float = 0.14f,
    var grounded: Boolean = true,
    var airTime: Float = 0f,
    var driftFactor: Float = 0f,
    var nitroActive: Boolean = false,
    var sirenTimer: Float = 0f,
    var targetNodeX: Float = 0f,
    var targetNodeZ: Float = 0f,
    var aiAxisX: Boolean = true,
    var aiDir: Int = 1,
    var aiCooldown: Float = 0f,
    var raceCheckpointIndex: Int = 0,
    var raceLap: Int = 1,
    var rotorAngle: Float = 0f,
    var rotorSpin: Float = 0f,
    var turretYaw: Float = 0f,
    var smokeTimer: Float = 0f,
    var destroyed: Boolean = false,
    var respawnTimer: Float = 0f
)

enum class PedState {
    WALK,
    FLEE,
    KNOCKED,
    WAVE
}

data class Pedestrian(
    val id: Int,
    var x: Float,
    var y: Float = 0.20f,
    var z: Float,
    var yaw: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var speed: Float = 2.6f,
    var walkPhase: Float = 0f,
    var state: PedState = PedState.WALK,
    var stateTimer: Float = 0f,
    var spinAngle: Float = 0f,
    val shirtR: Float,
    val shirtG: Float,
    val shirtB: Float,
    val pantsR: Float,
    val pantsG: Float,
    val pantsB: Float,
    val skinR: Float,
    val skinG: Float,
    val skinB: Float,
    val hairR: Float,
    val hairG: Float,
    val hairB: Float,
    var patrolMin: Float,
    var patrolMax: Float,
    var patrolAxisX: Boolean,
    var patrolDir: Float
)

data class Crate(
    val id: Int,
    val x: Float,
    val z: Float,
    var intact: Boolean = true,
    var respawnTimer: Float = 0f,
    val isHazard: Boolean = false
)

data class Pickup(
    val id: Int,
    val kind: PickupKind,
    val x: Float,
    val z: Float,
    var active: Boolean = true,
    var respawnTimer: Float = 0f,
    var bobPhase: Float = 0f
)

data class Checkpoint(
    val x: Float,
    val z: Float,
    val radius: Float = 10f
)

data class Projectile(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float = 0f,
    var vz: Float,
    var gravity: Float = 0f,
    var life: Float,
    val fromPlayer: Boolean,
    val kind: ProjectileKind = ProjectileKind.PULSE
)

data class Particle(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var life: Float,
    val maxLife: Float,
    var size: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val additive: Boolean = false
)

data class Shockwave(
    var x: Float,
    var y: Float,
    var z: Float,
    var radius: Float,
    val maxRadius: Float,
    var life: Float,
    val maxLife: Float,
    val r: Float,
    val g: Float,
    val b: Float
)

data class Player(
    var x: Float = 0f,
    var y: Float = 0.20f,
    var z: Float = 26f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var yaw: Float = 0f,
    var walkPhase: Float = 0f,
    var grounded: Boolean = true,
    var health: Float = 100f,
    val maxHealth: Float = 100f,
    var nitro: Float = 100f,
    var inVehicleId: Int? = null,
    var pulseCooldown: Float = 0f,
    var invulnTimer: Float = 0f
)

data class InputState(
    @Volatile var moveX: Float = 0f,
    @Volatile var moveY: Float = 0f,
    @Volatile var gas: Boolean = false,
    @Volatile var brake: Boolean = false,
    @Volatile var steerLeft: Boolean = false,
    @Volatile var steerRight: Boolean = false,
    @Volatile var nitro: Boolean = false,
    @Volatile var jumpPressed: Boolean = false,
    @Volatile var pulsePressed: Boolean = false,
    @Volatile var interactPressed: Boolean = false,
    @Volatile var altitudeUp: Boolean = false,
    @Volatile var altitudeDown: Boolean = false,
    @Volatile var weaponCyclePressed: Boolean = false,
    @Volatile var detonatePressed: Boolean = false,
    @Volatile var cameraYawOffset: Float = 0f
)

enum class AudioEvent {
    COIN,
    CRATE_SMASH,
    IMPACT_LIGHT,
    IMPACT_HEAVY,
    PULSE_ZAP,
    ROCKET_BOOM,
    WEAPON_SWITCH,
    HELI_ROTOR,
    ENGINE_REV,
    TIRE_SCREECH,
    BUSTED_STING,
    FOOTSTEP,
    JUMP,
    NITRO_START,
    CHECKPOINT,
    ENTER_VEHICLE,
    EXIT_VEHICLE,
    HEAT_UP,
    HEAT_CLEAR,
    VICTORY,
    SIREN_CHIRP,
    HORN
}

@Immutable
data class RadarBlip(
    val x: Float,
    val z: Float,
    val kind: RadarBlipKind
)

enum class RadarBlipKind {
    CAR,
    PATROL,
    CHOPPER,
    RIVAL,
    BRAWL_TARGET,
    PED,
    GARAGE,
    CHECKPOINT,
    CROWN,
    SWAG_BAG,
    SWAG_BASE,
    TURF_ZONE,
    PICKUP
}

@Immutable
data class HudSnapshot(
    val mode: GameMode = GameMode.FREE_ROAM,
    val timeOfDay: TimeOfDay = TimeOfDay.SUNSET,
    val cameraMode: CameraMode = CameraMode.CHASE,
    val score: Int = 0,
    val cash: Int = 0,
    val combo: Int = 1,
    val comboProgress: Float = 0f,
    val heatLevel: Int = 0,
    val heatCooldownProgress: Float = 0f,
    val healthRatio: Float = 1f,
    val nitroRatio: Float = 1f,
    val speedKmh: Int = 0,
    val inVehicle: Boolean = false,
    val inHelicopter: Boolean = false,
    val isRcCar: Boolean = false,
    val isHeavyArmed: Boolean = false,
    val altitudeMeters: Int = 0,
    val weaponName: String = "PULSE",
    val weaponAccentHex: Long = 0xFF00E5FF,
    val vehicleName: String = "",
    val nearbyVehicleName: String? = null,
    val playerX: Float = 0f,
    val playerZ: Float = 26f,
    val playerYaw: Float = 0f,
    val modeTimerSeconds: Float = 90f,
    val raceLap: Int = 1,
    val raceTotalLaps: Int = 3,
    val raceCheckpoint: Int = 1,
    val raceTotalCheckpoints: Int = 12,
    val racePosition: Int = 1,
    val objectiveBadge: String? = null,
    val objectiveAccentHex: Long = 0xFFFFC933,
    val eventBanner: String? = null,
    val eventBannerColor: Long = 0xFFFFC933,
    val blips: List<RadarBlip> = emptyList(),
    val finished: Boolean = false,
    val busted: Boolean = false,
    val arrestProgress: Float = 0f,
    val finalRank: Int = 1,
    val finalTimeSeconds: Float = 0f,
    val isNewRecord: Boolean = false,
    val stuntsDone: Int = 0,
    val cratesSmashed: Int = 0,
    val knockouts: Int = 0,
    val bestCombo: Int = 1
)
