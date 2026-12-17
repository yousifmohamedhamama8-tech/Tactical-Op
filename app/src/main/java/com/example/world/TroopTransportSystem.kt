package com.example.world

import com.example.engine.AABB
import com.example.engine.HumanoidPose
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot

/**
 * Phase 09: Troop Transport System for Compatible Military Vehicles (APC-8 capacity 6, M-600 capacity 8).
 *
 * - Strictly enforces unique seat slot ownership (zero overlaps, zero duplicates, never exceeds capacity).
 * - Soldiers approach the actual rear ramp/tailgate entrance, step aboard, lock into interior bench slots
 *   aligned with the vehicle transform, ride cleanly wherever the vehicle drives, and dismount naturally
 *   behind the vehicle when commanded or upon reaching a destination stop.
 */
enum class PassengerTransportState {
    NONE,
    APPROACHING_ENTRANCE,
    BOARDING,
    SEATED,
    DISMOUNTING
}

data class TransportSeatSlot(
    val slotIndex: Int,
    val localX: Float,
    val localY: Float,
    val localZ: Float,
    val localFacingYawDeg: Float
)

class TroopTransportCoordinator {

    // vehicleId -> map(slotIndex -> soldierId)
    private val vehicleSeatAssignments = HashMap<String, LinkedHashMap<Int, String>>()
    // soldierId -> (vehicleId, slotIndex)
    private val soldierAssignments = HashMap<String, Pair<String, Int>>()

    private val targetPose = HumanoidPose()
    private val pushScratch = FloatArray(2)

    // Track smooth boarding transition progress [0..1] per soldier
    private val boardingProgress = HashMap<String, Float>()

    fun seatLayoutFor(category: VehicleCategory): List<TransportSeatSlot> = when (category) {
        VehicleCategory.PERSONNEL_CARRIER -> listOf(
            // Phase 10: 6 interior facing bench slots strictly inside APC-8 hull (head top 1.88m < 2.12m roof!)
            TransportSeatSlot(0, -0.76f, 0.54f, 0.15f, 90f),
            TransportSeatSlot(1, -0.76f, 0.54f, -0.75f, 90f),
            TransportSeatSlot(2, -0.76f, 0.54f, -1.65f, 90f),
            TransportSeatSlot(3, 0.76f, 0.54f, 0.15f, -90f),
            TransportSeatSlot(4, 0.76f, 0.54f, -0.75f, -90f),
            TransportSeatSlot(5, 0.76f, 0.54f, -1.65f, -90f)
        )
        VehicleCategory.TRANSPORT_TRUCK -> listOf(
            // Phase 10: 8 rear troop bench slots strictly inside M-600 cargo canopy (head top 2.14m < 2.86m hoops!)
            TransportSeatSlot(0, -0.78f, 0.78f, 0.05f, 90f),
            TransportSeatSlot(1, -0.78f, 0.78f, -0.85f, 90f),
            TransportSeatSlot(2, -0.78f, 0.78f, -1.75f, 90f),
            TransportSeatSlot(3, -0.78f, 0.78f, -2.65f, 90f),
            TransportSeatSlot(4, 0.78f, 0.78f, 0.05f, -90f),
            TransportSeatSlot(5, 0.78f, 0.78f, -0.85f, -90f),
            TransportSeatSlot(6, 0.78f, 0.78f, -1.75f, -90f),
            TransportSeatSlot(7, 0.78f, 0.78f, -2.65f, -90f)
        )
        else -> emptyList()
    }

    fun passengerCountFor(vehicleId: String): Int =
        vehicleSeatAssignments[vehicleId]?.size ?: 0

    fun totalBoardedTroops(): Int = soldierAssignments.size

    fun assignedVehicleIdFor(soldierId: String): String? = soldierAssignments[soldierId]?.first

    fun isTransportCompatible(vehicle: DrivableVehicle): Boolean = vehicle.category.passengerCapacity > 0

    /**
     * Boards up to [maxToBoard] eligible nearby soldiers into free unique slots of [vehicle].
     * Returns the number of soldiers newly assigned to board.
     */
    fun requestLoadNearbyTroops(
        vehicle: DrivableVehicle,
        soldiers: List<NpcSoldier>,
        searchRadius: Float = 42.0f,
        maxToBoard: Int = vehicle.category.passengerCapacity
    ): Int {
        val layout = seatLayoutFor(vehicle.category)
        if (layout.isEmpty()) return 0
        val seatMap = vehicleSeatAssignments.getOrPut(vehicle.id) { LinkedHashMap() }
        val freeSlots = layout.map { it.slotIndex }.filter { !seatMap.containsKey(it) }
        if (freeSlots.isEmpty()) return 0

        val candidates = soldiers
            .filter { npc ->
                npc.transportState == PassengerTransportState.NONE &&
                    npc.y < 1.0f &&
                    isEligiblePassengerRole(npc.role) &&
                    !soldierAssignments.containsKey(npc.id) &&
                    hypot(npc.x - vehicle.x, npc.z - vehicle.z) <= searchRadius
            }
            .sortedBy { hypot(it.x - vehicle.x, it.z - vehicle.z) }

        var boardedNow = 0
        for (slotIdx in freeSlots) {
            if (boardedNow >= maxToBoard || boardedNow >= candidates.size) break
            val npc = candidates[boardedNow]
            seatMap[slotIdx] = npc.id
            soldierAssignments[npc.id] = vehicle.id to slotIdx
            npc.transportState = PassengerTransportState.APPROACHING_ENTRANCE
            npc.assignedTransportVehicleId = vehicle.id
            npc.assignedTransportSeatSlot = slotIdx
            npc.formationState = NpcFormationState.NORMAL_DUTY
            boardedNow++
        }
        return boardedNow
    }

    /**
     * Safely dismounts all passengers assigned to [vehicle] via its rear entrance and releases their seat slots.
     * Returns the number of soldiers dismounted.
     */
    fun requestDismountTroops(vehicle: DrivableVehicle, soldiers: List<NpcSoldier>): Int {
        val seatMap = vehicleSeatAssignments[vehicle.id] ?: return 0
        if (seatMap.isEmpty()) return 0
        val byId = soldiers.associateBy { it.id }
        var dismounted = 0
        val entries = seatMap.entries.toList()
        for ((slotIdx, soldierId) in entries) {
            val npc = byId[soldierId]
            if (npc != null) {
                val spreadX = ((slotIdx % 3) - 1) * 1.15f
                val spreadZ = -(vehicle.category.halfLength + 1.85f + (slotIdx / 3) * 1.15f)
                val (wx, _, wz) = vehicle.localToWorld(spreadX, 0f, spreadZ)
                npc.x = wx
                npc.y = 0.05f
                npc.z = wz
                npc.yawDeg = (vehicle.yawDeg + 180f) % 360f
                npc.transportState = PassengerTransportState.NONE
                npc.assignedTransportVehicleId = null
                npc.assignedTransportSeatSlot = -1
                npc.state = NpcState.RETURNING
                npc.isCurrentlyMoving = false
                dismounted++
            }
            soldierAssignments.remove(soldierId)
        }
        seatMap.clear()
        return dismounted
    }

    fun update(
        dt: Float,
        worldTime: Float,
        vehicles: List<DrivableVehicle>,
        soldiers: List<NpcSoldier>,
        colliders: List<AABB>,
        doors: List<InteractiveDoor>
    ) {
        val clampedDt = dt.coerceIn(0f, 0.1f)
        val vehicleById = vehicles.associateBy { it.id }
        val soldierById = soldiers.associateBy { it.id }

        val toCleanup = ArrayList<String>()

        for ((soldierId, assignment) in soldierAssignments) {
            val (vehId, slotIdx) = assignment
            val veh = vehicleById[vehId]
            val npc = soldierById[soldierId]
            if (veh == null || npc == null) {
                toCleanup.add(soldierId)
                continue
            }
            val layout = seatLayoutFor(veh.category)
            val slot = layout.firstOrNull { it.slotIndex == slotIdx }
            if (slot == null) {
                toCleanup.add(soldierId)
                continue
            }

            when (npc.transportState) {
                PassengerTransportState.APPROACHING_ENTRANCE -> {
                    // Walk cleanly to the rear ramp/tailgate entrance of the transport vehicle
                    val (entX, _, entZ) = veh.localToWorld(0f, 0f, -(veh.category.halfLength + 1.35f))
                    val dx = entX - npc.x
                    val dz = entZ - npc.z
                    val dist = hypot(dx, dz)
                    if (dist < 1.05f) {
                        npc.transportState = PassengerTransportState.BOARDING
                    } else {
                        val speed = if (abs(veh.speedMps) > 1.0f) 3.4f else 2.5f
                        val nx = dx / dist
                        val nz = dz / dist
                        var nextX = npc.x + nx * speed * clampedDt
                        var nextZ = npc.z + nz * speed * clampedDt
                        for (box in colliders) {
                            if (box.maxY < 0.35f || box.minY > 1.8f) continue
                            if (box.pushOutCircleXZ(nextX, nextZ, 0.36f, pushScratch)) {
                                nextX = pushScratch[0]
                                nextZ = pushScratch[1]
                            }
                        }
                        for (door in doors) {
                            if (door.distanceTo(nextX, nextZ) < 3.4f && !door.isOpen) door.isOpen = true
                        }
                        npc.x = nextX
                        npc.z = nextZ
                        val desiredYaw = (atan2(nx.toDouble(), nz.toDouble()) * 180.0 / PI).toFloat()
                        npc.yawDeg = lerpAngle(npc.yawDeg, desiredYaw, 1f - exp(-8f * clampedDt))
                        npc.walkPhase += clampedDt * speed * 3.8f
                        npc.isCurrentlyMoving = true
                        HumanoidPose.setLocomotion(targetPose, npc.walkPhase, 0.60f, isSprinting = false, isCrouching = false, holdingWeapon = npc.carriesWeaponProp)
                        npc.pose.blendTowards(targetPose, 1f - exp(-10f * clampedDt))
                    }
                }

                PassengerTransportState.BOARDING -> {
                    // Phase 10: Smooth step-in boarding animation from rear ramp/tailgate to assigned interior bench
                    val p = ((boardingProgress[soldierId] ?: 0f) + clampedDt * 2.4f).coerceIn(0f, 1f)
                    boardingProgress[soldierId] = p
                    val ease = p * p * (3f - 2f * p)
                    val (entX, _, entZ) = veh.localToWorld(0f, 0.05f, -(veh.category.halfLength + 0.65f))
                    val (sx, sy, sz) = veh.localToWorld(slot.localX, slot.localY, slot.localZ)
                    npc.x = entX + (sx - entX) * ease
                    npc.y = 0.05f + (sy + veh.suspensionHeaveY - 0.05f) * ease
                    npc.z = entZ + (sz - entZ) * ease
                    npc.yawDeg = lerpAngle(npc.yawDeg, (veh.yawDeg + slot.localFacingYawDeg) % 360f, ease)
                    npc.isCurrentlyMoving = p < 0.9f
                    HumanoidPose.setVehicleTransition(targetPose, ease)
                    npc.pose.blendTowards(targetPose, 1f - exp(-12f * clampedDt))
                    if (p >= 1f) {
                        boardingProgress.remove(soldierId)
                        npc.transportState = PassengerTransportState.SEATED
                    }
                }

                PassengerTransportState.SEATED -> {
                    // Lock soldier cleanly inside vehicle compartment seat synced with chassis heave
                    val (sx, sy, sz) = veh.localToWorld(slot.localX, slot.localY, slot.localZ)
                    npc.x = sx
                    npc.y = sy + veh.suspensionHeaveY
                    npc.z = sz
                    npc.yawDeg = (veh.yawDeg + slot.localFacingYawDeg) % 360f
                    npc.isCurrentlyMoving = false
                    HumanoidPose.setSit(targetPose, worldTime, npc.phaseOffset, holdingWeapon = npc.carriesWeaponProp)
                    npc.pose.blendTowards(targetPose, 1f - exp(-10f * clampedDt))
                }

                PassengerTransportState.DISMOUNTING,
                PassengerTransportState.NONE -> {
                    boardingProgress.remove(soldierId)
                    toCleanup.add(soldierId)
                }
            }
        }

        for (sid in toCleanup) {
            val pair = soldierAssignments.remove(sid)
            if (pair != null) {
                vehicleSeatAssignments[pair.first]?.remove(pair.second)
            }
            soldierById[sid]?.let {
                it.transportState = PassengerTransportState.NONE
                it.assignedTransportVehicleId = null
                it.assignedTransportSeatSlot = -1
            }
        }
    }

    private fun isEligiblePassengerRole(role: NpcRole): Boolean = when (role) {
        NpcRole.BASE_PATROL,
        NpcRole.TRAIN_GROUP_A,
        NpcRole.TRAIN_GROUP_B,
        NpcRole.TRAIN_GROUP_C_RANGE,
        NpcRole.COURTYARD_RESTING,
        NpcRole.AIRFIELD_CREW_WAITING,
        NpcRole.TROOP_WAITING_SOLDIER,
        NpcRole.BASE_RUNNER -> true
        else -> false
    }

    private fun lerpAngle(from: Float, to: Float, alpha: Float): Float {
        var diff = ((to - from + 540f) % 360f) - 180f
        if (diff < -180f) diff += 360f
        return from + diff * alpha
    }
}
