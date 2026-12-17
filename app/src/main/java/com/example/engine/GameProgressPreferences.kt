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
        val px = prefs.getFloat(KEY_PLAYER_X, 0f).coerceIn(-160f, 226f)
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
