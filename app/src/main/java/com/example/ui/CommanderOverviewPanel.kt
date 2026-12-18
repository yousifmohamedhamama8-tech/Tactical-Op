package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Security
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.SimulationSnapshot
import com.example.engine.WeatherCondition
import com.example.engine.WeatherSettings
import com.example.ui.theme.DesertGold
import com.example.ui.theme.TacticalAlert
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalOlive
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalSurfaceElevated
import com.example.ui.theme.TacticalTextPrimary
import com.example.ui.theme.TacticalTextSecondary
import com.example.world.BaseSectorsMetadata
import com.example.world.BreakdownEventType
import com.example.world.CommandMeetingTopic
import com.example.world.FormationPhase
import com.example.world.GateInspectionRecord
import com.example.world.InspectionStatus
import com.example.world.MaintenanceEventFrequency
import com.example.world.SectorZoneInfo
import kotlin.math.roundToInt

/**
 * Reusable Dynamic Weather Settings block used across Main Menu Settings, In-Game Settings,
 * and Commander Mode Weather tab. Operates completely independently from World Time.
 */
@Composable
fun DynamicWeatherSettingsSection(
    weatherSettings: WeatherSettings,
    activeCondition: WeatherCondition,
    tagPrefix: String,
    onSetWeatherEnabled: (Boolean) -> Unit,
    onSetWeatherAuto: (Boolean) -> Unit,
    onSelectWeatherCondition: (WeatherCondition) -> Unit,
    onSetWeatherIntensity: (Float) -> Unit
) {
    val strings = LocalAppStrings.current
    val p9 = strings.p9

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    imageVector = Icons.Filled.Cloud,
                    contentDescription = null,
                    tint = TacticalCyan,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = p9.labelDynamicWeather,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = TacticalCyan
                )
            }
            Text(
                text = if (weatherSettings.dynamicWeatherEnabled) {
                    strings.translateWeatherCondition(activeCondition)
                } else {
                    p9.weatherOffTag
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = if (weatherSettings.dynamicWeatherEnabled) DesertGold else TacticalTextSecondary
            )
        }

        // Enable / Disable Dynamic Weather Switch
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
                    .padding(horizontal = 10.dp, vertical = 2.dp)
            ) {
                Text(
                    text = p9.labelWeatherEnabled,
                    style = MaterialTheme.typography.labelSmall,
                    color = TacticalTextPrimary
                )
                Switch(
                    checked = weatherSettings.dynamicWeatherEnabled,
                    onCheckedChange = onSetWeatherEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF121714),
                        checkedTrackColor = TacticalCyan,
                        uncheckedThumbColor = TacticalTextSecondary,
                        uncheckedTrackColor = Color(0xFF1E2623)
                    ),
                    modifier = Modifier.testTag("${tagPrefix}_weather_enabled_toggle")
                )
            }
        }

        // Automatic Weather Changes Switch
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
                    .padding(horizontal = 10.dp, vertical = 2.dp)
            ) {
                Text(
                    text = p9.labelAutoWeather,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (weatherSettings.dynamicWeatherEnabled) TacticalTextPrimary else TacticalTextSecondary
                )
                Switch(
                    checked = weatherSettings.autoWeatherChanges,
                    enabled = weatherSettings.dynamicWeatherEnabled,
                    onCheckedChange = onSetWeatherAuto,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF121714),
                        checkedTrackColor = DesertGold,
                        uncheckedThumbColor = TacticalTextSecondary,
                        uncheckedTrackColor = Color(0xFF1E2623)
                    ),
                    modifier = Modifier.testTag("${tagPrefix}_weather_auto_toggle")
                )
            }
        }

        // Manual Weather Condition Selector (all 8 conditions, 48.dp touch targets)
        Text(
            text = p9.labelManualWeather,
            style = MaterialTheme.typography.labelSmall,
            color = TacticalTextSecondary
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            WeatherCondition.entries.chunked(2).forEach { pair ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    pair.forEach { cond ->
                        val selected = weatherSettings.dynamicWeatherEnabled && activeCondition == cond
                        Surface(
                            color = if (selected) TacticalCyan else Color(0x66121A17),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (selected) TacticalCyan else TacticalBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = weatherSettings.dynamicWeatherEnabled) {
                                    onSelectWeatherCondition(cond)
                                }
                                .testTag("${tagPrefix}_weather_${cond.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            ) {
                                Text(
                                    text = strings.translateWeatherCondition(cond),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        selected -> Color(0xFF0A1412)
                                        weatherSettings.dynamicWeatherEnabled -> TacticalTextPrimary
                                        else -> TacticalTextSecondary.copy(alpha = 0.55f)
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Weather Intensity Slider
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = p9.labelWeatherIntensity,
                style = MaterialTheme.typography.labelSmall,
                color = TacticalTextSecondary
            )
            Text(
                text = "${(weatherSettings.weatherIntensity * 100f).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = DesertGold
            )
        }
        Slider(
            value = weatherSettings.weatherIntensity.coerceIn(0.2f, 1.0f),
            enabled = weatherSettings.dynamicWeatherEnabled,
            onValueChange = onSetWeatherIntensity,
            valueRange = 0.2f..1.0f,
            colors = SliderDefaults.colors(
                thumbColor = TacticalCyan,
                activeTrackColor = TacticalCyan,
                inactiveTrackColor = TacticalBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${tagPrefix}_weather_intensity_slider")
        )
    }
}

/**
 * Phase 09 Commander Mode Live Overview Overlay.
 * Connected directly to live WorldTime, MorningFormation, DynamicWeather, Airfield,
 * Fleet/Tanks/TroopTransport, and Main Gate Traffic & Inspection systems.
 */
@Composable
fun CommanderOverviewPanel(
    uiState: BaseHudUiState,
    onTriggerFormation: () -> Unit,
    onInspectFormation: () -> Unit,
    onSetWeatherEnabled: (Boolean) -> Unit,
    onSetWeatherAuto: (Boolean) -> Unit,
    onSelectWeatherCondition: (WeatherCondition) -> Unit,
    onSetWeatherIntensity: (Float) -> Unit,
    onApproveGate: () -> Unit,
    onDenyGate: () -> Unit,
    onJumpToSector: (SectorZoneInfo) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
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
    val p9 = strings.p9
    val snap = uiState.snapshot
    val isArabic = strings.language == AppLanguage.ARABIC

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        p9.cmdTabOverview,
        p9.cmdTabFormation,
        p9.cmdTabWeather,
        p9.cmdTabAirfield,
        p9.cmdTabFleet,
        p9.cmdTabGate,
        u12.cmdTabHqOps
    )

    BackHandler(onBack = onClose)

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxSize()
                .background(Color(0x88080D0B))
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("commander_mode_panel")
        ) {
            Surface(
                color = TacticalSurfaceElevated.copy(alpha = 0.96f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, DesertGold.copy(alpha = 0.72f)),
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .fillMaxHeight(0.90f)
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                    // Header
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
                                imageVector = Icons.Filled.MilitaryTech,
                                contentDescription = null,
                                tint = DesertGold,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = p9.commanderTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = DesertGold
                                )
                                Text(
                                    text = "${p9.commanderSubtitle} · ${snap.worldClockFormatted} (${strings.translateWorldTimePeriod(snap.worldTimePeriod)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TacticalTextSecondary
                                )
                            }
                        }
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("commander_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = strings.cdClose,
                                tint = TacticalTextSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // 6 Compact Landscape Tabs (>= 48.dp touch height)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(tabs) { idx, label ->
                            val active = idx == selectedTab
                            Surface(
                                color = if (active) DesertGold else Color(0x66121A17),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (active) DesertGold else TacticalBorder),
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { selectedTab = idx }
                                    .testTag("cmd_tab_$idx")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (active) Color(0xFF121714) else TacticalTextPrimary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = TacticalBorder)
                    Spacer(modifier = Modifier.height(8.dp))

                    // Active Tab Body
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (selectedTab) {
                            0 -> CommanderOverviewTab(snap = snap)
                            1 -> CommanderFormationTab(
                                snap = snap,
                                isArabic = isArabic,
                                onTriggerFormation = onTriggerFormation,
                                onInspectFormation = onInspectFormation
                            )
                            2 -> LazyColumn(
                                contentPadding = PaddingValues(bottom = 8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                item {
                                    DynamicWeatherSettingsSection(
                                        weatherSettings = uiState.weatherSettings,
                                        activeCondition = snap.weatherCondition,
                                        tagPrefix = "cmd",
                                        onSetWeatherEnabled = onSetWeatherEnabled,
                                        onSetWeatherAuto = onSetWeatherAuto,
                                        onSelectWeatherCondition = onSelectWeatherCondition,
                                        onSetWeatherIntensity = onSetWeatherIntensity
                                    )
                                }
                            }
                            3 -> CommanderAirfieldTab(
                                snap = snap,
                                onJumpToAirfield = {
                                    BaseSectorsMetadata.SECTORS.firstOrNull { it.id == "airfield" }?.let(onJumpToSector)
                                }
                            )
                            4 -> CommanderFleetTab(snap = snap)
                            5 -> CommanderGateTab(
                                snap = snap,
                                isArabic = isArabic,
                                onApproveGate = onApproveGate,
                                onDenyGate = onDenyGate
                            )
                            else -> CommanderHqOpsTab(
                                snap = snap,
                                isArabic = isArabic,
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
        }
    }
}

@Composable
private fun CommanderOverviewTab(snap: SimulationSnapshot) {
    val strings = LocalAppStrings.current
    val p9 = strings.p9
    val tankCount = snap.fleetStatusSummary.count { it.isTracked }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                CmdMetricCard(
                    title = strings.labelTimeProgression,
                    value = "${snap.worldClockFormatted} · ${strings.translateWorldTimePeriod(snap.worldTimePeriod)}",
                    subtitle = p9.cycleInfoLabel,
                    accent = DesertGold,
                    modifier = Modifier.weight(1f)
                )
                CmdMetricCard(
                    title = p9.labelDynamicWeather,
                    value = if (snap.weatherEnabled) strings.translateWeatherCondition(snap.weatherCondition) else p9.weatherOffTag,
                    subtitle = "${(snap.weatherIntensity * 100f).roundToInt()}%",
                    accent = TacticalCyan,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                CmdMetricCard(
                    title = p9.cmdTabFormation,
                    value = strings.translateFormationPhase(snap.formationPhase),
                    subtitle = "${p9.formationPresentLabel}: ${snap.formationPresentCount} / ${snap.formationExpectedCount}",
                    accent = TacticalOlive,
                    modifier = Modifier.weight(1f)
                )
                CmdMetricCard(
                    title = p9.cmdTabAirfield,
                    value = strings.translateHeliPhase(snap.airfieldHeliPhase),
                    subtitle = "${p9.cmdFlightsCompletedLabel}: ${snap.airfieldFlightsCompleted}",
                    accent = TacticalCyan,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                CmdMetricCard(
                    title = p9.cmdTabFleet,
                    value = "${snap.drivableVehicleCount} (${tankCount} ${p9.cmdTankBadge})",
                    subtitle = "${p9.cmdTotalBoardedLabel}: ${snap.totalBoardedTroops}",
                    accent = DesertGold,
                    modifier = Modifier.weight(1f)
                )
                CmdMetricCard(
                    title = p9.cmdTabGate,
                    value = "${p9.gateIncomingQueueLabel}: ${snap.gateIncomingQueue} · ${p9.gateOutgoingQueueLabel}: ${snap.gateOutgoingQueue}",
                    subtitle = "${p9.gateApprovedTotalLabel}: ${snap.gateApprovedCount} · ${p9.gateDeniedTotalLabel}: ${snap.gateDeniedCount}",
                    accent = if (snap.pendingGateInspection != null) Color(0xFFFFB224) else TacticalOlive,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            val p10 = strings.p10
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                CmdMetricCard(
                    title = p10.cmdLogisticsTitle,
                    value = "${snap.logisticsTotalVehicles} · ${p10.cmdLogisticsDeliveriesLabel}: ${snap.logisticsDeliveriesCompleted}",
                    subtitle = "${p10.cmdLogisticsSupplyLabel}: ${snap.logisticsSupplyActive}  ·  ${p10.cmdLogisticsTroopLabel}: ${snap.logisticsTroopActive}  ·  ${p10.cmdLogisticsEquipLabel}: ${snap.logisticsEquipActive}",
                    accent = TacticalCyan,
                    modifier = Modifier.weight(1f)
                )
                CmdMetricCard(
                    title = p10.cmdNightSpotlightsTitle,
                    value = if (snap.nightSpotlightsActive) "${p10.cmdNightSpotlightsOn} (${snap.activeSpotlightCount})" else p10.cmdNightSpotlightsOff,
                    subtitle = "${strings.statPersonnel}: ${snap.activeNpcCount}",
                    accent = if (snap.nightSpotlightsActive) DesertGold else TacticalTextSecondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CommanderFormationTab(
    snap: SimulationSnapshot,
    isArabic: Boolean,
    onTriggerFormation: () -> Unit,
    onInspectFormation: () -> Unit
) {
    val strings = LocalAppStrings.current
    val p9 = strings.p9
    val isActive = snap.formationPhase != FormationPhase.INACTIVE
    val announcement = if (isArabic) snap.formationAnnouncementAr else snap.formationAnnouncementEn

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        Surface(
            color = Color(0x66121A17),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, if (isActive) DesertGold else TacticalBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Groups, contentDescription = null, tint = DesertGold, modifier = Modifier.size(18.dp))
                        Text(
                            text = p9.formationBannerTitle,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = DesertGold
                        )
                    }
                    if (snap.formationCommanderInspected) {
                        Text(
                            text = p9.formationInspectedTag,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = TacticalOlive
                        )
                    }
                }
                Text(
                    text = "${strings.translateFormationPhase(snap.formationPhase)}  •  ${p9.formationPresentLabel}: ${snap.formationPresentCount} / ${snap.formationExpectedCount}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = TacticalTextPrimary
                )
                if (announcement.isNotBlank()) {
                    Text(
                        text = announcement,
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalCyan
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                color = DesertGold,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onTriggerFormation)
                    .testTag("cmd_call_formation_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = p9.btnCallFormation,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF121714)
                    )
                }
            }
            Surface(
                color = if (isActive) TacticalOlive else Color(0x55121A17),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (isActive) TacticalOlive else TacticalBorder),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = isActive, onClick = onInspectFormation)
                    .testTag("cmd_inspect_formation_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = p9.btnInspectFormation,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isActive) Color(0xFF121714) else TacticalTextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun CommanderAirfieldTab(
    snap: SimulationSnapshot,
    onJumpToAirfield: () -> Unit
) {
    val strings = LocalAppStrings.current
    val p9 = strings.p9

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        Surface(
            color = Color(0x66121A17),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.AirplanemodeActive, contentDescription = null, tint = TacticalCyan, modifier = Modifier.size(20.dp))
                    Text(
                        text = p9.cmdAirfieldStatusHeader,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = TacticalCyan
                    )
                }
                Text(
                    text = "${p9.cmdHeliPhaseLabel}: ${strings.translateHeliPhase(snap.airfieldHeliPhase)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = TacticalTextPrimary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (snap.airfieldHeliAirborne) p9.cmdHeliAirborneYes else p9.cmdHeliAirborneNo,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (snap.airfieldHeliAirborne) DesertGold else TacticalOlive
                    )
                    Text(
                        text = "${p9.cmdFlightsCompletedLabel}: ${snap.airfieldFlightsCompleted}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalTextSecondary
                    )
                }
            }
        }

        Surface(
            color = TacticalCyan,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onJumpToAirfield)
                .testTag("cmd_jump_airfield_btn")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = p9.cmdJumpAirfieldBtn,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF0A1412)
                )
            }
        }
    }
}

@Composable
private fun CommanderFleetTab(snap: SimulationSnapshot) {
    val strings = LocalAppStrings.current
    val p9 = strings.p9

    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = p9.cmdFleetTanksHeader,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = DesertGold
            )
            Text(
                text = "${p9.cmdTotalBoardedLabel}: ${snap.totalBoardedTroops}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = TacticalCyan
            )
        }
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(bottom = 8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                val p10 = strings.p10
                Surface(
                    color = Color(0x7014201C),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = p10.cmdLogisticsTitle,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = TacticalCyan
                        )
                        Text(
                            text = "${p10.cmdLogisticsSupplyLabel}: ${snap.logisticsSupplyActive}  •  ${p10.cmdLogisticsTroopLabel}: ${snap.logisticsTroopActive}  •  ${p10.cmdLogisticsEquipLabel}: ${snap.logisticsEquipActive}  •  ${p10.cmdLogisticsDeliveriesLabel}: ${snap.logisticsDeliveriesCompleted}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalTextPrimary
                        )
                    }
                }
            }
            items(snap.fleetStatusSummary) { v ->
                Surface(
                    color = Color(0x66121A17),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (v.isOccupied) DesertGold else TacticalBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (v.isTracked) Icons.Filled.Security else Icons.Filled.DirectionsCar,
                                contentDescription = null,
                                tint = if (v.isTracked) DesertGold else TacticalCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "${v.shortCode} · ${strings.translateVehicleName(v.displayName)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TacticalTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (v.isTracked) {
                                        Text(
                                            text = p9.cmdTankBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = DesertGold
                                        )
                                    }
                                    if (v.passengerCapacity > 0) {
                                        Text(
                                            text = "${p9.cmdTransportBadge}: ${v.passengerCount}/${v.passengerCapacity}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = TacticalCyan
                                        )
                                    }
                                    Text(
                                        text = "${strings.dashFuel} ${v.fuelPercent}% · ${strings.dashCond} ${v.conditionPercent}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TacticalTextSecondary
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (v.isOccupied) "${v.speedKmh} ${strings.speedUnitKmh}" else strings.fleetStateParked,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (v.isOccupied) TacticalOlive else TacticalTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CommanderGateTab(
    snap: SimulationSnapshot,
    isArabic: Boolean,
    onApproveGate: () -> Unit,
    onDenyGate: () -> Unit
) {
    val strings = LocalAppStrings.current
    val p9 = strings.p9

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Live Queue & Totals Row
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                CmdSmallStat(p9.gateIncomingQueueLabel, "${snap.gateIncomingQueue}", DesertGold, Modifier.weight(1f))
                CmdSmallStat(p9.gateOutgoingQueueLabel, "${snap.gateOutgoingQueue}", TacticalCyan, Modifier.weight(1f))
                CmdSmallStat(p9.gateApprovedTotalLabel, "${snap.gateApprovedCount}", TacticalOlive, Modifier.weight(1f))
                CmdSmallStat(p9.gateDeniedTotalLabel, "${snap.gateDeniedCount}", TacticalAlert, Modifier.weight(1f))
                CmdSmallStat(p9.gateOutgoingTotalLabel, "${snap.gateOutgoingTotalCount}", TacticalTextPrimary, Modifier.weight(1f))
            }
        }

        // Pending Checkpoint Inspection Card with Live Approve / Deny Actions
        item {
            val pending = snap.pendingGateInspection
            if (pending != null) {
                GateInspectionActionCard(
                    record = pending,
                    isArabic = isArabic,
                    onApprove = onApproveGate,
                    onDeny = onDenyGate
                )
            } else {
                Surface(
                    color = Color(0x55121A17),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, TacticalBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = p9.gateNoPendingText,
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalTextSecondary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }

        // Recent Incoming & Outgoing Logs Side-by-Side
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                    Text(
                        text = p9.gateRecentIncomingHeader,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = DesertGold
                    )
                    snap.recentIncomingGateLogs.take(4).forEach { rec ->
                        GateLogRow(rec, isArabic)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                    Text(
                        text = p9.gateRecentOutgoingHeader,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = TacticalCyan
                    )
                    snap.recentOutgoingGateLogs.take(4).forEach { rec ->
                        GateLogRow(rec, isArabic)
                    }
                }
            }
        }
    }
}

@Composable
fun GateInspectionActionCard(
    record: GateInspectionRecord,
    isArabic: Boolean,
    onApprove: () -> Unit,
    onDeny: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val p9 = strings.p9
    val typeLabel = if (isArabic) record.vehicleType.displayAr else record.vehicleType.displayEn
    val manifestLine = if (record.passengerCount != null) {
        "${p9.gatePassengersLabel}: ${record.passengerCount}"
    } else {
        val cat = if (isArabic) record.supplyCategoryAr else record.supplyCategoryEn
        "${p9.gateCargoLabel}: ${cat ?: "-"} (${record.supplyQtyLabel ?: "-"})"
    }

    Surface(
        color = Color(0xDD141E1B),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.5.dp, Color(0xFFFFB224)),
        modifier = modifier.fillMaxWidth().testTag("gate_pending_inspection_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.LocalShipping, contentDescription = null, tint = Color(0xFFFFB224), modifier = Modifier.size(18.dp))
                Text(
                    text = "${p9.gateCheckpointTitle} · ${record.vehicleCode}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFFFB224)
                )
            }
            Text(
                text = "$typeLabel  •  $manifestLine",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = TacticalTextPrimary
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = TacticalOlive,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onApprove)
                        .testTag("gate_approve_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color(0xFF121714), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = p9.gateApproveBtn,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF121714)
                        )
                    }
                }
                Surface(
                    color = TacticalAlert,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDeny)
                        .testTag("gate_deny_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = p9.gateDenyBtn,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GateLogRow(rec: GateInspectionRecord, isArabic: Boolean) {
    val strings = LocalAppStrings.current
    val statusColor = when (rec.status) {
        InspectionStatus.APPROVED, InspectionStatus.CLEARING, InspectionStatus.EXITED -> TacticalOlive
        InspectionStatus.DENIED -> TacticalAlert
        else -> DesertGold
    }
    Surface(
        color = Color(0x55121A17),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, TacticalBorder.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${rec.vehicleCode} · ${if (isArabic) rec.vehicleType.displayAr else rec.vehicleType.displayEn}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TacticalTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = rec.clockLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = TacticalTextSecondary
                )
            }
            Text(
                text = strings.translateInspectionStatus(rec.status),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = statusColor
            )
        }
    }
}

@Composable
private fun CmdMetricCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0x66121A17),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(accent))
                Text(text = title, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary)
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = TacticalTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CmdSmallStat(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        color = Color(0x66121A17),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, TacticalBorder),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp)
        ) {
            Text(text = value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = color)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun CommanderHqOpsTab(
    snap: SimulationSnapshot,
    isArabic: Boolean,
    onStartCommandMeeting: (CommandMeetingTopic) -> Unit,
    onEndCommandMeeting: () -> Unit,
    onTriggerOfficialVisit: () -> Unit,
    onCompleteOfficialVisit: () -> Unit,
    onTriggerBreakdown: (BreakdownEventType) -> Unit,
    onDispatchRepair: (String) -> Unit,
    onSetMaintenanceAuto: (Boolean) -> Unit,
    onSetMaintenanceFreq: (MaintenanceEventFrequency) -> Unit
) {
    val strings = LocalAppStrings.current
    val u12 = remember(strings.language) { Update12Strings.forLanguage(strings.language) }
    val hq = snap.commandHqStatus
    val maint = snap.maintenanceStatus
    val meetingActive = hq != null && hq.meetingState != com.example.world.CommandMeetingState.IDLE
    val visitActive = hq?.activeVisitor != null
    val outageActive = maint != null && maint.gridStatus != com.example.world.ElectricalGridStatus.NORMAL

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 10.dp),
        modifier = Modifier.fillMaxSize().testTag("cmd_hq_ops_tab")
    ) {
        // 1. Daily Soldier Life & 5 Midday Training Groups
        item {
            Surface(
                color = Color(0x66121A17),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, TacticalOlive.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(10.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(u12.dailyLifeTitle, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = TacticalOlive)
                        Text(u12.translateDailyPhase(snap.dailyRoutinePhase), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = DesertGold)
                    }
                    if (snap.trainingGroupStatuses.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                            snap.trainingGroupStatuses.forEach { grp ->
                                CmdSmallStat(
                                    label = u12.translateTrainingGroup(grp.group),
                                    value = "${grp.activeCount}",
                                    color = TacticalCyan,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Command HQ Meeting & Official Visitors
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                // HQ Meeting Card
                Surface(
                    color = Color(0x66121A17),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (meetingActive) DesertGold else TacticalBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(10.dp)) {
                        Text(u12.hqMeetingTitle, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = DesertGold)
                        val report = if (isArabic) hq?.currentReportAr.orEmpty() else hq?.currentReportEn.orEmpty()
                        Text(
                            text = if (meetingActive) "${u12.hqSeatedCount}: ${hq?.seatedLeaderCount ?: 0} · $report" else u12.hqMeetingIdle,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (meetingActive) TacticalCyan else TacticalTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                color = DesertGold,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (meetingActive) onEndCommandMeeting()
                                        else onStartCommandMeeting(CommandMeetingTopic.DAILY_BRIEFING)
                                    }
                                    .testTag("cmd_hq_meeting_toggle_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                    Text(
                                        text = if (meetingActive) u12.hqEndMeeting else u12.hqStartMeeting,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF101612),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Official Visitors & Photographers Card
                Surface(
                    color = Color(0x66121A17),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (visitActive) TacticalCyan else TacticalBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(10.dp)) {
                        Text(u12.hqVisitorTitle, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = TacticalCyan)
                        val visitor = hq?.activeVisitor
                        val vName = if (isArabic) visitor?.nameAr.orEmpty() else visitor?.nameEn.orEmpty()
                        Text(
                            text = if (visitActive) "$vName · ${u12.hqPhotographersActive}: ${hq?.activePhotographersCount ?: 0}" else "${u12.hqVisitorIdle} (${u12.hqVisitsCompleted}: ${hq?.visitorHistory?.size ?: 0})",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (visitActive) DesertGold else TacticalTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            color = if (visitActive) TacticalAlert else TacticalCyan,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    if (visitActive) onCompleteOfficialVisit()
                                    else onTriggerOfficialVisit()
                                }
                                .testTag("cmd_hq_visit_toggle_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                Text(
                                    text = if (visitActive) u12.hqCompleteVisit else u12.hqTriggerVisit,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (visitActive) Color.White else Color(0xFF0A1412),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Electrical Grid & Dynamic Maintenance
        item {
            Surface(
                color = Color(0x66121A17),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (outageActive) Color(0xFFFFB224) else TacticalBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(10.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Text(u12.maintTitle, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = if (outageActive) Color(0xFFFFB224) else DesertGold)
                            Text(
                                text = if (outageActive) "${u12.maintGridOutage} · ${u12.maintBackupGenActive}" else "${u12.maintGridOnline} · ${u12.maintRepairedCount}: ${maint?.repairHistory?.size ?: 0}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (outageActive) Color(0xFFFFB224) else TacticalOlive
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(u12.maintAutoEvents, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary)
                            Switch(
                                checked = maint?.autoEventsEnabled ?: true,
                                onCheckedChange = onSetMaintenanceAuto,
                                colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF101612), checkedTrackColor = DesertGold),
                                modifier = Modifier.testTag("cmd_maint_auto_switch")
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        MaintenanceEventFrequency.entries.forEach { freq ->
                            val sel = (maint?.eventFrequency ?: MaintenanceEventFrequency.NORMAL) == freq
                            Surface(
                                color = if (sel) DesertGold else TacticalSurface,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (sel) DesertGold else TacticalBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSetMaintenanceFreq(freq) }
                                    .testTag("cmd_maint_freq_${freq.name.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(u12.translateMaintFreq(freq), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = if (sel) Color(0xFF101612) else TacticalTextPrimary)
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            color = Color(0xFFFFB224).copy(alpha = 0.22f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFFFFB224)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onTriggerBreakdown(BreakdownEventType.POWER_OUTAGE) }
                                .testTag("cmd_trigger_outage_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(u12.maintTriggerOutage, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = Color(0xFFFFD070))
                            }
                        }
                        Surface(
                            color = TacticalSurfaceElevated,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onTriggerBreakdown(BreakdownEventType.EQUIPMENT_MALFUNCTION) }
                                .testTag("cmd_trigger_fault_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(u12.maintTriggerBreakdown, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = TacticalCyan)
                            }
                        }
                    }

                    val activeEvents = maint?.activeEvents.orEmpty()
                    if (activeEvents.isEmpty()) {
                        Text(u12.maintNoActiveIssues, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary)
                    } else {
                        activeEvents.forEach { ev ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${u12.translateBreakdown(ev.type)} · ${(ev.progress * 100f).roundToInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TacticalTextPrimary
                                    )
                                }
                                Surface(
                                    color = TacticalOlive,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onDispatchRepair(ev.id) }
                                        .testTag("cmd_dispatch_repair_${ev.id}")
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                        Text(u12.maintDispatchRepair, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = Color(0xFF101612))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
