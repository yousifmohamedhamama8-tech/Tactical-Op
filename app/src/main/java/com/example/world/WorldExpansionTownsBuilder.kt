package com.example.world

import com.example.engine.AABB
import com.example.engine.LodTier
import com.example.engine.MaterialType
import com.example.engine.MeshBuilder
import com.example.engine.SectorRenderChunk
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class SwimmingPoolBounds(
    val cx: Float,
    val cz: Float,
    val halfW: Float,
    val halfD: Float,
    val waterY: Float
) {
    val centerX: Float get() = cx
    val centerZ: Float get() = cz
    val waterMinX: Float get() = cx - halfW
    val waterMaxX: Float get() = cx + halfW
    val waterMinZ: Float get() = cz - halfD
    val waterMaxZ: Float get() = cz + halfD
    val deckMinX: Float get() = cx - halfW - 3.25f
    val deckMaxX: Float get() = cx + halfW + 3.25f
    val deckMinZ: Float get() = cz - halfD - 3.25f
    val deckMaxZ: Float get() = cz + halfD + 3.25f

    fun contains(x: Float, z: Float, margin: Float = 0f): Boolean =
        x in (cx - halfW + margin)..(cx + halfW - margin) &&
            z in (cz - halfD + margin)..(cz + halfD - margin)
}

data class TownDefinition(
    val id: String,
    val nameEn: String,
    val nameAr: String,
    val cx: Float,
    val cz: Float,
    val radius: Float,
    val hasMosqueLandmark: Boolean = false
)

/**
 * Update 12 Additive World Expansion:
 * 1. Expanded Training Aquatics & Outdoor Weightlifting Gym Pad (South-West training edge, strictly outside existing structures).
 * 2. Three surrounding towns connected to the military base via regional paved desert highways:
 *    - Al-Noor Oasis Town (South-West along regional highway)
 *    - Al-Salam Crossroads Town (South-East commercial/supply depot town)
 *    - Jabal Ridge Village (North-West hillside settlement)
 * 3. Safe corridor reservation so natural desert rocks/cacti never spawn inside towns or regional roads.
 */
object WorldExpansionTownsBuilder {

    const val WORLD_MIN_X = -320f
    const val WORLD_MAX_X = 360f
    const val WORLD_MIN_Z = -260f
    const val WORLD_MAX_Z = 380f

    // Outdoor Weightlifting Pad & Swimming Pool placed strictly south-west of existing Training Sector
    const val WEIGHTLIFTING_PAD_X = -124f
    const val WEIGHTLIFTING_PAD_Z = 92f

    val SWIMMING_POOL = SwimmingPoolBounds(
        cx = -104f,
        cz = 92f,
        halfW = 9.0f,
        halfD = 5.0f,
        waterY = 0.08f
    )

    val TOWNS: List<TownDefinition> = listOf(
        TownDefinition(
            id = "town_al_noor",
            nameEn = "Al-Noor Oasis Town",
            nameAr = "بلدة واحة النور",
            cx = -168f,
            cz = 250f,
            radius = 52f,
            hasMosqueLandmark = true
        ),
        TownDefinition(
            id = "town_al_salam",
            nameEn = "Al-Salam Crossroads",
            nameAr = "تقاطع السلام",
            cx = 165f,
            cz = 265f,
            radius = 50f,
            hasMosqueLandmark = false
        ),
        TownDefinition(
            id = "town_jabal_ridge",
            nameEn = "Jabal Ridge Village",
            nameAr = "قرية جبل ريدج",
            cx = -188f,
            cz = -148f,
            radius = 44f,
            hasMosqueLandmark = true
        )
    )

    /**
     * Returns the localized town name if `(x, z)` is within or near one of the 3 surrounding towns, else null.
     */
    fun nearestTownName(x: Float, z: Float, isArabic: Boolean): String? {
        for (town in TOWNS) {
            val d = hypot(x - town.cx, z - town.cz)
            if (d <= town.radius + 16f) {
                return if (isArabic) town.nameAr else town.nameEn
            }
        }
        return null
    }

    /**
     * Used by [NaturalSurroundingsBuilder] so desert rocks, trees, and dunes never block
     * the 3 surrounding towns, regional highway corridors, or the new Training Pool/Gym pad.
     */
    fun isInsideTownOrRegionalCorridor(x: Float, z: Float, margin: Float = 8f): Boolean {
        // Training swimming pool + weightlifting pad
        if (x in (-142f - margin)..(-86f + margin) && z in (78f - margin)..(108f + margin)) return true

        // Three surrounding towns
        for (t in TOWNS) {
            if (hypot(x - t.cx, z - t.cz) <= t.radius + margin) return true
        }

        // South Main Highway running from Main Gate (Z=120) south to Z=340 along X=0
        if (abs(x) <= 13f + margin && z in 115f..345f) return true

        // East-West Regional Highway at Z=255 connecting Al-Noor (-168) <-> Main Hwy (0) <-> Al-Salam (+165)
        if (z in (244f - margin)..(266f + margin) && x in (-205f - margin)..(205f + margin)) return true

        // North-West Regional Spur connecting West Perimeter Highway (-145, Z=0..-148) to Jabal Ridge (-188, -148)
        if (x in (-154f - margin)..(-136f + margin) && z in (-156f - margin)..(255f + margin)) return true
        if (z in (-156f - margin)..(-140f + margin) && x in (-200f - margin)..(-136f + margin)) return true

        return false
    }

    /**
     * Builds the additive Outdoor Military Swimming Pool (with tiled deck, water surface, lane ropes,
     * lifeguard stand) and Outdoor Weightlifting Gym Pad (with barbell racks, benches, canopy shade).
     */
    fun buildTrainingAquaticsAndGymChunk(colliders: MutableList<AABB>): SectorRenderChunk {
        val mb = MeshBuilder("update12_training_aquatics_gym")

        // 1. Military Training Swimming Pool at (-104, 92)
        val p = SWIMMING_POOL
        // Surrounding concrete tiled pool deck
        mb.addGroundQuad(p.cx, 0.03f, p.cz, p.halfW * 2f + 6.5f, p.halfD * 2f + 6.5f, MaterialType.CONCRETE_PAVED, 0.78f, 0.78f, 0.75f, 0f, 3f)
        // Pool tiled rim coping
        mb.addBox(p.cx, 0.03f, p.cz - p.halfD - 0.35f, p.halfW * 2f + 1.4f, 0.24f, 0.7f, MaterialType.CONCRETE, 0.85f, 0.87f, 0.88f, 0f, 2f)
        mb.addBox(p.cx, 0.03f, p.cz + p.halfD + 0.35f, p.halfW * 2f + 1.4f, 0.24f, 0.7f, MaterialType.CONCRETE, 0.85f, 0.87f, 0.88f, 0f, 2f)
        mb.addBox(p.cx - p.halfW - 0.35f, 0.03f, p.cz, 0.7f, 0.24f, p.halfD * 2f, MaterialType.CONCRETE, 0.85f, 0.87f, 0.88f, 0f, 2f)
        mb.addBox(p.cx + p.halfW + 0.35f, 0.03f, p.cz, 0.7f, 0.24f, p.halfD * 2f, MaterialType.CONCRETE, 0.85f, 0.87f, 0.88f, 0f, 2f)
        // Clear blue pool water plane
        mb.addGroundQuad(
            p.cx, p.waterY, p.cz,
            p.halfW * 2f, p.halfD * 2f,
            MaterialType.GLASS,
            0.12f, 0.54f, 0.76f, 0f, 2f
        )
        // Floating lane divider lines (3 lanes)
        for (laneOffset in floatArrayOf(-2.4f, 0f, 2.4f)) {
            mb.addBox(
                p.cx, p.waterY + 0.04f, p.cz + laneOffset,
                p.halfW * 1.92f, 0.06f, 0.08f,
                MaterialType.METAL_PAINTED,
                0.92f, 0.74f, 0.16f, 0f, 2f, LodTier.DETAIL
            )
        }
        // Starting blocks along west edge
        for (laneOffset in floatArrayOf(-3.4f, -1.2f, 1.2f, 3.4f)) {
            mb.addBox(
                p.cx - p.halfW - 0.35f, 0.27f, p.cz + laneOffset,
                0.55f, 0.42f, 0.55f,
                MaterialType.MARKING_PAINT,
                0.88f, 0.88f, 0.90f, 0f, 1f, LodTier.DETAIL
            )
        }
        // Poolside equipment & safety hut + shade awning (north edge)
        val hutX = p.cx + p.halfW + 2.6f
        val hutZ = p.cz - 2.0f
        mb.addBox(hutX, 0.03f, hutZ, 3.0f, 2.6f, 3.2f, MaterialType.CONCRETE, 0.74f, 0.72f, 0.66f, 0f, 3f)
        mb.addBox(hutX, 2.63f, hutZ, 3.4f, 0.22f, 3.6f, MaterialType.METAL_CORRUGATED, 0.34f, 0.40f, 0.36f, 0f, 2f)
        colliders.add(AABB(hutX - 1.6f, 0f, hutZ - 1.7f, hutX + 1.6f, 2.9f, hutZ + 1.7f))

        // Lifeguard chair (south-east deck)
        val lgX = p.cx + p.halfW + 1.4f
        val lgZ = p.cz + 3.2f
        mb.addCylinderY(lgX, 0.03f, lgZ, 0.12f, 0.10f, 1.85f, 6, MaterialType.METAL_PAINTED, 0.25f, 0.28f, 0.30f, LodTier.DETAIL)
        mb.addBox(lgX, 1.88f, lgZ, 0.85f, 0.14f, 0.85f, MaterialType.WOOD_TRAINING, 0.78f, 0.20f, 0.18f, 0f, 1f, LodTier.DETAIL)
        mb.addBox(lgX, 2.02f, lgZ + 0.35f, 0.85f, 0.65f, 0.10f, MaterialType.METAL_PAINTED, 0.86f, 0.86f, 0.88f, 0f, 1f, LodTier.DETAIL)

        // 2. Outdoor Weightlifting & Strength Training Pad at (-124, 92)
        val gx = WEIGHTLIFTING_PAD_X
        val gz = WEIGHTLIFTING_PAD_Z
        // Rubberized gym mat deck on concrete base
        mb.addGroundQuad(gx, 0.03f, gz, 13.5f, 11.5f, MaterialType.CONCRETE_PAVED, 0.56f, 0.56f, 0.54f, 0f, 3f)
        mb.addGroundQuad(gx, 0.06f, gz, 11.8f, 9.8f, MaterialType.ASPHALT, 0.18f, 0.19f, 0.21f, 0f, 2f)
        // 4 Squat / Barbell Racks & Bench Press Stations
        val rackOffsets = arrayOf(-3.6f to -2.2f, 0f to -2.2f, 3.6f to -2.2f, -2.0f to 2.4f, 2.0f to 2.4f)
        for ((ox, oz) in rackOffsets) {
            val rx = gx + ox
            val rz = gz + oz
            // Uprights
            mb.addBox(rx - 0.68f, 0.06f, rz, 0.12f, 1.75f, 0.12f, MaterialType.METAL_PAINTED, 0.22f, 0.24f, 0.26f, 0f, 1f, LodTier.DETAIL)
            mb.addBox(rx + 0.68f, 0.06f, rz, 0.12f, 1.75f, 0.12f, MaterialType.METAL_PAINTED, 0.22f, 0.24f, 0.26f, 0f, 1f, LodTier.DETAIL)
            // Barbell resting across rack with plates
            mb.addBox(rx, 1.24f, rz, 2.05f, 0.06f, 0.06f, MaterialType.METAL_PAINTED, 0.78f, 0.80f, 0.82f, 0f, 1f, LodTier.DETAIL)
            mb.addBox(rx - 0.86f, 1.06f, rz, 0.16f, 0.42f, 0.42f, MaterialType.METAL_PAINTED, 0.16f, 0.18f, 0.20f, 0f, 1f, LodTier.DETAIL)
            mb.addBox(rx + 0.86f, 1.06f, rz, 0.16f, 0.42f, 0.42f, MaterialType.METAL_PAINTED, 0.16f, 0.18f, 0.20f, 0f, 1f, LodTier.DETAIL)
            // Weight bench
            mb.addBox(rx, 0.44f, rz + 0.55f, 0.48f, 0.14f, 1.28f, MaterialType.METAL_PAINTED, 0.28f, 0.30f, 0.32f, 0f, 1f, LodTier.DETAIL)
            colliders.add(AABB(rx - 0.95f, 0f, rz - 0.28f, rx + 0.95f, 1.85f, rz + 0.28f))
        }
        // Overhead steel-frame desert sun-shade canopy (4 corner posts + camo roof)
        for (px in floatArrayOf(gx - 6.2f, gx + 6.2f)) {
            for (pz in floatArrayOf(gz - 5.2f, gz + 5.2f)) {
                mb.addCylinderY(px, 0.03f, pz, 0.14f, 0.14f, 3.65f, 6, MaterialType.METAL_PAINTED, 0.34f, 0.36f, 0.34f, LodTier.DETAIL)
            }
        }
        mb.addBox(gx, 3.66f, gz, 13.0f, 0.16f, 11.0f, MaterialType.METAL_CORRUGATED, 0.46f, 0.48f, 0.36f, 0f, 3f)

        return mb.buildAndUpload()
    }

    /**
     * Builds the regional highways and all 3 surrounding desert/oasis towns as frustum-culled render chunks.
     */
    fun buildAllTownChunks(colliders: MutableList<AABB>): List<SectorRenderChunk> {
        val chunks = ArrayList<SectorRenderChunk>(4)

        // Chunk 0: Regional Paved Highway Network connecting Base Gate & Perimeter to all 3 Towns
        chunks.add(buildRegionalHighwaysChunk())

        // Chunks 1..3: One frustum-culled chunk per town
        for (town in TOWNS) {
            chunks.add(buildTownChunk(town, colliders))
        }
        return chunks
    }

    private fun buildRegionalHighwaysChunk(): SectorRenderChunk {
        val mb = MeshBuilder("update12_regional_highways")
        val roadY = 0.04f
        val markY = 0.065f

        // 1. South Regional Main Highway extending from Main Gate (Z=120) to Z=340
        mb.addGroundQuad(0f, roadY, 230f, 15.5f, 220f, MaterialType.ASPHALT, 0.22f, 0.23f, 0.25f, 0f, 6f)
        // Dashed yellow centerline
        var z = 128f
        while (z < 332f) {
            mb.addGroundQuad(0f, markY, z, 0.26f, 4.4f, MaterialType.MARKING_PAINT, 0.90f, 0.76f, 0.22f, 0f, 2f, LodTier.DETAIL)
            z += 11f
        }

        // 2. East-West Regional Highway at Z=255 connecting Al-Noor (-175) <-> Main Hwy (0) <-> Al-Salam (+175)
        mb.addGroundQuad(0f, roadY + 0.005f, 255f, 380f, 13.0f, MaterialType.ASPHALT, 0.23f, 0.24f, 0.26f, 0f, 6f)
        var x = -182f
        while (x < 182f) {
            if (abs(x) > 10f) {
                mb.addGroundQuad(x, markY + 0.005f, 255f, 4.4f, 0.24f, MaterialType.MARKING_PAINT, 0.90f, 0.76f, 0.22f, 0f, 2f, LodTier.DETAIL)
            }
            x += 12f
        }

        // 3. West Perimeter Highway running North from Al-Noor (Z=255) up to Jabal Ridge (Z=-148) along X=-145
        mb.addGroundQuad(-145f, roadY, 54f, 11.0f, 405f, MaterialType.ASPHALT, 0.24f, 0.25f, 0.27f, 0f, 6f)
        mb.addGroundQuad(-168f, roadY + 0.004f, -148f, 46f, 10.5f, MaterialType.ASPHALT, 0.24f, 0.25f, 0.27f, 0f, 5f)
        var nz = -138f
        while (nz < 245f) {
            mb.addGroundQuad(-145f, markY, nz, 0.24f, 4.0f, MaterialType.MARKING_PAINT, 0.88f, 0.88f, 0.85f, 0f, 2f, LodTier.DETAIL)
            nz += 14f
        }

        // 4. Dry Wadi Culvert Bridge & Guardrails along East-West Highway at X=-78
        mb.addBox(-78f, -0.05f, 255f, 26f, 0.16f, 16f, MaterialType.TERRAIN_GROUND, 0.60f, 0.52f, 0.38f, 0f, 4f)
        mb.addBox(-78f, 0.08f, 248.2f, 22f, 0.82f, 0.36f, MaterialType.CONCRETE, 0.76f, 0.74f, 0.69f, 0f, 2f)
        mb.addBox(-78f, 0.08f, 261.8f, 22f, 0.82f, 0.36f, MaterialType.CONCRETE, 0.76f, 0.74f, 0.69f, 0f, 2f)

        // 5. Highway Lighting Poles at main Crossroads (0, 255)
        for (px in floatArrayOf(-10.5f, 10.5f)) {
            for (pz in floatArrayOf(245f, 265f)) {
                mb.addCylinderY(px, 0f, pz, 0.14f, 0.10f, 7.2f, 6, MaterialType.METAL_PAINTED, 0.30f, 0.32f, 0.34f, LodTier.DETAIL)
                mb.addBox(px, 7.1f, pz, 0.8f, 0.22f, 0.35f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.88f, 0.64f, 0f, 1f, LodTier.DETAIL)
            }
        }

        return mb.buildAndUpload()
    }

    private fun buildTownChunk(town: TownDefinition, colliders: MutableList<AABB>): SectorRenderChunk {
        val mb = MeshBuilder("update12_${town.id}")
        val cx = town.cx
        val cz = town.cz

        // Paved central town plaza + internal street cross
        mb.addGroundQuad(cx, 0.035f, cz, town.radius * 1.45f, town.radius * 1.45f, MaterialType.CONCRETE_PAVED, 0.68f, 0.64f, 0.56f, 0f, 5f)
        mb.addGroundQuad(cx, 0.05f, cz, town.radius * 1.75f, 9.5f, MaterialType.ASPHALT, 0.25f, 0.26f, 0.28f, 0f, 5f)
        mb.addGroundQuad(cx, 0.052f, cz, 9.5f, town.radius * 1.75f, MaterialType.ASPHALT, 0.25f, 0.26f, 0.28f, 0f, 5f)

        // Modular low-rise town blocks arranged in 4 neat quadrants around the town square
        val blockOffsets = arrayOf(
            // Quadrant NW
            floatArrayOf(-18f, -18f, 11f, 6.4f, 9.5f, 0.84f, 0.79f, 0.68f),
            floatArrayOf(-32f, -15f, 9.5f, 4.2f, 8.0f, 0.80f, 0.73f, 0.62f),
            floatArrayOf(-17f, -32f, 10.5f, 7.8f, 8.5f, 0.78f, 0.76f, 0.70f),
            // Quadrant NE
            floatArrayOf(18f, -18f, 11.5f, 5.2f, 9.5f, 0.82f, 0.77f, 0.66f),
            floatArrayOf(32f, -16f, 9.0f, 4.4f, 8.5f, 0.76f, 0.71f, 0.61f),
            floatArrayOf(17f, -31f, 10.0f, 6.8f, 8.0f, 0.85f, 0.81f, 0.73f),
            // Quadrant SW
            floatArrayOf(-18f, 18f, 11.0f, 5.6f, 9.0f, 0.81f, 0.74f, 0.63f),
            floatArrayOf(-31f, 19f, 9.5f, 4.0f, 8.0f, 0.84f, 0.78f, 0.67f),
            // Quadrant SE
            floatArrayOf(18f, 18f, 12.0f, 6.2f, 9.5f, 0.79f, 0.75f, 0.67f),
            floatArrayOf(31f, 18f, 9.2f, 4.6f, 8.2f, 0.83f, 0.77f, 0.68f)
        )

        for ((idx, spec) in blockOffsets.withIndex()) {
            val bx = cx + spec[0]
            val bz = cz + spec[1]
            val w = spec[2]
            val h = spec[3]
            val d = spec[4]
            val r = spec[5]
            val g = spec[6]
            val b = spec[7]

            // Main plastered masonry structure
            mb.addBox(bx, 0.04f, bz, w, h, d, MaterialType.CMU_BLOCK, r, g, b, 0f, 4f)
            // Rooftop parapet trim
            mb.addBox(bx, h + 0.04f, bz, w + 0.25f, 0.45f, d + 0.25f, MaterialType.CONCRETE, r * 0.86f, g * 0.86f, b * 0.86f, 0f, 3f)
            // Illuminated night window band along facades
            mb.addBox(bx, h * 0.56f, bz + d * 0.502f, w * 0.72f, 1.15f, 0.08f, MaterialType.GLASS, 0.34f, 0.44f, 0.50f, 0f, 2f, LodTier.DETAIL)
            mb.addBox(bx, h * 0.56f, bz - d * 0.502f, w * 0.72f, 1.15f, 0.08f, MaterialType.GLASS, 0.34f, 0.44f, 0.50f, 0f, 2f, LodTier.DETAIL)
            // Rooftop water tank on alternate buildings
            if (idx % 2 == 0) {
                mb.addBox(bx + w * 0.22f, h + 0.50f, bz - d * 0.18f, 1.4f, 1.3f, 1.4f, MaterialType.CONCRETE, 0.82f, 0.84f, 0.86f, 0f, 1f, LodTier.DETAIL)
            }
            // Ground-floor market awning on street-facing side
            if (idx % 3 == 0) {
                mb.addBox(bx, 2.75f, bz + d * 0.56f, w * 0.76f, 0.18f, 1.35f, MaterialType.METAL_PAINTED, 0.62f, 0.34f, 0.22f, 0f, 2f, LodTier.DETAIL)
            }
            colliders.add(AABB(bx - w * 0.52f, 0f, bz - d * 0.52f, bx + w * 0.52f, h + 0.6f, bz + d * 0.52f))
        }

        // Civic Landmark Dome & Minaret Tower in towns with landmark flag
        if (town.hasMosqueLandmark) {
            val lx = cx
            val lz = cz - 34f
            mb.addBox(lx, 0.04f, lz, 13.0f, 6.2f, 11.5f, MaterialType.CONCRETE, 0.88f, 0.85f, 0.78f, 0f, 4f)
            mb.addDome(lx, 6.24f, lz, 4.2f, 3.6f, 4.2f, 6, 10, MaterialType.METAL_PAINTED, 0.76f, 0.68f, 0.42f, LodTier.BASE)
            mb.addCylinderY(lx + 6.8f, 0.04f, lz + 4.2f, 1.1f, 0.85f, 15.5f, 8, MaterialType.CONCRETE, 0.88f, 0.85f, 0.78f, LodTier.BASE)
            colliders.add(AABB(lx - 6.8f, 0f, lz - 6.0f, lx + 8.1f, 15.5f, lz + 6.0f))
        }

        // Oasis Palm Trees around plaza corners (uses MaterialType.FOLIAGE so Update 12 wind sway shader animates them!)
        val palmSpots = arrayOf(-7.5f to -7.5f, 7.5f to -7.5f, -7.5f to 7.5f, 7.5f to 7.5f, -26f to 0f, 26f to 0f)
        for ((ox, oz) in palmSpots) {
            val px = cx + ox
            val pz = cz + oz
            mb.addCylinderY(px, 0.04f, pz, 0.28f, 0.18f, 5.4f, 6, MaterialType.WOOD_TRAINING, 0.42f, 0.31f, 0.20f, LodTier.DETAIL)
            for (frond in 0 until 5) {
                val ang = frond * 72f
                val rad = ang * (Math.PI / 180.0)
                val fx = px + cos(rad).toFloat() * 1.4f
                val fz = pz + sin(rad).toFloat() * 1.4f
                mb.addBox(fx, 5.2f, fz, 2.4f, 0.22f, 0.85f, MaterialType.FOLIAGE, 0.24f, 0.44f, 0.22f, ang, 2f, LodTier.DETAIL)
            }
        }

        // Town street lamps along the main cross avenues
        for (offset in floatArrayOf(-24f, -10f, 10f, 24f)) {
            val sx = cx + offset
            val sz = cz + 6.2f
            mb.addCylinderY(sx, 0.04f, sz, 0.12f, 0.08f, 5.8f, 6, MaterialType.METAL_PAINTED, 0.26f, 0.28f, 0.30f, LodTier.DETAIL)
            mb.addBox(sx, 5.75f, sz, 0.65f, 0.18f, 0.30f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.86f, 0.58f, 0f, 1f, LodTier.DETAIL)
        }

        return mb.buildAndUpload()
    }
}
