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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Radar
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Dedicated LANDSCAPE Military Vehicle Control Overlay.
 * Displayed ONLY while the player is inside one of the 6 drivable military vehicles.
 */
@Composable
fun VehicleDrivingHudOverlay(
    snapshot: SimulationSnapshot,
    onSteer: (Float) -> Unit,
    onThrottle: (Float) -> Unit,
    onBrake: (Float) -> Unit,
    onReverse: (Float) -> Unit,
    onToggleHeadlights: () -> Unit,
    onExitVehicle: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onExitVehicle)

    Box(modifier = modifier.fillMaxSize()) {
        // TOP-CENTER: Compact Vehicle Speedometer, Gear & Name Dashboard
        Surface(
            color = TacticalSurfaceElevated.copy(alpha = 0.90f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.2.dp, DesertGold.copy(alpha = 0.7f)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 6.dp)
                .testTag("vehicle_dashboard_card")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
            ) {
                Column {
                    Text(
                        text = (snapshot.activeVehicleName ?: "MILITARY VEHICLE").uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = DesertGold
                    )
                    Text(
                        text = "DRIVING MODE  •  DRAG SCREEN TO ORBIT CAMERA",
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalTextSecondary
                    )
                }
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = TacticalCyan.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, TacticalCyan)
                    ) {
                        Text(
                            text = snapshot.activeVehicleGear,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = TacticalCyan,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "${snapshot.activeVehicleSpeedKmh}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = TacticalTextPrimary
                    )
                    Text(
                        text = "KM/H",
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalTextSecondary,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }
        }

        // BOTTOM-LEFT: Left / Right Press-and-Hold Steering Pads
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 10.dp, bottom = 10.dp)
        ) {
            HoldableControlPad(
                label = "LEFT",
                testTag = "vehicle_steer_left",
                accentColor = DesertGold,
                widthDp = 72,
                heightDp = 64,
                onPressChanged = { pressed -> onSteer(if (pressed) -1f else 0f) }
            ) { active ->
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.cd_steer_left),
                    tint = if (active) Color(0xFF121714) else DesertGold,
                    modifier = Modifier.size(30.dp)
                )
            }
            HoldableControlPad(
                label = "RIGHT",
                testTag = "vehicle_steer_right",
                accentColor = DesertGold,
                widthDp = 72,
                heightDp = 64,
                onPressChanged = { pressed -> onSteer(if (pressed) 1f else 0f) }
            ) { active ->
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.cd_steer_right),
                    tint = if (active) Color(0xFF121714) else DesertGold,
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        // BOTTOM-CENTER: Headlights & Exit Vehicle Quick Actions
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        ) {
            Surface(
                color = if (snapshot.activeVehicleHeadlightsOn) DesertGold else TacticalSurface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.2.dp, if (snapshot.activeVehicleHeadlightsOn) DesertGold else TacticalBorder),
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onToggleHeadlights)
                    .testTag("vehicle_headlights_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Highlight,
                        contentDescription = stringResource(R.string.cd_vehicle_lights),
                        tint = if (snapshot.activeVehicleHeadlightsOn) Color(0xFF121714) else DesertGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (snapshot.activeVehicleHeadlightsOn) "LIGHTS ON" else "LIGHTS",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (snapshot.activeVehicleHeadlightsOn) Color(0xFF121714) else TacticalTextPrimary
                    )
                }
            }

            Surface(
                color = Color(0xFFD64B3A),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.2.dp, Color(0xFFFFA59A)),
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onExitVehicle)
                    .testTag("vehicle_exit_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = stringResource(R.string.cd_exit_vehicle),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "EXIT VEHICLE",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
            }
        }

        // BOTTOM-RIGHT: Reverse, Brake & Accelerator Hold Pedals
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 10.dp)
        ) {
            HoldableControlPad(
                label = "REV",
                testTag = "vehicle_reverse_pedal",
                accentColor = TacticalCyan,
                widthDp = 62,
                heightDp = 56,
                onPressChanged = { pressed -> onReverse(if (pressed) 1f else 0f) }
            ) { active ->
                Text(
                    text = "R",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (active) Color(0xFF121714) else TacticalCyan
                )
            }
            HoldableControlPad(
                label = "BRAKE",
                testTag = "vehicle_brake_pedal",
                accentColor = Color(0xFFE05242),
                widthDp = 68,
                heightDp = 64,
                onPressChanged = { pressed -> onBrake(if (pressed) 1f else 0f) }
            ) { active ->
                Text(
                    text = "STOP",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (active) Color.White else Color(0xFFFF887A)
                )
            }
            HoldableControlPad(
                label = "ACCEL",
                testTag = "vehicle_accel_pedal",
                accentColor = TacticalOlive,
                widthDp = 76,
                heightDp = 82,
                onPressChanged = { pressed -> onThrottle(if (pressed) 1f else 0f) }
            ) { active ->
                Text(
                    text = "GAS",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (active) Color(0xFF121714) else Color(0xFFBEF29A)
                )
            }
        }
    }
}

@Composable
private fun HoldableControlPad(
    label: String,
    testTag: String,
    accentColor: Color,
    widthDp: Int,
    heightDp: Int,
    onPressChanged: (Boolean) -> Unit,
    content: @Composable (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }

    Surface(
        color = if (pressed) accentColor else TacticalSurface.copy(alpha = 0.88f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, if (pressed) Color.White else accentColor.copy(alpha = 0.78f)),
        modifier = Modifier
            .size(width = widthDp.dp, height = heightDp.dp)
            .testTag(testTag)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressChanged(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onPressChanged(false)
                }
            }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            content(pressed)
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                fontWeight = FontWeight.Bold,
                color = if (pressed) Color(0xFF121714) else TacticalTextSecondary
            )
        }
    }
}

/**
 * Fictional Radar Control Room Interactive Console Overlay (Game Visual Atmosphere Only).
 */
@Composable
fun RadarControlConsoleOverlay(
    stationLabel: String,
    onExitStation: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onExitStation)

    var selectedMode by remember { mutableIntStateOf(0) }
    val modes = listOf("AIRSPACE SWEEP", "PERIMETER GRID", "WEATHER BAND")

    val inf = rememberInfiniteTransition(label = "radarSweep")
    val sweepDeg by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Restart),
        label = "sweepAngle"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0x88060D0B))
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = TacticalSurfaceElevated.copy(alpha = 0.96f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, TacticalCyan.copy(alpha = 0.8f)),
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .fillMaxHeight(0.86f)
                .testTag("radar_console_overlay")
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize().padding(16.dp)
            ) {
                // Left: Animated Fictional Circular Radar Scope
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF071514))
                        .padding(12.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val c = Offset(size.width * 0.5f, size.height * 0.5f)
                        val r = size.minDimension * 0.46f
                        val scopeCol = if (selectedMode == 2) Color(0xFF56C9FF) else TacticalCyan

                        // Concentric range rings
                        for (ring in 1..4) {
                            drawCircle(
                                color = scopeCol.copy(alpha = 0.25f),
                                radius = r * (ring / 4f),
                                center = c,
                                style = Stroke(width = 1.2.dp.toPx())
                            )
                        }
                        // Crosshairs
                        drawLine(scopeCol.copy(alpha = 0.22f), Offset(c.x - r, c.y), Offset(c.x + r, c.y), 1.dp.toPx())
                        drawLine(scopeCol.copy(alpha = 0.22f), Offset(c.x, c.y - r), Offset(c.x, c.y + r), 1.dp.toPx())

                        // Rotating sweep beam & phosphor trail
                        val rad = sweepDeg * (PI / 180.0)
                        val tip = Offset(c.x + cos(rad).toFloat() * r, c.y + sin(rad).toFloat() * r)
                        drawLine(
                            brush = Brush.linearGradient(listOf(scopeCol.copy(alpha = 0.2f), scopeCol)),
                            start = c,
                            end = tip,
                            strokeWidth = 2.5.dp.toPx()
                        )
                        drawArc(
                            color = scopeCol.copy(alpha = 0.14f),
                            startAngle = sweepDeg - 38f,
                            sweepAngle = 38f,
                            useCenter = true,
                            topLeft = Offset(c.x - r, c.y - r),
                            size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f)
                        )

                        // Fictional simulated radar tracks (purely visual)
                        val blips = listOf(
                            Triple(0.45f, 35f, "SIM-01"),
                            Triple(0.72f, 148f, "SIM-02"),
                            Triple(0.58f, 260f, "SIM-03"),
                            Triple(0.30f, 310f, "PATROL")
                        )
                        for ((distF, angF, _) in blips) {
                            val bRad = angF * (PI / 180.0)
                            val bx = c.x + cos(bRad).toFloat() * r * distF
                            val by = c.y + sin(bRad).toFloat() * r * distF
                            val diff = ((sweepDeg - angF) % 360f + 360f) % 360f
                            val glow = (1f - diff / 260f).coerceIn(0.25f, 1f)
                            drawCircle(color = scopeCol.copy(alpha = glow), radius = 4.dp.toPx(), center = Offset(bx, by))
                            drawCircle(color = scopeCol.copy(alpha = glow * 0.35f), radius = 8.dp.toPx(), center = Offset(bx, by))
                        }
                    }
                }

                // Right: Tactical Status Readouts & Mode Switcher
                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.weight(0.95f).fillMaxHeight()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Radar, contentDescription = null, tint = TacticalCyan, modifier = Modifier.size(22.dp))
                                Text(
                                    text = stationLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TacticalCyan
                                )
                            }
                            IconButton(
                                onClick = onExitStation,
                                modifier = Modifier.testTag("close_radar_console_button")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close_panel), tint = TacticalTextSecondary)
                            }
                        }
                        HorizontalDivider(color = TacticalBorder)

                        Text(
                            text = "FICTIONAL BASE MONITORING CONSOLE",
                            style = MaterialTheme.typography.labelSmall,
                            color = DesertGold
                        )

                        // Mode selector chips (>= 48.dp height)
                        modes.forEachIndexed { idx, title ->
                            val active = idx == selectedMode
                            Surface(
                                color = if (active) TacticalCyan else Color(0x55121B19),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (active) TacticalCyan else TacticalBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { selectedMode = idx }
                                    .testTag("radar_mode_$idx")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) Color(0xFF0A1412) else TacticalTextPrimary
                                    )
                                    Text(
                                        text = if (active) "ACTIVE" else "STANDBY",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) Color(0xFF0A1412) else TacticalTextSecondary
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "SECTOR G DISH: ROTATING 20°/S  •  4 SIM TRACKS NOMINAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalTextSecondary
                        )
                    }

                    Surface(
                        color = DesertGold,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onExitStation)
                            .testTag("leave_radar_console_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "LEAVE RADAR CONSOLE",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF121714)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Fictional Ballistic Missile Control Room Console Overlay & Cinematic Launch Banner.
 * Purely stylized game-only simulation interface with 2-step confirmation and external visual launch camera.
 */
@Composable
fun MissileControlConsoleOverlay(
    snapshot: SimulationSnapshot,
    onArmLaunch: () -> Unit,
    onStartLaunch: () -> Unit,
    onCancelLaunch: () -> Unit,
    onExitStation: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onExitStation)

    // During LAUNCHING phase, collapse overlay to a sleek cinematic telemetry strip so the 3D rocket launch fills the screen!
    if (snapshot.launchPhase == LaunchSimPhase.LAUNCHING) {
        Box(modifier = modifier.fillMaxSize().padding(14.dp)) {
            Surface(
                color = TacticalSurfaceElevated.copy(alpha = 0.88f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, Color(0xFFFF8C3A)),
                modifier = Modifier.align(Alignment.TopCenter).testTag("launch_cinematic_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Filled.RocketLaunch, contentDescription = null, tint = Color(0xFFFF8C3A), modifier = Modifier.size(22.dp))
                    Text(
                        text = "VISUAL LAUNCH SIMULATION ACTIVE",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFFFB26B)
                    )
                    Text(
                        text = "ALT ${snapshot.launchAltitudeMeters}M",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TacticalCyan
                    )
                }
            }
        }
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0x880D0807))
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = TacticalSurfaceElevated.copy(alpha = 0.96f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                width = 1.5.dp,
                color = when (snapshot.launchPhase) {
                    LaunchSimPhase.ARMED, LaunchSimPhase.COUNTDOWN -> Color(0xFFFF6D3A)
                    else -> DesertGold
                }
            ),
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .testTag("missile_console_overlay")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.RocketLaunch, contentDescription = null, tint = Color(0xFFFF8C3A), modifier = Modifier.size(24.dp))
                        Column {
                            Text(
                                text = snapshot.activeStationLabel ?: "LAUNCH COMMAND CONSOLE",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = DesertGold
                            )
                            Text(
                                text = "FICTIONAL GAME LAUNCH VISUALIZATION SYSTEM  •  PAD 01",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalTextSecondary
                            )
                        }
                    }
                    IconButton(
                        onClick = onExitStation,
                        modifier = Modifier.testTag("close_missile_console_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close_panel), tint = TacticalTextSecondary)
                    }
                }
                HorizontalDivider(color = TacticalBorder)

                // Fictional Readiness Indicators Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ReadinessChip("PAD CLEAR", "GREEN", TacticalOlive, Modifier.weight(1f))
                    ReadinessChip("WEATHER SIM", "CLEAR", TacticalCyan, Modifier.weight(1f))
                    ReadinessChip(
                        "SIM STATUS",
                        snapshot.launchPhase.label,
                        if (snapshot.launchPhase == LaunchSimPhase.COUNTDOWN) Color(0xFFFF6D3A) else DesertGold,
                        Modifier.weight(1f)
                    )
                }

                // Countdown / Status Center Panel
                Surface(
                    color = Color(0xAA101614),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, TacticalBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Column {
                            Text(
                                text = when (snapshot.launchPhase) {
                                    LaunchSimPhase.IDLE -> "Step 1: Arm fictional visual launch sequence."
                                    LaunchSimPhase.ARMED -> "Step 2: Confirm to begin 5-second visual countdown."
                                    LaunchSimPhase.COUNTDOWN -> "External pad camera staging — liftoff imminent!"
                                    LaunchSimPhase.COMPLETE -> "Visual launch showcase completed cleanly."
                                    else -> ""
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TacticalTextPrimary
                            )
                            Text(
                                text = "Camera automatically transitions to Pad 01 during liftoff and returns afterward.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalTextSecondary
                            )
                        }
                        if (snapshot.launchPhase == LaunchSimPhase.COUNTDOWN) {
                            Text(
                                text = "T-${snapshot.launchCountdownSec}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFFF6D3A)
                            )
                        }
                    }
                }

                // Action Row (All >= 48.dp height)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    when (snapshot.launchPhase) {
                        LaunchSimPhase.IDLE, LaunchSimPhase.COMPLETE -> {
                            Surface(
                                color = DesertGold,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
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
                                    Text("ARM SIMULATION", fontWeight = FontWeight.ExtraBold, color = Color(0xFF121714))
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
                                    Text("INITIATE VISUAL LAUNCH", fontWeight = FontWeight.ExtraBold, color = Color.White)
                                }
                            }
                            Surface(
                                color = TacticalSurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, TacticalBorder),
                                modifier = Modifier
                                    .weight(0.7f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onCancelLaunch)
                                    .testTag("missile_cancel_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("ABORT", fontWeight = FontWeight.Bold, color = TacticalTextPrimary)
                                }
                            }
                        }
                        LaunchSimPhase.COUNTDOWN -> {
                            Surface(
                                color = TacticalSurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.2.dp, Color(0xFFFF6D3A)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onCancelLaunch)
                                    .testTag("missile_cancel_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("CANCEL COUNTDOWN", fontWeight = FontWeight.ExtraBold, color = Color(0xFFFF8C69))
                                }
                            }
                        }
                        LaunchSimPhase.LAUNCHING -> Unit
                    }

                    Surface(
                        color = TacticalSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, TacticalBorder),
                        modifier = Modifier
                            .weight(0.65f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onExitStation)
                            .testTag("leave_missile_console_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("LEAVE CONSOLE", fontWeight = FontWeight.Bold, color = TacticalTextPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadinessChip(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        color = Color(0x66121A17),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.65f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary)
            Text(text = value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = color)
        }
    }
}

/**
 * Fictional Vehicle & Equipment Maintenance Inspection & Repair Overlay.
 */
@Composable
fun MaintenanceInspectionOverlay(
    snapshot: SimulationSnapshot,
    onStartRepair: () -> Unit,
    onExitStation: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onExitStation)

    val cond = snapshot.maintConditionPercent.coerceIn(0, 100)
    val isComplete = cond >= 100

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0x77090D0B))
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = TacticalSurfaceElevated.copy(alpha = 0.96f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, if (isComplete) TacticalOlive else DesertGold),
            modifier = Modifier
                .fillMaxWidth(0.64f)
                .testTag("maintenance_overlay")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(18.dp)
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
                            imageVector = if (isComplete) Icons.Filled.CheckCircle else Icons.Filled.Build,
                            contentDescription = null,
                            tint = if (isComplete) TacticalOlive else DesertGold,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = snapshot.activeStationLabel ?: "MAINTENANCE BAY",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = DesertGold
                            )
                            Text(
                                text = "MOTOR POOL FIELD DIAGNOSTICS & SERVICING",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalTextSecondary
                            )
                        }
                    }
                    IconButton(
                        onClick = onExitStation,
                        modifier = Modifier.testTag("close_maintenance_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close_panel), tint = TacticalTextSecondary)
                    }
                }
                HorizontalDivider(color = TacticalBorder)

                // Fictional subsystem condition indicators
                MaintenanceBarRow("OVERALL READINESS", cond / 100f, if (isComplete) TacticalOlive else DesertGold)
                MaintenanceBarRow("CHASSIS & SUSPENSION", ((cond + 6).coerceAtMost(100)) / 100f, TacticalCyan)
                MaintenanceBarRow("DRIVETRAIN & FLUIDS", ((cond - 4).coerceIn(20, 100)) / 100f, DesertGold)
                MaintenanceBarRow("ELECTRONICS & LIGHTS", ((cond + 10).coerceAtMost(100)) / 100f, TacticalOlive)

                if (snapshot.maintRepairActive) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "SERVICING IN PROGRESS... ${(snapshot.maintRepairProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = TacticalCyan
                        )
                        LinearProgressIndicator(
                            progress = { snapshot.maintRepairProgress },
                            color = TacticalCyan,
                            trackColor = Color(0xFF1A2420),
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        color = if (isComplete) TacticalOlive.copy(alpha = 0.35f) else DesertGold,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (isComplete) TacticalOlive else DesertGold),
                        modifier = Modifier
                            .weight(1.2f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !snapshot.maintRepairActive && !isComplete, onClick = onStartRepair)
                            .testTag("start_maintenance_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = when {
                                    isComplete -> "UNIT 100% READY"
                                    snapshot.maintRepairActive -> "REPAIRING..."
                                    else -> "START MAINTENANCE"
                                },
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isComplete) TacticalTextPrimary else Color(0xFF121714)
                            )
                        }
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
                            .testTag("leave_maintenance_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("CLOSE", fontWeight = FontWeight.Bold, color = TacticalTextPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MaintenanceBarRow(label: String, progress: Float, tint: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary)
            Text(text = "${(progress * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = tint)
        }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            color = tint,
            trackColor = Color(0xFF1A2420),
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
        )
    }
}
