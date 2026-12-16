package com.example.world

import com.example.engine.AABB
import com.example.engine.HumanoidPose
import com.example.engine.SoldierAppearance
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

enum class NpcRole {
    GATE_GUARD,
    GATE_LEADER,
    WATCHTOWER_GUARD,
    TRAIN_GROUP_A,
    TRAIN_GROUP_A_LEADER,
    TRAIN_GROUP_B,
    TRAIN_GROUP_B_LEADER,
    TRAIN_GROUP_C_RANGE,
    TRAIN_GROUP_C_LEADER,
    BASE_PATROL,
    COURTYARD_RESTING,
    // Phase 03 Living Base Personnel Roles
    RADAR_OPERATOR,
    RADAR_SUPERVISOR,
    MISSILE_OPERATOR,
    MISSILE_COMMANDER,
    MECHANIC_WORKING,
    MECHANIC_CARRIER,
    OFFICER_SCHEDULE,
    CONVERSING_PAIR,
    // Phase 04 Command Room Specialist Roles
    MISSILE_DISPLAY_ANALYST
}

enum class NpcState {
    IDLE,
    WALKING,
    PATROLLING,
    TRAINING_PT,
    TRAINING_FORMATION,
    TRAINING_RANGE,
    SUPERVISING,
    RESTING,
    SITTING,
    SALUTING,
    RETURNING,
    // Phase 03 Living Base States
    OPERATING_CONSOLE,
    MAINTENANCE_WORK,
    CONVERSING,
    CARRYING_PROP,
    // Phase 04 Command Room Specialist State
    VIEWING_DISPLAY
}

class NpcSoldier(
    val id: String,
    val displayName: String,
    val role: NpcRole,
    val appearance: SoldierAppearance,
    var x: Float,
    var y: Float,
    var z: Float,
    var yawDeg: Float,
    val homeX: Float,
    val homeZ: Float,
    val homeYawDeg: Float,
    val waypoints: List<Pair<Float, Float>> = emptyList(),
    val carriesWeaponProp: Boolean = false,
    val carriesToolbox: Boolean = false,
    val saluteEligible: Boolean = true,
    val phaseOffset: Float = 0f,
    val greetingLine: String = "Standing ready, Sir."
) {
    var state: NpcState = defaultStateFor(role)
    private var previousState: NpcState = state
    var waypointIndex: Int = 0
    var stateTimer: Float = 0f
    var walkPhase: Float = phaseOffset
    var saluteCooldown: Float = 0f
    var salutePendingDelay: Float = -1f
    var saluteHoldTimer: Float = 0f
    var isCurrentlyMoving: Boolean = false

    // Phase 05 Nightly Military Base Routine state
    var nightState: NpcNightState = NpcNightState.DAYTIME_NORMAL
    var hasActiveWeapon: Boolean = carriesWeaponProp
    var hasHandedOverWeapon: Boolean = false
    var assignedBed: BarracksBedSlot? = null
    var routineTargetX: Float = homeX
    var routineTargetZ: Float = homeZ
    var routineTargetYaw: Float = homeYawDeg
    var routineActionTimer: Float = 0f
    var sitBeforeSleepSec: Float = 0f
    var isRoutineLeader: Boolean = false
    var speedMps: Float = 0f
    val routeQueue: ArrayDeque<Pair<Float, Float>> = ArrayDeque()

    val pose = HumanoidPose()
    private val targetPose = HumanoidPose()
    private val pushScratch = FloatArray(2)

    private fun defaultStateFor(r: NpcRole): NpcState = when (r) {
        NpcRole.GATE_GUARD -> NpcState.IDLE
        NpcRole.GATE_LEADER -> NpcState.SUPERVISING
        NpcRole.WATCHTOWER_GUARD -> NpcState.PATROLLING
        NpcRole.TRAIN_GROUP_A -> NpcState.TRAINING_PT
        NpcRole.TRAIN_GROUP_A_LEADER -> NpcState.SUPERVISING
        NpcRole.TRAIN_GROUP_B -> NpcState.TRAINING_FORMATION
        NpcRole.TRAIN_GROUP_B_LEADER -> NpcState.SUPERVISING
        NpcRole.TRAIN_GROUP_C_RANGE -> NpcState.TRAINING_RANGE
        NpcRole.TRAIN_GROUP_C_LEADER -> NpcState.SUPERVISING
        NpcRole.BASE_PATROL -> NpcState.PATROLLING
        NpcRole.COURTYARD_RESTING -> NpcState.SITTING
        NpcRole.RADAR_OPERATOR -> NpcState.OPERATING_CONSOLE
        NpcRole.RADAR_SUPERVISOR -> NpcState.SUPERVISING
        NpcRole.MISSILE_OPERATOR -> NpcState.OPERATING_CONSOLE
        NpcRole.MISSILE_COMMANDER -> NpcState.SUPERVISING
        NpcRole.MECHANIC_WORKING -> NpcState.MAINTENANCE_WORK
        NpcRole.MECHANIC_CARRIER -> NpcState.CARRYING_PROP
        NpcRole.OFFICER_SCHEDULE -> NpcState.PATROLLING
        NpcRole.CONVERSING_PAIR -> NpcState.CONVERSING
        NpcRole.MISSILE_DISPLAY_ANALYST -> NpcState.VIEWING_DISPLAY
    }

    fun isInIncompatibleActivity(): Boolean {
        return state == NpcState.TRAINING_PT ||
            state == NpcState.TRAINING_FORMATION ||
            state == NpcState.TRAINING_RANGE ||
            state == NpcState.SITTING ||
            state == NpcState.OPERATING_CONSOLE ||
            state == NpcState.MAINTENANCE_WORK
    }

    fun triggerManualGreeting() {
        if (isInIncompatibleActivity()) return
        if (state != NpcState.SALUTING) {
            previousState = state
        }
        state = NpcState.SALUTING
        saluteHoldTimer = 2.6f
        salutePendingDelay = -1f
        saluteCooldown = 0f
        isCurrentlyMoving = false
    }

    fun update(
        dt: Float,
        worldTime: Float,
        playerX: Float,
        playerY: Float,
        playerZ: Float,
        colliders: List<AABB>,
        vehicles: List<DrivableVehicle>,
        onSaluteTriggered: (NpcSoldier) -> Unit
    ) {
        stateTimer += dt
        if (saluteCooldown > 0f) saluteCooldown = (saluteCooldown - dt).coerceAtLeast(0f)

        val distXZ = hypot(playerX - x, playerZ - z)
        val distY = kotlin.math.abs(playerY - y)

        // 1. Independent Military Salute Proximity Check (non-synchronized via per-NPC pending delay & personal cooldown)
        if (saluteEligible && state != NpcState.SALUTING && !isInIncompatibleActivity() && saluteCooldown <= 0f) {
            if (distXZ < 6.4f && distY < 2.2f) {
                if (salutePendingDelay < 0f) {
                    // Individualized human reaction delay (0.15s..0.48s) so soldiers never salute robotically together
                    salutePendingDelay = 0.15f + (phaseOffset % 0.33f)
                } else {
                    salutePendingDelay -= dt
                    if (salutePendingDelay <= 0f) {
                        previousState = state
                        state = NpcState.SALUTING
                        saluteHoldTimer = 2.35f
                        salutePendingDelay = -1f
                        isCurrentlyMoving = false
                        onSaluteTriggered(this)
                    }
                }
            } else {
                salutePendingDelay = -1f
            }
        }

        // 2. State Machine Execution
        when (state) {
            NpcState.SALUTING -> {
                val toPlayerYaw = (atan2((playerX - x).toDouble(), (playerZ - z).toDouble()) * 180.0 / PI).toFloat()
                yawDeg = lerpAngle(yawDeg, toPlayerYaw, 1f - exp(-9.5f * dt))
                HumanoidPose.setSalute(targetPose)
                saluteHoldTimer -= dt
                if (saluteHoldTimer <= 0f) {
                    saluteCooldown = 18.0f // Prevents repeated salute loops while player stands nearby
                    state = previousState
                }
            }

            NpcState.IDLE -> {
                isCurrentlyMoving = false
                yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-4f * dt))
                HumanoidPose.setIdle(targetPose, worldTime, phaseOffset, carriesWeaponProp)
            }

            NpcState.SITTING -> {
                isCurrentlyMoving = false
                yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-4f * dt))
                HumanoidPose.setSit(targetPose, worldTime, phaseOffset, carriesWeaponProp)
            }

            NpcState.RESTING -> {
                isCurrentlyMoving = false
                HumanoidPose.setIdle(targetPose, worldTime, phaseOffset, carriesWeaponProp)
                if (stateTimer > 4.5f) {
                    stateTimer = 0f
                    state = defaultStateFor(role)
                }
            }

            NpcState.PATROLLING, NpcState.WALKING -> {
                if (waypoints.size >= 2) {
                    val target = waypoints[waypointIndex]
                    val moveSpeed = when (role) {
                        NpcRole.WATCHTOWER_GUARD -> 1.05f
                        NpcRole.OFFICER_SCHEDULE -> 1.95f
                        else -> 1.75f
                    }
                    val reached = stepTowards(target.first, target.second, speed = moveSpeed, dt = dt, colliders = colliders, vehicles = vehicles)
                    if (reached) {
                        waypointIndex = (waypointIndex + 1) % waypoints.size
                        stateTimer = 0f
                        if (role == NpcRole.WATCHTOWER_GUARD || waypointIndex == 0) {
                            state = NpcState.RESTING
                        }
                    }
                    HumanoidPose.setLocomotion(targetPose, walkPhase, 0.55f, isSprinting = false, isCrouching = false, holdingWeapon = carriesWeaponProp)
                } else {
                    HumanoidPose.setIdle(targetPose, worldTime, phaseOffset, carriesWeaponProp)
                }
            }

            NpcState.CARRYING_PROP -> {
                if (waypoints.size >= 2) {
                    val target = waypoints[waypointIndex]
                    val reached = stepTowards(target.first, target.second, speed = 1.55f, dt = dt, colliders = colliders, vehicles = vehicles)
                    if (reached) {
                        waypointIndex = (waypointIndex + 1) % waypoints.size
                        stateTimer = 0f
                        state = NpcState.RESTING
                    }
                    HumanoidPose.setCarryingProp(targetPose, walkPhase, 0.52f)
                } else {
                    HumanoidPose.setIdle(targetPose, worldTime, phaseOffset, false)
                }
            }

            NpcState.OPERATING_CONSOLE -> {
                isCurrentlyMoving = false
                yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-5f * dt))
                HumanoidPose.setConsoleTyping(targetPose, worldTime, phaseOffset)
            }

            NpcState.MAINTENANCE_WORK -> {
                isCurrentlyMoving = false
                yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-5f * dt))
                HumanoidPose.setMaintenanceWork(targetPose, worldTime, phaseOffset)
            }

            NpcState.CONVERSING -> {
                isCurrentlyMoving = false
                yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-5f * dt))
                val radioCycle = (worldTime + phaseOffset * 2.1f) % 11f
                if (id == "missile_support_officer" && radioCycle > 6.5f) {
                    HumanoidPose.setRadioComms(targetPose, worldTime, phaseOffset)
                } else {
                    HumanoidPose.setConversing(targetPose, worldTime, phaseOffset)
                }
            }

            NpcState.VIEWING_DISPLAY -> {
                isCurrentlyMoving = false
                yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-5f * dt))
                val cycle = (worldTime + phaseOffset * 1.7f) % 12f
                if (cycle > 8.8f) {
                    HumanoidPose.setRadioComms(targetPose, worldTime, phaseOffset)
                } else {
                    HumanoidPose.setViewingDisplay(targetPose, worldTime, phaseOffset)
                }
            }

            NpcState.SUPERVISING -> {
                // Leaders alternate between supervising in place and pacing around their group waypoints
                val cycle = (worldTime + phaseOffset * 3f) % 14f
                if (waypoints.size >= 2 && cycle > 8.5f) {
                    val target = waypoints[waypointIndex]
                    val reached = stepTowards(target.first, target.second, speed = 1.35f, dt = dt, colliders = colliders, vehicles = vehicles)
                    if (reached) {
                        waypointIndex = (waypointIndex + 1) % waypoints.size
                    }
                    HumanoidPose.setLocomotion(targetPose, walkPhase, 0.48f, isSprinting = false, isCrouching = false, holdingWeapon = false)
                } else {
                    isCurrentlyMoving = false
                    yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-5f * dt))
                    HumanoidPose.setSupervising(targetPose, worldTime, phaseOffset)
                }
            }

            NpcState.TRAINING_PT -> {
                // Group A cycles: Push-ups (10s) -> Stretching (8s) -> Light Running in place (7s) -> Rest (4s)
                isCurrentlyMoving = false
                yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-5f * dt))
                val cycle = worldTime % 29f
                when {
                    cycle < 10f -> HumanoidPose.setPushup(targetPose, worldTime * 3.1f + phaseOffset)
                    cycle < 18f -> HumanoidPose.setStretch(targetPose, worldTime * 2.1f + phaseOffset)
                    cycle < 25f -> HumanoidPose.setLocomotion(targetPose, worldTime * 8.2f + phaseOffset, 0.72f, isSprinting = false, isCrouching = false, holdingWeapon = false)
                    else -> HumanoidPose.setIdle(targetPose, worldTime, phaseOffset, holdingWeapon = false)
                }
            }

            NpcState.TRAINING_FORMATION -> {
                // Group B cycles: Attention (6s) -> Coordinated Marching Drill (9s) -> Stretching (7s) -> Attention Turn (6s)
                isCurrentlyMoving = false
                val cycle = worldTime % 28f
                val targetHeading = if (cycle in 22f..26f) (homeYawDeg + 90f) % 360f else homeYawDeg
                yawDeg = lerpAngle(yawDeg, targetHeading, 1f - exp(-6f * dt))
                when {
                    cycle < 6f -> HumanoidPose.setFormationDrill(targetPose, worldTime * 6.0f, marching = false)
                    cycle < 15f -> HumanoidPose.setFormationDrill(targetPose, worldTime * 6.2f + phaseOffset * 0.15f, marching = true)
                    cycle < 22f -> HumanoidPose.setStretch(targetPose, worldTime * 2.0f + phaseOffset * 0.2f)
                    else -> HumanoidPose.setFormationDrill(targetPose, worldTime * 6.0f, marching = false)
                }
            }

            NpcState.TRAINING_RANGE -> {
                // Group C visual range stance (safe standing ready / resting prop cycle facing visual targets)
                isCurrentlyMoving = false
                yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-6f * dt))
                HumanoidPose.setRangeStance(targetPose, worldTime * 0.75f + phaseOffset)
            }

            NpcState.RETURNING -> {
                val reached = stepTowards(homeX, homeZ, speed = 1.6f, dt = dt, colliders = colliders, vehicles = vehicles)
                if (reached) {
                    state = defaultStateFor(role)
                }
                HumanoidPose.setLocomotion(targetPose, walkPhase, 0.52f, isSprinting = false, isCrouching = false, holdingWeapon = carriesWeaponProp)
            }
        }

        // 3. Smooth exponential animation transition (eliminates snapping)
        pose.blendTowards(targetPose, 1f - exp(-9.5f * dt))
    }

    private fun stepTowards(
        tx: Float,
        tz: Float,
        speed: Float,
        dt: Float,
        colliders: List<AABB>,
        vehicles: List<DrivableVehicle>
    ): Boolean {
        val dx = tx - x
        val dz = tz - z
        val dist = hypot(dx, dz)
        if (dist < 0.45f) {
            isCurrentlyMoving = false
            return true
        }
        val nx = dx / dist
        val nz = dz / dist
        var nextX = x + nx * speed * dt
        var nextZ = z + nz * speed * dt

        // Ground-level outdoor NPCs avoid walking through walls, buildings, and drivable vehicles
        if (y < 0.40f) {
            for (box in colliders) {
                if (box.maxY < 0.35f) continue
                if (box.pushOutCircleXZ(nextX, nextZ, 0.45f, pushScratch)) {
                    nextX = pushScratch[0]
                    nextZ = pushScratch[1]
                }
            }
            for (veh in vehicles) {
                if (veh.worldColliderAabb().pushOutCircleXZ(nextX, nextZ, 0.55f, pushScratch)) {
                    nextX = pushScratch[0]
                    nextZ = pushScratch[1]
                }
            }
        }
        x = nextX
        z = nextZ
        val desiredYaw = (atan2(nx.toDouble(), nz.toDouble()) * 180.0 / PI).toFloat()
        yawDeg = lerpAngle(yawDeg, desiredYaw, 1f - exp(-7.5f * dt))
        walkPhase += dt * speed * 3.8f
        isCurrentlyMoving = true
        return false
    }

    private fun lerpAngle(from: Float, to: Float, alpha: Float): Float {
        var diff = ((to - from + 540f) % 360f) - 180f
        if (diff < -180f) diff += 360f
        return from + diff * alpha
    }
}

/**
 * Populates the entire existing military base with 44 realistic animated soldiers,
 * group leaders, watchtower sentinels, training squads, and patrol units.
 */
class NpcSoldierManager {
    val soldiers = ArrayList<NpcSoldier>()
    private var frameCounter = 0

    @Volatile var lastSaluteEventText: String = ""
    @Volatile var lastSaluteTimestamp: Float = -10f

    fun populateBaseSoldiers() {
        soldiers.clear()

        // ============================================================
        // 1. MAIN GATE GUARD UNIT (5 Soldiers: 4 Guards + 1 Team Leader)
        // ============================================================
        soldiers.add(
            NpcSoldier(
                id = "gate_leader",
                displayName = "Sgt. Maj. Vance (Gate Leader)",
                role = NpcRole.GATE_LEADER,
                appearance = SoldierAppearance.LEADER_OFFICER,
                x = -4.8f, y = 0f, z = 113.5f, yawDeg = 20f,
                homeX = -4.8f, homeZ = 113.5f, homeYawDeg = 20f,
                waypoints = listOf(-4.8f to 113.5f, -3.5f to 116.5f, -5.2f to 110.5f),
                carriesWeaponProp = false,
                saluteEligible = true,
                phaseOffset = 0.2f,
                greetingLine = "Sgt. Maj. Vance: Checkpoint secure, welcome aboard!"
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "gate_guard_1",
                displayName = "Pvt. Mercer (Gate Sentinel)",
                role = NpcRole.GATE_GUARD,
                appearance = SoldierAppearance.GUARD_HEAVY,
                x = -5.6f, y = 0f, z = 123.0f, yawDeg = 0f,
                homeX = -5.6f, homeZ = 123.0f, homeYawDeg = 0f,
                carriesWeaponProp = true,
                saluteEligible = true,
                phaseOffset = 0.45f,
                greetingLine = "Gate Sentinel: Clear to proceed, Sir."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "gate_guard_2",
                displayName = "Cpl. Dalton (Gate Sentinel)",
                role = NpcRole.GATE_GUARD,
                appearance = SoldierAppearance.GUARD_HEAVY,
                x = 5.6f, y = 0f, z = 123.0f, yawDeg = 0f,
                homeX = 5.6f, homeZ = 123.0f, homeYawDeg = 0f,
                carriesWeaponProp = true,
                saluteEligible = true,
                phaseOffset = 0.78f,
                greetingLine = "Cpl. Dalton: Main gate all clear, Sir."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "gate_guard_3",
                displayName = "Spc. Nolan (Checkpoint Guard)",
                role = NpcRole.GATE_GUARD,
                appearance = SoldierAppearance.GUARD_HEAVY,
                x = -5.4f, y = 0f, z = 116.8f, yawDeg = 90f,
                homeX = -5.4f, homeZ = 116.8f, homeYawDeg = 90f,
                carriesWeaponProp = true,
                saluteEligible = true,
                phaseOffset = 1.15f,
                greetingLine = "Checkpoint Guard: Perimeter nominal, Sir."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "gate_guard_4",
                displayName = "Pfc. Brooks (Checkpoint Guard)",
                role = NpcRole.GATE_GUARD,
                appearance = SoldierAppearance.GUARD_HEAVY,
                x = 5.4f, y = 0f, z = 116.8f, yawDeg = -90f,
                homeX = 5.4f, homeZ = 116.8f, homeYawDeg = -90f,
                carriesWeaponProp = true,
                saluteEligible = true,
                phaseOffset = 1.52f,
                greetingLine = "Checkpoint Guard: Reporting all clear, Sir."
            )
        )

        // ============================================================
        // 2. WATCHTOWER GUARDS (8 Sentinels on Existing Tower Catwalks, Y = 7.74f)
        // ============================================================
        val hw = BaseSectorsMetadata.BASE_HALF_W
        val hd = BaseSectorsMetadata.BASE_HALF_D
        val towerCoords = listOf(
            -hw + 4f to -hd + 4f,
            hw - 4f to -hd + 4f,
            -hw + 4f to hd - 4f,
            hw - 4f to hd - 4f,
            0f to -hd + 4f,
            -hw + 4f to 0f,
            hw - 4f to 0f,
            -46f to hd - 4f
        )
        for ((idx, tc) in towerCoords.withIndex()) {
            val (tx, tz) = tc
            val catwalkY = 7.74f // Exact top surface of existing watchtower deck (deckY=7.4 + slab=0.34)
            // Patrol cleanly along two sides of the catwalk outside the 4.1m cabin (at ±2.55m)
            val wp1 = (tx + 2.52f) to (tz + 2.52f)
            val wp2 = (tx - 2.52f) to (tz + 2.52f)
            val wp3 = (tx - 2.52f) to (tz - 2.52f)
            soldiers.add(
                NpcSoldier(
                    id = "tower_guard_${idx + 1}",
                    displayName = "Watchtower Sentinel 0${idx + 1}",
                    role = NpcRole.WATCHTOWER_GUARD,
                    appearance = SoldierAppearance.GUARD_HEAVY,
                    x = wp1.first, y = catwalkY, z = wp1.second, yawDeg = 0f,
                    homeX = wp1.first, homeZ = wp1.second, homeYawDeg = 0f,
                    waypoints = listOf(wp1, wp2, wp3),
                    carriesWeaponProp = true,
                    saluteEligible = false,
                    phaseOffset = idx * 0.7f
                )
            )
        }

        // ============================================================
        // 3. TRAINING GROUP A — PHYSICAL TRAINING (5 Trainees + 1 Leader on Calisthenics Pad)
        // ============================================================
        soldiers.add(
            NpcSoldier(
                id = "train_a_leader",
                displayName = "Cpl. Reyes (PT Instructor)",
                role = NpcRole.TRAIN_GROUP_A_LEADER,
                appearance = SoldierAppearance.LEADER_OFFICER,
                x = -54.5f, y = 0.06f, z = 89.5f, yawDeg = -90f,
                homeX = -54.5f, homeZ = 89.5f, homeYawDeg = -90f,
                waypoints = listOf(-54.5f to 86.5f, -54.5f to 93.0f, -57.0f to 94.5f),
                carriesWeaponProp = false,
                saluteEligible = true,
                phaseOffset = 0.35f,
                greetingLine = "Cpl. Reyes: Group A physical conditioning in progress, Sir!"
            )
        )
        val groupACoords = listOf(
            -63.5f to 86.8f, -60.5f to 86.8f, -57.5f to 86.8f,
            -62.0f to 91.5f, -59.0f to 91.5f
        )
        for ((idx, pos) in groupACoords.withIndex()) {
            soldiers.add(
                NpcSoldier(
                    id = "train_a_${idx + 1}",
                    displayName = "PT Trainee A${idx + 1}",
                    role = NpcRole.TRAIN_GROUP_A,
                    appearance = if (idx % 2 == 0) SoldierAppearance.REGULAR_OLIVE else SoldierAppearance.DESERT_PATROL,
                    x = pos.first, y = 0.06f, z = pos.second, yawDeg = 90f,
                    homeX = pos.first, homeZ = pos.second, homeYawDeg = 90f,
                    carriesWeaponProp = false,
                    saluteEligible = false, // Do not interrupt active push-ups/PT exercises
                    phaseOffset = idx * 0.55f
                )
            )
        }

        // ============================================================
        // 4. TRAINING GROUP B — FITNESS & FORMATION TRAINING (6 Squad + 1 Leader on Track Infield)
        // ============================================================
        soldiers.add(
            NpcSoldier(
                id = "train_b_leader",
                displayName = "Sgt. Kovacs (Drill Leader)",
                role = NpcRole.TRAIN_GROUP_B_LEADER,
                appearance = SoldierAppearance.LEADER_OFFICER,
                x = -86.0f, y = 0.06f, z = 82.0f, yawDeg = 0f,
                homeX = -86.0f, homeZ = 82.0f, homeYawDeg = 0f,
                waypoints = listOf(-86.0f to 82.0f, -92.0f to 82.5f, -80.0f to 82.5f),
                carriesWeaponProp = false,
                saluteEligible = true,
                phaseOffset = 0.6f,
                greetingLine = "Sgt. Kovacs: Squad B drill formation ready for inspection, Sir!"
            )
        )
        val groupBCols = floatArrayOf(-90.5f, -86.0f, -81.5f)
        val groupBRows = floatArrayOf(87.0f, 90.8f)
        var bIdx = 0
        for (rz in groupBRows) {
            for (cx in groupBCols) {
                bIdx++
                soldiers.add(
                    NpcSoldier(
                        id = "train_b_$bIdx",
                        displayName = "Formation Soldier B$bIdx",
                        role = NpcRole.TRAIN_GROUP_B,
                        appearance = if (bIdx % 2 == 0) SoldierAppearance.REGULAR_OLIVE else SoldierAppearance.DESERT_PATROL,
                        x = cx, y = 0.06f, z = rz, yawDeg = 180f,
                        homeX = cx, homeZ = rz, homeYawDeg = 180f,
                        carriesWeaponProp = false,
                        saluteEligible = false, // Keep formation drill unbroken
                        phaseOffset = bIdx * 0.18f
                    )
                )
            }
        }

        // ============================================================
        // 5. TRAINING GROUP C — VISUAL SHOOTING RANGE (4 Trainees + 1 Range Supervisor)
        // ============================================================
        soldiers.add(
            NpcSoldier(
                id = "train_c_leader",
                displayName = "SSgt. Hale (Range Supervisor)",
                role = NpcRole.TRAIN_GROUP_C_LEADER,
                appearance = SoldierAppearance.LEADER_OFFICER,
                x = -106.2f, y = 0.06f, z = 82.5f, yawDeg = -90f,
                homeX = -106.2f, homeZ = 82.5f, homeYawDeg = -90f,
                waypoints = listOf(-106.2f to 76.5f, -106.2f to 88.5f),
                carriesWeaponProp = false,
                saluteEligible = true,
                phaseOffset = 0.4f,
                greetingLine = "SSgt. Hale: Range lanes safe and supervised, Sir!"
            )
        )
        val rangeZs = floatArrayOf(76.5f, 80.5f, 84.5f, 88.5f)
        for ((idx, lz) in rangeZs.withIndex()) {
            soldiers.add(
                NpcSoldier(
                    id = "train_c_${idx + 1}",
                    displayName = "Range Trainee C${idx + 1}",
                    role = NpcRole.TRAIN_GROUP_C_RANGE,
                    appearance = if (idx % 2 == 0) SoldierAppearance.DESERT_PATROL else SoldierAppearance.REGULAR_OLIVE,
                    x = -109.2f, y = 0.08f, z = lz, yawDeg = -90f, // Facing West toward visual target boards at X=-121.2
                    homeX = -109.2f, homeZ = lz, homeYawDeg = -90f,
                    carriesWeaponProp = true,
                    saluteEligible = false,
                    phaseOffset = idx * 1.15f
                )
            )
        }

        // ============================================================
        // 6. DISTRIBUTED BASE PATROLS & COURTYARD PERSONNEL (13 Soldiers)
        // ============================================================
        // Parade Ground & HQ Forecourt Patrols (2)
        soldiers.add(
            NpcSoldier(
                id = "patrol_parade_1",
                displayName = "Cpl. Bennett (HQ Patrol)",
                role = NpcRole.BASE_PATROL,
                appearance = SoldierAppearance.REGULAR_OLIVE,
                x = -14f, y = 0.05f, z = 44f, yawDeg = 180f,
                homeX = -14f, homeZ = 44f, homeYawDeg = 180f,
                waypoints = listOf(-14f to 44f, -14f to 14f, 14f to 14f, 14f to 44f),
                carriesWeaponProp = true,
                phaseOffset = 0.25f,
                greetingLine = "Cpl. Bennett: Parade square all clear, Sir."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "patrol_hq_2",
                displayName = "Pvt. Shaw (HQ Duty)",
                role = NpcRole.BASE_PATROL,
                appearance = SoldierAppearance.DESERT_PATROL,
                x = 12f, y = 0.05f, z = -3f, yawDeg = 90f,
                homeX = 12f, homeZ = -3f, homeYawDeg = 90f,
                waypoints = listOf(-16f to -3f, 16f to -3f),
                carriesWeaponProp = false,
                phaseOffset = 0.85f,
                greetingLine = "Pvt. Shaw: Command HQ lobby is open, Sir."
            )
        )

        // Barracks Courtyard Personnel (3 — including 1 seated soldier under pergola!)
        soldiers.add(
            NpcSoldier(
                id = "barracks_walk_1",
                displayName = "Spc. Morales (Barracks)",
                role = NpcRole.BASE_PATROL,
                appearance = SoldierAppearance.REGULAR_OLIVE,
                x = -86f, y = 0.07f, z = 2f, yawDeg = 0f,
                homeX = -86f, homeZ = 2f, homeYawDeg = 0f,
                waypoints = listOf(-86f to -4f, -86f to 10f, -72f to 3f, -98f to 3f),
                carriesWeaponProp = false,
                phaseOffset = 0.32f,
                greetingLine = "Spc. Morales: Good day, Sir!"
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "barracks_walk_2",
                displayName = "Pfc. Grant (Barracks)",
                role = NpcRole.BASE_PATROL,
                appearance = SoldierAppearance.DESERT_PATROL,
                x = -67f, y = 0.06f, z = -3f, yawDeg = 180f,
                homeX = -67f, homeZ = -3f, homeYawDeg = 180f,
                waypoints = listOf(-67f to -3f, -67f to 11f),
                carriesWeaponProp = false,
                phaseOffset = 0.64f,
                greetingLine = "Pfc. Grant: Barracks sector quiet, Sir."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "barracks_sit_1",
                displayName = "Pvt. Hayes (Off-Duty)",
                role = NpcRole.COURTYARD_RESTING,
                appearance = SoldierAppearance.REGULAR_OLIVE,
                x = -86f, y = 0.07f, z = -8.75f, yawDeg = 0f,
                homeX = -86f, homeZ = -8.75f, homeYawDeg = 0f,
                carriesWeaponProp = false,
                saluteEligible = false,
                phaseOffset = 1.2f
            )
        )

        // Vehicle Garage & Motor Pool Inspectors (2)
        soldiers.add(
            NpcSoldier(
                id = "motor_pool_1",
                displayName = "Sgt. Walsh (Motor Pool)",
                role = NpcRole.BASE_PATROL,
                appearance = SoldierAppearance.DESERT_PATROL,
                x = 78f, y = 0.05f, z = -18f, yawDeg = 0f,
                homeX = 78f, homeZ = -18f, homeYawDeg = 0f,
                waypoints = listOf(78f to -24f, 78f to 12f, 86f to 12f, 86f to -24f),
                carriesWeaponProp = false,
                phaseOffset = 0.42f,
                greetingLine = "Sgt. Walsh: Fleet maintenance on schedule, Sir."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "motor_pool_2",
                displayName = "Spc. Cruz (Workshop Tech)",
                role = NpcRole.BASE_PATROL,
                appearance = SoldierAppearance.REGULAR_OLIVE,
                x = 96f, y = 0.05f, z = 14f, yawDeg = 90f,
                homeX = 96f, homeZ = 14f, homeYawDeg = 90f,
                waypoints = listOf(92f to 14f, 110f to 14f),
                carriesWeaponProp = false,
                phaseOffset = 0.91f,
                greetingLine = "Spc. Cruz: Maintenance bay ready, Sir."
            )
        )

        // Air Defense Zone Patrols (2)
        soldiers.add(
            NpcSoldier(
                id = "airdef_patrol_1",
                displayName = "Cpl. Lin (Air Def Unit)",
                role = NpcRole.BASE_PATROL,
                appearance = SoldierAppearance.GUARD_HEAVY,
                x = -76f, y = 0.05f, z = -66f, yawDeg = 0f,
                homeX = -76f, homeZ = -66f, homeYawDeg = 0f,
                waypoints = listOf(-76f to -58f, -76f to -82f, -98f to -82f, -98f to -60f),
                carriesWeaponProp = true,
                phaseOffset = 0.51f,
                greetingLine = "Cpl. Lin: Air defense radar active, Sir."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "airdef_patrol_2",
                displayName = "Pvt. Foster (Air Def Tech)",
                role = NpcRole.BASE_PATROL,
                appearance = SoldierAppearance.REGULAR_OLIVE,
                x = -72f, y = 0.05f, z = -80f, yawDeg = 180f,
                homeX = -72f, homeZ = -80f, homeYawDeg = 180f,
                waypoints = listOf(-72f to -80f, -84f to -80f),
                carriesWeaponProp = false,
                phaseOffset = 1.05f,
                greetingLine = "Pvt. Foster: Sector G systems green, Sir."
            )
        )

        // Ballistic Missile Zone Patrols (2)
        soldiers.add(
            NpcSoldier(
                id = "missile_patrol_1",
                displayName = "Sgt. Patel (Strategic Unit)",
                role = NpcRole.BASE_PATROL,
                appearance = SoldierAppearance.GUARD_HEAVY,
                x = 70f, y = 0.05f, z = -64f, yawDeg = 0f,
                homeX = 70f, homeZ = -64f, homeYawDeg = 0f,
                waypoints = listOf(70f to -56f, 70f to -82f, 102f to -82f, 102f to -56f),
                carriesWeaponProp = true,
                phaseOffset = 0.28f,
                greetingLine = "Sgt. Patel: Strategic zone perimeter secure, Sir."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "missile_patrol_2",
                displayName = "Pfc. Novak (Hangar Guard)",
                role = NpcRole.BASE_PATROL,
                appearance = SoldierAppearance.GUARD_HEAVY,
                x = 64f, y = 0.05f, z = -84f, yawDeg = 0f,
                homeX = 64f, homeZ = -84f, homeYawDeg = 0f,
                waypoints = listOf(64f to -84f, 88f to -84f),
                carriesWeaponProp = true,
                phaseOffset = 0.72f,
                greetingLine = "Pfc. Novak: High-bay hangars secured, Sir."
            )
        )

        // Support Facilities (Medical & Canteen) Patrols (2)
        soldiers.add(
            NpcSoldier(
                id = "support_medic_1",
                displayName = "Spc. Owen (Medical Duty)",
                role = NpcRole.BASE_PATROL,
                appearance = SoldierAppearance.DESERT_PATROL,
                x = 76f, y = 0.05f, z = 54f, yawDeg = -90f,
                homeX = 76f, homeZ = 54f, homeYawDeg = -90f,
                waypoints = listOf(56f to 54f, 86f to 54f),
                carriesWeaponProp = false,
                phaseOffset = 0.37f,
                greetingLine = "Spc. Owen: Medical clinic standing by, Sir."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "support_canteen_1",
                displayName = "Pvt. Ramirez (Canteen)",
                role = NpcRole.BASE_PATROL,
                appearance = SoldierAppearance.REGULAR_OLIVE,
                x = 102f, y = 0.05f, z = 53.5f, yawDeg = 90f,
                homeX = 102f, homeZ = 53.5f, homeYawDeg = 90f,
                waypoints = listOf(90f to 53.5f, 114f to 53.5f),
                carriesWeaponProp = false,
                phaseOffset = 0.88f,
                greetingLine = "Pvt. Ramirez: Mess hall open for personnel, Sir."
            )
        )
        // ============================================================
        // PHASE 03 LIVING BASE ADDITIONS (+20 Personnel = 64 Total)
        // ============================================================

        // 7. RADAR CONTROL ROOM PERSONNEL (5: 3 Seated Operators, 1 Walking Tech, 1 Supervisor)
        // Located inside existing Air Defense Ops Building (-56, -66), floor Y = 0.57f
        val radarSeatZs = floatArrayOf(-70.2f, -67.4f, -61.8f)
        val radarOpNames = arrayOf("Spc. Park (Radar Track)", "Cpl. Diaz (Airspace Ops)", "Pfc. Weber (Comms Link)")
        for ((idx, sz) in radarSeatZs.withIndex()) {
            soldiers.add(
                NpcSoldier(
                    id = "radar_op_${idx + 1}",
                    displayName = radarOpNames[idx],
                    role = NpcRole.RADAR_OPERATOR,
                    appearance = if (idx % 2 == 0) SoldierAppearance.REGULAR_OLIVE else SoldierAppearance.DESERT_PATROL,
                    x = -55.32f, y = 0.57f, z = sz, yawDeg = 90f,
                    homeX = -55.32f, homeZ = sz, homeYawDeg = 90f,
                    saluteEligible = false,
                    phaseOffset = idx * 0.85f
                )
            )
        }
        soldiers.add(
            NpcSoldier(
                id = "radar_supervisor",
                displayName = "Capt. Chen (Radar Supervisor)",
                role = NpcRole.RADAR_SUPERVISOR,
                appearance = SoldierAppearance.LEADER_OFFICER,
                x = -58.2f, y = 0.57f, z = -64.0f, yawDeg = 90f,
                homeX = -58.2f, homeZ = -64.0f, homeYawDeg = 90f,
                waypoints = listOf(-58.2f to -69.5f, -58.2f to -62.5f),
                saluteEligible = true,
                phaseOffset = 0.4f,
                greetingLine = "Capt. Chen: Radar array tracking clean across all sectors, Sir."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "radar_tech_walk",
                displayName = "Spc. Alvarez (Systems Tech)",
                role = NpcRole.BASE_PATROL,
                appearance = SoldierAppearance.REGULAR_OLIVE,
                x = -59.2f, y = 0.57f, z = -70.0f, yawDeg = 0f,
                homeX = -59.2f, homeZ = -70.0f, homeYawDeg = 0f,
                waypoints = listOf(-59.2f to -70.5f, -59.2f to -62.0f),
                saluteEligible = true,
                phaseOffset = 1.1f,
                greetingLine = "Spc. Alvarez: Server racks and telemetry links nominal, Sir."
            )
        )

        // 8. BALLISTIC MISSILE CONTROL ROOM PERSONNEL (5: 3 Seated Operators, 1 Support Officer, 1 Commander)
        // Located inside existing Area H Telemetry Building (54, -66), floor Y = 0.57f
        val missileSeatZs = floatArrayOf(-62.4f, -66.0f, -69.6f)
        val missileOpNames = arrayOf("Spc. Turner (Telemetry)", "Cpl. Sato (Pad Status)", "Pfc. Jensen (Range Safety)")
        for ((idx, sz) in missileSeatZs.withIndex()) {
            soldiers.add(
                NpcSoldier(
                    id = "missile_op_${idx + 1}",
                    displayName = missileOpNames[idx],
                    role = NpcRole.MISSILE_OPERATOR,
                    appearance = if (idx == 1) SoldierAppearance.DESERT_PATROL else SoldierAppearance.REGULAR_OLIVE,
                    x = 53.05f, y = 0.57f, z = sz, yawDeg = -90f,
                    homeX = 53.05f, homeZ = sz, homeYawDeg = -90f,
                    saluteEligible = false,
                    phaseOffset = idx * 0.92f
                )
            )
        }
        soldiers.add(
            NpcSoldier(
                id = "missile_commander",
                displayName = "Col. Mercer (Launch Commander)",
                role = NpcRole.MISSILE_COMMANDER,
                appearance = SoldierAppearance.LEADER_OFFICER,
                x = 56.8f, y = 0.57f, z = -63.2f, yawDeg = -90f,
                homeX = 56.8f, homeZ = -63.2f, homeYawDeg = -90f,
                waypoints = listOf(56.8f to -62.5f, 56.8f to -69.5f),
                saluteEligible = true,
                phaseOffset = 0.5f,
                greetingLine = "Col. Mercer: Command console ready for visual simulation, Sir."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "missile_support_officer",
                displayName = "Lt. Okafor (Ops Officer)",
                role = NpcRole.CONVERSING_PAIR,
                appearance = SoldierAppearance.LEADER_OFFICER,
                x = 57.6f, y = 0.57f, z = -69.4f, yawDeg = -90f,
                homeX = 57.6f, homeZ = -69.4f, homeYawDeg = -90f,
                saluteEligible = true,
                phaseOffset = 0.9f,
                greetingLine = "Lt. Okafor: All control-room consoles reporting green, Sir."
            )
        )
        // Phase 04 Command Room Living Activity Additions (+2 specialists = 7 active inside Missile Command Room, 66 base total)
        soldiers.add(
            NpcSoldier(
                id = "missile_display_analyst",
                displayName = "Spc. Farah (Display Analyst)",
                role = NpcRole.MISSILE_DISPLAY_ANALYST,
                appearance = SoldierAppearance.DESERT_PATROL,
                x = 50.85f, y = 0.57f, z = -64.2f, yawDeg = -90f,
                homeX = 50.85f, homeZ = -64.2f, homeYawDeg = -90f,
                saluteEligible = true,
                phaseOffset = 0.35f,
                greetingLine = "Spc. Farah: Wall displays and environmental feeds verified, Sir."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "missile_desk_runner",
                displayName = "Cpl. Kareem (Ops Coordinator)",
                role = NpcRole.BASE_PATROL,
                appearance = SoldierAppearance.REGULAR_OLIVE,
                x = 56.2f, y = 0.57f, z = -61.8f, yawDeg = -90f,
                homeX = 56.2f, homeZ = -61.8f, homeYawDeg = -90f,
                waypoints = listOf(56.2f to -61.8f, 54.4f to -64.3f, 54.4f to -67.8f, 56.2f to -70.1f),
                saluteEligible = true,
                phaseOffset = 1.25f,
                greetingLine = "Cpl. Kareem: Coordinating telemetry briefs between desks, Sir."
            )
        )

        // 9. MOTOR POOL MECHANICS & WORKSHOP PERSONNEL (4: 2 Active Engine Mechanics, 1 Toolbox Carrier, 1 Inspector)
        soldiers.add(
            NpcSoldier(
                id = "mech_bay_1",
                displayName = "Sgt. Kowalski (Lead Mechanic)",
                role = NpcRole.MECHANIC_WORKING,
                appearance = SoldierAppearance.DESERT_PATROL,
                x = 81.4f, y = 0.06f, z = -18.5f, yawDeg = 90f,
                homeX = 81.4f, homeZ = -18.5f, homeYawDeg = 90f,
                saluteEligible = false,
                phaseOffset = 0.25f,
                greetingLine = "Sgt. Kowalski: Bay 01 cargo truck engine servicing underway."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "mech_bay_2",
                displayName = "Spc. Hassan (Field Mechanic)",
                role = NpcRole.MECHANIC_WORKING,
                appearance = SoldierAppearance.REGULAR_OLIVE,
                x = 81.4f, y = 0.06f, z = 1.5f, yawDeg = 90f,
                homeX = 81.4f, homeZ = 1.5f, homeYawDeg = 90f,
                saluteEligible = false,
                phaseOffset = 1.35f,
                greetingLine = "Spc. Hassan: Bay 02 tactical utility inspection in progress."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "mech_carrier_1",
                displayName = "Pfc. Delgado (Parts Tech)",
                role = NpcRole.MECHANIC_CARRIER,
                appearance = SoldierAppearance.DESERT_PATROL,
                x = 90.0f, y = 0.05f, z = 10.5f, yawDeg = 180f,
                homeX = 90.0f, homeZ = 10.5f, homeYawDeg = 180f,
                waypoints = listOf(90.0f to 11.5f, 80.2f to 1.5f, 80.2f to -18.5f, 94.0f to -14.0f),
                carriesToolbox = true,
                saluteEligible = true,
                phaseOffset = 0.65f,
                greetingLine = "Pfc. Delgado: Delivering diagnostic toolkit to Bay 01, Sir."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "mech_inspector_4",
                displayName = "Cpl. Becker (Motor Inspector)",
                role = NpcRole.OFFICER_SCHEDULE,
                appearance = SoldierAppearance.LEADER_OFFICER,
                x = 76.0f, y = 0.05f, z = 6.0f, yawDeg = 90f,
                homeX = 76.0f, homeZ = 6.0f, homeYawDeg = 90f,
                waypoints = listOf(76.0f to 6.0f, 76.0f to -22.0f, 64.0f to -22.0f, 64.0f to 6.0f),
                saluteEligible = true,
                phaseOffset = 0.45f,
                greetingLine = "Cpl. Becker: Drivable fleet vehicles fueled and cleared, Sir."
            )
        )

        // 10. LIVING BASE SCHEDULED OFFICERS, CONVERSING PAIR & FACILITY CARRIERS (6)
        soldiers.add(
            NpcSoldier(
                id = "officer_sched_1",
                displayName = "Maj. Sterling (Base Duty Officer)",
                role = NpcRole.OFFICER_SCHEDULE,
                appearance = SoldierAppearance.LEADER_OFFICER,
                x = 18f, y = 0.05f, z = 18f, yawDeg = 0f,
                homeX = 18f, homeZ = 18f, homeYawDeg = 0f,
                waypoints = listOf(18f to -2f, 18f to 42f, 44f to 42f, 44f to -2f),
                saluteEligible = true,
                phaseOffset = 0.30f,
                greetingLine = "Maj. Sterling: All sectors operating on daily schedule, Sir."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "officer_sched_2",
                displayName = "Lt. Harper (Logistics Officer)",
                role = NpcRole.OFFICER_SCHEDULE,
                appearance = SoldierAppearance.LEADER_OFFICER,
                x = -24f, y = 0.05f, z = 20f, yawDeg = 180f,
                homeX = -24f, homeZ = 20f, homeYawDeg = 180f,
                waypoints = listOf(-24f to 44f, -48f to 44f, -48f to -4f, -24f to -4f),
                saluteEligible = true,
                phaseOffset = 0.72f,
                greetingLine = "Lt. Harper: Supply and barracks rounds complete, Sir."
            )
        )
        // Conversing soldier pair near Canteen Terrace
        soldiers.add(
            NpcSoldier(
                id = "conv_soldier_1",
                displayName = "Cpl. Flynn (Off-Duty)",
                role = NpcRole.CONVERSING_PAIR,
                appearance = SoldierAppearance.REGULAR_OLIVE,
                x = 92.4f, y = 0.05f, z = 57.5f, yawDeg = 90f,
                homeX = 92.4f, homeZ = 57.5f, homeYawDeg = 90f,
                saluteEligible = true,
                phaseOffset = 0.15f,
                greetingLine = "Cpl. Flynn: Good afternoon, Sir!"
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "conv_soldier_2",
                displayName = "Pvt. Kim (Off-Duty)",
                role = NpcRole.CONVERSING_PAIR,
                appearance = SoldierAppearance.DESERT_PATROL,
                x = 94.0f, y = 0.05f, z = 57.5f, yawDeg = -90f,
                homeX = 94.0f, homeZ = 57.5f, homeYawDeg = -90f,
                saluteEligible = true,
                phaseOffset = 1.65f,
                greetingLine = "Pvt. Kim: Standing by for next shift, Sir!"
            )
        )
        // Two equipment-carrying runners walking between Medical, HQ, and Motor Pool
        soldiers.add(
            NpcSoldier(
                id = "supply_carrier_1",
                displayName = "Spc. Ross (Supply Runner)",
                role = NpcRole.MECHANIC_CARRIER,
                appearance = SoldierAppearance.REGULAR_OLIVE,
                x = 58f, y = 0.05f, z = 44f, yawDeg = 180f,
                homeX = 58f, homeZ = 44f, homeYawDeg = 180f,
                waypoints = listOf(58f to 52f, 58f to 16f, 74f to 16f, 74f to 52f),
                carriesToolbox = true,
                saluteEligible = true,
                phaseOffset = 0.44f,
                greetingLine = "Spc. Ross: Transferring field kit to Motor Pool, Sir."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "supply_carrier_2",
                displayName = "Pfc. Ortiz (Comms Runner)",
                role = NpcRole.MECHANIC_CARRIER,
                appearance = SoldierAppearance.DESERT_PATROL,
                x = -36f, y = 0.05f, z = -34f, yawDeg = 0f,
                homeX = -36f, homeZ = -34f, homeYawDeg = 0f,
                waypoints = listOf(-36f to -34f, -36f to -64f, -48f to -64f, -48f to -34f),
                carriesToolbox = true,
                saluteEligible = true,
                phaseOffset = 0.98f,
                greetingLine = "Pfc. Ortiz: Carrying relay pack to Radar Ops, Sir."
            )
        )
    }

    val nightlyRoutine = NightlyBaseRoutineCoordinator()

    fun updateAll(
        dt: Float,
        worldTime: Float,
        playerX: Float,
        playerY: Float,
        playerZ: Float,
        colliders: List<AABB>,
        vehicles: List<DrivableVehicle> = emptyList(),
        doors: List<InteractiveDoor> = emptyList(),
        isNightTime: Boolean = false,
        onSaluteSound: () -> Unit
    ) {
        frameCounter++

        // Phase 05: Drive the automatic 4-stage Nightly Military Base Routine
        nightlyRoutine.update(
            dt = dt,
            worldTime = worldTime,
            isNightTime = isNightTime,
            soldiers = soldiers,
            doors = doors,
            colliders = colliders
        )

        val routineActive = nightlyRoutine.phase != NightRoutinePhase.DAYTIME

        for (i in soldiers.indices) {
            val npc = soldiers[i]
            // Participating soldiers in active night routine are driven directly by nightlyRoutine
            if (routineActive && nightlyRoutine.isRoutineParticipant(npc) && npc.nightState != NpcNightState.DAYTIME_NORMAL) {
                continue
            }

            val distSq = (npc.x - playerX) * (npc.x - playerX) + (npc.z - playerZ) * (npc.z - playerZ)
            // Distance-based AI tick throttling for mobile CPU optimization
            val stepDt = when {
                distSq < 55f * 55f -> dt
                distSq < 120f * 120f -> {
                    if ((frameCounter + i) % 2 != 0) continue
                    dt * 2f
                }
                else -> {
                    if ((frameCounter + i) % 4 != 0) continue
                    dt * 4f
                }
            }
            npc.update(stepDt, worldTime, playerX, playerY, playerZ, colliders, vehicles) { salutingNpc ->
                lastSaluteEventText = salutingNpc.greetingLine
                lastSaluteTimestamp = worldTime
                onSaluteSound()
            }
        }
    }

    /**
     * Finds the nearest interactable Gate Leader or Guard within 5m for optional greeting interaction.
     */
    fun findNearestGreetingNpc(playerX: Float, playerZ: Float): NpcSoldier? {
        var best: NpcSoldier? = null
        var bestDist = 5.0f
        for (npc in soldiers) {
            if (!npc.saluteEligible || npc.y > 1.5f) continue
            val d = hypot(npc.x - playerX, npc.z - playerZ)
            if (d < bestDist) {
                bestDist = d
                best = npc
            }
        }
        return best
    }
}
