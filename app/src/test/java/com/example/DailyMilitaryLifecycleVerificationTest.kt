package com.example

import com.example.engine.AABB
import com.example.engine.WorldTimeController
import com.example.world.BaseCoreZonesBuilder
import com.example.world.BaseExpansionAndMosqueBuilder
import com.example.world.BaseSpecializedZonesBuilder
import com.example.world.BaseUnitId
import com.example.world.BuildingInteriorsBuilder
import com.example.world.DailyLunchRoutineCoordinator
import com.example.world.DailyMilitaryLifecycleCoordinator
import com.example.world.DailyMilitaryLifecycleState
import com.example.world.DailySoldierLifeCoordinator
import com.example.world.EnterableFloorZone
import com.example.world.FormationPhase
import com.example.world.InteractiveDoor
import com.example.world.InteractiveStation
import com.example.world.MorningFormationCoordinator
import com.example.world.NightlyBaseRoutineCoordinator
import com.example.world.NpcFormationState
import com.example.world.NpcLunchState
import com.example.world.NpcNightState
import com.example.world.NpcSoldierManager
import com.example.world.NpcState
import com.example.world.TrainingGroupType
import com.example.world.UnitBarracksRegistry
import com.example.world.WorldExpansionTownsBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/**
 * End-to-End Verification Suite for the Complete Daily Military Life Cycle,
 * Squad Movement, Expanded 120-Seat Dining, and Expanded 21-Bed Barracks Upgrade (Parts 1–13).
 *
 * Uses REAL world building colliders and interactive doors harvested directly from the scene builders.
 */
class DailyMilitaryLifecycleVerificationTest {

    private fun buildRealBaseCollidersAndDoors(): Pair<List<AABB>, List<InteractiveDoor>> {
        val colliders = ArrayList<AABB>()
        val doors = ArrayList<InteractiveDoor>()
        val floors = ArrayList<EnterableFloorZone>()
        val stations = ArrayList<InteractiveStation>()
        runCatching { BaseCoreZonesBuilder.buildMainEntranceChunk(colliders) }
        runCatching { BaseCoreZonesBuilder.buildPerimeterChunk(colliders) }
        runCatching { BaseCoreZonesBuilder.buildHqAndParadeChunk(colliders, doors, floors, stations) }
        runCatching { BaseSpecializedZonesBuilder.buildBarracksChunk(colliders, doors, floors) }
        runCatching { BaseSpecializedZonesBuilder.buildVehicleGarageChunk(colliders, doors, floors, stations) }
        runCatching { BaseSpecializedZonesBuilder.buildAirDefenseChunk(colliders, doors, floors, stations) }
        runCatching { BaseSpecializedZonesBuilder.buildMissileUnitChunk(colliders, doors, floors, stations) }
        runCatching { BaseSpecializedZonesBuilder.buildTrainingAreaChunk(colliders, doors, floors) }
        runCatching { BaseSpecializedZonesBuilder.buildSupportFacilitiesChunk(colliders, doors, floors) }
        runCatching { BaseExpansionAndMosqueBuilder.buildExpandedPerimeterAndMosqueChunk(colliders, doors, floors) }
        runCatching { WorldExpansionTownsBuilder.buildTrainingAquaticsAndGymChunk(colliders, floors) }
        assertTrue("Real colliders populated", colliders.size > 100)
        assertTrue("Real doors populated", doors.size >= 10)
        return colliders to doors
    }

    @Test
    fun part1_fiveMilitarySquadsExactCompositionBarracksAndTrainingAssignments() {
        val mgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        val expectedOrder = listOf(
            BaseUnitId.INFANTRY,
            BaseUnitId.FROGMEN,
            BaseUnitId.MARKSMANSHIP,
            BaseUnitId.COMMANDOS,
            BaseUnitId.ENDURANCE
        )
        assertEquals(expectedOrder, UnitBarracksRegistry.primarySquadOrder())
        assertEquals(expectedOrder, DailyMilitaryLifecycleCoordinator.PRIMARY_SQUAD_ORDER)

        val primaryMembers = mgr.soldiers.filter { it.unitId.isPrimaryTeam }
        assertEquals("Exactly 5 squads x 21 = 105 primary personnel", 105, primaryMembers.size)

        val barracksUsed = HashSet<String>()
        val facilitiesUsed = HashSet<TrainingGroupType>()
        for (squad in expectedOrder) {
            val members = primaryMembers.filter { it.unitId == squad }
            assertEquals("$squad must have 21 total members", 21, members.size)
            assertEquals("$squad must have 1 commander", 1, members.count { it.isUnitLeader })
            assertEquals("$squad must have 20 soldiers", 20, members.count { !it.isUnitLeader })

            val assign = UnitBarracksRegistry.assignmentFor(squad)
            assertTrue("$squad must have its own independent barracks", barracksUsed.add(assign.barracksId))
            val group = DailySoldierLifeCoordinator.trainingGroupForUnit(squad)
            assertNotNull("$squad must have a designated training facility", group)
            assertTrue("$squad facility must be unique", facilitiesUsed.add(group!!))
        }

        // Exact Part 1 facility mapping
        assertEquals(TrainingGroupType.RUNNING, DailySoldierLifeCoordinator.trainingGroupForUnit(BaseUnitId.INFANTRY))
        assertEquals(TrainingGroupType.SWIMMING_POOL, DailySoldierLifeCoordinator.trainingGroupForUnit(BaseUnitId.FROGMEN))
        assertEquals(TrainingGroupType.FICTIONAL_TARGET_RANGE, DailySoldierLifeCoordinator.trainingGroupForUnit(BaseUnitId.MARKSMANSHIP))
        assertEquals(TrainingGroupType.PUSHUPS, DailySoldierLifeCoordinator.trainingGroupForUnit(BaseUnitId.COMMANDOS))
        assertEquals(TrainingGroupType.WEIGHTLIFTING, DailySoldierLifeCoordinator.trainingGroupForUnit(BaseUnitId.ENDURANCE))
    }

    @Test
    fun part6And8_expandedRestaurantHas120UniqueSeatsAndFiveBarracksHave21PhysicalBedsEach() {
        val (colliders, doors) = buildRealBaseCollidersAndDoors()

        // Part 6: Expanded restaurant capacity >= 105 (30 tables x 4 chairs = 120 unique seats)
        val seats = DailyLunchRoutineCoordinator.buildCanteenSeatCatalog()
        assertEquals("Expanded restaurant must provide 120 unique seats", 120, seats.size)
        assertTrue("Restaurant capacity must accommodate all 105 personnel simultaneously", seats.size >= 105)
        assertEquals(120, seats.map { it.seatId }.toSet().size)
        for (i in seats.indices) {
            for (j in i + 1 until seats.size) {
                val sep = hypot(seats[i].seatX - seats[j].seatX, seats[i].seatZ - seats[j].seatZ)
                assertTrue("Restaurant seats must not overlap (${seats[i].seatId} vs ${seats[j].seatId}: $sep m)", sep >= 0.90f)
            }
        }
        assertTrue("Expanded restaurant door must exist", doors.any { it.id == "base_canteen" })
        val canteenDoor = doors.first { it.id == "base_canteen" }
        assertEquals(BuildingInteriorsBuilder.CANTEEN_CX, canteenDoor.centerX, 0.25f)

        // Part 8: All 5 primary barracks have EXACTLY 21 physical 3D beds (10 double-bunks + 1 commander bed)
        val beds = NightlyBaseRoutineCoordinator.buildBarracksBedCatalog()
        for (bIdx in 1..5) {
            val bid = "barracks_$bIdx"
            val unitBeds = beds.filter { it.barracksId == bid }
            assertEquals("$bid must have exactly 21 physical beds (20 soldiers + 1 commander)", 21, unitBeds.size)
            assertEquals("$bid must have exactly 1 dedicated commander bed", 1, unitBeds.count { it.isCommanderBed })
            assertEquals("$bid must have 10 lower + 10 upper bunk beds + 1 commander bed", 20, unitBeds.count { !it.isCommanderBed })
            assertEquals("$bid bed IDs must be unique", 21, unitBeds.map { it.bedId }.toSet().size)
            // Verify mattress height sits realistically above barracks floor (0.57m)
            for (bed in unitBeds) {
                assertTrue("${bed.bedId} mattressTopY must be above barracks floor", bed.mattressTopY >= 1.15f)
            }
        }
    }

    @Test
    fun part10_eveningReturnTriggersAtExact10SecondsBeforeBedtime() {
        val rate = WorldTimeController.EXACT_GAME_MINUTES_PER_REAL_SECOND // 0.8 game-min / real-sec
        // 15 seconds before 20:00 -> NOT yet in 10s return window
        val hour15sBefore = WorldTimeController.NIGHT_ROUTINE_START_HOUR - (15.0f * rate / 60.0f)
        assertEquals(15.0f, WorldTimeController.secondsUntilEveningSleep(hour15sBefore, rate), 0.15f)
        assertFalse(WorldTimeController.isWithinEveningReturnLeadWindow(hour15sBefore, rate, 10.0f))

        // 10.0 seconds before 20:00 -> EXACT trigger!
        val hour10sBefore = WorldTimeController.NIGHT_ROUTINE_START_HOUR - (10.0f * rate / 60.0f)
        assertEquals(10.0f, WorldTimeController.secondsUntilEveningSleep(hour10sBefore, rate), 0.15f)
        assertTrue(WorldTimeController.isWithinEveningReturnLeadWindow(hour10sBefore, rate, 10.0f))
    }

    @Test
    fun part12And13_fullMultiDay17StateMilitaryLifecycleVerification() {
        val (colliders, doors) = buildRealBaseCollidersAndDoors()
        val mgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        val dailyLife = DailySoldierLifeCoordinator()
        val lifecycle = mgr.dailyLifecycle

        // Keep exact 3.0s post-assembly wait and 3.0s inter-unit release delay, plus exact 180s (3-minute) dining timer!
        mgr.morningFormation.speechHoldDurationSec = 10.0f
        mgr.lunchRoutine.synchronizedDiningDurationSec = 180.0f

        assertEquals("17 authoritative lifecycle states must exist", 17, DailyMilitaryLifecycleState.entries.size)

        var simTime = 0f
        val dt = 0.2f
        val rate = WorldTimeController.EXACT_GAME_MINUTES_PER_REAL_SECOND

        fun stepAtHour(hour: Float) {
            simTime += dt
            for (d in doors) d.update(dt)
            val isNight = WorldTimeController.isNightRoutineWindow(hour)
            val isLunch = WorldTimeController.isLunchWindow(hour)
            val isMorning = WorldTimeController.isMorningFormationWindow(hour)
            mgr.updateAll(
                dt = dt,
                worldTime = simTime,
                playerX = 0f,
                playerY = 0f,
                playerZ = 6f,
                colliders = colliders,
                vehicles = emptyList(),
                doors = doors,
                isNightTime = isNight,
                isLunchWindow = isLunch,
                isMorningFormationWindow = isMorning,
                worldTimeHours = hour,
                gameMinutesPerRealSecond = rate,
                dailyLife = dailyLife,
                onSaluteSound = {}
            )
            dailyLife.update(
                dt = dt,
                worldTimeHours = hour,
                soldiers = mgr.soldiers,
                staticColliders = colliders,
                doors = doors,
                vehicles = emptyList()
            )
        }

        val primarySoldiers = mgr.soldiers.filter { it.unitId.isPrimaryTeam }

        // =========================================================================
        // DAY 1: PART 2 — MORNING ASSEMBLY OUTSIDE BARRACKS + EXACT 3.0s WAIT
        // =========================================================================
        var sawWaitingForAllSquads = false
        var sawPrematureMoveBeforeAll5Assembled = false
        var observedPostAssemblyWaitSec = 0f

        for (step in 0 until 800) {
            stepAtHour(6.80f)
            if (lifecycle.state == DailyMilitaryLifecycleState.WaitingForAllSquads) {
                sawWaitingForAllSquads = true
                observedPostAssemblyWaitSec = maxOf(observedPostAssemblyWaitSec, mgr.morningFormation.postAssemblyWaitElapsedSec)
            }
            if (!mgr.morningFormation.allPrimarySquadsAssembledAtBarracks &&
                lifecycle.state == DailyMilitaryLifecycleState.GatheringOutsideBarracks
            ) {
                if (primarySoldiers.any { it.formationState == NpcFormationState.WALKING_TO_PARADE }) {
                    sawPrematureMoveBeforeAll5Assembled = true
                }
            }
            if (lifecycle.state == DailyMilitaryLifecycleState.MovingToParadeGround) break
        }
        assertTrue("Must pass through WaitingForAllSquads gate", sawWaitingForAllSquads)
        assertFalse("NO squad may march before all 5 squads assemble outside barracks", sawPrematureMoveBeforeAll5Assembled)
        assertTrue("Must wait ~3.0s after all 5 squads assemble (observed=$observedPostAssemblyWaitSec)", observedPostAssemblyWaitSec >= 2.8f)
        assertEquals(DailyMilitaryLifecycleState.MovingToParadeGround, lifecycle.state)

        // =========================================================================
        // DAY 1: PART 2 & 3 — STRICT 1-BY-1 PARADE MARCH + STATIONARY WAIT UNTIL MIDDAY
        // =========================================================================
        for (step in 0 until 4500) {
            stepAtHour(8.50f) // Still morning (< 11:30 midday!)
            if (lifecycle.state == DailyMilitaryLifecycleState.WaitingForMidday) break
        }
        assertEquals(DailyMilitaryLifecycleState.WaitingForMidday, lifecycle.state)
        assertEquals(
            "Primary squads must arrive in exact order 1..5",
            DailyMilitaryLifecycleCoordinator.PRIMARY_SQUAD_ORDER,
            mgr.morningFormation.primaryArrivalOrderHistorySnapshot()
        )

        // Verify ALL 5 squads remain 100% stationary while waiting for midday (10:30 < 11:30)
        val snapBeforeHold = primarySoldiers.associate { it.id to (it.x to it.z) }
        for (step in 0 until 50) {
            stepAtHour(10.50f)
        }
        assertEquals("Must remain in WaitingForMidday before 11:30", DailyMilitaryLifecycleState.WaitingForMidday, lifecycle.state)
        for (s in primarySoldiers) {
            val (px, pz) = snapBeforeHold.getValue(s.id)
            assertTrue("${s.id} must remain stationary on parade ground before midday", hypot(s.x - px, s.z - pz) < 0.05f)
        }

        // =========================================================================
        // DAY 1: PART 4 & 5 — MIDDAY SEQUENTIAL DEPARTURE + SIMULTANEOUS TRAINING START
        // =========================================================================
        var sawWaitingForAllTraining = false
        var trainingStartedEarlyBeforeAll5Arrived = false

        for (step in 0 until 5500) {
            stepAtHour(11.60f) // Midday (>= 11:30, < 14:15)!
            if (lifecycle.state == DailyMilitaryLifecycleState.MovingToTraining) {
                if (dailyLife.trainingStartAuthorized || dailyLife.totalSoldiersInTraining > 0) {
                    trainingStartedEarlyBeforeAll5Arrived = true
                }
            }
            if (lifecycle.state == DailyMilitaryLifecycleState.WaitingForAllTrainingArrivals) {
                sawWaitingForAllTraining = true
            }
            if (lifecycle.state == DailyMilitaryLifecycleState.TrainingActive) break
        }
        assertFalse("Arrived squads must wait stationary until ALL FIVE squads reach their facilities", trainingStartedEarlyBeforeAll5Arrived)
        assertTrue(
            "Must pass through WaitingForAllTrainingArrivals gate (state=${lifecycle.state}, phase=${mgr.morningFormation.phase}, dismissing=${mgr.morningFormation.currentlyDismissingUnit}, departed=${mgr.morningFormation.eightUnitDepartureOrderHistorySnapshot()})",
            sawWaitingForAllTraining
        )
        assertEquals(DailyMilitaryLifecycleState.TrainingActive, lifecycle.state)
        assertEquals(
            "Primary squads must depart parade in exact order 1..5",
            DailyMilitaryLifecycleCoordinator.PRIMARY_SQUAD_ORDER,
            mgr.morningFormation.primaryDepartureOrderHistorySnapshot()
        )

        // Run active specialized training for 40 simulated seconds so all 5 squads perform specialized drills!
        var sawUnderwaterDive = false
        var sawSpecialForcesSitupOrPushup = false
        var sawShootingWeapon = false
        for (step in 0 until 200) {
            stepAtHour(12.50f)
            if (primarySoldiers.any { it.unitId == BaseUnitId.FROGMEN && !it.isUnitLeader && it.y < WorldExpansionTownsBuilder.SWIMMING_POOL.waterY - 0.75f }) {
                sawUnderwaterDive = true
            }
            if (primarySoldiers.any { it.unitId == BaseUnitId.COMMANDOS && !it.isUnitLeader && it.state == NpcState.TRAINING_PT }) {
                sawSpecialForcesSitupOrPushup = true
            }
            if (primarySoldiers.any { it.unitId == BaseUnitId.MARKSMANSHIP && !it.isUnitLeader && it.hasActiveWeapon }) {
                sawShootingWeapon = true
            }
        }
        assertEquals("All 5 primary squads (105) must train simultaneously", 105, dailyLife.totalSoldiersInTraining)
        assertTrue("Special Forces must execute push-up/sit-up training", sawSpecialForcesSitupOrPushup)
        assertTrue("Shooting Squad must actively aim training firearms at range", sawShootingWeapon)
        // Non-shooting squads must never hold weapons
        assertTrue(primarySoldiers.filter { it.unitId != BaseUnitId.MARKSMANSHIP }.none { it.hasActiveWeapon })

        // =========================================================================
        // DAY 1: PART 6 & 7 — SYNCHRONIZED ALL-105 DINING + EXACT 3-MINUTE TIMER
        // =========================================================================
        var sawMovingToRestaurant = false
        var sawWaitingOrSeating = false
        var diningTimerStartedPrematurely = false

        for (step in 0 until 3500) {
            stepAtHour(14.30f) // Afternoon dining transition (>= 14:15)
            when (lifecycle.state) {
                DailyMilitaryLifecycleState.MovingToRestaurant -> sawMovingToRestaurant = true
                DailyMilitaryLifecycleState.WaitingForAllPersonnel,
                DailyMilitaryLifecycleState.SeatingPersonnel -> sawWaitingOrSeating = true
                else -> Unit
            }
            if (mgr.lunchRoutine.seatedPrimaryPersonnelCount < 105 && mgr.lunchRoutine.synchronizedDiningTimerSec > 0.001f) {
                diningTimerStartedPrematurely = true
            }
            if (lifecycle.state == DailyMilitaryLifecycleState.DiningActive) break
        }
        assertTrue("Must transition to MovingToRestaurant", sawMovingToRestaurant)
        assertTrue("Must pass through WaitingForAllPersonnel / SeatingPersonnel", sawWaitingOrSeating)
        assertFalse("Dining timer must NEVER start before all 105 personnel are seated", diningTimerStartedPrematurely)
        val unseated = primarySoldiers.filter { it.lunchState != NpcLunchState.EATING_AT_TABLE }
        val diag = "seated=${mgr.lunchRoutine.seatedPrimaryPersonnelCount}/105 arrived=${mgr.lunchRoutine.arrivedAtCanteenPrimaryCount} " +
            "unseatedSample=${unseated.take(6).joinToString { "${it.id}(${it.unitId},${it.lunchState},x=%.1f,z=%.1f,q=%d)".format(it.x, it.z, it.routeQueue.size) }}"
        assertEquals("Must reach DiningActive ($diag)", DailyMilitaryLifecycleState.DiningActive, lifecycle.state)
        assertEquals("ALL 105 primary personnel must be seated simultaneously", 105, mgr.lunchRoutine.seatedPrimaryPersonnelCount)
        assertEquals("All 105 seated personnel must hold unique chairs", 105, primarySoldiers.mapNotNull { it.assignedCanteenSeat?.seatId }.toSet().size)

        // Verify nobody leaves early during the exact 3-minute (180s) dining period!
        var leftEarlyDuringDining = false
        for (step in 0 until 950) { // up to 190s
            stepAtHour(15.00f)
            if (mgr.lunchRoutine.synchronizedDiningTimerSec < 179.8f &&
                lifecycle.state == DailyMilitaryLifecycleState.DiningActive &&
                mgr.lunchRoutine.seatedPrimaryPersonnelCount < 105
            ) {
                leftEarlyDuringDining = true
            }
            if (lifecycle.state == DailyMilitaryLifecycleState.DiningCompleted) break
        }
        assertFalse("No soldier or commander may leave early during the 3-minute dining period", leftEarlyDuringDining)
        assertEquals(DailyMilitaryLifecycleState.DiningCompleted, lifecycle.state)
        assertTrue("Dining must run for full 180.0s (actual=${mgr.lunchRoutine.synchronizedDiningTimerSec})", mgr.lunchRoutine.synchronizedDiningTimerSec >= 180.0f)

        // =========================================================================
        // DAY 1: PART 8, 9, 10 — 10-SECONDS-BEFORE-EVENING RETURN & REALISTIC BED SLEEP
        // =========================================================================
        val triggerHour10sBefore = WorldTimeController.NIGHT_ROUTINE_START_HOUR - (9.5f * rate / 60.0f)
        stepAtHour(triggerHour10sBefore)
        assertEquals("Must immediately trigger ReturningToBarracks at <= 10s before evening", DailyMilitaryLifecycleState.ReturningToBarracks, lifecycle.state)
        assertTrue(lifecycle.eveningReturnTriggeredAtSecondsRemaining in 0f..10.0f)

        var sawEnteringBeds = false
        var sawGettingIntoBedTransition = false
        for (step in 0 until 3500) {
            stepAtHour(20.50f)
            if (lifecycle.state == DailyMilitaryLifecycleState.EnteringBeds) sawEnteringBeds = true
            if (primarySoldiers.any { it.nightState == NpcNightState.GETTING_INTO_BED }) {
                sawGettingIntoBedTransition = true
            }
            if (lifecycle.state == DailyMilitaryLifecycleState.Sleeping) break
        }
        val awakeSample = primarySoldiers.filter { it.nightState != NpcNightState.SLEEPING_IN_BED }.take(6)
            .joinToString {
                val wp = it.routeQueue.firstOrNull()
                "${it.id}(${it.nightState},x=%.1f,y=%.2f,z=%.1f,q=%d,wp=${wp?.let { p -> "%.1f,%.1f".format(p.first, p.second) }})".format(it.x, it.y, it.z, it.routeQueue.size)
            }
        val sleepDiag = "state=${lifecycle.state} nightPhase=${mgr.nightlyRoutine.phase} sleeping=${primarySoldiers.count { it.nightState == NpcNightState.SLEEPING_IN_BED }}/105 awake=$awakeSample"
        assertTrue("Must pass through EnteringBeds ($sleepDiag)", sawEnteringBeds)
        assertTrue("Soldiers must play realistic GETTING_INTO_BED transition animation ($sleepDiag)", sawGettingIntoBedTransition)
        assertEquals("All 105 primary personnel must reach Sleeping state ($sleepDiag)", DailyMilitaryLifecycleState.Sleeping, lifecycle.state)

        // Verify EVERY primary soldier + commander is lying horizontally on their OWN unique bed inside their OWN barracks!
        val claimedBedIds = HashSet<String>()
        for (s in primarySoldiers) {
            val bed = s.assignedBed
            assertNotNull("${s.id} must have an assigned physical bed", bed)
            assertEquals("${s.id} must sleep inside own barracks", s.assignedBarracksId, bed!!.barracksId)
            assertTrue("${s.id} bed ${bed.bedId} must be unique (zero bed sharing)", claimedBedIds.add(bed.bedId))
            if (s.isUnitLeader) {
                assertTrue("${s.id} commander must occupy dedicated commander bed", bed.isCommanderBed)
            }
            assertEquals("${s.id} must be horizontally supine (-90 deg)", -90f, s.pose.bodyLayPitchDeg, 1.0f)
            assertEquals("${s.id} must lie on top of mattress surface", bed.mattressTopY, s.y, 0.08f)
        }
        assertEquals("105 unique beds occupied by the 5 squads", 105, claimedBedIds.size)

        // =========================================================================
        // DAY 2: PART 11 — AUTOMATIC MULTI-DAY REPETITION (NO DUPLICATES, NO STALE STATE)
        // =========================================================================
        stepAtHour(6.10f) // Dawn wake-up -> NextDay
        assertEquals(DailyMilitaryLifecycleState.NextDay, lifecycle.state)
        assertEquals("Day 1 completed cleanly", 1, lifecycle.completedDaysCount)
        assertEquals("Advanced to Day 2", 2, lifecycle.currentDayNumber)

        stepAtHour(6.80f) // Day 2 Morning Assembly starts automatically!
        assertEquals("Day 2 must automatically restart at GatheringOutsideBarracks", DailyMilitaryLifecycleState.GatheringOutsideBarracks, lifecycle.state)
        assertEquals("Population must remain exact with zero duplicates", 160, mgr.soldiers.size)

        // Verify Day 2 transitions cleanly back into WaitingForAllSquads -> MovingToParadeGround without stuck soldiers!
        for (step in 0 until 800) {
            stepAtHour(6.85f)
            if (lifecycle.state == DailyMilitaryLifecycleState.MovingToParadeGround) break
        }
        val notAssembled = mgr.soldiers.filter {
            it.unitId != BaseUnitId.NIGHT_SECURITY && it.formationState != NpcFormationState.ASSEMBLING_TWO_COLUMNS
        }.groupBy { it.unitId }.mapValues { (_, list) ->
            list.take(2).map { "${it.id}(${it.nightState},${it.formationState},x=%.1f,z=%.1f,q=${it.routeQueue.size})".format(it.x, it.z) }
        }
        assertEquals(
            "Day 2 must progress cleanly into MovingToParadeGround (phase=${mgr.morningFormation.phase}, wait=${mgr.morningFormation.postAssemblyWaitElapsedSec}, all8=${mgr.morningFormation.allEightUnitsAssembledAtBarracks}, notAssembled=$notAssembled)",
            DailyMilitaryLifecycleState.MovingToParadeGround,
            lifecycle.state
        )
    }
}
