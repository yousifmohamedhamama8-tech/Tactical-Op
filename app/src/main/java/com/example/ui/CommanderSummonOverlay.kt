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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.automirrored.filled.Undo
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.SimulationSnapshot
import com.example.world.UnitBarracksRegistry
import com.example.ui.theme.DesertGold
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalOlive
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalSurfaceElevated
import com.example.ui.theme.TacticalTextPrimary
import com.example.ui.theme.TacticalTextSecondary
import com.example.world.BaseUnitId
import com.example.world.UnitSummonStatus
import com.example.world.UnitSummonSummary

/**
 * Update 11 Part 1: Compact, clear non-intrusive HUD countdown banner shown ONLY when
 * summoned units are waiting on the Parade Ground while the commander is away from the Parade Ground.
 * Counts down 3 real minutes (03:00 -> 00:00) and disappears immediately if the commander returns.
 */
@Composable
fun AutoDismissCountdownBanner(
    remainingSec: Int,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val safeSec = remainingSec.coerceAtLeast(0)
    val mins = safeSec / 60
    val secs = safeSec % 60
    val formatted = "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
    val urgent = safeSec <= 30

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        Surface(
            color = if (urgent) Color(0xE63D1712) else TacticalSurfaceElevated.copy(alpha = 0.92f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.2.dp, if (urgent) Color(0xFFFF6E4A) else DesertGold),
            modifier = modifier.testTag("auto_dismiss_countdown_banner")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Timer,
                    contentDescription = null,
                    tint = if (urgent) Color(0xFFFF7A52) else DesertGold,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${strings.u11.autoDismissBannerPrefix}: $formatted",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (urgent) Color(0xFFFFB299) else DesertGold
                )
                Text(
                    text = "• ${strings.u11.autoDismissReturnHint}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TacticalTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Update 11 Part 1: Dedicated Commander Unit Summoning & Dismissal Panel (Landscape-only).
 * Supports summoning 1 unit, multiple selected units, or ALL 9 units simultaneously,
 * inspecting live per-unit assembly status, and dismissing selected units or all units.
 */
@Composable
fun CommanderSummonPanel(
    snapshot: SimulationSnapshot,
    onSummonSelected: (Set<BaseUnitId>) -> Unit,
    onSummonAll: () -> Unit,
    onDismissSelected: (Set<BaseUnitId>) -> Unit,
    onDismissAll: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    BackHandler(onBack = onClose)

    var selectedUnits by remember { mutableStateOf(setOf<BaseUnitId>()) }

    val summaryMap = remember(snapshot.unitSummonSummaries) {
        snapshot.unitSummonSummaries.associateBy { it.unit }
    }
    val orderedSummaries = remember(summaryMap) {
        UnitBarracksRegistry.eightUnitParadeOrder().map { unit ->
            summaryMap[unit] ?: UnitSummonSummary(unit, UnitSummonStatus.IDLE, 0, 0)
        }
    }
    val activeUnitCount = remember(orderedSummaries) {
        orderedSummaries.count {
            it.status == UnitSummonStatus.ORDERED ||
                it.status == UnitSummonStatus.FORMING ||
                it.status == UnitSummonStatus.IN_FORMATION
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0x99060A08))
                .padding(horizontal = 18.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = TacticalSurfaceElevated.copy(alpha = 0.97f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, DesertGold.copy(alpha = 0.85f)),
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .fillMaxHeight(0.92f)
                    .testTag("commander_summon_panel")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                ) {
                    // Header
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                color = DesertGold.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, DesertGold.copy(alpha = 0.6f))
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Groups,
                                    contentDescription = null,
                                    tint = DesertGold,
                                    modifier = Modifier.padding(8.dp).size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = strings.u11.summonPanelTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = DesertGold
                                )
                                Text(
                                    text = strings.u11.summonPanelSubtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TacticalTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (snapshot.isAutoDismissRunning && snapshot.autoDismissCountdownSec > 0) {
                            val mins = snapshot.autoDismissCountdownSec / 60
                            val secs = snapshot.autoDismissCountdownSec % 60
                            Surface(
                                color = Color(0x44D65E45),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, Color(0xFFFF7A52))
                            ) {
                                Text(
                                    text = "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFFFFB299),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }

                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("close_summon_panel_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = strings.cdClose,
                                tint = TacticalTextPrimary
                            )
                        }
                    }

                    HorizontalDivider(color = TacticalBorder)

                    // 5-Column x 2-Row Landscape Grid of all 10 Exact Base Units:
                    // Row 1 = 5 Primary Military Teams (#1..#5, 21 each) | Row 2 = 5 Support Units (#6..#10, 11 each)
                    val isArabic = strings.language == AppLanguage.ARABIC
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(5),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        items(orderedSummaries, key = { it.unit.name }) { summary ->
                            val isSelected = summary.unit in selectedUnits
                            val badgeColor = Color(summary.unit.badgeColorArgb)
                            val statusColor = when (summary.status) {
                                UnitSummonStatus.IN_FORMATION -> Color(0xFF6BE38D)
                                UnitSummonStatus.FORMING, UnitSummonStatus.ORDERED -> DesertGold
                                UnitSummonStatus.DISMISSING -> TacticalCyan
                                UnitSummonStatus.IDLE -> TacticalTextSecondary
                            }
                            val tierLabel = if (summary.unit.isPrimaryTeam) {
                                if (isArabic) "فريق رئيسي" else "PRIMARY"
                            } else {
                                if (isArabic) "وحدة دعم" else "SUPPORT"
                            }

                            Surface(
                                color = if (isSelected) badgeColor.copy(alpha = 0.24f) else TacticalSurface.copy(alpha = 0.86f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 1.6.dp else 1.dp,
                                    color = if (isSelected) badgeColor else TacticalBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(82.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedUnits = if (isSelected) {
                                            selectedUnits - summary.unit
                                        } else {
                                            selectedUnits + summary.unit
                                        }
                                    }
                                    .testTag("summon_unit_card_${summary.unit.code.lowercase()}")
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 8.dp, vertical = 7.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(badgeColor)
                                            )
                                            Text(
                                                text = "#${summary.unit.paradePositionNumber} $tierLabel",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                fontWeight = FontWeight.Bold,
                                                color = badgeColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                            contentDescription = null,
                                            tint = if (isSelected) badgeColor else TacticalTextSecondary.copy(alpha = 0.6f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    Text(
                                        text = strings.unitLabel(summary.unit),
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = TacticalTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Surface(
                                            color = statusColor.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(6.dp),
                                            border = BorderStroke(0.8.dp, statusColor.copy(alpha = 0.6f))
                                        ) {
                                            Text(
                                                text = strings.translateUnitStatus(summary.status),
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                fontWeight = FontWeight.Bold,
                                                color = statusColor,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                        Text(
                                            text = "${summary.arrivedCount}/${summary.totalMembers}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            fontWeight = FontWeight.Bold,
                                            color = TacticalTextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = TacticalBorder)

                    // Bottom Command Action Bar (All >= 48.dp height)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val hasSelection = selectedUnits.isNotEmpty()
                        SummonCommandActionButton(
                            label = if (hasSelection) "${strings.u11.btnSummonSelected} (${selectedUnits.size})" else strings.u11.btnSummonSelected,
                            icon = Icons.Filled.Campaign,
                            accent = DesertGold,
                            filled = hasSelection,
                            enabled = hasSelection,
                            testTag = "btn_summon_selected",
                            onClick = {
                                onSummonSelected(selectedUnits)
                                selectedUnits = emptySet()
                            },
                            modifier = Modifier.weight(1.1f)
                        )
                        SummonCommandActionButton(
                            label = strings.u11.btnSummonAll,
                            icon = Icons.Filled.Groups,
                            accent = TacticalOlive,
                            filled = true,
                            enabled = true,
                            testTag = "btn_summon_all_units",
                            onClick = {
                                onSummonAll()
                                selectedUnits = emptySet()
                            },
                            modifier = Modifier.weight(1.1f)
                        )
                        SummonCommandActionButton(
                            label = strings.u11.btnDismissSelected,
                            icon = Icons.AutoMirrored.Filled.Undo,
                            accent = TacticalCyan,
                            filled = false,
                            enabled = hasSelection,
                            testTag = "btn_dismiss_selected",
                            onClick = {
                                onDismissSelected(selectedUnits)
                                selectedUnits = emptySet()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        SummonCommandActionButton(
                            label = if (activeUnitCount > 0) "${strings.u11.btnDismissAll} ($activeUnitCount)" else strings.u11.btnDismissAll,
                            icon = Icons.Filled.Close,
                            accent = Color(0xFFFF7A52),
                            filled = false,
                            enabled = activeUnitCount > 0,
                            testTag = "btn_dismiss_all_units",
                            onClick = {
                                onDismissAll()
                                selectedUnits = emptySet()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummonCommandActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    filled: Boolean,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = when {
        !enabled -> Color(0x33141A17)
        filled -> accent
        else -> accent.copy(alpha = 0.16f)
    }
    val border = if (enabled) accent.copy(alpha = 0.85f) else TacticalBorder.copy(alpha = 0.45f)
    val contentColor = when {
        !enabled -> TacticalTextSecondary.copy(alpha = 0.45f)
        filled -> Color(0xFF0E1410)
        else -> accent
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.2.dp, border),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
