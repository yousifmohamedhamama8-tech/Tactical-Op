package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.LaunchSimPhase
import com.example.engine.SimulationSnapshot
import com.example.engine.WorldTimePeriod
import com.example.ui.theme.DesertGold
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalOlive
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalSurfaceElevated
import com.example.ui.theme.TacticalTextPrimary
import com.example.ui.theme.TacticalTextSecondary
import com.example.world.BaseSectorsMetadata
import com.example.world.NightRoutinePhase
import kotlin.math.PI
import kotlin.math.sin

/**
 * Phase 06 Multi-Screen Operational Command Center Interface (Fictional Simulation).
 * 6 distinct landscape dashboard displays with real, meaningful base data:
 * 0. Room Overview: Room name, live world clock & date, live personnel in room, room activity status, general systems
 * 1. Equipment Status: Name, condition %, maintenance status, availability, active warnings, last inspection
 * 2. Personnel Information: Units table (Gate, Patrol, Training, Radar, Command, Motor Pool, Kitchen, Military Hospital)
 *    with assigned count, live duty status (Day / Lunch / Night), location & supervisor
 * 3. Maintenance Reports: Live 6-vehicle fleet status + equipment work orders + pending/completed tasks + crew activity
 * 4. Base Overview: Live animated base map with readable building tags, unit pins, activity indicators & live weather
 * 5. Communications & Notifications: Internal messages, admin announcements, unit notifications, maintenance & training alerts
 *
 * Strictly landscape-friendly with complete English (LTR) and Arabic (RTL) support.
 */
@Composable
fun UpgradedMissileCommandOverlay(
    snapshot: SimulationSnapshot,
    onArmLaunch: () -> Unit,
    onStartLaunch: () -> Unit,
    onCancelLaunch: () -> Unit,
    onSelectCompartments: (Int) -> Unit = {},
    onSelectMissileVehicle: (Int) -> Unit = {},
    onSelectSingleCompartment: (Int) -> Unit = {},
    onExitStation: () -> Unit,
    onTabSelected: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    BackHandler(onBack = onExitStation)

    // During any active cinematic stage, collapse to a compact top banner so the 3D showcase fills the viewport
    if (snapshot.launchPhase.isCinematicActive) {
        CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
            Box(modifier = modifier.fillMaxSize().padding(14.dp)) {
                val bannerTitle = when (snapshot.launchPhase) {
                    LaunchSimPhase.CAMERA_APPROACH -> strings.cinematicBannerApproach
                    LaunchSimPhase.VEHICLE_PRESENT -> strings.cinematicBannerPresent
                    LaunchSimPhase.COVER_OPENING -> strings.cinematicBannerCover
                    LaunchSimPhase.MISSILE_EMERGING -> strings.cinematicBannerEmerging
                    LaunchSimPhase.SEPARATE_PAUSE -> strings.cinematicBannerSeparate
                    LaunchSimPhase.ASCENT -> strings.cinematicBannerAscent
                    LaunchSimPhase.RETURN -> strings.cinematicBannerReturn
                    else -> strings.missileConsoleTitle
                }
                val accent = when (snapshot.launchPhase) {
                    LaunchSimPhase.ASCENT -> Color(0xFFFF7A2F)
                    LaunchSimPhase.MISSILE_EMERGING, LaunchSimPhase.SEPARATE_PAUSE -> DesertGold
                    else -> TacticalCyan
                }
                Surface(
                    color = TacticalSurfaceElevated.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.5.dp, accent),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .testTag("launch_cinematic_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Filled.RocketLaunch, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                        Text(
                            text = bannerTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = TacticalTextPrimary
                        )
                        when (snapshot.launchPhase) {
                            LaunchSimPhase.VEHICLE_PRESENT -> {
                                Text(
                                    text = "${strings.elevationPrefix} ${snapshot.launchCradleElevDeg}°",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = DesertGold
                                )
                            }
                            LaunchSimPhase.COVER_OPENING -> {
                                Text(
                                    text = "${strings.coverOpenPrefix} ${snapshot.launchCoverOpenDeg}°",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TacticalCyan
                                )
                            }
                            LaunchSimPhase.MISSILE_EMERGING, LaunchSimPhase.SEPARATE_PAUSE, LaunchSimPhase.ASCENT -> {
                                val vehTag = if (snapshot.selectedMissileVehicleIndex == 0) strings.u11.vehicleALabel else strings.u11.vehicleBLabel
                                val bayText = if (snapshot.isSingleCompartmentMode) {
                                    "$vehTag · ${strings.u11.singleBayPrefix} ${snapshot.selectedSingleCompartment}"
                                } else {
                                    "$vehTag · ${strings.p10.missileCompartmentBannerFmt} ${snapshot.activeMissileCompartmentIndex}/${snapshot.selectedMissileCompartmentCount}"
                                }
                                Text(
                                    text = "$bayText  ·  ${strings.altitudePrefix} ${snapshot.launchAltitudeMeters}${strings.metersUnit}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TacticalCyan
                                )
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
        return
    }

    var activeTab by remember { mutableIntStateOf(0) }
    val inf = rememberInfiniteTransition(label = "cmdRoomAnim")
    val pulsePhase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "pulsePhase"
    )
    val waveShift by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "waveShift"
    )

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0x8C080C0A))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = TacticalSurfaceElevated.copy(alpha = 0.97f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    width = 1.5.dp,
                    color = when (snapshot.launchPhase) {
                        LaunchSimPhase.ARMED, LaunchSimPhase.COUNTDOWN -> Color(0xFFFF6D3A)
                        else -> DesertGold.copy(alpha = 0.85f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth(0.93f)
                    .fillMaxHeight(0.94f)
                    .testTag("missile_console_overlay")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.fillMaxSize().padding(12.dp)
                ) {
                    // HEADER BAR WITH LIVE WORLD CLOCK
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(if (pulsePhase < 0.5f) TacticalOlive else TacticalCyan)
                            )
                            Icon(Icons.Filled.RocketLaunch, contentDescription = null, tint = Color(0xFFFF8C3A), modifier = Modifier.size(22.dp))
                            Column {
                                Text(
                                    text = strings.missileConsoleTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = DesertGold
                                )
                                Text(
                                    text = "${snapshot.worldClockFormatted}  •  ${snapshot.worldDateFormatted}  •  ${strings.translateWorldTimePeriod(snapshot.worldTimePeriod)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TacticalCyan
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (snapshot.launchPhase == LaunchSimPhase.COUNTDOWN) {
                                Surface(
                                    color = Color(0x44FF5A2A),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, Color(0xFFFF6D3A))
                                ) {
                                    Text(
                                        text = "T-${snapshot.launchCountdownSec}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFFF8C5A),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = onExitStation,
                                modifier = Modifier.testTag("close_missile_console_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = strings.cdClose,
                                    tint = TacticalTextSecondary
                                )
                            }
                        }
                    }

                    // 6 DISTINCT OPERATIONAL DISPLAY TABS (All 48.dp touch target)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val tabs = listOf(
                            Triple(0, strings.tabRoomOverview, Icons.Filled.Dashboard),
                            Triple(1, strings.tabEquipmentStatus, Icons.Filled.Memory),
                            Triple(2, strings.tabPersonnelInfo, Icons.Filled.Groups),
                            Triple(3, strings.tabMaintenanceReports, Icons.Filled.Build),
                            Triple(4, strings.tabBaseOverview, Icons.Filled.Map),
                            Triple(5, strings.tabCommsAlerts, Icons.Filled.NotificationsActive)
                        )
                        tabs.forEach { (idx, label, icon) ->
                            val selected = activeTab == idx
                            Surface(
                                color = if (selected) DesertGold else Color(0x66121A17),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (selected) DesertGold else TacticalBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        activeTab = idx
                                        onTabSelected()
                                    }
                                    .testTag("cmd_tab_$idx")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) Color(0xFF121714) else TacticalCyan,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color(0xFF121714) else TacticalTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = TacticalBorder)

                    // ACTIVE OPERATIONAL DISPLAY SCREEN
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        when (activeTab) {
                            0 -> RoomOverviewScreen(snapshot = snapshot, pulsePhase = pulsePhase)
                            1 -> EquipmentStatusScreen(snapshot = snapshot, pulsePhase = pulsePhase)
                            2 -> PersonnelInfoScreen(snapshot = snapshot)
                            3 -> MaintenanceReportsScreen(snapshot = snapshot)
                            4 -> BaseOverviewMapScreen(snapshot = snapshot, pulsePhase = pulsePhase)
                            else -> CommsAndNotificationsScreen(snapshot = snapshot, waveShift = waveShift, pulsePhase = pulsePhase)
                        }
                    }

                    HorizontalDivider(color = TacticalBorder)

                    // PERSISTENT CINEMATIC VISUAL SHOWCASE CONTROL BAR (All >= 48.dp height)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Update 11 Part 3: Dual Matching 4-Compartment Missile Display Vehicle Selector (A vs B) + Independent Bay (1..4)
                        if (snapshot.launchPhase == LaunchSimPhase.IDLE ||
                            snapshot.launchPhase == LaunchSimPhase.COMPLETE ||
                            snapshot.launchPhase == LaunchSimPhase.ARMED
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                // Vehicle A (Pad 01) vs Vehicle B (Pad 02)
                                for (vehIdx in 0..1) {
                                    val vehSelected = snapshot.selectedMissileVehicleIndex == vehIdx
                                    Surface(
                                        color = if (vehSelected) DesertGold else Color(0x66121A17),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, if (vehSelected) DesertGold else TacticalBorder),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onSelectMissileVehicle(vehIdx) }
                                            .testTag("missile_veh_btn_$vehIdx")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 8.dp)
                                        ) {
                                            Text(
                                                text = if (vehIdx == 0) strings.u11.vehicleALabel else strings.u11.vehicleBLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (vehSelected) Color(0xFF0A1412) else TacticalTextPrimary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.width(2.dp))

                                Text(
                                    text = strings.u11.singleBayPrefix,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TacticalCyan
                                )
                                for (bayIdx in 1..4) {
                                    val selected = if (snapshot.isSingleCompartmentMode) {
                                        snapshot.selectedSingleCompartment == bayIdx
                                    } else {
                                        snapshot.selectedMissileCompartmentCount == bayIdx
                                    }
                                    Surface(
                                        color = if (selected) TacticalCyan else Color(0x66121A17),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, if (selected) TacticalCyan else TacticalBorder),
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onSelectSingleCompartment(bayIdx) }
                                            .testTag("missile_comp_btn_$bayIdx")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "$bayIdx",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (selected) Color(0xFF0A1412) else TacticalTextPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        when (snapshot.launchPhase) {
                            LaunchSimPhase.IDLE, LaunchSimPhase.COMPLETE -> {
                                Surface(
                                    color = DesertGold,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1.1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(onClick = onArmLaunch)
                                        .testTag("missile_arm_button")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Icon(Icons.Filled.Warning, contentDescription = null, tint = Color(0xFF121714), modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = strings.btnArmSim,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF121714)
                                        )
                                    }
                                }
                            }
                            LaunchSimPhase.ARMED -> {
                                Surface(
                                    color = Color(0xFFD94A2A),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(onClick = onStartLaunch)
                                        .testTag("missile_launch_confirm_button")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Icon(Icons.Filled.RocketLaunch, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = strings.btnInitiateVisual,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                    }
                                }
                                Surface(
                                    color = TacticalSurface,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, TacticalBorder),
                                    modifier = Modifier
                                        .weight(0.6f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(onClick = onCancelLaunch)
                                        .testTag("missile_cancel_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = strings.btnAbort,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = TacticalTextPrimary
                                        )
                                    }
                                }
                            }
                            LaunchSimPhase.COUNTDOWN -> {
                                Surface(
                                    color = TacticalSurface,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.2.dp, Color(0xFFFF6D3A)),
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(onClick = onCancelLaunch)
                                        .testTag("missile_cancel_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = strings.btnCancelCountdown,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFFFF8C69)
                                        )
                                    }
                                }
                            }
                            else -> Unit
                        }

                        Surface(
                            color = TacticalSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, TacticalBorder),
                            modifier = Modifier
                                .weight(0.75f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onExitStation)
                                .testTag("leave_missile_console_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = strings.btnLeaveConsole,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = TacticalTextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Screen 1 (Tab 0): Room Overview
 * Displays room name, live time & date, personnel currently in room, room activity status,
 * general system condition, and active daily base schedule highlight.
 */
@Composable
private fun RoomOverviewScreen(snapshot: SimulationSnapshot, pulsePhase: Float) {
    val strings = LocalAppStrings.current
    val liveFluct = 0.015f * sin(pulsePhase * 2.0 * PI).toFloat()
    val roomStatus = when {
        snapshot.nightRoutinePhase != NightRoutinePhase.DAYTIME -> strings.roomStatusNightWatch
        snapshot.lunchRoutineActive -> strings.roomStatusLunchBreak
        else -> strings.roomStatusMonitoring
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Left: Facility Identity, Live Clock/Date, Personnel Count & System Health
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .weight(1.25f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
        ) {
            Text(text = strings.mainStatusHeader, style = MaterialTheme.typography.labelMedium, color = TacticalCyan)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                InfoMetricCard(strings.roomNameLabel, strings.roomNameValue, DesertGold, Modifier.weight(1.1f))
                InfoMetricCard(
                    strings.roomClockDateLabel,
                    "${snapshot.worldClockFormatted} · ${strings.translateWorldTimePeriod(snapshot.worldTimePeriod)}",
                    TacticalCyan,
                    Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                InfoMetricCard(
                    strings.roomPersonnelInRoomLabel,
                    "${snapshot.commandRoomPersonnelCount} ${strings.statusActive}",
                    TacticalOlive,
                    Modifier.weight(1f)
                )
                InfoMetricCard(
                    strings.roomActivityLabel,
                    roomStatus,
                    if (snapshot.nightRoutinePhase != NightRoutinePhase.DAYTIME) Color(0xFF7CA7FF) else TacticalOlive,
                    Modifier.weight(1.1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                InfoMetricCard(strings.roomConditionLabel, strings.roomConditionNominal, TacticalOlive, Modifier.weight(1f))
                InfoMetricCard(
                    strings.simStatusLabel,
                    strings.translateLaunchPhase(snapshot.launchPhase),
                    if (snapshot.launchPhase == LaunchSimPhase.COUNTDOWN) Color(0xFFFF6D3A) else DesertGold,
                    Modifier.weight(1f)
                )
            }

            Surface(
                color = Color(0xAA101715),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, DesertGold.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = when (snapshot.launchPhase) {
                            LaunchSimPhase.IDLE -> strings.launchStepIdle
                            LaunchSimPhase.ARMED -> strings.launchStepArmed
                            LaunchSimPhase.COUNTDOWN -> strings.launchStepCountdown
                            LaunchSimPhase.COMPLETE -> strings.launchStepComplete
                            else -> strings.launchStepIdle
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TacticalTextPrimary
                    )
                    Text(
                        text = strings.launchHintNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalTextSecondary
                    )
                }
            }
        }

        // Right: Live Subsystem Telemetry & Daily Schedule Status
        Surface(
            color = Color(0x880B1312),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.45f)),
            modifier = Modifier.weight(0.95f).fillMaxHeight()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.fillMaxSize().padding(10.dp).verticalScroll(rememberScrollState())
            ) {
                Text(text = strings.equipConditionLabel, style = MaterialTheme.typography.labelMedium, color = DesertGold)
                AnimatedGaugeLine(strings.equipPanelPower, (0.98f + liveFluct * 0.4f).coerceIn(0f, 1f), TacticalOlive)
                AnimatedGaugeLine(strings.equipPanelCooling, (0.93f - liveFluct).coerceIn(0f, 1f), TacticalCyan)
                AnimatedGaugeLine(strings.equipPanelTelemetry, (0.97f + liveFluct * 0.5f).coerceIn(0f, 1f), DesertGold)
                AnimatedGaugeLine(strings.equipPanelComms, (0.96f + liveFluct * 0.3f).coerceIn(0f, 1f), TacticalOlive)
                HorizontalDivider(color = TacticalBorder.copy(alpha = 0.6f))
                Text(text = strings.scheduleHeader, style = MaterialTheme.typography.labelSmall, color = TacticalCyan)
                val isNight = snapshot.nightRoutinePhase != NightRoutinePhase.DAYTIME
                val isLunch = snapshot.lunchRoutineActive
                val activeSlot = when {
                    isNight -> strings.schedSlot5
                    isLunch -> strings.schedSlot3
                    snapshot.worldTimeHours < 8.0f -> strings.schedSlot1
                    snapshot.worldTimeHours < 14.5f -> strings.schedSlot2
                    else -> strings.schedSlot4
                }
                AlertNoticeChip(text = activeSlot, accent = DesertGold)
            }
        }
    }
}

private data class EquipmentRowData(
    val name: String,
    val conditionPct: Int,
    val maintStatus: String,
    val availability: String,
    val warningText: String,
    val lastInspection: String,
    val hasWarning: Boolean = false
)

/**
 * Screen 2 (Tab 1): Equipment Status
 * Structured table of base & command-room equipment showing condition %, maintenance status,
 * availability, active warnings, and last inspection date.
 */
@Composable
private fun EquipmentStatusScreen(snapshot: SimulationSnapshot, pulsePhase: Float) {
    val strings = LocalAppStrings.current
    val tickDelta = if (pulsePhase > 0.5f) 1 else 0
    val items = listOf(
        EquipmentRowData(strings.equipRadarArray, 98, strings.equipMaintCurrent, strings.equipAvailOnline, strings.equipWarnNone, "12 APR"),
        EquipmentRowData(strings.equipTelemetryRack, 96 + tickDelta, strings.equipMaintCurrent, strings.equipAvailOnline, strings.equipWarnNone, "13 APR"),
        EquipmentRowData(strings.equipHvacCooling, 88, strings.equipMaintScheduled, strings.equipAvailOnline, strings.equipWarnCheckDue, "08 APR", hasWarning = true),
        EquipmentRowData(
            strings.equipPadHydraulics,
            99,
            strings.equipMaintCurrent,
            if (snapshot.launchPhase == LaunchSimPhase.IDLE) strings.equipAvailStandby else strings.equipAvailOnline,
            strings.equipWarnNone,
            "14 APR"
        ),
        EquipmentRowData(strings.equipPowerSubstation, 97, strings.equipMaintCurrent, strings.equipAvailOnline, strings.equipWarnNone, "11 APR"),
        EquipmentRowData(strings.equipCommsRelay, 95, strings.equipMaintCurrent, strings.equipAvailOnline, strings.equipWarnNone, "13 APR")
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Text(text = strings.equipTableHeader, style = MaterialTheme.typography.labelMedium, color = TacticalCyan)
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
        ) {
            Text(strings.equipColName, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary, modifier = Modifier.weight(1.8f))
            Text(strings.equipColCond, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary, modifier = Modifier.weight(0.55f))
            Text(strings.equipColMaint, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary, modifier = Modifier.weight(0.85f))
            Text(strings.equipColAvail, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary, modifier = Modifier.weight(0.75f))
            Text(strings.equipColInspect, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary, modifier = Modifier.weight(0.65f))
        }
        items.forEach { eq ->
            Surface(
                color = if (eq.hasWarning) Color(0x33D99B38) else Color(0x66101816),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (eq.hasWarning) DesertGold else TacticalBorder.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                ) {
                    Column(modifier = Modifier.weight(1.8f)) {
                        Text(
                            text = eq.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = TacticalTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = eq.warningText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (eq.hasWarning) DesertGold else TacticalTextSecondary
                        )
                    }
                    Text(
                        text = "${eq.conditionPct}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (eq.conditionPct >= 92) TacticalOlive else DesertGold,
                        modifier = Modifier.weight(0.55f)
                    )
                    Text(
                        text = eq.maintStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalTextPrimary,
                        modifier = Modifier.weight(0.85f)
                    )
                    Text(
                        text = eq.availability,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (eq.availability == strings.equipAvailOnline) TacticalCyan else DesertGold,
                        modifier = Modifier.weight(0.75f)
                    )
                    Text(
                        text = eq.lastInspection,
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalTextSecondary,
                        modifier = Modifier.weight(0.65f)
                    )
                }
            }
        }
    }
}

private data class PersonnelUnitRow(
    val unitName: String,
    val countText: String,
    val dutyStatus: String,
    val location: String,
    val supervisor: String,
    val accent: Color
)

/**
 * Screen 3 (Tab 2): Personnel Information
 * Displays all active military units including Kitchen & Military Hospital with live duty status
 * responding dynamically to Daytime, Noon Lunch Routine, and Nightly Barracks Routine.
 */
@Composable
private fun PersonnelInfoScreen(snapshot: SimulationSnapshot) {
    val strings = LocalAppStrings.current
    val isNight = snapshot.nightRoutinePhase != NightRoutinePhase.DAYTIME
    val isLunch = snapshot.lunchRoutineActive

    val trainingDuty = when {
        isNight -> strings.dutyBarracksRest
        isLunch -> strings.dutyLunchMess
        else -> strings.dutyActivePost
    }
    val trainingAccent = when {
        isNight -> Color(0xFF7CA7FF)
        isLunch -> DesertGold
        else -> TacticalOlive
    }

    val units = listOf(
        PersonnelUnitRow(strings.unitGateSecurity, "10", strings.dutyActivePost, strings.sectorShortName("main_entrance"), strings.translateNpcName("Sgt. Vance"), TacticalOlive),
        PersonnelUnitRow(strings.unitTrainingBattalion, "26", trainingDuty, if (isNight) strings.mapLabelBarracks else if (isLunch) strings.mapLabelCanteen else strings.mapLabelTraining, strings.translateNpcName("Sgt. Reyes"), trainingAccent),
        PersonnelUnitRow(strings.unitAirDefense, "8", strings.dutyActivePost, strings.mapLabelRadar, strings.translateNpcName("Capt. Chen"), TacticalCyan),
        PersonnelUnitRow(strings.unitStrategicCmd, "${snapshot.commandRoomPersonnelCount}", strings.dutyActivePost, strings.mapLabelMissile, strings.translateNpcName("Col. Mercer"), Color(0xFFFF8C3A)),
        PersonnelUnitRow(strings.unitMotorPool, "7", if (isNight) strings.dutyBarracksRest else strings.dutyWorkshopOps, strings.mapLabelGarage, strings.translateNpcName("Sgt. Kowalski"), DesertGold),
        PersonnelUnitRow(strings.unitKitchenMess, "${snapshot.kitchenStaffCount}", strings.dutyServingMeals, strings.mapLabelCanteen, strings.translateNpcName("Chef"), Color(0xFFFFC14D)),
        PersonnelUnitRow(strings.unitMilitaryHospital, "${snapshot.hospitalStaffCount} + ${snapshot.hospitalPatientCount}", strings.dutyMedicalCare, strings.mapLabelHospital, strings.translateNpcName("Dr."), TacticalCyan)
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Left: Units Table
        Column(
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .weight(1.55f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
            ) {
                Text(strings.persColUnit, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary, modifier = Modifier.weight(1.45f))
                Text(strings.persColCount, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary, modifier = Modifier.weight(0.55f))
                Text(strings.persColDuty, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary, modifier = Modifier.weight(0.9f))
                Text(strings.persColLocation, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary, modifier = Modifier.weight(0.75f))
                Text(strings.persColSupervisor, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary, modifier = Modifier.weight(0.95f))
            }
            units.forEach { u ->
                Surface(
                    color = Color(0x66101816),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, u.accent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(u.unitName, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = TacticalTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1.45f))
                        Text(u.countText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = DesertGold, modifier = Modifier.weight(0.55f))
                        Text(u.dutyStatus, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = u.accent, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(0.9f))
                        Text(u.location, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary, maxLines = 1, modifier = Modifier.weight(0.75f))
                        Text(u.supervisor, style = MaterialTheme.typography.labelSmall, color = TacticalTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(0.95f))
                    }
                }
            }
        }

        // Right: Live Routine Roll-Call Summary
        Surface(
            color = Color(0x880D1412),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.5f)),
            modifier = Modifier.weight(0.68f).fillMaxHeight()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.padding(10.dp).verticalScroll(rememberScrollState())
            ) {
                Text(text = strings.personnelHeader, style = MaterialTheme.typography.labelMedium, color = TacticalCyan)
                EnvStatRow(strings.statPersonnel, "${snapshot.activeNpcCount}")
                EnvStatRow(strings.lunchDiningLabel, "${snapshot.lunchDiningCount}")
                EnvStatRow(strings.lunchQueueLabel, "${snapshot.lunchQueueCount}")
                EnvStatRow(strings.personnelBarracksLabel, "${snapshot.nightSleepingCount} / 32")
                EnvStatRow(strings.personnelArmoryLabel, "${snapshot.nightStoredWeaponCount}")
                EnvStatRow(strings.patientsInCareLabel, "${snapshot.hospitalPatientCount}")
            }
        }
    }
}

/**
 * Screen 4 (Tab 3): Maintenance Reports
 * Live 6-vehicle Motor Pool fleet telemetry + equipment maintenance work orders + staff activity.
 */
@Composable
private fun MaintenanceReportsScreen(snapshot: SimulationSnapshot) {
    val strings = LocalAppStrings.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Left: Live Drivable Fleet Condition & Fuel Records
        Column(
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .weight(1.3f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
        ) {
            Text(text = strings.fleetStatusHeader, style = MaterialTheme.typography.labelMedium, color = TacticalCyan)
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
            ) {
                Text(strings.fleetColVehicle, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary, modifier = Modifier.weight(1.6f))
                Text(strings.fleetColFuel, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary, modifier = Modifier.weight(0.6f))
                Text(strings.fleetColCond, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary, modifier = Modifier.weight(0.6f))
                Text(strings.fleetColStatus, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary, modifier = Modifier.weight(0.9f))
            }
            snapshot.fleetStatusSummary.forEach { v ->
                Surface(
                    color = if (v.isOccupied) TacticalCyan.copy(alpha = 0.16f) else Color(0x66101816),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (v.isOccupied) TacticalCyan else TacticalBorder.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "${v.shortCode} · ${strings.translateVehicleName(v.displayName)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = TacticalTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1.6f)
                        )
                        Text(
                            text = "${v.fuelPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (v.fuelPercent <= 25) Color(0xFFFF6D5A) else TacticalOlive,
                            modifier = Modifier.weight(0.6f)
                        )
                        Text(
                            text = "${v.conditionPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (v.conditionPercent < 70) DesertGold else TacticalCyan,
                            modifier = Modifier.weight(0.6f)
                        )
                        val stateStr = buildString {
                            append(if (v.isOccupied) "${strings.fleetStateDriven} ${v.speedKmh}" else strings.fleetStateParked)
                            if (v.headlightsOn) append(" · ${strings.fleetLightsTag}")
                        }
                        Text(
                            text = stateStr,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (v.isOccupied) TacticalCyan else TacticalTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                }
            }
        }

        // Right: Equipment Maintenance Work Orders & Maintenance Staff Activity
        Surface(
            color = Color(0x880D1412),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, DesertGold.copy(alpha = 0.5f)),
            modifier = Modifier.weight(0.95f).fillMaxHeight()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.padding(10.dp).verticalScroll(rememberScrollState())
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Build, contentDescription = null, tint = DesertGold, modifier = Modifier.size(16.dp))
                    Text(text = strings.maintEquipTasksHeader, style = MaterialTheme.typography.labelMedium, color = DesertGold)
                }
                InfoMetricCard(
                    label = strings.maintStaffActivityLabel,
                    value = strings.maintStaffActiveValue,
                    color = TacticalCyan,
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider(color = TacticalBorder.copy(alpha = 0.6f))
                WorkOrderRow(strings.maintEquipTask1, strings.maintTaskCompletedTag, TacticalOlive)
                WorkOrderRow(strings.maintEquipTask2, strings.maintTaskActiveTag, DesertGold)
                WorkOrderRow(strings.maintEquipTask3, strings.maintTaskCompletedTag, TacticalOlive)
                WorkOrderRow(strings.maintEquipTask4, strings.maintTaskPendingTag, TacticalCyan)
            }
        }
    }
}

/**
 * Screen 5 (Tab 4): Base Overview
 * Animated live base map with building labels, active unit markers, Pad 01 showcase beacon,
 * activity indicators (Lunch / Night / Daytime), and real-time weather/environment telemetry.
 */
@Composable
private fun BaseOverviewMapScreen(snapshot: SimulationSnapshot, pulsePhase: Float) {
    val strings = LocalAppStrings.current
    val activitySummary = when {
        snapshot.nightRoutinePhase != NightRoutinePhase.DAYTIME -> strings.mapActivityNight
        snapshot.lunchRoutineActive -> strings.mapActivityLunch
        else -> strings.mapActivityStandard
    }
    val ambientTemp = when (snapshot.worldTimePeriod) {
        WorldTimePeriod.NIGHT -> "17°C"
        WorldTimePeriod.EARLY_MORNING -> "20°C"
        WorldTimePeriod.MORNING -> "25°C"
        WorldTimePeriod.NOON -> "33°C"
        WorldTimePeriod.AFTERNOON -> "31°C"
        WorldTimePeriod.SUNSET -> "26°C"
        WorldTimePeriod.EVENING -> "21°C"
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Left: Animated Base Tactical Map + Building Label Chips
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1.38f).fillMaxHeight()
        ) {
            Text(text = strings.baseMapTitle, style = MaterialTheme.typography.labelMedium, color = TacticalCyan)
            Surface(
                color = Color(0xFF071311),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.55f)),
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                        val mapW = size.width
                        val mapH = size.height
                        val worldW = BaseSectorsMetadata.BASE_HALF_W * 2f
                        val worldH = BaseSectorsMetadata.BASE_HALF_D * 2f

                        fun wx(x: Float) = ((x + BaseSectorsMetadata.BASE_HALF_W) / worldW) * mapW
                        fun wz(z: Float) = ((z + BaseSectorsMetadata.BASE_HALF_D) / worldH) * mapH

                        for (i in 1..7) {
                            val gx = mapW * (i / 8f)
                            drawLine(TacticalCyan.copy(alpha = 0.12f), Offset(gx, 0f), Offset(gx, mapH), 1f)
                        }
                        for (j in 1..4) {
                            val gy = mapH * (j / 5f)
                            drawLine(TacticalCyan.copy(alpha = 0.12f), Offset(0f, gy), Offset(mapW, gy), 1f)
                        }

                        for (i in 0 until BaseSectorsMetadata.SECTORS.size - 1) {
                            val s = BaseSectorsMetadata.SECTORS[i]
                            val l = wx(s.minX)
                            val t = wz(s.minZ)
                            val r = wx(s.maxX)
                            val b = wz(s.maxZ)
                            val highlight = s.id == "missile_unit" ||
                                (snapshot.lunchRoutineActive && s.id == "support_facilities") ||
                                (snapshot.nightRoutinePhase != NightRoutinePhase.DAYTIME && s.id == "barracks")
                            drawRect(
                                color = Color(s.colorArgb).copy(alpha = if (highlight) 0.42f else 0.20f),
                                topLeft = Offset(l, t),
                                size = Size((r - l).coerceAtLeast(4f), (b - t).coerceAtLeast(4f))
                            )
                            drawRect(
                                color = Color(s.colorArgb).copy(alpha = if (highlight) 0.95f else 0.52f),
                                topLeft = Offset(l, t),
                                size = Size((r - l).coerceAtLeast(4f), (b - t).coerceAtLeast(4f)),
                                style = Stroke(width = if (highlight) 2.dp.toPx() else 1.dp.toPx())
                            )
                        }

                        val scanX = mapW * pulsePhase
                        drawLine(TacticalCyan.copy(alpha = 0.50f), Offset(scanX, 0f), Offset(scanX, mapH), 2.dp.toPx())

                        // Active facility pins (Pad 01, Canteen, Hospital, Barracks)
                        val padX = wx(82f)
                        val padZ = wz(-69f)
                        val ringR = (5f + pulsePhase * 13f).dp.toPx()
                        drawCircle(
                            color = Color(0xFFFF8C3A).copy(alpha = (1f - pulsePhase).coerceIn(0f, 1f)),
                            radius = ringR,
                            center = Offset(padX, padZ),
                            style = Stroke(width = 2.dp.toPx())
                        )
                        drawCircle(color = Color(0xFFFF8C3A), radius = 4.dp.toPx(), center = Offset(padX, padZ))

                        // Canteen & Hospital pins (Sector I)
                        drawCircle(color = Color(0xFFFFC14D), radius = 3.5.dp.toPx(), center = Offset(wx(78f), wz(66f)))
                        drawCircle(color = TacticalCyan, radius = 3.5.dp.toPx(), center = Offset(wx(108f), wz(66f)))

                        // Player beacon
                        val px = wx(snapshot.playerX.coerceIn(-140f, 140f))
                        val pz = wz(snapshot.playerZ.coerceIn(-120f, 120f))
                        drawCircle(color = DesertGold, radius = 4.5.dp.toPx(), center = Offset(px, pz))
                        drawCircle(color = Color.White, radius = 2.dp.toPx(), center = Offset(px, pz))
                    }
                    // Compact readable building legend tags along top & bottom corners inside the map frame
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).align(Alignment.TopCenter)
                    ) {
                        MapCornerTag(strings.mapLabelRadar, TacticalCyan)
                        MapCornerTag(strings.mapLabelHq, DesertGold)
                        MapCornerTag(strings.mapLabelMissile, Color(0xFFFF8C3A))
                    }
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).align(Alignment.BottomCenter)
                    ) {
                        MapCornerTag("${strings.mapLabelBarracks} · ${strings.mapLabelTraining}", TacticalOlive)
                        MapCornerTag("${strings.mapLabelCanteen} · ${strings.mapLabelHospital}", Color(0xFFFFC14D))
                    }
                }
            }
            Text(text = strings.baseMapLegend, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        // Right: Live Activity Status & Environmental Conditions
        Surface(
            color = Color(0x880B1312),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.45f)),
            modifier = Modifier.weight(0.82f).fillMaxHeight()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.fillMaxSize().padding(10.dp).verticalScroll(rememberScrollState())
            ) {
                Text(text = strings.mapActivityHeader, style = MaterialTheme.typography.labelMedium, color = DesertGold)
                AlertNoticeChip(
                    text = activitySummary,
                    accent = if (snapshot.lunchRoutineActive) Color(0xFFFFC14D) else if (snapshot.nightRoutinePhase != NightRoutinePhase.DAYTIME) Color(0xFF7CA7FF) else TacticalOlive
                )
                HorizontalDivider(color = TacticalBorder.copy(alpha = 0.6f))
                Text(text = strings.weatherEnvHeader, style = MaterialTheme.typography.labelSmall, color = TacticalCyan)
                EnvStatRow(strings.envTempLabel, ambientTemp)
                EnvStatRow(strings.envWindLabel, "${10 + (sin(pulsePhase * 2 * PI) * 2).toInt()} KT NW")
                EnvStatRow(strings.envVisLabel, strings.envClearValue)
                EnvStatRow(strings.envPowerGridLabel, strings.envNominalValue)
                EnvStatRow(strings.statBuildings, "${snapshot.interactiveDoorCount}")
            }
        }
    }
}

/**
 * Screen 6 (Tab 5): Communications & Notifications
 * Displays live animated signal waveform + structured feed of internal fictional base messages,
 * administrative announcements, unit status updates, maintenance alerts & training notices.
 */
@Composable
private fun CommsAndNotificationsScreen(snapshot: SimulationSnapshot, waveShift: Float, pulsePhase: Float) {
    val strings = LocalAppStrings.current
    val primaryAdminMsg = when {
        snapshot.nightRoutinePhase != NightRoutinePhase.DAYTIME -> strings.commsMsgAdminNight
        snapshot.lunchRoutineActive -> strings.commsMsgAdminLunch
        else -> strings.commsMsgAdminDay
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Left: Live Signal Waveform + Active Base Radio Channels
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(0.92f).fillMaxHeight()
        ) {
            Text(text = strings.commsHeader, style = MaterialTheme.typography.labelMedium, color = TacticalCyan)
            Surface(
                color = Color(0xFF071413),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().height(64.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                    val midY = size.height * 0.5f
                    drawLine(TacticalCyan.copy(alpha = 0.2f), Offset(0f, midY), Offset(size.width, midY), 1f)
                    val path = Path()
                    val steps = 64
                    for (i in 0..steps) {
                        val f = i.toFloat() / steps
                        val x = f * size.width
                        val y = midY +
                            sin(f * 14f + waveShift) * size.height * 0.24f +
                            sin(f * 31f - waveShift * 1.5f) * size.height * 0.11f
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, color = TacticalCyan, style = Stroke(width = 2.dp.toPx()))
                }
            }
            ChannelStatusPill(strings.commsChannel1, strings.commsEncryptedTag, TacticalOlive, pulsePhase < 0.7f)
            ChannelStatusPill(strings.commsChannel2, strings.commsSyncedTag, TacticalCyan, pulsePhase > 0.25f)
            ChannelStatusPill(strings.commsChannel3, strings.commsSyncedTag, DesertGold, true)
        }

        // Right: Internal Messages, Admin Announcements, Maintenance & Training Feed
        Surface(
            color = Color(0x880C1412),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, DesertGold.copy(alpha = 0.45f)),
            modifier = Modifier.weight(1.25f).fillMaxHeight()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(10.dp).verticalScroll(rememberScrollState())
            ) {
                Text(text = strings.commsFeedHeader, style = MaterialTheme.typography.labelMedium, color = DesertGold)
                NotificationFeedCard(strings.commsTagAdmin, snapshot.worldClockFormatted, primaryAdminMsg, DesertGold)
                NotificationFeedCard(strings.commsTagUnit, snapshot.worldClockFormatted, strings.commsMsgUnitHospital, TacticalCyan)
                NotificationFeedCard(strings.commsTagMaint, "10:40", strings.commsMsgMaintBay, Color(0xFFFF984A))
                NotificationFeedCard(strings.commsTagTraining, "08:00", strings.commsMsgTrainingDrill, TacticalOlive)
            }
        }
    }
}

@Composable
private fun MapCornerTag(text: String, color: Color) {
    Surface(
        color = Color(0xBB091210),
        shape = RoundedCornerShape(5.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.65f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun WorkOrderRow(description: String, statusTag: String, accent: Color) {
    Surface(
        color = Color(0x66101816),
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Surface(
                color = accent.copy(alpha = 0.2f),
                shape = RoundedCornerShape(4.dp)
            ) {
                Text(
                    text = statusTag,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.labelSmall,
                color = TacticalTextPrimary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun NotificationFeedCard(tag: String, timestamp: String, message: String, accent: Color) {
    Surface(
        color = accent.copy(alpha = 0.10f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.50f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = tag,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = accent
                )
                Text(
                    text = timestamp,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = TacticalTextSecondary
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.labelSmall,
                color = TacticalTextPrimary
            )
        }
    }
}

@Composable
private fun AlertNoticeChip(text: String, accent: Color) {
    Surface(
        color = accent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = TacticalTextPrimary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun InfoMetricCard(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        color = Color(0x66121A17),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.65f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary)
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AnimatedGaugeLine(label: String, value: Float, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary)
            Text(text = "${(value * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = color)
        }
        LinearProgressIndicator(
            progress = { value },
            color = color,
            trackColor = Color(0xFF19231F),
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
        )
    }
}

@Composable
private fun EnvStatRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary)
        Text(text = value, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = TacticalTextPrimary)
    }
}

@Composable
private fun ChannelStatusPill(name: String, status: String, color: Color, ledLit: Boolean) {
    Surface(
        color = Color(0x66101917),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (ledLit) color else color.copy(alpha = 0.3f))
                )
                Text(text = name, style = MaterialTheme.typography.labelSmall, color = TacticalTextPrimary)
            }
            Text(text = status, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = color)
        }
    }
}
