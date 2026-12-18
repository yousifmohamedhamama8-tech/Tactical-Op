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

        // 4 Existing 2-Story Soldiers' Barracks Buildings (Preserved intact: Buildings 1..4)
        val barracksPositions = listOf(
            Triple(-105f, -15f, 0f),
            Triple(-67f, -15f, 0f),
            Triple(-105f, 22f, 180f),
            Triple(-67f, 22f, 180f)
        )
        for ((idx, pos) in barracksPositions.withIndex()) {
            val (bx, bz, yaw) = pos
            ArchitecturalModules.addDetailedBuilding(
                mb = mb,
                colliders = colliders,
                cx = bx, cz = bz,
                width = 24f, depth = 11.5f,
                floors = 2, floorHeight = 3.25f,
                yawDeg = yaw,
                wallMat = MaterialType.CMU_BLOCK,
                wallColor = Palette.CONCRETE_SAND,
                trimColor = Palette.CONCRETE_MID,
                accentColor = Palette.OLIVE_DRAB,
                hasBalconyWalkway = true,
                hasEntrancePortico = true,
                interiorType = BuildingInteriorType.BARRACKS,
                buildingId = "barracks_${idx + 1}",
                buildingLabel = "BARRACKS 0${idx + 1}",
                doors = doors,
                floorZones = floorZones
            )
        }

        // Update 13 Part 1 §6: Dedicated Unit Barracks Annexes (barracks_5..barracks_9) so EVERY one of the 9 military units
        // has its own dedicated enterable barracks building, doorway exit, assembly apron, and nightly bunk room.
        val dedicatedUnitAnnexes = listOf(
            Triple(-105f, -31.5f, 0f) to Triple("barracks_5", "LOGISTICS BARRACKS", Palette.MARKING_YELLOW),
            Triple(-67f, -31.5f, 0f) to Triple("barracks_6", "MAINTENANCE BARRACKS", Palette.STEEL_GALV),
            Triple(-105f, 36.5f, 180f) to Triple("barracks_7", "MEDICAL BARRACKS", Palette.CONCRETE_LIGHT),
            Triple(-67f, 36.5f, 180f) to Triple("barracks_8", "AIRFIELD BARRACKS", Palette.STEEL_GALV),
            Triple(-126.5f, 3.5f, 90f) to Triple("barracks_9", "HQ STAFF BARRACKS", Palette.OLIVE_DARK)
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
        mb.addBox(armX, 3.18f, armZ + 0.15f, 8.0f, 0.26f, 4.6f, MaterialType.METAL_CORRUGATED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 3f)
        // Yellow tactical armory header stripe & illuminated overhead strip
        mb.addBox(armX, 3.02f, armZ + 2.38f, 6.2f, 0.22f, 0.12f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)
        mb.addBox(armX, 3.06f, armZ + 0.55f, 4.8f, 0.08f, 0.20f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], 0f, 1f, LodTier.DETAIL)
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

        // Shade Pergola & Benches in north courtyard
        mb.addBox(-86f, 2.75f, -10f, 7.5f, 0.18f, 4.5f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 2f, LodTier.DETAIL)
        for (px in floatArrayOf(-89.4f, -82.6f)) {
            for (pz in floatArrayOf(-11.9f, -8.1f)) {
                mb.addBox(px, 0f, pz, 0.22f, 2.75f, 0.22f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
            }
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
        mb.addGroundQuad(-84f, 0.03f, 81f, 78f, 52f, MaterialType.TERRAIN_GROUND, 0.62f, 0.56f, 0.44f, 0f, 8f)

        // 1. Oval Rubberized Running Track (Center: X = -86, Z = 88; Straight length 30m, inner R = 9m, outer R = 14.5m)
        addOvalRunningTrack(mb, cx = -86f, cz = 88f, straightHalf = 15f, innerR = 9.0f, outerR = 14.5f)

        // 2. Military Obstacle Course (North half of Training Sector: X = -120..-56, Z = 58..71)
        // Compacted sand pit under obstacle lanes
        mb.addGroundQuad(-90f, 0.05f, 64f, 56f, 13f, MaterialType.TERRAIN_GROUND, 0.69f, 0.61f, 0.45f, 0f, 5f)

        // Scaling Walls (3 wooden plank military climbing walls with steel braces)
        for (i in 0..2) {
            val wx = -114f + i * 5.2f
            mb.addBox(wx, 0f, 61f, 3.8f, 2.5f, 0.24f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 2f)
            mb.addBox(wx - 1.7f, 0f, 61.3f, 0.22f, 2.6f, 0.65f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(wx + 1.7f, 0f, 61.3f, 0.22f, 2.6f, 0.65f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
            colliders.add(AABB(wx - 2.0f, 0f, 60.5f, wx + 2.0f, 2.6f, 61.7f, blocksCamera = false))
        }

        // Hurdle Rows (4 low timber vault hurdles)
        for (i in 0..3) {
            val hx = -95f + i * 3.4f
            mb.addBox(hx, 0.95f, 61.5f, 0.16f, 0.20f, 4.2f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1.5f, LodTier.DETAIL)
            mb.addBox(hx, 0f, 59.6f, 0.18f, 1.15f, 0.18f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(hx, 0f, 63.4f, 0.18f, 1.15f, 0.18f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1f, LodTier.DETAIL)
        }

        // Elevated Timber Balance Beams
        for (bz in floatArrayOf(66.5f, 68.5f)) {
            mb.addBox(-106f, 0.65f, bz, 12.5f, 0.22f, 0.28f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 2f, LodTier.DETAIL)
            for (sx in floatArrayOf(-111.5f, -106f, -100.5f)) {
                mb.addBox(sx, 0f, bz, 0.24f, 0.65f, 0.34f, MaterialType.CONCRETE, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], 0f, 1f, LodTier.DETAIL)
            }
        }

        // Tall Cargo-Net A-Frame Climbing Tower
        val tx = -76f; val tz = 64f
        for (sz in floatArrayOf(-2.2f, 2.2f)) {
            mb.addCylinderY(tx - 1.4f, 0f, tz + sz, 0.16f, 0.14f, 5.8f, 8, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], LodTier.DETAIL)
            mb.addCylinderY(tx + 1.4f, 0f, tz + sz, 0.16f, 0.14f, 5.8f, 8, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], LodTier.DETAIL)
        }
        mb.addBox(tx, 5.6f, tz, 3.4f, 0.26f, 4.8f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 2f, LodTier.DETAIL)
        // Horizontal climbing rungs
        for (ry in 1..4) {
            mb.addBox(tx - 1.4f, ry * 1.1f, tz, 0.12f, 0.12f, 4.4f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(tx + 1.4f, ry * 1.1f, tz, 0.12f, 0.12f, 4.4f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, LodTier.DETAIL)
        }
        colliders.add(AABB(tx - 1.8f, 0f, tz - 2.5f, tx + 1.8f, 5.8f, tz + 2.5f))

        // Pull-Up Bar Rig & Calisthenics Concrete Pad
        mb.addGroundQuad(-60f, 0.055f, 88f, 14f, 16f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 4f)
        for (px in floatArrayOf(-64f, -60f, -56f)) {
            mb.addCylinderY(px, 0f, 83f, 0.07f, 0.07f, 2.65f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], LodTier.DETAIL)
        }
        mb.addBox(-60f, 2.55f, 83f, 8.2f, 0.09f, 0.09f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 2f, LodTier.DETAIL)

        // 2B. Visual Range Training Lanes & Target Boards (SW corner of existing Training Area, Group C)
        // Earth safety backstop berm along west edge of range (X = -123.5)
        mb.addBox(-123.2f, 0f, 83f, 1.8f, 2.6f, 20f, MaterialType.TERRAIN_GROUND, Palette.EARTH_DARK[0], Palette.EARTH_DARK[1], Palette.EARTH_DARK[2], 0f, 4f)
        // Painted range station line + low wood lane stalls at X = -109.5, facing West toward visual targets
        mb.addGroundQuad(-109.5f, 0.075f, 83f, 2.6f, 18f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 3f)
        mb.addGroundQuad(-110.7f, 0.085f, 83f, 0.22f, 17.5f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)
        for (laneZ in floatArrayOf(76.5f, 80.5f, 84.5f, 88.5f)) {
            // Visual silhouette target stand at X = -121.2
            mb.addBox(-121.2f, 0f, laneZ, 0.14f, 1.75f, 0.85f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1.5f, LodTier.DETAIL)
            mb.addBox(-121.1f, 0.85f, laneZ, 0.08f, 0.78f, 0.68f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(-121.05f, 1.05f, laneZ, 0.06f, 0.36f, 0.36f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1f, LodTier.DETAIL)
            // Lane bench divider post
            mb.addBox(-110.2f, 0f, laneZ - 1.9f, 1.2f, 1.15f, 0.12f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1.5f, LodTier.DETAIL)
        }

        // 3. Training Drill Hall / Classroom Building (Enterable Training Classroom Interior!)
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

        // Perimeter Track Lighting
        ArchitecturalModules.addStreetlight(mb, -118f, 88f, 90f, 8.6f)
        ArchitecturalModules.addStreetlight(mb, -54f, 96f, -90f, 8.6f)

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
     * AREA J: Additional Support Facilities (Medical Building, Canteen, Water Tower & Tanks,
     * Electrical Substation, Non-Interactive Fuel Storage Tanks, Maintenance Sheds).
     */
    fun buildSupportFacilitiesChunk(
        colliders: MutableList<AABB>,
        doors: MutableList<InteractiveDoor>,
        floorZones: MutableList<EnterableFloorZone>
    ): SectorRenderChunk {
        val mb = MeshBuilder("area_j_support_facilities")

        // Paved Support Sector Apron
        mb.addGroundQuad(84f, 0.035f, 80f, 78f, 52f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 6f)

        // 1. Base Medical Clinic / Hospital (Enterable Clinical Ward Interior!)
        ArchitecturalModules.addDetailedBuilding(
            mb = mb,
            colliders = colliders,
            cx = 64f, cz = 67f,
            width = 24f, depth = 13f,
            floors = 2, floorHeight = 3.4f,
            yawDeg = 180f, // Faces North toward Cross Ave
            wallMat = MaterialType.CONCRETE,
            wallColor = Palette.WHITE_MEDICAL,
            trimColor = Palette.CONCRETE_MID,
            accentColor = Palette.HAZARD_RED,
            hasEntrancePortico = true,
            isMedical = true,
            interiorType = BuildingInteriorType.MEDICAL_CLINIC,
            buildingId = "medical_clinic",
            buildingLabel = "MEDICAL CLINIC",
            doors = doors,
            floorZones = floorZones
        )
        // Ambulance Bay Painted Markings
        mb.addGroundQuad(64f, 0.08f, 57.5f, 10f, 4.5f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 2f, LodTier.DETAIL)
        mb.addGroundQuad(64f, 0.083f, 57.5f, 9.2f, 3.8f, MaterialType.ASPHALT, Palette.ASPHALT_ROAD[0], Palette.ASPHALT_ROAD[1], Palette.ASPHALT_ROAD[2], 0f, 3f, LodTier.DETAIL)

        // 2. Base Canteen / Mess Hall (Enterable Dining Hall Interior!)
        ArchitecturalModules.addDetailedBuilding(
            mb = mb,
            colliders = colliders,
            cx = 102f, cz = 67f,
            width = 28f, depth = 14f,
            floors = 1, floorHeight = 4.2f,
            yawDeg = 180f,
            wallMat = MaterialType.CMU_BLOCK,
            wallColor = Palette.CONCRETE_SAND,
            trimColor = Palette.CONCRETE_DARK,
            accentColor = Palette.OLIVE_DRAB,
            hasEntrancePortico = true,
            interiorType = BuildingInteriorType.CANTEEN,
            buildingId = "base_canteen",
            buildingLabel = "BASE CANTEEN",
            doors = doors,
            floorZones = floorZones
        )
        // Outdoor Covered Mess Terrace & Picnic Tables
        for (px in floatArrayOf(94f, 102f, 110f)) {
            mb.addBox(px, 0.72f, 57.2f, 2.2f, 0.12f, 1.0f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1.5f, LodTier.DETAIL)
            mb.addBox(px, 0.42f, 56.4f, 2.2f, 0.10f, 0.32f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1.5f, LodTier.DETAIL)
            mb.addBox(px, 0.42f, 58.0f, 2.2f, 0.10f, 0.32f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1.5f, LodTier.DETAIL)
        }

        // 3. Fenced Utility, Water, Power & Fuel Compound (Z: 82..105)
        ArchitecturalModules.addSecurityFence(mb, colliders, 50f, 82f, 120f, 82f, height = 2.6f)
        ArchitecturalModules.addSecurityFence(mb, colliders, 50f, 105f, 120f, 105f, height = 2.6f)
        ArchitecturalModules.addSecurityFence(mb, colliders, 50f, 82f, 50f, 105f, height = 2.6f)
        ArchitecturalModules.addSecurityFence(mb, colliders, 120f, 82f, 120f, 105f, height = 2.6f)

        // Elevated Water Tower + 2 Ground Cylindrical Water Storage Tanks
        VehicleAndPropModules.addWaterTower(mb, colliders, 60f, 94f)
        mb.addCylinderY(71f, 0f, 90f, 3.1f, 3.1f, 4.4f, 14, MaterialType.METAL_PAINTED, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], LodTier.BASE)
        mb.addCylinderY(71f, 0f, 98f, 3.1f, 3.1f, 4.4f, 14, MaterialType.METAL_PAINTED, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], LodTier.BASE)
        colliders.add(AABB(67.8f, 0f, 86.8f, 74.2f, 4.5f, 101.2f))

        // Electrical Utility & Substation Building + Exterior Transformers
        ArchitecturalModules.addDetailedBuilding(
            mb = mb,
            colliders = colliders,
            cx = 84f, cz = 94f,
            width = 11f, depth = 9f,
            floors = 1, floorHeight = 4.0f,
            yawDeg = 180f,
            wallMat = MaterialType.CMU_BLOCK,
            wallColor = Palette.CONCRETE_MID,
            trimColor = Palette.STEEL_DARK,
            accentColor = Palette.MARKING_YELLOW,
            hasEntrancePortico = false
        )
        // High-voltage transformer units with ceramic insulators
        for (tz in floatArrayOf(91f, 96.5f)) {
            mb.addBox(92.5f, 0f, tz, 2.4f, 2.3f, 2.2f, MaterialType.METAL_CORRUGATED, Palette.HANGAR_STEEL[0], Palette.HANGAR_STEEL[1], Palette.HANGAR_STEEL[2], 0f, 1.5f, LodTier.DETAIL)
            for (ix in floatArrayOf(91.9f, 92.5f, 93.1f)) {
                mb.addCylinderY(ix, 2.3f, tz, 0.14f, 0.10f, 1.0f, 6, MaterialType.CONCRETE, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], LodTier.DETAIL)
            }
        }

        // Non-Interactive Fuel Storage Structures (3 Horizontal Tanks inside Concrete Containment Berm)
        // Concrete spill containment berm walls
        mb.addBox(108f, 0f, 87.5f, 17f, 1.05f, 0.45f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 3f)
        mb.addBox(108f, 0f, 101.5f, 17f, 1.05f, 0.45f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 3f)
        mb.addBox(99.5f, 0f, 94.5f, 0.45f, 1.05f, 14f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 3f)
        mb.addBox(116.5f, 0f, 94.5f, 0.45f, 1.05f, 14f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 3f)

        VehicleAndPropModules.addFuelTank(mb, colliders, 103f, 94.5f, 0f)
        VehicleAndPropModules.addFuelTank(mb, colliders, 108f, 94.5f, 0f)
        VehicleAndPropModules.addFuelTank(mb, colliders, 113f, 94.5f, 0f)

        // Small Maintenance Sheds along South-East utility perimeter
        mb.addBox(56f, 0f, 78f, 7.5f, 3.1f, 4.8f, MaterialType.METAL_CORRUGATED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2.5f)
        colliders.add(AABB(52f, 0f, 75.5f, 60f, 3.2f, 80.5f))

        // Landscaping around Medical & Canteen
        ArchitecturalModules.addTree(mb, 81f, 63f, 1.0f, cypress = false)
        ArchitecturalModules.addTree(mb, 81f, 72f, 0.95f, cypress = true)
        ArchitecturalModules.addTree(mb, 118f, 65f, 1.05f, cypress = true)

        return mb.buildAndUpload()
    }
}
