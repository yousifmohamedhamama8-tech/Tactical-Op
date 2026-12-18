package com.example.world

import com.example.engine.LodTier
import com.example.engine.MaterialType
import com.example.engine.MeshBuilder
import com.example.engine.SectorRenderChunk
import com.example.engine.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Generates realistic natural arid/high-desert surroundings strictly OUTSIDE the locked Phase 01
 * military base perimeter (±140m x ±120m) and keeping the Southern approach highway clear.
 *
 * Includes 4 frustum-cullable compass quadrant chunks containing:
 * - Distant multi-ridge mountain ranges (255m - 445m)
 * - Elevated flat-top mesas & rocky hills (168m - 260m)
 * - Natural rock outcrops & boulder formations (152m - 225m, DETAIL LOD)
 * - Undulating desert sand/gravel ground variations
 * - Sparse arid vegetation (steppe junipers & desert scrub, DETAIL LOD)
 */
object NaturalSurroundingsBuilder {

    fun buildAllQuadrants(): List<SectorRenderChunk> {
        val north = MeshBuilder("surroundings_north")
        val south = MeshBuilder("surroundings_south")
        val east = MeshBuilder("surroundings_east")
        val west = MeshBuilder("surroundings_west")

        fun chunkFor(x: Float, z: Float): MeshBuilder {
            return if (abs(z) >= abs(x)) {
                if (z < 0f) north else south
            } else {
                if (x >= 0f) east else west
            }
        }

        // 1. Distant Encircling Mountain Ring (28 sculpted multi-ridge peaks, 275m..435m)
        val mountainCount = 28
        for (i in 0 until mountainCount) {
            val angleDeg = i * (360f / mountainCount) + ((i * 19) % 11) - 5f
            val rad = angleDeg * (PI / 180.0)
            // Keep southern approach road vista open toward the distant valley
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            // Push distant mountain ring cleanly outside the expanded Update 14 city & settlements (585m..710m)
            val dist = 585f + ((i * 37) % 125).toFloat()
            val mx = cosA * dist
            val mz = sinA * dist
            if (mz > 120f && abs(mx) < 62f) continue

            val radius = 72f + ((i * 29) % 48).toFloat()
            val height = 56f + ((i * 43) % 62).toFloat()
            val mb = chunkFor(mx, mz)
            val tintShift = ((i % 5) - 2) * 0.025f
            addSculptedMountainPeak(
                mb = mb,
                cx = mx,
                cz = mz,
                baseRadius = radius,
                peakHeight = height,
                seed = i * 17 + 3,
                r = (0.58f + tintShift).coerceIn(0.42f, 0.74f),
                g = (0.51f + tintShift * 0.8f).coerceIn(0.38f, 0.66f),
                b = (0.43f + tintShift * 0.6f).coerceIn(0.32f, 0.56f)
            )
            // Secondary flanking ridge spur for realistic mountain range silhouettes
            val spurAngle = rad + 0.12
            val sx = mx + cos(spurAngle).toFloat() * (radius * 0.58f)
            val sz = mz + sin(spurAngle).toFloat() * (radius * 0.58f)
            if (isSafeExteriorCoord(sx, sz, margin = 45f)) {
                addSculptedMountainPeak(
                    mb = mb,
                    cx = sx,
                    cz = sz,
                    baseRadius = radius * 0.62f,
                    peakHeight = height * 0.64f,
                    seed = i * 31 + 11,
                    r = (0.55f - tintShift * 0.6f).coerceIn(0.40f, 0.70f),
                    g = (0.49f - tintShift * 0.5f).coerceIn(0.36f, 0.64f),
                    b = (0.42f - tintShift * 0.4f).coerceIn(0.30f, 0.54f)
                )
            }
        }

        // 2. Mid-Ground Elevated Flat-Top Mesas & Rocky Plateaus (178m..262m)
        val mesaSpecs = listOf(
            // (cx, cz, baseRadius, topRadius, height, sides, seed)
            MesaSpec(-212f, -182f, 44f, 26f, 26f, 9, 101),
            MesaSpec(-88f, -198f, 48f, 28f, 30f, 10, 102),
            MesaSpec(64f, -206f, 52f, 31f, 33f, 10, 103),
            MesaSpec(208f, -176f, 46f, 25f, 28f, 9, 104),
            MesaSpec(228f, -38f, 42f, 24f, 22f, 9, 105),
            MesaSpec(224f, 96f, 45f, 25f, 24f, 9, 106),
            MesaSpec(166f, 198f, 46f, 27f, 25f, 9, 107),
            MesaSpec(-174f, 194f, 48f, 28f, 27f, 10, 108),
            MesaSpec(-226f, 78f, 44f, 24f, 23f, 9, 109),
            MesaSpec(-232f, -52f, 46f, 26f, 25f, 9, 110),
            MesaSpec(-118f, 212f, 38f, 21f, 19f, 8, 111),
            MesaSpec(106f, 214f, 40f, 22f, 20f, 8, 112)
        )
        for (m in mesaSpecs) {
            if (!isSafeExteriorCoord(m.cx, m.cz, margin = m.baseRadius * 0.72f)) continue
            addDesertMesa(
                mb = chunkFor(m.cx, m.cz),
                cx = m.cx,
                cz = m.cz,
                baseRadius = m.baseRadius,
                topRadius = m.topRadius,
                height = m.height,
                sides = m.sides,
                seed = m.seed
            )
        }

        // 3. Rolling Desert Terrain Swells & Dry Gravel Washes outside perimeter
        val swellCount = 34
        for (i in 0 until swellCount) {
            val angle = (i.toFloat() / swellCount) * (PI * 2.0) + 0.08
            val dist = 166f + ((i * 23) % 54).toFloat()
            val sx = cos(angle).toFloat() * dist
            val sz = sin(angle).toFloat() * dist
            if (!isSafeExteriorCoord(sx, sz, margin = 16f)) continue
            val mb = chunkFor(sx, sz)
            val radX = 18f + (i % 4) * 5.5f
            val radZ = 14f + ((i + 2) % 4) * 5.0f
            val rise = 1.6f + (i % 5) * 0.65f
            val tone = 0.62f + ((i % 3) - 1) * 0.035f
            mb.addDome(
                cx = sx, bottomY = -0.35f, cz = sz,
                radiusX = radX, radiusY = rise, radiusZ = radZ,
                stacks = 3, slices = 8,
                mat = MaterialType.TERRAIN_GROUND,
                r = tone, g = tone * 0.90f, b = tone * 0.74f,
                lod = LodTier.BASE,
                fullSphere = false
            )
        }

        // 4. Natural Rock Outcrops & Boulder Formations near outer perimeter roads (152m..228m, DETAIL LOD)
        val outcropCount = 46
        for (i in 0 until outcropCount) {
            val angle = (i.toFloat() / outcropCount) * (PI * 2.0) + ((i % 3) * 0.03)
            val rxDist = if (abs(cos(angle)) > abs(sin(angle))) {
                156f + ((i * 17) % 58).toFloat()
            } else {
                142f + ((i * 19) % 64).toFloat()
            }
            val bx = cos(angle).toFloat() * rxDist
            val bz = sin(angle).toFloat() * rxDist
            if (!isSafeExteriorCoord(bx, bz, margin = 7f)) continue
            addRockOutcropCluster(chunkFor(bx, bz), bx, bz, seed = 300 + i * 13)
        }

        // 5. Sparse Arid Vegetation (Hardy Junipers & Desert Scrub Bushes, DETAIL LOD)
        val vegCount = 68
        for (i in 0 until vegCount) {
            val angle = (i.toFloat() / vegCount) * (PI * 2.0) + ((i * 7) % 10) * 0.015
            val dist = 154f + ((i * 29) % 72).toFloat()
            val vx = cos(angle).toFloat() * dist
            val vz = sin(angle).toFloat() * dist
            if (!isSafeExteriorCoord(vx, vz, margin = 4.5f)) continue
            val mb = chunkFor(vx, vz)
            if (i % 3 == 0) {
                addAridJuniperTree(mb, vx, vz, scale = 0.85f + (i % 4) * 0.22f, seed = 500 + i)
            } else {
                addDesertScrubBush(mb, vx, vz, scale = 0.8f + (i % 5) * 0.20f, seed = 700 + i)
            }
        }

        return listOf(
            north.buildAndUpload(),
            south.buildAndUpload(),
            east.buildAndUpload(),
            west.buildAndUpload()
        )
    }

    /**
     * Guarantees zero overlap with the locked ±140m x ±120m base footprint + exterior perimeter clearance,
     * and preserves the Southern entrance highway corridor (X: -26..+26, Z: 120..225).
     */
    private fun isSafeExteriorCoord(x: Float, z: Float, margin: Float): Boolean {
        // Protect ENTIRE expanded Update 14 military base perimeter (West Annex -204..+280, Z: -120..+150)
        val insideExpandedBase = x in (BaseExpansionAndMosqueBuilder.EXPANDED_MIN_X - margin)..(BaseExpansionAndMosqueBuilder.EXPANDED_MAX_X + margin) &&
            z in (BaseExpansionAndMosqueBuilder.EXPANDED_MIN_Z - margin)..(BaseExpansionAndMosqueBuilder.EXPANDED_SOUTH_EAST_Z + margin)
        if (insideExpandedBase) return false
        val inSouthHighwayCorridor = (z > 116f && z < 560f && abs(x) < (34f + margin))
        if (inSouthHighwayCorridor) return false
        if (WorldExpansionTownsBuilder.isInsideTownOrRegionalCorridor(x, z, margin)) return false
        return true
    }

    private data class MesaSpec(
        val cx: Float,
        val cz: Float,
        val baseRadius: Float,
        val topRadius: Float,
        val height: Float,
        val sides: Int,
        val seed: Int
    )

    private fun hashNoise(seed: Int, idx: Int): Float {
        val n = sin((seed * 12.9898 + idx * 78.233)).toFloat() * 43758.547f
        return n - kotlin.math.floor(n)
    }

    /**
     * Builds a two-tier faceted desert mountain peak with lower scree skirt and upper craggy summit.
     * Winding order verified CCW outward (+Y and radially outward).
     */
    private fun addSculptedMountainPeak(
        mb: MeshBuilder,
        cx: Float,
        cz: Float,
        baseRadius: Float,
        peakHeight: Float,
        seed: Int,
        r: Float,
        g: Float,
        b: Float
    ) {
        val sides = 10
        val midY = peakHeight * 0.46f
        val peakX = cx + (hashNoise(seed, 91) - 0.5f) * baseRadius * 0.24f
        val peakZ = cz + (hashNoise(seed, 92) - 0.5f) * baseRadius * 0.24f

        val basePts = Array(sides) { idx ->
            val a = (idx.toFloat() / sides) * (PI * 2.0)
            val rad = baseRadius * (0.82f + hashNoise(seed, idx) * 0.36f)
            Vec3(cx + cos(a).toFloat() * rad, -0.8f, cz + sin(a).toFloat() * rad)
        }
        val midPts = Array(sides) { idx ->
            val a = (idx.toFloat() / sides) * (PI * 2.0) + 0.10
            val rad = baseRadius * (0.44f + hashNoise(seed + 7, idx) * 0.22f)
            val yVar = midY * (0.88f + hashNoise(seed + 13, idx) * 0.24f)
            Vec3(cx + cos(a).toFloat() * rad, yVar, cz + sin(a).toFloat() * rad)
        }
        val summitPts = Array(sides) { idx ->
            val a = (idx.toFloat() / sides) * (PI * 2.0)
            val rad = baseRadius * 0.08f
            Vec3(peakX + cos(a).toFloat() * rad, peakHeight, peakZ + sin(a).toFloat() * rad)
        }

        for (i in 0 until sides) {
            val next = (i + 1) % sides
            val shade = 0.90f + hashNoise(seed + 21, i) * 0.18f
            // Lower talus slope (warmer ochre desert sand)
            mb.addQuadPoints(
                p0 = basePts[next],
                p1 = basePts[i],
                p2 = midPts[i],
                p3 = midPts[next],
                mat = MaterialType.TERRAIN_GROUND,
                r = (r * 1.04f * shade).coerceAtMost(0.95f),
                g = (g * 0.98f * shade).coerceAtMost(0.92f),
                b = (b * 0.90f * shade).coerceAtMost(0.88f),
                uScale = 5f,
                vScale = 3f,
                lod = LodTier.BASE,
                ao0 = 0.72f, ao1 = 0.72f, ao2 = 0.92f, ao3 = 0.92f
            )
            // Upper rocky peak face (slightly cooler/lighter weathered granite)
            mb.addQuadPoints(
                p0 = midPts[next],
                p1 = midPts[i],
                p2 = summitPts[i],
                p3 = summitPts[next],
                mat = MaterialType.CONCRETE,
                r = (r * 1.08f * shade).coerceAtMost(0.95f),
                g = (g * 1.06f * shade).coerceAtMost(0.94f),
                b = (b * 1.04f * shade).coerceAtMost(0.92f),
                uScale = 4f,
                vScale = 3f,
                lod = LodTier.BASE,
                ao0 = 0.90f, ao1 = 0.90f, ao2 = 1.0f, ao3 = 1.0f
            )
        }
    }

    /**
     * Builds a classic flat-topped desert mesa with sloped talus base, sheer stratified sandstone cliff band,
     * and elevated rock plateau surface.
     */
    private fun addDesertMesa(
        mb: MeshBuilder,
        cx: Float,
        cz: Float,
        baseRadius: Float,
        topRadius: Float,
        height: Float,
        sides: Int,
        seed: Int
    ) {
        val cliffStartY = height * 0.56f
        val basePts = Array(sides) { idx ->
            val a = (idx.toFloat() / sides) * (PI * 2.0)
            val rad = baseRadius * (0.86f + hashNoise(seed, idx) * 0.28f)
            Vec3(cx + cos(a).toFloat() * rad, -0.6f, cz + sin(a).toFloat() * rad)
        }
        val shoulderPts = Array(sides) { idx ->
            val a = (idx.toFloat() / sides) * (PI * 2.0)
            val rad = (topRadius * 1.15f) * (0.88f + hashNoise(seed + 5, idx) * 0.24f)
            Vec3(cx + cos(a).toFloat() * rad, cliffStartY, cz + sin(a).toFloat() * rad)
        }
        val rimPts = Array(sides) { idx ->
            val a = (idx.toFloat() / sides) * (PI * 2.0)
            val rad = topRadius * (0.88f + hashNoise(seed + 5, idx) * 0.24f)
            Vec3(cx + cos(a).toFloat() * rad, height, cz + sin(a).toFloat() * rad)
        }
        val topCenter = Vec3(cx, height + 0.35f, cz)

        for (i in 0 until sides) {
            val next = (i + 1) % sides
            val varTint = 0.92f + hashNoise(seed + 19, i) * 0.14f
            // Sloped talus skirt
            mb.addQuadPoints(
                p0 = basePts[next],
                p1 = basePts[i],
                p2 = shoulderPts[i],
                p3 = shoulderPts[next],
                mat = MaterialType.TERRAIN_GROUND,
                r = 0.64f * varTint,
                g = 0.54f * varTint,
                b = 0.42f * varTint,
                uScale = 4f,
                vScale = 2.5f,
                lod = LodTier.BASE,
                ao0 = 0.72f, ao1 = 0.72f, ao2 = 0.90f, ao3 = 0.90f
            )
            // Steep layered cliff wall
            mb.addQuadPoints(
                p0 = shoulderPts[next],
                p1 = shoulderPts[i],
                p2 = rimPts[i],
                p3 = rimPts[next],
                mat = MaterialType.CMU_BLOCK,
                r = 0.60f * varTint,
                g = 0.48f * varTint,
                b = 0.37f * varTint,
                uScale = 3.5f,
                vScale = 2f,
                lod = LodTier.BASE,
                ao0 = 0.85f, ao1 = 0.85f, ao2 = 1.0f, ao3 = 1.0f
            )
            // Flat plateau cap (CCW +Y normal)
            mb.addQuadPoints(
                p0 = rimPts[next],
                p1 = rimPts[i],
                p2 = topCenter,
                p3 = topCenter,
                mat = MaterialType.TERRAIN_GROUND,
                r = 0.66f,
                g = 0.58f,
                b = 0.46f,
                uScale = 3f,
                vScale = 3f,
                lod = LodTier.BASE,
                ao0 = 0.95f, ao1 = 0.95f, ao2 = 1.0f, ao3 = 1.0f
            )
        }
    }

    /**
     * Multi-boulder natural sandstone/granite rock outcrop cluster (DETAIL LOD).
     */
    private fun addRockOutcropCluster(mb: MeshBuilder, cx: Float, cz: Float, seed: Int) {
        val count = 2 + (seed % 3)
        for (k in 0 until count) {
            val ox = cx + (hashNoise(seed, k * 3) - 0.5f) * 6.5f
            val oz = cz + (hashNoise(seed, k * 3 + 1) - 0.5f) * 6.5f
            val rx = 2.1f + hashNoise(seed, k * 3 + 2) * 3.4f
            val ry = 1.1f + hashNoise(seed + 4, k) * 2.6f
            val rz = 1.8f + hashNoise(seed + 9, k) * 3.0f
            val tone = 0.50f + hashNoise(seed + 15, k) * 0.14f
            mb.addDome(
                cx = ox, bottomY = -0.25f, cz = oz,
                radiusX = rx, radiusY = ry, radiusZ = rz,
                stacks = 3, slices = 6,
                mat = MaterialType.CONCRETE,
                r = tone * 1.10f, g = tone * 0.98f, b = tone * 0.84f,
                lod = LodTier.DETAIL,
                fullSphere = false
            )
        }
    }

    /**
     * Hardy high-desert juniper / arid pine tree (DETAIL LOD).
     */
    private fun addAridJuniperTree(mb: MeshBuilder, cx: Float, cz: Float, scale: Float, seed: Int) {
        val trunkH = 2.2f * scale
        mb.addCylinderY(
            cx = cx, bottomY = -0.1f, cz = cz,
            radiusBottom = 0.24f * scale, radiusTop = 0.13f * scale, height = trunkH,
            segments = 6,
            mat = MaterialType.WOOD_TRAINING,
            r = 0.36f, g = 0.28f, b = 0.20f,
            lod = LodTier.DETAIL,
            capTop = false
        )
        val gTint = 0.34f + hashNoise(seed, 1) * 0.09f
        mb.addDome(
            cx = cx, bottomY = trunkH * 0.68f, cz = cz,
            radiusX = 1.85f * scale, radiusY = 1.65f * scale, radiusZ = 1.75f * scale,
            stacks = 4, slices = 7,
            mat = MaterialType.FOLIAGE,
            r = gTint * 0.78f, g = gTint, b = gTint * 0.62f,
            lod = LodTier.DETAIL,
            fullSphere = true
        )
        mb.addDome(
            cx = cx + 0.55f * scale, bottomY = trunkH * 1.05f, cz = cz - 0.35f * scale,
            radiusX = 1.25f * scale, radiusY = 1.20f * scale, radiusZ = 1.20f * scale,
            stacks = 3, slices = 6,
            mat = MaterialType.FOLIAGE,
            r = gTint * 0.84f, g = gTint * 1.06f, b = gTint * 0.65f,
            lod = LodTier.DETAIL,
            fullSphere = true
        )
    }

    /**
     * Low arid desert sagebrush / scrub clump (DETAIL LOD).
     */
    private fun addDesertScrubBush(mb: MeshBuilder, cx: Float, cz: Float, scale: Float, seed: Int) {
        val gTint = 0.36f + hashNoise(seed, 2) * 0.10f
        mb.addDome(
            cx = cx, bottomY = -0.08f, cz = cz,
            radiusX = 1.15f * scale, radiusY = 0.72f * scale, radiusZ = 1.05f * scale,
            stacks = 3, slices = 6,
            mat = MaterialType.FOLIAGE,
            r = gTint * 0.90f, g = gTint * 0.96f, b = gTint * 0.64f,
            lod = LodTier.DETAIL,
            fullSphere = false
        )
    }
}
