package com.example.engine

import com.example.world.BaseSectorsMetadata
import com.example.world.SectorZoneInfo
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

enum class CameraMode {
    TPS_FOLLOW,
    AERIAL_RECON
}

data class SimulationSnapshot(
    val playerX: Float,
    val playerZ: Float,
    val playerYawDeg: Float,
    val cameraYawDeg: Float,
    val currentSector: SectorZoneInfo,
    val fps: Int,
    val drawCalls: Int,
    val visibleTriangles: Int,
    val culledChunks: Int
)

/**
 * Manages the Third-Person Perspective (TPS) operator movement, AABB collision sliding,
 * human-scale TPS camera orbit + wall-avoidance raycasting, and Aerial Recon camera mode.
 */
class TpsController {
    // Player state (starts just inside Main Entrance Gate facing North into Parade Ground & HQ)
    @Volatile var playerX = 0f; private set
    @Volatile var playerY = 0f; private set
    @Volatile var playerZ = 104f; private set
    @Volatile var playerYawDeg = 180f; private set
    @Volatile var walkCyclePhase = 0f; private set
    @Volatile var currentSpeedNorm = 0f; private set

    // Camera orbit angles (yaw 180 = looking North toward -Z; pitch in degrees above horizontal)
    @Volatile var cameraYawDeg = 180f; private set
    @Volatile var cameraPitchDeg = 13.5f; private set
    @Volatile var cameraMode = CameraMode.TPS_FOLLOW

    // Smoothed camera world position and look target
    var camPosX = 0f; private set
    var camPosY = 3.2f; private set
    var camPosZ = 110f; private set
    var camTargetX = 0f; private set
    var camTargetY = 1.65f; private set
    var camTargetZ = 104f; private set

    // Continuous touch input state from Compose HUD
    @Volatile private var joyX = 0f
    @Volatile private var joyY = 0f
    @Volatile var isSprinting = false

    // Pending delta orbit from right-side touch drag
    private val orbitLock = Any()
    private var pendingYawDelta = 0f
    private var pendingPitchDelta = 0f

    // Pending teleport command
    @Volatile private var pendingTeleport: SectorZoneInfo? = null
    @Volatile private var pendingResetCamera = false

    private val pushScratch = FloatArray(2)

    fun setJoystickInput(nx: Float, ny: Float) {
        joyX = nx.coerceIn(-1f, 1f)
        joyY = ny.coerceIn(-1f, 1f)
    }

    fun addCameraDrag(dxPixels: Float, dyPixels: Float) {
        synchronized(orbitLock) {
            pendingYawDelta -= dxPixels * 0.22f
            pendingPitchDelta += dyPixels * 0.18f
        }
    }

    fun teleportToSector(sector: SectorZoneInfo) {
        pendingTeleport = sector
    }

    fun resetCameraBehindPlayer() {
        pendingResetCamera = true
    }

    fun update(dt: Float, colliders: List<AABB>) {
        // 1. Apply pending teleport
        pendingTeleport?.let { sec ->
            playerX = sec.spawnX
            playerZ = sec.spawnZ
            playerYawDeg = sec.spawnYawDeg
            cameraYawDeg = sec.spawnYawDeg
            cameraPitchDeg = if (cameraMode == CameraMode.TPS_FOLLOW) 14f else 36f
            // Snap camera immediately on teleport
            val snap = computeDesiredCamera(colliders)
            camPosX = snap[0]; camPosY = snap[1]; camPosZ = snap[2]
            camTargetX = snap[3]; camTargetY = snap[4]; camTargetZ = snap[5]
            pendingTeleport = null
        }

        if (pendingResetCamera) {
            cameraYawDeg = playerYawDeg
            cameraPitchDeg = if (cameraMode == CameraMode.TPS_FOLLOW) 13.5f else 36f
            pendingResetCamera = false
        }

        // 2. Consume touch orbit deltas
        val dYaw: Float
        val dPitch: Float
        synchronized(orbitLock) {
            dYaw = pendingYawDelta
            dPitch = pendingPitchDelta
            pendingYawDelta = 0f
            pendingPitchDelta = 0f
        }
        cameraYawDeg = (cameraYawDeg + dYaw) % 360f
        val minPitch = if (cameraMode == CameraMode.TPS_FOLLOW) -10f else 18f
        val maxPitch = if (cameraMode == CameraMode.TPS_FOLLOW) 58f else 74f
        cameraPitchDeg = (cameraPitchDeg + dPitch).coerceIn(minPitch, maxPitch)

        // 3. Camera-relative horizontal movement
        val inputMag = hypot(joyX, joyY).coerceAtMost(1f)
        if (inputMag > 0.05f) {
            val yawRad = cameraYawDeg * (PI / 180.0)
            // Forward vector in XZ for OpenGL convention where yaw=0 faces +Z, yaw=180 faces -Z
            val fwdX = sin(yawRad).toFloat()
            val fwdZ = cos(yawRad).toFloat()
            // Screen right vector is cross(fwd, up) = (-fwdZ, 0, fwdX)
            val rightX = -fwdZ
            val rightZ = fwdX

            // Joystick up = negative screen Y = forward (+joyY is already normalized forward in our joystick)
            val moveDirX = fwdX * joyY + rightX * joyX
            val moveDirZ = fwdZ * joyY + rightZ * joyX
            val len = hypot(moveDirX, moveDirZ).coerceAtLeast(1e-4f)
            val nx = moveDirX / len
            val nz = moveDirZ / len

            val baseSpeed = if (cameraMode == CameraMode.AERIAL_RECON) 24.0f else if (isSprinting) 11.2f else 5.4f
            val speed = baseSpeed * inputMag
            var nextX = (playerX + nx * speed * dt).coerceIn(-162f, 162f)
            var nextZ = (playerZ + nz * speed * dt).coerceIn(-142f, 155f)

            // Smooth AABB collision sliding (3 iterations resolves interior corners cleanly)
            val playerRadius = 0.55f
            for (iter in 0 until 3) {
                for (box in colliders) {
                    if (box.maxY < 0.3f) continue
                    if (box.pushOutCircleXZ(nextX, nextZ, playerRadius, pushScratch)) {
                        nextX = pushScratch[0]
                        nextZ = pushScratch[1]
                    }
                }
            }
            playerX = nextX
            playerZ = nextZ

            // Smoothly rotate operator toward movement heading
            val targetYaw = (atan2(nx.toDouble(), nz.toDouble()) * 180.0 / PI).toFloat()
            playerYawDeg = lerpAngleDeg(playerYawDeg, targetYaw, 1f - exp(-12f * dt))

            val targetNorm = if (isSprinting) inputMag else inputMag * 0.65f
            currentSpeedNorm += (targetNorm - currentSpeedNorm) * (1f - exp(-10f * dt))
            walkCyclePhase += dt * (if (isSprinting) 11.5f else 7.8f) * inputMag
        } else {
            currentSpeedNorm += (0f - currentSpeedNorm) * (1f - exp(-10f * dt))
        }

        // 4. Smooth Third-Person / Aerial Camera Update with Wall Collision Avoidance
        val desired = computeDesiredCamera(colliders)
        val smoothPos = 1f - exp(-11.5f * dt)
        val smoothTgt = 1f - exp(-14.0f * dt)
        camPosX += (desired[0] - camPosX) * smoothPos
        camPosY += (desired[1] - camPosY) * smoothPos
        camPosZ += (desired[2] - camPosZ) * smoothPos
        camTargetX += (desired[3] - camTargetX) * smoothTgt
        camTargetY += (desired[4] - camTargetY) * smoothTgt
        camTargetZ += (desired[5] - camTargetZ) * smoothTgt
    }

    private fun computeDesiredCamera(colliders: List<AABB>): FloatArray {
        val yawRad = cameraYawDeg * (PI / 180.0)
        val pitchRad = cameraPitchDeg * (PI / 180.0)

        val fwdX = sin(yawRad).toFloat()
        val fwdZ = cos(yawRad).toFloat()
        val rightX = -fwdZ
        val rightZ = fwdX

        val isTps = (cameraMode == CameraMode.TPS_FOLLOW)
        val shoulderOffset = if (isTps) 0.42f else 0f
        val focusX = playerX + rightX * shoulderOffset
        val focusY = if (isTps) 1.62f else 2.0f
        val focusZ = playerZ + rightZ * shoulderOffset

        val desiredDist = if (isTps) 5.5f else 56.0f
        val cosP = cos(pitchRad).toFloat()
        val sinP = sin(pitchRad).toFloat()

        // Camera sits behind focus along -fwd and above by sinP
        val offsetX = -fwdX * cosP * desiredDist
        val offsetY = sinP * desiredDist
        val offsetZ = -fwdZ * cosP * desiredDist

        var hitFrac = 1.0f
        if (isTps) {
            // Raycast from operator shoulder to desired camera position against all solid walls & buildings
            for (box in colliders) {
                if (!box.blocksCamera) continue
                val t = box.rayIntersectSegment(focusX, focusY, focusZ, offsetX, offsetY, offsetZ, pad = 0.28f)
                if (t < hitFrac) {
                    hitFrac = t
                }
            }
            // Pull slightly forward from impact surface while maintaining minimum clearance
            hitFrac = (hitFrac * 0.90f).coerceIn(0.24f, 1.0f)
        }

        val cx = focusX + offsetX * hitFrac
        val cy = (focusY + offsetY * hitFrac).coerceAtLeast(0.65f)
        val cz = focusZ + offsetZ * hitFrac

        // Look slightly ahead of the operator along camera forward so horizon & architecture read grandly
        val lookAhead = if (isTps) 1.6f else 0f
        val tx = focusX + fwdX * lookAhead
        val ty = focusY + (if (isTps) 0.15f else 0f)
        val tz = focusZ + fwdZ * lookAhead

        return floatArrayOf(cx, cy, cz, tx, ty, tz)
    }

    private fun lerpAngleDeg(from: Float, to: Float, alpha: Float): Float {
        var diff = ((to - from + 540f) % 360f) - 180f
        if (diff < -180f) diff += 360f
        return from + diff * alpha
    }
}
