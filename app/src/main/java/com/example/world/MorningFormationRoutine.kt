package com.example.world

import com.example.engine.AABB
import com.example.engine.HumanoidPose
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot

/**
 * Phase 09: Daily Morning Formation & Military Gatherings Coordinator.
 *
 * - Runs automatically during the Morning Formation Window (06:45–08:15) OR on Commander order.
 * - Uses the existing Central Parade Ground (X: -36..+36, Z: 6..40) facing the Reviewing Stand (Z = 6.2).
 * - Preserves essential indoor/security/hospital/kitchen/gate/airfield posts while assembling
 *   eligible field, training, and patrol units in neat spaced battalion lines.
 * - Supports Commander presence detection, formal salute/inspection, fictional administrative
 *   announcements (EN & AR), live attendance count, and clean dispersal to daily duties.
 */
enum class FormationPhase {
    INACTIVE,
    PREPARATION,
    GATHERING,
    ALIGNED_FORMATION,
    DISPERSING
}

enum class NpcFormationState {
    NORMAL_DUTY,
    WALKING_TO_PARADE,
    STANDING_FORMATION,
    RETURNING_TO_DUTY
}

data class FormationSlot(
    val battalionIndex: Int,
    val x: Float,
    val z: Float,
    val yawDeg: Float,
    val isLeaderSlot: Boolean
)

class MorningFormationCoordinator {

    @Volatile var phase: FormationPhase = FormationPhase.INACTIVE
    @Volatile var presentCount: Int = 0
    @Volatile var expectedCount: Int = 0
    @Volatile var commanderOnParade: Boolean = false
    @Volatile var commanderInspected: Boolean = false
    @Volatile var announcementIndex: Int = 0
    @Volatile var phaseTimerSec: Float = 0f

    private var manualOverrideTimer: Float = 0f
    private val assignedSlots = HashMap<String, FormationSlot>()
    private val targetPose = HumanoidPose()
    private val pushScratch = FloatArray(2)

    private val announcementsEn = listOf(
        "06:45 — Units assembling on Central Parade Ground for morning roll call.",
        "Daily Operations Briefing: Airfield flight ops, motor pool checks, and perimeter patrols active.",
        "Administrative Notice: Maintain vehicle maintenance logs and checkpoint inspection standards.",
        "Commander inspection complete — units prepare to disperse to assigned base sectors."
    )

    private val announcementsAr = listOf(
        "06:45 — تجمع الوحدات في ساحة العرض المركزية للطابور الصباحي.",
        "إيجاز العمليات اليومي: عمليات المطار وصيانة الأسطول ودوريات المحيط في حالة جاهزية.",
        "توجيه إداري: الالتزام بسجلات صيانة المركبات وإجراءات التفتيش عند البوابة الرئيسية.",
        "تم تفتيش الطابور من القائد — تستعد الوحدات للانتشار إلى قطاعات العمل اليومية."
    )

    fun currentAnnouncement(isArabic: Boolean): String {
        val list = if (isArabic) announcementsAr else announcementsEn
        return list[announcementIndex.coerceIn(0, list.lastIndex)]
    }

    fun triggerManualFormation(durationSec: Float = 65f) {
        manualOverrideTimer = durationSec
        if (phase == FormationPhase.INACTIVE || phase == FormationPhase.DISPERSING) {
            phase = FormationPhase.PREPARATION
            phaseTimerSec = 0f
            commanderInspected = false
            announcementIndex = 0
        }
    }

    fun performCommanderInspection(): Boolean {
        if (phase == FormationPhase.INACTIVE) return false
        commanderInspected = true
        announcementIndex = 3
        return true
    }

    fun getAssignedSlotsSnapshot(): List<FormationSlot> = assignedSlots.values.toList()

    fun isFormationParticipant(npc: NpcSoldier): Boolean {
        if (npc.transportState != PassengerTransportState.NONE) return false
        return when (npc.role) {
            NpcRole.TRAIN_GROUP_A,
            NpcRole.TRAIN_GROUP_A_LEADER,
            NpcRole.TRAIN_GROUP_B,
            NpcRole.TRAIN_GROUP_B_LEADER,
            NpcRole.TRAIN_GROUP_C_RANGE,
            NpcRole.TRAIN_GROUP_C_LEADER,
            NpcRole.BASE_PATROL,
            NpcRole.TROOP_WAITING_SOLDIER,
            NpcRole.BASE_RUNNER -> true
            else -> false
        }
    }

    fun update(
        dt: Float,
        worldTime: Float,
        isMorningWindow: Boolean,
        isNightTime: Boolean,
        playerX: Float,
        playerZ: Float,
        soldiers: List<NpcSoldier>,
        colliders: List<AABB>,
        doors: List<InteractiveDoor>,
        vehicles: List<DrivableVehicle>
    ) {
        val clampedDt = dt.coerceIn(0f, 0.1f)
        if (manualOverrideTimer > 0f) {
            manualOverrideTimer = (manualOverrideTimer - clampedDt).coerceAtLeast(0f)
        }

        val shouldRun = !isNightTime && (isMorningWindow || manualOverrideTimer > 0f)
        commanderOnParade = (playerX in -36f..36f) && (playerZ in 5f..41f)

        // Phase transitions
        if (!shouldRun) {
            if (phase != FormationPhase.INACTIVE && phase != FormationPhase.DISPERSING) {
                phase = FormationPhase.DISPERSING
                phaseTimerSec = 0f
                for (npc in soldiers) {
                    if (npc.formationState != NpcFormationState.NORMAL_DUTY) {
                        npc.formationState = NpcFormationState.RETURNING_TO_DUTY
                    }
                }
            }
        } else {
            if (phase == FormationPhase.INACTIVE) {
                phase = FormationPhase.PREPARATION
                phaseTimerSec = 0f
                commanderInspected = false
                announcementIndex = 0
                assignFormationSlots(soldiers)
            }
        }

        if (phase == FormationPhase.INACTIVE) {
            presentCount = 0
            expectedCount = 0
            return
        }

        phaseTimerSec += clampedDt

        when (phase) {
            FormationPhase.PREPARATION -> {
                if (assignedSlots.isEmpty()) assignFormationSlots(soldiers)
                announcementIndex = 0
                if (phaseTimerSec >= 4.0f) {
                    phase = FormationPhase.GATHERING
                    phaseTimerSec = 0f
                    for (npc in soldiers) {
                        if (assignedSlots.containsKey(npc.id) && npc.transportState == PassengerTransportState.NONE) {
                            npc.formationState = NpcFormationState.WALKING_TO_PARADE
                        }
                    }
                }
            }

            FormationPhase.GATHERING -> {
                var arrived = 0
                val total = assignedSlots.size
                for (npc in soldiers) {
                    val slot = assignedSlots[npc.id] ?: continue
                    if (npc.transportState != PassengerTransportState.NONE) continue
                    if (npc.formationState == NpcFormationState.NORMAL_DUTY) {
                        npc.formationState = NpcFormationState.WALKING_TO_PARADE
                    }
                    if (npc.formationState == NpcFormationState.WALKING_TO_PARADE) {
                        val reached = moveNpcSafely(npc, slot.x, slot.z, 2.35f, clampedDt, colliders, doors, vehicles)
                        if (reached) {
                            npc.x = slot.x
                            npc.z = slot.z
                            npc.formationState = NpcFormationState.STANDING_FORMATION
                        }
                    }
                    if (npc.formationState == NpcFormationState.STANDING_FORMATION) {
                        arrived++
                        npc.yawDeg = lerpAngle(npc.yawDeg, slot.yawDeg, 1f - exp(-7f * clampedDt))
                        HumanoidPose.setFormationDrill(targetPose, worldTime * 5f, marching = false)
                        npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                    }
                }
                presentCount = arrived
                expectedCount = total
                if ((total > 0 && arrived >= (total * 0.72f).toInt()) || phaseTimerSec >= 22f) {
                    phase = FormationPhase.ALIGNED_FORMATION
                    phaseTimerSec = 0f
                    announcementIndex = 1
                }
            }

            FormationPhase.ALIGNED_FORMATION -> {
                var arrived = 0
                val total = assignedSlots.size
                // Rotate fictional administrative announcements cleanly every 12 seconds unless inspected
                if (!commanderInspected) {
                    announcementIndex = 1 + ((phaseTimerSec / 12f).toInt() % 2)
                }
                for (npc in soldiers) {
                    val slot = assignedSlots[npc.id] ?: continue
                    if (npc.transportState != PassengerTransportState.NONE) continue
                    if (npc.formationState == NpcFormationState.WALKING_TO_PARADE) {
                        val reached = moveNpcSafely(npc, slot.x, slot.z, 2.35f, clampedDt, colliders, doors, vehicles)
                        if (reached) {
                            npc.x = slot.x
                            npc.z = slot.z
                            npc.formationState = NpcFormationState.STANDING_FORMATION
                        }
                    }
                    if (npc.formationState == NpcFormationState.STANDING_FORMATION) {
                        arrived++
                        npc.isCurrentlyMoving = false
                        val faceYaw = if (commanderOnParade && commanderInspected) {
                            (atan2((playerX - npc.x).toDouble(), (playerZ - npc.z).toDouble()) * 180.0 / PI).toFloat()
                        } else {
                            slot.yawDeg
                        }
                        npc.yawDeg = lerpAngle(npc.yawDeg, faceYaw, 1f - exp(-6f * clampedDt))
                        if (commanderInspected || (commanderOnParade && (phaseTimerSec % 10f) < 3.5f)) {
                            HumanoidPose.setSalute(targetPose)
                        } else if (slot.isLeaderSlot) {
                            HumanoidPose.setSupervising(targetPose, worldTime, npc.phaseOffset)
                        } else {
                            HumanoidPose.setFormationDrill(targetPose, worldTime * 5.2f, marching = false)
                        }
                        npc.pose.blendTowards(targetPose, 1f - exp(-9f * clampedDt))
                    }
                }
                presentCount = arrived
                expectedCount = total
            }

            FormationPhase.DISPERSING -> {
                var stillReturning = 0
                for (npc in soldiers) {
                    if (npc.formationState != NpcFormationState.RETURNING_TO_DUTY) continue
                    if (npc.transportState != PassengerTransportState.NONE) {
                        npc.formationState = NpcFormationState.NORMAL_DUTY
                        continue
                    }
                    val reached = moveNpcSafely(npc, npc.homeX, npc.homeZ, 2.15f, clampedDt, colliders, doors, vehicles)
                    if (reached) {
                        npc.formationState = NpcFormationState.NORMAL_DUTY
                        npc.state = NpcState.IDLE
                    } else {
                        stillReturning++
                    }
                }
                presentCount = 0
                if (stillReturning == 0 || phaseTimerSec >= 24f) {
                    for (npc in soldiers) {
                        if (npc.formationState != NpcFormationState.NORMAL_DUTY) {
                            npc.formationState = NpcFormationState.NORMAL_DUTY
                        }
                    }
                    assignedSlots.clear()
                    phase = FormationPhase.INACTIVE
                    phaseTimerSec = 0f
                    expectedCount = 0
                }
            }

            FormationPhase.INACTIVE -> Unit
        }
    }

    private fun assignFormationSlots(soldiers: List<NpcSoldier>) {
        assignedSlots.clear()
        val eligible = soldiers.filter { isFormationParticipant(it) && it.y < 1.0f }
        val leaders = eligible.filter {
            it.role == NpcRole.TRAIN_GROUP_A_LEADER ||
                it.role == NpcRole.TRAIN_GROUP_B_LEADER ||
                it.role == NpcRole.TRAIN_GROUP_C_LEADER
        }
        val troops = eligible.filterNot { leaders.contains(it) }

        // Phase 10 Organized Parade Formation:
        // 3 compact, gap-free platoon blocks centered on the Central Parade Ground (X = -16, 0, +16)
        // facing North (yaw = 180f) toward the Reviewing Stand (Z = 6.2) with exact uniform 2.05m x 2.00m spacing.
        val platoonCenters = floatArrayOf(-16.0f, 0.0f, 16.0f)
        for ((idx, leader) in leaders.take(3).withIndex()) {
            assignedSlots[leader.id] = FormationSlot(
                battalionIndex = idx,
                x = platoonCenters[idx],
                z = 14.4f,
                yawDeg = 180f, // Facing North toward Reviewing Stand (Z = 6.2)
                isLeaderSlot = true
            )
        }

        // Fill each platoon block sequentially row-by-row (4 columns per platoon x up to 4 rows = 48 max troops)
        // so there are ZERO random empty gaps inside any row or block!
        val colsPerPlatoon = 4
        val colSpacingM = 2.05f
        val rowSpacingM = 2.00f
        val baseRowZ = 17.6f
        val maxTroops = troops.take(48)
        val perPlatoonCounts = IntArray(3)
        // Balanced distribution across the 3 platoons without holes
        val basePerPlatoon = maxTroops.size / 3
        val remainder = maxTroops.size % 3
        for (p in 0..2) {
            perPlatoonCounts[p] = basePerPlatoon + if (p < remainder) 1 else 0
        }

        var cursor = 0
        for (platoon in 0..2) {
            val count = perPlatoonCounts[platoon]
            val centerX = platoonCenters[platoon]
            for (localIdx in 0 until count) {
                if (cursor >= maxTroops.size) break
                val soldier = maxTroops[cursor++]
                val row = localIdx / colsPerPlatoon
                val col = localIdx % colsPerPlatoon
                // Center partial last row cleanly so the block looks crisp and military!
                val rowStart = row * colsPerPlatoon
                val itemsInRow = (count - rowStart).coerceIn(1, colsPerPlatoon)
                val halfSpan = (itemsInRow - 1) * 0.5f
                val sx = centerX + (col - halfSpan) * colSpacingM
                val sz = baseRowZ + row * rowSpacingM
                assignedSlots[soldier.id] = FormationSlot(
                    battalionIndex = platoon,
                    x = sx,
                    z = sz,
                    yawDeg = 180f,
                    isLeaderSlot = false
                )
            }
        }
        expectedCount = assignedSlots.size
    }

    private fun moveNpcSafely(
        npc: NpcSoldier,
        tx: Float,
        tz: Float,
        speed: Float,
        dt: Float,
        colliders: List<AABB>,
        doors: List<InteractiveDoor>,
        vehicles: List<DrivableVehicle>
    ): Boolean {
        val dx = tx - npc.x
        val dz = tz - npc.z
        val dist = hypot(dx, dz)
        if (dist < 0.45f) {
            npc.isCurrentlyMoving = false
            return true
        }
        val nx = dx / dist
        val nz = dz / dist
        var nextX = npc.x + nx * speed * dt
        var nextZ = npc.z + nz * speed * dt

        for (box in colliders) {
            if (box.maxY < 0.35f || box.minY > 1.8f) continue
            if (box.pushOutCircleXZ(nextX, nextZ, 0.38f, pushScratch)) {
                nextX = pushScratch[0]
                nextZ = pushScratch[1]
            }
        }
        for (door in doors) {
            if (door.distanceTo(nextX, nextZ) < 3.4f && !door.isOpen) door.isOpen = true
            if (door.blocksMovement() && door.closedCollider.pushOutCircleXZ(nextX, nextZ, 0.38f, pushScratch)) {
                nextX = pushScratch[0]
                nextZ = pushScratch[1]
            }
        }
        for (veh in vehicles) {
            if (veh.worldColliderAabb().pushOutCircleXZ(nextX, nextZ, 0.55f, pushScratch)) {
                nextX = pushScratch[0]
                nextZ = pushScratch[1]
            }
        }

        npc.x = nextX
        npc.z = nextZ
        val desiredYaw = (atan2(nx.toDouble(), nz.toDouble()) * 180.0 / PI).toFloat()
        npc.yawDeg = lerpAngle(npc.yawDeg, desiredYaw, 1f - exp(-7.5f * dt))
        npc.walkPhase += dt * speed * 3.8f
        npc.isCurrentlyMoving = true
        HumanoidPose.setLocomotion(targetPose, npc.walkPhase, 0.58f, isSprinting = false, isCrouching = false, holdingWeapon = npc.carriesWeaponProp)
        npc.pose.blendTowards(targetPose, 1f - exp(-9.5f * dt))
        return false
    }

    private fun lerpAngle(from: Float, to: Float, alpha: Float): Float {
        var diff = ((to - from + 540f) % 360f) - 180f
        if (diff < -180f) diff += 360f
        return from + diff * alpha
    }
}
