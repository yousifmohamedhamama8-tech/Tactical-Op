package com.example.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Explicit Third-Person Animation State Machine states for the Player Character.
 * Every transition smoothly blends through [HumanoidPose.blendTowards] with zero snapping.
 */
enum class PlayerAnimState(val displayLabel: String) {
    IDLE("IDLE"),
    TURN_IN_PLACE("TURN"),
    WALK("WALK"),
    RUN("RUN"),
    SPRINT("SPRINT"),
    JUMP("AIRBORNE"),
    LANDING("LANDING"),
    CROUCH_IDLE("CROUCH"),
    CROUCH_WALK("CROUCH WALK"),
    SIT("SEATED"),
    STAND_UP("STANDING UP"),
    AIMING("AIMING"),
    RELOADING("RELOADING"),
    INTERACT_DOOR("INTERACTING"),
    VEHICLE_TRANSITION("BOARDING"),
    DRIVING("DRIVING"),
    OPERATING_CONSOLE("CONSOLE OPS"),
    MAINTENANCE_INSPECT("MAINTENANCE"),
    CLIMBING_STAIRS("CLIMBING"),
    SALUTING("SALUTING"),
    WALK_BACKWARD("WALK BACK"),
    COMMANDER_INSPECT("INSPECTING")
}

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
    var rightArmRollDeg: Float = 0f,
    var bodyLayPitchDeg: Float = 0f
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
        bodyLayPitchDeg += (target.bodyLayPitchDeg - bodyLayPitchDeg) * a
    }

    companion object {
        fun setIdle(out: HumanoidPose, time: Float, seed: Float, holdingWeapon: Boolean) {
            val breath = sin(time * 2.1f + seed) * 0.015f
            val look = sin(time * 0.65f + seed * 3.1f) * 22f
            out.bodyLayPitchDeg = 0f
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

        /**
         * Stationary turning animation with subtle foot pivot and head lead into the turn.
         */
        fun setTurnInPlace(out: HumanoidPose, turnRateDegPerSec: Float, time: Float, holdingWeapon: Boolean) {
            val dir = turnRateDegPerSec.coerceIn(-180f, 180f) / 180f
            val step = sin(time * 9.5f) * 14f * abs(dir)
            out.pelvisOffsetY = -0.025f * abs(dir)
            out.torsoPitchDeg = 2f
            out.headYawDeg = (dir * 26f).coerceIn(-28f, 28f)
            out.headPitchDeg = 0f
            out.leftLegPitchDeg = step
            out.rightLegPitchDeg = -step
            if (holdingWeapon) {
                out.leftArmPitchDeg = -48f
                out.leftArmRollDeg = 18f
                out.rightArmPitchDeg = -54f
                out.rightArmRollDeg = -10f
            } else {
                out.leftArmPitchDeg = -step * 0.45f
                out.leftArmRollDeg = 8f
                out.rightArmPitchDeg = step * 0.45f
                out.rightArmRollDeg = -8f
            }
        }

        fun setLocomotion(
            out: HumanoidPose,
            phase: Float,
            speedNorm: Float,
            isSprinting: Boolean,
            isCrouching: Boolean,
            holdingWeapon: Boolean,
            isFastRun: Boolean = false,
            turnLeanDeg: Float = 0f
        ) {
            val amp = when {
                isCrouching -> 24f
                isSprinting -> 50f
                isFastRun -> 40f
                else -> 30f
            }
            val swing = sin(phase) * amp * speedNorm
            val bobAmp = when {
                isSprinting -> 0.082f
                isFastRun -> 0.062f
                else -> 0.042f
            }
            val bob = abs(sin(phase)) * bobAmp * speedNorm

            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = (if (isCrouching) -0.34f else 0f) + bob
            out.torsoPitchDeg = when {
                isCrouching -> 18f
                isSprinting -> 14f * speedNorm
                isFastRun -> 8.5f * speedNorm
                else -> 3.5f * speedNorm
            }
            out.headYawDeg = (turnLeanDeg * 0.45f).coerceIn(-22f, 22f)
            out.headPitchDeg = if (isCrouching) -10f else 0f
            out.leftLegPitchDeg = swing + (if (isCrouching) -22f else 0f)
            out.rightLegPitchDeg = -swing + (if (isCrouching) -22f else 0f)

            if (holdingWeapon) {
                val sway = sin(phase) * (if (isSprinting) 11f else 7f) * speedNorm
                out.leftArmPitchDeg = -52f + sway
                out.leftArmRollDeg = 20f
                out.rightArmPitchDeg = -58f - sway * 0.6f
                out.rightArmRollDeg = -10f
            } else {
                val armScale = if (isSprinting) 0.92f else 0.78f
                out.leftArmPitchDeg = -swing * armScale
                out.leftArmRollDeg = 6f + abs(turnLeanDeg) * 0.15f
                out.rightArmPitchDeg = swing * armScale
                out.rightArmRollDeg = -6f - abs(turnLeanDeg) * 0.15f
            }
        }

        /**
         * Update 11: Smooth stair & raised platform climbing pose with higher knee lift,
         * natural forward torso lean ascending (or upright balance descending), and counter-swinging arms.
         */
        fun setStairClimb(
            out: HumanoidPose,
            phase: Float,
            speedNorm: Float,
            ascending: Boolean,
            holdingWeapon: Boolean
        ) {
            val lift = sin(phase) * 38f * speedNorm
            val kneeBias = if (ascending) -18f else -8f
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = (if (ascending) -0.04f else -0.02f) + abs(sin(phase)) * 0.065f * speedNorm
            out.torsoPitchDeg = if (ascending) 13f * speedNorm else 2f
            out.headYawDeg = 0f
            out.headPitchDeg = if (ascending) -6f else 10f
            out.leftLegPitchDeg = lift + kneeBias
            out.rightLegPitchDeg = -lift + kneeBias
            if (holdingWeapon) {
                out.leftArmPitchDeg = -50f
                out.leftArmRollDeg = 18f
                out.rightArmPitchDeg = -56f
                out.rightArmRollDeg = -10f
            } else {
                out.leftArmPitchDeg = -lift * 0.75f - 8f
                out.leftArmRollDeg = 9f
                out.rightArmPitchDeg = lift * 0.75f - 8f
                out.rightArmRollDeg = -9f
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

        /**
         * Brief cushioned knee-flex landing compression when touching down from a jump.
         */
        fun setLandingImpact(out: HumanoidPose, impactFrac: Float, holdingWeapon: Boolean) {
            val k = sin(impactFrac.coerceIn(0f, 1f) * PI.toFloat())
            out.pelvisOffsetY = -0.24f * k
            out.torsoPitchDeg = 16f * k
            out.headYawDeg = 0f
            out.headPitchDeg = 6f * k
            out.leftLegPitchDeg = -26f * k
            out.rightLegPitchDeg = -20f * k
            if (holdingWeapon) {
                out.leftArmPitchDeg = -50f
                out.leftArmRollDeg = 18f
                out.rightArmPitchDeg = -56f
                out.rightArmRollDeg = -10f
            } else {
                out.leftArmPitchDeg = -22f * k
                out.leftArmRollDeg = 14f * k + 5f
                out.rightArmPitchDeg = -22f * k
                out.rightArmRollDeg = -14f * k - 5f
            }
        }

        fun setSit(out: HumanoidPose, time: Float, seed: Float, holdingWeapon: Boolean) {
            out.bodyLayPitchDeg = 0f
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
         * Smooth stand-up transition from seated posture with forward weight shift.
         */
        fun setStandUp(out: HumanoidPose, standFrac: Float, holdingWeapon: Boolean) {
            val f = standFrac.coerceIn(0f, 1f)
            val lift = 1f - f
            out.pelvisOffsetY = -0.44f * lift
            out.torsoPitchDeg = 18f * sin(f * PI.toFloat())
            out.headYawDeg = 0f
            out.headPitchDeg = 0f
            out.leftLegPitchDeg = -80f * lift
            out.rightLegPitchDeg = -74f * lift
            if (holdingWeapon) {
                out.leftArmPitchDeg = -50f
                out.leftArmRollDeg = 18f
                out.rightArmPitchDeg = -54f
                out.rightArmRollDeg = -10f
            } else {
                out.leftArmPitchDeg = -34f * lift
                out.leftArmRollDeg = 10f
                out.rightArmPitchDeg = -34f * lift
                out.rightArmRollDeg = -10f
            }
        }

        /**
         * Raised aiming stance usable while standing, crouching, or moving slowly.
         */
        fun setAimingWeapon(out: HumanoidPose, phase: Float, speedNorm: Float, isCrouching: Boolean) {
            val step = sin(phase) * (if (isCrouching) 18f else 24f) * speedNorm
            val crouchDrop = if (isCrouching) -0.34f else -0.05f
            out.pelvisOffsetY = crouchDrop + abs(sin(phase)) * 0.025f * speedNorm
            out.torsoPitchDeg = if (isCrouching) 15f else 6f
            out.headYawDeg = 0f
            out.headPitchDeg = 3f
            out.leftLegPitchDeg = step + (if (isCrouching) -22f else -8f)
            out.rightLegPitchDeg = -step + (if (isCrouching) -20f else 10f)
            out.leftArmPitchDeg = -84f
            out.leftArmRollDeg = 24f
            out.rightArmPitchDeg = -86f
            out.rightArmRollDeg = -8f
        }

        /**
         * Game-only visual magazine reload cycle with left hand dipping to waist and locking back.
         */
        fun setWeaponReload(out: HumanoidPose, reloadFrac: Float, isCrouching: Boolean) {
            val f = reloadFrac.coerceIn(0f, 1f)
            val dip = sin(f * PI.toFloat())
            out.pelvisOffsetY = if (isCrouching) -0.34f else -0.04f
            out.torsoPitchDeg = (if (isCrouching) 16f else 7f) + dip * 5f
            out.headYawDeg = -8f * dip
            out.headPitchDeg = 14f * dip
            out.leftLegPitchDeg = if (isCrouching) -22f else -6f
            out.rightLegPitchDeg = if (isCrouching) -20f else 8f
            // Right arm holds weapon steady tilted upward; left arm reaches down then snaps back
            out.rightArmPitchDeg = -64f - dip * 10f
            out.rightArmRollDeg = -14f
            out.leftArmPitchDeg = -58f + dip * 42f
            out.leftArmRollDeg = 20f - dip * 12f
        }

        /**
         * Additive recoil impulse overlay for visual game firing feedback.
         */
        fun applyRecoilOverlay(out: HumanoidPose, recoilAmount: Float) {
            if (recoilAmount <= 0.001f) return
            val r = recoilAmount.coerceIn(0f, 1f)
            out.torsoPitchDeg -= r * 5.5f
            out.rightArmPitchDeg -= r * 14f
            out.leftArmPitchDeg -= r * 11f
            out.headPitchDeg -= r * 3.5f
        }

        /**
         * IK-style right-hand forward reach overlay when opening/closing doors or triggering switches.
         */
        fun applyDoorInteractReach(out: HumanoidPose, reachFrac: Float) {
            if (reachFrac <= 0.001f) return
            val k = sin(reachFrac.coerceIn(0f, 1f) * PI.toFloat())
            out.torsoPitchDeg += 8f * k
            out.rightArmPitchDeg = out.rightArmPitchDeg * (1f - k) + (-88f) * k
            out.rightArmRollDeg = out.rightArmRollDeg * (1f - k) + (-6f) * k
        }

        /**
         * Seated driver posture inside a military vehicle with hands gripping and turning the steering wheel.
         */
        fun setSeatedDriving(out: HumanoidPose, steerAngleDeg: Float) {
            val steerFactor = (steerAngleDeg / 32f).coerceIn(-1f, 1f)
            out.pelvisOffsetY = -0.44f
            out.torsoPitchDeg = -5f
            out.headYawDeg = steerFactor * 16f
            out.headPitchDeg = 0f
            out.leftLegPitchDeg = -78f
            out.rightLegPitchDeg = -74f
            // Both arms extended forward to steering wheel, rotating smoothly with turn direction
            out.leftArmPitchDeg = -70f - steerFactor * 14f
            out.leftArmRollDeg = 14f
            out.rightArmPitchDeg = -70f + steerFactor * 14f
            out.rightArmRollDeg = -14f
        }

        /**
         * Brief stepping/ducking pose during vehicle entry or exit.
         */
        fun setVehicleTransition(out: HumanoidPose, frac: Float) {
            val k = sin(frac.coerceIn(0f, 1f) * PI.toFloat())
            out.pelvisOffsetY = -0.22f * k
            out.torsoPitchDeg = 20f * k
            out.headYawDeg = 0f
            out.headPitchDeg = 8f * k
            out.leftLegPitchDeg = -46f * k
            out.rightLegPitchDeg = -18f * k
            out.leftArmPitchDeg = -52f * k
            out.leftArmRollDeg = 16f
            out.rightArmPitchDeg = -58f * k
            out.rightArmRollDeg = -14f
        }

        /**
         * Seated control-room operator typing in realistic bursts while periodically glancing up
         * at the large panoramic wall displays or adjusting headset comms.
         */
        fun setConsoleTyping(out: HumanoidPose, time: Float, seed: Float) {
            val burstCycle = (time + seed * 2.3f) % 9.0f
            val lookingUp = burstCycle > 6.2f && burstCycle < 8.1f
            val typingAmp = if (lookingUp) 1.5f else 7.5f
            val typeL = sin(time * 8.6f + seed) * typingAmp
            val typeR = cos(time * 9.3f + seed * 1.7f) * typingAmp
            out.pelvisOffsetY = -0.44f
            out.torsoPitchDeg = if (lookingUp) -1f else 6f
            out.headYawDeg = sin(time * 0.72f + seed) * (if (lookingUp) 26f else 15f)
            out.headPitchDeg = if (lookingUp) -18f else (-4f + sin(time * 0.45f + seed) * 4f)
            out.leftLegPitchDeg = -84f
            out.rightLegPitchDeg = -84f
            out.leftArmPitchDeg = if (lookingUp) -50f else (-66f + typeL)
            out.leftArmRollDeg = 12f
            out.rightArmPitchDeg = if (lookingUp) -54f else (-66f + typeR)
            out.rightArmRollDeg = -12f
        }

        /**
         * Standing command-room analyst examining large wall displays with periodic scanning & pointing.
         */
        fun setViewingDisplay(out: HumanoidPose, time: Float, seed: Float) {
            val cycle = (time + seed * 1.9f) % 8.5f
            val pointing = cycle > 4.6f && cycle < 6.8f
            out.pelvisOffsetY = sin(time * 1.8f + seed) * 0.012f
            out.torsoPitchDeg = -3f
            out.headYawDeg = sin(time * 0.62f + seed) * 28f
            out.headPitchDeg = -16f + sin(time * 0.45f + seed) * 5f
            out.leftLegPitchDeg = -4f
            out.rightLegPitchDeg = 4f
            out.leftArmPitchDeg = -36f
            out.leftArmRollDeg = 14f
            out.rightArmPitchDeg = if (pointing) -98f + sin(time * 3.2f) * 6f else -24f
            out.rightArmRollDeg = if (pointing) -10f else -8f
        }

        /**
         * Natural radio/headset communication pose with right hand raised slightly toward shoulder mic/earpiece.
         */
        fun setRadioComms(out: HumanoidPose, time: Float, seed: Float) {
            out.pelvisOffsetY = sin(time * 2.0f + seed) * 0.012f
            out.torsoPitchDeg = 1f
            out.headYawDeg = sin(time * 0.9f + seed) * 14f
            out.headPitchDeg = -4f + sin(time * 3.1f + seed) * 4f
            out.leftLegPitchDeg = -3f
            out.rightLegPitchDeg = 3f
            out.leftArmPitchDeg = -18f
            out.leftArmRollDeg = 8f
            out.rightArmPitchDeg = -118f + sin(time * 2.4f + seed) * 4f
            out.rightArmRollDeg = -28f
        }

        /**
         * Standing mechanic inspecting engine bays or turning a wrench on vehicle components.
         */
        fun setMaintenanceWork(out: HumanoidPose, time: Float, seed: Float) {
            val wrench = sin(time * 5.2f + seed)
            out.pelvisOffsetY = -0.14f + abs(wrench) * 0.02f
            out.torsoPitchDeg = 22f
            out.headYawDeg = sin(time * 0.9f + seed) * 12f
            out.headPitchDeg = 14f
            out.leftLegPitchDeg = -14f
            out.rightLegPitchDeg = 12f
            out.leftArmPitchDeg = -56f
            out.leftArmRollDeg = 14f
            out.rightArmPitchDeg = -72f + wrench * 22f
            out.rightArmRollDeg = -10f + wrench * 8f
        }

        /**
         * Natural standing military conversation animation with subtle nods and hand gestures.
         */
        fun setConversing(out: HumanoidPose, time: Float, seed: Float) {
            val talkCycle = sin(time * 1.25f + seed)
            val gesture = if (talkCycle > 0.25f) sin(time * 4.5f + seed) * 18f else 0f
            out.pelvisOffsetY = sin(time * 1.9f + seed) * 0.01f
            out.torsoPitchDeg = 2f
            out.headYawDeg = sin(time * 1.1f + seed) * 10f
            out.headPitchDeg = sin(time * 2.6f + seed) * 6f
            out.leftLegPitchDeg = -4f
            out.rightLegPitchDeg = 4f
            out.leftArmPitchDeg = -18f - abs(gesture) * 0.4f
            out.leftArmRollDeg = 9f
            out.rightArmPitchDeg = -28f - gesture
            out.rightArmRollDeg = -12f
        }

        /**
         * Walking while carrying a toolbox or equipment case cleanly in the right hand.
         */
        fun setCarryingProp(out: HumanoidPose, phase: Float, speedNorm: Float) {
            val swing = sin(phase) * 28f * speedNorm
            out.pelvisOffsetY = abs(sin(phase)) * 0.04f * speedNorm
            out.torsoPitchDeg = 4f * speedNorm
            out.headYawDeg = 0f
            out.headPitchDeg = 0f
            out.leftLegPitchDeg = swing
            out.rightLegPitchDeg = -swing
            // Left arm counter-balances; right arm holds heavy toolbox steady at side
            out.leftArmPitchDeg = -swing * 0.72f
            out.leftArmRollDeg = 12f
            out.rightArmPitchDeg = -8f
            out.rightArmRollDeg = -14f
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
            out.bodyLayPitchDeg = 0f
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

        /**
         * Phase 05: Organized two-handed weapon handover animation at the Armory storage counter.
         */
        fun setWeaponHandover(out: HumanoidPose, frac: Float) {
            val f = frac.coerceIn(0f, 1f)
            val reach = sin(f * PI.toFloat())
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = -0.04f * reach
            out.torsoPitchDeg = 12f * reach
            out.headYawDeg = 0f
            out.headPitchDeg = 10f * reach
            out.leftLegPitchDeg = -6f * reach
            out.rightLegPitchDeg = 6f * reach
            out.leftArmPitchDeg = -46f - 44f * reach
            out.leftArmRollDeg = 14f - 8f * reach
            out.rightArmPitchDeg = -50f - 42f * reach
            out.rightArmRollDeg = -12f + 6f * reach
        }

        /**
         * Phase 05: Soldier sitting briefly on the edge of their barracks bed before resting.
         */
        fun setSittingOnBed(out: HumanoidPose, time: Float, seed: Float) {
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = -0.34f
            out.torsoPitchDeg = 6f + sin(time * 1.1f + seed) * 2f
            out.headYawDeg = sin(time * 0.6f + seed) * 14f
            out.headPitchDeg = 6f
            out.leftLegPitchDeg = -82f
            out.rightLegPitchDeg = -78f
            out.leftArmPitchDeg = -28f
            out.leftArmRollDeg = 12f
            out.rightArmPitchDeg = -28f
            out.rightArmRollDeg = -12f
        }

        /**
         * Phase 05: Natural horizontal sleeping/resting pose aligned accurately on top of the mattress.
         */
        fun setSleepingOnBed(out: HumanoidPose, time: Float, seed: Float) {
            val slowBreath = sin(time * 1.15f + seed) * 0.012f
            out.bodyLayPitchDeg = -90f
            out.pelvisOffsetY = slowBreath
            out.torsoPitchDeg = 0f
            out.headYawDeg = sin(seed * 4.3f) * 16f
            out.headPitchDeg = -6f
            out.leftLegPitchDeg = 4f
            out.rightLegPitchDeg = -3f
            out.leftArmPitchDeg = -12f
            out.leftArmRollDeg = 10f
            out.rightArmPitchDeg = -16f
            out.rightArmRollDeg = -10f
        }

        /**
         * Phase 06: Seated soldier eating a meal with rhythmic fork/spoon lift and natural posture.
         */
        fun setEatingSeated(out: HumanoidPose, time: Float, seed: Float) {
            val cycle = (time * 1.45f + seed * 2.1f) % (2f * PI.toFloat())
            val lift = (sin(cycle) * 0.5f + 0.5f)
            val chew = sin(time * 5.2f + seed) * 2.2f
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = -0.44f
            out.torsoPitchDeg = 9f - lift * 3.5f
            out.headYawDeg = sin(time * 0.55f + seed) * 10f
            out.headPitchDeg = 10f - lift * 6f + chew * 0.5f
            out.leftLegPitchDeg = -84f
            out.rightLegPitchDeg = -84f
            // Left hand rests steady near tray edge; right arm scoops & lifts meal toward mouth
            out.leftArmPitchDeg = -58f
            out.leftArmRollDeg = 14f
            out.rightArmPitchDeg = -60f - lift * 44f
            out.rightArmRollDeg = -14f - lift * 10f
        }

        /**
         * Phase 06: Seated soldier lifting a beverage cup smoothly to drink.
         */
        fun setDrinkingSeated(out: HumanoidPose, time: Float, seed: Float) {
            val sip = (sin(time * 0.95f + seed) * 0.5f + 0.5f).coerceIn(0f, 1f)
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = -0.44f
            out.torsoPitchDeg = 4f - sip * 6f
            out.headYawDeg = sin(time * 0.4f + seed) * 8f
            out.headPitchDeg = -10f * sip
            out.leftLegPitchDeg = -84f
            out.rightLegPitchDeg = -84f
            out.leftArmPitchDeg = -50f
            out.leftArmRollDeg = 12f
            out.rightArmPitchDeg = -56f - sip * 56f
            out.rightArmRollDeg = -16f - sip * 8f
        }

        /**
         * Phase 06: Seated soldier conversing warmly across the mess table during lunch.
         */
        fun setTalkingSeated(out: HumanoidPose, time: Float, seed: Float) {
            val gesture = sin(time * 3.2f + seed) * 14f
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = -0.44f
            out.torsoPitchDeg = 3f
            out.headYawDeg = sin(time * 0.95f + seed) * 24f
            out.headPitchDeg = sin(time * 2.2f + seed) * 5f
            out.leftLegPitchDeg = -84f
            out.rightLegPitchDeg = -84f
            out.leftArmPitchDeg = -52f - abs(gesture) * 0.5f
            out.leftArmRollDeg = 12f
            out.rightArmPitchDeg = -58f + gesture
            out.rightArmRollDeg = -14f
        }

        /**
         * Phase 06: Chef stirring a simmering stockpot / sauté pan at the kitchen stove.
         */
        fun setCookingStir(out: HumanoidPose, time: Float, seed: Float) {
            val stirX = sin(time * 3.8f + seed)
            val stirZ = cos(time * 3.8f + seed)
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = sin(time * 1.9f + seed) * 0.012f
            out.torsoPitchDeg = 10f
            out.headYawDeg = stirX * 10f
            out.headPitchDeg = 14f
            out.leftLegPitchDeg = -4f
            out.rightLegPitchDeg = 4f
            out.leftArmPitchDeg = -64f + stirZ * 6f
            out.leftArmRollDeg = 12f
            out.rightArmPitchDeg = -74f + stirZ * 14f
            out.rightArmRollDeg = -12f + stirX * 12f
        }

        /**
         * Phase 06: Kitchen staff chopping vegetables / preparing meal trays at prep counter.
         */
        fun setCookingPrep(out: HumanoidPose, time: Float, seed: Float) {
            val chop = sin(time * 8.4f + seed)
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = -0.02f
            out.torsoPitchDeg = 14f
            out.headYawDeg = sin(time * 0.7f + seed) * 8f
            out.headPitchDeg = 18f
            out.leftLegPitchDeg = -5f
            out.rightLegPitchDeg = 5f
            out.leftArmPitchDeg = -66f
            out.leftArmRollDeg = 16f
            out.rightArmPitchDeg = -68f + chop * 16f
            out.rightArmRollDeg = -10f
        }

        /**
         * Phase 06: Kitchen serving staff scooping & handing meal trays over the serving counter.
         */
        fun setServingMeal(out: HumanoidPose, time: Float, seed: Float) {
            val reach = (sin(time * 2.1f + seed) * 0.5f + 0.5f)
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = 0f
            out.torsoPitchDeg = 8f + reach * 8f
            out.headYawDeg = sin(time * 0.9f + seed) * 14f
            out.headPitchDeg = 6f
            out.leftLegPitchDeg = -3f
            out.rightLegPitchDeg = 3f
            out.leftArmPitchDeg = -54f - reach * 24f
            out.leftArmRollDeg = 14f
            out.rightArmPitchDeg = -62f - reach * 30f
            out.rightArmRollDeg = -14f
        }

        /**
         * Phase 06: Kitchen cleaning staff wiping counters / tables smoothly side to side.
         */
        fun setCleaningCounter(out: HumanoidPose, time: Float, seed: Float) {
            val wipe = sin(time * 4.4f + seed)
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = -0.05f
            out.torsoPitchDeg = 16f
            out.headYawDeg = wipe * 14f
            out.headPitchDeg = 16f
            out.leftLegPitchDeg = -6f
            out.rightLegPitchDeg = 6f
            out.leftArmPitchDeg = -46f
            out.leftArmRollDeg = 12f
            out.rightArmPitchDeg = -72f + abs(wipe) * 10f
            out.rightArmRollDeg = -10f + wipe * 20f
        }

        /**
         * Phase 06: Hospital doctor/nurse examining a patient or checking bedside vitals monitor.
         */
        fun setMedicalExamine(out: HumanoidPose, time: Float, seed: Float) {
            val check = sin(time * 1.7f + seed)
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = -0.04f
            out.torsoPitchDeg = 14f + check * 4f
            out.headYawDeg = sin(time * 0.85f + seed) * 18f
            out.headPitchDeg = 12f
            out.leftLegPitchDeg = -4f
            out.rightLegPitchDeg = 4f
            out.leftArmPitchDeg = -54f
            out.leftArmRollDeg = 14f
            out.rightArmPitchDeg = -74f + check * 12f
            out.rightArmRollDeg = -14f
        }

        /**
         * Phase 06: Hospital clinician reviewing patient clipboard / digital chart.
         */
        fun setMedicalChartReview(out: HumanoidPose, time: Float, seed: Float) {
            val write = sin(time * 4.8f + seed) * 6f
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = sin(time * 1.6f + seed) * 0.01f
            out.torsoPitchDeg = 5f
            out.headYawDeg = sin(time * 0.6f + seed) * 12f
            out.headPitchDeg = 14f
            out.leftLegPitchDeg = -3f
            out.rightLegPitchDeg = 3f
            out.leftArmPitchDeg = -62f
            out.leftArmRollDeg = 18f
            out.rightArmPitchDeg = -66f + write
            out.rightArmRollDeg = -18f
        }

        /**
         * Phase 06: Hospital patient resting calmly on a clinical ward bed with subtle breathing.
         */
        fun setPatientResting(out: HumanoidPose, time: Float, seed: Float) {
            val breath = sin(time * 1.25f + seed) * 0.014f
            out.bodyLayPitchDeg = -84f
            out.pelvisOffsetY = breath
            out.torsoPitchDeg = 4f
            out.headYawDeg = sin(time * 0.35f + seed) * 12f
            out.headPitchDeg = -8f
            out.leftLegPitchDeg = 6f
            out.rightLegPitchDeg = -4f
            out.leftArmPitchDeg = -16f
            out.leftArmRollDeg = 12f
            out.rightArmPitchDeg = -20f
            out.rightArmRollDeg = -12f
        }

        /**
         * Update 14 Part 1 §5: Respectful, calm synchronized mosque prayer sequence
         * (Standing Qiyam -> Bowing Ruku -> Standing -> Prostration Sujud -> Seated Jalsa)
         * grounded cleanly on the prayer carpet with zero floating or clipping.
         */
        fun setPrayer(out: HumanoidPose, cycleSec: Float) {
            val phase = ((cycleSec % 24f) + 24f) % 24f
            out.bodyLayPitchDeg = 0f
            out.headYawDeg = 0f
            when {
                // Qiyam (standing calmly, hands folded over torso)
                phase < 7.0f -> {
                    out.pelvisOffsetY = sin(cycleSec * 1.4f) * 0.008f
                    out.torsoPitchDeg = 2f
                    out.headPitchDeg = 10f
                    out.leftLegPitchDeg = 0f
                    out.rightLegPitchDeg = 0f
                    out.leftArmPitchDeg = -44f
                    out.leftArmRollDeg = 24f
                    out.rightArmPitchDeg = -46f
                    out.rightArmRollDeg = -24f
                }
                // Ruku (calm forward bow, hands resting toward knees)
                phase < 11.0f -> {
                    out.pelvisOffsetY = -0.06f
                    out.torsoPitchDeg = 64f
                    out.headPitchDeg = -12f
                    out.leftLegPitchDeg = 4f
                    out.rightLegPitchDeg = 4f
                    out.leftArmPitchDeg = -58f
                    out.leftArmRollDeg = 8f
                    out.rightArmPitchDeg = -58f
                    out.rightArmRollDeg = -8f
                }
                // Brief upright return
                phase < 13.0f -> {
                    out.pelvisOffsetY = 0f
                    out.torsoPitchDeg = 0f
                    out.headPitchDeg = 6f
                    out.leftLegPitchDeg = 0f
                    out.rightLegPitchDeg = 0f
                    out.leftArmPitchDeg = -4f
                    out.leftArmRollDeg = 6f
                    out.rightArmPitchDeg = -4f
                    out.rightArmRollDeg = -6f
                }
                // Sujud (respectful kneeling prostration grounded on carpet)
                phase < 18.0f -> {
                    out.pelvisOffsetY = -0.58f
                    out.torsoPitchDeg = 76f
                    out.headPitchDeg = 18f
                    out.leftLegPitchDeg = -78f
                    out.rightLegPitchDeg = -78f
                    out.leftArmPitchDeg = -84f
                    out.leftArmRollDeg = 16f
                    out.rightArmPitchDeg = -84f
                    out.rightArmRollDeg = -16f
                }
                // Seated Jalsa / Tashahhud
                else -> {
                    out.pelvisOffsetY = -0.48f
                    out.torsoPitchDeg = 4f
                    out.headPitchDeg = 12f
                    out.leftLegPitchDeg = -86f
                    out.rightLegPitchDeg = -86f
                    out.leftArmPitchDeg = -42f
                    out.leftArmRollDeg = 12f
                    out.rightArmPitchDeg = -42f
                    out.rightArmRollDeg = -12f
                }
            }
        }

        /**
         * Update 14 Part 3 §6: Crisp parade-ground Standing at Attention pose.
         */
        fun setAttention(out: HumanoidPose, time: Float, seed: Float, holdingWeapon: Boolean) {
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = sin(time * 1.6f + seed) * 0.008f
            out.torsoPitchDeg = -1.5f
            out.headYawDeg = 0f
            out.headPitchDeg = 0f
            out.leftLegPitchDeg = 0f
            out.rightLegPitchDeg = 0f
            if (holdingWeapon) {
                out.leftArmPitchDeg = -46f
                out.leftArmRollDeg = 16f
                out.rightArmPitchDeg = -50f
                out.rightArmRollDeg = -10f
            } else {
                out.leftArmPitchDeg = 0f
                out.leftArmRollDeg = 3f
                out.rightArmPitchDeg = 0f
                out.rightArmRollDeg = -3f
            }
        }

        /**
         * Update 14 Part 3 §6: Smooth backward stepping locomotion (reduced stride, upright torso).
         */
        fun setBackwardWalk(out: HumanoidPose, phase: Float, speedNorm: Float, holdingWeapon: Boolean) {
            val swing = sin(phase) * 20f * speedNorm
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = abs(sin(phase)) * 0.025f * speedNorm
            out.torsoPitchDeg = -4.5f * speedNorm
            out.headYawDeg = 0f
            out.headPitchDeg = 2f
            out.leftLegPitchDeg = -swing
            out.rightLegPitchDeg = swing
            if (holdingWeapon) {
                out.leftArmPitchDeg = -48f
                out.leftArmRollDeg = 18f
                out.rightArmPitchDeg = -54f
                out.rightArmRollDeg = -10f
            } else {
                out.leftArmPitchDeg = swing * 0.65f
                out.leftArmRollDeg = 7f
                out.rightArmPitchDeg = -swing * 0.65f
                out.rightArmRollDeg = -7f
            }
        }

        /**
         * Update 14 Part 3 §6: Authoritative Commander inspection & directive gesture.
         */
        fun setCommanderInspect(out: HumanoidPose, time: Float) {
            val gesture = sin(time * 2.2f) * 14f
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = sin(time * 1.5f) * 0.012f
            out.torsoPitchDeg = 2f
            out.headYawDeg = sin(time * 0.85f) * 20f
            out.headPitchDeg = -2f
            out.leftLegPitchDeg = -2f
            out.rightLegPitchDeg = 2f
            out.leftArmPitchDeg = -16f
            out.leftArmRollDeg = 8f
            out.rightArmPitchDeg = -76f + gesture
            out.rightArmRollDeg = -12f
        }

        /**
         * Update 14 Part 2 §2 & Part 3 §7: Stationary entrance security guard observation pose.
         */
        fun setGuardObserve(out: HumanoidPose, time: Float, seed: Float, holdingWeapon: Boolean) {
            val scan = sin(time * 0.42f + seed * 2.1f) * 30f
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = sin(time * 1.7f + seed) * 0.010f
            out.torsoPitchDeg = 0f
            out.headYawDeg = scan
            out.headPitchDeg = sin(time * 0.30f + seed) * 5f
            out.leftLegPitchDeg = 0f
            out.rightLegPitchDeg = 0f
            if (holdingWeapon) {
                out.leftArmPitchDeg = -48f
                out.leftArmRollDeg = 18f
                out.rightArmPitchDeg = -54f
                out.rightArmRollDeg = -10f
            } else {
                out.leftArmPitchDeg = -10f
                out.leftArmRollDeg = 6f
                out.rightArmPitchDeg = -10f
                out.rightArmRollDeg = -6f
            }
        }

        /**
         * Update 14 Part 3 §7: Relaxed seated rest / drinking hydration posture during afternoon rest.
         */
        fun setRestBench(out: HumanoidPose, time: Float, seed: Float) {
            val sip = ((sin(time * 0.75f + seed) + 1f) * 0.5f)
            val isSipping = sip > 0.78f
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = -0.44f
            out.torsoPitchDeg = if (isSipping) -6f else -2f
            out.headYawDeg = sin(time * 0.48f + seed) * 18f
            out.headPitchDeg = if (isSipping) -14f else 2f
            out.leftLegPitchDeg = -84f
            out.rightLegPitchDeg = -84f
            out.leftArmPitchDeg = -34f
            out.leftArmRollDeg = 12f
            out.rightArmPitchDeg = if (isSipping) -108f else -38f
            out.rightArmRollDeg = if (isSipping) -18f else -12f
        }

        /**
         * Update 15 Part 1: Disciplined military formation march synchronized to ground displacement.
         * Upright posture, measured stride angle (no running lean), crisp synchronized arm swing,
         * and gentle grounded vertical cadence so boots never skate or float.
         */
        fun setMarching(
            out: HumanoidPose,
            phase: Float,
            speedNorm: Float,
            holdingWeapon: Boolean
        ) {
            val s = speedNorm.coerceIn(0f, 1f)
            val swing = sin(phase) * 28f * s
            val cadenceBob = abs(sin(phase)) * 0.024f * s
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = cadenceBob
            out.torsoPitchDeg = -1.0f // Crisp upright military posture
            out.headYawDeg = 0f
            out.headPitchDeg = 0f
            out.leftLegPitchDeg = swing
            out.rightLegPitchDeg = -swing
            if (holdingWeapon) {
                // Rifle carried cleanly at port-arms during formation march
                val sway = sin(phase) * 4.5f * s
                out.leftArmPitchDeg = -48f + sway
                out.leftArmRollDeg = 18f
                out.rightArmPitchDeg = -54f - sway * 0.5f
                out.rightArmRollDeg = -10f
            } else {
                // Disciplined parade arm swing (counter-phase to legs)
                out.leftArmPitchDeg = -swing * 0.85f
                out.leftArmRollDeg = 5f
                out.rightArmPitchDeg = swing * 0.85f
                out.rightArmRollDeg = -5f
            }
        }

        /**
         * Update 15 Part 1: Subordinate Commander NPC delivering the 3-minute (180s) morning briefing
         * from the raised Central Parade Platform facing all assembled units.
         */
        fun setCommanderSpeech(out: HumanoidPose, time: Float) {
            val emphasisCycle = sin(time * 1.45f)
            val rightGesture = sin(time * 2.1f) * 16f + (if (emphasisCycle > 0.35f) -14f else 0f)
            val leftGesture = sin(time * 1.3f + 1.1f) * 8f
            val scanYaw = sin(time * 0.55f) * 24f // Scans left-center-right across all 9 units
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = sin(time * 1.8f) * 0.010f
            out.torsoPitchDeg = -1.5f
            out.headYawDeg = scanYaw
            out.headPitchDeg = 3.5f + sin(time * 0.9f) * 2.5f // Slight downward gaze from raised dais toward ranks
            out.leftLegPitchDeg = -2f
            out.rightLegPitchDeg = 2f
            out.leftArmPitchDeg = -28f + leftGesture
            out.leftArmRollDeg = 10f
            out.rightArmPitchDeg = -64f + rightGesture
            out.rightArmRollDeg = -14f
        }

        /**
         * Specialized Special Forces fitness sit-up animation on exercise mats:
         * Supine back on mat with rhythmic abdominal crunch upward and bent knees.
         */
        fun setSitup(out: HumanoidPose, phase: Float) {
            val crunch = (sin(phase) * 0.5f + 0.5f).coerceIn(0f, 1f)
            out.bodyLayPitchDeg = -90f
            out.pelvisOffsetY = 0.02f
            out.torsoPitchDeg = 8f + crunch * 68f
            out.headYawDeg = 0f
            out.headPitchDeg = 12f + crunch * 14f
            out.leftLegPitchDeg = -56f
            out.rightLegPitchDeg = -56f
            // Hands behind head / across upper chest during military sit-up crunch
            out.leftArmPitchDeg = -128f + crunch * 16f
            out.leftArmRollDeg = 28f
            out.rightArmPitchDeg = -128f + crunch * 16f
            out.rightArmRollDeg = -28f
        }

        /**
         * Specialized Combat Divers underwater swimming animation:
         * Streamlined horizontal body with breaststroke/fin-kick propulsion.
         */
        fun setUnderwaterSwim(out: HumanoidPose, phase: Float) {
            val stroke = sin(phase)
            val kick = sin(phase * 2.2f)
            out.bodyLayPitchDeg = 86f
            out.pelvisOffsetY = sin(phase * 0.8f) * 0.04f
            out.torsoPitchDeg = 6f
            out.headYawDeg = 0f
            out.headPitchDeg = -18f
            out.leftLegPitchDeg = 14f * kick
            out.rightLegPitchDeg = -14f * kick
            out.leftArmPitchDeg = -135f + stroke * 48f
            out.leftArmRollDeg = 24f + abs(stroke) * 28f
            out.rightArmPitchDeg = -135f + stroke * 48f
            out.rightArmRollDeg = -24f - abs(stroke) * 28f
        }

        /**
         * Specialized Shooting Squad kneeling marksmanship firing-line stance
         * providing realistic stance variety alongside standing target practice.
         */
        fun setKneelingAim(out: HumanoidPose, phase: Float) {
            val recoil = (sin(phase * 2.4f) - 0.82f).coerceAtLeast(0f) * 14f
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = -0.34f
            out.torsoPitchDeg = 12f - recoil * 0.35f
            out.headYawDeg = -5f
            out.headPitchDeg = 4f
            out.leftLegPitchDeg = -74f
            out.rightLegPitchDeg = 24f
            out.leftArmPitchDeg = -76f - recoil * 0.5f
            out.leftArmRollDeg = 18f
            out.rightArmPitchDeg = -84f - recoil
            out.rightArmRollDeg = -10f
        }

        /**
         * Realistic two-phase getting-into-bed transition:
         * - [0.00..0.38]: Sitting down smoothly on the side edge of the mattress.
         * - [0.38..1.00]: Swinging legs up onto the bed and reclining smoothly from 0° to -90° horizontal supine.
         */
        fun setGettingIntoBed(out: HumanoidPose, progressRaw: Float) {
            val p = progressRaw.coerceIn(0f, 1f)
            if (p <= 0.38f) {
                val sitFrac = (p / 0.38f).coerceIn(0f, 1f)
                val smooth = sitFrac * sitFrac * (3f - 2f * sitFrac)
                out.bodyLayPitchDeg = 0f
                out.pelvisOffsetY = -0.34f * smooth
                out.torsoPitchDeg = 10f * smooth
                out.headYawDeg = 0f
                out.headPitchDeg = 8f * smooth
                out.leftLegPitchDeg = -80f * smooth
                out.rightLegPitchDeg = -76f * smooth
                out.leftArmPitchDeg = -26f * smooth
                out.leftArmRollDeg = 12f * smooth
                out.rightArmPitchDeg = -26f * smooth
                out.rightArmRollDeg = -12f * smooth
            } else {
                val layFrac = ((p - 0.38f) / 0.62f).coerceIn(0f, 1f)
                val smooth = layFrac * layFrac * (3f - 2f * layFrac)
                out.bodyLayPitchDeg = -90f * smooth
                out.pelvisOffsetY = -0.34f * (1f - smooth)
                out.torsoPitchDeg = 10f * (1f - smooth)
                out.headYawDeg = 0f
                out.headPitchDeg = 8f * (1f - smooth) - 6f * smooth
                out.leftLegPitchDeg = -80f * (1f - smooth) + 4f * smooth
                out.rightLegPitchDeg = -76f * (1f - smooth) - 3f * smooth
                out.leftArmPitchDeg = -26f * (1f - smooth) - 12f * smooth
                out.leftArmRollDeg = 12f * (1f - smooth) + 10f * smooth
                out.rightArmPitchDeg = -26f * (1f - smooth) - 16f * smooth
                out.rightArmRollDeg = -12f * (1f - smooth) - 10f * smooth
            }
        }

        /**
         * Dedicated Morning Bugler playing traditional military Reveille:
         * Right arm lifted crisply toward lips holding the brass bugle, subtle chest breath lift,
         * left arm at formal parade attention along left side.
         */
        fun setPlayingBugle(out: HumanoidPose, time: Float) {
            val breath = sin(time * 2.4f)
            val phrasing = sin(time * 5.6f)
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = 0.008f + breath * 0.006f
            out.torsoPitchDeg = -3.5f + breath * 1.4f
            out.headYawDeg = 0f
            out.headPitchDeg = -9.5f + phrasing * 1.6f
            out.leftLegPitchDeg = 0f
            out.rightLegPitchDeg = 0f
            out.leftArmPitchDeg = 4f
            out.leftArmRollDeg = 5f
            out.rightArmPitchDeg = -114f + phrasing * 2.5f
            out.rightArmRollDeg = -28f
        }

        /**
         * Dedicated Morning Bugler holding the brass bugle neatly at the right side while
         * lowering the horn or standing formally beside the commander on the parade platform.
         */
        fun setHoldingBugleAtSide(out: HumanoidPose, time: Float) {
            val breath = sin(time * 1.7f)
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = breath * 0.004f
            out.torsoPitchDeg = 0f
            out.headYawDeg = 0f
            out.headPitchDeg = 0f
            out.leftLegPitchDeg = 0f
            out.rightLegPitchDeg = 0f
            out.leftArmPitchDeg = 3f
            out.leftArmRollDeg = 5f
            out.rightArmPitchDeg = -18f + breath * 1.2f
            out.rightArmRollDeg = -10f
        }

        /**
         * Dedicated Watchtower Security Guard manning the parapet-mounted anti-vehicle heavy machine gun:
         * Wide braced combat stance behind the tripod pedestal, both hands firmly holding the twin spade grips,
         * subtle periodic horizontal perimeter surveillance scanning and steady breathing.
         */
        fun setMountedMachineGunGuard(out: HumanoidPose, time: Float, phaseOffset: Float) {
            val scan = sin(time * 0.65f + phaseOffset)
            val breath = sin(time * 2.1f + phaseOffset * 0.7f)
            out.bodyLayPitchDeg = 0f
            out.pelvisOffsetY = -0.05f + breath * 0.006f
            out.torsoPitchDeg = 9.5f + breath * 1.0f
            out.headYawDeg = scan * 16.0f
            out.headPitchDeg = 3.5f + sin(time * 0.45f + phaseOffset) * 2.5f
            out.leftLegPitchDeg = -11f
            out.rightLegPitchDeg = 13f
            out.leftArmPitchDeg = -76f + breath * 1.2f
            out.leftArmRollDeg = 14f
            out.rightArmPitchDeg = -76f + breath * 1.2f
            out.rightArmRollDeg = -14f
        }
    }
}

