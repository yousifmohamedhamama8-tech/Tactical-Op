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
    MISSILE_DISPLAY_ANALYST,
    // Phase 06 Working Military Kitchen & Hospital Living Staff Roles
    KITCHEN_HEAD_CHEF,
    KITCHEN_ASSISTANT_CHEF,
    KITCHEN_PREP_STAFF,
    KITCHEN_SERVING_STAFF,
    KITCHEN_CLEANING_STAFF,
    HOSPITAL_DOCTOR,
    HOSPITAL_NURSE,
    HOSPITAL_RECEPTIONIST,
    HOSPITAL_PATIENT_BED,
    HOSPITAL_PATIENT_WAITING,
    // Phase 09 Military Airfield & Main Gate Inspection Specialists
    AIRFIELD_MARSHALLER,
    AIRFIELD_MECHANIC,
    AIRFIELD_CREW_WAITING,
    GATE_INSPECTOR,
    GATE_SUPERVISOR,
    // Phase 10 Expanded Living Base & Night Security Roles
    SUPPLY_STORAGE_WORKER,
    TROOP_WAITING_SOLDIER,
    NIGHT_SECURITY_PATROL,
    BASE_RUNNER,
    // Update 11: Weapons Factory, Missile Production, Missile Storage & Airfield Control Tower staff
    FACTORY_WORKER,
    FACTORY_SUPERVISOR,
    AIRFIELD_TOWER_CONTROLLER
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
    VIEWING_DISPLAY,
    // Phase 06 Kitchen & Hospital Living States
    COOKING_STOVE,
    FOOD_PREP,
    SERVING_COUNTER,
    CLEANING_KITCHEN,
    MEDICAL_EXAMINING,
    MEDICAL_ROUNDS,
    MEDICAL_RECEPTION,
    PATIENT_BED_REST,
    PATIENT_WAITING,
    // Update 14: Respectful Base Mosque Prayer State
    PRAYING
}

class NpcSoldier(
    val id: String,
    val displayName: String,
    val role: NpcRole,
    var appearance: SoldierAppearance,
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
    val greetingLine: String = "Standing ready, Sir.",
    val carriesFlashlightAtNight: Boolean = false,
    var unitId: BaseUnitId = inferUnitFor(id, role),
    var isUnitLeader: Boolean = inferLeaderFor(id, role),
    val isFixedEntranceGuard: Boolean = false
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

    // Phase 06 Daily Noon Lunch Routine state
    var lunchState: NpcLunchState = NpcLunchState.NORMAL_DUTY
    var assignedCanteenSeat: CanteenSeatSlot? = null

    // Phase 09 Morning Formation & Troop Transport state
    var formationState: NpcFormationState = NpcFormationState.NORMAL_DUTY
    var transportState: PassengerTransportState = PassengerTransportState.NONE
    var assignedTransportVehicleId: String? = null
    var assignedTransportSeatSlot: Int = -1
    // Update 15: Prevents NpcSoldierManager.update from overwriting active DailySoldierLifeCoordinator animations
    var isDrivenByDailyLife: Boolean = false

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
        NpcRole.KITCHEN_HEAD_CHEF -> NpcState.COOKING_STOVE
        NpcRole.KITCHEN_ASSISTANT_CHEF -> NpcState.COOKING_STOVE
        NpcRole.KITCHEN_PREP_STAFF -> NpcState.FOOD_PREP
        NpcRole.KITCHEN_SERVING_STAFF -> NpcState.SERVING_COUNTER
        NpcRole.KITCHEN_CLEANING_STAFF -> NpcState.CLEANING_KITCHEN
        NpcRole.HOSPITAL_DOCTOR -> NpcState.MEDICAL_EXAMINING
        NpcRole.HOSPITAL_NURSE -> NpcState.MEDICAL_ROUNDS
        NpcRole.HOSPITAL_RECEPTIONIST -> NpcState.MEDICAL_RECEPTION
        NpcRole.HOSPITAL_PATIENT_BED -> NpcState.PATIENT_BED_REST
        NpcRole.HOSPITAL_PATIENT_WAITING -> NpcState.PATIENT_WAITING
        NpcRole.AIRFIELD_MARSHALLER -> NpcState.SUPERVISING
        NpcRole.AIRFIELD_MECHANIC -> NpcState.MAINTENANCE_WORK
        NpcRole.AIRFIELD_CREW_WAITING -> NpcState.SITTING
        NpcRole.GATE_INSPECTOR -> NpcState.SUPERVISING
        NpcRole.GATE_SUPERVISOR -> NpcState.PATROLLING
        NpcRole.SUPPLY_STORAGE_WORKER -> NpcState.CARRYING_PROP
        NpcRole.TROOP_WAITING_SOLDIER -> NpcState.IDLE
        NpcRole.NIGHT_SECURITY_PATROL -> NpcState.PATROLLING
        NpcRole.BASE_RUNNER -> NpcState.PATROLLING
        NpcRole.FACTORY_WORKER -> NpcState.MAINTENANCE_WORK
        NpcRole.FACTORY_SUPERVISOR -> NpcState.SUPERVISING
        NpcRole.AIRFIELD_TOWER_CONTROLLER -> NpcState.OPERATING_CONSOLE
    }

    companion object {
        fun inferUnitFor(id: String, role: NpcRole): BaseUnitId = when (role) {
            NpcRole.GATE_GUARD,
            NpcRole.GATE_LEADER,
            NpcRole.WATCHTOWER_GUARD,
            NpcRole.GATE_INSPECTOR,
            NpcRole.GATE_SUPERVISOR,
            NpcRole.NIGHT_SECURITY_PATROL -> BaseUnitId.BASE_SECURITY

            NpcRole.RADAR_OPERATOR,
            NpcRole.RADAR_SUPERVISOR -> BaseUnitId.AIR_DEFENSE

            NpcRole.MISSILE_OPERATOR,
            NpcRole.MISSILE_COMMANDER,
            NpcRole.MISSILE_DISPLAY_ANALYST -> BaseUnitId.MISSILE_UNIT

            NpcRole.SUPPLY_STORAGE_WORKER,
            NpcRole.KITCHEN_HEAD_CHEF,
            NpcRole.KITCHEN_ASSISTANT_CHEF,
            NpcRole.KITCHEN_PREP_STAFF,
            NpcRole.KITCHEN_SERVING_STAFF,
            NpcRole.KITCHEN_CLEANING_STAFF -> BaseUnitId.LOGISTICS

            NpcRole.MECHANIC_WORKING,
            NpcRole.MECHANIC_CARRIER,
            NpcRole.FACTORY_WORKER,
            NpcRole.FACTORY_SUPERVISOR -> BaseUnitId.MAINTENANCE

            NpcRole.HOSPITAL_DOCTOR,
            NpcRole.HOSPITAL_NURSE,
            NpcRole.HOSPITAL_RECEPTIONIST,
            NpcRole.HOSPITAL_PATIENT_BED,
            NpcRole.HOSPITAL_PATIENT_WAITING -> BaseUnitId.MEDICAL

            NpcRole.TRAIN_GROUP_A,
            NpcRole.TRAIN_GROUP_A_LEADER,
            NpcRole.TRAIN_GROUP_B,
            NpcRole.TRAIN_GROUP_B_LEADER,
            NpcRole.TRAIN_GROUP_C_RANGE,
            NpcRole.TRAIN_GROUP_C_LEADER,
            NpcRole.TROOP_WAITING_SOLDIER -> BaseUnitId.TRAINING

            NpcRole.AIRFIELD_MARSHALLER,
            NpcRole.AIRFIELD_MECHANIC,
            NpcRole.AIRFIELD_CREW_WAITING,
            NpcRole.AIRFIELD_TOWER_CONTROLLER -> BaseUnitId.AIRFIELD

            NpcRole.OFFICER_SCHEDULE -> BaseUnitId.ADMIN_HQ
            else -> when {
                id.contains("missile") -> BaseUnitId.MISSILE_UNIT
                id.contains("radar") || id.contains("air_def") -> BaseUnitId.AIR_DEFENSE
                id.contains("airfield") -> BaseUnitId.AIRFIELD
                id.contains("supply") || id.contains("logistics") -> BaseUnitId.LOGISTICS
                id.contains("hq") || id.contains("admin") -> BaseUnitId.ADMIN_HQ
                id.contains("gate") || id.contains("sec") -> BaseUnitId.BASE_SECURITY
                else -> BaseUnitId.TRAINING
            }
        }

        fun inferLeaderFor(id: String, role: NpcRole): Boolean = when (role) {
            NpcRole.GATE_LEADER,
            NpcRole.GATE_SUPERVISOR,
            NpcRole.TRAIN_GROUP_A_LEADER,
            NpcRole.TRAIN_GROUP_B_LEADER,
            NpcRole.TRAIN_GROUP_C_LEADER,
            NpcRole.RADAR_SUPERVISOR,
            NpcRole.MISSILE_COMMANDER,
            NpcRole.KITCHEN_HEAD_CHEF,
            NpcRole.HOSPITAL_DOCTOR,
            NpcRole.AIRFIELD_MARSHALLER,
            NpcRole.OFFICER_SCHEDULE,
            NpcRole.FACTORY_SUPERVISOR -> true
            else -> id.contains("leader") || id.contains("commander") || id.contains("supervisor")
        }
    }

    fun isInIncompatibleActivity(): Boolean {
        return state == NpcState.TRAINING_PT ||
            state == NpcState.TRAINING_FORMATION ||
            state == NpcState.TRAINING_RANGE ||
            state == NpcState.SITTING ||
            state == NpcState.OPERATING_CONSOLE ||
            state == NpcState.MAINTENANCE_WORK ||
            state == NpcState.COOKING_STOVE ||
            state == NpcState.FOOD_PREP ||
            state == NpcState.SERVING_COUNTER ||
            state == NpcState.MEDICAL_RECEPTION ||
            state == NpcState.PATIENT_BED_REST ||
            state == NpcState.PATIENT_WAITING ||
            state == NpcState.PRAYING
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
        doors: List<InteractiveDoor> = emptyList(),
        allowSalute: Boolean = true,
        isNightTime: Boolean = false,
        onSaluteTriggered: (NpcSoldier) -> Unit
    ) {
        stateTimer += dt
        if (saluteCooldown > 0f) saluteCooldown = (saluteCooldown - dt).coerceAtLeast(0f)

        val distXZ = hypot(playerX - x, playerZ - z)
        val distY = kotlin.math.abs(playerY - y)

        // 1. Independent Military Salute Proximity Check (suppressed during live Main Menu background mode)
        if (allowSalute && saluteEligible && state != NpcState.SALUTING && !isInIncompatibleActivity() && saluteCooldown <= 0f) {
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
                // Fixed entrance guards remain anchored at their assigned side of the doorway with alert observation
                if (isFixedEntranceGuard) {
                    x = homeX
                    z = homeZ
                    yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-6f * dt))
                    HumanoidPose.setGuardObserve(targetPose, worldTime, phaseOffset, carriesWeaponProp)
                } else {
                    yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-4f * dt))
                    HumanoidPose.setIdle(targetPose, worldTime, phaseOffset, carriesWeaponProp)
                }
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
                // Update 14 Part 2 §2: Designated night-shift security patrols ONLY patrol their routes at night;
                // during daylight they stand alert at their assigned staging post instead of running night loops.
                if (role == NpcRole.NIGHT_SECURITY_PATROL && !isNightTime) {
                    val distHome = hypot(homeX - x, homeZ - z)
                    if (distHome > 0.6f) {
                        stepTowards(homeX, homeZ, speed = 1.65f, dt = dt, colliders = colliders, vehicles = vehicles, doors = doors)
                        HumanoidPose.setLocomotion(targetPose, walkPhase, 0.50f, isSprinting = false, isCrouching = false, holdingWeapon = carriesWeaponProp)
                    } else {
                        isCurrentlyMoving = false
                        yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-5f * dt))
                        HumanoidPose.setGuardObserve(targetPose, worldTime, phaseOffset, carriesWeaponProp)
                    }
                } else if (waypoints.size >= 2) {
                    val target = waypoints[waypointIndex]
                    val moveSpeed = when (role) {
                        NpcRole.WATCHTOWER_GUARD -> 1.05f
                        NpcRole.OFFICER_SCHEDULE -> 1.95f
                        NpcRole.NIGHT_SECURITY_PATROL -> 1.65f
                        else -> 1.75f
                    }
                    val reached = stepTowards(target.first, target.second, speed = moveSpeed, dt = dt, colliders = colliders, vehicles = vehicles, doors = doors)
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
                    val reached = stepTowards(target.first, target.second, speed = 1.55f, dt = dt, colliders = colliders, vehicles = vehicles, doors = doors)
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
                    val reached = stepTowards(target.first, target.second, speed = 1.35f, dt = dt, colliders = colliders, vehicles = vehicles, doors = doors)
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
                val reached = stepTowards(homeX, homeZ, speed = 1.6f, dt = dt, colliders = colliders, vehicles = vehicles, doors = doors)
                if (reached) {
                    state = defaultStateFor(role)
                }
                HumanoidPose.setLocomotion(targetPose, walkPhase, 0.52f, isSprinting = false, isCrouching = false, holdingWeapon = carriesWeaponProp)
            }

            // =========================================================================
            // PHASE 06: WORKING MILITARY KITCHEN & MILITARY HOSPITAL LIVING STATES
            // =========================================================================
            NpcState.COOKING_STOVE -> {
                val cycle = (worldTime + phaseOffset * 4.3f) % 16f
                if (waypoints.size >= 2 && cycle > 11.2f) {
                    val target = waypoints[waypointIndex]
                    val reached = stepTowards(target.first, target.second, speed = 1.15f, dt = dt, colliders = colliders, vehicles = vehicles, doors = doors)
                    if (reached) waypointIndex = (waypointIndex + 1) % waypoints.size
                    HumanoidPose.setLocomotion(targetPose, walkPhase, 0.42f, isSprinting = false, isCrouching = false, holdingWeapon = false)
                } else {
                    isCurrentlyMoving = false
                    yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-5f * dt))
                    HumanoidPose.setCookingStir(targetPose, worldTime, phaseOffset)
                }
            }

            NpcState.FOOD_PREP -> {
                val cycle = (worldTime + phaseOffset * 3.7f) % 15f
                if (waypoints.size >= 2 && cycle > 11.0f) {
                    val target = waypoints[waypointIndex]
                    val reached = stepTowards(target.first, target.second, speed = 1.15f, dt = dt, colliders = colliders, vehicles = vehicles, doors = doors)
                    if (reached) waypointIndex = (waypointIndex + 1) % waypoints.size
                    HumanoidPose.setLocomotion(targetPose, walkPhase, 0.40f, isSprinting = false, isCrouching = false, holdingWeapon = false)
                } else {
                    isCurrentlyMoving = false
                    yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-5f * dt))
                    HumanoidPose.setCookingPrep(targetPose, worldTime, phaseOffset)
                }
            }

            NpcState.SERVING_COUNTER -> {
                val cycle = (worldTime + phaseOffset * 3.1f) % 14f
                if (waypoints.size >= 2 && cycle > 9.5f) {
                    val target = waypoints[waypointIndex]
                    val reached = stepTowards(target.first, target.second, speed = 1.10f, dt = dt, colliders = colliders, vehicles = vehicles, doors = doors)
                    if (reached) waypointIndex = (waypointIndex + 1) % waypoints.size
                    HumanoidPose.setLocomotion(targetPose, walkPhase, 0.38f, isSprinting = false, isCrouching = false, holdingWeapon = false)
                } else {
                    isCurrentlyMoving = false
                    yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-6f * dt))
                    HumanoidPose.setServingMeal(targetPose, worldTime, phaseOffset)
                }
            }

            NpcState.CLEANING_KITCHEN -> {
                val cycle = (worldTime + phaseOffset * 5.2f) % 18f
                if (waypoints.size >= 2 && cycle > 11.5f) {
                    val target = waypoints[waypointIndex]
                    val reached = stepTowards(target.first, target.second, speed = 1.18f, dt = dt, colliders = colliders, vehicles = vehicles, doors = doors)
                    if (reached) waypointIndex = (waypointIndex + 1) % waypoints.size
                    HumanoidPose.setLocomotion(targetPose, walkPhase, 0.42f, isSprinting = false, isCrouching = false, holdingWeapon = false)
                } else {
                    isCurrentlyMoving = false
                    yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-5f * dt))
                    HumanoidPose.setCleaningCounter(targetPose, worldTime, phaseOffset)
                }
            }

            NpcState.MEDICAL_EXAMINING -> {
                val cycle = (worldTime + phaseOffset * 4.5f) % 18f
                if (waypoints.size >= 2 && cycle > 12.0f) {
                    val target = waypoints[waypointIndex]
                    val reached = stepTowards(target.first, target.second, speed = 1.15f, dt = dt, colliders = colliders, vehicles = vehicles, doors = doors)
                    if (reached) waypointIndex = (waypointIndex + 1) % waypoints.size
                    HumanoidPose.setLocomotion(targetPose, walkPhase, 0.42f, isSprinting = false, isCrouching = false, holdingWeapon = false)
                } else {
                    isCurrentlyMoving = false
                    yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-5f * dt))
                    if (cycle < 6.5f) {
                        HumanoidPose.setMedicalExamine(targetPose, worldTime, phaseOffset)
                    } else {
                        HumanoidPose.setMedicalChartReview(targetPose, worldTime, phaseOffset)
                    }
                }
            }

            NpcState.MEDICAL_ROUNDS -> {
                val cycle = (worldTime + phaseOffset * 3.9f) % 14f
                if (waypoints.size >= 2 && cycle > 6.5f) {
                    val target = waypoints[waypointIndex]
                    val reached = stepTowards(target.first, target.second, speed = 1.25f, dt = dt, colliders = colliders, vehicles = vehicles, doors = doors)
                    if (reached) waypointIndex = (waypointIndex + 1) % waypoints.size
                    HumanoidPose.setLocomotion(targetPose, walkPhase, 0.45f, isSprinting = false, isCrouching = false, holdingWeapon = false)
                } else {
                    isCurrentlyMoving = false
                    HumanoidPose.setMedicalChartReview(targetPose, worldTime, phaseOffset)
                }
            }

            NpcState.MEDICAL_RECEPTION -> {
                isCurrentlyMoving = false
                yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-5f * dt))
                HumanoidPose.setConsoleTyping(targetPose, worldTime, phaseOffset)
            }

            NpcState.PATIENT_BED_REST -> {
                isCurrentlyMoving = false
                yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-5f * dt))
                HumanoidPose.setPatientResting(targetPose, worldTime, phaseOffset)
            }

            NpcState.PATIENT_WAITING -> {
                isCurrentlyMoving = false
                yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-5f * dt))
                HumanoidPose.setSit(targetPose, worldTime, phaseOffset, holdingWeapon = false)
            }

            NpcState.PRAYING -> {
                isCurrentlyMoving = false
                yawDeg = lerpAngle(yawDeg, routineTargetYaw, 1f - exp(-6f * dt))
                HumanoidPose.setPrayer(targetPose, worldTime + phaseOffset * 0.25f)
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
        vehicles: List<DrivableVehicle>,
        doors: List<InteractiveDoor>
    ): Boolean {
        val dx = tx - x
        val dz = tz - z
        val dist = hypot(dx, dz)
        if (dist < 0.42f) {
            isCurrentlyMoving = false
            return true
        }
        val nx = dx / dist
        val nz = dz / dist
        var nextX = x + nx * speed * dt
        var nextZ = z + nz * speed * dt

        // Phase 06 Global Wall & Closed-Door Collision Fix:
        // Enforce static wall/furniture colliders and closed doors for ALL walking NPCs (outdoor & indoor alike),
        // skipping only elevated watchtower sentinels on catwalks (y > 5.0f).
        if (y < 5.0f) {
            val npcFeetY = y
            val npcHeadY = y + 1.75f
            for (box in colliders) {
                if (box.maxY < npcFeetY + 0.35f || box.minY > npcHeadY) continue
                if (box.pushOutCircleXZ(nextX, nextZ, 0.38f, pushScratch)) {
                    nextX = pushScratch[0]
                    nextZ = pushScratch[1]
                }
            }
            for (door in doors) {
                if (door.distanceTo(nextX, nextZ) < 3.6f && !door.isOpen) {
                    door.isOpen = true
                }
                if (!door.blocksMovement()) continue
                if (door.closedCollider.pushOutCircleXZ(nextX, nextZ, 0.38f, pushScratch)) {
                    nextX = pushScratch[0]
                    nextZ = pushScratch[1]
                }
            }
            if (y < 0.35f) {
                for (veh in vehicles) {
                    if (veh.worldColliderAabb().pushOutCircleXZ(nextX, nextZ, 0.55f, pushScratch)) {
                        nextX = pushScratch[0]
                        nextZ = pushScratch[1]
                    }
                }
                // Update 15: Prevent casual patrolling NPCs from wading into the recessed Swimming Pool water basin
                if (BaseNavigationGraph.isInsideSwimmingPoolWater(nextX, nextZ)) {
                    nextX = x
                    nextZ = z
                }
            }
        }
        val actualMoved = hypot(nextX - x, nextZ - z)
        x = nextX
        z = nextZ
        if (y < 0.35f) {
            y = BaseNavigationGraph.sampleWorldGroundY(x, z)
        }
        val desiredYaw = (atan2(nx.toDouble(), nz.toDouble()) * 180.0 / PI).toFloat()
        yawDeg = lerpAngle(yawDeg, desiredYaw, 1f - exp(-7.5f * dt))
        // Displacement-synced stride: legs only advance proportionally to actual ground distance covered (zero sliding!)
        walkPhase += actualMoved * 3.15f
        isCurrentlyMoving = actualMoved > 0.002f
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
                displayName = "Pvt. Mercer (Gate Sentinel W)",
                role = NpcRole.GATE_GUARD,
                appearance = SoldierAppearance.GUARD_HEAVY,
                x = -6.8f, y = 0f, z = 123.5f, yawDeg = 0f,
                homeX = -6.8f, homeZ = 123.5f, homeYawDeg = 0f,
                carriesWeaponProp = true,
                saluteEligible = true,
                phaseOffset = 0.45f,
                greetingLine = "Gate Sentinel: Clear to proceed, Sir.",
                isFixedEntranceGuard = true
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "gate_guard_2",
                displayName = "Cpl. Dalton (Gate Sentinel E)",
                role = NpcRole.GATE_GUARD,
                appearance = SoldierAppearance.GUARD_HEAVY,
                x = 6.8f, y = 0f, z = 123.5f, yawDeg = 0f,
                homeX = 6.8f, homeZ = 123.5f, homeYawDeg = 0f,
                carriesWeaponProp = true,
                saluteEligible = true,
                phaseOffset = 0.78f,
                greetingLine = "Cpl. Dalton: Main gate all clear, Sir.",
                isFixedEntranceGuard = true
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

        // ============================================================
        // PHASE 06: WORKING MILITARY KITCHEN STAFF (6 Personnel inside base_canteen)
        // base_canteen: cx=102, cz=67, yaw=180° (wx = 102 - lx, wz = 67 - lz, floorY = 0.57)
        // ============================================================
        soldiers.add(
            NpcSoldier(
                id = "kitchen_head_chef",
                displayName = "Sgt. Farid (Head Chef)",
                role = NpcRole.KITCHEN_HEAD_CHEF,
                appearance = SoldierAppearance.CHEF_WHITE,
                x = 109.2f, y = 0.57f, z = 71.35f, yawDeg = 0f,
                homeX = 109.2f, homeZ = 71.35f, homeYawDeg = 0f,
                waypoints = listOf(109.2f to 71.35f, 106.4f to 71.25f),
                saluteEligible = false,
                phaseOffset = 0.15f,
                greetingLine = "Head Chef Farid: Hot meals simmering on schedule, Sir!"
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "kitchen_asst_chef_1",
                displayName = "Cpl. Tariq (Assistant Chef)",
                role = NpcRole.KITCHEN_ASSISTANT_CHEF,
                appearance = SoldierAppearance.CHEF_WHITE,
                x = 104.4f, y = 0.57f, z = 71.35f, yawDeg = 0f,
                homeX = 104.4f, homeZ = 71.35f, homeYawDeg = 0f,
                waypoints = listOf(104.4f to 71.35f, 92.2f to 71.0f),
                saluteEligible = false,
                phaseOffset = 0.82f,
                greetingLine = "Cpl. Tariq: Main course ready for serving line."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "kitchen_asst_chef_2",
                displayName = "Spc. Nadia (Assistant Chef)",
                role = NpcRole.KITCHEN_ASSISTANT_CHEF,
                appearance = SoldierAppearance.CHEF_WHITE,
                x = 112.4f, y = 0.57f, z = 71.35f, yawDeg = 0f,
                homeX = 112.4f, homeZ = 71.35f, homeYawDeg = 0f,
                waypoints = listOf(112.4f to 71.35f, 108.2f to 70.85f),
                saluteEligible = false,
                phaseOffset = 1.48f,
                greetingLine = "Spc. Nadia: Utensils washed and kitchen prep clean."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "kitchen_prep_staff",
                displayName = "Pfc. Omar (Food Prep)",
                role = NpcRole.KITCHEN_PREP_STAFF,
                appearance = SoldierAppearance.CHEF_WHITE,
                x = 99.0f, y = 0.57f, z = 71.35f, yawDeg = 0f,
                homeX = 99.0f, homeZ = 71.35f, homeYawDeg = 0f,
                waypoints = listOf(99.0f to 71.35f, 94.8f to 71.35f),
                saluteEligible = false,
                phaseOffset = 2.05f,
                greetingLine = "Pfc. Omar: Fresh vegetables and trays prepped."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "kitchen_serving_staff",
                displayName = "Spc. Rami (Serving Line)",
                role = NpcRole.KITCHEN_SERVING_STAFF,
                appearance = SoldierAppearance.CHEF_WHITE,
                x = 104.2f, y = 0.57f, z = 69.95f, yawDeg = 180f,
                homeX = 104.2f, homeZ = 69.95f, homeYawDeg = 180f,
                waypoints = listOf(107.2f to 69.95f, 102.0f to 69.95f, 97.6f to 69.95f),
                saluteEligible = false,
                phaseOffset = 0.55f,
                greetingLine = "Spc. Rami: Serving line stocked and ready for noon mess."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "kitchen_cleaning_staff",
                displayName = "Pvt. Sami (Kitchen Steward)",
                role = NpcRole.KITCHEN_CLEANING_STAFF,
                appearance = SoldierAppearance.CHEF_WHITE,
                x = 94.6f, y = 0.57f, z = 69.95f, yawDeg = 180f,
                homeX = 94.6f, homeZ = 69.95f, homeYawDeg = 180f,
                waypoints = listOf(94.6f to 69.95f, 91.2f to 69.8f, 91.2f to 66.4f),
                saluteEligible = false,
                phaseOffset = 1.92f,
                greetingLine = "Pvt. Sami: Keeping counters and dining hall spotless."
            )
        )

        // ============================================================
        // PHASE 06: MILITARY HOSPITAL STAFF & FICTIONAL PATIENTS (9 inside medical_clinic)
        // medical_clinic: cx=64, cz=67, yaw=180° (wx = 64 - lx, wz = 67 - lz, floorY = 0.57)
        // ============================================================
        soldiers.add(
            NpcSoldier(
                id = "hospital_doctor_1",
                displayName = "Maj. Dr. Layla (Chief Physician)",
                role = NpcRole.HOSPITAL_DOCTOR,
                appearance = SoldierAppearance.MEDICAL_DOCTOR,
                x = 71.75f, y = 0.57f, z = 69.15f, yawDeg = 32f,
                homeX = 71.75f, homeZ = 69.15f, homeYawDeg = 32f,
                waypoints = listOf(71.75f to 69.15f, 67.6f to 68.45f, 63.8f to 69.15f),
                saluteEligible = true,
                phaseOffset = 0.25f,
                greetingLine = "Dr. Layla: All ward patients stable and vitals nominal."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "hospital_doctor_2",
                displayName = "Capt. Dr. Karim (Attending Doctor)",
                role = NpcRole.HOSPITAL_DOCTOR,
                appearance = SoldierAppearance.MEDICAL_DOCTOR,
                x = 56.65f, y = 0.57f, z = 69.25f, yawDeg = -45f,
                homeX = 56.65f, homeZ = 69.25f, homeYawDeg = -45f,
                waypoints = listOf(56.65f to 69.25f, 56.55f to 66.65f),
                saluteEligible = true,
                phaseOffset = 1.12f,
                greetingLine = "Dr. Karim: Diagnostic wing and exam bay ready."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "hospital_nurse_1",
                displayName = "Lt. Maya (Ward Nurse)",
                role = NpcRole.HOSPITAL_NURSE,
                appearance = SoldierAppearance.MEDICAL_NURSE,
                x = 68.0f, y = 0.57f, z = 68.15f, yawDeg = 0f,
                homeX = 68.0f, homeZ = 68.15f, homeYawDeg = 0f,
                waypoints = listOf(71.4f to 68.15f, 67.4f to 68.15f, 63.4f to 68.15f, 59.8f to 68.15f),
                saluteEligible = true,
                phaseOffset = 0.64f,
                greetingLine = "Nurse Maya: Completing hourly bedside vitals check."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "hospital_nurse_2",
                displayName = "Spc. Huda (Clinical Nurse)",
                role = NpcRole.HOSPITAL_NURSE,
                appearance = SoldierAppearance.MEDICAL_NURSE,
                x = 59.4f, y = 0.57f, z = 70.2f, yawDeg = 0f,
                homeX = 59.4f, homeZ = 70.2f, homeYawDeg = 0f,
                waypoints = listOf(59.4f to 70.2f, 61.5f to 67.8f, 62.6f to 65.2f),
                saluteEligible = true,
                phaseOffset = 1.54f,
                greetingLine = "Nurse Huda: Pharmacy supplies organized and stocked."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "hospital_receptionist",
                displayName = "Cpl. Salma (Medical Reception)",
                role = NpcRole.HOSPITAL_RECEPTIONIST,
                appearance = SoldierAppearance.MEDICAL_NURSE,
                x = 60.4f, y = 0.57f, z = 64.57f, yawDeg = 180f,
                homeX = 60.4f, homeZ = 64.57f, homeYawDeg = 180f,
                saluteEligible = false,
                phaseOffset = 0.42f,
                greetingLine = "Medical Reception: Welcome to Base Hospital."
            )
        )
        // 2 Fictional Patients resting on Clinical Ward Beds (Beds 1 and 3)
        soldiers.add(
            NpcSoldier(
                id = "hospital_patient_bed_1",
                displayName = "Pvt. Bilal (Ward Bed 01)",
                role = NpcRole.HOSPITAL_PATIENT_BED,
                appearance = SoldierAppearance.MEDICAL_PATIENT,
                x = 73.0f, y = 1.37f, z = 70.40f, yawDeg = 180f,
                homeX = 73.0f, homeZ = 70.40f, homeYawDeg = 180f,
                saluteEligible = false,
                phaseOffset = 0.35f
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "hospital_patient_bed_2",
                displayName = "Spc. Youssef (Ward Bed 03)",
                role = NpcRole.HOSPITAL_PATIENT_BED,
                appearance = SoldierAppearance.MEDICAL_PATIENT,
                x = 65.0f, y = 1.37f, z = 70.40f, yawDeg = 180f,
                homeX = 65.0f, homeZ = 70.40f, homeYawDeg = 180f,
                saluteEligible = false,
                phaseOffset = 1.75f
            )
        )
        // 2 Fictional Patients seated calmly in the Hospital Waiting Area
        soldiers.add(
            NpcSoldier(
                id = "hospital_patient_wait_1",
                displayName = "Pfc. Zaid (Waiting Area)",
                role = NpcRole.HOSPITAL_PATIENT_WAITING,
                appearance = SoldierAppearance.MEDICAL_PATIENT,
                x = 72.6f, y = 0.57f, z = 62.55f, yawDeg = 0f,
                homeX = 72.6f, homeZ = 62.55f, homeYawDeg = 0f,
                saluteEligible = false,
                phaseOffset = 0.90f
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "hospital_patient_wait_2",
                displayName = "Pvt. Nabil (Waiting Area)",
                role = NpcRole.HOSPITAL_PATIENT_WAITING,
                appearance = SoldierAppearance.MEDICAL_PATIENT,
                x = 69.4f, y = 0.57f, z = 62.55f, yawDeg = 0f,
                homeX = 69.4f, homeZ = 62.55f, homeYawDeg = 0f,
                saluteEligible = false,
                phaseOffset = 2.25f
            )
        )

        // ============================================================
        // PHASE 09: MILITARY AIRFIELD GROUND CREW (SEC-K, 6 Personnel)
        // ============================================================
        soldiers.add(
            NpcSoldier(
                id = "airfield_marshaller_1",
                displayName = "Sgt. Karim (Helipad Marshaller)",
                role = NpcRole.AIRFIELD_MARSHALLER,
                appearance = SoldierAppearance.LEADER_OFFICER,
                x = 175.5f, y = 0.06f, z = 18.0f, yawDeg = 90f,
                homeX = 175.5f, homeZ = 18.0f, homeYawDeg = 90f,
                waypoints = listOf(175.5f to 16.0f, 175.5f to 20.5f),
                carriesWeaponProp = false,
                saluteEligible = true,
                phaseOffset = 0.25f,
                greetingLine = "Sgt. Karim: Helipad 01 clear for flight operations, Sir."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "airfield_ops_supervisor",
                displayName = "Lt. Hassan (Flight Ops Officer)",
                role = NpcRole.AIRFIELD_MARSHALLER,
                appearance = SoldierAppearance.LEADER_OFFICER,
                x = 161.8f, y = 0.06f, z = 26.0f, yawDeg = 90f,
                homeX = 161.8f, homeZ = 26.0f, homeYawDeg = 90f,
                waypoints = listOf(161.8f to 23.0f, 161.8f to 29.0f),
                carriesWeaponProp = false,
                saluteEligible = true,
                phaseOffset = 0.85f,
                greetingLine = "Lt. Hassan: Airfield SEC-K flight schedule on time, Sir."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "airfield_mech_1",
                displayName = "Spc. Tariq (Aircraft Tech)",
                role = NpcRole.AIRFIELD_MECHANIC,
                appearance = SoldierAppearance.DESERT_PATROL,
                x = 164.0f, y = 0.06f, z = 6.5f, yawDeg = 180f,
                homeX = 164.0f, homeZ = 6.5f, homeYawDeg = 180f,
                carriesWeaponProp = false,
                carriesToolbox = true,
                saluteEligible = false,
                phaseOffset = 0.4f
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "airfield_mech_2",
                displayName = "Cpl. Sami (Apron Mechanic)",
                role = NpcRole.AIRFIELD_MECHANIC,
                appearance = SoldierAppearance.REGULAR_OLIVE,
                x = 197.5f, y = 0.06f, z = 44.0f, yawDeg = 90f,
                homeX = 197.5f, homeZ = 44.0f, homeYawDeg = 90f,
                carriesWeaponProp = false,
                carriesToolbox = true,
                saluteEligible = false,
                phaseOffset = 1.15f
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "airfield_crew_wait_1",
                displayName = "Pfc. Omar (Flight Crew)",
                role = NpcRole.AIRFIELD_CREW_WAITING,
                appearance = SoldierAppearance.REGULAR_OLIVE,
                x = 158.0f, y = 0.06f, z = 34.0f, yawDeg = 90f,
                homeX = 158.0f, homeZ = 34.0f, homeYawDeg = 90f,
                saluteEligible = false,
                phaseOffset = 0.6f
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "airfield_crew_wait_2",
                displayName = "Pvt. Bilal (Transport Crew)",
                role = NpcRole.AIRFIELD_CREW_WAITING,
                appearance = SoldierAppearance.DESERT_PATROL,
                x = 158.0f, y = 0.06f, z = 36.2f, yawDeg = 90f,
                homeX = 158.0f, homeZ = 36.2f, homeYawDeg = 90f,
                saluteEligible = false,
                phaseOffset = 1.4f
            )
        )

        // ============================================================
        // PHASE 09: MAIN GATE CHECKPOINT INSPECTION SPECIALISTS (2)
        // ============================================================
        soldiers.add(
            NpcSoldier(
                id = "gate_inspector_1",
                displayName = "Cpl. Rashid (Vehicle Inspector)",
                role = NpcRole.GATE_INSPECTOR,
                appearance = SoldierAppearance.GUARD_HEAVY,
                x = 7.2f, y = 0.05f, z = 124.2f, yawDeg = -135f,
                homeX = 7.2f, homeZ = 124.2f, homeYawDeg = -135f,
                carriesWeaponProp = false,
                saluteEligible = true,
                phaseOffset = 0.35f,
                greetingLine = "Cpl. Rashid: Checkpoint inspection bay ready for clearance orders, Sir."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "gate_supervisor_1",
                displayName = "Sgt. Firas (Traffic Control)",
                role = NpcRole.GATE_SUPERVISOR,
                appearance = SoldierAppearance.LEADER_OFFICER,
                x = -7.2f, y = 0.05f, z = 114.8f, yawDeg = 45f,
                homeX = -7.2f, homeZ = 114.8f, homeYawDeg = 45f,
                waypoints = listOf(-7.2f to 114.8f, -7.2f to 124.5f),
                carriesWeaponProp = false,
                saluteEligible = true,
                phaseOffset = 0.9f,
                greetingLine = "Sgt. Firas: Entry and exit lanes flowing smoothly, Sir."
            )
        )

        // ============================================================
        // PHASE 10: EXPANDED LIVING BASE PERSONNEL (+24 Soldiers = 90 Total)
        // Supply & Food Storage Workers (4), Troop Waiting Squad (4),
        // Night Security Patrols with Flashlights (6), Distributed Base Personnel (10)
        // ============================================================
        // 1. Supply & Food Storage Loading Bay Workers (4)
        soldiers.add(
            NpcSoldier(
                id = "supply_worker_1",
                displayName = "Cpl. Mazen (Supply Dock)",
                role = NpcRole.SUPPLY_STORAGE_WORKER,
                appearance = SoldierAppearance.DESERT_PATROL,
                x = 29.0f, y = 0.06f, z = 63.8f, yawDeg = 0f,
                homeX = 29.0f, homeZ = 63.8f, homeYawDeg = 0f,
                waypoints = listOf(29.0f to 63.8f, 34.0f to 63.8f, 39.0f to 63.8f),
                carriesToolbox = true,
                saluteEligible = true,
                phaseOffset = 0.25f,
                greetingLine = "Cpl. Mazen: Food and supply bays organized and on schedule, Sir."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "supply_worker_2",
                displayName = "Pvt. Sami (Warehouse)",
                role = NpcRole.SUPPLY_STORAGE_WORKER,
                appearance = SoldierAppearance.REGULAR_OLIVE,
                x = 38.8f, y = 0.06f, z = 64.2f, yawDeg = 180f,
                homeX = 38.8f, homeZ = 64.2f, homeYawDeg = 180f,
                waypoints = listOf(38.8f to 64.2f, 31.2f to 64.2f),
                carriesToolbox = true,
                saluteEligible = true,
                phaseOffset = 0.72f,
                greetingLine = "Pvt. Sami: Inventory pallets staged for loading, Sir."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "supply_worker_3",
                displayName = "Spc. Adnan (Logistics Clerk)",
                role = NpcRole.BASE_PATROL,
                appearance = SoldierAppearance.LEADER_OFFICER,
                x = 46.5f, y = 0.06f, z = 63.0f, yawDeg = -90f,
                homeX = 46.5f, homeZ = 63.0f, homeYawDeg = -90f,
                waypoints = listOf(46.5f to 63.0f, 46.5f to 74.0f, 46.5f to 56.0f),
                saluteEligible = true,
                phaseOffset = 1.15f,
                greetingLine = "Spc. Adnan: Supply convoy manifests verified, Sir."
            )
        )
        soldiers.add(
            NpcSoldier(
                id = "supply_worker_4",
                displayName = "Pfc. Walid (Cold Storage)",
                role = NpcRole.SUPPLY_STORAGE_WORKER,
                appearance = SoldierAppearance.REGULAR_OLIVE,
                x = 22.0f, y = 0.06f, z = 72.0f, yawDeg = 90f,
                homeX = 22.0f, homeZ = 72.0f, homeYawDeg = 90f,
                waypoints = listOf(22.0f to 66.0f, 22.0f to 80.0f),
                carriesToolbox = true,
                saluteEligible = true,
                phaseOffset = 1.60f,
                greetingLine = "Pfc. Walid: Rations and medical supply crates checked, Sir."
            )
        )

        // 2. Troop Transport Waiting Shelter Squad (4 — staged right at (-34, 37.5))
        val troopWaitPositions = listOf(
            -36.8f to 36.2f,
            -34.9f to 36.2f,
            -33.1f to 36.2f,
            -31.2f to 36.2f
        )
        for ((idx, pos) in troopWaitPositions.withIndex()) {
            soldiers.add(
                NpcSoldier(
                    id = "troop_wait_${idx + 1}",
                    displayName = "Pvt. Transport Squad ${idx + 1}",
                    role = NpcRole.TROOP_WAITING_SOLDIER,
                    appearance = if (idx % 2 == 0) SoldierAppearance.REGULAR_OLIVE else SoldierAppearance.DESERT_PATROL,
                    x = pos.first, y = 0.06f, z = pos.second, yawDeg = 0f,
                    homeX = pos.first, homeZ = pos.second, homeYawDeg = 0f,
                    carriesWeaponProp = true,
                    saluteEligible = true,
                    phaseOffset = 0.3f + idx * 0.45f,
                    greetingLine = "Transport Squad: Ready for vehicle boarding orders, Sir."
                )
            )
        }

        // 3. Dedicated Night Security Patrols (6 — remain active at night with handheld flashlight beams!)
        val nightPatrolDefs = listOf(
            Triple("night_sec_patrol_1", "Sgt. Tarek (Night Security)", listOf(-44f to 48f, -44f to 8f, -44f to -36f, -44f to 8f)),
            Triple("night_sec_patrol_2", "Cpl. Rami (Night Security)", listOf(44f to 48f, 44f to 8f, 44f to -36f, 44f to 8f)),
            Triple("night_sec_patrol_3", "Spc. Hamza (Gate Perimeter)", listOf(-28f to 112f, 28f to 112f)),
            Triple("night_sec_patrol_4", "Pfc. Youssef (Supply Security)", listOf(16f to 52f, 52f to 52f, 52f to 88f, 16f to 88f)),
            Triple("night_sec_patrol_5", "Cpl. Nabil (HQ Night Watch)", listOf(-26f to -28f, 26f to -28f, 26f to -2f, -26f to -2f)),
            Triple("night_sec_patrol_6", "Spc. Majid (Barracks Watch)", listOf(-86f to 3.0f, -60f to 3.0f, -60f to -6.2f, -86f to -6.2f))
        )
        for ((idx, def) in nightPatrolDefs.withIndex()) {
            val (id, name, wps) = def
            val start = wps.first()
            soldiers.add(
                NpcSoldier(
                    id = id,
                    displayName = name,
                    role = NpcRole.NIGHT_SECURITY_PATROL,
                    appearance = SoldierAppearance.GUARD_HEAVY,
                    x = start.first, y = 0.05f, z = start.second, yawDeg = 0f,
                    homeX = start.first, homeZ = start.second, homeYawDeg = 0f,
                    waypoints = wps,
                    carriesWeaponProp = true,
                    saluteEligible = true,
                    phaseOffset = 0.4f + idx * 0.62f,
                    greetingLine = "$name: Sector perimeter illuminated and secure, Sir.",
                    carriesFlashlightAtNight = true
                )
            )
        }

        // 4. Distributed Living Base Soldiers across Roads, HQ, Barracks, Training, Motor Pool & Support (10)
        val extraBaseSoldiers = listOf(
            Triple("base_runner_1", "Pvt. Karim (Central Blvd)", listOf(0f to 46f, 0f to 10f, 0f to -36f, 0f to 10f)),
            Triple("base_runner_2", "Pfc. Omar (South Ave)", listOf(-38f to 48f, 38f to 48f)),
            Triple("base_runner_3", "Spc. Zaid (North Ave)", listOf(-56f to -44f, 56f to -44f)),
            Triple("base_runner_4", "Cpl. Hasan (HQ Forecourt)", listOf(-20f to 2.5f, 20f to 2.5f)),
            Triple("base_runner_5", "Pvt. Salim (Barracks West)", listOf(-105f to 3.0f, -86f to 3.0f, -86f to 13.0f)),
            Triple("base_runner_6", "Pfc. Bassam (Training Road)", listOf(-86f to 52f, -86f to 74f, -60f to 74f)),
            Triple("base_runner_7", "Spc. Faisal (Motor Pool Yard)", listOf(62f to -28f, 62f to 18f, 76f to 18f)),
            Triple("base_runner_8", "Pvt. Khalil (Clinic Plaza)", listOf(54f to 56f, 74f to 56f)),
            Triple("base_runner_9", "Cpl. Imad (Canteen Plaza)", listOf(92f to 56f, 112f to 56f)),
            Triple("base_runner_10", "Pfc. Samir (Airfield Gate)", listOf(128f to -14f, 128f to 18f))
        )
        for ((idx, def) in extraBaseSoldiers.withIndex()) {
            val (id, name, wps) = def
            val start = wps.first()
            soldiers.add(
                NpcSoldier(
                    id = id,
                    displayName = name,
                    role = NpcRole.BASE_RUNNER,
                    appearance = if (idx % 2 == 0) SoldierAppearance.REGULAR_OLIVE else SoldierAppearance.DESERT_PATROL,
                    x = start.first, y = 0.05f, z = start.second, yawDeg = 0f,
                    homeX = start.first, homeZ = start.second, homeYawDeg = 0f,
                    waypoints = wps,
                    carriesWeaponProp = (idx % 3 == 0),
                    saluteEligible = true,
                    phaseOffset = 0.2f + idx * 0.37f,
                    greetingLine = "$name: Reporting all clear along sector route, Sir."
                )
            )
        }

        // === UPDATE 11: NEW PART 3 FACILITY STAFF (WEAPONS FACTORY, MISSILE PRODUCTION, MISSILE STORAGE, AIRFIELD TOWER) ===
        val update11Staff = listOf(
            // Weapons Factory (cx=-22, cz=-82) — Workers & Supervisor
            NpcSoldier("weapons_fac_sup", "Capt. Tariq (Factory Supervisor)", NpcRole.FACTORY_SUPERVISOR, SoldierAppearance.LEADER_OFFICER,
                -22.0f, 0.56f, -77.5f, 180f, -22.0f, -77.5f, 180f,
                listOf(-26.0f to -77.5f, -18.0f to -77.5f), saluteEligible = true, phaseOffset = 0.25f,
                greetingLine = "Capt. Tariq: Fictional assembly line operating within safety tolerances, Sir.",
                unitId = BaseUnitId.MAINTENANCE, isUnitLeader = true),
            NpcSoldier("weapons_fac_wrk_1", "Tech. Rami (Assembly Line A)", NpcRole.FACTORY_WORKER, SoldierAppearance.FACTORY_STAFF,
                -28.5f, 0.56f, -82.0f, 90f, -28.5f, -82.0f, 90f,
                listOf(-28.5f to -85.0f, -28.5f to -79.0f), carriesToolbox = true, phaseOffset = 0.7f,
                greetingLine = "Tech. Rami: Automated arms calibrated on Station 01, Sir.",
                unitId = BaseUnitId.MAINTENANCE),
            NpcSoldier("weapons_fac_wrk_2", "Tech. Bilal (Inspection Bay)", NpcRole.FACTORY_WORKER, SoldierAppearance.FACTORY_STAFF,
                -15.5f, 0.56f, -82.5f, -90f, -15.5f, -82.5f, -90f,
                listOf(-15.5f to -86.0f, -15.5f to -79.5f), carriesToolbox = true, phaseOffset = 1.4f,
                greetingLine = "Tech. Bilal: Quality display inspection complete, Sir.",
                unitId = BaseUnitId.MAINTENANCE),

            // Fictional Missile Production Facility (cx=+12, cz=-70) — Workers & Supervisor
            NpcSoldier("missile_prod_sup", "Maj. Fadi (Production Supervisor)", NpcRole.FACTORY_SUPERVISOR, SoldierAppearance.MISSILE_UNIT,
                12.0f, 0.56f, -66.0f, 180f, 12.0f, -66.0f, 180f,
                listOf(8.0f to -66.0f, 16.0f to -66.0f), saluteEligible = true, phaseOffset = 0.5f,
                greetingLine = "Maj. Fadi: Display shell conveyor & dispatch bay on schedule, Sir.",
                unitId = BaseUnitId.MISSILE_UNIT, isUnitLeader = true),
            NpcSoldier("missile_prod_wrk_1", "Spc. Mazen (Conveyor Station)", NpcRole.FACTORY_WORKER, SoldierAppearance.FACTORY_STAFF,
                6.5f, 0.56f, -71.0f, 90f, 6.5f, -71.0f, 90f,
                listOf(6.5f to -74.0f, 6.5f to -68.0f), carriesToolbox = true, phaseOffset = 1.1f,
                greetingLine = "Spc. Mazen: Abstract casing checks complete on Conveyor 02, Sir.",
                unitId = BaseUnitId.MISSILE_UNIT),
            NpcSoldier("missile_prod_wrk_2", "Spc. Hatem (Dispatch Dock)", NpcRole.FACTORY_WORKER, SoldierAppearance.FACTORY_STAFF,
                17.5f, 0.56f, -71.5f, -90f, 17.5f, -71.5f, -90f,
                listOf(17.5f to -74.5f, 17.5f to -68.0f), carriesToolbox = true, phaseOffset = 1.8f,
                greetingLine = "Spc. Hatem: Sealed display units staged for storage transfer, Sir.",
                unitId = BaseUnitId.LOGISTICS),

            // Missile Storage Facility (cx=+12, cz=-99) — Logistics & Storage Staff
            NpcSoldier("missile_stor_sup", "Lt. Munir (Storage Supervisor)", NpcRole.FACTORY_SUPERVISOR, SoldierAppearance.LOGISTICS_CREW,
                12.0f, 0.56f, -95.0f, 180f, 12.0f, -95.0f, 180f,
                listOf(7.0f to -95.0f, 17.0f to -95.0f), saluteEligible = true, phaseOffset = 0.9f,
                greetingLine = "Lt. Munir: Storage Sections A through D logged and secured, Sir.",
                unitId = BaseUnitId.LOGISTICS, isUnitLeader = true),
            NpcSoldier("missile_stor_wrk_1", "Cpl. Naser (Storage Bay A-B)", NpcRole.SUPPLY_STORAGE_WORKER, SoldierAppearance.LOGISTICS_CREW,
                5.5f, 0.56f, -100.5f, 90f, 5.5f, -100.5f, 90f,
                listOf(5.5f to -103.0f, 5.5f to -97.5f), carriesToolbox = true, phaseOffset = 1.6f,
                greetingLine = "Cpl. Naser: Receiving transfer crates from Production, Sir.",
                unitId = BaseUnitId.LOGISTICS),

            // Expanded Airfield Control Tower (cx=156, cz=-14) & Aircraft Crew
            NpcSoldier("airfield_tower_ctrl_1", "Capt. Ziyad (Tower Chief)", NpcRole.AIRFIELD_TOWER_CONTROLLER, SoldierAppearance.AIRFIELD_CREW,
                156.0f, 0.56f, -14.8f, 90f, 156.0f, -14.8f, 90f,
                emptyList(), saluteEligible = true, phaseOffset = 0.3f,
                greetingLine = "Capt. Ziyad: Runway 09/27 clear, airfield telemetry green, Sir.",
                unitId = BaseUnitId.AIRFIELD, isUnitLeader = true),
            NpcSoldier("airfield_tower_ctrl_2", "Sgt. Laith (Air Traffic)", NpcRole.AIRFIELD_TOWER_CONTROLLER, SoldierAppearance.AIRFIELD_CREW,
                156.0f, 0.56f, -12.6f, 90f, 156.0f, -12.6f, 90f,
                emptyList(), saluteEligible = true, phaseOffset = 1.2f,
                greetingLine = "Sgt. Laith: Monitoring taxiway traffic and wind vector, Sir.",
                unitId = BaseUnitId.AIRFIELD),
            NpcSoldier("airfield_jet_crew_1", "Cpl. Jawad (Jet Apron Crew)", NpcRole.AIRFIELD_MECHANIC, SoldierAppearance.AIRFIELD_CREW,
                234.0f, 0.06f, 34.0f, -90f, 234.0f, 34.0f, -90f,
                listOf(234.0f to 28.0f, 234.0f to 42.0f), carriesToolbox = true, phaseOffset = 2.0f,
                greetingLine = "Cpl. Jawad: Pre-flight visual walkaround complete, Sir.",
                unitId = BaseUnitId.AIRFIELD)
        )
        soldiers.addAll(update11Staff)

        // ============================================================
        // UPDATE 14 PART 2 §2: PERMANENT FIXED SECURITY ENTRANCE GUARDS
        // Exactly 2 stationary guards placed symmetrically on opposite sides of every
        // designated major entrance (never wandering away or blocking doorways).
        // Main Gate (gate_guard_1/2) + 6 Major Entrances = 7 Entrances x 2 Guards = 14 Fixed Guards.
        // ============================================================
        val update14FixedEntranceGuards = listOf(
            // Command HQ Entrance (X=0, Z=-18.5 -> guards flank left/right at ±4.8, Z=-14.8 facing South 0°)
            NpcSoldier("guard_hq_left", "Cpl. Mansour (HQ Guard W)", NpcRole.GATE_GUARD, SoldierAppearance.GUARD_HEAVY,
                -4.8f, 0.05f, -14.8f, 0f, -4.8f, -14.8f, 0f, carriesWeaponProp = true, saluteEligible = true,
                phaseOffset = 0.25f, greetingLine = "HQ Security West: Command Headquarters secure, Sir.",
                unitId = BaseUnitId.BASE_SECURITY, isFixedEntranceGuard = true),
            NpcSoldier("guard_hq_right", "Pfc. Jamil (HQ Guard E)", NpcRole.GATE_GUARD, SoldierAppearance.GUARD_HEAVY,
                4.8f, 0.05f, -14.8f, 0f, 4.8f, -14.8f, 0f, carriesWeaponProp = true, saluteEligible = true,
                phaseOffset = 1.15f, greetingLine = "HQ Security East: All clear at Command HQ, Sir.",
                unitId = BaseUnitId.BASE_SECURITY, isFixedEntranceGuard = true),

            // Military Hospital Entrance (X=64, Z=61 -> guards flank left/right at 61.2 & 66.8, Z=58.2 facing North 180°)
            NpcSoldier("guard_hosp_left", "Pvt. Hani (Medical Guard W)", NpcRole.GATE_GUARD, SoldierAppearance.GUARD_HEAVY,
                61.2f, 0.05f, 58.2f, 180f, 61.2f, 58.2f, 180f, carriesWeaponProp = true, saluteEligible = true,
                phaseOffset = 0.55f, greetingLine = "Medical Security: Hospital entrance clear and orderly, Sir.",
                unitId = BaseUnitId.BASE_SECURITY, isFixedEntranceGuard = true),
            NpcSoldier("guard_hosp_right", "Spc. Riad (Medical Guard E)", NpcRole.GATE_GUARD, SoldierAppearance.GUARD_HEAVY,
                66.8f, 0.05f, 58.2f, 180f, 66.8f, 58.2f, 180f, carriesWeaponProp = true, saluteEligible = true,
                phaseOffset = 1.45f, greetingLine = "Medical Security: Medical wing perimeter secure, Sir.",
                unitId = BaseUnitId.BASE_SECURITY, isFixedEntranceGuard = true),

            // Barracks Courtyard Entrance (X=-56, Z=3 -> guards flank north/south at -53.5, Z=-1.5 & +7.5 facing East 90°)
            NpcSoldier("guard_barracks_north", "Cpl. Wael (Barracks Guard N)", NpcRole.GATE_GUARD, SoldierAppearance.GUARD_HEAVY,
                -53.5f, 0.05f, -1.5f, 90f, -53.5f, -1.5f, 90f, carriesWeaponProp = true, saluteEligible = true,
                phaseOffset = 0.72f, greetingLine = "Barracks Security: Residential quarters secure, Sir.",
                unitId = BaseUnitId.BASE_SECURITY, isFixedEntranceGuard = true),
            NpcSoldier("guard_barracks_south", "Pfc. Murad (Barracks Guard S)", NpcRole.GATE_GUARD, SoldierAppearance.GUARD_HEAVY,
                -53.5f, 0.05f, 7.5f, 90f, -53.5f, 7.5f, 90f, carriesWeaponProp = true, saluteEligible = true,
                phaseOffset = 1.68f, greetingLine = "Barracks Security: All clear at barracks gate, Sir.",
                unitId = BaseUnitId.BASE_SECURITY, isFixedEntranceGuard = true),

            // Dedicated Logistics Complex Gate — Update 15: Flanking Warehouse A apron cleanly clear of WHITE loading bays (163 & 173, Z:69.3..78.3)
            NpcSoldier("guard_logistics_left", "Spc. Adel (Logistics Guard W)", NpcRole.GATE_GUARD, SoldierAppearance.GUARD_HEAVY,
                155.5f, 0.0f, 76.2f, 180f, 155.5f, 76.2f, 180f, carriesWeaponProp = true, saluteEligible = true,
                phaseOffset = 0.42f, greetingLine = "Logistics Security: Supply and stores yards secure, Sir.",
                unitId = BaseUnitId.BASE_SECURITY, isFixedEntranceGuard = true),
            NpcSoldier("guard_logistics_right", "Pvt. Fouad (Logistics Guard E)", NpcRole.GATE_GUARD, SoldierAppearance.GUARD_HEAVY,
                180.5f, 0.0f, 76.2f, 180f, 180.5f, 76.2f, 180f, carriesWeaponProp = true, saluteEligible = true,
                phaseOffset = 1.32f, greetingLine = "Logistics Security: Manifest checkpoint clear, Sir.",
                unitId = BaseUnitId.BASE_SECURITY, isFixedEntranceGuard = true),

            // Base Mosque Entrance (X=-159, Z=18 -> guards flank north/south outside portico at -155.8, Z=14.8 & 21.2 facing East 90°)
            NpcSoldier("guard_mosque_north", "Pfc. Ammar (Mosque Guard N)", NpcRole.GATE_GUARD, SoldierAppearance.GUARD_HEAVY,
                -155.8f, 0.0f, 14.8f, 90f, -155.8f, 14.8f, 90f, carriesWeaponProp = true, saluteEligible = true,
                phaseOffset = 0.88f, greetingLine = "Mosque Security: Courtyard peaceful and secure, Sir.",
                unitId = BaseUnitId.BASE_SECURITY, isFixedEntranceGuard = true),
            NpcSoldier("guard_mosque_south", "Pvt. Bilal (Mosque Guard S)", NpcRole.GATE_GUARD, SoldierAppearance.GUARD_HEAVY,
                -155.8f, 0.0f, 21.2f, 90f, -155.8f, 21.2f, 90f, carriesWeaponProp = true, saluteEligible = true,
                phaseOffset = 1.75f, greetingLine = "Mosque Security: West annex entrance secure, Sir.",
                unitId = BaseUnitId.BASE_SECURITY, isFixedEntranceGuard = true),

            // West Annex Controlled Perimeter Gate (X=-204, Z=48 -> guards flank north/south at -201.2, Z=43.0 & 53.0 facing West -90°)
            NpcSoldier("guard_west_gate_north", "Cpl. Zaki (West Gate Guard N)", NpcRole.GATE_GUARD, SoldierAppearance.GUARD_HEAVY,
                -201.2f, 0.0f, 43.0f, -90f, -201.2f, 43.0f, -90f, carriesWeaponProp = true, saluteEligible = true,
                phaseOffset = 0.61f, greetingLine = "West Annex Gate: Perimeter secure, Sir.",
                unitId = BaseUnitId.BASE_SECURITY, isFixedEntranceGuard = true),
            NpcSoldier("guard_west_gate_south", "Pvt. Nader (West Gate Guard S)", NpcRole.GATE_GUARD, SoldierAppearance.GUARD_HEAVY,
                -201.2f, 0.0f, 53.0f, -90f, -201.2f, 53.0f, -90f, carriesWeaponProp = true, saluteEligible = true,
                phaseOffset = 1.54f, greetingLine = "West Annex Gate: Perimeter checkpoint clear, Sir.",
                unitId = BaseUnitId.BASE_SECURITY, isFixedEntranceGuard = true)
        )
        soldiers.addAll(update14FixedEntranceGuards)

        // Update 15 Grounding Pass: Snap every outdoor ground-level spawn from legacy 0.05f float onto exact real ground (0.0f)
        for (s in soldiers) {
            if (s.y in 0.01f..0.12f) {
                s.y = BaseNavigationGraph.sampleWorldGroundY(s.x, s.z)
            }
        }

        // Update 11: Apply distinct recognizable uniform identities to EVERY unit across the base
        // while preserving Chef/Medical clinical uniforms and officer leadership crests!
        for (s in soldiers) {
            val isClinicalOrKitchen = s.appearance == SoldierAppearance.CHEF_WHITE ||
                s.appearance == SoldierAppearance.MEDICAL_DOCTOR ||
                s.appearance == SoldierAppearance.MEDICAL_NURSE ||
                s.appearance == SoldierAppearance.MEDICAL_PATIENT
            if (isClinicalOrKitchen) continue

            s.appearance = when (s.unitId) {
                BaseUnitId.BASE_SECURITY -> if (s.isUnitLeader) SoldierAppearance.LEADER_OFFICER else SoldierAppearance.GUARD_HEAVY
                BaseUnitId.AIR_DEFENSE -> if (s.isUnitLeader) SoldierAppearance.LEADER_OFFICER else SoldierAppearance.AIR_DEFENSE_UNIT
                BaseUnitId.MISSILE_UNIT -> if (s.isUnitLeader) SoldierAppearance.LEADER_OFFICER else SoldierAppearance.MISSILE_UNIT
                BaseUnitId.LOGISTICS -> if (s.isUnitLeader) SoldierAppearance.ADMIN_OFFICER else SoldierAppearance.LOGISTICS_CREW
                BaseUnitId.MAINTENANCE -> if (s.role == NpcRole.FACTORY_WORKER) SoldierAppearance.FACTORY_STAFF else if (s.isUnitLeader) SoldierAppearance.LEADER_OFFICER else SoldierAppearance.MAINTENANCE_TECH
                BaseUnitId.MEDICAL -> SoldierAppearance.MEDICAL_NURSE
                BaseUnitId.TRAINING -> if (s.isUnitLeader) SoldierAppearance.LEADER_OFFICER else SoldierAppearance.REGULAR_OLIVE
                BaseUnitId.AIRFIELD -> SoldierAppearance.AIRFIELD_CREW
                BaseUnitId.ADMIN_HQ -> SoldierAppearance.ADMIN_OFFICER
            }
        }
    }

    val nightlyRoutine = NightlyBaseRoutineCoordinator()
    val lunchRoutine = DailyLunchRoutineCoordinator()
    val morningFormation = MorningFormationCoordinator()
    val troopTransport = TroopTransportCoordinator()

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
        isLunchWindow: Boolean = false,
        isMorningFormationWindow: Boolean = false,
        gateTraffic: GateTrafficAndInspectionSystem? = null,
        isMainMenuMode: Boolean = false,
        focusCamX: Float = playerX,
        focusCamZ: Float = playerZ,
        onSaluteSound: () -> Unit
    ) {
        frameCounter++

        // Phase 09: Update Troop Transport passenger boarding/seating first so boarded troops stay locked to vehicle
        troopTransport.update(
            dt = dt,
            worldTime = worldTime,
            vehicles = vehicles,
            soldiers = soldiers,
            colliders = colliders,
            doors = doors
        )

        // Phase 09: Drive Daily Morning Formation Routine on Central Parade Ground (06:45–08:15 or Commander order)
        morningFormation.update(
            dt = dt,
            worldTime = worldTime,
            isMorningWindow = isMorningFormationWindow,
            isNightTime = isNightTime,
            playerX = playerX,
            playerZ = playerZ,
            soldiers = soldiers,
            colliders = colliders,
            doors = doors,
            vehicles = vehicles
        )

        // Phase 06: Drive the automatic 4-stage Daily Noon Lunch Routine (11:45–13:30)
        lunchRoutine.update(
            dt = dt,
            worldTime = worldTime,
            isLunchWindow = isLunchWindow,
            isNightTime = isNightTime,
            soldiers = soldiers,
            doors = doors,
            colliders = colliders,
            vehicles = vehicles
        )

        // Phase 05 + 06: Drive the automatic 4-stage Nightly Military Base Routine (wall-safe!)
        nightlyRoutine.update(
            dt = dt,
            worldTime = worldTime,
            isNightTime = isNightTime,
            soldiers = soldiers,
            doors = doors,
            colliders = colliders,
            vehicles = vehicles
        )

        // Phase 09: Guide the dedicated Gate Inspector NPC smoothly to the stopped incoming vehicle cab (zero clipping!)
        if (gateTraffic != null) {
            val inspector = soldiers.firstOrNull { it.id == "gate_inspector_1" }
            if (inspector != null) {
                val dx = gateTraffic.inspectorTargetX - inspector.x
                val dz = gateTraffic.inspectorTargetZ - inspector.z
                val d = hypot(dx, dz)
                if (d > 0.25f) {
                    val step = (1.85f * dt).coerceAtMost(d)
                    inspector.x += (dx / d) * step
                    inspector.z += (dz / d) * step
                    inspector.walkPhase += dt * 6.5f
                    inspector.isCurrentlyMoving = true
                } else {
                    inspector.isCurrentlyMoving = false
                    inspector.yawDeg = gateTraffic.inspectorTargetYawDeg
                }
            }
        }

        val nightActive = nightlyRoutine.phase != NightRoutinePhase.DAYTIME
        val lunchActive = lunchRoutine.phase != LunchRoutinePhase.INACTIVE
        val formationActive = morningFormation.phase != FormationPhase.INACTIVE
        val refX = if (isMainMenuMode) focusCamX else playerX
        val refZ = if (isMainMenuMode) focusCamZ else playerZ

        for (i in soldiers.indices) {
            val npc = soldiers[i]
            // Soldiers currently boarding/seated in a Troop Transport vehicle are driven directly by troopTransport
            if (npc.transportState != PassengerTransportState.NONE) {
                continue
            }
            // Soldiers in active morning formation, night, or lunch routine are driven directly by their coordinator
            if (formationActive && npc.formationState != NpcFormationState.NORMAL_DUTY) {
                continue
            }
            if (nightActive && nightlyRoutine.isRoutineParticipant(npc) && npc.nightState != NpcNightState.DAYTIME_NORMAL) {
                continue
            }
            if (lunchActive && lunchRoutine.isLunchParticipant(npc) && npc.lunchState != NpcLunchState.NORMAL_DUTY) {
                continue
            }
            // Update 14 + Update 15: Active DailySoldierLifeCoordinator routines (Training, Pool, Rest Hall, Mosque Prayer) own their NPCs cleanly
            if (npc.state == NpcState.PRAYING || npc.isDrivenByDailyLife) {
                continue
            }

            // Performance optimization during live Main Menu: skip distant indoor-only specialists unseen from exterior camera
            if (isMainMenuMode && isIndoorOnlyRole(npc.role)) {
                if ((frameCounter + i) % 8 != 0) continue
            }

            val distSq = (npc.x - refX) * (npc.x - refX) + (npc.z - refZ) * (npc.z - refZ)
            // Distance-based AI tick throttling for smooth mobile CPU performance
            val stepDt = if (isMainMenuMode) {
                when {
                    distSq < 95f * 95f -> dt
                    distSq < 155f * 155f -> {
                        if ((frameCounter + i) % 2 != 0) continue
                        dt * 2f
                    }
                    else -> {
                        if ((frameCounter + i) % 6 != 0) continue
                        dt * 6f
                    }
                }
            } else {
                when {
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
            }
            npc.update(
                dt = stepDt,
                worldTime = worldTime,
                playerX = playerX,
                playerY = playerY,
                playerZ = playerZ,
                colliders = colliders,
                vehicles = vehicles,
                doors = doors,
                allowSalute = !isMainMenuMode,
                isNightTime = isNightTime
            ) { salutingNpc ->
                lastSaluteEventText = salutingNpc.greetingLine
                lastSaluteTimestamp = worldTime
                onSaluteSound()
            }
        }
    }

    /** Returns all 14 permanent fixed entrance security guards (2 per designated major entrance). */
    fun fixedEntranceGuards(): List<NpcSoldier> = soldiers.filter { it.isFixedEntranceGuard }

    /** Returns all designated night-shift security patrol soldiers. */
    fun nightPatrolSoldiers(): List<NpcSoldier> = soldiers.filter { it.role == NpcRole.NIGHT_SECURITY_PATROL }

    private fun isIndoorOnlyRole(role: NpcRole): Boolean = when (role) {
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
        NpcRole.HOSPITAL_PATIENT_WAITING -> true
        else -> false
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
