package com.example.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Smoothly interpolated hierarchical pose for both the TPS Player and NPC Soldiers.
 * All limb angles are in degrees so transitions blend without snapping.
 */
data class HumanoidPose(
    var pelvisOffsetY: Float = 0f,
    var torsoPitchDeg: Float = 0f,
    var headYawDeg: Float = 0f,
    var headPitchDeg: Float = 0f,
    var leftLegPitchDeg: Float = 0f,
    var rightLegPitchDeg: Float = 0f,
    var leftArmPitchDeg: Float = 0f,
    var leftArmRollDeg: Float = 0f,
    var rightArmPitchDeg: Float = 0f,
    var rightArmRollDeg: Float = 0f
) {
    fun blendTowards(target: HumanoidPose, alpha: Float) {
        val a = alpha.coerceIn(0f, 1f)
        pelvisOffsetY += (target.pelvisOffsetY - pelvisOffsetY) * a
        torsoPitchDeg += (target.torsoPitchDeg - torsoPitchDeg) * a
        headYawDeg += (target.headYawDeg - headYawDeg) * a
        headPitchDeg += (target.headPitchDeg - headPitchDeg) * a
        leftLegPitchDeg += (target.leftLegPitchDeg - leftLegPitchDeg) * a
        rightLegPitchDeg += (target.rightLegPitchDeg - rightLegPitchDeg) * a
        leftArmPitchDeg += (target.leftArmPitchDeg - leftArmPitchDeg) * a
        leftArmRollDeg += (target.leftArmRollDeg - leftArmRollDeg) * a
        rightArmPitchDeg += (target.rightArmPitchDeg - rightArmPitchDeg) * a
        rightArmRollDeg += (target.rightArmRollDeg - rightArmRollDeg) * a
    }

    companion object {
        fun setIdle(out: HumanoidPose, time: Float, seed: Float, holdingWeapon: Boolean) {
            val breath = sin(time * 2.1f + seed) * 0.015f
            val look = sin(time * 0.65f + seed * 3.1f) * 22f
            out.pelvisOffsetY = breath
            out.torsoPitchDeg = 0f
            out.headYawDeg = look
            out.headPitchDeg = sin(time * 0.45f + seed) * 4f
            out.leftLegPitchDeg = 0f
            out.rightLegPitchDeg = 0f
            if (holdingWeapon) {
                out.leftArmPitchDeg = -46f
                out.leftArmRollDeg = 18f
                out.rightArmPitchDeg = -52f
                out.rightArmRollDeg = -10f
            } else {
                out.leftArmPitchDeg = sin(time * 1.4f + seed) * 3f
                out.leftArmRollDeg = 5f
                out.rightArmPitchDeg = -sin(time * 1.4f + seed) * 3f
                out.rightArmRollDeg = -5f
            }
        }

        fun setLocomotion(
            out: HumanoidPose,
            phase: Float,
            speedNorm: Float,
            isSprinting: Boolean,
            isCrouching: Boolean,
            holdingWeapon: Boolean
        ) {
            val amp = if (isCrouching) 24f else if (isSprinting) 46f else 32f
            val swing = sin(phase) * amp * speedNorm
            val bob = abs(sin(phase)) * (if (isSprinting) 0.075f else 0.045f) * speedNorm

            out.pelvisOffsetY = (if (isCrouching) -0.34f else 0f) + bob
            out.torsoPitchDeg = when {
                isCrouching -> 18f
                isSprinting -> 11f * speedNorm
                else -> 4f * speedNorm
            }
            out.headYawDeg = 0f
            out.headPitchDeg = if (isCrouching) -10f else 0f
            out.leftLegPitchDeg = swing + (if (isCrouching) -22f else 0f)
            out.rightLegPitchDeg = -swing + (if (isCrouching) -22f else 0f)

            if (holdingWeapon) {
                val sway = sin(phase) * 8f * speedNorm
                out.leftArmPitchDeg = -52f + sway
                out.leftArmRollDeg = 20f
                out.rightArmPitchDeg = -58f - sway * 0.6f
                out.rightArmRollDeg = -10f
            } else {
                out.leftArmPitchDeg = -swing * 0.78f
                out.leftArmRollDeg = 6f
                out.rightArmPitchDeg = swing * 0.78f
                out.rightArmRollDeg = -6f
            }
        }

        fun setJump(out: HumanoidPose, verticalVelocity: Float, holdingWeapon: Boolean) {
            val tuck = (verticalVelocity * 4.5f).coerceIn(-25f, 32f)
            out.pelvisOffsetY = 0.05f
            out.torsoPitchDeg = 8f
            out.headYawDeg = 0f
            out.headPitchDeg = -4f
            out.leftLegPitchDeg = -28f - tuck * 0.4f
            out.rightLegPitchDeg = 18f - tuck * 0.3f
            if (holdingWeapon) {
                out.leftArmPitchDeg = -58f
                out.leftArmRollDeg = 18f
                out.rightArmPitchDeg = -62f
                out.rightArmRollDeg = -10f
            } else {
                out.leftArmPitchDeg = -42f
                out.leftArmRollDeg = 16f
                out.rightArmPitchDeg = -34f
                out.rightArmRollDeg = -16f
            }
        }

        fun setSit(out: HumanoidPose, time: Float, seed: Float, holdingWeapon: Boolean) {
            out.pelvisOffsetY = -0.44f
            out.torsoPitchDeg = -4f
            out.headYawDeg = sin(time * 0.55f + seed) * 16f
            out.headPitchDeg = 2f
            out.leftLegPitchDeg = -84f
            out.rightLegPitchDeg = -84f
            if (holdingWeapon) {
                out.leftArmPitchDeg = -55f
                out.leftArmRollDeg = 16f
                out.rightArmPitchDeg = -55f
                out.rightArmRollDeg = -12f
            } else {
                out.leftArmPitchDeg = -40f
                out.leftArmRollDeg = 10f
                out.rightArmPitchDeg = -40f
                out.rightArmRollDeg = -10f
            }
        }

        /**
         * Crisp military hand-to-brow salute posture.
         */
        fun setSalute(out: HumanoidPose) {
            out.pelvisOffsetY = 0f
            out.torsoPitchDeg = -2f
            out.headYawDeg = 0f
            out.headPitchDeg = -3f
            out.leftLegPitchDeg = 0f
            out.rightLegPitchDeg = 0f
            out.leftArmPitchDeg = 0f
            out.leftArmRollDeg = 3f
            // Right arm raised cleanly to helmet brim
            out.rightArmPitchDeg = -142f
            out.rightArmRollDeg = -26f
        }

        /**
         * Physical training push-up exercise animation.
         */
        fun setPushup(out: HumanoidPose, phase: Float) {
            val press = (sin(phase) * 0.5f + 0.5f) // 0 = down, 1 = extended up
            out.pelvisOffsetY = -0.66f + press * 0.22f
            out.torsoPitchDeg = 76f - press * 14f
            out.headYawDeg = 0f
            out.headPitchDeg = -28f
            out.leftLegPitchDeg = 78f - press * 8f
            out.rightLegPitchDeg = 78f - press * 8f
            out.leftArmPitchDeg = -88f + press * 18f
            out.leftArmRollDeg = 18f
            out.rightArmPitchDeg = -88f + press * 18f
            out.rightArmRollDeg = -18f
        }

        /**
         * Standing overhead stretches / calisthenics.
         */
        fun setStretch(out: HumanoidPose, phase: Float) {
            val wave = sin(phase) * 0.5f + 0.5f
            out.pelvisOffsetY = -0.14f * (1f - wave)
            out.torsoPitchDeg = 14f * (1f - wave)
            out.headYawDeg = sin(phase * 0.5f) * 10f
            out.headPitchDeg = -10f * wave
            out.leftLegPitchDeg = -12f * (1f - wave)
            out.rightLegPitchDeg = -12f * (1f - wave)
            out.leftArmPitchDeg = -155f * wave - 18f
            out.leftArmRollDeg = 22f * wave
            out.rightArmPitchDeg = -155f * wave - 18f
            out.rightArmRollDeg = -22f * wave
        }

        /**
         * Coordinated formation standing at attention & march-in-place drill.
         */
        fun setFormationDrill(out: HumanoidPose, phase: Float, marching: Boolean) {
            if (!marching) {
                out.pelvisOffsetY = 0f
                out.torsoPitchDeg = -1f
                out.headYawDeg = 0f
                out.headPitchDeg = 0f
                out.leftLegPitchDeg = 0f
                out.rightLegPitchDeg = 0f
                out.leftArmPitchDeg = 0f
                out.leftArmRollDeg = 2f
                out.rightArmPitchDeg = 0f
                out.rightArmRollDeg = -2f
            } else {
                val swing = sin(phase) * 34f
                out.pelvisOffsetY = abs(sin(phase)) * 0.04f
                out.torsoPitchDeg = 0f
                out.headYawDeg = 0f
                out.headPitchDeg = 0f
                out.leftLegPitchDeg = swing
                out.rightLegPitchDeg = -swing
                out.leftArmPitchDeg = -swing * 0.85f
                out.leftArmRollDeg = 4f
                out.rightArmPitchDeg = swing * 0.85f
                out.rightArmRollDeg = -4f
            }
        }

        /**
         * Visual training range standing ready / resting stance (purely visual prop animation).
         */
        fun setRangeStance(out: HumanoidPose, readyPhase: Float) {
            val aim = (sin(readyPhase) > -0.15f)
            if (aim) {
                out.pelvisOffsetY = -0.05f
                out.torsoPitchDeg = 6f
                out.headYawDeg = 0f
                out.headPitchDeg = 4f
                out.leftLegPitchDeg = -10f
                out.rightLegPitchDeg = 12f
                out.leftArmPitchDeg = -76f
                out.leftArmRollDeg = 22f
                out.rightArmPitchDeg = -78f
                out.rightArmRollDeg = -8f
            } else {
                out.pelvisOffsetY = 0f
                out.torsoPitchDeg = 0f
                out.headYawDeg = sin(readyPhase * 0.7f) * 14f
                out.headPitchDeg = 0f
                out.leftLegPitchDeg = 0f
                out.rightLegPitchDeg = 0f
                out.leftArmPitchDeg = -42f
                out.leftArmRollDeg = 16f
                out.rightArmPitchDeg = -46f
                out.rightArmRollDeg = -10f
            }
        }

        /**
         * Group Leader / Supervisor posture with periodic inspection gestures.
         */
        fun setSupervising(out: HumanoidPose, time: Float, seed: Float) {
            val gesture = (sin(time * 0.9f + seed) > 0.55f)
            out.pelvisOffsetY = 0f
            out.torsoPitchDeg = -1f
            out.headYawDeg = sin(time * 0.85f + seed) * 32f
            out.headPitchDeg = 0f
            out.leftLegPitchDeg = 0f
            out.rightLegPitchDeg = 0f
            out.leftArmPitchDeg = -28f
            out.leftArmRollDeg = 10f
            out.rightArmPitchDeg = if (gesture) -72f else -14f
            out.rightArmRollDeg = if (gesture) -16f else -6f
        }
    }
}
