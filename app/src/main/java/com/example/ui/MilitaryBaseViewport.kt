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
import android.util.Log
import android.view.Surface
import android.view.SurfaceHolder
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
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
            setEGLConfigChooser(ResilientEglConfigChooser())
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

/**
 * Resilient OpenGL ES 3.0 EGLConfigChooser that prefers RGBA8888 + 24-bit depth,
 * and falls back gracefully to 16-bit depth / RGB888 / RGB565 / any ES3 or ES2 config
 * so cloud/streaming Android emulators and budget GPUs never crash with
 * `IllegalArgumentException: No config chosen`.
 */
internal class ResilientEglConfigChooser : GLSurfaceView.EGLConfigChooser {

    companion object {
        private const val TAG = "ResilientEglChooser"
        private const val EGL_OPENGL_ES2_BIT = 0x0004
        private const val EGL_OPENGL_ES3_BIT_KHR = 0x0040

        internal val ATTRIBUTE_CANDIDATES: List<IntArray> = listOf(
            buildSpec(8, 8, 8, 8, 24, EGL_OPENGL_ES3_BIT_KHR),
            buildSpec(8, 8, 8, 8, 24, EGL_OPENGL_ES2_BIT),
            buildSpec(8, 8, 8, 8, 16, EGL_OPENGL_ES3_BIT_KHR),
            buildSpec(8, 8, 8, 8, 16, EGL_OPENGL_ES2_BIT),
            buildSpec(8, 8, 8, 0, 24, EGL_OPENGL_ES2_BIT),
            buildSpec(8, 8, 8, 0, 16, EGL_OPENGL_ES2_BIT),
            buildSpec(5, 6, 5, 0, 16, EGL_OPENGL_ES2_BIT),
            intArrayOf(
                EGL10.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT,
                EGL10.EGL_SURFACE_TYPE, EGL10.EGL_WINDOW_BIT,
                EGL10.EGL_NONE
            )
        )

        private fun buildSpec(r: Int, g: Int, b: Int, a: Int, depth: Int, renderableType: Int): IntArray =
            intArrayOf(
                EGL10.EGL_RED_SIZE, r,
                EGL10.EGL_GREEN_SIZE, g,
                EGL10.EGL_BLUE_SIZE, b,
                EGL10.EGL_ALPHA_SIZE, a,
                EGL10.EGL_DEPTH_SIZE, depth,
                EGL10.EGL_STENCIL_SIZE, 0,
                EGL10.EGL_RENDERABLE_TYPE, renderableType,
                EGL10.EGL_SURFACE_TYPE, EGL10.EGL_WINDOW_BIT,
                EGL10.EGL_NONE
            )
    }

    override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
        val numConfig = IntArray(1)
        for ((index, spec) in ATTRIBUTE_CANDIDATES.withIndex()) {
            if (!egl.eglChooseConfig(display, spec, null, 0, numConfig) || numConfig[0] <= 0) {
                continue
            }
            val count = numConfig[0]
            val configs = arrayOfNulls<EGLConfig>(count)
            if (!egl.eglChooseConfig(display, spec, configs, count, numConfig)) {
                continue
            }
            val selected = pickBestConfig(egl, display, configs)
            if (selected != null) {
                if (index > 1) {
                    Log.w(TAG, "Selected fallback EGL config candidate #$index")
                }
                return selected
            }
        }
        throw IllegalArgumentException("No compatible OpenGL ES EGLConfig found on display")
    }

    private fun pickBestConfig(egl: EGL10, display: EGLDisplay, configs: Array<EGLConfig?>): EGLConfig? {
        var best: EGLConfig? = null
        var bestScore = Int.MIN_VALUE
        val value = IntArray(1)
        for (cfg in configs) {
            if (cfg == null) continue
            val depth = getAttr(egl, display, cfg, EGL10.EGL_DEPTH_SIZE, value)
            val r = getAttr(egl, display, cfg, EGL10.EGL_RED_SIZE, value)
            val g = getAttr(egl, display, cfg, EGL10.EGL_GREEN_SIZE, value)
            val b = getAttr(egl, display, cfg, EGL10.EGL_BLUE_SIZE, value)
            val a = getAttr(egl, display, cfg, EGL10.EGL_ALPHA_SIZE, value)
            val score = depth * 100 + (r + g + b) * 4 + a
            if (score > bestScore) {
                bestScore = score
                best = cfg
            }
        }
        return best
    }

    private fun getAttr(egl: EGL10, display: EGLDisplay, config: EGLConfig, attr: Int, out: IntArray): Int {
        return if (egl.eglGetConfigAttrib(display, config, attr, out)) out[0] else 0
    }
}
