package com.example.world

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Phase 10: Three Independent Persistent Military Logistics Fleets (5 vehicles each = 15 total;
 * 2 internal base vehicles + 3 external convoy vehicles per fleet) coordinated by one shared
 * LogisticsTrafficManager with exclusive parking slots, road-adherent routes, safe spacing,
 * real Main Gate checkpoint handshakes, and zero disappearing vehicles.
 *
 * All cargo is strictly administrative/fictional (food supplies, troop transport, sealed general equipment crates).
 */
enum class LogisticsFleetType(
    val code: String,
    val labelEn: String,
    val labelAr: String
) {
    SUPPLY_FOOD("SUP", "Supply & Food Fleet", "أسطول التموين والغذاء"),
    SOLDIER_TRANSPORT("TRP", "Soldier Transport Fleet", "أسطول نقل الجنود"),
    EQUIPMENT_SUPPLY("EQP", "Equipment & Cargo Fleet", "أسطول المعدات والإمداد")
}

enum class LogisticsVehicleRole {
    INTERNAL,
    EXTERNAL
}

enum class LogisticsVehicleState {
    ARRIVING,
    CHECKPOINT,
    APPROACHING,
    PARKED,
    WAITING,
    LOADING_UNLOADING,
    READY,
    DEPARTING,
    EXITING
}

data class WaypointXZ(val x: Float, val z: Float)

data class ParkingSlotDef(
    val slotId: String,
    val fleet: LogisticsFleetType,
    val isLoadingBay: Boolean,
    val x: Float,
    val z: Float,
    val parkYawDeg: Float
)

class LogisticsVehicle(
    val id: String,
    val fleet: LogisticsFleetType,
    val role: LogisticsVehicleRole,
    val renderCategory: VehicleCategory,
    var x: Float,
    var z: Float,
    var yawDeg: Float
) {
    @Volatile var state: LogisticsVehicleState = LogisticsVehicleState.WAITING
    @Volatile var speedMps: Float = 0f
    @Volatile var wheelSpinDeg: Float = 0f
    @Volatile var stateTimerSec: Float = 0f
    @Volatile var assignedSlotId: String? = null
    @Volatile var passengerCount: Int = 0
    @Volatile var cargoLoadFraction: Float = 1f // 0..1 visual loading/unloading animation progress
    @Volatile var tripsCompleted: Int = 0

    internal val activeRoute = ArrayList<WaypointXZ>()
    internal var routeIndex: Int = 0
    internal var internalDestIndex: Int = 0

    fun currentTarget(): WaypointXZ? = activeRoute.getOrNull(routeIndex)

    fun setRoute(waypoints: List<WaypointXZ>) {
        activeRoute.clear()
        activeRoute.addAll(waypoints)
        routeIndex = 0
    }
}

/**
 * Shared Logistics Traffic Manager governing all 15 persistent vehicles across 3 independent fleets.
 * Guarantees:
 * - Every vehicle has a unique persistent ID and NEVER disappears after checkpoint or exit.
 * - Exclusive parking/loading slot ownership (zero double-occupancy).
 * - Smooth road-following navigation, headway spacing & collision avoidance against all other vehicles.
 * - Coordinated swap between Waiting Bays and Loading/Unloading Bays.
 */
class LogisticsTrafficManager {

    val vehicles = ArrayList<LogisticsVehicle>(15)
    private val slotOccupancy = HashMap<String, String>() // slotId -> vehicleId
    private val allSlots = ArrayList<ParkingSlotDef>()

    @Volatile var totalDeliveriesCompleted: Int = 0
        private set

    @Volatile var anyLoadingActivityNearPlayer: Boolean = false
        private set

    init {
        initializeSlotsAndFleets()
    }

    fun reset() {
        slotOccupancy.clear()
        totalDeliveriesCompleted = 0
        initializeSlotsAndFleets()
    }

    private fun initializeSlotsAndFleets() {
        vehicles.clear()
        allSlots.clear()
        slotOccupancy.clear()

        // --- EXCLUSIVE LOADING & WAITING SLOTS FOR ALL 3 FLEETS (Zero overlaps!) ---
        // A. Supply & Food Storage Complex (beside Hospital & Canteen)
        allSlots.add(ParkingSlotDef("sup_load_1", LogisticsFleetType.SUPPLY_FOOD, true, 30.0f, 61.5f, 180f))
        allSlots.add(ParkingSlotDef("sup_load_2", LogisticsFleetType.SUPPLY_FOOD, true, 38.0f, 61.5f, 180f))
        allSlots.add(ParkingSlotDef("sup_wait_1", LogisticsFleetType.SUPPLY_FOOD, false, 25.0f, 91.0f, 0f))
        allSlots.add(ParkingSlotDef("sup_wait_2", LogisticsFleetType.SUPPLY_FOOD, false, 33.0f, 91.0f, 0f))
        allSlots.add(ParkingSlotDef("sup_wait_3", LogisticsFleetType.SUPPLY_FOOD, false, 41.0f, 91.0f, 0f))

        // B. Soldier Transport Depot (West of Parade / East of Barracks along South Cross Ave)
        allSlots.add(ParkingSlotDef("trp_load_1", LogisticsFleetType.SOLDIER_TRANSPORT, true, -20.0f, 34.0f, 90f))
        allSlots.add(ParkingSlotDef("trp_load_2", LogisticsFleetType.SOLDIER_TRANSPORT, true, -28.0f, 34.0f, 90f))
        allSlots.add(ParkingSlotDef("trp_wait_1", LogisticsFleetType.SOLDIER_TRANSPORT, false, -58.0f, 36.0f, 90f))
        allSlots.add(ParkingSlotDef("trp_wait_2", LogisticsFleetType.SOLDIER_TRANSPORT, false, -72.0f, 36.0f, 90f))
        allSlots.add(ParkingSlotDef("trp_wait_3", LogisticsFleetType.SOLDIER_TRANSPORT, false, -86.0f, 36.0f, 90f))

        // C. Equipment & General Cargo Dock (South-East Motor Pool open lanes)
        allSlots.add(ParkingSlotDef("eqp_load_1", LogisticsFleetType.EQUIPMENT_SUPPLY, true, 56.0f, 36.0f, 0f))
        allSlots.add(ParkingSlotDef("eqp_load_2", LogisticsFleetType.EQUIPMENT_SUPPLY, true, 64.0f, 36.0f, 0f))
        allSlots.add(ParkingSlotDef("eqp_wait_1", LogisticsFleetType.EQUIPMENT_SUPPLY, false, 123.5f, 34.0f, 180f))
        allSlots.add(ParkingSlotDef("eqp_wait_2", LogisticsFleetType.EQUIPMENT_SUPPLY, false, 123.5f, 20.0f, 180f))
        allSlots.add(ParkingSlotDef("eqp_wait_3", LogisticsFleetType.EQUIPMENT_SUPPLY, false, 123.5f, 6.0f, 180f))

        // === FLEET A: SUPPLY & FOOD TRANSPORT (2 Internal + 3 External = 5 persistent vehicles) ===
        spawnFleetVehicle("log_sup_int_1", LogisticsFleetType.SUPPLY_FOOD, LogisticsVehicleRole.INTERNAL, VehicleCategory.TRANSPORT_TRUCK, "sup_load_1", LogisticsVehicleState.LOADING_UNLOADING, 4.0f)
        spawnFleetVehicle("log_sup_int_2", LogisticsFleetType.SUPPLY_FOOD, LogisticsVehicleRole.INTERNAL, VehicleCategory.SUPPORT_VAN, "sup_load_2", LogisticsVehicleState.READY, 1.5f)
        spawnFleetVehicle("log_sup_ext_1", LogisticsFleetType.SUPPLY_FOOD, LogisticsVehicleRole.EXTERNAL, VehicleCategory.TRANSPORT_TRUCK, "sup_wait_1", LogisticsVehicleState.WAITING, 3.0f)
        spawnExternalArriving("log_sup_ext_2", LogisticsFleetType.SUPPLY_FOOD, VehicleCategory.HEAVY_HAULER, startZ = 196.0f)
        spawnExternalArriving("log_sup_ext_3", LogisticsFleetType.SUPPLY_FOOD, VehicleCategory.TRANSPORT_TRUCK, startZ = 258.0f)

        // === FLEET B: SOLDIER TRANSPORT FLEET (2 Internal + 3 External = 5 persistent vehicles) ===
        spawnFleetVehicle("log_trp_int_1", LogisticsFleetType.SOLDIER_TRANSPORT, LogisticsVehicleRole.INTERNAL, VehicleCategory.PERSONNEL_CARRIER, "trp_load_1", LogisticsVehicleState.LOADING_UNLOADING, 5.0f, passengers = 6)
        spawnFleetVehicle("log_trp_int_2", LogisticsFleetType.SOLDIER_TRANSPORT, LogisticsVehicleRole.INTERNAL, VehicleCategory.TRANSPORT_TRUCK, "trp_load_2", LogisticsVehicleState.READY, 2.0f, passengers = 8)
        spawnFleetVehicle("log_trp_ext_1", LogisticsFleetType.SOLDIER_TRANSPORT, LogisticsVehicleRole.EXTERNAL, VehicleCategory.TRANSPORT_TRUCK, "trp_wait_1", LogisticsVehicleState.WAITING, 4.0f, passengers = 8)
        spawnExternalArriving("log_trp_ext_2", LogisticsFleetType.SOLDIER_TRANSPORT, VehicleCategory.PERSONNEL_CARRIER, startZ = 218.0f, passengers = 6)
        spawnExternalArriving("log_trp_ext_3", LogisticsFleetType.SOLDIER_TRANSPORT, VehicleCategory.TRANSPORT_TRUCK, startZ = 278.0f, passengers = 8)

        // === FLEET C: EQUIPMENT & GENERAL SUPPLY FLEET (2 Internal + 3 External = 5 persistent vehicles) ===
        spawnFleetVehicle("log_eqp_int_1", LogisticsFleetType.EQUIPMENT_SUPPLY, LogisticsVehicleRole.INTERNAL, VehicleCategory.HEAVY_HAULER, "eqp_load_1", LogisticsVehicleState.LOADING_UNLOADING, 4.5f)
        spawnFleetVehicle("log_eqp_int_2", LogisticsFleetType.EQUIPMENT_SUPPLY, LogisticsVehicleRole.INTERNAL, VehicleCategory.MAINTENANCE_TRUCK, "eqp_load_2", LogisticsVehicleState.READY, 2.5f)
        spawnFleetVehicle("log_eqp_ext_1", LogisticsFleetType.EQUIPMENT_SUPPLY, LogisticsVehicleRole.EXTERNAL, VehicleCategory.HEAVY_HAULER, "eqp_wait_1", LogisticsVehicleState.WAITING, 3.5f)
        spawnExternalArriving("log_eqp_ext_2", LogisticsFleetType.EQUIPMENT_SUPPLY, VehicleCategory.MAINTENANCE_TRUCK, startZ = 238.0f)
        spawnExternalArriving("log_eqp_ext_3", LogisticsFleetType.EQUIPMENT_SUPPLY, VehicleCategory.HEAVY_HAULER, startZ = 296.0f)
    }

    private fun spawnFleetVehicle(
        id: String,
        fleet: LogisticsFleetType,
        role: LogisticsVehicleRole,
        cat: VehicleCategory,
        slotId: String,
        initialState: LogisticsVehicleState,
        timer: Float,
        passengers: Int = 0
    ) {
        val slot = allSlots.first { it.slotId == slotId }
        val v = LogisticsVehicle(id, fleet, role, cat, slot.x, slot.z, slot.parkYawDeg).apply {
            state = initialState
            stateTimerSec = timer
            assignedSlotId = slotId
            passengerCount = passengers
        }
        slotOccupancy[slotId] = id
        vehicles.add(v)
    }

    private fun spawnExternalArriving(
        id: String,
        fleet: LogisticsFleetType,
        cat: VehicleCategory,
        startZ: Float,
        passengers: Int = 0
    ) {
        val v = LogisticsVehicle(
            id = id,
            fleet = fleet,
            role = LogisticsVehicleRole.EXTERNAL,
            renderCategory = cat,
            x = GateTrafficAndInspectionSystem.ENTRY_LANE_X,
            z = startZ,
            yawDeg = 180f
        ).apply {
            state = LogisticsVehicleState.ARRIVING
            passengerCount = passengers
            setRoute(listOf(WaypointXZ(GateTrafficAndInspectionSystem.ENTRY_LANE_X, GateTrafficAndInspectionSystem.ENTRY_STOP_Z + 1.5f)))
        }
        vehicles.add(v)
    }

    fun fleetCount(type: LogisticsFleetType): Int = vehicles.count { it.fleet == type }

    fun activeMovingCount(type: LogisticsFleetType): Int = vehicles.count {
        it.fleet == type && (it.speedMps > 0.2f || it.state == LogisticsVehicleState.LOADING_UNLOADING)
    }

    fun hasVehicleNearEntryGate(): Boolean = vehicles.any {
        it.role == LogisticsVehicleRole.EXTERNAL &&
            abs(it.x - GateTrafficAndInspectionSystem.ENTRY_LANE_X) < 3.5f &&
            it.z in 110f..136f &&
            (it.state == LogisticsVehicleState.APPROACHING || it.state == LogisticsVehicleState.CHECKPOINT)
    }

    fun hasVehicleNearExitGate(): Boolean = vehicles.any {
        it.role == LogisticsVehicleRole.EXTERNAL &&
            abs(it.x - GateTrafficAndInspectionSystem.EXIT_LANE_X) < 3.5f &&
            it.z in 108f..136f &&
            (it.state == LogisticsVehicleState.DEPARTING || it.state == LogisticsVehicleState.EXITING)
    }

    /**
     * Checks whether any two logistics vehicles currently claim the exact same parking/loading slot (must always be false!).
     */
    fun hasAnySlotConflict(): Boolean {
        val seen = HashSet<String>()
        for (v in vehicles) {
            val s = v.assignedSlotId ?: continue
            if (!seen.add(s)) return true
        }
        return false
    }

    fun update(
        dt: Float,
        playerX: Float,
        playerZ: Float,
        playerVehicles: List<DrivableVehicle>
    ) {
        val clampedDt = dt.coerceIn(0f, 0.1f)
        var loadingNearPlayer = false

        for (veh in vehicles) {
            when (veh.state) {
                LogisticsVehicleState.ARRIVING -> {
                    val arrived = advanceAlongRoute(veh, clampedDt, maxSpeed = 8.4f, playerVehicles = playerVehicles)
                    if (arrived) {
                        veh.speedMps = 0f
                        veh.state = LogisticsVehicleState.CHECKPOINT
                        veh.stateTimerSec = 2.6f // Realistic checkpoint verification stop
                    }
                }

                LogisticsVehicleState.CHECKPOINT -> {
                    veh.speedMps = 0f
                    veh.stateTimerSec -= clampedDt
                    if (veh.stateTimerSec <= 0f) {
                        // Claim either a free loading bay or waiting bay for this fleet before entering base!
                        val claimed = claimBestSlotForExternal(veh)
                        if (claimed != null) {
                            veh.setRoute(buildGateToSlotRoute(claimed))
                            veh.state = LogisticsVehicleState.APPROACHING
                        } else {
                            veh.stateTimerSec = 1.5f // Hold briefly until a waiting bay opens
                        }
                    }
                }

                LogisticsVehicleState.APPROACHING -> {
                    val arrived = advanceAlongRoute(veh, clampedDt, maxSpeed = 7.2f, playerVehicles = playerVehicles)
                    if (arrived) {
                        veh.speedMps = 0f
                        val slot = allSlots.firstOrNull { it.slotId == veh.assignedSlotId }
                        if (slot != null) {
                            veh.yawDeg = slot.parkYawDeg
                            veh.state = LogisticsVehicleState.PARKED
                            veh.stateTimerSec = 1.1f
                        } else {
                            // Internal vehicle arrived at remote base destination drop-off point
                            veh.state = LogisticsVehicleState.LOADING_UNLOADING
                            veh.stateTimerSec = 5.2f
                        }
                    }
                }

                LogisticsVehicleState.PARKED -> {
                    veh.speedMps = 0f
                    veh.stateTimerSec -= clampedDt
                    if (veh.stateTimerSec <= 0f) {
                        val slot = allSlots.firstOrNull { it.slotId == veh.assignedSlotId }
                        if (slot != null && slot.isLoadingBay) {
                            veh.state = LogisticsVehicleState.LOADING_UNLOADING
                            veh.stateTimerSec = 6.0f
                        } else {
                            veh.state = LogisticsVehicleState.WAITING
                            veh.stateTimerSec = 3.5f
                        }
                    }
                }

                LogisticsVehicleState.WAITING -> {
                    veh.speedMps = 0f
                    veh.stateTimerSec -= clampedDt
                    if (veh.stateTimerSec <= 0f) {
                        // Coordinated swap: check if a Loading Bay for our fleet is now free!
                        val freeLoadBay = claimFreeSlot(veh, isLoadingBay = true)
                        if (freeLoadBay != null) {
                            releaseSlot(veh)
                            assignSlot(veh, freeLoadBay.slotId)
                            veh.setRoute(buildSlotToSlotRoute(veh.x, veh.z, freeLoadBay))
                            veh.state = LogisticsVehicleState.APPROACHING
                        } else {
                            veh.stateTimerSec = 1.8f
                        }
                    }
                }

                LogisticsVehicleState.LOADING_UNLOADING -> {
                    veh.speedMps = 0f
                    veh.stateTimerSec -= clampedDt
                    val frac = (1f - (veh.stateTimerSec / 6.0f)).coerceIn(0f, 1f)
                    veh.cargoLoadFraction = frac
                    if (veh.fleet == LogisticsFleetType.SOLDIER_TRANSPORT) {
                        val cap = if (veh.renderCategory == VehicleCategory.PERSONNEL_CARRIER) 6 else 8
                        veh.passengerCount = if (veh.role == LogisticsVehicleRole.EXTERNAL) {
                            ((1f - frac) * cap).toInt()
                        } else {
                            (frac * cap).toInt()
                        }
                    }
                    if (hypot(veh.x - playerX, veh.z - playerZ) < 26f) {
                        loadingNearPlayer = true
                    }
                    if (veh.stateTimerSec <= 0f) {
                        veh.tripsCompleted++
                        totalDeliveriesCompleted++
                        veh.state = LogisticsVehicleState.READY
                        veh.stateTimerSec = 1.4f
                    }
                }

                LogisticsVehicleState.READY -> {
                    veh.speedMps = 0f
                    veh.stateTimerSec -= clampedDt
                    if (veh.stateTimerSec <= 0f) {
                        if (veh.role == LogisticsVehicleRole.EXTERNAL) {
                            // Depart back out Main Gate Exit lane cleanly
                            val startX = veh.x
                            val startZ = veh.z
                            releaseSlot(veh)
                            veh.setRoute(buildSlotToGateExitRoute(veh.fleet, startX, startZ))
                            veh.state = LogisticsVehicleState.DEPARTING
                        } else {
                            // Internal vehicle alternates between Home Loading Bay and Base Supply Destination
                            if (veh.assignedSlotId != null) {
                                val startX = veh.x
                                val startZ = veh.z
                                releaseSlot(veh)
                                veh.internalDestIndex = (veh.internalDestIndex + 1) % 2
                                veh.setRoute(buildInternalOutboundRoute(veh.fleet, startX, startZ, veh.internalDestIndex))
                                veh.state = LogisticsVehicleState.APPROACHING
                            } else {
                                // Return from base delivery point back to free home loading bay (or waiting bay)
                                val homeBay = claimFreeSlot(veh, isLoadingBay = true) ?: claimFreeSlot(veh, isLoadingBay = false)
                                if (homeBay != null) {
                                    assignSlot(veh, homeBay.slotId)
                                    veh.setRoute(buildInternalReturnRoute(veh.x, veh.z, homeBay))
                                    veh.state = LogisticsVehicleState.APPROACHING
                                } else {
                                    veh.stateTimerSec = 2.0f
                                }
                            }
                        }
                    }
                }

                LogisticsVehicleState.DEPARTING -> {
                    val arrivedGate = advanceAlongRoute(veh, clampedDt, maxSpeed = 7.4f, playerVehicles = playerVehicles)
                    if (arrivedGate) {
                        // Proceed smoothly out onto the desert highway turnaround & return (NEVER disappearing!)
                        veh.setRoute(
                            listOf(
                                WaypointXZ(GateTrafficAndInspectionSystem.EXIT_LANE_X, 276f),
                                WaypointXZ(GateTrafficAndInspectionSystem.ENTRY_LANE_X, 276f),
                                WaypointXZ(GateTrafficAndInspectionSystem.ENTRY_LANE_X, GateTrafficAndInspectionSystem.ENTRY_STOP_Z + 1.5f)
                            )
                        )
                        veh.state = LogisticsVehicleState.EXITING
                    }
                }

                LogisticsVehicleState.EXITING -> {
                    val returnedToGate = advanceAlongRoute(veh, clampedDt, maxSpeed = 9.2f, playerVehicles = playerVehicles)
                    if (returnedToGate) {
                        veh.speedMps = 0f
                        veh.cargoLoadFraction = 1f
                        if (veh.fleet == LogisticsFleetType.SOLDIER_TRANSPORT) {
                            veh.passengerCount = if (veh.renderCategory == VehicleCategory.PERSONNEL_CARRIER) 6 else 8
                        }
                        veh.state = LogisticsVehicleState.CHECKPOINT
                        veh.stateTimerSec = 2.6f
                    }
                }
            }
        }

        anyLoadingActivityNearPlayer = loadingNearPlayer
    }

    private fun advanceAlongRoute(
        veh: LogisticsVehicle,
        dt: Float,
        maxSpeed: Float,
        playerVehicles: List<DrivableVehicle>
    ): Boolean {
        val wp = veh.currentTarget() ?: return true
        val dx = wp.x - veh.x
        val dz = wp.z - veh.z
        val dist = hypot(dx, dz)
        if (dist < 1.15f) {
            veh.routeIndex++
            return veh.routeIndex >= veh.activeRoute.size
        }

        val nx = dx / dist
        val nz = dz / dist
        val desiredYaw = (atan2(nx.toDouble(), nz.toDouble()) * 180.0 / PI).toFloat()

        // Safe headway collision avoidance against ALL other logistics vehicles & drivable vehicles
        var speedCap = maxSpeed
        if (dist < 6.0f && veh.routeIndex == veh.activeRoute.lastIndex) {
            speedCap = (maxSpeed * (dist / 6.0f)).coerceAtLeast(1.8f)
        }

        for (other in vehicles) {
            if (other === veh) continue
            val odx = other.x - veh.x
            val odz = other.z - veh.z
            val od = hypot(odx, odz)
            if (od < 11.5f && od > 0.01f) {
                val forwardDot = (odx * nx + odz * nz) / od
                val lateralDist = abs(odx * (-nz) + odz * nx)
                if (forwardDot > 0.45f && lateralDist < 3.6f) {
                    if (od < 8.4f) {
                        speedCap = 0f
                        break
                    } else {
                        speedCap = speedCap.coerceAtMost(maxSpeed * ((od - 8.4f) / 3.1f))
                    }
                }
            }
        }
        if (speedCap > 0.1f) {
            for (pv in playerVehicles) {
                val pdx = pv.x - veh.x
                val pdz = pv.z - veh.z
                val pd = hypot(pdx, pdz)
                if (pd < 10.5f && pd > 0.01f) {
                    val forwardDot = (pdx * nx + pdz * nz) / pd
                    val lateralDist = abs(pdx * (-nz) + pdz * nx)
                    if (forwardDot > 0.4f && lateralDist < 3.8f) {
                        speedCap = if (pd < 7.8f) 0f else speedCap.coerceAtMost(2.2f)
                    }
                }
            }
        }

        val accelRate = if (speedCap < veh.speedMps) 7.5f else 3.8f
        veh.speedMps += (speedCap - veh.speedMps) * (1f - exp(-accelRate * dt))
        if (veh.speedMps < 0.05f) veh.speedMps = 0f

        veh.x += nx * veh.speedMps * dt
        veh.z += nz * veh.speedMps * dt
        veh.yawDeg = lerpAngle(veh.yawDeg, desiredYaw, 1f - exp(-6.0f * dt))
        val circ = (2.0 * PI * veh.renderCategory.wheelRadius).toFloat().coerceAtLeast(1f)
        veh.wheelSpinDeg = (veh.wheelSpinDeg + (veh.speedMps * dt / circ) * 360f) % 360f
        return false
    }

    private fun claimBestSlotForExternal(veh: LogisticsVehicle): ParkingSlotDef? {
        // Prefer waiting bay first so external trucks form an organized staging & swap queue,
        // or move straight to a loading bay if waiting bays are full.
        val slot = claimFreeSlot(veh, isLoadingBay = false) ?: claimFreeSlot(veh, isLoadingBay = true) ?: return null
        assignSlot(veh, slot.slotId)
        return slot
    }

    private fun claimFreeSlot(veh: LogisticsVehicle, isLoadingBay: Boolean): ParkingSlotDef? =
        allSlots.firstOrNull {
            it.fleet == veh.fleet &&
                it.isLoadingBay == isLoadingBay &&
                !slotOccupancy.containsKey(it.slotId)
        }

    private fun assignSlot(veh: LogisticsVehicle, slotId: String) {
        slotOccupancy[slotId] = veh.id
        veh.assignedSlotId = slotId
    }

    private fun releaseSlot(veh: LogisticsVehicle) {
        val current = veh.assignedSlotId ?: return
        if (slotOccupancy[current] == veh.id) {
            slotOccupancy.remove(current)
        }
        veh.assignedSlotId = null
    }

    private fun buildGateToSlotRoute(slot: ParkingSlotDef): List<WaypointXZ> {
        val list = ArrayList<WaypointXZ>()
        // Drive North through Main Gate (+4.2 lane) to South Cross Avenue (Z = 48)
        list.add(WaypointXZ(GateTrafficAndInspectionSystem.ENTRY_LANE_X, 96f))
        list.add(WaypointXZ(GateTrafficAndInspectionSystem.ENTRY_LANE_X, 49.8f))
        when (slot.fleet) {
            LogisticsFleetType.SUPPLY_FOOD -> {
                if (slot.isLoadingBay) {
                    list.add(WaypointXZ(slot.x, 49.8f))
                    list.add(WaypointXZ(slot.x, slot.z))
                } else {
                    // Use Supply Storage East service spur (X = 46) down to South waiting loop (Z = 98)
                    list.add(WaypointXZ(46.0f, 49.8f))
                    list.add(WaypointXZ(46.0f, 97.5f))
                    list.add(WaypointXZ(slot.x, 97.5f))
                    list.add(WaypointXZ(slot.x, slot.z))
                }
            }
            LogisticsFleetType.SOLDIER_TRANSPORT -> {
                list.add(WaypointXZ(slot.x, 49.8f))
                list.add(WaypointXZ(slot.x, slot.z))
            }
            LogisticsFleetType.EQUIPMENT_SUPPLY -> {
                if (slot.isLoadingBay) {
                    list.add(WaypointXZ(slot.x, 49.8f))
                    list.add(WaypointXZ(slot.x, slot.z))
                } else {
                    list.add(WaypointXZ(129.0f, 49.8f))
                    list.add(WaypointXZ(129.0f, slot.z))
                    list.add(WaypointXZ(slot.x, slot.z))
                }
            }
        }
        return list
    }

    private fun buildSlotToSlotRoute(fromX: Float, fromZ: Float, dest: ParkingSlotDef): List<WaypointXZ> {
        val list = ArrayList<WaypointXZ>()
        when (dest.fleet) {
            LogisticsFleetType.SUPPLY_FOOD -> {
                // Exit south waiting bay via West spur (X = 21) -> South Cross Ave -> Loading bay
                list.add(WaypointXZ(fromX, 97.5f))
                list.add(WaypointXZ(21.0f, 97.5f))
                list.add(WaypointXZ(21.0f, 49.8f))
                list.add(WaypointXZ(dest.x, 49.8f))
                list.add(WaypointXZ(dest.x, dest.z))
            }
            LogisticsFleetType.SOLDIER_TRANSPORT -> {
                list.add(WaypointXZ(fromX, 46.2f))
                list.add(WaypointXZ(dest.x, 46.2f))
                list.add(WaypointXZ(dest.x, dest.z))
            }
            LogisticsFleetType.EQUIPMENT_SUPPLY -> {
                list.add(WaypointXZ(129.0f, fromZ))
                list.add(WaypointXZ(129.0f, 46.2f))
                list.add(WaypointXZ(dest.x, 46.2f))
                list.add(WaypointXZ(dest.x, dest.z))
            }
        }
        return list
    }

    private fun buildSlotToGateExitRoute(fleet: LogisticsFleetType, fromX: Float, fromZ: Float): List<WaypointXZ> {
        val list = ArrayList<WaypointXZ>()
        when (fleet) {
            LogisticsFleetType.SUPPLY_FOOD -> {
                list.add(WaypointXZ(fromX, 46.2f))
            }
            LogisticsFleetType.SOLDIER_TRANSPORT -> {
                list.add(WaypointXZ(fromX, 46.2f))
            }
            LogisticsFleetType.EQUIPMENT_SUPPLY -> {
                list.add(WaypointXZ(fromX, 46.2f))
            }
        }
        list.add(WaypointXZ(GateTrafficAndInspectionSystem.EXIT_LANE_X, 46.2f))
        list.add(WaypointXZ(GateTrafficAndInspectionSystem.EXIT_LANE_X, 98.0f))
        list.add(WaypointXZ(GateTrafficAndInspectionSystem.EXIT_LANE_X, GateTrafficAndInspectionSystem.EXIT_STOP_Z))
        return list
    }

    private fun buildInternalOutboundRoute(
        fleet: LogisticsFleetType,
        fromX: Float,
        fromZ: Float,
        destIdx: Int
    ): List<WaypointXZ> = when (fleet) {
        LogisticsFleetType.SUPPLY_FOOD -> if (destIdx == 0) {
            // Supply Storage -> Base Canteen Kitchen Delivery Apron (102, 54)
            listOf(WaypointXZ(fromX, 49.8f), WaypointXZ(102f, 49.8f), WaypointXZ(102f, 54.5f))
        } else {
            // Supply Storage -> Medical Clinic Delivery Bay (64, 54)
            listOf(WaypointXZ(fromX, 49.8f), WaypointXZ(64f, 49.8f), WaypointXZ(64f, 54.5f))
        }
        LogisticsFleetType.SOLDIER_TRANSPORT -> if (destIdx == 0) {
            // Troop Depot -> Training Area Drop-off (-78, 52)
            listOf(WaypointXZ(fromX, 46.2f), WaypointXZ(-78f, 46.2f), WaypointXZ(-78f, 52.5f))
        } else {
            // Troop Depot -> East Airfield Apron Access (132, 48)
            listOf(WaypointXZ(fromX, 49.8f), WaypointXZ(132f, 49.8f))
        }
        LogisticsFleetType.EQUIPMENT_SUPPLY -> if (destIdx == 0) {
            // Equipment Dock -> North Cross Ave HQ / Air Defense Support Point (-26, -44)
            listOf(WaypointXZ(fromX, 46.2f), WaypointXZ(44f, 46.2f), WaypointXZ(44f, -44f), WaypointXZ(-26f, -44f))
        } else {
            // Equipment Dock -> East Airfield Support Apron (158, 48)
            listOf(WaypointXZ(fromX, 49.8f), WaypointXZ(158f, 49.8f))
        }
    }

    private fun buildInternalReturnRoute(fromX: Float, fromZ: Float, dest: ParkingSlotDef): List<WaypointXZ> {
        val list = ArrayList<WaypointXZ>()
        if (fromZ < -20f) {
            list.add(WaypointXZ(44f, -44f))
            list.add(WaypointXZ(44f, 46.2f))
        } else {
            list.add(WaypointXZ(fromX, 46.2f))
        }
        list.add(WaypointXZ(dest.x, 46.2f))
        list.add(WaypointXZ(dest.x, dest.z))
        return list
    }

    private fun lerpAngle(from: Float, to: Float, alpha: Float): Float {
        var diff = ((to - from + 540f) % 360f) - 180f
        if (diff < -180f) diff += 360f
        return from + diff * alpha
    }
}
