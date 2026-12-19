package com.example.ui

import androidx.lifecycle.ViewModel
import com.example.engine.AdvancedGraphicsSettings
import com.example.engine.BaseAudioEngine
import com.example.engine.CameraMode
import com.example.engine.DynamicWeatherController
import com.example.engine.GraphicsQuality
import com.example.engine.HudCustomLayout
import com.example.engine.LaunchSimPhase
import com.example.engine.MainMenuCameraRig
import com.example.engine.PlayerAnimState
import com.example.engine.PlayerPosture
import com.example.engine.SavedGameProgress
import com.example.engine.SimulationSnapshot
import com.example.engine.TimeControlSettings
import com.example.engine.TimeOfDay
import com.example.engine.TpsController
import com.example.engine.HudActionDebouncer
import com.example.engine.HudButtonAction
import com.example.engine.IntroPlayMode
import com.example.engine.WeatherCondition
import com.example.engine.WeatherSettings
import com.example.engine.WorldTimeController
import com.example.world.BaseSectorsMetadata
import com.example.world.BaseUnitId
import com.example.world.BreakdownEventType
import com.example.world.CommandMeetingTopic
import com.example.world.MaintenanceEventFrequency
import com.example.world.SectorZoneInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AppScreenMode {
    INTRO_CINEMATIC,
    MAIN_MENU,
    GAMEPLAY
}

enum class HudPanel {
    NONE,
    SECTORS,
    GRAPHICS,
    COMMANDER,
    SUMMON_UNITS,
    TACTICAL_MAP,
    HUD_CUSTOMIZER,
    PAUSE_MENU,
    ABOUT
}

data class BaseHudUiState(
    val screenMode: AppScreenMode = AppScreenMode.MAIN_MENU,
    val hasSavedSession: Boolean = false,
    val savedSectorId: String = "main_entrance",
    val snapshot: SimulationSnapshot = SimulationSnapshot(
        playerX = 0f,
        playerZ = 104f,
        playerYawDeg = 180f,
        cameraYawDeg = 180f,
        currentSector = BaseSectorsMetadata.SECTORS.first(),
        insideBuildingName = null,
        posture = PlayerPosture.STANDING,
        animState = PlayerAnimState.IDLE,
        isWeaponEquipped = false,
        isAiming = false,
        isReloading = false,
        ammoInMag = 30,
        ammoReserve = 120,
        isGrounded = true,
        interactionPrompt = null,
        saluteBannerText = null,
        isDrivingVehicle = false,
        activeVehicleName = null,
        activeVehicleSpeedKmh = 0,
        activeVehicleGear = "N",
        activeVehicleHeadlightsOn = false,
        drivableVehicleCount = 6,
        activeStationId = null,
        activeStationType = null,
        activeStationLabel = null,
        launchPhase = LaunchSimPhase.IDLE,
        launchCountdownSec = 0,
        launchAltitudeMeters = 0,
        maintRepairActive = false,
        maintRepairProgress = 0f,
        maintConditionPercent = 100,
        activeNpcCount = 160,
        visibleNpcCount = 0,
        interactiveDoorCount = 9,
        fps = 60,
        drawCalls = 0,
        visibleTriangles = 0,
        culledChunks = 0
    ),
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val timeOfDay: TimeOfDay = TimeOfDay.MORNING,
    val cameraMode: CameraMode = CameraMode.TPS_FOLLOW,
    val isSprinting: Boolean = false,
    val isAudioMuted: Boolean = false,
    val activePanel: HudPanel = HudPanel.NONE,
    val hudVisible: Boolean = true,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val autoTimeProgression: Boolean = true,
    val isTimePaused: Boolean = false,
    val weatherSettings: WeatherSettings = WeatherSettings(),
    val introCinematicEnabled: Boolean = true,
    val introPlayMode: IntroPlayMode = IntroPlayMode.EVERY_LAUNCH,
    val introElapsedSec: Float = 0f,
    // Update 11 + 12: Advanced Graphics (up to 120 FPS) & Customizable HUD Layout
    val advancedGraphics: AdvancedGraphicsSettings = AdvancedGraphicsSettings(),
    val maxDisplayRefreshHz: Float = 60f,
    val hudLayout: HudCustomLayout = HudCustomLayout.DEFAULT,
    val settingsInitialTab: Int = 0
)

class BaseSimulationViewModel : ViewModel() {

    val tpsController = TpsController()
    val audioEngine = BaseAudioEngine()
    val worldTimeController = WorldTimeController()
    val weatherController = DynamicWeatherController()

    private val _uiState = MutableStateFlow(BaseHudUiState())
    val uiState: StateFlow<BaseHudUiState> = _uiState.asStateFlow()

    private var languageInitialized = false
    private var timeInitialized = false
    private var weatherInitialized = false
    private var progressInitialized = false
    private var advGraphicsInitialized = false
    private var hudLayoutInitialized = false

    init {
        // Start directly in IRON BASE Live 3D Main Menu panoramic view
        tpsController.enterMainMenuMode(snapImmediately = true)
    }

    val hudActionDebouncer = HudActionDebouncer()
    var onStartCommandMeeting: ((CommandMeetingTopic) -> Unit)? = null
    var onEndCommandMeeting: (() -> Unit)? = null
    var onTriggerOfficialVisit: (() -> Unit)? = null
    var onCompleteOfficialVisit: (() -> Unit)? = null
    var onTriggerBreakdown: ((BreakdownEventType) -> Unit)? = null
    var onDispatchRepair: ((String) -> Unit)? = null
    var onSetMaintenanceAuto: ((Boolean) -> Unit)? = null
    var onSetMaintenanceFreq: ((MaintenanceEventFrequency) -> Unit)? = null
    var onCaptureScheduleSnapshot: (() -> com.example.engine.MilitaryBaseRenderer.ScheduleSaveSnapshot)? = null
    var onRestoreScheduleSnapshot: ((com.example.engine.MilitaryBaseRenderer.ScheduleSaveSnapshot) -> Unit)? = null

    private var pendingScheduleRestore: com.example.engine.MilitaryBaseRenderer.ScheduleSaveSnapshot? = null

    fun applyPendingScheduleRestoreIfReady() {
        val pending = pendingScheduleRestore ?: return
        val restoreFn = onRestoreScheduleSnapshot ?: return
        pendingScheduleRestore = null
        restoreFn(pending)
    }

    fun initGameProgress(progress: SavedGameProgress) {
        if (!progressInitialized) {
            progressInitialized = true
            audioEngine.isMuted = progress.isAudioMuted
            if (progress.hasSavedSession) {
                tpsController.restoreSavedPose(
                    x = progress.playerX,
                    y = progress.playerY,
                    z = progress.playerZ,
                    yawDeg = progress.playerYawDeg
                )
                pendingScheduleRestore = com.example.engine.MilitaryBaseRenderer.ScheduleSaveSnapshot(
                    sequenceStateName = progress.savedSequenceState,
                    dayIndex = progress.savedDayIndex,
                    morningCompleted = progress.savedMorningCompleted,
                    summonedUnitNames = progress.savedSummonedUnits
                )
                applyPendingScheduleRestoreIfReady()
            }
            val startMode = if (progress.shouldPlayIntroOnLaunch()) {
                tpsController.enterIntroCinematicMode()
                audioEngine.playStartupCinematicSwell()
                AppScreenMode.INTRO_CINEMATIC
            } else {
                tpsController.enterMainMenuMode(snapImmediately = true)
                AppScreenMode.MAIN_MENU
            }
            _uiState.update {
                it.copy(
                    screenMode = startMode,
                    hasSavedSession = progress.hasSavedSession,
                    savedSectorId = progress.sectorId,
                    graphicsQuality = progress.graphicsQuality,
                    isAudioMuted = progress.isAudioMuted,
                    introCinematicEnabled = progress.introCinematicEnabled,
                    introPlayMode = progress.introPlayMode,
                    introElapsedSec = 0f
                )
            }
        }
    }

    fun skipOrFinishIntro() {
        if (_uiState.value.screenMode == AppScreenMode.INTRO_CINEMATIC) {
            tpsController.finishIntroToMainMenu()
            _uiState.update {
                it.copy(
                    screenMode = AppScreenMode.MAIN_MENU,
                    introElapsedSec = MainMenuCameraRig.INTRO_DURATION_SEC
                )
            }
        }
    }

    fun setIntroCinematicEnabled(enabled: Boolean) {
        val nextMode = if (enabled) {
            if (_uiState.value.introPlayMode == IntroPlayMode.DISABLED) IntroPlayMode.EVERY_LAUNCH else _uiState.value.introPlayMode
        } else {
            IntroPlayMode.DISABLED
        }
        _uiState.update { it.copy(introCinematicEnabled = enabled, introPlayMode = nextMode) }
    }

    fun setIntroPlayMode(mode: IntroPlayMode) {
        _uiState.update {
            it.copy(
                introPlayMode = mode,
                introCinematicEnabled = mode != IntroPlayMode.DISABLED
            )
        }
    }

    fun initTimeSettings(settings: TimeControlSettings) {
        if (!timeInitialized) {
            timeInitialized = true
            worldTimeController.applySettings(settings)
            _uiState.update {
                it.copy(
                    autoTimeProgression = settings.autoProgressionEnabled,
                    isTimePaused = settings.isPaused,
                    timeOfDay = worldTimeController.nearestPreset(),
                    snapshot = it.snapshot.copy(
                        worldTimeHours = worldTimeController.worldTimeHours,
                        worldClockFormatted = worldTimeController.formattedClock24(),
                        worldDateFormatted = worldTimeController.formattedWorldDate(),
                        worldTimePeriod = worldTimeController.currentPeriod()
                    )
                )
            }
        }
    }

    fun initWeatherSettings(settings: WeatherSettings) {
        if (!weatherInitialized) {
            weatherInitialized = true
            weatherController.applySettings(settings)
            _uiState.update {
                it.copy(
                    weatherSettings = settings,
                    snapshot = it.snapshot.copy(
                        weatherEnabled = settings.dynamicWeatherEnabled,
                        weatherAutoChanges = settings.autoWeatherChanges,
                        weatherCondition = settings.selectedCondition,
                        weatherIntensity = settings.weatherIntensity
                    )
                )
            }
        }
    }

    fun initLanguage(lang: AppLanguage) {
        if (!languageInitialized) {
            languageInitialized = true
            tpsController.isMenuRtlLayout = lang.isRtl
            _uiState.update { it.copy(language = lang) }
        }
    }

    fun initAdvancedGraphics(settings: AdvancedGraphicsSettings, maxDisplayHz: Float) {
        if (!advGraphicsInitialized) {
            advGraphicsInitialized = true
            val safe = settings.clampedForDisplay(maxDisplayHz)
            _uiState.update {
                it.copy(
                    advancedGraphics = safe,
                    maxDisplayRefreshHz = maxDisplayHz.coerceIn(30f, 120f),
                    graphicsQuality = safe.toLegacyQuality()
                )
            }
        }
    }

    fun updateAdvancedGraphics(settings: AdvancedGraphicsSettings): AdvancedGraphicsSettings {
        val safe = settings.clampedForDisplay(_uiState.value.maxDisplayRefreshHz)
        _uiState.update {
            it.copy(
                advancedGraphics = safe,
                graphicsQuality = safe.toLegacyQuality()
            )
        }
        return safe
    }

    fun applyRecommendedGraphics(): AdvancedGraphicsSettings {
        val cores = Runtime.getRuntime().availableProcessors()
        val estRamMb = (Runtime.getRuntime().maxMemory() / (1024L * 1024L)).coerceAtLeast(512L) * 8L
        val rec = AdvancedGraphicsSettings.recommendForDevice(cores, estRamMb, _uiState.value.maxDisplayRefreshHz)
        audioEngine.playNotificationChime()
        return updateAdvancedGraphics(rec)
    }

    fun initHudLayout(layout: HudCustomLayout) {
        if (!hudLayoutInitialized) {
            hudLayoutInitialized = true
            val safe = layout.clamped()
            tpsController.cameraSensitivity = safe.cameraSensitivity
            _uiState.update { it.copy(hudLayout = safe) }
        }
    }

    fun updateHudLayout(layout: HudCustomLayout): HudCustomLayout {
        val safe = layout.clamped()
        tpsController.cameraSensitivity = safe.cameraSensitivity
        _uiState.update { it.copy(hudLayout = safe) }
        return safe
    }

    fun resetHudLayout(): HudCustomLayout {
        audioEngine.playNotificationChime()
        return updateHudLayout(HudCustomLayout.DEFAULT)
    }

    fun setLanguage(lang: AppLanguage) {
        languageInitialized = true
        tpsController.isMenuRtlLayout = lang.isRtl
        if (_uiState.value.language != lang) {
            _uiState.update { it.copy(language = lang) }
            audioEngine.playNotificationChime()
        }
    }

    fun continueGame(): SavedGameProgress {
        audioEngine.playNotificationChime()
        tpsController.enterGameplayFromMenu()
        _uiState.update {
            it.copy(
                screenMode = AppScreenMode.GAMEPLAY,
                hasSavedSession = true,
                activePanel = HudPanel.NONE,
                hudVisible = true
            )
        }
        return snapshotSavedProgress()
    }

    fun startNewGame(): SavedGameProgress {
        audioEngine.playNotificationChime()
        tpsController.requestNewGameReset()
        tpsController.enterGameplayFromMenu()
        _uiState.update {
            it.copy(
                screenMode = AppScreenMode.GAMEPLAY,
                hasSavedSession = true,
                savedSectorId = "main_entrance",
                cameraMode = CameraMode.TPS_FOLLOW,
                isSprinting = false,
                activePanel = HudPanel.NONE,
                hudVisible = true
            )
        }
        return SavedGameProgress(
            hasSavedSession = true,
            playerX = 0f,
            playerY = 0f,
            playerZ = 104f,
            playerYawDeg = 180f,
            sectorId = "main_entrance",
            graphicsQuality = _uiState.value.graphicsQuality,
            isAudioMuted = _uiState.value.isAudioMuted,
            introCinematicEnabled = _uiState.value.introCinematicEnabled,
            introPlayMode = _uiState.value.introPlayMode
        )
    }

    fun returnToMainMenu(): SavedGameProgress {
        audioEngine.playNotificationChime()
        val saved = snapshotSavedProgress()
        // Never replay startup intro when returning from gameplay to Main Menu
        tpsController.enterMainMenuMode(snapImmediately = false)
        _uiState.update {
            it.copy(
                screenMode = AppScreenMode.MAIN_MENU,
                hasSavedSession = true,
                savedSectorId = saved.sectorId,
                activePanel = HudPanel.NONE
            )
        }
        return saved
    }

    fun snapshotSavedProgress(): SavedGameProgress {
        val st = _uiState.value
        val sector = BaseSectorsMetadata.detectSectorForPosition(tpsController.playerX, tpsController.playerZ)
        val sched = onCaptureScheduleSnapshot?.invoke()
        return SavedGameProgress(
            hasSavedSession = st.hasSavedSession || st.screenMode == AppScreenMode.GAMEPLAY,
            playerX = tpsController.playerX,
            playerY = tpsController.playerY,
            playerZ = tpsController.playerZ,
            playerYawDeg = tpsController.playerYawDeg,
            sectorId = sector.id,
            graphicsQuality = st.graphicsQuality,
            isAudioMuted = st.isAudioMuted,
            introCinematicEnabled = st.introCinematicEnabled,
            introPlayMode = st.introPlayMode,
            savedSequenceState = sched?.sequenceStateName ?: "INACTIVE",
            savedDayIndex = sched?.dayIndex ?: 1,
            savedMorningCompleted = sched?.morningCompleted ?: false,
            savedSummonedUnits = sched?.summonedUnitNames ?: emptySet()
        )
    }

    fun onCommandTabSelected() {
        audioEngine.playNotificationChime()
    }

    fun onTelemetryUpdate(snapshot: SimulationSnapshot) {
        val currentMode = _uiState.value.screenMode
        val introElapsed = tpsController.introCinematicElapsedSec
        val introFinished = currentMode == AppScreenMode.INTRO_CINEMATIC &&
            (!tpsController.isIntroCinematicActive || introElapsed >= MainMenuCameraRig.INTRO_DURATION_SEC)
        if (introFinished) {
            tpsController.finishIntroToMainMenu()
        }
        _uiState.update {
            it.copy(
                screenMode = if (introFinished) AppScreenMode.MAIN_MENU else it.screenMode,
                introElapsedSec = introElapsed,
                snapshot = snapshot,
                isSprinting = tpsController.isSprinting,
                timeOfDay = WorldTimeController.presetForHour(snapshot.worldTimeHours)
            )
        }
    }

    fun setGraphicsQuality(quality: GraphicsQuality) {
        val synced = AdvancedGraphicsSettings.fromLegacyQuality(quality, _uiState.value.maxDisplayRefreshHz)
        _uiState.update {
            it.copy(
                graphicsQuality = quality,
                advancedGraphics = synced
            )
        }
    }

    fun setTimeOfDay(tod: TimeOfDay): TimeControlSettings {
        worldTimeController.selectPreset(tod)
        _uiState.update {
            it.copy(
                timeOfDay = tod,
                snapshot = it.snapshot.copy(
                    worldTimeHours = worldTimeController.worldTimeHours,
                    worldClockFormatted = worldTimeController.formattedClock24(),
                    worldTimePeriod = worldTimeController.currentPeriod()
                )
            )
        }
        return worldTimeController.snapshotSettings()
    }

    fun setAutoTimeProgression(enabled: Boolean): TimeControlSettings {
        worldTimeController.autoProgressionEnabled = enabled
        _uiState.update { it.copy(autoTimeProgression = enabled) }
        return worldTimeController.snapshotSettings()
    }

    fun toggleTimePaused(): TimeControlSettings {
        val next = !worldTimeController.isPaused
        worldTimeController.isPaused = next
        _uiState.update { it.copy(isTimePaused = next) }
        return worldTimeController.snapshotSettings()
    }

    fun setManualTimeHours(hours: Float): TimeControlSettings {
        worldTimeController.setManualTimeHours(hours)
        val preset = worldTimeController.nearestPreset()
        _uiState.update {
            it.copy(
                timeOfDay = preset,
                snapshot = it.snapshot.copy(
                    worldTimeHours = worldTimeController.worldTimeHours,
                    worldClockFormatted = worldTimeController.formattedClock24(),
                    worldTimePeriod = worldTimeController.currentPeriod()
                )
            )
        }
        return worldTimeController.snapshotSettings()
    }

    fun resetWorldTime(): TimeControlSettings {
        worldTimeController.resetToDefaultTime()
        val preset = worldTimeController.nearestPreset()
        _uiState.update {
            it.copy(
                timeOfDay = preset,
                autoTimeProgression = worldTimeController.autoProgressionEnabled,
                isTimePaused = worldTimeController.isPaused,
                snapshot = it.snapshot.copy(
                    worldTimeHours = worldTimeController.worldTimeHours,
                    worldClockFormatted = worldTimeController.formattedClock24(),
                    worldDateFormatted = worldTimeController.formattedWorldDate(),
                    worldTimePeriod = worldTimeController.currentPeriod()
                )
            )
        }
        return worldTimeController.snapshotSettings()
    }

    // Phase 09 Independent Dynamic Weather Settings (never mutates worldTimeController!)
    fun setWeatherEnabled(enabled: Boolean): WeatherSettings {
        weatherController.setEnabled(enabled)
        val snap = weatherController.snapshotSettings()
        _uiState.update { it.copy(weatherSettings = snap) }
        return snap
    }

    fun setWeatherAutoChanges(auto: Boolean): WeatherSettings {
        weatherController.setAutoChanges(auto)
        val snap = weatherController.snapshotSettings()
        _uiState.update { it.copy(weatherSettings = snap) }
        return snap
    }

    fun setWeatherManualCondition(condition: WeatherCondition): WeatherSettings {
        weatherController.selectManualCondition(condition)
        val snap = weatherController.snapshotSettings()
        _uiState.update { it.copy(weatherSettings = snap) }
        return snap
    }

    fun setWeatherIntensity(intensity: Float): WeatherSettings {
        weatherController.setIntensity(intensity)
        val snap = weatherController.snapshotSettings()
        _uiState.update { it.copy(weatherSettings = snap) }
        return snap
    }

    fun setRainIntensityScale(scale: Float): WeatherSettings {
        weatherController.setRainIntensity(scale)
        val snap = weatherController.snapshotSettings()
        _uiState.update { it.copy(weatherSettings = snap) }
        return snap
    }

    fun setWindIntensityScale(scale: Float): WeatherSettings {
        weatherController.setWindIntensity(scale)
        val snap = weatherController.snapshotSettings()
        _uiState.update { it.copy(weatherSettings = snap) }
        return snap
    }

    fun resetWeather(): WeatherSettings {
        weatherController.resetWeather()
        audioEngine.playNotificationChime()
        val snap = weatherController.snapshotSettings()
        _uiState.update { it.copy(weatherSettings = snap) }
        return snap
    }

    // Update 12: Shared debounced HUD action dispatcher (safely shared by original + duplicated HUD buttons)
    fun executeHudButtonAction(action: HudButtonAction, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!hudActionDebouncer.allowTrigger(action, nowMs)) return false
        when (action) {
            HudButtonAction.INTERACT -> triggerInteract()
            HudButtonAction.CAMERA -> toggleCameraMode()
            HudButtonAction.JUMP -> triggerJump()
            HudButtonAction.CROUCH -> toggleCrouch()
            HudButtonAction.SIT -> toggleSit()
            HudButtonAction.SPRINT -> toggleSprint()
            HudButtonAction.SALUTE -> triggerPlayerSalute()
            HudButtonAction.FIRE -> {
                setFireHeld(true)
                setFireHeld(false)
            }
            HudButtonAction.AIM -> toggleAim()
            HudButtonAction.RELOAD -> triggerReload()
            HudButtonAction.MAP, HudButtonAction.MINIMAP -> togglePanel(HudPanel.TACTICAL_MAP)
            HudButtonAction.WEAPON -> toggleWeapon()
            HudButtonAction.SUMMON -> togglePanel(HudPanel.SUMMON_UNITS)
            HudButtonAction.SETTINGS -> togglePanel(HudPanel.PAUSE_MENU)
            HudButtonAction.JOYSTICK -> return false
        }
        return true
    }

    // Update 12 Part 2: Command HQ Meetings, Official Visitors & Maintenance Events
    fun startCommandMeeting(topic: CommandMeetingTopic) {
        onStartCommandMeeting?.invoke(topic)
        audioEngine.playNotificationChime()
    }

    fun endCommandMeeting() {
        onEndCommandMeeting?.invoke()
        audioEngine.playConsoleBeep()
    }

    fun triggerOfficialVisit() {
        onTriggerOfficialVisit?.invoke()
        audioEngine.playNotificationChime()
    }

    fun completeOfficialVisit() {
        onCompleteOfficialVisit?.invoke()
        audioEngine.playConsoleBeep()
    }

    fun triggerMaintenanceBreakdown(type: BreakdownEventType) {
        onTriggerBreakdown?.invoke(type)
        audioEngine.playNotificationChime()
    }

    fun dispatchMaintenanceRepair(eventId: String) {
        onDispatchRepair?.invoke(eventId)
        audioEngine.playConsoleBeep()
    }

    fun setMaintenanceAutoEvents(enabled: Boolean) {
        onSetMaintenanceAuto?.invoke(enabled)
    }

    fun setMaintenanceFrequency(freq: MaintenanceEventFrequency) {
        onSetMaintenanceFreq?.invoke(freq)
    }

    fun toggleCameraMode() {
        val next = if (_uiState.value.cameraMode == CameraMode.TPS_FOLLOW) {
            CameraMode.AERIAL_RECON
        } else {
            CameraMode.TPS_FOLLOW
        }
        tpsController.cameraMode = next
        _uiState.update { it.copy(cameraMode = next) }
    }

    fun toggleSprint() {
        val next = !_uiState.value.isSprinting
        tpsController.isSprinting = next
        _uiState.update { it.copy(isSprinting = next) }
    }

    fun triggerJump() = tpsController.triggerJump()
    fun toggleCrouch() = tpsController.toggleCrouch()
    fun toggleSit() = tpsController.toggleSit()
    fun toggleWeapon() = tpsController.toggleWeaponEquipped()
    fun triggerInteract() = tpsController.triggerContextInteraction()

    // Phase 03 Weapon Actions
    fun setFireHeld(held: Boolean) = tpsController.setFireHeld(held)
    fun toggleAim() = tpsController.toggleAim()
    fun triggerReload() = tpsController.triggerReload()

    // Phase 03 Vehicle Controls
    fun setVehicleSteer(v: Float) = tpsController.setVehicleSteer(v)
    fun setVehicleThrottle(v: Float) = tpsController.setVehicleThrottle(v)
    fun setVehicleBrake(v: Float) = tpsController.setVehicleBrake(v)
    fun setVehicleReverse(v: Float) = tpsController.setVehicleReverse(v)
    fun toggleVehicleHeadlights() = tpsController.triggerToggleHeadlights()
    fun toggleVehicleCameraMode() = tpsController.triggerToggleVehicleCameraMode()
    fun toggleVehicleLeftTurn() = tpsController.triggerToggleLeftTurnSignal()
    fun toggleVehicleRightTurn() = tpsController.triggerToggleRightTurnSignal()
    fun exitVehicle() = tpsController.triggerExitVehicle()

    // Phase 09 Driver Seat Adjustment, Troop Transport, Gate Inspection & Morning Formation
    fun adjustDriverSeat(deltaForeAft: Float, deltaHeight: Float) =
        tpsController.adjustActiveDriverSeat(deltaForeAft, deltaHeight)
    fun resetDriverSeat() = tpsController.resetActiveDriverSeat()
    fun loadTroopsIntoActiveVehicle() {
        tpsController.requestLoadTroops()
        audioEngine.playNotificationChime()
    }
    fun dismountTroopsFromActiveVehicle() {
        tpsController.requestDismountTroops()
        audioEngine.playNotificationChime()
    }
    fun approveGateInspection() {
        tpsController.requestApproveGateInspection()
        audioEngine.playNotificationChime()
    }
    fun denyGateInspection() {
        tpsController.requestDenyGateInspection()
        audioEngine.playNotificationChime()
    }
    fun triggerMorningFormation() {
        tpsController.requestTriggerMorningFormation()
        audioEngine.playNotificationChime()
    }
    fun inspectMorningFormation() {
        tpsController.requestInspectMorningFormation()
        audioEngine.playNotificationChime()
    }

    // Phase 03 + Phase 10 Control Room & Maintenance Station Actions
    fun exitStation() = tpsController.triggerExitStation()
    fun armLaunchSim() = tpsController.triggerArmLaunch()
    fun startLaunchSim() = tpsController.triggerStartLaunchSim()
    fun cancelLaunchSim() = tpsController.triggerCancelLaunch()
    fun selectMissileCompartmentCount(count: Int) {
        tpsController.selectMissileCompartmentCount(count)
        audioEngine.playConsoleBeep()
        _uiState.update {
            it.copy(
                snapshot = it.snapshot.copy(
                    selectedMissileCompartmentCount = count.coerceIn(1, 4),
                    isSingleCompartmentMode = false
                )
            )
        }
    }

    fun selectMissileVehicle(vehicleIndex: Int) {
        val safe = vehicleIndex.coerceIn(0, 1)
        tpsController.selectMissileVehicle(safe)
        audioEngine.playConsoleBeep()
        _uiState.update {
            it.copy(snapshot = it.snapshot.copy(selectedMissileVehicleIndex = safe))
        }
    }

    fun selectSingleMissileCompartment(bayIndex: Int) {
        val safe = bayIndex.coerceIn(1, 4)
        tpsController.selectSingleMissileCompartment(safe)
        audioEngine.playConsoleBeep()
        _uiState.update {
            it.copy(
                snapshot = it.snapshot.copy(
                    selectedSingleCompartment = safe,
                    selectedMissileCompartmentCount = 1,
                    activeMissileCompartmentIndex = safe,
                    isSingleCompartmentMode = true
                )
            )
        }
    }

    // Update 11: Commander Unit Summoning, Dismissal & Manual Salute
    fun summonUnits(units: Collection<BaseUnitId>) {
        if (units.isEmpty()) return
        tpsController.requestSummonUnits(units)
        audioEngine.playNotificationChime()
    }

    fun summonAllUnits() {
        tpsController.requestSummonAllUnits()
        audioEngine.playNotificationChime()
    }

    fun dismissUnit(unit: BaseUnitId) {
        tpsController.requestDismissUnit(unit)
        audioEngine.playNotificationChime()
    }

    fun dismissUnits(units: Collection<BaseUnitId>) {
        units.forEach { tpsController.requestDismissUnit(it) }
        if (units.isNotEmpty()) audioEngine.playNotificationChime()
    }

    fun dismissAllUnits() {
        tpsController.requestDismissAllUnits()
        audioEngine.playNotificationChime()
    }

    fun triggerPlayerSalute() {
        tpsController.triggerPlayerSalute()
        audioEngine.playNotificationChime()
    }

    fun startMaintenanceRepair() = tpsController.triggerStartMaintenanceRepair()

    fun toggleAudioMute() {
        val next = !_uiState.value.isAudioMuted
        audioEngine.isMuted = next
        _uiState.update { it.copy(isAudioMuted = next) }
    }

    fun togglePanel(panel: HudPanel) {
        _uiState.update { current ->
            current.copy(activePanel = if (current.activePanel == panel) HudPanel.NONE else panel)
        }
    }

    fun openSettingsTab(tabIndex: Int) {
        _uiState.update {
            it.copy(
                activePanel = HudPanel.GRAPHICS,
                settingsInitialTab = tabIndex.coerceIn(0, 3)
            )
        }
    }

    fun closePanel() {
        _uiState.update { it.copy(activePanel = HudPanel.NONE) }
    }

    fun toggleHudVisibility() {
        _uiState.update { it.copy(hudVisible = !it.hudVisible, activePanel = HudPanel.NONE) }
    }

    fun teleportToSector(sector: SectorZoneInfo) {
        tpsController.teleportToSector(sector)
        _uiState.update { it.copy(activePanel = HudPanel.NONE) }
    }

    fun resetCamera() {
        tpsController.resetCameraBehindPlayer()
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.release()
    }
}

