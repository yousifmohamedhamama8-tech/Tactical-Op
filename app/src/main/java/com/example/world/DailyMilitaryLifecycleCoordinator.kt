package com.example.world

import com.example.engine.AABB
import com.example.engine.WorldTimeController
import kotlin.math.hypot

/**
 * Authoritative 17-state Daily Military Life Cycle Finite State Machine (Part 12).
 * Governs the complete automated daily cycle across all 5 primary military squads (105 personnel)
 * and repeats cleanly across consecutive days with zero teleportation and zero stale state.
 */
enum class DailyMilitaryLifecycleState(val labelEn: String, val labelAr: String) {
    GatheringOutsideBarracks("Gathering Outside Barracks", "التجمع أمام الثكنات"),
    WaitingForAllSquads("Waiting For All Squads (3s)", "انتظار اكتمال الفرق الخمس"),
    MovingToParadeGround("Marching To Parade Ground", "المسير نحو ساحة العرض"),
    MorningFormation("Morning Parade Formation", "الطابور الصباحي"),
    WaitingForMidday("Standing Ready Until Midday", "الانتظار في الطابور حتى الظهر"),
    MovingToTraining("Deploying To Training Facilities", "التوجه لميادين التدريب"),
    WaitingForAllTrainingArrivals("Waiting For All Squads At Training", "انتظار وصول جميع الفرق للتدريب"),
    TrainingActive("Specialized Squad Training", "التدريب التخصصي النشط"),
    MovingToRestaurant("Moving To Military Restaurant", "التوجه إلى المطعم العسكري"),
    WaitingForAllPersonnel("Waiting For All Personnel", "انتظار وصول جميع الأفراد"),
    SeatingPersonnel("Seating Personnel (105/120)", "جلوس الأفراد في المقاعد"),
    DiningActive("Synchronized Dining (3:00)", "فترة تناول الطعام الجماعي"),
    DiningCompleted("Dining Completed", "انتهاء فترة الطعام"),
    ReturningToBarracks("Returning To Barracks", "العودة إلى الثكنات"),
    EnteringBeds("Entering Barracks Beds", "الدخول إلى الأسرّة"),
    Sleeping("Night Rest & Sleeping", "المبيت الليلي والنوم"),
    NextDay("Starting New Military Day", "بداية يوم عسكري جديد")
}

/**
 * Coordinates the complete daily military life cycle across:
 * - [MorningFormationCoordinator] (Parts 2, 3, 4: Barracks Assembly, 3s Wait, Sequential Parade & Midday Departure)
 * - [DailySoldierLifeCoordinator] (Parts 4, 5: Simultaneous Training Gate & 5 Specialized Training Facilities)
 * - [DailyLunchRoutineCoordinator] (Parts 6, 7: Expanded 120-Seat Restaurant & All-105 3-Minute Synchronized Dining)
 * - [NightlyBaseRoutineCoordinator] (Parts 8, 9, 10, 11: 10s-Before-Evening Return, 21-Bed Barracks & Supine Sleep)
 *
 * Strictly preserves manual Player Commander summon/dismiss overrides and never teleports NPCs.
 */
class DailyMilitaryLifecycleCoordinator {

    companion object {
        val PRIMARY_SQUAD_ORDER: List<BaseUnitId> = listOf(
            BaseUnitId.INFANTRY,
            BaseUnitId.FROGMEN,
            BaseUnitId.MARKSMANSHIP,
            BaseUnitId.COMMANDOS,
            BaseUnitId.ENDURANCE
        )

        val EIGHT_UNIT_PARADE_ORDER: List<BaseUnitId> = listOf(
            BaseUnitId.INFANTRY,
            BaseUnitId.FROGMEN,
            BaseUnitId.MARKSMANSHIP,
            BaseUnitId.COMMANDOS,
            BaseUnitId.ENDURANCE,
            BaseUnitId.MAINTENANCE,
            BaseUnitId.BALLISTIC,
            BaseUnitId.NIGHT_SECURITY
        )
        const val EXPECTED_PRIMARY_PERSONNEL = 105 // 5 squads x (20 soldiers + 1 commander)
        const val TRAINING_READY_SYNC_HOLD_SEC = 0.25f
    }

    @Volatile var state: DailyMilitaryLifecycleState = DailyMilitaryLifecycleState.NextDay
        private set
    @Volatile var currentDayNumber: Int = 1
        private set
    @Volatile var completedDaysCount: Int = 0
        private set
    @Volatile var stateElapsedSec: Float = 0f
        private set
    @Volatile var eveningReturnTriggeredAtSecondsRemaining: Float = -1f
        private set
    @Volatile var arrivedTrainingUnitsCount: Int = 0
        private set
    @Volatile var arrivedTrainingSoldiersCount: Int = 0
        private set
    @Volatile var totalTrainingSoldiersExpected: Int = EXPECTED_PRIMARY_PERSONNEL
        private set

    var eveningReturnLeadSeconds: Float = WorldTimeController.EVENING_RETURN_LEAD_SECONDS

    private val visitedStatesHistory = ArrayList<DailyMilitaryLifecycleState>(32)
    private var trainingSyncHoldSec: Float = 0f
    private var hasStartedDayOnce: Boolean = false
    private var lastObservedWorldHour: Float = -1f
    private var summonStartedBeforeMidday: Boolean = false
    private var wasSummonActiveLastFrame: Boolean = false

    fun visitedStatesSnapshot(): List<DailyMilitaryLifecycleState> = visitedStatesHistory.toList()

    fun isEveningReturnOrNightActive(): Boolean =
        state == DailyMilitaryLifecycleState.ReturningToBarracks ||
            state == DailyMilitaryLifecycleState.EnteringBeds ||
            state == DailyMilitaryLifecycleState.Sleeping

    fun isDiningLifecycleActive(): Boolean =
        state == DailyMilitaryLifecycleState.MovingToRestaurant ||
            state == DailyMilitaryLifecycleState.WaitingForAllPersonnel ||
            state == DailyMilitaryLifecycleState.SeatingPersonnel ||
            state == DailyMilitaryLifecycleState.DiningActive ||
            state == DailyMilitaryLifecycleState.DiningCompleted

    fun isCoordinatedMorningActive(): Boolean =
        state == DailyMilitaryLifecycleState.GatheringOutsideBarracks ||
            state == DailyMilitaryLifecycleState.WaitingForAllSquads ||
            state == DailyMilitaryLifecycleState.MovingToParadeGround ||
            state == DailyMilitaryLifecycleState.MorningFormation ||
            state == DailyMilitaryLifecycleState.WaitingForMidday ||
            state == DailyMilitaryLifecycleState.MovingToTraining

    fun resetForTest(startDay: Int = 1) {
        currentDayNumber = startDay.coerceAtLeast(1)
        completedDaysCount = 0
        stateElapsedSec = 0f
        trainingSyncHoldSec = 0f
        eveningReturnTriggeredAtSecondsRemaining = -1f
        arrivedTrainingUnitsCount = 0
        arrivedTrainingSoldiersCount = 0
        totalTrainingSoldiersExpected = EXPECTED_PRIMARY_PERSONNEL
        hasStartedDayOnce = false
        lastObservedWorldHour = -1f
        summonStartedBeforeMidday = false
        wasSummonActiveLastFrame = false
        visitedStatesHistory.clear()
        state = DailyMilitaryLifecycleState.NextDay
    }

    /**
     * Real per-soldier training arrival check across ALL 5 military training squads
     * (Infantry, Combat Divers, Shooting, Special Forces, Endurance = 105 personnel):
     * - Updates [arrivedTrainingUnitsCount], [arrivedTrainingSoldiersCount], and [totalTrainingSoldiersExpected].
     * - Returns `true` ONLY when EVERY soldier (and commander) in ALL FIVE training squads
     *   has completed post-parade movement (`NORMAL_DUTY`) AND is physically located within
     *   their own assigned training facility's arrival zone (zero teleportation, zero early start!).
     */
    fun areAllFiveTrainingSquadsArrived(
        soldiers: List<NpcSoldier>,
        morningFormation: MorningFormationCoordinator
    ): Boolean {
        var totalExpected = 0
        var totalArrived = 0
        var unitsArrived = 0

        for (unit in PRIMARY_SQUAD_ORDER) {
            val members = soldiers.filter {
                it.unitId == unit && it.transportState == PassengerTransportState.NONE
            }
            if (members.isEmpty()) {
                arrivedTrainingUnitsCount = 0
                arrivedTrainingSoldiersCount = 0
                totalTrainingSoldiersExpected = EXPECTED_PRIMARY_PERSONNEL
                return false
            }
            totalExpected += members.size
            val assign = UnitBarracksRegistry.assignmentFor(unit)
            val group = DailySoldierLifeCoordinator.trainingGroupForUnit(unit)
            var unitArrivedCount = 0
            for (s in members) {
                val leftParade = s.formationState == NpcFormationState.NORMAL_DUTY
                val distToDuty = hypot(s.x - assign.dutyDestX, s.z - assign.dutyDestZ)
                val distToStation = if (group != null) {
                    hypot(s.x - group.stationX, s.z - group.stationZ)
                } else {
                    distToDuty
                }
                val physicallyAtTrainingFacility = distToDuty <= 15.0f || distToStation <= 24.0f
                if (leftParade && physicallyAtTrainingFacility) {
                    unitArrivedCount++
                }
            }
            totalArrived += unitArrivedCount
            if (unitArrivedCount >= members.size) {
                unitsArrived++
            }
        }

        totalTrainingSoldiersExpected = totalExpected
        arrivedTrainingSoldiersCount = totalArrived
        arrivedTrainingUnitsCount = unitsArrived
        val formationValidatedAllFive = morningFormation.isAllPrimarySquadsArrivedAtTraining() ||
            morningFormation.phase == FormationPhase.INACTIVE
        return unitsArrived == PRIMARY_SQUAD_ORDER.size &&
            totalArrived >= totalExpected &&
            formationValidatedAllFive
    }

    private fun transitionTo(next: DailyMilitaryLifecycleState) {
        if (state == next && visitedStatesHistory.lastOrNull() == next) return
        state = next
        stateElapsedSec = 0f
        if (visitedStatesHistory.lastOrNull() != next) {
            visitedStatesHistory.add(next)
        }
    }

    /**
     * Evaluates and advances the 17-state daily military life cycle BEFORE the individual
     * sub-coordinators execute their frame updates so every sub-coordinator obeys the exact active gate.
     */
    fun updateBeforeSubsystems(
        dt: Float,
        worldTimeHours: Float,
        gameMinutesPerRealSecond: Float,
        soldiers: List<NpcSoldier>,
        colliders: List<AABB>,
        morningFormation: MorningFormationCoordinator,
        dailyLife: DailySoldierLifeCoordinator?,
        lunchRoutine: DailyLunchRoutineCoordinator,
        nightlyRoutine: NightlyBaseRoutineCoordinator
    ) {
        val stepDt = dt.coerceIn(0f, 0.25f)
        stateElapsedSec += stepDt

        // Keep strict synchronized modes enabled across subsystems
        morningFormation.holdAtParadeUntilExternalRelease = true
        lunchRoutine.synchronizedPrimaryDiningMode = true

        val h = ((worldTimeHours % 24f) + 24f) % 24f
        val prevHour = lastObservedWorldHour
        lastObservedWorldHour = h
        val manualJumpBackwardToMorning = prevHour >= WorldTimeController.MIDDAY_DEPARTURE_HOUR &&
            h >= WorldTimeController.DAY_START_HOUR &&
            h < WorldTimeController.MIDDAY_DEPARTURE_HOUR &&
            (prevHour - h) > 0.5f

        val secsToEvening = WorldTimeController.secondsUntilEveningSleep(h, gameMinutesPerRealSecond)
        val withinEveningLead = WorldTimeController.isWithinEveningReturnLeadWindow(
            hours = h,
            gameMinutesPerRealSecond = gameMinutesPerRealSecond,
            leadSeconds = eveningReturnLeadSeconds
        )
        val withinMorningBugleLead = WorldTimeController.isWithinMorningBugleLeadWindow(
            hours = h,
            gameMinutesPerRealSecond = gameMinutesPerRealSecond,
            leadSeconds = WorldTimeController.MORNING_BUGLE_LEAD_SECONDS
        )
        val isMorningOrDaytime = !withinEveningLead && h >= WorldTimeController.DAY_START_HOUR

        // Track when a manual Commander Summon begins:
        // - If summoned during Morning (< 11:30) and clock crosses or is manually changed to Noon (>= 11:30),
        //   automatically clear the morning summon lock so scheduled Noon dismissal NEVER gets stuck!
        // - If manually summoned AFTER Noon (>= 11:30) for an ad-hoc inspection, preserve the manual summon override.
        if (morningFormation.isCommanderSummonActive) {
            if (!wasSummonActiveLastFrame) {
                summonStartedBeforeMidday = h < WorldTimeController.MIDDAY_DEPARTURE_HOUR
            }
            wasSummonActiveLastFrame = true
            val morningSummonReachedNoon = summonStartedBeforeMidday &&
                isMorningOrDaytime &&
                h >= WorldTimeController.MIDDAY_DEPARTURE_HOUR
            if (morningSummonReachedNoon || withinEveningLead) {
                morningFormation.clearSummonForScheduledMidday()
                summonStartedBeforeMidday = false
                wasSummonActiveLastFrame = false
            } else {
                return
            }
        } else {
            wasSummonActiveLastFrame = false
            summonStartedBeforeMidday = false
        }

        // === PART 10: EXACT 10-SECONDS-BEFORE-EVENING RETURN TRIGGER ===
        // Interrupts ANY active daytime, training, parade, or dining phase immediately!
        if (withinEveningLead && !isEveningReturnOrNightActive()) {
            eveningReturnTriggeredAtSecondsRemaining = secsToEvening
            dailyLife?.trainingStartAuthorized = false
            dailyLife?.externalTrainingActiveOverride = false
            dailyLife?.suppressAutonomousPrimaryActivities = true
            morningFormation.abortForEveningReturn(soldiers)
            lunchRoutine.abortDiningForEveningReturn(soldiers)
            nightlyRoutine.beginCoordinatedBarracksReturn(soldiers, colliders)
            transitionTo(DailyMilitaryLifecycleState.ReturningToBarracks)
            return
        }

        // === PART 2: MANUAL BACKWARD TIME JUMP RECONCILIATION (Afternoon/Evening -> Morning) ===
        // Exclude Sleeping so normal overnight wrap (Sleeping -> 06:00) naturally completes the day and increments counters.
        if (manualJumpBackwardToMorning &&
            !isCoordinatedMorningActive() &&
            state != DailyMilitaryLifecycleState.NextDay &&
            state != DailyMilitaryLifecycleState.Sleeping
        ) {
            dailyLife?.trainingStartAuthorized = false
            dailyLife?.externalTrainingActiveOverride = false
            dailyLife?.suppressAutonomousPrimaryActivities = false
            lunchRoutine.abortDiningForEveningReturn(soldiers)
            if (nightlyRoutine.phase != NightRoutinePhase.DAYTIME) {
                nightlyRoutine.triggerMorningWakeUp(soldiers, colliders)
            }
            morningFormation.abortForEveningReturn(soldiers)
            morningFormation.notifyNewDay(currentDayNumber)
            transitionTo(DailyMilitaryLifecycleState.NextDay)
        }

        // === PART 2: AUTOMATIC MIDDAY DISMISSAL & MANUAL TIME-CHANGE RECONCILIATION ===
        // Whether time advances naturally to midday (11:30+) OR the player manually sets time to Midday/Afternoon
        // in Settings while squads are still gathering, marching, or standing in morning parade:
        // AUTOMATICALLY dismiss all 8 squads sequentially 1..8 WITHOUT pressing the manual dismissal button!
        val isPreDepartureMorningState = state == DailyMilitaryLifecycleState.NextDay ||
            state == DailyMilitaryLifecycleState.GatheringOutsideBarracks ||
            state == DailyMilitaryLifecycleState.WaitingForAllSquads ||
            state == DailyMilitaryLifecycleState.MovingToParadeGround ||
            state == DailyMilitaryLifecycleState.MorningFormation ||
            state == DailyMilitaryLifecycleState.WaitingForMidday
        if (isMorningOrDaytime && h >= WorldTimeController.MIDDAY_DEPARTURE_HOUR && isPreDepartureMorningState) {
            hasStartedDayOnce = true
            trainingSyncHoldSec = 0f
            arrivedTrainingUnitsCount = 0
            arrivedTrainingSoldiersCount = 0
            if (nightlyRoutine.phase != NightRoutinePhase.DAYTIME) {
                nightlyRoutine.triggerMorningWakeUp(soldiers, colliders)
            }
            morningFormation.releaseMiddayDeparture(soldiers, colliders, forceFromAnyPhase = true)
            dailyLife?.externalTrainingActiveOverride = true
            dailyLife?.trainingStartAuthorized = false
            dailyLife?.suppressAutonomousPrimaryActivities = false
            transitionTo(DailyMilitaryLifecycleState.MovingToTraining)
            return
        }

        // Reconcile cleanly if player manually dismissed parade units prior to Noon so they still
        // progress through MovingToTraining -> WaitingForAllTrainingArrivals -> TrainingActive!
        if (isMorningOrDaytime &&
            isPreDepartureMorningState &&
            state != DailyMilitaryLifecycleState.NextDay &&
            morningFormation.phase == FormationPhase.DISPERSING
        ) {
            trainingSyncHoldSec = 0f
            dailyLife?.externalTrainingActiveOverride = true
            dailyLife?.trainingStartAuthorized = false
            dailyLife?.suppressAutonomousPrimaryActivities = false
            transitionTo(DailyMilitaryLifecycleState.MovingToTraining)
            return
        }

        val primarySoldiers = soldiers.filter { it.unitId.isPrimaryTeam && it.transportState == PassengerTransportState.NONE }

        when (state) {
            DailyMilitaryLifecycleState.NextDay -> {
                dailyLife?.trainingStartAuthorized = false
                dailyLife?.externalTrainingActiveOverride = false
                dailyLife?.suppressAutonomousPrimaryActivities = false
                if (withinMorningBugleLead || (isMorningOrDaytime && h >= WorldTimeController.MORNING_FORMATION_START_HOUR)) {
                    // Part 1 & Part 4: Automatic morning assembly triggered at 5s pre-morning bugle or scheduled morning start
                    hasStartedDayOnce = true
                    trainingSyncHoldSec = 0f
                    eveningReturnTriggeredAtSecondsRemaining = -1f
                    morningFormation.notifyNewDay(currentDayNumber)
                    if (nightlyRoutine.phase != NightRoutinePhase.DAYTIME) {
                        nightlyRoutine.triggerMorningWakeUp(soldiers, colliders)
                    }
                    // Clear any leftover lunch state from previous day
                    lunchRoutine.abortDiningForEveningReturn(soldiers)
                    morningFormation.forceStartMorningAssembly(soldiers, colliders)
                    transitionTo(DailyMilitaryLifecycleState.GatheringOutsideBarracks)
                }
            }

            DailyMilitaryLifecycleState.GatheringOutsideBarracks -> {
                dailyLife?.trainingStartAuthorized = false
                dailyLife?.externalTrainingActiveOverride = false
                dailyLife?.suppressAutonomousPrimaryActivities = false
                if (morningFormation.phase == FormationPhase.INACTIVE) {
                    morningFormation.forceStartMorningAssembly(soldiers, colliders)
                }
                if (morningFormation.allPrimarySquadsAssembledAtBarracks &&
                    morningFormation.allEightUnitsAssembledAtBarracks
                ) {
                    transitionTo(DailyMilitaryLifecycleState.WaitingForAllSquads)
                }
            }

            DailyMilitaryLifecycleState.WaitingForAllSquads -> {
                dailyLife?.trainingStartAuthorized = false
                dailyLife?.externalTrainingActiveOverride = false
                dailyLife?.suppressAutonomousPrimaryActivities = false
                // MorningFormationCoordinator enforces the exact 3.0-second wait before transitioning to GATHERING
                if (morningFormation.phase == FormationPhase.GATHERING) {
                    transitionTo(DailyMilitaryLifecycleState.MovingToParadeGround)
                } else if ((!morningFormation.allPrimarySquadsAssembledAtBarracks ||
                        !morningFormation.allEightUnitsAssembledAtBarracks) &&
                    morningFormation.phase == FormationPhase.PREPARATION
                ) {
                    transitionTo(DailyMilitaryLifecycleState.GatheringOutsideBarracks)
                }
            }

            DailyMilitaryLifecycleState.MovingToParadeGround -> {
                dailyLife?.trainingStartAuthorized = false
                dailyLife?.externalTrainingActiveOverride = false
                dailyLife?.suppressAutonomousPrimaryActivities = false
                if (morningFormation.phase == FormationPhase.ALIGNED_FORMATION) {
                    transitionTo(DailyMilitaryLifecycleState.MorningFormation)
                }
            }

            DailyMilitaryLifecycleState.MorningFormation -> {
                dailyLife?.trainingStartAuthorized = false
                dailyLife?.externalTrainingActiveOverride = false
                dailyLife?.suppressAutonomousPrimaryActivities = false
                if (morningFormation.paradeWaitingForMidday || h >= WorldTimeController.MIDDAY_DEPARTURE_HOUR) {
                    transitionTo(DailyMilitaryLifecycleState.WaitingForMidday)
                }
            }

            DailyMilitaryLifecycleState.WaitingForMidday -> {
                // Part 2 & Part 3: Remain stationary on parade ground until scheduled midday, then depart automatically!
                dailyLife?.trainingStartAuthorized = false
                dailyLife?.externalTrainingActiveOverride = false
                dailyLife?.suppressAutonomousPrimaryActivities = false
                if (h >= WorldTimeController.MIDDAY_DEPARTURE_HOUR) {
                    trainingSyncHoldSec = 0f
                    morningFormation.releaseMiddayDeparture(soldiers, colliders)
                    dailyLife?.externalTrainingActiveOverride = true
                    dailyLife?.trainingStartAuthorized = false
                    transitionTo(DailyMilitaryLifecycleState.MovingToTraining)
                }
            }

            DailyMilitaryLifecycleState.MovingToTraining -> {
                // Sequential 1-by-1 departure to assigned facilities; track real per-soldier arrival
                // across ALL 5 military training squads (105/105). Hold training strictly OFF until
                // EVERY soldier in ALL FIVE training squads has physically arrived at their facility!
                // Non-training Support Units 6..8 continue departing cleanly without blocking training start.
                dailyLife?.externalTrainingActiveOverride = true
                dailyLife?.trainingStartAuthorized = false
                dailyLife?.suppressAutonomousPrimaryActivities = false
                val allFiveTrainingArrived = areAllFiveTrainingSquadsArrived(soldiers, morningFormation)
                if (allFiveTrainingArrived) {
                    trainingSyncHoldSec = 0f
                    transitionTo(DailyMilitaryLifecycleState.WaitingForAllTrainingArrivals)
                }
            }

            DailyMilitaryLifecycleState.WaitingForAllTrainingArrivals -> {
                // Re-verify ALL 5 training squads (105/105) are present & ready at their facilities,
                // then automatically activate visible specialized training simultaneously!
                dailyLife?.externalTrainingActiveOverride = true
                dailyLife?.trainingStartAuthorized = false
                dailyLife?.suppressAutonomousPrimaryActivities = false
                if (!areAllFiveTrainingSquadsArrived(soldiers, morningFormation)) {
                    trainingSyncHoldSec = 0f
                    transitionTo(DailyMilitaryLifecycleState.MovingToTraining)
                } else {
                    trainingSyncHoldSec += stepDt
                    if (trainingSyncHoldSec >= TRAINING_READY_SYNC_HOLD_SEC) {
                        dailyLife?.trainingStartAuthorized = true
                        transitionTo(DailyMilitaryLifecycleState.TrainingActive)
                    }
                }
            }

            DailyMilitaryLifecycleState.TrainingActive -> {
                dailyLife?.externalTrainingActiveOverride = true
                dailyLife?.trainingStartAuthorized = true
                dailyLife?.suppressAutonomousPrimaryActivities = false
                // Part 7: At scheduled afternoon dining transition (14:15), immediately stop training & move all 105 to restaurant!
                // Note: Do NOT abort MorningFormationCoordinator here if Support Units 6..8 are still finishing
                // their sequential post-parade departure — Primary Squads 1..5 are already in NORMAL_DUTY and
                // march straight to the Canteen while Support Units 6..8 finish arriving at their posts undisturbed.
                if (h >= WorldTimeController.AFTERNOON_DINING_START_HOUR) {
                    dailyLife?.trainingStartAuthorized = false
                    dailyLife?.externalTrainingActiveOverride = false
                    dailyLife?.suppressAutonomousPrimaryActivities = true
                    lunchRoutine.beginSynchronizedAllSquadsDining(soldiers, colliders)
                    transitionTo(DailyMilitaryLifecycleState.MovingToRestaurant)
                }
            }

            DailyMilitaryLifecycleState.MovingToRestaurant -> {
                dailyLife?.trainingStartAuthorized = false
                dailyLife?.externalTrainingActiveOverride = false
                dailyLife?.suppressAutonomousPrimaryActivities = true
                if (lunchRoutine.allPrimaryPersonnelSeated) {
                    transitionTo(DailyMilitaryLifecycleState.DiningActive)
                } else if (lunchRoutine.allPrimaryPersonnelArrived) {
                    transitionTo(DailyMilitaryLifecycleState.SeatingPersonnel)
                } else if (lunchRoutine.arrivedAtCanteenPrimaryCount > 0) {
                    transitionTo(DailyMilitaryLifecycleState.WaitingForAllPersonnel)
                }
            }

            DailyMilitaryLifecycleState.WaitingForAllPersonnel -> {
                dailyLife?.trainingStartAuthorized = false
                dailyLife?.externalTrainingActiveOverride = false
                dailyLife?.suppressAutonomousPrimaryActivities = true
                if (lunchRoutine.allPrimaryPersonnelSeated) {
                    transitionTo(DailyMilitaryLifecycleState.DiningActive)
                } else if (lunchRoutine.allPrimaryPersonnelArrived || lunchRoutine.seatedPrimaryPersonnelCount > 0) {
                    transitionTo(DailyMilitaryLifecycleState.SeatingPersonnel)
                }
            }

            DailyMilitaryLifecycleState.SeatingPersonnel -> {
                dailyLife?.trainingStartAuthorized = false
                dailyLife?.externalTrainingActiveOverride = false
                dailyLife?.suppressAutonomousPrimaryActivities = true
                // STRICT GATE: DiningActive (3-minute timer) starts ONLY when ALL 105 primary personnel are seated!
                if (lunchRoutine.allPrimaryPersonnelSeated) {
                    transitionTo(DailyMilitaryLifecycleState.DiningActive)
                }
            }

            DailyMilitaryLifecycleState.DiningActive -> {
                dailyLife?.trainingStartAuthorized = false
                dailyLife?.externalTrainingActiveOverride = false
                dailyLife?.suppressAutonomousPrimaryActivities = true
                if (lunchRoutine.synchronizedDiningCompleted) {
                    transitionTo(DailyMilitaryLifecycleState.DiningCompleted)
                }
            }

            DailyMilitaryLifecycleState.DiningCompleted -> {
                dailyLife?.trainingStartAuthorized = false
                dailyLife?.externalTrainingActiveOverride = false
                // Once everyone exits restaurant, allow calm afternoon rest until 10s-before-evening trigger
                val exited = lunchRoutine.isDiningExitComplete(soldiers)
                dailyLife?.suppressAutonomousPrimaryActivities = !exited
            }

            DailyMilitaryLifecycleState.ReturningToBarracks -> {
                dailyLife?.trainingStartAuthorized = false
                dailyLife?.externalTrainingActiveOverride = false
                dailyLife?.suppressAutonomousPrimaryActivities = true
                val anyEnteringBed = primarySoldiers.any {
                    it.nightState == NpcNightState.ENTERING_BARRACKS ||
                        it.nightState == NpcNightState.WALKING_TO_BED ||
                        it.nightState == NpcNightState.SITTING_ON_BED ||
                        it.nightState == NpcNightState.GETTING_INTO_BED ||
                        it.nightState == NpcNightState.SLEEPING_IN_BED
                }
                if (anyEnteringBed) {
                    transitionTo(DailyMilitaryLifecycleState.EnteringBeds)
                } else if (isMorningOrDaytime && h >= WorldTimeController.MORNING_FORMATION_START_HOUR) {
                    advanceToNextDay(soldiers, colliders, morningFormation, nightlyRoutine, lunchRoutine)
                }
            }

            DailyMilitaryLifecycleState.EnteringBeds -> {
                dailyLife?.trainingStartAuthorized = false
                dailyLife?.externalTrainingActiveOverride = false
                dailyLife?.suppressAutonomousPrimaryActivities = true
                val allPrimaryAsleep = primarySoldiers.isNotEmpty() &&
                    primarySoldiers.all { it.nightState == NpcNightState.SLEEPING_IN_BED }
                if (allPrimaryAsleep) {
                    transitionTo(DailyMilitaryLifecycleState.Sleeping)
                } else if (isMorningOrDaytime && h >= WorldTimeController.MORNING_FORMATION_START_HOUR) {
                    advanceToNextDay(soldiers, colliders, morningFormation, nightlyRoutine, lunchRoutine)
                }
            }

            DailyMilitaryLifecycleState.Sleeping -> {
                dailyLife?.trainingStartAuthorized = false
                dailyLife?.externalTrainingActiveOverride = false
                dailyLife?.suppressAutonomousPrimaryActivities = true
                // Part 11: Automatic morning wake-up & multi-day cycle repetition!
                if (isMorningOrDaytime && h >= WorldTimeController.DAY_START_HOUR) {
                    advanceToNextDay(soldiers, colliders, morningFormation, nightlyRoutine, lunchRoutine)
                }
            }
        }
    }

    private fun advanceToNextDay(
        soldiers: List<NpcSoldier>,
        colliders: List<AABB>,
        morningFormation: MorningFormationCoordinator,
        nightlyRoutine: NightlyBaseRoutineCoordinator,
        lunchRoutine: DailyLunchRoutineCoordinator
    ) {
        if (hasStartedDayOnce) {
            completedDaysCount++
            currentDayNumber++
        }
        nightlyRoutine.triggerMorningWakeUp(soldiers, colliders)
        lunchRoutine.abortDiningForEveningReturn(soldiers)
        morningFormation.notifyNewDay(currentDayNumber)
        transitionTo(DailyMilitaryLifecycleState.NextDay)
    }
}
