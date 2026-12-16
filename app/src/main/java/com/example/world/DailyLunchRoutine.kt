package com.example.world

import com.example.engine.AABB
import com.example.engine.HumanoidPose
import kotlin.math.exp

/**
 * Phase 06 Automatic Daily Noon Lunch Routine Phases (~11:45–13:30 in-game time).
 */
enum class LunchRoutinePhase {
    INACTIVE,
    STAGE_A_TO_CANTEEN,
    STAGE_B_SERVING_QUEUE,
    STAGE_C_DINING,
    STAGE_D_RETURN_TO_DUTY
}

/**
 * Individual NPC sub-state during the Daily Lunch Routine.
 */
enum class NpcLunchState {
    NORMAL_DUTY,
    WALKING_TO_CANTEEN,
    WAITING_AT_CANTEEN_DOOR,
    ENTERING_CANTEEN,
    QUEUING_AT_COUNTER,
    RECEIVING_MEAL,
    WALKING_TO_SEAT,
    EATING_AT_TABLE,
    STANDING_UP,
    EXITING_CANTEEN,
    RETURNING_TO_POST
}

/**
 * Unique individual dining chair inside `base_canteen` (cx=102, cz=67, yaw=180°, floorY=0.57).
 * Guarantees 1-to-1 seat ownership (never two soldiers sitting on the same chair).
 */
data class CanteenSeatSlot(
    val seatId: String,
    val aisleX: Float,
    val aisleZ: Float,
    val seatX: Float,
    val seatZ: Float,
    val faceTableYawDeg: Float,
    var occupantNpcId: String? = null
)

/**
 * Coordinates the 4-stage Daily Noon Lunch Routine across non-essential base personnel:
 * - Stage A: Training pauses; squads & patrols walk along paved base roads to `base_canteen` entrance.
 * - Stage B: Soldiers wait for the Canteen door to open, enter cleanly via the central aisle, queue at
 *            the serving counter, and receive their meal.
 * - Stage C: Each soldier walks to a uniquely assigned dining chair (32 seats across 8 tables) and plays
 *            varied eating, drinking, and table-conversation animations while Kitchen Staff serve.
 * - Stage D: After noon lunch ends, soldiers stand up smoothly, exit via the open Canteen door, and walk
 *            back along paved roads to their exact daytime posts with zero teleportation.
 */
class DailyLunchRoutineCoordinator {

    @Volatile var phase: LunchRoutinePhase = LunchRoutinePhase.INACTIVE
        private set
    @Volatile var phaseElapsedSec: Float = 0f
        private set
    @Volatile var diningSoldierCount: Int = 0
        private set
    @Volatile var queuingSoldierCount: Int = 0
        private set
    @Volatile var headingToCanteenCount: Int = 0
        private set

    val seatSlots: List<CanteenSeatSlot> = buildCanteenSeatCatalog()

    // 4 orderly meal-pickup slots directly in front of the base_canteen serving counter (lz = -0.82 -> Z = 67.82)
    private val servingCounterSlots = listOf(
        107.6f to 67.85f,
        104.2f to 67.85f,
        100.2f to 67.85f,
        96.6f to 67.85f
    )
    private val servingSlotOccupants = arrayOfNulls<String>(4)
    private val servingWaitQueue = ArrayDeque<String>()

    /**
     * Returns true if this NPC participates in the Daily Noon Lunch Routine.
     * Essential security posts (Gate Guards, Watchtowers), Control Room Crews,
     * Kitchen Staff (preparing/serving lunch!), and Hospital Staff/Patients stay on duty.
     */
    fun isLunchParticipant(npc: NpcSoldier): Boolean {
        return when (npc.role) {
            NpcRole.TRAIN_GROUP_A,
            NpcRole.TRAIN_GROUP_A_LEADER,
            NpcRole.TRAIN_GROUP_B,
            NpcRole.TRAIN_GROUP_B_LEADER,
            NpcRole.TRAIN_GROUP_C_RANGE,
            NpcRole.TRAIN_GROUP_C_LEADER,
            NpcRole.COURTYARD_RESTING,
            NpcRole.CONVERSING_PAIR,
            NpcRole.OFFICER_SCHEDULE -> true
            NpcRole.BASE_PATROL -> {
                // Keep indoor control-room runner & perimeter patrols on duty; let courtyard/support patrols dine
                npc.id.startsWith("barracks_walk") ||
                    npc.id.startsWith("support_") ||
                    npc.id == "patrol_hq_2" ||
                    npc.id == "motor_pool_2"
            }
            else -> false
        }
    }

    fun update(
        dt: Float,
        worldTime: Float,
        isLunchWindow: Boolean,
        isNightTime: Boolean,
        soldiers: List<NpcSoldier>,
        doors: List<InteractiveDoor>,
        colliders: List<AABB>,
        vehicles: List<DrivableVehicle>
    ) {
        phaseElapsedSec += dt

        val shouldRunLunch = isLunchWindow && !isNightTime
        if (shouldRunLunch && (phase == LunchRoutinePhase.INACTIVE || phase == LunchRoutinePhase.STAGE_D_RETURN_TO_DUTY)) {
            beginLunchTransition(soldiers)
        } else if (!shouldRunLunch && phase != LunchRoutinePhase.INACTIVE && phase != LunchRoutinePhase.STAGE_D_RETURN_TO_DUTY) {
            beginReturnToDuty(soldiers)
        }

        if (phase == LunchRoutinePhase.INACTIVE) {
            diningSoldierCount = 0
            queuingSoldierCount = 0
            headingToCanteenCount = 0
            return
        }

        assignNextFromServingQueue(soldiers)

        var walkingCount = 0
        var queueCount = 0
        var diningCount = 0
        var returningCount = 0

        for (npc in soldiers) {
            if (!isLunchParticipant(npc)) continue
            when (npc.lunchState) {
                NpcLunchState.WALKING_TO_CANTEEN -> {
                    walkingCount++
                    val arrived = BaseNavigationGraph.followRouteWithFullCollision(
                        npc = npc, dt = dt, speed = 2.15f,
                        soldiers = soldiers, colliders = colliders, doors = doors, vehicles = vehicles
                    )
                    if (arrived) {
                        npc.lunchState = NpcLunchState.WAITING_AT_CANTEEN_DOOR
                        npc.speedMps = 0f
                    }
                }
                NpcLunchState.WAITING_AT_CANTEEN_DOOR -> {
                    walkingCount++
                    val doorOpen = BaseNavigationGraph.ensureDoorOpenForPassage(npc, CANTEEN_DOOR_ID, doors)
                    npc.yawDeg = BaseNavigationGraph.lerpAngleDeg(npc.yawDeg, 0f, 1f - exp(-7f * dt))
                    HumanoidPose.setIdle(npc.pose, worldTime, npc.phaseOffset, npc.hasActiveWeapon)
                    if (doorOpen) {
                        npc.lunchState = NpcLunchState.ENTERING_CANTEEN
                        npc.routeQueue.clear()
                        npc.routeQueue.addLast(CANTEEN_DOOR_X to 60.8f)
                        npc.routeQueue.addLast(CANTEEN_DOOR_X to 63.6f)
                        npc.routeQueue.addLast(CANTEEN_DOOR_X to 66.4f)
                    }
                }
                NpcLunchState.ENTERING_CANTEEN -> {
                    queueCount++
                    BaseNavigationGraph.ensureDoorOpenForPassage(npc, CANTEEN_DOOR_ID, doors, triggerRadius = 6.5f)
                    // Smoothly step onto Canteen's 0.57m interior floor as soldier passes entrance steps
                    npc.y += (CANTEEN_FLOOR_Y - npc.y) * (1f - exp(-10f * dt))
                    val arrived = BaseNavigationGraph.followRouteWithFullCollision(
                        npc = npc, dt = dt, speed = 1.85f,
                        soldiers = soldiers, colliders = colliders, doors = doors, vehicles = vehicles,
                        arrivalRadius = 0.85f
                    )
                    if (arrived) {
                        npc.y = CANTEEN_FLOOR_Y
                        npc.lunchState = NpcLunchState.QUEUING_AT_COUNTER
                        if (!servingWaitQueue.contains(npc.id) && servingSlotOccupants.none { it == npc.id }) {
                            servingWaitQueue.addLast(npc.id)
                        }
                        assignNextFromServingQueue(soldiers)
                    }
                }
                NpcLunchState.QUEUING_AT_COUNTER -> {
                    queueCount++
                    npc.y = CANTEEN_FLOOR_Y
                    if (npc.routeQueue.isNotEmpty()) {
                        val arrived = BaseNavigationGraph.followRouteWithFullCollision(
                            npc = npc, dt = dt, speed = 1.65f,
                            soldiers = soldiers, colliders = colliders, doors = doors, vehicles = vehicles,
                            arrivalRadius = 0.36f
                        )
                        if (arrived && servingSlotOccupants.any { it == npc.id }) {
                            npc.lunchState = NpcLunchState.RECEIVING_MEAL
                            npc.routineActionTimer = 0f
                            npc.speedMps = 0f
                        }
                    } else {
                        // Waiting orderly in central aisle facing serving counter (+Z -> South)
                        npc.yawDeg = BaseNavigationGraph.lerpAngleDeg(npc.yawDeg, 0f, 1f - exp(-6f * dt))
                        HumanoidPose.setIdle(npc.pose, worldTime, npc.phaseOffset, false)
                    }
                }
                NpcLunchState.RECEIVING_MEAL -> {
                    queueCount++
                    npc.y = CANTEEN_FLOOR_Y
                    // Face South (+Z = 0 deg) toward kitchen serving staff across the counter
                    npc.yawDeg = BaseNavigationGraph.lerpAngleDeg(npc.yawDeg, 0f, 1f - exp(-9f * dt))
                    npc.routineActionTimer += dt
                    val dur = 1.8f
                    HumanoidPose.setWeaponHandover(npc.pose, (npc.routineActionTimer / dur).coerceIn(0f, 1f))
                    if (npc.routineActionTimer >= dur) {
                        releaseServingSlot(npc.id)
                        assignNextFromServingQueue(soldiers)
                        val seat = claimUniqueSeat(npc.id)
                        if (seat != null) {
                            npc.assignedCanteenSeat = seat
                            npc.lunchState = NpcLunchState.WALKING_TO_SEAT
                            npc.routeQueue.clear()
                            // Navigate strictly through clear aisles: serving lane -> central/cross aisle -> seat pocket
                            npc.routeQueue.addLast(seat.aisleX to 67.2f)
                            npc.routeQueue.addLast(seat.aisleX to seat.aisleZ)
                            npc.routeQueue.addLast(seat.seatX to seat.seatZ)
                        } else {
                            // Fallback: stand calmly in dining hall if all 32 seats ever fill
                            npc.lunchState = NpcLunchState.EATING_AT_TABLE
                        }
                    }
                }
                NpcLunchState.WALKING_TO_SEAT -> {
                    diningCount++
                    npc.y = CANTEEN_FLOOR_Y
                    val arrived = BaseNavigationGraph.followRouteWithFullCollision(
                        npc = npc, dt = dt, speed = 1.65f,
                        soldiers = soldiers, colliders = colliders, doors = doors, vehicles = vehicles,
                        arrivalRadius = 0.34f
                    )
                    if (arrived) {
                        npc.lunchState = NpcLunchState.EATING_AT_TABLE
                        npc.routineActionTimer = 0f
                        npc.speedMps = 0f
                    }
                }
                NpcLunchState.EATING_AT_TABLE -> {
                    diningCount++
                    val seat = npc.assignedCanteenSeat
                    npc.y = CANTEEN_FLOOR_Y
                    if (seat != null) {
                        npc.x += (seat.seatX - npc.x) * (1f - exp(-8f * dt))
                        npc.z += (seat.seatZ - npc.z) * (1f - exp(-8f * dt))
                        npc.yawDeg = BaseNavigationGraph.lerpAngleDeg(npc.yawDeg, seat.faceTableYawDeg, 1f - exp(-8f * dt))
                    }
                    // Natural varied dining behavior: eating -> drinking -> friendly table conversation
                    val cycle = (worldTime + npc.phaseOffset * 5.7f) % 18f
                    when {
                        cycle < 10.5f -> HumanoidPose.setEatingSeated(npc.pose, worldTime, npc.phaseOffset)
                        cycle < 13.8f -> HumanoidPose.setDrinkingSeated(npc.pose, worldTime, npc.phaseOffset)
                        else -> HumanoidPose.setTalkingSeated(npc.pose, worldTime, npc.phaseOffset)
                    }
                }
                NpcLunchState.STANDING_UP -> {
                    returningCount++
                    npc.y = CANTEEN_FLOOR_Y
                    npc.routineActionTimer += dt
                    val dur = 0.9f
                    HumanoidPose.setStandUp(npc.pose, (npc.routineActionTimer / dur).coerceIn(0f, 1f), false)
                    if (npc.routineActionTimer >= dur) {
                        val seat = npc.assignedCanteenSeat
                        npc.routeQueue.clear()
                        if (seat != null) {
                            npc.routeQueue.addLast(seat.aisleX to seat.aisleZ)
                            npc.routeQueue.addLast(CANTEEN_DOOR_X to seat.aisleZ)
                            if (seat.occupantNpcId == npc.id) seat.occupantNpcId = null
                        }
                        npc.assignedCanteenSeat = null
                        npc.routeQueue.addLast(CANTEEN_DOOR_X to 62.2f)
                        npc.routeQueue.addLast(CANTEEN_DOOR_X to 57.0f)
                        BaseNavigationGraph.ensureDoorOpenForPassage(npc, CANTEEN_DOOR_ID, doors, triggerRadius = 24f)
                        npc.lunchState = NpcLunchState.EXITING_CANTEEN
                    }
                }
                NpcLunchState.EXITING_CANTEEN -> {
                    returningCount++
                    BaseNavigationGraph.ensureDoorOpenForPassage(npc, CANTEEN_DOOR_ID, doors, triggerRadius = 10f)
                    if (npc.z < 60.2f) {
                        npc.y += (0.05f - npc.y) * (1f - exp(-9f * dt))
                    } else {
                        npc.y = CANTEEN_FLOOR_Y
                    }
                    val arrived = BaseNavigationGraph.followRouteWithFullCollision(
                        npc = npc, dt = dt, speed = 2.05f,
                        soldiers = soldiers, colliders = colliders, doors = doors, vehicles = vehicles,
                        arrivalRadius = 0.95f
                    )
                    if (arrived) {
                        npc.y = 0.05f
                        npc.routeQueue.clear()
                        for (wp in BaseNavigationGraph.computeRoadRoute(npc.x, npc.z, npc.homeX, npc.homeZ)) {
                            npc.routeQueue.addLast(wp)
                        }
                        npc.lunchState = NpcLunchState.RETURNING_TO_POST
                    }
                }
                NpcLunchState.RETURNING_TO_POST -> {
                    returningCount++
                    npc.y += (0.05f - npc.y) * (1f - exp(-8f * dt))
                    val arrived = BaseNavigationGraph.followRouteWithFullCollision(
                        npc = npc, dt = dt, speed = 2.35f,
                        soldiers = soldiers, colliders = colliders, doors = doors, vehicles = vehicles,
                        arrivalRadius = 1.15f
                    )
                    val blockedNearHome = npc.routeQueue.size <= 1 &&
                        kotlin.math.hypot(npc.homeX - npc.x, npc.homeZ - npc.z) < 2.2f &&
                        !npc.isCurrentlyMoving
                    if (arrived || blockedNearHome) {
                        npc.lunchState = NpcLunchState.NORMAL_DUTY
                        if (arrived) {
                            npc.x = npc.homeX
                            npc.z = npc.homeZ
                        }
                        npc.y = 0.05f
                        npc.yawDeg = npc.homeYawDeg
                        npc.speedMps = 0f
                    }
                }
                NpcLunchState.NORMAL_DUTY -> Unit
            }
        }

        headingToCanteenCount = walkingCount
        queuingSoldierCount = queueCount
        diningSoldierCount = diningCount

        // Advance high-level Lunch Routine phase cleanly for HUD & Command Room displays
        when (phase) {
            LunchRoutinePhase.STAGE_A_TO_CANTEEN -> {
                if (queueCount > 0 || diningCount > 0) {
                    phase = LunchRoutinePhase.STAGE_B_SERVING_QUEUE
                    phaseElapsedSec = 0f
                }
            }
            LunchRoutinePhase.STAGE_B_SERVING_QUEUE -> {
                if (diningCount >= 6 || (diningCount > 0 && queueCount == 0 && walkingCount == 0)) {
                    phase = LunchRoutinePhase.STAGE_C_DINING
                    phaseElapsedSec = 0f
                }
            }
            LunchRoutinePhase.STAGE_C_DINING -> Unit
            LunchRoutinePhase.STAGE_D_RETURN_TO_DUTY -> {
                if (returningCount == 0) {
                    finishLunchReturn(soldiers)
                }
            }
            LunchRoutinePhase.INACTIVE -> Unit
        }
    }

    private fun beginLunchTransition(soldiers: List<NpcSoldier>) {
        phase = LunchRoutinePhase.STAGE_A_TO_CANTEEN
        phaseElapsedSec = 0f
        servingSlotOccupants.fill(null)
        servingWaitQueue.clear()
        for (seat in seatSlots) seat.occupantNpcId = null

        for (npc in soldiers) {
            if (!isLunchParticipant(npc)) continue
            if (npc.nightState != NpcNightState.DAYTIME_NORMAL) continue
            npc.assignedCanteenSeat = null
            npc.routeQueue.clear()
            // Compute wall-safe road route from soldier's current location to Canteen entrance staging
            val route = BaseNavigationGraph.computeRoadRoute(npc.x, npc.z, CANTEEN_DOOR_X, CANTEEN_STAGING_Z)
            for (wp in route) npc.routeQueue.addLast(wp)
            npc.lunchState = NpcLunchState.WALKING_TO_CANTEEN
        }
    }

    private fun beginReturnToDuty(soldiers: List<NpcSoldier>) {
        phase = LunchRoutinePhase.STAGE_D_RETURN_TO_DUTY
        phaseElapsedSec = 0f
        servingSlotOccupants.fill(null)
        servingWaitQueue.clear()

        for (npc in soldiers) {
            if (!isLunchParticipant(npc)) continue
            when (npc.lunchState) {
                NpcLunchState.EATING_AT_TABLE -> {
                    npc.lunchState = NpcLunchState.STANDING_UP
                    npc.routineActionTimer = 0f
                }
                NpcLunchState.WALKING_TO_SEAT,
                NpcLunchState.RECEIVING_MEAL,
                NpcLunchState.QUEUING_AT_COUNTER,
                NpcLunchState.ENTERING_CANTEEN -> {
                    npc.assignedCanteenSeat?.let { if (it.occupantNpcId == npc.id) it.occupantNpcId = null }
                    npc.assignedCanteenSeat = null
                    npc.routeQueue.clear()
                    npc.routeQueue.addLast(CANTEEN_DOOR_X to 63.5f)
                    npc.routeQueue.addLast(CANTEEN_DOOR_X to 57.0f)
                    npc.lunchState = NpcLunchState.EXITING_CANTEEN
                }
                NpcLunchState.WALKING_TO_CANTEEN,
                NpcLunchState.WAITING_AT_CANTEEN_DOOR -> {
                    npc.routeQueue.clear()
                    for (wp in BaseNavigationGraph.computeRoadRoute(npc.x, npc.z, npc.homeX, npc.homeZ)) {
                        npc.routeQueue.addLast(wp)
                    }
                    npc.lunchState = NpcLunchState.RETURNING_TO_POST
                }
                else -> Unit
            }
        }
    }

    private fun finishLunchReturn(soldiers: List<NpcSoldier>) {
        phase = LunchRoutinePhase.INACTIVE
        phaseElapsedSec = 0f
        servingSlotOccupants.fill(null)
        servingWaitQueue.clear()
        for (seat in seatSlots) seat.occupantNpcId = null
        for (npc in soldiers) {
            if (!isLunchParticipant(npc)) continue
            npc.lunchState = NpcLunchState.NORMAL_DUTY
            npc.assignedCanteenSeat = null
            npc.routeQueue.clear()
        }
    }

    private fun assignNextFromServingQueue(soldiers: List<NpcSoldier>) {
        for (slotIdx in servingSlotOccupants.indices) {
            if (servingSlotOccupants[slotIdx] != null) continue
            val nextId = servingWaitQueue.removeFirstOrNull() ?: break
            val npc = soldiers.firstOrNull { it.id == nextId } ?: continue
            if (npc.lunchState != NpcLunchState.QUEUING_AT_COUNTER) continue
            servingSlotOccupants[slotIdx] = npc.id
            val (sx, sz) = servingCounterSlots[slotIdx]
            npc.routeQueue.clear()
            npc.routeQueue.addLast(sx to sz)
        }
    }

    private fun releaseServingSlot(npcId: String) {
        for (i in servingSlotOccupants.indices) {
            if (servingSlotOccupants[i] == npcId) {
                servingSlotOccupants[i] = null
            }
        }
    }

    private fun claimUniqueSeat(npcId: String): CanteenSeatSlot? {
        seatSlots.firstOrNull { it.occupantNpcId == npcId }?.let { return it }
        val free = seatSlots.firstOrNull { it.occupantNpcId == null } ?: return null
        free.occupantNpcId = npcId
        return free
    }

    companion object {
        const val CANTEEN_DOOR_ID = "base_canteen"
        const val CANTEEN_DOOR_X = 102f
        const val CANTEEN_STAGING_Z = 56.8f
        const val CANTEEN_FLOOR_Y = 0.57f

        /**
         * Generates the exact 32 unique individual dining chairs inside `base_canteen`
         * (`cx=102, cz=67, yaw=180°` -> `wx = 102 - lx`, `wz = 67 - lz`),
         * matching [BuildingInteriorsBuilder.buildCanteenInterior] millimeter-for-millimeter.
         */
        fun buildCanteenSeatCatalog(): List<CanteenSeatSlot> {
            val list = ArrayList<CanteenSeatSlot>(32)
            // Exact table coordinates from BuildingInteriorsBuilder.buildCanteenInterior
            val tableLocalXs = floatArrayOf(-5.2f, 5.2f, -10.2f, 10.2f)
            val tableLocalZs = floatArrayOf(1.35f, 4.25f)
            var idx = 0
            for (tz in tableLocalZs) {
                for (tx in tableLocalXs) {
                    val aisleLocalX = if (tx < 0f) -2.4f else 2.4f
                    val aisleWorldX = 102f - aisleLocalX
                    for (sideSign in floatArrayOf(-1f, 1f)) {
                        val seatLocalZ = tz + sideSign * 0.84f
                        val aisleLocalZ = tz + sideSign * 1.18f
                        val seatWorldZ = 67f - seatLocalZ
                        val aisleWorldZ = 67f - aisleLocalZ
                        // Because yaw=180°, local -Z is world +Z (yaw 0°), local +Z is world -Z (yaw 180°)
                        // If sideSign = -1 (chair at lz = tz - 0.84 -> higher world Z), soldier faces North (-Z -> 180°) toward table!
                        // If sideSign = +1 (chair at lz = tz + 0.84 -> lower world Z), soldier faces South (+Z -> 0°) toward table!
                        val faceYaw = if (sideSign < 0f) 180f else 0f
                        for (seatXOff in floatArrayOf(-0.68f, 0.68f)) {
                            idx++
                            val seatWorldX = 102f - (tx + seatXOff)
                            list.add(
                                CanteenSeatSlot(
                                    seatId = "canteen_seat_$idx",
                                    aisleX = aisleWorldX,
                                    aisleZ = aisleWorldZ,
                                    seatX = seatWorldX,
                                    seatZ = seatWorldZ,
                                    faceTableYawDeg = faceYaw
                                )
                            )
                        }
                    }
                }
            }
            return list
        }
    }
}
