package com.example.engine

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class Vec3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun length(): Float = sqrt(x * x + y * y + z * z)
    fun normalized(): Vec3 {
        val len = length()
        return if (len > 1e-6f) Vec3(x / len, y / len, z / len) else Vec3(0f, 1f, 0f)
    }
    fun dot(o: Vec3): Float = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec3) = Vec3(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x
    )
}

data class AABB(
    val minX: Float,
    val minY: Float,
    val minZ: Float,
    val maxX: Float,
    val maxY: Float,
    val maxZ: Float,
    val blocksCamera: Boolean = true
) {
    val centerX: Float get() = (minX + maxX) * 0.5f
    val centerY: Float get() = (minY + maxY) * 0.5f
    val centerZ: Float get() = (minZ + maxZ) * 0.5f

    fun expandToInclude(other: AABB): AABB = AABB(
        min(minX, other.minX),
        min(minY, other.minY),
        min(minZ, other.minZ),
        max(maxX, other.maxX),
        max(maxY, other.maxY),
        max(maxZ, other.maxZ),
        blocksCamera || other.blocksCamera
    )

    fun distanceSqToPoint(px: Float, py: Float, pz: Float): Float {
        val dx = max(0f, max(minX - px, px - maxX))
        val dy = max(0f, max(minY - py, py - maxY))
        val dz = max(0f, max(minZ - pz, pz - maxZ))
        return dx * dx + dy * dy + dz * dz
    }

    /**
     * Slab ray-AABB intersection. Returns hit fraction t in [0, 1] along segment (ox,oy,oz)->(ox+dx,oy+dy,oz+dz),
     * or Float.POSITIVE_INFINITY if no hit.
     */
    fun rayIntersectSegment(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        pad: Float = 0.25f
    ): Float {
        var tMin = 0f
        var tMax = 1f

        val bMinX = minX - pad
        val bMaxX = maxX + pad
        if (abs(dx) < 1e-6f) {
            if (ox < bMinX || ox > bMaxX) return Float.POSITIVE_INFINITY
        } else {
            val invD = 1f / dx
            var t1 = (bMinX - ox) * invD
            var t2 = (bMaxX - ox) * invD
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tMin = max(tMin, t1)
            tMax = min(tMax, t2)
            if (tMin > tMax) return Float.POSITIVE_INFINITY
        }

        val bMinY = minY - pad
        val bMaxY = maxY + pad
        if (abs(dy) < 1e-6f) {
            if (oy < bMinY || oy > bMaxY) return Float.POSITIVE_INFINITY
        } else {
            val invD = 1f / dy
            var t1 = (bMinY - oy) * invD
            var t2 = (bMaxY - oy) * invD
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tMin = max(tMin, t1)
            tMax = min(tMax, t2)
            if (tMin > tMax) return Float.POSITIVE_INFINITY
        }

        val bMinZ = minZ - pad
        val bMaxZ = maxZ + pad
        if (abs(dz) < 1e-6f) {
            if (oz < bMinZ || oz > bMaxZ) return Float.POSITIVE_INFINITY
        } else {
            val invD = 1f / dz
            var t1 = (bMinZ - oz) * invD
            var t2 = (bMaxZ - oz) * invD
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tMin = max(tMin, t1)
            tMax = min(tMax, t2)
            if (tMin > tMax) return Float.POSITIVE_INFINITY
        }

        return tMin
    }

    /**
     * Resolves horizontal circle vs AABB penetration for smooth third-person player sliding.
     */
    fun pushOutCircleXZ(px: Float, pz: Float, radius: Float, outPos: FloatArray): Boolean {
        val closestX = px.coerceIn(minX, maxX)
        val closestZ = pz.coerceIn(minZ, maxZ)
        val dx = px - closestX
        val dz = pz - closestZ
        val distSq = dx * dx + dz * dz
        if (distSq >= radius * radius) return false

        if (distSq > 1e-6f) {
            val dist = sqrt(distSq)
            val push = radius - dist
            outPos[0] = px + (dx / dist) * push
            outPos[1] = pz + (dz / dist) * push
        } else {
            // Inside box: push along shallowest axis
            val dl = abs(px - minX)
            val dr = abs(maxX - px)
            val db = abs(pz - minZ)
            val df = abs(maxZ - pz)
            val m = min(min(dl, dr), min(db, df))
            when (m) {
                dl -> { outPos[0] = minX - radius; outPos[1] = pz }
                dr -> { outPos[0] = maxX + radius; outPos[1] = pz }
                db -> { outPos[0] = px; outPos[1] = minZ - radius }
                else -> { outPos[0] = px; outPos[1] = maxZ + radius }
            }
        }
        return true
    }
}

/**
 * 6-plane viewing frustum extracted from column-major OpenGL VP matrix for fast AABB culling.
 */
class Frustum {
    // 6 planes x 4 floats (a, b, c, d)
    private val planes = FloatArray(24)

    fun extractFromVP(m: FloatArray) {
        // Left: row3 + row0
        setPlane(0, m[3] + m[0], m[7] + m[4], m[11] + m[8], m[15] + m[12])
        // Right: row3 - row0
        setPlane(1, m[3] - m[0], m[7] - m[4], m[11] - m[8], m[15] - m[12])
        // Bottom: row3 + row1
        setPlane(2, m[3] + m[1], m[7] + m[5], m[11] + m[9], m[15] + m[13])
        // Top: row3 - row1
        setPlane(3, m[3] - m[1], m[7] - m[5], m[11] - m[9], m[15] - m[13])
        // Near: row3 + row2
        setPlane(4, m[3] + m[2], m[7] + m[6], m[11] + m[10], m[15] + m[14])
        // Far: row3 - row2
        setPlane(5, m[3] - m[2], m[7] - m[6], m[11] - m[10], m[15] - m[14])
    }

    private fun setPlane(index: Int, a: Float, b: Float, c: Float, d: Float) {
        val invLen = 1f / max(1e-6f, sqrt(a * a + b * b + c * c))
        val o = index * 4
        planes[o] = a * invLen
        planes[o + 1] = b * invLen
        planes[o + 2] = c * invLen
        planes[o + 3] = d * invLen
    }

    fun intersectsAABB(box: AABB): Boolean {
        for (i in 0 until 6) {
            val o = i * 4
            val a = planes[o]
            val b = planes[o + 1]
            val c = planes[o + 2]
            val d = planes[o + 3]
            val px = if (a >= 0f) box.maxX else box.minX
            val py = if (b >= 0f) box.maxY else box.minY
            val pz = if (c >= 0f) box.maxZ else box.minZ
            if (a * px + b * py + c * pz + d < 0f) {
                return false
            }
        }
        return true
    }
}
