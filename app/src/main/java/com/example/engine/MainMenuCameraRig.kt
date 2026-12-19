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

        // Phase 10 + Update 15: Total duration of the live 3D multi-shot cinematic startup intro (seconds)
        const val INTRO_DURATION_SEC = 10.5f

        /**
         * Update 15 Part 3: 8-chapter live 3D cinematic intro tour over the ACTUAL existing military base,
         * transitioning smoothly with zero collisions into the Main Menu camera pose.
         */
        enum class IntroShotChapter(
            val index: Int,
            val startFrac: Float,
            val endFrac: Float,
            val labelEn: String,
            val labelAr: String
        ) {
            DESERT_OPENING(0, 0.000f, 0.125f, "DESERT HORIZON", "أفق الصحراء"),
            AERIAL_EXPANDED_WORLD(1, 0.125f, 0.250f, "EXPANDED BASE AERIAL", "لقطة جوية للقاعدة الموسعة"),
            PERIMETER_SECURITY(2, 0.250f, 0.375f, "PERIMETER WATCHTOWERS", "أسوار وأبراج الحراسة"),
            MAIN_GATE_CHECKPOINT(3, 0.375f, 0.500f, "MAIN GATE CHECKPOINT", "البوابة الرئيسية ونقطة التفتيش"),
            BASE_BUILDINGS(4, 0.500f, 0.625f, "HOSPITAL · REST · CANTEEN", "المستشفى والاستراحة والمطعم"),
            SOLDIER_DAILY_LIFE(5, 0.625f, 0.750f, "SOLDIER DAILY ROUTINES", "الحياة اليومية للجنود"),
            CENTRAL_PARADE_GROUND(6, 0.750f, 0.875f, "CENTRAL PARADE GROUND", "ساحة العرض المركزية"),
            COMMAND_HQ_HANDOFF(7, 0.875f, 1.000f, "COMMAND HEADQUARTERS", "مقر القيادة العامة")
        }

        fun shotChapterAt(progress01: Float): IntroShotChapter {
            val p = progress01.coerceIn(0f, 1f)
            return IntroShotChapter.entries.firstOrNull { p < it.endFrac } ?: IntroShotChapter.COMMAND_HQ_HANDOFF
        }

        private data class IntroKeyframe(
            val p: Float,
            val cx: Float,
            val cy: Float,
            val cz: Float,
            val tx: Float,
            val ty: Float,
            val tz: Float
        )

        /**
         * Update 15 Cinematic Startup Intro Camera over the ACTUAL existing 3D military base:
         * Smoothly traverses all 8 landmarks (Desert -> Expanded World -> Perimeter -> Main Gate ->
         * Base Buildings -> Soldier Daily Life -> Central Parade Ground -> Command HQ) and settles
         * directly into evaluatePose(0f) with zero discontinuity and guaranteed AABB clearance.
         */
        fun evaluateIntroPose(
            progress01: Float,
            isRtl: Boolean = false,
            staticColliders: List<AABB> = emptyList()
        ): MenuCameraPose {
            val p = progress01.coerceIn(0f, 1f)
            val endPose = evaluatePose(0f, isRtl, staticColliders)
            val s = if (isRtl) -1f else 1f

            val keys = arrayOf(
                IntroKeyframe(0.000f, -10f * s, 16.5f, 160f, 0f, 5.5f, 106f),
                IntroKeyframe(0.125f, -30f * s, 25.0f, 138f, -20f * s, 6.0f, 88f),
                IntroKeyframe(0.250f, -42f * s, 23.0f, 116f, -14f * s, 6.4f, 96f),
                IntroKeyframe(0.375f, -10f * s, 17.5f, 124f, 12f * s, 5.8f, 92f),
                IntroKeyframe(0.500f, 22f * s, 20.5f, 108f, 34f * s, 6.0f, 74f),
                IntroKeyframe(0.625f, 38f * s, 21.5f, 84f, 20f * s, 6.0f, 48f),
                IntroKeyframe(0.750f, 20f * s, 19.5f, 72f, 4f * s, 6.0f, 22f),
                IntroKeyframe(0.875f, 18f * s, 23.0f, 96f, -4f * s, 6.5f, 14f),
                IntroKeyframe(1.000f, endPose.camX, endPose.camY, endPose.camZ, endPose.targetX, endPose.targetY, endPose.targetZ)
            )

            // Find active keyframe segment and apply smoothstep easing for silky zero-jank camera motion
            var segIdx = 0
            while (segIdx < keys.lastIndex - 1 && p > keys[segIdx + 1].p) {
                segIdx++
            }
            val a = keys[segIdx]
            val b = keys[segIdx + 1]
            val localT = smoothstep(((p - a.p) / (b.p - a.p).coerceAtLeast(0.0001f)).coerceIn(0f, 1f))

            val rawX = a.cx + (b.cx - a.cx) * localT
            val rawY = a.cy + (b.cy - a.cy) * localT
            val rawZ = a.cz + (b.cz - a.cz) * localT
            val tgtX = a.tx + (b.tx - a.tx) * localT
            val tgtY = a.ty + (b.ty - a.ty) * localT
            val tgtZ = a.tz + (b.tz - a.tz) * localT

            var safeY = rawY.coerceAtLeast(14.0f)
            val safeX = rawX.coerceIn(-128f, 128f)
            val safeZ = rawZ.coerceIn(54f, 168f)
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

        /**
         * Update 15 Validator: Verifies the entire 3D intro camera trajectory maintains safe altitude
         * and never intersects any static world collider.
         */
        fun validateIntroCameraClearance(staticColliders: List<AABB>): Boolean {
            for (step in 0..100) {
                val pose = evaluateIntroPose(step / 100f, isRtl = false, staticColliders = staticColliders)
                if (pose.camY < 14.0f) return false
                for (box in staticColliders) {
                    if (pose.camX in box.minX..box.maxX &&
                        pose.camZ in box.minZ..box.maxZ &&
                        pose.camY <= box.maxY + 1.0f
                    ) {
                        return false
                    }
                }
            }
            return true
        }

        private fun smoothstep(t: Float): Float {
            val c = t.coerceIn(0f, 1f)
            return c * c * (3f - 2f * c)
        }
    }
}
