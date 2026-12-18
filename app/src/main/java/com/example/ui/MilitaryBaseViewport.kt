package com.example.ui

import android.opengl.GLSurfaceView
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.os.Build
import android.view.Surface
import android.view.SurfaceHolder
import com.example.engine.AdvancedGraphicsSettings
import com.example.engine.BaseAudioEngine
import com.example.engine.DynamicWeatherController
import com.example.engine.GraphicsQuality
import com.example.engine.MilitaryBaseRenderer
import com.example.engine.SimulationSnapshot
import com.example.engine.TimeOfDay
import com.example.engine.TpsController
import com.example.engine.WorldTimeController

@Composable
fun MilitaryBaseViewport(
    controller: TpsController,
    audioEngine: BaseAudioEngine,
    worldTimeController: WorldTimeController,
    weatherController: DynamicWeatherController = remember { DynamicWeatherController() },
    graphicsQuality: GraphicsQuality,
    advancedGraphics: AdvancedGraphicsSettings = AdvancedGraphicsSettings(),
    timeOfDay: TimeOfDay,
    language: AppLanguage = AppLanguage.ENGLISH,
    isMainMenuActive: Boolean = false,
    onTelemetryUpdate: (SimulationSnapshot) -> Unit,
    modifier: Modifier = Modifier,
    onRendererReady: (MilitaryBaseRenderer) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val renderer = remember(controller, audioEngine, worldTimeController, weatherController) {
        MilitaryBaseRenderer(
            controller = controller,
            audioEngine = audioEngine,
            onTelemetryUpdate = onTelemetryUpdate,
            worldTimeController = worldTimeController,
            weatherController = weatherController,
            appContext = context.applicationContext
        )
    }

    LaunchedEffect(renderer) {
        onRendererReady(renderer)
    }

    LaunchedEffect(graphicsQuality) {
        renderer.graphicsQuality = graphicsQuality
    }
    LaunchedEffect(advancedGraphics) {
        renderer.advancedGraphics = advancedGraphics
    }
    LaunchedEffect(timeOfDay) {
        renderer.timeOfDay = timeOfDay
    }
    LaunchedEffect(language) {
        renderer.appLanguage = language
    }

    val glSurfaceView = remember(context, renderer) {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(3)
            setEGLConfigChooser(8, 8, 8, 8, 24, 0)
            preserveEGLContextOnPause = true
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    // Apply requested target FPS (30/45/60/90/120) directly to the Android Surface where supported (API 30+)
    LaunchedEffect(glSurfaceView, advancedGraphics.targetFps) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val applyRate = { holder: SurfaceHolder ->
                val surf = holder.surface
                if (surf != null && surf.isValid) {
                    try {
                        surf.setFrameRate(
                            advancedGraphics.targetFps.toFloat(),
                            Surface.FRAME_RATE_COMPATIBILITY_DEFAULT
                        )
                    } catch (_: Exception) {
                        // Graceful fallback on devices that ignore custom refresh rate hints
                    }
                }
            }
            applyRate(glSurfaceView.holder)
        }
    }

    DisposableEffect(lifecycleOwner, glSurfaceView, audioEngine) {
        audioEngine.start()
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    glSurfaceView.onResume()
                    audioEngine.resume()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    glSurfaceView.onPause()
                    audioEngine.pause()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glSurfaceView.onPause()
            audioEngine.pause()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("viewport_3d_surface")
    ) {
        AndroidView(
            factory = { glSurfaceView },
            modifier = Modifier.fillMaxSize()
        )
        // Full-screen transparent orbit drag receiver active ONLY during gameplay (never blocks Main Menu UI)
        if (!isMainMenuActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("camera_orbit_pad")
                    .pointerInput(controller) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            controller.addCameraDrag(dragAmount.x, dragAmount.y)
                        }
                    }
            )
        }
    }
}
