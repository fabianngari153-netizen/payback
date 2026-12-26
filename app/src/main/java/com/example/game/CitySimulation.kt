package com.example.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class CitySimulation(
    initialPaint: PaintColorOption,
    initialTime: TimeOfDay,
    initialCamera: CameraMode,
    private val onAudio: (AudioEvent, Float) -> Unit
) {
    private val rng = Random(1337)
    var paintOption: PaintColorOption = initialPaint
        private set

    var world: CityWorld = CityGenerator.build(initialPaint)
        private set

    var screenState: ScreenState = ScreenState.MENU
    var gameMode: GameMode = GameMode.FREE_ROAM
    var matchConfig: MatchConfig = MatchConfig()
    var timeOfDay: TimeOfDay = initialTime
    var cameraMode: CameraMode = initialCamera

    val input = InputState()
    val player = Player()
    val vehicles = mutableListOf<Vehicle>()
    val pedestrians = mutableListOf<Pedestrian>()
    val crates = mutableListOf<Crate>()
    val pickups = mutableListOf<Pickup>()
    val projectiles = mutableListOf<Projectile>()
    val particles = mutableListOf<Particle>()
    val shockwaves = mutableListOf<Shockwave>()

    class SkidMark(var x: Float, var y: Float, var z: Float, var yaw: Float, var life: Float)
    val skidMarks = mutableListOf<SkidMark>()
    private var skidAccum = 0f

    // Dynamic camera state (read by renderer)
    var camX = 0f
    var camY = 18f
    var camZ = 48f
    var camLookX = 0f
    var camLookY = 2f
    var camLookZ = 0f
    var camFov = 58f
    var worldTime = 0f
    var screenShake = 0f

    // Mode & score stats
    var score = 0
    var cash = 0
    var combo = 1
    var comboTimer = 0f
    val comboDuration = 4.5f
    var heatLevel = 0
    var heatPoints = 0f
    var heatDecayTimer = 0f
    var modeTimer = 90f
    var raceElapsed = 0f
    var activeCheckpointIdx = 0
    var playerLap = 1
    val totalLaps = 3
    var racePosition = 1
    var stuntsDone = 0
    var cratesSmashed = 0
    var knockouts = 0
    var bestCombo = 1
    var finished = false
    var finalRank = 1
    var isNewRecord = false

    // Payback 2 Kingpin state
    var crownX = 0f
    var crownZ = -30f
    var crownHeldByPlayer = false
    var crownSeconds = 0f
    val crownGoalSeconds = 45f

    // Payback 2 Capture Swag state
    var swagX = 60f
    var swagZ = -60f
    val swagBaseX = 0f
    val swagBaseZ = 60f
    var carryingSwag = false
    var swagDelivered = 0
    val swagGoal = 5
    private val swagSpawns = listOf(
        60f to -60f, -60f to -60f, 120f to 0f, -120f to 60f, 60f to 120f, 120f to -120f
    )
    private var swagSpawnIdx = 0

    // Payback 2 Knockout Brawl goal
    val brawlKoGoal = 10

    // Payback 2 Turf Wars (CONQUEST) zones
    class TurfZone(val label: String, val x: Float, val z: Float, var progress: Float = 0f, var captured: Boolean = false)
    val turfZones = listOf(
        TurfZone("A", 0f, -60f),
        TurfZone("B", -60f, 60f),
        TurfZone("C", 60f, 60f)
    )

    // Police arrest / BUSTED mechanic!
    var arrestProgress = 0f
    var busted = false

    // Transient event banner
    var eventBanner: String? = null
    var eventBannerColor: Long = 0xFFFFC933
    private var eventBannerTimer = 0f

    // Weapon arsenal & aerial / emergency tracking
    var selectedWeapon: WeaponKind = WeaponKind.PULSE
    private var ambulanceSpawnCooldown = 0f
    private var airPatrolSpawnCooldown = 0f
    private var swatSpawnCooldown = 0f
    private var rotorAudioAccum = 0f
    private var engineAudioAccum = 0f
    private var screechAudioAccum = 0f
    private var stepAudioAccum = 0f

    // Scratch arrays (avoid GC in 60Hz loop)
    private val tmpPos = FloatArray(2)
    private var nextVehicleId = 200
    private var driftScoreAccum = 0f
    private var nitroWasActive = false
    private var garageCooldown = 0f
    private var patrolSpawnCooldown = 0f

    private var onScoreRecord: ((GameMode, Int, Float, Int) -> Boolean)? = null

    // Lock protecting mutable lists when building HUD snapshots or resetting
    val stateLock = Any()

    init {
        resetWorld(GameMode.FREE_ROAM, startPlaying = false)
    }

    fun setRecordCallback(cb: (GameMode, Int, Float, Int) -> Boolean) {
        onScoreRecord = cb
    }

    fun setPaint(option: PaintColorOption) {
        synchronized(stateLock) {
            paintOption = option
            val playerCar = vehicles.firstOrNull { it.role == VehicleRole.PLAYER_RIDE }
            if (playerCar != null) {
                playerCar.r = option.r
                playerCar.g = option.g
                playerCar.b = option.b
            }
        }
    }

    fun resetWorld(mode: GameMode, startPlaying: Boolean) {
        synchronized(stateLock) {
            gameMode = mode
            world = CityGenerator.build(paintOption)
            vehicles.clear()
            vehicles.addAll(world.initialVehicles.map { it.copy() })
            pedestrians.clear()
            pedestrians.addAll(world.initialPedestrians.map { it.copy() })
            crates.clear()
            crates.addAll(world.spawnCrates.map { it.copy() })
            pickups.clear()
            pickups.addAll(world.spawnPickups.map { it.copy() })
            projectiles.clear()
            particles.clear()
            shockwaves.clear()
            skidMarks.clear()

            score = 0
            cash = 0
            combo = 1
            comboTimer = 0f
            heatLevel = 0
            heatPoints = 0f
            heatDecayTimer = 0f
            modeTimer = 90f
            raceElapsed = 0f
            activeCheckpointIdx = 0
            playerLap = 1
            racePosition = 1
            stuntsDone = 0
            cratesSmashed = 0
            knockouts = 0
            bestCombo = 1
            finished = false
            busted = false
            arrestProgress = 0f
            finalRank = 1
            isNewRecord = false
            crownHeldByPlayer = false
            crownSeconds = 0f
            crownX = 0f
            crownZ = -30f
            carryingSwag = false
            swagDelivered = 0
            swagSpawnIdx = 0
            swagX = swagSpawns[0].first
            swagZ = swagSpawns[0].second
            turfZones.forEach { it.progress = 0f; it.captured = false }
            driftScoreAccum = 0f
            garageCooldown = 0f
            screenShake = 0f
            eventBanner = null
            eventBannerTimer = 0f
            nextVehicleId = 200

            player.health = player.maxHealth
            player.nitro = 100f
            player.vx = 0f
            player.vy = 0f
            player.vz = 0f
            player.grounded = true
            player.pulseCooldown = 0f
            player.invulnTimer = 0f

            // Apply TrafficDensity preset from MatchConfig
            val trafficList = vehicles.filter { it.role == VehicleRole.TRAFFIC }
            if (trafficList.size > matchConfig.trafficDensity.count) {
                val excess = trafficList.drop(matchConfig.trafficDensity.count).map { it.id }.toSet()
                vehicles.removeAll { it.id in excess }
            } else if (trafficList.size < matchConfig.trafficDensity.count) {
                val toAdd = matchConfig.trafficDensity.count - trafficList.size
                val extraColors = listOf(
                    Triple(0.18f, 0.72f, 0.94f), Triple(0.95f, 0.74f, 0.14f),
                    Triple(0.86f, 0.28f, 0.42f), Triple(0.24f, 0.84f, 0.56f)
                )
                for (i in 0 until toAdd) {
                    val axisX = i % 2 == 0
                    val rc = CityConfig.ROAD_CENTERS[i % CityConfig.ROAD_CENTERS.size]
                    val dir = if (i % 2 == 0) 1 else -1
                    val along = -100f + ((i * 41f) % 200f)
                    val tc = extraColors[i % extraColors.size]
                    vehicles.add(
                        Vehicle(
                            id = nextVehicleId++,
                            kind = if (i % 3 == 0) VehicleKind.MUSCLE else VehicleKind.SPORTS,
                            role = VehicleRole.TRAFFIC,
                            x = if (axisX) along else rc + (if (dir > 0) -4f else 4f),
                            z = if (axisX) rc + (if (dir > 0) 4f else -4f) else along,
                            yaw = if (axisX) (if (dir > 0) 1.57f else -1.57f) else (if (dir > 0) 0f else 3.14f),
                            r = tc.first, g = tc.second, b = tc.third,
                            aiAxisX = axisX, aiDir = dir
                        )
                    )
                }
            }

            // Spawn special GDD vehicles parked near Downtown & Plaza so players can try them anytime!
            if (mode != GameMode.RACE) {
                vehicles.add(
                    Vehicle(
                        id = nextVehicleId++,
                        kind = VehicleKind.CHOPPER_NEWS,
                        role = VehicleRole.PARKED,
                        x = 18f, z = 44f, yaw = 0.6f,
                        r = 0.94f, g = 0.96f, b = 1.0f
                    )
                )
                vehicles.add(
                    Vehicle(
                        id = nextVehicleId++,
                        kind = VehicleKind.CHOPPER_GUNSHIP,
                        role = VehicleRole.PARKED,
                        x = -26f, z = -42f, yaw = 1.2f,
                        r = 0.24f, g = 0.30f, b = 0.22f
                    )
                )
                vehicles.add(
                    Vehicle(
                        id = nextVehicleId++,
                        kind = VehicleKind.TANK,
                        role = VehicleRole.PARKED,
                        x = -20f, z = 14f, yaw = PI.toFloat(),
                        r = 0.30f, g = 0.36f, b = 0.26f
                    )
                )
                vehicles.add(
                    Vehicle(
                        id = nextVehicleId++,
                        kind = VehicleKind.RC_CAR,
                        role = VehicleRole.PARKED,
                        x = 8.5f, z = 18f, yaw = PI.toFloat(),
                        r = 1.0f, g = 0.42f, b = 0.12f
                    )
                )
                vehicles.add(
                    Vehicle(
                        id = nextVehicleId++,
                        kind = VehicleKind.SWAT,
                        role = VehicleRole.PARKED,
                        x = 34f, z = -22f, yaw = -1.57f,
                        r = 0.12f, g = 0.15f, b = 0.22f
                    )
                )
            }

            // Reset volatile inputs
            input.gas = false
            input.brake = false
            input.steerLeft = false
            input.steerRight = false
            input.nitro = false
            input.jumpPressed = false
            input.pulsePressed = false
            input.interactPressed = false
            input.altitudeUp = false
            input.altitudeDown = false
            input.weaponCyclePressed = false
            input.detonatePressed = false
            input.moveX = 0f
            input.moveY = 0f
            input.cameraYawOffset = 0f
            ambulanceSpawnCooldown = 0f
            airPatrolSpawnCooldown = 0f
            swatSpawnCooldown = 0f

            // Replace starting player ride if user chose a different VehicleKind in MatchConfig!
            val existingRide = vehicles.firstOrNull { it.role == VehicleRole.PLAYER_RIDE }
            val ride = if (existingRide != null && existingRide.kind != matchConfig.startingVehicle) {
                vehicles.remove(existingRide)
                Vehicle(
                    id = nextVehicleId++,
                    kind = matchConfig.startingVehicle,
                    role = VehicleRole.PLAYER_RIDE,
                    x = existingRide.x, z = existingRide.z, yaw = existingRide.yaw,
                    r = paintOption.r, g = paintOption.g, b = paintOption.b
                ).also { vehicles.add(0, it) }
            } else {
                existingRide
            }

            // Apply starting Heat Preset from MatchConfig (except Race which starts clean)
            if (mode != GameMode.RACE && matchConfig.heatStart.stars > 0) {
                heatLevel = matchConfig.heatStart.stars
                heatPoints = heatLevel * 42f
                heatDecayTimer = 18f
            }

            when (mode) {
                GameMode.FREE_ROAM -> {
                    player.x = 0f
                    player.z = 22f
                    player.y = CityConfig.ROAD_Y
                    player.yaw = PI.toFloat()
                    player.inVehicleId = null
                    if (ride != null) {
                        ride.x = 4.2f
                        ride.z = 12f
                        ride.yaw = PI.toFloat()
                    }
                    if (startPlaying) showBanner("METRO CITY — ROAM FREE!", 0xFF00E5FF)
                }
                GameMode.BLITZ -> {
                    player.x = 0f
                    player.z = 12f
                    player.y = CityConfig.ROAD_Y
                    player.yaw = PI.toFloat()
                    if (ride != null) {
                        ride.x = 0f; ride.z = 12f; ride.yaw = PI.toFloat()
                        player.inVehicleId = ride.id
                    }
                    if (heatLevel < 1) { heatLevel = 1; heatPoints = 35f }
                    if (startPlaying) showBanner("RAMPAGE 90s — GO!", 0xFFFF6D1F)
                }
                GameMode.RACE -> {
                    player.x = 0f
                    player.z = -18f
                    player.y = CityConfig.ROAD_Y
                    player.yaw = PI.toFloat()
                    if (ride != null) {
                        ride.x = -3.8f; ride.z = -18f; ride.yaw = PI.toFloat()
                        player.inVehicleId = ride.id
                    }
                    val rivalColors = listOf(
                        Triple(0.05f, 0.88f, 1.0f),
                        Triple(1.0f, 0.82f, 0.14f),
                        Triple(1.0f, 0.18f, 0.62f)
                    )
                    val rivalKinds = listOf(VehicleKind.SPORTS, VehicleKind.MUSCLE, VehicleKind.SPORTS)
                    val gridOffsets = listOf(3.8f to -18f, -3.8f to -10f, 3.8f to -10f)
                    for (i in 0 until 3) {
                        val c = rivalColors[i]
                        val off = gridOffsets[i]
                        vehicles.add(
                            Vehicle(
                                id = nextVehicleId++,
                                kind = rivalKinds[i],
                                role = VehicleRole.RIVAL,
                                x = off.first, z = off.second, yaw = PI.toFloat(),
                                r = c.first, g = c.second, b = c.third,
                                raceCheckpointIndex = 0, raceLap = 1
                            )
                        )
                    }
                    if (startPlaying) showBanner("RACE! 3 LAPS", 0xFFFFC933)
                }
                GameMode.KINGPIN -> {
                    modeTimer = 120f
                    player.x = 0f; player.z = 24f; player.y = CityConfig.ROAD_Y; player.yaw = PI.toFloat()
                    if (ride != null) {
                        ride.x = 0f; ride.z = 24f; ride.yaw = PI.toFloat()
                        player.inVehicleId = ride.id
                    }
                    crownX = 0f; crownZ = -30f
                    spawnBrawlBots(3)
                    if (startPlaying) showBanner("GRAB THE CROWN!", 0xFFFFC933)
                }
                GameMode.SWAG -> {
                    modeTimer = 120f
                    player.x = swagBaseX; player.z = swagBaseZ; player.y = CityConfig.ROAD_Y; player.yaw = PI.toFloat()
                    if (ride != null) {
                        ride.x = swagBaseX; ride.z = swagBaseZ; ride.yaw = PI.toFloat()
                        player.inVehicleId = ride.id
                    }
                    if (heatLevel < 1) { heatLevel = 1; heatPoints = 28f }
                    spawnBrawlBots(2)
                    if (startPlaying) showBanner("GRAB SWAG → BASE!", 0xFF2CE680)
                }
                GameMode.BRAWL -> {
                    modeTimer = 120f
                    player.x = 0f; player.z = 12f; player.y = CityConfig.ROAD_Y; player.yaw = PI.toFloat()
                    if (ride != null) {
                        ride.x = 0f; ride.z = 12f; ride.yaw = PI.toFloat()
                        player.inVehicleId = ride.id
                    }
                    spawnBrawlBots(5)
                    if (startPlaying) showBanner("KNOCKOUT — 10 KOs!", 0xFFFF2E93)
                }
                GameMode.CONQUEST -> {
                    modeTimer = 120f
                    player.x = 0f; player.z = 24f; player.y = CityConfig.ROAD_Y; player.yaw = PI.toFloat()
                    if (ride != null) {
                        ride.x = 0f; ride.z = 24f; ride.yaw = PI.toFloat()
                        player.inVehicleId = ride.id
                    }
                    if (heatLevel < 1) { heatLevel = 1; heatPoints = 30f }
                    spawnBrawlBots(3)
                    if (startPlaying) showBanner("CAPTURE TURFS A, B & C!", 0xFF00E5FF)
                }
            }

            screenState = if (startPlaying) ScreenState.PLAYING else ScreenState.MENU
            updateCamera(1f)
        }
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        synchronized(stateLock) {
            if (screenState == ScreenState.PAUSED) return
            worldTime += dt

            // Decay transient UI state
            if (eventBannerTimer > 0f) {
                eventBannerTimer -= dt
                if (eventBannerTimer <= 0f) eventBanner = null
            }
            if (screenShake > 0f) screenShake = (screenShake - dt * 2.5f).coerceAtLeast(0f)
            if (garageCooldown > 0f) garageCooldown -= dt

            // Always animate traffic & pedestrians so MENU looks vibrantly alive!
            updatePedestrians(dt)
            updateTrafficAndPatrol(dt)
            updatePickupsAndCrates(dt)
            updateParticles(dt)
            updateShockwaves(dt)
            updateSkidMarks(dt)

            if (screenState == ScreenState.MENU || screenState == ScreenState.RESULTS) {
                updateMenuCamera()
                return
            }

            // Active gameplay simulation
            if (comboTimer > 0f) {
                comboTimer -= dt
                if (comboTimer <= 0f) combo = 1
            }

            // Handle Enter / Exit vehicle action
            if (input.interactPressed) {
                input.interactPressed = false
                handleInteractVehicle()
            }

            val currentVeh = getPlayerVehicle()
            if (currentVeh != null) {
                updateDrivenVehicle(currentVeh, dt)
                player.x = currentVeh.x
                player.y = currentVeh.y + 0.5f
                player.z = currentVeh.z
                player.yaw = currentVeh.yaw
                player.health = (currentVeh.health / currentVeh.kind.maxHealth * player.maxHealth)
            } else {
                updatePlayerOnFoot(dt)
                // Slowly regenerate idle stamina/health on foot
                if (player.health < player.maxHealth) {
                    player.health = (player.health + dt * 2f).coerceAtMost(player.maxHealth)
                }
            }

            // Update projectiles (pulse blaster orbs)
            updateProjectiles(dt)

            // Vehicle-vs-Vehicle & Vehicle-vs-Pedestrian arcade collisions
            resolveVehicleInteractions(dt)

            // Cool-down Repair Garage check
            checkRepairGarage()

            // Patrol escalation & heat decay
            updateHeatSystem(dt)

            // Mode logic (Blitz timer / Race checkpoints & rivals)
            updateGameModeRules(dt)

            // Regenerate nitro gradually when not boosting
            if (!(currentVeh?.nitroActive == true) && player.nitro < 100f) {
                player.nitro = (player.nitro + dt * 9f).coerceAtMost(100f)
            }

            updateCamera(dt)
        }
    }

    private fun getPlayerVehicle(): Vehicle? {
        val id = player.inVehicleId ?: return null
        return vehicles.firstOrNull { it.id == id }
    }

    fun findNearestEnterableVehicle(maxDist: Float = 6.2f): Vehicle? {
        var best: Vehicle? = null
        var bestDistSq = maxDist * maxDist
        for (v in vehicles) {
            if (v.role == VehicleRole.RIVAL || v.destroyed || v.role == VehicleRole.AIR_PATROL) continue
            val dx = v.x - player.x
            val dz = v.z - player.z
            val d2 = dx * dx + dz * dz
            if (d2 < bestDistSq) {
                bestDistSq = d2
                best = v
            }
        }
        return best
    }

    private fun handleInteractVehicle() {
        val current = getPlayerVehicle()
        if (current != null) {
            if (current.kind.isHeli && current.y > world.getGroundHeightAt(current.x, current.z, current.y) + 6.5f) {
                // Safe parachute drop / rapid bail-out!
                showBanner("PARACHUTE DROP!", 0xFF00E5FF)
            }
            val sideX = -cos(current.yaw) * (current.kind.halfWidth + 1.6f)
            val sideZ = sin(current.yaw) * (current.kind.halfWidth + 1.6f)
            tmpPos[0] = current.x + sideX
            tmpPos[1] = current.z + sideZ
            world.resolveCollisions(tmpPos, 0.55f)
            player.x = tmpPos[0]
            player.z = tmpPos[1]
            player.y = maxOf(world.getGroundHeightAt(player.x, player.z, current.y), current.y)
            player.vx = current.vx * 0.2f
            player.vz = current.vz * 0.2f
            player.vy = if (current.kind.isHeli) -4f else 0f
            player.inVehicleId = null
            current.nitroActive = false
            current.role = VehicleRole.PARKED
            onAudio(AudioEvent.EXIT_VEHICLE, 0.5f)
        } else {
            val target = findNearestEnterableVehicle(maxDist = 7.4f) ?: return
            when {
                target.role == VehicleRole.PATROL || target.role == VehicleRole.SWAT_UNIT -> {
                    addHeat(35f)
                    showBanner("HIJACKED ${target.kind.displayName}!", 0xFFFF3855)
                }
                target.role == VehicleRole.TRAFFIC -> {
                    addHeat(15f)
                    showBanner("HIJACKED ${target.kind.displayName}!", 0xFFFF9B54)
                }
                target.kind.isHeli -> showBanner("FLYING ${target.kind.displayName}!", 0xFF00E5FF)
                target.kind == VehicleKind.TANK -> showBanner("TITAN TANK ONLINE!", 0xFFFFC933)
                target.kind == VehicleKind.RC_CAR -> showBanner("RC NITRO ARMED!", 0xFFFF6D1F)
                else -> showBanner(target.kind.displayName, 0xFF00E5FF)
            }
            target.role = VehicleRole.PLAYER_RIDE
            target.health = target.health.coerceAtLeast(target.kind.maxHealth * 0.7f)
            player.inVehicleId = target.id
            player.yaw = target.yaw
            onAudio(AudioEvent.ENTER_VEHICLE, 0.65f)
        }
    }

    private fun updatePlayerOnFoot(dt: Float) {
        if (player.pulseCooldown > 0f) player.pulseCooldown -= dt
        if (player.invulnTimer > 0f) player.invulnTimer -= dt

        // Move relative to camera forward direction
        val camYaw = player.yaw + input.cameraYawOffset
        val inX = input.moveX
        val inY = -input.moveY // thumbstick up -> move forward
        val mag = hypot(inX, inY).coerceAtMost(1f)

        val moveSpeed = 11.5f
        if (mag > 0.08f) {
            val dirAngle = atan2(inX, inY)
            // Compute world movement vector relative to trailing camera yaw
            val targetYaw = camYaw - dirAngle
            val targetVx = sin(targetYaw) * moveSpeed * mag
            val targetVz = cos(targetYaw) * moveSpeed * mag
            player.vx += (targetVx - player.vx) * (dt * 12f).coerceAtMost(1f)
            player.vz += (targetVz - player.vz) * (dt * 12f).coerceAtMost(1f)
            // Smoothly rotate character toward movement direction
            val diff = wrapAngle(targetYaw - player.yaw)
            player.yaw += diff * (dt * 10f).coerceAtMost(1f)
            // Return manual camera offset smoothly when moving
            input.cameraYawOffset *= (1f - dt * 1.8f).coerceAtLeast(0f)
            player.walkPhase += dt * (9f + mag * 5f)
            if (player.grounded) {
                stepAudioAccum += dt
                if (stepAudioAccum >= 0.30f) {
                    stepAudioAccum = 0f
                    onAudio(AudioEvent.FOOTSTEP, 0.24f)
                }
            }
        } else {
            player.vx *= (1f - dt * 11f).coerceAtLeast(0f)
            player.vz *= (1f - dt * 11f).coerceAtLeast(0f)
            player.walkPhase += dt * 1.2f
        }

        // Jump
        if (input.jumpPressed) {
            input.jumpPressed = false
            if (player.grounded) {
                player.vy = 10.5f
                player.grounded = false
                onAudio(AudioEvent.JUMP, 0.45f)
                spawnDust(player.x, player.y, player.z, 6)
            }
        }

        // Cycle Arcade Weapon Arsenal
        if (input.weaponCyclePressed) {
            input.weaponCyclePressed = false
            val all = WeaponKind.entries
            selectedWeapon = all[(all.indexOf(selectedWeapon) + 1) % all.size]
            onAudio(AudioEvent.WEAPON_SWITCH, 0.5f)
            showBanner(selectedWeapon.displayName, selectedWeapon.accentHex)
        }

        // Fire active weapon!
        if (input.pulsePressed) {
            input.pulsePressed = false
            if (player.pulseCooldown <= 0f) {
                fireSelectedWeapon(player.x, player.y + 1.15f, player.z, player.yaw, isHeavy = false)
                player.pulseCooldown = selectedWeapon.cooldown
            }
        }

        // Apply movement & height-aware collisions (allows walking safely on skyscraper rooftops!)
        player.x += player.vx * dt
        player.z += player.vz * dt
        tmpPos[0] = player.x
        tmpPos[1] = player.z
        world.resolveCollisions(tmpPos, 0.55f, player.y)
        player.x = tmpPos[0]
        player.z = tmpPos[1]

        // Gravity & ground/rooftop check
        val groundY = world.getGroundHeightAt(player.x, player.z, player.y)
        player.vy -= 26f * dt
        player.y += player.vy * dt
        if (player.y <= groundY) {
            player.y = groundY
            player.vy = 0f
            player.grounded = true
        } else {
            player.grounded = false
        }
    }

    private fun updateDrivenVehicle(v: Vehicle, dt: Float) {
        if (player.pulseCooldown > 0f) player.pulseCooldown -= dt

        // Handle weapon cycle inside vehicles
        if (input.weaponCyclePressed) {
            input.weaponCyclePressed = false
            val all = WeaponKind.entries
            selectedWeapon = all[(all.indexOf(selectedWeapon) + 1) % all.size]
            onAudio(AudioEvent.WEAPON_SWITCH, 0.5f)
            showBanner(selectedWeapon.displayName, selectedWeapon.accentHex)
        }

        // Handle RC Nitro Car Remote DETONATE!
        if (v.kind == VehicleKind.RC_CAR && input.detonatePressed) {
            input.detonatePressed = false
            detonateRcCar(v)
            return
        }

        // Delegate to true 3D Helicopter flight controller!
        if (v.kind.isHeli) {
            updateDrivenHelicopter(v, dt)
            return
        }

        // Tank turret slowly aligns with forward drive / slight sway
        if (v.kind == VehicleKind.TANK) {
            v.turretYaw = v.yaw
        }

        // Fire Tank explosive cannon, Gunship rockets, or active weapon!
        if (input.pulsePressed) {
            input.pulsePressed = false
            if (player.pulseCooldown <= 0f) {
                val fireX = v.x + sin(v.yaw) * (v.kind.halfLength + 1.4f)
                val fireZ = v.z + cos(v.yaw) * (v.kind.halfLength + 1.4f)
                if (v.kind == VehicleKind.TANK) {
                    fireRocket(fireX, v.y + 1.75f, fireZ, v.yaw, pitchVy = 1.2f, fromPlayer = true)
                    v.vx -= sin(v.yaw) * 3.8f
                    v.vz -= cos(v.yaw) * 3.8f
                    screenShake = (screenShake + 0.55f).coerceAtMost(0.95f)
                    player.pulseCooldown = 0.95f
                } else {
                    fireSelectedWeapon(fireX, v.y + 1.1f, fireZ, v.yaw, isHeavy = false)
                    onAudio(AudioEvent.HORN, 0.25f)
                    player.pulseCooldown = selectedWeapon.cooldown.coerceAtLeast(0.24f)
                }
            }
        }

        val fwdX = sin(v.yaw)
        val fwdZ = cos(v.yaw)
        val rightX = cos(v.yaw)
        val rightZ = -sin(v.yaw)

        var forwardVel = v.vx * fwdX + v.vz * fwdZ
        var lateralVel = v.vx * rightX + v.vz * rightZ

        // Gather throttle & steering from buttons OR joystick
        var throttle = 0f
        if (input.gas) throttle += 1f
        if (input.brake) throttle -= 1f
        if (abs(input.moveY) > 0.1f && throttle == 0f) throttle = -input.moveY

        var steer = 0f
        if (input.steerLeft) steer += 1f
        if (input.steerRight) steer -= 1f
        if (abs(input.moveX) > 0.1f && steer == 0f) steer = -input.moveX

        // Nitro boost!
        val wantsNitro = input.nitro && player.nitro > 4f
        v.nitroActive = wantsNitro
        if (wantsNitro) {
            if (!nitroWasActive) onAudio(AudioEvent.NITRO_START, 0.6f)
            player.nitro = (player.nitro - dt * 26f).coerceAtLeast(0f)
            if (throttle < 0.2f) throttle = 1f
            // Spawn fiery cyan/orange nitro flame particles
            spawnNitroFlame(v)
        }
        nitroWasActive = wantsNitro

        val boostMult = if (wantsNitro) 1.48f else 1.0f
        val maxSpd = v.kind.maxSpeed * boostMult

        // Acceleration & braking
        if (v.grounded) {
            if (throttle > 0.05f) {
                forwardVel += v.kind.accel * boostMult * throttle * dt
                engineAudioAccum += dt
                val revInterval = (0.28f - (abs(forwardVel) / 48f) * 0.12f).coerceIn(0.14f, 0.28f)
                if (engineAudioAccum >= revInterval) {
                    engineAudioAccum = 0f
                    val intensity = ((abs(forwardVel) / maxSpd).coerceIn(0.25f, 1.0f) * throttle).coerceIn(0.2f, 1.0f)
                    onAudio(AudioEvent.ENGINE_REV, intensity)
                }
            } else if (throttle < -0.05f) {
                if (forwardVel > 2.5f) {
                    // Handbrake drift!
                    forwardVel -= v.kind.accel * 1.6f * (-throttle) * dt
                    v.driftFactor = (v.driftFactor + dt * 5f).coerceAtMost(1f)
                } else {
                    forwardVel += v.kind.accel * 0.65f * throttle * dt
                }
            } else {
                // Smooth coasting drag
                forwardVel *= (1f - dt * 1.6f).coerceAtLeast(0f)
            }
        }
        forwardVel = forwardVel.coerceIn(-maxSpd * 0.4f, maxSpd)

        // Steering scales nicely with speed and works in reverse
        val speedRatio = (abs(forwardVel) / 14f).coerceIn(0f, 1f)
        val steerSign = if (forwardVel >= -0.5f) 1f else -1f
        val driftBoost = if (input.brake && abs(forwardVel) > 10f) 1.28f else 1f
        if (v.grounded) {
            v.yaw += steer * v.kind.turnRate * speedRatio * steerSign * driftBoost * dt
        } else {
            // Slight mid-air attitude control
            v.yaw += steer * 0.6f * dt
        }
        v.steerVisual += (steer - v.steerVisual) * (dt * 12f).coerceAtMost(1f)

        // Recompute basis after yaw update
        val nFwdX = sin(v.yaw)
        val nFwdZ = cos(v.yaw)
        val nRightX = cos(v.yaw)
        val nRightZ = -sin(v.yaw)

        // Arcade grip / drift lateral damping
        val drifting = (input.brake && abs(steer) > 0.2f && abs(forwardVel) > 10f) || abs(lateralVel) > 5.5f
        val grip = if (!v.grounded) 0.5f else if (drifting) 2.1f else 7.2f
        lateralVel *= (1f - grip * dt).coerceAtLeast(0f)

        if (v.grounded && drifting && abs(forwardVel) > 9f) {
            v.driftFactor = (v.driftFactor + dt * 4f).coerceAtMost(1f)
            spawnDriftSmoke(v)
            screechAudioAccum += dt
            if (screechAudioAccum >= 0.26f) {
                screechAudioAccum = 0f
                onAudio(AudioEvent.TIRE_SCREECH, (abs(forwardVel) / 30f).coerceIn(0.35f, 0.9f))
            }
            skidAccum += dt
            if (skidAccum >= 0.032f) {
                skidAccum = 0f
                val rearX = v.x - sin(v.yaw) * (v.kind.halfLength * 0.62f)
                val rearZ = v.z - cos(v.yaw) * (v.kind.halfLength * 0.62f)
                val trackW = v.kind.halfWidth * 0.78f
                val lx = cos(v.yaw) * trackW
                val lz = -sin(v.yaw) * trackW
                val groundY = v.y + 0.045f
                skidMarks.add(SkidMark(rearX + lx, groundY, rearZ + lz, v.yaw, 9f))
                if (v.kind != VehicleKind.CYCLE) {
                    skidMarks.add(SkidMark(rearX - lx, groundY, rearZ - lz, v.yaw, 9f))
                }
                while (skidMarks.size > 160) skidMarks.removeAt(0)
            }
            driftScoreAccum += abs(forwardVel) * dt * 1.15f
            if (driftScoreAccum >= 65f) {
                addScore(65, "DRIFT!", 0xFF00E5FF)
                driftScoreAccum = 0f
            }
        } else {
            v.driftFactor = (v.driftFactor - dt * 5f).coerceAtLeast(0f)
            screechAudioAccum = 0.22f
        }

        // Convert local velocities back to world space
        v.vx = nFwdX * forwardVel + nRightX * lateralVel
        v.vz = nFwdZ * forwardVel + nRightZ * lateralVel
        v.speed = hypot(v.vx, v.vz)
        v.wheelSpin += forwardVel * dt * 1.8f

        // Suspension tilt visuals
        val targetPitch = (-throttle * 0.055f + (if (wantsNitro) -0.04f else 0f)).coerceIn(-0.12f, 0.12f)
        val targetRoll = (-steer * (abs(forwardVel) / 36f) * 0.11f).coerceIn(-0.16f, 0.16f)
        v.pitchTilt += (targetPitch - v.pitchTilt) * (dt * 10f).coerceAtMost(1f)
        v.rollTilt += (targetRoll - v.rollTilt) * (dt * 10f).coerceAtMost(1f)

        // Move & building collision
        val prevGround = world.getGroundHeightAt(v.x, v.z, v.y)
        v.x += v.vx * dt
        v.z += v.vz * dt
        tmpPos[0] = v.x
        tmpPos[1] = v.z
        val hitNorm = world.resolveCollisions(tmpPos, v.kind.halfWidth + 0.35f)
        v.x = tmpPos[0]
        v.z = tmpPos[1]
        if (hitNorm != null) {
            val dot = v.vx * hitNorm[0] + v.vz * hitNorm[1]
            if (dot < -2f) {
                val impact = abs(dot)
                v.vx -= hitNorm[0] * dot * 1.35f
                v.vz -= hitNorm[1] * dot * 1.35f
                v.vx *= 0.65f
                v.vz *= 0.65f
                if (impact > 9f) {
                    v.health = (v.health - impact * 0.35f).coerceAtLeast(18f)
                    screenShake = (screenShake + 0.35f).coerceAtMost(0.8f)
                    spawnSparks(v.x - hitNorm[0] * 1.4f, v.y + 0.8f, v.z - hitNorm[1] * 1.4f, 8)
                    onAudio(if (impact > 20f) AudioEvent.IMPACT_HEAVY else AudioEvent.IMPACT_LIGHT, 0.65f)
                }
            }
        }

        // Ground height + ramp launch physics!
        val nextGround = world.getGroundHeightAt(v.x, v.z, v.y)
        val ramp = world.getRampAt(v.x, v.z)
        val slopeVy = if (v.grounded && ramp != null && nextGround > prevGround + 0.01f) {
            ((nextGround - prevGround) / dt).coerceIn(0f, 19f)
        } else 0f

        if (v.grounded && prevGround > CityConfig.SIDEWALK_Y + 0.6f && nextGround < prevGround - 0.5f) {
            // Launched off top lip of stunt ramp!
            v.grounded = false
            v.vy = maxOf(v.vy, v.speed * 0.34f).coerceIn(7f, 17f)
            onAudio(AudioEvent.JUMP, 0.6f)
        }

        if (v.grounded) {
            v.y = nextGround
            v.vy = slopeVy
            if (v.airTime > 0.35f) {
                val pts = (v.airTime * 220f).toInt().coerceAtLeast(120)
                stuntsDone++
                addScore(pts, "BIG AIR!", 0xFFFFC933)
                spawnShockwave(v.x, v.y + 0.2f, v.z, 7.5f, 1f, 0.78f, 0.22f)
                screenShake = 0.45f
            }
            v.airTime = 0f
        } else {
            v.airTime += dt
            v.vy -= 24f * dt
            v.y += v.vy * dt
            if (v.y <= nextGround) {
                v.y = nextGround
                if (v.airTime > 0.32f) {
                    val pts = (v.airTime * 240f).toInt().coerceAtLeast(150)
                    stuntsDone++
                    addScore(pts, "STUNT LANDING!", 0xFFFFC933)
                    spawnShockwave(v.x, v.y + 0.2f, v.z, 8f, 1f, 0.8f, 0.2f)
                    spawnDust(v.x, v.y, v.z, 10)
                    onAudio(AudioEvent.IMPACT_LIGHT, 0.65f)
                }
                v.vy = 0f
                v.grounded = true
                v.airTime = 0f
            }
        }
    }

    /** Smooth arcade Z-axis helicopter flight controller with hovering, banking, altitude Up/Down & gunship dual weapons! */
    private fun updateDrivenHelicopter(v: Vehicle, dt: Float) {
        // Realistic rotor spool-up physics! Needs RPM before generating full lift.
        v.rotorSpin = (v.rotorSpin + dt * 0.85f).coerceAtMost(1f)
        v.rotorAngle += dt * (3f + v.rotorSpin * 32f)
        rotorAudioAccum += dt
        val rotorPeriod = (0.34f - v.rotorSpin * 0.16f).coerceIn(0.18f, 0.34f)
        if (rotorAudioAccum >= rotorPeriod && screenState == ScreenState.PLAYING) {
            rotorAudioAccum = 0f
            onAudio(AudioEvent.HELI_ROTOR, (0.18f + v.rotorSpin * 0.30f))
        }

        // Fire Attack Gunship dual pulse cannons & unguided rocket pods!
        if (input.pulsePressed) {
            input.pulsePressed = false
            if (player.pulseCooldown <= 0f) {
                val noseX = v.x + sin(v.yaw) * 3.4f
                val noseZ = v.z + cos(v.yaw) * 3.4f
                if (v.kind == VehicleKind.CHOPPER_GUNSHIP) {
                    val rx = cos(v.yaw) * 1.85f
                    val rz = -sin(v.yaw) * 1.85f
                    fireRocket(noseX + rx, v.y + 1.0f, noseZ + rz, v.yaw, pitchVy = -9.5f, fromPlayer = true)
                    fireRocket(noseX - rx, v.y + 1.0f, noseZ - rz, v.yaw, pitchVy = -9.5f, fromPlayer = true)
                    screenShake = (screenShake + 0.35f).coerceAtMost(0.85f)
                    player.pulseCooldown = 0.55f
                } else {
                    fireSelectedWeapon(noseX, v.y + 0.8f, noseZ, v.yaw, isHeavy = false)
                    player.pulseCooldown = selectedWeapon.cooldown
                }
            }
        }

        var throttle = 0f
        if (input.gas) throttle += 1f
        if (input.brake) throttle -= 1f
        if (abs(input.moveY) > 0.1f && throttle == 0f) throttle = -input.moveY

        var steer = 0f
        if (input.steerLeft) steer += 1f
        if (input.steerRight) steer -= 1f
        if (abs(input.moveX) > 0.1f && steer == 0f) steer = -input.moveX

        val wantsNitro = input.nitro && player.nitro > 4f
        v.nitroActive = wantsNitro
        if (wantsNitro) {
            player.nitro = (player.nitro - dt * 22f).coerceAtLeast(0f)
            if (throttle < 0.2f) throttle = 1f
        }
        val boost = if (wantsNitro) 1.38f else 1.0f

        // Smooth rooftop-aware ground height! (Returns skyscraper roof Y when above the roof!)
        val groundY = world.getGroundHeightAt(v.x, v.z, v.y)
        val hasLift = v.rotorSpin >= 0.55f
        val airborne = v.y > groundY + 0.35f

        // Smooth yaw turn
        v.yaw += steer * (if (airborne) v.kind.turnRate else 0.7f) * dt
        val fwdX = sin(v.yaw)
        val fwdZ = cos(v.yaw)

        // Momentum-based horizontal flight velocity
        val targetVx = if (airborne && hasLift) fwdX * throttle * v.kind.maxSpeed * boost else 0f
        val targetVz = if (airborne && hasLift) fwdZ * throttle * v.kind.maxSpeed * boost else 0f
        val accelLerp = (dt * (if (abs(throttle) > 0.1f) 3.1f else 1.9f)).coerceAtMost(1f)
        v.vx += (targetVx - v.vx) * accelLerp
        v.vz += (targetVz - v.vz) * accelLerp
        v.speed = hypot(v.vx, v.vz)

        // Climb / Descend / Hover with gentle ground-effect cushion near rooftops & streets!
        var targetVy = 0f
        if (hasLift) {
            if (input.altitudeUp) targetVy += 15.5f
            if (input.altitudeDown) targetVy -= 11.5f
            if (!input.altitudeUp && !input.altitudeDown && !airborne && abs(throttle) > 0.18f) {
                targetVy = 9.5f // Smooth takeoff assist when pushing forward
            }
            if (!input.altitudeUp && input.altitudeDown && (v.y - groundY) < 4.5f) {
                // Soft flare cushion right before touching down on a rooftop helipad!
                targetVy = -4.5f
            }
        } else {
            targetVy = -6f
        }
        v.vy += (targetVy - v.vy) * (dt * 4.2f).coerceAtMost(1f)

        v.x = (v.x + v.vx * dt).coerceIn(-CityConfig.WORLD_LIMIT, CityConfig.WORLD_LIMIT)
        v.z = (v.z + v.vz * dt).coerceIn(-CityConfig.WORLD_LIMIT, CityConfig.WORLD_LIMIT)
        val nextGroundY = world.getGroundHeightAt(v.x, v.z, v.y)
        v.y = (v.y + v.vy * dt).coerceIn(nextGroundY, 68f)

        // Downwash dust puffs when hovering close over a street or building rooftop!
        val agl = v.y - nextGroundY
        if (hasLift && agl in 0.2f..7.5f && rng.nextFloat() < 0.35f) {
            spawnDust(v.x + (rng.nextFloat() - 0.5f) * 4.5f, nextGroundY + 0.15f, v.z + (rng.nextFloat() - 0.5f) * 4.5f, 1)
        }

        val wasGrounded = v.grounded
        v.grounded = v.y <= nextGroundY + 0.28f
        if (v.grounded && !wasGrounded && v.vy < -2f) {
            onAudio(AudioEvent.IMPACT_LIGHT, 0.48f)
            if (nextGroundY > 8f) {
                addScore(250, "ROOFTOP LANDING!", 0xFF00E5FF)
                spawnShockwave(v.x, nextGroundY + 0.25f, v.z, 7.5f, 0f, 0.92f, 1f)
            }
            v.vy = 0f
        }

        // Height-aware building collision: glides freely OVER roofs, deflects off side walls!
        tmpPos[0] = v.x; tmpPos[1] = v.z
        val hit = world.resolveCollisions(tmpPos, v.kind.halfWidth + 0.8f, v.y)
        if (hit != null) {
            v.x = tmpPos[0]; v.z = tmpPos[1]
            v.vx *= 0.38f; v.vz *= 0.38f
            spawnSparks(v.x, v.y + 1.2f, v.z, 5)
            onAudio(AudioEvent.IMPACT_LIGHT, 0.45f)
        }

        // Expressive nose-down pitch & banking roll (levels smoothly when landed!)
        val targetPitch = if (v.grounded) 0f else (throttle * 0.22f).coerceIn(-0.28f, 0.28f)
        val targetRoll = if (v.grounded) 0f else (-steer * 0.34f).coerceIn(-0.38f, 0.38f)
        v.pitchTilt += (targetPitch - v.pitchTilt) * (dt * 5.5f).coerceAtMost(1f)
        v.rollTilt += (targetRoll - v.rollTilt) * (dt * 5.5f).coerceAtMost(1f)
    }

    private fun updateTrafficAndPatrol(dt: Float) {
        if (ambulanceSpawnCooldown > 0f) ambulanceSpawnCooldown -= dt
        for (v in vehicles) {
            if (v.destroyed) {
                v.respawnTimer -= dt
                if (v.respawnTimer <= 0f) {
                    v.destroyed = false
                    v.health = v.kind.maxHealth
                }
                continue
            }
            // Spin down parked helicopter rotors gracefully
            if (v.kind.isHeli && v.id != player.inVehicleId && v.role != VehicleRole.AIR_PATROL) {
                v.rotorSpin = (v.rotorSpin - dt * 0.45f).coerceAtLeast(0.08f)
                v.rotorAngle += dt * (2f + v.rotorSpin * 20f)
            }
            // Emit realistic damage smoke & fire flames on heavily damaged vehicles!
            val hpRatio = v.health / v.kind.maxHealth
            if (v.id != player.inVehicleId && hpRatio < 0.55f) {
                v.smokeTimer -= dt
                if (v.smokeTimer <= 0f) {
                    v.smokeTimer = if (hpRatio < 0.28f) 0.08f else 0.16f
                    val isFire = hpRatio < 0.28f
                    spawnParticles(
                        v.x + sin(v.yaw) * 1.1f, v.y + 1.15f, v.z + cos(v.yaw) * 1.1f,
                        count = 1,
                        r = if (isFire) 1.0f else 0.28f,
                        g = if (isFire) 0.42f else 0.30f,
                        b = if (isFire) 0.08f else 0.34f,
                        speed = 2.6f,
                        additive = isFire
                    )
                }
            }

            if (v.id == player.inVehicleId) continue
            if (v.aiCooldown > 0f) v.aiCooldown -= dt

            when (v.role) {
                VehicleRole.PARKED, VehicleRole.PLAYER_RIDE -> {
                    v.vx *= (1f - dt * 5f).coerceAtLeast(0f)
                    v.vz *= (1f - dt * 5f).coerceAtLeast(0f)
                    v.speed = hypot(v.vx, v.vz)
                    v.x += v.vx * dt
                    v.z += v.vz * dt
                    tmpPos[0] = v.x
                    tmpPos[1] = v.z
                    world.resolveCollisions(tmpPos, v.kind.halfWidth + 0.35f)
                    v.x = tmpPos[0]
                    v.z = tmpPos[1]
                    if (!v.kind.isHeli) {
                        v.y = world.getGroundHeightAt(v.x, v.z, v.y)
                    } else {
                        val gY = world.getGroundHeightAt(v.x, v.z, 0.2f)
                        if (v.y > gY) v.y = (v.y - dt * 5f).coerceAtLeast(gY)
                        v.pitchTilt *= (1f - dt * 3f).coerceAtLeast(0f)
                        v.rollTilt *= (1f - dt * 3f).coerceAtLeast(0f)
                    }
                }
                VehicleRole.TRAFFIC -> updateTrafficAi(v, dt)
                VehicleRole.PATROL, VehicleRole.SWAT_UNIT -> updatePatrolAi(v, dt)
                VehicleRole.EMERGENCY -> updateTrafficAi(v, dt)
                VehicleRole.AIR_PATROL -> updateAirPatrolAi(v, dt)
                VehicleRole.RIVAL -> updateRivalAi(v, dt)
                VehicleRole.BRAWL_BOT -> updateBrawlBotAi(v, dt)
            }
        }
    }

    /** Police Pursuit Helicopter orbits overhead tracking the player with a live spotlight beam! */
    private fun updateAirPatrolAi(v: Vehicle, dt: Float) {
        v.rotorSpin = 1f
        v.rotorAngle += dt * 28f
        val orbitAngle = worldTime * 0.48f + (v.id % 5) * 1.2f
        val orbitR = 26f
        val tx = player.x + cos(orbitAngle) * orbitR
        val tz = player.z + sin(orbitAngle) * orbitR
        val targetY = (player.y + 22f).coerceIn(22f, 52f)
        val dx = tx - v.x
        val dz = tz - v.z
        v.vx += (dx * 1.6f - v.vx) * (dt * 2.5f).coerceAtMost(1f)
        v.vz += (dz * 1.6f - v.vz) * (dt * 2.5f).coerceAtMost(1f)
        v.x += v.vx * dt
        v.z += v.vz * dt
        v.y += (targetY - v.y) * (dt * 2.5f).coerceAtMost(1f)
        // Always point nose toward the player!
        val desiredYaw = atan2(player.x - v.x, player.z - v.z)
        v.yaw += wrapAngle(desiredYaw - v.yaw) * (dt * 3.5f).coerceAtMost(1f)
        v.pitchTilt = 0.14f
        v.rollTilt = -0.18f
        if (screenState == ScreenState.PLAYING && hypot(v.x - player.x, v.z - player.z) < 42f && heatLevel >= 3) {
            onAudio(AudioEvent.HELI_ROTOR, 0.22f)
        }
    }

    private fun spawnBrawlBots(count: Int) {
        val botColors = listOf(
            Triple(0.98f, 0.16f, 0.36f),
            Triple(1.00f, 0.42f, 0.10f),
            Triple(0.76f, 0.18f, 0.96f),
            Triple(0.98f, 0.72f, 0.12f),
            Triple(0.08f, 0.86f, 0.78f)
        )
        val spots = listOf(
            -60f to 0f, 60f to 0f, 0f to -60f, -60f to 60f, 60f to -60f
        )
        for (i in 0 until count) {
            val sp = spots[i % spots.size]
            val col = botColors[i % botColors.size]
            vehicles.add(
                Vehicle(
                    id = nextVehicleId++,
                    kind = if (i % 2 == 0) VehicleKind.MUSCLE else VehicleKind.BUGGY,
                    role = VehicleRole.BRAWL_BOT,
                    x = sp.first, z = sp.second, yaw = i * 1.1f,
                    r = col.first, g = col.second, b = col.third,
                    health = 85f
                )
            )
        }
    }

    private fun updateBrawlBotAi(v: Vehicle, dt: Float) {
        if (screenState != ScreenState.PLAYING) {
            updateTrafficAi(v, dt)
            return
        }
        val dx = player.x - v.x
        val dz = player.z - v.z
        val targetYaw = atan2(dx, dz)
        val diff = wrapAngle(targetYaw - v.yaw)
        v.yaw += diff * (dt * 4.2f).coerceAtMost(1f)
        val chaseSpeed = when (gameMode) {
            GameMode.KINGPIN -> if (crownHeldByPlayer) 29f else 21f
            GameMode.SWAG -> if (carryingSwag) 27f else 19f
            else -> 25f
        }
        v.speed += (chaseSpeed - v.speed) * (dt * 3.8f).coerceAtMost(1f)
        v.vx = sin(v.yaw) * v.speed
        v.vz = cos(v.yaw) * v.speed
        v.wheelSpin += v.speed * dt * 1.8f
        v.x += v.vx * dt
        v.z += v.vz * dt
        tmpPos[0] = v.x
        tmpPos[1] = v.z
        val hit = world.resolveCollisions(tmpPos, v.kind.halfWidth + 0.35f)
        v.x = tmpPos[0]
        v.z = tmpPos[1]
        if (hit != null) v.yaw += 1.0f * dt * 2.5f
        v.y = world.getGroundHeightAt(v.x, v.z, v.y)
    }

    private fun awardBrawlDamage(target: Vehicle, dmg: Float, reason: String) {
        target.health -= dmg
        if (target.health <= 0f) {
            knockouts++
            addScore(350, "$reason KO!", 0xFFFF2E93)
            cash += 200
            spawnShockwave(target.x, 0.35f, target.z, 11f, 1f, 0.18f, 0.56f)
            spawnParticles(target.x, 1.4f, target.z, 18, 1f, 0.72f, 0.16f, speed = 13f, additive = true)
            onAudio(AudioEvent.IMPACT_HEAVY, 0.8f)
            // Respawn bot away from player for nonstop arcade action!
            val ang = rng.nextFloat() * 6.28f
            target.x = (player.x + cos(ang) * 72f).coerceIn(-122f, 122f)
            target.z = (player.z + sin(ang) * 72f).coerceIn(-122f, 122f)
            target.vx = 0f; target.vz = 0f
            target.health = 85f
        }
    }

    private fun updateTrafficAi(v: Vehicle, dt: Float) {
        val cruiseSpeed = 14.5f
        val targetYaw = if (v.aiAxisX) {
            if (v.aiDir > 0) (PI / 2.0).toFloat() else -(PI / 2.0).toFloat()
        } else {
            if (v.aiDir > 0) 0f else PI.toFloat()
        }
        val diff = wrapAngle(targetYaw - v.yaw)
        v.yaw += diff * (dt * 6f).coerceAtMost(1f)

        val fX = sin(v.yaw)
        val fZ = cos(v.yaw)
        // Simple obstacle check ahead so cars slow politely
        var blocked = false
        for (other in vehicles) {
            if (other.id == v.id) continue
            val dx = other.x - v.x
            val dz = other.z - v.z
            val d2 = dx * dx + dz * dz
            if (d2 < 85f && (dx * fX + dz * fZ) > 1.5f) {
                blocked = true
                break
            }
        }

        val desired = if (blocked) 0f else cruiseSpeed
        v.speed += (desired - v.speed) * (dt * 3.5f).coerceAtMost(1f)
        v.vx = fX * v.speed
        v.vz = fZ * v.speed
        v.wheelSpin += v.speed * dt * 1.8f

        v.x += v.vx * dt
        v.z += v.vz * dt

        // Turn smoothly at outer boundary to stay on the road network
        if (v.aiAxisX) {
            if (v.x > 122f) { v.aiDir = -1; v.z -= 8f }
            if (v.x < -122f) { v.aiDir = 1; v.z += 8f }
            // Keep snapped near valid road lane
            val nearestRc = CityConfig.ROAD_CENTERS.minByOrNull { abs(it - v.z) } ?: 0f
            val lane = nearestRc + if (v.aiDir > 0) 4.0f else -4.0f
            v.z += (lane - v.z) * (dt * 1.5f).coerceAtMost(1f)
        } else {
            if (v.z > 122f) { v.aiDir = -1; v.x += 8f }
            if (v.z < -122f) { v.aiDir = 1; v.x -= 8f }
            val nearestRc = CityConfig.ROAD_CENTERS.minByOrNull { abs(it - v.x) } ?: 0f
            val lane = nearestRc + if (v.aiDir > 0) -4.0f else 4.0f
            v.x += (lane - v.x) * (dt * 1.5f).coerceAtMost(1f)
        }

        tmpPos[0] = v.x
        tmpPos[1] = v.z
        world.resolveCollisions(tmpPos, v.kind.halfWidth + 0.35f)
        v.x = tmpPos[0]
        v.z = tmpPos[1]
        v.y = world.getGroundHeightAt(v.x, v.z, v.y)
    }

    private fun updatePatrolAi(v: Vehicle, dt: Float) {
        v.sirenTimer += dt
        if (heatLevel >= 1 && screenState == ScreenState.PLAYING) {
            val dx = player.x - v.x
            val dz = player.z - v.z
            val dist = hypot(dx, dz)
            if (dist < 42f) {
                onAudio(AudioEvent.SIREN_CHIRP, 0.20f)
            }
            // Smart intercept steering so police actively box you in instead of circling!
            val pv = getPlayerVehicle()
            val leadX = player.x + (pv?.vx ?: player.vx) * 0.35f
            val leadZ = player.z + (pv?.vz ?: player.vz) * 0.35f
            val targetYaw = atan2(leadX - v.x, leadZ - v.z)
            val diff = wrapAngle(targetYaw - v.yaw)
            v.yaw += diff * (dt * 4.8f).coerceAtMost(1f)
            val desiredSpd = when {
                dist < 8.5f -> 12f // Box in & arrest!
                else -> (22f + heatLevel * 4.4f).coerceAtMost(40f)
            }
            v.speed += (desiredSpd - v.speed) * (dt * 4.0f).coerceAtMost(1f)
            v.vx = sin(v.yaw) * v.speed
            v.vz = cos(v.yaw) * v.speed
            v.wheelSpin += v.speed * dt * 1.8f

            v.x += v.vx * dt
            v.z += v.vz * dt
            tmpPos[0] = v.x
            tmpPos[1] = v.z
            val hit = world.resolveCollisions(tmpPos, v.kind.halfWidth + 0.35f, v.y)
            v.x = tmpPos[0]
            v.z = tmpPos[1]
            if (hit != null) {
                // Smart perpendicular dodge around building corners
                val slideDir = if (diff >= 0f) 1f else -1f
                v.yaw += slideDir * 1.6f * dt * 2.5f
            }
            v.y = world.getGroundHeightAt(v.x, v.z, v.y)
        } else {
            updateTrafficAi(v, dt)
        }
    }

    private fun updateRivalAi(v: Vehicle, dt: Float) {
        val cps = world.raceCheckpoints
        if (cps.isEmpty()) return
        val cp = cps[v.raceCheckpointIndex % cps.size]
        val dx = cp.x - v.x
        val dz = cp.z - v.z
        val dist = hypot(dx, dz)
        if (dist < cp.radius + 3f) {
            v.raceCheckpointIndex++
            if (v.raceCheckpointIndex >= cps.size) {
                v.raceCheckpointIndex = 0
                v.raceLap++
            }
        }
        val targetYaw = atan2(dx, dz)
        val diff = wrapAngle(targetYaw - v.yaw)
        v.yaw += diff * (dt * 5.2f).coerceAtMost(1f)
        // Friendly competitive rubber-banding
        val baseSpd = 28.5f + ((v.id % 3) * 1.6f)
        v.speed += (baseSpd - v.speed) * (dt * 3.2f).coerceAtMost(1f)
        v.vx = sin(v.yaw) * v.speed
        v.vz = cos(v.yaw) * v.speed
        v.wheelSpin += v.speed * dt * 1.8f
        v.x += v.vx * dt
        v.z += v.vz * dt
        tmpPos[0] = v.x
        tmpPos[1] = v.z
        world.resolveCollisions(tmpPos, v.kind.halfWidth + 0.35f)
        v.x = tmpPos[0]
        v.z = tmpPos[1]
        v.y = world.getGroundHeightAt(v.x, v.z, v.y)
    }

    private fun updatePedestrians(dt: Float) {
        for (p in pedestrians) {
            when (p.state) {
                PedState.KNOCKED -> {
                    p.stateTimer -= dt
                    p.spinAngle += dt * 11f
                    p.x += p.vx * dt
                    p.z += p.vz * dt
                    p.vx *= (1f - dt * 2.4f).coerceAtLeast(0f)
                    p.vz *= (1f - dt * 2.4f).coerceAtLeast(0f)
                    p.vy -= 22f * dt
                    p.y += p.vy * dt
                    val gy = world.getGroundHeightAt(p.x, p.z, p.y)
                    if (p.y <= gy) {
                        p.y = gy
                        p.vy = if (abs(p.vy) > 4f) -p.vy * 0.35f else 0f
                    }
                    tmpPos[0] = p.x
                    tmpPos[1] = p.z
                    world.resolveCollisions(tmpPos, 0.45f)
                    p.x = tmpPos[0]
                    p.z = tmpPos[1]
                    if (p.stateTimer <= 0f) {
                        p.state = PedState.WALK
                        p.spinAngle = 0f
                    }
                }
                PedState.FLEE -> {
                    p.stateTimer -= dt
                    p.walkPhase += dt * 14f
                    val fSpeed = p.speed * 2.35f
                    p.x += sin(p.yaw) * fSpeed * dt
                    p.z += cos(p.yaw) * fSpeed * dt
                    tmpPos[0] = p.x
                    tmpPos[1] = p.z
                    world.resolveCollisions(tmpPos, 0.45f)
                    p.x = tmpPos[0]
                    p.z = tmpPos[1]
                    p.y = world.getGroundHeightAt(p.x, p.z, p.y)
                    if (p.stateTimer <= 0f) {
                        p.state = PedState.WALK
                    }
                }
                PedState.WALK, PedState.WAVE -> {
                    p.walkPhase += dt * (4.5f + p.speed * 1.4f)
                    if (p.patrolAxisX) {
                        p.x += p.patrolDir * p.speed * dt
                        if (p.x > p.patrolMax) p.patrolDir = -1f
                        if (p.x < p.patrolMin) p.patrolDir = 1f
                        p.yaw = if (p.patrolDir > 0f) (PI / 2.0).toFloat() else -(PI / 2.0).toFloat()
                    } else {
                        p.z += p.patrolDir * p.speed * dt
                        if (p.z > p.patrolMax) p.patrolDir = -1f
                        if (p.z < p.patrolMin) p.patrolDir = 1f
                        p.yaw = if (p.patrolDir > 0f) 0f else PI.toFloat()
                    }
                    p.y = world.getGroundHeightAt(p.x, p.z, p.y)

                    // React to fast nearby player vehicle!
                    if (screenState == ScreenState.PLAYING) {
                        val pv = getPlayerVehicle()
                        if (pv != null && pv.speed > 12f) {
                            val d = hypot(p.x - pv.x, p.z - pv.z)
                            if (d < 10f) {
                                p.state = PedState.FLEE
                                p.stateTimer = 2.6f
                                p.yaw = atan2(p.x - pv.x, p.z - pv.z)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun resolveVehicleInteractions(dt: Float) {
        val count = vehicles.size
        // Vehicle vs Vehicle collisions
        for (i in 0 until count) {
            val a = vehicles[i]
            if (a.destroyed) continue
            for (j in i + 1 until count) {
                val b = vehicles[j]
                if (b.destroyed) continue
                val minDist = (a.kind.halfWidth + b.kind.halfWidth) * 1.12f
                val dx = b.x - a.x
                val dz = b.z - a.z
                val d2 = dx * dx + dz * dz
                if (d2 < minDist * minDist && d2 > 0.0001f && abs(a.y - b.y) < 2.2f) {
                    val d = sqrt(d2)
                    val nx = dx / d
                    val nz = dz / d
                    val overlap = minDist - d
                    val totalMass = a.kind.mass + b.kind.mass
                    val ratioA = b.kind.mass / totalMass
                    val ratioB = a.kind.mass / totalMass
                    a.x -= nx * overlap * ratioA
                    a.z -= nz * overlap * ratioA
                    b.x += nx * overlap * ratioB
                    b.z += nz * overlap * ratioB

                    val rvx = b.vx - a.vx
                    val rvz = b.vz - a.vz
                    val relNormal = rvx * nx + rvz * nz
                    if (relNormal < 0f) {
                        val imp = -1.42f * relNormal
                        a.vx -= nx * imp * ratioA
                        a.vz -= nz * imp * ratioA
                        b.vx += nx * imp * ratioB
                        b.vz += nz * imp * ratioB

                        if (abs(relNormal) > 8f && (a.id == player.inVehicleId || b.id == player.inVehicleId)) {
                            screenShake = (screenShake + 0.35f).coerceAtMost(0.85f)
                            spawnSparks((a.x + b.x) * 0.5f, maxOf(a.y, b.y) + 0.9f, (a.z + b.z) * 0.5f, 10)
                            onAudio(if (abs(relNormal) > 18f) AudioEvent.IMPACT_HEAVY else AudioEvent.IMPACT_LIGHT, 0.7f)
                            val other = if (a.id == player.inVehicleId) b else a
                            if (other.aiCooldown <= 0f) {
                                other.aiCooldown = 1.0f
                                when (other.role) {
                                    VehicleRole.PATROL, VehicleRole.SWAT_UNIT -> {
                                        addScore(180, "TAKEDOWN!", 0xFFFF3855)
                                        addHeat(28f)
                                    }
                                    VehicleRole.BRAWL_BOT -> {
                                        if (gameMode == GameMode.KINGPIN && crownHeldByPlayer && abs(relNormal) > 16f) {
                                            crownHeldByPlayer = false
                                            crownX = (player.x + (rng.nextFloat() - 0.5f) * 30f).coerceIn(-116f, 116f)
                                            crownZ = (player.z + (rng.nextFloat() - 0.5f) * 30f).coerceIn(-116f, 116f)
                                            showBanner("CROWN DROPPED!", 0xFFFF3855)
                                        }
                                        awardBrawlDamage(other, abs(relNormal) * 2.1f, "SLAM")
                                    }
                                    VehicleRole.TRAFFIC, VehicleRole.EMERGENCY -> {
                                        addScore(110, "SLAM!", 0xFFFF9B54)
                                        addHeat(14f)
                                    }
                                    else -> Unit
                                }
                            }
                            // Tank crushing power! Heavy tank deals massive smash damage to smaller vehicles
                            val playerCar = getPlayerVehicle()
                            if (playerCar?.kind == VehicleKind.TANK && other.kind != VehicleKind.TANK) {
                                damageVehicle(other, 95f, "CRUSHED!")
                            }
                        }
                    }
                }
            }
        }

        // Player Vehicle vs Pedestrians (PG-13 cartoon bounce + coin drop!)
        val pv = getPlayerVehicle()
        if (pv != null && pv.speed > 5f) {
            for (p in pedestrians) {
                if (p.state == PedState.KNOCKED) continue
                val dx = p.x - pv.x
                val dz = p.z - pv.z
                val r = pv.kind.halfWidth + 0.85f
                if (dx * dx + dz * dz < r * r && abs(p.y - pv.y) < 1.8f) {
                    knockPedestrian(p, pv.vx * 0.65f, pv.vz * 0.65f, 9f)
                    addScore(100, "STRIKE!", 0xFFFFC933)
                    addHeat(22f)
                    onAudio(AudioEvent.IMPACT_LIGHT, 0.55f)
                }
            }
        }

        // Player vs Smashable Crates
        val hitX = pv?.x ?: player.x
        val hitZ = pv?.z ?: player.z
        val hitR = if (pv != null) pv.kind.halfWidth + 1.0f else 1.1f
        for (c in crates) {
            if (!c.intact) continue
            val dx = c.x - hitX
            val dz = c.z - hitZ
            if (dx * dx + dz * dz < hitR * hitR && (pv != null || abs(player.vx) + abs(player.vz) > 4f)) {
                smashCrate(c)
            }
        }
    }

    private fun knockPedestrian(p: Pedestrian, pushVx: Float, pushVz: Float, upVy: Float) {
        p.state = PedState.KNOCKED
        p.stateTimer = 2.0f
        p.vx = pushVx + (rng.nextFloat() - 0.5f) * 5f
        p.vz = pushVz + (rng.nextFloat() - 0.5f) * 5f
        p.vy = upVy
        spawnParticles(p.x, p.y + 1.1f, p.z, 8, 1f, 0.86f, 0.2f, speed = 7f, additive = true)
        cash += 25
    }

    private fun smashCrate(c: Crate) {
        c.intact = false
        c.respawnTimer = 18f
        cratesSmashed++
        val pts = if (c.isHazard) 250 else 120
        addScore(pts, if (c.isHazard) "BOOM CRATE!" else "SMASH!", if (c.isHazard) 0xFFFF6D1F else 0xFFFFC933)
        cash += if (c.isHazard) 100 else 50
        onAudio(AudioEvent.CRATE_SMASH, 0.72f)
        screenShake = (screenShake + 0.35f).coerceAtMost(0.85f)
        spawnShockwave(c.x, 0.25f, c.z, if (c.isHazard) 9.5f else 5f, 1f, 0.45f, 0.12f)
        spawnParticles(c.x, 1.0f, c.z, 14, 1f, 0.55f, 0.16f, speed = 11f, additive = c.isHazard)
        if (c.isHazard) {
            addHeat(16f)
            // Blast nearby pedestrians playfully
            for (p in pedestrians) {
                val d = hypot(p.x - c.x, p.z - c.z)
                if (d < 9.5f && p.state != PedState.KNOCKED) {
                    val nx = (p.x - c.x) / d.coerceAtLeast(0.5f)
                    val nz = (p.z - c.z) / d.coerceAtLeast(0.5f)
                    knockPedestrian(p, nx * 13f, nz * 13f, 8.5f)
                }
            }
        }
    }

    private fun fireSelectedWeapon(x: Float, y: Float, z: Float, yaw: Float, isHeavy: Boolean) {
        when (if (isHeavy) WeaponKind.ROCKET else selectedWeapon) {
            WeaponKind.PULSE -> {
                firePulseBlaster(x, y, z, yaw)
            }
            WeaponKind.ARC_SMG -> {
                val spd = 56f
                projectiles.add(
                    Projectile(x, y, z, sin(yaw) * spd, 0f, cos(yaw) * spd, 0f, 1.0f, true, ProjectileKind.PULSE)
                )
                onAudio(AudioEvent.PULSE_ZAP, 0.45f)
            }
            WeaponKind.SCATTER -> {
                val spd = 46f
                for (spread in floatArrayOf(-0.18f, 0f, 0.18f)) {
                    val sy = yaw + spread
                    projectiles.add(
                        Projectile(x, y, z, sin(sy) * spd, 0f, cos(sy) * spd, 0f, 0.72f, true, ProjectileKind.PULSE)
                    )
                }
                spawnShockwave(x, y - 0.4f, z, 4.4f, 1f, 0.82f, 0.16f)
                onAudio(AudioEvent.PULSE_ZAP, 0.75f)
            }
            WeaponKind.ROCKET -> {
                fireRocket(x, y, z, yaw, pitchVy = 0.5f, fromPlayer = true)
            }
            WeaponKind.EMP_GRENADE -> {
                val spd = 28f
                projectiles.add(
                    Projectile(x, y + 0.3f, z, sin(yaw) * spd, 10.5f, cos(yaw) * spd, 22f, 1.85f, true, ProjectileKind.EMP_ORB)
                )
                onAudio(AudioEvent.JUMP, 0.55f)
            }
        }
    }

    private fun fireRocket(x: Float, y: Float, z: Float, yaw: Float, pitchVy: Float, fromPlayer: Boolean) {
        val spd = 52f
        projectiles.add(
            Projectile(x, y, z, sin(yaw) * spd, pitchVy, cos(yaw) * spd, 0f, 2.2f, fromPlayer, ProjectileKind.ROCKET)
        )
        spawnParticles(x, y, z, 6, 1f, 0.56f, 0.14f, speed = 6f, additive = true)
        onAudio(AudioEvent.NITRO_START, 0.55f)
    }

    private fun detonateRcCar(rc: Vehicle) {
        val bx = rc.x; val by = rc.y + 0.6f; val bz = rc.z
        player.inVehicleId = null
        player.x = (bx + 9f).coerceIn(-CityConfig.WORLD_LIMIT, CityConfig.WORLD_LIMIT)
        player.z = (bz + 9f).coerceIn(-CityConfig.WORLD_LIMIT, CityConfig.WORLD_LIMIT)
        player.y = world.getGroundHeightAt(player.x, player.z, 0.2f)
        player.vx = 0f; player.vy = 0f; player.vz = 0f
        triggerExplosion(bx, by, bz, radius = 16.5f, damage = 240f, label = "RC NITRO BOOM!", colorHex = 0xFFFF6D1F)
        vehicles.remove(rc)
    }

    private fun damageVehicle(v: Vehicle, dmg: Float, reason: String) {
        if (v.destroyed) return
        if (v.role == VehicleRole.BRAWL_BOT) {
            awardBrawlDamage(v, dmg, reason)
            return
        }
        v.health -= dmg
        if (v.health <= 0f) {
            v.health = 0f
            v.destroyed = true
            v.respawnTimer = 14f
            triggerExplosion(v.x, v.y + 0.9f, v.z, radius = 12f, damage = 90f, label = reason, colorHex = 0xFFFF6D1F)
            maybeSpawnAmbulanceNear(v.x, v.z)
        }
    }

    private fun triggerExplosion(x: Float, y: Float, z: Float, radius: Float, damage: Float, label: String, colorHex: Long) {
        onAudio(AudioEvent.ROCKET_BOOM, 0.9f)
        screenShake = (screenShake + 0.72f).coerceAtMost(1.2f)
        spawnShockwave(x, (y - 0.3f).coerceAtLeast(0.25f), z, radius, 1.0f, 0.45f, 0.12f)
        spawnParticles(x, y, z, 22, 1.0f, 0.52f, 0.12f, speed = 16f, additive = true)
        spawnParticles(x, y + 0.6f, z, 12, 0.24f, 0.26f, 0.30f, speed = 8f, additive = false)
        addScore(280, label, colorHex)
        addHeat(24f)

        for (c in crates) {
            if (c.intact && hypot(c.x - x, c.z - z) < radius) smashCrate(c)
        }
        for (p in pedestrians) {
            if (p.state != PedState.KNOCKED && hypot(p.x - x, p.z - z) < radius) {
                val dx = p.x - x; val dz = p.z - z
                val d = hypot(dx, dz).coerceAtLeast(0.5f)
                knockPedestrian(p, (dx / d) * 14f, (dz / d) * 14f, 11.5f)
            }
        }
        for (v in vehicles.toList()) {
            if (v.id == player.inVehicleId || v.destroyed) continue
            val d = hypot(v.x - x, v.z - z)
            if (d < radius) {
                val nx = (v.x - x) / d.coerceAtLeast(0.5f)
                val nz = (v.z - z) / d.coerceAtLeast(0.5f)
                v.vx += nx * 24f; v.vz += nz * 24f
                if (v.role == VehicleRole.BRAWL_BOT) {
                    awardBrawlDamage(v, damage * 0.85f, "BLAST")
                } else {
                    v.health = (v.health - damage * 0.6f).coerceAtLeast(1f)
                }
            }
        }
        maybeSpawnAmbulanceNear(x, z)
    }

    private fun maybeSpawnAmbulanceNear(x: Float, z: Float) {
        if (ambulanceSpawnCooldown > 0f) return
        if (vehicles.count { it.role == VehicleRole.EMERGENCY } >= 2) return
        ambulanceSpawnCooldown = 16f
        val angle = rng.nextFloat() * 6.28f
        val sx = (x + cos(angle) * 65f).coerceIn(-120f, 120f)
        val sz = (z + sin(angle) * 65f).coerceIn(-120f, 120f)
        vehicles.add(
            Vehicle(
                id = nextVehicleId++,
                kind = VehicleKind.AMBULANCE,
                role = VehicleRole.EMERGENCY,
                x = sx, z = sz, yaw = angle + PI.toFloat(),
                r = 0.96f, g = 0.97f, b = 1.0f,
                aiAxisX = rng.nextBoolean(),
                aiDir = if (rng.nextBoolean()) 1 else -1
            )
        )
    }

    private fun firePulseBlaster(x: Float, y: Float, z: Float, yaw: Float) {
        val spd = 48f
        projectiles.add(
            Projectile(
                x = x, y = y, z = z,
                vx = sin(yaw) * spd,
                vy = 0f,
                vz = cos(yaw) * spd,
                gravity = 0f,
                life = 1.4f,
                fromPlayer = true,
                kind = ProjectileKind.PULSE
            )
        )
        spawnShockwave(x, y - 0.5f, z, 3.8f, 0f, 0.90f, 1f)
        onAudio(AudioEvent.PULSE_ZAP, 0.65f)
    }

    private fun updateProjectiles(dt: Float) {
        val iter = projectiles.iterator()
        while (iter.hasNext()) {
            val pr = iter.next()
            pr.life -= dt
            pr.vy -= pr.gravity * dt
            pr.x += pr.vx * dt
            pr.y += pr.vy * dt
            pr.z += pr.vz * dt
            var remove = pr.life <= 0f
            var explode = false

            if (pr.kind == ProjectileKind.ROCKET) {
                spawnParticles(pr.x, pr.y, pr.z, 1, 1f, 0.66f, 0.22f, speed = 2.2f, additive = true)
            }

            // Ground impact for rockets & EMP grenades
            val gY = world.getGroundHeightAt(pr.x, pr.z, pr.y)
            if (pr.y <= gY + 0.25f) {
                explode = pr.kind == ProjectileKind.ROCKET || pr.kind == ProjectileKind.EMP_ORB
                remove = true
            }

            // Check buildings
            if (!remove) {
                tmpPos[0] = pr.x; tmpPos[1] = pr.z
                if (world.resolveCollisions(tmpPos, 0.4f) != null) {
                    explode = pr.kind == ProjectileKind.ROCKET || pr.kind == ProjectileKind.EMP_ORB
                    if (!explode) {
                        spawnShockwave(pr.x, pr.y - 0.3f, pr.z, 5.5f, 0f, 0.9f, 1f)
                        spawnParticles(pr.x, pr.y, pr.z, 8, 0f, 0.92f, 1f, speed = 8f, additive = true)
                    }
                    remove = true
                }
            }

            // Check crates
            if (!remove) {
                for (c in crates) {
                    if (c.intact && hypot(c.x - pr.x, c.z - pr.z) < 2.2f && pr.y < 3.4f) {
                        if (pr.kind == ProjectileKind.ROCKET || pr.kind == ProjectileKind.EMP_ORB) {
                            explode = true
                        } else {
                            smashCrate(c)
                        }
                        remove = true
                        break
                    }
                }
            }

            // Check pedestrians
            if (!remove) {
                for (p in pedestrians) {
                    if (p.state != PedState.KNOCKED && hypot(p.x - pr.x, p.z - pr.z) < 1.6f && abs(p.y - pr.y) < 2.5f) {
                        if (pr.kind == ProjectileKind.ROCKET || pr.kind == ProjectileKind.EMP_ORB) {
                            explode = true
                        } else {
                            knockPedestrian(p, pr.vx * 0.25f, pr.vz * 0.25f, 8.5f)
                            addScore(90, "PULSE KO!", 0xFF00E5FF)
                            addHeat(14f)
                            spawnShockwave(pr.x, 0.4f, pr.z, 4.8f, 0f, 0.9f, 1f)
                        }
                        remove = true
                        break
                    }
                }
            }

            // Check enemy/traffic vehicles
            if (!remove) {
                for (v in vehicles) {
                    if (v.id == player.inVehicleId || v.role == VehicleRole.RIVAL || v.destroyed) continue
                    if (hypot(v.x - pr.x, v.z - pr.z) < v.kind.halfWidth + 1.1f && abs(v.y - pr.y) < 3.0f) {
                        if (pr.kind == ProjectileKind.ROCKET || pr.kind == ProjectileKind.EMP_ORB) {
                            explode = true
                        } else {
                            v.vx += pr.vx * 0.30f; v.vz += pr.vz * 0.30f
                            spawnShockwave(pr.x, pr.y - 0.3f, pr.z, 6.2f, 0f, 0.92f, 1f)
                            spawnSparks(pr.x, pr.y, pr.z, 10)
                            onAudio(AudioEvent.IMPACT_HEAVY, 0.55f)
                            damageVehicle(v, 42f, "PULSE BLAST!")
                        }
                        remove = true
                        break
                    }
                }
            }

            if (explode) {
                val isEmp = pr.kind == ProjectileKind.EMP_ORB
                triggerExplosion(
                    pr.x, pr.y.coerceAtLeast(0.5f), pr.z,
                    radius = if (isEmp) 13.5f else 11.5f,
                    damage = if (isEmp) 135f else 120f,
                    label = if (isEmp) "EMP BLAST!" else "BOOM!",
                    colorHex = if (isEmp) 0xFFC084FC else 0xFFFF6D1F
                )
            }

            if (remove) iter.remove()
        }
    }

    private fun updatePickupsAndCrates(dt: Float) {
        for (c in crates) {
            if (!c.intact) {
                c.respawnTimer -= dt
                if (c.respawnTimer <= 0f) c.intact = true
            }
        }
        val px = player.x
        val pz = player.z
        val grabDist = if (player.inVehicleId != null) 3.4f else 2.2f
        for (pk in pickups) {
            pk.bobPhase += dt * 3.2f
            if (!pk.active) {
                pk.respawnTimer -= dt
                if (pk.respawnTimer <= 0f) pk.active = true
                continue
            }
            if (screenState != ScreenState.PLAYING) continue
            if (hypot(pk.x - px, pk.z - pz) < grabDist) {
                pk.active = false
                pk.respawnTimer = 20f
                onAudio(AudioEvent.COIN, 0.6f)
                spawnParticles(pk.x, 1.4f, pk.z, 10, 1f, 0.85f, 0.15f, speed = 7f, additive = true)
                when (pk.kind) {
                    PickupKind.CASH -> {
                        cash += 250
                        addScore(200, "+\$250", 0xFF2CE680)
                    }
                    PickupKind.NITRO -> {
                        player.nitro = 100f
                        addScore(120, "NITRO FULL!", 0xFF00E5FF)
                    }
                    PickupKind.REPAIR -> {
                        player.health = player.maxHealth
                        getPlayerVehicle()?.let { it.health = it.kind.maxHealth }
                        addScore(100, "REPAIRED!", 0xFF2CE680)
                    }
                    PickupKind.STAR -> {
                        cash += 500
                        addScore(500, "STAR BONUS +500", 0xFFFFC933)
                    }
                }
            }
        }
    }

    private fun checkRepairGarage() {
        if (garageCooldown > 0f) return
        val g = world.repairGarage
        if (hypot(player.x - g.x, player.z - g.z) < g.radius * 0.65f) {
            val hadHeat = heatLevel > 0
            val v = getPlayerVehicle()
            if (hadHeat || player.health < 95f || (v != null && v.health < v.kind.maxHealth * 0.95f)) {
                heatLevel = 0
                heatPoints = 0f
                heatDecayTimer = 0f
                player.health = player.maxHealth
                v?.health = v.kind.maxHealth
                player.nitro = 100f
                garageCooldown = 8f
                spawnShockwave(g.x, 0.35f, g.z, 11f, 0.18f, 0.95f, 0.52f)
                onAudio(AudioEvent.HEAT_CLEAR, 0.7f)
                showBanner(if (hadHeat) "HEAT CLEARED & REPAIRED!" else "FULL REPAIR + NITRO!", 0xFF2CE680)
            }
        }
    }

    private fun addHeat(amount: Float) {
        if (gameMode == GameMode.RACE) return // Keep racing clean!
        heatPoints = (heatPoints + amount).coerceAtMost(260f)
        heatDecayTimer = 14f
        val newLevel = when {
            heatPoints >= 210f -> 5
            heatPoints >= 150f -> 4
            heatPoints >= 95f -> 3
            heatPoints >= 50f -> 2
            heatPoints >= 15f -> 1
            else -> 0
        }
        if (newLevel > heatLevel) {
            heatLevel = newLevel
            onAudio(AudioEvent.HEAT_UP, 0.65f)
            showBanner("HEAT ★$heatLevel", 0xFFFF3855)
        }
    }

    private fun updateHeatSystem(dt: Float) {
        if (heatLevel == 0) return
        // Gradually spawn extra patrol cruisers for high heat
        val patrolCount = vehicles.count { it.role == VehicleRole.PATROL }
        val desiredPatrols = (1 + heatLevel).coerceAtMost(5)
        if (patrolCount < desiredPatrols) {
            patrolSpawnCooldown -= dt
            if (patrolSpawnCooldown <= 0f) {
                patrolSpawnCooldown = 7f
                val angle = rng.nextFloat() * 6.28f
                val sx = (player.x + cos(angle) * 78f).coerceIn(-124f, 124f)
                val sz = (player.z + sin(angle) * 78f).coerceIn(-124f, 124f)
                vehicles.add(
                    Vehicle(
                        id = nextVehicleId++,
                        kind = VehicleKind.PATROL,
                        role = VehicleRole.PATROL,
                        x = sx, z = sz, yaw = angle + PI.toFloat(),
                        r = 0.10f, g = 0.14f, b = 0.24f
                    )
                )
            }
        }

        // Spawn heavy armored SWAT van at Heat >= 2!
        if (heatLevel >= 2 && vehicles.count { it.role == VehicleRole.SWAT_UNIT } < 2) {
            swatSpawnCooldown -= dt
            if (swatSpawnCooldown <= 0f) {
                swatSpawnCooldown = 14f
                val angle = rng.nextFloat() * 6.28f
                val sx = (player.x + cos(angle) * 86f).coerceIn(-122f, 122f)
                val sz = (player.z + sin(angle) * 86f).coerceIn(-122f, 122f)
                vehicles.add(
                    Vehicle(
                        id = nextVehicleId++,
                        kind = VehicleKind.SWAT,
                        role = VehicleRole.SWAT_UNIT,
                        x = sx, z = sz, yaw = angle + PI.toFloat(),
                        r = 0.10f, g = 0.13f, b = 0.20f
                    )
                )
                showBanner("SWAT DISPATCHED!", 0xFFFF3855)
            }
        }

        // Spawn Police Pursuit Helicopter with spotlight at Heat >= 3!
        if (heatLevel >= 3 && vehicles.count { it.role == VehicleRole.AIR_PATROL } < 1) {
            airPatrolSpawnCooldown -= dt
            if (airPatrolSpawnCooldown <= 0f) {
                airPatrolSpawnCooldown = 12f
                vehicles.add(
                    Vehicle(
                        id = nextVehicleId++,
                        kind = VehicleKind.CHOPPER_POLICE,
                        role = VehicleRole.AIR_PATROL,
                        x = (player.x + 55f).coerceIn(-118f, 118f),
                        y = 28f,
                        z = (player.z - 55f).coerceIn(-118f, 118f),
                        yaw = 0f,
                        r = 0.10f, g = 0.15f, b = 0.28f,
                        rotorSpin = 1f
                    )
                )
                showBanner("AIR PATROL INBOUND!", 0xFF38BDF8)
            }
        }

        // Real Police Arrest / BUSTED Check!
        val closestOfficer = vehicles
            .filter { (it.role == VehicleRole.PATROL || it.role == VehicleRole.SWAT_UNIT) && !it.destroyed }
            .minOfOrNull { hypot(it.x - player.x, it.z - player.z) } ?: 999f
        val pv = getPlayerVehicle()
        val playerSafeHigh = pv?.kind?.isHeli == true && player.y > 10f
        val canBeArrested = !playerSafeHigh && (pv == null || pv.speed < 11.5f)
        val arrestRange = if (pv == null) 8.4f else 7.6f
        if (heatLevel >= 1 && closestOfficer < arrestRange && canBeArrested && player.y < 6f) {
            arrestProgress = (arrestProgress + dt * (0.38f + heatLevel * 0.05f)).coerceAtMost(1f)
            if (arrestProgress >= 1f) {
                busted = true
                cash = (cash - 150).coerceAtLeast(0)
                heatLevel = 0
                heatPoints = 0f
                arrestProgress = 0f
                input.gas = false; input.brake = false; input.nitro = false
                input.steerLeft = false; input.steerRight = false
                input.moveX = 0f; input.moveY = 0f
                finishGame(rank = 4)
                return
            }
        } else {
            arrestProgress = (arrestProgress - dt * 0.55f).coerceAtLeast(0f)
        }

        // Cool down if no patrol car is close
        if (closestOfficer > 38f) {
            heatDecayTimer -= dt
            if (heatDecayTimer <= 0f) {
                heatLevel = (heatLevel - 1).coerceAtLeast(0)
                heatPoints = (heatLevel * 40f).coerceAtLeast(0f)
                heatDecayTimer = 11f
                if (heatLevel == 0) {
                    onAudio(AudioEvent.HEAT_CLEAR, 0.65f)
                    showBanner("HEAT CLEARED!", 0xFF2CE680)
                }
            }
        }
    }

    private fun updateGameModeRules(dt: Float) {
        when (gameMode) {
            GameMode.FREE_ROAM -> {
                // Infinite open-world fun — record best score continuously
            }
            GameMode.BLITZ -> {
                modeTimer -= dt
                if (modeTimer <= 0f) {
                    modeTimer = 0f
                    finishGame(rank = 1)
                }
            }
            GameMode.RACE -> {
                raceElapsed += dt
                val cps = world.raceCheckpoints
                if (cps.isNotEmpty()) {
                    val cp = cps[activeCheckpointIdx % cps.size]
                    if (hypot(player.x - cp.x, player.z - cp.z) < cp.radius + 3.5f) {
                        activeCheckpointIdx++
                        onAudio(AudioEvent.CHECKPOINT, 0.72f)
                        addScore(250, "CHECKPOINT!", 0xFFFFC933)
                        if (activeCheckpointIdx >= cps.size) {
                            activeCheckpointIdx = 0
                            playerLap++
                            if (playerLap > totalLaps) {
                                finishGame(rank = racePosition)
                            } else {
                                showBanner("LAP $playerLap / $totalLaps", 0xFF00E5FF)
                            }
                        }
                    }
                    // Compute live race rank
                    val playerProg = (playerLap - 1) * cps.size + activeCheckpointIdx -
                        (hypot(player.x - cp.x, player.z - cp.z) * 0.001f)
                    var pos = 1
                    for (v in vehicles) {
                        if (v.role != VehicleRole.RIVAL) continue
                        val rCp = cps[v.raceCheckpointIndex % cps.size]
                        val rProg = (v.raceLap - 1) * cps.size + v.raceCheckpointIndex -
                            (hypot(v.x - rCp.x, v.z - rCp.z) * 0.001f)
                        if (rProg > playerProg) pos++
                    }
                    racePosition = pos
                }
            }
            GameMode.KINGPIN -> {
                modeTimer -= dt
                if (!crownHeldByPlayer) {
                    if (hypot(player.x - crownX, player.z - crownZ) < 6.5f) {
                        crownHeldByPlayer = true
                        onAudio(AudioEvent.CHECKPOINT, 0.72f)
                        spawnShockwave(crownX, 0.35f, crownZ, 9f, 1f, 0.84f, 0.14f)
                        showBanner("CROWN CAPTURED!", 0xFFFFC933)
                    }
                } else {
                    crownX = player.x
                    crownZ = player.z
                    crownSeconds += dt
                    score = (crownSeconds * 100f).toInt()
                    if (crownSeconds >= crownGoalSeconds) {
                        crownSeconds = crownGoalSeconds
                        finishGame(rank = 1)
                        return
                    }
                }
                if (modeTimer <= 0f) {
                    modeTimer = 0f
                    finishGame(rank = if (crownSeconds >= crownGoalSeconds * 0.5f) 1 else 2)
                }
            }
            GameMode.SWAG -> {
                modeTimer -= dt
                if (!carryingSwag) {
                    if (hypot(player.x - swagX, player.z - swagZ) < 6.5f) {
                        carryingSwag = true
                        onAudio(AudioEvent.COIN, 0.72f)
                        spawnShockwave(swagX, 0.35f, swagZ, 8f, 0.18f, 0.94f, 0.52f)
                        showBanner("GOT SWAG → DROP BASE!", 0xFF2CE680)
                    }
                } else {
                    swagX = player.x
                    swagZ = player.z
                    if (hypot(player.x - swagBaseX, player.z - swagBaseZ) < 10.5f) {
                        carryingSwag = false
                        swagDelivered++
                        cash += 500
                        score += 1000
                        onAudio(AudioEvent.CHECKPOINT, 0.8f)
                        spawnShockwave(swagBaseX, 0.35f, swagBaseZ, 12f, 0f, 0.92f, 1f)
                        if (swagDelivered >= swagGoal) {
                            finishGame(rank = 1)
                            return
                        } else {
                            swagSpawnIdx = (swagSpawnIdx + 1) % swagSpawns.size
                            swagX = swagSpawns[swagSpawnIdx].first
                            swagZ = swagSpawns[swagSpawnIdx].second
                            showBanner("SWAG $swagDelivered / $swagGoal!", 0xFF00E5FF)
                        }
                    }
                }
                if (modeTimer <= 0f) {
                    modeTimer = 0f
                    finishGame(rank = if (swagDelivered >= 3) 1 else 2)
                }
            }
            GameMode.BRAWL -> {
                modeTimer -= dt
                if (knockouts >= brawlKoGoal) {
                    finishGame(rank = 1)
                    return
                }
                if (modeTimer <= 0f) {
                    modeTimer = 0f
                    finishGame(rank = if (knockouts >= 5) 1 else 2)
                }
            }
            GameMode.CONQUEST -> {
                modeTimer -= dt
                var capturedCount = 0
                for (tz in turfZones) {
                    if (tz.captured) {
                        capturedCount++
                        score += (dt * 12f).toInt()
                        continue
                    }
                    if (hypot(player.x - tz.x, player.z - tz.z) < 11f && player.y < 10f) {
                        tz.progress = (tz.progress + dt * 0.28f).coerceAtMost(1f)
                        if (tz.progress >= 1f) {
                            tz.captured = true
                            cash += 400
                            addScore(600, "TURF ${tz.label} CAPTURED!", 0xFF00E5FF)
                            onAudio(AudioEvent.CHECKPOINT, 0.8f)
                            spawnShockwave(tz.x, 0.35f, tz.z, 14f, 0f, 0.92f, 1f)
                        }
                    } else {
                        tz.progress = (tz.progress - dt * 0.08f).coerceAtLeast(0f)
                    }
                }
                if (capturedCount == turfZones.size) {
                    finishGame(rank = 1)
                    return
                }
                if (modeTimer <= 0f) {
                    modeTimer = 0f
                    finishGame(rank = if (capturedCount >= 2) 1 else 2)
                }
            }
        }
    }

    private fun finishGame(rank: Int) {
        finished = true
        finalRank = rank
        screenState = ScreenState.RESULTS
        onAudio(if (busted) AudioEvent.BUSTED_STING else AudioEvent.VICTORY, 0.85f)
        val recordCb = onScoreRecord
        isNewRecord = recordCb?.invoke(gameMode, score, raceElapsed, cash) ?: false
    }

    private fun addScore(points: Int, label: String, colorHex: Long) {
        val gained = points * combo
        score += gained
        combo = (combo + 1).coerceAtMost(8)
        if (combo > bestCombo) bestCombo = combo
        comboTimer = comboDuration
        showBanner("$label +$gained", colorHex)
    }

    private fun showBanner(text: String, colorHex: Long) {
        eventBanner = text
        eventBannerColor = colorHex
        eventBannerTimer = 1.9f
    }

    private fun spawnNitroFlame(v: Vehicle) {
        val rearX = v.x - sin(v.yaw) * (v.kind.halfLength + 0.35f)
        val rearZ = v.z - cos(v.yaw) * (v.kind.halfLength + 0.35f)
        for (side in floatArrayOf(-0.42f, 0.42f)) {
            val ox = cos(v.yaw) * side
            val oz = -sin(v.yaw) * side
            particles.add(
                Particle(
                    x = rearX + ox,
                    y = v.y + 0.45f,
                    z = rearZ + oz,
                    vx = -sin(v.yaw) * 6f + (rng.nextFloat() - 0.5f) * 2f,
                    vy = 0.6f + rng.nextFloat() * 1.4f,
                    vz = -cos(v.yaw) * 6f + (rng.nextFloat() - 0.5f) * 2f,
                    life = 0.25f,
                    maxLife = 0.25f,
                    size = 0.45f,
                    r = if (rng.nextBoolean()) 0.05f else 1f,
                    g = if (rng.nextBoolean()) 0.88f else 0.56f,
                    b = if (rng.nextBoolean()) 1f else 0.14f,
                    additive = true
                )
            )
        }
    }

    private fun spawnDriftSmoke(v: Vehicle) {
        if (particles.size > 160) return
        val rearX = v.x - sin(v.yaw) * (v.kind.halfLength - 0.3f)
        val rearZ = v.z - cos(v.yaw) * (v.kind.halfLength - 0.3f)
        particles.add(
            Particle(
                x = rearX + (rng.nextFloat() - 0.5f) * 1.4f,
                y = v.y + 0.25f,
                z = rearZ + (rng.nextFloat() - 0.5f) * 1.4f,
                vx = (rng.nextFloat() - 0.5f) * 2.5f,
                vy = 1.4f + rng.nextFloat() * 1.6f,
                vz = (rng.nextFloat() - 0.5f) * 2.5f,
                life = 0.55f,
                maxLife = 0.55f,
                size = 0.58f,
                r = 0.86f, g = 0.88f, b = 0.92f
            )
        )
    }

    private fun spawnDust(x: Float, y: Float, z: Float, count: Int) {
        spawnParticles(x, y + 0.25f, z, count, 0.85f, 0.82f, 0.75f, speed = 5.5f, additive = false)
    }

    private fun spawnSparks(x: Float, y: Float, z: Float, count: Int) {
        spawnParticles(x, y, z, count, 1f, 0.85f, 0.2f, speed = 10f, additive = true)
    }

    private fun spawnParticles(
        x: Float, y: Float, z: Float,
        count: Int, r: Float, g: Float, b: Float,
        speed: Float, additive: Boolean
    ) {
        for (i in 0 until count) {
            if (particles.size > 200) break
            val ang = rng.nextFloat() * 6.28f
            val spd = speed * (0.4f + rng.nextFloat() * 0.8f)
            particles.add(
                Particle(
                    x = x, y = y, z = z,
                    vx = cos(ang) * spd,
                    vy = 2.5f + rng.nextFloat() * speed * 0.55f,
                    vz = sin(ang) * spd,
                    life = 0.45f + rng.nextFloat() * 0.35f,
                    maxLife = 0.8f,
                    size = 0.32f + rng.nextFloat() * 0.28f,
                    r = r, g = g, b = b,
                    additive = additive
                )
            )
        }
    }

    private fun spawnShockwave(x: Float, y: Float, z: Float, maxR: Float, r: Float, g: Float, b: Float) {
        shockwaves.add(Shockwave(x, y, z, radius = 0.8f, maxRadius = maxR, life = 0.42f, maxLife = 0.42f, r = r, g = g, b = b))
    }

    private fun updateParticles(dt: Float) {
        val iter = particles.iterator()
        while (iter.hasNext()) {
            val pt = iter.next()
            pt.life -= dt
            if (pt.life <= 0f) { iter.remove(); continue }
            pt.x += pt.vx * dt
            pt.y += pt.vy * dt
            pt.z += pt.vz * dt
            pt.vy -= (if (pt.additive) 4f else 12f) * dt
            if (pt.y < 0.1f) { pt.y = 0.1f; pt.vy = 0f }
        }
    }

    private fun updateShockwaves(dt: Float) {
        val iter = shockwaves.iterator()
        while (iter.hasNext()) {
            val sw = iter.next()
            sw.life -= dt
            if (sw.life <= 0f) { iter.remove(); continue }
            val t = 1f - (sw.life / sw.maxLife)
            sw.radius = 0.8f + (sw.maxRadius - 0.8f) * t
        }
    }

    private fun updateSkidMarks(dt: Float) {
        val iter = skidMarks.iterator()
        while (iter.hasNext()) {
            val sm = iter.next()
            sm.life -= dt
            if (sm.life <= 0f) iter.remove()
        }
    }

    private fun updateMenuCamera() {
        val angle = worldTime * 0.16f
        val radius = 78f
        camX = sin(angle) * radius
        camZ = cos(angle) * radius - 10f
        camY = 26f + sin(angle * 1.4f) * 6f
        camLookX = 0f
        camLookY = 7f
        camLookZ = 0f
        camFov = 56f
    }

    private fun updateCamera(dt: Float) {
        val v = getPlayerVehicle()
        val yaw = (v?.yaw ?: player.yaw) + input.cameraYawOffset
        val speedNorm = ((v?.speed ?: 0f) / 48f).coerceIn(0f, 1f)
        val (dist, height, lookAhead, targetFov) = when {
            v != null && v.kind.isHeli -> Quad(18.5f + speedNorm * 6f, 9.5f + speedNorm * 2.5f, 8.5f + speedNorm * 5f, 62f + speedNorm * 10f)
            v != null && v.kind == VehicleKind.RC_CAR -> Quad(6.4f + speedNorm * 2f, 3.2f, 3.2f, 60f + speedNorm * 10f)
            cameraMode == CameraMode.ACTION -> {
                if (v != null) Quad(19f + speedNorm * 6f, 22f + speedNorm * 4f, 6f, 54f)
                else Quad(15f, 17f, 2f, 52f)
            }
            v != null -> Quad(10.5f + speedNorm * 4.5f, 5.2f + speedNorm * 1.5f, 6.5f + speedNorm * 5f, 58f + speedNorm * 14f + (if (v.nitroActive) 8f else 0f))
            else -> Quad(8.2f, 4.4f, 2.2f, 56f)
        }

        val desiredX = player.x - sin(yaw) * dist
        val desiredZ = player.z - cos(yaw) * dist
        val desiredY = player.y + height
        val desiredLookX = player.x + sin(yaw) * lookAhead
        val desiredLookZ = player.z + cos(yaw) * lookAhead
        val desiredLookY = player.y + (if (v != null) 1.5f else 1.6f)

        val lerp = (dt * 7.5f).coerceAtMost(1f)
        camX += (desiredX - camX) * lerp
        camY += (desiredY - camY) * lerp
        camZ += (desiredZ - camZ) * lerp
        camLookX += (desiredLookX - camLookX) * lerp
        camLookY += (desiredLookY - camLookY) * lerp
        camLookZ += (desiredLookZ - camLookZ) * lerp
        camFov += (targetFov - camFov) * (dt * 5.5f).coerceAtMost(1f)

        if (screenShake > 0.01f) {
            camX += (rng.nextFloat() - 0.5f) * screenShake * 1.2f
            camY += (rng.nextFloat() - 0.5f) * screenShake * 0.9f
        }
    }

    fun buildHudSnapshot(): HudSnapshot = synchronized(stateLock) {
        val v = getPlayerVehicle()
        val nearby = if (v == null) findNearestEnterableVehicle() else null
        val blips = ArrayList<RadarBlip>(48)

        blips.add(RadarBlip(world.repairGarage.x, world.repairGarage.z, RadarBlipKind.GARAGE))
        if (gameMode == GameMode.RACE && world.raceCheckpoints.isNotEmpty()) {
            val cp = world.raceCheckpoints[activeCheckpointIdx % world.raceCheckpoints.size]
            blips.add(RadarBlip(cp.x, cp.z, RadarBlipKind.CHECKPOINT))
        }
        if (gameMode == GameMode.KINGPIN && !crownHeldByPlayer) {
            blips.add(RadarBlip(crownX, crownZ, RadarBlipKind.CROWN))
        }
        if (gameMode == GameMode.SWAG) {
            if (!carryingSwag) blips.add(RadarBlip(swagX, swagZ, RadarBlipKind.SWAG_BAG))
            blips.add(RadarBlip(swagBaseX, swagBaseZ, RadarBlipKind.SWAG_BASE))
        }
        if (gameMode == GameMode.CONQUEST) {
            for (tz in turfZones) {
                if (!tz.captured) blips.add(RadarBlip(tz.x, tz.z, RadarBlipKind.TURF_ZONE))
            }
        }
        for (other in vehicles) {
            if (other.id == player.inVehicleId || other.destroyed) continue
            val kind = when {
                other.kind.isHeli -> RadarBlipKind.CHOPPER
                other.role == VehicleRole.PATROL || other.role == VehicleRole.SWAT_UNIT -> RadarBlipKind.PATROL
                other.role == VehicleRole.RIVAL -> RadarBlipKind.RIVAL
                other.role == VehicleRole.BRAWL_BOT -> RadarBlipKind.BRAWL_TARGET
                else -> RadarBlipKind.CAR
            }
            blips.add(RadarBlip(other.x, other.z, kind))
        }
        for (p in pedestrians) {
            if (hypot(p.x - player.x, p.z - player.z) < 62f) {
                blips.add(RadarBlip(p.x, p.z, RadarBlipKind.PED))
            }
        }
        for (pk in pickups) {
            if (pk.active && hypot(pk.x - player.x, pk.z - player.z) < 75f) {
                blips.add(RadarBlip(pk.x, pk.z, RadarBlipKind.PICKUP))
            }
        }

        val (objBadge, objColor) = when (gameMode) {
            GameMode.RACE -> "#$racePosition  L$playerLap/$totalLaps" to 0xFFFFC933L
            GameMode.KINGPIN -> "${crownSeconds.toInt()}/${crownGoalSeconds.toInt()}s ♛" to if (crownHeldByPlayer) 0xFFFFC933L else 0xFFFF9B54L
            GameMode.SWAG -> (if (carryingSwag) "RETURN! " else "") + "SWAG $swagDelivered/$swagGoal" to if (carryingSwag) 0xFF00E5FFL else 0xFF2CE680L
            GameMode.BRAWL -> "KO $knockouts/$brawlKoGoal" to 0xFFFF2E93L
            GameMode.CONQUEST -> "TURFS ${turfZones.count { it.captured }}/${turfZones.size}" to 0xFF00E5FFL
            else -> null to 0xFFFFC933L
        }

        HudSnapshot(
            mode = gameMode,
            timeOfDay = timeOfDay,
            cameraMode = cameraMode,
            score = score,
            cash = cash,
            combo = combo,
            comboProgress = (comboTimer / comboDuration).coerceIn(0f, 1f),
            heatLevel = heatLevel,
            heatCooldownProgress = if (heatLevel > 0) (heatDecayTimer / 14f).coerceIn(0f, 1f) else 0f,
            healthRatio = (player.health / player.maxHealth).coerceIn(0f, 1f),
            nitroRatio = (player.nitro / 100f).coerceIn(0f, 1f),
            speedKmh = ((v?.speed ?: 0f) * 3.8f).toInt(),
            inVehicle = v != null,
            inHelicopter = v?.kind?.isHeli == true,
            isRcCar = v?.kind == VehicleKind.RC_CAR,
            isHeavyArmed = v?.kind == VehicleKind.TANK || v?.kind == VehicleKind.CHOPPER_GUNSHIP,
            altitudeMeters = ((v?.y ?: player.y) * 1.4f).toInt().coerceAtLeast(0),
            weaponName = when {
                v?.kind == VehicleKind.TANK -> "CANNON"
                v?.kind == VehicleKind.CHOPPER_GUNSHIP -> "ROCKETS"
                else -> selectedWeapon.shortName
            },
            weaponAccentHex = when {
                v?.kind == VehicleKind.TANK || v?.kind == VehicleKind.CHOPPER_GUNSHIP -> 0xFFFF6D1F
                else -> selectedWeapon.accentHex
            },
            vehicleName = v?.kind?.displayName ?: "",
            nearbyVehicleName = nearby?.kind?.displayName,
            playerX = player.x,
            playerZ = player.z,
            playerYaw = player.yaw,
            modeTimerSeconds = modeTimer,
            raceLap = playerLap.coerceAtMost(totalLaps),
            raceTotalLaps = totalLaps,
            raceCheckpoint = (activeCheckpointIdx + 1).coerceAtMost(world.raceCheckpoints.size),
            raceTotalCheckpoints = world.raceCheckpoints.size,
            racePosition = racePosition,
            objectiveBadge = objBadge,
            objectiveAccentHex = objColor,
            eventBanner = eventBanner,
            eventBannerColor = eventBannerColor,
            blips = blips,
            finished = finished,
            busted = busted,
            arrestProgress = arrestProgress,
            finalRank = finalRank,
            finalTimeSeconds = raceElapsed,
            isNewRecord = isNewRecord,
            stuntsDone = stuntsDone,
            cratesSmashed = cratesSmashed,
            knockouts = knockouts,
            bestCombo = bestCombo
        )
    }

    private fun wrapAngle(a: Float): Float {
        var r = a
        while (r > PI) r -= (2 * PI).toFloat()
        while (r < -PI) r += (2 * PI).toFloat()
        return r
    }

    private data class Quad(val a: Float, val b: Float, val c: Float, val d: Float)
}
