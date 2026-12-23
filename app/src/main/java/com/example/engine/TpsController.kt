package com.example.engine

import com.example.world.DrivableVehicle
import com.example.world.DrivableVehicleManager
import com.example.world.EnterableFloorZone
import com.example.world.InteractiveDoor
import com.example.world.InteractiveStation
import com.example.world.NpcSoldierManager
import com.example.world.SectorZoneInfo
import com.example.world.StationType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

import com.example.world.BaseUnitId
import com.example.world.FormationPhase
import com.example.world.GateInspectionRecord
import com.example.world.HelicopterFlightPhase
import com.example.world.NightRoutinePhase
import com.example.world.UnitSummonSummary

enum class CameraMode {
    TPS_FOLLOW,
    AERIAL_RECON
}

enum class VehicleCameraMode {
    TPS_CHASE,
    COCKPIT_INTERIOR
}

data class VehicleFleetTelemetry(
    val shortCode: String,
    val displayName: String,
    val fuelPercent: Int,
    val conditionPercent: Int,
    val headlightsOn: Boolean,
    val isOccupied: Boolean,
    val speedKmh: Int,
    val isTracked: Boolean = false,
    val passengerCount: Int = 0,
    val passengerCapacity: Int = 0
)

enum class PlayerPosture(val label: String) {
    STANDING("STAND"),
    CROUCHING("CROUCH"),
    SITTING("SIT")
}

enum class InteractionType {
    DOOR,
    VEHICLE_ENTER,
    RADAR_CONSOLE,
    MISSILE_CONSOLE,
    MAINTENANCE_BAY,
    COMMAND_MEETING,
    NPC_GREET
}

enum class LaunchSimPhase(val label: String) {
    IDLE("STANDBY"),
    ARMED("DEMO ARMED"),
    COUNTDOWN("COUNTDOWN"),
    CAMERA_APPROACH("STAGING VIEW"),
    VEHICLE_PRESENT("CYLINDER ELEVATION"),
    COVER_OPENING("COVER OPENING"),
    MISSILE_EMERGING("MISSILE EMERGING"),
    SEPARATE_PAUSE("IGNITION HOLD"),
    ASCENT("VISUAL ASCENT"),
    RETURN("RETURNING"),
    COMPLETE("CYCLE COMPLETE");

    val isCinematicActive: Boolean
        get() = this == CAMERA_APPROACH ||
            this == VEHICLE_PRESENT ||
            this == COVER_OPENING ||
            this == MISSILE_EMERGING ||
            this == SEPARATE_PAUSE ||
            this == ASCENT ||
            this == RETURN
}

data class InteractionPrompt(
    val label: String,
    val type: InteractionType,
    val isDoorOpen: Boolean = false,
    val targetId: String
) {
    val isDoor: Boolean get() = type == InteractionType.DOOR
}

/**
 * Lightweight pooled visual effect for fictional weapon impact sparks or launch smoke puffs.
 */
data class VisualEffectParticle(
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var scale: Float = 0.25f,
    var life: Float = 0f,
    var maxLife: Float = 0.4f,
    var isSmoke: Boolean = false
) {
    val isAlive: Boolean get() = life > 0f
}

data class SimulationSnapshot(
    val playerX: Float,
    val playerZ: Float,
    val playerYawDeg: Float,
    val cameraYawDeg: Float,
    val currentSector: SectorZoneInfo,
    val insideBuildingName: String?,
    val posture: PlayerPosture,
    val animState: PlayerAnimState,
    val isWeaponEquipped: Boolean,
    val isAiming: Boolean,
    val isReloading: Boolean,
    val ammoInMag: Int,
    val ammoReserve: Int,
    val isGrounded: Boolean,
    val interactionPrompt: InteractionPrompt?,
    val saluteBannerText: String?,
    // Phase 03 Vehicle State
    val isDrivingVehicle: Boolean,
    val activeVehicleName: String?,
    val activeVehicleSpeedKmh: Int,
    val activeVehicleGear: String,
    val activeVehicleHeadlightsOn: Boolean,
    val drivableVehicleCount: Int,
    // Phase 03 Control Room & Maintenance Station State
    val activeStationId: String?,
    val activeStationType: StationType?,
    val activeStationLabel: String?,
    val launchPhase: LaunchSimPhase,
    val launchCountdownSec: Int,
    val launchAltitudeMeters: Int,
    val launchCradleElevDeg: Int = 0,
    val maintRepairActive: Boolean,
    val maintRepairProgress: Float,
    val maintConditionPercent: Int,
    // Base Stats & Performance Telemetry
    val activeNpcCount: Int,
    val visibleNpcCount: Int,
    val interactiveDoorCount: Int,
    val fps: Int,
    val drawCalls: Int,
    val visibleTriangles: Int,
    val culledChunks: Int,
    // Phase 05 Cockpit, Vehicle Lighting, Fleet Telemetry & Nightly Routine State
    val vehicleCameraMode: VehicleCameraMode = VehicleCameraMode.TPS_CHASE,
    val activeVehicleRpmNorm: Float = 0f,
    val activeVehicleFuelPercent: Int = 100,
    val activeVehicleTempC: Int = 80,
    val activeVehicleBatteryVolts: Float = 13.8f,
    val activeVehicleConditionPercent: Int = 100,
    val activeVehicleBraking: Boolean = false,
    val activeVehicleLeftTurnOn: Boolean = false,
    val activeVehicleRightTurnOn: Boolean = false,
    val turnSignalBlinkOn: Boolean = false,
    val nightRoutinePhase: NightRoutinePhase = NightRoutinePhase.DAYTIME,
    val nightStoredWeaponCount: Int = 0,
    val nightSleepingCount: Int = 0,
    val nightGuardCount: Int = 0,
    val fleetStatusSummary: List<VehicleFleetTelemetry> = emptyList(),
    // Phase 06 Continuous World Time, Lunch Routine, Kitchen/Hospital & Missile Cover Telemetry
    val launchCoverOpenDeg: Int = 0,
    val worldTimeHours: Float = 7.5f,
    val worldClockFormatted: String = "07:30",
    val worldDateFormatted: String = "DAY 01 · 01 APR 2026",
    val worldTimePeriod: WorldTimePeriod = WorldTimePeriod.MORNING,
    val lunchRoutineActive: Boolean = false,
    val lunchDiningCount: Int = 0,
    val lunchQueueCount: Int = 0,
    val kitchenStaffCount: Int = 6,
    val hospitalStaffCount: Int = 5,
    val hospitalPatientCount: Int = 4,
    val commandRoomPersonnelCount: Int = 7,
    // Phase 09 Advanced Base Life, Dynamic Weather, Airfield, Seat Adjust, Troop Transport & Gate Traffic Telemetry
    val autoTimeEnabled: Boolean = true,
    val weatherEnabled: Boolean = true,
    val weatherAutoChanges: Boolean = true,
    val weatherCondition: WeatherCondition = WeatherCondition.PARTLY_CLOUDY,
    val weatherIntensity: Float = 0.72f,
    val formationPhase: FormationPhase = FormationPhase.INACTIVE,
    val formationPresentCount: Int = 0,
    val formationExpectedCount: Int = 0,
    val formationCommanderInspected: Boolean = false,
    val formationAnnouncementEn: String = "",
    val formationAnnouncementAr: String = "",
    val airfieldHeliPhase: HelicopterFlightPhase = HelicopterFlightPhase.LANDED_SERVICING,
    val airfieldHeliAirborne: Boolean = false,
    val airfieldFlightsCompleted: Int = 0,
    val activeVehicleId: String? = null,
    val activeVehicleSeatForeAft: Float = 0f,
    val activeVehicleSeatHeight: Float = 0f,
    val activeVehiclePassengerCount: Int = 0,
    val activeVehiclePassengerCapacity: Int = 0,
    val totalBoardedTroops: Int = 0,
    val gateIncomingQueue: Int = 0,
    val gateOutgoingQueue: Int = 0,
    val gateApprovedCount: Int = 0,
    val gateDeniedCount: Int = 0,
    val gateOutgoingTotalCount: Int = 0,
    val pendingGateInspection: GateInspectionRecord? = null,
    val recentIncomingGateLogs: List<GateInspectionRecord> = emptyList(),
    val recentOutgoingGateLogs: List<GateInspectionRecord> = emptyList(),
    val nearMainGateCheckpoint: Boolean = false,
    // Phase 10: 4-Compartment Fictional Missile Selector, Logistics Fleets, Night Spotlights & Intro State
    val selectedMissileCompartmentCount: Int = 1,
    val activeMissileCompartmentIndex: Int = 1,
    val launchSupportLiftY: Float = 0f,
    val logisticsTotalVehicles: Int = 0,
    val logisticsSupplyActive: Int = 0,
    val logisticsTroopActive: Int = 0,
    val logisticsEquipActive: Int = 0,
    val logisticsDeliveriesCompleted: Int = 0,
    val nightSpotlightsActive: Boolean = false,
    val activeSpotlightCount: Int = 0,
    // Update 11: Unit Summoning, 3-Min Auto-Dismissal, Parade Platform, Dual 4-Bay Missile Vehicles & Smart Traffic
    val unitSummonSummaries: List<UnitSummonSummary> = emptyList(),
    val autoDismissCountdownSec: Int = 0,
    val isAutoDismissRunning: Boolean = false,
    val onParadePlatform: Boolean = false,
    val selectedMissileVehicleIndex: Int = 0, // 0 = Pad 01 Vehicle A (X=82), 1 = Pad 02 Vehicle B (X=94)
    val selectedSingleCompartment: Int = 1,   // 1..4 for independent single-bay showcase
    val isSingleCompartmentMode: Boolean = false,
    val trafficRecoveryCount: Int = 0,
    val missileTransferShuttleTrips: Int = 0,
    // Update 12: Towns, Daily 5-Group Training, HQ Meetings, Official Visitors, Dynamic Maintenance & Physical Weather
    val currentTownNameEn: String? = null,
    val currentTownNameAr: String? = null,
    val dailyRoutinePhase: com.example.world.DailyRoutinePhase = com.example.world.DailyRoutinePhase.MORNING_PARADE,
    val trainingGroupStatuses: List<com.example.world.TrainingGroupStatus> = emptyList(),
    val commandHqStatus: com.example.world.CommandHqStatusSnapshot? = null,
    val maintenanceStatus: com.example.world.MaintenanceSystemSnapshot? = null,
    val rainIntensityScale: Float = 0.85f,
    val windIntensityScale: Float = 0.75f,
    val reverseManeuversCompleted: Int = 0
)

/**
 * Manages the Third-Person Perspective (TPS) operator movement, Phase 03 animation state machine,
 * fictional personal weapon gameplay, drivable military vehicles, interactive Radar/Missile/Maintenance
 * stations, cinematic fictional launch visualization, door/NPC interactions, and TPS/Vehicle/Aerial cameras.
 */
class TpsController {
    // Player state (starts just inside Main Entrance Gate facing North into Parade Ground & HQ)
    @Volatile var playerX = 0f; private set
    @Volatile var playerY = 0f; private set
    @Volatile var playerZ = 104f; private set
    @Volatile var playerYawDeg = 180f; private set
    @Volatile var walkCyclePhase = 0f; private set
    @Volatile var currentSpeedNorm = 0f; private set

    // Phase 02 + 03 Player Movement & Animation State Machine
    @Volatile var posture = PlayerPosture.STANDING; private set
    @Volatile var animState = PlayerAnimState.IDLE; private set
    @Volatile var isWeaponEquipped = false; private set
    @Volatile var isGrounded = true; private set
    @Volatile var insideBuildingName: String? = null; private set
    @Volatile var onParadePlatform: Boolean = false; private set
    @Volatile var currentInteractionPrompt: InteractionPrompt? = null; private set
    @Volatile var cameraSensitivity: Float = 1.0f
    private var verticalVelocity = 0f
    private var lastFootstepHalfCycle = 0
    private var landingTimer = 0f
    private var standUpTimer = 0f
    private var doorReachTimer = 0f
    private var vehicleTransTimer = 0f
    private var saluteTimer = 0f
    private var commanderInspectTimer = 0f
    private var isWalkingBackward = false
    private var prevGroundY = 0f
    private var stairClimbHoldTimer = 0f
    private var lastClimbAscending = true
    private var lastTurnRateDeg = 0f
    private var previousYawDeg = 180f

    // Phase 03 Fictional Personal Weapon Gameplay (visual game mechanics only)
    @Volatile var isAiming = false; private set
    @Volatile var isReloading = false; private set
    @Volatile var ammoInMag = 30; private set
    @Volatile var ammoReserve = 120; private set
    @Volatile var muzzleFlashTimer = 0f; private set
    @Volatile var recoilKick = 0f; private set
    private var fireCooldown = 0f
    private var reloadTimer = 0f
    @Volatile private var isFireHeld = false
    @Volatile private var pendingSingleShot = false
    @Volatile private var pendingReload = false
    @Volatile private var pendingToggleAim = false

    // Pooled visual FX particles (weapon impact sparks & smooth trailing launch smoke plume)
    val visualEffects = Array(72) { VisualEffectParticle() }
    private var fxCursor = 0
    private var smokeSeedCounter = 0

    // Phase 03 + Phase 05 Active Vehicle State, Cockpit View & Touch Inputs
    @Volatile var activeVehicle: DrivableVehicle? = null; private set
    @Volatile var vehicleCameraMode: VehicleCameraMode = VehicleCameraMode.TPS_CHASE; private set
    @Volatile private var cockpitLookYawOffset = 0f
    @Volatile private var cockpitLookPitchOffset = 0f
    @Volatile private var vehThrottle = 0f
    @Volatile private var vehBrake = 0f
    @Volatile private var vehReverse = 0f
    @Volatile private var vehSteer = 0f
    @Volatile private var pendingExitVehicle = false
    @Volatile private var pendingToggleHeadlights = false
    @Volatile private var pendingToggleLeftTurn = false
    @Volatile private var pendingToggleRightTurn = false
    @Volatile private var pendingToggleVehicleCamera = false
    // Phase 09: Driver Seat Adjustment, Troop Transport, Gate Inspection & Formation Commands
    @Volatile private var pendingSeatDeltaFore = 0f
    @Volatile private var pendingSeatDeltaHeight = 0f
    @Volatile private var pendingSeatReset = false
    @Volatile var pendingLoadTroops = false
    @Volatile var pendingDismountTroops = false
    @Volatile var pendingApproveGate = false
    @Volatile var pendingDenyGate = false
    @Volatile var pendingInspectFormation = false
    @Volatile var pendingTriggerFormation = false
    @Volatile var onSeatOffsetSaved: ((String, SeatAdjustment) -> Unit)? = null

    // Phase 03 Interactive Control Room & Maintenance Station State
    @Volatile var activeStation: InteractiveStation? = null; private set
    @Volatile private var pendingExitStation = false
    private var savedBeforeStationX = 0f
    private var savedBeforeStationY = 0f
    private var savedBeforeStationZ = 0f
    private var savedBeforeStationYaw = 180f

    // Phase 06 + Phase 10 Fictional Cinematic Visual Sequence (4-Compartment Display + Stabilizer Support Lift)
    @Volatile var launchPhase = LaunchSimPhase.IDLE; private set
    @Volatile var launchCountdownTimer = 0f; private set
    @Volatile var launchRocketY = 0f; private set
    @Volatile var launchFlightTime = 0f; private set
    @Volatile var launchCradleElevDeg = 0f; private set
    @Volatile var launchCoverOpenDeg = 0f; private set
    @Volatile var launchMissileEmergenceY = 0f; private set
    @Volatile var launchStageTimer = 0f; private set
    // Phase 10 + Update 11: Dual matching 4-compartment fictional missile display vehicles (Vehicle A = 0 @ X=82, Vehicle B = 1 @ X=94)
    @Volatile var selectedMissileVehicleIndex: Int = 0; private set
    @Volatile var selectedMissileCompartmentCount: Int = 1; private set
    @Volatile var selectedSingleCompartment: Int = 1; private set
    @Volatile var isSingleCompartmentMode: Boolean = false; private set
    @Volatile var activeMissileCompartmentIndex: Int = 1; private set
    @Volatile var launchSupportLiftY: Float = 0f; private set
    @Volatile var launchSupportJackExtend01: Float = 0f; private set
    private var lastCountdownBeepInt = 6
    private var launchSmokeAccum = 0f
    @Volatile private var pendingArmLaunch = false
    @Volatile private var pendingStartLaunch = false
    @Volatile private var pendingCancelLaunch = false

    // Update 11: Pending Commander Unit Summon / Dismiss commands consumed cleanly on simulation thread
    private val unitCommandLock = Any()
    private val pendingSummonUnits = ArrayList<BaseUnitId>()
    private var pendingSummonAll = false
    private val pendingDismissUnits = ArrayList<BaseUnitId>()
    private var pendingDismissAll = false
    @Volatile private var pendingPlayerSalute = false
    @Volatile private var pendingCommanderInspect = false

    val isMissileVisibleInCanister: Boolean
        get() = launchPhase == LaunchSimPhase.COVER_OPENING ||
            launchPhase == LaunchSimPhase.MISSILE_EMERGING ||
            launchPhase == LaunchSimPhase.SEPARATE_PAUSE ||
            launchPhase == LaunchSimPhase.ASCENT

    fun activeLaunchPadX(): Float = if (selectedMissileVehicleIndex == 1) LAUNCH_PAD_B_X else LAUNCH_PAD_X
    fun activeLaunchHingeX(): Float = activeLaunchPadX()

    /**
     * Exact world-space height of the separate fictional missile's tail nozzle during emergence & ascent.
     */
    fun currentMissileNozzleWorldY(): Float =
        LAUNCH_HINGE_Y + launchSupportLiftY + launchMissileEmergenceY + launchRocketY

    /**
     * Lateral (X, Z) offset inside the redesigned rectangular 4-compartment housing for the active bay (1..4).
     */
    fun activeCompartmentLocalOffsetXZ(): Pair<Float, Float> = compartmentLocalOffsetXZ(activeMissileCompartmentIndex)

    fun compartmentLocalOffsetXZ(bayIndex: Int): Pair<Float, Float> = when (bayIndex) {
        1 -> -0.56f to -0.44f
        2 -> 0.56f to -0.44f
        3 -> -0.56f to 0.44f
        else -> 0.56f to 0.44f
    }

    /**
     * Returns the hatch opening angle (degrees) for a specific vehicle (0 = A, 1 = B) and bay (1..4).
     * Guarantees ONLY the chosen vehicle and ONLY its active bay open; the other 3 bays and other vehicle stay closed!
     */
    fun hatchOpenDegFor(vehicleIndex: Int, bayIndex: Int): Float {
        if (vehicleIndex != selectedMissileVehicleIndex) return 0f
        if (bayIndex != activeMissileCompartmentIndex) return 0f
        return launchCoverOpenDeg
    }

    fun supportLiftYFor(vehicleIndex: Int): Float =
        if (vehicleIndex == selectedMissileVehicleIndex) launchSupportLiftY else 0f

    fun supportJackExtendFor(vehicleIndex: Int): Float =
        if (vehicleIndex == selectedMissileVehicleIndex) launchSupportJackExtend01 else 0f

    fun cradleElevDegFor(vehicleIndex: Int): Float =
        if (vehicleIndex == selectedMissileVehicleIndex) launchCradleElevDeg else 0f

    fun selectMissileVehicle(vehicleIndex: Int) {
        if (launchPhase == LaunchSimPhase.IDLE || launchPhase == LaunchSimPhase.ARMED || launchPhase == LaunchSimPhase.COMPLETE) {
            selectedMissileVehicleIndex = vehicleIndex.coerceIn(0, 1)
        }
    }

    fun selectMissileCompartmentCount(count: Int) {
        isSingleCompartmentMode = false
        selectedMissileCompartmentCount = count.coerceIn(1, 4)
        activeMissileCompartmentIndex = 1
    }

    /**
     * Update 11 Part 3: Selects ONE specific compartment (1..4) on the chosen vehicle (A or B)
     * so ONLY that single cover opens and animates while the other 3 covers stay completely closed.
     */
    fun selectSingleMissileCompartment(bayIndex: Int) {
        val clamped = bayIndex.coerceIn(1, 4)
        isSingleCompartmentMode = true
        selectedSingleCompartment = clamped
        selectedMissileCompartmentCount = 1
        activeMissileCompartmentIndex = clamped
    }

    fun requestSummonUnit(unit: BaseUnitId) {
        synchronized(unitCommandLock) { pendingSummonUnits.add(unit) }
    }

    fun requestSummonUnits(units: Collection<BaseUnitId>) {
        synchronized(unitCommandLock) { pendingSummonUnits.addAll(units) }
    }

    fun requestSummonAllUnits() {
        synchronized(unitCommandLock) { pendingSummonAll = true }
    }

    fun requestDismissUnit(unit: BaseUnitId) {
        synchronized(unitCommandLock) { pendingDismissUnits.add(unit) }
    }

    fun requestDismissAllUnits() {
        synchronized(unitCommandLock) { pendingDismissAll = true }
    }

    fun triggerPlayerSalute() {
        pendingPlayerSalute = true
    }

    fun triggerCommanderInspect() {
        pendingCommanderInspect = true
    }

    fun consumeUnitCommands(
        onSummonUnits: (List<BaseUnitId>) -> Unit,
        onSummonAll: () -> Unit,
        onDismissUnits: (List<BaseUnitId>) -> Unit,
        onDismissAll: () -> Unit
    ) {
        val toSummon: List<BaseUnitId>
        val doSummonAll: Boolean
        val toDismiss: List<BaseUnitId>
        val doDismissAll: Boolean
        synchronized(unitCommandLock) {
            toSummon = if (pendingSummonUnits.isNotEmpty()) pendingSummonUnits.toList() else emptyList()
            pendingSummonUnits.clear()
            doSummonAll = pendingSummonAll
            pendingSummonAll = false
            toDismiss = if (pendingDismissUnits.isNotEmpty()) pendingDismissUnits.toList() else emptyList()
            pendingDismissUnits.clear()
            doDismissAll = pendingDismissAll
            pendingDismissAll = false
        }
        if (doDismissAll) onDismissAll()
        if (toDismiss.isNotEmpty()) onDismissUnits(toDismiss)
        if (doSummonAll) onSummonAll()
        if (toSummon.isNotEmpty()) onSummonUnits(toSummon)
    }

    // Phase 03 Fictional Maintenance Repair State
    @Volatile var maintRepairActive = false; private set
    @Volatile var maintRepairProgress = 0f; private set
    private var maintSoundTimer = 0f
    private val stationConditionMap = hashMapOf(
        "service_bay_1" to 64,
        "service_bay_2" to 72,
        "maint_workshop_diag" to 58
    )
    @Volatile private var pendingStartMaintRepair = false

    // Smoothly interpolated hierarchical pose for the TPS operator
    val playerPose = HumanoidPose()
    private val targetPlayerPose = HumanoidPose()

    // Camera orbit angles (yaw 180 = looking North toward -Z; pitch in degrees above horizontal)
    @Volatile var cameraYawDeg = 180f; private set
    @Volatile var cameraPitchDeg = 13.5f; private set
    @Volatile var cameraMode = CameraMode.TPS_FOLLOW

    // IRON BASE Live 3D Main Menu + Phase 10 Startup Intro Cinematic Camera state
    @Volatile var isMainMenuActive = false; private set
    @Volatile var isIntroCinematicActive = false; private set
    @Volatile var introCinematicElapsedSec = 0f; private set
    @Volatile var isMenuRtlLayout = false
    val mainMenuCameraRig = MainMenuCameraRig()
    private var menuCameraSnapPending = false
    @Volatile private var pendingSnapToGameplayCamera = false
    @Volatile private var pendingRestorePose: FloatArray? = null
    @Volatile private var pendingNewGameReset = false
    private var wasBrakingHardLastFrame = false

    // Smoothed camera world position and look target
    var camPosX = 0f; private set
    var camPosY = 3.2f; private set
    var camPosZ = 110f; private set
    var camTargetX = 0f; private set
    var camTargetY = 1.65f; private set
    var camTargetZ = 104f; private set

    // Continuous touch input state from Compose HUD
    @Volatile private var joyX = 0f
    @Volatile private var joyY = 0f
    @Volatile var isSprinting = false

    // Pending delta orbit from right-side touch drag
    private val orbitLock = Any()
    private var pendingYawDelta = 0f
    private var pendingPitchDelta = 0f

    // Pending discrete actions processed safely on GL thread
    @Volatile private var pendingTeleport: SectorZoneInfo? = null
    @Volatile private var pendingResetCamera = false
    @Volatile private var pendingJump = false
    @Volatile private var pendingToggleCrouch = false
    @Volatile private var pendingToggleSit = false
    @Volatile private var pendingToggleWeapon = false
    @Volatile private var pendingInteract = false

    private val pushScratch = FloatArray(2)

    // --- IRON BASE Startup Intro, Main Menu & Session Lifecycle Controls ---
    fun enterIntroCinematicMode() {
        isIntroCinematicActive = true
        isMainMenuActive = true
        introCinematicElapsedSec = 0f
        menuCameraSnapPending = true
        clearActiveInputs()
    }

    fun finishIntroToMainMenu() {
        isIntroCinematicActive = false
        isMainMenuActive = true
        mainMenuCameraRig.reset()
        menuCameraSnapPending = false // Smoothly blend from final intro pose into Main Menu sweep
        clearActiveInputs()
    }

    fun enterMainMenuMode(snapImmediately: Boolean = true) {
        isIntroCinematicActive = false
        isMainMenuActive = true
        if (snapImmediately) {
            menuCameraSnapPending = true
        }
        clearActiveInputs()
    }

    private fun clearActiveInputs() {
        joyX = 0f
        joyY = 0f
        isFireHeld = false
        pendingSingleShot = false
        vehThrottle = 0f
        vehBrake = 0f
        vehReverse = 0f
        vehSteer = 0f
        synchronized(orbitLock) {
            pendingYawDelta = 0f
            pendingPitchDelta = 0f
        }
    }

    fun enterGameplayFromMenu() {
        isIntroCinematicActive = false
        isMainMenuActive = false
        pendingSnapToGameplayCamera = true
        synchronized(orbitLock) {
            pendingYawDelta = 0f
            pendingPitchDelta = 0f
        }
    }

    fun restoreSavedPose(x: Float, y: Float, z: Float, yawDeg: Float) {
        pendingRestorePose = floatArrayOf(x, y, z, yawDeg)
    }

    fun requestNewGameReset() {
        pendingNewGameReset = true
    }

    // --- On-Foot Controls ---
    fun setJoystickInput(nx: Float, ny: Float) {
        joyX = nx.coerceIn(-1f, 1f)
        joyY = ny.coerceIn(-1f, 1f)
    }

    fun addCameraDrag(dxPixels: Float, dyPixels: Float) {
        if (isMainMenuActive) return
        val sens = cameraSensitivity.coerceIn(0.45f, 2.2f)
        synchronized(orbitLock) {
            pendingYawDelta -= dxPixels * 0.22f * sens
            pendingPitchDelta += dyPixels * 0.18f * sens
        }
    }

    fun teleportToSector(sector: SectorZoneInfo) {
        pendingTeleport = sector
    }

    fun resetCameraBehindPlayer() {
        pendingResetCamera = true
    }

    fun triggerJump() { pendingJump = true }
    fun toggleCrouch() { pendingToggleCrouch = true }
    fun toggleSit() { pendingToggleSit = true }
    fun toggleWeaponEquipped() { pendingToggleWeapon = true }
    fun triggerContextInteraction() { pendingInteract = true }

    // --- Phase 03 Weapon Controls ---
    fun setFireHeld(held: Boolean) {
        isFireHeld = held
        if (held) pendingSingleShot = true
    }

    fun toggleAim() { pendingToggleAim = true }
    fun triggerReload() { pendingReload = true }

    // --- Phase 03 + Phase 05 Vehicle Controls ---
    fun setVehicleThrottle(v: Float) { vehThrottle = v.coerceIn(0f, 1f) }
    fun setVehicleBrake(v: Float) { vehBrake = v.coerceIn(0f, 1f) }
    fun setVehicleReverse(v: Float) { vehReverse = v.coerceIn(0f, 1f) }
    fun setVehicleSteer(v: Float) { vehSteer = v.coerceIn(-1f, 1f) }
    fun triggerExitVehicle() { pendingExitVehicle = true }
    fun triggerToggleHeadlights() { pendingToggleHeadlights = true }
    fun triggerToggleLeftTurnSignal() { pendingToggleLeftTurn = true }
    fun triggerToggleRightTurnSignal() { pendingToggleRightTurn = true }
    fun triggerToggleVehicleCameraMode() { pendingToggleVehicleCamera = true }

    // --- Phase 09 Driver Seat, Troop Transport, Gate Checkpoint & Formation Commands ---
    fun adjustActiveDriverSeat(deltaForeAft: Float, deltaHeight: Float) {
        synchronized(orbitLock) {
            pendingSeatDeltaFore += deltaForeAft
            pendingSeatDeltaHeight += deltaHeight
        }
    }
    fun resetActiveDriverSeat() { pendingSeatReset = true }
    fun requestLoadTroops() { pendingLoadTroops = true }
    fun requestDismountTroops() { pendingDismountTroops = true }
    fun requestApproveGateInspection() { pendingApproveGate = true }
    fun requestDenyGateInspection() { pendingDenyGate = true }
    fun requestInspectMorningFormation() {
        pendingInspectFormation = true
        pendingCommanderInspect = true
    }
    fun requestTriggerMorningFormation() { pendingTriggerFormation = true }

    // --- Phase 03 Control Room & Maintenance Actions ---
    fun triggerExitStation() { pendingExitStation = true }
    fun triggerArmLaunch() { pendingArmLaunch = true }
    fun triggerStartLaunchSim() { pendingStartLaunch = true }
    fun triggerCancelLaunch() { pendingCancelLaunch = true }
    fun triggerStartMaintenanceRepair() { pendingStartMaintRepair = true }

    fun currentMaintenanceCondition(): Int {
        val id = activeStation?.id ?: return 100
        return stationConditionMap[id] ?: 75
    }

    fun update(
        dt: Float,
        worldTime: Float,
        staticColliders: List<AABB>,
        doors: List<InteractiveDoor>,
        floorZones: List<EnterableFloorZone>,
        stations: List<InteractiveStation>,
        vehicleManager: DrivableVehicleManager,
        npcManager: NpcSoldierManager,
        audioEngine: BaseAudioEngine?,
        isNightTime: Boolean = false
    ) {
        // 0. Update lightweight visual FX particles (weapon sparks & smooth trailing launch smoke plume)
        updateVisualEffects(dt)

        // 0B. Apply pending saved session pose restore or clean New Game reset on GL thread
        pendingRestorePose?.let { pose ->
            if (activeVehicle != null) {
                activeVehicle?.isOccupied = false
                activeVehicle = null
                vehicleCameraMode = VehicleCameraMode.TPS_CHASE
            }
            activeStation = null
            playerX = pose[0].coerceIn(com.example.world.WorldExpansionTownsBuilder.WORLD_MIN_X, com.example.world.WorldExpansionTownsBuilder.WORLD_MAX_X)
            playerZ = pose[2].coerceIn(com.example.world.WorldExpansionTownsBuilder.WORLD_MIN_Z, com.example.world.WorldExpansionTownsBuilder.WORLD_MAX_Z)
            val targetY = pose[1].coerceIn(0f, 12f)
            playerY = sampleFloorY(playerX, playerZ, floorZones, targetY).coerceAtLeast(targetY)
            playerYawDeg = pose[3]
            cameraYawDeg = pose[3]
            cameraPitchDeg = 13.5f
            verticalVelocity = 0f
            isGrounded = true
            posture = PlayerPosture.STANDING
            insideBuildingName = findCurrentBuildingName(playerX, playerZ, floorZones)
            onParadePlatform = isStandingOnParadePlatform(playerX, playerZ, floorZones)
            pendingRestorePose = null
        }

        if (pendingNewGameReset) {
            if (activeVehicle != null) {
                activeVehicle?.isOccupied = false
                activeVehicle = null
                vehicleCameraMode = VehicleCameraMode.TPS_CHASE
            }
            activeStation = null
            maintRepairActive = false
            maintRepairProgress = 0f
            launchPhase = LaunchSimPhase.IDLE
            launchCountdownTimer = 0f
            launchCradleElevDeg = 0f
            launchCoverOpenDeg = 0f
            launchMissileEmergenceY = 0f
            launchRocketY = 0f
            isWeaponEquipped = false
            isAiming = false
            isReloading = false
            ammoInMag = 30
            ammoReserve = 120
            isSprinting = false
            posture = PlayerPosture.STANDING
            animState = PlayerAnimState.IDLE
            cameraMode = CameraMode.TPS_FOLLOW
            playerX = 0f
            playerY = 0f
            playerZ = 104f
            playerYawDeg = 180f
            cameraYawDeg = 180f
            cameraPitchDeg = 13.5f
            verticalVelocity = 0f
            isGrounded = true
            insideBuildingName = null
            currentInteractionPrompt = null
            vehicleManager.populateFleet()
            pendingSnapToGameplayCamera = true
            pendingNewGameReset = false
        }

        // 0C. IRON BASE Live 3D Intro Cinematic & Main Menu Mode
        if (isMainMenuActive) {
            currentInteractionPrompt = null
            audioEngine?.setVehicleEngineState(active = false, speedNorm = 0f, throttle = 0f)
            synchronized(orbitLock) {
                pendingYawDelta = 0f
                pendingPitchDelta = 0f
            }
            val menuPose = if (isIntroCinematicActive) {
                introCinematicElapsedSec = (introCinematicElapsedSec + dt).coerceAtMost(MainMenuCameraRig.INTRO_DURATION_SEC)
                val progress = (introCinematicElapsedSec / MainMenuCameraRig.INTRO_DURATION_SEC).coerceIn(0f, 1f)
                MainMenuCameraRig.evaluateIntroPose(progress, isMenuRtlLayout, staticColliders)
            } else {
                mainMenuCameraRig.advance(dt)
                mainMenuCameraRig.currentPose(isMenuRtlLayout, staticColliders)
            }
            if (menuCameraSnapPending) {
                camPosX = menuPose.camX
                camPosY = menuPose.camY
                camPosZ = menuPose.camZ
                camTargetX = menuPose.targetX
                camTargetY = menuPose.targetY
                camTargetZ = menuPose.targetZ
                menuCameraSnapPending = false
            } else {
                val smooth = 1f - exp(-(if (isIntroCinematicActive) 5.5f else 2.4f) * dt)
                camPosX += (menuPose.camX - camPosX) * smooth
                camPosY += (menuPose.camY - camPosY) * smooth
                camPosZ += (menuPose.camZ - camPosZ) * smooth
                camTargetX += (menuPose.targetX - camTargetX) * smooth
                camTargetY += (menuPose.targetY - camTargetY) * smooth
                camTargetZ += (menuPose.targetZ - camTargetZ) * smooth
            }
            return
        }

        // 1. Apply pending teleport (cleanly exits any vehicle or station first)
        pendingTeleport?.let { sec ->
            if (activeVehicle != null) {
                activeVehicle?.isOccupied = false
                activeVehicle = null
                vehicleCameraMode = VehicleCameraMode.TPS_CHASE
            }
            if (activeStation != null) {
                activeStation = null
                maintRepairActive = false
                launchPhase = LaunchSimPhase.IDLE
            }
            isAiming = false
            isReloading = false
            playerX = sec.spawnX
            playerZ = sec.spawnZ
            playerY = sampleFloorY(playerX, playerZ, floorZones, 0f)
            verticalVelocity = 0f
            isGrounded = true
            posture = PlayerPosture.STANDING
            playerYawDeg = sec.spawnYawDeg
            cameraYawDeg = sec.spawnYawDeg
            cameraPitchDeg = if (cameraMode == CameraMode.TPS_FOLLOW) 14f else 36f
            val snap = computeDesiredCamera(staticColliders, doors)
            camPosX = snap[0]; camPosY = snap[1]; camPosZ = snap[2]
            camTargetX = snap[3]; camTargetY = snap[4]; camTargetZ = snap[5]
            pendingTeleport = null
        }

        if (pendingResetCamera) {
            cameraYawDeg = activeVehicle?.yawDeg ?: playerYawDeg
            cameraPitchDeg = if (cameraMode == CameraMode.TPS_FOLLOW) 13.5f else 36f
            cockpitLookYawOffset = 0f
            cockpitLookPitchOffset = 0f
            pendingResetCamera = false
        }

        // 2. Consume touch orbit deltas
        val dYaw: Float
        val dPitch: Float
        synchronized(orbitLock) {
            dYaw = pendingYawDelta
            dPitch = pendingPitchDelta
            pendingYawDelta = 0f
            pendingPitchDelta = 0f
        }
        if (activeVehicle != null && vehicleCameraMode == VehicleCameraMode.COCKPIT_INTERIOR) {
            // Clamped inside-cabin head glance while keeping view aligned inside windshield/side windows
            cockpitLookYawOffset = (cockpitLookYawOffset + dYaw * 0.72f).coerceIn(-52f, 52f)
            cockpitLookPitchOffset = (cockpitLookPitchOffset - dPitch * 0.55f).coerceIn(-12f, 16f)
        } else {
            cameraYawDeg = (cameraYawDeg + dYaw) % 360f
            val minPitch = if (cameraMode == CameraMode.TPS_FOLLOW) -10f else 18f
            val maxPitch = if (cameraMode == CameraMode.TPS_FOLLOW) 58f else 74f
            cameraPitchDeg = (cameraPitchDeg + dPitch).coerceIn(minPitch, maxPitch)
        }

        // 3. Always update the Fictional Ballistic Launch Simulation timer (even during cinematic camera)
        updateLaunchSimulation(dt, audioEngine)

        // 4. Branch cleanly by active gameplay mode: STATION vs VEHICLE vs ON-FOOT
        val curStation = activeStation
        val curVehicle = activeVehicle

        if (curStation != null) {
            updateStationMode(dt, worldTime, curStation, audioEngine)
        } else if (curVehicle != null) {
            updateVehicleDrivingMode(dt, curVehicle, staticColliders, doors, vehicleManager, audioEngine)
        } else {
            updateOnFootMode(
                dt = dt,
                worldTime = worldTime,
                staticColliders = staticColliders,
                doors = doors,
                floorZones = floorZones,
                stations = stations,
                vehicleManager = vehicleManager,
                npcManager = npcManager,
                audioEngine = audioEngine,
                isNightTime = isNightTime
            )
        }

        // 5. Smooth Camera Update (supports Multi-Stage Cinematic, Vehicle Cockpit, Vehicle Chase, TPS, Aerial)
        val desired = computeDesiredCamera(staticColliders, doors)
        val inCinematic = launchPhase.isCinematicActive
        val inCockpit = (activeVehicle != null && vehicleCameraMode == VehicleCameraMode.COCKPIT_INTERIOR)
        if (inCockpit || pendingSnapToGameplayCamera) {
            // Instant exact alignment in cockpit OR when restoring gameplay camera from Main Menu
            camPosX = desired[0]; camPosY = desired[1]; camPosZ = desired[2]
            camTargetX = desired[3]; camTargetY = desired[4]; camTargetZ = desired[5]
            pendingSnapToGameplayCamera = false
        } else {
            val camLerpPos = if (inCinematic) 3.4f else 11.5f
            val camLerpTgt = if (inCinematic) 5.2f else 14.0f
            val smoothPos = 1f - exp(-camLerpPos * dt)
            val smoothTgt = 1f - exp(-camLerpTgt * dt)
            camPosX += (desired[0] - camPosX) * smoothPos
            camPosY += (desired[1] - camPosY) * smoothPos
            camPosZ += (desired[2] - camPosZ) * smoothPos
            camTargetX += (desired[3] - camTargetX) * smoothTgt
            camTargetY += (desired[4] - camTargetY) * smoothTgt
            camTargetZ += (desired[5] - camTargetZ) * smoothTgt
        }
    }

    private fun updateStationMode(
        dt: Float,
        worldTime: Float,
        station: InteractiveStation,
        audioEngine: BaseAudioEngine?
    ) {
        currentInteractionPrompt = null
        currentSpeedNorm = 0f
        isFireHeld = false

        // Position operator cleanly at console seat or standing at maintenance bay
        playerX = station.seatX
        playerY = station.seatY
        playerZ = station.seatZ
        playerYawDeg = station.seatYawDeg

        // Handle Maintenance Repair Simulation progress
        if (pendingStartMaintRepair && station.stationType == StationType.VEHICLE_MAINTENANCE && !maintRepairActive) {
            maintRepairActive = true
            maintRepairProgress = 0f
            maintSoundTimer = 0f
            audioEngine?.playMaintenanceTool()
        }
        pendingStartMaintRepair = false

        if (maintRepairActive && station.stationType == StationType.VEHICLE_MAINTENANCE) {
            maintRepairProgress = (maintRepairProgress + dt * 0.24f).coerceAtMost(1f)
            maintSoundTimer += dt
            if (maintSoundTimer >= 0.95f) {
                maintSoundTimer = 0f
                audioEngine?.playMaintenanceTool()
            }
            val startCond = stationConditionMap[station.id] ?: 68
            if (maintRepairProgress >= 1f) {
                stationConditionMap[station.id] = 100
                maintRepairActive = false
                audioEngine?.playConsoleBeep()
            } else {
                stationConditionMap[station.id] = (startCond + (100 - startCond) * dt * 0.3f).toInt().coerceAtMost(99)
            }
        }

        // Handle Fictional Missile Launch Controls
        if (station.stationType == StationType.MISSILE_CONTROL_CONSOLE) {
            if (pendingArmLaunch && (launchPhase == LaunchSimPhase.IDLE || launchPhase == LaunchSimPhase.COMPLETE)) {
                launchPhase = LaunchSimPhase.ARMED
                audioEngine?.playConsoleBeep()
            }
            if (pendingStartLaunch && launchPhase == LaunchSimPhase.ARMED) {
                launchPhase = LaunchSimPhase.COUNTDOWN
                launchCountdownTimer = 5.0f
                lastCountdownBeepInt = 6
                launchRocketY = 0f
                launchFlightTime = 0f
                audioEngine?.playCountdownBeep(isFinal = false)
            }
            if (pendingCancelLaunch && (launchPhase == LaunchSimPhase.ARMED || launchPhase == LaunchSimPhase.COUNTDOWN)) {
                launchPhase = LaunchSimPhase.IDLE
                launchCountdownTimer = 0f
                audioEngine?.playConsoleBeep()
            }
        }
        pendingArmLaunch = false
        pendingStartLaunch = false
        pendingCancelLaunch = false

        // Pose operator smoothly at station
        when (station.stationType) {
            StationType.RADAR_CONSOLE, StationType.MISSILE_CONTROL_CONSOLE -> {
                animState = PlayerAnimState.OPERATING_CONSOLE
                HumanoidPose.setConsoleTyping(targetPlayerPose, worldTime, 0.35f)
            }
            StationType.VEHICLE_MAINTENANCE -> {
                animState = PlayerAnimState.MAINTENANCE_INSPECT
                if (maintRepairActive) {
                    HumanoidPose.setMaintenanceWork(targetPlayerPose, worldTime, 0.2f)
                } else {
                    HumanoidPose.setIdle(targetPlayerPose, worldTime, 0.2f, holdingWeapon = false)
                }
            }
            StationType.COMMAND_MEETING -> {
                animState = PlayerAnimState.SIT
                HumanoidPose.setSit(targetPlayerPose, worldTime, 0.1f, holdingWeapon = false)
            }
        }
        playerPose.blendTowards(targetPlayerPose, 1f - exp(-10f * dt))

        // Exit station cleanly when requested (prevent leaving mid-launch cinematic until complete or forced)
        if (pendingExitStation) {
            activeStation = null
            maintRepairActive = false
            if (launchPhase == LaunchSimPhase.ARMED || launchPhase == LaunchSimPhase.COUNTDOWN) {
                launchPhase = LaunchSimPhase.IDLE
            }
            playerX = savedBeforeStationX
            playerY = savedBeforeStationY
            playerZ = savedBeforeStationZ
            playerYawDeg = savedBeforeStationYaw
            posture = PlayerPosture.STANDING
            standUpTimer = 0.36f
            audioEngine?.playConsoleBeep()
            pendingExitStation = false
        }
    }

    private fun updateLaunchSimulation(dt: Float, audioEngine: BaseAudioEngine?) {
        when (launchPhase) {
            LaunchSimPhase.IDLE, LaunchSimPhase.ARMED, LaunchSimPhase.COMPLETE -> {
                launchCoverOpenDeg = (launchCoverOpenDeg - dt * 75f).coerceAtLeast(0f)
                launchCradleElevDeg = (launchCradleElevDeg - dt * 45f).coerceAtLeast(0f)
                launchSupportJackExtend01 = (launchSupportJackExtend01 - dt * 0.9f).coerceAtLeast(0f)
                launchSupportLiftY = launchSupportJackExtend01 * 0.38f
                launchMissileEmergenceY = 0f
                launchRocketY = 0f
                launchStageTimer = 0f
                activeMissileCompartmentIndex = if (isSingleCompartmentMode) selectedSingleCompartment else 1
            }
            LaunchSimPhase.COUNTDOWN -> {
                launchCountdownTimer -= dt
                val secInt = kotlin.math.ceil(launchCountdownTimer.toDouble()).toInt().coerceAtLeast(0)
                if (secInt < lastCountdownBeepInt && secInt > 0) {
                    lastCountdownBeepInt = secInt
                    audioEngine?.playCountdownBeep(isFinal = false)
                }
                if (launchCountdownTimer <= 0f) {
                    launchCountdownTimer = 0f
                    launchPhase = LaunchSimPhase.CAMERA_APPROACH
                    launchStageTimer = 0f
                    launchCradleElevDeg = 0f
                    launchCoverOpenDeg = 0f
                    launchSupportJackExtend01 = 0f
                    launchSupportLiftY = 0f
                    activeMissileCompartmentIndex = if (isSingleCompartmentMode) selectedSingleCompartment else 1
                    launchMissileEmergenceY = 1.4f
                    launchRocketY = 0f
                    launchFlightTime = 0f
                    launchSmokeAccum = 0f
                    audioEngine?.playCountdownBeep(isFinal = true)
                    audioEngine?.playCinematicServoHum()
                }
            }
            LaunchSimPhase.CAMERA_APPROACH -> {
                launchStageTimer += dt
                // Phase 10 + Update 11: Stylized hydraulic support arms & stabilizer jacks raise the rectangular module slightly
                val jackT = (launchStageTimer / 1.55f).coerceIn(0f, 1f)
                launchSupportJackExtend01 = jackT * jackT * (3f - 2f * jackT)
                launchSupportLiftY = launchSupportJackExtend01 * 0.38f
                if (launchStageTimer >= 1.75f) {
                    launchSupportJackExtend01 = 1f
                    launchSupportLiftY = 0.38f
                    launchPhase = LaunchSimPhase.VEHICLE_PRESENT
                    launchStageTimer = 0f
                    audioEngine?.playCinematicServoHum()
                }
            }
            LaunchSimPhase.VEHICLE_PRESENT -> {
                launchStageTimer += dt
                launchSupportJackExtend01 = 1f
                launchSupportLiftY = 0.38f
                val t = (launchStageTimer / 2.55f).coerceIn(0f, 1f)
                // Smoothstep ease-in-out: Rectangular 4-compartment module elevates 0° -> 90° on chosen Vehicle A or B
                val ease = t * t * (3f - 2f * t)
                launchCradleElevDeg = ease * 90f
                launchCoverOpenDeg = 0f
                launchMissileEmergenceY = 1.4f
                launchRocketY = 0f
                if (t >= 1f) {
                    launchCradleElevDeg = 90f
                    launchPhase = LaunchSimPhase.COVER_OPENING
                    launchStageTimer = 0f
                    audioEngine?.playCinematicServoHum()
                }
            }
            LaunchSimPhase.COVER_OPENING -> {
                launchStageTimer += dt
                launchSupportJackExtend01 = 1f
                launchSupportLiftY = 0.38f
                launchCradleElevDeg = 90f
                val t = (launchStageTimer / 1.35f).coerceIn(0f, 1f)
                val ease = t * t * (3f - 2f * t)
                // ONLY the active compartment's rectangular hatch swings open 0° -> 108°; the other 3 stay closed!
                launchCoverOpenDeg = ease * 108f
                launchMissileEmergenceY = 1.4f
                launchRocketY = 0f
                if (t >= 1f) {
                    launchCoverOpenDeg = 108f
                    launchPhase = LaunchSimPhase.MISSILE_EMERGING
                    launchStageTimer = 0f
                    launchSmokeAccum = 0f
                    audioEngine?.playNotificationChime()
                }
            }
            LaunchSimPhase.MISSILE_EMERGING -> {
                launchStageTimer += dt
                launchSupportJackExtend01 = 1f
                launchSupportLiftY = 0.38f
                launchCradleElevDeg = 90f
                launchCoverOpenDeg = 108f
                val t = (launchStageTimer / 2.15f).coerceIn(0f, 1f)
                val ease = t * t * (3f - 2f * t)
                launchMissileEmergenceY = 1.4f + ease * 11.95f
                launchRocketY = 0f
                launchSmokeAccum += dt
                if (launchSmokeAccum >= 0.14f) {
                    launchSmokeAccum = 0f
                    val mouthExhaustY = (LAUNCH_HINGE_Y + launchSupportLiftY + 12.85f).coerceAtMost(currentMissileNozzleWorldY() - 0.15f)
                    spawnTrailingExhaustPuff(
                        tailY = mouthExhaustY.coerceAtLeast(LAUNCH_HINGE_Y + 0.8f),
                        downwardSpeed = -1.6f,
                        baseScale = 0.52f,
                        maxLife = 1.10f,
                        isPadWash = true
                    )
                }
                if (t >= 1f) {
                    launchMissileEmergenceY = 13.35f
                    launchPhase = LaunchSimPhase.SEPARATE_PAUSE
                    launchStageTimer = 0f
                    launchSmokeAccum = 0f
                    audioEngine?.playNotificationChime()
                }
            }
            LaunchSimPhase.SEPARATE_PAUSE -> {
                launchStageTimer += dt
                launchSupportJackExtend01 = 1f
                launchSupportLiftY = 0.38f
                launchCradleElevDeg = 90f
                launchCoverOpenDeg = 108f
                launchMissileEmergenceY = 13.35f
                val riseT = (launchStageTimer / 0.85f).coerceIn(0f, 1f)
                val easeOut = 1f - (1f - riseT) * (1f - riseT)
                launchRocketY = easeOut * 1.8f
                launchSmokeAccum += dt
                if (launchSmokeAccum >= 0.085f) {
                    launchSmokeAccum = 0f
                    val tailY = (currentMissileNozzleWorldY() - 0.95f).coerceAtLeast(LAUNCH_HINGE_Y + 11.8f)
                    spawnTrailingExhaustPuff(
                        tailY = tailY,
                        downwardSpeed = -2.8f,
                        baseScale = 0.68f,
                        maxLife = 1.25f,
                        isPadWash = true
                    )
                }
                if (launchStageTimer >= 1.15f) {
                    launchPhase = LaunchSimPhase.ASCENT
                    launchStageTimer = 0f
                    launchFlightTime = 0f
                    launchSmokeAccum = 0f
                    audioEngine?.playLaunchRumble()
                }
            }
            LaunchSimPhase.ASCENT -> {
                launchStageTimer += dt
                launchFlightTime += dt
                launchSupportJackExtend01 = 1f
                launchSupportLiftY = 0.38f
                launchCradleElevDeg = 90f
                launchCoverOpenDeg = 108f
                launchMissileEmergenceY = 13.35f
                launchRocketY = 1.8f + 3.4f * launchFlightTime + 4.8f * launchFlightTime * launchFlightTime
                launchSmokeAccum += dt
                if (launchSmokeAccum >= 0.045f && launchFlightTime < 5.2f) {
                    launchSmokeAccum = 0f
                    val tailY = (currentMissileNozzleWorldY() - 1.45f).coerceAtLeast(LAUNCH_HINGE_Y + 12.2f)
                    spawnTrailingExhaustPuff(
                        tailY = tailY,
                        downwardSpeed = -5.6f,
                        baseScale = 0.82f,
                        maxLife = 1.75f,
                        isPadWash = false
                    )
                }
                // Multi-bay mode cycles sequentially 1..selectedMissileCompartmentCount;
                // Single-bay mode animates ONLY the selected compartment (1..4) and returns cleanly!
                val hasMoreBays = !isSingleCompartmentMode && activeMissileCompartmentIndex < selectedMissileCompartmentCount
                val flightThreshold = if (hasMoreBays) 2.65f else 5.8f
                if (launchFlightTime >= flightThreshold) {
                    if (hasMoreBays) {
                        activeMissileCompartmentIndex++
                        launchPhase = LaunchSimPhase.MISSILE_EMERGING
                        launchStageTimer = 0f
                        launchFlightTime = 0f
                        launchMissileEmergenceY = 1.4f
                        launchRocketY = 0f
                        launchSmokeAccum = 0f
                        audioEngine?.playNotificationChime()
                    } else {
                        launchPhase = LaunchSimPhase.RETURN
                        launchStageTimer = 0f
                    }
                }
            }
            LaunchSimPhase.RETURN -> {
                launchStageTimer += dt
                // Close cover (0..0.38), lower rectangular module back horizontal (0.32..0.80), retract hydraulic supports (0.72..1.0)
                val t = (launchStageTimer / 2.25f).coerceIn(0f, 1f)
                val capT = (t / 0.38f).coerceIn(0f, 1f)
                val elevT = ((t - 0.32f) / 0.48f).coerceIn(0f, 1f)
                val jackRetractT = ((t - 0.72f) / 0.28f).coerceIn(0f, 1f)
                launchCoverOpenDeg = (1f - capT) * 108f
                launchCradleElevDeg = (1f - elevT) * 90f
                launchSupportJackExtend01 = (1f - jackRetractT)
                launchSupportLiftY = launchSupportJackExtend01 * 0.38f
                if (t >= 1f) {
                    launchCoverOpenDeg = 0f
                    launchCradleElevDeg = 0f
                    launchSupportJackExtend01 = 0f
                    launchSupportLiftY = 0f
                    launchMissileEmergenceY = 0f
                    launchRocketY = 0f
                    activeMissileCompartmentIndex = if (isSingleCompartmentMode) selectedSingleCompartment else 1
                    launchPhase = LaunchSimPhase.COMPLETE
                }
            }
        }
    }

    /**
     * Phase 05 Corrected Missile Smoke Plume Emitter:
     * Spawns natural expanding exhaust puffs strictly BEHIND (below) the tail nozzle,
     * traveling opposite the ascent vector with subtle wind drift and zero circular orbiting.
     */
    internal fun spawnTrailingExhaustPuff(
        tailY: Float,
        downwardSpeed: Float,
        baseScale: Float,
        maxLife: Float,
        isPadWash: Boolean
    ) {
        smokeSeedCounter++
        // Deterministic pseudo-random jitter in [-1..+1] (no periodic circular orbit!)
        val h1 = sin(smokeSeedCounter * 12.9898f) * 43758.5453f
        val h2 = sin(smokeSeedCounter * 78.233f + 1.3f) * 43758.5453f
        val jx = ((h1 - kotlin.math.floor(h1)) * 2f - 1f)
        val jz = ((h2 - kotlin.math.floor(h2)) * 2f - 1f)

        val jitterRadius = if (isPadWash) 0.42f else 0.28f
        val windX = 0.58f + jx * 0.45f
        val windZ = if (isPadWash) (-0.85f + jz * 0.45f) else (0.22f + jz * 0.42f)

        val (bayOx, bayOz) = activeCompartmentLocalOffsetXZ()
        spawnVisualEffect(
            x = activeLaunchHingeX() + bayOx + jx * jitterRadius,
            y = tailY,
            z = LAUNCH_HINGE_Z + bayOz + jz * jitterRadius,
            vx = windX,
            vy = downwardSpeed * (0.88f + abs(jx) * 0.24f),
            vz = windZ,
            scale = baseScale * (0.86f + abs(jz) * 0.28f),
            maxLife = maxLife,
            isSmoke = true
        )
    }

    private fun updateVehicleDrivingMode(
        dt: Float,
        vehicle: DrivableVehicle,
        staticColliders: List<AABB>,
        doors: List<InteractiveDoor>,
        vehicleManager: DrivableVehicleManager,
        audioEngine: BaseAudioEngine?
    ) {
        currentInteractionPrompt = null
        insideBuildingName = null
        isFireHeld = false

        if (pendingToggleHeadlights) {
            vehicle.headlightsOn = !vehicle.headlightsOn
            audioEngine?.playConsoleBeep()
            pendingToggleHeadlights = false
        }
        if (pendingToggleLeftTurn) {
            vehicle.toggleLeftTurnSignal()
            audioEngine?.playConsoleBeep()
            pendingToggleLeftTurn = false
        }
        if (pendingToggleRightTurn) {
            vehicle.toggleRightTurnSignal()
            audioEngine?.playConsoleBeep()
            pendingToggleRightTurn = false
        }
        if (pendingToggleVehicleCamera) {
            vehicleCameraMode = if (vehicleCameraMode == VehicleCameraMode.TPS_CHASE) {
                VehicleCameraMode.COCKPIT_INTERIOR
            } else {
                VehicleCameraMode.TPS_CHASE
            }
            cockpitLookYawOffset = 0f
            cockpitLookPitchOffset = 0f
            cameraYawDeg = vehicle.yawDeg
            cameraPitchDeg = 15.5f
            audioEngine?.playConsoleBeep()
            pendingToggleVehicleCamera = false
        }

        // Phase 09: Process adjustable 3D driver seat movements (clamped safely & persisted per vehicle!)
        val dSeatFore: Float
        val dSeatHeight: Float
        synchronized(orbitLock) {
            dSeatFore = pendingSeatDeltaFore
            dSeatHeight = pendingSeatDeltaHeight
            pendingSeatDeltaFore = 0f
            pendingSeatDeltaHeight = 0f
        }
        if (pendingSeatReset) {
            vehicle.applySeatAdjustment(SeatAdjustment(0f, 0f))
            onSeatOffsetSaved?.invoke(vehicle.id, vehicle.currentSeatAdjustment())
            audioEngine?.playConsoleBeep()
            pendingSeatReset = false
        } else if (abs(dSeatFore) > 0.0001f || abs(dSeatHeight) > 0.0001f) {
            vehicle.adjustDriverSeat(dSeatFore, dSeatHeight)
            onSeatOffsetSaved?.invoke(vehicle.id, vehicle.currentSeatAdjustment())
            audioEngine?.playConsoleBeep()
        }

        // Gently recenter cockpit head-look when driving forward
        if (vehicleCameraMode == VehicleCameraMode.COCKPIT_INTERIOR && abs(vehicle.speedMps) > 2.5f) {
            cockpitLookYawOffset *= exp(-1.6f * dt)
            cockpitLookPitchOffset *= exp(-1.6f * dt)
        }

        // Update vehicle physics & wheel animation
        vehicle.updatePhysics(
            dt = dt,
            throttleInput = vehThrottle,
            brakeInput = vehBrake,
            reverseInput = vehReverse,
            steerInput = vehSteer,
            staticColliders = staticColliders,
            doors = doors,
            otherVehicles = vehicleManager.vehicles
        )

        // Sync player body strictly INSIDE calibrated vehicle driver cabin (zero roof/door clipping, zero throttle jerk!)
        val (seatX, seatY, seatZ) = vehicle.driverBodyWorldPos()
        playerX = seatX
        playerY = seatY
        playerZ = seatZ
        playerYawDeg = vehicle.yawDeg
        currentSpeedNorm = (abs(vehicle.speedMps) / vehicle.category.maxForwardSpeed).coerceIn(0f, 1f)

        // Gently auto-align follow camera behind vehicle when moving (user can still drag-orbit freely)
        if (vehicleCameraMode == VehicleCameraMode.TPS_CHASE && abs(vehicle.speedMps) > 1.2f) {
            val followTargetYaw = if (vehicle.speedMps >= 0f) vehicle.yawDeg else (vehicle.yawDeg + 180f) % 360f
            cameraYawDeg = lerpAngleDeg(cameraYawDeg, followTargetYaw, 1f - exp(-2.2f * dt))
        }

        // Seated driving animation with arms rotating smoothly with steering angle
        if (vehicleTransTimer > 0f) {
            vehicleTransTimer = (vehicleTransTimer - dt).coerceAtLeast(0f)
            animState = PlayerAnimState.VEHICLE_TRANSITION
            HumanoidPose.setVehicleTransition(targetPlayerPose, 1f - vehicleTransTimer / 0.35f)
        } else {
            animState = PlayerAnimState.DRIVING
            HumanoidPose.setSeatedDriving(targetPlayerPose, vehicle.steerAngleDeg)
        }
        playerPose.blendTowards(targetPlayerPose, 1f - exp(-12f * dt))

        // Engine & air-brake audio feedback
        val brakingHard = vehicle.isBraking && abs(vehicle.speedMps) > 4.2f
        if (brakingHard && !wasBrakingHardLastFrame) {
            audioEngine?.playVehicleBrakeHiss()
        }
        wasBrakingHardLastFrame = brakingHard
        audioEngine?.setVehicleEngineState(
            active = true,
            speedNorm = currentSpeedNorm,
            throttle = (vehicle.smoothThrottle + vehReverse * 0.7f + if (vehicle.category.isTracked && abs(vehSteer) > 0.1f) 0.22f else 0f).coerceIn(0f, 1f)
        )

        // Exit vehicle cleanly (always resets driving view default to TPS_CHASE)
        if (pendingExitVehicle) {
            val (exitX, exitZ) = vehicle.computeSafeExitPosition(staticColliders, doors)
            vehicle.isOccupied = false
            activeVehicle = null
            vehicleCameraMode = VehicleCameraMode.TPS_CHASE
            cockpitLookYawOffset = 0f
            cockpitLookPitchOffset = 0f
            vehThrottle = 0f; vehBrake = 0f; vehReverse = 0f; vehSteer = 0f
            playerX = exitX
            playerY = 0f
            playerZ = exitZ
            posture = PlayerPosture.STANDING
            isGrounded = true
            verticalVelocity = 0f
            vehicleTransTimer = 0.34f
            audioEngine?.setVehicleEngineState(active = false, speedNorm = 0f, throttle = 0f)
            audioEngine?.playVehicleEnterExit()
            pendingExitVehicle = false
        }
    }

    private fun updateOnFootMode(
        dt: Float,
        worldTime: Float,
        staticColliders: List<AABB>,
        doors: List<InteractiveDoor>,
        floorZones: List<EnterableFloorZone>,
        stations: List<InteractiveStation>,
        vehicleManager: DrivableVehicleManager,
        npcManager: NpcSoldierManager,
        audioEngine: BaseAudioEngine?,
        isNightTime: Boolean = false
    ) {
        audioEngine?.setVehicleEngineState(active = false, speedNorm = 0f, throttle = 0f)

        // Decay transient animation timers
        if (landingTimer > 0f) landingTimer = (landingTimer - dt).coerceAtLeast(0f)
        if (standUpTimer > 0f) standUpTimer = (standUpTimer - dt).coerceAtLeast(0f)
        if (doorReachTimer > 0f) doorReachTimer = (doorReachTimer - dt).coerceAtLeast(0f)
        if (vehicleTransTimer > 0f) vehicleTransTimer = (vehicleTransTimer - dt).coerceAtLeast(0f)
        if (saluteTimer > 0f) saluteTimer = (saluteTimer - dt).coerceAtLeast(0f)
        if (commanderInspectTimer > 0f) commanderInspectTimer = (commanderInspectTimer - dt).coerceAtLeast(0f)
        if (stairClimbHoldTimer > 0f) stairClimbHoldTimer = (stairClimbHoldTimer - dt).coerceAtLeast(0f)
        if (muzzleFlashTimer > 0f) muzzleFlashTimer = (muzzleFlashTimer - dt).coerceAtLeast(0f)
        if (fireCooldown > 0f) fireCooldown = (fireCooldown - dt).coerceAtLeast(0f)
        recoilKick *= exp(-18f * dt)
        if (pendingPlayerSalute) {
            saluteTimer = 1.45f
            if (hypot(joyX, joyY) < 0.25f) {
                currentSpeedNorm = 0f
                posture = PlayerPosture.STANDING
                isAiming = false
                isSprinting = false
            }
            audioEngine?.playSaluteSnap()
            pendingPlayerSalute = false
        }
        if (pendingCommanderInspect) {
            commanderInspectTimer = 1.85f
            if (hypot(joyX, joyY) < 0.25f) {
                currentSpeedNorm = 0f
                posture = PlayerPosture.STANDING
                isAiming = false
                isSprinting = false
            }
            pendingCommanderInspect = false
        }

        // 1. Discrete posture & weapon toggles
        if (pendingToggleWeapon) {
            isWeaponEquipped = !isWeaponEquipped
            if (!isWeaponEquipped) {
                isAiming = false
                isReloading = false
                isFireHeld = false
            }
            audioEngine?.playWeaponToggle()
            pendingToggleWeapon = false
        }

        if (pendingToggleAim) {
            if (isWeaponEquipped && !isReloading) {
                isAiming = !isAiming
                if (isAiming) {
                    isSprinting = false
                    if (posture == PlayerPosture.SITTING) posture = PlayerPosture.STANDING
                }
            }
            pendingToggleAim = false
        }

        if (pendingReload) {
            if (isWeaponEquipped && !isReloading && ammoInMag < 30 && ammoReserve > 0) {
                isReloading = true
                isAiming = false
                reloadTimer = 1.65f
                audioEngine?.playWeaponReload()
            }
            pendingReload = false
        }

        if (isReloading) {
            reloadTimer -= dt
            if (reloadTimer <= 0f) {
                val needed = 30 - ammoInMag
                val taken = needed.coerceAtMost(ammoReserve)
                ammoInMag += taken
                ammoReserve -= taken
                isReloading = false
            }
        }

        // Fictional Weapon Firing (usable standing, walking, running, crouching, or aiming)
        if (isWeaponEquipped && !isReloading && (isFireHeld || pendingSingleShot) && fireCooldown <= 0f) {
            pendingSingleShot = false
            if (ammoInMag > 0) {
                ammoInMag--
                fireCooldown = 0.145f
                muzzleFlashTimer = 0.055f
                recoilKick = 1.0f
                if (posture == PlayerPosture.SITTING) posture = PlayerPosture.STANDING
                // Align operator toward camera look direction when firing
                playerYawDeg = lerpAngleDeg(playerYawDeg, cameraYawDeg, 0.75f)
                audioEngine?.playWeaponShot()
                spawnWeaponRaycastImpact(staticColliders)
                if (ammoInMag == 0 && ammoReserve > 0) {
                    // Auto-start reload smoothly when magazine empties
                    isReloading = true
                    isAiming = false
                    reloadTimer = 1.65f
                    audioEngine?.playWeaponReload()
                }
            } else if (ammoReserve > 0) {
                isReloading = true
                isAiming = false
                reloadTimer = 1.65f
                audioEngine?.playWeaponReload()
            } else {
                // Infinite game simulation replenishment on empty reserve
                ammoReserve = 120
                isReloading = true
                reloadTimer = 1.65f
                audioEngine?.playWeaponReload()
            }
        } else {
            pendingSingleShot = false
        }

        if (pendingToggleCrouch) {
            posture = if (posture == PlayerPosture.CROUCHING) PlayerPosture.STANDING else PlayerPosture.CROUCHING
            if (posture == PlayerPosture.CROUCHING) isSprinting = false
            pendingToggleCrouch = false
        }

        if (pendingToggleSit) {
            if (posture == PlayerPosture.SITTING) {
                posture = PlayerPosture.STANDING
                standUpTimer = 0.36f
            } else {
                posture = PlayerPosture.SITTING
                isSprinting = false
                isAiming = false
            }
            pendingToggleSit = false
        }

        if (pendingJump) {
            if (posture == PlayerPosture.SITTING) {
                posture = PlayerPosture.STANDING
                standUpTimer = 0.36f
            } else if (isGrounded && cameraMode == CameraMode.TPS_FOLLOW) {
                posture = PlayerPosture.STANDING
                isAiming = false
                verticalVelocity = 6.7f
                isGrounded = false
                audioEngine?.playJump()
            }
            pendingJump = false
        }

        // 2. Camera-relative horizontal movement
        previousYawDeg = playerYawDeg
        val inputMag = hypot(joyX, joyY).coerceAtMost(1f)
        if (inputMag > 0.05f) {
            if (inputMag > 0.20f) {
                commanderInspectTimer = 0f
                saluteTimer = 0f
            }
            if (posture == PlayerPosture.SITTING) {
                posture = PlayerPosture.STANDING
                standUpTimer = 0.25f
            }

            val yawRad = cameraYawDeg * (PI / 180.0)
            val fwdX = sin(yawRad).toFloat()
            val fwdZ = cos(yawRad).toFloat()
            val rightX = -fwdZ
            val rightZ = fwdX

            val moveDirX = fwdX * joyY + rightX * joyX
            val moveDirZ = fwdZ * joyY + rightZ * joyX
            val len = hypot(moveDirX, moveDirZ).coerceAtLeast(1e-4f)
            val nx = moveDirX / len
            val nz = moveDirZ / len

            val baseSpeed = when {
                cameraMode == CameraMode.AERIAL_RECON -> 24.0f
                isAiming -> if (posture == PlayerPosture.CROUCHING) 2.2f else 3.2f
                posture == PlayerPosture.CROUCHING -> 2.85f
                isSprinting -> 10.6f
                inputMag > 0.78f -> 6.4f // Fast run when pushing thumbstick fully
                else -> 4.3f             // Natural walking pace
            }
            val speed = baseSpeed * inputMag
            val rawNextX = playerX + nx * speed * dt
            val rawNextZ = playerZ + nz * speed * dt
            // Update 12: Expand walkable bounds seamlessly across Base, East Airfield, and all 3 connected towns
            var nextX = rawNextX.coerceIn(com.example.world.WorldExpansionTownsBuilder.WORLD_MIN_X, com.example.world.WorldExpansionTownsBuilder.WORLD_MAX_X)
            var nextZ = rawNextZ.coerceIn(com.example.world.WorldExpansionTownsBuilder.WORLD_MIN_Z, com.example.world.WorldExpansionTownsBuilder.WORLD_MAX_Z)

            // Smooth AABB collision sliding against static walls, closed doors, AND parked drivable vehicles
            val playerRadius = 0.50f
            for (iter in 0 until 3) {
                for (box in staticColliders) {
                    if (box.maxY < 0.35f) continue
                    if (playerY > box.maxY - 0.12f) continue
                    if (playerY + 1.75f < box.minY) continue
                    if (box.pushOutCircleXZ(nextX, nextZ, playerRadius, pushScratch)) {
                        nextX = pushScratch[0]
                        nextZ = pushScratch[1]
                    }
                }
                for (door in doors) {
                    if (!door.blocksMovement()) continue
                    if (door.closedCollider.pushOutCircleXZ(nextX, nextZ, playerRadius, pushScratch)) {
                        nextX = pushScratch[0]
                        nextZ = pushScratch[1]
                    }
                }
                for (veh in vehicleManager.vehicles) {
                    if (veh.worldColliderAabb().pushOutCircleXZ(nextX, nextZ, playerRadius, pushScratch)) {
                        nextX = pushScratch[0]
                        nextZ = pushScratch[1]
                    }
                }
            }
            val prevX = playerX
            val prevZ = playerZ
            playerX = nextX
            playerZ = nextZ

            // Update 14 Part 3 §6: Detect smooth backward stepping (slow back-step or aiming reverse)
            // and tie walkCyclePhase directly to actual ground displacement so feet NEVER slide on walls or stops!
            val actualStepDist = hypot(playerX - prevX, playerZ - prevZ)
            val actualSpeedMps = if (dt > 0.0005f) actualStepDist / dt else 0f
            val moveRatio = (actualSpeedMps / speed.coerceAtLeast(0.5f)).coerceIn(0f, 1.15f)
            val backwardRequested = posture == PlayerPosture.STANDING &&
                !isSprinting &&
                joyY < -0.22f &&
                abs(joyY) > abs(joyX) * 1.15f &&
                (isAiming || inputMag < 0.58f)
            isWalkingBackward = backwardRequested && actualSpeedMps > 0.25f

            // Face camera direction while aiming or stepping backward; otherwise face movement heading smoothly
            val targetYaw = if (isAiming || isWalkingBackward) {
                cameraYawDeg
            } else {
                (atan2(nx.toDouble(), nz.toDouble()) * 180.0 / PI).toFloat()
            }
            playerYawDeg = lerpAngleDeg(playerYawDeg, targetYaw, 1f - exp(-12f * dt))

            val targetNorm = when {
                actualSpeedMps < 0.12f -> 0f
                posture == PlayerPosture.CROUCHING -> (inputMag * moveRatio * 0.52f).coerceIn(0f, 0.55f)
                isSprinting -> (inputMag * moveRatio).coerceIn(0f, 1f)
                isWalkingBackward -> (inputMag * moveRatio * 0.58f).coerceIn(0f, 0.62f)
                else -> (inputMag * moveRatio * 0.72f).coerceIn(0f, 0.85f)
            }
            currentSpeedNorm += (targetNorm - currentSpeedNorm) * (1f - exp(-12f * dt))

            // Stride-locked phase advancement: exact radians per meter walked (prevents foot skating)
            val strideRadiansPerMeter = when {
                posture == PlayerPosture.CROUCHING -> 2.05f
                isSprinting -> 1.15f
                isWalkingBackward -> 1.95f
                inputMag > 0.78f -> 1.42f
                else -> 1.68f
            }
            walkCyclePhase += actualStepDist * strideRadiansPerMeter

            val halfCycle = (walkCyclePhase / PI.toFloat()).toInt()
            if (isGrounded && cameraMode == CameraMode.TPS_FOLLOW && actualSpeedMps > 0.4f && halfCycle != lastFootstepHalfCycle) {
                lastFootstepHalfCycle = halfCycle
                audioEngine?.playFootstep(
                    isSprint = isSprinting && posture == PlayerPosture.STANDING,
                    isCrouch = posture == PlayerPosture.CROUCHING,
                    isIndoors = insideBuildingName != null
                )
            }
        } else {
            isWalkingBackward = false
            currentSpeedNorm += (0f - currentSpeedNorm) * (1f - exp(-12.5f * dt))
            if (currentSpeedNorm < 0.015f) currentSpeedNorm = 0f
            // Smooth stationary turn-in-place when aiming
            if (isAiming) {
                playerYawDeg = lerpAngleDeg(playerYawDeg, cameraYawDeg, 1f - exp(-11f * dt))
            }
        }

        // Track angular turn velocity for turn-in-place & running turn lean
        var yawDiff = ((playerYawDeg - previousYawDeg + 540f) % 360f) - 180f
        if (yawDiff < -180f) yawDiff += 360f
        val instantTurnRate = if (dt > 0.001f) yawDiff / dt else 0f
        lastTurnRateDeg += (instantTurnRate - lastTurnRateDeg) * (1f - exp(-10f * dt))

        // 3. Floor / Interior Stair / Parade Platform Elevation & Vertical Jump Physics
        val groundY = sampleFloorY(playerX, playerZ, floorZones, playerY)
        val groundDelta = groundY - prevGroundY
        if (isGrounded && currentSpeedNorm > 0.08f && abs(groundDelta) > 0.008f) {
            stairClimbHoldTimer = 0.22f
            lastClimbAscending = groundDelta > 0f
        }
        prevGroundY = groundY
        insideBuildingName = findCurrentBuildingName(playerX, playerZ, floorZones)
        onParadePlatform = isStandingOnParadePlatform(playerX, playerZ, floorZones)

        if (isGrounded) {
            if (playerY > groundY + 0.42f) {
                isGrounded = false
            } else {
                playerY += (groundY - playerY) * (1f - exp(-22f * dt))
                if (abs(playerY - groundY) < 0.005f) playerY = groundY
            }
        } else {
            verticalVelocity -= 18.5f * dt
            playerY += verticalVelocity * dt
            if (playerY <= groundY) {
                playerY = groundY
                verticalVelocity = 0f
                isGrounded = true
                landingTimer = 0.24f // Trigger cushioned landing compression animation
                audioEngine?.playLand()
            }
        }

        // 4. Unified Context-Sensitive Interaction Detection
        // Priority: Nearest Interactive Station (within 3.4m) > Nearest Door (within 3.9m) > Nearest Vehicle (within 4.6m) > Nearest Soldier
        var nearestStation: InteractiveStation? = null
        var bestStationDist = 3.4f
        for (st in stations) {
            val d = st.distanceTo(playerX, playerZ)
            if (d < bestStationDist && abs(playerY - st.seatY) < 1.8f) {
                bestStationDist = d
                nearestStation = st
            }
        }

        var nearestDoor: InteractiveDoor? = null
        var bestDoorDist = 3.9f
        for (door in doors) {
            val d = door.distanceTo(playerX, playerZ)
            if (d < bestDoorDist) {
                bestDoorDist = d
                nearestDoor = door
            }
        }

        val nearestVehicle = if (nearestStation == null && nearestDoor == null && insideBuildingName == null) {
            vehicleManager.findNearestEnterableVehicle(playerX, playerZ)
        } else null

        val nearestNpc = if (nearestStation == null && nearestDoor == null && nearestVehicle == null) {
            npcManager.findNearestGreetingNpc(playerX, playerZ)
        } else null

        currentInteractionPrompt = when {
            nearestStation != null -> {
                val iType = when (nearestStation.stationType) {
                    StationType.RADAR_CONSOLE -> InteractionType.RADAR_CONSOLE
                    StationType.MISSILE_CONTROL_CONSOLE -> InteractionType.MISSILE_CONSOLE
                    StationType.VEHICLE_MAINTENANCE -> InteractionType.MAINTENANCE_BAY
                    StationType.COMMAND_MEETING -> InteractionType.COMMAND_MEETING
                }
                val verb = when (nearestStation.stationType) {
                    StationType.VEHICLE_MAINTENANCE -> "INSPECT"
                    StationType.COMMAND_MEETING -> "SIT"
                    else -> "OPERATE"
                }
                InteractionPrompt(
                    label = "$verb · ${nearestStation.label}",
                    type = iType,
                    targetId = nearestStation.id
                )
            }
            nearestDoor != null -> InteractionPrompt(
                label = if (nearestDoor.isOpen) "CLOSE · ${nearestDoor.buildingLabel}" else "OPEN · ${nearestDoor.buildingLabel}",
                type = InteractionType.DOOR,
                isDoorOpen = nearestDoor.isOpen,
                targetId = nearestDoor.id
            )
            nearestVehicle != null -> InteractionPrompt(
                label = "DRIVE · ${nearestVehicle.category.displayName}",
                type = InteractionType.VEHICLE_ENTER,
                targetId = nearestVehicle.id
            )
            nearestNpc != null -> InteractionPrompt(
                label = "GREET · ${nearestNpc.displayName.substringBefore(" (")}",
                type = InteractionType.NPC_GREET,
                targetId = nearestNpc.id
            )
            else -> null
        }

        if (pendingInteract) {
            when {
                nearestStation != null -> {
                    savedBeforeStationX = playerX
                    savedBeforeStationY = playerY
                    savedBeforeStationZ = playerZ
                    savedBeforeStationYaw = playerYawDeg
                    activeStation = nearestStation
                    isAiming = false
                    isReloading = false
                    isFireHeld = false
                    audioEngine?.playConsoleBeep()
                }
                nearestDoor != null -> {
                    nearestDoor.toggleManual()
                    doorReachTimer = 0.38f
                    audioEngine?.playDoorToggle(nearestDoor.isOpen)
                }
                nearestVehicle != null -> {
                    activeVehicle = nearestVehicle
                    nearestVehicle.isOccupied = true
                    // Default camera when entering any vehicle is ALWAYS third-person chase
                    vehicleCameraMode = VehicleCameraMode.TPS_CHASE
                    cockpitLookYawOffset = 0f
                    cockpitLookPitchOffset = 0f
                    // Automatically switch headlights ON when entering a vehicle at night (still toggleable!)
                    if (isNightTime) nearestVehicle.headlightsOn = true
                    isAiming = false
                    isReloading = false
                    isFireHeld = false
                    isSprinting = false
                    vehicleTransTimer = 0.35f
                    cameraYawDeg = nearestVehicle.yawDeg
                    cameraPitchDeg = 15.5f
                    audioEngine?.playVehicleEnterExit()
                }
                nearestNpc != null -> {
                    nearestNpc.triggerManualGreeting()
                    saluteTimer = 1.25f
                    npcManager.lastSaluteEventText = nearestNpc.greetingLine
                    npcManager.lastSaluteTimestamp = worldTime
                    audioEngine?.playSaluteSnap()
                }
            }
            pendingInteract = false
        }

        // 5. Phase 03 + Update 11 Player Animation State Machine & Smooth Pose Blending
        val turnLean = (lastTurnRateDeg * 0.14f).coerceIn(-18f, 18f)
        when {
            !isGrounded -> {
                animState = PlayerAnimState.JUMP
                HumanoidPose.setJump(targetPlayerPose, verticalVelocity, isWeaponEquipped)
            }
            vehicleTransTimer > 0f -> {
                animState = PlayerAnimState.VEHICLE_TRANSITION
                HumanoidPose.setVehicleTransition(targetPlayerPose, 1f - vehicleTransTimer / 0.34f)
            }
            landingTimer > 0f && currentSpeedNorm < 0.25f -> {
                animState = PlayerAnimState.LANDING
                HumanoidPose.setLandingImpact(targetPlayerPose, 1f - landingTimer / 0.24f, isWeaponEquipped)
            }
            standUpTimer > 0f -> {
                animState = PlayerAnimState.STAND_UP
                HumanoidPose.setStandUp(targetPlayerPose, 1f - standUpTimer / 0.36f, isWeaponEquipped)
            }
            saluteTimer > 0f && currentSpeedNorm < 0.22f && posture == PlayerPosture.STANDING -> {
                animState = PlayerAnimState.SALUTING
                HumanoidPose.setSalute(targetPlayerPose)
            }
            commanderInspectTimer > 0f && currentSpeedNorm < 0.22f && posture == PlayerPosture.STANDING -> {
                animState = PlayerAnimState.COMMANDER_INSPECT
                HumanoidPose.setCommanderInspect(targetPlayerPose, worldTime)
            }
            isReloading -> {
                animState = PlayerAnimState.RELOADING
                HumanoidPose.setWeaponReload(targetPlayerPose, 1f - (reloadTimer / 1.65f), posture == PlayerPosture.CROUCHING)
            }
            isAiming && isWeaponEquipped -> {
                animState = PlayerAnimState.AIMING
                HumanoidPose.setAimingWeapon(
                    out = targetPlayerPose,
                    phase = walkCyclePhase,
                    speedNorm = currentSpeedNorm,
                    isCrouching = posture == PlayerPosture.CROUCHING
                )
            }
            posture == PlayerPosture.SITTING -> {
                animState = PlayerAnimState.SIT
                HumanoidPose.setSit(targetPlayerPose, worldTime, 0.25f, isWeaponEquipped)
            }
            currentSpeedNorm > 0.06f && stairClimbHoldTimer > 0f && posture == PlayerPosture.STANDING -> {
                animState = PlayerAnimState.CLIMBING_STAIRS
                HumanoidPose.setStairClimb(
                    out = targetPlayerPose,
                    phase = walkCyclePhase,
                    speedNorm = currentSpeedNorm,
                    ascending = lastClimbAscending,
                    holdingWeapon = isWeaponEquipped
                )
            }
            currentSpeedNorm > 0.06f && isWalkingBackward && posture == PlayerPosture.STANDING -> {
                animState = PlayerAnimState.WALK_BACKWARD
                HumanoidPose.setBackwardWalk(
                    out = targetPlayerPose,
                    phase = walkCyclePhase,
                    speedNorm = currentSpeedNorm,
                    holdingWeapon = isWeaponEquipped
                )
            }
            currentSpeedNorm > 0.06f -> {
                val fastRun = !isSprinting && posture == PlayerPosture.STANDING && inputMag > 0.78f
                animState = when {
                    posture == PlayerPosture.CROUCHING -> PlayerAnimState.CROUCH_WALK
                    isSprinting -> PlayerAnimState.SPRINT
                    fastRun -> PlayerAnimState.RUN
                    else -> PlayerAnimState.WALK
                }
                HumanoidPose.setLocomotion(
                    out = targetPlayerPose,
                    phase = walkCyclePhase,
                    speedNorm = currentSpeedNorm,
                    isSprinting = isSprinting && posture == PlayerPosture.STANDING,
                    isCrouching = posture == PlayerPosture.CROUCHING,
                    holdingWeapon = isWeaponEquipped,
                    isFastRun = fastRun,
                    turnLeanDeg = turnLean
                )
            }
            posture == PlayerPosture.CROUCHING -> {
                animState = PlayerAnimState.CROUCH_IDLE
                HumanoidPose.setLocomotion(
                    out = targetPlayerPose,
                    phase = 0f,
                    speedNorm = 0f,
                    isSprinting = false,
                    isCrouching = true,
                    holdingWeapon = isWeaponEquipped
                )
            }
            abs(lastTurnRateDeg) > 35f -> {
                animState = PlayerAnimState.TURN_IN_PLACE
                HumanoidPose.setTurnInPlace(targetPlayerPose, lastTurnRateDeg, worldTime, isWeaponEquipped)
            }
            else -> {
                animState = PlayerAnimState.IDLE
                HumanoidPose.setIdle(targetPlayerPose, worldTime, 0.1f, isWeaponEquipped)
            }
        }

        // Apply crisp IK overlays (door reach & weapon recoil kick)
        if (doorReachTimer > 0f) {
            animState = PlayerAnimState.INTERACT_DOOR
            HumanoidPose.applyDoorInteractReach(targetPlayerPose, 1f - doorReachTimer / 0.38f)
        }
        if (recoilKick > 0.02f) {
            HumanoidPose.applyRecoilOverlay(targetPlayerPose, recoilKick)
        }

        playerPose.blendTowards(targetPlayerPose, 1f - exp(-12.5f * dt))
    }

    private fun spawnWeaponRaycastImpact(staticColliders: List<AABB>) {
        val yawRad = cameraYawDeg * (PI / 180.0)
        val pitchRad = (-cameraPitchDeg + 6f) * (PI / 180.0)
        val dirX = (sin(yawRad) * cos(pitchRad)).toFloat()
        val dirY = sin(pitchRad).toFloat()
        val dirZ = (cos(yawRad) * cos(pitchRad)).toFloat()
        val originX = playerX
        val originY = playerY + (if (posture == PlayerPosture.CROUCHING) 1.05f else 1.40f)
        val originZ = playerZ
        val maxRange = 65f

        var bestT = 1.0f
        for (box in staticColliders) {
            val t = box.rayIntersectSegment(originX, originY, originZ, dirX * maxRange, dirY * maxRange, dirZ * maxRange, pad = 0.05f)
            if (t < bestT) bestT = t
        }
        // Check ground plane intersection too
        if (dirY < -0.02f) {
            val tGround = (-originY) / (dirY * maxRange)
            if (tGround in 0.01f..bestT) bestT = tGround
        }

        if (bestT < 0.99f) {
            val hx = originX + dirX * maxRange * bestT
            val hy = (originY + dirY * maxRange * bestT).coerceAtLeast(0.08f)
            val hz = originZ + dirZ * maxRange * bestT
            // Spawn 3 subtle visual spark/dust puffs at impact point
            for (k in 0 until 3) {
                val ang = k * 2.1f + hx
                spawnVisualEffect(
                    x = hx, y = hy, z = hz,
                    vx = cos(ang) * 1.8f,
                    vy = 1.6f + k * 0.5f,
                    vz = sin(ang) * 1.8f,
                    scale = 0.16f + k * 0.04f,
                    maxLife = 0.28f,
                    isSmoke = (k == 2)
                )
            }
        }
    }

    private fun spawnVisualEffect(
        x: Float, y: Float, z: Float,
        vx: Float, vy: Float, vz: Float,
        scale: Float, maxLife: Float, isSmoke: Boolean
    ) {
        val p = visualEffects[fxCursor]
        fxCursor = (fxCursor + 1) % visualEffects.size
        p.x = x; p.y = y; p.z = z
        p.vx = vx; p.vy = vy; p.vz = vz
        p.scale = scale
        p.life = maxLife
        p.maxLife = maxLife
        p.isSmoke = isSmoke
    }

    private fun updateVisualEffects(dt: Float) {
        for (p in visualEffects) {
            if (p.life <= 0f) continue
            p.life = (p.life - dt).coerceAtLeast(0f)
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            if (p.isSmoke) {
                // Smooth natural expansion & aerodynamic deceleration so trailing plume billows & fades cleanly
                p.scale += dt * 1.45f
                val airDrag = exp(-1.85f * dt)
                p.vx *= airDrag
                p.vy *= exp(-1.65f * dt)
                p.vz *= airDrag
                // Prevent ground-level pad exhaust from sinking below concrete apron
                if (p.y < 0.45f) {
                    p.y = 0.45f
                    p.vy = 0.25f
                }
            } else {
                p.vy -= 9.5f * dt
            }
        }
    }

    private fun sampleFloorY(
        px: Float,
        pz: Float,
        floorZones: List<EnterableFloorZone>,
        currentY: Float = 0f
    ): Float {
        var best = 0f
        val maxStepUpY = currentY + 1.15f
        for (zone in floorZones) {
            val y = zone.sampleGroundY(px, pz)
            if (y > best && y <= maxStepUpY) best = y
        }
        return best
    }

    private fun findCurrentBuildingName(px: Float, pz: Float, floorZones: List<EnterableFloorZone>): String? {
        for (zone in floorZones) {
            if (zone.isOutdoorPlatform) continue
            if (zone.sampleGroundY(px, pz) >= zone.floorY - 0.04f) {
                return zone.buildingName
            }
        }
        return null
    }

    private fun isStandingOnParadePlatform(px: Float, pz: Float, floorZones: List<EnterableFloorZone>): Boolean {
        for (zone in floorZones) {
            if (zone.isOutdoorPlatform && zone.buildingName == "PARADE PLATFORM" &&
                zone.sampleGroundY(px, pz) >= zone.floorY - 0.08f
            ) {
                return true
            }
        }
        return false
    }

    private fun computeDesiredCamera(staticColliders: List<AABB>, doors: List<InteractiveDoor>): FloatArray {
        // 1. Multi-Stage Cinematic External Camera tracking whichever Vehicle (Pad 01 A @ X=82 or Pad 02 B @ X=94) is selected!
        val padX = activeLaunchPadX()
        val hingeX = activeLaunchHingeX()
        val xShift = padX - LAUNCH_PAD_X
        when (launchPhase) {
            LaunchSimPhase.CAMERA_APPROACH -> {
                val t = (launchStageTimer / 1.75f).coerceIn(0f, 1f)
                val camX = 64.5f + xShift + t * 5.2f
                val camY = 7.8f - t * 1.2f
                val camZ = -52.5f - t * 3.0f
                return floatArrayOf(camX, camY, camZ, padX, 4.8f, LAUNCH_PAD_Z)
            }
            LaunchSimPhase.VEHICLE_PRESENT -> {
                val t = (launchStageTimer / 2.55f).coerceIn(0f, 1f)
                val camX = 69.7f + xShift + t * 1.4f
                val camY = 6.6f + t * 2.8f
                val camZ = -55.5f - t * 2.2f
                return floatArrayOf(camX, camY, camZ, hingeX, 6.0f + t * 4.2f, LAUNCH_HINGE_Z + (1f - t) * 2.2f)
            }
            LaunchSimPhase.COVER_OPENING -> {
                val t = (launchStageTimer / 1.35f).coerceIn(0f, 1f)
                val camX = 71.1f + xShift - t * 0.8f
                val camY = 9.4f + t * 2.2f
                val camZ = -57.7f - t * 1.0f
                return floatArrayOf(camX, camY, camZ, hingeX, 13.8f + t * 1.4f, LAUNCH_HINGE_Z)
            }
            LaunchSimPhase.MISSILE_EMERGING -> {
                val t = (launchStageTimer / 2.15f).coerceIn(0f, 1f)
                val camX = 70.3f + xShift - t * 1.2f
                val camY = 11.6f + t * 2.0f
                val camZ = -58.7f + t * 1.2f
                return floatArrayOf(camX, camY, camZ, hingeX, 14.5f + t * 4.5f, LAUNCH_HINGE_Z)
            }
            LaunchSimPhase.SEPARATE_PAUSE -> {
                val camX = 69.1f + xShift
                val camY = 13.6f
                val camZ = -57.5f
                val tgtY = currentMissileNozzleWorldY() + 4.0f
                return floatArrayOf(camX, camY, camZ, hingeX, tgtY, LAUNCH_HINGE_Z)
            }
            LaunchSimPhase.ASCENT -> {
                val camX = 69.1f + xShift - (launchFlightTime * 1.1f).coerceAtMost(7.5f)
                val camY = 13.6f + (launchRocketY * 0.10f).coerceAtMost(12f)
                val camZ = -57.5f + (launchFlightTime * 2.1f).coerceAtMost(12.0f)
                val tgtY = (currentMissileNozzleWorldY() + 4.0f).coerceAtMost(128f)
                return floatArrayOf(camX, camY, camZ, hingeX, tgtY, LAUNCH_HINGE_Z)
            }
            else -> Unit
        }

        val yawRad = cameraYawDeg * (PI / 180.0)
        val pitchRad = cameraPitchDeg * (PI / 180.0)

        val fwdX = sin(yawRad).toFloat()
        val fwdZ = cos(yawRad).toFloat()
        val rightX = -fwdZ
        val rightZ = fwdX

        // 2. Vehicle Cameras: Default Third-Person Chase OR Switchable Interior 3D Cockpit View
        val veh = activeVehicle
        if (veh != null && cameraMode == CameraMode.TPS_FOLLOW) {
            if (vehicleCameraMode == VehicleCameraMode.COCKPIT_INTERIOR) {
                val (eyeX, eyeY, eyeZ) = veh.cockpitEyeWorldPos()
                val lookYawRad = (veh.yawDeg + cockpitLookYawOffset) * (PI / 180.0)
                val lookPitchRad = (cockpitLookPitchOffset - 6.0f) * (PI / 180.0)
                val cosLp = cos(lookPitchRad).toFloat()
                val lDirX = sin(lookYawRad).toFloat() * cosLp
                val lDirY = sin(lookPitchRad).toFloat()
                val lDirZ = cos(lookYawRad).toFloat() * cosLp
                return floatArrayOf(
                    eyeX, eyeY, eyeZ,
                    eyeX + lDirX * 16f,
                    eyeY + lDirY * 16f,
                    eyeZ + lDirZ * 16f
                )
            }

            val focusX = veh.x
            val focusY = if (veh.category.isTracked) 2.25f else (veh.category.seatLocalY + 1.25f)
            val focusZ = veh.z
            val desiredDist = if (veh.category.isTracked) {
                (veh.category.halfLength * 2.45f + 3.4f).coerceIn(9.8f, 13.0f)
            } else {
                (veh.category.halfLength * 2.2f + 2.8f).coerceIn(7.8f, 11.4f)
            }
            val cosP = cos(pitchRad).toFloat()
            val sinP = sin(pitchRad).toFloat()
            val ox = -fwdX * cosP * desiredDist
            val oy = sinP * desiredDist + (if (veh.category.isTracked) 1.55f else 1.15f)
            val oz = -fwdZ * cosP * desiredDist

            var hitFrac = 1.0f
            for (box in staticColliders) {
                if (!box.blocksCamera) continue
                val t = box.rayIntersectSegment(focusX, focusY, focusZ, ox, oy, oz, pad = 0.35f)
                if (t < hitFrac) hitFrac = t
            }
            hitFrac = (hitFrac * 0.92f).coerceIn(0.38f, 1.0f)
            val cx = focusX + ox * hitFrac
            val cy = (focusY + oy * hitFrac).coerceAtLeast(1.6f)
            val cz = focusZ + oz * hitFrac
            return floatArrayOf(cx, cy, cz, focusX + fwdX * 3.2f, focusY + 0.25f, focusZ + fwdZ * 3.2f)
        }

        // 3. Interactive Station Framing (slightly closer over-the-shoulder view of console / maintenance bay)
        val station = activeStation
        if (station != null) {
            val sRad = station.seatYawDeg * (PI / 180.0)
            val sFwdX = sin(sRad).toFloat()
            val sFwdZ = cos(sRad).toFloat()
            val sRightX = -sFwdZ
            val sRightZ = sFwdX
            val dist = if (station.stationType == StationType.VEHICLE_MAINTENANCE) 3.8f else 2.65f
            val cx = station.seatX - sFwdX * dist + sRightX * 0.65f
            val cy = station.seatY + 2.15f
            val cz = station.seatZ - sFwdZ * dist + sRightZ * 0.65f
            val tx = station.seatX + sFwdX * 2.4f
            val ty = station.seatY + 1.35f
            val tz = station.seatZ + sFwdZ * 2.4f
            return floatArrayOf(cx, cy, cz, tx, ty, tz)
        }

        // 4. Standard On-Foot Third-Person / Aiming / Aerial Recon Camera
        val isTps = (cameraMode == CameraMode.TPS_FOLLOW)
        val isIndoors = (insideBuildingName != null)
        val shoulderOffset = when {
            !isTps -> 0f
            isAiming -> 0.56f
            isIndoors -> 0.30f
            else -> 0.42f
        }
        val postureEyeDrop = when (posture) {
            PlayerPosture.STANDING -> 0f
            PlayerPosture.CROUCHING -> -0.34f
            PlayerPosture.SITTING -> -0.46f
        }
        val focusX = playerX + rightX * shoulderOffset
        val focusY = if (isTps) (playerY + 1.62f + postureEyeDrop) else (playerY + 2.0f)
        val focusZ = playerZ + rightZ * shoulderOffset

        val desiredDist = when {
            !isTps -> 56.0f
            isAiming -> 2.75f // Tight over-the-shoulder aiming framing
            isIndoors -> 3.6f
            else -> 5.5f
        }
        val cosP = cos(pitchRad).toFloat()
        val sinP = sin(pitchRad).toFloat()

        val offsetX = -fwdX * cosP * desiredDist
        val offsetY = sinP * desiredDist
        val offsetZ = -fwdZ * cosP * desiredDist

        var hitFrac = 1.0f
        if (isTps) {
            for (box in staticColliders) {
                if (!box.blocksCamera) continue
                val t = box.rayIntersectSegment(focusX, focusY, focusZ, offsetX, offsetY, offsetZ, pad = 0.28f)
                if (t < hitFrac) hitFrac = t
            }
            for (door in doors) {
                if (!door.blocksMovement()) continue
                val t = door.closedCollider.rayIntersectSegment(focusX, focusY, focusZ, offsetX, offsetY, offsetZ, pad = 0.25f)
                if (t < hitFrac) hitFrac = t
            }
            hitFrac = (hitFrac * 0.90f).coerceIn(0.24f, 1.0f)
        }

        val cx = focusX + offsetX * hitFrac
        val maxIndoorCamY = if (isIndoors) playerY + 2.95f else 999f
        val cy = (focusY + offsetY * hitFrac).coerceIn(playerY + 0.55f, maxIndoorCamY)
        val cz = focusZ + offsetZ * hitFrac

        val lookAhead = if (isTps) (if (isAiming) 6.0f else 1.6f) else 0f
        val tx = focusX + fwdX * lookAhead
        val ty = focusY + (if (isTps) 0.10f else 0f)
        val tz = focusZ + fwdZ * lookAhead

        return floatArrayOf(cx, cy, cz, tx, ty, tz)
    }

    private fun lerpAngleDeg(from: Float, to: Float, alpha: Float): Float {
        var diff = ((to - from + 540f) % 360f) - 180f
        if (diff < -180f) diff += 360f
        return from + diff * alpha
    }

    companion object {
        const val LAUNCH_PAD_X = 82f
        const val LAUNCH_PAD_B_X = 94f
        const val LAUNCH_PAD_Z = -69f
        // Exact Rear Hinge of both matching Pad 01 (X=82) and Pad 02 (X=94) Rectangular 4-Compartment Display Vehicles
        const val LAUNCH_HINGE_X = 82f
        const val LAUNCH_HINGE_B_X = 94f
        const val LAUNCH_HINGE_Y = 3.05f
        const val LAUNCH_HINGE_Z = -76.9f
    }
}
