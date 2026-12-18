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

    /** Four corner watchtowers guarding the newly integrated expanded base perimeter. */
    val EXPANDED_WATCHTOWERS: List<Pair<Float, Float>> = listOf(
        (EXPANDED_MIN_X + 4f) to (EXPANDED_MIN_Z + 4f),       // (-200, -116) West Annex NW Tower
        (EXPANDED_MIN_X + 4f) to (EXPANDED_SOUTH_WEST_Z - 4f), // (-200, +116) West Annex SW Tower
        (EXPANDED_MAX_X - 4f) to (EXPANDED_MIN_Z + 4f),       // (+276, -116) East Airfield NE Tower
        (EXPANDED_MAX_X - 4f) to (EXPANDED_SOUTH_EAST_Z - 4f) // (+276, +142) East Logistics SE Tower
    )

    /** 24 non-overlapping, ground-aligned prayer positions arranged in 4 neat rows facing Qibla (-X / -90 deg). */
    val MOSQUE_PRAYER_SLOTS: List<Triple<Float, Float, Float>> = buildList {
        val rowXs = floatArrayOf(-174.2f, -171.6f, -169.0f, -166.4f)
        val colZs = floatArrayOf(12.2f, 14.5f, 16.8f, 19.2f, 21.5f, 23.8f)
        for (rx in rowXs) {
            for (cz in colZs) {
                add(Triple(rx, cz, -90f))
            }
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
        // Verify West Annex connects cleanly to existing (-140, -120) and (-140, +120)
        if (hypot(segs[0].x1 - (-140f), segs[0].z1 - (-120f)) > 0.1f) return false
        if (hypot(segs[0].x2 - segs[1].x1, segs[0].z2 - segs[1].z1) > 0.1f) return false
        // West Annex Controlled Gate span = 11.0m exactly (42.5..53.5)
        if (kotlin.math.abs((segs[2].z1 - segs[1].z2) - 11.0f) > 0.1f) return false
        if (hypot(segs[2].x2 - segs[3].x1, segs[2].z2 - segs[3].z1) > 0.1f) return false
        if (hypot(segs[3].x2 - (-140f), segs[3].z2 - 120f) > 0.1f) return false

        // Verify East Expansion connects cleanly to existing (+140, -120) and (+140, +120)
        if (hypot(segs[4].x1 - 140f, segs[4].z1 - (-120f)) > 0.1f) return false
        if (hypot(segs[4].x2 - segs[5].x1, segs[4].z2 - segs[5].z1) > 0.1f) return false
        if (hypot(segs[5].x2 - segs[6].x1, segs[5].z2 - segs[6].z1) > 0.1f) return false
        // East Logistics Controlled Gate span = 13.0m exactly (168.5..181.5)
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
        // A. West Annex Controlled Security Gate at (-204, 48)
        buildControlledSecurityGate(mb, colliders, WEST_ANNEX_GATE_X, WEST_ANNEX_GATE_Z, yawDeg = 90f, spanWidth = 11.2f)
        // B. East Logistics Controlled Security Gate at (175, 146)
        buildControlledSecurityGate(mb, colliders, EAST_LOGISTICS_GATE_X, EAST_LOGISTICS_GATE_Z, yawDeg = 0f, spanWidth = 13.2f)

        // 4. Four New Watchtowers on Expanded Corners (each has roof deck at Y = 11.01m for mounted searchlights!)
        for ((tx, tz) in EXPANDED_WATCHTOWERS) {
            ArchitecturalModules.addWatchtower(mb, colliders, tx, tz)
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
        // West Annex Landscaped Rest Park & Shaded Seating Area (South of Mosque, Z = 66..96)
        mb.addGroundQuad(-168f, 0.036f, 78f, 34f, 28f, MaterialType.FOLIAGE, Palette.GRASS_MILITARY[0], Palette.GRASS_MILITARY[1], Palette.GRASS_MILITARY[2], 0f, 6f)
        mb.addGroundQuad(-168f, 0.056f, 78f, 4.2f, 28f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 3f)
        for ((tx, tz) in listOf(-180f to 68f, -156f to 68f, -180f to 88f, -156f to 88f, -180f to -30f, -156f to -30f)) {
            ArchitecturalModules.addTree(mb, tx, tz, 1.15f, cypress = (tx < -165f))
        }
        // Annex Vehicle Support Parking Bay (North-West Annex Z = -64, clear of roads)
        mb.addGroundQuad(-168f, 0.048f, -64f, 32f, 22f, MaterialType.ASPHALT, Palette.ASPHALT_ROAD[0], Palette.ASPHALT_ROAD[1], Palette.ASPHALT_ROAD[2], 0f, 5f)
        for (i in -3..3) {
            mb.addGroundQuad(-168f + i * 4.2f, 0.072f, -64f, 0.16f, 8.0f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)
        }

        // 6. DETAILED DEDICATED BASE MOSQUE COMPOUND at (-168, 18)
        buildDetailedBaseMosque(mb, colliders, doors, floorZones)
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
            mb.addBox(cx, 5.8f, cz, 2.4f, 1.0f, spanWidth + 1.8f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 3f)
            mb.addBox(cx, 6.8f, cz, 2.6f, 0.25f, spanWidth + 2.2f, MaterialType.METAL_CORRUGATED, Palette.HANGAR_ROOF[0], Palette.HANGAR_ROOF[1], Palette.HANGAR_ROOF[2], 0f, 3f)
            // Compact Guard Booth beside gate
            mb.addBox(cx + 3.2f, 0f, cz - halfSpan - 1.5f, 2.6f, 2.9f, 2.6f, MaterialType.CONCRETE, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], 0f, 2f)
            mb.addBox(cx + 3.2f, 1.4f, cz - halfSpan - 1.5f, 2.7f, 1.0f, 2.7f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
            colliders.add(AABB(cx + 1.8f, 0f, cz - halfSpan - 2.9f, cx + 4.6f, 3.0f, cz - halfSpan - 0.1f))
        } else {
            for (dx in floatArrayOf(-halfSpan, halfSpan)) {
                mb.addBox(cx + dx, 0f, cz, 1.6f, 6.6f, 2.2f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 2.5f)
                colliders.add(AABB(cx + dx - 0.9f, 0f, cz - 1.2f, cx + dx + 0.9f, 6.6f, cz + 1.2f))
            }
            mb.addBox(cx, 5.8f, cz, spanWidth + 1.8f, 1.0f, 2.4f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 3f)
            mb.addBox(cx, 6.8f, cz, spanWidth + 2.2f, 0.25f, 2.6f, MaterialType.METAL_CORRUGATED, Palette.HANGAR_ROOF[0], Palette.HANGAR_ROOF[1], Palette.HANGAR_ROOF[2], 0f, 3f)
            // Guard Booth beside East Logistics Gate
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
        val wallH = 6.2f
        val floorY = MOSQUE_FLOOR_Y
        val wallT = 0.42f

        val stoneCream = floatArrayOf(0.88f, 0.84f, 0.76f)
        val stoneTrim = floatArrayOf(0.76f, 0.70f, 0.58f)
        val domeGold = floatArrayOf(0.82f, 0.68f, 0.30f)
        val domeTeal = floatArrayOf(0.20f, 0.46f, 0.44f)
        val carpetGreen = floatArrayOf(0.11f, 0.40f, 0.28f)
        val carpetGold = floatArrayOf(0.84f, 0.72f, 0.34f)
        val woodRich = floatArrayOf(0.42f, 0.27f, 0.16f)

        // 1. Landscaped Mosque Courtyard Plaza & Connecting Pedestrian Walkways
        mb.addGroundQuad(cx + 2.5f, 0.035f, cz - 3.0f, 32f, 36f, MaterialType.CONCRETE_PAVED, 0.80f, 0.78f, 0.72f, 0f, 5f)
        // Paved pedestrian walkway connecting Mosque East Portico (-154, 18) directly to South Cross Ave & Barracks East Gate
        mb.addGroundQuad(-148f, 0.055f, cz, 18f, 4.6f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 3f)
        mb.addGroundQuad(-154f, 0.055f, 33f, 4.4f, 32f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 3f)

        // Surrounding manicured garden beds & cypress trees (never blocking walkways!)
        mb.addGroundQuad(cx - 12.2f, 0.042f, cz, 5.2f, 22f, MaterialType.FOLIAGE, Palette.GRASS_MILITARY[0], Palette.GRASS_MILITARY[1], Palette.GRASS_MILITARY[2], 0f, 4f)
        mb.addGroundQuad(cx, 0.042f, cz + 11.4f, 22f, 5.2f, MaterialType.FOLIAGE, Palette.GRASS_MILITARY[0], Palette.GRASS_MILITARY[1], Palette.GRASS_MILITARY[2], 0f, 4f)
        for ((tx, tz) in listOf(-180f to 10f, -180f to 26f, -174f to 29.5f, -162f to 29.5f, -154f to 6f)) {
            ArchitecturalModules.addTree(mb, tx, tz, 1.05f, cypress = true)
        }

        // 2. Raised Stone Plinth, Entrance Steps & Enterable Floor Zone
        mb.addBox(cx, 0f, cz, MOSQUE_WIDTH + 0.8f, floorY, MOSQUE_DEPTH + 0.8f, MaterialType.CONCRETE, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 4f)
        // Wide East Entrance Steps facing approaching personnel (X: -158.6..-156.2)
        mb.addStairs(cx + halfW + 1.15f, 0f, cz, 4.4f, floorY, 2.0f, 3, MaterialType.CONCRETE_PAVED, stoneCream[0], stoneCream[1], stoneCream[2], 90f, LodTier.DETAIL)
        floorZones.add(
            EnterableFloorZone(
                buildingName = "BASE MOSQUE",
                cx = cx,
                cz = cz,
                halfW = halfW - 0.35f,
                halfD = halfD - 0.35f,
                yawDeg = 90f, // Entrance on +X face
                floorY = floorY,
                rampDepth = 2.4f,
                frontRampHalfWidth = 2.4f
            )
        )

        // 3. Prayer Hall Exterior & Interior Walls (with 3.2m wide East Doorway Opening at Z: 16.4..19.6!)
        // West Qibla Wall (solid with recessed Mihrab)
        mb.addBox(cx - halfW + wallT * 0.5f, floorY, cz, wallT, wallH, MOSQUE_DEPTH, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], 0f, 4f)
        colliders.add(AABB(cx - halfW, 0f, cz - halfD, cx - halfW + wallT, floorY + wallH, cz + halfD))
        // North Wall
        mb.addBox(cx, floorY, cz - halfD + wallT * 0.5f, MOSQUE_WIDTH, wallH, wallT, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], 0f, 4f)
        colliders.add(AABB(cx - halfW, 0f, cz - halfD, cx + halfW, floorY + wallH, cz - halfD + wallT))
        // South Wall
        mb.addBox(cx, floorY, cz + halfD - wallT * 0.5f, MOSQUE_WIDTH, wallH, wallT, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], 0f, 4f)
        colliders.add(AABB(cx - halfW, 0f, cz + halfD - wallT, cx + halfW, floorY + wallH, cz + halfD))
        // East Entrance Wall split around wide 3.2m doorway (Z: 16.4..19.6)
        val eastX = cx + halfW - wallT * 0.5f
        val sideSegLen = (MOSQUE_DEPTH - 3.2f) * 0.5f // 6.4m
        mb.addBox(eastX, floorY, cz - 1.6f - sideSegLen * 0.5f, wallT, wallH, sideSegLen, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], 0f, 3f)
        mb.addBox(eastX, floorY, cz + 1.6f + sideSegLen * 0.5f, wallT, wallH, sideSegLen, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], 0f, 3f)
        // Lintel above doorway
        mb.addBox(eastX, floorY + 2.75f, cz, wallT + 0.12f, wallH - 2.75f, 3.3f, MaterialType.CONCRETE, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 2f)
        colliders.add(AABB(cx + halfW - wallT, 0f, cz - halfD, cx + halfW, floorY + wallH, cz - 1.65f))
        colliders.add(AABB(cx + halfW - wallT, 0f, cz + 1.65f, cx + halfW, floorY + wallH, cz + halfD))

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
                leftHingeZ = MOSQUE_DOOR_Z - 1.32f,
                rightHingeX = MOSQUE_DOOR_X,
                rightHingeZ = MOSQUE_DOOR_Z + 1.32f,
                closedCollider = AABB(MOSQUE_DOOR_X - 0.25f, floorY, MOSQUE_DOOR_Z - 1.55f, MOSQUE_DOOR_X + 0.25f, floorY + 2.7f, MOSQUE_DOOR_Z + 1.55f),
                motionType = DoorMotionType.SWING_DOUBLE,
                doorWidth = 2.64f,
                doorHeight = 2.60f
            )
        )

        // 4. Welcoming East Arched Entry Portico & Exterior Lanterns
        val porticoX = cx + halfW + 1.9f
        mb.addBox(porticoX, floorY + 4.0f, cz, 4.0f, 0.38f, 8.2f, MaterialType.CONCRETE, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 3f)
        for (pz in floatArrayOf(cz - 3.6f, cz - 1.7f, cz + 1.7f, cz + 3.6f)) {
            mb.addCylinderY(porticoX + 1.55f, floorY, pz, 0.22f, 0.20f, 4.0f, 8, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], LodTier.DETAIL)
        }
        mb.addBox(porticoX + 0.6f, floorY + 3.92f, cz, 0.8f, 0.08f, 2.2f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], 0f, 1f, LodTier.DETAIL)

        // 5. Arched Tinted Windows along North, South, and East Facades
        for (wxOff in floatArrayOf(-5.6f, -1.8f, 2.0f, 5.6f)) {
            for (sideSign in floatArrayOf(-1f, 1f)) {
                val wzPos = cz + sideSign * (halfD - 0.08f)
                mb.addBox(cx + wxOff, floorY + 1.65f, wzPos, 1.55f, 2.35f, 0.26f, MaterialType.GLASS, 0.28f, 0.56f, 0.58f, 0f, 1.5f, LodTier.DETAIL)
                mb.addBox(cx + wxOff, floorY + 4.02f, wzPos, 1.72f, 0.22f, 0.34f, MaterialType.CONCRETE, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 1f, LodTier.DETAIL)
            }
        }

        // 6. Roof Slab, Decorative Parapet, Central Ribbed Dome & Slender Minaret
        val roofY = floorY + wallH
        mb.addBox(cx, roofY, cz, MOSQUE_WIDTH + 0.7f, 0.36f, MOSQUE_DEPTH + 0.7f, MaterialType.CONCRETE, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 4f)
        // Decorative parapet cornice
        mb.addBox(cx, roofY + 0.36f, cz - halfD, MOSQUE_WIDTH + 0.6f, 0.52f, 0.28f, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], 0f, 3f)
        mb.addBox(cx, roofY + 0.36f, cz + halfD, MOSQUE_WIDTH + 0.6f, 0.52f, 0.28f, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], 0f, 3f)
        // Octagonal drum + Central Dome + Gold Finial Spire
        mb.addCylinderY(cx, roofY + 0.36f, cz, 4.4f, 4.4f, 1.35f, 12, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2])
        mb.addDome(cx, roofY + 1.70f, cz, 4.35f, 3.85f, 4.35f, 8, 16, MaterialType.METAL_PAINTED, domeTeal[0], domeTeal[1], domeTeal[2], LodTier.BASE, fullSphere = false)
        mb.addCylinderY(cx, roofY + 5.50f, cz, 0.08f, 0.04f, 1.45f, 6, MaterialType.MARKING_PAINT, domeGold[0], domeGold[1], domeGold[2], LodTier.DETAIL)
        mb.addDome(cx, roofY + 6.70f, cz, 0.34f, 0.34f, 0.14f, 5, 8, MaterialType.MARKING_PAINT, domeGold[0], domeGold[1], domeGold[2], LodTier.DETAIL, fullSphere = true)

        // Slender Architectural Minaret at North-East corner (-157.8, 9.2), height 19.2m
        val minX = cx + halfW + 1.2f
        val minZ = cz - halfD - 0.8f
        mb.addBox(minX, 0f, minZ, 2.7f, 4.8f, 2.7f, MaterialType.CONCRETE, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 3f)
        mb.addCylinderY(minX, 4.8f, minZ, 1.15f, 0.92f, 9.2f, 8, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2])
        // Balcony gallery + warm lantern ring + conical teal spire + finial
        mb.addCylinderY(minX, 13.8f, minZ, 1.65f, 1.65f, 0.72f, 8, MaterialType.CONCRETE, stoneTrim[0], stoneTrim[1], stoneTrim[2])
        mb.addCylinderY(minX, 14.52f, minZ, 0.82f, 0.76f, 2.2f, 8, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], LodTier.DETAIL)
        mb.addCylinderY(minX, 16.72f, minZ, 0.88f, 0.06f, 2.6f, 8, MaterialType.METAL_PAINTED, domeTeal[0], domeTeal[1], domeTeal[2])
        mb.addCylinderY(minX, 19.2f, minZ, 0.06f, 0.03f, 0.9f, 6, MaterialType.MARKING_PAINT, domeGold[0], domeGold[1], domeGold[2], LodTier.DETAIL)
        colliders.add(AABB(minX - 1.45f, 0f, minZ - 1.45f, minX + 1.45f, 19.5f, minZ + 1.45f))

        // 7. INTERIOR DETAILS: Prayer Carpet Rows, Mihrab, Minbar, Chandelier Lighting & Shoe Racks
        // Rich Emerald Prayer Carpet with 6 Gold Saff Line Strips
        mb.addGroundQuad(cx - 1.2f, floorY + 0.025f, cz, MOSQUE_WIDTH - 4.2f, MOSQUE_DEPTH - 2.0f, MaterialType.CMU_BLOCK, carpetGreen[0], carpetGreen[1], carpetGreen[2], 0f, 3f)
        for (rowX in floatArrayOf(-174.9f, -172.3f, -169.7f, -167.1f, -164.5f, -161.9f)) {
            mb.addGroundQuad(rowX, floorY + 0.034f, cz, 0.14f, MOSQUE_DEPTH - 2.4f, MaterialType.MARKING_PAINT, carpetGold[0], carpetGold[1], carpetGold[2], 0f, 2f, LodTier.DETAIL)
        }
        // Sculpted Mihrab Niche centered on West Qibla Wall (-176.2, 18.0)
        mb.addBox(cx - halfW + 0.65f, floorY, cz, 0.45f, 3.6f, 2.6f, MaterialType.CONCRETE, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 2f, LodTier.DETAIL)
        mb.addBox(cx - halfW + 0.86f, floorY + 0.25f, cz, 0.16f, 2.95f, 1.85f, MaterialType.MARKING_PAINT, domeTeal[0], domeTeal[1], domeTeal[2], 0f, 2f, LodTier.DETAIL)
        mb.addBox(cx - halfW + 0.90f, floorY + 3.15f, cz, 0.22f, 0.18f, 2.25f, MaterialType.MARKING_PAINT, domeGold[0], domeGold[1], domeGold[2], 0f, 1f, LodTier.DETAIL)
        // Wooden Minbar Pulpit just North of Mihrab (-175.6, 14.5)
        mb.addBox(cx - halfW + 1.35f, floorY, cz - 3.4f, 1.55f, 1.85f, 1.05f, MaterialType.WOOD_TRAINING, woodRich[0], woodRich[1], woodRich[2], 0f, 1.5f, LodTier.DETAIL)
        colliders.add(AABB(cx - halfW + 0.5f, floorY, cz - 4.0f, cx - halfW + 2.2f, floorY + 2.0f, cz - 2.8f, blocksCamera = false))

        // Warm Ceiling Chandelier Lights inside Prayer Hall
        for (lx in floatArrayOf(cx - 4.2f, cx + 2.4f)) {
            for (lz in floatArrayOf(cz - 3.6f, cz + 3.6f)) {
                mb.addCylinderY(lx, roofY - 1.35f, lz, 0.05f, 0.05f, 1.35f, 6, MaterialType.METAL_PAINTED, domeGold[0], domeGold[1], domeGold[2], LodTier.DETAIL)
                mb.addCylinderY(lx, roofY - 1.55f, lz, 0.72f, 0.72f, 0.22f, 10, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], LodTier.DETAIL)
            }
        }

        // Shoe Storage Racks inside East Entrance Vestibule (flanking doorway, clear walk path!)
        for (rackZ in floatArrayOf(cz - 4.4f, cz + 4.4f)) {
            val rackX = cx + halfW - 1.05f
            mb.addBox(rackX, floorY, rackZ, 0.65f, 1.05f, 3.2f, MaterialType.WOOD_TRAINING, woodRich[0], woodRich[1], woodRich[2], 0f, 1.5f, LodTier.DETAIL)
            mb.addBox(rackX - 0.12f, floorY + 0.36f, rackZ, 0.52f, 0.06f, 3.0f, MaterialType.WOOD_TRAINING, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(rackX - 0.12f, floorY + 0.72f, rackZ, 0.52f, 0.06f, 3.0f, MaterialType.WOOD_TRAINING, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 1f, LodTier.DETAIL)
            colliders.add(AABB(rackX - 0.38f, floorY, rackZ - 1.65f, rackX + 0.38f, floorY + 1.1f, rackZ + 1.65f, blocksCamera = false))
        }

        // 8. DEDICATED ABLUTION (WUDU) PAVILION immediately North of Mosque at (-168, 3.5)
        val ax = MOSQUE_ABLUTION_CX
        val az = MOSQUE_ABLUTION_CZ
        mb.addBox(ax, 0f, az, 12.6f, 0.18f, 6.2f, MaterialType.CONCRETE_PAVED, 0.78f, 0.82f, 0.84f, 0f, 3f)
        // Shade Pergola Canopy & Columns
        mb.addBox(ax, 3.35f, az, 12.8f, 0.24f, 6.4f, MaterialType.CONCRETE, stoneTrim[0], stoneTrim[1], stoneTrim[2], 0f, 3f)
        mb.addBox(ax, 3.25f, az, 6.0f, 0.08f, 0.65f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], 0f, 1f, LodTier.DETAIL)
        for (px in floatArrayOf(ax - 5.8f, ax, ax + 5.8f)) {
            for (pz in floatArrayOf(az - 2.7f, az + 2.7f)) {
                mb.addCylinderY(px, 0.18f, pz, 0.16f, 0.16f, 3.17f, 6, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], LodTier.DETAIL)
            }
        }
        // Central Dual-Sided Ablution Basin Wall + Faucets + Low Stone Seating Benches
        mb.addBox(ax, 0.18f, az, 8.6f, 0.95f, 0.68f, MaterialType.CONCRETE, 0.72f, 0.84f, 0.86f, 0f, 2f, LodTier.DETAIL)
        mb.addBox(ax, 0.18f, az - 1.35f, 8.2f, 0.44f, 0.45f, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], 0f, 2f, LodTier.DETAIL)
        mb.addBox(ax, 0.18f, az + 1.35f, 8.2f, 0.44f, 0.45f, MaterialType.CONCRETE, stoneCream[0], stoneCream[1], stoneCream[2], 0f, 2f, LodTier.DETAIL)
        for (fx in floatArrayOf(ax - 3.2f, ax - 1.6f, ax, ax + 1.6f, ax + 3.2f)) {
            mb.addBox(fx, 0.92f, az - 0.42f, 0.10f, 0.14f, 0.24f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(fx, 0.92f, az + 0.42f, 0.10f, 0.14f, 0.24f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, LodTier.DETAIL)
        }
        colliders.add(AABB(ax - 4.4f, 0f, az - 0.45f, ax + 4.4f, 1.25f, az + 0.45f, blocksCamera = false))
    }
}
