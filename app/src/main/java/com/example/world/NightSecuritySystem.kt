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
    /** Physical roof/deck height of the supporting watchtower or building directly beneath this mount. */
    val structureTopY: Float = mountY - 0.55f,
    /** Supporting structure category ("WATCHTOWER_ROOF", "MAIN_GATE_ROOF", "COMMAND_HQ_ROOF"). */
    val baseStructureType: String = "WATCHTOWER_ROOF",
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

    /**
     * Update 14 Part 2 §1: Verifies that EVERY searchlight unit is physically mounted atop
     * an existing watchtower roof, Main Gate gantry roof, or the actual Command HQ roof
     * (zero floating spotlights in mid-air).
     */
    fun validateAllSearchlightMounts(): Boolean {
        val hw = BaseSectorsMetadata.BASE_HALF_W
        val hd = BaseSectorsMetadata.BASE_HALF_D
        val coreWatchtowers = listOf(
            -hw + 4f to -hd + 4f,
            hw - 4f to -hd + 4f,
            -hw + 4f to hd - 4f,
            hw - 4f to hd - 4f
        ) + BaseExpansionAndMosqueBuilder.EXPANDED_WATCHTOWERS

        for (spot in spotlights) {
            val pedestalHeight = spot.mountY - spot.structureTopY
            if (pedestalHeight < 0.35f || pedestalHeight > 0.75f) return false

            val onValidStructure = when (spot.baseStructureType) {
                "WATCHTOWER_ROOF" -> coreWatchtowers.any { (tx, tz) ->
                    hypot(spot.mountX - tx, spot.mountZ - tz) <= 1.2f &&
                        kotlin.math.abs(spot.structureTopY - WATCHTOWER_ROOF_TOP_Y) <= 0.15f
                }
                "MAIN_GATE_ROOF" -> {
                    spot.mountX in -13.5f..13.5f &&
                        spot.mountZ in 117.5f..122.5f &&
                        kotlin.math.abs(spot.structureTopY - MAIN_GATE_ROOF_TOP_Y) <= 0.15f
                }
                "COMMAND_HQ_ROOF" -> {
                    // Actual 3-story Command HQ roof footprint: cx=0, cz=-26, width=36 (-18..18), depth=15 (-33.5..-18.5)
                    spot.mountX in -17.5f..17.5f &&
                        spot.mountZ in -33.0f..-19.0f &&
                        kotlin.math.abs(spot.structureTopY - COMMAND_HQ_ROOF_TOP_Y) <= 0.15f
                }
                else -> false
            }
            if (!onValidStructure) return false
        }
        return spotlights.isNotEmpty()
    }

    /**
     * Update 13 Part 1 §5 + Update 14 Part 2 §1:
     * Strictly synchronized with the in-game [WorldTimeController] (never device system time):
     * - Daytime (06:25 .. 17:45): Strictly OFF (isNightSecurityActive = false, spotlightIntensity = 0f).
     * - Sunset transition (17:45 .. 19:00): Smooth gradual ramp 0 -> 1.
     * - Nighttime (19:00 .. 05:15): Fully active sweeping beams (head & beam rotate horizontally; base fixed).
     * - Sunrise transition (05:15 .. 06:25): Smooth gradual fade-out 1 -> 0.
     */
    fun update(dt: Float, nightFactor: Float, worldTimeHours: Float? = null) {
        val clampedDt = dt.coerceIn(0f, 0.25f)
        val nf = nightFactor.coerceIn(0f, 1f)

        val computedIntensity = if (worldTimeHours != null) {
            val h = ((worldTimeHours % 24f) + 24f) % 24f
            when {
                h >= 19.0f || h < 5.15f -> 1.0f
                h in 17.75f..19.0f -> smoothstep((h - 17.75f) / 1.25f)
                h in 5.15f..6.25f -> 1.0f - smoothstep((h - 5.15f) / 1.10f)
                else -> 0.0f // Strictly OFF during daytime (06:25 .. 17:45)
            }
        } else {
            if (nf > 0.30f) smoothstep(((nf - 0.30f) / 0.55f).coerceIn(0f, 1f)) else 0.0f
        }

        isNightSecurityActive = computedIntensity > 0.01f
        spotlightIntensity = if (isNightSecurityActive) computedIntensity.coerceIn(0f, 1f) else 0f

        if (isNightSecurityActive) {
            elapsedSec += clampedDt
        }

        for (s in spotlights) {
            val sweep = sin(elapsedSec * s.sweepSpeedRadSec + s.phaseOffsetRad)
            val pitchWave = sin(elapsedSec * (s.sweepSpeedRadSec * 0.63f) + s.phaseOffsetRad * 1.45f)
            s.currentYawDeg = s.baseYawDeg + sweep * s.sweepAmplitudeDeg
            s.currentPitchDownDeg = (s.basePitchDownDeg + pitchWave * 5.0f).coerceIn(14f, 44f)

            val yawRad = s.currentYawDeg * (PI / 180.0)
            val pitchRad = s.currentPitchDownDeg * (PI / 180.0)
            val cosP = cos(pitchRad).toFloat()
            s.dirX = sin(yawRad).toFloat() * cosP
            s.dirY = -sin(pitchRad).toFloat()
            s.dirZ = cos(yawRad).toFloat() * cosP
        }
    }

    /** Computes where a sweeping searchlight beam intersects ground plane y = 0f. */
    fun groundHitPoint(spot: NightSpotlightUnit): Pair<Float, Float> {
        val dy = (-spot.dirY).coerceAtLeast(0.15f)
        val distAlongBeam = (spot.mountY / dy).coerceIn(4f, 88f)
        return (spot.mountX + spot.dirX * distAlongBeam) to (spot.mountZ + spot.dirZ * distAlongBeam)
    }

    private fun smoothstep(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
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
            .filter { s -> hypot(s.mountX - refX, s.mountZ - refZ) < 165f }
            .take(maxCount)
    }

    companion object {
        const val WATCHTOWER_ROOF_TOP_Y = 11.01f
        const val MAIN_GATE_ROOF_TOP_Y = 8.67f
        const val COMMAND_HQ_ROOF_TOP_Y = 11.35f
        const val MOUNT_PEDESTAL_HEIGHT = 0.55f

        private fun buildSpotlights(): List<NightSpotlightUnit> {
            val hw = BaseSectorsMetadata.BASE_HALF_W
            val hd = BaseSectorsMetadata.BASE_HALF_D
            val wtMountY = WATCHTOWER_ROOF_TOP_Y + MOUNT_PEDESTAL_HEIGHT
            val gateMountY = MAIN_GATE_ROOF_TOP_Y + MOUNT_PEDESTAL_HEIGHT
            val hqMountY = COMMAND_HQ_ROOF_TOP_Y + MOUNT_PEDESTAL_HEIGHT

            return listOf(
                // 4 Core Corner Perimeter Watchtowers (bolted directly onto watchtower roof deck Y = 11.01f)
                NightSpotlightUnit(
                    id = "spot_nw_tower",
                    label = "NW Watchtower",
                    mountX = -hw + 4f, mountY = wtMountY, mountZ = -hd + 4f,
                    baseYawDeg = 42f, sweepAmplitudeDeg = 48f, sweepSpeedRadSec = 0.43f,
                    basePitchDownDeg = 22f, phaseOffsetRad = 0.0f,
                    structureTopY = WATCHTOWER_ROOF_TOP_Y, baseStructureType = "WATCHTOWER_ROOF"
                ),
                NightSpotlightUnit(
                    id = "spot_ne_tower",
                    label = "NE Watchtower",
                    mountX = hw - 4f, mountY = wtMountY, mountZ = -hd + 4f,
                    baseYawDeg = -42f, sweepAmplitudeDeg = 46f, sweepSpeedRadSec = 0.37f,
                    basePitchDownDeg = 23f, phaseOffsetRad = 1.25f,
                    structureTopY = WATCHTOWER_ROOF_TOP_Y, baseStructureType = "WATCHTOWER_ROOF"
                ),
                NightSpotlightUnit(
                    id = "spot_sw_tower",
                    label = "SW Watchtower",
                    mountX = -hw + 4f, mountY = wtMountY, mountZ = hd - 4f,
                    baseYawDeg = 138f, sweepAmplitudeDeg = 50f, sweepSpeedRadSec = 0.49f,
                    basePitchDownDeg = 22f, phaseOffsetRad = 2.45f,
                    structureTopY = WATCHTOWER_ROOF_TOP_Y, baseStructureType = "WATCHTOWER_ROOF"
                ),
                NightSpotlightUnit(
                    id = "spot_se_tower",
                    label = "SE Watchtower",
                    mountX = hw - 4f, mountY = wtMountY, mountZ = hd - 4f,
                    baseYawDeg = -138f, sweepAmplitudeDeg = 47f, sweepSpeedRadSec = 0.39f,
                    basePitchDownDeg = 24f, phaseOffsetRad = 3.65f,
                    structureTopY = WATCHTOWER_ROOF_TOP_Y, baseStructureType = "WATCHTOWER_ROOF"
                ),
                // Main Gate Gantry Searchlights (bolted onto Main Gate canopy roof Y = 8.67f, Z = 119.5f)
                NightSpotlightUnit(
                    id = "spot_gate_west",
                    label = "Main Gate West",
                    mountX = -9.2f, mountY = gateMountY, mountZ = 119.5f,
                    baseYawDeg = 14f, sweepAmplitudeDeg = 50f, sweepSpeedRadSec = 0.56f,
                    basePitchDownDeg = 25f, phaseOffsetRad = 0.72f,
                    structureTopY = MAIN_GATE_ROOF_TOP_Y, baseStructureType = "MAIN_GATE_ROOF"
                ),
                NightSpotlightUnit(
                    id = "spot_gate_east",
                    label = "Main Gate East",
                    mountX = 9.2f, mountY = gateMountY, mountZ = 119.5f,
                    baseYawDeg = -14f, sweepAmplitudeDeg = 48f, sweepSpeedRadSec = 0.47f,
                    basePitchDownDeg = 25f, phaseOffsetRad = 2.95f,
                    structureTopY = MAIN_GATE_ROOF_TOP_Y, baseStructureType = "MAIN_GATE_ROOF"
                ),
                // Command HQ Roof Searchlights — FIXED in Update 14! Bolted onto the ACTUAL HQ roof
                // (cx=0, cz=-26, Z in [-33.5..-18.5], roofTopY=11.35f) instead of floating over the parking lot!
                NightSpotlightUnit(
                    id = "spot_hq_west",
                    label = "HQ Roof West",
                    mountX = -14.5f, mountY = hqMountY, mountZ = -20.5f,
                    baseYawDeg = 24f, sweepAmplitudeDeg = 54f, sweepSpeedRadSec = 0.34f,
                    basePitchDownDeg = 24f, phaseOffsetRad = 1.85f,
                    structureTopY = COMMAND_HQ_ROOF_TOP_Y, baseStructureType = "COMMAND_HQ_ROOF"
                ),
                NightSpotlightUnit(
                    id = "spot_hq_east",
                    label = "HQ Roof East",
                    mountX = 14.5f, mountY = hqMountY, mountZ = -20.5f,
                    baseYawDeg = -24f, sweepAmplitudeDeg = 52f, sweepSpeedRadSec = 0.44f,
                    basePitchDownDeg = 24f, phaseOffsetRad = 4.30f,
                    structureTopY = COMMAND_HQ_ROOF_TOP_Y, baseStructureType = "COMMAND_HQ_ROOF"
                ),
                // Update 14 Expanded Perimeter Watchtower Searchlights (West Annex NW & East Logistics SE)
                NightSpotlightUnit(
                    id = "spot_west_annex_nw",
                    label = "West Annex NW Tower",
                    mountX = BaseExpansionAndMosqueBuilder.EXPANDED_MIN_X + 4f,
                    mountY = wtMountY,
                    mountZ = BaseExpansionAndMosqueBuilder.EXPANDED_MIN_Z + 4f,
                    baseYawDeg = 52f, sweepAmplitudeDeg = 46f, sweepSpeedRadSec = 0.41f,
                    basePitchDownDeg = 23f, phaseOffsetRad = 0.95f,
                    structureTopY = WATCHTOWER_ROOF_TOP_Y, baseStructureType = "WATCHTOWER_ROOF"
                ),
                NightSpotlightUnit(
                    id = "spot_east_logistics_se",
                    label = "East Logistics SE Tower",
                    mountX = BaseExpansionAndMosqueBuilder.EXPANDED_MAX_X - 4f,
                    mountY = wtMountY,
                    mountZ = BaseExpansionAndMosqueBuilder.EXPANDED_SOUTH_EAST_Z - 4f,
                    baseYawDeg = -132f, sweepAmplitudeDeg = 48f, sweepSpeedRadSec = 0.45f,
                    basePitchDownDeg = 24f, phaseOffsetRad = 2.15f,
                    structureTopY = WATCHTOWER_ROOF_TOP_Y, baseStructureType = "WATCHTOWER_ROOF"
                )
            )
        }
    }
}
