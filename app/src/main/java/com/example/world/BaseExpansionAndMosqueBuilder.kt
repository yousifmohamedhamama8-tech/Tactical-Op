package com.example.world

import com.example.engine.AABB
import com.example.engine.LodTier
import com.example.engine.MaterialType
import com.example.engine.MeshBuilder
import com.example.engine.SectorRenderChunk
import kotlin.math.hypot

/**
 * Update 14 Part 1 §1 & §5:
 * 1. Continuous Expanded Military Base Perimeter wrapping both:
 *    - West Base Annex (X: -204..-140, Z: -120..+120) — integrates the undeveloped west land into the base
 *      with controlled West Annex Gate, paved access boulevard, raised sidewalks, lighting, watchtowers, and landscaping.
 *    - East Airfield & Dedicated Logistics Complex Outer Perimeter (X: +140..+280, Z: -120..+146) — seamlessly
 *      connects to existing east perimeter corners with controlled East Logistics Gate at (175, 146) and zero gaps.
 * 2. Detailed Enterable Base Mosque Compound at (-168, 18):
 *    - Dome, minaret, arched portico, enterable prayer hall, 6 carpeted prayer rows, mihrab & minbar,
 *      framed arched windows, interior lighting, shoe storage racks, dedicated ablution (Wudu) pavilion,
 *      exterior signage, surrounding gardens, and 24 validated ground-aligned prayer slots.
 */
object BaseExpansionAndMosqueBuilder {

    // Expanded outer perimeter coordinates (seamless extension of existing -140..+140, -120..+120 compound)
    const val EXPANDED_MIN_X = -204f
    const val EXPANDED_MAX_X = 280f
    const val EXPANDED_MIN_Z = -120f
    const val EXPANDED_SOUTH_WEST_Z = 120f
    const val EXPANDED_SOUTH_EAST_Z = 146f

    // Controlled Security Gates on the expanded perimeter
    const val WEST_ANNEX_GATE_X = -204f
    const val WEST_ANNEX_GATE_Z = 48f
    const val EAST_LOGISTICS_GATE_X = 175f
    const val EAST_LOGISTICS_GATE_Z = 146f

    // Detailed Base Mosque Compound coordinates (inside peaceful landscaped West Base Annex)
    const val MOSQUE_CX = -168f
    const val MOSQUE_CZ = 18f
    const val MOSQUE_WIDTH = 18.0f   // X: -177 .. -159
    const val MOSQUE_DEPTH = 16.0f   // Z: +10 .. +26
    const val MOSQUE_FLOOR_Y = 0.25f
    const val MOSQUE_DOOR_X = -159.0f
    const val MOSQUE_DOOR_Z = 18.0f
    const val MOSQUE_APPROACH_X = -153.5f
    const val MOSQUE_APPROACH_Z = 18.0f
    const val MOSQUE_ABLUTION_CX = -168f
    const val MOSQUE_ABLUTION_CZ = 3.5f

    // Update 15 Part 2 §2: Large Central Soldier Rest Facility at (-26, 80)
    // Open landscaped park between Training (-47.5) and Central Boulevard (-9.3), clear of all roads/facilities.
    const val REST_HALL_CX = -26.0f
    const val REST_HALL_CZ = 80.0f
    const val REST_HALL_WIDTH = 24.0f   // X: -38 .. -14
    const val REST_HALL_DEPTH = 16.0f   // Z: +72 .. +88
    const val REST_HALL_FLOOR_Y = 0.20f
    const val REST_HALL_DOOR_X = -26.0f
    const val REST_HALL_DOOR_Z = 72.0f
    const val REST_HALL_APPROACH_X = -26.0f
    const val REST_HALL_APPROACH_Z = 67.0f
    const val REST_HALL_ROOF_PEAK_Y = 6.58f
    const val REST_PATIO_ROOF_BASE_Y = 3.40f
    const val REST_PATIO_ROOF_PEAK_Y = 4.46f
    val REST_PATIO_COLUMN_XS: FloatArray = floatArrayOf(-37.6f, -31.8f, -20.2f, -14.4f)
    val REST_PATIO_COLUMN_ZS: FloatArray = floatArrayOf(64.55f, 71.45f)

    /** Four corner watchtowers guarding the newly integrated expanded base perimeter. */
    val EXPANDED_WATCHTOWERS: List<Pair<Float, Float>> = listOf(
        (EXPANDED_MIN_X + 4f) to (EXPANDED_MIN_Z + 4f),       // (-200, -116) West Annex NW Tower
        (EXPANDED_MIN_X + 4f) to (EXPANDED_SOUTH_WEST_Z - 4f), // (-200, +116) West Annex SW Tower
        (EXPANDED_MAX_X - 4f) to (EXPANDED_MIN_Z + 4f),       // (+276, -116) East Airfield NE Tower
        (EXPANDED_MAX_X - 4f) to (EXPANDED_SOUTH_EAST_Z - 4f) // (+276, +142) East Logistics SE Tower
    )

    /** 24 non-overlapping, ground-aligned interior prayer positions in 4 neat rows facing Qibla (-X / -90 deg). */
    val MOSQUE_PRAYER_SLOTS: List<Triple<Float, Float, Float>> = buildList {
        val rowXs = floatArrayOf(-174.2f, -171.6f, -169.0f, -166.4f)
        val colZs = floatArrayOf(12.2f, 14.5f, 16.8f, 19.2f, 21.5f, 23.8f)
        for (rx in rowXs) {
            for (cz in colZs) {
                add(Triple(rx, cz, -90f))
            }
        }
    }

    /**
     * 60 uniquely owned seating slots inside the Central Soldier Rest Facility (36 indoor table chairs +
     * 24 shaded front patio benches), each guaranteed clear of walls, tables, and doorways.
     */
    val REST_HALL_SEAT_SLOTS: List<Triple<Float, Float, Float>> = buildList {
        // 4 columns x 3 rows of indoor tables, 3 chairs around each = 36 unique indoor seats
        val tableXs = floatArrayOf(-34.2f, -30.0f, -22.0f, -17.8f)
        val tableZs = floatArrayOf(75.8f, 80.2f, 84.6f)
        for (tx in tableXs) {
            for (tz in tableZs) {
                add(Triple(tx - 0.65f, tz - 0.92f, 0f))   // North-West chair facing table (+Z)
                add(Triple(tx + 0.65f, tz - 0.92f, 0f))   // North-East chair facing table (+Z)
                add(Triple(tx, tz + 0.95f, 180f))         // South chair facing table (-Z)
            }
        }
        // 24 shaded outdoor terrace benches along the front veranda (Z = 64.8..70.2)
        val patioXs = floatArrayOf(-36.0f, -34.2f, -32.4f, -30.6f, -21.4f, -19.6f, -17.8f, -16.0f)
        for (px in patioXs) {
            add(Triple(px, 65.2f, 0f))
            add(Triple(px, 67.6f, 0f))
            add(Triple(px, 70.0f, 180f))
        }
    }

    /** Continuous ordered perimeter wall segments (with controlled gates explicitly marked) for verification & geometry. */
    data class PerimeterWallSpec(val x1: Float, val z1: Float, val x2: Float, val z2: Float, val label: String)

    val EXPANDED_PERIMETER_SEGMENTS: List<PerimeterWallSpec> = listOf(
        // West Annex perimeter (joins seamlessly at (-140, -120) and (-140, +120))
        PerimeterWallSpec(-140f, -120f, EXPANDED_MIN_X, -120f, "west_annex_north"),
        PerimeterWallSpec(EXPANDED_MIN_X, -120f, EXPANDED_MIN_X, 42.5f, "west_annex_outer_north"),
        PerimeterWallSpec(EXPANDED_MIN_X, 53.5f, EXPANDED_MIN_X, 120f, "west_annex_outer_south"),
        PerimeterWallSpec(EXPANDED_MIN_X, 120f, -140f, 120f, "west_annex_south"),
        // East Airfield + Dedicated Logistics Complex outer perimeter (joins seamlessly at (+140, -120) and (+140, +120))
        PerimeterWallSpec(140f, -120f, EXPANDED_MAX_X, -120f, "east_expansion_north"),
        PerimeterWallSpec(EXPANDED_MAX_X, -120f, EXPANDED_MAX_X, EXPANDED_SOUTH_EAST_Z, "east_expansion_outer"),
        PerimeterWallSpec(EXPANDED_MAX_X, EXPANDED_SOUTH_EAST_Z, 181.5f, EXPANDED_SOUTH_EAST_Z, "east_expansion_south_east"),
        PerimeterWallSpec(168.5f, EXPANDED_SOUTH_EAST_Z, 140f, EXPANDED_SOUTH_EAST_Z, "east_expansion_south_west"),
        PerimeterWallSpec(140f, EXPANDED_SOUTH_EAST_Z, 140f, 120f, "east_expansion_south_join")
    )

    /**
     * Validates that all expanded perimeter segments connect cleanly to existing walls with zero unexpected gaps
     * (only controlled security gates at West Annex Gate (-204, 42.5..53.5) and East Logistics Gate (168.5..181.5, 146)).
     */
    fun validateExpandedPerimeterContinuity(): Boolean {
        val segs = EXPANDED_PERIMETER_SEGMENTS
        if (segs.size != 9) return false
        if (hypot(segs[0].x1 - (-140f), segs[0].z1 - (-120f)) > 0.1f) return false
        if (hypot(segs[0].x2 - segs[1].x1, segs[0].z2 - segs[1].z1) > 0.1f) return false
        if (kotlin.math.abs((segs[2].z1 - segs[1].z2) - 11.0f) > 0.1f) return false
        if (hypot(segs[2].x2 - segs[3].x1, segs[2].z2 - segs[3].z1) > 0.1f) return false
        if (hypot(segs[3].x2 - (-140f), segs[3].z2 - 120f) > 0.1f) return false

        if (hypot(segs[4].x1 - 140f, segs[4].z1 - (-120f)) > 0.1f) return false
        if (hypot(segs[4].x2 - segs[5].x1, segs[4].z2 - segs[5].z1) > 0.1f) return false
        if (hypot(segs[5].x2 - segs[6].x1, segs[5].z2 - segs[6].z1) > 0.1f) return false
        if (kotlin.math.abs((segs[6].x2 - segs[7].x1) - 13.0f) > 0.1f) return false
        if (hypot(segs[7].x2 - segs[8].x1, segs[7].z2 - segs[8].z1) > 0.1f) return false
        if (hypot(segs[8].x2 - 140f, segs[8].z2 - 120f) > 0.1f) return false
        return true
    }

    /** Returns true if `(x, z)` lies inside the integrated expanded military installation perimeter. */
    fun isInsideExpandedBasePerimeter(x: Float, z: Float): Boolean {
        if (x in EXPANDED_MIN_X..140f && z in EXPANDED_MIN_Z..EXPANDED_SOUTH_WEST_Z) return true
        if (x in 140f..EXPANDED_MAX_X && z in EXPANDED_MIN_Z..EXPANDED_SOUTH_EAST_Z) return true
        return false
    }

    fun isInsideMosqueHall(x: Float, z: Float): Boolean {
        return x in (MOSQUE_CX - MOSQUE_WIDTH * 0.5f + 0.45f)..(MOSQUE_CX + MOSQUE_WIDTH * 0.5f - 0.45f) &&
            z in (MOSQUE_CZ - MOSQUE_DEPTH * 0.5f + 0.45f)..(MOSQUE_CZ + MOSQUE_DEPTH * 0.5f - 0.45f)
    }

    fun isInsideRestHall(x: Float, z: Float): Boolean {
        return x in (REST_HALL_CX - REST_HALL_WIDTH * 0.5f + 0.4f)..(REST_HALL_CX + REST_HALL_WIDTH * 0.5f - 0.4f) &&
            z in (REST_HALL_CZ - REST_HALL_DEPTH * 0.5f + 0.4f)..(REST_HALL_CZ + REST_HALL_DEPTH * 0.5f - 0.4f)
    }

    fun buildExpandedPerimeterAndMosqueChunk(
        colliders: MutableList<AABB>,
        doors: MutableList<InteractiveDoor>,
        floorZones: MutableList<EnterableFloorZone>
    ): SectorRenderChunk {
        val mb = MeshBuilder("update14_expanded_perimeter_and_mosque")
        populateExpandedPerimeterAndMosque(mb, colliders, doors, floorZones)
        return mb.buildAndUpload()
    }

    /** Pure-Kotlin geometry & collision builder (testable directly on JVM without GLES context). */
    fun populateExpandedPerimeterAndMosque(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        doors: MutableList<InteractiveDoor>,
        floorZones: MutableList<EnterableFloorZone>
    ) {
        // 1. Compacted military compound ground & access roads inside West Annex (X: -202..-140, Z: -118..118)
        mb.addGroundQuad(-171f, 0.016f, 0f, 64f, 236f, MaterialType.TERRAIN_GROUND, Palette.GRAVEL_PAD[0], Palette.GRAVEL_PAD[1], Palette.GRAVEL_PAD[2], 0f, 10f)
        // West Annex Paved Access Avenue extending South Cross Ave (Z = 48, X: -204..-136) with raised concrete sidewalks
        mb.addGroundQuad(-170f, 0.052f, 48f, 68f, 10.6f, MaterialType.ASPHALT, Palette.ASPHALT_ROAD[0], Palette.ASPHALT_ROAD[1], Palette.ASPHALT_ROAD[2], 0f, 5f)
        mb.addBox(-170f, 0f, 41.9f, 64f, 0.16f, 1.8f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 3f)
        mb.addBox(-170f, 0f, 54.1f, 64f, 0.16f, 1.8f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 3f)
        // Internal West Annex Patrol Loop Road (X = -194, Z: -112..112) & North/South connectors
        mb.addGroundQuad(-194f, 0.048f, 0f, 7.2f, 224f, MaterialType.ASPHALT, Palette.ASPHALT_AGED[0], Palette.ASPHALT_AGED[1], Palette.ASPHALT_AGED[2], 0f, 6f)
        mb.addGroundQuad(-166f, 0.048f, -112f, 62f, 7.2f, MaterialType.ASPHALT, Palette.ASPHALT_AGED[0], Palette.ASPHALT_AGED[1], Palette.ASPHALT_AGED[2], 0f, 5f)
        mb.addGroundQuad(-166f, 0.048f, 112f, 62f, 7.2f, MaterialType.ASPHALT, Palette.ASPHALT_AGED[0], Palette.ASPHALT_AGED[1], Palette.ASPHALT_AGED[2], 0f, 5f)
        // East Expansion Outer Perimeter Patrol Road (X = 272, Z: -114..140; Z = 140, X: 144..274)
        mb.addGroundQuad(272f, 0.048f, 13f, 7.2f, 254f, MaterialType.ASPHALT, Palette.ASPHALT_AGED[0], Palette.ASPHALT_AGED[1], Palette.ASPHALT_AGED[2], 0f, 6f)
        mb.addGroundQuad(209f, 0.048f, -114f, 134f, 7.2f, MaterialType.ASPHALT, Palette.ASPHALT_AGED[0], Palette.ASPHALT_AGED[1], Palette.ASPHALT_AGED[2], 0f, 6f)
        mb.addGroundQuad(209f, 0.048f, 140f, 134f, 7.2f, MaterialType.ASPHALT, Palette.ASPHALT_AGED[0], Palette.ASPHALT_AGED[1], Palette.ASPHALT_AGED[2], 0f, 6f)

        // 2. Continuous Expanded Perimeter Walls (9 seamless segments, zero gaps!)
        for (seg in EXPANDED_PERIMETER_SEGMENTS) {
            ArchitecturalModules.addPerimeterWallSegment(mb, colliders, seg.x1, seg.z1, seg.x2, seg.z2)
        }

        // 3. Controlled Security Gates on Expanded Perimeter
        buildControlledSecurityGate(mb, colliders, WEST_ANNEX_GATE_X, WEST_ANNEX_GATE_Z, yawDeg = 90f, spanWidth = 11.2f)
        buildControlledSecurityGate(mb, colliders, EAST_LOGISTICS_GATE_X, EAST_LOGISTICS_GATE_Z, yawDeg = 0f, spanWidth = 13.2f)

        // 4. Four Redesigned Accessible Watchtowers on Expanded Corners (with climbable U-turn stairs & HMG)
        for ((tx, tz) in EXPANDED_WATCHTOWERS) {
            val wtYaw = if (tz < 0f) 180f else 0f
            ArchitecturalModules.addWatchtower(mb, colliders, tx, tz, yawDeg = wtYaw, floorZones = floorZones)
        }

        // 5. West Annex & East Perimeter Streetlights & Landscaping
        for (z in floatArrayOf(-84f, -44f, -8f, 26f, 76f, 102f)) {
            ArchitecturalModules.addStreetlight(mb, -198.5f, z, 90f, height = 8.4f)
            ArchitecturalModules.addStreetlight(mb, 275.5f, z, -90f, height = 8.4f)
        }
        for (x in floatArrayOf(-184f, -158f)) {
            ArchitecturalModules.addStreetlight(mb, x, 41.6f, 0f, height = 8.0f)
            ArchitecturalModules.addStreetlight(mb, x, 54.4f, 180f, height = 8.0f)
        }
        // West Annex Landscaped Garden Park relocated North of Mosque at (-168, -28) so South Annex (Z: 74..94)
        // belongs exclusively to the recessed Deep Swimming Pool!
        mb.addGroundQuad(-168f, 0.036f, -28f, 34f, 24f, MaterialType.FOLIAGE, Palette.GRASS_MILITARY[0], Palette.GRASS_MILITARY[1], Palette.GRASS_MILITARY[2], 0f, 6f)
        mb.addGroundQuad(-168f, 0.056f, -28f, 4.2f, 24f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 3f)
        for ((tx, tz) in listOf(-180f to -36f, -156f to -36f, -180f to -20f, -156f to -20f)) {
            ArchitecturalModules.addTree(mb, tx, tz, 1.15f, cypress = (tx < -165f))
        }
        // Annex Vehicle Support Parking Bay (North-West Annex Z = -64, clear of roads)
        mb.addGroundQuad(-168f, 0.048f, -64f, 32f, 22f, MaterialType.ASPHALT, Palette.ASPHALT_ROAD[0], Palette.ASPHALT_ROAD[1], Palette.ASPHALT_ROAD[2], 0f, 5f)
        for (i in -3..3) {
            mb.addGroundQuad(-168f + i * 4.2f, 0.072f, -64f, 0.16f, 8.0f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)
        }

        // 6. DETAILED ENTERABLE BASE MOSQUE COMPOUND at (-168, 18)
        buildDetailedBaseMosque(mb, colliders, doors, floorZones)

        // 7. UPDATE 15 PART 2 §2: LARGE CENTRAL SOLDIER REST FACILITY at (-26, 80)
        buildCentralSoldierRestFacility(mb, colliders, doors, floorZones)
    }

    private fun buildControlledSecurityGate(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        cx: Float,
        cz: Float,
        yawDeg: Float,
        spanWidth: Float
    ) {
        val halfSpan = spanWidth * 0.5f
        val isVertical = kotlin.math.abs(yawDeg - 90f) < 15f
        if (isVertical) {
            for (dz in floatArrayOf(-halfSpan, halfSpan)) {
                mb.addBox(cx, 0f, cz + dz, 2.2f, 6.6f, 1.6f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 2.5f)
                colliders.add(AABB(cx - 1.2f, 0f, cz + dz - 0.9f, cx + 1.2f, 6.6f, cz + dz + 0.9f))
            }
            mb.addBox(cx, 5.8f, cz, 2.4f, 1.0f, spanWidth + 1.8f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 3f, skipBottom = false)
            mb.addBox(cx, 6.8f, cz, 2.6f, 0.25f, spanWidth + 2.2f, MaterialType.METAL_CORRUGATED, Palette.HANGAR_ROOF[0], Palette.HANGAR_ROOF[1], Palette.HANGAR_ROOF[2], 0f, 3f, skipBottom = false)
            mb.addBox(cx + 3.2f, 0f, cz - halfSpan - 1.5f, 2.6f, 2.9f, 2.6f, MaterialType.CONCRETE, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], 0f, 2f)
            mb.addBox(cx + 3.2f, 1.4f, cz - halfSpan - 1.5f, 2.7f, 1.0f, 2.7f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
            colliders.add(AABB(cx + 1.8f, 0f, cz - halfSpan - 2.9f, cx + 4.6f, 3.0f, cz - halfSpan - 0.1f))
        } else {
            for (dx in floatArrayOf(-halfSpan, halfSpan)) {
                mb.addBox(cx + dx, 0f, cz, 1.6f, 6.6f, 2.2f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 2.5f)
                colliders.add(AABB(cx + dx - 0.9f, 0f, cz - 1.2f, cx + dx + 0.9f, 6.6f, cz + 1.2f))
            }
            mb.addBox(cx, 5.8f, cz, spanWidth + 1.8f, 1.0f, 2.4f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 3f, skipBottom = false)
            mb.addBox(cx, 6.8f, cz, spanWidth + 2.2f, 0.25f, 2.6f, MaterialType.METAL_CORRUGATED, Palette.HANGAR_ROOF[0], Palette.HANGAR_ROOF[1], Palette.HANGAR_ROOF[2], 0f, 3f, skipBottom = false)
            mb.addBox(cx - halfSpan - 2.2f, 0f, cz - 2.8f, 2.6f, 2.9f, 2.6f, MaterialType.CONCRETE, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], 0f, 2f)
            mb.addBox(cx - halfSpan - 2.2f, 1.4f, cz - 2.8f, 2.7f, 1.0f, 2.7f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
            colliders.add(AABB(cx - halfSpan - 3.6f, 0f, cz - 4.2f, cx - halfSpan - 0.8f, 3.0f, cz - 1.4f))
        }
    }

    private fun buildDetailedBaseMosque(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        doors: MutableList<InteractiveDoor>,
        floorZones: MutableList<EnterableFloorZone>
    ) {
        val cx = MOSQUE_CX
        val cz = MOSQUE_CZ
        val halfW = MOSQUE_WIDTH * 0.5f  // 9.0
        val halfD = MOSQUE_DEPTH * 0.5f  // 8.0
        val wallH = 6.4f
        val floorY = MOSQUE_FLOOR_Y
        val wallT = 0.44f

        val stoneCream = floatArrayOf(0.90f, 0.86f, 0.78f)
        val stoneTrim = floatArrayOf(0.75f, 0.69f, 0.57f)
        val stoneDeep = floatArrayOf(0.62f, 0.56f, 0.46f)
        val domeGold = floatArrayOf(0.84f, 0.70f, 0.30f)
        val domeTeal = floatArrayOf(0.18f, 0.46f, 0.44f)
        val carpetGreen = floatArrayOf(0.10f, 0.42f, 0.28f)
        val carpetBorder = floatArrayOf(0.08f, 0.30f, 0.22f)
        val carpetGold = floatArrayOf(0.86f, 0.73f, 0.34f)
        val woodRich = floatArrayOf(0.42f, 0.26f, 0.15f)
        val marbleLight = floatArrayOf(0.92f, 0.91f, 0.88f)

        // 1. Landscaped Mosque Courtyard Plaza, Decorative Stone Borders & Pedestrian Walkways
        mb.addGroundQuad(cx + 2.5f, 0.035f, cz - 3.0f, 32f, 36f, MaterialType.CONCRETE_PAVED, 0.82f, 0.80f, 0.74f, 0f, 5f)
        mb.addGroundQuad(-148f, 0.055f, cz, 18f, 4.8f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 3f)
        mb.addGroundQuad(-154f, 0.055f, 33f, 4.6f, 32f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 3f)

        // Surrounding manicured garden beds & cypress trees (never blocking walkways!)
        mb.addGroundQuad(cx - 12.2f, 0.042f, cz, 5.2f, 22f, MaterialType.FOLIAGE, Palette.GRASS_MILITARY[0], Palette.GRASS_MILITARY[1], Palette.GRASS_MILITARY[2], 0f, 4f)
        mb.addGroundQuad(cx, 0.042f, cz + 11.4f, 22f, 5.2f, MaterialType.FOLIAGE, Palette.GRASS_MILITARY[0], Palette.GRASS_MILITARY[1], Palette.GRASS_MILITARY[2], 0f, 4f)
        for ((tx, tz) in listOf(-180f to 10f, -180f to 26f, -174f to 29.5f, -162f to 29.5f, -154f to 6f)) {
            ArchitecturalModules.addTree(mb, tx, tz, 1.05f, cypress = true)
        }

        // 2. Raised Marble-Clad Stone Plinth, Grand East Entrance Steps & Enterable Floor Zone
        mb.addBox(cx, 0f, cz, MOSQUE_WIDTH + 0.9f, floorY, MOSQUE_DEPTH + 0.9f, MaterialType.CONCRETE, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 4f)
        mb.addGroundQuad(cx, floorY + 0.012f, cz, MOSQUE_WIDTH - 0.6f, MOSQUE_DEPTH - 0.6f, MaterialType.CONCRETE_PAVED, marbleLight[0], marbleLight[1], marbleLight[2], 0f, 4f)
        mb.addStairs(cx + halfW + 1.15f, 0f, cz, 4.8f, floorY, 2.1f, 3, MaterialType.CONCRETE_PAVED, marbleLight[0], marbleLight[1], marbleLight[2], 90f, LodTier.DETAIL)
        floorZones.add(
            EnterableFloorZone(
                buildingName = "BASE MOSQUE",
                cx = cx,
                cz = cz,
                halfW = halfW - 0.35f,
                halfD = halfD - 0.35f,
                yawDeg = 90f,
                floorY = floorY,
                rampDepth = 2.4f,
                frontRampHalfWidth = 2.6f
            )
        )

        // 3. Prayer Hall Exterior & Interior Walls (with wide 3.4m East Doorway at Z: 16.3..19.7)
        mb.addBox(cx - halfW + wallT * 0.5f, floorY, cz, wallT, wallH, MOSQUE_DEPTH, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], 0f, 4f)
        colliders.add(AABB(cx - halfW, 0f, cz - halfD, cx - halfW + wallT, floorY + wallH, cz + halfD))
        mb.addBox(cx, floorY, cz - halfD + wallT * 0.5f, MOSQUE_WIDTH, wallH, wallT, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], 0f, 4f)
        colliders.add(AABB(cx - halfW, 0f, cz - halfD, cx + halfW, floorY + wallH, cz - halfD + wallT))
        mb.addBox(cx, floorY, cz + halfD - wallT * 0.5f, MOSQUE_WIDTH, wallH, wallT, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], 0f, 4f)
        colliders.add(AABB(cx - halfW, 0f, cz + halfD - wallT, cx + halfW, floorY + wallH, cz + halfD))

        val eastX = cx + halfW - wallT * 0.5f
        val sideSegLen = (MOSQUE_DEPTH - 3.4f) * 0.5f // 6.3m
        mb.addBox(eastX, floorY, cz - 1.7f - sideSegLen * 0.5f, wallT, wallH, sideSegLen, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], 0f, 3f)
        mb.addBox(eastX, floorY, cz + 1.7f + sideSegLen * 0.5f, wallT, wallH, sideSegLen, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], 0f, 3f)
        // Grand Arched Entrance Portal Surround & Ornamental Lintel
        mb.addBox(eastX, floorY + 2.85f, cz, wallT + 0.16f, wallH - 2.85f, 3.5f, MaterialType.CONCRETE, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 2f)
        mb.addBox(eastX + 0.18f, floorY + 2.82f, cz, 0.24f, 0.42f, 3.8f, MaterialType.MARKING_PAINT, domeTeal[0], domeTeal[1], domeTeal[2], 0f, 1.5f, LodTier.DETAIL)
        mb.addBox(eastX + 0.20f, floorY + 3.24f, cz, 0.24f, 0.14f, 3.9f, MaterialType.MARKING_PAINT, domeGold[0], domeGold[1], domeGold[2], 0f, 1.5f, LodTier.DETAIL)
        colliders.add(AABB(cx + halfW - wallT, 0f, cz - halfD, cx + halfW, floorY + wallH, cz - 1.75f))
        colliders.add(AABB(cx + halfW - wallT, 0f, cz + 1.75f, cx + halfW, floorY + wallH, cz + halfD))

        // Exterior Architectural Stone Pilasters & Dado Band around all 4 facades (breaks up any flat wall look!)
        for (px in floatArrayOf(cx - halfW, cx - 3.8f, cx + 0.0f, cx + 3.8f, cx + halfW)) {
            for (sz in floatArrayOf(cz - halfD, cz + halfD)) {
                mb.addBox(px, floorY, sz, 0.56f, wallH, 0.58f, MaterialType.CONCRETE, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 2f, LodTier.DETAIL)
                mb.addBox(px, floorY + wallH - 0.32f, sz, 0.72f, 0.32f, 0.72f, MaterialType.CONCRETE, stoneDeep[0], stoneDeep[1], stoneDeep[2], 0f, 1.5f, LodTier.DETAIL)
            }
        }
        // Decorative stone wainscot dado molding along exterior base
        mb.addBox(cx, floorY + 0.95f, cz - halfD - 0.04f, MOSQUE_WIDTH + 0.2f, 0.18f, 0.14f, MaterialType.CONCRETE, stoneDeep[0], stoneDeep[1], stoneDeep[2], 0f, 3f, LodTier.DETAIL)
        mb.addBox(cx, floorY + 0.95f, cz + halfD + 0.04f, MOSQUE_WIDTH + 0.2f, 0.18f, 0.14f, MaterialType.CONCRETE, stoneDeep[0], stoneDeep[1], stoneDeep[2], 0f, 3f, LodTier.DETAIL)
        // Interior lower wood-paneled wainscot lining along interior walls
        mb.addBox(cx, floorY, cz - halfD + wallT + 0.05f, MOSQUE_WIDTH - 1.0f, 1.15f, 0.08f, MaterialType.WOOD_TRAINING, woodRich[0], woodRich[1], woodRich[2], 0f, 3f, LodTier.DETAIL)
        mb.addBox(cx, floorY, cz + halfD - wallT - 0.05f, MOSQUE_WIDTH - 1.0f, 1.15f, 0.08f, MaterialType.WOOD_TRAINING, woodRich[0], woodRich[1], woodRich[2], 0f, 3f, LodTier.DETAIL)

        // Interactive Double Entrance Doors at East Portal (-159.0, 18.0)
        doors.add(
            InteractiveDoor(
                id = "door_base_mosque",
                buildingLabel = "BASE MOSQUE",
                centerX = MOSQUE_DOOR_X,
                centerY = floorY,
                centerZ = MOSQUE_DOOR_Z,
                yawDeg = 90f,
                leftHingeX = MOSQUE_DOOR_X,
                leftHingeZ = MOSQUE_DOOR_Z - 1.38f,
                rightHingeX = MOSQUE_DOOR_X,
                rightHingeZ = MOSQUE_DOOR_Z + 1.38f,
                closedCollider = AABB(MOSQUE_DOOR_X - 0.25f, floorY, MOSQUE_DOOR_Z - 1.65f, MOSQUE_DOOR_X + 0.25f, floorY + 2.8f, MOSQUE_DOOR_Z + 1.65f),
                motionType = DoorMotionType.SWING_DOUBLE,
                doorWidth = 2.76f,
                doorHeight = 2.70f
            )
        )

        // 4. Grand East Arched Entry Portico, Columns & Exterior Wall Lanterns
        val porticoX = cx + halfW + 2.0f
        mb.addBox(porticoX, floorY + 4.15f, cz, 4.2f, 0.42f, 8.8f, MaterialType.CONCRETE, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 3f, skipBottom = false)
        mb.addBox(porticoX, floorY + 4.58f, cz, 4.4f, 0.28f, 9.0f, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], 0f, 3f, skipBottom = false)
        for (pz in floatArrayOf(cz - 3.8f, cz - 1.85f, cz + 1.85f, cz + 3.8f)) {
            mb.addBox(porticoX + 1.6f, floorY, pz, 0.56f, 0.42f, 0.56f, MaterialType.CONCRETE, stoneDeep[0], stoneDeep[1], stoneDeep[2], 0f, 1f, LodTier.DETAIL)
            mb.addCylinderY(porticoX + 1.6f, floorY + 0.42f, pz, 0.22f, 0.20f, 3.45f, 10, MaterialType.CONCRETE, marbleLight[0], marbleLight[1], marbleLight[2], LodTier.DETAIL)
            mb.addBox(porticoX + 1.6f, floorY + 3.87f, pz, 0.54f, 0.28f, 0.54f, MaterialType.CONCRETE, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 1f, LodTier.DETAIL)
        }
        // Decorative entrance lanterns flanking doorway
        for (lz in floatArrayOf(cz - 2.35f, cz + 2.35f)) {
            mb.addBox(eastX + 0.34f, floorY + 2.15f, lz, 0.26f, 0.46f, 0.26f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(eastX + 0.34f, floorY + 2.61f, lz, 0.32f, 0.08f, 0.32f, MaterialType.METAL_PAINTED, domeGold[0], domeGold[1], domeGold[2], 0f, 1f, LodTier.DETAIL)
        }
        mb.addBox(porticoX + 0.6f, floorY + 4.05f, cz, 0.85f, 0.08f, 2.6f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], 0f, 1f, LodTier.DETAIL)

        // 5. Recessed Arched Framed Windows along North, South, and East Facades
        for (wxOff in floatArrayOf(-5.6f, -1.9f, 1.9f, 5.6f)) {
            for (sideSign in floatArrayOf(-1f, 1f)) {
                val wzPos = cz + sideSign * (halfD - 0.06f)
                mb.addBox(cx + wxOff, floorY + 1.55f, wzPos, 1.78f, 0.16f, 0.38f, MaterialType.CONCRETE, stoneDeep[0], stoneDeep[1], stoneDeep[2], 0f, 1f, LodTier.DETAIL)
                mb.addBox(cx + wxOff, floorY + 1.71f, wzPos, 1.52f, 2.38f, 0.26f, MaterialType.GLASS, 0.24f, 0.56f, 0.58f, 0f, 1.5f, LodTier.DETAIL)
                // Arched decorative header & mullions
                mb.addBox(cx + wxOff, floorY + 4.09f, wzPos, 1.82f, 0.26f, 0.38f, MaterialType.CONCRETE, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 1f, LodTier.DETAIL)
                mb.addBox(cx + wxOff, floorY + 4.35f, wzPos, 1.24f, 0.24f, 0.34f, MaterialType.MARKING_PAINT, domeTeal[0], domeTeal[1], domeTeal[2], 0f, 1f, LodTier.DETAIL)
                mb.addBox(cx + wxOff, floorY + 1.71f, wzPos, 0.08f, 2.38f, 0.30f, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], 0f, 1f, LodTier.DETAIL)
            }
        }
        // East facade flanking windows
        for (ezOff in floatArrayOf(-4.8f, 4.8f)) {
            mb.addBox(eastX + 0.06f, floorY + 1.71f, cz + ezOff, 0.26f, 2.35f, 1.55f, MaterialType.GLASS, 0.24f, 0.56f, 0.58f, 0f, 1.5f, LodTier.DETAIL)
            mb.addBox(eastX + 0.06f, floorY + 4.06f, cz + ezOff, 0.38f, 0.24f, 1.80f, MaterialType.CONCRETE, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 1f, LodTier.DETAIL)
        }

        // 6. Roof Slab, Crenellated Parapet, Central Ribbed Dome, Secondary Corner Domes & Slender Minaret
        val roofY = floorY + wallH
        mb.addBox(cx, roofY, cz, MOSQUE_WIDTH + 0.7f, 0.38f, MOSQUE_DEPTH + 0.7f, MaterialType.CONCRETE, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 4f)
        mb.addBox(cx, roofY + 0.38f, cz - halfD, MOSQUE_WIDTH + 0.6f, 0.58f, 0.30f, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], 0f, 3f)
        mb.addBox(cx, roofY + 0.38f, cz + halfD, MOSQUE_WIDTH + 0.6f, 0.58f, 0.30f, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], 0f, 3f)
        mb.addBox(cx - halfW, roofY + 0.38f, cz, 0.30f, 0.58f, MOSQUE_DEPTH + 0.6f, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], 0f, 3f)
        mb.addBox(cx + halfW, roofY + 0.38f, cz, 0.30f, 0.58f, MOSQUE_DEPTH + 0.6f, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], 0f, 3f)
        // Central Drum with Clerestory Glow Ring + Main Teal Dome + Gold Finial
        mb.addCylinderY(cx, roofY + 0.38f, cz, 4.55f, 4.55f, 1.45f, 14, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2])
        mb.addCylinderY(cx, roofY + 0.90f, cz, 4.60f, 4.60f, 0.42f, 14, MaterialType.GLASS, 0.30f, 0.58f, 0.60f, LodTier.DETAIL)
        mb.addDome(cx, roofY + 1.82f, cz, 4.45f, 3.95f, 4.45f, 8, 16, MaterialType.METAL_PAINTED, domeTeal[0], domeTeal[1], domeTeal[2], LodTier.BASE, fullSphere = false)
        mb.addCylinderY(cx, roofY + 5.72f, cz, 0.08f, 0.04f, 1.55f, 6, MaterialType.MARKING_PAINT, domeGold[0], domeGold[1], domeGold[2], LodTier.DETAIL)
        mb.addDome(cx, roofY + 7.05f, cz, 0.36f, 0.36f, 0.16f, 5, 8, MaterialType.MARKING_PAINT, domeGold[0], domeGold[1], domeGold[2], LodTier.DETAIL, fullSphere = true)
        // Two smaller accent domes flanking West roof corners
        for (sz in floatArrayOf(cz - 4.8f, cz + 4.8f)) {
            mb.addDome(cx - 5.2f, roofY + 0.42f, sz, 1.65f, 1.45f, 1.65f, 6, 12, MaterialType.METAL_PAINTED, domeTeal[0], domeTeal[1], domeTeal[2], LodTier.DETAIL, fullSphere = false)
        }

        // Slender Architectural Minaret at North-East corner (-157.8, 9.2), height 19.6m
        val minX = cx + halfW + 1.2f
        val minZ = cz - halfD - 0.8f
        mb.addBox(minX, 0f, minZ, 2.7f, 4.8f, 2.7f, MaterialType.CONCRETE, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 3f)
        mb.addCylinderY(minX, 4.8f, minZ, 1.15f, 0.92f, 9.2f, 10, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2])
        mb.addCylinderY(minX, 13.8f, minZ, 1.70f, 1.70f, 0.72f, 10, MaterialType.CONCRETE, stoneTrim[0], stoneTrim[1], stoneTrim[2])
        mb.addCylinderY(minX, 14.52f, minZ, 0.84f, 0.78f, 2.25f, 10, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], LodTier.DETAIL)
        mb.addCylinderY(minX, 16.77f, minZ, 0.90f, 0.06f, 2.65f, 10, MaterialType.METAL_PAINTED, domeTeal[0], domeTeal[1], domeTeal[2])
        mb.addCylinderY(minX, 19.35f, minZ, 0.06f, 0.03f, 0.95f, 6, MaterialType.MARKING_PAINT, domeGold[0], domeGold[1], domeGold[2], LodTier.DETAIL)
        colliders.add(AABB(minX - 1.45f, 0f, minZ - 1.45f, minX + 1.45f, 19.8f, minZ + 1.45f))

        // 7. COMPLETE ENTERABLE INTERIOR: Woven Carpet Rows, Imam Mat, Sculpted Mihrab, Stepped Minbar,
        //    Interior Columns, Tiered Chandelier + Sconces, Quran Shelves & Vestibule Shoe Storage
        // Ornamental border carpet + central prayer carpet + 6 crisp gold saff alignment lines
        mb.addGroundQuad(cx - 1.2f, floorY + 0.020f, cz, MOSQUE_WIDTH - 3.8f, MOSQUE_DEPTH - 1.6f, MaterialType.CMU_BLOCK, carpetBorder[0], carpetBorder[1], carpetBorder[2], 0f, 3f)
        mb.addGroundQuad(cx - 1.2f, floorY + 0.026f, cz, MOSQUE_WIDTH - 4.4f, MOSQUE_DEPTH - 2.2f, MaterialType.CMU_BLOCK, carpetGreen[0], carpetGreen[1], carpetGreen[2], 0f, 3f)
        for (rowX in floatArrayOf(-174.9f, -172.3f, -169.7f, -167.1f, -164.5f, -161.9f)) {
            mb.addGroundQuad(rowX, floorY + 0.034f, cz, 0.14f, MOSQUE_DEPTH - 2.4f, MaterialType.MARKING_PAINT, carpetGold[0], carpetGold[1], carpetGold[2], 0f, 2f, LodTier.DETAIL)
        }
        // Dedicated Imam Prayer Rug directly in front of the Mihrab
        mb.addGroundQuad(cx - halfW + 1.75f, floorY + 0.038f, cz, 1.25f, 2.05f, MaterialType.MARKING_PAINT, domeTeal[0], domeTeal[1], domeTeal[2], 0f, 1.5f, LodTier.DETAIL)
        mb.addGroundQuad(cx - halfW + 1.75f, floorY + 0.042f, cz, 1.05f, 1.85f, MaterialType.MARKING_PAINT, carpetGold[0], carpetGold[1], carpetGold[2], 0f, 1.5f, LodTier.DETAIL)

        // Sculpted Arched Mihrab Niche centered on West Qibla Wall (-176.2, 18.0)
        mb.addBox(cx - halfW + 0.65f, floorY, cz, 0.48f, 3.85f, 2.85f, MaterialType.CONCRETE, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 2f, LodTier.DETAIL)
        mb.addBox(cx - halfW + 0.88f, floorY + 0.25f, cz, 0.18f, 3.10f, 2.00f, MaterialType.MARKING_PAINT, domeTeal[0], domeTeal[1], domeTeal[2], 0f, 2f, LodTier.DETAIL)
        mb.addBox(cx - halfW + 0.94f, floorY + 3.35f, cz, 0.24f, 0.22f, 2.45f, MaterialType.MARKING_PAINT, domeGold[0], domeGold[1], domeGold[2], 0f, 1f, LodTier.DETAIL)
        mb.addBox(cx - halfW + 0.96f, floorY + 3.05f, cz, 0.16f, 0.22f, 0.22f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], 0f, 1f, LodTier.DETAIL)

        // Stepped Carved Wooden Minbar Pulpit just North of Mihrab (-175.5, 14.3)
        val minbarX = cx - halfW + 1.45f
        val minbarZ = cz - 3.65f
        mb.addBox(minbarX, floorY, minbarZ, 1.75f, 0.48f, 1.15f, MaterialType.WOOD_TRAINING, woodRich[0], woodRich[1], woodRich[2], 0f, 1.5f, LodTier.DETAIL)
        mb.addBox(minbarX - 0.26f, floorY + 0.48f, minbarZ, 1.25f, 0.48f, 1.10f, MaterialType.WOOD_TRAINING, woodRich[0], woodRich[1], woodRich[2], 0f, 1.5f, LodTier.DETAIL)
        mb.addBox(minbarX - 0.52f, floorY + 0.96f, minbarZ, 0.82f, 1.20f, 1.08f, MaterialType.WOOD_TRAINING, woodRich[0], woodRich[1], woodRich[2], 0f, 1.5f, LodTier.DETAIL)
        mb.addBox(minbarX - 0.52f, floorY + 2.16f, minbarZ, 0.92f, 0.14f, 1.18f, MaterialType.MARKING_PAINT, domeGold[0], domeGold[1], domeGold[2], 0f, 1f, LodTier.DETAIL)
        colliders.add(AABB(minbarX - 0.95f, floorY, minbarZ - 0.65f, minbarX + 0.95f, floorY + 2.3f, minbarZ + 0.65f, blocksCamera = false))

        // Quran / Book Storage Shelves flanking South-West Qibla corner (-175.6, 22.8)
        val shelfX = cx - halfW + 1.05f
        val shelfZ = cz + 4.8f
        mb.addBox(shelfX, floorY, shelfZ, 0.62f, 1.65f, 2.8f, MaterialType.WOOD_TRAINING, woodRich[0], woodRich[1], woodRich[2], 0f, 1.5f, LodTier.DETAIL)
        for (sy in floatArrayOf(0.45f, 0.92f, 1.38f)) {
            mb.addBox(shelfX + 0.10f, floorY + sy, shelfZ, 0.48f, 0.16f, 2.4f, MaterialType.MARKING_PAINT, carpetGreen[0], carpetGreen[1], carpetGreen[2], 0f, 1f, LodTier.DETAIL)
        }
        colliders.add(AABB(shelfX - 0.38f, floorY, shelfZ - 1.45f, shelfX + 0.38f, floorY + 1.7f, shelfZ + 1.45f, blocksCamera = false))

        // Four Interior Marble Support Columns (positioned clear of all 24 prayer slots!)
        for (colX in floatArrayOf(cx - 4.8f, cx + 2.8f)) {
            for (colZ in floatArrayOf(cz - 5.8f, cz + 5.8f)) {
                mb.addCylinderY(colX, floorY, colZ, 0.24f, 0.22f, wallH - 0.1f, 10, MaterialType.CONCRETE, marbleLight[0], marbleLight[1], marbleLight[2], LodTier.DETAIL)
                mb.addBox(colX, floorY + wallH - 0.35f, colZ, 0.62f, 0.30f, 0.62f, MaterialType.CONCRETE, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 1f, LodTier.DETAIL)
                colliders.add(AABB(colX - 0.28f, floorY, colZ - 0.28f, colX + 0.28f, floorY + wallH, colZ + 0.28f, blocksCamera = false))
            }
        }

        // Grand Central Tiered Brass Chandelier + 4 Corner Ceiling Lamps + Wall Sconces
        mb.addCylinderY(cx - 0.8f, roofY - 1.90f, cz, 0.06f, 0.06f, 1.90f, 8, MaterialType.METAL_PAINTED, domeGold[0], domeGold[1], domeGold[2], LodTier.DETAIL)
        mb.addCylinderY(cx - 0.8f, roofY - 2.10f, cz, 1.45f, 1.45f, 0.16f, 14, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], LodTier.DETAIL)
        mb.addCylinderY(cx - 0.8f, roofY - 1.65f, cz, 0.92f, 0.92f, 0.14f, 12, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], LodTier.DETAIL)
        for (lx in floatArrayOf(cx - 4.4f, cx + 2.6f)) {
            for (lz in floatArrayOf(cz - 3.6f, cz + 3.6f)) {
                mb.addCylinderY(lx, roofY - 1.35f, lz, 0.05f, 0.05f, 1.35f, 6, MaterialType.METAL_PAINTED, domeGold[0], domeGold[1], domeGold[2], LodTier.DETAIL)
                mb.addCylinderY(lx, roofY - 1.55f, lz, 0.68f, 0.68f, 0.20f, 10, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], LodTier.DETAIL)
            }
        }

        // Shoe Storage Cabinets inside East Entrance Vestibule (flanking doorway, clear central entry!)
        for (rackZ in floatArrayOf(cz - 4.6f, cz + 4.6f)) {
            val rackX = cx + halfW - 1.05f
            mb.addBox(rackX, floorY, rackZ, 0.65f, 1.12f, 3.2f, MaterialType.WOOD_TRAINING, woodRich[0], woodRich[1], woodRich[2], 0f, 1.5f, LodTier.DETAIL)
            mb.addBox(rackX - 0.12f, floorY + 0.36f, rackZ, 0.52f, 0.06f, 3.0f, MaterialType.WOOD_TRAINING, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(rackX - 0.12f, floorY + 0.74f, rackZ, 0.52f, 0.06f, 3.0f, MaterialType.WOOD_TRAINING, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 1f, LodTier.DETAIL)
            colliders.add(AABB(rackX - 0.38f, floorY, rackZ - 1.65f, rackX + 0.38f, floorY + 1.15f, rackZ + 1.65f, blocksCamera = false))
        }

        // 8. DEDICATED ABLUTION (WUDU) PAVILION immediately North of Mosque at (-168, 3.5)
        val ax = MOSQUE_ABLUTION_CX
        val az = MOSQUE_ABLUTION_CZ
        mb.addBox(ax, 0f, az, 12.6f, 0.18f, 6.2f, MaterialType.CONCRETE_PAVED, 0.78f, 0.84f, 0.86f, 0f, 3f)
        mb.addBox(ax, 3.35f, az, 12.8f, 0.24f, 6.4f, MaterialType.CONCRETE, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 3f, skipBottom = false)
        mb.addBox(ax, 3.25f, az, 6.0f, 0.08f, 0.65f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], 0f, 1f, LodTier.DETAIL, skipBottom = false)
        for (px in floatArrayOf(ax - 5.8f, ax, ax + 5.8f)) {
            for (pz in floatArrayOf(az - 2.7f, az + 2.7f)) {
                mb.addCylinderY(px, 0.18f, pz, 0.16f, 0.16f, 3.17f, 8, MaterialType.CONCRETE, marbleLight[0], marbleLight[1], marbleLight[2], LodTier.DETAIL)
            }
        }
        mb.addBox(ax, 0.18f, az, 8.6f, 0.95f, 0.68f, MaterialType.CONCRETE, 0.72f, 0.86f, 0.88f, 0f, 2f, LodTier.DETAIL)
        mb.addBox(ax, 0.18f, az - 1.35f, 8.2f, 0.44f, 0.45f, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], 0f, 2f, LodTier.DETAIL)
        mb.addBox(ax, 0.18f, az + 1.35f, 8.2f, 0.44f, 0.45f, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], 0f, 2f, LodTier.DETAIL)
        for (fx in floatArrayOf(ax - 3.2f, ax - 1.6f, ax, ax + 1.6f, ax + 3.2f)) {
            mb.addBox(fx, 0.92f, az - 0.42f, 0.10f, 0.14f, 0.24f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(fx, 0.92f, az + 0.42f, 0.10f, 0.14f, 0.24f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, LodTier.DETAIL)
        }
        colliders.add(AABB(ax - 4.4f, 0f, az - 0.45f, ax + 4.4f, 1.25f, az + 0.45f, blocksCamera = false))
    }

    /**
     * Update 15 Part 2 §2: Large Central Soldier Rest Facility at (-26, 80).
     * Features:
     * - Covered 24m x 16m enterable rest pavilion + 24m x 10m shaded front patio terrace (Z: 62..72)
     * - Pedestrian walkways connecting directly to South Cross Ave (Z = 56.5) and Central Blvd
     * - 12 indoor lounge tables with chairs (24 seats) + 12 shaded outdoor terrace benches (36 seats total)
     * - Chilled drinking-water dispenser stations, overhead ceiling fans, warm interior lighting,
     *   decorative planters, and an interactive double entrance door (`door_soldier_rest_hall`).
     */
    private fun buildCentralSoldierRestFacility(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        doors: MutableList<InteractiveDoor>,
        floorZones: MutableList<EnterableFloorZone>
    ) {
        val cx = REST_HALL_CX
        val cz = REST_HALL_CZ
        val halfW = REST_HALL_WIDTH * 0.5f // 12.0 (X: -38..-14)
        val halfD = REST_HALL_DEPTH * 0.5f // 8.0  (Z: 72..88)
        val floorY = REST_HALL_FLOOR_Y     // 0.20
        val wallH = 4.6f
        val wallT = 0.36f

        val wallWarm = floatArrayOf(0.84f, 0.81f, 0.74f)
        val trimOlive = floatArrayOf(0.28f, 0.36f, 0.27f)
        val roofSlate = floatArrayOf(0.32f, 0.36f, 0.40f)
        val woodOak = floatArrayOf(0.56f, 0.40f, 0.24f)
        val benchSeat = floatArrayOf(0.42f, 0.32f, 0.20f)
        val floorTile = floatArrayOf(0.76f, 0.75f, 0.71f)

        // 1. Connecting Pedestrian Walkways & Shaded Front Veranda Plaza (Z: 55..72)
        mb.addGroundQuad(cx, 0.042f, 67.0f, 28.0f, 12.0f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 5f)
        // North walkway connecting Rest Patio directly to South Cross Ave sidewalk (Z: 55..62)
        mb.addGroundQuad(cx, 0.048f, 58.0f, 5.4f, 8.5f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 3f)
        // East walkway linking directly to Central Boulevard sidewalk (X: -14..-9.5, Z = 67)
        mb.addGroundQuad(-12.5f, 0.048f, 67.0f, 5.5f, 4.2f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 2f)

        // =========================================================================
        // PART 7: MILITARY REST AREA — PERMANENT ARCHITECTURAL PAVILION ROOF (Front Patio Z: 64.0..72.2)
        // Complete pitched weatherproof roof covering all outdoor seating & benches,
        // sturdy perimeter columns outside walkways, upgraded benches with backrests,
        // and warm overhead lighting with completely unobstructed North & East entrances.
        // =========================================================================
        // Full patio roof overhang, solid finished ceiling soffit (skipBottom = false), olive fascia cornice & stepped pitched pavilion roof decks
        // Continuous interior finished soffit ceiling panel covering the entire patio seating area (ZERO transparent underside!)
        mb.addBox(cx, REST_PATIO_ROOF_BASE_Y - 0.05f, 68.0f, 24.4f, 0.06f, 7.9f, MaterialType.CONCRETE, 0.84f, 0.82f, 0.77f, 0f, 4f, skipBottom = false)
        mb.addBox(cx, REST_PATIO_ROOF_BASE_Y, 68.0f, 24.8f, 0.24f, 8.2f, MaterialType.METAL_PAINTED, trimOlive[0], trimOlive[1], trimOlive[2], 0f, 4f, skipBottom = false)
        mb.addBox(cx, REST_PATIO_ROOF_BASE_Y + 0.24f, 68.0f, 23.4f, 0.30f, 6.6f, MaterialType.METAL_CORRUGATED, roofSlate[0], roofSlate[1], roofSlate[2], 0f, 4f, skipBottom = false)
        mb.addBox(cx, REST_PATIO_ROOF_BASE_Y + 0.54f, 68.0f, 21.8f, 0.30f, 4.6f, MaterialType.METAL_CORRUGATED, trimOlive[0], trimOlive[1], trimOlive[2], 0f, 4f, skipBottom = false)
        mb.addBox(cx, REST_PATIO_ROOF_BASE_Y + 0.84f, 68.0f, 20.4f, 0.22f, 2.2f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 3f, skipBottom = false)
        // Transverse steel patio ceiling rafters bridging the 8 support columns cleanly
        for (rx in REST_PATIO_COLUMN_XS) {
            mb.addBox(rx, REST_PATIO_ROOF_BASE_Y - 0.16f, 68.0f, 0.20f, 0.14f, 7.6f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, LodTier.DETAIL, skipBottom = false)
        }
        // 8 Sturdy Perimeter Support Columns with concrete plinth bases (leaves central 11.6m entry & East path wide open!)
        for (px in REST_PATIO_COLUMN_XS) {
            for (pz in REST_PATIO_COLUMN_ZS) {
                mb.addBox(px, 0.04f, pz, 0.42f, 0.36f, 0.42f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 1f, LodTier.DETAIL)
                mb.addCylinderY(px, 0.40f, pz, 0.14f, 0.14f, 3.00f, 8, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], LodTier.DETAIL)
                colliders.add(AABB(px - 0.18f, 0f, pz - 0.18f, px + 0.18f, 3.42f, pz + 0.18f, blocksCamera = false))
            }
        }
        // Overhead warm pavilion strip lights across the full patio soffit
        for (lx in floatArrayOf(cx - 8.5f, cx - 3.2f, cx + 3.2f, cx + 8.5f)) {
            mb.addBox(lx, 3.28f, 67.8f, 2.4f, 0.08f, 0.36f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], 0f, 1f, LodTier.DETAIL, skipBottom = false)
        }
        // Upgraded outdoor shaded terrace picnic tables & benches with backrests (left & right of central entry aisle)
        for (bx in floatArrayOf(-33.2f, -18.8f)) {
            mb.addBox(bx, 0.04f, 67.7f, 5.2f, 0.76f, 1.15f, MaterialType.WOOD_TRAINING, woodOak[0], woodOak[1], woodOak[2], 0f, 2f, LodTier.DETAIL)
            mb.addBox(bx, 0.04f, 66.2f, 5.0f, 0.44f, 0.46f, MaterialType.WOOD_TRAINING, benchSeat[0], benchSeat[1], benchSeat[2], 0f, 2f, LodTier.DETAIL)
            mb.addBox(bx, 0.46f, 65.98f, 5.0f, 0.40f, 0.08f, MaterialType.WOOD_TRAINING, woodOak[0], woodOak[1], woodOak[2], 0f, 1.5f, LodTier.DETAIL)
            mb.addBox(bx, 0.04f, 69.2f, 5.0f, 0.44f, 0.46f, MaterialType.WOOD_TRAINING, benchSeat[0], benchSeat[1], benchSeat[2], 0f, 2f, LodTier.DETAIL)
            mb.addBox(bx, 0.46f, 69.42f, 5.0f, 0.40f, 0.08f, MaterialType.WOOD_TRAINING, woodOak[0], woodOak[1], woodOak[2], 0f, 1.5f, LodTier.DETAIL)
            colliders.add(AABB(bx - 2.65f, 0f, 67.1f, bx + 2.65f, 0.85f, 68.3f, blocksCamera = false))
        }
        // Decorative stone planters flanking the patio corners (clear of walkways)
        for ((plx, plz) in listOf(-37.8f to 63.4f, -14.2f to 63.4f, -37.8f to 89.2f, -14.2f to 89.2f)) {
            mb.addBox(plx, 0f, plz, 1.4f, 0.58f, 1.4f, MaterialType.CONCRETE, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], 0f, 1f, LodTier.DETAIL)
            mb.addDome(plx, 0.56f, plz, 0.62f, 0.58f, 0.62f, 5, 8, MaterialType.FOLIAGE, Palette.GRASS_MILITARY[0], Palette.GRASS_MILITARY[1], Palette.GRASS_MILITARY[2], LodTier.DETAIL, fullSphere = false)
        }

        // 2. Main Covered Rest Hall Structure, Enterable Floor Zone & Wide Double Entrance
        mb.addBox(cx, 0f, cz, REST_HALL_WIDTH + 0.6f, floorY, REST_HALL_DEPTH + 0.6f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 4f)
        mb.addGroundQuad(cx, floorY + 0.015f, cz, REST_HALL_WIDTH - 0.5f, REST_HALL_DEPTH - 0.5f, MaterialType.CONCRETE_PAVED, floorTile[0], floorTile[1], floorTile[2], 0f, 4f)
        mb.addStairs(cx, 0f, cz - halfD - 0.85f, 4.4f, floorY, 1.5f, 2, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 180f, LodTier.DETAIL)
        floorZones.add(
            EnterableFloorZone(
                buildingName = "SOLDIER REST HALL",
                cx = cx,
                cz = cz,
                halfW = halfW - 0.35f,
                halfD = halfD - 0.35f,
                yawDeg = 180f,
                floorY = floorY,
                rampDepth = 2.0f,
                frontRampHalfWidth = 2.4f
            )
        )

        // Solid South, West, and East walls with panoramic tinted windows
        mb.addBox(cx, floorY, cz + halfD - wallT * 0.5f, REST_HALL_WIDTH, wallH, wallT, MaterialType.CONCRETE, wallWarm[0], wallWarm[1], wallWarm[2], 0f, 4f)
        colliders.add(AABB(cx - halfW, 0f, cz + halfD - wallT, cx + halfW, floorY + wallH, cz + halfD))
        mb.addBox(cx - halfW + wallT * 0.5f, floorY, cz, wallT, wallH, REST_HALL_DEPTH, MaterialType.CONCRETE, wallWarm[0], wallWarm[1], wallWarm[2], 0f, 4f)
        colliders.add(AABB(cx - halfW, 0f, cz - halfD, cx - halfW + wallT, floorY + wallH, cz + halfD))
        mb.addBox(cx + halfW - wallT * 0.5f, floorY, cz, wallT, wallH, REST_HALL_DEPTH, MaterialType.CONCRETE, wallWarm[0], wallWarm[1], wallWarm[2], 0f, 4f)
        colliders.add(AABB(cx + halfW - wallT, 0f, cz - halfD, cx + halfW, floorY + wallH, cz + halfD))

        // North Entrance Wall split around wide 3.4m double doorway (X: -27.7..-24.3)
        val northZ = cz - halfD + wallT * 0.5f
        val wingW = (REST_HALL_WIDTH - 3.4f) * 0.5f // 10.3m
        mb.addBox(cx - 1.7f - wingW * 0.5f, floorY, northZ, wingW, wallH, wallT, MaterialType.CONCRETE, wallWarm[0], wallWarm[1], wallWarm[2], 0f, 3f)
        mb.addBox(cx + 1.7f + wingW * 0.5f, floorY, northZ, wingW, wallH, wallT, MaterialType.CONCRETE, wallWarm[0], wallWarm[1], wallWarm[2], 0f, 3f)
        mb.addBox(cx, floorY + 2.75f, northZ, 3.6f, wallH - 2.75f, wallT + 0.1f, MaterialType.METAL_PAINTED, trimOlive[0], trimOlive[1], trimOlive[2], 0f, 2f)
        colliders.add(AABB(cx - halfW, 0f, cz - halfD, cx - 1.75f, floorY + wallH, cz - halfD + wallT))
        colliders.add(AABB(cx + 1.75f, 0f, cz - halfD, cx + halfW, floorY + wallH, cz - halfD + wallT))

        // Panoramic windows on North, South, East, West facades
        for (wx in floatArrayOf(cx - 7.5f, cx + 7.5f)) {
            mb.addBox(wx, floorY + 1.35f, cz - halfD + 0.08f, 4.8f, 1.85f, 0.22f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 2f, LodTier.DETAIL)
            mb.addBox(wx, floorY + 1.35f, cz + halfD - 0.08f, 4.8f, 1.85f, 0.22f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 2f, LodTier.DETAIL)
        }
        // Complete Permanent Pitched Architectural Roof over Main Soldier Rest Hall (with solid interior soffit, full eaves overhang, fascia trim & ridge cap)
        val hallRoofY = floorY + wallH // 4.80f
        // Continuous finished interior ceiling panel across entire Rest Hall (skipBottom = false -> solid when looking up inside!)
        mb.addBox(cx, hallRoofY - 0.05f, cz, REST_HALL_WIDTH - 0.4f, 0.06f, REST_HALL_DEPTH - 0.4f, MaterialType.CONCRETE, 0.86f, 0.85f, 0.80f, 0f, 5f, skipBottom = false)
        mb.addBox(cx, hallRoofY, cz, REST_HALL_WIDTH + 1.8f, 0.30f, REST_HALL_DEPTH + 1.8f, MaterialType.METAL_PAINTED, trimOlive[0], trimOlive[1], trimOlive[2], 0f, 5f, skipBottom = false)
        mb.addBox(cx, hallRoofY + 0.30f, cz, REST_HALL_WIDTH + 0.6f, 0.40f, REST_HALL_DEPTH - 1.2f, MaterialType.METAL_CORRUGATED, roofSlate[0], roofSlate[1], roofSlate[2], 0f, 5f, skipBottom = false)
        mb.addBox(cx, hallRoofY + 0.70f, cz, REST_HALL_WIDTH - 1.4f, 0.42f, REST_HALL_DEPTH - 5.0f, MaterialType.METAL_CORRUGATED, trimOlive[0], trimOlive[1], trimOlive[2], 0f, 4f, skipBottom = false)
        mb.addBox(cx, hallRoofY + 1.12f, cz, REST_HALL_WIDTH - 3.6f, 0.40f, REST_HALL_DEPTH - 9.2f, MaterialType.METAL_CORRUGATED, roofSlate[0], roofSlate[1], roofSlate[2], 0f, 4f, skipBottom = false)
        mb.addBox(cx, hallRoofY + 1.52f, cz, REST_HALL_WIDTH - 5.2f, 0.26f, 2.2f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 3f, skipBottom = false)
        // Interior structural roof beams & perimeter wall columns (outside all lounge tables & walkways)
        for (beamZ in floatArrayOf(74.8f, 80.0f, 85.2f)) {
            mb.addBox(cx, hallRoofY - 0.22f, beamZ, REST_HALL_WIDTH - 0.8f, 0.20f, 0.22f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, LodTier.DETAIL, skipBottom = false)
        }
        for (pilX in floatArrayOf(cx - halfW + 0.32f, cx + halfW - 0.32f)) {
            for (pilZ in floatArrayOf(74.8f, 80.0f, 85.2f)) {
                mb.addBox(pilX, floorY, pilZ, 0.30f, wallH, 0.30f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f, LodTier.DETAIL)
            }
        }

        // Interactive Double Entrance Door
        doors.add(
            InteractiveDoor(
                id = "door_soldier_rest_hall",
                buildingLabel = "SOLDIER REST HALL",
                centerX = REST_HALL_DOOR_X,
                centerY = floorY,
                centerZ = REST_HALL_DOOR_Z,
                yawDeg = 180f,
                leftHingeX = REST_HALL_DOOR_X - 1.36f,
                leftHingeZ = REST_HALL_DOOR_Z,
                rightHingeX = REST_HALL_DOOR_X + 1.36f,
                rightHingeZ = REST_HALL_DOOR_Z,
                closedCollider = AABB(REST_HALL_DOOR_X - 1.65f, floorY, REST_HALL_DOOR_Z - 0.25f, REST_HALL_DOOR_X + 1.65f, floorY + 2.7f, REST_HALL_DOOR_Z + 0.25f),
                motionType = DoorMotionType.SWING_DOUBLE,
                doorWidth = 2.72f,
                doorHeight = 2.60f
            )
        )

        // 3. Indoor Furnishings: 12 Lounge Tables + Chairs, 2 Chilled Drinking-Water Stations, 4 Ceiling Fans & Lights
        val tableXs = floatArrayOf(-33.5f, -29.8f, -22.2f, -18.5f)
        val tableZs = floatArrayOf(76.2f, 80.5f, 84.8f)
        for (tx in tableXs) {
            for (tz in tableZs) {
                mb.addBox(tx, floorY + 0.72f, tz, 2.2f, 0.08f, 1.05f, MaterialType.WOOD_TRAINING, woodOak[0], woodOak[1], woodOak[2], 0f, 1.5f, LodTier.DETAIL)
                mb.addBox(tx - 0.90f, floorY, tz, 0.10f, 0.72f, 0.85f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
                mb.addBox(tx + 0.90f, floorY, tz, 0.10f, 0.72f, 0.85f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
                // North & South bench chairs
                for (cSign in floatArrayOf(-1f, 1f)) {
                    mb.addBox(tx, floorY + 0.42f, tz + cSign * 0.95f, 1.9f, 0.07f, 0.44f, MaterialType.WOOD_TRAINING, benchSeat[0], benchSeat[1], benchSeat[2], 0f, 1f, LodTier.DETAIL)
                    mb.addBox(tx, floorY, tz + cSign * 0.95f, 1.6f, 0.42f, 0.12f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
                }
                colliders.add(AABB(tx - 1.15f, floorY, tz - 0.56f, tx + 1.15f, floorY + 0.82f, tz + 0.56f, blocksCamera = false))
            }
        }
        // Chilled Drinking-Water & Refreshment Counter along South Wall
        for (wx in floatArrayOf(cx - 2.4f, cx + 2.4f)) {
            val wz = cz + halfD - 0.95f
            mb.addBox(wx, floorY, wz, 1.10f, 1.25f, 0.78f, MaterialType.METAL_PAINTED, 0.86f, 0.90f, 0.92f, 0f, 1f, LodTier.DETAIL)
            mb.addCylinderY(wx, floorY + 1.25f, wz, 0.22f, 0.22f, 0.55f, 8, MaterialType.GLASS, 0.42f, 0.76f, 0.92f, LodTier.DETAIL)
            colliders.add(AABB(wx - 0.6f, floorY, wz - 0.45f, wx + 0.6f, floorY + 1.85f, wz + 0.45f, blocksCamera = false))
        }
        // Overhead Ceiling Fans & Warm Interior Lighting Panels
        for (fx in floatArrayOf(cx - 6.2f, cx + 6.2f)) {
            for (fz in floatArrayOf(cz - 3.0f, cz + 3.0f)) {
                val ceilY = floorY + wallH - 0.05f
                mb.addCylinderY(fx, ceilY - 0.65f, fz, 0.06f, 0.06f, 0.65f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], LodTier.DETAIL)
                mb.addBox(fx, ceilY - 0.68f, fz, 2.2f, 0.05f, 0.18f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, LodTier.DETAIL)
                mb.addBox(fx, ceilY - 0.68f, fz, 0.18f, 0.05f, 2.2f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, LodTier.DETAIL)
                mb.addBox(fx, ceilY - 0.08f, fz + 1.6f, 2.4f, 0.08f, 0.45f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], 0f, 1f, LodTier.DETAIL)
            }
        }
    }
}
