package com.example.game.gl

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.opengl.GLES20
import android.opengl.GLUtils
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates crisp, seamless procedural textures uploaded directly to OpenGL with mipmaps.
 * Zero external asset downloads, zero APK bloat, massive boost to visual realism!
 */
class ProceduralTextures(
    val whiteTex: Int,
    val asphaltTex: Int,
    val sidewalkTex: Int,
    val grassTex: Int,
    val glassBuildingTex: Int,
    val brickBuildingTex: Int,
    val sandTex: Int,
    val waterTex: Int
) {
    companion object {
        fun generateAll(): ProceduralTextures {
            return ProceduralTextures(
                whiteTex = uploadSolidWhite(),
                asphaltTex = uploadBitmap(createAsphaltBitmap()),
                sidewalkTex = uploadBitmap(createSidewalkBitmap()),
                grassTex = uploadBitmap(createGrassBitmap()),
                glassBuildingTex = uploadBitmap(createGlassTowerBitmap()),
                brickBuildingTex = uploadBitmap(createBrickBuildingBitmap()),
                sandTex = uploadBitmap(createSandBitmap()),
                waterTex = uploadBitmap(createWaterBitmap())
            )
        }

        private fun uploadSolidWhite(): Int {
            val bmp = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(Color.WHITE)
            return uploadBitmap(bmp)
        }

        private fun uploadBitmap(bmp: Bitmap): Int {
            val ids = IntArray(1)
            GLES20.glGenTextures(1, ids, 0)
            val id = ids[0]
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
            bmp.recycle()
            return id
        }

        /** Realistic speckled dark asphalt tarmac with subtle aggregate grain & wear lines. */
        private fun createAsphaltBitmap(): Bitmap {
            val s = 256
            val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
            val rng = Random(42)
            val px = IntArray(s * s)
            for (y in 0 until s) {
                // Subtle longitudinal tire-wear polish strips
                val wear = 0.06f * sin(y * Math.PI * 4.0 / s).toFloat()
                for (x in 0 until s) {
                    val grain = (rng.nextFloat() - 0.5f) * 0.14f
                    val coarse = (sin(x * 0.11) * cos(y * 0.09) * 0.035).toFloat()
                    val v = (0.24f + grain + coarse + wear).coerceIn(0.10f, 0.44f)
                    val r = (v * 242).toInt().coerceIn(0, 255)
                    val g = (v * 246).toInt().coerceIn(0, 255)
                    val b = (v * 255).toInt().coerceIn(0, 255)
                    px[y * s + x] = Color.rgb(r, g, b)
                }
            }
            bmp.setPixels(px, 0, s, 0, 0, s, s)
            // Subtle micro-cracks & aggregate specks
            val canvas = Canvas(bmp)
            val crackPaint = Paint().apply {
                color = Color.argb(65, 22, 24, 30)
                strokeWidth = 1.4f
                isAntiAlias = true
            }
            for (i in 0 until 6) {
                var cx = rng.nextFloat() * s
                var cy = rng.nextFloat() * s
                for (seg in 0 until 5) {
                    val nx = cx + (rng.nextFloat() - 0.5f) * 28f
                    val ny = cy + (rng.nextFloat() - 0.5f) * 28f
                    canvas.drawLine(cx, cy, nx, ny, crackPaint)
                    cx = nx; cy = ny
                }
            }
            return bmp
        }

        /** Realistic concrete sidewalk paving tiles with grout joints & weathering. */
        private fun createSidewalkBitmap(): Bitmap {
            val s = 256
            val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val rng = Random(99)
            canvas.drawColor(Color.rgb(174, 176, 180))

            val tileSize = 64
            val p = Paint()
            for (gy in 0 until 4) {
                for (gx in 0 until 4) {
                    val shade = 166 + rng.nextInt(-10, 14)
                    p.color = Color.rgb(shade, shade + 1, shade + 3)
                    canvas.drawRect(
                        (gx * tileSize + 2).toFloat(),
                        (gy * tileSize + 2).toFloat(),
                        ((gx + 1) * tileSize - 2).toFloat(),
                        ((gy + 1) * tileSize - 2).toFloat(),
                        p
                    )
                }
            }
            // Subtle concrete grain
            val px = IntArray(s * s)
            bmp.getPixels(px, 0, s, 0, 0, s, s)
            for (i in px.indices) {
                val c = px[i]
                val d = rng.nextInt(-9, 10)
                px[i] = Color.rgb(
                    (Color.red(c) + d).coerceIn(0, 255),
                    (Color.green(c) + d).coerceIn(0, 255),
                    (Color.blue(c) + d).coerceIn(0, 255)
                )
            }
            bmp.setPixels(px, 0, s, 0, 0, s, s)

            // Crisp expansion joints
            val line = Paint().apply {
                color = Color.rgb(92, 96, 104)
                strokeWidth = 2.5f
            }
            for (k in 0..4) {
                val pos = k * tileSize.toFloat()
                canvas.drawLine(pos, 0f, pos, s.toFloat(), line)
                canvas.drawLine(0f, pos, s.toFloat(), pos, line)
            }
            return bmp
        }

        /** Lush textured grass turf with fine blade variations. */
        private fun createGrassBitmap(): Bitmap {
            val s = 256
            val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
            val rng = Random(123)
            val px = IntArray(s * s)
            for (y in 0 until s) {
                for (x in 0 until s) {
                    val wave = (sin(x * 0.08) * sin(y * 0.08) * 16).toInt()
                    val n = rng.nextInt(-18, 19)
                    val r = (66 + wave / 2 + n / 2).coerceIn(28, 128)
                    val g = (128 + wave + n).coerceIn(72, 185)
                    val b = (58 + wave / 3 + n / 3).coerceIn(24, 110)
                    px[y * s + x] = Color.rgb(r, g, b)
                }
            }
            bmp.setPixels(px, 0, s, 0, 0, s, s)
            return bmp
        }

        /**
         * Architectural glass curtain-wall skyscraper facade!
         * Alpha channel marks window emissivity so glowing interior lights come alive at Sunset/Night!
         */
        private fun createGlassTowerBitmap(): Bitmap {
            val s = 256
            val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val rng = Random(777)

            // Steel mullion frame
            canvas.drawColor(Color.rgb(66, 76, 94))

            val cols = 8
            val rows = 8
            val cw = s / cols
            val rh = s / rows
            val p = Paint()
            val blindP = Paint()

            for (r in 0 until rows) {
                val floorTint = rng.nextInt(-8, 10)
                for (c in 0 until cols) {
                    val x0 = c * cw + 3f
                    val y0 = r * rh + 4f
                    val x1 = (c + 1) * cw - 3f
                    val y1 = (r + 1) * rh - 4f

                    val litRoll = rng.nextFloat()
                    when {
                        litRoll < 0.24f -> {
                            // Warm glowing office window (high alpha = strong night glow)
                            p.shader = LinearGradient(
                                x0, y0, x0, y1,
                                Color.argb(235, 255, 232, 178),
                                Color.argb(215, 236, 192, 118),
                                Shader.TileMode.CLAMP
                            )
                        }
                        litRoll < 0.36f -> {
                            // Cool LED cyan office window
                            p.shader = LinearGradient(
                                x0, y0, x0, y1,
                                Color.argb(225, 168, 226, 255),
                                Color.argb(200, 116, 186, 232),
                                Shader.TileMode.CLAMP
                            )
                        }
                        else -> {
                            // Reflective dark architectural sky-glass pane
                            val br = (82 + floorTint + rng.nextInt(-6, 8)).coerceIn(45, 130)
                            val bg = (112 + floorTint + rng.nextInt(-8, 10)).coerceIn(68, 162)
                            val bb = (148 + floorTint + rng.nextInt(-10, 14)).coerceIn(96, 200)
                            p.shader = LinearGradient(
                                x0, y0, x1, y1,
                                Color.rgb(br + 24, bg + 28, bb + 32),
                                Color.rgb(br - 18, bg - 18, bb - 14),
                                Shader.TileMode.CLAMP
                            )
                        }
                    }
                    canvas.drawRect(x0, y0, x1, y1, p)

                    // Subtle diagonal sky reflection highlight
                    if (litRoll >= 0.36f) {
                        blindP.color = Color.argb(38, 235, 245, 255)
                        canvas.drawLine(x0 + 2f, y1 - 2f, x1 - 4f, y0 + 2f, blindP)
                    }
                    // Horizontal window blinds detail on some panes
                    if (rng.nextFloat() < 0.35f) {
                        blindP.color = Color.argb(55, 36, 44, 58)
                        canvas.drawRect(x0, y0, x1, y0 + (y1 - y0) * 0.35f, blindP)
                    }
                }
            }

            // Crisp spandrel horizontal bands between floors
            val spandrel = Paint().apply { color = Color.rgb(52, 60, 74) }
            for (r in 0..rows) {
                val y = r * rh.toFloat()
                canvas.drawRect(0f, y - 2.5f, s.toFloat(), y + 2.5f, spandrel)
            }
            return bmp
        }

        /** Warm architectural masonry & recessed apartment windows texture. */
        private fun createBrickBuildingBitmap(): Bitmap {
            val s = 256
            val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val rng = Random(321)

            canvas.drawColor(Color.rgb(186, 174, 162))
            val mortar = Paint().apply {
                color = Color.rgb(154, 144, 134)
                strokeWidth = 1.2f
            }
            for (y in 0 until s step 16) {
                canvas.drawLine(0f, y.toFloat(), s.toFloat(), y.toFloat(), mortar)
            }

            val cols = 4
            val rows = 4
            val cw = s / cols
            val rh = s / rows
            val p = Paint()
            val frameP = Paint().apply { color = Color.rgb(222, 218, 212) }
            val sillP = Paint().apply { color = Color.rgb(122, 118, 114) }

            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val x0 = c * cw + 14f
                    val y0 = r * rh + 14f
                    val x1 = (c + 1) * cw - 14f
                    val y1 = (r + 1) * rh - 16f

                    // Window frame & sill ledge
                    canvas.drawRect(x0 - 3f, y0 - 3f, x1 + 3f, y1 + 3f, frameP)
                    canvas.drawRect(x0 - 5f, y1 + 1f, x1 + 5f, y1 + 6f, sillP)

                    val isLit = rng.nextFloat() < 0.34f
                    p.color = if (isLit) Color.rgb(255, 224, 152) else Color.rgb(58, 78, 108)
                    canvas.drawRect(x0, y0, x1, y1, p)

                    // Mullion crossbars
                    val bar = Paint().apply { color = Color.rgb(210, 206, 200); strokeWidth = 2f }
                    canvas.drawLine((x0 + x1) * 0.5f, y0, (x0 + x1) * 0.5f, y1, bar)
                    canvas.drawLine(x0, (y0 + y1) * 0.5f, x1, (y0 + y1) * 0.5f, bar)
                }
            }
            return bmp
        }

        /** Fine golden coastal sand texture. */
        private fun createSandBitmap(): Bitmap {
            val s = 128
            val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
            val rng = Random(55)
            val px = IntArray(s * s)
            for (y in 0 until s) {
                for (x in 0 until s) {
                    val ripple = (sin(y * 0.25 + sin(x * 0.08) * 1.4) * 10).toInt()
                    val g = rng.nextInt(-12, 13)
                    px[y * s + x] = Color.rgb(
                        (222 + ripple + g).coerceIn(170, 252),
                        (196 + ripple + g).coerceIn(145, 232),
                        (142 + ripple / 2 + g).coerceIn(95, 185)
                    )
                }
            }
            bmp.setPixels(px, 0, s, 0, 0, s, s)
            return bmp
        }

        /** Seamless ocean wave caustic shimmer texture. */
        private fun createWaterBitmap(): Bitmap {
            val s = 256
            val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
            val px = IntArray(s * s)
            for (y in 0 until s) {
                for (x in 0 until s) {
                    val w1 = sin(x * 0.098 + y * 0.049)
                    val w2 = cos(y * 0.123 - x * 0.074)
                    val w3 = sin((x + y) * 0.147)
                    val crest = ((w1 + w2 + w3) / 3.0).toFloat()
                    val foam = if (crest > 0.56f) (crest - 0.56f) * 2.1f else 0f
                    val r = (18 + crest * 18 + foam * 165).toInt().coerceIn(8, 225)
                    val g = (108 + crest * 34 + foam * 125).toInt().coerceIn(55, 240)
                    val b = (158 + crest * 42 + foam * 85).toInt().coerceIn(95, 255)
                    px[y * s + x] = Color.rgb(r, g, b)
                }
            }
            bmp.setPixels(px, 0, s, 0, 0, s, s)
            return bmp
        }
    }
}
