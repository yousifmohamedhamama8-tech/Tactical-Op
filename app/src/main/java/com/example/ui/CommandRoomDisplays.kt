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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.SettingsInputAntenna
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.LaunchSimPhase
import com.example.engine.SimulationSnapshot
import com.example.ui.theme.DesertGold
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalOlive
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalSurfaceElevated
import com.example.ui.theme.TacticalTextPrimary
import com.example.ui.theme.TacticalTextSecondary
import com.example.world.BaseSectorsMetadata
import kotlin.math.PI
import kotlin.math.sin

/**
 * Phase 04 Multi-Screen Animated Fictional Ballistic Missile Command Center Interface.
 * Designed strictly for LANDSCAPE screens with full English (LTR) and Arabic (RTL + Cairo font) support.
 * Displays 100% fictional base status, environmental metrics, base map, unit readiness, and comms monitors,
 * plus the 2-step trigger for the stylized Pad 01 cinematic carrier & visual missile showcase.
 */
@Composable
fun UpgradedMissileCommandOverlay(
    snapshot: SimulationSnapshot,
    onArmLaunch: () -> Unit,
    onStartLaunch: () -> Unit,
    onCancelLaunch: () -> Unit,
    onExitStation: () -> Unit,
    onTabSelected: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    BackHandler(onBack = onExitStation)

    // During any active cinematic stage, collapse to a sleek top telemetry banner so the 3D scene fills the screen
    if (snapshot.launchPhase.isCinematicActive) {
        CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
            Box(modifier = modifier.fillMaxSize().padding(14.dp)) {
                val bannerTitle = when (snapshot.launchPhase) {
                    LaunchSimPhase.CAMERA_APPROACH -> strings.cinematicBannerApproach
                    LaunchSimPhase.VEHICLE_PRESENT -> strings.cinematicBannerPresent
                    LaunchSimPhase.SEPARATE_PAUSE -> strings.cinematicBannerSeparate
                    LaunchSimPhase.ASCENT -> strings.cinematicBannerAscent
                    LaunchSimPhase.RETURN -> strings.cinematicBannerReturn
                    else -> strings.missileConsoleTitle
                }
                val accent = when (snapshot.launchPhase) {
                    LaunchSimPhase.ASCENT -> Color(0xFFFF7A2F)
                    LaunchSimPhase.SEPARATE_PAUSE -> DesertGold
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
                        if (snapshot.launchPhase == LaunchSimPhase.VEHICLE_PRESENT) {
                            Text(
                                text = "${strings.elevationPrefix} ${snapshot.launchCradleElevDeg}°",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = DesertGold
                            )
                        } else if (snapshot.launchPhase == LaunchSimPhase.SEPARATE_PAUSE || snapshot.launchPhase == LaunchSimPhase.ASCENT) {
                            Text(
                                text = "${strings.altitudePrefix} ${snapshot.launchAltitudeMeters}${strings.metersUnit}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = TacticalCyan
                            )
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
                .padding(horizontal = 16.dp, vertical = 10.dp),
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
                    .fillMaxWidth(0.88f)
                    .fillMaxHeight(0.92f)
                    .testTag("missile_console_overlay")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize().padding(14.dp)
                ) {
                    // HEADER BAR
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
                                    text = strings.missileConsoleSubtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TacticalTextSecondary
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

                    // SCREEN SELECTOR TABS (Main Status, Base Map, Unit Status, Comms & Brief)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val tabs = listOf(
                            Triple(0, strings.tabMainStatus, Icons.Filled.Dashboard),
                            Triple(1, strings.tabBaseMap, Icons.Filled.Map),
                            Triple(2, strings.tabUnitStatus, Icons.Filled.Groups),
                            Triple(3, strings.tabCommsBrief, Icons.Filled.SettingsInputAntenna)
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
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) Color(0xFF121714) else TacticalCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color(0xFF121714) else TacticalTextPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = TacticalBorder)

                    // ACTIVE INFORMATIONAL DISPLAY CONTENT AREA
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        when (activeTab) {
                            0 -> MainStatusDisplayScreen(snapshot = snapshot, pulsePhase = pulsePhase)
                            1 -> BaseMapDisplayScreen(snapshot = snapshot, pulsePhase = pulsePhase)
                            2 -> UnitStatusDisplayScreen(pulsePhase = pulsePhase)
                            else -> CommsAndBriefDisplayScreen(waveShift = waveShift, pulsePhase = pulsePhase)
                        }
                    }

                    HorizontalDivider(color = TacticalBorder)

                    // PERSISTENT VISUAL SHOWCASE CONTROL BAR (All >= 48.dp height)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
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

@Composable
private fun MainStatusDisplayScreen(snapshot: SimulationSnapshot, pulsePhase: Float) {
    val strings = LocalAppStrings.current
    val liveFluct = 0.02f * sin(pulsePhase * 2.0 * PI).toFloat()

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Left Column: Room Activity, Equipment Condition Gauges & Sequence Prompt
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .weight(1.2f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = strings.mainStatusHeader,
                style = MaterialTheme.typography.labelMedium,
                color = TacticalCyan
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                InfoMetricCard(strings.roomActivityLabel, strings.roomActivityValue, TacticalOlive, Modifier.weight(1f))
                InfoMetricCard(
                    strings.simStatusLabel,
                    strings.translateLaunchPhase(snapshot.launchPhase),
                    if (snapshot.launchPhase == LaunchSimPhase.COUNTDOWN) Color(0xFFFF6D3A) else DesertGold,
                    Modifier.weight(1f)
                )
            }

            Surface(
                color = Color(0x880C1311),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, TacticalBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(10.dp)
                ) {
                    Text(
                        text = strings.equipConditionLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = DesertGold
                    )
                    AnimatedGaugeLine(strings.equipPanelPower, (0.98f + liveFluct * 0.4f).coerceIn(0f, 1f), TacticalOlive)
                    AnimatedGaugeLine(strings.equipPanelCooling, (0.92f - liveFluct).coerceIn(0f, 1f), TacticalCyan)
                    AnimatedGaugeLine(strings.equipPanelTelemetry, (0.96f + liveFluct * 0.5f).coerceIn(0f, 1f), DesertGold)
                    AnimatedGaugeLine(strings.equipPanelComms, (0.95f + liveFluct * 0.3f).coerceIn(0f, 1f), TacticalOlive)
                }
            }

            // Fictional Visual Sequence Guidance Box
            Surface(
                color = Color(0xAA101715),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, DesertGold.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(10.dp)
                ) {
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

        // Right Column: Base Environmental & Weather Monitor
        Surface(
            color = Color(0x880B1312),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.45f)),
            modifier = Modifier.weight(0.85f).fillMaxHeight()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = strings.weatherEnvHeader,
                    style = MaterialTheme.typography.labelMedium,
                    color = TacticalCyan
                )
                EnvStatRow(strings.envTempLabel, "31°C")
                EnvStatRow(strings.envWindLabel, "${11 + (sin(pulsePhase * 2 * PI) * 2).toInt()} KT NW")
                EnvStatRow(strings.envVisLabel, strings.envClearValue)
                EnvStatRow(strings.envPowerGridLabel, strings.envNominalValue)
                HorizontalDivider(color = TacticalBorder.copy(alpha = 0.6f))
                EnvStatRow(strings.statPersonnel, "${snapshot.activeNpcCount}")
                EnvStatRow(strings.statVehicles, "${snapshot.drivableVehicleCount}")
                EnvStatRow(strings.statBuildings, "${snapshot.interactiveDoorCount}")
            }
        }
    }
}

@Composable
private fun BaseMapDisplayScreen(snapshot: SimulationSnapshot, pulsePhase: Float) {
    val strings = LocalAppStrings.current
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = strings.baseMapTitle, style = MaterialTheme.typography.labelMedium, color = TacticalCyan)
            Text(text = strings.baseMapLegend, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary)
        }
        Surface(
            color = Color(0xFF071311),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.55f)),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                val mapW = size.width
                val mapH = size.height
                val worldW = BaseSectorsMetadata.BASE_HALF_W * 2f
                val worldH = BaseSectorsMetadata.BASE_HALF_D * 2f

                fun wx(x: Float) = ((x + BaseSectorsMetadata.BASE_HALF_W) / worldW) * mapW
                fun wz(z: Float) = ((z + BaseSectorsMetadata.BASE_HALF_D) / worldH) * mapH

                // Subtle tactical grid
                for (i in 1..7) {
                    val gx = mapW * (i / 8f)
                    drawLine(TacticalCyan.copy(alpha = 0.12f), Offset(gx, 0f), Offset(gx, mapH), 1f)
                }
                for (j in 1..4) {
                    val gy = mapH * (j / 5f)
                    drawLine(TacticalCyan.copy(alpha = 0.12f), Offset(0f, gy), Offset(mapW, gy), 1f)
                }

                // Draw sector rectangles
                for (i in 0 until BaseSectorsMetadata.SECTORS.size - 1) {
                    val s = BaseSectorsMetadata.SECTORS[i]
                    val l = wx(s.minX)
                    val t = wz(s.minZ)
                    val r = wx(s.maxX)
                    val b = wz(s.maxZ)
                    val highlight = s.id == "missile_unit"
                    drawRect(
                        color = Color(s.colorArgb).copy(alpha = if (highlight) 0.42f else 0.22f),
                        topLeft = Offset(l, t),
                        size = Size((r - l).coerceAtLeast(4f), (b - t).coerceAtLeast(4f))
                    )
                    drawRect(
                        color = Color(s.colorArgb).copy(alpha = if (highlight) 0.95f else 0.55f),
                        topLeft = Offset(l, t),
                        size = Size((r - l).coerceAtLeast(4f), (b - t).coerceAtLeast(4f)),
                        style = Stroke(width = if (highlight) 2.dp.toPx() else 1.dp.toPx())
                    )
                }

                // Animated horizontal scanner sweep bar
                val scanX = mapW * pulsePhase
                drawLine(TacticalCyan.copy(alpha = 0.55f), Offset(scanX, 0f), Offset(scanX, mapH), 2.dp.toPx())

                // Animated pulsing Pad 01 showcase marker at (82, -69)
                val padX = wx(82f)
                val padZ = wz(-69f)
                val ringR = (6f + pulsePhase * 14f).dp.toPx()
                drawCircle(
                    color = Color(0xFFFF8C3A).copy(alpha = (1f - pulsePhase).coerceIn(0f, 1f)),
                    radius = ringR,
                    center = Offset(padX, padZ),
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(color = Color(0xFFFF8C3A), radius = 4.5.dp.toPx(), center = Offset(padX, padZ))

                // Player position marker
                val px = wx(snapshot.playerX.coerceIn(-140f, 140f))
                val pz = wz(snapshot.playerZ.coerceIn(-120f, 120f))
                drawCircle(color = DesertGold, radius = 4.5.dp.toPx(), center = Offset(px, pz))
                drawCircle(color = Color.White, radius = 2.dp.toPx(), center = Offset(px, pz))
            }
        }
    }
}

@Composable
private fun UnitStatusDisplayScreen(pulsePhase: Float) {
    val strings = LocalAppStrings.current
    val pulse = 0.015f * sin(pulsePhase * 2 * PI).toFloat()

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .weight(1.3f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
        ) {
            Text(text = strings.unitStatusTitle, style = MaterialTheme.typography.labelMedium, color = DesertGold)
            UnitReadinessRow(strings.unitGateSecurity, strings.unitReadyTag, 1.0f, TacticalOlive)
            UnitReadinessRow(strings.unitPerimeterPatrol, strings.unitActiveTag, (0.96f + pulse).coerceIn(0f, 1f), TacticalCyan)
            UnitReadinessRow(strings.unitAirDefense, strings.unitReadyTag, (0.98f - pulse).coerceIn(0f, 1f), TacticalCyan)
            UnitReadinessRow(strings.unitMotorPool, strings.unitServicingTag, 0.84f, DesertGold)
            UnitReadinessRow(strings.unitStrategicCmd, strings.unitReadyTag, 1.0f, Color(0xFFFF8C3A))
        }

        Surface(
            color = Color(0x880D1412),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, DesertGold.copy(alpha = 0.5f)),
            modifier = Modifier.weight(0.85f).fillMaxHeight()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(10.dp).verticalScroll(rememberScrollState())
            ) {
                Text(text = strings.maintNoticeHeader, style = MaterialTheme.typography.labelMedium, color = DesertGold)
                Text(text = strings.maintNotice1, style = MaterialTheme.typography.bodySmall, color = TacticalTextPrimary)
                Text(text = strings.maintNotice2, style = MaterialTheme.typography.bodySmall, color = TacticalTextPrimary)
            }
        }
    }
}

@Composable
private fun CommsAndBriefDisplayScreen(waveShift: Float, pulsePhase: Float) {
    val strings = LocalAppStrings.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Left: Animated Signal Waveform + Channel Strips
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1.1f).fillMaxHeight()
        ) {
            Text(text = strings.commsHeader, style = MaterialTheme.typography.labelMedium, color = TacticalCyan)
            Surface(
                color = Color(0xFF071413),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().height(72.dp)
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

        // Right: Fictional Mission & Room Briefing Card
        Surface(
            color = Color(0x880C1412),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, TacticalBorder),
            modifier = Modifier.weight(0.95f).fillMaxHeight()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(12.dp).verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = strings.missionBriefHeader,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = DesertGold
                )
                HorizontalDivider(color = TacticalBorder)
                Text(
                    text = strings.missionBriefBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TacticalTextPrimary
                )
            }
        }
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
            Text(text = value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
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
private fun UnitReadinessRow(unitName: String, tag: String, fraction: Float, color: Color) {
    Surface(
        color = Color(0x66101816),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, TacticalBorder.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = unitName, style = MaterialTheme.typography.labelMedium, color = TacticalTextPrimary)
                Text(text = tag, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = color)
            }
            LinearProgressIndicator(
                progress = { fraction },
                color = color,
                trackColor = Color(0xFF1A2420),
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
            )
        }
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
