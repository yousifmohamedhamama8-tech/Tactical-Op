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

enum class NpcFormationState {
    NORMAL_DUTY,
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
    val unitId: BaseUnitId? = null
)

/**
 * Phase 09 + Update 11: Unified Daily Morning Formation & Commander Unit Summoning Coordinator.
 *
 * Preserves automatic 06:45–08:15 daily morning formation while adding full Commander Unit Management:
 * - Summon one unit, multiple selected units, or ALL 9 units independently.
 * - Dismiss any single selected unit or dismiss ALL units together.
 * - Every unit forms its own strictly separated block on the Central Parade Ground (zero mixing!),
 *   keeping its distinct uniform & unit leader standing ahead of the block facing North (180°).
 * - PERSISTENT HOLD: Summoned units remain in formation indefinitely until manually dismissed OR until
 *   the real-elapsed 3-minute (180s) away timer expires while the commander is away from the Parade Ground.
 * - Returning to the Parade Ground / Reviewing Stand immediately cancels the 3-minute auto-dismiss timer!
 * - Dismissed units walk back naturally along wall-safe paths (zero teleportation!).
 */
class MorningFormationCoordinator {

    companion object {
        const val AUTO_DISMISS_TIMEOUT_SEC = 180.0f // Exact 3 minutes real elapsed time
    }

    @Volatile var phase: FormationPhase = FormationPhase.INACTIVE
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

    private var manualOverrideTimer: Float = 0f
    private val assignedSlots = HashMap<String, FormationSlot>()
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
            phaseTimerSec = 0f
        }
    }

    fun triggerManualFormation(durationSec: Float = 65f) {
        manualOverrideTimer = durationSec
        if (phase == FormationPhase.INACTIVE || phase == FormationPhase.DISPERSING) {
            phase = FormationPhase.PREPARATION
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
                rebuildCommanderUnitSlots(soldiers)
            }
            var arrived = 0
            val total = assignedSlots.size
            for (npc in soldiers) {
                val slot = assignedSlots[npc.id] ?: continue
                if (npc.transportState != PassengerTransportState.NONE) continue
                if (npc.formationState == NpcFormationState.NORMAL_DUTY || npc.formationState == NpcFormationState.RETURNING_TO_DUTY) {
                    npc.formationState = NpcFormationState.WALKING_TO_PARADE
                }
                val reached = moveNpcSafelyWithRoute(npc, slot.x, slot.z, 2.55f, clampedDt, colliders, doors, vehicles)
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
            announcementIndex = if (commanderInspected) 3 else 2
            return
        }

        // Legacy / Scheduled 06:45-08:15 Automatic Morning Formation (100% preserved!)
        val shouldRun = !isNightTime && (isMorningWindow || manualOverrideTimer > 0f)
        if (!shouldRun) {
            if (phase != FormationPhase.INACTIVE && phase != FormationPhase.DISPERSING) {
                phase = FormationPhase.DISPERSING
                phaseTimerSec = 0f
                for (npc in soldiers) {
                    if (npc.formationState != NpcFormationState.NORMAL_DUTY) {
                        npc.formationState = NpcFormationState.RETURNING_TO_DUTY
                        npc.routeQueue.clear()
                        npc.routeQueue.addAll(BaseNavigationGraph.computeRoadRoute(npc.x, npc.z, npc.homeX, npc.homeZ))
                    }
                }
            }
        } else {
            if (phase == FormationPhase.INACTIVE) {
                phase = FormationPhase.PREPARATION
                phaseTimerSec = 0f
                commanderInspected = false
                announcementIndex = 0
                assignMorningFormationSlots(soldiers)
            }
        }

        if (phase == FormationPhase.INACTIVE) {
            presentCount = 0
            expectedCount = 0
            return
        }

        phaseTimerSec += clampedDt

        when (phase) {
            FormationPhase.PREPARATION -> {
                if (assignedSlots.isEmpty()) assignMorningFormationSlots(soldiers)
                announcementIndex = 0
                if (phaseTimerSec >= 4.0f) {
                    phase = FormationPhase.GATHERING
                    phaseTimerSec = 0f
                    for (npc in soldiers) {
                        if (assignedSlots.containsKey(npc.id) && npc.transportState == PassengerTransportState.NONE) {
                            npc.formationState = NpcFormationState.WALKING_TO_PARADE
                        }
                    }
                }
            }

            FormationPhase.GATHERING -> {
                var arrived = 0
                val total = assignedSlots.size
                for (npc in soldiers) {
                    val slot = assignedSlots[npc.id] ?: continue
                    if (npc.transportState != PassengerTransportState.NONE) continue
                    val reached = moveNpcSafelyWithRoute(npc, slot.x, slot.z, 2.35f, clampedDt, colliders, doors, vehicles)
                    if (reached) {
                        npc.formationState = NpcFormationState.STANDING_FORMATION
                        npc.yawDeg = lerpAngle(npc.yawDeg, slot.yawDeg, 1f - exp(-8f * clampedDt))
                        HumanoidPose.setIdle(targetPose, worldTime, npc.phaseOffset, holdingWeapon = npc.hasActiveWeapon)
                        npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                        arrived++
                    } else {
                        npc.formationState = NpcFormationState.WALKING_TO_PARADE
                        HumanoidPose.setLocomotion(targetPose, npc.walkPhase, 0.72f, isSprinting = false, isCrouching = false, holdingWeapon = npc.hasActiveWeapon)
                        npc.pose.blendTowards(targetPose, 1f - exp(-10f * clampedDt))
                    }
                }
                presentCount = arrived
                expectedCount = total
                if (total > 0 && (arrived >= (total * 0.75f).toInt() || phaseTimerSec > 28f)) {
                    phase = FormationPhase.ALIGNED_FORMATION
                    phaseTimerSec = 0f
                    announcementIndex = 1
                }
            }

            FormationPhase.ALIGNED_FORMATION -> {
                var arrived = 0
                for (npc in soldiers) {
                    val slot = assignedSlots[npc.id] ?: continue
                    if (npc.transportState != PassengerTransportState.NONE) continue
                    val dist = hypot(npc.x - slot.x, npc.z - slot.z)
                    if (dist > 0.45f) {
                        moveNpcSafelyWithRoute(npc, slot.x, slot.z, 2.0f, clampedDt, colliders, doors, vehicles)
                        HumanoidPose.setLocomotion(targetPose, npc.walkPhase, 0.65f, isSprinting = false, isCrouching = false, holdingWeapon = npc.hasActiveWeapon)
                    } else {
                        arrived++
                        npc.formationState = NpcFormationState.STANDING_FORMATION
                        npc.yawDeg = lerpAngle(npc.yawDeg, slot.yawDeg, 1f - exp(-8f * clampedDt))
                        if (commanderOnParade && (commanderInspected || hypot(playerX - npc.x, playerZ - npc.z) < 22f)) {
                            HumanoidPose.setSalute(targetPose)
                        } else if (slot.isLeaderSlot) {
                            HumanoidPose.setSupervising(targetPose, worldTime, npc.phaseOffset)
                        } else {
                            HumanoidPose.setIdle(targetPose, worldTime, npc.phaseOffset, holdingWeapon = npc.hasActiveWeapon)
                        }
                    }
                    npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                }
                presentCount = arrived
                expectedCount = assignedSlots.size
                if (!commanderInspected) {
                    announcementIndex = ((phaseTimerSec / 14f).toInt() % 3)
                } else {
                    announcementIndex = 3
                }
            }

            FormationPhase.DISPERSING -> {
                if (!anyDismissingStillWalking || phaseTimerSec > 24f) {
                    for (npc in soldiers) {
                        if (npc.formationState != NpcFormationState.NORMAL_DUTY) {
                            npc.formationState = NpcFormationState.NORMAL_DUTY
                            npc.routeQueue.clear()
                        }
                    }
                    assignedSlots.clear()
                    presentCount = 0
                    expectedCount = 0
                    phase = FormationPhase.INACTIVE
                    phaseTimerSec = 0f
                }
            }

            FormationPhase.INACTIVE -> Unit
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
     * Update 11: Assigns strictly separated unit formation blocks on the Central Parade Ground!
     * Each unit gets its own dedicated sub-zone in a disciplined 3x3 battalion layout (X: -24, 0, +24; Z rows: 14, 23, 32).
     * Different units NEVER mix, and every unit's leader stands centered 2.0m in front facing North (180°).
     */
    private fun rebuildCommanderUnitSlots(soldiers: List<NpcSoldier>) {
        val activeUnits = synchronized(summonedUnits) { summonedUnits.toList() }
        // Remove slots for non-summoned units
        val activeSet = activeUnits.toSet()
        assignedSlots.entries.removeAll { (_, slot) -> slot.unitId == null || slot.unitId !in activeSet }

        // Dedicated strictly non-overlapping block origins for all 9 BaseUnitId units on Central Parade Ground (X: -36..36, Z: 10..40)
        // Row 0: leader Z=11.0, troops Z=12.6..17.8 | Row 1: leader Z=21.6, troops Z=23.2..28.4 | Row 2: leader Z=31.6, troops Z=33.2..38.4
        // Minimum guaranteed corridor between adjacent unit blocks: >= 3.2m in Z and >= 11.5m in X!
        val blockCenters = mapOf(
            BaseUnitId.BASE_SECURITY to (-24.5f to 12.6f),
            BaseUnitId.TRAINING      to (  0.0f to 12.6f),
            BaseUnitId.ADMIN_HQ      to ( 24.5f to 12.6f),
            BaseUnitId.AIR_DEFENSE   to (-24.5f to 23.2f),
            BaseUnitId.MISSILE_UNIT  to (  0.0f to 23.2f),
            BaseUnitId.AIRFIELD      to ( 24.5f to 23.2f),
            BaseUnitId.LOGISTICS     to (-24.5f to 33.2f),
            BaseUnitId.MAINTENANCE   to (  0.0f to 33.2f),
            BaseUnitId.MEDICAL       to ( 24.5f to 33.2f)
        )

        val colSpacing = 1.60f
        val rowSpacing = 1.55f

        for (unit in activeUnits) {
            val (centerX, frontZ) = blockCenters[unit] ?: (0f to 23.2f)
            val maxBlockZ = frontZ + 5.2f // Hard Z ceiling keeps >= 3.2m clear gap to the next unit's leader!
            val members = soldiers.filter {
                it.unitId == unit &&
                    it.role != NpcRole.HOSPITAL_PATIENT_BED &&
                    it.role != NpcRole.HOSPITAL_PATIENT_WAITING &&
                    it.transportState == PassengerTransportState.NONE
            }
            if (members.isEmpty()) continue

            // Pick visually identifiable unit leader (or first senior member) to stand centered 1.6m in front facing North (180°)
            val leader = members.firstOrNull { it.isUnitLeader } ?: members.first()
            val troops = members.filter { it.id != leader.id }

            if (!assignedSlots.containsKey(leader.id)) {
                val leaderZ = (frontZ - 1.60f).coerceAtLeast(10.8f)
                assignedSlots[leader.id] = FormationSlot(
                    battalionIndex = unit.ordinal,
                    x = centerX,
                    z = leaderZ,
                    yawDeg = 180f,
                    isLeaderSlot = true,
                    unitId = unit
                )
                leader.routeQueue.clear()
                leader.routeQueue.addAll(BaseNavigationGraph.computeRoadRoute(leader.x, leader.z, centerX, leaderZ))
                leader.formationState = NpcFormationState.WALKING_TO_PARADE
            }

            val troopCount = troops.size
            // Dynamically pick 5..8 columns so even large units stay within <= 4 rows and never spill into adjacent unit blocks
            val colsPerUnit = when {
                troopCount > 24 -> 8
                troopCount > 16 -> 7
                troopCount > 10 -> 6
                else -> 5
            }
            for ((idx, soldier) in troops.withIndex()) {
                val row = idx / colsPerUnit
                val col = idx % colsPerUnit
                val rowStart = row * colsPerUnit
                val itemsInRow = (troopCount - rowStart).coerceIn(1, colsPerUnit)
                val halfSpan = (itemsInRow - 1) * 0.5f
                val minBlockX = (centerX - 6.4f).coerceAtLeast(-34.2f)
                val maxBlockX = (centerX + 6.4f).coerceAtMost(34.2f)
                val sx = (centerX + (col - halfSpan) * colSpacing).coerceIn(minBlockX, maxBlockX)
                val sz = (frontZ + row * rowSpacing).coerceIn(frontZ, maxBlockZ)
                if (!assignedSlots.containsKey(soldier.id)) {
                    assignedSlots[soldier.id] = FormationSlot(
                        battalionIndex = unit.ordinal,
                        x = sx,
                        z = sz,
                        yawDeg = 180f,
                        isLeaderSlot = false,
                        unitId = unit
                    )
                    soldier.routeQueue.clear()
                    soldier.routeQueue.addAll(BaseNavigationGraph.computeRoadRoute(soldier.x, soldier.z, sx, sz))
                    soldier.formationState = NpcFormationState.WALKING_TO_PARADE
                }
            }
        }
        expectedCount = assignedSlots.size
    }

    private fun assignMorningFormationSlots(soldiers: List<NpcSoldier>) {
        assignedSlots.clear()
        val leaders = ArrayList<NpcSoldier>()
        val troops = ArrayList<NpcSoldier>()
        for (s in soldiers) {
            if (!isFormationParticipant(s)) continue
            if (s.role == NpcRole.TRAIN_GROUP_A_LEADER ||
                s.role == NpcRole.TRAIN_GROUP_B_LEADER ||
                s.role == NpcRole.TRAIN_GROUP_C_LEADER
            ) {
                leaders.add(s)
            } else {
                troops.add(s)
            }
        }

        val platoonCenters = floatArrayOf(-16.0f, 0.0f, 16.0f)
        for ((idx, leader) in leaders.take(3).withIndex()) {
            assignedSlots[leader.id] = FormationSlot(
                battalionIndex = idx,
                x = platoonCenters[idx],
                z = 13.5f,
                yawDeg = 180f,
                isLeaderSlot = true,
                unitId = leader.unitId
            )
        }

        val maxTroops = troops.take(48)
        val colsPerPlatoon = 4
        val colSpacingM = 2.05f
        val rowSpacingM = 2.00f
        val baseRowZ = 16.5f
        val perPlatoonCounts = IntArray(3)
        val basePerPlatoon = maxTroops.size / 3
        val remainder = maxTroops.size % 3
        for (p in 0..2) {
            perPlatoonCounts[p] = basePerPlatoon + if (p < remainder) 1 else 0
        }

        var cursor = 0
        for (platoon in 0..2) {
            val count = perPlatoonCounts[platoon]
            val centerX = platoonCenters[platoon]
            for (localIdx in 0 until count) {
                if (cursor >= maxTroops.size) break
                val soldier = maxTroops[cursor++]
                val row = localIdx / colsPerPlatoon
                val col = localIdx % colsPerPlatoon
                val rowStart = row * colsPerPlatoon
                val itemsInRow = (count - rowStart).coerceIn(1, colsPerPlatoon)
                val halfSpan = (itemsInRow - 1) * 0.5f
                val sx = centerX + (col - halfSpan) * colSpacingM
                val sz = baseRowZ + row * rowSpacingM
                assignedSlots[soldier.id] = FormationSlot(
                    battalionIndex = platoon,
                    x = sx,
                    z = sz,
                    yawDeg = 180f,
                    isLeaderSlot = false,
                    unitId = soldier.unitId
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
