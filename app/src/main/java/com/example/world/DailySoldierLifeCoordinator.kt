package com.example.world

import com.example.engine.AABB
import com.example.engine.HumanoidPose
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

enum class DailyRoutinePhase(val labelEn: String, val labelAr: String) {
    MORNING_PARADE("Morning Parade", "الطابور الصباحي"),
    MIDDAY_TRAINING("Daily Training & Duties", "التدريبات والمهام اليومية"),
    AFTERNOON_MEALS_AND_REST("Lunch & Rest Period", "الغداء وفترة الراحة"),
    EVENING_PRAYER("Evening Prayer at Base Mosque", "صلاة المساء في مسجد القاعدة"),
    EVENING_DUTIES("Evening Duties & Security Prep", "المهام المسائية وتجهيز الحراسة"),
    NIGHT_BARRACKS("Night Barracks & Guard Shift", "المبيت الليلي ونوبات الحراسة")
}

/**
 * Update 14 Part 1 §2: Authoritative per-unit daily schedule definition binding each of the 9 units
 * to its dedicated barracks, uniform, work destination, formation destination, and rest area.
 */
data class DailyUnitScheduleEntry(
    val unit: BaseUnitId,
    val barracksId: String,
    val workDestX: Float,
    val workDestZ: Float,
    val restAreaX: Float,
    val restAreaZ: Float,
    val participatesInPrayer: Boolean
)

enum class TrainingGroupType(
    val labelEn: String,
    val labelAr: String,
    val stationX: Float,
    val stationZ: Float
) {
    PUSHUPS("Push-ups & Calisthenics", "تمارين الضغط واللياقة", -53.5f, 84.8f),
    RUNNING("Running Track Laps", "الجري حول المضمار", -84f, 90f),
    WEIGHTLIFTING("Weightlifting & Strength", "رفع الأثقال والقوة", WorldExpansionTownsBuilder.WEIGHTLIFTING_PAD_X, WorldExpansionTownsBuilder.WEIGHTLIFTING_PAD_Z),
    FICTIONAL_TARGET_RANGE("Fictional Target Range", "رماية الأهداف التدريبية", -114.4f, 89.5f),
    SWIMMING_POOL("Swimming Pool Training", "تدريبات المسبح العسكري", WorldExpansionTownsBuilder.SWIMMING_POOL.centerX, WorldExpansionTownsBuilder.SWIMMING_POOL.centerZ)
}

data class TrainingGroupStatus(
    val group: TrainingGroupType,
    val activeCount: Int,
    val leaderName: String
)

/**
 * Update 15 Complete Daily Soldier Life Coordinator.
 * Synchronizes cleanly with the 30-minute continuous 24-hour day cycle:
 * - MIDDAY_TRAINING (09:00..13:00): 5 physically separated training facilities (Fitness/Push-ups & Weightlifting,
 *   Running Track, General Obstacle/Drill, Fictional Target Range, Deep Recessed Swimming Pool).
 * - AFTERNOON_MEALS_AND_REST (13:00..16:00): Restaurant lunch -> Central Soldier Rest Facility (-26, 80).
 * - EVENING_PRAYER (16:00..18:00): Capacity-aware multi-group interior prayer inside Base Mosque (zero outdoor crowding).
 */
class DailySoldierLifeCoordinator {

    companion object {
        /** Authoritative single-source schedule registry for all 9 military & service units. */
        val UNIT_SCHEDULES: Map<BaseUnitId, DailyUnitScheduleEntry> = mapOf(
            BaseUnitId.BASE_SECURITY to DailyUnitScheduleEntry(BaseUnitId.BASE_SECURITY, "barracks_1", 0f, 114f, BaseExpansionAndMosqueBuilder.REST_HALL_CX, BaseExpansionAndMosqueBuilder.REST_HALL_CZ, participatesInPrayer = false),
            BaseUnitId.TRAINING to DailyUnitScheduleEntry(BaseUnitId.TRAINING, "barracks_2", -84f, 65f, BaseExpansionAndMosqueBuilder.REST_HALL_CX, BaseExpansionAndMosqueBuilder.REST_HALL_CZ, participatesInPrayer = true),
            BaseUnitId.ADMIN_HQ to DailyUnitScheduleEntry(BaseUnitId.ADMIN_HQ, "barracks_9", 0f, -24f, BaseExpansionAndMosqueBuilder.REST_HALL_CX, BaseExpansionAndMosqueBuilder.REST_HALL_CZ, participatesInPrayer = true),
            BaseUnitId.AIR_DEFENSE to DailyUnitScheduleEntry(BaseUnitId.AIR_DEFENSE, "barracks_3", -72f, -66f, BaseExpansionAndMosqueBuilder.REST_HALL_CX, BaseExpansionAndMosqueBuilder.REST_HALL_CZ, participatesInPrayer = true),
            BaseUnitId.MISSILE_UNIT to DailyUnitScheduleEntry(BaseUnitId.MISSILE_UNIT, "barracks_4", 70f, -66f, BaseExpansionAndMosqueBuilder.REST_HALL_CX, BaseExpansionAndMosqueBuilder.REST_HALL_CZ, participatesInPrayer = true),
            BaseUnitId.AIRFIELD to DailyUnitScheduleEntry(BaseUnitId.AIRFIELD, "barracks_8", 156f, 2f, BaseExpansionAndMosqueBuilder.REST_HALL_CX, BaseExpansionAndMosqueBuilder.REST_HALL_CZ, participatesInPrayer = true),
            BaseUnitId.LOGISTICS to DailyUnitScheduleEntry(BaseUnitId.LOGISTICS, "barracks_5", 168f, 76f, BaseExpansionAndMosqueBuilder.REST_HALL_CX, BaseExpansionAndMosqueBuilder.REST_HALL_CZ, participatesInPrayer = true),
            BaseUnitId.MAINTENANCE to DailyUnitScheduleEntry(BaseUnitId.MAINTENANCE, "barracks_6", 104f, 22f, BaseExpansionAndMosqueBuilder.REST_HALL_CX, BaseExpansionAndMosqueBuilder.REST_HALL_CZ, participatesInPrayer = true),
            BaseUnitId.MEDICAL to DailyUnitScheduleEntry(BaseUnitId.MEDICAL, "barracks_7", 64f, 68f, BaseExpansionAndMosqueBuilder.REST_HALL_CX, BaseExpansionAndMosqueBuilder.REST_HALL_CZ, participatesInPrayer = false)
        )
    }

    @Volatile var currentPhase: DailyRoutinePhase = DailyRoutinePhase.MORNING_PARADE; private set
    @Volatile var activeTrainingGroupCounts: Map<TrainingGroupType, Int> = emptyMap(); private set
    @Volatile var totalSoldiersInTraining: Int = 0; private set
    @Volatile var activePrayerParticipantsCount: Int = 0; private set
    @Volatile var activePrayerWaveIndex: Int = 0; private set
    @Volatile var activeRestingSoldiersCount: Int = 0; private set
    @Volatile var completedDaysCount: Int = 0; private set

    private val groupAssignments = HashMap<String, TrainingGroupType>()
    private val groupSlotIndices = HashMap<String, Int>()
    private val groupLeaders = HashMap<TrainingGroupType, String>()
    // Maps soldierId -> Pair(waveIndex 0 or 1, interiorSlotIndex 0..23)
    private val prayerWaveAssignments = HashMap<String, Pair<Int, Int>>()
    private val restSeatAssignments = HashMap<String, Int>()
    private var elapsedSec: Float = 0f
    private var lastObservedHour: Float = -1f

    fun phaseForHour(worldTimeHours: Float): DailyRoutinePhase {
        val h = ((worldTimeHours % 24f) + 24f) % 24f
        return when {
            h >= 6.0f && h < 9.0f -> DailyRoutinePhase.MORNING_PARADE
            h >= 9.0f && h < 13.0f -> DailyRoutinePhase.MIDDAY_TRAINING
            h >= 13.0f && h < 16.0f -> DailyRoutinePhase.AFTERNOON_MEALS_AND_REST
            h >= 16.0f && h < 18.0f -> DailyRoutinePhase.EVENING_PRAYER
            h >= 18.0f && h < 21.0f -> DailyRoutinePhase.EVENING_DUTIES
            else -> DailyRoutinePhase.NIGHT_BARRACKS
        }
    }

    fun getTrainingGroupStatuses(): List<TrainingGroupStatus> {
        return TrainingGroupType.entries.map { type ->
            TrainingGroupStatus(
                group = type,
                activeCount = activeTrainingGroupCounts[type] ?: 0,
                leaderName = groupLeaders[type] ?: "Drill Instructor"
            )
        }
    }

    fun getAssignedGroup(soldierId: String): TrainingGroupType? = groupAssignments[soldierId]

    fun update(
        dt: Float,
        worldTimeHours: Float,
        soldiers: List<NpcSoldier>,
        staticColliders: List<AABB>,
        doors: List<InteractiveDoor> = emptyList()
    ) {
        val stepDt = dt.coerceIn(0f, 0.25f)
        elapsedSec += stepDt
        val normHour = ((worldTimeHours % 24f) + 24f) % 24f
        if (lastObservedHour > 20f && normHour < 8f) {
            completedDaysCount++
        }
        lastObservedHour = normHour

        val newPhase = phaseForHour(normHour)
        currentPhase = newPhase
        for (s in soldiers) {
            s.isDrivenByDailyLife = false
        }

        if (groupAssignments.isEmpty() && soldiers.isNotEmpty()) {
            assignTrainingGroups(soldiers)
        }
        if (prayerWaveAssignments.isEmpty() && soldiers.isNotEmpty()) {
            assignPrayerAndRestSlots(soldiers)
        }

        val counts = HashMap<TrainingGroupType, Int>()
        for (g in TrainingGroupType.entries) counts[g] = 0

        if (newPhase != DailyRoutinePhase.MIDDAY_TRAINING) {
            for (s in soldiers) {
                if (s.y < 0f) s.y = BaseNavigationGraph.sampleWorldGroundY(s.x, s.z)
            }
            activeTrainingGroupCounts = counts
            totalSoldiersInTraining = 0
        }

        // Update 15 Part 2 §1: Capacity-aware multi-group interior prayer at Base Mosque (16:00..18:00)
        // Wave 0 prays inside (16:00..16:55), exits smoothly; Wave 1 enters cleanly (17:00..17:55) — zero outdoor crowding!
        if (newPhase == DailyRoutinePhase.EVENING_PRAYER) {
            activeRestingSoldiersCount = 0
            updateEveningPrayerRoutine(stepDt, normHour, soldiers, staticColliders, doors)
            return
        } else {
            activePrayerParticipantsCount = 0
            for (s in soldiers) {
                if (prayerWaveAssignments.containsKey(s.id) && BaseExpansionAndMosqueBuilder.isInsideMosqueHall(s.x, s.z)) {
                    // Guide smoothly out through East Mosque doorway
                    val targetX = BaseExpansionAndMosqueBuilder.MOSQUE_APPROACH_X
                    val targetZ = BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_Z
                    doors.firstOrNull { it.id == "door_base_mosque" }?.isOpen = true
                    walkGroundedStep(s, targetX, targetZ, 2.35f, stepDt, allowMosqueDoor = true)
                }
            }
        }

        // Update 15 Part 2 §2: Post-Lunch Central Soldier Rest Facility (14:00..16:00)
        if (newPhase == DailyRoutinePhase.AFTERNOON_MEALS_AND_REST && normHour >= 14.0f) {
            updateAfternoonRestRoutine(stepDt, soldiers, staticColliders, doors)
            return
        } else {
            activeRestingSoldiersCount = 0
        }

        if (newPhase != DailyRoutinePhase.MIDDAY_TRAINING) {
            return
        }

        var inTraining = 0
        for (s in soldiers) {
            val group = groupAssignments[s.id] ?: continue
            if (s.formationState != NpcFormationState.NORMAL_DUTY) continue
            if (s.lunchState != NpcLunchState.NORMAL_DUTY) continue
            if (s.nightState != NpcNightState.DAYTIME_NORMAL) continue
            if (s.transportState != PassengerTransportState.NONE) continue
            s.isDrivenByDailyLife = true

            val slotIdx = groupSlotIndices[s.id] ?: 0
            val isLeader = groupLeaders[group] == s.displayName
            counts[group] = (counts[group] ?: 0) + 1
            inTraining++

            val (targetX, targetZ, targetYaw) = computeTrainingTarget(group, slotIdx, isLeader, elapsedSec + s.phaseOffset)
            val p = WorldExpansionTownsBuilder.SWIMMING_POOL

            if (group == TrainingGroupType.SWIMMING_POOL && !isLeader) {
                // Controlled aquatic entry: approach via East gate/stairs (-152.5, 84) before entering recessed pool water
                val inWater = p.isInsideWater(s.x, s.z)
                val onDeck = p.isInsideDeck(s.x, s.z)
                if (!inWater && !onDeck) {
                    // Walk on ground along dirt connecting walkway toward the East pool access gate
                    val gateX = p.deckMaxX + 1.2f
                    val gateZ = p.centerZ
                    val dGate = hypot(gateX - s.x, gateZ - s.z)
                    if (dGate > 0.7f) {
                        walkGroundedStep(s, gateX, gateZ, 2.25f, stepDt, allowSwimmingPool = false)
                        continue
                    }
                }
                if (!inWater) {
                    // Step onto raised tiled deck (0.85m) and enter lane from East edge
                    val entryX = p.waterMaxX - 1.2f
                    val entryZ = targetZ
                    val dEntry = hypot(entryX - s.x, entryZ - s.z)
                    if (dEntry > 0.55f) {
                        val step = (1.85f * stepDt).coerceAtMost(dEntry)
                        s.x += ((entryX - s.x) / dEntry) * step
                        s.z += ((entryZ - s.z) / dEntry) * step
                        s.y = p.deckY
                        s.yawDeg = lerpAngleDeg(s.yawDeg, (atan2((entryX - s.x).toDouble(), (entryZ - s.z).toDouble()) * 180.0 / PI).toFloat(), 1f - exp(-8f * stepDt))
                        s.walkPhase += step * 2.6f
                        s.isCurrentlyMoving = true
                        s.speedMps = 1.85f
                        s.state = NpcState.WALKING
                        HumanoidPose.setLocomotion(s.pose, s.walkPhase, 0.55f, isSprinting = false, isCrouching = false, holdingWeapon = false)
                        continue
                    }
                }
                // Swimming inside recessed water basin (waterY = 0.72m, basinFloorY = 0.04m)
                val dx = targetX - s.x
                val dz = targetZ - s.z
                val dist = hypot(dx, dz)
                if (dist > 0.12f) {
                    val step = (1.18f * stepDt).coerceAtMost(dist)
                    s.x += (dx / dist) * step
                    s.z += (dz / dist) * step
                    s.yawDeg = lerpAngleDeg(s.yawDeg, targetYaw, 1f - exp(-7f * stepDt))
                }
                s.y = p.waterY - 0.55f // Keeps swimmer torso/head cleanly at water surface (0.72m), never below floor
                s.isCurrentlyMoving = true
                s.speedMps = 1.18f
                s.state = NpcState.TRAINING_PT
                applySwimmingPose(s.pose, elapsedSec * 2.4f + s.phaseOffset * 1.37f)
                continue
            }

            val dx = targetX - s.x
            val dz = targetZ - s.z
            val dist = hypot(dx, dz)

            if (group == TrainingGroupType.RUNNING && !isLeader) {
                val step = (3.4f * stepDt).coerceAtMost(dist)
                if (dist > 0.1f) {
                    s.x += (dx / dist) * step
                    s.z += (dz / dist) * step
                    s.yawDeg = (atan2(dx.toDouble(), dz.toDouble()) * 180.0 / PI).toFloat()
                    s.walkPhase += step * 3.0f
                    s.isCurrentlyMoving = true
                    s.speedMps = 3.4f
                }
                s.y = BaseNavigationGraph.sampleWorldGroundY(s.x, s.z)
                s.state = NpcState.TRAINING_PT
                applyRunningPose(s.pose, s.walkPhase)
            } else if (dist > 0.45f) {
                walkGroundedStep(s, targetX, targetZ, 2.25f, stepDt, allowSwimmingPool = (group == TrainingGroupType.SWIMMING_POOL))
            } else {
                s.x = targetX
                s.z = targetZ
                s.yawDeg = lerpAngleDeg(s.yawDeg, targetYaw, 1f - exp(-7f * stepDt))
                s.isCurrentlyMoving = false
                s.speedMps = 0f
                val t = elapsedSec * 2.4f + s.phaseOffset * 1.37f
                s.y = if (group == TrainingGroupType.SWIMMING_POOL && isLeader) p.deckY else BaseNavigationGraph.sampleWorldGroundY(s.x, s.z)
                if (isLeader) {
                    s.state = NpcState.SUPERVISING
                    applySupervisorPose(s.pose, t)
                } else {
                    when (group) {
                        TrainingGroupType.PUSHUPS -> {
                            s.state = NpcState.TRAINING_PT
                            applyPushupPose(s.pose, t)
                        }
                        TrainingGroupType.WEIGHTLIFTING -> {
                            s.state = NpcState.TRAINING_PT
                            applyWeightliftingPose(s.pose, t)
                        }
                        TrainingGroupType.FICTIONAL_TARGET_RANGE -> {
                            s.state = NpcState.TRAINING_RANGE
                            applyTargetRangePose(s.pose, t)
                        }
                        TrainingGroupType.RUNNING, TrainingGroupType.SWIMMING_POOL -> {
                            s.state = NpcState.TRAINING_PT
                        }
                    }
                }
            }
        }

        activeTrainingGroupCounts = counts
        totalSoldiersInTraining = inTraining
    }

    private fun walkGroundedStep(
        s: NpcSoldier,
        targetX: Float,
        targetZ: Float,
        moveSpeed: Float,
        dt: Float,
        allowSwimmingPool: Boolean = false,
        allowMosqueDoor: Boolean = false
    ) {
        val dx = targetX - s.x
        val dz = targetZ - s.z
        val dist = hypot(dx, dz).coerceAtLeast(0.001f)
        val step = (moveSpeed * dt).coerceAtMost(dist)
        val nextX = s.x + (dx / dist) * step
        val nextZ = s.z + (dz / dist) * step
        if (!allowSwimmingPool && BaseNavigationGraph.isInsideSwimmingPoolWater(nextX, nextZ)) {
            // Deflect cleanly around the safety perimeter of the swimming pool — never walk through water
            s.z += if (s.z < WorldExpansionTownsBuilder.SWIMMING_POOL.centerZ) -step else step
        } else {
            s.x = nextX
            s.z = nextZ
        }
        s.y = if (allowMosqueDoor && BaseExpansionAndMosqueBuilder.isInsideMosqueHall(s.x, s.z)) {
            BaseExpansionAndMosqueBuilder.MOSQUE_FLOOR_Y
        } else {
            BaseNavigationGraph.sampleWorldGroundY(s.x, s.z)
        }
        s.yawDeg = lerpAngleDeg(s.yawDeg, (atan2(dx.toDouble(), dz.toDouble()) * 180.0 / PI).toFloat(), 1f - exp(-8f * dt))
        s.walkPhase += step * 2.55f
        s.isCurrentlyMoving = true
        s.speedMps = moveSpeed
        s.state = NpcState.WALKING
        HumanoidPose.setLocomotion(s.pose, s.walkPhase, 0.60f, isSprinting = false, isCrouching = false, holdingWeapon = false)
    }

    private fun assignTrainingGroups(soldiers: List<NpcSoldier>) {
        val candidates = soldiers.filter { s ->
            s.role == NpcRole.TRAIN_GROUP_A ||
                s.role == NpcRole.TRAIN_GROUP_A_LEADER ||
                s.role == NpcRole.TRAIN_GROUP_B ||
                s.role == NpcRole.TRAIN_GROUP_B_LEADER ||
                s.role == NpcRole.TRAIN_GROUP_C_RANGE ||
                s.role == NpcRole.TRAIN_GROUP_C_LEADER ||
                s.role == NpcRole.BASE_RUNNER ||
                s.role == NpcRole.TROOP_WAITING_SOLDIER ||
                s.role == NpcRole.COURTYARD_RESTING
        }
        val groups = TrainingGroupType.entries
        val perGroupCount = HashMap<TrainingGroupType, Int>()
        for ((index, soldier) in candidates.withIndex()) {
            val chosenGroup = when (soldier.role) {
                NpcRole.TRAIN_GROUP_C_RANGE, NpcRole.TRAIN_GROUP_C_LEADER -> TrainingGroupType.FICTIONAL_TARGET_RANGE
                NpcRole.BASE_RUNNER -> TrainingGroupType.RUNNING
                NpcRole.TRAIN_GROUP_A, NpcRole.TRAIN_GROUP_A_LEADER ->
                    if (index % 2 == 0) TrainingGroupType.PUSHUPS else TrainingGroupType.WEIGHTLIFTING
                NpcRole.TRAIN_GROUP_B, NpcRole.TRAIN_GROUP_B_LEADER ->
                    if (index % 2 == 0) TrainingGroupType.SWIMMING_POOL else TrainingGroupType.RUNNING
                else -> groups[index % groups.size]
            }
            val slot = perGroupCount[chosenGroup] ?: 0
            perGroupCount[chosenGroup] = slot + 1
            groupAssignments[soldier.id] = chosenGroup
            groupSlotIndices[soldier.id] = slot
            if (!groupLeaders.containsKey(chosenGroup) && (soldier.isUnitLeader || slot == 0)) {
                groupLeaders[chosenGroup] = soldier.displayName
            }
        }
    }

    private fun assignPrayerAndRestSlots(soldiers: List<NpcSoldier>) {
        val mosqueCapacity = BaseExpansionAndMosqueBuilder.MOSQUE_PRAYER_SLOTS.size // 24 per wave
        val restCapacity = BaseExpansionAndMosqueBuilder.REST_HALL_SEAT_SLOTS.size  // 36 unique seats
        var prayerTotal = 0
        var restIdx = 0
        for (s in soldiers) {
            val sched = UNIT_SCHEDULES[s.unitId] ?: continue
            val isEssential = s.isFixedEntranceGuard ||
                s.role == NpcRole.GATE_GUARD ||
                s.role == NpcRole.WATCHTOWER_GUARD ||
                s.role == NpcRole.GATE_INSPECTOR ||
                s.role == NpcRole.GATE_SUPERVISOR ||
                s.role == NpcRole.NIGHT_SECURITY_PATROL ||
                s.role == NpcRole.HOSPITAL_DOCTOR ||
                s.role == NpcRole.HOSPITAL_NURSE ||
                s.role == NpcRole.HOSPITAL_PATIENT_BED ||
                s.role == NpcRole.HOSPITAL_PATIENT_WAITING
            if (isEssential) continue

            if (sched.participatesInPrayer && prayerTotal < mosqueCapacity * 2) {
                val wave = prayerTotal / mosqueCapacity // Wave 0 (first 24) or Wave 1 (next 24)
                val slotInWave = prayerTotal % mosqueCapacity
                prayerWaveAssignments[s.id] = wave to slotInWave
                prayerTotal++
            }
            if (restIdx < restCapacity) {
                restSeatAssignments[s.id] = restIdx++
            }
        }
    }

    /**
     * Capacity-aware multi-group interior mosque prayer:
     * - 16:00..16:52: Wave 0 enters inside the prayer hall (max 24 slots, strictly inside walls); Wave 1 stays calmly in Rest Hall / home post.
     * - 16:52..17:02: Wave 0 exits cleanly via the East doorway back toward barracks/rest areas.
     * - 17:02..17:55: Wave 1 enters cleanly into the empty interior prayer slots.
     * Result: ZERO crowding outside the Mosque, ZERO doorway blocking, EVERY praying soldier is strictly inside!
     */
    private fun updateEveningPrayerRoutine(
        dt: Float,
        normHour: Float,
        soldiers: List<NpcSoldier>,
        staticColliders: List<AABB>,
        doors: List<InteractiveDoor>
    ) {
        val slots = BaseExpansionAndMosqueBuilder.MOSQUE_PRAYER_SLOTS
        val mosqueDoor = doors.firstOrNull { it.id == "door_base_mosque" }
        val activeWave = if (normHour < 16.95f) 0 else 1
        val wave0Exiting = normHour in 16.86f..17.02f
        val wave1AllowedToEnter = normHour >= 17.02f
        activePrayerWaveIndex = activeWave

        var prayingNow = 0
        for (s in soldiers) {
            val (wave, slotIdx) = prayerWaveAssignments[s.id] ?: continue
            if (s.formationState != NpcFormationState.NORMAL_DUTY) continue
            if (s.lunchState != NpcLunchState.NORMAL_DUTY) continue
            if (s.nightState != NpcNightState.DAYTIME_NORMAL) continue
            if (s.transportState != PassengerTransportState.NONE) continue

            val shouldBeInMosque = when (wave) {
                0 -> !wave0Exiting && normHour < 16.86f
                else -> wave1AllowedToEnter && normHour < 17.92f
            }

            if (!shouldBeInMosque) {
                // If exiting Mosque, walk smoothly out the doorway and back toward Central Rest Hall / home
                if (BaseExpansionAndMosqueBuilder.isInsideMosqueHall(s.x, s.z) ||
                    hypot(s.x - BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_X, s.z - BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_Z) < 6.0f
                ) {
                    s.isDrivenByDailyLife = true
                    mosqueDoor?.isOpen = true
                    walkGroundedStep(s, BaseExpansionAndMosqueBuilder.MOSQUE_APPROACH_X + 4.5f, BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_Z, 2.4f, dt, allowMosqueDoor = true)
                }
                continue
            }
            s.isDrivenByDailyLife = true

            val (slotX, slotZ, slotYaw) = slots[slotIdx % slots.size]
            val distToSlot = hypot(slotX - s.x, slotZ - s.z)
            if (distToSlot < 0.45f) {
                s.x = slotX
                s.z = slotZ
                s.y = BaseExpansionAndMosqueBuilder.MOSQUE_FLOOR_Y
                s.yawDeg = lerpAngleDeg(s.yawDeg, slotYaw, 1f - exp(-8f * dt))
                s.isCurrentlyMoving = false
                s.speedMps = 0f
                s.state = NpcState.PRAYING
                HumanoidPose.setPrayer(s.pose, elapsedSec)
                prayingNow++
            } else {
                val insideHall = BaseExpansionAndMosqueBuilder.isInsideMosqueHall(s.x, s.z)
                val nearDoor = hypot(s.x - BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_X, s.z - BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_Z) < 5.0f
                if (!insideHall && nearDoor) {
                    mosqueDoor?.isOpen = true
                    // Respect physical door clearance before crossing threshold
                    if (mosqueDoor != null && mosqueDoor.openFraction < 0.40f &&
                        hypot(s.x - BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_X, s.z - BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_Z) < 1.8f
                    ) {
                        s.isCurrentlyMoving = false
                        s.speedMps = 0f
                        s.state = NpcState.IDLE
                        HumanoidPose.setIdle(s.pose, elapsedSec, s.phaseOffset, holdingWeapon = false)
                        continue
                    }
                }
                val targetX = if (insideHall) slotX else BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_X - 0.65f
                val targetZ = if (insideHall) slotZ else BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_Z
                walkGroundedStep(s, targetX, targetZ, 2.75f, dt, allowMosqueDoor = true)
            }
        }
        activePrayerParticipantsCount = prayingNow
    }

    /**
     * Update 15 Part 2 §2: Organized Post-Lunch Rest inside the Large Central Soldier Rest Facility (-26, 80).
     * Each soldier gets a uniquely owned indoor chair or shaded terrace bench, enters via doorway,
     * and never crowds or floats.
     */
    private fun updateAfternoonRestRoutine(
        dt: Float,
        soldiers: List<NpcSoldier>,
        staticColliders: List<AABB>,
        doors: List<InteractiveDoor>
    ) {
        val restSeats = BaseExpansionAndMosqueBuilder.REST_HALL_SEAT_SLOTS
        val restDoor = doors.firstOrNull { it.id == "door_soldier_rest_hall" }
        var resting = 0

        for (s in soldiers) {
            val seatIdx = restSeatAssignments[s.id] ?: continue
            if (s.formationState != NpcFormationState.NORMAL_DUTY) continue
            if (s.lunchState != NpcLunchState.NORMAL_DUTY) continue
            if (s.nightState != NpcNightState.DAYTIME_NORMAL) continue
            if (s.transportState != PassengerTransportState.NONE) continue
            s.isDrivenByDailyLife = true

            val (seatX, seatZ, seatYaw) = restSeats[seatIdx % restSeats.size]
            val seatIsIndoor = seatZ >= BaseExpansionAndMosqueBuilder.REST_HALL_DOOR_Z + 0.5f
            val soldierIsIndoor = BaseExpansionAndMosqueBuilder.isInsideRestHall(s.x, s.z)

            val distToSeat = hypot(seatX - s.x, seatZ - s.z)
            if (distToSeat < 0.52f) {
                s.x = seatX
                s.z = seatZ
                s.y = if (seatIsIndoor) BaseExpansionAndMosqueBuilder.REST_HALL_FLOOR_Y else BaseNavigationGraph.sampleWorldGroundY(s.x, s.z)
                s.yawDeg = lerpAngleDeg(s.yawDeg, seatYaw, 1f - exp(-8f * dt))
                s.isCurrentlyMoving = false
                s.speedMps = 0f
                s.state = NpcState.SITTING
                HumanoidPose.setRestBench(s.pose, elapsedSec, s.phaseOffset)
                resting++
            } else {
                val targetX: Float
                val targetZ: Float
                if (seatIsIndoor && !soldierIsIndoor) {
                    val distDoor = hypot(s.x - BaseExpansionAndMosqueBuilder.REST_HALL_DOOR_X, s.z - BaseExpansionAndMosqueBuilder.REST_HALL_DOOR_Z)
                    if (distDoor < 4.2f) restDoor?.isOpen = true
                    targetX = BaseExpansionAndMosqueBuilder.REST_HALL_DOOR_X
                    targetZ = BaseExpansionAndMosqueBuilder.REST_HALL_DOOR_Z + 0.85f
                } else {
                    targetX = seatX
                    targetZ = seatZ
                }
                walkGroundedStep(s, targetX, targetZ, 2.35f, dt)
                if (BaseExpansionAndMosqueBuilder.isInsideRestHall(s.x, s.z)) {
                    s.y = BaseExpansionAndMosqueBuilder.REST_HALL_FLOOR_Y
                }
            }
        }
        activeRestingSoldiersCount = resting
    }

    private fun computeTrainingTarget(
        group: TrainingGroupType,
        slotIdx: Int,
        isLeader: Boolean,
        phaseT: Float
    ): Triple<Float, Float, Float> {
        return when (group) {
            TrainingGroupType.PUSHUPS -> {
                // Facility A North: Fitness & Push-ups Pad (-53.5, 84.8), strictly East of Running Track
                if (isLeader) Triple(-49.2f, 84.8f, -90f)
                else {
                    val row = slotIdx / 3
                    val col = slotIdx % 3
                    Triple(-57.0f + col * 2.1f, 82.4f + row * 2.2f, 90f)
                }
            }
            TrainingGroupType.RUNNING -> {
                // Facility B: Dedicated Oval Running Track centered at (-84, 90), straightHalf=12, midR=9.25
                if (isLeader) Triple(-84f, 84.8f, 0f)
                else {
                    val theta = phaseT * 0.24f + slotIdx * 0.85f
                    val ox = -84f + cos(theta) * 20.5f
                    val oz = 90f + sin(theta) * 9.25f
                    val yaw = (atan2((-sin(theta) * 20.5f).toDouble(), (cos(theta) * 9.25f).toDouble()) * 180.0 / PI).toFloat()
                    Triple(ox, oz, yaw)
                }
            }
            TrainingGroupType.WEIGHTLIFTING -> {
                // Facility A South: Weightlifting & Strength Pad (-53.5, 94.0), under shaded steel canopy
                val gx = WorldExpansionTownsBuilder.WEIGHTLIFTING_PAD_X
                val gz = WorldExpansionTownsBuilder.WEIGHTLIFTING_PAD_Z
                if (isLeader) Triple(gx + 4.4f, gz, -90f)
                else {
                    val station = slotIdx % 3
                    val row = slotIdx / 3
                    Triple(gx - 3.6f + station * 3.6f, gz - 0.5f + row * 2.0f, 180f)
                }
            }
            TrainingGroupType.FICTIONAL_TARGET_RANGE -> {
                // Facility D: Fictional Target Range West of Track (stance line X = -114.4, targets at X = -125.0)
                if (isLeader) Triple(-112.8f, 89.5f, -90f)
                else {
                    val laneZ = 80.5f + (slotIdx % 4) * 6.0f
                    Triple(-114.4f, laneZ, -90f)
                }
            }
            TrainingGroupType.SWIMMING_POOL -> {
                // Facility E: Deep Recessed Swimming Pool at (-168, 84) with 4 East-West swimming lanes
                val p = WorldExpansionTownsBuilder.SWIMMING_POOL
                if (isLeader) Triple(p.deckMaxX - 1.2f, p.centerZ, -90f)
                else {
                    val lane = slotIdx % 4
                    val laneZ = p.waterMinZ + 1.4f + lane * 2.4f
                    val swimWave = sin(phaseT * 0.36f + slotIdx * 1.15f)
                    val swimX = p.centerX + swimWave * 6.8f
                    val swimDir = if (cos(phaseT * 0.36f + slotIdx * 1.15f) >= 0f) 90f else -90f
                    Triple(swimX, laneZ, swimDir)
                }
            }
        }
    }

    private fun applyPushupPose(pose: HumanoidPose, t: Float) {
        val rep = 0.5f + 0.5f * sin(t * 1.45f)
        pose.bodyLayPitchDeg = 0f
        pose.torsoPitchDeg = 68f + rep * 14f
        pose.pelvisOffsetY = -0.62f + rep * 0.16f
        pose.leftArmPitchDeg = -74f - rep * 18f
        pose.rightArmPitchDeg = -74f - rep * 18f
        pose.leftArmRollDeg = 14f + (1f - rep) * 16f
        pose.rightArmRollDeg = -14f - (1f - rep) * 16f
        pose.leftLegPitchDeg = 12f
        pose.rightLegPitchDeg = 12f
        pose.headPitchDeg = -22f
    }

    private fun applyWeightliftingPose(pose: HumanoidPose, t: Float) {
        val lift = 0.5f + 0.5f * sin(t * 1.1f)
        pose.bodyLayPitchDeg = 0f
        pose.torsoPitchDeg = 8f - lift * 6f
        pose.pelvisOffsetY = -0.10f * (1f - lift)
        pose.leftArmPitchDeg = -60f - lift * 100f
        pose.rightArmPitchDeg = -60f - lift * 100f
        pose.leftArmRollDeg = 18f
        pose.rightArmRollDeg = -18f
        pose.leftLegPitchDeg = -12f * (1f - lift)
        pose.rightLegPitchDeg = -12f * (1f - lift)
    }

    private fun applyTargetRangePose(pose: HumanoidPose, t: Float) {
        val breathe = sin(t * 0.8f) * 1.8f
        pose.bodyLayPitchDeg = 0f
        pose.torsoPitchDeg = 9f
        pose.headYawDeg = -12f
        pose.leftArmPitchDeg = -76f + breathe
        pose.rightArmPitchDeg = -74f + breathe
        pose.leftArmRollDeg = 16f
        pose.rightArmRollDeg = -12f
        pose.leftLegPitchDeg = 14f
        pose.rightLegPitchDeg = -10f
    }

    private fun applySwimmingPose(pose: HumanoidPose, t: Float) {
        val stroke = sin(t * 2.1f)
        pose.bodyLayPitchDeg = 0f
        pose.torsoPitchDeg = 62f
        pose.headYawDeg = stroke * 18f
        pose.leftArmPitchDeg = -110f + stroke * 58f
        pose.rightArmPitchDeg = -110f - stroke * 58f
        pose.leftArmRollDeg = 18f
        pose.rightArmRollDeg = -18f
        pose.leftLegPitchDeg = stroke * 22f
        pose.rightLegPitchDeg = -stroke * 22f
    }

    private fun applyRunningPose(pose: HumanoidPose, phase: Float) {
        val swing = sin(phase)
        pose.bodyLayPitchDeg = 0f
        pose.torsoPitchDeg = 11f
        pose.pelvisOffsetY = kotlin.math.abs(swing) * 0.05f
        pose.leftLegPitchDeg = swing * 38f
        pose.rightLegPitchDeg = -swing * 38f
        pose.leftArmPitchDeg = -swing * 34f
        pose.rightArmPitchDeg = swing * 34f
        pose.leftArmRollDeg = 8f
        pose.rightArmRollDeg = -8f
    }

    private fun applySupervisorPose(pose: HumanoidPose, t: Float) {
        pose.bodyLayPitchDeg = 0f
        pose.torsoPitchDeg = 2f
        pose.headYawDeg = sin(t * 0.55f) * 26f
        pose.leftArmPitchDeg = -22f
        pose.rightArmPitchDeg = -34f + sin(t * 1.1f) * 18f
        pose.leftArmRollDeg = 8f
        pose.rightArmRollDeg = -10f
    }

    private fun lerpAngleDeg(from: Float, to: Float, t: Float): Float {
        var delta = (to - from) % 360f
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        return from + delta * t.coerceIn(0f, 1f)
    }
}
