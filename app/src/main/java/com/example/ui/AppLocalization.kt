package com.example.ui

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.LayoutDirection
import com.example.engine.GraphicsQuality
import com.example.engine.InteractionPrompt
import com.example.engine.InteractionType
import com.example.engine.LaunchSimPhase
import com.example.engine.PlayerAnimState
import com.example.engine.TimeOfDay
import com.example.engine.WeatherCondition
import com.example.engine.WorldTimePeriod
import com.example.world.BaseUnitId
import com.example.world.FormationPhase
import com.example.world.HelicopterFlightPhase
import com.example.world.InspectionStatus
import com.example.world.NightRoutinePhase
import com.example.world.UnitSummonStatus

enum class AppLanguage(
    val code: String,
    val nativeLabel: String,
    val layoutDirection: LayoutDirection
) {
    ENGLISH("en", "English", LayoutDirection.Ltr),
    ARABIC("ar", "العربية", LayoutDirection.Rtl);

    val isRtl: Boolean get() = this == ARABIC

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

object LanguagePreferences {
    private const val PREFS_NAME = "base_command_prefs"
    private const val KEY_LANGUAGE = "app_language"

    fun load(context: Context): AppLanguage {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return AppLanguage.fromCode(prefs.getString(KEY_LANGUAGE, AppLanguage.ENGLISH.code))
    }

    fun save(context: Context, language: AppLanguage) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LANGUAGE, language.code).apply()
    }
}

data class MainMenuStrings(
    val gameTitle: String,
    val gameSubtitleAr: String?,
    val developerCredit: String,
    val liveFeedTag: String,
    val btnContinue: String,
    val btnNewGame: String,
    val btnSettings: String,
    val btnLanguage: String,
    val btnAbout: String,
    val btnExit: String,
    val btnBackToMenu: String,
    val cdBackToMenu: String,
    val continueSavedSubtitle: String,
    val continueDeploySubtitle: String,
    val newGameConfirmTitle: String,
    val newGameConfirmBody: String,
    val btnConfirmStart: String,
    val btnCancel: String,
    val exitConfirmTitle: String,
    val exitConfirmBody: String,
    val btnConfirmExit: String,
    val settingsAudioLabel: String,
    val settingsAudioOn: String,
    val settingsAudioMuted: String,
    val languageSubtitle: String,
    val aboutTagline: String,
    val aboutStudioLabel: String,
    val aboutStudioValue: String,
    val aboutDescription: String,
    val aboutFeature1: String,
    val aboutFeature2: String,
    val aboutFeature3: String,
    val aboutFeature4: String,
    val aboutVersionLabel: String,
    val aboutVersionValue: String
)

data class Phase06Strings(
    // Continuous Day-Night Cycle & Time Progression Settings
    val labelTimeProgression: String,
    val labelAutoProgression: String,
    val btnPauseTime: String,
    val btnResumeTime: String,
    val labelManualTime: String,
    val labelQuickPresets: String,
    val timeStatusLive: String,
    val timeStatusPaused: String,
    val timeStatusManual: String,
    // Daily Lunch Routine HUD
    val lunchBannerTitle: String,
    val lunchDiningLabel: String,
    val lunchQueueLabel: String,
    // Cinematic Cover Opening & Separate Missile Emergence
    val cinematicBannerCover: String,
    val cinematicBannerEmerging: String,
    val coverOpenPrefix: String,
    // 6 Real Command Room Operational Display Screens
    val tabRoomOverview: String,
    val tabEquipmentStatus: String,
    val tabPersonnelInfo: String,
    val tabMaintenanceReports: String,
    val tabBaseOverview: String,
    val tabCommsAlerts: String,
    // Screen 1: Room Overview
    val roomNameLabel: String,
    val roomNameValue: String,
    val roomClockDateLabel: String,
    val roomPersonnelInRoomLabel: String,
    val roomConditionLabel: String,
    val roomConditionNominal: String,
    val roomStatusMonitoring: String,
    val roomStatusNightWatch: String,
    val roomStatusLunchBreak: String,
    // Screen 2: Equipment Status
    val equipTableHeader: String,
    val equipColName: String,
    val equipColCond: String,
    val equipColMaint: String,
    val equipColAvail: String,
    val equipColInspect: String,
    val equipRadarArray: String,
    val equipTelemetryRack: String,
    val equipHvacCooling: String,
    val equipPadHydraulics: String,
    val equipPowerSubstation: String,
    val equipCommsRelay: String,
    val equipMaintCurrent: String,
    val equipMaintScheduled: String,
    val equipMaintInProgress: String,
    val equipAvailOnline: String,
    val equipAvailStandby: String,
    val equipWarnNone: String,
    val equipWarnCheckDue: String,
    // Screen 3: Personnel Information
    val persColUnit: String,
    val persColCount: String,
    val persColDuty: String,
    val persColLocation: String,
    val persColSupervisor: String,
    val unitKitchenMess: String,
    val unitMilitaryHospital: String,
    val unitTrainingBattalion: String,
    val dutyActivePost: String,
    val dutyLunchMess: String,
    val dutyBarracksRest: String,
    val dutyServingMeals: String,
    val dutyMedicalCare: String,
    val dutyWorkshopOps: String,
    val patientsInCareLabel: String,
    // Screen 4: Maintenance Reports
    val maintEquipTasksHeader: String,
    val maintStaffActivityLabel: String,
    val maintStaffActiveValue: String,
    val maintTaskCompletedTag: String,
    val maintTaskPendingTag: String,
    val maintTaskActiveTag: String,
    val maintEquipTask1: String,
    val maintEquipTask2: String,
    val maintEquipTask3: String,
    val maintEquipTask4: String,
    // Screen 5: Base Overview
    val mapLabelHq: String,
    val mapLabelBarracks: String,
    val mapLabelTraining: String,
    val mapLabelGarage: String,
    val mapLabelRadar: String,
    val mapLabelMissile: String,
    val mapLabelHospital: String,
    val mapLabelCanteen: String,
    val mapActivityHeader: String,
    val mapActivityStandard: String,
    val mapActivityLunch: String,
    val mapActivityNight: String,
    // Screen 6: Communications & Notifications
    val commsFeedHeader: String,
    val commsTagAdmin: String,
    val commsTagUnit: String,
    val commsTagMaint: String,
    val commsTagTraining: String,
    val commsMsgAdminDay: String,
    val commsMsgAdminLunch: String,
    val commsMsgAdminNight: String,
    val commsMsgUnitHospital: String,
    val commsMsgMaintBay: String,
    val commsMsgTrainingDrill: String
)

data class Phase09Strings(
    // Time Settings additions (15m Day / 15m Night)
    val btnResetTime: String,
    val cycleInfoLabel: String,
    // Independent Dynamic Weather Settings
    val labelDynamicWeather: String,
    val labelWeatherEnabled: String,
    val labelAutoWeather: String,
    val labelManualWeather: String,
    val labelWeatherIntensity: String,
    val weatherOffTag: String,
    // Cockpit Adjustable 3D Driver Seat
    val seatAdjustTitle: String,
    val seatFwd: String,
    val seatBack: String,
    val seatUp: String,
    val seatDown: String,
    val seatReset: String,
    val cdSeatFwd: String,
    val cdSeatBack: String,
    val cdSeatUp: String,
    val cdSeatDown: String,
    val cdSeatReset: String,
    // Troop Transport HUD
    val troopsLabel: String,
    val btnLoadTroops: String,
    val btnDismountTroops: String,
    // Morning Formation HUD
    val formationBannerTitle: String,
    val formationPresentLabel: String,
    val formationInspectedTag: String,
    val btnCallFormation: String,
    val btnInspectFormation: String,
    // Main Gate Traffic & Inspection
    val gateCheckpointTitle: String,
    val gateVehicleLabel: String,
    val gatePassengersLabel: String,
    val gateCargoLabel: String,
    val gateApproveBtn: String,
    val gateDenyBtn: String,
    val gateIncomingQueueLabel: String,
    val gateOutgoingQueueLabel: String,
    val gateApprovedTotalLabel: String,
    val gateDeniedTotalLabel: String,
    val gateOutgoingTotalLabel: String,
    val gateNoPendingText: String,
    val gateRecentIncomingHeader: String,
    val gateRecentOutgoingHeader: String,
    // Commander Mode Overview
    val btnCommander: String,
    val cdCommander: String,
    val commanderTitle: String,
    val commanderSubtitle: String,
    val cmdTabOverview: String,
    val cmdTabFormation: String,
    val cmdTabWeather: String,
    val cmdTabAirfield: String,
    val cmdTabFleet: String,
    val cmdTabGate: String,
    val cmdAirfieldStatusHeader: String,
    val cmdHeliPhaseLabel: String,
    val cmdHeliAirborneYes: String,
    val cmdHeliAirborneNo: String,
    val cmdFlightsCompletedLabel: String,
    val cmdJumpAirfieldBtn: String,
    val cmdFleetTanksHeader: String,
    val cmdTankBadge: String,
    val cmdTransportBadge: String,
    val cmdTotalBoardedLabel: String
)

/**
 * Phase 10 localized UI strings (Cinematic Intro, Intro Setting Toggle, 4-Compartment Missile Display,
 * 3 Persistent Logistics Fleets, Supply Storage & Night Security Spotlights).
 */
data class Phase10Strings(
    val introStudioPresents: String,
    val introLiveFeedBadge: String,
    val introTagline: String,
    val introSkipBtn: String,
    val cdIntroSkip: String,
    val settingIntroLabel: String,
    val settingIntroSubtitle: String,
    val missileCompartmentsLabel: String,
    val missileCompartmentBannerFmt: String,
    val cmdLogisticsTitle: String,
    val cmdLogisticsSupplyLabel: String,
    val cmdLogisticsTroopLabel: String,
    val cmdLogisticsEquipLabel: String,
    val cmdLogisticsDeliveriesLabel: String,
    val cmdNightSpotlightsTitle: String,
    val cmdNightSpotlightsOn: String,
    val cmdNightSpotlightsOff: String
)

/**
 * Update 11 localized UI strings (Unit Summoning & Auto-Dismissal, Redesigned 3-Tab Settings,
 * 120 FPS Graphics Options, Live HUD Customizer, Enlarged Pop-Up Map, Salute, Dual 4-Bay Missile Vehicles).
 */
data class Update11Strings(
    val btnSummonUnits: String,
    val cdSummonUnits: String,
    val summonPanelTitle: String,
    val summonPanelSubtitle: String,
    val btnSummonSelected: String,
    val btnSummonAll: String,
    val btnDismissSelected: String,
    val btnDismissAll: String,
    val unitStatusIdle: String,
    val unitStatusOrdered: String,
    val unitStatusForming: String,
    val unitStatusInFormation: String,
    val unitStatusDismissing: String,
    val autoDismissBannerPrefix: String,
    val autoDismissReturnHint: String,
    val btnSalute: String,
    val cdSalute: String,
    // Redesigned 3-Tab Settings
    val settingsTabGraphics: String,
    val settingsTabTimeWeather: String,
    val settingsTabControlsHud: String,
    val labelTargetFps: String,
    val displayMaxHzFmt: String,
    val labelResolutionScale: String,
    val labelDynamicResolution: String,
    val labelShadowQuality: String,
    val labelViewDistance: String,
    val labelEffectsQuality: String,
    val btnAutoRecommendGraphics: String,
    val optOff: String,
    val optLow: String,
    val optMedium: String,
    val optHigh: String,
    val optNear: String,
    val optFar: String,
    val optUltra: String,
    // HUD Customization
    val btnCustomizeHud: String,
    val btnRestoreDefaultHud: String,
    val hudCustomizerTitle: String,
    val hudCustomizerHint: String,
    val labelButtonSize: String,
    val labelHudOpacity: String,
    val labelCameraSensitivity: String,
    val btnSaveHudLayout: String,
    // Enlarged Pop-Up Base Map
    val btnMap: String,
    val cdMap: String,
    val mapTitle: String,
    val mapSubtitle: String,
    val mapZoomIn: String,
    val mapZoomOut: String,
    val mapResetView: String,
    val mapLegendBuildings: String,
    val mapLegendUnits: String,
    val mapLegendAirfield: String,
    val mapLegendIndustrial: String,
    // Dual 4-Bay Missile Display Vehicles
    val vehicleALabel: String,
    val vehicleBLabel: String,
    val singleBayPrefix: String
)

data class LocalizedStrings(
    val language: AppLanguage,
    // Top HUD & Navigation
    val baseDesignation: String,
    val fpsUnit: String,
    val interiorPrefix: String,
    val headingPrefix: String,
    val positionPrefix: String,
    val eastAbbr: String,
    val northAbbr: String,
    val cardinals: List<String>, // N, NE, E, SE, S, SW, W, NW
    val btnSectors: String,
    val btnSettings: String,
    val camTps: String,
    val camAerial: String,
    val aerialModeLabel: String,
    val hintControls: String,
    val minimapNorth: String,
    val minimapLabel: String,
    // Panels
    val panelSectorsTitle: String,
    val sectorJumpSubtitle: String,
    val panelSettingsTitle: String,
    val labelLanguage: String,
    val labelQualityPreset: String,
    val labelTimeOfDay: String,
    val labelRenderStats: String,
    // Render Stats labels
    val statFps: String,
    val statPersonnel: String,
    val statVehicles: String,
    val statBuildings: String,
    val statAnimState: String,
    val statDrawCalls: String,
    val statTriangles: String,
    val statCulled: String,
    val statShadowMap: String,
    val statLodRange: String,
    val shadowOff: String,
    val shadowHard: String,
    // Right-hand Action Cluster & Weapon
    val btnEquip: String,
    val btnStow: String,
    val btnSit: String,
    val btnStand: String,
    val btnCrouch: String,
    val btnRun: String,
    val btnWalk: String,
    val btnJump: String,
    val btnFire: String,
    val btnAim: String,
    val btnReloadShort: String,
    val ammoPrefix: String,
    val reloadingStatus: String,
    // Vehicle Driving HUD
    val defaultVehicleName: String,
    val drivingModeHint: String,
    val speedUnitKmh: String,
    val steerLeft: String,
    val steerRight: String,
    val lightsOn: String,
    val lightsOff: String,
    val exitVehicle: String,
    val pedalRevLabel: String,
    val pedalBrakeLabel: String,
    val pedalStopShort: String,
    val pedalAccelLabel: String,
    val pedalGasShort: String,
    // Radar Control Console
    val radarConsoleTitle: String,
    val radarConsoleSubtitle: String,
    val radarModes: List<String>,
    val statusActive: String,
    val statusStandby: String,
    val radarDishTelemetry: String,
    val leaveRadarConsole: String,
    // Ballistic Missile Command Room Multi-Screen Displays
    val missileConsoleTitle: String,
    val missileConsoleSubtitle: String,
    val tabMainStatus: String,
    val tabBaseMap: String,
    val tabUnitStatus: String,
    val tabCommsBrief: String,
    val mainStatusHeader: String,
    val roomActivityLabel: String,
    val roomActivityValue: String,
    val equipConditionLabel: String,
    val simStatusLabel: String,
    val weatherEnvHeader: String,
    val envTempLabel: String,
    val envWindLabel: String,
    val envVisLabel: String,
    val envClearValue: String,
    val envPowerGridLabel: String,
    val envNominalValue: String,
    val equipPanelPower: String,
    val equipPanelCooling: String,
    val equipPanelTelemetry: String,
    val equipPanelComms: String,
    val baseMapTitle: String,
    val baseMapLegend: String,
    val unitStatusTitle: String,
    val unitGateSecurity: String,
    val unitPerimeterPatrol: String,
    val unitAirDefense: String,
    val unitMotorPool: String,
    val unitStrategicCmd: String,
    val unitReadyTag: String,
    val unitActiveTag: String,
    val unitServicingTag: String,
    val maintNoticeHeader: String,
    val maintNotice1: String,
    val maintNotice2: String,
    val commsHeader: String,
    val commsChannel1: String,
    val commsChannel2: String,
    val commsChannel3: String,
    val commsEncryptedTag: String,
    val commsSyncedTag: String,
    val missionBriefHeader: String,
    val missionBriefBody: String,
    // Cinematic Launch Visual Sequence
    val launchStepIdle: String,
    val launchStepArmed: String,
    val launchStepCountdown: String,
    val launchStepComplete: String,
    val launchHintNote: String,
    val btnArmSim: String,
    val btnInitiateVisual: String,
    val btnAbort: String,
    val btnCancelCountdown: String,
    val btnLeaveConsole: String,
    val cinematicBannerApproach: String,
    val cinematicBannerPresent: String,
    val cinematicBannerSeparate: String,
    val cinematicBannerAscent: String,
    val cinematicBannerReturn: String,
    val altitudePrefix: String,
    val metersUnit: String,
    val elevationPrefix: String,
    // Maintenance Overlay
    val maintBayFallback: String,
    val maintBaySubtitle: String,
    val maintOverall: String,
    val maintChassis: String,
    val maintDrivetrain: String,
    val maintElectronics: String,
    val maintServicingInProgress: String,
    val maintUnitReady: String,
    val maintRepairing: String,
    val maintStartBtn: String,
    val maintLeaveBtn: String,
    // Content Descriptions
    val cdClose: String,
    val cdHudToggle: String,
    val cdSectors: String,
    val cdSettings: String,
    val cdCameraToggle: String,
    val cdAudioToggle: String,
    val cdResetView: String,
    val cdInteract: String,
    val cdJump: String,
    val cdCrouch: String,
    val cdSit: String,
    val cdWeaponToggle: String,
    val cdSprint: String,
    val cdFire: String,
    val cdAim: String,
    val cdReload: String,
    val cdSteerLeft: String,
    val cdSteerRight: String,
    val cdVehicleLights: String,
    val cdExitVehicle: String,
    // Phase 05: Cockpit View, Turn Signals & Reactive Dashboard
    val camCockpit: String,
    val camVehicleTps: String,
    val cockpitModeHint: String,
    val signalLeftShort: String,
    val signalRightShort: String,
    val dashRpm: String,
    val dashFuel: String,
    val dashTemp: String,
    val dashBatt: String,
    val dashCond: String,
    val dashBrakeTag: String,
    val dashLowFuelTag: String,
    val dashServiceTag: String,
    val cdSwitchVehicleCam: String,
    val cdLeftTurnSignal: String,
    val cdRightTurnSignal: String,
    // Phase 05: Nightly Military Base Routine HUD
    val nightPhaseAssembly: String,
    val nightPhaseHandover: String,
    val nightPhaseToBarracks: String,
    val nightPhaseOvernight: String,
    val nightPhaseWakeup: String,
    val nightStoredLabel: String,
    val nightSleepingLabel: String,
    val nightGuardsLabel: String,
    val nightRoutineHeader: String,
    // Phase 05: Upgraded 6-Tab Command Room Displays
    val tabOverviewAlerts: String,
    val tabMapWeather: String,
    val tabUnitsPersonnel: String,
    val tabFleetMaint: String,
    val tabCommsDiag: String,
    val tabScheduleBrief: String,
    val alertsHeader: String,
    val alertNightActive: String,
    val alertPadReady: String,
    val alertPerimeterClear: String,
    val alertPowerStable: String,
    val personnelHeader: String,
    val personnelOnDutyLabel: String,
    val personnelTrainingLabel: String,
    val personnelBarracksLabel: String,
    val personnelArmoryLabel: String,
    val fleetStatusHeader: String,
    val fleetColVehicle: String,
    val fleetColFuel: String,
    val fleetColCond: String,
    val fleetColStatus: String,
    val fleetStateDriven: String,
    val fleetStateParked: String,
    val fleetLightsTag: String,
    val maintReportsHeader: String,
    val maintNotice3: String,
    val diagnosticsHeader: String,
    val diagHydraulics: String,
    val diagOptics: String,
    val diagTelemetryBus: String,
    val diagRadarSync: String,
    val scheduleHeader: String,
    val schedSlot1: String,
    val schedSlot2: String,
    val schedSlot3: String,
    val schedSlot4: String,
    val schedSlot5: String,
    val p6: Phase06Strings,
    val p9: Phase09Strings,
    val p10: Phase10Strings,
    val u11: Update11Strings,
    val menu: MainMenuStrings
) {
    // Delegating Phase 06 getters (keeps primary constructor compact under JVM 255-slot limit)
    val labelTimeProgression get() = p6.labelTimeProgression
    val labelAutoProgression get() = p6.labelAutoProgression
    val btnPauseTime get() = p6.btnPauseTime
    val btnResumeTime get() = p6.btnResumeTime
    val labelManualTime get() = p6.labelManualTime
    val labelQuickPresets get() = p6.labelQuickPresets
    val timeStatusLive get() = p6.timeStatusLive
    val timeStatusPaused get() = p6.timeStatusPaused
    val timeStatusManual get() = p6.timeStatusManual
    val lunchBannerTitle get() = p6.lunchBannerTitle
    val lunchDiningLabel get() = p6.lunchDiningLabel
    val lunchQueueLabel get() = p6.lunchQueueLabel
    val cinematicBannerCover get() = p6.cinematicBannerCover
    val cinematicBannerEmerging get() = p6.cinematicBannerEmerging
    val coverOpenPrefix get() = p6.coverOpenPrefix
    val tabRoomOverview get() = p6.tabRoomOverview
    val tabEquipmentStatus get() = p6.tabEquipmentStatus
    val tabPersonnelInfo get() = p6.tabPersonnelInfo
    val tabMaintenanceReports get() = p6.tabMaintenanceReports
    val tabBaseOverview get() = p6.tabBaseOverview
    val tabCommsAlerts get() = p6.tabCommsAlerts
    val roomNameLabel get() = p6.roomNameLabel
    val roomNameValue get() = p6.roomNameValue
    val roomClockDateLabel get() = p6.roomClockDateLabel
    val roomPersonnelInRoomLabel get() = p6.roomPersonnelInRoomLabel
    val roomConditionLabel get() = p6.roomConditionLabel
    val roomConditionNominal get() = p6.roomConditionNominal
    val roomStatusMonitoring get() = p6.roomStatusMonitoring
    val roomStatusNightWatch get() = p6.roomStatusNightWatch
    val roomStatusLunchBreak get() = p6.roomStatusLunchBreak
    val equipTableHeader get() = p6.equipTableHeader
    val equipColName get() = p6.equipColName
    val equipColCond get() = p6.equipColCond
    val equipColMaint get() = p6.equipColMaint
    val equipColAvail get() = p6.equipColAvail
    val equipColInspect get() = p6.equipColInspect
    val equipRadarArray get() = p6.equipRadarArray
    val equipTelemetryRack get() = p6.equipTelemetryRack
    val equipHvacCooling get() = p6.equipHvacCooling
    val equipPadHydraulics get() = p6.equipPadHydraulics
    val equipPowerSubstation get() = p6.equipPowerSubstation
    val equipCommsRelay get() = p6.equipCommsRelay
    val equipMaintCurrent get() = p6.equipMaintCurrent
    val equipMaintScheduled get() = p6.equipMaintScheduled
    val equipMaintInProgress get() = p6.equipMaintInProgress
    val equipAvailOnline get() = p6.equipAvailOnline
    val equipAvailStandby get() = p6.equipAvailStandby
    val equipWarnNone get() = p6.equipWarnNone
    val equipWarnCheckDue get() = p6.equipWarnCheckDue
    val persColUnit get() = p6.persColUnit
    val persColCount get() = p6.persColCount
    val persColDuty get() = p6.persColDuty
    val persColLocation get() = p6.persColLocation
    val persColSupervisor get() = p6.persColSupervisor
    val unitKitchenMess get() = p6.unitKitchenMess
    val unitMilitaryHospital get() = p6.unitMilitaryHospital
    val unitTrainingBattalion get() = p6.unitTrainingBattalion
    val dutyActivePost get() = p6.dutyActivePost
    val dutyLunchMess get() = p6.dutyLunchMess
    val dutyBarracksRest get() = p6.dutyBarracksRest
    val dutyServingMeals get() = p6.dutyServingMeals
    val dutyMedicalCare get() = p6.dutyMedicalCare
    val dutyWorkshopOps get() = p6.dutyWorkshopOps
    val patientsInCareLabel get() = p6.patientsInCareLabel
    val maintEquipTasksHeader get() = p6.maintEquipTasksHeader
    val maintStaffActivityLabel get() = p6.maintStaffActivityLabel
    val maintStaffActiveValue get() = p6.maintStaffActiveValue
    val maintTaskCompletedTag get() = p6.maintTaskCompletedTag
    val maintTaskPendingTag get() = p6.maintTaskPendingTag
    val maintTaskActiveTag get() = p6.maintTaskActiveTag
    val maintEquipTask1 get() = p6.maintEquipTask1
    val maintEquipTask2 get() = p6.maintEquipTask2
    val maintEquipTask3 get() = p6.maintEquipTask3
    val maintEquipTask4 get() = p6.maintEquipTask4
    val mapLabelHq get() = p6.mapLabelHq
    val mapLabelBarracks get() = p6.mapLabelBarracks
    val mapLabelTraining get() = p6.mapLabelTraining
    val mapLabelGarage get() = p6.mapLabelGarage
    val mapLabelRadar get() = p6.mapLabelRadar
    val mapLabelMissile get() = p6.mapLabelMissile
    val mapLabelHospital get() = p6.mapLabelHospital
    val mapLabelCanteen get() = p6.mapLabelCanteen
    val mapActivityHeader get() = p6.mapActivityHeader
    val mapActivityStandard get() = p6.mapActivityStandard
    val mapActivityLunch get() = p6.mapActivityLunch
    val mapActivityNight get() = p6.mapActivityNight
    val commsFeedHeader get() = p6.commsFeedHeader
    val commsTagAdmin get() = p6.commsTagAdmin
    val commsTagUnit get() = p6.commsTagUnit
    val commsTagMaint get() = p6.commsTagMaint
    val commsTagTraining get() = p6.commsTagTraining
    val commsMsgAdminDay get() = p6.commsMsgAdminDay
    val commsMsgAdminLunch get() = p6.commsMsgAdminLunch
    val commsMsgAdminNight get() = p6.commsMsgAdminNight
    val commsMsgUnitHospital get() = p6.commsMsgUnitHospital
    val commsMsgMaintBay get() = p6.commsMsgMaintBay
    val commsMsgTrainingDrill get() = p6.commsMsgTrainingDrill
    fun sectorName(sectorId: String): String = when (language) {
        AppLanguage.ENGLISH -> when (sectorId) {
            "main_entrance" -> "Main Entrance Checkpoint"
            "parade_ground" -> "Central Parade Ground"
            "admin_hq" -> "Main Administration HQ"
            "barracks" -> "Soldiers' Barracks"
            "vehicle_garage" -> "Vehicle Garage & Motor Pool"
            "air_defense" -> "Air Defense Unit Zone"
            "missile_unit" -> "Ballistic Missile Unit Zone"
            "training_area" -> "Military Training Area"
            "support_facilities" -> "Medical, Canteen & Support"
            "airfield" -> "Military Airfield (SEC-K)"
            "weapons_factory" -> "Weapons Factory (SEC-L)"
            "missile_production" -> "Missile Production Facility (SEC-M)"
            "missile_storage" -> "Missile Storage Depot (SEC-N)"
            "perimeter" -> "Perimeter Security Road"
            else -> "Base Operations Zone"
        }
        AppLanguage.ARABIC -> when (sectorId) {
            "main_entrance" -> "بوابة المدخل الرئيسي ونقطة التفتيش"
            "parade_ground" -> "ساحة العرض العسكري المركزية"
            "admin_hq" -> "مجمع الإدارة والقيادة الرئيسي"
            "barracks" -> "ثكنات وسكن الجنود"
            "vehicle_garage" -> "مرآب المركبات وورشة الصيانة"
            "air_defense" -> "قطاع وحدة الدفاع الجوي"
            "missile_unit" -> "قطاع وحدة الصواريخ الباليستية"
            "training_area" -> "منطقة التدريب العسكري"
            "support_facilities" -> "المرافق الطبية والمطعم والدعم"
            "airfield" -> "المطار العسكري والمهبط (قطاع K)"
            "weapons_factory" -> "مصنع الأسلحة الافتراضي (قطاع L)"
            "missile_production" -> "مصنع إنتاج الصواريخ (قطاع M)"
            "missile_storage" -> "مستودع تخزين الصواريخ (قطاع N)"
            "perimeter" -> "طريق الدوريات والمحيط الأمني"
            else -> "منطقة عمليات القاعدة"
        }
    }

    fun sectorShortName(sectorId: String): String = when (language) {
        AppLanguage.ENGLISH -> when (sectorId) {
            "main_entrance" -> "GATE"
            "parade_ground" -> "PARADE"
            "admin_hq" -> "HQ"
            "barracks" -> "BARRACKS"
            "vehicle_garage" -> "MOTOR POOL"
            "air_defense" -> "AIR DEF"
            "missile_unit" -> "STRAT CMD"
            "training_area" -> "TRAINING"
            "support_facilities" -> "SUPPORT"
            "airfield" -> "AIRFIELD"
            "weapons_factory" -> "FACTORY"
            "missile_production" -> "MSL PROD"
            "missile_storage" -> "MSL STORE"
            else -> "PERIMETER"
        }
        AppLanguage.ARABIC -> when (sectorId) {
            "main_entrance" -> "البوابة"
            "parade_ground" -> "العرض"
            "admin_hq" -> "القيادة"
            "barracks" -> "الثكنات"
            "vehicle_garage" -> "المرآب"
            "air_defense" -> "الدفاع الجوي"
            "missile_unit" -> "الصواريخ"
            "training_area" -> "التدريب"
            "support_facilities" -> "الدعم"
            "airfield" -> "المطار"
            "weapons_factory" -> "المصنع"
            "missile_production" -> "إنتاج الصواريخ"
            "missile_storage" -> "مخزن الصواريخ"
            else -> "المحيط"
        }
    }

    fun unitLabel(unit: BaseUnitId): String =
        if (language == AppLanguage.ARABIC) unit.labelAr else unit.labelEn

    fun translateUnitStatus(status: UnitSummonStatus): String = when (status) {
        UnitSummonStatus.IDLE -> u11.unitStatusIdle
        UnitSummonStatus.ORDERED -> u11.unitStatusOrdered
        UnitSummonStatus.FORMING -> u11.unitStatusForming
        UnitSummonStatus.IN_FORMATION -> u11.unitStatusInFormation
        UnitSummonStatus.DISMISSING -> u11.unitStatusDismissing
    }

    fun translateWeatherCondition(cond: WeatherCondition): String =
        if (language == AppLanguage.ARABIC) cond.labelAr else cond.labelEn

    fun translateFormationPhase(phase: FormationPhase): String = when (language) {
        AppLanguage.ENGLISH -> when (phase) {
            FormationPhase.INACTIVE -> "Inactive (Next 06:45)"
            FormationPhase.PREPARATION -> "Preparation"
            FormationPhase.GATHERING -> "Units Gathering"
            FormationPhase.ALIGNED_FORMATION -> "Aligned · At Attention"
            FormationPhase.DISPERSING -> "Dispersing to Duties"
        }
        AppLanguage.ARABIC -> when (phase) {
            FormationPhase.INACTIVE -> "غير نشط (القادم 06:45)"
            FormationPhase.PREPARATION -> "استعداد للتجمع"
            FormationPhase.GATHERING -> "تجمع الوحدات"
            FormationPhase.ALIGNED_FORMATION -> "اصطفاف كامل · استعداد"
            FormationPhase.DISPERSING -> "انتشار إلى المهام"
        }
    }

    fun translateHeliPhase(phase: HelicopterFlightPhase): String =
        if (language == AppLanguage.ARABIC) phase.labelAr else phase.labelEn

    fun translateInspectionStatus(status: InspectionStatus): String = when (language) {
        AppLanguage.ENGLISH -> when (status) {
            InspectionStatus.APPROACHING -> "Approaching"
            InspectionStatus.PENDING_INSPECTION -> "Pending Check"
            InspectionStatus.APPROVED -> "Approved"
            InspectionStatus.DENIED -> "Denied"
            InspectionStatus.CLEARING -> "Clearing Gate"
            InspectionStatus.EXITED -> "Cleared"
        }
        AppLanguage.ARABIC -> when (status) {
            InspectionStatus.APPROACHING -> "اقتراب"
            InspectionStatus.PENDING_INSPECTION -> "بانتظار الفحص"
            InspectionStatus.APPROVED -> "تمت الموافقة"
            InspectionStatus.DENIED -> "مرفوض"
            InspectionStatus.CLEARING -> "يعبر البوابة"
            InspectionStatus.EXITED -> "تم العبور"
        }
    }

    fun translateQuality(q: GraphicsQuality): String = when (language) {
        AppLanguage.ENGLISH -> q.label
        AppLanguage.ARABIC -> when (q) {
            GraphicsQuality.LOW -> "أداء"
            GraphicsQuality.MEDIUM -> "متوازن"
            GraphicsQuality.HIGH -> "فائق"
        }
    }

    fun translateTimeOfDay(tod: TimeOfDay): String = when (language) {
        AppLanguage.ENGLISH -> when (tod) {
            TimeOfDay.MORNING -> "Early Morning"
            TimeOfDay.MIDDAY -> "Noon"
            TimeOfDay.GOLDEN_HOUR -> "Afternoon"
            TimeOfDay.DUSK_OPS -> "Evening"
        }
        AppLanguage.ARABIC -> when (tod) {
            TimeOfDay.MORNING -> "الصباح الباكر"
            TimeOfDay.MIDDAY -> "الظهر"
            TimeOfDay.GOLDEN_HOUR -> "العصر"
            TimeOfDay.DUSK_OPS -> "المساء"
        }
    }

    fun translateNightPhase(phase: NightRoutinePhase): String = when (phase) {
        NightRoutinePhase.DAYTIME -> if (language == AppLanguage.ARABIC) "الخدمة النهارية" else "DAYTIME OPERATIONS"
        NightRoutinePhase.STAGE_A_ASSEMBLY -> nightPhaseAssembly
        NightRoutinePhase.STAGE_B_WEAPON_HANDOVER -> nightPhaseHandover
        NightRoutinePhase.STAGE_C_TO_BARRACKS -> nightPhaseToBarracks
        NightRoutinePhase.STAGE_D_OVERNIGHT -> nightPhaseOvernight
        NightRoutinePhase.WAKE_TO_DAYTIME -> nightPhaseWakeup
    }

    fun translateAnimState(state: PlayerAnimState): String = when (language) {
        AppLanguage.ENGLISH -> state.displayLabel
        AppLanguage.ARABIC -> when (state) {
            PlayerAnimState.IDLE -> "ثابت"
            PlayerAnimState.TURN_IN_PLACE -> "استدارة"
            PlayerAnimState.WALK -> "مشي"
            PlayerAnimState.RUN -> "جري"
            PlayerAnimState.SPRINT -> "ركض سريع"
            PlayerAnimState.JUMP -> "قفز"
            PlayerAnimState.LANDING -> "هبوط"
            PlayerAnimState.CROUCH_IDLE -> "انحناء"
            PlayerAnimState.CROUCH_WALK -> "مشي منحني"
            PlayerAnimState.SIT -> "جلوس"
            PlayerAnimState.STAND_UP -> "نهوض"
            PlayerAnimState.AIMING -> "تصويب"
            PlayerAnimState.RELOADING -> "إعادة تلقيم"
            PlayerAnimState.INTERACT_DOOR -> "تفاعل"
            PlayerAnimState.VEHICLE_TRANSITION -> "صعود المركبة"
            PlayerAnimState.DRIVING -> "قيادة"
            PlayerAnimState.OPERATING_CONSOLE -> "تشغيل اللوحة"
            PlayerAnimState.MAINTENANCE_INSPECT -> "فحص وصيانة"
            PlayerAnimState.CLIMBING_STAIRS -> "صعود الدرج"
            PlayerAnimState.SALUTING -> "تحية عسكرية"
            PlayerAnimState.WALK_BACKWARD -> "مشي للخلف"
            PlayerAnimState.COMMANDER_INSPECT -> "تفتيش القيادة"
        }
    }

    fun translateWorldTimePeriod(period: WorldTimePeriod): String =
        if (language == AppLanguage.ARABIC) period.labelAr else period.labelEn

    fun translateLaunchPhase(phase: LaunchSimPhase): String = when (language) {
        AppLanguage.ENGLISH -> phase.label
        AppLanguage.ARABIC -> when (phase) {
            LaunchSimPhase.IDLE -> "استعداد"
            LaunchSimPhase.ARMED -> "جاهز للعرض"
            LaunchSimPhase.COUNTDOWN -> "العد التنازلي"
            LaunchSimPhase.CAMERA_APPROACH -> "توجيه الكاميرا"
            LaunchSimPhase.VEHICLE_PRESENT -> "رفع الأسطوانة"
            LaunchSimPhase.COVER_OPENING -> "فتح غطاء الأنبوب"
            LaunchSimPhase.MISSILE_EMERGING -> "خروج الصاروخ"
            LaunchSimPhase.SEPARATE_PAUSE -> "استقرار قبل الصعود"
            LaunchSimPhase.ASCENT -> "صعود مرئي"
            LaunchSimPhase.RETURN -> "عودة الكاميرا"
            LaunchSimPhase.COMPLETE -> "اكتمل العرض"
        }
    }

    fun translateBuildingName(raw: String): String {
        if (language == AppLanguage.ENGLISH) return raw
        return when {
            raw.contains("ADMIN", true) || raw.contains("HQ", true) -> "مبنى القيادة والإدارة"
            raw.contains("BARRACKS 01", true) -> "ثكنة الجنود ٠١"
            raw.contains("BARRACKS 02", true) -> "ثكنة الجنود ٠٢"
            raw.contains("BARRACKS 03", true) -> "ثكنة الجنود ٠٣"
            raw.contains("BARRACKS 04", true) -> "ثكنة الجنود ٠٤"
            raw.contains("BARRACKS", true) -> "ثكنة الجنود"
            raw.contains("RADAR", true) -> "غرفة عمليات الرادار"
            raw.contains("MISSILE", true) -> "غرفة قيادة الصواريخ"
            raw.contains("WORKSHOP", true) || raw.contains("MAINT", true) -> "ورشة الصيانة الميدانية"
            raw.contains("TRAINING", true) -> "قاعة التدريب العسكري"
            raw.contains("MEDICAL", true) || raw.contains("HOSPITAL", true) -> "المستشفى العسكري"
            raw.contains("CANTEEN", true) || raw.contains("KITCHEN", true) -> "مطعم ومطبخ القاعدة"
            raw.contains("PARADE PLATFORM", true) -> "منصة العرض العسكري"
            raw.contains("WEAPONS FACTORY", true) -> "مصنع الأسلحة"
            raw.contains("MISSILE PRODUCTION", true) -> "مصنع إنتاج الصواريخ"
            raw.contains("MISSILE STORAGE", true) -> "مستودع تخزين الصواريخ"
            raw.contains("CONTROL TOWER", true) -> "برج مراقبة المطار"
            raw.contains("SUPPLY STORAGE", true) -> "مخزن التموين والغذاء"
            else -> raw
        }
    }

    fun translateVehicleName(raw: String?): String {
        if (raw == null) return defaultVehicleName
        if (language == AppLanguage.ENGLISH) return raw
        return when {
            raw.contains("M-600", true) -> "شاحنة نقل الجنود M-600"
            raw.contains("V-44", true) -> "مركبة دورية تكتيكية V-44"
            raw.contains("APC-8", true) -> "ناقلة جند مدرعة APC-8"
            raw.contains("MV-20", true) -> "شاحنة الصيانة والإنقاذ MV-20"
            raw.contains("HT-10", true) -> "ناقلة الإمداد الثقيلة HT-10"
            raw.contains("SV-9", true) -> "مركبة الاتصالات والدعم SV-9"
            raw.contains("F-90", true) || raw.contains("Falcon", true) -> "دبابة قتال رئيسية F-90 الصقر"
            raw.contains("J-24", true) || raw.contains("Jackal", true) -> "دبابة استطلاع خفيفة J-24 ابن آوى"
            raw.contains("T-12", true) || raw.contains("Titan", true) -> "دبابة مدرعة ثقيلة T-12 تيتان"
            else -> raw
        }
    }

    fun translateStationLabel(raw: String?): String {
        if (raw == null) return missileConsoleTitle
        if (language == AppLanguage.ENGLISH) return raw
        return when {
            raw.contains("RADAR", true) -> "لوحة تحكم الرادار والمراقبة"
            raw.contains("COMMAND CONSOLE", true) || raw.contains("LAUNCH", true) -> "لوحة قيادة الصواريخ"
            raw.contains("BAY 01", true) -> "منصة الصيانة ٠١ · M-600"
            raw.contains("BAY 02", true) -> "منصة الصيانة ٠٢ · دورية 4x4"
            raw.contains("WORKSHOP", true) || raw.contains("DIAG", true) -> "محطة فحص الورشة الفنية"
            raw.contains("COMMANDER CHAIR", true) || raw.contains("HQ MEETING", true) -> "كرسي القائد · غرفة اجتماعات القيادة"
            else -> raw
        }
    }

    fun translateInteractionPrompt(prompt: InteractionPrompt): String {
        if (language == AppLanguage.ENGLISH) return prompt.label
        val targetPart = prompt.label.substringAfter("· ", prompt.label)
        return when (prompt.type) {
            InteractionType.DOOR -> {
                val verb = if (prompt.isDoorOpen) "إغلاق" else "فتح"
                "$verb · ${translateBuildingName(targetPart)}"
            }
            InteractionType.VEHICLE_ENTER -> "قيادة · ${translateVehicleName(targetPart)}"
            InteractionType.RADAR_CONSOLE -> "تشغيل · ${translateStationLabel(targetPart)}"
            InteractionType.MISSILE_CONSOLE -> "تشغيل · ${translateStationLabel(targetPart)}"
            InteractionType.MAINTENANCE_BAY -> "فحص وصيانة · ${translateStationLabel(targetPart)}"
            InteractionType.NPC_GREET -> "تحية عسكرية · ${translateNpcName(targetPart)}"
            InteractionType.COMMAND_MEETING -> "جلوس · ${translateStationLabel(targetPart)}"
        }
    }

    fun translateNpcName(raw: String): String {
        if (language == AppLanguage.ENGLISH) return raw
        return when {
            raw.contains("Vance", true) -> "الرقيب أول فانس"
            raw.contains("Mercer", true) && raw.contains("Col", true) -> "العقيد ميرسر"
            raw.contains("Mercer", true) -> "الجندي ميرسر"
            raw.contains("Dalton", true) -> "العريف دالتون"
            raw.contains("Nolan", true) -> "العريف نولان"
            raw.contains("Brooks", true) -> "الجندي بروكس"
            raw.contains("Reyes", true) -> "المدرب رييس"
            raw.contains("Kovacs", true) -> "الرقيب كوفاكس"
            raw.contains("Hale", true) -> "الرقيب هيل"
            raw.contains("Chen", true) -> "النقيب تشن"
            raw.contains("Okafor", true) -> "الملازم أوكافور"
            raw.contains("Sterling", true) -> "الرائد ستيرلينغ"
            raw.contains("Harper", true) -> "الملازم هاربر"
            raw.contains("Kowalski", true) -> "الرقيب كوالسكي"
            raw.contains("Hassan", true) -> "الفني حسان"
            raw.contains("Patel", true) -> "الرقيب باتيل"
            raw.contains("Alvarez", true) -> "الفني ألفاريز"
            raw.contains("Farah", true) -> "المحلل فرح"
            raw.contains("Kareem", true) -> "المنسق كريم"
            raw.contains("Chef", true) -> "رئيس الطهاة"
            raw.contains("Cook", true) -> "طاهي المطبخ"
            raw.contains("Server", true) -> "مشرف تقديم الوجبات"
            raw.contains("Dr.", true) -> "الطبيب العسكري"
            raw.contains("Nurse", true) -> "الممرض المناوب"
            raw.contains("Reception", true) -> "موظف استقبال المستشفى"
            raw.contains("Patient", true) -> "مريض في العناية"
            else -> "أحد أفراد القاعدة"
        }
    }

    fun translateSaluteBanner(raw: String): String {
        if (language == AppLanguage.ENGLISH) return raw
        return when {
            raw.contains("Checkpoint secure", true) -> "قائد البوابة: نقطة التفتيش آمنة تماماً، أهلاً بك سيدي!"
            raw.contains("Clear to proceed", true) -> "حارس البوابة: الطريق سالك للمرور، سيدي."
            raw.contains("Main gate all clear", true) -> "حارس المدخل: البوابة الرئيسية آمنة بالكامل، سيدي."
            raw.contains("Perimeter nominal", true) -> "حارس التفتيش: المحيط الأمني مستقر، سيدي."
            raw.contains("Reporting all clear", true) -> "حارس التفتيش: جميع القطاعات آمنة، سيدي."
            raw.contains("physical conditioning", true) -> "مدرب اللياقة: تدريبات المجموعة الأولى قيد التنفيذ، سيدي!"
            raw.contains("drill formation", true) -> "قائد التشكيل: الفصيل جاهز للاستعراض والتفتيش، سيدي!"
            raw.contains("Range lanes safe", true) -> "مشرف الميدان: مسارات التدريب آمنة وتحت الإشراف، سيدي!"
            raw.contains("Parade square", true) -> "دورية الساحة: ساحة العرض المركزية آمنة تماماً، سيدي."
            raw.contains("Command HQ lobby", true) -> "حارس القيادة: بهو مبنى القيادة مفتوح، سيدي."
            raw.contains("Good day", true) -> "جندي الثكنات: طاب يومك يا سيدي!"
            raw.contains("Barracks sector quiet", true) -> "دورية الثكنات: قطاع السكن هادئ ومستقر، سيدي."
            raw.contains("Fleet maintenance", true) -> "مسؤول المرآب: صيانة الأسطول تسير وفق الجدول، سيدي."
            raw.contains("Maintenance bay ready", true) -> "فني الورشة: منصة الصيانة جاهزة للعمل، سيدي."
            raw.contains("Air defense radar", true) -> "وحدة الدفاع الجوي: منظومة الرادار تعمل بكفاءة، سيدي."
            raw.contains("Sector G systems", true) -> "فني القطاع: جميع أنظمة الدفاع الجوي في الحالة الخضراء."
            raw.contains("Strategic zone perimeter", true) -> "وحدة الصواريخ: محيط القطاع الاستراتيجي مؤمّن بالكامل، سيدي."
            raw.contains("High-bay hangars", true) -> "حارس الحظائر: حظائر المركبات الثقيلة مؤمّنة، سيدي."
            raw.contains("Medical clinic", true) -> "الطاقم الطبي: العيادة الطبية في حالة استعداد دائم، سيدي."
            raw.contains("Mess hall open", true) -> "مشرف المطعم: قاعة الطعام مفتوحة للأفراد، سيدي."
            raw.contains("Radar array tracking", true) -> "النقيب تشن: مصفوفة الرادار ترصد جميع القطاعات بوضوح، سيدي."
            raw.contains("Server racks", true) -> "الفني ألفاريز: الخوادم وروابط البيانات تعمل بشكل طبيعي، سيدي."
            raw.contains("Command console ready", true) -> "العقيد ميرسر: لوحة القيادة جاهزة لتشغيل العرض المرئي، سيدي."
            raw.contains("control-room consoles", true) -> "الملازم أوكافور: جميع شاشات غرفة القيادة تعمل بحالة ممتازة، سيدي."
            raw.contains("Wall displays", true) -> "المحلل فرح: شاشات المراقبة الرئيسية والجانبية محدثة بالكامل، سيدي."
            raw.contains("Coordinating telemetry", true) -> "المنسق كريم: تم تنسيق تقارير المحطات مع قائد الغرفة، سيدي."
            raw.contains("Bay 01", true) -> "رئيس الميكانيكيين: صيانة شاحنة النقل في المنصة ٠١ مستمرة."
            raw.contains("Bay 02", true) -> "فني الصيانة: فحص مركبة الدورية في المنصة ٠٢ قيد التنفيذ."
            raw.contains("diagnostic toolkit", true) -> "فني القطع: جاري تسليم حقيبة الفحص إلى المنصة ٠١، سيدي."
            raw.contains("Drivable fleet", true) -> "مفتش الأسطول: المركبات العسكرية جاهزة للقيادة، سيدي."
            raw.contains("daily schedule", true) -> "ضابط المناوبة: جميع قطاعات القاعدة تعمل وفق الجدول اليومي، سيدي."
            raw.contains("Supply and barracks", true) -> "ضابط الإمداد: اكتملت جولات التموين والثكنات، سيدي."
            raw.contains("Good afternoon", true) -> "العريف فلين: تحية طيبة يا سيدي!"
            raw.contains("next shift", true) -> "الجندي كيم: جاهز للمناوبة القادمة، سيدي!"
            raw.contains("Transferring field kit", true) -> "عداء الإمداد: نقل المعدات الميدانية إلى المرآب، سيدي."
            raw.contains("relay pack", true) -> "فني الاتصالات: توصيل وحدة الاتصال إلى غرفة الرادار، سيدي."
            raw.contains("Hot meal", true) || raw.contains("kitchen", true) -> "طاقم المطبخ: الوجبات الساخنة جاهزة للتقديم، سيدي!"
            raw.contains("lunch", true) || raw.contains("meal", true) -> "قاعة الطعام: وجبة الغداء جاهزة للأفراد، سيدي."
            raw.contains("hospital", true) || raw.contains("vitals", true) || raw.contains("ward", true) -> "المستشفى العسكري: جميع الحالات مستقرة وتحت الرعاية، سيدي."
            else -> "تحية عسكرية: جميع الأنظمة في حالة استعداد، سيدي."
        }
    }

    companion object {
        val ENGLISH = LocalizedStrings(
            language = AppLanguage.ENGLISH,
            baseDesignation = "BASE COMMAND 3D",
            fpsUnit = "FPS",
            interiorPrefix = "INTERIOR",
            headingPrefix = "HDG",
            positionPrefix = "POS",
            eastAbbr = "E",
            northAbbr = "N",
            cardinals = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW"),
            btnSectors = "SECTORS",
            btnSettings = "SETTINGS",
            camTps = "TPS",
            camAerial = "AERIAL",
            aerialModeLabel = "AERIAL RECON",
            hintControls = "LEFT STICK: MOVE  •  RIGHT DRAG: LOOK  •  TAP PILL TO INTERACT",
            minimapNorth = "N",
            minimapLabel = "MAP",
            panelSectorsTitle = "BASE SECTORS",
            sectorJumpSubtitle = "JUMP TPS",
            panelSettingsTitle = "SETTINGS & GRAPHICS",
            labelLanguage = "LANGUAGE / اللغة",
            labelQualityPreset = "QUALITY PRESET",
            labelTimeOfDay = "LIGHTING & TIME",
            labelRenderStats = "SIMULATION TELEMETRY",
            statFps = "Frame Rate",
            statPersonnel = "Personnel (Vis / Active)",
            statVehicles = "Drivable Vehicles",
            statBuildings = "Enterable Buildings",
            statAnimState = "Player Anim State",
            statDrawCalls = "Draw Calls",
            statTriangles = "Visible Triangles",
            statCulled = "Culled Sectors",
            statShadowMap = "Shadow Map",
            statLodRange = "LOD Detail Range",
            shadowOff = "Off",
            shadowHard = "Hard",
            btnEquip = "EQUIP",
            btnStow = "STOW",
            btnSit = "SIT",
            btnStand = "STAND",
            btnCrouch = "CROUCH",
            btnRun = "RUN",
            btnWalk = "WALK",
            btnJump = "JUMP",
            btnFire = "FIRE",
            btnAim = "AIM",
            btnReloadShort = "RLD",
            ammoPrefix = "AMMO",
            reloadingStatus = "RELOADING...",
            defaultVehicleName = "MILITARY VEHICLE",
            drivingModeHint = "DRIVING MODE  •  DRAG SCREEN TO ORBIT CAMERA",
            speedUnitKmh = "KM/H",
            steerLeft = "LEFT",
            steerRight = "RIGHT",
            lightsOn = "LIGHTS ON",
            lightsOff = "LIGHTS",
            exitVehicle = "EXIT VEHICLE",
            pedalRevLabel = "REV",
            pedalBrakeLabel = "BRAKE",
            pedalStopShort = "STOP",
            pedalAccelLabel = "ACCEL",
            pedalGasShort = "GAS",
            radarConsoleTitle = "RADAR CONTROL CONSOLE",
            radarConsoleSubtitle = "FICTIONAL BASE MONITORING CONSOLE",
            radarModes = listOf("AIRSPACE SWEEP", "PERIMETER GRID", "WEATHER BAND"),
            statusActive = "ACTIVE",
            statusStandby = "STANDBY",
            radarDishTelemetry = "SECTOR G DISH: ROTATING 20°/S  •  4 SIM TRACKS NOMINAL",
            leaveRadarConsole = "LEAVE RADAR CONSOLE",
            missileConsoleTitle = "BALLISTIC MISSILE COMMAND CENTER",
            missileConsoleSubtitle = "FICTIONAL BASE COMMAND & VISUAL DISPLAY SYSTEM · PAD 01",
            tabMainStatus = "MAIN STATUS",
            tabBaseMap = "BASE MAP",
            tabUnitStatus = "UNIT STATUS",
            tabCommsBrief = "COMMS & BRIEF",
            mainStatusHeader = "COMMAND ROOM OPERATIONAL OVERVIEW",
            roomActivityLabel = "ROOM ACTIVITY",
            roomActivityValue = "7 PERSONNEL ON DUTY",
            equipConditionLabel = "EQUIPMENT HEALTH",
            simStatusLabel = "SIM STATUS",
            weatherEnvHeader = "BASE ENVIRONMENTAL CONDITIONS",
            envTempLabel = "AMBIENT TEMP",
            envWindLabel = "DESERT WIND",
            envVisLabel = "VISIBILITY",
            envClearValue = "CLEAR 14 KM",
            envPowerGridLabel = "POWER GRID",
            envNominalValue = "NOMINAL 99%",
            equipPanelPower = "AUX POWER BUS",
            equipPanelCooling = "CONSOLE COOLING",
            equipPanelTelemetry = "DISPLAY ARRAY",
            equipPanelComms = "BASE RELAY LINK",
            baseMapTitle = "LIVE BASE SECTOR OVERVIEW (FICTIONAL)",
            baseMapLegend = "GREEN: NOMINAL  •  AMBER: ACTIVE PATROL  •  ORANGE: PAD 01 SHOWCASE",
            unitStatusTitle = "GARRISON UNIT AVAILABILITY & MAINTENANCE",
            unitGateSecurity = "Main Gate Security Unit",
            unitPerimeterPatrol = "Perimeter & Watchtower Patrols",
            unitAirDefense = "Sector G Radar & Air Defense",
            unitMotorPool = "Motor Pool & Maintenance Bays",
            unitStrategicCmd = "Sector H Command & Display Pad",
            unitReadyTag = "READY 100%",
            unitActiveTag = "ON PATROL",
            unitServicingTag = "SERVICING",
            maintNoticeHeader = "SCHEDULED MAINTENANCE NOTIFICATIONS",
            maintNotice1 = "• Motor Pool Bay 01: Routine oil & chassis check active",
            maintNotice2 = "• Sector H Display Carrier: Hydraulic lift test passed",
            commsHeader = "COMMAND COMMUNICATIONS & SIGNAL MONITOR",
            commsChannel1 = "CH-01  BASE COMMAND NET",
            commsChannel2 = "CH-02  GATE & PERIMETER",
            commsChannel3 = "CH-03  MOTOR POOL & RADAR",
            commsEncryptedTag = "LINK OK",
            commsSyncedTag = "SYNCED",
            missionBriefHeader = "FICTIONAL SIMULATION BRIEFING",
            missionBriefBody = "Welcome to Sector H Command Room. Monitor base status panels, review garrison readiness, or run the stylized cinematic Pad 01 carrier elevation & visual missile ascent sequence.",
            launchStepIdle = "Step 1: Arm fictional cinematic demonstration.",
            launchStepArmed = "Step 2: Confirm to begin 5s countdown & carrier showcase.",
            launchStepCountdown = "Staging external carrier camera — sequence starting...",
            launchStepComplete = "Cinematic visual demonstration completed cleanly.",
            launchHintNote = "Stylized visual showcase: carrier elevates, missile separates & ascends, then camera returns.",
            btnArmSim = "ARM DEMO",
            btnInitiateVisual = "START VISUAL SHOWCASE",
            btnAbort = "ABORT",
            btnCancelCountdown = "CANCEL COUNTDOWN",
            btnLeaveConsole = "LEAVE CONSOLE",
            cinematicBannerApproach = "CINEMATIC VIEW · PAD 01 CARRIER",
            cinematicBannerPresent = "CARRIER ELEVATION · VISUAL PRESENTATION",
            cinematicBannerSeparate = "SEPARATION HOLD · VISUAL SEQUENCE",
            cinematicBannerAscent = "PROPULSION ASCENT · VISUAL DEMO",
            cinematicBannerReturn = "RETURNING TO COMMAND CENTER",
            altitudePrefix = "ALT",
            metersUnit = "M",
            elevationPrefix = "ELEV",
            maintBayFallback = "MAINTENANCE BAY",
            maintBaySubtitle = "MOTOR POOL FIELD DIAGNOSTICS & SERVICING",
            maintOverall = "OVERALL READINESS",
            maintChassis = "CHASSIS & SUSPENSION",
            maintDrivetrain = "DRIVETRAIN & FLUIDS",
            maintElectronics = "ELECTRONICS & LIGHTS",
            maintServicingInProgress = "SERVICING IN PROGRESS...",
            maintUnitReady = "UNIT 100% READY",
            maintRepairing = "REPAIRING...",
            maintStartBtn = "START MAINTENANCE",
            maintLeaveBtn = "LEAVE BAY",
            cdClose = "Close panel",
            cdHudToggle = "Toggle HUD",
            cdSectors = "Open sectors panel",
            cdSettings = "Open settings panel",
            cdCameraToggle = "Toggle camera mode",
            cdAudioToggle = "Toggle audio mute",
            cdResetView = "Reset camera",
            cdInteract = "Interact",
            cdJump = "Jump",
            cdCrouch = "Toggle crouch",
            cdSit = "Toggle sit",
            cdWeaponToggle = "Equip or stow weapon",
            cdSprint = "Toggle sprint",
            cdFire = "Fire weapon",
            cdAim = "Toggle aim",
            cdReload = "Reload weapon",
            cdSteerLeft = "Steer left",
            cdSteerRight = "Steer right",
            cdVehicleLights = "Toggle headlights",
            cdExitVehicle = "Exit vehicle",
            camCockpit = "COCKPIT",
            camVehicleTps = "3RD PERSON",
            cockpitModeHint = "COCKPIT VIEW  •  DRAG TO GLANCE LEFT / RIGHT",
            signalLeftShort = "L",
            signalRightShort = "R",
            dashRpm = "RPM",
            dashFuel = "FUEL",
            dashTemp = "TEMP",
            dashBatt = "BATT",
            dashCond = "COND",
            dashBrakeTag = "BRK",
            dashLowFuelTag = "LOW FUEL",
            dashServiceTag = "SERVICE",
            cdSwitchVehicleCam = "Switch between cockpit and third-person camera",
            cdLeftTurnSignal = "Toggle left turn signal",
            cdRightTurnSignal = "Toggle right turn signal",
            nightPhaseAssembly = "NIGHT ROUTINE · EVENING ASSEMBLY",
            nightPhaseHandover = "NIGHT ROUTINE · WEAPON HANDOVER",
            nightPhaseToBarracks = "NIGHT ROUTINE · RETURN TO BARRACKS",
            nightPhaseOvernight = "NIGHT WATCH · BARRACKS REST",
            nightPhaseWakeup = "MORNING REVEILLE · RETURNING TO POSTS",
            nightStoredLabel = "STORED",
            nightSleepingLabel = "RESTING",
            nightGuardsLabel = "ON WATCH",
            nightRoutineHeader = "BASE SCHEDULE STATUS",
            tabOverviewAlerts = "OVERVIEW",
            tabMapWeather = "MAP & ENV",
            tabUnitsPersonnel = "UNITS",
            tabFleetMaint = "FLEET",
            tabCommsDiag = "COMMS",
            tabScheduleBrief = "SCHEDULE",
            alertsHeader = "GENERAL SIMULATION ALERTS",
            alertNightActive = "• Night Routine Active: Guards on watch, troops at armory/barracks",
            alertPadReady = "• Pad 01 Main Cylindrical Carrier: Visual sequence ready",
            alertPerimeterClear = "• Perimeter Watchtowers & Main Gate: All clear",
            alertPowerStable = "• Base Auxiliary Generators & Floodlights: Nominal",
            personnelHeader = "PERSONNEL & BARRACKS STATUS",
            personnelOnDutyLabel = "SECURITY & COMMAND WATCH",
            personnelTrainingLabel = "FIELD & DRILL GROUPS",
            personnelBarracksLabel = "BARRACKS BEDS OCCUPIED",
            personnelArmoryLabel = "WEAPONS STORED IN ARMORY",
            fleetStatusHeader = "LIVE MOTOR POOL FLEET TELEMETRY",
            fleetColVehicle = "VEHICLE",
            fleetColFuel = "FUEL",
            fleetColCond = "COND",
            fleetColStatus = "STATE",
            fleetStateDriven = "ACTIVE",
            fleetStateParked = "PARKED",
            fleetLightsTag = "LIGHTS",
            maintReportsHeader = "MAINTENANCE & INSPECTION REPORTS",
            maintNotice3 = "• Barracks Armory Counter: Nightly check-in racks verified",
            diagnosticsHeader = "COMMAND SYSTEM DIAGNOSTICS",
            diagHydraulics = "CARRIER HYDRAULIC LIFT",
            diagOptics = "EXTERIOR CAMERA TRACKING",
            diagTelemetryBus = "FICTIONAL TELEMETRY BUS",
            diagRadarSync = "SECTOR G RADAR LINK",
            scheduleHeader = "DAILY BASE TRAINING SCHEDULE",
            schedSlot1 = "06:30  Reveille & Morning Roll Call (Parade Ground)",
            schedSlot2 = "08:00  Physical Conditioning & Drill Formations",
            schedSlot3 = "11:45  Noon Mess & Garrison Lunch Routine (Base Canteen)",
            schedSlot4 = "15:00  Tactical Range Safety & Sector H Briefing",
            schedSlot5 = "20:00  Evening Assembly, Armory Handover & Barracks Rest",
            p6 = Phase06Strings(
                labelTimeProgression = "TIME PROGRESSION",
            labelAutoProgression = "Auto Day-Night Cycle",
            btnPauseTime = "PAUSE",
            btnResumeTime = "RESUME",
            labelManualTime = "MANUAL TIME (24H)",
            labelQuickPresets = "QUICK PRESETS",
            timeStatusLive = "AUTO",
            timeStatusPaused = "PAUSED",
            timeStatusManual = "MANUAL",
            lunchBannerTitle = "NOON LUNCH ROUTINE · BASE CANTEEN",
            lunchDiningLabel = "DINING",
            lunchQueueLabel = "SERVING LINE",
            cinematicBannerCover = "OPENING LAUNCH TUBE COVER",
            cinematicBannerEmerging = "FICTIONAL MISSILE EMERGING FROM TUBE",
            coverOpenPrefix = "COVER",
            tabRoomOverview = "ROOM",
            tabEquipmentStatus = "EQUIPMENT",
            tabPersonnelInfo = "PERSONNEL",
            tabMaintenanceReports = "MAINT",
            tabBaseOverview = "BASE MAP",
            tabCommsAlerts = "COMMS",
            roomNameLabel = "FACILITY",
            roomNameValue = "SECTOR H COMMAND ROOM",
            roomClockDateLabel = "BASE CLOCK & DATE",
            roomPersonnelInRoomLabel = "PERSONNEL IN ROOM",
            roomConditionLabel = "GENERAL SYSTEMS",
            roomConditionNominal = "ALL NOMINAL · 98%",
            roomStatusMonitoring = "ACTIVE BASE MONITORING",
            roomStatusNightWatch = "NIGHT WATCH PROTOCOL",
            roomStatusLunchBreak = "NOON SHIFT MONITORING",
            equipTableHeader = "COMMAND & BASE EQUIPMENT STATUS",
            equipColName = "EQUIPMENT",
            equipColCond = "COND",
            equipColMaint = "MAINTENANCE",
            equipColAvail = "STATUS",
            equipColInspect = "INSPECTED",
            equipRadarArray = "Sector G Radar Array",
            equipTelemetryRack = "Command Telemetry Servers",
            equipHvacCooling = "Bunker HVAC & Cooling",
            equipPadHydraulics = "Pad 01 Tube Hydraulics",
            equipPowerSubstation = "Base Auxiliary Power Grid",
            equipCommsRelay = "Encrypted Comms Relay",
            equipMaintCurrent = "Current",
            equipMaintScheduled = "Due 48h",
            equipMaintInProgress = "Servicing",
            equipAvailOnline = "ONLINE",
            equipAvailStandby = "STANDBY",
            equipWarnNone = "No Warnings",
            equipWarnCheckDue = "Filter Check",
            persColUnit = "UNIT / DEPARTMENT",
            persColCount = "COUNT",
            persColDuty = "DUTY STATUS",
            persColLocation = "LOCATION",
            persColSupervisor = "SUPERVISOR",
            unitKitchenMess = "Canteen & Military Kitchen",
            unitMilitaryHospital = "Military Hospital & Care",
            unitTrainingBattalion = "Training & Drill Groups",
            dutyActivePost = "ON POST",
            dutyLunchMess = "LUNCH MESS",
            dutyBarracksRest = "BARRACKS REST",
            dutyServingMeals = "SERVING MEALS",
            dutyMedicalCare = "WARD CARE",
            dutyWorkshopOps = "WORKSHOP OPS",
            patientsInCareLabel = "PATIENTS IN CARE",
            maintEquipTasksHeader = "EQUIPMENT MAINTENANCE & WORK ORDERS",
            maintStaffActivityLabel = "MAINTENANCE CREW",
            maintStaffActiveValue = "5 Mechanics Active · Bays 01–02",
            maintTaskCompletedTag = "DONE",
            maintTaskPendingTag = "PENDING",
            maintTaskActiveTag = "ACTIVE",
            maintEquipTask1 = "Pad 01 Tube Cover Hinge & Hydraulic Seal Check",
            maintEquipTask2 = "Motor Pool Bay 01: M-600 Drivetrain Service",
            maintEquipTask3 = "Hospital Backup Generator Load Verification",
            maintEquipTask4 = "Radar Cooling Loop Filter Replacement",
            mapLabelHq = "HQ",
            mapLabelBarracks = "BARRACKS",
            mapLabelTraining = "TRAINING",
            mapLabelGarage = "GARAGE",
            mapLabelRadar = "RADAR",
            mapLabelMissile = "PAD 01",
            mapLabelHospital = "HOSPITAL",
            mapLabelCanteen = "CANTEEN",
            mapActivityHeader = "LIVE BASE ACTIVITY",
            mapActivityStandard = "Standard Daytime Patrols & Drills",
            mapActivityLunch = "Noon Mess Active · Troops Dining in Canteen",
            mapActivityNight = "Night Watch · Perimeter Lit · Troops in Barracks",
            commsFeedHeader = "INTERNAL MESSAGES & BASE NOTIFICATIONS",
            commsTagAdmin = "ADMIN",
            commsTagUnit = "UNIT",
            commsTagMaint = "MAINT",
            commsTagTraining = "TRAINING",
            commsMsgAdminDay = "HQ Operations: Full daytime schedule running on time across Sectors A–H.",
            commsMsgAdminLunch = "Base Canteen: Hot lunch service open (11:45–13:30). Off-post squads rotating to mess hall.",
            commsMsgAdminNight = "Night Duty Officer: Floodlights active, perimeter watch manned, barracks quiet hours in effect.",
            commsMsgUnitHospital = "Military Hospital: 2 doctors, 2 nurses, and reception on shift; 4 patients in stable care.",
            commsMsgMaintBay = "Motor Pool: Fleet condition monitored live; Bay 01 and Bay 02 servicing operational.",
            commsMsgTrainingDrill = "Training Command: Morning conditioning and afternoon tactical drill lanes cleared."
            ),
            p9 = Phase09Strings(
                btnResetTime = "RESET TIME",
                cycleInfoLabel = "15m Day · 15m Night · 30m Full Cycle",
                labelDynamicWeather = "DYNAMIC WEATHER",
                labelWeatherEnabled = "Enable Dynamic Weather",
                labelAutoWeather = "Automatic Weather Changes",
                labelManualWeather = "WEATHER CONDITION",
                labelWeatherIntensity = "WEATHER INTENSITY",
                weatherOffTag = "OFF",
                seatAdjustTitle = "SEAT",
                seatFwd = "FWD",
                seatBack = "BACK",
                seatUp = "UP",
                seatDown = "DN",
                seatReset = "RST",
                cdSeatFwd = "Move driver seat forward",
                cdSeatBack = "Move driver seat backward",
                cdSeatUp = "Raise driver seat",
                cdSeatDown = "Lower driver seat",
                cdSeatReset = "Reset driver seat position",
                troopsLabel = "TROOPS",
                btnLoadTroops = "LOAD SQUAD",
                btnDismountTroops = "DISMOUNT",
                formationBannerTitle = "MORNING FORMATION · PARADE GROUND",
                formationPresentLabel = "PRESENT",
                formationInspectedTag = "INSPECTED",
                btnCallFormation = "CALL FORMATION",
                btnInspectFormation = "INSPECT UNITS",
                gateCheckpointTitle = "MAIN GATE CHECKPOINT INSPECTION",
                gateVehicleLabel = "VEHICLE",
                gatePassengersLabel = "PERSONNEL",
                gateCargoLabel = "SUPPLIES",
                gateApproveBtn = "APPROVE ENTRY",
                gateDenyBtn = "DENY ENTRY",
                gateIncomingQueueLabel = "INBOUND QUEUE",
                gateOutgoingQueueLabel = "OUTBOUND QUEUE",
                gateApprovedTotalLabel = "APPROVED",
                gateDeniedTotalLabel = "DENIED",
                gateOutgoingTotalLabel = "DEPARTED",
                gateNoPendingText = "No vehicle currently awaiting manual inspection at the checkpoint.",
                gateRecentIncomingHeader = "INCOMING CHECKPOINT LOG",
                gateRecentOutgoingHeader = "OUTGOING DEPARTURE LOG",
                btnCommander = "COMMANDER",
                cdCommander = "Open Commander Mode Overview",
                commanderTitle = "COMMANDER OPERATIONS CENTER",
                commanderSubtitle = "IRON BASE · LIVE INSTALLATION OVERVIEW",
                cmdTabOverview = "OVERVIEW",
                cmdTabFormation = "FORMATION",
                cmdTabWeather = "WEATHER",
                cmdTabAirfield = "AIRFIELD",
                cmdTabFleet = "FLEET & TANKS",
                cmdTabGate = "GATE TRAFFIC",
                cmdAirfieldStatusHeader = "MILITARY AIRFIELD (SEC-K) FLIGHT OPS",
                cmdHeliPhaseLabel = "HELICOPTER STATUS",
                cmdHeliAirborneYes = "AIRBORNE",
                cmdHeliAirborneNo = "ON HELIPAD",
                cmdFlightsCompletedLabel = "SORTIES LOGGED",
                cmdJumpAirfieldBtn = "GO TO AIRFIELD (SEC-K)",
                cmdFleetTanksHeader = "MILITARY FLEET, TANKS & TROOP TRANSPORTS",
                cmdTankBadge = "TANK",
                cmdTransportBadge = "TROOPS",
                cmdTotalBoardedLabel = "TROOPS ABOARD VEHICLES"
            ),
            p10 = Phase10Strings(
                introStudioPresents = "A TACTICAL 3D SIMULATION BY",
                introLiveFeedBadge = "LIVE 3D INSTALLATION COMMAND",
                introTagline = "COMMAND · LOGISTICS · NIGHT SECURITY · LIVING MILITARY BASE",
                introSkipBtn = "SKIP",
                cdIntroSkip = "Skip startup intro animation",
                settingIntroLabel = "Startup Intro Animation",
                settingIntroSubtitle = "Play cinematic base intro when launching game",
                missileCompartmentsLabel = "BAYS",
                missileCompartmentBannerFmt = "BAY",
                cmdLogisticsTitle = "LOGISTICS CONVOYS (3 FLEETS · 15 VEHICLES)",
                cmdLogisticsSupplyLabel = "Supply & Food",
                cmdLogisticsTroopLabel = "Troop Transport",
                cmdLogisticsEquipLabel = "Equipment Cargo",
                cmdLogisticsDeliveriesLabel = "Deliveries",
                cmdNightSpotlightsTitle = "NIGHT SECURITY SPOTLIGHTS",
                cmdNightSpotlightsOn = "SWEEPING",
                cmdNightSpotlightsOff = "DAYTIME STANDBY"
            ),
            u11 = Update11Strings(
                btnSummonUnits = "SUMMON UNITS",
                cdSummonUnits = "Open Commander Unit Summon Panel",
                summonPanelTitle = "COMMANDER UNIT SUMMONING",
                summonPanelSubtitle = "10 Base Units (5 Primary Teams + 5 Support Units · 160 Personnel) — sequential 2-row Parade Ground assembly.",
                btnSummonSelected = "SUMMON SELECTED",
                btnSummonAll = "SUMMON ALL UNITS",
                btnDismissSelected = "DISMISS SELECTED",
                btnDismissAll = "DISMISS ALL UNITS",
                unitStatusIdle = "ON DUTY",
                unitStatusOrdered = "ORDERED",
                unitStatusForming = "FORMING",
                unitStatusInFormation = "IN FORMATION",
                unitStatusDismissing = "RETURNING",
                autoDismissBannerPrefix = "FORMATION AUTO-DISMISS IN",
                autoDismissReturnHint = "Return to Parade Ground to hold",
                btnSalute = "SALUTE",
                cdSalute = "Perform military salute",
                settingsTabGraphics = "GRAPHICS",
                settingsTabTimeWeather = "TIME & WEATHER",
                settingsTabControlsHud = "CONTROLS & HUD",
                labelTargetFps = "TARGET FRAME RATE (FPS)",
                displayMaxHzFmt = "DISPLAY MAX",
                labelResolutionScale = "RESOLUTION SCALE",
                labelDynamicResolution = "DYNAMIC RESOLUTION SCALING",
                labelShadowQuality = "SHADOW QUALITY",
                labelViewDistance = "VIEW DISTANCE",
                labelEffectsQuality = "EFFECTS QUALITY",
                btnAutoRecommendGraphics = "AUTO-RECOMMEND FOR DEVICE",
                optOff = "OFF",
                optLow = "LOW",
                optMedium = "MEDIUM",
                optHigh = "HIGH",
                optNear = "NEAR",
                optFar = "FAR",
                optUltra = "ULTRA",
                btnCustomizeHud = "CUSTOMIZE HUD LAYOUT",
                btnRestoreDefaultHud = "RESTORE DEFAULT HUD",
                hudCustomizerTitle = "LIVE HUD LAYOUT EDITOR",
                hudCustomizerHint = "Drag controls on screen · Adjust size & opacity · Save when ready",
                labelButtonSize = "BUTTON SIZE",
                labelHudOpacity = "HUD TRANSPARENCY",
                labelCameraSensitivity = "CAMERA SENSITIVITY",
                btnSaveHudLayout = "SAVE LAYOUT",
                btnMap = "MAP",
                cdMap = "Open Enlarged Military Base Map",
                mapTitle = "IRON BASE TACTICAL MAP",
                mapSubtitle = "Pinch/Zoom or Drag to Pan · Tap any sector marker to deploy",
                mapZoomIn = "ZOOM IN",
                mapZoomOut = "ZOOM OUT",
                mapResetView = "RESET",
                mapLegendBuildings = "Core Base",
                mapLegendUnits = "Summoned Units",
                mapLegendAirfield = "Airfield (SEC-K)",
                mapLegendIndustrial = "Industrial (L–N)",
                vehicleALabel = "VEH A · PAD 01",
                vehicleBLabel = "VEH B · PAD 02",
                singleBayPrefix = "BAY"
            ),
            menu = MainMenuStrings(
                gameTitle = "IRON BASE",
                gameSubtitleAr = null,
                developerCredit = "Developed by FALCON GAMES",
                liveFeedTag = "LIVE 3D BASE FEED",
                btnContinue = "CONTINUE",
                btnNewGame = "NEW GAME",
                btnSettings = "SETTINGS",
                btnLanguage = "LANGUAGE",
                btnAbout = "ABOUT",
                btnExit = "EXIT",
                btnBackToMenu = "MENU",
                cdBackToMenu = "Return to IRON BASE Main Menu",
                continueSavedSubtitle = "Resume saved deployment",
                continueDeploySubtitle = "Enter active military base",
                newGameConfirmTitle = "START NEW GAME?",
                newGameConfirmBody = "Reset operator position to Main Gate and refresh parked vehicles? Your language, graphics, weather, and time settings will be preserved.",
                btnConfirmStart = "START NEW GAME",
                btnCancel = "CANCEL",
                exitConfirmTitle = "EXIT IRON BASE?",
                exitConfirmBody = "Your current base progress, language, weather, and time settings are saved automatically.",
                btnConfirmExit = "EXIT",
                settingsAudioLabel = "AUDIO & AMBIENCE",
                settingsAudioOn = "ACTIVE",
                settingsAudioMuted = "MUTED",
                languageSubtitle = "Language changes apply immediately across all menus, HUD overlays, and command room screens.",
                aboutTagline = "LIVE 3D MILITARY BASE SIMULATION",
                aboutStudioLabel = "DEVELOPER",
                aboutStudioValue = "FALCON GAMES",
                aboutDescription = "Command a living 3D military installation in landscape view with 11 sectors, Supply Storage, 3 persistent logistics convoys (15 vehicles), 90 soldiers, rotating night security spotlights, 9 drivable vehicles and tracked tanks, dynamic weather, and an exact 30-minute day-night cycle.",
                aboutFeature1 = "3 Persistent Logistics Fleets (15 Vehicles) & Supply Storage",
                aboutFeature2 = "90 Active Soldiers, Night Patrols & Rotating Spotlights",
                aboutFeature3 = "Upgraded Tanks, Tilted 3D Dashboard & Expanded Seat Adjust",
                aboutFeature4 = "4-Compartment Fictional Launcher & Cinematic Startup Intro",
                aboutVersionLabel = "VERSION",
                aboutVersionValue = "v${com.example.BuildConfig.VERSION_NAME}"
            )
        )

        val ARABIC = LocalizedStrings(
            language = AppLanguage.ARABIC,
            baseDesignation = "قيادة القاعدة ثلاثية الأبعاد",
            fpsUnit = "إطار/ث",
            interiorPrefix = "داخل المبنى",
            headingPrefix = "الاتجاه",
            positionPrefix = "الموقع",
            eastAbbr = "شرق",
            northAbbr = "شمال",
            cardinals = listOf("ش", "ش.شر", "شر", "ج.شر", "ج", "ج.غ", "غ", "ش.غ"),
            btnSectors = "القطاعات",
            btnSettings = "الإعدادات",
            camTps = "شخص ثالث",
            camAerial = "استطلاع جوي",
            aerialModeLabel = "استطلاع جوي",
            hintControls = "العصا اليسرى: الحركة  •  السحب يميناً: الكاميرا  •  اضغط للتفاعل",
            minimapNorth = "ش",
            minimapLabel = "الخريطة",
            panelSectorsTitle = "قطاعات القاعدة",
            sectorJumpSubtitle = "انتقال سريع",
            panelSettingsTitle = "الإعدادات والرسومات",
            labelLanguage = "اللغة / LANGUAGE",
            labelQualityPreset = "جودة الرسومات",
            labelTimeOfDay = "الإضاءة والوقت",
            labelRenderStats = "إحصائيات المحاكاة",
            statFps = "معدل الإطارات",
            statPersonnel = "الأفراد (مرئي / نشط)",
            statVehicles = "المركبات القابلة للقيادة",
            statBuildings = "المباني القابلة للدخول",
            statAnimState = "حالة حركة اللاعب",
            statDrawCalls = "عمليات الرسم",
            statTriangles = "المثلثات المرئية",
            statCulled = "القطاعات المخفية",
            statShadowMap = "خريطة الظلال",
            statLodRange = "مدى التفاصيل",
            shadowOff = "متوقف",
            shadowHard = "حاد",
            btnEquip = "تجهيز",
            btnStow = "حفظ",
            btnSit = "جلوس",
            btnStand = "وقوف",
            btnCrouch = "انحناء",
            btnRun = "ركض",
            btnWalk = "مشي",
            btnJump = "قفز",
            btnFire = "إطلاق",
            btnAim = "تصويب",
            btnReloadShort = "تلقيم",
            ammoPrefix = "الذخيرة",
            reloadingStatus = "إعادة تلقيم...",
            defaultVehicleName = "مركبة عسكرية",
            drivingModeHint = "وضع القيادة  •  اسحب الشاشة لتدوير الكاميرا",
            speedUnitKmh = "كم/س",
            steerLeft = "يسار",
            steerRight = "يمين",
            lightsOn = "الأنوار تعمل",
            lightsOff = "الأنوار",
            exitVehicle = "مغادرة المركبة",
            pedalRevLabel = "رجوع",
            pedalBrakeLabel = "فرامل",
            pedalStopShort = "توقف",
            pedalAccelLabel = "تسارع",
            pedalGasShort = "انطلاق",
            radarConsoleTitle = "لوحة تحكم الرادار والمراقبة",
            radarConsoleSubtitle = "منظومة مراقبة القاعدة الافتراضية",
            radarModes = listOf("مسح المجال الجوي", "شبكة المحيط الأمني", "نطاق الطقس"),
            statusActive = "نشط",
            statusStandby = "استعداد",
            radarDishTelemetry = "هوائي القطاع G: دوران ٢٠°/ث  •  ٤ مسارات محاكاة مستقرة",
            leaveRadarConsole = "مغادرة لوحة الرادار",
            missileConsoleTitle = "مركز قيادة الصواريخ الباليستية",
            missileConsoleSubtitle = "منظومة العرض والقيادة الافتراضية · المنصة ٠١",
            tabMainStatus = "الحالة الرئيسية",
            tabBaseMap = "خريطة القاعدة",
            tabUnitStatus = "حالة الوحدات",
            tabCommsBrief = "الاتصالات والإيجاز",
            mainStatusHeader = "نظرة عامة على عمليات غرفة القيادة",
            roomActivityLabel = "نشاط الغرفة",
            roomActivityValue = "٧ أفراد في الخدمة",
            equipConditionLabel = "جاهزية المعدات",
            simStatusLabel = "حالة العرض",
            weatherEnvHeader = "الظروف البيئية للقاعدة",
            envTempLabel = "درجة الحرارة",
            envWindLabel = "الرياح الصحراوية",
            envVisLabel = "مدى الرؤية",
            envClearValue = "صافية ١٤ كم",
            envPowerGridLabel = "شبكة الطاقة",
            envNominalValue = "مستقرة ٩٩٪",
            equipPanelPower = "وحدة الطاقة الاحتياطية",
            equipPanelCooling = "تبريد الأجهزة",
            equipPanelTelemetry = "مصفوفة الشاشات",
            equipPanelComms = "رابط اتصال القاعدة",
            baseMapTitle = "خريطة قطاعات القاعدة الحية (افتراضية)",
            baseMapLegend = "أخضر: مستقر  •  كهرماني: دورية نشطة  •  برتقالي: عرض المنصة ٠١",
            unitStatusTitle = "جاهزية وحدات الحامية وتنبيهات الصيانة",
            unitGateSecurity = "وحدة أمن البوابة الرئيسية",
            unitPerimeterPatrol = "دوريات المحيط وأبراج المراقبة",
            unitAirDefense = "رادار ودفاع القطاع G",
            unitMotorPool = "مرآب المركبات ومنصات الصيانة",
            unitStrategicCmd = "قيادة القطاع H ومنصة العرض",
            unitReadyTag = "جاهز ١٠٠٪",
            unitActiveTag = "في دورية",
            unitServicingTag = "قيد الصيانة",
            maintNoticeHeader = "إشعارات الصيانة المجدولة",
            maintNotice1 = "• منصة الصيانة ٠١: فحص دوري للمحرك والهيكل قيد التنفيذ",
            maintNotice2 = "• عربة العرض بالقطاع H: اجتياز فحص الرفع الهيدروليكي بنجاح",
            commsHeader = "مراقبة الاتصالات ومؤشر الإشارة",
            commsChannel1 = "قناة ٠١  شبكة قيادة القاعدة",
            commsChannel2 = "قناة ٠٢  البوابة والمحيط الأمني",
            commsChannel3 = "قناة ٠٣  المرآب وغرفة الرادار",
            commsEncryptedTag = "متصل",
            commsSyncedTag = "متزامن",
            missionBriefHeader = "إيجاز المحاكاة الافتراضية",
            missionBriefBody = "مرحباً بك في غرفة قيادة القطاع H. يمكنك متابعة شاشات حالة القاعدة وجاهزية الوحدات، أو تشغيل العرض السينمائي المرئي لرفع العربة وصعود النموذج الافتراضي من المنصة ٠١.",
            launchStepIdle = "الخطوة ١: تفعيل وضع العرض السينمائي الافتراضي.",
            launchStepArmed = "الخطوة ٢: تأكيد بدء العد التنازلي (٥ ثوانٍ) وعرض العربة.",
            launchStepCountdown = "تجهيز الكاميرا الخارجية للعربة — سيبدأ العرض حالاً...",
            launchStepComplete = "اكتمل العرض السينمائي المرئي بنجاح.",
            launchHintNote = "عرض بصري افتراضي: ترفع العربة المنصة، ينفصل النموذج ويصعد للأعلى ثم تعود الكاميرا.",
            btnArmSim = "تفعيل العرض",
            btnInitiateVisual = "بدء العرض السينمائي",
            btnAbort = "إلغاء",
            btnCancelCountdown = "إيقاف العد التنازلي",
            btnLeaveConsole = "مغادرة اللوحة",
            cinematicBannerApproach = "عرض سينمائي · عربة المنصة ٠١",
            cinematicBannerPresent = "رفع منصة العرض · تجهيز مرئي",
            cinematicBannerSeparate = "انفصال استعراضي · وقفة تمهيدية",
            cinematicBannerAscent = "صعود مرئي · عرض الدفع الافتراضي",
            cinematicBannerReturn = "العودة إلى مركز القيادة",
            altitudePrefix = "الارتفاع",
            metersUnit = "م",
            elevationPrefix = "زاوية الرفع",
            maintBayFallback = "منصة الصيانة",
            maintBaySubtitle = "الفحص الميداني وصيانة مركبات القاعدة",
            maintOverall = "الجاهزية العامة",
            maintChassis = "الهيكل ونظام التعليق",
            maintDrivetrain = "ناقل الحركة والسوائل",
            maintElectronics = "الإلكترونيات والأنوار",
            maintServicingInProgress = "جاري تنفيذ الصيانة...",
            maintUnitReady = "الوحدة جاهزة ١٠٠٪",
            maintRepairing = "جاري الإصلاح...",
            maintStartBtn = "بدء الصيانة",
            maintLeaveBtn = "مغادرة المنصة",
            cdClose = "إغلاق اللوحة",
            cdHudToggle = "إظهار أو إخفاء الواجهة",
            cdSectors = "فتح قائمة القطاعات",
            cdSettings = "فتح الإعدادات",
            cdCameraToggle = "تبديل وضع الكاميرا",
            cdAudioToggle = "كتم أو تشغيل الصوت",
            cdResetView = "إعادة ضبط الكاميرا",
            cdInteract = "تفاعل",
            cdJump = "قفز",
            cdCrouch = "انحناء",
            cdSit = "جلوس",
            cdWeaponToggle = "تجهيز أو حفظ السلاح",
            cdSprint = "تبديل الركض",
            cdFire = "إطلاق",
            cdAim = "تصويب",
            cdReload = "إعادة تلقيم",
            cdSteerLeft = "توجيه لليسار",
            cdSteerRight = "توجيه لليمين",
            cdVehicleLights = "تشغيل أو إطفاء الأنوار",
            cdExitVehicle = "مغادرة المركبة",
            camCockpit = "قمرة القيادة",
            camVehicleTps = "منظور خارجي",
            cockpitModeHint = "منظور قمرة القيادة  •  اسحب للنظر يميناً ويساراً",
            signalLeftShort = "يسار",
            signalRightShort = "يمين",
            dashRpm = "دورات",
            dashFuel = "وقود",
            dashTemp = "حرارة",
            dashBatt = "بطارية",
            dashCond = "الحالة",
            dashBrakeTag = "فرامل",
            dashLowFuelTag = "وقود منخفض",
            dashServiceTag = "صيانة",
            cdSwitchVehicleCam = "التبديل بين قمرة القيادة والمنظور الخارجي",
            cdLeftTurnSignal = "تشغيل أو إطفاء إشارة الانعطاف اليسرى",
            cdRightTurnSignal = "تشغيل أو إطفاء إشارة الانعطاف اليمنى",
            nightPhaseAssembly = "الروتين الليلي · الاصطفاف المسائي",
            nightPhaseHandover = "الروتين الليلي · تسليم الأسلحة للمستودع",
            nightPhaseToBarracks = "الروتين الليلي · العودة إلى الثكنات",
            nightPhaseOvernight = "المناوبة الليلية · راحة الجنود بالثكنات",
            nightPhaseWakeup = "إيقاظ الصباح · العودة إلى المواقع",
            nightStoredLabel = "مخزّن",
            nightSleepingLabel = "في الراحة",
            nightGuardsLabel = "في الحراسة",
            nightRoutineHeader = "حالة جدول القاعدة",
            tabOverviewAlerts = "نظرة عامة",
            tabMapWeather = "الخريطة والطقس",
            tabUnitsPersonnel = "الوحدات والأفراد",
            tabFleetMaint = "الأسطول والصيانة",
            tabCommsDiag = "الاتصالات والفحص",
            tabScheduleBrief = "الجدول والإيجاز",
            alertsHeader = "التنبيهات العامة للمحاكاة",
            alertNightActive = "• الروتين الليلي نشط: الحراس في مواقعهم والجنود بالثكنات",
            alertPadReady = "• عربة المنصة ٠١ الأسطوانية الرئيسية: جاهزة للعرض المرئي",
            alertPerimeterClear = "• أبراج المراقبة والبوابة الرئيسية: الوضع آمن تماماً",
            alertPowerStable = "• المولدات الاحتياطية وكشافات القاعدة: تعمل باستقرار",
            personnelHeader = "حالة الأفراد وسكن الثكنات",
            personnelOnDutyLabel = "مناوبة الأمن والقيادة",
            personnelTrainingLabel = "مجموعات التدريب الميداني",
            personnelBarracksLabel = "أسرّة الثكنات المشغولة",
            personnelArmoryLabel = "الأسلحة المحفوظة بالمستودع",
            fleetStatusHeader = "حالة أسطول المركبات الحية",
            fleetColVehicle = "المركبة",
            fleetColFuel = "الوقود",
            fleetColCond = "الحالة",
            fleetColStatus = "الوضع",
            fleetStateDriven = "قيد القيادة",
            fleetStateParked = "متوقفة",
            fleetLightsTag = "أنوار",
            maintReportsHeader = "تقارير الصيانة والفحص الدوري",
            maintNotice3 = "• مستودع أسلحة الثكنات: تم التحقق من حوامل التخزين الليلي",
            diagnosticsHeader = "فحص وتشخيص أنظمة القيادة",
            diagHydraulics = "الرفع الهيدروليكي للعربة",
            diagOptics = "تتبع الكاميرات الخارجية",
            diagTelemetryBus = "ناقل البيانات الافتراضي",
            diagRadarSync = "رابط رادار القطاع G",
            scheduleHeader = "جدول التدريب والعمليات اليومي",
            schedSlot1 = "٠٦:٣٠  الاستيقاظ والاصطفاف الصباحي (ساحة العرض)",
            schedSlot2 = "٠٨:٠٠  اللياقة البدنية وتشكيلات التدريب",
            schedSlot3 = "١١:٤٥  روتين الغداء اليومي وتقديم الوجبات (مطعم القاعدة)",
            schedSlot4 = "١٥:٠٠  سلامة ميدان التدريب وإيجاز القطاع H",
            schedSlot5 = "٢٠:٠٠  الاصطفاف المسائي، تسليم الأسلحة والراحة بالثكنات",
            p6 = Phase06Strings(
                labelTimeProgression = "نظام الوقت",
            labelAutoProgression = "التقدم التلقائي للوقت",
            btnPauseTime = "إيقاف",
            btnResumeTime = "استئناف",
            labelManualTime = "ضبط الوقت يدوياً (٢٤ ساعة)",
            labelQuickPresets = "أوقات سريعة",
            timeStatusLive = "تلقائي",
            timeStatusPaused = "متوقف",
            timeStatusManual = "يدوي",
            lunchBannerTitle = "روتين الغداء اليومي · مطعم القاعدة",
            lunchDiningLabel = "يتناولون الطعام",
            lunchQueueLabel = "طابور التقديم",
            cinematicBannerCover = "فتح غطاء أنبوب الإطلاق",
            cinematicBannerEmerging = "خروج الصاروخ الافتراضي من الأنبوب",
            coverOpenPrefix = "الغطاء",
            tabRoomOverview = "الغرفة",
            tabEquipmentStatus = "المعدات",
            tabPersonnelInfo = "الأفراد",
            tabMaintenanceReports = "الصيانة",
            tabBaseOverview = "القاعدة",
            tabCommsAlerts = "الاتصالات",
            roomNameLabel = "المنشأة",
            roomNameValue = "غرفة قيادة القطاع H",
            roomClockDateLabel = "ساعة وتاريخ القاعدة",
            roomPersonnelInRoomLabel = "الأفراد داخل الغرفة",
            roomConditionLabel = "الحالة العامة للأنظمة",
            roomConditionNominal = "مستقرة بالكامل · ٩٨٪",
            roomStatusMonitoring = "مراقبة نشطة للقاعدة",
            roomStatusNightWatch = "بروتوكول المناوبة الليلية",
            roomStatusLunchBreak = "مناوبة فترة الغداء",
            equipTableHeader = "حالة معدات غرفة القيادة والقاعدة",
            equipColName = "المعدة",
            equipColCond = "الحالة",
            equipColMaint = "الصيانة",
            equipColAvail = "التوفر",
            equipColInspect = "آخر فحص",
            equipRadarArray = "مصفوفة رادار القطاع G",
            equipTelemetryRack = "خوادم بيانات القيادة",
            equipHvacCooling = "التبريد والتهوية",
            equipPadHydraulics = "هيدروليك أنبوب المنصة ٠١",
            equipPowerSubstation = "شبكة الطاقة الاحتياطية",
            equipCommsRelay = "مرحل الاتصالات المشفر",
            equipMaintCurrent = "محدثة",
            equipMaintScheduled = "بعد ٤٨س",
            equipMaintInProgress = "قيد الخدمة",
            equipAvailOnline = "يعمل",
            equipAvailStandby = "استعداد",
            equipWarnNone = "لا تحذيرات",
            equipWarnCheckDue = "فحص مرشح",
            persColUnit = "الوحدة / القسم",
            persColCount = "العدد",
            persColDuty = "حالة الخدمة",
            persColLocation = "الموقع",
            persColSupervisor = "المشرف",
            unitKitchenMess = "المطعم والمطبخ العسكري",
            unitMilitaryHospital = "المستشفى العسكري والعناية",
            unitTrainingBattalion = "مجموعات التدريب الميداني",
            dutyActivePost = "في الموقع",
            dutyLunchMess = "غداء بالمطعم",
            dutyBarracksRest = "راحة بالثكنات",
            dutyServingMeals = "تقديم الوجبات",
            dutyMedicalCare = "رعاية طبية",
            dutyWorkshopOps = "أعمال الورشة",
            patientsInCareLabel = "المرضى تحت الرعاية",
            maintEquipTasksHeader = "سجلات صيانة المعدات والمهام",
            maintStaffActivityLabel = "طاقم الصيانة",
            maintStaffActiveValue = "٥ فنيين نشطين · المنصتين ٠١–٠٢",
            maintTaskCompletedTag = "مكتمل",
            maintTaskPendingTag = "معلق",
            maintTaskActiveTag = "قيد التنفيذ",
            maintEquipTask1 = "فحص مفصلة غطاء أنبوب المنصة ٠١ والنظام الهيدروليكي",
            maintEquipTask2 = "منصة الصيانة ٠١: فحص ناقل حركة الشاحنة M-600",
            maintEquipTask3 = "اختبار المولد الاحتياطي للمستشفى العسكري",
            maintEquipTask4 = "استبدال مرشح دائرة تبريد الرادار",
            mapLabelHq = "القيادة",
            mapLabelBarracks = "الثكنات",
            mapLabelTraining = "التدريب",
            mapLabelGarage = "المرآب",
            mapLabelRadar = "الرادار",
            mapLabelMissile = "المنصة ٠١",
            mapLabelHospital = "المستشفى",
            mapLabelCanteen = "المطعم",
            mapActivityHeader = "النشاط الحي للقاعدة",
            mapActivityStandard = "دوريات وتدريبات نهارية اعتيادية",
            mapActivityLunch = "وقت الغداء نشط · الجنود يتناولون الطعام بالمطعم",
            mapActivityNight = "المناوبة الليلية · إضاءة المحيط · راحة بالثكنات",
            commsFeedHeader = "الرسائل الداخلية وإشعارات القاعدة",
            commsTagAdmin = "إدارة",
            commsTagUnit = "وحدة",
            commsTagMaint = "صيانة",
            commsTagTraining = "تدريب",
            commsMsgAdminDay = "عمليات القيادة: الجدول النهاري يسير بانتظام في جميع القطاعات A–H.",
            commsMsgAdminLunch = "مطعم القاعدة: تقديم وجبة الغداء مفتوح (١١:٤٥–١٣:٣٠) وتناوب الأفراد قيد التنفيذ.",
            commsMsgAdminNight = "ضابط المناوبة الليلية: الكشافات تعمل والحراسة منتشرة وساعات الهدوء مفعلة بالثكنات.",
            commsMsgUnitHospital = "المستشفى العسكري: طبيبان وممرضان وموظف استقبال في الخدمة؛ ٤ مرضى بحالة مستقرة.",
            commsMsgMaintBay = "مرآب المركبات: مراقبة حالة الأسطول حية والمنصتان ٠١ و٠٢ قيد التشغيل.",
            commsMsgTrainingDrill = "قيادة التدريب: مسارات اللياقة الصباحية والتدريب التكتيكي مؤمّنة وجاهزة."
            ),
            p9 = Phase09Strings(
                btnResetTime = "إعادة ضبط الوقت",
                cycleInfoLabel = "١٥ د نهار · ١٥ د ليل · ٣٠ د دورة كاملة",
                labelDynamicWeather = "الطقس الديناميكي",
                labelWeatherEnabled = "تفعيل الطقس الديناميكي",
                labelAutoWeather = "تغير الطقس التلقائي",
                labelManualWeather = "حالة الطقس",
                labelWeatherIntensity = "شدة الطقس",
                weatherOffTag = "متوقف",
                seatAdjustTitle = "المقعد",
                seatFwd = "أمام",
                seatBack = "خلف",
                seatUp = "أعلى",
                seatDown = "أسفل",
                seatReset = "ضبط",
                cdSeatFwd = "تحريك مقعد السائق للأمام",
                cdSeatBack = "تحريك مقعد السائق للخلف",
                cdSeatUp = "رفع مقعد السائق",
                cdSeatDown = "خفض مقعد السائق",
                cdSeatReset = "إعادة ضبط مقعد السائق",
                troopsLabel = "الجنود",
                btnLoadTroops = "صعود الجنود",
                btnDismountTroops = "نزول الجنود",
                formationBannerTitle = "الطابور الصباحي · ساحة العرض المركزية",
                formationPresentLabel = "الحضور",
                formationInspectedTag = "تم التفتيش",
                btnCallFormation = "استدعاء الطابور",
                btnInspectFormation = "تفتيش الوحدات",
                gateCheckpointTitle = "نقطة تفتيش البوابة الرئيسية",
                gateVehicleLabel = "المركبة",
                gatePassengersLabel = "الأفراد",
                gateCargoLabel = "الإمدادات",
                gateApproveBtn = "موافقة الدخول",
                gateDenyBtn = "رفض الدخول",
                gateIncomingQueueLabel = "طابور الدخول",
                gateOutgoingQueueLabel = "طابور الخروج",
                gateApprovedTotalLabel = "موافق عليه",
                gateDeniedTotalLabel = "مرفوض",
                gateOutgoingTotalLabel = "غادروا القاعدة",
                gateNoPendingText = "لا توجد مركبة بانتظار التفتيش اليدوي عند البوابة حالياً.",
                gateRecentIncomingHeader = "سجل المركبات الداخلة",
                gateRecentOutgoingHeader = "سجل المركبات الخارجة",
                btnCommander = "القائد",
                cdCommander = "فتح مركز عمليات القائد",
                commanderTitle = "مركز عمليات قائد القاعدة",
                commanderSubtitle = "القاعدة الحديدية · متابعة مباشرة للأنظمة",
                cmdTabOverview = "نظرة عامة",
                cmdTabFormation = "الطابور",
                cmdTabWeather = "الطقس",
                cmdTabAirfield = "المطار",
                cmdTabFleet = "الأسطول والدبابات",
                cmdTabGate = "حركة البوابة",
                cmdAirfieldStatusHeader = "عمليات المطار العسكري (قطاع K)",
                cmdHeliPhaseLabel = "حالة المروحية",
                cmdHeliAirborneYes = "في الجو",
                cmdHeliAirborneNo = "على المهبط",
                cmdFlightsCompletedLabel = "الرحلات المسجلة",
                cmdJumpAirfieldBtn = "الانتقال إلى المطار (قطاع K)",
                cmdFleetTanksHeader = "الأسطول العسكري والدبابات ونقل الجنود",
                cmdTankBadge = "دبابة",
                cmdTransportBadge = "جنود",
                cmdTotalBoardedLabel = "الجنود داخل المركبات"
            ),
            p10 = Phase10Strings(
                introStudioPresents = "محاكاة عسكرية ثلاثية الأبعاد من",
                introLiveFeedBadge = "قيادة القاعدة العسكرية الحية",
                introTagline = "القيادة · الإمداد والتموين · الأمن الليلي · قاعدة عسكرية نابضة بالحياة",
                introSkipBtn = "تخطي",
                cdIntroSkip = "تخطي العرض السينمائي الافتتاحي",
                settingIntroLabel = "العرض السينمائي عند التشغيل",
                settingIntroSubtitle = "تشغيل مشهد المقدمة ثلاثي الأبعاد عند فتح اللعبة",
                missileCompartmentsLabel = "الحجرات",
                missileCompartmentBannerFmt = "حجرة",
                cmdLogisticsTitle = "قوافل الإمداد (٣ أساطيل · ١٥ مركبة)",
                cmdLogisticsSupplyLabel = "التموين والغذاء",
                cmdLogisticsTroopLabel = "نقل الجنود",
                cmdLogisticsEquipLabel = "المعدات والإمداد",
                cmdLogisticsDeliveriesLabel = "التسليمات",
                cmdNightSpotlightsTitle = "كشافات الأمن الليلي الدوّارة",
                cmdNightSpotlightsOn = "مسح نشط",
                cmdNightSpotlightsOff = "استعداد نهاري"
            ),
            u11 = Update11Strings(
                btnSummonUnits = "استدعاء الوحدات",
                cdSummonUnits = "فتح لوحة استدعاء الوحدات العسكرية",
                summonPanelTitle = "إدارة واستدعاء وحدات القاعدة",
                summonPanelSubtitle = "10 وحدات عسكرية (5 فرق رئيسية + 5 وحدات دعم · 160 فرداً) — تجمع متسلسل بصفّين في ساحة العرض المركزية.",
                btnSummonSelected = "استدعاء المحدد",
                btnSummonAll = "استدعاء جميع الوحدات",
                btnDismissSelected = "انصراف المحدد",
                btnDismissAll = "انصراف جميع الوحدات",
                unitStatusIdle = "في الخدمة",
                unitStatusOrdered = "تم الأمر",
                unitStatusForming = "قيد التجمع",
                unitStatusInFormation = "في التشكيل",
                unitStatusDismissing = "عائد للخدمة",
                autoDismissBannerPrefix = "انصراف تلقائي للتشكيل خلال",
                autoDismissReturnHint = "عُد لساحة العرض للإبقاء على التشكيل",
                btnSalute = "تحية",
                cdSalute = "أداء التحية العسكرية",
                settingsTabGraphics = "الرسوميات",
                settingsTabTimeWeather = "الوقت والطقس",
                settingsTabControlsHud = "التحكم والواجهة",
                labelTargetFps = "معدل الإطارات المستهدف (FPS)",
                displayMaxHzFmt = "أقصى تردد للشاشة",
                labelResolutionScale = "مقياس الدقة",
                labelDynamicResolution = "تحجيم الدقة الديناميكي",
                labelShadowQuality = "جودة الظلال",
                labelViewDistance = "مسافة الرؤية",
                labelEffectsQuality = "جودة المؤثرات",
                btnAutoRecommendGraphics = "ضبط تلقائي مناسب للجهاز",
                optOff = "إيقاف",
                optLow = "منخفض",
                optMedium = "متوسط",
                optHigh = "عالي",
                optNear = "قريب",
                optFar = "بعيد",
                optUltra = "فائق",
                btnCustomizeHud = "تخصيص مواقع أزرار الواجهة",
                btnRestoreDefaultHud = "استعادة الواجهة الافتراضية",
                hudCustomizerTitle = "محرر واجهة التحكم المباشر",
                hudCustomizerHint = "اسحب الأزرار على الشاشة · عدّل الحجم والشفافية · ثم احفظ التخطيط",
                labelButtonSize = "حجم الأزرار",
                labelHudOpacity = "شفافية الواجهة",
                labelCameraSensitivity = "حساسية الكاميرا",
                btnSaveHudLayout = "حفظ التخطيط",
                btnMap = "الخريطة",
                cdMap = "فتح خريطة القاعدة العسكرية المكبرة",
                mapTitle = "خريطة القاعدة الحديدية التكتيكية",
                mapSubtitle = "اسحب للتحريك أو كبّر للتفاصيل · اضغط على أي قطاع للانتقال",
                mapZoomIn = "تكبير",
                mapZoomOut = "تصغير",
                mapResetView = "إعادة ضبط",
                mapLegendBuildings = "القاعدة الأساسية",
                mapLegendUnits = "الوحدات المصطفة",
                mapLegendAirfield = "المطار (K)",
                mapLegendIndustrial = "المصانع والمخازن (L–N)",
                vehicleALabel = "عربة A · منصة ٠١",
                vehicleBLabel = "عربة B · منصة ٠٢",
                singleBayPrefix = "حجرة"
            ),
            menu = MainMenuStrings(
                gameTitle = "IRON BASE",
                gameSubtitleAr = "القاعدة الحديدية",
                developerCredit = "تطوير FALCON GAMES",
                liveFeedTag = "بث ثلاثي الأبعاد حي للقاعدة",
                btnContinue = "متابعة اللعب",
                btnNewGame = "لعبة جديدة",
                btnSettings = "الإعدادات",
                btnLanguage = "اللغة",
                btnAbout = "حول اللعبة",
                btnExit = "خروج",
                btnBackToMenu = "القائمة",
                cdBackToMenu = "العودة إلى القائمة الرئيسية",
                continueSavedSubtitle = "استئناف الموقع المحفوظ",
                continueDeploySubtitle = "دخول القاعدة العسكرية النشطة",
                newGameConfirmTitle = "بدء لعبة جديدة؟",
                newGameConfirmBody = "سيتم إعادة موقع الجندي إلى البوابة الرئيسية وتحديث المركبات، مع الحفاظ على إعدادات اللغة والرسوميات والطقس والوقت.",
                btnConfirmStart = "بدء لعبة جديدة",
                btnCancel = "إلغاء",
                exitConfirmTitle = "الخروج من IRON BASE؟",
                exitConfirmBody = "تم حفظ تقدمك الحالي وإعدادات اللغة والطقس والوقت تلقائياً.",
                btnConfirmExit = "خروج",
                settingsAudioLabel = "الصوت والأجواء المحيطة",
                settingsAudioOn = "مُفعّل",
                settingsAudioMuted = "مكتوم",
                languageSubtitle = "تُطبّق تغييرات اللغة فوراً على القائمة الرئيسية وواجهات اللعب وشاشات غرفة القيادة.",
                aboutTagline = "محاكاة قاعدة عسكرية ثلاثية الأبعاد حية",
                aboutStudioLabel = "الاستوديو المطوّر",
                aboutStudioValue = "FALCON GAMES",
                aboutDescription = "تولّ قيادة قاعدة عسكرية ثلاثية الأبعاد حية بالوضع الأفقي مع ١١ قطاعاً ومخزن تموين و٣ أساطيل إمداد دائمة (١٥ مركبة) و٩٠ جندياً وكشافات أمن ليلي دوّارة و٩ مركبات ودبابات قابلة للقيادة وطقس ديناميكي ودورة نهار وليل ٣٠ دقيقة.",
                aboutFeature1 = "٣ أساطيل إمداد دائمة (١٥ مركبة) ومخزن تموين وغذاء",
                aboutFeature2 = "٩٠ جندياً ودوريات ليلية وكشافات أمنية دوّارة",
                aboutFeature3 = "دبابات محسّنة ولوحة عدادات مائلة ومقعد سائق أوسع",
                aboutFeature4 = "منصة عرض ٤ حجرات وعرض افتتاحي سينمائي قابل للتخطي",
                aboutVersionLabel = "الإصدار",
                aboutVersionValue = "الإصدار ${com.example.BuildConfig.VERSION_NAME}"
            )
        )

        fun forLanguage(lang: AppLanguage): LocalizedStrings =
            if (lang == AppLanguage.ARABIC) ARABIC else ENGLISH
    }
}

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.ENGLISH }
val LocalAppStrings = staticCompositionLocalOf { LocalizedStrings.ENGLISH }
