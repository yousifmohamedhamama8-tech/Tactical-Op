package com.example

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.TimePreferences
import com.example.ui.AppLanguage
import com.example.ui.BaseSimulationViewModel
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
        // Enforce Landscape-only orientation for horizontal 3D simulation gameplay
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        enableEdgeToEdge()
        configureImmersiveMode()

        // Restore persisted user language (English or Arabic) and time progression settings
        viewModel.initLanguage(LanguagePreferences.load(this))
        viewModel.initTimeSettings(TimePreferences.load(this))

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val strings = LocalizedStrings.forLanguage(uiState.language)

            MilitaryBaseTheme(isArabic = uiState.language == AppLanguage.ARABIC) {
                CompositionLocalProvider(
                    LocalAppLanguage provides uiState.language,
                    LocalAppStrings provides strings
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        MilitaryBaseViewport(
                            controller = viewModel.tpsController,
                            audioEngine = viewModel.audioEngine,
                            worldTimeController = viewModel.worldTimeController,
                            graphicsQuality = uiState.graphicsQuality,
                            timeOfDay = uiState.timeOfDay,
                            onTelemetryUpdate = viewModel::onTelemetryUpdate
                        )

                        TacticalHudOverlay(
                            uiState = uiState,
                            onJoystickMove = viewModel.tpsController::setJoystickInput,
                            onTogglePanel = viewModel::togglePanel,
                            onClosePanel = viewModel::closePanel,
                            onSelectSector = viewModel::teleportToSector,
                            onSelectQuality = viewModel::setGraphicsQuality,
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
                            onToggleAudioMute = viewModel::toggleAudioMute,
                            onResetCamera = viewModel::resetCamera,
                            onToggleHud = viewModel::toggleHudVisibility
                        )
                    }
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        TimePreferences.save(this, viewModel.worldTimeController.snapshotSettings())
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
