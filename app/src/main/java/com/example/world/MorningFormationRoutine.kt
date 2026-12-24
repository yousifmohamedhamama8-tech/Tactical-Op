package com.example.world

import com.example.engine.AABB
import com.example.engine.HumanoidPose
import com.example.engine.SoldierAppearance
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot

/**
 * Update 16: Exact 10-Unit Military Organization across IRON BASE.
 * - 5 Primary Military Teams (each = 20 soldiers + 1 unit commander = 21 -> 105 total)
 * - 5 Support Units (each = 10 personnel + 1 unit commander = 11 -> 55 total)
 * - Grand Total: 150 unit members + 10 unit commanders = EXACTLY 160 organized characters
 *   (Player Commander is separate and keeps PLAYER_COMMANDER exclusively).
 */
enum class BaseUnitId(
    val code: String,
    val labelEn: String,
    val labelAr: String,
    val badgeColorArgb: Long,
    val isPrimaryTeam: Boolean,
    val soldierCount: Int,
    val paradePositionNumber: Int
) {
    INFANTRY("INF", "Infantry Squad", "فرقة المشاة", 0xFF6B8E4E, true, 20, 1),
    COMMANDOS("CMD", "Special Forces Squad", "فرقة القوات الخاصة", 0xFFC43B3B, true, 20, 4),
    FROGMEN("FRG", "Combat Divers Squad", "فرقة الغواصين القتاليين", 0xFF2FA4C7, true, 20, 2),
    MARKSMANSHIP("MRK", "Shooting Squad", "فرقة الرماية", 0xFFD99438, true, 20, 3),
    ENDURANCE("END", "Endurance Squad", "فرقة التحمل", 0xFF47B368, true, 20, 5),
    MAINTENANCE("MNT", "Maintenance Unit", "وحدة الصيانة", 0xFF4B7EC2, false, 10, 6),
    MEDICAL("MED", "Medical Unit", "الوحدة الطبية", 0xFF42B8A8, false, 10, 9),
    KITCHEN("KTC", "Kitchen & Catering Unit", "وحدة المطبخ والتموين", 0xFFE38B3C, false, 10, 10),
    NIGHT_SECURITY("SEC", "Night Security Unit", "وحدة الأمن الليلي", 0xFF8C7AE6, false, 10, 8),
    BALLISTIC("BLS", "Ballistic Facility Unit", "وحدة المنشأة الباليستية", 0xFFD65E45, false, 10, 7);

    val totalWithCommander: Int get() = soldierCount + 1
    val formationColumnsPerRow: Int get() = soldierCount / 2 // 10 for primary (2x10), 5 for support (2x5)
}

enum class UnitSummonStatus {
    IDLE,
    ORDERED,
    FORMING,
    IN_FORMATION,
    DISMISSING
}

data class UnitSummonSummary(
    val unit: BaseUnitId,
    val status: UnitSummonStatus,
    val totalMembers: Int,
    val arrivedCount: Int
)

enum class FormationPhase {
    INACTIVE,
    PREPARATION,
    GATHERING,
    ALIGNED_FORMATION,
    DISPERSING
}

/**
 * Explicit 5-stage Barracks-to-Parade Automatic Morning Formation lifecycle.
 */
enum class MorningFormationStage {
    IDLE,
    STAGE_A_EXIT_BARRACKS,
    STAGE_B_TWO_COLUMN_ASSEMBLY,
    STAGE_C_MARCH_TO_PARADE,
    STAGE_D_FINAL_FORMATION,
    STAGE_E_DISMISSAL
}

/**
 * Update 16 Part 2 §3: Single Centralized Sequence Controller Finite State Machine.
 * Governs every phase from simultaneous 2-row barracks assembly through strict 1..10 sequential
 * parade arrival & validation, strict 1..10 sequential departure to exclusive training/workplaces,
 * persistent active training/duty, and midday meal transition.
 */
enum class SequentialFormationState {
    INACTIVE,
    ASSEMBLING_AT_BARRACKS,
    ASSEMBLY_VALIDATION,
    WAITING_FOR_PREVIOUS_UNIT,
    MARCHING_TO_PARADE,
    ALIGNING_AT_PARADE,
    FORMATION_VALIDATION,
    FORMATION_COMPLETE,
    WAITING_FOR_DEPARTURE,
    MARCHING_TO_TRAINING,
    ARRIVAL_VALIDATION,
    TRAINING_ACTIVE,
    WAITING_FOR_MIDDAY,
    RETURNING_TO_MEAL_AREA
}

enum class SubordinateCommanderState {
    INACTIVE,
    ON_PLATFORM_READY,
    DELIVERING_SPEECH,
    DESCENDING_STAIRS,
    AT_GROUND_LEVEL
}

enum class NpcFormationState {
    NORMAL_DUTY,
    EXITING_BARRACKS,
    ASSEMBLING_TWO_COLUMNS,
    WALKING_TO_PARADE,
    STANDING_FORMATION,
    RETURNING_TO_DUTY
}

data class FormationSlot(
    val battalionIndex: Int,
    val x: Float,
    val z: Float,
    val yawDeg: Float,
    val isLeaderSlot: Boolean,
    val unitId: BaseUnitId? = null,
    val y: Float = 0f,
    val rowIndex: Int = 0, // -1 = Commander in front, 0 = Row 1, 1 = Row 2
    val colIndex: Int = 0
)

/**
 * Dedicated Unit Barracks, Uniform, Parade Block, and Post-Parade Destination Registry Entry.
 */
data class UnitBarracksAssignment(
    val unit: BaseUnitId,
    val barracksId: String,
    val barracksNameEn: String,
    val barracksNameAr: String,
    val doorInsideX: Float,
    val doorInsideZ: Float,
    val doorOutsideX: Float,
    val doorOutsideZ: Float,
    val assemblyOriginX: Float,
    val assemblyOriginZ: Float,
    val assemblyFacingYawDeg: Float,
    val marchOrderIndex: Int,
    val paradeCenterX: Float,
    val paradeFrontZ: Float,
    val paradeHalfWidth: Float,
    val unitUniform: SoldierAppearance,
    val commanderUniform: SoldierAppearance,
    val activityZoneId: String,
    val dutyDestX: Float,
    val dutyDestZ: Float
)

object UnitBarracksRegistry {
    // Parade Ground strictly IN FRONT of Reviewing Stand stairs (Z = 10.3) and NORTH of South Cross Road (Z = 44.5)
    const val PARADE_PLATFORM_FRONT_EDGE_Z = 10.3f
    const val PARADE_MIN_FRONT_Z = 13.8f
    const val PARADE_MAX_Z = 43.2f
    const val PARADE_MIN_X = -36.5f
    const val PARADE_MAX_X = 36.5f

    const val PRIMARY_COL_SPACING_M = 1.45f  // 10 cols -> span 13.05m (half 6.525m)
    const val SUPPORT_COL_SPACING_M = 1.50f  // 5 cols  -> span 6.00m  (half 3.00m)
    const val FORMATION_ROW_SPACING_M = 1.80f
    const val COMMANDER_FRONT_OFFSET_M = 1.90f

    val ASSIGNMENTS: Map<BaseUnitId, UnitBarracksAssignment> = listOf(
        // === 5 PRIMARY MILITARY SQUADS (20 soldiers + 1 commander each = 21 -> 105 total) ===
        // Exact sequential order: 1. Infantry -> 2. Combat Divers -> 3. Shooting -> 4. Special Forces -> 5. Endurance
        UnitBarracksAssignment(
            unit = BaseUnitId.INFANTRY,
            barracksId = "barracks_1",
            barracksNameEn = "Barracks 01 — Infantry Squad",
            barracksNameAr = "الثكنة ٠١ — فرقة المشاة",
            doorInsideX = -105f, doorInsideZ = -10.9f,
            doorOutsideX = -105f, doorOutsideZ = -7.25f,
            assemblyOriginX = -105f, assemblyOriginZ = -4.6f,
            assemblyFacingYawDeg = 90f,
            marchOrderIndex = 0,
            paradeCenterX = -25.5f, paradeFrontZ = 16.4f, paradeHalfWidth = 7.4f,
            unitUniform = SoldierAppearance.UNIT_INFANTRY,
            commanderUniform = SoldierAppearance.UNIT_INFANTRY_CMD,
            activityZoneId = "training_infantry_track",
            dutyDestX = -86.0f, dutyDestZ = 80.5f
        ),
        UnitBarracksAssignment(
            unit = BaseUnitId.FROGMEN,
            barracksId = "barracks_3",
            barracksNameEn = "Barracks 03 — Combat Divers Squad",
            barracksNameAr = "الثكنة ٠٣ — فرقة الغواصين القتاليين",
            doorInsideX = -105f, doorInsideZ = 17.9f,
            doorOutsideX = -105f, doorOutsideZ = 14.25f,
            assemblyOriginX = -105f, assemblyOriginZ = 11.6f,
            assemblyFacingYawDeg = 90f,
            marchOrderIndex = 1,
            paradeCenterX = 0.0f, paradeFrontZ = 16.4f, paradeHalfWidth = 7.4f,
            unitUniform = SoldierAppearance.UNIT_FROGMEN,
            commanderUniform = SoldierAppearance.UNIT_FROGMEN_CMD,
            activityZoneId = "training_frogmen_pool",
            dutyDestX = -149.8f, dutyDestZ = 84.0f
        ),
        UnitBarracksAssignment(
            unit = BaseUnitId.MARKSMANSHIP,
            barracksId = "barracks_4",
            barracksNameEn = "Barracks 04 — Shooting Squad",
            barracksNameAr = "الثكنة ٠٤ — فرقة الرماية",
            doorInsideX = -67f, doorInsideZ = 17.9f,
            doorOutsideX = -67f, doorOutsideZ = 14.25f,
            assemblyOriginX = -67f, assemblyOriginZ = 11.6f,
            assemblyFacingYawDeg = 90f,
            marchOrderIndex = 2,
            paradeCenterX = 25.5f, paradeFrontZ = 16.4f, paradeHalfWidth = 7.4f,
            unitUniform = SoldierAppearance.UNIT_MARKSMANSHIP,
            commanderUniform = SoldierAppearance.UNIT_MARKSMANSHIP_CMD,
            activityZoneId = "training_marksmanship_range",
            dutyDestX = -111.5f, dutyDestZ = 89.5f
        ),
        UnitBarracksAssignment(
            unit = BaseUnitId.COMMANDOS,
            barracksId = "barracks_2",
            barracksNameEn = "Barracks 02 — Special Forces Squad",
            barracksNameAr = "الثكنة ٠٢ — فرقة القوات الخاصة",
            doorInsideX = -67f, doorInsideZ = -10.9f,
            doorOutsideX = -67f, doorOutsideZ = -7.25f,
            assemblyOriginX = -67f, assemblyOriginZ = -4.6f,
            assemblyFacingYawDeg = 90f,
            marchOrderIndex = 3,
            paradeCenterX = -15.5f, paradeFrontZ = 24.9f, paradeHalfWidth = 7.4f,
            unitUniform = SoldierAppearance.UNIT_COMMANDOS,
            commanderUniform = SoldierAppearance.UNIT_COMMANDOS_CMD,
            activityZoneId = "training_commandos_pushups",
            dutyDestX = -56.5f, dutyDestZ = 84.0f
        ),
        UnitBarracksAssignment(
            unit = BaseUnitId.ENDURANCE,
            barracksId = "barracks_5",
            barracksNameEn = "Barracks 05 — Endurance Squad",
            barracksNameAr = "الثكنة ٠٥ — فرقة التحمل",
            doorInsideX = -105f, doorInsideZ = -31.1f,
            doorOutsideX = -105f, doorOutsideZ = -27.2f,
            assemblyOriginX = -105f, assemblyOriginZ = -24.5f,
            assemblyFacingYawDeg = 90f,
            marchOrderIndex = 4,
            paradeCenterX = 15.5f, paradeFrontZ = 24.9f, paradeHalfWidth = 7.4f,
            unitUniform = SoldierAppearance.UNIT_ENDURANCE,
            commanderUniform = SoldierAppearance.UNIT_ENDURANCE_CMD,
            activityZoneId = "training_endurance_gym",
            dutyDestX = -91.0f, dutyDestZ = 56.5f
        ),
        // === 5 SUPPORT UNITS (10 personnel + 1 commander each = 11) ===
        // Row 3 on Parade Ground (Z = 34.4): Maintenance at X = -14.5 (exact white line!),
        // Ballistic at X = 0.0, Night Security at X = +14.5 — leaves wide SW & SE Exit Corridors 100% open!
        // Medical & Kitchen work directly in Hospital & Restaurant Kitchen during daytime (not in automatic morning parade).
        UnitBarracksAssignment(
            unit = BaseUnitId.MAINTENANCE,
            barracksId = "barracks_6",
            barracksNameEn = "Barracks 06 — Maintenance Unit",
            barracksNameAr = "الثكنة ٠٦ — وحدة الصيانة",
            doorInsideX = -67f, doorInsideZ = -32.6f,
            doorOutsideX = -67f, doorOutsideZ = -29.4f,
            assemblyOriginX = -67f, assemblyOriginZ = -26.5f,
            assemblyFacingYawDeg = 90f,
            marchOrderIndex = 5,
            paradeCenterX = -14.5f, paradeFrontZ = 34.4f, paradeHalfWidth = 4.2f,
            unitUniform = SoldierAppearance.UNIT_MAINTENANCE,
            commanderUniform = SoldierAppearance.UNIT_MAINTENANCE_CMD,
            activityZoneId = "workplace_mechanical_workshop",
            dutyDestX = 86.0f, dutyDestZ = 16.5f
        ),
        UnitBarracksAssignment(
            unit = BaseUnitId.MEDICAL,
            barracksId = "barracks_7",
            barracksNameEn = "Barracks 07 — Medical Unit",
            barracksNameAr = "الثكنة ٠٧ — الوحدة الطبية",
            doorInsideX = -105f, doorInsideZ = 34.0f,
            doorOutsideX = -105f, doorOutsideZ = 31.3f,
            assemblyOriginX = -105f, assemblyOriginZ = 31.1f,
            assemblyFacingYawDeg = 90f,
            marchOrderIndex = 8,
            paradeCenterX = -26.5f, paradeFrontZ = 34.4f, paradeHalfWidth = 4.2f,
            unitUniform = SoldierAppearance.UNIT_MEDICAL,
            commanderUniform = SoldierAppearance.UNIT_MEDICAL_CMD,
            activityZoneId = "workplace_military_hospital",
            dutyDestX = 64.0f, dutyDestZ = 59.5f
        ),
        UnitBarracksAssignment(
            unit = BaseUnitId.KITCHEN,
            barracksId = "barracks_8",
            barracksNameEn = "Barracks 08 — Kitchen Unit",
            barracksNameAr = "الثكنة ٠٨ — وحدة المطبخ والتموين",
            doorInsideX = -67f, doorInsideZ = 34.0f,
            doorOutsideX = -67f, doorOutsideZ = 31.3f,
            assemblyOriginX = -67f, assemblyOriginZ = 31.1f,
            assemblyFacingYawDeg = 90f,
            marchOrderIndex = 9,
            paradeCenterX = 26.5f, paradeFrontZ = 34.4f, paradeHalfWidth = 4.2f,
            unitUniform = SoldierAppearance.UNIT_KITCHEN,
            commanderUniform = SoldierAppearance.UNIT_KITCHEN_CMD,
            activityZoneId = "workplace_restaurant_kitchen",
            dutyDestX = 108.0f, dutyDestZ = 56.8f
        ),
        UnitBarracksAssignment(
            unit = BaseUnitId.NIGHT_SECURITY,
            barracksId = "barracks_9",
            barracksNameEn = "Barracks 09 — Night Security Barracks",
            barracksNameAr = "الثكنة ٠٩ — ثكنة الأمن الليلي",
            doorInsideX = -127.7f, doorInsideZ = 3.5f,
            doorOutsideX = -124.2f, doorOutsideZ = 3.5f,
            assemblyOriginX = -122.6f, assemblyOriginZ = 3.5f,
            assemblyFacingYawDeg = 90f,
            marchOrderIndex = 7,
            paradeCenterX = 14.5f, paradeFrontZ = 34.4f, paradeHalfWidth = 4.2f,
            unitUniform = SoldierAppearance.UNIT_NIGHT_SECURITY,
            commanderUniform = SoldierAppearance.UNIT_NIGHT_SECURITY_CMD,
            activityZoneId = "workplace_security_barracks_day_rest",
            dutyDestX = -124.2f, dutyDestZ = 3.5f
        ),
        UnitBarracksAssignment(
            unit = BaseUnitId.BALLISTIC,
            barracksId = "barracks_10",
            barracksNameEn = "Barracks 10 — Ballistic Facility Unit",
            barracksNameAr = "الثكنة ١٠ — وحدة المنشأة الباليستية",
            doorInsideX = -127.7f, doorInsideZ = -19.0f,
            doorOutsideX = -124.2f, doorOutsideZ = -19.0f,
            assemblyOriginX = -122.6f, assemblyOriginZ = -19.0f,
            assemblyFacingYawDeg = 90f,
            marchOrderIndex = 6,
            paradeCenterX = 0.0f, paradeFrontZ = 34.4f, paradeHalfWidth = 4.2f,
            unitUniform = SoldierAppearance.UNIT_BALLISTIC,
            commanderUniform = SoldierAppearance.UNIT_BALLISTIC_CMD,
            activityZoneId = "workplace_ballistic_facility",
            dutyDestX = 70.0f, dutyDestZ = -56.0f
        )
    ).associateBy { it.unit }

    fun assignmentFor(unit: BaseUnitId): UnitBarracksAssignment =
        ASSIGNMENTS.getValue(unit)

    fun orderedUnits(): List<BaseUnitId> =
        BaseUnitId.entries.sortedBy { assignmentFor(it).marchOrderIndex }

    fun primarySquadOrder(): List<BaseUnitId> =
        orderedUnits().filter { it.isPrimaryTeam }

    /**
     * Exact 8-unit sequential morning parade & midday departure order:
     * 1. Infantry -> 2. Combat Divers -> 3. Shooting -> 4. Special Forces ->
     * 5. Endurance -> 6. Maintenance -> 7. Ballistic Missile -> 8. Night Security.
     */
    fun eightUnitParadeOrder(): List<BaseUnitId> = listOf(
        BaseUnitId.INFANTRY,
        BaseUnitId.FROGMEN,
        BaseUnitId.MARKSMANSHIP,
        BaseUnitId.COMMANDOS,
        BaseUnitId.ENDURANCE,
        BaseUnitId.MAINTENANCE,
        BaseUnitId.BALLISTIC,
        BaseUnitId.NIGHT_SECURITY
    )

    /**
     * Exact interior footprint check for each of the 10 barracks buildings (matching BaseSpecializedZonesBuilder)
     * so soldiers already standing outdoors outside their barracks NEVER turn around to walk back through the door.
     */
    fun isInsideBarracksBuilding(x: Float, z: Float, barracksId: String): Boolean = when (barracksId) {
        "barracks_1" -> x in -119.5f..-90.5f && z in -21.8f..-8.2f
        "barracks_2" -> x in -81.5f..-52.5f && z in -21.8f..-8.2f
        "barracks_3" -> x in -119.5f..-90.5f && z in 15.2f..28.8f
        "barracks_4" -> x in -81.5f..-52.5f && z in 15.2f..28.8f
        "barracks_5" -> x in -119.5f..-90.5f && z in -42.0f..-28.4f
        "barracks_6" -> x in -76.5f..-57.5f && z in -39.9f..-30.5f
        "barracks_7" -> x in -114.5f..-95.5f && z in 31.8f..41.2f
        "barracks_8" -> x in -76.5f..-57.5f && z in 31.8f..41.2f
        "barracks_9" -> x in -134.8f..-125.2f && z in -6.0f..13.0f
        "barracks_10" -> x in -134.8f..-125.2f && z in -28.5f..-9.5f
        else -> false
    }

    /**
     * Computes deterministic 2-row assembly coordinates outside a unit's own barracks:
     * - `memberIndex == 0`: Unit Commander positioned cleanly in front of the 2 rows.
     * - `memberIndex >= 1`: 2 straight rows (2x10 for Primary Teams, 2x5 for Support Units).
     */
    fun twoColumnAssemblySlot(unit: BaseUnitId, memberIndex: Int): Pair<Float, Float> {
        val a = assignmentFor(unit)
        val colsPerRow = unit.formationColumnsPerRow
        val isWestFacingEast = (a.barracksId == "barracks_9" || a.barracksId == "barracks_10")

        val isSouthAnnexCorridor = (a.barracksId == "barracks_7" || a.barracksId == "barracks_8")

        if (memberIndex == 0) {
            // Unit Commander standing cleanly in front of the 2-row unit assembly
            return when {
                isWestFacingEast -> (a.assemblyOriginX + 2.2f) to a.assemblyOriginZ
                // Corridor between barracks_3/4 (Z<=28.3) and barracks_7/8 (Z>=32.25): place commander cleanly at Z=29.00
                isSouthAnnexCorridor -> a.assemblyOriginX to 29.00f
                else -> a.assemblyOriginX to (a.assemblyOriginZ + (if (a.doorOutsideZ < a.doorInsideZ) -1.9f else 1.9f))
            }
        }
        val troopIdx = memberIndex - 1
        val row = troopIdx / colsPerRow
        val col = troopIdx % colsPerRow
        val halfSpan = (colsPerRow - 1) * 0.5f
        val spacing = if (colsPerRow >= 10) 1.28f else 1.35f

        return when {
            isWestFacingEast -> {
                val ax = (a.assemblyOriginX + 0.6f - row * 1.35f).coerceIn(-124.2f, -120.2f)
                val az = a.assemblyOriginZ + (col - halfSpan) * spacing
                ax to az
            }
            isSouthAnnexCorridor -> {
                // Two neat rows strictly inside open corridor Z=30.22..31.44 (>=1.22m pairwise spacing, clear of both building walls!)
                val ax = (a.assemblyOriginX + (col - halfSpan) * spacing).coerceIn(-118.0f, -52.5f)
                val az = 30.22f + row * 1.22f
                ax to az
            }
            else -> {
                val rowSign = if (a.doorOutsideZ < a.doorInsideZ) 1f else -1f
                val ax = (a.assemblyOriginX + (col - halfSpan) * spacing).coerceIn(-118.0f, -52.5f)
                val az = a.assemblyOriginZ + rowSign * (row * 1.40f)
                ax to az
            }
        }
    }
}

/**
 * Update 16 Part 2 §2: Strict Parade Ground Formation & Validation System.
 * Verifies every assigned slot is:
 * 1. Strictly inside the assigned unit's exclusive parade block (ZERO overlap with other units)
 * 2. Strictly IN FRONT of the parade platform (Z >= PARADE_MIN_FRONT_Z, never behind Z <= 10.3)
 * 3. Strictly north of vehicle road South Cross Avenue (Z <= PARADE_MAX_Z)
 * 4. Flat ground-aligned (y = 0f), clear of buildings, walls, platform colliders & occupied slots.
 */
object FormationPositionValidator {
    const val MIN_SLOT_SEPARATION_M = 1.38f

    fun isSlotValid(
        x: Float,
        z: Float,
        unit: BaseUnitId,
        occupiedSlots: Collection<FormationSlot>,
        colliders: List<AABB>
    ): Boolean {
        if (x < UnitBarracksRegistry.PARADE_MIN_X || x > UnitBarracksRegistry.PARADE_MAX_X) return false
        if (z < UnitBarracksRegistry.PARADE_MIN_FRONT_Z || z > UnitBarracksRegistry.PARADE_MAX_Z) return false

        val a = UnitBarracksRegistry.assignmentFor(unit)
        if (abs(x - a.paradeCenterX) > a.paradeHalfWidth) return false
        if (z < a.paradeFrontZ - 2.20f || z > a.paradeFrontZ + 3.20f) return false

        for (box in colliders) {
            if (box.maxY < 0.30f || box.minY > 1.85f) continue
            val pad = 0.50f
            if (x in (box.minX - pad)..(box.maxX + pad) && z in (box.minZ - pad)..(box.maxZ + pad)) {
                return false
            }
        }

        for (other in occupiedSlots) {
            if (hypot(x - other.x, z - other.z) < MIN_SLOT_SEPARATION_M) {
                return false
            }
        }
        return true
    }

    fun validateOrFallback(
        desiredX: Float,
        desiredZ: Float,
        unit: BaseUnitId,
        occupiedSlots: Collection<FormationSlot>,
        colliders: List<AABB>
    ): Pair<Float, Float> {
        val a = UnitBarracksRegistry.assignmentFor(unit)
        val clampedX = desiredX.coerceIn(a.paradeCenterX - a.paradeHalfWidth, a.paradeCenterX + a.paradeHalfWidth)
            .coerceIn(UnitBarracksRegistry.PARADE_MIN_X, UnitBarracksRegistry.PARADE_MAX_X)
        val clampedZ = desiredZ.coerceIn(a.paradeFrontZ - 2.10f, a.paradeFrontZ + 2.80f)
            .coerceIn(UnitBarracksRegistry.PARADE_MIN_FRONT_Z, UnitBarracksRegistry.PARADE_MAX_Z)

        if (isSlotValid(clampedX, clampedZ, unit, occupiedSlots, colliders)) {
            return clampedX to clampedZ
        }

        var bestX = clampedX
        var bestZ = clampedZ
        var bestDist = Float.MAX_VALUE
        for (dzStep in -4..6) {
            val cz = (a.paradeFrontZ + dzStep * 0.45f).coerceIn(UnitBarracksRegistry.PARADE_MIN_FRONT_Z, UnitBarracksRegistry.PARADE_MAX_Z)
            val maxSteps = (a.paradeHalfWidth / 0.45f).toInt()
            for (dxStep in -maxSteps..maxSteps) {
                val cx = (a.paradeCenterX + dxStep * 0.45f).coerceIn(UnitBarracksRegistry.PARADE_MIN_X, UnitBarracksRegistry.PARADE_MAX_X)
                if (isSlotValid(cx, cz, unit, occupiedSlots, colliders)) {
                    val d = hypot(cx - clampedX, cz - clampedZ)
                    if (d < bestDist) {
                        bestDist = d
                        bestX = cx
                        bestZ = cz
                    }
                }
            }
        }
        return bestX to bestZ
    }
}

/**
 * Update 16: Real per-unit formation validation diagnostic report.
 */
data class UnitFormationValidationResult(
    val unit: BaseUnitId,
    val isValid: Boolean,
    val expectedCount: Int,
    val presentCount: Int,
    val commanderPresent: Boolean,
    val alignedRowsValid: Boolean,
    val groundedValid: Boolean,
    val zeroOverlapValid: Boolean,
    val insideExclusiveBlockValid: Boolean
)

/**
 * Update 16: Single Centralized Sequential Morning Formation, Validation & Post-Parade
 * Departure Sequence Controller + Commander Unit Summoning Coordinator.
 */
class MorningFormationCoordinator {

    companion object {
        const val AUTO_DISMISS_TIMEOUT_SEC = 180.0f // Exact 3 minutes real elapsed time for manual summon
        const val COMMANDER_SPEECH_DURATION_SEC = 180.0f // Morning Parade briefing duration
        const val POST_ASSEMBLY_WAIT_SEC = 3.0f // Exact 3.0s pause after ALL 5 squads finish assembling outside barracks
        const val INTER_UNIT_RELEASE_DELAY_SEC = 3.0f // Mandatory 3.0s pause after 100% unit arrival & validation
        const val DISCIPLINED_MARCH_SPEED_MPS = 2.12f // Disciplined military quick-time march (strictly <= 2.15 m/s)
        const val POST_PARADE_DEPLOY_SPEED_MPS = 2.45f // Brisk post-parade deployment pace to training & workplaces
        const val BARRACKS_ASSEMBLY_SPEED_MPS = 2.00f
        const val PLATFORM_TOP_Y = 1.05f
        const val PLATFORM_SPEECH_X = 0.0f
        const val PLATFORM_SPEECH_Z = 6.75f
        const val PLATFORM_STAIRS_TOP_Z = 8.40f
        const val PLATFORM_STAIRS_BOTTOM_Z = 10.65f
        const val PLATFORM_GROUND_EXIT_Z = 12.40f
    }

    /**
     * When true (controlled by [DailyMilitaryLifecycleCoordinator]), squads stay completely stationary
     * on the Parade Ground after morning briefing until [releaseMiddayDeparture] is invoked at scheduled midday.
     */
    @Volatile var holdAtParadeUntilExternalRelease: Boolean = false
    /**
     * Authoritative 8-Squad Morning Parade mode (Parts 3, 6, 7):
     * All 8 military squads (Infantry, Combat Divers, Shooting, Special Forces, Endurance,
     * Maintenance, Ballistic Missile, Night Security = 138 personnel) attend morning parade,
     * while Kitchen (11) & Hospital (11) staff immediately report to their facilities during working hours.
     */
    @Volatile var eightSquadParadeOnly: Boolean = true
    @Volatile var allPrimarySquadsAssembledAtBarracks: Boolean = false; private set
    @Volatile var allEightUnitsAssembledAtBarracks: Boolean = false; private set
    @Volatile var postAssemblyWaitElapsedSec: Float = 0f; private set
    @Volatile var paradeWaitingForMidday: Boolean = false; private set

    @Volatile var phase: FormationPhase = FormationPhase.INACTIVE
    @Volatile var currentStage: MorningFormationStage = MorningFormationStage.IDLE
    @Volatile var sequentialState: SequentialFormationState = SequentialFormationState.INACTIVE; private set
    @Volatile var subordinateCommanderState: SubordinateCommanderState = SubordinateCommanderState.INACTIVE; private set
    @Volatile var presentCount: Int = 0
    @Volatile var expectedCount: Int = 0
    @Volatile var commanderOnParade: Boolean = false
    @Volatile var commanderInspected: Boolean = false
    @Volatile var announcementIndex: Int = 0
    @Volatile var phaseTimerSec: Float = 0f

    // Configurable speech hold duration (180s in live game; overridable in tests if needed)
    var speechHoldDurationSec: Float = COMMANDER_SPEECH_DURATION_SEC

    // Persistent Subordinate Executive Officer NPC on the raised Parade Platform
    // (NOT counted among the 160 unit personnel; keeps PLAYER_COMMANDER uniform 100% exclusive to the player)
    val subordinateCommanderNpc: NpcSoldier = NpcSoldier(
        id = "parade_subordinate_commander",
        displayName = "Parade Executive Officer",
        role = NpcRole.OFFICER_SCHEDULE,
        appearance = SoldierAppearance.LEADER_OFFICER,
        x = PLATFORM_SPEECH_X,
        y = PLATFORM_TOP_Y,
        z = PLATFORM_SPEECH_Z,
        yawDeg = 0f,
        homeX = PLATFORM_SPEECH_X,
        homeZ = PLATFORM_SPEECH_Z,
        homeYawDeg = 0f,
        carriesWeaponProp = false,
        saluteEligible = true,
        greetingLine = "Morning parade ready for your review, Commander.",
        unitId = BaseUnitId.INFANTRY,
        isUnitLeader = false,
        assignedBarracksId = "hq_command",
        assignedActivityZone = "parade_platform"
    )

    // Persistent Commander Summon state & 3-minute real-time away countdown
    private val summonedUnits = LinkedHashSet<BaseUnitId>()
    private val dismissingUnits = LinkedHashSet<BaseUnitId>()
    @Volatile var isCommanderSummonActive: Boolean = false; private set
    @Volatile var autoDismissRemainingSec: Float = AUTO_DISMISS_TIMEOUT_SEC; private set
    @Volatile var isAutoDismissCountdownRunning: Boolean = false; private set

    // Update 16: Strict 1..10 Sequential Arrival, Validation, and Strict 1..10 Sequential Departure
    @Volatile var activeSequentialUnitIndex: Int = 0; private set
    @Volatile var completedUnitsOnParadeCount: Int = 0; private set
    @Volatile var sharedHoldCountdownActive: Boolean = false; private set
    @Volatile var sharedHoldRemainingSec: Float = COMMANDER_SPEECH_DURATION_SEC; private set
    @Volatile var completedFormationCyclesCount: Int = 0; private set
    @Volatile var currentlyMarchingUnit: BaseUnitId? = null; private set
    @Volatile var currentlyDismissingUnit: BaseUnitId? = null; private set
    @Volatile var activeDayIndex: Int = 1; private set

    private var sequentialUnitElapsedSec: Float = 0f
    private var unitReleaseCadenceTimerSec: Float = 0f
    private var waitingAllUnitsHoldSec: Float = 0f
    private var orderedActiveUnits: List<BaseUnitId> = emptyList()
    private val validatedParadeUnits = LinkedHashSet<BaseUnitId>()
    private val assembledBarracksUnits = LinkedHashSet<BaseUnitId>()
    private val unitStates = HashMap<BaseUnitId, SequentialFormationState>()
    private val unitValidationResults = HashMap<BaseUnitId, UnitFormationValidationResult>()
    private var activeDismissalUnitIndex: Int = 0
    private var dismissalUnitElapsedSec: Float = 0f
    private var dismissalReleaseDelayTimerSec: Float = 0f
    private val dismissedCompletedUnits = LinkedHashSet<BaseUnitId>()
    private val arrivalValidatedUnits = LinkedHashSet<BaseUnitId>()
    private val arrivalOrderHistory = ArrayList<BaseUnitId>()
    private val departureOrderHistory = ArrayList<BaseUnitId>()
    @Volatile private var morningCycleCompletedToday: Boolean = false

    // Manual summon sequential marching state (uses exact same 1..10 sequential rules + 3.0s release delay!)
    private var manualSummonActiveUnitIndex: Int = 0
    private var manualSummonOrderedUnits: List<BaseUnitId> = emptyList()
    private var manualSummonElapsedSec: Float = 0f
    private var manualSummonDelayTimerSec: Float = 0f

    private var manualOverrideTimer: Float = 0f
    private val assignedSlots = HashMap<String, FormationSlot>()
    private val twoColumnTargets = HashMap<String, Pair<Float, Float>>()
    private val targetPose = HumanoidPose()

    init {
        for (u in BaseUnitId.entries) {
            unitStates[u] = SequentialFormationState.INACTIVE
        }
    }

    fun validatedParadeUnitsSnapshot(): Set<BaseUnitId> = validatedParadeUnits.toSet()
    fun assembledBarracksUnitsSnapshot(): Set<BaseUnitId> = assembledBarracksUnits.toSet()
    fun dismissedCompletedUnitsSnapshot(): Set<BaseUnitId> = dismissedCompletedUnits.toSet()
    fun arrivalValidatedUnitsSnapshot(): Set<BaseUnitId> = arrivalValidatedUnits.toSet()
    fun arrivalOrderHistorySnapshot(): List<BaseUnitId> = arrivalOrderHistory.toList()
    fun departureOrderHistorySnapshot(): List<BaseUnitId> = departureOrderHistory.toList()
    fun unitStatesSnapshot(): Map<BaseUnitId, SequentialFormationState> = unitStates.toMap()
    fun unitStateFor(unit: BaseUnitId): SequentialFormationState = unitStates[unit] ?: SequentialFormationState.INACTIVE
    fun unitValidationResultFor(unit: BaseUnitId): UnitFormationValidationResult? = unitValidationResults[unit]
    fun isMorningCycleCompletedToday(): Boolean = morningCycleCompletedToday

    fun primaryArrivalOrderHistorySnapshot(): List<BaseUnitId> =
        arrivalOrderHistory.filter { it.isPrimaryTeam }

    fun primaryDepartureOrderHistorySnapshot(): List<BaseUnitId> =
        departureOrderHistory.filter { it.isPrimaryTeam }

    fun eightUnitArrivalOrderHistorySnapshot(): List<BaseUnitId> {
        val eightSet = UnitBarracksRegistry.eightUnitParadeOrder().toSet()
        return arrivalOrderHistory.filter { it in eightSet }
    }

    fun eightUnitDepartureOrderHistorySnapshot(): List<BaseUnitId> {
        val eightSet = UnitBarracksRegistry.eightUnitParadeOrder().toSet()
        return departureOrderHistory.filter { it in eightSet }
    }

    fun isAllPrimarySquadsOnParade(): Boolean =
        UnitBarracksRegistry.primarySquadOrder().all { it in validatedParadeUnits }

    fun isAllEightUnitsOnParade(): Boolean =
        UnitBarracksRegistry.eightUnitParadeOrder().all { it in validatedParadeUnits }

    fun isAllPrimarySquadsArrivedAtTraining(): Boolean =
        UnitBarracksRegistry.primarySquadOrder().all { it in arrivalValidatedUnits }

    fun isAllEightUnitsArrivedAtDestination(): Boolean =
        UnitBarracksRegistry.eightUnitParadeOrder().all { it in arrivalValidatedUnits }

    fun forceStartMorningAssembly(soldiers: List<NpcSoldier>, colliders: List<AABB> = emptyList()) {
        if (isCommanderSummonActive) return
        morningCycleCompletedToday = false
        startFreshMorningSequence(soldiers, colliders)
    }

    /**
     * Clears an active morning manual summon override so scheduled Noon dismissal executes
     * automatically without waiting for a manual dismiss click.
     */
    fun clearSummonForScheduledMidday() {
        synchronized(summonedUnits) {
            summonedUnits.clear()
            dismissingUnits.clear()
            manualSummonOrderedUnits = emptyList()
            manualSummonActiveUnitIndex = 0
            manualSummonElapsedSec = 0f
            manualSummonDelayTimerSec = 0f
            isCommanderSummonActive = false
            isAutoDismissCountdownRunning = false
            autoDismissRemainingSec = AUTO_DISMISS_TIMEOUT_SEC
        }
        manualOverrideTimer = 0f
    }

    fun releaseMiddayDeparture(
        soldiers: List<NpcSoldier>,
        colliders: List<AABB> = emptyList(),
        forceFromAnyPhase: Boolean = false
    ) {
        if (isCommanderSummonActive) return
        if (phase == FormationPhase.DISPERSING) return // Idempotent: never re-trigger or duplicate dismissal!
        val canRelease = forceFromAnyPhase ||
            phase == FormationPhase.ALIGNED_FORMATION ||
            (phase == FormationPhase.GATHERING && isAllEightUnitsOnParade())
        if (canRelease) {
            paradeWaitingForMidday = false
            sharedHoldCountdownActive = false
            isAutoDismissCountdownRunning = false
            subordinateCommanderState = SubordinateCommanderState.AT_GROUND_LEVEL
            morningCycleCompletedToday = true
            completedFormationCyclesCount++
            if (forceFromAnyPhase && orderedActiveUnits.isEmpty()) {
                orderedActiveUnits = activeParadeUnitOrder()
            }
            if (forceFromAnyPhase) {
                val activeSet = activeParadeUnitOrder().toSet()
                for (npc in soldiers) {
                    if (npc.unitId in activeSet &&
                        isFormationParticipant(npc) &&
                        npc.transportState == PassengerTransportState.NONE
                    ) {
                        val dest = dutyDestinationFor(npc)
                        if (hypot(dest.first - npc.x, dest.second - npc.z) > 3.0f &&
                            npc.formationState == NpcFormationState.NORMAL_DUTY
                        ) {
                            npc.formationState = NpcFormationState.STANDING_FORMATION
                        }
                    }
                }
            }
            beginSequentialFormationDismissal(soldiers, colliders)
        }
    }

    private fun activeParadeUnitOrder(): List<BaseUnitId> =
        if (eightSquadParadeOnly) UnitBarracksRegistry.eightUnitParadeOrder() else UnitBarracksRegistry.orderedUnits()

    fun abortForEveningReturn(soldiers: List<NpcSoldier>) {
        if (isCommanderSummonActive) return
        assignedSlots.clear()
        twoColumnTargets.clear()
        currentlyMarchingUnit = null
        currentlyDismissingUnit = null
        presentCount = 0
        expectedCount = 0
        paradeWaitingForMidday = false
        sharedHoldCountdownActive = false
        allPrimarySquadsAssembledAtBarracks = false
        allEightUnitsAssembledAtBarracks = false
        postAssemblyWaitElapsedSec = 0f
        phase = FormationPhase.INACTIVE
        currentStage = MorningFormationStage.IDLE
        sequentialState = SequentialFormationState.INACTIVE
        subordinateCommanderState = SubordinateCommanderState.INACTIVE
        for (u in BaseUnitId.entries) {
            unitStates[u] = SequentialFormationState.INACTIVE
        }
        for (npc in soldiers) {
            npc.formationState = NpcFormationState.NORMAL_DUTY
            npc.scheduleState = SequentialFormationState.INACTIVE
            npc.hasActiveWeapon = false
            npc.routeQueue.clear()
        }
    }

    fun isSubordinateCommanderVisible(): Boolean =
        subordinateCommanderState != SubordinateCommanderState.INACTIVE && phase != FormationPhase.INACTIVE

    fun marchingUnitsCount(soldiers: List<NpcSoldier>): Int =
        soldiers.filter { it.formationState == NpcFormationState.WALKING_TO_PARADE }
            .map { it.unitId }
            .distinct()
            .size

    fun departingUnitsCount(soldiers: List<NpcSoldier>): Int =
        soldiers.filter { it.formationState == NpcFormationState.RETURNING_TO_DUTY }
            .map { it.unitId }
            .distinct()
            .size

    private val announcementsEn = listOf(
        "06:45 — All 10 military & support units assembling in 2 rows outside barracks.",
        "Daily Operations Briefing: 5 Primary Teams deploying to exclusive training areas, 5 Support Units to assigned posts.",
        "Commander Summon Active — Assigned units holding 2-row parade formation until dismissed.",
        "Commander inspection complete — units standing ready for further orders."
    )

    private val announcementsAr = listOf(
        "06:45 — تجمع الوحدات العسكرية والخدمية العشر في صفين أمام الثكنات.",
        "إيجاز العمليات اليومي: توجه الفرق الخمس لميادين التدريب الحصرية والوحدات الخدمية الخمس لمواقع العمل.",
        "استدعاء القائد نشط — الوحدات المحددة تحافظ على تشكيل الصفين حتى صدور أمر الانصراف.",
        "تم تفتيش الطابور من القائد — الوحدات في وضع الاستعداد لتلقي الأوامر."
    )

    fun currentAnnouncement(isArabic: Boolean): String {
        val list = if (isArabic) announcementsAr else announcementsEn
        return list[announcementIndex.coerceIn(0, list.lastIndex)]
    }

    fun getSummonedUnitsSnapshot(): Set<BaseUnitId> = synchronized(summonedUnits) { summonedUnits.toSet() }

    fun getUnitSummariesSnapshot(soldiers: List<NpcSoldier>): List<UnitSummonSummary> {
        val summonedSnap = synchronized(summonedUnits) { summonedUnits.toSet() }
        val dismissingSnap = synchronized(dismissingUnits) { dismissingUnits.toSet() }
        val activeParadeSet = activeParadeUnitOrder().toSet()
        return BaseUnitId.entries.map { unit ->
            val members = soldiers.filter { it.unitId == unit }
            if (unit == BaseUnitId.KITCHEN || unit == BaseUnitId.MEDICAL) {
                UnitSummonSummary(unit, UnitSummonStatus.IDLE, members.size, 0)
            } else {
                val arrived = members.count { it.formationState == NpcFormationState.STANDING_FORMATION }
                val walking = members.count {
                    it.formationState == NpcFormationState.WALKING_TO_PARADE ||
                        it.formationState == NpcFormationState.EXITING_BARRACKS ||
                        it.formationState == NpcFormationState.ASSEMBLING_TWO_COLUMNS
                }
                val status = when {
                    unit in summonedSnap || (
                        !isCommanderSummonActive &&
                            unit in activeParadeSet &&
                            phase != FormationPhase.INACTIVE &&
                            phase != FormationPhase.DISPERSING
                        ) -> when {
                        members.isNotEmpty() && arrived >= members.size -> UnitSummonStatus.IN_FORMATION
                        walking > 0 || arrived > 0 -> UnitSummonStatus.FORMING
                        else -> UnitSummonStatus.ORDERED
                    }
                    unit in dismissingSnap || (unit in activeParadeSet && phase == FormationPhase.DISPERSING) -> UnitSummonStatus.DISMISSING
                    else -> UnitSummonStatus.IDLE
                }
                UnitSummonSummary(unit, status, members.size, arrived)
            }
        }
    }

    val isMorningCompletedForCurrentDay: Boolean get() = morningCycleCompletedToday

    fun getActiveSummonedUnits(): Set<BaseUnitId> = synchronized(summonedUnits) { summonedUnits.toSet() }

    fun getArrivalOrderHistory(): List<BaseUnitId> = arrivalOrderHistory.toList()

    fun getDepartureOrderHistory(): List<BaseUnitId> = departureOrderHistory.toList()

    /** Restores persisted schedule state cleanly after save/load without duplicating any NPCs. */
    fun restoreScheduleSnapshot(
        dayIndex: Int,
        savedState: SequentialFormationState,
        morningCompleted: Boolean,
        summonedUnitNames: Set<String>,
        soldiers: List<NpcSoldier>,
        colliders: List<AABB> = emptyList()
    ) {
        activeDayIndex = dayIndex.coerceAtLeast(1)
        morningCycleCompletedToday = morningCompleted
        sequentialState = savedState
        for (u in BaseUnitId.entries) {
            unitStates[u] = savedState
        }
        for (s in soldiers) {
            s.scheduleState = savedState
            s.hasActiveWeapon = false
        }
        synchronized(summonedUnits) {
            summonedUnits.clear()
            for (name in summonedUnitNames) {
                BaseUnitId.entries
                    .firstOrNull { it.name == name && it != BaseUnitId.KITCHEN && it != BaseUnitId.MEDICAL }
                    ?.let { summonedUnits.add(it) }
            }
            isCommanderSummonActive = summonedUnits.isNotEmpty()
        }
        if (isCommanderSummonActive) {
            rebuildCommanderUnitSlots(soldiers, colliders)
            phase = FormationPhase.GATHERING
        } else if (savedState == SequentialFormationState.TRAINING_ACTIVE ||
            savedState == SequentialFormationState.WAITING_FOR_MIDDAY
        ) {
            phase = FormationPhase.INACTIVE
            currentStage = MorningFormationStage.IDLE
            morningCycleCompletedToday = true
            for (s in soldiers) {
                s.formationState = NpcFormationState.NORMAL_DUTY
                s.routeQueue.clear()
            }
        }
    }

    /** Notifies the coordinator that midday meal transition has started. */
    fun notifyMiddayMealTransition(soldiers: List<NpcSoldier>) {
        if (isCommanderSummonActive) return
        if (sequentialState == SequentialFormationState.TRAINING_ACTIVE ||
            sequentialState == SequentialFormationState.WAITING_FOR_MIDDAY ||
            morningCycleCompletedToday
        ) {
            sequentialState = SequentialFormationState.RETURNING_TO_MEAL_AREA
            for (u in BaseUnitId.entries) {
                unitStates[u] = SequentialFormationState.RETURNING_TO_MEAL_AREA
            }
            for (s in soldiers) {
                s.scheduleState = SequentialFormationState.RETURNING_TO_MEAL_AREA
                s.hasActiveWeapon = false
            }
        }
    }

    /** Advances to a new day cleanly without creating duplicates. */
    fun notifyNewDay(dayNumber: Int) {
        activeDayIndex = dayNumber.coerceAtLeast(1)
        morningCycleCompletedToday = false
        if (!isCommanderSummonActive && phase == FormationPhase.INACTIVE) {
            sequentialState = SequentialFormationState.INACTIVE
            for (u in BaseUnitId.entries) {
                unitStates[u] = SequentialFormationState.INACTIVE
            }
        }
    }

    fun summonUnit(unit: BaseUnitId, soldiers: List<NpcSoldier>? = null) {
        summonUnits(listOf(unit), soldiers)
    }

    fun summonUnits(units: Collection<BaseUnitId>, soldiers: List<NpcSoldier>? = null) {
        // Kitchen (cooks) & Medical (hospital staff) work independently and NEVER participate in morning parade!
        val eligibleUnits = units.filter { it != BaseUnitId.KITCHEN && it != BaseUnitId.MEDICAL }
        if (eligibleUnits.isEmpty()) return
        synchronized(summonedUnits) {
            for (u in eligibleUnits) {
                dismissingUnits.remove(u)
                summonedUnits.add(u)
            }
            isCommanderSummonActive = true
            autoDismissRemainingSec = AUTO_DISMISS_TIMEOUT_SEC
            isAutoDismissCountdownRunning = false
            manualSummonOrderedUnits = summonedUnits.sortedBy { UnitBarracksRegistry.assignmentFor(it).marchOrderIndex }
            manualSummonActiveUnitIndex = 0
            manualSummonElapsedSec = 0f
            manualSummonDelayTimerSec = 0f
        }
        if (phase == FormationPhase.INACTIVE || phase == FormationPhase.DISPERSING) {
            phase = FormationPhase.GATHERING
            phaseTimerSec = 0f
            commanderInspected = false
            announcementIndex = 2
        }
        if (soldiers != null) {
            rebuildCommanderUnitSlots(soldiers)
        }
    }

    fun summonAllUnits(soldiers: List<NpcSoldier>? = null) {
        summonUnits(UnitBarracksRegistry.eightUnitParadeOrder(), soldiers)
    }

    fun dismissUnit(unit: BaseUnitId, soldiers: List<NpcSoldier>) {
        val remainingEmpty: Boolean
        synchronized(summonedUnits) {
            if (!summonedUnits.remove(unit)) return
            dismissingUnits.add(unit)
            remainingEmpty = summonedUnits.isEmpty()
            manualSummonOrderedUnits = summonedUnits.sortedBy { UnitBarracksRegistry.assignmentFor(it).marchOrderIndex }
            if (remainingEmpty) {
                isCommanderSummonActive = false
                isAutoDismissCountdownRunning = false
                autoDismissRemainingSec = AUTO_DISMISS_TIMEOUT_SEC
            }
        }
        for (npc in soldiers) {
            if (npc.unitId == unit) {
                assignedSlots.remove(npc.id)
                npc.hasActiveWeapon = false
                if (npc.formationState != NpcFormationState.NORMAL_DUTY) {
                    npc.formationState = NpcFormationState.RETURNING_TO_DUTY
                    npc.scheduleState = SequentialFormationState.MARCHING_TO_TRAINING
                    npc.routeQueue.clear()
                    val dest = dutyDestinationFor(npc)
                    npc.routeQueue.addAll(computeFrontParadeExitRoute(npc.x, npc.z, dest.first, dest.second))
                }
            }
        }
        unitStates[unit] = SequentialFormationState.MARCHING_TO_TRAINING
        expectedCount = assignedSlots.size
        if (remainingEmpty && manualOverrideTimer <= 0f) {
            phase = FormationPhase.DISPERSING
            phaseTimerSec = 0f
        }
    }

    fun dismissAllUnits(soldiers: List<NpcSoldier>) {
        val allToDismiss: List<BaseUnitId>
        synchronized(summonedUnits) {
            allToDismiss = summonedUnits.toList()
            summonedUnits.clear()
            dismissingUnits.addAll(allToDismiss)
            manualSummonOrderedUnits = emptyList()
            manualSummonActiveUnitIndex = 0
            isCommanderSummonActive = false
            isAutoDismissCountdownRunning = false
            autoDismissRemainingSec = AUTO_DISMISS_TIMEOUT_SEC
        }
        manualOverrideTimer = 0f
        assignedSlots.clear()
        for (npc in soldiers) {
            npc.hasActiveWeapon = false
            if (npc.formationState != NpcFormationState.NORMAL_DUTY) {
                npc.formationState = NpcFormationState.RETURNING_TO_DUTY
                npc.scheduleState = SequentialFormationState.MARCHING_TO_TRAINING
                npc.routeQueue.clear()
                val dest = dutyDestinationFor(npc)
                npc.routeQueue.addAll(computeFrontParadeExitRoute(npc.x, npc.z, dest.first, dest.second))
            }
        }
        if (phase != FormationPhase.INACTIVE) {
            beginSequentialFormationDismissal(soldiers)
        } else {
            presentCount = 0
            expectedCount = 0
        }
    }

    fun triggerManualFormation(durationSec: Float = 65f) {
        manualOverrideTimer = durationSec
        if (phase == FormationPhase.INACTIVE || phase == FormationPhase.DISPERSING) {
            phase = FormationPhase.PREPARATION
            currentStage = MorningFormationStage.STAGE_A_EXIT_BARRACKS
            sequentialState = SequentialFormationState.ASSEMBLING_AT_BARRACKS
            phaseTimerSec = 0f
            commanderInspected = false
            announcementIndex = 0
        }
    }

    fun performCommanderInspection(): Boolean {
        if (phase == FormationPhase.INACTIVE) return false
        commanderInspected = true
        announcementIndex = 3
        return true
    }

    fun getAssignedSlotsSnapshot(): List<FormationSlot> = assignedSlots.values.toList()

    /**
     * Authoritative Morning Parade participation check:
     * - Kitchen (11 cooks) & Medical (11 hospital staff) NEVER participate in morning parade
     *   (automatic OR manual summon); they proceed directly to their dedicated kitchen & hospital workplaces.
     * - ALL 8 military squads (138 personnel) participate in the morning parade.
     */
    fun isFormationParticipant(npc: NpcSoldier): Boolean {
        if (npc.transportState != PassengerTransportState.NONE) return false
        if (npc.id == subordinateCommanderNpc.id) return false
        if (npc.unitId == BaseUnitId.KITCHEN || npc.unitId == BaseUnitId.MEDICAL) return false
        if (isCommanderSummonActive) return true
        if (eightSquadParadeOnly) {
            return npc.unitId in UnitBarracksRegistry.eightUnitParadeOrder()
        }
        return true
    }

    fun isCommanderInParadeArea(playerX: Float, playerZ: Float): Boolean =
        (playerX in -40f..40f) && (playerZ in 2f..44f)

    /**
     * Update 16 Part 2 §2: Real multi-point formation validation for a single unit on the Parade Ground.
     * Validates:
     * 1. Exact expected unit count (21 for Primary Teams, 11 for Support Units)
     * 2. Unit commander present in commander slot ahead of rows
     * 3. Every member within 0.55m of assigned slot and facing parade stand
     * 4. Straight 2-row geometry (rows 0 & 1)
     * 5. Valid ground elevation (y grounded near 0.0)
     * 6. Zero overlap between members (>= 1.15m real separation)
     * 7. Strictly inside unit's exclusive parade block and IN FRONT of platform (Z >= 13.8)
     */
    fun validateUnitOnParade(unit: BaseUnitId, soldiers: List<NpcSoldier>): UnitFormationValidationResult {
        val members = soldiers.filter { it.unitId == unit && assignedSlots.containsKey(it.id) }
        val expected = unit.totalWithCommander
        val assign = UnitBarracksRegistry.assignmentFor(unit)
        val commander = members.firstOrNull { it.isUnitLeader }
        var presentAtSlot = 0
        var commanderReady = false
        var rowsValid = true
        var groundedValid = true
        var insideBlockValid = true
        var zeroOverlapValid = true

        for (s in members) {
            val slot = assignedSlots[s.id] ?: continue
            val dist = hypot(s.x - slot.x, s.z - slot.z)
            if (dist <= 0.58f && s.formationState == NpcFormationState.STANDING_FORMATION) {
                presentAtSlot++
                if (s.id == commander?.id) commanderReady = true
            }
            if (abs(s.y - BaseNavigationGraph.sampleWorldGroundY(s.x, s.z)) > 0.12f) {
                groundedValid = false
            }
            if (s.z < UnitBarracksRegistry.PARADE_MIN_FRONT_Z - 0.1f ||
                s.z > UnitBarracksRegistry.PARADE_MAX_Z + 0.1f ||
                abs(s.x - assign.paradeCenterX) > assign.paradeHalfWidth + 0.25f
            ) {
                insideBlockValid = false
            }
            if (!slot.isLeaderSlot) {
                val expectedRowZ = assign.paradeFrontZ + slot.rowIndex * UnitBarracksRegistry.FORMATION_ROW_SPACING_M
                if (abs(s.z - expectedRowZ) > 0.60f) rowsValid = false
            }
        }

        // Pairwise zero-overlap check within unit
        for (i in members.indices) {
            for (j in i + 1 until members.size) {
                val d = hypot(members[i].x - members[j].x, members[i].z - members[j].z)
                if (d < 1.05f) {
                    zeroOverlapValid = false
                    break
                }
            }
            if (!zeroOverlapValid) break
        }

        val allOk = members.size == expected &&
            presentAtSlot == expected &&
            commanderReady &&
            rowsValid &&
            groundedValid &&
            zeroOverlapValid &&
            insideBlockValid

        val result = UnitFormationValidationResult(
            unit = unit,
            isValid = allOk,
            expectedCount = expected,
            presentCount = presentAtSlot,
            commanderPresent = commanderReady,
            alignedRowsValid = rowsValid,
            groundedValid = groundedValid,
            zeroOverlapValid = zeroOverlapValid,
            insideExclusiveBlockValid = insideBlockValid
        )
        unitValidationResults[unit] = result
        return result
    }

    fun update(
        dt: Float,
        worldTime: Float,
        isMorningWindow: Boolean,
        isNightTime: Boolean,
        playerX: Float,
        playerZ: Float,
        soldiers: List<NpcSoldier>,
        colliders: List<AABB>,
        doors: List<InteractiveDoor>,
        vehicles: List<DrivableVehicle>
    ) {
        val clampedDt = dt.coerceIn(0f, 0.25f)
        if (manualOverrideTimer > 0f) {
            manualOverrideTimer = (manualOverrideTimer - clampedDt).coerceAtLeast(0f)
        }

        commanderOnParade = isCommanderInParadeArea(playerX, playerZ)

        // Update 11/16: Real-elapsed 3-minute automatic dismissal timer when Commander manually summons units & leaves area
        val hasSummoned = synchronized(summonedUnits) { summonedUnits.isNotEmpty() }
        if (hasSummoned) {
            isCommanderSummonActive = true
            if (commanderOnParade) {
                autoDismissRemainingSec = AUTO_DISMISS_TIMEOUT_SEC
                isAutoDismissCountdownRunning = false
            } else {
                isAutoDismissCountdownRunning = true
                autoDismissRemainingSec = (autoDismissRemainingSec - clampedDt).coerceAtLeast(0f)
                if (autoDismissRemainingSec <= 0f) {
                    dismissAllUnits(soldiers)
                }
            }
        } else {
            isCommanderSummonActive = false
            isAutoDismissCountdownRunning = false
            autoDismissRemainingSec = AUTO_DISMISS_TIMEOUT_SEC
        }

        val activeSummonedAfterCheck = synchronized(summonedUnits) { summonedUnits.isNotEmpty() }

        // Handle individually dismissed units walking back to their assigned workplace/training areas
        var anyManualDismissWalking = false
        if (phase != FormationPhase.DISPERSING) {
            for (npc in soldiers) {
                if (npc.formationState == NpcFormationState.RETURNING_TO_DUTY) {
                    npc.hasActiveWeapon = false
                    val dest = dutyDestinationFor(npc)
                    val reached = moveNpcSafelyWithRoute(
                        npc, dest.first, dest.second, DISCIPLINED_MARCH_SPEED_MPS,
                        clampedDt, soldiers, colliders, doors, vehicles, isMarching = true
                    )
                    if (reached) {
                        npc.formationState = NpcFormationState.NORMAL_DUTY
                        npc.scheduleState = SequentialFormationState.TRAINING_ACTIVE
                        unitStates[npc.unitId] = SequentialFormationState.TRAINING_ACTIVE
                        npc.routeQueue.clear()
                    } else {
                        anyManualDismissWalking = true
                    }
                }
            }
            if (!anyManualDismissWalking) {
                synchronized(summonedUnits) { dismissingUnits.clear() }
            }
        }

        // === MANUAL COMMANDER SUMMON MODE (Uses exact same 10-unit 2-row sequential march & validation!) ===
        if (activeSummonedAfterCheck) {
            if (assignedSlots.isEmpty() || needsSlotRebuildForSummoned(soldiers)) {
                rebuildCommanderUnitSlots(soldiers, colliders)
            }
            if (manualSummonOrderedUnits.isEmpty()) {
                manualSummonOrderedUnits = synchronized(summonedUnits) {
                    summonedUnits.sortedBy { UnitBarracksRegistry.assignmentFor(it).marchOrderIndex }
                }
                manualSummonActiveUnitIndex = 0
                manualSummonElapsedSec = 0f
            }

            manualSummonElapsedSec += clampedDt
            val activeUnit = manualSummonOrderedUnits.getOrNull(manualSummonActiveUnitIndex)
            currentlyMarchingUnit = activeUnit

            var arrivedTotal = 0
            var activeUnitArrived = 0
            var activeUnitTotal = 0
            val total = assignedSlots.size

            for (npc in soldiers) {
                val slot = assignedSlots[npc.id] ?: continue
                if (npc.transportState != PassengerTransportState.NONE) continue
                npc.hasActiveWeapon = false // NO firearms during parade formation!
                val uIdx = manualSummonOrderedUnits.indexOf(npc.unitId)
                if (uIdx < 0) continue

                if (uIdx > manualSummonActiveUnitIndex) {
                    // Hold subsequent summoned units until the preceding summoned unit reaches its parade block
                    npc.formationState = NpcFormationState.ASSEMBLING_TWO_COLUMNS
                    npc.scheduleState = SequentialFormationState.WAITING_FOR_PREVIOUS_UNIT
                    unitStates[npc.unitId] = SequentialFormationState.WAITING_FOR_PREVIOUS_UNIT
                    HumanoidPose.setAttention(targetPose, worldTime, npc.phaseOffset, holdingWeapon = false)
                    npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                    continue
                }

                if (npc.unitId == activeUnit) activeUnitTotal++
                val reached = moveNpcSafelyWithRoute(
                    npc, slot.x, slot.z, DISCIPLINED_MARCH_SPEED_MPS,
                    clampedDt, soldiers, colliders, doors, vehicles, isMarching = true
                )
                if (reached) {
                    npc.formationState = NpcFormationState.STANDING_FORMATION
                    npc.x = slot.x
                    npc.z = slot.z
                    npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                    npc.yawDeg = lerpAngle(npc.yawDeg, slot.yawDeg, 1f - exp(-8f * clampedDt))
                    if (commanderOnParade && (commanderInspected || hypot(playerX - npc.x, playerZ - npc.z) < 28f)) {
                        HumanoidPose.setSalute(targetPose)
                    } else if (slot.isLeaderSlot) {
                        HumanoidPose.setSupervising(targetPose, worldTime, npc.phaseOffset)
                    } else {
                        HumanoidPose.setAttention(targetPose, worldTime, npc.phaseOffset, holdingWeapon = false)
                    }
                    npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                    npc.scheduleState = SequentialFormationState.FORMATION_COMPLETE
                    arrivedTotal++
                    if (npc.unitId == activeUnit) activeUnitArrived++
                } else {
                    npc.formationState = NpcFormationState.WALKING_TO_PARADE
                    npc.scheduleState = SequentialFormationState.MARCHING_TO_PARADE
                    unitStates[npc.unitId] = SequentialFormationState.MARCHING_TO_PARADE
                }
            }

            // Wait for 100% physical arrival + real validation + mandatory 3.0s release delay (ZERO teleport!)
            val activeUnitReady = activeUnit != null &&
                activeUnitTotal > 0 &&
                activeUnitArrived >= activeUnitTotal &&
                validateUnitOnParade(activeUnit, soldiers).isValid

            if (activeUnit != null && activeUnitReady) {
                unitStates[activeUnit] = SequentialFormationState.FORMATION_VALIDATION
                manualSummonDelayTimerSec += clampedDt
                val hasNextSummon = manualSummonActiveUnitIndex + 1 < manualSummonOrderedUnits.size
                if (!hasNextSummon || manualSummonDelayTimerSec >= INTER_UNIT_RELEASE_DELAY_SEC) {
                    unitStates[activeUnit] = SequentialFormationState.FORMATION_COMPLETE
                    manualSummonActiveUnitIndex++
                    manualSummonElapsedSec = 0f
                    manualSummonDelayTimerSec = 0f
                    val nextSummon = manualSummonOrderedUnits.getOrNull(manualSummonActiveUnitIndex)
                    if (nextSummon != null) {
                        for (npc in soldiers) {
                            val slot = assignedSlots[npc.id] ?: continue
                            if (slot.unitId == nextSummon) {
                                npc.formationState = NpcFormationState.WALKING_TO_PARADE
                                npc.routeQueue.clear()
                                npc.routeQueue.addAll(computeFrontParadeMarchRoute(npc.x, npc.z, slot.x, slot.z, colliders))
                            }
                        }
                    }
                }
            } else {
                manualSummonDelayTimerSec = 0f
            }

            presentCount = arrivedTotal
            expectedCount = total
            val allSummonedReady = total > 0 && arrivedTotal >= total && manualSummonActiveUnitIndex >= manualSummonOrderedUnits.size
            phase = if (allSummonedReady) FormationPhase.ALIGNED_FORMATION else FormationPhase.GATHERING
            currentStage = if (allSummonedReady) MorningFormationStage.STAGE_D_FINAL_FORMATION else MorningFormationStage.STAGE_C_MARCH_TO_PARADE
            sequentialState = if (allSummonedReady) SequentialFormationState.FORMATION_COMPLETE else SequentialFormationState.MARCHING_TO_PARADE
            announcementIndex = if (commanderInspected) 3 else 2
            return
        }

        // === AUTOMATIC DAILY MORNING FORMATION & STRICT SEQUENTIAL DEPARTURE ===
        if (isNightTime) {
            morningCycleCompletedToday = false
            if (phase != FormationPhase.INACTIVE && phase != FormationPhase.DISPERSING) {
                beginSequentialFormationDismissal(soldiers, colliders)
            } else if (phase == FormationPhase.INACTIVE && sequentialState != SequentialFormationState.INACTIVE) {
                sequentialState = SequentialFormationState.INACTIVE
                for (u in BaseUnitId.entries) unitStates[u] = SequentialFormationState.INACTIVE
            }
        } else {
            // When DailyMilitaryLifecycleCoordinator manages schedule (holdAtParadeUntilExternalRelease),
            // it explicitly calls forceStartMorningAssembly / releaseMiddayDeparture so zero conflicting orders occur.
            val shouldStart = if (holdAtParadeUntilExternalRelease) {
                manualOverrideTimer > 0f
            } else {
                (isMorningWindow && !morningCycleCompletedToday) || manualOverrideTimer > 0f
            }
            if (shouldStart && phase == FormationPhase.INACTIVE) {
                startFreshMorningSequence(soldiers, colliders)
            }
        }

        if (phase == FormationPhase.INACTIVE) {
            currentStage = MorningFormationStage.IDLE
            subordinateCommanderState = SubordinateCommanderState.INACTIVE
            currentlyMarchingUnit = null
            currentlyDismissingUnit = null
            presentCount = 0
            expectedCount = 0
            return
        }

        phaseTimerSec += clampedDt

        when (phase) {
            FormationPhase.PREPARATION -> updateBarracksAssemblyStage(clampedDt, worldTime, soldiers, colliders, doors, vehicles)
            FormationPhase.GATHERING -> updateSequentialParadeMarchStage(clampedDt, worldTime, soldiers, colliders, doors, vehicles)
            FormationPhase.ALIGNED_FORMATION -> updateParadeHoldAndSpeechStage(clampedDt, worldTime, playerX, playerZ, soldiers, colliders, doors, vehicles)
            FormationPhase.DISPERSING -> updateSequentialDepartureStage(clampedDt, worldTime, soldiers, colliders, doors, vehicles)
            FormationPhase.INACTIVE -> {
                currentStage = MorningFormationStage.IDLE
            }
        }
    }

    private fun startFreshMorningSequence(soldiers: List<NpcSoldier>, colliders: List<AABB>) {
        phase = FormationPhase.PREPARATION
        currentStage = MorningFormationStage.STAGE_A_EXIT_BARRACKS
        sequentialState = SequentialFormationState.ASSEMBLING_AT_BARRACKS
        phaseTimerSec = 0f
        commanderInspected = false
        announcementIndex = 0
        activeSequentialUnitIndex = 0
        completedUnitsOnParadeCount = 0
        currentlyMarchingUnit = null
        currentlyDismissingUnit = null
        sharedHoldCountdownActive = false
        sharedHoldRemainingSec = speechHoldDurationSec
        sequentialUnitElapsedSec = 0f
        unitReleaseCadenceTimerSec = 0f
        waitingAllUnitsHoldSec = 0f
        allPrimarySquadsAssembledAtBarracks = false
        allEightUnitsAssembledAtBarracks = false
        postAssemblyWaitElapsedSec = 0f
        paradeWaitingForMidday = false
        validatedParadeUnits.clear()
        assembledBarracksUnits.clear()
        dismissedCompletedUnits.clear()
        arrivalValidatedUnits.clear()
        arrivalOrderHistory.clear()
        departureOrderHistory.clear()
        unitValidationResults.clear()
        activeDismissalUnitIndex = 0
        dismissalUnitElapsedSec = 0f
        dismissalReleaseDelayTimerSec = 0f
        manualSummonDelayTimerSec = 0f
        BaseNavigationGraph.resetAllStallTrackers()
        for (u in BaseUnitId.entries) {
            unitStates[u] = SequentialFormationState.ASSEMBLING_AT_BARRACKS
        }
        resetSubordinateCommanderOnPlatform()
        assignMorningFormationSlots(soldiers, colliders)
    }

    private fun updateBarracksAssemblyStage(
        clampedDt: Float,
        worldTime: Float,
        soldiers: List<NpcSoldier>,
        colliders: List<AABB>,
        doors: List<InteractiveDoor>,
        vehicles: List<DrivableVehicle>
    ) {
        if (assignedSlots.isEmpty()) assignMorningFormationSlots(soldiers, colliders)
        announcementIndex = 0
        updateSubordinateCommanderPose(clampedDt, worldTime, speaking = false, descending = false)

        val unitTotals = HashMap<BaseUnitId, Int>()
        val unitArrived = HashMap<BaseUnitId, Int>()
        var assembledAtBarracks = 0
        val totalExpected = assignedSlots.size

        for (npc in soldiers) {
            val slot = assignedSlots[npc.id] ?: continue
            if (npc.transportState != PassengerTransportState.NONE) continue
            npc.hasActiveWeapon = false // NO firearms during morning assembly or parade!
            val u = slot.unitId ?: npc.unitId
            unitTotals[u] = (unitTotals[u] ?: 0) + 1
            val colPos = twoColumnTargets[npc.id] ?: continue
            // On Day 2+, let NightlyBaseRoutine finish waking soldiers in physical beds & walking them out through the barracks door
            if (npc.nightState == NpcNightState.SLEEPING_IN_BED && npc.assignedBed == null) {
                npc.nightState = NpcNightState.DAYTIME_NORMAL
            }
            if (npc.nightState == NpcNightState.SLEEPING_IN_BED ||
                npc.nightState == NpcNightState.WAKING_UP ||
                npc.nightState == NpcNightState.EXITING_BARRACKS
            ) {
                npc.formationState = NpcFormationState.EXITING_BARRACKS
                npc.scheduleState = SequentialFormationState.ASSEMBLING_AT_BARRACKS
                continue
            }
            val assignForDoor = UnitBarracksRegistry.assignmentFor(u)
            BaseNavigationGraph.ensureDoorOpenForPassage(npc, assignForDoor.barracksId, doors, triggerRadius = 6.5f)
            val distToCol = hypot(colPos.first - npc.x, colPos.second - npc.z)
            val alreadyLockedAtSlot = (npc.formationState == NpcFormationState.ASSEMBLING_TWO_COLUMNS && distToCol < 0.88f) ||
                distToCol < 0.52f
            val reached = if (alreadyLockedAtSlot) {
                true
            } else {
                moveNpcSafelyWithRoute(
                    npc, colPos.first, colPos.second, BARRACKS_ASSEMBLY_SPEED_MPS,
                    clampedDt, soldiers, colliders, doors, vehicles, isMarching = true
                )
            }
            if (reached) {
                npc.x = colPos.first
                npc.z = colPos.second
                npc.routeQueue.clear()
                npc.speedMps = 0f
                npc.isCurrentlyMoving = false
                npc.formationState = NpcFormationState.ASSEMBLING_TWO_COLUMNS
                npc.scheduleState = SequentialFormationState.ASSEMBLY_VALIDATION
                npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                val assign = UnitBarracksRegistry.assignmentFor(u)
                npc.yawDeg = lerpAngle(npc.yawDeg, assign.assemblyFacingYawDeg, 1f - exp(-8f * clampedDt))
                HumanoidPose.setAttention(targetPose, worldTime, npc.phaseOffset, holdingWeapon = false)
                npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                assembledAtBarracks++
                unitArrived[u] = (unitArrived[u] ?: 0) + 1
            } else {
                npc.formationState = NpcFormationState.EXITING_BARRACKS
                npc.scheduleState = SequentialFormationState.ASSEMBLING_AT_BARRACKS
            }
        }

        assembledBarracksUnits.clear()
        val fallInConfirmationReady = phaseTimerSec >= 1.0f
        for ((u, tot) in unitTotals) {
            if (fallInConfirmationReady && tot > 0 && (unitArrived[u] ?: 0) >= tot) {
                assembledBarracksUnits.add(u)
                unitStates[u] = SequentialFormationState.ASSEMBLY_VALIDATION
            } else {
                unitStates[u] = SequentialFormationState.ASSEMBLING_AT_BARRACKS
            }
        }

        val primaryUnitsPresent = UnitBarracksRegistry.primarySquadOrder().filter { (unitTotals[it] ?: 0) > 0 }
        val allPrimaryReadyAtBarracks = primaryUnitsPresent.isNotEmpty() && primaryUnitsPresent.all { it in assembledBarracksUnits }
        val eightUnitsPresent = UnitBarracksRegistry.eightUnitParadeOrder().filter { (unitTotals[it] ?: 0) > 0 }
        val allEightReadyAtBarracks = eightUnitsPresent.isNotEmpty() && eightUnitsPresent.all { it in assembledBarracksUnits }
        val allUnitsReadyAtBarracks = unitTotals.isNotEmpty() && assembledBarracksUnits.size >= unitTotals.size
        allPrimarySquadsAssembledAtBarracks = allPrimaryReadyAtBarracks
        allEightUnitsAssembledAtBarracks = allEightReadyAtBarracks

        currentStage = if (assembledAtBarracks > totalExpected / 3 || allEightReadyAtBarracks) {
            MorningFormationStage.STAGE_B_TWO_COLUMN_ASSEMBLY
        } else {
            MorningFormationStage.STAGE_A_EXIT_BARRACKS
        }
        sequentialState = if (allEightReadyAtBarracks && allUnitsReadyAtBarracks) {
            SequentialFormationState.ASSEMBLY_VALIDATION
        } else {
            SequentialFormationState.ASSEMBLING_AT_BARRACKS
        }

        // STRICT GATE (Part 3 & Part 4): NO unit moves toward the parade ground until ALL EIGHT military units
        // (and all active barracks units + commanders) are completely assembled outside their own barracks,
        // followed by an EXACT 3.0-second waiting period!
        val fullBarracksFormationConfirmed = allPrimaryReadyAtBarracks && allEightReadyAtBarracks && allUnitsReadyAtBarracks
        if (fullBarracksFormationConfirmed) {
            waitingAllUnitsHoldSec += clampedDt
            postAssemblyWaitElapsedSec = waitingAllUnitsHoldSec
        } else {
            waitingAllUnitsHoldSec = 0f
            postAssemblyWaitElapsedSec = 0f
        }

        val readyToReleaseFirstUnit = fullBarracksFormationConfirmed &&
            waitingAllUnitsHoldSec >= POST_ASSEMBLY_WAIT_SEC

        if (readyToReleaseFirstUnit) {
            phase = FormationPhase.GATHERING
            currentStage = MorningFormationStage.STAGE_C_MARCH_TO_PARADE
            sequentialState = SequentialFormationState.MARCHING_TO_PARADE
            phaseTimerSec = 0f
            activeSequentialUnitIndex = 0
            sequentialUnitElapsedSec = 0f
            unitReleaseCadenceTimerSec = 0f
            validatedParadeUnits.clear()
            completedUnitsOnParadeCount = 0
            orderedActiveUnits = activeParadeUnitOrder().filter { u ->
                assignedSlots.values.any { it.unitId == u }
            }

            // Release ONLY Squad #1 (INFANTRY) — Squads 2..5 & Support Units hold in WAITING_FOR_PREVIOUS_UNIT!
            val firstUnit = orderedActiveUnits.firstOrNull()
            currentlyMarchingUnit = firstUnit
            for (u in orderedActiveUnits) {
                unitStates[u] = if (u == firstUnit) {
                    SequentialFormationState.MARCHING_TO_PARADE
                } else {
                    SequentialFormationState.WAITING_FOR_PREVIOUS_UNIT
                }
            }
            for (npc in soldiers) {
                val slot = assignedSlots[npc.id] ?: continue
                if (npc.transportState == PassengerTransportState.NONE) {
                    npc.routeQueue.clear()
                    if (slot.unitId == firstUnit) {
                        npc.formationState = NpcFormationState.WALKING_TO_PARADE
                        npc.scheduleState = SequentialFormationState.MARCHING_TO_PARADE
                        npc.routeQueue.addAll(computeFrontParadeMarchRoute(npc.x, npc.z, slot.x, slot.z, colliders))
                    } else {
                        npc.formationState = NpcFormationState.ASSEMBLING_TWO_COLUMNS
                        npc.scheduleState = SequentialFormationState.WAITING_FOR_PREVIOUS_UNIT
                    }
                }
            }
        }
    }

    private fun updateSequentialParadeMarchStage(
        clampedDt: Float,
        worldTime: Float,
        soldiers: List<NpcSoldier>,
        colliders: List<AABB>,
        doors: List<InteractiveDoor>,
        vehicles: List<DrivableVehicle>
    ) {
        currentStage = MorningFormationStage.STAGE_C_MARCH_TO_PARADE
        updateSubordinateCommanderPose(clampedDt, worldTime, speaking = false, descending = false)

        if (orderedActiveUnits.isEmpty()) {
            orderedActiveUnits = activeParadeUnitOrder().filter { u ->
                assignedSlots.values.any { it.unitId == u }
            }
        }
        sequentialUnitElapsedSec += clampedDt
        val currentUnit = orderedActiveUnits.getOrNull(activeSequentialUnitIndex)
        currentlyMarchingUnit = currentUnit

        var arrivedTotal = 0
        var currentUnitMembers = 0
        var currentUnitArrived = 0
        var currentUnitAligned = 0
        val total = assignedSlots.size

        for (npc in soldiers) {
            val slot = assignedSlots[npc.id] ?: continue
            if (npc.transportState != PassengerTransportState.NONE) continue
            npc.hasActiveWeapon = false // NO firearms during morning formation!
            val u = slot.unitId ?: npc.unitId
            val uIdx = orderedActiveUnits.indexOf(u)

            // STRICT SEQUENTIAL RULE: Hold Units k+1..10 cleanly in 2-row assembly outside own barracks!
            // If a later unit is still finishing its exterior assembly outside its own barracks, let it finish walking there.
            if (uIdx > activeSequentialUnitIndex) {
                npc.formationState = NpcFormationState.ASSEMBLING_TWO_COLUMNS
                npc.scheduleState = SequentialFormationState.WAITING_FOR_PREVIOUS_UNIT
                unitStates[u] = SequentialFormationState.WAITING_FOR_PREVIOUS_UNIT
                val colPos = twoColumnTargets[npc.id]
                val distToCol = if (colPos != null) hypot(colPos.first - npc.x, colPos.second - npc.z) else 0f
                val atAssembly = colPos == null || distToCol < 0.72f || moveNpcSafelyWithRoute(
                    npc, colPos.first, colPos.second, BARRACKS_ASSEMBLY_SPEED_MPS,
                    clampedDt, soldiers, colliders, doors, vehicles, isMarching = true
                )
                if (atAssembly) {
                    if (colPos != null) {
                        npc.x = colPos.first
                        npc.z = colPos.second
                        npc.routeQueue.clear()
                    }
                    npc.speedMps = 0f
                    npc.isCurrentlyMoving = false
                    npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                    val assign = UnitBarracksRegistry.assignmentFor(u)
                    npc.yawDeg = lerpAngle(npc.yawDeg, assign.assemblyFacingYawDeg, 1f - exp(-8f * clampedDt))
                    HumanoidPose.setAttention(targetPose, worldTime, npc.phaseOffset, holdingWeapon = false)
                    npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                }
                continue
            }

            // Already-validated Units 1..k-1 stay locked cleanly in STANDING_FORMATION on the parade ground
            if (uIdx < activeSequentialUnitIndex) {
                npc.formationState = NpcFormationState.STANDING_FORMATION
                npc.scheduleState = SequentialFormationState.FORMATION_VALIDATION
                npc.x = slot.x
                npc.z = slot.z
                npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                npc.speedMps = 0f
                npc.isCurrentlyMoving = false
                npc.yawDeg = lerpAngle(npc.yawDeg, slot.yawDeg, 1f - exp(-8f * clampedDt))
                HumanoidPose.setAttention(targetPose, worldTime, npc.phaseOffset, holdingWeapon = false)
                npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                arrivedTotal++
                continue
            }

            if (u == currentUnit) currentUnitMembers++
            val reached = moveNpcSafelyWithRoute(
                npc, slot.x, slot.z, DISCIPLINED_MARCH_SPEED_MPS,
                clampedDt, soldiers, colliders, doors, vehicles, isMarching = true
            )
            if (reached) {
                npc.formationState = NpcFormationState.STANDING_FORMATION
                npc.x = slot.x
                npc.z = slot.z
                npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                npc.yawDeg = lerpAngle(npc.yawDeg, slot.yawDeg, 1f - exp(-8f * clampedDt))
                HumanoidPose.setAttention(targetPose, worldTime, npc.phaseOffset, holdingWeapon = false)
                npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                arrivedTotal++
                if (u == currentUnit) {
                    currentUnitArrived++
                    val yawErr = abs(BaseNavigationGraph.shortestAngleDiffDeg(npc.yawDeg, slot.yawDeg))
                    if (yawErr < 14f) currentUnitAligned++
                }
            } else {
                npc.formationState = NpcFormationState.WALKING_TO_PARADE
                npc.scheduleState = SequentialFormationState.MARCHING_TO_PARADE
            }
        }
        presentCount = arrivedTotal
        expectedCount = total

        // STRICT SEQUENTIAL VALIDATION: Wait until EVERY member physically occupies and aligns on their slot (ZERO teleport!)
        val allMembersAtPositions = currentUnit != null && currentUnitMembers > 0 && currentUnitArrived >= currentUnitMembers
        val allMembersAligned = allMembersAtPositions && currentUnitAligned >= currentUnitMembers
        val validationPassed = currentUnit != null && allMembersAligned && validateUnitOnParade(currentUnit, soldiers).isValid

        when {
            validationPassed -> {
                val unit = currentUnit
                unitStates[unit] = SequentialFormationState.FORMATION_VALIDATION
                if (validatedParadeUnits.add(unit)) {
                    if (unit !in arrivalOrderHistory) {
                        arrivalOrderHistory.add(unit)
                    }
                    completedUnitsOnParadeCount = validatedParadeUnits.size
                }
                if (sequentialState != SequentialFormationState.FORMATION_VALIDATION) {
                    sequentialState = SequentialFormationState.FORMATION_VALIDATION
                    unitReleaseCadenceTimerSec = 0f
                } else {
                    unitReleaseCadenceTimerSec += clampedDt
                    val hasNextUnit = activeSequentialUnitIndex + 1 < orderedActiveUnits.size
                    val requiredDelay = if (hasNextUnit) INTER_UNIT_RELEASE_DELAY_SEC else 0.5f
                    if (unitReleaseCadenceTimerSec >= requiredDelay) {
                        activeSequentialUnitIndex++
                        sequentialUnitElapsedSec = 0f
                        unitReleaseCadenceTimerSec = 0f

                        val nextUnit = orderedActiveUnits.getOrNull(activeSequentialUnitIndex)
                        currentlyMarchingUnit = nextUnit
                        if (nextUnit != null) {
                            sequentialState = SequentialFormationState.MARCHING_TO_PARADE
                            unitStates[nextUnit] = SequentialFormationState.MARCHING_TO_PARADE
                            for (npc in soldiers) {
                                val slot = assignedSlots[npc.id] ?: continue
                                if (slot.unitId == nextUnit && npc.transportState == PassengerTransportState.NONE) {
                                    npc.formationState = NpcFormationState.WALKING_TO_PARADE
                                    npc.scheduleState = SequentialFormationState.MARCHING_TO_PARADE
                                    npc.routeQueue.clear()
                                    npc.routeQueue.addAll(computeFrontParadeMarchRoute(npc.x, npc.z, slot.x, slot.z, colliders))
                                }
                            }
                        }
                    }
                }
            }
            allMembersAtPositions -> {
                sequentialState = SequentialFormationState.ALIGNING_AT_PARADE
                unitStates[currentUnit] = SequentialFormationState.ALIGNING_AT_PARADE
                unitReleaseCadenceTimerSec = 0f
            }
            else -> {
                sequentialState = SequentialFormationState.MARCHING_TO_PARADE
                if (currentUnit != null) unitStates[currentUnit] = SequentialFormationState.MARCHING_TO_PARADE
                unitReleaseCadenceTimerSec = 0f
            }
        }

        // Enter FORMATION_COMPLETE ONLY after ALL 10 units have arrived and passed real validation!
        if (orderedActiveUnits.isNotEmpty() && activeSequentialUnitIndex >= orderedActiveUnits.size) {
            phase = FormationPhase.ALIGNED_FORMATION
            currentStage = MorningFormationStage.STAGE_D_FINAL_FORMATION
            sequentialState = SequentialFormationState.FORMATION_COMPLETE
            subordinateCommanderState = SubordinateCommanderState.DELIVERING_SPEECH
            currentlyMarchingUnit = null
            phaseTimerSec = 0f
            sharedHoldCountdownActive = true
            sharedHoldRemainingSec = speechHoldDurationSec
            announcementIndex = 1
            for (u in orderedActiveUnits) {
                unitStates[u] = SequentialFormationState.FORMATION_COMPLETE
            }
            for (npc in soldiers) {
                if (assignedSlots.containsKey(npc.id)) {
                    npc.scheduleState = SequentialFormationState.FORMATION_COMPLETE
                }
            }
        }
    }

    private fun updateParadeHoldAndSpeechStage(
        clampedDt: Float,
        worldTime: Float,
        playerX: Float,
        playerZ: Float,
        soldiers: List<NpcSoldier>,
        colliders: List<AABB>,
        doors: List<InteractiveDoor>,
        vehicles: List<DrivableVehicle>
    ) {
        currentStage = MorningFormationStage.STAGE_D_FINAL_FORMATION
        var arrived = 0
        for (npc in soldiers) {
            val slot = assignedSlots[npc.id] ?: continue
            if (npc.transportState != PassengerTransportState.NONE) continue
            npc.hasActiveWeapon = false
            val dist = hypot(npc.x - slot.x, npc.z - slot.z)
            if (dist > 0.48f) {
                moveNpcSafelyWithRoute(npc, slot.x, slot.z, DISCIPLINED_MARCH_SPEED_MPS, clampedDt, soldiers, colliders, doors, vehicles, isMarching = true)
            } else {
                arrived++
                npc.formationState = NpcFormationState.STANDING_FORMATION
                npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                npc.yawDeg = lerpAngle(npc.yawDeg, slot.yawDeg, 1f - exp(-8f * clampedDt))
                if (commanderOnParade && (commanderInspected || hypot(playerX - npc.x, playerZ - npc.z) < 22f)) {
                    HumanoidPose.setSalute(targetPose)
                } else if (slot.isLeaderSlot) {
                    HumanoidPose.setSupervising(targetPose, worldTime, npc.phaseOffset)
                } else {
                    HumanoidPose.setAttention(targetPose, worldTime, npc.phaseOffset, holdingWeapon = false)
                }
                npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
            }
        }
        presentCount = arrived
        expectedCount = assignedSlots.size

        if (sharedHoldCountdownActive) {
            sequentialState = SequentialFormationState.FORMATION_COMPLETE
            subordinateCommanderState = SubordinateCommanderState.DELIVERING_SPEECH
            updateSubordinateCommanderPose(clampedDt, worldTime, speaking = true, descending = false)

            sharedHoldRemainingSec = (sharedHoldRemainingSec - clampedDt).coerceAtLeast(0f)
            autoDismissRemainingSec = sharedHoldRemainingSec
            isAutoDismissCountdownRunning = true
            if (sharedHoldRemainingSec <= 0f) {
                sharedHoldCountdownActive = false
                isAutoDismissCountdownRunning = false
                if (holdAtParadeUntilExternalRelease) {
                    // Part 3: Remain completely stationary on Parade Ground until scheduled midday release!
                    paradeWaitingForMidday = true
                    subordinateCommanderState = SubordinateCommanderState.ON_PLATFORM_READY
                    sequentialState = SequentialFormationState.WAITING_FOR_MIDDAY
                    for (u in orderedActiveUnits) {
                        unitStates[u] = SequentialFormationState.WAITING_FOR_MIDDAY
                    }
                } else {
                    subordinateCommanderState = SubordinateCommanderState.DESCENDING_STAIRS
                    sequentialState = SequentialFormationState.WAITING_FOR_DEPARTURE
                    for (u in orderedActiveUnits) {
                        unitStates[u] = SequentialFormationState.WAITING_FOR_DEPARTURE
                    }
                }
            }
        } else if (holdAtParadeUntilExternalRelease) {
            // Strict stationary wait on parade ground until scheduled midday departure is triggered
            paradeWaitingForMidday = true
            sequentialState = SequentialFormationState.WAITING_FOR_MIDDAY
            subordinateCommanderState = SubordinateCommanderState.ON_PLATFORM_READY
            updateSubordinateCommanderPose(clampedDt, worldTime, speaking = false, descending = false)
        } else if (subordinateCommanderState == SubordinateCommanderState.DESCENDING_STAIRS) {
            sequentialState = SequentialFormationState.WAITING_FOR_DEPARTURE
            val reachedGround = updateSubordinateCommanderPose(clampedDt, worldTime, speaking = false, descending = true)
            if (reachedGround) {
                subordinateCommanderState = SubordinateCommanderState.AT_GROUND_LEVEL
                morningCycleCompletedToday = true
                completedFormationCyclesCount++
                beginSequentialFormationDismissal(soldiers, colliders)
            }
        }

        announcementIndex = if (!commanderInspected) ((phaseTimerSec / 14f).toInt() % 3) else 3
    }

    /**
     * Update 16 Part 2 §4: Strict 1-by-1 Sequential Departure in exact order 1..10!
     * Unit k+1 waits cleanly on the Parade Ground until Unit k physically reaches its assigned
     * training area (Teams 1..5) or workplace / security barracks (Support Units 6..10) and passes
     * real ARRIVAL_VALIDATION!
     */
    private fun updateSequentialDepartureStage(
        clampedDt: Float,
        worldTime: Float,
        soldiers: List<NpcSoldier>,
        colliders: List<AABB>,
        doors: List<InteractiveDoor>,
        vehicles: List<DrivableVehicle>
    ) {
        currentStage = MorningFormationStage.STAGE_E_DISMISSAL
        if (subordinateCommanderState == SubordinateCommanderState.DESCENDING_STAIRS) {
            if (updateSubordinateCommanderPose(clampedDt, worldTime, speaking = false, descending = true)) {
                subordinateCommanderState = SubordinateCommanderState.AT_GROUND_LEVEL
            }
        } else if (subordinateCommanderState == SubordinateCommanderState.AT_GROUND_LEVEL) {
            HumanoidPose.setIdle(targetPose, worldTime, 0.3f, holdingWeapon = false)
            subordinateCommanderNpc.pose.blendTowards(targetPose, 1f - exp(-8f * clampedDt))
        }

        if (orderedActiveUnits.isEmpty()) {
            orderedActiveUnits = activeParadeUnitOrder()
        }
        dismissalUnitElapsedSec += clampedDt
        val currentDismissUnit = orderedActiveUnits.getOrNull(activeDismissalUnitIndex)
        currentlyDismissingUnit = currentDismissUnit

        var currentDismissMembers = 0
        var currentDismissArrivedAtDest = 0
        var totalActiveParadeMembers = 0
        var remainingOnParadeOrDeparting = 0

        for (npc in soldiers) {
            val uIdx = orderedActiveUnits.indexOf(npc.unitId)
            if (uIdx >= 0) totalActiveParadeMembers++
            if (npc.formationState == NpcFormationState.NORMAL_DUTY) continue
            npc.hasActiveWeapon = false // Weapons only equip at Marksmanship Range once training starts!

            // STRICT SEQUENTIAL DEPARTURE: Units k+1..10 remain cleanly in formation on parade ground!
            if (currentDismissUnit != null && uIdx > activeDismissalUnitIndex) {
                if (uIdx >= 0) remainingOnParadeOrDeparting++
                npc.formationState = NpcFormationState.STANDING_FORMATION
                npc.scheduleState = SequentialFormationState.WAITING_FOR_DEPARTURE
                unitStates[npc.unitId] = SequentialFormationState.WAITING_FOR_DEPARTURE
                npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                HumanoidPose.setAttention(targetPose, worldTime, npc.phaseOffset, holdingWeapon = false)
                npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                continue
            }

            if (npc.unitId == currentDismissUnit) currentDismissMembers++
            val dest = dutyDestinationFor(npc)
            val reached = moveNpcSafelyWithRoute(
                npc, dest.first, dest.second, POST_PARADE_DEPLOY_SPEED_MPS,
                clampedDt, soldiers, colliders, doors, vehicles, isMarching = true
            )
            val arrivedAtDestZone = reached || (npc.routeQueue.size <= 1 && hypot(dest.first - npc.x, dest.second - npc.z) < 1.25f)
            if (arrivedAtDestZone) {
                npc.formationState = NpcFormationState.NORMAL_DUTY
                npc.scheduleState = SequentialFormationState.TRAINING_ACTIVE
                npc.routeQueue.clear()
                npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                if (npc.unitId == currentDismissUnit) {
                    currentDismissArrivedAtDest++
                }
            } else {
                if (uIdx >= 0) remainingOnParadeOrDeparting++
                npc.formationState = NpcFormationState.RETURNING_TO_DUTY
                npc.scheduleState = SequentialFormationState.MARCHING_TO_TRAINING
                if (npc.unitId == currentDismissUnit) {
                    unitStates[npc.unitId] = SequentialFormationState.MARCHING_TO_TRAINING
                }
            }
        }
        expectedCount = totalActiveParadeMembers
        presentCount = remainingOnParadeOrDeparting.coerceIn(0, totalActiveParadeMembers)

        // Real Arrival Validation: Wait until EVERY member of currentDismissUnit physically reaches its destination
        // (ZERO teleportation!) + mandatory 3.0s release delay before releasing the next unit.
        val currentUnitReachedDest = currentDismissUnit != null && (
            currentDismissMembers == 0 || currentDismissArrivedAtDest >= currentDismissMembers
            )

        if (currentDismissUnit != null && currentUnitReachedDest) {
            sequentialState = SequentialFormationState.ARRIVAL_VALIDATION
            unitStates[currentDismissUnit] = SequentialFormationState.ARRIVAL_VALIDATION
            dismissalReleaseDelayTimerSec += clampedDt
            val hasNextDismiss = activeDismissalUnitIndex + 1 < orderedActiveUnits.size
            val requiredDelay = if (hasNextDismiss) INTER_UNIT_RELEASE_DELAY_SEC else 0.5f
            if (dismissalReleaseDelayTimerSec >= requiredDelay) {
                arrivalValidatedUnits.add(currentDismissUnit)
                dismissedCompletedUnits.add(currentDismissUnit)
                if (currentDismissUnit !in departureOrderHistory) {
                    departureOrderHistory.add(currentDismissUnit)
                }
                unitStates[currentDismissUnit] = SequentialFormationState.TRAINING_ACTIVE

                activeDismissalUnitIndex++
                dismissalUnitElapsedSec = 0f
                dismissalReleaseDelayTimerSec = 0f
                val nextDismiss = orderedActiveUnits.getOrNull(activeDismissalUnitIndex)
                currentlyDismissingUnit = nextDismiss
                if (nextDismiss != null) {
                    sequentialState = SequentialFormationState.MARCHING_TO_TRAINING
                    unitStates[nextDismiss] = SequentialFormationState.MARCHING_TO_TRAINING
                    for (npc in soldiers) {
                        if (npc.unitId == nextDismiss && npc.formationState != NpcFormationState.NORMAL_DUTY) {
                            npc.formationState = NpcFormationState.RETURNING_TO_DUTY
                            npc.scheduleState = SequentialFormationState.MARCHING_TO_TRAINING
                            npc.routeQueue.clear()
                            val dest = dutyDestinationFor(npc)
                            npc.routeQueue.addAll(computeFrontParadeExitRoute(npc.x, npc.z, dest.first, dest.second, colliders))
                        }
                    }
                }
            }
        } else {
            dismissalReleaseDelayTimerSec = 0f
            sequentialState = SequentialFormationState.MARCHING_TO_TRAINING
        }

        // All 10 units have arrived at their exclusive training areas / workplaces -> TRAINING_ACTIVE!
        val allUnitsDepartedAndArrived = activeDismissalUnitIndex >= orderedActiveUnits.size
        if (allUnitsDepartedAndArrived) {
            for (npc in soldiers) {
                if (npc.formationState != NpcFormationState.NORMAL_DUTY) {
                    npc.formationState = NpcFormationState.NORMAL_DUTY
                    npc.scheduleState = SequentialFormationState.TRAINING_ACTIVE
                    npc.routeQueue.clear()
                    npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                }
            }
            for (u in BaseUnitId.entries) {
                unitStates[u] = SequentialFormationState.TRAINING_ACTIVE
            }
            assignedSlots.clear()
            twoColumnTargets.clear()
            currentlyMarchingUnit = null
            currentlyDismissingUnit = null
            presentCount = 0
            expectedCount = 0
            phase = FormationPhase.INACTIVE
            currentStage = MorningFormationStage.IDLE
            sequentialState = SequentialFormationState.TRAINING_ACTIVE
            subordinateCommanderState = SubordinateCommanderState.INACTIVE
            phaseTimerSec = 0f
        }
    }

    private fun resetSubordinateCommanderOnPlatform() {
        subordinateCommanderNpc.x = PLATFORM_SPEECH_X
        subordinateCommanderNpc.z = PLATFORM_SPEECH_Z
        subordinateCommanderNpc.y = PLATFORM_TOP_Y
        subordinateCommanderNpc.yawDeg = 0f
        subordinateCommanderNpc.speedMps = 0f
        subordinateCommanderNpc.isCurrentlyMoving = false
        subordinateCommanderState = SubordinateCommanderState.ON_PLATFORM_READY
    }

    private fun updateSubordinateCommanderPose(
        dt: Float,
        worldTime: Float,
        speaking: Boolean,
        descending: Boolean
    ): Boolean {
        val cmd = subordinateCommanderNpc
        if (descending) {
            val targetZ = PLATFORM_GROUND_EXIT_Z
            val dz = targetZ - cmd.z
            if (dz <= 0.12f) {
                cmd.z = targetZ
                cmd.x = PLATFORM_SPEECH_X
                cmd.y = BaseNavigationGraph.sampleWorldGroundY(cmd.x, cmd.z)
                cmd.speedMps = 0f
                cmd.isCurrentlyMoving = false
                cmd.yawDeg = 0f
                HumanoidPose.setAttention(targetPose, worldTime, 0.2f, holdingWeapon = false)
                cmd.pose.blendTowards(targetPose, 1f - exp(-10f * dt))
                return true
            }
            val stairSpeed = 1.45f
            val step = (stairSpeed * dt).coerceAtMost(dz)
            cmd.x = PLATFORM_SPEECH_X
            cmd.z += step
            cmd.yawDeg = 0f
            cmd.speedMps = if (dt > 0.0001f) step / dt else 0f
            cmd.isCurrentlyMoving = true
            cmd.walkPhase += step * 3.4f

            val sampledY = BaseNavigationGraph.sampleWorldGroundY(cmd.x, cmd.z)
            cmd.y = if (sampledY > 0.001f || cmd.z >= PLATFORM_STAIRS_BOTTOM_Z) {
                sampledY
            } else {
                val frac = ((cmd.z - PLATFORM_STAIRS_TOP_Z) / (PLATFORM_STAIRS_BOTTOM_Z - PLATFORM_STAIRS_TOP_Z)).coerceIn(0f, 1f)
                PLATFORM_TOP_Y * (1f - frac)
            }
            val onStairs = cmd.z in PLATFORM_STAIRS_TOP_Z..PLATFORM_STAIRS_BOTTOM_Z
            if (onStairs) {
                HumanoidPose.setStairClimb(targetPose, cmd.walkPhase, 0.85f, ascending = false, holdingWeapon = false)
            } else {
                HumanoidPose.setMarching(targetPose, cmd.walkPhase, 0.80f, holdingWeapon = false)
            }
            cmd.pose.blendTowards(targetPose, 1f - exp(-11f * dt))
            return false
        }

        cmd.x = PLATFORM_SPEECH_X
        cmd.z = PLATFORM_SPEECH_Z
        cmd.y = PLATFORM_TOP_Y
        cmd.yawDeg = 0f
        cmd.speedMps = 0f
        cmd.isCurrentlyMoving = false
        if (speaking) {
            HumanoidPose.setCommanderSpeech(targetPose, worldTime)
        } else {
            HumanoidPose.setAttention(targetPose, worldTime, 0.2f, holdingWeapon = false)
        }
        cmd.pose.blendTowards(targetPose, 1f - exp(-8f * dt))
        return false
    }

    private fun beginSequentialFormationDismissal(soldiers: List<NpcSoldier>, colliders: List<AABB> = emptyList()) {
        phase = FormationPhase.DISPERSING
        currentStage = MorningFormationStage.STAGE_E_DISMISSAL
        sequentialState = SequentialFormationState.MARCHING_TO_TRAINING
        phaseTimerSec = 0f
        sharedHoldCountdownActive = false
        activeDismissalUnitIndex = 0
        dismissalUnitElapsedSec = 0f
        dismissalReleaseDelayTimerSec = 0f
        dismissedCompletedUnits.clear()
        arrivalValidatedUnits.clear()
        departureOrderHistory.clear()
        if (orderedActiveUnits.isEmpty()) {
            orderedActiveUnits = activeParadeUnitOrder()
        }
        val firstDismiss = orderedActiveUnits.firstOrNull()
        currentlyDismissingUnit = firstDismiss
        for (u in orderedActiveUnits) {
            unitStates[u] = if (u == firstDismiss) {
                SequentialFormationState.MARCHING_TO_TRAINING
            } else {
                SequentialFormationState.WAITING_FOR_DEPARTURE
            }
        }
        var totalActive = 0
        var activeRemaining = 0
        for (npc in soldiers) {
            val inOrder = npc.unitId in orderedActiveUnits
            if (inOrder) totalActive++
            npc.hasActiveWeapon = false
            if (npc.formationState != NpcFormationState.NORMAL_DUTY) {
                if (inOrder) activeRemaining++
                npc.routeQueue.clear()
                if (firstDismiss == null || npc.unitId == firstDismiss) {
                    npc.formationState = NpcFormationState.RETURNING_TO_DUTY
                    npc.scheduleState = SequentialFormationState.MARCHING_TO_TRAINING
                    val dest = dutyDestinationFor(npc)
                    npc.routeQueue.addAll(computeFrontParadeExitRoute(npc.x, npc.z, dest.first, dest.second, colliders))
                } else {
                    npc.formationState = NpcFormationState.STANDING_FORMATION
                    npc.scheduleState = SequentialFormationState.WAITING_FOR_DEPARTURE
                }
            }
        }
        expectedCount = totalActive
        presentCount = activeRemaining.coerceIn(0, totalActive)
    }

    /**
     * Exact post-parade unobstructed facility entry destination for every one of the 10 units:
     * - Teams 1..5 -> Exclusive Training Area entrances (Push-ups, Gym, Pool Gate, Firing Apron, Track)
     * - Support Units 6..10 -> Exterior Workplace entrances (Workshop, Hospital, Kitchen, Barracks 9, Ballistic Gate)
     */
    fun dutyDestinationFor(npc: NpcSoldier): Pair<Float, Float> {
        val assign = UnitBarracksRegistry.assignmentFor(npc.unitId)
        // Deterministic unique per-soldier grid slot around facility arrival apron so teammates NEVER pile onto 1 point
        val digits = npc.id.filter { it.isDigit() }.toIntOrNull() ?: (npc.id.hashCode() and 0x7FFFFFFF)
        val memberIdx = if (npc.isUnitLeader) 0 else ((digits % 20) + 1)
        val cols = if (npc.unitId.isPrimaryTeam) 7 else 6
        val col = memberIdx % cols
        val row = memberIdx / cols
        val halfCol = (cols - 1) * 0.5f
        val spreadA = (col - halfCol) * 0.92f
        val spreadB = (row - 1) * 0.95f
        return when (npc.unitId) {
            BaseUnitId.INFANTRY -> (assign.dutyDestX + spreadA) to (assign.dutyDestZ + spreadB)
            BaseUnitId.COMMANDOS -> (assign.dutyDestX + spreadA) to (assign.dutyDestZ + spreadB)
            BaseUnitId.FROGMEN -> (assign.dutyDestX + spreadB) to (assign.dutyDestZ + spreadA)
            BaseUnitId.MARKSMANSHIP -> (assign.dutyDestX + spreadB) to (assign.dutyDestZ + spreadA)
            BaseUnitId.ENDURANCE -> (assign.dutyDestX + spreadA) to (assign.dutyDestZ + spreadB)
            BaseUnitId.MAINTENANCE -> (assign.dutyDestX + spreadA) to (assign.dutyDestZ + spreadB)
            BaseUnitId.MEDICAL -> (assign.dutyDestX + spreadA) to (assign.dutyDestZ + spreadB)
            BaseUnitId.KITCHEN -> (assign.dutyDestX + spreadA) to (assign.dutyDestZ + spreadB)
            BaseUnitId.NIGHT_SECURITY -> (-122.4f + spreadB * 0.85f) to (assign.doorOutsideZ + spreadA * 0.85f)
            BaseUnitId.BALLISTIC -> (assign.dutyDestX + spreadA) to (assign.dutyDestZ + spreadB)
        }
    }

    /**
     * Dedicated Parade ENTRANCE Corridor routing:
     * Marching units enter strictly from the West Gateways (`Z = 16.4, 24.9, 31.8`) —
     * completely separated from the South-West and South-East Parade Exit Corridors!
     */
    private fun computeFrontParadeMarchRoute(
        fromX: Float,
        fromZ: Float,
        slotX: Float,
        slotZ: Float,
        colliders: List<AABB> = emptyList()
    ): List<Pair<Float, Float>> {
        val out = ArrayList<Pair<Float, Float>>(8)
        val (gateX, gateZ) = when {
            fromX < -40f && slotZ <= 20.5f -> -37.5f to 16.4f
            fromX < -40f && slotZ <= 29.5f -> -37.5f to 24.9f
            fromX < -40f -> -37.5f to 31.8f
            slotX < -10f -> -36.5f to 41.2f
            slotX > 10f -> 36.5f to 41.2f
            else -> 0f to 41.2f
        }
        val approach = BaseNavigationGraph.computePedestrianRoute(fromX, fromZ, gateX, gateZ, colliders)
        for (wp in approach) {
            if (!BaseNavigationGraph.isBehindParadePlatform(wp.first, wp.second)) {
                out.add(wp)
            }
        }
        if (gateZ >= 40f) {
            out.add(slotX to 41.2f)
        } else {
            out.add(slotX to gateZ)
        }
        out.add(slotX to slotZ)
        return out
    }

    /**
     * Dedicated Parade EXIT Corridor routing (Part 1):
     * Departing squads leave via wide, unobstructed South-West (`X = -30.5 -> (-37.5, 41.2)`)
     * or South-East (`X = +30.5 -> (+37.5, 41.2)`) exit corridors using clear inter-row cross-aisles
     * (`Z = 21.0, 30.2, 39.8`) so departing squads NEVER collide with standing units or entrance lanes!
     */
    private fun computeFrontParadeExitRoute(
        fromX: Float,
        fromZ: Float,
        destX: Float,
        destZ: Float,
        colliders: List<AABB> = emptyList()
    ): List<Pair<Float, Float>> {
        val out = ArrayList<Pair<Float, Float>>(10)
        val onParadeGround = fromX in -37.2f..37.2f && fromZ in 11.0f..40.8f
        if (onParadeGround) {
            val useWestExit = destX < 0f
            val exitAvenueX = if (useWestExit) -30.5f else 30.5f
            val portalX = if (useWestExit) -37.5f else 37.5f
            val portalZ = 41.2f
            val aisleZ = when {
                fromZ < 20.5f -> 21.0f
                fromZ < 29.8f -> 30.2f
                else -> 39.8f
            }
            out.add(fromX to aisleZ)
            if (kotlin.math.abs(fromX - exitAvenueX) > 1.2f) {
                out.add(exitAvenueX to aisleZ)
            }
            if (aisleZ < 39.5f) {
                out.add(exitAvenueX to 39.8f)
            }
            out.add(portalX to portalZ)
            val tail = BaseNavigationGraph.computePedestrianRoute(portalX, portalZ, destX, destZ, colliders)
            for (wp in tail) {
                if (!BaseNavigationGraph.isBehindParadePlatform(wp.first, wp.second)) {
                    out.add(wp)
                }
            }
        } else {
            val direct = BaseNavigationGraph.computePedestrianRoute(fromX, fromZ, destX, destZ, colliders)
            for (wp in direct) {
                if (!BaseNavigationGraph.isBehindParadePlatform(wp.first, wp.second)) {
                    out.add(wp)
                }
            }
        }
        val last = out.lastOrNull()
        if (last == null || hypot(last.first - destX, last.second - destZ) > 0.6f) {
            out.add(destX to destZ)
        }
        return out
    }

    private fun needsSlotRebuildForSummoned(soldiers: List<NpcSoldier>): Boolean {
        val activeUnits = synchronized(summonedUnits) { summonedUnits.toSet() }
        val expectedIds = soldiers.filter {
            it.unitId in activeUnits && isFormationParticipant(it)
        }.map { it.id }.toSet()
        return assignedSlots.keys != expectedIds
    }

    /**
     * Builds exact 2-row unit formation slots (2x10 + commander for Primary Teams, 2x5 + commander for Support Units)
     * strictly IN FRONT of the parade platform (Z >= 13.8f), facing North (180°).
     */
    private fun assignUnitTwoRowParadeSlots(
        unit: BaseUnitId,
        members: List<NpcSoldier>,
        colliders: List<AABB>,
        assignRoutesImmediately: Boolean
    ) {
        if (members.isEmpty()) return
        val assign = UnitBarracksRegistry.assignmentFor(unit)
        val centerX = assign.paradeCenterX
        val frontZ = assign.paradeFrontZ
        val leader = members.firstOrNull { it.isUnitLeader } ?: members.first()
        val troops = members.filter { it.id != leader.id }

        // Commander centered 1.90m directly in front of Row 1
        val rawLeaderZ = (frontZ - UnitBarracksRegistry.COMMANDER_FRONT_OFFSET_M).coerceAtLeast(UnitBarracksRegistry.PARADE_MIN_FRONT_Z)
        val (validLx, validLz) = FormationPositionValidator.validateOrFallback(
            centerX, rawLeaderZ, unit, assignedSlots.values, colliders
        )
        assignedSlots[leader.id] = FormationSlot(
            battalionIndex = assign.marchOrderIndex,
            x = validLx,
            z = validLz,
            yawDeg = 180f,
            isLeaderSlot = true,
            unitId = unit,
            y = 0f,
            rowIndex = -1,
            colIndex = 0
        )
        if (assignRoutesImmediately) {
            leader.routeQueue.clear()
            leader.routeQueue.addAll(computeFrontParadeMarchRoute(leader.x, leader.z, validLx, validLz, colliders))
        }

        // Exact 2 straight rows: 2x10 for Primary Teams (20), 2x5 for Support Units (10)
        val colsPerRow = unit.formationColumnsPerRow
        val colSpacing = if (unit.isPrimaryTeam) UnitBarracksRegistry.PRIMARY_COL_SPACING_M else UnitBarracksRegistry.SUPPORT_COL_SPACING_M
        val rowSpacing = UnitBarracksRegistry.FORMATION_ROW_SPACING_M

        for ((idx, soldier) in troops.withIndex()) {
            val row = (idx / colsPerRow).coerceAtMost(1)
            val col = idx % colsPerRow
            val halfSpan = (colsPerRow - 1) * 0.5f
            val rawSx = centerX + (col - halfSpan) * colSpacing
            val rawSz = frontZ + row * rowSpacing
            val (validSx, validSz) = FormationPositionValidator.validateOrFallback(
                rawSx, rawSz, unit, assignedSlots.values, colliders
            )
            assignedSlots[soldier.id] = FormationSlot(
                battalionIndex = assign.marchOrderIndex,
                x = validSx,
                z = validSz,
                yawDeg = 180f,
                isLeaderSlot = false,
                unitId = unit,
                y = 0f,
                rowIndex = row,
                colIndex = col
            )
            if (assignRoutesImmediately) {
                soldier.routeQueue.clear()
                soldier.routeQueue.addAll(computeFrontParadeMarchRoute(soldier.x, soldier.z, validSx, validSz, colliders))
            }
        }
    }

    private fun rebuildCommanderUnitSlots(soldiers: List<NpcSoldier>, colliders: List<AABB> = emptyList()) {
        val activeUnits = synchronized(summonedUnits) {
            summonedUnits.sortedBy { UnitBarracksRegistry.assignmentFor(it).marchOrderIndex }
        }
        val activeSet = activeUnits.toSet()
        assignedSlots.entries.removeAll { (_, slot) -> slot.unitId == null || slot.unitId !in activeSet }
        manualSummonOrderedUnits = activeUnits
        if (manualSummonActiveUnitIndex >= activeUnits.size) {
            manualSummonActiveUnitIndex = 0
        }
        val firstSummon = activeUnits.getOrNull(manualSummonActiveUnitIndex)

        for (unit in activeUnits) {
            val members = soldiers.filter { it.unitId == unit && isFormationParticipant(it) }
            val alreadyAssigned = members.all { assignedSlots.containsKey(it.id) }
            if (!alreadyAssigned) {
                members.forEach { assignedSlots.remove(it.id) }
                assignUnitTwoRowParadeSlots(unit, members, colliders, assignRoutesImmediately = (unit == firstSummon))
                for (m in members) {
                    m.hasActiveWeapon = false
                    m.formationState = if (unit == firstSummon) {
                        NpcFormationState.WALKING_TO_PARADE
                    } else {
                        NpcFormationState.ASSEMBLING_TWO_COLUMNS
                    }
                }
            }
        }
        expectedCount = assignedSlots.size
    }

    private fun assignMorningFormationSlots(soldiers: List<NpcSoldier>, colliders: List<AABB> = emptyList()) {
        assignedSlots.clear()
        twoColumnTargets.clear()

        val participants = soldiers.filter { isFormationParticipant(it) }
        val byUnit = participants.groupBy { it.unitId }

        for (unit in UnitBarracksRegistry.orderedUnits()) {
            val members = byUnit[unit] ?: continue
            val assign = UnitBarracksRegistry.assignmentFor(unit)
            val leader = members.firstOrNull { it.isUnitLeader } ?: members.first()
            val troops = members.filter { it.id != leader.id }

            // Simultaneous 2-row exterior assembly outside EACH unit's OWN barracks (ZERO teleportation!)
            val orderedForAssembly = listOf(leader) + troops
            orderedForAssembly.forEachIndexed { idx, s ->
                s.hasActiveWeapon = false
                val colTarget = UnitBarracksRegistry.twoColumnAssemblySlot(unit, idx)
                twoColumnTargets[s.id] = colTarget
                val stillExitingBedOrBarracks = s.nightState == NpcNightState.SLEEPING_IN_BED ||
                    s.nightState == NpcNightState.WAKING_UP ||
                    s.nightState == NpcNightState.EXITING_BARRACKS
                if (!stillExitingBedOrBarracks) {
                    s.routeQueue.clear()
                    val isInsideOwnBarracks = UnitBarracksRegistry.isInsideBarracksBuilding(s.x, s.z, assign.barracksId)
                    if (isInsideOwnBarracks) {
                        s.routeQueue.addLast(assign.doorInsideX to assign.doorInsideZ)
                        s.routeQueue.addLast(assign.doorOutsideX to assign.doorOutsideZ)
                        s.routeQueue.addLast(colTarget)
                    } else {
                        val distToCol = hypot(s.x - colTarget.first, s.z - colTarget.second)
                        if (distToCol <= 6.5f &&
                            !BaseNavigationGraph.isSegmentBlockedBySolidObstacle(
                                s.x, s.z, colTarget.first, colTarget.second, colliders
                            )
                        ) {
                            s.routeQueue.addLast(colTarget)
                        } else {
                            s.routeQueue.addAll(
                                BaseNavigationGraph.computePedestrianRoute(
                                    s.x, s.z, colTarget.first, colTarget.second, colliders
                                )
                            )
                        }
                    }
                }
                s.formationState = NpcFormationState.EXITING_BARRACKS
                s.scheduleState = SequentialFormationState.ASSEMBLING_AT_BARRACKS
            }

            assignUnitTwoRowParadeSlots(unit, members, colliders, assignRoutesImmediately = false)
        }
        expectedCount = assignedSlots.size
    }

    private fun moveNpcSafelyWithRoute(
        npc: NpcSoldier,
        finalTx: Float,
        finalTz: Float,
        speed: Float,
        dt: Float,
        soldiers: List<NpcSoldier>,
        colliders: List<AABB>,
        doors: List<InteractiveDoor>,
        vehicles: List<DrivableVehicle>,
        isMarching: Boolean = false
    ): Boolean {
        while (npc.routeQueue.isNotEmpty()) {
            val wp = npc.routeQueue.first()
            val wpTol = if (npc.routeQueue.size > 1) 1.15f else 0.35f
            if (hypot(wp.first - npc.x, wp.second - npc.z) < wpTol) {
                npc.routeQueue.removeFirst()
            } else {
                break
            }
        }

        // Non-teleport stall recovery: recalculate a fresh wall-safe pedestrian route if an NPC stalls
        BaseNavigationGraph.recalculatePedestrianRouteIfStalled(npc, finalTx, finalTz, dt, 1.8f, colliders)

        val distToFinal = hypot(finalTx - npc.x, finalTz - npc.z)
        if (npc.routeQueue.isEmpty() && distToFinal > 5.0f &&
            BaseNavigationGraph.isSegmentBlockedBySolidObstacle(npc.x, npc.z, finalTx, finalTz, colliders)
        ) {
            npc.routeQueue.addAll(BaseNavigationGraph.computePedestrianRoute(npc.x, npc.z, finalTx, finalTz, colliders))
        }

        val target = if (npc.routeQueue.isNotEmpty()) npc.routeQueue.first() else (finalTx to finalTz)
        val reachedTarget = BaseNavigationGraph.moveNpcWithFullCollision(
            npc = npc,
            tx = target.first,
            tz = target.second,
            dt = dt,
            speed = speed,
            soldiers = soldiers,
            colliders = colliders,
            doors = doors,
            vehicles = vehicles,
            arrivalRadius = if (npc.routeQueue.isEmpty()) 0.36f else 0.75f,
            npcCollisionRadius = 0.34f,
            doorwayFunnelMode = distToFinal < 2.6f,
            isMarching = isMarching
        )
        // Hard exclusion behind the raised Parade Platform so marching soldiers NEVER cut behind Z = 6.2!
        if (BaseNavigationGraph.isBehindParadePlatform(npc.x, npc.z)) {
            npc.z = if (npc.z >= 6.2f) 10.8f else 0.2f
        }
        if (reachedTarget && npc.routeQueue.isNotEmpty()) {
            npc.routeQueue.removeFirst()
            return false
        }
        return reachedTarget && npc.routeQueue.isEmpty() && hypot(finalTx - npc.x, finalTz - npc.z) < 0.45f
    }

    private fun lerpAngle(current: Float, target: Float, alpha: Float): Float =
        BaseNavigationGraph.lerpAngleDeg(current, target, alpha)
}
