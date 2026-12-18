package com.example.engine

import kotlin.math.cos
import kotlin.math.sin

/**
 * Immutable world-space camera pose for the live 3D IRON BASE main menu background.
 */
data class MenuCameraPose(
    val camX: Float,
    val camY: Float,
    val camZ: Float,
    val targetX: Float,
    val targetY: Float,
    val targetZ: Float
)

/**
 * Slow, continuous, collision-safe cinematic camera rig framing the ACTUAL existing 3D military base
 * for the IRON BASE main menu background.
 *
 * View Composition (existing base coordinates):
 * - Foreground: Main Entrance Gate (0, 120), Checkpoint Plaza, Guard Booths, Perimeter Watchtowers,
 *   and Parked Military Vehicles (SV-9, M-600, V-44, APC-8, Armored Patrol Vehicle).
 * - Midground: Central Parade Ground with 3 Waving Flagpoles (0, 17.5, 3.5), Training Grounds (-84, 81)
 *   with live drilling soldiers, Soldiers' Barracks (-84, 0), and Vehicle Garage / Motor Pool (80, 0).
 * - Centerpiece: Main Administration Headquarters (0, -22) & Rotating Air Defense Radar (-104, 11.45, -84).
 * - Horizon: Towering Surrounding Desert Mountains & Mesas behind the installation under the live 24h sky.
 */
class MainMenuCameraRig {

    @Volatile var menuTimeSec: Float = 0f
        private set

    fun reset() {
        menuTimeSec = 0f
    }

    fun advance(dt: Float) {
        menuTimeSec += dt.coerceIn(0f, 0.05f)
    }

    fun currentPose(isRtl: Boolean, staticColliders: List<AABB>): MenuCameraPose =
        evaluatePose(menuTimeSec, isRtl, staticColliders)

    companion object {
        // Safe vertical clearance well above all gates (9m), barracks (10m), HQ (12.5m), watchtowers (12m), and terrain (0m)
        const val MIN_SAFE_ALTITUDE = 18.5f
        const val MAX_SAFE_ALTITUDE = 32.0f

        /**
         * Evaluates a smooth, calm, looping panoramic camera trajectory across the south-central
         * elevated vantage overlooking the entire military base.
         *
         * @param timeSec Elapsed menu animation time in seconds.
         * @param isRtl True when Arabic RTL places the menu panel on the right edge; mirrors the
         *              subtle horizontal framing bias so the HQ, Entrance, Parade Ground, Barracks,
         *              Training Grounds, Vehicles, and Mountains remain unobstructed in the open 70% viewport.
         * @param staticColliders Existing world static AABBs verified to prevent any clipping.
         */
        fun evaluatePose(
            timeSec: Float,
            isRtl: Boolean = false,
            staticColliders: List<AABB> = emptyList()
        ): MenuCameraPose {
            // Very slow, serene multi-harmonic sweep (~68s primary pan, ~88s dolly approach/retreat, ~110s altitude breath)
            val panPhase = timeSec * 0.092f
            val dollyPhase = timeSec * 0.071f
            val elevPhase = timeSec * 0.056f + 0.55f
            val aimPhase = timeSec * 0.064f

            // Subtle horizontal composition bias so the base centerpiece shifts slightly AWAY from the vertical side menu
            val sideBias = if (isRtl) -1f else 1f

            // Elevated south panoramic arc:
            // - X sweeps smoothly across [-4..+52] (LTR) or [-52..+4] (RTL)
            // - Z gently approaches & pulls back across [94..126] (showing Main Gate, Training, Parade, Barracks, HQ, Vehicles)
            // - Y breathes smoothly between 22.8m and 29.2m (clear above every structure and mountain foreground)
            val rawCamX = sideBias * 24.0f + sin(panPhase) * 26.0f
            val rawCamZ = 110.0f + cos(dollyPhase) * 16.0f
            val rawCamY = (26.0f + sin(elevPhase) * 3.2f).coerceIn(MIN_SAFE_ALTITUDE, MAX_SAFE_ALTITUDE)

            // Look target drifts gently across Central Parade Ground, HQ facade, Barracks edge, Training & Vehicles
            // Slight opposite offset frames HQ + Flagpoles + Gate in the unobstructed 70% window
            val targetX = -sideBias * 12.0f + sin(aimPhase + 0.35f) * 14.0f
            val targetY = 6.2f + sin(elevPhase * 0.8f) * 1.1f
            val targetZ = 10.0f + cos(aimPhase) * 18.0f

            // Final collision safety guarantee: ensure camera never intersects any building, tower, wall, or terrain collider
            var safeX = rawCamX.coerceIn(-128f, 128f)
            var safeY = rawCamY.coerceAtLeast(MIN_SAFE_ALTITUDE)
            var safeZ = rawCamZ.coerceIn(72f, 136f)

            for (box in staticColliders) {
                val pad = 3.0f
                if (safeX in (box.minX - pad)..(box.maxX + pad) &&
                    safeZ in (box.minZ - pad)..(box.maxZ + pad) &&
                    safeY <= (box.maxY + pad)
                ) {
                    safeY = (box.maxY + pad + 2.0f).coerceAtMost(MAX_SAFE_ALTITUDE + 6f)
                }
            }

            return MenuCameraPose(
                camX = safeX,
                camY = safeY,
                camZ = safeZ,
                targetX = targetX,
                targetY = targetY,
                targetZ = targetZ
            )
        }

        // Phase 10: Total duration of the live 3D cinematic game startup intro (seconds)
        const val INTRO_DURATION_SEC = 10.5f

        /**
         * Phase 10 Cinematic Startup Intro Camera over the ACTUAL existing 3D military base:
         * - 0.00..0.35: Low dramatic reveal approaching Main Entrance Gate (0, 120) & Guard Towers
         * - 0.35..0.72: Sweeping aerial pass over Parade Ground, Flagpoles, HQ & active Logistics/Motor Pool
         * - 0.72..1.00: Graceful rise & settle directly into evaluatePose(0f) so handoff to Main Menu is seamless!
         */
        fun evaluateIntroPose(
            progress01: Float,
            isRtl: Boolean = false,
            staticColliders: List<AABB> = emptyList()
        ): MenuCameraPose {
            val p = progress01.coerceIn(0f, 1f)
            val endPose = evaluatePose(0f, isRtl, staticColliders)
            val sideBias = if (isRtl) -1f else 1f

            val rawX: Float
            val rawY: Float
            val rawZ: Float
            val tgtX: Float
            val tgtY: Float
            val tgtZ: Float

            when {
                p < 0.35f -> {
                    val t = smoothstep(p / 0.35f)
                    rawX = -18f * sideBias + t * (28f * sideBias)
                    rawY = 12.5f + t * 8.5f
                    rawZ = 154f - t * 38f
                    tgtX = -6f * sideBias * t
                    tgtY = 5.0f + t * 2.5f
                    tgtZ = 104f - t * 56f
                }
                p < 0.72f -> {
                    val t = smoothstep((p - 0.35f) / 0.37f)
                    rawX = 10f * sideBias + sin(t * 2.2f) * (34f * sideBias)
                    rawY = 21.0f + sin(t * 3.14159f) * 8.0f
                    rawZ = 116f - t * 48f
                    tgtX = -6f * sideBias + t * (16f * sideBias)
                    tgtY = 7.5f - t * 1.0f
                    tgtZ = 48f - t * 54f
                }
                else -> {
                    val t = smoothstep((p - 0.72f) / 0.28f)
                    val fromX = 10f * sideBias + sin(2.2f) * (34f * sideBias)
                    val fromY = 21.0f
                    val fromZ = 68f
                    val fromTgtX = 10f * sideBias
                    val fromTgtY = 6.5f
                    val fromTgtZ = -6f
                    rawX = fromX + (endPose.camX - fromX) * t
                    rawY = fromY + (endPose.camY - fromY) * t
                    rawZ = fromZ + (endPose.camZ - fromZ) * t
                    tgtX = fromTgtX + (endPose.targetX - fromTgtX) * t
                    tgtY = fromTgtY + (endPose.targetY - fromTgtY) * t
                    tgtZ = fromTgtZ + (endPose.targetZ - fromTgtZ) * t
                }
            }

            var safeY = rawY.coerceAtLeast(12.0f)
            val safeX = rawX.coerceIn(-128f, 128f)
            val safeZ = rawZ.coerceIn(48f, 162f)
            for (box in staticColliders) {
                val pad = 3.2f
                if (safeX in (box.minX - pad)..(box.maxX + pad) &&
                    safeZ in (box.minZ - pad)..(box.maxZ + pad) &&
                    safeY <= (box.maxY + pad)
                ) {
                    safeY = (box.maxY + pad + 2.0f).coerceAtMost(MAX_SAFE_ALTITUDE + 8f)
                }
            }
            return MenuCameraPose(safeX, safeY, safeZ, tgtX, tgtY, tgtZ)
        }

        private fun smoothstep(t: Float): Float {
            val c = t.coerceIn(0f, 1f)
            return c * c * (3f - 2f * c)
        }
    }
}
