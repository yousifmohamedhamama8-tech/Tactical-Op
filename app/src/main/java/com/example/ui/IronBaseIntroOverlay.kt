package com.example.ui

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.MainMenuCameraRig
import com.example.ui.theme.DesertGold
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.TacticalBorder
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalTextPrimary
import com.example.ui.theme.TacticalTextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class IntroSceneStage(val number: Int) {
    SCENE_1_OPENING(1),
    SCENE_2_STUDIO(2),
    SCENE_3_WORLD_REVEAL(3),
    SCENE_4_TITLE(4),
    SCENE_5_MAIN_MENU(5)
}

data class IntroSceneFrame(
    val sceneNumber: Int,
    val openingBackdropAlpha: Float,
    val openingGraphicsAlpha: Float,
    val studioAlpha: Float,
    val worldRevealAlpha: Float,
    val titleAlpha: Float,
    val progress: Float,
    val stage: IntroSceneStage = IntroSceneStage.entries.first { it.number == sceneNumber },
    val menuHandoffAlpha: Float = if (sceneNumber == 5) 1f else 0f
)

/**
 * Update 13 Part 3 — Strict Non-Overlapping 5-Scene Startup Intro Timeline Evaluator.
 * Guarantees:
 * - ZERO black wait at Frame 0 (t = 0.0s immediately animates tactical radar/scanline opening)
 * - Scene 1 (0.00s..1.45s): Opening visual only (studioAlpha == 0, titleAlpha == 0)
 * - Scene 2 (1.45s..4.30s): FALCON GAMES studio animation finishes cleanly to 0f BEFORE Scene 3 (titleAlpha == 0)
 * - Scene 3 (4.30s..6.40s): Live 3D Military Base Reveal with continuous single camera (studioAlpha == 0, titleAlpha == 0)
 * - Scene 4 (6.40s..9.60s): IRON BASE title presentation fades cleanly to 0f BEFORE Scene 5 (studioAlpha == 0)
 * - Scene 5 (9.60s..10.50s): Seamless handoff into interactive Live 3D Main Menu (zero flash, zero overlap)
 */
object IntroTimelineEvaluator {
    const val SCENE_1_END = 1.45f
    const val SCENE_2_END = 4.30f
    const val SCENE_3_END = 6.40f
    const val SCENE_4_END = 9.60f

    fun evaluate(elapsedSec: Float, totalDurationSec: Float = MainMenuCameraRig.INTRO_DURATION_SEC): IntroSceneFrame {
        val safeTotal = totalDurationSec.coerceAtLeast(1f)
        val t = elapsedSec.coerceIn(0f, safeTotal)
        val prog = (t / safeTotal).coerceIn(0f, 1f)

        val stage = when {
            t < SCENE_1_END -> IntroSceneStage.SCENE_1_OPENING
            t < SCENE_2_END -> IntroSceneStage.SCENE_2_STUDIO
            t < SCENE_3_END -> IntroSceneStage.SCENE_3_WORLD_REVEAL
            t < SCENE_4_END -> IntroSceneStage.SCENE_4_TITLE
            else -> IntroSceneStage.SCENE_5_MAIN_MENU
        }

        // Scene 1 & 2 dark tactical backdrop lifts smoothly right at the start of Scene 3 (4.30s..4.80s)
        val openingBackdropAlpha = when (stage) {
            IntroSceneStage.SCENE_1_OPENING, IntroSceneStage.SCENE_2_STUDIO -> 0.86f
            IntroSceneStage.SCENE_3_WORLD_REVEAL -> (0.86f * (1f - ((t - SCENE_2_END) / 0.50f).coerceIn(0f, 1f))).coerceIn(0f, 0.86f)
            else -> 0f
        }
        val openingGraphicsAlpha = when (stage) {
            IntroSceneStage.SCENE_1_OPENING -> 1.0f
            IntroSceneStage.SCENE_2_STUDIO -> (1f - ((t - 3.80f) / 0.50f).coerceIn(0f, 1f)).coerceIn(0f, 1f)
            else -> 0f
        }

        // Scene 2 ONLY: FALCON GAMES (strictly 0f outside [1.45s .. 4.30s])
        val studioAlpha = if (stage == IntroSceneStage.SCENE_2_STUDIO) {
            val fadeIn = ((t - SCENE_1_END) / 0.45f).coerceIn(0f, 1f)
            val fadeOut = (1f - ((t - 3.80f) / 0.50f)).coerceIn(0f, 1f)
            (fadeIn * fadeOut).coerceIn(0f, 1f)
        } else {
            0f
        }

        // Scene 3..5: Live 3D base clearly revealed (worldRevealAlpha reaches 1.0f by t=4.80s)
        val worldRevealAlpha = (1f - (openingBackdropAlpha / 0.86f)).coerceIn(0f, 1f)

        // Scene 4 ONLY: IRON BASE title (strictly 0f outside [6.40s .. 9.60s])
        val titleAlpha = if (stage == IntroSceneStage.SCENE_4_TITLE) {
            val fadeIn = ((t - SCENE_3_END) / 0.55f).coerceIn(0f, 1f)
            val fadeOut = (1f - ((t - 9.05f) / 0.55f)).coerceIn(0f, 1f)
            (fadeIn * fadeOut).coerceIn(0f, 1f)
        } else {
            0f
        }

        // Scene 5 ONLY: Smooth menu handoff progress
        val menuHandoffAlpha = if (stage == IntroSceneStage.SCENE_5_MAIN_MENU) {
            ((t - SCENE_4_END) / (safeTotal - SCENE_4_END).coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        } else {
            0f
        }

        return IntroSceneFrame(
            sceneNumber = stage.number,
            openingBackdropAlpha = openingBackdropAlpha,
            openingGraphicsAlpha = openingGraphicsAlpha,
            studioAlpha = studioAlpha,
            worldRevealAlpha = worldRevealAlpha,
            titleAlpha = titleAlpha,
            progress = prog,
            stage = stage,
            menuHandoffAlpha = menuHandoffAlpha
        )
    }
}

/**
 * Update 13 Part 3: Strict Non-Overlapping 5-Scene Landscape-Only Startup Presentation over the LIVE 3D Military Base.
 * - Scene 1 (0.00s..1.45s): Immediate animated dark military radar & light-beam opening (zero black wait!)
 * - Scene 2 (1.45s..4.30s): FALCON GAMES metallic wing-shield crest & title reveal (fades to 0 before Scene 3)
 * - Scene 3 (4.30s..6.40s): Live animated 3D IRON BASE panoramic reveal (single smooth camera, zero text overlap)
 * - Scene 4 (6.40s..9.60s): Clean IRON BASE (+ القاعدة الحديدية) title reveal (fades to 0 before Scene 5)
 * - Scene 5 (9.60s..10.50s): Seamless dissolve directly into the interactive Live 3D Main Menu
 */
@Composable
fun IronBaseIntroOverlay(
    introElapsedSec: Float,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val p10 = strings.p10
    val isArabic = strings.language == AppLanguage.ARABIC
    val frame = IntroTimelineEvaluator.evaluate(introElapsedSec)

    val inf = rememberInfiniteTransition(label = "introMotion")
    val shimmerX by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Reverse),
        label = "introShimmerX"
    )
    val radarSweepDeg by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "introRadarSweep"
    )

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .testTag("iron_base_intro_overlay")
        ) {
            // Cinematic top & bottom framing vignette
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0xB8070B09),
                                0.24f to Color(0x24070B09),
                                0.74f to Color(0x24070B09),
                                1.0f to Color(0xC8070B09)
                            )
                        )
                    )
            )

            // Scene 1 & 2 Animated Tactical Backdrop (NEVER solid black or empty at t = 0!)
            if (frame.openingBackdropAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF13201B).copy(alpha = frame.openingBackdropAlpha),
                                    Color(0xFF070C0A).copy(alpha = (frame.openingBackdropAlpha + 0.08f).coerceAtMost(0.94f))
                                )
                            )
                        )
                )
            }

            // Immediate Frame-0 animated tactical radar rings, volumetric light beam, grid & drifting dust motes
            if (frame.openingGraphicsAlpha > 0.01f) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(frame.openingGraphicsAlpha)
                        .testTag("intro_immediate_motion_canvas")
                ) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val maxR = minOf(size.width, size.height) * 0.42f

                    // Subtle military radar rings & crosshair lines
                    for (rMult in floatArrayOf(0.42f, 0.70f, 1.0f)) {
                        drawCircle(
                            color = TacticalCyan.copy(alpha = 0.16f),
                            radius = maxR * rMult,
                            center = Offset(cx, cy),
                            style = Stroke(width = 1.4f)
                        )
                    }
                    drawLine(
                        color = DesertGold.copy(alpha = 0.14f),
                        start = Offset(cx - maxR * 1.35f, cy),
                        end = Offset(cx + maxR * 1.35f, cy),
                        strokeWidth = 1.2f
                    )
                    drawLine(
                        color = DesertGold.copy(alpha = 0.14f),
                        start = Offset(cx, cy - maxR * 1.15f),
                        end = Offset(cx, cy + maxR * 1.15f),
                        strokeWidth = 1.2f
                    )

                    // Sweeping animated scanner beam
                    val sweepRad = (radarSweepDeg * PI / 180.0).toFloat()
                    drawLine(
                        color = DesertGold.copy(alpha = 0.52f),
                        start = Offset(cx, cy),
                        end = Offset(cx + cos(sweepRad) * maxR, cy + sin(sweepRad) * maxR),
                        strokeWidth = 2.6f
                    )

                    // Animated light particles so Frame 0 immediately feels alive
                    for (i in 0 until 18) {
                        val a = i * 0.62f + shimmerX * 1.8f
                        val dist = maxR * (0.25f + ((i * 29) % 75) / 85f)
                        val px = cx + cos(a) * dist
                        val py = cy + sin(a * 1.3f) * (dist * 0.62f)
                        drawCircle(
                            color = if (i % 2 == 0) DesertGold.copy(alpha = 0.36f) else TacticalCyan.copy(alpha = 0.28f),
                            radius = 2.2f + (i % 3),
                            center = Offset(px, py)
                        )
                    }
                }
            }

            // Center Stage: Scene 1 Status -> Scene 2 FALCON GAMES -> Scene 3 Live 3D Reveal -> Scene 4 IRON BASE
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 28.dp, vertical = 16.dp)
            ) {
                // Scene 1 Immediate Tactical Boot Line (visible from Frame 0!)
                if (frame.sceneNumber == 1) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.testTag("intro_scene1_opening")
                    ) {
                        Text(
                            text = if (isArabic) "جاري تهيئة القيادة الميدانية..." else "INITIALIZING COMMAND SECTOR...",
                            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 3.4.sp),
                            color = TacticalCyan,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Box(
                            modifier = Modifier
                                .width(180.dp)
                                .height(2.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color.Transparent, DesertGold, Color.Transparent)
                                    )
                                )
                        )
                    }
                }

                // Scene 2: FALCON GAMES Studio Reveal
                if (frame.studioAlpha > 0.01f) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .alpha(frame.studioAlpha)
                            .testTag("intro_studio_brand")
                    ) {
                        IntroFalconEmblem(modifier = Modifier.size(64.dp))
                        Text(
                            text = p10.introStudioPresents,
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 3.2.sp),
                            color = TacticalCyan,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "FALCON GAMES",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontSize = 38.sp,
                                letterSpacing = 7.sp,
                                fontWeight = FontWeight.ExtraBold,
                                shadow = Shadow(
                                    color = Color(0xCC000000),
                                    offset = Offset(0f, 3f),
                                    blurRadius = 12f
                                )
                            ),
                            color = TacticalTextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Box(
                            modifier = Modifier
                                .width(220.dp)
                                .height(2.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.Transparent,
                                            DesertGold.copy(alpha = 0.75f + 0.25f * shimmerX),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                    }
                }

                // Scene 4: IRON BASE Title Reveal over Live 3D Base
                if (frame.titleAlpha > 0.01f) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .alpha(frame.titleAlpha)
                            .testTag("intro_game_title")
                    ) {
                        Text(
                            text = p10.introLiveFeedBadge,
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.8.sp),
                            color = DesertGold,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "IRON BASE",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontSize = 54.sp,
                                letterSpacing = 10.sp,
                                fontWeight = FontWeight.Black,
                                shadow = Shadow(
                                    color = Color(0xEE000000),
                                    offset = Offset(0f, 4f),
                                    blurRadius = 18f
                                )
                            ),
                            color = TacticalTextPrimary,
                            textAlign = TextAlign.Center
                        )
                        if (isArabic) {
                            Text(
                                text = "القاعدة الحديدية",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    shadow = Shadow(
                                        color = Color(0xCC000000),
                                        offset = Offset(0f, 2f),
                                        blurRadius = 10f
                                    )
                                ),
                                color = DesertGold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(290.dp)
                                .height(2.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.Transparent,
                                            DesertGold,
                                            TacticalCyan.copy(alpha = 0.7f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = p10.introTagline,
                            style = MaterialTheme.typography.labelMedium,
                            color = TacticalTextSecondary,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Bottom progress indicator + accessible >=48.dp Skip button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "FALCON GAMES · IRON BASE",
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalTextSecondary.copy(alpha = 0.78f)
                    )
                    Box(
                        modifier = Modifier
                            .width(156.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color(0x55FFFFFF))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frame.progress)
                                .height(3.dp)
                                .background(DesertGold)
                        )
                    }
                }

                Surface(
                    color = Color(0xB8101815),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DesertGold.copy(alpha = 0.75f)),
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onSkip)
                        .testTag("intro_skip_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        Text(
                            text = p10.introSkipBtn,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = DesertGold
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = p10.cdIntroSkip,
                            tint = DesertGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IntroFalconEmblem(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f

        val shield = Path().apply {
            moveTo(cx, h * 0.05f)
            lineTo(w * 0.88f, h * 0.22f)
            lineTo(w * 0.80f, h * 0.72f)
            lineTo(cx, h * 0.95f)
            lineTo(w * 0.20f, h * 0.72f)
            lineTo(w * 0.12f, h * 0.22f)
            close()
        }
        drawPath(
            path = shield,
            brush = Brush.verticalGradient(listOf(Color(0xE81C2621), Color(0xEE0D1310)))
        )
        drawPath(
            path = shield,
            color = DesertGold,
            style = Stroke(width = w * 0.045f)
        )

        val wings = Path().apply {
            moveTo(cx, h * 0.28f)
            lineTo(w * 0.78f, h * 0.36f)
            lineTo(w * 0.64f, h * 0.52f)
            lineTo(w * 0.72f, h * 0.60f)
            lineTo(cx, h * 0.54f)
            lineTo(w * 0.28f, h * 0.60f)
            lineTo(w * 0.36f, h * 0.52f)
            lineTo(w * 0.22f, h * 0.36f)
            close()
        }
        drawPath(path = wings, color = DesertGold)

        val chev = Path().apply {
            moveTo(w * 0.34f, h * 0.68f)
            lineTo(cx, h * 0.78f)
            lineTo(w * 0.66f, h * 0.68f)
        }
        drawPath(path = chev, color = TacticalBorder, style = Stroke(width = w * 0.045f))
    }
}
