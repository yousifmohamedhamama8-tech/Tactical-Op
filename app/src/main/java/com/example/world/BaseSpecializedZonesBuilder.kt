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
 * Builds the remaining six specialized military base sectors:
 * - Area D: Soldiers' Accommodation (Barracks & Recreation Courtyard)
 * - Area F: Vehicle Garage & Maintenance Hangar Complex
 * - Area G: Air Defense Unit Zone (Separate fenced zone, Radar Tower, Radome, Static Display Units)
 * - Area H: Ballistic Missile Unit Zone (Separate high-security zone, High-Bay Hangars, Static Heavy Transporters)
 * - Area I: Training Area (Running Track, Obstacle Course, Drill Hall)
 * - Area J: Additional Support Facilities (Medical Clinic, Canteen, Water Tower, Substation, Non-interactive Fuel Tanks, Sheds)
 */
object BaseSpecializedZonesBuilder {

    // Part 6: Military Cafeteria (Restaurant) architectural roof & terrace pavilion constants
    const val CAFETERIA_CX = 108f
    const val CAFETERIA_CZ = 70f
    const val CAFETERIA_WIDTH = 44f
    const val CAFETERIA_DEPTH = 22f
    const val CAFETERIA_ROOF_BASE_Y = 4.92f
    const val CAFETERIA_ROOF_PEAK_Y = 7.34f
    const val CAFETERIA_ROOF_OVERHANG_WIDTH = 45.6f
    const val CAFETERIA_ROOF_OVERHANG_DEPTH = 23.6f
    val CAFETERIA_OUTDOOR_CANOPY_XS: FloatArray = floatArrayOf(96f, 120f)
    const val CAFETERIA_OUTDOOR_CANOPY_Z = 56.6f
    const val CAFETERIA_OUTDOOR_CANOPY_ROOF_Y = 3.28f

    /**
     * AREA D: Soldiers' Accommodation (4 Multi-Story Barracks + Courtyard + Basketball Court).
     */
    fun buildBarracksChunk(
        colliders: MutableList<AABB>,
        doors: MutableList<InteractiveDoor>,
        floorZones: MutableList<EnterableFloorZone>
    ): SectorRenderChunk {
        val mb = MeshBuilder("area_d_barracks")

        // Paved barracks compound walkway network & landscaped courtyard grass
        mb.addGroundQuad(-86f, 0.035f, 3f, 70f, 72f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 6f)
        mb.addGroundQuad(-86f, 0.055f, 3f, 24f, 44f, MaterialType.FOLIAGE, Palette.GRASS_MILITARY[0], Palette.GRASS_MILITARY[1], Palette.GRASS_MILITARY[2], 0f, 5f)
        // Central connecting pedestrian walkway
        mb.addGroundQuad(-86f, 0.07f, 3f, 4.2f, 66f, MaterialType.CONCRETE_PAVED, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], 0f, 3f)
        mb.addGroundQuad(-86f, 0.07f, 3f, 64f, 4.2f, MaterialType.CONCRETE_PAVED, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], 0f, 3f)

        // 5 Full-Size 2-Story Primary Military Squad Barracks (barracks_1..5: 28.0m x 12.6m, 21 physical beds + 21 lockers each!)
        val primarySquadBarracks = listOf(
            Triple(-105f, -15f, 0f) to Triple("barracks_1", "BARRACKS 01 · INFANTRY", Palette.OLIVE_DRAB),
            Triple(-67f, -15f, 0f) to Triple("barracks_2", "BARRACKS 02 · SPECIAL FORCES", Palette.OLIVE_DRAB),
            Triple(-105f, 22f, 180f) to Triple("barracks_3", "BARRACKS 03 · COMBAT DIVERS", Palette.OLIVE_DRAB),
            Triple(-67f, 22f, 180f) to Triple("barracks_4", "BARRACKS 04 · SHOOTING SQUAD", Palette.OLIVE_DRAB),
            Triple(-105f, -35.2f, 0f) to Triple("barracks_5", "BARRACKS 05 · ENDURANCE SQUAD", Palette.OLIVE_DRAB)
        )
        for ((pos, meta) in primarySquadBarracks) {
            val (bx, bz, yaw) = pos
            val (bId, bLabel, accent) = meta
            ArchitecturalModules.addDetailedBuilding(
                mb = mb,
                colliders = colliders,
                cx = bx, cz = bz,
                width = 28f, depth = 12.6f,
                floors = 2, floorHeight = 3.25f,
                yawDeg = yaw,
                wallMat = MaterialType.CMU_BLOCK,
                wallColor = Palette.CONCRETE_SAND,
                trimColor = Palette.CONCRETE_MID,
                accentColor = accent,
                hasBalconyWalkway = true,
                hasEntrancePortico = true,
                interiorType = BuildingInteriorType.BARRACKS,
                buildingId = bId,
                buildingLabel = bLabel,
                doors = doors,
                floorZones = floorZones
            )
        }

        // Dedicated Support Unit Barracks Annexes (barracks_6..barracks_10) preserved intact
        val dedicatedUnitAnnexes = listOf(
            Triple(-67f, -35.2f, 0f) to Triple("barracks_6", "MAINTENANCE BARRACKS", Palette.STEEL_GALV),
            Triple(-105f, 36.5f, 180f) to Triple("barracks_7", "MEDICAL BARRACKS", Palette.CONCRETE_LIGHT),
            Triple(-67f, 36.5f, 180f) to Triple("barracks_8", "KITCHEN BARRACKS", Palette.MARKING_YELLOW),
            Triple(-130.0f, 3.5f, 90f) to Triple("barracks_9", "NIGHT SECURITY BARRACKS", Palette.OLIVE_DARK),
            Triple(-130.0f, -19.0f, 90f) to Triple("barracks_10", "BALLISTIC UNIT BARRACKS", Palette.HAZARD_RED)
        )
        for ((pose, meta) in dedicatedUnitAnnexes) {
            val (bx, bz, yaw) = pose
            val (bId, bLabel, accent) = meta
            ArchitecturalModules.addDetailedBuilding(
                mb = mb,
                colliders = colliders,
                cx = bx, cz = bz,
                width = 18f, depth = 8.5f,
                floors = 1, floorHeight = 3.4f,
                yawDeg = yaw,
                wallMat = MaterialType.CMU_BLOCK,
                wallColor = Palette.CONCRETE_SAND,
                trimColor = Palette.CONCRETE_MID,
                accentColor = accent,
                hasBalconyWalkway = false,
                hasEntrancePortico = true,
                interiorType = BuildingInteriorType.BARRACKS,
                buildingId = bId,
                buildingLabel = bLabel,
                doors = doors,
                floorZones = floorZones
            )
        }

        // Phase 05: Covered Barracks Armory / Weapon Storage Counter & Rack Bay (North Walkway X=-86, Z=-19.5)
        // Accessible open-front handover counter + organized steel storage racks for Nightly Base Routine Stage B
        val armX = -86f
        val armZ = -19.5f
        // Raised concrete plinth + rear steel wall + side windbreaks + cantilevered roof shelter
        mb.addBox(armX, 0.04f, armZ, 7.6f, 0.14f, 4.0f, MaterialType.CONCRETE_PAVED, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], 0f, 3f)
        mb.addBox(armX, 0.18f, armZ - 1.85f, 7.4f, 3.0f, 0.24f, MaterialType.CMU_BLOCK, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 3f)
        for (sx in floatArrayOf(-3.6f, 3.6f)) {
            mb.addBox(armX + sx, 0.18f, armZ - 0.1f, 0.24f, 3.0f, 3.5f, MaterialType.CMU_BLOCK, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], 0f, 2f)
        }
        mb.addBox(armX, 3.18f, armZ + 0.15f, 8.0f, 0.26f, 4.6f, MaterialType.METAL_CORRUGATED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 3f, skipBottom = false)
        // Yellow tactical armory header stripe & illuminated overhead strip
        mb.addBox(armX, 3.02f, armZ + 2.38f, 6.2f, 0.22f, 0.12f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)
        mb.addBox(armX, 3.06f, armZ + 0.55f, 4.8f, 0.08f, 0.20f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], 0f, 1f, LodTier.DETAIL, skipBottom = false)
        // Handover Counter Desk along front edge (open standing walkway at Z = -16.8..-17.5)
        mb.addBox(armX, 0.18f, armZ + 1.05f, 6.2f, 0.96f, 0.68f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2.5f)
        mb.addBox(armX, 1.14f, armZ + 1.05f, 6.4f, 0.08f, 0.82f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 2f, LodTier.DETAIL)
        // Three Organized Multi-Slot Steel Weapon Storage Racks mounted against the rear armory wall
        for (rx in floatArrayOf(-2.2f, 0f, 2.2f)) {
            val wx = armX + rx
            val wz = armZ - 1.38f
            mb.addBox(wx, 0.18f, wz, 1.85f, 0.12f, 0.56f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f, LodTier.DETAIL)
            mb.addBox(wx - 0.85f, 0.30f, wz, 0.10f, 1.65f, 0.44f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(wx + 0.85f, 0.30f, wz, 0.10f, 1.65f, 0.44f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(wx, 1.15f, wz - 0.08f, 1.72f, 0.10f, 0.18f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1.5f, LodTier.DETAIL)
            mb.addBox(wx, 1.86f, wz - 0.08f, 1.72f, 0.10f, 0.22f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1.5f, LodTier.DETAIL)
        }
        // Solid collider covering the armory structure & counter (leaves Z >= -17.6 clear for handover line)
        colliders.add(AABB(armX - 3.9f, 0f, armZ - 2.1f, armX + 3.9f, 3.5f, armZ + 1.55f))

        // Courtyard benches under shade pergola (for resting soldiers & player seating)
        mb.addBox(-86f, 0.45f, -8.8f, 2.6f, 0.12f, 0.52f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1.5f, LodTier.DETAIL)
        mb.addBox(-86f, 0.45f, -11.2f, 2.6f, 0.12f, 0.52f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1.5f, LodTier.DETAIL)

        // Recreational Area: Outdoor Basketball Court + Hoops + Benches + Shade Pergola
        mb.addGroundQuad(-86f, 0.075f, 14f, 15f, 22f, MaterialType.ASPHALT, 0.25f, 0.34f, 0.29f, 0f, 4f)
        mb.addGroundQuad(-86f, 0.085f, 14f, 13.8f, 0.16f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)
        // Dual basketball standards
        for (hz in floatArrayOf(4.2f, 23.8f)) {
            mb.addCylinderY(-86f, 0f, hz, 0.10f, 0.09f, 3.4f, 8, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], LodTier.DETAIL)
            mb.addBox(-86f, 2.95f, hz + (if (hz < 14f) 0.45f else -0.45f), 1.8f, 1.1f, 0.10f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 1f, LodTier.DETAIL)
        }

        // Upgraded Permanent Pitched Shade Pavilion & Benches in north barracks courtyard
        mb.addBox(-86f, 2.75f, -10f, 8.2f, 0.20f, 5.2f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 2f, LodTier.DETAIL, skipBottom = false)
        mb.addBox(-86f, 2.95f, -10f, 7.2f, 0.24f, 4.0f, MaterialType.METAL_CORRUGATED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, LodTier.DETAIL, skipBottom = false)
        mb.addBox(-86f, 3.19f, -10f, 6.2f, 0.20f, 2.4f, MaterialType.METAL_CORRUGATED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2f, LodTier.DETAIL, skipBottom = false)
        mb.addBox(-86f, 2.68f, -10f, 2.6f, 0.08f, 0.34f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], 0f, 1f, LodTier.DETAIL, skipBottom = false)
        for (px in floatArrayOf(-89.4f, -82.6f)) {
            for (pz in floatArrayOf(-12.1f, -7.9f)) {
                mb.addBox(px, 0f, pz, 0.24f, 2.75f, 0.24f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
            }
        }
        for (bz in floatArrayOf(-11.1f, -8.9f)) {
            mb.addBox(-86f, 0.42f, bz, 4.4f, 0.10f, 0.48f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1.5f, LodTier.DETAIL)
        }
        // Courtyard Trees & Walk Lamps
        for ((tx, tz) in listOf(-94f to -4f, -78f to -4f, -94f to 10f, -78f to 10f, -118f to 3f)) {
            ArchitecturalModules.addTree(mb, tx, tz, 0.95f, cypress = false)
        }
        ArchitecturalModules.addStreetlight(mb, -83f, -2f, -90f, 6.4f)
        ArchitecturalModules.addStreetlight(mb, -89f, 16f, 90f, 6.4f)

        return mb.buildAndUpload()
    }

    /**
     * AREA F: Vehicle Garage, Maintenance Hangar, Workshop, Storage & Motor Pool Apron.
     */
    fun buildVehicleGarageChunk(
        colliders: MutableList<AABB>,
        doors: MutableList<InteractiveDoor>,
        floorZones: MutableList<EnterableFloorZone>,
        stations: MutableList<InteractiveStation>
    ): SectorRenderChunk {
        val mb = MeshBuilder("area_f_vehicle_garage")

        // Vast Reinforced Concrete Heavy-Vehicle Service Apron
        mb.addGroundQuad(88f, 0.04f, 3f, 72f, 72f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 6f)

        // Massive 4-Bay Arched Vehicle Maintenance Hangar (Facing West toward internal road for wide vehicle turning)
        ArchitecturalModules.addIndustrialHangar(
            mb = mb,
            colliders = colliders,
            cx = 104f, cz = -10f,
            width = 38f, depth = 22f,
            wallHeight = 7.4f, archRise = 3.2f,
            bayDoorCount = 4,
            yawDeg = -90f,
            wallColor = Palette.HANGAR_STEEL,
            roofColor = Palette.HANGAR_ROOF,
            accentColor = Palette.OLIVE_DRAB,
            openFirstBay = true
        )

        // Adjacent Maintenance Workshop & Spare Parts Storage Building (Enterable Workshop Interior!)
        ArchitecturalModules.addDetailedBuilding(
            mb = mb,
            colliders = colliders,
            cx = 104f, cz = 24f,
            width = 24f, depth = 14f,
            floors = 1, floorHeight = 4.6f,
            yawDeg = 180f,
            wallMat = MaterialType.METAL_CORRUGATED,
            wallColor = Palette.HANGAR_STEEL,
            trimColor = Palette.STEEL_DARK,
            accentColor = Palette.MARKING_YELLOW,
            hasEntrancePortico = true,
            interiorType = BuildingInteriorType.MAINTENANCE_WORKSHOP,
            buildingId = "maint_workshop",
            buildingLabel = "MAINT WORKSHOP",
            doors = doors,
            floorZones = floorZones,
            stations = stations
        )

        // Parts Shipping Containers / Storage Sheds along South-East edge
        for (i in 0..2) {
            val sx = 68f + i * 7.8f
            val col = if (i == 1) Palette.KHAKI_SAND else Palette.OLIVE_DARK
            mb.addBox(sx, 0f, 31f, 6.2f, 2.7f, 2.6f, MaterialType.METAL_CORRUGATED, col[0], col[1], col[2], 0f, 2.2f)
            colliders.add(AABB(sx - 3.2f, 0f, 29.6f, sx + 3.2f, 2.8f, 32.4f))
        }

        // Painted Heavy-Vehicle Parking Bays + Oil Drainage Trench Grates
        for (i in 0..4) {
            val pz = -26f + i * 9.5f
            mb.addGroundQuad(66f, 0.08f, pz, 11.5f, 0.22f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)
        }
        // Service trench drainage grates in front of hangar doors
        mb.addGroundQuad(89f, 0.07f, -10f, 0.9f, 34f, MaterialType.METAL_CORRUGATED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f, LodTier.DETAIL)

        // Static Parked Military Fleet Vehicles in Motor Pool
        VehicleAndPropModules.addMilitaryUtilityTruck(mb, colliders, 66f, -21.2f, 90f, Palette.OLIVE_DRAB)
        VehicleAndPropModules.addMilitaryUtilityTruck(mb, colliders, 66f, -11.7f, 90f, Palette.KHAKI_SAND)
        VehicleAndPropModules.addMilitaryUtilityTruck(mb, colliders, 66f, -2.2f, 90f, Palette.OLIVE_DRAB)
        VehicleAndPropModules.addArmoredPatrolVehicle(mb, colliders, 66f, 7.2f, 90f, Palette.OLIVE_DARK)

        // Phase 03: Active Exterior Vehicle Inspection & Maintenance Bays in front of Hangar (X = 83..88)
        addExteriorMaintenanceBay(mb, colliders, stations, bayId = "service_bay_1", bayLabel = "SERVICE BAY 01 · M-600", cx = 84.5f, cz = -18.5f)
        addExteriorMaintenanceBay(mb, colliders, stations, bayId = "service_bay_2", bayLabel = "SERVICE BAY 02 · PATROL 4x4", cx = 84.5f, cz = 1.5f)

        // Industrial Apron Floodlights & Protective Bollards
        ArchitecturalModules.addStreetlight(mb, 58f, -28f, 90f, 9.2f)
        ArchitecturalModules.addStreetlight(mb, 58f, 18f, 90f, 9.2f)
        for (bz in listOf(-28f, -19f, -10f, -1f, 8f)) {
            ArchitecturalModules.addBollard(mb, 91.5f, bz)
        }

        return mb.buildAndUpload()
    }

    private fun addExteriorMaintenanceBay(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        stations: MutableList<InteractiveStation>,
        bayId: String,
        bayLabel: String,
        cx: Float,
        cz: Float
    ) {
        // Hazard striped inspection zone pad
        mb.addGroundQuad(cx, 0.082f, cz, 7.4f, 5.2f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)
        mb.addGroundQuad(cx, 0.086f, cz, 6.8f, 4.6f, MaterialType.CONCRETE_PAVED, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 2f, LodTier.DETAIL)

        // Parked vehicle under inspection (facing West, with raised open engine hood prop)
        VehicleAndPropModules.addMilitaryUtilityTruck(mb, colliders, cx + 0.6f, cz, -90f, Palette.OLIVE_DRAB)
        // Raised open steel hood panel over engine bay + glowing work light stand
        mb.addBox(cx - 2.3f, 2.35f, cz, 1.15f, 0.12f, 1.85f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 1.5f, LodTier.DETAIL)
        mb.addBox(cx - 2.7f, 1.55f, cz, 0.08f, 0.85f, 0.08f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, LodTier.DETAIL)

        // Red Rolling Mechanic Tool Cart + Spare Wheel Stack + Portable Tripod Work Light
        mb.addBox(cx - 2.2f, 0.06f, cz + 2.15f, 1.25f, 1.05f, 0.68f, MaterialType.METAL_PAINTED, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1.5f, LodTier.DETAIL)
        mb.addCylinderY(cx + 1.8f, 0.06f, cz + 2.2f, 0.55f, 0.55f, 0.42f, 10, MaterialType.ASPHALT, 0.14f, 0.14f, 0.15f, LodTier.DETAIL)
        mb.addCylinderY(cx + 1.8f, 0.48f, cz + 2.2f, 0.55f, 0.55f, 0.42f, 10, MaterialType.ASPHALT, 0.14f, 0.14f, 0.15f, LodTier.DETAIL)
        mb.addCylinderY(cx - 3.2f, 0.06f, cz - 1.9f, 0.05f, 0.05f, 1.95f, 6, MaterialType.METAL_PAINTED, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], LodTier.DETAIL)
        mb.addBox(cx - 3.2f, 1.95f, cz - 1.9f, 0.42f, 0.24f, 0.24f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_COOL[0], Palette.LAMP_COOL[1], Palette.LAMP_COOL[2], 0f, 1f, LodTier.DETAIL)

        stations.add(
            InteractiveStation(
                id = bayId,
                label = bayLabel,
                stationType = StationType.VEHICLE_MAINTENANCE,
                interactX = cx - 3.2f,
                interactY = 0.06f,
                interactZ = cz + 0.8f,
                seatX = cx - 3.2f,
                seatY = 0.06f,
                seatZ = cz + 0.8f,
                seatYawDeg = 90f,
                buildingId = "motor_pool"
            )
        )
    }

    /**
     * AREA G: Air Defense Unit Zone (Separate Fenced NW Sub-Compound, Radar Tower, Radome,
     * Dedicated Ops Admin Building, Equipment Hangar, Static Fictional Air-Defense Vehicle Displays).
     */
    fun buildAirDefenseChunk(
        colliders: MutableList<AABB>,
        doors: MutableList<InteractiveDoor>,
        floorZones: MutableList<EnterableFloorZone>,
        stations: MutableList<InteractiveStation>
    ): SectorRenderChunk {
        val mb = MeshBuilder("area_g_air_defense_zone")

        // Concrete & Gravel Compound Apron
        mb.addGroundQuad(-84f, 0.035f, -80f, 82f, 58f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 6f)

        // Dedicated Security Fencing Around Entire Air Defense Zone (leaving vehicle entry at X: -76..-64, Z = -51)
        ArchitecturalModules.addSecurityFence(mb, colliders, -125f, -109f, -43f, -109f)
        ArchitecturalModules.addSecurityFence(mb, colliders, -125f, -109f, -125f, -51f)
        ArchitecturalModules.addSecurityFence(mb, colliders, -43f, -109f, -43f, -51f)
        ArchitecturalModules.addSecurityFence(mb, colliders, -125f, -51f, -77f, -51f)
        ArchitecturalModules.addSecurityFence(mb, colliders, -63f, -51f, -43f, -51f)

        // Sub-Zone Entry Guard Kiosk & Striped Barriers
        mb.addBox(-79.5f, 0f, -53.5f, 3.2f, 2.8f, 3.2f, MaterialType.CONCRETE, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], 0f, 2.5f)
        mb.addBox(-79.5f, 1.35f, -53.5f, 3.28f, 1.0f, 3.28f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
        mb.addBox(-79.5f, 2.8f, -53.5f, 3.8f, 0.28f, 3.8f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f)
        ArchitecturalModules.addJerseyBarrier(mb, colliders, -78.5f, -49.2f, 0f, 3.2f, striped = true)
        ArchitecturalModules.addJerseyBarrier(mb, colliders, -61.5f, -49.2f, 0f, 3.2f, striped = true)

        // Dedicated Air Defense Operations & Radar Control Room Building (Enterable — Exterior 100% Preserved!)
        ArchitecturalModules.addDetailedBuilding(
            mb = mb,
            colliders = colliders,
            cx = -56f, cz = -66f,
            width = 18f, depth = 12f,
            floors = 2, floorHeight = 3.3f,
            yawDeg = -90f,
            wallMat = MaterialType.CONCRETE,
            wallColor = Palette.CONCRETE_MID,
            trimColor = Palette.CONCRETE_DARK,
            accentColor = floatArrayOf(0.24f, 0.44f, 0.46f), // Tactical teal-slate zone accent
            hasEntrancePortico = true,
            hasRoofPenthouse = true,
            interiorType = BuildingInteriorType.RADAR_CONTROL_ROOM,
            buildingId = "radar_control_room",
            buildingLabel = "RADAR CONTROL ROOM",
            doors = doors,
            floorZones = floorZones,
            stations = stations
        )

        // Equipment Storage & Calibration Hangar
        ArchitecturalModules.addIndustrialHangar(
            mb = mb,
            colliders = colliders,
            cx = -62f, cz = -95f,
            width = 28f, depth = 17f,
            wallHeight = 6.8f, archRise = 2.8f,
            bayDoorCount = 3,
            yawDeg = 0f,
            wallColor = Palette.HANGAR_STEEL,
            roofColor = Palette.HANGAR_ROOF,
            accentColor = floatArrayOf(0.24f, 0.44f, 0.46f),
            openFirstBay = false
        )

        // Radar-Themed Visual Structures:
        // 1. Elevated Radar Tower Pedestal (animated dish renders at RADAR_TOWER_X/Y/Z)
        VehicleAndPropModules.addRadarTowerBase(mb, colliders, BaseSectorsMetadata.RADAR_TOWER_X, BaseSectorsMetadata.RADAR_TOWER_Z)
        // 2. White Geodesic Fiberglass Radome on Elevated Concrete Plinth
        VehicleAndPropModules.addRadome(mb, colliders, -112f, -64f)

        // Marked Concrete Vehicle Display Pads + 3 Static Fictional 8x8 Air-Defense Display Units
        val unitCoords = listOf(-90f to -96f, -92f to -72f, -104f to -96f)
        for ((ux, uz) in unitCoords) {
            mb.addGroundQuad(ux, 0.08f, uz, 6.2f, 13.0f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 3f, LodTier.DETAIL)
            mb.addGroundQuad(ux, 0.083f, uz, 5.5f, 12.2f, MaterialType.CONCRETE_PAVED, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], 0f, 3f, LodTier.DETAIL)
            VehicleAndPropModules.addFictionalAirDefenseVehicle(mb, colliders, ux, uz, 0f)
        }

        // Zone Perimeter Floodlight Masts
        ArchitecturalModules.addStreetlight(mb, -120f, -102f, 45f, 9.5f)
        ArchitecturalModules.addStreetlight(mb, -48f, -102f, -45f, 9.5f)
        ArchitecturalModules.addStreetlight(mb, -120f, -56f, 135f, 9.5f)

        return mb.buildAndUpload()
    }

    /**
     * AREA H: Ballistic Missile Unit Zone (Separate High-Security NE Compound, 2 Industrial High-Bay Hangars,
     * Dedicated Admin Building, Storage Bunkers, Wide Heavy Apron, Static Fictional 12x12 Heavy Transporters).
     */
    fun buildMissileUnitChunk(
        colliders: MutableList<AABB>,
        doors: MutableList<InteractiveDoor>,
        floorZones: MutableList<EnterableFloorZone>,
        stations: MutableList<InteractiveStation>
    ): SectorRenderChunk {
        val mb = MeshBuilder("area_h_missile_unit_zone")

        // Heavy-Load Reinforced Concrete Staging & Display Apron
        mb.addGroundQuad(84f, 0.035f, -80f, 82f, 58f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 6f)

        // Separate High-Security Perimeter Fence (leaving wide 16m heavy-vehicle entry at X: 62..78, Z = -51)
        ArchitecturalModules.addSecurityFence(mb, colliders, 43f, -109f, 125f, -109f)
        ArchitecturalModules.addSecurityFence(mb, colliders, 43f, -109f, 43f, -51f)
        ArchitecturalModules.addSecurityFence(mb, colliders, 125f, -109f, 125f, -51f)
        ArchitecturalModules.addSecurityFence(mb, colliders, 43f, -51f, 61f, -51f)
        ArchitecturalModules.addSecurityFence(mb, colliders, 79f, -51f, 125f, -51f)

        // Entry Security Kiosk & Heavy Blast Barriers
        mb.addBox(58.5f, 0f, -53.5f, 3.4f, 2.9f, 3.4f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 2.5f)
        mb.addBox(58.5f, 1.4f, -53.5f, 3.48f, 1.0f, 3.48f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
        ArchitecturalModules.addJerseyBarrier(mb, colliders, 60f, -49f, 0f, 3.4f, striped = true)
        ArchitecturalModules.addJerseyBarrier(mb, colliders, 80f, -49f, 0f, 3.4f, striped = true)

        // 2 Massive High-Bay Industrial Hangars (for Heavy Transporter Sheltering)
        ArchitecturalModules.addIndustrialHangar(
            mb = mb,
            colliders = colliders,
            cx = 64f, cz = -96f,
            width = 28f, depth = 19f,
            wallHeight = 9.2f, archRise = 3.6f,
            bayDoorCount = 2,
            yawDeg = 0f,
            wallColor = Palette.CONCRETE_MID,
            roofColor = Palette.HANGAR_ROOF,
            accentColor = Palette.HAZARD_RED,
            openFirstBay = true
        )
        ArchitecturalModules.addIndustrialHangar(
            mb = mb,
            colliders = colliders,
            cx = 102f, cz = -96f,
            width = 28f, depth = 19f,
            wallHeight = 9.2f, archRise = 3.6f,
            bayDoorCount = 2,
            yawDeg = 0f,
            wallColor = Palette.CONCRETE_MID,
            roofColor = Palette.HANGAR_ROOF,
            accentColor = Palette.HAZARD_RED,
            openFirstBay = false
        )

        // Dedicated Unit Administration & Missile Control Room Building (Enterable — Exterior 100% Preserved!)
        ArchitecturalModules.addDetailedBuilding(
            mb = mb,
            colliders = colliders,
            cx = 54f, cz = -66f,
            width = 16f, depth = 11.5f,
            floors = 2, floorHeight = 3.4f,
            yawDeg = 90f,
            wallMat = MaterialType.CONCRETE,
            wallColor = Palette.CONCRETE_MID,
            trimColor = Palette.CONCRETE_DARK,
            accentColor = Palette.HAZARD_RED,
            hasEntrancePortico = true,
            hasRoofPenthouse = true,
            interiorType = BuildingInteriorType.MISSILE_CONTROL_ROOM,
            buildingId = "missile_control_room",
            buildingLabel = "MISSILE CONTROL ROOM",
            doors = doors,
            floorZones = floorZones,
            stations = stations
        )

        // Reinforced Concrete Storage Bunker Facility on Far East Side
        mb.addBox(114f, 0f, -66f, 14f, 4.8f, 18f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 4f)
        mb.addArchedRoof(114f, 4.8f, -66f, 14.4f, 2.2f, 18.2f, 8, MaterialType.CONCRETE, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], 0f)
        // Heavy Steel Blast Door on Bunker West Face
        mb.addBox(106.9f, 0.2f, -66f, 0.35f, 3.6f, 4.6f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, LodTier.DETAIL)
        colliders.add(AABB(106.8f, 0f, -75.2f, 121.2f, 7.2f, -56.8f))

        // Update 11 Part 3: BOTH Pad 01 (X=82, Vehicle A) and Pad 02 (X=94, Vehicle B) now use the matching
        // redesigned 4-compartment rectangular display housing, 4 independent hatches, hydraulic support arms,
        // and larger proportional fictional missile display models rendered dynamically!
        for (tx in floatArrayOf(82f, 94f)) {
            mb.addGroundQuad(tx, 0.08f, -69f, 7.6f, 20.5f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 3f, LodTier.DETAIL)
            mb.addGroundQuad(tx, 0.083f, -69f, 6.8f, 19.6f, MaterialType.CONCRETE_PAVED, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], 0f, 3f, LodTier.DETAIL)
            VehicleAndPropModules.addFictionalMissileTransporter(
                mb = mb,
                colliders = colliders,
                cx = tx,
                cz = -69f,
                yawDeg = 0f,
                includeStaticCanister = false
            )
        }

        // High-Mast Apron Security Lighting
        ArchitecturalModules.addStreetlight(mb, 48f, -104f, 45f, 10.5f)
        ArchitecturalModules.addStreetlight(mb, 120f, -104f, -45f, 10.5f)
        ArchitecturalModules.addStreetlight(mb, 120f, -55f, -135f, 10.5f)

        return mb.buildAndUpload()
    }

    /**
     * AREA I: Training Area (Oval Running Track, Military Obstacle Course, Drill Hall & Calisthenics Pad).
     */
    fun buildTrainingAreaChunk(
        colliders: MutableList<AABB>,
        doors: MutableList<InteractiveDoor>,
        floorZones: MutableList<EnterableFloorZone>
    ): SectorRenderChunk {
        val mb = MeshBuilder("area_i_training_area")

        // Compacted Training Sand/Gravel Field
        mb.addGroundQuad(-86f, 0.03f, 82f, 86f, 54f, MaterialType.TERRAIN_GROUND, 0.62f, 0.56f, 0.44f, 0f, 8f)

        // Update 15 Part 1: Compacted Dirt Connecting Pedestrian Paths linking all 5 separated training facilities
        // East-West Central Dirt Avenue between Obstacle Course (Z<=73.5) and Track/Fitness/Range (Z>=78.5)
        mb.addGroundQuad(-88f, 0.044f, 75.8f, 80f, 3.6f, MaterialType.TERRAIN_GROUND, 0.56f, 0.47f, 0.34f, 0f, 7f)
        // North-South Dirt Path between Running Track (X=-107.5) and Target Range (X=-112.0)
        mb.addGroundQuad(-109.8f, 0.044f, 88.0f, 3.4f, 26f, MaterialType.TERRAIN_GROUND, 0.56f, 0.47f, 0.34f, 0f, 5f)
        // North-South Dirt Path between Running Track (X=-60.5) and Fitness Area (X=-59.5)
        mb.addGroundQuad(-60.0f, 0.044f, 88.0f, 2.2f, 22f, MaterialType.TERRAIN_GROUND, 0.56f, 0.47f, 0.34f, 0f, 5f)

        // 1. FACILITY B — Oval Rubberized Running & Endurance Track
        //    (Center: X = -84, Z = 90; straightHalf = 12m, innerR = 7.0m, outerR = 11.5m -> X: -107.5..-60.5, Z: 78.5..101.5)
        //    100% separated from Swimming Pool, Fitness Pad, and Target Range!
        addOvalRunningTrack(mb, cx = -84f, cz = 90f, straightHalf = 12f, innerR = 7.0f, outerR = 11.5f)

        // 2. Relocated Military Obstacle Course (moved cleanly out of Commandos Gym footprint into unobstructed
        //    West Annex South-Central zone X: -187..-147, Z: 57.5..71.5 — zero overlap with Gym, Pool, or Roads!)
        mb.addGroundQuad(-167f, 0.05f, 64.5f, 40f, 13.5f, MaterialType.TERRAIN_GROUND, 0.69f, 0.61f, 0.45f, 0f, 5f)

        // Scaling Walls (3 wooden plank military climbing walls with steel braces)
        for (i in 0..2) {
            val wx = -183f + i * 4.8f
            mb.addBox(wx, 0f, 61.2f, 3.6f, 2.5f, 0.24f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 2f)
            mb.addBox(wx - 1.6f, 0f, 61.5f, 0.22f, 2.6f, 0.65f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(wx + 1.6f, 0f, 61.5f, 0.22f, 2.6f, 0.65f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
            colliders.add(AABB(wx - 1.9f, 0f, 60.7f, wx + 1.9f, 2.6f, 61.9f, blocksCamera = false))
        }

        // Hurdle Rows (4 low timber vault hurdles)
        for (i in 0..3) {
            val hx = -167f + i * 3.2f
            mb.addBox(hx, 0.95f, 61.5f, 0.16f, 0.20f, 4.0f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1.5f, LodTier.DETAIL)
            mb.addBox(hx, 0f, 59.7f, 0.18f, 1.15f, 0.18f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(hx, 0f, 63.3f, 0.18f, 1.15f, 0.18f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1f, LodTier.DETAIL)
        }

        // Elevated Timber Balance Beams
        for (bz in floatArrayOf(66.8f, 68.8f)) {
            mb.addBox(-176f, 0.65f, bz, 11.5f, 0.22f, 0.28f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 2f, LodTier.DETAIL)
            for (sx in floatArrayOf(-181.0f, -176f, -171.0f)) {
                mb.addBox(sx, 0f, bz, 0.24f, 0.65f, 0.34f, MaterialType.CONCRETE, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], 0f, 1f, LodTier.DETAIL)
            }
        }

        // Tall Cargo-Net A-Frame Climbing Tower (relocated to -152.5, 65.0 — clear of Gym, Pool & West Wall!)
        val tx = -152.5f; val tz = 65.0f
        for (sz in floatArrayOf(-2.2f, 2.2f)) {
            mb.addCylinderY(tx - 1.4f, 0f, tz + sz, 0.16f, 0.14f, 5.8f, 8, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], LodTier.DETAIL)
            mb.addCylinderY(tx + 1.4f, 0f, tz + sz, 0.16f, 0.14f, 5.8f, 8, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], LodTier.DETAIL)
        }
        mb.addBox(tx, 5.6f, tz, 3.4f, 0.26f, 4.8f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 2f, LodTier.DETAIL)
        for (ry in 1..4) {
            mb.addBox(tx - 1.4f, ry * 1.1f, tz, 0.12f, 0.12f, 4.4f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(tx + 1.4f, ry * 1.1f, tz, 0.12f, 0.12f, 4.4f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, LodTier.DETAIL)
        }
        colliders.add(AABB(tx - 1.8f, 0f, tz - 2.5f, tx + 1.8f, 5.8f, tz + 2.5f))

        // 3. FACILITY A North Calisthenics Pull-Up Bar Rig (positioned cleanly at Z = 78.6, strictly north of
        //    the single unified Infantry Push-Up concrete pad at Z: 81.0..100.0 with zero slab/mat duplication!)
        for (px in floatArrayOf(-55.5f, -51.5f, -47.5f)) {
            mb.addCylinderY(px, 0f, 78.6f, 0.07f, 0.07f, 2.65f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], LodTier.DETAIL)
            colliders.add(AABB(px - 0.14f, 0f, 78.46f, px + 0.14f, 2.65f, 78.74f, blocksCamera = false))
        }
        mb.addBox(-51.5f, 2.55f, 78.6f, 8.2f, 0.09f, 0.09f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 2f, LodTier.DETAIL)

        // 4. FACILITY D — Fictional Target-Practice Range (X: -129.0..-112.0, Z: 76.0..103.5)
        //    10 full target lanes (Z: 79.4..100.55) with yellow firing line at X=-116.2 and both firing rows behind it!
        mb.addBox(-127.6f, 0f, 90.0f, 2.0f, 2.8f, 24f, MaterialType.TERRAIN_GROUND, Palette.EARTH_DARK[0], Palette.EARTH_DARK[1], Palette.EARTH_DARK[2], 0f, 4f)
        colliders.add(AABB(-128.8f, 0f, 78.0f, -126.4f, 2.9f, 102.0f))
        // Safety perimeter side fences framing North & South sides of Target Range
        ArchitecturalModules.addSecurityFence(mb, colliders, -128.5f, 77.5f, -112.5f, 77.5f, height = 2.0f)
        ArchitecturalModules.addSecurityFence(mb, colliders, -128.5f, 102.5f, -112.5f, 102.5f, height = 2.0f)
        // Concrete firing apron (X: -116.2..-112.4) + painted yellow firing line at X = -116.2
        mb.addGroundQuad(-114.3f, 0.075f, 90.0f, 3.8f, 23.0f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 3f)
        mb.addGroundQuad(-116.2f, 0.085f, 90.0f, 0.22f, 22.8f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)
        for (lane in 0 until 10) {
            val laneZ = 79.4f + lane * 2.35f
            // Strictly non-operational visual target stand at X = -125.0 matching all 10 Marksmanship lanes
            mb.addBox(-125.0f, 0f, laneZ, 0.14f, 1.75f, 0.85f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1.5f, LodTier.DETAIL)
            mb.addBox(-124.9f, 0.85f, laneZ, 0.08f, 0.78f, 0.68f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(-124.85f, 1.05f, laneZ, 0.06f, 0.36f, 0.36f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1f, LodTier.DETAIL)
            // Lane bench divider rail strictly between lanes (clear of shooter positions at X = -115.0 & -113.4)
            val dividerZ = laneZ - 1.175f
            mb.addBox(-115.65f, 0f, dividerZ, 0.95f, 1.05f, 0.10f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1.5f, LodTier.DETAIL)
        }
        mb.addBox(-115.65f, 0f, 79.4f + 9 * 2.35f + 1.175f, 0.95f, 1.05f, 0.10f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1.5f, LodTier.DETAIL)

        // 5. Training Drill Hall / Classroom Building (Enterable Training Classroom Interior!)
        ArchitecturalModules.addDetailedBuilding(
            mb = mb,
            colliders = colliders,
            cx = -56f, cz = 65f,
            width = 16f, depth = 11f,
            floors = 1, floorHeight = 4.0f,
            yawDeg = 90f,
            wallMat = MaterialType.CMU_BLOCK,
            wallColor = Palette.CONCRETE_MID,
            trimColor = Palette.CONCRETE_DARK,
            accentColor = Palette.TRACK_TERRACOTTA,
            hasEntrancePortico = true,
            interiorType = BuildingInteriorType.TRAINING_HALL,
            buildingId = "training_hall",
            buildingLabel = "TRAINING HALL",
            doors = doors,
            floorZones = floorZones
        )

        // Perimeter Track Lighting (strictly outside track & paths)
        ArchitecturalModules.addStreetlight(mb, -111f, 76f, 90f, 8.6f)
        ArchitecturalModules.addStreetlight(mb, -48f, 102f, -90f, 8.6f)

        return mb.buildAndUpload()
    }

    private fun addOvalRunningTrack(
        mb: MeshBuilder,
        cx: Float,
        cz: Float,
        straightHalf: Float,
        innerR: Float,
        outerR: Float
    ) {
        // Green grassy infield
        mb.addGroundQuad(cx, 0.055f, cz, straightHalf * 2f, innerR * 2f, MaterialType.FOLIAGE, Palette.GRASS_MILITARY[0], Palette.GRASS_MILITARY[1], Palette.GRASS_MILITARY[2], 0f, 6f)

        // North & South Straightaways
        val trackW = outerR - innerR
        val midR = (innerR + outerR) * 0.5f
        mb.addGroundQuad(cx, 0.068f, cz - midR, straightHalf * 2f, trackW, MaterialType.MARKING_PAINT, Palette.TRACK_TERRACOTTA[0], Palette.TRACK_TERRACOTTA[1], Palette.TRACK_TERRACOTTA[2], 0f, 4f)
        mb.addGroundQuad(cx, 0.068f, cz + midR, straightHalf * 2f, trackW, MaterialType.MARKING_PAINT, Palette.TRACK_TERRACOTTA[0], Palette.TRACK_TERRACOTTA[1], Palette.TRACK_TERRACOTTA[2], 0f, 4f)

        // White lane divider lines on straights
        for (lane in 0..3) {
            val lr = innerR + trackW * (lane / 3f)
            mb.addGroundQuad(cx, 0.082f, cz - lr, straightHalf * 2f, 0.12f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 4f, LodTier.DETAIL)
            mb.addGroundQuad(cx, 0.082f, cz + lr, straightHalf * 2f, 0.12f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 4f, LodTier.DETAIL)
        }

        // West & East Semicircular Track Curves (12 smooth segments each)
        val segs = 12
        for (side in floatArrayOf(-1f, 1f)) {
            val arcCx = cx + side * straightHalf
            val startAng = if (side > 0f) -PI * 0.5 else PI * 0.5
            for (i in 0 until segs) {
                val a0 = startAng + PI * (i.toFloat() / segs)
                val a1 = startAng + PI * ((i + 1).toFloat() / segs)
                val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
                val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()

                // Grass infield semicircle slice (CCW facing +Y)
                mb.addQuadPoints(
                    Vec3(arcCx, 0.055f, cz),
                    Vec3(arcCx + c1 * innerR, 0.055f, cz + s1 * innerR),
                    Vec3(arcCx + c0 * innerR, 0.055f, cz + s0 * innerR),
                    Vec3(arcCx, 0.055f, cz),
                    MaterialType.FOLIAGE,
                    Palette.GRASS_MILITARY[0], Palette.GRASS_MILITARY[1], Palette.GRASS_MILITARY[2],
                    2f, 2f, LodTier.BASE
                )
                // Terracotta curved track lane slice (CCW facing +Y)
                mb.addQuadPoints(
                    Vec3(arcCx + c0 * innerR, 0.068f, cz + s0 * innerR),
                    Vec3(arcCx + c1 * innerR, 0.068f, cz + s1 * innerR),
                    Vec3(arcCx + c1 * outerR, 0.068f, cz + s1 * outerR),
                    Vec3(arcCx + c0 * outerR, 0.068f, cz + s0 * outerR),
                    MaterialType.MARKING_PAINT,
                    Palette.TRACK_TERRACOTTA[0], Palette.TRACK_TERRACOTTA[1], Palette.TRACK_TERRACOTTA[2],
                    1.5f, 1.5f, LodTier.BASE
                )
            }
        }
    }

    /**
     * AREA J: Expanded Support Facilities (Expanded Hospital, Dedicated Off-Road Ambulance Parking Bays +
     * 3D Medical Ambulance, Hospital Rescue Helicopter Landing Zone + 3D Rescue Helicopter, Expanded
     * Restaurant & Kitchen, and Shifted Utility Compound).
     */
    fun buildSupportFacilitiesChunk(
        colliders: MutableList<AABB>,
        doors: MutableList<InteractiveDoor>,
        floorZones: MutableList<EnterableFloorZone>
    ): SectorRenderChunk {
        val mb = MeshBuilder("area_j_support_facilities")

        // Paved Support Sector Apron
        mb.addGroundQuad(84f, 0.035f, 80f, 82f, 54f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 6f)

        // 1. EXPANDED BASE HOSPITAL (cx = 64, cz = 67, width = 24, depth = 15 -> X: 52..76, Z: 59.5..74.5)
        //    Clean unobstructed North entrance (old road-blocking bay removed!)
        ArchitecturalModules.addDetailedBuilding(
            mb = mb,
            colliders = colliders,
            cx = 64f, cz = 67f,
            width = 24f, depth = 15f,
            floors = 2, floorHeight = 3.5f,
            yawDeg = 180f,
            wallMat = MaterialType.CONCRETE,
            wallColor = Palette.WHITE_MEDICAL,
            trimColor = Palette.CONCRETE_MID,
            accentColor = Palette.HAZARD_RED,
            hasEntrancePortico = true,
            isMedical = true,
            interiorType = BuildingInteriorType.MEDICAL_CLINIC,
            buildingId = "medical_clinic",
            buildingLabel = "MILITARY HOSPITAL",
            doors = doors,
            floorZones = floorZones
        )
        // Wide unobstructed pedestrian walkway leading cleanly to Hospital North Entrance
        mb.addGroundQuad(64f, 0.056f, 57.2f, 6.2f, 4.6f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 3f)

        // 2. DEDICATED OFF-ROAD AMBULANCE PARKING BAYS (East flank of Hospital: X: 76.8..85.4, Z: 62.5..71.5)
        //    Completely OFF South Cross Avenue and completely clear of Hospital entrance!
        mb.addGroundQuad(81.1f, 0.056f, 65.0f, 9.0f, 16.0f, MaterialType.ASPHALT, Palette.ASPHALT_ROAD[0], Palette.ASPHALT_ROAD[1], Palette.ASPHALT_ROAD[2], 0f, 4f)
        for (bayX in floatArrayOf(78.9f, 83.3f)) {
            // Crisp white/red rectangular bay outline (4 edges)
            mb.addGroundQuad(bayX, 0.076f, 63.2f, 3.8f, 0.18f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 1f, LodTier.DETAIL)
            mb.addGroundQuad(bayX, 0.076f, 71.2f, 3.8f, 0.18f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1f, LodTier.DETAIL)
            mb.addGroundQuad(bayX - 1.85f, 0.076f, 67.2f, 0.18f, 8.1f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 1f, LodTier.DETAIL)
            mb.addGroundQuad(bayX + 1.85f, 0.076f, 67.2f, 0.18f, 8.1f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 1f, LodTier.DETAIL)
            // Concrete wheel stop bumper at rear of bay
            mb.addBox(bayX, 0.06f, 70.6f, 2.2f, 0.18f, 0.24f, MaterialType.CONCRETE, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f, LodTier.DETAIL)
        }
        // Detailed 3D Military Medical Ambulance parked cleanly in Dedicated Ambulance Bay 1 (78.9, 67.2)
        // (Bay 2 at 83.3, 67.2 holds the relocated drivable SV-9 Support/Medical Van!)
        addMedicalAmbulanceVehicle(mb, colliders, cx = 78.9f, cz = 67.2f, yawDeg = 180f)

        // 3. EXPANDED BASE MILITARY RESTAURANT & KITCHEN (cx = 108, cz = 70, width = 44, depth = 22 -> X: 86..130, Z: 59..81)
        //    Houses 30 tables / 120 unique individual dining seats (>= 105 simultaneous squad personnel) + commercial kitchen!
        ArchitecturalModules.addDetailedBuilding(
            mb = mb,
            colliders = colliders,
            cx = 108f, cz = 70f,
            width = 44f, depth = 22f,
            floors = 1, floorHeight = 4.6f,
            yawDeg = 180f,
            wallMat = MaterialType.CMU_BLOCK,
            wallColor = Palette.CONCRETE_SAND,
            trimColor = Palette.CONCRETE_DARK,
            accentColor = Palette.OLIVE_DRAB,
            hasEntrancePortico = true,
            interiorType = BuildingInteriorType.CANTEEN,
            buildingId = "base_canteen",
            buildingLabel = "BASE RESTAURANT & KITCHEN",
            doors = doors,
            floorZones = floorZones
        )
        // Wide unobstructed paved entry walkway leading from South Cross Avenue into Restaurant North Portico
        mb.addGroundQuad(108f, 0.056f, 56.2f, 7.6f, 5.4f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 3f)

        // =========================================================================
        // PART 6: MILITARY CAFETERIA (RESTAURANT) PERMANENT ARCHITECTURAL ROOF UPGRADE
        // Complete pitched metal roof with overhanging eaves, fascia trim, raised central
        // clerestory skylight monitor, exterior perimeter pilasters, and permanent covered
        // outdoor dining terrace pavilions flanking the wide unobstructed entrance aisle!
        // =========================================================================
        val cantRoofBaseY = 4.92f
        // Overhanging perimeter eaves & olive fascia cornice wrapping the full 44m x 22m hall (solid underside)
        mb.addBox(108f, cantRoofBaseY, 70f, 45.6f, 0.30f, 23.6f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 5f, skipBottom = false)
        // Stepped pitched architectural roof tiers covering the entire dining hall & kitchen
        mb.addBox(108f, cantRoofBaseY + 0.30f, 70f, 44.2f, 0.42f, 20.4f, MaterialType.METAL_CORRUGATED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 5f, skipBottom = false)
        mb.addBox(108f, cantRoofBaseY + 0.72f, 70f, 42.4f, 0.46f, 15.6f, MaterialType.METAL_CORRUGATED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 5f, skipBottom = false)
        mb.addBox(108f, cantRoofBaseY + 1.18f, 70f, 39.6f, 0.44f, 9.6f, MaterialType.METAL_CORRUGATED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 4f, skipBottom = false)
        // Central raised clerestory skylight ridge & weatherproof cap (brings natural light & crisp silhouette)
        mb.addBox(108f, cantRoofBaseY + 1.62f, 70f, 34.0f, 0.56f, 4.4f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 4f, LodTier.DETAIL)
        mb.addBox(108f, cantRoofBaseY + 2.18f, 70f, 35.2f, 0.24f, 5.2f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 4f, skipBottom = false)
        // Exterior architectural facade pilasters along North & South walls (strictly flush with outer walls, zero path obstruction)
        for (pilX in floatArrayOf(86.4f, 95.0f, 103.4f, 112.6f, 121.0f, 129.6f)) {
            mb.addBox(pilX, 0.20f, 58.85f, 0.46f, 4.72f, 0.34f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 2f, LodTier.DETAIL)
            mb.addBox(pilX, 0.20f, 81.15f, 0.46f, 4.72f, 0.34f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 2f, LodTier.DETAIL)
        }
        // Entrance portico sign band & overhead warm welcoming light over main doorway (X = 108, Z = 58.6)
        mb.addBox(108f, 3.85f, 58.45f, 6.8f, 0.62f, 0.24f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 2f, LodTier.DETAIL, skipBottom = false)
        mb.addBox(108f, 3.68f, 57.6f, 3.6f, 0.08f, 0.34f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], 0f, 1f, LodTier.DETAIL, skipBottom = false)

        // Permanent Covered Outdoor Mess Terrace Pavilions flanking Canteen entrance (clear of central entry aisle X=108)
        for (px in floatArrayOf(96f, 120f)) {
            // Paved terrace pad
            mb.addGroundQuad(px, 0.055f, 56.6f, 7.2f, 4.6f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 2f)
            // Permanent pitched terrace roof & fascia overhang (solid underside!)
            mb.addBox(px, 3.28f, 56.6f, 7.6f, 0.22f, 4.9f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 3f, skipBottom = false)
            mb.addBox(px, 3.50f, 56.6f, 6.8f, 0.24f, 3.7f, MaterialType.METAL_CORRUGATED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 3f, skipBottom = false)
            mb.addBox(px, 3.74f, 56.6f, 5.8f, 0.18f, 2.0f, MaterialType.METAL_CORRUGATED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2f, skipBottom = false)
            // Overhead warm terrace light
            mb.addBox(px, 3.20f, 56.6f, 2.6f, 0.08f, 0.32f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], 0f, 1f, LodTier.DETAIL, skipBottom = false)
            // 4 sturdy perimeter columns strictly at outer corners outside seating & walkways
            for (cxOff in floatArrayOf(-3.35f, 3.35f)) {
                for (czOff in floatArrayOf(-2.05f, 2.05f)) {
                    val colX = px + cxOff
                    val colZ = 56.6f + czOff
                    mb.addBox(colX, 0.05f, colZ, 0.24f, 3.23f, 0.24f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
                    colliders.add(AABB(colX - 0.15f, 0f, colZ - 0.15f, colX + 0.15f, 3.30f, colZ + 0.15f, blocksCamera = false))
                }
            }
            // Upgraded outdoor mess table & benches
            mb.addBox(px, 0.72f, 56.6f, 2.6f, 0.12f, 1.0f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1.5f, LodTier.DETAIL)
            mb.addBox(px, 0.42f, 55.8f, 2.6f, 0.10f, 0.36f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1.5f, LodTier.DETAIL)
            mb.addBox(px, 0.42f, 57.4f, 2.6f, 0.10f, 0.36f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1.5f, LodTier.DETAIL)
            colliders.add(AABB(px - 1.35f, 0f, 56.05f, px + 1.35f, 0.85f, 57.15f, blocksCamera = false))
        }

        // 4. DEDICATED HOSPITAL RESCUE HELICOPTER LANDING ZONE (cx = 56.5, cz = 91.5, 18m x 18m clear pad!)
        //    Directly beside the Hospital with paved stretcher walkway, H-marking, strobe lights, windsock & 3D Rescue Helicopter!
        buildHospitalRescueHelipad(mb, colliders, cx = 56.5f, cz = 91.5f)

        // 5. Fenced Utility, Water, Power & Fuel Compound (shifted East to X: 69..121, Z: 82..105 for Helipad clearance!)
        ArchitecturalModules.addSecurityFence(mb, colliders, 69f, 82f, 121f, 82f, height = 2.6f)
        ArchitecturalModules.addSecurityFence(mb, colliders, 69f, 105f, 121f, 105f, height = 2.6f)
        ArchitecturalModules.addSecurityFence(mb, colliders, 69f, 82f, 69f, 105f, height = 2.6f)
        ArchitecturalModules.addSecurityFence(mb, colliders, 121f, 82f, 121f, 105f, height = 2.6f)

        // Elevated Water Tower + 2 Ground Cylindrical Water Storage Tanks
        VehicleAndPropModules.addWaterTower(mb, colliders, 74.5f, 94f)
        mb.addCylinderY(81.5f, 0f, 89.5f, 2.8f, 2.8f, 4.4f, 14, MaterialType.METAL_PAINTED, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], LodTier.BASE)
        mb.addCylinderY(81.5f, 0f, 98.0f, 2.8f, 2.8f, 4.4f, 14, MaterialType.METAL_PAINTED, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], LodTier.BASE)
        colliders.add(AABB(78.5f, 0f, 86.5f, 84.5f, 4.5f, 101.0f))

        // Electrical Utility & Substation Building + Exterior Transformers
        ArchitecturalModules.addDetailedBuilding(
            mb = mb,
            colliders = colliders,
            cx = 91f, cz = 94f,
            width = 10f, depth = 9f,
            floors = 1, floorHeight = 4.0f,
            yawDeg = 180f,
            wallMat = MaterialType.CMU_BLOCK,
            wallColor = Palette.CONCRETE_MID,
            trimColor = Palette.STEEL_DARK,
            accentColor = Palette.MARKING_YELLOW,
            hasEntrancePortico = false
        )
        for (tz in floatArrayOf(91f, 96.5f)) {
            mb.addBox(98.0f, 0f, tz, 2.2f, 2.3f, 2.2f, MaterialType.METAL_CORRUGATED, Palette.HANGAR_STEEL[0], Palette.HANGAR_STEEL[1], Palette.HANGAR_STEEL[2], 0f, 1.5f, LodTier.DETAIL)
            for (ix in floatArrayOf(97.5f, 98.0f, 98.5f)) {
                mb.addCylinderY(ix, 2.3f, tz, 0.14f, 0.10f, 1.0f, 6, MaterialType.CONCRETE, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], LodTier.DETAIL)
            }
        }

        // Non-Interactive Fuel Storage Structures (3 Horizontal Tanks inside Concrete Containment Berm)
        mb.addBox(110f, 0f, 87.5f, 16f, 1.05f, 0.45f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 3f)
        mb.addBox(110f, 0f, 101.5f, 16f, 1.05f, 0.45f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 3f)
        mb.addBox(102.0f, 0f, 94.5f, 0.45f, 1.05f, 14f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 3f)
        mb.addBox(118.0f, 0f, 94.5f, 0.45f, 1.05f, 14f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 3f)

        VehicleAndPropModules.addFuelTank(mb, colliders, 105.5f, 94.5f, 0f)
        VehicleAndPropModules.addFuelTank(mb, colliders, 110.0f, 94.5f, 0f)
        VehicleAndPropModules.addFuelTank(mb, colliders, 114.5f, 94.5f, 0f)

        // Small Maintenance Shed cleanly on East margin of Utility Compound (clear of expanded Canteen & Logistics Road)
        mb.addBox(126.5f, 0f, 94.0f, 6.2f, 3.1f, 4.6f, MaterialType.METAL_CORRUGATED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2.5f)
        colliders.add(AABB(123.3f, 0f, 91.6f, 129.7f, 3.2f, 96.4f))

        // Landscaping around Hospital & Expanded Canteen (strictly clear of Ambulance Bays, Helipad & Canteen walls!)
        ArchitecturalModules.addTree(mb, 75.5f, 78.2f, 0.95f, cypress = true)
        ArchitecturalModules.addTree(mb, 84.5f, 78.2f, 0.95f, cypress = false)
        ArchitecturalModules.addTree(mb, 131.5f, 77.5f, 1.05f, cypress = true)

        return mb.buildAndUpload()
    }

    /**
     * Detailed 3D Military Medical Ambulance parked cleanly inside Dedicated Off-Road Ambulance Bay 1.
     */
    private fun addMedicalAmbulanceVehicle(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        cx: Float,
        cz: Float,
        yawDeg: Float
    ) {
        // White medical chassis & high-roof patient compartment box
        mb.addBox(cx, 0.46f, cz + 0.55f, 2.28f, 1.98f, 3.65f, MaterialType.METAL_PAINTED, Palette.WHITE_MEDICAL[0], Palette.WHITE_MEDICAL[1], Palette.WHITE_MEDICAL[2], yawDeg, 2f, LodTier.DETAIL)
        // Forward cab hood & windshield (faces North when yawDeg=180)
        mb.addBox(cx, 0.46f, cz - 1.75f, 2.12f, 1.48f, 1.55f, MaterialType.METAL_PAINTED, Palette.WHITE_MEDICAL[0], Palette.WHITE_MEDICAL[1], Palette.WHITE_MEDICAL[2], yawDeg, 2f, LodTier.DETAIL)
        mb.addBox(cx, 1.24f, cz - 1.88f, 1.96f, 0.64f, 0.90f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], yawDeg, 1f, LodTier.DETAIL)
        // Red medical stripe & side medical cross emblems
        mb.addBox(cx, 1.15f, cz + 0.55f, 2.34f, 0.22f, 3.60f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(cx - 1.16f, 1.62f, cz + 0.55f, 0.06f, 0.58f, 0.18f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(cx - 1.16f, 1.82f, cz + 0.55f, 0.06f, 0.18f, 0.58f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(cx + 1.16f, 1.62f, cz + 0.55f, 0.06f, 0.58f, 0.18f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(cx + 1.16f, 1.82f, cz + 0.55f, 0.06f, 0.18f, 0.58f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], yawDeg, 1f, LodTier.DETAIL)
        // Roof red/white emergency beacon lightbar
        mb.addBox(cx - 0.52f, 2.44f, cz - 1.05f, 0.52f, 0.18f, 0.26f, MaterialType.EMISSIVE_LIGHT, 0.96f, 0.18f, 0.16f, yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(cx + 0.52f, 2.44f, cz - 1.05f, 0.52f, 0.18f, 0.26f, MaterialType.EMISSIVE_LIGHT, 0.96f, 0.18f, 0.16f, yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(cx, 2.44f, cz - 1.05f, 0.44f, 0.18f, 0.26f, MaterialType.EMISSIVE_LIGHT, 0.96f, 0.98f, 1.00f, yawDeg, 1f, LodTier.DETAIL)
        // Four dark rubber wheels
        for (wx in floatArrayOf(-1.08f, 1.08f)) {
            for (wz in floatArrayOf(-1.62f, 1.48f)) {
                mb.addCylinderHorizontal(cx + wx, 0.42f, cz + wz, 0.42f, 0.28f, 10, 90f, MaterialType.ASPHALT, 0.11f, 0.12f, 0.13f)
            }
        }
        colliders.add(AABB(cx - 1.25f, 0f, cz - 2.65f, cx + 1.25f, 2.65f, cz + 2.50f, blocksCamera = false))
    }

    /**
     * Update 15 Part 2 §4: Dedicated Hospital Rescue Helicopter Landing Zone (18m x 18m paved pad,
     * marked H circle, perimeter beacons, windsock, stretcher access walkway, and detailed 3D Rescue Helicopter).
     */
    private fun buildHospitalRescueHelipad(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        cx: Float,
        cz: Float
    ) {
        // 1. Paved 18m x 18m reinforced concrete Helipad + paved stretcher path connecting directly to Hospital South door
        mb.addGroundQuad(cx, 0.056f, cz, 18.0f, 18.0f, MaterialType.ASPHALT, Palette.ASPHALT_ROAD[0], Palette.ASPHALT_ROAD[1], Palette.ASPHALT_ROAD[2], 0f, 4f)
        mb.addGroundQuad(60.5f, 0.054f, 78.5f, 4.4f, 9.0f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 3f)

        // Crisp Yellow/White Outer Safety Border Square + Inner Medical Red Touchdown Ring + Giant White "H"
        mb.addGroundQuad(cx, 0.072f, cz - 8.6f, 17.6f, 0.34f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)
        mb.addGroundQuad(cx, 0.072f, cz + 8.6f, 17.6f, 0.34f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)
        mb.addGroundQuad(cx - 8.6f, 0.072f, cz, 0.34f, 17.6f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)
        mb.addGroundQuad(cx + 8.6f, 0.072f, cz, 0.34f, 17.6f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)

        // Circular painted touchdown ring (16 segments)
        val ringSegs = 16
        val rIn = 5.4f
        val rOut = 6.1f
        for (i in 0 until ringSegs) {
            val a0 = (2.0 * PI * i) / ringSegs
            val a1 = (2.0 * PI * (i + 1)) / ringSegs
            mb.addQuadPoints(
                Vec3(cx + cos(a0).toFloat() * rIn, 0.078f, cz + sin(a0).toFloat() * rIn),
                Vec3(cx + cos(a1).toFloat() * rIn, 0.078f, cz + sin(a1).toFloat() * rIn),
                Vec3(cx + cos(a1).toFloat() * rOut, 0.078f, cz + sin(a1).toFloat() * rOut),
                Vec3(cx + cos(a0).toFloat() * rOut, 0.078f, cz + sin(a0).toFloat() * rOut),
                MaterialType.MARKING_PAINT,
                Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2],
                1f, 1f, LodTier.DETAIL
            )
        }
        // Large crisp White "H" marking centered on helipad
        mb.addGroundQuad(cx - 2.1f, 0.082f, cz, 0.95f, 6.4f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)
        mb.addGroundQuad(cx + 2.1f, 0.082f, cz, 0.95f, 6.4f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)
        mb.addGroundQuad(cx, 0.082f, cz, 4.4f, 0.95f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)

        // 4 Corner Green Perimeter Landing Beacons + Safety Bollards + Orange Windsock Mast
        for (dx in floatArrayOf(-8.5f, 8.5f)) {
            for (dz in floatArrayOf(-8.5f, 8.5f)) {
                mb.addCylinderY(cx + dx, 0.06f, cz + dz, 0.16f, 0.14f, 0.42f, 8, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], LodTier.DETAIL)
                mb.addCylinderY(cx + dx, 0.48f, cz + dz, 0.13f, 0.13f, 0.18f, 8, MaterialType.EMISSIVE_LIGHT, 0.18f, 0.96f, 0.42f, LodTier.DETAIL)
            }
        }
        // Windsock mast at SW corner (clear of rotor disc)
        mb.addCylinderY(cx - 9.2f, 0f, cz + 8.5f, 0.08f, 0.06f, 5.2f, 6, MaterialType.METAL_PAINTED, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], LodTier.DETAIL)
        mb.addBox(cx - 8.45f, 4.85f, cz + 8.5f, 1.45f, 0.36f, 0.36f, MaterialType.MARKING_PAINT, 0.96f, 0.42f, 0.12f, 0f, 1f, LodTier.DETAIL)

        // 2. DETAILED 3D MILITARY MEDICAL RESCUE HELICOPTER parked cleanly on the Rescue Helipad
        val hx = cx
        val hz = cz
        // Twin tubular landing skids & struts
        for (sx in floatArrayOf(-1.25f, 1.25f)) {
            mb.addBox(hx + sx, 0.14f, hz + 0.2f, 0.14f, 0.12f, 4.6f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
            for (sz in floatArrayOf(-0.9f, 1.3f)) {
                mb.addBox(hx + sx * 0.85f, 0.26f, hz + sz, 0.10f, 0.72f, 0.12f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
            }
        }
        // Main fuselage cabin (white/red rescue livery with olive military lower belly)
        mb.addBox(hx, 0.92f, hz + 0.35f, 2.35f, 1.65f, 4.4f, MaterialType.METAL_PAINTED, Palette.WHITE_MEDICAL[0], Palette.WHITE_MEDICAL[1], Palette.WHITE_MEDICAL[2], 0f, 2f)
        mb.addBox(hx, 0.92f, hz + 0.35f, 2.38f, 0.34f, 4.44f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2f, LodTier.DETAIL)
        // High-visibility rescue red stripe + side medical crosses
        mb.addBox(hx, 1.56f, hz + 0.35f, 2.40f, 0.24f, 4.35f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1f, LodTier.DETAIL)
        for (sideX in floatArrayOf(-1.20f, 1.20f)) {
            mb.addBox(hx + sideX, 1.88f, hz + 0.65f, 0.05f, 0.56f, 0.18f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(hx + sideX, 2.07f, hz + 0.65f, 0.05f, 0.18f, 0.56f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1f, LodTier.DETAIL)
        }
        // Tapered forward cockpit nose & panoramic tinted canopy glass (facing North -Z)
        mb.addBox(hx, 1.02f, hz - 2.35f, 1.95f, 1.25f, 1.45f, MaterialType.METAL_PAINTED, Palette.WHITE_MEDICAL[0], Palette.WHITE_MEDICAL[1], Palette.WHITE_MEDICAL[2], 0f, 2f, LodTier.DETAIL)
        mb.addBox(hx, 1.58f, hz - 2.18f, 1.84f, 0.72f, 1.32f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f, LodTier.DETAIL)
        // Twin top turbine engine cowling + main rotor mast + 4-blade main rotor span (10.4m)
        mb.addBox(hx, 2.57f, hz + 0.55f, 1.38f, 0.58f, 2.65f, MaterialType.METAL_PAINTED, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1.5f, LodTier.DETAIL)
        mb.addCylinderY(hx, 3.15f, hz + 0.15f, 0.24f, 0.18f, 0.62f, 10, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], LodTier.DETAIL)
        mb.addBox(hx, 3.68f, hz + 0.15f, 10.4f, 0.06f, 0.34f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 22f, 2f, LodTier.DETAIL)
        mb.addBox(hx, 3.68f, hz + 0.15f, 0.34f, 0.06f, 10.4f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 22f, 2f, LodTier.DETAIL)
        // Tail boom extending South (+Z) + vertical tail fin + horizontal stabilizers + tail rotor
        mb.addBox(hx, 1.72f, hz + 4.35f, 0.62f, 0.68f, 4.1f, MaterialType.METAL_PAINTED, Palette.WHITE_MEDICAL[0], Palette.WHITE_MEDICAL[1], Palette.WHITE_MEDICAL[2], 0f, 2f)
        mb.addBox(hx, 1.98f, hz + 4.35f, 0.66f, 0.16f, 3.9f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1f, LodTier.DETAIL)
        mb.addBox(hx, 1.92f, hz + 6.15f, 0.22f, 1.85f, 1.05f, MaterialType.METAL_PAINTED, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1.5f, LodTier.DETAIL)
        mb.addBox(hx, 1.96f, hz + 5.10f, 2.25f, 0.10f, 0.58f, MaterialType.METAL_PAINTED, Palette.WHITE_MEDICAL[0], Palette.WHITE_MEDICAL[1], Palette.WHITE_MEDICAL[2], 0f, 1f, LodTier.DETAIL)
        // Tail rotor disc & anti-collision beacon
        mb.addBox(hx + 0.24f, 3.15f, hz + 6.25f, 0.06f, 1.65f, 0.18f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
        mb.addCylinderY(hx, 3.78f, hz + 6.15f, 0.10f, 0.10f, 0.14f, 6, MaterialType.EMISSIVE_LIGHT, 0.98f, 0.18f, 0.14f, LodTier.DETAIL)
        colliders.add(AABB(hx - 1.55f, 0f, hz - 3.2f, hx + 1.55f, 3.8f, hz + 6.6f, blocksCamera = false))
    }
}
