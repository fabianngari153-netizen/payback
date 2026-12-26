package com.example.game.gl

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import com.example.game.*
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class CityGLRenderer(
    private val sim: CitySimulation,
    private val onHudUpdate: (HudSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    // Main PBR-inspired textured Blinn-Phong + Fresnel shader program
    private var program = 0
    private var uMvpHandle = 0
    private var uModelHandle = 0
    private var uColorTintHandle = 0
    private var uSunDirHandle = 0
    private var uSunColorHandle = 0
    private var uSkyColorHandle = 0
    private var uGroundColorHandle = 0
    private var uFogColorHandle = 0
    private var uFogRangeHandle = 0
    private var uEmissiveBoostHandle = 0
    private var uAlphaHandle = 0
    private var uCamPosHandle = 0
    private var uSpecPowerHandle = 0
    private var uSpecStrengthHandle = 0
    private var uFresnelStrengthHandle = 0
    private var uUvOffsetHandle = 0
    private var uTexHandle = 0
    private var uUseTexAlphaGlowHandle = 0

    private var aPosHandle = 0
    private var aNormHandle = 0
    private var aColorHandle = 0
    private var aUvHandle = 0
    private var aEmissiveHandle = 0

    // Dedicated atmospheric Sky Dome shader program
    private var skyProgram = 0
    private var uSkyMvpHandle = 0
    private var uSkyHorizonHandle = 0
    private var uSkyZenithHandle = 0
    private var uSkySunGlowHandle = 0
    private var uSkySunDirHandle = 0
    private var aSkyPosHandle = 0
    private var aSkyUvHandle = 0

    // Procedural GPU textures & meshes
    private lateinit var textures: ProceduralTextures
    private lateinit var cityBatches: CityRenderBatches
    private lateinit var vehicleMeshes: Map<VehicleKind, VehicleMeshPair>
    private lateinit var wheelMesh: GpuMesh
    private lateinit var boxMesh: GpuMesh
    private lateinit var sphereMesh: GpuMesh
    private lateinit var capsuleMesh: GpuMesh
    private lateinit var cylinderZMesh: GpuMesh
    private lateinit var shadowMesh: GpuMesh
    private lateinit var ringMesh: GpuMesh
    private lateinit var lightConeMesh: GpuMesh
    private lateinit var skyDomeMesh: GpuMesh

    // Reusable matrices (zero GC churn inside onDrawFrame!)
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val childMatrix = FloatArray(16)
    private val subMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var aspectRatio = 1.6f
    private var lastFrameNanos = 0L
    private var hudEmitAccum = 0f
    private var initStage = 0

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        initStage = 0
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        program = createProgram(WORLD_VS, WORLD_FS)
        uMvpHandle = GLES20.glGetUniformLocation(program, "uMVP")
        uModelHandle = GLES20.glGetUniformLocation(program, "uModel")
        uColorTintHandle = GLES20.glGetUniformLocation(program, "uColorTint")
        uSunDirHandle = GLES20.glGetUniformLocation(program, "uSunDir")
        uSunColorHandle = GLES20.glGetUniformLocation(program, "uSunColor")
        uSkyColorHandle = GLES20.glGetUniformLocation(program, "uSkyColor")
        uGroundColorHandle = GLES20.glGetUniformLocation(program, "uGroundColor")
        uFogColorHandle = GLES20.glGetUniformLocation(program, "uFogColor")
        uFogRangeHandle = GLES20.glGetUniformLocation(program, "uFogRange")
        uEmissiveBoostHandle = GLES20.glGetUniformLocation(program, "uEmissiveBoost")
        uAlphaHandle = GLES20.glGetUniformLocation(program, "uAlpha")
        uCamPosHandle = GLES20.glGetUniformLocation(program, "uCamPos")
        uSpecPowerHandle = GLES20.glGetUniformLocation(program, "uSpecPower")
        uSpecStrengthHandle = GLES20.glGetUniformLocation(program, "uSpecStrength")
        uFresnelStrengthHandle = GLES20.glGetUniformLocation(program, "uFresnelStrength")
        uUvOffsetHandle = GLES20.glGetUniformLocation(program, "uUvOffset")
        uTexHandle = GLES20.glGetUniformLocation(program, "uTex")
        uUseTexAlphaGlowHandle = GLES20.glGetUniformLocation(program, "uUseTexAlphaGlow")

        aPosHandle = GLES20.glGetAttribLocation(program, "aPos")
        aNormHandle = GLES20.glGetAttribLocation(program, "aNormal")
        aColorHandle = GLES20.glGetAttribLocation(program, "aColor")
        aUvHandle = GLES20.glGetAttribLocation(program, "aUv")
        aEmissiveHandle = GLES20.glGetAttribLocation(program, "aEmissive")

        skyProgram = createProgram(SKY_VS, SKY_FS)
        uSkyMvpHandle = GLES20.glGetUniformLocation(skyProgram, "uMVP")
        uSkyHorizonHandle = GLES20.glGetUniformLocation(skyProgram, "uHorizon")
        uSkyZenithHandle = GLES20.glGetUniformLocation(skyProgram, "uZenith")
        uSkySunGlowHandle = GLES20.glGetUniformLocation(skyProgram, "uSunGlow")
        uSkySunDirHandle = GLES20.glGetUniformLocation(skyProgram, "uSunDir")
        aSkyPosHandle = GLES20.glGetAttribLocation(skyProgram, "aPos")
        aSkyUvHandle = GLES20.glGetAttribLocation(skyProgram, "aUv")

        // Build only lightweight primitives up front so Frame 1 swaps well under 1000ms
        boxMesh = MeshBuilder.buildUnitBox()
        shadowMesh = MeshBuilder.buildShadowDisc()
        ringMesh = MeshBuilder.buildRing()
        lightConeMesh = MeshBuilder.buildLightCone()
        skyDomeMesh = MeshBuilder.buildSkyDome()

        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspectRatio = (width.toFloat() / height.coerceAtLeast(1).toFloat()).coerceIn(0.4f, 3.0f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastFrameNanos = now

        if (initStage >= 4) {
            sim.step(dt)

            hudEmitAccum += dt
            if (hudEmitAccum >= 0.04f) {
                hudEmitAccum = 0f
                onHudUpdate(sim.buildHudSnapshot())
            }
        }

        val tod = sim.timeOfDay
        val horizonR: Float; val horizonG: Float; val horizonB: Float
        val zenithR: Float; val zenithG: Float; val zenithB: Float
        val sunGlowR: Float; val sunGlowG: Float; val sunGlowB: Float
        val sunX: Float; val sunY: Float; val sunZ: Float
        val sunR: Float; val sunG: Float; val sunB: Float
        val skyAmbR: Float; val skyAmbG: Float; val skyAmbB: Float
        val gndAmbR: Float; val gndAmbG: Float; val gndAmbB: Float
        val emissiveBoost: Float

        when (tod) {
            TimeOfDay.SUNSET -> {
                horizonR = 0.96f; horizonG = 0.50f; horizonB = 0.30f
                zenithR = 0.16f; zenithG = 0.22f; zenithB = 0.44f
                sunGlowR = 1.00f; sunGlowG = 0.78f; sunGlowB = 0.36f
                sunX = -0.58f; sunY = 0.24f; sunZ = 0.78f
                sunR = 1.00f; sunG = 0.74f; sunB = 0.46f
                skyAmbR = 0.52f; skyAmbG = 0.38f; skyAmbB = 0.56f
                gndAmbR = 0.26f; gndAmbG = 0.20f; gndAmbB = 0.22f
                emissiveBoost = 1.05f
            }
            TimeOfDay.DAY -> {
                horizonR = 0.72f; horizonG = 0.86f; horizonB = 0.98f
                zenithR = 0.18f; zenithG = 0.46f; zenithB = 0.86f
                sunGlowR = 1.00f; sunGlowG = 0.96f; sunGlowB = 0.82f
                sunX = 0.42f; sunY = 0.78f; sunZ = 0.46f
                sunR = 1.00f; sunG = 0.98f; sunB = 0.90f
                skyAmbR = 0.50f; skyAmbG = 0.64f; skyAmbB = 0.84f
                gndAmbR = 0.28f; gndAmbG = 0.30f; gndAmbB = 0.28f
                emissiveBoost = 0.28f
            }
            TimeOfDay.NIGHT -> {
                horizonR = 0.08f; horizonG = 0.12f; horizonB = 0.24f
                zenithR = 0.02f; zenithG = 0.03f; zenithB = 0.09f
                sunGlowR = 0.56f; sunGlowG = 0.72f; sunGlowB = 1.00f
                sunX = -0.32f; sunY = 0.52f; sunZ = -0.78f
                sunR = 0.34f; sunG = 0.48f; sunB = 0.82f
                skyAmbR = 0.13f; skyAmbG = 0.17f; skyAmbB = 0.34f
                gndAmbR = 0.07f; gndAmbG = 0.08f; gndAmbB = 0.13f
                emissiveBoost = 1.75f
            }
        }

        // Normalize sun vector
        val sunLen = kotlin.math.sqrt(sunX * sunX + sunY * sunY + sunZ * sunZ)
        val nSunX = sunX / sunLen
        val nSunY = sunY / sunLen
        val nSunZ = sunZ / sunLen

        GLES20.glClearColor(horizonR, horizonG, horizonB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val verticalFov = if (aspectRatio < 0.85f) (sim.camFov + 14f).coerceAtMost(84f) else sim.camFov
        Matrix.perspectiveM(projMatrix, 0, verticalFov, aspectRatio, 0.8f, 480f)
        Matrix.setLookAtM(
            viewMatrix, 0,
            sim.camX, sim.camY, sim.camZ,
            sim.camLookX, sim.camLookY, sim.camLookZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // === PASS 1: Realistic Atmospheric Sky Dome + Sun Halo ===
        drawSkyDome(
            horizonR, horizonG, horizonB,
            zenithR, zenithG, zenithB,
            sunGlowR, sunGlowG, sunGlowB,
            nSunX, nSunY, nSunZ
        )

        // Stage heavy GPU texture & geometry uploads across frames after Frame 1 swaps
        if (initStage < 4) {
            when (initStage) {
                0 -> initStage = 1
                1 -> {
                    textures = ProceduralTextures.generateAll()
                    initStage = 2
                }
                2 -> {
                    cityBatches = MeshBuilder.buildCityBatches(sim.world)
                    initStage = 3
                }
                3 -> {
                    vehicleMeshes = VehicleMeshFactory.buildAll()
                    wheelMesh = VehicleMeshFactory.buildWheel()
                    sphereMesh = MeshBuilder.buildSphere(stacks = 8, slices = 12)
                    capsuleMesh = MeshBuilder.buildCapsuleY(stacks = 6, slices = 10)
                    cylinderZMesh = MeshBuilder.buildCylinderZ(segments = 12)
                    lastFrameNanos = System.nanoTime()
                    initStage = 4
                }
            }
            return
        }

        // === PASS 2: Textured Blinn-Phong + Fresnel World ===
        GLES20.glUseProgram(program)
        GLES20.glUniform3f(uSunDirHandle, nSunX, nSunY, nSunZ)
        GLES20.glUniform3f(uSunColorHandle, sunR, sunG, sunB)
        GLES20.glUniform3f(uSkyColorHandle, skyAmbR, skyAmbG, skyAmbB)
        GLES20.glUniform3f(uGroundColorHandle, gndAmbR, gndAmbG, gndAmbB)
        GLES20.glUniform3f(uFogColorHandle, horizonR, horizonG, horizonB)
        GLES20.glUniform2f(uFogRangeHandle, 85f, 290f)
        GLES20.glUniform3f(uCamPosHandle, sim.camX, sim.camY, sim.camZ)
        GLES20.glUniform1f(uEmissiveBoostHandle, emissiveBoost)
        GLES20.glUniform1f(uAlphaHandle, 1f)
        GLES20.glUniform2f(uUvOffsetHandle, 0f, 0f)
        GLES20.glUniform1f(uUseTexAlphaGlowHandle, 0f)
        GLES20.glUniform1i(uTexHandle, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)

        Matrix.setIdentityM(modelMatrix, 0)

        // Grass lawn
        setMaterial(textures.grassTex, specPower = 12f, specStrength = 0.04f, fresnel = 0f)
        drawMesh(cityBatches.grassMesh, 1f, 1f, 1f)

        // Beach sand
        setMaterial(textures.sandTex, specPower = 18f, specStrength = 0.08f, fresnel = 0f)
        drawMesh(cityBatches.sandMesh, 1f, 1f, 1f)

        // Asphalt tarmac (slight wet sunset/night sheen!)
        val asphaltSpec = if (tod == TimeOfDay.DAY) 0.14f else 0.34f
        setMaterial(textures.asphaltTex, specPower = 32f, specStrength = asphaltSpec, fresnel = 0.08f)
        drawMesh(cityBatches.asphaltMesh, 1f, 1f, 1f)

        // Concrete sidewalks
        setMaterial(textures.sidewalkTex, specPower = 16f, specStrength = 0.10f, fresnel = 0.04f)
        drawMesh(cityBatches.sidewalkMesh, 1f, 1f, 1f)

        // Glass curtain-wall skyscrapers (reflective specular + glowing interior offices!)
        setMaterial(textures.glassBuildingTex, specPower = 48f, specStrength = 0.65f, fresnel = 0.32f, alphaGlow = if (tod == TimeOfDay.DAY) 0.05f else 0.85f)
        drawMesh(cityBatches.glassTowersMesh, 1f, 1f, 1f)

        // Masonry mid-rise & residential buildings
        setMaterial(textures.brickBuildingTex, specPower = 18f, specStrength = 0.14f, fresnel = 0.05f)
        drawMesh(cityBatches.brickBuildingsMesh, 1f, 1f, 1f)

        // City details (stripes, crosswalks, traffic lights, benches, hydrants, pier, trees, lamps, garage, ramps)
        setMaterial(textures.whiteTex, specPower = 24f, specStrength = 0.16f, fresnel = 0.06f)
        drawMesh(cityBatches.detailsMesh, 1f, 1f, 1f)

        // Shimmering animated coastal ocean with live UV wave scroll & sun-glitter specular!
        GLES20.glUniform2f(uUvOffsetHandle, sim.worldTime * 0.06f, sim.worldTime * 0.04f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, sin(sim.worldTime * 1.3f) * 0.18f, 0f)
        setMaterial(textures.waterTex, specPower = 96f, specStrength = 0.92f, fresnel = 0.42f)
        drawMesh(cityBatches.oceanMesh, 1f, 1f, 1f)
        GLES20.glUniform2f(uUvOffsetHandle, 0f, 0f)

        // Animated Coastal Sailboats gently bobbing off the pier!
        setMaterial(textures.whiteTex, specPower = 38f, specStrength = 0.45f, fresnel = 0.18f)
        drawSailboat(48f + sin(sim.worldTime * 0.12f) * 26f, 192f, 1.57f, 1f, 1f, 1f)
        drawSailboat(-38f + cos(sim.worldTime * 0.10f) * 18f, 212f, -0.35f, 0.96f, 0.44f, 0.24f)

        synchronized(sim.stateLock) {
            // Draw fading rubber tire skid marks on the asphalt!
            setMaterial(textures.whiteTex, specPower = 12f, specStrength = 0.18f, fresnel = 0f)
            for (sm in sim.skidMarks) {
                val a = (sm.life / 9f).coerceIn(0f, 1f) * 0.56f
                GLES20.glUniform1f(uAlphaHandle, a)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, sm.x, sm.y, sm.z)
                Matrix.rotateM(modelMatrix, 0, Math.toDegrees(sm.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, 0.36f, 0.02f, 0.96f)
                drawMesh(boxMesh, 0.05f, 0.05f, 0.07f, 0f)
            }
            GLES20.glUniform1f(uAlphaHandle, 1f)

            // Draw Smashable Crates
            setMaterial(textures.whiteTex, specPower = 20f, specStrength = 0.20f, fresnel = 0.05f)
            for (c in sim.crates) {
                if (!c.intact) continue
                val baseY = sim.world.getGroundHeightAt(c.x, c.z)
                drawDirectionalShadow(c.x, baseY + 0.03f, c.z, 1.25f, nSunX, nSunZ)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, c.x, baseY + 0.85f, c.z)
                Matrix.rotateM(modelMatrix, 0, (sim.worldTime * 18f) % 360f, 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, 1.65f, 1.65f, 1.65f)
                if (c.isHazard) {
                    drawMesh(boxMesh, 1.0f, 0.32f, 0.12f, 0.48f)
                } else {
                    drawMesh(boxMesh, 0.78f, 0.56f, 0.24f, 0.06f)
                }
            }

            // Draw Glowing Collectibles
            for (pk in sim.pickups) {
                if (!pk.active) continue
                val bob = sin(pk.bobPhase) * 0.40f
                val baseY = sim.world.getGroundHeightAt(pk.x, pk.z)
                drawDirectionalShadow(pk.x, baseY + 0.03f, pk.z, 0.9f, nSunX, nSunZ)
                val (pr, pg, pb) = when (pk.kind) {
                    PickupKind.CASH -> Triple(0.18f, 0.96f, 0.50f)
                    PickupKind.NITRO -> Triple(0.05f, 0.90f, 1.00f)
                    PickupKind.REPAIR -> Triple(0.32f, 1.00f, 0.60f)
                    PickupKind.STAR -> Triple(1.00f, 0.82f, 0.14f)
                }
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, pk.x, baseY + 1.55f + bob, pk.z)
                Matrix.rotateM(modelMatrix, 0, sim.worldTime * 110f, 0f, 1f, 0f)
                Matrix.rotateM(modelMatrix, 0, 35f, 1f, 0f, 1f)
                Matrix.scaleM(modelMatrix, 0, 1.05f, 1.05f, 1.05f)
                drawMesh(boxMesh, pr, pg, pb, 1.5f)
            }

            // Draw Active Race Checkpoint Arch / Sky Pillar
            if (sim.gameMode == GameMode.RACE && sim.world.raceCheckpoints.isNotEmpty()) {
                val cp = sim.world.raceCheckpoints[sim.activeCheckpointIdx % sim.world.raceCheckpoints.size]
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, cp.x, CityConfig.STRIPE_Y + 0.08f, cp.z)
                val pulse = 1f + sin(sim.worldTime * 6f) * 0.10f
                Matrix.scaleM(modelMatrix, 0, cp.radius * pulse, 1f, cp.radius * pulse)
                GLES20.glUniform1f(uAlphaHandle, 0.86f)
                drawMesh(ringMesh, 1.0f, 0.82f, 0.12f, 1.8f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, cp.x, 18f, cp.z)
                Matrix.scaleM(modelMatrix, 0, 2.8f, 36f, 2.8f)
                GLES20.glUniform1f(uAlphaHandle, 0.22f)
                drawMesh(boxMesh, 1.0f, 0.86f, 0.18f, 2.0f)
                GLES20.glUniform1f(uAlphaHandle, 1f)
            }

            // Draw Kingpin Golden Crown Beacon (or floating crown above player when held!)
            if (sim.gameMode == GameMode.KINGPIN) {
                val pulse = 1f + sin(sim.worldTime * 6f) * 0.12f
                if (!sim.crownHeldByPlayer) {
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, sim.crownX, CityConfig.STRIPE_Y + 0.10f, sim.crownZ)
                    Matrix.scaleM(modelMatrix, 0, 6.2f * pulse, 1f, 6.2f * pulse)
                    GLES20.glUniform1f(uAlphaHandle, 0.85f)
                    drawMesh(ringMesh, 1.0f, 0.84f, 0.12f, 2.0f)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, sim.crownX, 16f, sim.crownZ)
                    Matrix.scaleM(modelMatrix, 0, 2.2f, 32f, 2.2f)
                    GLES20.glUniform1f(uAlphaHandle, 0.22f)
                    drawMesh(boxMesh, 1.0f, 0.84f, 0.12f, 2.0f)
                    GLES20.glUniform1f(uAlphaHandle, 1f)
                }
                Matrix.setIdentityM(modelMatrix, 0)
                val crownY = if (sim.crownHeldByPlayer) sim.player.y + 3.2f else 2.2f + sin(sim.worldTime * 4f) * 0.4f
                Matrix.translateM(modelMatrix, 0, sim.crownX, crownY, sim.crownZ)
                Matrix.rotateM(modelMatrix, 0, sim.worldTime * 110f, 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, 1.35f, 0.9f, 1.35f)
                drawMesh(boxMesh, 1.0f, 0.86f, 0.14f, 2.2f)
            }

            // Draw Capture The Swag Bag + Cyan Home Drop Zone!
            if (sim.gameMode == GameMode.SWAG) {
                val pulse = 1f + sin(sim.worldTime * 5f) * 0.10f
                // Home Drop Zone (cyan glowing ring + low beacon)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, sim.swagBaseX, CityConfig.STRIPE_Y + 0.10f, sim.swagBaseZ)
                Matrix.scaleM(modelMatrix, 0, 9.5f * pulse, 1f, 9.5f * pulse)
                GLES20.glUniform1f(uAlphaHandle, 0.78f)
                drawMesh(ringMesh, 0.0f, 0.92f, 1.0f, 2.0f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, sim.swagBaseX, 14f, sim.swagBaseZ)
                Matrix.scaleM(modelMatrix, 0, 2.4f, 28f, 2.4f)
                GLES20.glUniform1f(uAlphaHandle, if (sim.carryingSwag) 0.28f else 0.12f)
                drawMesh(boxMesh, 0.0f, 0.92f, 1.0f, 2.0f)
                GLES20.glUniform1f(uAlphaHandle, 1f)

                // Emerald Vault Swag Bag
                if (!sim.carryingSwag) {
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, sim.swagX, CityConfig.STRIPE_Y + 0.10f, sim.swagZ)
                    Matrix.scaleM(modelMatrix, 0, 6.0f * pulse, 1f, 6.0f * pulse)
                    GLES20.glUniform1f(uAlphaHandle, 0.82f)
                    drawMesh(ringMesh, 0.18f, 0.96f, 0.50f, 2.0f)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, sim.swagX, 15f, sim.swagZ)
                    Matrix.scaleM(modelMatrix, 0, 2.0f, 30f, 2.0f)
                    GLES20.glUniform1f(uAlphaHandle, 0.22f)
                    drawMesh(boxMesh, 0.18f, 0.96f, 0.50f, 2.0f)
                    GLES20.glUniform1f(uAlphaHandle, 1f)
                }
                Matrix.setIdentityM(modelMatrix, 0)
                val bagY = if (sim.carryingSwag) sim.player.y + 3.0f else 1.8f + sin(sim.worldTime * 4.5f) * 0.35f
                Matrix.translateM(modelMatrix, 0, sim.swagX, bagY, sim.swagZ)
                Matrix.rotateM(modelMatrix, 0, sim.worldTime * 100f, 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, 1.25f, 1.0f, 1.25f)
                drawMesh(boxMesh, 0.18f, 0.98f, 0.52f, 2.2f)
            }

            // Draw Knockout Brawl target rings hovering above rival bots
            if (sim.gameMode == GameMode.BRAWL) {
                for (v in sim.vehicles) {
                    if (v.role != VehicleRole.BRAWL_BOT) continue
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, v.x, v.y + 3.2f, v.z)
                    Matrix.scaleM(modelMatrix, 0, 1.7f, 1f, 1.7f)
                    GLES20.glUniform1f(uAlphaHandle, 0.85f)
                    drawMesh(ringMesh, 1.0f, 0.18f, 0.56f, 2.0f)
                }
                GLES20.glUniform1f(uAlphaHandle, 1f)
            }

            // Draw Turf Wars (Conquest) glowing capture zones A, B, C!
            if (sim.gameMode == GameMode.CONQUEST) {
                val pulse = 1f + sin(sim.worldTime * 4.5f) * 0.08f
                for (tz in sim.turfZones) {
                    val zr: Float; val zg: Float; val zb: Float
                    if (tz.captured) {
                        zr = 0.0f; zg = 0.94f; zb = 0.58f
                    } else if (tz.progress > 0.05f) {
                        zr = 1.0f; zg = 0.82f; zb = 0.14f
                    } else {
                        zr = 0.0f; zg = 0.86f; zb = 1.0f
                    }
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, tz.x, CityConfig.STRIPE_Y + 0.11f, tz.z)
                    Matrix.scaleM(modelMatrix, 0, 10.5f * pulse, 1f, 10.5f * pulse)
                    GLES20.glUniform1f(uAlphaHandle, 0.86f)
                    drawMesh(ringMesh, zr, zg, zb, 2.0f)

                    // Inner progress ring filling as player holds the zone
                    if (!tz.captured && tz.progress > 0.02f) {
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, tz.x, CityConfig.STRIPE_Y + 0.14f, tz.z)
                        val prScale = 10.5f * tz.progress.coerceIn(0.05f, 1f)
                        Matrix.scaleM(modelMatrix, 0, prScale, 1f, prScale)
                        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.shadowTex)
                        GLES20.glUniform1f(uAlphaHandle, 0.52f)
                        drawMesh(shadowMesh, 1.0f, 0.86f, 0.16f, 2.2f)
                        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.whiteTex)
                    }

                    // Towering translucent sky beacon
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, tz.x, 16f, tz.z)
                    Matrix.scaleM(modelMatrix, 0, 2.4f, 32f, 2.4f)
                    GLES20.glUniform1f(uAlphaHandle, if (tz.captured) 0.10f else 0.22f)
                    drawMesh(boxMesh, zr, zg, zb, 2.0f)
                }
                GLES20.glUniform1f(uAlphaHandle, 1f)
            }

            // Draw ALL Realistic Sculpted 3D Vehicles with clear-coat specular, Fresnel, glass & light cones!
            for (v in sim.vehicles) {
                if (v.destroyed) continue
                drawRealisticVehicle(v, tod, nSunX, nSunZ)
            }

            // Draw Detailed Articulated 3D Humans!
            setMaterial(textures.whiteTex, specPower = 18f, specStrength = 0.14f, fresnel = 0.14f)
            for (p in sim.pedestrians) {
                drawDetailedPerson(
                    id = p.id,
                    x = p.x, y = p.y, z = p.z, yaw = p.yaw,
                    walkPhase = p.walkPhase,
                    moving = p.state == PedState.WALK || p.state == PedState.FLEE,
                    sprinting = p.state == PedState.FLEE,
                    spinAngle = p.spinAngle,
                    shirtR = p.shirtR, shirtG = p.shirtG, shirtB = p.shirtB,
                    pantsR = p.pantsR, pantsG = p.pantsG, pantsB = p.pantsB,
                    skinR = p.skinR, skinG = p.skinG, skinB = p.skinB,
                    hairR = p.hairR, hairG = p.hairG, hairB = p.hairB,
                    sunX = nSunX, sunZ = nSunZ
                )
            }

            // Draw Player character when on foot
            if (sim.player.inVehicleId == null) {
                val p = sim.player
                val spd = hypot(p.vx, p.vz)
                drawDetailedPerson(
                    id = 999,
                    x = p.x, y = p.y, z = p.z, yaw = p.yaw,
                    walkPhase = p.walkPhase,
                    moving = spd > 0.6f,
                    sprinting = spd > 7f,
                    spinAngle = 0f,
                    shirtR = sim.paintOption.r, shirtG = sim.paintOption.g, shirtB = sim.paintOption.b,
                    pantsR = 0.14f, pantsG = 0.18f, pantsB = 0.28f,
                    skinR = 0.90f, skinG = 0.72f, skinB = 0.56f,
                    hairR = 0.10f, hairG = 0.08f, hairB = 0.07f,
                    sunX = nSunX, sunZ = nSunZ
                )
            }

            // Draw Distinct Smooth Glowing Projectiles (Plasma Spheres, Cylindrical Rockets, EMP Orbs)
            for (pr in sim.projectiles) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, pr.x, pr.y, pr.z)
                when (pr.kind) {
                    ProjectileKind.ROCKET -> {
                        val yawDeg = Math.toDegrees(kotlin.math.atan2(pr.vx.toDouble(), pr.vz.toDouble())).toFloat()
                        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
                        Matrix.scaleM(modelMatrix, 0, 0.34f, 0.34f, 1.95f)
                        drawMesh(cylinderZMesh, 0.72f, 0.74f, 0.78f, 0.25f)
                        Matrix.translateM(modelMatrix, 0, 0f, 0f, -0.58f)
                        Matrix.scaleM(modelMatrix, 0, 1.25f, 1.25f, 0.42f)
                        drawMesh(sphereMesh, 1.0f, 0.56f, 0.16f, 3.0f)
                    }
                    ProjectileKind.EMP_ORB -> {
                        val pulseSc = 0.88f + sin(sim.worldTime * 24f) * 0.16f
                        Matrix.scaleM(modelMatrix, 0, pulseSc, pulseSc, pulseSc)
                        drawMesh(sphereMesh, 0.68f, 0.46f, 1.0f, 2.6f)
                    }
                    else -> {
                        Matrix.scaleM(modelMatrix, 0, 0.56f, 0.56f, 0.56f)
                        drawMesh(sphereMesh, 0.08f, 0.92f, 1.0f, 2.2f)
                    }
                }
            }
            GLES20.glUniform1f(uEmissiveBoostHandle, emissiveBoost)

            // Draw Shockwave Rings
            for (sw in sim.shockwaves) {
                val alpha = (sw.life / sw.maxLife).coerceIn(0f, 1f)
                GLES20.glUniform1f(uAlphaHandle, alpha * 0.85f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, sw.x, sw.y, sw.z)
                Matrix.scaleM(modelMatrix, 0, sw.radius, 1f, sw.radius)
                drawMesh(ringMesh, sw.r, sw.g, sw.b, 2.0f)
            }

            // Draw Smooth Volumetric Smoke/Fire/Debris Particles (ZERO square cubes!)
            for (pt in sim.particles) {
                val a = (pt.life / pt.maxLife).coerceIn(0f, 1f)
                GLES20.glUniform1f(uAlphaHandle, if (pt.additive) a * 0.92f else a * 0.56f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, pt.x, pt.y, pt.z)
                val sc = pt.size * (0.45f + (1f - a) * 0.95f)
                Matrix.scaleM(modelMatrix, 0, sc, sc, sc)
                drawMesh(sphereMesh, pt.r, pt.g, pt.b, if (pt.additive) 2.2f else 0.02f)
            }
            GLES20.glUniform1f(uAlphaHandle, 1f)
        }
    }

    private fun drawSkyDome(
        hr: Float, hg: Float, hb: Float,
        zr: Float, zg: Float, zb: Float,
        sr: Float, sg: Float, sb: Float,
        sunX: Float, sunY: Float, sunZ: Float
    ) {
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(skyProgram)
        Matrix.setIdentityM(modelMatrix, 0)
        // Center sky dome on camera so it sits at infinite distance
        Matrix.translateM(modelMatrix, 0, sim.camX, sim.camY - 25f, sim.camZ)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uSkyMvpHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniform3f(uSkyHorizonHandle, hr, hg, hb)
        GLES20.glUniform3f(uSkyZenithHandle, zr, zg, zb)
        GLES20.glUniform3f(uSkySunGlowHandle, sr, sg, sb)
        GLES20.glUniform3f(uSkySunDirHandle, sunX, sunY, sunZ)

        val buf = skyDomeMesh.vertexBuffer
        val stride = 12 * 4
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aSkyPosHandle)
        GLES20.glVertexAttribPointer(aSkyPosHandle, 3, GLES20.GL_FLOAT, false, stride, buf)
        buf.position(9)
        GLES20.glEnableVertexAttribArray(aSkyUvHandle)
        GLES20.glVertexAttribPointer(aSkyUvHandle, 2, GLES20.GL_FLOAT, false, stride, buf)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, skyDomeMesh.vertexCount)
        GLES20.glDepthMask(true)
    }

    private fun drawSailboat(x: Float, z: Float, yaw: Float, sailR: Float, sailG: Float, sailB: Float) {
        val bob = sin(sim.worldTime * 1.6f + x) * 0.25f
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, CityConfig.WATER_Y + 0.55f + bob, z)
        Matrix.rotateM(modelMatrix, 0, Math.toDegrees(yaw.toDouble()).toFloat(), 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, sin(sim.worldTime * 1.2f + z) * 3.5f, 0f, 0f, 1f)
        // Hull & cabin
        drawChildBox(0f, 0.25f, 0f, 2.8f, 1.0f, 7.6f, 0.94f, 0.96f, 0.98f)
        drawChildBox(0f, 0.95f, -0.6f, 1.9f, 0.72f, 2.8f, 0.14f, 0.24f, 0.36f)
        // Mast & billowing triangular-look sail
        drawChildBox(0f, 4.4f, 0.4f, 0.18f, 7.8f, 0.18f, 0.76f, 0.78f, 0.84f)
        drawChildBox(0.25f, 4.6f, -1.0f, 0.10f, 5.2f, 2.8f, sailR, sailG, sailB, 0.08f)
    }

    private fun drawDirectionalShadow(x: Float, y: Float, z: Float, radius: Float, sunX: Float, sunZ: Float) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.shadowTex)
        GLES20.glUniform1f(uAlphaHandle, 0.56f)
        Matrix.setIdentityM(modelMatrix, 0)
        // Slightly offset soft radial ambient-occlusion shadow away from sun!
        Matrix.translateM(modelMatrix, 0, x - sunX * 0.45f, y, z - sunZ * 0.45f)
        Matrix.scaleM(modelMatrix, 0, radius * 1.18f, 1f, radius * 1.26f)
        drawMesh(shadowMesh, 0.04f, 0.05f, 0.08f, 0f)
        GLES20.glUniform1f(uAlphaHandle, 1f)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.whiteTex)
    }

    /** Draws sculpted contoured 3D vehicle with clear-coat paint specular, dark trim, glossy glass, light cones & siren bounce! */
    private fun drawRealisticVehicle(v: Vehicle, tod: TimeOfDay, sunX: Float, sunZ: Float) {
        val groundY = sim.world.getGroundHeightAt(v.x, v.z, v.y)
        drawDirectionalShadow(v.x, groundY + 0.04f, v.z, v.kind.halfLength * 1.18f, sunX, sunZ)

        // Headlight beams on the road during Sunset & Night!
        if (tod != TimeOfDay.DAY) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, v.x, groundY + 0.08f, v.z)
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(v.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
            Matrix.translateM(modelMatrix, 0, 0f, 0f, v.kind.halfLength * 0.92f)
            val beamAlpha = if (tod == TimeOfDay.NIGHT) 0.24f else 0.11f
            GLES20.glUniform1f(uAlphaHandle, beamAlpha)
            drawMesh(lightConeMesh, 1.0f, 0.94f, 0.72f, 2.0f)
            GLES20.glUniform1f(uAlphaHandle, 1f)
        }

        // Patrol cruiser red/blue road bounce glow!
        if (v.kind == VehicleKind.PATROL && (sim.heatLevel >= 1 || tod != TimeOfDay.DAY)) {
            val flashRed = ((sim.worldTime * 8.5f).toInt() % 2 == 0)
            GLES20.glUniform1f(uAlphaHandle, if (tod == TimeOfDay.NIGHT) 0.28f else 0.14f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, v.x, groundY + 0.09f, v.z)
            Matrix.scaleM(modelMatrix, 0, 5.2f, 1f, 5.2f)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.shadowTex)
            drawMesh(
                shadowMesh,
                if (flashRed) 1.0f else 0.14f,
                if (flashRed) 0.14f else 0.48f,
                if (flashRed) 0.22f else 1.0f,
                2.2f
            )
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.whiteTex)
            GLES20.glUniform1f(uAlphaHandle, 1f)
        }

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, v.x, v.y, v.z)
        Matrix.rotateM(modelMatrix, 0, Math.toDegrees(v.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, Math.toDegrees(v.pitchTilt.toDouble()).toFloat(), 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, Math.toDegrees(v.rollTilt.toDouble()).toFloat(), 0f, 0f, 1f)

        val pair = vehicleMeshes[v.kind] ?: vehicleMeshes.getValue(VehicleKind.SPORTS)

        // 1. Metallic automotive clear-coat chassis (slightly desaturated real lacquer + strong Fresnel sky reflection!)
        val prL = (v.r * 0.86f + 0.04f).coerceIn(0.05f, 0.96f)
        val pgL = (v.g * 0.86f + 0.04f).coerceIn(0.05f, 0.96f)
        val pbL = (v.b * 0.86f + 0.04f).coerceIn(0.05f, 0.96f)
        setMaterial(textures.whiteTex, specPower = 72f, specStrength = 0.88f, fresnel = 0.48f)
        drawMesh(pair.body, prL, pgL, pbL)

        // 2. Matte carbon/rubber/chrome trim, grille, mirrors, wing, wheel wells, exhausts
        setMaterial(textures.whiteTex, specPower = 26f, specStrength = 0.30f, fresnel = 0.12f)
        drawMesh(pair.trim, 1f, 1f, 1f)

        // 3. Tinted glossy sky-reflective automotive glass!
        setMaterial(textures.whiteTex, specPower = 110f, specStrength = 1.0f, fresnel = 0.72f)
        drawMesh(pair.glass, 1f, 1f, 1f)

        // Glowing headlights, LED brake bar & flashing patrol lightbar
        val w = v.kind.halfWidth * 2f
        val l = v.kind.halfLength * 2f
        val headlightEm = if (tod == TimeOfDay.NIGHT) 2.5f else if (tod == TimeOfDay.SUNSET) 1.5f else 0.75f
        val lightY = if (v.kind == VehicleKind.CYCLE) 0.88f else 0.62f
        val tailEm = if (v.driftFactor > 0.15f) 2.8f else 1.4f

        if (v.kind.isHeli) {
            // Dynamic Police Pursuit Chopper Searchlight Beam Shaft + Street Spotlight Pool!
            if (v.kind == VehicleKind.CHOPPER_POLICE && v.role == VehicleRole.AIR_PATROL) {
                val gx = sim.player.x
                val gz = sim.player.z
                val gy = sim.world.getGroundHeightAt(gx, gz, sim.player.y)
                GLES20.glUniform1f(uAlphaHandle, if (tod == TimeOfDay.NIGHT) 0.42f else 0.20f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, gx, gy + 0.12f, gz)
                Matrix.scaleM(modelMatrix, 0, 7.6f, 1f, 7.6f)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.shadowTex)
                drawMesh(shadowMesh, 1.0f, 0.96f, 0.78f, 2.5f)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.whiteTex)

                // Translucent angled volumetric-style spotlight beam from chopper chin down to target
                val midX = (v.x + gx) * 0.5f
                val midY = (v.y + 0.8f + gy) * 0.5f
                val midZ = (v.z + gz) * 0.5f
                val dx = gx - v.x
                val dy = (gy - (v.y + 0.8f))
                val dz = gz - v.z
                val dist = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1f)
                val horiz = hypot(dx, dz)
                val yawB = Math.toDegrees(kotlin.math.atan2(dx.toDouble(), dz.toDouble())).toFloat()
                val tiltB = Math.toDegrees(kotlin.math.atan2(horiz.toDouble(), (-dy).toDouble())).toFloat()
                GLES20.glUniform1f(uAlphaHandle, if (tod == TimeOfDay.NIGHT) 0.14f else 0.06f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, midX, midY, midZ)
                Matrix.rotateM(modelMatrix, 0, yawB, 0f, 1f, 0f)
                Matrix.rotateM(modelMatrix, 0, -tiltB, 1f, 0f, 0f)
                Matrix.scaleM(modelMatrix, 0, 1.9f, dist, 1.9f)
                drawMesh(boxMesh, 1.0f, 0.97f, 0.82f, 2.6f)
                GLES20.glUniform1f(uAlphaHandle, 1f)
            }
            // Restore helicopter body transform for spinning rotors, blur disc & nav beacons
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, v.x, v.y, v.z)
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(v.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(v.pitchTilt.toDouble()).toFloat(), 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(v.rollTilt.toDouble()).toFloat(), 0f, 0f, 1f)

            val rotorDeg = Math.toDegrees(v.rotorAngle.toDouble()).toFloat()
            // Spinning Main Rotor Blades (dual crossed blades + painted caution tips!)
            System.arraycopy(modelMatrix, 0, childMatrix, 0, 16)
            Matrix.translateM(childMatrix, 0, 0f, 3.12f, 0.12f)
            Matrix.rotateM(childMatrix, 0, rotorDeg, 0f, 1f, 0f)
            System.arraycopy(childMatrix, 0, subMatrix, 0, 16)
            Matrix.scaleM(subMatrix, 0, 8.8f, 0.06f, 0.34f)
            drawMatrixMesh(subMatrix, boxMesh, 0.12f, 0.14f, 0.16f, 0f)
            System.arraycopy(childMatrix, 0, subMatrix, 0, 16)
            Matrix.scaleM(subMatrix, 0, 0.34f, 0.06f, 8.8f)
            drawMatrixMesh(subMatrix, boxMesh, 0.12f, 0.14f, 0.16f, 0f)
            // High-visibility rotor blade tips
            for (tOff in floatArrayOf(-4.2f, 4.2f)) {
                System.arraycopy(childMatrix, 0, subMatrix, 0, 16)
                Matrix.translateM(subMatrix, 0, tOff, 0.01f, 0f)
                Matrix.scaleM(subMatrix, 0, 0.65f, 0.07f, 0.35f)
                drawMatrixMesh(subMatrix, boxMesh, 0.96f, 0.84f, 0.18f, 0.15f)
                System.arraycopy(childMatrix, 0, subMatrix, 0, 16)
                Matrix.translateM(subMatrix, 0, 0f, 0.01f, tOff)
                Matrix.scaleM(subMatrix, 0, 0.35f, 0.07f, 0.65f)
                drawMatrixMesh(subMatrix, boxMesh, 0.96f, 0.84f, 0.18f, 0.15f)
            }

            // Realistic translucent spinning Rotor Motion-Blur Disc at higher RPM!
            val spinNorm = ((v.rotorSpin - 0.35f) / 0.65f).coerceIn(0f, 1f)
            if (spinNorm > 0.05f) {
                GLES20.glUniform1f(uAlphaHandle, spinNorm * 0.24f)
                System.arraycopy(modelMatrix, 0, childMatrix, 0, 16)
                Matrix.translateM(childMatrix, 0, 0f, 3.10f, 0.12f)
                Matrix.scaleM(childMatrix, 0, 4.6f, 1f, 4.6f)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.shadowTex)
                drawMatrixMesh(childMatrix, shadowMesh, 0.16f, 0.18f, 0.22f, 0f)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures.whiteTex)
                GLES20.glUniform1f(uAlphaHandle, spinNorm * 0.36f)
                System.arraycopy(modelMatrix, 0, childMatrix, 0, 16)
                Matrix.translateM(childMatrix, 0, 0f, 3.11f, 0.12f)
                Matrix.scaleM(childMatrix, 0, 4.5f, 1f, 4.5f)
                drawMatrixMesh(childMatrix, ringMesh, 0.90f, 0.86f, 0.64f, 0.4f)
                GLES20.glUniform1f(uAlphaHandle, 1f)
            }

            // Spinning Tail Rotor on vertical fin
            System.arraycopy(modelMatrix, 0, childMatrix, 0, 16)
            Matrix.translateM(childMatrix, 0, 0.22f, 2.38f, -4.95f)
            Matrix.rotateM(childMatrix, 0, rotorDeg * 2.4f, 1f, 0f, 0f)
            Matrix.scaleM(childMatrix, 0, 0.06f, 1.88f, 0.18f)
            drawMatrixMesh(childMatrix, boxMesh, 0.16f, 0.18f, 0.22f, 0f)

            // Nose searchlight emitter + Red port / Green starboard aviation nav lights + tail strobe
            drawChildBox(0f, 1.05f, 2.78f, 0.44f, 0.26f, 0.20f, 1f, 0.96f, 0.80f, headlightEm)
            val strobe = ((sim.worldTime * 5f).toInt() % 2 == 0)
            drawChildBox(0f, 3.12f, -4.95f, 0.24f, 0.24f, 0.24f, 1f, 0.12f, 0.20f, if (strobe) 3.0f else 0.4f)
            drawChildBox(-1.12f, 1.38f, 0.35f, 0.16f, 0.16f, 0.20f, 1f, 0.14f, 0.18f, 2.0f) // port red
            drawChildBox(1.12f, 1.38f, 0.35f, 0.16f, 0.16f, 0.20f, 0.16f, 1f, 0.36f, 2.0f) // starboard green
            if (v.id == sim.player.inVehicleId) {
                // Seated smooth pilot silhouette inside cockpit
                drawChildCapsule(-0.32f, 1.72f, 1.15f, 0.34f, 0.52f, 0.28f, 0.18f, 0.22f, 0.28f)
                drawChildSphere(-0.32f, 2.04f, 1.15f, 0.24f, 0.27f, 0.24f, 0.86f, 0.70f, 0.56f)
            }
        } else if (v.kind == VehicleKind.TANK) {
            // Smooth Rounded Armored Turret, Commander Cupola & Cylindrical Cannon Barrel!
            drawChildSphere(0f, 1.86f, -0.15f, 2.35f, 0.96f, 2.75f, v.r * 0.86f, v.g * 0.86f, v.b * 0.86f)
            drawChildSphere(-0.55f, 2.32f, -0.45f, 0.62f, 0.24f, 0.62f, 0.24f, 0.28f, 0.22f)
            drawChildCylinderZ(0f, 1.88f, 2.55f, 0.34f, 0.34f, 3.85f, 0.20f, 0.22f, 0.19f)
            drawChildCylinderZ(0f, 1.88f, 4.42f, 0.48f, 0.48f, 0.46f, 0.16f, 0.18f, 0.16f)
            drawChildCylinderZ(0f, 1.88f, 4.65f, 0.28f, 0.28f, 0.12f, 1.0f, 0.46f, 0.14f, 1.2f)
            // Twin armored headlights
            drawChildBox(-0.88f, 1.10f, 2.98f, 0.32f, 0.18f, 0.10f, 1f, 0.95f, 0.72f, headlightEm)
            drawChildBox(0.88f, 1.10f, 2.98f, 0.32f, 0.18f, 0.10f, 1f, 0.95f, 0.72f, headlightEm)
        } else if (v.kind == VehicleKind.RC_CAR) {
            // Glowing flashing nitro demo beacon on RC roof & tiny racing wheels!
            val blink = ((sim.worldTime * 9f).toInt() % 2 == 0)
            drawChildBox(-0.28f, 1.16f, -0.35f, 0.16f, 0.16f, 0.16f, 1f, 0.20f, 0.10f, if (blink) 3.2f else 0.6f)
            drawChildBox(0f, 0.32f, 0.86f, 0.44f, 0.10f, 0.08f, 1f, 0.96f, 0.78f, headlightEm)
            setMaterial(textures.whiteTex, specPower = 48f, specStrength = 0.5f, fresnel = 0.15f)
            drawWheelAtScale(-0.56f, 0.22f, 0.58f, v.wheelSpin, Math.toDegrees(v.steerVisual.toDouble()).toFloat() * 24f, 0.54f)
            drawWheelAtScale(0.56f, 0.22f, 0.58f, v.wheelSpin, Math.toDegrees(v.steerVisual.toDouble()).toFloat() * 24f, 0.54f)
            drawWheelAtScale(-0.56f, 0.22f, -0.58f, v.wheelSpin, 0f, 0.54f)
            drawWheelAtScale(0.56f, 0.22f, -0.58f, v.wheelSpin, 0f, 0.54f)
        } else if (v.kind == VehicleKind.CYCLE) {
            drawChildBox(0f, lightY, l * 0.44f, 0.42f, 0.18f, 0.10f, 1f, 0.96f, 0.78f, headlightEm)
            drawChildBox(0f, lightY, -l * 0.44f, 0.42f, 0.14f, 0.10f, 1f, 0.14f, 0.20f, tailEm)
            drawWheelAt(0f, 0.43f, l * 0.34f, v.wheelSpin, v.steerVisual * 22f)
            drawWheelAt(0f, 0.43f, -l * 0.34f, v.wheelSpin, 0f)
        } else {
            drawChildBox(-w * 0.33f, lightY, l * 0.49f + 0.02f, 0.48f, 0.14f, 0.08f, 1f, 0.97f, 0.82f, headlightEm)
            drawChildBox(w * 0.33f, lightY, l * 0.49f + 0.02f, 0.48f, 0.14f, 0.08f, 1f, 0.97f, 0.82f, headlightEm)
            if (v.kind == VehicleKind.SPORTS) {
                drawChildBox(0f, 0.76f, -l * 0.50f - 0.02f, w * 0.78f, 0.10f, 0.08f, 1f, 0.10f, 0.16f, tailEm)
            } else {
                drawChildBox(-w * 0.33f, 0.70f, -l * 0.50f - 0.02f, 0.50f, 0.18f, 0.08f, 1f, 0.12f, 0.18f, tailEm)
                drawChildBox(w * 0.33f, 0.70f, -l * 0.50f - 0.02f, 0.50f, 0.18f, 0.08f, 1f, 0.12f, 0.18f, tailEm)
            }
            if (v.kind == VehicleKind.PATROL || v.kind == VehicleKind.SWAT) {
                val flash = ((sim.worldTime * 8.5f).toInt() % 2 == 0)
                val barY = if (v.kind == VehicleKind.SWAT) 2.52f else 1.62f
                drawChildBox(-0.38f, barY, -0.22f, 0.56f, 0.18f, 0.30f, 1.0f, 0.12f, 0.22f, if (flash) 3.0f else 0.55f)
                drawChildBox(0.38f, barY, -0.22f, 0.56f, 0.18f, 0.30f, 0.14f, 0.52f, 1.0f, if (!flash) 3.0f else 0.55f)
            } else if (v.kind == VehicleKind.AMBULANCE) {
                val flash = ((sim.worldTime * 7.0f).toInt() % 2 == 0)
                drawChildBox(-0.48f, 2.38f, 1.48f, 0.52f, 0.20f, 0.32f, 1.0f, 0.14f, 0.18f, if (flash) 3.0f else 0.6f)
                drawChildBox(0.48f, 2.38f, 1.48f, 0.52f, 0.20f, 0.32f, 1.0f, 0.96f, 0.92f, if (!flash) 3.0f else 0.6f)
            }
            // 4 Realistic multi-spoke alloy wheels!
            val wx = w * 0.46f
            val wz = if (v.kind == VehicleKind.VAN || v.kind == VehicleKind.SWAT || v.kind == VehicleKind.AMBULANCE) 1.78f else 1.48f
            val steerDeg = Math.toDegrees(v.steerVisual.toDouble()).toFloat() * 24f
            setMaterial(textures.whiteTex, specPower = 48f, specStrength = 0.52f, fresnel = 0.15f)
            drawWheelAt(-wx, 0.43f, wz, v.wheelSpin, steerDeg)
            drawWheelAt(wx, 0.43f, wz, v.wheelSpin, steerDeg)
            drawWheelAt(-wx, 0.43f, -wz, v.wheelSpin, 0f)
            drawWheelAt(wx, 0.43f, -wz, v.wheelSpin, 0f)
        }
    }

    /** Detailed multi-joint human with neck, belt, shoes, backpack/cap variety, sunglasses & knee/elbow bends! */
    private fun drawDetailedPerson(
        id: Int,
        x: Float, y: Float, z: Float, yaw: Float,
        walkPhase: Float, moving: Boolean, sprinting: Boolean, spinAngle: Float,
        shirtR: Float, shirtG: Float, shirtB: Float,
        pantsR: Float, pantsG: Float, pantsB: Float,
        skinR: Float, skinG: Float, skinB: Float,
        hairR: Float, hairG: Float, hairB: Float,
        sunX: Float, sunZ: Float
    ) {
        drawDirectionalShadow(x, sim.world.getGroundHeightAt(x, z, y) + 0.03f, z, 0.65f, sunX, sunZ)

        val swingAmp = when {
            sprinting -> 44f
            moving -> 28f
            else -> 2.5f
        }
        val swing = sin(walkPhase) * swingAmp
        val kneeFlexL = if (moving) (sin(walkPhase - 0.8f).coerceAtLeast(0f) * 32f) else 0f
        val kneeFlexR = if (moving) (sin(walkPhase + Math.PI.toFloat() - 0.8f).coerceAtLeast(0f) * 32f) else 0f
        val bob = if (moving) kotlin.math.abs(sin(walkPhase)) * 0.07f else sin(sim.worldTime * 2.2f + id) * 0.015f
        val leanDeg = if (sprinting) 14f else if (moving) 4f else 0f

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y + bob, z)
        Matrix.rotateM(modelMatrix, 0, Math.toDegrees(yaw.toDouble()).toFloat(), 0f, 1f, 0f)
        if (spinAngle != 0f) {
            Matrix.translateM(modelMatrix, 0, 0f, 0.9f, 0f)
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(spinAngle.toDouble()).toFloat(), 1f, 0.3f, 0.4f)
            Matrix.translateM(modelMatrix, 0, 0f, -0.9f, 0f)
        }
        if (leanDeg != 0f) Matrix.rotateM(modelMatrix, 0, leanDeg, 1f, 0f, 0f)

        // Smooth Rounded Athletic Torso (chest + slim waist + deltoid shoulders + leather belt — ZERO boxy cubes!)
        drawChildCapsule(0f, 1.14f, 0f, 0.46f, 0.54f, 0.28f, shirtR * 0.90f, shirtG * 0.90f, shirtB * 0.90f)
        drawChildSphere(0f, 1.32f, 0f, 0.48f, 0.28f, 0.29f, shirtR, shirtG, shirtB) // rounded chest/collar
        drawChildSphere(-0.26f, 1.33f, 0f, 0.20f, 0.19f, 0.20f, shirtR, shirtG, shirtB) // deltoid L
        drawChildSphere(0.26f, 1.33f, 0f, 0.20f, 0.19f, 0.20f, shirtR, shirtG, shirtB) // deltoid R
        drawChildCapsule(0f, 0.86f, 0f, 0.38f, 0.22f, 0.24f, pantsR * 0.95f, pantsG * 0.95f, pantsB * 0.95f) // hips/pelvis
        drawChildSphere(0f, 0.82f, 0f, 0.40f, 0.08f, 0.25f, 0.12f, 0.10f, 0.09f) // belt

        // Rounded backpack variation (player & ~30% of pedestrians!)
        if (id == 999 || id % 3 == 0) {
            drawChildSphere(0f, 1.15f, -0.19f, 0.34f, 0.42f, 0.18f, 0.16f, 0.18f, 0.22f)
        }

        // Smooth cylindrical neck + oval sculpted head + ears + hair dome/cap + curved sunglasses!
        drawChildCapsule(0f, 1.44f, 0f, 0.14f, 0.18f, 0.14f, skinR * 0.92f, skinG * 0.92f, skinB * 0.92f)
        drawChildSphere(0f, 1.66f, 0f, 0.29f, 0.35f, 0.31f, skinR, skinG, skinB) // rounded skull/jaw
        drawChildSphere(-0.145f, 1.66f, 0f, 0.055f, 0.09f, 0.06f, skinR * 0.90f, skinG * 0.90f, skinB * 0.90f)
        drawChildSphere(0.145f, 1.66f, 0f, 0.055f, 0.09f, 0.06f, skinR * 0.90f, skinG * 0.90f, skinB * 0.90f)
        drawChildSphere(0f, 1.64f, 0.155f, 0.045f, 0.065f, 0.055f, skinR * 0.92f, skinG * 0.92f, skinB * 0.92f) // nose
        drawChildSphere(0f, 1.76f, -0.02f, 0.31f, 0.21f, 0.32f, hairR, hairG, hairB) // sculpted rounded hair dome
        if (id % 4 == 0) {
            drawChildSphere(0f, 1.77f, 0.16f, 0.28f, 0.045f, 0.20f, shirtR * 0.85f, shirtG * 0.85f, shirtB * 0.85f) // curved cap visor
        }
        drawChildSphere(0f, 1.68f, 0.138f, 0.24f, 0.07f, 0.07f, 0.06f, 0.08f, 0.11f) // wrap sunglasses

        // Smooth Articulated 2-segment Capsule Legs (thigh + knee + shin + rounded athletic sneaker!)
        drawLeg(-0.115f, 0.78f, swing, kneeFlexL, pantsR, pantsG, pantsB, id)
        drawLeg(0.115f, 0.78f, -swing, kneeFlexR, pantsR, pantsG, pantsB, id)

        // Smooth Articulated 2-segment Capsule Arms (sleeve + elbow + skin forearm + rounded hand!)
        drawArm(-0.295f, 1.32f, -swing * 0.85f, if (moving) -18f else -7f, shirtR, shirtG, shirtB, skinR, skinG, skinB)
        drawArm(0.295f, 1.32f, swing * 0.85f, if (moving) -18f else -7f, shirtR, shirtG, shirtB, skinR, skinG, skinB)
    }

    private fun drawLeg(
        px: Float, hipY: Float, hipDeg: Float, kneeDeg: Float,
        pr: Float, pg: Float, pb: Float, id: Int
    ) {
        System.arraycopy(modelMatrix, 0, childMatrix, 0, 16)
        Matrix.translateM(childMatrix, 0, px, hipY, 0f)
        Matrix.rotateM(childMatrix, 0, hipDeg, 1f, 0f, 0f)
        // Smooth tapered thigh capsule
        System.arraycopy(childMatrix, 0, subMatrix, 0, 16)
        Matrix.translateM(subMatrix, 0, 0f, -0.20f, 0f)
        Matrix.scaleM(subMatrix, 0, 0.34f, 0.44f, 0.35f)
        drawMatrixMesh(subMatrix, capsuleMesh, pr, pg, pb, 0f)

        // Rounded knee joint pivot -> lower shin capsule + rounded sneaker shoe
        Matrix.translateM(childMatrix, 0, 0f, -0.38f, 0f)
        Matrix.rotateM(childMatrix, 0, kneeDeg, 1f, 0f, 0f)
        System.arraycopy(childMatrix, 0, subMatrix, 0, 16)
        Matrix.scaleM(subMatrix, 0, 0.16f, 0.15f, 0.16f)
        drawMatrixMesh(subMatrix, sphereMesh, pr * 0.94f, pg * 0.94f, pb * 0.94f, 0f)

        System.arraycopy(childMatrix, 0, subMatrix, 0, 16)
        Matrix.translateM(subMatrix, 0, 0f, -0.19f, 0f)
        Matrix.scaleM(subMatrix, 0, 0.28f, 0.40f, 0.29f)
        drawMatrixMesh(subMatrix, capsuleMesh, pr * 0.90f, pg * 0.90f, pb * 0.90f, 0f)

        val sr = if (id % 2 == 0) 0.86f else 0.14f
        val sg = if (id % 2 == 0) 0.88f else 0.15f
        val sb = if (id % 2 == 0) 0.92f else 0.18f
        System.arraycopy(childMatrix, 0, subMatrix, 0, 16)
        Matrix.translateM(subMatrix, 0, 0f, -0.36f, 0.07f)
        Matrix.scaleM(subMatrix, 0, 0.16f, 0.11f, 0.28f)
        drawMatrixMesh(subMatrix, sphereMesh, sr, sg, sb, 0f)
        Matrix.translateM(childMatrix, 0, 0f, -0.40f, 0.07f)
        Matrix.scaleM(childMatrix, 0, 0.17f, 0.04f, 0.29f)
        drawMatrixMesh(childMatrix, sphereMesh, 0.94f, 0.95f, 0.97f, 0f)
    }

    private fun drawArm(
        px: Float, shoulderY: Float, swingDeg: Float, elbowDeg: Float,
        shirtR: Float, shirtG: Float, shirtB: Float,
        skinR: Float, skinG: Float, skinB: Float
    ) {
        System.arraycopy(modelMatrix, 0, childMatrix, 0, 16)
        Matrix.translateM(childMatrix, 0, px, shoulderY, 0f)
        Matrix.rotateM(childMatrix, 0, swingDeg, 1f, 0f, 0f)
        // Smooth upper sleeve capsule
        System.arraycopy(childMatrix, 0, subMatrix, 0, 16)
        Matrix.translateM(subMatrix, 0, 0f, -0.15f, 0f)
        Matrix.scaleM(subMatrix, 0, 0.24f, 0.34f, 0.24f)
        drawMatrixMesh(subMatrix, capsuleMesh, shirtR, shirtG, shirtB, 0f)

        // Elbow bend -> skin forearm capsule + rounded hand sphere
        Matrix.translateM(childMatrix, 0, 0f, -0.29f, 0f)
        Matrix.rotateM(childMatrix, 0, elbowDeg, 1f, 0f, 0f)
        System.arraycopy(childMatrix, 0, subMatrix, 0, 16)
        Matrix.translateM(subMatrix, 0, 0f, -0.13f, 0f)
        Matrix.scaleM(subMatrix, 0, 0.20f, 0.28f, 0.20f)
        drawMatrixMesh(subMatrix, capsuleMesh, skinR, skinG, skinB, 0f)

        Matrix.translateM(childMatrix, 0, 0f, -0.26f, 0f)
        Matrix.scaleM(childMatrix, 0, 0.11f, 0.11f, 0.11f)
        drawMatrixMesh(childMatrix, sphereMesh, skinR * 0.96f, skinG * 0.96f, skinB * 0.96f, 0f)
    }

    private fun drawChildBox(
        ox: Float, oy: Float, oz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f
    ) {
        System.arraycopy(modelMatrix, 0, childMatrix, 0, 16)
        Matrix.translateM(childMatrix, 0, ox, oy, oz)
        Matrix.scaleM(childMatrix, 0, sx, sy, sz)
        drawMatrixMesh(childMatrix, boxMesh, r, g, b, emissive)
    }

    private fun drawChildSphere(
        ox: Float, oy: Float, oz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f
    ) {
        System.arraycopy(modelMatrix, 0, childMatrix, 0, 16)
        Matrix.translateM(childMatrix, 0, ox, oy, oz)
        Matrix.scaleM(childMatrix, 0, sx, sy, sz)
        drawMatrixMesh(childMatrix, sphereMesh, r, g, b, emissive)
    }

    private fun drawChildCapsule(
        ox: Float, oy: Float, oz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f
    ) {
        System.arraycopy(modelMatrix, 0, childMatrix, 0, 16)
        Matrix.translateM(childMatrix, 0, ox, oy, oz)
        Matrix.scaleM(childMatrix, 0, sx, sy, sz)
        drawMatrixMesh(childMatrix, capsuleMesh, r, g, b, emissive)
    }

    private fun drawChildCylinderZ(
        ox: Float, oy: Float, oz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f
    ) {
        System.arraycopy(modelMatrix, 0, childMatrix, 0, 16)
        Matrix.translateM(childMatrix, 0, ox, oy, oz)
        Matrix.scaleM(childMatrix, 0, sx, sy, sz)
        drawMatrixMesh(childMatrix, cylinderZMesh, r, g, b, emissive)
    }

    private fun drawWheelAt(ox: Float, oy: Float, oz: Float, spin: Float, steerDeg: Float) {
        drawWheelAtScale(ox, oy, oz, spin, steerDeg, 1f)
    }

    private fun drawWheelAtScale(ox: Float, oy: Float, oz: Float, spin: Float, steerDeg: Float, sc: Float) {
        System.arraycopy(modelMatrix, 0, childMatrix, 0, 16)
        Matrix.translateM(childMatrix, 0, ox, oy, oz)
        if (steerDeg != 0f) Matrix.rotateM(childMatrix, 0, steerDeg, 0f, 1f, 0f)
        Matrix.rotateM(childMatrix, 0, Math.toDegrees(spin.toDouble()).toFloat(), 1f, 0f, 0f)
        if (sc != 1f) Matrix.scaleM(childMatrix, 0, sc, sc, sc)
        drawMatrixMesh(childMatrix, wheelMesh, 1f, 1f, 1f, 0f)
    }

    private fun setMaterial(
        texId: Int,
        specPower: Float,
        specStrength: Float,
        fresnel: Float,
        alphaGlow: Float = 0f
    ) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1f(uSpecPowerHandle, specPower)
        GLES20.glUniform1f(uSpecStrengthHandle, specStrength)
        GLES20.glUniform1f(uFresnelStrengthHandle, fresnel)
        GLES20.glUniform1f(uUseTexAlphaGlowHandle, alphaGlow)
    }

    private fun drawMesh(mesh: GpuMesh, r: Float, g: Float, b: Float, emissiveOverride: Float = 0f) {
        drawMatrixMesh(modelMatrix, mesh, r, g, b, emissiveOverride)
    }

    private fun drawMatrixMesh(mat: FloatArray, mesh: GpuMesh, r: Float, g: Float, b: Float, emissiveOverride: Float) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, mat, 0)
        GLES20.glUniformMatrix4fv(uMvpHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModelHandle, 1, false, mat, 0)
        GLES20.glUniform3f(uColorTintHandle, r, g, b)

        if (emissiveOverride > 0f) {
            GLES20.glUniform1f(uEmissiveBoostHandle, emissiveOverride)
        }

        val stride = 12 * 4
        val buf = mesh.vertexBuffer
        buf.position(0)
        GLES20.glEnableVertexAttribArray(aPosHandle)
        GLES20.glVertexAttribPointer(aPosHandle, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(3)
        GLES20.glEnableVertexAttribArray(aNormHandle)
        GLES20.glVertexAttribPointer(aNormHandle, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(6)
        GLES20.glEnableVertexAttribArray(aColorHandle)
        GLES20.glVertexAttribPointer(aColorHandle, 3, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(9)
        GLES20.glEnableVertexAttribArray(aUvHandle)
        GLES20.glVertexAttribPointer(aUvHandle, 2, GLES20.GL_FLOAT, false, stride, buf)

        buf.position(11)
        GLES20.glEnableVertexAttribArray(aEmissiveHandle)
        GLES20.glVertexAttribPointer(aEmissiveHandle, 1, GLES20.GL_FLOAT, false, stride, buf)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)

        if (emissiveOverride > 0f) {
            val baseBoost = when (sim.timeOfDay) {
                TimeOfDay.SUNSET -> 1.05f
                TimeOfDay.DAY -> 0.28f
                TimeOfDay.NIGHT -> 1.75f
            }
            GLES20.glUniform1f(uEmissiveBoostHandle, baseBoost)
        }
    }

    private fun createProgram(vsCode: String, fsCode: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsCode)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsCode)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            Log.e("CityGLRenderer", "Program link failed: ${GLES20.glGetProgramInfoLog(prog)}")
        }
        return prog
    }

    private fun compileShader(type: Int, code: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, code)
        GLES20.glCompileShader(shader)
        val compileStatus = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compileStatus, 0)
        if (compileStatus[0] == 0) {
            Log.e("CityGLRenderer", "Shader compile failed ($type): ${GLES20.glGetShaderInfoLog(shader)}")
        }
        return shader
    }

    companion object {
        private const val SKY_VS = """
            uniform mat4 uMVP;
            attribute vec3 aPos;
            attribute vec2 aUv;
            varying vec3 vDir;
            varying float vHeight;
            void main() {
                gl_Position = uMVP * vec4(aPos, 1.0);
                vDir = normalize(aPos);
                vHeight = clamp(aUv.y, 0.0, 1.0);
            }
        """

        private const val SKY_FS = """
            precision mediump float;
            uniform vec3 uHorizon;
            uniform vec3 uZenith;
            uniform vec3 uSunGlow;
            uniform vec3 uSunDir;
            varying vec3 vDir;
            varying float vHeight;
            void main() {
                vec3 d = normalize(vDir);
                float grad = pow(clamp(vHeight * 1.18, 0.001, 1.0), 0.78);
                vec3 sky = mix(uHorizon, uZenith, grad);
                float sunDot = max(dot(d, normalize(uSunDir)), 0.0001);
                // Soft layered procedural clouds illuminated by sun/horizon!
                float cElev = smoothstep(0.06, 0.28, d.y) * (1.0 - smoothstep(0.35, 0.95, d.y));
                vec2 cp = d.xz / (abs(d.y) + 0.18);
                float cn = sin(cp.x * 2.1 + sin(cp.y * 1.6)) * cos(cp.y * 1.9 - cos(cp.x * 1.3));
                float cn2 = sin(cp.x * 4.4 - cp.y * 3.1) * 0.45;
                float cloudMask = smoothstep(0.18, 0.72, (cn + cn2) * 0.65 + 0.25) * cElev;
                vec3 cloudCol = mix(uHorizon * 1.08, uSunGlow * 1.15, pow(sunDot, 3.0) * 0.75 + 0.15);
                sky = mix(sky, cloudCol, cloudMask * 0.46);
                // Atmospheric Mie scattering halo + crisp bright sun/moon disc
                float halo = pow(sunDot, 10.0) * 0.44;
                float disc = smoothstep(0.993, 0.9985, sunDot) * 1.45;
                sky += uSunGlow * (halo + disc);
                gl_FragColor = vec4(clamp(sky, 0.0, 1.0), 1.0);
            }
        """

        private const val WORLD_VS = """
            uniform mat4 uMVP;
            uniform mat4 uModel;
            uniform vec2 uUvOffset;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec3 aColor;
            attribute vec2 aUv;
            attribute float aEmissive;

            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec3 vColor;
            varying vec2 vUv;
            varying float vEmissive;
            varying float vDepth;

            void main() {
                vec4 worldPos = uModel * vec4(aPos, 1.0);
                vWorldPos = worldPos.xyz;
                gl_Position = uMVP * vec4(aPos, 1.0);
                vNormal = normalize(mat3(uModel) * aNormal);
                vColor = aColor;
                vUv = aUv + uUvOffset;
                vEmissive = aEmissive;
                vDepth = gl_Position.w;
            }
        """

        private const val WORLD_FS = """
            precision mediump float;
            uniform sampler2D uTex;
            uniform vec3 uColorTint;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uSkyColor;
            uniform vec3 uGroundColor;
            uniform vec3 uFogColor;
            uniform vec2 uFogRange;
            uniform vec3 uCamPos;
            uniform float uEmissiveBoost;
            uniform float uAlpha;
            uniform float uSpecPower;
            uniform float uSpecStrength;
            uniform float uFresnelStrength;
            uniform float uUseTexAlphaGlow;

            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec3 vColor;
            varying vec2 vUv;
            varying float vEmissive;
            varying float vDepth;

            void main() {
                vec4 tex = texture2D(uTex, vUv);
                vec3 n = normalize(vNormal);
                vec3 viewDir = normalize(uCamPos - vWorldPos);
                vec3 sunD = normalize(uSunDir);

                vec3 albedo = tex.rgb * vColor * uColorTint;

                // Diffuse + Hemisphere ambient lighting with warm-key / cool-fill separation
                float ndl = max(dot(n, sunD), 0.0);
                float hemi = n.y * 0.5 + 0.5;
                vec3 ambient = mix(uGroundColor, uSkyColor, hemi);
                vec3 lit = albedo * (ambient * 0.78 + uSunColor * ndl * 1.18);

                // Subtle world-space dampness / micro-variation so surfaces never look flat plastic!
                float patchNoise = sin(vWorldPos.x * 0.14) * cos(vWorldPos.z * 0.14) * 0.5 + 0.5;
                float wetBoost = mix(0.88, 1.28, patchNoise);

                // Blinn-Phong specular sheen (curved automotive clear-coat, wet tarmac, skyscrapers, ocean!)
                vec3 halfV = normalize(sunD + viewDir);
                float spec = pow(max(dot(n, halfV), 0.0001), uSpecPower) * uSpecStrength * wetBoost * (0.28 + ndl * 0.72);
                lit += uSunColor * spec;

                // Procedural Sky-Horizon Environment Reflection (IBL-style fake cubemap on curved metal & glass!)
                vec3 refl = reflect(-viewDir, n);
                float rUp = clamp(refl.y * 0.5 + 0.5, 0.0, 1.0);
                vec3 envCol = mix(uGroundColor * 0.65, mix(uFogColor * 1.15, uSkyColor * 1.25, smoothstep(0.45, 0.95, rUp)), smoothstep(0.35, 0.55, rUp));
                float fres = pow(max(1.0 - max(dot(n, viewDir), 0.0), 0.0001), 2.8) * uFresnelStrength * wetBoost;
                lit += envCol * fres * 0.72;

                // Selective emissive glow for neon bands, headlights, sirens & lit skyscraper office panes
                float winGlowMask = smoothstep(0.55, 0.90, (tex.r + tex.g) * 0.5) * uUseTexAlphaGlow;
                float em = max(vEmissive, winGlowMask * 0.96);
                vec3 glow = albedo * (em * uEmissiveBoost);
                vec3 hdr = lit + glow;

                // ACES Filmic Tone Mapping (kills harsh flat toy/Roblox saturation, adds gritty Payback 2 contrast!)
                vec3 mapped = (hdr * (2.51 * hdr + 0.03)) / (hdr * (2.43 * hdr + 0.59) + 0.14);

                // Atmospheric distance scattering aerial perspective
                float fogFactor = clamp((vDepth - uFogRange.x) / (uFogRange.y - uFogRange.x), 0.0, 1.0);
                mapped = mix(mapped, uFogColor, fogFactor * 0.88);

                gl_FragColor = vec4(clamp(mapped, 0.0, 1.0), uAlpha);
            }
        """
    }
}
