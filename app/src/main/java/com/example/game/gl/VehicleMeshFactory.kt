package com.example.game.gl

import com.example.game.VehicleKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Generates contoured, multi-panel, realistic 3D automotive meshes!
 * Each car separates paintable body mesh (tinted dynamically with vehicle paint color)
 * from fixed trim/glass/chrome/grille/interior mesh so clear-coat reflections & details POP!
 */
class VehicleMeshPair(
    val body: GpuMesh,
    val trim: GpuMesh,
    val glass: GpuMesh
)

object VehicleMeshFactory {

    fun buildWheel(): GpuMesh {
        val m = MeshAccumulator(6400)
        val seg = 20
        val step = (2.0 * PI / seg).toFloat()
        val rOuter = 0.43f
        val rShoulder = 0.39f
        val rRim = 0.29f
        val rLip = 0.26f
        val w = 0.27f

        for (i in 0 until seg) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val s0 = sin(a0); val c0 = cos(a0)
            val s1 = sin(a1); val c1 = cos(a1)
            val ny = (s0 + s1) * 0.5f
            val nz = (c0 + c1) * 0.5f

            // Tire tread (dark rubber with subtle groove alternating tint)
            val treadC = if (i % 2 == 0) 0.10f else 0.13f
            m.addQuad(
                -w * 0.92f, s0 * rOuter, c0 * rOuter,
                w * 0.92f, s0 * rOuter, c0 * rOuter,
                w * 0.92f, s1 * rOuter, c1 * rOuter,
                -w * 0.92f, s1 * rOuter, c1 * rOuter,
                0f, ny, nz, treadC, treadC + 0.01f, treadC + 0.02f, 0f
            )
            // Rounded tire shoulders
            m.addQuad(
                w * 0.92f, s0 * rOuter, c0 * rOuter,
                w, s0 * rShoulder, c0 * rShoulder,
                w, s1 * rShoulder, c1 * rShoulder,
                w * 0.92f, s1 * rOuter, c1 * rOuter,
                0.7f, ny * 0.7f, nz * 0.7f, 0.12f, 0.13f, 0.15f, 0f
            )
            m.addQuad(
                -w, s0 * rShoulder, c0 * rShoulder,
                -w * 0.92f, s0 * rOuter, c0 * rOuter,
                -w * 0.92f, s1 * rOuter, c1 * rOuter,
                -w, s1 * rShoulder, c1 * rShoulder,
                -0.7f, ny * 0.7f, nz * 0.7f, 0.12f, 0.13f, 0.15f, 0f
            )
            // Outer & inner rubber sidewall rings
            m.addQuad(
                w, s0 * rRim, c0 * rRim,
                w, s0 * rShoulder, c0 * rShoulder,
                w, s1 * rShoulder, c1 * rShoulder,
                w, s1 * rRim, c1 * rRim,
                1f, 0f, 0f, 0.14f, 0.15f, 0.17f, 0f
            )
            m.addQuad(
                -w, s0 * rShoulder, c0 * rShoulder,
                -w, s0 * rRim, c0 * rRim,
                -w, s1 * rRim, c1 * rRim,
                -w, s1 * rShoulder, c1 * rShoulder,
                -1f, 0f, 0f, 0.14f, 0.15f, 0.17f, 0f
            )
            // Machined bright alloy outer rim lip
            m.addQuad(
                w - 0.01f, s0 * rLip, c0 * rLip,
                w, s0 * rRim, c0 * rRim,
                w, s1 * rRim, c1 * rRim,
                w - 0.01f, s1 * rLip, c1 * rLip,
                1f, 0f, 0f, 0.86f, 0.88f, 0.92f, 0f
            )
            m.addQuad(
                -w, s0 * rRim, c0 * rRim,
                -w + 0.01f, s0 * rLip, c0 * rLip,
                -w + 0.01f, s1 * rLip, c1 * rLip,
                -w, s1 * rRim, c1 * rRim,
                -1f, 0f, 0f, 0.86f, 0.88f, 0.92f, 0f
            )
            // Concave 5-spoke alloy rim with recessed dark brake disc + red caliper hint!
            val isSpoke = (i % 4 == 0)
            val isCaliper = (!isSpoke && (i == 2 || i == 3))
            val rcR: Float; val rcG: Float; val rcB: Float
            when {
                isSpoke -> { rcR = 0.88f; rcG = 0.90f; rcB = 0.95f }
                isCaliper -> { rcR = 0.78f; rcG = 0.16f; rcB = 0.18f }
                else -> { rcR = 0.22f; rcG = 0.24f; rcB = 0.28f }
            }
            val depthOff = if (isSpoke) 0.015f else 0.055f
            m.addTri(
                w - 0.045f, 0f, 0f,
                w - depthOff, s0 * rLip, c0 * rLip,
                w - depthOff, s1 * rLip, c1 * rLip,
                1f, 0f, 0f, rcR, rcG, rcB, 0f
            )
            m.addTri(
                -w + 0.045f, 0f, 0f,
                -w + depthOff, s1 * rLip, c1 * rLip,
                -w + depthOff, s0 * rLip, c0 * rLip,
                -1f, 0f, 0f, rcR, rcG, rcB, 0f
            )
        }
        // Center lug hub cap with brushed chrome finish
        m.addBox(w - 0.015f, 0f, 0f, 0.05f, 0.11f, 0.11f, 0.76f, 0.79f, 0.84f)
        m.addBox(-w + 0.015f, 0f, 0f, 0.05f, 0.11f, 0.11f, 0.76f, 0.79f, 0.84f)
        return m.build()
    }

    fun buildAll(): Map<VehicleKind, VehicleMeshPair> {
        return mapOf(
            VehicleKind.SPORTS to buildSportsCoupe(),
            VehicleKind.MUSCLE to buildMuscleCar(),
            VehicleKind.PATROL to buildPatrolInterceptor(),
            VehicleKind.BUGGY to buildBuggy(),
            VehicleKind.VAN to buildMetroVan(),
            VehicleKind.CYCLE to buildDriftCycle(),
            VehicleKind.SWAT to buildSwatVan(),
            VehicleKind.AMBULANCE to buildAmbulance(),
            VehicleKind.TANK to buildBattleTank(),
            VehicleKind.RC_CAR to buildRcCar(),
            VehicleKind.CHOPPER_NEWS to buildHelicopter(isGunship = false, isPolice = false),
            VehicleKind.CHOPPER_POLICE to buildHelicopter(isGunship = false, isPolice = true),
            VehicleKind.CHOPPER_GUNSHIP to buildHelicopter(isGunship = true, isPolice = false)
        )
    }

    /** Sleek sculpted wedge supercar with sloped hood, curved fastback roof, splitter, diffuser, mirrors, exhausts & wing! */
    private fun buildSportsCoupe(): VehicleMeshPair {
        val body = MeshAccumulator(6400)
        val trim = MeshAccumulator(4800)
        val glass = MeshAccumulator(3200)

        val hw = 1.10f
        // Contoured lower body profile extruded along X with chamfered nose & tail!
        val profile = arrayOf(
            // (z, yBottom, yTop)
            floatArrayOf(2.38f, 0.24f, 0.62f),  // low sharp nose splitter
            floatArrayOf(2.02f, 0.24f, 0.84f),  // hood front lip
            floatArrayOf(0.95f, 0.26f, 0.94f),  // cowl / windshield base
            floatArrayOf(-1.28f, 0.28f, 0.98f), // rear haunch
            floatArrayOf(-2.22f, 0.30f, 0.92f), // rear decklid
            floatArrayOf(-2.40f, 0.34f, 0.72f)  // diffuser lip
        )
        addExtrudedProfile(body, profile, hw, 1f, 1f, 1f)

        // Sculpted flared side skirts & fenders
        body.addBox(-hw * 0.96f, 0.36f, 0f, 0.16f, 0.20f, 3.2f, 0.95f, 0.95f, 0.95f)
        body.addBox(hw * 0.96f, 0.36f, 0f, 0.16f, 0.20f, 3.2f, 0.95f, 0.95f, 0.95f)

        // Fastback contoured greenhouse cabin (painted roof + sloped glass panes!)
        val roofProfile = arrayOf(
            floatArrayOf(0.92f, 0.92f, 0.94f),
            floatArrayOf(0.18f, 0.94f, 1.38f),
            floatArrayOf(-0.88f, 0.95f, 1.34f),
            floatArrayOf(-1.90f, 0.92f, 0.94f)
        )
        addExtrudedProfile(body, roofProfile, hw * 0.76f, 0.94f, 0.94f, 0.94f)

        // Wrap-around dark glossy windshield & side glass
        addSlopedQuad(
            glass,
            -0.78f, 0.94f, 0.96f,
            0.78f, 0.94f, 0.96f,
            0.70f, 1.35f, 0.22f,
            -0.70f, 1.35f, 0.22f,
            0.09f, 0.16f, 0.28f
        )
        // Rear fastback glass
        addSlopedQuad(
            glass,
            0.70f, 1.32f, -0.90f,
            -0.70f, 1.32f, -0.90f,
            -0.76f, 0.95f, -1.86f,
            0.76f, 0.95f, -1.86f,
            0.09f, 0.16f, 0.28f
        )
        // Left & right cabin side windows
        addSideWindowQuad(glass, 0.84f, -0.85f, 0.20f, 0.84f, 0.96f, 1.30f, 0.08f, 0.15f, 0.26f)
        addSideWindowQuad(glass, -0.84f, -0.85f, 0.20f, 0.84f, 0.96f, 1.30f, 0.08f, 0.15f, 0.26f)

        // Aerodynamic rear spoiler wing (carbon-dark trim)
        trim.addBox(0f, 1.24f, -2.14f, hw * 1.92f, 0.08f, 0.42f, 0.10f, 0.11f, 0.14f)
        trim.addBox(-0.68f, 1.06f, -2.14f, 0.08f, 0.34f, 0.28f, 0.10f, 0.11f, 0.14f)
        trim.addBox(0.68f, 1.06f, -2.14f, 0.08f, 0.34f, 0.28f, 0.10f, 0.11f, 0.14f)

        // Front carbon splitter & aggressive intake grille
        trim.addBox(0f, 0.22f, 2.34f, hw * 2.02f, 0.08f, 0.32f, 0.10f, 0.11f, 0.13f)
        trim.addBox(0f, 0.42f, 2.37f, hw * 1.24f, 0.24f, 0.10f, 0.07f, 0.08f, 0.10f)
        // Side-view mirrors
        trim.addBox(-hw * 0.96f, 1.00f, 0.55f, 0.22f, 0.12f, 0.16f, 0.14f, 0.15f, 0.18f)
        trim.addBox(hw * 0.96f, 1.00f, 0.55f, 0.22f, 0.12f, 0.16f, 0.14f, 0.15f, 0.18f)
        // Rear diffuser, fins, license plate & dual chrome exhaust tips
        trim.addBox(0f, 0.32f, -2.38f, hw * 1.65f, 0.18f, 0.18f, 0.10f, 0.11f, 0.13f)
        trim.addBox(-0.22f, 0.28f, -2.42f, 0.06f, 0.18f, 0.18f, 0.08f, 0.09f, 0.11f)
        trim.addBox(0.22f, 0.28f, -2.42f, 0.06f, 0.18f, 0.18f, 0.08f, 0.09f, 0.11f)
        trim.addBox(0f, 0.56f, -2.41f, 0.58f, 0.16f, 0.04f, 0.94f, 0.92f, 0.86f) // rear plate
        trim.addBox(0f, 0.36f, 2.40f, 0.52f, 0.14f, 0.04f, 0.94f, 0.92f, 0.86f) // front plate
        trim.addBox(-0.48f, 0.32f, -2.44f, 0.18f, 0.14f, 0.16f, 0.82f, 0.86f, 0.92f)
        trim.addBox(0.48f, 0.32f, -2.44f, 0.18f, 0.14f, 0.16f, 0.82f, 0.86f, 0.92f)
        // Side door seam accent & fuel cap
        trim.addBox(hw * 1.005f, 0.68f, 0.60f, 0.02f, 0.48f, 0.04f, 0.10f, 0.11f, 0.13f)
        trim.addBox(-hw * 1.005f, 0.68f, 0.60f, 0.02f, 0.48f, 0.04f, 0.10f, 0.11f, 0.13f)
        // Dark interior seats, headrests & dashboard visible through glossy glass
        trim.addBox(0f, 0.96f, 0.58f, 1.38f, 0.16f, 0.42f, 0.10f, 0.11f, 0.13f)
        trim.addBox(-0.36f, 1.02f, -0.35f, 0.44f, 0.42f, 0.34f, 0.13f, 0.14f, 0.16f)
        trim.addBox(0.36f, 1.02f, -0.35f, 0.44f, 0.42f, 0.34f, 0.13f, 0.14f, 0.16f)
        // Dark wheel wells so tires sit naturally inside fenders
        addWheelWells(trim, hw, 1.48f, -1.48f)

        return VehicleMeshPair(body.build(), trim.build(), glass.build())
    }

    /** Bold wide-body muscle car with hood scoop & chunky fastback shoulders. */
    private fun buildMuscleCar(): VehicleMeshPair {
        val body = MeshAccumulator(6400)
        val trim = MeshAccumulator(4800)
        val glass = MeshAccumulator(3200)

        val hw = 1.16f
        val profile = arrayOf(
            floatArrayOf(2.44f, 0.28f, 0.78f),
            floatArrayOf(2.24f, 0.28f, 0.98f),
            floatArrayOf(0.75f, 0.28f, 1.04f),
            floatArrayOf(-1.60f, 0.30f, 1.04f),
            floatArrayOf(-2.42f, 0.32f, 0.94f)
        )
        addExtrudedProfile(body, profile, hw, 1f, 1f, 1f)

        val cab = arrayOf(
            floatArrayOf(0.68f, 1.00f, 1.02f),
            floatArrayOf(0.18f, 1.02f, 1.48f),
            floatArrayOf(-0.92f, 1.02f, 1.46f),
            floatArrayOf(-1.72f, 1.00f, 1.02f)
        )
        addExtrudedProfile(body, cab, hw * 0.78f, 0.94f, 0.94f, 0.94f)

        // Hood power bulge scoop + racing stripe trim
        trim.addBox(0f, 1.05f, 1.48f, 0.74f, 0.14f, 1.05f, 0.12f, 0.13f, 0.16f)
        trim.addBox(-0.22f, 1.03f, 1.56f, 0.22f, 0.04f, 1.5f, 0.92f, 0.94f, 0.98f)
        trim.addBox(0.22f, 1.03f, 1.56f, 0.22f, 0.04f, 1.5f, 0.92f, 0.94f, 0.98f)
        trim.addBox(0f, 0.56f, 2.45f, hw * 1.72f, 0.34f, 0.10f, 0.08f, 0.09f, 0.12f)
        trim.addBox(0f, 0.34f, 2.47f, hw * 2.02f, 0.14f, 0.14f, 0.78f, 0.80f, 0.86f) // chrome bumper
        trim.addBox(0f, 0.36f, -2.44f, hw * 2.02f, 0.16f, 0.16f, 0.78f, 0.80f, 0.86f)
        trim.addBox(-hw * 0.94f, 1.08f, 0.45f, 0.22f, 0.13f, 0.16f, 0.16f, 0.17f, 0.20f)
        trim.addBox(hw * 0.94f, 1.08f, 0.45f, 0.22f, 0.13f, 0.16f, 0.16f, 0.17f, 0.20f)
        // Dual chrome exhaust tips & license plates
        trim.addBox(-0.56f, 0.36f, -2.48f, 0.18f, 0.14f, 0.16f, 0.82f, 0.85f, 0.90f)
        trim.addBox(0.56f, 0.36f, -2.48f, 0.18f, 0.14f, 0.16f, 0.82f, 0.85f, 0.90f)
        trim.addBox(0f, 0.58f, -2.45f, 0.58f, 0.16f, 0.04f, 0.94f, 0.90f, 0.82f)
        trim.addBox(0f, 0.36f, 2.50f, 0.54f, 0.14f, 0.04f, 0.94f, 0.90f, 0.82f)
        addWheelWells(trim, hw, 1.50f, -1.52f)

        addSlopedQuad(glass, -0.82f, 1.03f, 0.70f, 0.82f, 1.03f, 0.70f, 0.74f, 1.44f, 0.20f, -0.74f, 1.44f, 0.20f, 0.10f, 0.18f, 0.30f)
        addSlopedQuad(glass, 0.74f, 1.42f, -0.94f, -0.74f, 1.42f, -0.94f, -0.80f, 1.02f, -1.68f, 0.80f, 1.02f, -1.68f, 0.10f, 0.18f, 0.30f)
        addSideWindowQuad(glass, 0.90f, -0.90f, 0.18f, 0.72f, 1.03f, 1.40f, 0.09f, 0.16f, 0.28f)
        addSideWindowQuad(glass, -0.90f, -0.90f, 0.18f, 0.72f, 1.03f, 1.40f, 0.09f, 0.16f, 0.28f)

        return VehicleMeshPair(body.build(), trim.build(), glass.build())
    }

    /** Crisp police Interceptor sedan with white door panels, push-bar bull bumper & sleek roof lightbar frame. */
    private fun buildPatrolInterceptor(): VehicleMeshPair {
        val body = MeshAccumulator(6400)
        val trim = MeshAccumulator(4800)
        val glass = MeshAccumulator(3200)

        val hw = 1.14f
        val profile = arrayOf(
            floatArrayOf(2.40f, 0.28f, 0.76f),
            floatArrayOf(2.20f, 0.28f, 0.98f),
            floatArrayOf(0.88f, 0.28f, 1.04f),
            floatArrayOf(-1.60f, 0.30f, 1.04f),
            floatArrayOf(-2.38f, 0.32f, 0.94f)
        )
        addExtrudedProfile(body, profile, hw, 1f, 1f, 1f)

        // Contrast white doors & roof panel!
        trim.addBox(0f, 0.68f, -0.10f, hw * 2.02f, 0.66f, 2.1f, 0.94f, 0.96f, 1.0f)
        val cab = arrayOf(
            floatArrayOf(0.82f, 1.02f, 1.02f),
            floatArrayOf(0.24f, 1.02f, 1.54f),
            floatArrayOf(-0.98f, 1.02f, 1.52f),
            floatArrayOf(-1.72f, 1.02f, 1.02f)
        )
        addExtrudedProfile(trim, cab, hw * 0.78f, 0.94f, 0.96f, 1.0f)

        // Heavy-duty steel push-bar bull bumper on front
        trim.addBox(0f, 0.56f, 2.52f, 1.10f, 0.48f, 0.14f, 0.14f, 0.16f, 0.20f)
        trim.addBox(-0.48f, 0.62f, 2.46f, 0.10f, 0.58f, 0.26f, 0.14f, 0.16f, 0.20f)
        trim.addBox(0.48f, 0.62f, 2.46f, 0.10f, 0.58f, 0.26f, 0.14f, 0.16f, 0.20f)
        // Grille & mirrors
        trim.addBox(0f, 0.62f, 2.40f, 1.32f, 0.28f, 0.08f, 0.08f, 0.09f, 0.12f)
        trim.addBox(-hw * 0.96f, 1.10f, 0.56f, 0.24f, 0.14f, 0.16f, 0.12f, 0.14f, 0.18f)
        trim.addBox(hw * 0.96f, 1.10f, 0.56f, 0.24f, 0.14f, 0.16f, 0.12f, 0.14f, 0.18f)
        // Rear police trunk antenna, badge stripe & license plate
        trim.addBox(-0.62f, 1.38f, -2.18f, 0.04f, 0.72f, 0.04f, 0.18f, 0.20f, 0.24f)
        trim.addBox(0f, 0.58f, -2.41f, 0.60f, 0.17f, 0.04f, 0.94f, 0.96f, 1.0f)
        trim.addBox(0f, 0.34f, 2.42f, 0.56f, 0.14f, 0.04f, 0.94f, 0.96f, 1.0f)
        trim.addBox(0f, 0.66f, 2.40f, 0.06f, 0.22f, 0.04f, 0.90f, 0.76f, 0.18f) // gold emblem
        addWheelWells(trim, hw, 1.48f, -1.48f)

        addSlopedQuad(glass, -0.82f, 1.04f, 0.84f, 0.82f, 1.04f, 0.84f, 0.76f, 1.50f, 0.26f, -0.76f, 1.50f, 0.26f, 0.10f, 0.18f, 0.30f)
        addSlopedQuad(glass, 0.76f, 1.48f, -1.00f, -0.76f, 1.48f, -1.00f, -0.82f, 1.04f, -1.68f, 0.82f, 1.04f, -1.68f, 0.10f, 0.18f, 0.30f)
        addSideWindowQuad(glass, 0.90f, -0.94f, 0.22f, 0.82f, 1.04f, 1.44f, 0.09f, 0.16f, 0.28f)
        addSideWindowQuad(glass, -0.90f, -0.94f, 0.22f, 0.82f, 1.04f, 1.44f, 0.09f, 0.16f, 0.28f)

        return VehicleMeshPair(body.build(), trim.build(), glass.build())
    }

    /** High-clearance offroad dune buggy with tubular roll cage. */
    private fun buildBuggy(): VehicleMeshPair {
        val body = MeshAccumulator(4800)
        val trim = MeshAccumulator(4800)
        val glass = MeshAccumulator(1600)

        val hw = 1.02f
        val profile = arrayOf(
            floatArrayOf(2.12f, 0.44f, 0.86f),
            floatArrayOf(1.10f, 0.38f, 1.02f),
            floatArrayOf(-1.20f, 0.40f, 1.02f),
            floatArrayOf(-2.08f, 0.44f, 0.92f)
        )
        addExtrudedProfile(body, profile, hw * 0.88f, 1f, 1f, 1f)

        // Exposed steel tubular roll cage!
        trim.addBox(-0.68f, 1.38f, -0.1f, 0.10f, 0.80f, 0.10f, 0.18f, 0.20f, 0.24f)
        trim.addBox(0.68f, 1.38f, -0.1f, 0.10f, 0.80f, 0.10f, 0.18f, 0.20f, 0.24f)
        trim.addBox(-0.68f, 1.38f, -1.2f, 0.10f, 0.80f, 0.10f, 0.18f, 0.20f, 0.24f)
        trim.addBox(0.68f, 1.38f, -1.2f, 0.10f, 0.80f, 0.10f, 0.18f, 0.20f, 0.24f)
        trim.addBox(0f, 1.72f, -0.65f, 1.48f, 0.10f, 1.30f, 0.16f, 0.18f, 0.22f)
        // Exposed front skid plate & rear engine grille
        trim.addBox(0f, 0.48f, 2.15f, 1.24f, 0.24f, 0.22f, 0.68f, 0.72f, 0.76f)
        trim.addBox(0f, 1.08f, -1.65f, 1.18f, 0.36f, 0.64f, 0.22f, 0.24f, 0.28f)
        // Seats inside open cage
        trim.addBox(-0.36f, 1.10f, -0.35f, 0.44f, 0.56f, 0.40f, 0.14f, 0.15f, 0.18f)
        trim.addBox(0.36f, 1.10f, -0.35f, 0.44f, 0.56f, 0.40f, 0.14f, 0.15f, 0.18f)

        addSlopedQuad(glass, -0.66f, 1.02f, 0.78f, 0.66f, 1.02f, 0.78f, 0.64f, 1.66f, 0.08f, -0.64f, 1.66f, 0.08f, 0.12f, 0.22f, 0.34f)
        return VehicleMeshPair(body.build(), trim.build(), glass.build())
    }

    /** Realistic Metro Cargo Van with recessed side doors, sloped front nose & roof ribs. */
    private fun buildMetroVan(): VehicleMeshPair {
        val body = MeshAccumulator(5400)
        val trim = MeshAccumulator(4000)
        val glass = MeshAccumulator(2400)

        val hw = 1.22f
        val profile = arrayOf(
            floatArrayOf(2.74f, 0.32f, 0.96f),
            floatArrayOf(2.26f, 0.32f, 1.38f),
            floatArrayOf(1.62f, 0.32f, 2.18f),
            floatArrayOf(-2.55f, 0.34f, 2.18f),
            floatArrayOf(-2.74f, 0.36f, 2.08f)
        )
        addExtrudedProfile(body, profile, hw, 1f, 1f, 1f)

        trim.addBox(0f, 0.42f, 2.75f, hw * 2.02f, 0.24f, 0.16f, 0.16f, 0.18f, 0.22f)
        trim.addBox(0f, 0.76f, 2.74f, hw * 1.4f, 0.36f, 0.08f, 0.09f, 0.10f, 0.12f)
        trim.addBox(0f, 0.42f, -2.74f, hw * 2.02f, 0.24f, 0.16f, 0.16f, 0.18f, 0.22f)
        // Side stripe accent
        trim.addBox(0f, 1.06f, -0.35f, hw * 2.02f, 0.16f, 4.4f, 0.24f, 0.28f, 0.36f)
        // Mirrors & roof rack rails
        trim.addBox(-hw * 1.06f, 1.48f, 1.72f, 0.22f, 0.28f, 0.12f, 0.14f, 0.15f, 0.18f)
        trim.addBox(hw * 1.06f, 1.48f, 1.72f, 0.22f, 0.28f, 0.12f, 0.14f, 0.15f, 0.18f)
        trim.addBox(-0.85f, 2.24f, -0.5f, 0.08f, 0.10f, 3.2f, 0.22f, 0.24f, 0.28f)
        trim.addBox(0.85f, 2.24f, -0.5f, 0.08f, 0.10f, 3.2f, 0.22f, 0.24f, 0.28f)
        addWheelWells(trim, hw, 1.72f, -1.72f)

        addSlopedQuad(glass, -1.04f, 1.38f, 2.28f, 1.04f, 1.38f, 2.28f, 0.98f, 2.06f, 1.66f, -0.98f, 2.06f, 1.66f, 0.10f, 0.18f, 0.30f)
        return VehicleMeshPair(body.build(), trim.build(), glass.build())
    }

    /** Sleek sculpted sport superbike with fairing, windshield, sculpted tank & twin exhausts. */
    private fun buildDriftCycle(): VehicleMeshPair {
        val body = MeshAccumulator(4000)
        val trim = MeshAccumulator(3200)
        val glass = MeshAccumulator(1600)

        body.addBox(0f, 0.80f, 0.28f, 0.56f, 0.44f, 1.48f, 1f, 1f, 1f)
        body.addBox(0f, 0.94f, 0.84f, 0.48f, 0.32f, 0.56f, 1f, 1f, 1f)
        body.addBox(0f, 0.88f, -0.92f, 0.42f, 0.26f, 0.84f, 0.92f, 0.92f, 0.92f)

        // Frame, handlebars, fork legs & sculpted saddle
        trim.addBox(0f, 0.78f, -0.25f, 0.44f, 0.20f, 0.86f, 0.12f, 0.13f, 0.15f)
        trim.addBox(0f, 1.12f, 0.76f, 0.98f, 0.08f, 0.10f, 0.72f, 0.76f, 0.82f)
        trim.addBox(-0.18f, 0.72f, 0.86f, 0.07f, 0.72f, 0.07f, 0.65f, 0.68f, 0.74f)
        trim.addBox(0.18f, 0.72f, 0.86f, 0.07f, 0.72f, 0.07f, 0.65f, 0.68f, 0.74f)
        trim.addBox(-0.26f, 0.56f, -0.78f, 0.10f, 0.10f, 0.72f, 0.76f, 0.80f, 0.86f)
        trim.addBox(0.26f, 0.56f, -0.78f, 0.10f, 0.10f, 0.72f, 0.76f, 0.80f, 0.86f)

        addSlopedQuad(glass, -0.22f, 1.04f, 1.08f, 0.22f, 1.04f, 1.08f, 0.18f, 1.32f, 0.62f, -0.18f, 1.32f, 0.62f, 0.10f, 0.24f, 0.36f)
        return VehicleMeshPair(body.build(), trim.build(), glass.build())
    }

    /** Heavy tactical SWAT armored enforcer truck with steel bull-bar, roof hatch & reinforced flanks. */
    private fun buildSwatVan(): VehicleMeshPair {
        val body = MeshAccumulator(5600)
        val trim = MeshAccumulator(4800)
        val glass = MeshAccumulator(2400)

        val hw = 1.34f
        val profile = arrayOf(
            floatArrayOf(2.92f, 0.38f, 1.15f),
            floatArrayOf(2.42f, 0.38f, 1.56f),
            floatArrayOf(1.68f, 0.38f, 2.38f),
            floatArrayOf(-2.78f, 0.40f, 2.38f),
            floatArrayOf(-2.96f, 0.42f, 2.10f)
        )
        addExtrudedProfile(body, profile, hw, 1f, 1f, 1f)

        // Heavy steel ram bumper, armored side skirts, roof equipment rack & rear step
        trim.addBox(0f, 0.68f, 3.02f, hw * 2.08f, 0.56f, 0.26f, 0.10f, 0.12f, 0.15f)
        trim.addBox(0f, 0.72f, -2.96f, hw * 2.04f, 0.32f, 0.22f, 0.12f, 0.14f, 0.18f)
        trim.addBox(0f, 2.46f, -0.30f, 1.35f, 0.18f, 1.35f, 0.14f, 0.16f, 0.20f)
        trim.addBox(-hw * 1.02f, 1.18f, -0.50f, 0.10f, 0.28f, 3.8f, 0.90f, 0.94f, 0.98f)
        trim.addBox(hw * 1.02f, 1.18f, -0.50f, 0.10f, 0.28f, 3.8f, 0.90f, 0.94f, 0.98f)
        addWheelWells(trim, hw, 1.82f, -1.82f)

        addSlopedQuad(glass, -1.08f, 1.54f, 2.44f, 1.08f, 1.54f, 2.44f, 1.02f, 2.18f, 1.72f, -1.02f, 2.18f, 1.72f, 0.08f, 0.14f, 0.24f)
        return VehicleMeshPair(body.build(), trim.build(), glass.build())
    }

    /** Crisp white/red Emergency Rescue Unit / Ambulance with medical cross emblem & roof box. */
    private fun buildAmbulance(): VehicleMeshPair {
        val body = MeshAccumulator(5400)
        val trim = MeshAccumulator(4400)
        val glass = MeshAccumulator(2400)

        val hw = 1.24f
        val profile = arrayOf(
            floatArrayOf(2.78f, 0.32f, 1.02f),
            floatArrayOf(2.26f, 0.32f, 1.44f),
            floatArrayOf(1.62f, 0.32f, 2.28f),
            floatArrayOf(-2.68f, 0.34f, 2.28f),
            floatArrayOf(-2.82f, 0.36f, 2.16f)
        )
        addExtrudedProfile(body, profile, hw, 1f, 1f, 1f)

        // Bright red rescue stripe & side medical cross emblems!
        trim.addBox(0f, 1.08f, -0.45f, hw * 2.04f, 0.22f, 4.4f, 0.94f, 0.14f, 0.18f)
        trim.addBox(-hw * 1.03f, 1.62f, -0.68f, 0.08f, 0.72f, 0.22f, 0.94f, 0.14f, 0.18f)
        trim.addBox(-hw * 1.03f, 1.62f, -0.68f, 0.08f, 0.22f, 0.72f, 0.94f, 0.14f, 0.18f)
        trim.addBox(hw * 1.03f, 1.62f, -0.68f, 0.08f, 0.72f, 0.22f, 0.94f, 0.14f, 0.18f)
        trim.addBox(hw * 1.03f, 1.62f, -0.68f, 0.08f, 0.22f, 0.72f, 0.94f, 0.14f, 0.18f)
        trim.addBox(0f, 0.42f, 2.80f, hw * 2.02f, 0.24f, 0.16f, 0.18f, 0.20f, 0.24f)
        addWheelWells(trim, hw, 1.72f, -1.72f)

        addSlopedQuad(glass, -1.04f, 1.42f, 2.30f, 1.04f, 1.42f, 2.30f, 0.98f, 2.12f, 1.68f, -0.98f, 2.12f, 1.68f, 0.10f, 0.18f, 0.30f)
        return VehicleMeshPair(body.build(), trim.build(), glass.build())
    }

    /** Heavy Main Battle Tank hull & armored steel treads (rotating turret & cannon drawn dynamically in renderer!). */
    private fun buildBattleTank(): VehicleMeshPair {
        val body = MeshAccumulator(5400)
        val trim = MeshAccumulator(5200)
        val glass = MeshAccumulator(1200)

        val hw = 1.24f
        val profile = arrayOf(
            floatArrayOf(3.08f, 0.56f, 1.06f),
            floatArrayOf(2.42f, 0.52f, 1.48f),
            floatArrayOf(-2.45f, 0.52f, 1.48f),
            floatArrayOf(-3.04f, 0.58f, 1.24f)
        )
        addExtrudedProfile(body, profile, hw, 1f, 1f, 1f)

        // Wide heavy steel armored side treads & road wheels
        trim.addBox(-1.46f, 0.58f, 0f, 0.72f, 0.94f, 5.95f, 0.12f, 0.13f, 0.15f)
        trim.addBox(1.46f, 0.58f, 0f, 0.72f, 0.94f, 5.95f, 0.12f, 0.13f, 0.15f)
        // Track fenders / reactive armor skirts
        trim.addBox(-1.50f, 1.12f, 0f, 0.80f, 0.22f, 6.20f, 0.26f, 0.30f, 0.24f)
        trim.addBox(1.50f, 1.12f, 0f, 0.80f, 0.22f, 6.20f, 0.26f, 0.30f, 0.24f)
        // Front dozer blade & rear exhaust vents
        trim.addBox(0f, 0.76f, 3.10f, 2.38f, 0.34f, 0.16f, 0.18f, 0.20f, 0.22f)
        trim.addBox(0f, 1.50f, -1.95f, 1.75f, 0.12f, 0.95f, 0.12f, 0.13f, 0.14f)

        // Small glowing driver periscope visor
        glass.addBox(0f, 1.46f, 1.98f, 0.62f, 0.14f, 0.18f, 0.08f, 0.34f, 0.42f)
        return VehicleMeshPair(body.build(), trim.build(), glass.build())
    }

    /** Tiny zippy RC Nitro Demolition Buggy with flashing roof pack & spoiler! */
    private fun buildRcCar(): VehicleMeshPair {
        val body = MeshAccumulator(3600)
        val trim = MeshAccumulator(3200)
        val glass = MeshAccumulator(1200)

        body.addBox(0f, 0.34f, 0f, 0.98f, 0.32f, 1.72f, 1f, 1f, 1f)
        body.addBox(0f, 0.56f, -0.08f, 0.76f, 0.24f, 0.92f, 0.94f, 0.94f, 0.94f)
        // Rear nitro pack + tiny wing + front bumper
        trim.addBox(0f, 0.58f, -0.68f, 0.98f, 0.06f, 0.26f, 0.12f, 0.13f, 0.16f)
        trim.addBox(0f, 0.28f, 0.88f, 1.02f, 0.12f, 0.14f, 0.14f, 0.16f, 0.18f)
        // Big chunky RC antenna base
        trim.addBox(-0.28f, 0.86f, -0.35f, 0.06f, 0.56f, 0.06f, 0.22f, 0.24f, 0.28f)
        // Tiny visor windshield
        glass.addBox(0f, 0.56f, 0.36f, 0.64f, 0.18f, 0.18f, 0.10f, 0.22f, 0.36f)
        return VehicleMeshPair(body.build(), trim.build(), glass.build())
    }

    /** Smooth contoured aerodynamic 3D Helicopter with lofted elliptical teardrop fuselage, rounded canopy dome & tapered tail! */
    private fun buildHelicopter(isGunship: Boolean, isPolice: Boolean): VehicleMeshPair {
        val body = MeshAccumulator(9600)
        val trim = MeshAccumulator(6400)
        val glass = MeshAccumulator(4000)

        val hw = if (isGunship) 1.14f else 1.02f
        // Multi-station lofted elliptical fuselage: (z, yCenter, rx, ry)
        val stations = arrayOf(
            floatArrayOf(3.05f, 1.16f, 0.22f, 0.18f),  // nose tip
            floatArrayOf(2.68f, 1.32f, 0.68f, 0.42f),  // nose cone
            floatArrayOf(1.98f, 1.62f, hw * 0.96f, 0.78f), // cockpit brow
            floatArrayOf(0.85f, 1.72f, hw * 1.04f, 0.86f), // main cabin mid
            floatArrayOf(-0.55f, 1.76f, hw * 0.98f, 0.82f), // turbine bay
            floatArrayOf(-1.65f, 1.74f, 0.64f, 0.56f), // tail transition
            floatArrayOf(-2.55f, 1.72f, 0.34f, 0.30f), // tail boom root
            floatArrayOf(-4.95f, 1.74f, 0.18f, 0.20f)  // tail boom end
        )
        addLoftedEllipticalHull(body, stations, segs = 14, 1f, 1f, 1f)

        // Swept sculpted vertical tail stabilizer fin & horizontal stabilizer wings
        val finProfile = arrayOf(
            floatArrayOf(-4.35f, 1.70f, 1.98f),
            floatArrayOf(-4.72f, 1.72f, 3.02f),
            floatArrayOf(-5.30f, 1.74f, 3.05f),
            floatArrayOf(-5.18f, 1.70f, 1.55f)
        )
        addExtrudedProfile(body, finProfile, 0.10f, 0.92f, 0.92f, 0.92f)
        body.addBox(0f, 1.74f, -4.65f, 1.82f, 0.10f, 0.52f, 0.92f, 0.92f, 0.92f)

        // Smooth rounded glass canopy wrap over cockpit brow
        val canopyStations = arrayOf(
            floatArrayOf(2.74f, 1.38f, 0.64f, 0.38f),
            floatArrayOf(2.06f, 1.66f, hw * 0.98f, 0.76f),
            floatArrayOf(1.10f, 1.76f, hw * 1.05f, 0.84f)
        )
        addLoftedCanopyArc(glass, canopyStations, segs = 10, 0.08f, 0.19f, 0.32f)

        // Police white accent stripe or Gunship stub wings & rocket pods!
        if (isPolice) {
            val stripeStations = arrayOf(
                floatArrayOf(1.55f, 1.48f, hw * 1.02f, 0.32f),
                floatArrayOf(-0.65f, 1.50f, hw * 1.00f, 0.30f)
            )
            addLoftedEllipticalHull(trim, stripeStations, segs = 12, 0.94f, 0.96f, 1.0f)
        }
        if (isGunship) {
            trim.addBox(0f, 1.46f, 0.15f, 4.45f, 0.14f, 0.82f, 0.16f, 0.20f, 0.16f)
            trim.addSphere(-1.98f, 1.24f, 0.35f, 0.30f, 0.26f, 0.82f, 5, 10, 0.12f, 0.14f, 0.12f)
            trim.addSphere(1.98f, 1.24f, 0.35f, 0.30f, 0.26f, 0.82f, 5, 10, 0.12f, 0.14f, 0.12f)
            trim.addSphere(0f, 0.88f, 2.38f, 0.26f, 0.20f, 0.34f, 4, 8, 0.10f, 0.11f, 0.13f)
        }

        // Horizontal tail stabilizer endplates
        trim.addBox(-0.92f, 1.74f, -4.65f, 0.07f, 0.48f, 0.56f, 0.16f, 0.18f, 0.22f)
        trim.addBox(0.92f, 1.74f, -4.65f, 0.07f, 0.48f, 0.56f, 0.16f, 0.18f, 0.22f)

        // Smooth sculpted twin turboshaft engine nacelles & dark exhaust ducts
        trim.addSphere(-0.56f, 2.46f, -0.45f, 0.28f, 0.24f, 0.96f, 5, 10, 0.20f, 0.22f, 0.26f)
        trim.addSphere(0.56f, 2.46f, -0.45f, 0.28f, 0.24f, 0.96f, 5, 10, 0.20f, 0.22f, 0.26f)
        trim.addSphere(-0.56f, 2.46f, -1.36f, 0.18f, 0.16f, 0.10f, 4, 8, 0.05f, 0.06f, 0.08f)
        trim.addSphere(0.56f, 2.46f, -1.36f, 0.18f, 0.16f, 0.10f, 4, 8, 0.05f, 0.06f, 0.08f)

        // Chin-mounted rounded electro-optical FLIR camera gimbal turret
        trim.addSphere(0f, 0.92f, 2.52f, 0.24f, 0.22f, 0.24f, 5, 10, 0.12f, 0.14f, 0.18f)
        glass.addSphere(0f, 0.92f, 2.72f, 0.13f, 0.12f, 0.08f, 4, 8, 0.06f, 0.32f, 0.48f)

        // Cockpit glare-shield dashboard & dual pilot seats
        trim.addBox(0f, 1.48f, 1.92f, hw * 1.25f, 0.18f, 0.42f, 0.10f, 0.11f, 0.14f)
        trim.addBox(-0.34f, 1.56f, 0.98f, 0.42f, 0.64f, 0.36f, 0.14f, 0.16f, 0.19f)
        trim.addBox(0.34f, 1.56f, 0.98f, 0.42f, 0.64f, 0.36f, 0.14f, 0.16f, 0.19f)

        // Tubular landing skids, upturned front tips & cross-struts
        trim.addCylinderY(-1.05f, 0.14f, 0.26f, 0.25f, 0.08f, 0.08f, 6, 0.16f, 0.18f, 0.22f)
        trim.addBox(-1.05f, 0.16f, 0.25f, 0.13f, 0.13f, 3.65f, 0.16f, 0.18f, 0.22f)
        trim.addBox(1.05f, 0.16f, 0.25f, 0.13f, 0.13f, 3.65f, 0.16f, 0.18f, 0.22f)
        trim.addBox(-1.05f, 0.28f, 2.12f, 0.13f, 0.24f, 0.26f, 0.16f, 0.18f, 0.22f)
        trim.addBox(1.05f, 0.28f, 2.12f, 0.13f, 0.24f, 0.26f, 0.16f, 0.18f, 0.22f)
        trim.addCylinderY(-0.90f, 0.16f, 1.05f, 1.05f, 0.06f, 0.06f, 6, 0.18f, 0.20f, 0.24f)
        trim.addCylinderY(0.90f, 0.16f, 1.05f, 1.05f, 0.06f, 0.06f, 6, 0.18f, 0.20f, 0.24f)
        trim.addCylinderY(-0.90f, 0.16f, 1.05f, -0.78f, 0.06f, 0.06f, 6, 0.18f, 0.20f, 0.24f)
        trim.addCylinderY(0.90f, 0.16f, 1.05f, -0.78f, 0.06f, 0.06f, 6, 0.18f, 0.20f, 0.24f)
        // Smooth cylindrical rotor mast & swashplate hub
        trim.addCylinderY(0f, 2.48f, 3.16f, 0.12f, 0.16f, 0.14f, 10, 0.16f, 0.18f, 0.22f)
        trim.addCylinderY(0f, 2.98f, 3.12f, 0.12f, 0.36f, 0.32f, 12, 0.30f, 0.33f, 0.38f)

        return VehicleMeshPair(body.build(), trim.build(), glass.build())
    }

    private fun addWheelWells(trim: MeshAccumulator, hw: Float, zFront: Float, zRear: Float) {
        for (z in floatArrayOf(zFront, zRear)) {
            trim.addBox(-hw * 0.93f, 0.44f, z, 0.20f, 0.52f, 0.98f, 0.06f, 0.07f, 0.09f)
            trim.addBox(hw * 0.93f, 0.44f, z, 0.20f, 0.52f, 0.98f, 0.06f, 0.07f, 0.09f)
        }
    }

    /** Smooth beveled extrusion with inward tumblehome & shoulder chamfers so vehicles catch glossy sky highlights! */
    private fun addExtrudedProfile(
        m: MeshAccumulator,
        profile: Array<FloatArray>,
        hw: Float,
        r: Float, g: Float, b: Float
    ) {
        val bevel = (hw * 0.11f).coerceAtMost(0.14f)
        for (i in 0 until profile.size - 1) {
            val z0 = profile[i][0]; val yb0 = profile[i][1]; val yt0 = profile[i][2]
            val z1 = profile[i + 1][0]; val yb1 = profile[i + 1][1]; val yt1 = profile[i + 1][2]
            val midY0 = yb0 + (yt0 - yb0) * 0.62f
            val midY1 = yb1 + (yt1 - yb1) * 0.62f
            val hwTop = hw - bevel
            val hwBot = hw * 0.94f

            // Top sloped deck face
            val dz = z1 - z0
            val dy = yt1 - yt0
            val len = sqrt(dz * dz + dy * dy).coerceAtLeast(0.001f)
            val tny = -dz / len; val tnz = dy / len
            val ny = if (tny >= 0f) tny else -tny
            val nz = if (tny >= 0f) tnz else -tnz
            m.addQuad(-hwTop, yt0, z0, -hwTop, yt1, z1, hwTop, yt1, z1, hwTop, yt0, z0, 0f, ny, nz, r, g, b)

            // Bottom underbody
            m.addQuad(-hwBot, yb1, z1, -hwBot, yb0, z0, hwBot, yb0, z0, hwBot, yb1, z1, 0f, -1f, 0f, r * 0.45f, g * 0.45f, b * 0.45f)

            // Beveled upper shoulder chamfers (catches dramatic Payback 2 sky/sun specular ribbons!)
            m.addQuad(hw, midY0, z0, hw, midY1, z1, hwTop, yt1, z1, hwTop, yt0, z0, 0.72f, 0.69f, 0f, r * 0.98f, g * 0.98f, b * 0.98f)
            m.addQuad(-hw, midY1, z1, -hw, midY0, z0, -hwTop, yt0, z0, -hwTop, yt1, z1, -0.72f, 0.69f, 0f, r * 0.98f, g * 0.98f, b * 0.98f)

            // Slightly sculpted curved lower flank panels
            m.addQuad(hwBot, yb0, z0, hwBot, yb1, z1, hw, midY1, z1, hw, midY0, z0, 0.97f, -0.24f, 0f, r * 0.88f, g * 0.88f, b * 0.88f)
            m.addQuad(-hwBot, yb1, z1, -hwBot, yb0, z0, -hw, midY0, z0, -hw, midY1, z1, -0.97f, -0.24f, 0f, r * 0.88f, g * 0.88f, b * 0.88f)
        }
        // Front cap (+Z)
        val f = profile.first()
        m.addQuad(-hw * 0.95f, f[1], f[0], hw * 0.95f, f[1], f[0], hwTopOrMin(hw, bevel), f[2], f[0], -hwTopOrMin(hw, bevel), f[2], f[0], 0f, 0.12f, 0.99f, r, g, b)
        // Rear cap (-Z)
        val bk = profile.last()
        m.addQuad(hw * 0.95f, bk[1], bk[0], -hw * 0.95f, bk[1], bk[0], -hwTopOrMin(hw, bevel), bk[2], bk[0], hwTopOrMin(hw, bevel), bk[2], bk[0], 0f, 0.12f, -0.99f, r * 0.86f, g * 0.86f, b * 0.86f)
    }

    private fun hwTopOrMin(hw: Float, bevel: Float) = (hw - bevel).coerceAtLeast(hw * 0.72f)

    /** Smooth multi-station lofted elliptical fuselage with true outward smooth normals! */
    private fun addLoftedEllipticalHull(
        m: MeshAccumulator,
        stations: Array<FloatArray>,
        segs: Int,
        r: Float, g: Float, b: Float
    ) {
        val step = (2.0 * PI / segs).toFloat()
        for (i in 0 until stations.size - 1) {
            val z0 = stations[i][0]; val yc0 = stations[i][1]; val rx0 = stations[i][2]; val ry0 = stations[i][3]
            val z1 = stations[i + 1][0]; val yc1 = stations[i + 1][1]; val rx1 = stations[i + 1][2]; val ry1 = stations[i + 1][3]
            for (j in 0 until segs) {
                val a0 = j * step; val a1 = (j + 1) * step
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val shade0 = 0.82f + (s0 * 0.5f + 0.5f) * 0.22f
                val shade1 = 0.82f + (s1 * 0.5f + 0.5f) * 0.22f
                m.addVertex(c0 * rx0, yc0 + s0 * ry0, z0, c0, s0, 0f, r * shade0, g * shade0, b * shade0)
                m.addVertex(c1 * rx0, yc0 + s1 * ry0, z0, c1, s1, 0f, r * shade1, g * shade1, b * shade1)
                m.addVertex(c1 * rx1, yc1 + s1 * ry1, z1, c1, s1, 0f, r * shade1, g * shade1, b * shade1)
                m.addVertex(c0 * rx0, yc0 + s0 * ry0, z0, c0, s0, 0f, r * shade0, g * shade0, b * shade0)
                m.addVertex(c1 * rx1, yc1 + s1 * ry1, z1, c1, s1, 0f, r * shade1, g * shade1, b * shade1)
                m.addVertex(c0 * rx1, yc1 + s0 * ry1, z1, c0, s0, 0f, r * shade0, g * shade0, b * shade0)
            }
        }
        // Smooth rounded nose cap
        val f = stations.first()
        for (j in 0 until segs) {
            val a0 = j * step; val a1 = (j + 1) * step
            m.addTri(0f, f[1], f[0] + 0.14f, cos(a0) * f[2], f[1] + sin(a0) * f[3], f[0], cos(a1) * f[2], f[1] + sin(a1) * f[3], f[0], 0f, 0f, 1f, r, g, b)
        }
    }

    /** Smooth curved upper canopy windshield dome wrapping around helicopter front! */
    private fun addLoftedCanopyArc(
        m: MeshAccumulator,
        stations: Array<FloatArray>,
        segs: Int,
        r: Float, g: Float, b: Float
    ) {
        val aStart = 0.08f * PI.toFloat()
        val aEnd = 0.92f * PI.toFloat()
        val step = (aEnd - aStart) / segs
        for (i in 0 until stations.size - 1) {
            val z0 = stations[i][0]; val yc0 = stations[i][1]; val rx0 = stations[i][2]; val ry0 = stations[i][3]
            val z1 = stations[i + 1][0]; val yc1 = stations[i + 1][1]; val rx1 = stations[i + 1][2]; val ry1 = stations[i + 1][3]
            for (j in 0 until segs) {
                val a0 = aStart + j * step; val a1 = aStart + (j + 1) * step
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                m.addVertex(c0 * rx0, yc0 + s0 * ry0, z0, c0, s0, 0.35f, r, g, b, emissive = 0.08f)
                m.addVertex(c1 * rx0, yc0 + s1 * ry0, z0, c1, s1, 0.35f, r, g, b, emissive = 0.08f)
                m.addVertex(c1 * rx1, yc1 + s1 * ry1, z1, c1, s1, 0.25f, r, g, b, emissive = 0.08f)
                m.addVertex(c0 * rx0, yc0 + s0 * ry0, z0, c0, s0, 0.35f, r, g, b, emissive = 0.08f)
                m.addVertex(c1 * rx1, yc1 + s1 * ry1, z1, c1, s1, 0.25f, r, g, b, emissive = 0.08f)
                m.addVertex(c0 * rx1, yc1 + s0 * ry1, z1, c0, s0, 0.25f, r, g, b, emissive = 0.08f)
            }
        }
    }

    private fun addSlopedQuad(
        m: MeshAccumulator,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        r: Float, g: Float, b: Float
    ) {
        val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
        val vx = x3 - x0; val vy = y3 - y0; val vz = z3 - z0
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.001f)
        nx /= l; ny /= l; nz /= l
        if (ny < 0f) { nx = -nx; ny = -ny; nz = -nz }
        m.addQuad(x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, nx, ny, nz, r, g, b, emissive = 0.08f)
    }

    private fun addSideWindowQuad(
        m: MeshAccumulator,
        x: Float, zBack: Float, zFront: Float, zTopFront: Float,
        yBot: Float, yTop: Float, r: Float, g: Float, b: Float
    ) {
        val nx = if (x >= 0f) 1f else -1f
        if (x >= 0f) {
            m.addQuad(x, yBot, zFront, x, yBot, zBack, x, yTop, zBack, x, yTop, zTopFront, nx, 0.1f, 0f, r, g, b, emissive = 0.06f)
        } else {
            m.addQuad(x, yBot, zBack, x, yBot, zFront, x, yTop, zTopFront, x, yTop, zBack, nx, 0.1f, 0f, r, g, b, emissive = 0.06f)
        }
    }
}
