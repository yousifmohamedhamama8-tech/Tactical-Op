package com.example.world

import com.example.engine.AABB
import com.example.engine.HumanoidPose
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Phase 05 Automatic Nightly Military Base Routine Phases.
 * Triggered automatically when TimeOfDay enters nighttime (TimeOfDay.DUSK_OPS)
 * and transitions smoothly back to daytime duties when daylight returns.
 */
enum class NightRoutinePhase {
    DAYTIME,
    STAGE_A_ASSEMBLY,
    STAGE_B_WEAPON_HANDOVER,
    STAGE_C_TO_BARRACKS,
    STAGE_D_OVERNIGHT,
    WAKE_TO_DAYTIME
}

/**
 * Individual NPC sub-state during the nightly routine.
 */
enum class NpcNightState {
    DAYTIME_NORMAL,
    MOVING_TO_ASSEMBLY,
    IN_ASSEMBLY_LINE,
    MOVING_TO_ARMORY,
    HANDING_OVER_WEAPON,
    MOVING_TO_BARRACKS_DOOR,
    ENTERING_BARRACKS,
    WALKING_TO_BED,
    SITTING_ON_BED,
    SLEEPING_IN_BED,
    WAKING_UP,
    EXITING_BARRACKS,
    RETURNING_TO_DAY_POST
}

/**
 * Unique individual bed slot inside one of the 4 enterable Barracks buildings.
 * Guarantees 1-to-1 bed ownership (never two soldiers in the same bed).
 */
data class BarracksBedSlot(
    val bedId: String,
    val barracksId: String,
    val doorApproachX: Float,
    val doorApproachZ: Float,
    val doorInsideX: Float,
    val doorInsideZ: Float,
    val aisleX: Float,
    val aisleZ: Float,
    val bedSideX: Float,
    val bedSideZ: Float,
    val sleepCenterX: Float,
    val sleepCenterZ: Float,
    val mattressTopY: Float,
    val bedYawDeg: Float,
    val isUpperBunk: Boolean,
    var occupantNpcId: String? = null
)

/**
 * Coordinates the 4-stage Nightly Military Base Routine across all 66 base personnel:
 * - Stage A: Evening Assembly (training & non-guard patrols form organized unit lines with leaders)
 * - Stage B: Weapon Storage Handover (armed soldiers queue at Barracks Armory counter & store weapons cleanly)
 * - Stage C: Return to Barracks (soldiers walk through auto-opening barracks doors to unique individual beds)
 * - Stage D: Overnight Rest (most soldiers sleep/rest inside barracks; guards & control room stay on duty)
 * - Wake-Up: Smoothly reverses back to daytime duties when TimeOfDay returns to morning/daylight.
 */
class NightlyBaseRoutineCoordinator {

    @Volatile var phase: NightRoutinePhase = NightRoutinePhase.DAYTIME
        private set
    @Volatile var phaseElapsedSec: Float = 0f
        private set
    @Volatile var storedWeaponCount: Int = 0
        private set
    @Volatile var sleepingSoldierCount: Int = 0
        private set
    @Volatile var onDutyGuardCount: Int = 0
        private set
    @Volatile var assembledSoldierCount: Int = 0
        private set

    val bedSlots: List<BarracksBedSlot> = buildBarracksBedCatalog()
    private val armoryQueueSlots = listOf(
        Pair(-88.2f, -17.3f),
        Pair(-86.8f, -17.3f),
        Pair(-85.2f, -17.3f),
        Pair(-83.8f, -17.3f)
    )
    private val armorySlotOccupants = arrayOfNulls<String>(4)
    private val handoverQueueOrder = ArrayDeque<String>()

    /**
     * Returns true if the soldier remains on security/command watch overnight instead of going to sleep.
     */
    fun isNightDutyGuard(npc: NpcSoldier): Boolean {
        if (npc.role == NpcRole.BASE_PATROL && (npc.id.endsWith("_1") || npc.id.endsWith("_2"))) {
            return true
        }
        return when (npc.role) {
            NpcRole.GATE_GUARD,
            NpcRole.GATE_LEADER,
            NpcRole.WATCHTOWER_GUARD,
            NpcRole.RADAR_OPERATOR,
            NpcRole.RADAR_SUPERVISOR,
            NpcRole.MISSILE_OPERATOR,
            NpcRole.MISSILE_COMMANDER,
            NpcRole.MISSILE_DISPLAY_ANALYST,
            NpcRole.MECHANIC_WORKING -> true
            else -> false
        }
    }

    fun isRoutineParticipant(npc: NpcSoldier): Boolean = !isNightDutyGuard(npc)

    fun update(
        dt: Float,
        worldTime: Float,
        isNightTime: Boolean,
        soldiers: List<NpcSoldier>,
        doors: List<InteractiveDoor>,
        colliders: List<AABB>
    ) {
        phaseElapsedSec += dt

        // 1. Trigger transitions on Day <-> Night change
        if (isNightTime && (phase == NightRoutinePhase.DAYTIME || phase == NightRoutinePhase.WAKE_TO_DAYTIME)) {
            beginEveningAssembly(soldiers)
        } else if (!isNightTime && phase != NightRoutinePhase.DAYTIME && phase != NightRoutinePhase.WAKE_TO_DAYTIME) {
            beginMorningWakeUp(soldiers)
        }

        if (phase == NightRoutinePhase.DAYTIME) {
            onDutyGuardCount = soldiers.count { isNightDutyGuard(it) }
            sleepingSoldierCount = 0
            assembledSoldierCount = 0
            return
        }

        // 2. Drive per-NPC movement & state transitions for all non-guard participants
        var assembledCount = 0
        var handedOverPendingCount = 0
        var sleepingCount = 0
        var awakeReturningCount = 0

        for (i in soldiers.indices) {
            val npc = soldiers[i]
            if (isNightDutyGuard(npc)) continue

            when (npc.nightState) {
                NpcNightState.MOVING_TO_ASSEMBLY -> {
                    val arrived = moveNpcTowards(npc, npc.routineTargetX, npc.routineTargetZ, dt, worldTime, speed = 2.05f, soldiers = soldiers, colliders = colliders, avoidWalls = false)
                    if (arrived) {
                        npc.nightState = NpcNightState.IN_ASSEMBLY_LINE
                        npc.yawDeg = npc.routineTargetYaw
                        npc.speedMps = 0f
                    }
                }
                NpcNightState.IN_ASSEMBLY_LINE -> {
                    assembledCount++
                    npc.yawDeg = lerpAngleDeg(npc.yawDeg, npc.routineTargetYaw, 1f - exp(-7f * dt))
                    if (npc.isRoutineLeader) {
                        HumanoidPose.setSupervising(npc.pose, worldTime, npc.phaseOffset)
                    } else {
                        HumanoidPose.setIdle(npc.pose, worldTime, npc.phaseOffset, npc.hasActiveWeapon)
                    }
                }
                NpcNightState.MOVING_TO_ARMORY -> {
                    handedOverPendingCount++
                    val arrived = followRouteAndMove(npc, dt, worldTime, speed = 2.15f, soldiers = soldiers, colliders = colliders)
                    if (arrived) {
                        npc.nightState = NpcNightState.HANDING_OVER_WEAPON
                        npc.routineActionTimer = 0f
                        npc.yawDeg = 180f // Facing North (-Z) toward the armory counter & racks
                        npc.speedMps = 0f
                    }
                }
                NpcNightState.HANDING_OVER_WEAPON -> {
                    handedOverPendingCount++
                    npc.yawDeg = lerpAngleDeg(npc.yawDeg, 180f, 1f - exp(-9f * dt))
                    npc.routineActionTimer += dt
                    val dur = 1.6f
                    val frac = (npc.routineActionTimer / dur).coerceIn(0f, 1f)
                    HumanoidPose.setWeaponHandover(npc.pose, frac)

                    // Perform exact once-only weapon placement at mid-handover
                    if (frac >= 0.55f && npc.hasActiveWeapon && !npc.hasHandedOverWeapon) {
                        npc.hasActiveWeapon = false
                        npc.hasHandedOverWeapon = true
                        storedWeaponCount++
                    }
                    if (npc.routineActionTimer >= dur) {
                        releaseArmorySlot(npc.id)
                        assignNextFromArmoryQueue(soldiers)
                        // Transition this soldier cleanly to Stage C (Return to Barracks)
                        sendSoldierToBarracks(npc)
                    }
                }
                NpcNightState.MOVING_TO_BARRACKS_DOOR -> {
                    val bed = npc.assignedBed
                    if (bed == null) {
                        npc.nightState = NpcNightState.IN_ASSEMBLY_LINE
                    } else {
                        autoOpenBarracksDoorIfNear(npc, bed.barracksId, doors)
                        val arrived = followRouteAndMove(npc, dt, worldTime, speed = 2.0f, soldiers = soldiers, colliders = colliders)
                        if (arrived) {
                            autoOpenBarracksDoorIfNear(npc, bed.barracksId, doors, forceRadius = 6.0f)
                            npc.nightState = NpcNightState.ENTERING_BARRACKS
                            npc.routeQueue.clear()
                            npc.routeQueue.addLast(bed.doorInsideX to bed.doorInsideZ)
                            npc.routeQueue.addLast(bed.aisleX to bed.aisleZ)
                            npc.routeQueue.addLast(bed.bedSideX to bed.bedSideZ)
                        }
                    }
                }
                NpcNightState.ENTERING_BARRACKS -> {
                    val bed = npc.assignedBed
                    if (bed != null) {
                        autoOpenBarracksDoorIfNear(npc, bed.barracksId, doors, forceRadius = 6.0f)
                        // Smoothly step up onto the 0.57m interior barracks floor once past doorway
                        npc.y += (0.57f - npc.y) * (1f - exp(-10f * dt))
                        val arrived = followRouteAndMove(npc, dt, worldTime, speed = 1.75f, soldiers = soldiers, colliders = colliders, skipStaticAvoid = true)
                        if (arrived) {
                            npc.y = 0.57f
                            // Some soldiers sit briefly on the bed edge before lying down; others lie down directly
                            if (npc.sitBeforeSleepSec > 0.1f) {
                                npc.nightState = NpcNightState.SITTING_ON_BED
                                npc.routineActionTimer = 0f
                                npc.speedMps = 0f
                            } else {
                                enterSleepingPose(npc, bed)
                            }
                        }
                    }
                }
                NpcNightState.WALKING_TO_BED -> {
                    val bed = npc.assignedBed
                    if (bed != null) {
                        npc.nightState = NpcNightState.ENTERING_BARRACKS
                    }
                }
                NpcNightState.SITTING_ON_BED -> {
                    val bed = npc.assignedBed
                    if (bed != null) {
                        npc.routineActionTimer += dt
                        npc.x += (bed.bedSideX - npc.x) * (1f - exp(-7f * dt))
                        npc.z += (bed.bedSideZ - npc.z) * (1f - exp(-7f * dt))
                        npc.y = 0.57f
                        npc.yawDeg = lerpAngleDeg(npc.yawDeg, bed.bedYawDeg, 1f - exp(-8f * dt))
                        HumanoidPose.setSittingOnBed(npc.pose, worldTime, npc.phaseOffset)
                        if (npc.routineActionTimer >= npc.sitBeforeSleepSec) {
                            enterSleepingPose(npc, bed)
                        }
                    }
                }
                NpcNightState.SLEEPING_IN_BED -> {
                    sleepingCount++
                    val bed = npc.assignedBed
                    if (bed != null) {
                        npc.x += (bed.sleepCenterX - npc.x) * (1f - exp(-8f * dt))
                        npc.z += (bed.sleepCenterZ - npc.z) * (1f - exp(-8f * dt))
                        npc.y += (bed.mattressTopY - npc.y) * (1f - exp(-8f * dt))
                        // Face toward foot of bed (+local Z) so head rests accurately on the pillow (-local Z)
                        npc.yawDeg = lerpAngleDeg(npc.yawDeg, bed.bedYawDeg, 1f - exp(-8f * dt))
                        HumanoidPose.setSleepingOnBed(npc.pose, worldTime, npc.phaseOffset)
                    }
                }
                NpcNightState.WAKING_UP -> {
                    awakeReturningCount++
                    val bed = npc.assignedBed
                    npc.routineActionTimer += dt
                    if (bed != null) {
                        npc.x += (bed.bedSideX - npc.x) * (1f - exp(-6f * dt))
                        npc.z += (bed.bedSideZ - npc.z) * (1f - exp(-6f * dt))
                        npc.y += (0.57f - npc.y) * (1f - exp(-6f * dt))
                        HumanoidPose.setSittingOnBed(npc.pose, worldTime, npc.phaseOffset)
                        if (npc.routineActionTimer >= 1.1f) {
                            npc.nightState = NpcNightState.EXITING_BARRACKS
                            npc.routeQueue.clear()
                            npc.routeQueue.addLast(bed.aisleX to bed.aisleZ)
                            npc.routeQueue.addLast(bed.doorInsideX to bed.doorInsideZ)
                            npc.routeQueue.addLast(bed.doorApproachX to bed.doorApproachZ)
                            autoOpenBarracksDoorIfNear(npc, bed.barracksId, doors, forceRadius = 20f)
                        }
                    } else {
                        npc.nightState = NpcNightState.RETURNING_TO_DAY_POST
                    }
                }
                NpcNightState.EXITING_BARRACKS -> {
                    awakeReturningCount++
                    val bed = npc.assignedBed
                    if (bed != null) {
                        autoOpenBarracksDoorIfNear(npc, bed.barracksId, doors, forceRadius = 8f)
                    }
                    val arrived = followRouteAndMove(npc, dt, worldTime, speed = 1.9f, soldiers = soldiers, colliders = colliders, skipStaticAvoid = true)
                    if (arrived) {
                        npc.y = 0.05f
                        // Release bed and restore daytime weapon if originally armed
                        if (bed != null && bed.occupantNpcId == npc.id) {
                            bed.occupantNpcId = null
                        }
                        npc.assignedBed = null
                        if (npc.hasHandedOverWeapon && npc.carriesWeaponProp) {
                            npc.hasActiveWeapon = true
                            npc.hasHandedOverWeapon = false
                            storedWeaponCount = (storedWeaponCount - 1).coerceAtLeast(0)
                        }
                        npc.nightState = NpcNightState.RETURNING_TO_DAY_POST
                        npc.routeQueue.clear()
                        npc.routeQueue.addLast(-86f to 3f)
                        npc.routeQueue.addLast(npc.homeX to npc.homeZ)
                    }
                }
                NpcNightState.RETURNING_TO_DAY_POST -> {
                    awakeReturningCount++
                    npc.y += (0.05f - npc.y) * (1f - exp(-8f * dt))
                    val arrived = followRouteAndMove(npc, dt, worldTime, speed = 2.25f, soldiers = soldiers, colliders = colliders)
                    if (arrived) {
                        npc.nightState = NpcNightState.DAYTIME_NORMAL
                        npc.x = npc.homeX
                        npc.z = npc.homeZ
                        npc.y = 0.05f
                        npc.yawDeg = npc.homeYawDeg
                        npc.pose.bodyLayPitchDeg = 0f
                    }
                }
                NpcNightState.DAYTIME_NORMAL -> Unit
            }
        }

        // 3. Advance global Nightly Routine stages cleanly in strict sequential order
        assembledSoldierCount = assembledCount
        sleepingSoldierCount = sleepingCount
        onDutyGuardCount = soldiers.count { isNightDutyGuard(it) }

        when (phase) {
            NightRoutinePhase.STAGE_A_ASSEMBLY -> {
                val participants = soldiers.count { isRoutineParticipant(it) }
                // Transition to Stage B once units assemble (or after 10s max so stragglers never stall the sequence)
                if ((assembledCount >= (participants * 0.72f).toInt() && phaseElapsedSec >= 4.0f) || phaseElapsedSec >= 11.0f) {
                    beginWeaponHandoverStage(soldiers)
                }
            }
            NightRoutinePhase.STAGE_B_WEAPON_HANDOVER -> {
                assignNextFromArmoryQueue(soldiers)
                // Only advance to Stage C globally once all armed soldiers have completed weapon handover
                val anyArmedLeft = soldiers.any {
                    isRoutineParticipant(it) && it.carriesWeaponProp && !it.hasHandedOverWeapon
                }
                if (!anyArmedLeft && handoverQueueOrder.isEmpty()) {
                    beginBarracksReturnStage(soldiers)
                }
            }
            NightRoutinePhase.STAGE_C_TO_BARRACKS -> {
                val allInBeds = soldiers.none {
                    isRoutineParticipant(it) && it.assignedBed != null && it.nightState != NpcNightState.SLEEPING_IN_BED
                }
                if (allInBeds || phaseElapsedSec >= 34.0f) {
                    phase = NightRoutinePhase.STAGE_D_OVERNIGHT
                    phaseElapsedSec = 0f
                }
            }
            NightRoutinePhase.STAGE_D_OVERNIGHT -> {
                // Overnight steady state: sleeping soldiers rest in barracks, security guards hold watch
            }
            NightRoutinePhase.WAKE_TO_DAYTIME -> {
                if (awakeReturningCount == 0 || phaseElapsedSec >= 24.0f) {
                    finishMorningReset(soldiers)
                }
            }
            NightRoutinePhase.DAYTIME -> Unit
        }
    }

    /**
     * Stage A: Evening Assembly.
     * Training groups stop drills; non-guard patrols march to organized unit assembly rows
     * in the Barracks Courtyard with unit leaders stationed clearly in front of their lines.
     */
    private fun beginEveningAssembly(soldiers: List<NpcSoldier>) {
        phase = NightRoutinePhase.STAGE_A_ASSEMBLY
        phaseElapsedSec = 0f
        armorySlotOccupants.fill(null)
        handoverQueueOrder.clear()
        for (bed in bedSlots) bed.occupantNpcId = null

        var traineeIdx = 0
        var supportIdx = 0
        var leaderIdx = 0

        for (npc in soldiers) {
            if (isNightDutyGuard(npc)) continue
            npc.hasHandedOverWeapon = false
            npc.hasActiveWeapon = npc.carriesWeaponProp
            npc.assignedBed = null
            npc.routeQueue.clear()

            val isLeader = npc.role == NpcRole.TRAIN_GROUP_A_LEADER ||
                npc.role == NpcRole.TRAIN_GROUP_B_LEADER ||
                npc.role == NpcRole.TRAIN_GROUP_C_LEADER ||
                npc.role == NpcRole.OFFICER_SCHEDULE
            npc.isRoutineLeader = isLeader

            if (isLeader) {
                // Leaders stand cleanly in front of the unit assembly formation facing their squads
                val lx = -90.5f + leaderIdx * 2.6f
                val lz = -2.2f
                npc.routineTargetX = lx
                npc.routineTargetZ = lz
                npc.routineTargetYaw = 0f // Facing South (+Z) toward assembled unit rows
                leaderIdx++
            } else if (npc.role == NpcRole.TRAIN_GROUP_A ||
                npc.role == NpcRole.TRAIN_GROUP_B ||
                npc.role == NpcRole.TRAIN_GROUP_C_RANGE
            ) {
                // Organized training unit rows in the central barracks courtyard walkway
                val col = traineeIdx % 6
                val row = traineeIdx / 6
                npc.routineTargetX = -92.5f + col * 2.5f
                npc.routineTargetZ = 1.2f + row * 2.3f
                npc.routineTargetYaw = 180f // Facing North (-Z) toward leaders & armory
                traineeIdx++
            } else {
                // Off-duty patrols, runners & courtyard personnel assemble cleanly in south courtyard row
                val col = supportIdx % 5
                val row = supportIdx / 5
                npc.routineTargetX = -91.5f + col * 2.7f
                npc.routineTargetZ = 8.4f + row * 2.3f
                npc.routineTargetYaw = 180f
                supportIdx++
            }
            npc.nightState = NpcNightState.MOVING_TO_ASSEMBLY
        }
    }

    /**
     * Stage B: Weapon Storage Handover.
     * Armed soldiers queue in organized sequence to the Armory Counter (-86, -17.3)
     * while unarmed soldiers hold orderly assembly until handover completes.
     */
    private fun beginWeaponHandoverStage(soldiers: List<NpcSoldier>) {
        phase = NightRoutinePhase.STAGE_B_WEAPON_HANDOVER
        phaseElapsedSec = 0f
        armorySlotOccupants.fill(null)
        handoverQueueOrder.clear()

        // Station one supervising leader right beside the armory handover counter
        var supervisorAssigned = false
        for (npc in soldiers) {
            if (!isRoutineParticipant(npc)) continue
            if (npc.isRoutineLeader && !supervisorAssigned) {
                supervisorAssigned = true
                npc.routineTargetX = -81.8f
                npc.routineTargetZ = -16.8f
                npc.routineTargetYaw = -105f
                npc.nightState = NpcNightState.MOVING_TO_ASSEMBLY
            } else if (npc.carriesWeaponProp && !npc.hasHandedOverWeapon) {
                handoverQueueOrder.addLast(npc.id)
            }
        }
        assignNextFromArmoryQueue(soldiers)
    }

    private fun assignNextFromArmoryQueue(soldiers: List<NpcSoldier>) {
        for (slotIdx in armorySlotOccupants.indices) {
            if (armorySlotOccupants[slotIdx] != null) continue
            val nextId = handoverQueueOrder.removeFirstOrNull() ?: break
            val npc = soldiers.firstOrNull { it.id == nextId } ?: continue
            armorySlotOccupants[slotIdx] = npc.id
            val (sx, sz) = armoryQueueSlots[slotIdx]
            npc.routeQueue.clear()
            // Guide cleanly along central north-south paved corridor (-86) around pergola
            if (npc.z > -6f) {
                npc.routeQueue.addLast((if (sx < -86f) -91.2f else -80.8f) to -6.5f)
                npc.routeQueue.addLast((if (sx < -86f) -91.2f else -80.8f) to -14.8f)
            }
            npc.routeQueue.addLast(sx to sz)
            npc.nightState = NpcNightState.MOVING_TO_ARMORY
        }
    }

    private fun releaseArmorySlot(npcId: String) {
        for (i in armorySlotOccupants.indices) {
            if (armorySlotOccupants[i] == npcId) {
                armorySlotOccupants[i] = null
            }
        }
    }

    /**
     * Stage C: Return to Barracks.
     * Unarmed soldiers & leaders now walk to their uniquely assigned barracks beds;
     * armed soldiers already started heading to barracks right after completing handover.
     */
    private fun beginBarracksReturnStage(soldiers: List<NpcSoldier>) {
        phase = NightRoutinePhase.STAGE_C_TO_BARRACKS
        phaseElapsedSec = 0f
        for (npc in soldiers) {
            if (!isRoutineParticipant(npc)) continue
            if (npc.assignedBed == null) {
                sendSoldierToBarracks(npc)
            }
        }
    }

    private fun sendSoldierToBarracks(npc: NpcSoldier) {
        val bed = claimUniqueBed(npc.id) ?: return
        npc.assignedBed = bed
        // Roughly half of lower-bunk soldiers sit briefly on bed edge before lying down
        npc.sitBeforeSleepSec = if (!bed.isUpperBunk && (npc.id.hashCode() and 1) == 0) 3.2f else 0f
        npc.routeQueue.clear()
        // Smooth corridor approach to the barracks entrance without cutting through building walls
        val doorCorridorZ = if (bed.doorApproachZ < 0f) -6.2f else 13.0f
        npc.routeQueue.addLast(npc.x.coerceIn(-91f, -80f) to doorCorridorZ)
        npc.routeQueue.addLast(bed.doorApproachX to doorCorridorZ)
        npc.routeQueue.addLast(bed.doorApproachX to bed.doorApproachZ)
        npc.nightState = NpcNightState.MOVING_TO_BARRACKS_DOOR
    }

    private fun claimUniqueBed(npcId: String): BarracksBedSlot? {
        // Ensure zero duplicate claims: if already assigned, return existing bed
        bedSlots.firstOrNull { it.occupantNpcId == npcId }?.let { return it }
        // Prioritize lower bunks first (more natural & easier to inspect visually), then upper bunks
        val freeBed = bedSlots.firstOrNull { !it.isUpperBunk && it.occupantNpcId == null }
            ?: bedSlots.firstOrNull { it.occupantNpcId == null }
            ?: return null
        freeBed.occupantNpcId = npcId
        return freeBed
    }

    private fun enterSleepingPose(npc: NpcSoldier, bed: BarracksBedSlot) {
        npc.nightState = NpcNightState.SLEEPING_IN_BED
        npc.speedMps = 0f
        npc.x = bed.sleepCenterX
        npc.z = bed.sleepCenterZ
        npc.y = bed.mattressTopY
        npc.yawDeg = bed.bedYawDeg
    }

    private fun beginMorningWakeUp(soldiers: List<NpcSoldier>) {
        phase = NightRoutinePhase.WAKE_TO_DAYTIME
        phaseElapsedSec = 0f
        armorySlotOccupants.fill(null)
        handoverQueueOrder.clear()

        for (npc in soldiers) {
            if (!isRoutineParticipant(npc)) continue
            when (npc.nightState) {
                NpcNightState.SLEEPING_IN_BED, NpcNightState.SITTING_ON_BED -> {
                    npc.nightState = NpcNightState.WAKING_UP
                    npc.routineActionTimer = 0f
                }
                NpcNightState.ENTERING_BARRACKS, NpcNightState.WALKING_TO_BED -> {
                    val bed = npc.assignedBed
                    npc.nightState = NpcNightState.EXITING_BARRACKS
                    npc.routeQueue.clear()
                    if (bed != null) {
                        npc.routeQueue.addLast(bed.doorInsideX to bed.doorInsideZ)
                        npc.routeQueue.addLast(bed.doorApproachX to bed.doorApproachZ)
                    }
                }
                else -> {
                    if (npc.hasHandedOverWeapon && npc.carriesWeaponProp) {
                        npc.hasActiveWeapon = true
                        npc.hasHandedOverWeapon = false
                        storedWeaponCount = (storedWeaponCount - 1).coerceAtLeast(0)
                    }
                    npc.assignedBed?.let { if (it.occupantNpcId == npc.id) it.occupantNpcId = null }
                    npc.assignedBed = null
                    npc.routeQueue.clear()
                    npc.routeQueue.addLast(npc.homeX to npc.homeZ)
                    npc.nightState = NpcNightState.RETURNING_TO_DAY_POST
                }
            }
        }
    }

    private fun finishMorningReset(soldiers: List<NpcSoldier>) {
        phase = NightRoutinePhase.DAYTIME
        phaseElapsedSec = 0f
        storedWeaponCount = 0
        for (bed in bedSlots) bed.occupantNpcId = null
        for (npc in soldiers) {
            if (!isRoutineParticipant(npc)) continue
            npc.nightState = NpcNightState.DAYTIME_NORMAL
            npc.assignedBed = null
            npc.hasHandedOverWeapon = false
            npc.hasActiveWeapon = npc.carriesWeaponProp
            npc.pose.bodyLayPitchDeg = 0f
            npc.y = 0.05f
            npc.routeQueue.clear()
        }
    }

    private fun autoOpenBarracksDoorIfNear(
        npc: NpcSoldier,
        barracksId: String,
        doors: List<InteractiveDoor>,
        forceRadius: Float = 4.2f
    ) {
        for (door in doors) {
            if (door.id != barracksId) continue
            val d = door.distanceTo(npc.x, npc.z)
            if (d < forceRadius && !door.isOpen) {
                door.isOpen = true
            }
        }
    }

    private fun followRouteAndMove(
        npc: NpcSoldier,
        dt: Float,
        worldTime: Float,
        speed: Float,
        soldiers: List<NpcSoldier>,
        colliders: List<AABB>,
        skipStaticAvoid: Boolean = false
    ): Boolean {
        val next = npc.routeQueue.firstOrNull() ?: return true
        val arrived = moveNpcTowards(
            npc = npc,
            tx = next.first,
            tz = next.second,
            dt = dt,
            worldTime = worldTime,
            speed = speed,
            soldiers = soldiers,
            colliders = colliders,
            avoidWalls = !skipStaticAvoid
        )
        if (arrived) {
            npc.routeQueue.removeFirstOrNull()
        }
        return npc.routeQueue.isEmpty()
    }

    private fun moveNpcTowards(
        npc: NpcSoldier,
        tx: Float,
        tz: Float,
        dt: Float,
        worldTime: Float,
        speed: Float,
        soldiers: List<NpcSoldier>,
        colliders: List<AABB>,
        avoidWalls: Boolean
    ): Boolean {
        val dx = tx - npc.x
        val dz = tz - npc.z
        val dist = hypot(dx, dz)
        if (dist < 0.32f) {
            npc.speedMps = 0f
            return true
        }

        var dirX = dx / dist
        var dirZ = dz / dist

        // Soft NPC-to-NPC separation so soldiers never overlap or walk through one another
        var sepX = 0f
        var sepZ = 0f
        for (other in soldiers) {
            if (other === npc) continue
            if (other.nightState == NpcNightState.SLEEPING_IN_BED) continue
            val ox = npc.x - other.x
            val oz = npc.z - other.z
            val dSq = ox * ox + oz * oz
            if (dSq in 0.0001f..0.72f) {
                val d = kotlin.math.sqrt(dSq)
                val push = (0.85f - d) * 0.75f
                sepX += (ox / d) * push
                sepZ += (oz / d) * push
            }
        }
        dirX += sepX * 0.45f
        dirZ += sepZ * 0.45f
        val dLen = hypot(dirX, dirZ).coerceAtLeast(0.001f)
        dirX /= dLen
        dirZ /= dLen

        val step = (speed * dt).coerceAtMost(dist)
        var nextX = npc.x + dirX * step
        var nextZ = npc.z + dirZ * step

        if (avoidWalls) {
            val scratch = FloatArray(2)
            for (box in colliders) {
                if (box.maxY < 0.4f) continue
                if (box.pushOutCircleXZ(nextX, nextZ, 0.34f, scratch)) {
                    nextX = scratch[0]
                    nextZ = scratch[1]
                }
            }
        }

        npc.x = nextX
        npc.z = nextZ
        npc.speedMps = speed

        val desiredYaw = (atan2(dirX.toDouble(), dirZ.toDouble()) * (180.0 / PI)).toFloat()
        npc.yawDeg = lerpAngleDeg(npc.yawDeg, desiredYaw, 1f - exp(-9f * dt))
        npc.walkPhase += dt * (speed * 3.8f)
        HumanoidPose.setLocomotion(
            out = npc.pose,
            phase = npc.walkPhase,
            speedNorm = (speed / 2.2f).coerceIn(0.45f, 1f),
            isSprinting = false,
            isCrouching = false,
            holdingWeapon = npc.hasActiveWeapon
        )
        return false
    }

    private fun lerpAngleDeg(from: Float, to: Float, alpha: Float): Float {
        var diff = ((to - from + 540f) % 360f) - 180f
        if (diff < -180f) diff += 360f
        return from + diff * alpha
    }

    companion object {
        /**
         * Armory Counter World Coordinates (North Barracks Compound Walkway).
         */
        const val ARMORY_CENTER_X = -86f
        const val ARMORY_CENTER_Z = -19.5f

        /**
         * Generates the exact 32 unique bed coordinates matching BuildingInteriorsBuilder.buildBarracksInterior
         * across all 4 enterable Barracks buildings (BARRACKS 01..04).
         */
        fun buildBarracksBedCatalog(): List<BarracksBedSlot> {
            val list = ArrayList<BarracksBedSlot>(32)
            val barracksDefs = listOf(
                Triple("barracks_1", -105f to -15f, 0f),
                Triple("barracks_2", -67f to -15f, 0f),
                Triple("barracks_3", -105f to 22f, 180f),
                Triple("barracks_4", -67f to 22f, 180f)
            )
            val bunkLocalXs = floatArrayOf(-8.2f, -4.4f, 4.4f, 8.2f)
            val innerD = 11.5f - 0.8f // 10.7f
            val floorY = 0.57f
            val lowerMattressY = floorY + 0.66f // Matches addMilitaryBunkBed exact top of fitted sheet
            val upperMattressY = floorY + 1.80f

            for ((barracksId, center, yawDeg) in barracksDefs) {
                val (cx, cz) = center
                val rad = yawDeg * (PI / 180.0)
                val cosA = cos(rad).toFloat()
                val sinA = sin(rad).toFloat()
                fun toWorld(lx: Float, lz: Float): Pair<Float, Float> =
                    (cx + lx * cosA + lz * sinA) to (cz - lx * sinA + lz * cosA)

                val (doorOutX, doorOutZ) = toWorld(0f, 7.2f)
                val (doorInX, doorInZ) = toWorld(0f, 3.5f)

                for ((bunkIdx, bx) in bunkLocalXs.withIndex()) {
                    val bedLocalZ = -innerD * 0.30f // -3.21f
                    val (aisleX, aisleZ) = toWorld(bx, 0.55f)
                    val (sideX, sideZ) = toWorld(bx, -1.55f)
                    val (sleepX, sleepZ) = toWorld(bx, bedLocalZ)

                    // Lower bunk
                    list.add(
                        BarracksBedSlot(
                            bedId = "${barracksId}_bunk_${bunkIdx}_lower",
                            barracksId = barracksId,
                            doorApproachX = doorOutX,
                            doorApproachZ = doorOutZ,
                            doorInsideX = doorInX,
                            doorInsideZ = doorInZ,
                            aisleX = aisleX,
                            aisleZ = aisleZ,
                            bedSideX = sideX,
                            bedSideZ = sideZ,
                            sleepCenterX = sleepX,
                            sleepCenterZ = sleepZ,
                            mattressTopY = lowerMattressY,
                            bedYawDeg = yawDeg,
                            isUpperBunk = false
                        )
                    )
                    // Upper bunk
                    list.add(
                        BarracksBedSlot(
                            bedId = "${barracksId}_bunk_${bunkIdx}_upper",
                            barracksId = barracksId,
                            doorApproachX = doorOutX,
                            doorApproachZ = doorOutZ,
                            doorInsideX = doorInX,
                            doorInsideZ = doorInZ,
                            aisleX = aisleX,
                            aisleZ = aisleZ,
                            bedSideX = sideX,
                            bedSideZ = sideZ,
                            sleepCenterX = sleepX,
                            sleepCenterZ = sleepZ,
                            mattressTopY = upperMattressY,
                            bedYawDeg = yawDeg,
                            isUpperBunk = true
                        )
                    )
                }
            }
            return list
        }
    }
}
