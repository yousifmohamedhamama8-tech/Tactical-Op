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
enum class LogisticsWarehouseId(val labelEn: String, val labelAr: String) {
    GENERAL_SUPPLIES("General Supplies Warehouse", "مستودع الإمدادات العامة"),
    MILITARY_STORES("Military Stores Warehouse", "مستودع المخازن العسكرية"),
    TROOP_TRANSPORT_DEPOT("Soldier Transport Depot", "محطة نقل الجنود")
}

enum class LogisticsFleetType(
    val code: String,
    val labelEn: String,
    val labelAr: String
) {
    SUPPLY_FOOD("SUP", "General Supplies Fleet", "أسطول الإمدادات العامة"),
    SOLDIER_TRANSPORT("TRP", "Soldier Transport Fleet", "أسطول نقل الجنود"),
    EQUIPMENT_SUPPLY("EQP", "Military Stores Fleet", "أسطول المخازن العسكرية");

    fun assignedWarehouse(): LogisticsWarehouseId = when (this) {
        SUPPLY_FOOD -> LogisticsWarehouseId.GENERAL_SUPPLIES
        EQUIPMENT_SUPPLY -> LogisticsWarehouseId.MILITARY_STORES
        SOLDIER_TRANSPORT -> LogisticsWarehouseId.TROOP_TRANSPORT_DEPOT
    }
}

enum class LogisticsVehicleRole {
    INTERNAL,
    EXTERNAL
}

enum class LogisticsVehicleState {
    ARRIVING,
    CHECKPOINT,
    APPROACHING,
    REVERSING_INTO_BAY,
    PARKED,
    WAITING,
    LOADING_UNLOADING,
    READY,
    DEPARTING,
    EXITING
}

enum class TrafficStopReason {
    NONE,
    CHECKPOINT,
    VEHICLE_AHEAD,
    INTERSECTION_YIELD,
    PLAYER_YIELD,
    WAITING_BAY,
    LOADING_OPS
}

data class WaypointXZ(val x: Float, val z: Float)

data class ParkingSlotDef(
    val slotId: String,
    val fleet: LogisticsFleetType,
    val isLoadingBay: Boolean,
    val x: Float,
    val z: Float,
    val parkYawDeg: Float,
    val warehouseId: LogisticsWarehouseId = fleet.assignedWarehouse()
)

class LogisticsVehicle(
    val id: String,
    val fleet: LogisticsFleetType,
    val role: LogisticsVehicleRole,
    val renderCategory: VehicleCategory,
    var x: Float,
    var z: Float,
    var yawDeg: Float,
    val isMissileFacilityShuttle: Boolean = false
) {
    @Volatile var state: LogisticsVehicleState = LogisticsVehicleState.WAITING
    @Volatile var stopReason: TrafficStopReason = TrafficStopReason.NONE
    @Volatile var speedMps: Float = 0f
    @Volatile var wheelSpinDeg: Float = 0f
    @Volatile var stateTimerSec: Float = 0f
    @Volatile var assignedSlotId: String? = null
    @Volatile var passengerCount: Int = 0
    @Volatile var cargoLoadFraction: Float = 1f // 0..1 visual loading/unloading animation progress
    @Volatile var tripsCompleted: Int = 0

    // Update 11: Smart Traffic AI stuck detection & automatic recovery
    @Volatile var stuckTimerSec: Float = 0f
    @Volatile var recoveryCount: Int = 0
    internal var lastProgressX: Float = x
    internal var lastProgressZ: Float = z
    internal var lateralBypassOffsetM: Float = 0f
    internal var lateralBypassTimerSec: Float = 0f

    // Update 12 + Update 13 + Update 14: Realistic drive-past + continuous curved Ackermann reverse-gear docking
    @Volatile var isReversing: Boolean = false
    @Volatile var reverseLightsOn: Boolean = false
    @Volatile var reverseManeuversCompleted: Int = 0
    @Volatile var reverseSteerAngleDeg: Float = 0f
    @Volatile var maxObservedReverseYawRateDegSec: Float = 0f
    internal var reverseTargetX: Float = x
    internal var reverseTargetZ: Float = z
    internal var reverseTargetYawDeg: Float = yawDeg
    internal var reversePhase: Int = 0 // 0 = brief stop/shift into reverse, 1 = curved steering reverse, 2 = final straight settle

    internal val activeRoute = ArrayList<WaypointXZ>()
    internal var routeIndex: Int = 0
    internal var internalDestIndex: Int = 0

    fun currentTarget(): WaypointXZ? = activeRoute.getOrNull(routeIndex)

    fun setRoute(waypoints: List<WaypointXZ>) {
        activeRoute.clear()
        activeRoute.addAll(waypoints)
        routeIndex = 0
        stuckTimerSec = 0f
        lastProgressX = x
        lastProgressZ = z
    }
}

/**
 * Shared Logistics Traffic Manager governing all 15 persistent vehicles across independent fleets.
 * Update 13 Guarantees:
 * - Fleet 1 (General Supplies / SUPPLY_FOOD) exclusively serves Warehouse A (General Supplies Warehouse at 168, 88).
 * - Fleet 2 (Military Stores / EQUIPMENT_SUPPLY) exclusively serves Warehouse B (Military Stores Warehouse at 204, 112).
 * - Both warehouses are located inside the Dedicated Logistics Storage Complex, completely away from Hospital, Canteen, and Barracks.
 * - Realistic drive-past -> align -> smooth reverse-into-bay docking with zero instant spin-in-place and zero disappearing vehicles.
 */
class LogisticsTrafficManager {

    val vehicles = ArrayList<LogisticsVehicle>(15)
    // Update 11 Part 3: 2 persistent non-operational cargo shuttles cycling sealed display crates
    // strictly along the dedicated Missile Production (12,-70) <-> Missile Storage (12,-99) service lane.
    val missileTransferShuttles = ArrayList<LogisticsVehicle>(2)

    private val slotOccupancy = HashMap<String, String>() // slotId -> vehicleId
    private val allSlots = ArrayList<ParkingSlotDef>()

    @Volatile var totalDeliveriesCompleted: Int = 0
        private set

    @Volatile var totalTrafficRecoveries: Int = 0
        private set

    @Volatile var anyLoadingActivityNearPlayer: Boolean = false
        private set

    init {
        initializeSlotsAndFleets()
    }

    fun reset() {
        slotOccupancy.clear()
        totalDeliveriesCompleted = 0
        totalTrafficRecoveries = 0
        initializeSlotsAndFleets()
    }

    fun allSlotsSnapshot(): List<ParkingSlotDef> = allSlots.toList()

    /**
     * Update 13 Integrity Validator:
     * Verifies:
     * 1. General Supplies slots ONLY belong to GENERAL_SUPPLIES warehouse (away from Hospital/Canteen X=64..102, Z=67).
     * 2. Military Stores slots ONLY belong to MILITARY_STORES warehouse and are spatially separated from General Supplies.
     * 3. Every vehicle with an assigned slot owns a slot matching its own fleet & warehouse.
     */
    fun validateFleetWarehouseSeparation(): Boolean {
        if (hasAnySlotConflict()) return false
        val genSlots = allSlots.filter { it.fleet == LogisticsFleetType.SUPPLY_FOOD }
        val milSlots = allSlots.filter { it.fleet == LogisticsFleetType.EQUIPMENT_SUPPLY }
        if (genSlots.isEmpty() || milSlots.isEmpty()) return false
        // Must be inside Dedicated Logistics Complex (X >= 145) — strictly away from Hospital/Canteen/Barracks!
        if (genSlots.any { it.warehouseId != LogisticsWarehouseId.GENERAL_SUPPLIES || it.x < 145f }) return false
        if (milSlots.any { it.warehouseId != LogisticsWarehouseId.MILITARY_STORES || it.x < 188f }) return false
        // Verify every active vehicle only holds a slot matching its own fleet & warehouse
        for (v in vehicles) {
            val sid = v.assignedSlotId ?: continue
            val slot = allSlots.firstOrNull { it.slotId == sid } ?: return false
            if (slot.fleet != v.fleet || slot.warehouseId != v.fleet.assignedWarehouse()) return false
        }
        return true
    }

    /**
     * Update 14 Part 2 §3: Verifies ZERO vehicles and ZERO loading/waiting slots ever occupy
     * the restricted Central Parade Ground (X: -38..+38, Z: 3.5..43.5).
     */
    fun validateNoVehiclesInParadeGround(): Boolean {
        if (allSlots.any { BaseNavigationGraph.isInsideParadeGroundVehicleRestriction(it.x, it.z) }) {
            return false
        }
        if (allRenderableVehicles().any { BaseNavigationGraph.isInsideParadeGroundVehicleRestriction(it.x, it.z) }) {
            return false
        }
        return true
    }

    /** Returns all 17 persistent logistics vehicles (15 main base fleets + 2 missile facility transfer shuttles) for rendering. */
    fun allRenderableVehicles(): List<LogisticsVehicle> {
        val out = ArrayList<LogisticsVehicle>(vehicles.size + missileTransferShuttles.size)
        out.addAll(vehicles)
        out.addAll(missileTransferShuttles)
        return out
    }

    private fun initializeSlotsAndFleets() {
        vehicles.clear()
        missileTransferShuttles.clear()
        allSlots.clear()
        slotOccupancy.clear()

        // --- EXCLUSIVE LOADING & WAITING SLOTS FOR ALL FLEETS (Zero overlaps, strict warehouse separation!) ---
        // A. Dedicated Logistics Complex — Warehouse A: General Supplies Warehouse (168, 88)
        allSlots.add(ParkingSlotDef("sup_load_1", LogisticsFleetType.SUPPLY_FOOD, true, 163.0f, 75.5f, 180f, LogisticsWarehouseId.GENERAL_SUPPLIES))
        allSlots.add(ParkingSlotDef("sup_load_2", LogisticsFleetType.SUPPLY_FOOD, true, 173.0f, 75.5f, 180f, LogisticsWarehouseId.GENERAL_SUPPLIES))
        allSlots.add(ParkingSlotDef("sup_wait_1", LogisticsFleetType.SUPPLY_FOOD, false, 152.0f, 104.5f, 0f, LogisticsWarehouseId.GENERAL_SUPPLIES))
        allSlots.add(ParkingSlotDef("sup_wait_2", LogisticsFleetType.SUPPLY_FOOD, false, 160.0f, 104.5f, 0f, LogisticsWarehouseId.GENERAL_SUPPLIES))
        allSlots.add(ParkingSlotDef("sup_wait_3", LogisticsFleetType.SUPPLY_FOOD, false, 168.0f, 104.5f, 0f, LogisticsWarehouseId.GENERAL_SUPPLIES))

        // B. Update 14 Part 2 §3: Soldier Transport Depot cleanly relocated OUTSIDE the Central Parade Ground
        //    (South Cross Avenue West Depot Layby, Z = 58.0f facing North 180° toward South Cross Ave Z = 48.0f).
        allSlots.add(ParkingSlotDef("trp_load_1", LogisticsFleetType.SOLDIER_TRANSPORT, true, -58.0f, 58.0f, 180f, LogisticsWarehouseId.TROOP_TRANSPORT_DEPOT))
        allSlots.add(ParkingSlotDef("trp_load_2", LogisticsFleetType.SOLDIER_TRANSPORT, true, -68.0f, 58.0f, 180f, LogisticsWarehouseId.TROOP_TRANSPORT_DEPOT))
        allSlots.add(ParkingSlotDef("trp_wait_1", LogisticsFleetType.SOLDIER_TRANSPORT, false, -82.0f, 58.0f, 180f, LogisticsWarehouseId.TROOP_TRANSPORT_DEPOT))
        allSlots.add(ParkingSlotDef("trp_wait_2", LogisticsFleetType.SOLDIER_TRANSPORT, false, -92.0f, 58.0f, 180f, LogisticsWarehouseId.TROOP_TRANSPORT_DEPOT))
        allSlots.add(ParkingSlotDef("trp_wait_3", LogisticsFleetType.SOLDIER_TRANSPORT, false, -102.0f, 58.0f, 180f, LogisticsWarehouseId.TROOP_TRANSPORT_DEPOT))

        // C. Dedicated Logistics Complex — Warehouse B: Military Stores Warehouse (204, 112)
        allSlots.add(ParkingSlotDef("eqp_load_1", LogisticsFleetType.EQUIPMENT_SUPPLY, true, 199.0f, 99.5f, 180f, LogisticsWarehouseId.MILITARY_STORES))
        allSlots.add(ParkingSlotDef("eqp_load_2", LogisticsFleetType.EQUIPMENT_SUPPLY, true, 209.0f, 99.5f, 180f, LogisticsWarehouseId.MILITARY_STORES))
        allSlots.add(ParkingSlotDef("eqp_wait_1", LogisticsFleetType.EQUIPMENT_SUPPLY, false, 194.0f, 128.5f, 0f, LogisticsWarehouseId.MILITARY_STORES))
        allSlots.add(ParkingSlotDef("eqp_wait_2", LogisticsFleetType.EQUIPMENT_SUPPLY, false, 202.0f, 128.5f, 0f, LogisticsWarehouseId.MILITARY_STORES))
        allSlots.add(ParkingSlotDef("eqp_wait_3", LogisticsFleetType.EQUIPMENT_SUPPLY, false, 210.0f, 128.5f, 0f, LogisticsWarehouseId.MILITARY_STORES))

        // === FLEET 1: GENERAL SUPPLIES FLEET -> WAREHOUSE A ONLY (2 Internal + 3 External = 5 persistent vehicles) ===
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

        // === FLEET 2: MILITARY STORES FLEET -> WAREHOUSE B ONLY (2 Internal + 3 External = 5 persistent vehicles) ===
        spawnFleetVehicle("log_eqp_int_1", LogisticsFleetType.EQUIPMENT_SUPPLY, LogisticsVehicleRole.INTERNAL, VehicleCategory.HEAVY_HAULER, "eqp_load_1", LogisticsVehicleState.LOADING_UNLOADING, 4.5f)
        spawnFleetVehicle("log_eqp_int_2", LogisticsFleetType.EQUIPMENT_SUPPLY, LogisticsVehicleRole.INTERNAL, VehicleCategory.MAINTENANCE_TRUCK, "eqp_load_2", LogisticsVehicleState.READY, 2.5f)
        spawnFleetVehicle("log_eqp_ext_1", LogisticsFleetType.EQUIPMENT_SUPPLY, LogisticsVehicleRole.EXTERNAL, VehicleCategory.HEAVY_HAULER, "eqp_wait_1", LogisticsVehicleState.WAITING, 3.5f)
        spawnExternalArriving("log_eqp_ext_2", LogisticsFleetType.EQUIPMENT_SUPPLY, VehicleCategory.MAINTENANCE_TRUCK, startZ = 238.0f)
        spawnExternalArriving("log_eqp_ext_3", LogisticsFleetType.EQUIPMENT_SUPPLY, VehicleCategory.HEAVY_HAULER, startZ = 296.0f)

        // === UPDATE 11 PART 3: 2 PERSISTENT MISSILE PRODUCTION <-> MISSILE STORAGE TRANSFER SHUTTLES ===
        // Dedicated internal lane between Production North Loading Apron (Z=-80.5) and Storage South Apron (Z=-89.5)
        val shuttle1 = LogisticsVehicle(
            id = "msl_shuttle_1",
            fleet = LogisticsFleetType.EQUIPMENT_SUPPLY,
            role = LogisticsVehicleRole.INTERNAL,
            renderCategory = VehicleCategory.TRANSPORT_TRUCK,
            x = 7.5f, z = -80.8f, yawDeg = 180f,
            isMissileFacilityShuttle = true
        ).apply {
            state = LogisticsVehicleState.LOADING_UNLOADING
            stopReason = TrafficStopReason.LOADING_OPS
            stateTimerSec = 4.2f
            internalDestIndex = 0 // 0 = at Production -> next Storage
        }
        val shuttle2 = LogisticsVehicle(
            id = "msl_shuttle_2",
            fleet = LogisticsFleetType.EQUIPMENT_SUPPLY,
            role = LogisticsVehicleRole.INTERNAL,
            renderCategory = VehicleCategory.HEAVY_HAULER,
            x = 16.5f, z = -89.2f, yawDeg = 0f,
            isMissileFacilityShuttle = true
        ).apply {
            state = LogisticsVehicleState.READY
            stopReason = TrafficStopReason.LOADING_OPS
            stateTimerSec = 2.0f
            internalDestIndex = 1 // 1 = at Storage -> next Production
        }
        missileTransferShuttles.add(shuttle1)
        missileTransferShuttles.add(shuttle2)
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
                    val arrived = advanceAlongRoute(veh, clampedDt, maxSpeed = 12.2f, playerVehicles = playerVehicles, playerX = playerX, playerZ = playerZ)
                    if (arrived) {
                        veh.speedMps = 0f
                        veh.state = LogisticsVehicleState.CHECKPOINT
                        veh.stopReason = TrafficStopReason.CHECKPOINT
                        veh.stateTimerSec = 2.4f // Realistic checkpoint verification stop
                    }
                }

                LogisticsVehicleState.CHECKPOINT -> {
                    veh.speedMps = 0f
                    veh.stopReason = TrafficStopReason.CHECKPOINT
                    veh.stateTimerSec -= clampedDt
                    if (veh.stateTimerSec <= 0f) {
                        // Claim either a free loading bay or waiting bay for this fleet before entering base!
                        val claimed = claimBestSlotForExternal(veh)
                        if (claimed != null) {
                            veh.setRoute(buildGateToSlotRoute(claimed))
                            veh.state = LogisticsVehicleState.APPROACHING
                            veh.stopReason = TrafficStopReason.NONE
                        } else {
                            veh.stateTimerSec = 1.2f // Hold briefly until a waiting bay opens
                        }
                    }
                }

                LogisticsVehicleState.APPROACHING -> {
                    veh.isReversing = false
                    veh.reverseLightsOn = false
                    val arrived = advanceAlongRoute(veh, clampedDt, maxSpeed = 10.6f, playerVehicles = playerVehicles, playerX = playerX, playerZ = playerZ)
                    if (arrived) {
                        veh.speedMps = 0f
                        val slot = allSlots.firstOrNull { it.slotId == veh.assignedSlotId }
                        if (slot != null && slot.isLoadingBay) {
                            // Update 14 Part 2 §5: Vehicle has driven past to the offset staging point ahead of the bay;
                            // engage reverse gear with continuous curved Ackermann steering (zero instant 180° turns or sideways sliding!).
                            veh.reverseTargetX = slot.x
                            veh.reverseTargetZ = slot.z
                            veh.reverseTargetYawDeg = slot.parkYawDeg
                            veh.isReversing = true
                            veh.reverseLightsOn = true
                            veh.reversePhase = 0
                            veh.reverseSteerAngleDeg = 0f
                            veh.state = LogisticsVehicleState.REVERSING_INTO_BAY
                            veh.stopReason = TrafficStopReason.NONE
                            veh.stateTimerSec = 9.5f
                        } else if (slot != null) {
                            veh.state = LogisticsVehicleState.PARKED
                            veh.stopReason = TrafficStopReason.WAITING_BAY
                            veh.stateTimerSec = 1.0f
                        } else {
                            // Internal vehicle arrived at remote base destination drop-off point
                            veh.state = LogisticsVehicleState.LOADING_UNLOADING
                            veh.stopReason = TrafficStopReason.LOADING_OPS
                            veh.stateTimerSec = 4.8f
                        }
                    }
                }

                LogisticsVehicleState.REVERSING_INTO_BAY -> {
                    veh.isReversing = true
                    veh.reverseLightsOn = true
                    veh.stopReason = TrafficStopReason.NONE
                    val dx = veh.reverseTargetX - veh.x
                    val dz = veh.reverseTargetZ - veh.z
                    val dist = hypot(dx, dz)

                    // Check if player or another vehicle is directly behind while reversing -> pause safely!
                    val yawRad = veh.yawDeg * (PI / 180.0)
                    val backX = -sin(yawRad).toFloat()
                    val backZ = -cos(yawRad).toFloat()
                    val plDx = playerX - veh.x
                    val plDz = playerZ - veh.z
                    val plDist = hypot(plDx, plDz)
                    val playerBehind = plDist < 4.5f && plDist > 0.01f && ((plDx * backX + plDz * backZ) / plDist) > 0.45f

                    if (playerBehind) {
                        veh.speedMps = 0f
                        veh.stopReason = TrafficStopReason.PLAYER_YIELD
                    } else if (dist < 0.35f || veh.stateTimerSec <= 0f) {
                        // Gentle final stop & alignment settle (never teleports or snaps yaw!)
                        val yawErr = shortestAngleDiff(veh.yawDeg, veh.reverseTargetYawDeg)
                        if (abs(yawErr) > 3.0f && veh.stateTimerSec > -0.35f) {
                            val maxStep = 34f * clampedDt
                            val deltaYaw = yawErr.coerceIn(-maxStep, maxStep)
                            veh.yawDeg = (veh.yawDeg + deltaYaw + 360f) % 360f
                            val rate = abs(deltaYaw) / clampedDt.coerceAtLeast(0.001f)
                            if (rate > veh.maxObservedReverseYawRateDegSec) veh.maxObservedReverseYawRateDegSec = rate
                            veh.speedMps = 0.25f
                            veh.stateTimerSec -= clampedDt
                        } else {
                            veh.speedMps = 0f
                            veh.isReversing = false
                            veh.reverseLightsOn = false
                            veh.reverseSteerAngleDeg = 0f
                            veh.reverseManeuversCompleted++
                            veh.state = LogisticsVehicleState.PARKED
                            veh.stopReason = TrafficStopReason.LOADING_OPS
                            veh.stateTimerSec = 0.8f
                        }
                    } else {
                        // Continuous Ackermann bicycle-model reverse steering along vehicle's real longitudinal axis!
                        // Stage 0 (first 0.45s): brief gear-shift hold with reverse lights ON before rolling back.
                        if (veh.reversePhase == 0 && veh.stateTimerSec > 9.05f) {
                            veh.speedMps = 0f
                            veh.stateTimerSec -= clampedDt
                        } else {
                            veh.reversePhase = if (dist > 2.2f) 1 else 2
                            // Gradual speed ramp & smooth braking as vehicle closes on the loading dock
                            val targetRevSpeed = when {
                                dist < 1.8f -> (0.65f + (dist / 1.8f) * 1.05f)
                                else -> 2.15f
                            }
                            veh.speedMps += (targetRevSpeed - veh.speedMps) * (1f - exp(-5.5f * clampedDt))

                            // Desired rear-heading angle toward the dock slot, blended with final bay orientation as dist -> 0
                            val desiredBackYaw = (atan2(dx.toDouble(), dz.toDouble()) * 180.0 / PI).toFloat()
                            val currentBackYaw = (veh.yawDeg + 180f) % 360f
                            val trackErr = shortestAngleDiff(currentBackYaw, desiredBackYaw)
                            val alignErr = shortestAngleDiff(veh.yawDeg, veh.reverseTargetYawDeg)
                            val blendToFinal = (1f - (dist / 4.2f)).coerceIn(0f, 0.72f)
                            val combinedSteerCmd = trackErr * (1f - blendToFinal) * 0.95f + alignErr * blendToFinal * 0.85f
                            val targetSteerDeg = combinedSteerCmd.coerceIn(-32f, 32f)
                            veh.reverseSteerAngleDeg += (targetSteerDeg - veh.reverseSteerAngleDeg) * (1f - exp(-7.0f * clampedDt))

                            // Bicycle kinematics: reverse motion strictly along (-sin(yaw), -cos(yaw)), turning via front wheels!
                            val wheelbase = 4.6f
                            val steerRad = veh.reverseSteerAngleDeg * (PI / 180.0)
                            val yawRateRadSec = (veh.speedMps / wheelbase) * kotlin.math.tan(steerRad).toFloat()
                            val yawRateDegSec = (yawRateRadSec * (180.0 / PI).toFloat()).coerceIn(-42f, 42f)
                            if (abs(yawRateDegSec) > veh.maxObservedReverseYawRateDegSec) {
                                veh.maxObservedReverseYawRateDegSec = abs(yawRateDegSec)
                            }
                            veh.yawDeg = (veh.yawDeg + yawRateDegSec * clampedDt + 360f) % 360f

                            // Move strictly along updated backward heading (ZERO lateral sliding!)
                            val newRad = veh.yawDeg * (PI / 180.0)
                            val step = (veh.speedMps * clampedDt).coerceAtMost(dist)
                            veh.x += (-sin(newRad).toFloat()) * step
                            veh.z += (-cos(newRad).toFloat()) * step
                            enforceParadeGroundVehicleExclusion(veh)

                            // Backward wheel rotation proportional to actual reverse speed
                            val circ = (2.0 * PI * veh.renderCategory.wheelRadius).toFloat().coerceAtLeast(1f)
                            veh.wheelSpinDeg = (veh.wheelSpinDeg - (veh.speedMps * clampedDt / circ) * 360f) % 360f
                            veh.stateTimerSec -= clampedDt
                        }
                    }
                }

                LogisticsVehicleState.PARKED -> {
                    veh.isReversing = false
                    veh.reverseLightsOn = false
                    veh.speedMps = 0f
                    veh.stateTimerSec -= clampedDt
                    if (veh.stateTimerSec <= 0f) {
                        val slot = allSlots.firstOrNull { it.slotId == veh.assignedSlotId }
                        if (slot != null && slot.isLoadingBay) {
                            veh.state = LogisticsVehicleState.LOADING_UNLOADING
                            veh.stopReason = TrafficStopReason.LOADING_OPS
                            veh.stateTimerSec = 5.5f
                        } else {
                            veh.state = LogisticsVehicleState.WAITING
                            veh.stopReason = TrafficStopReason.WAITING_BAY
                            veh.stateTimerSec = 3.2f
                        }
                    }
                }

                LogisticsVehicleState.WAITING -> {
                    veh.speedMps = 0f
                    veh.stopReason = TrafficStopReason.WAITING_BAY
                    veh.stateTimerSec -= clampedDt
                    if (veh.stateTimerSec <= 0f) {
                        // Coordinated swap: check if a Loading Bay for our fleet is now free!
                        val freeLoadBay = claimFreeSlot(veh, isLoadingBay = true)
                        if (freeLoadBay != null) {
                            releaseSlot(veh)
                            assignSlot(veh, freeLoadBay.slotId)
                            veh.setRoute(buildSlotToSlotRoute(veh.x, veh.z, freeLoadBay))
                            veh.state = LogisticsVehicleState.APPROACHING
                            veh.stopReason = TrafficStopReason.NONE
                        } else {
                            veh.stateTimerSec = 1.5f
                        }
                    }
                }

                LogisticsVehicleState.LOADING_UNLOADING -> {
                    veh.speedMps = 0f
                    veh.stopReason = TrafficStopReason.LOADING_OPS
                    veh.stateTimerSec -= clampedDt
                    val frac = (1f - (veh.stateTimerSec / 5.5f)).coerceIn(0f, 1f)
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
                        veh.stateTimerSec = 1.2f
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
                            veh.stopReason = TrafficStopReason.NONE
                        } else {
                            // Internal vehicle alternates between Home Loading Bay and Base Supply Destination
                            if (veh.assignedSlotId != null) {
                                val startX = veh.x
                                val startZ = veh.z
                                releaseSlot(veh)
                                veh.internalDestIndex = (veh.internalDestIndex + 1) % 2
                                veh.setRoute(buildInternalOutboundRoute(veh.fleet, startX, startZ, veh.internalDestIndex))
                                veh.state = LogisticsVehicleState.APPROACHING
                                veh.stopReason = TrafficStopReason.NONE
                            } else {
                                // Return from base delivery point back to free home loading bay (or waiting bay)
                                val homeBay = claimFreeSlot(veh, isLoadingBay = true) ?: claimFreeSlot(veh, isLoadingBay = false)
                                if (homeBay != null) {
                                    assignSlot(veh, homeBay.slotId)
                                    veh.setRoute(buildInternalReturnRoute(veh.x, veh.z, homeBay))
                                    veh.state = LogisticsVehicleState.APPROACHING
                                    veh.stopReason = TrafficStopReason.NONE
                                } else {
                                    veh.stateTimerSec = 1.6f
                                }
                            }
                        }
                    }
                }

                LogisticsVehicleState.DEPARTING -> {
                    val arrivedGate = advanceAlongRoute(veh, clampedDt, maxSpeed = 11.0f, playerVehicles = playerVehicles, playerX = playerX, playerZ = playerZ)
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
                        veh.stopReason = TrafficStopReason.NONE
                    }
                }

                LogisticsVehicleState.EXITING -> {
                    val returnedToGate = advanceAlongRoute(veh, clampedDt, maxSpeed = 13.5f, playerVehicles = playerVehicles, playerX = playerX, playerZ = playerZ)
                    if (returnedToGate) {
                        veh.speedMps = 0f
                        veh.cargoLoadFraction = 1f
                        if (veh.fleet == LogisticsFleetType.SOLDIER_TRANSPORT) {
                            veh.passengerCount = if (veh.renderCategory == VehicleCategory.PERSONNEL_CARRIER) 6 else 8
                        }
                        veh.state = LogisticsVehicleState.CHECKPOINT
                        veh.stopReason = TrafficStopReason.CHECKPOINT
                        veh.stateTimerSec = 2.4f
                    }
                }
            }
        }

        // Update 11 Part 3: Dedicated Missile Production <-> Missile Storage transfer shuttles
        updateMissileTransferShuttles(clampedDt, playerX, playerZ, playerVehicles)

        anyLoadingActivityNearPlayer = loadingNearPlayer
    }

    private fun updateMissileTransferShuttles(
        dt: Float,
        playerX: Float,
        playerZ: Float,
        playerVehicles: List<DrivableVehicle>
    ) {
        for (shuttle in missileTransferShuttles) {
            when (shuttle.state) {
                LogisticsVehicleState.LOADING_UNLOADING -> {
                    shuttle.speedMps = 0f
                    shuttle.stopReason = TrafficStopReason.LOADING_OPS
                    shuttle.stateTimerSec -= dt
                    shuttle.cargoLoadFraction = (1f - (shuttle.stateTimerSec / 4.8f)).coerceIn(0f, 1f)
                    if (shuttle.stateTimerSec <= 0f) {
                        shuttle.tripsCompleted++
                        shuttle.state = LogisticsVehicleState.READY
                        shuttle.stateTimerSec = 1.1f
                    }
                }
                LogisticsVehicleState.READY -> {
                    shuttle.speedMps = 0f
                    shuttle.stateTimerSec -= dt
                    if (shuttle.stateTimerSec <= 0f) {
                        val isLaneA = shuttle.id.endsWith("_1")
                        val laneX = if (isLaneA) 7.5f else 16.5f
                        val goingToStorage = (shuttle.internalDestIndex == 0)
                        val route = if (goingToStorage) {
                            // Loop smoothly from Production north apron -> East turnaround -> Storage south dock
                            listOf(
                                WaypointXZ(laneX, -83.5f),
                                WaypointXZ(if (isLaneA) 4.0f else 20.0f, -85.0f),
                                WaypointXZ(laneX, -89.2f)
                            )
                        } else {
                            // Loop smoothly from Storage south dock -> Production north apron
                            listOf(
                                WaypointXZ(laneX, -86.5f),
                                WaypointXZ(if (isLaneA) 4.0f else 20.0f, -84.2f),
                                WaypointXZ(laneX, -80.8f)
                            )
                        }
                        shuttle.internalDestIndex = if (goingToStorage) 1 else 0
                        shuttle.setRoute(route)
                        shuttle.state = LogisticsVehicleState.APPROACHING
                        shuttle.stopReason = TrafficStopReason.NONE
                    }
                }
                LogisticsVehicleState.APPROACHING -> {
                    val arrived = advanceAlongRoute(
                        shuttle,
                        dt,
                        maxSpeed = 6.2f,
                        playerVehicles = playerVehicles,
                        playerX = playerX,
                        playerZ = playerZ
                    )
                    if (arrived) {
                        shuttle.speedMps = 0f
                        shuttle.yawDeg = if (shuttle.internalDestIndex == 1) 180f else 0f
                        shuttle.state = LogisticsVehicleState.LOADING_UNLOADING
                        shuttle.stopReason = TrafficStopReason.LOADING_OPS
                        shuttle.stateTimerSec = 4.8f
                    }
                }
                else -> {
                    shuttle.state = LogisticsVehicleState.READY
                    shuttle.stateTimerSec = 1.0f
                }
            }
        }
    }

    private fun advanceAlongRoute(
        veh: LogisticsVehicle,
        dt: Float,
        maxSpeed: Float,
        playerVehicles: List<DrivableVehicle>,
        playerX: Float,
        playerZ: Float
    ): Boolean {
        val wp = veh.currentTarget() ?: return true
        // Apply temporary smooth lateral bypass offset when recovering around a stationary obstacle
        if (veh.lateralBypassTimerSec > 0f) {
            veh.lateralBypassTimerSec = (veh.lateralBypassTimerSec - dt).coerceAtLeast(0f)
            if (veh.lateralBypassTimerSec <= 0f) veh.lateralBypassOffsetM = 0f
        }

        val rawDx = wp.x - veh.x
        val rawDz = wp.z - veh.z
        val dist = hypot(rawDx, rawDz)
        if (dist < 1.25f) {
            veh.routeIndex++
            veh.stuckTimerSec = 0f
            veh.lastProgressX = veh.x
            veh.lastProgressZ = veh.z
            return veh.routeIndex >= veh.activeRoute.size
        }

        val baseNx = rawDx / dist
        val baseNz = rawDz / dist
        // Blend lateral bypass cleanly perpendicular to travel vector when recovering
        val bypassBlend = (veh.lateralBypassOffsetM * 0.28f).coerceIn(-0.65f, 0.65f)
        val rawSteerX = baseNx + (-baseNz) * bypassBlend
        val rawSteerZ = baseNz + baseNx * bypassBlend
        val steerLen = hypot(rawSteerX, rawSteerZ).coerceAtLeast(0.001f)
        val nx = rawSteerX / steerLen
        val nz = rawSteerZ / steerLen

        val desiredYaw = (atan2(nx.toDouble(), nz.toDouble()) * 180.0 / PI).toFloat()

        // Smooth approach deceleration near final waypoint or sharp corners
        var speedCap = maxSpeed
        var stopReason = TrafficStopReason.NONE
        if (dist < 7.5f && veh.routeIndex == veh.activeRoute.lastIndex) {
            speedCap = (maxSpeed * (dist / 7.5f)).coerceAtLeast(2.2f)
        } else if (dist < 4.5f && veh.routeIndex < veh.activeRoute.lastIndex) {
            speedCap = speedCap.coerceAtMost(6.8f)
        }

        // Intersection & pedestrian crossing awareness + deterministic right-of-way priority:
        val nearSouthIntersection = abs(veh.x) < 12.5f && abs(veh.z - 48.0f) < 10.5f
        val nearNorthIntersection = abs(veh.x - 44.0f) < 10.5f && abs(veh.z + 44.0f) < 10.5f
        val nearWestCrosswalk = abs(veh.x + 44.0f) < 8.5f && abs(veh.z - 48.0f) < 8.0f
        val nearEastCrosswalk = abs(veh.x - 44.0f) < 8.5f && abs(veh.z - 48.0f) < 8.0f
        val inIntersectionZone = nearSouthIntersection || nearNorthIntersection
        if (nearSouthIntersection || nearWestCrosswalk || nearEastCrosswalk) {
            speedCap = speedCap.coerceAtMost(6.4f) // Smooth pedestrian crosswalk caution slowdown
        }

        val peers = if (veh.isMissileFacilityShuttle) missileTransferShuttles else vehicles
        for (other in peers) {
            if (other === veh) continue
            val odx = other.x - veh.x
            val odz = other.z - veh.z
            val od = hypot(odx, odz)
            if (od < 12.5f && od > 0.01f) {
                val forwardDot = (odx * nx + odz * nz) / od
                val lateralDist = abs(odx * (-nz) + odz * nx)

                // Intersection cross-traffic priority check (prevents T-bone & 4-way deadlocks)
                if (inIntersectionZone && od < 10.8f && forwardDot > 0.15f && other.speedMps > 0.4f) {
                    val otherHasPriority =
                        (other.state == LogisticsVehicleState.DEPARTING && veh.state != LogisticsVehicleState.DEPARTING) ||
                            (other.state == veh.state && other.id < veh.id)
                    if (otherHasPriority) {
                        speedCap = 0f
                        stopReason = TrafficStopReason.INTERSECTION_YIELD
                        break
                    }
                }

                // Same-lane headway spacing
                if (forwardDot > 0.45f && lateralDist < 3.4f) {
                    // Only stop if not actively executing a bypass recovery maneuver around a stationary vehicle
                    val bypassingStationary = veh.lateralBypassTimerSec > 0f && other.speedMps < 0.25f
                    if (!bypassingStationary) {
                        if (od < 8.0f) {
                            speedCap = 0f
                            stopReason = TrafficStopReason.VEHICLE_AHEAD
                            break
                        } else {
                            speedCap = speedCap.coerceAtMost(maxSpeed * ((od - 8.0f) / 4.5f).coerceIn(0.15f, 1f))
                        }
                    }
                }
            }
        }

        // Yield smoothly to player-drivable vehicles and player on foot directly ahead
        if (speedCap > 0.1f) {
            for (pv in playerVehicles) {
                val pdx = pv.x - veh.x
                val pdz = pv.z - veh.z
                val pd = hypot(pdx, pdz)
                if (pd < 11.0f && pd > 0.01f) {
                    val forwardDot = (pdx * nx + pdz * nz) / pd
                    val lateralDist = abs(pdx * (-nz) + pdz * nx)
                    if (forwardDot > 0.42f && lateralDist < 3.5f && veh.lateralBypassTimerSec <= 0f) {
                        if (pd < 7.4f) {
                            speedCap = 0f
                            stopReason = TrafficStopReason.PLAYER_YIELD
                        } else {
                            speedCap = speedCap.coerceAtMost(2.8f)
                        }
                    }
                }
            }
            val plDx = playerX - veh.x
            val plDz = playerZ - veh.z
            val plDist = hypot(plDx, plDz)
            if (plDist < 6.8f && plDist > 0.01f) {
                val forwardDot = (plDx * nx + plDz * nz) / plDist
                val lateralDist = abs(plDx * (-nz) + plDz * nx)
                if (forwardDot > 0.55f && lateralDist < 2.2f) {
                    speedCap = 0f
                    stopReason = TrafficStopReason.PLAYER_YIELD
                }
            }
        }

        // Update 11 Smart Traffic AI: Stuck detection & automatic recovery (zero permanent stalls!)
        val movedSinceCheck = hypot(veh.x - veh.lastProgressX, veh.z - veh.lastProgressZ)
        if (movedSinceCheck >= 0.65f) {
            veh.lastProgressX = veh.x
            veh.lastProgressZ = veh.z
            veh.stuckTimerSec = 0f
        } else {
            veh.stuckTimerSec += dt
            if (veh.stuckTimerSec >= 4.0f) {
                // Automatic recovery: execute smooth lateral bypass around obstruction & resume moving!
                veh.stuckTimerSec = 0f
                veh.recoveryCount++
                totalTrafficRecoveries++
                veh.lateralBypassOffsetM = if (veh.recoveryCount % 2 == 1) 2.2f else -2.2f
                veh.lateralBypassTimerSec = 3.2f
                // If an intermediate waypoint is right inside a congested pocket, smoothly advance to next waypoint
                if (veh.routeIndex < veh.activeRoute.lastIndex && dist < 5.5f) {
                    veh.routeIndex++
                }
                speedCap = maxSpeed * 0.55f
                stopReason = TrafficStopReason.NONE
            }
        }

        veh.stopReason = stopReason

        val accelRate = if (speedCap < veh.speedMps) 8.5f else 4.6f
        veh.speedMps += (speedCap - veh.speedMps) * (1f - exp(-accelRate * dt))
        if (veh.speedMps < 0.05f) veh.speedMps = 0f

        veh.x += nx * veh.speedMps * dt
        veh.z += nz * veh.speedMps * dt
        enforceParadeGroundVehicleExclusion(veh)
        veh.yawDeg = lerpAngle(veh.yawDeg, desiredYaw, 1f - exp(-7.2f * dt))
        val circ = (2.0 * PI * veh.renderCategory.wheelRadius).toFloat().coerceAtLeast(1f)
        veh.wheelSpinDeg = (veh.wheelSpinDeg + (veh.speedMps * dt / circ) * 360f) % 360f
        return false
    }

    /**
     * Hard curb boundary keeping every moving/reversing/bypassing vehicle outside the
     * Central Parade Ground restriction zone (X: -38..+38, Z: 3.5..43.5).
     */
    private fun enforceParadeGroundVehicleExclusion(veh: LogisticsVehicle) {
        if (!BaseNavigationGraph.isInsideParadeGroundVehicleRestriction(veh.x, veh.z)) return
        val distSouth = kotlin.math.abs(44.2f - veh.z)
        val distNorth = kotlin.math.abs(veh.z - 2.8f)
        val distWest = kotlin.math.abs(veh.x - (-38.8f))
        val distEast = kotlin.math.abs(38.8f - veh.x)
        val minDist = minOf(distSouth, distNorth, distWest, distEast)
        when (minDist) {
            distSouth -> veh.z = 44.2f
            distEast -> veh.x = 38.8f
            distWest -> veh.x = -38.8f
            else -> veh.z = 2.8f
        }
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

    /** Computes the drive-past reverse-staging alignment point 5.5m ahead of a loading bay along its forward exit vector. */
    private fun bayStagingPoint(slot: ParkingSlotDef): WaypointXZ {
        val rad = slot.parkYawDeg * (PI / 180.0)
        val fwdX = sin(rad).toFloat()
        val fwdZ = cos(rad).toFloat()
        return WaypointXZ(slot.x + fwdX * 5.5f, slot.z + fwdZ * 5.5f)
    }

    private fun buildGateToSlotRoute(slot: ParkingSlotDef): List<WaypointXZ> {
        val list = ArrayList<WaypointXZ>()
        // Drive North through Main Gate (+4.2 lane) to South Cross Avenue (Z = 48)
        list.add(WaypointXZ(GateTrafficAndInspectionSystem.ENTRY_LANE_X, 96f))
        list.add(WaypointXZ(GateTrafficAndInspectionSystem.ENTRY_LANE_X, 49.8f))
        when (slot.fleet) {
            LogisticsFleetType.SUPPLY_FOOD -> {
                // Dedicated Logistics Complex -> Warehouse A (General Supplies Warehouse, 168, 88)
                list.add(WaypointXZ(132.0f, 49.8f))
                list.add(WaypointXZ(132.0f, 68.0f))
                if (slot.isLoadingBay) {
                    val stage = bayStagingPoint(slot)
                    list.add(WaypointXZ(stage.x + 3.2f, 68.0f)) // Drive slightly past bay on apron boulevard
                    list.add(stage)                             // Pull straight ahead of bay ready for smooth reverse
                } else {
                    // Enter Warehouse A West Waiting Loop (X=146 -> Z=112 -> Waiting Bay)
                    list.add(WaypointXZ(146.0f, 68.0f))
                    list.add(WaypointXZ(146.0f, 112.0f))
                    list.add(WaypointXZ(slot.x, 112.0f))
                    list.add(WaypointXZ(slot.x, slot.z))
                }
            }
            LogisticsFleetType.SOLDIER_TRANSPORT -> {
                // South Cross Ave West Depot (Z = 58.0f, strictly OUTSIDE Central Parade Ground!)
                if (slot.isLoadingBay) {
                    val stage = bayStagingPoint(slot)
                    list.add(WaypointXZ(stage.x - 3.0f, 49.8f)) // Drive slightly past bay along South Cross Ave
                    list.add(stage)                             // Pull straight ahead of bay facing North (180°) ready for curved reverse
                } else {
                    list.add(WaypointXZ(slot.x, 49.8f))
                    list.add(WaypointXZ(slot.x, slot.z))
                }
            }
            LogisticsFleetType.EQUIPMENT_SUPPLY -> {
                // Dedicated Logistics Complex -> Warehouse B (Military Stores Warehouse, 204, 112) via East Approach Road (X=220)
                list.add(WaypointXZ(132.0f, 49.8f))
                list.add(WaypointXZ(132.0f, 68.0f))
                list.add(WaypointXZ(220.0f, 68.0f))
                if (slot.isLoadingBay) {
                    val stage = bayStagingPoint(slot)
                    list.add(WaypointXZ(220.0f, 93.0f))
                    list.add(WaypointXZ(stage.x + 3.2f, 93.0f))
                    list.add(stage)
                } else {
                    list.add(WaypointXZ(220.0f, 134.0f))
                    list.add(WaypointXZ(slot.x, 134.0f))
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
                // Warehouse A waiting pad -> West internal loop (X=146) -> North apron (Z=68) -> Drive-past staging point
                list.add(WaypointXZ(fromX, 112.0f))
                list.add(WaypointXZ(146.0f, 112.0f))
                list.add(WaypointXZ(146.0f, 68.0f))
                if (dest.isLoadingBay) {
                    val stage = bayStagingPoint(dest)
                    list.add(WaypointXZ(stage.x + 3.2f, 68.0f))
                    list.add(stage)
                } else {
                    list.add(WaypointXZ(dest.x, dest.z))
                }
            }
            LogisticsFleetType.SOLDIER_TRANSPORT -> {
                list.add(WaypointXZ(fromX, 49.8f))
                if (dest.isLoadingBay) {
                    val stage = bayStagingPoint(dest)
                    list.add(WaypointXZ(stage.x - 3.0f, 49.8f))
                    list.add(stage)
                } else {
                    list.add(WaypointXZ(dest.x, 49.8f))
                    list.add(WaypointXZ(dest.x, dest.z))
                }
            }
            LogisticsFleetType.EQUIPMENT_SUPPLY -> {
                // Warehouse B waiting pad -> East road (X=220) -> Warehouse B north apron (Z=93) -> Drive-past staging point
                list.add(WaypointXZ(fromX, 134.0f))
                list.add(WaypointXZ(220.0f, 134.0f))
                list.add(WaypointXZ(220.0f, 93.0f))
                if (dest.isLoadingBay) {
                    val stage = bayStagingPoint(dest)
                    list.add(WaypointXZ(stage.x + 3.2f, 93.0f))
                    list.add(stage)
                } else {
                    list.add(WaypointXZ(dest.x, dest.z))
                }
            }
        }
        return list
    }

    private fun buildSlotToGateExitRoute(fleet: LogisticsFleetType, fromX: Float, fromZ: Float): List<WaypointXZ> {
        val list = ArrayList<WaypointXZ>()
        when (fleet) {
            LogisticsFleetType.SUPPLY_FOOD -> {
                // Pull straight forward out of Warehouse A dock onto Z=68 -> East Perimeter (132) -> South Cross Ave -> Main Gate
                list.add(WaypointXZ(fromX, 68.0f))
                list.add(WaypointXZ(132.0f, 68.0f))
                list.add(WaypointXZ(132.0f, 46.2f))
            }
            LogisticsFleetType.SOLDIER_TRANSPORT -> {
                list.add(WaypointXZ(fromX, 46.2f))
            }
            LogisticsFleetType.EQUIPMENT_SUPPLY -> {
                // Pull straight forward out of Warehouse B dock onto Z=93 -> East road (220) -> Z=68 -> East Perimeter (132) -> Gate
                list.add(WaypointXZ(fromX, 93.0f))
                list.add(WaypointXZ(220.0f, 93.0f))
                list.add(WaypointXZ(220.0f, 68.0f))
                list.add(WaypointXZ(132.0f, 68.0f))
                list.add(WaypointXZ(132.0f, 46.2f))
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
            // General Supplies Warehouse -> Base Canteen Kitchen Delivery Apron (102, 54.5)
            listOf(
                WaypointXZ(fromX, 68.0f),
                WaypointXZ(132.0f, 68.0f),
                WaypointXZ(132.0f, 49.8f),
                WaypointXZ(102f, 49.8f),
                WaypointXZ(102f, 54.5f)
            )
        } else {
            // General Supplies Warehouse -> Medical Clinic Provisions Bay (64, 54.5)
            listOf(
                WaypointXZ(fromX, 68.0f),
                WaypointXZ(132.0f, 68.0f),
                WaypointXZ(132.0f, 49.8f),
                WaypointXZ(64f, 49.8f),
                WaypointXZ(64f, 54.5f)
            )
        }
        LogisticsFleetType.SOLDIER_TRANSPORT -> if (destIdx == 0) {
            // Troop Depot -> Training Area Drop-off (-78, 52.5)
            listOf(WaypointXZ(fromX, 46.2f), WaypointXZ(-78f, 46.2f), WaypointXZ(-78f, 52.5f))
        } else {
            // Troop Depot -> East Airfield Apron Access (132, 49.8)
            listOf(WaypointXZ(fromX, 49.8f), WaypointXZ(132f, 49.8f))
        }
        LogisticsFleetType.EQUIPMENT_SUPPLY -> if (destIdx == 0) {
            // Military Stores Warehouse -> North Cross Ave Support Point (-26, -44)
            listOf(
                WaypointXZ(fromX, 93.0f),
                WaypointXZ(220.0f, 93.0f),
                WaypointXZ(220.0f, 68.0f),
                WaypointXZ(132.0f, 68.0f),
                WaypointXZ(132.0f, 46.2f),
                WaypointXZ(44f, 46.2f),
                WaypointXZ(44f, -44f),
                WaypointXZ(-26f, -44f)
            )
        } else {
            // Military Stores Warehouse -> East Airfield Apron Support Point (158, 49.8)
            listOf(
                WaypointXZ(fromX, 93.0f),
                WaypointXZ(220.0f, 93.0f),
                WaypointXZ(220.0f, 68.0f),
                WaypointXZ(132.0f, 68.0f),
                WaypointXZ(132.0f, 49.8f),
                WaypointXZ(158f, 49.8f)
            )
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
        when (dest.fleet) {
            LogisticsFleetType.SUPPLY_FOOD -> {
                list.add(WaypointXZ(132.0f, 46.2f))
                list.add(WaypointXZ(132.0f, 68.0f))
                if (dest.isLoadingBay) {
                    val stage = bayStagingPoint(dest)
                    list.add(WaypointXZ(stage.x + 3.2f, 68.0f))
                    list.add(stage)
                } else {
                    list.add(WaypointXZ(146.0f, 68.0f))
                    list.add(WaypointXZ(146.0f, 112.0f))
                    list.add(WaypointXZ(dest.x, 112.0f))
                    list.add(WaypointXZ(dest.x, dest.z))
                }
            }
            LogisticsFleetType.EQUIPMENT_SUPPLY -> {
                list.add(WaypointXZ(132.0f, 46.2f))
                list.add(WaypointXZ(132.0f, 68.0f))
                list.add(WaypointXZ(220.0f, 68.0f))
                if (dest.isLoadingBay) {
                    val stage = bayStagingPoint(dest)
                    list.add(WaypointXZ(220.0f, 93.0f))
                    list.add(WaypointXZ(stage.x + 3.2f, 93.0f))
                    list.add(stage)
                } else {
                    list.add(WaypointXZ(220.0f, 134.0f))
                    list.add(WaypointXZ(dest.x, 134.0f))
                    list.add(WaypointXZ(dest.x, dest.z))
                }
            }
            LogisticsFleetType.SOLDIER_TRANSPORT -> {
                if (dest.isLoadingBay) {
                    val stage = bayStagingPoint(dest)
                    list.add(WaypointXZ(stage.x - 3.0f, 49.8f))
                    list.add(stage)
                } else {
                    list.add(WaypointXZ(dest.x, 49.8f))
                    list.add(WaypointXZ(dest.x, dest.z))
                }
            }
        }
        return list
    }

    private fun shortestAngleDiff(from: Float, to: Float): Float {
        var diff = ((to - from + 540f) % 360f) - 180f
        if (diff < -180f) diff += 360f
        return diff
    }

    private fun lerpAngle(from: Float, to: Float, alpha: Float): Float {
        return from + shortestAngleDiff(from, to) * alpha
    }
}
