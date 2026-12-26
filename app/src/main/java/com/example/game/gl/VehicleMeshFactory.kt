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
        val m = MeshAccumulator(4800)
        val seg = 16
        val step = (2.0 * PI / seg).toFloat()
        val rOuter = 0.43f
        val rRim = 0.28f
        val w = 0.26f

        for (i in 0 until seg) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val s0 = sin(a0); val c0 = cos(a0)
            val s1 = sin(a1); val c1 = cos(a1)
            val ny = (s0 + s1) * 0.5f
            val nz = (c0 + c1) * 0.5f

            // Tire tread (dark rubber)
            m.addQuad(
                -w, s0 * rOuter, c0 * rOuter,
                w, s0 * rOuter, c0 * rOuter,
                w, s1 * rOuter, c1 * rOuter,
                -w, s1 * rOuter, c1 * rOuter,
                0f, ny, nz, 0.11f, 0.12f, 0.14f, 0f
            )
            // Outer & inner rubber sidewall rings
            m.addQuad(
                w, s0 * rRim, c0 * rRim,
                w, s0 * rOuter, c0 * rOuter,
                w, s1 * rOuter, c1 * rOuter,
                w, s1 * rRim, c1 * rRim,
                1f, 0f, 0f, 0.15f, 0.16f, 0.18f, 0f
            )
            m.addQuad(
                -w, s0 * rOuter, c0 * rOuter,
                -w, s0 * rRim, c0 * rRim,
                -w, s1 * rRim, c1 * rRim,
                -w, s1 * rOuter, c1 * rOuter,
                -1f, 0f, 0f, 0.15f, 0.16f, 0.18f, 0f
            )
            // Metallic recessed rim dish (alternating spoke shading for realistic spinning motion!)
            val spoke = i % 2 == 0
            val rc = if (spoke) 0.84f else 0.24f
            m.addTri(
                w - 0.03f, 0f, 0f,
                w - 0.01f, s0 * rRim, c0 * rRim,
                w - 0.01f, s1 * rRim, c1 * rRim,
                1f, 0f, 0f, rc, rc * 1.02f, rc * 1.06f, 0f
            )
            m.addTri(
                -w + 0.03f, 0f, 0f,
                -w + 0.01f, s1 * rRim, c1 * rRim,
                -w + 0.01f, s0 * rRim, c0 * rRim,
                -1f, 0f, 0f, rc, rc * 1.02f, rc * 1.06f, 0f
            )
        }
        // Center lug cap
        m.addBox(w - 0.01f, 0f, 0f, 0.06f, 0.12f, 0.12f, 0.72f, 0.75f, 0.80f)
        m.addBox(-w + 0.01f, 0f, 0f, 0.06f, 0.12f, 0.12f, 0.72f, 0.75f, 0.80f)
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
        // Rear diffuser & dual chrome exhaust tips
        trim.addBox(0f, 0.32f, -2.38f, hw * 1.65f, 0.18f, 0.18f, 0.10f, 0.11f, 0.13f)
        trim.addBox(-0.48f, 0.32f, -2.44f, 0.16f, 0.14f, 0.14f, 0.80f, 0.84f, 0.90f)
        trim.addBox(0.48f, 0.32f, -2.44f, 0.16f, 0.14f, 0.14f, 0.80f, 0.84f, 0.90f)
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

    /** Sculpted 3D Helicopter fuselage, canopy glass, landing skids, tail boom & weapon pods! (Spinning rotors drawn live!) */
    private fun buildHelicopter(isGunship: Boolean, isPolice: Boolean): VehicleMeshPair {
        val body = MeshAccumulator(6400)
        val trim = MeshAccumulator(5200)
        val glass = MeshAccumulator(2800)

        val hw = if (isGunship) 1.12f else 0.98f
        val profile = arrayOf(
            floatArrayOf(2.85f, 0.98f, 1.48f),  // sleek tapered nose
            floatArrayOf(1.90f, 0.88f, 2.38f),  // bubble cockpit crown
            floatArrayOf(-0.95f, 0.88f, 2.48f), // main turbine bay
            floatArrayOf(-2.05f, 1.28f, 2.15f)  // tail boom transition
        )
        addExtrudedProfile(body, profile, hw, 1f, 1f, 1f)

        // Tail boom & angled vertical stabilizer fin
        body.addBox(0f, 1.66f, -3.55f, 0.48f, 0.44f, 3.25f, 0.94f, 0.94f, 0.94f)
        body.addBox(0f, 2.25f, -4.95f, 0.18f, 1.45f, 0.82f, 0.90f, 0.90f, 0.90f)
        body.addBox(0f, 1.72f, -4.80f, 1.65f, 0.10f, 0.48f, 0.92f, 0.92f, 0.92f)

        // Police white accent belly or Gunship dark stub wings with dual rocket pods!
        if (isPolice) {
            trim.addBox(0f, 1.18f, 0.35f, hw * 2.04f, 0.44f, 2.2f, 0.95f, 0.97f, 1.0f)
        }
        if (isGunship) {
            // Stub wings & dual unguided rocket pods + nose turret housing
            trim.addBox(0f, 1.38f, 0.15f, 4.35f, 0.16f, 0.85f, 0.18f, 0.22f, 0.18f)
            trim.addBox(-1.95f, 1.16f, 0.35f, 0.56f, 0.52f, 1.45f, 0.12f, 0.14f, 0.12f)
            trim.addBox(1.95f, 1.16f, 0.35f, 0.56f, 0.52f, 1.45f, 0.12f, 0.14f, 0.12f)
            trim.addBox(0f, 0.78f, 2.38f, 0.44f, 0.32f, 0.65f, 0.10f, 0.11f, 0.13f)
        }

        // Tubular landing skids & cross-struts
        trim.addBox(-1.05f, 0.16f, 0.25f, 0.14f, 0.14f, 3.65f, 0.16f, 0.18f, 0.22f)
        trim.addBox(1.05f, 0.16f, 0.25f, 0.14f, 0.14f, 3.65f, 0.16f, 0.18f, 0.22f)
        trim.addBox(-0.88f, 0.55f, 1.05f, 0.12f, 0.78f, 0.12f, 0.18f, 0.20f, 0.24f)
        trim.addBox(0.88f, 0.55f, 1.05f, 0.12f, 0.78f, 0.12f, 0.18f, 0.20f, 0.24f)
        trim.addBox(-0.88f, 0.55f, -0.78f, 0.12f, 0.78f, 0.12f, 0.18f, 0.20f, 0.24f)
        trim.addBox(0.88f, 0.55f, -0.78f, 0.12f, 0.78f, 0.12f, 0.18f, 0.20f, 0.24f)
        // Rotor mast housing on top
        trim.addBox(0f, 2.74f, 0.12f, 0.36f, 0.62f, 0.36f, 0.14f, 0.16f, 0.18f)

        // Wrap-around glossy cockpit canopy windshield
        addSlopedQuad(
            glass,
            -hw * 0.88f, 1.46f, 2.78f,
            hw * 0.88f, 1.46f, 2.78f,
            hw * 0.80f, 2.34f, 1.88f,
            -hw * 0.80f, 2.34f, 1.88f,
            0.08f, 0.20f, 0.34f
        )
        addSideWindowQuad(glass, hw * 0.98f, -0.25f, 2.05f, 1.65f, 1.38f, 2.26f, 0.08f, 0.18f, 0.30f)
        addSideWindowQuad(glass, -hw * 0.98f, -0.25f, 2.05f, 1.65f, 1.38f, 2.26f, 0.08f, 0.18f, 0.30f)

        return VehicleMeshPair(body.build(), trim.build(), glass.build())
    }

    private fun addWheelWells(trim: MeshAccumulator, hw: Float, zFront: Float, zRear: Float) {
        for (z in floatArrayOf(zFront, zRear)) {
            trim.addBox(-hw * 0.93f, 0.44f, z, 0.20f, 0.52f, 0.98f, 0.06f, 0.07f, 0.09f)
            trim.addBox(hw * 0.93f, 0.44f, z, 0.20f, 0.52f, 0.98f, 0.06f, 0.07f, 0.09f)
        }
    }

    /** Extrudes a closed side profile [(z, yBot, yTop)] across [-hw, +hw] with accurate smooth-facing normals! */
    private fun addExtrudedProfile(
        m: MeshAccumulator,
        profile: Array<FloatArray>,
        hw: Float,
        r: Float, g: Float, b: Float
    ) {
        for (i in 0 until profile.size - 1) {
            val z0 = profile[i][0]; val yb0 = profile[i][1]; val yt0 = profile[i][2]
            val z1 = profile[i + 1][0]; val yb1 = profile[i + 1][1]; val yt1 = profile[i + 1][2]

            // Top sloped deck face
            val dz = z1 - z0
            val dy = yt1 - yt0
            val len = sqrt(dz * dz + dy * dy).coerceAtLeast(0.001f)
            val tny = -dz / len
            val tnz = dy / len
            // Normalize upward
            val ny = if (tny >= 0f) tny else -tny
            val nz = if (tny >= 0f) tnz else -tnz
            m.addQuad(
                -hw, yt0, z0,
                -hw, yt1, z1,
                hw, yt1, z1,
                hw, yt0, z0,
                0f, ny, nz, r, g, b
            )

            // Bottom underbody
            m.addQuad(
                -hw, yb1, z1,
                -hw, yb0, z0,
                hw, yb0, z0,
                hw, yb1, z1,
                0f, -1f, 0f, r * 0.5f, g * 0.5f, b * 0.5f
            )

            // +X right side panel
            m.addQuad(
                hw, yb0, z0,
                hw, yb1, z1,
                hw, yt1, z1,
                hw, yt0, z0,
                1f, 0f, 0f, r * 0.94f, g * 0.94f, b * 0.94f
            )

            // -X left side panel
            m.addQuad(
                -hw, yb1, z1,
                -hw, yb0, z0,
                -hw, yt0, z0,
                -hw, yt1, z1,
                -1f, 0f, 0f, r * 0.94f, g * 0.94f, b * 0.94f
            )
        }
        // Front cap (+Z)
        val f = profile.first()
        m.addQuad(-hw, f[1], f[0], hw, f[1], f[0], hw, f[2], f[0], -hw, f[2], f[0], 0f, 0f, 1f, r, g, b)
        // Rear cap (-Z)
        val bk = profile.last()
        m.addQuad(hw, bk[1], bk[0], -hw, bk[1], bk[0], -hw, bk[2], bk[0], hw, bk[2], bk[0], 0f, 0f, -1f, r * 0.88f, g * 0.88f, b * 0.88f)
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
