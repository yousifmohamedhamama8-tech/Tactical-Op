package com.example.world

import com.example.engine.AABB
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

enum class VehicleCategory(
    val displayName: String,
    val shortCode: String,
    val maxForwardSpeed: Float,
    val maxReverseSpeed: Float,
    val accelRate: Float,
    val brakeRate: Float,
    val turnRateDeg: Float,
    val halfWidth: Float,
    val halfLength: Float,
    val wheelRadius: Float,
    val seatLocalX: Float,
    val seatLocalY: Float,
    val seatLocalZ: Float,
    val isTracked: Boolean = false,
    val passengerCapacity: Int = 0
) {
    TRANSPORT_TRUCK(
        displayName = "M-600 Troop Cargo Truck",
        shortCode = "M-600",
        maxForwardSpeed = 16.5f,
        maxReverseSpeed = 6.0f,
        accelRate = 7.2f,
        brakeRate = 16.0f,
        turnRateDeg = 54f,
        halfWidth = 1.28f,
        halfLength = 3.55f,
        wheelRadius = 0.56f,
        seatLocalX = -0.45f,
        seatLocalY = 1.18f,
        seatLocalZ = 1.65f,
        isTracked = false,
        passengerCapacity = 8
    ),
    UTILITY_4X4(
        displayName = "V-44 Tactical Utility 4x4",
        shortCode = "V-44",
        maxForwardSpeed = 20.5f,
        maxReverseSpeed = 7.5f,
        accelRate = 10.5f,
        brakeRate = 20.0f,
        turnRateDeg = 68f,
        halfWidth = 1.08f,
        halfLength = 2.35f,
        wheelRadius = 0.44f,
        seatLocalX = -0.38f,
        seatLocalY = 0.88f,
        seatLocalZ = 0.45f
    ),
    PERSONNEL_CARRIER(
        displayName = "APC-8 Personnel Carrier",
        shortCode = "APC-8",
        maxForwardSpeed = 15.0f,
        maxReverseSpeed = 5.5f,
        accelRate = 6.5f,
        brakeRate = 15.0f,
        turnRateDeg = 48f,
        halfWidth = 1.42f,
        halfLength = 3.30f,
        wheelRadius = 0.54f,
        seatLocalX = -0.42f,
        seatLocalY = 1.24f,
        seatLocalZ = 1.35f,
        isTracked = false,
        passengerCapacity = 6
    ),
    MAINTENANCE_TRUCK(
        displayName = "MV-20 Field Recovery Truck",
        shortCode = "MV-20",
        maxForwardSpeed = 15.5f,
        maxReverseSpeed = 5.8f,
        accelRate = 6.8f,
        brakeRate = 16.0f,
        turnRateDeg = 52f,
        halfWidth = 1.25f,
        halfLength = 3.25f,
        wheelRadius = 0.52f,
        seatLocalX = -0.44f,
        seatLocalY = 1.15f,
        seatLocalZ = 1.45f
    ),
    HEAVY_HAULER(
        displayName = "HT-10 Heavy Logistics Hauler",
        shortCode = "HT-10",
        maxForwardSpeed = 13.5f,
        maxReverseSpeed = 4.8f,
        accelRate = 5.4f,
        brakeRate = 13.5f,
        turnRateDeg = 42f,
        halfWidth = 1.46f,
        halfLength = 4.10f,
        wheelRadius = 0.60f,
        seatLocalX = -0.48f,
        seatLocalY = 1.32f,
        seatLocalZ = 2.25f
    ),
    SUPPORT_VAN(
        displayName = "SV-9 Mobile Comms Support",
        shortCode = "SV-9",
        maxForwardSpeed = 18.0f,
        maxReverseSpeed = 6.8f,
        accelRate = 8.4f,
        brakeRate = 18.0f,
        turnRateDeg = 60f,
        halfWidth = 1.14f,
        halfLength = 2.75f,
        wheelRadius = 0.46f,
        seatLocalX = -0.40f,
        seatLocalY = 0.98f,
        seatLocalZ = 0.95f
    ),
    // Phase 09: 3 Visually Distinct Fictional Military Tracked Tanks (Non-combat administrative simulation)
    MBT_FALCON(
        displayName = "F-90 Falcon Main Tank",
        shortCode = "F-90",
        maxForwardSpeed = 13.8f,
        maxReverseSpeed = 5.0f,
        accelRate = 5.8f,
        brakeRate = 14.5f,
        turnRateDeg = 46f,
        halfWidth = 1.62f,
        halfLength = 3.65f,
        wheelRadius = 0.44f,
        seatLocalX = 0.0f,
        seatLocalY = 1.04f,
        seatLocalZ = 1.85f,
        isTracked = true
    ),
    LT_JACKAL(
        displayName = "J-24 Jackal Recon Tank",
        shortCode = "J-24",
        maxForwardSpeed = 16.8f,
        maxReverseSpeed = 6.2f,
        accelRate = 7.6f,
        brakeRate = 17.0f,
        turnRateDeg = 58f,
        halfWidth = 1.38f,
        halfLength = 2.95f,
        wheelRadius = 0.38f,
        seatLocalX = -0.30f,
        seatLocalY = 0.96f,
        seatLocalZ = 1.45f,
        isTracked = true
    ),
    HBT_TITAN(
        displayName = "T-12 Titan Heavy Tank",
        shortCode = "T-12",
        maxForwardSpeed = 11.8f,
        maxReverseSpeed = 4.4f,
        accelRate = 4.9f,
        brakeRate = 13.5f,
        turnRateDeg = 40f,
        halfWidth = 1.72f,
        halfLength = 3.95f,
        wheelRadius = 0.48f,
        seatLocalX = 0.0f,
        seatLocalY = 1.12f,
        seatLocalZ = 2.02f,
        isTracked = true
    )
}

data class WheelMount(
    val localX: Float,
    val localY: Float,
    val localZ: Float,
    val isSteerable: Boolean
)

class DrivableVehicle(
    val id: String,
    val category: VehicleCategory,
    var x: Float,
    var z: Float,
    var yawDeg: Float,
    val wheelMounts: List<WheelMount>
) {
    @Volatile var speedMps: Float = 0f
    @Volatile var steerAngleDeg: Float = 0f
    @Volatile var wheelSpinDeg: Float = 0f
    @Volatile var suspensionPitchDeg: Float = 0f
    @Volatile var suspensionRollDeg: Float = 0f
    @Volatile var isOccupied: Boolean = false
    @Volatile var isBraking: Boolean = false
    @Volatile var isReversing: Boolean = false
    @Volatile var headlightsOn: Boolean = false
    @Volatile var leftTurnSignalOn: Boolean = false
    @Volatile var rightTurnSignalOn: Boolean = false
    @Volatile var rpmNorm: Float = 0.18f
    @Volatile var fuelPercent: Float = 88f
    @Volatile var engineTempC: Float = 82f
    @Volatile var batteryVolts: Float = 13.8f
    @Volatile var conditionPercent: Float = 96f

    // Phase 07: Exponentially smoothed physical 3D gauge needle fractions [0..1] (zero sudden jumps)
    @Volatile var smoothSpeedFrac: Float = 0f
    @Volatile var smoothRpmFrac: Float = 0.18f
    @Volatile var smoothFuelFrac: Float = 0.88f
    @Volatile var smoothTempFrac: Float = 0.46f
    @Volatile var smoothBattFrac: Float = 0.63f

    // Phase 09: Adjustable 3D Driver Seat Offsets (clamped to safe ergonomic bounds per vehicle)
    @Volatile var seatForeAftOffset: Float = 0f
    @Volatile var seatHeightOffset: Float = 0f

    private val pushScratch = FloatArray(2)

    fun adjustDriverSeat(deltaForeAft: Float, deltaHeight: Float) {
        seatForeAftOffset = (seatForeAftOffset + deltaForeAft)
            .coerceIn(com.example.engine.SeatAdjustment.MIN_FORE_AFT, com.example.engine.SeatAdjustment.MAX_FORE_AFT)
        seatHeightOffset = (seatHeightOffset + deltaHeight)
            .coerceIn(com.example.engine.SeatAdjustment.MIN_HEIGHT, com.example.engine.SeatAdjustment.MAX_HEIGHT)
    }

    fun applySeatAdjustment(adj: com.example.engine.SeatAdjustment) {
        val safe = adj.clamped()
        seatForeAftOffset = safe.foreAft
        seatHeightOffset = safe.height
    }

    fun currentSeatAdjustment(): com.example.engine.SeatAdjustment =
        com.example.engine.SeatAdjustment(seatForeAftOffset, seatHeightOffset).clamped()

    fun distanceTo(px: Float, pz: Float): Float = hypot(px - x, pz - z)

    fun speedKmh(): Int = (abs(speedMps) * 3.6f).toInt()

    fun exactSpeedKmh(): Float = abs(speedMps) * 3.6f

    fun gearCode(): String = when {
        isReversing -> "R"
        abs(speedMps) > 0.25f -> "D"
        else -> "N"
    }

    fun toggleLeftTurnSignal() {
        leftTurnSignalOn = !leftTurnSignalOn
        if (leftTurnSignalOn) rightTurnSignalOn = false
    }

    fun toggleRightTurnSignal() {
        rightTurnSignalOn = !rightTurnSignalOn
        if (rightTurnSignalOn) leftTurnSignalOn = false
    }

    fun localToWorld(lx: Float, ly: Float, lz: Float): Triple<Float, Float, Float> {
        val rad = yawDeg * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val wx = x + lx * cosA + lz * sinA
        val wz = z - lx * sinA + lz * cosA
        return Triple(wx, ly, wz)
    }

    fun driverSeatWorldPos(): Triple<Float, Float, Float> =
        localToWorld(
            category.seatLocalX,
            category.seatLocalY + seatHeightOffset,
            category.seatLocalZ + seatForeAftOffset
        )

    /**
     * Phase 06/09 Interior Cockpit Driver Eye Position (world coordinates).
     * Dynamically tracks the adjustable 3D driver seat within safe physical limits so the
     * camera never clips into the steering wheel, dashboard, or roof framing.
     */
    fun cockpitEyeWorldPos(): Triple<Float, Float, Float> =
        localToWorld(
            category.seatLocalX,
            category.seatLocalY + 0.66f + seatHeightOffset,
            category.seatLocalZ + 0.02f + seatForeAftOffset
        )

    /**
     * Returns left headlight world pos, right headlight world pos, and downward-angled forward beam direction.
     */
    fun headlightWorldPosAndDir(): FloatArray {
        val hlY = category.wheelRadius * 1.45f + 0.34f
        val hlX = category.halfWidth * 0.68f
        val hlZ = category.halfLength + 0.22f
        val left = localToWorld(hlX, hlY, hlZ)
        val right = localToWorld(-hlX, hlY, hlZ)
        val rad = yawDeg * (PI / 180.0)
        val fx = sin(rad).toFloat()
        val fz = cos(rad).toFloat()
        // Aim gently downward (-0.11 Y) so beams illuminate roads, barriers, walls, and terrain ahead
        val fy = -0.11f
        val invLen = 1f / kotlin.math.sqrt(fx * fx + fy * fy + fz * fz)
        return floatArrayOf(
            left.first, left.second, left.third,
            right.first, right.second, right.third,
            fx * invLen, fy * invLen, fz * invLen
        )
    }

    /**
     * Conservative bounding AABB for walking/NPC collision when parked.
     */
    fun worldColliderAabb(): AABB {
        val rad = yawDeg * (PI / 180.0)
        val c = abs(cos(rad).toFloat())
        val s = abs(sin(rad).toFloat())
        val extX = category.halfWidth * c + category.halfLength * s
        val extZ = category.halfWidth * s + category.halfLength * c
        return AABB(
            x - extX, 0f, z - extZ,
            x + extX, 2.8f, z + extZ,
            blocksCamera = false
        )
    }

    fun updatePhysics(
        dt: Float,
        throttleInput: Float,  // 0..1
        brakeInput: Float,     // 0..1
        reverseInput: Float,   // 0..1
        steerInput: Float,     // -1 (left) .. +1 (right)
        staticColliders: List<AABB>,
        doors: List<InteractiveDoor>,
        otherVehicles: List<DrivableVehicle>
    ) {
        val prevSpeed = speedMps
        isBraking = brakeInput > 0.1f || (reverseInput > 0.1f && speedMps > 0.4f)

        // 1. Longitudinal Acceleration, Braking, Reverse & Natural Rolling Drag
        when {
            brakeInput > 0.1f -> {
                val decel = category.brakeRate * brakeInput * dt
                speedMps = when {
                    speedMps > decel -> speedMps - decel
                    speedMps < -decel -> speedMps + decel
                    else -> 0f
                }
            }
            throttleInput > 0.05f -> {
                speedMps = (speedMps + category.accelRate * throttleInput * dt)
                    .coerceAtMost(category.maxForwardSpeed)
            }
            reverseInput > 0.05f -> {
                val rate = if (speedMps > 0.2f) category.brakeRate else category.accelRate * 0.72f
                speedMps = (speedMps - rate * reverseInput * dt)
                    .coerceAtLeast(-category.maxReverseSpeed)
            }
            else -> {
                // Smooth coasting rolling friction
                val drag = exp(-2.4f * dt)
                speedMps *= drag
                if (abs(speedMps) < 0.06f) speedMps = 0f
            }
        }
        isReversing = speedMps < -0.15f

        // 2. Smooth Visual Front-Wheel Steering & Yaw Turning
        val targetSteer = -steerInput * 28f // +yaw in OpenGL turns left (-X into +Z), so right steer = -yaw
        steerAngleDeg += (targetSteer - steerAngleDeg) * (1f - exp(-10f * dt))

        val absSpeed = abs(speedMps)
        if (absSpeed > 0.12f) {
            val dirSign = if (speedMps >= 0f) 1f else -1f
            val speedFactor = (absSpeed / 5.5f).coerceIn(0.18f, 1.0f)
            val highSpeedDamp = (1f - (absSpeed / (category.maxForwardSpeed * 1.9f))).coerceIn(0.55f, 1.0f)
            val dYaw = (-steerInput) * category.turnRateDeg * speedFactor * highSpeedDamp * dirSign * dt
            yawDeg = (yawDeg + dYaw) % 360f
        }

        // 3. Integrate World Position + Dual-Bumper Circle-vs-AABB Collision Resolution
        val rad = yawDeg * (PI / 180.0)
        val fwdX = sin(rad).toFloat()
        val fwdZ = cos(rad).toFloat()

        val rawNextX = x + fwdX * speedMps * dt
        val rawNextZ = z + fwdZ * speedMps * dt
        // Phase 09: Expand drivable area seamlessly into East Military Airfield (SEC-K) & Extended Desert Approach Road
        val maxX = if (rawNextZ in -12f..64f) 222f else 154f
        val maxZ = if (abs(rawNextX) < 16f) 308f else 148f
        var nextX = rawNextX.coerceIn(-154f, maxX)
        var nextZ = rawNextZ.coerceIn(-134f, maxZ)

        val bumperOffset = (category.halfLength - category.halfWidth * 0.85f).coerceAtLeast(0.6f)
        val hullRadius = category.halfWidth + 0.12f
        var collided = false

        for (iter in 0 until 2) {
            // Check front & rear hull circles against static architecture and closed doors
            for (endSign in floatArrayOf(1f, -1f)) {
                var cx = nextX + fwdX * bumperOffset * endSign
                var cz = nextZ + fwdZ * bumperOffset * endSign
                val startCx = cx
                val startCz = cz

                for (box in staticColliders) {
                    if (box.maxY < 0.35f) continue
                    if (box.pushOutCircleXZ(cx, cz, hullRadius, pushScratch)) {
                        cx = pushScratch[0]
                        cz = pushScratch[1]
                        collided = true
                    }
                }
                for (door in doors) {
                    if (!door.blocksMovement()) continue
                    if (door.closedCollider.pushOutCircleXZ(cx, cz, hullRadius, pushScratch)) {
                        cx = pushScratch[0]
                        cz = pushScratch[1]
                        collided = true
                    }
                }
                for (other in otherVehicles) {
                    if (other === this) continue
                    val oBox = other.worldColliderAabb()
                    if (oBox.pushOutCircleXZ(cx, cz, hullRadius, pushScratch)) {
                        cx = pushScratch[0]
                        cz = pushScratch[1]
                        collided = true
                    }
                }
                nextX += (cx - startCx)
                nextZ += (cz - startCz)
            }
        }

        if (collided) {
            // Minor condition wear on heavy impact (never disables vehicle)
            if (abs(prevSpeed) > 3.5f) {
                conditionPercent = (conditionPercent - (abs(prevSpeed) * 0.28f).coerceAtMost(3.5f)).coerceAtLeast(35f)
            }
            // Dampen impact velocity smoothly so collisions feel heavy and realistic
            speedMps *= 0.35f
        }

        x = nextX
        z = nextZ

        // 4. Wheel Rotation, Dashboard Telemetry (RPM, Fuel, Temp, Battery) & Suspension Feedback
        val wheelCircumference = (2.0 * PI * category.wheelRadius).toFloat().coerceAtLeast(1f)
        wheelSpinDeg = (wheelSpinDeg + (speedMps * dt / wheelCircumference) * 360f) % 360f

        val speedRatio = (abs(speedMps) / category.maxForwardSpeed).coerceIn(0f, 1f)
        val targetRpm = (0.16f + speedRatio * 0.62f + (throttleInput + reverseInput * 0.7f) * 0.24f).coerceIn(0.14f, 0.98f)
        rpmNorm += (targetRpm - rpmNorm) * (1f - exp(-7.5f * dt))

        // Gentle realistic fuel burn & thermal load while operating
        if (abs(speedMps) > 0.2f || throttleInput > 0.05f) {
            fuelPercent = (fuelPercent - dt * (0.015f + throttleInput * 0.035f)).coerceAtLeast(12f)
        }
        val targetTemp = 78f + speedRatio * 12f + throttleInput * 5f + (if (conditionPercent < 65f) 7f else 0f)
        engineTempC += (targetTemp - engineTempC) * (1f - exp(-0.35f * dt))
        val targetVolts = if (headlightsOn) 13.5f else 14.0f
        batteryVolts += (targetVolts - batteryVolts) * (1f - exp(-2.0f * dt))

        // Phase 07: Exponentially damped needle targets so physical 3D gauge needles sweep smoothly without jumps
        val targetSpeedFrac = (exactSpeedKmh() / 120f).coerceIn(0f, 1f)
        val targetRpmFrac = rpmNorm.coerceIn(0f, 1f)
        val targetFuelFrac = (fuelPercent / 100f).coerceIn(0f, 1f)
        val targetTempFrac = ((engineTempC - 50f) / 70f).coerceIn(0f, 1f)
        val targetBattFrac = ((batteryVolts - 10.0f) / 6.0f).coerceIn(0f, 1f)

        val fastNeedleAlpha = 1f - exp(-9.0f * dt)
        val slowNeedleAlpha = 1f - exp(-3.5f * dt)
        smoothSpeedFrac += (targetSpeedFrac - smoothSpeedFrac) * fastNeedleAlpha
        smoothRpmFrac += (targetRpmFrac - smoothRpmFrac) * fastNeedleAlpha
        smoothFuelFrac += (targetFuelFrac - smoothFuelFrac) * slowNeedleAlpha
        smoothTempFrac += (targetTempFrac - smoothTempFrac) * slowNeedleAlpha
        smoothBattFrac += (targetBattFrac - smoothBattFrac) * slowNeedleAlpha

        val longAccel = ((speedMps - prevSpeed) / dt.coerceAtLeast(0.005f)).coerceIn(-14f, 14f)
        val targetPitch = (-longAccel * 0.22f).coerceIn(-2.8f, 2.8f)
        val targetRoll = (steerInput * (speedMps / category.maxForwardSpeed) * 3.2f).coerceIn(-3.5f, 3.5f)
        val suspAlpha = 1f - exp(-9f * dt)
        suspensionPitchDeg += (targetPitch - suspensionPitchDeg) * suspAlpha
        suspensionRollDeg += (targetRoll - suspensionRollDeg) * suspAlpha
    }

    /**
     * Computes a clear world-space exit spot beside the driver door (falling back to right side or rear).
     */
    fun computeSafeExitPosition(staticColliders: List<AABB>, doors: List<InteractiveDoor>): Pair<Float, Float> {
        val rad = yawDeg * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()

        val candidates = listOf(
            // Left of driver door, right of passenger door, behind vehicle
            Pair(-(category.halfWidth + 1.25f), category.seatLocalZ * 0.5f),
            Pair(category.halfWidth + 1.25f, category.seatLocalZ * 0.5f),
            Pair(0f, -(category.halfLength + 1.4f))
        )
        for ((lx, lz) in candidates) {
            val wx = x + lx * cosA + lz * sinA
            val wz = z - lx * sinA + lz * cosA
            var blocked = false
            for (box in staticColliders) {
                if (box.maxY < 0.35f) continue
                if (box.pushOutCircleXZ(wx, wz, 0.55f, pushScratch)) {
                    blocked = true
                    break
                }
            }
            if (!blocked) {
                for (door in doors) {
                    if (door.blocksMovement() && door.closedCollider.pushOutCircleXZ(wx, wz, 0.55f, pushScratch)) {
                        blocked = true
                        break
                    }
                }
            }
            if (!blocked) return wx to wz
        }
        return (x - (category.halfWidth + 1.3f) * cosA) to (z + (category.halfWidth + 1.3f) * sinA)
    }
}

/**
 * Manages the fleet of 6 drivable fictional military vehicles distributed naturally across
 * existing base parking areas and wide avenues without modifying the road network.
 */
class DrivableVehicleManager {
    val vehicles = ArrayList<DrivableVehicle>()

    fun populateFleet() {
        vehicles.clear()

        // 1. M-600 Troop Cargo Truck — East shoulder of Main Approach Avenue (easy immediate access!)
        vehicles.add(
            DrivableVehicle(
                id = "veh_transport_truck",
                category = VehicleCategory.TRANSPORT_TRUCK,
                x = 18.0f, z = 78.0f, yawDeg = 180f,
                wheelMounts = sixWheelMounts(xOff = 1.14f, yOff = 0.56f, zFront = 2.15f, zMid = -0.95f, zRear = -2.35f)
            )
        )

        // 2. V-44 Tactical Utility 4x4 — HQ Forecourt West Parking Apron
        vehicles.add(
            DrivableVehicle(
                id = "veh_utility_4x4",
                category = VehicleCategory.UTILITY_4X4,
                x = -22.5f, z = 12.0f, yawDeg = 0f,
                wheelMounts = fourWheelMounts(xOff = 1.00f, yOff = 0.44f, zFront = 1.45f, zRear = -1.45f)
            )
        )

        // 3. APC-8 Armored Personnel Carrier — Barracks East Service Plaza
        vehicles.add(
            DrivableVehicle(
                id = "veh_apc_8",
                category = VehicleCategory.PERSONNEL_CARRIER,
                x = -51.5f, z = 16.0f, yawDeg = 180f,
                wheelMounts = sixWheelMounts(xOff = 1.32f, yOff = 0.54f, zFront = 2.05f, zMid = 0.0f, zRear = -2.05f)
            )
        )

        // 4. MV-20 Field Recovery / Maintenance Vehicle — Motor Pool Apron
        vehicles.add(
            DrivableVehicle(
                id = "veh_maintenance_truck",
                category = VehicleCategory.MAINTENANCE_TRUCK,
                x = 75.5f, z = 16.5f, yawDeg = -90f,
                wheelMounts = fourWheelMounts(xOff = 1.14f, yOff = 0.52f, zFront = 1.95f, zRear = -1.85f)
            )
        )

        // 5. HT-10 Heavy Logistics Hauler — Motor Pool North Staging Lane
        vehicles.add(
            DrivableVehicle(
                id = "veh_heavy_hauler",
                category = VehicleCategory.HEAVY_HAULER,
                x = 75.5f, z = -31.0f, yawDeg = -90f,
                wheelMounts = sixWheelMounts(xOff = 1.34f, yOff = 0.60f, zFront = 2.65f, zMid = -1.15f, zRear = -2.65f)
            )
        )

        // 6. SV-9 Mobile Comms & Support Van — Support / Medical Avenue
        vehicles.add(
            DrivableVehicle(
                id = "veh_support_van",
                category = VehicleCategory.SUPPORT_VAN,
                x = 51.5f, z = 54.5f, yawDeg = 0f,
                wheelMounts = fourWheelMounts(xOff = 1.04f, yOff = 0.46f, zFront = 1.65f, zRear = -1.65f)
            )
        )

        // === PHASE 09: 3 FICTIONAL MILITARY TRACKED TANKS (Parked in open Motor Pool / Armor Apron) ===
        // 7. F-90 Falcon Main Tank — Motor Pool Armor Staging Lane
        vehicles.add(
            DrivableVehicle(
                id = "veh_tank_falcon",
                category = VehicleCategory.MBT_FALCON,
                x = 97.5f, z = -31.0f, yawDeg = -90f,
                wheelMounts = trackedRoadWheelMounts(xOff = 1.38f, yOff = 0.44f, countPerSide = 6, spanHalfZ = 2.65f)
            )
        )

        // 8. J-24 Jackal Recon Tank — Motor Pool Rapid Response Bay
        vehicles.add(
            DrivableVehicle(
                id = "veh_tank_jackal",
                category = VehicleCategory.LT_JACKAL,
                x = 110.5f, z = -31.0f, yawDeg = -90f,
                wheelMounts = trackedRoadWheelMounts(xOff = 1.18f, yOff = 0.38f, countPerSide = 5, spanHalfZ = 2.10f)
            )
        )

        // 9. T-12 Titan Heavy Tank — East Patrol Staging Apron
        vehicles.add(
            DrivableVehicle(
                id = "veh_tank_titan",
                category = VehicleCategory.HBT_TITAN,
                x = 112.0f, z = 22.0f, yawDeg = 180f,
                wheelMounts = trackedRoadWheelMounts(xOff = 1.48f, yOff = 0.48f, countPerSide = 6, spanHalfZ = 2.95f)
            )
        )
    }

    fun findNearestEnterableVehicle(px: Float, pz: Float, maxDist: Float = 4.6f): DrivableVehicle? {
        var best: DrivableVehicle? = null
        var bestDist = maxDist
        for (v in vehicles) {
            if (v.isOccupied) continue
            val d = v.distanceTo(px, pz)
            if (d < bestDist) {
                bestDist = d
                best = v
            }
        }
        return best
    }

    private fun fourWheelMounts(xOff: Float, yOff: Float, zFront: Float, zRear: Float): List<WheelMount> = listOf(
        WheelMount(-xOff, yOff, zFront, isSteerable = true),
        WheelMount(xOff, yOff, zFront, isSteerable = true),
        WheelMount(-xOff, yOff, zRear, isSteerable = false),
        WheelMount(xOff, yOff, zRear, isSteerable = false)
    )

    private fun sixWheelMounts(xOff: Float, yOff: Float, zFront: Float, zMid: Float, zRear: Float): List<WheelMount> = listOf(
        WheelMount(-xOff, yOff, zFront, isSteerable = true),
        WheelMount(xOff, yOff, zFront, isSteerable = true),
        WheelMount(-xOff, yOff, zMid, isSteerable = false),
        WheelMount(xOff, yOff, zMid, isSteerable = false),
        WheelMount(-xOff, yOff, zRear, isSteerable = false),
        WheelMount(xOff, yOff, zRear, isSteerable = false)
    )

    private fun trackedRoadWheelMounts(xOff: Float, yOff: Float, countPerSide: Int, spanHalfZ: Float): List<WheelMount> {
        val list = ArrayList<WheelMount>(countPerSide * 2)
        val step = if (countPerSide > 1) (spanHalfZ * 2f) / (countPerSide - 1) else 0f
        for (i in 0 until countPerSide) {
            val lz = spanHalfZ - i * step
            list.add(WheelMount(-xOff, yOff, lz, isSteerable = false))
            list.add(WheelMount(xOff, yOff, lz, isSteerable = false))
        }
        return list
    }
}
