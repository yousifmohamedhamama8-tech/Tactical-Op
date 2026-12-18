package com.example.engine

import com.example.world.Palette
import com.example.world.VehicleCategory
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class VehicleMeshSet(
    val chassis: SectorRenderChunk,
    val headlightsOff: SectorRenderChunk,
    val headlightsOn: SectorRenderChunk,
    val headlightBeams: SectorRenderChunk,
    val tailLightsOn: SectorRenderChunk,
    val brakeLightsOff: SectorRenderChunk,
    val brakeLightsOn: SectorRenderChunk,
    val turnLeftOn: SectorRenderChunk,
    val turnRightOn: SectorRenderChunk,
    val cockpitInterior: SectorRenderChunk,
    val dashboardBinnacle: SectorRenderChunk,
    val driverSeat: SectorRenderChunk,
    val steeringWheel: SectorRenderChunk,
    val wheel: SectorRenderChunk
) {
    fun release() {
        chassis.release()
        headlightsOff.release()
        headlightsOn.release()
        headlightBeams.release()
        tailLightsOn.release()
        brakeLightsOff.release()
        brakeLightsOn.release()
        turnLeftOn.release()
        turnRightOn.release()
        cockpitInterior.release()
        dashboardBinnacle.release()
        driverSeat.release()
        steeringWheel.release()
        wheel.release()
    }
}

data class Phase3DynamicMeshes(
    val vehicles: Map<VehicleCategory, VehicleMeshSet>,
    val muzzleFlash: SectorRenderChunk,
    val sparkEffect: SectorRenderChunk,
    val smokePuff: SectorRenderChunk,
    val simMainCylinder: SectorRenderChunk,
    val simCylinderCap: SectorRenderChunk,
    val simSupportJacks: SectorRenderChunk,
    val simMissile: SectorRenderChunk,
    val simFlame: SectorRenderChunk,
    val mechanicToolbox: SectorRenderChunk,
    val gaugeNeedle: SectorRenderChunk,
    val dashLedAmber: SectorRenderChunk,
    val dashLedCyan: SectorRenderChunk,
    val dashLedRed: SectorRenderChunk,
    val dashLedGreen: SectorRenderChunk,
    val tankTrackPad: SectorRenderChunk,
    val cargoCrateProp: SectorRenderChunk,
    val spotlightCone: SectorRenderChunk,
    val searchlightMountPedestal: SectorRenderChunk,
    val searchlightTurretHeadOff: SectorRenderChunk,
    val searchlightTurretHeadOn: SectorRenderChunk,
    // Update 11 Part 3: Hydraulic lift arms for dual 4-bay missile vehicles + animated factory props
    val simHydraulicLiftArms: SectorRenderChunk,
    val factoryRobotArm: SectorRenderChunk,
    val factoryConveyorCrate: SectorRenderChunk
) {
    fun release() {
        vehicles.values.forEach { it.release() }
        muzzleFlash.release()
        sparkEffect.release()
        smokePuff.release()
        simMainCylinder.release()
        simCylinderCap.release()
        simSupportJacks.release()
        simMissile.release()
        simFlame.release()
        mechanicToolbox.release()
        gaugeNeedle.release()
        dashLedAmber.release()
        dashLedCyan.release()
        dashLedRed.release()
        dashLedGreen.release()
        tankTrackPad.release()
        cargoCrateProp.release()
        spotlightCone.release()
        searchlightMountPedestal.release()
        searchlightTurretHeadOff.release()
        searchlightTurretHeadOn.release()
        simHydraulicLiftArms.release()
        factoryRobotArm.release()
        factoryConveyorCrate.release()
    }
}

/**
 * Shared millimeter-accurate local coordinates for the physical 3D vehicle dashboard cluster
 * embedded directly inside every drivable vehicle cabin (zero floating UI gauges).
 * Note: Vehicle forward is +Z; looking forward (+Z), driver's LEFT is +X and RIGHT is -X.
 */
object CockpitDashboardLayout {
    // Phase 10: Moderate ergonomic backward tilt (15 deg around local +X) so the entire instrument
    // cluster angles naturally upward toward the driver's eyes while improving forward windshield view!
    const val DASHBOARD_TILT_DEG = 15.0f

    const val BINNACLE_Y_OFFSET = 0.525f   // Lowered slightly + tilted back 15 deg for wider forward road sightline
    const val BINNACLE_Z_OFFSET = 0.525f   // Ahead of seatLocalZ (face of physical instrument dials)
    const val DIAL_FACE_Z_FRONT = -0.004f  // Textured physical dial plate seated inside metallic bezel
    const val NEEDLE_Z_FRONT = -0.011f     // Precision 3D needle hovering cleanly in front of dial face
    const val LED_Z_FRONT = -0.008f        // Physical indicator pips seated cleanly in center bezel

    // 5 Physical Dial Offsets (dx relative to seatLocalX, dy relative to baseY + BINNACLE_Y_OFFSET, radius)
    const val SPEEDO_DX = 0.112f
    const val SPEEDO_DY = 0.006f
    const val SPEEDO_RADIUS = 0.070f

    const val RPM_DX = -0.112f
    const val RPM_DY = 0.006f
    const val RPM_RADIUS = 0.070f

    const val FUEL_DX = 0.236f
    const val FUEL_DY = -0.002f
    const val FUEL_RADIUS = 0.044f

    const val TEMP_DX = -0.232f
    const val TEMP_DY = 0.032f
    const val TEMP_RADIUS = 0.035f

    const val BATT_DX = -0.232f
    const val BATT_DY = -0.036f
    const val BATT_RADIUS = 0.034f

    // Center Indicator & Gear Bezel Quad dimensions (seated between Speedometer and RPM)
    const val CENTER_BEZEL_W = 0.084f
    const val CENTER_BEZEL_H = 0.130f
    const val CENTER_BEZEL_DY = 0.004f

    // Physical Center Indicator Lamps & Gear Display Slots (dx relative to seatLocalX)
    const val LED_LEFT_TURN_DX = 0.029f
    const val LED_HEADLIGHT_DX = 0.010f
    const val LED_BRAKE_DX = -0.010f
    const val LED_RIGHT_TURN_DX = -0.029f
    const val LED_TOP_ROW_DY = 0.042f

    const val LED_WARN_DX = 0.0f
    const val LED_WARN_DY = 0.011f

    // Gear R / N / D physical lit indicator slots
    const val GEAR_R_DX = 0.023f
    const val GEAR_N_DX = 0.0f
    const val GEAR_D_DX = -0.023f
    const val GEAR_ROW_DY = -0.036f

    // Physical Millimeter Dimensions of Indicator Bulbs (eliminates the old 1.0m unscaled cyan cube bug!)
    const val LED_UNIT_WIDTH = 0.010f
    const val LED_UNIT_HEIGHT = 0.010f
    const val LED_UNIT_DEPTH = 0.005f

    // Center Console Ruggedized Military Radio Faceplate (relative to vehicle origin)
    const val RADIO_X = 0.08f
    const val RADIO_Y_OFFSET = 0.34f       // Relative to seatLocalY
    const val RADIO_W = 0.27f
    const val RADIO_H = 0.14f

    // Steering wheel mount (lowered slightly so upper rim never obscures gauges)
    const val STEER_Y_OFFSET = 0.325f
    const val STEER_Z_OFFSET = 0.355f
}

/**
 * Builds detailed 3D PBR meshes for all 6 drivable military vehicle categories:
 * - Exterior chassis, animated wheels, headlights, translucent volumetric beam cones,
 *   tail lights, bright brake lights, and left/right amber turn signal indicators.
 * - Purpose-built 3D interior cockpit cabin with PHYSICAL embedded dashboard gauges
 *   (Speedometer, RPM, Fuel, Temp, Battery, Gear slots, indicator lamps, HVAC vents,
 *   toggle switches) + rotating 3D steering wheel & live rotating 3D gauge needles.
 * - Phase 06 Pad 01 stationary launch cylinder + hinged top cover + separate emerging fictional missile.
 */
object VehicleMeshesBuilder {

    fun buildAll(): Phase3DynamicMeshes {
        val vehMap = LinkedHashMap<VehicleCategory, VehicleMeshSet>()
        for (cat in VehicleCategory.entries) {
            vehMap[cat] = buildVehicleMeshSet(cat)
        }
        return Phase3DynamicMeshes(
            vehicles = vehMap,
            muzzleFlash = buildMuzzleFlash(),
            sparkEffect = buildSparkEffect(),
            smokePuff = buildSmokePuff(),
            simMainCylinder = buildSimMainCylinderProp(),
            simCylinderCap = buildSimCylinderCapProp(),
            simSupportJacks = buildSimSupportJacksProp(),
            simMissile = buildSimMissileProp(),
            simFlame = buildSimFlame(),
            mechanicToolbox = buildMechanicToolbox(),
            gaugeNeedle = buildGaugeNeedleMesh(),
            dashLedAmber = buildDashLedMesh(1.0f, 0.72f, 0.12f),
            dashLedCyan = buildDashLedMesh(0.24f, 0.90f, 1.0f),
            dashLedRed = buildDashLedMesh(1.0f, 0.22f, 0.16f),
            dashLedGreen = buildDashLedMesh(0.32f, 0.95f, 0.48f),
            tankTrackPad = buildTankTrackPadMesh(),
            cargoCrateProp = buildCargoCrateProp(),
            spotlightCone = buildSpotlightConeMesh(),
            searchlightMountPedestal = buildSearchlightMountPedestalMesh(),
            searchlightTurretHeadOff = buildSearchlightTurretMesh(lit = false),
            searchlightTurretHeadOn = buildSearchlightTurretMesh(lit = true),
            simHydraulicLiftArms = buildSimHydraulicLiftArmsProp(),
            factoryRobotArm = buildFactoryRobotArmProp(),
            factoryConveyorCrate = buildFactoryConveyorCrateProp()
        )
    }

    private fun buildVehicleMeshSet(cat: VehicleCategory): VehicleMeshSet {
        val body = MeshBuilder("veh_body_${cat.name}")
        val hlOff = MeshBuilder("veh_hl_off_${cat.name}")
        val hlOn = MeshBuilder("veh_hl_on_${cat.name}")
        val hlBeams = MeshBuilder("veh_hl_beams_${cat.name}")
        val tlOn = MeshBuilder("veh_tl_on_${cat.name}")
        val blOff = MeshBuilder("veh_bl_off_${cat.name}")
        val blOn = MeshBuilder("veh_bl_on_${cat.name}")
        val turnL = MeshBuilder("veh_turn_l_${cat.name}")
        val turnR = MeshBuilder("veh_turn_r_${cat.name}")

        val w = cat.halfWidth * 2f
        val l = cat.halfLength * 2f
        val zFront = cat.halfLength
        val zRear = -cat.halfLength

        val cabPaint: FloatArray = when (cat) {
            VehicleCategory.TRANSPORT_TRUCK -> Palette.OLIVE_DRAB
            VehicleCategory.UTILITY_4X4 -> Palette.KHAKI_SAND
            VehicleCategory.PERSONNEL_CARRIER -> Palette.OLIVE_DARK
            VehicleCategory.MAINTENANCE_TRUCK -> Palette.HANGAR_STEEL
            VehicleCategory.HEAVY_HAULER -> Palette.OLIVE_DARK
            VehicleCategory.SUPPORT_VAN -> Palette.CONCRETE_LIGHT
            VehicleCategory.MBT_FALCON -> Palette.OLIVE_DARK
            VehicleCategory.LT_JACKAL -> Palette.KHAKI_SAND
            VehicleCategory.HBT_TITAN -> Palette.OLIVE_DRAB
        }

        when (cat) {
            VehicleCategory.TRANSPORT_TRUCK -> {
                val c = Palette.OLIVE_DRAB
                body.addBox(0f, 0.58f, 0f, w * 0.78f, 0.36f, l * 0.94f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, skipBottom = false)
                body.addBox(0f, 0.94f, 1.85f, w * 0.92f, 1.25f, 2.25f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2.5f)
                body.addBox(0f, 1.55f, 1.55f, w * 0.88f, 1.05f, 1.55f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2f)
                body.addBox(0f, 1.68f, 2.34f, w * 0.76f, 0.68f, 0.12f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
                // Phase 09 upgraded radiator grille, front tow shackles, wheel arches, cab mirrors & door handles
                body.addBox(0f, 1.04f, zFront - 0.56f, w * 0.62f, 0.44f, 0.12f, MaterialType.METAL_CORRUGATED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f)
                body.addBox(0f, 0.72f, zFront + 0.05f, w * 0.96f, 0.38f, 0.24f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
                for (sx in floatArrayOf(-1f, 1f)) {
                    body.addBox(sx * (w * 0.49f), 1.48f, 1.55f, 0.06f, 0.12f, 0.22f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f)
                    body.addBox(sx * (w * 0.55f), 1.82f, 2.15f, 0.16f, 0.28f, 0.06f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
                    // Rear troop bed steel mudguards & interior folding wooden/olive troop benches (visible from rear!)
                    body.addBox(sx * (w * 0.46f), 0.96f, -1.65f, 0.12f, 0.14f, 2.85f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
                    body.addBox(sx * (w * 0.36f), 1.38f, -1.25f, 0.34f, 0.10f, 3.85f, MaterialType.METAL_PAINTED, Palette.KHAKI_SAND[0] * 0.85f, Palette.KHAKI_SAND[1] * 0.85f, Palette.KHAKI_SAND[2] * 0.85f, 0f, 2f)
                }
                // Rear troop cargo bed with open-back canopy framing so boarded troops sit visibly inside!
                body.addBox(0f, 0.96f, -1.25f, w * 0.96f, 0.32f, 4.35f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 2.5f)
                body.addBox(-w * 0.46f, 1.28f, -1.25f, 0.12f, 0.65f, 4.30f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 2f)
                body.addBox(w * 0.46f, 1.28f, -1.25f, 0.12f, 0.65f, 4.30f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 2f)
                body.addBox(0f, 1.28f, 0.85f, w * 0.92f, 1.55f, 0.12f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 2f)
                // Canvas side tarps & arched canopy roof with open rear entrance
                body.addBox(-w * 0.46f, 1.92f, -1.25f, 0.10f, 0.96f, 4.25f, MaterialType.CMU_BLOCK, Palette.KHAKI_SAND[0], Palette.KHAKI_SAND[1], Palette.KHAKI_SAND[2], 0f, 2.5f)
                body.addBox(w * 0.46f, 1.92f, -1.25f, 0.10f, 0.96f, 4.25f, MaterialType.CMU_BLOCK, Palette.KHAKI_SAND[0], Palette.KHAKI_SAND[1], Palette.KHAKI_SAND[2], 0f, 2.5f)
                body.addArchedRoof(0f, 2.86f, -1.25f, w * 0.94f, 0.36f, 4.25f, 6, MaterialType.CMU_BLOCK, Palette.KHAKI_SAND[0], Palette.KHAKI_SAND[1], Palette.KHAKI_SAND[2], 0f)
                // Rear steel step ladder, wheel arches, cab side windows & roof visor (Phase 10 visual polish)
                body.addBox(0f, 0.56f, zRear - 0.12f, 0.86f, 0.08f, 0.24f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
                body.addBox(0f, 1.66f, 1.60f, w * 0.90f, 0.58f, 1.02f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
                body.addBox(0f, 2.52f, 2.38f, w * 0.88f, 0.09f, 0.24f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
                for (sx in floatArrayOf(-1f, 1f)) {
                    body.addBox(sx * (w * 0.49f), 1.04f, 2.15f, 0.16f, 0.14f, 1.25f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
                    body.addBox(sx * (w * 0.47f), 1.58f, 1.55f, 0.03f, 0.96f, 0.04f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
                }
            }

            VehicleCategory.UTILITY_4X4 -> {
                val c = Palette.KHAKI_SAND
                body.addBox(0f, 0.44f, 0f, w * 0.82f, 0.34f, l * 0.92f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, skipBottom = false)
                body.addBox(0f, 0.78f, 0f, w * 0.96f, 0.72f, l * 0.94f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2.2f)
                body.addBox(0f, 1.48f, -0.25f, w * 0.86f, 0.74f, 2.35f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2f)
                body.addBox(0f, 1.56f, 0.95f, w * 0.74f, 0.56f, 0.12f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
                body.addBox(0f, 1.56f, -0.25f, w * 0.89f, 0.50f, 1.85f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
                body.addBox(0f, 2.22f, -0.35f, w * 0.72f, 0.14f, 1.75f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
                // Phase 09 upgraded bullbar grille, wheel flares, spare tire, side mirrors, door handles & radio whip
                body.addBox(0f, 0.88f, zFront - 0.04f, w * 0.62f, 0.42f, 0.10f, MaterialType.METAL_CORRUGATED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
                body.addBox(0f, 0.62f, zFront + 0.06f, w * 0.92f, 0.34f, 0.22f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
                body.addCylinderHorizontal(0f, 1.18f, zRear - 0.12f, 0.38f, 0.22f, 12, 0f, MaterialType.ASPHALT, 0.15f, 0.15f, 0.16f)
                for (sx in floatArrayOf(-1f, 1f)) {
                    body.addBox(sx * (w * 0.50f), 1.16f, 0.22f, 0.05f, 0.10f, 0.20f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
                    body.addBox(sx * (w * 0.53f), 1.56f, 0.78f, 0.14f, 0.20f, 0.06f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
                    body.addBox(sx * (w * 0.49f), 0.78f, 0f, 0.09f, 0.12f, l * 0.82f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
                }
                body.addCylinderY(w * 0.38f, 1.50f, -1.65f, 0.02f, 0.01f, 1.55f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
                // Phase 10: Wheel arch flares, rear step bumper, hood intake louvers & roof tactical lightbar
                body.addBox(0f, 0.62f, zRear - 0.05f, w * 0.92f, 0.26f, 0.20f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
                body.addBox(0f, 1.52f, 1.48f, w * 0.44f, 0.06f, 0.54f, MaterialType.METAL_CORRUGATED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
                body.addBox(0f, 2.34f, 0.38f, 0.86f, 0.10f, 0.14f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
            }

            VehicleCategory.PERSONNEL_CARRIER -> {
                val c = Palette.OLIVE_DARK
                body.addBox(0f, 0.56f, 0f, w * 0.92f, 0.72f, l * 0.95f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2.5f, skipBottom = false)
                body.addBox(0f, 1.24f, -0.15f, w * 0.94f, 0.92f, l * 0.86f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2.5f)
                // Observation cupola & communications mast (fictional administrative APC)
                body.addCylinderY(0f, 2.16f, 0.45f, 0.68f, 0.62f, 0.48f, 10, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2])
                body.addBox(0f, 1.65f, zFront - 0.55f, w * 0.68f, 0.28f, 0.16f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
                // Phase 09 upgraded sloped armor fenders, side vision ports, stowage racks, twin antennas & rear boarding ramp trim
                for (sx in floatArrayOf(-1f, 1f)) {
                    body.addBox(sx * (w * 0.49f), 1.38f, -0.35f, 0.08f, 0.22f, 3.6f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2f)
                    body.addBox(sx * (w * 0.48f), 1.78f, -0.65f, 0.08f, 0.18f, 1.85f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1f)
                    body.addBox(sx * (w * 0.42f), 2.18f, -1.65f, 0.03f, 1.15f, 0.03f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
                }
                // Rear hydraulic boarding ramp door frame, yellow safety chevron strip & Phase 10 wheel-well guards + interior bench silhouettes
                body.addBox(0f, 1.02f, zRear - 0.04f, w * 0.72f, 1.15f, 0.16f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f)
                body.addBox(0f, 0.88f, zRear - 0.13f, w * 0.68f, 0.12f, 0.05f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
                body.addBox(0f, 0.96f, zFront + 0.06f, w * 0.92f, 0.28f, 0.22f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
                for (sx in floatArrayOf(-1f, 1f)) {
                    body.addBox(sx * (w * 0.49f), 1.02f, 0f, 0.14f, 0.14f, l * 0.86f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f)
                }
            }

            VehicleCategory.MAINTENANCE_TRUCK -> {
                val c = Palette.HANGAR_STEEL
                body.addBox(0f, 0.54f, 0f, w * 0.80f, 0.34f, l * 0.94f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, skipBottom = false)
                body.addBox(0f, 0.88f, 1.65f, w * 0.92f, 1.48f, 2.15f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2.2f)
                body.addBox(0f, 1.55f, 2.74f, w * 0.78f, 0.64f, 0.12f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
                body.addBox(0f, 2.38f, 1.65f, 0.72f, 0.20f, 0.26f, MaterialType.EMISSIVE_LIGHT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
                body.addBox(0f, 0.90f, -1.25f, w * 0.96f, 0.92f, 3.85f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2.2f)
                body.addBox(0f, 1.82f, -1.45f, 0.44f, 0.44f, 3.15f, MaterialType.METAL_PAINTED, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f)
                // Phase 09 upgraded hydraulic crane base, side tool lockers, cab mirrors & radiator grille
                body.addCylinderY(0f, 1.78f, -0.25f, 0.36f, 0.32f, 0.48f, 10, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
                body.addBox(0f, 1.02f, zFront - 0.48f, w * 0.64f, 0.40f, 0.10f, MaterialType.METAL_CORRUGATED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
                for (sx in floatArrayOf(-1f, 1f)) {
                    body.addBox(sx * (w * 0.50f), 1.06f, -1.25f, 0.08f, 0.52f, 3.2f, MaterialType.METAL_CORRUGATED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 2f)
                    body.addBox(sx * (w * 0.54f), 1.66f, 2.35f, 0.16f, 0.26f, 0.06f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
                }
                body.addBox(0f, 0.68f, zFront + 0.05f, w * 0.96f, 0.34f, 0.24f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1.5f)
            }

            VehicleCategory.HEAVY_HAULER -> {
                val c = Palette.OLIVE_DARK
                body.addBox(0f, 0.62f, 0f, w * 0.84f, 0.42f, l * 0.96f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2.5f, skipBottom = false)
                body.addBox(0f, 1.04f, 2.40f, w * 0.96f, 1.68f, 2.70f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2.5f)
                body.addBox(0f, 1.78f, 3.77f, w * 0.84f, 0.76f, 0.12f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
                body.addBox(0f, 1.04f, -1.55f, w * 0.98f, 0.34f, 5.05f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2.5f)
                body.addBox(0f, 1.38f, -1.55f, w * 0.88f, 1.65f, 4.55f, MaterialType.METAL_CORRUGATED, Palette.KHAKI_SAND[0], Palette.KHAKI_SAND[1], Palette.KHAKI_SAND[2], 0f, 2.5f)
                // Phase 09 upgraded twin exhaust stacks, heavy front grille, cab visor & side fuel tanks
                for (sx in floatArrayOf(-1f, 1f)) {
                    body.addCylinderY(sx * (w * 0.48f), 1.15f, 0.96f, 0.08f, 0.08f, 1.95f, 8, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2])
                    body.addCylinderHorizontal(sx * (w * 0.44f), 0.78f, 0.45f, 0.24f, 1.15f, 10, 0f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
                    body.addBox(sx * (w * 0.56f), 1.96f, 3.30f, 0.18f, 0.32f, 0.06f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
                }
                body.addBox(0f, 2.58f, 3.82f, w * 0.92f, 0.14f, 0.32f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
                body.addBox(0f, 0.74f, zFront + 0.05f, w * 0.96f, 0.42f, 0.26f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
            }

            VehicleCategory.SUPPORT_VAN -> {
                val c = Palette.CONCRETE_LIGHT
                body.addBox(0f, 0.48f, 0f, w * 0.84f, 0.34f, l * 0.94f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, skipBottom = false)
                body.addBox(0f, 0.82f, -0.15f, w * 0.96f, 1.68f, l * 0.92f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2.5f)
                body.addBox(0f, 1.25f, -0.15f, w * 0.98f, 0.24f, l * 0.90f, MaterialType.MARKING_PAINT, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2f)
                body.addBox(0f, 1.62f, zFront - 0.16f, w * 0.82f, 0.70f, 0.12f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
                body.addCylinderY(0f, 2.50f, -0.65f, 0.56f, 0.48f, 0.30f, 10, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2])
                // Phase 09 upgraded roof HVAC pod, side mirrors, rear double-door trim & front radiator grille
                body.addBox(0f, 2.50f, 0.85f, 0.88f, 0.22f, 0.76f, MaterialType.METAL_PAINTED, Palette.HANGAR_STEEL[0], Palette.HANGAR_STEEL[1], Palette.HANGAR_STEEL[2], 0f, 1.5f)
                body.addBox(0f, 0.96f, zFront - 0.04f, w * 0.64f, 0.34f, 0.08f, MaterialType.METAL_CORRUGATED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
                for (sx in floatArrayOf(-1f, 1f)) {
                    body.addBox(sx * (w * 0.53f), 1.68f, 1.95f, 0.14f, 0.24f, 0.06f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
                    body.addBox(sx * (w * 0.49f), 1.38f, 1.35f, 0.05f, 0.10f, 0.22f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
                }
                body.addBox(0f, 0.64f, zFront + 0.04f, w * 0.94f, 0.30f, 0.20f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
            }

            // === PHASE 09: 3 DISTINCT FICTIONAL MILITARY TRACKED TANKS (NON-COMBAT ADMINISTRATIVE SIMULATION) ===
            VehicleCategory.MBT_FALCON -> {
                val c = Palette.OLIVE_DARK
                // Track assemblies & armored side skirts (left & right)
                for (sx in floatArrayOf(-1f, 1f)) {
                    // Continuous dark rubberized track belt loop
                    body.addBox(sx * 1.36f, 0.06f, 0f, 0.54f, 0.84f, l * 0.88f, MaterialType.ASPHALT, 0.13f, 0.14f, 0.14f, 0f, 2.5f, skipBottom = false)
                    // Heavy armored side skirt plates with tactical yellow hazard stripe
                    body.addBox(sx * 1.56f, 0.56f, 0.05f, 0.16f, 0.56f, l * 0.89f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2.5f)
                    body.addBox(sx * 1.64f, 0.92f, 0.05f, 0.04f, 0.10f, l * 0.84f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2f)
                }
                // Main armored low-profile hull & sloped front glacis
                body.addBox(0f, 0.48f, -0.05f, w * 0.76f, 0.78f, l * 0.92f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 3f, skipBottom = false)
                body.addBox(0f, 1.24f, 0.15f, w * 0.72f, 0.26f, l * 0.78f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2.5f)
                // Driver forward armored vision hood & rear engine deck cooling louvers
                body.addBox(0f, 1.46f, 2.25f, 0.76f, 0.22f, 0.52f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1f)
                body.addBox(0f, 1.50f, -2.10f, w * 0.62f, 0.14f, 1.85f, MaterialType.METAL_CORRUGATED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f)
                // Fictional Non-Operational Main Turret & Decorative Barrel (visual armored hull identity)
                body.addBox(0f, 1.50f, -0.18f, 2.24f, 0.72f, 2.65f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2.5f)
                body.addBox(0f, 1.60f, 1.20f, 1.45f, 0.52f, 0.68f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2f)
                body.addCylinderHorizontal(0f, 1.84f, 3.35f, 0.11f, 3.85f, 12, 0f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
                body.addCylinderHorizontal(0f, 1.84f, 2.65f, 0.15f, 0.58f, 12, 0f, MaterialType.METAL_PAINTED, c[0], c[1], c[2])
                // Commander hatch cupola, twin comms antennas & turret bustle rack
                body.addCylinderY(-0.55f, 2.22f, -0.35f, 0.36f, 0.34f, 0.22f, 10, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
                body.addBox(0f, 1.68f, -1.78f, 1.85f, 0.44f, 0.62f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
                body.addCylinderY(0.88f, 2.22f, -1.25f, 0.02f, 0.01f, 1.65f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
            }

            VehicleCategory.LT_JACKAL -> {
                val c = Palette.KHAKI_SAND
                // Agile desert-tan tracked recon hull
                for (sx in floatArrayOf(-1f, 1f)) {
                    body.addBox(sx * 1.16f, 0.05f, 0f, 0.44f, 0.72f, l * 0.86f, MaterialType.ASPHALT, 0.14f, 0.15f, 0.15f, 0f, 2f, skipBottom = false)
                    body.addBox(sx * 1.32f, 0.48f, 0f, 0.14f, 0.44f, l * 0.88f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2f)
                }
                body.addBox(0f, 0.42f, 0f, w * 0.74f, 0.76f, l * 0.90f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2.5f, skipBottom = false)
                body.addBox(0f, 1.18f, 0.05f, w * 0.70f, 0.22f, l * 0.74f, MaterialType.METAL_PAINTED, Palette.CONCRETE_SAND[0], Palette.CONCRETE_SAND[1], Palette.CONCRETE_SAND[2], 0f, 2f)
                body.addBox(-0.30f, 1.34f, 1.75f, 0.56f, 0.20f, 0.42f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1f)
                // Compact Recon Turret + Optics Mast + Non-Operational Barrel
                body.addBox(0f, 1.40f, -0.22f, 1.74f, 0.62f, 2.05f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2f)
                body.addCylinderHorizontal(0f, 1.72f, 2.30f, 0.085f, 2.95f, 10, 0f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
                body.addCylinderY(0.45f, 2.02f, -0.40f, 0.30f, 0.28f, 0.22f, 10, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
                body.addBox(-0.52f, 2.02f, 0.35f, 0.26f, 0.26f, 0.28f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
                body.addCylinderY(-0.68f, 2.02f, -1.02f, 0.02f, 0.01f, 1.85f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
            }

            VehicleCategory.HBT_TITAN -> {
                val c = Palette.OLIVE_DRAB
                // Broad Heavy Armored Tank Chassis with Twin Reinforced Side Skirts
                for (sx in floatArrayOf(-1f, 1f)) {
                    body.addBox(sx * 1.46f, 0.06f, 0f, 0.60f, 0.92f, l * 0.90f, MaterialType.ASPHALT, 0.12f, 0.13f, 0.13f, 0f, 2.5f, skipBottom = false)
                    body.addBox(sx * 1.66f, 0.56f, 0f, 0.20f, 0.68f, l * 0.91f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 2.5f)
                }
                body.addBox(0f, 0.52f, 0f, w * 0.78f, 0.88f, l * 0.93f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 3f, skipBottom = false)
                body.addBox(0f, 1.40f, 0.10f, w * 0.74f, 0.28f, l * 0.82f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 2.5f)
                body.addBox(0f, 1.56f, 2.55f, 0.82f, 0.22f, 0.50f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1f)
                body.addBox(0f, 1.68f, -2.35f, w * 0.68f, 0.16f, 2.15f, MaterialType.METAL_CORRUGATED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f)
                // Broad Heavy Fictional Turret, Dual Storage Boxes & Heavy Decorative Barrel
                body.addBox(0f, 1.68f, -0.25f, 2.52f, 0.82f, 3.05f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 3f)
                body.addBox(0f, 1.76f, 1.45f, 1.65f, 0.58f, 0.72f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 2f)
                body.addCylinderHorizontal(0f, 2.04f, 3.78f, 0.13f, 4.25f, 12, 0f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
                body.addCylinderY(0.62f, 2.50f, -0.45f, 0.40f, 0.36f, 0.26f, 10, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
                body.addCylinderY(-0.62f, 2.50f, -0.45f, 0.34f, 0.32f, 0.20f, 10, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
                body.addBox(0f, 1.82f, -2.08f, 2.18f, 0.48f, 0.68f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
                // Phase 10: Heavy front tow shackles, rear mudguards & tactical ID band
                body.addBox(0f, 0.72f, zFront + 0.02f, w * 0.66f, 0.24f, 0.18f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
            }
        }

        // Front Headlights (Left & Right) — Off vs Illuminated Emissive + Subtle Volumetric Beam Cones
        val hlY = cat.wheelRadius * 1.45f + 0.25f
        val hlX = cat.halfWidth * 0.68f
        for (sx in floatArrayOf(-hlX, hlX)) {
            hlOff.addBox(sx, hlY, zFront + 0.08f, 0.34f, 0.19f, 0.08f, MaterialType.GLASS, 0.78f, 0.80f, 0.74f, 0f, 1f)
            hlOn.addBox(sx, hlY, zFront + 0.10f, 0.38f, 0.22f, 0.09f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.96f, 0.84f, 0f, 1f)
            // Soft elongated forward light beam envelope (rendered with GL_BLEND & low alpha at dusk/night)
            hlBeams.addCylinderHorizontal(
                cx = sx * 1.08f,
                cy = (hlY - 0.28f).coerceAtLeast(0.42f),
                cz = zFront + 4.4f,
                radius = 0.95f,
                length = 8.4f,
                segments = 10,
                yawDeg = 0f,
                mat = MaterialType.EMISSIVE_LIGHT,
                r = 1.0f, g = 0.95f, b = 0.78f
            )
        }

        // Rear Tail Lights (active when headlights are on) & Brake Lights (bright crimson when braking)
        val blY = cat.wheelRadius * 1.45f + 0.22f
        val blX = cat.halfWidth * 0.72f
        for (sx in floatArrayOf(-blX, blX)) {
            blOff.addBox(sx, blY, zRear - 0.06f, 0.36f, 0.16f, 0.08f, MaterialType.MARKING_PAINT, 0.38f, 0.07f, 0.05f, 0f, 1f)
            tlOn.addBox(sx, blY, zRear - 0.07f, 0.36f, 0.16f, 0.08f, MaterialType.EMISSIVE_LIGHT, 0.72f, 0.09f, 0.06f, 0f, 1f)
            blOn.addBox(sx, blY, zRear - 0.08f, 0.40f, 0.20f, 0.09f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.16f, 0.10f, 0f, 1f)
        }

        // Front & Rear Amber Turn Signal Indicators (Left = +X in driver-facing local coords? Wait: vehicle forward is +Z,
        // so facing +Z: right is -X and left is +X! Let's verify: seatLocalX = -0.45 is driver on one side; check steer sign:
        // steerInput < 0 (Left) increases yawDeg, turning forward (sin(yaw), cos(yaw)) toward +X!
        // Thus in vehicle local space where forward = +Z: +X is LEFT, -X is RIGHT!)
        val turnX = cat.halfWidth * 0.86f
        // Left turn signals (front + rear, +X side)
        turnL.addBox(turnX, hlY, zFront + 0.09f, 0.18f, 0.16f, 0.10f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.64f, 0.05f, 0f, 1f)
        turnL.addBox(turnX, blY, zRear - 0.08f, 0.18f, 0.16f, 0.10f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.64f, 0.05f, 0f, 1f)
        // Right turn signals (front + rear, -X side)
        turnR.addBox(-turnX, hlY, zFront + 0.09f, 0.18f, 0.16f, 0.10f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.64f, 0.05f, 0f, 1f)
        turnR.addBox(-turnX, blY, zRear - 0.08f, 0.18f, 0.16f, 0.10f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.64f, 0.05f, 0f, 1f)

        return VehicleMeshSet(
            chassis = body.buildAndUpload(),
            headlightsOff = hlOff.buildAndUpload(),
            headlightsOn = hlOn.buildAndUpload(),
            headlightBeams = hlBeams.buildAndUpload(),
            tailLightsOn = tlOn.buildAndUpload(),
            brakeLightsOff = blOff.buildAndUpload(),
            brakeLightsOn = blOn.buildAndUpload(),
            turnLeftOn = turnL.buildAndUpload(),
            turnRightOn = turnR.buildAndUpload(),
            cockpitInterior = buildCockpitInteriorMesh(cat, cabPaint),
            dashboardBinnacle = buildDashboardBinnacleMesh(),
            driverSeat = buildDriverSeatMesh(cat),
            steeringWheel = buildSteeringWheelMesh(),
            wheel = buildWheelMesh(cat.wheelRadius)
        )
    }

    /**
     * Phase 05 Detailed 3D Vehicle Cockpit Interior Mesh (built in vehicle local coordinates).
     * Provides an authentic, unobstructed driver-seat view with sculpted dashboard, backlit instrument
     * bezels, A-pillars, roof header, rear-view mirror, side wing mirrors, interior door panels,
     * driver seat bolster, center console & shifter, and exterior forward hood visible ahead.
     */
    private fun buildCockpitInteriorMesh(cat: VehicleCategory, paint: FloatArray): SectorRenderChunk {
        val mb = MeshBuilder("veh_cockpit_${cat.name}")
        val halfW = (cat.halfWidth * 0.90f).coerceAtLeast(0.95f)
        val fullW = halfW * 2f
        val seatX = cat.seatLocalX
        val baseY = cat.seatLocalY
        val dashZ = cat.seatLocalZ + 0.72f
        val roofY = baseY + 1.02f
        val pillarZ = dashZ + 0.22f
        val rearZ = cat.seatLocalZ - 0.58f

        val dashDark = floatArrayOf(0.14f, 0.16f, 0.15f)
        val trimMid = floatArrayOf(0.22f, 0.24f, 0.22f)
        val seatFabric = floatArrayOf(0.24f, 0.26f, 0.20f)

        // 1. Cabin floor pan & lower footwell bulkhead
        mb.addBox(0f, baseY - 0.42f, cat.seatLocalZ + 0.15f, fullW, 0.10f, 1.55f, MaterialType.METAL_PAINTED, dashDark[0], dashDark[1], dashDark[2], 0f, 2f, skipBottom = false)
        mb.addBox(0f, baseY - 0.35f, dashZ + 0.24f, fullW, 0.78f, 0.12f, MaterialType.METAL_PAINTED, dashDark[0], dashDark[1], dashDark[2], 0f, 2f, skipBottom = false)

        // 2. Sculpted Full-Width Military Dashboard Console (lowered & raked for improved forward visibility)
        mb.addBox(0f, baseY + 0.06f, dashZ + 0.02f, fullW * 0.96f, 0.34f, 0.46f, MaterialType.METAL_PAINTED, dashDark[0], dashDark[1], dashDark[2], 0f, 2f, skipBottom = false)
        // Upper dashboard glare shield (sleeker profile so windshield sightline opens cleanly)
        mb.addBox(0f, baseY + 0.38f, dashZ + 0.06f, fullW * 0.96f, 0.06f, 0.48f, MaterialType.METAL_PAINTED, trimMid[0], trimMid[1], trimMid[2], 0f, 2f, skipBottom = false)
        // Note: The sculpted 5-dial instrument binnacle & center bezel are built in buildDashboardBinnacleMesh()
        // and rendered tilted ergonomically backward by CockpitDashboardLayout.DASHBOARD_TILT_DEG (15 deg)!

        // Physical HVAC Louver Vents flanking the dashboard (driver outer side & center console)
        val ventSides = floatArrayOf(seatX - 0.36f, seatX + 0.36f, 0.24f)
        for (vx in ventSides) {
            if (kotlin.math.abs(vx) < halfW - 0.14f) {
                mb.addBox(vx, baseY + 0.30f, dashZ - 0.23f, 0.13f, 0.085f, 0.03f, MaterialType.METAL_PAINTED, 0.07f, 0.08f, 0.08f, 0f, 1f, skipBottom = false)
                for (slat in 0..2) {
                    mb.addBox(vx, baseY + 0.315f + slat * 0.024f, dashZ - 0.245f, 0.11f, 0.008f, 0.014f, MaterialType.METAL_PAINTED, 0.24f, 0.26f, 0.25f, 0f, 1f, skipBottom = false)
                }
            }
        }

        // 3. Center Tactical Console, Ruggedized Military Radio Frame, Physical Toggle Switches, Rotary Knobs & Gear Shifter
        mb.addBox(0.06f, baseY - 0.18f, cat.seatLocalZ + 0.34f, 0.36f, 0.42f, 0.86f, MaterialType.METAL_PAINTED, trimMid[0], trimMid[1], trimMid[2], 0f, 1.5f, skipBottom = false)
        // Dark recessed metallic military radio bezel (hosts high-res textured tactical radio faceplate — ZERO flat cyan slab!)
        mb.addBox(CockpitDashboardLayout.RADIO_X, baseY + 0.265f, dashZ - 0.235f, 0.29f, 0.155f, 0.026f, MaterialType.METAL_PAINTED, 0.08f, 0.10f, 0.09f, 0f, 1f, skipBottom = false)
        // 5 physical metallic toggle switches with recessed switch guards + tiny subtle status pips
        for (swIdx in 0..4) {
            val sx = -0.04f + swIdx * 0.056f
            mb.addBox(sx, baseY + 0.14f, dashZ - 0.24f, 0.024f, 0.044f, 0.024f, MaterialType.METAL_PAINTED, 0.14f, 0.16f, 0.15f, 0f, 1f, skipBottom = false)
            mb.addBox(sx, baseY + 0.155f, dashZ - 0.254f, 0.008f, 0.022f, 0.020f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, skipBottom = false)
            mb.addBox(sx, baseY + 0.194f, dashZ - 0.246f, 0.009f, 0.008f, 0.008f, MaterialType.EMISSIVE_LIGHT, if (swIdx == 0) 0.92f else 0.24f, if (swIdx == 0) 0.62f else 0.78f, 0.32f, 0f, 1f, skipBottom = false)
        }
        // 3 physical climate/control rotary knobs along lower center stack
        for (kIdx in 0..2) {
            val kx = -0.01f + kIdx * 0.085f
            mb.addCylinderHorizontal(kx, baseY + 0.228f, dashZ - 0.252f, 0.018f, 0.018f, 10, 0f, MaterialType.METAL_PAINTED, 0.20f, 0.22f, 0.21f)
        }
        // Gear shift lever stalk & knob
        mb.addCylinderY(0.06f, baseY + 0.22f, cat.seatLocalZ + 0.42f, 0.018f, 0.018f, 0.24f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2])
        mb.addDome(0.06f, baseY + 0.47f, cat.seatLocalZ + 0.42f, 0.04f, 0.04f, 0.04f, 4, 6, MaterialType.METAL_PAINTED, 0.10f, 0.10f, 0.10f, fullSphere = true)
        // Steering column housing connecting dash to wheel hub
        mb.addCylinderHorizontal(seatX, baseY + CockpitDashboardLayout.STEER_Y_OFFSET, dashZ - 0.20f, 0.052f, 0.26f, 8, 0f, MaterialType.METAL_PAINTED, dashDark[0], dashDark[1], dashDark[2])

        // 4. Windshield Frame (Left & Right A-Pillars + Top Header + Sun Visors — Open View Window!)
        val pillarH = roofY - (baseY + 0.44f)
        for (side in floatArrayOf(-1f, 1f)) {
            val px = side * (halfW - 0.05f)
            // Front A-pillar
            mb.addBox(px, baseY + 0.44f, pillarZ, 0.10f, pillarH, 0.12f, MaterialType.METAL_PAINTED, paint[0] * 0.72f, paint[1] * 0.72f, paint[2] * 0.72f, 0f, 1.5f, skipBottom = false)
            // Rear B-pillar
            mb.addBox(px, baseY + 0.10f, rearZ, 0.12f, roofY - baseY - 0.08f, 0.14f, MaterialType.METAL_PAINTED, paint[0] * 0.68f, paint[1] * 0.68f, paint[2] * 0.68f, 0f, 1.5f, skipBottom = false)
            // Upper side window rail
            mb.addBox(px, roofY - 0.06f, (pillarZ + rearZ) * 0.5f, 0.10f, 0.09f, (pillarZ - rearZ) + 0.10f, MaterialType.METAL_PAINTED, trimMid[0], trimMid[1], trimMid[2], 0f, 1.5f, skipBottom = false)
            // Lower interior door trim panel & armrest
            mb.addBox(px, baseY - 0.30f, (pillarZ + rearZ) * 0.5f, 0.10f, 0.64f, (pillarZ - rearZ), MaterialType.METAL_PAINTED, trimMid[0], trimMid[1], trimMid[2], 0f, 2f, skipBottom = false)
            mb.addBox(px - side * 0.07f, baseY + 0.12f, cat.seatLocalZ + 0.12f, 0.08f, 0.07f, 0.48f, MaterialType.METAL_PAINTED, dashDark[0], dashDark[1], dashDark[2], 0f, 1f, skipBottom = false)
            // Exterior Side Wing Mirror Arm + Housing + Reflective Mirror Glass
            val mx = side * (halfW + 0.18f)
            mb.addBox(side * (halfW + 0.07f), baseY + 0.56f, pillarZ + 0.04f, 0.18f, 0.04f, 0.04f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, skipBottom = false)
            mb.addBox(mx, baseY + 0.46f, pillarZ + 0.06f, 0.14f, 0.24f, 0.05f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, skipBottom = false)
            mb.addBox(mx, baseY + 0.48f, pillarZ + 0.025f, 0.11f, 0.20f, 0.02f, MaterialType.GLASS, 0.72f, 0.80f, 0.84f, 0f, 1f, skipBottom = false)
        }
        // Top windshield header bar + roof headliner
        mb.addBox(0f, roofY - 0.04f, pillarZ, fullW, 0.11f, 0.18f, MaterialType.METAL_PAINTED, trimMid[0], trimMid[1], trimMid[2], 0f, 2f, skipBottom = false)
        mb.addBox(0f, roofY + 0.02f, (pillarZ + rearZ) * 0.5f, fullW, 0.08f, (pillarZ - rearZ) + 0.18f, MaterialType.METAL_PAINTED, trimMid[0], trimMid[1], trimMid[2], 0f, 2f, skipBottom = false)
        // Rear cab bulkhead behind seats
        mb.addBox(0f, baseY - 0.35f, rearZ - 0.06f, fullW, roofY - baseY + 0.40f, 0.12f, MaterialType.METAL_PAINTED, dashDark[0], dashDark[1], dashDark[2], 0f, 2f, skipBottom = false)

        // 5. Interior Rear-View Mirror mounted on top windshield header
        mb.addBox(0f, roofY - 0.14f, pillarZ - 0.06f, 0.03f, 0.12f, 0.03f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, skipBottom = false)
        mb.addBox(0f, roofY - 0.19f, pillarZ - 0.08f, 0.26f, 0.08f, 0.04f, MaterialType.METAL_PAINTED, dashDark[0], dashDark[1], dashDark[2], 0f, 1f, skipBottom = false)
        mb.addBox(0f, roofY - 0.18f, pillarZ - 0.105f, 0.23f, 0.06f, 0.015f, MaterialType.GLASS, 0.72f, 0.82f, 0.86f, 0f, 1f, skipBottom = false)

        // 6. Footwell Accelerator/Brake/Clutch Pedals, Interior Door Pull Handles, Passenger Seat & Troop Benches
        // Visible ruggedized metallic pedals beneath steering column
        for ((pIdx, pdx) in floatArrayOf(-0.11f, 0.0f, 0.11f).withIndex()) {
            val pw = if (pIdx == 1) 0.068f else 0.052f
            mb.addBox(seatX + pdx, baseY - 0.30f, dashZ - 0.05f, pw, 0.11f, 0.025f, MaterialType.METAL_CORRUGATED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, skipBottom = false)
            mb.addBox(seatX + pdx, baseY - 0.20f, dashZ - 0.02f, 0.018f, 0.16f, 0.018f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, skipBottom = false)
        }
        // Interior metallic door pull handles on both cab doors
        for (side in floatArrayOf(-1f, 1f)) {
            val px = side * (halfW - 0.10f)
            mb.addBox(px, baseY + 0.20f, cat.seatLocalZ + 0.28f, 0.04f, 0.045f, 0.18f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, skipBottom = false)
        }
        // Passenger seat (Driver seat is rendered dynamically via VehicleMeshSet.driverSeat so it moves cleanly!)
        if (kotlin.math.abs(seatX) > 0.12f) {
            mb.addBox(-seatX, baseY - 0.16f, cat.seatLocalZ, 0.52f, 0.14f, 0.50f, MaterialType.CMU_BLOCK, seatFabric[0], seatFabric[1], seatFabric[2], 0f, 1.5f, skipBottom = false)
            mb.addBox(-seatX, baseY - 0.04f, cat.seatLocalZ - 0.22f, 0.50f, 0.56f, 0.12f, MaterialType.CMU_BLOCK, seatFabric[0], seatFabric[1], seatFabric[2], 0f, 1.5f, skipBottom = false)
        }
        // Phase 09: Armored Tank Driver Periscope Visor Framing for Tracked Tanks
        if (cat.isTracked) {
            mb.addBox(seatX, roofY - 0.08f, pillarZ - 0.04f, 0.72f, 0.07f, 0.16f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 1f, skipBottom = false)
            mb.addBox(seatX - 0.34f, baseY + 0.58f, pillarZ - 0.03f, 0.07f, 0.34f, 0.14f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, skipBottom = false)
            mb.addBox(seatX + 0.34f, baseY + 0.58f, pillarZ - 0.03f, 0.07f, 0.34f, 0.14f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, skipBottom = false)
        }
        // Phase 09: Visible Rear Passenger Troop Benches for APC-8 & M-600
        if (cat.passengerCapacity > 0) {
            for (side in floatArrayOf(-1f, 1f)) {
                mb.addBox(side * (halfW - 0.26f), baseY - 0.16f, rearZ - 1.35f, 0.38f, 0.10f, 2.35f, MaterialType.CMU_BLOCK, seatFabric[0], seatFabric[1], seatFabric[2], 0f, 1.5f, skipBottom = false)
                mb.addBox(side * (halfW - 0.10f), baseY - 0.04f, rearZ - 1.35f, 0.10f, 0.44f, 2.35f, MaterialType.CMU_BLOCK, seatFabric[0], seatFabric[1], seatFabric[2], 0f, 1.5f, skipBottom = false)
            }
        }

        // 7. Forward Vehicle Hood & Front Fenders (visible through the open windshield for strong spatial grounding!)
        val hoodLen = (cat.halfLength - (pillarZ + 0.05f)).coerceAtLeast(0.55f)
        val hoodCenterZ = pillarZ + 0.08f + hoodLen * 0.5f
        val hoodY = baseY + 0.18f
        mb.addBox(0f, hoodY - 0.22f, hoodCenterZ, fullW * 0.94f, 0.34f, hoodLen, MaterialType.METAL_PAINTED, paint[0], paint[1], paint[2], 0f, 2.5f, skipBottom = false)
        // Hood center power bulge & left/right fender ribs
        mb.addBox(0f, hoodY + 0.10f, hoodCenterZ - 0.04f, fullW * 0.44f, 0.07f, hoodLen * 0.86f, MaterialType.METAL_PAINTED, paint[0] * 0.90f, paint[1] * 0.90f, paint[2] * 0.90f, 0f, 2f, skipBottom = false)
        // Wiper blades parked cleanly at bottom of windshield
        mb.addBox(seatX, baseY + 0.47f, pillarZ + 0.06f, 0.34f, 0.025f, 0.03f, MaterialType.METAL_PAINTED, 0.10f, 0.10f, 0.10f, 0f, 1f, skipBottom = false)
        mb.addBox(-seatX, baseY + 0.47f, pillarZ + 0.06f, 0.34f, 0.025f, 0.03f, MaterialType.METAL_PAINTED, 0.10f, 0.10f, 0.10f, 0f, 1f, skipBottom = false)

        return mb.buildAndUpload()
    }

    /**
     * Phase 10: Dedicated Sculpted Instrument Binnacle & 5 Recessed Circular 3D Dial Housings
     * built centered at local origin (0, 0, 0). Rendered tilted ergonomically backward by
     * CockpitDashboardLayout.DASHBOARD_TILT_DEG (15 deg) together with all 5 dial faces, needles & LEDs!
     */
    private fun buildDashboardBinnacleMesh(): SectorRenderChunk {
        val mb = MeshBuilder("veh_dashboard_binnacle")
        val trimMid = floatArrayOf(0.22f, 0.24f, 0.22f)
        // Outer metallic hood cowling around the physical gauges (open toward driver at -Z)
        mb.addBox(0f, 0.095f, 0.07f, 0.62f, 0.028f, 0.24f, MaterialType.METAL_PAINTED, trimMid[0], trimMid[1], trimMid[2], 0f, 1.5f, skipBottom = false)
        mb.addBox(-0.305f, -0.095f, 0.07f, 0.030f, 0.20f, 0.22f, MaterialType.METAL_PAINTED, trimMid[0], trimMid[1], trimMid[2], 0f, 1.5f, skipBottom = false)
        mb.addBox(0.305f, -0.095f, 0.07f, 0.030f, 0.20f, 0.22f, MaterialType.METAL_PAINTED, trimMid[0], trimMid[1], trimMid[2], 0f, 1.5f, skipBottom = false)
        mb.addBox(0f, -0.105f, 0.06f, 0.62f, 0.022f, 0.20f, MaterialType.METAL_PAINTED, trimMid[0], trimMid[1], trimMid[2], 0f, 1.5f, skipBottom = false)
        // Deep matte recessed gauge backing plate
        mb.addBox(0f, -0.095f, 0.025f, 0.59f, 0.19f, 0.036f, MaterialType.METAL_PAINTED, 0.05f, 0.06f, 0.06f, 0f, 1f, skipBottom = false)

        addPhysicalGaugeDial(mb, CockpitDashboardLayout.SPEEDO_DX, CockpitDashboardLayout.SPEEDO_DY, 0f, CockpitDashboardLayout.SPEEDO_RADIUS, 11, 0.22f, 0.78f, 0.74f, false)
        addPhysicalGaugeDial(mb, CockpitDashboardLayout.RPM_DX, CockpitDashboardLayout.RPM_DY, 0f, CockpitDashboardLayout.RPM_RADIUS, 11, 0.90f, 0.70f, 0.26f, true)
        addPhysicalGaugeDial(mb, CockpitDashboardLayout.FUEL_DX, CockpitDashboardLayout.FUEL_DY, 0f, CockpitDashboardLayout.FUEL_RADIUS, 7, 0.36f, 0.84f, 0.48f, false)
        addPhysicalGaugeDial(mb, CockpitDashboardLayout.TEMP_DX, CockpitDashboardLayout.TEMP_DY, 0f, CockpitDashboardLayout.TEMP_RADIUS, 5, 0.92f, 0.55f, 0.22f, true)
        addPhysicalGaugeDial(mb, CockpitDashboardLayout.BATT_DX, CockpitDashboardLayout.BATT_DY, 0f, CockpitDashboardLayout.BATT_RADIUS, 5, 0.45f, 0.75f, 0.92f, false)

        // Recessed physical center indicator bezel housing
        mb.addBox(0f, -0.066f, 0.008f, 0.090f, 0.140f, 0.018f, MaterialType.METAL_PAINTED, 0.07f, 0.09f, 0.08f, 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    /**
     * Phase 09: Movable 3D Driver Seat Mesh built around local origin (0, 0, 0).
     * Rendered inside the cockpit shifted by (seatLocalX, seatLocalY + seatHeightOffset, seatLocalZ + seatForeAftOffset)
     * so adjusting Forward/Backward/Up/Down physically translates the 3D seat & slide rail frame!
     */
    private fun buildDriverSeatMesh(cat: VehicleCategory): SectorRenderChunk {
        val mb = MeshBuilder("veh_driver_seat_${cat.name}")
        val seatFabric = if (cat.isTracked) floatArrayOf(0.20f, 0.22f, 0.19f) else floatArrayOf(0.26f, 0.28f, 0.21f)
        // Steel telescopic seat base pedestal & sliding rails
        mb.addBox(0f, -0.36f, 0f, 0.34f, 0.20f, 0.44f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, skipBottom = false)
        // Contoured seat cushion & side bolsters
        mb.addBox(0f, -0.16f, 0.02f, 0.52f, 0.14f, 0.50f, MaterialType.CMU_BLOCK, seatFabric[0], seatFabric[1], seatFabric[2], 0f, 1.5f, skipBottom = false)
        mb.addBox(-0.24f, -0.10f, 0.02f, 0.08f, 0.12f, 0.48f, MaterialType.CMU_BLOCK, seatFabric[0] * 0.88f, seatFabric[1] * 0.88f, seatFabric[2] * 0.88f, 0f, 1f, skipBottom = false)
        mb.addBox(0.24f, -0.10f, 0.02f, 0.08f, 0.12f, 0.48f, MaterialType.CMU_BLOCK, seatFabric[0] * 0.88f, seatFabric[1] * 0.88f, seatFabric[2] * 0.88f, 0f, 1f, skipBottom = false)
        // Backrest & headrest pad
        mb.addBox(0f, -0.04f, -0.22f, 0.50f, 0.58f, 0.12f, MaterialType.CMU_BLOCK, seatFabric[0], seatFabric[1], seatFabric[2], 0f, 1.5f, skipBottom = false)
        mb.addBox(0f, 0.54f, -0.21f, 0.28f, 0.18f, 0.10f, MaterialType.CMU_BLOCK, seatFabric[0] * 0.90f, seatFabric[1] * 0.90f, seatFabric[2] * 0.90f, 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    /**
     * Phase 05 Animated 3D Military Steering Wheel centered at (0,0,0) in XY plane (rotates around Z).
     */
    private fun buildSteeringWheelMesh(): SectorRenderChunk {
        val mb = MeshBuilder("veh_steering_wheel")
        val r = 0.195f
        val segs = 16
        val rimThick = 0.026f
        // Segmented circular grip rim
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * (2.0 * PI)
            val a1 = ((i + 1).toFloat() / segs) * (2.0 * PI)
            val am = (a0 + a1) * 0.5
            val mx = (cos(am) * r).toFloat()
            val my = (sin(am) * r).toFloat()
            mb.addBox(mx, my - rimThick * 0.5f, 0f, 0.088f, rimThick, rimThick, MaterialType.METAL_PAINTED, 0.12f, 0.13f, 0.12f, 0f, 1f, skipBottom = false)
        }
        // Top-center desert-gold alignment marker (makes steering rotation super clear!)
        mb.addBox(0f, r - 0.014f, -0.008f, 0.034f, 0.030f, 0.030f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f, skipBottom = false)
        // 3 heavy steel spokes + center horn hub
        mb.addBox(-r * 0.48f, -0.016f, 0f, r * 0.94f, 0.032f, 0.020f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, skipBottom = false)
        mb.addBox(r * 0.48f, -0.016f, 0f, r * 0.94f, 0.032f, 0.020f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, skipBottom = false)
        mb.addBox(0f, -r * 0.95f, 0f, 0.038f, r * 0.95f, 0.020f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, skipBottom = false)
        mb.addCylinderHorizontal(0f, 0f, -0.01f, 0.062f, 0.044f, 10, 0f, MaterialType.METAL_PAINTED, 0.16f, 0.18f, 0.16f)
        return mb.buildAndUpload()
    }

    /**
     * Heavy treaded military tire + steel hub rim centered at (0,0,0) with axle along local X.
     */
    private fun buildWheelMesh(radius: Float): SectorRenderChunk {
        val mb = MeshBuilder("veh_wheel")
        val tireW = (radius * 0.62f).coerceIn(0.28f, 0.42f)
        mb.addCylinderHorizontal(0f, 0f, 0f, radius, tireW, 12, 90f, MaterialType.ASPHALT, 0.14f, 0.15f, 0.16f)
        mb.addCylinderHorizontal(0f, 0f, 0f, radius * 0.56f, tireW + 0.04f, 10, 90f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2])
        mb.addBox(0f, -radius * 0.38f, 0f, tireW + 0.07f, radius * 0.76f, 0.10f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    private fun buildMuzzleFlash(): SectorRenderChunk {
        val mb = MeshBuilder("fx_muzzle_flash")
        mb.addBox(0f, -0.05f, 0.08f, 0.10f, 0.10f, 0.28f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.88f, 0.45f, 0f, 1f, skipBottom = false)
        mb.addBox(0f, -0.14f, 0.04f, 0.05f, 0.28f, 0.08f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.72f, 0.25f, 0f, 1f, skipBottom = false)
        mb.addBox(0f, -0.025f, 0.04f, 0.28f, 0.05f, 0.08f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.72f, 0.25f, 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    private fun buildSparkEffect(): SectorRenderChunk {
        val mb = MeshBuilder("fx_impact_spark")
        mb.addBox(0f, -0.06f, 0f, 0.12f, 0.12f, 0.12f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.82f, 0.35f, 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    private fun buildSmokePuff(): SectorRenderChunk {
        val mb = MeshBuilder("fx_smoke_puff")
        mb.addDome(0f, 0f, 0f, 1.0f, 1.0f, 1.0f, 6, 10, MaterialType.CONCRETE, 0.86f, 0.84f, 0.80f, fullSphere = true)
        return mb.buildAndUpload()
    }

    /**
     * Adds a deep recessed 3D physical circular instrument housing (machined metallic outer bezel
     * ring with recessed depth shadow, dark matte backing well, and central metallic needle hub cap).
     * High-resolution readable numbers & scale ticks are mapped cleanly onto the recessed face via CockpitInstrumentAtlas.
     */
    private fun addPhysicalGaugeDial(
        mb: MeshBuilder,
        cx: Float,
        cy: Float,
        faceZ: Float,
        radius: Float,
        @Suppress("UNUSED_PARAMETER") tickCount: Int,
        @Suppress("UNUSED_PARAMETER") rimR: Float,
        @Suppress("UNUSED_PARAMETER") rimG: Float,
        @Suppress("UNUSED_PARAMETER") rimB: Float,
        @Suppress("UNUSED_PARAMETER") hasRedline: Boolean
    ) {
        // Deep matte recessed circular dial backing cylinder (behind the textured dial face)
        mb.addCylinderHorizontal(cx, cy, faceZ + 0.006f, radius * 0.96f, 0.014f, 18, 0f, MaterialType.METAL_PAINTED, 0.04f, 0.05f, 0.05f)
        // Machined metallic outer circular 3D bezel ring protruding slightly toward driver for physical depth
        val segs = 18
        val bezelW = (2.0 * PI * radius / segs).toFloat() * 1.15f
        val bezelThick = (radius * 0.12f).coerceIn(0.0045f, 0.0085f)
        for (i in 0 until segs) {
            val a = (i.toFloat() / segs) * (2.0 * PI)
            val bx = cx + (cos(a) * (radius * 0.99f)).toFloat()
            val by = cy + (sin(a) * (radius * 0.99f)).toFloat()
            mb.addBox(bx, by - bezelThick * 0.5f, faceZ - 0.006f, bezelW * 0.72f, bezelThick, 0.018f, MaterialType.METAL_PAINTED, 0.38f, 0.42f, 0.40f, 0f, 1f, skipBottom = false)
        }
        // Center brushed-metal needle pivot cap sitting cleanly over the moving needle hub
        mb.addCylinderHorizontal(cx, cy, faceZ - 0.013f, radius * 0.14f, 0.007f, 10, 0f, MaterialType.METAL_PAINTED, 0.22f, 0.25f, 0.24f)
    }

    /**
     * Reusable physical 3D gauge needle pivoted at (0,0,0), pointing straight UP (+Y) with unit length 1.0.
     * Slim tapered luminous red-orange pointer with dark counterweight tail so it sweeps crisply across dials.
     */
    private fun buildGaugeNeedleMesh(): SectorRenderChunk {
        val mb = MeshBuilder("veh_gauge_needle")
        // Dark matte counterweight tail behind pivot
        mb.addBox(0f, -0.20f, 0f, 0.068f, 0.24f, 0.003f, MaterialType.METAL_PAINTED, 0.14f, 0.15f, 0.15f, 0f, 1f, skipBottom = false)
        // Slim tapered high-visibility orange-red pointer shaft + bright tip
        mb.addBox(0f, 0.0f, -0.0005f, 0.056f, 0.58f, 0.0035f, MaterialType.EMISSIVE_LIGHT, 0.98f, 0.28f, 0.12f, 0f, 1f, skipBottom = false)
        mb.addBox(0f, 0.56f, -0.0005f, 0.032f, 0.30f, 0.0035f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.56f, 0.20f, 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    /**
     * Reusable millimeter-scaled glowing physical dashboard indicator bulb
     * (Gear R/N/D slot, Headlight, Turn Signals, Brake, System Warning LED).
     * Fixed in Phase 07: sized at realistic physical dimensions (0.010m x 0.010m x 0.005m)
     * instead of the broken 1.0m cube that previously filled the entire cockpit viewport!
     */
    private fun buildDashLedMesh(r: Float, g: Float, b: Float): SectorRenderChunk {
        val mb = MeshBuilder("veh_dash_led")
        val w = CockpitDashboardLayout.LED_UNIT_WIDTH
        val h = CockpitDashboardLayout.LED_UNIT_HEIGHT
        val d = CockpitDashboardLayout.LED_UNIT_DEPTH
        mb.addBox(0f, -h * 0.5f, 0f, w, h, d, MaterialType.EMISSIVE_LIGHT, r, g, b, 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    /**
     * Update 11 Part 3 REDESIGNED Rectangular 4-Compartment Fictional Missile Display Housing
     * mounted identically on BOTH Pad 01 Vehicle A (X=82) and Pad 02 Vehicle B (X=94).
     * Features:
     * - Armored rectangular military housing (2.68m W x 2.16m D x 13.0m H along local Y)
     * - Four crisp, visibly separated rectangular compartments (2x2 grid at (-0.56,-0.44), (0.56,-0.44),
     *   (-0.56,0.44), (0.56,0.44)) with recessed dark interior bays, central steel bulkhead dividers,
     *   outer structural reinforcing ribs, and color-coded bay index plates (1..4).
     * - Always stays permanently attached to its vehicle chassis while hydraulic support arms lift & elevate it.
     */
    private fun buildSimMainCylinderProp(): SectorRenderChunk {
        val mb = MeshBuilder("fx_sim_rect_4bay_housing")
        val bodyW = 2.68f
        val bodyD = 2.16f
        val bodyH = 12.60f

        // 1. Heavy armored base blast skirt & hinge trunnion cradle (y = 0.0..0.46m)
        mb.addBox(0f, 0.00f, 0f, bodyW + 0.16f, 0.46f, bodyD + 0.16f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, skipBottom = false)
        // Side hinge pivot bosses on base
        mb.addCylinderHorizontal(-bodyW * 0.52f, 0.24f, 0f, 0.24f, 0.28f, 12, 90f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2])
        mb.addCylinderHorizontal(bodyW * 0.52f, 0.24f, 0f, 0.24f, 0.28f, 12, 90f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2])

        // 2. Main Rectangular Armored 4-Bay Outer Housing Shell (y = 0.46..12.86m)
        // Lower solid outer casing up to y = 12.10m, then recessed open-top 4-compartment mouth (12.10..12.92m)
        mb.addBox(0f, 0.46f, 0f, bodyW, 11.64f, bodyD, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 3f)
        // Recessed dark interior floor inside top mouth (y = 12.10m)
        mb.addBox(0f, 12.10f, 0f, bodyW - 0.14f, 0.12f, bodyD - 0.14f, MaterialType.METAL_PAINTED, 0.05f, 0.06f, 0.06f, 0f, 1f)
        // Perimeter armored collar walls forming the open top housing rim (y = 12.10..12.92m)
        val wallT = 0.16f
        val rimH = 0.82f
        mb.addBox(0f, 12.10f, -(bodyD * 0.5f - wallT * 0.5f), bodyW, rimH, wallT, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f)
        mb.addBox(0f, 12.10f, +(bodyD * 0.5f - wallT * 0.5f), bodyW, rimH, wallT, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f)
        mb.addBox(-(bodyW * 0.5f - wallT * 0.5f), 12.10f, 0f, wallT, rimH, bodyD - wallT * 2f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f)
        mb.addBox(+(bodyW * 0.5f - wallT * 0.5f), 12.10f, 0f, wallT, rimH, bodyD - wallT * 2f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f)

        // 3. Crisp Cross-Shaped Internal Steel Bulkheads subdividing into 4 Rectangular Compartments!
        mb.addBox(0f, 12.10f, 0f, bodyW - wallT * 2f, rimH, 0.12f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1.5f)
        mb.addBox(0f, 12.10f, 0f, 0.14f, rimH, bodyD - wallT * 2f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1.5f)

        // 4. Exterior Longitudinal Corner Reinforcement Ribs & 4 Structural Khaki-Sand Clamp Frames
        for (sx in floatArrayOf(-1f, 1f)) {
            for (sz in floatArrayOf(-1f, 1f)) {
                mb.addBox(sx * (bodyW * 0.5f + 0.02f), 0.50f, sz * (bodyD * 0.5f + 0.02f), 0.16f, bodyH - 0.25f, 0.16f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f)
            }
            // Side longitudinal center seam rib visually separating upper & lower bay pairs
            mb.addBox(sx * (bodyW * 0.5f + 0.03f), 0.80f, 0f, 0.08f, 11.8f, 0.14f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f)
        }
        // Front & back vertical center divider ribs
        for (sz in floatArrayOf(-1f, 1f)) {
            mb.addBox(0f, 0.80f, sz * (bodyD * 0.5f + 0.03f), 0.14f, 11.8f, 0.08f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f)
        }
        // 4 Heavy Rectangular Clamp Collar Bands along length (matching vehicle cradle points)
        for (ry in floatArrayOf(2.0f, 5.2f, 8.5f, 11.6f)) {
            mb.addBox(0f, ry - 0.18f, 0f, bodyW + 0.14f, 0.36f, bodyD + 0.14f, MaterialType.METAL_PAINTED, Palette.KHAKI_SAND[0], Palette.KHAKI_SAND[1], Palette.KHAKI_SAND[2], 0f, 2.5f)
        }

        // 5. Bay Identification Color Markers & Recessed Interior Launch Collar Rings for Bays 1..4
        val bayOffsets = arrayOf(-0.56f to -0.44f, 0.56f to -0.44f, -0.56f to 0.44f, 0.56f to 0.44f)
        val bayAccent = arrayOf(
            floatArrayOf(0.95f, 0.78f, 0.16f), // Bay 1 Gold
            floatArrayOf(0.24f, 0.82f, 0.92f), // Bay 2 Cyan
            floatArrayOf(0.32f, 0.88f, 0.46f), // Bay 3 Green
            floatArrayOf(0.95f, 0.48f, 0.20f)  // Bay 4 Amber
        )
        for (b in 0 until 4) {
            val (bx, bz) = bayOffsets[b]
            val col = bayAccent[b]
            // Circular collar ring inside each rectangular bay well
            mb.addCylinderY(bx, 12.18f, bz, 0.40f, 0.40f, 0.52f, 12, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
            // Crisp exterior bay marker strip near top rim so players immediately read bays 1..4
            val sideX = if (bx < 0f) -(bodyW * 0.5f + 0.05f) else (bodyW * 0.5f + 0.05f)
            mb.addBox(sideX, 12.24f, bz, 0.08f, 0.42f, 0.58f, MaterialType.MARKING_PAINT, col[0], col[1], col[2], 0f, 1f)
            val faceZ = if (bz < 0f) -(bodyD * 0.5f + 0.05f) else (bodyD * 0.5f + 0.05f)
            mb.addBox(bx, 12.24f, faceZ, 0.68f, 0.42f, 0.08f, MaterialType.MARKING_PAINT, col[0], col[1], col[2], 0f, 1f)
        }
        return mb.buildAndUpload()
    }

    /**
     * Phase 10 + Update 11: Heavy Hydraulic Stabilizer Outrigger Support Jacks (4 extendable legs & ground pads).
     */
    private fun buildSimSupportJacksProp(): SectorRenderChunk {
        val mb = MeshBuilder("fx_sim_support_jacks")
        val jackCoords = arrayOf(-2.05f to -5.4f, 2.05f to -5.4f, -2.05f to 3.8f, 2.05f to 3.8f)
        for ((jx, jz) in jackCoords) {
            mb.addBox(jx * 0.72f, 1.18f, jz, 1.20f, 0.36f, 0.44f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 1.5f)
            mb.addBox(jx, 0.78f, jz, 0.42f, 0.92f, 0.42f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
            mb.addCylinderY(jx, 0.12f, jz, 0.13f, 0.13f, 0.85f, 10, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2])
            mb.addBox(jx, 0.0f, jz, 0.92f, 0.14f, 0.92f, MaterialType.METAL_PAINTED, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
        }
        return mb.buildAndUpload()
    }

    /**
     * Update 11 Part 3: Stylized Fictional Hydraulic Support Lift Arms mounted beneath the rectangular
     * 4-compartment housing. Smoothly rises and stabilizes the housing when activated!
     */
    private fun buildSimHydraulicLiftArmsProp(): SectorRenderChunk {
        val mb = MeshBuilder("fx_sim_hydraulic_lift_arms")
        for (sx in floatArrayOf(-1.12f, 1.12f)) {
            // Twin telescoping hydraulic lift struts anchored on chassis deck (z = -2.0 and z = +2.8)
            for (sz in floatArrayOf(-2.2f, 2.6f)) {
                mb.addBox(sx, 0.0f, sz, 0.32f, 0.64f, 0.36f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
                mb.addCylinderY(sx, 0.48f, sz, 0.11f, 0.11f, 1.05f, 10, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2])
                mb.addBox(sx, 1.48f, sz, 0.38f, 0.16f, 0.44f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
            }
            // Longitudinal stabilizer truss rail uniting front & rear lift arms
            mb.addBox(sx, 1.44f, 0.2f, 0.20f, 0.18f, 5.2f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 2f)
        }
        return mb.buildAndUpload()
    }

    /**
     * Update 11 Part 3: Individual Rectangular Armored Compartment Cover / Hatch (1 of 4 per vehicle).
     * Pivoted cleanly at its rear hinge edge (0, 0, 0) and extending forward to z = +0.84m.
     * Rendered 4 separate times at the 4 bay positions so ONLY the chosen compartment opens!
     */
    private fun buildSimCylinderCapProp(): SectorRenderChunk {
        val mb = MeshBuilder("fx_sim_rect_compartment_hatch")
        val hatchW = 1.08f
        val hatchD = 0.84f
        // Dual steel hinge knuckles at pivot (z = 0)
        mb.addBox(-0.34f, -0.04f, 0.02f, 0.14f, 0.12f, 0.14f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, skipBottom = false)
        mb.addBox(0.34f, -0.04f, 0.02f, 0.14f, 0.12f, 0.14f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, skipBottom = false)
        // Main beveled armored rectangular hatch lid centered at z = +hatchD * 0.5
        mb.addBox(0f, 0.00f, hatchD * 0.5f, hatchW, 0.16f, hatchD, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 1.5f, skipBottom = false)
        // Raised protective top plate & central reinforcing rib
        mb.addBox(0f, 0.16f, hatchD * 0.5f, hatchW * 0.84f, 0.07f, hatchD * 0.78f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f, skipBottom = false)
        // High-visibility safety yellow front lock latch bar
        mb.addBox(0f, 0.05f, hatchD - 0.04f, 0.44f, 0.08f, 0.07f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    /**
     * Update 11 Part 3: Larger, Cleaner, Better-Proportioned Fictional Missile Display Model.
     * Sized (radius 0.36m, length 11.9m, compact fin span 0.76m) to nest cleanly inside each
     * rectangular compartment (1.08m x 0.84m) and emerge cleanly upward when its bay hatch opens.
     * Purely fictional visual game asset.
     */
    private fun buildSimMissileProp(): SectorRenderChunk {
        val mb = MeshBuilder("fx_sim_fictional_missile_v11")
        // 1. Rear exhaust shroud & nozzle bell (y = 0.0..0.52m)
        mb.addCylinderY(0f, 0.00f, 0f, 0.33f, 0.26f, 0.52f, 14, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
        // 2. Lower primary display body (y = 0.52..6.10m, crisp tactical light slate-white)
        mb.addCylinderY(0f, 0.52f, 0f, 0.36f, 0.36f, 5.58f, 16, MaterialType.METAL_PAINTED, 0.78f, 0.80f, 0.77f)
        // 3. Mid-body olive structural ring & amber identification band (y = 6.10..6.85m)
        mb.addCylinderY(0f, 6.10f, 0f, 0.375f, 0.375f, 0.48f, 16, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2])
        mb.addCylinderY(0f, 6.58f, 0f, 0.372f, 0.372f, 0.26f, 16, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2])
        // 4. Upper display fuselage (y = 6.84..9.45m)
        mb.addCylinderY(0f, 6.84f, 0f, 0.36f, 0.35f, 2.61f, 16, MaterialType.METAL_PAINTED, 0.82f, 0.83f, 0.80f)
        // 5. Sleek multi-step aerodynamic nose fairing & crimson-tipped cone (y = 9.45..11.95m)
        mb.addCylinderY(0f, 9.45f, 0f, 0.35f, 0.22f, 1.30f, 16, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2])
        mb.addCylinderY(0f, 10.75f, 0f, 0.22f, 0.03f, 1.20f, 16, MaterialType.METAL_PAINTED, 0.78f, 0.25f, 0.17f)
        // 6. 4 Stylized Compact Cruciform Tail Fins (span 0.76m — fits cleanly inside 1.08m x 0.84m rectangular bay!)
        val finColor = Palette.STEEL_DARK
        mb.addBox(0f, 0.62f, 0f, 0.76f, 1.38f, 0.06f, MaterialType.METAL_PAINTED, finColor[0], finColor[1], finColor[2], 0f, 1f, skipBottom = false)
        mb.addBox(0f, 0.62f, 0f, 0.06f, 1.38f, 0.76f, MaterialType.METAL_PAINTED, finColor[0], finColor[1], finColor[2], 0f, 1f, skipBottom = false)
        // 7. 4 Upper Guide Strakes
        mb.addBox(0f, 8.45f, 0f, 0.74f, 0.58f, 0.04f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 1f, skipBottom = false)
        mb.addBox(0f, 8.45f, 0f, 0.04f, 0.58f, 0.74f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    private fun buildSimFlame(): SectorRenderChunk {
        val mb = MeshBuilder("fx_sim_flame_main")
        mb.addCylinderY(0f, -4.4f, 0f, 0.14f, 0.42f, 4.4f, 12, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.54f, 0.12f)
        mb.addCylinderY(0f, -2.6f, 0f, 0.08f, 0.26f, 2.6f, 10, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.95f, 0.70f)
        return mb.buildAndUpload()
    }

    /**
     * Update 11 Part 3: Stylized Industrial Robotic Assembly Arm (fictional non-technical visual prop)
     * mounted along the Weapons Factory conveyor line. Pivots around its base joint (0, 0, 0).
     */
    private fun buildFactoryRobotArmProp(): SectorRenderChunk {
        val mb = MeshBuilder("prop_factory_robot_arm")
        // Lower yellow articulated boom
        mb.addBox(0f, 0.0f, 0f, 0.24f, 1.25f, 0.24f, MaterialType.METAL_PAINTED, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1.5f, skipBottom = false)
        // Elbow servo joint
        mb.addCylinderHorizontal(0f, 1.22f, 0f, 0.17f, 0.34f, 10, 90f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
        // Forward forearm reaching toward conveyor (+Z)
        mb.addBox(0f, 1.12f, 0.62f, 0.18f, 0.18f, 1.24f, MaterialType.METAL_PAINTED, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1.5f, skipBottom = false)
        // Wrist gripper head & subtle cyan alignment beacon
        mb.addBox(0f, 0.88f, 1.22f, 0.22f, 0.32f, 0.22f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, skipBottom = false)
        mb.addBox(0f, 0.84f, 1.22f, 0.08f, 0.06f, 0.08f, MaterialType.EMISSIVE_LIGHT, 0.25f, 0.88f, 1.0f, 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    /**
     * Update 11 Part 3: Sealed Olive/Metallic Equipment Case moving smoothly along factory conveyor belts.
     */
    private fun buildFactoryConveyorCrateProp(): SectorRenderChunk {
        val mb = MeshBuilder("prop_factory_conveyor_crate")
        mb.addBox(0f, 0f, 0f, 1.15f, 0.44f, 0.72f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 1.5f)
        mb.addBox(0f, 0.44f, 0f, 1.05f, 0.06f, 0.64f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
        mb.addBox(0f, 0.20f, 0.37f, 0.56f, 0.10f, 0.03f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
        return mb.buildAndUpload()
    }

    private fun buildMechanicToolbox(): SectorRenderChunk {
        val mb = MeshBuilder("prop_mechanic_toolbox")
        mb.addBox(0f, -0.26f, 0f, 0.44f, 0.24f, 0.22f, MaterialType.METAL_PAINTED, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1f, skipBottom = false)
        mb.addBox(0f, -0.02f, 0f, 0.24f, 0.06f, 0.04f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    /**
     * Phase 10: Animated Tank Track Link / Cleat Pad rendered dynamically around left & right tank track runs.
     */
    private fun buildTankTrackPadMesh(): SectorRenderChunk {
        val mb = MeshBuilder("veh_tank_track_pad")
        mb.addBox(0f, -0.03f, 0f, 0.50f, 0.065f, 0.20f, MaterialType.METAL_CORRUGATED, 0.24f, 0.25f, 0.24f, 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    /**
     * Phase 10: Fictional Sealed Logistics Cargo Crate Prop animated during Supply & Equipment Fleet loading/unloading.
     */
    private fun buildCargoCrateProp(): SectorRenderChunk {
        val mb = MeshBuilder("prop_logistics_crate")
        mb.addBox(0f, 0f, 0f, 1.05f, 0.85f, 1.05f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], 0f, 1.5f)
        mb.addBox(0f, 0.36f, 0f, 1.09f, 0.14f, 1.09f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 1f)
        return mb.buildAndUpload()
    }

    /**
     * Update 13: Physical 3D Rotating Security Searchlight Turret Head (origin at pitch/yaw pivot, lens pointing +Z).
     * Includes yoke bracket, armored cylindrical lamp barrel, cooling fins, reflector hood, and day/night front lens.
     */
    /**
     * Update 14 Part 2 §1: Fixed bolted steel mounting pedestal sitting directly on watchtower,
     * Main Gate, or Command HQ roofs (Y=0 at roof deck up to Y=0.55m swivel collar). Never rotates!
     */
    private fun buildSearchlightMountPedestalMesh(): SectorRenderChunk {
        val mb = MeshBuilder("prop_searchlight_fixed_pedestal")
        // Heavy bolted concrete/steel anchor base plate on the roof
        mb.addBox(0f, 0.0f, 0f, 0.92f, 0.12f, 0.92f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 1f, skipBottom = false)
        // Corner anchor bolts
        for (bx in floatArrayOf(-0.36f, 0.36f)) {
            for (bz in floatArrayOf(-0.36f, 0.36f)) {
                mb.addBox(bx, 0.12f, bz, 0.09f, 0.06f, 0.09f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, skipBottom = false)
            }
        }
        // Tapered fixed steel support column & braced gussets
        mb.addBox(0f, 0.12f, 0f, 0.42f, 0.34f, 0.42f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, skipBottom = false)
        mb.addBox(0f, 0.12f, 0f, 0.68f, 0.18f, 0.14f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 1f, skipBottom = false)
        mb.addBox(0f, 0.12f, 0f, 0.14f, 0.18f, 0.68f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 1f, skipBottom = false)
        // Bearing swivel ring collar at Y = 0.46..0.55m
        mb.addBox(0f, 0.46f, 0f, 0.56f, 0.10f, 0.56f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    private fun buildSearchlightTurretMesh(lit: Boolean): SectorRenderChunk {
        val mb = MeshBuilder(if (lit) "prop_searchlight_head_on" else "prop_searchlight_head_off")
        // Pedestal yoke arms under the drum
        mb.addBox(0f, -0.52f, 0f, 0.56f, 0.14f, 0.56f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, skipBottom = false)
        mb.addBox(-0.34f, -0.44f, 0f, 0.08f, 0.52f, 0.14f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 1f, skipBottom = false)
        mb.addBox(0.34f, -0.44f, 0f, 0.08f, 0.52f, 0.14f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 1f, skipBottom = false)
        // Cylindrical armored searchlight barrel pointing along +Z
        mb.addCylinderHorizontal(0f, 0.02f, -0.05f, 0.30f, 0.68f, 12, 0f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
        // Rear cooling housing + top sighting handle
        mb.addBox(0f, -0.16f, -0.44f, 0.38f, 0.36f, 0.20f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 1f, skipBottom = false)
        mb.addBox(0f, 0.32f, -0.02f, 0.14f, 0.08f, 0.42f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, skipBottom = false)
        // Front glare visor rim
        mb.addBox(0f, 0.28f, 0.34f, 0.58f, 0.06f, 0.18f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, skipBottom = false)
        // Front parabolic lens disc (blazing warm-white emissive at night, dark reflective glass by day)
        if (lit) {
            mb.addBox(0f, -0.22f, 0.31f, 0.48f, 0.48f, 0.06f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.99f, 0.88f, 0f, 1f, skipBottom = false)
        } else {
            mb.addBox(0f, -0.22f, 0.31f, 0.46f, 0.46f, 0.05f, MaterialType.GLASS, 0.16f, 0.20f, 0.22f, 0f, 1f, skipBottom = false)
        }
        return mb.buildAndUpload()
    }

    /**
     * Phase 10 + Update 13: Dual-Shell Volumetric Night Security Spotlight Cone (inner core + outer soft beam along +Z).
     */
    private fun buildSpotlightConeMesh(): SectorRenderChunk {
        val mb = MeshBuilder("fx_security_spotlight_cone")
        val segs = 14
        // Outer soft atmospheric cone
        val rNear = 0.28f
        val rFar = 3.25f
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * (2.0 * PI)
            val a1 = ((i + 1).toFloat() / segs) * (2.0 * PI)
            val p0 = Vec3((cos(a0) * rNear).toFloat(), (sin(a0) * rNear).toFloat(), 0.28f)
            val p1 = Vec3((cos(a1) * rNear).toFloat(), (sin(a1) * rNear).toFloat(), 0.28f)
            val p2 = Vec3((cos(a1) * rFar).toFloat(), (sin(a1) * rFar).toFloat(), 1.0f)
            val p3 = Vec3((cos(a0) * rFar).toFloat(), (sin(a0) * rFar).toFloat(), 1.0f)
            mb.addQuadPoints(p0, p1, p2, p3, MaterialType.EMISSIVE_LIGHT, 0.95f, 0.98f, 0.90f, 1f, 1f, LodTier.BASE)
        }
        // Brighter inner focused beam core
        val rCoreNear = 0.16f
        val rCoreFar = 1.65f
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * (2.0 * PI)
            val a1 = ((i + 1).toFloat() / segs) * (2.0 * PI)
            val p0 = Vec3((cos(a0) * rCoreNear).toFloat(), (sin(a0) * rCoreNear).toFloat(), 0.28f)
            val p1 = Vec3((cos(a1) * rCoreNear).toFloat(), (sin(a1) * rCoreNear).toFloat(), 0.28f)
            val p2 = Vec3((cos(a1) * rCoreFar).toFloat(), (sin(a1) * rCoreFar).toFloat(), 0.92f)
            val p3 = Vec3((cos(a0) * rCoreFar).toFloat(), (sin(a0) * rCoreFar).toFloat(), 0.92f)
            mb.addQuadPoints(p0, p1, p2, p3, MaterialType.EMISSIVE_LIGHT, 1.0f, 1.0f, 0.95f, 1f, 1f, LodTier.BASE)
        }
        return mb.buildAndUpload()
    }
}
