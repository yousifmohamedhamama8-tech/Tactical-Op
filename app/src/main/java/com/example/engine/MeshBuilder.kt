package com.example.engine

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interleaved vertex layout (12 floats = 48 bytes per vertex):
 * pos(3), normal(3), uv(2), colorRGB_AO(4)
 */
const val VERTEX_FLOATS = 12
const val VERTEX_STRIDE_BYTES = VERTEX_FLOATS * 4

enum class LodTier {
    BASE,   // Primary architecture, roads, walls, roofs, major vehicles — visible up to maxDrawDistance
    DETAIL  // Fine architectural trim, bollards, AC units, railings, signs, streetlights — culled beyond detailLodDistance
}

class GpuMesh(
    val material: MaterialType,
    val lodTier: LodTier,
    val vaoId: Int,
    val vboId: Int,
    val iboId: Int,
    val indexCount: Int,
    val triangleCount: Int
) {
    fun draw() {
        if (indexCount <= 0 || vaoId == 0) return
        GLES30.glBindVertexArray(vaoId)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_INT, 0)
        GLES30.glBindVertexArray(0)
    }

    fun release() {
        val vaos = intArrayOf(vaoId)
        val bufs = intArrayOf(vboId, iboId)
        if (vaoId != 0) GLES30.glDeleteVertexArrays(1, vaos, 0)
        GLES30.glDeleteBuffers(2, bufs, 0)
    }
}

class SectorRenderChunk(
    val name: String,
    val bounds: AABB,
    val meshes: List<GpuMesh>
) {
    fun release() {
        meshes.forEach { it.release() }
    }
}

class FloatArrayList(initialCapacity: Int = 1024) {
    private var data = FloatArray(initialCapacity)
    var size = 0; private set

    fun add(v: Float) {
        if (size == data.size) {
            data = data.copyOf(data.size * 2)
        }
        data[size++] = v
    }

    operator fun get(index: Int): Float = data[index]

    fun toFloatBuffer(): FloatBuffer {
        val bb = ByteBuffer.allocateDirect(size * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        fb.put(data, 0, size)
        fb.position(0)
        return fb
    }
}

class IntArrayList(initialCapacity: Int = 1024) {
    private var data = IntArray(initialCapacity)
    var size = 0; private set

    fun add(v: Int) {
        if (size == data.size) {
            data = data.copyOf(data.size * 2)
        }
        data[size++] = v
    }

    fun toIntBuffer(): IntBuffer {
        val bb = ByteBuffer.allocateDirect(size * 4).order(ByteOrder.nativeOrder())
        val ib = bb.asIntBuffer()
        ib.put(data, 0, size)
        ib.position(0)
        return ib
    }
}

private class BatchAccumulator(val material: MaterialType, val lodTier: LodTier) {
    val vertices = FloatArrayList(4096)
    val indices = IntArrayList(2048)
    var vertexCount = 0

    fun addVertex(
        px: Float, py: Float, pz: Float,
        nx: Float, ny: Float, nz: Float,
        u: Float, v: Float,
        r: Float, g: Float, b: Float, ao: Float
    ): Int {
        vertices.add(px); vertices.add(py); vertices.add(pz)
        vertices.add(nx); vertices.add(ny); vertices.add(nz)
        vertices.add(u); vertices.add(v)
        vertices.add(r); vertices.add(g); vertices.add(b); vertices.add(ao)
        return vertexCount++
    }

    fun addTriangle(i0: Int, i1: Int, i2: Int) {
        indices.add(i0)
        indices.add(i1)
        indices.add(i2)
    }

    fun uploadToGpu(): GpuMesh? {
        if (indices.size == 0) return null
        val vao = IntArray(1)
        val bufs = IntArray(2)
        GLES30.glGenVertexArrays(1, vao, 0)
        GLES30.glGenBuffers(2, bufs, 0)

        GLES30.glBindVertexArray(vao[0])

        val vBuf = vertices.toFloatBuffer()
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, bufs[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertices.size * 4, vBuf, GLES30.GL_STATIC_DRAW)

        val iBuf = indices.toIntBuffer()
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, bufs[1])
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, indices.size * 4, iBuf, GLES30.GL_STATIC_DRAW)

        // loc 0: pos (3 floats)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, VERTEX_STRIDE_BYTES, 0)
        // loc 1: normal (3 floats)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, VERTEX_STRIDE_BYTES, 3 * 4)
        // loc 2: uv (2 floats)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, VERTEX_STRIDE_BYTES, 6 * 4)
        // loc 3: color + AO (4 floats)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 4, GLES30.GL_FLOAT, false, VERTEX_STRIDE_BYTES, 8 * 4)

        GLES30.glBindVertexArray(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)

        return GpuMesh(
            material = material,
            lodTier = lodTier,
            vaoId = vao[0],
            vboId = bufs[0],
            iboId = bufs[1],
            indexCount = indices.size,
            triangleCount = indices.size / 3
        )
    }
}

/**
 * Rich architectural 3D geometry builder with world-scaled UVs, baked vertical & contact AO,
 * and automatic batching by (MaterialType, LodTier) to keep draw calls minimal on mobile GPUs.
 */
class MeshBuilder(val chunkName: String) {
    private val batches = LinkedHashMap<Pair<MaterialType, LodTier>, BatchAccumulator>()
    private var minX = Float.POSITIVE_INFINITY
    private var minY = Float.POSITIVE_INFINITY
    private var minZ = Float.POSITIVE_INFINITY
    private var maxX = Float.NEGATIVE_INFINITY
    private var maxY = Float.NEGATIVE_INFINITY
    private var maxZ = Float.NEGATIVE_INFINITY

    private fun batch(mat: MaterialType, lod: LodTier): BatchAccumulator {
        return batches.getOrPut(mat to lod) { BatchAccumulator(mat, lod) }
    }

    private fun expandBounds(x: Float, y: Float, z: Float) {
        if (x < minX) minX = x
        if (y < minY) minY = y
        if (z < minZ) minZ = z
        if (x > maxX) maxX = x
        if (y > maxY) maxY = y
        if (z > maxZ) maxZ = z
    }

    fun addBox(
        cx: Float, bottomY: Float, cz: Float,
        w: Float, h: Float, d: Float,
        mat: MaterialType,
        r: Float, g: Float, b: Float,
        yawDeg: Float = 0f,
        uvMeters: Float = 4f,
        lod: LodTier = LodTier.BASE,
        bottomAo: Float = 0.68f,
        topAo: Float = 1.0f,
        skipBottom: Boolean = true
    ) {
        val acc = batch(mat, lod)
        val hw = w * 0.5f
        val hd = d * 0.5f
        val rad = yawDeg * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()

        fun tx(lx: Float, lz: Float) = cx + lx * cosA + lz * sinA
        fun tz(lx: Float, lz: Float) = cz - lx * sinA + lz * cosA
        fun tnx(nx: Float, nz: Float) = nx * cosA + nz * sinA
        fun tnz(nx: Float, nz: Float) = -nx * sinA + nz * cosA

        val y0 = bottomY
        val y1 = bottomY + h
        // Ground contact darkening when resting on earth/pavement
        val bAo = if (bottomY <= 0.15f) min(bottomAo, 0.62f) else bottomAo
        val invUv = 1f / max(0.25f, uvMeters)

        fun emitFace(
            p0x: Float, p0y: Float, p0z: Float, u0: Float, v0: Float, ao0: Float,
            p1x: Float, p1y: Float, p1z: Float, u1: Float, v1: Float, ao1: Float,
            p2x: Float, p2y: Float, p2z: Float, u2: Float, v2: Float, ao2: Float,
            p3x: Float, p3y: Float, p3z: Float, u3: Float, v3: Float, ao3: Float,
            nx: Float, ny: Float, nz: Float
        ) {
            val wx0 = tx(p0x, p0z); val wz0 = tz(p0x, p0z)
            val wx1 = tx(p1x, p1z); val wz1 = tz(p1x, p1z)
            val wx2 = tx(p2x, p2z); val wz2 = tz(p2x, p2z)
            val wx3 = tx(p3x, p3z); val wz3 = tz(p3x, p3z)
            expandBounds(wx0, p0y, wz0)
            expandBounds(wx1, p1y, wz1)
            expandBounds(wx2, p2y, wz2)
            expandBounds(wx3, p3y, wz3)

            val wnx = tnx(nx, nz)
            val wnz = tnz(nx, nz)
            val i0 = acc.addVertex(wx0, p0y, wz0, wnx, ny, wnz, u0, v0, r, g, b, ao0)
            val i1 = acc.addVertex(wx1, p1y, wz1, wnx, ny, wnz, u1, v1, r, g, b, ao1)
            val i2 = acc.addVertex(wx2, p2y, wz2, wnx, ny, wnz, u2, v2, r, g, b, ao2)
            val i3 = acc.addVertex(wx3, p3y, wz3, wnx, ny, wnz, u3, v3, r, g, b, ao3)
            acc.addTriangle(i0, i1, i2)
            acc.addTriangle(i0, i2, i3)
        }

        // Front (+Z)
        emitFace(
            -hw, y0, hd, 0f, h * invUv, bAo,
            hw, y0, hd, w * invUv, h * invUv, bAo,
            hw, y1, hd, w * invUv, 0f, topAo,
            -hw, y1, hd, 0f, 0f, topAo,
            0f, 0f, 1f
        )
        // Back (-Z)
        emitFace(
            hw, y0, -hd, 0f, h * invUv, bAo,
            -hw, y0, -hd, w * invUv, h * invUv, bAo,
            -hw, y1, -hd, w * invUv, 0f, topAo,
            hw, y1, -hd, 0f, 0f, topAo,
            0f, 0f, -1f
        )
        // Right (+X)
        emitFace(
            hw, y0, hd, 0f, h * invUv, bAo,
            hw, y0, -hd, d * invUv, h * invUv, bAo,
            hw, y1, -hd, d * invUv, 0f, topAo,
            hw, y1, hd, 0f, 0f, topAo,
            1f, 0f, 0f
        )
        // Left (-X)
        emitFace(
            -hw, y0, -hd, 0f, h * invUv, bAo,
            -hw, y0, hd, d * invUv, h * invUv, bAo,
            -hw, y1, hd, d * invUv, 0f, topAo,
            -hw, y1, -hd, 0f, 0f, topAo,
            -1f, 0f, 0f
        )
        // Top (+Y)
        emitFace(
            -hw, y1, hd, 0f, d * invUv, topAo,
            hw, y1, hd, w * invUv, d * invUv, topAo,
            hw, y1, -hd, w * invUv, 0f, topAo,
            -hw, y1, -hd, 0f, 0f, topAo,
            0f, 1f, 0f
        )
        // Bottom (-Y)
        if (!skipBottom) {
            emitFace(
                -hw, y0, -hd, 0f, 0f, bAo * 0.7f,
                hw, y0, -hd, w * invUv, 0f, bAo * 0.7f,
                hw, y0, hd, w * invUv, d * invUv, bAo * 0.7f,
                -hw, y0, hd, 0f, d * invUv, bAo * 0.7f,
                0f, -1f, 0f
            )
        }
    }

    /**
     * Horizontal ground quad (roads, markings, pads, lawns, tracks).
     */
    fun addGroundQuad(
        cx: Float, y: Float, cz: Float,
        w: Float, d: Float,
        mat: MaterialType,
        r: Float, g: Float, b: Float,
        yawDeg: Float = 0f,
        uvMeters: Float = 6f,
        lod: LodTier = LodTier.BASE,
        ao: Float = 1.0f
    ) {
        val acc = batch(mat, lod)
        val hw = w * 0.5f
        val hd = d * 0.5f
        val rad = yawDeg * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val invUv = 1f / max(0.25f, uvMeters)

        fun tx(lx: Float, lz: Float) = cx + lx * cosA + lz * sinA
        fun tz(lx: Float, lz: Float) = cz - lx * sinA + lz * cosA

        val x0 = tx(-hw, hd); val z0 = tz(-hw, hd)
        val x1 = tx(hw, hd); val z1 = tz(hw, hd)
        val x2 = tx(hw, -hd); val z2 = tz(hw, -hd)
        val x3 = tx(-hw, -hd); val z3 = tz(-hw, -hd)

        expandBounds(x0, y, z0)
        expandBounds(x1, y, z1)
        expandBounds(x2, y, z2)
        expandBounds(x3, y, z3)

        val i0 = acc.addVertex(x0, y, z0, 0f, 1f, 0f, 0f, d * invUv, r, g, b, ao)
        val i1 = acc.addVertex(x1, y, z1, 0f, 1f, 0f, w * invUv, d * invUv, r, g, b, ao)
        val i2 = acc.addVertex(x2, y, z2, 0f, 1f, 0f, w * invUv, 0f, r, g, b, ao)
        val i3 = acc.addVertex(x3, y, z3, 0f, 1f, 0f, 0f, 0f, r, g, b, ao)
        acc.addTriangle(i0, i1, i2)
        acc.addTriangle(i0, i2, i3)
    }

    /**
     * Arbitrary triangle quad for sloped roofs, track curves, and architectural panels.
     */
    fun addQuadPoints(
        p0: Vec3, p1: Vec3, p2: Vec3, p3: Vec3,
        mat: MaterialType,
        r: Float, g: Float, b: Float,
        uScale: Float = 1f, vScale: Float = 1f,
        lod: LodTier = LodTier.BASE,
        ao0: Float = 1f, ao1: Float = 1f, ao2: Float = 1f, ao3: Float = 1f
    ) {
        val acc = batch(mat, lod)
        val n = (p1 - p0).cross(p2 - p0).normalized()
        expandBounds(p0.x, p0.y, p0.z)
        expandBounds(p1.x, p1.y, p1.z)
        expandBounds(p2.x, p2.y, p2.z)
        expandBounds(p3.x, p3.y, p3.z)
        val i0 = acc.addVertex(p0.x, p0.y, p0.z, n.x, n.y, n.z, 0f, vScale, r, g, b, ao0)
        val i1 = acc.addVertex(p1.x, p1.y, p1.z, n.x, n.y, n.z, uScale, vScale, r, g, b, ao1)
        val i2 = acc.addVertex(p2.x, p2.y, p2.z, n.x, n.y, n.z, uScale, 0f, r, g, b, ao2)
        val i3 = acc.addVertex(p3.x, p3.y, p3.z, n.x, n.y, n.z, 0f, 0f, r, g, b, ao3)
        acc.addTriangle(i0, i1, i2)
        acc.addTriangle(i0, i2, i3)
    }

    /**
     * Arbitrary quad with explicit sub-rectangle UV coordinates (u0..u1, v0..v1) for texture atlases.
     */
    fun addQuadPointsUvRect(
        p0: Vec3, p1: Vec3, p2: Vec3, p3: Vec3,
        u0: Float, v0: Float, u1: Float, v1: Float,
        mat: MaterialType,
        r: Float, g: Float, b: Float,
        lod: LodTier = LodTier.BASE,
        ao: Float = 1f
    ) {
        val acc = batch(mat, lod)
        val n = (p1 - p0).cross(p2 - p0).normalized()
        expandBounds(p0.x, p0.y, p0.z)
        expandBounds(p1.x, p1.y, p1.z)
        expandBounds(p2.x, p2.y, p2.z)
        expandBounds(p3.x, p3.y, p3.z)
        val i0 = acc.addVertex(p0.x, p0.y, p0.z, n.x, n.y, n.z, u0, v0, r, g, b, ao)
        val i1 = acc.addVertex(p1.x, p1.y, p1.z, n.x, n.y, n.z, u1, v0, r, g, b, ao)
        val i2 = acc.addVertex(p2.x, p2.y, p2.z, n.x, n.y, n.z, u1, v1, r, g, b, ao)
        val i3 = acc.addVertex(p3.x, p3.y, p3.z, n.x, n.y, n.z, u0, v1, r, g, b, ao)
        acc.addTriangle(i0, i1, i2)
        acc.addTriangle(i0, i2, i3)
    }

    /**
     * Vertical cylinder (water towers, flagpoles, streetlight posts, columns, radome pedestals, trees).
     */
    fun addCylinderY(
        cx: Float, bottomY: Float, cz: Float,
        radiusBottom: Float, radiusTop: Float, height: Float,
        segments: Int,
        mat: MaterialType,
        r: Float, g: Float, b: Float,
        lod: LodTier = LodTier.BASE,
        capTop: Boolean = true,
        capBottom: Boolean = false
    ) {
        val acc = batch(mat, lod)
        val y0 = bottomY
        val y1 = bottomY + height
        val bAo = if (bottomY <= 0.15f) 0.62f else 0.85f
        val slopeY = (radiusBottom - radiusTop) / max(0.01f, height)

        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (PI * 2.0)
            val a1 = ((i + 1).toFloat() / segments) * (PI * 2.0)
            val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()

            val n0 = Vec3(c0, slopeY, s0).normalized()
            val n1 = Vec3(c1, slopeY, s1).normalized()

            val x0b = cx + c0 * radiusBottom; val z0b = cz + s0 * radiusBottom
            val x1b = cx + c1 * radiusBottom; val z1b = cz + s1 * radiusBottom
            val x0t = cx + c0 * radiusTop; val z0t = cz + s0 * radiusTop
            val x1t = cx + c1 * radiusTop; val z1t = cz + s1 * radiusTop

            expandBounds(x0b, y0, z0b)
            expandBounds(x1t, y1, z1t)

            val u0 = (i.toFloat() / segments) * max(1f, radiusBottom * 1.5f)
            val u1 = ((i + 1).toFloat() / segments) * max(1f, radiusBottom * 1.5f)
            val vh = height * 0.35f

            val v0 = acc.addVertex(x0b, y0, z0b, n0.x, n0.y, n0.z, u0, vh, r, g, b, bAo)
            val v1 = acc.addVertex(x1b, y0, z1b, n1.x, n1.y, n1.z, u1, vh, r, g, b, bAo)
            val v2 = acc.addVertex(x1t, y1, z1t, n1.x, n1.y, n1.z, u1, 0f, r, g, b, 1.0f)
            val v3 = acc.addVertex(x0t, y1, z0t, n0.x, n0.y, n0.z, u0, 0f, r, g, b, 1.0f)
            acc.addTriangle(v0, v2, v1)
            acc.addTriangle(v0, v3, v2)

            if (capTop && radiusTop > 0.005f) {
                val tc = acc.addVertex(cx, y1, cz, 0f, 1f, 0f, 0.5f, 0.5f, r, g, b, 1.0f)
                val t0 = acc.addVertex(x0t, y1, z0t, 0f, 1f, 0f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, r, g, b, 0.96f)
                val t1 = acc.addVertex(x1t, y1, z1t, 0f, 1f, 0f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, r, g, b, 0.96f)
                acc.addTriangle(tc, t1, t0)
            }
            if (capBottom && radiusBottom > 0.005f) {
                val bc = acc.addVertex(cx, y0, cz, 0f, -1f, 0f, 0.5f, 0.5f, r, g, b, bAo * 0.8f)
                val b0 = acc.addVertex(x0b, y0, z0b, 0f, -1f, 0f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, r, g, b, bAo * 0.8f)
                val b1 = acc.addVertex(x1b, y0, z1b, 0f, -1f, 0f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, r, g, b, bAo * 0.8f)
                acc.addTriangle(bc, b0, b1)
            }
        }
    }

    /**
     * Horizontal cylinder aligned along local X or Z axis (wheels, fuel tanks, cylindrical transport canisters).
     */
    fun addCylinderHorizontal(
        cx: Float, cy: Float, cz: Float,
        radius: Float, length: Float,
        segments: Int,
        yawDeg: Float,
        mat: MaterialType,
        r: Float, g: Float, b: Float,
        lod: LodTier = LodTier.BASE,
        capEnds: Boolean = true
    ) {
        val acc = batch(mat, lod)
        val halfLen = length * 0.5f
        val rad = yawDeg * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()

        // Axis along local Z (front-to-back); rotates by yawDeg
        fun tx(lx: Float, lz: Float) = cx + lx * cosA + lz * sinA
        fun tz(lx: Float, lz: Float) = cz - lx * sinA + lz * cosA
        fun tnx(nx: Float, nz: Float) = nx * cosA + nz * sinA
        fun tnz(nx: Float, nz: Float) = -nx * sinA + nz * cosA

        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (PI * 2.0)
            val a1 = ((i + 1).toFloat() / segments) * (PI * 2.0)
            val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()

            val lx0 = c0 * radius; val ly0 = s0 * radius
            val lx1 = c1 * radius; val ly1 = s1 * radius

            val n0x = tnx(c0, 0f); val n0y = s0; val n0z = tnz(c0, 0f)
            val n1x = tnx(c1, 0f); val n1y = s1; val n1z = tnz(c1, 0f)
            val ao0 = 0.72f + 0.28f * (s0 * 0.5f + 0.5f)
            val ao1 = 0.72f + 0.28f * (s1 * 0.5f + 0.5f)

            val p00x = tx(lx0, -halfLen); val p00y = cy + ly0; val p00z = tz(lx0, -halfLen)
            val p10x = tx(lx1, -halfLen); val p10y = cy + ly1; val p10z = tz(lx1, -halfLen)
            val p11x = tx(lx1, halfLen); val p11y = cy + ly1; val p11z = tz(lx1, halfLen)
            val p01x = tx(lx0, halfLen); val p01y = cy + ly0; val p01z = tz(lx0, halfLen)

            expandBounds(p00x, p00y, p00z)
            expandBounds(p11x, p11y, p11z)

            val u0 = i.toFloat() / segments * 2f
            val u1 = (i + 1).toFloat() / segments * 2f
            val vl = length * 0.25f

            val i0 = acc.addVertex(p00x, p00y, p00z, n0x, n0y, n0z, u0, 0f, r, g, b, ao0)
            val i1 = acc.addVertex(p10x, p10y, p10z, n1x, n1y, n1z, u1, 0f, r, g, b, ao1)
            val i2 = acc.addVertex(p11x, p11y, p11z, n1x, n1y, n1z, u1, vl, r, g, b, ao1)
            val i3 = acc.addVertex(p01x, p01y, p01z, n0x, n0y, n0z, u0, vl, r, g, b, ao0)
            acc.addTriangle(i0, i1, i2)
            acc.addTriangle(i0, i2, i3)

            if (capEnds) {
                val fnx = tnx(0f, 1f); val fnz = tnz(0f, 1f)
                val fc = acc.addVertex(tx(0f, halfLen), cy, tz(0f, halfLen), fnx, 0f, fnz, 0.5f, 0.5f, r, g, b, 0.9f)
                val f0 = acc.addVertex(p01x, p01y, p01z, fnx, 0f, fnz, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, r, g, b, ao0)
                val f1 = acc.addVertex(p11x, p11y, p11z, fnx, 0f, fnz, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, r, g, b, ao1)
                acc.addTriangle(fc, f0, f1)

                val bnx = tnx(0f, -1f); val bnz = tnz(0f, -1f)
                val bc = acc.addVertex(tx(0f, -halfLen), cy, tz(0f, -halfLen), bnx, 0f, bnz, 0.5f, 0.5f, r, g, b, 0.9f)
                val b0 = acc.addVertex(p00x, p00y, p00z, bnx, 0f, bnz, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, r, g, b, ao0)
                val b1 = acc.addVertex(p10x, p10y, p10z, bnx, 0f, bnz, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, r, g, b, ao1)
                acc.addTriangle(bc, b1, b0)
            }
        }
    }

    /**
     * Geodesic / smooth dome (radome, water tank cap, foliage crowns).
     */
    fun addDome(
        cx: Float, bottomY: Float, cz: Float,
        radiusX: Float, radiusY: Float, radiusZ: Float,
        stacks: Int, slices: Int,
        mat: MaterialType,
        r: Float, g: Float, b: Float,
        lod: LodTier = LodTier.BASE,
        fullSphere: Boolean = false
    ) {
        val acc = batch(mat, lod)
        val minPhi = if (fullSphere) -PI * 0.5 else 0.0
        val maxPhi = PI * 0.5

        for (st in 0 until stacks) {
            val phi0 = minPhi + (maxPhi - minPhi) * (st.toFloat() / stacks)
            val phi1 = minPhi + (maxPhi - minPhi) * ((st + 1).toFloat() / stacks)
            val cp0 = cos(phi0).toFloat(); val sp0 = sin(phi0).toFloat()
            val cp1 = cos(phi1).toFloat(); val sp1 = sin(phi1).toFloat()

            val ao0 = 0.68f + 0.32f * ((sp0 + 1f) * 0.5f)
            val ao1 = 0.68f + 0.32f * ((sp1 + 1f) * 0.5f)

            for (sl in 0 until slices) {
                val th0 = (sl.toFloat() / slices) * PI * 2.0
                val th1 = ((sl + 1).toFloat() / slices) * PI * 2.0
                val ct0 = cos(th0).toFloat(); val st0 = sin(th0).toFloat()
                val ct1 = cos(th1).toFloat(); val st1 = sin(th1).toFloat()

                val p00 = Vec3(cx + cp0 * ct0 * radiusX, bottomY + sp0 * radiusY, cz + cp0 * st0 * radiusZ)
                val p10 = Vec3(cx + cp0 * ct1 * radiusX, bottomY + sp0 * radiusY, cz + cp0 * st1 * radiusZ)
                val p11 = Vec3(cx + cp1 * ct1 * radiusX, bottomY + sp1 * radiusY, cz + cp1 * st1 * radiusZ)
                val p01 = Vec3(cx + cp1 * ct0 * radiusX, bottomY + sp1 * radiusY, cz + cp1 * st0 * radiusZ)

                expandBounds(p00.x, p00.y, p00.z)
                expandBounds(p11.x, p11.y, p11.z)

                val n00 = Vec3(cp0 * ct0, sp0, cp0 * st0).normalized()
                val n10 = Vec3(cp0 * ct1, sp0, cp0 * st1).normalized()
                val n11 = Vec3(cp1 * ct1, sp1, cp1 * st1).normalized()
                val n01 = Vec3(cp1 * ct0, sp1, cp1 * st0).normalized()

                val u0 = sl.toFloat() / slices * 3f
                val u1 = (sl + 1).toFloat() / slices * 3f
                val v0 = st.toFloat() / stacks * 2f
                val v1 = (st + 1).toFloat() / stacks * 2f

                val i0 = acc.addVertex(p00.x, p00.y, p00.z, n00.x, n00.y, n00.z, u0, v0, r, g, b, ao0)
                val i1 = acc.addVertex(p10.x, p10.y, p10.z, n10.x, n10.y, n10.z, u1, v0, r, g, b, ao0)
                val i2 = acc.addVertex(p11.x, p11.y, p11.z, n11.x, n11.y, n11.z, u1, v1, r, g, b, ao1)
                val i3 = acc.addVertex(p01.x, p01.y, p01.z, n01.x, n01.y, n01.z, u0, v1, r, g, b, ao1)
                acc.addTriangle(i0, i2, i1)
                acc.addTriangle(i0, i3, i2)
            }
        }
    }

    /**
     * Arched industrial hangar roof spanning width W (along X) and length D (along Z), rotated by yawDeg.
     */
    fun addArchedRoof(
        cx: Float, springY: Float, cz: Float,
        spanW: Float, archHeight: Float, lengthD: Float,
        segments: Int,
        mat: MaterialType,
        r: Float, g: Float, b: Float,
        yawDeg: Float = 0f,
        lod: LodTier = LodTier.BASE
    ) {
        val acc = batch(mat, lod)
        val halfW = spanW * 0.5f
        val halfD = lengthD * 0.5f
        val rad = yawDeg * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()

        fun tx(lx: Float, lz: Float) = cx + lx * cosA + lz * sinA
        fun tz(lx: Float, lz: Float) = cz - lx * sinA + lz * cosA
        fun tnx(nx: Float, nz: Float) = nx * cosA + nz * sinA
        fun tnz(nx: Float, nz: Float) = -nx * sinA + nz * cosA

        for (i in 0 until segments) {
            val t0 = i.toFloat() / segments
            val t1 = (i + 1).toFloat() / segments
            val a0 = PI * (1.0 - t0) // PI -> 0
            val a1 = PI * (1.0 - t1)

            val x0 = cos(a0).toFloat() * halfW
            val y0 = springY + sin(a0).toFloat() * archHeight
            val x1 = cos(a1).toFloat() * halfW
            val y1 = springY + sin(a1).toFloat() * archHeight

            val n0Local = Vec3(cos(a0).toFloat() / halfW, sin(a0).toFloat() / max(0.5f, archHeight), 0f).normalized()
            val n1Local = Vec3(cos(a1).toFloat() / halfW, sin(a1).toFloat() / max(0.5f, archHeight), 0f).normalized()

            val wx00 = tx(x0, halfD); val wz00 = tz(x0, halfD)
            val wx10 = tx(x1, halfD); val wz10 = tz(x1, halfD)
            val wx11 = tx(x1, -halfD); val wz11 = tz(x1, -halfD)
            val wx01 = tx(x0, -halfD); val wz01 = tz(x0, -halfD)

            expandBounds(wx00, y0, wz00)
            expandBounds(wx11, y1, wz11)

            val wn0x = tnx(n0Local.x, 0f); val wn0z = tnz(n0Local.x, 0f)
            val wn1x = tnx(n1Local.x, 0f); val wn1z = tnz(n1Local.x, 0f)

            val u0 = t0 * (spanW * 0.35f)
            val u1 = t1 * (spanW * 0.35f)
            val vLen = lengthD * 0.25f

            val i0 = acc.addVertex(wx00, y0, wz00, wn0x, n0Local.y, wn0z, u0, vLen, r, g, b, 0.92f)
            val i1 = acc.addVertex(wx10, y1, wz10, wn1x, n1Local.y, wn1z, u1, vLen, r, g, b, 0.92f)
            val i2 = acc.addVertex(wx11, y1, wz11, wn1x, n1Local.y, wn1z, u1, 0f, r, g, b, 0.92f)
            val i3 = acc.addVertex(wx01, y0, wz01, wn0x, n0Local.y, wn0z, u0, 0f, r, g, b, 0.92f)
            acc.addTriangle(i0, i1, i2)
            acc.addTriangle(i0, i2, i3)

            // Front & back gable arch infill triangles
            val fnx = tnx(0f, 1f); val fnz = tnz(0f, 1f)
            val fc = acc.addVertex(tx(0f, halfD), springY, tz(0f, halfD), fnx, 0f, fnz, 0.5f, 0f, r * 0.85f, g * 0.85f, b * 0.85f, 0.84f)
            val f0 = acc.addVertex(wx00, y0, wz00, fnx, 0f, fnz, t0, 1f, r * 0.85f, g * 0.85f, b * 0.85f, 0.9f)
            val f1 = acc.addVertex(wx10, y1, wz10, fnx, 0f, fnz, t1, 1f, r * 0.85f, g * 0.85f, b * 0.85f, 0.9f)
            acc.addTriangle(fc, f1, f0)

            val bnx = tnx(0f, -1f); val bnz = tnz(0f, -1f)
            val bc = acc.addVertex(tx(0f, -halfD), springY, tz(0f, -halfD), bnx, 0f, bnz, 0.5f, 0f, r * 0.85f, g * 0.85f, b * 0.85f, 0.84f)
            val b0 = acc.addVertex(wx01, y0, wz01, bnx, 0f, bnz, t0, 1f, r * 0.85f, g * 0.85f, b * 0.85f, 0.9f)
            val b1 = acc.addVertex(wx11, y1, wz11, bnx, 0f, bnz, t1, 1f, r * 0.85f, g * 0.85f, b * 0.85f, 0.9f)
            acc.addTriangle(bc, b0, b1)
        }
    }

    /**
     * True stepped concrete/steel staircase ascending toward -Z in local space (rotated by yawDeg).
     */
    fun addStairs(
        cx: Float, bottomY: Float, cz: Float,
        width: Float, totalHeight: Float, totalDepth: Float,
        steps: Int,
        mat: MaterialType,
        r: Float, g: Float, b: Float,
        yawDeg: Float = 0f,
        lod: LodTier = LodTier.DETAIL
    ) {
        val stepH = totalHeight / steps
        val stepD = totalDepth / steps
        val rad = yawDeg * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()

        for (i in 0 until steps) {
            val h = stepH * (i + 1)
            val localZ = totalDepth * 0.5f - stepD * (i + 0.5f)
            val wx = cx + localZ * sinA
            val wz = cz + localZ * cosA
            addBox(
                cx = wx, bottomY = bottomY, cz = wz,
                w = width, h = h, d = stepD + 0.02f,
                mat = mat, r = r, g = g, b = b,
                yawDeg = yawDeg, uvMeters = 2f, lod = lod
            )
        }
    }

    internal fun countDownwardFacingVertices(
        minX: Float, maxX: Float,
        minY: Float, maxY: Float,
        minZ: Float, maxZ: Float
    ): Int {
        var count = 0
        for (acc in batches.values) {
            val v = acc.vertices
            var i = 0
            while (i + VERTEX_FLOATS <= v.size) {
                val px = v[i]
                val py = v[i + 1]
                val pz = v[i + 2]
                val ny = v[i + 4]
                if (ny < -0.9f && px in minX..maxX && py in minY..maxY && pz in minZ..maxZ) {
                    count++
                }
                i += VERTEX_FLOATS
            }
        }
        return count
    }

    fun buildAndUpload(): SectorRenderChunk {
        val gpuMeshes = ArrayList<GpuMesh>(batches.size)
        for (acc in batches.values) {
            acc.uploadToGpu()?.let { gpuMeshes.add(it) }
        }
        val bounds = if (minX <= maxX) {
            AABB(minX, minY, minZ, maxX, maxY, maxZ)
        } else {
            AABB(0f, 0f, 0f, 0f, 0f, 0f)
        }
        return SectorRenderChunk(chunkName, bounds, gpuMeshes)
    }
}
