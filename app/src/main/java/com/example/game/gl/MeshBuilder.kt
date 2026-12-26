package com.example.game.gl

import com.example.game.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Interleaved vertex format:
 * pos (3) + normal (3) + color (3) + uv (2) + emissive (1) = 12 floats per vertex (48 bytes).
 */
class GpuMesh(val vertexBuffer: FloatBuffer, val vertexCount: Int)

class CityRenderBatches(
    val grassMesh: GpuMesh,
    val sandMesh: GpuMesh,
    val asphaltMesh: GpuMesh,
    val sidewalkMesh: GpuMesh,
    val glassTowersMesh: GpuMesh,
    val brickBuildingsMesh: GpuMesh,
    val detailsMesh: GpuMesh,
    val oceanMesh: GpuMesh
)

class MeshAccumulator(initialFloats: Int = 60000) {
    private var data = FloatArray(initialFloats)
    private var count = 0

    private fun ensureCapacity(extraFloats: Int) {
        if (count + extraFloats <= data.size) return
        var newCap = data.size * 2
        while (newCap < count + extraFloats) newCap *= 2
        data = data.copyOf(newCap)
    }

    fun addVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f,
        u: Float = 0f, v: Float = 0f
    ) {
        ensureCapacity(12)
        data[count++] = x
        data[count++] = y
        data[count++] = z
        data[count++] = nx
        data[count++] = ny
        data[count++] = nz
        data[count++] = r
        data[count++] = g
        data[count++] = b
        data[count++] = u
        data[count++] = v
        data[count++] = emissive
    }

    fun addQuad(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f,
        u0: Float = 0f, v0: Float = 0f,
        u1: Float = 1f, v1: Float = 1f
    ) {
        addVertex(x0, y0, z0, nx, ny, nz, r, g, b, emissive, u0, v0)
        addVertex(x1, y1, z1, nx, ny, nz, r, g, b, emissive, u1, v0)
        addVertex(x2, y2, z2, nx, ny, nz, r, g, b, emissive, u1, v1)

        addVertex(x0, y0, z0, nx, ny, nz, r, g, b, emissive, u0, v0)
        addVertex(x2, y2, z2, nx, ny, nz, r, g, b, emissive, u1, v1)
        addVertex(x3, y3, z3, nx, ny, nz, r, g, b, emissive, u0, v1)
    }

    fun addTri(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f,
        u0: Float = 0f, v0: Float = 0f,
        u1: Float = 1f, v1: Float = 0f,
        u2: Float = 0.5f, v2: Float = 1f
    ) {
        addVertex(x0, y0, z0, nx, ny, nz, r, g, b, emissive, u0, v0)
        addVertex(x1, y1, z1, nx, ny, nz, r, g, b, emissive, u1, v1)
        addVertex(x2, y2, z2, nx, ny, nz, r, g, b, emissive, u2, v2)
    }

    fun addBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f,
        topTint: Float = 1.06f,
        sideShade: Float = 0.90f,
        uvTileX: Float = 1f,
        uvTileY: Float = 1f,
        uvTileZ: Float = 1f
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz

        val tr = (r * topTint).coerceAtMost(1f)
        val tg = (g * topTint).coerceAtMost(1f)
        val tb = (b * topTint).coerceAtMost(1f)
        val sr = (r * sideShade).coerceAtMost(1f)
        val sg = (g * sideShade).coerceAtMost(1f)
        val sb = (b * sideShade).coerceAtMost(1f)

        // +Y top
        addQuad(x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0f, 1f, 0f, tr, tg, tb, emissive, 0f, 0f, uvTileX, uvTileZ)
        // -Y bottom
        addQuad(x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0f, -1f, 0f, sr * 0.7f, sg * 0.7f, sb * 0.7f, emissive)
        // +Z front
        addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, 1f, r, g, b, emissive, 0f, 0f, uvTileX, uvTileY)
        // -Z back
        addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, -1f, sr, sg, sb, emissive, 0f, 0f, uvTileX, uvTileY)
        // +X right
        addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1f, 0f, 0f, sr, sg, sb, emissive, 0f, 0f, uvTileZ, uvTileY)
        // -X left
        addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1f, 0f, 0f, r * 0.94f, g * 0.94f, b * 0.94f, emissive, 0f, 0f, uvTileZ, uvTileY)
    }

    fun addCylinderY(
        cx: Float, y0: Float, y1: Float, cz: Float,
        radiusBottom: Float, radiusTop: Float, segments: Int,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f
    ) {
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val nx = (c0 + c1) * 0.5f
            val nz = (s0 + s1) * 0.5f
            addQuad(
                cx + c0 * radiusBottom, y0, cz + s0 * radiusBottom,
                cx + c1 * radiusBottom, y0, cz + s1 * radiusBottom,
                cx + c1 * radiusTop, y1, cz + s1 * radiusTop,
                cx + c0 * radiusTop, y1, cz + s0 * radiusTop,
                nx, 0.12f, nz, r, g, b, emissive
            )
            addTri(
                cx, y1, cz,
                cx + c1 * radiusTop, y1, cz + s1 * radiusTop,
                cx + c0 * radiusTop, y1, cz + s0 * radiusTop,
                0f, 1f, 0f, r, g, b, emissive
            )
        }
    }

    fun addHorizontalDisc(
        cx: Float, y: Float, cz: Float, radius: Float, segments: Int,
        r: Float, g: Float, b: Float, emissive: Float = 0f
    ) {
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            addTri(
                cx, y, cz,
                cx + cos(a1) * radius, y, cz + sin(a1) * radius,
                cx + cos(a0) * radius, y, cz + sin(a0) * radius,
                0f, 1f, 0f, r, g, b, emissive
            )
        }
    }

    fun addHorizontalRing(
        cx: Float, y: Float, cz: Float, innerR: Float, outerR: Float, segments: Int,
        r: Float, g: Float, b: Float, emissive: Float = 1f
    ) {
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            addQuad(
                cx + c0 * innerR, y, cz + s0 * innerR,
                cx + c0 * outerR, y, cz + s0 * outerR,
                cx + c1 * outerR, y, cz + s1 * outerR,
                cx + c1 * innerR, y, cz + s1 * innerR,
                0f, 1f, 0f, r, g, b, emissive
            )
        }
    }

    /** Smooth shaded UV ellipsoid/sphere with true outward spherical vertex normals! */
    fun addSphere(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        stacks: Int, slices: Int,
        r: Float, g: Float, b: Float,
        emissive: Float = 0f
    ) {
        for (i in 0 until stacks) {
            val v0 = i.toFloat() / stacks
            val v1 = (i + 1).toFloat() / stacks
            val phi0 = (v0 - 0.5f) * PI.toFloat()
            val phi1 = (v1 - 0.5f) * PI.toFloat()
            val cp0 = cos(phi0); val sp0 = sin(phi0)
            val cp1 = cos(phi1); val sp1 = sin(phi1)
            for (j in 0 until slices) {
                val u0 = j.toFloat() / slices
                val u1 = (j + 1).toFloat() / slices
                val t0 = u0 * (2f * PI.toFloat())
                val t1 = u1 * (2f * PI.toFloat())
                val ct0 = cos(t0); val st0 = sin(t0)
                val ct1 = cos(t1); val st1 = sin(t1)

                val n00x = cp0 * ct0; val n00y = sp0; val n00z = cp0 * st0
                val n10x = cp0 * ct1; val n10y = sp0; val n10z = cp0 * st1
                val n11x = cp1 * ct1; val n11y = sp1; val n11z = cp1 * st1
                val n01x = cp1 * ct0; val n01y = sp1; val n01z = cp1 * st0

                val shade0 = 0.80f + (sp0 * 0.5f + 0.5f) * 0.28f
                val shade1 = 0.80f + (sp1 * 0.5f + 0.5f) * 0.28f

                addVertex(cx + n00x * rx, cy + n00y * ry, cz + n00z * rz, n00x, n00y, n00z, r * shade0, g * shade0, b * shade0, emissive, u0, v0)
                addVertex(cx + n10x * rx, cy + n10y * ry, cz + n10z * rz, n10x, n10y, n10z, r * shade0, g * shade0, b * shade0, emissive, u1, v0)
                addVertex(cx + n11x * rx, cy + n11y * ry, cz + n11z * rz, n11x, n11y, n11z, r * shade1, g * shade1, b * shade1, emissive, u1, v1)

                addVertex(cx + n00x * rx, cy + n00y * ry, cz + n00z * rz, n00x, n00y, n00z, r * shade0, g * shade0, b * shade0, emissive, u0, v0)
                addVertex(cx + n11x * rx, cy + n11y * ry, cz + n11z * rz, n11x, n11y, n11z, r * shade1, g * shade1, b * shade1, emissive, u1, v1)
                addVertex(cx + n01x * rx, cy + n01y * ry, cz + n01z * rz, n01x, n01y, n01z, r * shade1, g * shade1, b * shade1, emissive, u0, v1)
            }
        }
    }

    /** Smooth vertical capsule centered at origin (total height = bodyH + 2*radius) for organic human limbs & torsos! */
    fun addCapsuleY(radius: Float, bodyH: Float, stacks: Int, slices: Int, r: Float, g: Float, b: Float) {
        val halfH = bodyH * 0.5f
        val hemiStacks = (stacks / 2).coerceAtLeast(3)
        // Top hemisphere
        for (i in 0 until hemiStacks) {
            val phi0 = (i.toFloat() / hemiStacks) * (PI.toFloat() * 0.5f)
            val phi1 = ((i + 1).toFloat() / hemiStacks) * (PI.toFloat() * 0.5f)
            val cp0 = cos(phi0); val sp0 = sin(phi0)
            val cp1 = cos(phi1); val sp1 = sin(phi1)
            for (j in 0 until slices) {
                val t0 = (j.toFloat() / slices) * (2f * PI.toFloat())
                val t1 = ((j + 1).toFloat() / slices) * (2f * PI.toFloat())
                val ct0 = cos(t0); val st0 = sin(t0)
                val ct1 = cos(t1); val st1 = sin(t1)
                val x00 = cp0 * ct0; val y00 = sp0; val z00 = cp0 * st0
                val x10 = cp0 * ct1; val y10 = sp0; val z10 = cp0 * st1
                val x11 = cp1 * ct1; val y11 = sp1; val z11 = cp1 * st1
                val x01 = cp1 * ct0; val y01 = sp1; val z01 = cp1 * st0
                addVertex(x00 * radius, halfH + y00 * radius, z00 * radius, x00, y00, z00, r, g, b)
                addVertex(x10 * radius, halfH + y10 * radius, z10 * radius, x10, y10, z10, r, g, b)
                addVertex(x11 * radius, halfH + y11 * radius, z11 * radius, x11, y11, z11, r, g, b)
                addVertex(x00 * radius, halfH + y00 * radius, z00 * radius, x00, y00, z00, r, g, b)
                addVertex(x11 * radius, halfH + y11 * radius, z11 * radius, x11, y11, z11, r, g, b)
                addVertex(x01 * radius, halfH + y01 * radius, z01 * radius, x01, y01, z01, r, g, b)
            }
        }
        // Smooth cylindrical shaft
        for (j in 0 until slices) {
            val t0 = (j.toFloat() / slices) * (2f * PI.toFloat())
            val t1 = ((j + 1).toFloat() / slices) * (2f * PI.toFloat())
            val ct0 = cos(t0); val st0 = sin(t0)
            val ct1 = cos(t1); val st1 = sin(t1)
            addVertex(ct0 * radius, -halfH, st0 * radius, ct0, 0f, st0, r, g, b)
            addVertex(ct1 * radius, -halfH, st1 * radius, ct1, 0f, st1, r, g, b)
            addVertex(ct1 * radius, halfH, st1 * radius, ct1, 0f, st1, r, g, b)
            addVertex(ct0 * radius, -halfH, st0 * radius, ct0, 0f, st0, r, g, b)
            addVertex(ct1 * radius, halfH, st1 * radius, ct1, 0f, st1, r, g, b)
            addVertex(ct0 * radius, halfH, st0 * radius, ct0, 0f, st0, r, g, b)
        }
        // Bottom hemisphere
        for (i in 0 until hemiStacks) {
            val phi0 = -(i.toFloat() / hemiStacks) * (PI.toFloat() * 0.5f)
            val phi1 = -((i + 1).toFloat() / hemiStacks) * (PI.toFloat() * 0.5f)
            val cp0 = cos(phi0); val sp0 = sin(phi0)
            val cp1 = cos(phi1); val sp1 = sin(phi1)
            for (j in 0 until slices) {
                val t0 = (j.toFloat() / slices) * (2f * PI.toFloat())
                val t1 = ((j + 1).toFloat() / slices) * (2f * PI.toFloat())
                val ct0 = cos(t0); val st0 = sin(t0)
                val ct1 = cos(t1); val st1 = sin(t1)
                val x00 = cp0 * ct0; val y00 = sp0; val z00 = cp0 * st0
                val x10 = cp0 * ct1; val y10 = sp0; val z10 = cp0 * st1
                val x11 = cp1 * ct1; val y11 = sp1; val z11 = cp1 * st1
                val x01 = cp1 * ct0; val y01 = sp1; val z01 = cp1 * st0
                addVertex(x00 * radius, -halfH + y00 * radius, z00 * radius, x00, y00, z00, r, g, b)
                addVertex(x11 * radius, -halfH + y11 * radius, z11 * radius, x11, y11, z11, r, g, b)
                addVertex(x10 * radius, -halfH + y10 * radius, z10 * radius, x10, y10, z10, r, g, b)
                addVertex(x00 * radius, -halfH + y00 * radius, z00 * radius, x00, y00, z00, r, g, b)
                addVertex(x01 * radius, -halfH + y01 * radius, z01 * radius, x01, y01, z01, r, g, b)
                addVertex(x11 * radius, -halfH + y11 * radius, z11 * radius, x11, y11, z11, r, g, b)
            }
        }
    }

    fun build(): GpuMesh {
        val buf = ByteBuffer.allocateDirect(count * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        buf.put(data, 0, count)
        buf.position(0)
        return GpuMesh(buf, count / 12)
    }
}

object MeshBuilder {

    fun buildCityBatches(world: CityWorld): CityRenderBatches {
        val grass = MeshAccumulator(4000)
        val sand = MeshAccumulator(4000)
        val asphalt = MeshAccumulator(16000)
        val sidewalk = MeshAccumulator(16000)
        val glassTowers = MeshAccumulator(42000)
        val brickBuildings = MeshAccumulator(36000)
        val details = MeshAccumulator(180000)
        val ocean = MeshAccumulator(2000)

        // 1. Textured Grass base
        grass.addQuad(
            -160f, CityConfig.GROUND_Y, -160f,
            -160f, CityConfig.GROUND_Y, 140f,
            140f, CityConfig.GROUND_Y, 140f,
            140f, CityConfig.GROUND_Y, -160f,
            0f, 1f, 0f, 0.90f, 0.94f, 0.88f,
            u0 = 0f, v0 = 0f, u1 = 22f, v1 = 22f
        )

        // 2. Textured sandy coastal beaches
        sand.addQuad(
            -165f, -0.35f, 138f,
            -165f, -0.35f, 166f,
            166f, -0.35f, 166f,
            166f, -0.35f, 138f,
            0f, 1f, 0f, 1f, 0.96f, 0.90f,
            u0 = 0f, v0 = 0f, u1 = 18f, v1 = 2.4f
        )
        sand.addQuad(
            138f, -0.35f, -165f,
            138f, -0.35f, 166f,
            166f, -0.35f, 166f,
            166f, -0.35f, -165f,
            0f, 1f, 0f, 1f, 0.96f, 0.90f,
            u0 = 0f, v0 = 0f, u1 = 2.4f, v1 = 18f
        )

        // 3. Textured Ocean sheet (UVs scrolled live in renderer for realistic waves!)
        ocean.addQuad(
            -280f, CityConfig.WATER_Y, 138f,
            -280f, CityConfig.WATER_Y, 460f,
            460f, CityConfig.WATER_Y, 460f,
            460f, CityConfig.WATER_Y, 138f,
            0f, 1f, 0f, 0.88f, 0.95f, 1.0f, emissive = 0.08f,
            u0 = 0f, v0 = 0f, u1 = 24f, v1 = 12f
        )
        ocean.addQuad(
            138f, CityConfig.WATER_Y, -280f,
            138f, CityConfig.WATER_Y, 460f,
            460f, CityConfig.WATER_Y, 460f,
            460f, CityConfig.WATER_Y, -280f,
            0f, 1f, 0f, 0.88f, 0.95f, 1.0f, emissive = 0.08f,
            u0 = 0f, v0 = 0f, u1 = 12f, v1 = 24f
        )

        // Wooden Coastal Pier extending out over the ocean!
        val pierX = 0f
        details.addBox(pierX, 0.25f, 158f, 11f, 0.45f, 44f, 0.46f, 0.32f, 0.20f)
        for (pz in 140..178 step 8) {
            details.addCylinderY(pierX - 5f, -3.5f, 0.9f, pz.toFloat(), 0.34f, 0.30f, 6, 0.30f, 0.21f, 0.14f)
            details.addCylinderY(pierX + 5f, -3.5f, 0.9f, pz.toFloat(), 0.34f, 0.30f, 6, 0.30f, 0.21f, 0.14f)
            // Pier bollard lanterns
            details.addBox(pierX - 5f, 1.15f, pz.toFloat(), 0.36f, 0.30f, 0.36f, 1f, 0.84f, 0.48f, emissive = 0.9f)
            details.addBox(pierX + 5f, 1.15f, pz.toFloat(), 0.36f, 0.30f, 0.36f, 1f, 0.84f, 0.48f, emissive = 0.9f)
        }

        // Low coastal concrete seawall perimeter + warning rail
        val lim = CityConfig.WORLD_LIMIT + 1.5f
        details.addBox(0f, 0.55f, lim, lim * 2f, 1.1f, 1.0f, 0.72f, 0.74f, 0.78f)
        details.addBox(0f, 0.55f, -lim, lim * 2f, 1.1f, 1.0f, 0.72f, 0.74f, 0.78f)
        details.addBox(lim, 0.55f, 0f, 1.0f, 1.1f, lim * 2f, 0.72f, 0.74f, 0.78f)
        details.addBox(-lim, 0.55f, 0f, 1.0f, 1.1f, lim * 2f, 0.72f, 0.74f, 0.78f)
        // Pier opening marker lights
        details.addBox(-6f, 1.2f, lim, 0.8f, 0.4f, 1.2f, 1f, 0.55f, 0.12f, emissive = 0.9f)
        details.addBox(6f, 1.2f, lim, 0.8f, 0.4f, 1.2f, 1f, 0.55f, 0.12f, emissive = 0.9f)

        // 4. Textured Asphalt Roads
        val rLen = 264f
        for (rc in CityConfig.ROAD_CENTERS) {
            asphalt.addQuad(
                rc - CityConfig.ROAD_HALF, CityConfig.ROAD_Y, -rLen / 2f,
                rc - CityConfig.ROAD_HALF, CityConfig.ROAD_Y, rLen / 2f,
                rc + CityConfig.ROAD_HALF, CityConfig.ROAD_Y, rLen / 2f,
                rc + CityConfig.ROAD_HALF, CityConfig.ROAD_Y, -rLen / 2f,
                0f, 1f, 0f, 0.94f, 0.95f, 0.98f,
                u0 = 0f, v0 = 0f, u1 = 1.6f, v1 = 22f
            )
            asphalt.addQuad(
                -rLen / 2f, CityConfig.ROAD_Y + 0.005f, rc - CityConfig.ROAD_HALF,
                -rLen / 2f, CityConfig.ROAD_Y + 0.005f, rc + CityConfig.ROAD_HALF,
                rLen / 2f, CityConfig.ROAD_Y + 0.005f, rc + CityConfig.ROAD_HALF,
                rLen / 2f, CityConfig.ROAD_Y + 0.005f, rc - CityConfig.ROAD_HALF,
                0f, 1f, 0f, 0.94f, 0.95f, 0.98f,
                u0 = 0f, v0 = 0f, u1 = 22f, v1 = 1.6f
            )
        }

        // 5. Crisp Yellow Centerlines, White Edge Lines & Crosswalks
        for (rc in CityConfig.ROAD_CENTERS) {
            for (seg in -120..120 step 12) {
                if (CityConfig.ROAD_CENTERS.any { abs(seg - it) < 11.5f }) continue
                // Double yellow dash on main avenues
                details.addQuad(
                    rc - 0.18f, CityConfig.STRIPE_Y, seg - 2.8f,
                    rc - 0.18f, CityConfig.STRIPE_Y, seg + 2.8f,
                    rc + 0.18f, CityConfig.STRIPE_Y, seg + 2.8f,
                    rc + 0.18f, CityConfig.STRIPE_Y, seg - 2.8f,
                    0f, 1f, 0f, 0.96f, 0.78f, 0.16f, emissive = 0.08f
                )
                details.addQuad(
                    seg - 2.8f, CityConfig.STRIPE_Y, rc - 0.18f,
                    seg - 2.8f, CityConfig.STRIPE_Y, rc + 0.18f,
                    seg + 2.8f, CityConfig.STRIPE_Y, rc + 0.18f,
                    seg + 2.8f, CityConfig.STRIPE_Y, rc - 0.18f,
                    0f, 1f, 0f, 0.96f, 0.78f, 0.16f, emissive = 0.08f
                )
                // Crisp white road shoulder lines
                for (side in floatArrayOf(-7.2f, 7.2f)) {
                    details.addQuad(
                        rc + side - 0.10f, CityConfig.STRIPE_Y, seg - 5.9f,
                        rc + side - 0.10f, CityConfig.STRIPE_Y, seg + 5.9f,
                        rc + side + 0.10f, CityConfig.STRIPE_Y, seg + 5.9f,
                        rc + side + 0.10f, CityConfig.STRIPE_Y, seg - 5.9f,
                        0f, 1f, 0f, 0.86f, 0.88f, 0.92f
                    )
                    details.addQuad(
                        seg - 5.9f, CityConfig.STRIPE_Y, rc + side - 0.10f,
                        seg - 5.9f, CityConfig.STRIPE_Y, rc + side + 0.10f,
                        seg + 5.9f, CityConfig.STRIPE_Y, rc + side + 0.10f,
                        seg + 5.9f, CityConfig.STRIPE_Y, rc + side - 0.10f,
                        0f, 1f, 0f, 0.86f, 0.88f, 0.92f
                    )
                }
            }
        }
        // Crosswalks + cantilevered traffic light poles at central intersections!
        for (rx in CityConfig.ROAD_CENTERS) {
            for (rz in CityConfig.ROAD_CENTERS) {
                for (stripe in -5..5 step 2) {
                    val s = stripe * 1.2f
                    details.addQuad(
                        rx + s - 0.36f, CityConfig.STRIPE_Y, rz + 9.0f,
                        rx + s - 0.36f, CityConfig.STRIPE_Y, rz + 11.4f,
                        rx + s + 0.36f, CityConfig.STRIPE_Y, rz + 11.4f,
                        rx + s + 0.36f, CityConfig.STRIPE_Y, rz + 9.0f,
                        0f, 1f, 0f, 0.90f, 0.92f, 0.95f
                    )
                    details.addQuad(
                        rx + s - 0.36f, CityConfig.STRIPE_Y, rz - 11.4f,
                        rx + s - 0.36f, CityConfig.STRIPE_Y, rz - 9.0f,
                        rx + s + 0.36f, CityConfig.STRIPE_Y, rz - 9.0f,
                        rx + s + 0.36f, CityConfig.STRIPE_Y, rz - 11.4f,
                        0f, 1f, 0f, 0.90f, 0.92f, 0.95f
                    )
                }
                // Cantilevered steel traffic light gantry on inner intersections
                if (abs(rx) <= 60f && abs(rz) <= 60f) {
                    val px = rx + 9.2f
                    val pz = rz + 9.2f
                    details.addCylinderY(px, CityConfig.SIDEWALK_Y, 6.8f, pz, 0.18f, 0.14f, 6, 0.22f, 0.25f, 0.30f)
                    details.addBox(rx + 4.8f, 6.6f, pz, 8.8f, 0.18f, 0.18f, 0.22f, 0.25f, 0.30f)
                    details.addBox(rx + 2.8f, 6.2f, pz, 0.56f, 1.35f, 0.44f, 0.10f, 0.12f, 0.14f)
                    // Red/Amber/Green subtle glowing signal housings
                    details.addBox(rx + 2.8f, 6.62f, pz - 0.22f, 0.28f, 0.28f, 0.08f, 1.0f, 0.18f, 0.20f, emissive = 1.1f)
                    details.addBox(rx + 2.8f, 6.20f, pz - 0.22f, 0.28f, 0.28f, 0.08f, 1.0f, 0.78f, 0.14f, emissive = 0.25f)
                    details.addBox(rx + 2.8f, 5.78f, pz - 0.22f, 0.28f, 0.28f, 0.08f, 0.14f, 0.96f, 0.42f, emissive = 0.95f)
                }
            }
        }

        // 6. Textured Concrete Sidewalks + crisp dark curbs + street furniture (benches, hydrants, bollards)
        for ((idx, sw) in world.sidewalks.withIndex()) {
            sidewalk.addBox(
                sw.x, CityConfig.SIDEWALK_Y * 0.5f, sw.z,
                sw.width, CityConfig.SIDEWALK_Y, sw.depth,
                0.96f, 0.97f, 0.99f, topTint = 1.02f, sideShade = 0.72f,
                uvTileX = 6f, uvTileY = 0.12f, uvTileZ = 6f
            )
            // Corner fire hydrant + roadside bench on alternating blocks
            val hx = sw.x - sw.width * 0.43f
            val hz = sw.z + sw.depth * 0.43f
            details.addCylinderY(hx, CityConfig.SIDEWALK_Y, CityConfig.SIDEWALK_Y + 0.78f, hz, 0.18f, 0.15f, 8, 0.78f, 0.14f, 0.12f)
            details.addSphere(hx, CityConfig.SIDEWALK_Y + 0.78f, hz, 0.16f, 0.14f, 0.16f, 4, 8, 0.80f, 0.15f, 0.13f)
            details.addBox(hx, CityConfig.SIDEWALK_Y + 0.62f, hz, 0.44f, 0.12f, 0.12f, 0.78f, 0.14f, 0.12f)

            if (idx % 2 == 0) {
                val bx = sw.x + 8f
                val bz = sw.z + sw.depth * 0.44f
                // Wooden park bench with dark iron legs
                details.addBox(bx, CityConfig.SIDEWALK_Y + 0.46f, bz, 2.2f, 0.12f, 0.64f, 0.52f, 0.34f, 0.18f)
                details.addBox(bx, CityConfig.SIDEWALK_Y + 0.76f, bz - 0.26f, 2.2f, 0.46f, 0.10f, 0.52f, 0.34f, 0.18f)
                details.addBox(bx - 0.88f, CityConfig.SIDEWALK_Y + 0.23f, bz, 0.12f, 0.46f, 0.52f, 0.16f, 0.18f, 0.22f)
                details.addBox(bx + 0.88f, CityConfig.SIDEWALK_Y + 0.23f, bz, 0.12f, 0.46f, 0.52f, 0.16f, 0.18f, 0.22f)
            }
        }

        // 7. Cool-Down Repair Garage bay
        val g = world.repairGarage
        details.addHorizontalDisc(g.x, CityConfig.SIDEWALK_Y + 0.04f, g.z + 2f, 7.6f, 24, 0.12f, 0.86f, 0.46f, emissive = 0.72f)
        details.addHorizontalRing(g.x, CityConfig.SIDEWALK_Y + 0.07f, g.z + 2f, 6.2f, 7.6f, 24, 0.42f, 1f, 0.66f, emissive = 1.0f)
        details.addBox(g.x - 8.5f, 3.6f, g.z + 4f, 1.0f, 7.2f, 1.0f, 0.20f, 0.24f, 0.30f)
        details.addBox(g.x + 8.5f, 3.6f, g.z + 4f, 1.0f, 7.2f, 1.0f, 0.20f, 0.24f, 0.30f)
        details.addBox(g.x, 7.1f, g.z + 4f, 18.2f, 1.1f, 1.5f, 0.16f, 0.94f, 0.50f, emissive = 0.95f)

        // 8. Textured Architectural Skyscrapers & Masonry Buildings!
        for (b in world.buildings) {
            val isGlass = b.style == BuildingStyle.SKYSCRAPER || b.style == BuildingStyle.GARAGE
            val target = if (isGlass) glassTowers else brickBuildings
            val tileX = (b.width / (if (isGlass) 12f else 9f)).coerceAtLeast(1f)
            val tileY = (b.height / (if (isGlass) 14f else 10f)).coerceAtLeast(1f)
            val tileZ = (b.depth / (if (isGlass) 12f else 9f)).coerceAtLeast(1f)

            // Subtle realistic tint keeping texture crisp & architectural
            val br = if (isGlass) (0.76f + b.r * 0.42f).coerceAtMost(1f) else (0.78f + b.r * 0.38f).coerceAtMost(1f)
            val bg = if (isGlass) (0.78f + b.g * 0.42f).coerceAtMost(1f) else (0.78f + b.g * 0.38f).coerceAtMost(1f)
            val bb = if (isGlass) (0.82f + b.b * 0.42f).coerceAtMost(1f) else (0.78f + b.b * 0.38f).coerceAtMost(1f)

            target.addBox(
                b.x, b.height * 0.5f + CityConfig.SIDEWALK_Y, b.z,
                b.width, b.height, b.depth,
                br, bg, bb,
                emissive = if (isGlass) 0.22f else 0.06f,
                topTint = 0.65f, sideShade = 0.92f,
                uvTileX = tileX, uvTileY = tileY, uvTileZ = tileZ
            )

            // Concrete rooftop parapet cap & ground storefront lobby canopy!
            details.addBox(
                b.x, b.height + CityConfig.SIDEWALK_Y + 0.35f, b.z,
                b.width + 0.6f, 0.7f, b.depth + 0.6f,
                0.28f, 0.31f, 0.37f
            )
            if (b.height >= 12f) {
                // Ground-floor awning/overhang canopy for realistic street-level scale
                details.addBox(
                    b.x, CityConfig.SIDEWALK_Y + 3.4f, b.z + b.depth * 0.5f + 0.85f,
                    b.width * 0.72f, 0.26f, 1.8f,
                    b.accentR * 0.7f, b.accentG * 0.7f, b.accentB * 0.7f
                )
            }
            // Subtle architectural neon roofline trim on towers
            if (b.neonBand && b.height >= 14f) {
                details.addBox(
                    b.x, b.height + CityConfig.SIDEWALK_Y - 0.55f, b.z,
                    b.width + 0.28f, 0.38f, b.depth + 0.28f,
                    b.accentR, b.accentG, b.accentB, emissive = 0.95f
                )
            }
            // Rooftop mechanical penthouses, corner spires & CLEAR PAINTED HELIPADS ('H') for landing!
            if (b.style == BuildingStyle.SKYSCRAPER) {
                val roofY = b.height + CityConfig.SIDEWALK_Y + 0.72f
                // Tuck AC penthouse neatly in the corner so the center stays open for landing!
                details.addBox(
                    b.x - b.width * 0.34f, roofY + 0.9f, b.z - b.depth * 0.34f,
                    b.width * 0.22f, 1.8f, b.depth * 0.22f,
                    0.30f, 0.33f, 0.39f
                )
                // Painted circular landing pad + yellow ring + bold white 'H' + 4 glowing corner beacons!
                val padR = (minOf(b.width, b.depth) * 0.34f).coerceIn(3.8f, 6.2f)
                details.addHorizontalDisc(b.x, roofY + 0.02f, b.z, padR, 24, 0.16f, 0.18f, 0.22f)
                details.addHorizontalRing(b.x, roofY + 0.04f, b.z, padR - 0.38f, padR, 24, 1.0f, 0.80f, 0.12f, emissive = 0.65f)
                // Bold crisp white 'H' inside the helipad circle
                val hSize = padR * 0.42f
                details.addQuad(b.x - hSize, roofY + 0.05f, b.z - hSize, b.x - hSize, roofY + 0.05f, b.z + hSize, b.x - hSize + 0.45f, roofY + 0.05f, b.z + hSize, b.x - hSize + 0.45f, roofY + 0.05f, b.z - hSize, 0f, 1f, 0f, 0.94f, 0.96f, 1.0f, emissive = 0.45f)
                details.addQuad(b.x + hSize - 0.45f, roofY + 0.05f, b.z - hSize, b.x + hSize - 0.45f, roofY + 0.05f, b.z + hSize, b.x + hSize, roofY + 0.05f, b.z + hSize, b.x + hSize, roofY + 0.05f, b.z - hSize, 0f, 1f, 0f, 0.94f, 0.96f, 1.0f, emissive = 0.45f)
                details.addQuad(b.x - hSize, roofY + 0.05f, b.z - 0.25f, b.x - hSize, roofY + 0.05f, b.z + 0.25f, b.x + hSize, roofY + 0.05f, b.z + 0.25f, b.x + hSize, roofY + 0.05f, b.z - 0.25f, 0f, 1f, 0f, 0.94f, 0.96f, 1.0f, emissive = 0.45f)
                // 4 corner illuminated aviation pad beacons (cyan/amber)
                val cxOff = b.width * 0.44f
                val czOff = b.depth * 0.44f
                for (sx in floatArrayOf(-1f, 1f)) {
                    for (sz in floatArrayOf(-1f, 1f)) {
                        details.addBox(b.x + sx * cxOff, roofY + 0.16f, b.z + sz * czOff, 0.42f, 0.32f, 0.42f, 0.10f, 0.92f, 1.0f, emissive = 1.6f)
                    }
                }
                // Corner aviation spire with red warning beacon (clear of landing center!)
                if (b.height > 26f) {
                    val spX = b.x - b.width * 0.34f
                    val spZ = b.z - b.depth * 0.34f
                    val spireBase = roofY + 1.8f
                    details.addCylinderY(spX, spireBase, spireBase + 8.5f, spZ, 0.16f, 0.04f, 5, 0.62f, 0.66f, 0.72f)
                    details.addBox(spX, spireBase + 8.6f, spZ, 0.48f, 0.48f, 0.48f, 1.0f, 0.14f, 0.18f, emissive = 1.8f)
                }
            }
            if (b.style == BuildingStyle.MIDRISE && b.id % 2 == 0) {
                // Classic cylindrical wooden rooftop water tower
                val roofY = b.height + CityConfig.SIDEWALK_Y + 0.7f
                val wx = b.x + b.width * 0.22f
                val wz = b.z + b.depth * 0.20f
                details.addCylinderY(wx, roofY, roofY + 1.4f, wz, 1.2f, 1.2f, 6, 0.22f, 0.24f, 0.28f)
                details.addCylinderY(wx, roofY + 1.4f, roofY + 3.6f, wz, 1.45f, 1.45f, 8, 0.52f, 0.38f, 0.26f)
                details.addCylinderY(wx, roofY + 3.6f, roofY + 4.4f, wz, 1.55f, 0.1f, 8, 0.34f, 0.26f, 0.20f)
            }
            if (b.style == BuildingStyle.PLAZA) {
                details.addHorizontalDisc(b.x, b.height + CityConfig.SIDEWALK_Y + 0.08f, b.z, 3.2f, 20, 0.08f, 0.78f, 0.96f, emissive = 0.5f)
                details.addCylinderY(b.x, b.height + CityConfig.SIDEWALK_Y, b.height + CityConfig.SIDEWALK_Y + 3.2f, b.z, 0.85f, 0.48f, 10, 0.80f, 0.83f, 0.88f)
            }
        }

        // 9. Stunt Ramps with brushed steel deck & glowing launch chevron markers
        for (ramp in world.ramps) {
            val c = cos(ramp.yaw)
            val s = sin(ramp.yaw)
            val hw = ramp.width * 0.5f
            val hl = ramp.length * 0.5f
            fun tx(lx: Float, lz: Float) = ramp.x + lx * c + lz * s
            fun tz(lx: Float, lz: Float) = ramp.z - lx * s + lz * c

            val yLow = CityConfig.ROAD_Y + 0.02f
            val yHigh = CityConfig.ROAD_Y + ramp.height

            details.addQuad(
                tx(-hw, -hl), yLow, tz(-hw, -hl),
                tx(hw, -hl), yLow, tz(hw, -hl),
                tx(hw, hl), yHigh, tz(hw, hl),
                tx(-hw, hl), yHigh, tz(-hw, hl),
                0f, 0.92f, 0.35f, 0.26f, 0.29f, 0.35f
            )
            // Illuminated hazard launch lip
            details.addQuad(
                tx(-hw, hl - 1.3f), yHigh - 0.32f, tz(-hw, hl - 1.3f),
                tx(hw, hl - 1.3f), yHigh - 0.32f, tz(hw, hl - 1.3f),
                tx(hw, hl), yHigh + 0.04f, tz(hw, hl),
                tx(-hw, hl), yHigh + 0.04f, tz(-hw, hl),
                0f, 0.92f, 0.35f, 1.0f, 0.56f, 0.10f, emissive = 0.85f
            )
            // Structural side skirts
            details.addQuad(
                tx(-hw, hl), yLow, tz(-hw, hl),
                tx(hw, hl), yLow, tz(hw, hl),
                tx(hw, hl), yHigh, tz(hw, hl),
                tx(-hw, hl), yHigh, tz(-hw, hl),
                s, 0f, c, 0.18f, 0.20f, 0.24f
            )
            details.addTri(
                tx(-hw, -hl), yLow, tz(-hw, -hl),
                tx(-hw, hl), yHigh, tz(-hw, hl),
                tx(-hw, hl), yLow, tz(-hw, hl),
                -c, 0f, s, 0.88f, 0.48f, 0.12f, emissive = 0.18f
            )
            details.addTri(
                tx(hw, -hl), yLow, tz(hw, -hl),
                tx(hw, hl), yLow, tz(hw, hl),
                tx(hw, hl), yHigh, tz(hw, hl),
                c, 0f, -s, 0.88f, 0.48f, 0.12f, emissive = 0.18f
            )
        }

        // 10. Multi-layered lush Palm & Oak Trees
        for (t in world.trees) {
            val baseY = CityConfig.SIDEWALK_Y
            if (t.style == TreeStyle.PALM) {
                val h = 7.2f * t.scale
                // Segmented slightly curving palm trunk
                details.addCylinderY(t.x, baseY, baseY + h * 0.5f, t.z, 0.38f * t.scale, 0.29f * t.scale, 7, 0.44f, 0.31f, 0.19f)
                details.addCylinderY(t.x + 0.14f, baseY + h * 0.5f, baseY + h, t.z, 0.29f * t.scale, 0.20f * t.scale, 7, 0.48f, 0.34f, 0.21f)
                val crownX = t.x + 0.14f
                val crownY = baseY + h
                // Two lush drooping rings of fronds (9 total for fuller silhouette!)
                for (k in 0 until 9) {
                    val ang = k * (2f * PI.toFloat() / 9f)
                    val len = (if (k % 2 == 0) 3.2f else 2.5f) * t.scale
                    val dx = cos(ang) * len
                    val dz = sin(ang) * len
                    val px = -sin(ang) * 0.52f * t.scale
                    val pz = cos(ang) * 0.52f * t.scale
                    val drop = if (k % 2 == 0) -0.95f * t.scale else 0.15f * t.scale
                    val gr = if (k % 2 == 0) 0.16f else 0.22f
                    val gg = if (k % 2 == 0) 0.54f else 0.68f
                    details.addTri(
                        crownX + px, crownY + 0.1f, t.z + pz,
                        crownX - px, crownY + 0.1f, t.z - pz,
                        crownX + dx, crownY + drop, t.z + dz,
                        0f, 1f, 0f, gr, gg, 0.22f
                    )
                }
            } else {
                val h = 3.5f * t.scale
                details.addCylinderY(t.x, baseY, baseY + h, t.z, 0.36f * t.scale, 0.22f * t.scale, 7, 0.34f, 0.24f, 0.15f)
                // Organic multi-sphere shaded leafy canopy (fast low-overhead smooth geometry!)
                details.addSphere(t.x, baseY + h + 1.45f * t.scale, t.z, 1.85f * t.scale, 1.35f * t.scale, 1.85f * t.scale, 4, 7, 0.15f, 0.36f, 0.16f)
                details.addSphere(t.x + 1.05f * t.scale, baseY + h + 0.95f * t.scale, t.z + 0.72f * t.scale, 1.25f * t.scale, 1.05f * t.scale, 1.25f * t.scale, 4, 6, 0.18f, 0.42f, 0.19f)
                details.addSphere(t.x - 0.92f * t.scale, baseY + h + 1.85f * t.scale, t.z - 0.55f * t.scale, 1.35f * t.scale, 1.10f * t.scale, 1.35f * t.scale, 4, 6, 0.20f, 0.46f, 0.21f)
            }
        }

        // 11. Gooseneck Streetlamps with warm glowing housings
        for (lp in world.lamps) {
            val baseY = CityConfig.SIDEWALK_Y
            details.addCylinderY(lp.x, baseY, baseY + 6.4f, lp.z, 0.15f, 0.10f, 6, 0.20f, 0.23f, 0.28f)
            val armX = cos(lp.yaw) * 0.95f
            val armZ = sin(lp.yaw) * 0.95f
            details.addBox(lp.x + armX * 0.5f, baseY + 6.45f, lp.z + armZ * 0.5f, 1.2f, 0.14f, 0.14f, 0.22f, 0.25f, 0.30f)
            details.addBox(lp.x + armX * 0.7f, baseY + 6.30f, lp.z + armZ * 0.7f, 0.68f, 0.18f, 0.44f, 1.0f, 0.88f, 0.58f, emissive = 1.2f)
        }

        return CityRenderBatches(
            grassMesh = grass.build(),
            sandMesh = sand.build(),
            asphaltMesh = asphalt.build(),
            sidewalkMesh = sidewalk.build(),
            glassTowersMesh = glassTowers.build(),
            brickBuildingsMesh = brickBuildings.build(),
            detailsMesh = details.build(),
            oceanMesh = ocean.build()
        )
    }

    fun buildUnitBox(): GpuMesh {
        val m = MeshAccumulator(800)
        m.addBox(0f, 0f, 0f, 1f, 1f, 1f, 1f, 1f, 1f)
        return m.build()
    }

    fun buildShadowDisc(): GpuMesh {
        // UV-mapped unit quad sampled with radial soft contact-shadow texture!
        val m = MeshAccumulator(240)
        m.addQuad(
            -1f, 0f, -1f,
            1f, 0f, -1f,
            1f, 0f, 1f,
            -1f, 0f, 1f,
            0f, 1f, 0f, 1f, 1f, 1f,
            emissive = 0f, u0 = 0f, v0 = 0f, u1 = 1f, v1 = 1f
        )
        return m.build()
    }

    /** Smooth unit sphere (diameter 1) for realistic rounded heads, shoulders, elbows, knees & foliage. */
    fun buildSphere(stacks: Int = 8, slices: Int = 12): GpuMesh {
        val m = MeshAccumulator(stacks * slices * 72 + 128)
        m.addSphere(0f, 0f, 0f, 0.5f, 0.5f, 0.5f, stacks, slices, 1f, 1f, 1f)
        return m.build()
    }

    /** Smooth vertical capsule (total height 1.0, diameter 0.50) for realistic tapered limbs & torsos. */
    fun buildCapsuleY(stacks: Int = 6, slices: Int = 10): GpuMesh {
        val m = MeshAccumulator(stacks * slices * 96 + 512)
        m.addCapsuleY(0.25f, 0.50f, stacks, slices, 1f, 1f, 1f)
        return m.build()
    }

    /** Smooth Z-axis cylinder (length 1.0, diameter 1.0) for tank cannon barrels, rockets, exhausts & turbines. */
    fun buildCylinderZ(segments: Int = 12): GpuMesh {
        val m = MeshAccumulator(segments * 96 + 128)
        val step = (2.0 * PI / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            m.addVertex(c0 * 0.5f, s0 * 0.5f, -0.5f, c0, s0, 0f, 1f, 1f, 1f)
            m.addVertex(c1 * 0.5f, s1 * 0.5f, -0.5f, c1, s1, 0f, 1f, 1f, 1f)
            m.addVertex(c1 * 0.5f, s1 * 0.5f, 0.5f, c1, s1, 0f, 1f, 1f, 1f)
            m.addVertex(c0 * 0.5f, s0 * 0.5f, -0.5f, c0, s0, 0f, 1f, 1f, 1f)
            m.addVertex(c1 * 0.5f, s1 * 0.5f, 0.5f, c1, s1, 0f, 1f, 1f, 1f)
            m.addVertex(c0 * 0.5f, s0 * 0.5f, 0.5f, c0, s0, 0f, 1f, 1f, 1f)
            // Front & rear caps
            m.addTri(0f, 0f, 0.5f, c0 * 0.5f, s0 * 0.5f, 0.5f, c1 * 0.5f, s1 * 0.5f, 0.5f, 0f, 0f, 1f, 1f, 1f, 1f)
            m.addTri(0f, 0f, -0.5f, c1 * 0.5f, s1 * 0.5f, -0.5f, c0 * 0.5f, s0 * 0.5f, -0.5f, 0f, 0f, -1f, 1f, 1f, 1f)
        }
        return m.build()
    }

    fun buildRing(): GpuMesh {
        val m = MeshAccumulator(2400)
        m.addHorizontalRing(0f, 0f, 0f, 0.80f, 1.0f, 28, 1f, 1f, 1f, emissive = 1f)
        return m.build()
    }

    /** Soft fan-shaped projected headlight beam quad on road! */
    fun buildLightCone(): GpuMesh {
        val m = MeshAccumulator(240)
        m.addQuad(
            -0.55f, 0f, 0f,
            0.55f, 0f, 0f,
            3.2f, 0f, 13.5f,
            -3.2f, 0f, 13.5f,
            0f, 1f, 0f, 1.0f, 0.96f, 0.82f, emissive = 1.6f
        )
        return m.build()
    }

    /** Realistic coastal sky dome sphere (inside-facing normals bypassed by disabling culling). */
    fun buildSkyDome(): GpuMesh {
        val m = MeshAccumulator(16000)
        val rings = 12
        val slices = 24
        val r = 320f
        for (i in 0 until rings) {
            val phi0 = (i.toFloat() / rings) * (PI.toFloat() * 0.62f) - 0.14f
            val phi1 = ((i + 1).toFloat() / rings) * (PI.toFloat() * 0.62f) - 0.14f
            val y0 = sin(phi0) * r; val r0 = cos(phi0) * r
            val y1 = sin(phi1) * r; val r1 = cos(phi1) * r
            // Height ratio baked into UV.y for smooth atmospheric Rayleigh scattering shader!
            val v0 = (i.toFloat() / rings).coerceIn(0f, 1f)
            val v1 = ((i + 1).toFloat() / rings).coerceIn(0f, 1f)
            for (j in 0 until slices) {
                val t0 = (j.toFloat() / slices) * (2f * PI.toFloat())
                val t1 = ((j + 1).toFloat() / slices) * (2f * PI.toFloat())
                val c0 = cos(t0); val s0 = sin(t0)
                val c1 = cos(t1); val s1 = sin(t1)
                m.addQuad(
                    c0 * r0, y0, s0 * r0,
                    c1 * r0, y0, s1 * r0,
                    c1 * r1, y1, s1 * r1,
                    c0 * r1, y1, s0 * r1,
                    0f, 1f, 0f, 1f, 1f, 1f,
                    u0 = 0f, v0 = v0, u1 = 1f, v1 = v1
                )
            }
        }
        return m.build()
    }
}
