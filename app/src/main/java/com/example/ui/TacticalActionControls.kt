package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Chair
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.InteractionPrompt
import com.example.engine.InteractionType
import com.example.engine.PlayerPosture
import com.example.ui.theme.DesertGold
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalOlive
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalSurfaceElevated
import com.example.ui.theme.TacticalTextPrimary
import com.example.ui.theme.TacticalTextSecondary

/**
 * Ergonomic right-side landscape mobile action cluster positioned cleanly beside the minimap.
 * All buttons enforce >= 48.dp touch targets (50.dp circular controls) with clear active states.
 */
@Composable
fun RightHandActionCluster(
    posture: PlayerPosture,
    isSprinting: Boolean,
    isWeaponEquipped: Boolean,
    onJump: () -> Unit,
    onToggleCrouch: () -> Unit,
    onToggleSit: () -> Unit,
    onToggleWeapon: () -> Unit,
    onToggleSprint: () -> Unit,
    onSalute: () -> Unit = {},
    modifier: Modifier = Modifier,
    hudLayout: com.example.engine.HudCustomLayout = com.example.engine.HudCustomLayout.DEFAULT
) {
    val strings = LocalAppStrings.current
    val spacing = hudLayout.buttonSpacingDp.dp
    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(spacing),
        modifier = modifier
    ) {
        // Upper row: Weapon Equip/Stow, Sit/Stand, Crouch/Stand
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val wpnCfg = hudLayout.configFor(com.example.engine.HudButtonAction.WEAPON)
            val sitCfg = hudLayout.configFor(com.example.engine.HudButtonAction.SIT)
            val crhCfg = hudLayout.configFor(com.example.engine.HudButtonAction.CROUCH)
            TacticalCircleAction(
                icon = Icons.Filled.Shield,
                label = if (isWeaponEquipped) strings.btnStow else strings.btnEquip,
                contentDescription = strings.cdWeaponToggle,
                isActive = isWeaponEquipped,
                activeColor = TacticalCyan,
                testTag = "weapon_toggle_button",
                sizeScale = wpnCfg.scale,
                alpha = wpnCfg.alpha,
                onClick = onToggleWeapon
            )
            TacticalCircleAction(
                icon = Icons.Filled.Chair,
                label = if (posture == PlayerPosture.SITTING) strings.btnStand else strings.btnSit,
                contentDescription = strings.cdSit,
                isActive = posture == PlayerPosture.SITTING,
                activeColor = TacticalOlive,
                testTag = "sit_toggle_button",
                sizeScale = sitCfg.scale,
                alpha = sitCfg.alpha,
                onClick = onToggleSit
            )
            TacticalCircleAction(
                icon = Icons.Filled.KeyboardDoubleArrowDown,
                label = strings.btnCrouch,
                contentDescription = strings.cdCrouch,
                isActive = posture == PlayerPosture.CROUCHING,
                activeColor = TacticalOlive,
                testTag = "crouch_toggle_button",
                sizeScale = crhCfg.scale,
                alpha = crhCfg.alpha,
                onClick = onToggleCrouch
            )
        }

        // Lower row: Salute Action + Sprint Toggle + Primary Jump Action
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val salCfg = hudLayout.configFor(com.example.engine.HudButtonAction.SALUTE)
            val sprCfg = hudLayout.configFor(com.example.engine.HudButtonAction.SPRINT)
            val jmpCfg = hudLayout.configFor(com.example.engine.HudButtonAction.JUMP)
            TacticalCircleAction(
                icon = Icons.Filled.MilitaryTech,
                label = strings.u11.btnSalute,
                contentDescription = strings.u11.cdSalute,
                isActive = false,
                activeColor = DesertGold,
                testTag = "salute_action_button",
                sizeScale = salCfg.scale,
                alpha = salCfg.alpha,
                onClick = onSalute
            )
            TacticalCircleAction(
                icon = Icons.AutoMirrored.Filled.DirectionsRun,
                label = if (isSprinting) strings.btnRun else strings.btnWalk,
                contentDescription = strings.cdSprint,
                isActive = isSprinting,
                activeColor = DesertGold,
                testTag = "sprint_toggle_button",
                sizeScale = sprCfg.scale,
                alpha = sprCfg.alpha,
                onClick = onToggleSprint
            )
            TacticalCircleAction(
                icon = Icons.Filled.ArrowUpward,
                label = strings.btnJump,
                contentDescription = strings.cdJump,
                isActive = false,
                activeColor = DesertGold,
                testTag = "jump_action_button",
                sizeScale = jmpCfg.scale,
                alpha = jmpCfg.alpha,
                onClick = onJump,
                emphasizedBorder = true
            )
        }
    }
}

/**
 * Phase 03 + Update 13 Personal Weapon Controls (Aim, Reload, Hold-to-Fire, Fictional Ammo Readout).
 * Displayed cleanly above/beside the action cluster ONLY when the weapon is equipped on foot.
 */
@Composable
fun WeaponGameplayCluster(
    ammoInMag: Int,
    ammoReserve: Int,
    isAiming: Boolean,
    isReloading: Boolean,
    onFireHeld: (Boolean) -> Unit,
    onToggleAim: () -> Unit,
    onReload: () -> Unit,
    modifier: Modifier = Modifier,
    hudLayout: com.example.engine.HudCustomLayout = com.example.engine.HudCustomLayout.DEFAULT
) {
    val strings = LocalAppStrings.current
    var firePressed by remember { mutableStateOf(false) }
    val relCfg = hudLayout.configFor(com.example.engine.HudButtonAction.RELOAD)
    val aimCfg = hudLayout.configFor(com.example.engine.HudButtonAction.AIM)
    val fireCfg = hudLayout.configFor(com.example.engine.HudButtonAction.FIRE)
    val fireSizeDp = fireCfg.effectiveHitboxDp(56f).dp

    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
    ) {
        // Compact fictional ammo counter badge
        CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
            Surface(
                color = Color(0xE0111916),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.2.dp, if (isReloading) DesertGold else TacticalCyan.copy(alpha = 0.85f)),
                modifier = Modifier.testTag("weapon_ammo_badge")
            ) {
                Text(
                    text = if (isReloading) strings.reloadingStatus else "${strings.ammoPrefix} $ammoInMag / $ammoReserve",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isReloading) DesertGold else TacticalCyan,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(hudLayout.buttonSpacingDp.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TacticalCircleAction(
                icon = Icons.Filled.Refresh,
                label = strings.btnReloadShort,
                contentDescription = strings.cdReload,
                isActive = isReloading,
                activeColor = DesertGold,
                testTag = "weapon_reload_button",
                sizeScale = relCfg.scale,
                alpha = relCfg.alpha,
                onClick = onReload
            )
            TacticalCircleAction(
                icon = Icons.Filled.CenterFocusStrong,
                label = strings.btnAim,
                contentDescription = strings.cdAim,
                isActive = isAiming,
                activeColor = TacticalCyan,
                testTag = "weapon_aim_button",
                sizeScale = aimCfg.scale,
                alpha = aimCfg.alpha,
                onClick = onToggleAim
            )
            // Press-and-hold primary FIRE button (hitbox scales 1-to-1 with visual size)
            Surface(
                color = if (firePressed) Color(0xFFFF6D3A) else Color(0xDDCA3C24).copy(alpha = fireCfg.alpha),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.8.dp, if (firePressed) Color.White else Color(0xFFFFC1A1)),
                shadowElevation = if (firePressed) 2.dp else 5.dp,
                modifier = Modifier
                    .size(fireSizeDp)
                    .testTag("weapon_fire_button")
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            firePressed = true
                            onFireHeld(true)
                            waitForUpOrCancellation()
                            firePressed = false
                            onFireHeld(false)
                        }
                    }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.GpsFixed,
                        contentDescription = strings.cdFire,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = strings.btnFire,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

/**
 * Clean tactical aiming reticle displayed in the screen center when weapon is equipped.
 */
@Composable
fun TacticalAimReticle(
    isAiming: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(34.dp)) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val gap = if (isAiming) 4.dp.toPx() else 7.dp.toPx()
        val len = if (isAiming) 7.dp.toPx() else 5.dp.toPx()
        val col = if (isAiming) TacticalCyan else DesertGold.copy(alpha = 0.85f)
        val stroke = 1.6.dp.toPx()
        drawLine(col, Offset(cx - gap - len, cy), Offset(cx - gap, cy), stroke)
        drawLine(col, Offset(cx + gap, cy), Offset(cx + gap + len, cy), stroke)
        drawLine(col, Offset(cx, cy - gap - len), Offset(cx, cy - gap), stroke)
        drawLine(col, Offset(cx, cy + gap), Offset(cx, cy + gap + len), stroke)
        drawCircle(col, radius = 1.6.dp.toPx(), center = Offset(cx, cy))
    }
}

@Composable
private fun TacticalCircleAction(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    isActive: Boolean,
    activeColor: Color,
    testTag: String,
    onClick: () -> Unit,
    emphasizedBorder: Boolean = false,
    enabled: Boolean = true,
    sizeScale: Float = 1.0f,
    alpha: Float = 0.94f
) {
    val sizeDp = (52f * sizeScale.coerceIn(0.78f, 1.45f)).coerceAtLeast(48f).dp
    val bgColor = when {
        !enabled -> Color(0x88161C1A)
        isActive -> activeColor.copy(alpha = alpha)
        else -> Color(0xDD111A17).copy(alpha = alpha)
    }
    val borderColor = when {
        !enabled -> TacticalBorder.copy(alpha = 0.45f)
        isActive -> Color.White.copy(alpha = 0.85f)
        emphasizedBorder -> DesertGold.copy(alpha = 0.92f)
        else -> Color(0xCC8BA095)
    }
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (isActive || emphasizedBorder) 1.6.dp else 1.2.dp,
            color = borderColor
        ),
        shadowElevation = if (isActive) 5.dp else 3.dp,
        modifier = Modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize().padding(2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = when {
                    !enabled -> TacticalTextSecondary.copy(alpha = 0.45f)
                    isActive -> Color(0xFF0E1512)
                    emphasizedBorder -> DesertGold
                    else -> Color(0xFFF2F6F3)
                },
                modifier = Modifier.size((19f * sizeScale.coerceIn(0.85f, 1.25f)).dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                color = when {
                    !enabled -> TacticalTextSecondary.copy(alpha = 0.45f)
                    isActive -> Color(0xFF0E1512)
                    else -> Color(0xFFD5DFD9)
                }
            )
        }
    }
}

/**
 * Unified context-sensitive interaction pill shown cleanly above the bottom hint bar whenever
 * the player approaches a door, drivable vehicle, Radar/Missile console, maintenance bay, or soldier.
 */
@Composable
fun ContextInteractionPill(
    prompt: InteractionPrompt?,
    onInteract: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    AnimatedVisibility(
        visible = prompt != null,
        enter = fadeIn() + scaleIn(initialScale = 0.92f),
        exit = fadeOut() + scaleOut(targetScale = 0.92f),
        modifier = modifier
    ) {
        if (prompt != null) {
            val icon = when (prompt.type) {
                InteractionType.DOOR -> Icons.Filled.MeetingRoom
                InteractionType.VEHICLE_ENTER -> Icons.Filled.DirectionsCar
                InteractionType.RADAR_CONSOLE -> Icons.Filled.Radar
                InteractionType.MISSILE_CONSOLE -> Icons.Filled.RocketLaunch
                InteractionType.MAINTENANCE_BAY -> Icons.Filled.Build
                InteractionType.NPC_GREET -> Icons.Filled.RecordVoiceOver
                InteractionType.COMMAND_MEETING -> Icons.Filled.Chair
            }
            val bgColor = when (prompt.type) {
                InteractionType.RADAR_CONSOLE -> TacticalCyan
                InteractionType.MISSILE_CONSOLE -> Color(0xFFFF8C42)
                InteractionType.VEHICLE_ENTER -> Color(0xFF8CD168)
                InteractionType.COMMAND_MEETING -> DesertGold
                else -> DesertGold
            }
            CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
                Surface(
                    color = bgColor,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.72f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(onClick = onInteract)
                        .testTag("context_interact_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 18.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = strings.cdInteract,
                            tint = Color(0xFF121714),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = strings.translateInteractionPrompt(prompt),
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

/**
 * Subtle military salute & greeting banner displayed at top-center when a soldier renders a salute.
 */
@Composable
fun SaluteNotificationBanner(
    message: String?,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn() + scaleIn(initialScale = 0.95f),
        exit = fadeOut() + scaleOut(targetScale = 0.95f),
        modifier = modifier
    ) {
        if (!message.isNullOrBlank()) {
            CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
                Surface(
                    color = TacticalSurfaceElevated.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DesertGold.copy(alpha = 0.75f)),
                    modifier = Modifier.testTag("salute_notification_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MilitaryTech,
                            contentDescription = null,
                            tint = DesertGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = strings.translateSaluteBanner(message),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TacticalTextPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

