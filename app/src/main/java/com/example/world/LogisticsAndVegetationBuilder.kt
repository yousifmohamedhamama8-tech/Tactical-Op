package com.example.world

import com.example.engine.AABB
import com.example.engine.LodTier
import com.example.engine.MaterialType
import com.example.engine.MeshBuilder
import com.example.engine.SectorRenderChunk

/**
 * Phase 10 Additive Environment Builder:
 * 1. New Supply & Food Storage Complex placed cleanly beside the existing Medical Clinic (64, 67)
 *    and Base Canteen (102, 67) at (cx = 34, cz = 74), directly connected to South Cross Avenue (Z = 48)
 *    with a covered loading/unloading dock, pallets, crates, shelves, parked forklifts, and logistics loop.
 * 2. Natural Base Vegetation & Landscape Variation (trees, bush clusters, desert scrub, ground texture
 *    variation) placed strictly in empty outdoor areas without blocking roads, doorways, checkpoints, or routes.
 *
 * STRICT PRESERVATION: Does not move, modify, or remove any existing Phase 01-09 building or road.
 */
object LogisticsAndVegetationBuilder {

    const val STORAGE_CX = 34.0f
    const val STORAGE_CZ = 74.0f

    fun buildSupplyStorageAndVegetationChunk(
        colliders: MutableList<AABB>,
        doors: MutableList<InteractiveDoor>,
        floorZones: MutableList<EnterableFloorZone>
    ): SectorRenderChunk {
        val mb = MeshBuilder("phase10_supply_storage_and_vegetation")

        // =========================================================================
        // 1. SUPPLY & FOOD STORAGE COMPLEX (BESIDE HOSPITAL & CANTEEN, CONNECTED TO Z=48)
        // =========================================================================
        // Paved reinforced concrete logistics apron & internal loop road connecting cleanly into South Cross Ave (Z=48)
        mb.addGroundQuad(34f, 0.042f, 75f, 30f, 44f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 6f)
        // North entry/exit connector asphalt throat joining South Cross Avenue (Z = 48..56)
        mb.addGroundQuad(34f, 0.052f, 54.5f, 22f, 9f, MaterialType.ASPHALT, Palette.ASPHALT_ROAD[0], Palette.ASPHALT_ROAD[1], Palette.ASPHALT_ROAD[2], 0f, 5f)
        // Painted loading bays (Bay 1: X=30, Bay 2: X=38 at Z=61.5) & 3 External Waiting Bays (Z=91)
        for (bx in floatArrayOf(30f, 38f)) {
            mb.addGroundQuad(bx, 0.078f, 61.5f, 4.4f, 7.6f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)
            mb.addGroundQuad(bx, 0.082f, 61.5f, 3.8f, 7.0f, MaterialType.CONCRETE_PAVED, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 2f, LodTier.DETAIL)
        }
        for (wx in floatArrayOf(25f, 33f, 41f)) {
            mb.addGroundQuad(wx, 0.078f, 91.0f, 4.4f, 8.0f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)
            mb.addGroundQuad(wx, 0.082f, 91.0f, 3.8f, 7.4f, MaterialType.ASPHALT, Palette.ASPHALT_AGED[0], Palette.ASPHALT_AGED[1], Palette.ASPHALT_AGED[2], 0f, 2f, LodTier.DETAIL)
        }

        // Main Supply & Food Storage Warehouse Building (X: 26..42, Z: 67..81, facing North toward loading dock)
        ArchitecturalModules.addDetailedBuilding(
            mb = mb,
            colliders = colliders,
            cx = STORAGE_CX,
            cz = STORAGE_CZ,
            width = 16f,
            depth = 14f,
            floors = 1,
            floorHeight = 5.0f,
            yawDeg = 180f,
            wallMat = MaterialType.CMU_BLOCK,
            wallColor = Palette.CONCRETE_SAND,
            trimColor = Palette.CONCRETE_DARK,
            accentColor = Palette.OLIVE_DRAB,
            hasEntrancePortico = false,
            interiorType = BuildingInteriorType.NONE,
            buildingId = "supply_food_storage",
            buildingLabel = "SUPPLY & FOOD STORAGE",
            doors = doors,
            floorZones = floorZones
        )

        // Covered North Loading/Unloading Dock Canopy & Raised Dock Deck (Z: 64.6..67.0)
        mb.addBox(STORAGE_CX, 0.04f, 65.8f, 15.6f, 0.85f, 2.4f, MaterialType.CONCRETE, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], 0f, 3f)
        mb.addBox(STORAGE_CX, 0.88f, 64.65f, 15.6f, 0.14f, 0.18f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)
        // Overhead steel dock awning + support pillars + warm dock lamps
        mb.addBox(STORAGE_CX, 4.35f, 65.2f, 16.4f, 0.24f, 3.8f, MaterialType.METAL_CORRUGATED, Palette.HANGAR_ROOF[0], Palette.HANGAR_ROOF[1], Palette.HANGAR_ROOF[2], 0f, 3f)
        for (px in floatArrayOf(26.4f, 34.0f, 41.6f)) {
            mb.addBox(px, 0.85f, 64.7f, 0.28f, 3.5f, 0.28f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f, LodTier.DETAIL)
        }
        for (lx in floatArrayOf(29.5f, 38.5f)) {
            mb.addBox(lx, 4.24f, 65.2f, 1.8f, 0.08f, 0.34f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], 0f, 1f, LodTier.DETAIL)
        }
        // Dual heavy roll-up loading bay shutter doors on warehouse north face
        for (dx in floatArrayOf(30.0f, 38.0f)) {
            mb.addBox(dx, 0.90f, 66.92f, 3.8f, 3.2f, 0.16f, MaterialType.METAL_CORRUGATED, Palette.HANGAR_STEEL[0], Palette.HANGAR_STEEL[1], Palette.HANGAR_STEEL[2], 0f, 2f)
        }
        // Warehouse dock collider (matches raised platform cleanly without overlapping loading bays at Z=61.5)
        colliders.add(AABB(25.8f, 0f, 64.4f, 42.2f, 4.6f, 67.2f))

        // Exterior Storage Shelves, Stacked Supply Crates & Food Pallets along Dock Deck & East Side Apron
        addSupplyPalletStack(mb, 27.6f, 0.88f, 65.6f, oliveAccent = true)
        addSupplyPalletStack(mb, 33.8f, 0.88f, 65.6f, oliveAccent = false)
        addSupplyPalletStack(mb, 40.2f, 0.88f, 65.6f, oliveAccent = true)
        // Side heavy storage rack & pallets along East wall (X = 43.2, Z = 70..78)
        for (rz in floatArrayOf(70.5f, 74.0f, 77.5f)) {
            addSupplyPalletStack(mb, 43.2f, 0.04f, rz, oliveAccent = (rz > 72f))
        }
        colliders.add(AABB(42.2f, 0f, 69.2f, 44.4f, 2.2f, 79.0f))

        // Two Detailed Parked Yellow Military Forklifts flanking the Loading Dock (X = 24.0, Z = 67.5 & X = 44.2, Z = 65.5)
        addMilitaryForklift(mb, colliders, cx = 24.0f, cz = 68.5f, yawDeg = 180f)
        addMilitaryForklift(mb, colliders, cx = 44.5f, cz = 64.5f, yawDeg = -135f)

        // Troop Transport Waiting Area Shelter Bench (West of Parade / East of Barracks at X = -33, Z = 36)
        mb.addGroundQuad(-24f, 0.045f, 34f, 24f, 9f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 4f)
        mb.addBox(-34f, 0.04f, 37.5f, 6.4f, 0.14f, 2.4f, MaterialType.CONCRETE, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], 0f, 2f)
        mb.addBox(-34f, 2.65f, 37.5f, 6.8f, 0.18f, 2.8f, MaterialType.METAL_CORRUGATED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 2f)
        for (sx in floatArrayOf(-37.0f, -31.0f)) {
            mb.addBox(sx, 0.16f, 38.4f, 0.18f, 2.5f, 0.18f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
        }
        mb.addBox(-34f, 0.52f, 37.8f, 5.4f, 0.10f, 0.52f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1.5f, LodTier.DETAIL)
        colliders.add(AABB(-37.5f, 0f, 36.2f, -30.5f, 2.8f, 38.8f))

        // =========================================================================
        // 2. PHASE 10 IMPROVED BASE LANDSCAPE, TREES, BUSH CLUSTERS & DESERT VEGETATION
        // Strictly placed in open outdoor margins — ZERO overlap with roads, doors, or vehicle lanes!
        // =========================================================================
        // Subtle natural ground variation patches (gravel/sand/steppe grass blends in open base corners)
        val groundPatches = listOf(
            QuadPatch(-24f, 66f, 14f, 16f, isGrass = true),
            QuadPatch(-24f, 94f, 16f, 14f, isGrass = true),
            QuadPatch(16f, 102f, 10f, 12f, isGrass = true),
            QuadPatch(124f, 70f, 10f, 24f, isGrass = false),
            QuadPatch(-124f, -32f, 10f, 18f, isGrass = false),
            QuadPatch(32f, -24f, 14f, 16f, isGrass = true),
            QuadPatch(-32f, -24f, 14f, 16f, isGrass = true),
            QuadPatch(-124f, 78f, 10f, 26f, isGrass = false)
        )
        for (gp in groundPatches) {
            val col = if (gp.isGrass) Palette.GRASS_MILITARY else Palette.EARTH_DARK
            val mat = if (gp.isGrass) MaterialType.FOLIAGE else MaterialType.TERRAIN_GROUND
            mb.addGroundQuad(gp.x, 0.038f, gp.z, gp.w, gp.d, mat, col[0], col[1], col[2], 0f, 5f)
        }

        // Realistic Trees & Shade Palms/Cypresses along open landscaped margins & courtyard flanks
        val interiorTrees = listOf(
            // HQ & Parade Lawn Flanks (open grass well clear of roads & HQ portico)
            TreeSpot(-33f, -24f, 1.05f, cypress = true),
            TreeSpot(-28f, -12f, 0.95f, cypress = false),
            TreeSpot(33f, -24f, 1.05f, cypress = true),
            TreeSpot(28f, -12f, 0.95f, cypress = false),
            // Main Entrance East/West Landscaped Greenbelts (between X=±15 and Supply/Training)
            TreeSpot(-22f, 64f, 1.08f, cypress = false),
            TreeSpot(-26f, 76f, 0.96f, cypress = true),
            TreeSpot(-22f, 90f, 1.05f, cypress = false),
            TreeSpot(-28f, 102f, 1.00f, cypress = true),
            TreeSpot(16.5f, 68f, 0.96f, cypress = false),
            TreeSpot(16.5f, 84f, 1.02f, cypress = true),
            TreeSpot(16.5f, 100f, 0.94f, cypress = false),
            // Beside Supply Storage, Hospital & Canteen open east/south margins
            TreeSpot(48.5f, 76f, 0.92f, cypress = true),
            TreeSpot(123f, 60f, 1.06f, cypress = false),
            TreeSpot(123f, 75f, 0.98f, cypress = true),
            TreeSpot(123f, 92f, 1.02f, cypress = false),
            // Training Area Outer Perimeter Corners (strictly clear of track & obstacles)
            TreeSpot(-124f, 58f, 1.04f, cypress = false),
            TreeSpot(-124f, 78f, 0.96f, cypress = true),
            TreeSpot(-124f, 98f, 1.08f, cypress = false),
            TreeSpot(-48f, 102f, 0.98f, cypress = true),
            // Barracks North/West Outer Greenbelt (well clear of all barracks walls & doors!)
            TreeSpot(-124f, -28f, 1.02f, cypress = false),
            TreeSpot(-124f, -8f, 0.94f, cypress = true),
            TreeSpot(-124f, 24f, 1.04f, cypress = false),
            // North Perimeter & Air Defense Margin
            TreeSpot(-34f, -104f, 1.05f, cypress = true),
            TreeSpot(34f, -104f, 1.05f, cypress = true)
        )
        for (t in interiorTrees) {
            ArchitecturalModules.addTree(mb, t.x, t.z, t.scale, t.cypress)
            // Compact bush cluster around base of each shade tree for rich organic grounding
            addDesertBushCluster(mb, t.x + 1.3f, t.z + 0.9f, scale = 0.72f * t.scale)
        }

        // Low Desert Shrubs, Hedge Clusters & Arid Scrub Tufts in open corners & along outer fence margins
        val bushClusters = listOf(
            -19f to 58f, -31f to 62f, -19f to 96f, -35f to 105f,
            19f to 58f, 19f to 105f, 47f to 85f, 124f to 54f,
            124f to 84f, 124f to 104f, -124f to 40f, -124f to 66f,
            -124f to 106f, -36f to -30f, 36f to -30f, -22f to -104f,
            22f to -104f, -118f to -106f, 120f to -40f,
            // Outer desert approach flanking bushes (well outside road shoulders X = ±16..±28)
            -22f to 148f, 22f to 156f, -25f to 192f, 25f to 206f, -22f to 244f, 24f to 258f
        )
        for ((idx, pt) in bushClusters.withIndex()) {
            addDesertBushCluster(mb, pt.first, pt.second, scale = 0.85f + (idx % 3) * 0.18f)
        }

        return mb.buildAndUpload()
    }

    private fun addSupplyPalletStack(mb: MeshBuilder, cx: Float, baseY: Float, cz: Float, oliveAccent: Boolean) {
        // Wooden shipping pallet base
        mb.addBox(cx, baseY, cz, 1.55f, 0.14f, 1.35f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1.5f, LodTier.DETAIL)
        // Lower supply crates (wood & olive sealed supply boxes)
        val c1 = if (oliveAccent) Palette.OLIVE_DRAB else Palette.WOOD_OBSTACLE
        mb.addBox(cx - 0.36f, baseY + 0.14f, cz, 0.68f, 0.68f, 1.12f, MaterialType.WOOD_TRAINING, c1[0], c1[1], c1[2], 0f, 1.5f, LodTier.DETAIL)
        mb.addBox(cx + 0.36f, baseY + 0.14f, cz, 0.68f, 0.68f, 1.12f, MaterialType.METAL_PAINTED, Palette.KHAKI_SAND[0], Palette.KHAKI_SAND[1], Palette.KHAKI_SAND[2], 0f, 1.5f, LodTier.DETAIL)
        // Upper stacked food ration carton
        mb.addBox(cx - 0.08f, baseY + 0.82f, cz, 0.96f, 0.52f, 0.88f, MaterialType.CMU_BLOCK, Palette.CONCRETE_SAND[0], Palette.CONCRETE_SAND[1], Palette.CONCRETE_SAND[2], 0f, 1.5f, LodTier.DETAIL)
    }

    private fun addMilitaryForklift(mb: MeshBuilder, colliders: MutableList<AABB>, cx: Float, cz: Float, yawDeg: Float) {
        // Compact industrial yellow military warehouse forklift (chassis, counterweight, mast, forks, ROPS cage)
        mb.addBox(cx, 0.24f, cz, 1.25f, 0.82f, 1.95f, MaterialType.METAL_PAINTED, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], yawDeg, 1.5f, LodTier.DETAIL)
        // Overhead roll cage canopy
        mb.addBox(cx, 1.98f, cz, 1.18f, 0.08f, 1.35f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(cx, 1.06f, cz - 0.55f, 1.12f, 0.92f, 0.10f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
        // Vertical lift mast & steel fork tines
        mb.addBox(cx, 0.22f, cz + 1.05f, 0.78f, 2.35f, 0.16f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1.5f, LodTier.DETAIL)
        mb.addBox(cx - 0.26f, 0.16f, cz + 1.55f, 0.12f, 0.06f, 1.05f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(cx + 0.26f, 0.16f, cz + 1.55f, 0.12f, 0.06f, 1.05f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1f, LodTier.DETAIL)
        colliders.add(AABB(cx - 1.0f, 0f, cz - 1.3f, cx + 1.0f, 2.4f, cz + 1.4f))
    }

    private fun addDesertBushCluster(mb: MeshBuilder, cx: Float, cz: Float, scale: Float) {
        val g1 = floatArrayOf(0.24f, 0.34f, 0.19f)
        val g2 = floatArrayOf(0.32f, 0.42f, 0.24f)
        mb.addDome(cx, 0.02f, cz, 0.92f * scale, 0.62f * scale, 0.88f * scale, 4, 7, MaterialType.FOLIAGE, g1[0], g1[1], g1[2], LodTier.DETAIL)
        mb.addDome(cx + 0.55f * scale, 0.02f, cz - 0.35f * scale, 0.65f * scale, 0.48f * scale, 0.64f * scale, 4, 6, MaterialType.FOLIAGE, g2[0], g2[1], g2[2], LodTier.DETAIL)
        mb.addDome(cx - 0.48f * scale, 0.02f, cz + 0.32f * scale, 0.58f * scale, 0.42f * scale, 0.55f * scale, 4, 6, MaterialType.FOLIAGE, g2[0] * 0.92f, g2[1] * 0.96f, g2[2] * 0.85f, LodTier.DETAIL)
    }

    private data class QuadPatch(val x: Float, val z: Float, val w: Float, val d: Float, val isGrass: Boolean)
    private data class TreeSpot(val x: Float, val z: Float, val scale: Float, val cypress: Boolean)
}
