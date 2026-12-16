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
    val simMissile: SectorRenderChunk,
    val simFlame: SectorRenderChunk,
    val mechanicToolbox: SectorRenderChunk,
    val gaugeNeedle: SectorRenderChunk,
    val dashLedAmber: SectorRenderChunk,
    val dashLedCyan: SectorRenderChunk,
    val dashLedRed: SectorRenderChunk,
    val dashLedGreen: SectorRenderChunk
) {
    fun release() {
        vehicles.values.forEach { it.release() }
        muzzleFlash.release()
        sparkEffect.release()
        smokePuff.release()
        simMainCylinder.release()
        simCylinderCap.release()
        simMissile.release()
        simFlame.release()
        mechanicToolbox.release()
        gaugeNeedle.release()
        dashLedAmber.release()
        dashLedCyan.release()
        dashLedRed.release()
        dashLedGreen.release()
    }
}

/**
 * Shared millimeter-accurate local coordinates for the physical 3D vehicle dashboard cluster
 * embedded directly inside every drivable vehicle cabin (zero floating UI gauges).
 * Note: Vehicle forward is +Z; looking forward (+Z), driver's LEFT is +X and RIGHT is -X.
 */
object CockpitDashboardLayout {
    const val BINNACLE_Y_OFFSET = 0.545f   // Above seatLocalY (clearly visible above steering hub)
    const val BINNACLE_Z_OFFSET = 0.515f   // Ahead of seatLocalZ (face of physical instrument dials)
    const val NEEDLE_Z_FRONT = -0.012f     // Slightly toward driver in front of dark dial plate

    // 5 Physical Dial Offsets (dx relative to seatLocalX, dy relative to baseY + BINNACLE_Y_OFFSET, radius)
    const val SPEEDO_DX = 0.105f
    const val SPEEDO_DY = 0.005f
    const val SPEEDO_RADIUS = 0.068f

    const val RPM_DX = -0.105f
    const val RPM_DY = 0.005f
    const val RPM_RADIUS = 0.068f

    const val FUEL_DX = 0.228f
    const val FUEL_DY = -0.004f
    const val FUEL_RADIUS = 0.044f

    const val TEMP_DX = -0.224f
    const val TEMP_DY = 0.028f
    const val TEMP_RADIUS = 0.034f

    const val BATT_DX = -0.224f
    const val BATT_DY = -0.038f
    const val BATT_RADIUS = 0.032f

    // Physical Center Indicator Lamps & Gear Display Slots (dx relative to seatLocalX)
    const val LED_LEFT_TURN_DX = 0.032f
    const val LED_HEADLIGHT_DX = 0.011f
    const val LED_BRAKE_DX = -0.011f
    const val LED_RIGHT_TURN_DX = -0.032f
    const val LED_TOP_ROW_DY = 0.052f

    const val LED_WARN_DX = 0.0f
    const val LED_WARN_DY = 0.022f

    // Gear R / N / D physical lit indicator slots
    const val GEAR_R_DX = 0.024f
    const val GEAR_N_DX = 0.0f
    const val GEAR_D_DX = -0.024f
    const val GEAR_ROW_DY = -0.030f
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
            simMissile = buildSimMissileProp(),
            simFlame = buildSimFlame(),
            mechanicToolbox = buildMechanicToolbox(),
            gaugeNeedle = buildGaugeNeedleMesh(),
            dashLedAmber = buildDashLedMesh(1.0f, 0.72f, 0.12f),
            dashLedCyan = buildDashLedMesh(0.24f, 0.90f, 1.0f),
            dashLedRed = buildDashLedMesh(1.0f, 0.22f, 0.16f),
            dashLedGreen = buildDashLedMesh(0.32f, 0.95f, 0.48f)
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
        }

        when (cat) {
            VehicleCategory.TRANSPORT_TRUCK -> {
                val c = Palette.OLIVE_DRAB
                body.addBox(0f, 0.58f, 0f, w * 0.78f, 0.36f, l * 0.94f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, skipBottom = false)
                body.addBox(0f, 0.94f, 1.85f, w * 0.92f, 1.25f, 2.25f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2.5f)
                body.addBox(0f, 1.55f, 1.55f, w * 0.88f, 1.05f, 1.55f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2f)
                body.addBox(0f, 1.68f, 2.34f, w * 0.76f, 0.68f, 0.12f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
                body.addBox(0f, 0.72f, zFront + 0.05f, w * 0.96f, 0.38f, 0.24f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
                body.addBox(0f, 0.96f, -1.25f, w * 0.96f, 0.65f, 4.35f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 2.5f)
                body.addBox(0f, 1.61f, -1.25f, w * 0.94f, 1.28f, 4.25f, MaterialType.CMU_BLOCK, Palette.KHAKI_SAND[0], Palette.KHAKI_SAND[1], Palette.KHAKI_SAND[2], 0f, 3f)
                body.addArchedRoof(0f, 2.86f, -1.25f, w * 0.94f, 0.36f, 4.25f, 6, MaterialType.CMU_BLOCK, Palette.KHAKI_SAND[0], Palette.KHAKI_SAND[1], Palette.KHAKI_SAND[2], 0f)
            }

            VehicleCategory.UTILITY_4X4 -> {
                val c = Palette.KHAKI_SAND
                body.addBox(0f, 0.44f, 0f, w * 0.82f, 0.34f, l * 0.92f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, skipBottom = false)
                body.addBox(0f, 0.78f, 0f, w * 0.96f, 0.72f, l * 0.94f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2.2f)
                body.addBox(0f, 1.48f, -0.25f, w * 0.86f, 0.74f, 2.35f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2f)
                body.addBox(0f, 1.56f, 0.95f, w * 0.74f, 0.56f, 0.12f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
                body.addBox(0f, 1.56f, -0.25f, w * 0.89f, 0.50f, 1.85f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
                body.addBox(0f, 2.22f, -0.35f, w * 0.72f, 0.14f, 1.75f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
                body.addBox(0f, 0.62f, zFront + 0.06f, w * 0.92f, 0.34f, 0.22f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
            }

            VehicleCategory.PERSONNEL_CARRIER -> {
                val c = Palette.OLIVE_DARK
                body.addBox(0f, 0.56f, 0f, w * 0.92f, 0.72f, l * 0.95f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2.5f, skipBottom = false)
                body.addBox(0f, 1.24f, -0.15f, w * 0.94f, 0.92f, l * 0.86f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2.5f)
                body.addCylinderY(0f, 2.16f, 0.45f, 0.68f, 0.62f, 0.48f, 10, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2])
                body.addBox(0f, 1.65f, zFront - 0.55f, w * 0.68f, 0.28f, 0.16f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
                body.addBox(0f, 1.02f, zRear - 0.04f, w * 0.72f, 1.15f, 0.16f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f)
            }

            VehicleCategory.MAINTENANCE_TRUCK -> {
                val c = Palette.HANGAR_STEEL
                body.addBox(0f, 0.54f, 0f, w * 0.80f, 0.34f, l * 0.94f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, skipBottom = false)
                body.addBox(0f, 0.88f, 1.65f, w * 0.92f, 1.48f, 2.15f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2.2f)
                body.addBox(0f, 1.55f, 2.74f, w * 0.78f, 0.64f, 0.12f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
                body.addBox(0f, 2.38f, 1.65f, 0.72f, 0.20f, 0.26f, MaterialType.EMISSIVE_LIGHT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
                body.addBox(0f, 0.90f, -1.25f, w * 0.96f, 0.92f, 3.85f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2.2f)
                body.addBox(0f, 1.82f, -1.45f, 0.44f, 0.44f, 3.15f, MaterialType.METAL_PAINTED, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f)
                body.addBox(0f, 0.68f, zFront + 0.05f, w * 0.96f, 0.34f, 0.24f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1.5f)
            }

            VehicleCategory.HEAVY_HAULER -> {
                val c = Palette.OLIVE_DARK
                body.addBox(0f, 0.62f, 0f, w * 0.84f, 0.42f, l * 0.96f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2.5f, skipBottom = false)
                body.addBox(0f, 1.04f, 2.40f, w * 0.96f, 1.68f, 2.70f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2.5f)
                body.addBox(0f, 1.78f, 3.77f, w * 0.84f, 0.76f, 0.12f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
                body.addBox(0f, 1.04f, -1.55f, w * 0.98f, 0.34f, 5.05f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2.5f)
                body.addBox(0f, 1.38f, -1.55f, w * 0.88f, 1.65f, 4.55f, MaterialType.METAL_CORRUGATED, Palette.KHAKI_SAND[0], Palette.KHAKI_SAND[1], Palette.KHAKI_SAND[2], 0f, 2.5f)
                body.addBox(0f, 0.74f, zFront + 0.05f, w * 0.96f, 0.42f, 0.26f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
            }

            VehicleCategory.SUPPORT_VAN -> {
                val c = Palette.CONCRETE_LIGHT
                body.addBox(0f, 0.48f, 0f, w * 0.84f, 0.34f, l * 0.94f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, skipBottom = false)
                body.addBox(0f, 0.82f, -0.15f, w * 0.96f, 1.68f, l * 0.92f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2.5f)
                body.addBox(0f, 1.25f, -0.15f, w * 0.98f, 0.24f, l * 0.90f, MaterialType.MARKING_PAINT, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2f)
                body.addBox(0f, 1.62f, zFront - 0.16f, w * 0.82f, 0.70f, 0.12f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
                body.addCylinderY(0f, 2.50f, -0.65f, 0.56f, 0.48f, 0.30f, 10, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2])
                body.addBox(0f, 0.64f, zFront + 0.04f, w * 0.94f, 0.30f, 0.20f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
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

        // 2. Sculpted Full-Width Military Dashboard Console + Physical 3D Instrument Binnacle
        mb.addBox(0f, baseY + 0.08f, dashZ, fullW * 0.96f, 0.36f, 0.46f, MaterialType.METAL_PAINTED, dashDark[0], dashDark[1], dashDark[2], 0f, 2f, skipBottom = false)
        // Upper dashboard glare shield
        mb.addBox(0f, baseY + 0.42f, dashZ + 0.04f, fullW * 0.96f, 0.07f, 0.50f, MaterialType.METAL_PAINTED, trimMid[0], trimMid[1], trimMid[2], 0f, 2f, skipBottom = false)

        // Sculpted driver instrument binnacle hood & recessed matte-black gauge backing panel
        val binnacleY = baseY + CockpitDashboardLayout.BINNACLE_Y_OFFSET
        val faceZ = cat.seatLocalZ + CockpitDashboardLayout.BINNACLE_Z_OFFSET
        // Outer metallic hood cowling around the physical gauges (open toward driver at -Z!)
        mb.addBox(seatX, binnacleY + 0.095f, faceZ + 0.07f, 0.62f, 0.030f, 0.24f, MaterialType.METAL_PAINTED, trimMid[0], trimMid[1], trimMid[2], 0f, 1.5f, skipBottom = false)
        mb.addBox(seatX - 0.305f, binnacleY - 0.095f, faceZ + 0.07f, 0.030f, 0.20f, 0.22f, MaterialType.METAL_PAINTED, trimMid[0], trimMid[1], trimMid[2], 0f, 1.5f, skipBottom = false)
        mb.addBox(seatX + 0.305f, binnacleY - 0.095f, faceZ + 0.07f, 0.030f, 0.20f, 0.22f, MaterialType.METAL_PAINTED, trimMid[0], trimMid[1], trimMid[2], 0f, 1.5f, skipBottom = false)
        // Deep matte recessed gauge backing plate
        mb.addBox(seatX, binnacleY - 0.095f, faceZ + 0.025f, 0.59f, 0.19f, 0.036f, MaterialType.METAL_PAINTED, 0.05f, 0.06f, 0.06f, 0f, 1f, skipBottom = false)

        // 5 Physical Recessed Circular 3D Dials (Speedometer, RPM, Fuel, Temp, Battery) with bezels & tick marks
        addPhysicalGaugeDial(
            mb = mb,
            cx = seatX + CockpitDashboardLayout.SPEEDO_DX,
            cy = binnacleY + CockpitDashboardLayout.SPEEDO_DY,
            faceZ = faceZ,
            radius = CockpitDashboardLayout.SPEEDO_RADIUS,
            tickCount = 11,
            rimR = 0.22f, rimG = 0.78f, rimB = 0.74f,
            hasRedline = false
        )
        addPhysicalGaugeDial(
            mb = mb,
            cx = seatX + CockpitDashboardLayout.RPM_DX,
            cy = binnacleY + CockpitDashboardLayout.RPM_DY,
            faceZ = faceZ,
            radius = CockpitDashboardLayout.RPM_RADIUS,
            tickCount = 11,
            rimR = 0.90f, rimG = 0.70f, rimB = 0.26f,
            hasRedline = true
        )
        addPhysicalGaugeDial(
            mb = mb,
            cx = seatX + CockpitDashboardLayout.FUEL_DX,
            cy = binnacleY + CockpitDashboardLayout.FUEL_DY,
            faceZ = faceZ,
            radius = CockpitDashboardLayout.FUEL_RADIUS,
            tickCount = 7,
            rimR = 0.36f, rimG = 0.84f, rimB = 0.48f,
            hasRedline = false
        )
        addPhysicalGaugeDial(
            mb = mb,
            cx = seatX + CockpitDashboardLayout.TEMP_DX,
            cy = binnacleY + CockpitDashboardLayout.TEMP_DY,
            faceZ = faceZ,
            radius = CockpitDashboardLayout.TEMP_RADIUS,
            tickCount = 5,
            rimR = 0.92f, rimG = 0.55f, rimB = 0.22f,
            hasRedline = true
        )
        addPhysicalGaugeDial(
            mb = mb,
            cx = seatX + CockpitDashboardLayout.BATT_DX,
            cy = binnacleY + CockpitDashboardLayout.BATT_DY,
            faceZ = faceZ,
            radius = CockpitDashboardLayout.BATT_RADIUS,
            tickCount = 5,
            rimR = 0.45f, rimG = 0.75f, rimB = 0.92f,
            hasRedline = false
        )

        // Recessed physical center indicator bezel housing (Left Turn, Headlight, Brake, Right Turn, Warning & Gear R/N/D)
        mb.addBox(seatX, binnacleY - 0.068f, faceZ + 0.008f, 0.088f, 0.145f, 0.018f, MaterialType.METAL_PAINTED, 0.08f, 0.10f, 0.09f, 0f, 1f, skipBottom = false)
        // Subtle dark unlit bulb sockets so active 3D LEDs pop crisply when illuminated
        for (lx in floatArrayOf(
            CockpitDashboardLayout.LED_LEFT_TURN_DX,
            CockpitDashboardLayout.LED_HEADLIGHT_DX,
            CockpitDashboardLayout.LED_BRAKE_DX,
            CockpitDashboardLayout.LED_RIGHT_TURN_DX
        )) {
            mb.addBox(seatX + lx, binnacleY + CockpitDashboardLayout.LED_TOP_ROW_DY - 0.006f, faceZ - 0.001f, 0.013f, 0.012f, 0.008f, MaterialType.METAL_PAINTED, 0.16f, 0.18f, 0.17f, 0f, 1f, skipBottom = false)
        }
        for (gx in floatArrayOf(CockpitDashboardLayout.GEAR_R_DX, CockpitDashboardLayout.GEAR_N_DX, CockpitDashboardLayout.GEAR_D_DX)) {
            mb.addBox(seatX + gx, binnacleY + CockpitDashboardLayout.GEAR_ROW_DY - 0.012f, faceZ - 0.001f, 0.018f, 0.024f, 0.008f, MaterialType.METAL_PAINTED, 0.13f, 0.15f, 0.14f, 0f, 1f, skipBottom = false)
        }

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

        // 3. Center Tactical Console, Radio Unit, Physical Switches, Buttons & Gear Shifter
        mb.addBox(0.06f, baseY - 0.18f, cat.seatLocalZ + 0.34f, 0.36f, 0.42f, 0.86f, MaterialType.METAL_PAINTED, trimMid[0], trimMid[1], trimMid[2], 0f, 1.5f, skipBottom = false)
        // Center dash tactical radio display & glowing switch LEDs
        mb.addBox(0.08f, baseY + 0.27f, dashZ - 0.24f, 0.28f, 0.14f, 0.03f, MaterialType.EMISSIVE_LIGHT, 0.14f, 0.52f, 0.48f, 0f, 1f, skipBottom = false)
        for (swIdx in 0..4) {
            val sx = -0.04f + swIdx * 0.056f
            mb.addBox(sx, baseY + 0.14f, dashZ - 0.24f, 0.022f, 0.042f, 0.032f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, skipBottom = false)
            mb.addBox(sx, baseY + 0.195f, dashZ - 0.245f, 0.012f, 0.010f, 0.010f, MaterialType.EMISSIVE_LIGHT, if (swIdx == 0) 0.95f else 0.25f, if (swIdx == 0) 0.65f else 0.82f, 0.35f, 0f, 1f, skipBottom = false)
        }
        // Gear shift lever stalk & knob
        mb.addCylinderY(0.06f, baseY + 0.22f, cat.seatLocalZ + 0.42f, 0.018f, 0.018f, 0.24f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2])
        mb.addDome(0.06f, baseY + 0.47f, cat.seatLocalZ + 0.42f, 0.04f, 0.04f, 0.04f, 4, 6, MaterialType.METAL_PAINTED, 0.10f, 0.10f, 0.10f, fullSphere = true)
        // Steering column housing connecting dash to wheel hub
        mb.addCylinderHorizontal(seatX, baseY + 0.36f, dashZ - 0.20f, 0.055f, 0.26f, 8, 0f, MaterialType.METAL_PAINTED, dashDark[0], dashDark[1], dashDark[2])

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

        // 6. Driver & Passenger Seats (visible when glancing sideways/down)
        for (sx in floatArrayOf(seatX, -seatX)) {
            mb.addBox(sx, baseY - 0.16f, cat.seatLocalZ, 0.52f, 0.14f, 0.50f, MaterialType.CMU_BLOCK, seatFabric[0], seatFabric[1], seatFabric[2], 0f, 1.5f, skipBottom = false)
            mb.addBox(sx, baseY - 0.04f, cat.seatLocalZ - 0.22f, 0.50f, 0.56f, 0.12f, MaterialType.CMU_BLOCK, seatFabric[0], seatFabric[1], seatFabric[2], 0f, 1.5f, skipBottom = false)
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
     * Phase 05 Animated 3D Military Steering Wheel centered at (0,0,0) in XY plane (rotates around Z).
     */
    private fun buildSteeringWheelMesh(): SectorRenderChunk {
        val mb = MeshBuilder("veh_steering_wheel")
        val r = 0.21f
        val segs = 16
        val rimThick = 0.028f
        // Segmented circular grip rim
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * (2.0 * PI)
            val a1 = ((i + 1).toFloat() / segs) * (2.0 * PI)
            val am = (a0 + a1) * 0.5
            val mx = (cos(am) * r).toFloat()
            val my = (sin(am) * r).toFloat()
            mb.addBox(mx, my - rimThick * 0.5f, 0f, 0.095f, rimThick, rimThick, MaterialType.METAL_PAINTED, 0.12f, 0.13f, 0.12f, 0f, 1f, skipBottom = false)
        }
        // Top-center desert-gold alignment marker (makes steering rotation super clear!)
        mb.addBox(0f, r - 0.015f, -0.01f, 0.038f, 0.034f, 0.034f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f, skipBottom = false)
        // 3 heavy steel spokes + center horn hub
        mb.addBox(-r * 0.48f, -0.018f, 0f, r * 0.94f, 0.036f, 0.022f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, skipBottom = false)
        mb.addBox(r * 0.48f, -0.018f, 0f, r * 0.94f, 0.036f, 0.022f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, skipBottom = false)
        mb.addBox(0f, -r * 0.95f, 0f, 0.042f, r * 0.95f, 0.022f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, skipBottom = false)
        mb.addCylinderHorizontal(0f, 0f, -0.01f, 0.068f, 0.048f, 10, 0f, MaterialType.METAL_PAINTED, 0.16f, 0.18f, 0.16f)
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
     * Adds a recessed 3D physical circular instrument dial (metallic bezel ring, dark gauge backing,
     * radial illuminated scale ticks, optional high-zone redline ticks, and center needle hub cap).
     */
    private fun addPhysicalGaugeDial(
        mb: MeshBuilder,
        cx: Float,
        cy: Float,
        faceZ: Float,
        radius: Float,
        tickCount: Int,
        rimR: Float,
        rimG: Float,
        rimB: Float,
        hasRedline: Boolean
    ) {
        // Dark matte recessed circular dial face
        mb.addCylinderHorizontal(cx, cy, faceZ + 0.004f, radius * 0.94f, 0.012f, 16, 0f, MaterialType.METAL_PAINTED, 0.03f, 0.04f, 0.04f)
        // Metallic outer circular bezel ring segments around perimeter
        val segs = 14
        val bezelW = (2.0 * PI * radius / segs).toFloat() * 1.08f
        val bezelThick = (radius * 0.14f).coerceIn(0.005f, 0.010f)
        for (i in 0 until segs) {
            val a = (i.toFloat() / segs) * (2.0 * PI)
            val bx = cx + (cos(a) * radius).toFloat()
            val by = cy + (sin(a) * radius).toFloat()
            mb.addBox(bx, by - bezelThick * 0.5f, faceZ - 0.002f, bezelW * 0.65f, bezelThick, 0.014f, MaterialType.METAL_PAINTED, 0.34f, 0.37f, 0.35f, 0f, 1f, skipBottom = false)
        }
        // Softly backlit radial scale ticks (sweep from bottom-left +125 deg to bottom-right -125 deg in driver view)
        val tickR = radius * 0.77f
        val tickSize = (radius * 0.14f).coerceIn(0.0045f, 0.009f)
        for (i in 0 until tickCount) {
            val frac = i.toFloat() / (tickCount - 1).coerceAtLeast(1)
            // Driver view: +X is left, -X is right. Start at bottom-left (-125 deg from +Y toward +X) -> sweep to bottom-right (+125 deg toward -X)
            val sweepDeg = -125f + frac * 250f
            val rad = sweepDeg * (PI / 180.0)
            val tx = cx - (sin(rad) * tickR).toFloat()
            val ty = cy + (cos(rad) * tickR).toFloat()
            val isRed = hasRedline && frac >= 0.78f
            val tr = if (isRed) 1.0f else rimR
            val tg = if (isRed) 0.22f else rimG
            val tb = if (isRed) 0.16f else rimB
            mb.addBox(tx, ty - tickSize * 0.5f, faceZ - 0.005f, tickSize, tickSize, 0.005f, MaterialType.EMISSIVE_LIGHT, tr, tg, tb, 0f, 1f, skipBottom = false)
        }
        // Center metallic needle pivot cap
        mb.addCylinderHorizontal(cx, cy, faceZ - 0.013f, radius * 0.15f, 0.009f, 8, 0f, MaterialType.METAL_PAINTED, 0.24f, 0.26f, 0.25f)
    }

    /**
     * Reusable physical 3D gauge needle pivoted at (0,0,0), pointing straight UP (+Y) with unit length 1.0.
     * Rendered scaled by dialRadius and rotated around Z in [-125°..+125°] for real-time physical motion.
     */
    private fun buildGaugeNeedleMesh(): SectorRenderChunk {
        val mb = MeshBuilder("veh_gauge_needle")
        // Tail counterweight slightly below pivot + long slim luminous orange-red pointer up to +0.86
        mb.addBox(0f, -0.18f, 0f, 0.09f, 0.96f, 0.05f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.32f, 0.14f, 0f, 1f, skipBottom = false)
        mb.addBox(0f, 0.76f, 0f, 0.055f, 0.18f, 0.05f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.62f, 0.24f, 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    /**
     * Reusable glowing physical dashboard indicator bulb (Gear slot, Headlight, Turn, Brake, Warning LED).
     */
    private fun buildDashLedMesh(r: Float, g: Float, b: Float): SectorRenderChunk {
        val mb = MeshBuilder("veh_dash_led")
        mb.addBox(0f, -0.5f, 0f, 1.0f, 1.0f, 0.6f, MaterialType.EMISSIVE_LIGHT, r, g, b, 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    /**
     * Phase 06 STATIONARY Launch Canister Cylinder on Pad 01 Vehicle.
     * Matches the exact existing dark olive horizontal canister (radius 1.05m, length 12.88m,
     * 4 khaki-sand clamp rings). Smoothly elevates from horizontal (0°) to vertical (90°)
     * and REMAINS ATTACHED TO THE VEHICLE THROUGHOUT THE ENTIRE ANIMATION — NEVER FLIES AWAY!
     * Top mouth is open with a dark recessed bore cavity so the separate fictional missile emerges cleanly.
     */
    private fun buildSimMainCylinderProp(): SectorRenderChunk {
        val mb = MeshBuilder("fx_sim_main_cylinder")
        // Rear exhaust blast shield & base hinge skirt (y = 0.0..0.38m)
        mb.addCylinderY(0f, 0.00f, 0f, 0.92f, 1.05f, 0.36f, 16, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
        // Main dark olive cylindrical canister body (y = 0.36..12.88m, radius = 1.05m)
        mb.addCylinderY(0f, 0.36f, 0f, 1.05f, 1.05f, 12.52f, 16, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2])
        // Heavy machined steel top rim collar around open launch mouth (y = 12.72..12.92m)
        mb.addCylinderY(0f, 12.72f, 0f, 1.09f, 1.09f, 0.20f, 16, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
        // Dark interior recessed bore disk just inside mouth so open tube looks hollow and deep
        mb.addCylinderY(0f, 12.88f, 0f, 0.88f, 0.88f, 0.05f, 14, MaterialType.METAL_PAINTED, 0.04f, 0.05f, 0.05f)
        // Exact 4 khaki-sand structural clamp rings matching the original horizontal canister placement
        for (ry in floatArrayOf(1.9f, 5.1f, 8.4f, 11.7f)) {
            mb.addCylinderY(0f, ry - 0.175f, 0f, 1.13f, 1.13f, 0.35f, 16, MaterialType.METAL_PAINTED, Palette.KHAKI_SAND[0], Palette.KHAKI_SAND[1], Palette.KHAKI_SAND[2])
        }
        return mb.buildAndUpload()
    }

    /**
     * Phase 06 Hinged Upper End Cover for the Pad 01 Launch Cylinder.
     * Pivoted cleanly at its rear hinge edge (0, 0, 0) — mounted at cylinder-local (0, 12.90, -1.05).
     * When closed (0°), seals the top of simMainCylinder flush; rotates smoothly open (0° -> 108°)
     * before the separate fictional missile emerges!
     */
    private fun buildSimCylinderCapProp(): SectorRenderChunk {
        val mb = MeshBuilder("fx_sim_cylinder_cap")
        // Hinge bracket knuckles at pivot (0, 0, 0)
        mb.addBox(-0.32f, -0.06f, 0.04f, 0.18f, 0.14f, 0.20f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, skipBottom = false)
        mb.addBox(0.32f, -0.06f, 0.04f, 0.18f, 0.14f, 0.20f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, skipBottom = false)
        // Beveled circular protective end cover centered at z = +1.05m from hinge
        mb.addCylinderY(0f, 0.00f, 1.05f, 1.06f, 0.82f, 0.50f, 16, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2])
        // Subtle hazard yellow latch bar on front rim of cover
        mb.addBox(0f, 0.06f, 2.07f, 0.42f, 0.10f, 0.08f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    /**
     * Phase 06 Separate Fictional Missile Model.
     * Proportionally scaled (radius 0.56m, fin span 0.84m, length 10.9m) so it nests cleanly inside
     * the 1.05m-radius vertical cylinder and smoothly emerges upward after the upper cover opens!
     * Purely fictional visual game asset.
     */
    private fun buildSimMissileProp(): SectorRenderChunk {
        val mb = MeshBuilder("fx_sim_fictional_missile")
        // 1. Rear exhaust nozzle bell (y = 0.0..0.46m)
        mb.addCylinderY(0f, 0.00f, 0f, 0.46f, 0.36f, 0.46f, 14, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
        // 2. Lower booster section (y = 0.46..5.20m, matte light tactical gray-green)
        mb.addCylinderY(0f, 0.46f, 0f, 0.56f, 0.56f, 4.74f, 16, MaterialType.METAL_PAINTED, 0.72f, 0.74f, 0.70f)
        // 3. Interstage olive-dark structural ring & tactical accent band (y = 5.20..5.85m)
        mb.addCylinderY(0f, 5.20f, 0f, 0.58f, 0.58f, 0.42f, 16, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2])
        mb.addCylinderY(0f, 5.62f, 0f, 0.575f, 0.575f, 0.22f, 16, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2])
        // 4. Upper fuselage body (y = 5.84..8.45m)
        mb.addCylinderY(0f, 5.84f, 0f, 0.56f, 0.54f, 2.61f, 16, MaterialType.METAL_PAINTED, 0.76f, 0.77f, 0.74f)
        // 5. Tapered nose fairing & aerodynamic nose cone (y = 8.45..10.95m)
        mb.addCylinderY(0f, 8.45f, 0f, 0.54f, 0.34f, 1.25f, 16, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2])
        mb.addCylinderY(0f, 9.70f, 0f, 0.34f, 0.04f, 1.25f, 16, MaterialType.METAL_PAINTED, 0.76f, 0.26f, 0.18f)
        // 6. 4 Cruciform Tail Stabilizer Fins (fit strictly inside 0.92m clearance of the 1.05m launch canister!)
        val finColor = Palette.STEEL_DARK
        mb.addBox(0f, 0.55f, 0f, 1.66f, 1.32f, 0.08f, MaterialType.METAL_PAINTED, finColor[0], finColor[1], finColor[2], 0f, 1f, skipBottom = false)
        mb.addBox(0f, 0.55f, 0f, 0.08f, 1.32f, 1.66f, MaterialType.METAL_PAINTED, finColor[0], finColor[1], finColor[2], 0f, 1f, skipBottom = false)
        // 7. 4 Compact Upper Guide Strakes
        mb.addBox(0f, 7.60f, 0f, 1.26f, 0.65f, 0.05f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 1f, skipBottom = false)
        mb.addBox(0f, 7.60f, 0f, 0.05f, 0.65f, 1.26f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    private fun buildSimFlame(): SectorRenderChunk {
        val mb = MeshBuilder("fx_sim_flame_main")
        // Proportionally scaled glowing propulsion plume strictly below the separate missile's 0.46m exhaust nozzle (y < 0)
        mb.addCylinderY(0f, -4.4f, 0f, 0.16f, 0.56f, 4.4f, 12, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.54f, 0.12f)
        mb.addCylinderY(0f, -2.6f, 0f, 0.09f, 0.34f, 2.6f, 10, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.95f, 0.70f)
        return mb.buildAndUpload()
    }

    private fun buildMechanicToolbox(): SectorRenderChunk {
        val mb = MeshBuilder("prop_mechanic_toolbox")
        mb.addBox(0f, -0.26f, 0f, 0.44f, 0.24f, 0.22f, MaterialType.METAL_PAINTED, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1f, skipBottom = false)
        mb.addBox(0f, -0.02f, 0f, 0.24f, 0.06f, 0.04f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }
}
