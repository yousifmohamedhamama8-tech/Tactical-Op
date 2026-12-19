package com.example.engine

import android.content.Context

/**
 * Persisted player session progress & user display/audio preferences for IRON BASE.
 * Preserves saved position, facing yaw, active sector, graphics quality, and mute state
 * cleanly across app restarts, CONTINUE, and NEW GAME flows.
 */
enum class IntroPlayMode(val labelEn: String, val labelAr: String) {
    EVERY_LAUNCH("Every Launch", "في كل تشغيل"),
    FIRST_LAUNCH_ONLY("First Launch Only", "التشغيل الأول فقط"),
    DISABLED("Disabled", "معطّل")
}

data class SavedGameProgress(
    val hasSavedSession: Boolean = false,
    val playerX: Float = 0f,
    val playerY: Float = 0f,
    val playerZ: Float = 104f,
    val playerYawDeg: Float = 180f,
    val sectorId: String = "main_entrance",
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val isAudioMuted: Boolean = false,
    val introCinematicEnabled: Boolean = true,
    val introPlayMode: IntroPlayMode = IntroPlayMode.EVERY_LAUNCH,
    val hasCompletedFirstLaunchIntro: Boolean = false,
    val savedSequenceState: String = "INACTIVE",
    val savedDayIndex: Int = 1,
    val savedMorningCompleted: Boolean = false,
    val savedSummonedUnits: Set<String> = emptySet()
) {
    fun shouldPlayIntroOnLaunch(): Boolean {
        if (!introCinematicEnabled) return false
        return when (introPlayMode) {
            IntroPlayMode.EVERY_LAUNCH -> true
            IntroPlayMode.FIRST_LAUNCH_ONLY -> !hasCompletedFirstLaunchIntro
            IntroPlayMode.DISABLED -> false
        }
    }
}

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
    private const val KEY_INTRO_MODE = "u12_intro_play_mode"
    private const val KEY_INTRO_SEEN_ONCE = "u12_intro_seen_once"
    private const val KEY_U16_SEQ_STATE = "u16_schedule_sequence_state"
    private const val KEY_U16_DAY_INDEX = "u16_schedule_day_index"
    private const val KEY_U16_MORNING_DONE = "u16_schedule_morning_done"
    private const val KEY_U16_SUMMONED_UNITS = "u16_schedule_summoned_units"

    fun load(context: Context): SavedGameProgress {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hasSaved = prefs.getBoolean(KEY_HAS_SAVED, false)
        val px = prefs.getFloat(KEY_PLAYER_X, 0f).coerceIn(
            com.example.world.WorldExpansionTownsBuilder.WORLD_MIN_X,
            com.example.world.WorldExpansionTownsBuilder.WORLD_MAX_X
        )
        val py = prefs.getFloat(KEY_PLAYER_Y, 0f).coerceIn(0f, 12f)
        val pz = prefs.getFloat(KEY_PLAYER_Z, 104f).coerceIn(
            com.example.world.WorldExpansionTownsBuilder.WORLD_MIN_Z,
            com.example.world.WorldExpansionTownsBuilder.WORLD_MAX_Z
        )
        val yaw = prefs.getFloat(KEY_PLAYER_YAW, 180f)
        val sectorId = prefs.getString(KEY_SECTOR_ID, "main_entrance") ?: "main_entrance"
        val qualityName = prefs.getString(KEY_QUALITY, GraphicsQuality.HIGH.name)
        val quality = GraphicsQuality.entries.firstOrNull { it.name == qualityName } ?: GraphicsQuality.HIGH
        val muted = prefs.getBoolean(KEY_AUDIO_MUTED, false)
        val introEnabled = prefs.getBoolean(KEY_INTRO_ENABLED, true)
        val modeName = prefs.getString(KEY_INTRO_MODE, if (introEnabled) IntroPlayMode.EVERY_LAUNCH.name else IntroPlayMode.DISABLED.name)
        val introMode = IntroPlayMode.entries.firstOrNull { it.name == modeName }
            ?: if (introEnabled) IntroPlayMode.EVERY_LAUNCH else IntroPlayMode.DISABLED
        val seenOnce = prefs.getBoolean(KEY_INTRO_SEEN_ONCE, false)
        val seqState = prefs.getString(KEY_U16_SEQ_STATE, "INACTIVE") ?: "INACTIVE"
        val dayIndex = prefs.getInt(KEY_U16_DAY_INDEX, 1).coerceAtLeast(1)
        val morningDone = prefs.getBoolean(KEY_U16_MORNING_DONE, false)
        val summonedCsv = prefs.getString(KEY_U16_SUMMONED_UNITS, "") ?: ""
        val summonedSet = if (summonedCsv.isBlank()) emptySet() else summonedCsv.split(",").filter { it.isNotBlank() }.toSet()
        return SavedGameProgress(
            hasSavedSession = hasSaved,
            playerX = px,
            playerY = py,
            playerZ = pz,
            playerYawDeg = yaw,
            sectorId = sectorId,
            graphicsQuality = quality,
            isAudioMuted = muted,
            introCinematicEnabled = introEnabled && introMode != IntroPlayMode.DISABLED,
            introPlayMode = introMode,
            hasCompletedFirstLaunchIntro = seenOnce,
            savedSequenceState = seqState,
            savedDayIndex = dayIndex,
            savedMorningCompleted = morningDone,
            savedSummonedUnits = summonedSet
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
        introCinematicEnabled: Boolean = true,
        introPlayMode: IntroPlayMode? = null,
        savedSequenceState: String = "INACTIVE",
        savedDayIndex: Int = 1,
        savedMorningCompleted: Boolean = false,
        savedSummonedUnits: Set<String> = emptySet()
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
            .putBoolean(KEY_HAS_SAVED, true)
            .putFloat(KEY_PLAYER_X, playerX)
            .putFloat(KEY_PLAYER_Y, playerY)
            .putFloat(KEY_PLAYER_Z, playerZ)
            .putFloat(KEY_PLAYER_YAW, playerYawDeg)
            .putString(KEY_SECTOR_ID, sectorId)
            .putString(KEY_QUALITY, graphicsQuality.name)
            .putBoolean(KEY_AUDIO_MUTED, isAudioMuted)
            .putBoolean(KEY_INTRO_ENABLED, introCinematicEnabled)
            .putString(KEY_U16_SEQ_STATE, savedSequenceState)
            .putInt(KEY_U16_DAY_INDEX, savedDayIndex.coerceAtLeast(1))
            .putBoolean(KEY_U16_MORNING_DONE, savedMorningCompleted)
            .putString(KEY_U16_SUMMONED_UNITS, savedSummonedUnits.joinToString(","))
        if (introPlayMode != null) {
            editor.putString(KEY_INTRO_MODE, introPlayMode.name)
        }
        editor.apply()
    }

    fun markFirstLaunchIntroCompleted(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_INTRO_SEEN_ONCE, true)
            .apply()
    }

    fun saveSettingsOnly(
        context: Context,
        graphicsQuality: GraphicsQuality,
        isAudioMuted: Boolean,
        introCinematicEnabled: Boolean? = null,
        introPlayMode: IntroPlayMode? = null
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
            .putString(KEY_QUALITY, graphicsQuality.name)
            .putBoolean(KEY_AUDIO_MUTED, isAudioMuted)
        if (introCinematicEnabled != null) {
            editor.putBoolean(KEY_INTRO_ENABLED, introCinematicEnabled)
        }
        if (introPlayMode != null) {
            editor.putString(KEY_INTRO_MODE, introPlayMode.name)
            editor.putBoolean(KEY_INTRO_ENABLED, introPlayMode != IntroPlayMode.DISABLED)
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

enum class TextureQualitySetting {
    LOW,
    MEDIUM,
    HIGH
}

data class AdvancedGraphicsSettings(
    val targetFps: Int = 60, // Supported: 30, 45, 60, 90, 120 (clamped honestly to display refresh rate)
    val resolutionScale: Float = 0.90f, // 0.65..1.0
    val dynamicResolution: Boolean = true,
    val shadowQuality: ShadowQualitySetting = ShadowQualitySetting.HIGH,
    val viewDistance: ViewDistanceSetting = ViewDistanceSetting.FAR,
    val effectsQuality: EffectsQualitySetting = EffectsQualitySetting.HIGH,
    val textureQuality: TextureQualitySetting = TextureQualitySetting.HIGH,
    val performanceMode: Boolean = false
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
        val tex = TextureQualitySetting.entries.firstOrNull { it.name == prefs.getString("tex_qual", null) }
            ?: TextureQualitySetting.HIGH
        val perf = prefs.getBoolean("perf_mode", false)
        return AdvancedGraphicsSettings(fps, res, dyn, shad, dist, fx, tex, perf).clampedForDisplay(maxDisplayHz)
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
            .putString("tex_qual", settings.textureQuality.name)
            .putBoolean("perf_mode", settings.performanceMode)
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
 * Update 12 Part 3: Safe HUD button actions for duplication & customization.
 * Primary movement joystick is explicitly marked non-duplicable so control layout remains conflict-free.
 */
enum class HudButtonAction(
    val labelEn: String,
    val labelAr: String,
    val isSafeToDuplicate: Boolean
) {
    INTERACT("Interact", "تفاعل", true),
    CAMERA("Camera", "الكاميرا", true),
    JUMP("Jump", "قفز", true),
    CROUCH("Crouch", "انحناء", true),
    SIT("Sit", "جلوس", true),
    SPRINT("Sprint", "ركض", true),
    SALUTE("Salute", "تحية", true),
    FIRE("Fire", "إطلاق", true),
    AIM("Aim", "تصويب", true),
    RELOAD("Reload", "تلقيم", true),
    MAP("Map", "الخريطة", true),
    WEAPON("Weapon", "السلاح", true),
    SUMMON("Summon", "استدعاء", true),
    SETTINGS("Settings", "الإعدادات", false),
    MINIMAP("Minimap", "المصغرة", false),
    JOYSTICK("Move Stick", "عصا الحركة", false)
}

/**
 * Update 13 Part 3: Per-button customizable layout configuration (position, size scale, transparency).
 * Both visible rendering size and interactive touch hitbox scale 1-to-1 from [scale] (with >= 48.dp floor).
 */
data class HudButtonConfig(
    val action: HudButtonAction,
    val xFrac: Float,
    val yFrac: Float,
    val scale: Float = 1.0f,
    val alpha: Float = 0.94f
) {
    fun clamped(): HudButtonConfig = copy(
        xFrac = xFrac.coerceIn(MIN_X_FRAC, MAX_X_FRAC),
        yFrac = yFrac.coerceIn(MIN_Y_FRAC, MAX_Y_FRAC),
        scale = scale.coerceIn(MIN_SCALE, MAX_SCALE),
        alpha = alpha.coerceIn(MIN_ALPHA, MAX_ALPHA)
    )

    fun effectiveHitboxDp(baseDp: Float = 52f): Float =
        (baseDp * scale.coerceIn(MIN_SCALE, MAX_SCALE)).coerceAtLeast(48f)

    companion object {
        const val MIN_X_FRAC = 0.06f
        const val MAX_X_FRAC = 0.94f
        const val MIN_Y_FRAC = 0.10f
        const val MAX_Y_FRAC = 0.90f
        const val MIN_SCALE = 0.78f
        const val MAX_SCALE = 1.45f
        const val MIN_ALPHA = 0.35f
        const val MAX_ALPHA = 1.0f

        /** Editable gameplay controls shown in the Update 13 full per-button HUD layout editor. */
        val EDITABLE_ACTIONS: List<HudButtonAction> = listOf(
            HudButtonAction.JOYSTICK,
            HudButtonAction.JUMP,
            HudButtonAction.CROUCH,
            HudButtonAction.SIT,
            HudButtonAction.SPRINT,
            HudButtonAction.INTERACT,
            HudButtonAction.SALUTE,
            HudButtonAction.WEAPON,
            HudButtonAction.FIRE,
            HudButtonAction.AIM,
            HudButtonAction.RELOAD,
            HudButtonAction.CAMERA,
            HudButtonAction.SUMMON,
            HudButtonAction.SETTINGS,
            HudButtonAction.MINIMAP
        )

        fun defaultFor(action: HudButtonAction): HudButtonConfig = when (action) {
            HudButtonAction.JOYSTICK -> HudButtonConfig(action, 0.12f, 0.76f, 1.0f, 0.94f)
            HudButtonAction.INTERACT -> HudButtonConfig(action, 0.50f, 0.78f, 1.0f, 0.96f)
            HudButtonAction.WEAPON -> HudButtonConfig(action, 0.62f, 0.68f, 1.0f, 0.94f)
            HudButtonAction.SIT -> HudButtonConfig(action, 0.69f, 0.68f, 1.0f, 0.94f)
            HudButtonAction.CROUCH -> HudButtonConfig(action, 0.76f, 0.68f, 1.0f, 0.94f)
            HudButtonAction.SALUTE -> HudButtonConfig(action, 0.62f, 0.84f, 1.0f, 0.94f)
            HudButtonAction.SPRINT -> HudButtonConfig(action, 0.69f, 0.84f, 1.0f, 0.94f)
            HudButtonAction.JUMP -> HudButtonConfig(action, 0.76f, 0.84f, 1.0f, 0.96f)
            HudButtonAction.RELOAD -> HudButtonConfig(action, 0.62f, 0.52f, 1.0f, 0.94f)
            HudButtonAction.AIM -> HudButtonConfig(action, 0.69f, 0.52f, 1.0f, 0.94f)
            HudButtonAction.FIRE -> HudButtonConfig(action, 0.76f, 0.52f, 1.08f, 0.96f)
            HudButtonAction.SUMMON -> HudButtonConfig(action, 0.68f, 0.12f, 1.0f, 0.94f)
            HudButtonAction.CAMERA -> HudButtonConfig(action, 0.80f, 0.12f, 1.0f, 0.94f)
            HudButtonAction.SETTINGS -> HudButtonConfig(action, 0.91f, 0.12f, 1.0f, 0.94f)
            HudButtonAction.MINIMAP -> HudButtonConfig(action, 0.89f, 0.77f, 1.0f, 0.94f)
            HudButtonAction.MAP -> HudButtonConfig(action, 0.89f, 0.77f, 1.0f, 0.94f)
        }
    }
}

data class HudDuplicateButton(
    val id: String,
    val action: HudButtonAction,
    val xFrac: Float = 0.50f,
    val yFrac: Float = 0.72f,
    val scale: Float = 1.0f,
    val alpha: Float = 0.90f
) {
    fun clamped(): HudDuplicateButton = copy(
        xFrac = xFrac.coerceIn(0.08f, 0.92f),
        yFrac = yFrac.coerceIn(0.16f, 0.86f),
        scale = scale.coerceIn(0.80f, 1.35f),
        alpha = alpha.coerceIn(0.40f, 1.0f)
    )
}

/**
 * Prevents duplicate action execution when a player taps an original button and its HUD duplicate nearly simultaneously.
 */
class HudActionDebouncer(private val minIntervalMs: Long = 95L) {
    private val lastTriggerMap = HashMap<HudButtonAction, Long>()

    fun allowTrigger(action: HudButtonAction, nowMs: Long): Boolean {
        val prev = lastTriggerMap[action]
        if (prev != null && (nowMs - prev) < minIntervalMs) {
            return false
        }
        lastTriggerMap[action] = nowMs
        return true
    }

    fun reset() {
        lastTriggerMap.clear()
    }
}

/**
 * Update 11 + Update 12 + Update 13 Part 3: User-customizable HUD layout with per-button position/size/alpha,
 * safe anti-overlap clamping, camera sensitivity, safe button duplication, and Restore Defaults.
 */
data class HudCustomLayout(
    val buttonScale: Float = 1.0f,
    val buttonAlpha: Float = 0.92f,
    val cameraSensitivity: Float = 1.0f,
    val joystickScale: Float = 1.0f,
    val joystickOffset: HudControlOffset = HudControlOffset(),
    val actionClusterOffset: HudControlOffset = HudControlOffset(),
    val minimapOffset: HudControlOffset = HudControlOffset(),
    val summonBtnOffset: HudControlOffset = HudControlOffset(),
    val buttonSpacingDp: Float = 8f,
    val duplicateButtons: List<HudDuplicateButton> = emptyList(),
    val buttonConfigs: Map<HudButtonAction, HudButtonConfig> = emptyMap()
) {
    fun configFor(action: HudButtonAction): HudButtonConfig {
        val custom = buttonConfigs[action]
        if (custom != null) return custom.clamped()
        val base = HudButtonConfig.defaultFor(action)
        return base.copy(
            scale = if (action == HudButtonAction.JOYSTICK) joystickScale else base.scale * buttonScale,
            alpha = buttonAlpha
        ).clamped()
    }

    fun hasCustomPerButtonOverrides(): Boolean = buttonConfigs.isNotEmpty()

    fun updateButtonConfig(action: HudButtonAction, updater: (HudButtonConfig) -> HudButtonConfig): HudCustomLayout {
        val current = configFor(action)
        val updated = updater(current).clamped()
        val nextMap = HashMap(buttonConfigs)
        nextMap[action] = updated
        return copy(buttonConfigs = nextMap).clamped()
    }

    fun resetButtonConfig(action: HudButtonAction): HudCustomLayout {
        val nextMap = HashMap(buttonConfigs)
        nextMap.remove(action)
        return copy(buttonConfigs = nextMap).clamped()
    }

    fun clamped(): HudCustomLayout = HudCustomLayout(
        buttonScale = buttonScale.coerceIn(0.82f, 1.28f),
        buttonAlpha = buttonAlpha.coerceIn(0.45f, 1.0f),
        cameraSensitivity = cameraSensitivity.coerceIn(0.50f, 2.0f),
        joystickScale = joystickScale.coerceIn(0.82f, 1.28f),
        joystickOffset = joystickOffset.clamped(64f, 48f),
        actionClusterOffset = actionClusterOffset.clamped(64f, 48f),
        minimapOffset = minimapOffset.clamped(48f, 42f),
        summonBtnOffset = summonBtnOffset.clamped(72f, 48f),
        buttonSpacingDp = buttonSpacingDp.coerceIn(4f, 18f),
        duplicateButtons = duplicateButtons
            .filter { it.action.isSafeToDuplicate }
            .take(MAX_DUPLICATES)
            .map { it.clamped() },
        buttonConfigs = buttonConfigs.mapValues { (_, cfg) -> cfg.clamped() }
    )

    fun addDuplicate(action: HudButtonAction): HudCustomLayout {
        if (!action.isSafeToDuplicate || duplicateButtons.size >= MAX_DUPLICATES) return this
        val idx = duplicateButtons.size
        val nextId = "dup_${action.name.lowercase()}_${System.nanoTime() and 0xFFFF}_$idx"
        val offsetX = (0.36f + (idx % 3) * 0.14f).coerceIn(0.14f, 0.86f)
        val offsetY = (0.64f - (idx / 3) * 0.18f).coerceIn(0.22f, 0.82f)
        val newBtn = HudDuplicateButton(
            id = nextId,
            action = action,
            xFrac = offsetX,
            yFrac = offsetY,
            scale = buttonScale,
            alpha = buttonAlpha
        ).clamped()
        return copy(duplicateButtons = duplicateButtons + newBtn).clamped()
    }

    fun updateDuplicate(id: String, updater: (HudDuplicateButton) -> HudDuplicateButton): HudCustomLayout {
        return copy(
            duplicateButtons = duplicateButtons.map { btn ->
                if (btn.id == id) updater(btn).clamped() else btn
            }
        ).clamped()
    }

    fun removeDuplicate(id: String): HudCustomLayout {
        return copy(duplicateButtons = duplicateButtons.filterNot { it.id == id }).clamped()
    }

    fun restoreOriginal(): HudCustomLayout = DEFAULT

    companion object {
        const val MAX_DUPLICATES = 6
        val DEFAULT = HudCustomLayout()
    }
}

object HudLayoutPreferences {
    private const val PREFS_NAME = "iron_base_hud_layout_v11"

    fun load(context: Context): HudCustomLayout {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawDups = prefs.getString("dup_buttons_v12", "") ?: ""
        val parsedDups = deserializeDuplicates(rawDups)
        val rawBtnCfgs = prefs.getString("btn_configs_v13", "") ?: ""
        val parsedBtnCfgs = deserializeButtonConfigs(rawBtnCfgs)
        return HudCustomLayout(
            buttonScale = prefs.getFloat("btn_scale", 1.0f),
            buttonAlpha = prefs.getFloat("btn_alpha", 0.92f),
            cameraSensitivity = prefs.getFloat("cam_sens", 1.0f),
            joystickScale = prefs.getFloat("joy_scale", 1.0f),
            joystickOffset = HudControlOffset(prefs.getFloat("joy_x", 0f), prefs.getFloat("joy_y", 0f)),
            actionClusterOffset = HudControlOffset(prefs.getFloat("act_x", 0f), prefs.getFloat("act_y", 0f)),
            minimapOffset = HudControlOffset(prefs.getFloat("map_x", 0f), prefs.getFloat("map_y", 0f)),
            summonBtnOffset = HudControlOffset(prefs.getFloat("sum_x", 0f), prefs.getFloat("sum_y", 0f)),
            buttonSpacingDp = prefs.getFloat("btn_spacing_dp", 8f),
            duplicateButtons = parsedDups,
            buttonConfigs = parsedBtnCfgs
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
            .putFloat("btn_spacing_dp", safe.buttonSpacingDp)
            .putString("dup_buttons_v12", serializeDuplicates(safe.duplicateButtons))
            .putString("btn_configs_v13", serializeButtonConfigs(safe.buttonConfigs))
            .apply()
    }

    fun serializeButtonConfigs(map: Map<HudButtonAction, HudButtonConfig>): String {
        return map.values.joinToString(";") { c ->
            "${c.action.name}|${c.xFrac}|${c.yFrac}|${c.scale}|${c.alpha}"
        }
    }

    fun deserializeButtonConfigs(raw: String): Map<HudButtonAction, HudButtonConfig> {
        if (raw.isBlank()) return emptyMap()
        val out = LinkedHashMap<HudButtonAction, HudButtonConfig>()
        raw.split(";").forEach { entry ->
            val parts = entry.split("|")
            if (parts.size < 5) return@forEach
            val action = HudButtonAction.entries.firstOrNull { it.name == parts[0] } ?: return@forEach
            val x = parts[1].toFloatOrNull() ?: return@forEach
            val y = parts[2].toFloatOrNull() ?: return@forEach
            val sc = parts[3].toFloatOrNull() ?: 1.0f
            val al = parts[4].toFloatOrNull() ?: 0.94f
            out[action] = HudButtonConfig(action, x, y, sc, al).clamped()
        }
        return out
    }

    fun serializeDuplicates(list: List<HudDuplicateButton>): String {
        return list.joinToString(";") { b ->
            "${b.id}|${b.action.name}|${b.xFrac}|${b.yFrac}|${b.scale}|${b.alpha}"
        }
    }

    fun deserializeDuplicates(raw: String): List<HudDuplicateButton> {
        if (raw.isBlank()) return emptyList()
        return raw.split(";").mapNotNull { entry ->
            val parts = entry.split("|")
            if (parts.size < 6) return@mapNotNull null
            val action = HudButtonAction.entries.firstOrNull { it.name == parts[1] } ?: return@mapNotNull null
            if (!action.isSafeToDuplicate) return@mapNotNull null
            val x = parts[2].toFloatOrNull() ?: return@mapNotNull null
            val y = parts[3].toFloatOrNull() ?: return@mapNotNull null
            val sc = parts[4].toFloatOrNull() ?: 1.0f
            val al = parts[5].toFloatOrNull() ?: 0.90f
            HudDuplicateButton(parts[0], action, x, y, sc, al).clamped()
        }
    }
}
