package com.example.world

import com.example.engine.AABB
import com.example.engine.HumanoidPose
import kotlin.math.exp
import kotlin.math.hypot

/**
 * Daily Military Restaurant Dining Phases.
 */
enum class LunchRoutinePhase {
    INACTIVE,
    STAGE_A_TO_CANTEEN,
    STAGE_B_SERVING_QUEUE,
    STAGE_C_DINING,
    STAGE_D_RETURN_TO_DUTY
}

/**
 * Individual NPC sub-state during the Daily Dining Routine.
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
 * Unique individual dining chair inside expanded `base_canteen`
 * (`cx=108, cz=70, width=44, depth=22, yaw=180°, floorY=0.57`).
 * Guarantees 1-to-1 seat ownership across all 120 physical chairs (>= 105 simultaneous squad personnel).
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
 * Coordinates Dining inside the expanded 120-seat Military Restaurant (`base_canteen` at 108, 70):
 * - Supports **Synchronized All-105 Primary Squad Dining** (Parts 6 & 7):
 *   1. All 5 military squads (100 soldiers + 5 commanders = 105 personnel) walk via pedestrian routes to `base_canteen`.
 *   2. Every person enters through the open doorway, collects a meal, and claims a unique chair (120 seats available).
 *   3. **STRICT DINING TIMER**: Starts ONLY after ALL 105 primary personnel are physically seated (`seatedPrimaryPersonnelCount == 105`),
 *      then runs for EXACTLY 3 minutes (`180.0f` seconds) while everyone eats, drinks, and converses.
 *   4. ZERO early departures during the 3-minute dining timer; at 3:00 everyone stands up smoothly (`DiningCompleted`).
 * - Also preserves legacy 4-wave rotation mode when `synchronizedPrimaryDiningMode == false` for backwards compatibility.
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
    @Volatile var activeDiningWaveIndex: Int = 0
        private set
    @Volatile var peakSimultaneousSeatedCount: Int = 0
        private set

    // === Parts 6 & 7: Synchronized All-105 Primary Squad Dining State ===
    /** When true (set by DailyMilitaryLifecycleCoordinator), all 5 squads (105 personnel) dine simultaneously! */
    @Volatile var synchronizedPrimaryDiningMode: Boolean = false
    /** Exact 3-minute (180.0s) active dining duration once ALL 105 personnel are seated. */
    var synchronizedDiningDurationSec: Float = SYNCHRONIZED_DINING_DURATION_SEC
    @Volatile var expectedPrimaryPersonnelCount: Int = 105; private set
    @Volatile var arrivedAtCanteenPrimaryCount: Int = 0; private set
    @Volatile var seatedPrimaryPersonnelCount: Int = 0; private set
    @Volatile var allPrimaryPersonnelArrived: Boolean = false; private set
    @Volatile var allPrimaryPersonnelSeated: Boolean = false; private set
    @Volatile var synchronizedDiningTimerSec: Float = 0f; private set
    @Volatile var synchronizedDiningCompleted: Boolean = false; private set

    val seatSlots: List<CanteenSeatSlot> = buildCanteenSeatCatalog()

    // 8 wide-throughput meal-pickup slots along the expanded 33m stainless serving counter (lz = -3.9 -> world Z = 73.9)
    private val servingCounterSlots = listOf(
        121.0f to 73.6f,
        117.2f to 73.6f,
        113.4f to 73.6f,
        109.6f to 73.6f,
        106.4f to 73.6f,
        102.6f to 73.6f,
        98.8f to 73.6f,
        95.0f to 73.6f
    )
    private val servingSlotOccupants = arrayOfNulls<String>(8)
    private val servingWaitQueue = ArrayDeque<String>()

    private var waveElapsedSec: Float = 0f
    private var waveSeatedHoldSec: Float = 0f
    private val completedWaveIndices = LinkedHashSet<Int>()
    private val unitsServedToday = LinkedHashSet<BaseUnitId>()
    private val unitWaveFinishedDining = LinkedHashSet<Int>()

    fun diningWaveForUnit(unit: BaseUnitId): Int = when (unit) {
        BaseUnitId.INFANTRY, BaseUnitId.FROGMEN -> 0
        BaseUnitId.MARKSMANSHIP, BaseUnitId.COMMANDOS -> 1
        BaseUnitId.ENDURANCE, BaseUnitId.MAINTENANCE, BaseUnitId.BALLISTIC -> 2
        BaseUnitId.MEDICAL, BaseUnitId.NIGHT_SECURITY, BaseUnitId.KITCHEN -> 3
    }

    fun unitsInWave(waveIndex: Int): Set<BaseUnitId> =
        BaseUnitId.entries.filter { diningWaveForUnit(it) == waveIndex }.toSet()

    fun unitsServedTodaySnapshot(): Set<BaseUnitId> = unitsServedToday.toSet()

    fun completedWaveIndicesSnapshot(): Set<Int> = completedWaveIndices.toSet()

    fun occupiedSeatCount(): Int = seatSlots.count { it.occupantNpcId != null }

    fun isLunchParticipant(npc: NpcSoldier): Boolean =
        !synchronizedPrimaryDiningMode || (npc.unitId.isPrimaryTeam && npc.unitId != BaseUnitId.KITCHEN && npc.unitId != BaseUnitId.MEDICAL)

    /**
     * Part 7 Entry Point: Dispatches ALL FIVE primary military squads (105 personnel including all 5 commanders)
     * simultaneously to the expanded 120-seat Military Restaurant (`base_canteen`).
     */
    fun beginSynchronizedAllSquadsDining(soldiers: List<NpcSoldier>, colliders: List<AABB>) {
        synchronizedPrimaryDiningMode = true
        phase = LunchRoutinePhase.STAGE_A_TO_CANTEEN
        phaseElapsedSec = 0f
        waveElapsedSec = 0f
        waveSeatedHoldSec = 0f
        activeDiningWaveIndex = 0
        peakSimultaneousSeatedCount = 0
        arrivedAtCanteenPrimaryCount = 0
        seatedPrimaryPersonnelCount = 0
        allPrimaryPersonnelArrived = false
        allPrimaryPersonnelSeated = false
        synchronizedDiningTimerSec = 0f
        synchronizedDiningCompleted = false
        completedWaveIndices.clear()
        unitsServedToday.clear()
        unitWaveFinishedDining.clear()
        servingSlotOccupants.fill(null)
        servingWaitQueue.clear()
        for (seat in seatSlots) seat.occupantNpcId = null

        val primaryMembers = soldiers.filter { it.unitId.isPrimaryTeam && it.transportState == PassengerTransportState.NONE }
        expectedPrimaryPersonnelCount = primaryMembers.size.coerceAtLeast(1)

        // Pre-assign every primary member (105 <= 120 seats) a deterministic unique seat grouped cleanly by squad!
        val orderedPrimary = primaryMembers.sortedWith(
            compareBy<NpcSoldier> { UnitBarracksRegistry.assignmentFor(it.unitId).marchOrderIndex }
                .thenBy { if (it.isUnitLeader) 0 else 1 }
                .thenBy { it.id }
        )

        for (npc in soldiers) {
            npc.assignedCanteenSeat = null
            npc.hasActiveWeapon = false
            if (!npc.unitId.isPrimaryTeam) {
                npc.lunchState = NpcLunchState.NORMAL_DUTY
                npc.routeQueue.clear()
            }
        }

        for ((idx, npc) in orderedPrimary.withIndex()) {
            npc.formationState = NpcFormationState.NORMAL_DUTY
            npc.nightState = NpcNightState.DAYTIME_NORMAL
            npc.routeQueue.clear()
            // Spread approach lanes gently across the wide North apron outside the door so 105 soldiers funnel smoothly
            val laneOff = ((idx % 5) - 2) * 0.72f
            val approachX = CANTEEN_DOOR_X + laneOff
            val route = BaseNavigationGraph.computePedestrianRoute(npc.x, npc.z, approachX, CANTEEN_STAGING_Z, colliders)
            for (wp in route) npc.routeQueue.addLast(wp)
            npc.lunchState = NpcLunchState.WALKING_TO_CANTEEN
            npc.routineActionTimer = 0f
        }
    }

    /**
     * Part 10: Immediately stops dining / restaurant movement when the 10-seconds-before-evening
     * return-to-barracks trigger fires, releasing all chairs cleanly.
     */
    fun abortDiningForEveningReturn(soldiers: List<NpcSoldier>) {
        phase = LunchRoutinePhase.INACTIVE
        phaseElapsedSec = 0f
        servingSlotOccupants.fill(null)
        servingWaitQueue.clear()
        for (seat in seatSlots) seat.occupantNpcId = null
        for (npc in soldiers) {
            npc.assignedCanteenSeat = null
            npc.lunchState = NpcLunchState.NORMAL_DUTY
            npc.routeQueue.clear()
        }
        diningSoldierCount = 0
        queuingSoldierCount = 0
        headingToCanteenCount = 0
    }

    fun isDiningExitComplete(soldiers: List<NpcSoldier>): Boolean {
        val primary = soldiers.filter { it.unitId.isPrimaryTeam && it.transportState == PassengerTransportState.NONE }
        return synchronizedDiningCompleted && primary.none {
            it.lunchState == NpcLunchState.EATING_AT_TABLE ||
                it.lunchState == NpcLunchState.STANDING_UP ||
                it.lunchState == NpcLunchState.EXITING_CANTEEN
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
        val stepDt = dt.coerceIn(0f, 0.25f)
        phaseElapsedSec += stepDt
        waveElapsedSec += stepDt

        if (!synchronizedPrimaryDiningMode) {
            val shouldRunLunch = isLunchWindow && !isNightTime
            if (shouldRunLunch && (phase == LunchRoutinePhase.INACTIVE || phase == LunchRoutinePhase.STAGE_D_RETURN_TO_DUTY)) {
                beginLunchTransition(soldiers, colliders)
            } else if (!shouldRunLunch && phase != LunchRoutinePhase.INACTIVE && phase != LunchRoutinePhase.STAGE_D_RETURN_TO_DUTY) {
                beginReturnToDuty(soldiers, colliders)
            }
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
        var primaryArrivedAtRestaurant = 0
        var primarySeatedAtTable = 0

        for (npc in soldiers) {
            if (!isLunchParticipant(npc)) continue
            if (synchronizedPrimaryDiningMode && !npc.unitId.isPrimaryTeam) continue

            when (npc.lunchState) {
                NpcLunchState.WALKING_TO_CANTEEN -> {
                    walkingCount++
                    BaseNavigationGraph.recalculatePedestrianRouteIfStalled(
                        npc, CANTEEN_DOOR_X, CANTEEN_STAGING_Z, stepDt, 1.8f, colliders
                    )
                    val distToDoor = hypot(CANTEEN_DOOR_X - npc.x, CANTEEN_STAGING_Z - npc.z)
                    val arrived = BaseNavigationGraph.followRouteWithFullCollision(
                        npc = npc, dt = stepDt, speed = 2.65f,
                        soldiers = soldiers, colliders = colliders, doors = doors, vehicles = vehicles,
                        arrivalRadius = 1.65f,
                        doorwayFunnelMode = distToDoor < 6.5f
                    )
                    if (arrived || distToDoor < 2.8f) {
                        npc.lunchState = NpcLunchState.WAITING_AT_CANTEEN_DOOR
                        npc.speedMps = 0f
                    }
                }
                NpcLunchState.WAITING_AT_CANTEEN_DOOR -> {
                    walkingCount++
                    if (npc.unitId.isPrimaryTeam) primaryArrivedAtRestaurant++
                    val doorOpen = BaseNavigationGraph.ensureDoorOpenForPassage(npc, CANTEEN_DOOR_ID, doors, triggerRadius = 9.0f)
                    npc.yawDeg = BaseNavigationGraph.lerpAngleDeg(npc.yawDeg, 0f, 1f - exp(-7f * stepDt))
                    HumanoidPose.setIdle(npc.pose, worldTime, npc.phaseOffset, false)
                    if (doorOpen) {
                        npc.lunchState = NpcLunchState.ENTERING_CANTEEN
                        npc.routeQueue.clear()
                        npc.routeQueue.addLast(CANTEEN_DOOR_X to 59.8f)
                        npc.routeQueue.addLast(CANTEEN_DOOR_X to 61.5f)
                    }
                }
                NpcLunchState.ENTERING_CANTEEN -> {
                    queueCount++
                    if (npc.unitId.isPrimaryTeam) primaryArrivedAtRestaurant++
                    BaseNavigationGraph.ensureDoorOpenForPassage(npc, CANTEEN_DOOR_ID, doors, triggerRadius = 10.0f)
                    npc.y += (CANTEEN_FLOOR_Y - npc.y) * (1f - exp(-10f * stepDt))
                    val arrived = BaseNavigationGraph.followRouteWithFullCollision(
                        npc = npc, dt = stepDt, speed = 2.55f,
                        soldiers = soldiers, colliders = colliders, doors = doors, vehicles = vehicles,
                        arrivalRadius = 0.95f,
                        doorwayFunnelMode = true
                    )
                    if (arrived || npc.z >= 61.0f) {
                        npc.y = CANTEEN_FLOOR_Y
                        if (synchronizedPrimaryDiningMode) {
                            // Claim unique seat immediately upon clearing the doorway so all 105 stream down the central aisle & row walkways!
                            val seat = claimUniqueSeat(npc.id)
                            if (seat != null) {
                                npc.assignedCanteenSeat = seat
                                npc.lunchState = NpcLunchState.WALKING_TO_SEAT
                                npc.routeQueue.clear()
                                // Walk central aisle -> exact clear horizontal row walkway -> perpendicular step into chair
                                npc.routeQueue.addLast(CANTEEN_DOOR_X to seat.aisleZ)
                                npc.routeQueue.addLast(seat.seatX to seat.aisleZ)
                                npc.routeQueue.addLast(seat.seatX to seat.seatZ)
                            } else {
                                npc.lunchState = NpcLunchState.QUEUING_AT_COUNTER
                                if (!servingWaitQueue.contains(npc.id)) servingWaitQueue.addLast(npc.id)
                            }
                        } else {
                            npc.lunchState = NpcLunchState.QUEUING_AT_COUNTER
                            if (!servingWaitQueue.contains(npc.id) && servingSlotOccupants.none { it == npc.id }) {
                                servingWaitQueue.addLast(npc.id)
                            }
                            assignNextFromServingQueue(soldiers)
                        }
                    }
                }
                NpcLunchState.QUEUING_AT_COUNTER -> {
                    queueCount++
                    if (npc.unitId.isPrimaryTeam) primaryArrivedAtRestaurant++
                    npc.y = CANTEEN_FLOOR_Y
                    if (npc.routeQueue.isNotEmpty()) {
                        val arrived = BaseNavigationGraph.followRouteWithFullCollision(
                            npc = npc, dt = stepDt, speed = 1.95f,
                            soldiers = soldiers, colliders = colliders, doors = doors, vehicles = vehicles,
                            arrivalRadius = 0.42f,
                            doorwayFunnelMode = true
                        )
                        if (arrived && servingSlotOccupants.any { it == npc.id }) {
                            npc.lunchState = NpcLunchState.RECEIVING_MEAL
                            npc.routineActionTimer = 0f
                            npc.speedMps = 0f
                        }
                    } else {
                        npc.yawDeg = BaseNavigationGraph.lerpAngleDeg(npc.yawDeg, 0f, 1f - exp(-6f * stepDt))
                        HumanoidPose.setIdle(npc.pose, worldTime, npc.phaseOffset, false)
                    }
                }
                NpcLunchState.RECEIVING_MEAL -> {
                    queueCount++
                    if (npc.unitId.isPrimaryTeam) primaryArrivedAtRestaurant++
                    npc.y = CANTEEN_FLOOR_Y
                    npc.yawDeg = BaseNavigationGraph.lerpAngleDeg(npc.yawDeg, 0f, 1f - exp(-9f * stepDt))
                    npc.routineActionTimer += stepDt
                    val dur = 1.1f
                    HumanoidPose.setWeaponHandover(npc.pose, (npc.routineActionTimer / dur).coerceIn(0f, 1f))
                    if (npc.routineActionTimer >= dur) {
                        releaseServingSlot(npc.id)
                        assignNextFromServingQueue(soldiers)
                        val seat = claimUniqueSeat(npc.id)
                        if (seat != null) {
                            npc.assignedCanteenSeat = seat
                            npc.lunchState = NpcLunchState.WALKING_TO_SEAT
                            npc.routeQueue.clear()
                            npc.routeQueue.addLast(CANTEEN_DOOR_X to seat.aisleZ)
                            npc.routeQueue.addLast(seat.seatX to seat.aisleZ)
                            npc.routeQueue.addLast(seat.seatX to seat.seatZ)
                        } else {
                            npc.lunchState = NpcLunchState.QUEUING_AT_COUNTER
                            if (!servingWaitQueue.contains(npc.id)) servingWaitQueue.addLast(npc.id)
                        }
                    }
                }
                NpcLunchState.WALKING_TO_SEAT -> {
                    diningCount++
                    if (npc.unitId.isPrimaryTeam) primaryArrivedAtRestaurant++
                    npc.y = CANTEEN_FLOOR_Y
                    val seat = npc.assignedCanteenSeat
                    val arrived = BaseNavigationGraph.followRouteWithFullCollision(
                        npc = npc, dt = stepDt, speed = 2.45f,
                        soldiers = soldiers, colliders = colliders, doors = doors, vehicles = vehicles,
                        arrivalRadius = 0.42f,
                        doorwayFunnelMode = true
                    )
                    val closeToChair = seat != null && hypot(seat.seatX - npc.x, seat.seatZ - npc.z) < 0.62f
                    if (arrived || closeToChair) {
                        if (seat != null) {
                            npc.x = seat.seatX
                            npc.z = seat.seatZ
                        }
                        npc.routeQueue.clear()
                        npc.lunchState = NpcLunchState.EATING_AT_TABLE
                        npc.routineActionTimer = 0f
                        npc.speedMps = 0f
                        npc.isCurrentlyMoving = false
                        unitsServedToday.add(npc.unitId)
                    }
                }
                NpcLunchState.EATING_AT_TABLE -> {
                    diningCount++
                    if (npc.unitId.isPrimaryTeam) {
                        primaryArrivedAtRestaurant++
                        primarySeatedAtTable++
                    }
                    npc.routineActionTimer += stepDt
                    val seat = npc.assignedCanteenSeat
                    npc.y = CANTEEN_FLOOR_Y
                    if (seat != null) {
                        npc.x += (seat.seatX - npc.x) * (1f - exp(-8f * stepDt))
                        npc.z += (seat.seatZ - npc.z) * (1f - exp(-8f * stepDt))
                        npc.yawDeg = BaseNavigationGraph.lerpAngleDeg(npc.yawDeg, seat.faceTableYawDeg, 1f - exp(-8f * stepDt))
                    }
                    npc.speedMps = 0f
                    npc.isCurrentlyMoving = false
                    val cycle = (worldTime + npc.phaseOffset * 5.7f) % 18f
                    when {
                        cycle < 10.5f -> HumanoidPose.setEatingSeated(npc.pose, worldTime, npc.phaseOffset)
                        cycle < 13.8f -> HumanoidPose.setDrinkingSeated(npc.pose, worldTime, npc.phaseOffset)
                        else -> HumanoidPose.setTalkingSeated(npc.pose, worldTime, npc.phaseOffset)
                    }
                    // In wave mode ONLY, individual wave diner clears seat after WAVE_DINING_DURATION_SEC.
                    // In synchronized primary dining mode (Part 7), NO ONE leaves early before the 3-minute group timer finishes!
                    if (!synchronizedPrimaryDiningMode) {
                        val hasLaterWave = activeDiningWaveIndex < TOTAL_DINING_WAVES - 1
                        if (hasLaterWave && npc.routineActionTimer >= WAVE_DINING_DURATION_SEC) {
                            npc.lunchState = NpcLunchState.STANDING_UP
                            npc.routineActionTimer = 0f
                        }
                    }
                }
                NpcLunchState.STANDING_UP -> {
                    returningCount++
                    npc.y = CANTEEN_FLOOR_Y
                    npc.routineActionTimer += stepDt
                    val dur = 0.8f
                    HumanoidPose.setStandUp(npc.pose, (npc.routineActionTimer / dur).coerceIn(0f, 1f), false)
                    if (npc.routineActionTimer >= dur) {
                        val seat = npc.assignedCanteenSeat
                        npc.routeQueue.clear()
                        if (seat != null) {
                            npc.routeQueue.addLast(seat.seatX to seat.aisleZ)
                            npc.routeQueue.addLast(CANTEEN_DOOR_X to seat.aisleZ)
                            if (seat.occupantNpcId == npc.id) seat.occupantNpcId = null
                        }
                        npc.assignedCanteenSeat = null
                        npc.routeQueue.addLast(CANTEEN_DOOR_X to 60.4f)
                        npc.routeQueue.addLast(CANTEEN_DOOR_X to CANTEEN_STAGING_Z)
                        BaseNavigationGraph.ensureDoorOpenForPassage(npc, CANTEEN_DOOR_ID, doors, triggerRadius = 28f)
                        npc.lunchState = NpcLunchState.EXITING_CANTEEN
                    }
                }
                NpcLunchState.EXITING_CANTEEN -> {
                    returningCount++
                    BaseNavigationGraph.ensureDoorOpenForPassage(npc, CANTEEN_DOOR_ID, doors, triggerRadius = 12f)
                    val groundTargetY = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                    if (npc.z < 59.5f) {
                        npc.y += (groundTargetY - npc.y) * (1f - exp(-9f * stepDt))
                    } else {
                        npc.y = CANTEEN_FLOOR_Y
                    }
                    val arrived = BaseNavigationGraph.followRouteWithFullCollision(
                        npc = npc, dt = stepDt, speed = 2.45f,
                        soldiers = soldiers, colliders = colliders, doors = doors, vehicles = vehicles,
                        arrivalRadius = 1.05f,
                        doorwayFunnelMode = true
                    )
                    if (arrived || npc.z <= 57.4f) {
                        npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                        npc.routeQueue.clear()
                        if (synchronizedPrimaryDiningMode) {
                            // Clear dining state outside restaurant so afternoon rest/evening return can take over cleanly
                            npc.lunchState = NpcLunchState.NORMAL_DUTY
                            npc.speedMps = 0f
                        } else {
                            for (wp in BaseNavigationGraph.computePedestrianRoute(npc.x, npc.z, npc.homeX, npc.homeZ, colliders)) {
                                npc.routeQueue.addLast(wp)
                            }
                            npc.lunchState = NpcLunchState.RETURNING_TO_POST
                        }
                    }
                }
                NpcLunchState.RETURNING_TO_POST -> {
                    returningCount++
                    val groundTargetY = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                    npc.y += (groundTargetY - npc.y) * (1f - exp(-8f * stepDt))
                    BaseNavigationGraph.recalculatePedestrianRouteIfStalled(
                        npc, npc.homeX, npc.homeZ, stepDt, 1.8f, colliders
                    )
                    val arrived = BaseNavigationGraph.followRouteWithFullCollision(
                        npc = npc, dt = stepDt, speed = 2.45f,
                        soldiers = soldiers, colliders = colliders, doors = doors, vehicles = vehicles,
                        arrivalRadius = 1.15f
                    )
                    val nearHome = npc.routeQueue.size <= 1 &&
                        hypot(npc.homeX - npc.x, npc.homeZ - npc.z) < 2.2f &&
                        !npc.isCurrentlyMoving
                    if (arrived || nearHome) {
                        npc.lunchState = NpcLunchState.NORMAL_DUTY
                        if (arrived) {
                            npc.x = npc.homeX
                            npc.z = npc.homeZ
                        }
                        npc.y = BaseNavigationGraph.sampleWorldGroundY(npc.x, npc.z)
                        npc.yawDeg = npc.homeYawDeg
                        npc.speedMps = 0f
                    }
                }
                NpcLunchState.NORMAL_DUTY -> Unit
            }
        }

        val currentSeated = occupiedSeatCount()
        if (currentSeated > peakSimultaneousSeatedCount) {
            peakSimultaneousSeatedCount = currentSeated
        }

        headingToCanteenCount = walkingCount
        queuingSoldierCount = queueCount
        diningSoldierCount = diningCount

        // === Part 7: Strict All-105 Synchronized Dining Timer ===
        if (synchronizedPrimaryDiningMode) {
            arrivedAtCanteenPrimaryCount = primaryArrivedAtRestaurant
            seatedPrimaryPersonnelCount = primarySeatedAtTable
            allPrimaryPersonnelArrived = primaryArrivedAtRestaurant >= expectedPrimaryPersonnelCount
            if (!synchronizedDiningCompleted) {
                allPrimaryPersonnelSeated = primarySeatedAtTable >= expectedPrimaryPersonnelCount
                if (allPrimaryPersonnelSeated) {
                    phase = LunchRoutinePhase.STAGE_C_DINING
                    // STRICT RULE: 3-minute dining timer increments ONLY while ALL 105 personnel are seated!
                    synchronizedDiningTimerSec += stepDt
                    if (synchronizedDiningTimerSec >= synchronizedDiningDurationSec) {
                        synchronizedDiningCompleted = true
                        phase = LunchRoutinePhase.STAGE_D_RETURN_TO_DUTY
                        for (npc in soldiers) {
                            if (npc.unitId.isPrimaryTeam && npc.lunchState == NpcLunchState.EATING_AT_TABLE) {
                                npc.lunchState = NpcLunchState.STANDING_UP
                                npc.routineActionTimer = 0f
                            }
                        }
                    }
                } else if (primaryArrivedAtRestaurant > 0 || queueCount > 0 || diningCount > 0) {
                    phase = LunchRoutinePhase.STAGE_B_SERVING_QUEUE
                }
            } else if (phase == LunchRoutinePhase.STAGE_D_RETURN_TO_DUTY && returningCount == 0) {
                finishLunchReturn(soldiers)
            }
            return
        }

        // Legacy 4-wave dining rotation when not in synchronized primary mode
        val shouldRunLunch = isLunchWindow && !isNightTime
        if (shouldRunLunch && phase != LunchRoutinePhase.STAGE_D_RETURN_TO_DUTY && activeDiningWaveIndex < TOTAL_DINING_WAVES) {
            if (diningCount > 0) {
                waveSeatedHoldSec += stepDt
            }
            val activeWaveUnits = unitsInWave(activeDiningWaveIndex)
            val waveMembers = soldiers.filter { it.unitId in activeWaveUnits && it.nightState == NpcNightState.DAYTIME_NORMAL }
            val anyWaveStillInboundOrEating = waveMembers.any {
                it.lunchState in setOf(
                    NpcLunchState.WALKING_TO_CANTEEN,
                    NpcLunchState.WAITING_AT_CANTEEN_DOOR,
                    NpcLunchState.ENTERING_CANTEEN,
                    NpcLunchState.QUEUING_AT_COUNTER,
                    NpcLunchState.RECEIVING_MEAL,
                    NpcLunchState.WALKING_TO_SEAT,
                    NpcLunchState.EATING_AT_TABLE
                )
            }
            val readyForNextWave = (!anyWaveStillInboundOrEating && occupiedSeatCount() <= 40) ||
                waveSeatedHoldSec >= 18.0f
            if (activeDiningWaveIndex < TOTAL_DINING_WAVES - 1 && readyForNextWave) {
                completedWaveIndices.add(activeDiningWaveIndex)
                unitWaveFinishedDining.add(activeDiningWaveIndex)
                activeDiningWaveIndex++
                waveElapsedSec = 0f
                waveSeatedHoldSec = 0f
                dispatchDiningWave(activeDiningWaveIndex, soldiers, colliders)
            }
        }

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

    private fun beginLunchTransition(soldiers: List<NpcSoldier>, colliders: List<AABB>) {
        phase = LunchRoutinePhase.STAGE_A_TO_CANTEEN
        phaseElapsedSec = 0f
        waveElapsedSec = 0f
        waveSeatedHoldSec = 0f
        activeDiningWaveIndex = 0
        peakSimultaneousSeatedCount = 0
        completedWaveIndices.clear()
        unitsServedToday.clear()
        unitWaveFinishedDining.clear()
        servingSlotOccupants.fill(null)
        servingWaitQueue.clear()
        for (seat in seatSlots) seat.occupantNpcId = null

        for (npc in soldiers) {
            npc.assignedCanteenSeat = null
            if (npc.lunchState != NpcLunchState.NORMAL_DUTY) {
                npc.lunchState = NpcLunchState.NORMAL_DUTY
                npc.routeQueue.clear()
            }
        }
        dispatchDiningWave(0, soldiers, colliders)
    }

    private fun dispatchDiningWave(waveIndex: Int, soldiers: List<NpcSoldier>, colliders: List<AABB>) {
        val waveUnits = unitsInWave(waveIndex)
        for (npc in soldiers) {
            if (npc.unitId !in waveUnits) continue
            if (npc.nightState != NpcNightState.DAYTIME_NORMAL) continue
            if (npc.formationState != NpcFormationState.NORMAL_DUTY) continue
            npc.hasActiveWeapon = false
            npc.assignedCanteenSeat = null
            npc.routeQueue.clear()
            val route = BaseNavigationGraph.computePedestrianRoute(npc.x, npc.z, CANTEEN_DOOR_X, CANTEEN_STAGING_Z, colliders)
            for (wp in route) npc.routeQueue.addLast(wp)
            npc.lunchState = NpcLunchState.WALKING_TO_CANTEEN
        }
    }

    private fun beginReturnToDuty(soldiers: List<NpcSoldier>, colliders: List<AABB>) {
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
                    npc.routeQueue.addLast(CANTEEN_DOOR_X to CANTEEN_STAGING_Z)
                    npc.lunchState = NpcLunchState.EXITING_CANTEEN
                }
                NpcLunchState.WALKING_TO_CANTEEN,
                NpcLunchState.WAITING_AT_CANTEEN_DOOR -> {
                    npc.routeQueue.clear()
                    for (wp in BaseNavigationGraph.computePedestrianRoute(npc.x, npc.z, npc.homeX, npc.homeZ, colliders)) {
                        npc.routeQueue.addLast(wp)
                    }
                    npc.lunchState = NpcLunchState.RETURNING_TO_POST
                }
                else -> Unit
            }
        }
    }

    private fun finishLunchReturn(soldiers: List<NpcSoldier>) {
        if (activeDiningWaveIndex in 0 until TOTAL_DINING_WAVES) {
            completedWaveIndices.add(activeDiningWaveIndex)
        }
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
        const val CANTEEN_CX = BuildingInteriorsBuilder.CANTEEN_CX // 108f
        const val CANTEEN_CZ = BuildingInteriorsBuilder.CANTEEN_CZ // 70f
        const val CANTEEN_DOOR_X = BuildingInteriorsBuilder.CANTEEN_CX // 108f
        const val CANTEEN_STAGING_Z = 56.8f
        const val CANTEEN_FLOOR_Y = 0.57f
        const val TOTAL_DINING_WAVES = 4
        const val WAVE_DINING_DURATION_SEC = 40.0f
        const val SYNCHRONIZED_DINING_DURATION_SEC = 180.0f // Exact 3 minutes (180 seconds) once all 105 are seated

        /**
         * Generates the exact 120 unique individual dining chairs inside expanded `base_canteen`
         * (`cx=108, cz=70, width=44, depth=22, yaw=180°` -> `wx = 108 - lx`, `wz = 70 - lz`),
         * matching [BuildingInteriorsBuilder.buildCanteenInterior] millimeter-for-millimeter.
         * Capacity (120 seats) strictly exceeds all 5 military squads simultaneously (105 personnel).
         */
        fun buildCanteenSeatCatalog(): List<CanteenSeatSlot> {
            val tableLocalXs = BuildingInteriorsBuilder.CANTEEN_TABLE_LOCAL_XS
            val tableLocalZs = BuildingInteriorsBuilder.CANTEEN_TABLE_LOCAL_ZS
            val list = ArrayList<CanteenSeatSlot>(tableLocalXs.size * tableLocalZs.size * 4)
            var idx = 0
            // Order seats from furthest rows & outer columns inward so early arrivals fill the back first without blocking aisles!
            val orderedZs = tableLocalZs.sortedArray() // [0.6, 4.1, 7.6] -> furthest from north door first!
            val orderedXs = tableLocalXs.sortedByDescending { kotlin.math.abs(it) }
            for (tz in orderedZs) {
                for (tx in orderedXs) {
                    val aisleLocalX = if (tx < 0f) -1.2f else 1.2f
                    val aisleWorldX = CANTEEN_CX - aisleLocalX
                    for (sideSign in floatArrayOf(-1f, 1f)) {
                        val seatLocalZ = tz + sideSign * 0.84f
                        val aisleLocalZ = tz + sideSign * 1.48f
                        val seatWorldZ = CANTEEN_CZ - seatLocalZ
                        val aisleWorldZ = CANTEEN_CZ - aisleLocalZ
                        val faceYaw = if (sideSign < 0f) 180f else 0f
                        for (seatXOff in floatArrayOf(-0.64f, 0.64f)) {
                            idx++
                            val seatWorldX = CANTEEN_CX - (tx + seatXOff)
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
