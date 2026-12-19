package com.example.world

import com.example.engine.AABB
import com.example.engine.HumanoidPose
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot

/**
 * Update 11: Every distinct military & support unit across IRON BASE.
 * Each unit owns its own uniform identity, unit leader, and cleanly separated parade-ground formation block.
 */
enum class BaseUnitId(
    val code: String,
    val labelEn: String,
    val labelAr: String,
    val badgeColorArgb: Long
) {
    BASE_SECURITY("SEC", "Base Security", "أمن القاعدة", 0xFFD9A652),
    AIR_DEFENSE("ADF", "Air-Defense Unit", "وحدة الدفاع الجوي", 0xFF4CA8B8),
    MISSILE_UNIT("MSL", "Missile Unit", "وحدة الصواريخ", 0xFFD65E45),
    LOGISTICS("LOG", "Logistics Personnel", "أفراد الإمداد والتموين", 0xFFC8A054),
    MAINTENANCE("MNT", "Maintenance Personnel", "أفراد الصيانة", 0xFF6B8CB8),
    MEDICAL("MED", "Medical Staff", "الطاقم الطبي", 0xFF4FB8A8),
    TRAINING("TRN", "Training Personnel", "وحدة التدريب", 0xFF6FA35A),
    AIRFIELD("AIR", "Airfield Personnel", "طاقم المطار", 0xFF5694D6),
    ADMIN_HQ("ADM", "Administrative Staff", "الطاقم الإداري", 0xFF9EA874)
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
 * Update 13 Part 1 §6: Explicit 5-stage Barracks-to-Parade Automatic Morning Formation lifecycle.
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
 * Update 15 Part 1: Explicit finite state machine guaranteeing simultaneous barracks assembly,
 * strict 1-by-1 sequential unit marching with real arrival detection, 180s Subordinate Commander
 * speech from the raised parade platform, stair descent, and sequential post-speech dismissal.
 */
enum class SequentialFormationState {
    INACTIVE,
    ASSEMBLING_AT_BARRACKS,
    WAITING_FOR_ALL_UNITS,
    UNIT_MARCHING,
    UNIT_ALIGNING,
    UNIT_READY,
    NEXT_UNIT_RELEASED,
    FORMATION_COMPLETE,
    COMMANDER_SPEECH,
    DISMISSAL_SEQUENCE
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
    val y: Float = 0f
)

/**
 * Update 13 Part 1 §6: Dedicated Barracks Assignment per Military Unit.
 * Guarantees every unit owns its own enterable barracks building, doorway exit, two-column exterior
 * assembly apron, consistent uniform, and strictly exclusive parade ground formation block.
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
    val unitUniform: com.example.engine.SoldierAppearance
)

object UnitBarracksRegistry {
    // Parade Ground strictly IN FRONT of Reviewing Stand stairs (Z = 10.3) and NORTH of South Cross Road (Z = 44.5)
    const val PARADE_PLATFORM_FRONT_EDGE_Z = 10.3f
    const val PARADE_MIN_FRONT_Z = 13.8f
    const val PARADE_MAX_Z = 43.2f
    const val PARADE_MIN_X = -36.5f
    const val PARADE_MAX_X = 36.5f

    val ASSIGNMENTS: Map<BaseUnitId, UnitBarracksAssignment> = listOf(
        UnitBarracksAssignment(
            unit = BaseUnitId.BASE_SECURITY,
            barracksId = "barracks_1",
            barracksNameEn = "Barracks 01 — Base Security",
            barracksNameAr = "الثكنة ٠١ — أمن القاعدة",
            doorInsideX = -105f, doorInsideZ = -11.2f,
            doorOutsideX = -105f, doorOutsideZ = -7.8f,
            assemblyOriginX = -105f, assemblyOriginZ = -5.2f,
            assemblyFacingYawDeg = 90f,
            marchOrderIndex = 0,
            paradeCenterX = -25.0f, paradeFrontZ = 16.0f,
            unitUniform = com.example.engine.SoldierAppearance.GUARD_HEAVY
        ),
        UnitBarracksAssignment(
            unit = BaseUnitId.TRAINING,
            barracksId = "barracks_2",
            barracksNameEn = "Barracks 02 — Training Unit",
            barracksNameAr = "الثكنة ٠٢ — وحدة التدريب",
            doorInsideX = -67f, doorInsideZ = -11.2f,
            doorOutsideX = -67f, doorOutsideZ = -7.8f,
            assemblyOriginX = -67f, assemblyOriginZ = -5.2f,
            assemblyFacingYawDeg = 90f,
            marchOrderIndex = 1,
            paradeCenterX = 0.0f, paradeFrontZ = 16.0f,
            unitUniform = com.example.engine.SoldierAppearance.REGULAR_OLIVE
        ),
        UnitBarracksAssignment(
            unit = BaseUnitId.ADMIN_HQ,
            barracksId = "barracks_9",
            barracksNameEn = "Barracks 09 — HQ Admin Staff",
            barracksNameAr = "الثكنة ٠٩ — طاقم القيادة والإدارة",
            doorInsideX = -124.2f, doorInsideZ = 3.5f,
            doorOutsideX = -120.8f, doorOutsideZ = 3.5f,
            assemblyOriginX = -118.2f, assemblyOriginZ = 3.5f,
            assemblyFacingYawDeg = 90f,
            marchOrderIndex = 2,
            paradeCenterX = 25.0f, paradeFrontZ = 16.0f,
            unitUniform = com.example.engine.SoldierAppearance.ADMIN_OFFICER
        ),
        UnitBarracksAssignment(
            unit = BaseUnitId.AIR_DEFENSE,
            barracksId = "barracks_3",
            barracksNameEn = "Barracks 03 — Air Defense Unit",
            barracksNameAr = "الثكنة ٠٣ — وحدة الدفاع الجوي",
            doorInsideX = -105f, doorInsideZ = 18.2f,
            doorOutsideX = -105f, doorOutsideZ = 14.8f,
            assemblyOriginX = -105f, assemblyOriginZ = 12.2f,
            assemblyFacingYawDeg = 90f,
            marchOrderIndex = 3,
            paradeCenterX = -25.0f, paradeFrontZ = 26.5f,
            unitUniform = com.example.engine.SoldierAppearance.AIR_DEFENSE_UNIT
        ),
        UnitBarracksAssignment(
            unit = BaseUnitId.MISSILE_UNIT,
            barracksId = "barracks_4",
            barracksNameEn = "Barracks 04 — Missile Unit",
            barracksNameAr = "الثكنة ٠٤ — وحدة الصواريخ",
            doorInsideX = -67f, doorInsideZ = 18.2f,
            doorOutsideX = -67f, doorOutsideZ = 14.8f,
            assemblyOriginX = -67f, assemblyOriginZ = 12.2f,
            assemblyFacingYawDeg = 90f,
            marchOrderIndex = 4,
            paradeCenterX = 0.0f, paradeFrontZ = 26.5f,
            unitUniform = com.example.engine.SoldierAppearance.MISSILE_UNIT
        ),
        UnitBarracksAssignment(
            unit = BaseUnitId.AIRFIELD,
            barracksId = "barracks_8",
            barracksNameEn = "Barracks 08 — Airfield Crew",
            barracksNameAr = "الثكنة ٠٨ — طاقم المطار",
            doorInsideX = -67f, doorInsideZ = 34.0f,
            doorOutsideX = -67f, doorOutsideZ = 31.0f,
            assemblyOriginX = -67f, assemblyOriginZ = 29.2f,
            assemblyFacingYawDeg = 90f,
            marchOrderIndex = 5,
            paradeCenterX = 25.0f, paradeFrontZ = 26.5f,
            unitUniform = com.example.engine.SoldierAppearance.AIRFIELD_CREW
        ),
        UnitBarracksAssignment(
            unit = BaseUnitId.LOGISTICS,
            barracksId = "barracks_5",
            barracksNameEn = "Barracks 05 — Logistics Unit",
            barracksNameAr = "الثكنة ٠٥ — وحدة الإمداد",
            doorInsideX = -105f, doorInsideZ = -29.0f,
            doorOutsideX = -105f, doorOutsideZ = -26.0f,
            assemblyOriginX = -105f, assemblyOriginZ = -24.2f,
            assemblyFacingYawDeg = 90f,
            marchOrderIndex = 6,
            paradeCenterX = -25.0f, paradeFrontZ = 36.8f,
            unitUniform = com.example.engine.SoldierAppearance.LOGISTICS_CREW
        ),
        UnitBarracksAssignment(
            unit = BaseUnitId.MAINTENANCE,
            barracksId = "barracks_6",
            barracksNameEn = "Barracks 06 — Maintenance Crew",
            barracksNameAr = "الثكنة ٠٦ — طاقم الصيانة",
            doorInsideX = -67f, doorInsideZ = -29.0f,
            doorOutsideX = -67f, doorOutsideZ = -26.0f,
            assemblyOriginX = -67f, assemblyOriginZ = -24.2f,
            assemblyFacingYawDeg = 90f,
            marchOrderIndex = 7,
            paradeCenterX = 0.0f, paradeFrontZ = 36.8f,
            unitUniform = com.example.engine.SoldierAppearance.MAINTENANCE_TECH
        ),
        UnitBarracksAssignment(
            unit = BaseUnitId.MEDICAL,
            barracksId = "barracks_7",
            barracksNameEn = "Barracks 07 — Medical Staff",
            barracksNameAr = "الثكنة ٠٧ — الطاقم الطبي",
            doorInsideX = -105f, doorInsideZ = 34.0f,
            doorOutsideX = -105f, doorOutsideZ = 31.0f,
            assemblyOriginX = -105f, assemblyOriginZ = 29.2f,
            assemblyFacingYawDeg = 90f,
            marchOrderIndex = 8,
            paradeCenterX = 25.0f, paradeFrontZ = 36.8f,
            unitUniform = com.example.engine.SoldierAppearance.MEDICAL_NURSE
        )
    ).associateBy { it.unit }

    fun assignmentFor(unit: BaseUnitId): UnitBarracksAssignment =
        ASSIGNMENTS.getValue(unit)

    /** Computes deterministic two-column assembly coordinates outside a unit's own barracks. */
    fun twoColumnAssemblySlot(unit: BaseUnitId, memberIndex: Int): Pair<Float, Float> {
        val a = assignmentFor(unit)
        val col = memberIndex % 2
        val rank = memberIndex / 2
        val colOffset = (col - 0.5f) * 1.35f
        val rankOffset = rank * 1.35f
        // Assemble cleanly parallel to the pedestrian walkway outside each unit's own barracks
        return if (a.barracksId == "barracks_9") {
            (a.assemblyOriginX + rankOffset).coerceIn(-120f, -108f) to (a.assemblyOriginZ + colOffset)
        } else {
            (a.assemblyOriginX + (rank - 1.5f) * 1.35f).coerceIn(-118f, -54f) to (a.assemblyOriginZ + colOffset)
        }
    }
}

/**
 * Update 13 Part 1 §6: Strict Formation Position Validation System.
 * Verifies every assigned slot is:
 * 1. Strictly inside the assigned unit's parade area (never overlapping another unit)
 * 2. Strictly IN FRONT of the parade platform (Z >= PARADE_MIN_FRONT_Z, never behind Z <= 10.3)
 * 3. Strictly north of vehicle road South Cross Avenue (Z <= PARADE_MAX_Z)
 * 4. Flat ground-aligned (y = 0f), clear of buildings, walls, platform colliders & occupied slots.
 */
object FormationPositionValidator {
    const val MIN_SLOT_SEPARATION_M = 1.92f

    fun isSlotValid(
        x: Float,
        z: Float,
        unit: BaseUnitId,
        occupiedSlots: Collection<FormationSlot>,
        colliders: List<AABB>
    ): Boolean {
        if (x < UnitBarracksRegistry.PARADE_MIN_X || x > UnitBarracksRegistry.PARADE_MAX_X) return false
        if (z < UnitBarracksRegistry.PARADE_MIN_FRONT_Z || z > UnitBarracksRegistry.PARADE_MAX_Z) return false
        // Must remain inside this unit's dedicated parade block corridor
        val a = UnitBarracksRegistry.assignmentFor(unit)
        if (kotlin.math.abs(x - a.paradeCenterX) > 10.8f) return false
        if (z < a.paradeFrontZ - 2.35f || z > a.paradeFrontZ + 7.2f) return false

        // Must never intersect any solid building, wall, platform, or prop collider
        for (box in colliders) {
            if (box.maxY < 0.30f || box.minY > 1.85f) continue
            val pad = 0.55f
            if (x in (box.minX - pad)..(box.maxX + pad) && z in (box.minZ - pad)..(box.maxZ + pad)) {
                return false
            }
        }

        // Must not overlap any already assigned slot
        for (other in occupiedSlots) {
            if (hypot(x - other.x, z - other.z) < MIN_SLOT_SEPARATION_M) {
                return false
            }
        }
        return true
    }

    /** Returns validated (x, z) inside the SAME unit's parade block, falling back to nearest valid slot if blocked. */
    fun validateOrFallback(
        desiredX: Float,
        desiredZ: Float,
        unit: BaseUnitId,
        occupiedSlots: Collection<FormationSlot>,
        colliders: List<AABB>
    ): Pair<Float, Float> {
        val a = UnitBarracksRegistry.assignmentFor(unit)
        val clampedX = desiredX.coerceIn(a.paradeCenterX - 10.5f, a.paradeCenterX + 10.5f)
            .coerceIn(UnitBarracksRegistry.PARADE_MIN_X, UnitBarracksRegistry.PARADE_MAX_X)
        val clampedZ = desiredZ.coerceIn(a.paradeFrontZ - 2.25f, a.paradeFrontZ + 6.6f)
            .coerceIn(UnitBarracksRegistry.PARADE_MIN_FRONT_Z, UnitBarracksRegistry.PARADE_MAX_Z)

        if (isSlotValid(clampedX, clampedZ, unit, occupiedSlots, colliders)) {
            return clampedX to clampedZ
        }

        // Deterministic fine-grid search inside the SAME unit's block for the closest clean unoccupied slot
        var bestX = clampedX
        var bestZ = clampedZ
        var bestDist = Float.MAX_VALUE
        for (dzStep in 0..13) {
            val cz = (a.paradeFrontZ + dzStep * 0.50f).coerceAtMost(UnitBarracksRegistry.PARADE_MAX_Z)
            for (dxStep in -21..21) {
                val cx = (a.paradeCenterX + dxStep * 0.50f).coerceIn(UnitBarracksRegistry.PARADE_MIN_X, UnitBarracksRegistry.PARADE_MAX_X)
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
 * Phase 09 + Update 11 + Update 13: Unified 5-Stage Barracks-to-Parade Morning Formation
 * & Commander Unit Summoning Coordinator.
 */
class MorningFormationCoordinator {

    companion object {
        const val AUTO_DISMISS_TIMEOUT_SEC = 180.0f // Exact 3 minutes real elapsed time
        const val COMMANDER_SPEECH_DURATION_SEC = 180.0f // Exact 3-minute briefing from parade platform
        const val DISCIPLINED_MARCH_SPEED_MPS = 1.95f // Disciplined military march (NOT running!)
        const val BARRACKS_ASSEMBLY_SPEED_MPS = 1.85f
        const val PLATFORM_TOP_Y = 1.05f
        const val PLATFORM_SPEECH_X = 0.0f
        const val PLATFORM_SPEECH_Z = 6.75f
        const val PLATFORM_STAIRS_TOP_Z = 8.40f
        const val PLATFORM_STAIRS_BOTTOM_Z = 10.65f
        const val PLATFORM_GROUND_EXIT_Z = 12.40f
    }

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

    // Persistent Subordinate Commander NPC who stands on the raised Parade Platform, delivers the
    // 180-second speech independent of player distance, and descends the central platform stairs
    // before unit dismissal begins (keeps PLAYER_COMMANDER uniform 100% exclusive to the player!).
    val subordinateCommanderNpc: NpcSoldier = NpcSoldier(
        id = "parade_subordinate_commander",
        displayName = "Parade Executive Officer",
        role = NpcRole.OFFICER_SCHEDULE,
        appearance = com.example.engine.SoldierAppearance.LEADER_OFFICER,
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
        unitId = BaseUnitId.ADMIN_HQ,
        isUnitLeader = true
    )

    // Persistent Commander Summon state & 3-minute real-time away countdown
    private val summonedUnits = LinkedHashSet<BaseUnitId>()
    private val dismissingUnits = LinkedHashSet<BaseUnitId>()
    @Volatile var isCommanderSummonActive: Boolean = false; private set
    @Volatile var autoDismissRemainingSec: Float = AUTO_DISMISS_TIMEOUT_SEC; private set
    @Volatile var isAutoDismissCountdownRunning: Boolean = false; private set
    private var lastAutoDismissCountedUnits: Boolean = false

    // Update 14 + Update 15: Strict Sequential Unit Departure, Speech Countdown & Sequential Dismissal
    @Volatile var activeSequentialUnitIndex: Int = 0; private set
    @Volatile var completedUnitsOnParadeCount: Int = 0; private set
    @Volatile var sharedHoldCountdownActive: Boolean = false; private set
    @Volatile var sharedHoldRemainingSec: Float = COMMANDER_SPEECH_DURATION_SEC; private set
    @Volatile var completedFormationCyclesCount: Int = 0; private set
    @Volatile var currentlyMarchingUnit: BaseUnitId? = null; private set
    @Volatile var currentlyDismissingUnit: BaseUnitId? = null; private set
    private var sequentialUnitElapsedSec: Float = 0f
    private var unitReleaseCadenceTimerSec: Float = 0f
    private var waitingAllUnitsHoldSec: Float = 0f
    private var orderedActiveUnits: List<BaseUnitId> = emptyList()
    private val validatedParadeUnits = LinkedHashSet<BaseUnitId>()
    private val assembledBarracksUnits = LinkedHashSet<BaseUnitId>()
    private var activeDismissalUnitIndex: Int = 0
    private var dismissalUnitElapsedSec: Float = 0f
    private val dismissedCompletedUnits = LinkedHashSet<BaseUnitId>()
    private var morningCycleCompletedToday: Boolean = false

    private var manualOverrideTimer: Float = 0f
    private val assignedSlots = HashMap<String, FormationSlot>()
    private val twoColumnTargets = HashMap<String, Pair<Float, Float>>()
    private val unitSummariesCache = HashMap<BaseUnitId, UnitSummonSummary>()
    private val targetPose = HumanoidPose()
    private val pushScratch = FloatArray(2)

    fun validatedParadeUnitsSnapshot(): Set<BaseUnitId> = validatedParadeUnits.toSet()
    fun assembledBarracksUnitsSnapshot(): Set<BaseUnitId> = assembledBarracksUnits.toSet()
    fun dismissedCompletedUnitsSnapshot(): Set<BaseUnitId> = dismissedCompletedUnits.toSet()
    fun isSubordinateCommanderVisible(): Boolean =
        subordinateCommanderState != SubordinateCommanderState.INACTIVE && phase != FormationPhase.INACTIVE

    fun marchingUnitsCount(soldiers: List<NpcSoldier>): Int =
        soldiers.filter { it.formationState == NpcFormationState.WALKING_TO_PARADE }
            .map { it.unitId }
            .distinct()
            .size

    private val announcementsEn = listOf(
        "06:45 — Units assembling on Central Parade Ground for morning roll call.",
        "Daily Operations Briefing: Airfield flight ops, motor pool checks, and perimeter patrols active.",
        "Commander Summon Active — Assigned units holding parade formation until dismissed.",
        "Commander inspection complete — units standing ready for further orders."
    )

    private val announcementsAr = listOf(
        "06:45 — تجمع الوحدات في ساحة العرض المركزية للطابور الصباحي.",
        "إيجاز العمليات اليومي: عمليات المطار وصيانة الأسطول ودوريات المحيط في حالة جاهزية.",
        "استدعاء القائد نشط — الوحدات المحددة تحافظ على التشكيل حتى صدور أمر الانصراف.",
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
        return BaseUnitId.entries.map { unit ->
            val members = soldiers.filter { it.unitId == unit && it.role != NpcRole.HOSPITAL_PATIENT_BED && it.role != NpcRole.HOSPITAL_PATIENT_WAITING }
            val arrived = members.count { it.formationState == NpcFormationState.STANDING_FORMATION }
            val walking = members.count { it.formationState == NpcFormationState.WALKING_TO_PARADE }
            val status = when {
                unit in summonedSnap -> when {
                    members.isNotEmpty() && arrived >= members.size -> UnitSummonStatus.IN_FORMATION
                    walking > 0 || arrived > 0 -> UnitSummonStatus.FORMING
                    else -> UnitSummonStatus.ORDERED
                }
                unit in dismissingSnap -> UnitSummonStatus.DISMISSING
                else -> UnitSummonStatus.IDLE
            }
            UnitSummonSummary(unit, status, members.size, arrived)
        }
    }

    fun summonUnit(unit: BaseUnitId, soldiers: List<NpcSoldier>? = null) {
        synchronized(summonedUnits) {
            dismissingUnits.remove(unit)
            summonedUnits.add(unit)
            isCommanderSummonActive = true
            autoDismissRemainingSec = AUTO_DISMISS_TIMEOUT_SEC
            isAutoDismissCountdownRunning = false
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

    fun summonUnits(units: Collection<BaseUnitId>, soldiers: List<NpcSoldier>? = null) {
        if (units.isEmpty()) return
        synchronized(summonedUnits) {
            for (u in units) {
                dismissingUnits.remove(u)
                summonedUnits.add(u)
            }
            isCommanderSummonActive = true
            autoDismissRemainingSec = AUTO_DISMISS_TIMEOUT_SEC
            isAutoDismissCountdownRunning = false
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
        summonUnits(BaseUnitId.entries, soldiers)
    }

    fun dismissUnit(unit: BaseUnitId, soldiers: List<NpcSoldier>) {
        val remainingEmpty: Boolean
        synchronized(summonedUnits) {
            if (!summonedUnits.remove(unit)) return
            dismissingUnits.add(unit)
            remainingEmpty = summonedUnits.isEmpty()
            if (remainingEmpty) {
                isCommanderSummonActive = false
                isAutoDismissCountdownRunning = false
                autoDismissRemainingSec = AUTO_DISMISS_TIMEOUT_SEC
            }
        }
        for (npc in soldiers) {
            if (npc.unitId == unit) {
                assignedSlots.remove(npc.id)
                if (npc.formationState != NpcFormationState.NORMAL_DUTY) {
                    npc.formationState = NpcFormationState.RETURNING_TO_DUTY
                    npc.routeQueue.clear()
                    npc.routeQueue.addAll(BaseNavigationGraph.computeRoadRoute(npc.x, npc.z, npc.homeX, npc.homeZ))
                }
            }
        }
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
            isCommanderSummonActive = false
            isAutoDismissCountdownRunning = false
            autoDismissRemainingSec = AUTO_DISMISS_TIMEOUT_SEC
        }
        manualOverrideTimer = 0f
        assignedSlots.clear()
        expectedCount = 0
        for (npc in soldiers) {
            if (npc.formationState != NpcFormationState.NORMAL_DUTY) {
                npc.formationState = NpcFormationState.RETURNING_TO_DUTY
                npc.routeQueue.clear()
                npc.routeQueue.addAll(BaseNavigationGraph.computeRoadRoute(npc.x, npc.z, npc.homeX, npc.homeZ))
            }
        }
        if (phase != FormationPhase.INACTIVE) {
            phase = FormationPhase.DISPERSING
            currentStage = MorningFormationStage.STAGE_E_DISMISSAL
            phaseTimerSec = 0f
        }
    }

    fun triggerManualFormation(durationSec: Float = 65f) {
        manualOverrideTimer = durationSec
        if (phase == FormationPhase.INACTIVE || phase == FormationPhase.DISPERSING) {
            phase = FormationPhase.PREPARATION
            currentStage = MorningFormationStage.STAGE_A_EXIT_BARRACKS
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

    fun isFormationParticipant(npc: NpcSoldier): Boolean {
        if (npc.isFixedEntranceGuard) return false
        if (npc.transportState != PassengerTransportState.NONE) return false
        return when (npc.role) {
            NpcRole.TRAIN_GROUP_A,
            NpcRole.TRAIN_GROUP_A_LEADER,
            NpcRole.TRAIN_GROUP_B,
            NpcRole.TRAIN_GROUP_B_LEADER,
            NpcRole.TRAIN_GROUP_C_RANGE,
            NpcRole.TRAIN_GROUP_C_LEADER,
            NpcRole.BASE_PATROL,
            NpcRole.TROOP_WAITING_SOLDIER,
            NpcRole.BASE_RUNNER -> true
            else -> false
        }
    }

    /**
     * Checks whether the commander is within the Parade Ground & Reviewing Stand inspection area.
     */
    fun isCommanderInParadeArea(playerX: Float, playerZ: Float): Boolean =
        (playerX in -40f..40f) && (playerZ in 2f..44f)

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

        // Update 11: Real-elapsed 3-minute automatic dismissal timer when Commander summons units & leaves area
        val hasSummoned = synchronized(summonedUnits) { summonedUnits.isNotEmpty() }
        if (hasSummoned) {
            isCommanderSummonActive = true
            if (commanderOnParade) {
                // Commander is present (or returned before timeout) -> cancel & reset 3-minute countdown!
                autoDismissRemainingSec = AUTO_DISMISS_TIMEOUT_SEC
                isAutoDismissCountdownRunning = false
            } else {
                isAutoDismissCountdownRunning = true
                autoDismissRemainingSec = (autoDismissRemainingSec - clampedDt).coerceAtLeast(0f)
                if (autoDismissRemainingSec <= 0f) {
                    // Exact 3 minutes elapsed while away -> automatically dismiss all summoned units cleanly!
                    dismissAllUnits(soldiers)
                }
            }
        } else {
            isCommanderSummonActive = false
            isAutoDismissCountdownRunning = false
            autoDismissRemainingSec = AUTO_DISMISS_TIMEOUT_SEC
        }

        val activeSummonedAfterCheck = synchronized(summonedUnits) { summonedUnits.isNotEmpty() }

        // Handle individually dismissed units walking back to their normal duties (manual summon dismiss)
        var anyManualDismissWalking = false
        if (phase != FormationPhase.DISPERSING) {
            for (npc in soldiers) {
                if (npc.formationState == NpcFormationState.RETURNING_TO_DUTY) {
                    val reached = moveNpcSafelyWithRoute(npc, npc.homeX, npc.homeZ, DISCIPLINED_MARCH_SPEED_MPS, clampedDt, colliders, doors, vehicles, isMarching = true)
                    if (reached) {
                        npc.formationState = NpcFormationState.NORMAL_DUTY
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

        // Commander Summon Mode takes priority and HOLDS formation persistently until dismissed!
        if (activeSummonedAfterCheck) {
            if (assignedSlots.isEmpty() || needsSlotRebuildForSummoned(soldiers)) {
                rebuildCommanderUnitSlots(soldiers, colliders)
            }
            var arrived = 0
            val total = assignedSlots.size
            for (npc in soldiers) {
                val slot = assignedSlots[npc.id] ?: continue
                if (npc.transportState != PassengerTransportState.NONE) continue
                if (npc.formationState == NpcFormationState.NORMAL_DUTY || npc.formationState == NpcFormationState.RETURNING_TO_DUTY) {
                    npc.formationState = NpcFormationState.WALKING_TO_PARADE
                }
                val reached = moveNpcSafelyWithRoute(npc, slot.x, slot.z, DISCIPLINED_MARCH_SPEED_MPS, clampedDt, colliders, doors, vehicles, isMarching = true)
                if (reached) {
                    npc.formationState = NpcFormationState.STANDING_FORMATION
                    npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                    npc.yawDeg = lerpAngle(npc.yawDeg, slot.yawDeg, 1f - exp(-8f * clampedDt))
                    if (commanderOnParade && (commanderInspected || hypot(playerX - npc.x, playerZ - npc.z) < 28f)) {
                        HumanoidPose.setSalute(targetPose)
                    } else if (slot.isLeaderSlot) {
                        HumanoidPose.setSupervising(targetPose, worldTime, npc.phaseOffset)
                    } else {
                        HumanoidPose.setAttention(targetPose, worldTime, npc.phaseOffset, holdingWeapon = npc.hasActiveWeapon)
                    }
                    npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                    arrived++
                } else {
                    npc.formationState = NpcFormationState.WALKING_TO_PARADE
                }
            }
            presentCount = arrived
            expectedCount = total
            phase = if (total > 0 && arrived >= total) FormationPhase.ALIGNED_FORMATION else FormationPhase.GATHERING
            currentStage = if (phase == FormationPhase.ALIGNED_FORMATION) {
                MorningFormationStage.STAGE_D_FINAL_FORMATION
            } else {
                MorningFormationStage.STAGE_C_MARCH_TO_PARADE
            }
            sequentialState = if (phase == FormationPhase.ALIGNED_FORMATION) {
                SequentialFormationState.FORMATION_COMPLETE
            } else {
                SequentialFormationState.UNIT_MARCHING
            }
            announcementIndex = if (commanderInspected) 3 else 2
            return
        }

        // Update 15 Part 1: Simultaneous Barracks 2-Rank Assembly -> Strict 1-by-1 Sequential March ->
        // Subordinate Commander 180s Speech -> Platform Stairs Descent -> Sequential Unit Dismissal!
        if (!isMorningWindow && manualOverrideTimer <= 0f) {
            morningCycleCompletedToday = false
        }
        val shouldRun = !isNightTime && ((isMorningWindow && !morningCycleCompletedToday) || manualOverrideTimer > 0f)
        if (!shouldRun) {
            if (phase != FormationPhase.INACTIVE && phase != FormationPhase.DISPERSING) {
                beginSequentialFormationDismissal(soldiers)
            }
        } else {
            if (phase == FormationPhase.INACTIVE) {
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
                sharedHoldRemainingSec = COMMANDER_SPEECH_DURATION_SEC
                sequentialUnitElapsedSec = 0f
                unitReleaseCadenceTimerSec = 0f
                waitingAllUnitsHoldSec = 0f
                validatedParadeUnits.clear()
                assembledBarracksUnits.clear()
                dismissedCompletedUnits.clear()
                activeDismissalUnitIndex = 0
                dismissalUnitElapsedSec = 0f
                resetSubordinateCommanderOnPlatform()
                assignMorningFormationSlots(soldiers, colliders)
            }
        }

        if (phase == FormationPhase.INACTIVE) {
            currentStage = MorningFormationStage.IDLE
            sequentialState = SequentialFormationState.INACTIVE
            subordinateCommanderState = SubordinateCommanderState.INACTIVE
            currentlyMarchingUnit = null
            currentlyDismissingUnit = null
            presentCount = 0
            expectedCount = 0
            return
        }

        phaseTimerSec += clampedDt

        when (phase) {
            FormationPhase.PREPARATION -> {
                if (assignedSlots.isEmpty()) assignMorningFormationSlots(soldiers, colliders)
                announcementIndex = 0
                // Keep Subordinate Commander poised on the raised platform awaiting units
                updateSubordinateCommanderPose(clampedDt, worldTime, speaking = false, descending = false)

                // Simultaneous 2-rank assembly outside EACH unit's OWN dedicated barracks
                val unitTotals = HashMap<BaseUnitId, Int>()
                val unitArrived = HashMap<BaseUnitId, Int>()
                var assembledAtBarracks = 0
                val totalExpected = assignedSlots.size

                for (npc in soldiers) {
                    val slot = assignedSlots[npc.id] ?: continue
                    if (npc.transportState != PassengerTransportState.NONE) continue
                    val u = slot.unitId ?: npc.unitId
                    unitTotals[u] = (unitTotals[u] ?: 0) + 1
                    val colPos = twoColumnTargets[npc.id] ?: continue
                    val reached = moveNpcSafelyWithRoute(
                        npc, colPos.first, colPos.second, BARRACKS_ASSEMBLY_SPEED_MPS,
                        clampedDt, colliders, doors, vehicles, isMarching = true
                    )
                    if (reached) {
                        npc.formationState = NpcFormationState.ASSEMBLING_TWO_COLUMNS
                        npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                        val assign = UnitBarracksRegistry.assignmentFor(u)
                        npc.yawDeg = lerpAngle(npc.yawDeg, assign.assemblyFacingYawDeg, 1f - exp(-8f * clampedDt))
                        HumanoidPose.setAttention(targetPose, worldTime, npc.phaseOffset, holdingWeapon = npc.hasActiveWeapon)
                        npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                        assembledAtBarracks++
                        unitArrived[u] = (unitArrived[u] ?: 0) + 1
                    } else {
                        npc.formationState = NpcFormationState.EXITING_BARRACKS
                    }
                }

                assembledBarracksUnits.clear()
                for ((u, tot) in unitTotals) {
                    if (tot > 0 && (unitArrived[u] ?: 0) >= tot) {
                        assembledBarracksUnits.add(u)
                    }
                }

                val allUnitsReadyAtBarracks = unitTotals.isNotEmpty() && assembledBarracksUnits.size >= unitTotals.size
                currentStage = if (assembledAtBarracks > totalExpected / 3) {
                    MorningFormationStage.STAGE_B_TWO_COLUMN_ASSEMBLY
                } else {
                    MorningFormationStage.STAGE_A_EXIT_BARRACKS
                }
                sequentialState = if (allUnitsReadyAtBarracks) {
                    SequentialFormationState.WAITING_FOR_ALL_UNITS
                } else {
                    SequentialFormationState.ASSEMBLING_AT_BARRACKS
                }

                if (allUnitsReadyAtBarracks) {
                    waitingAllUnitsHoldSec += clampedDt
                }

                // Wait for REAL arrival of ALL units at their own barracks before releasing Unit #1!
                // (Generous 85s emergency stall safeguard prevents infinite deadlock only if player parks a tank in a doorway.)
                val readyToReleaseFirstUnit = (allUnitsReadyAtBarracks && waitingAllUnitsHoldSec >= 0.8f) ||
                    (phaseTimerSec >= 85.0f && totalExpected > 0)

                if (readyToReleaseFirstUnit) {
                    phase = FormationPhase.GATHERING
                    currentStage = MorningFormationStage.STAGE_C_MARCH_TO_PARADE
                    sequentialState = SequentialFormationState.UNIT_MARCHING
                    phaseTimerSec = 0f
                    activeSequentialUnitIndex = 0
                    sequentialUnitElapsedSec = 0f
                    unitReleaseCadenceTimerSec = 0f
                    validatedParadeUnits.clear()
                    completedUnitsOnParadeCount = 0
                    orderedActiveUnits = assignedSlots.values
                        .mapNotNull { it.unitId }
                        .distinct()
                        .sortedBy { UnitBarracksRegistry.assignmentFor(it).marchOrderIndex }

                    // Release ONLY Unit #1 — every other unit remains cleanly in 2-rank assembly outside its barracks!
                    val firstUnit = orderedActiveUnits.firstOrNull()
                    currentlyMarchingUnit = firstUnit
                    for (npc in soldiers) {
                        val slot = assignedSlots[npc.id] ?: continue
                        if (npc.transportState == PassengerTransportState.NONE) {
                            npc.routeQueue.clear()
                            if (slot.unitId == firstUnit) {
                                npc.formationState = NpcFormationState.WALKING_TO_PARADE
                                npc.routeQueue.addAll(computeFrontParadeMarchRoute(npc.x, npc.z, slot.x, slot.z))
                            } else {
                                npc.formationState = NpcFormationState.ASSEMBLING_TWO_COLUMNS
                            }
                        }
                    }
                }
            }

            FormationPhase.GATHERING -> {
                currentStage = MorningFormationStage.STAGE_C_MARCH_TO_PARADE
                updateSubordinateCommanderPose(clampedDt, worldTime, speaking = false, descending = false)

                if (orderedActiveUnits.isEmpty()) {
                    orderedActiveUnits = assignedSlots.values
                        .mapNotNull { it.unitId }
                        .distinct()
                        .sortedBy { UnitBarracksRegistry.assignmentFor(it).marchOrderIndex }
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
                    val u = slot.unitId ?: npc.unitId
                    val uIdx = orderedActiveUnits.indexOf(u)

                    // STRICT SEQUENTIAL RULE: Hold all units whose turn has NOT arrived yet outside their own barracks!
                    if (uIdx > activeSequentialUnitIndex) {
                        npc.formationState = NpcFormationState.ASSEMBLING_TWO_COLUMNS
                        npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                        val assign = UnitBarracksRegistry.assignmentFor(u)
                        npc.yawDeg = lerpAngle(npc.yawDeg, assign.assemblyFacingYawDeg, 1f - exp(-8f * clampedDt))
                        HumanoidPose.setAttention(targetPose, worldTime, npc.phaseOffset, holdingWeapon = npc.hasActiveWeapon)
                        npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                        continue
                    }

                    // Already-validated units stay locked cleanly in STANDING_FORMATION on the parade ground
                    if (uIdx < activeSequentialUnitIndex) {
                        npc.formationState = NpcFormationState.STANDING_FORMATION
                        npc.x = slot.x
                        npc.z = slot.z
                        npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                        npc.speedMps = 0f
                        npc.isCurrentlyMoving = false
                        npc.yawDeg = lerpAngle(npc.yawDeg, slot.yawDeg, 1f - exp(-8f * clampedDt))
                        HumanoidPose.setAttention(targetPose, worldTime, npc.phaseOffset, holdingWeapon = npc.hasActiveWeapon)
                        npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                        arrivedTotal++
                        continue
                    }

                    if (u == currentUnit) currentUnitMembers++
                    val reached = moveNpcSafelyWithRoute(
                        npc, slot.x, slot.z, DISCIPLINED_MARCH_SPEED_MPS,
                        clampedDt, colliders, doors, vehicles, isMarching = true
                    )
                    if (reached) {
                        npc.formationState = NpcFormationState.STANDING_FORMATION
                        npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                        npc.yawDeg = lerpAngle(npc.yawDeg, slot.yawDeg, 1f - exp(-8f * clampedDt))
                        HumanoidPose.setAttention(targetPose, worldTime, npc.phaseOffset, holdingWeapon = npc.hasActiveWeapon)
                        npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                        arrivedTotal++
                        if (u == currentUnit) {
                            currentUnitArrived++
                            val yawErr = kotlin.math.abs(((slot.yawDeg - npc.yawDeg + 540f) % 360f) - 180f)
                            if (yawErr < 14f) currentUnitAligned++
                        }
                    } else {
                        npc.formationState = NpcFormationState.WALKING_TO_PARADE
                    }
                }
                presentCount = arrivedTotal
                expectedCount = total

                // Explicit sequential sub-states: UNIT_MARCHING -> UNIT_ALIGNING -> UNIT_READY -> NEXT_UNIT_RELEASED
                val allMembersAtPositions = currentUnit != null && currentUnitMembers > 0 && currentUnitArrived >= currentUnitMembers
                val allMembersAligned = allMembersAtPositions && currentUnitAligned >= currentUnitMembers
                val stallGuardTriggered = currentUnit != null && sequentialUnitElapsedSec >= 110.0f

                when {
                    allMembersAligned || stallGuardTriggered -> {
                        if (stallGuardTriggered) {
                            // Settle any blocked straggler of currentUnit onto its validated slot before releasing next unit
                            for (npc in soldiers) {
                                val slot = assignedSlots[npc.id] ?: continue
                                if (slot.unitId == currentUnit && npc.formationState != NpcFormationState.STANDING_FORMATION) {
                                    npc.x = slot.x
                                    npc.z = slot.z
                                    npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                                    npc.yawDeg = slot.yawDeg
                                    npc.speedMps = 0f
                                    npc.isCurrentlyMoving = false
                                    npc.routeQueue.clear()
                                    npc.formationState = NpcFormationState.STANDING_FORMATION
                                }
                            }
                        }
                        if (sequentialState != SequentialFormationState.UNIT_READY &&
                            sequentialState != SequentialFormationState.NEXT_UNIT_RELEASED
                        ) {
                            sequentialState = SequentialFormationState.UNIT_READY
                            unitReleaseCadenceTimerSec = 0f
                        } else {
                            unitReleaseCadenceTimerSec += clampedDt
                            if (unitReleaseCadenceTimerSec >= 0.45f) {
                                sequentialState = SequentialFormationState.NEXT_UNIT_RELEASED
                                validatedParadeUnits.add(currentUnit)
                                completedUnitsOnParadeCount = validatedParadeUnits.size
                                activeSequentialUnitIndex++
                                sequentialUnitElapsedSec = 0f
                                unitReleaseCadenceTimerSec = 0f

                                val nextUnit = orderedActiveUnits.getOrNull(activeSequentialUnitIndex)
                                currentlyMarchingUnit = nextUnit
                                if (nextUnit != null) {
                                    sequentialState = SequentialFormationState.UNIT_MARCHING
                                    for (npc in soldiers) {
                                        val slot = assignedSlots[npc.id] ?: continue
                                        if (slot.unitId == nextUnit && npc.transportState == PassengerTransportState.NONE) {
                                            npc.formationState = NpcFormationState.WALKING_TO_PARADE
                                            npc.routeQueue.clear()
                                            npc.routeQueue.addAll(computeFrontParadeMarchRoute(npc.x, npc.z, slot.x, slot.z))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    allMembersAtPositions -> {
                        sequentialState = SequentialFormationState.UNIT_ALIGNING
                    }
                    else -> {
                        sequentialState = SequentialFormationState.UNIT_MARCHING
                    }
                }

                // Enter FORMATION_COMPLETE -> COMMANDER_SPEECH ONLY after the FINAL unit has arrived & validated!
                if (orderedActiveUnits.isNotEmpty() && activeSequentialUnitIndex >= orderedActiveUnits.size) {
                    phase = FormationPhase.ALIGNED_FORMATION
                    currentStage = MorningFormationStage.STAGE_D_FINAL_FORMATION
                    sequentialState = SequentialFormationState.COMMANDER_SPEECH
                    subordinateCommanderState = SubordinateCommanderState.DELIVERING_SPEECH
                    currentlyMarchingUnit = null
                    phaseTimerSec = 0f
                    sharedHoldCountdownActive = true
                    sharedHoldRemainingSec = COMMANDER_SPEECH_DURATION_SEC // Exact shared 180.0s speech!
                    announcementIndex = 1
                }
            }

            FormationPhase.ALIGNED_FORMATION -> {
                currentStage = MorningFormationStage.STAGE_D_FINAL_FORMATION
                var arrived = 0
                for (npc in soldiers) {
                    val slot = assignedSlots[npc.id] ?: continue
                    if (npc.transportState != PassengerTransportState.NONE) continue
                    val dist = hypot(npc.x - slot.x, npc.z - slot.z)
                    if (dist > 0.48f) {
                        moveNpcSafelyWithRoute(npc, slot.x, slot.z, DISCIPLINED_MARCH_SPEED_MPS, clampedDt, colliders, doors, vehicles, isMarching = true)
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
                            HumanoidPose.setAttention(targetPose, worldTime, npc.phaseOffset, holdingWeapon = npc.hasActiveWeapon)
                        }
                        npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                    }
                }
                presentCount = arrived
                expectedCount = assignedSlots.size

                // Stage D: Subordinate Commander 180s Speech — runs on ONE shared timer completely
                // independent of player distance, camera angle, or interior/exterior state!
                if (sharedHoldCountdownActive) {
                    sequentialState = SequentialFormationState.COMMANDER_SPEECH
                    subordinateCommanderState = SubordinateCommanderState.DELIVERING_SPEECH
                    updateSubordinateCommanderPose(clampedDt, worldTime, speaking = true, descending = false)

                    sharedHoldRemainingSec = (sharedHoldRemainingSec - clampedDt).coerceAtLeast(0f)
                    autoDismissRemainingSec = sharedHoldRemainingSec
                    isAutoDismissCountdownRunning = true
                    if (sharedHoldRemainingSec <= 0f) {
                        sharedHoldCountdownActive = false
                        isAutoDismissCountdownRunning = false
                        subordinateCommanderState = SubordinateCommanderState.DESCENDING_STAIRS
                    }
                } else if (subordinateCommanderState == SubordinateCommanderState.DESCENDING_STAIRS) {
                    // Subordinate Commander MUST descend the central platform stairs to ground level
                    // BEFORE sequential unit dismissal starts!
                    val reachedGround = updateSubordinateCommanderPose(clampedDt, worldTime, speaking = false, descending = true)
                    if (reachedGround) {
                        subordinateCommanderState = SubordinateCommanderState.AT_GROUND_LEVEL
                        morningCycleCompletedToday = true
                        completedFormationCyclesCount++
                        beginSequentialFormationDismissal(soldiers)
                    }
                }

                if (!commanderInspected) {
                    announcementIndex = ((phaseTimerSec / 14f).toInt() % 3)
                } else {
                    announcementIndex = 3
                }
            }

            FormationPhase.DISPERSING -> {
                currentStage = MorningFormationStage.STAGE_E_DISMISSAL
                sequentialState = SequentialFormationState.DISMISSAL_SEQUENCE
                // Keep Subordinate Commander standing cleanly at ground level beside the stairs during dismissal
                if (subordinateCommanderState == SubordinateCommanderState.DESCENDING_STAIRS) {
                    if (updateSubordinateCommanderPose(clampedDt, worldTime, speaking = false, descending = true)) {
                        subordinateCommanderState = SubordinateCommanderState.AT_GROUND_LEVEL
                    }
                } else if (subordinateCommanderState == SubordinateCommanderState.AT_GROUND_LEVEL) {
                    HumanoidPose.setIdle(targetPose, worldTime, 0.3f, holdingWeapon = false)
                    subordinateCommanderNpc.pose.blendTowards(targetPose, 1f - exp(-8f * clampedDt))
                }

                if (orderedActiveUnits.isEmpty()) {
                    orderedActiveUnits = BaseUnitId.entries.sortedBy { UnitBarracksRegistry.assignmentFor(it).marchOrderIndex }
                }
                dismissalUnitElapsedSec += clampedDt
                val currentDismissUnit = orderedActiveUnits.getOrNull(activeDismissalUnitIndex)
                currentlyDismissingUnit = currentDismissUnit

                var currentDismissMembers = 0
                var currentDismissArrived = 0
                var currentDismissClearedParade = 0
                var anyStillReturning = false

                for (npc in soldiers) {
                    if (npc.formationState == NpcFormationState.NORMAL_DUTY) continue
                    val uIdx = orderedActiveUnits.indexOf(npc.unitId)
                    // Hold later units cleanly at attention on the parade ground ONLY if they are already on the parade ground!
                    if (currentDismissUnit != null && uIdx > activeDismissalUnitIndex &&
                        npc.z >= UnitBarracksRegistry.PARADE_MIN_FRONT_Z - 0.5f
                    ) {
                        npc.formationState = NpcFormationState.STANDING_FORMATION
                        npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                        HumanoidPose.setAttention(targetPose, worldTime, npc.phaseOffset, holdingWeapon = npc.hasActiveWeapon)
                        npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                        anyStillReturning = true
                        continue
                    }

                    if (npc.unitId == currentDismissUnit) currentDismissMembers++
                    val dutyDest = dutyDestinationFor(npc)
                    val reached = moveNpcSafelyWithRoute(
                        npc, dutyDest.first, dutyDest.second, DISCIPLINED_MARCH_SPEED_MPS,
                        clampedDt, colliders, doors, vehicles, isMarching = true
                    )
                    if (reached) {
                        npc.formationState = NpcFormationState.NORMAL_DUTY
                        npc.routeQueue.clear()
                        npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                        if (npc.unitId == currentDismissUnit) {
                            currentDismissArrived++
                            currentDismissClearedParade++
                        }
                    } else {
                        npc.formationState = NpcFormationState.RETURNING_TO_DUTY
                        anyStillReturning = true
                        if (npc.unitId == currentDismissUnit &&
                            (npc.x < -37.5f || npc.x > 37.5f || npc.z > 42.0f || npc.z < 12.0f)
                        ) {
                            currentDismissClearedParade++
                        }
                    }
                }

                // Release next dismissing unit sequentially once current unit has cleared the parade ground (or arrived / 20s cadence)
                if (currentDismissUnit != null &&
                    (currentDismissMembers == 0 ||
                        currentDismissArrived >= currentDismissMembers ||
                        (currentDismissClearedParade >= currentDismissMembers && dismissalUnitElapsedSec >= 4.0f) ||
                        dismissalUnitElapsedSec >= 22.0f)
                ) {
                    dismissedCompletedUnits.add(currentDismissUnit)
                    activeDismissalUnitIndex++
                    dismissalUnitElapsedSec = 0f
                    val nextDismiss = orderedActiveUnits.getOrNull(activeDismissalUnitIndex)
                    currentlyDismissingUnit = nextDismiss
                    if (nextDismiss != null) {
                        for (npc in soldiers) {
                            if (npc.unitId == nextDismiss && npc.formationState != NpcFormationState.NORMAL_DUTY) {
                                npc.formationState = NpcFormationState.RETURNING_TO_DUTY
                                npc.routeQueue.clear()
                                val dest = dutyDestinationFor(npc)
                                npc.routeQueue.addAll(computeFrontParadeExitRoute(npc.x, npc.z, dest.first, dest.second))
                            }
                        }
                    }
                }

                val allUnitsReleased = activeDismissalUnitIndex >= orderedActiveUnits.size
                val allDismissed = allUnitsReleased && (!anyStillReturning || dismissalUnitElapsedSec >= 35.0f)
                if (allDismissed || phaseTimerSec > 210f) {
                    for (npc in soldiers) {
                        if (npc.formationState != NpcFormationState.NORMAL_DUTY) {
                            npc.formationState = NpcFormationState.NORMAL_DUTY
                            npc.routeQueue.clear()
                            npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                        }
                    }
                    assignedSlots.clear()
                    twoColumnTargets.clear()
                    validatedParadeUnits.clear()
                    assembledBarracksUnits.clear()
                    currentlyMarchingUnit = null
                    currentlyDismissingUnit = null
                    presentCount = 0
                    expectedCount = 0
                    phase = FormationPhase.INACTIVE
                    currentStage = MorningFormationStage.IDLE
                    sequentialState = SequentialFormationState.INACTIVE
                    subordinateCommanderState = SubordinateCommanderState.INACTIVE
                    phaseTimerSec = 0f
                }
            }

            FormationPhase.INACTIVE -> {
                currentStage = MorningFormationStage.IDLE
                sequentialState = SequentialFormationState.INACTIVE
            }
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

    /**
     * Updates the Subordinate Commander NPC on the raised Parade Platform (ready, delivering 180s speech,
     * or walking smoothly down the central front platform stairs to ground level).
     * Returns `true` when descent reaches ground level (`AT_GROUND_LEVEL`).
     */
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

            // Real stair elevation: prefer registered floorZone sample, else exact linear ramp matching BaseCoreZonesBuilder!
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

    private fun beginSequentialFormationDismissal(soldiers: List<NpcSoldier>) {
        phase = FormationPhase.DISPERSING
        currentStage = MorningFormationStage.STAGE_E_DISMISSAL
        sequentialState = SequentialFormationState.DISMISSAL_SEQUENCE
        phaseTimerSec = 0f
        sharedHoldCountdownActive = false
        activeDismissalUnitIndex = 0
        dismissalUnitElapsedSec = 0f
        dismissedCompletedUnits.clear()
        if (orderedActiveUnits.isEmpty()) {
            orderedActiveUnits = assignedSlots.values
                .mapNotNull { it.unitId }
                .distinct()
                .sortedBy { UnitBarracksRegistry.assignmentFor(it).marchOrderIndex }
        }
        val firstDismiss = orderedActiveUnits.firstOrNull()
        currentlyDismissingUnit = firstDismiss
        for (npc in soldiers) {
            if (npc.formationState != NpcFormationState.NORMAL_DUTY) {
                npc.routeQueue.clear()
                if (firstDismiss == null || npc.unitId == firstDismiss) {
                    npc.formationState = NpcFormationState.RETURNING_TO_DUTY
                    val dest = dutyDestinationFor(npc)
                    npc.routeQueue.addAll(computeFrontParadeExitRoute(npc.x, npc.z, dest.first, dest.second))
                } else {
                    npc.formationState = NpcFormationState.STANDING_FORMATION
                }
            }
        }
    }

    /** Assigns realistic distinct post-formation daily duty destinations per unit. */
    private fun dutyDestinationFor(npc: NpcSoldier): Pair<Float, Float> = when (npc.unitId) {
        BaseUnitId.TRAINING -> -86f to 75.5f
        BaseUnitId.MEDICAL -> 64f to 56.8f
        BaseUnitId.LOGISTICS -> 132f to 56.0f
        BaseUnitId.MAINTENANCE -> 62f to 24.0f
        BaseUnitId.AIRFIELD -> 156f to 2.0f
        BaseUnitId.AIR_DEFENSE -> -72f to -44.0f
        BaseUnitId.MISSILE_UNIT -> 70f to -44.0f
        BaseUnitId.ADMIN_HQ -> npc.homeX to npc.homeZ
        BaseUnitId.BASE_SECURITY -> npc.homeX to npc.homeZ
    }

    /**
     * Computes a direct front-entry pedestrian march route from barracks assembly onto the Parade Ground
     * strictly IN FRONT of the raised Parade Platform (`Z >= 16.0`), NEVER detouring behind `Z = 6.2`
     * and NEVER taking unnecessary 50m south loops when approaching directly from West Barracks.
     */
    private fun computeFrontParadeMarchRoute(fromX: Float, fromZ: Float, slotX: Float, slotZ: Float): List<Pair<Float, Float>> {
        val entryZ = slotZ.coerceIn(16.0f, 38.0f)
        val out = ArrayList<Pair<Float, Float>>(6)
        if (fromX < -40f) {
            // West Barracks direct column march: head to West Spine (-44, entryZ) -> West Parade Entry (-36.5, entryZ) -> slot
            if (fromZ < 12.0f) {
                out.add(-44.0f to fromZ.coerceAtLeast(-6.0f))
            }
            out.add(-44.0f to entryZ)
            out.add(-36.5f to entryZ)
            out.add(slotX to slotZ)
            return out
        }
        val gateX = when {
            slotX < -10f -> -36.5f
            slotX > 10f -> 36.5f
            else -> 0f
        }
        val approach = BaseNavigationGraph.computePedestrianRoute(fromX, fromZ, gateX, 41.2f)
        for (wp in approach) {
            if (!BaseNavigationGraph.isBehindParadePlatform(wp.first, wp.second)) {
                out.add(wp)
            }
        }
        out.add(slotX to 41.2f)
        out.add(slotX to slotZ)
        return out
    }

    /** Computes a front-exit pedestrian route off the Parade Ground (NEVER behind the platform!). */
    private fun computeFrontParadeExitRoute(fromX: Float, fromZ: Float, destX: Float, destZ: Float): List<Pair<Float, Float>> {
        val out = ArrayList<Pair<Float, Float>>()
        out.add(fromX.coerceIn(-36f, 36f) to 41.2f)
        val tail = BaseNavigationGraph.computePedestrianRoute(fromX.coerceIn(-36f, 36f), 41.2f, destX, destZ)
        for (wp in tail) {
            if (!BaseNavigationGraph.isBehindParadePlatform(wp.first, wp.second)) {
                out.add(wp)
            }
        }
        return out
    }

    private fun needsSlotRebuildForSummoned(soldiers: List<NpcSoldier>): Boolean {
        val activeUnits = synchronized(summonedUnits) { summonedUnits.toSet() }
        val expectedIds = soldiers.filter {
            it.unitId in activeUnits &&
                it.role != NpcRole.HOSPITAL_PATIENT_BED &&
                it.role != NpcRole.HOSPITAL_PATIENT_WAITING &&
                it.transportState == PassengerTransportState.NONE
        }.map { it.id }.toSet()
        return assignedSlots.keys != expectedIds
    }

    /**
     * Update 11 + Update 13: Assigns strictly separated, validated unit formation blocks on the Central Parade Ground!
     * Every unit gets its own dedicated block strictly IN FRONT of the parade platform (Z >= 13.8f, never behind Z <= 10.3f),
     * flat ground-aligned (y = 0f), facing North (180°), validated by [FormationPositionValidator].
     */
    private fun rebuildCommanderUnitSlots(soldiers: List<NpcSoldier>, colliders: List<AABB> = emptyList()) {
        val activeUnits = synchronized(summonedUnits) { summonedUnits.toList() }
        val activeSet = activeUnits.toSet()
        assignedSlots.entries.removeAll { (_, slot) -> slot.unitId == null || slot.unitId !in activeSet }

        val colSpacing = 2.15f
        val rowSpacing = 2.00f

        for (unit in activeUnits) {
            val assign = UnitBarracksRegistry.assignmentFor(unit)
            val centerX = assign.paradeCenterX
            val frontZ = assign.paradeFrontZ
            val maxBlockZ = (frontZ + 6.4f).coerceAtMost(UnitBarracksRegistry.PARADE_MAX_Z)
            val members = soldiers.filter {
                it.unitId == unit &&
                    !it.isFixedEntranceGuard &&
                    it.role != NpcRole.HOSPITAL_PATIENT_BED &&
                    it.role != NpcRole.HOSPITAL_PATIENT_WAITING &&
                    it.transportState == PassengerTransportState.NONE
            }
            if (members.isEmpty()) continue

            val leader = members.firstOrNull { it.isUnitLeader } ?: members.first()
            val troops = members.filter { it.id != leader.id }

            if (!assignedSlots.containsKey(leader.id)) {
                val rawLeaderZ = (frontZ - 2.05f).coerceAtLeast(UnitBarracksRegistry.PARADE_MIN_FRONT_Z)
                val (validLx, validLz) = FormationPositionValidator.validateOrFallback(
                    centerX, rawLeaderZ, unit, assignedSlots.values, colliders
                )
                assignedSlots[leader.id] = FormationSlot(
                    battalionIndex = unit.ordinal,
                    x = validLx,
                    z = validLz,
                    yawDeg = 180f,
                    isLeaderSlot = true,
                    unitId = unit,
                    y = 0f
                )
                leader.routeQueue.clear()
                leader.routeQueue.addAll(BaseNavigationGraph.computePedestrianRoute(leader.x, leader.z, validLx, validLz))
                leader.formationState = NpcFormationState.WALKING_TO_PARADE
            }

            val troopCount = troops.size
            val colsPerUnit = when {
                troopCount > 32 -> 10
                troopCount > 16 -> 8
                else -> 4
            }
            val effectiveColSpacing = when (colsPerUnit) {
                10 -> 1.98f
                8 -> 2.05f
                else -> colSpacing
            }
            for ((idx, soldier) in troops.withIndex()) {
                val row = idx / colsPerUnit
                val col = idx % colsPerUnit
                val rowStart = row * colsPerUnit
                val itemsInRow = (troopCount - rowStart).coerceIn(1, colsPerUnit)
                val halfSpan = (itemsInRow - 1) * 0.5f
                val minBlockX = (centerX - 10.5f).coerceAtLeast(UnitBarracksRegistry.PARADE_MIN_X)
                val maxBlockX = (centerX + 10.5f).coerceAtMost(UnitBarracksRegistry.PARADE_MAX_X)
                val rawSx = (centerX + (col - halfSpan) * effectiveColSpacing).coerceIn(minBlockX, maxBlockX)
                val rawSz = (frontZ + row * rowSpacing).coerceIn(frontZ, maxBlockZ)
                if (!assignedSlots.containsKey(soldier.id)) {
                    val (validSx, validSz) = FormationPositionValidator.validateOrFallback(
                        rawSx, rawSz, unit, assignedSlots.values, colliders
                    )
                    assignedSlots[soldier.id] = FormationSlot(
                        battalionIndex = unit.ordinal,
                        x = validSx,
                        z = validSz,
                        yawDeg = 180f,
                        isLeaderSlot = false,
                        unitId = unit,
                        y = 0f
                    )
                    soldier.routeQueue.clear()
                    soldier.routeQueue.addAll(BaseNavigationGraph.computePedestrianRoute(soldier.x, soldier.z, validSx, validSz))
                    soldier.formationState = NpcFormationState.WALKING_TO_PARADE
                }
            }
        }
        expectedCount = assignedSlots.size
    }

    /**
     * Update 13 Part 1 §6: Assigns per-unit 2-column barracks assembly targets AND validated
     * exclusive Parade Ground formation slots for the 5-stage Automatic Morning Formation.
     */
    private fun assignMorningFormationSlots(soldiers: List<NpcSoldier>, colliders: List<AABB> = emptyList()) {
        assignedSlots.clear()
        twoColumnTargets.clear()

        val participants = soldiers.filter { isFormationParticipant(it) }
        val byUnit = participants.groupBy { it.unitId }

        for ((unit, members) in byUnit) {
            val assign = UnitBarracksRegistry.assignmentFor(unit)
            val centerX = assign.paradeCenterX
            val frontZ = assign.paradeFrontZ
            val maxBlockZ = (frontZ + 6.4f).coerceAtMost(UnitBarracksRegistry.PARADE_MAX_Z)

            val leader = members.firstOrNull { it.isUnitLeader } ?: members.first()
            val troops = members.filter { it.id != leader.id }

            // Update 15 Part 1: EVERY participating soldier emerges from THEIR OWN UNIT'S dedicated barracks
            // doorway and assembles simultaneously in 2 organized ranks outside their own barracks!
            val orderedForAssembly = listOf(leader) + troops
            orderedForAssembly.forEachIndexed { idx, s ->
                val colTarget = UnitBarracksRegistry.twoColumnAssemblySlot(unit, idx)
                twoColumnTargets[s.id] = colTarget
                s.routeQueue.clear()
                val distToBarracks = hypot(s.x - assign.doorOutsideX, s.z - assign.doorOutsideZ)
                if (distToBarracks > 18f) {
                    // Morning wake-up start at own barracks threshold so units genuinely exit their own barracks
                    val stagger = (idx % 4) * 0.35f - 0.52f
                    s.x = assign.doorOutsideX + stagger
                    s.z = assign.doorOutsideZ
                    s.y = BaseNavigationGraph.sampleWorldGroundY(s.x, s.z)
                    s.routeQueue.addLast(colTarget)
                } else if (hypot(s.x - assign.doorInsideX, s.z - assign.doorInsideZ) < 12f) {
                    s.routeQueue.addLast(assign.doorOutsideX to assign.doorOutsideZ)
                    s.routeQueue.addLast(colTarget)
                } else {
                    s.routeQueue.addAll(BaseNavigationGraph.computePedestrianRoute(s.x, s.z, colTarget.first, colTarget.second))
                }
                s.formationState = NpcFormationState.EXITING_BARRACKS
            }

            // Validated leader slot strictly in front of parade platform (>= 13.8f, >= 2.05m ahead of front row)
            val rawLeaderZ = (frontZ - 2.05f).coerceAtLeast(UnitBarracksRegistry.PARADE_MIN_FRONT_Z)
            val (validLx, validLz) = FormationPositionValidator.validateOrFallback(
                centerX, rawLeaderZ, unit, assignedSlots.values, colliders
            )
            assignedSlots[leader.id] = FormationSlot(
                battalionIndex = unit.ordinal,
                x = validLx,
                z = validLz,
                yawDeg = 180f,
                isLeaderSlot = true,
                unitId = unit,
                y = 0f
            )

            // Validated straight rows & columns with >= 1.98m separation (zero overlap even for large units!)
            val colsPerUnit = when {
                troops.size > 32 -> 10
                troops.size > 16 -> 8
                else -> 4
            }
            val colSpacing = when (colsPerUnit) {
                10 -> 1.98f
                8 -> 2.05f
                else -> 2.15f
            }
            val rowSpacing = 2.00f
            for ((idx, soldier) in troops.withIndex()) {
                val row = idx / colsPerUnit
                val col = idx % colsPerUnit
                val rowStart = row * colsPerUnit
                val itemsInRow = (troops.size - rowStart).coerceIn(1, colsPerUnit)
                val halfSpan = (itemsInRow - 1) * 0.5f
                val rawSx = centerX + (col - halfSpan) * colSpacing
                val rawSz = (frontZ + row * rowSpacing).coerceIn(frontZ, maxBlockZ)
                val (validSx, validSz) = FormationPositionValidator.validateOrFallback(
                    rawSx, rawSz, unit, assignedSlots.values, colliders
                )
                assignedSlots[soldier.id] = FormationSlot(
                    battalionIndex = unit.ordinal,
                    x = validSx,
                    z = validSz,
                    yawDeg = 180f,
                    isLeaderSlot = false,
                    unitId = unit,
                    y = 0f
                )
            }
        }
        expectedCount = assignedSlots.size
    }

    private fun moveNpcSafelyWithRoute(
        npc: NpcSoldier,
        finalTx: Float,
        finalTz: Float,
        speed: Float,
        dt: Float,
        colliders: List<AABB>,
        doors: List<InteractiveDoor>,
        vehicles: List<DrivableVehicle>,
        isMarching: Boolean = false
    ): Boolean {
        while (npc.routeQueue.isNotEmpty()) {
            val wp = npc.routeQueue.first()
            if (hypot(wp.first - npc.x, wp.second - npc.z) < 1.15f) {
                npc.routeQueue.removeFirst()
            } else {
                break
            }
        }
        val target = if (npc.routeQueue.isNotEmpty()) npc.routeQueue.first() else (finalTx to finalTz)
        val reachedTarget = moveNpcStep(npc, target.first, target.second, speed, dt, colliders, doors, vehicles, isMarching)
        if (reachedTarget && npc.routeQueue.isNotEmpty()) {
            npc.routeQueue.removeFirst()
            return false
        }
        return reachedTarget && npc.routeQueue.isEmpty() && hypot(finalTx - npc.x, finalTz - npc.z) < 0.65f
    }

    private fun moveNpcStep(
        npc: NpcSoldier,
        tx: Float,
        tz: Float,
        speed: Float,
        dt: Float,
        colliders: List<AABB>,
        doors: List<InteractiveDoor>,
        vehicles: List<DrivableVehicle>,
        isMarching: Boolean
    ): Boolean {
        val dx = tx - npc.x
        val dz = tz - npc.z
        val dist = hypot(dx, dz)
        if (dist < 0.45f) {
            npc.speedMps = 0f
            npc.isCurrentlyMoving = false
            npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
            return true
        }
        val nx = dx / dist
        val nz = dz / dist
        val stepDist = (speed * dt).coerceAtMost(dist)
        var nextX = npc.x + nx * stepDist
        var nextZ = npc.z + nz * stepDist

        // Hard exclusion behind the raised Parade Platform so marching soldiers NEVER cut behind Z = 6.2!
        if (BaseNavigationGraph.isBehindParadePlatform(nextX, nextZ)) {
            nextZ = if (npc.z >= 6.2f) 10.8f else 0.2f
        }

        for (box in colliders) {
            if (box.maxY < npc.y + 0.35f || box.minY > npc.y + 1.8f) continue
            if (box.pushOutCircleXZ(nextX, nextZ, 0.38f, pushScratch)) {
                nextX = pushScratch[0]
                nextZ = pushScratch[1]
            }
        }
        for (door in doors) {
            if (door.distanceTo(nextX, nextZ) < 3.4f && !door.isOpen) door.isOpen = true
            if (door.blocksMovement() && door.closedCollider.pushOutCircleXZ(nextX, nextZ, 0.38f, pushScratch)) {
                nextX = pushScratch[0]
                nextZ = pushScratch[1]
            }
        }
        for (veh in vehicles) {
            if (veh.worldColliderAabb().pushOutCircleXZ(nextX, nextZ, 0.55f, pushScratch)) {
                nextX = pushScratch[0]
                nextZ = pushScratch[1]
            }
        }

        val moved = hypot(nextX - npc.x, nextZ - npc.z)
        npc.x = nextX
        npc.z = nextZ
        // Real ground height sampling on EVERY frame — ZERO floating outdoors!
        val groundY = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
        npc.y += (groundY - npc.y) * (1f - exp(-18f * dt))
        if (kotlin.math.abs(npc.y - groundY) < 0.012f) npc.y = groundY

        npc.speedMps = if (dt > 0.0001f) moved / dt else 0f
        npc.isCurrentlyMoving = moved > 0.002f
        val desiredYaw = (atan2(nx.toDouble(), nz.toDouble()) * 180.0 / PI).toFloat()
        npc.yawDeg = lerpAngle(npc.yawDeg, desiredYaw, 1f - exp(-9f * dt))

        // Displacement-coupled stride phase — ZERO foot skating or running!
        npc.walkPhase += moved * (if (isMarching) 3.15f else 3.55f)
        if (isMarching) {
            HumanoidPose.setMarching(targetPose, npc.walkPhase, (npc.speedMps / DISCIPLINED_MARCH_SPEED_MPS).coerceIn(0.45f, 1.0f), npc.hasActiveWeapon)
        } else {
            HumanoidPose.setLocomotion(targetPose, npc.walkPhase, (npc.speedMps / 2.2f).coerceIn(0.42f, 1.0f), isSprinting = false, isCrouching = false, holdingWeapon = npc.hasActiveWeapon)
        }
        npc.pose.blendTowards(targetPose, 1f - exp(-11f * dt))
        return false
    }

    private fun lerpAngle(current: Float, target: Float, alpha: Float): Float {
        var diff = ((target - current + 540f) % 360f) - 180f
        if (diff < -180f) diff += 360f
        return current + diff * alpha.coerceIn(0f, 1f)
    }
}
