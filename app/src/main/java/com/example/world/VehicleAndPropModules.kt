package com.example.world

import com.example.engine.AABB
import com.example.engine.LodTier
import com.example.engine.MaterialType
import com.example.engine.MeshBuilder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Static military vehicles, radar structures, utility facilities, and environmental storytelling props.
 * All air-defense and missile-unit displays are strictly static fictional simulation props.
 */
object VehicleAndPropModules {

    private fun localToWorld(cx: Float, cz: Float, lx: Float, lz: Float, yawDeg: Float): Pair<Float, Float> {
        val rad = yawDeg * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        return (cx + lx * cosA + lz * sinA) to (cz - lx * sinA + lz * cosA)
    }

    /**
     * Static 6x6 Military Cargo & Troop Transport Truck.
     */
    fun addMilitaryUtilityTruck(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        cx: Float,
        cz: Float,
        yawDeg: Float,
        bodyColor: FloatArray = Palette.OLIVE_DRAB
    ) {
        fun pt(lx: Float, lz: Float) = localToWorld(cx, cz, lx, lz, yawDeg)

        // Heavy steel ladder chassis
        mb.addBox(cx, 0.72f, cz, 2.25f, 0.38f, 7.6f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 3f)

        // 6 heavy off-road wheels (3 axles)
        val axleZs = floatArrayOf(2.55f, -1.35f, -2.75f)
        for (az in axleZs) {
            for (side in floatArrayOf(-1.12f, 1.12f)) {
                val (wx, wz) = pt(side, az)
                mb.addCylinderHorizontal(wx, 0.56f, wz, 0.56f, 0.42f, 10, yawDeg + 90f, MaterialType.ASPHALT, 0.14f, 0.15f, 0.16f, LodTier.DETAIL)
                mb.addCylinderHorizontal(wx, 0.56f, wz, 0.28f, 0.46f, 8, yawDeg + 90f, MaterialType.METAL_PAINTED, bodyColor[0], bodyColor[1], bodyColor[2], LodTier.DETAIL)
            }
        }

        // Armored forward cab + engine hood
        val (cabX, cabZ) = pt(0f, 2.05f)
        mb.addBox(cabX, 1.10f, cabZ, 2.38f, 1.62f, 2.25f, MaterialType.METAL_PAINTED, bodyColor[0], bodyColor[1], bodyColor[2], yawDeg, 3f)
        val (hoodX, hoodZ) = pt(0f, 3.35f)
        mb.addBox(hoodX, 1.10f, hoodZ, 2.24f, 0.92f, 1.05f, MaterialType.METAL_PAINTED, bodyColor[0], bodyColor[1], bodyColor[2], yawDeg, 3f)
        // Armored windshield
        val (wsX, wsZ) = pt(0f, 3.16f)
        mb.addBox(wsX, 1.88f, wsZ, 2.04f, 0.66f, 0.14f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], yawDeg, 1.5f, LodTier.DETAIL)
        // Front steel bumper & headlights
        val (bmpX, bmpZ) = pt(0f, 3.95f)
        mb.addBox(bmpX, 0.86f, bmpZ, 2.48f, 0.34f, 0.28f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
        val (hl1X, hl1Z) = pt(-0.85f, 3.92f)
        val (hl2X, hl2Z) = pt(0.85f, 3.92f)
        mb.addBox(hl1X, 1.24f, hl1Z, 0.26f, 0.18f, 0.12f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(hl2X, 1.24f, hl2Z, 0.26f, 0.18f, 0.12f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], yawDeg, 1f, LodTier.DETAIL)

        // Rear Cargo Bed + Ribbed Canvas Canopy
        val (bedX, bedZ) = pt(0f, -1.45f)
        mb.addBox(bedX, 1.10f, bedZ, 2.44f, 0.92f, 4.55f, MaterialType.METAL_PAINTED, bodyColor[0], bodyColor[1], bodyColor[2], yawDeg, 3f)
        mb.addBox(bedX, 2.02f, bedZ, 2.38f, 1.15f, 4.45f, MaterialType.CMU_BLOCK, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], yawDeg, 3.5f)
        mb.addArchedRoof(bedX, 3.17f, bedZ, 2.38f, 0.34f, 4.45f, 6, MaterialType.CMU_BLOCK, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], yawDeg, LodTier.DETAIL)

        ArchitecturalModules.addRotatedCollider(colliders, cx, 0f, cz, 2.7f, 3.5f, 8.2f, yawDeg)
    }

    /**
     * Static 4x4 Armored Tactical Patrol Vehicle (Security Checkpoint & HQ Parking).
     */
    fun addArmoredPatrolVehicle(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        cx: Float,
        cz: Float,
        yawDeg: Float,
        bodyColor: FloatArray = Palette.KHAKI_SAND
    ) {
        fun pt(lx: Float, lz: Float) = localToWorld(cx, cz, lx, lz, yawDeg)

        mb.addBox(cx, 0.62f, cz, 2.15f, 0.45f, 5.1f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2.5f)
        for (az in floatArrayOf(1.65f, -1.65f)) {
            for (side in floatArrayOf(-1.05f, 1.05f)) {
                val (wx, wz) = pt(side, az)
                mb.addCylinderHorizontal(wx, 0.48f, wz, 0.48f, 0.38f, 10, yawDeg + 90f, MaterialType.ASPHALT, 0.14f, 0.15f, 0.16f, LodTier.DETAIL)
                mb.addCylinderHorizontal(wx, 0.48f, wz, 0.24f, 0.42f, 8, yawDeg + 90f, MaterialType.METAL_PAINTED, bodyColor[0], bodyColor[1], bodyColor[2], LodTier.DETAIL)
            }
        }
        // Main armored cabin + engine bay
        val (hoodX, hoodZ) = pt(0f, 1.72f)
        mb.addBox(hoodX, 0.96f, hoodZ, 2.12f, 0.72f, 1.75f, MaterialType.METAL_PAINTED, bodyColor[0], bodyColor[1], bodyColor[2], yawDeg, 2.5f)
        val (cabX, cabZ) = pt(0f, -0.45f)
        mb.addBox(cabX, 0.96f, cabZ, 2.18f, 1.38f, 2.85f, MaterialType.METAL_PAINTED, bodyColor[0], bodyColor[1], bodyColor[2], yawDeg, 2.5f)
        val (wsX, wsZ) = pt(0f, 0.98f)
        mb.addBox(wsX, 1.62f, wsZ, 1.88f, 0.56f, 0.12f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], yawDeg, 1.5f, LodTier.DETAIL)
        // Side armored windows
        val (sw1X, sw1Z) = pt(1.10f, -0.35f)
        val (sw2X, sw2Z) = pt(-1.10f, -0.35f)
        mb.addBox(sw1X, 1.62f, sw1Z, 0.08f, 0.48f, 1.85f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], yawDeg, 1.5f, LodTier.DETAIL)
        mb.addBox(sw2X, 1.62f, sw2Z, 0.08f, 0.48f, 1.85f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], yawDeg, 1.5f, LodTier.DETAIL)
        // Roof rack & comms antenna
        mb.addBox(cabX, 2.34f, cabZ, 1.7f, 0.20f, 2.2f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
        val (antX, antZ) = pt(-0.82f, -1.75f)
        mb.addCylinderY(antX, 2.34f, antZ, 0.03f, 0.015f, 2.0f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], LodTier.DETAIL)

        ArchitecturalModules.addRotatedCollider(colliders, cx, 0f, cz, 2.5f, 2.6f, 5.5f, yawDeg)
    }

    /**
     * Static Fictional 8x8 Air-Defense Radar/Canister Display Vehicle (Visual Simulation Prop Only).
     */
    fun addFictionalAirDefenseVehicle(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        cx: Float,
        cz: Float,
        yawDeg: Float
    ) {
        fun pt(lx: Float, lz: Float) = localToWorld(cx, cz, lx, lz, yawDeg)

        // Heavy 8x8 chassis
        mb.addBox(cx, 0.80f, cz, 2.85f, 0.58f, 9.8f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 3.5f)

        // 8 heavy off-road wheels (4 axles)
        val axles = floatArrayOf(3.45f, 1.45f, -1.55f, -3.55f)
        for (az in axles) {
            for (side in floatArrayOf(-1.38f, 1.38f)) {
                val (wx, wz) = pt(side, az)
                mb.addCylinderHorizontal(wx, 0.64f, wz, 0.64f, 0.48f, 10, yawDeg + 90f, MaterialType.ASPHALT, 0.14f, 0.15f, 0.16f, LodTier.DETAIL)
                mb.addCylinderHorizontal(wx, 0.64f, wz, 0.32f, 0.52f, 8, yawDeg + 90f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], LodTier.DETAIL)
            }
        }

        // Forward Armored Command Cab
        val (cabX, cabZ) = pt(0f, 3.35f)
        mb.addBox(cabX, 1.38f, cabZ, 2.95f, 1.68f, 2.85f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], yawDeg, 3f)
        val (wsX, wsZ) = pt(0f, 4.78f)
        mb.addBox(wsX, 2.15f, wsZ, 2.45f, 0.64f, 0.14f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], yawDeg, 1.5f, LodTier.DETAIL)

        // Mid Equipment Generator Housing
        val (midX, midZ) = pt(0f, 0.65f)
        mb.addBox(midX, 1.38f, midZ, 2.80f, 1.35f, 2.25f, MaterialType.METAL_CORRUGATED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], yawDeg, 2.5f)

        // Rear Display Turntable & Static Enclosed Sensor/Canister Module (folded display state)
        val (turX, turZ) = pt(0f, -2.55f)
        mb.addCylinderY(turX, 1.38f, turZ, 1.25f, 1.18f, 0.55f, 12, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], LodTier.BASE)
        mb.addBox(turX, 1.93f, turZ, 2.1f, 0.95f, 2.6f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], yawDeg, 3f)
        // Four enclosed cylindrical display canisters in static horizontal cradle
        for (ox in floatArrayOf(-0.68f, 0.68f)) {
            for (oy in floatArrayOf(2.58f, 3.22f)) {
                val (cx2, cz2) = pt(ox, -2.35f)
                mb.addCylinderHorizontal(cx2, oy, cz2, 0.28f, 4.2f, 10, yawDeg, MaterialType.METAL_PAINTED, Palette.KHAKI_SAND[0], Palette.KHAKI_SAND[1], Palette.KHAKI_SAND[2], LodTier.DETAIL)
            }
        }
        // Compact static sensor dish on top of housing
        val (radX, radZ) = pt(0f, -1.85f)
        mb.addCylinderY(radX, 2.88f, radZ, 0.16f, 0.14f, 1.35f, 8, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], LodTier.DETAIL)
        mb.addBox(radX, 4.22f, radZ, 1.95f, 0.72f, 0.24f, MaterialType.METAL_PAINTED, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], yawDeg, 2f, LodTier.DETAIL)

        ArchitecturalModules.addRotatedCollider(colliders, cx, 0f, cz, 3.2f, 4.5f, 10.4f, yawDeg)
    }

    /**
     * Static Fictional 12x12 Heavy Transporter Vehicle Display (Ballistic Unit Environmental Prop Only).
     */
    fun addFictionalMissileTransporter(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        cx: Float,
        cz: Float,
        yawDeg: Float,
        includeStaticCanister: Boolean = true
    ) {
        fun pt(lx: Float, lz: Float) = localToWorld(cx, cz, lx, lz, yawDeg)

        // Heavy elongated 12x12 chassis
        mb.addBox(cx, 0.88f, cz, 3.2f, 0.72f, 16.4f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 4f)

        // 12 Heavy Industrial Tires (6 Axles)
        val axles = floatArrayOf(6.1f, 4.2f, 1.4f, -1.2f, -4.1f, -6.2f)
        for (az in axles) {
            for (side in floatArrayOf(-1.58f, 1.58f)) {
                val (wx, wz) = pt(side, az)
                mb.addCylinderHorizontal(wx, 0.72f, wz, 0.72f, 0.54f, 10, yawDeg + 90f, MaterialType.ASPHALT, 0.13f, 0.14f, 0.15f, LodTier.DETAIL)
                mb.addCylinderHorizontal(wx, 0.72f, wz, 0.35f, 0.58f, 8, yawDeg + 90f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], LodTier.DETAIL)
            }
        }

        // Split Twin Forward Operator Cabs (Left & Right)
        for (side in floatArrayOf(-1.05f, 1.05f)) {
            val (cX, cZ) = pt(side, 6.2f)
            mb.addBox(cX, 1.60f, cZ, 1.15f, 1.72f, 3.5f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], yawDeg, 3f)
            val (wX, wZ) = pt(side, 7.96f)
            mb.addBox(wX, 2.38f, wZ, 0.92f, 0.65f, 0.14f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], yawDeg, 1.5f, LodTier.DETAIL)
        }

        // Rear Structural Transport Cradle Saddles
        for (czOff in floatArrayOf(2.5f, -1.5f, -5.5f)) {
            val (sX, sZ) = pt(0f, czOff)
            mb.addBox(sX, 1.60f, sZ, 2.85f, 0.85f, 0.55f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
        }
        if (includeStaticCanister) {
            val (canX, canZ) = pt(0f, -1.2f)
            mb.addCylinderHorizontal(canX, 3.05f, canZ, 1.05f, 13.4f, 14, yawDeg, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], LodTier.BASE)
            // Structural steel clamp rings around transit canister
            for (czOff in floatArrayOf(3.8f, 0.5f, -2.8f, -6.0f)) {
                val (rX, rZ) = pt(0f, czOff)
                mb.addCylinderHorizontal(rX, 3.05f, rZ, 1.13f, 0.35f, 14, yawDeg, MaterialType.METAL_PAINTED, Palette.KHAKI_SAND[0], Palette.KHAKI_SAND[1], Palette.KHAKI_SAND[2], LodTier.DETAIL)
            }
        }
        // Rear bumper hazard warning bar
        val (rbX, rbZ) = pt(0f, -8.25f)
        mb.addBox(rbX, 1.05f, rbZ, 3.1f, 0.35f, 0.22f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], yawDeg, 1.5f, LodTier.DETAIL)

        ArchitecturalModules.addRotatedCollider(colliders, cx, 0f, cz, 3.6f, 4.2f, 17.0f, yawDeg)
    }

    /**
     * Static Radar Pedestal Tower & Equipment Bunker (Animated rotating dish mounts at Y = 11.2m).
     */
    fun addRadarTowerBase(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        cx: Float,
        cz: Float
    ) {
        // Reinforced octagonal-feel concrete equipment bunker
        mb.addBox(cx, 0f, cz, 8.0f, 3.6f, 8.0f, MaterialType.CONCRETE, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], 0f, 4f)
        mb.addBox(cx, 3.6f, cz, 8.4f, 0.36f, 8.4f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], 0f, 4f)
        // Blast door on front
        mb.addBox(cx, 0.1f, cz + 4.05f, 1.8f, 2.4f, 0.22f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, LodTier.DETAIL)
        // Elevated tapered steel lattice/concrete pedestal
        mb.addCylinderY(cx, 3.96f, cz, 2.4f, 1.55f, 6.4f, 10, MaterialType.CONCRETE, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], LodTier.BASE)
        // Upper catwalk ring & rotary turret base
        mb.addCylinderY(cx, 10.2f, cz, 3.1f, 3.1f, 0.32f, 12, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], LodTier.DETAIL)
        mb.addCylinderY(cx, 10.52f, cz, 1.1f, 1.1f, 0.85f, 10, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], LodTier.BASE)

        colliders.add(AABB(cx - 4.3f, 0f, cz - 4.3f, cx + 4.3f, 11.4f, cz + 4.3f))
    }

    /**
     * White Geodesic Fiberglass Radome on Elevated Concrete Base.
     */
    fun addRadome(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        cx: Float,
        cz: Float
    ) {
        mb.addCylinderY(cx, 0f, cz, 4.6f, 4.4f, 4.2f, 12, MaterialType.CONCRETE, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], LodTier.BASE)
        mb.addCylinderY(cx, 4.2f, cz, 4.8f, 4.8f, 0.35f, 12, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], LodTier.DETAIL)
        mb.addDome(cx, 6.6f, cz, 4.2f, 4.2f, 4.2f, 8, 14, MaterialType.METAL_PAINTED, 0.88f, 0.89f, 0.87f, LodTier.BASE, fullSphere = true)
        colliders.add(AABB(cx - 4.8f, 0f, cz - 4.8f, cx + 4.8f, 10.8f, cz + 4.8f))
    }

    /**
     * Elevated Military Base Water Tower + Ground Cylindrical Tanks.
     */
    fun addWaterTower(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        cx: Float,
        cz: Float
    ) {
        mb.addBox(cx, 0f, cz, 7.2f, 0.45f, 7.2f, MaterialType.CONCRETE, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], 0f, 3f)
        // 4 structural steel legs + central riser pipe
        val legOff = 2.4f
        for (sx in floatArrayOf(-legOff, legOff)) {
            for (sz in floatArrayOf(-legOff, legOff)) {
                mb.addCylinderY(cx + sx, 0.45f, cz + sz, 0.28f, 0.22f, 11.2f, 8, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], LodTier.BASE)
            }
        }
        mb.addCylinderY(cx, 0.45f, cz, 0.58f, 0.58f, 11.2f, 10, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], LodTier.BASE)
        // Cross-brace rings
        mb.addBox(cx, 4.2f, cz, 5.2f, 0.22f, 5.2f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 3f, LodTier.DETAIL)
        mb.addBox(cx, 8.0f, cz, 5.0f, 0.22f, 5.0f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 3f, LodTier.DETAIL)
        // Elevated cylindrical tank + conical roof cap + beacon
        mb.addCylinderY(cx, 11.4f, cz, 3.6f, 3.6f, 4.6f, 16, MaterialType.METAL_PAINTED, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], LodTier.BASE)
        mb.addCylinderY(cx, 16.0f, cz, 3.75f, 0.35f, 1.6f, 16, MaterialType.METAL_PAINTED, Palette.HANGAR_ROOF[0], Palette.HANGAR_ROOF[1], Palette.HANGAR_ROOF[2], LodTier.BASE)
        mb.addBox(cx, 17.65f, cz, 0.30f, 0.30f, 0.30f, MaterialType.EMISSIVE_LIGHT, Palette.BEACON_RED[0], Palette.BEACON_RED[1], Palette.BEACON_RED[2], 0f, 1f, LodTier.DETAIL)

        colliders.add(AABB(cx - 3.6f, 0f, cz - 3.6f, cx + 3.6f, 17.8f, cz + 3.6f))
    }

    /**
     * Non-Interactive Horizontal Fuel Storage Tank Prop on Concrete Saddles.
     */
    fun addFuelTank(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        cx: Float,
        cz: Float,
        yawDeg: Float = 0f
    ) {
        // Concrete saddle cradles
        mb.addBox(cx, 0f, cz - 2.6f, 2.8f, 1.35f, 0.65f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], yawDeg, 2f)
        mb.addBox(cx, 0f, cz + 2.6f, 2.8f, 1.35f, 0.65f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], yawDeg, 2f)
        // Main industrial tank drum
        mb.addCylinderHorizontal(cx, 2.35f, cz, 1.55f, 8.6f, 14, yawDeg, MaterialType.METAL_PAINTED, 0.84f, 0.83f, 0.78f, LodTier.BASE)
        // Hazard identification stripe band around tank
        mb.addCylinderHorizontal(cx, 2.35f, cz, 1.58f, 0.65f, 14, yawDeg, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], LodTier.DETAIL, capEnds = false)
        // Top inspection hatch & vent pipe
        mb.addCylinderY(cx, 3.88f, cz, 0.42f, 0.42f, 0.32f, 8, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], LodTier.DETAIL)

        ArchitecturalModules.addRotatedCollider(colliders, cx, 0f, cz, 3.2f, 4.0f, 9.0f, yawDeg)
    }

    /**
     * Ceremonial Parade Ground Flagpole with Stepped Concrete Pedestal & Ground Uplights.
     */
    fun addFlagpoleBase(
        mb: MeshBuilder,
        cx: Float,
        cz: Float,
        poleHeight: Float
    ) {
        mb.addBox(cx, 0f, cz, 2.2f, 0.32f, 2.2f, MaterialType.CONCRETE, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], 0f, 2f)
        mb.addBox(cx, 0.32f, cz, 1.4f, 0.34f, 1.4f, MaterialType.CONCRETE, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], 0f, 2f)
        mb.addCylinderY(cx, 0.66f, cz, 0.14f, 0.06f, poleHeight, 10, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], LodTier.BASE)
        // Gold finial sphere at apex
        mb.addDome(cx, 0.66f + poleHeight + 0.15f, cz, 0.18f, 0.18f, 0.18f, 5, 8, MaterialType.METAL_PAINTED, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], LodTier.DETAIL, fullSphere = true)
        // Uplight fixtures on pedestal
        mb.addBox(cx + 0.8f, 0.32f, cz + 0.8f, 0.22f, 0.14f, 0.22f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], 0f, 1f, LodTier.DETAIL)
    }
}
