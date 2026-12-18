package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Schedule
import com.example.engine.AdvancedGraphicsSettings
import com.example.engine.EffectsQualitySetting
import com.example.engine.GraphicsQuality
import com.example.engine.HudButtonAction
import com.example.engine.HudButtonConfig
import com.example.engine.HudControlOffset
import com.example.engine.HudCustomLayout
import com.example.engine.IntroPlayMode
import com.example.engine.ShadowQualitySetting
import com.example.engine.TextureQualitySetting
import com.example.engine.TimeOfDay
import com.example.engine.ViewDistanceSetting
import com.example.engine.WeatherCondition
import com.example.ui.theme.DesertGold
import com.example.ui.theme.TacticalAlert
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalOlive
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalSurfaceElevated
import com.example.ui.theme.TacticalTextPrimary
import com.example.ui.theme.TacticalTextSecondary
import kotlin.math.roundToInt

/**
 * Update 11 Part 2: Redesigned Modern Military Command 3-Tab Settings Modal (Landscape-only).
 * - Tab A: GRAPHICS (30/45/60/90/120 FPS, resolution scale, dynamic res, shadows, view distance, effects, auto-recommend)
 * - Tab B: TIME & WEATHER (independent 24h world time + independent dynamic weather controls)
 * - Tab C: CONTROLS & HUD (language EN/AR, audio mute, intro toggle, sensitivity, button size, opacity, live HUD editor)
 */
@Composable
fun RedesignedSettingsModal(
    uiState: BaseHudUiState,
    onSelectQuality: (GraphicsQuality) -> Unit,
    onUpdateAdvancedGraphics: (AdvancedGraphicsSettings) -> Unit,
    onApplyRecommendedGraphics: () -> Unit,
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
    onToggleAudioMute: () -> Unit,
    onSetIntroEnabled: (Boolean) -> Unit,
    onUpdateHudLayout: (HudCustomLayout) -> Unit,
    onResetHudLayout: () -> Unit,
    onOpenHudCustomizer: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    initialTab: Int = 0,
    onSetRainIntensity: (Float) -> Unit = {},
    onSetWindIntensity: (Float) -> Unit = {},
    onResetWeather: () -> Unit = {},
    onSetIntroPlayMode: (IntroPlayMode) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val u12 = remember(strings.language) { Update12Strings.forLanguage(strings.language) }
    BackHandler(onBack = onClose)

    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0x99060A08))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = TacticalSurfaceElevated.copy(alpha = 0.97f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, DesertGold.copy(alpha = 0.85f)),
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .fillMaxHeight(0.94f)
                    .testTag("redesigned_settings_modal")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                ) {
                    // Header + 4 Dedicated Pause-Linked Command Tabs (Graphics, Weather, Time, Controls & HUD)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Tune, contentDescription = null, tint = DesertGold, modifier = Modifier.size(20.dp))
                            Text(
                                text = strings.panelSettingsTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = DesertGold,
                                maxLines = 1
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SettingsTabButton(
                                label = u12.tabGraphics,
                                icon = Icons.Filled.Tune,
                                selected = activeTab == 0,
                                testTag = "settings_tab_graphics",
                                onClick = { activeTab = 0 }
                            )
                            SettingsTabButton(
                                label = u12.tabWeather,
                                icon = Icons.Filled.Cloud,
                                selected = activeTab == 1,
                                testTag = "settings_tab_weather",
                                onClick = { activeTab = 1 }
                            )
                            SettingsTabButton(
                                label = u12.tabTime,
                                icon = Icons.Filled.Schedule,
                                selected = activeTab == 2,
                                testTag = "settings_tab_time",
                                onClick = { activeTab = 2 }
                            )
                            SettingsTabButton(
                                label = u12.tabControlsHud,
                                icon = Icons.Filled.Gamepad,
                                selected = activeTab == 3,
                                testTag = "settings_tab_controls_hud",
                                onClick = { activeTab = 3 }
                            )
                            IconButton(
                                onClick = onClose,
                                modifier = Modifier.testTag("close_redesigned_settings_btn")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = strings.cdClose, tint = TacticalTextPrimary)
                            }
                        }
                    }

                    HorizontalDivider(color = TacticalBorder)

                    // Tab Body
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        when (activeTab) {
                            0 -> GraphicsSettingsTab(
                                uiState = uiState,
                                onSelectQuality = onSelectQuality,
                                onUpdateAdvancedGraphics = onUpdateAdvancedGraphics,
                                onApplyRecommendedGraphics = onApplyRecommendedGraphics
                            )
                            1 -> WeatherSettingsTab(
                                uiState = uiState,
                                onSetWeatherEnabled = onSetWeatherEnabled,
                                onSetWeatherAuto = onSetWeatherAuto,
                                onSelectWeatherCondition = onSelectWeatherCondition,
                                onSetWeatherIntensity = onSetWeatherIntensity,
                                onSetRainIntensity = onSetRainIntensity,
                                onSetWindIntensity = onSetWindIntensity,
                                onResetWeather = onResetWeather
                            )
                            2 -> TimeSettingsTab(
                                uiState = uiState,
                                onSelectTimeOfDay = onSelectTimeOfDay,
                                onSetAutoTimeProgression = onSetAutoTimeProgression,
                                onToggleTimePaused = onToggleTimePaused,
                                onSetManualTimeHours = onSetManualTimeHours,
                                onResetWorldTime = onResetWorldTime
                            )
                            else -> ControlsAndHudSettingsTab(
                                uiState = uiState,
                                onSelectLanguage = onSelectLanguage,
                                onToggleAudioMute = onToggleAudioMute,
                                onSetIntroEnabled = onSetIntroEnabled,
                                onSetIntroPlayMode = onSetIntroPlayMode,
                                onUpdateHudLayout = onUpdateHudLayout,
                                onResetHudLayout = onResetHudLayout,
                                onOpenHudCustomizer = onOpenHudCustomizer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) DesertGold else TacticalSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (selected) DesertGold else TacticalBorder),
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color(0xFF101612) else TacticalCyan,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (selected) Color(0xFF101612) else TacticalTextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun GraphicsSettingsTab(
    uiState: BaseHudUiState,
    onSelectQuality: (GraphicsQuality) -> Unit,
    onUpdateAdvancedGraphics: (AdvancedGraphicsSettings) -> Unit,
    onApplyRecommendedGraphics: () -> Unit
) {
    val strings = LocalAppStrings.current
    val gfx = uiState.advancedGraphics
    val maxHz = uiState.maxDisplayRefreshHz.roundToInt()

    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        // Left Column: FPS + Presets + Resolution
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            // Quick Quality Presets + Auto-Recommend
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.labelQualityPreset,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = DesertGold
                )
                Surface(
                    color = TacticalCyan.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onApplyRecommendedGraphics)
                        .testTag("btn_auto_recommend_graphics")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 10.dp)
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = TacticalCyan, modifier = Modifier.size(15.dp))
                        Text(
                            text = strings.u11.btnAutoRecommendGraphics,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = TacticalCyan
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                GraphicsQuality.entries.forEach { q ->
                    val sel = uiState.graphicsQuality == q
                    SettingsChipOption(
                        label = strings.translateQuality(q),
                        selected = sel,
                        testTag = "settings_quality_${q.name.lowercase()}",
                        onClick = { onSelectQuality(q) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Target FPS Selector (30 / 45 / 60 / 90 / 120 — honest hardware refresh rate cap)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.u11.labelTargetFps,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = DesertGold
                )
                Text(
                    text = "${strings.u11.displayMaxHzFmt}: ${maxHz} Hz",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = TacticalCyan
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                AdvancedGraphicsSettings.SUPPORTED_FPS_OPTIONS.forEach { fpsOpt ->
                    val supported = fpsOpt <= maxHz + 2
                    val sel = gfx.targetFps == fpsOpt
                    SettingsChipOption(
                        label = "$fpsOpt",
                        selected = sel,
                        enabled = supported,
                        testTag = "settings_fps_$fpsOpt",
                        onClick = { onUpdateAdvancedGraphics(gfx.copy(targetFps = fpsOpt)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Resolution Scale + Dynamic Resolution Toggle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.u11.labelResolutionScale,
                    style = MaterialTheme.typography.labelMedium,
                    color = TacticalTextPrimary
                )
                Text(
                    text = "${(gfx.resolutionScale * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = DesertGold
                )
            }
            Slider(
                value = gfx.resolutionScale,
                onValueChange = { onUpdateAdvancedGraphics(gfx.copy(resolutionScale = it)) },
                valueRange = 0.65f..1.0f,
                colors = SliderDefaults.colors(thumbColor = DesertGold, activeTrackColor = DesertGold),
                modifier = Modifier.testTag("settings_res_scale_slider")
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.u11.labelDynamicResolution,
                    style = MaterialTheme.typography.labelMedium,
                    color = TacticalTextPrimary
                )
                Switch(
                    checked = gfx.dynamicResolution,
                    onCheckedChange = { onUpdateAdvancedGraphics(gfx.copy(dynamicResolution = it)) },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF0E1410), checkedTrackColor = DesertGold),
                    modifier = Modifier.testTag("settings_dynamic_res_switch")
                )
            }

            // Update 12: Performance Mode Toggle
            val u12 = remember(strings.language) { Update12Strings.forLanguage(strings.language) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = u12.labelPerformanceMode,
                    style = MaterialTheme.typography.labelMedium,
                    color = TacticalTextPrimary
                )
                Switch(
                    checked = gfx.performanceMode,
                    onCheckedChange = { perf ->
                        val updated = if (perf) {
                            gfx.copy(
                                performanceMode = true,
                                shadowQuality = ShadowQualitySetting.LOW,
                                effectsQuality = EffectsQualitySetting.LOW,
                                resolutionScale = gfx.resolutionScale.coerceAtMost(0.82f)
                            )
                        } else {
                            gfx.copy(performanceMode = false)
                        }
                        onUpdateAdvancedGraphics(updated)
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF0E1410), checkedTrackColor = TacticalCyan),
                    modifier = Modifier.testTag("settings_performance_mode_switch")
                )
            }
        }

        // Right Column: Shadows, View Distance, Effects & Live Telemetry
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = strings.u11.labelShadowQuality,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = DesertGold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                val labels = mapOf(
                    ShadowQualitySetting.OFF to strings.u11.optOff,
                    ShadowQualitySetting.LOW to strings.u11.optLow,
                    ShadowQualitySetting.MEDIUM to strings.u11.optMedium,
                    ShadowQualitySetting.HIGH to strings.u11.optHigh
                )
                ShadowQualitySetting.entries.forEach { s ->
                    SettingsChipOption(
                        label = labels[s] ?: s.name,
                        selected = gfx.shadowQuality == s,
                        testTag = "settings_shadow_${s.name.lowercase()}",
                        onClick = { onUpdateAdvancedGraphics(gfx.copy(shadowQuality = s)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Text(
                text = strings.u11.labelViewDistance,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = DesertGold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                val labels = mapOf(
                    ViewDistanceSetting.NEAR to strings.u11.optNear,
                    ViewDistanceSetting.MEDIUM to strings.u11.optMedium,
                    ViewDistanceSetting.FAR to strings.u11.optFar,
                    ViewDistanceSetting.ULTRA to strings.u11.optUltra
                )
                ViewDistanceSetting.entries.forEach { vd ->
                    SettingsChipOption(
                        label = labels[vd] ?: vd.name,
                        selected = gfx.viewDistance == vd,
                        testTag = "settings_viewdist_${vd.name.lowercase()}",
                        onClick = { onUpdateAdvancedGraphics(gfx.copy(viewDistance = vd)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Text(
                text = strings.u11.labelEffectsQuality,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = DesertGold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                val labels = mapOf(
                    EffectsQualitySetting.LOW to strings.u11.optLow,
                    EffectsQualitySetting.MEDIUM to strings.u11.optMedium,
                    EffectsQualitySetting.HIGH to strings.u11.optHigh
                )
                EffectsQualitySetting.entries.forEach { fx ->
                    SettingsChipOption(
                        label = labels[fx] ?: fx.name,
                        selected = gfx.effectsQuality == fx,
                        testTag = "settings_effects_${fx.name.lowercase()}",
                        onClick = { onUpdateAdvancedGraphics(gfx.copy(effectsQuality = fx)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Update 12: Texture Quality
            val u12Right = remember(strings.language) { Update12Strings.forLanguage(strings.language) }
            Text(
                text = u12Right.labelTextureQuality,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = DesertGold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                val texLabels = mapOf(
                    TextureQualitySetting.LOW to strings.u11.optLow,
                    TextureQualitySetting.MEDIUM to strings.u11.optMedium,
                    TextureQualitySetting.HIGH to strings.u11.optHigh
                )
                TextureQualitySetting.entries.forEach { tq ->
                    SettingsChipOption(
                        label = texLabels[tq] ?: tq.name,
                        selected = gfx.textureQuality == tq,
                        testTag = "settings_texture_${tq.name.lowercase()}",
                        onClick = { onUpdateAdvancedGraphics(gfx.copy(textureQuality = tq)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Live Render Telemetry Card
            Surface(
                color = TacticalSurface.copy(alpha = 0.85f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, TacticalBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    TelemetryMiniStat(strings.statFps, "${uiState.snapshot.fps} / ${gfx.targetFps}")
                    TelemetryMiniStat(strings.statDrawCalls, "${uiState.snapshot.drawCalls}")
                    TelemetryMiniStat(strings.statTriangles, "${uiState.snapshot.visibleTriangles}")
                    TelemetryMiniStat(strings.statPersonnel, "${uiState.snapshot.activeNpcCount}")
                }
            }
        }
    }
}

@Composable
private fun WeatherSettingsTab(
    uiState: BaseHudUiState,
    onSetWeatherEnabled: (Boolean) -> Unit,
    onSetWeatherAuto: (Boolean) -> Unit,
    onSelectWeatherCondition: (WeatherCondition) -> Unit,
    onSetWeatherIntensity: (Float) -> Unit,
    onSetRainIntensity: (Float) -> Unit,
    onSetWindIntensity: (Float) -> Unit,
    onResetWeather: () -> Unit
) {
    val strings = LocalAppStrings.current
    val u12 = remember(strings.language) { Update12Strings.forLanguage(strings.language) }
    val weather = uiState.weatherSettings
    val snap = uiState.snapshot

    Row(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        // Left Column: Dynamic Weather toggles + Manual Condition Picker
        Surface(
            color = TacticalSurface.copy(alpha = 0.72f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, TacticalBorder),
            modifier = Modifier.weight(1f)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.p9.labelDynamicWeather,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = TacticalCyan
                    )
                    Surface(
                        color = TacticalSurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onResetWeather)
                            .testTag("settings_weather_reset_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Icon(Icons.Filled.RestartAlt, contentDescription = null, tint = TacticalCyan, modifier = Modifier.size(16.dp))
                            Text(u12.btnResetWeather, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = TacticalCyan)
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(strings.p9.labelWeatherEnabled, style = MaterialTheme.typography.labelMedium, color = TacticalTextPrimary)
                    Switch(
                        checked = weather.dynamicWeatherEnabled,
                        onCheckedChange = onSetWeatherEnabled,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF0E1410), checkedTrackColor = TacticalCyan),
                        modifier = Modifier.testTag("settings_weather_enabled_switch")
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(strings.p9.labelAutoWeather, style = MaterialTheme.typography.labelMedium, color = TacticalTextPrimary)
                    Switch(
                        checked = weather.autoWeatherChanges,
                        onCheckedChange = onSetWeatherAuto,
                        enabled = weather.dynamicWeatherEnabled,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF0E1410), checkedTrackColor = TacticalCyan),
                        modifier = Modifier.testTag("settings_weather_auto_switch")
                    )
                }

                // Weather Condition Selection
                val conditions = WeatherCondition.entries
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    conditions.chunked(3).forEach { rowConds ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            rowConds.forEach { cond ->
                                SettingsChipOption(
                                    label = strings.translateWeatherCondition(cond),
                                    selected = weather.selectedCondition == cond && weather.dynamicWeatherEnabled,
                                    enabled = weather.dynamicWeatherEnabled,
                                    testTag = "settings_weather_${cond.name.lowercase()}",
                                    onClick = { onSelectWeatherCondition(cond) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Right Column: Physical Weather Intensity Sliders (Overall, Rain, Wind) & Wetness Telemetry
        Surface(
            color = TacticalSurface.copy(alpha = 0.72f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, TacticalBorder),
            modifier = Modifier.weight(1f)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                LabeledSliderRow(
                    label = strings.p9.labelWeatherIntensity,
                    valueText = "${(weather.weatherIntensity * 100f).roundToInt()}%",
                    value = weather.weatherIntensity,
                    range = 0.1f..1.0f,
                    testTag = "settings_weather_intensity_slider",
                    onValueChange = { if (weather.dynamicWeatherEnabled) onSetWeatherIntensity(it) }
                )
                LabeledSliderRow(
                    label = u12.labelRainIntensity,
                    valueText = "${(weather.rainIntensityScale * 100f).roundToInt()}%",
                    value = weather.rainIntensityScale,
                    range = 0.0f..1.5f,
                    testTag = "settings_rain_intensity_slider",
                    onValueChange = { if (weather.dynamicWeatherEnabled) onSetRainIntensity(it) }
                )
                LabeledSliderRow(
                    label = u12.labelWindIntensity,
                    valueText = "${(weather.windIntensityScale * 100f).roundToInt()}%",
                    value = weather.windIntensityScale,
                    range = 0.0f..1.5f,
                    testTag = "settings_wind_intensity_slider",
                    onValueChange = { if (weather.dynamicWeatherEnabled) onSetWindIntensity(it) }
                )

                Surface(
                    color = TacticalSurfaceElevated.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, TacticalBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        TelemetryMiniStat(u12.tabWeather, strings.translateWeatherCondition(snap.weatherCondition))
                        TelemetryMiniStat(u12.labelRainIntensity, "${(snap.rainIntensityScale * 100f).roundToInt()}%")
                        TelemetryMiniStat(u12.labelWindIntensity, "${(snap.windIntensityScale * 100f).roundToInt()}%")
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeSettingsTab(
    uiState: BaseHudUiState,
    onSelectTimeOfDay: (TimeOfDay) -> Unit,
    onSetAutoTimeProgression: (Boolean) -> Unit,
    onToggleTimePaused: () -> Unit,
    onSetManualTimeHours: (Float) -> Unit,
    onResetWorldTime: () -> Unit
) {
    val strings = LocalAppStrings.current
    val snap = uiState.snapshot

    Surface(
        color = TacticalSurface.copy(alpha = 0.72f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, TacticalBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(
                        text = strings.labelTimeProgression,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = DesertGold
                    )
                    Text(
                        text = "${snap.worldClockFormatted} · ${strings.translateWorldTimePeriod(snap.worldTimePeriod)} · ${strings.p9.cycleInfoLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalCyan
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = if (uiState.isTimePaused) DesertGold else TacticalSurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, DesertGold.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onToggleTimePaused)
                            .testTag("settings_time_pause_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Icon(
                                imageVector = if (uiState.isTimePaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                contentDescription = null,
                                tint = if (uiState.isTimePaused) Color(0xFF101612) else DesertGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (uiState.isTimePaused) strings.btnResumeTime else strings.btnPauseTime,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (uiState.isTimePaused) Color(0xFF101612) else TacticalTextPrimary
                            )
                        }
                    }
                    Surface(
                        color = TacticalSurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onResetWorldTime)
                            .testTag("settings_time_reset_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Icon(Icons.Filled.RestartAlt, contentDescription = strings.p9.btnResetTime, tint = TacticalCyan, modifier = Modifier.size(16.dp))
                            Text(strings.p9.btnResetTime, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = TacticalCyan)
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(strings.labelAutoProgression, style = MaterialTheme.typography.labelMedium, color = TacticalTextPrimary)
                Switch(
                    checked = uiState.autoTimeProgression,
                    onCheckedChange = onSetAutoTimeProgression,
                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF0E1410), checkedTrackColor = DesertGold),
                    modifier = Modifier.testTag("settings_auto_time_switch")
                )
            }

            Text(strings.labelManualTime, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary)
            Slider(
                value = snap.worldTimeHours.coerceIn(0f, 23.95f),
                onValueChange = onSetManualTimeHours,
                valueRange = 0f..23.95f,
                colors = SliderDefaults.colors(thumbColor = DesertGold, activeTrackColor = DesertGold),
                modifier = Modifier.testTag("settings_manual_time_slider")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                TimeOfDay.entries.forEach { tod ->
                    SettingsChipOption(
                        label = strings.translateTimeOfDay(tod),
                        selected = uiState.timeOfDay == tod,
                        testTag = "settings_tod_${tod.name.lowercase()}",
                        onClick = { onSelectTimeOfDay(tod) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ControlsAndHudSettingsTab(
    uiState: BaseHudUiState,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleAudioMute: () -> Unit,
    onSetIntroEnabled: (Boolean) -> Unit,
    onSetIntroPlayMode: (IntroPlayMode) -> Unit,
    onUpdateHudLayout: (HudCustomLayout) -> Unit,
    onResetHudLayout: () -> Unit,
    onOpenHudCustomizer: () -> Unit
) {
    val strings = LocalAppStrings.current
    val u12 = remember(strings.language) { Update12Strings.forLanguage(strings.language) }
    val isAr = strings.language == AppLanguage.ARABIC
    val layout = uiState.hudLayout

    Row(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        // Left Column: Language, Audio & Startup Intro
        Surface(
            color = TacticalSurface.copy(alpha = 0.72f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, TacticalBorder),
            modifier = Modifier.weight(1f)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Language, contentDescription = null, tint = DesertGold, modifier = Modifier.size(18.dp))
                    Text(strings.labelLanguage, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = DesertGold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AppLanguage.entries.forEach { lang ->
                        SettingsChipOption(
                            label = lang.nativeLabel,
                            selected = uiState.language == lang,
                            testTag = "settings_lang_${lang.code}",
                            onClick = { onSelectLanguage(lang) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                HorizontalDivider(color = TacticalBorder)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = if (uiState.isAudioMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            tint = if (uiState.isAudioMuted) TacticalTextSecondary else DesertGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(strings.menu.settingsAudioLabel, style = MaterialTheme.typography.labelMedium, color = TacticalTextPrimary)
                    }
                    Switch(
                        checked = !uiState.isAudioMuted,
                        onCheckedChange = { onToggleAudioMute() },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF0E1410), checkedTrackColor = DesertGold),
                        modifier = Modifier.testTag("settings_audio_switch")
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(u12.labelIntroPlayMode, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = DesertGold)
                        Text(strings.p10.settingIntroSubtitle, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Switch(
                        checked = uiState.introCinematicEnabled,
                        onCheckedChange = onSetIntroEnabled,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF0E1410), checkedTrackColor = DesertGold),
                        modifier = Modifier.testTag("settings_intro_switch")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    IntroPlayMode.entries.forEach { mode ->
                        SettingsChipOption(
                            label = if (isAr) mode.labelAr else mode.labelEn,
                            selected = uiState.introPlayMode == mode,
                            testTag = "settings_intro_mode_${mode.name.lowercase()}",
                            onClick = { onSetIntroPlayMode(mode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Right Column: Camera Sensitivity, HUD Scale/Opacity & Live HUD Layout Editor
        Surface(
            color = TacticalSurface.copy(alpha = 0.72f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, TacticalBorder),
            modifier = Modifier.weight(1f)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                LabeledSliderRow(
                    label = strings.u11.labelCameraSensitivity,
                    valueText = "${(layout.cameraSensitivity * 100f).roundToInt()}%",
                    value = layout.cameraSensitivity,
                    range = 0.50f..2.0f,
                    testTag = "settings_cam_sens_slider",
                    onValueChange = { onUpdateHudLayout(layout.copy(cameraSensitivity = it)) }
                )
                LabeledSliderRow(
                    label = strings.u11.labelButtonSize,
                    valueText = "${(layout.buttonScale * 100f).roundToInt()}%",
                    value = layout.buttonScale,
                    range = 0.82f..1.28f,
                    testTag = "settings_hud_scale_slider",
                    onValueChange = { onUpdateHudLayout(layout.copy(buttonScale = it, joystickScale = it)) }
                )
                LabeledSliderRow(
                    label = strings.u11.labelHudOpacity,
                    valueText = "${(layout.buttonAlpha * 100f).roundToInt()}%",
                    value = layout.buttonAlpha,
                    range = 0.45f..1.0f,
                    testTag = "settings_hud_alpha_slider",
                    onValueChange = { onUpdateHudLayout(layout.copy(buttonAlpha = it)) }
                )
                LabeledSliderRow(
                    label = u12.labelButtonSpacing,
                    valueText = "${layout.buttonSpacingDp.roundToInt()} dp",
                    value = layout.buttonSpacingDp,
                    range = 4f..18f,
                    testTag = "settings_hud_spacing_slider",
                    onValueChange = { onUpdateHudLayout(layout.copy(buttonSpacingDp = it)) }
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        color = DesertGold,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenHudCustomizer)
                            .testTag("btn_open_hud_customizer")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Filled.DashboardCustomize, contentDescription = null, tint = Color(0xFF101612), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.u11.btnCustomizeHud,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF101612),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        color = TacticalSurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onResetHudLayout)
                            .testTag("btn_reset_hud_defaults")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Filled.RestartAlt, contentDescription = null, tint = TacticalCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = strings.u11.btnRestoreDefaultHud,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = TacticalCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Update 13 Part 3: Full Per-Button Interactive Landscape HUD Customization Editor.
 * - Tap any gameplay button (Joystick, Jump, Crouch, Sit, Sprint, Interact, Salute, Weapon, Fire, Aim,
 *   Reload, Camera, Summon, Settings, Minimap) to select it.
 * - Drag freely anywhere inside safe screen bounds (strictly clamped so no button can leave the viewport).
 * - Adjust individual Size (-/+ and slider, synced 1-to-1 with interactive touch hitbox >= 48.dp) and Transparency.
 * - Restore Selected button, Reset All to defaults, Save Layout (persisted across restarts), or Cancel (discard draft).
 * - Optional Safe Button Duplicator strip (excludes Movement Joystick).
 * - Blocks all underlying gameplay touch inputs while open.
 */
@Composable
fun HudLayoutCustomizerOverlay(
    initialLayout: HudCustomLayout,
    onSaveLayout: (HudCustomLayout) -> Unit,
    onResetDefaults: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val u12 = remember(strings.language) { Update12Strings.forLanguage(strings.language) }
    val isAr = strings.language == AppLanguage.ARABIC
    val density = LocalDensity.current
    BackHandler(onBack = onClose)

    var draft by remember(initialLayout) { mutableStateOf(initialLayout.clamped()) }
    var selectedAction by remember { mutableStateOf<HudButtonAction?>(HudButtonAction.JUMP) }
    var selectedDupId by remember { mutableStateOf<String?>(null) }
    var showDuplicatorStrip by remember { mutableStateOf(false) }
    val selectedDup = draft.duplicateButtons.firstOrNull { it.id == selectedDupId }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0x88050A08))
                .testTag("hud_layout_customizer_overlay")
        ) {
            val containerWpx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
            val containerHpx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }

            // Background touch blocker: prevents any tap/drag from leaking to gameplay camera or controls
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures {
                            selectedAction = null
                            selectedDupId = null
                        }
                    }
            )

            // All Editable Primary Gameplay Controls positioned on the live landscape canvas
            HudButtonConfig.EDITABLE_ACTIONS.forEach { action ->
                val cfg = draft.configFor(action)
                val isSelected = selectedDupId == null && selectedAction == action
                val isCircle = action == HudButtonAction.JOYSTICK ||
                    action == HudButtonAction.JUMP ||
                    action == HudButtonAction.CROUCH ||
                    action == HudButtonAction.SIT ||
                    action == HudButtonAction.SPRINT ||
                    action == HudButtonAction.SALUTE ||
                    action == HudButtonAction.WEAPON ||
                    action == HudButtonAction.FIRE ||
                    action == HudButtonAction.AIM ||
                    action == HudButtonAction.RELOAD

                val baseSizeDp = when (action) {
                    HudButtonAction.JOYSTICK -> 96f
                    HudButtonAction.MINIMAP -> 88f
                    HudButtonAction.INTERACT -> 62f
                    HudButtonAction.SUMMON, HudButtonAction.CAMERA, HudButtonAction.SETTINGS -> 54f
                    else -> 52f
                }
                val boxSizeDp = cfg.effectiveHitboxDp(baseSizeDp).dp
                val boxWidthDp = when (action) {
                    HudButtonAction.INTERACT -> (112f * cfg.scale).coerceAtLeast(84f).dp
                    HudButtonAction.SUMMON, HudButtonAction.CAMERA, HudButtonAction.SETTINGS -> (88f * cfg.scale).coerceAtLeast(64f).dp
                    else -> boxSizeDp
                }
                val halfWpx = with(density) { (boxWidthDp * 0.5f).toPx() }
                val halfHpx = with(density) { (boxSizeDp * 0.5f).toPx() }
                val posX = (cfg.xFrac * containerWpx - halfWpx).roundToInt()
                val posY = (cfg.yFrac * containerHpx - halfHpx).roundToInt()

                val accent = when {
                    isSelected -> DesertGold
                    action == HudButtonAction.JOYSTICK -> DesertGold
                    action == HudButtonAction.MINIMAP -> TacticalCyan
                    action == HudButtonAction.FIRE -> Color(0xFFFF7A59)
                    action == HudButtonAction.SUMMON || action == HudButtonAction.CAMERA || action == HudButtonAction.SETTINGS -> TacticalCyan
                    else -> TacticalOlive
                }

                Surface(
                    color = if (isSelected) DesertGold.copy(alpha = 0.34f * cfg.alpha) else TacticalSurfaceElevated.copy(alpha = 0.72f * cfg.alpha),
                    shape = if (isCircle) CircleShape else RoundedCornerShape(12.dp),
                    border = BorderStroke(if (isSelected) 2.5.dp else 1.4.dp, accent),
                    modifier = Modifier
                        .offset { IntOffset(posX, posY) }
                        .size(width = boxWidthDp, height = boxSizeDp)
                        .clickable {
                            selectedDupId = null
                            selectedAction = action
                        }
                        .pointerInput(action, containerWpx, containerHpx) {
                            detectDragGestures(
                                onDragStart = {
                                    selectedDupId = null
                                    selectedAction = action
                                }
                            ) { change, dragAmount ->
                                change.consume()
                                val dxFrac = dragAmount.x / containerWpx
                                val dyFrac = dragAmount.y / containerHpx
                                val dxDp = with(density) { dragAmount.x.toDp().value }
                                val dyDp = with(density) { dragAmount.y.toDp().value }
                                var next = draft.updateButtonConfig(action) { cur ->
                                    cur.copy(
                                        xFrac = cur.xFrac + dxFrac,
                                        yFrac = cur.yFrac + dyFrac
                                    )
                                }
                                // Keep legacy cluster offsets synced cleanly for Joystick, Minimap, and Action Cluster
                                next = when (action) {
                                    HudButtonAction.JOYSTICK -> next.copy(
                                        joystickOffset = HudControlOffset(
                                            next.joystickOffset.xDp + dxDp,
                                            next.joystickOffset.yDp + dyDp
                                        )
                                    ).clamped()
                                    HudButtonAction.MINIMAP -> next.copy(
                                        minimapOffset = HudControlOffset(
                                            next.minimapOffset.xDp + dxDp,
                                            next.minimapOffset.yDp + dyDp
                                        )
                                    ).clamped()
                                    HudButtonAction.JUMP, HudButtonAction.CROUCH, HudButtonAction.SIT,
                                    HudButtonAction.SPRINT, HudButtonAction.SALUTE, HudButtonAction.WEAPON -> next.copy(
                                        actionClusterOffset = HudControlOffset(
                                            next.actionClusterOffset.xDp + dxDp * 0.5f,
                                            next.actionClusterOffset.yDp + dyDp * 0.5f
                                        )
                                    ).clamped()
                                    else -> next
                                }
                                draft = next
                            }
                        }
                        .testTag("customizer_btn_${action.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(3.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (isAr) action.labelAr else action.labelEn,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isSelected) DesertGold else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isSelected) {
                                Text(
                                    text = "${(cfg.scale * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = TacticalCyan
                                )
                            }
                        }
                    }
                }
            }

            // Draggable Individual Duplicated Buttons (Freely positionable across the landscape screen)
            draft.duplicateButtons.forEach { dup ->
                val isSelected = dup.id == selectedDupId
                val btnSizeDp = (52f * dup.scale).coerceAtLeast(48f).dp
                val halfSizePx = with(density) { (btnSizeDp * 0.5f).toPx() }
                val posX = (dup.xFrac * containerWpx - halfSizePx).roundToInt()
                val posY = (dup.yFrac * containerHpx - halfSizePx).roundToInt()
                Surface(
                    color = if (isSelected) DesertGold.copy(alpha = 0.85f * dup.alpha) else TacticalCyan.copy(alpha = 0.35f * dup.alpha),
                    shape = CircleShape,
                    border = BorderStroke(if (isSelected) 2.5.dp else 1.5.dp, if (isSelected) DesertGold else TacticalCyan),
                    modifier = Modifier
                        .offset { IntOffset(posX, posY) }
                        .size(btnSizeDp)
                        .clickable {
                            selectedAction = null
                            selectedDupId = dup.id
                        }
                        .pointerInput(dup.id, containerWpx, containerHpx) {
                            detectDragGestures(
                                onDragStart = {
                                    selectedAction = null
                                    selectedDupId = dup.id
                                }
                            ) { change, dragAmount ->
                                change.consume()
                                val dxFrac = dragAmount.x / containerWpx
                                val dyFrac = dragAmount.y / containerHpx
                                draft = draft.updateDuplicate(dup.id) { cur ->
                                    cur.copy(
                                        xFrac = cur.xFrac + dxFrac,
                                        yFrac = cur.yFrac + dyFrac
                                    )
                                }
                            }
                        }
                        .testTag("customizer_dup_handle_${dup.id}")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(3.dp)) {
                        Text(
                            text = if (isAr) dup.action.labelAr else dup.action.labelEn,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isSelected) Color(0xFF101612) else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Compact Floating Top Editor Inspector Bar (Move / Resize / Transparency / Restore Selected / Reset All / Save / Cancel)
            CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
                Surface(
                    color = TacticalSurfaceElevated.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, DesertGold),
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .fillMaxWidth(0.92f)
                        .testTag("customizer_inspector_bar")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        // Row 1: Selected control info + Save / Reset All / Duplicate Toggle / Cancel
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val selAct = selectedAction
                                val headerTitle = when {
                                    selectedDup != null -> {
                                        val lbl = if (isAr) selectedDup.action.labelAr else selectedDup.action.labelEn
                                        "${if (isAr) "زر مكرر" else "DUPLICATE"}: $lbl"
                                    }
                                    selAct != null -> {
                                        val cfg = draft.configFor(selAct)
                                        val lbl = if (isAr) selAct.labelAr else selAct.labelEn
                                        "$lbl  ·  X:${(cfg.xFrac * 100).roundToInt()}% Y:${(cfg.yFrac * 100).roundToInt()}%  ·  ${cfg.effectiveHitboxDp().roundToInt()}dp"
                                    }
                                    else -> strings.u11.hudCustomizerTitle
                                }
                                Text(
                                    text = headerTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = DesertGold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isAr) "اضغط على أي زر لتحديده واسحبه لتحريكه بحرية" else "Tap any control to select · Drag to reposition · Resize & opacity sync hitbox 1:1",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TacticalTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (selectedDup != null) {
                                    Surface(
                                        color = TacticalAlert.copy(alpha = 0.25f),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, TacticalAlert),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                draft = draft.removeDuplicate(selectedDup.id)
                                                selectedDupId = null
                                            }
                                            .testTag("customizer_delete_dup_btn")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 10.dp)
                                        ) {
                                            Icon(Icons.Filled.Delete, contentDescription = null, tint = Color(0xFFFFB4A8), modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(u12.hudDupDeleteBtn, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFFFFB4A8))
                                        }
                                    }
                                } else if (selectedAction != null) {
                                    Surface(
                                        color = TacticalSurface,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, DesertGold.copy(alpha = 0.65f)),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                val act = selectedAction ?: return@clickable
                                                draft = draft.resetButtonConfig(act)
                                            }
                                            .testTag("customizer_restore_selected_btn")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 10.dp)
                                        ) {
                                            Icon(Icons.Filled.RestartAlt, contentDescription = null, tint = DesertGold, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (isAr) "إعادة الزر" else "RESTORE BTN",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = DesertGold
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    color = if (showDuplicatorStrip) TacticalCyan.copy(alpha = 0.24f) else TacticalSurface,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, TacticalCyan.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showDuplicatorStrip = !showDuplicatorStrip }
                                        .testTag("customizer_toggle_dup_btn")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp)
                                    ) {
                                        Icon(Icons.Filled.AddCircleOutline, contentDescription = null, tint = TacticalCyan, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "+${draft.duplicateButtons.size}/${HudCustomLayout.MAX_DUPLICATES}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = TacticalCyan
                                        )
                                    }
                                }

                                Surface(
                                    color = TacticalSurface,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, TacticalCyan),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            draft = HudCustomLayout.DEFAULT
                                            selectedDupId = null
                                            onResetDefaults()
                                        }
                                        .testTag("customizer_restore_btn")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp)
                                    ) {
                                        Icon(Icons.Filled.RestartAlt, contentDescription = null, tint = TacticalCyan, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (isAr) "إعادة الكل" else "RESET ALL",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = TacticalCyan
                                        )
                                    }
                                }

                                Surface(
                                    color = DesertGold,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            onSaveLayout(draft.clamped())
                                            onClose()
                                        }
                                        .testTag("customizer_save_btn")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    ) {
                                        Icon(Icons.Filled.Save, contentDescription = null, tint = Color(0xFF101612), modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = strings.u11.btnSaveHudLayout,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF101612)
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = onClose,
                                    modifier = Modifier.testTag("customizer_close_btn")
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = strings.cdClose, tint = TacticalTextPrimary)
                                }
                            }
                        }

                        // Row 2: Selected Button Per-Control Size (- / + / Slider) & Transparency Controls
                        val selAct = selectedAction
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            when {
                                selectedDup != null -> {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${u12.hudDupSelectedScale}: ${(selectedDup.scale * 100).roundToInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = DesertGold
                                        )
                                        Slider(
                                            value = selectedDup.scale,
                                            onValueChange = { sc ->
                                                draft = draft.updateDuplicate(selectedDup.id) { it.copy(scale = sc) }
                                            },
                                            valueRange = 0.80f..1.35f,
                                            colors = SliderDefaults.colors(thumbColor = DesertGold, activeTrackColor = DesertGold),
                                            modifier = Modifier.testTag("customizer_dup_scale_slider")
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${u12.hudDupSelectedAlpha}: ${(selectedDup.alpha * 100).roundToInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TacticalCyan
                                        )
                                        Slider(
                                            value = selectedDup.alpha,
                                            onValueChange = { al ->
                                                draft = draft.updateDuplicate(selectedDup.id) { it.copy(alpha = al) }
                                            },
                                            valueRange = 0.40f..1.0f,
                                            colors = SliderDefaults.colors(thumbColor = TacticalCyan, activeTrackColor = TacticalCyan),
                                            modifier = Modifier.testTag("customizer_dup_alpha_slider")
                                        )
                                    }
                                }
                                selAct != null -> {
                                    val cfg = draft.configFor(selAct)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.weight(1.25f)
                                    ) {
                                        Surface(
                                            color = TacticalSurface,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, DesertGold.copy(alpha = 0.65f)),
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    val nextScale = (cfg.scale - 0.08f).coerceIn(HudButtonConfig.MIN_SCALE, HudButtonConfig.MAX_SCALE)
                                                    draft = draft.updateButtonConfig(selAct) { it.copy(scale = nextScale) }
                                                        .let { if (selAct == HudButtonAction.JOYSTICK) it.copy(joystickScale = nextScale).clamped() else it }
                                                }
                                                .testTag("customizer_scale_minus_btn")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("-", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, color = DesertGold)
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${strings.u11.labelButtonSize}: ${(cfg.scale * 100f).roundToInt()}%",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = DesertGold
                                            )
                                            Slider(
                                                value = cfg.scale,
                                                onValueChange = { sc ->
                                                    draft = draft.updateButtonConfig(selAct) { it.copy(scale = sc) }
                                                        .let { if (selAct == HudButtonAction.JOYSTICK) it.copy(joystickScale = sc).clamped() else it }
                                                },
                                                valueRange = HudButtonConfig.MIN_SCALE..HudButtonConfig.MAX_SCALE,
                                                colors = SliderDefaults.colors(thumbColor = DesertGold, activeTrackColor = DesertGold),
                                                modifier = Modifier.testTag("customizer_btn_scale_slider")
                                            )
                                        }
                                        Surface(
                                            color = TacticalSurface,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, DesertGold.copy(alpha = 0.65f)),
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    val nextScale = (cfg.scale + 0.08f).coerceIn(HudButtonConfig.MIN_SCALE, HudButtonConfig.MAX_SCALE)
                                                    draft = draft.updateButtonConfig(selAct) { it.copy(scale = nextScale) }
                                                        .let { if (selAct == HudButtonAction.JOYSTICK) it.copy(joystickScale = nextScale).clamped() else it }
                                                }
                                                .testTag("customizer_scale_plus_btn")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("+", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, color = DesertGold)
                                            }
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${strings.u11.labelHudOpacity}: ${(cfg.alpha * 100f).roundToInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TacticalCyan
                                        )
                                        Slider(
                                            value = cfg.alpha,
                                            onValueChange = { al ->
                                                draft = draft.updateButtonConfig(selAct) { it.copy(alpha = al) }
                                            },
                                            valueRange = HudButtonConfig.MIN_ALPHA..HudButtonConfig.MAX_ALPHA,
                                            colors = SliderDefaults.colors(thumbColor = TacticalCyan, activeTrackColor = TacticalCyan),
                                            modifier = Modifier.testTag("customizer_btn_alpha_slider")
                                        )
                                    }
                                }
                                else -> {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${strings.u11.labelButtonSize}: ${(draft.buttonScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = DesertGold)
                                        Slider(
                                            value = draft.buttonScale,
                                            onValueChange = { draft = draft.copy(buttonScale = it, joystickScale = it).clamped() },
                                            valueRange = 0.82f..1.28f,
                                            colors = SliderDefaults.colors(thumbColor = DesertGold, activeTrackColor = DesertGold)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${strings.u11.labelHudOpacity}: ${(draft.buttonAlpha * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = TacticalCyan)
                                        Slider(
                                            value = draft.buttonAlpha,
                                            onValueChange = { draft = draft.copy(buttonAlpha = it).clamped() },
                                            valueRange = 0.45f..1.0f,
                                            colors = SliderDefaults.colors(thumbColor = TacticalCyan, activeTrackColor = TacticalCyan)
                                        )
                                    }
                                }
                            }
                        }

                        // Optional Safe Button Duplicator Row (explicitly excludes JOYSTICK)
                        if (showDuplicatorStrip) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(HudButtonAction.entries.filter { it.isSafeToDuplicate }) { action ->
                                    val canAdd = draft.duplicateButtons.size < HudCustomLayout.MAX_DUPLICATES
                                    Surface(
                                        color = if (canAdd) TacticalSurface else Color(0x33121815),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, if (canAdd) DesertGold.copy(alpha = 0.65f) else TacticalBorder),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(enabled = canAdd) {
                                                val updated = draft.addDuplicate(action)
                                                draft = updated
                                                selectedAction = null
                                                selectedDupId = updated.duplicateButtons.lastOrNull()?.id
                                            }
                                            .testTag("customizer_add_dup_${action.name.lowercase()}")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(horizontal = 10.dp)
                                        ) {
                                            Icon(Icons.Filled.AddCircleOutline, contentDescription = null, tint = DesertGold, modifier = Modifier.size(15.dp))
                                            Text(
                                                text = if (isAr) action.labelAr else action.labelEn,
                                                style = MaterialTheme.typography.labelSmall,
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
        }
    }
}

@Composable
private fun DraggableHudHandle(
    label: String,
    offsetDp: HudControlOffset,
    alpha: Float,
    sizeDp: androidx.compose.ui.unit.Dp,
    isCircle: Boolean,
    accent: Color,
    onDragDelta: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    Surface(
        color = accent.copy(alpha = 0.25f * alpha),
        shape = if (isCircle) CircleShape else RoundedCornerShape(14.dp),
        border = BorderStroke(2.dp, accent),
        modifier = modifier
            .offset {
                IntOffset(
                    x = with(density) { offsetDp.xDp.dp.roundToPx() },
                    y = with(density) { offsetDp.yDp.dp.roundToPx() }
                )
            }
            .size(sizeDp)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDragDelta(dragAmount.x, dragAmount.y)
                }
            }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
        }
    }
}

@Composable
private fun SettingsChipOption(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Surface(
        color = when {
            !enabled -> Color(0x33121815)
            selected -> DesertGold
            else -> TacticalSurface
        },
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(
            width = 1.dp,
            color = when {
                !enabled -> TacticalBorder.copy(alpha = 0.35f)
                selected -> DesertGold
                else -> TacticalBorder
            }
        ),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(9.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = when {
                    !enabled -> TacticalTextSecondary.copy(alpha = 0.4f)
                    selected -> Color(0xFF101612)
                    else -> TacticalTextPrimary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LabeledSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TacticalTextPrimary)
            Text(valueText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = DesertGold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = DesertGold, activeTrackColor = DesertGold),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun TelemetryMiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp), color = TacticalTextSecondary)
        Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = TacticalCyan)
    }
}
