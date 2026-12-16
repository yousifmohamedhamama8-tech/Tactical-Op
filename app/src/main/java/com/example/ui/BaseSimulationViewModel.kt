package com.example.ui

import androidx.lifecycle.ViewModel
import com.example.engine.BaseAudioEngine
import com.example.engine.CameraMode
import com.example.engine.GraphicsQuality
import com.example.engine.PlayerPosture
import com.example.engine.SimulationSnapshot
import com.example.engine.TimeOfDay
import com.example.engine.TpsController
import com.example.world.BaseSectorsMetadata
import com.example.world.SectorZoneInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class HudPanel {
    NONE,
    SECTORS,
    GRAPHICS
}

data class BaseHudUiState(
    val snapshot: SimulationSnapshot = SimulationSnapshot(
        playerX = 0f,
        playerZ = 104f,
        playerYawDeg = 180f,
        cameraYawDeg = 180f,
        currentSector = BaseSectorsMetadata.SECTORS.first(),
        insideBuildingName = null,
        posture = PlayerPosture.STANDING,
        isWeaponEquipped = false,
        isGrounded = true,
        interactionPrompt = null,
        saluteBannerText = null,
        activeNpcCount = 44,
        visibleNpcCount = 0,
        interactiveDoorCount = 7,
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
    val hudVisible: Boolean = true
)

class BaseSimulationViewModel : ViewModel() {

    val tpsController = TpsController()
    val audioEngine = BaseAudioEngine()

    private val _uiState = MutableStateFlow(BaseHudUiState())
    val uiState: StateFlow<BaseHudUiState> = _uiState.asStateFlow()

    fun onTelemetryUpdate(snapshot: SimulationSnapshot) {
        _uiState.update {
            it.copy(
                snapshot = snapshot,
                isSprinting = tpsController.isSprinting
            )
        }
    }

    fun setGraphicsQuality(quality: GraphicsQuality) {
        _uiState.update { it.copy(graphicsQuality = quality) }
    }

    fun setTimeOfDay(tod: TimeOfDay) {
        _uiState.update { it.copy(timeOfDay = tod) }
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

    fun triggerJump() {
        tpsController.triggerJump()
    }

    fun toggleCrouch() {
        tpsController.toggleCrouch()
    }

    fun toggleSit() {
        tpsController.toggleSit()
    }

    fun toggleWeapon() {
        tpsController.toggleWeaponEquipped()
    }

    fun triggerInteract() {
        tpsController.triggerContextInteraction()
    }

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
