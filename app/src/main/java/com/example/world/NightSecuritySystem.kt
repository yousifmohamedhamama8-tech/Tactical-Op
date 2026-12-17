package com.example.world

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Phase 10: Night Base Security Rotating Spotlights System.
 *
 * Manages 8 high-mounted sweeping security searchlights mounted on existing perimeter watchtowers,
 * HQ roof corners, and the Main Gate gantry:
 * - Strictly synchronized with WorldTimeController (auto-activates when nightFactor > 0.22f, OFF during day).
 * - Smooth sinusoidal yaw & gentle downward pitch scanning across perimeter zones and base roads.
 * - Exposes world position + unit beam direction for both real-time PBR shader ground illumination
 *   and translucent 3D volumetric light cones.
 */
data class NightSpotlightUnit(
    val id: String,
    val label: String,
    val mountX: Float,
    val mountY: Float,
    val mountZ: Float,
    val baseYawDeg: Float,
    val sweepAmplitudeDeg: Float,
    val sweepSpeedRadSec: Float,
    val basePitchDownDeg: Float,
    val phaseOffsetRad: Float,
    var currentYawDeg: Float = baseYawDeg,
    var currentPitchDownDeg: Float = basePitchDownDeg,
    var dirX: Float = 0f,
    var dirY: Float = -0.45f,
    var dirZ: Float = 0.89f
)

class NightSecuritySystem {

    val spotlights: List<NightSpotlightUnit> = buildSpotlights()

    @Volatile var isNightSecurityActive: Boolean = false
        private set
    @Volatile var spotlightIntensity: Float = 0f
        private set
    @Volatile var elapsedSec: Float = 0f
        private set

    init {
        update(0.016f, nightFactor = 0f)
    }

    fun activeSpotlightCount(): Int = if (isNightSecurityActive) spotlights.size else 0

    fun update(dt: Float, nightFactor: Float) {
        val clampedDt = dt.coerceIn(0f, 0.1f)
        elapsedSec += clampedDt
        val nf = nightFactor.coerceIn(0f, 1f)
        isNightSecurityActive = nf > 0.22f
        spotlightIntensity = if (isNightSecurityActive) {
            ((nf - 0.22f) / 0.78f).coerceIn(0f, 1f)
        } else {
            0f
        }

        for (s in spotlights) {
            val sweep = sin(elapsedSec * s.sweepSpeedRadSec + s.phaseOffsetRad)
            val pitchWave = sin(elapsedSec * (s.sweepSpeedRadSec * 0.65f) + s.phaseOffsetRad * 1.4f)
            s.currentYawDeg = s.baseYawDeg + sweep * s.sweepAmplitudeDeg
            s.currentPitchDownDeg = (s.basePitchDownDeg + pitchWave * 5.5f).coerceIn(14f, 44f)

            val yawRad = s.currentYawDeg * (PI / 180.0)
            val pitchRad = s.currentPitchDownDeg * (PI / 180.0)
            val cosP = cos(pitchRad).toFloat()
            s.dirX = sin(yawRad).toFloat() * cosP
            s.dirY = -sin(pitchRad).toFloat()
            s.dirZ = cos(yawRad).toFloat() * cosP
        }
    }

    /**
     * Returns up to [maxCount] nearest active spotlights relative to camera/player reference point
     * for real-time PBR shader dynamic illumination. Returns empty list during daytime.
     */
    fun getNearestActiveSpotlights(refX: Float, refZ: Float, maxCount: Int = 2): List<NightSpotlightUnit> {
        if (!isNightSecurityActive || spotlightIntensity <= 0.01f) return emptyList()
        return spotlights
            .sortedBy { s ->
                val dx = s.mountX - refX
                val dz = s.mountZ - refZ
                dx * dx + dz * dz
            }
            .filter { s -> hypot(s.mountX - refX, s.mountZ - refZ) < 155f }
            .take(maxCount)
    }

    companion object {
        private fun buildSpotlights(): List<NightSpotlightUnit> {
            val hw = BaseSectorsMetadata.BASE_HALF_W
            val hd = BaseSectorsMetadata.BASE_HALF_D
            return listOf(
                // 4 Corner Perimeter Watchtowers (mounted atop watchtower roof deck Y = 10.6f)
                NightSpotlightUnit(
                    id = "spot_nw_tower",
                    label = "NW Watchtower",
                    mountX = -hw + 4f, mountY = 10.6f, mountZ = -hd + 4f,
                    baseYawDeg = 42f, sweepAmplitudeDeg = 46f, sweepSpeedRadSec = 0.42f,
                    basePitchDownDeg = 22f, phaseOffsetRad = 0.0f
                ),
                NightSpotlightUnit(
                    id = "spot_ne_tower",
                    label = "NE Watchtower",
                    mountX = hw - 4f, mountY = 10.6f, mountZ = -hd + 4f,
                    baseYawDeg = -42f, sweepAmplitudeDeg = 46f, sweepSpeedRadSec = 0.38f,
                    basePitchDownDeg = 22f, phaseOffsetRad = 1.1f
                ),
                NightSpotlightUnit(
                    id = "spot_sw_tower",
                    label = "SW Watchtower",
                    mountX = -hw + 4f, mountY = 10.6f, mountZ = hd - 4f,
                    baseYawDeg = 138f, sweepAmplitudeDeg = 46f, sweepSpeedRadSec = 0.45f,
                    basePitchDownDeg = 23f, phaseOffsetRad = 2.2f
                ),
                NightSpotlightUnit(
                    id = "spot_se_tower",
                    label = "SE Watchtower",
                    mountX = hw - 4f, mountY = 10.6f, mountZ = hd - 4f,
                    baseYawDeg = -138f, sweepAmplitudeDeg = 46f, sweepSpeedRadSec = 0.40f,
                    basePitchDownDeg = 23f, phaseOffsetRad = 3.3f
                ),
                // Main Gate Gantry Searchlights (2 sweeping South approach & checkpoint plaza)
                NightSpotlightUnit(
                    id = "spot_gate_west",
                    label = "Main Gate West",
                    mountX = -9.2f, mountY = 8.4f, mountZ = 119.5f,
                    baseYawDeg = 12f, sweepAmplitudeDeg = 48f, sweepSpeedRadSec = 0.52f,
                    basePitchDownDeg = 25f, phaseOffsetRad = 0.6f
                ),
                NightSpotlightUnit(
                    id = "spot_gate_east",
                    label = "Main Gate East",
                    mountX = 9.2f, mountY = 8.4f, mountZ = 119.5f,
                    baseYawDeg = -12f, sweepAmplitudeDeg = 48f, sweepSpeedRadSec = 0.48f,
                    basePitchDownDeg = 25f, phaseOffsetRad = 2.8f
                ),
                // HQ Roof Perimeter Searchlights (sweeping Central Parade Ground & Spine Roads)
                NightSpotlightUnit(
                    id = "spot_hq_west",
                    label = "HQ Roof West",
                    mountX = -14.5f, mountY = 10.8f, mountZ = -6.5f,
                    baseYawDeg = 24f, sweepAmplitudeDeg = 52f, sweepSpeedRadSec = 0.36f,
                    basePitchDownDeg = 24f, phaseOffsetRad = 1.7f
                ),
                NightSpotlightUnit(
                    id = "spot_hq_east",
                    label = "HQ Roof East",
                    mountX = 14.5f, mountY = 10.8f, mountZ = -6.5f,
                    baseYawDeg = -24f, sweepAmplitudeDeg = 52f, sweepSpeedRadSec = 0.41f,
                    basePitchDownDeg = 24f, phaseOffsetRad = 4.1f
                )
            )
        }
    }
}
