package com.example.game

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

object CityConfig {
    val ROAD_CENTERS = floatArrayOf(-120f, -60f, 0f, 60f, 120f)
    const val ROAD_WIDTH = 16f
    const val ROAD_HALF = ROAD_WIDTH / 2f
    const val SIDEWALK_WIDTH = 4f
    const val BLOCK_INSET = ROAD_HALF + SIDEWALK_WIDTH // 12f from road center
    const val WORLD_LIMIT = 136f
    const val OCEAN_START_Z = 140f
    const val OCEAN_START_X = 140f
    const val GROUND_Y = 0f
    const val ROAD_Y = 0.06f
    const val STRIPE_Y = 0.09f
    const val SIDEWALK_Y = 0.20f
    const val WATER_Y = -1.6f
}

class CityWorld(
    val buildings: List<Building>,
    val sidewalks: List<SidewalkBox>,
    val ramps: List<Ramp>,
    val trees: List<TreeProp>,
    val lamps: List<LampProp>,
    val repairGarage: RepairGarage,
    val raceCheckpoints: List<Checkpoint>,
    val spawnCrates: List<Crate>,
    val spawnPickups: List<Pickup>,
    val initialVehicles: List<Vehicle>,
    val initialPedestrians: List<Pedestrian>
) {
    fun isOnRoad(x: Float, z: Float): Boolean {
        for (rc in CityConfig.ROAD_CENTERS) {
            if (abs(x - rc) <= CityConfig.ROAD_HALF && z in -132f..132f) return true
            if (abs(z - rc) <= CityConfig.ROAD_HALF && x in -132f..132f) return true
        }
        return false
    }

    fun isOnSidewalk(x: Float, z: Float): Boolean {
        if (isOnRoad(x, z)) return false
        for (rc in CityConfig.ROAD_CENTERS) {
            if (abs(x - rc) <= CityConfig.BLOCK_INSET && z in -134f..134f) return true
            if (abs(z - rc) <= CityConfig.BLOCK_INSET && x in -134f..134f) return true
        }
        return false
    }

    /** Returns ground height at (x, z), smoothly elevated on stunt ramps AND solid building rooftops! */
    fun getGroundHeightAt(x: Float, z: Float, currentY: Float = 0f): Float {
        var h = when {
            isOnRoad(x, z) -> CityConfig.ROAD_Y
            isOnSidewalk(x, z) -> CityConfig.SIDEWALK_Y
            else -> CityConfig.GROUND_Y
        }

        // Solid rooftop landing surface on every building!
        for (b in buildings) {
            val hw = b.width * 0.5f + 0.35f
            val hd = b.depth * 0.5f + 0.35f
            if (abs(x - b.x) <= hw && abs(z - b.z) <= hd) {
                val roofY = b.height + CityConfig.SIDEWALK_Y + 0.70f
                if (currentY >= roofY - 2.2f && roofY > h) {
                    h = roofY
                }
            }
        }

        // Ramp elevation check
        for (ramp in ramps) {
            val dx = x - ramp.x
            val dz = z - ramp.z
            val cosY = cos(-ramp.yaw)
            val sinY = sin(-ramp.yaw)
            // Transform into ramp local space (localZ climbs from -length/2 to +length/2)
            val localX = dx * cosY + dz * sinY
            val localZ = -dx * sinY + dz * cosY
            val hw = ramp.width * 0.5f + 0.3f
            val hl = ramp.length * 0.5f
            if (abs(localX) <= hw && localZ >= -hl && localZ <= hl) {
                val t = ((localZ + hl) / ramp.length).coerceIn(0f, 1f)
                val rampY = CityConfig.ROAD_Y + t * ramp.height
                if (rampY > h && currentY >= rampY - 1.8f) {
                    h = rampY
                }
            }
        }
        return h
    }

    /** If on a ramp moving forward, returns ramp slope upward launch speed multiplier. */
    fun getRampAt(x: Float, z: Float): Ramp? {
        for (ramp in ramps) {
            val dx = x - ramp.x
            val dz = z - ramp.z
            val cosY = cos(-ramp.yaw)
            val sinY = sin(-ramp.yaw)
            val localX = dx * cosY + dz * sinY
            val localZ = -dx * sinY + dz * cosY
            if (abs(localX) <= ramp.width * 0.52f && abs(localZ) <= ramp.length * 0.52f) {
                return ramp
            }
        }
        return null
    }

    /** Push circle (x, z, radius) out of buildings below currentY and world boundaries. */
    fun resolveCollisions(pos: FloatArray, radius: Float, currentY: Float = 0f): FloatArray? {
        var hitNx = 0f
        var hitNz = 0f
        var hit = false

        // World boundary seawall / guardrail
        val limit = CityConfig.WORLD_LIMIT - radius
        if (pos[0] < -limit) {
            pos[0] = -limit; hitNx = 1f; hit = true
        } else if (pos[0] > limit) {
            pos[0] = limit; hitNx = -1f; hit = true
        }
        if (pos[1] < -limit) {
            pos[1] = -limit; hitNz = 1f; hit = true
        } else if (pos[1] > limit) {
            pos[1] = limit; hitNz = -1f; hit = true
        }

        // Building AABB vs circle (skip buildings when above their roof lip so helicopters can land & players can walk on roofs!)
        for (b in buildings) {
            val roofY = b.height + CityConfig.SIDEWALK_Y + 0.70f
            if (currentY >= roofY - 1.8f) continue
            val hw = b.width * 0.5f
            val hd = b.depth * 0.5f
            val closestX = pos[0].coerceIn(b.x - hw, b.x + hw)
            val closestZ = pos[1].coerceIn(b.z - hd, b.z + hd)
            val dx = pos[0] - closestX
            val dz = pos[1] - closestZ
            val distSq = dx * dx + dz * dz
            if (distSq < radius * radius) {
                if (distSq > 0.0001f) {
                    val dist = kotlin.math.sqrt(distSq)
                    val nx = dx / dist
                    val nz = dz / dist
                    val push = radius - dist
                    pos[0] += nx * push
                    pos[1] += nz * push
                    hitNx += nx
                    hitNz += nz
                } else {
                    // Inside box fallback: push out nearest edge
                    val left = abs(pos[0] - (b.x - hw))
                    val right = abs((b.x + hw) - pos[0])
                    val top = abs(pos[1] - (b.z - hd))
                    val bot = abs((b.z + hd) - pos[1])
                    val minE = minOf(left, right, top, bot)
                    when (minE) {
                        left -> { pos[0] = b.x - hw - radius; hitNx = -1f }
                        right -> { pos[0] = b.x + hw + radius; hitNx = 1f }
                        top -> { pos[1] = b.z - hd - radius; hitNz = -1f }
                        else -> { pos[1] = b.z + hd + radius; hitNz = 1f }
                    }
                }
                hit = true
            }
        }

        if (!hit) return null
        val len = kotlin.math.sqrt(hitNx * hitNx + hitNz * hitNz)
        return if (len > 0.001f) floatArrayOf(hitNx / len, hitNz / len) else floatArrayOf(0f, 0f)
    }
}

object CityGenerator {

    fun build(paintOption: PaintColorOption): CityWorld {
        val rng = Random(202607)
        val buildings = mutableListOf<Building>()
        val sidewalks = mutableListOf<SidewalkBox>()
        val trees = mutableListOf<TreeProp>()
        val lamps = mutableListOf<LampProp>()
        val crates = mutableListOf<Crate>()
        val pickups = mutableListOf<Pickup>()

        var nextId = 1

        // 4x4 city blocks inside ROAD_CENTERS (-120,-60,0,60,120)
        val blockCenters = floatArrayOf(-90f, -30f, 30f, 90f)
        val repairGarage = RepairGarage(x = -30f, z = 30f, radius = 11f)

        val towerPalettes = listOf(
            floatArrayOf(0.24f, 0.30f, 0.42f, 0.00f, 0.90f, 1.00f),
            floatArrayOf(0.28f, 0.25f, 0.38f, 1.00f, 0.28f, 0.65f),
            floatArrayOf(0.32f, 0.34f, 0.40f, 1.00f, 0.62f, 0.16f),
            floatArrayOf(0.20f, 0.33f, 0.40f, 0.22f, 0.94f, 0.66f),
            floatArrayOf(0.45f, 0.36f, 0.32f, 1.00f, 0.78f, 0.25f),
            floatArrayOf(0.36f, 0.42f, 0.50f, 0.35f, 0.75f, 1.00f)
        )

        val blockSpan = 60f - CityConfig.ROAD_WIDTH // 44f including sidewalk ring

        for (bi in blockCenters.indices) {
            for (bj in blockCenters.indices) {
                val cx = blockCenters[bi]
                val cz = blockCenters[bj]

                // Add block sidewalk pad
                sidewalks.add(SidewalkBox(cx, cz, blockSpan, blockSpan))

                // Corner streetlamps around each block
                val lampOff = 19.6f
                lamps.add(LampProp(cx - lampOff, cz - lampOff, 0.78f))
                lamps.add(LampProp(cx + lampOff, cz - lampOff, -0.78f))
                lamps.add(LampProp(cx - lampOff, cz + lampOff, 2.35f))
                lamps.add(LampProp(cx + lampOff, cz + lampOff, -2.35f))

                // Special blocks
                when {
                    // Central sunny plaza / park at (-30, -30)
                    bi == 1 && bj == 1 -> {
                        // Fountain base in center
                        buildings.add(
                            Building(
                                id = nextId++,
                                x = cx, z = cz,
                                width = 8f, depth = 8f, height = 1.6f,
                                style = BuildingStyle.PLAZA,
                                r = 0.75f, g = 0.80f, b = 0.86f,
                                accentR = 0.05f, accentG = 0.82f, accentB = 0.98f,
                                neonBand = true
                            )
                        )
                        // Lush oak & palm trees around the park
                        val offs = listOf(-12f to -12f, 12f to -12f, -12f to 12f, 12f to 12f, 0f to -13f, 0f to 13f)
                        offs.forEachIndexed { idx, (ox, oz) ->
                            trees.add(
                                TreeProp(
                                    cx + ox, cz + oz,
                                    scale = 1.0f + (idx % 2) * 0.25f,
                                    style = if (idx % 2 == 0) TreeStyle.OAK else TreeStyle.PALM
                                )
                            )
                        }
                    }

                    // Cool-Down Repair Garage block at (-30, 30)
                    bi == 1 && bj == 2 -> {
                        // Back garage structure leaving wide front drive-through green bay
                        buildings.add(
                            Building(
                                id = nextId++,
                                x = cx, z = cz - 10f,
                                width = 24f, depth = 10f, height = 9.5f,
                                style = BuildingStyle.GARAGE,
                                r = 0.20f, g = 0.28f, b = 0.36f,
                                accentR = 0.16f, accentG = 0.92f, accentB = 0.48f,
                                neonBand = true
                            )
                        )
                        trees.add(TreeProp(cx - 14f, cz + 12f, 1.0f, TreeStyle.PALM))
                        trees.add(TreeProp(cx + 14f, cz + 12f, 1.0f, TreeStyle.PALM))
                    }

                    // Downtown Skyscraper cluster (north/central)
                    bj <= 1 && (bi == 2 || bi == 0) -> {
                        val pal = towerPalettes[rng.nextInt(towerPalettes.size)]
                        val hMain = 28f + rng.nextFloat() * 24f
                        buildings.add(
                            Building(
                                id = nextId++,
                                x = cx - 6f, z = cz - 4f,
                                width = 18f, depth = 18f, height = hMain,
                                style = BuildingStyle.SKYSCRAPER,
                                r = pal[0], g = pal[1], b = pal[2],
                                accentR = pal[3], accentG = pal[4], accentB = pal[5],
                                neonBand = true
                            )
                        )
                        val pal2 = towerPalettes[rng.nextInt(towerPalettes.size)]
                        buildings.add(
                            Building(
                                id = nextId++,
                                x = cx + 9f, z = cz + 8f,
                                width = 12f, depth = 12f, height = 14f + rng.nextFloat() * 14f,
                                style = BuildingStyle.MIDRISE,
                                r = pal2[0], g = pal2[1], b = pal2[2],
                                accentR = pal2[3], accentG = pal2[4], accentB = pal2[5],
                                neonBand = true
                            )
                        )
                        trees.add(TreeProp(cx + 12f, cz - 12f, 1.05f, TreeStyle.PALM))
                    }

                    // Open waterfront promenade block on SE corner with tall palm trees & pavilion
                    bi == 3 && bj == 3 -> {
                        buildings.add(
                            Building(
                                id = nextId++,
                                x = cx - 6f, z = cz - 6f,
                                width = 16f, depth = 16f, height = 12f,
                                style = BuildingStyle.RESIDENTIAL,
                                r = 0.88f, g = 0.68f, b = 0.56f,
                                accentR = 0.0f, accentG = 0.85f, accentB = 0.92f,
                                neonBand = false
                            )
                        )
                        trees.add(TreeProp(cx + 11f, cz + 11f, 1.25f, TreeStyle.PALM))
                        trees.add(TreeProp(cx + 12f, cz - 8f, 1.15f, TreeStyle.PALM))
                        trees.add(TreeProp(cx - 10f, cz + 12f, 1.15f, TreeStyle.PALM))
                    }

                    // Mixed vibrant mid-rise city blocks
                    else -> {
                        val subLayout = (bi * 3 + bj) % 3
                        if (subLayout == 0) {
                            val pal = towerPalettes[rng.nextInt(towerPalettes.size)]
                            buildings.add(
                                Building(
                                    id = nextId++,
                                    x = cx, z = cz,
                                    width = 24f, depth = 22f, height = 18f + rng.nextFloat() * 18f,
                                    style = if (rng.nextBoolean()) BuildingStyle.SKYSCRAPER else BuildingStyle.MIDRISE,
                                    r = pal[0], g = pal[1], b = pal[2],
                                    accentR = pal[3], accentG = pal[4], accentB = pal[5],
                                    neonBand = true
                                )
                            )
                        } else if (subLayout == 1) {
                            val pal1 = towerPalettes[rng.nextInt(towerPalettes.size)]
                            val pal2 = towerPalettes[rng.nextInt(towerPalettes.size)]
                            buildings.add(
                                Building(
                                    id = nextId++,
                                    x = cx - 7.5f, z = cz,
                                    width = 12f, depth = 24f, height = 13f + rng.nextFloat() * 14f,
                                    style = BuildingStyle.MIDRISE,
                                    r = pal1[0], g = pal1[1], b = pal1[2],
                                    accentR = pal1[3], accentG = pal1[4], accentB = pal1[5],
                                    neonBand = true
                                )
                            )
                            buildings.add(
                                Building(
                                    id = nextId++,
                                    x = cx + 8.5f, z = cz - 3f,
                                    width = 11f, depth = 16f, height = 10f + rng.nextFloat() * 10f,
                                    style = BuildingStyle.RESIDENTIAL,
                                    r = pal2[0], g = pal2[1], b = pal2[2],
                                    accentR = pal2[3], accentG = pal2[4], accentB = pal2[5],
                                    neonBand = false
                                )
                            )
                            trees.add(TreeProp(cx + 9f, cz + 11f, 0.95f, TreeStyle.OAK))
                        } else {
                            val pal1 = towerPalettes[rng.nextInt(towerPalettes.size)]
                            val pal2 = towerPalettes[rng.nextInt(towerPalettes.size)]
                            buildings.add(
                                Building(
                                    id = nextId++,
                                    x = cx, z = cz - 7f,
                                    width = 24f, depth = 12f, height = 16f + rng.nextFloat() * 15f,
                                    style = BuildingStyle.SKYSCRAPER,
                                    r = pal1[0], g = pal1[1], b = pal1[2],
                                    accentR = pal1[3], accentG = pal1[4], accentB = pal1[5],
                                    neonBand = true
                                )
                            )
                            buildings.add(
                                Building(
                                    id = nextId++,
                                    x = cx - 4f, z = cz + 8f,
                                    width = 16f, depth = 10f, height = 9f + rng.nextFloat() * 9f,
                                    style = BuildingStyle.MIDRISE,
                                    r = pal2[0], g = pal2[1], b = pal2[2],
                                    accentR = pal2[3], accentG = pal2[4], accentB = pal2[5],
                                    neonBand = true
                                )
                            )
                            trees.add(TreeProp(cx + 10f, cz + 9f, 1.1f, TreeStyle.PALM))
                        }
                    }
                }
            }
        }

        // Palm trees lining the coastal waterfront boardwalk!
        for (px in -126..126 step 24) {
            trees.add(TreeProp(px.toFloat(), 134f, 1.15f + (abs(px) % 3) * 0.1f, TreeStyle.PALM))
        }
        for (pz in -126..126 step 24) {
            trees.add(TreeProp(134f, pz.toFloat(), 1.15f + (abs(pz) % 3) * 0.1f, TreeStyle.PALM))
        }

        // Stunt Ramps placed on wide avenues for awesome airtime!
        val ramps = listOf(
            Ramp(x = 0f, z = -30f, width = 7f, length = 11f, height = 3.2f, yaw = kotlin.math.PI.toFloat()),
            Ramp(x = 60f, z = 30f, width = 7f, length = 11f, height = 3.4f, yaw = 0f),
            Ramp(x = -60f, z = 30f, width = 7f, length = 11f, height = 3.2f, yaw = kotlin.math.PI.toFloat()),
            Ramp(x = -30f, z = 120f, width = 7f, length = 11f, height = 3.6f, yaw = (kotlin.math.PI / 2.0).toFloat()),
            Ramp(x = 30f, z = -120f, width = 7f, length = 11f, height = 3.4f, yaw = -(kotlin.math.PI / 2.0).toFloat()),
            Ramp(x = 120f, z = -30f, width = 7f, length = 11f, height = 3.5f, yaw = 0f)
        )

        // Race Circuit Checkpoints (fast coastal outer-mid loop around the skyline!)
        val raceCheckpoints = listOf(
            Checkpoint(0f, -60f, 11f),
            Checkpoint(60f, -60f, 11f),
            Checkpoint(120f, -60f, 11f),
            Checkpoint(120f, 0f, 11f),
            Checkpoint(120f, 60f, 11f),
            Checkpoint(120f, 120f, 11f),
            Checkpoint(60f, 120f, 11f),
            Checkpoint(0f, 120f, 11f),
            Checkpoint(-60f, 120f, 11f),
            Checkpoint(-60f, 60f, 11f),
            Checkpoint(-60f, 0f, 11f),
            Checkpoint(-60f, -60f, 11f)
        )

        // Smashable hazard & arcade crates placed near corners and ramp landings
        var crateId = 1
        val crateCoords = listOf(
            0f to -14f, 2f to -14f, 0f to -46f,
            60f to 16f, 60f to 44f, 58f to 44f,
            -60f to 16f, -60f to 44f,
            15f to 0f, 17f to 0f, -15f to 0f,
            30f to 60f, -30f to -60f, 90f to 0f,
            120f to -16f, 0f to 90f, 90f to 120f, -90f to 60f
        )
        for ((cx, cz) in crateCoords) {
            crates.add(Crate(crateId++, cx, cz, intact = true, isHazard = crateId % 3 == 0))
        }

        // Collectible glowing pickups around the city
        var pickupId = 1
        val pickupCoords = listOf(
            Triple(0f, 6f, PickupKind.CASH),
            Triple(0f, -30f, PickupKind.STAR), // above central ramp!
            Triple(60f, 30f, PickupKind.NITRO),
            Triple(-60f, -30f, PickupKind.CASH),
            Triple(-30f, 30f, PickupKind.REPAIR),
            Triple(60f, -60f, PickupKind.CASH),
            Triple(120f, 0f, PickupKind.NITRO),
            Triple(120f, 120f, PickupKind.STAR),
            Triple(0f, 120f, PickupKind.CASH),
            Triple(-120f, 60f, PickupKind.NITRO),
            Triple(-120f, -60f, PickupKind.CASH),
            Triple(30f, -120f, PickupKind.STAR),
            Triple(-60f, 90f, PickupKind.CASH),
            Triple(90f, 60f, PickupKind.REPAIR)
        )
        for ((px, pz, kind) in pickupCoords) {
            pickups.add(Pickup(pickupId++, kind, px, pz, bobPhase = pickupId * 0.7f))
        }

        // Driveable Vehicles!
        val vehicles = mutableListOf<Vehicle>()
        var vid = 1

        // Player's hero Sports Coupe parked right in front of player spawn!
        vehicles.add(
            Vehicle(
                id = vid++,
                kind = VehicleKind.SPORTS,
                role = VehicleRole.PLAYER_RIDE,
                x = 4f, z = 14f, yaw = kotlin.math.PI.toFloat(),
                r = paintOption.r, g = paintOption.g, b = paintOption.b
            )
        )

        // Fun parked vehicles nearby so player can test switching/hijacking immediately!
        vehicles.add(
            Vehicle(id = vid++, kind = VehicleKind.MUSCLE, role = VehicleRole.PARKED, x = -4f, z = 34f, yaw = 0f, r = 0.96f, g = 0.74f, b = 0.12f)
        )
        vehicles.add(
            Vehicle(id = vid++, kind = VehicleKind.CYCLE, role = VehicleRole.PARKED, x = 14f, z = 2f, yaw = -1.57f, r = 0.05f, g = 0.88f, b = 0.98f)
        )
        vehicles.add(
            Vehicle(id = vid++, kind = VehicleKind.BUGGY, role = VehicleRole.PARKED, x = -34f, z = 18f, yaw = 0.35f, r = 0.18f, g = 0.92f, b = 0.45f)
        )
        vehicles.add(
            Vehicle(id = vid++, kind = VehicleKind.VAN, role = VehicleRole.PARKED, x = 64f, z = 6f, yaw = 0f, r = 0.90f, g = 0.92f, b = 0.96f)
        )

        // Active AI Traffic cars cruising along city boulevards
        val trafficColors = listOf(
            Triple(0.24f, 0.56f, 0.96f),
            Triple(0.95f, 0.85f, 0.20f),
            Triple(0.88f, 0.90f, 0.94f),
            Triple(0.20f, 0.78f, 0.58f),
            Triple(0.92f, 0.32f, 0.48f),
            Triple(0.66f, 0.36f, 0.95f),
            Triple(1.00f, 0.52f, 0.16f)
        )
        val trafficKinds = listOf(VehicleKind.SPORTS, VehicleKind.MUSCLE, VehicleKind.VAN, VehicleKind.BUGGY)
        for (i in 0 until 10) {
            val axisX = i % 2 == 0
            val rc = CityConfig.ROAD_CENTERS[i % CityConfig.ROAD_CENTERS.size]
            val dir = if (i % 4 < 2) 1 else -1
            val laneOffset = if (dir > 0) 4.0f else -4.0f
            val along = -90f + (i * 23f) % 180f
            val x = if (axisX) along else rc + laneOffset
            val z = if (axisX) rc + laneOffset else along
            val yaw = if (axisX) {
                if (dir > 0) (kotlin.math.PI / 2.0).toFloat() else -(kotlin.math.PI / 2.0).toFloat()
            } else {
                if (dir > 0) 0f else kotlin.math.PI.toFloat()
            }
            val tc = trafficColors[i % trafficColors.size]
            vehicles.add(
                Vehicle(
                    id = vid++,
                    kind = trafficKinds[i % trafficKinds.size],
                    role = VehicleRole.TRAFFIC,
                    x = x, z = z, yaw = yaw,
                    r = tc.first, g = tc.second, b = tc.third,
                    aiAxisX = axisX, aiDir = dir
                )
            )
        }

        // Patrol Cruisers (2 patrolling initially, chase player when Heat >= 1!)
        vehicles.add(
            Vehicle(
                id = vid++, kind = VehicleKind.PATROL, role = VehicleRole.PATROL,
                x = -60f, z = -12f, yaw = 0f,
                r = 0.10f, g = 0.14f, b = 0.24f,
                aiAxisX = false, aiDir = 1
            )
        )
        vehicles.add(
            Vehicle(
                id = vid++, kind = VehicleKind.PATROL, role = VehicleRole.PATROL,
                x = 60f, z = -60f, yaw = -1.57f,
                r = 0.10f, g = 0.14f, b = 0.24f,
                aiAxisX = true, aiDir = -1
            )
        )

        // Articulated 3D Pedestrians walking along every sidewalk!
        val pedestrians = mutableListOf<Pedestrian>()
        val shirtPalette = listOf(
            Triple(0.95f, 0.28f, 0.36f),
            Triple(0.18f, 0.72f, 0.98f),
            Triple(0.98f, 0.78f, 0.18f),
            Triple(0.24f, 0.88f, 0.56f),
            Triple(0.76f, 0.38f, 0.98f),
            Triple(0.98f, 0.52f, 0.18f),
            Triple(0.94f, 0.96f, 1.00f),
            Triple(0.14f, 0.22f, 0.36f)
        )
        val pantsPalette = listOf(
            Triple(0.16f, 0.24f, 0.42f),
            Triple(0.22f, 0.22f, 0.26f),
            Triple(0.56f, 0.46f, 0.34f),
            Triple(0.28f, 0.36f, 0.28f)
        )
        val skinPalette = listOf(
            Triple(0.94f, 0.78f, 0.64f),
            Triple(0.84f, 0.64f, 0.48f),
            Triple(0.62f, 0.42f, 0.30f),
            Triple(0.45f, 0.29f, 0.20f)
        )
        val hairPalette = listOf(
            Triple(0.10f, 0.08f, 0.07f),
            Triple(0.32f, 0.20f, 0.12f),
            Triple(0.78f, 0.62f, 0.26f),
            Triple(0.55f, 0.22f, 0.14f)
        )

        var pedId = 1
        for (i in 0 until 36) {
            val axisX = i % 2 == 0
            val rc = CityConfig.ROAD_CENTERS[i % CityConfig.ROAD_CENTERS.size]
            val side = if (i % 4 < 2) CityConfig.ROAD_HALF + 2.0f else -(CityConfig.ROAD_HALF + 2.0f)
            val along = -110f + ((i * 37f) % 220f)
            val x = if (axisX) along else rc + side
            val z = if (axisX) rc + side else along
            val sp = shirtPalette[i % shirtPalette.size]
            val pp = pantsPalette[i % pantsPalette.size]
            val sk = skinPalette[i % skinPalette.size]
            val hr = hairPalette[i % hairPalette.size]
            val dir = if (i % 3 == 0) -1f else 1f
            pedestrians.add(
                Pedestrian(
                    id = pedId++,
                    x = x, z = z,
                    yaw = if (axisX) {
                        if (dir > 0) 1.57f else -1.57f
                    } else {
                        if (dir > 0) 0f else 3.14f
                    },
                    speed = 2.2f + (i % 4) * 0.45f,
                    walkPhase = i * 0.8f,
                    shirtR = sp.first, shirtG = sp.second, shirtB = sp.third,
                    pantsR = pp.first, pantsG = pp.second, pantsB = pp.third,
                    skinR = sk.first, skinG = sk.second, skinB = sk.third,
                    hairR = hr.first, hairG = hr.second, hairB = hr.third,
                    patrolMin = -115f,
                    patrolMax = 115f,
                    patrolAxisX = axisX,
                    patrolDir = dir
                )
            )
        }

        return CityWorld(
            buildings = buildings,
            sidewalks = sidewalks,
            ramps = ramps,
            trees = trees,
            lamps = lamps,
            repairGarage = repairGarage,
            raceCheckpoints = raceCheckpoints,
            spawnCrates = crates,
            spawnPickups = pickups,
            initialVehicles = vehicles,
            initialPedestrians = pedestrians
        )
    }
}
