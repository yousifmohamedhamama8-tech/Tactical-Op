package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Chair
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PersonPin
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.BoxWithConstraints
import com.example.engine.AdvancedGraphicsSettings
import com.example.engine.CameraMode
import com.example.engine.GraphicsQuality
import com.example.engine.HudButtonAction
import com.example.engine.HudCustomLayout
import com.example.engine.IntroPlayMode
import com.example.engine.SimulationSnapshot
import com.example.engine.TimeOfDay
import com.example.engine.WeatherCondition
import com.example.ui.theme.DesertGold
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalOlive
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalSurfaceElevated
import com.example.ui.theme.TacticalTextPrimary
import com.example.ui.theme.TacticalTextSecondary
import com.example.world.BaseSectorsMetadata
import com.example.world.BaseUnitId
import com.example.world.BreakdownEventType
import com.example.world.CommandHqStatusSnapshot
import com.example.world.CommandMeetingState
import com.example.world.CommandMeetingTopic
import com.example.world.FormationPhase
import com.example.world.MaintenanceEventFrequency
import com.example.world.NightRoutinePhase
import com.example.world.SectorZoneInfo
import com.example.world.StationType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun TacticalHudOverlay(
    uiState: BaseHudUiState,
    onJoystickMove: (Float, Float) -> Unit,
    onTogglePanel: (HudPanel) -> Unit,
    onClosePanel: () -> Unit,
    onSelectSector: (SectorZoneInfo) -> Unit,
    onSelectQuality: (GraphicsQuality) -> Unit,
    onSelectTimeOfDay: (TimeOfDay) -> Unit,
    onSetAutoTimeProgression: (Boolean) -> Unit,
    onToggleTimePaused: () -> Unit,
    onSetManualTimeHours: (Float) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleCameraMode: () -> Unit,
    onToggleSprint: () -> Unit,
    onJump: () -> Unit,
    onToggleCrouch: () -> Unit,
    onToggleSit: () -> Unit,
    onToggleWeapon: () -> Unit,
    onFireHeld: (Boolean) -> Unit,
    onToggleAim: () -> Unit,
    onReload: () -> Unit,
    onInteract: () -> Unit,
    onVehicleSteer: (Float) -> Unit,
    onVehicleThrottle: (Float) -> Unit,
    onVehicleBrake: (Float) -> Unit,
    onVehicleReverse: (Float) -> Unit,
    onToggleVehicleHeadlights: () -> Unit,
    onToggleVehicleCameraMode: () -> Unit,
    onToggleVehicleLeftTurn: () -> Unit,
    onToggleVehicleRightTurn: () -> Unit,
    onExitVehicle: () -> Unit,
    onExitStation: () -> Unit,
    onArmLaunch: () -> Unit,
    onStartLaunch: () -> Unit,
    onCancelLaunch: () -> Unit,
    onCommandTabSelected: () -> Unit,
    onStartMaintenanceRepair: () -> Unit,
    onToggleAudioMute: () -> Unit,
    onResetCamera: () -> Unit,
    onToggleHud: () -> Unit,
    onReturnToMainMenu: () -> Unit,
    onResetWorldTime: () -> Unit = {},
    onSetWeatherEnabled: (Boolean) -> Unit = {},
    onSetWeatherAuto: (Boolean) -> Unit = {},
    onSelectWeatherCondition: (WeatherCondition) -> Unit = {},
    onSetWeatherIntensity: (Float) -> Unit = {},
    onAdjustSeat: (Float, Float) -> Unit = { _, _ -> },
    onResetSeat: () -> Unit = {},
    onLoadTroops: () -> Unit = {},
    onDismountTroops: () -> Unit = {},
    onApproveGate: () -> Unit = {},
    onDenyGate: () -> Unit = {},
    onTriggerFormation: () -> Unit = {},
    onInspectFormation: () -> Unit = {},
    onSelectMissileCompartments: (Int) -> Unit = {},
    onSelectMissileVehicle: (Int) -> Unit = {},
    onSelectSingleMissileCompartment: (Int) -> Unit = {},
    onSetIntroEnabled: (Boolean) -> Unit = {},
    // Update 11: Unit Summoning, Salute, Advanced Graphics & Live HUD Customization
    onSummonUnits: (Set<BaseUnitId>) -> Unit = {},
    onSummonAllUnits: () -> Unit = {},
    onDismissUnits: (Set<BaseUnitId>) -> Unit = {},
    onDismissAllUnits: () -> Unit = {},
    onSalute: () -> Unit = {},
    onUpdateAdvancedGraphics: (AdvancedGraphicsSettings) -> Unit = {},
    onApplyRecommendedGraphics: () -> Unit = {},
    onUpdateHudLayout: (HudCustomLayout) -> Unit = {},
    onResetHudLayout: () -> Unit = {},
    // Update 12: 7-Option Pause Menu, Physical Weather, Intro Mode, HUD Duplicator & HQ/Maintenance Ops
    onOpenSettingsTab: (Int) -> Unit = {},
    onSetRainIntensity: (Float) -> Unit = {},
    onSetWindIntensity: (Float) -> Unit = {},
    onResetWeather: () -> Unit = {},
    onSetIntroPlayMode: (IntroPlayMode) -> Unit = {},
    onExecuteHudAction: (HudButtonAction) -> Unit = {},
    onExitApp: () -> Unit = {},
    onStartCommandMeeting: (CommandMeetingTopic) -> Unit = {},
    onEndCommandMeeting: () -> Unit = {},
    onTriggerOfficialVisit: () -> Unit = {},
    onCompleteOfficialVisit: () -> Unit = {},
    onTriggerBreakdown: (BreakdownEventType) -> Unit = {},
    onDispatchRepair: (String) -> Unit = {},
    onSetMaintenanceAuto: (Boolean) -> Unit = {},
    onSetMaintenanceFreq: (MaintenanceEventFrequency) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val u12 = remember(strings.language) { Update12Strings.forLanguage(strings.language) }
    val density = LocalDensity.current
    val hudLayout = uiState.hudLayout
    var isMinimapExpanded by remember { mutableStateOf(false) }

    BackHandler(enabled = true) {
        when {
            uiState.activePanel != HudPanel.NONE -> onClosePanel()
            isMinimapExpanded -> isMinimapExpanded = false
            uiState.snapshot.activeStationType != null -> onExitStation()
            else -> onTogglePanel(HudPanel.PAUSE_MENU)
        }
    }

    // Keep outer HUD spatial anchors LTR so movement thumbstick remains LEFT and action cluster/minimap remain RIGHT in landscape.
    // Individual text panels, banners, drawers, and control room displays apply RTL when Arabic is selected.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // Minimal HUD Restore Button when HUD is hidden
            if (!uiState.hudVisible) {
                Surface(
                    color = TacticalSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, TacticalBorder),
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    IconButton(
                        onClick = onToggleHud,
                        modifier = Modifier.testTag("restore_hud_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Visibility,
                            contentDescription = strings.cdHudToggle,
                            tint = DesertGold,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                return@Box
            }

            // 1. TOP-LEFT: Base Designation, Active Sector / Interior Building, Compass Heading & Coordinates
            TopLeftTelemetryCard(
                snapshot = uiState.snapshot,
                cameraMode = uiState.cameraMode,
                modifier = Modifier.align(Alignment.TopStart)
            )

            // 1B. TOP-CENTER: Military Salute / Guard Greeting Banner + Active Daily Routine Pill (Lunch or Night)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
            ) {
                val showNightPill = uiState.snapshot.nightRoutinePhase != NightRoutinePhase.DAYTIME &&
                    !uiState.snapshot.isDrivingVehicle &&
                    uiState.snapshot.activeStationType == null
                val showFormationPill = !showNightPill &&
                    uiState.snapshot.formationPhase != FormationPhase.INACTIVE &&
                    !uiState.snapshot.isDrivingVehicle &&
                    uiState.snapshot.activeStationType == null
                val showLunchPill = !showNightPill && !showFormationPill &&
                    uiState.snapshot.lunchRoutineActive &&
                    !uiState.snapshot.isDrivingVehicle &&
                    uiState.snapshot.activeStationType == null

                val hasPowerOutage = uiState.snapshot.maintenanceStatus != null &&
                    uiState.snapshot.maintenanceStatus.gridStatus != com.example.world.ElectricalGridStatus.NORMAL
                if (hasPowerOutage) {
                    Surface(
                        color = Color(0xDD2B1B06),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(0xFFFFB224)),
                        modifier = Modifier.testTag("hud_power_outage_banner")
                    ) {
                        Text(
                            text = u12.emergencyPowerBanner,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFFFD070),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                if (uiState.snapshot.isAutoDismissRunning && uiState.snapshot.autoDismissCountdownSec > 0) {
                    AutoDismissCountdownBanner(remainingSec = uiState.snapshot.autoDismissCountdownSec)
                }
                if (showNightPill) {
                    NightlyRoutineStatusPill(snapshot = uiState.snapshot)
                } else if (showFormationPill) {
                    MorningFormationStatusPill(snapshot = uiState.snapshot)
                } else if (showLunchPill) {
                    LunchRoutineStatusPill(snapshot = uiState.snapshot)
                }
                SaluteNotificationBanner(
                    message = uiState.snapshot.saluteBannerText,
                    modifier = Modifier.padding(top = if (!showNightPill && !showFormationPill && !showLunchPill && !uiState.snapshot.isAutoDismissRunning && !hasPowerOutage) 46.dp else 0.dp)
                )
            }

            // 2. TOP-RIGHT: UPDATE 13 SIMPLIFIED HUD — Strictly 3 Permanent Top-Level Shortcuts ONLY:
            //    (1) SUMMON UNITS, (2) CHANGE CAMERA VIEW, (3) SETTINGS
            //    No permanent Map, Audio, Reset Cam, Hide HUD, Pause, Commander, or Home clutter.
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .testTag("hud_primary_shortcuts_row")
            ) {
                val summonCfg = hudLayout.configFor(HudButtonAction.SUMMON)
                val cameraCfg = hudLayout.configFor(HudButtonAction.CAMERA)
                val settingsCfg = hudLayout.configFor(HudButtonAction.SETTINGS)
                HudActionPill(
                    icon = Icons.Filled.Groups,
                    label = strings.u11.btnSummonUnits,
                    contentDescription = strings.u11.cdSummonUnits,
                    isActive = uiState.activePanel == HudPanel.SUMMON_UNITS,
                    testTag = "hud_summon_units_btn",
                    sizeScale = summonCfg.scale,
                    alpha = summonCfg.alpha,
                    onClick = {
                        isMinimapExpanded = false
                        onTogglePanel(HudPanel.SUMMON_UNITS)
                    }
                )
                HudActionPill(
                    icon = if (uiState.cameraMode == CameraMode.TPS_FOLLOW) Icons.Filled.PersonPin else Icons.Filled.FlightTakeoff,
                    label = if (uiState.cameraMode == CameraMode.TPS_FOLLOW) strings.camTps else strings.camAerial,
                    contentDescription = strings.cdCameraToggle,
                    isActive = uiState.cameraMode == CameraMode.AERIAL_RECON,
                    testTag = "camera_mode_button",
                    sizeScale = cameraCfg.scale,
                    alpha = cameraCfg.alpha,
                    onClick = onToggleCameraMode
                )
                if (uiState.cameraMode == CameraMode.AERIAL_RECON) {
                    Surface(
                        color = Color(0xE0111A17).copy(alpha = cameraCfg.alpha),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.2.dp, TacticalCyan.copy(alpha = 0.85f)),
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconButton(
                            onClick = onResetCamera,
                            modifier = Modifier.testTag("reset_camera_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.RestartAlt,
                                contentDescription = strings.cdResetView,
                                tint = TacticalCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                HudActionPill(
                    icon = Icons.Filled.Tune,
                    label = strings.btnSettings,
                    contentDescription = strings.cdSettings,
                    isActive = uiState.activePanel == HudPanel.PAUSE_MENU || uiState.activePanel == HudPanel.GRAPHICS,
                    testTag = "hud_settings_btn",
                    sizeScale = settingsCfg.scale,
                    alpha = settingsCfg.alpha,
                    emphasized = true,
                    onClick = {
                        isMinimapExpanded = false
                        onTogglePanel(HudPanel.PAUSE_MENU)
                    }
                )
            }

            val snap = uiState.snapshot

            // CONTEXT-ADAPTIVE LANDSCAPE LAYOUT:
            // Mode A: Operating Radar Console, Upgraded Missile Command Center, or Maintenance Bay
            if (snap.activeStationType != null) {
                when (snap.activeStationType) {
                    StationType.RADAR_CONSOLE -> RadarControlConsoleOverlay(
                        stationLabel = snap.activeStationLabel ?: strings.radarConsoleTitle,
                        onExitStation = onExitStation
                    )
                    StationType.MISSILE_CONTROL_CONSOLE -> UpgradedMissileCommandOverlay(
                        snapshot = snap,
                        onArmLaunch = onArmLaunch,
                        onStartLaunch = onStartLaunch,
                        onCancelLaunch = onCancelLaunch,
                        onSelectCompartments = onSelectMissileCompartments,
                        onSelectMissileVehicle = onSelectMissileVehicle,
                        onSelectSingleCompartment = onSelectSingleMissileCompartment,
                        onExitStation = onExitStation,
                        onTabSelected = onCommandTabSelected
                    )
                    StationType.VEHICLE_MAINTENANCE -> MaintenanceInspectionOverlay(
                        snapshot = snap,
                        onStartRepair = onStartMaintenanceRepair,
                        onExitStation = onExitStation
                    )
                    StationType.COMMAND_MEETING -> CommandHqMeetingChairOverlay(
                        hqStatus = snap.commandHqStatus,
                        onStartMeeting = onStartCommandMeeting,
                        onEndMeeting = onEndCommandMeeting,
                        onStandUp = onExitStation
                    )
                }
            } else if (snap.isDrivingVehicle) {
            // Mode B: Dedicated Military Vehicle Control Layout (shown ONLY inside a vehicle)
            VehicleDrivingHudOverlay(
                snapshot = snap,
                onSteer = onVehicleSteer,
                onThrottle = onVehicleThrottle,
                onBrake = onVehicleBrake,
                onReverse = onVehicleReverse,
                onToggleHeadlights = onToggleVehicleHeadlights,
                onToggleCameraMode = onToggleVehicleCameraMode,
                onToggleLeftTurn = onToggleVehicleLeftTurn,
                onToggleRightTurn = onToggleVehicleRightTurn,
                onExitVehicle = onExitVehicle,
                onAdjustSeat = onAdjustSeat,
                onResetSeat = onResetSeat,
                onLoadTroops = onLoadTroops,
                onDismountTroops = onDismountTroops
            )
        } else {
            // Mode C: Standard On-Foot TPS Controls + Contextual Weapon Controls (when equipped)
            if (snap.isWeaponEquipped) {
                TacticalAimReticle(
                    isAiming = snap.isAiming,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            // 3. BOTTOM-LEFT: Virtual TPS Movement Thumbstick (Customizable Position, Scale & Transparency)
            val joyCfg = hudLayout.configFor(HudButtonAction.JOYSTICK)
            VirtualThumbstick(
                onMove = onJoystickMove,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 8.dp, bottom = 6.dp)
                    .offset {
                        IntOffset(
                            x = with(density) { hudLayout.joystickOffset.xDp.dp.roundToPx() },
                            y = with(density) { hudLayout.joystickOffset.yDp.dp.roundToPx() }
                        )
                    }
                    .scale(joyCfg.scale.coerceIn(0.78f, 1.45f))
                    .alpha(joyCfg.alpha)
            )

            // 4. BOTTOM-CENTER: Contextual Gate Inspection Card (when near Main Gate) + Unified Interaction Pill + Subtle Hint Strip
            val interactCfg = hudLayout.configFor(HudButtonAction.INTERACT)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp)
            ) {
                val pendingGate = snap.pendingGateInspection
                if (snap.nearMainGateCheckpoint && pendingGate != null && uiState.activePanel == HudPanel.NONE) {
                    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
                        GateInspectionActionCard(
                            record = pendingGate,
                            isArabic = strings.language == AppLanguage.ARABIC,
                            onApprove = onApproveGate,
                            onDeny = onDenyGate,
                            modifier = Modifier.widthIn(max = 340.dp)
                        )
                    }
                }
                ContextInteractionPill(
                    prompt = snap.interactionPrompt,
                    onInteract = onInteract,
                    modifier = Modifier
                        .scale(interactCfg.scale.coerceIn(0.78f, 1.35f))
                        .alpha(interactCfg.alpha)
                )
                Surface(
                    color = TacticalSurface.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, TacticalBorder.copy(alpha = 0.6f))
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
                        Text(
                            text = strings.hintControls,
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalTextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // 5. BOTTOM-RIGHT: Ergonomic Action Cluster + Optional Weapon Cluster + Interactive Compact Floating Minimap
            val minimapCfg = hudLayout.configFor(HudButtonAction.MINIMAP)
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 4.dp, bottom = 4.dp)
            ) {
                if (!isMinimapExpanded) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (snap.isWeaponEquipped) {
                            WeaponGameplayCluster(
                                ammoInMag = snap.ammoInMag,
                                ammoReserve = snap.ammoReserve,
                                isAiming = snap.isAiming,
                                isReloading = snap.isReloading,
                                onFireHeld = onFireHeld,
                                onToggleAim = onToggleAim,
                                onReload = onReload,
                                hudLayout = hudLayout
                            )
                        }
                        RightHandActionCluster(
                            posture = snap.posture,
                            isSprinting = uiState.isSprinting,
                            isWeaponEquipped = snap.isWeaponEquipped,
                            onJump = onJump,
                            onToggleCrouch = onToggleCrouch,
                            onToggleSit = onToggleSit,
                            onToggleWeapon = onToggleWeapon,
                            onToggleSprint = onToggleSprint,
                            onSalute = onSalute,
                            hudLayout = hudLayout,
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        x = with(density) { hudLayout.actionClusterOffset.xDp.dp.roundToPx() },
                                        y = with(density) { hudLayout.actionClusterOffset.yDp.dp.roundToPx() }
                                    )
                                }
                        )
                    }
                }

                // Tapping minimap expands smoothly into a compact floating map panel anchored here (NOT full-screen)
                if (isMinimapExpanded) {
                    CompactFloatingMinimapPanel(
                        snapshot = snap,
                        onCollapse = { isMinimapExpanded = false },
                        onOpenSectors = {
                            isMinimapExpanded = false
                            onTogglePanel(HudPanel.SECTORS)
                        },
                        onOpenFullMap = {
                            isMinimapExpanded = false
                            onTogglePanel(HudPanel.TACTICAL_MAP)
                        },
                        modifier = Modifier
                            .alpha(minimapCfg.alpha)
                            .testTag("expanded_floating_map")
                    )
                } else {
                    TacticalMinimap(
                        snapshot = snap,
                        onClick = { isMinimapExpanded = true },
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = with(density) { hudLayout.minimapOffset.xDp.dp.roundToPx() },
                                    y = with(density) { hudLayout.minimapOffset.yDp.dp.roundToPx() }
                                )
                            }
                            .scale(minimapCfg.scale.coerceIn(0.82f, 1.28f))
                            .alpha(minimapCfg.alpha)
                            .testTag("tactical_minimap")
                    )
                }
            }

            // 5B. UPDATE 12: LIVE DUPLICATED HUD BUTTONS (Debounced shared action triggers, >= 48.dp touch target)
            if (hudLayout.duplicateButtons.isNotEmpty() && uiState.activePanel == HudPanel.NONE) {
                val isAr = strings.language == AppLanguage.ARABIC
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val cW = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
                    val cH = with(density) { maxHeight.toPx().coerceAtLeast(1f) }
                    hudLayout.duplicateButtons.forEach { dup ->
                        val sizeDp = (52f * dup.scale).coerceAtLeast(48f).dp
                        val halfPx = with(density) { (sizeDp * 0.5f).toPx() }
                        val px = (dup.xFrac * cW - halfPx).roundToInt()
                        val py = (dup.yFrac * cH - halfPx).roundToInt()
                        Surface(
                            color = TacticalSurfaceElevated.copy(alpha = 0.88f * dup.alpha),
                            shape = CircleShape,
                            border = BorderStroke(1.4.dp, DesertGold.copy(alpha = dup.alpha)),
                            modifier = Modifier
                                .offset { IntOffset(px, py) }
                                .size(sizeDp)
                                .clip(CircleShape)
                                .clickable { onExecuteHudAction(dup.action) }
                                .testTag("hud_dup_${dup.id}")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(3.dp)) {
                                Text(
                                    text = if (isAr) dup.action.labelAr else dup.action.labelEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = DesertGold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. SLIDE-IN SECTORS DRAWER (if toggled directly)
        AnimatedVisibility(
            visible = uiState.activePanel == HudPanel.SECTORS,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(top = 54.dp, bottom = 6.dp)
        ) {
            SectorQuickTravelPanel(
                activeSectorId = uiState.snapshot.currentSector.id,
                onSelectSector = onSelectSector,
                onClose = onClosePanel
            )
        }

        // 6B. UPDATE 11 + 12: REDESIGNED 4-TAB MODERN MILITARY SETTINGS MODAL
        if (uiState.activePanel == HudPanel.GRAPHICS) {
            RedesignedSettingsModal(
                uiState = uiState,
                onSelectQuality = onSelectQuality,
                onUpdateAdvancedGraphics = onUpdateAdvancedGraphics,
                onApplyRecommendedGraphics = onApplyRecommendedGraphics,
                onSelectTimeOfDay = onSelectTimeOfDay,
                onSetAutoTimeProgression = onSetAutoTimeProgression,
                onToggleTimePaused = onToggleTimePaused,
                onSetManualTimeHours = onSetManualTimeHours,
                onResetWorldTime = onResetWorldTime,
                onSetWeatherEnabled = onSetWeatherEnabled,
                onSetWeatherAuto = onSetWeatherAuto,
                onSelectWeatherCondition = onSelectWeatherCondition,
                onSetWeatherIntensity = onSetWeatherIntensity,
                onSelectLanguage = onSelectLanguage,
                onToggleAudioMute = onToggleAudioMute,
                onSetIntroEnabled = onSetIntroEnabled,
                onUpdateHudLayout = onUpdateHudLayout,
                onResetHudLayout = onResetHudLayout,
                onOpenHudCustomizer = { onTogglePanel(HudPanel.HUD_CUSTOMIZER) },
                onClose = onClosePanel,
                initialTab = uiState.settingsInitialTab,
                onSetRainIntensity = onSetRainIntensity,
                onSetWindIntensity = onSetWindIntensity,
                onResetWeather = onResetWeather,
                onSetIntroPlayMode = onSetIntroPlayMode
            )
        }

        // 6C. UPDATE 11: COMMANDER UNIT SUMMONING & DISMISSAL PANEL
        if (uiState.activePanel == HudPanel.SUMMON_UNITS) {
            CommanderSummonPanel(
                snapshot = uiState.snapshot,
                onSummonSelected = onSummonUnits,
                onSummonAll = onSummonAllUnits,
                onDismissSelected = onDismissUnits,
                onDismissAll = onDismissAllUnits,
                onClose = onClosePanel
            )
        }

        // 6D. UPDATE 11: ENLARGED ANIMATED POP-UP TACTICAL MAP
        if (uiState.activePanel == HudPanel.TACTICAL_MAP) {
            TacticalMapPopup(
                snapshot = uiState.snapshot,
                onSelectSector = onSelectSector,
                onClose = onClosePanel
            )
        }

        // 6E. UPDATE 11 + 12: LIVE INTERACTIVE HUD LAYOUT CUSTOMIZER & BUTTON DUPLICATOR
        if (uiState.activePanel == HudPanel.HUD_CUSTOMIZER) {
            HudLayoutCustomizerOverlay(
                initialLayout = uiState.hudLayout,
                onSaveLayout = onUpdateHudLayout,
                onResetDefaults = onResetHudLayout,
                onClose = onClosePanel
            )
        }

        // 6F. UPDATE 13: ONE UNIFIED SETTINGS MENU (Graphics, Weather, Time, Continue, About, Exit + Controls & HUD)
        if (uiState.activePanel == HudPanel.PAUSE_MENU) {
            PauseMenuOverlay(
                uiState = uiState,
                onContinue = onClosePanel,
                onOpenGraphics = { onOpenSettingsTab(0) },
                onOpenWeather = { onOpenSettingsTab(1) },
                onOpenTime = { onOpenSettingsTab(2) },
                onOpenControlsAndHud = { onOpenSettingsTab(3) },
                onOpenAbout = { onTogglePanel(HudPanel.ABOUT) },
                onReturnToMainMenu = onReturnToMainMenu,
                onExitApp = onExitApp,
                onOpenCommanderOps = { onTogglePanel(HudPanel.COMMANDER) },
                onToggleAudioMute = onToggleAudioMute,
                onResetCamera = onResetCamera,
                onToggleHud = onToggleHud,
                onOpenSectors = { onTogglePanel(HudPanel.SECTORS) },
                onOpenTacticalMap = { onTogglePanel(HudPanel.TACTICAL_MAP) }
            )
        }

        // 6G. UPDATE 12: ABOUT THE GAME PAGE (ACTUAL BUILDCONFIG VERSION)
        if (uiState.activePanel == HudPanel.ABOUT) {
            AboutGameOverlay(
                onBackToPause = { onTogglePanel(HudPanel.PAUSE_MENU) },
                onClose = onClosePanel
            )
        }

        // 7. COMMANDER MODE LIVE OVERVIEW OVERLAY
        if (uiState.activePanel == HudPanel.COMMANDER) {
            CommanderOverviewPanel(
                uiState = uiState,
                onTriggerFormation = onTriggerFormation,
                onInspectFormation = onInspectFormation,
                onSetWeatherEnabled = onSetWeatherEnabled,
                onSetWeatherAuto = onSetWeatherAuto,
                onSelectWeatherCondition = onSelectWeatherCondition,
                onSetWeatherIntensity = onSetWeatherIntensity,
                onApproveGate = onApproveGate,
                onDenyGate = onDenyGate,
                onJumpToSector = onSelectSector,
                onClose = onClosePanel,
                onStartCommandMeeting = onStartCommandMeeting,
                onEndCommandMeeting = onEndCommandMeeting,
                onTriggerOfficialVisit = onTriggerOfficialVisit,
                onCompleteOfficialVisit = onCompleteOfficialVisit,
                onTriggerBreakdown = onTriggerBreakdown,
                onDispatchRepair = onDispatchRepair,
                onSetMaintenanceAuto = onSetMaintenanceAuto,
                onSetMaintenanceFreq = onSetMaintenanceFreq
            )
        }
        }
    }
}

@Composable
private fun TopLeftTelemetryCard(
    snapshot: SimulationSnapshot,
    cameraMode: CameraMode,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    // Convert cameraYawDeg (180 = North -Z, 0 = South +Z, 90 = East +X, -90 = West -X) to compass degrees 0..359
    val compassDeg = (((180f - snapshot.cameraYawDeg) % 360f) + 360f) % 360f
    val cardinalIdx = (((compassDeg + 22.5f) / 45f).toInt() % 8).coerceIn(0, 7)
    val cardinal = strings.cardinals[cardinalIdx]

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        Surface(
            color = TacticalSurface,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, TacticalBorder),
            modifier = modifier.widthIn(max = 356.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(TacticalOlive)
                    )
                    Text(
                        text = strings.baseDesignation,
                        style = MaterialTheme.typography.labelMedium,
                        color = DesertGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "| ${snapshot.worldClockFormatted} ${strings.translateWorldTimePeriod(snapshot.worldTimePeriod)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = TacticalCyan,
                        maxLines = 1
                    )
                    Text(
                        text = "| ${snapshot.fps} ${strings.fpsUnit}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalTextSecondary,
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                val townName = if (strings.language == AppLanguage.ARABIC) snapshot.currentTownNameAr else snapshot.currentTownNameEn
                Text(
                    text = when {
                        snapshot.insideBuildingName != null ->
                            "${strings.interiorPrefix}  •  ${strings.translateBuildingName(snapshot.insideBuildingName)}"
                        townName != null ->
                            "${Update12Strings.forLanguage(strings.language).townBadgePrefix}  •  $townName"
                        else ->
                            "${snapshot.currentSector.code}  ${strings.sectorName(snapshot.currentSector.id)}"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = if (snapshot.insideBuildingName != null || townName != null) TacticalCyan else TacticalTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${strings.headingPrefix} ${compassDeg.roundToInt().toString().padStart(3, '0')}° $cardinal",
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalTextSecondary
                    )
                    Text(
                        text = "${strings.positionPrefix} ${snapshot.playerX.roundToInt()}${strings.eastAbbr}, ${(-snapshot.playerZ).roundToInt()}${strings.northAbbr}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalTextSecondary
                    )
                    Text(
                        text = if (cameraMode == CameraMode.TPS_FOLLOW) {
                            strings.translateAnimState(snapshot.animState)
                        } else {
                            strings.aerialModeLabel
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = DesertGold
                    )
                }
            }
        }
    }
}

@Composable
private fun HudActionPill(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    isActive: Boolean,
    testTag: String,
    onClick: () -> Unit,
    sizeScale: Float = 1.0f,
    alpha: Float = 0.94f,
    emphasized: Boolean = false
) {
    val strings = LocalAppStrings.current
    val hDp = (48f * sizeScale.coerceIn(0.85f, 1.32f)).coerceAtLeast(48f).dp
    val bg = when {
        isActive -> DesertGold.copy(alpha = alpha)
        else -> Color(0xE0111A17).copy(alpha = alpha)
    }
    val border = when {
        isActive -> Color.White.copy(alpha = 0.85f)
        emphasized -> DesertGold.copy(alpha = 0.92f)
        else -> Color(0xCC7F998E)
    }
    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        Surface(
            color = bg,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(if (isActive || emphasized) 1.5.dp else 1.2.dp, border),
            shadowElevation = if (isActive) 6.dp else 3.dp,
            modifier = Modifier
                .height(hDp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
                .testTag(testTag)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 13.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = if (isActive) Color(0xFF0E1512) else DesertGold,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (strings.language == AppLanguage.ENGLISH) label.uppercase() else label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isActive) Color(0xFF0E1512) else Color(0xFFF2F6F3),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun VirtualThumbstick(
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val outerRadiusDp = 56.dp
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(outerRadiusDp * 2)
            .testTag("tps_virtual_joystick")
            .pointerInput(Unit) {
                val maxR = (size.width * 0.5f) * 0.72f
                detectDragGestures(
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val rawX = knobOffset.x + dragAmount.x
                        val rawY = knobOffset.y + dragAmount.y
                        val dist = hypot(rawX, rawY)
                        val clamped = if (dist > maxR) {
                            Offset(rawX / dist * maxR, rawY / dist * maxR)
                        } else {
                            Offset(rawX, rawY)
                        }
                        knobOffset = clamped
                        // Screen up (-Y) maps to forward (+1f)
                        onMove((clamped.x / maxR).coerceIn(-1f, 1f), (-clamped.y / maxR).coerceIn(-1f, 1f))
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val outerR = size.minDimension * 0.46f
            val knobR = size.minDimension * 0.21f

            // Outer tactical ring
            drawCircle(
                color = Color(0x88141C19),
                radius = outerR,
                center = center
            )
            drawCircle(
                color = TacticalBorder,
                radius = outerR,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
            // Subtle directional ticks
            for (deg in listOf(0, 90, 180, 270)) {
                val r = deg * (PI / 180.0)
                val p1 = Offset(center.x + cos(r).toFloat() * (outerR - 7.dp.toPx()), center.y + sin(r).toFloat() * (outerR - 7.dp.toPx()))
                val p2 = Offset(center.x + cos(r).toFloat() * (outerR - 2.dp.toPx()), center.y + sin(r).toFloat() * (outerR - 2.dp.toPx()))
                drawLine(color = DesertGold.copy(alpha = 0.65f), start = p1, end = p2, strokeWidth = 2.dp.toPx())
            }

            // Inner thumb knob
            val knobCenter = center + knobOffset
            drawCircle(
                color = DesertGold.copy(alpha = 0.28f),
                radius = knobR + 4.dp.toPx(),
                center = knobCenter
            )
            drawCircle(
                color = DesertGold,
                radius = knobR,
                center = knobCenter
            )
            drawCircle(
                color = Color(0xFF18201E),
                radius = knobR * 0.42f,
                center = knobCenter
            )
        }
    }
}

@Composable
private fun TacticalMinimap(
    snapshot: SimulationSnapshot,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = TacticalSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.2.dp, TacticalBorder),
        modifier = modifier
            .size(width = 162.dp, height = 132.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pad = 5.dp.toPx()
                val mapW = size.width - pad * 2
                val mapH = size.height - pad * 2
                // Update 14: Dynamically frame either Expanded Base (when inside/near base) or Full Regional World (when exploring outside city/towns)
                val inOutsideWorld = snapshot.playerZ > 155f || snapshot.playerZ < -140f || snapshot.playerX < -220f || snapshot.playerX > 295f
                val minX = if (inOutsideWorld) -420f else -212f
                val maxX = if (inOutsideWorld) 420f else 288f
                val minZ = if (inOutsideWorld) -310f else -128f
                val maxZ = if (inOutsideWorld) 585f else 156f

                fun wxToMx(wx: Float) = pad + ((wx - minX) / (maxX - minX)).coerceIn(0f, 1f) * mapW
                fun wzToMz(wz: Float) = pad + ((wz - minZ) / (maxZ - minZ)).coerceIn(0f, 1f) * mapH

                // Map backdrop
                drawRect(
                    color = Color(0xFF141D19),
                    topLeft = Offset(pad, pad),
                    size = Size(mapW, mapH)
                )

                // Expanded Update 14 Base Perimeter (West Annex -204..-140, Core -140..140, East Airfield & Logistics 140..280)
                drawRect(
                    color = Color(0xFF1F2B25),
                    topLeft = Offset(wxToMx(-204f), wzToMz(-120f)),
                    size = Size((wxToMx(280f) - wxToMx(-204f)).coerceAtLeast(4f), (wzToMz(120f) - wzToMz(-120f)).coerceAtLeast(4f))
                )
                drawRect(
                    color = Color(0xFF23322A),
                    topLeft = Offset(wxToMx(140f), wzToMz(68f)),
                    size = Size((wxToMx(280f) - wxToMx(140f)).coerceAtLeast(3f), (wzToMz(146f) - wzToMz(68f)).coerceAtLeast(3f))
                )
                drawRect(
                    color = DesertGold.copy(alpha = 0.65f),
                    topLeft = Offset(wxToMx(-204f), wzToMz(-120f)),
                    size = Size((wxToMx(280f) - wxToMx(-204f)).coerceAtLeast(4f), (wzToMz(120f) - wzToMz(-120f)).coerceAtLeast(4f)),
                    style = Stroke(width = 1.2.dp.toPx())
                )

                // Sector zone colored blocks
                for (i in 0 until BaseSectorsMetadata.SECTORS.size - 1) {
                    val s = BaseSectorsMetadata.SECTORS[i]
                    val l = wxToMx(s.minX)
                    val t = wzToMz(s.minZ)
                    val r = wxToMx(s.maxX)
                    val b = wzToMz(s.maxZ)
                    val isCurrent = (s.id == snapshot.currentSector.id)
                    drawRect(
                        color = Color(s.colorArgb).copy(alpha = if (isCurrent) 0.58f else 0.26f),
                        topLeft = Offset(l, t),
                        size = Size((r - l).coerceAtLeast(2f), (b - t).coerceAtLeast(2f))
                    )
                }

                // Base Mosque landmark in West Annex (-168, 18)
                drawCircle(color = Color(0xFFE6C86E), radius = 2.6.dp.toPx(), center = Offset(wxToMx(-168f), wzToMz(18f)))

                // Main road arteries + regional highways when outside
                val roadCol = Color(0xFF6B7772)
                drawLine(roadCol, Offset(wxToMx(0f), wzToMz(if (inOutsideWorld) 560f else 150f)), Offset(wxToMx(0f), wzToMz(-38f)), strokeWidth = 2.0f)
                drawLine(roadCol, Offset(wxToMx(-196f), wzToMz(48f)), Offset(wxToMx(270f), wzToMz(48f)), strokeWidth = 1.8f)
                drawLine(roadCol, Offset(wxToMx(-130f), wzToMz(-44f)), Offset(wxToMx(130f), wzToMz(-44f)), strokeWidth = 1.6f)
                if (inOutsideWorld) {
                    // Regional E-W highway, Al-Manara City districts & 5 towns
                    drawLine(roadCol, Offset(wxToMx(-190f), wzToMz(255f)), Offset(wxToMx(360f), wzToMz(255f)), strokeWidth = 1.6f)
                    drawLine(roadCol, Offset(wxToMx(-245f), wzToMz(420f)), Offset(wxToMx(245f), wzToMz(420f)), strokeWidth = 1.6f)
                    for (d in com.example.world.WorldExpansionTownsBuilder.CITY_DISTRICTS) {
                        val dc = when (d.kind) {
                            com.example.world.OutsideCityDistrictKind.RESIDENTIAL -> Color(0x6678B486)
                            com.example.world.OutsideCityDistrictKind.COMMERCIAL -> Color(0x66E0B45A)
                            com.example.world.OutsideCityDistrictKind.INDUSTRIAL -> Color(0x66B08E6B)
                            com.example.world.OutsideCityDistrictKind.PUBLIC_CIVIC -> Color(0x664BC4A8)
                            com.example.world.OutsideCityDistrictKind.COUNTRYSIDE_NATURAL -> Color(0x553B8B46)
                        }
                        drawRect(
                            color = dc,
                            topLeft = Offset(wxToMx(d.minX), wzToMz(d.minZ)),
                            size = Size((wxToMx(d.maxX) - wxToMx(d.minX)).coerceAtLeast(3f), (wzToMz(d.maxZ) - wzToMz(d.minZ)).coerceAtLeast(3f))
                        )
                    }
                    for (town in com.example.world.WorldExpansionTownsBuilder.TOWNS) {
                        drawCircle(color = TacticalCyan.copy(alpha = 0.8f), radius = 2.5.dp.toPx(), center = Offset(wxToMx(town.cx), wzToMz(town.cz)))
                    }
                }

                // Player marker & camera FOV cone
                val px = wxToMx(snapshot.playerX)
                val pz = wzToMz(snapshot.playerZ)
                val camRad = snapshot.cameraYawDeg * (PI / 180.0)
                val fx = sin(camRad).toFloat()
                val fz = cos(camRad).toFloat()
                val rx = -fz
                val rz = fx

                val coneLen = 15.dp.toPx()
                val coneHalfW = 8.dp.toPx()
                val conePath = Path().apply {
                    moveTo(px, pz)
                    lineTo(px + fx * coneLen + rx * coneHalfW, pz + fz * coneLen + rz * coneHalfW)
                    lineTo(px + fx * coneLen - rx * coneHalfW, pz + fz * coneLen - rz * coneHalfW)
                    close()
                }
                drawPath(conePath, color = DesertGold.copy(alpha = 0.34f))
                drawCircle(color = DesertGold, radius = 3.4.dp.toPx(), center = Offset(px, pz))
                drawCircle(color = Color.White, radius = 1.4.dp.toPx(), center = Offset(px, pz))
            }

            val strings = LocalAppStrings.current
            Text(
                text = strings.minimapNorth,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = DesertGold,
                modifier = Modifier.align(Alignment.TopCenter)
            )
            Text(
                text = strings.minimapLabel,
                style = MaterialTheme.typography.labelSmall,
                color = TacticalTextSecondary,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 2.dp)
            )
        }
    }
}

/**
 * Update 13 Part 1 §4: Compact Floating Map Panel anchored cleanly in the minimap corner.
 * Remains compact (~300dp x 216dp, NOT full-screen) so live 3D gameplay remains visible around it
 * and never interferes with the bottom-left movement joystick. Tapping collapses it cleanly back.
 */
@Composable
private fun CompactFloatingMinimapPanel(
    snapshot: SimulationSnapshot,
    onCollapse: () -> Unit,
    onOpenSectors: () -> Unit,
    onOpenFullMap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isAr = strings.language == AppLanguage.ARABIC
    Surface(
        color = Color(0xEB101916),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.6.dp, DesertGold.copy(alpha = 0.90f)),
        shadowElevation = 8.dp,
        modifier = modifier
            .size(width = 308.dp, height = 256.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onCollapse)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxSize().padding(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isAr) "خريطة القاعدة التكتيكية" else "BASE TACTICAL MAP",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = DesertGold,
                    maxLines = 1
                )
                Text(
                    text = if (isAr) "اضغط للتصغير" else "TAP TO COLLAPSE",
                    style = MaterialTheme.typography.labelSmall,
                    color = TacticalCyan,
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF141E1A))
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                    val pad = 4.dp.toPx()
                    val mapW = size.width - pad * 2
                    val mapH = size.height - pad * 2
                    // Update 14 Expanded World Map bounds covering Expanded Base + Al-Manara City + all 5 Towns
                    val minX = -420f
                    val maxX = 420f
                    val minZ = -310f
                    val maxZ = 585f
                    fun wx(x: Float) = pad + ((x - minX) / (maxX - minX)).coerceIn(0f, 1f) * mapW
                    fun wz(z: Float) = pad + ((z - minZ) / (maxZ - minZ)).coerceIn(0f, 1f) * mapH

                    // Expanded Military Base Perimeter (West Annex -204..+280 East Airfield/Logistics)
                    drawRect(
                        color = Color(0xFF21302A),
                        topLeft = Offset(wx(-204f), wz(-120f)),
                        size = Size(wx(280f) - wx(-204f), wz(120f) - wz(-120f))
                    )
                    drawRect(
                        color = Color(0x88E59A38),
                        topLeft = Offset(wx(144f), wz(70f)),
                        size = Size((wx(276f) - wx(144f)).coerceAtLeast(4f), (wz(144f) - wz(70f)).coerceAtLeast(4f))
                    )
                    drawRect(
                        color = DesertGold.copy(alpha = 0.72f),
                        topLeft = Offset(wx(-204f), wz(-120f)),
                        size = Size(wx(280f) - wx(-204f), wz(120f) - wz(-120f)),
                        style = Stroke(width = 1.3.dp.toPx())
                    )

                    // Base sectors
                    for (s in BaseSectorsMetadata.SECTORS) {
                        val l = wx(s.minX)
                        val t = wz(s.minZ)
                        val r = wx(s.maxX)
                        val b = wz(s.maxZ)
                        val isCurr = s.id == snapshot.currentSector.id
                        drawRect(
                            color = Color(s.colorArgb).copy(alpha = if (isCurr) 0.65f else 0.28f),
                            topLeft = Offset(l, t),
                            size = Size((r - l).coerceAtLeast(2f), (b - t).coerceAtLeast(2f))
                        )
                    }
                    // Base Mosque landmark in West Annex (-168, 18)
                    drawCircle(color = Color(0xFFE6C86E), radius = 3.0.dp.toPx(), center = Offset(wx(-168f), wz(18f)))

                    // Update 14 Al-Manara Outside City (5 color-coded districts)
                    for (d in com.example.world.WorldExpansionTownsBuilder.CITY_DISTRICTS) {
                        val dc = when (d.kind) {
                            com.example.world.OutsideCityDistrictKind.RESIDENTIAL -> Color(0x7778B486)
                            com.example.world.OutsideCityDistrictKind.COMMERCIAL -> Color(0x77E0B45A)
                            com.example.world.OutsideCityDistrictKind.INDUSTRIAL -> Color(0x77B08E6B)
                            com.example.world.OutsideCityDistrictKind.PUBLIC_CIVIC -> Color(0x774BC4A8)
                            com.example.world.OutsideCityDistrictKind.COUNTRYSIDE_NATURAL -> Color(0x553B8B46)
                        }
                        drawRect(
                            color = dc,
                            topLeft = Offset(wx(d.minX), wz(d.minZ)),
                            size = Size((wx(d.maxX) - wx(d.minX)).coerceAtLeast(4f), (wz(d.maxZ) - wz(d.minZ)).coerceAtLeast(4f))
                        )
                    }

                    // Regional Highways connecting Base, Al-Manara City & all 5 Towns
                    val hwyCol = Color(0xFF7D8C85)
                    drawLine(hwyCol, Offset(wx(0f), wz(120f)), Offset(wx(0f), wz(565f)), strokeWidth = 2.2f)
                    drawLine(hwyCol, Offset(wx(-190f), wz(255f)), Offset(wx(365f), wz(255f)), strokeWidth = 1.9f)
                    drawLine(hwyCol, Offset(wx(-245f), wz(420f)), Offset(wx(245f), wz(420f)), strokeWidth = 1.9f)
                    drawLine(hwyCol, Offset(wx(-212f), wz(255f)), Offset(wx(-212f), wz(-148f)), strokeWidth = 1.6f)
                    drawLine(hwyCol, Offset(wx(180f), wz(-120f)), Offset(wx(180f), wz(-275f)), strokeWidth = 1.6f)

                    // All 5 Connected Town Beacons
                    for (town in com.example.world.WorldExpansionTownsBuilder.TOWNS) {
                        drawCircle(color = TacticalCyan.copy(alpha = 0.88f), radius = 3.4.dp.toPx(), center = Offset(wx(town.cx), wz(town.cz)))
                    }

                    // Player marker & heading cone
                    val px = wx(snapshot.playerX)
                    val pz = wz(snapshot.playerZ)
                    val camRad = snapshot.cameraYawDeg * (PI / 180.0)
                    val fx = sin(camRad).toFloat()
                    val fz = cos(camRad).toFloat()
                    val rx = -fz
                    val rz = fx
                    val coneLen = 16.dp.toPx()
                    val coneHalfW = 9.dp.toPx()
                    val conePath = Path().apply {
                        moveTo(px, pz)
                        lineTo(px + fx * coneLen + rx * coneHalfW, pz + fz * coneLen + rz * coneHalfW)
                        lineTo(px + fx * coneLen - rx * coneHalfW, pz + fz * coneLen - rz * coneHalfW)
                        close()
                    }
                    drawPath(conePath, color = DesertGold.copy(alpha = 0.38f))
                    drawCircle(color = DesertGold, radius = 3.8.dp.toPx(), center = Offset(px, pz))
                    drawCircle(color = Color.White, radius = 1.6.dp.toPx(), center = Offset(px, pz))
                }
                Text(
                    text = strings.minimapNorth,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = DesertGold,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 2.dp)
                )
            }
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${snapshot.currentSector.code} · ${strings.sectorName(snapshot.currentSector.id)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = TacticalTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${snapshot.playerX.roundToInt()}E, ${(-snapshot.playerZ).roundToInt()}N",
                    style = MaterialTheme.typography.labelSmall,
                    color = DesertGold
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = TacticalSurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.8f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenSectors)
                        .testTag("sectors_panel_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Explore,
                            contentDescription = strings.cdSectors,
                            tint = TacticalCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.btnSectors,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = TacticalTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    color = TacticalSurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, DesertGold.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenFullMap)
                        .testTag("full_tactical_map_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Map,
                            contentDescription = strings.u11.cdMap,
                            tint = DesertGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.u11.btnMap,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = DesertGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectorQuickTravelPanel(
    activeSectorId: String,
    onSelectSector: (SectorZoneInfo) -> Unit,
    onClose: () -> Unit
) {
    val strings = LocalAppStrings.current
    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        Surface(
            color = TacticalSurfaceElevated,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, TacticalBorder),
            modifier = Modifier
                .width(284.dp)
                .fillMaxHeight()
                .testTag("sectors_drawer_panel")
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Explore, contentDescription = null, tint = DesertGold, modifier = Modifier.size(18.dp))
                        Text(
                            text = strings.panelSectorsTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = DesertGold
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("close_sectors_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.cdClose,
                            tint = TacticalTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                HorizontalDivider(color = TacticalBorder)
                Spacer(modifier = Modifier.height(6.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(BaseSectorsMetadata.SECTORS) { sector ->
                        val selected = (sector.id == activeSectorId)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) DesertGold.copy(alpha = 0.20f) else Color(0x66121A17))
                                .border(
                                    width = 1.dp,
                                    color = if (selected) DesertGold else TacticalBorder.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { onSelectSector(sector) }
                                .padding(horizontal = 10.dp)
                                .testTag("sector_item_${sector.id}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(sector.colorArgb))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.sectorName(sector.id),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) DesertGold else TacticalTextPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${sector.code}  •  ${strings.sectorJumpSubtitle}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TacticalTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GraphicsAndLightingPanel(
    uiState: BaseHudUiState,
    onSelectQuality: (GraphicsQuality) -> Unit,
    onSelectTimeOfDay: (TimeOfDay) -> Unit,
    onSetAutoTimeProgression: (Boolean) -> Unit,
    onToggleTimePaused: () -> Unit,
    onSetManualTimeHours: (Float) -> Unit,
    onResetWorldTime: () -> Unit,
    onSetWeatherEnabled: (Boolean) -> Unit,
    onSetWeatherAuto: (Boolean) -> Unit,
    onSelectWeatherCondition: (WeatherCondition) -> Unit,
    onSetWeatherIntensity: (Float) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSetIntroEnabled: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    val strings = LocalAppStrings.current
    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        Surface(
            color = TacticalSurfaceElevated,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, TacticalBorder),
            modifier = Modifier
                .width(296.dp)
                .fillMaxHeight()
                .testTag("graphics_drawer_panel")
        ) {
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = strings.panelSettingsTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = DesertGold
                        )
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("close_graphics_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = strings.cdClose,
                                tint = TacticalTextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = TacticalBorder)
                }

                // Phase 04 Language Selector (Native العربية / English, live switch + persistent)
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Language,
                            contentDescription = null,
                            tint = TacticalCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = strings.labelLanguage,
                            style = MaterialTheme.typography.labelMedium,
                            color = TacticalCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            val active = uiState.language == lang
                            Surface(
                                color = if (active) TacticalCyan else Color(0x66121A17),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.2.dp, if (active) TacticalCyan else TacticalBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSelectLanguage(lang) }
                                    .testTag("lang_${lang.code}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = lang.nativeLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (active) Color(0xFF0A1412) else TacticalTextPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    HorizontalDivider(color = TacticalBorder.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.labelQualityPreset,
                        style = MaterialTheme.typography.labelMedium,
                        color = TacticalTextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        GraphicsQuality.entries.forEach { preset ->
                            val active = uiState.graphicsQuality == preset
                            Surface(
                                color = if (active) DesertGold else Color(0x66121A17),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (active) DesertGold else TacticalBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSelectQuality(preset) }
                                    .testTag("quality_${preset.name.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = strings.translateQuality(preset),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) Color(0xFF121714) else TacticalTextPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                // Phase 10: Startup Intro Animation ON/OFF Toggle (Persisted)
                item {
                    Surface(
                        color = Color(0x66121A17),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, TacticalBorder.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.p10.settingIntroLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TacticalTextPrimary
                                )
                                Text(
                                    text = strings.p10.settingIntroSubtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TacticalTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = uiState.introCinematicEnabled,
                                onCheckedChange = onSetIntroEnabled,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF121714),
                                    checkedTrackColor = DesertGold,
                                    uncheckedThumbColor = TacticalTextSecondary,
                                    uncheckedTrackColor = Color(0xFF1E2623)
                                ),
                                modifier = Modifier.testTag("hud_intro_toggle")
                            )
                        }
                    }
                }

                item {
                    HorizontalDivider(color = TacticalBorder.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(4.dp))
                    // Phase 06 Continuous Time Progression / نظام الوقت Section
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = DesertGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = strings.labelTimeProgression,
                                style = MaterialTheme.typography.labelMedium,
                                color = DesertGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        val statusBadge = when {
                            uiState.isTimePaused -> strings.timeStatusPaused
                            uiState.autoTimeProgression -> strings.timeStatusLive
                            else -> strings.timeStatusManual
                        }
                        Text(
                            text = "${uiState.snapshot.worldClockFormatted} · $statusBadge",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = TacticalCyan
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Auto Day-Night Cycle ON/OFF row
                    Surface(
                        color = Color(0x66121A17),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, TacticalBorder.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = strings.labelAutoProgression,
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalTextPrimary
                            )
                            Switch(
                                checked = uiState.autoTimeProgression,
                                onCheckedChange = onSetAutoTimeProgression,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF121714),
                                    checkedTrackColor = DesertGold,
                                    uncheckedThumbColor = TacticalTextSecondary,
                                    uncheckedTrackColor = Color(0xFF1E2623)
                                ),
                                modifier = Modifier.testTag("time_auto_toggle")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Pause/Resume + Reset Time Buttons (48.dp touch targets)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            color = if (uiState.isTimePaused) DesertGold else Color(0x66121A17),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (uiState.isTimePaused) DesertGold else TacticalBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onToggleTimePaused)
                                .testTag("time_pause_resume_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Icon(
                                    imageVector = if (uiState.isTimePaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                    contentDescription = null,
                                    tint = if (uiState.isTimePaused) Color(0xFF121714) else TacticalCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (uiState.isTimePaused) strings.btnResumeTime else strings.btnPauseTime,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (uiState.isTimePaused) Color(0xFF121714) else TacticalTextPrimary
                                )
                            }
                        }

                        Surface(
                            color = Color(0x66121A17),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, DesertGold.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onResetWorldTime)
                                .testTag("settings_reset_time_btn")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.RestartAlt,
                                    contentDescription = null,
                                    tint = DesertGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = strings.p9.btnResetTime,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = DesertGold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.p9.cycleInfoLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalTextSecondary
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Manual 24-Hour Slider
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = strings.labelManualTime,
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalTextSecondary
                        )
                        Text(
                            text = "${uiState.snapshot.worldClockFormatted} (${strings.translateWorldTimePeriod(uiState.snapshot.worldTimePeriod)})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = DesertGold
                        )
                    }
                    Slider(
                        value = uiState.snapshot.worldTimeHours.coerceIn(0f, 23.95f),
                        onValueChange = onSetManualTimeHours,
                        valueRange = 0f..23.95f,
                        colors = SliderDefaults.colors(
                            thumbColor = DesertGold,
                            activeTrackColor = TacticalCyan,
                            inactiveTrackColor = TacticalBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_time_slider")
                    )

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.labelQuickPresets,
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalTextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TimeOfDay.entries.chunked(2).forEach { pair ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                pair.forEach { tod ->
                                    val active = uiState.timeOfDay == tod
                                    Surface(
                                        color = if (active) TacticalOlive else Color(0x66121A17),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, if (active) TacticalOlive else TacticalBorder),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onSelectTimeOfDay(tod) }
                                            .testTag("tod_${tod.name.lowercase()}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = strings.translateTimeOfDay(tod),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (active) Color(0xFF121714) else TacticalTextPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Independent Dynamic Weather Section
                item {
                    HorizontalDivider(color = TacticalBorder.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.height(4.dp))
                    DynamicWeatherSettingsSection(
                        weatherSettings = uiState.weatherSettings,
                        activeCondition = uiState.snapshot.weatherCondition,
                        tagPrefix = "hud",
                        onSetWeatherEnabled = onSetWeatherEnabled,
                        onSetWeatherAuto = onSetWeatherAuto,
                        onSelectWeatherCondition = onSelectWeatherCondition,
                        onSetWeatherIntensity = onSetWeatherIntensity
                    )
                }

                item {
                    HorizontalDivider(color = TacticalBorder)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.labelRenderStats,
                        style = MaterialTheme.typography.labelMedium,
                        color = DesertGold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val snap = uiState.snapshot
                    val q = uiState.graphicsQuality
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        StatLine(strings.statFps, "${snap.fps} ${strings.fpsUnit}")
                        StatLine(strings.statPersonnel, "${snap.visibleNpcCount} / ${snap.activeNpcCount}")
                        StatLine(strings.statVehicles, "${snap.drivableVehicleCount}")
                        StatLine(strings.statBuildings, "${snap.interactiveDoorCount}")
                        StatLine(strings.statAnimState, strings.translateAnimState(snap.animState))
                        StatLine(strings.statDrawCalls, "${snap.drawCalls}")
                        StatLine(strings.statTriangles, "${snap.visibleTriangles}")
                        StatLine(strings.statCulled, "${snap.culledChunks}")
                        StatLine(
                            strings.statShadowMap,
                            if (q.shadowsEnabled) "${q.shadowMapSize}px ${if (q.pcfShadows) "PCF" else strings.shadowHard}" else strings.shadowOff
                        )
                        StatLine(strings.statLodRange, "${q.detailLodDistance.toInt()}${strings.metersUnit} / ${q.maxDrawDistance.toInt()}${strings.metersUnit}")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary)
        Text(text = value, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = TacticalTextPrimary)
    }
}

@Composable
private fun NightlyRoutineStatusPill(snapshot: SimulationSnapshot) {
    val strings = LocalAppStrings.current
    val accent = when (snapshot.nightRoutinePhase) {
        NightRoutinePhase.STAGE_A_ASSEMBLY -> DesertGold
        NightRoutinePhase.STAGE_B_WEAPON_HANDOVER -> Color(0xFFFF984A)
        NightRoutinePhase.STAGE_C_TO_BARRACKS -> TacticalCyan
        NightRoutinePhase.STAGE_D_OVERNIGHT -> Color(0xFF7CA7FF)
        NightRoutinePhase.WAKE_TO_DAYTIME -> TacticalOlive
        NightRoutinePhase.DAYTIME -> TacticalOlive
    }
    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        Surface(
            color = TacticalSurfaceElevated.copy(alpha = 0.88f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.78f)),
            modifier = Modifier.testTag("nightly_routine_status_pill")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Text(
                    text = strings.translateNightPhase(snapshot.nightRoutinePhase),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent
                )
                Text(
                    text = "| ${strings.nightStoredLabel}: ${snapshot.nightStoredWeaponCount}  •  ${strings.nightSleepingLabel}: ${snapshot.nightSleepingCount}  •  ${strings.nightGuardsLabel}: ${snapshot.nightGuardCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TacticalTextSecondary
                )
            }
        }
    }
}

@Composable
private fun LunchRoutineStatusPill(snapshot: SimulationSnapshot) {
    val strings = LocalAppStrings.current
    val accent = Color(0xFFFFC14D)
    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        Surface(
            color = TacticalSurfaceElevated.copy(alpha = 0.88f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.78f)),
            modifier = Modifier.testTag("lunch_routine_status_pill")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Text(
                    text = strings.lunchBannerTitle,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent
                )
                Text(
                    text = "| ${strings.lunchDiningLabel}: ${snapshot.lunchDiningCount}  •  ${strings.lunchQueueLabel}: ${snapshot.lunchQueueCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TacticalTextSecondary
                )
            }
        }
    }
}

@Composable
private fun MorningFormationStatusPill(snapshot: SimulationSnapshot) {
    val strings = LocalAppStrings.current
    val p9 = strings.p9
    val accent = DesertGold
    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        Surface(
            color = TacticalSurfaceElevated.copy(alpha = 0.88f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.82f)),
            modifier = Modifier.testTag("morning_formation_status_pill")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Text(
                    text = p9.formationBannerTitle,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent
                )
                Text(
                    text = "| ${strings.translateFormationPhase(snapshot.formationPhase)}  •  ${p9.formationPresentLabel}: ${snapshot.formationPresentCount}/${snapshot.formationExpectedCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TacticalTextSecondary
                )
            }
        }
    }
}

/**
 * Update 13 Part 2: Interactive Command HQ Commander Chair Meeting Console.
 * Appears smoothly when the Commander sits in the dedicated Commander Chair inside the HQ Meeting Room.
 * Allows selecting a briefing topic, summoning unit leaders to take seats around the conference table,
 * reading live bilingual unit reports, ending the meeting, or standing up cleanly.
 */
@Composable
private fun CommandHqMeetingChairOverlay(
    hqStatus: CommandHqStatusSnapshot?,
    onStartMeeting: (CommandMeetingTopic) -> Unit,
    onEndMeeting: () -> Unit,
    onStandUp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isAr = strings.language == AppLanguage.ARABIC
    var selectedTopic by remember { mutableStateOf(hqStatus?.meetingTopic ?: CommandMeetingTopic.DAILY_BRIEFING) }
    val activeMeeting = hqStatus != null &&
        (hqStatus.meetingState == CommandMeetingState.ASSEMBLING_LEADERS ||
            hqStatus.meetingState == CommandMeetingState.IN_SESSION)

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(bottom = 8.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                color = TacticalSurfaceElevated.copy(alpha = 0.94f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, DesertGold.copy(alpha = 0.85f)),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .testTag("hq_meeting_chair_overlay")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Chair,
                                contentDescription = null,
                                tint = DesertGold,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = if (isAr) "كرسي القائد · غرفة اجتماعات القيادة" else "COMMANDER CHAIR · HQ MEETING ROOM",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = DesertGold
                                )
                                val seated = hqStatus?.seatedLeaderCount ?: 0
                                val invited = hqStatus?.invitedLeaderCount ?: 0
                                val statusLine = when (hqStatus?.meetingState) {
                                    CommandMeetingState.ASSEMBLING_LEADERS ->
                                        if (isAr) "وصول قادة الوحدات ($seated/$invited)" else "Unit leaders taking seats ($seated/$invited)"
                                    CommandMeetingState.IN_SESSION ->
                                        if (isAr) "الاجتماع منعقد · قادة جالسون: $seated/$invited" else "Meeting in session · Seated leaders: $seated/$invited"
                                    CommandMeetingState.DISPERSING ->
                                        if (isAr) "انصراف القادة إلى وحداتهم" else "Leaders returning to unit duties"
                                    else ->
                                        if (isAr) "اختر جدول الأعمال لبدء اجتماع القيادة" else "Select an agenda topic to convene unit leaders"
                                }
                                Text(
                                    text = statusLine,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TacticalCyan
                                )
                            }
                        }

                        Surface(
                            color = TacticalSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, TacticalBorder),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onStandUp)
                                .testTag("hq_chair_stand_up_btn")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 14.dp)
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = strings.cdClose, tint = TacticalTextPrimary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = if (isAr) "الوقوف" else "STAND UP",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TacticalTextPrimary
                                )
                            }
                        }
                    }

                    // Live unit leader briefing report when meeting is active
                    if (activeMeeting) {
                        val reportText = if (isAr) hqStatus.currentReportAr else hqStatus.currentReportEn
                        if (reportText.isNotBlank()) {
                            Surface(
                                color = TacticalSurface.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = hqStatus.currentSpeakerName.ifBlank { if (isAr) "إيجاز القادة" else "Unit Leader Briefing" },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = DesertGold
                                    )
                                    Text(
                                        text = reportText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TacticalTextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Topic selector row + Start / End Meeting action button
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CommandMeetingTopic.entries.take(3).forEach { topic ->
                            val picked = selectedTopic == topic
                            Surface(
                                color = if (picked) DesertGold.copy(alpha = 0.24f) else TacticalSurface,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (picked) DesertGold else TacticalBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { selectedTopic = topic }
                                    .testTag("hq_topic_${topic.name.lowercase()}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp)
                                ) {
                                    Text(
                                        text = if (isAr) topic.labelAr else topic.labelEn,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (picked) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (picked) DesertGold else TacticalTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Surface(
                            color = if (activeMeeting) Color(0xFFB73A2F) else DesertGold,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    if (activeMeeting) onEndMeeting() else onStartMeeting(selectedTopic)
                                }
                                .testTag("hq_meeting_toggle_btn")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Groups,
                                    contentDescription = null,
                                    tint = if (activeMeeting) Color.White else Color(0xFF101612),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = when {
                                        activeMeeting && isAr -> "إنهاء الاجتماع"
                                        activeMeeting -> "END MEETING"
                                        isAr -> "بدء الاجتماع"
                                        else -> "START MEETING"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (activeMeeting) Color.White else Color(0xFF101612)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


