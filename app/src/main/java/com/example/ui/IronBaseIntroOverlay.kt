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

/**
 * Phase 10: Landscape-Only Cinematic Startup Presentation over the LIVE 3D Military Base.
 *
 * Plays once on cold app launch (when enabled in Settings) synchronized with MainMenuCameraRig.evaluateIntroPose:
 * - 0.0s .. 1.6s: Smooth fade-in from tactical charcoal darkness revealing the live animated 3D base
 * - 1.6s .. 4.9s: Metallic military reveal of FALCON GAMES studio mark & crest
 * - 5.1s .. 9.3s: Dramatic IRON BASE (+ Arabic subtitle القاعدة الحديدية) emblem reveal
 * - 9.3s .. 10.5s: Clean fade-out dissolving seamlessly into the live 3D Main Menu
 *
 * Includes a persistent accessible >=48.dp Skip button (LTR/RTL aware) in the bottom-end corner.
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
    val totalDur = MainMenuCameraRig.INTRO_DURATION_SEC
    val t = introElapsedSec.coerceIn(0f, totalDur)

    // Smooth dark curtain fade-in at the very start (0..1.5s)
    val darkCurtainAlpha = (1f - (t / 1.45f)).coerceIn(0f, 0.94f)

    // Phase A: FALCON GAMES studio card (1.5s -> 4.9s)
    val studioFadeIn = ((t - 1.45f) / 0.75f).coerceIn(0f, 1f)
    val studioFadeOut = (1f - ((t - 4.25f) / 0.65f)).coerceIn(0f, 1f)
    val studioAlpha = (studioFadeIn * studioFadeOut).coerceIn(0f, 1f)

    // Phase B: IRON BASE dramatic title reveal (5.0s -> 9.7s)
    val titleFadeIn = ((t - 4.95f) / 0.85f).coerceIn(0f, 1f)
    val titleFadeOut = (1f - ((t - 9.05f) / 1.10f)).coerceIn(0f, 1f)
    val titleAlpha = (titleFadeIn * titleFadeOut).coerceIn(0f, 1f)

    // Subtle shimmer line pulse
    val inf = rememberInfiniteTransition(label = "introShimmer")
    val shimmerX by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Reverse),
        label = "introShimmerX"
    )

    CompositionLocalProvider(LocalLayoutDirection provides strings.language.layoutDirection) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .testTag("iron_base_intro_overlay")
        ) {
            // Cinematic top & bottom letterbox vignette (keeps center live 3D base clear and majestic)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0xBB070B09),
                                0.24f to Color(0x28070B09),
                                0.74f to Color(0x28070B09),
                                1.0f to Color(0xCC070B09)
                            )
                        )
                    )
            )

            // Initial smooth black-out reveal curtain
            if (darkCurtainAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = darkCurtainAlpha))
                )
            }

            // Center Stage: FALCON GAMES -> IRON BASE
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 28.dp, vertical = 16.dp)
            ) {
                // Stage 1: FALCON GAMES Studio Reveal
                if (studioAlpha > 0.01f) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .alpha(studioAlpha)
                            .testTag("intro_studio_brand")
                    ) {
                        IntroFalconEmblem(modifier = Modifier.size(62.dp))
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

                // Stage 2: IRON BASE Title Reveal
                if (titleAlpha > 0.01f) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .alpha(titleAlpha)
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

            // Subtle progress bar + accessible >=48.dp Skip button in bottom row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                // Subtle cinematic progress bar
                val prog = (t / totalDur).coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "FALCON GAMES · IRON BASE",
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalTextSecondary.copy(alpha = 0.72f)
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
                                .fillMaxWidth(prog)
                                .height(3.dp)
                                .background(DesertGold)
                        )
                    }
                }

                // Accessible Skip Button (>= 48.dp touch target)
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
