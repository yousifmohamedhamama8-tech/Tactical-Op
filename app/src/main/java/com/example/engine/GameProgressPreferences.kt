package com.example.engine

import android.content.Context

/**
 * Persisted player session progress & user display/audio preferences for IRON BASE.
 * Preserves saved position, facing yaw, active sector, graphics quality, and mute state
 * cleanly across app restarts, CONTINUE, and NEW GAME flows.
 */
data class SavedGameProgress(
    val hasSavedSession: Boolean = false,
    val playerX: Float = 0f,
    val playerY: Float = 0f,
    val playerZ: Float = 104f,
    val playerYawDeg: Float = 180f,
    val sectorId: String = "main_entrance",
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val isAudioMuted: Boolean = false,
    val introCinematicEnabled: Boolean = true
)

object GameProgressPreferences {
    private const val PREFS_NAME = "base_command_prefs"
    private const val KEY_HAS_SAVED = "iron_base_has_saved_session"
    private const val KEY_PLAYER_X = "iron_base_player_x"
    private const val KEY_PLAYER_Y = "iron_base_player_y"
    private const val KEY_PLAYER_Z = "iron_base_player_z"
    private const val KEY_PLAYER_YAW = "iron_base_player_yaw"
    private const val KEY_SECTOR_ID = "iron_base_sector_id"
    private const val KEY_QUALITY = "iron_base_graphics_quality"
    private const val KEY_AUDIO_MUTED = "iron_base_audio_muted"
    private const val KEY_INTRO_ENABLED = "iron_base_intro_cinematic_enabled"

    fun load(context: Context): SavedGameProgress {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hasSaved = prefs.getBoolean(KEY_HAS_SAVED, false)
        val px = prefs.getFloat(KEY_PLAYER_X, 0f).coerceIn(-160f, 268f)
        val py = prefs.getFloat(KEY_PLAYER_Y, 0f).coerceIn(0f, 12f)
        val pz = prefs.getFloat(KEY_PLAYER_Z, 104f).coerceIn(-140f, 320f)
        val yaw = prefs.getFloat(KEY_PLAYER_YAW, 180f)
        val sectorId = prefs.getString(KEY_SECTOR_ID, "main_entrance") ?: "main_entrance"
        val qualityName = prefs.getString(KEY_QUALITY, GraphicsQuality.HIGH.name)
        val quality = GraphicsQuality.entries.firstOrNull { it.name == qualityName } ?: GraphicsQuality.HIGH
        val muted = prefs.getBoolean(KEY_AUDIO_MUTED, false)
        val introEnabled = prefs.getBoolean(KEY_INTRO_ENABLED, true)
        return SavedGameProgress(
            hasSavedSession = hasSaved,
            playerX = px,
            playerY = py,
            playerZ = pz,
            playerYawDeg = yaw,
            sectorId = sectorId,
            graphicsQuality = quality,
            isAudioMuted = muted,
            introCinematicEnabled = introEnabled
        )
    }

    fun saveSession(
        context: Context,
        playerX: Float,
        playerY: Float,
        playerZ: Float,
        playerYawDeg: Float,
        sectorId: String,
        graphicsQuality: GraphicsQuality,
        isAudioMuted: Boolean,
        introCinematicEnabled: Boolean = true
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_HAS_SAVED, true)
            .putFloat(KEY_PLAYER_X, playerX)
            .putFloat(KEY_PLAYER_Y, playerY)
            .putFloat(KEY_PLAYER_Z, playerZ)
            .putFloat(KEY_PLAYER_YAW, playerYawDeg)
            .putString(KEY_SECTOR_ID, sectorId)
            .putString(KEY_QUALITY, graphicsQuality.name)
            .putBoolean(KEY_AUDIO_MUTED, isAudioMuted)
            .putBoolean(KEY_INTRO_ENABLED, introCinematicEnabled)
            .apply()
    }

    fun saveSettingsOnly(
        context: Context,
        graphicsQuality: GraphicsQuality,
        isAudioMuted: Boolean,
        introCinematicEnabled: Boolean? = null
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
            .putString(KEY_QUALITY, graphicsQuality.name)
            .putBoolean(KEY_AUDIO_MUTED, isAudioMuted)
        if (introCinematicEnabled != null) {
            editor.putBoolean(KEY_INTRO_ENABLED, introCinematicEnabled)
        }
        editor.apply()
    }
}

/**
 * Phase 09: Per-vehicle Driver Seat Position adjustment offsets (persisted independently per vehicle ID).
 * Safe ergonomic bounds guarantee the 3D seat mesh and driver eye camera never clip into the dashboard or steering wheel.
 */
data class SeatAdjustment(
    val foreAft: Float = 0f,
    val height: Float = 0f
) {
    fun clamped(): SeatAdjustment = SeatAdjustment(
        foreAft = foreAft.coerceIn(MIN_FORE_AFT, MAX_FORE_AFT),
        height = height.coerceIn(MIN_HEIGHT, MAX_HEIGHT)
    )

    companion object {
        // Phase 10: Expanded driver seat range (notably farther back from steering wheel & wider vertical height)
        const val MIN_FORE_AFT = -0.32f
        const val MAX_FORE_AFT = 0.16f
        const val MIN_HEIGHT = -0.14f
        const val MAX_HEIGHT = 0.16f
    }
}

object SeatPositionPreferences {
    private const val PREFS_NAME = "iron_base_seat_positions_v1"

    fun load(context: Context, vehicleId: String): SeatAdjustment {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val fore = prefs.getFloat("${vehicleId}_fore", 0f)
        val height = prefs.getFloat("${vehicleId}_height", 0f)
        return SeatAdjustment(fore, height).clamped()
    }

    fun save(context: Context, vehicleId: String, adjustment: SeatAdjustment) {
        val safe = adjustment.clamped()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat("${vehicleId}_fore", safe.foreAft)
            .putFloat("${vehicleId}_height", safe.height)
            .apply()
    }
}

// =========================================================================
// UPDATE 11: ADVANCED GRAPHICS ENGINE SETTINGS (UP TO 120 FPS) & HUD LAYOUT
// =========================================================================

enum class ShadowQualitySetting(val shadowMapSize: Int, val pcfEnabled: Boolean) {
    OFF(0, false),
    LOW(512, false),
    MEDIUM(1024, false),
    HIGH(1536, true)
}

enum class ViewDistanceSetting(val maxDrawDistance: Float, val detailLodDistance: Float, val npcDrawDist: Float) {
    NEAR(260f, 95f, 125f),
    MEDIUM(360f, 145f, 175f),
    FAR(480f, 210f, 230f),
    ULTRA(600f, 275f, 285f)
}

enum class EffectsQualitySetting(val particleScale: Float) {
    LOW(0.45f),
    MEDIUM(0.75f),
    HIGH(1.0f)
}

data class AdvancedGraphicsSettings(
    val targetFps: Int = 60, // Supported: 30, 45, 60, 90, 120 (clamped honestly to display refresh rate)
    val resolutionScale: Float = 0.90f, // 0.65..1.0
    val dynamicResolution: Boolean = true,
    val shadowQuality: ShadowQualitySetting = ShadowQualitySetting.HIGH,
    val viewDistance: ViewDistanceSetting = ViewDistanceSetting.FAR,
    val effectsQuality: EffectsQualitySetting = EffectsQualitySetting.HIGH
) {
    fun clampedForDisplay(maxDisplayHz: Float): AdvancedGraphicsSettings {
        val maxSupported = maxDisplayHz.toInt().coerceIn(30, 120)
        val safeFps = SUPPORTED_FPS_OPTIONS.filter { it <= maxSupported + 2 }
            .minByOrNull { kotlin.math.abs(it - targetFps) } ?: 60
        return copy(
            targetFps = safeFps,
            resolutionScale = resolutionScale.coerceIn(0.65f, 1.0f)
        )
    }

    val shadowsEnabled: Boolean get() = shadowQuality != ShadowQualitySetting.OFF
    val shadowMapSize: Int get() = shadowQuality.shadowMapSize.coerceAtLeast(256)
    val pcfShadows: Boolean get() = shadowQuality.pcfEnabled
    val maxDrawDistance: Float get() = viewDistance.maxDrawDistance
    val detailLodDistance: Float get() = viewDistance.detailLodDistance

    fun toLegacyQuality(): GraphicsQuality = when {
        shadowQuality == ShadowQualitySetting.OFF || viewDistance == ViewDistanceSetting.NEAR -> GraphicsQuality.LOW
        shadowQuality == ShadowQualitySetting.HIGH && viewDistance >= ViewDistanceSetting.FAR -> GraphicsQuality.HIGH
        else -> GraphicsQuality.MEDIUM
    }

    companion object {
        val SUPPORTED_FPS_OPTIONS = listOf(30, 45, 60, 90, 120)

        fun fromLegacyQuality(q: GraphicsQuality, maxDisplayHz: Float = 60f): AdvancedGraphicsSettings = when (q) {
            GraphicsQuality.LOW -> AdvancedGraphicsSettings(
                targetFps = 60,
                resolutionScale = 0.72f,
                dynamicResolution = true,
                shadowQuality = ShadowQualitySetting.OFF,
                viewDistance = ViewDistanceSetting.NEAR,
                effectsQuality = EffectsQualitySetting.LOW
            )
            GraphicsQuality.MEDIUM -> AdvancedGraphicsSettings(
                targetFps = 60,
                resolutionScale = 0.85f,
                dynamicResolution = true,
                shadowQuality = ShadowQualitySetting.MEDIUM,
                viewDistance = ViewDistanceSetting.MEDIUM,
                effectsQuality = EffectsQualitySetting.MEDIUM
            )
            GraphicsQuality.HIGH -> AdvancedGraphicsSettings(
                targetFps = if (maxDisplayHz >= 88f) 90 else 60,
                resolutionScale = 0.95f,
                dynamicResolution = true,
                shadowQuality = ShadowQualitySetting.HIGH,
                viewDistance = ViewDistanceSetting.FAR,
                effectsQuality = EffectsQualitySetting.HIGH
            )
        }.clampedForDisplay(maxDisplayHz)

        /**
         * Auto-detects recommended graphics preset from real hardware capacity & display refresh rate.
         */
        fun recommendForDevice(cpuCores: Int, totalRamMb: Long, maxDisplayHz: Float): AdvancedGraphicsSettings {
            val topFps = when {
                maxDisplayHz >= 115f && cpuCores >= 8 && totalRamMb >= 6000L -> 120
                maxDisplayHz >= 88f && cpuCores >= 6 && totalRamMb >= 4000L -> 90
                else -> 60
            }
            return when {
                cpuCores >= 8 && totalRamMb >= 6000L -> AdvancedGraphicsSettings(
                    targetFps = topFps,
                    resolutionScale = 1.0f,
                    dynamicResolution = true,
                    shadowQuality = ShadowQualitySetting.HIGH,
                    viewDistance = ViewDistanceSetting.FAR,
                    effectsQuality = EffectsQualitySetting.HIGH
                )
                cpuCores >= 6 && totalRamMb >= 3500L -> AdvancedGraphicsSettings(
                    targetFps = topFps.coerceAtMost(90),
                    resolutionScale = 0.88f,
                    dynamicResolution = true,
                    shadowQuality = ShadowQualitySetting.MEDIUM,
                    viewDistance = ViewDistanceSetting.MEDIUM,
                    effectsQuality = EffectsQualitySetting.MEDIUM
                )
                else -> AdvancedGraphicsSettings(
                    targetFps = 45,
                    resolutionScale = 0.75f,
                    dynamicResolution = true,
                    shadowQuality = ShadowQualitySetting.LOW,
                    viewDistance = ViewDistanceSetting.NEAR,
                    effectsQuality = EffectsQualitySetting.LOW
                )
            }.clampedForDisplay(maxDisplayHz)
        }
    }
}

object AdvancedGraphicsPreferences {
    private const val PREFS_NAME = "iron_base_adv_graphics_v11"

    fun load(context: Context, maxDisplayHz: Float): AdvancedGraphicsSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("initialized", false)) {
            val cores = Runtime.getRuntime().availableProcessors()
            val maxMemMb = (Runtime.getRuntime().maxMemory() / (1024L * 1024L)).coerceAtLeast(512L) * 8L
            return AdvancedGraphicsSettings.recommendForDevice(cores, maxMemMb, maxDisplayHz)
        }
        val fps = prefs.getInt("target_fps", 60)
        val res = prefs.getFloat("res_scale", 0.90f)
        val dyn = prefs.getBoolean("dyn_res", true)
        val shad = ShadowQualitySetting.entries.firstOrNull { it.name == prefs.getString("shadow", null) }
            ?: ShadowQualitySetting.HIGH
        val dist = ViewDistanceSetting.entries.firstOrNull { it.name == prefs.getString("view_dist", null) }
            ?: ViewDistanceSetting.FAR
        val fx = EffectsQualitySetting.entries.firstOrNull { it.name == prefs.getString("effects", null) }
            ?: EffectsQualitySetting.HIGH
        return AdvancedGraphicsSettings(fps, res, dyn, shad, dist, fx).clampedForDisplay(maxDisplayHz)
    }

    fun save(context: Context, settings: AdvancedGraphicsSettings) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("initialized", true)
            .putInt("target_fps", settings.targetFps)
            .putFloat("res_scale", settings.resolutionScale)
            .putBoolean("dyn_res", settings.dynamicResolution)
            .putString("shadow", settings.shadowQuality.name)
            .putString("view_dist", settings.viewDistance.name)
            .putString("effects", settings.effectsQuality.name)
            .apply()
    }
}

data class HudControlOffset(
    val xDp: Float = 0f,
    val yDp: Float = 0f
) {
    fun clamped(maxX: Float = 72f, maxY: Float = 56f): HudControlOffset = HudControlOffset(
        xDp = xDp.coerceIn(-maxX, maxX),
        yDp = yDp.coerceIn(-maxY, maxY)
    )
}

/**
 * Update 11 Part 2: User-customizable HUD layout with safe anti-overlap clamping,
 * button scale, transparency, camera sensitivity, and one-tap Restore Defaults.
 */
data class HudCustomLayout(
    val buttonScale: Float = 1.0f,
    val buttonAlpha: Float = 0.92f,
    val cameraSensitivity: Float = 1.0f,
    val joystickScale: Float = 1.0f,
    val joystickOffset: HudControlOffset = HudControlOffset(),
    val actionClusterOffset: HudControlOffset = HudControlOffset(),
    val minimapOffset: HudControlOffset = HudControlOffset(),
    val summonBtnOffset: HudControlOffset = HudControlOffset()
) {
    fun clamped(): HudCustomLayout = HudCustomLayout(
        buttonScale = buttonScale.coerceIn(0.82f, 1.28f),
        buttonAlpha = buttonAlpha.coerceIn(0.45f, 1.0f),
        cameraSensitivity = cameraSensitivity.coerceIn(0.50f, 2.0f),
        joystickScale = joystickScale.coerceIn(0.82f, 1.28f),
        joystickOffset = joystickOffset.clamped(64f, 48f),
        actionClusterOffset = actionClusterOffset.clamped(64f, 48f),
        minimapOffset = minimapOffset.clamped(48f, 42f),
        summonBtnOffset = summonBtnOffset.clamped(72f, 48f)
    )

    companion object {
        val DEFAULT = HudCustomLayout()
    }
}

object HudLayoutPreferences {
    private const val PREFS_NAME = "iron_base_hud_layout_v11"

    fun load(context: Context): HudCustomLayout {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return HudCustomLayout(
            buttonScale = prefs.getFloat("btn_scale", 1.0f),
            buttonAlpha = prefs.getFloat("btn_alpha", 0.92f),
            cameraSensitivity = prefs.getFloat("cam_sens", 1.0f),
            joystickScale = prefs.getFloat("joy_scale", 1.0f),
            joystickOffset = HudControlOffset(prefs.getFloat("joy_x", 0f), prefs.getFloat("joy_y", 0f)),
            actionClusterOffset = HudControlOffset(prefs.getFloat("act_x", 0f), prefs.getFloat("act_y", 0f)),
            minimapOffset = HudControlOffset(prefs.getFloat("map_x", 0f), prefs.getFloat("map_y", 0f)),
            summonBtnOffset = HudControlOffset(prefs.getFloat("sum_x", 0f), prefs.getFloat("sum_y", 0f))
        ).clamped()
    }

    fun save(context: Context, layout: HudCustomLayout) {
        val safe = layout.clamped()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat("btn_scale", safe.buttonScale)
            .putFloat("btn_alpha", safe.buttonAlpha)
            .putFloat("cam_sens", safe.cameraSensitivity)
            .putFloat("joy_scale", safe.joystickScale)
            .putFloat("joy_x", safe.joystickOffset.xDp)
            .putFloat("joy_y", safe.joystickOffset.yDp)
            .putFloat("act_x", safe.actionClusterOffset.xDp)
            .putFloat("act_y", safe.actionClusterOffset.yDp)
            .putFloat("map_x", safe.minimapOffset.xDp)
            .putFloat("map_y", safe.minimapOffset.yDp)
            .putFloat("sum_x", safe.summonBtnOffset.xDp)
            .putFloat("sum_y", safe.summonBtnOffset.yDp)
            .apply()
    }
}
