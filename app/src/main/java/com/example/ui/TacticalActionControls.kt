package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Chair
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.InteractionPrompt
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
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        // Upper row: Weapon Prop Equip/Stow, Sit/Stand, Crouch/Stand
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TacticalCircleAction(
                icon = Icons.Filled.Shield,
                label = stringResource(if (isWeaponEquipped) R.string.btn_stow else R.string.btn_equip),
                contentDescription = stringResource(R.string.cd_weapon_toggle),
                isActive = isWeaponEquipped,
                activeColor = TacticalCyan,
                testTag = "weapon_toggle_button",
                onClick = onToggleWeapon
            )
            TacticalCircleAction(
                icon = Icons.Filled.Chair,
                label = stringResource(if (posture == PlayerPosture.SITTING) R.string.btn_stand else R.string.btn_sit),
                contentDescription = stringResource(R.string.cd_sit_toggle),
                isActive = posture == PlayerPosture.SITTING,
                activeColor = TacticalOlive,
                testTag = "sit_toggle_button",
                onClick = onToggleSit
            )
            TacticalCircleAction(
                icon = Icons.Filled.KeyboardDoubleArrowDown,
                label = stringResource(R.string.btn_crouch),
                contentDescription = stringResource(R.string.cd_crouch_toggle),
                isActive = posture == PlayerPosture.CROUCHING,
                activeColor = TacticalOlive,
                testTag = "crouch_toggle_button",
                onClick = onToggleCrouch
            )
        }

        // Lower row: Sprint Toggle + Primary Jump Action
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TacticalCircleAction(
                icon = Icons.Filled.DirectionsRun,
                label = if (isSprinting) "RUN" else "WALK",
                contentDescription = stringResource(R.string.cd_sprint_toggle),
                isActive = isSprinting,
                activeColor = DesertGold,
                testTag = "sprint_toggle_button",
                onClick = onToggleSprint
            )
            TacticalCircleAction(
                icon = Icons.Filled.ArrowUpward,
                label = stringResource(R.string.btn_jump),
                contentDescription = stringResource(R.string.cd_jump_button),
                isActive = false,
                activeColor = DesertGold,
                testTag = "jump_action_button",
                onClick = onJump,
                emphasizedBorder = true
            )
        }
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
    emphasizedBorder: Boolean = false
) {
    Surface(
        color = if (isActive) activeColor else TacticalSurface,
        shape = CircleShape,
        border = BorderStroke(
            width = if (isActive || emphasizedBorder) 1.5.dp else 1.dp,
            color = if (isActive) activeColor else if (emphasizedBorder) DesertGold.copy(alpha = 0.8f) else TacticalBorder
        ),
        modifier = Modifier
            .size(50.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (isActive) Color(0xFF121714) else TacticalTextPrimary,
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                color = if (isActive) Color(0xFF121714) else TacticalTextSecondary
            )
        }
    }
}

/**
 * Context-sensitive interaction pill shown cleanly above the bottom hint bar whenever
 * the player approaches an enterable building door or a gate leader / guard soldier.
 */
@Composable
fun ContextInteractionPill(
    prompt: InteractionPrompt?,
    onInteract: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = prompt != null,
        enter = fadeIn() + scaleIn(initialScale = 0.92f),
        exit = fadeOut() + scaleOut(targetScale = 0.92f),
        modifier = modifier
    ) {
        if (prompt != null) {
            Surface(
                color = DesertGold,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.5.dp, Color(0xFFFFE4A8)),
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
                        imageVector = if (prompt.isDoor) Icons.Filled.MeetingRoom else Icons.Filled.RecordVoiceOver,
                        contentDescription = stringResource(R.string.cd_interact_button),
                        tint = Color(0xFF121714),
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = prompt.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF121714)
                    )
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
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn() + scaleIn(initialScale = 0.95f),
        exit = fadeOut() + scaleOut(targetScale = 0.95f),
        modifier = modifier
    ) {
        if (!message.isNullOrBlank()) {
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
                        text = message,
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
