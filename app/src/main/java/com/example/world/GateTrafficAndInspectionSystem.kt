package com.example.world

import com.example.engine.LodTier
import com.example.engine.MaterialType
import com.example.engine.MeshBuilder
import com.example.engine.SectorRenderChunk
import kotlin.math.abs
import kotlin.math.exp

/**
 * Phase 09: Active Main Base Entrance Traffic, Checkpoint Inspection & Animated Boom Barriers.
 *
 * - Dedicated Entry Lane (X = +4.2f, Northbound Z: 275 -> 120 -> 58)
 * - Dedicated Exit Lane  (X = -4.2f, Southbound Z: 58 -> 120 -> 275)
 * - Strict bumper-to-bumper safe lane queuing (>= 11.2m center spacing) prevents collisions.
 * - Smooth mechanical boom barrier animation (0 deg closed .. 82 deg open) with vehicle clearance
 *   detection so barriers NEVER close while any traffic or player vehicle is inside the gate zone.
 * - Strictly fictional administrative inspection data (personnel count or abstract supply category).
 */
enum class GateTrafficVehicleType(
    val displayEn: String,
    val displayAr: String,
    val renderCategory: VehicleCategory,
    val isPersonnelTransport: Boolean
) {
    PERSONNEL_TRANSPORT(
        displayEn = "Personnel Transport",
        displayAr = "ناقلة أفراد",
        renderCategory = VehicleCategory.PERSONNEL_CARRIER,
        isPersonnelTransport = true
    ),
    SUPPLY_TRUCK(
        displayEn = "Supply Truck",
        displayAr = "شاحنة إمداد",
        renderCategory = VehicleCategory.TRANSPORT_TRUCK,
        isPersonnelTransport = false
    ),
    MILITARY_TRANSPORT(
        displayEn = "Base Transport Utility",
        displayAr = "مركبة نقل عسكرية",
        renderCategory = VehicleCategory.UTILITY_4X4,
        isPersonnelTransport = true
    ),
    MAINTENANCE_VAN(
        displayEn = "Maintenance Van",
        displayAr = "شاحنة صيانة",
        renderCategory = VehicleCategory.SUPPORT_VAN,
        isPersonnelTransport = false
    ),
    ADMIN_UTILITY(
        displayEn = "Field Logistics Truck",
        displayAr = "شاحنة خدمات لوجستية",
        renderCategory = VehicleCategory.MAINTENANCE_TRUCK,
        isPersonnelTransport = false
    )
}

enum class TrafficDirection {
    INCOMING,
    OUTGOING
}

enum class InspectionStatus {
    APPROACHING,
    PENDING_INSPECTION,
    APPROVED,
    DENIED,
    CLEARING,
    EXITED
}

data class GateInspectionRecord(
    val id: Int,
    val vehicleCode: String,
    val vehicleType: GateTrafficVehicleType,
    val direction: TrafficDirection,
    val passengerCount: Int?,
    val supplyCategoryEn: String?,
    val supplyCategoryAr: String?,
    val supplyQtyLabel: String?,
    val status: InspectionStatus,
    val clockLabel: String
)

class ActiveGateVehicle(
    val id: Int,
    val vehicleCode: String,
    val type: GateTrafficVehicleType,
    val direction: TrafficDirection,
    var x: Float,
    var z: Float,
    var yawDeg: Float,
    var speedMps: Float = 0f,
    var wheelSpinDeg: Float = 0f,
    val passengerCount: Int?,
    val supplyCategoryEn: String?,
    val supplyCategoryAr: String?,
    val supplyQtyLabel: String?,
    var status: InspectionStatus = InspectionStatus.APPROACHING,
    var inspectionTimerSec: Float = 0f,
    var reversingOut: Boolean = false,
    var stuckTimerSec: Float = 0f,
    var bypassTimerSec: Float = 0f,
    var lastProgressZ: Float = z
) {
    fun toRecord(clockLabel: String): GateInspectionRecord = GateInspectionRecord(
        id = id,
        vehicleCode = vehicleCode,
        vehicleType = type,
        direction = direction,
        passengerCount = passengerCount,
        supplyCategoryEn = supplyCategoryEn,
        supplyCategoryAr = supplyCategoryAr,
        supplyQtyLabel = supplyQtyLabel,
        status = status,
        clockLabel = clockLabel
    )
}

class GateBarrierMeshes(
    val entryBarrierArm: SectorRenderChunk,
    val exitBarrierArm: SectorRenderChunk
) {
    fun release() {
        entryBarrierArm.release()
        exitBarrierArm.release()
    }
}

class GateTrafficAndInspectionSystem {

    companion object {
        const val GATE_Z = 120.0f
        const val ENTRY_LANE_X = 4.2f
        const val EXIT_LANE_X = -4.2f
        const val ENTRY_STOP_Z = 128.2f
        const val EXIT_STOP_Z = 112.0f
        const val SPAWN_FAR_Z = 278.0f
        const val BASE_STAGING_Z = 60.0f
        const val SAFE_QUEUE_SPACING = 12.0f

        // Barrier pivot world positions (matching yellow motor pedestals in BaseCoreZonesBuilder)
        const val ENTRY_BARRIER_PIVOT_X = 0.35f
        const val ENTRY_BARRIER_PIVOT_Y = 1.12f
        const val ENTRY_BARRIER_PIVOT_Z = 118.8f // gz - 1.2f

        const val EXIT_BARRIER_PIVOT_X = -0.35f
        const val EXIT_BARRIER_PIVOT_Y = 1.12f
        const val EXIT_BARRIER_PIVOT_Z = 122.8f // gz + 2.8f

        // Clearance zone around barrier booms: barriers NEVER close while occupied
        const val BARRIER_CLEARANCE_Z_MIN = 114.2f
        const val BARRIER_CLEARANCE_Z_MAX = 126.4f

        const val BARRIER_OPEN_ANGLE_DEG = 82.0f
        const val AUTO_APPROVE_TIMEOUT_SEC = 16.0f
    }

    val activeVehicles = ArrayList<ActiveGateVehicle>()

    @Volatile var entryBarrierAngleDeg: Float = 0f
    @Volatile var exitBarrierAngleDeg: Float = 0f

    @Volatile var pendingInspection: GateInspectionRecord? = null
    @Volatile var totalApprovedCount: Int = 0
    @Volatile var totalDeniedCount: Int = 0
    @Volatile var totalOutgoingCount: Int = 0

    // Inspector NPC target position beside stopped vehicle cab (no clipping)
    @Volatile var inspectorTargetX: Float = 7.4f
    @Volatile var inspectorTargetZ: Float = 126.8f
    @Volatile var inspectorTargetYawDeg: Float = -90f
    @Volatile var inspectorActive: Boolean = false

    private val incomingLogList = ArrayList<GateInspectionRecord>()
    private val outgoingLogList = ArrayList<GateInspectionRecord>()

    private var nextVehicleId = 101
    private var incomingSpawnCooldown = 2.0f
    private var outgoingSpawnCooldown = 7.5f
    private var entryBarrierHoldOpenTimer = 0f
    private var exitBarrierHoldOpenTimer = 0f
    private var seedCounter = 0

    private val fictionalSupplies = listOf(
        Triple("General Supplies", "إمدادات عامة", "14 Crates"),
        Triple("Maintenance Parts", "قطع صيانة", "9 Units"),
        Triple("Field Provisions", "مؤن ميدانية", "18 Packs"),
        Triple("Medical & Utility Kits", "مستلزمات طبية وخدمية", "10 Cases"),
        Triple("Base Construction Materials", "مواد إنشاءات وصيانة", "6 Pallets")
    )

    init {
        // Seed one incoming and one outgoing vehicle so the gate is alive shortly after startup
        spawnTrafficVehicle(TrafficDirection.INCOMING, startZ = 164f)
        spawnTrafficVehicle(TrafficDirection.OUTGOING, startZ = 78f)
    }

    fun recentIncomingLogs(): List<GateInspectionRecord> = incomingLogList.toList()
    fun recentOutgoingLogs(): List<GateInspectionRecord> = outgoingLogList.toList()

    fun incomingQueueCount(): Int = activeVehicles.count {
        it.direction == TrafficDirection.INCOMING && !it.reversingOut && it.z > GATE_Z - 4f
    }

    fun outgoingQueueCount(): Int = activeVehicles.count {
        it.direction == TrafficDirection.OUTGOING && it.z < GATE_Z + 12f
    }

    fun approvePendingInspection(clockLabel: String): Boolean {
        val pending = activeVehicles.firstOrNull {
            it.direction == TrafficDirection.INCOMING && it.status == InspectionStatus.PENDING_INSPECTION
        } ?: return false
        pending.status = InspectionStatus.APPROVED
        entryBarrierHoldOpenTimer = 5.5f
        totalApprovedCount++
        recordIncomingLog(pending.toRecord(clockLabel))
        pendingInspection = null
        return true
    }

    fun denyPendingInspection(clockLabel: String): Boolean {
        val pending = activeVehicles.firstOrNull {
            it.direction == TrafficDirection.INCOMING && it.status == InspectionStatus.PENDING_INSPECTION
        } ?: return false
        pending.status = InspectionStatus.DENIED
        pending.reversingOut = true
        totalDeniedCount++
        recordIncomingLog(pending.toRecord(clockLabel))
        pendingInspection = null
        return true
    }

    private fun recordIncomingLog(rec: GateInspectionRecord) {
        incomingLogList.add(0, rec)
        while (incomingLogList.size > 12) incomingLogList.removeAt(incomingLogList.lastIndex)
    }

    private fun recordOutgoingLog(rec: GateInspectionRecord) {
        outgoingLogList.add(0, rec)
        while (outgoingLogList.size > 12) outgoingLogList.removeAt(outgoingLogList.lastIndex)
    }

    fun update(
        dt: Float,
        clockLabel: String,
        playerX: Float,
        playerZ: Float,
        drivableVehicles: List<DrivableVehicle>,
        logisticsEntryBusy: Boolean = false,
        logisticsExitBusy: Boolean = false,
        worldTimeHours: Float = 10.0f
    ) {
        val clampedDt = dt.coerceIn(0f, 0.1f)
        val routineTrafficAllowed = LogisticsTrafficManager.phaseForTime(worldTimeHours) == DailyLogisticsPhase.ACTIVE_DAYTIME

        // 1. Continuous Traffic Spawning during daytime schedule (05:45..16:30); pauses cleanly for afternoon cutoff & night!
        if (routineTrafficAllowed) {
            incomingSpawnCooldown -= clampedDt
            if (incomingSpawnCooldown <= 0f) {
                val incomingCount = activeVehicles.count { it.direction == TrafficDirection.INCOMING }
                val spawnClear = activeVehicles.none {
                    it.direction == TrafficDirection.INCOMING && abs(it.z - SPAWN_FAR_Z) < SAFE_QUEUE_SPACING * 1.4f
                }
                if (incomingCount < 3 && spawnClear) {
                    spawnTrafficVehicle(TrafficDirection.INCOMING, startZ = SPAWN_FAR_Z)
                }
                incomingSpawnCooldown = 14.5f
            }

            outgoingSpawnCooldown -= clampedDt
            if (outgoingSpawnCooldown <= 0f) {
                val outgoingCount = activeVehicles.count { it.direction == TrafficDirection.OUTGOING }
                val spawnClear = activeVehicles.none {
                    it.direction == TrafficDirection.OUTGOING && abs(it.z - BASE_STAGING_Z) < SAFE_QUEUE_SPACING * 1.4f
                }
                if (outgoingCount < 2 && spawnClear) {
                    spawnTrafficVehicle(TrafficDirection.OUTGOING, startZ = BASE_STAGING_Z)
                }
                outgoingSpawnCooldown = 19.0f
            }
        } else if (LogisticsTrafficManager.phaseForTime(worldTimeHours) == DailyLogisticsPhase.NIGHT_SHUTDOWN) {
            // During night shutdown (18:00..05:45), clear distant routine non-emergency convoys so the base entrance stays calm under night security
            activeVehicles.removeAll { it.status == InspectionStatus.APPROACHING && it.z > GATE_Z + 18f }
        }

        // 2. Check Vehicle Clearance Sensors for Entry & Exit Lanes (includes player + all drivable + logistics vehicles!)
        var entryLaneOccupiedInGate = logisticsEntryBusy
        var exitLaneOccupiedInGate = logisticsExitBusy
        var playerApproachingEntry = logisticsEntryBusy
        var playerApproachingExit = logisticsExitBusy

        // Player on foot or driving near Main Gate gets automatic smooth barrier opening
        if (playerZ in (BARRIER_CLEARANCE_Z_MIN - 2f)..(BARRIER_CLEARANCE_Z_MAX + 2f) && abs(playerX) < 7.8f) {
            if (playerX >= -0.4f) entryLaneOccupiedInGate = true else exitLaneOccupiedInGate = true
        }
        if (playerZ in 110f..132f && playerX in 0.2f..7.8f) playerApproachingEntry = true
        if (playerZ in 108f..130f && playerX in -7.8f..-0.2f) playerApproachingExit = true

        for (v in drivableVehicles) {
            if (v.z in BARRIER_CLEARANCE_Z_MIN..BARRIER_CLEARANCE_Z_MAX && abs(v.x) < 8.2f) {
                if (v.x >= 0f) entryLaneOccupiedInGate = true else exitLaneOccupiedInGate = true
            }
            if (v.isOccupied) {
                if (v.z in 106f..136f && v.x in -0.5f..8.0f) playerApproachingEntry = true
                if (v.z in 104f..134f && v.x in -8.0f..0.5f) playerApproachingExit = true
            }
        }

        // 3. Determine Barrier Targets & Update Active Traffic Vehicles
        var needEntryBarrierOpen = playerApproachingEntry || entryBarrierHoldOpenTimer > 0f
        var needExitBarrierOpen = playerApproachingExit || exitBarrierHoldOpenTimer > 0f

        entryBarrierHoldOpenTimer = (entryBarrierHoldOpenTimer - clampedDt).coerceAtLeast(0f)
        exitBarrierHoldOpenTimer = (exitBarrierHoldOpenTimer - clampedDt).coerceAtLeast(0f)

        var currentPending: ActiveGateVehicle? = null
        val toRemove = ArrayList<ActiveGateVehicle>()

        // Process Incoming Vehicles (Northbound, Z decreasing along X = +4.2f)
        val incomingList = activeVehicles.filter { it.direction == TrafficDirection.INCOMING }
        for (veh in incomingList) {
            if (veh.z in BARRIER_CLEARANCE_Z_MIN..BARRIER_CLEARANCE_Z_MAX && !veh.reversingOut) {
                entryLaneOccupiedInGate = true
            }

            if (veh.reversingOut) {
                // Denied vehicle safely reverses / turns back South down desert road
                veh.yawDeg = 0f
                val targetSpeed = 6.2f
                veh.speedMps += (targetSpeed - veh.speedMps) * (1f - exp(-3.5f * clampedDt))
                veh.z += veh.speedMps * clampedDt
                veh.wheelSpinDeg = (veh.wheelSpinDeg + veh.speedMps * clampedDt * 95f) % 360f
                if (veh.z > SPAWN_FAR_Z + 12f) {
                    veh.status = InspectionStatus.EXITED
                    toRemove.add(veh)
                }
                continue
            }

            // Find closest vehicle ahead on the entry lane (smaller Z)
            var minAheadGap = 999f
            for (other in incomingList) {
                if (other === veh || other.reversingOut) continue
                val gap = veh.z - other.z
                if (gap > 0f && gap < minAheadGap) minAheadGap = gap
            }
            // Also yield to player or drivable vehicles stopped in the lane
            for (dv in drivableVehicles) {
                if (abs(dv.x - ENTRY_LANE_X) < 3.4f) {
                    val gap = veh.z - dv.z
                    if (gap > 0f && gap < minAheadGap) minAheadGap = gap
                }
            }

            val mustStopForQueue = minAheadGap < SAFE_QUEUE_SPACING && veh.bypassTimerSec <= 0f
            val atStopLine = veh.z <= ENTRY_STOP_Z + 0.6f && veh.z >= ENTRY_STOP_Z - 2.2f

            var targetSpeed = 11.5f
            when (veh.status) {
                InspectionStatus.APPROACHING -> {
                    if (veh.z <= ENTRY_STOP_Z + 0.4f && veh.z > GATE_Z) {
                        veh.z = ENTRY_STOP_Z
                        veh.status = InspectionStatus.PENDING_INSPECTION
                        veh.inspectionTimerSec = 0f
                        targetSpeed = 0f
                    } else if (veh.z < ENTRY_STOP_Z + 16f) {
                        targetSpeed = 4.6f
                    }
                }
                InspectionStatus.PENDING_INSPECTION -> {
                    targetSpeed = 0f
                    veh.inspectionTimerSec += clampedDt
                    currentPending = veh
                    // Timed automatic guard clearance so traffic never stalls permanently when player is elsewhere
                    if (veh.inspectionTimerSec >= AUTO_APPROVE_TIMEOUT_SEC) {
                        veh.status = InspectionStatus.APPROVED
                        entryBarrierHoldOpenTimer = 5.5f
                        totalApprovedCount++
                        recordIncomingLog(veh.toRecord(clockLabel))
                    }
                }
                InspectionStatus.APPROVED -> {
                    needEntryBarrierOpen = true
                    if (entryBarrierAngleDeg < 66f && veh.z > GATE_Z + 1.5f) {
                        targetSpeed = 0f
                    } else {
                        targetSpeed = 9.2f
                        if (veh.z < GATE_Z - 6.5f) {
                            veh.status = InspectionStatus.CLEARING
                        }
                    }
                }
                InspectionStatus.CLEARING -> {
                    targetSpeed = 12.0f
                    if (veh.z <= BASE_STAGING_Z) {
                        veh.status = InspectionStatus.EXITED
                        toRemove.add(veh)
                    }
                }
                else -> targetSpeed = 0f
            }

            if (mustStopForQueue || (atStopLine && veh.status == InspectionStatus.PENDING_INSPECTION)) {
                targetSpeed = 0f
            }

            // Update 11: Stuck detection & gentle lateral bypass recovery if a parked obstacle blocks the entry lane
            if (veh.status != InspectionStatus.PENDING_INSPECTION) {
                if (abs(veh.z - veh.lastProgressZ) > 0.5f) {
                    veh.lastProgressZ = veh.z
                    veh.stuckTimerSec = 0f
                } else {
                    veh.stuckTimerSec += clampedDt
                    if (veh.stuckTimerSec > 5.5f) {
                        veh.stuckTimerSec = 0f
                        veh.bypassTimerSec = 3.0f
                    }
                }
            }
            if (veh.bypassTimerSec > 0f) {
                veh.bypassTimerSec = (veh.bypassTimerSec - clampedDt).coerceAtLeast(0f)
                val targetX = ENTRY_LANE_X + 1.85f
                veh.x += (targetX - veh.x) * (1f - exp(-3.5f * clampedDt))
            } else {
                veh.x += (ENTRY_LANE_X - veh.x) * (1f - exp(-3.5f * clampedDt))
            }

            veh.speedMps += (targetSpeed - veh.speedMps) * (1f - exp(-5.6f * clampedDt))
            if (veh.speedMps < 0.05f) veh.speedMps = 0f
            veh.yawDeg = 180f // Facing North (-Z)
            veh.z -= veh.speedMps * clampedDt
            veh.wheelSpinDeg = (veh.wheelSpinDeg + veh.speedMps * clampedDt * 95f) % 360f
        }

        // Process Outgoing Vehicles (Southbound, Z increasing along X = -4.2f)
        val outgoingList = activeVehicles.filter { it.direction == TrafficDirection.OUTGOING }
        for (veh in outgoingList) {
            if (veh.z in BARRIER_CLEARANCE_Z_MIN..BARRIER_CLEARANCE_Z_MAX) {
                exitLaneOccupiedInGate = true
            }

            var minAheadGap = 999f
            for (other in outgoingList) {
                if (other === veh) continue
                val gap = other.z - veh.z
                if (gap > 0f && gap < minAheadGap) minAheadGap = gap
            }
            for (dv in drivableVehicles) {
                if (abs(dv.x - EXIT_LANE_X) < 3.4f) {
                    val gap = dv.z - veh.z
                    if (gap > 0f && gap < minAheadGap) minAheadGap = gap
                }
            }

            val mustStopForQueue = minAheadGap < SAFE_QUEUE_SPACING && veh.bypassTimerSec <= 0f
            var targetSpeed = 11.8f

            when (veh.status) {
                InspectionStatus.APPROACHING -> {
                    if (veh.z >= EXIT_STOP_Z - 0.4f && veh.z < GATE_Z) {
                        veh.z = EXIT_STOP_Z
                        veh.status = InspectionStatus.PENDING_INSPECTION
                        veh.inspectionTimerSec = 0f
                        targetSpeed = 0f
                    } else if (veh.z > EXIT_STOP_Z - 16f) {
                        targetSpeed = 4.8f
                    }
                }
                InspectionStatus.PENDING_INSPECTION -> {
                    targetSpeed = 0f
                    veh.inspectionTimerSec += clampedDt
                    // Outgoing guard check completes cleanly in 3.0 seconds and logs exit
                    if (veh.inspectionTimerSec >= 3.0f) {
                        veh.status = InspectionStatus.APPROVED
                        exitBarrierHoldOpenTimer = 5.0f
                        totalOutgoingCount++
                        recordOutgoingLog(veh.toRecord(clockLabel))
                    }
                }
                InspectionStatus.APPROVED -> {
                    needExitBarrierOpen = true
                    if (exitBarrierAngleDeg < 66f && veh.z < GATE_Z - 1.5f) {
                        targetSpeed = 0f
                    } else {
                        targetSpeed = 9.6f
                        if (veh.z > GATE_Z + 7.5f) {
                            veh.status = InspectionStatus.CLEARING
                        }
                    }
                }
                InspectionStatus.CLEARING -> {
                    targetSpeed = 13.5f
                    if (veh.z >= SPAWN_FAR_Z + 12f) {
                        veh.status = InspectionStatus.EXITED
                        toRemove.add(veh)
                    }
                }
                else -> targetSpeed = 0f
            }

            if (mustStopForQueue) targetSpeed = 0f

            if (veh.status != InspectionStatus.PENDING_INSPECTION) {
                if (abs(veh.z - veh.lastProgressZ) > 0.5f) {
                    veh.lastProgressZ = veh.z
                    veh.stuckTimerSec = 0f
                } else {
                    veh.stuckTimerSec += clampedDt
                    if (veh.stuckTimerSec > 5.5f) {
                        veh.stuckTimerSec = 0f
                        veh.bypassTimerSec = 3.0f
                    }
                }
            }
            if (veh.bypassTimerSec > 0f) {
                veh.bypassTimerSec = (veh.bypassTimerSec - clampedDt).coerceAtLeast(0f)
                val targetX = EXIT_LANE_X - 1.85f
                veh.x += (targetX - veh.x) * (1f - exp(-3.5f * clampedDt))
            } else {
                veh.x += (EXIT_LANE_X - veh.x) * (1f - exp(-3.5f * clampedDt))
            }

            veh.speedMps += (targetSpeed - veh.speedMps) * (1f - exp(-5.6f * clampedDt))
            if (veh.speedMps < 0.05f) veh.speedMps = 0f
            veh.yawDeg = 0f // Facing South (+Z)
            veh.z += veh.speedMps * clampedDt
            veh.wheelSpinDeg = (veh.wheelSpinDeg + veh.speedMps * clampedDt * 95f) % 360f
        }

        if (toRemove.isNotEmpty()) {
            activeVehicles.removeAll(toRemove.toSet())
        }

        // 4. Update Pending Inspection Snapshot & Inspector NPC Target Position (zero cab clipping!)
        if (currentPending != null) {
            pendingInspection = currentPending.toRecord(clockLabel)
            inspectorActive = true
            // Stand cleanly outside the right passenger/cab side of the stopped vehicle (+X = 4.2 + 2.45 = 6.65f)
            inspectorTargetX = ENTRY_LANE_X + currentPending.type.renderCategory.halfWidth + 1.18f
            inspectorTargetZ = currentPending.z - 0.85f
            inspectorTargetYawDeg = -90f
        } else {
            pendingInspection = null
            inspectorActive = false
            inspectorTargetX = 7.2f
            inspectorTargetZ = 124.2f
            inspectorTargetYawDeg = -135f
        }

        // 5. Smooth Mechanical Boom Barrier Animation with Mandatory Vehicle Clearance Protection
        val targetEntryAngle = if (needEntryBarrierOpen || entryLaneOccupiedInGate) BARRIER_OPEN_ANGLE_DEG else 0f
        val targetExitAngle = if (needExitBarrierOpen || exitLaneOccupiedInGate) BARRIER_OPEN_ANGLE_DEG else 0f

        val barrierAlpha = 1f - exp(-4.2f * clampedDt)
        entryBarrierAngleDeg += (targetEntryAngle - entryBarrierAngleDeg) * barrierAlpha
        exitBarrierAngleDeg += (targetExitAngle - exitBarrierAngleDeg) * barrierAlpha
    }

    private fun spawnTrafficVehicle(direction: TrafficDirection, startZ: Float) {
        val types = GateTrafficVehicleType.entries
        val type = types[seedCounter % types.size]
        seedCounter++
        val id = nextVehicleId++
        val code = "${type.renderCategory.shortCode}-$id"

        val passengers: Int?
        val supplyEn: String?
        val supplyAr: String?
        val supplyQty: String?

        if (type.isPersonnelTransport) {
            passengers = 2 + (seedCounter * 3) % 7
            supplyEn = null
            supplyAr = null
            supplyQty = null
        } else {
            passengers = null
            val supply = fictionalSupplies[seedCounter % fictionalSupplies.size]
            supplyEn = supply.first
            supplyAr = supply.second
            supplyQty = supply.third
        }

        val laneX = if (direction == TrafficDirection.INCOMING) ENTRY_LANE_X else EXIT_LANE_X
        val yaw = if (direction == TrafficDirection.INCOMING) 180f else 0f

        activeVehicles.add(
            ActiveGateVehicle(
                id = id,
                vehicleCode = code,
                type = type,
                direction = direction,
                x = laneX,
                z = startZ,
                yawDeg = yaw,
                passengerCount = passengers,
                supplyCategoryEn = supplyEn,
                supplyCategoryAr = supplyAr,
                supplyQtyLabel = supplyQty
            )
        )
    }

    /**
     * Builds the dynamic mechanical red/white striped boom barrier arms anchored at local origin (0,0,0).
     * Entry arm extends along +X (0..+5.4m); Exit arm extends along -X (0..-5.4m).
     * Rotating around Z lifts the arm smoothly upward from 0° (closed horizontal) to 82° (open vertical).
     */
    fun buildBarrierMeshes(): GateBarrierMeshes {
        fun buildArm(dirSign: Float, name: String): SectorRenderChunk {
            val mb = MeshBuilder(name)
            // Pivot hinge collar & counterweight box
            mb.addBox(-dirSign * 0.28f, -0.06f, 0f, 0.52f, 0.22f, 0.22f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
            // Striped red/white aluminum boom segments spanning 5.3m across the lane
            val segLen = 0.88f
            for (i in 0 until 6) {
                val cx = dirSign * (0.48f + i * segLen)
                val col = if (i % 2 == 0) Palette.HAZARD_RED else Palette.MARKING_WHITE
                mb.addBox(cx, -0.06f, 0f, segLen - 0.02f, 0.13f, 0.10f, MaterialType.MARKING_PAINT, col[0], col[1], col[2], 0f, 1f, LodTier.DETAIL)
            }
            // Tip warning reflector light
            mb.addBox(dirSign * 5.42f, -0.05f, 0f, 0.16f, 0.12f, 0.12f, MaterialType.EMISSIVE_LIGHT, Palette.BEACON_RED[0], Palette.BEACON_RED[1], Palette.BEACON_RED[2], 0f, 1f, LodTier.DETAIL)
            return mb.buildAndUpload()
        }

        return GateBarrierMeshes(
            entryBarrierArm = buildArm(1f, "gate_entry_barrier_arm"),
            exitBarrierArm = buildArm(-1f, "gate_exit_barrier_arm")
        )
    }
}
