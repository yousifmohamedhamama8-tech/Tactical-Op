package com.example.world

import com.example.engine.AABB
import com.example.engine.LodTier
import com.example.engine.MaterialType
import com.example.engine.MeshBuilder
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

object Palette {
    // Architectural Concrete & Masonry
    val CONCRETE_LIGHT = floatArrayOf(0.76f, 0.74f, 0.69f)
    val CONCRETE_MID = floatArrayOf(0.64f, 0.63f, 0.59f)
    val CONCRETE_DARK = floatArrayOf(0.46f, 0.46f, 0.44f)
    val CONCRETE_SAND = floatArrayOf(0.77f, 0.72f, 0.61f)
    val PAVEMENT_SLAB = floatArrayOf(0.68f, 0.67f, 0.63f)
    val ASPHALT_ROAD = floatArrayOf(0.24f, 0.25f, 0.27f)
    val ASPHALT_AGED = floatArrayOf(0.30f, 0.31f, 0.33f)

    // Military Paint & Metal
    val OLIVE_DRAB = floatArrayOf(0.33f, 0.39f, 0.28f)
    val OLIVE_DARK = floatArrayOf(0.24f, 0.28f, 0.21f)
    val KHAKI_SAND = floatArrayOf(0.64f, 0.58f, 0.45f)
    val HANGAR_STEEL = floatArrayOf(0.50f, 0.53f, 0.55f)
    val HANGAR_ROOF = floatArrayOf(0.38f, 0.41f, 0.43f)
    val STEEL_DARK = floatArrayOf(0.22f, 0.24f, 0.26f)
    val STEEL_GALV = floatArrayOf(0.66f, 0.68f, 0.70f)

    // Accents, Markings, Glass, Lights
    val GLASS_TINT = floatArrayOf(0.32f, 0.44f, 0.52f)
    val MARKING_WHITE = floatArrayOf(0.92f, 0.91f, 0.87f)
    val MARKING_YELLOW = floatArrayOf(0.90f, 0.72f, 0.20f)
    val HAZARD_RED = floatArrayOf(0.78f, 0.22f, 0.18f)
    val LAMP_WARM = floatArrayOf(1.0f, 0.86f, 0.62f)
    val LAMP_COOL = floatArrayOf(0.84f, 0.93f, 1.0f)
    val BEACON_RED = floatArrayOf(1.0f, 0.20f, 0.16f)

    // Terrain & Nature
    val EARTH_BASE = floatArrayOf(0.56f, 0.50f, 0.40f)
    val EARTH_DARK = floatArrayOf(0.45f, 0.40f, 0.32f)
    val GRAVEL_PAD = floatArrayOf(0.54f, 0.53f, 0.49f)
    val GRASS_MILITARY = floatArrayOf(0.30f, 0.41f, 0.23f)
    val TREE_FOLIAGE = floatArrayOf(0.22f, 0.34f, 0.19f)
    val TREE_TRUNK = floatArrayOf(0.34f, 0.26f, 0.19f)
    val TRACK_TERRACOTTA = floatArrayOf(0.64f, 0.30f, 0.22f)
    val WOOD_OBSTACLE = floatArrayOf(0.54f, 0.41f, 0.27f)
    val WHITE_MEDICAL = floatArrayOf(0.86f, 0.87f, 0.85f)
    val AIRFIELD_BLUE = floatArrayOf(0.24f, 0.44f, 0.62f)
}

/**
 * Reusable modular architectural building generator.
 * Builds realistic multi-story military buildings with foundations, pilasters, floor ledges,
 * recessed framed windows with sun-shades, entrance portico & steps, rooftop parapet,
 * HVAC chillers, vents, antennas, exterior sconces, and signage.
 */
object ArchitecturalModules {

    fun addDetailedBuilding(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        cx: Float,
        cz: Float,
        width: Float,
        depth: Float,
        floors: Int,
        floorHeight: Float = 3.4f,
        yawDeg: Float = 0f,
        wallMat: MaterialType = MaterialType.CONCRETE,
        wallColor: FloatArray = Palette.CONCRETE_SAND,
        trimColor: FloatArray = Palette.CONCRETE_DARK,
        accentColor: FloatArray = Palette.OLIVE_DRAB,
        hasBalconyWalkway: Boolean = false,
        hasEntrancePortico: Boolean = true,
        hasRoofPenthouse: Boolean = false,
        isMedical: Boolean = false,
        interiorType: BuildingInteriorType = BuildingInteriorType.NONE,
        buildingId: String = "",
        buildingLabel: String = "",
        doors: MutableList<InteractiveDoor>? = null,
        floorZones: MutableList<EnterableFloorZone>? = null,
        stations: MutableList<InteractiveStation>? = null
    ) {
        val totalH = floors * floorHeight
        val plinthH = 0.55f
        val rad = yawDeg * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()

        fun wx(lx: Float, lz: Float) = cx + lx * cosA + lz * sinA
        fun wz(lx: Float, lz: Float) = cz - lx * sinA + lz * cosA

        val isEnterable = (interiorType != BuildingInteriorType.NONE && doors != null && floorZones != null)

        // 1. Concrete Foundation Plinth
        mb.addBox(
            cx = cx, bottomY = 0f, cz = cz,
            w = width + 0.5f, h = plinthH, d = depth + 0.5f,
            mat = MaterialType.CONCRETE,
            r = Palette.CONCRETE_DARK[0], g = Palette.CONCRETE_DARK[1], b = Palette.CONCRETE_DARK[2],
            yawDeg = yawDeg, uvMeters = 3.5f, lod = LodTier.BASE
        )

        // 2. Main Structural Core Volume (Hollow ground floor with open doorway when enterable; 100% identical exterior!)
        if (!isEnterable) {
            mb.addBox(
                cx = cx, bottomY = plinthH, cz = cz,
                w = width, h = totalH, d = depth,
                mat = wallMat,
                r = wallColor[0], g = wallColor[1], b = wallColor[2],
                yawDeg = yawDeg, uvMeters = 4.0f, lod = LodTier.BASE
            )
        } else {
            val wallT = 0.42f
            val doorW = 2.75f
            val doorH = 2.55f
            val sideSegW = (width - doorW) * 0.5f
            val hD = depth * 0.5f
            val hW = width * 0.5f

            // Ground floor: Rear wall, Left wall, Right wall, Front-Left & Front-Right walls + Transom above doorway
            mb.addBox(wx(0f, -hD + wallT * 0.5f), plinthH, wz(0f, -hD + wallT * 0.5f), width, floorHeight, wallT, wallMat, wallColor[0], wallColor[1], wallColor[2], yawDeg, 4.0f)
            mb.addBox(wx(-hW + wallT * 0.5f, 0f), plinthH, wz(-hW + wallT * 0.5f, 0f), wallT, floorHeight, depth - wallT * 2f, wallMat, wallColor[0], wallColor[1], wallColor[2], yawDeg, 4.0f)
            mb.addBox(wx(hW - wallT * 0.5f, 0f), plinthH, wz(hW - wallT * 0.5f, 0f), wallT, floorHeight, depth - wallT * 2f, wallMat, wallColor[0], wallColor[1], wallColor[2], yawDeg, 4.0f)
            mb.addBox(wx(-doorW * 0.5f - sideSegW * 0.5f, hD - wallT * 0.5f), plinthH, wz(-doorW * 0.5f - sideSegW * 0.5f, hD - wallT * 0.5f), sideSegW, floorHeight, wallT, wallMat, wallColor[0], wallColor[1], wallColor[2], yawDeg, 4.0f)
            mb.addBox(wx(doorW * 0.5f + sideSegW * 0.5f, hD - wallT * 0.5f), plinthH, wz(doorW * 0.5f + sideSegW * 0.5f, hD - wallT * 0.5f), sideSegW, floorHeight, wallT, wallMat, wallColor[0], wallColor[1], wallColor[2], yawDeg, 4.0f)
            val transomH = (floorHeight - doorH).coerceAtLeast(0.35f)
            mb.addBox(wx(0f, hD - wallT * 0.5f), plinthH + doorH, wz(0f, hD - wallT * 0.5f), doorW, transomH, wallT, wallMat, wallColor[0], wallColor[1], wallColor[2], yawDeg, 3.0f, skipBottom = false)

            // Upper floors remain solid structural volume sitting atop ground floor
            if (floors > 1) {
                mb.addBox(
                    cx = cx, bottomY = plinthH + floorHeight, cz = cz,
                    w = width, h = (floors - 1) * floorHeight, d = depth,
                    mat = wallMat,
                    r = wallColor[0], g = wallColor[1], b = wallColor[2],
                    yawDeg = yawDeg, uvMeters = 4.0f, lod = LodTier.BASE
                )
            }

            // Perimeter wall colliders (leaving the doorway open when door is swung open!)
            addRotatedCollider(colliders, wx(0f, -hD + wallT * 0.5f), 0f, wz(0f, -hD + wallT * 0.5f), width + 0.3f, plinthH + totalH, wallT + 0.3f, yawDeg)
            addRotatedCollider(colliders, wx(-hW + wallT * 0.5f, 0f), 0f, wz(-hW + wallT * 0.5f, 0f), wallT + 0.3f, plinthH + totalH, depth + 0.3f, yawDeg)
            addRotatedCollider(colliders, wx(hW - wallT * 0.5f, 0f), 0f, wz(hW - wallT * 0.5f, 0f), wallT + 0.3f, plinthH + totalH, depth + 0.3f, yawDeg)
            addRotatedCollider(colliders, wx(-doorW * 0.5f - sideSegW * 0.5f, hD - wallT * 0.5f), 0f, wz(-doorW * 0.5f - sideSegW * 0.5f, hD - wallT * 0.5f), sideSegW + 0.15f, plinthH + totalH, wallT + 0.3f, yawDeg)
            addRotatedCollider(colliders, wx(doorW * 0.5f + sideSegW * 0.5f, hD - wallT * 0.5f), 0f, wz(doorW * 0.5f + sideSegW * 0.5f, hD - wallT * 0.5f), sideSegW + 0.15f, plinthH + totalH, wallT + 0.3f, yawDeg)

            // Build complete furnished interior inside ground floor + register interactive door
            BuildingInteriorsBuilder.buildInteriorInsideBuilding(
                mb = mb,
                colliders = colliders,
                doors = doors,
                floorZones = floorZones,
                stations = stations,
                buildingId = buildingId,
                buildingLabel = buildingLabel,
                type = interiorType,
                cx = cx, cz = cz,
                width = width, depth = depth,
                floorHeight = floorHeight, plinthH = plinthH,
                yawDeg = yawDeg
            )
        }

        // 3. Horizontal Floor Stringcourses / Cornice Ledges
        for (f in 1..floors) {
            val ly = plinthH + f * floorHeight - 0.18f
            mb.addBox(
                cx = cx, bottomY = ly, cz = cz,
                w = width + 0.36f, h = 0.28f, d = depth + 0.36f,
                mat = MaterialType.CONCRETE,
                r = trimColor[0], g = trimColor[1], b = trimColor[2],
                yawDeg = yawDeg, uvMeters = 3.0f, lod = LodTier.BASE
            )
        }

        // 4. Roof Parapet Walls & Dark Roof Deck
        val roofY = plinthH + totalH
        val parapetH = 0.85f
        val parapetT = 0.38f
        // Dark waterproof roof surface
        mb.addGroundQuad(
            cx = cx, y = roofY + 0.03f, cz = cz,
            w = width - 0.5f, d = depth - 0.5f,
            mat = MaterialType.ASPHALT,
            r = 0.32f, g = 0.33f, b = 0.34f,
            yawDeg = yawDeg, uvMeters = 5f, lod = LodTier.BASE
        )
        // Front & back parapets
        mb.addBox(wx(0f, depth * 0.5f - parapetT * 0.5f), roofY, wz(0f, depth * 0.5f - parapetT * 0.5f), width + 0.1f, parapetH, parapetT, MaterialType.CONCRETE, trimColor[0], trimColor[1], trimColor[2], yawDeg, 3f)
        mb.addBox(wx(0f, -depth * 0.5f + parapetT * 0.5f), roofY, wz(0f, -depth * 0.5f + parapetT * 0.5f), width + 0.1f, parapetH, parapetT, MaterialType.CONCRETE, trimColor[0], trimColor[1], trimColor[2], yawDeg, 3f)
        // Left & right parapets
        mb.addBox(wx(width * 0.5f - parapetT * 0.5f, 0f), roofY, wz(width * 0.5f - parapetT * 0.5f, 0f), parapetT, parapetH, depth, MaterialType.CONCRETE, trimColor[0], trimColor[1], trimColor[2], yawDeg, 3f)
        mb.addBox(wx(-width * 0.5f + parapetT * 0.5f, 0f), roofY, wz(-width * 0.5f + parapetT * 0.5f, 0f), parapetT, parapetH, depth, MaterialType.CONCRETE, trimColor[0], trimColor[1], trimColor[2], yawDeg, 3f)

        // 5. Accent Architectural Band along upper fascia
        mb.addBox(
            cx = cx, bottomY = roofY + parapetH - 0.22f, cz = cz,
            w = width + 0.22f, h = 0.18f, d = depth + 0.22f,
            mat = MaterialType.METAL_PAINTED,
            r = accentColor[0], g = accentColor[1], b = accentColor[2],
            yawDeg = yawDeg, uvMeters = 4f, lod = LodTier.DETAIL
        )

        // 6. Vertical Structural Pilasters & Multi-Story Framed Windows (Front & Back)
        val bayStep = 4.2f
        val bayCountX = max(2, ((width - 2.2f) / bayStep).toInt())
        val actualStepX = (width - 2.0f) / bayCountX
        val halfD = depth * 0.5f

        for (i in 0..bayCountX) {
            val lx = -width * 0.5f + 1.0f + i * actualStepX
            val blocksFrontDoorway = hasEntrancePortico && kotlin.math.abs(lx) < 1.95f
            if (!blocksFrontDoorway) {
                // Full-height front vertical concrete pilaster (clear of doorway)
                mb.addBox(wx(lx, halfD + 0.08f), plinthH, wz(lx, halfD + 0.08f), 0.42f, totalH, 0.24f, MaterialType.CONCRETE, trimColor[0], trimColor[1], trimColor[2], yawDeg, 3f, LodTier.DETAIL)
            } else if (floors > 1) {
                // Update 11: Start center pilaster cleanly above ground floor doorway so entrance is 100% unobstructed!
                mb.addBox(wx(lx, halfD + 0.08f), plinthH + floorHeight, wz(lx, halfD + 0.08f), 0.42f, (floors - 1) * floorHeight, 0.24f, MaterialType.CONCRETE, trimColor[0], trimColor[1], trimColor[2], yawDeg, 3f, LodTier.DETAIL)
            }
            // Back vertical concrete pilaster
            mb.addBox(wx(lx, -halfD - 0.08f), plinthH, wz(lx, -halfD - 0.08f), 0.42f, totalH, 0.24f, MaterialType.CONCRETE, trimColor[0], trimColor[1], trimColor[2], yawDeg, 3f, LodTier.DETAIL)
        }

        for (f in 0 until floors) {
            val winBottom = plinthH + f * floorHeight + 1.05f
            val winH = 1.45f
            for (i in 0 until bayCountX) {
                val lx = -width * 0.5f + 1.0f + (i + 0.5f) * actualStepX
                val winW = actualStepX - 1.15f
                val isCenterDoorBay = (f == 0 && hasEntrancePortico && kotlin.math.abs(lx) < actualStepX * 0.65f)

                // Front windows (skip center ground door)
                if (!isCenterDoorBay && winW > 0.7f) {
                    addWindowAssembly(mb, wx(lx, halfD), winBottom, wz(lx, halfD), winW, winH, yawDeg, 1f)
                }
                // Back windows
                if (winW > 0.7f) {
                    addWindowAssembly(mb, wx(lx, -halfD), winBottom, wz(lx, -halfD), winW, winH, yawDeg, -1f)
                }
            }
        }

        // Side walls windows (Left & Right)
        val bayCountZ = max(1, ((depth - 2.2f) / 4.4f).toInt())
        val actualStepZ = (depth - 2.0f) / bayCountZ
        val halfW = width * 0.5f
        for (f in 0 until floors) {
            val winBottom = plinthH + f * floorHeight + 1.05f
            val winH = 1.45f
            for (j in 0 until bayCountZ) {
                val lz = -depth * 0.5f + 1.0f + (j + 0.5f) * actualStepZ
                val winW = actualStepZ - 1.25f
                if (winW > 0.75f) {
                    addWindowAssembly(mb, wx(halfW, lz), winBottom, wz(halfW, lz), winW, winH, yawDeg + 90f, 1f)
                    addWindowAssembly(mb, wx(-halfW, lz), winBottom, wz(-halfW, lz), winW, winH, yawDeg + 90f, -1f)
                }
            }
        }

        // 7. Optional Exterior Covered Balcony Walkway (for Barracks)
        if (hasBalconyWalkway && floors >= 2) {
            val walkY = plinthH + floorHeight - 0.12f
            val walkD = 2.0f
            val walkZ = halfD + walkD * 0.5f
            // Balcony floor slab
            mb.addBox(wx(0f, walkZ), walkY, wz(0f, walkZ), width, 0.22f, walkD, MaterialType.CONCRETE, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], yawDeg, 3f, LodTier.BASE)
            // Safety railing
            mb.addBox(wx(0f, halfD + walkD - 0.08f), walkY + 0.95f, wz(0f, halfD + walkD - 0.08f), width, 0.09f, 0.09f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
            mb.addBox(wx(0f, halfD + walkD - 0.08f), walkY + 0.52f, wz(0f, halfD + walkD - 0.08f), width, 0.06f, 0.06f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
            // Support columns under balcony (Update 11: strictly keep center doorway clear, flanking at ±2.55m if needed!)
            val colCount = max(3, (width / 5.5f).toInt())
            var placedFlank = false
            for (c in 0..colCount) {
                val lx = -width * 0.5f + 0.4f + (width - 0.8f) * (c.toFloat() / colCount)
                if (hasEntrancePortico && kotlin.math.abs(lx) < 2.25f) {
                    if (!placedFlank) {
                        placedFlank = true
                        for (flankX in floatArrayOf(-2.55f, 2.55f)) {
                            mb.addBox(wx(flankX, halfD + walkD - 0.18f), 0f, wz(flankX, halfD + walkD - 0.18f), 0.24f, walkY + 1.0f, 0.24f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
                        }
                    }
                    continue
                }
                mb.addBox(wx(lx, halfD + walkD - 0.18f), 0f, wz(lx, halfD + walkD - 0.18f), 0.24f, walkY + 1.0f, 0.24f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
            }
            // Exterior side stairs up to second-floor walkway
            mb.addStairs(
                cx = wx(width * 0.5f + 0.95f, walkZ - 0.2f),
                bottomY = 0f,
                cz = wz(width * 0.5f + 0.95f, walkZ - 0.2f),
                width = 1.6f, totalHeight = walkY + 0.15f, totalDepth = 4.2f,
                steps = 10, mat = MaterialType.CONCRETE,
                r = Palette.CONCRETE_MID[0], g = Palette.CONCRETE_MID[1], b = Palette.CONCRETE_MID[2],
                yawDeg = yawDeg, lod = LodTier.DETAIL
            )
        }

        // 8. Entrance Portico, Stairs, Doors, Exterior Sconces & Fascia Sign
        if (hasEntrancePortico) {
            val portW = minOf(width * 0.42f, 7.2f)
            val portD = 2.8f
            val doorZ = halfD + 0.06f
            if (!isEnterable) {
                // Static double steel-framed glass entrance door (for non-enterable exterior buildings)
                mb.addBox(wx(0f, doorZ), plinthH, wz(0f, doorZ), 2.8f, 2.55f, 0.22f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL)
                mb.addBox(wx(-0.62f, doorZ + 0.06f), plinthH + 0.2f, wz(-0.62f, doorZ + 0.06f), 1.0f, 2.1f, 0.16f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], yawDeg, 2f, LodTier.DETAIL)
                mb.addBox(wx(0.62f, doorZ + 0.06f), plinthH + 0.2f, wz(0.62f, doorZ + 0.06f), 1.0f, 2.1f, 0.16f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], yawDeg, 2f, LodTier.DETAIL)
            } else {
                // Open architectural doorway frame jambs & lintel (dynamic swinging double doors rendered by MilitaryBaseRenderer)
                mb.addBox(wx(-1.42f, doorZ - 0.04f), plinthH, wz(-1.42f, doorZ - 0.04f), 0.16f, 2.60f, 0.46f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1.5f, LodTier.DETAIL)
                mb.addBox(wx(1.42f, doorZ - 0.04f), plinthH, wz(1.42f, doorZ - 0.04f), 0.16f, 2.60f, 0.46f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1.5f, LodTier.DETAIL)
                mb.addBox(wx(0f, doorZ - 0.04f), plinthH + 2.54f, wz(0f, doorZ - 0.04f), 3.0f, 0.16f, 0.46f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1.5f, LodTier.DETAIL)
            }

            // Overhanging entrance canopy & support columns
            val canopyY = plinthH + 2.95f
            mb.addBox(wx(0f, halfD + portD * 0.5f), canopyY, wz(0f, halfD + portD * 0.5f), portW, 0.38f, portD, MaterialType.CONCRETE, trimColor[0], trimColor[1], trimColor[2], yawDeg, 3f, LodTier.BASE)
            mb.addBox(wx(-portW * 0.44f, halfD + portD - 0.28f), 0f, wz(-portW * 0.44f, halfD + portD - 0.28f), 0.36f, canopyY, 0.36f, MaterialType.CONCRETE, trimColor[0], trimColor[1], trimColor[2], yawDeg, 2f, LodTier.BASE)
            mb.addBox(wx(portW * 0.44f, halfD + portD - 0.28f), 0f, wz(portW * 0.44f, halfD + portD - 0.28f), 0.36f, canopyY, 0.36f, MaterialType.CONCRETE, trimColor[0], trimColor[1], trimColor[2], yawDeg, 2f, LodTier.BASE)

            // Stepped concrete entrance stairs
            mb.addStairs(
                cx = wx(0f, halfD + portD * 0.55f), bottomY = 0f, cz = wz(0f, halfD + portD * 0.55f),
                width = portW - 0.9f, totalHeight = plinthH, totalDepth = 2.0f,
                steps = 4, mat = MaterialType.CONCRETE_PAVED,
                r = Palette.CONCRETE_LIGHT[0], g = Palette.CONCRETE_LIGHT[1], b = Palette.CONCRETE_LIGHT[2],
                yawDeg = yawDeg, lod = LodTier.DETAIL
            )

            // Exterior entrance lights (emissive sconces)
            mb.addBox(wx(-1.85f, doorZ + 0.12f), plinthH + 2.15f, wz(-1.85f, doorZ + 0.12f), 0.22f, 0.36f, 0.18f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(1.85f, doorZ + 0.12f), plinthH + 2.15f, wz(1.85f, doorZ + 0.12f), 0.22f, 0.36f, 0.18f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], yawDeg, 1f, LodTier.DETAIL)

            // Building fascia sign board above canopy
            mb.addBox(wx(0f, halfD + portD + 0.04f), canopyY + 0.04f, wz(0f, halfD + portD + 0.04f), portW * 0.72f, 0.32f, 0.10f, MaterialType.METAL_PAINTED, accentColor[0], accentColor[1], accentColor[2], yawDeg, 2f, LodTier.DETAIL)
            if (isMedical) {
                // Iconic architectural Red Medical Cross emblem on clinic fascia
                mb.addBox(wx(0f, halfD + portD + 0.12f), canopyY + 0.65f, wz(0f, halfD + portD + 0.12f), 1.6f, 1.6f, 0.16f, MaterialType.CONCRETE, Palette.WHITE_MEDICAL[0], Palette.WHITE_MEDICAL[1], Palette.WHITE_MEDICAL[2], yawDeg, 2f, LodTier.DETAIL)
                mb.addBox(wx(0f, halfD + portD + 0.22f), canopyY + 1.25f, wz(0f, halfD + portD + 0.22f), 1.1f, 0.36f, 0.08f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], yawDeg, 1f, LodTier.DETAIL)
                mb.addBox(wx(0f, halfD + portD + 0.22f), canopyY + 0.88f, wz(0f, halfD + portD + 0.22f), 0.36f, 1.1f, 0.08f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], yawDeg, 1f, LodTier.DETAIL)
            }
        }

        // 9. Rooftop Mechanical Equipment (HVAC units, Stairwell Penthouse, Comms Mast)
        val hvacCount = max(1, (width / 10f).toInt())
        for (h in 0 until hvacCount) {
            val lx = -width * 0.32f + (if (hvacCount > 1) width * 0.64f * h / (hvacCount - 1) else 0f)
            val lz = -depth * 0.18f
            mb.addBox(wx(lx, lz), roofY, wz(lx, lz), 2.1f, 1.15f, 1.5f, MaterialType.METAL_PAINTED, Palette.HANGAR_STEEL[0], Palette.HANGAR_STEEL[1], Palette.HANGAR_STEEL[2], yawDeg, 2f, LodTier.DETAIL)
            // Fan shroud ring on top of HVAC
            mb.addCylinderY(wx(lx - 0.45f, lz), roofY + 1.15f, wz(lx - 0.45f, lz), 0.42f, 0.42f, 0.18f, 10, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], LodTier.DETAIL)
            mb.addCylinderY(wx(lx + 0.45f, lz), roofY + 1.15f, wz(lx + 0.45f, lz), 0.42f, 0.42f, 0.18f, 10, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], LodTier.DETAIL)
        }

        if (hasRoofPenthouse) {
            mb.addBox(wx(0f, -depth * 0.08f), roofY, wz(0f, -depth * 0.08f), width * 0.28f, 2.6f, depth * 0.36f, MaterialType.CONCRETE, wallColor[0], wallColor[1], wallColor[2], yawDeg, 3f, LodTier.BASE)
            mb.addBox(wx(0f, -depth * 0.08f), roofY + 2.6f, wz(0f, -depth * 0.08f), width * 0.28f + 0.4f, 0.3f, depth * 0.36f + 0.4f, MaterialType.CONCRETE, trimColor[0], trimColor[1], trimColor[2], yawDeg, 3f, LodTier.BASE)
            // Communications antenna lattice mast on penthouse
            mb.addCylinderY(wx(width * 0.08f, -depth * 0.08f), roofY + 2.9f, wz(width * 0.08f, -depth * 0.08f), 0.14f, 0.05f, 7.5f, 8, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], LodTier.DETAIL)
            mb.addBox(wx(width * 0.08f, -depth * 0.08f), roofY + 10.2f, wz(width * 0.08f, -depth * 0.08f), 0.28f, 0.28f, 0.28f, MaterialType.EMISSIVE_LIGHT, Palette.BEACON_RED[0], Palette.BEACON_RED[1], Palette.BEACON_RED[2], 0f, 1f, LodTier.DETAIL)
        }

        // 10. Register World-Aligned AABB Collider (only for solid non-enterable buildings)
        if (!isEnterable) {
            addRotatedCollider(colliders, cx, 0f, cz, width + 0.6f, roofY + parapetH, depth + 0.6f, yawDeg)
        }
    }

    private fun addWindowAssembly(
        mb: MeshBuilder,
        wx: Float,
        bottomY: Float,
        wz: Float,
        winW: Float,
        winH: Float,
        yawDeg: Float,
        outSign: Float
    ) {
        val rad = yawDeg * (PI / 180.0)
        val nx = sin(rad).toFloat() * outSign
        val nz = cos(rad).toFloat() * outSign

        // Dark aluminum window surround frame
        mb.addBox(
            cx = wx + nx * 0.04f, bottomY = bottomY - 0.08f, cz = wz + nz * 0.04f,
            w = winW + 0.16f, h = winH + 0.16f, d = 0.14f,
            mat = MaterialType.METAL_PAINTED,
            r = Palette.STEEL_DARK[0], g = Palette.STEEL_DARK[1], b = Palette.STEEL_DARK[2],
            yawDeg = yawDeg, uvMeters = 2f, lod = LodTier.DETAIL
        )
        // Recessed reflective glass pane
        mb.addBox(
            cx = wx + nx * 0.08f, bottomY = bottomY, cz = wz + nz * 0.08f,
            w = winW, h = winH, d = 0.08f,
            mat = MaterialType.GLASS,
            r = Palette.GLASS_TINT[0], g = Palette.GLASS_TINT[1], b = Palette.GLASS_TINT[2],
            yawDeg = yawDeg, uvMeters = 1.6f, lod = LodTier.BASE,
            bottomAo = 0.78f, topAo = 0.94f
        )
        // Protruding concrete sun-shade eyebrow over window
        mb.addBox(
            cx = wx + nx * 0.22f, bottomY = bottomY + winH + 0.06f, cz = wz + nz * 0.22f,
            w = winW + 0.28f, h = 0.12f, d = 0.42f,
            mat = MaterialType.CONCRETE,
            r = Palette.CONCRETE_LIGHT[0], g = Palette.CONCRETE_LIGHT[1], b = Palette.CONCRETE_LIGHT[2],
            yawDeg = yawDeg, uvMeters = 2f, lod = LodTier.DETAIL
        )
        // Concrete windowsill
        mb.addBox(
            cx = wx + nx * 0.12f, bottomY = bottomY - 0.14f, cz = wz + nz * 0.12f,
            w = winW + 0.24f, h = 0.10f, d = 0.24f,
            mat = MaterialType.CONCRETE,
            r = Palette.CONCRETE_LIGHT[0], g = Palette.CONCRETE_LIGHT[1], b = Palette.CONCRETE_LIGHT[2],
            yawDeg = yawDeg, uvMeters = 2f, lod = LodTier.DETAIL
        )
    }

    /**
     * Massive arched-roof military hangar (Vehicle Maintenance Hangar, Air Defense Hangar, Ballistic High-Bay Hangars).
     */
    fun addIndustrialHangar(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        cx: Float,
        cz: Float,
        width: Float,
        depth: Float,
        wallHeight: Float,
        archRise: Float,
        bayDoorCount: Int,
        yawDeg: Float = 0f,
        wallColor: FloatArray = Palette.HANGAR_STEEL,
        roofColor: FloatArray = Palette.HANGAR_ROOF,
        accentColor: FloatArray = Palette.OLIVE_DRAB,
        openFirstBay: Boolean = false
    ) {
        val rad = yawDeg * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        fun wx(lx: Float, lz: Float) = cx + lx * cosA + lz * sinA
        fun wz(lx: Float, lz: Float) = cz - lx * sinA + lz * cosA

        // Reinforced concrete apron foundation slab
        mb.addBox(cx, 0f, cz, width + 1.2f, 0.30f, depth + 1.2f, MaterialType.CONCRETE, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], yawDeg, 5f)

        // Lower reinforced concrete dado wall (2.2m high) + upper corrugated steel walls
        val dadoH = 2.2f
        mb.addBox(cx, 0.30f, cz, width, dadoH, depth, MaterialType.CONCRETE, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], yawDeg, 4f)
        mb.addBox(cx, 0.30f + dadoH, cz, width - 0.08f, wallHeight - dadoH, depth - 0.08f, MaterialType.METAL_CORRUGATED, wallColor[0], wallColor[1], wallColor[2], yawDeg, 3.5f)

        // Structural external steel I-beam ribs along both flanks
        val ribCount = max(4, (depth / 5.5f).toInt())
        for (i in 0..ribCount) {
            val lz = -depth * 0.5f + 0.6f + (depth - 1.2f) * (i.toFloat() / ribCount)
            mb.addBox(wx(width * 0.5f + 0.16f, lz), 0.3f, wz(width * 0.5f + 0.16f, lz), 0.36f, wallHeight, 0.42f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 3f, LodTier.DETAIL)
            mb.addBox(wx(-width * 0.5f - 0.16f, lz), 0.3f, wz(-width * 0.5f - 0.16f, lz), 0.36f, wallHeight, 0.42f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 3f, LodTier.DETAIL)
        }

        // High clerestory glass strip along both sides
        mb.addBox(wx(width * 0.5f + 0.02f, 0f), wallHeight - 1.45f, wz(width * 0.5f + 0.02f, 0f), 0.12f, 1.0f, depth - 3.0f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], yawDeg, 2.5f, LodTier.DETAIL)
        mb.addBox(wx(-width * 0.5f - 0.02f, 0f), wallHeight - 1.45f, wz(-width * 0.5f - 0.02f, 0f), 0.12f, 1.0f, depth - 3.0f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], yawDeg, 2.5f, LodTier.DETAIL)

        // Arched corrugated steel roof
        mb.addArchedRoof(
            cx = cx, springY = 0.30f + wallHeight, cz = cz,
            spanW = width + 0.9f, archHeight = archRise, lengthD = depth + 0.8f,
            segments = 10, mat = MaterialType.METAL_CORRUGATED,
            r = roofColor[0], g = roofColor[1], b = roofColor[2],
            yawDeg = yawDeg, lod = LodTier.BASE
        )

        // Roof ridge exhaust turbines & red aviation obstruction beacons
        val topY = 0.30f + wallHeight + archRise
        val ventCount = max(2, (depth / 9f).toInt())
        for (v in 0 until ventCount) {
            val lz = -depth * 0.35f + (if (ventCount > 1) depth * 0.7f * v / (ventCount - 1) else 0f)
            mb.addCylinderY(wx(0f, lz), topY - 0.08f, wz(0f, lz), 0.65f, 0.52f, 0.85f, 10, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], LodTier.DETAIL)
        }
        // Aviation beacons at front & rear apex
        mb.addCylinderY(wx(0f, depth * 0.45f), topY, wz(0f, depth * 0.45f), 0.08f, 0.08f, 1.2f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], LodTier.DETAIL)
        mb.addBox(wx(0f, depth * 0.45f), topY + 1.2f, wz(0f, depth * 0.45f), 0.32f, 0.32f, 0.32f, MaterialType.EMISSIVE_LIGHT, Palette.BEACON_RED[0], Palette.BEACON_RED[1], Palette.BEACON_RED[2], 0f, 1f, LodTier.DETAIL)
        mb.addCylinderY(wx(0f, -depth * 0.45f), topY, wz(0f, -depth * 0.45f), 0.08f, 0.08f, 1.2f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], LodTier.DETAIL)
        mb.addBox(wx(0f, -depth * 0.45f), topY + 1.2f, wz(0f, -depth * 0.45f), 0.32f, 0.32f, 0.32f, MaterialType.EMISSIVE_LIGHT, Palette.BEACON_RED[0], Palette.BEACON_RED[1], Palette.BEACON_RED[2], 0f, 1f, LodTier.DETAIL)

        // Front Oversized Garage / Hangar Doors
        val doorStep = (width - 2.6f) / bayDoorCount
        val doorW = doorStep - 1.4f
        val doorH = wallHeight - 1.3f
        val frontZ = depth * 0.5f + 0.08f
        for (b in 0 until bayDoorCount) {
            val lx = -width * 0.5f + 1.3f + (b + 0.5f) * doorStep
            // Heavy steel portal frame + yellow hazard jamb bumpers
            mb.addBox(wx(lx, frontZ), 0.30f, wz(lx, frontZ), doorW + 0.45f, doorH + 0.35f, 0.22f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 3f, LodTier.DETAIL)
            mb.addBox(wx(lx - doorW * 0.5f - 0.28f, frontZ + 0.2f), 0.3f, wz(lx - doorW * 0.5f - 0.28f, frontZ + 0.2f), 0.24f, 1.3f, 0.24f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(lx + doorW * 0.5f + 0.28f, frontZ + 0.2f), 0.3f, wz(lx + doorW * 0.5f + 0.28f, frontZ + 0.2f), 0.24f, 1.3f, 0.24f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], yawDeg, 1f, LodTier.DETAIL)

            val isPartiallyOpen = openFirstBay && (b % 2 == 0)
            if (isPartiallyOpen) {
                // Dark shadowed bay recess + raised sectional door panels at top
                mb.addBox(wx(lx, frontZ + 0.03f), 0.30f, wz(lx, frontZ + 0.03f), doorW - 0.1f, doorH, 0.10f, MaterialType.CONCRETE, 0.12f, 0.13f, 0.14f, yawDeg, 4f, LodTier.BASE, bottomAo = 0.35f, topAo = 0.45f)
                mb.addBox(wx(lx, frontZ + 0.10f), 0.30f + doorH * 0.62f, wz(lx, frontZ + 0.10f), doorW - 0.08f, doorH * 0.38f, 0.14f, MaterialType.METAL_CORRUGATED, accentColor[0], accentColor[1], accentColor[2], yawDeg, 2.5f, LodTier.BASE)
            } else {
                // Closed heavy ribbed blast/sectional hangar door
                mb.addBox(wx(lx, frontZ + 0.08f), 0.30f, wz(lx, frontZ + 0.08f), doorW - 0.08f, doorH, 0.14f, MaterialType.METAL_CORRUGATED, accentColor[0], accentColor[1], accentColor[2], yawDeg, 2.5f, LodTier.BASE)
            }
            // Exterior industrial floodlight above each bay door
            mb.addBox(wx(lx, frontZ + 0.38f), 0.30f + doorH + 0.55f, wz(lx, frontZ + 0.38f), 0.95f, 0.22f, 0.45f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
            mb.addBox(wx(lx, frontZ + 0.40f), 0.30f + doorH + 0.48f, wz(lx, frontZ + 0.40f), 0.78f, 0.10f, 0.32f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_COOL[0], Palette.LAMP_COOL[1], Palette.LAMP_COOL[2], yawDeg, 1f, LodTier.DETAIL)
        }

        // Front fascia unit stripe
        mb.addBox(wx(0f, frontZ + 0.04f), 0.30f + wallHeight - 0.55f, wz(0f, frontZ + 0.04f), width * 0.85f, 0.42f, 0.14f, MaterialType.METAL_PAINTED, accentColor[0], accentColor[1], accentColor[2], yawDeg, 4f, LodTier.DETAIL)

        addRotatedCollider(colliders, cx, 0f, cz, width + 0.8f, topY, depth + 0.8f, yawDeg)
    }

    data class WatchtowerSpec(
        val id: String,
        val cx: Float,
        val cz: Float,
        val yawDeg: Float,
        val deckY: Float = WATCHTOWER_DECK_Y,
        val midLandingY: Float = WATCHTOWER_MID_LANDING_Y
    ) {
        private fun toWorld(lx: Float, lz: Float): Pair<Float, Float> {
            val rad = yawDeg * (PI / 180.0)
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            return (cx + lx * cosA + lz * sinA) to (cz - lx * sinA + lz * cosA)
        }

        val guardWorldPos: Pair<Float, Float> get() = toWorld(0f, 0.92f)
        val hmgWorldPos: Pair<Float, Float> get() = toWorld(0f, 2.05f)
        val stairBottomWorldPos: Pair<Float, Float> get() = toWorld(1.05f, -2.55f)
        val midLandingEastWorldPos: Pair<Float, Float> get() = toWorld(1.05f, -7.25f)
        val midLandingWestWorldPos: Pair<Float, Float> get() = toWorld(-1.05f, -7.25f)
        val stairTopEntryWorldPos: Pair<Float, Float> get() = toWorld(-1.05f, -2.10f)
        val deckCenterWorldPos: Pair<Float, Float> get() = toWorld(0f, 0f)
    }

    const val WATCHTOWER_DECK_Y = 5.20f
    const val WATCHTOWER_MID_LANDING_Y = 2.60f
    const val WATCHTOWER_ROOF_BASE_Y = 7.95f

    /**
     * Authoritative 8 main perimeter watchtowers oriented so local +Z faces outward over the
     * perimeter wall (HMG & Guard security arc) and local -Z faces inward (accessible switchback stairs).
     */
    val PERIMETER_WATCHTOWERS: List<WatchtowerSpec> = listOf(
        WatchtowerSpec("wt_nw", -136f, -116f, yawDeg = 180f),
        WatchtowerSpec("wt_ne", 136f, -116f, yawDeg = 180f),
        WatchtowerSpec("wt_sw", -136f, 116f, yawDeg = 0f),
        WatchtowerSpec("wt_se", 136f, 116f, yawDeg = 0f),
        WatchtowerSpec("wt_north_mid", 0f, -116f, yawDeg = 180f),
        WatchtowerSpec("wt_west_mid", -136f, 0f, yawDeg = -90f),
        WatchtowerSpec("wt_east_mid", 136f, 0f, yawDeg = 90f),
        WatchtowerSpec("wt_south_mid", -46f, 116f, yawDeg = 0f)
    )

    /**
     * Complete Redesigned Military Security Watchtower (Part 9):
     * - Sturdy 4-column structural base with diagonal bracing (open ground footprint, ZERO blocking solid box)
     * - Player-accessible U-turn switchback steel staircase (Flight 1: Y=0->2.6m, Mid-Landing: Y=2.6m,
     *   Flight 2: Y=2.6->5.2m) with actual 3D steps, handrails, and non-overlapping EnterableFloorZones
     * - Elevated Armored Guard Platform (5.4m x 5.4m at Y = 5.2m, solid underside) with ballistic half-parapets
     *   and height-filtered protective railings leaving the 1.9m top stair entry opening clear
     * - Complete solid overhanging weatherproof military roof (6.4m x 6.4m, skipBottom = false), 4 floodlights,
     *   comms mast, and red aviation beacon
     * - Physically mounted Anti-Vehicle Heavy Machine Gun on bolted front parapet tripod pedestal with gun shield,
     *   heavy barrel, muzzle brake, ammo box, and twin spade grips.
     */
    fun addWatchtower(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        cx: Float,
        cz: Float,
        yawDeg: Float = 0f,
        floorZones: MutableList<EnterableFloorZone>? = null
    ) {
        val deckY = WATCHTOWER_DECK_Y          // 5.20f
        val midY = WATCHTOWER_MID_LANDING_Y    // 2.60f
        val roofY = WATCHTOWER_ROOF_BASE_Y     // 7.95f
        val legSpread = 2.35f

        val rad = yawDeg * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        fun wx(lx: Float, lz: Float): Float = cx + lx * cosA + lz * sinA
        fun wz(lx: Float, lz: Float): Float = cz - lx * sinA + lz * cosA

        // 1. Concrete Foundation Apron (flush walkable pad Y=0..0.06m covering tower legs & stair landing)
        mb.addGroundQuad(wx(0f, -2.5f), 0.04f, wz(0f, -2.5f), 6.4f, 12.2f, MaterialType.CONCRETE_PAVED, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], yawDeg, 4f)

        // 2. Four Sturdy Reinforced Concrete/Steel Corner Columns (thin individual colliders only!)
        val legOffsets = arrayOf(-legSpread to -legSpread, legSpread to -legSpread, -legSpread to legSpread, legSpread to legSpread)
        for ((ox, oz) in legOffsets) {
            val px = wx(ox, oz)
            val pz = wz(ox, oz)
            mb.addBox(px, 0f, pz, 0.54f, 0.42f, 0.54f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], yawDeg, 1.5f)
            mb.addBox(px, 0.42f, pz, 0.40f, deckY - 0.72f, 0.40f, MaterialType.CONCRETE, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], yawDeg, 2.5f)
            addRotatedCollider(colliders, px, 0f, pz, 0.44f, deckY - 0.15f, 0.44f, yawDeg)
        }
        // Perimeter steel cross-bracing beams at mid-height on West, East & South sides (leaves North stair bay wide open!)
        mb.addBox(wx(0f, legSpread), midY - 0.12f, wz(0f, legSpread), 4.7f, 0.24f, 0.22f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, skipBottom = false)
        mb.addBox(wx(-legSpread, 0f), midY - 0.12f, wz(-legSpread, 0f), 0.22f, 0.24f, 4.7f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, skipBottom = false)
        mb.addBox(wx(legSpread, 0f), midY - 0.12f, wz(legSpread, 0f), 0.22f, 0.24f, 4.7f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, skipBottom = false)

        // 3. Accessible U-Turn Switchback Steel Staircase (local -Z side, facing inward into base)
        //    - Flight 1 (East): lx = +1.05, lz = -2.85 (Y=0.0) -> -6.45 (Y=2.60) — 12 solid 3D treads
        //    - Mid-Landing:     lx in [-1.95..+1.95], lz in [-8.05..-6.45], Y = 2.60m + 2 support legs + railings
        //    - Flight 2 (West): lx = -1.05, lz = -6.45 (Y=2.60) -> -2.70 (Y=5.20) — 12 solid 3D treads
        val flightSteps = 12
        for (i in 0 until flightSteps) {
            val frac = (i + 0.5f) / flightSteps.toFloat()
            val stepY1 = frac * midY
            val stepZ1 = -2.85f - frac * 3.60f
            mb.addBox(wx(1.05f, stepZ1), stepY1 - 0.12f, wz(1.05f, stepZ1), 1.56f, 0.14f, 0.34f, MaterialType.METAL_CORRUGATED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1.5f, LodTier.DETAIL, skipBottom = false)
            // Flight 1 outer handrail posts
            if (i % 3 == 0) {
                mb.addBox(wx(1.82f, stepZ1), stepY1, wz(1.82f, stepZ1), 0.06f, 0.96f, 0.06f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
                mb.addBox(wx(0.28f, stepZ1), stepY1, wz(0.28f, stepZ1), 0.06f, 0.96f, 0.06f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
            }
            val stepY2 = midY + frac * (deckY - midY)
            val stepZ2 = -6.45f + frac * 3.75f
            mb.addBox(wx(-1.05f, stepZ2), stepY2 - 0.12f, wz(-1.05f, stepZ2), 1.56f, 0.14f, 0.36f, MaterialType.METAL_CORRUGATED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1.5f, LodTier.DETAIL, skipBottom = false)
            if (i % 3 == 0) {
                mb.addBox(wx(-1.82f, stepZ2), stepY2, wz(-1.82f, stepZ2), 0.06f, 0.96f, 0.06f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
                mb.addBox(wx(-0.28f, stepZ2), stepY2, wz(-0.28f, stepZ2), 0.06f, 0.96f, 0.06f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
            }
        }
        // Mid-Landing platform slab (Y = 2.60m, solid underside) + 4 thin steel legs + perimeter guard rail
        mb.addBox(wx(0f, -7.25f), midY - 0.22f, wz(0f, -7.25f), 3.90f, 0.22f, 1.66f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], yawDeg, 2.5f, skipBottom = false)
        for (mlx in floatArrayOf(-1.80f, 1.80f)) {
            for (mlz in floatArrayOf(-7.95f, -6.55f)) {
                val lxW = wx(mlx, mlz)
                val lzW = wz(mlx, mlz)
                mb.addBox(lxW, 0f, lzW, 0.18f, midY - 0.22f, 0.18f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
            }
        }
        // Mid-Landing outer safety rails (rear -Z, West, East)
        mb.addBox(wx(0f, -8.02f), midY + 0.95f, wz(0f, -8.02f), 3.90f, 0.08f, 0.08f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 2f, LodTier.DETAIL)
        mb.addBox(wx(-1.90f, -7.25f), midY + 0.95f, wz(-1.90f, -7.25f), 0.08f, 0.08f, 1.62f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(wx(1.90f, -7.25f), midY + 0.95f, wz(1.90f, -7.25f), 0.08f, 0.08f, 1.62f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1f, LodTier.DETAIL)
        for (postX in floatArrayOf(-1.88f, 0f, 1.88f)) {
            mb.addBox(wx(postX, -8.02f), midY, wz(postX, -8.02f), 0.07f, 0.98f, 0.07f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
        }
        // Height-filtered rear safety rail collider on mid-landing (never blocks ground walking!)
        addRotatedCollider(colliders, wx(0f, -8.12f), midY, wz(0f, -8.12f), 3.95f, 1.15f, 0.20f, yawDeg, blocksCamera = false)

        // 4. Elevated Armored Guard Platform Deck (5.4m x 5.4m, top surface at Y = 5.20m, SOLID underside!)
        mb.addBox(cx, deckY - 0.34f, cz, 5.50f, 0.34f, 5.50f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], yawDeg, 3f, skipBottom = false)
        // Non-slip steel floor plating on guard deck
        mb.addGroundQuad(cx, deckY + 0.015f, cz, 5.10f, 5.10f, MaterialType.CONCRETE_PAVED, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], yawDeg, 3f)

        // 5. Armored Half-Parapets & Protective Safety Railings around Elevated Platform
        //    (Leaves 1.90m wide stair entry opening on North edge lx in [-2.05..-0.15] completely clear!)
        val parapetH = 1.04f
        // Front (+Z outward) ballistic armor parapet
        mb.addBox(wx(0f, 2.58f), deckY, wz(0f, 2.58f), 5.36f, parapetH, 0.24f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], yawDeg, 3f, skipBottom = false)
        mb.addBox(wx(0f, 2.58f), deckY + parapetH, wz(0f, 2.58f), 5.44f, 0.08f, 0.30f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f, LodTier.DETAIL, skipBottom = false)
        addRotatedCollider(colliders, wx(0f, 2.62f), deckY, wz(0f, 2.62f), 5.40f, 1.25f, 0.28f, yawDeg, blocksCamera = false)
        // West (-X) ballistic parapet & safety rail
        mb.addBox(wx(-2.58f, 0f), deckY, wz(-2.58f, 0f), 0.24f, parapetH, 5.36f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], yawDeg, 3f, skipBottom = false)
        addRotatedCollider(colliders, wx(-2.62f, 0f), deckY, wz(-2.62f, 0f), 0.28f, 1.25f, 5.40f, yawDeg, blocksCamera = false)
        // East (+X) ballistic parapet & safety rail
        mb.addBox(wx(2.58f, 0f), deckY, wz(2.58f, 0f), 0.24f, parapetH, 5.36f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], yawDeg, 3f, skipBottom = false)
        addRotatedCollider(colliders, wx(2.62f, 0f), deckY, wz(2.62f, 0f), 0.28f, 1.25f, 5.40f, yawDeg, blocksCamera = false)
        // North (-Z) parapet + rail ONLY on East section lx in [-0.15..+2.65] (center lx=+1.25, width=2.80m)
        mb.addBox(wx(1.25f, -2.58f), deckY, wz(1.25f, -2.58f), 2.80f, parapetH, 0.24f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], yawDeg, 2f, skipBottom = false)
        addRotatedCollider(colliders, wx(1.25f, -2.62f), deckY, wz(1.25f, -2.62f), 2.80f, 1.25f, 0.28f, yawDeg, blocksCamera = false)
        // Corner & upper roof support steel posts on elevated platform (Y = 5.20..7.95m, headroom = 2.75m!)
        for ((ox, oz) in arrayOf(-2.48f to -2.48f, 2.48f to -2.48f, -2.48f to 2.48f, 2.48f to 2.48f)) {
            mb.addBox(wx(ox, oz), deckY, wz(ox, oz), 0.24f, roofY - deckY, 0.24f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 2f)
        }

        // 6. Complete Solid Overhanging Military Roof Canopy (6.4m x 6.4m, skipBottom = false on EVERY slab!)
        mb.addBox(cx, roofY - 0.04f, cz, 6.20f, 0.06f, 6.20f, MaterialType.CONCRETE, 0.82f, 0.82f, 0.78f, yawDeg, 3f, skipBottom = false)
        mb.addBox(cx, roofY, cz, 6.45f, 0.28f, 6.45f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], yawDeg, 3f, skipBottom = false)
        mb.addBox(cx, roofY + 0.28f, cz, 5.50f, 0.30f, 5.50f, MaterialType.METAL_CORRUGATED, Palette.HANGAR_ROOF[0], Palette.HANGAR_ROOF[1], Palette.HANGAR_ROOF[2], yawDeg, 3f, skipBottom = false)
        mb.addBox(cx, roofY + 0.58f, cz, 4.10f, 0.26f, 4.10f, MaterialType.METAL_CORRUGATED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], yawDeg, 2f, skipBottom = false)
        // Overhead warm guard-post ceiling lamp under solid soffit
        mb.addBox(cx, roofY - 0.12f, cz, 1.35f, 0.08f, 0.34f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], yawDeg, 1f, LodTier.DETAIL, skipBottom = false)
        // 4 Corner Perimeter Searchlights + Comms Mast & Red Aviation Beacon
        for ((ox, oz) in arrayOf(-2.85f to -2.85f, 2.85f to -2.85f, -2.85f to 2.85f, 2.85f to 2.85f)) {
            mb.addBox(wx(ox, oz), roofY - 0.18f, wz(ox, oz), 0.34f, 0.22f, 0.34f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_COOL[0], Palette.LAMP_COOL[1], Palette.LAMP_COOL[2], yawDeg, 1f, LodTier.DETAIL, skipBottom = false)
        }
        mb.addCylinderY(wx(1.1f, -1.1f), roofY + 0.84f, wz(1.1f, -1.1f), 0.07f, 0.04f, 3.0f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], LodTier.DETAIL)
        mb.addBox(wx(1.1f, -1.1f), roofY + 3.84f, wz(1.1f, -1.1f), 0.26f, 0.26f, 0.26f, MaterialType.EMISSIVE_LIGHT, Palette.BEACON_RED[0], Palette.BEACON_RED[1], Palette.BEACON_RED[2], yawDeg, 1f, LodTier.DETAIL, skipBottom = false)

        // 7. Physically Mounted Anti-Vehicle Heavy Machine Gun (HMG) on Front Parapet Pedestal (lx = 0, lz = +2.05)
        val pedX = wx(0f, 2.05f)
        val pedZ = wz(0f, 2.05f)
        // Heavy bolted steel pedestal column & base flange on deck
        mb.addCylinderY(pedX, deckY, pedZ, 0.24f, 0.24f, 0.08f, 8, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], LodTier.DETAIL)
        mb.addCylinderY(pedX, deckY + 0.08f, pedZ, 0.10f, 0.09f, 1.14f, 8, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], LodTier.DETAIL)
        // Cradle mount yoke & armored gun shield facing outward (+Z)
        mb.addBox(wx(0f, 2.05f), deckY + 1.20f, wz(0f, 2.05f), 0.34f, 0.14f, 0.28f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL, skipBottom = false)
        mb.addBox(wx(0f, 2.26f), deckY + 1.06f, wz(0f, 2.26f), 0.92f, 0.64f, 0.08f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], yawDeg, 1.5f, LodTier.DETAIL, skipBottom = false)
        // Heavy anti-vehicle receiver, top cover, cooling shroud, long barrel & perforated muzzle brake
        mb.addBox(wx(0f, 2.02f), deckY + 1.32f, wz(0f, 2.02f), 0.20f, 0.22f, 0.88f, MaterialType.METAL_PAINTED, 0.14f, 0.16f, 0.18f, yawDeg, 1f, LodTier.DETAIL, skipBottom = false)
        mb.addBox(wx(0f, 2.74f), deckY + 1.37f, wz(0f, 2.74f), 0.11f, 0.11f, 0.64f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL, skipBottom = false)
        mb.addBox(wx(0f, 3.24f), deckY + 1.39f, wz(0f, 3.24f), 0.07f, 0.07f, 0.62f, MaterialType.METAL_PAINTED, 0.12f, 0.14f, 0.16f, yawDeg, 1f, LodTier.DETAIL, skipBottom = false)
        mb.addBox(wx(0f, 3.58f), deckY + 1.37f, wz(0f, 3.58f), 0.13f, 0.11f, 0.16f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL, skipBottom = false)
        // Side-mounted olive ammunition box & twin rear spade grips
        mb.addBox(wx(-0.24f, 2.04f), deckY + 1.24f, wz(-0.24f, 2.04f), 0.22f, 0.24f, 0.34f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], yawDeg, 1f, LodTier.DETAIL, skipBottom = false)
        mb.addBox(wx(-0.12f, 1.54f), deckY + 1.34f, wz(-0.12f, 1.54f), 0.05f, 0.18f, 0.06f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(wx(0.12f, 1.54f), deckY + 1.34f, wz(0.12f, 1.54f), 0.05f, 0.18f, 0.06f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1f, LodTier.DETAIL)

        // 8. Register Non-Overlapping Walkable Floor Zones for Seamless Player Climbing (Y = 0 -> 2.6 -> 5.2m!)
        if (floorZones != null) {
            // Flight 1 (East: lz = -2.85 -> -6.45, Y = 0.0 -> 2.60) + East Mid-Landing (lz = -6.45..-8.05, Y = 2.60)
            floorZones.add(
                EnterableFloorZone(
                    buildingName = "WATCHTOWER STAIRS",
                    cx = wx(1.05f, -7.25f),
                    cz = wz(1.05f, -7.25f),
                    halfW = 0.90f,
                    halfD = 0.80f,
                    yawDeg = yawDeg,
                    floorY = midY,
                    rampDepth = 3.60f,
                    frontRampHalfWidth = 0.90f,
                    rampStartY = 0f
                )
            )
            // West Mid-Landing connector (lx in [-1.95..+0.20], lz in [-8.05..-6.45], Y = 2.60)
            floorZones.add(
                EnterableFloorZone(
                    buildingName = "WATCHTOWER LANDING",
                    cx = wx(-0.95f, -7.25f),
                    cz = wz(-0.95f, -7.25f),
                    halfW = 1.10f,
                    halfD = 0.80f,
                    yawDeg = yawDeg,
                    floorY = midY,
                    rampDepth = 0f
                )
            )
            // Flight 2 (West: lz = -6.45 -> -2.70, Y = 2.60 -> 5.20)
            floorZones.add(
                EnterableFloorZone(
                    buildingName = "WATCHTOWER STAIRS",
                    cx = wx(-1.05f, -2.55f),
                    cz = wz(-1.05f, -2.55f),
                    halfW = 0.90f,
                    halfD = 0.15f,
                    yawDeg = yawDeg + 180f,
                    floorY = deckY,
                    rampDepth = 3.75f,
                    frontRampHalfWidth = 0.90f,
                    rampStartY = midY
                )
            )
            // Elevated Guard Platform Deck (5.4m x 5.4m, Y = 5.20m)
            floorZones.add(
                EnterableFloorZone(
                    buildingName = "WATCHTOWER",
                    cx = cx,
                    cz = cz,
                    halfW = 2.68f,
                    halfD = 2.68f,
                    yawDeg = yawDeg,
                    floorY = deckY,
                    rampDepth = 0f
                )
            )
        }
    }

    /**
     * Reinforced concrete military perimeter blast wall with rhythmic buttress pilasters,
     * coping cap, and angled security fence/razor-wire crown.
     */
    fun addPerimeterWallSegment(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        x1: Float, z1: Float,
        x2: Float, z2: Float,
        wallHeight: Float = 4.2f
    ) {
        val dx = x2 - x1
        val dz = z2 - z1
        val len = hypot(dx, dz)
        if (len < 0.5f) return
        val cx = (x1 + x2) * 0.5f
        val cz = (z1 + z2) * 0.5f
        val yawDeg = (atan2(-dz.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat()

        // Concrete base curb
        mb.addBox(cx, 0f, cz, len, 0.55f, 0.95f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], yawDeg, 4f)
        // Main blast wall
        mb.addBox(cx, 0.55f, cz, len, wallHeight - 0.55f, 0.58f, MaterialType.CONCRETE, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], yawDeg, 4.5f)
        // Top concrete coping cap
        mb.addBox(cx, wallHeight, cz, len, 0.22f, 0.78f, MaterialType.CONCRETE, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], yawDeg, 4f, LodTier.DETAIL)

        // Vertical pilasters + wire fence outriggers every 10 meters
        val pilasterCount = max(2, (len / 10f).toInt())
        val ux = dx / len
        val uz = dz / len
        for (i in 0..pilasterCount) {
            val t = i.toFloat() / pilasterCount
            val px = x1 + ux * len * t
            val pz = z1 + uz * len * t
            mb.addBox(px, 0f, pz, 0.75f, wallHeight + 0.28f, 0.96f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], yawDeg, 3f, LodTier.DETAIL)
            // Steel wire post rising 1.1m above wall
            mb.addBox(px, wallHeight + 0.22f, pz, 0.12f, 1.1f, 0.12f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 1f, LodTier.DETAIL)
        }
        // Horizontal security wire rails
        mb.addBox(cx, wallHeight + 0.65f, cz, len, 0.08f, 0.08f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 4f, LodTier.DETAIL)
        mb.addBox(cx, wallHeight + 1.12f, cz, len, 0.08f, 0.08f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 4f, LodTier.DETAIL)

        addRotatedCollider(colliders, cx, 0f, cz, len, wallHeight + 0.5f, 1.1f, yawDeg)
    }

    /**
     * Sub-compound security fence (for Air Defense, Ballistic Missile, and Fuel/Utility zones).
     */
    fun addSecurityFence(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        x1: Float, z1: Float,
        x2: Float, z2: Float,
        height: Float = 3.0f
    ) {
        val dx = x2 - x1
        val dz = z2 - z1
        val len = hypot(dx, dz)
        if (len < 0.5f) return
        val cx = (x1 + x2) * 0.5f
        val cz = (z1 + z2) * 0.5f
        val yawDeg = (atan2(-dz.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat()

        // Concrete curb base
        mb.addBox(cx, 0f, cz, len, 0.35f, 0.36f, MaterialType.CONCRETE, Palette.CONCRETE_DARK[0], Palette.CONCRETE_DARK[1], Palette.CONCRETE_DARK[2], yawDeg, 4f, LodTier.DETAIL)
        // Top, mid, and bottom galvanized steel rails
        mb.addBox(cx, height - 0.12f, cz, len, 0.09f, 0.09f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 4f, LodTier.DETAIL)
        mb.addBox(cx, height * 0.52f, cz, len, 0.07f, 0.07f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], yawDeg, 4f, LodTier.DETAIL)
        // Semi-solid security mesh panel look (thin dark steel grille strip)
        mb.addBox(cx, 0.35f, cz, len, height - 0.45f, 0.05f, MaterialType.METAL_CORRUGATED, 0.28f, 0.32f, 0.30f, yawDeg, 2f, LodTier.DETAIL)

        val posts = max(2, (len / 4.5f).toInt())
        val ux = dx / len
        val uz = dz / len
        for (i in 0..posts) {
            val t = i.toFloat() / posts
            val px = x1 + ux * len * t
            val pz = z1 + uz * len * t
            mb.addBox(px, 0.35f, pz, 0.14f, height + 0.1f, 0.14f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], yawDeg, 1f, LodTier.DETAIL)
        }
        addRotatedCollider(colliders, cx, 0f, cz, len, height, 0.6f, yawDeg, blocksCamera = false)
    }

    fun addStreetlight(
        mb: MeshBuilder,
        x: Float,
        z: Float,
        armYawDeg: Float,
        height: Float = 7.6f
    ) {
        val rad = armYawDeg * (PI / 180.0)
        val ax = sin(rad).toFloat()
        val az = cos(rad).toFloat()

        // Concrete pedestal base
        mb.addCylinderY(x, 0f, z, 0.26f, 0.22f, 0.55f, 8, MaterialType.CONCRETE, Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2], LodTier.DETAIL)
        // Tapered galvanized steel pole
        mb.addCylinderY(x, 0.55f, z, 0.11f, 0.07f, height - 0.55f, 8, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], LodTier.DETAIL)
        // Cantilever arm
        mb.addBox(x + ax * 0.95f, height - 0.12f, z + az * 0.95f, 0.12f, 0.12f, 1.9f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], armYawDeg, 1f, LodTier.DETAIL)
        // Luminaire hood + glowing LED lens
        mb.addBox(x + ax * 1.75f, height - 0.18f, z + az * 1.75f, 0.42f, 0.14f, 0.72f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], armYawDeg, 1f, LodTier.DETAIL)
        mb.addBox(x + ax * 1.75f, height - 0.24f, z + az * 1.75f, 0.34f, 0.08f, 0.56f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2], armYawDeg, 1f, LodTier.DETAIL)
    }

    fun addJerseyBarrier(
        mb: MeshBuilder,
        colliders: MutableList<AABB>,
        x: Float,
        z: Float,
        yawDeg: Float = 0f,
        length: Float = 3.2f,
        striped: Boolean = false
    ) {
        val c = if (striped) Palette.MARKING_WHITE else Palette.CONCRETE_MID
        mb.addBox(x, 0f, z, length, 0.36f, 0.72f, MaterialType.CONCRETE, c[0], c[1], c[2], yawDeg, 2f, LodTier.DETAIL)
        mb.addBox(x, 0.36f, z, length, 0.62f, 0.34f, MaterialType.CONCRETE, c[0], c[1], c[2], yawDeg, 2f, LodTier.DETAIL)
        if (striped) {
            mb.addBox(x, 0.66f, z, length * 0.42f, 0.24f, 0.38f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], yawDeg, 1f, LodTier.DETAIL)
        }
        addRotatedCollider(colliders, x, 0f, z, length, 1.0f, 0.8f, yawDeg, blocksCamera = false)
    }

    fun addBollard(mb: MeshBuilder, x: Float, z: Float) {
        mb.addCylinderY(x, 0f, z, 0.14f, 0.14f, 0.92f, 8, MaterialType.METAL_PAINTED, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], LodTier.DETAIL)
        mb.addCylinderY(x, 0.66f, z, 0.15f, 0.15f, 0.16f, 8, MaterialType.MARKING_PAINT, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], LodTier.DETAIL)
    }

    fun addTree(mb: MeshBuilder, x: Float, z: Float, scale: Float = 1.0f, cypress: Boolean = false) {
        // Planter curb or dirt circle + trunk + layered foliage canopy
        mb.addCylinderY(x, 0f, z, 0.22f * scale, 0.14f * scale, 2.2f * scale, 7, MaterialType.WOOD_TRAINING, Palette.TREE_TRUNK[0], Palette.TREE_TRUNK[1], Palette.TREE_TRUNK[2], LodTier.DETAIL)
        if (cypress) {
            mb.addDome(x, 1.3f * scale, z, 1.15f * scale, 4.4f * scale, 1.15f * scale, 6, 8, MaterialType.FOLIAGE, Palette.TREE_FOLIAGE[0], Palette.TREE_FOLIAGE[1], Palette.TREE_FOLIAGE[2], LodTier.DETAIL, fullSphere = false)
        } else {
            mb.addDome(x, 2.5f * scale, z, 2.1f * scale, 1.7f * scale, 2.1f * scale, 5, 8, MaterialType.FOLIAGE, Palette.TREE_FOLIAGE[0], Palette.TREE_FOLIAGE[1], Palette.TREE_FOLIAGE[2], LodTier.DETAIL, fullSphere = true)
            mb.addDome(x + 0.7f * scale, 2.9f * scale, z + 0.5f * scale, 1.4f * scale, 1.2f * scale, 1.4f * scale, 4, 7, MaterialType.FOLIAGE, Palette.TREE_FOLIAGE[0] * 1.1f, Palette.TREE_FOLIAGE[1] * 1.1f, Palette.TREE_FOLIAGE[2] * 1.05f, LodTier.DETAIL, fullSphere = true)
        }
    }

    fun addRoadSign(mb: MeshBuilder, x: Float, z: Float, yawDeg: Float, accent: FloatArray = Palette.OLIVE_DRAB) {
        mb.addCylinderY(x, 0f, z, 0.06f, 0.06f, 2.7f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], LodTier.DETAIL)
        mb.addBox(x, 2.2f, z, 1.6f, 0.75f, 0.08f, MaterialType.METAL_PAINTED, accent[0], accent[1], accent[2], yawDeg, 1.5f, LodTier.DETAIL)
        mb.addBox(x, 2.38f, z, 1.32f, 0.14f, 0.10f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], yawDeg, 1f, LodTier.DETAIL)
        mb.addBox(x, 2.16f, z, 0.96f, 0.10f, 0.10f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], yawDeg, 1f, LodTier.DETAIL)
    }

    fun addRotatedCollider(
        colliders: MutableList<AABB>,
        cx: Float,
        bottomY: Float,
        cz: Float,
        w: Float,
        h: Float,
        d: Float,
        yawDeg: Float,
        blocksCamera: Boolean = true
    ) {
        val rad = yawDeg * (PI / 180.0)
        val c = kotlin.math.abs(cos(rad).toFloat())
        val s = kotlin.math.abs(sin(rad).toFloat())
        val ex = (w * 0.5f) * c + (d * 0.5f) * s
        val ez = (w * 0.5f) * s + (d * 0.5f) * c
        colliders.add(AABB(cx - ex, bottomY, cz - ez, cx + ex, bottomY + h, cz + ez, blocksCamera))
    }
}
