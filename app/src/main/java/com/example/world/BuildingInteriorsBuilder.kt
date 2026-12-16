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
    VEHICLE_MAINTENANCE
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
    val rampDepth: Float = 2.6f
) {
    /**
     * Returns elevated floor Y if (px, pz) is inside the building or smoothly ascending its entrance steps.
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

        if (kotlin.math.abs(lx) <= halfW + 0.1f && kotlin.math.abs(lz) <= halfD + 0.1f) {
            return floorY
        }
        // Entrance stair ramp zone in front of door (+halfD .. +halfD + rampDepth)
        if (kotlin.math.abs(lx) <= 3.1f && lz > halfD && lz <= halfD + rampDepth) {
            val t = 1f - ((lz - halfD) / rampDepth).coerceIn(0f, 1f)
            return floorY * t
        }
        return 0f
    }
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
    val closedCollider: AABB
) {
    @Volatile var isOpen: Boolean = false
    @Volatile var openFraction: Float = 0f // 0 = closed, 1 = fully swung open 90 deg

    fun distanceTo(px: Float, pz: Float): Float = hypot(px - centerX, pz - centerZ)

    fun blocksMovement(): Boolean = openFraction < 0.55f

    fun update(dt: Float) {
        val target = if (isOpen) 1f else 0f
        val speed = 2.6f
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
            BuildingInteriorType.ADMIN_HQ -> buildAdminHqInterior(mb, colliders, ::wx, ::wz, floorY, innerW, innerD, yawDeg)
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
        wx: (Float, Float) -> Float,
        wz: (Float, Float) -> Float,
        floorY: Float,
        innerW: Float,
        innerD: Float,
        yawDeg: Float
    ) {
        // Central Reception / Command Briefing Desk facing entry
        addDeskAndChair(mb, colliders, wx(0f, -0.8f), wz(0f, -0.8f), floorY, 4.4f, 1.3f, yawDeg, hasMonitor = true)

        // Tactical Operations Map Table in Left Wing + Surrounding Chairs
        val mapX = -innerW * 0.27f
        val mapZ = -1.2f
        mb.addBox(wx(mapX, mapZ), floorY, wz(mapX, mapZ), 4.6f, 0.85f, 2.4f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], yawDeg, 2f, LodTier.DETAIL)
        mb.addBox(wx(mapX, mapZ), floorY + 0.85f, wz(mapX, mapZ), 4.2f, 0.08f, 2.0f, MaterialType.MARKING_PAINT, 0.22f, 0.38f, 0.32f, yawDeg, 2f, LodTier.DETAIL)
        ArchitecturalModules.addRotatedCollider(colliders, wx(mapX, mapZ), floorY, wz(mapX, mapZ), 4.8f, 1.0f, 2.6f, yawDeg, blocksCamera = false)

        // Officer Office Desks in Right Wing
        val offX = innerW * 0.26f
        addDeskAndChair(mb, colliders, wx(offX, -2.6f), wz(offX, -2.6f), floorY, 2.6f, 1.1f, yawDeg, hasMonitor = true)
        addDeskAndChair(mb, colliders, wx(offX, 1.8f), wz(offX, 1.8f), floorY, 2.6f, 1.1f, yawDeg + 180f, hasMonitor = true)

        // Back Wall Filing / Storage Cabinets & Command Wall Display Board
        for (cxOff in floatArrayOf(-11f, -8.8f, 8.8f, 11f)) {
            if (kotlin.math.abs(cxOff) < innerW * 0.44f) {
                addStorageCabinet(mb, colliders, wx(cxOff, -innerD * 0.42f), wz(cxOff, -innerD * 0.42f), floorY, yawDeg)
            }
        }
        // Tactical Wall Status Board on rear center wall
        mb.addBox(wx(0f, -innerD * 0.47f), floorY + 1.1f, wz(0f, -innerD * 0.47f), 5.6f, 1.65f, 0.14f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
        mb.addBox(wx(0f, -innerD * 0.45f), floorY + 1.25f, wz(0f, -innerD * 0.45f), 5.1f, 1.35f, 0.08f, MaterialType.EMISSIVE_LIGHT, 0.22f, 0.42f, 0.44f, yawDeg, 2f, LodTier.DETAIL)
    }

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
        // Two rows of realistic military double-bunk beds + footlockers flanking central aisle
        val bunkXs = floatArrayOf(-8.2f, -4.4f, 4.4f, 8.2f)
        for (bx in bunkXs) {
            if (kotlin.math.abs(bx) > innerW * 0.44f) continue
            addMilitaryBunkBed(mb, colliders, wx(bx, -innerD * 0.30f), wz(bx, -innerD * 0.30f), floorY, yawDeg)
            // Footlocker chest beside bunk
            mb.addBox(wx(bx + 1.35f, -innerD * 0.34f), floorY, wz(bx + 1.35f, -innerD * 0.34f), 0.72f, 0.55f, 1.05f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], yawDeg, 1.5f, LodTier.DETAIL)
        }
        // Row of Wall Gear Lockers along front-left and front-right interior walls
        for (lx in floatArrayOf(-8.8f, -7.2f, -5.6f, 5.6f, 7.2f, 8.8f)) {
            if (kotlin.math.abs(lx) < innerW * 0.44f) {
                addStorageCabinet(mb, colliders, wx(lx, innerD * 0.38f), wz(lx, innerD * 0.38f), floorY, yawDeg + 180f)
            }
        }
        // Study / Duty Desk near center rear wall
        addDeskAndChair(mb, colliders, wx(0f, -innerD * 0.34f), wz(0f, -innerD * 0.34f), floorY, 2.2f, 1.0f, yawDeg, hasMonitor = false)
    }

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
        // Clean Triage Reception Desk facing entry
        addDeskAndChair(mb, colliders, wx(0f, -0.6f), wz(0f, -0.6f), floorY, 3.6f, 1.1f, yawDeg, hasMonitor = true)

        // 4 Clinical Hospital Beds with white mattresses & privacy divider screens
        for (bx in floatArrayOf(-8.5f, -5.2f, 5.2f, 8.5f)) {
            if (kotlin.math.abs(bx) > innerW * 0.44f) continue
            // Steel bed frame + white mattress + light blue blanket + pillow
            mb.addBox(wx(bx, -innerD * 0.28f), floorY, wz(bx, -innerD * 0.28f), 1.15f, 0.58f, 2.15f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 2f, LodTier.DETAIL)
            mb.addBox(wx(bx, -innerD * 0.28f), floorY + 0.58f, wz(bx, -innerD * 0.28f), 1.08f, 0.22f, 2.05f, MaterialType.CONCRETE, Palette.WHITE_MEDICAL[0], Palette.WHITE_MEDICAL[1], Palette.WHITE_MEDICAL[2], yawDeg, 2f, LodTier.DETAIL)
            mb.addBox(wx(bx, -innerD * 0.22f), floorY + 0.78f, wz(bx, -innerD * 0.22f), 1.06f, 0.08f, 1.35f, MaterialType.CMU_BLOCK, 0.58f, 0.74f, 0.78f, yawDeg, 1.5f, LodTier.DETAIL)
            ArchitecturalModules.addRotatedCollider(colliders, wx(bx, -innerD * 0.28f), floorY, wz(bx, -innerD * 0.28f), 1.35f, 0.9f, 2.3f, yawDeg, blocksCamera = false)
        }
        // Privacy partition screens between bays
        for (px in floatArrayOf(-6.85f, 6.85f)) {
            mb.addBox(wx(px, -innerD * 0.28f), floorY, wz(px, -innerD * 0.28f), 0.12f, 1.95f, 2.3f, MaterialType.CONCRETE, 0.78f, 0.84f, 0.84f, yawDeg, 2f, LodTier.DETAIL)
        }
        // Pharmacy / Medical Supply Cabinets on rear wall
        addStorageCabinet(mb, colliders, wx(-1.6f, -innerD * 0.42f), wz(-1.6f, -innerD * 0.42f), floorY, yawDeg, color = Palette.WHITE_MEDICAL)
        addStorageCabinet(mb, colliders, wx(1.6f, -innerD * 0.42f), wz(1.6f, -innerD * 0.42f), floorY, yawDeg, color = Palette.WHITE_MEDICAL)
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
        // Long Stainless-Steel Cafeteria Serving Counter along rear wall
        mb.addBox(wx(0f, -innerD * 0.34f), floorY, wz(0f, -innerD * 0.34f), innerW * 0.68f, 0.96f, 1.15f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 3f, LodTier.DETAIL)
        ArchitecturalModules.addRotatedCollider(colliders, wx(0f, -innerD * 0.34f), floorY, wz(0f, -innerD * 0.34f), innerW * 0.68f, 1.2f, 1.35f, yawDeg, blocksCamera = false)

        // 6 Mess Hall Dining Tables with Side Benches (3 left, 3 right of central entry aisle)
        for (tx in floatArrayOf(-8.5f, -4.5f, 4.5f, 8.5f)) {
            for (tz in floatArrayOf(0.2f, 3.2f)) {
                if (kotlin.math.abs(tx) > innerW * 0.43f || kotlin.math.abs(tz) > innerD * 0.38f) continue
                mb.addBox(wx(tx, tz), floorY, wz(tx, tz), 2.5f, 0.78f, 1.05f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], yawDeg, 2f, LodTier.DETAIL)
                mb.addBox(wx(tx, tz - 0.85f), floorY, wz(tx, tz - 0.85f), 2.4f, 0.46f, 0.36f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1.5f, LodTier.DETAIL)
                mb.addBox(wx(tx, tz + 0.85f), floorY, wz(tx, tz + 0.85f), 2.4f, 0.46f, 0.36f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1.5f, LodTier.DETAIL)
                ArchitecturalModules.addRotatedCollider(colliders, wx(tx, tz), floorY, wz(tx, tz), 2.6f, 0.9f, 2.0f, yawDeg, blocksCamera = false)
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
        // 1. Massive Rear Panoramic Wall Radar Display Array (3 emissive teal/cyan tactical screens)
        val wallZ = -innerD * 0.45f
        mb.addBox(wx(0f, wallZ), floorY + 0.85f, wz(0f, wallZ), 11.4f, 2.05f, 0.20f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.BASE)
        // Center main radar sweep screen + left & right telemetry screens
        mb.addBox(wx(0f, wallZ + 0.12f), floorY + 1.02f, wz(0f, wallZ + 0.12f), 4.8f, 1.68f, 0.06f, MaterialType.EMISSIVE_LIGHT, 0.14f, 0.78f, 0.82f, yawDeg, 1.5f, LodTier.BASE)
        mb.addBox(wx(-3.8f, wallZ + 0.12f), floorY + 1.08f, wz(-3.8f, wallZ + 0.12f), 2.3f, 1.50f, 0.06f, MaterialType.EMISSIVE_LIGHT, 0.18f, 0.58f, 0.74f, yawDeg, 1.5f, LodTier.DETAIL)
        mb.addBox(wx(3.8f, wallZ + 0.12f), floorY + 1.08f, wz(3.8f, wallZ + 0.12f), 2.3f, 1.50f, 0.06f, MaterialType.EMISSIVE_LIGHT, 0.24f, 0.72f, 0.56f, yawDeg, 1.5f, LodTier.DETAIL)

        // 2. Floor Cable Conduits running from operator consoles to server racks
        mb.addBox(wx(-2.2f, -0.8f), floorY, wz(-2.2f, -0.8f), 0.34f, 0.05f, innerD * 0.55f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
        mb.addBox(wx(2.2f, -0.8f), floorY, wz(2.2f, -0.8f), 0.34f, 0.05f, innerD * 0.55f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)

        // 3. Four Operator Console Desks (2 front row facing rear wall display, 2 side wing stations)
        val frontRowZ = -1.6f
        val deskXs = floatArrayOf(-4.2f, -1.4f, 1.4f, 4.2f)
        for ((idx, dx) in deskXs.withIndex()) {
            addControlConsoleDesk(
                mb = mb, colliders = colliders,
                x = wx(dx, frontRowZ), z = wz(dx, frontRowZ),
                floorY = floorY, w = 2.35f, d = 1.05f,
                yawDeg = (yawDeg + 180f) % 360f,
                screenR = 0.16f, screenG = 0.76f, screenB = 0.84f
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
        // 1. Upgraded Panoramic Rear Wall Display System + Architectural Frame & Multi-Color Indicator Strips
        val wallZ = -innerD * 0.45f
        // Main heavy matte-steel wall backing frame & beveled display surround
        mb.addBox(wx(0f, wallZ), floorY + 0.72f, wz(0f, wallZ), 12.2f, 2.38f, 0.24f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.BASE)
        // Architectural lower console dado / cable baseboard beneath wall displays
        mb.addBox(wx(0f, wallZ + 0.12f), floorY, wz(0f, wallZ + 0.12f), 12.4f, 0.72f, 0.34f, MaterialType.METAL_PAINTED, Palette.HANGAR_STEEL[0], Palette.HANGAR_STEEL[1], Palette.HANGAR_STEEL[2], yawDeg, 2f, LodTier.DETAIL)
        // Center Strategic Base Map & Telemetry Display (dark framed panoramic screen with crisp chart/sector accents)
        mb.addBox(wx(0f, wallZ + 0.14f), floorY + 0.94f, wz(0f, wallZ + 0.14f), 4.9f, 1.84f, 0.06f, MaterialType.EMISSIVE_LIGHT, 0.10f, 0.24f, 0.26f, yawDeg, 1.5f, LodTier.BASE)
        // Distinct map grid lines & amber/cyan KPI telemetry bars overlaid cleanly on center panoramic display
        mb.addBox(wx(-1.55f, wallZ + 0.18f), floorY + 1.08f, wz(-1.55f, wallZ + 0.18f), 1.45f, 0.20f, 0.02f, MaterialType.EMISSIVE_LIGHT, 0.95f, 0.68f, 0.20f, yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(wx(0.15f, wallZ + 0.18f), floorY + 1.12f, wz(0.15f, wallZ + 0.18f), 1.40f, 1.38f, 0.02f, MaterialType.EMISSIVE_LIGHT, 0.16f, 0.62f, 0.58f, yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(wx(1.68f, wallZ + 0.18f), floorY + 1.98f, wz(1.68f, wallZ + 0.18f), 1.15f, 0.56f, 0.02f, MaterialType.EMISSIVE_LIGHT, 0.24f, 0.88f, 0.54f, yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(wx(1.68f, wallZ + 0.18f), floorY + 1.24f, wz(1.68f, wallZ + 0.18f), 1.15f, 0.56f, 0.02f, MaterialType.EMISSIVE_LIGHT, 0.92f, 0.54f, 0.18f, yawDeg, 1f, LodTier.DETAIL)
        // Header ticker bar above center screen
        mb.addBox(wx(0f, wallZ + 0.15f), floorY + 2.82f, wz(0f, wallZ + 0.15f), 4.9f, 0.16f, 0.06f, MaterialType.EMISSIVE_LIGHT, 0.22f, 0.82f, 0.84f, yawDeg, 1f, LodTier.DETAIL)
        // Left Display: Unit Readiness & Fleet Telemetry Screen (distinct dark-slate backing + segmented status bars)
        mb.addBox(wx(-4.15f, wallZ + 0.14f), floorY + 1.00f, wz(-4.15f, wallZ + 0.14f), 2.75f, 1.62f, 0.06f, MaterialType.EMISSIVE_LIGHT, 0.18f, 0.16f, 0.22f, yawDeg, 1.5f, LodTier.DETAIL)
        for (rowIdx in 0..3) {
            val ry = floorY + 1.18f + rowIdx * 0.34f
            val barW = 1.65f + (rowIdx % 2) * 0.45f
            val rC = if (rowIdx == 3) 0.96f else 0.92f
            val gC = if (rowIdx == 3) 0.36f else 0.72f
            val bC = if (rowIdx == 3) 0.22f else 0.22f
            mb.addBox(wx(-4.15f, wallZ + 0.18f), ry, wz(-4.15f, wallZ + 0.18f), barW, 0.16f, 0.02f, MaterialType.EMISSIVE_LIGHT, rC, gC, bC, yawDeg, 1f, LodTier.DETAIL)
        }
        // Right Display: Comms Waveform & Environmental Diagnostics Screen
        mb.addBox(wx(4.15f, wallZ + 0.14f), floorY + 1.00f, wz(4.15f, wallZ + 0.14f), 2.75f, 1.62f, 0.06f, MaterialType.EMISSIVE_LIGHT, 0.09f, 0.24f, 0.22f, yawDeg, 1.5f, LodTier.DETAIL)
        for (barIdx in 0..4) {
            val bxOff = 4.15f - 0.88f + barIdx * 0.44f
            val bh = 0.45f + ((barIdx * 37 + 19) % 5) * 0.18f
            mb.addBox(wx(bxOff, wallZ + 0.18f), floorY + 1.14f, wz(bxOff, wallZ + 0.18f), 0.26f, bh, 0.02f, MaterialType.EMISSIVE_LIGHT, 0.20f, 0.88f, 0.72f, yawDeg, 1f, LodTier.DETAIL)
        }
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
        // Overhead visual warning light beacons & recessed cornice glow flanking the main display
        for (bx in floatArrayOf(-5.55f, 5.55f)) {
            mb.addBox(wx(bx, wallZ + 0.18f), floorY + 2.86f, wz(bx, wallZ + 0.18f), 0.38f, 0.24f, 0.22f, MaterialType.EMISSIVE_LIGHT, Palette.BEACON_RED[0], Palette.BEACON_RED[1], Palette.BEACON_RED[2], yawDeg, 1f, LodTier.DETAIL)
        }

        // 1B. Architectural Acoustic Wall Panels & 4 Secondary Side-Wall Information Monitors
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
            // Two Secondary Wall-Mounted Information Displays per Side Wall (4 total)
            for ((mIdx, mz) in floatArrayOf(-3.25f, 2.85f).withIndex()) {
                val screenX = sx - side * 0.12f
                mb.addBox(wx(screenX, mz), floorY + 1.38f, wz(screenX, mz), 1.92f, 1.12f, 0.12f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], sideYaw, 1.5f, LodTier.DETAIL)
                val sr = if (mIdx == 0) 0.18f else 0.92f
                val sg = if (mIdx == 0) 0.78f else 0.62f
                val sb = if (mIdx == 0) 0.88f else 0.20f
                mb.addBox(wx(screenX - side * 0.07f, mz), floorY + 1.48f, wz(screenX - side * 0.07f, mz), 1.72f, 0.92f, 0.05f, MaterialType.EMISSIVE_LIGHT, sr, sg, sb, sideYaw, 1f, LodTier.DETAIL)
                // Equipment plaque + green ready LED below side monitor
                mb.addBox(wx(screenX - side * 0.05f, mz), floorY + 1.24f, wz(screenX - side * 0.05f, mz), 0.72f, 0.08f, 0.05f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], sideYaw, 1f, LodTier.DETAIL)
                mb.addBox(wx(screenX - side * 0.07f, mz + 0.72f), floorY + 1.24f, wz(screenX - side * 0.07f, mz + 0.72f), 0.10f, 0.08f, 0.05f, MaterialType.EMISSIVE_LIGHT, 0.20f, 0.94f, 0.48f, sideYaw, 1f, LodTier.DETAIL)
            }
        }

        // 2. Front Row: 3 Operator Telemetry Consoles facing rear wall display (+ PC towers & desk radios)
        val opRowZ = -1.9f
        for (ox in floatArrayOf(-3.6f, 0f, 3.6f)) {
            addControlConsoleDesk(
                mb = mb, colliders = colliders,
                x = wx(ox, opRowZ), z = wz(ox, opRowZ),
                floorY = floorY, w = 2.6f, d = 1.05f,
                yawDeg = (yawDeg + 180f) % 360f,
                screenR = 0.95f, screenG = 0.56f, screenB = 0.18f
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
                screenR = if (side < 0f) 0.22f else 0.92f,
                screenG = if (side < 0f) 0.80f else 0.68f,
                screenB = if (side < 0f) 0.86f else 0.22f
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
            screenR = 0.96f, screenG = 0.32f, screenB = 0.20f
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
        screenR: Float,
        screenG: Float,
        screenB: Float
    ) {
        val rad = yawDeg * (PI / 180.0)
        val sinA = sin(rad).toFloat()
        val cosA = cos(rad).toFloat()
        val rightX = cosA
        val rightZ = -sinA

        // Console steel desk pedestal & angled control deck
        mb.addBox(x, floorY, z, w, 0.82f, d, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
        // Glowing keyboard / control switch deck
        mb.addBox(x - sinA * 0.14f, floorY + 0.82f, z - cosA * 0.14f, w * 0.78f, 0.06f, 0.42f, MaterialType.METAL_PAINTED, 0.16f, 0.18f, 0.20f, yawDeg, 1.5f, LodTier.DETAIL)
        // Dual tactical computer monitors along front edge (+local Z)
        for (mOff in floatArrayOf(-w * 0.22f, w * 0.22f)) {
            val mx = x + rightX * mOff + sinA * 0.24f
            val mz = z + rightZ * mOff + cosA * 0.24f
            mb.addBox(mx, floorY + 0.82f, mz, 0.76f, 0.50f, 0.10f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(mx - sinA * 0.06f, floorY + 0.88f, mz - cosA * 0.06f, 0.66f, 0.38f, 0.04f, MaterialType.EMISSIVE_LIGHT, screenR, screenG, screenB, yawDeg, 1f, LodTier.DETAIL)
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
}
