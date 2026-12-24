package com.example.world

import com.example.engine.AABB
import com.example.engine.HumanoidPose
import com.example.engine.SoldierAppearance
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot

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
    RADAR_OPERATOR,
    RADAR_SUPERVISOR,
    MISSILE_OPERATOR,
    MISSILE_COMMANDER,
    MECHANIC_WORKING,
    MECHANIC_CARRIER,
    OFFICER_SCHEDULE,
    CONVERSING_PAIR,
    MISSILE_DISPLAY_ANALYST,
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
    AIRFIELD_MARSHALLER,
    AIRFIELD_MECHANIC,
    AIRFIELD_CREW_WAITING,
    GATE_INSPECTOR,
    GATE_SUPERVISOR,
    SUPPLY_STORAGE_WORKER,
    TROOP_WAITING_SOLDIER,
    NIGHT_SECURITY_PATROL,
    BASE_RUNNER,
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
    OPERATING_CONSOLE,
    MAINTENANCE_WORK,
    CONVERSING,
    CARRYING_PROP,
    VIEWING_DISPLAY,
    COOKING_STOVE,
    FOOD_PREP,
    SERVING_COUNTER,
    CLEANING_KITCHEN,
    MEDICAL_EXAMINING,
    MEDICAL_ROUNDS,
    MEDICAL_RECEPTION,
    PATIENT_BED_REST,
    PATIENT_WAITING,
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
    val isFixedEntranceGuard: Boolean = false,
    val assignedBarracksId: String = UnitBarracksRegistry.assignmentFor(unitId).barracksId,
    val assignedActivityZone: String = UnitBarracksRegistry.assignmentFor(unitId).activityZoneId,
    val commanderId: String = "${unitId.name.lowercase()}_cmd"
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
    var hasActiveWeapon: Boolean = false // Update 16: Firearms ONLY for Marksmanship Team during shooting-training activity!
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

    // Phase 09 / Update 16 Morning Formation, Centralized Schedule & Troop Transport state
    var formationState: NpcFormationState = NpcFormationState.NORMAL_DUTY
    var scheduleState: SequentialFormationState = SequentialFormationState.INACTIVE
    var transportState: PassengerTransportState = PassengerTransportState.NONE
    var assignedTransportVehicleId: String? = null
    var assignedTransportSeatSlot: Int = -1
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
            NpcRole.NIGHT_SECURITY_PATROL -> BaseUnitId.NIGHT_SECURITY

            NpcRole.MISSILE_OPERATOR,
            NpcRole.MISSILE_COMMANDER,
            NpcRole.MISSILE_DISPLAY_ANALYST -> BaseUnitId.BALLISTIC

            NpcRole.KITCHEN_HEAD_CHEF,
            NpcRole.KITCHEN_ASSISTANT_CHEF,
            NpcRole.KITCHEN_PREP_STAFF,
            NpcRole.KITCHEN_SERVING_STAFF,
            NpcRole.KITCHEN_CLEANING_STAFF -> BaseUnitId.KITCHEN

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
            NpcRole.TRAIN_GROUP_A_LEADER -> BaseUnitId.INFANTRY

            NpcRole.TRAIN_GROUP_B,
            NpcRole.TRAIN_GROUP_B_LEADER -> BaseUnitId.COMMANDOS

            NpcRole.TRAIN_GROUP_C_RANGE,
            NpcRole.TRAIN_GROUP_C_LEADER -> BaseUnitId.MARKSMANSHIP

            NpcRole.BASE_RUNNER -> BaseUnitId.ENDURANCE

            else -> when {
                id.startsWith("infantry") -> BaseUnitId.INFANTRY
                id.startsWith("commandos") -> BaseUnitId.COMMANDOS
                id.startsWith("frogmen") -> BaseUnitId.FROGMEN
                id.startsWith("marksmanship") -> BaseUnitId.MARKSMANSHIP
                id.startsWith("endurance") -> BaseUnitId.ENDURANCE
                id.startsWith("maintenance") -> BaseUnitId.MAINTENANCE
                id.startsWith("medical") -> BaseUnitId.MEDICAL
                id.startsWith("kitchen") -> BaseUnitId.KITCHEN
                id.startsWith("night_security") || id.contains("guard") || id.contains("sec") -> BaseUnitId.NIGHT_SECURITY
                id.startsWith("ballistic") || id.contains("missile") -> BaseUnitId.BALLISTIC
                else -> BaseUnitId.INFANTRY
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
            NpcRole.AIRFIELD_MARSHALLER,
            NpcRole.FACTORY_SUPERVISOR -> true
            else -> id.endsWith("_cmd") || id.contains("leader") || id.contains("commander") || id.contains("supervisor")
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
                    saluteCooldown = 18.0f
                    state = previousState
                }
            }

            NpcState.IDLE -> {
                isCurrentlyMoving = false
                if (isFixedEntranceGuard) {
                    x = homeX
                    z = homeZ
                    yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-6f * dt))
                    HumanoidPose.setGuardObserve(targetPose, worldTime, phaseOffset, hasActiveWeapon)
                } else {
                    yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-4f * dt))
                    HumanoidPose.setIdle(targetPose, worldTime, phaseOffset, hasActiveWeapon)
                }
            }

            NpcState.SITTING -> {
                isCurrentlyMoving = false
                yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-4f * dt))
                HumanoidPose.setSit(targetPose, worldTime, phaseOffset, false)
            }

            NpcState.RESTING -> {
                isCurrentlyMoving = false
                HumanoidPose.setIdle(targetPose, worldTime, phaseOffset, false)
                if (stateTimer > 4.5f) {
                    stateTimer = 0f
                    state = defaultStateFor(role)
                }
            }

            NpcState.PATROLLING, NpcState.WALKING -> {
                if (unitId == BaseUnitId.NIGHT_SECURITY && !isNightTime) {
                    val distHome = hypot(homeX - x, homeZ - z)
                    if (distHome > 0.7f) {
                        stepTowards(homeX, homeZ, speed = 1.65f, dt = dt, colliders = colliders, vehicles = vehicles, doors = doors)
                        HumanoidPose.setLocomotion(targetPose, walkPhase, 0.50f, isSprinting = false, isCrouching = false, holdingWeapon = false)
                    } else {
                        isCurrentlyMoving = false
                        yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-5f * dt))
                        HumanoidPose.setRestBench(targetPose, worldTime, phaseOffset)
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
                    HumanoidPose.setLocomotion(targetPose, walkPhase, 0.55f, isSprinting = false, isCrouching = false, holdingWeapon = hasActiveWeapon)
                } else {
                    HumanoidPose.setIdle(targetPose, worldTime, phaseOffset, hasActiveWeapon)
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
                HumanoidPose.setConversing(targetPose, worldTime, phaseOffset)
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
                isCurrentlyMoving = false
                yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-5f * dt))
                val cycle = worldTime % 24f
                when {
                    cycle < 14f -> HumanoidPose.setPushup(targetPose, worldTime * 3.1f + phaseOffset)
                    cycle < 19f -> HumanoidPose.setStretch(targetPose, worldTime * 2.1f + phaseOffset)
                    else -> HumanoidPose.setIdle(targetPose, worldTime, phaseOffset, holdingWeapon = false)
                }
            }

            NpcState.TRAINING_FORMATION -> {
                isCurrentlyMoving = false
                yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-6f * dt))
                HumanoidPose.setFormationDrill(targetPose, worldTime * 6.0f, marching = false)
            }

            NpcState.TRAINING_RANGE -> {
                isCurrentlyMoving = false
                yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-6f * dt))
                HumanoidPose.setRangeStance(targetPose, worldTime * 0.75f + phaseOffset)
            }

            NpcState.RETURNING -> {
                val reached = stepTowards(homeX, homeZ, speed = 1.6f, dt = dt, colliders = colliders, vehicles = vehicles, doors = doors)
                if (reached) {
                    state = defaultStateFor(role)
                }
                HumanoidPose.setLocomotion(targetPose, walkPhase, 0.52f, isSprinting = false, isCrouching = false, holdingWeapon = false)
            }

            NpcState.COOKING_STOVE -> {
                isCurrentlyMoving = false
                yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-5f * dt))
                HumanoidPose.setCookingStir(targetPose, worldTime, phaseOffset)
            }

            NpcState.FOOD_PREP -> {
                isCurrentlyMoving = false
                yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-5f * dt))
                HumanoidPose.setCookingPrep(targetPose, worldTime, phaseOffset)
            }

            NpcState.SERVING_COUNTER -> {
                isCurrentlyMoving = false
                yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-6f * dt))
                HumanoidPose.setServingMeal(targetPose, worldTime, phaseOffset)
            }

            NpcState.CLEANING_KITCHEN -> {
                isCurrentlyMoving = false
                yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-5f * dt))
                HumanoidPose.setCleaningCounter(targetPose, worldTime, phaseOffset)
            }

            NpcState.MEDICAL_EXAMINING -> {
                isCurrentlyMoving = false
                yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-5f * dt))
                val cycle = (worldTime + phaseOffset * 4.5f) % 14f
                if (cycle < 7.0f) {
                    HumanoidPose.setMedicalExamine(targetPose, worldTime, phaseOffset)
                } else {
                    HumanoidPose.setMedicalChartReview(targetPose, worldTime, phaseOffset)
                }
            }

            NpcState.MEDICAL_ROUNDS -> {
                isCurrentlyMoving = false
                yawDeg = lerpAngle(yawDeg, homeYawDeg, 1f - exp(-5f * dt))
                HumanoidPose.setMedicalChartReview(targetPose, worldTime, phaseOffset)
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
 * Update 16: Exact 160-Character Military Base Population Manager.
 * - 5 Primary Military Teams (20 soldiers + 1 commander each = 105)
 * - 5 Support Units (10 personnel + 1 commander each = 55)
 * - Total = EXACTLY 160 organized characters (Player Commander separate, zero duplicates).
 */
class NpcSoldierManager {

    companion object {
        const val EXPECTED_PRIMARY_TEAM_SOLDIERS = 100
        const val EXPECTED_SUPPORT_PERSONNEL = 50
        const val EXPECTED_UNIT_COMMANDERS = 10
        const val EXPECTED_TOTAL_ORGANIZED_NPCS = 160
    }

    val soldiers = ArrayList<NpcSoldier>()
    private var frameCounter = 0

    @Volatile var lastSaluteEventText: String = ""
    @Volatile var lastSaluteTimestamp: Float = -10f

    val nightlyRoutine = NightlyBaseRoutineCoordinator()
    val lunchRoutine = DailyLunchRoutineCoordinator()
    val morningFormation = MorningFormationCoordinator()
    val morningBugler = MorningBuglerCoordinator()
    val troopTransport = TroopTransportCoordinator()
    val dailyLifecycle = DailyMilitaryLifecycleCoordinator()

    fun populateBaseSoldiers() {
        soldiers.clear()

        // 1. INFANTRY SQUAD — Barracks 1 — Exclusive Running Track (20 + 1 = 21)
        addOrganizedPrimaryTeam(
            unit = BaseUnitId.INFANTRY,
            commanderName = "Capt. Tariq Al-Mansour (Infantry Cmdr)",
            soldierPrefix = "Infantry Soldier",
            commanderRole = NpcRole.TRAIN_GROUP_A_LEADER,
            soldierRole = NpcRole.BASE_RUNNER,
            greetingCmd = "Infantry Squad ready for morning formation and running-track drills, Sir.",
            greetingSoldier = "Infantry Squad standing by, Sir."
        )

        // 2. COMBAT DIVERS SQUAD — Barracks 3 — Exclusive Swimming Pool (20 + 1 = 21)
        addOrganizedPrimaryTeam(
            unit = BaseUnitId.FROGMEN,
            commanderName = "Capt. Rami Al-Bahri (Combat Divers Cmdr)",
            soldierPrefix = "Combat Diver",
            commanderRole = NpcRole.TRAIN_GROUP_B_LEADER,
            soldierRole = NpcRole.TRAIN_GROUP_B,
            greetingCmd = "Combat Divers Squad standing by for aquatic swimming and underwater diving drills, Sir.",
            greetingSoldier = "Combat Divers aquatic unit ready, Sir."
        )

        // 3. SHOOTING SQUAD — Barracks 4 — Exclusive Shooting Range (20 + 1 = 21)
        // Training firearms are ONLY enabled by DailySoldierLifeCoordinator while training inside the shooting range.
        addOrganizedPrimaryTeam(
            unit = BaseUnitId.MARKSMANSHIP,
            commanderName = "Capt. Fadi Al-Rami (Shooting Cmdr)",
            soldierPrefix = "Marksman",
            commanderRole = NpcRole.TRAIN_GROUP_C_LEADER,
            soldierRole = NpcRole.TRAIN_GROUP_C_RANGE,
            greetingCmd = "Shooting Squad ready for supervised target-practice drills, Sir.",
            greetingSoldier = "Shooting Squad standing ready, Sir."
        )

        // 4. SPECIAL FORCES SQUAD — Barracks 2 — Exclusive Push-Up Training Field (20 + 1 = 21)
        addOrganizedPrimaryTeam(
            unit = BaseUnitId.COMMANDOS,
            commanderName = "Maj. Khalid Al-Harbi (Special Forces Cmdr)",
            soldierPrefix = "Special Forces",
            commanderRole = NpcRole.TRAIN_GROUP_A_LEADER,
            soldierRole = NpcRole.TRAIN_GROUP_A,
            greetingCmd = "Special Forces Squad ready for push-ups, sit-ups, and fitness drills, Sir.",
            greetingSoldier = "Special Forces Squad reporting for duty, Sir."
        )

        // 5. ENDURANCE SQUAD — Barracks 5 — Exclusive Weightlifting Training Field / Gym (20 + 1 = 21)
        addOrganizedPrimaryTeam(
            unit = BaseUnitId.ENDURANCE,
            commanderName = "Capt. Omar Al-Saeed (Endurance Cmdr)",
            soldierPrefix = "Endurance Soldier",
            commanderRole = NpcRole.TRAIN_GROUP_B_LEADER,
            soldierRole = NpcRole.TRAIN_GROUP_B,
            greetingCmd = "Endurance Squad ready for gym weightlifting and strength training, Sir.",
            greetingSoldier = "Endurance Squad warmed up and ready, Sir."
        )

        // 6. MAINTENANCE UNIT — Barracks 6 — Existing Mechanical Workshop (104, 22) (10 + 1 = 11)
        val maintStations = listOf(
            Triple(104.0f, 18.0f, 0f),
            Triple(98.5f, 20.5f, 90f),
            Triple(98.5f, 24.5f, 90f),
            Triple(102.0f, 21.5f, 0f),
            Triple(106.0f, 21.5f, 0f),
            Triple(109.5f, 20.5f, -90f),
            Triple(109.5f, 24.5f, -90f),
            Triple(101.0f, 26.0f, 180f),
            Triple(104.5f, 26.0f, 180f),
            Triple(108.0f, 26.0f, 180f),
            Triple(104.0f, 14.8f, 0f)
        )
        addOrganizedSupportUnit(
            unit = BaseUnitId.MAINTENANCE,
            commanderName = "Lt. Hassan Al-Najar (Maintenance Cmdr)",
            personnelPrefix = "Maintenance Tech",
            commanderRole = NpcRole.FACTORY_SUPERVISOR,
            personnelRoles = List(10) { i -> if (i % 3 == 0) NpcRole.MECHANIC_CARRIER else NpcRole.MECHANIC_WORKING },
            stations = maintStations,
            carriesToolbox = true,
            greetingCmd = "Maintenance Unit keeping base vehicles and mechanical bays operational, Sir.",
            greetingMember = "Workshop bay diagnostics and repairs underway, Sir."
        )

        // 7. MEDICAL UNIT — Barracks 7 — Existing Military Hospital (64, 67) (10 + 1 = 11)
        val medStations = listOf(
            Triple(64.0f, 64.2f, 180f),
            Triple(60.5f, 65.5f, 90f),
            Triple(67.5f, 65.5f, -90f),
            Triple(61.0f, 68.2f, 0f),
            Triple(64.0f, 68.2f, 0f),
            Triple(67.0f, 68.2f, 0f),
            Triple(62.8f, 70.4f, -90f),
            Triple(67.0f, 70.4f, -90f),
            Triple(71.0f, 70.4f, -90f),
            Triple(62.8f, 62.5f, 0f),
            Triple(65.8f, 62.5f, 0f)
        )
        addOrganizedSupportUnit(
            unit = BaseUnitId.MEDICAL,
            commanderName = "Maj. Dr. Sami Al-Khatib (Medical Cmdr)",
            personnelPrefix = "Medical Specialist",
            commanderRole = NpcRole.HOSPITAL_DOCTOR,
            personnelRoles = listOf(
                NpcRole.HOSPITAL_DOCTOR, NpcRole.HOSPITAL_DOCTOR, NpcRole.HOSPITAL_DOCTOR,
                NpcRole.HOSPITAL_RECEPTIONIST,
                NpcRole.HOSPITAL_NURSE, NpcRole.HOSPITAL_NURSE, NpcRole.HOSPITAL_NURSE,
                NpcRole.HOSPITAL_NURSE, NpcRole.HOSPITAL_NURSE, NpcRole.HOSPITAL_NURSE
            ),
            stations = medStations,
            greetingCmd = "Military Hospital staffed and ready for medical duties, Sir.",
            greetingMember = "Hospital clinic wards and triage stations ready, Sir."
        )

        // 8. KITCHEN UNIT — Barracks 8 — Expanded Restaurant Kitchen (cx=108, cz=70, kitchen work aisle Z: 76.6..78.4) (10 + 1 = 11)
        val kitchenStations = listOf(
            Triple(108.0f, 77.6f, 180f),
            Triple(97.5f, 78.2f, 0f),
            Triple(101.5f, 78.2f, 0f),
            Triple(105.5f, 78.2f, 0f),
            Triple(111.5f, 78.2f, 0f),
            Triple(116.5f, 78.2f, 0f),
            Triple(98.5f, 76.8f, 180f),
            Triple(103.5f, 76.8f, 180f),
            Triple(108.5f, 76.8f, 180f),
            Triple(113.5f, 76.8f, 180f),
            Triple(118.5f, 76.8f, 180f)
        )
        addOrganizedSupportUnit(
            unit = BaseUnitId.KITCHEN,
            commanderName = "WO1. Adel Al-Tabakh (Kitchen Cmdr)",
            personnelPrefix = "Kitchen Staff",
            commanderRole = NpcRole.KITCHEN_HEAD_CHEF,
            personnelRoles = listOf(
                NpcRole.KITCHEN_ASSISTANT_CHEF, NpcRole.KITCHEN_ASSISTANT_CHEF,
                NpcRole.KITCHEN_PREP_STAFF, NpcRole.KITCHEN_PREP_STAFF, NpcRole.KITCHEN_PREP_STAFF,
                NpcRole.KITCHEN_SERVING_STAFF, NpcRole.KITCHEN_SERVING_STAFF, NpcRole.KITCHEN_SERVING_STAFF,
                NpcRole.KITCHEN_CLEANING_STAFF, NpcRole.KITCHEN_CLEANING_STAFF
            ),
            stations = kitchenStations,
            greetingCmd = "Kitchen Unit preparing hot midday rations for all base personnel, Sir.",
            greetingMember = "Dining hall prep and serving lines running on schedule, Sir."
        )

        // 9. NIGHT SECURITY UNIT — Barracks 9 (Daytime Rest / Nighttime Security Deployment) (10 + 1 = 11)
        val secAssign = UnitBarracksRegistry.assignmentFor(BaseUnitId.NIGHT_SECURITY)
        val nightSecStations = List(11) { idx ->
            val col = idx % 2
            val row = idx / 2
            Triple(secAssign.doorInsideX - 1.0f - col * 1.6f, secAssign.doorInsideZ + (row - 2.5f) * 1.4f, 90f)
        }
        addOrganizedSupportUnit(
            unit = BaseUnitId.NIGHT_SECURITY,
            commanderName = "Capt. Nabil Al-Haris (Night Security Cmdr)",
            personnelPrefix = "Night Security",
            commanderRole = NpcRole.GATE_SUPERVISOR,
            personnelRoles = List(10) { NpcRole.NIGHT_SECURITY_PATROL },
            stations = nightSecStations,
            carriesFlashlightAtNight = true,
            greetingCmd = "Night Security Unit resting in Barracks 09 by day, deploying to perimeter posts at night, Sir.",
            greetingMember = "Night Security standing ready for nighttime perimeter watch, Sir."
        )

        // 10. BALLISTIC UNIT — Barracks 10 — Existing Ballistic-Unit Facility (70, -66) (10 + 1 = 11)
        // Strictly fictional administrative, facility inspection, and equipment management roles.
        val ballisticStations = listOf(
            Triple(70.0f, -62.5f, 180f),
            Triple(64.5f, -64.5f, 90f),
            Triple(64.5f, -68.0f, 90f),
            Triple(67.8f, -65.0f, 0f),
            Triple(72.2f, -65.0f, 0f),
            Triple(75.5f, -64.5f, -90f),
            Triple(75.5f, -68.0f, -90f),
            Triple(66.5f, -70.5f, 180f),
            Triple(70.0f, -70.5f, 180f),
            Triple(73.5f, -70.5f, 180f),
            Triple(70.0f, -59.0f, 0f)
        )
        addOrganizedSupportUnit(
            unit = BaseUnitId.BALLISTIC,
            commanderName = "Maj. Ziyad Al-Qasimi (Ballistic Facility Cmdr)",
            personnelPrefix = "Ballistic Facility Staff",
            commanderRole = NpcRole.MISSILE_COMMANDER,
            personnelRoles = listOf(
                NpcRole.MISSILE_DISPLAY_ANALYST, NpcRole.MISSILE_DISPLAY_ANALYST,
                NpcRole.MISSILE_OPERATOR, NpcRole.MISSILE_OPERATOR, NpcRole.MISSILE_OPERATOR,
                NpcRole.MISSILE_OPERATOR, NpcRole.MISSILE_OPERATOR, NpcRole.MISSILE_OPERATOR,
                NpcRole.MISSILE_OPERATOR, NpcRole.MISSILE_OPERATOR
            ),
            stations = ballisticStations,
            greetingCmd = "Ballistic Facility administrative inspection and storage logs are nominal, Sir.",
            greetingMember = "Facility inspection checklist and display monitoring up to date, Sir."
        )

        // Final grounding & uniform lock pass
        for (s in soldiers) {
            val assign = UnitBarracksRegistry.assignmentFor(s.unitId)
            s.appearance = if (s.isUnitLeader) assign.commanderUniform else assign.unitUniform
            s.hasActiveWeapon = false
            if (s.y in 0.01f..0.12f) {
                s.y = BaseNavigationGraph.sampleWorldGroundY(s.x, s.z)
            }
        }
    }

    private fun addOrganizedPrimaryTeam(
        unit: BaseUnitId,
        commanderName: String,
        soldierPrefix: String,
        commanderRole: NpcRole,
        soldierRole: NpcRole,
        greetingCmd: String,
        greetingSoldier: String
    ) {
        val assign = UnitBarracksRegistry.assignmentFor(unit)
        val cmdId = "${unit.name.lowercase()}_cmd"
        val (cmdX, cmdZ) = UnitBarracksRegistry.twoColumnAssemblySlot(unit, 0)
        soldiers.add(
            NpcSoldier(
                id = cmdId,
                displayName = commanderName,
                role = commanderRole,
                appearance = assign.commanderUniform,
                x = cmdX,
                y = BaseNavigationGraph.sampleWorldGroundY(cmdX, cmdZ),
                z = cmdZ,
                yawDeg = assign.assemblyFacingYawDeg,
                homeX = assign.dutyDestX,
                homeZ = assign.dutyDestZ,
                homeYawDeg = assign.assemblyFacingYawDeg,
                carriesWeaponProp = false,
                saluteEligible = true,
                phaseOffset = unit.ordinal * 0.37f,
                greetingLine = greetingCmd,
                unitId = unit,
                isUnitLeader = true,
                assignedBarracksId = assign.barracksId,
                assignedActivityZone = assign.activityZoneId,
                commanderId = cmdId
            )
        )
        for (i in 1..unit.soldierCount) {
            val (sx, sz) = UnitBarracksRegistry.twoColumnAssemblySlot(unit, i)
            val idStr = "${unit.name.lowercase()}_${i.toString().padStart(2, '0')}"
            soldiers.add(
                NpcSoldier(
                    id = idStr,
                    displayName = "$soldierPrefix ${i.toString().padStart(2, '0')}",
                    role = soldierRole,
                    appearance = assign.unitUniform,
                    x = sx,
                    y = BaseNavigationGraph.sampleWorldGroundY(sx, sz),
                    z = sz,
                    yawDeg = assign.assemblyFacingYawDeg,
                    homeX = assign.dutyDestX,
                    homeZ = assign.dutyDestZ,
                    homeYawDeg = assign.assemblyFacingYawDeg,
                    carriesWeaponProp = false,
                    saluteEligible = true,
                    phaseOffset = (unit.ordinal * 0.41f + i * 0.23f) % 6.28f,
                    greetingLine = greetingSoldier,
                    unitId = unit,
                    isUnitLeader = false,
                    assignedBarracksId = assign.barracksId,
                    assignedActivityZone = assign.activityZoneId,
                    commanderId = cmdId
                )
            )
        }
    }

    private fun addOrganizedSupportUnit(
        unit: BaseUnitId,
        commanderName: String,
        personnelPrefix: String,
        commanderRole: NpcRole,
        personnelRoles: List<NpcRole>,
        stations: List<Triple<Float, Float, Float>>,
        carriesToolbox: Boolean = false,
        carriesFlashlightAtNight: Boolean = false,
        greetingCmd: String,
        greetingMember: String
    ) {
        val assign = UnitBarracksRegistry.assignmentFor(unit)
        val cmdId = "${unit.name.lowercase()}_cmd"
        val cmdStation = stations[0]
        val (cmdSpawnX, cmdSpawnZ) = UnitBarracksRegistry.twoColumnAssemblySlot(unit, 0)
        soldiers.add(
            NpcSoldier(
                id = cmdId,
                displayName = commanderName,
                role = commanderRole,
                appearance = assign.commanderUniform,
                x = cmdSpawnX,
                y = BaseNavigationGraph.sampleWorldGroundY(cmdSpawnX, cmdSpawnZ),
                z = cmdSpawnZ,
                yawDeg = assign.assemblyFacingYawDeg,
                homeX = cmdStation.first,
                homeZ = cmdStation.second,
                homeYawDeg = cmdStation.third,
                carriesWeaponProp = false,
                carriesToolbox = carriesToolbox,
                saluteEligible = true,
                phaseOffset = unit.ordinal * 0.53f,
                greetingLine = greetingCmd,
                carriesFlashlightAtNight = carriesFlashlightAtNight,
                unitId = unit,
                isUnitLeader = true,
                assignedBarracksId = assign.barracksId,
                assignedActivityZone = assign.activityZoneId,
                commanderId = cmdId
            )
        )
        for (i in 1..unit.soldierCount) {
            val st = stations[i.coerceAtMost(stations.lastIndex)]
            val (sx, sz) = UnitBarracksRegistry.twoColumnAssemblySlot(unit, i)
            val idStr = "${unit.name.lowercase()}_${i.toString().padStart(2, '0')}"
            soldiers.add(
                NpcSoldier(
                    id = idStr,
                    displayName = "$personnelPrefix ${i.toString().padStart(2, '0')}",
                    role = personnelRoles[(i - 1) % personnelRoles.size],
                    appearance = assign.unitUniform,
                    x = sx,
                    y = BaseNavigationGraph.sampleWorldGroundY(sx, sz),
                    z = sz,
                    yawDeg = assign.assemblyFacingYawDeg,
                    homeX = st.first,
                    homeZ = st.second,
                    homeYawDeg = st.third,
                    carriesWeaponProp = false,
                    carriesToolbox = carriesToolbox,
                    saluteEligible = true,
                    phaseOffset = (unit.ordinal * 0.31f + i * 0.29f) % 6.28f,
                    greetingLine = greetingMember,
                    carriesFlashlightAtNight = carriesFlashlightAtNight,
                    unitId = unit,
                    isUnitLeader = false,
                    assignedBarracksId = assign.barracksId,
                    assignedActivityZone = assign.activityZoneId,
                    commanderId = cmdId
                )
            )
        }
    }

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
        worldTimeHours: Float? = null,
        gameMinutesPerRealSecond: Float = com.example.engine.WorldTimeController.EXACT_GAME_MINUTES_PER_REAL_SECOND,
        dailyLife: DailySoldierLifeCoordinator? = null,
        onSaluteSound: () -> Unit
    ) {
        frameCounter++

        if (worldTimeHours != null) {
            dailyLifecycle.updateBeforeSubsystems(
                dt = dt,
                worldTimeHours = worldTimeHours,
                gameMinutesPerRealSecond = gameMinutesPerRealSecond,
                soldiers = soldiers,
                colliders = colliders,
                morningFormation = morningFormation,
                dailyLife = dailyLife,
                lunchRoutine = lunchRoutine,
                nightlyRoutine = nightlyRoutine
            )
        }

        val withinMorningBugleLead = worldTimeHours != null && com.example.engine.WorldTimeController.isWithinMorningBugleLeadWindow(
            hours = worldTimeHours,
            gameMinutesPerRealSecond = gameMinutesPerRealSecond
        )
        val effectiveIsNightTime = !withinMorningBugleLead &&
            (isNightTime || (worldTimeHours != null && dailyLifecycle.isEveningReturnOrNightActive()))
        val effectiveIsMorningWindow = withinMorningBugleLead ||
            isMorningFormationWindow ||
            (worldTimeHours != null && dailyLifecycle.isCoordinatedMorningActive())
        val effectiveIsLunchWindow = if (worldTimeHours != null) {
            dailyLifecycle.isDiningLifecycleActive()
        } else {
            isLunchWindow
        }

        troopTransport.update(
            dt = dt,
            worldTime = worldTime,
            vehicles = vehicles,
            soldiers = soldiers,
            colliders = colliders,
            doors = doors
        )

        morningFormation.update(
            dt = dt,
            worldTime = worldTime,
            isMorningWindow = effectiveIsMorningWindow,
            isNightTime = effectiveIsNightTime,
            playerX = playerX,
            playerZ = playerZ,
            soldiers = soldiers,
            colliders = colliders,
            doors = doors,
            vehicles = vehicles
        )

        morningBugler.notifyNewDay(dailyLifecycle.currentDayNumber)
        morningBugler.update(
            dt = dt,
            worldTime = worldTime,
            worldTimeHours = worldTimeHours,
            gameMinutesPerRealSecond = gameMinutesPerRealSecond,
            currentDayNumber = dailyLifecycle.currentDayNumber,
            isNightTime = effectiveIsNightTime,
            morningFormation = morningFormation,
            soldiers = soldiers,
            colliders = colliders
        )

        val allowLunchNow = effectiveIsLunchWindow && morningFormation.phase == FormationPhase.INACTIVE
        if (allowLunchNow && !effectiveIsNightTime) {
            morningFormation.notifyMiddayMealTransition(soldiers)
        }

        lunchRoutine.update(
            dt = dt,
            worldTime = worldTime,
            isLunchWindow = allowLunchNow,
            isNightTime = effectiveIsNightTime,
            soldiers = soldiers,
            doors = doors,
            colliders = colliders,
            vehicles = vehicles
        )

        nightlyRoutine.update(
            dt = dt,
            worldTime = worldTime,
            isNightTime = effectiveIsNightTime,
            soldiers = soldiers,
            doors = doors,
            colliders = colliders,
            vehicles = vehicles
        )

        // Guide Night Security gate officer during nighttime gate inspection using full collision avoidance
        if (gateTraffic != null && isNightTime) {
            val inspector = soldiers.firstOrNull { it.id == "night_security_01" }
            if (inspector != null && inspector.nightState == NpcNightState.NIGHT_SECURITY_ACTIVE) {
                val d = hypot(gateTraffic.inspectorTargetX - inspector.x, gateTraffic.inspectorTargetZ - inspector.z)
                if (d > 0.35f && d < 28f) {
                    BaseNavigationGraph.moveNpcWithFullCollision(
                        npc = inspector,
                        tx = gateTraffic.inspectorTargetX,
                        tz = gateTraffic.inspectorTargetZ,
                        dt = dt,
                        speed = 1.85f,
                        soldiers = soldiers,
                        colliders = colliders,
                        doors = doors,
                        vehicles = vehicles,
                        arrivalRadius = 0.35f
                    )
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
            if (npc.transportState != PassengerTransportState.NONE) continue
            if (formationActive && npc.formationState != NpcFormationState.NORMAL_DUTY) continue
            if (nightActive && nightlyRoutine.isRoutineParticipant(npc) && npc.nightState != NpcNightState.DAYTIME_NORMAL) continue
            if (lunchActive && lunchRoutine.isLunchParticipant(npc) && npc.lunchState != NpcLunchState.NORMAL_DUTY) continue
            if (npc.state == NpcState.PRAYING || npc.isDrivenByDailyLife) continue

            // Safety rule: Non-marksmanship units NEVER carry active weapons outside training
            if (npc.unitId != BaseUnitId.MARKSMANSHIP) {
                npc.hasActiveWeapon = false
            }

            if (isMainMenuMode && isIndoorOnlyRole(npc.role)) {
                if ((frameCounter + i) % 8 != 0) continue
            }

            val distSq = (npc.x - refX) * (npc.x - refX) + (npc.z - refZ) * (npc.z - refZ)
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

    fun fixedEntranceGuards(): List<NpcSoldier> = soldiers.filter { it.isFixedEntranceGuard }
    fun nightPatrolSoldiers(): List<NpcSoldier> = soldiers.filter { it.unitId == BaseUnitId.NIGHT_SECURITY }
    fun unitMembers(unit: BaseUnitId): List<NpcSoldier> = soldiers.filter { it.unitId == unit }
    fun unitCommanders(): List<NpcSoldier> = soldiers.filter { it.isUnitLeader }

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
