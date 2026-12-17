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
    MIDDAY_TRAINING("Daily Training Drills", "التدريبات اليومية"),
    AFTERNOON_MEALS_AND_REST("Meals & Rest", "الغداء والراحة"),
    EVENING_DUTIES("Evening Duties & Security Prep", "المهام المسائية وتجهيز الحراسة"),
    NIGHT_BARRACKS("Night Barracks & Guard Shift", "المبيت الليلي ونوبات الحراسة")
}

enum class TrainingGroupType(
    val labelEn: String,
    val labelAr: String,
    val stationX: Float,
    val stationZ: Float
) {
    PUSHUPS("Push-ups & Calisthenics", "تمارين الضغط واللياقة", -60f, 89f),
    RUNNING("Running Track Laps", "الجري حول المضمار", -86f, 88f),
    WEIGHTLIFTING("Weightlifting & Strength", "رفع الأثقال والقوة", WorldExpansionTownsBuilder.WEIGHTLIFTING_PAD_X, WorldExpansionTownsBuilder.WEIGHTLIFTING_PAD_Z),
    FICTIONAL_TARGET_RANGE("Fictional Target Range", "رماية الأهداف التدريبية", -109.5f, 82.5f),
    SWIMMING_POOL("Swimming Pool Training", "تدريبات المسبح العسكري", WorldExpansionTownsBuilder.SWIMMING_POOL.centerX, WorldExpansionTownsBuilder.SWIMMING_POOL.centerZ)
}

data class TrainingGroupStatus(
    val group: TrainingGroupType,
    val activeCount: Int,
    val leaderName: String
)

/**
 * Update 12 Part 2 — Complete 5-Phase Daily Soldier Life Coordinator.
 * Synchronizes smoothly with the continuous 24-hour WorldTimeController without duplicating or breaking
 * MorningFormationCoordinator (06:45-08:15), DailyLunchRoutine (13:00-14:15), or NightlyBaseRoutine (21:00-06:00).
 *
 * During MIDDAY_TRAINING (09:00-13:00), coordinates 5 distinct training groups across their dedicated
 * base facilities with group leaders, pedestrian routing, distinct athletic animations, and staggered phases.
 */
class DailySoldierLifeCoordinator {

    @Volatile var currentPhase: DailyRoutinePhase = DailyRoutinePhase.MORNING_PARADE; private set
    @Volatile var activeTrainingGroupCounts: Map<TrainingGroupType, Int> = emptyMap(); private set
    @Volatile var totalSoldiersInTraining: Int = 0; private set

    private val groupAssignments = HashMap<String, TrainingGroupType>()
    private val groupSlotIndices = HashMap<String, Int>()
    private val groupLeaders = HashMap<TrainingGroupType, String>()
    private var elapsedSec: Float = 0f

    fun phaseForHour(worldTimeHours: Float): DailyRoutinePhase {
        val h = ((worldTimeHours % 24f) + 24f) % 24f
        return when {
            h >= 6.0f && h < 9.0f -> DailyRoutinePhase.MORNING_PARADE
            h >= 9.0f && h < 13.0f -> DailyRoutinePhase.MIDDAY_TRAINING
            h >= 13.0f && h < 16.0f -> DailyRoutinePhase.AFTERNOON_MEALS_AND_REST
            h >= 16.0f && h < 21.0f -> DailyRoutinePhase.EVENING_DUTIES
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
        staticColliders: List<AABB>
    ) {
        val stepDt = dt.coerceIn(0f, 0.25f)
        elapsedSec += stepDt
        val newPhase = phaseForHour(worldTimeHours)
        currentPhase = newPhase

        // Assign trainable soldiers cleanly across all 5 groups once
        if (groupAssignments.isEmpty() && soldiers.isNotEmpty()) {
            assignTrainingGroups(soldiers)
        }

        val counts = HashMap<TrainingGroupType, Int>()
        for (g in TrainingGroupType.entries) counts[g] = 0

        if (newPhase != DailyRoutinePhase.MIDDAY_TRAINING) {
            // Reset pool swimming Y back to ground level cleanly when training ends
            for (s in soldiers) {
                if (s.y < 0f) s.y = 0f
            }
            activeTrainingGroupCounts = counts
            totalSoldiersInTraining = 0
            return
        }

        var inTraining = 0
        for (s in soldiers) {
            val group = groupAssignments[s.id] ?: continue
            // Never interrupt active formations, lunch, night sleep, or vehicle transport
            if (s.formationState != NpcFormationState.NORMAL_DUTY) continue
            if (s.lunchState != NpcLunchState.NORMAL_DUTY) continue
            if (s.nightState != NpcNightState.DAYTIME_NORMAL) continue
            if (s.transportState != PassengerTransportState.NONE) continue

            val slotIdx = groupSlotIndices[s.id] ?: 0
            val isLeader = groupLeaders[group] == s.displayName
            counts[group] = (counts[group] ?: 0) + 1
            inTraining++

            val (targetX, targetZ, targetYaw) = computeTrainingTarget(group, slotIdx, isLeader, elapsedSec + s.phaseOffset)
            val dx = targetX - s.x
            val dz = targetZ - s.z
            val dist = hypot(dx, dz)

            if (group == TrainingGroupType.RUNNING && !isLeader) {
                // Continuous oval track running with smooth forward velocity
                val step = (3.4f * stepDt).coerceAtMost(dist)
                if (dist > 0.1f) {
                    s.x += (dx / dist) * step
                    s.z += (dz / dist) * step
                    s.yawDeg = (atan2(dx.toDouble(), dz.toDouble()) * 180.0 / PI).toFloat()
                    s.walkPhase += step * 3.0f
                    s.isCurrentlyMoving = true
                    s.speedMps = 3.4f
                }
                s.y = 0f
                s.state = NpcState.TRAINING_PT
                applyRunningPose(s.pose, s.walkPhase)
            } else if (dist > 0.45f) {
                // Walk cleanly toward assigned station using pedestrian speed
                val moveSpeed = 2.35f
                val step = (moveSpeed * stepDt).coerceAtMost(dist)
                s.x += (dx / dist) * step
                s.z += (dz / dist) * step
                s.yawDeg = lerpAngleDeg(s.yawDeg, (atan2(dx.toDouble(), dz.toDouble()) * 180.0 / PI).toFloat(), 1f - exp(-8f * stepDt))
                s.y = 0f
                s.walkPhase += step * 2.5f
                s.isCurrentlyMoving = true
                s.speedMps = moveSpeed
                s.state = NpcState.WALKING
            } else {
                s.x = targetX
                s.z = targetZ
                s.yawDeg = lerpAngleDeg(s.yawDeg, targetYaw, 1f - exp(-7f * stepDt))
                s.isCurrentlyMoving = (group == TrainingGroupType.SWIMMING_POOL && !isLeader)
                s.speedMps = if (s.isCurrentlyMoving) 1.15f else 0f
                val t = elapsedSec * 2.4f + s.phaseOffset * 1.37f
                if (isLeader) {
                    s.y = 0f
                    s.state = NpcState.SUPERVISING
                    applySupervisorPose(s.pose, t)
                } else {
                    when (group) {
                        TrainingGroupType.PUSHUPS -> {
                            s.y = 0f
                            s.state = NpcState.TRAINING_PT
                            applyPushupPose(s.pose, t)
                        }
                        TrainingGroupType.WEIGHTLIFTING -> {
                            s.y = 0f
                            s.state = NpcState.TRAINING_PT
                            applyWeightliftingPose(s.pose, t)
                        }
                        TrainingGroupType.FICTIONAL_TARGET_RANGE -> {
                            s.y = 0f
                            s.state = NpcState.TRAINING_RANGE
                            applyTargetRangePose(s.pose, t)
                        }
                        TrainingGroupType.SWIMMING_POOL -> {
                            // Water immersion height & freestyle arm/leg swimming stroke
                            s.y = -0.78f
                            s.state = NpcState.TRAINING_PT
                            applySwimmingPose(s.pose, t)
                        }
                        TrainingGroupType.RUNNING -> {
                            s.y = 0f
                            s.state = NpcState.TRAINING_PT
                        }
                    }
                }
            }
        }

        activeTrainingGroupCounts = counts
        totalSoldiersInTraining = inTraining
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

    private fun computeTrainingTarget(
        group: TrainingGroupType,
        slotIdx: Int,
        isLeader: Boolean,
        phaseT: Float
    ): Triple<Float, Float, Float> {
        return when (group) {
            TrainingGroupType.PUSHUPS -> {
                if (isLeader) Triple(-56.5f, 88.5f, -90f)
                else {
                    val row = slotIdx / 3
                    val col = slotIdx % 3
                    Triple(-63.2f + col * 2.2f, 86.2f + row * 2.3f, 90f)
                }
            }
            TrainingGroupType.RUNNING -> {
                if (isLeader) Triple(-86f, 80.5f, 0f)
                else {
                    // Parametric oval running track around (-86, 88), rx=21.5, rz=11.8
                    val theta = phaseT * 0.24f + slotIdx * 0.85f
                    val ox = -86f + cos(theta) * 21.5f
                    val oz = 88f + sin(theta) * 11.8f
                    val yaw = (atan2((-sin(theta) * 21.5f).toDouble(), (cos(theta) * 11.8f).toDouble()) * 180.0 / PI).toFloat()
                    Triple(ox, oz, yaw)
                }
            }
            TrainingGroupType.WEIGHTLIFTING -> {
                val gx = WorldExpansionTownsBuilder.WEIGHTLIFTING_PAD_X
                val gz = WorldExpansionTownsBuilder.WEIGHTLIFTING_PAD_Z
                if (isLeader) Triple(gx + 5.8f, gz + 0.5f, -90f)
                else {
                    val station = slotIdx % 3
                    val row = slotIdx / 3
                    Triple(gx - 4.2f + station * 4.2f, gz + 0.6f + row * 1.8f, 180f)
                }
            }
            TrainingGroupType.FICTIONAL_TARGET_RANGE -> {
                if (isLeader) Triple(-107.2f, 82.5f, -90f)
                else {
                    val laneZ = 76.5f + (slotIdx % 4) * 4.0f
                    Triple(-109.5f, laneZ, -90f)
                }
            }
            TrainingGroupType.SWIMMING_POOL -> {
                val p = WorldExpansionTownsBuilder.SWIMMING_POOL
                if (isLeader) Triple(p.deckMaxX - 1.5f, p.centerZ, -90f)
                else {
                    val lane = slotIdx % 4
                    val laneX = p.waterMinX + 1.3f + lane * 2.6f
                    val swimWave = sin(phaseT * 0.42f + slotIdx * 1.15f)
                    val swimZ = p.centerZ + swimWave * 6.4f
                    val swimDir = if (cos(phaseT * 0.42f + slotIdx * 1.15f) >= 0f) 0f else 180f
                    Triple(laneX, swimZ, swimDir)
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
