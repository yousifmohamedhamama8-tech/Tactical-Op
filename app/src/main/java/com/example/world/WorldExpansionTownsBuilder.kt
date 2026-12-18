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

enum class OutsideCityDistrictKind {
    RESIDENTIAL,
    COMMERCIAL,
    INDUSTRIAL,
    PUBLIC_CIVIC,
    COUNTRYSIDE_NATURAL
}

data class CityDistrictZone(
    val kind: OutsideCityDistrictKind,
    val nameEn: String,
    val nameAr: String,
    val minX: Float,
    val maxX: Float,
    val minZ: Float,
    val maxZ: Float,
    val buildingCount: Int,
    val landmarkEn: String
)

/**
 * Update 12 + Update 14 Part 3 Additive World Expansion:
 * 1. Expanded Training Aquatics & Outdoor Weightlifting Gym Pad (South-West training edge).
 * 2. Al-Manara Connected Outside City (South of Main Highway, Z: 335..565, X: -255..+255)
 *    organized into 5 distinct believable districts (Residential, Commercial, Industrial,
 *    Public/Civic, and Countryside/Natural Green Oases).
 * 3. Five connected surrounding towns & settlements linked by paved multi-lane regional highways.
 * 4. Safe corridor reservation so desert rocks/trees never block roads, sidewalks, entrances, or parade ground.
 */
object WorldExpansionTownsBuilder {

    const val WORLD_MIN_X = -560f
    const val WORLD_MAX_X = 580f
    const val WORLD_MIN_Z = -480f
    const val WORLD_MAX_Z = 620f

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

    val CITY_DISTRICTS: List<CityDistrictZone> = listOf(
        CityDistrictZone(
            kind = OutsideCityDistrictKind.RESIDENTIAL,
            nameEn = "Al-Manara Residential Quarter",
            nameAr = "الحي السكني — المنارة",
            minX = -245f, maxX = -75f, minZ = 350f, maxZ = 495f,
            buildingCount = 12,
            landmarkEn = "Terraced Apartments & Courtyard Villas"
        ),
        CityDistrictZone(
            kind = OutsideCityDistrictKind.COMMERCIAL,
            nameEn = "Al-Manara Commercial Boulevard",
            nameAr = "الحي التجاري — المنارة",
            minX = -65f, maxX = 65f, minZ = 345f, maxZ = 485f,
            buildingCount = 10,
            landmarkEn = "Central Market, Shops & Cafes"
        ),
        CityDistrictZone(
            kind = OutsideCityDistrictKind.INDUSTRIAL,
            nameEn = "Al-Manara Industrial Park",
            nameAr = "المنطقة الصناعية — المنارة",
            minX = 80f, maxX = 245f, minZ = 355f, maxZ = 500f,
            buildingCount = 8,
            landmarkEn = "Warehouses, Workshops & Storage Silos"
        ),
        CityDistrictZone(
            kind = OutsideCityDistrictKind.PUBLIC_CIVIC,
            nameEn = "Al-Manara Civic Plaza & Park",
            nameAr = "الساحة المدنية والحديقة العامة",
            minX = -65f, maxX = 65f, minZ = 495f, maxZ = 568f,
            buildingCount = 4,
            landmarkEn = "Civic Hall & Fountain Green Park"
        ),
        CityDistrictZone(
            kind = OutsideCityDistrictKind.COUNTRYSIDE_NATURAL,
            nameEn = "Green Valley & Desert Oases",
            nameAr = "الواحات الخضراء والريف المحيط",
            minX = -400f, maxX = -265f, minZ = 275f, maxZ = 475f,
            buildingCount = 0,
            landmarkEn = "Planted Groves, Green Parks & Scenic Trails"
        )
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
        ),
        TownDefinition(
            id = "town_al_waha_east",
            nameEn = "Al-Waha East Settlement",
            nameAr = "مستوطنة الواحة الشرقية",
            cx = 345f,
            cz = 255f,
            radius = 48f,
            hasMosqueLandmark = true
        ),
        TownDefinition(
            id = "town_north_ridge",
            nameEn = "North Ridge Outpost",
            nameAr = "بلدة المرتفع الشمالي",
            cx = 180f,
            cz = -275f,
            radius = 44f,
            hasMosqueLandmark = false
        )
    )

    /**
     * Returns the localized town name if `(x, z)` is within or near one of the 3 surrounding towns, else null.
     */
    fun nearestTownName(x: Float, z: Float, isArabic: Boolean): String? {
        for (district in CITY_DISTRICTS) {
            if (x in district.minX..district.maxX && z in district.minZ..district.maxZ) {
                return if (isArabic) district.nameAr else district.nameEn
            }
        }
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
     * Al-Manara City, the 5 surrounding towns, regional highway corridors, or the new Training Pool/Gym pad.
     */
    fun isInsideTownOrRegionalCorridor(x: Float, z: Float, margin: Float = 8f): Boolean {
        // Training swimming pool + weightlifting pad
        if (x in (-142f - margin)..(-86f + margin) && z in (78f - margin)..(108f + margin)) return true

        // Update 13 + 14 Expanded Perimeter (West Annex & East Airfield/Logistics Complex)
        if (x in (BaseExpansionAndMosqueBuilder.EXPANDED_MIN_X - margin)..(BaseExpansionAndMosqueBuilder.EXPANDED_MAX_X + margin) &&
            z in (BaseExpansionAndMosqueBuilder.EXPANDED_MIN_Z - margin)..(BaseExpansionAndMosqueBuilder.EXPANDED_SOUTH_EAST_Z + margin)
        ) return true
        if (x in (164f - margin)..(186f + margin) && z in (130f - margin)..(262f + margin)) return true

        // Update 14 Al-Manara Outside City (all 5 connected districts + countryside green parks)
        if (x in (-265f - margin)..(265f + margin) && z in (330f - margin)..(580f + margin)) return true
        if (x in (-410f - margin)..(-255f + margin) && z in (265f - margin)..(485f + margin)) return true
        if (x in (255f - margin)..(410f + margin) && z in (260f - margin)..(470f + margin)) return true

        // All 5 surrounding towns
        for (t in TOWNS) {
            if (hypot(x - t.cx, z - t.cz) <= t.radius + margin) return true
        }

        // South Main Highway running from Main Gate (Z=120) south through Al-Manara City to Z=575 along X=0
        if (abs(x) <= 13f + margin && z in 115f..580f) return true

        // East-West Regional Highway at Z=255 connecting Al-Noor (-168) <-> Main Hwy (0) <-> Al-Salam (+165) <-> Al-Waha (+345)
        if (z in (244f - margin)..(266f + margin) && x in (-205f - margin)..(395f + margin)) return true

        // Al-Manara City Cross Boulevard at Z=420 connecting Residential (-245) <-> Commercial (0) <-> Industrial (+245)
        if (z in (410f - margin)..(430f + margin) && x in (-260f - margin)..(260f + margin)) return true

        // West Perimeter Highway connecting Al-Noor (-168, 255) North to Jabal Ridge (-188, -148)
        if (x in (-220f - margin)..(-204f + margin) && z in (-156f - margin)..(255f + margin)) return true
        if (z in (-156f - margin)..(-140f + margin) && x in (-220f - margin)..(-136f + margin)) return true

        // North Ridge Highway Spur running North along X=180 from East Airfield North road (Z=-120) to North Ridge Outpost (Z=-275)
        if (x in (170f - margin)..(190f + margin) && z in (-290f - margin)..(-115f + margin)) return true

        return false
    }

    /**
     * Pure-JVM verifiable placement guarantee: verifies that all 5 outside city districts exist,
     * sit cleanly outside the military base perimeter & Central Parade Ground, and have valid bounds.
     */
    fun validateOutsideCityClearance(): Boolean {
        val requiredKinds = OutsideCityDistrictKind.entries.toSet()
        if (CITY_DISTRICTS.map { it.kind }.toSet() != requiredKinds) return false
        for (d in CITY_DISTRICTS) {
            if (d.minX >= d.maxX || d.minZ >= d.maxZ) return false
            if (d.minX < WORLD_MIN_X || d.maxX > WORLD_MAX_X || d.minZ < WORLD_MIN_Z || d.maxZ > WORLD_MAX_Z) return false
            // Must never overlap the military base perimeter or Central Parade Ground
            val cx = (d.minX + d.maxX) * 0.5f
            val cz = (d.minZ + d.maxZ) * 0.5f
            if (BaseExpansionAndMosqueBuilder.isInsideExpandedBasePerimeter(cx, cz)) return false
            if (BaseNavigationGraph.isInsideParadeGroundVehicleRestriction(cx, cz)) return false
        }
        return TOWNS.size >= 5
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
     * Builds the regional highways, all 5 surrounding towns, and Al-Manara Outside City (5 districts)
     * as frustum-culled render chunks.
     */
    fun buildAllTownChunks(colliders: MutableList<AABB>): List<SectorRenderChunk> {
        val chunks = ArrayList<SectorRenderChunk>(8)

        // Chunk 0: Regional Paved Highway Network connecting Base, Al-Manara City & all 5 Towns
        chunks.add(buildRegionalHighwaysChunk())

        // Chunks 1..5: One frustum-culled chunk per town
        for (town in TOWNS) {
            chunks.add(buildTownChunk(town, colliders))
        }

        // Chunk 6: Al-Manara Connected Outside City (Residential, Commercial, Industrial, Civic & Green Oases)
        chunks.add(buildOutsideCityChunk(colliders))
        return chunks
    }

    private fun buildRegionalHighwaysChunk(): SectorRenderChunk {
        val mb = MeshBuilder("update13_regional_highways")
        val roadY = 0.04f
        val shoulderY = 0.032f
        val markY = 0.068f

        // 1. South Regional Main Highway extending from Main Gate (Z=120) to Z=340 with paved shoulders & edge markings
        mb.addGroundQuad(0f, shoulderY, 230f, 20.5f, 224f, MaterialType.CONCRETE_PAVED, 0.56f, 0.52f, 0.44f, 0f, 6f)
        mb.addGroundQuad(0f, roadY, 230f, 15.5f, 222f, MaterialType.ASPHALT, 0.22f, 0.23f, 0.25f, 0f, 6f)
        // Continuous crisp white road edge lines on both sides
        mb.addGroundQuad(-7.1f, markY, 230f, 0.20f, 220f, MaterialType.MARKING_PAINT, 0.88f, 0.88f, 0.85f, 0f, 4f, LodTier.DETAIL)
        mb.addGroundQuad(7.1f, markY, 230f, 0.20f, 220f, MaterialType.MARKING_PAINT, 0.88f, 0.88f, 0.85f, 0f, 4f, LodTier.DETAIL)
        var z = 126f
        while (z < 334f) {
            if (z < 245f || z > 265f) {
                mb.addGroundQuad(0f, markY, z, 0.26f, 4.4f, MaterialType.MARKING_PAINT, 0.92f, 0.76f, 0.22f, 0f, 2f, LodTier.DETAIL)
            }
            z += 11f
        }
        // Roadside highway lighting poles along Main Highway approach
        for (lz in floatArrayOf(155f, 195f, 235f, 285f, 320f)) {
            for (sx in floatArrayOf(-10.2f, 10.2f)) {
                mb.addCylinderY(sx, 0f, lz, 0.13f, 0.09f, 7.0f, 6, MaterialType.METAL_PAINTED, 0.30f, 0.32f, 0.34f, LodTier.DETAIL)
                val armX = if (sx < 0f) sx + 0.9f else sx - 0.9f
                mb.addBox(armX, 6.85f, lz, 1.8f, 0.12f, 0.14f, MaterialType.METAL_PAINTED, 0.30f, 0.32f, 0.34f, 0f, 1f, LodTier.DETAIL)
                mb.addBox(armX, 6.72f, lz, 0.75f, 0.16f, 0.32f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.88f, 0.64f, 0f, 1f, LodTier.DETAIL)
            }
        }

        // 2. East-West Regional Highway at Z=255 connecting Al-Noor (-175) <-> Main Hwy (0) <-> Al-Salam (+175)
        mb.addGroundQuad(0f, shoulderY + 0.004f, 255f, 412f, 17.5f, MaterialType.CONCRETE_PAVED, 0.56f, 0.52f, 0.44f, 0f, 6f)
        mb.addGroundQuad(0f, roadY + 0.005f, 255f, 408f, 13.0f, MaterialType.ASPHALT, 0.23f, 0.24f, 0.26f, 0f, 6f)
        mb.addGroundQuad(0f, markY + 0.005f, 249.1f, 396f, 0.18f, MaterialType.MARKING_PAINT, 0.88f, 0.88f, 0.85f, 0f, 4f, LodTier.DETAIL)
        mb.addGroundQuad(0f, markY + 0.005f, 260.9f, 396f, 0.18f, MaterialType.MARKING_PAINT, 0.88f, 0.88f, 0.85f, 0f, 4f, LodTier.DETAIL)
        var x = -190f
        while (x < 190f) {
            if (abs(x) > 12f) {
                mb.addGroundQuad(x, markY + 0.006f, 255f, 4.4f, 0.24f, MaterialType.MARKING_PAINT, 0.92f, 0.76f, 0.22f, 0f, 2f, LodTier.DETAIL)
            }
            x += 12f
        }
        // Main Highway Crossroads Intersection Box + Zebra Crosswalk Stripes + Turn Apron
        mb.addGroundQuad(0f, roadY + 0.008f, 255f, 21f, 19f, MaterialType.ASPHALT, 0.21f, 0.22f, 0.24f, 0f, 4f)
        for (i in -3..3) {
            mb.addGroundQuad(i * 1.9f, markY + 0.008f, 245.5f, 0.85f, 2.4f, MaterialType.MARKING_PAINT, 0.92f, 0.92f, 0.90f, 0f, 1f, LodTier.DETAIL)
            mb.addGroundQuad(i * 1.9f, markY + 0.008f, 264.5f, 0.85f, 2.4f, MaterialType.MARKING_PAINT, 0.92f, 0.92f, 0.90f, 0f, 1f, LodTier.DETAIL)
        }
        // Overhead Highway Directional Gantry Arch at Z = 232 (before Crossroads)
        mb.addCylinderY(-9.4f, 0f, 232f, 0.24f, 0.20f, 6.6f, 8, MaterialType.METAL_PAINTED, 0.44f, 0.46f, 0.48f, LodTier.DETAIL)
        mb.addCylinderY(9.4f, 0f, 232f, 0.24f, 0.20f, 6.6f, 8, MaterialType.METAL_PAINTED, 0.44f, 0.46f, 0.48f, LodTier.DETAIL)
        mb.addBox(0f, 6.2f, 232f, 19.4f, 0.36f, 0.42f, MaterialType.METAL_PAINTED, 0.46f, 0.48f, 0.50f, 0f, 2f, LodTier.DETAIL)
        mb.addBox(0f, 5.45f, 232.22f, 8.8f, 1.45f, 0.14f, MaterialType.METAL_PAINTED, 0.10f, 0.34f, 0.22f, 0f, 2f, LodTier.DETAIL)
        mb.addBox(0f, 6.25f, 232.34f, 7.6f, 0.14f, 0.10f, MaterialType.MARKING_PAINT, 0.94f, 0.94f, 0.92f, 0f, 1f, LodTier.DETAIL)

        // 3. West Perimeter Highway running North from Al-Noor (Z=255) up to Jabal Ridge (Z=-148) along X=-145
        mb.addGroundQuad(-145f, shoulderY, 54f, 14.8f, 412f, MaterialType.CONCRETE_PAVED, 0.56f, 0.52f, 0.44f, 0f, 6f)
        mb.addGroundQuad(-145f, roadY, 54f, 11.0f, 408f, MaterialType.ASPHALT, 0.24f, 0.25f, 0.27f, 0f, 6f)
        mb.addGroundQuad(-150.0f, markY, 54f, 0.18f, 402f, MaterialType.MARKING_PAINT, 0.88f, 0.88f, 0.85f, 0f, 4f, LodTier.DETAIL)
        mb.addGroundQuad(-140.0f, markY, 54f, 0.18f, 402f, MaterialType.MARKING_PAINT, 0.88f, 0.88f, 0.85f, 0f, 4f, LodTier.DETAIL)
        mb.addGroundQuad(-168f, roadY + 0.004f, -148f, 52f, 10.5f, MaterialType.ASPHALT, 0.24f, 0.25f, 0.27f, 0f, 5f)
        var nz = -138f
        while (nz < 245f) {
            mb.addGroundQuad(-145f, markY, nz, 0.24f, 4.0f, MaterialType.MARKING_PAINT, 0.90f, 0.78f, 0.26f, 0f, 2f, LodTier.DETAIL)
            nz += 14f
        }

        // 4. East Regional Logistics Connector Spur from Al-Salam (175, 255) North to Dedicated Logistics Complex (Z=124)
        mb.addGroundQuad(175f, shoulderY, 190f, 14.0f, 134f, MaterialType.CONCRETE_PAVED, 0.56f, 0.52f, 0.44f, 0f, 5f)
        mb.addGroundQuad(175f, roadY + 0.003f, 190f, 10.5f, 132f, MaterialType.ASPHALT, 0.23f, 0.24f, 0.26f, 0f, 5f)
        var ez = 132f
        while (ez < 246f) {
            mb.addGroundQuad(175f, markY + 0.003f, ez, 0.22f, 4.0f, MaterialType.MARKING_PAINT, 0.90f, 0.78f, 0.24f, 0f, 2f, LodTier.DETAIL)
            ez += 13f
        }

        // 5. Dry Wadi Culvert Bridge & Concrete Guardrails along East-West Highway at X=-78
        mb.addBox(-78f, -0.05f, 255f, 26f, 0.16f, 16f, MaterialType.TERRAIN_GROUND, 0.60f, 0.52f, 0.38f, 0f, 4f)
        mb.addBox(-78f, 0.08f, 248.0f, 24f, 0.86f, 0.42f, MaterialType.CONCRETE, 0.76f, 0.74f, 0.69f, 0f, 2f)
        mb.addBox(-78f, 0.08f, 262.0f, 24f, 0.86f, 0.42f, MaterialType.CONCRETE, 0.76f, 0.74f, 0.69f, 0f, 2f)

        // 6. Highway Lighting Poles at main Crossroads (0, 255)
        for (px in floatArrayOf(-10.8f, 10.8f)) {
            for (pz in floatArrayOf(244.5f, 265.5f)) {
                mb.addCylinderY(px, 0f, pz, 0.14f, 0.10f, 7.4f, 6, MaterialType.METAL_PAINTED, 0.30f, 0.32f, 0.34f, LodTier.DETAIL)
                mb.addBox(px, 7.25f, pz, 0.85f, 0.22f, 0.36f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.88f, 0.64f, 0f, 1f, LodTier.DETAIL)
            }
        }

        // 7. Update 14 Highway Extensions:
        //    a) South Main Highway Extension into Al-Manara City (Z = 335..568)
        mb.addGroundQuad(0f, shoulderY, 452f, 22.0f, 236f, MaterialType.CONCRETE_PAVED, 0.62f, 0.59f, 0.52f, 0f, 6f)
        mb.addGroundQuad(0f, roadY, 452f, 16.0f, 234f, MaterialType.ASPHALT, 0.22f, 0.23f, 0.25f, 0f, 6f)
        //    b) Al-Manara City East-West Grand Boulevard (Z = 420, X = -255..+255)
        mb.addGroundQuad(0f, shoulderY + 0.003f, 420f, 514f, 19.0f, MaterialType.CONCRETE_PAVED, 0.66f, 0.63f, 0.56f, 0f, 6f)
        mb.addGroundQuad(0f, roadY + 0.004f, 420f, 510f, 13.5f, MaterialType.ASPHALT, 0.22f, 0.23f, 0.25f, 0f, 6f)
        //    c) East Highway Extension to Al-Waha East Settlement (X = 195..365, Z = 255)
        mb.addGroundQuad(280f, shoulderY, 255f, 175f, 16.0f, MaterialType.CONCRETE_PAVED, 0.56f, 0.52f, 0.44f, 0f, 5f)
        mb.addGroundQuad(280f, roadY + 0.003f, 255f, 172f, 12.0f, MaterialType.ASPHALT, 0.23f, 0.24f, 0.26f, 0f, 5f)
        //    d) North Ridge Highway Spur (X = 180, Z = -280..-120)
        mb.addGroundQuad(180f, shoulderY, -200f, 14.0f, 164f, MaterialType.CONCRETE_PAVED, 0.56f, 0.52f, 0.44f, 0f, 5f)
        mb.addGroundQuad(180f, roadY + 0.003f, -200f, 10.5f, 162f, MaterialType.ASPHALT, 0.23f, 0.24f, 0.26f, 0f, 5f)
        //    e) West Outer Highway Bypass (X = -212, Z = -148..255) outside West Annex perimeter!
        mb.addGroundQuad(-212f, shoulderY, 54f, 14.0f, 408f, MaterialType.CONCRETE_PAVED, 0.56f, 0.52f, 0.44f, 0f, 6f)
        mb.addGroundQuad(-212f, roadY + 0.003f, 54f, 10.5f, 405f, MaterialType.ASPHALT, 0.23f, 0.24f, 0.26f, 0f, 6f)

        return mb.buildAndUpload()
    }

    private fun buildTownChunk(town: TownDefinition, colliders: MutableList<AABB>): SectorRenderChunk {
        val mb = MeshBuilder("update13_${town.id}")
        val cx = town.cx
        val cz = town.cz

        // Paved central town plaza, raised stone sidewalks, and striped internal cross streets
        mb.addGroundQuad(cx, 0.032f, cz, town.radius * 1.56f, town.radius * 1.56f, MaterialType.CONCRETE_PAVED, 0.70f, 0.65f, 0.56f, 0f, 5f)
        // Raised pedestrian sidewalks flanking both avenues
        for (side in floatArrayOf(-6.8f, 6.8f)) {
            mb.addBox(cx, 0.04f, cz + side, town.radius * 1.65f, 0.16f, 2.8f, MaterialType.CONCRETE_PAVED, 0.76f, 0.73f, 0.66f, 0f, 4f)
            mb.addBox(cx + side, 0.04f, cz, 2.8f, 0.16f, town.radius * 1.65f, MaterialType.CONCRETE_PAVED, 0.76f, 0.73f, 0.66f, 0f, 4f)
        }
        // Main asphalt avenues + lane center dashes + pedestrian crosswalks
        mb.addGroundQuad(cx, 0.052f, cz, town.radius * 1.82f, 10.2f, MaterialType.ASPHALT, 0.24f, 0.25f, 0.27f, 0f, 5f)
        mb.addGroundQuad(cx, 0.054f, cz, 10.2f, town.radius * 1.82f, MaterialType.ASPHALT, 0.24f, 0.25f, 0.27f, 0f, 5f)
        for (step in -3..3) {
            if (step == 0) continue
            mb.addGroundQuad(cx + step * 11f, 0.068f, cz, 3.6f, 0.20f, MaterialType.MARKING_PAINT, 0.90f, 0.78f, 0.24f, 0f, 2f, LodTier.DETAIL)
            mb.addGroundQuad(cx, 0.070f, cz + step * 11f, 0.20f, 3.6f, MaterialType.MARKING_PAINT, 0.90f, 0.78f, 0.24f, 0f, 2f, LodTier.DETAIL)
        }
        // Town Square Central Fountain / Monument Island at (cx, cz) — low curb ring cleanly placed at plaza corner
        val plazaX = cx - 9.2f
        val plazaZ = cz - 9.2f
        mb.addBox(plazaX, 0.16f, plazaZ, 4.6f, 0.42f, 4.6f, MaterialType.CONCRETE, 0.78f, 0.74f, 0.66f, 0f, 2f, LodTier.DETAIL)
        mb.addGroundQuad(plazaX, 0.59f, plazaZ, 3.6f, 3.6f, MaterialType.GLASS, 0.22f, 0.54f, 0.66f, 0f, 1f, LodTier.DETAIL)
        mb.addCylinderY(plazaX, 0.45f, plazaZ, 0.45f, 0.26f, 1.4f, 8, MaterialType.CONCRETE, 0.84f, 0.80f, 0.72f, LodTier.DETAIL)

        // Dedicated Town Visitor Parking Lot with painted bays & curbs (SE plaza pocket)
        val parkX = cx + 28.5f
        val parkZ = cz + 31.5f
        mb.addGroundQuad(parkX, 0.056f, parkZ, 17f, 11f, MaterialType.ASPHALT, 0.23f, 0.24f, 0.26f, 0f, 4f)
        for (i in 0..4) {
            val sx = parkX - 6.8f + i * 3.4f
            mb.addGroundQuad(sx, 0.072f, parkZ, 0.14f, 5.2f, MaterialType.MARKING_PAINT, 0.92f, 0.92f, 0.90f, 0f, 2f, LodTier.DETAIL)
        }
        mb.addBox(parkX, 0.06f, parkZ + 5.6f, 17.4f, 0.22f, 0.36f, MaterialType.CONCRETE, 0.74f, 0.72f, 0.68f, 0f, 2f, LodTier.DETAIL)

        // Detailed Multi-Part Town Architecture: residences, shopfronts, cafes, workshops, civic offices
        // Format: [ox, oz, w, h, d, r, g, b, archetype (0=Residence, 1=Shopfront/Cafe, 2=Workshop/Service, 3=Civic/Apartments)]
        val blockOffsets = arrayOf(
            // Quadrant NW
            floatArrayOf(-19.5f, -18.5f, 11.5f, 6.8f, 9.8f, 0.85f, 0.79f, 0.68f, 1f),
            floatArrayOf(-33.5f, -16.0f, 10.0f, 4.6f, 8.4f, 0.80f, 0.73f, 0.62f, 0f),
            floatArrayOf(-18.5f, -33.0f, 11.0f, 8.2f, 8.8f, 0.79f, 0.77f, 0.71f, 3f),
            // Quadrant NE
            floatArrayOf(19.5f, -18.5f, 12.0f, 5.6f, 9.8f, 0.83f, 0.77f, 0.66f, 1f),
            floatArrayOf(33.5f, -16.5f, 9.6f, 4.8f, 8.6f, 0.76f, 0.71f, 0.61f, 2f),
            floatArrayOf(18.5f, -32.5f, 10.5f, 7.2f, 8.4f, 0.86f, 0.81f, 0.73f, 3f),
            // Quadrant SW
            floatArrayOf(-19.5f, 18.5f, 11.4f, 6.0f, 9.4f, 0.82f, 0.74f, 0.63f, 1f),
            floatArrayOf(-33.0f, 19.5f, 10.0f, 4.4f, 8.4f, 0.84f, 0.78f, 0.67f, 0f),
            // Quadrant SE
            floatArrayOf(19.5f, 18.5f, 12.4f, 6.6f, 9.8f, 0.79f, 0.75f, 0.67f, 2f),
            floatArrayOf(33.5f, 18.0f, 9.6f, 5.0f, 8.6f, 0.83f, 0.77f, 0.68f, 0f)
        )

        val awningPalette = arrayOf(
            floatArrayOf(0.68f, 0.28f, 0.20f),
            floatArrayOf(0.20f, 0.44f, 0.34f),
            floatArrayOf(0.22f, 0.36f, 0.56f),
            floatArrayOf(0.74f, 0.52f, 0.20f)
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
            val archetype = spec[8].toInt()
            val facesSouth = spec[1] < 0f
            val frontSign = if (facesSouth) 1f else -1f
            val frontZ = bz + frontSign * (d * 0.5f)

            // 1. Stone foundation plinth + main plastered masonry body
            mb.addBox(bx, 0.04f, bz, w + 0.34f, 0.42f, d + 0.34f, MaterialType.CONCRETE, r * 0.76f, g * 0.75f, b * 0.72f, 0f, 3f)
            mb.addBox(bx, 0.46f, bz, w, h - 0.42f, d, MaterialType.CMU_BLOCK, r, g, b, 0f, 4f)

            // 2. Vertical corner architectural pilasters & mid-floor cornice band
            for (sx in floatArrayOf(-w * 0.49f, w * 0.49f)) {
                for (sz in floatArrayOf(-d * 0.49f, d * 0.49f)) {
                    mb.addBox(bx + sx, 0.46f, bz + sz, 0.42f, h - 0.35f, 0.42f, MaterialType.CONCRETE, r * 0.88f, g * 0.87f, b * 0.84f, 0f, 2f, LodTier.DETAIL)
                }
            }
            if (h > 5.4f) {
                mb.addBox(bx, 3.35f, bz, w + 0.26f, 0.20f, d + 0.26f, MaterialType.CONCRETE, r * 0.84f, g * 0.82f, b * 0.78f, 0f, 3f, LodTier.DETAIL)
            }

            // 3. Rooftop crenellated parapet walls + HVAC/water tank/solar rooftop detail
            val roofY = h + 0.04f
            mb.addBox(bx, roofY, bz + d * 0.46f, w + 0.22f, 0.58f, 0.36f, MaterialType.CONCRETE, r * 0.84f, g * 0.83f, b * 0.80f, 0f, 3f)
            mb.addBox(bx, roofY, bz - d * 0.46f, w + 0.22f, 0.58f, 0.36f, MaterialType.CONCRETE, r * 0.84f, g * 0.83f, b * 0.80f, 0f, 3f)
            mb.addBox(bx - w * 0.46f, roofY, bz, 0.36f, 0.58f, d - 0.3f, MaterialType.CONCRETE, r * 0.84f, g * 0.83f, b * 0.80f, 0f, 3f)
            mb.addBox(bx + w * 0.46f, roofY, bz, 0.36f, 0.58f, d - 0.3f, MaterialType.CONCRETE, r * 0.84f, g * 0.83f, b * 0.80f, 0f, 3f)
            // Rooftop stair penthouse or water tank + AC condenser
            if (idx % 2 == 0) {
                mb.addCylinderY(bx + w * 0.22f, roofY + 0.05f, bz - d * 0.16f, 0.72f, 0.72f, 1.35f, 8, MaterialType.METAL_PAINTED, 0.84f, 0.86f, 0.88f, LodTier.DETAIL)
            } else {
                mb.addBox(bx - w * 0.18f, roofY + 0.04f, bz - d * 0.14f, 2.4f, 1.6f, 2.2f, MaterialType.CMU_BLOCK, r * 0.92f, g * 0.90f, b * 0.86f, 0f, 2f, LodTier.DETAIL)
            }
            mb.addBox(bx - w * 0.28f, roofY + 0.04f, bz + d * 0.20f, 0.95f, 0.72f, 0.65f, MaterialType.METAL_PAINTED, 0.68f, 0.70f, 0.72f, 0f, 1f, LodTier.DETAIL)

            // 4. Individual Framed Recessed Windows with Sills on Ground & Upper Floors (front + back)
            val winCols = if (w >= 11f) 3 else 2
            val floorsCount = if (h >= 6.4f) 2 else 1
            for (fl in 0 until floorsCount) {
                val wy = if (fl == 0) 1.55f else 4.35f
                for (c in 0 until winCols) {
                    if (fl == 0 && c == winCols / 2 && archetype != 2) continue // Reserve center bay for entry door
                    val wx = bx + ((c - (winCols - 1) * 0.5f) * (w / (winCols + 0.5f)))
                    // Front window frame + glass pane + projecting stone sill
                    mb.addBox(wx, wy, frontZ + frontSign * 0.04f, 1.42f, 1.32f, 0.12f, MaterialType.CONCRETE, 0.88f, 0.86f, 0.82f, 0f, 1f, LodTier.DETAIL)
                    mb.addBox(wx, wy + 0.08f, frontZ + frontSign * 0.08f, 1.18f, 1.12f, 0.06f, MaterialType.GLASS, 0.30f, 0.42f, 0.50f, 0f, 1f, LodTier.DETAIL)
                    mb.addBox(wx, wy - 0.08f, frontZ + frontSign * 0.12f, 1.58f, 0.12f, 0.24f, MaterialType.CONCRETE, 0.74f, 0.70f, 0.64f, 0f, 1f, LodTier.DETAIL)
                    // Back facade window
                    val backZ = bz - frontSign * (d * 0.5f)
                    mb.addBox(wx, wy + 0.06f, backZ - frontSign * 0.04f, 1.18f, 1.08f, 0.08f, MaterialType.GLASS, 0.28f, 0.38f, 0.46f, 0f, 1f, LodTier.DETAIL)
                }
            }

            // 5. Detailed Entry Door, Steps, and Archetype-Specific Streetfront Features
            if (archetype == 1) {
                // Market Shopfront / Neighborhood Cafe: broad display window, colorful canopy awning, warm fascia sign & cafe stools
                val aw = awningPalette[idx % awningPalette.size]
                mb.addBox(bx, 0.46f, frontZ + frontSign * 0.06f, 1.65f, 2.35f, 0.14f, MaterialType.WOOD_TRAINING, 0.36f, 0.24f, 0.16f, 0f, 1f, LodTier.DETAIL)
                mb.addBox(bx, 0.04f, frontZ + frontSign * 0.52f, 2.4f, 0.36f, 0.92f, MaterialType.CONCRETE, 0.72f, 0.70f, 0.66f, 0f, 1f, LodTier.DETAIL)
                mb.addBox(bx, 2.90f, frontZ + frontSign * 0.85f, w * 0.84f, 0.20f, 1.65f, MaterialType.METAL_PAINTED, aw[0], aw[1], aw[2], 0f, 2f, LodTier.DETAIL)
                mb.addBox(bx, 3.16f, frontZ + frontSign * 0.12f, w * 0.62f, 0.56f, 0.14f, MaterialType.METAL_PAINTED, 0.14f, 0.22f, 0.26f, 0f, 1f, LodTier.DETAIL)
                mb.addBox(bx, 2.84f, frontZ + frontSign * 0.65f, w * 0.52f, 0.06f, 0.14f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.86f, 0.60f, 0f, 1f, LodTier.DETAIL)
            } else if (archetype == 2) {
                // Local Workshop / Garage Service Building: corrugated roll-up bay shutter + tool sign + safety bollard
                mb.addBox(bx, 0.46f, frontZ + frontSign * 0.06f, 3.8f, 3.1f, 0.16f, MaterialType.METAL_CORRUGATED, 0.38f, 0.42f, 0.46f, 0f, 2f, LodTier.DETAIL)
                mb.addBox(bx, 3.68f, frontZ + frontSign * 0.14f, 4.4f, 0.48f, 0.14f, MaterialType.MARKING_PAINT, 0.86f, 0.62f, 0.18f, 0f, 1f, LodTier.DETAIL)
            } else {
                // Residence / Civic Apartments: recessed wooden front door, steps, shaded upper balcony railing
                mb.addBox(bx, 0.46f, frontZ + frontSign * 0.06f, 1.45f, 2.28f, 0.14f, MaterialType.WOOD_TRAINING, 0.38f, 0.26f, 0.16f, 0f, 1f, LodTier.DETAIL)
                mb.addBox(bx, 0.04f, frontZ + frontSign * 0.48f, 2.1f, 0.36f, 0.86f, MaterialType.CONCRETE, 0.72f, 0.70f, 0.65f, 0f, 1f, LodTier.DETAIL)
                mb.addBox(bx, 2.86f, frontZ + frontSign * 0.42f, 2.4f, 0.16f, 0.88f, MaterialType.CONCRETE, 0.76f, 0.74f, 0.70f, 0f, 1f, LodTier.DETAIL)
                if (h >= 6.4f) {
                    // Upper-floor cantilevered balcony slab & railing
                    mb.addBox(bx, 3.55f, frontZ + frontSign * 0.62f, 3.4f, 0.18f, 1.25f, MaterialType.CONCRETE, 0.80f, 0.78f, 0.74f, 0f, 1f, LodTier.DETAIL)
                    mb.addBox(bx, 3.73f, frontZ + frontSign * 1.18f, 3.4f, 0.86f, 0.12f, MaterialType.METAL_PAINTED, 0.28f, 0.30f, 0.32f, 0f, 1f, LodTier.DETAIL)
                }
            }

            colliders.add(AABB(bx - w * 0.52f, 0f, bz - d * 0.52f, bx + w * 0.52f, h + 0.6f, bz + d * 0.52f))
        }

        // Civic Landmark Mosque with Dome, Minaret, Arched Courtyard & Porch
        if (town.hasMosqueLandmark) {
            val lx = cx
            val lz = cz - 35f
            mb.addBox(lx, 0.04f, lz, 13.4f, 6.4f, 11.8f, MaterialType.CONCRETE, 0.90f, 0.87f, 0.80f, 0f, 4f)
            mb.addBox(lx, 0.04f, lz + 6.4f, 8.6f, 0.38f, 2.0f, MaterialType.CONCRETE, 0.80f, 0.77f, 0.70f, 0f, 2f)
            mb.addBox(lx, 0.42f, lz + 5.95f, 2.6f, 3.2f, 0.18f, MaterialType.WOOD_TRAINING, 0.40f, 0.28f, 0.16f, 0f, 2f, LodTier.DETAIL)
            mb.addDome(lx, 6.44f, lz, 4.4f, 3.8f, 4.4f, 6, 10, MaterialType.METAL_PAINTED, 0.78f, 0.68f, 0.40f, LodTier.BASE)
            mb.addCylinderY(lx + 7.0f, 0.04f, lz + 4.2f, 1.12f, 0.82f, 16.0f, 8, MaterialType.CONCRETE, 0.90f, 0.87f, 0.80f, LodTier.BASE)
            mb.addCylinderY(lx + 7.0f, 12.2f, lz + 4.2f, 1.38f, 1.38f, 0.65f, 8, MaterialType.CONCRETE, 0.84f, 0.78f, 0.64f, LodTier.DETAIL)
            mb.addDome(lx + 7.0f, 16.0f, lz + 4.2f, 0.85f, 1.35f, 0.85f, 5, 8, MaterialType.METAL_PAINTED, 0.78f, 0.68f, 0.40f, LodTier.DETAIL)
            colliders.add(AABB(lx - 6.9f, 0f, lz - 6.1f, lx + 8.3f, 16.5f, lz + 6.3f))
        }

        // Oasis Palm Trees around plaza corners & sidewalks (MaterialType.FOLIAGE gets Update 12 wind sway!)
        val palmSpots = arrayOf(-8.5f to -12.5f, 8.5f to -12.5f, -8.5f to 12.5f, 8.5f to 12.5f, -26f to -7.8f, 26f to -7.8f, -26f to 7.8f, 26f to 7.8f)
        for ((ox, oz) in palmSpots) {
            val px = cx + ox
            val pz = cz + oz
            mb.addBox(px, 0.16f, pz, 1.45f, 0.36f, 1.45f, MaterialType.CONCRETE, 0.72f, 0.68f, 0.60f, 0f, 1f, LodTier.DETAIL)
            mb.addCylinderY(px, 0.20f, pz, 0.28f, 0.18f, 5.5f, 6, MaterialType.WOOD_TRAINING, 0.42f, 0.31f, 0.20f, LodTier.DETAIL)
            for (frond in 0 until 6) {
                val ang = frond * 60f
                val rad = ang * (Math.PI / 180.0)
                val fx = px + cos(rad).toFloat() * 1.45f
                val fz = pz + sin(rad).toFloat() * 1.45f
                mb.addBox(fx, 5.45f, fz, 2.5f, 0.22f, 0.85f, MaterialType.FOLIAGE, 0.24f, 0.45f, 0.22f, ang, 2f, LodTier.DETAIL)
            }
        }

        // Sidewalk Street Furniture (wooden benches + shade pergolas + dual-sided warm streetlights)
        for (offset in floatArrayOf(-24f, -11f, 11f, 24f)) {
            val sx = cx + offset
            for (sideZ in floatArrayOf(-6.8f, 6.8f)) {
                val sz = cz + sideZ
                mb.addCylinderY(sx, 0.16f, sz, 0.12f, 0.08f, 5.8f, 6, MaterialType.METAL_PAINTED, 0.26f, 0.28f, 0.30f, LodTier.DETAIL)
                mb.addBox(sx, 5.90f, sz, 0.68f, 0.18f, 0.32f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.86f, 0.58f, 0f, 1f, LodTier.DETAIL)
            }
            if (abs(offset) < 16f) {
                // Public sidewalk bench
                mb.addBox(sx + 2.5f, 0.54f, cz + 7.2f, 2.0f, 0.10f, 0.52f, MaterialType.WOOD_TRAINING, 0.46f, 0.32f, 0.20f, 0f, 1f, LodTier.DETAIL)
                mb.addBox(sx + 2.5f, 0.82f, cz + 7.45f, 2.0f, 0.42f, 0.08f, MaterialType.WOOD_TRAINING, 0.46f, 0.32f, 0.20f, 0f, 1f, LodTier.DETAIL)
            }
        }

        return mb.buildAndUpload()
    }

    /**
     * Update 14 Part 3 §1: Builds the complete connected Al-Manara Outside City (Z: 340..568, X: -255..+255)
     * plus flanking Countryside & Natural Green Oases (5 distinct non-cube architectural districts):
     * A. Residential District (-245..-75)
     * B. Commercial District (-65..+65)
     * C. Industrial District (+80..+245)
     * D. Public & Civic District (Civic Hall & Central Green Park at Z: 495..568)
     * E. Countryside & Natural Green Areas (trees, bushes, oases strictly outside all roads/sidewalks).
     */
    private fun buildOutsideCityChunk(colliders: MutableList<AABB>): SectorRenderChunk {
        val mb = MeshBuilder("update14_al_manara_city_5_districts")

        // Raised concrete sidewalks & crosswalks flanking Al-Manara Grand Boulevard (Z = 420) & Main Ave (X = 0)
        for (sideZ in floatArrayOf(411.5f, 428.5f)) {
            mb.addBox(-132f, 0.04f, sideZ, 232f, 0.16f, 2.8f, MaterialType.CONCRETE_PAVED, 0.76f, 0.73f, 0.66f, 0f, 4f)
            mb.addBox(132f, 0.04f, sideZ, 232f, 0.16f, 2.8f, MaterialType.CONCRETE_PAVED, 0.76f, 0.73f, 0.66f, 0f, 4f)
        }
        for (sideX in floatArrayOf(-10.0f, 10.0f)) {
            mb.addBox(sideX, 0.04f, 376f, 2.8f, 0.16f, 62f, MaterialType.CONCRETE_PAVED, 0.76f, 0.73f, 0.66f, 0f, 4f)
            mb.addBox(sideX, 0.04f, 464f, 2.8f, 0.16f, 62f, MaterialType.CONCRETE_PAVED, 0.76f, 0.73f, 0.66f, 0f, 4f)
        }
        // Zebra crosswalks at Al-Manara Central Intersection (0, 420)
        for (i in -3..3) {
            mb.addGroundQuad(i * 1.9f, 0.075f, 410.5f, 0.85f, 2.6f, MaterialType.MARKING_PAINT, 0.92f, 0.92f, 0.90f, 0f, 1f, LodTier.DETAIL)
            mb.addGroundQuad(i * 1.9f, 0.075f, 429.5f, 0.85f, 2.6f, MaterialType.MARKING_PAINT, 0.92f, 0.92f, 0.90f, 0f, 1f, LodTier.DETAIL)
        }

        // ============================================================
        // A. RESIDENTIAL DISTRICT (X: -245..-75, Z: 350..495)
        // Multi-story apartments & courtyard houses with balconies, framed windows,
        // entrances, rooftop tanks/AC units, and green neighborhood lawns
        // ============================================================
        val resSpecs = listOf(
            floatArrayOf(-104f, 386f, 18f, 11.4f, 13f, 0.84f, 0.79f, 0.70f),
            floatArrayOf(-136f, 386f, 16f, 8.6f, 12f, 0.80f, 0.75f, 0.66f),
            floatArrayOf(-170f, 386f, 18f, 12.2f, 13f, 0.86f, 0.81f, 0.73f),
            floatArrayOf(-206f, 386f, 15f, 6.2f, 11f, 0.82f, 0.74f, 0.64f),
            floatArrayOf(-104f, 454f, 18f, 10.6f, 13f, 0.83f, 0.78f, 0.69f),
            floatArrayOf(-136f, 454f, 16f, 7.8f, 12f, 0.85f, 0.80f, 0.71f),
            floatArrayOf(-170f, 454f, 18f, 11.8f, 13f, 0.79f, 0.76f, 0.70f),
            floatArrayOf(-206f, 454f, 15f, 6.0f, 11f, 0.84f, 0.77f, 0.66f)
        )
        for ((idx, s) in resSpecs.withIndex()) {
            addDetailedCityBuilding(
                mb = mb, colliders = colliders,
                bx = s[0], bz = s[1], w = s[2], h = s[3], d = s[4],
                r = s[5], g = s[6], b = s[7],
                facesSouth = s[1] < 420f,
                style = 0, // Residential: balconies, framed windows, entry portico, roof tanks
                variant = idx
            )
        }
        // Residential Neighborhood Pocket Park & Parking (-152, 362)
        mb.addGroundQuad(-152f, 0.04f, 360f, 36f, 16f, MaterialType.FOLIAGE, 0.25f, 0.44f, 0.22f, 0f, 4f)
        for (tx in floatArrayOf(-164f, -152f, -140f)) {
            ArchitecturalModules.addTree(mb, tx, 360f, 1.05f, cypress = false)
        }

        // ============================================================
        // B. COMMERCIAL DISTRICT (X: -65..+65, Z: 345..485)
        // Shops, cafes, market plazas with colorful awnings, storefront glass, signs, parking
        // ============================================================
        val comSpecs = listOf(
            floatArrayOf(-32f, 386f, 18f, 7.6f, 13f, 0.86f, 0.81f, 0.71f),
            floatArrayOf(-56f, 386f, 15f, 6.4f, 12f, 0.82f, 0.77f, 0.68f),
            floatArrayOf(32f, 386f, 18f, 8.2f, 13f, 0.85f, 0.80f, 0.72f),
            floatArrayOf(56f, 386f, 15f, 6.8f, 12f, 0.80f, 0.76f, 0.68f),
            floatArrayOf(-32f, 454f, 18f, 7.4f, 13f, 0.84f, 0.79f, 0.69f),
            floatArrayOf(-56f, 454f, 15f, 6.6f, 12f, 0.82f, 0.76f, 0.66f),
            floatArrayOf(32f, 454f, 18f, 8.4f, 13f, 0.86f, 0.82f, 0.73f),
            floatArrayOf(56f, 454f, 15f, 7.0f, 12f, 0.81f, 0.77f, 0.70f)
        )
        for ((idx, s) in comSpecs.withIndex()) {
            addDetailedCityBuilding(
                mb = mb, colliders = colliders,
                bx = s[0], bz = s[1], w = s[2], h = s[3], d = s[4],
                r = s[5], g = s[6], b = s[7],
                facesSouth = s[1] < 420f,
                style = 1, // Commercial: awnings, display glass, illuminated shopfront signs
                variant = idx
            )
        }
        // Commercial District Parking Lot (44, 360)
        mb.addGroundQuad(44f, 0.052f, 360f, 28f, 14f, MaterialType.ASPHALT, 0.22f, 0.23f, 0.25f, 0f, 4f)
        for (i in 0..6) {
            mb.addGroundQuad(32f + i * 4f, 0.070f, 360f, 0.14f, 5.4f, MaterialType.MARKING_PAINT, 0.92f, 0.92f, 0.90f, 0f, 1f, LodTier.DETAIL)
        }

        // ============================================================
        // C. INDUSTRIAL DISTRICT (X: +80..+245, Z: 355..500)
        // Multi-bay warehouses, mechanical workshops, cylindrical silos, loading aprons & floodlights
        // ============================================================
        val indSpecs = listOf(
            floatArrayOf(112f, 384f, 24f, 8.4f, 15f, 0.72f, 0.73f, 0.74f),
            floatArrayOf(154f, 384f, 26f, 9.2f, 16f, 0.68f, 0.70f, 0.72f),
            floatArrayOf(202f, 384f, 22f, 7.8f, 15f, 0.74f, 0.72f, 0.68f),
            floatArrayOf(112f, 456f, 24f, 8.8f, 15f, 0.70f, 0.72f, 0.73f),
            floatArrayOf(154f, 456f, 26f, 8.2f, 16f, 0.72f, 0.70f, 0.67f),
            floatArrayOf(202f, 456f, 22f, 9.4f, 15f, 0.67f, 0.69f, 0.71f)
        )
        for ((idx, s) in indSpecs.withIndex()) {
            addDetailedCityBuilding(
                mb = mb, colliders = colliders,
                bx = s[0], bz = s[1], w = s[2], h = s[3], d = s[4],
                r = s[5], g = s[6], b = s[7],
                facesSouth = s[1] < 420f,
                style = 2, // Industrial: corrugated roofs, roll-up bays, loading dock plinth, safety stripes
                variant = idx
            )
        }
        // Twin Cylindrical Industrial Storage Silos at (232, 392) & (232, 448)
        for (sz in floatArrayOf(390f, 398f, 448f, 456f)) {
            mb.addCylinderY(232f, 0.04f, sz, 3.2f, 3.2f, 12.8f, 10, MaterialType.METAL_CORRUGATED, 0.76f, 0.78f, 0.80f, LodTier.BASE)
            mb.addDome(232f, 12.84f, sz, 3.2f, 1.4f, 3.2f, 5, 10, MaterialType.METAL_PAINTED, 0.62f, 0.65f, 0.68f, LodTier.DETAIL)
            colliders.add(AABB(228.6f, 0f, sz - 3.4f, 235.4f, 14.2f, sz + 3.4f))
        }

        // ============================================================
        // D. PUBLIC & CIVIC DISTRICT (X: -65..+65, Z: 495..568)
        // Grand Civic Hall with columned portico + Central Green Public Park with fountain, trees & benches
        // ============================================================
        // Al-Manara Public Park (West of Main Ave at -34, 526)
        mb.addGroundQuad(-34f, 0.04f, 526f, 44f, 38f, MaterialType.FOLIAGE, 0.24f, 0.45f, 0.22f, 0f, 6f)
        mb.addGroundQuad(-34f, 0.055f, 526f, 12f, 12f, MaterialType.CONCRETE_PAVED, 0.78f, 0.75f, 0.68f, 0f, 2f)
        mb.addBox(-34f, 0.06f, 526f, 5.4f, 0.48f, 5.4f, MaterialType.CONCRETE, 0.80f, 0.77f, 0.70f, 0f, 2f, LodTier.DETAIL)
        mb.addGroundQuad(-34f, 0.56f, 526f, 4.4f, 4.4f, MaterialType.GLASS, 0.16f, 0.54f, 0.72f, 0f, 1f, LodTier.DETAIL)
        mb.addCylinderY(-34f, 0.48f, 526f, 0.5f, 0.28f, 1.8f, 8, MaterialType.CONCRETE, 0.86f, 0.83f, 0.76f, LodTier.DETAIL)
        for ((tx, tz) in listOf(-50f to 512f, -18f to 512f, -50f to 540f, -18f to 540f, -34f to 510f, -34f to 542f)) {
            ArchitecturalModules.addTree(mb, tx, tz, 1.15f, cypress = false)
        }
        // Grand Civic Hall (East of Main Ave at +34, 526)
        addDetailedCityBuilding(
            mb = mb, colliders = colliders,
            bx = 34f, bz = 526f, w = 26f, h = 10.2f, d = 18f,
            r = 0.88f, g = 0.85f, b = 0.78f,
            facesSouth = false,
            style = 3, // Civic: grand portico columns, dome accent, flag plaza
            variant = 0
        )

        // ============================================================
        // E. COUNTRYSIDE & NATURAL GREEN AREAS (West & East Oases, strictly off-road!)
        // ============================================================
        val oasisCenters = listOf(-320f to 360f, -355f to 430f, 325f to 370f, 360f to 430f)
        for ((ox, oz) in oasisCenters) {
            mb.addGroundQuad(ox, 0.035f, oz, 42f, 34f, MaterialType.FOLIAGE, 0.26f, 0.44f, 0.22f, 0f, 5f)
            mb.addGroundQuad(ox, 0.055f, oz, 12f, 9f, MaterialType.GLASS, 0.14f, 0.48f, 0.62f, 0f, 2f)
            for ((dx, dz) in listOf(-14f to -10f, 14f to -10f, -14f to 10f, 14f to 10f, 0f to -13f, 0f to 13f)) {
                ArchitecturalModules.addTree(mb, ox + dx, oz + dz, 1.18f, cypress = (dx == 0f))
            }
        }

        // Boulevard Streetlights along Al-Manara Grand Boulevard (Z = 420)
        var lx = -220f
        while (lx <= 220f) {
            if (abs(lx) > 16f) {
                ArchitecturalModules.addStreetlight(mb, lx, 411.5f, 0f, height = 7.2f)
                ArchitecturalModules.addStreetlight(mb, lx, 428.5f, 180f, height = 7.2f)
            }
            lx += 36f
        }

        return mb.buildAndUpload()
    }

    /** Builds detailed multi-part non-cube city architecture (Residential, Commercial, Industrial, Civic). */
    private fun addDetailedCityBuilding(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        bx: Float,
        bz: Float,
        w: Float,
        h: Float,
        d: Float,
        r: Float,
        g: Float,
        b: Float,
        facesSouth: Boolean,
        style: Int,
        variant: Int
    ) {
        val frontSign = if (facesSouth) 1f else -1f
        val frontZ = bz + frontSign * (d * 0.5f)

        // Foundation plinth + main masonry body + parapet coping + corner pilasters
        mb.addBox(bx, 0.04f, bz, w + 0.4f, 0.46f, d + 0.4f, MaterialType.CONCRETE, r * 0.75f, g * 0.74f, b * 0.72f, 0f, 3f)
        mb.addBox(bx, 0.50f, bz, w, h - 0.46f, d, MaterialType.CMU_BLOCK, r, g, b, 0f, 4f)
        val roofY = h + 0.04f
        mb.addBox(bx, roofY, bz + d * 0.46f, w + 0.2f, 0.58f, 0.34f, MaterialType.CONCRETE, r * 0.84f, g * 0.82f, b * 0.78f, 0f, 3f)
        mb.addBox(bx, roofY, bz - d * 0.46f, w + 0.2f, 0.58f, 0.34f, MaterialType.CONCRETE, r * 0.84f, g * 0.82f, b * 0.78f, 0f, 3f)
        mb.addBox(bx - w * 0.46f, roofY, bz, 0.34f, 0.58f, d - 0.3f, MaterialType.CONCRETE, r * 0.84f, g * 0.82f, b * 0.78f, 0f, 3f)
        mb.addBox(bx + w * 0.46f, roofY, bz, 0.34f, 0.58f, d - 0.3f, MaterialType.CONCRETE, r * 0.84f, g * 0.82f, b * 0.78f, 0f, 3f)

        // Multi-floor framed windows & mid-floor architectural bands
        val floors = (h / 3.4f).toInt().coerceIn(1, 3)
        val cols = (w / 4.2f).toInt().coerceIn(2, 5)
        for (fl in 0 until floors) {
            val wy = 1.6f + fl * 3.1f
            if (fl > 0) {
                mb.addBox(bx, wy - 0.55f, bz, w + 0.24f, 0.18f, d + 0.24f, MaterialType.CONCRETE, r * 0.82f, g * 0.80f, b * 0.76f, 0f, 3f, LodTier.DETAIL)
            }
            for (c in 0 until cols) {
                if (fl == 0 && c == cols / 2) continue
                val wx = bx + (c - (cols - 1) * 0.5f) * (w / (cols + 0.6f))
                mb.addBox(wx, wy, frontZ + frontSign * 0.05f, 1.55f, 1.42f, 0.12f, MaterialType.CONCRETE, 0.88f, 0.86f, 0.82f, 0f, 1f, LodTier.DETAIL)
                mb.addBox(wx, wy + 0.08f, frontZ + frontSign * 0.09f, 1.28f, 1.18f, 0.06f, MaterialType.GLASS, 0.28f, 0.42f, 0.52f, 0f, 1f, LodTier.DETAIL)
            }
        }

        // Style-specific architectural identity
        when (style) {
            0 -> { // Residential: recessed wooden entry, cantilevered balconies, rooftop water tank
                mb.addBox(bx, 0.50f, frontZ + frontSign * 0.08f, 1.8f, 2.5f, 0.14f, MaterialType.WOOD_TRAINING, 0.38f, 0.26f, 0.16f, 0f, 1f, LodTier.DETAIL)
                mb.addBox(bx, 0.04f, frontZ + frontSign * 0.6f, 2.8f, 0.42f, 1.1f, MaterialType.CONCRETE, 0.74f, 0.71f, 0.66f, 0f, 1f, LodTier.DETAIL)
                if (floors >= 2) {
                    mb.addBox(bx, 3.85f, frontZ + frontSign * 0.65f, 4.2f, 0.18f, 1.3f, MaterialType.CONCRETE, 0.82f, 0.80f, 0.76f, 0f, 1f, LodTier.DETAIL)
                    mb.addBox(bx, 4.03f, frontZ + frontSign * 1.24f, 4.2f, 0.90f, 0.12f, MaterialType.METAL_PAINTED, 0.26f, 0.30f, 0.32f, 0f, 1f, LodTier.DETAIL)
                }
                mb.addCylinderY(bx + w * 0.22f, roofY + 0.04f, bz, 0.78f, 0.78f, 1.5f, 8, MaterialType.METAL_PAINTED, 0.84f, 0.86f, 0.88f, LodTier.DETAIL)
            }
            1 -> { // Commercial: colorful shop awnings, broad display glazing & illuminated shop sign
                val colors = arrayOf(floatArrayOf(0.68f, 0.24f, 0.18f), floatArrayOf(0.18f, 0.44f, 0.32f), floatArrayOf(0.20f, 0.36f, 0.58f), floatArrayOf(0.76f, 0.52f, 0.18f))
                val c = colors[variant % colors.size]
                mb.addBox(bx, 0.50f, frontZ + frontSign * 0.08f, w * 0.72f, 2.6f, 0.12f, MaterialType.GLASS, 0.22f, 0.38f, 0.46f, 0f, 1f, LodTier.DETAIL)
                mb.addBox(bx, 3.15f, frontZ + frontSign * 0.95f, w * 0.88f, 0.22f, 1.85f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2f, LodTier.DETAIL)
                mb.addBox(bx, 3.45f, frontZ + frontSign * 0.14f, w * 0.65f, 0.62f, 0.14f, MaterialType.METAL_PAINTED, 0.14f, 0.20f, 0.24f, 0f, 1f, LodTier.DETAIL)
                mb.addBox(bx, 3.08f, frontZ + frontSign * 0.75f, w * 0.56f, 0.06f, 0.14f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.88f, 0.62f, 0f, 1f, LodTier.DETAIL)
            }
            2 -> { // Industrial: twin roll-up bay doors, gable roof ridge & safety fascia
                mb.addBox(bx - w * 0.22f, 0.50f, frontZ + frontSign * 0.08f, 4.4f, 4.2f, 0.18f, MaterialType.METAL_CORRUGATED, 0.36f, 0.40f, 0.44f, 0f, 2f, LodTier.DETAIL)
                mb.addBox(bx + w * 0.22f, 0.50f, frontZ + frontSign * 0.08f, 4.4f, 4.2f, 0.18f, MaterialType.METAL_CORRUGATED, 0.36f, 0.40f, 0.44f, 0f, 2f, LodTier.DETAIL)
                mb.addBox(bx, 4.95f, frontZ + frontSign * 0.14f, w * 0.82f, 0.44f, 0.14f, MaterialType.MARKING_PAINT, 0.88f, 0.66f, 0.16f, 0f, 2f, LodTier.DETAIL)
                mb.addBox(bx, roofY + 0.4f, bz, w * 0.65f, 1.1f, d * 0.55f, MaterialType.METAL_CORRUGATED, 0.46f, 0.48f, 0.50f, 0f, 3f, LodTier.DETAIL)
            }
            else -> { // Civic Hall: grand portico columns, stone steps, central dome crown
                mb.addBox(bx, 0.04f, frontZ + frontSign * 1.4f, 12.0f, 0.46f, 2.8f, MaterialType.CONCRETE, 0.82f, 0.80f, 0.74f, 0f, 2f)
                for (px in floatArrayOf(-4.5f, -1.5f, 1.5f, 4.5f)) {
                    mb.addCylinderY(bx + px, 0.50f, frontZ + frontSign * 2.1f, 0.34f, 0.30f, 5.8f, 8, MaterialType.CONCRETE, 0.90f, 0.88f, 0.82f, LodTier.DETAIL)
                }
                mb.addBox(bx, 6.30f, frontZ + frontSign * 1.3f, 12.6f, 0.68f, 3.0f, MaterialType.CONCRETE, 0.86f, 0.84f, 0.78f, 0f, 2f)
                mb.addDome(bx, roofY + 0.1f, bz, 4.8f, 3.6f, 4.8f, 6, 10, MaterialType.METAL_PAINTED, 0.76f, 0.66f, 0.38f, LodTier.BASE)
            }
        }

        colliders.add(AABB(bx - w * 0.52f, 0f, bz - d * 0.52f, bx + w * 0.52f, h + 0.8f, bz + d * 0.52f))
    }
}
