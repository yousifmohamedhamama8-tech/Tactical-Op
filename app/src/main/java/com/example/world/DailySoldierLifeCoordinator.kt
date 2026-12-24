package com.example.world

import com.example.engine.AABB
import com.example.engine.HumanoidPose
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

enum class DailyRoutinePhase(val labelEn: String, val labelAr: String) {
    MORNING_PARADE("Morning Parade", "الطابور الصباحي"),
    MIDDAY_TRAINING("Daily Training & Duties", "التدريبات والمهام اليومية"),
    AFTERNOON_MEALS_AND_REST("Lunch & Rest Period", "الغداء وفترة الراحة"),
    EVENING_PRAYER("Evening Prayer at Base Mosque", "صلاة المساء في مسجد القاعدة"),
    EVENING_DUTIES("Evening Duties & Security Prep", "المهام المسائية وتجهيز الحراسة"),
    NIGHT_BARRACKS("Night Barracks & Guard Shift", "المبيت الليلي ونوبات الحراسة")
}

/**
 * Update 16: Authoritative per-unit daily schedule definition binding each of the exact 10 units
 * to its dedicated barracks, exclusive training/workplace destination, and rest area.
 */
data class DailyUnitScheduleEntry(
    val unit: BaseUnitId,
    val barracksId: String,
    val workDestX: Float,
    val workDestZ: Float,
    val restAreaX: Float,
    val restAreaZ: Float,
    val participatesInPrayer: Boolean
)

enum class TrainingGroupType(
    val labelEn: String,
    val labelAr: String,
    val stationX: Float,
    val stationZ: Float,
    val ownerUnit: BaseUnitId
) {
    RUNNING(
        "Infantry Running Track",
        "مضمار الجري لفرقة المشاة",
        -84.0f,
        90.0f,
        BaseUnitId.INFANTRY
    ),
    SWIMMING_POOL(
        "Combat Divers Swimming Pool",
        "مسبح الغواصين القتاليين",
        WorldExpansionTownsBuilder.SWIMMING_POOL.centerX,
        WorldExpansionTownsBuilder.SWIMMING_POOL.centerZ,
        BaseUnitId.FROGMEN
    ),
    FICTIONAL_TARGET_RANGE(
        "Shooting Squad Range",
        "ميدان الرماية لفرقة الرماية",
        -118.0f,
        89.5f,
        BaseUnitId.MARKSMANSHIP
    ),
    PUSHUPS(
        "Special Forces Push-Up Field",
        "ساحة تمارين الضغط للقوات الخاصة",
        -51.5f,
        90.5f,
        BaseUnitId.COMMANDOS
    ),
    WEIGHTLIFTING(
        "Endurance Weightlifting Gym",
        "صالة رفع الأثقال لفرقة التحمل",
        WorldExpansionTownsBuilder.WEIGHTLIFTING_PAD_X,
        WorldExpansionTownsBuilder.WEIGHTLIFTING_PAD_Z,
        BaseUnitId.ENDURANCE
    )
}

data class TrainingGroupStatus(
    val group: TrainingGroupType,
    val activeCount: Int,
    val leaderName: String
)

/**
 * Complete Daily Soldier Life Coordinator for IRON BASE.
 * Synchronizes all 5 primary military squads (105 personnel) + 5 support units (55 personnel):
 * - 5 Primary Squads -> 5 physically separated exclusive training facilities (ZERO cross-unit entry):
 *   1. INFANTRY (Infantry Squad) -> Running Track (-84.0, 90.0)
 *   2. FROGMEN (Combat Divers Squad) -> Swimming Pool (-168.0, 84.0) via East deck/stairs
 *   3. MARKSMANSHIP (Shooting Squad) -> Shooting Range (-118.0, 89.5) — ONLY squad with training firearms
 *   4. COMMANDOS (Special Forces Squad) -> Push-Up Training Field (-51.5, 90.5)
 *   5. ENDURANCE (Endurance Squad) -> Weightlifting Training Field / Dedicated Gym (-86.0, 64.5)
 * - 5 Support Units -> Dedicated existing workplaces & rest rules.
 */
class DailySoldierLifeCoordinator {

    companion object {
        /** Authoritative single-source schedule registry for all 10 military & support units. */
        val UNIT_SCHEDULES: Map<BaseUnitId, DailyUnitScheduleEntry> = mapOf(
            BaseUnitId.INFANTRY to DailyUnitScheduleEntry(
                BaseUnitId.INFANTRY, "barracks_1", -84.0f, 90.0f,
                BaseExpansionAndMosqueBuilder.REST_HALL_CX, BaseExpansionAndMosqueBuilder.REST_HALL_CZ,
                participatesInPrayer = true
            ),
            BaseUnitId.FROGMEN to DailyUnitScheduleEntry(
                BaseUnitId.FROGMEN, "barracks_3",
                WorldExpansionTownsBuilder.SWIMMING_POOL.centerX, WorldExpansionTownsBuilder.SWIMMING_POOL.centerZ,
                BaseExpansionAndMosqueBuilder.REST_HALL_CX, BaseExpansionAndMosqueBuilder.REST_HALL_CZ,
                participatesInPrayer = true
            ),
            BaseUnitId.MARKSMANSHIP to DailyUnitScheduleEntry(
                BaseUnitId.MARKSMANSHIP, "barracks_4", -118.0f, 89.5f,
                BaseExpansionAndMosqueBuilder.REST_HALL_CX, BaseExpansionAndMosqueBuilder.REST_HALL_CZ,
                participatesInPrayer = true
            ),
            BaseUnitId.COMMANDOS to DailyUnitScheduleEntry(
                BaseUnitId.COMMANDOS, "barracks_2", -51.5f, 90.5f,
                BaseExpansionAndMosqueBuilder.REST_HALL_CX, BaseExpansionAndMosqueBuilder.REST_HALL_CZ,
                participatesInPrayer = true
            ),
            BaseUnitId.ENDURANCE to DailyUnitScheduleEntry(
                BaseUnitId.ENDURANCE, "barracks_5",
                WorldExpansionTownsBuilder.WEIGHTLIFTING_PAD_X, WorldExpansionTownsBuilder.WEIGHTLIFTING_PAD_Z,
                BaseExpansionAndMosqueBuilder.REST_HALL_CX, BaseExpansionAndMosqueBuilder.REST_HALL_CZ,
                participatesInPrayer = true
            ),
            BaseUnitId.MAINTENANCE to DailyUnitScheduleEntry(
                BaseUnitId.MAINTENANCE, "barracks_6", 104.0f, 22.0f,
                BaseExpansionAndMosqueBuilder.REST_HALL_CX, BaseExpansionAndMosqueBuilder.REST_HALL_CZ,
                participatesInPrayer = true
            ),
            BaseUnitId.MEDICAL to DailyUnitScheduleEntry(
                BaseUnitId.MEDICAL, "barracks_7", 64.0f, 67.0f,
                BaseExpansionAndMosqueBuilder.REST_HALL_CX, BaseExpansionAndMosqueBuilder.REST_HALL_CZ,
                participatesInPrayer = false
            ),
            BaseUnitId.KITCHEN to DailyUnitScheduleEntry(
                BaseUnitId.KITCHEN, "barracks_8", BuildingInteriorsBuilder.CANTEEN_CX, 76.0f,
                BaseExpansionAndMosqueBuilder.REST_HALL_CX, BaseExpansionAndMosqueBuilder.REST_HALL_CZ,
                participatesInPrayer = false
            ),
            BaseUnitId.NIGHT_SECURITY to DailyUnitScheduleEntry(
                BaseUnitId.NIGHT_SECURITY, "barracks_9", -121.0f, 3.5f,
                -121.0f, 3.5f,
                participatesInPrayer = false
            ),
            BaseUnitId.BALLISTIC to DailyUnitScheduleEntry(
                BaseUnitId.BALLISTIC, "barracks_10", 70.0f, -66.0f,
                BaseExpansionAndMosqueBuilder.REST_HALL_CX, BaseExpansionAndMosqueBuilder.REST_HALL_CZ,
                participatesInPrayer = true
            )
        )

        fun trainingGroupForUnit(unit: BaseUnitId): TrainingGroupType? = when (unit) {
            BaseUnitId.INFANTRY -> TrainingGroupType.RUNNING
            BaseUnitId.FROGMEN -> TrainingGroupType.SWIMMING_POOL
            BaseUnitId.MARKSMANSHIP -> TrainingGroupType.FICTIONAL_TARGET_RANGE
            BaseUnitId.COMMANDOS -> TrainingGroupType.PUSHUPS
            BaseUnitId.ENDURANCE -> TrainingGroupType.WEIGHTLIFTING
            else -> null
        }

        fun unitForTrainingGroup(group: TrainingGroupType): BaseUnitId = group.ownerUnit
    }

    @Volatile var currentPhase: DailyRoutinePhase = DailyRoutinePhase.MORNING_PARADE; private set
    @Volatile var activeTrainingGroupCounts: Map<TrainingGroupType, Int> = emptyMap(); private set
    @Volatile var totalSoldiersInTraining: Int = 0; private set
    @Volatile var activePrayerParticipantsCount: Int = 0; private set
    @Volatile var activePrayerWaveIndex: Int = 0; private set
    @Volatile var activeRestingSoldiersCount: Int = 0; private set
    @Volatile var completedDaysCount: Int = 0; private set

    /**
     * Part 4 Simultaneous Training Gate:
     * Controlled by [DailyMilitaryLifecycleCoordinator]. When `false`, squads that have already reached their
     * assigned training facility remain cleanly stationary at attention until ALL FIVE squads (105/105) arrive.
     */
    @Volatile var trainingStartAuthorized: Boolean = true

    /**
     * When non-null, overrides the hour-based phase check for primary squad training so
     * [DailyMilitaryLifecycleCoordinator] strictly governs TrainingActive vs Dining vs EveningReturn.
     */
    @Volatile var externalTrainingActiveOverride: Boolean? = null

    /**
     * When true, suppresses autonomous mosque/rest overrides for primary squads during coordinated
     * dining or evening barracks return windows.
     */
    @Volatile var suppressAutonomousPrimaryActivities: Boolean = false

    private val groupAssignments = HashMap<String, TrainingGroupType>()
    private val groupSlotIndices = HashMap<String, Int>()
    private val groupLeaders = HashMap<TrainingGroupType, String>()
    // Maps soldierId -> Pair(waveIndex 0 or 1, interiorSlotIndex 0..23)
    private val prayerWaveAssignments = HashMap<String, Pair<Int, Int>>()
    private val restSeatAssignments = HashMap<String, Int>()
    private var elapsedSec: Float = 0f
    private var lastObservedHour: Float = -1f

    private val npcNavTargets = HashMap<String, Pair<Float, Float>>()

    fun phaseForHour(worldTimeHours: Float): DailyRoutinePhase {
        val h = ((worldTimeHours % 24f) + 24f) % 24f
        return when {
            h >= 6.0f && h < 11.50f -> DailyRoutinePhase.MORNING_PARADE
            h >= 11.50f && h < 14.25f -> DailyRoutinePhase.MIDDAY_TRAINING
            h >= 14.25f && h < 16.0f -> DailyRoutinePhase.AFTERNOON_MEALS_AND_REST
            h >= 16.0f && h < 17.75f -> DailyRoutinePhase.EVENING_PRAYER
            h >= 17.75f && h < 20.0f -> DailyRoutinePhase.EVENING_DUTIES
            else -> DailyRoutinePhase.NIGHT_BARRACKS
        }
    }

    fun getTrainingGroupStatuses(): List<TrainingGroupStatus> {
        return TrainingGroupType.entries.map { type ->
            TrainingGroupStatus(
                group = type,
                activeCount = activeTrainingGroupCounts[type] ?: 0,
                leaderName = groupLeaders[type] ?: "${type.ownerUnit.labelEn} Commander"
            )
        }
    }

    fun getAssignedGroup(soldierId: String): TrainingGroupType? = groupAssignments[soldierId]

    fun update(
        dt: Float,
        worldTimeHours: Float,
        soldiers: List<NpcSoldier>,
        staticColliders: List<AABB>,
        doors: List<InteractiveDoor> = emptyList(),
        vehicles: List<DrivableVehicle> = emptyList()
    ) {
        val stepDt = dt.coerceIn(0f, 0.25f)
        elapsedSec += stepDt
        val normHour = ((worldTimeHours % 24f) + 24f) % 24f
        if (lastObservedHour > 20f && normHour < 8f) {
            completedDaysCount++
        }
        lastObservedHour = normHour

        val newPhase = when (externalTrainingActiveOverride) {
            true -> DailyRoutinePhase.MIDDAY_TRAINING
            false -> if (suppressAutonomousPrimaryActivities) DailyRoutinePhase.AFTERNOON_MEALS_AND_REST else phaseForHour(normHour)
            null -> phaseForHour(normHour)
        }
        currentPhase = newPhase
        val trainingActiveNow = newPhase == DailyRoutinePhase.MIDDAY_TRAINING && trainingStartAuthorized
        for (s in soldiers) {
            s.isDrivenByDailyLife = false
            // Strict firearm discipline: clear visible firearm whenever NOT actively training at shooting range
            if (!trainingActiveNow || s.unitId != BaseUnitId.MARKSMANSHIP || s.isUnitLeader) {
                s.hasActiveWeapon = false
            }
        }

        if (groupAssignments.isEmpty() && soldiers.isNotEmpty()) {
            assignTrainingGroups(soldiers)
        }
        if (prayerWaveAssignments.isEmpty() && soldiers.isNotEmpty()) {
            assignPrayerAndRestSlots(soldiers)
        }

        val counts = HashMap<TrainingGroupType, Int>()
        for (g in TrainingGroupType.entries) counts[g] = 0

        if (!trainingActiveNow) {
            for (s in soldiers) {
                if (s.y < 0f) s.y = BaseNavigationGraph.sampleWorldGroundY(s.x, s.z)
            }
            activeTrainingGroupCounts = counts
            totalSoldiersInTraining = 0
        }

        // Parts 6 & 7: Kitchen (11) & Hospital (11) staff work actively inside the Restaurant Kitchen
        // and Military Hospital throughout ALL daytime working hours (including morning parade & dining!),
        // automatically stopping and returning to barracks_8 & barracks_7 when evening return begins.
        if (newPhase != DailyRoutinePhase.NIGHT_BARRACKS) {
            updateKitchenAndHospitalStaff(stepDt, soldiers, staticColliders, doors, vehicles)
        }

        if (suppressAutonomousPrimaryActivities) {
            activePrayerParticipantsCount = 0
            activeRestingSoldiersCount = 0
            // While coordinated dining or evening return is active, keep remaining support workplaces updated when idle
            updateSupportWorkplaces(stepDt, soldiers, staticColliders, doors, vehicles, allowNightSecurityRest = true, includeKitchenAndMedical = false)
            return
        }

        // Capacity-aware multi-group interior prayer at Base Mosque (16:00..18:00)
        if (newPhase == DailyRoutinePhase.EVENING_PRAYER) {
            activeRestingSoldiersCount = 0
            updateEveningPrayerRoutine(stepDt, normHour, soldiers, staticColliders, doors, vehicles)
            updateDaytimeNightSecurityRest(stepDt, soldiers, staticColliders, doors, vehicles)
            return
        } else {
            activePrayerParticipantsCount = 0
            for (s in soldiers) {
                if (prayerWaveAssignments.containsKey(s.id) && BaseExpansionAndMosqueBuilder.isInsideMosqueHall(s.x, s.z)) {
                    val targetX = BaseExpansionAndMosqueBuilder.MOSQUE_APPROACH_X
                    val targetZ = BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_Z
                    doors.firstOrNull { it.id == "door_base_mosque" }?.isOpen = true
                    walkWithPedestrianRouteAndCollision(
                        s = s, targetX = targetX, targetZ = targetZ, moveSpeed = 2.35f, dt = stepDt,
                        soldiers = soldiers, staticColliders = staticColliders, doors = doors, vehicles = vehicles,
                        allowMosqueDoor = true
                    )
                }
            }
        }

        // Lunch Waves (11:45..13:45) + Seamless Afternoon Rest (13:30..16:00) — zero dead gap!
        if (newPhase == DailyRoutinePhase.AFTERNOON_MEALS_AND_REST) {
            if (normHour >= 13.5f) {
                updateAfternoonRestRoutine(stepDt, soldiers, staticColliders, doors, vehicles)
                updateDaytimeNightSecurityRest(stepDt, soldiers, staticColliders, doors, vehicles)
            } else {
                // While lunch waves rotate (11:45..13:30), keep support units not currently dining active at posts
                activeRestingSoldiersCount = 0
                updateSupportWorkplaces(stepDt, soldiers, staticColliders, doors, vehicles, allowNightSecurityRest = true, includeKitchenAndMedical = false)
            }
            return
        } else {
            activeRestingSoldiersCount = 0
        }

        if (newPhase != DailyRoutinePhase.MIDDAY_TRAINING) {
            // During evening duties (18:00..21:00) keep support staff smoothly at their workplaces
            if (newPhase == DailyRoutinePhase.EVENING_DUTIES) {
                updateSupportWorkplaces(stepDt, soldiers, staticColliders, doors, vehicles, allowNightSecurityRest = false, includeKitchenAndMedical = false)
            }
            return
        }

        // MIDDAY_TRAINING:
        // 1. Primary Squads 1..5 train exclusively in their dedicated facilities.
        //    STRICT PART 4 GATE: If `trainingStartAuthorized == false`, arrived squads stay completely stationary
        //    in attention stance at their facility entrance until ALL FIVE squads (105/105) have arrived!
        // 2. Support Units 6..10 operate their assigned existing workplaces (and Unit 9 rests at Barracks 9!).
        var inTraining = 0
        for (s in soldiers) {
            if (s.formationState != NpcFormationState.NORMAL_DUTY) continue
            if (s.lunchState != NpcLunchState.NORMAL_DUTY) continue
            if (s.nightState != NpcNightState.DAYTIME_NORMAL) continue
            if (s.transportState != PassengerTransportState.NONE) continue

            val group = groupAssignments[s.id] ?: continue
            // Safety ownership guard: never let a soldier enter another unit's training facility
            if (group.ownerUnit != s.unitId) continue
            s.isDrivenByDailyLife = true

            if (!trainingStartAuthorized) {
                // Part 4: Hold completely stationary until all 5 squads have arrived at their facilities!
                s.hasActiveWeapon = false
                s.speedMps = 0f
                s.isCurrentlyMoving = false
                s.state = NpcState.IDLE
                s.y = BaseNavigationGraph.sampleWorldGroundY(s.x, s.z)
                HumanoidPose.setAttention(s.pose, elapsedSec, s.phaseOffset, holdingWeapon = false)
                continue
            }

            s.scheduleState = SequentialFormationState.TRAINING_ACTIVE

            val slotIdx = groupSlotIndices[s.id] ?: 0
            val isLeader = s.isUnitLeader
            counts[group] = (counts[group] ?: 0) + 1
            inTraining++

            val (targetX, targetZ, targetYaw) = computeTrainingTarget(group, slotIdx, isLeader, elapsedSec + s.phaseOffset)
            val p = WorldExpansionTownsBuilder.SWIMMING_POOL

            if (group == TrainingGroupType.SWIMMING_POOL && !isLeader) {
                // Controlled aquatic entry: route collision-safely via East approach (-152.0, laneZ) -> East stairs -> deck -> water
                val inWater = p.isInsideWater(s.x, s.z)
                val onDeck = p.isInsideDeck(s.x, s.z)
                val stairZ = (p.centerZ + ((slotIdx % 5) - 2) * 0.85f).coerceIn(p.waterMinZ + 0.8f, p.waterMaxZ - 0.8f)
                if (!inWater && !onDeck) {
                    val gateX = -151.8f
                    val dGate = hypot(gateX - s.x, stairZ - s.z)
                    if (s.x > gateX + 0.6f && dGate > 1.4f) {
                        walkWithPedestrianRouteAndCollision(
                            s = s, targetX = gateX, targetZ = stairZ, moveSpeed = 2.65f, dt = stepDt,
                            soldiers = soldiers, staticColliders = staticColliders, doors = doors, vehicles = vehicles,
                            allowSwimmingPool = false, doorwayFunnelMode = dGate < 5.5f
                        )
                        continue
                    }
                    val deckEntryX = p.deckMaxX - 1.35f
                    BaseNavigationGraph.moveNpcWithFullCollision(
                        npc = s, tx = deckEntryX, tz = stairZ, dt = stepDt, speed = 2.35f,
                        soldiers = soldiers, colliders = staticColliders, doors = doors, vehicles = vehicles,
                        arrivalRadius = 0.55f, doorwayFunnelMode = true, allowPoolWater = false
                    )
                    continue
                }
                if (!inWater) {
                    val entryX = p.waterMaxX - 1.35f
                    val entryZ = targetZ
                    val dEntry = hypot(entryX - s.x, entryZ - s.z)
                    if (dEntry > 0.65f) {
                        BaseNavigationGraph.moveNpcWithFullCollision(
                            npc = s, tx = entryX, tz = entryZ, dt = stepDt, speed = 2.25f,
                            soldiers = soldiers, colliders = staticColliders, doors = doors, vehicles = vehicles,
                            arrivalRadius = 0.45f, doorwayFunnelMode = true, allowPoolWater = true
                        )
                        s.y = p.deckY
                        s.state = NpcState.WALKING
                        continue
                    }
                }
                val dx = targetX - s.x
                val dz = targetZ - s.z
                val dist = hypot(dx, dz)
                if (dist > 0.12f) {
                    val step = (1.22f * stepDt).coerceAtMost(dist)
                    s.x = (s.x + (dx / dist) * step).coerceIn(p.waterMinX + 0.5f, p.waterMaxX - 0.5f)
                    s.z = (s.z + (dz / dist) * step).coerceIn(p.waterMinZ + 0.5f, p.waterMaxZ - 0.5f)
                    s.yawDeg = lerpAngleDeg(s.yawDeg, targetYaw, 1f - exp(-7f * stepDt))
                }
                // Part 5 Combat Divers: Alternate surface swimming and underwater diving cycles!
                val diveCycle = (elapsedSec + s.phaseOffset * 3.1f + (slotIdx % 4) * 3.5f) % 16.0f
                val isUnderwaterDive = diveCycle >= 9.5f
                s.y = if (isUnderwaterDive) p.waterY - 0.92f else p.waterY - 0.55f
                s.isCurrentlyMoving = true
                s.speedMps = 1.22f
                s.state = NpcState.TRAINING_PT
                if (isUnderwaterDive) {
                    HumanoidPose.setUnderwaterSwim(s.pose, elapsedSec * 2.4f + s.phaseOffset * 1.37f)
                } else {
                    applySwimmingPose(s.pose, elapsedSec * 2.4f + s.phaseOffset * 1.37f)
                }
                continue
            }

            val dx = targetX - s.x
            val dz = targetZ - s.z
            val dist = hypot(dx, dz)

            if (group == TrainingGroupType.RUNNING) {
                // Part 5 Infantry Squad: Group running & marching around Running Track led by squad commander!
                val distToTrackCenter = hypot(s.x - (-84.0f), s.z - 90.0f)
                if (distToTrackCenter > 24.5f) {
                    walkWithPedestrianRouteAndCollision(
                        s = s, targetX = -86.0f, targetZ = 80.5f, moveSpeed = 2.65f, dt = stepDt,
                        soldiers = soldiers, staticColliders = staticColliders, doors = doors, vehicles = vehicles,
                        allowSwimmingPool = false
                    )
                } else {
                    val runSpeed = if (isLeader) 3.45f else 3.45f
                    BaseNavigationGraph.moveNpcWithFullCollision(
                        npc = s, tx = targetX, tz = targetZ, dt = stepDt, speed = runSpeed,
                        soldiers = soldiers, colliders = staticColliders, doors = doors, vehicles = vehicles,
                        arrivalRadius = 0.15f, allowPoolWater = false
                    )
                    s.state = if (isLeader) NpcState.SUPERVISING else NpcState.TRAINING_PT
                    applyRunningPose(s.pose, s.walkPhase)
                }
            } else if (dist > 0.48f) {
                s.hasActiveWeapon = false
                // Weightlifting Gymnasium: North barbell racks sit along Z = 61.04..61.56 at X = -100..-72 (5.6m pitch).
                // When entering from the north gym approach (Z < 61.2) toward a central aisle lifting spot (Z > 61.6),
                // step cleanly through the nearest open 3.9m gap between racks instead of colliding head-on with a rack!
                val needsGymRackGap = group == TrainingGroupType.WEIGHTLIFTING &&
                    s.z < 61.2f && targetZ > 61.6f &&
                    s.x in -106.0f..-66.0f &&
                    BaseNavigationGraph.isSegmentBlockedBySolidObstacle(s.x, s.z, targetX, targetZ, staticColliders)
                if (needsGymRackGap) {
                    val rackGaps = floatArrayOf(-103.0f, -97.2f, -91.6f, -86.0f, -80.4f, -74.8f, -69.0f)
                    val bestGapX = rackGaps.minByOrNull { kotlin.math.abs(it - targetX) + kotlin.math.abs(it - s.x) * 0.35f } ?: -86.0f
                    val stepX = bestGapX
                    val stepZ = if (kotlin.math.abs(s.x - bestGapX) > 0.75f) 59.6f else 62.95f
                    s.routeQueue.clear()
                    BaseNavigationGraph.moveNpcWithFullCollision(
                        npc = s, tx = stepX, tz = stepZ, dt = stepDt, speed = 2.65f,
                        soldiers = soldiers, colliders = staticColliders, doors = doors, vehicles = vehicles,
                        arrivalRadius = 0.45f, doorwayFunnelMode = true, allowPoolWater = false
                    )
                    s.state = NpcState.WALKING
                } else {
                    val clearLocalWalk = dist <= 22.0f &&
                        group != TrainingGroupType.SWIMMING_POOL &&
                        !BaseNavigationGraph.isSegmentBlockedBySolidObstacle(s.x, s.z, targetX, targetZ, staticColliders)
                    if (clearLocalWalk) {
                        s.routeQueue.clear()
                        BaseNavigationGraph.moveNpcWithFullCollision(
                            npc = s, tx = targetX, tz = targetZ, dt = stepDt, speed = 2.60f,
                            soldiers = soldiers, colliders = staticColliders, doors = doors, vehicles = vehicles,
                            arrivalRadius = 0.42f, doorwayFunnelMode = true, allowPoolWater = false
                        )
                        s.state = NpcState.WALKING
                    } else {
                        walkWithPedestrianRouteAndCollision(
                            s = s, targetX = targetX, targetZ = targetZ, moveSpeed = 2.45f, dt = stepDt,
                            soldiers = soldiers, staticColliders = staticColliders, doors = doors, vehicles = vehicles,
                            allowSwimmingPool = (group == TrainingGroupType.SWIMMING_POOL),
                            doorwayFunnelMode = dist < 12.0f
                        )
                    }
                }
            } else {
                s.x = targetX
                s.z = targetZ
                s.routeQueue.clear()
                s.yawDeg = lerpAngleDeg(s.yawDeg, targetYaw, 1f - exp(-7f * stepDt))
                s.isCurrentlyMoving = false
                s.speedMps = 0f
                val t = elapsedSec * 2.4f + s.phaseOffset * 1.37f
                s.y = if (group == TrainingGroupType.SWIMMING_POOL && isLeader) p.deckY else BaseNavigationGraph.sampleWorldGroundY(s.x, s.z)
                if (isLeader) {
                    s.hasActiveWeapon = false
                    s.state = NpcState.SUPERVISING
                    applySupervisorPose(s.pose, t)
                } else {
                    when (group) {
                        TrainingGroupType.PUSHUPS -> {
                            // Part 5 Special Forces: Push-ups, sit-ups, and group fitness exercises!
                            s.hasActiveWeapon = false
                            s.state = NpcState.TRAINING_PT
                            val ptCycle = (elapsedSec + s.phaseOffset * 2.0f) % 24.0f
                            when {
                                ptCycle < 10.0f -> applyPushupPose(s.pose, t)
                                ptCycle < 18.0f -> HumanoidPose.setSitup(s.pose, t)
                                else -> HumanoidPose.setStretch(s.pose, t)
                            }
                        }
                        TrainingGroupType.WEIGHTLIFTING -> {
                            // Part 5 Endurance Squad: Weightlifting & strength training inside Gymnasium!
                            s.hasActiveWeapon = false
                            s.state = NpcState.TRAINING_PT
                            applyWeightliftingPose(s.pose, t)
                        }
                        TrainingGroupType.FICTIONAL_TARGET_RANGE -> {
                            // Part 5 Shooting Squad: Organized 10-lane range with standing & kneeling target-practice stances!
                            s.hasActiveWeapon = (s.unitId == BaseUnitId.MARKSMANSHIP)
                            s.state = NpcState.TRAINING_RANGE
                            val frontLine = (slotIdx / 10) == 0
                            val kneelWindow = ((elapsedSec + s.phaseOffset * 2.5f) % 18.0f) < 9.0f
                            if (frontLine && kneelWindow) {
                                HumanoidPose.setKneelingAim(s.pose, t * 0.45f)
                            } else {
                                applyTargetRangePose(s.pose, t)
                            }
                        }
                        TrainingGroupType.RUNNING, TrainingGroupType.SWIMMING_POOL -> {
                            s.hasActiveWeapon = false
                            s.state = NpcState.TRAINING_PT
                        }
                    }
                }
            }
        }

        // Drive the remaining Support Units at their assigned workplaces (and Unit 9 daytime rest at Barracks 9)
        updateSupportWorkplaces(stepDt, soldiers, staticColliders, doors, vehicles, allowNightSecurityRest = true, includeKitchenAndMedical = false)

        activeTrainingGroupCounts = counts
        totalSoldiersInTraining = inTraining
    }

    /**
     * Parts 6 & 7: Dedicated active daytime routine for Kitchen (11) & Hospital (11) staff.
     * Leaves barracks_8 & barracks_7 in the morning, walks via pedestrian routes through auto-opening
     * restaurant & hospital doors to their assigned interior workstations, and performs active cooking,
     * food prep, serving, cleaning, and medical examination/supervision animations throughout working hours.
     */
    private fun updateKitchenAndHospitalStaff(
        stepDt: Float,
        soldiers: List<NpcSoldier>,
        staticColliders: List<AABB>,
        doors: List<InteractiveDoor>,
        vehicles: List<DrivableVehicle>
    ) {
        for (s in soldiers) {
            if (s.unitId != BaseUnitId.KITCHEN && s.unitId != BaseUnitId.MEDICAL) continue
            if (s.formationState != NpcFormationState.NORMAL_DUTY) continue
            if (s.lunchState != NpcLunchState.NORMAL_DUTY) continue
            if (s.nightState != NpcNightState.DAYTIME_NORMAL) continue
            if (s.transportState != PassengerTransportState.NONE) continue

            s.isDrivenByDailyLife = true
            s.hasActiveWeapon = false
            s.scheduleState = SequentialFormationState.TRAINING_ACTIVE

            // Automatically open the facility entrance door as staff approach or enter!
            if (s.unitId == BaseUnitId.KITCHEN) {
                BaseNavigationGraph.ensureDoorOpenForPassage(s, "base_canteen", doors, triggerRadius = 8.5f)
            } else {
                BaseNavigationGraph.ensureDoorOpenForPassage(s, "medical_clinic", doors, triggerRadius = 8.5f)
            }

            val dist = hypot(s.homeX - s.x, s.homeZ - s.z)
            if (dist > 0.62f) {
                walkWithPedestrianRouteAndCollision(
                    s = s, targetX = s.homeX, targetZ = s.homeZ, moveSpeed = 2.38f, dt = stepDt,
                    soldiers = soldiers, staticColliders = staticColliders, doors = doors, vehicles = vehicles,
                    allowSwimmingPool = false,
                    doorwayFunnelMode = dist < 3.5f
                )
            } else {
                s.x = s.homeX
                s.z = s.homeZ
                s.routeQueue.clear()
                s.y = BaseNavigationGraph.sampleWorldGroundY(s.x, s.z)
                s.yawDeg = lerpAngleDeg(s.yawDeg, s.homeYawDeg, 1f - exp(-7f * stepDt))
                s.isCurrentlyMoving = false
                s.speedMps = 0f
                val t = elapsedSec + s.phaseOffset
                if (s.unitId == BaseUnitId.MEDICAL) {
                    s.state = if (s.isUnitLeader) NpcState.SUPERVISING else NpcState.MEDICAL_EXAMINING
                    if (s.isUnitLeader) applySupervisorPose(s.pose, t * 2f)
                    else HumanoidPose.setMedicalExamine(s.pose, elapsedSec, s.phaseOffset)
                } else {
                    s.state = when (s.role) {
                        NpcRole.KITCHEN_SERVING_STAFF -> NpcState.SERVING_COUNTER
                        NpcRole.KITCHEN_CLEANING_STAFF -> NpcState.CLEANING_KITCHEN
                        NpcRole.KITCHEN_PREP_STAFF -> NpcState.FOOD_PREP
                        else -> NpcState.COOKING_STOVE
                    }
                    when (s.role) {
                        NpcRole.KITCHEN_SERVING_STAFF -> HumanoidPose.setServingMeal(s.pose, elapsedSec, s.phaseOffset)
                        NpcRole.KITCHEN_CLEANING_STAFF -> HumanoidPose.setCleaningCounter(s.pose, elapsedSec, s.phaseOffset)
                        NpcRole.KITCHEN_PREP_STAFF -> HumanoidPose.setCookingPrep(s.pose, elapsedSec, s.phaseOffset)
                        else -> HumanoidPose.setCookingStir(s.pose, elapsedSec, s.phaseOffset)
                    }
                }
            }
        }
    }

    private fun updateSupportWorkplaces(
        stepDt: Float,
        soldiers: List<NpcSoldier>,
        staticColliders: List<AABB>,
        doors: List<InteractiveDoor>,
        vehicles: List<DrivableVehicle>,
        allowNightSecurityRest: Boolean,
        includeKitchenAndMedical: Boolean = true
    ) {
        for (s in soldiers) {
            if (s.unitId.isPrimaryTeam) continue
            if (!includeKitchenAndMedical && (s.unitId == BaseUnitId.KITCHEN || s.unitId == BaseUnitId.MEDICAL)) continue
            if (s.formationState != NpcFormationState.NORMAL_DUTY) continue
            if (s.lunchState != NpcLunchState.NORMAL_DUTY) continue
            if (s.nightState != NpcNightState.DAYTIME_NORMAL) continue
            if (s.transportState != PassengerTransportState.NONE) continue
            if (s.unitId == BaseUnitId.NIGHT_SECURITY && !allowNightSecurityRest) continue

            s.isDrivenByDailyLife = true
            s.hasActiveWeapon = false
            s.scheduleState = SequentialFormationState.TRAINING_ACTIVE

            val dist = hypot(s.homeX - s.x, s.homeZ - s.z)
            if (dist > 0.58f) {
                walkWithPedestrianRouteAndCollision(
                    s = s, targetX = s.homeX, targetZ = s.homeZ, moveSpeed = 2.30f, dt = stepDt,
                    soldiers = soldiers, staticColliders = staticColliders, doors = doors, vehicles = vehicles,
                    allowSwimmingPool = false
                )
            } else {
                s.x = s.homeX
                s.z = s.homeZ
                s.routeQueue.clear()
                s.y = BaseNavigationGraph.sampleWorldGroundY(s.x, s.z)
                s.yawDeg = lerpAngleDeg(s.yawDeg, s.homeYawDeg, 1f - exp(-7f * stepDt))
                s.isCurrentlyMoving = false
                s.speedMps = 0f
                val t = elapsedSec + s.phaseOffset
                when (s.unitId) {
                    BaseUnitId.MAINTENANCE -> {
                        s.state = if (s.isUnitLeader) NpcState.SUPERVISING else NpcState.MAINTENANCE_WORK
                        if (s.isUnitLeader) applySupervisorPose(s.pose, t * 2f)
                        else HumanoidPose.setMaintenanceWork(s.pose, elapsedSec, s.phaseOffset)
                    }
                    BaseUnitId.MEDICAL -> {
                        s.state = if (s.isUnitLeader) NpcState.SUPERVISING else NpcState.MEDICAL_EXAMINING
                        if (s.isUnitLeader) applySupervisorPose(s.pose, t * 2f)
                        else HumanoidPose.setMedicalExamine(s.pose, elapsedSec, s.phaseOffset)
                    }
                    BaseUnitId.KITCHEN -> {
                        s.state = when (s.role) {
                            NpcRole.KITCHEN_SERVING_STAFF -> NpcState.SERVING_COUNTER
                            NpcRole.KITCHEN_CLEANING_STAFF -> NpcState.CLEANING_KITCHEN
                            NpcRole.KITCHEN_PREP_STAFF -> NpcState.FOOD_PREP
                            else -> NpcState.COOKING_STOVE
                        }
                        when (s.role) {
                            NpcRole.KITCHEN_SERVING_STAFF -> HumanoidPose.setServingMeal(s.pose, elapsedSec, s.phaseOffset)
                            NpcRole.KITCHEN_CLEANING_STAFF -> HumanoidPose.setCleaningCounter(s.pose, elapsedSec, s.phaseOffset)
                            NpcRole.KITCHEN_PREP_STAFF -> HumanoidPose.setCookingPrep(s.pose, elapsedSec, s.phaseOffset)
                            else -> HumanoidPose.setCookingStir(s.pose, elapsedSec, s.phaseOffset)
                        }
                    }
                    BaseUnitId.NIGHT_SECURITY -> {
                        // Daytime rest inside/at Security Barracks 9 so they are fresh for night duty!
                        s.state = NpcState.SITTING
                        HumanoidPose.setRestBench(s.pose, elapsedSec, s.phaseOffset)
                    }
                    BaseUnitId.BALLISTIC -> {
                        // Strictly fictional administrative, monitoring, and facility inspection work
                        s.state = if (s.isUnitLeader) NpcState.SUPERVISING else NpcState.OPERATING_CONSOLE
                        if (s.isUnitLeader) applySupervisorPose(s.pose, t * 2f)
                        else HumanoidPose.setConsoleTyping(s.pose, elapsedSec, s.phaseOffset)
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun updateDaytimeNightSecurityRest(
        stepDt: Float,
        soldiers: List<NpcSoldier>,
        staticColliders: List<AABB>,
        doors: List<InteractiveDoor>,
        vehicles: List<DrivableVehicle>
    ) {
        for (s in soldiers) {
            if (s.unitId != BaseUnitId.NIGHT_SECURITY) continue
            if (s.formationState != NpcFormationState.NORMAL_DUTY) continue
            if (s.lunchState != NpcLunchState.NORMAL_DUTY) continue
            if (s.nightState != NpcNightState.DAYTIME_NORMAL) continue
            s.isDrivenByDailyLife = true
            s.hasActiveWeapon = false
            val dist = hypot(s.homeX - s.x, s.homeZ - s.z)
            if (dist > 0.58f) {
                walkWithPedestrianRouteAndCollision(
                    s = s, targetX = s.homeX, targetZ = s.homeZ, moveSpeed = 2.25f, dt = stepDt,
                    soldiers = soldiers, staticColliders = staticColliders, doors = doors, vehicles = vehicles
                )
            } else {
                s.x = s.homeX
                s.z = s.homeZ
                s.routeQueue.clear()
                s.y = BaseNavigationGraph.sampleWorldGroundY(s.x, s.z)
                s.yawDeg = lerpAngleDeg(s.yawDeg, s.homeYawDeg, 1f - exp(-7f * stepDt))
                s.isCurrentlyMoving = false
                s.speedMps = 0f
                s.state = NpcState.SITTING
                HumanoidPose.setRestBench(s.pose, elapsedSec, s.phaseOffset)
            }
        }
    }

    /**
     * Collision-aware pedestrian navigation used across ALL daily life routines:
     * - Plans wall-avoiding routes via [BaseNavigationGraph.computePedestrianRoute] when distant or target changes.
     * - Enforces static building/wall/furniture colliders, closed interactive doors, vehicles, and pool basin.
     * - Automatically recovers stalled NPCs via non-teleport route recalculation.
     */
    private fun walkWithPedestrianRouteAndCollision(
        s: NpcSoldier,
        targetX: Float,
        targetZ: Float,
        moveSpeed: Float,
        dt: Float,
        soldiers: List<NpcSoldier>,
        staticColliders: List<AABB>,
        doors: List<InteractiveDoor>,
        vehicles: List<DrivableVehicle>,
        allowSwimmingPool: Boolean = false,
        allowMosqueDoor: Boolean = false,
        doorwayFunnelMode: Boolean = false
    ) {
        val prevTarget = npcNavTargets[s.id]
        val distToTarget = hypot(targetX - s.x, targetZ - s.z)
        val targetMoved = prevTarget == null || hypot(prevTarget.first - targetX, prevTarget.second - targetZ) > 1.5f
        if (targetMoved || (s.routeQueue.isEmpty() && distToTarget > 5.0f)) {
            npcNavTargets[s.id] = targetX to targetZ
            s.routeQueue.clear()
            if (distToTarget > 4.5f) {
                s.routeQueue.addAll(BaseNavigationGraph.computePedestrianRoute(s.x, s.z, targetX, targetZ, staticColliders))
            } else {
                s.routeQueue.addLast(targetX to targetZ)
            }
        }

        BaseNavigationGraph.recalculatePedestrianRouteIfStalled(s, targetX, targetZ, dt, 1.8f, staticColliders)
        val useFunnel = doorwayFunnelMode || distToTarget < 2.8f

        if (s.routeQueue.isNotEmpty()) {
            BaseNavigationGraph.followRouteWithFullCollision(
                npc = s,
                dt = dt,
                speed = moveSpeed,
                soldiers = soldiers,
                colliders = staticColliders,
                doors = doors,
                vehicles = vehicles,
                arrivalRadius = 0.42f,
                doorwayFunnelMode = useFunnel,
                isMarching = false,
                allowPoolWater = allowSwimmingPool
            )
        } else {
            BaseNavigationGraph.moveNpcWithFullCollision(
                npc = s,
                tx = targetX,
                tz = targetZ,
                dt = dt,
                speed = moveSpeed,
                soldiers = soldiers,
                colliders = staticColliders,
                doors = doors,
                vehicles = vehicles,
                arrivalRadius = 0.42f,
                doorwayFunnelMode = useFunnel,
                isMarching = false,
                allowPoolWater = allowSwimmingPool
            )
        }

        if (allowMosqueDoor && BaseExpansionAndMosqueBuilder.isInsideMosqueHall(s.x, s.z)) {
            s.y = BaseExpansionAndMosqueBuilder.MOSQUE_FLOOR_Y
        }
        s.state = NpcState.WALKING
    }

    /**
     * Strict permanent 1-to-1 unit-to-facility ownership for all 5 Primary Teams.
     * - INFANTRY (20+1) -> PUSHUPS
     * - COMMANDOS (20+1) -> WEIGHTLIFTING (Dedicated Gymnasium)
     * - FROGMEN (20+1) -> SWIMMING_POOL
     * - MARKSMANSHIP (20+1) -> FICTIONAL_TARGET_RANGE
     * - ENDURANCE (20+1) -> RUNNING
     * Zero cross-unit mixing. Support units (6..10) are NOT placed in training areas.
     */
    private fun assignTrainingGroups(soldiers: List<NpcSoldier>) {
        groupAssignments.clear()
        groupSlotIndices.clear()
        groupLeaders.clear()
        val perGroupMemberIndex = HashMap<TrainingGroupType, Int>()
        for (soldier in soldiers) {
            val group = trainingGroupForUnit(soldier.unitId) ?: continue
            groupAssignments[soldier.id] = group
            if (soldier.isUnitLeader) {
                groupLeaders[group] = soldier.displayName
                groupSlotIndices[soldier.id] = -1
            } else {
                val slot = perGroupMemberIndex[group] ?: 0
                perGroupMemberIndex[group] = slot + 1
                groupSlotIndices[soldier.id] = slot
            }
        }
    }

    private fun assignPrayerAndRestSlots(soldiers: List<NpcSoldier>) {
        prayerWaveAssignments.clear()
        restSeatAssignments.clear()
        val mosqueCapacity = BaseExpansionAndMosqueBuilder.MOSQUE_PRAYER_SLOTS.size // 24 per wave
        val restCapacity = BaseExpansionAndMosqueBuilder.REST_HALL_SEAT_SLOTS.size  // 60 unique seats
        var prayerTotal = 0
        var restIdx = 0
        for (s in soldiers) {
            val sched = UNIT_SCHEDULES[s.unitId] ?: continue
            if (s.unitId == BaseUnitId.NIGHT_SECURITY || s.unitId == BaseUnitId.KITCHEN || s.unitId == BaseUnitId.MEDICAL) {
                continue
            }
            if (sched.participatesInPrayer && prayerTotal < mosqueCapacity * 2) {
                val wave = prayerTotal / mosqueCapacity
                val slotInWave = prayerTotal % mosqueCapacity
                prayerWaveAssignments[s.id] = wave to slotInWave
                prayerTotal++
            }
            if (restIdx < restCapacity) {
                restSeatAssignments[s.id] = restIdx++
            }
        }
    }

    private fun updateEveningPrayerRoutine(
        dt: Float,
        normHour: Float,
        soldiers: List<NpcSoldier>,
        staticColliders: List<AABB>,
        doors: List<InteractiveDoor>,
        vehicles: List<DrivableVehicle>
    ) {
        val slots = BaseExpansionAndMosqueBuilder.MOSQUE_PRAYER_SLOTS
        val mosqueDoor = doors.firstOrNull { it.id == "door_base_mosque" }
        val activeWave = if (normHour < 16.95f) 0 else 1
        val wave0Exiting = normHour in 16.86f..17.02f
        val wave1AllowedToEnter = normHour >= 17.02f
        activePrayerWaveIndex = activeWave

        var prayingNow = 0
        for (s in soldiers) {
            val (wave, slotIdx) = prayerWaveAssignments[s.id] ?: continue
            if (s.formationState != NpcFormationState.NORMAL_DUTY) continue
            if (s.lunchState != NpcLunchState.NORMAL_DUTY) continue
            if (s.nightState != NpcNightState.DAYTIME_NORMAL) continue
            if (s.transportState != PassengerTransportState.NONE) continue

            val shouldBeInMosque = when (wave) {
                0 -> !wave0Exiting && normHour < 16.86f
                else -> wave1AllowedToEnter && normHour < 17.92f
            }

            if (!shouldBeInMosque) {
                if (BaseExpansionAndMosqueBuilder.isInsideMosqueHall(s.x, s.z) ||
                    hypot(s.x - BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_X, s.z - BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_Z) < 6.0f
                ) {
                    s.isDrivenByDailyLife = true
                    mosqueDoor?.isOpen = true
                    walkWithPedestrianRouteAndCollision(
                        s = s,
                        targetX = BaseExpansionAndMosqueBuilder.MOSQUE_APPROACH_X + 4.5f,
                        targetZ = BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_Z,
                        moveSpeed = 2.4f, dt = dt,
                        soldiers = soldiers, staticColliders = staticColliders, doors = doors, vehicles = vehicles,
                        allowMosqueDoor = true
                    )
                }
                continue
            }
            s.isDrivenByDailyLife = true

            val (slotX, slotZ, slotYaw) = slots[slotIdx % slots.size]
            val distToSlot = hypot(slotX - s.x, slotZ - s.z)
            if (distToSlot < 0.45f) {
                s.x = slotX
                s.z = slotZ
                s.routeQueue.clear()
                s.y = BaseExpansionAndMosqueBuilder.MOSQUE_FLOOR_Y
                s.yawDeg = lerpAngleDeg(s.yawDeg, slotYaw, 1f - exp(-8f * dt))
                s.isCurrentlyMoving = false
                s.speedMps = 0f
                s.state = NpcState.PRAYING
                HumanoidPose.setPrayer(s.pose, elapsedSec)
                prayingNow++
            } else {
                val insideHall = BaseExpansionAndMosqueBuilder.isInsideMosqueHall(s.x, s.z)
                val distDoor = hypot(s.x - BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_X, s.z - BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_Z)
                val nearDoor = distDoor < 6.0f
                if (!insideHall && nearDoor) {
                    mosqueDoor?.isOpen = true
                    if (mosqueDoor != null && mosqueDoor.openFraction < 0.40f && distDoor < 1.8f) {
                        s.isCurrentlyMoving = false
                        s.speedMps = 0f
                        s.state = NpcState.IDLE
                        HumanoidPose.setIdle(s.pose, elapsedSec, s.phaseOffset, holdingWeapon = false)
                        continue
                    }
                }
                val doorCleared = mosqueDoor == null || !mosqueDoor.blocksMovement()
                if (insideHall || (distDoor < 2.6f && doorCleared)) {
                    s.routeQueue.clear()
                    BaseNavigationGraph.moveNpcWithFullCollision(
                        npc = s, tx = slotX, tz = slotZ, dt = dt, speed = 2.85f,
                        soldiers = soldiers, colliders = staticColliders, doors = doors, vehicles = vehicles,
                        arrivalRadius = 0.40f, doorwayFunnelMode = true, allowPoolWater = false
                    )
                    if (BaseExpansionAndMosqueBuilder.isInsideMosqueHall(s.x, s.z)) {
                        s.y = BaseExpansionAndMosqueBuilder.MOSQUE_FLOOR_Y
                    }
                    s.state = NpcState.WALKING
                } else {
                    val targetX = BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_X - 1.35f
                    val targetZ = BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_Z
                    walkWithPedestrianRouteAndCollision(
                        s = s, targetX = targetX, targetZ = targetZ, moveSpeed = 3.05f, dt = dt,
                        soldiers = soldiers, staticColliders = staticColliders, doors = doors, vehicles = vehicles,
                        allowMosqueDoor = true, doorwayFunnelMode = nearDoor
                    )
                }
            }
        }
        activePrayerParticipantsCount = prayingNow
    }

    private fun updateAfternoonRestRoutine(
        dt: Float,
        soldiers: List<NpcSoldier>,
        staticColliders: List<AABB>,
        doors: List<InteractiveDoor>,
        vehicles: List<DrivableVehicle>
    ) {
        val restSeats = BaseExpansionAndMosqueBuilder.REST_HALL_SEAT_SLOTS
        val restDoor = doors.firstOrNull { it.id == "door_soldier_rest_hall" }
        var resting = 0

        for (s in soldiers) {
            if (s.formationState != NpcFormationState.NORMAL_DUTY) continue
            if (s.lunchState != NpcLunchState.NORMAL_DUTY) continue
            if (s.nightState != NpcNightState.DAYTIME_NORMAL) continue
            if (s.transportState != PassengerTransportState.NONE) continue

            val seatIdx = restSeatAssignments[s.id]
            if (seatIdx == null) {
                // Overflow primary soldiers rest neatly near their own barracks courtyard without blocking doors
                if (s.unitId.isPrimaryTeam) {
                    val b = UnitBarracksRegistry.assignmentFor(s.unitId)
                    val memberOff = (s.id.hashCode() and 7) - 3.5f
                    val restX = b.assemblyOriginX + memberOff * 1.4f
                    val restZ = b.assemblyOriginZ
                    s.isDrivenByDailyLife = true
                    if (hypot(restX - s.x, restZ - s.z) > 0.65f) {
                        walkWithPedestrianRouteAndCollision(
                            s = s, targetX = restX, targetZ = restZ, moveSpeed = 2.25f, dt = dt,
                            soldiers = soldiers, staticColliders = staticColliders, doors = doors, vehicles = vehicles
                        )
                    } else {
                        s.x = restX
                        s.z = restZ
                        s.routeQueue.clear()
                        s.y = BaseNavigationGraph.sampleWorldGroundY(s.x, s.z)
                        s.isCurrentlyMoving = false
                        s.speedMps = 0f
                        s.state = NpcState.SITTING
                        HumanoidPose.setRestBench(s.pose, elapsedSec, s.phaseOffset)
                        resting++
                    }
                }
                continue
            }

            s.isDrivenByDailyLife = true
            val (seatX, seatZ, seatYaw) = restSeats[seatIdx % restSeats.size]
            val seatIsIndoor = seatZ >= BaseExpansionAndMosqueBuilder.REST_HALL_DOOR_Z + 0.5f
            val soldierIsIndoor = BaseExpansionAndMosqueBuilder.isInsideRestHall(s.x, s.z)

            val distToSeat = hypot(seatX - s.x, seatZ - s.z)
            if (distToSeat < 0.52f) {
                s.x = seatX
                s.z = seatZ
                s.routeQueue.clear()
                s.y = if (seatIsIndoor) BaseExpansionAndMosqueBuilder.REST_HALL_FLOOR_Y else BaseNavigationGraph.sampleWorldGroundY(s.x, s.z)
                s.yawDeg = lerpAngleDeg(s.yawDeg, seatYaw, 1f - exp(-8f * dt))
                s.isCurrentlyMoving = false
                s.speedMps = 0f
                s.state = NpcState.SITTING
                HumanoidPose.setRestBench(s.pose, elapsedSec, s.phaseOffset)
                resting++
            } else {
                val targetX: Float
                val targetZ: Float
                if (seatIsIndoor && !soldierIsIndoor) {
                    val distDoor = hypot(s.x - BaseExpansionAndMosqueBuilder.REST_HALL_DOOR_X, s.z - BaseExpansionAndMosqueBuilder.REST_HALL_DOOR_Z)
                    if (distDoor < 4.2f) restDoor?.isOpen = true
                    targetX = BaseExpansionAndMosqueBuilder.REST_HALL_DOOR_X
                    targetZ = BaseExpansionAndMosqueBuilder.REST_HALL_DOOR_Z + 0.85f
                } else {
                    targetX = seatX
                    targetZ = seatZ
                }
                walkWithPedestrianRouteAndCollision(
                    s = s, targetX = targetX, targetZ = targetZ, moveSpeed = 2.35f, dt = dt,
                    soldiers = soldiers, staticColliders = staticColliders, doors = doors, vehicles = vehicles
                )
                if (BaseExpansionAndMosqueBuilder.isInsideRestHall(s.x, s.z)) {
                    s.y = BaseExpansionAndMosqueBuilder.REST_HALL_FLOOR_Y
                }
            }
        }
        activeRestingSoldiersCount = resting
    }

    /**
     * Computes exact non-overlapping facility training coordinates for all 20 soldiers + 1 commander
     * inside each of the 5 physically separated exclusive team training facilities, 100% aligned
     * with scene geometry and clear of every equipment collider.
     */
    fun computeTrainingTarget(
        group: TrainingGroupType,
        slotIdx: Int,
        isLeader: Boolean,
        phaseT: Float
    ): Triple<Float, Float, Float> {
        val safeSlot = slotIdx.coerceIn(0, 19)
        return when (group) {
            TrainingGroupType.PUSHUPS -> {
                // Exclusive Infantry Push-Up Area (X: -57.5..-45.5, Z: 80.5..100.5)
                // 4 columns x 5 rows = 20 individual exercise mats + commander at north edge
                if (isLeader) Triple(-51.5f, 81.4f, 0f)
                else {
                    val col = safeSlot % 4
                    val row = safeSlot / 4
                    Triple(-55.4f + col * 2.55f, 84.2f + row * 3.1f, 180f)
                }
            }
            TrainingGroupType.WEIGHTLIFTING -> {
                // Exclusive Commandos Dedicated Gymnasium (X: -108..-64, Z: 56..72.5)
                // 2 rows x 10 stations strictly in the clear central aisle between north racks (Z=61.7) & south racks (Z=67.9)!
                val gx = WorldExpansionTownsBuilder.WEIGHTLIFTING_PAD_X // -86.0f
                val gz = WorldExpansionTownsBuilder.WEIGHTLIFTING_PAD_Z // 64.5f
                if (isLeader) Triple(gx, gz - 5.2f, 0f)
                else {
                    val row = safeSlot / 10
                    val col = safeSlot % 10
                    val sx = gx - 16.2f + col * 3.6f
                    val sz = if (row == 0) gz - 1.55f else gz + 1.95f
                    Triple(sx, sz, if (row == 0) 180f else 0f)
                }
            }
            TrainingGroupType.SWIMMING_POOL -> {
                // Exclusive Frogmen Dedicated Swimming Pool at (-168, 84)
                // 5 East-West lanes x 4 spaced swimmers = 20 swimmers + commander supervising on East deck
                val p = WorldExpansionTownsBuilder.SWIMMING_POOL
                if (isLeader) Triple(p.deckMaxX - 1.2f, p.centerZ, -90f)
                else {
                    val lane = safeSlot % 5
                    val offsetInLane = safeSlot / 5 // 0..3
                    val laneZ = p.waterMinZ + 1.15f + lane * 1.92f
                    val lanePhase = phaseT * 0.34f + offsetInLane * (PI.toFloat() * 0.5f) + lane * 0.45f
                    val swimX = p.centerX + sin(lanePhase) * 6.6f
                    val swimDir = if (cos(lanePhase) >= 0f) 90f else -90f
                    Triple(swimX, laneZ, swimDir)
                }
            }
            TrainingGroupType.FICTIONAL_TARGET_RANGE -> {
                // Exclusive Marksmanship Shooting-Training Facility (X: -129..-112, Z: 75.5..104.5)
                // 10 aligned target lanes (Z = 79.4 + lane*2.35) with 2 firing rows strictly BEHIND the yellow firing line (X = -116.2)!
                if (isLeader) Triple(-112.5f, 89.5f, -90f)
                else {
                    val line = safeSlot / 10 // 0 = front firing line (-115.0), 1 = rear firing line (-113.4)
                    val lane = safeSlot % 10
                    val fx = if (line == 0) -115.0f else -113.4f
                    val fz = 79.4f + lane * 2.35f
                    Triple(fx, fz, -90f)
                }
            }
            TrainingGroupType.RUNNING -> {
                // Exclusive Infantry Oval Running Track centered at (-84, 90)
                // Squad Commander leads from the front on the inner lane while all 20 Infantry soldiers run laps!
                if (isLeader) {
                    val theta = phaseT * 0.24f
                    val ox = -84.0f + cos(theta) * 18.2f
                    val oz = 90.0f + sin(theta) * 7.8f
                    val yaw = (atan2((-sin(theta) * 18.2f).toDouble(), (cos(theta) * 7.8f).toDouble()) * 180.0 / PI).toFloat()
                    Triple(ox, oz, yaw)
                } else {
                    val theta = phaseT * 0.24f + safeSlot * (2f * PI.toFloat() / 20f)
                    val ox = -84.0f + cos(theta) * 20.5f
                    val oz = 90.0f + sin(theta) * 9.25f
                    val yaw = (atan2((-sin(theta) * 20.5f).toDouble(), (cos(theta) * 9.25f).toDouble()) * 180.0 / PI).toFloat()
                    Triple(ox, oz, yaw)
                }
            }
        }
    }

    private fun applyPushupPose(pose: HumanoidPose, t: Float) {
        val rep = 0.5f + 0.5f * sin(t * 1.45f)
        pose.bodyLayPitchDeg = 0f
        pose.torsoPitchDeg = 68f + rep * 14f
        pose.pelvisOffsetY = -0.62f + rep * 0.16f
        pose.leftArmPitchDeg = -74f - rep * 18f
        pose.rightArmPitchDeg = -74f - rep * 18f
        pose.leftArmRollDeg = 14f + (1f - rep) * 16f
        pose.rightArmRollDeg = -14f - (1f - rep) * 16f
        pose.leftLegPitchDeg = 12f
        pose.rightLegPitchDeg = 12f
        pose.headPitchDeg = -22f
    }

    private fun applyWeightliftingPose(pose: HumanoidPose, t: Float) {
        val lift = 0.5f + 0.5f * sin(t * 1.1f)
        pose.bodyLayPitchDeg = 0f
        pose.torsoPitchDeg = 8f - lift * 6f
        pose.pelvisOffsetY = -0.10f * (1f - lift)
        pose.leftArmPitchDeg = -60f - lift * 100f
        pose.rightArmPitchDeg = -60f - lift * 100f
        pose.leftArmRollDeg = 18f
        pose.rightArmRollDeg = -18f
        pose.leftLegPitchDeg = -12f * (1f - lift)
        pose.rightLegPitchDeg = -12f * (1f - lift)
    }

    private fun applyTargetRangePose(pose: HumanoidPose, t: Float) {
        val breathe = sin(t * 0.8f) * 1.8f
        pose.bodyLayPitchDeg = 0f
        pose.torsoPitchDeg = 9f
        pose.headYawDeg = -12f
        pose.leftArmPitchDeg = -76f + breathe
        pose.rightArmPitchDeg = -74f + breathe
        pose.leftArmRollDeg = 16f
        pose.rightArmRollDeg = -12f
        pose.leftLegPitchDeg = 14f
        pose.rightLegPitchDeg = -10f
    }

    private fun applySwimmingPose(pose: HumanoidPose, t: Float) {
        val stroke = sin(t * 2.1f)
        pose.bodyLayPitchDeg = 0f
        pose.torsoPitchDeg = 62f
        pose.headYawDeg = stroke * 18f
        pose.leftArmPitchDeg = -110f + stroke * 58f
        pose.rightArmPitchDeg = -110f - stroke * 58f
        pose.leftArmRollDeg = 18f
        pose.rightArmRollDeg = -18f
        pose.leftLegPitchDeg = stroke * 22f
        pose.rightLegPitchDeg = -stroke * 22f
    }

    private fun applyRunningPose(pose: HumanoidPose, phase: Float) {
        val swing = sin(phase)
        pose.bodyLayPitchDeg = 0f
        pose.torsoPitchDeg = 11f
        pose.pelvisOffsetY = kotlin.math.abs(swing) * 0.05f
        pose.leftLegPitchDeg = swing * 38f
        pose.rightLegPitchDeg = -swing * 38f
        pose.leftArmPitchDeg = -swing * 34f
        pose.rightArmPitchDeg = swing * 34f
        pose.leftArmRollDeg = 8f
        pose.rightArmRollDeg = -8f
    }

    private fun applySupervisorPose(pose: HumanoidPose, t: Float) {
        pose.bodyLayPitchDeg = 0f
        pose.torsoPitchDeg = 2f
        pose.headYawDeg = sin(t * 0.55f) * 26f
        pose.leftArmPitchDeg = -22f
        pose.rightArmPitchDeg = -34f + sin(t * 1.1f) * 18f
        pose.leftArmRollDeg = 8f
        pose.rightArmRollDeg = -10f
    }

    private fun lerpAngleDeg(from: Float, to: Float, t: Float): Float {
        var delta = (to - from) % 360f
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        return from + delta * t.coerceIn(0f, 1f)
    }
}
