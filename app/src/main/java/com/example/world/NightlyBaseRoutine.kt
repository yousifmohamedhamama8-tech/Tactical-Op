package com.example.world

import com.example.engine.AABB
import com.example.engine.HumanoidPose
import com.example.engine.SoldierAppearance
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
     * Returns true if the NPC remains on 24/7 watch, fixed entrance guard, night patrol,
     * or indoor 24/7 facility duty (control room, kitchen, hospital, factory, air traffic tower)
     * instead of marching to barracks beds overnight.
     * Update 15: Outdoor Motor Pool mechanics (MECHANIC_WORKING) now return to their Maintenance Barracks at night!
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
            NpcRole.KITCHEN_HEAD_CHEF,
            NpcRole.KITCHEN_ASSISTANT_CHEF,
            NpcRole.KITCHEN_PREP_STAFF,
            NpcRole.KITCHEN_SERVING_STAFF,
            NpcRole.KITCHEN_CLEANING_STAFF,
            NpcRole.HOSPITAL_DOCTOR,
            NpcRole.HOSPITAL_NURSE,
            NpcRole.HOSPITAL_RECEPTIONIST,
            NpcRole.HOSPITAL_PATIENT_BED,
            NpcRole.HOSPITAL_PATIENT_WAITING,
            NpcRole.GATE_INSPECTOR,
            NpcRole.GATE_SUPERVISOR,
            NpcRole.NIGHT_SECURITY_PATROL,
            NpcRole.FACTORY_WORKER,
            NpcRole.FACTORY_SUPERVISOR,
            NpcRole.AIRFIELD_TOWER_CONTROLLER -> true
            else -> false
        }
    }

    /**
     * Update 15: Strictly identifies personnel authorized to remain OUTDOORS during nighttime hours:
     * fixed watchtower guards, fixed entrance guards, required gate staff, and assigned night patrols.
     */
    fun isAuthorizedOutdoorNightDuty(npc: NpcSoldier): Boolean {
        if (npc.isFixedEntranceGuard) return true
        if (npc.role == NpcRole.BASE_PATROL && (npc.id.endsWith("_1") || npc.id.endsWith("_2"))) return true
        return when (npc.role) {
            NpcRole.WATCHTOWER_GUARD,
            NpcRole.GATE_GUARD,
            NpcRole.GATE_LEADER,
            NpcRole.GATE_INSPECTOR,
            NpcRole.GATE_SUPERVISOR,
            NpcRole.NIGHT_SECURITY_PATROL -> true
            else -> false
        }
    }

    /**
     * Returns true for 24/7 indoor facility staff working strictly inside enclosed buildings at night.
     */
    fun isIndoorNightFacilityStaff(npc: NpcSoldier): Boolean = when (npc.role) {
        NpcRole.RADAR_OPERATOR,
        NpcRole.RADAR_SUPERVISOR,
        NpcRole.MISSILE_OPERATOR,
        NpcRole.MISSILE_COMMANDER,
        NpcRole.MISSILE_DISPLAY_ANALYST,
        NpcRole.KITCHEN_HEAD_CHEF,
        NpcRole.KITCHEN_ASSISTANT_CHEF,
        NpcRole.KITCHEN_PREP_STAFF,
        NpcRole.KITCHEN_SERVING_STAFF,
        NpcRole.KITCHEN_CLEANING_STAFF,
        NpcRole.HOSPITAL_DOCTOR,
        NpcRole.HOSPITAL_NURSE,
        NpcRole.HOSPITAL_RECEPTIONIST,
        NpcRole.HOSPITAL_PATIENT_BED,
        NpcRole.HOSPITAL_PATIENT_WAITING,
        NpcRole.FACTORY_WORKER,
        NpcRole.FACTORY_SUPERVISOR,
        NpcRole.AIRFIELD_TOWER_CONTROLLER -> true
        else -> false
    }

    /**
     * Update 15 Night Security & Barracks Sleep Integrity Validator:
     * 1. Zero NPCs ever wear PLAYER_COMMANDER uniform.
     * 2. Every non-duty soldier who has settled overnight is inside their assigned barracks bed (unique 1-to-1 bed ownership, y >= 0.50f).
     * 3. Every NPC remaining outdoors overnight is strictly an authorized night security guard, gate staff, or night patrol.
     * 4. Every fixed entrance guard remains stationary at their assigned entrance post.
     */
    fun validateNightSecurityAndBarracksSleep(soldiers: List<NpcSoldier>): Boolean {
        if (soldiers.any { it.appearance == SoldierAppearance.PLAYER_COMMANDER }) return false
        val claimedBeds = HashSet<String>()
        for (npc in soldiers) {
            if (npc.isFixedEntranceGuard) {
                if (hypot(npc.x - npc.homeX, npc.z - npc.homeZ) > 0.35f) return false
            }
            if (isRoutineParticipant(npc)) {
                if (phase == NightRoutinePhase.STAGE_D_OVERNIGHT) {
                    val bed = npc.assignedBed ?: return false
                    if (!claimedBeds.add(bed.bedId)) return false
                    if (npc.nightState == NpcNightState.SLEEPING_IN_BED && npc.y < 0.50f) return false
                }
            } else {
                // Must be either strictly indoor facility staff OR authorized outdoor night duty
                if (!isAuthorizedOutdoorNightDuty(npc) && !isIndoorNightFacilityStaff(npc)) return false
            }
        }
        return true
    }

    fun isRoutineParticipant(npc: NpcSoldier): Boolean = !isNightDutyGuard(npc)

    fun update(
        dt: Float,
        worldTime: Float,
        isNightTime: Boolean,
        soldiers: List<NpcSoldier>,
        doors: List<InteractiveDoor>,
        colliders: List<AABB>,
        vehicles: List<DrivableVehicle> = emptyList()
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

        // 2. Drive per-NPC movement & state transitions for all non-guard participants (100% wall-safe!)
        var assembledCount = 0
        var sleepingCount = 0
        var awakeReturningCount = 0

        for (i in soldiers.indices) {
            val npc = soldiers[i]
            if (isNightDutyGuard(npc)) continue

            when (npc.nightState) {
                NpcNightState.MOVING_TO_ASSEMBLY -> {
                    val arrived = if (npc.routeQueue.isNotEmpty()) {
                        BaseNavigationGraph.followRouteWithFullCollision(
                            npc = npc, dt = dt, speed = 2.15f,
                            soldiers = soldiers, colliders = colliders, doors = doors, vehicles = vehicles
                        )
                    } else {
                        BaseNavigationGraph.moveNpcWithFullCollision(
                            npc = npc, tx = npc.routineTargetX, tz = npc.routineTargetZ, dt = dt, speed = 2.05f,
                            soldiers = soldiers, colliders = colliders, doors = doors, vehicles = vehicles
                        )
                    }
                    if (arrived) {
                        npc.nightState = NpcNightState.IN_ASSEMBLY_LINE
                        npc.yawDeg = npc.routineTargetYaw
                        npc.speedMps = 0f
                    }
                }
                NpcNightState.IN_ASSEMBLY_LINE -> {
                    assembledCount++
                    npc.yawDeg = BaseNavigationGraph.lerpAngleDeg(npc.yawDeg, npc.routineTargetYaw, 1f - exp(-7f * dt))
                    if (npc.isRoutineLeader) {
                        HumanoidPose.setSupervising(npc.pose, worldTime, npc.phaseOffset)
                    } else {
                        HumanoidPose.setIdle(npc.pose, worldTime, npc.phaseOffset, npc.hasActiveWeapon)
                    }
                }
                NpcNightState.MOVING_TO_ARMORY -> {
                    val arrived = BaseNavigationGraph.followRouteWithFullCollision(
                        npc = npc, dt = dt, speed = 2.15f,
                        soldiers = soldiers, colliders = colliders, doors = doors, vehicles = vehicles
                    )
                    if (arrived) {
                        npc.nightState = NpcNightState.HANDING_OVER_WEAPON
                        npc.routineActionTimer = 0f
                        npc.yawDeg = 180f // Facing North (-Z) toward the armory counter & racks
                        npc.speedMps = 0f
                    }
                }
                NpcNightState.HANDING_OVER_WEAPON -> {
                    npc.yawDeg = BaseNavigationGraph.lerpAngleDeg(npc.yawDeg, 180f, 1f - exp(-9f * dt))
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
                        // Transition this soldier cleanly to Stage C (Return to Barracks via safe road corridor)
                        sendSoldierToBarracks(npc)
                    }
                }
                NpcNightState.MOVING_TO_BARRACKS_DOOR -> {
                    val bed = npc.assignedBed
                    if (bed == null) {
                        npc.nightState = NpcNightState.IN_ASSEMBLY_LINE
                    } else {
                        BaseNavigationGraph.ensureDoorOpenForPassage(npc, bed.barracksId, doors, triggerRadius = 5.8f)
                        val nearDoor = hypot(npc.x - bed.doorApproachX, npc.z - bed.doorApproachZ) < 4.5f
                        val arrived = BaseNavigationGraph.followRouteWithFullCollision(
                            npc = npc, dt = dt, speed = 2.0f,
                            soldiers = soldiers, colliders = colliders, doors = doors, vehicles = vehicles,
                            arrivalRadius = 0.44f,
                            doorwayFunnelMode = nearDoor
                        )
                        if (arrived) {
                            // Strictly wait centered outside doorway until door swings open (>= 0.55f) before entering!
                            val doorOpen = BaseNavigationGraph.ensureDoorOpenForPassage(npc, bed.barracksId, doors, triggerRadius = 6.5f)
                            if (doorOpen) {
                                npc.nightState = NpcNightState.ENTERING_BARRACKS
                                npc.routeQueue.clear()
                                // Strictly centerline entry: threshold -> interior foyer -> bunk aisle -> bedside
                                val threshZ = (bed.doorApproachZ + bed.doorInsideZ) * 0.5f
                                npc.routeQueue.addLast(bed.doorApproachX to threshZ)
                                npc.routeQueue.addLast(bed.doorInsideX to bed.doorInsideZ)
                                npc.routeQueue.addLast(bed.aisleX to bed.aisleZ)
                                npc.routeQueue.addLast(bed.bedSideX to bed.bedSideZ)
                            } else {
                                npc.speedMps = 0f
                                HumanoidPose.setIdle(npc.pose, worldTime, npc.phaseOffset, npc.hasActiveWeapon)
                            }
                        }
                    }
                }
                NpcNightState.ENTERING_BARRACKS -> {
                    val bed = npc.assignedBed
                    if (bed != null) {
                        BaseNavigationGraph.ensureDoorOpenForPassage(npc, bed.barracksId, doors, triggerRadius = 7.5f)
                        // Smoothly step up onto the 0.57m interior barracks floor once passing entrance threshold
                        npc.y += (0.57f - npc.y) * (1f - exp(-10f * dt))
                        // FULL wall & bunk-frame collision enforced indoors with doorway funnel alignment!
                        val arrived = BaseNavigationGraph.followRouteWithFullCollision(
                            npc = npc, dt = dt, speed = 1.75f,
                            soldiers = soldiers, colliders = colliders, doors = doors, vehicles = vehicles,
                            arrivalRadius = 0.42f,
                            doorwayFunnelMode = true
                        )
                        if (arrived) {
                            npc.y = 0.57f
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
                        npc.yawDeg = BaseNavigationGraph.lerpAngleDeg(npc.yawDeg, bed.bedYawDeg, 1f - exp(-8f * dt))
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
                        npc.yawDeg = BaseNavigationGraph.lerpAngleDeg(npc.yawDeg, bed.bedYawDeg, 1f - exp(-8f * dt))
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
                            BaseNavigationGraph.ensureDoorOpenForPassage(npc, bed.barracksId, doors, triggerRadius = 22f)
                        }
                    } else {
                        npc.nightState = NpcNightState.RETURNING_TO_DAY_POST
                    }
                }
                NpcNightState.EXITING_BARRACKS -> {
                    awakeReturningCount++
                    val bed = npc.assignedBed
                    if (bed != null) {
                        BaseNavigationGraph.ensureDoorOpenForPassage(npc, bed.barracksId, doors, triggerRadius = 10f)
                    }
                    // FULL wall & door collision enforced with doorway funnel alignment when exiting!
                    val arrived = BaseNavigationGraph.followRouteWithFullCollision(
                        npc = npc, dt = dt, speed = 1.9f,
                        soldiers = soldiers, colliders = colliders, doors = doors, vehicles = vehicles,
                        arrivalRadius = 0.44f,
                        doorwayFunnelMode = true
                    )
                    if (arrived) {
                        npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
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
                        // Route back along paved base road network to daytime post (zero building-cutting!)
                        for (wp in BaseNavigationGraph.computeRoadRoute(npc.x, npc.z, npc.homeX, npc.homeZ)) {
                            npc.routeQueue.addLast(wp)
                        }
                    }
                }
                NpcNightState.RETURNING_TO_DAY_POST -> {
                    awakeReturningCount++
                    val groundY = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                    npc.y += (groundY - npc.y) * (1f - exp(-8f * dt))
                    val arrived = BaseNavigationGraph.followRouteWithFullCollision(
                        npc = npc, dt = dt, speed = 2.25f,
                        soldiers = soldiers, colliders = colliders, doors = doors, vehicles = vehicles,
                        arrivalRadius = 0.50f
                    )
                    if (arrived) {
                        npc.nightState = NpcNightState.DAYTIME_NORMAL
                        npc.x = npc.homeX
                        npc.z = npc.homeZ
                        npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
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
                if ((assembledCount >= (participants * 0.72f).toInt() && phaseElapsedSec >= 4.0f) || phaseElapsedSec >= 18.0f) {
                    beginWeaponHandoverStage(soldiers)
                }
            }
            NightRoutinePhase.STAGE_B_WEAPON_HANDOVER -> {
                assignNextFromArmoryQueue(soldiers)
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
                if (allInBeds || phaseElapsedSec >= 42.0f) {
                    phase = NightRoutinePhase.STAGE_D_OVERNIGHT
                    phaseElapsedSec = 0f
                }
            }
            NightRoutinePhase.STAGE_D_OVERNIGHT -> {
                // Overnight steady state: ensure zero non-security soldiers are ever left stranded outdoors
                for (npc in soldiers) {
                    if (!isRoutineParticipant(npc)) continue
                    if (npc.assignedBed == null) {
                        sendSoldierToBarracks(npc)
                    } else if (npc.nightState != NpcNightState.SLEEPING_IN_BED &&
                        npc.nightState != NpcNightState.SITTING_ON_BED &&
                        phaseElapsedSec >= 35.0f
                    ) {
                        // Safety settle inside assigned barracks bed if a distant soldier was delayed
                        enterSleepingPose(npc, npc.assignedBed!!)
                    }
                }
            }
            NightRoutinePhase.WAKE_TO_DAYTIME -> {
                if (awakeReturningCount == 0 || phaseElapsedSec >= 40.0f) {
                    finishMorningReset(soldiers)
                }
            }
            NightRoutinePhase.DAYTIME -> Unit
        }
    }

    /**
     * Stage A: Evening Assembly.
     * Training groups stop drills; non-guard patrols route along paved roads to organized unit assembly rows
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
                val lx = -90.5f + leaderIdx * 2.6f
                val lz = -2.2f
                npc.routineTargetX = lx
                npc.routineTargetZ = lz
                npc.routineTargetYaw = 0f
                leaderIdx++
            } else if (npc.role == NpcRole.TRAIN_GROUP_A ||
                npc.role == NpcRole.TRAIN_GROUP_B ||
                npc.role == NpcRole.TRAIN_GROUP_C_RANGE
            ) {
                val col = traineeIdx % 6
                val row = traineeIdx / 6
                npc.routineTargetX = -92.5f + col * 2.5f
                npc.routineTargetZ = 1.2f + row * 2.3f
                npc.routineTargetYaw = 180f
                traineeIdx++
            } else {
                val col = supportIdx % 5
                val row = supportIdx / 5
                npc.routineTargetX = -91.5f + col * 2.7f
                npc.routineTargetZ = 8.4f + row * 2.3f
                npc.routineTargetYaw = 180f
                supportIdx++
            }
            // Use BaseNavigationGraph so soldiers from Training/Parade/Motor Pool follow roads into Barracks Courtyard!
            for (wp in BaseNavigationGraph.computeRoadRoute(npc.x, npc.z, npc.routineTargetX, npc.routineTargetZ)) {
                npc.routeQueue.addLast(wp)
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

        var supervisorAssigned = false
        for (npc in soldiers) {
            if (!isRoutineParticipant(npc)) continue
            if (npc.isRoutineLeader && !supervisorAssigned) {
                supervisorAssigned = true
                npc.routineTargetX = -81.8f
                npc.routineTargetZ = -16.8f
                npc.routineTargetYaw = -105f
                npc.routeQueue.clear()
                for (wp in BaseNavigationGraph.computeRoadRoute(npc.x, npc.z, npc.routineTargetX, npc.routineTargetZ)) {
                    npc.routeQueue.addLast(wp)
                }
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
            for (wp in BaseNavigationGraph.computeRoadRoute(npc.x, npc.z, sx, sz)) {
                npc.routeQueue.addLast(wp)
            }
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
        val bed = claimUniqueBed(npc.id, npc.unitId) ?: return
        npc.assignedBed = bed
        npc.sitBeforeSleepSec = if (!bed.isUpperBunk && (npc.id.hashCode() and 1) == 0) 3.2f else 0f
        npc.routeQueue.clear()
        // Strictly follow Barracks road/courtyard graph to the exact exterior doorway staging point!
        for (wp in BaseNavigationGraph.computeRoadRoute(npc.x, npc.z, bed.doorApproachX, bed.doorApproachZ)) {
            npc.routeQueue.addLast(wp)
        }
        npc.nightState = NpcNightState.MOVING_TO_BARRACKS_DOOR
    }

    private fun claimUniqueBed(npcId: String, unitId: BaseUnitId? = null): BarracksBedSlot? {
        bedSlots.firstOrNull { it.occupantNpcId == npcId }?.let { return it }
        // Update 13: Prioritize beds inside the soldier's own dedicated unit barracks building!
        if (unitId != null) {
            val preferredBarracks = UnitBarracksRegistry.assignmentFor(unitId).barracksId
            val unitBed = bedSlots.firstOrNull { it.barracksId == preferredBarracks && !it.isUpperBunk && it.occupantNpcId == null }
                ?: bedSlots.firstOrNull { it.barracksId == preferredBarracks && it.occupantNpcId == null }
            if (unitBed != null) {
                unitBed.occupantNpcId = npcId
                return unitBed
            }
        }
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
                    for (wp in BaseNavigationGraph.computeRoadRoute(npc.x, npc.z, npc.homeX, npc.homeZ)) {
                        npc.routeQueue.addLast(wp)
                    }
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
            npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
            npc.routeQueue.clear()
        }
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
            val list = ArrayList<BarracksBedSlot>(64)
            // Original 4 main barracks (24m x 11.5m) + 5 dedicated unit barracks annexes (18m x 8.5m)
            val barracksDefs = listOf(
                Triple("barracks_1", -105f to -15f, 0f),
                Triple("barracks_2", -67f to -15f, 0f),
                Triple("barracks_3", -105f to 22f, 180f),
                Triple("barracks_4", -67f to 22f, 180f),
                Triple("barracks_5", -105f to -31.5f, 0f),
                Triple("barracks_6", -67f to -31.5f, 0f),
                Triple("barracks_7", -105f to 36.5f, 180f),
                Triple("barracks_8", -67f to 36.5f, 180f),
                Triple("barracks_9", -126.5f to 3.5f, 90f)
            )
            val floorY = 0.57f
            val lowerMattressY = floorY + 0.66f // Matches addMilitaryBunkBed exact top of fitted sheet
            val upperMattressY = floorY + 1.80f

            for ((barracksId, center, yawDeg) in barracksDefs) {
                val isAnnex = barracksId in setOf("barracks_5", "barracks_6", "barracks_7", "barracks_8", "barracks_9")
                val bunkLocalXs = if (isAnnex) floatArrayOf(-5.8f, -2.4f, 2.4f, 5.8f) else floatArrayOf(-8.2f, -4.4f, 4.4f, 8.2f)
                val innerD = if (isAnnex) 8.5f - 0.8f else 11.5f - 0.8f
                val doorOutDist = if (isAnnex) 5.6f else 7.2f
                val doorInDist = if (isAnnex) 2.6f else 3.5f

                val (cx, cz) = center
                val rad = yawDeg * (PI / 180.0)
                val cosA = cos(rad).toFloat()
                val sinA = sin(rad).toFloat()
                fun toWorld(lx: Float, lz: Float): Pair<Float, Float> =
                    (cx + lx * cosA + lz * sinA) to (cz - lx * sinA + lz * cosA)

                val (doorOutX, doorOutZ) = toWorld(0f, doorOutDist)
                val (doorInX, doorInZ) = toWorld(0f, doorInDist)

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
