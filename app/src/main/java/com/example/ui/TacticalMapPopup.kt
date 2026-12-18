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
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.world.SectorZoneInfo
import com.example.world.UnitSummonStatus
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class MapBuildingFootprint(
    val x: Float,
    val z: Float,
    val w: Float,
    val d: Float,
    val color: Color,
    val tag: String
)

/**
 * Update 11 Part 2: Enlarged, animated, zoomable & pannable Tactical Pop-Up Military Base Map.
 * Displays all core buildings, roads, Parade Ground, Airfield Expansion (Runway 09/27, Control Tower, Hangar),
 * Weapons Factory, Missile Production, Missile Storage, Radio Tower, live player arrow, and summoned units.
 * Closing returns seamlessly to gameplay without resetting player camera or movement.
 */
@Composable
fun TacticalMapPopup(
    snapshot: SimulationSnapshot,
    onSelectSector: (SectorZoneInfo) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    BackHandler(onBack = onClose)

    var zoom by remember { mutableFloatStateOf(1.0f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    val inf = rememberInfiniteTransition(label = "tacticalMapAnim")
    val radarSweep by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "radarSweep"
    )
    val pulse by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Reverse),
        label = "playerPulse"
    )

    val buildings = remember {
        listOf(
            // Core Base Buildings
            MapBuildingFootprint(0f, -23f, 26f, 16f, Color(0xFFD8B064), "HQ"),
            MapBuildingFootprint(0f, 34f, 44f, 34f, Color(0xFF47574B), "PARADE"),
            MapBuildingFootprint(0f, 16f, 12f, 5f, Color(0xFFE5C068), "STAND"),
            MapBuildingFootprint(-74f, 28f, 18f, 12f, Color(0xFF7B9B76), "B1"),
            MapBuildingFootprint(-48f, 28f, 18f, 12f, Color(0xFF7B9B76), "B2"),
            MapBuildingFootprint(-74f, 52f, 18f, 12f, Color(0xFF7B9B76), "B3"),
            MapBuildingFootprint(-48f, 52f, 18f, 12f, Color(0xFF7B9B76), "B4"),
            MapBuildingFootprint(62f, 42f, 26f, 18f, Color(0xFF6B8CB8), "GARAGE"),
            MapBuildingFootprint(96f, 42f, 22f, 18f, Color(0xFF6B8CB8), "POOL"),
            MapBuildingFootprint(-64f, -34f, 22f, 16f, Color(0xFF52B49F), "MED"),
            MapBuildingFootprint(-92f, -34f, 20f, 15f, Color(0xFFD49A52), "MESS"),
            MapBuildingFootprint(-74f, -66f, 26f, 16f, Color(0xFF8FB06E), "SUPPLY"),
            MapBuildingFootprint(76f, -24f, 26f, 18f, Color(0xFF4CA8B8), "RADAR"),
            MapBuildingFootprint(88f, -69f, 24f, 14f, Color(0xFFD65E45), "PADS A/B"),
            MapBuildingFootprint(48f, -70f, 18f, 14f, Color(0xFFD65E45), "MSL CMD"),
            MapBuildingFootprint(64f, 84f, 30f, 18f, Color(0xFF6FA35A), "TRAIN"),
            MapBuildingFootprint(0f, 114f, 24f, 8f, Color(0xFFD9A652), "GATE"),
            // Part 3: Industrial, Comms & Airfield Expansion
            MapBuildingFootprint(-22f, -82f, 24f, 18f, Color(0xFFE09142), "WEAPONS"),
            MapBuildingFootprint(12f, -70f, 26f, 20f, Color(0xFFE07642), "MSL PROD"),
            MapBuildingFootprint(12f, -99f, 26f, 16f, Color(0xFFC95A42), "MSL STOR"),
            MapBuildingFootprint(-32f, -28f, 6f, 6f, Color(0xFFFF6D4A), "RADIO"),
            MapBuildingFootprint(208f, -34f, 112f, 20f, Color(0xFF3E4C59), "RWY 09/27"),
            MapBuildingFootprint(156f, -14f, 10f, 10f, Color(0xFF56A8E8), "ATC"),
            MapBuildingFootprint(246f, 8f, 24f, 22f, Color(0xFF5694D6), "HANGAR"),
            MapBuildingFootprint(184f, 16f, 22f, 22f, Color(0xFF4F82B8), "HELIPAD"),
            // Update 14: Base Mosque (West Annex) & Dedicated Logistics Complex (East Expansion)
            MapBuildingFootprint(-168f, 18f, 18f, 16f, Color(0xFFE6C86E), "MOSQUE"),
            MapBuildingFootprint(168f, 88f, 26f, 18f, Color(0xFFE59A38), "SUP WH"),
            MapBuildingFootprint(204f, 112f, 26f, 18f, Color(0xFFD97236), "MIL WH")
        )
    }

    val activeSummonedCount = remember(snapshot.unitSummonSummaries) {
        snapshot.unitSummonSummaries.count {
            it.status == UnitSummonStatus.FORMING || it.status == UnitSummonStatus.IN_FORMATION || it.status == UnitSummonStatus.ORDERED
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xA6050907))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = TacticalSurfaceElevated.copy(alpha = 0.97f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, TacticalCyan.copy(alpha = 0.8f)),
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .fillMaxHeight(0.94f)
                    .testTag("tactical_popup_map")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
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
                            Icon(
                                imageVector = Icons.Filled.Map,
                                contentDescription = null,
                                tint = TacticalCyan,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = strings.u11.mapTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = DesertGold
                                )
                                Text(
                                    text = strings.u11.mapSubtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TacticalTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Zoom & Reset Controls (>= 48.dp touch targets)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MapToolIconButton(
                                icon = Icons.Filled.Remove,
                                contentDescription = strings.u11.mapZoomOut,
                                testTag = "map_zoom_out_btn",
                                onClick = { zoom = (zoom - 0.30f).coerceIn(0.85f, 2.6f) }
                            )
                            Surface(
                                color = TacticalSurface,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, TacticalBorder)
                            ) {
                                Text(
                                    text = "${(zoom * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TacticalCyan,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                )
                            }
                            MapToolIconButton(
                                icon = Icons.Filled.Add,
                                contentDescription = strings.u11.mapZoomIn,
                                testTag = "map_zoom_in_btn",
                                onClick = { zoom = (zoom + 0.30f).coerceIn(0.85f, 2.6f) }
                            )
                            MapToolIconButton(
                                icon = Icons.Filled.CenterFocusStrong,
                                contentDescription = strings.u11.mapResetView,
                                testTag = "map_reset_view_btn",
                                onClick = {
                                    zoom = 1.0f
                                    panX = 0f
                                    panY = 0f
                                }
                            )
                            IconButton(
                                onClick = onClose,
                                modifier = Modifier.testTag("close_popup_map_button")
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

                    // Main Content: Interactive Map Canvas (Left 72%) + Sector Directory & Legend (Right 28%)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        // Zoomable & Pannable Tactical Canvas
                        Surface(
                            color = Color(0xFF0A120E),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, TacticalBorder),
                            modifier = Modifier
                                .weight(0.72f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(12.dp))
                                .pointerInput(Unit) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        panX = (panX + dragAmount.x).coerceIn(-260f, 260f)
                                        panY = (panY + dragAmount.y).coerceIn(-180f, 180f)
                                    }
                                }
                                .testTag("tactical_map_canvas")
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    // Update 14 Expanded World bounds: X in [-440..+440] (880m), Z in [-320..+590] (910m)
                                    val worldMinX = -440f
                                    val worldSpanX = 880f
                                    val worldMinZ = -320f
                                    val worldSpanZ = 910f

                                    val baseScale = minOf(size.width / worldSpanX, size.height / worldSpanZ) * 0.94f
                                    val scale = baseScale * zoom
                                    val originX = size.width * 0.5f + panX - (worldMinX + worldSpanX * 0.5f) * scale
                                    val originY = size.height * 0.5f + panY - (worldMinZ + worldSpanZ * 0.5f) * scale

                                    fun toScreen(wx: Float, wz: Float): Offset =
                                        Offset(originX + wx * scale, originY + wz * scale)

                                    // Tactical grid lines
                                    val gridColor = Color(0x2246C8C8)
                                    var gx = -400f
                                    while (gx <= 440f) {
                                        drawLine(gridColor, toScreen(gx, -320f), toScreen(gx, 590f), strokeWidth = 1f)
                                        gx += 80f
                                    }
                                    var gz = -320f
                                    while (gz <= 590f) {
                                        drawLine(gridColor, toScreen(-440f, gz), toScreen(440f, gz), strokeWidth = 1f)
                                        gz += 80f
                                    }

                                    // Expanded Update 14 Military Base Perimeter (West Annex -204 to East Airfield/Logistics +280)
                                    val pTL = toScreen(-204f, -120f)
                                    val pBR = toScreen(280f, 146f)
                                    drawRect(
                                        color = Color(0xFF1A2821),
                                        topLeft = pTL,
                                        size = Size(pBR.x - pTL.x, pBR.y - pTL.y)
                                    )
                                    drawRect(
                                        color = DesertGold.copy(alpha = 0.55f),
                                        topLeft = pTL,
                                        size = Size(pBR.x - pTL.x, pBR.y - pTL.y),
                                        style = Stroke(width = 1.6f)
                                    )

                                    // Al-Manara Outside City (5 Connected Districts)
                                    for (d in com.example.world.WorldExpansionTownsBuilder.CITY_DISTRICTS) {
                                        val dc = when (d.kind) {
                                            com.example.world.OutsideCityDistrictKind.RESIDENTIAL -> Color(0x5578B486)
                                            com.example.world.OutsideCityDistrictKind.COMMERCIAL -> Color(0x55E0B45A)
                                            com.example.world.OutsideCityDistrictKind.INDUSTRIAL -> Color(0x55B08E6B)
                                            com.example.world.OutsideCityDistrictKind.PUBLIC_CIVIC -> Color(0x554BC4A8)
                                            com.example.world.OutsideCityDistrictKind.COUNTRYSIDE_NATURAL -> Color(0x443B8B46)
                                        }
                                        val tl = toScreen(d.minX, d.minZ)
                                        val br = toScreen(d.maxX, d.maxZ)
                                        drawRoundRect(
                                            color = dc,
                                            topLeft = tl,
                                            size = Size((br.x - tl.x).coerceAtLeast(4f), (br.y - tl.y).coerceAtLeast(4f)),
                                            cornerRadius = CornerRadius(4f, 4f)
                                        )
                                    }

                                    // Base & Regional Highway Network
                                    val roadColor = Color(0xFF394942)
                                    drawLine(roadColor, toScreen(0f, -108f), toScreen(0f, 565f), strokeWidth = 5f * zoom)
                                    drawLine(roadColor, toScreen(-200f, 48f), toScreen(270f, 48f), strokeWidth = 4f * zoom)
                                    drawLine(roadColor, toScreen(-130f, -44f), toScreen(148f, -44f), strokeWidth = 3.5f * zoom)
                                    drawLine(roadColor, toScreen(-195f, 255f), toScreen(370f, 255f), strokeWidth = 4.5f * zoom)
                                    drawLine(roadColor, toScreen(-250f, 420f), toScreen(250f, 420f), strokeWidth = 4.5f * zoom)
                                    drawLine(roadColor, toScreen(-212f, -148f), toScreen(-212f, 255f), strokeWidth = 3.5f * zoom)
                                    drawLine(roadColor, toScreen(180f, -120f), toScreen(180f, -275f), strokeWidth = 3.5f * zoom)

                                    // All 5 Connected Towns
                                    for (town in com.example.world.WorldExpansionTownsBuilder.TOWNS) {
                                        val tc = toScreen(town.cx, town.cz)
                                        drawCircle(color = TacticalCyan.copy(alpha = 0.25f), radius = town.radius * scale * 0.72f, center = tc)
                                        drawCircle(color = TacticalCyan, radius = 4.5f * zoom.coerceAtLeast(1f), center = tc)
                                    }

                                    // Buildings & Facilities
                                    buildings.forEach { b ->
                                        val tl = toScreen(b.x - b.w * 0.5f, b.z - b.d * 0.5f)
                                        val rw = (b.w * scale).coerceAtLeast(3f)
                                        val rd = (b.d * scale).coerceAtLeast(3f)
                                        drawRoundRect(
                                            color = b.color.copy(alpha = 0.78f),
                                            topLeft = tl,
                                            size = Size(rw, rd),
                                            cornerRadius = CornerRadius(2f, 2f)
                                        )
                                        drawRoundRect(
                                            color = b.color,
                                            topLeft = tl,
                                            size = Size(rw, rd),
                                            cornerRadius = CornerRadius(2f, 2f),
                                            style = Stroke(width = 1.0f)
                                        )
                                    }

                                    // Animated Radar Sweep centered on Air Defense Sector G (76, -24)
                                    val radarPos = toScreen(76f, -24f)
                                    val radarR = 26f * scale
                                    drawCircle(
                                        color = TacticalCyan.copy(alpha = 0.25f),
                                        radius = radarR,
                                        center = radarPos,
                                        style = Stroke(width = 1.2f)
                                    )
                                    val sweepRad = (radarSweep * PI / 180.0).toFloat()
                                    drawLine(
                                        color = TacticalCyan.copy(alpha = 0.85f),
                                        start = radarPos,
                                        end = Offset(
                                            radarPos.x + cos(sweepRad) * radarR,
                                            radarPos.y + sin(sweepRad) * radarR
                                        ),
                                        strokeWidth = 2f
                                    )

                                    // Summoned unit formation blocks on Parade Ground
                                    if (activeSummonedCount > 0) {
                                        val paradeCenter = toScreen(0f, 36f)
                                        drawCircle(
                                            color = Color(0xFF6BE38D).copy(alpha = 0.22f + 0.22f * pulse),
                                            radius = (15f + 4f * pulse) * scale,
                                            center = paradeCenter
                                        )
                                        drawCircle(
                                            color = Color(0xFF6BE38D),
                                            radius = 12f * scale,
                                            center = paradeCenter,
                                            style = Stroke(width = 1.5f)
                                        )
                                    }

                                    // Pulsing Player Position + Heading Arrow
                                    val pPos = toScreen(snapshot.playerX, snapshot.playerZ)
                                    drawCircle(
                                        color = DesertGold.copy(alpha = 0.20f + 0.28f * pulse),
                                        radius = (11f + 7f * pulse) * zoom,
                                        center = pPos
                                    )
                                    val yawRad = (snapshot.playerYawDeg * PI / 180.0).toFloat()
                                    val fx = sin(yawRad)
                                    val fz = cos(yawRad)
                                    val rx = -fz
                                    val rz = fx
                                    val arrowLen = 11f * zoom.coerceAtLeast(1f)
                                    val arrowPath = Path().apply {
                                        moveTo(pPos.x + fx * arrowLen, pPos.y + fz * arrowLen)
                                        lineTo(pPos.x - fx * arrowLen * 0.6f + rx * arrowLen * 0.55f, pPos.y - fz * arrowLen * 0.6f + rz * arrowLen * 0.55f)
                                        lineTo(pPos.x - fx * arrowLen * 0.6f - rx * arrowLen * 0.55f, pPos.y - fz * arrowLen * 0.6f - rz * arrowLen * 0.55f)
                                        close()
                                    }
                                    drawPath(arrowPath, color = DesertGold)
                                    drawPath(arrowPath, color = Color.White, style = Stroke(width = 1.2f))
                                }

                                // North indicator + Legend strip inside map overlay
                                Surface(
                                    color = TacticalSurface.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, TacticalBorder),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        text = "${strings.minimapNorth} ↑  •  ${snapshot.currentSector.code} ${strings.sectorShortName(snapshot.currentSector.id)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = DesertGold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }

                                Surface(
                                    color = TacticalSurface.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, TacticalBorder),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(8.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        MapLegendDot(DesertGold, strings.u11.mapLegendBuildings)
                                        MapLegendDot(Color(0xFF6BE38D), "${strings.u11.mapLegendUnits} ($activeSummonedCount)")
                                        MapLegendDot(Color(0xFF5694D6), strings.u11.mapLegendAirfield)
                                        MapLegendDot(Color(0xFFE07642), strings.u11.mapLegendIndustrial)
                                    }
                                }
                            }
                        }

                        // Right Directory: All 14 Sectors (Tap to Fast-Deploy)
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .weight(0.28f)
                                .fillMaxHeight()
                        ) {
                            items(BaseSectorsMetadata.SECTORS, key = { it.id }) { sector ->
                                val isCurrent = sector.id == snapshot.currentSector.id
                                Surface(
                                    color = if (isCurrent) DesertGold.copy(alpha = 0.22f) else TacticalSurface.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(9.dp),
                                    border = BorderStroke(1.dp, if (isCurrent) DesertGold else TacticalBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable { onSelectSector(sector) }
                                        .testTag("map_sector_${sector.id}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 10.dp)
                                    ) {
                                        Text(
                                            text = sector.code,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isCurrent) DesertGold else TacticalCyan
                                        )
                                        Text(
                                            text = strings.sectorShortName(sector.id),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = TacticalTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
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
    }
}

@Composable
private fun MapToolIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = TacticalSurface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, TacticalBorder)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = DesertGold,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun MapLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = TacticalTextSecondary
        )
    }
}
