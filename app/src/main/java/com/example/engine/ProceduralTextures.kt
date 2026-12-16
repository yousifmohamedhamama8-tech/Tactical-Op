package com.example.engine

import android.opengl.GLES30
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Generates crisp, tileable procedural surface textures (256x256 mipmapped RGBA8) for each PBR material.
 * Eliminates flat plastic surfaces by baking concrete formwork seams, asphalt mineral grit,
 * corrugated steel ribs, CMU masonry courses, glass mullions, wood planks, and steppe earth noise.
 */
class ProceduralTextures {
    private val textureIds = HashMap<MaterialType, Int>()

    fun initAll() {
        release()
        for (mat in MaterialType.entries) {
            textureIds[mat] = createTextureFor(mat)
        }
    }

    fun getTextureId(mat: MaterialType): Int = textureIds[mat] ?: 0

    fun release() {
        if (textureIds.isEmpty()) return
        val ids = textureIds.values.toIntArray()
        GLES30.glDeleteTextures(ids.size, ids, 0)
        textureIds.clear()
    }

    private fun createTextureFor(mat: MaterialType): Int {
        val size = 256
        val bytes = ByteArray(size * size * 4)

        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                var r = 220f
                var g = 220f
                var b = 220f

                when (mat) {
                    MaterialType.CONCRETE -> {
                        val n1 = tileNoise(u, v, 8)
                        val n2 = tileNoise(u, v, 24)
                        val n3 = tileNoise(u, v, 64)
                        var shade = 212f + (n1 - 0.5f) * 28f + (n2 - 0.5f) * 18f + (n3 - 0.5f) * 14f
                        // Architectural cast concrete panel seams
                        if (x % 128 < 2 || y % 64 < 2) shade -= 34f
                        // Formwork tie holes
                        val lx = (x % 128) - 24
                        val ly = (y % 64) - 32
                        val lx2 = (x % 128) - 104
                        if (lx * lx + ly * ly < 6 || lx2 * lx2 + ly * ly < 6) shade -= 40f
                        r = shade
                        g = shade - 2f
                        b = shade - 5f
                    }

                    MaterialType.CONCRETE_PAVED -> {
                        val n1 = tileNoise(u, v, 10)
                        val n2 = tileNoise(u, v, 32)
                        val n3 = tileNoise(u, v, 64)
                        var shade = 216f + (n1 - 0.5f) * 24f + (n2 - 0.5f) * 16f + (n3 - 0.5f) * 12f
                        // Expansion joints every tile
                        if (x % 128 < 3 || y % 128 < 3) shade -= 46f
                        r = shade
                        g = shade - 2f
                        b = shade - 6f
                    }

                    MaterialType.ASPHALT -> {
                        val coarse = tileNoise(u, v, 12)
                        val mid = tileNoise(u, v, 32)
                        val grit = hash2D(x, y)
                        val tireWear = sin(u * PI * 4.0).toFloat() * 6f
                        var shade = 165f + (coarse - 0.5f) * 24f + (mid - 0.5f) * 20f + (grit - 0.5f) * 44f + tireWear
                        if (grit > 0.93f) shade += 22f // aggregate pebble sparkle
                        r = shade
                        g = shade
                        b = shade + 3f
                    }

                    MaterialType.CMU_BLOCK -> {
                        val row = y / 16
                        val offset = if (row % 2 == 0) 0 else 16
                        val bx = (x + offset) % 32
                        val by = y % 16
                        val blockHash = hash2D((x + offset) / 32, row)
                        val grit = tileNoise(u, v, 48)
                        var shade = 212f + (blockHash - 0.5f) * 24f + (grit - 0.5f) * 18f
                        if (bx < 2 || by < 2) shade -= 48f // mortar line
                        r = shade
                        g = shade - 3f
                        b = shade - 7f
                    }

                    MaterialType.METAL_CORRUGATED -> {
                        val rib = sin(u * PI * 32.0).toFloat()
                        val fine = tileNoise(u, v, 32)
                        var shade = 205f + rib * 34f + (fine - 0.5f) * 16f
                        // Horizontal sheet panel overlap seam
                        if (y % 128 < 2) shade -= 42f
                        if (y % 128 == 2) shade += 18f
                        r = shade - 2f
                        g = shade
                        b = shade + 4f
                    }

                    MaterialType.METAL_PAINTED -> {
                        val brush = tileNoise(u, v, 16)
                        val micro = hash2D(x, y)
                        var shade = 218f + (brush - 0.5f) * 20f + (micro - 0.5f) * 10f
                        // Panel seam border & rivets
                        if (x < 2 || y < 2) shade -= 32f
                        if ((x == 10 || x == 246) && y % 32 in 0..2) shade -= 26f
                        r = shade
                        g = shade
                        b = shade
                    }

                    MaterialType.GLASS -> {
                        // Architectural window panes with dark structural mullions & interior blind shading
                        val mx = x % 64
                        val my = y % 128
                        val isMullion = mx < 4 || mx > 60 || my < 5 || my > 122 || my in 62..66
                        if (isMullion) {
                            r = 72f; g = 78f; b = 82f
                        } else {
                            val verticalGrad = 1f - (my.toFloat() / 128f) * 0.25f
                            val slat = if ((y / 4) % 2 == 0) 0.96f else 1.0f
                            val n = tileNoise(u, v, 8)
                            r = (168f + n * 24f) * verticalGrad * slat
                            g = (196f + n * 26f) * verticalGrad * slat
                            b = (218f + n * 24f) * verticalGrad * slat
                        }
                    }

                    MaterialType.TERRAIN_GROUND -> {
                        val n1 = tileNoise(u, v, 6)
                        val n2 = tileNoise(u, v, 18)
                        val n3 = tileNoise(u, v, 56)
                        val grit = hash2D(x, y)
                        val blend = n1 * 0.5f + n2 * 0.3f + n3 * 0.2f
                        val shade = 186f + (blend - 0.5f) * 58f + (grit - 0.5f) * 22f
                        r = shade + 8f
                        g = shade + 2f
                        b = shade - 10f
                    }

                    MaterialType.MARKING_PAINT -> {
                        val n = tileNoise(u, v, 24)
                        val grit = hash2D(x, y)
                        val shade = 232f + (n - 0.5f) * 18f + (grit - 0.5f) * 16f
                        r = shade; g = shade; b = shade
                    }

                    MaterialType.EMISSIVE_LIGHT -> {
                        val dx = (u - 0.5f) * 2f
                        val dy = (v - 0.5f) * 2f
                        val falloff = (1f - (dx * dx + dy * dy) * 0.35f).coerceIn(0.6f, 1.0f)
                        val shade = 255f * falloff
                        r = shade; g = shade; b = shade
                    }

                    MaterialType.FOLIAGE -> {
                        val n1 = tileNoise(u, v, 12)
                        val n2 = tileNoise(u, v, 36)
                        val leaf = hash2D(x / 2, y / 2)
                        val shade = 188f + (n1 - 0.5f) * 44f + (n2 - 0.5f) * 30f + (leaf - 0.5f) * 32f
                        r = shade - 10f
                        g = shade + 10f
                        b = shade - 18f
                    }

                    MaterialType.WOOD_TRAINING -> {
                        val plank = y / 32
                        val grain = sin((u * 6f + tileNoise(u, v, 8) * 3.5f) * PI * 2.0).toFloat()
                        val plankVar = hash2D(plank, 7)
                        var shade = 200f + grain * 18f + (plankVar - 0.5f) * 26f
                        if (y % 32 < 2) shade -= 50f
                        r = shade + 8f
                        g = shade - 2f
                        b = shade - 18f
                    }
                }

                val idx = (y * size + x) * 4
                bytes[idx] = r.toInt().coerceIn(0, 255).toByte()
                bytes[idx + 1] = g.toInt().coerceIn(0, 255).toByte()
                bytes[idx + 2] = b.toInt().coerceIn(0, 255).toByte()
                bytes[idx + 3] = 255.toByte()
            }
        }

        val buf = ByteBuffer.allocateDirect(bytes.size)
        buf.put(bytes)
        buf.position(0)

        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        val texId = ids[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D,
            0,
            GLES30.GL_RGBA8,
            size,
            size,
            0,
            GLES30.GL_RGBA,
            GLES30.GL_UNSIGNED_BYTE,
            buf
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        return texId
    }

    private fun hash2D(x: Int, y: Int): Float {
        var n = x * 374761393 + y * 668265263
        n = (n xor (n shr 13)) * 1274126177
        n = n xor (n shr 16)
        return ((n and 0x7fffffff).toFloat() / 2147483647f)
    }

    private fun tileNoise(u: Float, v: Float, period: Int): Float {
        val x = u * period
        val y = v * period
        val x0 = floor(x).toInt()
        val y0 = floor(y).toInt()
        val fx = x - x0
        val fy = y - y0
        val sx = fx * fx * (3f - 2f * fx)
        val sy = fy * fy * (3f - 2f * fy)

        val ix0 = ((x0 % period) + period) % period
        val ix1 = (ix0 + 1) % period
        val iy0 = ((y0 % period) + period) % period
        val iy1 = (iy0 + 1) % period

        val v00 = hash2D(ix0, iy0)
        val v10 = hash2D(ix1, iy0)
        val v01 = hash2D(ix0, iy1)
        val v11 = hash2D(ix1, iy1)

        val top = v00 + (v10 - v00) * sx
        val bot = v01 + (v11 - v01) * sx
        return top + (bot - top) * sy
    }
}
