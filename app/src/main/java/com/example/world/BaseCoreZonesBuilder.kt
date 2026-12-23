package com.example.world

import com.example.engine.AABB
import com.example.engine.LodTier
import com.example.engine.MaterialType
import com.example.engine.MeshBuilder
import com.example.engine.SectorRenderChunk
import com.example.engine.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Builds the terrain, distant horizon ridges, internal road network,
 * Main Entrance & Security Checkpoint (Area A), Perimeter Security & Watchtowers (Area B),
 * Main Administration Complex / HQ (Area C), and Central Parade Ground (Area E).
 */
object BaseCoreZonesBuilder {

    // Exact Parade Ground & Command Platform architectural constants (JVM-verifiable)
    const val MAINTENANCE_WHITE_LINE_CENTER_X = -14.5f
    const val MAINTENANCE_WHITE_LINE_Z = 34.4f
    const val MAINTENANCE_WHITE_LINE_WIDTH = 9.0f

    const val PARADE_PLATFORM_CX = 0f
    const val PARADE_PLATFORM_CZ = 6.2f
    const val PARADE_PLATFORM_TOP_Y = 1.05f
    const val PARADE_PLATFORM_ROOF_BASE_Y = 4.28f
    const val PARADE_PLATFORM_ROOF_PEAK_Y = 5.65f
    const val PARADE_PLATFORM_ROOF_WIDTH = 19.6f
    const val PARADE_PLATFORM_ROOF_DEPTH = 5.8f

    /** Perimeter lighting masts positioned cleanly OUTSIDE all 8 unit parade blocks & Infantry march lanes. */
    val PARADE_LIGHT_MAST_POSITIONS: List<Pair<Float, Float>> = listOf(
        -38.8f to 7.5f,
        -38.8f to 40.4f,
        38.8f to 7.5f,
        38.8f to 40.4f
    )

    /** Main Parade Command Platform roof support columns (wide 7.2m central front opening for 5.6m front stairs). */
    val PARADE_PLATFORM_COLUMN_XS: FloatArray = floatArrayOf(-8.6f, -3.6f, 3.6f, 8.6f)
    val PARADE_PLATFORM_COLUMN_ZS: FloatArray = floatArrayOf(4.25f, 8.15f)

    fun buildTerrainAndRoadsChunk(): SectorRenderChunk {
        val mb = MeshBuilder("terrain_and_roads")

        // 1. Vast arid/steppe base & regional terrain (1680m x 1680m covering expanded base + Al-Manara City + 5 towns)
        mb.addGroundQuad(0f, 0.0f, 60f, 1680f, 1680f, MaterialType.TERRAIN_GROUND, Palette.EARTH_BASE[0], Palette.EARTH_BASE[1], Palette.EARTH_BASE[2], 0f, 28f)
        // Compacted gravel interior compound base ground
        mb.addGroundQuad(0f, 0.015f, 0f, 276f, 236f, MaterialType.TERRAIN_GROUND, Palette.GRAVEL_PAD[0], Palette.GRAVEL_PAD[1], Palette.GRAVEL_PAD[2], 0f, 12f)

        // Distant Low-Poly Horizon Mountain Ridges pushed safely outside Update 14 expanded map bounds (590..720m)
        val ridgeCount = 28
        for (i in 0 until ridgeCount) {
            val a0 = (i.toFloat() / ridgeCount) * PI * 2.0
            val a1 = ((i + 1).toFloat() / ridgeCount) * PI * 2.0
            val rInner = 605f + ((i * 37) % 55)
            val rPeak = 710f + ((i * 53) % 65)
            val peakH = 38f + ((i * 29) % 42)
            val midA = (a0 + a1) * 0.5

            val p0 = Vec3(cos(a0).toFloat() * rInner, 0f, sin(a0).toFloat() * rInner + 60f)
            val p1 = Vec3(cos(a1).toFloat() * rInner, 0f, sin(a1).toFloat() * rInner + 60f)
            val p2 = Vec3(cos(midA).toFloat() * rPeak, peakH, sin(midA).toFloat() * rPeak + 60f)
            val p3 = Vec3(cos(a0).toFloat() * rPeak, peakH * 0.72f, sin(a0).toFloat() * rPeak + 60f)
            mb.addQuadPoints(p0, p1, p2, p3, MaterialType.TERRAIN_GROUND, Palette.EARTH_DARK[0], Palette.EARTH_DARK[1], Palette.EARTH_DARK[2], 6f, 3f, LodTier.BASE, 0.8f, 0.8f, 1f, 0.95f)
        }

        // 2. Internal Asphalt Road Network (Y = 0.05f)
        // Phase 09: Extended External Desert Approach Highway leading seamlessly from distant desert to Main Gate (Z: 120..348)
        addRoadStrip(mb, 0f, 234f, 16f, 228f, horizontal = false, dashedCenter = true)
        // Compacted desert gravel road shoulders & transition apron along the extended highway
        mb.addGroundQuad(-10.2f, 0.032f, 234f, 4.8f, 228f, MaterialType.TERRAIN_GROUND, Palette.GRAVEL_PAD[0], Palette.GRAVEL_PAD[1], Palette.GRAVEL_PAD[2], 0f, 10f)
        mb.addGroundQuad(10.2f, 0.032f, 234f, 4.8f, 228f, MaterialType.TERRAIN_GROUND, Palette.GRAVEL_PAD[0], Palette.GRAVEL_PAD[1], Palette.GRAVEL_PAD[2], 0f, 10f)
        // Desert approach streetlights, milepost reflectors, and distant desert boulders/berms
        var extZ = 142f
        while (extZ <= 332f) {
            ArchitecturalModules.addStreetlight(mb, -9.6f, extZ, 90f, height = 8.2f)
            ArchitecturalModules.addStreetlight(mb, 9.6f, extZ, -90f, height = 8.2f)
            // Reflective roadside guide bollards between streetlights
            if (extZ + 13f <= 336f) {
                mb.addBox(-8.9f, 0f, extZ + 13f, 0.16f, 0.95f, 0.16f, MaterialType.METAL_PAINTED, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 1f, LodTier.DETAIL)
                mb.addBox(-8.9f, 0.72f, extZ + 13f, 0.18f, 0.14f, 0.18f, MaterialType.EMISSIVE_LIGHT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f, LodTier.DETAIL)
                mb.addBox(8.9f, 0f, extZ + 13f, 0.16f, 0.95f, 0.16f, MaterialType.METAL_PAINTED, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 1f, LodTier.DETAIL)
                mb.addBox(8.9f, 0.72f, extZ + 13f, 0.18f, 0.14f, 0.18f, MaterialType.EMISSIVE_LIGHT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f, LodTier.DETAIL)
            }
            extZ += 26f
        }
        // Subtle sand berms flanking the outer desert road beyond Z=160 for natural horizon depth
        for (rz in listOf(178f, 218f, 262f, 304f)) {
            mb.addBox(-24f, 0f, rz, 14f, 1.8f, 18f, MaterialType.TERRAIN_GROUND, Palette.EARTH_DARK[0], Palette.EARTH_DARK[1], Palette.EARTH_DARK[2], 12f, 5f)
            mb.addBox(24f, 0f, rz + 12f, 15f, 2.1f, 20f, MaterialType.TERRAIN_GROUND, Palette.EARTH_DARK[0], Palette.EARTH_DARK[1], Palette.EARTH_DARK[2], -14f, 5f)
        }
        // Central Main Boulevard (Gate to Parade Ground to HQ)
        addRoadStrip(mb, 0f, 82f, 14f, 76f, horizontal = false, dashedCenter = true)
        // South Cross Avenue (Z = 48, connecting Training, Main Gate, Parade, Support)
        addRoadStrip(mb, 0f, 48f, 256f, 11f, horizontal = true, dashedCenter = true)
        // North Cross Avenue (Z = -44, connecting Barracks, HQ, Motor Pool, Air Def, Missile Unit)
        addRoadStrip(mb, 0f, -44f, 256f, 12f, horizontal = true, dashedCenter = true)

        // West & East North-South Sector Connector Avenues (X = -44 and X = +44)
        addRoadStrip(mb, -44f, 4f, 10f, 98f, horizontal = false, dashedCenter = true)
        addRoadStrip(mb, 44f, 4f, 10f, 98f, horizontal = false, dashedCenter = true)
        // Heavy-vehicle access arteries into Air Defense (NW) and Ballistic Missile (NE) zones
        addRoadStrip(mb, -70f, -64f, 12f, 38f, horizontal = false, dashedCenter = false)
        addRoadStrip(mb, 70f, -64f, 14f, 38f, horizontal = false, dashedCenter = false)

        // Continuous Interior Perimeter Patrol Road (X = ±130, Z = ±112)
        addRoadStrip(mb, 0f, -113f, 266f, 7.5f, horizontal = true, dashedCenter = false, aged = true)
        addRoadStrip(mb, 0f, 113f, 266f, 7.5f, horizontal = true, dashedCenter = false, aged = true)
        addRoadStrip(mb, -131f, 0f, 7.5f, 232f, horizontal = false, dashedCenter = false, aged = true)
        addRoadStrip(mb, 131f, 0f, 7.5f, 232f, horizontal = false, dashedCenter = false, aged = true)

        // 3. Update 14 Part 2 §6: Continuous Raised Concrete Sidewalks, Curbs & Drainage Grates
        //    along Central Boulevard, South Cross Avenue, North Cross Avenue & West/East Spine Roads
        mb.addBox(-8.2f, 0f, 84f, 2.2f, 0.16f, 64f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 3f)
        mb.addBox(8.2f, 0f, 84f, 2.2f, 0.16f, 64f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 3f)
        // Raised sidewalks flanking South Cross Avenue (Z = 48, split cleanly at intersections X = -44, 0, +44)
        for ((sx, sw) in listOf(-88f to 74f, -22f to 28f, 22f to 28f, 88f to 74f)) {
            mb.addBox(sx, 0f, 41.3f, sw, 0.16f, 2.0f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 3f)
            mb.addBox(sx, 0f, 54.7f, sw, 0.16f, 2.0f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 3f)
        }
        // Raised sidewalks flanking North Cross Avenue (Z = -44)
        for ((sx, sw) in listOf(-88f to 72f, 0f to 74f, 88f to 72f)) {
            mb.addBox(sx, 0f, -51.1f, sw, 0.16f, 2.0f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 3f)
            mb.addBox(sx, 0f, -36.9f, sw, 0.16f, 2.0f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 3f)
        }
        // Raised sidewalks flanking West & East Spine Roads (X = ±44, Z: -34..+39)
        for (spineX in floatArrayOf(-44f, 44f)) {
            mb.addBox(spineX - 6.1f, 0f, 2.5f, 1.9f, 0.16f, 73f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 3f)
            mb.addBox(spineX + 6.1f, 0f, 2.5f, 1.9f, 0.16f, 73f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 3f)
        }
        // Soldier Transport Depot Concrete Loading Layby (West of Parade, South of South Cross Ave, X: -108..-52, Z: 55.5..62.5)
        mb.addGroundQuad(-80f, 0.048f, 59.0f, 56f, 7.6f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 6f)
        for (bayX in floatArrayOf(-58f, -68f, -82f, -92f, -102f)) {
            mb.addGroundQuad(bayX - 2.6f, 0.068f, 58.2f, 0.18f, 6.2f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f, LodTier.DETAIL)
            mb.addGroundQuad(bayX + 2.6f, 0.068f, 58.2f, 0.18f, 6.2f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f, LodTier.DETAIL)
        }
        // Storm drainage grates along boulevard curb
        for (z in listOf(60f, 76f, 92f, 106f)) {
            mb.addGroundQuad(-6.6f, 0.065f, z, 0.65f, 1.1f, MaterialType.METAL_CORRUGATED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 0.8f, LodTier.DETAIL)
            mb.addGroundQuad(6.6f, 0.065f, z, 0.65f, 1.1f, MaterialType.METAL_CORRUGATED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 0.8f, LodTier.DETAIL)
        }

        // Painted Zebra Pedestrian Crosswalks at all major base intersections (Z = 48 & X = -44, 0, +44)
        for (i in -3..3) {
            mb.addGroundQuad(i * 1.5f, 0.08f, 54.5f, 0.7f, 2.8f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)
            mb.addGroundQuad(i * 1.5f, 0.08f, 41.5f, 0.7f, 2.8f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)
            mb.addGroundQuad(-44f + i * 1.25f, 0.08f, 41.5f, 0.62f, 2.5f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)
            mb.addGroundQuad(44f + i * 1.25f, 0.08f, 41.5f, 0.62f, 2.5f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)
        }

        // 4. Streetlights & Directional Road Signs along Major Arteries
        for (z in listOf(64f, 82f, 100f)) {
            ArchitecturalModules.addStreetlight(mb, -8.5f, z, 90f)
            ArchitecturalModules.addStreetlight(mb, 8.5f, z, -90f)
        }
        for (x in listOf(-100f, -72f, -32f, 32f, 72f, 100f)) {
            ArchitecturalModules.addStreetlight(mb, x, 54.2f, 180f)
            ArchitecturalModules.addStreetlight(mb, x, -37.2f, 180f)
        }
        for (z in listOf(-24f, 6f, 30f)) {
            ArchitecturalModules.addStreetlight(mb, -50f, z, 90f)
            ArchitecturalModules.addStreetlight(mb, 50f, z, -90f)
        }
        // Directional base sector signs at main junctions
        ArchitecturalModules.addRoadSign(mb, -9.2f, 54.5f, 0f, Palette.OLIVE_DRAB)
        ArchitecturalModules.addRoadSign(mb, 9.2f, 54.5f, 0f, Palette.OLIVE_DRAB)
        ArchitecturalModules.addRoadSign(mb, -49.5f, -37.5f, 0f, Palette.OLIVE_DARK)
        ArchitecturalModules.addRoadSign(mb, 49.5f, -37.5f, 0f, Palette.HAZARD_RED)

        // Landscaped grass strips & cypress trees flanking Central Entrance Boulevard
        mb.addGroundQuad(-24f, 0.04f, 80f, 24f, 46f, MaterialType.FOLIAGE, Palette.GRASS_MILITARY[0], Palette.GRASS_MILITARY[1], Palette.GRASS_MILITARY[2], 0f, 6f)
        mb.addGroundQuad(24f, 0.04f, 80f, 24f, 46f, MaterialType.FOLIAGE, Palette.GRASS_MILITARY[0], Palette.GRASS_MILITARY[1], Palette.GRASS_MILITARY[2], 0f, 6f)
        for (z in listOf(62f, 74f, 86f, 98f)) {
            ArchitecturalModules.addTree(mb, -14.5f, z, 1.05f, cypress = true)
            ArchitecturalModules.addTree(mb, 14.5f, z, 1.05f, cypress = true)
        }

        return mb.buildAndUpload()
    }

    private fun addRoadStrip(
        mb: MeshBuilder,
        cx: Float,
        cz: Float,
        w: Float,
        d: Float,
        horizontal: Boolean,
        dashedCenter: Boolean,
        aged: Boolean = false
    ) {
        val col = if (aged) Palette.ASPHALT_AGED else Palette.ASPHALT_ROAD
        mb.addGroundQuad(cx, 0.05f, cz, w, d, MaterialType.ASPHALT, col[0], col[1], col[2], 0f, 6f)

        // Edge road markings
        if (horizontal) {
            mb.addGroundQuad(cx, 0.075f, cz - d * 0.44f, w - 1f, 0.16f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 4f, LodTier.DETAIL)
            mb.addGroundQuad(cx, 0.075f, cz + d * 0.44f, w - 1f, 0.16f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 4f, LodTier.DETAIL)
            if (dashedCenter) {
                var x = cx - w * 0.5f + 4f
                while (x < cx + w * 0.5f - 4f) {
                    mb.addGroundQuad(x, 0.078f, cz, 3.6f, 0.18f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)
                    x += 8.5f
                }
            }
        } else {
            mb.addGroundQuad(cx - w * 0.44f, 0.075f, cz, 0.16f, d - 1f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 4f, LodTier.DETAIL)
            mb.addGroundQuad(cx + w * 0.44f, 0.075f, cz, 0.16f, d - 1f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 4f, LodTier.DETAIL)
            if (dashedCenter) {
                var z = cz - d * 0.5f + 4f
                while (z < cz + d * 0.5f - 4f) {
                    mb.addGroundQuad(cx, 0.078f, z, 0.18f, 3.6f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)
                    z += 8.5f
                }
            }
        }
    }

    /**
     * AREA A: Main Entrance Gate, Dual Guard Booths, Security Checkpoint, Barriers & Entrance Signage.
     */
    fun buildMainEntranceChunk(colliders: MutableList<AABB>): SectorRenderChunk {
        val mb = MeshBuilder("area_a_main_entrance")
        val gz = 120f

        // Heavy reinforced concrete checkpoint plaza apron
        mb.addGroundQuad(0f, 0.06f, gz, 38f, 22f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 5f)

        // Monumental Overhead Military Entrance Gantry / Archway
        val pylonX = 11.2f
        // Left & Right Heavy Concrete Gate Pylons
        for (sx in floatArrayOf(-pylonX, pylonX)) {
            mb.addBox(sx, 0f, gz, 3.4f, 8.6f, 4.2f, MaterialType.CONCRETE, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], 0f, 3.5f)
            mb.addBox(sx, 0f, gz, 3.8f, 1.4f, 4.6f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 3f)
            mb.addBox(sx, 8.6f, gz, 3.9f, 0.45f, 4.7f, MaterialType.CONCRETE, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], 0f, 3f)
            colliders.add(AABB(sx - 1.9f, 0f, gz - 2.3f, sx + 1.9f, 9.0f, gz + 2.3f))
        }
        // Overhead Canopy Deck & Command Fascia Spanning Entryway (Clearance height 6.4m)
        mb.addBox(0f, 6.4f, gz, 26.8f, 1.85f, 5.2f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 4f)
        mb.addBox(0f, 8.25f, gz, 27.6f, 0.42f, 5.8f, MaterialType.METAL_CORRUGATED, Palette.HANGAR_ROOF[0], Palette.HANGAR_ROOF[1], Palette.HANGAR_ROOF[2], 0f, 4f)
        // Gold & Olive Base Identification Fascia Sign Board (Both Front & Back)
        mb.addBox(0f, 6.75f, gz + 2.66f, 15.5f, 1.15f, 0.16f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 3f, LodTier.DETAIL)
        mb.addBox(0f, 7.18f, gz + 2.76f, 11.2f, 0.28f, 0.08f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)
        mb.addBox(0f, 6.75f, gz - 2.66f, 15.5f, 1.15f, 0.16f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 3f, LodTier.DETAIL)
        mb.addBox(0f, 7.18f, gz - 2.76f, 11.2f, 0.28f, 0.08f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)

        // Overhead Canopy Recessed Floodlights
        for (lx in floatArrayOf(-6.5f, -2.2f, 2.2f, 6.5f)) {
            mb.addBox(lx, 6.32f, gz, 1.1f, 0.12f, 0.85f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_COOL[0], Palette.LAMP_COOL[1], Palette.LAMP_COOL[2], 0f, 1f, LodTier.DETAIL)
        }
        // Top Warning Beacons on Gatehouse Roof
        mb.addBox(-11.2f, 9.1f, gz, 0.35f, 0.35f, 0.35f, MaterialType.EMISSIVE_LIGHT, Palette.BEACON_RED[0], Palette.BEACON_RED[1], Palette.BEACON_RED[2], 0f, 1f, LodTier.DETAIL)
        mb.addBox(11.2f, 9.1f, gz, 0.35f, 0.35f, 0.35f, MaterialType.EMISSIVE_LIGHT, Palette.BEACON_RED[0], Palette.BEACON_RED[1], Palette.BEACON_RED[2], 0f, 1f, LodTier.DETAIL)

        // Dual Security Guard Booths (Left & Right of Lanes + Interior Consoles & Warm Interior Lighting)
        for (side in floatArrayOf(-8.0f, 8.0f)) {
            // Raised curb island
            mb.addBox(side, 0f, gz + 0.5f, 3.2f, 0.25f, 6.6f, MaterialType.CONCRETE, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], 0f, 2f)
            // Armored booth base + wraparound observation glass + canopy roof + AC unit
            mb.addBox(side, 0.25f, gz + 0.5f, 2.5f, 1.15f, 3.6f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2.5f)
            mb.addBox(side, 1.40f, gz + 0.5f, 2.38f, 1.25f, 3.45f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.4f)
            // Illuminated interior checkpoint desk & status monitor strip visible through glass
            mb.addBox(side, 1.44f, gz + 0.5f, 1.55f, 0.14f, 1.9f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(side, 2.54f, gz + 0.5f, 1.3f, 0.08f, 1.6f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(side, 2.65f, gz + 0.5f, 3.1f, 0.32f, 4.3f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2.5f)
            mb.addBox(side, 2.97f, gz + 0.2f, 0.9f, 0.45f, 0.7f, MaterialType.METAL_PAINTED, Palette.HANGAR_STEEL[0], Palette.HANGAR_STEEL[1], Palette.HANGAR_STEEL[2], 0f, 1f, LodTier.DETAIL)
            colliders.add(AABB(side - 1.5f, 0f, gz - 1.8f, side + 1.5f, 3.4f, gz + 2.8f))
        }

        // Phase 09: Extended Checkpoint Inspection Bay Canopy (South side of Gantry for Incoming Inspections)
        mb.addBox(0f, 5.85f, gz + 5.4f, 19.6f, 0.28f, 6.2f, MaterialType.METAL_CORRUGATED, Palette.HANGAR_ROOF[0], Palette.HANGAR_ROOF[1], Palette.HANGAR_ROOF[2], 0f, 3f)
        for (px in floatArrayOf(-9.2f, 9.2f)) {
            mb.addBox(px, 0f, gz + 7.9f, 0.42f, 5.85f, 0.42f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, LodTier.DETAIL)
            colliders.add(AABB(px - 0.35f, 0f, gz + 7.55f, px + 0.35f, 5.85f, gz + 8.25f))
        }
        // Overhead Inspection Bay LED Strips & Lane Status Boards (Green = ENTRY right lane, Amber = EXIT left lane)
        for (lx in floatArrayOf(-4.2f, 4.2f)) {
            mb.addBox(lx, 5.76f, gz + 5.4f, 1.8f, 0.10f, 0.65f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_COOL[0], Palette.LAMP_COOL[1], Palette.LAMP_COOL[2], 0f, 1f, LodTier.DETAIL)
        }
        mb.addBox(4.2f, 6.08f, gz + 8.54f, 3.4f, 0.56f, 0.12f, MaterialType.EMISSIVE_LIGHT, 0.16f, 0.88f, 0.42f, 0f, 1f, LodTier.DETAIL)
        mb.addBox(-4.2f, 6.08f, gz + 8.54f, 3.4f, 0.56f, 0.12f, MaterialType.EMISSIVE_LIGHT, 0.94f, 0.68f, 0.18f, 0f, 1f, LodTier.DETAIL)

        // Center Checkpoint Island & Barrier Motor Pedestals (Animated 3D boom arms are rendered dynamically by GateTrafficAndInspectionSystem!)
        mb.addBox(0f, 0f, gz + 0.8f, 1.45f, 0.26f, 11.2f, MaterialType.CONCRETE, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f)
        // Exit Lane (-X) Barrier Motor Pedestal at (-0.35, 0.26, gz + 2.8)
        mb.addBox(-0.35f, 0.26f, gz + 2.8f, 0.56f, 1.18f, 0.56f, MaterialType.METAL_PAINTED, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f, LodTier.DETAIL)
        mb.addBox(-0.35f, 1.44f, gz + 2.8f, 0.36f, 0.16f, 0.36f, MaterialType.EMISSIVE_LIGHT, Palette.BEACON_RED[0], Palette.BEACON_RED[1], Palette.BEACON_RED[2], 0f, 1f, LodTier.DETAIL)
        // Entry Lane (+X) Barrier Motor Pedestal at (+0.35, 0.26, gz - 1.2)
        mb.addBox(0.35f, 0.26f, gz - 1.2f, 0.56f, 1.18f, 0.56f, MaterialType.METAL_PAINTED, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f, LodTier.DETAIL)
        mb.addBox(0.35f, 1.44f, gz - 1.2f, 0.36f, 0.16f, 0.36f, MaterialType.EMISSIVE_LIGHT, Palette.BEACON_RED[0], Palette.BEACON_RED[1], Palette.BEACON_RED[2], 0f, 1f, LodTier.DETAIL)

        // Reinforced Jersey Barriers & Protective Steel Bollards flanking approach
        for (i in 0..3) {
            ArchitecturalModules.addJerseyBarrier(mb, colliders, -14.5f - i * 3.4f, gz + 5.5f, 0f, 3.1f, striped = (i % 2 == 0))
            ArchitecturalModules.addJerseyBarrier(mb, colliders, 14.5f + i * 3.4f, gz + 5.5f, 0f, 3.1f, striped = (i % 2 == 0))
        }
        for (bx in floatArrayOf(-6.4f, -9.8f, 6.4f, 9.8f)) {
            ArchitecturalModules.addBollard(mb, bx, gz + 4.8f)
            ArchitecturalModules.addBollard(mb, bx, gz - 4.8f)
        }

        // Stop bar pavement markings & dedicated Entry (+X, Northbound) / Exit (-X, Southbound) lane guide arrows
        mb.addGroundQuad(4.2f, 0.085f, gz + 7.2f, 5.0f, 0.65f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)
        mb.addGroundQuad(-4.2f, 0.085f, gz - 7.2f, 5.0f, 0.65f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)
        // Painted directional lane arrows on concrete checkpoint plaza
        // Entry lane (+4.2) Northbound arrow shaft & chevron
        mb.addGroundQuad(4.2f, 0.085f, gz + 11.4f, 0.42f, 3.0f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f, LodTier.DETAIL)
        mb.addGroundQuad(3.75f, 0.085f, gz + 10.2f, 0.36f, 1.3f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 42f, 1f, LodTier.DETAIL)
        mb.addGroundQuad(4.65f, 0.085f, gz + 10.2f, 0.36f, 1.3f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], -42f, 1f, LodTier.DETAIL)
        // Exit lane (-4.2) Southbound arrow shaft & chevron
        mb.addGroundQuad(-4.2f, 0.085f, gz - 11.4f, 0.42f, 3.0f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 1f, LodTier.DETAIL)
        mb.addGroundQuad(-4.65f, 0.085f, gz - 10.2f, 0.36f, 1.3f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 42f, 1f, LodTier.DETAIL)
        mb.addGroundQuad(-3.75f, 0.085f, gz - 10.2f, 0.36f, 1.3f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], -42f, 1f, LodTier.DETAIL)

        // Checkpoint Inspection Signage Boards along Outer Apron
        ArchitecturalModules.addRoadSign(mb, 11.4f, gz + 10.5f, 0f, Palette.OLIVE_DARK)
        ArchitecturalModules.addRoadSign(mb, -11.4f, gz - 10.5f, 180f, Palette.OLIVE_DARK)

        // Parked Armored Security Patrol Vehicle inside Checkpoint Layby
        VehicleAndPropModules.addArmoredPatrolVehicle(mb, colliders, -13.5f, gz - 11.5f, 155f, Palette.OLIVE_DRAB)

        return mb.buildAndUpload()
    }

    /**
     * AREA B: Continuous Reinforced Perimeter Wall, 8 Watchtowers, Security Lights & Service Gates.
     */
    fun buildPerimeterChunk(
        colliders: MutableList<AABB>,
        floorZones: MutableList<EnterableFloorZone>? = null
    ): SectorRenderChunk {
        val mb = MeshBuilder("area_b_perimeter_security")
        val hw = BaseSectorsMetadata.BASE_HALF_W // 140
        val hd = BaseSectorsMetadata.BASE_HALF_D // 120

        // North Wall (-Z)
        ArchitecturalModules.addPerimeterWallSegment(mb, colliders, -hw, -hd, hw, -hd)
        // South Wall (+Z), split cleanly around Main Entrance Gate (-12.8..+12.8)
        ArchitecturalModules.addPerimeterWallSegment(mb, colliders, -hw, hd, -12.8f, hd)
        ArchitecturalModules.addPerimeterWallSegment(mb, colliders, 12.8f, hd, hw, hd)
        // West Wall (-X), split cleanly around Mosque Walkway (Z: 15.5..20.5), West Annex Portal (Z: 42.5..53.5),
        // and Update 15 Aquatic Training Center Pedestrian Path (Z: 81.2..86.8)
        ArchitecturalModules.addPerimeterWallSegment(mb, colliders, -hw, -hd, -hw, 15.5f)
        ArchitecturalModules.addPerimeterWallSegment(mb, colliders, -hw, 20.5f, -hw, 42.5f)
        ArchitecturalModules.addPerimeterWallSegment(mb, colliders, -hw, 53.5f, -hw, 81.2f)
        ArchitecturalModules.addPerimeterWallSegment(mb, colliders, -hw, 86.8f, -hw, hd)
        // East Wall (+X), split cleanly around East Airfield Portal (Z: 42.5..53.5) and Update 15 Dual-Lane
        // Dedicated Logistics Complex Gateway (Inbound Z=58.5, Outbound Z=65.5 -> open Z: 54.5..69.5)
        ArchitecturalModules.addPerimeterWallSegment(mb, colliders, hw, -hd, hw, 42.5f)
        ArchitecturalModules.addPerimeterWallSegment(mb, colliders, hw, 69.5f, hw, hd)
        // Steel Airfield Access Portal Gantry framing the open taxiway entrance into SEC-K
        for (pz in floatArrayOf(42.2f, 53.8f)) {
            mb.addBox(hw, 0f, pz, 1.4f, 6.4f, 1.2f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 2f)
            colliders.add(AABB(hw - 0.8f, 0f, pz - 0.7f, hw + 0.8f, 6.4f, pz + 0.7f))
        }
        mb.addBox(hw, 5.8f, 48.0f, 1.5f, 0.75f, 12.8f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 3f, skipBottom = false)
        mb.addBox(hw + 0.78f, 6.0f, 48.0f, 0.10f, 0.36f, 8.8f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)
        mb.addBox(hw - 0.78f, 6.0f, 48.0f, 0.10f, 0.36f, 8.8f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)
        // Update 15 Dual-Lane Logistics Complex Security Portal Gantry (Z: 54.5..69.5, center divider island at Z = 62.0)
        mb.addBox(hw, 0f, 69.6f, 1.4f, 6.4f, 1.2f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 2f)
        colliders.add(AABB(hw - 0.8f, 0f, 68.9f, hw + 0.8f, 6.4f, 70.3f))
        mb.addBox(hw, 0f, 62.0f, 2.2f, 0.45f, 1.1f, MaterialType.CONCRETE, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)
        colliders.add(AABB(hw - 1.1f, 0f, 61.4f, hw + 1.1f, 1.0f, 62.6f))
        mb.addBox(hw, 5.8f, 61.8f, 1.5f, 0.75f, 16.2f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 3f, skipBottom = false)
        // Matching West Annex Internal Portal Archway at (-hw, 48) connecting seamlessly into West Annex & Mosque
        for (pz in floatArrayOf(42.2f, 53.8f)) {
            mb.addBox(-hw, 0f, pz, 1.4f, 6.4f, 1.2f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 2f)
            colliders.add(AABB(-hw - 0.8f, 0f, pz - 0.7f, -hw + 0.8f, 6.4f, pz + 0.7f))
        }
        mb.addBox(-hw, 5.8f, 48.0f, 1.5f, 0.75f, 12.8f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 3f, skipBottom = false)

        // 8 Redesigned Accessible Perimeter Watchtowers (Part 9: U-turn stairs, solid deck & roof, mounted anti-vehicle HMG)
        for (spec in ArchitecturalModules.PERIMETER_WATCHTOWERS) {
            ArchitecturalModules.addWatchtower(mb, colliders, spec.cx, spec.cz, spec.yawDeg, floorZones)
        }

        // Security Floodlight Poles ringing the inner patrol road
        var px = -120f
        while (px <= 120f) {
            ArchitecturalModules.addStreetlight(mb, px, -hd + 3.0f, 0f, height = 8.4f)
            if (kotlin.math.abs(px) > 18f) {
                ArchitecturalModules.addStreetlight(mb, px, hd - 3.0f, 180f, height = 8.4f)
            }
            px += 30f
        }
        var pz = -96f
        while (pz <= 96f) {
            if (pz < 14f || (pz > 22f && pz < 40f) || pz > 56f) {
                ArchitecturalModules.addStreetlight(mb, -hw + 3.0f, pz, 90f, height = 8.4f)
            }
            if (pz < 40f || pz > 56f) {
                ArchitecturalModules.addStreetlight(mb, hw - 3.0f, pz, -90f, height = 8.4f)
            }
            pz += 32f
        }

        return mb.buildAndUpload()
    }

    /**
     * AREA C (Main Administration HQ) & AREA E (Central Parade Ground).
     */
    fun buildHqAndParadeChunk(
        colliders: MutableList<AABB>,
        doors: MutableList<InteractiveDoor>,
        floorZones: MutableList<EnterableFloorZone>,
        stations: MutableList<InteractiveStation>? = null
    ): SectorRenderChunk {
        val mb = MeshBuilder("area_ce_hq_and_parade")

        // === AREA E: CENTRAL PARADE GROUND (X: -36..+36, Z: 6..40) ===
        mb.addGroundQuad(0f, 0.045f, 23f, 72f, 34f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 5f)
        // Outer white ceremonial border line
        mb.addGroundQuad(0f, 0.08f, 7.5f, 68f, 0.32f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 4f, LodTier.DETAIL)
        mb.addGroundQuad(0f, 0.08f, 38.5f, 68f, 0.32f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 4f, LodTier.DETAIL)
        mb.addGroundQuad(-34f, 0.08f, 23f, 0.32f, 31f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 4f, LodTier.DETAIL)
        mb.addGroundQuad(34f, 0.08f, 23f, 0.32f, 31f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 4f, LodTier.DETAIL)

        // Battalion formation drill lines & exact per-unit painted white front-rank alignment lines
        // for all 8 parade units (Maintenance at (-14.5, 34.4), Ballistic at (0.0, 34.4), Night Security at (+14.5, 34.4))
        for (unit in UnitBarracksRegistry.eightUnitParadeOrder()) {
            val assignment = UnitBarracksRegistry.assignmentFor(unit)
            val lineW = (assignment.paradeHalfWidth * 2f + 0.60f).coerceAtLeast(9.0f)
            mb.addGroundQuad(
                assignment.paradeCenterX,
                0.082f,
                assignment.paradeFrontZ,
                lineW,
                0.24f,
                MaterialType.MARKING_PAINT,
                Palette.MARKING_WHITE[0],
                Palette.MARKING_WHITE[1],
                Palette.MARKING_WHITE[2],
                0f,
                2f,
                LodTier.DETAIL
            )
        }
        // Gold battalion center axis accent line
        mb.addGroundQuad(0f, 0.080f, 23f, 0.24f, 28f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)
        // Center Ceremonial Star/Compass Square
        mb.addGroundQuad(0f, 0.082f, 23f, 7.2f, 7.2f, MaterialType.MARKING_PAINT, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 45f, 4f, LodTier.DETAIL)
        mb.addGroundQuad(0f, 0.085f, 23f, 5.2f, 5.2f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 3f, LodTier.DETAIL)

        // =========================================================================
        // MAIN PARADE COMMAND PLATFORM — COMPLETE ARCHITECTURAL UPGRADE (Part 5)
        // Permanent pitched military pavilion roof, fascia & soffit, golden emblem crest,
        // sturdy perimeter columns clear of all 3 stairs, safety railings on non-stair edges,
        // overhead lighting, ceremonial floor runner, generous space for Commander & Bugler.
        // =========================================================================
        // Upgraded multi-layer architectural concrete plinth & bevel trim
        mb.addBox(0f, 0f, 6.2f, 18.4f, 0.24f, 4.8f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 3f)
        mb.addBox(0f, 0.24f, 6.2f, 18.0f, 0.81f, 4.4f, MaterialType.CONCRETE, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], 0f, 3f)
        // Ceremonial olive-gold bordered floor carpet runner on platform deck (Y = 1.06m)
        mb.addGroundQuad(0f, 1.062f, 6.2f, 16.6f, 3.2f, MaterialType.MARKING_PAINT, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 3f, LodTier.DETAIL)
        mb.addGroundQuad(0f, 1.068f, 6.2f, 16.0f, 2.6f, MaterialType.MARKING_PAINT, 0.56f, 0.14f, 0.14f, 0f, 3f, LodTier.DETAIL)
        mb.addGroundQuad(0f, 1.072f, 7.65f, 16.0f, 0.12f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)

        // Front central ceremonial stairs (South side facing Parade Ground, Z: 8.3..10.3, width 5.6m)
        mb.addStairs(0f, 0f, 9.3f, 5.6f, 1.05f, 2.0f, 5, MaterialType.CONCRETE_PAVED, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], 0f, LodTier.DETAIL)
        // Matching East & West side access stairs so Commander & Bugler can approach cleanly from any side
        mb.addStairs(-9.95f, 0f, 6.2f, 3.6f, 1.05f, 1.9f, 5, MaterialType.CONCRETE_PAVED, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], -90f, LodTier.DETAIL)
        mb.addStairs(9.95f, 0f, 6.2f, 3.6f, 1.05f, 1.9f, 5, MaterialType.CONCRETE_PAVED, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], 90f, LodTier.DETAIL)

        // Upgraded Commander podium lectern at center front of dais (leaves generous space for Commander at (0, 6.75) & Bugler at (-2.35, 6.75))
        mb.addBox(0f, 1.05f, 7.62f, 0.96f, 1.08f, 0.56f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1.5f, LodTier.DETAIL)
        mb.addBox(0f, 2.11f, 7.62f, 1.08f, 0.09f, 0.68f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 1f, LodTier.DETAIL)
        mb.addBox(0f, 1.62f, 7.92f, 0.42f, 0.42f, 0.04f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f, LodTier.DETAIL)

        // Permanent Pitched Military Pavilion Roof (overhang W=19.6m, D=5.8m, Y=4.28..5.68m)
        // CRITICAL: skipBottom = false on ALL roof & soffit layers so the ceiling is 100% solid and weatherproof from below!
        mb.addBox(0f, PARADE_PLATFORM_ROOF_BASE_Y, 6.2f, PARADE_PLATFORM_ROOF_WIDTH, 0.24f, PARADE_PLATFORM_ROOF_DEPTH, MaterialType.CONCRETE, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], 0f, 4f, skipBottom = false)
        // Finished interior ceiling soffit panel + perimeter olive steel fascia trim
        mb.addBox(0f, PARADE_PLATFORM_ROOF_BASE_Y - 0.04f, 6.2f, PARADE_PLATFORM_ROOF_WIDTH - 0.30f, 0.06f, PARADE_PLATFORM_ROOF_DEPTH - 0.30f, MaterialType.CONCRETE, 0.86f, 0.85f, 0.82f, 0f, 4f, skipBottom = false)
        mb.addBox(0f, 4.46f, 6.2f, PARADE_PLATFORM_ROOF_WIDTH + 0.22f, 0.30f, PARADE_PLATFORM_ROOF_DEPTH + 0.22f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 4f, skipBottom = false)
        // Stepped pitched architectural pavilion roof decks + crowned central ridge beam
        mb.addBox(0f, 4.74f, 6.2f, 18.4f, 0.28f, 4.8f, MaterialType.METAL_CORRUGATED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 4f, skipBottom = false)
        mb.addBox(0f, 5.02f, 6.2f, 16.6f, 0.28f, 3.5f, MaterialType.METAL_CORRUGATED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 4f, skipBottom = false)
        mb.addBox(0f, 5.30f, 6.2f, 14.8f, 0.24f, 2.0f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 3f, skipBottom = false)
        mb.addBox(0f, 5.54f, 6.2f, 14.2f, 0.14f, 0.56f, MaterialType.METAL_PAINTED, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL, skipBottom = false)
        // Front central ceremonial command crest & gold trim band facing the Parade Ground
        mb.addBox(0f, 4.52f, 9.22f, 18.8f, 0.08f, 0.06f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL, skipBottom = false)
        mb.addBox(0f, 4.92f, 9.18f, 3.8f, 0.72f, 0.16f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 2f, LodTier.DETAIL, skipBottom = false)
        mb.addBox(0f, 5.04f, 9.28f, 1.35f, 0.44f, 0.06f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f, LodTier.DETAIL, skipBottom = false)

        // Overhead warm LED ceiling lights mounted beneath the solid pavilion soffit (illuminating Commander & Bugler)
        for (lx in floatArrayOf(-6.2f, -2.2f, 2.2f, 6.2f)) {
            mb.addBox(lx, 4.16f, 6.2f, 1.9f, 0.08f, 0.34f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], 0f, 1f, LodTier.DETAIL, skipBottom = false)
        }

        // Sturdy Perimeter Support Columns with concrete plinth bases & capitals (strictly outside all 3 stairways!)
        for (cx in PARADE_PLATFORM_COLUMN_XS) {
            for (cz in PARADE_PLATFORM_COLUMN_ZS) {
                // Concrete base plinth + steel column shaft + top capital
                mb.addBox(cx, 1.05f, cz, 0.44f, 0.32f, 0.44f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 1f, LodTier.DETAIL)
                mb.addBox(cx, 1.37f, cz, 0.28f, 2.75f, 0.28f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, LodTier.DETAIL)
                mb.addBox(cx, 4.12f, cz, 0.44f, 0.18f, 0.44f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 1f, LodTier.DETAIL)
                // Thin individual column collider only (never blocks walking on platform or stairs!)
                colliders.add(AABB(cx - 0.20f, 1.05f, cz - 0.20f, cx + 0.20f, 4.30f, cz + 0.20f, blocksCamera = false))
            }
        }

        // Safety Railings along all non-stair platform edges (Rear North Z=4.12, Front-Left X:-8.6..-3.05, Front-Right X:+3.05..+8.6)
        // Rear full safety rail
        mb.addBox(0f, 1.96f, 4.12f, 17.2f, 0.08f, 0.08f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 2f, LodTier.DETAIL)
        mb.addBox(0f, 1.52f, 4.12f, 17.2f, 0.06f, 0.06f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, LodTier.DETAIL)
        for (rx in floatArrayOf(-6.1f, -1.2f, 1.2f, 6.1f)) {
            mb.addBox(rx, 1.05f, 4.12f, 0.07f, 0.94f, 0.07f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
        }
        // Front-left & Front-right safety rails stopping cleanly before the 5.6m front central stairs
        for (sideSign in floatArrayOf(-1f, 1f)) {
            val railCenterX = sideSign * 5.85f
            mb.addBox(railCenterX, 1.96f, 8.26f, 5.5f, 0.08f, 0.08f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 2f, LodTier.DETAIL)
            mb.addBox(railCenterX, 1.52f, 8.26f, 5.5f, 0.06f, 0.06f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, LodTier.DETAIL)
            mb.addBox(sideSign * 3.12f, 1.05f, 8.26f, 0.09f, 0.96f, 0.09f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(sideSign * 6.10f, 1.05f, 8.26f, 0.07f, 0.94f, 0.07f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
        }

        // Low dais edge retaining colliders (maxY = 1.02f — blocks walking through concrete from ground level at non-stair faces,
        // while Player & Bugler walk freely ON TOP once elevated onto Y = 1.05f via stairs!)
        colliders.add(AABB(-9.0f, 0f, 3.95f, 9.0f, 1.02f, 4.28f, blocksCamera = false))   // Rear north wall edge
        colliders.add(AABB(-9.0f, 0f, 8.15f, -2.95f, 1.02f, 8.45f, blocksCamera = false)) // Front-left non-stair edge
        colliders.add(AABB(2.95f, 0f, 8.15f, 9.0f, 1.02f, 8.45f, blocksCamera = false))   // Front-right non-stair edge
        // Walkable elevated platform + front & side stair ramps
        floorZones.add(
            EnterableFloorZone(
                buildingName = "PARADE PLATFORM",
                cx = 0f,
                cz = 6.2f,
                halfW = 9.0f,
                halfD = 2.2f,
                yawDeg = 0f,
                floorY = 1.05f,
                rampDepth = 2.25f,
                frontRampHalfWidth = 2.95f,
                hasSideRamps = true,
                sideRampDepth = 2.15f,
                isOutdoorPlatform = true
            )
        )

        // 3 Ceremonial Flagpoles (Central 17.5m + Flanking 13.8m) behind Reviewing Stand
        for ((fx, fh, fz) in BaseSectorsMetadata.FLAGPOLE_POSITIONS) {
            VehicleAndPropModules.addFlagpoleBase(mb, fx, fz, fh)
        }

        // Parade Ground Perimeter Lighting Masts positioned cleanly outside parade blocks & Infantry lanes (#12 fix)
        for ((px, pz) in PARADE_LIGHT_MAST_POSITIONS) {
            ArchitecturalModules.addStreetlight(mb, px, pz, if (px < 0) 90f else -90f, height = 9.5f)
        }
        // Central southern decorative bollards only — leave SW (-38..-24) and SE (+24..+38) Parade Exit Corridors 100% open!
        for (bx in floatArrayOf(-16f, -8f, 0f, 8f, 16f)) {
            ArchitecturalModules.addBollard(mb, bx, 40.6f)
        }

        // === AREA C: MAIN ADMINISTRATION COMPLEX / HQ (X: -40..+40, Z: -38..-4) ===
        // Landscaped forecourt & Officer Parking Lot between Parade Ground & HQ
        mb.addGroundQuad(0f, 0.04f, -18f, 78f, 42f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 5f)
        mb.addGroundQuad(-24f, 0.055f, -7.5f, 22f, 11f, MaterialType.ASPHALT, Palette.ASPHALT_ROAD[0], Palette.ASPHALT_ROAD[1], Palette.ASPHALT_ROAD[2], 0f, 5f)
        mb.addGroundQuad(24f, 0.055f, -7.5f, 22f, 11f, MaterialType.ASPHALT, Palette.ASPHALT_ROAD[0], Palette.ASPHALT_ROAD[1], Palette.ASPHALT_ROAD[2], 0f, 5f)
        // Parking bay white stripes + concrete wheel stops
        for (i in 0..5) {
            val sx = -32.5f + i * 3.4f
            mb.addGroundQuad(sx, 0.08f, -7.5f, 0.14f, 5.2f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)
            mb.addGroundQuad(-sx, 0.08f, -7.5f, 0.14f, 5.2f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)
        }
        // Landscaped green planters + cypress trees framing HQ main walk
        mb.addGroundQuad(-10.5f, 0.08f, -9f, 5.5f, 8.5f, MaterialType.FOLIAGE, Palette.GRASS_MILITARY[0], Palette.GRASS_MILITARY[1], Palette.GRASS_MILITARY[2], 0f, 4f)
        mb.addGroundQuad(10.5f, 0.08f, -9f, 5.5f, 8.5f, MaterialType.FOLIAGE, Palette.GRASS_MILITARY[0], Palette.GRASS_MILITARY[1], Palette.GRASS_MILITARY[2], 0f, 4f)
        ArchitecturalModules.addTree(mb, -10.5f, -7.5f, 1.0f, cypress = true)
        ArchitecturalModules.addTree(mb, 10.5f, -7.5f, 1.0f, cypress = true)
        ArchitecturalModules.addTree(mb, -10.5f, -11.5f, 0.9f, cypress = false)
        ArchitecturalModules.addTree(mb, 10.5f, -11.5f, 0.9f, cypress = false)

        // Central 3-Story Headquarters Main Building (Enterable Ground Floor Command HQ!)
        ArchitecturalModules.addDetailedBuilding(
            mb = mb,
            colliders = colliders,
            cx = 0f, cz = -26f,
            width = 36f, depth = 15f,
            floors = 3, floorHeight = 3.6f,
            yawDeg = 0f,
            wallMat = MaterialType.CONCRETE,
            wallColor = Palette.CONCRETE_LIGHT,
            trimColor = Palette.CONCRETE_DARK,
            accentColor = Palette.OLIVE_DRAB,
            hasEntrancePortico = true,
            hasRoofPenthouse = true,
            interiorType = BuildingInteriorType.ADMIN_HQ,
            buildingId = "hq_main",
            buildingLabel = "HQ COMMAND",
            doors = doors,
            floorZones = floorZones,
            stations = stations
        )
        // Left & Right 2-Story Connected Administration Wings
        ArchitecturalModules.addDetailedBuilding(
            mb = mb,
            colliders = colliders,
            cx = -26.5f, cz = -24.5f,
            width = 16.5f, depth = 12.5f,
            floors = 2, floorHeight = 3.5f,
            yawDeg = 0f,
            wallMat = MaterialType.CONCRETE,
            wallColor = Palette.CONCRETE_SAND,
            trimColor = Palette.CONCRETE_DARK,
            accentColor = Palette.OLIVE_DRAB,
            hasEntrancePortico = true
        )
        ArchitecturalModules.addDetailedBuilding(
            mb = mb,
            colliders = colliders,
            cx = 26.5f, cz = -24.5f,
            width = 16.5f, depth = 12.5f,
            floors = 2, floorHeight = 3.5f,
            yawDeg = 0f,
            wallMat = MaterialType.CONCRETE,
            wallColor = Palette.CONCRETE_SAND,
            trimColor = Palette.CONCRETE_DARK,
            accentColor = Palette.OLIVE_DRAB,
            hasEntrancePortico = true
        )

        // Static Command Staff Patrol Vehicles in HQ Officer Parking
        VehicleAndPropModules.addArmoredPatrolVehicle(mb, colliders, -22.2f, -7.8f, 0f, Palette.OLIVE_DRAB)
        VehicleAndPropModules.addArmoredPatrolVehicle(mb, colliders, 22.2f, -7.8f, 0f, Palette.KHAKI_SAND)
        VehicleAndPropModules.addArmoredPatrolVehicle(mb, colliders, 29.0f, -7.8f, 0f, Palette.OLIVE_DRAB)

        return mb.buildAndUpload()
    }
}
