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
    TRAINING_HALL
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
        mb.addBox(
            cx = cx, bottomY = ceilY, cz = cz,
            w = innerW + 0.1f, h = 0.14f, d = innerD + 0.1f,
            mat = MaterialType.CONCRETE,
            r = 0.80f, g = 0.80f, b = 0.78f,
            yawDeg = yawDeg, uvMeters = 3f, lod = LodTier.BASE,
            bottomAo = 0.88f, topAo = 0.9f, skipBottom = false
        )

        // Glowing Interior Ceiling LED Light Strips (keeps interior naturally bright & readable)
        val lightCols = if (innerW > 20f) 4 else 2
        val lightRows = if (innerD > 11f) 2 else 1
        val lampCol = if (type == BuildingInteriorType.MEDICAL_CLINIC) Palette.LAMP_COOL else Palette.LAMP_WARM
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
            BuildingInteriorType.MAINTENANCE_WORKSHOP -> buildWorkshopInterior(mb, colliders, ::wx, ::wz, floorY, innerW, innerD, yawDeg)
            BuildingInteriorType.TRAINING_HALL -> buildTrainingHallInterior(mb, colliders, ::wx, ::wz, floorY, innerW, innerD, yawDeg)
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
        // Parts Supply Crates & Diagnostic Console
        for (i in 0..2) {
            val sx = -7.2f + i * 2.1f
            mb.addBox(wx(sx, 1.8f), floorY, wz(sx, 1.8f), 1.3f, 1.15f, 1.3f, MaterialType.WOOD_TRAINING, Palette.WOOD_OBSTACLE[0], Palette.WOOD_OBSTACLE[1], Palette.WOOD_OBSTACLE[2], yawDeg, 1.5f, LodTier.DETAIL)
            ArchitecturalModules.addRotatedCollider(colliders, wx(sx, 1.8f), floorY, wz(sx, 1.8f), 1.4f, 1.2f, 1.4f, yawDeg, blocksCamera = false)
        }
        addStorageCabinet(mb, colliders, wx(7.2f, 1.6f), wz(7.2f, 1.6f), floorY, yawDeg, color = Palette.HAZARD_RED)
        addStorageCabinet(mb, colliders, wx(8.8f, 1.6f), wz(8.8f, 1.6f), floorY, yawDeg, color = Palette.HAZARD_RED)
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

    private fun addMilitaryBunkBed(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        x: Float,
        z: Float,
        floorY: Float,
        yawDeg: Float
    ) {
        // Steel corner frame posts
        mb.addBox(x, floorY, z, 1.12f, 0.52f, 2.15f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
        mb.addBox(x, floorY + 0.52f, z, 1.02f, 0.20f, 2.04f, MaterialType.CMU_BLOCK, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], yawDeg, 2f, LodTier.DETAIL)
        // Upper bunk
        mb.addBox(x, floorY + 1.55f, z, 1.12f, 0.16f, 2.15f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
        mb.addBox(x, floorY + 1.71f, z, 1.02f, 0.20f, 2.04f, MaterialType.CMU_BLOCK, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], yawDeg, 2f, LodTier.DETAIL)
        ArchitecturalModules.addRotatedCollider(colliders, x, floorY, z, 1.25f, 2.1f, 2.25f, yawDeg, blocksCamera = false)
    }
}
