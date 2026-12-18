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
    }

    @Volatile var phase: FormationPhase = FormationPhase.INACTIVE
    @Volatile var currentStage: MorningFormationStage = MorningFormationStage.IDLE
    @Volatile var presentCount: Int = 0
    @Volatile var expectedCount: Int = 0
    @Volatile var commanderOnParade: Boolean = false
    @Volatile var commanderInspected: Boolean = false
    @Volatile var announcementIndex: Int = 0
    @Volatile var phaseTimerSec: Float = 0f

    // Update 11: Persistent Commander Summon state & 3-minute real-time away countdown
    private val summonedUnits = LinkedHashSet<BaseUnitId>()
    private val dismissingUnits = LinkedHashSet<BaseUnitId>()
    @Volatile var isCommanderSummonActive: Boolean = false; private set
    @Volatile var autoDismissRemainingSec: Float = AUTO_DISMISS_TIMEOUT_SEC; private set
    @Volatile var isAutoDismissCountdownRunning: Boolean = false; private set
    private var lastAutoDismissCountedUnits: Boolean = false

    // Update 14 Part 1 §3: Strict Sequential Unit Departure & Shared 3-Minute Parade Hold
    @Volatile var activeSequentialUnitIndex: Int = 0; private set
    @Volatile var completedUnitsOnParadeCount: Int = 0; private set
    @Volatile var sharedHoldCountdownActive: Boolean = false; private set
    @Volatile var sharedHoldRemainingSec: Float = AUTO_DISMISS_TIMEOUT_SEC; private set
    @Volatile var completedFormationCyclesCount: Int = 0; private set
    private var sequentialUnitElapsedSec: Float = 0f
    private var orderedActiveUnits: List<BaseUnitId> = emptyList()
    private val validatedParadeUnits = LinkedHashSet<BaseUnitId>()
    private var morningCycleCompletedToday: Boolean = false

    private var manualOverrideTimer: Float = 0f
    private val assignedSlots = HashMap<String, FormationSlot>()
    private val twoColumnTargets = HashMap<String, Pair<Float, Float>>()
    private val unitSummariesCache = HashMap<BaseUnitId, UnitSummonSummary>()
    private val targetPose = HumanoidPose()
    private val pushScratch = FloatArray(2)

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

        // Handle individually dismissed units walking back to their normal duties even while other units stay formed!
        var anyDismissingStillWalking = false
        for (npc in soldiers) {
            if (npc.formationState == NpcFormationState.RETURNING_TO_DUTY) {
                val reached = moveNpcSafelyWithRoute(npc, npc.homeX, npc.homeZ, 2.35f, clampedDt, colliders, doors, vehicles)
                if (reached) {
                    npc.formationState = NpcFormationState.NORMAL_DUTY
                    npc.routeQueue.clear()
                } else {
                    anyDismissingStillWalking = true
                    HumanoidPose.setLocomotion(targetPose, npc.walkPhase, 0.72f, isSprinting = false, isCrouching = false, holdingWeapon = npc.hasActiveWeapon)
                    npc.pose.blendTowards(targetPose, 1f - exp(-10f * clampedDt))
                }
            }
        }
        if (!anyDismissingStillWalking) {
            synchronized(summonedUnits) { dismissingUnits.clear() }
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
                val reached = moveNpcSafelyWithRoute(npc, slot.x, slot.z, 3.85f, clampedDt, colliders, doors, vehicles)
                if (reached) {
                    npc.formationState = NpcFormationState.STANDING_FORMATION
                    npc.yawDeg = lerpAngle(npc.yawDeg, slot.yawDeg, 1f - exp(-8f * clampedDt))
                    if (commanderOnParade && (commanderInspected || hypot(playerX - npc.x, playerZ - npc.z) < 28f)) {
                        HumanoidPose.setSalute(targetPose)
                    } else if (slot.isLeaderSlot) {
                        HumanoidPose.setSupervising(targetPose, worldTime, npc.phaseOffset)
                    } else {
                        HumanoidPose.setIdle(targetPose, worldTime, npc.phaseOffset, holdingWeapon = npc.hasActiveWeapon)
                    }
                    npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                    arrived++
                } else {
                    npc.formationState = NpcFormationState.WALKING_TO_PARADE
                    HumanoidPose.setLocomotion(targetPose, npc.walkPhase, 0.76f, isSprinting = false, isCrouching = false, holdingWeapon = npc.hasActiveWeapon)
                    npc.pose.blendTowards(targetPose, 1f - exp(-10f * clampedDt))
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
            announcementIndex = if (commanderInspected) 3 else 2
            return
        }

        // Update 14 Part 1 §3: 5-Stage Barracks-First Sequential Morning Formation (06:45 - 08:15)
        if (!isMorningWindow && manualOverrideTimer <= 0f) {
            morningCycleCompletedToday = false
        }
        val shouldRun = !isNightTime && ((isMorningWindow && !morningCycleCompletedToday) || manualOverrideTimer > 0f)
        if (!shouldRun) {
            if (phase != FormationPhase.INACTIVE && phase != FormationPhase.DISPERSING) {
                beginFormationDismissal(soldiers)
            }
        } else {
            if (phase == FormationPhase.INACTIVE) {
                phase = FormationPhase.PREPARATION
                currentStage = MorningFormationStage.STAGE_A_EXIT_BARRACKS
                phaseTimerSec = 0f
                commanderInspected = false
                announcementIndex = 0
                activeSequentialUnitIndex = 0
                completedUnitsOnParadeCount = 0
                sharedHoldCountdownActive = false
                sharedHoldRemainingSec = AUTO_DISMISS_TIMEOUT_SEC
                sequentialUnitElapsedSec = 0f
                validatedParadeUnits.clear()
                assignMorningFormationSlots(soldiers, colliders)
            }
        }

        if (phase == FormationPhase.INACTIVE) {
            currentStage = MorningFormationStage.IDLE
            presentCount = 0
            expectedCount = 0
            return
        }

        phaseTimerSec += clampedDt

        when (phase) {
            FormationPhase.PREPARATION -> {
                if (assignedSlots.isEmpty()) assignMorningFormationSlots(soldiers, colliders)
                announcementIndex = 0
                // Stage A -> Exit Barracks doors -> Stage B -> Two-Column Assembly outside each unit's own barracks
                var assembledAtBarracks = 0
                val totalExpected = assignedSlots.size
                for (npc in soldiers) {
                    if (!assignedSlots.containsKey(npc.id) || npc.transportState != PassengerTransportState.NONE) continue
                    val colPos = twoColumnTargets[npc.id] ?: continue
                    val reached = moveNpcSafelyWithRoute(npc, colPos.first, colPos.second, 3.45f, clampedDt, colliders, doors, vehicles)
                    if (reached) {
                        npc.formationState = NpcFormationState.ASSEMBLING_TWO_COLUMNS
                        npc.y = 0f
                        val assign = UnitBarracksRegistry.assignmentFor(npc.unitId)
                        npc.yawDeg = lerpAngle(npc.yawDeg, assign.assemblyFacingYawDeg, 1f - exp(-8f * clampedDt))
                        HumanoidPose.setIdle(targetPose, worldTime, npc.phaseOffset, holdingWeapon = npc.hasActiveWeapon)
                        npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                        assembledAtBarracks++
                    } else {
                        npc.formationState = NpcFormationState.EXITING_BARRACKS
                        HumanoidPose.setLocomotion(targetPose, npc.walkPhase, 0.72f, isSprinting = false, isCrouching = false, holdingWeapon = npc.hasActiveWeapon)
                        npc.pose.blendTowards(targetPose, 1f - exp(-10f * clampedDt))
                    }
                }
                currentStage = if (assembledAtBarracks > totalExpected / 3) {
                    MorningFormationStage.STAGE_B_TWO_COLUMN_ASSEMBLY
                } else {
                    MorningFormationStage.STAGE_A_EXIT_BARRACKS
                }
                // Stage A -> Stage B: Wait until barracks two-column assembly completes before releasing Unit 0 sequentially!
                if (phaseTimerSec >= 2.0f && (assembledAtBarracks >= (totalExpected * 0.70f).toInt() || phaseTimerSec >= 5.0f)) {
                    phase = FormationPhase.GATHERING
                    currentStage = MorningFormationStage.STAGE_C_MARCH_TO_PARADE
                    phaseTimerSec = 0f
                    activeSequentialUnitIndex = 0
                    sequentialUnitElapsedSec = 0f
                    validatedParadeUnits.clear()
                    completedUnitsOnParadeCount = 0
                    orderedActiveUnits = assignedSlots.values
                        .mapNotNull { it.unitId }
                        .distinct()
                        .sortedBy { UnitBarracksRegistry.assignmentFor(it).marchOrderIndex }
                    // Prepare routes for Unit 0 ONLY first (subsequent units depart only after previous unit is validated!)
                    val firstUnit = orderedActiveUnits.firstOrNull()
                    for (npc in soldiers) {
                        val slot = assignedSlots[npc.id] ?: continue
                        if (npc.transportState == PassengerTransportState.NONE) {
                            npc.routeQueue.clear()
                            if (slot.unitId == firstUnit) {
                                npc.formationState = NpcFormationState.WALKING_TO_PARADE
                                npc.routeQueue.addAll(BaseNavigationGraph.computePedestrianRoute(npc.x, npc.z, slot.x, slot.z))
                            } else {
                                npc.formationState = NpcFormationState.ASSEMBLING_TWO_COLUMNS
                            }
                        }
                    }
                }
            }

            FormationPhase.GATHERING -> {
                currentStage = MorningFormationStage.STAGE_C_MARCH_TO_PARADE
                if (orderedActiveUnits.isEmpty()) {
                    orderedActiveUnits = assignedSlots.values
                        .mapNotNull { it.unitId }
                        .distinct()
                        .sortedBy { UnitBarracksRegistry.assignmentFor(it).marchOrderIndex }
                }
                sequentialUnitElapsedSec += clampedDt
                val currentUnit = orderedActiveUnits.getOrNull(activeSequentialUnitIndex)
                var arrivedTotal = 0
                var currentUnitMembers = 0
                var currentUnitArrived = 0
                val total = assignedSlots.size

                for (npc in soldiers) {
                    val slot = assignedSlots[npc.id] ?: continue
                    if (npc.transportState != PassengerTransportState.NONE) continue
                    val u = slot.unitId ?: npc.unitId
                    val uIdx = orderedActiveUnits.indexOf(u)

                    // Strictly hold units whose sequential turn has NOT started yet in two-column barracks assembly!
                    if (uIdx > activeSequentialUnitIndex) {
                        npc.formationState = NpcFormationState.ASSEMBLING_TWO_COLUMNS
                        npc.y = 0f
                        val assign = UnitBarracksRegistry.assignmentFor(u)
                        npc.yawDeg = lerpAngle(npc.yawDeg, assign.assemblyFacingYawDeg, 1f - exp(-8f * clampedDt))
                        HumanoidPose.setAttention(targetPose, worldTime, npc.phaseOffset, holdingWeapon = npc.hasActiveWeapon)
                        npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                        continue
                    }

                    if (u == currentUnit) currentUnitMembers++
                    val reached = moveNpcSafelyWithRoute(npc, slot.x, slot.z, 3.85f, clampedDt, colliders, doors, vehicles)
                    if (reached) {
                        npc.formationState = NpcFormationState.STANDING_FORMATION
                        npc.y = 0f
                        npc.yawDeg = lerpAngle(npc.yawDeg, slot.yawDeg, 1f - exp(-8f * clampedDt))
                        HumanoidPose.setAttention(targetPose, worldTime, npc.phaseOffset, holdingWeapon = npc.hasActiveWeapon)
                        npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                        arrivedTotal++
                        if (u == currentUnit) currentUnitArrived++
                    } else {
                        npc.formationState = NpcFormationState.WALKING_TO_PARADE
                        HumanoidPose.setLocomotion(targetPose, npc.walkPhase, 0.76f, isSprinting = false, isCrouching = false, holdingWeapon = npc.hasActiveWeapon)
                        npc.pose.blendTowards(targetPose, 1f - exp(-10f * clampedDt))
                    }
                }
                presentCount = arrivedTotal
                expectedCount = total

                // Release NEXT unit ONLY after current unit arrives & validates (with safety cap so no deadlock)
                val currentUnitValidated = currentUnit != null && (
                    (currentUnitMembers > 0 && currentUnitArrived >= currentUnitMembers) ||
                        sequentialUnitElapsedSec >= 18.0f
                    )
                if (currentUnitValidated && currentUnit != null) {
                    validatedParadeUnits.add(currentUnit)
                    completedUnitsOnParadeCount = validatedParadeUnits.size
                    activeSequentialUnitIndex++
                    sequentialUnitElapsedSec = 0f
                    val nextUnit = orderedActiveUnits.getOrNull(activeSequentialUnitIndex)
                    if (nextUnit != null) {
                        for (npc in soldiers) {
                            val slot = assignedSlots[npc.id] ?: continue
                            if (slot.unitId == nextUnit && npc.transportState == PassengerTransportState.NONE) {
                                npc.formationState = NpcFormationState.WALKING_TO_PARADE
                                npc.routeQueue.clear()
                                npc.routeQueue.addAll(BaseNavigationGraph.computePedestrianRoute(npc.x, npc.z, slot.x, slot.z))
                            }
                        }
                    }
                }

                // Enter Stage D (Final Parade + Shared 3-Minute Hold) ONLY after the FINAL unit has completed!
                if (orderedActiveUnits.isNotEmpty() && activeSequentialUnitIndex >= orderedActiveUnits.size) {
                    phase = FormationPhase.ALIGNED_FORMATION
                    currentStage = MorningFormationStage.STAGE_D_FINAL_FORMATION
                    phaseTimerSec = 0f
                    sharedHoldCountdownActive = true
                    sharedHoldRemainingSec = AUTO_DISMISS_TIMEOUT_SEC // Exact shared 180.0s hold!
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
                    if (dist > 0.45f) {
                        moveNpcSafelyWithRoute(npc, slot.x, slot.z, 2.2f, clampedDt, colliders, doors, vehicles)
                        HumanoidPose.setLocomotion(targetPose, npc.walkPhase, 0.65f, isSprinting = false, isCrouching = false, holdingWeapon = npc.hasActiveWeapon)
                    } else {
                        arrived++
                        npc.formationState = NpcFormationState.STANDING_FORMATION
                        npc.y = 0f
                        npc.yawDeg = lerpAngle(npc.yawDeg, slot.yawDeg, 1f - exp(-8f * clampedDt))
                        if (commanderOnParade && (commanderInspected || hypot(playerX - npc.x, playerZ - npc.z) < 22f)) {
                            HumanoidPose.setSalute(targetPose)
                        } else if (slot.isLeaderSlot) {
                            HumanoidPose.setSupervising(targetPose, worldTime, npc.phaseOffset)
                        } else {
                            HumanoidPose.setAttention(targetPose, worldTime, npc.phaseOffset, holdingWeapon = npc.hasActiveWeapon)
                        }
                    }
                    npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                }
                presentCount = arrived
                expectedCount = assignedSlots.size

                // Stage D: One shared 3-minute countdown — continues even if commander leaves parade area!
                if (sharedHoldCountdownActive) {
                    sharedHoldRemainingSec = (sharedHoldRemainingSec - clampedDt).coerceAtLeast(0f)
                    autoDismissRemainingSec = sharedHoldRemainingSec
                    isAutoDismissCountdownRunning = true
                    if (sharedHoldRemainingSec <= 0f) {
                        sharedHoldCountdownActive = false
                        isAutoDismissCountdownRunning = false
                        morningCycleCompletedToday = true
                        completedFormationCyclesCount++
                        beginFormationDismissal(soldiers)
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
                if (!anyDismissingStillWalking || phaseTimerSec > 24f) {
                    for (npc in soldiers) {
                        if (npc.formationState != NpcFormationState.NORMAL_DUTY) {
                            npc.formationState = NpcFormationState.NORMAL_DUTY
                            npc.routeQueue.clear()
                        }
                    }
                    assignedSlots.clear()
                    twoColumnTargets.clear()
                    validatedParadeUnits.clear()
                    presentCount = 0
                    expectedCount = 0
                    phase = FormationPhase.INACTIVE
                    currentStage = MorningFormationStage.IDLE
                    phaseTimerSec = 0f
                }
            }

            FormationPhase.INACTIVE -> {
                currentStage = MorningFormationStage.IDLE
            }
        }
    }

    private fun beginFormationDismissal(soldiers: List<NpcSoldier>) {
        phase = FormationPhase.DISPERSING
        currentStage = MorningFormationStage.STAGE_E_DISMISSAL
        phaseTimerSec = 0f
        sharedHoldCountdownActive = false
        for (npc in soldiers) {
            if (npc.formationState != NpcFormationState.NORMAL_DUTY) {
                npc.formationState = NpcFormationState.RETURNING_TO_DUTY
                npc.routeQueue.clear()
                npc.routeQueue.addAll(BaseNavigationGraph.computePedestrianRoute(npc.x, npc.z, npc.homeX, npc.homeZ))
            }
        }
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

            // Assign 2-column assembly outside this unit's own dedicated barracks for barracks-side personnel
            // (personnel already posted near the parade side stage cleanly closer to their march corridor)
            val orderedForAssembly = listOf(leader) + troops
            orderedForAssembly.forEachIndexed { idx, s ->
                val nearBarracks = hypot(s.x - assign.assemblyOriginX, s.z - assign.assemblyOriginZ) < 32f
                val colTarget = if (nearBarracks) {
                    UnitBarracksRegistry.twoColumnAssemblySlot(unit, idx)
                } else {
                    (centerX + ((idx % 2) - 0.5f) * 1.4f) to (frontZ + (idx / 2) * 1.6f)
                }
                twoColumnTargets[s.id] = colTarget
                s.routeQueue.clear()
                if (hypot(s.x - assign.doorInsideX, s.z - assign.doorInsideZ) < 12f) {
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
        vehicles: List<DrivableVehicle>
    ): Boolean {
        // Follow wall-safe road waypoints first if queued, then approach exact slot cleanly
        while (npc.routeQueue.isNotEmpty()) {
            val wp = npc.routeQueue.first()
            if (hypot(wp.first - npc.x, wp.second - npc.z) < 1.15f) {
                npc.routeQueue.removeFirst()
            } else {
                break
            }
        }
        val target = if (npc.routeQueue.isNotEmpty()) npc.routeQueue.first() else (finalTx to finalTz)
        val reachedTarget = moveNpcStep(npc, target.first, target.second, speed, dt, colliders, doors, vehicles)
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
        vehicles: List<DrivableVehicle>
    ): Boolean {
        val dx = tx - npc.x
        val dz = tz - npc.z
        val dist = hypot(dx, dz)
        if (dist < 0.45f) {
            npc.isCurrentlyMoving = false
            return true
        }
        val nx = dx / dist
        val nz = dz / dist
        var nextX = npc.x + nx * speed * dt
        var nextZ = npc.z + nz * speed * dt

        for (box in colliders) {
            if (box.maxY < 0.35f || box.minY > 1.8f) continue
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

        npc.x = nextX
        npc.z = nextZ
        val desiredYaw = (atan2(nx.toDouble(), nz.toDouble()) * 180.0 / PI).toFloat()
        npc.yawDeg = lerpAngle(npc.yawDeg, desiredYaw, 1f - exp(-9f * dt))
        npc.walkPhase += dt * 7.8f
        npc.isCurrentlyMoving = true
        return false
    }

    private fun lerpAngle(current: Float, target: Float, alpha: Float): Float {
        var diff = ((target - current + 540f) % 360f) - 180f
        if (diff < -180f) diff += 360f
        return current + diff * alpha.coerceIn(0f, 1f)
    }
}
