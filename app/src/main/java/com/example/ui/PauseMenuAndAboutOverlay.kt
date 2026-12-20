package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DesertGold
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.TacticalAlert
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalOlive
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalSurfaceElevated
import com.example.ui.theme.TacticalTextPrimary
import com.example.ui.theme.TacticalTextSecondary

/**
 * Update 13 Part 1: One Unified Military Settings Menu opened from the permanent HUD SETTINGS shortcut.
 * Presents the 6 core options cleanly:
 * 1. GRAPHICS
 * 2. WEATHER
 * 3. TIME
 * 4. CONTINUE
 * 5. ABOUT THE GAME
 * 6. EXIT (with confirmation dialog)
 * Plus direct access to CONTROLS AND HUD CUSTOMIZATION (Settings -> Controls & HUD Customization)
 * and Commander HQ Operations so all existing systems remain cleanly accessible without cluttering the HUD.
 */
@Composable
fun PauseMenuOverlay(
    uiState: BaseHudUiState,
    onContinue: () -> Unit,
    onOpenGraphics: () -> Unit,
    onOpenWeather: () -> Unit,
    onOpenTime: () -> Unit,
    onOpenControlsAndHud: () -> Unit,
    onOpenAbout: () -> Unit,
    onReturnToMainMenu: () -> Unit,
    onExitApp: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenCommanderOps: () -> Unit = {},
    onToggleAudioMute: () -> Unit = {},
    onResetCamera: () -> Unit = {},
    onToggleHud: () -> Unit = {},
    onOpenSectors: () -> Unit = {},
    onOpenTacticalMap: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val u12 = remember(strings.language) { Update12Strings.forLanguage(strings.language) }
    val isAr = strings.language == AppLanguage.ARABIC
    var showExitConfirm by remember { mutableStateOf(false) }

    BackHandler(enabled = true) {
        if (showExitConfirm) {
            showExitConfirm = false
        } else {
            onContinue()
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xA8050908))
                .padding(horizontal = 24.dp, vertical = 10.dp)
                .testTag("settings_menu_overlay")
        ) {
            Surface(
                color = TacticalSurfaceElevated.copy(alpha = 0.98f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, DesertGold.copy(alpha = 0.88f)),
                modifier = Modifier
                    .fillMaxWidth(0.80f)
                    .fillMaxHeight(0.94f)
                    .testTag("pause_menu_overlay")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    // Header
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text(
                                text = if (isAr) "قائمة الإعدادات" else "SETTINGS",
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 22.sp,
                                color = DesertGold,
                                letterSpacing = if (isAr) 0.sp else 2.2.sp
                            )
                            Text(
                                text = "${u12.pauseSubtitle} · ${uiState.snapshot.worldClockFormatted}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalTextSecondary
                            )
                        }
                        IconButton(
                            onClick = onContinue,
                            modifier = Modifier.testTag("pause_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = strings.cdClose,
                                tint = TacticalTextPrimary
                            )
                        }
                    }

                    HorizontalDivider(color = TacticalBorder)

                    if (showExitConfirm) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                contentDescription = null,
                                tint = TacticalAlert,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = u12.pauseExitTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = TacticalTextPrimary
                            )
                            Text(
                                text = u12.pauseExitBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = TacticalTextSecondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                PauseOptionCard(
                                    label = u12.pauseCancel,
                                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                                    accent = TacticalTextSecondary,
                                    testTag = "pause_exit_cancel_btn",
                                    onClick = { showExitConfirm = false },
                                    modifier = Modifier.weight(1f)
                                )
                                PauseOptionCard(
                                    label = u12.pauseExitToMenu,
                                    icon = Icons.Filled.Home,
                                    accent = DesertGold,
                                    isPrimary = true,
                                    testTag = "pause_exit_to_menu_btn",
                                    onClick = onReturnToMainMenu,
                                    modifier = Modifier.weight(1f)
                                )
                                PauseOptionCard(
                                    label = u12.pauseExitApp,
                                    icon = Icons.AutoMirrored.Filled.ExitToApp,
                                    accent = TacticalAlert,
                                    isDestructive = true,
                                    testTag = "pause_exit_app_btn",
                                    onClick = onExitApp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    } else {
                        // Clean military landscape 2-column menu: 6 core options + Controls & HUD Customization
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        ) {
                            // Row 1: GRAPHICS | WEATHER
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                PauseOptionCard(
                                    label = u12.pauseGraphics,
                                    icon = Icons.Filled.Tune,
                                    accent = TacticalCyan,
                                    testTag = "pause_opt_graphics",
                                    onClick = onOpenGraphics,
                                    modifier = Modifier.weight(1f)
                                )
                                PauseOptionCard(
                                    label = u12.pauseWeather,
                                    icon = Icons.Filled.Cloud,
                                    accent = TacticalCyan,
                                    testTag = "pause_opt_weather",
                                    onClick = onOpenWeather,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // Row 2: TIME | CONTINUE
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                PauseOptionCard(
                                    label = u12.pauseTime,
                                    icon = Icons.Filled.Schedule,
                                    accent = DesertGold,
                                    testTag = "pause_opt_time",
                                    onClick = onOpenTime,
                                    modifier = Modifier.weight(1f)
                                )
                                PauseOptionCard(
                                    label = u12.pauseContinue,
                                    icon = Icons.Filled.PlayArrow,
                                    accent = DesertGold,
                                    isPrimary = true,
                                    testTag = "pause_opt_continue",
                                    onClick = onContinue,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // Row 3: ABOUT THE GAME | EXIT
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                PauseOptionCard(
                                    label = u12.pauseAbout,
                                    icon = Icons.Filled.Info,
                                    accent = DesertGold,
                                    testTag = "pause_opt_about",
                                    onClick = onOpenAbout,
                                    modifier = Modifier.weight(1f)
                                )
                                PauseOptionCard(
                                    label = u12.pauseExit,
                                    icon = Icons.AutoMirrored.Filled.ExitToApp,
                                    accent = TacticalAlert,
                                    isDestructive = true,
                                    testTag = "pause_opt_exit",
                                    onClick = { showExitConfirm = true },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            HorizontalDivider(color = TacticalBorder.copy(alpha = 0.6f))

                            // Row 4: CONTROLS AND HUD CUSTOMIZATION | COMMANDER OPS
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                PauseOptionCard(
                                    label = u12.pauseControlsHud,
                                    icon = Icons.Filled.Gamepad,
                                    accent = TacticalOlive,
                                    testTag = "pause_opt_controls_hud",
                                    onClick = onOpenControlsAndHud,
                                    modifier = Modifier.weight(1.25f)
                                )
                                PauseOptionCard(
                                    label = strings.p9.btnCommander,
                                    icon = Icons.Filled.Shield,
                                    accent = DesertGold,
                                    testTag = "pause_opt_commander",
                                    onClick = onOpenCommanderOps,
                                    modifier = Modifier.weight(0.75f)
                                )
                            }

                            HorizontalDivider(color = TacticalBorder.copy(alpha = 0.6f))

                            Text(
                                text = if (isAr) "أدوات سريعة للتكتيك والواجهة" else "QUICK TACTICAL & HUD TOOLS",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = TacticalCyan
                            )

                            // Row 5: SECTORS | FULL TACTICAL MAP
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                PauseOptionCard(
                                    label = strings.btnSectors,
                                    icon = Icons.Filled.Explore,
                                    accent = TacticalCyan,
                                    testTag = "pause_opt_sectors",
                                    onClick = onOpenSectors,
                                    modifier = Modifier.weight(1f)
                                )
                                PauseOptionCard(
                                    label = strings.u11.mapTitle,
                                    icon = Icons.Filled.Map,
                                    accent = DesertGold,
                                    testTag = "pause_opt_tactical_map",
                                    onClick = onOpenTacticalMap,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // Row 6: RESET CAMERA | HIDE HUD | AUDIO MUTE
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                PauseOptionCard(
                                    label = if (isAr) "إعادة ضبط الكاميرا" else "Reset Camera",
                                    icon = Icons.Filled.RestartAlt,
                                    accent = TacticalCyan,
                                    testTag = "pause_opt_reset_camera",
                                    onClick = {
                                        onResetCamera()
                                        onContinue()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                PauseOptionCard(
                                    label = if (isAr) "إخفاء الواجهة" else "Hide HUD",
                                    icon = Icons.Filled.VisibilityOff,
                                    accent = TacticalTextPrimary,
                                    testTag = "pause_opt_hide_hud",
                                    onClick = {
                                        onContinue()
                                        onToggleHud()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                PauseOptionCard(
                                    label = if (uiState.isAudioMuted) {
                                        strings.menu.settingsAudioMuted
                                    } else {
                                        strings.menu.settingsAudioOn
                                    },
                                    icon = if (uiState.isAudioMuted) {
                                        Icons.AutoMirrored.Filled.VolumeOff
                                    } else {
                                        Icons.AutoMirrored.Filled.VolumeUp
                                    },
                                    accent = if (uiState.isAudioMuted) TacticalAlert else TacticalOlive,
                                    testTag = "pause_opt_audio_mute",
                                    onClick = onToggleAudioMute,
                                    modifier = Modifier.weight(1f)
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
private fun PauseOptionCard(
    label: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = false,
    isDestructive: Boolean = false
) {
    val bg = when {
        isPrimary -> DesertGold
        isDestructive -> TacticalAlert.copy(alpha = 0.22f)
        else -> TacticalSurface
    }
    val borderCol = when {
        isPrimary -> DesertGold
        isDestructive -> TacticalAlert.copy(alpha = 0.85f)
        else -> TacticalBorder
    }
    val contentCol = when {
        isPrimary -> Color(0xFF101612)
        isDestructive -> Color(0xFFFFB4A8)
        else -> TacticalTextPrimary
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.2.dp, borderCol),
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isPrimary) Color(0xFF101612) else accent,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = contentCol,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Update 12 Part 3: Dedicated About the Game screen (Landscape-Only, EN/AR).
 * Displays IRON BASE, FALCON GAMES, actual BuildConfig version (never development phase numbers),
 * studio credits, and basic simulation overview.
 */
@Composable
fun AboutGameOverlay(
    onBackToPause: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val u12 = remember(strings.language) { Update12Strings.forLanguage(strings.language) }
    BackHandler(onBack = onBackToPause)

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xAA060B09))
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .testTag("about_game_overlay")
        ) {
            Surface(
                color = TacticalSurfaceElevated.copy(alpha = 0.98f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, DesertGold.copy(alpha = 0.85f)),
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .fillMaxHeight(0.90f)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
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
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = DesertGold,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = u12.aboutPageTitle,
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp,
                                color = DesertGold
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                color = TacticalSurface,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, TacticalBorder),
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onBackToPause)
                                    .testTag("about_back_btn")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = null,
                                        tint = TacticalCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = u12.aboutBtnBack,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TacticalTextPrimary
                                    )
                                }
                            }
                            IconButton(
                                onClick = onClose,
                                modifier = Modifier.testTag("about_close_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = strings.cdClose,
                                    tint = TacticalTextPrimary
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = TacticalBorder)

                    // Landscape 2-column content
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        // Left Column: Brand identity, Developer & Actual App Version
                        Surface(
                            color = TacticalSurface.copy(alpha = 0.80f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, DesertGold.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .weight(0.95f)
                                .fillMaxHeight()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0x22D9A652), Color.Transparent)
                                        )
                                    )
                                    .padding(14.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Text(
                                    text = u12.aboutGameName,
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 28.sp,
                                    letterSpacing = 3.sp,
                                    color = Color(0xFFF6F7F2),
                                    modifier = Modifier.testTag("about_game_name")
                                )
                                Text(
                                    text = u12.aboutGameNameAr,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TacticalOlive
                                )

                                HorizontalDivider(color = TacticalBorder)

                                AboutKeyValueRow(
                                    label = u12.aboutDeveloperLabel,
                                    value = u12.aboutDeveloperName,
                                    valueColor = DesertGold,
                                    valueTag = "about_developer_name"
                                )
                                AboutKeyValueRow(
                                    label = u12.aboutVersionLabel,
                                    value = u12.aboutVersionValue,
                                    valueColor = TacticalCyan,
                                    valueTag = "about_version_value"
                                )
                                AboutKeyValueRow(
                                    label = u12.aboutBuildLabel,
                                    value = u12.aboutBuildValue,
                                    valueColor = TacticalTextPrimary,
                                    valueTag = "about_build_value"
                                )
                            }
                        }

                        // Right Column: Simulation Overview & Credits
                        Surface(
                            color = TacticalSurface.copy(alpha = 0.80f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, TacticalBorder),
                            modifier = Modifier
                                .weight(1.35f)
                                .fillMaxHeight()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(14.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Text(
                                    text = u12.aboutOverviewTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = DesertGold
                                )
                                Text(
                                    text = u12.aboutOverviewBody,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TacticalTextPrimary
                                )

                                HorizontalDivider(color = TacticalBorder)

                                Text(
                                    text = u12.aboutCreditsTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TacticalCyan
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    u12.aboutCreditLines.forEach { credit ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(DesertGold)
                                            )
                                            Text(
                                                text = credit,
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
        }
    }
}

@Composable
private fun AboutKeyValueRow(
    label: String,
    value: String,
    valueColor: Color,
    valueTag: String
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TacticalTextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = valueColor,
            modifier = Modifier.testTag(valueTag)
        )
    }
}
