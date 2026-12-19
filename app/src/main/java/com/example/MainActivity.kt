package com.example

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.AdvancedGraphicsPreferences
import com.example.engine.GameProgressPreferences
import com.example.engine.HudLayoutPreferences
import com.example.engine.TimePreferences
import com.example.engine.WeatherPreferences
import com.example.ui.AppLanguage
import com.example.ui.AppScreenMode
import com.example.ui.BaseSimulationViewModel
import com.example.ui.IronBaseIntroOverlay
import com.example.ui.IronBaseMainMenuOverlay
import com.example.ui.LanguagePreferences
import com.example.ui.LocalAppLanguage
import com.example.ui.LocalAppStrings
import com.example.ui.LocalizedStrings
import com.example.ui.MilitaryBaseViewport
import com.example.ui.TacticalHudOverlay
import com.example.ui.theme.MilitaryBaseTheme

class MainActivity : ComponentActivity() {

    private val viewModel: BaseSimulationViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Enforce Landscape-only orientation permanently across Main Menu, Sub-Menus, and Gameplay
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        enableEdgeToEdge()
        configureImmersiveMode()

        // Restore persisted Language, 24h Time Progression, Dynamic Weather, Saved Progress, Advanced Graphics & HUD Layout
        val maxRefreshHz = detectMaxDisplayRefreshRateHz()
        viewModel.initLanguage(LanguagePreferences.load(this))
        viewModel.initTimeSettings(TimePreferences.load(this))
        viewModel.initWeatherSettings(WeatherPreferences.load(this))
        viewModel.initGameProgress(GameProgressPreferences.load(this))
        viewModel.initAdvancedGraphics(AdvancedGraphicsPreferences.load(this, maxRefreshHz), maxRefreshHz)
        viewModel.initHudLayout(HudLayoutPreferences.load(this))

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val strings = LocalizedStrings.forLanguage(uiState.language)
            val isIntro = uiState.screenMode == AppScreenMode.INTRO_CINEMATIC
            val isMainMenu = uiState.screenMode == AppScreenMode.MAIN_MENU
            val isGameplay = uiState.screenMode == AppScreenMode.GAMEPLAY

            LaunchedEffect(uiState.screenMode) {
                if (uiState.screenMode != AppScreenMode.INTRO_CINEMATIC) {
                    GameProgressPreferences.markFirstLaunchIntroCompleted(this@MainActivity)
                }
            }

            MilitaryBaseTheme(isArabic = uiState.language == AppLanguage.ARABIC) {
                CompositionLocalProvider(
                    LocalAppLanguage provides uiState.language,
                    LocalAppStrings provides strings
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Single shared real-time OpenGL ES 3.0 Military Base — drives Intro, Live Main Menu & Gameplay!
                        MilitaryBaseViewport(
                            controller = viewModel.tpsController,
                            audioEngine = viewModel.audioEngine,
                            worldTimeController = viewModel.worldTimeController,
                            weatherController = viewModel.weatherController,
                            graphicsQuality = uiState.graphicsQuality,
                            advancedGraphics = uiState.advancedGraphics,
                            timeOfDay = uiState.timeOfDay,
                            language = uiState.language,
                            isMainMenuActive = isMainMenu || isIntro,
                            onTelemetryUpdate = viewModel::onTelemetryUpdate,
                            onRendererReady = { renderer ->
                                viewModel.onStartCommandMeeting = renderer::startCommandMeetingAsync
                                viewModel.onEndCommandMeeting = renderer::endCommandMeetingAsync
                                viewModel.onTriggerOfficialVisit = renderer::triggerOfficialVisitAsync
                                viewModel.onCompleteOfficialVisit = renderer::completeOfficialVisitAsync
                                viewModel.onTriggerBreakdown = renderer::triggerMaintenanceBreakdownAsync
                                viewModel.onDispatchRepair = renderer::dispatchMaintenanceRepairAsync
                                viewModel.onSetMaintenanceAuto = renderer::setMaintenanceAutoAsync
                                viewModel.onSetMaintenanceFreq = renderer::setMaintenanceFreqAsync
                                viewModel.onCaptureScheduleSnapshot = renderer::captureScheduleSnapshot
                                viewModel.onRestoreScheduleSnapshot = renderer::restoreScheduleSnapshotAsync
                                viewModel.applyPendingScheduleRestoreIfReady()
                            }
                        )

                        // Phase 10 + Update 12: Landscape-Only 5-Scene Cinematic Startup Intro over the Live 3D Military Base
                        AnimatedVisibility(
                            visible = isIntro,
                            enter = fadeIn(tween(240)),
                            exit = fadeOut(tween(420))
                        ) {
                            IronBaseIntroOverlay(
                                introElapsedSec = uiState.introElapsedSec,
                                onSkip = {
                                    GameProgressPreferences.markFirstLaunchIntroCompleted(this@MainActivity)
                                    viewModel.skipOrFinishIntro()
                                }
                            )
                        }

                        // IRON BASE — Live 3D Military Base Main Menu Overlay (FALCON GAMES)
                        AnimatedVisibility(
                            visible = isMainMenu,
                            enter = fadeIn(tween(320)),
                            exit = fadeOut(tween(220))
                        ) {
                            IronBaseMainMenuOverlay(
                                uiState = uiState,
                                onContinueGame = {
                                    val saved = viewModel.continueGame()
                                    persistProgress(saved)
                                },
                                onNewGame = {
                                    val fresh = viewModel.startNewGame()
                                    persistProgress(fresh)
                                },
                                onSelectQuality = { quality ->
                                    viewModel.setGraphicsQuality(quality)
                                    GameProgressPreferences.saveSettingsOnly(
                                        this@MainActivity,
                                        quality,
                                        viewModel.uiState.value.isAudioMuted
                                    )
                                },
                                onSelectTimeOfDay = { tod ->
                                    TimePreferences.save(this@MainActivity, viewModel.setTimeOfDay(tod))
                                },
                                onSetAutoTimeProgression = { enabled ->
                                    TimePreferences.save(this@MainActivity, viewModel.setAutoTimeProgression(enabled))
                                },
                                onToggleTimePaused = {
                                    TimePreferences.save(this@MainActivity, viewModel.toggleTimePaused())
                                },
                                onSetManualTimeHours = { hours ->
                                    TimePreferences.save(this@MainActivity, viewModel.setManualTimeHours(hours))
                                },
                                onResetWorldTime = {
                                    TimePreferences.save(this@MainActivity, viewModel.resetWorldTime())
                                },
                                onSetWeatherEnabled = { enabled ->
                                    WeatherPreferences.save(this@MainActivity, viewModel.setWeatherEnabled(enabled))
                                },
                                onSetWeatherAuto = { auto ->
                                    WeatherPreferences.save(this@MainActivity, viewModel.setWeatherAutoChanges(auto))
                                },
                                onSelectWeatherCondition = { cond ->
                                    WeatherPreferences.save(this@MainActivity, viewModel.setWeatherManualCondition(cond))
                                },
                                onSetWeatherIntensity = { intensity ->
                                    WeatherPreferences.save(this@MainActivity, viewModel.setWeatherIntensity(intensity))
                                },
                                onSelectLanguage = { lang ->
                                    LanguagePreferences.save(this@MainActivity, lang)
                                    viewModel.setLanguage(lang)
                                },
                                onToggleAudioMute = {
                                    viewModel.toggleAudioMute()
                                    GameProgressPreferences.saveSettingsOnly(
                                        this@MainActivity,
                                        viewModel.uiState.value.graphicsQuality,
                                        viewModel.uiState.value.isAudioMuted,
                                        viewModel.uiState.value.introCinematicEnabled
                                    )
                                },
                                onSetIntroEnabled = { enabled ->
                                    viewModel.setIntroCinematicEnabled(enabled)
                                    GameProgressPreferences.saveSettingsOnly(
                                        this@MainActivity,
                                        viewModel.uiState.value.graphicsQuality,
                                        viewModel.uiState.value.isAudioMuted,
                                        enabled,
                                        viewModel.uiState.value.introPlayMode
                                    )
                                },
                                onSetIntroPlayMode = { mode ->
                                    viewModel.setIntroPlayMode(mode)
                                    GameProgressPreferences.saveSettingsOnly(
                                        this@MainActivity,
                                        viewModel.uiState.value.graphicsQuality,
                                        viewModel.uiState.value.isAudioMuted,
                                        viewModel.uiState.value.introCinematicEnabled,
                                        mode
                                    )
                                },
                                onExitApp = {
                                    persistAllState()
                                    finish()
                                }
                            )
                        }

                        // Full Gameplay Tactical HUD Overlay (restored seamlessly when Continue or New Game is chosen)
                        AnimatedVisibility(
                            visible = isGameplay,
                            enter = fadeIn(tween(220)),
                            exit = fadeOut(tween(180))
                        ) {
                            TacticalHudOverlay(
                                uiState = uiState,
                                onJoystickMove = viewModel.tpsController::setJoystickInput,
                                onTogglePanel = viewModel::togglePanel,
                                onClosePanel = viewModel::closePanel,
                                onSelectSector = viewModel::teleportToSector,
                                onSelectQuality = { quality ->
                                    viewModel.setGraphicsQuality(quality)
                                    GameProgressPreferences.saveSettingsOnly(
                                        this@MainActivity,
                                        quality,
                                        viewModel.uiState.value.isAudioMuted
                                    )
                                },
                                onSelectTimeOfDay = { tod ->
                                    TimePreferences.save(this@MainActivity, viewModel.setTimeOfDay(tod))
                                },
                                onSetAutoTimeProgression = { enabled ->
                                    TimePreferences.save(this@MainActivity, viewModel.setAutoTimeProgression(enabled))
                                },
                                onToggleTimePaused = {
                                    TimePreferences.save(this@MainActivity, viewModel.toggleTimePaused())
                                },
                                onSetManualTimeHours = { hours ->
                                    TimePreferences.save(this@MainActivity, viewModel.setManualTimeHours(hours))
                                },
                                onSelectLanguage = { lang ->
                                    LanguagePreferences.save(this@MainActivity, lang)
                                    viewModel.setLanguage(lang)
                                },
                                onToggleCameraMode = viewModel::toggleCameraMode,
                                onToggleSprint = viewModel::toggleSprint,
                                onJump = viewModel::triggerJump,
                                onToggleCrouch = viewModel::toggleCrouch,
                                onToggleSit = viewModel::toggleSit,
                                onToggleWeapon = viewModel::toggleWeapon,
                                onFireHeld = viewModel::setFireHeld,
                                onToggleAim = viewModel::toggleAim,
                                onReload = viewModel::triggerReload,
                                onInteract = viewModel::triggerInteract,
                                onVehicleSteer = viewModel::setVehicleSteer,
                                onVehicleThrottle = viewModel::setVehicleThrottle,
                                onVehicleBrake = viewModel::setVehicleBrake,
                                onVehicleReverse = viewModel::setVehicleReverse,
                                onToggleVehicleHeadlights = viewModel::toggleVehicleHeadlights,
                                onToggleVehicleCameraMode = viewModel::toggleVehicleCameraMode,
                                onToggleVehicleLeftTurn = viewModel::toggleVehicleLeftTurn,
                                onToggleVehicleRightTurn = viewModel::toggleVehicleRightTurn,
                                onExitVehicle = viewModel::exitVehicle,
                                onExitStation = viewModel::exitStation,
                                onArmLaunch = viewModel::armLaunchSim,
                                onStartLaunch = viewModel::startLaunchSim,
                                onCancelLaunch = viewModel::cancelLaunchSim,
                                onCommandTabSelected = viewModel::onCommandTabSelected,
                                onStartMaintenanceRepair = viewModel::startMaintenanceRepair,
                                onToggleAudioMute = {
                                    viewModel.toggleAudioMute()
                                    GameProgressPreferences.saveSettingsOnly(
                                        this@MainActivity,
                                        viewModel.uiState.value.graphicsQuality,
                                        viewModel.uiState.value.isAudioMuted
                                    )
                                },
                                onResetCamera = viewModel::resetCamera,
                                onToggleHud = viewModel::toggleHudVisibility,
                                onReturnToMainMenu = {
                                    val saved = viewModel.returnToMainMenu()
                                    persistProgress(saved)
                                    TimePreferences.save(this@MainActivity, viewModel.worldTimeController.snapshotSettings())
                                    WeatherPreferences.save(this@MainActivity, viewModel.weatherController.snapshotSettings())
                                },
                                onResetWorldTime = {
                                    TimePreferences.save(this@MainActivity, viewModel.resetWorldTime())
                                },
                                onSetWeatherEnabled = { enabled ->
                                    WeatherPreferences.save(this@MainActivity, viewModel.setWeatherEnabled(enabled))
                                },
                                onSetWeatherAuto = { auto ->
                                    WeatherPreferences.save(this@MainActivity, viewModel.setWeatherAutoChanges(auto))
                                },
                                onSelectWeatherCondition = { cond ->
                                    WeatherPreferences.save(this@MainActivity, viewModel.setWeatherManualCondition(cond))
                                },
                                onSetWeatherIntensity = { intensity ->
                                    WeatherPreferences.save(this@MainActivity, viewModel.setWeatherIntensity(intensity))
                                },
                                onAdjustSeat = viewModel::adjustDriverSeat,
                                onResetSeat = viewModel::resetDriverSeat,
                                onLoadTroops = viewModel::loadTroopsIntoActiveVehicle,
                                onDismountTroops = viewModel::dismountTroopsFromActiveVehicle,
                                onApproveGate = viewModel::approveGateInspection,
                                onDenyGate = viewModel::denyGateInspection,
                                onTriggerFormation = viewModel::triggerMorningFormation,
                                onInspectFormation = viewModel::inspectMorningFormation,
                                onSelectMissileCompartments = viewModel::selectMissileCompartmentCount,
                                onSelectMissileVehicle = viewModel::selectMissileVehicle,
                                onSelectSingleMissileCompartment = viewModel::selectSingleMissileCompartment,
                                onSetIntroEnabled = { enabled ->
                                    viewModel.setIntroCinematicEnabled(enabled)
                                    GameProgressPreferences.saveSettingsOnly(
                                        this@MainActivity,
                                        viewModel.uiState.value.graphicsQuality,
                                        viewModel.uiState.value.isAudioMuted,
                                        enabled,
                                        viewModel.uiState.value.introPlayMode
                                    )
                                },
                                onSummonUnits = viewModel::summonUnits,
                                onSummonAllUnits = viewModel::summonAllUnits,
                                onDismissUnits = viewModel::dismissUnits,
                                onDismissAllUnits = viewModel::dismissAllUnits,
                                onSalute = viewModel::triggerPlayerSalute,
                                onUpdateAdvancedGraphics = { adv ->
                                    val savedAdv = viewModel.updateAdvancedGraphics(adv)
                                    AdvancedGraphicsPreferences.save(this@MainActivity, savedAdv)
                                },
                                onApplyRecommendedGraphics = {
                                    val rec = viewModel.applyRecommendedGraphics()
                                    AdvancedGraphicsPreferences.save(this@MainActivity, rec)
                                },
                                onUpdateHudLayout = { layout ->
                                    val savedLayout = viewModel.updateHudLayout(layout)
                                    HudLayoutPreferences.save(this@MainActivity, savedLayout)
                                },
                                onResetHudLayout = {
                                    val reset = viewModel.resetHudLayout()
                                    HudLayoutPreferences.save(this@MainActivity, reset)
                                },
                                onOpenSettingsTab = viewModel::openSettingsTab,
                                onSetRainIntensity = { scale ->
                                    WeatherPreferences.save(this@MainActivity, viewModel.setRainIntensityScale(scale))
                                },
                                onSetWindIntensity = { scale ->
                                    WeatherPreferences.save(this@MainActivity, viewModel.setWindIntensityScale(scale))
                                },
                                onResetWeather = {
                                    WeatherPreferences.save(this@MainActivity, viewModel.resetWeather())
                                },
                                onSetIntroPlayMode = { mode ->
                                    viewModel.setIntroPlayMode(mode)
                                    GameProgressPreferences.saveSettingsOnly(
                                        this@MainActivity,
                                        viewModel.uiState.value.graphicsQuality,
                                        viewModel.uiState.value.isAudioMuted,
                                        viewModel.uiState.value.introCinematicEnabled,
                                        mode
                                    )
                                },
                                onExecuteHudAction = { action ->
                                    viewModel.executeHudButtonAction(action)
                                },
                                onExitApp = {
                                    persistAllState()
                                    finish()
                                },
                                onStartCommandMeeting = viewModel::startCommandMeeting,
                                onEndCommandMeeting = viewModel::endCommandMeeting,
                                onTriggerOfficialVisit = viewModel::triggerOfficialVisit,
                                onCompleteOfficialVisit = viewModel::completeOfficialVisit,
                                onTriggerBreakdown = viewModel::triggerMaintenanceBreakdown,
                                onDispatchRepair = viewModel::dispatchMaintenanceRepair,
                                onSetMaintenanceAuto = viewModel::setMaintenanceAutoEvents,
                                onSetMaintenanceFreq = viewModel::setMaintenanceFrequency
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        enforceLandscapeOrientation()
        configureImmersiveMode()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        enforceLandscapeOrientation()
    }

    private fun enforceLandscapeOrientation() {
        if (requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    override fun onPause() {
        super.onPause()
        persistAllState()
    }

    private fun persistProgress(saved: com.example.engine.SavedGameProgress) {
        GameProgressPreferences.saveSession(
            context = this,
            playerX = saved.playerX,
            playerY = saved.playerY,
            playerZ = saved.playerZ,
            playerYawDeg = saved.playerYawDeg,
            sectorId = saved.sectorId,
            graphicsQuality = saved.graphicsQuality,
            isAudioMuted = saved.isAudioMuted,
            introCinematicEnabled = saved.introCinematicEnabled,
            introPlayMode = saved.introPlayMode,
            savedSequenceState = saved.savedSequenceState,
            savedDayIndex = saved.savedDayIndex,
            savedMorningCompleted = saved.savedMorningCompleted,
            savedSummonedUnits = saved.savedSummonedUnits
        )
    }

    private fun detectMaxDisplayRefreshRateHz(): Float {
        return try {
            val disp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            }
            val maxModeHz = disp?.supportedModes?.maxOfOrNull { it.refreshRate } ?: disp?.refreshRate ?: 60f
            maxModeHz.coerceIn(30f, 120f)
        } catch (_: Throwable) {
            60f
        }
    }

    private fun persistAllState() {
        TimePreferences.save(this, viewModel.worldTimeController.snapshotSettings())
        WeatherPreferences.save(this, viewModel.weatherController.snapshotSettings())
        AdvancedGraphicsPreferences.save(this, viewModel.uiState.value.advancedGraphics)
        HudLayoutPreferences.save(this, viewModel.uiState.value.hudLayout)
        val progress = viewModel.snapshotSavedProgress()
        if (progress.hasSavedSession) {
            persistProgress(progress)
        } else {
            GameProgressPreferences.saveSettingsOnly(
                this,
                progress.graphicsQuality,
                progress.isAudioMuted,
                progress.introCinematicEnabled,
                progress.introPlayMode
            )
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            configureImmersiveMode()
        }
    }

    private fun configureImmersiveMode() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
