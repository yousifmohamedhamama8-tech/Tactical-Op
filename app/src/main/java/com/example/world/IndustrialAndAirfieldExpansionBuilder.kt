package com.example.world

import com.example.engine.AABB
import com.example.engine.LodTier
import com.example.engine.MaterialType
import com.example.engine.MeshBuilder
import com.example.engine.SectorRenderChunk
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Update 11 Part 3 Additive Expansion Builder:
 * 1. Enterable Weapons Factory (North-Central West: cx=-22, cz=-82) with production halls,
 *    workstations, offices, inspection bay, safety floor markings, overhead lights & robotic arm pedestals.
 * 2. Enterable Fictional Ballistic Missile Production Facility (North-Central East: cx=12, cz=-70)
 *    with assembly stations, conveyor rails, status screens, inspection & dispatch bay.
 * 3. Enterable Missile Storage Facility (North-Central Rear: cx=12, cz=-99) with labeled storage
 *    sections A-D, overhead lighting, heavy racks, and internal transfer corridor to Production.
 * 4. Expanded Military Airfield (SEC-K: X=146..268, Z=-54..+64) adding enterable Airfield Control
 *    Tower, paved Runway 09/27 + lights, Taxiways, Aircraft Hangar 01, and static/cinematic displays
 *    of a Fictional Military Jet, Heavy 4-Engine Transport Aircraft, and Fictional Strategic Bomber.
 * 5. Tall Base Radio Communications Tower beside HQ (-32, -28) + Admin HQ Roof Antenna Network (0, -23).
 *
 * STRICT PRESERVATION: Zero existing Phase 01-10 buildings, roads, or vehicles are moved or altered.
 * All weapons/missile/aircraft representations are purely fictional, non-technical, non-combat visual models.
 */
object IndustrialAndAirfieldExpansionBuilder {

    // Animated world anchors read by MilitaryBaseRenderer for robotic arms, conveyors, and airfield tug
    val WEAPONS_ROBOT_ANCHORS = listOf(
        Triple(-27.0f, 0.95f, -84.0f),
        Triple(-21.5f, 0.95f, -84.0f),
        Triple(-16.0f, 0.95f, -84.0f)
    )
    const val WEAPONS_CONVEYOR_Y = 0.96f
    const val WEAPONS_CONVEYOR_Z = -81.8f
    const val WEAPONS_CONVEYOR_X_MIN = -31.5f
    const val WEAPONS_CONVEYOR_X_MAX = -13.0f

    const val MISSILE_CONVEYOR_Y = 1.02f
    const val MISSILE_CONVEYOR_Z = -70.5f
    const val MISSILE_CONVEYOR_X_MIN = 3.0f
    const val MISSILE_CONVEYOR_X_MAX = 20.5f

    const val RADIO_TOWER_X = -32.0f
    const val RADIO_TOWER_Z = -28.0f

    fun buildIndustrialAndCommsChunk(
        colliders: MutableList<AABB>,
        doors: MutableList<InteractiveDoor>,
        floorZones: MutableList<EnterableFloorZone>,
        screenMounts: MutableList<ControlRoomMonitorMount>
    ): SectorRenderChunk {
        val mb = MeshBuilder("update11_industrial_and_comms")

        // =========================================================================
        // 0. PAVED NORTH INDUSTRIAL ACCESS APRON & INTERNAL TRANSFER LANE
        // Connects seamlessly from North Cross Avenue (Z = -44) to all 3 new facilities
        // =========================================================================
        mb.addGroundQuad(-5f, 0.044f, -79f, 76f, 66f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 7f)
        // Asphalt approach lanes from North Cross Ave (Z = -44) into Weapons Factory & Missile Complex
        mb.addGroundQuad(-22f, 0.056f, -59f, 10f, 26f, MaterialType.ASPHALT, Palette.ASPHALT_ROAD[0], Palette.ASPHALT_ROAD[1], Palette.ASPHALT_ROAD[2], 0f, 5f)
        mb.addGroundQuad(12f, 0.056f, -54f, 10f, 18f, MaterialType.ASPHALT, Palette.ASPHALT_ROAD[0], Palette.ASPHALT_ROAD[1], Palette.ASPHALT_ROAD[2], 0f, 5f)
        // Dedicated internal transfer corridor linking Missile Production (Z=-79) <-> Missile Storage (Z=-91)
        mb.addGroundQuad(12f, 0.058f, -85f, 22f, 12.5f, MaterialType.ASPHALT, Palette.ASPHALT_AGED[0], Palette.ASPHALT_AGED[1], Palette.ASPHALT_AGED[2], 0f, 4f)
        // Yellow striped lane guides along transfer corridor
        mb.addGroundQuad(12f, 0.072f, -85f, 0.25f, 10.5f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)

        // =========================================================================
        // 1. WEAPONS FACTORY (ENTERABLE: cx=-22, cz=-82, 26m x 20m, facing South +Z)
        // =========================================================================
        buildEnterableIndustrialHall(
            mb = mb,
            colliders = colliders,
            doors = doors,
            floorZones = floorZones,
            cx = -22f, cz = -82f, width = 26f, depth = 20f, wallH = 6.2f,
            doorWidth = 4.6f, doorHeight = 3.8f,
            wallColor = Palette.CONCRETE_MID, accentColor = Palette.OLIVE_DARK,
            doorId = "weapons_factory_door",
            buildingName = "WEAPONS FACTORY"
        )
        // Weapons Factory interior: safety walkways, assembly conveyor, robotic arm pedestals, workstations, inspection bay & worker office
        mb.addGroundQuad(-22f, 0.215f, -75.2f, 22f, 1.8f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 4f, LodTier.DETAIL)
        mb.addGroundQuad(-22f, 0.219f, -75.2f, 21.4f, 1.4f, MaterialType.CONCRETE_PAVED, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 4f, LodTier.DETAIL)
        // Long horizontal industrial conveyor track
        mb.addBox(-22.2f, 0.20f, WEAPONS_CONVEYOR_Z, 19.2f, 0.76f, 1.15f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 3f)
        mb.addBox(-22.2f, 0.94f, WEAPONS_CONVEYOR_Z, 19.0f, 0.05f, 0.88f, MaterialType.ASPHALT, Palette.ASPHALT_ROAD[0], Palette.ASPHALT_ROAD[1], Palette.ASPHALT_ROAD[2], 0f, 2f, LodTier.DETAIL)
        colliders.add(AABB(-32.0f, 0.2f, WEAPONS_CONVEYOR_Z - 0.65f, -12.4f, 1.4f, WEAPONS_CONVEYOR_Z + 0.65f, blocksCamera = false))
        // Robotic arm concrete/steel pedestals + safety beacon posts behind conveyor
        for ((rx, _, rz) in WEAPONS_ROBOT_ANCHORS) {
            mb.addBox(rx, 0.20f, rz, 1.35f, 0.78f, 1.35f, MaterialType.METAL_PAINTED, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1.5f)
            mb.addBox(rx, 0.98f, rz, 0.82f, 0.16f, 0.82f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
            colliders.add(AABB(rx - 0.75f, 0.2f, rz - 0.75f, rx + 0.75f, 2.2f, rz + 0.75f, blocksCamera = false))
        }
        // Workstations & tooling benches along North-West & North-East interior walls
        for (wx in floatArrayOf(-30.5f, -25.0f, -19.5f, -14.0f)) {
            mb.addBox(wx, 0.20f, -89.4f, 3.6f, 0.92f, 1.25f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 2f, LodTier.DETAIL)
            mb.addBox(wx, 1.12f, -89.6f, 1.1f, 0.65f, 0.12f, MaterialType.EMISSIVE_LIGHT, 0.22f, 0.78f, 0.85f, 0f, 1f, LodTier.DETAIL)
        }
        // Glass-fronted Supervisor & Quality Inspection Office in South-East corner of hall
        mb.addBox(-13.2f, 0.20f, -77.4f, 5.2f, 2.8f, 0.16f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 2f, LodTier.DETAIL)
        mb.addBox(-13.2f, 0.20f, -75.0f, 2.6f, 0.82f, 1.1f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1.5f, LodTier.DETAIL)
        // Storage racks along West wall
        for (sz in floatArrayOf(-86.5f, -81.5f, -76.5f)) {
            mb.addBox(-33.4f, 0.20f, sz, 1.1f, 3.2f, 3.4f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, LodTier.DETAIL)
            mb.addBox(-33.2f, 1.15f, sz, 0.85f, 0.65f, 2.8f, MaterialType.WOOD_TRAINING, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 1.5f, LodTier.DETAIL)
        }
        // Factory wall status display mounted on interior north wall
        screenMounts.add(ControlRoomMonitorMount(ControlRoomScreenKind.EQUIPMENT, -22.0f, 2.35f, -91.42f, 3.8f, 1.85f, 0f, "weapons_factory"))

        // =========================================================================
        // 2. FICTIONAL BALLISTIC MISSILE PRODUCTION FACILITY (ENTERABLE: cx=12, cz=-70, 24m x 18m)
        // =========================================================================
        buildEnterableIndustrialHall(
            mb = mb,
            colliders = colliders,
            doors = doors,
            floorZones = floorZones,
            cx = 12f, cz = -70f, width = 24f, depth = 18f, wallH = 6.4f,
            doorWidth = 4.6f, doorHeight = 3.8f,
            wallColor = Palette.CONCRETE_LIGHT, accentColor = Palette.HAZARD_RED,
            doorId = "missile_prod_door",
            buildingName = "MISSILE PRODUCTION FACILITY"
        )
        // Production Hall interior: central horizontal fictional assembly cradles, conveyor rail, status screens & inspection desk
        mb.addBox(12.0f, 0.20f, MISSILE_CONVEYOR_Z, 18.0f, 0.82f, 1.35f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 3f)
        mb.addBox(12.0f, 1.00f, MISSILE_CONVEYOR_Z, 17.6f, 0.05f, 1.05f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)
        colliders.add(AABB(2.8f, 0.2f, MISSILE_CONVEYOR_Z - 0.8f, 21.2f, 1.6f, MISSILE_CONVEYOR_Z + 0.8f, blocksCamera = false))
        // Purely fictional stylized inert display housing shells resting on side assembly cradles
        for (ax in floatArrayOf(6.5f, 17.5f)) {
            mb.addBox(ax, 0.20f, -75.4f, 4.4f, 0.88f, 1.45f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 2f, LodTier.DETAIL)
            // Stylized inert painted cylindrical display shell (non-technical game prop)
            mb.addBox(ax, 1.10f, -75.4f, 3.8f, 0.62f, 0.62f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 1.5f, LodTier.DETAIL)
            mb.addBox(ax + 1.95f, 1.18f, -75.4f, 0.55f, 0.46f, 0.46f, MaterialType.METAL_PAINTED, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1f, LodTier.DETAIL)
        }
        // Overhead yellow gantry bridge spanning the assembly hall
        mb.addBox(12.0f, 5.15f, -71.5f, 22.8f, 0.45f, 0.72f, MaterialType.METAL_PAINTED, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 3f, LodTier.DETAIL)
        // Dispatch & Quality Control desk near East wall
        mb.addBox(20.6f, 0.20f, -65.2f, 2.4f, 0.86f, 1.2f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f, LodTier.DETAIL)
        screenMounts.add(ControlRoomMonitorMount(ControlRoomScreenKind.MAINTENANCE, 12.0f, 2.35f, -78.42f, 4.0f, 1.85f, 0f, "missile_prod"))
        // Exterior rear dispatch shutter facing North toward Missile Storage transfer lane
        mb.addBox(12.0f, 0.20f, -79.05f, 5.2f, 3.8f, 0.20f, MaterialType.METAL_CORRUGATED, Palette.HANGAR_STEEL[0], Palette.HANGAR_STEEL[1], Palette.HANGAR_STEEL[2], 0f, 2f)

        // =========================================================================
        // 3. MISSILE STORAGE FACILITY (ENTERABLE: cx=12, cz=-99, 26m x 16m, Sections A-D)
        // =========================================================================
        buildEnterableIndustrialHall(
            mb = mb,
            colliders = colliders,
            doors = doors,
            floorZones = floorZones,
            cx = 12f, cz = -99f, width = 26f, depth = 16f, wallH = 5.8f,
            doorWidth = 5.2f, doorHeight = 4.0f,
            wallColor = Palette.CONCRETE_SAND, accentColor = Palette.STEEL_DARK,
            doorId = "missile_storage_door",
            buildingName = "MISSILE STORAGE FACILITY"
        )
        // 4 Labeled Storage Sections (A, B, C, D) along the interior floor with abstract sealed display crates
        val secCentersX = floatArrayOf(2.5f, 8.8f, 15.2f, 21.5f)
        val secColors = arrayOf(
            floatArrayOf(0.86f, 0.68f, 0.24f),
            floatArrayOf(0.32f, 0.72f, 0.56f),
            floatArrayOf(0.34f, 0.62f, 0.84f),
            floatArrayOf(0.84f, 0.42f, 0.28f)
        )
        for (i in secCentersX.indices) {
            val sx = secCentersX[i]
            val sc = secColors[i]
            // Painted floor storage bay outline & color-coded section header strip
            mb.addGroundQuad(sx, 0.215f, -101.5f, 4.8f, 7.6f, MaterialType.MARKING_PAINT, sc[0], sc[1], sc[2], 0f, 2f, LodTier.DETAIL)
            mb.addGroundQuad(sx, 0.220f, -101.5f, 4.3f, 7.1f, MaterialType.CONCRETE_PAVED, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], 0f, 2f, LodTier.DETAIL)
            // Heavy steel pallet rack holding sealed fictional display transport containers
            mb.addBox(sx, 0.20f, -103.8f, 3.8f, 0.22f, 2.2f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f, LodTier.DETAIL)
            mb.addBox(sx, 0.42f, -103.8f, 3.4f, 1.05f, 1.65f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2f, LodTier.DETAIL)
            mb.addBox(sx, 1.48f, -103.8f, 3.2f, 0.14f, 1.5f, MaterialType.MARKING_PAINT, sc[0], sc[1], sc[2], 0f, 1.5f, LodTier.DETAIL)
            colliders.add(AABB(sx - 2.0f, 0.2f, -105.0f, sx + 2.0f, 2.0f, -102.5f, blocksCamera = false))
        }
        screenMounts.add(ControlRoomMonitorMount(ControlRoomScreenKind.OVERVIEW, 12.0f, 2.35f, -106.42f, 3.6f, 1.75f, 0f, "missile_storage"))

        // =========================================================================
        // 4. TALL BASE RADIO COMMUNICATIONS TOWER (-32, -28) + ADMIN HQ ROOF ANTENNA NETWORK
        // =========================================================================
        addTallRadioTower(mb, colliders, RADIO_TOWER_X, RADIO_TOWER_Z)
        addHqRoofAntennaNetwork(mb, cx = 0f, roofY = 10.6f, cz = -23f)

        return mb.buildAndUpload()
    }

    /**
     * Update 11 Part 3: Expanded Military Airfield (SEC-K)
     * Adds enterable Airfield Control Tower, Runway 09/27 + Taxiway + Lights, Aircraft Hangar 01,
     * and visual/cinematic Fictional Military Jet, Heavy Military Transport, and Strategic Bomber displays.
     */
    fun buildExpandedAirfieldChunk(
        colliders: MutableList<AABB>,
        doors: MutableList<InteractiveDoor>,
        floorZones: MutableList<EnterableFloorZone>,
        screenMounts: MutableList<ControlRoomMonitorMount>
    ): SectorRenderChunk {
        val mb = MeshBuilder("update11_expanded_airfield")

        // 1. Expanded Paved Airfield Runway 09/27 (X: 152..264, Z: -44..-24) & Taxiway Apron
        mb.addGroundQuad(208f, 0.048f, -34f, 114f, 22f, MaterialType.ASPHALT, Palette.ASPHALT_ROAD[0], Palette.ASPHALT_ROAD[1], Palette.ASPHALT_ROAD[2], 0f, 10f)
        // Taxiway connectors linking Runway (Z=-24) south to Existing Airfield Apron & New Jet Apron
        mb.addGroundQuad(174f, 0.045f, -14f, 14f, 22f, MaterialType.ASPHALT, Palette.ASPHALT_AGED[0], Palette.ASPHALT_AGED[1], Palette.ASPHALT_AGED[2], 0f, 6f)
        mb.addGroundQuad(236f, 0.045f, -14f, 18f, 22f, MaterialType.ASPHALT, Palette.ASPHALT_AGED[0], Palette.ASPHALT_AGED[1], Palette.ASPHALT_AGED[2], 0f, 6f)
        // Large Eastern Aircraft Parking Apron & Hangar Ramp (X: 224..266, Z: -18..62)
        mb.addGroundQuad(245f, 0.042f, 22f, 44f, 84f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 8f)

        // Runway 09/27 white threshold stripes, centerline dashes & illuminated runway edge beacons
        for (endX in floatArrayOf(155.5f, 260.5f)) {
            for (k in -3..3) {
                mb.addGroundQuad(endX, 0.072f, -34f + k * 2.4f, 5.2f, 1.0f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)
            }
        }
        var dashX = 166f
        while (dashX <= 250f) {
            mb.addGroundQuad(dashX, 0.072f, -34f, 5.5f, 0.65f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)
            // Illuminated edge lights along both runway edges
            for (edgeZ in floatArrayOf(-44.6f, -23.4f)) {
                mb.addBox(dashX, 0.05f, edgeZ, 0.24f, 0.34f, 0.24f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
                mb.addBox(dashX, 0.38f, edgeZ, 0.20f, 0.16f, 0.20f, MaterialType.EMISSIVE_LIGHT, 0.96f, 0.92f, 0.72f, 0f, 1f, LodTier.DETAIL)
            }
            dashX += 10.5f
        }
        // Yellow taxiway centerlines
        mb.addGroundQuad(174f, 0.068f, -14f, 0.35f, 20f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)
        mb.addGroundQuad(236f, 0.068f, -14f, 0.35f, 20f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)

        // 2. ENTERABLE AIRFIELD CONTROL TOWER (cx=156, cz=-14, ground Flight Ops room + 14.5m glazed ATC cab!)
        buildEnterableIndustrialHall(
            mb = mb,
            colliders = colliders,
            doors = doors,
            floorZones = floorZones,
            cx = 156f, cz = -14f, width = 11f, depth = 11f, wallH = 4.2f,
            doorWidth = 2.4f, doorHeight = 2.8f,
            wallColor = Palette.CONCRETE_LIGHT, accentColor = Palette.AIRFIELD_BLUE,
            doorId = "airfield_tower_door",
            buildingName = "AIRFIELD CONTROL TOWER"
        )
        // Interior ATC Flight Operations desks & dynamic screens inside the enterable ground control room
        mb.addBox(156f, 0.20f, -17.6f, 6.8f, 0.88f, 1.15f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, LodTier.DETAIL)
        screenMounts.add(ControlRoomMonitorMount(ControlRoomScreenKind.BASE_ACTIVITY, 154.0f, 1.85f, -19.05f, 2.8f, 1.45f, 0f, "airfield_tower"))
        screenMounts.add(ControlRoomMonitorMount(ControlRoomScreenKind.COMMUNICATIONS, 158.0f, 1.85f, -19.05f, 2.8f, 1.45f, 0f, "airfield_tower"))
        // Tall tapered ATC tower shaft rising above the ground control room (Y = 4.2 -> 14.8m)
        mb.addBox(156f, 4.2f, -14f, 5.2f, 6.4f, 5.2f, MaterialType.CONCRETE, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], 0f, 3f)
        // Flared panoramic glass ATC observation cabin (Y = 10.6 -> 13.8m) with exterior steel walkway
        mb.addBox(156f, 10.6f, -14f, 7.6f, 0.35f, 7.6f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 2f)
        mb.addBox(156f, 10.95f, -14f, 6.4f, 2.55f, 6.4f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 2f)
        // Warm interior glow inside tower cab + angled roof + roof radar dome & red beacon
        mb.addBox(156f, 11.4f, -14f, 4.6f, 1.2f, 4.6f, MaterialType.EMISSIVE_LIGHT, 0.42f, 0.86f, 0.92f, 0f, 1f, LodTier.DETAIL)
        mb.addBox(156f, 13.5f, -14f, 7.8f, 0.42f, 7.8f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f)
        mb.addCylinderY(156f, 13.92f, -14f, 0.22f, 0.14f, 2.4f, 8, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], LodTier.DETAIL)
        mb.addBox(156f, 16.32f, -14f, 0.28f, 0.28f, 0.28f, MaterialType.EMISSIVE_LIGHT, Palette.BEACON_RED[0], Palette.BEACON_RED[1], Palette.BEACON_RED[2], 0f, 1f, LodTier.DETAIL)

        // 3. LARGE AIRCRAFT HANGAR 01 (cx=246, cz=8, 24m x 22m, wide open West-facing entrance)
        buildOpenAircraftHangar(mb, colliders, floorZones, cx = 246f, cz = 8f, width = 24f, depth = 22f)

        // 4. STATIC / CINEMATIC FICTIONAL MILITARY AIRCRAFT DISPLAYS (Purely visual non-combat models!)
        // A. Fictional Military Jet on Jet Apron (cx=238, cz=32, facing West -90 deg toward taxiway)
        addFictionalMilitaryJet(mb, colliders, cx = 238f, cz = 32f, yawDeg = -90f)
        // B. Heavy 4-Engine Military Transport Aircraft on South Apron (cx=248, cz=52, facing West -90 deg)
        addHeavyMilitaryTransport(mb, colliders, cx = 248f, cz = 52f, yawDeg = -90f)
        // C. Fictional Strategic Bomber Display on North-East Display Apron (cx=246, cz=-12, facing West -90 deg)
        addFictionalStrategicBomber(mb, colliders, cx = 246f, cz = -12f, yawDeg = -90f)

        return mb.buildAndUpload()
    }

    /**
     * Reusable enterable industrial hall with wide unobstructed front doorway (zero center posts!),
     * solid perimeter wall colliders, interior ceiling lights, and walkable EnterableFloorZone.
     */
    private fun buildEnterableIndustrialHall(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        doors: MutableList<InteractiveDoor>,
        floorZones: MutableList<EnterableFloorZone>,
        cx: Float,
        cz: Float,
        width: Float,
        depth: Float,
        wallH: Float,
        doorWidth: Float,
        doorHeight: Float,
        wallColor: FloatArray,
        accentColor: FloatArray,
        doorId: String,
        buildingName: String
    ) {
        val hw = width * 0.5f
        val hd = depth * 0.5f
        val wallT = 0.42f
        val floorY = 0.20f

        // Concrete interior slab + smooth entry threshold ramp
        mb.addBox(cx, 0f, cz, width, floorY, depth, MaterialType.CONCRETE, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], 0f, 5f)
        mb.addBox(cx, 0f, cz + hd + 0.75f, doorWidth + 1.4f, 0.10f, 1.5f, MaterialType.CONCRETE, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], 0f, 2f)

        // Back wall (-Z), Left wall (-X), Right wall (+X)
        mb.addBox(cx, floorY, cz - hd + wallT * 0.5f, width, wallH, wallT, MaterialType.CMU_BLOCK, wallColor[0], wallColor[1], wallColor[2], 0f, 4f)
        mb.addBox(cx - hw + wallT * 0.5f, floorY, cz, wallT, wallH, depth - wallT * 2f, MaterialType.CMU_BLOCK, wallColor[0], wallColor[1], wallColor[2], 0f, 4f)
        mb.addBox(cx + hw - wallT * 0.5f, floorY, cz, wallT, wallH, depth - wallT * 2f, MaterialType.CMU_BLOCK, wallColor[0], wallColor[1], wallColor[2], 0f, 4f)

        // Front wall (+Z) split cleanly around the wide unobstructed doorway (ZERO center post!)
        val sideSegW = (width - doorWidth) * 0.5f
        val frontZ = cz + hd - wallT * 0.5f
        if (sideSegW > 0.2f) {
            mb.addBox(cx - hw + sideSegW * 0.5f, floorY, frontZ, sideSegW, wallH, wallT, MaterialType.CMU_BLOCK, wallColor[0], wallColor[1], wallColor[2], 0f, 4f)
            mb.addBox(cx + hw - sideSegW * 0.5f, floorY, frontZ, sideSegW, wallH, wallT, MaterialType.CMU_BLOCK, wallColor[0], wallColor[1], wallColor[2], 0f, 4f)
            colliders.add(AABB(cx - hw, 0f, cz + hd - wallT, cx - doorWidth * 0.5f, floorY + wallH, cz + hd + 0.1f))
            colliders.add(AABB(cx + doorWidth * 0.5f, 0f, cz + hd - wallT, cx + hw, floorY + wallH, cz + hd + 0.1f))
        }
        // Transom wall above doorway
        val transomH = (wallH - doorHeight).coerceAtLeast(0.4f)
        mb.addBox(cx, floorY + doorHeight, frontZ, doorWidth, transomH, wallT, MaterialType.CMU_BLOCK, wallColor[0], wallColor[1], wallColor[2], 0f, 3f)
        // Heavy steel doorframe jambs & lintel (strictly outside doorway opening)
        mb.addBox(cx - doorWidth * 0.5f - 0.12f, floorY, cz + hd + 0.04f, 0.24f, doorHeight, 0.30f, MaterialType.METAL_PAINTED, accentColor[0], accentColor[1], accentColor[2], 0f, 1.5f, LodTier.DETAIL)
        mb.addBox(cx + doorWidth * 0.5f + 0.12f, floorY, cz + hd + 0.04f, 0.24f, doorHeight, 0.30f, MaterialType.METAL_PAINTED, accentColor[0], accentColor[1], accentColor[2], 0f, 1.5f, LodTier.DETAIL)
        mb.addBox(cx, floorY + doorHeight, cz + hd + 0.04f, doorWidth + 0.48f, 0.24f, 0.30f, MaterialType.METAL_PAINTED, accentColor[0], accentColor[1], accentColor[2], 0f, 2f, LodTier.DETAIL)

        // Roof deck + industrial parapet accent band + interior ceiling light strips
        mb.addBox(cx, floorY + wallH, cz, width + 0.5f, 0.36f, depth + 0.5f, MaterialType.METAL_CORRUGATED, Palette.HANGAR_ROOF[0], Palette.HANGAR_ROOF[1], Palette.HANGAR_ROOF[2], 0f, 5f)
        mb.addBox(cx, floorY + wallH - 0.45f, cz + hd + 0.08f, width + 0.2f, 0.38f, 0.16f, MaterialType.METAL_PAINTED, accentColor[0], accentColor[1], accentColor[2], 0f, 4f)
        // Interior overhead emissive LED light strips
        for (lx in floatArrayOf(cx - hw * 0.45f, cx, cx + hw * 0.45f)) {
            mb.addBox(lx, floorY + wallH - 0.14f, cz, 0.45f, 0.10f, depth * 0.65f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], 0f, 2f, LodTier.DETAIL)
        }

        // Back, Left, Right wall colliders
        colliders.add(AABB(cx - hw, 0f, cz - hd - 0.1f, cx + hw, floorY + wallH, cz - hd + wallT))
        colliders.add(AABB(cx - hw - 0.1f, 0f, cz - hd, cx - hw + wallT, floorY + wallH, cz + hd))
        colliders.add(AABB(cx + hw - wallT, 0f, cz - hd, cx + hw + 0.1f, floorY + wallH, cz + hd))

        // Register Interactive Door (overhead industrial roll-up shutter for wide factory bays) & Walkable EnterableFloorZone
        val doorZ = cz + hd - 0.08f
        val doorMotion = if (doorWidth >= 3.6f) DoorMotionType.INDUSTRIAL_ROLLUP else DoorMotionType.SWING_DOUBLE
        doors.add(
            InteractiveDoor(
                id = doorId,
                buildingLabel = buildingName,
                centerX = cx,
                centerY = floorY,
                centerZ = doorZ,
                yawDeg = 0f,
                leftHingeX = cx - doorWidth * 0.5f,
                leftHingeZ = doorZ,
                rightHingeX = cx + doorWidth * 0.5f,
                rightHingeZ = doorZ,
                closedCollider = AABB(cx - doorWidth * 0.5f, floorY, cz + hd - 0.35f, cx + doorWidth * 0.5f, floorY + doorHeight, cz + hd + 0.25f),
                motionType = doorMotion,
                doorWidth = doorWidth,
                doorHeight = doorHeight
            )
        )
        floorZones.add(
            EnterableFloorZone(
                buildingName = buildingName,
                cx = cx,
                cz = cz,
                halfW = hw - 0.3f,
                halfD = hd - 0.3f,
                yawDeg = 0f,
                floorY = floorY,
                rampDepth = 1.6f,
                frontRampHalfWidth = doorWidth * 0.55f
            )
        )
    }

    private fun buildOpenAircraftHangar(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        floorZones: MutableList<EnterableFloorZone>,
        cx: Float,
        cz: Float,
        width: Float,
        depth: Float
    ) {
        val hw = width * 0.5f
        val hd = depth * 0.5f
        val wallH = 7.4f
        val wallT = 0.45f
        mb.addBox(cx, 0f, cz, width, 0.12f, depth, MaterialType.CONCRETE, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], 0f, 5f)
        // North, South, and East rear walls (West face stays wide open for aircraft!)
        mb.addBox(cx, 0.12f, cz - hd + wallT * 0.5f, width, wallH, wallT, MaterialType.METAL_CORRUGATED, Palette.HANGAR_STEEL[0], Palette.HANGAR_STEEL[1], Palette.HANGAR_STEEL[2], 0f, 4f)
        mb.addBox(cx, 0.12f, cz + hd - wallT * 0.5f, width, wallH, wallT, MaterialType.METAL_CORRUGATED, Palette.HANGAR_STEEL[0], Palette.HANGAR_STEEL[1], Palette.HANGAR_STEEL[2], 0f, 4f)
        mb.addBox(cx + hw - wallT * 0.5f, 0.12f, cz, wallT, wallH, depth - wallT * 2f, MaterialType.METAL_CORRUGATED, Palette.HANGAR_STEEL[0], Palette.HANGAR_STEEL[1], Palette.HANGAR_STEEL[2], 0f, 4f)
        // Arched industrial roof spanning North-South along X
        mb.addArchedRoof(cx, 0.12f + wallH, cz, depth, 2.8f, width, 10, MaterialType.METAL_CORRUGATED, Palette.HANGAR_ROOF[0], Palette.HANGAR_ROOF[1], Palette.HANGAR_ROOF[2], 90f)
        // Interior ceiling strip lights & rear maintenance workbenches
        for (lz in floatArrayOf(cz - 5.5f, cz, cz + 5.5f)) {
            mb.addBox(cx, 7.25f, lz, 16f, 0.12f, 0.42f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], 0f, 2f, LodTier.DETAIL)
        }
        mb.addBox(cx + hw - 2.2f, 0.12f, cz, 1.8f, 1.0f, 12.0f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, LodTier.DETAIL)
        colliders.add(AABB(cx - hw, 0f, cz - hd, cx + hw, wallH + 2f, cz - hd + wallT))
        colliders.add(AABB(cx - hw, 0f, cz + hd - wallT, cx + hw, wallH + 2f, cz + hd))
        colliders.add(AABB(cx + hw - wallT, 0f, cz - hd, cx + hw, wallH + 2f, cz + hd))
        floorZones.add(EnterableFloorZone("AIRCRAFT HANGAR", cx, cz, hw - 0.5f, hd - 0.5f, 0f, 0.12f, 1.4f))
    }

    private fun addFictionalMilitaryJet(mb: MeshBuilder, colliders: MutableList<AABB>, cx: Float, cz: Float, yawDeg: Float) {
        val g = Palette.STEEL_GALV
        val d = Palette.STEEL_DARK
        val canopy = Palette.GLASS_TINT
        // Fuselage + tapered nose + canopy + twin swept delta wings + twin vertical tail fins + landing gear
        mb.addBox(cx, 1.25f, cz, 1.65f, 1.05f, 11.2f, MaterialType.METAL_PAINTED, g[0], g[1], g[2], yawDeg, 3f)
        mb.addBox(cx, 1.42f, cz, 1.05f, 0.72f, 14.2f, MaterialType.METAL_PAINTED, d[0], d[1], d[2], yawDeg, 3f)
        // Swept delta wings (wide span perpendicular to fuselage)
        mb.addBox(cx, 1.45f, cz, 10.4f, 0.22f, 4.2f, MaterialType.METAL_PAINTED, g[0], g[1], g[2], yawDeg, 3f)
        mb.addBox(cx, 1.48f, cz, 6.8f, 0.20f, 2.2f, MaterialType.METAL_PAINTED, d[0], d[1], d[2], yawDeg, 2f, LodTier.DETAIL)
        // Cockpit glass canopy
        mb.addBox(cx, 2.25f, cz, 0.96f, 0.62f, 2.8f, MaterialType.GLASS, canopy[0], canopy[1], canopy[2], yawDeg, 1.5f)
        // Twin vertical tail stabilizers
        val rad = yawDeg * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        fun tx(lx: Float, lz: Float) = cx + lx * cosA + lz * sinA
        fun tz(lx: Float, lz: Float) = cz - lx * sinA + lz * cosA
        for (sx in floatArrayOf(-0.95f, 0.95f)) {
            mb.addBox(tx(sx, -4.6f), 2.15f, tz(sx, -4.6f), 0.16f, 2.05f, 2.2f, MaterialType.METAL_PAINTED, d[0], d[1], d[2], yawDeg, 1.5f)
        }
        // Landing gear struts
        for ((lx, lz) in listOf(0f to 4.2f, -1.5f to -1.2f, 1.5f to -1.2f)) {
            mb.addCylinderY(tx(lx, lz), 0f, tz(lx, lz), 0.18f, 0.18f, 1.3f, 6, MaterialType.METAL_PAINTED, d[0], d[1], d[2], LodTier.DETAIL)
        }
        colliders.add(AABB(cx - 6.8f, 0f, cz - 5.2f, cx + 6.8f, 3.6f, cz + 5.2f))
    }

    private fun addHeavyMilitaryTransport(mb: MeshBuilder, colliders: MutableList<AABB>, cx: Float, cz: Float, yawDeg: Float) {
        val body = floatArrayOf(0.46f, 0.50f, 0.44f)
        val dark = Palette.STEEL_DARK
        val rad = yawDeg * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        fun tx(lx: Float, lz: Float) = cx + lx * cosA + lz * sinA
        fun tz(lx: Float, lz: Float) = cz - lx * sinA + lz * cosA
        // Wide cylindrical-box cargo fuselage
        mb.addBox(cx, 1.55f, cz, 3.4f, 3.2f, 17.5f, MaterialType.METAL_PAINTED, body[0], body[1], body[2], yawDeg, 4f)
        mb.addBox(tx(0f, 9.6f), 1.85f, tz(0f, 9.6f), 2.4f, 2.2f, 2.8f, MaterialType.METAL_PAINTED, body[0], body[1], body[2], yawDeg, 2f)
        mb.addBox(tx(0f, 8.9f), 3.35f, tz(0f, 8.9f), 2.2f, 0.85f, 1.4f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], yawDeg, 1.5f)
        // High-mounted transport wings (21m span) + 4 turboprop engine pods
        mb.addBox(cx, 4.35f, cz, 21.5f, 0.42f, 3.4f, MaterialType.METAL_PAINTED, body[0], body[1], body[2], yawDeg, 4f)
        for (ex in floatArrayOf(-7.4f, -3.8f, 3.8f, 7.4f)) {
            mb.addBox(tx(ex, 1.2f), 3.75f, tz(ex, 1.2f), 0.92f, 0.92f, 2.8f, MaterialType.METAL_PAINTED, dark[0], dark[1], dark[2], yawDeg, 1.5f, LodTier.DETAIL)
            mb.addBox(tx(ex, 2.65f), 3.15f, tz(ex, 2.65f), 2.1f, 0.14f, 0.14f, MaterialType.METAL_PAINTED, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], yawDeg, 1f, LodTier.DETAIL)
        }
        // Tall T-tail fin & horizontal stabilizer
        mb.addBox(tx(0f, -8.2f), 4.6f, tz(0f, -8.2f), 0.42f, 4.8f, 3.2f, MaterialType.METAL_PAINTED, body[0], body[1], body[2], yawDeg, 2f)
        mb.addBox(tx(0f, -8.6f), 9.1f, tz(0f, -8.6f), 8.2f, 0.28f, 2.0f, MaterialType.METAL_PAINTED, dark[0], dark[1], dark[2], yawDeg, 2f)
        // Landing gear pods
        for ((lx, lz) in listOf(0f to 7.4f, -2.0f to -1.2f, 2.0f to -1.2f)) {
            mb.addBox(tx(lx, lz), 0f, tz(lx, lz), 0.65f, 1.65f, 1.4f, MaterialType.METAL_PAINTED, dark[0], dark[1], dark[2], yawDeg, 1f, LodTier.DETAIL)
        }
        colliders.add(AABB(cx - 9.8f, 0f, cz - 10.6f, cx + 9.8f, 5.2f, cz + 10.6f))
    }

    private fun addFictionalStrategicBomber(mb: MeshBuilder, colliders: MutableList<AABB>, cx: Float, cz: Float, yawDeg: Float) {
        val charcoal = floatArrayOf(0.24f, 0.27f, 0.29f)
        val trim = Palette.STEEL_GALV
        val rad = yawDeg * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        fun tx(lx: Float, lz: Float) = cx + lx * cosA + lz * sinA
        fun tz(lx: Float, lz: Float) = cz - lx * sinA + lz * cosA
        // Sleek fictional angular flying-wing / strategic display aircraft silhouette (purely visual!)
        mb.addBox(cx, 1.45f, cz, 2.6f, 1.45f, 15.8f, MaterialType.METAL_PAINTED, charcoal[0], charcoal[1], charcoal[2], yawDeg, 4f)
        mb.addBox(tx(0f, 6.2f), 2.55f, tz(0f, 6.2f), 1.8f, 0.65f, 2.6f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], yawDeg, 1.5f)
        // Wide swept wing sections
        mb.addBox(cx, 1.85f, cz, 19.6f, 0.34f, 5.2f, MaterialType.METAL_PAINTED, charcoal[0], charcoal[1], charcoal[2], yawDeg, 4f)
        mb.addBox(tx(0f, -2.6f), 1.88f, tz(0f, -2.6f), 13.5f, 0.30f, 3.4f, MaterialType.METAL_PAINTED, trim[0], trim[1], trim[2], yawDeg, 3f, LodTier.DETAIL)
        // Quad dorsal engine intakes & single tall fin
        for (ex in floatArrayOf(-3.2f, -1.9f, 1.9f, 3.2f)) {
            mb.addBox(tx(ex, -1.8f), 2.15f, tz(ex, -1.8f), 0.78f, 0.68f, 3.2f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1.5f, LodTier.DETAIL)
        }
        mb.addBox(tx(0f, -7.2f), 2.8f, tz(0f, -7.2f), 0.28f, 3.6f, 3.0f, MaterialType.METAL_PAINTED, charcoal[0], charcoal[1], charcoal[2], yawDeg, 2f)
        // Display landing struts
        for ((lx, lz) in listOf(0f to 5.6f, -2.6f to -1.5f, 2.6f to -1.5f)) {
            mb.addCylinderY(tx(lx, lz), 0f, tz(lx, lz), 0.22f, 0.22f, 1.5f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], LodTier.DETAIL)
        }
        colliders.add(AABB(cx - 8.6f, 0f, cz - 9.8f, cx + 8.6f, 4.2f, cz + 9.8f))
    }

    private fun addTallRadioTower(mb: MeshBuilder, colliders: MutableList<AABB>, cx: Float, cz: Float) {
        val red = Palette.HAZARD_RED
        val white = Palette.MARKING_WHITE
        val steel = Palette.STEEL_GALV
        // Reinforced concrete equipment shelter & fenced pad at base of tower
        mb.addBox(cx, 0f, cz, 6.2f, 0.24f, 6.2f, MaterialType.CONCRETE, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], 0f, 2f)
        mb.addBox(cx + 1.8f, 0.24f, cz + 1.4f, 2.4f, 2.2f, 2.2f, MaterialType.CMU_BLOCK, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], 0f, 2f, LodTier.DETAIL)
        // 4 tapered steel lattice legs (alternating aviation red & white up to 28m!)
        val segs = 7
        val totalH = 28.0f
        val segH = totalH / segs
        for (s in 0 until segs) {
            val y0 = 0.24f + s * segH
            val t0 = s.toFloat() / segs
            val t1 = (s + 1).toFloat() / segs
            val halfSpan = 2.0f * (1f - t0 * 0.78f)
            val col = if (s % 2 == 0) red else white
            for (sx in floatArrayOf(-halfSpan, halfSpan)) {
                for (sz in floatArrayOf(-halfSpan, halfSpan)) {
                    mb.addBox(cx + sx, y0, cz + sz, 0.16f, segH + 0.08f, 0.16f, MaterialType.METAL_PAINTED, col[0], col[1], col[2], 0f, 1f)
                }
            }
            // Horizontal ring collar at top of each segment
            val topHalf = 2.0f * (1f - t1 * 0.78f)
            mb.addBox(cx, y0 + segH - 0.12f, cz - topHalf, topHalf * 2f, 0.12f, 0.12f, MaterialType.METAL_PAINTED, steel[0], steel[1], steel[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(cx, y0 + segH - 0.12f, cz + topHalf, topHalf * 2f, 0.12f, 0.12f, MaterialType.METAL_PAINTED, steel[0], steel[1], steel[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(cx - topHalf, y0 + segH - 0.12f, cz, 0.12f, 0.12f, topHalf * 2f, MaterialType.METAL_PAINTED, steel[0], steel[1], steel[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(cx + topHalf, y0 + segH - 0.12f, cz, 0.12f, 0.12f, topHalf * 2f, MaterialType.METAL_PAINTED, steel[0], steel[1], steel[2], 0f, 1f, LodTier.DETAIL)
        }
        // Microwave dishes & directional relay booms at Y = 16m & 22m
        for ((dy, dxOff) in listOf(16.2f to 1.25f, 22.0f to -0.95f)) {
            mb.addCylinderY(cx + dxOff, dy, cz, 0.85f, 0.85f, 0.32f, 10, MaterialType.METAL_PAINTED, white[0], white[1], white[2], LodTier.DETAIL)
            mb.addBox(cx, dy + 0.6f, cz, 3.6f, 0.10f, 0.10f, MaterialType.METAL_PAINTED, steel[0], steel[1], steel[2], 0f, 1f, LodTier.DETAIL)
        }
        // Tall upper lightning/comms spire & glowing red aviation warning beacons (mid & tip)
        mb.addCylinderY(cx, totalH + 0.24f, cz, 0.10f, 0.04f, 4.2f, 6, MaterialType.METAL_PAINTED, steel[0], steel[1], steel[2], LodTier.DETAIL)
        mb.addBox(cx, totalH + 4.44f, cz, 0.34f, 0.34f, 0.34f, MaterialType.EMISSIVE_LIGHT, Palette.BEACON_RED[0], Palette.BEACON_RED[1], Palette.BEACON_RED[2], 0f, 1f)
        mb.addBox(cx, 16.5f, cz, 0.28f, 0.28f, 0.28f, MaterialType.EMISSIVE_LIGHT, Palette.BEACON_RED[0], Palette.BEACON_RED[1], Palette.BEACON_RED[2], 0f, 1f, LodTier.DETAIL)
        colliders.add(AABB(cx - 3.2f, 0f, cz - 3.2f, cx + 3.2f, 4.5f, cz + 3.2f))
    }

    private fun addHqRoofAntennaNetwork(mb: MeshBuilder, cx: Float, roofY: Float, cz: Float) {
        val steel = Palette.STEEL_GALV
        val white = Palette.MARKING_WHITE
        // 3 rooftop comms masts with dipole crossbars spanning the HQ roof cleanly (preserving HQ silhouette!)
        for ((ox, h) in listOf(-10.5f to 5.4f, 0f to 7.2f, 10.5f to 5.4f)) {
            mb.addCylinderY(cx + ox, roofY, cz, 0.12f, 0.06f, h, 6, MaterialType.METAL_PAINTED, steel[0], steel[1], steel[2], LodTier.DETAIL)
            mb.addBox(cx + ox, roofY + h * 0.65f, cz, 2.4f, 0.08f, 0.08f, MaterialType.METAL_PAINTED, steel[0], steel[1], steel[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(cx + ox, roofY + h * 0.85f, cz, 0.08f, 0.08f, 2.2f, MaterialType.METAL_PAINTED, steel[0], steel[1], steel[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(cx + ox, roofY + h, cz, 0.22f, 0.22f, 0.22f, MaterialType.EMISSIVE_LIGHT, Palette.BEACON_RED[0], Palette.BEACON_RED[1], Palette.BEACON_RED[2], 0f, 1f, LodTier.DETAIL)
        }
        // Dual rooftop satellite communication dishes flanking the central mast
        for (sx in floatArrayOf(-5.2f, 5.2f)) {
            mb.addCylinderY(cx + sx, roofY, cz - 1.5f, 0.26f, 0.18f, 1.35f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], LodTier.DETAIL)
            mb.addDome(cx + sx, roofY + 1.25f, cz - 1.5f, 1.15f, 0.55f, 1.15f, 4, 8, MaterialType.METAL_PAINTED, white[0], white[1], white[2], LodTier.DETAIL)
        }
    }
}
