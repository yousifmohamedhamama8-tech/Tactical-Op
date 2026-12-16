package com.example.engine

import com.example.world.EnterableFloorZone
import com.example.world.InteractiveDoor
import com.example.world.NpcSoldierManager
import com.example.world.SectorZoneInfo
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

enum class CameraMode {
    TPS_FOLLOW,
    AERIAL_RECON
}

enum class PlayerPosture(val label: String) {
    STANDING("STAND"),
    CROUCHING("CROUCH"),
    SITTING("SIT")
}

data class InteractionPrompt(
    val label: String,
    val isDoor: Boolean,
    val isDoorOpen: Boolean,
    val targetId: String
)

data class SimulationSnapshot(
    val playerX: Float,
    val playerZ: Float,
    val playerYawDeg: Float,
    val cameraYawDeg: Float,
    val currentSector: SectorZoneInfo,
    val insideBuildingName: String?,
    val posture: PlayerPosture,
    val isWeaponEquipped: Boolean,
    val isGrounded: Boolean,
    val interactionPrompt: InteractionPrompt?,
    val saluteBannerText: String?,
    val activeNpcCount: Int,
    val visibleNpcCount: Int,
    val interactiveDoorCount: Int,
    val fps: Int,
    val drawCalls: Int,
    val visibleTriangles: Int,
    val culledChunks: Int
)

/**
 * Manages the Third-Person Perspective (TPS) operator movement, jump/crouch/sit/weapon states,
 * enterable building stair/floor sampling, door collision & context interaction,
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

    // Phase 02 Expanded Player Movement Abilities
    @Volatile var posture = PlayerPosture.STANDING; private set
    @Volatile var isWeaponEquipped = false; private set
    @Volatile var isGrounded = true; private set
    @Volatile var insideBuildingName: String? = null; private set
    @Volatile var currentInteractionPrompt: InteractionPrompt? = null; private set
    private var verticalVelocity = 0f
    private var lastFootstepHalfCycle = 0

    // Smoothly interpolated hierarchical pose for the TPS operator
    val playerPose = HumanoidPose()
    private val targetPlayerPose = HumanoidPose()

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

    // Pending discrete actions processed safely on GL thread
    @Volatile private var pendingTeleport: SectorZoneInfo? = null
    @Volatile private var pendingResetCamera = false
    @Volatile private var pendingJump = false
    @Volatile private var pendingToggleCrouch = false
    @Volatile private var pendingToggleSit = false
    @Volatile private var pendingToggleWeapon = false
    @Volatile private var pendingInteract = false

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

    fun triggerJump() {
        pendingJump = true
    }

    fun toggleCrouch() {
        pendingToggleCrouch = true
    }

    fun toggleSit() {
        pendingToggleSit = true
    }

    fun toggleWeaponEquipped() {
        pendingToggleWeapon = true
    }

    fun triggerContextInteraction() {
        pendingInteract = true
    }

    fun update(
        dt: Float,
        worldTime: Float,
        staticColliders: List<AABB>,
        doors: List<InteractiveDoor>,
        floorZones: List<EnterableFloorZone>,
        npcManager: NpcSoldierManager,
        audioEngine: BaseAudioEngine?
    ) {
        // 1. Apply pending teleport
        pendingTeleport?.let { sec ->
            playerX = sec.spawnX
            playerZ = sec.spawnZ
            playerY = sampleFloorY(playerX, playerZ, floorZones)
            verticalVelocity = 0f
            isGrounded = true
            posture = PlayerPosture.STANDING
            playerYawDeg = sec.spawnYawDeg
            cameraYawDeg = sec.spawnYawDeg
            cameraPitchDeg = if (cameraMode == CameraMode.TPS_FOLLOW) 14f else 36f
            val snap = computeDesiredCamera(staticColliders, doors)
            camPosX = snap[0]; camPosY = snap[1]; camPosZ = snap[2]
            camTargetX = snap[3]; camTargetY = snap[4]; camTargetZ = snap[5]
            pendingTeleport = null
        }

        if (pendingResetCamera) {
            cameraYawDeg = playerYawDeg
            cameraPitchDeg = if (cameraMode == CameraMode.TPS_FOLLOW) 13.5f else 36f
            pendingResetCamera = false
        }

        // 2. Process discrete posture & equipment actions
        if (pendingToggleWeapon) {
            isWeaponEquipped = !isWeaponEquipped
            audioEngine?.playWeaponToggle()
            pendingToggleWeapon = false
        }

        if (pendingToggleCrouch) {
            posture = if (posture == PlayerPosture.CROUCHING) PlayerPosture.STANDING else PlayerPosture.CROUCHING
            if (posture == PlayerPosture.CROUCHING) isSprinting = false
            pendingToggleCrouch = false
        }

        if (pendingToggleSit) {
            posture = if (posture == PlayerPosture.SITTING) PlayerPosture.STANDING else PlayerPosture.SITTING
            if (posture == PlayerPosture.SITTING) isSprinting = false
            pendingToggleSit = false
        }

        if (pendingJump) {
            if (posture == PlayerPosture.SITTING) {
                // Standing up cleanly from a sit on first press
                posture = PlayerPosture.STANDING
            } else if (isGrounded && cameraMode == CameraMode.TPS_FOLLOW) {
                posture = PlayerPosture.STANDING
                verticalVelocity = 6.7f
                isGrounded = false
                audioEngine?.playJump()
            }
            pendingJump = false
        }

        // 3. Consume touch orbit deltas
        val dYaw: Float
        val dPitch: Float
        synchronized(orbitLock) {
            dYaw = pendingYawDelta
            dPitch = pendingPitchDelta
            pendingYawDelta = 0f
            pendingPitchDelta = 0f
        }
        cameraYawDeg = (cameraYawDeg + dYaw) % 360f
        val minPitch = if (cameraMode == CameraMode.TPS_FOLLOW) -12f else 18f
        val maxPitch = if (cameraMode == CameraMode.TPS_FOLLOW) 58f else 74f
        cameraPitchDeg = (cameraPitchDeg + dPitch).coerceIn(minPitch, maxPitch)

        // 4. Camera-relative horizontal movement
        val inputMag = hypot(joyX, joyY).coerceAtMost(1f)
        if (inputMag > 0.05f) {
            // Moving automatically stands the operator up from sitting
            if (posture == PlayerPosture.SITTING) {
                posture = PlayerPosture.STANDING
            }

            val yawRad = cameraYawDeg * (PI / 180.0)
            val fwdX = sin(yawRad).toFloat()
            val fwdZ = cos(yawRad).toFloat()
            val rightX = -fwdZ
            val rightZ = fwdX

            val moveDirX = fwdX * joyY + rightX * joyX
            val moveDirZ = fwdZ * joyY + rightZ * joyX
            val len = hypot(moveDirX, moveDirZ).coerceAtLeast(1e-4f)
            val nx = moveDirX / len
            val nz = moveDirZ / len

            val baseSpeed = when {
                cameraMode == CameraMode.AERIAL_RECON -> 24.0f
                posture == PlayerPosture.CROUCHING -> 2.85f
                isSprinting -> 10.6f
                else -> 5.2f
            }
            val speed = baseSpeed * inputMag
            var nextX = (playerX + nx * speed * dt).coerceIn(-162f, 162f)
            var nextZ = (playerZ + nz * speed * dt).coerceIn(-142f, 155f)

            // Smooth AABB collision sliding against static walls/furniture + closed interactive doors
            val playerRadius = 0.50f
            for (iter in 0 until 3) {
                for (box in staticColliders) {
                    if (box.maxY < 0.35f) continue
                    // Allow jumping over low obstacles if feet clear box.maxY
                    if (playerY > box.maxY - 0.12f) continue
                    if (box.pushOutCircleXZ(nextX, nextZ, playerRadius, pushScratch)) {
                        nextX = pushScratch[0]
                        nextZ = pushScratch[1]
                    }
                }
                for (door in doors) {
                    if (!door.blocksMovement()) continue
                    if (door.closedCollider.pushOutCircleXZ(nextX, nextZ, playerRadius, pushScratch)) {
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

            val targetNorm = when {
                posture == PlayerPosture.CROUCHING -> inputMag * 0.52f
                isSprinting -> inputMag
                else -> inputMag * 0.65f
            }
            currentSpeedNorm += (targetNorm - currentSpeedNorm) * (1f - exp(-10f * dt))

            val cycleRate = when {
                posture == PlayerPosture.CROUCHING -> 5.6f
                isSprinting -> 11.4f
                else -> 7.8f
            }
            walkCyclePhase += dt * cycleRate * inputMag

            // Trigger grounded footsteps smoothly at each half-cycle zero crossing
            val halfCycle = (walkCyclePhase / PI.toFloat()).toInt()
            if (isGrounded && cameraMode == CameraMode.TPS_FOLLOW && halfCycle != lastFootstepHalfCycle) {
                lastFootstepHalfCycle = halfCycle
                audioEngine?.playFootstep(
                    isSprint = isSprinting && posture == PlayerPosture.STANDING,
                    isCrouch = posture == PlayerPosture.CROUCHING
                )
            }
        } else {
            currentSpeedNorm += (0f - currentSpeedNorm) * (1f - exp(-10f * dt))
        }

        // 5. Floor / Interior Stair Elevation & Vertical Jump Physics
        val groundY = sampleFloorY(playerX, playerZ, floorZones)
        insideBuildingName = findCurrentBuildingName(playerX, playerZ, floorZones)

        if (isGrounded) {
            if (playerY > groundY + 0.35f) {
                // Stepped off an elevated edge
                isGrounded = false
            } else {
                playerY += (groundY - playerY) * (1f - exp(-18f * dt))
                if (kotlin.math.abs(playerY - groundY) < 0.005f) playerY = groundY
            }
        } else {
            verticalVelocity -= 18.5f * dt
            playerY += verticalVelocity * dt
            if (playerY <= groundY) {
                playerY = groundY
                verticalVelocity = 0f
                isGrounded = true
                audioEngine?.playLand()
            }
        }

        // 6. Context-Sensitive Interaction Detection (Nearest Door or Greeting Soldier)
        var nearestDoor: InteractiveDoor? = null
        var nearestDoorDist = 4.0f
        for (door in doors) {
            val d = door.distanceTo(playerX, playerZ)
            if (d < nearestDoorDist) {
                nearestDoorDist = d
                nearestDoor = door
            }
        }
        val nearestNpc = if (nearestDoor == null) npcManager.findNearestGreetingNpc(playerX, playerZ) else null

        currentInteractionPrompt = when {
            nearestDoor != null -> InteractionPrompt(
                label = if (nearestDoor.isOpen) "CLOSE · ${nearestDoor.buildingLabel}" else "OPEN · ${nearestDoor.buildingLabel}",
                isDoor = true,
                isDoorOpen = nearestDoor.isOpen,
                targetId = nearestDoor.id
            )
            nearestNpc != null -> InteractionPrompt(
                label = "GREET · ${nearestNpc.displayName.substringBefore(" (")}",
                isDoor = false,
                isDoorOpen = false,
                targetId = nearestNpc.id
            )
            else -> null
        }

        if (pendingInteract) {
            if (nearestDoor != null) {
                nearestDoor.isOpen = !nearestDoor.isOpen
                audioEngine?.playDoorToggle(nearestDoor.isOpen)
            } else if (nearestNpc != null) {
                nearestNpc.triggerManualGreeting()
                npcManager.lastSaluteEventText = nearestNpc.greetingLine
                npcManager.lastSaluteTimestamp = worldTime
                audioEngine?.playSaluteSnap()
            }
            pendingInteract = false
        }

        // 7. Smooth Hierarchical Player Pose Animation Blending (Zero Snapping)
        when {
            !isGrounded -> {
                HumanoidPose.setJump(targetPlayerPose, verticalVelocity, isWeaponEquipped)
            }
            posture == PlayerPosture.SITTING -> {
                HumanoidPose.setSit(targetPlayerPose, worldTime, 0.25f, isWeaponEquipped)
            }
            currentSpeedNorm > 0.06f -> {
                HumanoidPose.setLocomotion(
                    out = targetPlayerPose,
                    phase = walkCyclePhase,
                    speedNorm = currentSpeedNorm,
                    isSprinting = isSprinting && posture == PlayerPosture.STANDING,
                    isCrouching = posture == PlayerPosture.CROUCHING,
                    holdingWeapon = isWeaponEquipped
                )
            }
            posture == PlayerPosture.CROUCHING -> {
                HumanoidPose.setLocomotion(
                    out = targetPlayerPose,
                    phase = 0f,
                    speedNorm = 0f,
                    isSprinting = false,
                    isCrouching = true,
                    holdingWeapon = isWeaponEquipped
                )
            }
            else -> {
                HumanoidPose.setIdle(targetPlayerPose, worldTime, 0.1f, isWeaponEquipped)
            }
        }
        playerPose.blendTowards(targetPlayerPose, 1f - exp(-12f * dt))

        // 8. Smooth Third-Person / Aerial Camera Update with Wall & Closed-Door Avoidance
        val desired = computeDesiredCamera(staticColliders, doors)
        val smoothPos = 1f - exp(-11.5f * dt)
        val smoothTgt = 1f - exp(-14.0f * dt)
        camPosX += (desired[0] - camPosX) * smoothPos
        camPosY += (desired[1] - camPosY) * smoothPos
        camPosZ += (desired[2] - camPosZ) * smoothPos
        camTargetX += (desired[3] - camTargetX) * smoothTgt
        camTargetY += (desired[4] - camTargetY) * smoothTgt
        camTargetZ += (desired[5] - camTargetZ) * smoothTgt
    }

    private fun sampleFloorY(px: Float, pz: Float, floorZones: List<EnterableFloorZone>): Float {
        var best = 0f
        for (zone in floorZones) {
            val y = zone.sampleGroundY(px, pz)
            if (y > best) best = y
        }
        return best
    }

    private fun findCurrentBuildingName(px: Float, pz: Float, floorZones: List<EnterableFloorZone>): String? {
        for (zone in floorZones) {
            if (zone.sampleGroundY(px, pz) >= zone.floorY - 0.04f) {
                return zone.buildingName
            }
        }
        return null
    }

    private fun computeDesiredCamera(staticColliders: List<AABB>, doors: List<InteractiveDoor>): FloatArray {
        val yawRad = cameraYawDeg * (PI / 180.0)
        val pitchRad = cameraPitchDeg * (PI / 180.0)

        val fwdX = sin(yawRad).toFloat()
        val fwdZ = cos(yawRad).toFloat()
        val rightX = -fwdZ
        val rightZ = fwdX

        val isTps = (cameraMode == CameraMode.TPS_FOLLOW)
        val isIndoors = (insideBuildingName != null)
        val shoulderOffset = if (isTps) (if (isIndoors) 0.30f else 0.42f) else 0f
        val postureEyeDrop = when (posture) {
            PlayerPosture.STANDING -> 0f
            PlayerPosture.CROUCHING -> -0.34f
            PlayerPosture.SITTING -> -0.46f
        }
        val focusX = playerX + rightX * shoulderOffset
        val focusY = if (isTps) (playerY + 1.62f + postureEyeDrop) else (playerY + 2.0f)
        val focusZ = playerZ + rightZ * shoulderOffset

        val desiredDist = when {
            !isTps -> 56.0f
            isIndoors -> 3.6f // Tighter interior TPS framing so camera stays comfortably below ceiling
            else -> 5.5f
        }
        val cosP = cos(pitchRad).toFloat()
        val sinP = sin(pitchRad).toFloat()

        val offsetX = -fwdX * cosP * desiredDist
        val offsetY = sinP * desiredDist
        val offsetZ = -fwdZ * cosP * desiredDist

        var hitFrac = 1.0f
        if (isTps) {
            for (box in staticColliders) {
                if (!box.blocksCamera) continue
                val t = box.rayIntersectSegment(focusX, focusY, focusZ, offsetX, offsetY, offsetZ, pad = 0.28f)
                if (t < hitFrac) hitFrac = t
            }
            for (door in doors) {
                if (!door.blocksMovement()) continue
                val t = door.closedCollider.rayIntersectSegment(focusX, focusY, focusZ, offsetX, offsetY, offsetZ, pad = 0.25f)
                if (t < hitFrac) hitFrac = t
            }
            hitFrac = (hitFrac * 0.90f).coerceIn(0.24f, 1.0f)
        }

        val cx = focusX + offsetX * hitFrac
        val maxIndoorCamY = if (isIndoors) playerY + 2.95f else 999f
        val cy = (focusY + offsetY * hitFrac).coerceIn(playerY + 0.55f, maxIndoorCamY)
        val cz = focusZ + offsetZ * hitFrac

        val lookAhead = if (isTps) 1.6f else 0f
        val tx = focusX + fwdX * lookAhead
        val ty = focusY + (if (isTps) 0.12f else 0f)
        val tz = focusZ + fwdZ * lookAhead

        return floatArrayOf(cx, cy, cz, tx, ty, tz)
    }

    private fun lerpAngleDeg(from: Float, to: Float, alpha: Float): Float {
        var diff = ((to - from + 540f) % 360f) - 180f
        if (diff < -180f) diff += 360f
        return from + diff * alpha
    }
}
