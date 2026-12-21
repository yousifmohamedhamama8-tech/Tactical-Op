package com.example.engine

import android.content.Context
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Natural continuous stages across the 24-hour military base day-night cycle.
 */
enum class WorldTimePeriod(val labelEn: String, val labelAr: String) {
    EARLY_MORNING("Early Morning", "الصباح الباكر"),
    MORNING("Early Morning", "الصباح الباكر"),
    NOON("Noon", "الظهر"),
    AFTERNOON("Afternoon", "العصر"),
    SUNSET("Evening", "المساء"),
    EVENING("Evening", "المساء"),
    NIGHT("Evening", "المساء")
}

/**
 * Smoothly interpolated lighting, sky, shadow, and atmosphere parameters for any
 * continuous hour in [0.0f, 24.0f).
 */
data class WorldLightingSample(
    val hourOfDay: Float,
    val period: WorldTimePeriod,
    val sunDir: FloatArray,
    val sunColor: FloatArray,
    val sunIntensity: Float,
    val skyZenith: FloatArray,
    val skyHorizon: FloatArray,
    val groundAmbient: FloatArray,
    val fogColor: FloatArray,
    val fogDensity: Float,
    val nightFactor: Float,
    val isNightRoutineWindow: Boolean,
    val isLunchRoutineWindow: Boolean,
    val isMorningFormationWindow: Boolean = false,
    val moonDir: FloatArray = floatArrayOf(-0.45f, 0.55f, -0.35f)
)

/**
 * Persisted time configuration stored in SharedPreferences so automatic/manual mode,
 * pause state, and selected hour survive app restarts cleanly.
 */
data class TimeControlSettings(
    val autoProgressionEnabled: Boolean = true,
    val isPaused: Boolean = false,
    val worldTimeHours: Float = WorldTimeController.DEFAULT_START_HOURS,
    val worldDayNumber: Int = 1
)

object TimePreferences {
    private const val PREFS_NAME = "base_command_prefs"
    private const val KEY_AUTO_TIME = "time_auto_progression"
    private const val KEY_PAUSED = "time_paused"
    private const val KEY_WORLD_HOURS = "time_world_hours"
    private const val KEY_WORLD_DAY = "time_world_day"

    fun load(context: Context): TimeControlSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val auto = prefs.getBoolean(KEY_AUTO_TIME, true)
        val paused = prefs.getBoolean(KEY_PAUSED, false)
        val hours = prefs.getFloat(KEY_WORLD_HOURS, WorldTimeController.DEFAULT_START_HOURS).coerceIn(0f, 23.99f)
        val day = prefs.getInt(KEY_WORLD_DAY, 1).coerceAtLeast(1)
        return TimeControlSettings(
            autoProgressionEnabled = auto,
            isPaused = paused,
            worldTimeHours = hours,
            worldDayNumber = day
        )
    }

    fun save(context: Context, settings: TimeControlSettings) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_AUTO_TIME, settings.autoProgressionEnabled)
            .putBoolean(KEY_PAUSED, settings.isPaused)
            .putFloat(KEY_WORLD_HOURS, normalizeHours(settings.worldTimeHours))
            .putInt(KEY_WORLD_DAY, settings.worldDayNumber.coerceAtLeast(1))
            .apply()
    }

    fun normalizeHours(hours: Float): Float {
        var h = hours % 24f
        if (h < 0f) h += 24f
        return h
    }
}

/**
 * Phase 06 + Phase 09 Continuous 24-Hour World Clock & Smooth Atmosphere Interpolator.
 *
 * Exact Real-World Cycle Specification (Phase 09):
 * - Daytime (06:00 -> 18:00, 12 game hours) = 900.0 real-world seconds (15 real minutes)
 * - Nighttime (18:00 -> 06:00, 12 game hours) = 900.0 real-world seconds (15 real minutes)
 * - Full 24-Hour Day-Night Cycle = 1800.0 real-world seconds (30 real minutes)
 * - Uses real elapsed delta time (independent of FPS) and is never altered by weather changes.
 */
class WorldTimeController(
    initialHours: Float = DEFAULT_START_HOURS,
    initialDay: Int = 1,
    initialAuto: Boolean = true,
    initialPaused: Boolean = false
) {
    private var preciseWorldTimeHours: Double = TimePreferences.normalizeHours(initialHours).toDouble()
    @Volatile var worldTimeHours: Float = TimePreferences.normalizeHours(initialHours)
        private set
    @Volatile var worldDayNumber: Int = initialDay.coerceAtLeast(1)
        private set
    @Volatile var autoProgressionEnabled: Boolean = initialAuto
    @Volatile var isPaused: Boolean = initialPaused

    /**
     * Exact real-time progression rate (Part 8):
     * 1440 in-game minutes / 3600 real seconds = 0.4 in-game minutes per real second.
     * -> 4 equal periods x 15 real minutes (900.0 real seconds) = 60.0 real minutes (3600.0s).
     */
    @Volatile var gameMinutesPerRealSecond: Float = EXACT_GAME_MINUTES_PER_REAL_SECOND

    fun applySettings(settings: TimeControlSettings) {
        autoProgressionEnabled = settings.autoProgressionEnabled
        isPaused = settings.isPaused
        val norm = TimePreferences.normalizeHours(settings.worldTimeHours)
        preciseWorldTimeHours = norm.toDouble()
        worldTimeHours = norm
        worldDayNumber = settings.worldDayNumber.coerceAtLeast(1)
    }

    fun snapshotSettings(): TimeControlSettings = TimeControlSettings(
        autoProgressionEnabled = autoProgressionEnabled,
        isPaused = isPaused,
        worldTimeHours = worldTimeHours,
        worldDayNumber = worldDayNumber
    )

    fun setManualTimeHours(hours: Float) {
        val norm = TimePreferences.normalizeHours(hours)
        preciseWorldTimeHours = norm.toDouble()
        worldTimeHours = norm
    }

    fun resetToDefaultTime() {
        preciseWorldTimeHours = DEFAULT_START_HOURS.toDouble()
        worldTimeHours = DEFAULT_START_HOURS
        worldDayNumber = 1
        isPaused = false
    }

    fun selectPreset(preset: TimeOfDay) {
        preciseWorldTimeHours = preset.defaultHours.toDouble()
        worldTimeHours = preset.defaultHours
    }

    /**
     * Advances the world clock strictly by real elapsed time [dtSeconds] (never frame count)
     * using Double internal accumulation to eliminate multi-thousand-frame Float drift.
     */
    fun update(dtSeconds: Float) {
        if (!autoProgressionEnabled || isPaused || dtSeconds <= 0f) return
        val deltaHours = (dtSeconds.toDouble() * gameMinutesPerRealSecond.toDouble()) / 60.0
        var next = preciseWorldTimeHours + deltaHours
        if (next >= 24.0 - 1e-9) {
            val daysWrapped = ((next + 1e-9) / 24.0).toInt().coerceAtLeast(1)
            worldDayNumber += daysWrapped
            next = (next - daysWrapped * 24.0).coerceAtLeast(0.0)
        }
        preciseWorldTimeHours = next
        worldTimeHours = next.toFloat()
    }

    fun isDaytime(): Boolean = worldTimeHours >= DAY_START_HOUR && worldTimeHours < NIGHT_START_HOUR

    fun currentPeriod(): WorldTimePeriod = periodForHour(worldTimeHours)

    fun formattedClock24(): String = formatClock24(worldTimeHours)

    fun formattedWorldDate(): String = formatWorldDate(worldDayNumber)

    fun sampleLighting(): WorldLightingSample = evaluateLighting(worldTimeHours)

    fun nearestPreset(): TimeOfDay = presetForHour(worldTimeHours)

    companion object {
        // Part 8: Exact 60-minute real-world daily cycle divided into 4 equal 15-minute (900s) periods:
        // Early Morning (15m), Midday (15m), Afternoon (15m), Evening (15m) -> 3600s total.
        const val PERIOD_REAL_SECONDS = 900f
        const val EARLY_MORNING_REAL_SECONDS = PERIOD_REAL_SECONDS
        const val MIDDAY_REAL_SECONDS = PERIOD_REAL_SECONDS
        const val AFTERNOON_REAL_SECONDS = PERIOD_REAL_SECONDS
        const val EVENING_REAL_SECONDS = PERIOD_REAL_SECONDS
        const val DAYTIME_REAL_SECONDS = PERIOD_REAL_SECONDS * 2f      // 1800s (30 min: 06:00..18:00)
        const val NIGHTTIME_REAL_SECONDS = PERIOD_REAL_SECONDS * 2f    // 1800s (30 min: 18:00..06:00)
        const val FULL_CYCLE_REAL_SECONDS = DAYTIME_REAL_SECONDS + NIGHTTIME_REAL_SECONDS // 3600s = 60 min
        const val EXACT_GAME_MINUTES_PER_REAL_SECOND = 1440f / FULL_CYCLE_REAL_SECONDS    // 0.4f
        const val DEFAULT_START_HOURS = 7.25f

        const val DAY_START_HOUR = 6.0f
        const val NIGHT_START_HOUR = 18.0f

        // Routine windows aligned naturally to military daily schedule
        const val MORNING_FORMATION_START_HOUR = 6.75f
        const val MORNING_FORMATION_END_HOUR = 8.25f
        const val MIDDAY_DEPARTURE_HOUR = 11.50f
        const val LUNCH_START_HOUR = 14.25f
        const val AFTERNOON_DINING_START_HOUR = 14.25f
        const val LUNCH_END_HOUR = 17.50f
        const val NIGHT_ROUTINE_START_HOUR = 20.00f
        const val NIGHT_ROUTINE_END_HOUR = 5.50f
        const val MORNING_BUGLE_LEAD_SECONDS = 5.0f
        const val EVENING_RETURN_LEAD_SECONDS = 10.0f

        fun isMorningFormationWindow(hours: Float): Boolean {
            val h = TimePreferences.normalizeHours(hours)
            return h >= MORNING_FORMATION_START_HOUR && h < MORNING_FORMATION_END_HOUR
        }

        fun isLunchWindow(hours: Float): Boolean {
            val h = TimePreferences.normalizeHours(hours)
            return h >= LUNCH_START_HOUR && h < LUNCH_END_HOUR
        }

        fun isNightRoutineWindow(hours: Float): Boolean {
            val h = TimePreferences.normalizeHours(hours)
            return h >= NIGHT_ROUTINE_START_HOUR || h < NIGHT_ROUTINE_END_HOUR
        }

        /**
         * Part 4: Returns the exact real-time seconds remaining until scheduled morning start
         * ([MORNING_FORMATION_START_HOUR]) at [gameMinutesPerRealSecond]. Returns 0f if already
         * at or past morning start (up to midday), or wraps cleanly across midnight.
         */
        fun secondsUntilMorningStart(
            hours: Float,
            gameMinutesPerRealSecond: Float = EXACT_GAME_MINUTES_PER_REAL_SECOND
        ): Float {
            val h = TimePreferences.normalizeHours(hours)
            if (h >= MORNING_FORMATION_START_HOUR && h < MIDDAY_DEPARTURE_HOUR) return 0f
            val rate = gameMinutesPerRealSecond.coerceAtLeast(0.001f)
            val remainingHours = if (h < MORNING_FORMATION_START_HOUR) {
                MORNING_FORMATION_START_HOUR - h
            } else {
                (24f - h) + MORNING_FORMATION_START_HOUR
            }
            return (remainingHours * 60f) / rate
        }

        /**
         * Part 4: Returns true when the world clock is within [leadSeconds] (default exact 5.0s)
         * immediately prior to scheduled morning start ([MORNING_FORMATION_START_HOUR]).
         */
        fun isWithinMorningBugleLeadWindow(
            hours: Float,
            gameMinutesPerRealSecond: Float = EXACT_GAME_MINUTES_PER_REAL_SECOND,
            leadSeconds: Float = MORNING_BUGLE_LEAD_SECONDS
        ): Boolean {
            val h = TimePreferences.normalizeHours(hours)
            if (h >= MORNING_FORMATION_START_HOUR) return false
            val remSec = secondsUntilMorningStart(h, gameMinutesPerRealSecond)
            return remSec in 0f..(leadSeconds + 0.05f)
        }

        /**
         * Returns the exact real-time seconds remaining until [NIGHT_ROUTINE_START_HOUR] (20:00)
         * at the current progression speed [gameMinutesPerRealSecond]. Returns 0f if already at or past evening bedtime.
         */
        fun secondsUntilEveningSleep(
            hours: Float,
            gameMinutesPerRealSecond: Float = EXACT_GAME_MINUTES_PER_REAL_SECOND
        ): Float {
            val h = TimePreferences.normalizeHours(hours)
            if (isNightRoutineWindow(h)) return 0f
            val rate = gameMinutesPerRealSecond.coerceAtLeast(0.001f)
            val remainingHours = (NIGHT_ROUTINE_START_HOUR - h).coerceAtLeast(0f)
            return (remainingHours * 60f) / rate
        }

        /**
         * Part 10: Returns true when the world clock is within [leadSeconds] (default exact 10.0s)
         * prior to scheduled evening bedtime ([NIGHT_ROUTINE_START_HOUR]) or already in night time.
         */
        fun isWithinEveningReturnLeadWindow(
            hours: Float,
            gameMinutesPerRealSecond: Float = EXACT_GAME_MINUTES_PER_REAL_SECOND,
            leadSeconds: Float = EVENING_RETURN_LEAD_SECONDS
        ): Boolean {
            val h = TimePreferences.normalizeHours(hours)
            if (isNightRoutineWindow(h)) return true
            if (h < MORNING_FORMATION_START_HOUR) return false
            return secondsUntilEveningSleep(h, gameMinutesPerRealSecond) <= (leadSeconds + 0.05f)
        }

        fun periodForHour(hours: Float): WorldTimePeriod {
            val h = TimePreferences.normalizeHours(hours)
            return when {
                h < 5.25f -> WorldTimePeriod.NIGHT
                h < 6.75f -> WorldTimePeriod.EARLY_MORNING
                h < 11.5f -> WorldTimePeriod.MORNING
                h < 13.75f -> WorldTimePeriod.NOON
                h < 17.0f -> WorldTimePeriod.AFTERNOON
                h < 18.75f -> WorldTimePeriod.SUNSET
                h < 20.0f -> WorldTimePeriod.EVENING
                else -> WorldTimePeriod.NIGHT
            }
        }

        fun presetForHour(hours: Float): TimeOfDay {
            val h = TimePreferences.normalizeHours(hours)
            return when {
                h in 5.5f..10.5f -> TimeOfDay.MORNING
                h in 10.5f..16.25f -> TimeOfDay.MIDDAY
                h in 16.25f..19.25f -> TimeOfDay.GOLDEN_HOUR
                else -> TimeOfDay.DUSK_OPS
            }
        }

        fun formatClock24(hours: Float): String {
            val h = TimePreferences.normalizeHours(hours)
            val totalMinutes = (h * 60f).toInt() % (24 * 60)
            val hh = totalMinutes / 60
            val mm = totalMinutes % 60
            return String.format(java.util.Locale.US, "%02d:%02d", hh, mm)
        }

        fun formatWorldDate(dayNumber: Int): String {
            val safeDay = dayNumber.coerceAtLeast(1)
            val monthNames = arrayOf("APR", "MAY", "JUN", "JUL", "AUG", "SEP")
            val zeroBased = safeDay - 1
            val monthIdx = (zeroBased / 30) % monthNames.size
            val dayOfMonth = (zeroBased % 30) + 1
            return String.format(java.util.Locale.US, "DAY %02d · %02d %s 2026", safeDay, dayOfMonth, monthNames[monthIdx])
        }

        private data class LightingKeyframe(
            val hour: Float,
            val sunColor: FloatArray,
            val sunIntensity: Float,
            val skyZenith: FloatArray,
            val skyHorizon: FloatArray,
            val groundAmbient: FloatArray,
            val fogColor: FloatArray,
            val fogDensity: Float,
            val nightFactor: Float
        )

        private val KEYFRAMES = listOf(
            // 00:00 — Deep Moonlit Night
            LightingKeyframe(
                hour = 0.0f,
                sunColor = floatArrayOf(0.38f, 0.48f, 0.76f),
                sunIntensity = 0.64f,
                skyZenith = floatArrayOf(0.02f, 0.04f, 0.10f),
                skyHorizon = floatArrayOf(0.09f, 0.13f, 0.22f),
                groundAmbient = floatArrayOf(0.06f, 0.08f, 0.11f),
                fogColor = floatArrayOf(0.08f, 0.11f, 0.18f),
                fogDensity = 0.0028f,
                nightFactor = 1.0f
            ),
            // 04:45 — Pre-Dawn Night
            LightingKeyframe(
                hour = 4.75f,
                sunColor = floatArrayOf(0.45f, 0.54f, 0.80f),
                sunIntensity = 0.72f,
                skyZenith = floatArrayOf(0.03f, 0.055f, 0.125f),
                skyHorizon = floatArrayOf(0.12f, 0.16f, 0.26f),
                groundAmbient = floatArrayOf(0.08f, 0.10f, 0.14f),
                fogColor = floatArrayOf(0.10f, 0.13f, 0.21f),
                fogDensity = 0.0027f,
                nightFactor = 0.94f
            ),
            // 06:00 — Early Morning Sunrise
            LightingKeyframe(
                hour = 6.0f,
                sunColor = floatArrayOf(1.0f, 0.76f, 0.50f),
                sunIntensity = 2.35f,
                skyZenith = floatArrayOf(0.20f, 0.36f, 0.62f),
                skyHorizon = floatArrayOf(0.91f, 0.68f, 0.48f),
                groundAmbient = floatArrayOf(0.27f, 0.25f, 0.22f),
                fogColor = floatArrayOf(0.80f, 0.67f, 0.55f),
                fogDensity = 0.0023f,
                nightFactor = 0.25f
            ),
            // 07:30 — Crisp Morning
            LightingKeyframe(
                hour = 7.5f,
                sunColor = floatArrayOf(1.0f, 0.93f, 0.82f),
                sunIntensity = 3.10f,
                skyZenith = floatArrayOf(0.22f, 0.45f, 0.76f),
                skyHorizon = floatArrayOf(0.76f, 0.83f, 0.88f),
                groundAmbient = floatArrayOf(0.32f, 0.30f, 0.27f),
                fogColor = floatArrayOf(0.74f, 0.80f, 0.85f),
                fogDensity = 0.0020f,
                nightFactor = 0.08f
            ),
            // 12:00 — Bright High Noon
            LightingKeyframe(
                hour = 12.0f,
                sunColor = floatArrayOf(1.0f, 0.98f, 0.93f),
                sunIntensity = 3.60f,
                skyZenith = floatArrayOf(0.16f, 0.42f, 0.78f),
                skyHorizon = floatArrayOf(0.68f, 0.80f, 0.91f),
                groundAmbient = floatArrayOf(0.36f, 0.35f, 0.32f),
                fogColor = floatArrayOf(0.68f, 0.78f, 0.88f),
                fogDensity = 0.0017f,
                nightFactor = 0.0f
            ),
            // 15:30 — Warm Clear Afternoon
            LightingKeyframe(
                hour = 15.5f,
                sunColor = floatArrayOf(1.0f, 0.91f, 0.78f),
                sunIntensity = 3.35f,
                skyZenith = floatArrayOf(0.18f, 0.40f, 0.72f),
                skyHorizon = floatArrayOf(0.78f, 0.80f, 0.82f),
                groundAmbient = floatArrayOf(0.34f, 0.31f, 0.27f),
                fogColor = floatArrayOf(0.76f, 0.76f, 0.77f),
                fogDensity = 0.0019f,
                nightFactor = 0.0f
            ),
            // 17:45 — Golden Hour Sunset
            LightingKeyframe(
                hour = 17.75f,
                sunColor = floatArrayOf(1.0f, 0.71f, 0.42f),
                sunIntensity = 3.00f,
                skyZenith = floatArrayOf(0.18f, 0.31f, 0.56f),
                skyHorizon = floatArrayOf(0.89f, 0.64f, 0.44f),
                groundAmbient = floatArrayOf(0.32f, 0.24f, 0.19f),
                fogColor = floatArrayOf(0.82f, 0.62f, 0.46f),
                fogDensity = 0.0024f,
                nightFactor = 0.48f
            ),
            // 19:15 — Evening Twilight
            LightingKeyframe(
                hour = 19.25f,
                sunColor = floatArrayOf(0.66f, 0.50f, 0.62f),
                sunIntensity = 1.25f,
                skyZenith = floatArrayOf(0.06f, 0.10f, 0.23f),
                skyHorizon = floatArrayOf(0.34f, 0.25f, 0.34f),
                groundAmbient = floatArrayOf(0.14f, 0.13f, 0.17f),
                fogColor = floatArrayOf(0.22f, 0.20f, 0.28f),
                fogDensity = 0.0026f,
                nightFactor = 0.80f
            ),
            // 20:30 — Nightfall
            LightingKeyframe(
                hour = 20.5f,
                sunColor = floatArrayOf(0.38f, 0.48f, 0.76f),
                sunIntensity = 0.65f,
                skyZenith = floatArrayOf(0.02f, 0.04f, 0.10f),
                skyHorizon = floatArrayOf(0.09f, 0.13f, 0.22f),
                groundAmbient = floatArrayOf(0.06f, 0.08f, 0.11f),
                fogColor = floatArrayOf(0.08f, 0.11f, 0.18f),
                fogDensity = 0.0028f,
                nightFactor = 1.0f
            ),
            // 24:00 — Wrap to Midnight
            LightingKeyframe(
                hour = 24.0f,
                sunColor = floatArrayOf(0.38f, 0.48f, 0.76f),
                sunIntensity = 0.64f,
                skyZenith = floatArrayOf(0.02f, 0.04f, 0.10f),
                skyHorizon = floatArrayOf(0.09f, 0.13f, 0.22f),
                groundAmbient = floatArrayOf(0.06f, 0.08f, 0.11f),
                fogColor = floatArrayOf(0.08f, 0.11f, 0.18f),
                fogDensity = 0.0028f,
                nightFactor = 1.0f
            )
        )

        fun evaluateLighting(hoursRaw: Float): WorldLightingSample {
            val h = TimePreferences.normalizeHours(hoursRaw)

            // Find surrounding keyframes
            var k0 = KEYFRAMES.first()
            var k1 = KEYFRAMES.last()
            for (i in 0 until KEYFRAMES.size - 1) {
                if (h >= KEYFRAMES[i].hour && h <= KEYFRAMES[i + 1].hour) {
                    k0 = KEYFRAMES[i]
                    k1 = KEYFRAMES[i + 1]
                    break
                }
            }
            val span = (k1.hour - k0.hour).coerceAtLeast(0.001f)
            val tRaw = ((h - k0.hour) / span).coerceIn(0f, 1f)
            val t = tRaw * tRaw * (3f - 2f * tRaw) // Smoothstep interpolation

            val sunDir = computeCelestialDirection(h)
            val moonDir = computeMoonDirection(h)

            return WorldLightingSample(
                hourOfDay = h,
                period = periodForHour(h),
                sunDir = sunDir,
                sunColor = lerpVec3(k0.sunColor, k1.sunColor, t),
                sunIntensity = k0.sunIntensity + (k1.sunIntensity - k0.sunIntensity) * t,
                skyZenith = lerpVec3(k0.skyZenith, k1.skyZenith, t),
                skyHorizon = lerpVec3(k0.skyHorizon, k1.skyHorizon, t),
                groundAmbient = lerpVec3(k0.groundAmbient, k1.groundAmbient, t),
                fogColor = lerpVec3(k0.fogColor, k1.fogColor, t),
                fogDensity = k0.fogDensity + (k1.fogDensity - k0.fogDensity) * t,
                nightFactor = (k0.nightFactor + (k1.nightFactor - k0.nightFactor) * t).coerceIn(0f, 1f),
                isNightRoutineWindow = isNightRoutineWindow(h),
                isLunchRoutineWindow = isLunchWindow(h),
                isMorningFormationWindow = isMorningFormationWindow(h),
                moonDir = moonDir
            )
        }

        private fun computeMoonDirection(h: Float): FloatArray {
            val nightHours = if (h >= 18.0f) (h - 18.0f) else (h + 6.0f)
            val nightFrac = (nightHours / 12.0f).coerceIn(0f, 1f)
            val arcRad = nightFrac * PI
            val mx = -cos(arcRad).toFloat() * 0.72f
            val my = (sin(arcRad).toFloat() * 0.62f + 0.22f).coerceIn(0.20f, 0.85f)
            val mz = -0.34f + nightFrac * 0.16f
            val len = sqrt(mx * mx + my * my + mz * mz).coerceAtLeast(1e-4f)
            return floatArrayOf(mx / len, my / len, mz / len)
        }

        /**
         * Computes a realistic continuous celestial light vector:
         * - Daytime (05:30..18:45): Sun rises in the East (+X), peaks high at Noon (+Y), sets in the West (-X).
         * - Nighttime: Moonlight arches gracefully across the night sky so shadows never invert below ground.
         */
        private fun computeCelestialDirection(h: Float): FloatArray {
            val dir = if (h in 5.5f..18.75f) {
                val dayFrac = ((h - 5.5f) / (18.75f - 5.5f)).coerceIn(0f, 1f)
                val arcRad = dayFrac * PI
                val sx = cos(arcRad).toFloat() * 0.88f
                val sy = (sin(arcRad).toFloat() * 0.86f + 0.16f).coerceIn(0.16f, 0.96f)
                val sz = 0.34f - dayFrac * 0.14f
                floatArrayOf(sx, sy, sz)
            } else {
                val nightHours = if (h >= 18.75f) (h - 18.75f) else (h + 24f - 18.75f)
                val nightFrac = (nightHours / (24f - 18.75f + 5.5f)).coerceIn(0f, 1f)
                val arcRad = nightFrac * PI
                val mx = -cos(arcRad).toFloat() * 0.65f
                val my = (sin(arcRad).toFloat() * 0.56f + 0.24f).coerceIn(0.24f, 0.80f)
                val mz = -0.36f + nightFrac * 0.16f
                floatArrayOf(mx, my, mz)
            }
            val len = sqrt(dir[0] * dir[0] + dir[1] * dir[1] + dir[2] * dir[2]).coerceAtLeast(1e-4f)
            dir[0] /= len
            dir[1] /= len
            dir[2] /= len
            return dir
        }

        private fun lerpVec3(a: FloatArray, b: FloatArray, t: Float): FloatArray = floatArrayOf(
            a[0] + (b[0] - a[0]) * t,
            a[1] + (b[1] - a[1]) * t,
            a[2] + (b[2] - a[2]) * t
        )
    }
}
