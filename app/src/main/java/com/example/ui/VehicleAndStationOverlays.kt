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
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Videocam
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.SimulationSnapshot
import com.example.engine.VehicleCameraMode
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
 * Phase 05: Adds TPS <-> 3D Cockpit camera switching, blinking left/right turn signals,
 * and a clean non-overlapping reactive Cockpit Instrument Cluster when in COCKPIT_INTERIOR view.
 */
@Composable
fun VehicleDrivingHudOverlay(
    snapshot: SimulationSnapshot,
    onSteer: (Float) -> Unit,
    onThrottle: (Float) -> Unit,
    onBrake: (Float) -> Unit,
    onReverse: (Float) -> Unit,
    onToggleHeadlights: () -> Unit,
    onToggleCameraMode: () -> Unit,
    onToggleLeftTurn: () -> Unit,
    onToggleRightTurn: () -> Unit,
    onExitVehicle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isCockpit = snapshot.vehicleCameraMode == VehicleCameraMode.COCKPIT_INTERIOR
    val leftBlinkLit = snapshot.activeVehicleLeftTurnOn && snapshot.turnSignalBlinkOn
    val rightBlinkLit = snapshot.activeVehicleRightTurnOn && snapshot.turnSignalBlinkOn
    val amberSignal = Color(0xFFFFB224)

    BackHandler(onBack = onExitVehicle)

    // Keep steering on the LEFT and pedals on the RIGHT for ergonomic landscape driving
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(modifier = modifier.fillMaxSize()) {
            // TOP-CENTER: Compact Vehicle Header (full speed/gear in TPS; slim windshield-clear banner in Cockpit)
            CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
                Surface(
                    color = TacticalSurfaceElevated.copy(alpha = if (isCockpit) 0.76f else 0.90f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.2.dp, (if (isCockpit) TacticalCyan else DesertGold).copy(alpha = 0.72f)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 6.dp)
                        .testTag("vehicle_dashboard_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Column {
                            val vehicleName = strings.translateVehicleName(snapshot.activeVehicleName)
                            Text(
                                text = if (strings.language == AppLanguage.ENGLISH) vehicleName.uppercase() else vehicleName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isCockpit) TacticalCyan else DesertGold
                            )
                            Text(
                                text = if (isCockpit) strings.cockpitModeHint else strings.drivingModeHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalTextSecondary
                            )
                        }
                        if (!isCockpit) {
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
                                    text = strings.speedUnitKmh,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TacticalTextSecondary,
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                            }
                        }
                    }
                }
            }

            // BOTTOM-LEFT: Left / Right Press-and-Hold Steering Pads
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 10.dp, bottom = 10.dp)
            ) {
                HoldableControlPad(
                    label = strings.steerLeft,
                    testTag = "vehicle_steer_left",
                    accentColor = DesertGold,
                    widthDp = 68,
                    heightDp = 62,
                    onPressChanged = { pressed -> onSteer(if (pressed) -1f else 0f) }
                ) { active ->
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = strings.cdSteerLeft,
                        tint = if (active) Color(0xFF121714) else DesertGold,
                        modifier = Modifier.size(28.dp)
                    )
                }
                HoldableControlPad(
                    label = strings.steerRight,
                    testTag = "vehicle_steer_right",
                    accentColor = DesertGold,
                    widthDp = 68,
                    heightDp = 62,
                    onPressChanged = { pressed -> onSteer(if (pressed) 1f else 0f) }
                ) { active ->
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = strings.cdSteerRight,
                        tint = if (active) Color(0xFF121714) else DesertGold,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            // BOTTOM-CENTER: Reactive Cockpit Instrument Cluster (in Cockpit view) + Vehicle Utility Action Row
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp)
            ) {
                if (isCockpit) {
                    CockpitInstrumentCluster(
                        snapshot = snapshot,
                        leftBlinkLit = leftBlinkLit,
                        rightBlinkLit = rightBlinkLit
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Turn Signal (>= 48.dp touch target)
                    Surface(
                        color = when {
                            leftBlinkLit -> amberSignal
                            snapshot.activeVehicleLeftTurnOn -> amberSignal.copy(alpha = 0.28f)
                            else -> TacticalSurface
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.2.dp, if (snapshot.activeVehicleLeftTurnOn) amberSignal else TacticalBorder),
                        modifier = Modifier
                            .size(width = 48.dp, height = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleLeftTurn)
                            .testTag("vehicle_turn_left_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = strings.cdLeftTurnSignal,
                                tint = if (leftBlinkLit) Color(0xFF121714) else amberSignal,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    // Camera Switch: 3RD PERSON <-> COCKPIT (>= 48.dp height)
                    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
                        Surface(
                            color = if (isCockpit) TacticalCyan else TacticalSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.2.dp, if (isCockpit) TacticalCyan else TacticalBorder),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onToggleCameraMode)
                                .testTag("vehicle_camera_toggle_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Icon(
                                    imageVector = if (isCockpit) Icons.Filled.DirectionsCar else Icons.Filled.Videocam,
                                    contentDescription = strings.cdSwitchVehicleCam,
                                    tint = if (isCockpit) Color(0xFF0A1412) else TacticalCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isCockpit) strings.camVehicleTps else strings.camCockpit,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isCockpit) Color(0xFF0A1412) else TacticalTextPrimary
                                )
                            }
                        }

                        // Headlights Toggle (>= 48.dp height)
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
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Highlight,
                                    contentDescription = strings.cdVehicleLights,
                                    tint = if (snapshot.activeVehicleHeadlightsOn) Color(0xFF121714) else DesertGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (snapshot.activeVehicleHeadlightsOn) strings.lightsOn else strings.lightsOff,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (snapshot.activeVehicleHeadlightsOn) Color(0xFF121714) else TacticalTextPrimary
                                )
                            }
                        }

                        // Exit Vehicle (>= 48.dp height)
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
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 11.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                    contentDescription = strings.cdExitVehicle,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = strings.exitVehicle,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // Right Turn Signal (>= 48.dp touch target)
                    Surface(
                        color = when {
                            rightBlinkLit -> amberSignal
                            snapshot.activeVehicleRightTurnOn -> amberSignal.copy(alpha = 0.28f)
                            else -> TacticalSurface
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.2.dp, if (snapshot.activeVehicleRightTurnOn) amberSignal else TacticalBorder),
                        modifier = Modifier
                            .size(width = 48.dp, height = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleRightTurn)
                            .testTag("vehicle_turn_right_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = strings.cdRightTurnSignal,
                                tint = if (rightBlinkLit) Color(0xFF121714) else amberSignal,
                                modifier = Modifier.size(26.dp)
                            )
                        }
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
                    label = strings.pedalRevLabel,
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
                    label = strings.pedalBrakeLabel,
                    testTag = "vehicle_brake_pedal",
                    accentColor = Color(0xFFE05242),
                    widthDp = 68,
                    heightDp = 64,
                    onPressChanged = { pressed -> onBrake(if (pressed) 1f else 0f) }
                ) { active ->
                    Text(
                        text = strings.pedalStopShort,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (active) Color.White else Color(0xFFFF887A)
                    )
                }
                HoldableControlPad(
                    label = strings.pedalAccelLabel,
                    testTag = "vehicle_accel_pedal",
                    accentColor = TacticalOlive,
                    widthDp = 76,
                    heightDp = 82,
                    onPressChanged = { pressed -> onThrottle(if (pressed) 1f else 0f) }
                ) { active ->
                    Text(
                        text = strings.pedalGasShort,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (active) Color(0xFF121714) else Color(0xFFBEF29A)
                    )
                }
            }
        }
    }
}

/**
 * Phase 05 Reactive Cockpit Instrument Cluster HUD.
 * Compact landscape gauge cluster centered above the action strip in COCKPIT_INTERIOR view
 * so it never obscures the windshield or overlaps steering pads / pedals.
 */
@Composable
private fun CockpitInstrumentCluster(
    snapshot: SimulationSnapshot,
    leftBlinkLit: Boolean,
    rightBlinkLit: Boolean
) {
    val strings = LocalAppStrings.current
    val speedFrac = (snapshot.activeVehicleSpeedKmh / 70f).coerceIn(0f, 1f)
    val rpmFrac = snapshot.activeVehicleRpmNorm.coerceIn(0f, 1f)
    val fuelFrac = (snapshot.activeVehicleFuelPercent / 100f).coerceIn(0f, 1f)
    val condFrac = (snapshot.activeVehicleConditionPercent / 100f).coerceIn(0f, 1f)
    val lowFuel = snapshot.activeVehicleFuelPercent <= 20
    val needsService = snapshot.activeVehicleConditionPercent <= 65
    val amberCol = Color(0xFFFFB224)
    val brakeRed = Color(0xFFFF4B3A)

    Surface(
        color = Color(0xD80A110F),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.2.dp, TacticalCyan.copy(alpha = 0.65f)),
        modifier = Modifier.testTag("cockpit_instrument_cluster")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            // Left Dial: Speedometer Arc Gauge
            CockpitDialGauge(
                valueText = "${snapshot.activeVehicleSpeedKmh}",
                unitText = strings.speedUnitKmh,
                fraction = speedFrac,
                accent = TacticalCyan,
                warningZone = false
            )

            // Center Telemetry Readout & Indicator LEDs
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.width(156.dp)
            ) {
                // Top LED Indicator Strip: L-TURN | HEADLIGHTS | GEAR | BRAKE | R-TURN
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DashboardLedPill(
                        label = "◀",
                        lit = leftBlinkLit,
                        activeColor = amberCol
                    )
                    DashboardLedPill(
                        label = "☀",
                        lit = snapshot.activeVehicleHeadlightsOn,
                        activeColor = Color(0xFF66E6FF)
                    )
                    Surface(
                        color = TacticalCyan.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(5.dp),
                        border = BorderStroke(1.dp, TacticalCyan)
                    ) {
                        Text(
                            text = snapshot.activeVehicleGear,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = TacticalCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp)
                        )
                    }
                    DashboardLedPill(
                        label = strings.dashBrakeTag,
                        lit = snapshot.activeVehicleBraking,
                        activeColor = brakeRed
                    )
                    DashboardLedPill(
                        label = "▶",
                        lit = rightBlinkLit,
                        activeColor = amberCol
                    )
                }

                // Fuel & Condition Micro-Bars
                CockpitMicroBar(
                    label = strings.dashFuel,
                    valueLabel = "${snapshot.activeVehicleFuelPercent}%",
                    fraction = fuelFrac,
                    color = if (lowFuel) brakeRed else TacticalOlive
                )
                CockpitMicroBar(
                    label = strings.dashCond,
                    valueLabel = "${snapshot.activeVehicleConditionPercent}%",
                    fraction = condFrac,
                    color = if (needsService) amberCol else TacticalCyan
                )

                // Temp, Battery & Warning Flags
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${strings.dashTemp} ${snapshot.activeVehicleTempC}°C",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = if (snapshot.activeVehicleTempC >= 102) brakeRed else TacticalTextSecondary
                    )
                    Text(
                        text = "${strings.dashBatt} ${String.format(java.util.Locale.US, "%.1fV", snapshot.activeVehicleBatteryVolts)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = TacticalTextSecondary
                    )
                    if (lowFuel || needsService) {
                        Text(
                            text = if (lowFuel) strings.dashLowFuelTag else strings.dashServiceTag,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            fontWeight = FontWeight.ExtraBold,
                            color = if (lowFuel) brakeRed else amberCol
                        )
                    }
                }
            }

            // Right Dial: RPM Tachometer Arc Gauge
            CockpitDialGauge(
                valueText = String.format(java.util.Locale.US, "%.1f", 0.8f + rpmFrac * 4.2f),
                unitText = "${strings.dashRpm} x1k",
                fraction = rpmFrac,
                accent = if (rpmFrac > 0.82f) brakeRed else DesertGold,
                warningZone = true
            )
        }
    }
}

@Composable
private fun CockpitDialGauge(
    valueText: String,
    unitText: String,
    fraction: Float,
    accent: Color,
    warningZone: Boolean
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(62.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 5.dp.toPx()
            val pad = stroke * 0.6f
            val arcSize = androidx.compose.ui.geometry.Size(size.width - pad * 2f, size.height - pad * 2f)
            val topLeft = Offset(pad, pad)
            // Track arc (225 deg sweep from 135 deg)
            drawArc(
                color = Color(0xFF1B2723),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke)
            )
            if (warningZone) {
                drawArc(
                    color = Color(0x66FF4B3A),
                    startAngle = 355f,
                    sweepAngle = 50f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke)
                )
            }
            drawArc(
                color = accent,
                startAngle = 135f,
                sweepAngle = 270f * fraction.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = TacticalTextPrimary
            )
            Text(
                text = unitText,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                color = TacticalTextSecondary
            )
        }
    }
}

@Composable
private fun DashboardLedPill(label: String, lit: Boolean, activeColor: Color) {
    Surface(
        color = if (lit) activeColor else Color(0x4419231F),
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, if (lit) activeColor else TacticalBorder.copy(alpha = 0.45f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            fontWeight = FontWeight.ExtraBold,
            color = if (lit) Color(0xFF0E1412) else TacticalTextSecondary.copy(alpha = 0.55f),
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun CockpitMicroBar(label: String, valueLabel: String, fraction: Float, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = TacticalTextSecondary,
            modifier = Modifier.width(34.dp),
            maxLines = 1
        )
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            color = color,
            trackColor = Color(0xFF1A2521),
            modifier = Modifier
                .weight(1f)
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
        )
        Text(
            text = valueLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.width(30.dp),
            maxLines = 1
        )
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
    val strings = LocalAppStrings.current
    BackHandler(onBack = onExitStation)

    var selectedMode by remember { mutableIntStateOf(0) }
    val modes = strings.radarModes

    val inf = rememberInfiniteTransition(label = "radarSweep")
    val sweepDeg by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Restart),
        label = "sweepAngle"
    )

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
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
                    // Left/Start: Animated Fictional Circular Radar Scope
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

                    // Right/End: Tactical Status Readouts & Mode Switcher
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
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Radar, contentDescription = null, tint = TacticalCyan, modifier = Modifier.size(22.dp))
                                    Text(
                                        text = strings.translateStationLabel(stationLabel),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TacticalCyan,
                                        maxLines = 1
                                    )
                                }
                                IconButton(
                                    onClick = onExitStation,
                                    modifier = Modifier.testTag("close_radar_console_button")
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = strings.cdClose, tint = TacticalTextSecondary)
                                }
                            }
                            HorizontalDivider(color = TacticalBorder)

                            Text(
                                text = strings.radarConsoleSubtitle,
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
                                            text = if (active) strings.statusActive else strings.statusStandby,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (active) Color(0xFF0A1412) else TacticalTextSecondary
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = strings.radarDishTelemetry,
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
                                    text = strings.leaveRadarConsole,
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
    val strings = LocalAppStrings.current
    BackHandler(onBack = onExitStation)

    val cond = snapshot.maintConditionPercent.coerceIn(0, 100)
    val isComplete = cond >= 100

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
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
                    .fillMaxWidth(0.66f)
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (isComplete) Icons.Filled.CheckCircle else Icons.Filled.Build,
                                contentDescription = null,
                                tint = if (isComplete) TacticalOlive else DesertGold,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = snapshot.activeStationLabel?.let { strings.translateStationLabel(it) } ?: strings.maintBayFallback,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = DesertGold
                                )
                                Text(
                                    text = strings.maintBaySubtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TacticalTextSecondary
                                )
                            }
                        }
                        IconButton(
                            onClick = onExitStation,
                            modifier = Modifier.testTag("close_maintenance_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = strings.cdClose, tint = TacticalTextSecondary)
                        }
                    }
                    HorizontalDivider(color = TacticalBorder)

                    // Fictional subsystem condition indicators
                    MaintenanceBarRow(strings.maintOverall, cond / 100f, if (isComplete) TacticalOlive else DesertGold)
                    MaintenanceBarRow(strings.maintChassis, ((cond + 6).coerceAtMost(100)) / 100f, TacticalCyan)
                    MaintenanceBarRow(strings.maintDrivetrain, ((cond - 4).coerceIn(20, 100)) / 100f, DesertGold)
                    MaintenanceBarRow(strings.maintElectronics, ((cond + 10).coerceAtMost(100)) / 100f, TacticalOlive)

                    if (snapshot.maintRepairActive) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "${strings.maintServicingInProgress} ${(snapshot.maintRepairProgress * 100).toInt()}%",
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
                                        isComplete -> strings.maintUnitReady
                                        snapshot.maintRepairActive -> strings.maintRepairing
                                        else -> strings.maintStartBtn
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
                                Text(strings.maintLeaveBtn, fontWeight = FontWeight.Bold, color = TacticalTextPrimary)
                            }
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
