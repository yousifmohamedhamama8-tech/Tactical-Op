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
    val isAudioMuted: Boolean = false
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

    fun load(context: Context): SavedGameProgress {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hasSaved = prefs.getBoolean(KEY_HAS_SAVED, false)
        val px = prefs.getFloat(KEY_PLAYER_X, 0f).coerceIn(-160f, 160f)
        val py = prefs.getFloat(KEY_PLAYER_Y, 0f).coerceIn(0f, 12f)
        val pz = prefs.getFloat(KEY_PLAYER_Z, 104f).coerceIn(-140f, 152f)
        val yaw = prefs.getFloat(KEY_PLAYER_YAW, 180f)
        val sectorId = prefs.getString(KEY_SECTOR_ID, "main_entrance") ?: "main_entrance"
        val qualityName = prefs.getString(KEY_QUALITY, GraphicsQuality.HIGH.name)
        val quality = GraphicsQuality.entries.firstOrNull { it.name == qualityName } ?: GraphicsQuality.HIGH
        val muted = prefs.getBoolean(KEY_AUDIO_MUTED, false)
        return SavedGameProgress(
            hasSavedSession = hasSaved,
            playerX = px,
            playerY = py,
            playerZ = pz,
            playerYawDeg = yaw,
            sectorId = sectorId,
            graphicsQuality = quality,
            isAudioMuted = muted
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
        isAudioMuted: Boolean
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
            .apply()
    }

    fun saveSettingsOnly(
        context: Context,
        graphicsQuality: GraphicsQuality,
        isAudioMuted: Boolean
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_QUALITY, graphicsQuality.name)
            .putBoolean(KEY_AUDIO_MUTED, isAudioMuted)
            .apply()
    }
}
