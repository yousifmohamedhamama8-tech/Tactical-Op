package com.example.engine

import android.content.Context
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Phase 09 Dynamic Weather Conditions.
 * All conditions keep gameplay fully playable while visibly reacting across sky, lighting,
 * clouds, rain/dust particles, wet road reflections, wind sway, fog visibility, and audio.
 */
enum class WeatherCondition(
    val labelEn: String,
    val labelAr: String,
    val targetCloudCover: Float,
    val targetRain: Float,
    val targetFogBoost: Float,
    val targetDust: Float,
    val targetWind: Float,
    val targetSunDim: Float
) {
    CLEAR(
        labelEn = "Clear",
        labelAr = "صافي",
        targetCloudCover = 0.14f,
        targetRain = 0.0f,
        targetFogBoost = 0.0f,
        targetDust = 0.0f,
        targetWind = 0.16f,
        targetSunDim = 0.0f
    ),
    PARTLY_CLOUDY(
        labelEn = "Partly Cloudy",
        labelAr = "غائم جزئياً",
        targetCloudCover = 0.45f,
        targetRain = 0.0f,
        targetFogBoost = 0.0004f,
        targetDust = 0.0f,
        targetWind = 0.28f,
        targetSunDim = 0.14f
    ),
    OVERCAST(
        labelEn = "Overcast",
        labelAr = "غائم كلياً",
        targetCloudCover = 0.86f,
        targetRain = 0.0f,
        targetFogBoost = 0.0014f,
        targetDust = 0.0f,
        targetWind = 0.36f,
        targetSunDim = 0.42f
    ),
    LIGHT_RAIN(
        labelEn = "Light Rain",
        labelAr = "مطر خفيف",
        targetCloudCover = 0.80f,
        targetRain = 0.46f,
        targetFogBoost = 0.0022f,
        targetDust = 0.0f,
        targetWind = 0.45f,
        targetSunDim = 0.48f
    ),
    HEAVY_RAIN(
        labelEn = "Heavy Rain",
        labelAr = "مطر غزير",
        targetCloudCover = 0.96f,
        targetRain = 0.95f,
        targetFogBoost = 0.0038f,
        targetDust = 0.0f,
        targetWind = 0.72f,
        targetSunDim = 0.62f
    ),
    FOG(
        labelEn = "Fog",
        labelAr = "ضباب",
        targetCloudCover = 0.68f,
        targetRain = 0.0f,
        targetFogBoost = 0.0072f,
        targetDust = 0.0f,
        targetWind = 0.14f,
        targetSunDim = 0.38f
    ),
    DUST_STORM(
        labelEn = "Desert Dust Storm",
        labelAr = "عاصفة ترابية",
        targetCloudCover = 0.58f,
        targetRain = 0.0f,
        targetFogBoost = 0.0056f,
        targetDust = 0.90f,
        targetWind = 0.88f,
        targetSunDim = 0.46f
    ),
    WIND(
        labelEn = "Strong Wind",
        labelAr = "رياح قوية",
        targetCloudCover = 0.34f,
        targetRain = 0.0f,
        targetFogBoost = 0.0008f,
        targetDust = 0.24f,
        targetWind = 0.92f,
        targetSunDim = 0.12f
    )
}

/**
 * Persisted Dynamic Weather preferences (independent from WorldTimeController!).
 */
data class WeatherSettings(
    val dynamicWeatherEnabled: Boolean = true,
    val autoWeatherChanges: Boolean = true,
    val selectedCondition: WeatherCondition = WeatherCondition.PARTLY_CLOUDY,
    val weatherIntensity: Float = 0.75f,
    val rainIntensityScale: Float = 0.85f,
    val windIntensityScale: Float = 0.75f
)

object WeatherPreferences {
    private const val PREFS_NAME = "base_command_prefs"
    private const val KEY_WEATHER_ENABLED = "phase09_weather_enabled"
    private const val KEY_WEATHER_AUTO = "phase09_weather_auto"
    private const val KEY_WEATHER_COND = "phase09_weather_condition"
    private const val KEY_WEATHER_INTENSITY = "phase09_weather_intensity"
    private const val KEY_RAIN_INTENSITY = "u12_rain_intensity_scale"
    private const val KEY_WIND_INTENSITY = "u12_wind_intensity_scale"

    fun load(context: Context): WeatherSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(KEY_WEATHER_ENABLED, true)
        val auto = prefs.getBoolean(KEY_WEATHER_AUTO, true)
        val condName = prefs.getString(KEY_WEATHER_COND, WeatherCondition.PARTLY_CLOUDY.name)
        val cond = WeatherCondition.entries.firstOrNull { it.name == condName } ?: WeatherCondition.PARTLY_CLOUDY
        val intensity = prefs.getFloat(KEY_WEATHER_INTENSITY, 0.75f).coerceIn(0.2f, 1.0f)
        val rainScale = prefs.getFloat(KEY_RAIN_INTENSITY, 0.85f).coerceIn(0.1f, 1.0f)
        val windScale = prefs.getFloat(KEY_WIND_INTENSITY, 0.75f).coerceIn(0.1f, 1.0f)
        return WeatherSettings(
            dynamicWeatherEnabled = enabled,
            autoWeatherChanges = auto,
            selectedCondition = cond,
            weatherIntensity = intensity,
            rainIntensityScale = rainScale,
            windIntensityScale = windScale
        )
    }

    fun save(context: Context, settings: WeatherSettings) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_WEATHER_ENABLED, settings.dynamicWeatherEnabled)
            .putBoolean(KEY_WEATHER_AUTO, settings.autoWeatherChanges)
            .putString(KEY_WEATHER_COND, settings.selectedCondition.name)
            .putFloat(KEY_WEATHER_INTENSITY, settings.weatherIntensity.coerceIn(0.2f, 1.0f))
            .putFloat(KEY_RAIN_INTENSITY, settings.rainIntensityScale.coerceIn(0.1f, 1.0f))
            .putFloat(KEY_WIND_INTENSITY, settings.windIntensityScale.coerceIn(0.1f, 1.0f))
            .apply()
    }
}

/**
 * Smoothly interpolated runtime weather parameters consumed by shaders, renderer particles,
 * flag animation, lighting modulation, audio, and Commander Mode.
 */
data class WeatherRenderSample(
    val activeCondition: WeatherCondition,
    val dynamicWeatherEnabled: Boolean,
    val cloudCover: Float,
    val rainIntensity: Float,
    val rainWetness: Float,
    val fogDensityBoost: Float,
    val dustIntensity: Float,
    val windStrength: Float,
    val sunDimFactor: Float,
    val windFlagWaveAmp: Float,
    val puddleCoverage: Float = 0f,
    val cloudShadowFactor: Float = 0f
)

/**
 * Manages the Phase 09 + Update 12 Physical Dynamic Weather System completely independently from the 24-hour clock.
 * Disabling Dynamic Weather cleanly halts weather transitions & particles while preserving game time.
 */
class DynamicWeatherController(initialSettings: WeatherSettings = WeatherSettings()) {
    @Volatile var dynamicWeatherEnabled: Boolean = initialSettings.dynamicWeatherEnabled
    @Volatile var autoWeatherChanges: Boolean = initialSettings.autoWeatherChanges
    @Volatile var activeCondition: WeatherCondition = initialSettings.selectedCondition
    @Volatile var weatherIntensity: Float = initialSettings.weatherIntensity.coerceIn(0.2f, 1.0f)
    @Volatile var rainIntensityScale: Float = initialSettings.rainIntensityScale.coerceIn(0.1f, 1.0f)
    @Volatile var windIntensityScale: Float = initialSettings.windIntensityScale.coerceIn(0.1f, 1.0f)

    // Smoothly blended runtime state (zero harsh pops)
    @Volatile var cloudCover: Float = initialSettings.selectedCondition.targetCloudCover; private set
    @Volatile var rainIntensity: Float = initialSettings.selectedCondition.targetRain * initialSettings.weatherIntensity * initialSettings.rainIntensityScale; private set
    @Volatile var rainWetness: Float = if (initialSettings.selectedCondition.targetRain > 0.1f) 0.5f else 0f; private set
    @Volatile var puddleCoverage: Float = if (initialSettings.selectedCondition.targetRain > 0.1f) 0.4f else 0f; private set
    @Volatile var fogDensityBoost: Float = initialSettings.selectedCondition.targetFogBoost * initialSettings.weatherIntensity; private set
    @Volatile var dustIntensity: Float = initialSettings.selectedCondition.targetDust * initialSettings.weatherIntensity; private set
    @Volatile var windStrength: Float = initialSettings.selectedCondition.targetWind * initialSettings.windIntensityScale; private set
    @Volatile var sunDimFactor: Float = initialSettings.selectedCondition.targetSunDim * initialSettings.weatherIntensity; private set

    private var autoCycleTimerSec: Float = 0f
    private var autoSequenceIdx: Int = 0

    // Natural desert-base weather progression sequence
    private val autoSequence = listOf(
        WeatherCondition.PARTLY_CLOUDY,
        WeatherCondition.CLEAR,
        WeatherCondition.WIND,
        WeatherCondition.OVERCAST,
        WeatherCondition.LIGHT_RAIN,
        WeatherCondition.PARTLY_CLOUDY,
        WeatherCondition.DUST_STORM,
        WeatherCondition.CLEAR,
        WeatherCondition.FOG,
        WeatherCondition.HEAVY_RAIN
    )

    fun applySettings(settings: WeatherSettings) {
        dynamicWeatherEnabled = settings.dynamicWeatherEnabled
        autoWeatherChanges = settings.autoWeatherChanges
        activeCondition = settings.selectedCondition
        weatherIntensity = settings.weatherIntensity.coerceIn(0.2f, 1.0f)
        rainIntensityScale = settings.rainIntensityScale.coerceIn(0.1f, 1.0f)
        windIntensityScale = settings.windIntensityScale.coerceIn(0.1f, 1.0f)
        if (!dynamicWeatherEnabled) {
            clearActiveEffectsImmediate()
        }
    }

    fun snapshotSettings(): WeatherSettings = WeatherSettings(
        dynamicWeatherEnabled = dynamicWeatherEnabled,
        autoWeatherChanges = autoWeatherChanges,
        selectedCondition = activeCondition,
        weatherIntensity = weatherIntensity,
        rainIntensityScale = rainIntensityScale,
        windIntensityScale = windIntensityScale
    )

    fun setEnabled(enabled: Boolean) {
        dynamicWeatherEnabled = enabled
        if (!enabled) {
            clearActiveEffectsImmediate()
        }
    }

    fun setAutoChanges(auto: Boolean) {
        autoWeatherChanges = auto
        autoCycleTimerSec = 0f
    }

    fun selectManualCondition(condition: WeatherCondition) {
        activeCondition = condition
        autoCycleTimerSec = 0f
    }

    fun setIntensity(intensity: Float) {
        weatherIntensity = intensity.coerceIn(0.2f, 1.0f)
    }

    fun setRainIntensity(scale: Float) {
        rainIntensityScale = scale.coerceIn(0.1f, 1.0f)
    }

    fun setWindIntensity(scale: Float) {
        windIntensityScale = scale.coerceIn(0.1f, 1.0f)
    }

    fun resetWeather() {
        applySettings(WeatherSettings())
        clearActiveEffectsImmediate()
        autoCycleTimerSec = 0f
    }

    private fun clearActiveEffectsImmediate() {
        rainIntensity = 0f
        dustIntensity = 0f
        fogDensityBoost = 0f
        sunDimFactor = 0f
        rainWetness = 0f
        puddleCoverage = 0f
        cloudCover = WeatherCondition.CLEAR.targetCloudCover
        windStrength = WeatherCondition.CLEAR.targetWind
    }

    fun update(dtSeconds: Float) {
        if (dtSeconds <= 0f) return
        if (!dynamicWeatherEnabled) {
            val fade = 1f - exp(-3.5f * dtSeconds)
            cloudCover += (WeatherCondition.CLEAR.targetCloudCover - cloudCover) * fade
            rainIntensity += (0f - rainIntensity) * fade
            rainWetness += (0f - rainWetness) * fade
            puddleCoverage += (0f - puddleCoverage) * fade
            fogDensityBoost += (0f - fogDensityBoost) * fade
            dustIntensity += (0f - dustIntensity) * fade
            windStrength += (WeatherCondition.CLEAR.targetWind - windStrength) * fade
            sunDimFactor += (0f - sunDimFactor) * fade
            return
        }

        if (autoWeatherChanges) {
            autoCycleTimerSec += dtSeconds
            // Automatic weather shift every 135 real-world seconds (~2.25 minutes)
            if (autoCycleTimerSec >= AUTO_CHANGE_INTERVAL_SEC) {
                autoCycleTimerSec = 0f
                autoSequenceIdx = (autoSequenceIdx + 1) % autoSequence.size
                activeCondition = autoSequence[autoSequenceIdx]
            }
        }

        val scale = weatherIntensity.coerceIn(0.2f, 1.0f)
        val rainScale = rainIntensityScale.coerceIn(0.1f, 1.0f)
        val windScale = windIntensityScale.coerceIn(0.1f, 1.0f)
        val cond = activeCondition
        val targetCloud = (cond.targetCloudCover * (0.65f + 0.35f * scale)).coerceIn(0.08f, 0.98f)
        val targetRain = (cond.targetRain * scale * rainScale).coerceIn(0f, 1f)
        val targetFog = (cond.targetFogBoost * scale).coerceIn(0f, 0.0085f)
        val targetDust = (cond.targetDust * scale * (0.55f + 0.45f * windScale)).coerceIn(0f, 1f)
        val targetWind = (cond.targetWind * (0.45f + 0.55f * scale) * windScale).coerceIn(0.08f, 1f)
        val targetSunDim = (cond.targetSunDim * scale).coerceIn(0f, 0.68f)

        val blend = 1f - exp(-0.48f * dtSeconds)
        cloudCover += (targetCloud - cloudCover) * blend
        rainIntensity += (targetRain - rainIntensity) * blend
        fogDensityBoost += (targetFog - fogDensityBoost) * blend
        dustIntensity += (targetDust - dustIntensity) * blend
        windStrength += (targetWind - windStrength) * blend
        sunDimFactor += (targetSunDim - sunDimFactor) * blend

        // Roads & roofs get wet quickly in rain and dry gradually; puddles accumulate & linger slightly longer
        val wetTarget = if (rainIntensity > 0.06f) (0.45f + rainIntensity * 0.55f).coerceIn(0f, 1f) else 0f
        val wetRate = if (wetTarget > rainWetness) 0.38f else 0.085f
        rainWetness += (wetTarget - rainWetness) * (1f - exp(-wetRate * dtSeconds))

        val puddleTarget = if (rainIntensity > 0.14f) ((rainIntensity - 0.10f) * 1.12f).coerceIn(0f, 1f) else 0f
        val puddleRate = if (puddleTarget > puddleCoverage) 0.24f else 0.055f
        puddleCoverage += (puddleTarget - puddleCoverage) * (1f - exp(-puddleRate * dtSeconds))
    }

    fun sample(): WeatherRenderSample {
        val effectiveCondition = if (dynamicWeatherEnabled) activeCondition else WeatherCondition.CLEAR
        val cloudShadow = if (dynamicWeatherEnabled) ((cloudCover - 0.28f) / 0.72f).coerceIn(0f, 1f) else 0f
        return WeatherRenderSample(
            activeCondition = effectiveCondition,
            dynamicWeatherEnabled = dynamicWeatherEnabled,
            cloudCover = cloudCover,
            rainIntensity = if (dynamicWeatherEnabled) rainIntensity else 0f,
            rainWetness = if (dynamicWeatherEnabled) rainWetness else 0f,
            fogDensityBoost = if (dynamicWeatherEnabled) fogDensityBoost else 0f,
            dustIntensity = if (dynamicWeatherEnabled) dustIntensity else 0f,
            windStrength = windStrength,
            sunDimFactor = if (dynamicWeatherEnabled) sunDimFactor else 0f,
            windFlagWaveAmp = 0.65f + windStrength * 1.65f,
            puddleCoverage = if (dynamicWeatherEnabled) puddleCoverage else 0f,
            cloudShadowFactor = cloudShadow
        )
    }

    /**
     * Combines base time-of-day lighting with live weather atmosphere without ever mutating the clock.
     */
    fun modulateLighting(base: WorldLightingSample): WorldLightingSample {
        val s = sample()
        if (!s.dynamicWeatherEnabled) return base

        val dim = 1f - s.sunDimFactor * 0.65f
        val overcastTint = floatArrayOf(
            0.52f * (1f - base.nightFactor * 0.72f),
            0.55f * (1f - base.nightFactor * 0.70f),
            0.59f * (1f - base.nightFactor * 0.64f)
        )
        val dustTint = floatArrayOf(
            0.78f * (1f - base.nightFactor * 0.78f),
            0.64f * (1f - base.nightFactor * 0.80f),
            0.46f * (1f - base.nightFactor * 0.82f)
        )

        val cloudBlend = ((s.cloudCover - 0.35f) / 0.65f).coerceIn(0f, 0.72f)
        val dustBlend = (s.dustIntensity * 0.68f).coerceIn(0f, 0.72f)

        val modZenith = blendRgb(blendRgb(base.skyZenith, overcastTint, cloudBlend), dustTint, dustBlend)
        val modHorizon = blendRgb(blendRgb(base.skyHorizon, overcastTint, cloudBlend * 0.85f), dustTint, dustBlend * 0.92f)
        val modFogColor = blendRgb(blendRgb(base.fogColor, overcastTint, cloudBlend * 0.75f), dustTint, dustBlend * 0.95f)
        val modFogDensity = (base.fogDensity + s.fogDensityBoost).coerceIn(0.0012f, 0.0115f)

        return base.copy(
            sunIntensity = (base.sunIntensity * dim).coerceAtLeast(0.42f),
            skyZenith = modZenith,
            skyHorizon = modHorizon,
            fogColor = modFogColor,
            fogDensity = modFogDensity
        )
    }

    private fun blendRgb(a: FloatArray, b: FloatArray, t: Float): FloatArray {
        val c = t.coerceIn(0f, 1f)
        return floatArrayOf(
            a[0] + (b[0] - a[0]) * c,
            a[1] + (b[1] - a[1]) * c,
            a[2] + (b[2] - a[2]) * c
        )
    }

    companion object {
        const val AUTO_CHANGE_INTERVAL_SEC = 135f

        /**
         * Computes deterministic raindrop or dust mote offset around the camera for lightweight GPU rendering.
         */
        fun particleOffsetAroundCamera(
            index: Int,
            timeSec: Float,
            isRain: Boolean,
            windStrength: Float,
            outPos: FloatArray
        ) {
            val seed = index * 17.31f + 3.17f
            val h1 = sin(seed * 12.9898f) * 43758.547f
            val h2 = sin(seed * 78.233f) * 43758.547f
            val h3 = sin(seed * 37.719f) * 43758.547f
            val r1 = h1 - kotlin.math.floor(h1)
            val r2 = h2 - kotlin.math.floor(h2)
            val r3 = h3 - kotlin.math.floor(h3)

            if (isRain) {
                val span = 30f
                val fallSpeed = 16.5f + r3 * 6.0f
                val yCycle = (r2 * 18f - timeSec * fallSpeed) % 18f
                val py = if (yCycle < 0f) yCycle + 18f else yCycle
                val driftX = (timeSec * windStrength * 3.8f) % span
                var px = (r1 * span + driftX) % span - span * 0.5f
                var pz = (r3 * span) - span * 0.5f
                if (px > span * 0.5f) px -= span
                outPos[0] = px
                outPos[1] = py - 2.0f
                outPos[2] = pz
            } else {
                val span = 34f
                val speed = 6.5f + windStrength * 8.5f + r3 * 3.5f
                val xCycle = (r1 * span + timeSec * speed) % span - span * 0.5f
                val zCycle = (r3 * span + sin(timeSec * 0.8f + seed) * 1.4f) % span - span * 0.5f
                val py = 0.6f + r2 * 9.5f + cos(timeSec * 1.4f + seed) * 0.5f
                outPos[0] = xCycle
                outPos[1] = py
                outPos[2] = zCycle
            }
        }
    }
}
