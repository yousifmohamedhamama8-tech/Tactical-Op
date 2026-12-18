package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.GraphicsQuality
import com.example.engine.IntroPlayMode
import com.example.engine.TimeOfDay
import com.example.engine.WeatherCondition
import com.example.ui.theme.DesertGold
import com.example.ui.theme.DesertGoldDim
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.TacticalAlert
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalOlive
import com.example.ui.theme.TacticalTextPrimary
import com.example.ui.theme.TacticalTextSecondary

enum class MainMenuSubPage {
    NONE,
    SETTINGS,
    LANGUAGE,
    ABOUT,
    CONFIRM_NEW_GAME,
    CONFIRM_EXIT
}

// Metallic tactical surface palette specifically tuned for transparent layering over the live 3D base
private val MetalPanelTop = Color(0xDC0E1412)
private val MetalPanelMid = Color(0xD2151E1A)
private val MetalPanelBottom = Color(0xE20B100E)
private val MetalButtonSurface = Color(0xB818221E)
private val MetalButtonActive = Color(0xD9233029)
private val MetalHighlightEdge = Color(0x557E9484)
private val GoldSoftGlow = Color(0x38D9A652)
private val OliveStripColor = Color(0xFF56784B)

/**
 * IRON BASE — Live 3D Military Base Main Menu Overlay (FALCON GAMES).
 *
 * Designed strictly for landscape mobile screens:
 * - Renders a clean, dark-transparent metallic vertical side panel on the start edge
 *   (Left in English LTR, Right in Arabic RTL), leaving ~70% of the live animated 3D base
 *   completely unobstructed.
 * - All menu buttons, sub-pages (Settings with live Day-Night controls, Language, About),
 *   and confirmation sheets operate seamlessly over the real-time 3D military installation.
 */
@Composable
fun IronBaseMainMenuOverlay(
    uiState: BaseHudUiState,
    onContinueGame: () -> Unit,
    onNewGame: () -> Unit,
    onSelectQuality: (GraphicsQuality) -> Unit,
    onSelectTimeOfDay: (TimeOfDay) -> Unit,
    onSetAutoTimeProgression: (Boolean) -> Unit,
    onToggleTimePaused: () -> Unit,
    onSetManualTimeHours: (Float) -> Unit,
    onResetWorldTime: () -> Unit = {},
    onSetWeatherEnabled: (Boolean) -> Unit = {},
    onSetWeatherAuto: (Boolean) -> Unit = {},
    onSelectWeatherCondition: (WeatherCondition) -> Unit = {},
    onSetWeatherIntensity: (Float) -> Unit = {},
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleAudioMute: () -> Unit,
    onSetIntroEnabled: (Boolean) -> Unit = {},
    onExitApp: () -> Unit,
    onSetIntroPlayMode: (IntroPlayMode) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val menuStrings = strings.menu
    val isRtl = strings.language.isRtl

    var activeSubPage by remember { mutableStateOf(MainMenuSubPage.NONE) }

    BackHandler(enabled = true) {
        if (activeSubPage != MainMenuSubPage.NONE) {
            activeSubPage = MainMenuSubPage.NONE
        } else {
            activeSubPage = MainMenuSubPage.CONFIRM_EXIT
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("iron_base_main_menu")
        ) {
            // Subtle directional edge vignette ONLY behind the side menu panel so the live 3D base stays crisp & bright
            val scrimColors = if (isRtl) {
                listOf(Color.Transparent, Color.Transparent, Color(0x66090D0B), Color(0xB8080C0A))
            } else {
                listOf(Color(0xB8080C0A), Color(0x66090D0B), Color.Transparent, Color.Transparent)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.horizontalGradient(scrimColors))
            )

            // Main landscape layout inside safe drawing insets (respects camera cutouts & gesture nav bars)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                // Top-opposite subtle live 3D base feed & real-time 24h world clock indicator
                LiveBaseStatusPill(
                    liveTag = menuStrings.liveFeedTag,
                    clockText = uiState.snapshot.worldClockFormatted,
                    periodText = strings.translateWorldTimePeriod(uiState.snapshot.worldTimePeriod),
                    modifier = Modifier.align(Alignment.TopEnd)
                )

                // Start-anchored vertical side panel + adjacent slide-in sub-page
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                ) {
                    // 1. Primary Vertical Metallic Side Panel
                    IronBaseVerticalMenuPanel(
                        uiState = uiState,
                        activeSubPage = activeSubPage,
                        onContinue = onContinueGame,
                        onNewGameClick = {
                            if (uiState.hasSavedSession) {
                                activeSubPage = MainMenuSubPage.CONFIRM_NEW_GAME
                            } else {
                                onNewGame()
                            }
                        },
                        onToggleSubPage = { page ->
                            activeSubPage = if (activeSubPage == page) MainMenuSubPage.NONE else page
                        }
                    )

                    // 2. Slide-in Secondary Page (Settings / Language / About / Confirmation)
                    AnimatedVisibility(
                        visible = activeSubPage != MainMenuSubPage.NONE,
                        enter = slideInHorizontally(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            initialOffsetX = { if (isRtl) it / 2 else -it / 2 }
                        ) + fadeIn(tween(180)),
                        exit = slideOutHorizontally(
                            animationSpec = tween(160),
                            targetOffsetX = { if (isRtl) it / 2 else -it / 2 }
                        ) + fadeOut(tween(140))
                    ) {
                        when (activeSubPage) {
                            MainMenuSubPage.SETTINGS -> MenuSettingsSubPanel(
                                uiState = uiState,
                                onSelectQuality = onSelectQuality,
                                onSelectTimeOfDay = onSelectTimeOfDay,
                                onSetAutoTimeProgression = onSetAutoTimeProgression,
                                onToggleTimePaused = onToggleTimePaused,
                                onSetManualTimeHours = onSetManualTimeHours,
                                onResetWorldTime = onResetWorldTime,
                                onSetWeatherEnabled = onSetWeatherEnabled,
                                onSetWeatherAuto = onSetWeatherAuto,
                                onSelectWeatherCondition = onSelectWeatherCondition,
                                onSetWeatherIntensity = onSetWeatherIntensity,
                                onToggleAudioMute = onToggleAudioMute,
                                onSetIntroEnabled = onSetIntroEnabled,
                                onSetIntroPlayMode = onSetIntroPlayMode,
                                onClose = { activeSubPage = MainMenuSubPage.NONE }
                            )
                            MainMenuSubPage.LANGUAGE -> MenuLanguageSubPanel(
                                activeLanguage = uiState.language,
                                onSelectLanguage = onSelectLanguage,
                                onClose = { activeSubPage = MainMenuSubPage.NONE }
                            )
                            MainMenuSubPage.ABOUT -> MenuAboutSubPanel(
                                onClose = { activeSubPage = MainMenuSubPage.NONE }
                            )
                            MainMenuSubPage.CONFIRM_NEW_GAME -> MenuConfirmationPanel(
                                title = menuStrings.newGameConfirmTitle,
                                body = menuStrings.newGameConfirmBody,
                                confirmLabel = menuStrings.btnConfirmStart,
                                cancelLabel = menuStrings.btnCancel,
                                isDestructive = false,
                                confirmTag = "confirm_new_game_button",
                                onConfirm = {
                                    activeSubPage = MainMenuSubPage.NONE
                                    onNewGame()
                                },
                                onCancel = { activeSubPage = MainMenuSubPage.NONE }
                            )
                            MainMenuSubPage.CONFIRM_EXIT -> MenuConfirmationPanel(
                                title = menuStrings.exitConfirmTitle,
                                body = menuStrings.exitConfirmBody,
                                confirmLabel = menuStrings.btnConfirmExit,
                                cancelLabel = menuStrings.btnCancel,
                                isDestructive = true,
                                confirmTag = "confirm_exit_button",
                                onConfirm = onExitApp,
                                onCancel = { activeSubPage = MainMenuSubPage.NONE }
                            )
                            MainMenuSubPage.NONE -> Unit
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IronBaseVerticalMenuPanel(
    uiState: BaseHudUiState,
    activeSubPage: MainMenuSubPage,
    onContinue: () -> Unit,
    onNewGameClick: () -> Unit,
    onToggleSubPage: (MainMenuSubPage) -> Unit
) {
    val strings = LocalAppStrings.current
    val menu = strings.menu
    val isArabic = strings.language == AppLanguage.ARABIC
    val panelShape = RoundedCornerShape(14.dp)

    Box(
        modifier = Modifier
            .width(278.dp)
            .fillMaxHeight()
            .shadow(elevation = 18.dp, shape = panelShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(panelShape)
            .background(Brush.verticalGradient(listOf(MetalPanelTop, MetalPanelMid, MetalPanelBottom)))
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(DesertGold.copy(alpha = 0.55f), MetalHighlightEdge, OliveStripColor.copy(alpha = 0.45f))
                ),
                shape = panelShape
            )
            .testTag("menu_side_panel")
    ) {
        // Subtle vertical military green detail bar along the panel edge
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(3.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(DesertGold, OliveStripColor, OliveStripColor.copy(alpha = 0.35f))
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 15.dp, end = 14.dp, top = 14.dp, bottom = 12.dp)
        ) {
            // --- BRAND HEADER: IRON BASE / Developed by FALCON GAMES ---
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FalconMilitaryCrest(modifier = Modifier.size(38.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = menu.gameTitle,
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 27.sp,
                        lineHeight = 28.sp,
                        letterSpacing = 2.6.sp,
                        color = Color(0xFFF4F6F1),
                        style = MaterialTheme.typography.titleLarge.copy(
                            shadow = Shadow(
                                color = Color(0xCC000000),
                                offset = Offset(0f, 2f),
                                blurRadius = 6f
                            )
                        ),
                        maxLines = 1,
                        modifier = Modifier.testTag("menu_title_iron_base")
                    )
                    if (menu.gameSubtitleAr != null) {
                        Text(
                            text = menu.gameSubtitleAr,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = TacticalOlive,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = menu.developerCredit,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = DesertGold,
                        letterSpacing = if (isArabic) 0.sp else 0.9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("menu_credit_falcon_games")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Fine gold-to-olive metallic divider rule
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(DesertGold.copy(alpha = 0.85f), OliveStripColor.copy(alpha = 0.55f), Color.Transparent)
                        )
                    )
            )

            Spacer(modifier = Modifier.height(10.dp))

            // --- 6 VERTICAL ACTION BUTTONS (scrollable cleanly on compact heights, all >= 48.dp) ---
            val scrollState = rememberScrollState()
            Column(
                verticalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState)
            ) {
                val continueSub = if (uiState.hasSavedSession) {
                    "${strings.sectorShortName(uiState.savedSectorId)} · ${menu.continueSavedSubtitle}"
                } else {
                    menu.continueDeploySubtitle
                }
                IronBaseMenuButton(
                    label = menu.btnContinue,
                    subtitle = continueSub,
                    icon = Icons.Filled.PlayArrow,
                    isPrimary = true,
                    isSelected = false,
                    testTag = "menu_btn_continue",
                    onClick = onContinue
                )

                IronBaseMenuButton(
                    label = menu.btnNewGame,
                    icon = Icons.Filled.RestartAlt,
                    isSelected = activeSubPage == MainMenuSubPage.CONFIRM_NEW_GAME,
                    testTag = "menu_btn_new_game",
                    onClick = onNewGameClick
                )

                IronBaseMenuButton(
                    label = menu.btnSettings,
                    icon = Icons.Filled.Tune,
                    isSelected = activeSubPage == MainMenuSubPage.SETTINGS,
                    testTag = "menu_btn_settings",
                    onClick = { onToggleSubPage(MainMenuSubPage.SETTINGS) }
                )

                IronBaseMenuButton(
                    label = menu.btnLanguage,
                    trailingBadge = uiState.language.nativeLabel,
                    icon = Icons.Filled.Language,
                    isSelected = activeSubPage == MainMenuSubPage.LANGUAGE,
                    testTag = "menu_btn_language",
                    onClick = { onToggleSubPage(MainMenuSubPage.LANGUAGE) }
                )

                IronBaseMenuButton(
                    label = menu.btnAbout,
                    icon = Icons.Filled.Info,
                    isSelected = activeSubPage == MainMenuSubPage.ABOUT,
                    testTag = "menu_btn_about",
                    onClick = { onToggleSubPage(MainMenuSubPage.ABOUT) }
                )

                IronBaseMenuButton(
                    label = menu.btnExit,
                    icon = Icons.AutoMirrored.Filled.ExitToApp,
                    isSelected = activeSubPage == MainMenuSubPage.CONFIRM_EXIT,
                    isExit = true,
                    testTag = "menu_btn_exit",
                    onClick = { onToggleSubPage(MainMenuSubPage.CONFIRM_EXIT) }
                )
            }
        }
    }
}

@Composable
private fun IronBaseMenuButton(
    label: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    trailingBadge: String? = null,
    isPrimary: Boolean = false,
    isSelected: Boolean = false,
    isExit: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "menu_btn_scale"
    )

    val shape = RoundedCornerShape(10.dp)
    val accentColor = when {
        isExit && isSelected -> TacticalAlert
        isPrimary || isSelected -> DesertGold
        isExit -> Color(0xFFB87060)
        else -> TacticalOlive
    }
    val bgBrush = when {
        isPrimary -> Brush.horizontalGradient(
            listOf(Color(0xD92B3426), Color(0xCC1E2822), Color(0xB8151D19))
        )
        isSelected -> Brush.horizontalGradient(
            listOf(GoldSoftGlow, MetalButtonActive, MetalButtonSurface)
        )
        else -> Brush.horizontalGradient(
            listOf(MetalButtonSurface, Color(0x9E131B18))
        )
    }
    val borderColor = when {
        isSelected -> DesertGold.copy(alpha = 0.90f)
        isPrimary -> DesertGold.copy(alpha = 0.65f)
        isExit -> TacticalBorder.copy(alpha = 0.70f)
        else -> TacticalBorder.copy(alpha = 0.85f)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .height(if (subtitle != null) 54.dp else 48.dp)
            .shadow(elevation = if (isPrimary || isSelected) 8.dp else 3.dp, shape = shape, ambientColor = Color.Black)
            .clip(shape)
            .background(bgBrush)
            .border(width = if (isPrimary || isSelected) 1.25.dp else 1.dp, color = borderColor, shape = shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        // Left metallic gold/olive accent pip
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(vertical = 8.dp)
                .width(3.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(2.dp))
                .background(accentColor)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 13.dp, end = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isPrimary || isSelected) DesertGold else accentColor,
                modifier = Modifier.size(20.dp)
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (isPrimary || isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                    color = if (isPrimary || isSelected) Color(0xFFF8F5EC) else TacticalTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = DesertGold.copy(alpha = 0.90f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (trailingBadge != null) {
                Surface(
                    color = Color(0x88101815),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, TacticalBorder)
                ) {
                    Text(
                        text = trailingBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = TacticalCyan,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = if (isPrimary || isSelected) DesertGold else TacticalTextSecondary.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun LiveBaseStatusPill(
    liveTag: String,
    clockText: String,
    periodText: String,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "live_dot")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "live_dot_alpha"
    )

    Surface(
        color = Color(0xBA0F1613),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, DesertGold.copy(alpha = 0.42f)),
        shadowElevation = 8.dp,
        modifier = modifier.testTag("menu_live_status_pill")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(TacticalOlive.copy(alpha = dotAlpha))
            )
            Text(
                text = liveTag,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = TacticalTextSecondary
            )
            Text(
                text = "|",
                style = MaterialTheme.typography.labelSmall,
                color = TacticalBorder
            )
            Text(
                text = "$clockText · $periodText",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = DesertGold
            )
        }
    }
}

@Composable
private fun FalconMilitaryCrest(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f

        // Angular hexagonal military shield silhouette
        val shield = Path().apply {
            moveTo(cx, h * 0.04f)
            lineTo(w * 0.92f, h * 0.24f)
            lineTo(w * 0.84f, h * 0.72f)
            lineTo(cx, h * 0.96f)
            lineTo(w * 0.16f, h * 0.72f)
            lineTo(w * 0.08f, h * 0.24f)
            close()
        }
        drawPath(
            path = shield,
            brush = Brush.verticalGradient(listOf(Color(0xFF2B3A2C), Color(0xFF151E19)))
        )
        drawPath(
            path = shield,
            color = DesertGold,
            style = Stroke(width = 1.6.dp.toPx())
        )

        // Stylized Falcon twin chevrons in gold
        val wingUpper = Path().apply {
            moveTo(w * 0.22f, h * 0.42f)
            lineTo(cx, h * 0.26f)
            lineTo(w * 0.78f, h * 0.42f)
            lineTo(w * 0.70f, h * 0.50f)
            lineTo(cx, h * 0.37f)
            lineTo(w * 0.30f, h * 0.50f)
            close()
        }
        val wingLower = Path().apply {
            moveTo(w * 0.28f, h * 0.59f)
            lineTo(cx, h * 0.45f)
            lineTo(w * 0.72f, h * 0.59f)
            lineTo(w * 0.64f, h * 0.66f)
            lineTo(cx, h * 0.55f)
            lineTo(w * 0.36f, h * 0.66f)
            close()
        }
        drawPath(path = wingUpper, color = DesertGold)
        drawPath(path = wingLower, color = TacticalOlive)
    }
}

@Composable
private fun SubPanelContainer(
    title: String,
    icon: ImageVector,
    testTag: String,
    onClose: () -> Unit,
    fillHeight: Boolean = true,
    content: @Composable () -> Unit
) {
    val strings = LocalAppStrings.current
    val shape = RoundedCornerShape(14.dp)

    Surface(
        color = Color.Transparent,
        shape = shape,
        shadowElevation = 14.dp,
        modifier = Modifier
            .widthIn(min = 280.dp, max = 328.dp)
            .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(MetalPanelTop, MetalPanelMid, MetalPanelBottom)))
            .border(1.dp, DesertGold.copy(alpha = 0.45f), shape)
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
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
                        imageVector = icon,
                        contentDescription = null,
                        tint = DesertGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = DesertGold
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("menu_subpanel_close")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = strings.cdClose,
                        tint = TacticalTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            HorizontalDivider(color = TacticalBorder.copy(alpha = 0.8f))
            Spacer(modifier = Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun MenuSettingsSubPanel(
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
    onToggleAudioMute: () -> Unit,
    onSetIntroEnabled: (Boolean) -> Unit,
    onSetIntroPlayMode: (IntroPlayMode) -> Unit,
    onClose: () -> Unit
) {
    val strings = LocalAppStrings.current
    val menu = strings.menu

    SubPanelContainer(
        title = menu.btnSettings,
        icon = Icons.Filled.Tune,
        testTag = "menu_settings_panel",
        onClose = onClose
    ) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Graphics Quality
            item {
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
                            color = if (active) DesertGold else Color(0x70121A17),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (active) DesertGold else TacticalBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectQuality(preset) }
                                .testTag("menu_quality_${preset.name.lowercase()}")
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

            // Audio Ambience Toggle
            item {
                HorizontalDivider(color = TacticalBorder.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    color = Color(0x70121A17),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, TacticalBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onToggleAudioMute)
                        .testTag("menu_audio_toggle")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (uiState.isAudioMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null,
                                tint = if (uiState.isAudioMuted) TacticalTextSecondary else DesertGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = menu.settingsAudioLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = TacticalTextPrimary
                            )
                        }
                        Text(
                            text = if (uiState.isAudioMuted) menu.settingsAudioMuted else menu.settingsAudioOn,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (uiState.isAudioMuted) TacticalTextSecondary else TacticalOlive
                        )
                    }
                }
            }

            // Phase 10: Startup Intro Animation ON/OFF Toggle (Persisted)
            item {
                Surface(
                    color = Color(0x70121A17),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, TacticalBorder.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.p10.settingIntroLabel,
                                style = MaterialTheme.typography.labelMedium,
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
                            modifier = Modifier.testTag("menu_intro_toggle")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                val isArIntro = strings.language == AppLanguage.ARABIC
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IntroPlayMode.entries.forEach { mode ->
                        val active = uiState.introPlayMode == mode
                        Surface(
                            color = if (active) DesertGold else Color(0x70121A17),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, if (active) DesertGold else TacticalBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSetIntroPlayMode(mode) }
                                .testTag("menu_intro_mode_${mode.name.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                Text(
                                    text = if (isArIntro) mode.labelAr else mode.labelEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) Color(0xFF121714) else TacticalTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Continuous Day-Night Cycle & Live Background Time Selector
            item {
                HorizontalDivider(color = TacticalBorder.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(4.dp))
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
                            fontWeight = FontWeight.Bold,
                            color = DesertGold
                        )
                    }
                    Text(
                        text = uiState.snapshot.worldClockFormatted,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = TacticalCyan
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    color = Color(0x70121A17),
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
                            modifier = Modifier.testTag("menu_time_auto_toggle")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        color = if (uiState.isTimePaused) DesertGold else Color(0x70121A17),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (uiState.isTimePaused) DesertGold else TacticalBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onToggleTimePaused)
                            .testTag("menu_time_pause_button")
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
                        color = Color(0x70121A17),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, DesertGold.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onResetWorldTime)
                            .testTag("menu_reset_time_btn")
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
                        text = strings.translateWorldTimePeriod(uiState.snapshot.worldTimePeriod),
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
                        .testTag("menu_manual_time_slider")
                )

                Spacer(modifier = Modifier.height(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TimeOfDay.entries.chunked(2).forEach { pair ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            pair.forEach { tod ->
                                val active = uiState.timeOfDay == tod
                                Surface(
                                    color = if (active) TacticalOlive else Color(0x70121A17),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (active) TacticalOlive else TacticalBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onSelectTimeOfDay(tod) }
                                        .testTag("menu_tod_${tod.name.lowercase()}")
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
                HorizontalDivider(color = TacticalBorder.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(4.dp))
                DynamicWeatherSettingsSection(
                    weatherSettings = uiState.weatherSettings,
                    activeCondition = uiState.snapshot.weatherCondition,
                    tagPrefix = "menu",
                    onSetWeatherEnabled = onSetWeatherEnabled,
                    onSetWeatherAuto = onSetWeatherAuto,
                    onSelectWeatherCondition = onSelectWeatherCondition,
                    onSetWeatherIntensity = onSetWeatherIntensity
                )
            }
        }
    }
}

@Composable
private fun MenuLanguageSubPanel(
    activeLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onClose: () -> Unit
) {
    val strings = LocalAppStrings.current
    val menu = strings.menu

    SubPanelContainer(
        title = menu.btnLanguage,
        icon = Icons.Filled.Language,
        testTag = "menu_language_panel",
        onClose = onClose,
        fillHeight = false
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = menu.languageSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TacticalTextSecondary
            )

            AppLanguage.entries.forEach { lang ->
                val selected = activeLanguage == lang
                Surface(
                    color = if (selected) DesertGold.copy(alpha = 0.22f) else Color(0x70121A17),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) DesertGold else TacticalBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectLanguage(lang) }
                        .testTag("menu_lang_${lang.code}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp)
                    ) {
                        Column {
                            Text(
                                text = lang.nativeLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) DesertGold else TacticalTextPrimary
                            )
                            Text(
                                text = if (lang == AppLanguage.ENGLISH) "LTR · International Interface" else "RTL · واجهة عربية كاملة",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalTextSecondary
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = DesertGold,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuAboutSubPanel(
    onClose: () -> Unit
) {
    val strings = LocalAppStrings.current
    val menu = strings.menu

    SubPanelContainer(
        title = menu.btnAbout,
        icon = Icons.Filled.Shield,
        testTag = "menu_about_panel",
        onClose = onClose
    ) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FalconMilitaryCrest(modifier = Modifier.size(34.dp))
                    Column {
                        Text(
                            text = menu.gameTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color(0xFFF4F6F1)
                        )
                        Text(
                            text = menu.aboutTagline,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = DesertGold
                        )
                    }
                }
            }

            item {
                Surface(
                    color = Color(0x70121A17),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, TacticalBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(menu.aboutStudioLabel, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary)
                            Text(menu.aboutStudioValue, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = DesertGold)
                        }
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(menu.aboutVersionLabel, style = MaterialTheme.typography.labelSmall, color = TacticalTextSecondary)
                            Text(menu.aboutVersionValue, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = TacticalCyan)
                        }
                    }
                }
            }

            item {
                Text(
                    text = menu.aboutDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = TacticalTextPrimary
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        menu.aboutFeature1,
                        menu.aboutFeature2,
                        menu.aboutFeature3,
                        menu.aboutFeature4
                    ).forEach { feat ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(TacticalOlive)
                            )
                            Text(
                                text = feat,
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

@Composable
private fun MenuConfirmationPanel(
    title: String,
    body: String,
    confirmLabel: String,
    cancelLabel: String,
    isDestructive: Boolean,
    confirmTag: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    SubPanelContainer(
        title = title,
        icon = if (isDestructive) Icons.AutoMirrored.Filled.ExitToApp else Icons.Filled.RestartAlt,
        testTag = "menu_confirmation_panel",
        onClose = onCancel,
        fillHeight = false
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = TacticalTextPrimary
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = Color(0x70121A17),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, TacticalBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onCancel)
                        .testTag("menu_confirm_cancel")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = cancelLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = TacticalTextPrimary
                        )
                    }
                }
                val accent = if (isDestructive) TacticalAlert else DesertGold
                Surface(
                    color = accent,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, accent),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onConfirm)
                        .testTag(confirmTag)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = confirmLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDestructive) Color.White else Color(0xFF121714)
                        )
                    }
                }
            }
        }
    }
}
