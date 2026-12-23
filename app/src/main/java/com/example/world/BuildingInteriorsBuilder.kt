package com.example.world

import com.example.engine.AABB
import com.example.engine.LodTier
import com.example.engine.MaterialType
import com.example.engine.MeshBuilder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class BuildingInteriorType {
    NONE,
    ADMIN_HQ,
    BARRACKS,
    MEDICAL_CLINIC,
    CANTEEN,
    MAINTENANCE_WORKSHOP,
    TRAINING_HALL,
    RADAR_CONTROL_ROOM,
    MISSILE_CONTROL_ROOM
}

enum class StationType {
    RADAR_CONSOLE,
    MISSILE_CONTROL_CONSOLE,
    VEHICLE_MAINTENANCE,
    COMMAND_MEETING
}

data class InteractiveStation(
    val id: String,
    val label: String,
    val stationType: StationType,
    val interactX: Float,
    val interactY: Float,
    val interactZ: Float,
    val seatX: Float,
    val seatY: Float,
    val seatZ: Float,
    val seatYawDeg: Float,
    val buildingId: String
) {
    fun distanceTo(px: Float, pz: Float): Float = hypot(px - interactX, pz - interactZ)
}

data class EnterableFloorZone(
    val buildingName: String,
    val cx: Float,
    val cz: Float,
    val halfW: Float,
    val halfD: Float,
    val yawDeg: Float,
    val floorY: Float,
    val rampDepth: Float = 2.6f,
    val frontRampHalfWidth: Float = 3.1f,
    val hasSideRamps: Boolean = false,
    val sideRampDepth: Float = 2.0f,
    val isOutdoorPlatform: Boolean = false,
    val rampStartY: Float = 0f
) {
    /**
     * Returns elevated floor Y if (px, pz) is inside the building/platform or smoothly ascending its entrance/flank steps.
     */
    fun sampleGroundY(px: Float, pz: Float): Float {
        val rad = yawDeg * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val dx = px - cx
        val dz = pz - cz
        // Inverse rotation of (wx = cx + lx*cos + lz*sin, wz = cz - lx*sin + lz*cos)
        val lx = dx * cosA - dz * sinA
        val lz = dx * sinA + dz * cosA

        if (kotlin.math.abs(lx) <= halfW + 0.12f && kotlin.math.abs(lz) <= halfD + 0.12f) {
            return floorY
        }
        // Entrance stair ramp zone in front of door (+halfD .. +halfD + rampDepth)
        if (rampDepth > 0.01f && kotlin.math.abs(lx) <= frontRampHalfWidth && lz > halfD && lz <= halfD + rampDepth) {
            val t = 1f - ((lz - halfD) / rampDepth).coerceIn(0f, 1f)
            return rampStartY + (floorY - rampStartY) * t
        }
        // Optional left/right flank stair ramps (used by Central Parade Reviewing Stand!)
        if (hasSideRamps && kotlin.math.abs(lz) <= halfD - 0.15f) {
            val absX = kotlin.math.abs(lx)
            if (absX > halfW && absX <= halfW + sideRampDepth) {
                val t = 1f - ((absX - halfW) / sideRampDepth).coerceIn(0f, 1f)
                return floorY * t
            }
        }
        return 0f
    }
}

enum class DoorMotionType {
    SWING_DOUBLE,
    INDUSTRIAL_ROLLUP
}

class InteractiveDoor(
    val id: String,
    val buildingLabel: String,
    val centerX: Float,
    val centerY: Float,
    val centerZ: Float,
    val yawDeg: Float,
    val leftHingeX: Float,
    val leftHingeZ: Float,
    val rightHingeX: Float,
    val rightHingeZ: Float,
    val closedCollider: AABB,
    val motionType: DoorMotionType = DoorMotionType.SWING_DOUBLE,
    val doorWidth: Float = 2.6f,
    val doorHeight: Float = 2.55f
) {
    @Volatile var isOpen: Boolean = false
    @Volatile var openFraction: Float = 0f // 0 = closed, 1 = fully open (90 deg swing or raised overhead)
    @Volatile var passageHoldTimerSec: Float = 0f
    @Volatile var manuallyLockedOpen: Boolean = false

    fun distanceTo(px: Float, pz: Float): Float = hypot(px - centerX, pz - centerZ)

    fun blocksMovement(): Boolean = openFraction < 0.55f

    fun requestPassageOpen(holdSec: Float = 3.0f) {
        isOpen = true
        if (holdSec > passageHoldTimerSec) {
            passageHoldTimerSec = holdSec
        }
    }

    fun toggleManual() {
        isOpen = !isOpen
        manuallyLockedOpen = isOpen
        passageHoldTimerSec = 0f
    }

    fun update(dt: Float) {
        if (motionType == DoorMotionType.INDUSTRIAL_ROLLUP && isOpen && !manuallyLockedOpen && passageHoldTimerSec > 0f) {
            passageHoldTimerSec = (passageHoldTimerSec - dt).coerceAtLeast(0f)
            if (passageHoldTimerSec <= 0f) {
                isOpen = false
            }
        }
        val target = if (isOpen) 1f else 0f
        val speed = if (motionType == DoorMotionType.INDUSTRIAL_ROLLUP) 1.85f else 2.6f
        if (openFraction < target) {
            openFraction = (openFraction + dt * speed).coerceAtMost(target)
        } else if (openFraction > target) {
            openFraction = (openFraction - dt * speed).coerceAtLeast(target)
        }
    }
}

/**
 * Generates furnished 3D interiors fitting strictly inside the footprint of existing approved buildings,
 * preserving 100% of exterior architecture while adding hollow ground floors, working doorways,
 * floors, ceilings, interior lights, desks, chairs, beds, cabinets, workbenches, and colliders.
 */
object BuildingInteriorsBuilder {

    /**
     * Phase 07 Registry of exact physical 3D Control Room monitor surfaces populated during world build.
     * Preserves 100% of existing monitor positions, sizes, and orientations while allowing
     * ControlRoomScreenRenderer to render crisp, dynamic bilingual text directly onto the 3D screens.
     */
    val controlRoomMonitors = ArrayList<ControlRoomMonitorMount>()

    fun clearMonitorRegistry() {
        controlRoomMonitors.clear()
    }

    fun buildInteriorInsideBuilding(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        doors: MutableList<InteractiveDoor>,
        floorZones: MutableList<EnterableFloorZone>,
        stations: MutableList<InteractiveStation>? = null,
        buildingId: String,
        buildingLabel: String,
        type: BuildingInteriorType,
        cx: Float,
        cz: Float,
        width: Float,
        depth: Float,
        floorHeight: Float,
        plinthH: Float,
        yawDeg: Float
    ) {
        val rad = yawDeg * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        fun wx(lx: Float, lz: Float) = cx + lx * cosA + lz * sinA
        fun wz(lx: Float, lz: Float) = cz - lx * sinA + lz * cosA

        val wallT = 0.42f
        val halfW = width * 0.5f
        val halfD = depth * 0.5f
        val innerW = width - wallT * 2f - 0.1f
        val innerD = depth - wallT * 2f - 0.1f
        val floorY = plinthH + 0.02f
        val ceilY = plinthH + floorHeight - 0.18f

        // 1. Register walkable floor & entrance stair ramp elevation
        floorZones.add(
            EnterableFloorZone(
                buildingName = buildingLabel,
                cx = cx, cz = cz,
                halfW = halfW - 0.25f,
                halfD = halfD - 0.25f,
                yawDeg = yawDeg,
                floorY = plinthH
            )
        )

        // 2. Register interactive swinging double door at doorway (lx = 0, lz = +halfD)
        val doorHalfSpan = 1.32f
        val dX = wx(0f, halfD)
        val dZ = wz(0f, halfD)
        val lhX = wx(-doorHalfSpan, halfD)
        val lhZ = wz(-doorHalfSpan, halfD)
        val rhX = wx(doorHalfSpan, halfD)
        val rhZ = wz(doorHalfSpan, halfD)
        val doorColliderList = ArrayList<AABB>(1)
        ArchitecturalModules.addRotatedCollider(
            doorColliderList, dX, plinthH, dZ, 2.75f, 2.55f, 0.55f, yawDeg, blocksCamera = true
        )
        doors.add(
            InteractiveDoor(
                id = buildingId,
                buildingLabel = buildingLabel,
                centerX = dX,
                centerY = plinthH,
                centerZ = dZ,
                yawDeg = yawDeg,
                leftHingeX = lhX,
                leftHingeZ = lhZ,
                rightHingeX = rhX,
                rightHingeZ = rhZ,
                closedCollider = doorColliderList.first()
            )
        )

        // 3. Interior Tiled Floor Slab & Acoustic Ceiling + Recessed LED Ceiling Light Fixtures
        val floorColor = when (type) {
            BuildingInteriorType.MEDICAL_CLINIC -> floatArrayOf(0.82f, 0.86f, 0.86f)
            BuildingInteriorType.MAINTENANCE_WORKSHOP -> floatArrayOf(0.52f, 0.53f, 0.52f)
            BuildingInteriorType.CANTEEN -> floatArrayOf(0.75f, 0.72f, 0.66f)
            BuildingInteriorType.RADAR_CONTROL_ROOM -> floatArrayOf(0.26f, 0.30f, 0.33f)
            BuildingInteriorType.MISSILE_CONTROL_ROOM -> floatArrayOf(0.24f, 0.25f, 0.27f)
            else -> floatArrayOf(0.68f, 0.67f, 0.64f)
        }
        mb.addGroundQuad(
            cx = cx, y = floorY, cz = cz,
            w = innerW + 0.2f, d = innerD + 0.2f,
            mat = MaterialType.CONCRETE_PAVED,
            r = floorColor[0], g = floorColor[1], b = floorColor[2],
            yawDeg = yawDeg, uvMeters = 2.2f, lod = LodTier.BASE, ao = 0.92f
        )
        // Interior Ceiling Underside (skipBottom = false so looking up inside shows finished ceiling)
        val ceilTint = if (type == BuildingInteriorType.RADAR_CONTROL_ROOM || type == BuildingInteriorType.MISSILE_CONTROL_ROOM) 0.36f else 0.80f
        mb.addBox(
            cx = cx, bottomY = ceilY, cz = cz,
            w = innerW + 0.1f, h = 0.14f, d = innerD + 0.1f,
            mat = MaterialType.CONCRETE,
            r = ceilTint, g = ceilTint, b = ceilTint * 0.98f,
            yawDeg = yawDeg, uvMeters = 3f, lod = LodTier.BASE,
            bottomAo = 0.88f, topAo = 0.9f, skipBottom = false
        )

        // Glowing Interior Ceiling LED Light Strips (keeps interior naturally bright & readable)
        val lightCols = if (innerW > 20f) 4 else 2
        val lightRows = if (innerD > 11f) 2 else 1
        val lampCol = when (type) {
            BuildingInteriorType.MEDICAL_CLINIC -> Palette.LAMP_COOL
            BuildingInteriorType.RADAR_CONTROL_ROOM -> floatArrayOf(0.42f, 0.88f, 0.96f)
            BuildingInteriorType.MISSILE_CONTROL_ROOM -> floatArrayOf(0.96f, 0.66f, 0.34f)
            else -> Palette.LAMP_WARM
        }
        for (ix in 0 until lightCols) {
            val lx = -innerW * 0.34f + (if (lightCols > 1) innerW * 0.68f * ix / (lightCols - 1) else 0f)
            for (iz in 0 until lightRows) {
                val lz = if (lightRows == 1) 0f else -innerD * 0.22f + innerD * 0.44f * iz
                mb.addBox(
                    cx = wx(lx, lz), bottomY = ceilY - 0.08f, cz = wz(lx, lz),
                    w = 2.4f, h = 0.08f, d = 0.55f,
                    mat = MaterialType.EMISSIVE_LIGHT,
                    r = lampCol[0], g = lampCol[1], b = lampCol[2],
                    yawDeg = yawDeg, uvMeters = 1f, lod = LodTier.DETAIL, skipBottom = false
                )
            }
        }

        // 4. Tailored Interior Furnishings & Architecture by Building Role
        when (type) {
            BuildingInteriorType.ADMIN_HQ -> buildAdminHqInterior(mb, colliders, stations, buildingId, ::wx, ::wz, floorY, innerW, innerD, yawDeg)
            BuildingInteriorType.BARRACKS -> buildBarracksInterior(mb, colliders, ::wx, ::wz, floorY, innerW, innerD, yawDeg)
            BuildingInteriorType.MEDICAL_CLINIC -> buildMedicalInterior(mb, colliders, ::wx, ::wz, floorY, innerW, innerD, yawDeg)
            BuildingInteriorType.CANTEEN -> buildCanteenInterior(mb, colliders, ::wx, ::wz, floorY, innerW, innerD, yawDeg)
            BuildingInteriorType.MAINTENANCE_WORKSHOP -> buildWorkshopInterior(mb, colliders, stations, buildingId, ::wx, ::wz, floorY, innerW, innerD, yawDeg)
            BuildingInteriorType.TRAINING_HALL -> buildTrainingHallInterior(mb, colliders, ::wx, ::wz, floorY, innerW, innerD, yawDeg)
            BuildingInteriorType.RADAR_CONTROL_ROOM -> buildRadarControlRoomInterior(mb, colliders, stations, buildingId, ::wx, ::wz, floorY, innerW, innerD, yawDeg)
            BuildingInteriorType.MISSILE_CONTROL_ROOM -> buildMissileControlRoomInterior(mb, colliders, stations, buildingId, ::wx, ::wz, floorY, innerW, innerD, yawDeg)
            BuildingInteriorType.NONE -> Unit
        }
    }

    private fun buildAdminHqInterior(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        stations: MutableList<InteractiveStation>?,
        buildingId: String,
        wx: (Float, Float) -> Float,
        wz: (Float, Float) -> Float,
        floorY: Float,
        innerW: Float,
        innerD: Float,
        yawDeg: Float
    ) {
        // =========================================================================
        // UPDATE 13 PART 2 §5 — DETAILED 3-ZONE COMMAND HEADQUARTERS INTERIOR
        // Inside Admin HQ main building (cx = 0, cz = -26, innerW = 35.4, innerD = 14.4)
        // =========================================================================

        // Low glass-and-steel architectural room dividers separating the 3 organized zones (wide open walkways!)
        for (divX in floatArrayOf(-3.2f, 4.2f)) {
            mb.addBox(wx(divX, -innerD * 0.34f), floorY, wz(divX, -innerD * 0.34f), 0.16f, 2.8f, 3.6f, MaterialType.CONCRETE, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], yawDeg, 2f, LodTier.DETAIL)
            mb.addBox(wx(divX, -innerD * 0.12f), floorY + 0.95f, wz(divX, -innerD * 0.12f), 0.10f, 1.85f, 2.2f, MaterialType.GLASS, 0.24f, 0.42f, 0.48f, yawDeg, 1f, LodTier.DETAIL)
        }

        // -------------------------------------------------------------------------
        // ZONE 1: RADAR DISPLAY AREA (North-Center Wall, local X: -3.0..+4.0)
        // Large live animated fictional base radar screen + operations monitoring console
        // -------------------------------------------------------------------------
        val radarWallZ = -innerD * 0.46f
        mb.addBox(wx(0.5f, radarWallZ - 0.04f), floorY + 1.05f, wz(0.5f, radarWallZ - 0.04f), 5.6f, 2.35f, 0.16f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
        // Register live animated HQ Radar-Style Display screen (sweeping fictional circular radar + EN/AR telemetry!)
        controlRoomMonitors.add(
            ControlRoomMonitorMount(
                screenKind = ControlRoomScreenKind.RADAR_TRACKING,
                cx = wx(0.5f, radarWallZ + 0.06f),
                bottomY = floorY + 1.15f,
                cz = wz(0.5f, radarWallZ + 0.06f),
                width = 5.2f,
                height = 2.10f,
                yawDeg = yawDeg,
                roomId = buildingId
            )
        )
        // Radar Duty Watch Desk right in front of the Radar Display Area (clear entry aisle south of Z = -2.2)
        addDeskAndChair(mb, colliders, wx(0.5f, -3.5f), wz(0.5f, -3.5f), floorY, 3.8f, 1.05f, yawDeg, hasMonitor = true)
        // Briefing log binder & communications handset on radar desk
        mb.addBox(wx(1.45f, -3.5f), floorY + 0.79f, wz(1.45f, -3.5f), 0.42f, 0.04f, 0.30f, MaterialType.CONCRETE, 0.90f, 0.88f, 0.80f, yawDeg, 1f, LodTier.DETAIL)
        // Recessed floor cable tray connecting Radar Console to Operations Server Racks
        mb.addBox(wx(3.8f, -3.6f), floorY, wz(3.8f, -3.6f), 4.2f, 0.04f, 0.45f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)

        // -------------------------------------------------------------------------
        // ZONE 2: COMMAND OPERATIONS ROOM (East Wing, local X: +5.2..+15.6)
        // Tactical workstations, dual monitors, swivel chairs, server/comms racks & wall status displays
        // -------------------------------------------------------------------------
        val opsDesks = listOf(
            Triple(7.8f, -3.2f, yawDeg),
            Triple(12.2f, -3.2f, yawDeg),
            Triple(7.8f, 1.4f, yawDeg + 180f),
            Triple(12.2f, 1.4f, yawDeg + 180f)
        )
        for ((ox, oz, oyaw) in opsDesks) {
            if (kotlin.math.abs(ox) < innerW * 0.44f) {
                addDeskAndChair(mb, colliders, wx(ox, oz), wz(ox, oz), floorY, 2.7f, 1.12f, oyaw, hasMonitor = true)
            }
        }
        // Communications & Telemetry Server Racks along East Operations rear wall with green/cyan status LEDs
        for (rx in floatArrayOf(6.8f, 9.2f, 11.6f, 14.0f)) {
            if (rx < innerW * 0.44f) {
                val sx = wx(rx, -innerD * 0.42f)
                val sz = wz(rx, -innerD * 0.42f)
                mb.addBox(sx, floorY, sz, 1.15f, 2.45f, 0.92f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1.5f, LodTier.DETAIL)
                mb.addBox(wx(rx, -innerD * 0.42f + 0.48f), floorY + 1.85f, wz(rx, -innerD * 0.42f + 0.48f), 0.72f, 0.08f, 0.04f, MaterialType.EMISSIVE_LIGHT, 0.18f, 0.92f, 0.62f, yawDeg, 1f, LodTier.DETAIL)
                mb.addBox(wx(rx, -innerD * 0.42f + 0.48f), floorY + 1.55f, wz(rx, -innerD * 0.42f + 0.48f), 0.72f, 0.08f, 0.04f, MaterialType.EMISSIVE_LIGHT, 0.22f, 0.76f, 0.96f, yawDeg, 1f, LodTier.DETAIL)
                ArchitecturalModules.addRotatedCollider(colliders, sx, floorY, sz, 1.2f, 2.5f, 0.95f, yawDeg, blocksCamera = false)
            }
        }
        // East Wall Operations Overview Monitor
        if (innerW >= 24f) {
            controlRoomMonitors.add(
                ControlRoomMonitorMount(
                    screenKind = ControlRoomScreenKind.OVERVIEW,
                    cx = wx(innerW * 0.46f, -0.8f),
                    bottomY = floorY + 1.25f,
                    cz = wz(innerW * 0.46f, -0.8f),
                    width = 4.4f,
                    height = 1.95f,
                    yawDeg = yawDeg - 90f,
                    roomId = buildingId
                )
            )
        }

        // -------------------------------------------------------------------------
        // ZONE 3: COMMAND MEETING ROOM (West Wing, centered cleanly at world (-8.4, -23.8) -> local (-8.4, +2.2))
        // Matches CommandHqOperationsSystem.MEETING_SEATS exactly!
        // -------------------------------------------------------------------------
        val tblLocalX = -8.4f
        val tblLocalZ = 2.2f // world cz = -26 + 2.2 = -23.8f (matches CommandHqOperationsSystem.MEETING_ROOM_CENTER_Z!)
        val tblWorldX = wx(tblLocalX, tblLocalZ)
        val tblWorldZ = wz(tblLocalX, tblLocalZ)

        // Polished dark walnut & brass conference table + central tabletop inlay + briefing folders
        mb.addBox(tblWorldX, floorY, tblWorldZ, 5.4f, 0.80f, 2.15f, MaterialType.WOOD_TRAINING, 0.36f, 0.24f, 0.16f, yawDeg, 2f, LodTier.DETAIL)
        mb.addBox(tblWorldX, floorY + 0.80f, tblWorldZ, 4.7f, 0.04f, 1.45f, MaterialType.MARKING_PAINT, 0.16f, 0.30f, 0.26f, yawDeg, 2f, LodTier.DETAIL)
        // Briefing folders & brass nameplate plaques along conference table
        for (fx in floatArrayOf(-1.8f, -0.6f, 0.6f, 1.8f)) {
            mb.addBox(wx(tblLocalX + fx, tblLocalZ - 0.72f), floorY + 0.84f, wz(tblLocalX + fx, tblLocalZ - 0.72f), 0.38f, 0.03f, 0.28f, MaterialType.CONCRETE, 0.90f, 0.88f, 0.82f, yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(tblLocalX + fx, tblLocalZ + 0.72f), floorY + 0.84f, wz(tblLocalX + fx, tblLocalZ + 0.72f), 0.38f, 0.03f, 0.28f, MaterialType.CONCRETE, 0.90f, 0.88f, 0.82f, yawDeg, 1f, LodTier.DETAIL)
        }
        ArchitecturalModules.addRotatedCollider(colliders, tblWorldX, floorY, tblWorldZ, 5.5f, 0.95f, 2.25f, yawDeg, blocksCamera = false)

        // 9 Distinct Unit Leader Conference Chairs aligned with CommandHqOperationsSystem.MEETING_SEATS (zero table overlap)
        for ((seatX, seatZ, seatYaw) in CommandHqOperationsSystem.MEETING_SEATS) {
            mb.addBox(seatX, floorY, seatZ, 0.56f, 0.46f, 0.54f, MaterialType.METAL_PAINTED, 0.22f, 0.25f, 0.28f, seatYaw, 1f, LodTier.DETAIL)
            val rad = seatYaw * (PI / 180.0)
            val backX = seatX - sin(rad).toFloat() * 0.24f
            val backZ = seatZ - cos(rad).toFloat() * 0.24f
            mb.addBox(backX, floorY + 0.46f, backZ, 0.54f, 0.56f, 0.10f, MaterialType.METAL_PAINTED, 0.24f, 0.28f, 0.30f, seatYaw, 1f, LodTier.DETAIL)
        }

        // Dedicated Elevated COMMANDER CHAIR at East Head of Conference Table (-4.75, -23.8), facing West (-90°)
        val cmdChairX = wx(tblLocalX + 3.65f, tblLocalZ)
        val cmdChairZ = wz(tblLocalX + 3.65f, tblLocalZ)
        mb.addBox(cmdChairX, floorY, cmdChairZ, 0.74f, 0.50f, 0.70f, MaterialType.METAL_PAINTED, 0.32f, 0.24f, 0.16f, yawDeg - 90f, 1f, LodTier.DETAIL)
        mb.addBox(cmdChairX + 0.30f, floorY + 0.50f, cmdChairZ, 0.14f, 0.78f, 0.68f, MaterialType.METAL_PAINTED, 0.36f, 0.26f, 0.16f, yawDeg, 1f, LodTier.DETAIL)
        // Gold command crest bar on Commander Chair headrest
        mb.addBox(cmdChairX + 0.30f, floorY + 1.24f, cmdChairZ, 0.16f, 0.08f, 0.56f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], yawDeg, 1f, LodTier.DETAIL)

        // Register Interactive Commander Chair Station so Player can physically sit & lead HQ Meetings!
        stations?.add(
            InteractiveStation(
                id = "hq_commander_chair",
                label = "COMMANDER CHAIR · HQ MEETING",
                stationType = StationType.COMMAND_MEETING,
                interactX = cmdChairX + 0.55f,
                interactY = floorY,
                interactZ = cmdChairZ,
                seatX = cmdChairX,
                seatY = floorY,
                seatZ = cmdChairZ,
                seatYawDeg = yawDeg - 90f,
                buildingId = buildingId
            )
        )

        // West Meeting Room Briefing Presentation Screen
        if (innerW >= 24f) {
            controlRoomMonitors.add(
                ControlRoomMonitorMount(
                    screenKind = ControlRoomScreenKind.MAINTENANCE,
                    cx = wx(-innerW * 0.46f, tblLocalZ),
                    bottomY = floorY + 1.20f,
                    cz = wz(-innerW * 0.46f, tblLocalZ),
                    width = 4.4f,
                    height = 1.95f,
                    yawDeg = yawDeg + 90f,
                    roomId = buildingId
                )
            )
        }
        // Meeting Room Rear Filing & Briefing Cabinets
        for (cxOff in floatArrayOf(-13.8f, -11.4f, -9.0f)) {
            if (kotlin.math.abs(cxOff) < innerW * 0.44f) {
                addStorageCabinet(mb, colliders, wx(cxOff, -innerD * 0.42f), wz(cxOff, -innerD * 0.42f), floorY, yawDeg)
            }
        }
    }

    /** Shared millimeter-exact layout constants for Primary Squad Barracks (28.0m x 12.6m, 21 beds each). */
    val BARRACKS_PRIMARY_BACK_BUNK_XS: FloatArray = floatArrayOf(-11.4f, -8.4f, -5.4f, 5.4f, 8.4f, 11.4f)
    val BARRACKS_PRIMARY_FRONT_BUNK_XS: FloatArray = floatArrayOf(-11.4f, -6.8f, 6.8f, 11.4f)
    const val BARRACKS_COMMANDER_BED_LX: Float = -1.6f
    const val BARRACKS_PRIMARY_ROW_LZ: Float = 3.75f
    val BARRACKS_SUPPORT_BUNK_XS: FloatArray = floatArrayOf(-6.8f, -4.1f, -1.4f, 1.4f, 4.1f, 6.8f)

    /** Shared millimeter-exact layout constants for Expanded Base Restaurant (44.0m x 22.0m, 30 tables / 120 seats). */
    const val CANTEEN_CX: Float = 108.0f
    const val CANTEEN_CZ: Float = 70.0f
    val CANTEEN_TABLE_LOCAL_XS: FloatArray = floatArrayOf(-18.4f, -14.6f, -10.8f, -7.0f, -3.2f, 3.2f, 7.0f, 10.8f, 14.6f, 18.4f)
    val CANTEEN_TABLE_LOCAL_ZS: FloatArray = floatArrayOf(-1.60f, 2.20f, 6.00f)

    private fun buildBarracksInterior(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        wx: (Float, Float) -> Float,
        wz: (Float, Float) -> Float,
        floorY: Float,
        innerW: Float,
        innerD: Float,
        yawDeg: Float
    ) {
        if (innerW >= 24.0f) {
            // === EXPANDED PRIMARY SQUAD BARRACKS (28m x 12.6m): 10 double-bunks (20 soldier beds) + 1 Commander single bed = 21 physical 3D beds ===
            val backZ = -BARRACKS_PRIMARY_ROW_LZ
            val frontZ = BARRACKS_PRIMARY_ROW_LZ

            // 1. Six Rear-Wall Double-Bunk Beds (12 soldier beds) facing central aisle
            for (bx in BARRACKS_PRIMARY_BACK_BUNK_XS) {
                addMilitaryBunkBed(mb, colliders, wx(bx, backZ), wz(bx, backZ), floorY, yawDeg)
            }

            // 2. Four Front-Flank Double-Bunk Beds (8 soldier beds) facing central aisle, keeping doorway wide open
            for (bx in BARRACKS_PRIMARY_FRONT_BUNK_XS) {
                addMilitaryBunkBed(mb, colliders, wx(bx, frontZ), wz(bx, frontZ), floorY, (yawDeg + 180f) % 360f)
            }

            // 3. Dedicated Squad Commander Single Military Bed + Duty Desk & Bedside Footlocker
            addMilitarySingleBed(mb, colliders, wx(BARRACKS_COMMANDER_BED_LX, backZ), wz(BARRACKS_COMMANDER_BED_LX, backZ), floorY, yawDeg)
            addDeskAndChair(mb, colliders, wx(2.15f, -4.35f), wz(2.15f, -4.35f), floorY, 2.0f, 0.90f, yawDeg, hasMonitor = false)

            // 4. 21 Individual Personal Military Steel Lockers (zero interference with bed-side entry clearances or central aisle!)
            val backWallLockerXs = floatArrayOf(-12.70f, -9.90f, -6.90f, -3.90f, 0.15f, 3.90f, 6.90f, 9.90f, 12.70f)
            for (lx in backWallLockerXs) {
                addBarracksLocker(mb, colliders, wx(lx, -5.28f), wz(lx, -5.28f), floorY, yawDeg)
            }
            val frontWallLockerXs = floatArrayOf(-12.70f, -9.10f, -5.15f, -3.80f, 3.80f, 5.15f, 9.10f, 12.70f)
            for (lx in frontWallLockerXs) {
                addBarracksLocker(mb, colliders, wx(lx, 5.28f), wz(lx, 5.28f), floorY, (yawDeg + 180f) % 360f)
            }
            // Four side-wall lockers (2 West end, 2 East end) -> 9 + 8 + 4 = 21 individual lockers!
            for (lz in floatArrayOf(-1.25f, 1.25f)) {
                addBarracksLocker(mb, colliders, wx(-12.95f, lz), wz(-12.95f, lz), floorY, (yawDeg + 90f) % 360f)
                addBarracksLocker(mb, colliders, wx(12.95f, lz), wz(12.95f, lz), floorY, (yawDeg + 270f) % 360f)
            }

            // 5. Recessed Warm Ceiling Light Strips & Central Aisle Runner Flooring
            mb.addBox(wx(0f, 0f), floorY + 0.008f, wz(0f, 0f), innerW - 1.2f, 0.015f, 2.45f, MaterialType.CONCRETE_PAVED, 0.56f, 0.58f, 0.55f, yawDeg, 3f, LodTier.DETAIL)
            for (lightX in floatArrayOf(-9.0f, -3.0f, 3.0f, 9.0f)) {
                mb.addBox(wx(lightX, 0f), floorY + 2.98f, wz(lightX, 0f), 2.8f, 0.06f, 0.34f, MaterialType.EMISSIVE_LIGHT, 0.98f, 0.94f, 0.84f, yawDeg, 1f, LodTier.DETAIL)
            }
        } else {
            // === SUPPORT UNIT BARRACKS (18m x 8.5m): 6 double-bunks (12 physical beds) + lockers + ceiling lights ===
            val bunkZ = -innerD * 0.30f
            for (bx in BARRACKS_SUPPORT_BUNK_XS) {
                if (kotlin.math.abs(bx) > innerW * 0.45f) continue
                addMilitaryBunkBed(mb, colliders, wx(bx, bunkZ), wz(bx, bunkZ), floorY, yawDeg)
            }
            for (lx in floatArrayOf(-6.8f, -4.8f, 4.8f, 6.8f)) {
                if (kotlin.math.abs(lx) < innerW * 0.44f) {
                    addBarracksLocker(mb, colliders, wx(lx, innerD * 0.42f), wz(lx, innerD * 0.42f), floorY, (yawDeg + 180f) % 360f)
                }
            }
            for (lightX in floatArrayOf(-4.5f, 4.5f)) {
                mb.addBox(wx(lightX, 0f), floorY + 3.05f, wz(lightX, 0f), 2.4f, 0.06f, 0.30f, MaterialType.EMISSIVE_LIGHT, 0.98f, 0.94f, 0.84f, yawDeg, 1f, LodTier.DETAIL)
            }
        }
    }

    /** Exact world coordinates (x, y, z) above the 4 simmering stockpots/pans in expanded base_canteen for subtle rising 3D cooking steam. */
    val KITCHEN_STOVE_STEAM_POINTS: List<FloatArray> = listOf(
        floatArrayOf(115.85f, 1.88f, 79.10f),
        floatArrayOf(114.55f, 1.88f, 79.10f),
        floatArrayOf(111.05f, 1.88f, 79.10f),
        floatArrayOf(109.75f, 1.88f, 79.10f)
    )

    private fun buildMedicalInterior(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        wx: (Float, Float) -> Float,
        wz: (Float, Float) -> Float,
        floorY: Float,
        innerW: Float,
        innerD: Float,
        yawDeg: Float
    ) {
        // 1. Clean Clinical Reception Desk facing entry (front-right, clear entry aisle on X=0)
        val recX = 3.6f
        val recZ = 3.35f
        mb.addBox(wx(recX, recZ), floorY, wz(recX, recZ), 3.3f, 0.98f, 0.96f, MaterialType.CONCRETE, Palette.WHITE_MEDICAL[0], Palette.WHITE_MEDICAL[1], Palette.WHITE_MEDICAL[2], yawDeg, 2f, LodTier.DETAIL)
        mb.addBox(wx(recX, recZ + 0.44f), floorY + 0.42f, wz(recX, recZ + 0.44f), 3.25f, 0.14f, 0.10f, MaterialType.MARKING_PAINT, 0.16f, 0.56f, 0.62f, yawDeg, 1.5f, LodTier.DETAIL)
        // Dual clinical reception computer monitors + keyboard
        for (mx in floatArrayOf(-0.68f, 0.52f)) {
            mb.addBox(wx(recX + mx, recZ + 0.08f), floorY + 0.98f, wz(recX + mx, recZ + 0.08f), 0.10f, 0.22f, 0.10f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(recX + mx, recZ + 0.10f), floorY + 1.16f, wz(recX + mx, recZ + 0.10f), 0.58f, 0.36f, 0.06f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(recX + mx, recZ + 0.06f), floorY + 1.20f, wz(recX + mx, recZ + 0.06f), 0.50f, 0.28f, 0.03f, MaterialType.EMISSIVE_LIGHT, 0.26f, 0.86f, 0.82f, yawDeg, 1f, LodTier.DETAIL)
        }
        // Receptionist swivel chair behind desk (no collider so receptionist NPC sits cleanly)
        mb.addBox(wx(recX, recZ - 0.92f), floorY, wz(recX, recZ - 0.92f), 0.52f, 0.46f, 0.52f, MaterialType.METAL_PAINTED, 0.18f, 0.38f, 0.44f, yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(wx(recX, recZ - 1.14f), floorY + 0.46f, wz(recX, recZ - 1.14f), 0.50f, 0.52f, 0.10f, MaterialType.METAL_PAINTED, 0.18f, 0.38f, 0.44f, yawDeg, 1f, LodTier.DETAIL)
        ArchitecturalModules.addRotatedCollider(colliders, wx(recX, recZ), floorY, wz(recX, recZ), 3.35f, 1.15f, 1.05f, yawDeg, blocksCamera = false)

        // 2. Patient Waiting Area (front-left: 4 clinical chairs + low magazine table)
        for (cxWait in floatArrayOf(-8.6f, -7.0f, -5.4f, -3.8f)) {
            mb.addBox(wx(cxWait, 4.45f), floorY, wz(cxWait, 4.45f), 0.62f, 0.44f, 0.58f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(cxWait, 4.45f), floorY + 0.42f, wz(cxWait, 4.45f), 0.56f, 0.08f, 0.52f, MaterialType.CMU_BLOCK, 0.18f, 0.52f, 0.58f, yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(cxWait, 4.72f), floorY + 0.46f, wz(cxWait, 4.72f), 0.56f, 0.48f, 0.09f, MaterialType.CMU_BLOCK, 0.18f, 0.52f, 0.58f, yawDeg, 1f, LodTier.DETAIL)
        }
        // Waiting side table (small)
        mb.addBox(wx(-6.2f, 3.05f), floorY, wz(-6.2f, 3.05f), 1.45f, 0.48f, 0.68f, MaterialType.CONCRETE, Palette.WHITE_MEDICAL[0], Palette.WHITE_MEDICAL[1], Palette.WHITE_MEDICAL[2], yawDeg, 1.5f, LodTier.DETAIL)
        ArchitecturalModules.addRotatedCollider(colliders, wx(-6.2f, 3.05f), floorY, wz(-6.2f, 3.05f), 1.50f, 0.6f, 0.72f, yawDeg, blocksCamera = false)

        // 3. Four Clinical Patient Ward Beds along rear wall (lx = -9.0, -5.0, -1.0, +3.0; lz = -3.40)
        // Each bed includes steel frame, side rails, elevated pillow, light-blue blanket, bedside Vital Monitor, and IV Stand!
        val bedXs = floatArrayOf(-9.0f, -5.0f, -1.0f, 3.0f)
        val bedZ = -3.40f
        for (bx in bedXs) {
            if (kotlin.math.abs(bx) > innerW * 0.46f) continue
            // Bed undercarriage & steel frame
            mb.addBox(wx(bx, bedZ), floorY + 0.14f, wz(bx, bedZ), 1.16f, 0.44f, 2.18f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 2f, LodTier.DETAIL)
            // Headboard & footboard
            mb.addBox(wx(bx, bedZ - 1.06f), floorY + 0.12f, wz(bx, bedZ - 1.06f), 1.18f, 1.05f, 0.09f, MaterialType.CONCRETE, Palette.WHITE_MEDICAL[0], Palette.WHITE_MEDICAL[1], Palette.WHITE_MEDICAL[2], yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(bx, bedZ + 1.06f), floorY + 0.12f, wz(bx, bedZ + 1.06f), 1.18f, 0.78f, 0.08f, MaterialType.CONCRETE, Palette.WHITE_MEDICAL[0], Palette.WHITE_MEDICAL[1], Palette.WHITE_MEDICAL[2], yawDeg, 1f, LodTier.DETAIL)
            // Side safety rails
            mb.addBox(wx(bx - 0.59f, bedZ - 0.15f), floorY + 0.62f, wz(bx - 0.59f, bedZ - 0.15f), 0.05f, 0.34f, 1.18f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(bx + 0.59f, bedZ - 0.15f), floorY + 0.62f, wz(bx + 0.59f, bedZ - 0.15f), 0.05f, 0.34f, 1.18f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1f, LodTier.DETAIL)
            // White mattress + pillow + light-blue hospital blanket
            mb.addBox(wx(bx, bedZ), floorY + 0.58f, wz(bx, bedZ), 1.08f, 0.22f, 2.04f, MaterialType.CONCRETE, Palette.WHITE_MEDICAL[0], Palette.WHITE_MEDICAL[1], Palette.WHITE_MEDICAL[2], yawDeg, 2f, LodTier.DETAIL)
            mb.addBox(wx(bx, bedZ - 0.72f), floorY + 0.80f, wz(bx, bedZ - 0.72f), 0.78f, 0.13f, 0.42f, MaterialType.CONCRETE, 0.96f, 0.97f, 0.98f, yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(bx, bedZ + 0.24f), floorY + 0.78f, wz(bx, bedZ + 0.24f), 1.06f, 0.09f, 1.38f, MaterialType.CMU_BLOCK, 0.48f, 0.72f, 0.82f, yawDeg, 1.5f, LodTier.DETAIL)
            ArchitecturalModules.addRotatedCollider(colliders, wx(bx, bedZ), floorY, wz(bx, bedZ), 1.24f, 0.95f, 2.24f, yawDeg, blocksCamera = false)

            // Bedside Vital Signs Monitor on rolling stand (right side of head)
            val monX = bx + 0.96f
            val monZ = bedZ - 0.76f
            mb.addBox(wx(monX, monZ), floorY, wz(monX, monZ), 0.44f, 0.78f, 0.42f, MaterialType.CONCRETE, Palette.WHITE_MEDICAL[0], Palette.WHITE_MEDICAL[1], Palette.WHITE_MEDICAL[2], yawDeg, 1f, LodTier.DETAIL)
            mb.addCylinderY(wx(monX, monZ), floorY + 0.78f, wz(monX, monZ), 0.03f, 0.03f, 0.52f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2])
            mb.addBox(wx(monX, monZ), floorY + 1.26f, wz(monX, monZ), 0.42f, 0.34f, 0.14f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
            // Glowing green ECG vital monitor screen + amber telemetry bar
            mb.addBox(wx(monX, monZ + 0.075f), floorY + 1.31f, wz(monX, monZ + 0.075f), 0.34f, 0.24f, 0.02f, MaterialType.EMISSIVE_LIGHT, 0.16f, 0.90f, 0.46f, yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(monX, monZ + 0.085f), floorY + 1.48f, wz(monX, monZ + 0.085f), 0.30f, 0.04f, 0.02f, MaterialType.EMISSIVE_LIGHT, 0.96f, 0.76f, 0.18f, yawDeg, 1f, LodTier.DETAIL)

            // Chrome IV Stand + Hanging Translucent Drip Bag (left side of head)
            val ivX = bx - 0.90f
            val ivZ = bedZ - 0.72f
            mb.addBox(wx(ivX, ivZ), floorY, wz(ivX, ivZ), 0.38f, 0.06f, 0.38f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
            mb.addCylinderY(wx(ivX, ivZ), floorY + 0.06f, wz(ivX, ivZ), 0.02f, 0.018f, 1.98f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2])
            mb.addBox(wx(ivX, ivZ), floorY + 2.02f, wz(ivX, ivZ), 0.30f, 0.03f, 0.04f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(ivX + 0.11f, ivZ), floorY + 1.72f, wz(ivX + 0.11f, ivZ), 0.11f, 0.24f, 0.07f, MaterialType.GLASS, 0.76f, 0.90f, 0.96f, yawDeg, 1f, LodTier.DETAIL)
        }

        // Clinical Privacy Partition Dividers between bays
        for (px in floatArrayOf(-7.0f, -3.0f, 1.0f)) {
            mb.addBox(wx(px, -3.55f), floorY, wz(px, -3.55f), 0.10f, 1.92f, 2.35f, MaterialType.CONCRETE, 0.80f, 0.88f, 0.90f, yawDeg, 2f, LodTier.DETAIL)
        }

        // 4. Examination Room / Diagnostic Wing (Right side: Examination table, rolling diagnostic cart, clinician desk)
        // Examination Table
        mb.addBox(wx(8.6f, -3.25f), floorY, wz(8.6f, -3.25f), 0.92f, 0.72f, 1.95f, MaterialType.CONCRETE, Palette.WHITE_MEDICAL[0], Palette.WHITE_MEDICAL[1], Palette.WHITE_MEDICAL[2], yawDeg, 1.5f, LodTier.DETAIL)
        mb.addBox(wx(8.6f, -3.25f), floorY + 0.72f, wz(8.6f, -3.25f), 0.88f, 0.14f, 1.90f, MaterialType.CMU_BLOCK, 0.14f, 0.46f, 0.54f, yawDeg, 1.5f, LodTier.DETAIL)
        ArchitecturalModules.addRotatedCollider(colliders, wx(8.6f, -3.25f), floorY, wz(8.6f, -3.25f), 1.0f, 0.9f, 2.0f, yawDeg, blocksCamera = false)

        // Rolling Diagnostic Equipment Cart beside exam table
        mb.addBox(wx(6.55f, -3.15f), floorY + 0.10f, wz(6.55f, -3.15f), 0.72f, 0.82f, 0.54f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(wx(6.55f, -3.15f), floorY + 0.92f, wz(6.55f, -3.15f), 0.52f, 0.36f, 0.18f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(wx(6.55f, -3.05f), floorY + 0.98f, wz(6.55f, -3.05f), 0.44f, 0.24f, 0.03f, MaterialType.EMISSIVE_LIGHT, 0.20f, 0.82f, 0.94f, yawDeg, 1f, LodTier.DETAIL)

        // Clinician Doctor's Desk & Chair (right mid-wall)
        addDeskAndChair(mb, colliders, wx(9.2f, 0.35f), wz(9.2f, 0.35f), floorY, 2.1f, 0.95f, yawDeg - 90f, hasMonitor = true)

        // Mobile Stretcher / Gurney parked along front-right wall
        mb.addBox(wx(9.4f, 3.65f), floorY + 0.18f, wz(9.4f, 3.65f), 2.05f, 0.52f, 0.76f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1.5f, LodTier.DETAIL)
        mb.addBox(wx(9.4f, 3.65f), floorY + 0.70f, wz(9.4f, 3.65f), 1.98f, 0.12f, 0.72f, MaterialType.CMU_BLOCK, 0.24f, 0.54f, 0.74f, yawDeg, 1.5f, LodTier.DETAIL)
        ArchitecturalModules.addRotatedCollider(colliders, wx(9.4f, 3.65f), floorY, wz(9.4f, 3.65f), 2.1f, 0.85f, 0.82f, yawDeg, blocksCamera = false)

        // Wheelchair parked near left side waiting area
        val wcX = -10.05f
        val wcZ = 1.45f
        mb.addBox(wx(wcX, wcZ), floorY + 0.44f, wz(wcX, wcZ), 0.56f, 0.08f, 0.52f, MaterialType.METAL_PAINTED, 0.18f, 0.22f, 0.28f, yawDeg + 90f, 1f, LodTier.DETAIL)
        mb.addBox(wx(wcX - 0.24f, wcZ), floorY + 0.50f, wz(wcX - 0.24f, wcZ), 0.08f, 0.48f, 0.52f, MaterialType.METAL_PAINTED, 0.18f, 0.22f, 0.28f, yawDeg + 90f, 1f, LodTier.DETAIL)
        mb.addCylinderHorizontal(wx(wcX, wcZ - 0.30f), floorY + 0.32f, wz(wcX, wcZ - 0.30f), 0.30f, 0.06f, 10, yawDeg, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
        mb.addCylinderHorizontal(wx(wcX, wcZ + 0.30f), floorY + 0.32f, wz(wcX, wcZ + 0.30f), 0.30f, 0.06f, 10, yawDeg, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])

        // 5. Pharmacy & Medical Supply Storage Cabinets + Wall Medical Cross Emblem
        for (cabX in floatArrayOf(5.4f, 7.2f, 10.2f)) {
            addStorageCabinet(mb, colliders, wx(cabX, -5.25f), wz(cabX, -5.25f), floorY, yawDeg, color = Palette.WHITE_MEDICAL)
        }
        addStorageCabinet(mb, colliders, wx(-10.55f, -1.1f), wz(-10.55f, -1.1f), floorY, yawDeg + 90f, color = Palette.WHITE_MEDICAL)
        // Clinical red cross wall sign above pharmacy cabinets
        mb.addBox(wx(6.3f, -5.65f), floorY + 2.38f, wz(6.3f, -5.65f), 0.72f, 0.20f, 0.06f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(wx(6.3f, -5.65f), floorY + 2.12f, wz(6.3f, -5.65f), 0.20f, 0.72f, 0.06f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], yawDeg, 1f, LodTier.DETAIL)
    }

    private fun buildCanteenInterior(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        wx: (Float, Float) -> Float,
        wz: (Float, Float) -> Float,
        floorY: Float,
        innerW: Float,
        innerD: Float,
        yawDeg: Float
    ) {
        // =========================================================================
        // A. EXPANDED REAR COMMERCIAL MILITARY KITCHEN ZONE (lz = -9.90 .. -5.90)
        // =========================================================================
        val kitchenZ = -9.15f
        // Clean light-grey commercial kitchen tile floor distinguishing rear culinary zone
        mb.addBox(wx(0f, -7.85f), floorY + 0.005f, wz(0f, -7.85f), innerW - 0.6f, 0.02f, 4.30f, MaterialType.CONCRETE, 0.76f, 0.79f, 0.80f, yawDeg, 2.5f, LodTier.DETAIL)

        // 1. Double Stainless Kitchen Sink & Faucets (left rear wall)
        mb.addBox(wx(-13.8f, kitchenZ), floorY, wz(-13.8f, kitchenZ), 2.8f, 0.90f, 1.05f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 2f, LodTier.DETAIL)
        mb.addBox(wx(-14.4f, kitchenZ + 0.05f), floorY + 0.86f, wz(-14.4f, kitchenZ + 0.05f), 0.92f, 0.06f, 0.68f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(wx(-13.2f, kitchenZ + 0.05f), floorY + 0.86f, wz(-13.2f, kitchenZ + 0.05f), 0.92f, 0.06f, 0.68f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
        for (fx in floatArrayOf(-14.4f, -13.2f)) {
            mb.addCylinderY(wx(fx, kitchenZ - 0.35f), floorY + 0.90f, wz(fx, kitchenZ - 0.35f), 0.025f, 0.025f, 0.34f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2])
            mb.addBox(wx(fx, kitchenZ - 0.23f), floorY + 1.22f, wz(fx, kitchenZ - 0.23f), 0.05f, 0.04f, 0.24f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1f, LodTier.DETAIL)
        }
        ArchitecturalModules.addRotatedCollider(colliders, wx(-13.8f, kitchenZ), floorY, wz(-13.8f, kitchenZ), 2.85f, 1.1f, 1.12f, yawDeg, blocksCamera = false)

        // 2. Two Commercial Military Stove Ranges with Glowing Burners, Stockpots & Sauté Pans
        val stoveCentersX = floatArrayOf(-7.2f, -2.4f)
        for (sx in stoveCentersX) {
            mb.addBox(wx(sx, kitchenZ), floorY, wz(sx, kitchenZ), 2.95f, 0.92f, 1.12f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
            mb.addBox(wx(sx, kitchenZ + 0.59f), floorY + 0.74f, wz(sx, kitchenZ + 0.59f), 2.85f, 0.14f, 0.06f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(sx - 0.72f, kitchenZ + 0.58f), floorY + 0.14f, wz(sx - 0.72f, kitchenZ + 0.58f), 1.18f, 0.52f, 0.06f, MaterialType.METAL_PAINTED, Palette.HANGAR_STEEL[0], Palette.HANGAR_STEEL[1], Palette.HANGAR_STEEL[2], yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(sx + 0.72f, kitchenZ + 0.58f), floorY + 0.14f, wz(sx + 0.72f, kitchenZ + 0.58f), 1.18f, 0.52f, 0.06f, MaterialType.METAL_PAINTED, Palette.HANGAR_STEEL[0], Palette.HANGAR_STEEL[1], Palette.HANGAR_STEEL[2], yawDeg, 1f, LodTier.DETAIL)
            for (bxOff in floatArrayOf(-0.65f, 0.65f)) {
                mb.addCylinderY(wx(sx + bxOff, kitchenZ + 0.05f), floorY + 0.92f, wz(sx + bxOff, kitchenZ + 0.05f), 0.24f, 0.24f, 0.03f, 10, MaterialType.EMISSIVE_LIGHT, 0.96f, 0.42f, 0.12f)
                val isStockpot = (bxOff < 0f)
                val potH = if (isStockpot) 0.34f else 0.14f
                val potR = if (isStockpot) 0.25f else 0.28f
                mb.addCylinderY(wx(sx + bxOff, kitchenZ + 0.05f), floorY + 0.95f, wz(sx + bxOff, kitchenZ + 0.05f), potR, potR, potH, 10, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2])
                mb.addCylinderY(wx(sx + bxOff, kitchenZ + 0.05f), floorY + 0.95f + potH - 0.03f, wz(sx + bxOff, kitchenZ + 0.05f), potR * 0.88f, potR * 0.88f, 0.04f, 8, MaterialType.MARKING_PAINT, 0.76f, 0.36f, 0.16f)
            }
            ArchitecturalModules.addRotatedCollider(colliders, wx(sx, kitchenZ), floorY, wz(sx, kitchenZ), 3.0f, 1.15f, 1.18f, yawDeg, blocksCamera = false)
        }

        // 3. Overhead Stainless Exhaust Ventilation Hood above Stoves + Ducts + Task Light
        mb.addBox(wx(-4.8f, kitchenZ + 0.10f), floorY + 2.25f, wz(-4.8f, kitchenZ + 0.10f), 8.6f, 0.62f, 1.38f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 2f, LodTier.DETAIL)
        mb.addBox(wx(-4.8f, kitchenZ + 0.10f), floorY + 2.22f, wz(-4.8f, kitchenZ + 0.10f), 7.8f, 0.04f, 0.24f, MaterialType.EMISSIVE_LIGHT, 0.98f, 0.94f, 0.84f, yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(wx(-6.8f, kitchenZ - 0.05f), floorY + 2.87f, wz(-6.8f, kitchenZ - 0.05f), 0.75f, 0.65f, 0.65f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(wx(-2.8f, kitchenZ - 0.05f), floorY + 2.87f, wz(-2.8f, kitchenZ - 0.05f), 0.75f, 0.65f, 0.65f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1f, LodTier.DETAIL)

        // 4. Expanded Food Preparation Counters with Cutting Boards, Ingredients & Upper Supply Shelves
        for (px in floatArrayOf(3.4f, 8.8f, 14.2f)) {
            mb.addBox(wx(px, kitchenZ), floorY, wz(px, kitchenZ), 4.2f, 0.90f, 1.10f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 2f, LodTier.DETAIL)
            mb.addBox(wx(px - 0.95f, kitchenZ + 0.10f), floorY + 0.90f, wz(px - 0.95f, kitchenZ + 0.10f), 0.76f, 0.04f, 0.48f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(px + 0.25f, kitchenZ), floorY + 0.90f, wz(px + 0.25f, kitchenZ), 0.56f, 0.14f, 0.42f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(px + 0.25f, kitchenZ), floorY + 1.02f, wz(px + 0.25f, kitchenZ), 0.48f, 0.04f, 0.34f, MaterialType.MARKING_PAINT, 0.24f, 0.64f, 0.26f, yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(px + 1.15f, kitchenZ), floorY + 0.90f, wz(px + 1.15f, kitchenZ), 0.56f, 0.14f, 0.42f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(px + 1.15f, kitchenZ), floorY + 1.02f, wz(px + 1.15f, kitchenZ), 0.48f, 0.04f, 0.34f, MaterialType.MARKING_PAINT, 0.84f, 0.28f, 0.18f, yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(px, kitchenZ - 0.37f), floorY + 1.78f, wz(px, kitchenZ - 0.37f), 3.8f, 0.08f, 0.48f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1.5f, LodTier.DETAIL)
            ArchitecturalModules.addRotatedCollider(colliders, wx(px, kitchenZ), floorY, wz(px, kitchenZ), 4.25f, 1.1f, 1.15f, yawDeg, blocksCamera = false)
        }

        // 5. Four Tall Commercial Stainless Refrigerators along East Kitchen Wall (lx = +20.25)
        for (rz in floatArrayOf(-9.40f, -7.85f, -6.30f)) {
            mb.addBox(wx(20.25f, rz), floorY, wz(20.25f, rz), 1.15f, 2.24f, 1.38f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 2f, LodTier.DETAIL)
            mb.addBox(wx(19.64f, rz), floorY + 2.02f, wz(19.64f, rz), 0.04f, 0.10f, 0.24f, MaterialType.EMISSIVE_LIGHT, 0.22f, 0.86f, 0.96f, yawDeg, 1f, LodTier.DETAIL)
            ArchitecturalModules.addRotatedCollider(colliders, wx(20.25f, rz), floorY, wz(20.25f, rz), 1.20f, 2.25f, 1.42f, yawDeg, blocksCamera = false)
        }
        for (czOff in floatArrayOf(-9.3f, -7.4f)) {
            addStorageCabinet(mb, colliders, wx(-20.25f, czOff), wz(-20.25f, czOff), floorY, yawDeg + 90f, color = Palette.STEEL_GALV)
        }

        // =========================================================================
        // B. LONG STAINLESS SERVING COUNTER (lz = -5.45, lx = -17.5 .. +15.5; wide right passage open!)
        // =========================================================================
        val serveCenterX = -1.0f
        val serveW = 33.0f
        val serveZ = -5.45f
        mb.addBox(wx(serveCenterX, serveZ), floorY, wz(serveCenterX, serveZ), serveW, 0.94f, 1.05f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 3f, LodTier.DETAIL)
        mb.addBox(wx(serveCenterX, serveZ + 0.28f), floorY + 1.38f, wz(serveCenterX, serveZ + 0.28f), serveW - 1.4f, 0.06f, 0.52f, MaterialType.GLASS, 0.78f, 0.88f, 0.92f, yawDeg, 2f, LodTier.DETAIL)
        for (postX in floatArrayOf(-16.0f, -9.6f, -3.2f, 3.2f, 9.6f, 14.5f)) {
            mb.addCylinderY(wx(postX, serveZ + 0.42f), floorY + 0.94f, wz(postX, serveZ + 0.42f), 0.025f, 0.025f, 0.46f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
        }
        val foodColors = arrayOf(
            floatArrayOf(0.88f, 0.84f, 0.68f),
            floatArrayOf(0.74f, 0.34f, 0.16f),
            floatArrayOf(0.56f, 0.34f, 0.18f),
            floatArrayOf(0.26f, 0.64f, 0.26f),
            floatArrayOf(0.86f, 0.64f, 0.20f),
            floatArrayOf(0.78f, 0.54f, 0.32f),
            floatArrayOf(0.82f, 0.46f, 0.22f),
            floatArrayOf(0.32f, 0.58f, 0.34f)
        )
        for (i in foodColors.indices) {
            val fx = -13.0f + i * 3.2f
            val fc = foodColors[i]
            mb.addBox(wx(fx, serveZ), floorY + 0.94f, wz(fx, serveZ), 1.65f, 0.08f, 0.66f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(fx, serveZ), floorY + 1.00f, wz(fx, serveZ), 1.50f, 0.04f, 0.54f, MaterialType.MARKING_PAINT, fc[0], fc[1], fc[2], yawDeg, 1f, LodTier.DETAIL)
        }
        // Dual chilled drink dispensers at both ends of serving line
        for (dxDisp in floatArrayOf(-15.8f, 13.8f)) {
            mb.addBox(wx(dxDisp, serveZ - 0.10f), floorY + 0.94f, wz(dxDisp, serveZ - 0.10f), 0.72f, 0.56f, 0.52f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(dxDisp, serveZ + 0.17f), floorY + 1.24f, wz(dxDisp, serveZ + 0.17f), 0.54f, 0.16f, 0.04f, MaterialType.EMISSIVE_LIGHT, 0.26f, 0.78f, 0.94f, yawDeg, 1f, LodTier.DETAIL)
        }
        ArchitecturalModules.addRotatedCollider(colliders, wx(serveCenterX, serveZ), floorY, wz(serveCenterX, serveZ), serveW + 0.1f, 1.2f, 1.12f, yawDeg, blocksCamera = false)

        // =========================================================================
        // C. GRAND ORGANIZED MILITARY DINING HALL (30 Tables / 120 Individual Seats + 4m Central Aisle)
        //    Capacity >= 105 simultaneous military squad personnel with zero overlapping colliders!
        // =========================================================================
        for (tx in CANTEEN_TABLE_LOCAL_XS) {
            for (tz in CANTEEN_TABLE_LOCAL_ZS) {
                if (kotlin.math.abs(tx) > innerW * 0.47f || kotlin.math.abs(tz) > innerD * 0.45f) continue
                // Steel table legs + wooden tabletop + condiment caddy + serving trays
                mb.addBox(wx(tx - 0.98f, tz), floorY, wz(tx - 0.98f, tz), 0.10f, 0.74f, 0.74f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
                mb.addBox(wx(tx + 0.98f, tz), floorY, wz(tx + 0.98f, tz), 0.10f, 0.74f, 0.74f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
                mb.addBox(wx(tx, tz), floorY + 0.72f, wz(tx, tz), 2.36f, 0.08f, 0.92f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], yawDeg, 2f, LodTier.DETAIL)
                mb.addBox(wx(tx, tz), floorY + 0.80f, wz(tx, tz), 0.22f, 0.14f, 0.16f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
                for (seatXOff in floatArrayOf(-0.64f, 0.64f)) {
                    for (sideSign in floatArrayOf(-1f, 1f)) {
                        val chX = tx + seatXOff
                        val chZ = tz + sideSign * 0.84f
                        mb.addBox(wx(chX, chZ), floorY, wz(chX, chZ), 0.44f, 0.45f, 0.44f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
                        mb.addBox(wx(chX, chZ + sideSign * 0.20f), floorY + 0.45f, wz(chX, chZ + sideSign * 0.20f), 0.44f, 0.44f, 0.07f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], yawDeg, 1f, LodTier.DETAIL)
                    }
                }
                ArchitecturalModules.addRotatedCollider(colliders, wx(tx, tz), floorY, wz(tx, tz), 2.32f, 0.85f, 0.90f, yawDeg, blocksCamera = false)
            }
        }

        // Interior Structural Support Columns aligned strictly along outer wall bays (zero obstruction of 30 tables, 120 seats, or 4m central aisle!)
        for (colX in floatArrayOf(-20.90f, 20.90f)) {
            for (colZ in floatArrayOf(-4.2f, 0.3f, 4.1f, 8.6f)) {
                mb.addBox(wx(colX, colZ), floorY, wz(colX, colZ), 0.34f, 4.35f, 0.34f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1.5f, LodTier.DETAIL)
            }
        }
        for (colX in floatArrayOf(-12.7f, -5.1f, 5.1f, 12.7f)) {
            mb.addBox(wx(colX, 9.85f), floorY, wz(colX, 9.85f), 0.34f, 4.35f, 0.34f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1.5f, LodTier.DETAIL)
        }
        // Exposed structural steel ceiling roof trusses spanning East-West & North-South across the dining hall
        for (trussX in floatArrayOf(-12.7f, -5.1f, 5.1f, 12.7f)) {
            mb.addBox(wx(trussX, 1.2f), floorY + 4.16f, wz(trussX, 1.2f), 0.24f, 0.30f, 18.4f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
        }
        for (trussZ in floatArrayOf(-3.8f, 0.3f, 4.1f, 8.2f)) {
            mb.addBox(wx(0f, trussZ), floorY + 4.02f, wz(0f, trussZ), innerW - 0.6f, 0.22f, 0.22f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], yawDeg, 3f, LodTier.DETAIL)
        }
        // Framed Military Mess-Hall Menu & Unit Insignia Boards along West & East Dining Walls
        for (sideSign in floatArrayOf(-1f, 1f)) {
            mb.addBox(wx(sideSign * 21.02f, 2.2f), floorY + 1.85f, wz(sideSign * 21.02f, 2.2f), 0.08f, 1.25f, 3.6f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], yawDeg, 1.5f, LodTier.DETAIL)
            mb.addBox(wx(sideSign * 20.96f, 2.2f), floorY + 2.00f, wz(sideSign * 20.96f, 2.2f), 0.04f, 0.92f, 3.2f, MaterialType.CONCRETE, 0.90f, 0.89f, 0.84f, yawDeg, 1f, LodTier.DETAIL)
        }

        // Overhead warm dining hall ceiling light fixtures illuminating all 30 tables & central aisle
        for (lx in floatArrayOf(-14.6f, -7.0f, 0.0f, 7.0f, 14.6f)) {
            for (lz in floatArrayOf(-1.6f, 2.2f, 6.0f)) {
                mb.addBox(wx(lx, lz), floorY + 3.88f, wz(lx, lz), 3.0f, 0.08f, 0.40f, MaterialType.EMISSIVE_LIGHT, 0.98f, 0.94f, 0.85f, yawDeg, 1f, LodTier.DETAIL)
            }
        }
    }

    private fun buildWorkshopInterior(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        stations: MutableList<InteractiveStation>?,
        buildingId: String,
        wx: (Float, Float) -> Float,
        wz: (Float, Float) -> Float,
        floorY: Float,
        innerW: Float,
        innerD: Float,
        yawDeg: Float
    ) {
        // Heavy Steel Industrial Workbenches & Tool Cabinets
        for (bx in floatArrayOf(-7.5f, 0f, 7.5f)) {
            if (kotlin.math.abs(bx) > innerW * 0.42f) continue
            mb.addBox(wx(bx, -innerD * 0.36f), floorY, wz(bx, -innerD * 0.36f), 4.2f, 0.94f, 1.25f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
            mb.addBox(wx(bx, -innerD * 0.36f), floorY + 0.94f, wz(bx, -innerD * 0.36f), 4.3f, 0.10f, 1.32f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], yawDeg, 2f, LodTier.DETAIL)
            ArchitecturalModules.addRotatedCollider(colliders, wx(bx, -innerD * 0.36f), floorY, wz(bx, -innerD * 0.36f), 4.4f, 1.1f, 1.4f, yawDeg, blocksCamera = false)
        }
        // Central Diagnostic Console Monitor on center workbench
        mb.addBox(wx(0f, -innerD * 0.36f), floorY + 1.04f, wz(0f, -innerD * 0.36f), 0.95f, 0.58f, 0.14f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(wx(0f, -innerD * 0.34f), floorY + 1.12f, wz(0f, -innerD * 0.34f), 0.82f, 0.44f, 0.06f, MaterialType.EMISSIVE_LIGHT, 0.25f, 0.85f, 0.52f, yawDeg, 1f, LodTier.DETAIL)
        stations?.add(
            InteractiveStation(
                id = "maint_workshop_diag",
                label = "DIAGNOSTIC BENCH · WORKSHOP",
                stationType = StationType.VEHICLE_MAINTENANCE,
                interactX = wx(0f, -innerD * 0.18f),
                interactY = floorY,
                interactZ = wz(0f, -innerD * 0.18f),
                seatX = wx(0f, -innerD * 0.18f),
                seatY = floorY,
                seatZ = wz(0f, -innerD * 0.18f),
                seatYawDeg = (yawDeg + 180f) % 360f,
                buildingId = buildingId
            )
        )
        // Parts Supply Crates & Diagnostic Console
        for (i in 0..2) {
            val sx = -7.2f + i * 2.1f
            mb.addBox(wx(sx, 1.8f), floorY, wz(sx, 1.8f), 1.3f, 1.15f, 1.3f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], yawDeg, 1.5f, LodTier.DETAIL)
            ArchitecturalModules.addRotatedCollider(colliders, wx(sx, 1.8f), floorY, wz(sx, 1.8f), 1.4f, 1.2f, 1.4f, yawDeg, blocksCamera = false)
        }
        addStorageCabinet(mb, colliders, wx(7.2f, 1.6f), wz(7.2f, 1.6f), floorY, yawDeg, color = Palette.HAZARD_RED)
        addStorageCabinet(mb, colliders, wx(8.8f, 1.6f), wz(8.8f, 1.6f), floorY, yawDeg, color = Palette.HAZARD_RED)
    }

    /**
     * Fictional Radar Operations Control Room built cleanly inside the existing Air Defense Ops building.
     */
    private fun buildRadarControlRoomInterior(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        stations: MutableList<InteractiveStation>?,
        buildingId: String,
        wx: (Float, Float) -> Float,
        wz: (Float, Float) -> Float,
        floorY: Float,
        innerW: Float,
        innerD: Float,
        yawDeg: Float
    ) {
        // 1. Massive Rear Panoramic Wall Radar Display Array (dark matte bezels hosting live dynamic 3D screens)
        val wallZ = -innerD * 0.45f
        mb.addBox(wx(0f, wallZ), floorY + 0.85f, wz(0f, wallZ), 11.4f, 2.05f, 0.20f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.BASE)
        // Dark matte backing panels behind the 3 dynamic wall displays
        mb.addBox(wx(0f, wallZ + 0.11f), floorY + 1.02f, wz(0f, wallZ + 0.11f), 4.8f, 1.68f, 0.04f, MaterialType.METAL_PAINTED, 0.05f, 0.08f, 0.09f, yawDeg, 1.5f, LodTier.BASE)
        mb.addBox(wx(-3.8f, wallZ + 0.11f), floorY + 1.08f, wz(-3.8f, wallZ + 0.11f), 2.3f, 1.50f, 0.04f, MaterialType.METAL_PAINTED, 0.05f, 0.08f, 0.09f, yawDeg, 1.5f, LodTier.DETAIL)
        mb.addBox(wx(3.8f, wallZ + 0.11f), floorY + 1.08f, wz(3.8f, wallZ + 0.11f), 2.3f, 1.50f, 0.04f, MaterialType.METAL_PAINTED, 0.05f, 0.08f, 0.09f, yawDeg, 1.5f, LodTier.DETAIL)
        // Register live dynamic 3D screens on exact existing rear wall monitors
        controlRoomMonitors.add(ControlRoomMonitorMount(ControlRoomScreenKind.BASE_ACTIVITY, wx(0f, wallZ + 0.14f), floorY + 1.02f, wz(0f, wallZ + 0.14f), 4.72f, 1.64f, yawDeg, buildingId))
        controlRoomMonitors.add(ControlRoomMonitorMount(ControlRoomScreenKind.EQUIPMENT, wx(-3.8f, wallZ + 0.14f), floorY + 1.08f, wz(-3.8f, wallZ + 0.14f), 2.24f, 1.46f, yawDeg, buildingId))
        controlRoomMonitors.add(ControlRoomMonitorMount(ControlRoomScreenKind.COMMUNICATIONS, wx(3.8f, wallZ + 0.14f), floorY + 1.08f, wz(3.8f, wallZ + 0.14f), 2.24f, 1.46f, yawDeg, buildingId))

        // 2. Floor Cable Conduits running from operator consoles to server racks
        mb.addBox(wx(-2.2f, -0.8f), floorY, wz(-2.2f, -0.8f), 0.34f, 0.05f, innerD * 0.55f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
        mb.addBox(wx(2.2f, -0.8f), floorY, wz(2.2f, -0.8f), 0.34f, 0.05f, innerD * 0.55f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)

        // 3. Four Operator Console Desks (2 front row facing rear wall display, 2 side wing stations)
        val frontRowZ = -1.6f
        val deskXs = floatArrayOf(-4.2f, -1.4f, 1.4f, 4.2f)
        val radarDeskScreens = arrayOf(
            ControlRoomScreenKind.OVERVIEW to ControlRoomScreenKind.EQUIPMENT,
            ControlRoomScreenKind.PERSONNEL to ControlRoomScreenKind.BASE_ACTIVITY,
            ControlRoomScreenKind.BASE_ACTIVITY to ControlRoomScreenKind.COMMUNICATIONS,
            ControlRoomScreenKind.MAINTENANCE to ControlRoomScreenKind.EQUIPMENT
        )
        for ((idx, dx) in deskXs.withIndex()) {
            val (leftScr, rightScr) = radarDeskScreens[idx % radarDeskScreens.size]
            addControlConsoleDesk(
                mb = mb, colliders = colliders,
                x = wx(dx, frontRowZ), z = wz(dx, frontRowZ),
                floorY = floorY, w = 2.35f, d = 1.05f,
                yawDeg = (yawDeg + 180f) % 360f,
                leftScreenKind = leftScr,
                rightScreenKind = rightScr,
                roomId = buildingId
            )
            // Register Station #3 (dx = +1.4f) as the Player's Interactive Radar Operator Station!
            if (idx == 2) {
                stations?.add(
                    InteractiveStation(
                        id = "radar_station_main",
                        label = "RADAR CONSOLE · AIR DEF OPS",
                        stationType = StationType.RADAR_CONSOLE,
                        interactX = wx(dx, frontRowZ + 1.05f),
                        interactY = floorY,
                        interactZ = wz(dx, frontRowZ + 1.05f),
                        seatX = wx(dx, frontRowZ + 0.92f),
                        seatY = floorY,
                        seatZ = wz(dx, frontRowZ + 0.92f),
                        seatYawDeg = (yawDeg + 180f) % 360f,
                        buildingId = buildingId
                    )
                )
            }
        }

        // 4. Communications & Signal Server Racks along Left and Right side walls
        for (sz in floatArrayOf(-2.4f, 0.2f, 2.4f)) {
            addCommsServerRack(mb, colliders, wx(-innerW * 0.43f, sz), wz(-innerW * 0.43f, sz), floorY, yawDeg + 90f, accentCyan = true)
            addCommsServerRack(mb, colliders, wx(innerW * 0.43f, sz), wz(innerW * 0.43f, sz), floorY, yawDeg - 90f, accentCyan = true)
        }
    }

    /**
     * Fictional Ballistic Missile Control Room built cleanly inside the existing Area H Telemetry building.
     */
    private fun buildMissileControlRoomInterior(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        stations: MutableList<InteractiveStation>?,
        buildingId: String,
        wx: (Float, Float) -> Float,
        wz: (Float, Float) -> Float,
        floorY: Float,
        innerW: Float,
        innerD: Float,
        yawDeg: Float
    ) {
        // 1. Upgraded Panoramic Rear Wall Display System + Architectural Frame (exact positions preserved!)
        val wallZ = -innerD * 0.45f
        // Main heavy matte-steel wall backing frame & beveled display surround
        mb.addBox(wx(0f, wallZ), floorY + 0.72f, wz(0f, wallZ), 12.2f, 2.38f, 0.24f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.BASE)
        // Architectural lower console dado / cable baseboard beneath wall displays
        mb.addBox(wx(0f, wallZ + 0.12f), floorY, wz(0f, wallZ + 0.12f), 12.4f, 0.72f, 0.34f, MaterialType.METAL_PAINTED, Palette.HANGAR_STEEL[0], Palette.HANGAR_STEEL[1], Palette.HANGAR_STEEL[2], yawDeg, 2f, LodTier.DETAIL)

        // Dark matte recessed monitor backings (ZERO static colored blocks — real readable 3D screens mounted flush in front!)
        // Screen 1 (Center Panoramic): CONTROL ROOM OVERVIEW
        mb.addBox(wx(0f, wallZ + 0.13f), floorY + 0.94f, wz(0f, wallZ + 0.13f), 4.94f, 1.88f, 0.04f, MaterialType.METAL_PAINTED, 0.05f, 0.07f, 0.08f, yawDeg, 1.5f, LodTier.BASE)
        controlRoomMonitors.add(
            ControlRoomMonitorMount(
                screenKind = ControlRoomScreenKind.OVERVIEW,
                cx = wx(0f, wallZ + 0.155f), bottomY = floorY + 0.96f, cz = wz(0f, wallZ + 0.155f),
                width = 4.86f, height = 1.84f, yawDeg = yawDeg, roomId = buildingId
            )
        )
        // Subtle header accent trim bar above center screen
        mb.addBox(wx(0f, wallZ + 0.15f), floorY + 2.86f, wz(0f, wallZ + 0.15f), 4.9f, 0.08f, 0.05f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1f, LodTier.DETAIL)

        // Screen 2 (Rear Left Display): PERSONNEL RECORDS
        mb.addBox(wx(-4.15f, wallZ + 0.13f), floorY + 1.00f, wz(-4.15f, wallZ + 0.13f), 2.79f, 1.66f, 0.04f, MaterialType.METAL_PAINTED, 0.05f, 0.07f, 0.08f, yawDeg, 1.5f, LodTier.DETAIL)
        controlRoomMonitors.add(
            ControlRoomMonitorMount(
                screenKind = ControlRoomScreenKind.PERSONNEL,
                cx = wx(-4.15f, wallZ + 0.155f), bottomY = floorY + 1.02f, cz = wz(-4.15f, wallZ + 0.155f),
                width = 2.72f, height = 1.62f, yawDeg = yawDeg, roomId = buildingId
            )
        )

        // Screen 3 (Rear Right Display): EQUIPMENT STATUS
        mb.addBox(wx(4.15f, wallZ + 0.13f), floorY + 1.00f, wz(4.15f, wallZ + 0.13f), 2.79f, 1.66f, 0.04f, MaterialType.METAL_PAINTED, 0.05f, 0.07f, 0.08f, yawDeg, 1.5f, LodTier.DETAIL)
        controlRoomMonitors.add(
            ControlRoomMonitorMount(
                screenKind = ControlRoomScreenKind.EQUIPMENT,
                cx = wx(4.15f, wallZ + 0.155f), bottomY = floorY + 1.02f, cz = wz(4.15f, wallZ + 0.155f),
                width = 2.72f, height = 1.62f, yawDeg = yawDeg, roomId = buildingId
            )
        )

        // Equipment Label Plaques & Multi-Color Status Indicator LED Banks along Display Frame
        for (px in floatArrayOf(-4.15f, 0f, 4.15f)) {
            mb.addBox(wx(px, wallZ + 0.20f), floorY + 0.78f, wz(px, wallZ + 0.20f), 1.45f, 0.10f, 0.05f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1f, LodTier.DETAIL)
        }
        val ledColors = arrayOf(
            floatArrayOf(0.18f, 0.92f, 0.42f), // Green ready
            floatArrayOf(0.98f, 0.76f, 0.18f), // Amber active
            floatArrayOf(0.20f, 0.85f, 0.95f), // Cyan link
            floatArrayOf(0.95f, 0.24f, 0.18f)  // Red alert
        )
        for (side in floatArrayOf(-5.78f, 5.78f)) {
            for ((idx, col) in ledColors.withIndex()) {
                mb.addBox(
                    wx(side, wallZ + 0.16f), floorY + 1.25f + idx * 0.34f, wz(side, wallZ + 0.16f),
                    0.18f, 0.14f, 0.08f, MaterialType.EMISSIVE_LIGHT,
                    col[0], col[1], col[2], yawDeg, 1f, LodTier.DETAIL
                )
            }
        }
        // Overhead visual warning light beacons flanking the main display
        for (bx in floatArrayOf(-5.55f, 5.55f)) {
            mb.addBox(wx(bx, wallZ + 0.18f), floorY + 2.86f, wz(bx, wallZ + 0.18f), 0.38f, 0.24f, 0.22f, MaterialType.EMISSIVE_LIGHT, Palette.BEACON_RED[0], Palette.BEACON_RED[1], Palette.BEACON_RED[2], yawDeg, 1f, LodTier.DETAIL)
        }

        // 1B. Architectural Acoustic Wall Panels & 4 Secondary Side-Wall Information Monitors
        // (Screens 4, 5, 6: Maintenance Reports, Base Activity, Communications!)
        val sideWallX = innerW * 0.475f
        for (side in floatArrayOf(-1f, 1f)) {
            val sx = side * sideWallX
            val sideYaw = if (side < 0f) yawDeg + 90f else yawDeg - 90f
            // Vertical architectural steel pilasters framing the command room walls
            for (pz in floatArrayOf(-4.2f, -1.2f, 1.8f, 4.1f)) {
                mb.addBox(wx(sx, pz), floorY, wz(sx, pz), 0.24f, 3.22f, 0.22f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], sideYaw, 1.5f, LodTier.DETAIL)
            }
            // Recessed matte acoustic paneling between pilasters
            for (az in floatArrayOf(-2.7f, 0.3f, 2.95f)) {
                mb.addBox(wx(sx - side * 0.02f, az), floorY + 0.25f, wz(sx - side * 0.02f, az), 2.55f, 2.65f, 0.08f, MaterialType.METAL_CORRUGATED, 0.22f, 0.25f, 0.27f, sideYaw, 2f, LodTier.DETAIL)
            }
            // Two Secondary Wall-Mounted Information Displays per Side Wall (4 total, exact positions preserved!)
            for ((mIdx, mz) in floatArrayOf(-3.25f, 2.85f).withIndex()) {
                val screenX = sx - side * 0.12f
                mb.addBox(wx(screenX, mz), floorY + 1.38f, wz(screenX, mz), 1.92f, 1.12f, 0.12f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], sideYaw, 1.5f, LodTier.DETAIL)
                mb.addBox(wx(screenX - side * 0.06f, mz), floorY + 1.48f, wz(screenX - side * 0.06f, mz), 1.74f, 0.94f, 0.03f, MaterialType.METAL_PAINTED, 0.05f, 0.07f, 0.08f, sideYaw, 1f, LodTier.DETAIL)
                val sideKind = when {
                    side < 0f && mIdx == 0 -> ControlRoomScreenKind.MAINTENANCE
                    side > 0f && mIdx == 0 -> ControlRoomScreenKind.BASE_ACTIVITY
                    else -> ControlRoomScreenKind.COMMUNICATIONS
                }
                controlRoomMonitors.add(
                    ControlRoomMonitorMount(
                        screenKind = sideKind,
                        cx = wx(screenX - side * 0.082f, mz), bottomY = floorY + 1.49f, cz = wz(screenX - side * 0.082f, mz),
                        width = 1.72f, height = 0.92f, yawDeg = sideYaw, roomId = buildingId
                    )
                )
                // Equipment plaque + green ready LED below side monitor
                mb.addBox(wx(screenX - side * 0.05f, mz), floorY + 1.24f, wz(screenX - side * 0.05f, mz), 0.72f, 0.08f, 0.05f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], sideYaw, 1f, LodTier.DETAIL)
                mb.addBox(wx(screenX - side * 0.07f, mz + 0.72f), floorY + 1.24f, wz(screenX - side * 0.07f, mz + 0.72f), 0.10f, 0.08f, 0.05f, MaterialType.EMISSIVE_LIGHT, 0.20f, 0.94f, 0.48f, sideYaw, 1f, LodTier.DETAIL)
            }
        }

        // 2. Front Row: 3 Operator Telemetry Consoles facing rear wall display (+ PC towers & desk radios)
        val opRowZ = -1.9f
        val frontDeskPairs = arrayOf(
            ControlRoomScreenKind.PERSONNEL to ControlRoomScreenKind.MAINTENANCE,
            ControlRoomScreenKind.OVERVIEW to ControlRoomScreenKind.BASE_ACTIVITY,
            ControlRoomScreenKind.EQUIPMENT to ControlRoomScreenKind.COMMUNICATIONS
        )
        for ((idx, ox) in floatArrayOf(-3.6f, 0f, 3.6f).withIndex()) {
            val (lKind, rKind) = frontDeskPairs[idx]
            addControlConsoleDesk(
                mb = mb, colliders = colliders,
                x = wx(ox, opRowZ), z = wz(ox, opRowZ),
                floorY = floorY, w = 2.6f, d = 1.05f,
                yawDeg = (yawDeg + 180f) % 360f,
                leftScreenKind = lKind,
                rightScreenKind = rKind,
                roomId = buildingId
            )
            // Under-desk PC tower workstation + desk comms transceiver unit
            mb.addBox(wx(ox + 0.98f, opRowZ + 0.18f), floorY, wz(ox + 0.98f, opRowZ + 0.18f), 0.28f, 0.56f, 0.52f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(ox + 0.98f, opRowZ + 0.44f), floorY + 0.44f, wz(ox + 0.98f, opRowZ + 0.44f), 0.12f, 0.05f, 0.04f, MaterialType.EMISSIVE_LIGHT, 0.22f, 0.92f, 0.52f, yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(ox - 0.96f, opRowZ + 0.16f), floorY + 0.78f, wz(ox - 0.96f, opRowZ + 0.16f), 0.26f, 0.12f, 0.22f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
        }

        // 2B. Upgraded Side-Wing Specialist Consoles (Left & Right flanking Command Platform)
        for (side in floatArrayOf(-1f, 1f)) {
            val wingX = side * 4.75f
            val wingZ = 1.35f
            addControlConsoleDesk(
                mb = mb, colliders = colliders,
                x = wx(wingX, wingZ), z = wz(wingX, wingZ),
                floorY = floorY, w = 2.25f, d = 1.00f,
                yawDeg = (yawDeg + 180f) % 360f,
                leftScreenKind = if (side < 0f) ControlRoomScreenKind.MAINTENANCE else ControlRoomScreenKind.BASE_ACTIVITY,
                rightScreenKind = if (side < 0f) ControlRoomScreenKind.PERSONNEL else ControlRoomScreenKind.COMMUNICATIONS,
                roomId = buildingId
            )
            // Under-desk PC tower + glowing status bar
            mb.addBox(wx(wingX + side * 0.82f, wingZ + 0.18f), floorY, wz(wingX + side * 0.82f, wingZ + 0.18f), 0.26f, 0.54f, 0.48f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
        }

        // 3. Elevated Command Launch Simulation Console Desk (Player Interactive Station — exact position preserved!)
        val cmdZ = 1.15f
        // Subtle 0.06m raised command platform with illuminated amber perimeter safety trim
        mb.addBox(wx(0f, cmdZ + 0.4f), floorY, wz(0f, cmdZ + 0.4f), 4.0f, 0.06f, 2.4f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
        mb.addBox(wx(0f, cmdZ - 0.78f), floorY + 0.04f, wz(0f, cmdZ - 0.78f), 4.04f, 0.03f, 0.06f, MaterialType.EMISSIVE_LIGHT, 0.94f, 0.62f, 0.18f, yawDeg, 1f, LodTier.DETAIL)
        addControlConsoleDesk(
            mb = mb, colliders = colliders,
            x = wx(0f, cmdZ), z = wz(0f, cmdZ),
            floorY = floorY + 0.06f, w = 3.0f, d = 1.10f,
            yawDeg = (yawDeg + 180f) % 360f,
            leftScreenKind = ControlRoomScreenKind.OVERVIEW,
            rightScreenKind = ControlRoomScreenKind.COMMUNICATIONS,
            roomId = buildingId
        )
        // Commander desk dual-channel status beacon & tactical binder prop
        mb.addBox(wx(-1.18f, cmdZ + 0.18f), floorY + 0.84f, wz(-1.18f, cmdZ + 0.18f), 0.32f, 0.16f, 0.26f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(wx(-1.18f, cmdZ + 0.18f), floorY + 1.00f, wz(-1.18f, cmdZ + 0.18f), 0.22f, 0.06f, 0.06f, MaterialType.EMISSIVE_LIGHT, 0.20f, 0.92f, 0.56f, yawDeg, 1f, LodTier.DETAIL)

        stations?.add(
            InteractiveStation(
                id = "missile_command_console",
                label = "COMMAND CONSOLE · LAUNCH SIM",
                stationType = StationType.MISSILE_CONTROL_CONSOLE,
                interactX = wx(0f, cmdZ + 1.05f),
                interactY = floorY + 0.06f,
                interactZ = wz(0f, cmdZ + 1.05f),
                seatX = wx(0f, cmdZ + 0.96f),
                seatY = floorY + 0.06f,
                seatZ = wz(0f, cmdZ + 0.96f),
                seatYawDeg = (yawDeg + 180f) % 360f,
                buildingId = buildingId
            )
        )

        // 4. Side Telemetry & Communications Racks (preserved)
        for (sz in floatArrayOf(-1.4f, 0.2f)) {
            addCommsServerRack(mb, colliders, wx(-innerW * 0.43f, sz), wz(-innerW * 0.43f, sz), floorY, yawDeg + 90f, accentCyan = false)
            addCommsServerRack(mb, colliders, wx(innerW * 0.43f, sz), wz(innerW * 0.43f, sz), floorY, yawDeg - 90f, accentCyan = false)
        }

        // 5. Decorative Floor Cable Conduits & Overhead Industrial Cable Trays + Recessed Command Lighting
        // Low-profile floor cable raceways (0.025m height — walkable without collision)
        mb.addBox(wx(0f, -0.35f), floorY, wz(0f, -0.35f), 0.36f, 0.025f, 3.1f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1.5f, LodTier.DETAIL)
        mb.addBox(wx(0f, -3.2f), floorY, wz(0f, -3.2f), 9.2f, 0.025f, 0.28f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
        mb.addBox(wx(0f, 0.25f), floorY, wz(0f, 0.25f), 11.4f, 0.025f, 0.26f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)

        // Overhead suspended steel cable trays & recessed light strips
        for (trayX in floatArrayOf(-3.6f, 3.6f)) {
            mb.addBox(wx(trayX, -0.4f), floorY + 3.06f, wz(trayX, -0.4f), 0.48f, 0.12f, 8.6f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
            mb.addBox(wx(trayX, -0.4f), floorY + 3.02f, wz(trayX, -0.4f), 0.16f, 0.04f, 7.6f, MaterialType.EMISSIVE_LIGHT, 0.85f, 0.92f, 1.0f, yawDeg, 1.5f, LodTier.DETAIL)
        }
        // Center warm tactical command ceiling light bar over main command platform
        mb.addBox(wx(0f, cmdZ + 0.2f), floorY + 3.08f, wz(0f, cmdZ + 0.2f), 3.2f, 0.08f, 0.32f, MaterialType.EMISSIVE_LIGHT, 0.96f, 0.82f, 0.56f, yawDeg, 1.5f, LodTier.DETAIL)
    }

    private fun addControlConsoleDesk(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        x: Float,
        z: Float,
        floorY: Float,
        w: Float,
        d: Float,
        yawDeg: Float,
        leftScreenKind: ControlRoomScreenKind,
        rightScreenKind: ControlRoomScreenKind,
        roomId: String
    ) {
        val rad = yawDeg * (PI / 180.0)
        val sinA = sin(rad).toFloat()
        val cosA = cos(rad).toFloat()
        val rightX = cosA
        val rightZ = -sinA
        val facingYaw = (yawDeg + 180f) % 360f

        // Console steel desk pedestal & angled control deck
        mb.addBox(x, floorY, z, w, 0.82f, d, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
        // Dark keyboard / control switch deck
        mb.addBox(x - sinA * 0.14f, floorY + 0.82f, z - cosA * 0.14f, w * 0.78f, 0.06f, 0.42f, MaterialType.METAL_PAINTED, 0.16f, 0.18f, 0.20f, yawDeg, 1.5f, LodTier.DETAIL)
        // Dual tactical computer monitors along front edge (+local Z) hosting live readable 3D displays!
        val monitorSpecs = listOf(-w * 0.22f to rightScreenKind, w * 0.22f to leftScreenKind)
        for ((mOff, kind) in monitorSpecs) {
            val mx = x + rightX * mOff + sinA * 0.24f
            val mz = z + rightZ * mOff + cosA * 0.24f
            mb.addBox(mx, floorY + 0.82f, mz, 0.76f, 0.50f, 0.10f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(mx - sinA * 0.05f, floorY + 0.88f, mz - cosA * 0.05f, 0.68f, 0.40f, 0.02f, MaterialType.METAL_PAINTED, 0.05f, 0.07f, 0.08f, yawDeg, 1f, LodTier.DETAIL)
            controlRoomMonitors.add(
                ControlRoomMonitorMount(
                    screenKind = kind,
                    cx = mx - sinA * 0.064f,
                    bottomY = floorY + 0.89f,
                    cz = mz - cosA * 0.064f,
                    width = 0.66f,
                    height = 0.38f,
                    yawDeg = facingYaw,
                    roomId = roomId
                )
            )
        }
        // Operator swivel chair behind desk (-local Z)
        val chX = x - sinA * (d * 0.5f + 0.48f)
        val chZ = z - cosA * (d * 0.5f + 0.48f)
        mb.addBox(chX, floorY, chZ, 0.56f, 0.46f, 0.56f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(chX - sinA * 0.24f, floorY + 0.46f, chZ - cosA * 0.24f, 0.54f, 0.60f, 0.12f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], yawDeg, 1f, LodTier.DETAIL)

        ArchitecturalModules.addRotatedCollider(colliders, x, floorY, z, w + 0.1f, 1.2f, d + 0.15f, yawDeg, blocksCamera = false)
    }

    private fun addCommsServerRack(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        x: Float,
        z: Float,
        floorY: Float,
        yawDeg: Float,
        accentCyan: Boolean
    ) {
        val rad = yawDeg * (PI / 180.0)
        val sinA = sin(rad).toFloat()
        val cosA = cos(rad).toFloat()
        mb.addBox(x, floorY, z, 1.35f, 2.25f, 0.72f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
        // Glowing server LED status bars on front face
        val r = if (accentCyan) 0.20f else 0.95f
        val g = if (accentCyan) 0.82f else 0.52f
        val b = if (accentCyan) 0.88f else 0.18f
        for (ly in floatArrayOf(0.85f, 1.35f, 1.85f)) {
            mb.addBox(x + sinA * 0.37f, floorY + ly, z + cosA * 0.37f, 1.05f, 0.08f, 0.04f, MaterialType.EMISSIVE_LIGHT, r, g, b, yawDeg, 1f, LodTier.DETAIL)
        }
        ArchitecturalModules.addRotatedCollider(colliders, x, floorY, z, 1.45f, 2.3f, 0.82f, yawDeg, blocksCamera = false)
    }

    private fun buildTrainingHallInterior(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        wx: (Float, Float) -> Float,
        wz: (Float, Float) -> Float,
        floorY: Float,
        innerW: Float,
        innerD: Float,
        yawDeg: Float
    ) {
        // Instructor Briefing Podium & Tactical Wall Screen at rear wall
        mb.addBox(wx(0f, -innerD * 0.34f), floorY, wz(0f, -innerD * 0.34f), 1.2f, 1.15f, 0.85f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], yawDeg, 1.5f, LodTier.DETAIL)
        mb.addBox(wx(0f, -innerD * 0.45f), floorY + 1.05f, wz(0f, -innerD * 0.45f), 4.6f, 1.55f, 0.12f, MaterialType.METAL_PAINTED, 0.16f, 0.24f, 0.20f, yawDeg, 2f, LodTier.DETAIL)

        // Two rows of Trainee Briefing Desks & Chairs
        for (dx in floatArrayOf(-4.2f, 4.2f)) {
            for (dz in floatArrayOf(-0.6f, 2.0f)) {
                if (kotlin.math.abs(dx) < innerW * 0.40f && kotlin.math.abs(dz) < innerD * 0.38f) {
                    addDeskAndChair(mb, colliders, wx(dx, dz), wz(dx, dz), floorY, 2.8f, 0.9f, yawDeg + 180f, hasMonitor = false)
                }
            }
        }
    }

    private fun addDeskAndChair(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        x: Float,
        z: Float,
        floorY: Float,
        w: Float,
        d: Float,
        yawDeg: Float,
        hasMonitor: Boolean
    ) {
        val rad = yawDeg * (PI / 180.0)
        val sinA = sin(rad).toFloat()
        val cosA = cos(rad).toFloat()
        // Desk body & tabletop
        mb.addBox(x, floorY, z, w, 0.78f, d, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], yawDeg, 2f, LodTier.DETAIL)
        if (hasMonitor) {
            mb.addBox(x, floorY + 0.78f, z, 0.72f, 0.46f, 0.10f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(x + sinA * 0.06f, floorY + 0.84f, z + cosA * 0.06f, 0.62f, 0.34f, 0.04f, MaterialType.EMISSIVE_LIGHT, 0.32f, 0.64f, 0.72f, yawDeg, 1f, LodTier.DETAIL)
        }
        // Office Chair positioned behind desk (-local Z)
        val chX = x - sinA * (d * 0.5f + 0.48f)
        val chZ = z - cosA * (d * 0.5f + 0.48f)
        mb.addBox(chX, floorY, chZ, 0.55f, 0.48f, 0.55f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(chX - sinA * 0.24f, floorY + 0.48f, chZ - cosA * 0.24f, 0.52f, 0.58f, 0.12f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)

        ArchitecturalModules.addRotatedCollider(colliders, x, floorY, z, w + 0.15f, 1.0f, d + 0.2f, yawDeg, blocksCamera = false)
    }

    private fun addStorageCabinet(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        x: Float,
        z: Float,
        floorY: Float,
        yawDeg: Float,
        color: FloatArray = Palette.HANGAR_STEEL
    ) {
        mb.addBox(x, floorY, z, 1.25f, 2.05f, 0.65f, MaterialType.METAL_PAINTED, color[0], color[1], color[2], yawDeg, 2f, LodTier.DETAIL)
        ArchitecturalModules.addRotatedCollider(colliders, x, floorY, z, 1.35f, 2.1f, 0.75f, yawDeg, blocksCamera = false)
    }

    /**
     * Phase 05 Upgraded Realistic Military Double-Bunk Bed:
     * - 4 corner tubular dark-steel posts with headboards, footboards, upper guard rails & side ladder
     * - Thick realistic mattresses with crisp fitted sheets, sculpted head pillows, and folded olive blankets
     * - Accurate lower (floorY + 0.66m) and upper (floorY + 1.80m) mattress top heights for sleeping NPCs.
     */
    private fun addMilitaryBunkBed(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        x: Float,
        z: Float,
        floorY: Float,
        yawDeg: Float
    ) {
        val rad = yawDeg * (PI / 180.0)
        val sinA = sin(rad).toFloat()
        val cosA = cos(rad).toFloat()
        fun pt(lx: Float, lz: Float): Pair<Float, Float> =
            (x + lx * cosA + lz * sinA) to (z - lx * sinA + lz * cosA)

        val frameCol = Palette.STEEL_DARK
        val railCol = Palette.HANGAR_STEEL
        val sheetCol = floatArrayOf(0.84f, 0.83f, 0.78f)
        val pillowCol = floatArrayOf(0.92f, 0.91f, 0.88f)
        val blanketCol = Palette.OLIVE_DRAB
        val mattressSideCol = floatArrayOf(0.74f, 0.72f, 0.66f)

        // 1. Four Sturdy Corner Tubular Steel Frame Posts (full bunk height 2.18m)
        for (px in floatArrayOf(-0.54f, 0.54f)) {
            for (pz in floatArrayOf(-1.06f, 1.06f)) {
                val (wx, wz) = pt(px, pz)
                mb.addBox(wx, floorY, wz, 0.075f, 2.18f, 0.075f, MaterialType.METAL_PAINTED, frameCol[0], frameCol[1], frameCol[2], yawDeg, 1f, LodTier.DETAIL)
            }
        }

        // 2. Headboard & Footboard Horizontal Crossbars + Upper Bunk Safety Guard Rails
        for (endZ in floatArrayOf(-1.06f, 1.06f)) {
            val (ex, ez) = pt(0f, endZ)
            for (ry in floatArrayOf(0.42f, 0.88f, 1.56f, 2.04f)) {
                mb.addBox(ex, floorY + ry, ez, 1.08f, 0.065f, 0.065f, MaterialType.METAL_PAINTED, frameCol[0], frameCol[1], frameCol[2], yawDeg, 1f, LodTier.DETAIL)
            }
        }
        // Upper bunk side safety rails (left & right)
        for (sideX in floatArrayOf(-0.54f, 0.54f)) {
            val (rx, rz) = pt(sideX, -0.18f)
            mb.addBox(rx, floorY + 1.98f, rz, 0.05f, 0.055f, 1.52f, MaterialType.METAL_PAINTED, railCol[0], railCol[1], railCol[2], yawDeg, 1f, LodTier.DETAIL)
        }

        // 3. Integrated Steel Climbing Ladder on the Front-Right Foot Side (+0.56m X, +0.62m Z)
        for (lz in floatArrayOf(0.44f, 0.86f)) {
            val (lx, lzz) = pt(0.56f, lz)
            mb.addBox(lx, floorY + 0.10f, lzz, 0.045f, 1.82f, 0.045f, MaterialType.METAL_PAINTED, railCol[0], railCol[1], railCol[2], yawDeg, 1f, LodTier.DETAIL)
        }
        for (rungY in floatArrayOf(0.46f, 0.84f, 1.22f, 1.60f)) {
            val (rx, rz) = pt(0.56f, 0.65f)
            mb.addBox(rx, floorY + rungY, rz, 0.045f, 0.04f, 0.42f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1f, LodTier.DETAIL)
        }

        // 4. Lower & Upper Bed Decks, Thick Mattresses, Crisp Fitted Sheets, Pillows & Folded Blankets
        for (deckY in floatArrayOf(0.40f, 1.54f)) {
            // Slatted steel mattress support frame
            mb.addBox(x, floorY + deckY, z, 1.08f, 0.08f, 2.12f, MaterialType.METAL_PAINTED, frameCol[0], frameCol[1], frameCol[2], yawDeg, 2f, LodTier.DETAIL)
            // Thick military foam mattress base (0.16m)
            mb.addBox(x, floorY + deckY + 0.08f, z, 0.98f, 0.16f, 2.00f, MaterialType.CMU_BLOCK, mattressSideCol[0], mattressSideCol[1], mattressSideCol[2], yawDeg, 2f, LodTier.DETAIL)
            // Fitted clean bedsheet top layer (top surface = floorY + deckY + 0.26f -> 0.66m lower / 1.80m upper)
            mb.addBox(x, floorY + deckY + 0.22f, z, 1.00f, 0.045f, 2.02f, MaterialType.CMU_BLOCK, sheetCol[0], sheetCol[1], sheetCol[2], yawDeg, 2f, LodTier.DETAIL)
            // Sculpted Head Pillow at headboard end (-0.74m local Z)
            val (px, pz) = pt(0f, -0.74f)
            mb.addBox(px, floorY + deckY + 0.26f, pz, 0.72f, 0.11f, 0.38f, MaterialType.CMU_BLOCK, pillowCol[0], pillowCol[1], pillowCol[2], yawDeg, 1.5f, LodTier.DETAIL)
            // Neatly Folded Olive-Drab Blanket draped over foot end (+0.52m local Z)
            val (fx, fz) = pt(0f, 0.52f)
            mb.addBox(fx, floorY + deckY + 0.25f, fz, 1.02f, 0.06f, 0.86f, MaterialType.CMU_BLOCK, blanketCol[0], blanketCol[1], blanketCol[2], yawDeg, 2f, LodTier.DETAIL)
        }

        ArchitecturalModules.addRotatedCollider(colliders, x, floorY, z, 1.24f, 2.15f, 2.24f, yawDeg, blocksCamera = false)
    }

    /**
     * Dedicated Squad Commander Single Military Bed (matches exact lower bunk mattress height = floorY + 0.66m).
     */
    private fun addMilitarySingleBed(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        x: Float,
        z: Float,
        floorY: Float,
        yawDeg: Float
    ) {
        val rad = yawDeg * (PI / 180.0)
        val sinA = sin(rad).toFloat()
        val cosA = cos(rad).toFloat()
        fun pt(lx: Float, lz: Float): Pair<Float, Float> =
            (x + lx * cosA + lz * sinA) to (z - lx * sinA + lz * cosA)

        val frameCol = Palette.STEEL_DARK
        val sheetCol = floatArrayOf(0.88f, 0.87f, 0.82f)
        val pillowCol = floatArrayOf(0.94f, 0.93f, 0.90f)
        val blanketCol = Palette.OLIVE_DARK

        for (px in floatArrayOf(-0.56f, 0.56f)) {
            for (pz in floatArrayOf(-1.06f, 1.06f)) {
                val (wx, wz) = pt(px, pz)
                mb.addBox(wx, floorY, wz, 0.075f, 0.96f, 0.075f, MaterialType.METAL_PAINTED, frameCol[0], frameCol[1], frameCol[2], yawDeg, 1f, LodTier.DETAIL)
            }
        }
        val (hx, hz) = pt(0f, -1.06f)
        mb.addBox(hx, floorY + 0.42f, hz, 1.12f, 0.54f, 0.07f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], yawDeg, 1.5f, LodTier.DETAIL)
        val (fxEnd, fzEnd) = pt(0f, 1.06f)
        mb.addBox(fxEnd, floorY + 0.42f, fzEnd, 1.12f, 0.36f, 0.07f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], yawDeg, 1.5f, LodTier.DETAIL)

        mb.addBox(x, floorY + 0.40f, z, 1.12f, 0.08f, 2.12f, MaterialType.METAL_PAINTED, frameCol[0], frameCol[1], frameCol[2], yawDeg, 2f, LodTier.DETAIL)
        mb.addBox(x, floorY + 0.48f, z, 1.02f, 0.16f, 2.00f, MaterialType.CMU_BLOCK, 0.74f, 0.72f, 0.66f, yawDeg, 2f, LodTier.DETAIL)
        mb.addBox(x, floorY + 0.62f, z, 1.04f, 0.045f, 2.02f, MaterialType.CMU_BLOCK, sheetCol[0], sheetCol[1], sheetCol[2], yawDeg, 2f, LodTier.DETAIL)
        val (px, pz) = pt(0f, -0.74f)
        mb.addBox(px, floorY + 0.66f, pz, 0.76f, 0.11f, 0.38f, MaterialType.CMU_BLOCK, pillowCol[0], pillowCol[1], pillowCol[2], yawDeg, 1.5f, LodTier.DETAIL)
        val (fx, fz) = pt(0f, 0.52f)
        mb.addBox(fx, floorY + 0.65f, fz, 1.06f, 0.06f, 0.86f, MaterialType.CMU_BLOCK, blanketCol[0], blanketCol[1], blanketCol[2], yawDeg, 2f, LodTier.DETAIL)

        ArchitecturalModules.addRotatedCollider(colliders, x, floorY, z, 1.24f, 1.00f, 2.24f, yawDeg, blocksCamera = false)
    }

    /** Compact military steel personal gear locker placed flush against barracks walls. */
    private fun addBarracksLocker(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        x: Float,
        z: Float,
        floorY: Float,
        yawDeg: Float
    ) {
        mb.addBox(x, floorY, z, 0.76f, 1.98f, 0.52f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], yawDeg, 1.5f, LodTier.DETAIL)
        mb.addBox(x, floorY + 1.88f, z, 0.78f, 0.08f, 0.54f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
        ArchitecturalModules.addRotatedCollider(colliders, x, floorY, z, 0.82f, 2.00f, 0.58f, yawDeg, blocksCamera = false)
    }
}
