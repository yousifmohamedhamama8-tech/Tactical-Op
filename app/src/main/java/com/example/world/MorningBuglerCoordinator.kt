package com.example.world

import com.example.engine.AABB
import com.example.engine.HumanoidPose
import com.example.engine.SoldierAppearance
import com.example.engine.WorldTimeController
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot

/**
 * Explicit finite state machine for the dedicated Morning Military Bugler (Part 4).
 *
 * Lifecycle:
 * 1. IDLE -> waits off-duty until exact 5.0 seconds before scheduled morning start.
 * 2. PLAYING_REVEILLE -> appears at designated bugle station, plays traditional Reveille bugle call
 *    with bugle-playing animation while all 8 military units wake up and gather outside their barracks.
 *    Stops ONLY once ALL 8 military units + all 8 commanders are confirmed ready outside their barracks
 *    (strictly state-based — NEVER an arbitrary fixed timer!).
 * 3. LOWERING_BUGLE -> stops Reveille audio, smoothly lowers brass bugle to side.
 * 4. WALKING_TO_PLATFORM -> walks step-by-step via ground & front Parade Platform stairs (ZERO teleportation!)
 *    to stand beside the Base Commander / Executive Officer on the Main Parade Command Platform.
 * 5. STANDING_ON_PLATFORM -> stands ceremonially beside commander during morning parade without overlap.
 * 6. DESCENDING_PLATFORM -> walks down stairs after parade dismissal and resets cleanly for the next day.
 */
enum class MorningBuglerState {
    IDLE,
    PLAYING_REVEILLE,
    LOWERING_BUGLE,
    WALKING_TO_PLATFORM,
    STANDING_ON_PLATFORM,
    DESCENDING_PLATFORM
}

/**
 * Manages the SINGLE dedicated Morning Military Bugler soldier NPC (separate from the 160 unit personnel).
 * Guarantees zero duplicate spawning, zero overlapping audio playback, state-driven Reveille termination,
 * non-teleport stair ascent onto the Parade Command Platform, and clean multi-day cycle repetition.
 */
class MorningBuglerCoordinator {

    companion object {
        const val BUGLER_ID = "morning_bugler"
        const val BUGLE_LEAD_SECONDS = WorldTimeController.MORNING_BUGLE_LEAD_SECONDS // Exact 5.0s before morning

        // Designated Morning Bugle Station: ceremonial apron just West of front Parade Platform stairs
        // (100% clear of stairs, platform colliders, flagpoles, and all 8 squad march lanes!)
        const val BUGLE_STATION_X = -5.8f
        const val BUGLE_STATION_Z = 10.6f
        const val BUGLE_STATION_YAW_DEG = 0f // Facing South (+Z) toward Parade Ground & Barracks

        // Stair ascent waypoints leading cleanly onto the Main Parade Command Platform (Y = 1.05m)
        const val STAIR_APPROACH_X = -1.65f
        const val STAIR_APPROACH_Z = 10.45f
        const val STAIR_TOP_Z = 8.20f

        // Ceremonial Parade Command Platform standing spot beside the Commander at (0.0, 1.05, 6.75)
        // 2.35m lateral separation guarantees generous space & ZERO overlap with Commander or lectern!
        const val PLATFORM_STANDING_X = -2.35f
        const val PLATFORM_STANDING_Y = MorningFormationCoordinator.PLATFORM_TOP_Y // 1.05f
        const val PLATFORM_STANDING_Z = MorningFormationCoordinator.PLATFORM_SPEECH_Z // 6.75f
        const val PLATFORM_STANDING_YAW_DEG = 0f

        private const val LOWER_BUGLE_DURATION_SEC = 0.85f
        private const val WALK_SPEED_MPS = 1.85f
        private const val STAIR_SPEED_MPS = 1.45f
    }

    @Volatile var state: MorningBuglerState = MorningBuglerState.IDLE
        private set
    @Volatile var isBugleSoundPlaying: Boolean = false
        private set
    @Volatile var holdingBugleAtLips: Boolean = false
        private set
    @Volatile var carryingBugleAtSide: Boolean = false
        private set
    @Volatile var activeBuglerInstanceCount: Int = 0
        private set
    @Volatile var bugleTriggeredAtSecondsBeforeMorning: Float = -1f
        private set
    @Volatile var bugleStoppedOnAllEightUnitsReady: Boolean = false
        private set
    @Volatile var buglePlayElapsedSec: Float = 0f
        private set
    @Volatile var completedBugleCyclesCount: Int = 0
        private set
    @Volatile var lastTriggeredDayNumber: Int = -1
        private set

    private var stateTimerSec: Float = 0f
    private var platformWalkStage: Int = 0
    private val targetPose = HumanoidPose()

    /**
     * Single persistent individual bugler soldier NPC (never duplicated; distinct from all 8 squads / 160 personnel).
     */
    val buglerNpc: NpcSoldier = NpcSoldier(
        id = BUGLER_ID,
        displayName = "Morning Reveille Bugler",
        role = NpcRole.OFFICER_SCHEDULE,
        appearance = SoldierAppearance.ADMIN_OFFICER,
        x = BUGLE_STATION_X,
        y = 0f,
        z = BUGLE_STATION_Z,
        yawDeg = BUGLE_STATION_YAW_DEG,
        homeX = BUGLE_STATION_X,
        homeZ = BUGLE_STATION_Z,
        homeYawDeg = BUGLE_STATION_YAW_DEG,
        carriesWeaponProp = false,
        saluteEligible = false,
        greetingLine = "Morning Reveille sounded, Commander.",
        unitId = BaseUnitId.INFANTRY,
        isUnitLeader = false,
        assignedBarracksId = "hq_command",
        assignedActivityZone = "parade_platform"
    )

    fun isVisible(): Boolean = state != MorningBuglerState.IDLE

    /** Resets per-day guard flag cleanly when advancing to a fresh in-game day. */
    fun notifyNewDay(dayNumber: Int) {
        if (dayNumber != lastTriggeredDayNumber) {
            if (state != MorningBuglerState.IDLE && state != MorningBuglerState.PLAYING_REVEILLE) {
                resetToIdle()
            }
            bugleStoppedOnAllEightUnitsReady = false
            bugleTriggeredAtSecondsBeforeMorning = -1f
        }
    }

    fun resetToIdle() {
        state = MorningBuglerState.IDLE
        isBugleSoundPlaying = false
        holdingBugleAtLips = false
        carryingBugleAtSide = false
        activeBuglerInstanceCount = 0
        stateTimerSec = 0f
        platformWalkStage = 0
        buglerNpc.x = BUGLE_STATION_X
        buglerNpc.y = 0f
        buglerNpc.z = BUGLE_STATION_Z
        buglerNpc.yawDeg = BUGLE_STATION_YAW_DEG
        buglerNpc.speedMps = 0f
        buglerNpc.isCurrentlyMoving = false
    }

    fun update(
        dt: Float,
        worldTime: Float,
        worldTimeHours: Float?,
        gameMinutesPerRealSecond: Float,
        currentDayNumber: Int,
        isNightTime: Boolean,
        morningFormation: MorningFormationCoordinator,
        soldiers: List<NpcSoldier>,
        colliders: List<AABB>
    ) {
        val clampedDt = dt.coerceIn(0f, 0.25f)

        // Evening / Nighttime reset (outside the 5s pre-morning lead window)
        val withinBugleLead = worldTimeHours != null && WorldTimeController.isWithinMorningBugleLeadWindow(
            hours = worldTimeHours,
            gameMinutesPerRealSecond = gameMinutesPerRealSecond,
            leadSeconds = BUGLE_LEAD_SECONDS
        )
        if (isNightTime && !withinBugleLead) {
            if (state != MorningBuglerState.IDLE) {
                resetToIdle()
            }
            return
        }

        // Trigger Reveille automatically:
        // 1. At exact <= 5.0 seconds before scheduled morning start (Part 4 §1), OR
        // 2. When morning barracks assembly begins on a new day and bugler has not yet sounded Reveille today.
        val notYetPlayedToday = lastTriggeredDayNumber != currentDayNumber
        val morningAssemblyActive = morningFormation.phase == FormationPhase.PREPARATION &&
            !morningFormation.allEightUnitsAssembledAtBarracks

        if (state == MorningBuglerState.IDLE && notYetPlayedToday && (withinBugleLead || morningAssemblyActive)) {
            val secBefore = if (worldTimeHours != null) {
                WorldTimeController.secondsUntilMorningStart(worldTimeHours, gameMinutesPerRealSecond)
            } else {
                0f
            }
            beginMorningReveille(
                dayNumber = currentDayNumber,
                secondsBeforeMorning = secBefore,
                morningFormation = morningFormation,
                soldiers = soldiers,
                colliders = colliders
            )
        }

        when (state) {
            MorningBuglerState.IDLE -> {
                isBugleSoundPlaying = false
                holdingBugleAtLips = false
                carryingBugleAtSide = false
                activeBuglerInstanceCount = 0
            }

            MorningBuglerState.PLAYING_REVEILLE -> {
                activeBuglerInstanceCount = 1
                isBugleSoundPlaying = true
                holdingBugleAtLips = true
                carryingBugleAtSide = false
                buglePlayElapsedSec += clampedDt
                stateTimerSec += clampedDt

                buglerNpc.x = BUGLE_STATION_X
                buglerNpc.z = BUGLE_STATION_Z
                buglerNpc.y = BaseNavigationGraph.sampleWorldGroundY(BUGLE_STATION_X, BUGLE_STATION_Z)
                buglerNpc.yawDeg = BUGLE_STATION_YAW_DEG
                buglerNpc.speedMps = 0f
                buglerNpc.isCurrentlyMoving = false
                HumanoidPose.setPlayingBugle(targetPose, worldTime)
                buglerNpc.pose.blendTowards(targetPose, 1f - exp(-10f * clampedDt))

                // STRICT STATE-BASED STOP CONDITION (Part 4 §4):
                // Never stop on an arbitrary fixed timer! Confirm ALL 8 military units + all 8 commanders
                // have arrived and formed cleanly outside their barracks!
                val allEightConfirmedReady = morningFormation.allEightUnitsAssembledAtBarracks ||
                    morningFormation.phase == FormationPhase.GATHERING ||
                    morningFormation.phase == FormationPhase.ALIGNED_FORMATION

                if (allEightConfirmedReady) {
                    bugleStoppedOnAllEightUnitsReady = true
                    isBugleSoundPlaying = false
                    holdingBugleAtLips = false
                    carryingBugleAtSide = true
                    state = MorningBuglerState.LOWERING_BUGLE
                    stateTimerSec = 0f
                }
            }

            MorningBuglerState.LOWERING_BUGLE -> {
                activeBuglerInstanceCount = 1
                isBugleSoundPlaying = false
                holdingBugleAtLips = false
                carryingBugleAtSide = true
                stateTimerSec += clampedDt
                buglerNpc.speedMps = 0f
                buglerNpc.isCurrentlyMoving = false
                HumanoidPose.setHoldingBugleAtSide(targetPose, worldTime)
                buglerNpc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))

                if (stateTimerSec >= LOWER_BUGLE_DURATION_SEC) {
                    state = MorningBuglerState.WALKING_TO_PLATFORM
                    stateTimerSec = 0f
                    platformWalkStage = 0
                }
            }

            MorningBuglerState.WALKING_TO_PLATFORM -> {
                activeBuglerInstanceCount = 1
                isBugleSoundPlaying = false
                holdingBugleAtLips = false
                carryingBugleAtSide = true
                stateTimerSec += clampedDt

                val reachedPlatformSpot = updateWalkToPlatform(clampedDt)
                if (reachedPlatformSpot) {
                    state = MorningBuglerState.STANDING_ON_PLATFORM
                    stateTimerSec = 0f
                    buglerNpc.x = PLATFORM_STANDING_X
                    buglerNpc.y = PLATFORM_STANDING_Y
                    buglerNpc.z = PLATFORM_STANDING_Z
                    buglerNpc.yawDeg = PLATFORM_STANDING_YAW_DEG
                    buglerNpc.speedMps = 0f
                    buglerNpc.isCurrentlyMoving = false
                }
            }

            MorningBuglerState.STANDING_ON_PLATFORM -> {
                activeBuglerInstanceCount = 1
                isBugleSoundPlaying = false
                holdingBugleAtLips = false
                carryingBugleAtSide = true
                buglerNpc.x = PLATFORM_STANDING_X
                buglerNpc.y = PLATFORM_STANDING_Y
                buglerNpc.z = PLATFORM_STANDING_Z
                buglerNpc.yawDeg = BaseNavigationGraph.lerpAngleDeg(
                    buglerNpc.yawDeg, PLATFORM_STANDING_YAW_DEG, 1f - exp(-8f * clampedDt)
                )
                buglerNpc.speedMps = 0f
                buglerNpc.isCurrentlyMoving = false
                HumanoidPose.setHoldingBugleAtSide(targetPose, worldTime)
                buglerNpc.pose.blendTowards(targetPose, 1f - exp(-8f * clampedDt))

                // Once midday dismissal completes (parade ground cleared), walk cleanly down the stairs!
                if (morningFormation.phase == FormationPhase.INACTIVE &&
                    morningFormation.isMorningCycleCompletedToday()
                ) {
                    state = MorningBuglerState.DESCENDING_PLATFORM
                    stateTimerSec = 0f
                    platformWalkStage = 0
                }
            }

            MorningBuglerState.DESCENDING_PLATFORM -> {
                activeBuglerInstanceCount = 1
                isBugleSoundPlaying = false
                holdingBugleAtLips = false
                carryingBugleAtSide = true
                val reachedGround = updateWalkOffPlatform(clampedDt)
                if (reachedGround) {
                    completedBugleCyclesCount++
                    resetToIdle()
                }
            }
        }
    }

    private fun beginMorningReveille(
        dayNumber: Int,
        secondsBeforeMorning: Float,
        morningFormation: MorningFormationCoordinator,
        soldiers: List<NpcSoldier>,
        colliders: List<AABB>
    ) {
        lastTriggeredDayNumber = dayNumber
        bugleTriggeredAtSecondsBeforeMorning = secondsBeforeMorning
        bugleStoppedOnAllEightUnitsReady = false
        buglePlayElapsedSec = 0f
        stateTimerSec = 0f
        platformWalkStage = 0
        state = MorningBuglerState.PLAYING_REVEILLE
        isBugleSoundPlaying = true
        holdingBugleAtLips = true
        carryingBugleAtSide = false
        activeBuglerInstanceCount = 1

        buglerNpc.x = BUGLE_STATION_X
        buglerNpc.z = BUGLE_STATION_Z
        buglerNpc.y = BaseNavigationGraph.sampleWorldGroundY(BUGLE_STATION_X, BUGLE_STATION_Z)
        buglerNpc.yawDeg = BUGLE_STATION_YAW_DEG
        buglerNpc.speedMps = 0f
        buglerNpc.isCurrentlyMoving = false

        // Trigger automatic morning barracks assembly for all 8 units while Reveille plays!
        if (morningFormation.phase == FormationPhase.INACTIVE && !morningFormation.isCommanderSummonActive) {
            morningFormation.forceStartMorningAssembly(soldiers, colliders)
        }
    }

    /**
     * Step-by-step non-teleport walk from Bugle Station (-5.8, 0, 10.6) -> front stair base (-1.65, 0, 10.45)
     * -> climb front stairs cleanly up to Y=1.05 (-1.65, 1.05, 8.20) -> ceremonial platform spot (-2.35, 1.05, 6.75).
     */
    private fun updateWalkToPlatform(dt: Float): Boolean {
        val (tx, tz, speed, climbing) = when (platformWalkStage) {
            0 -> Quad4(STAIR_APPROACH_X, STAIR_APPROACH_Z, WALK_SPEED_MPS, false)
            1 -> Quad4(STAIR_APPROACH_X, STAIR_TOP_Z, STAIR_SPEED_MPS, true)
            else -> Quad4(PLATFORM_STANDING_X, PLATFORM_STANDING_Z, WALK_SPEED_MPS, false)
        }

        val dx = tx - buglerNpc.x
        val dz = tz - buglerNpc.z
        val dist = hypot(dx, dz)
        if (dist <= 0.10f) {
            buglerNpc.x = tx
            buglerNpc.z = tz
            if (platformWalkStage == 1) {
                buglerNpc.y = PLATFORM_STANDING_Y
            }
            if (platformWalkStage < 2) {
                platformWalkStage++
                return false
            }
            buglerNpc.y = PLATFORM_STANDING_Y
            return true
        }

        val step = (speed * dt).coerceAtMost(dist)
        buglerNpc.x += (dx / dist) * step
        buglerNpc.z += (dz / dist) * step
        buglerNpc.yawDeg = BaseNavigationGraph.lerpAngleDeg(
            buglerNpc.yawDeg,
            (atan2(dx.toDouble(), dz.toDouble()) * 180.0 / PI).toFloat(),
            1f - exp(-10f * dt)
        )
        buglerNpc.speedMps = if (dt > 0.0001f) step / dt else 0f
        buglerNpc.isCurrentlyMoving = true
        buglerNpc.walkPhase += step * 3.4f

        buglerNpc.y = when (platformWalkStage) {
            0 -> BaseNavigationGraph.sampleWorldGroundY(buglerNpc.x, buglerNpc.z)
            1 -> {
                val frac = ((STAIR_APPROACH_Z - buglerNpc.z) / (STAIR_APPROACH_Z - STAIR_TOP_Z)).coerceIn(0f, 1f)
                PLATFORM_STANDING_Y * frac
            }
            else -> PLATFORM_STANDING_Y
        }

        if (climbing) {
            HumanoidPose.setStairClimb(targetPose, buglerNpc.walkPhase, 0.85f, ascending = true, holdingWeapon = false)
        } else {
            HumanoidPose.setMarching(targetPose, buglerNpc.walkPhase, 0.80f, holdingWeapon = false)
        }
        buglerNpc.pose.blendTowards(targetPose, 1f - exp(-11f * dt))
        return false
    }

    private fun updateWalkOffPlatform(dt: Float): Boolean {
        val (tx, tz, speed, descending) = when (platformWalkStage) {
            0 -> Quad4(STAIR_APPROACH_X, STAIR_TOP_Z, WALK_SPEED_MPS, false)
            1 -> Quad4(STAIR_APPROACH_X, STAIR_APPROACH_Z, STAIR_SPEED_MPS, true)
            else -> Quad4(BUGLE_STATION_X, BUGLE_STATION_Z, WALK_SPEED_MPS, false)
        }
        val dx = tx - buglerNpc.x
        val dz = tz - buglerNpc.z
        val dist = hypot(dx, dz)
        if (dist <= 0.12f) {
            buglerNpc.x = tx
            buglerNpc.z = tz
            if (platformWalkStage < 2) {
                platformWalkStage++
                return false
            }
            buglerNpc.y = 0f
            return true
        }
        val step = (speed * dt).coerceAtMost(dist)
        buglerNpc.x += (dx / dist) * step
        buglerNpc.z += (dz / dist) * step
        buglerNpc.yawDeg = BaseNavigationGraph.lerpAngleDeg(
            buglerNpc.yawDeg,
            (atan2(dx.toDouble(), dz.toDouble()) * 180.0 / PI).toFloat(),
            1f - exp(-10f * dt)
        )
        buglerNpc.speedMps = if (dt > 0.0001f) step / dt else 0f
        buglerNpc.isCurrentlyMoving = true
        buglerNpc.walkPhase += step * 3.4f
        buglerNpc.y = when (platformWalkStage) {
            0 -> PLATFORM_STANDING_Y
            1 -> {
                val frac = ((buglerNpc.z - STAIR_TOP_Z) / (STAIR_APPROACH_Z - STAIR_TOP_Z)).coerceIn(0f, 1f)
                PLATFORM_STANDING_Y * (1f - frac)
            }
            else -> BaseNavigationGraph.sampleWorldGroundY(buglerNpc.x, buglerNpc.z)
        }
        if (descending) {
            HumanoidPose.setStairClimb(targetPose, buglerNpc.walkPhase, 0.85f, ascending = false, holdingWeapon = false)
        } else {
            HumanoidPose.setMarching(targetPose, buglerNpc.walkPhase, 0.80f, holdingWeapon = false)
        }
        buglerNpc.pose.blendTowards(targetPose, 1f - exp(-11f * dt))
        return false
    }

    private data class Quad4(val x: Float, val z: Float, val speed: Float, val onStairs: Boolean)
}
