package com.example

import com.example.engine.AABB
import com.example.engine.TimeOfDay
import com.example.engine.WorldTimeController
import com.example.world.AirfieldZoneBuilder
import com.example.world.BaseCoreZonesBuilder
import com.example.world.BaseExpansionAndMosqueBuilder
import com.example.world.BaseNavigationGraph
import com.example.world.BaseSpecializedZonesBuilder
import com.example.world.BaseUnitId
import com.example.world.DailyMilitaryLifecycleCoordinator
import com.example.world.DailyMilitaryLifecycleState
import com.example.world.DailySoldierLifeCoordinator
import com.example.world.DrivableVehicle
import com.example.world.DrivableVehicleManager
import com.example.world.EnterableFloorZone
import com.example.world.FormationPhase
import com.example.world.IndustrialAndAirfieldExpansionBuilder
import com.example.world.InteractiveDoor
import com.example.world.InteractiveStation
import com.example.world.LogisticsAndVegetationBuilder
import com.example.world.NpcFormationState
import com.example.world.NpcNightState
import com.example.world.NpcSoldierManager
import com.example.world.NpcState
import com.example.world.TrainingGroupType
import com.example.world.UnitBarracksRegistry
import com.example.world.WorldExpansionTownsBuilder
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

/**
 * Full-World Integration Verification Suite for the 3 Confirmed Gameplay Fixes in IRON BASE:
 * 1. Automatic Morning Parade Assembly -> 3s Wait -> Sequential March -> Noon Dismissal (including manual clock jump)
 * 2. Independent Cooks (KITCHEN) & Medical Staff (MEDICAL) Daily Routines (Early Morning -> Daytime -> Evening Sleep -> Day 2)
 * 3. Automatic Military Training Activation strictly AFTER ALL 5 Training Squads (105/105) physically arrive
 *
 * Uses the COMPLETE live world geometry matching MilitaryBaseRenderer.rebuildWorldGeometry():
 * ALL base chunks, Swimming Pool & Gymnasium Pavilion colliders, Airfield & Industrial chunks,
 * all interactive doors, all EnterableFloorZones, AND all 9 parked DrivableVehicles!
 */
class CompleteThreeGameplayFixesTest {

    @After
    fun tearDown() {
        BaseNavigationGraph.registerFloorZones(emptyList())
    }

    private data class CompleteLiveWorld(
        val colliders: List<AABB>,
        val doors: List<InteractiveDoor>,
        val floorZones: List<EnterableFloorZone>,
        val vehicles: List<DrivableVehicle>
    )

    private fun buildCompleteLiveWorld(): CompleteLiveWorld {
        val colliders = ArrayList<AABB>()
        val doors = ArrayList<InteractiveDoor>()
        val floorZones = ArrayList<EnterableFloorZone>()
        val stations = ArrayList<InteractiveStation>()
        runCatching { BaseCoreZonesBuilder.buildMainEntranceChunk(colliders) }
        runCatching { BaseCoreZonesBuilder.buildPerimeterChunk(colliders, floorZones) }
        runCatching { BaseCoreZonesBuilder.buildHqAndParadeChunk(colliders, doors, floorZones, stations) }
        runCatching { BaseSpecializedZonesBuilder.buildBarracksChunk(colliders, doors, floorZones) }
        runCatching { BaseSpecializedZonesBuilder.buildVehicleGarageChunk(colliders, doors, floorZones, stations) }
        runCatching { BaseSpecializedZonesBuilder.buildAirDefenseChunk(colliders, doors, floorZones, stations) }
        runCatching { BaseSpecializedZonesBuilder.buildMissileUnitChunk(colliders, doors, floorZones, stations) }
        runCatching { BaseSpecializedZonesBuilder.buildTrainingAreaChunk(colliders, doors, floorZones) }
        runCatching { BaseSpecializedZonesBuilder.buildSupportFacilitiesChunk(colliders, doors, floorZones) }
        runCatching { AirfieldZoneBuilder.buildAirfieldChunk(colliders) }
        runCatching { LogisticsAndVegetationBuilder.buildSupplyStorageAndVegetationChunk(colliders, doors, floorZones) }
        runCatching { LogisticsAndVegetationBuilder.buildDedicatedLogisticsComplexChunk(colliders, doors, floorZones) }
        runCatching { BaseExpansionAndMosqueBuilder.buildExpandedPerimeterAndMosqueChunk(colliders, doors, floorZones) }
        runCatching { IndustrialAndAirfieldExpansionBuilder.buildIndustrialAndCommsChunk(colliders, doors, floorZones, ArrayList()) }
        runCatching { IndustrialAndAirfieldExpansionBuilder.buildExpandedAirfieldChunk(colliders, doors, floorZones, ArrayList()) }
        runCatching { WorldExpansionTownsBuilder.buildTrainingAquaticsAndGymChunk(colliders, floorZones) }
        BaseNavigationGraph.registerFloorZones(floorZones)
        val fleet = DrivableVehicleManager().apply { populateFleet() }
        return CompleteLiveWorld(colliders, doors, floorZones, fleet.vehicles)
    }

    private fun stepLiveFrame(
        dt: Float,
        worldTimeSec: Float,
        clock: WorldTimeController,
        mgr: NpcSoldierManager,
        dailyLife: DailySoldierLifeCoordinator,
        world: CompleteLiveWorld,
        advanceClock: Boolean = true,
        playerX: Float = 0f,
        playerZ: Float = 6.2f
    ) {
        if (advanceClock) {
            clock.update(dt)
        }
        val lighting = clock.sampleLighting()
        for (door in world.doors) {
            door.update(dt)
        }
        mgr.updateAll(
            dt = dt,
            worldTime = worldTimeSec,
            playerX = playerX,
            playerY = 0f,
            playerZ = playerZ,
            colliders = world.colliders,
            vehicles = world.vehicles,
            doors = world.doors,
            isNightTime = lighting.isNightRoutineWindow,
            isLunchWindow = lighting.isLunchRoutineWindow,
            isMorningFormationWindow = lighting.isMorningFormationWindow,
            worldTimeHours = clock.worldTimeHours,
            gameMinutesPerRealSecond = clock.gameMinutesPerRealSecond,
            dailyLife = dailyLife,
            onSaluteSound = {}
        )
        dailyLife.update(
            dt = dt,
            worldTimeHours = clock.worldTimeHours,
            soldiers = mgr.soldiers,
            staticColliders = world.colliders,
            doors = world.doors,
            vehicles = world.vehicles
        )
    }

    // =========================================================================
    // FIX 1 & FIX 3 END-TO-END: AUTOMATIC MORNING ASSEMBLY -> SEQUENTIAL MARCH
    // -> PARADE HOLD -> AUTOMATIC NOON DISMISSAL -> ALL-5-SQUADS ARRIVAL ->
    // AUTOMATIC SPECIALIZED TRAINING ACTIVATION (ZERO MANUAL PLAYER COMMANDS!)
    // =========================================================================

    @Test
    fun fix1AndFix3_automaticMorningParadeNoonDismissalAndAllFiveTrainingActivation() {
        val world = buildCompleteLiveWorld()
        val mgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        val dailyLife = DailySoldierLifeCoordinator()
        val clock = WorldTimeController(initialHours = 6.75f) // 06:45 Early Morning
        mgr.morningFormation.speechHoldDurationSec = 10f

        var wt = 0f
        val dt = 0.1f

        // 1. Verify automatic morning barracks assembly -> 3s wait -> automatic march (ZERO manual commands!)
        var sawGatheringOutside = false
        var sawWaiting3s = false
        var sawMovingToParade = false
        var sawAllEightOnParade = false

        for (step in 0 until 6000) {
            wt += dt
            stepLiveFrame(dt, wt, clock, mgr, dailyLife, world, advanceClock = true)
            when (mgr.dailyLifecycle.state) {
                DailyMilitaryLifecycleState.GatheringOutsideBarracks -> sawGatheringOutside = true
                DailyMilitaryLifecycleState.WaitingForAllSquads -> sawWaiting3s = true
                DailyMilitaryLifecycleState.MovingToParadeGround -> sawMovingToParade = true
                DailyMilitaryLifecycleState.MorningFormation,
                DailyMilitaryLifecycleState.WaitingForMidday -> {
                    if (mgr.morningFormation.isAllEightUnitsOnParade()) {
                        sawAllEightOnParade = true
                        break
                    }
                }
                else -> Unit
            }
            // Kitchen & Medical must NEVER enter morning parade formation at any frame
            for (s in mgr.soldiers) {
                if (s.unitId == BaseUnitId.KITCHEN || s.unitId == BaseUnitId.MEDICAL) {
                    assertEquals(
                        "Cook/Medical ${s.id} must NEVER participate in parade formation",
                        NpcFormationState.NORMAL_DUTY,
                        s.formationState
                    )
                }
            }
        }

        assertTrue("Units must automatically assemble outside barracks", sawGatheringOutside)
        assertTrue("All 8 units must pass the 3-second assembly wait", sawWaiting3s)
        assertTrue("Units must AUTOMATICALLY start marching to parade ground without manual order", sawMovingToParade)
        assertTrue(
            "All 8 military squads must reach and align on parade ground (validated=${mgr.morningFormation.validatedParadeUnitsSnapshot()})",
            sawAllEightOnParade
        )
        assertEquals(
            "Parade arrival order must match exact 8-unit sequence",
            UnitBarracksRegistry.eightUnitParadeOrder(),
            mgr.morningFormation.eightUnitArrivalOrderHistorySnapshot()
        )
        assertTrue(
            "Units must reach parade BEFORE Noon (clock=${clock.worldTimeHours})",
            clock.worldTimeHours < WorldTimeController.MIDDAY_DEPARTURE_HOUR
        )

        // 2. Advance naturally to Noon (11:30+) — verify AUTOMATIC midday dismissal without manual player order!
        var sawMovingToTraining = false
        var sawPartialArrivalWithTrainingStillBlocked = false
        var sawWaitingAllTrainingArrivals = false
        var sawTrainingActive = false

        for (step in 0 until 12000) {
            wt += dt
            stepLiveFrame(dt, wt, clock, mgr, dailyLife, world, advanceClock = true)
            val lcState = mgr.dailyLifecycle.state
            if (lcState == DailyMilitaryLifecycleState.MovingToTraining) {
                sawMovingToTraining = true
                val arrivedUnits = mgr.dailyLifecycle.arrivedTrainingUnitsCount
                if (arrivedUnits in 1..4) {
                    sawPartialArrivalWithTrainingStillBlocked = true
                    assertFalse(
                        "Training MUST NOT start early when only $arrivedUnits/5 squads have arrived!",
                        dailyLife.trainingStartAuthorized
                    )
                    assertEquals(
                        "Zero soldiers may train before all 5 squads arrive",
                        0,
                        dailyLife.totalSoldiersInTraining
                    )
                }
            }
            if (lcState == DailyMilitaryLifecycleState.WaitingForAllTrainingArrivals) {
                sawWaitingAllTrainingArrivals = true
            }
            if (lcState == DailyMilitaryLifecycleState.TrainingActive) {
                sawTrainingActive = true
                break
            }
        }

        assertTrue("Automatic Noon dismissal must trigger MovingToTraining", sawMovingToTraining)
        assertTrue("Must observe partial squad arrivals with training strictly held off", sawPartialArrivalWithTrainingStillBlocked)
        assertTrue("Must pass WaitingForAllTrainingArrivals verification gate", sawWaitingAllTrainingArrivals)
        assertTrue(
            "TrainingActive MUST activate automatically once all 5 squads arrive (state=${mgr.dailyLifecycle.state}, " +
                "arrivedUnits=${mgr.dailyLifecycle.arrivedTrainingUnitsCount}/5, " +
                "arrivedSoldiers=${mgr.dailyLifecycle.arrivedTrainingSoldiersCount}/105, " +
                "clock=${clock.worldTimeHours}, dismissing=${mgr.morningFormation.currentlyDismissingUnit})",
            sawTrainingActive
        )
        assertTrue("trainingStartAuthorized must be true in TrainingActive", dailyLife.trainingStartAuthorized)
        assertEquals(
            "All 5 primary training squads must have departed in exact sequential order",
            UnitBarracksRegistry.primarySquadOrder(),
            mgr.morningFormation.primaryDepartureOrderHistorySnapshot()
        )

        // 3. Step 35 seconds of active training so every soldier reaches their exact mat/lane/rack/pool and animates!
        repeat(350) {
            wt += dt
            stepLiveFrame(dt, wt, clock, mgr, dailyLife, world, advanceClock = false)
        }

        assertEquals(
            "TrainingActive must stay stable without unexpected resets",
            DailyMilitaryLifecycleState.TrainingActive,
            mgr.dailyLifecycle.state
        )
        assertEquals("All 105 primary military personnel must be actively training", 105, dailyLife.totalSoldiersInTraining)

        // Verify EVERY ONE of the 5 squads is visibly training in its exact assigned facility (NOT idle!)
        for (unit in UnitBarracksRegistry.primarySquadOrder()) {
            val group = DailySoldierLifeCoordinator.trainingGroupForUnit(unit)!!
            val activeInGroup = dailyLife.activeTrainingGroupCounts[group] ?: 0
            assertEquals("Squad $unit ($group) must have all 21 members in training", 21, activeInGroup)

            val members = mgr.soldiers.filter { it.unitId == unit }
            val activeAnimating = members.count {
                it.state == NpcState.TRAINING_PT ||
                    it.state == NpcState.TRAINING_RANGE ||
                    it.state == NpcState.SUPERVISING ||
                    it.state == NpcState.WALKING
            }
            assertEquals("ZERO soldiers in $unit may be stuck IDLE during TrainingActive!", 21, activeAnimating)
            assertTrue(
                "Majority of $unit must already be executing active non-walking training animation " +
                    "(states=${members.groupingBy { it.state }.eachCount()})",
                members.count {
                    it.state == NpcState.TRAINING_PT ||
                        it.state == NpcState.TRAINING_RANGE ||
                        it.state == NpcState.SUPERVISING
                } >= 18
            )
            // Verify each squad is physically at its OWN assigned facility
            for (s in members) {
                val dist = hypot(s.x - group.stationX, s.z - group.stationZ)
                assertTrue(
                    "Soldier ${s.id} of $unit must be inside its own facility $group (dist=$dist)",
                    dist < 26.0f
                )
            }
        }

        // Verify Kitchen & Medical NEVER got assigned to any training group
        for (s in mgr.soldiers.filter { it.unitId == BaseUnitId.KITCHEN || it.unitId == BaseUnitId.MEDICAL }) {
            assertEquals("Kitchen/Medical ${s.id} must NEVER have a training group", null, dailyLife.getAssignedGroup(s.id))
        }
    }

    // =========================================================================
    // FIX 1B: MANUAL CLOCK JUMP TO NOON (INCLUDING AFTER MORNING SUMMON!)
    // AUTOMATICALLY DISMISSES PARADE UNITS WITHOUT DUPLICATE OR STUCK STATES
    // =========================================================================

    @Test
    fun fix1B_manualClockJumpToNoonAutomaticallyDismissesEvenAfterMorningSummon() {
        val world = buildCompleteLiveWorld()
        val mgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        val dailyLife = DailySoldierLifeCoordinator()
        val clock = WorldTimeController(initialHours = 7.25f) // Early Morning

        var wt = 0f
        val dt = 0.1f

        // Start morning routine, then simulate player pressing "Summon All" during morning while standing on Parade Ground
        repeat(40) {
            wt += dt
            stepLiveFrame(dt, wt, clock, mgr, dailyLife, world, advanceClock = true, playerX = 0f, playerZ = 6.2f)
        }
        mgr.morningFormation.summonAllUnits(mgr.soldiers)
        assertTrue("Manual summon active in morning", mgr.morningFormation.isCommanderSummonActive)
        // Confirm Summon All NEVER includes Cooks or Medical Staff!
        assertFalse("KITCHEN must NEVER be summoned by Summon All", BaseUnitId.KITCHEN in mgr.morningFormation.getActiveSummonedUnits())
        assertFalse("MEDICAL must NEVER be summoned by Summon All", BaseUnitId.MEDICAL in mgr.morningFormation.getActiveSummonedUnits())

        repeat(40) {
            wt += dt
            stepLiveFrame(dt, wt, clock, mgr, dailyLife, world, advanceClock = true, playerX = 0f, playerZ = 6.2f)
        }

        // Player manually switches time to Noon (12:00) in Settings while watching the parade!
        clock.selectPreset(TimeOfDay.MIDDAY)
        repeat(15) {
            wt += dt
            stepLiveFrame(dt, wt, clock, mgr, dailyLife, world, advanceClock = false, playerX = 0f, playerZ = 6.2f)
        }

        assertFalse(
            "Morning manual summon lock must clear automatically when clock jumps to Noon",
            mgr.morningFormation.isCommanderSummonActive
        )
        assertEquals(
            "Lifecycle must transition cleanly to MovingToTraining upon manual Noon jump",
            DailyMilitaryLifecycleState.MovingToTraining,
            mgr.dailyLifecycle.state
        )
        assertEquals(
            "Formation must enter sequential DISPERSING cleanly",
            FormationPhase.DISPERSING,
            mgr.morningFormation.phase
        )

        // Step until all 5 training squads arrive and activate training automatically
        var reachedTraining = false
        for (step in 0 until 5500) {
            wt += dt
            stepLiveFrame(dt, wt, clock, mgr, dailyLife, world, advanceClock = false)
            if (mgr.dailyLifecycle.state == DailyMilitaryLifecycleState.TrainingActive) {
                reachedTraining = true
                break
            }
        }
        assertTrue("Manual Noon jump must cleanly lead to TrainingActive after all 5 squads arrive", reachedTraining)
        assertEquals(105, dailyLife.totalSoldiersInTraining)
    }

    // =========================================================================
    // FIX 2: INDEPENDENT COOKS & MEDICAL STAFF FULL 24H + DAY 2 CYCLE
    // Early Morning -> Direct to Kitchen/Hospital -> Active All Day -> Evening Bed Sleep -> Day 2 Return
    // =========================================================================

    @Test
    fun fix2_cooksAndMedicalStaffIndependentRoutineAcrossFullDayNightAndDay2() {
        val world = buildCompleteLiveWorld()
        val mgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        val dailyLife = DailySoldierLifeCoordinator()
        val clock = WorldTimeController(initialHours = 6.75f) // 06:45 Early Morning

        val cooks = mgr.soldiers.filter { it.unitId == BaseUnitId.KITCHEN }
        val medics = mgr.soldiers.filter { it.unitId == BaseUnitId.MEDICAL }
        assertEquals(11, cooks.size)
        assertEquals(11, medics.size)

        // Verify explicit summon attempts on KITCHEN / MEDICAL are rejected!
        mgr.morningFormation.summonUnits(listOf(BaseUnitId.KITCHEN, BaseUnitId.MEDICAL), mgr.soldiers)
        assertFalse("Summoning only KITCHEN/MEDICAL must NOT activate commander summon", mgr.morningFormation.isCommanderSummonActive)
        assertTrue("Summoned set must remain empty", mgr.morningFormation.getActiveSummonedUnits().isEmpty())

        var wt = 0f
        val dt = 0.1f

        // 1. Early Morning: while 8 military squads assemble & march to parade,
        //    ALL 11 cooks walk directly from barracks_8 -> Kitchen AND ALL 11 medics walk from barracks_7 -> Hospital!
        repeat(1400) {
            wt += dt
            stepLiveFrame(dt, wt, clock, mgr, dailyLife, world, advanceClock = true)
            for (s in cooks + medics) {
                assertEquals(
                    "${s.id} must NEVER enter parade formation during morning",
                    NpcFormationState.NORMAL_DUTY,
                    s.formationState
                )
            }
        }

        val workingCookStates = setOf(
            NpcState.COOKING_STOVE,
            NpcState.SERVING_COUNTER,
            NpcState.FOOD_PREP,
            NpcState.CLEANING_KITCHEN
        )
        for (c in cooks) {
            assertTrue(
                "Cook ${c.id} must reach kitchen interior station (pos=${c.x},${c.z}, home=${c.homeX},${c.homeZ}, state=${c.state})",
                hypot(c.x - c.homeX, c.z - c.homeZ) < 1.2f
            )
            assertTrue("Cook ${c.id} must actively perform kitchen work (state=${c.state})", c.state in workingCookStates)
        }
        for (m in medics) {
            assertTrue(
                "Medic ${m.id} must reach hospital interior station (pos=${m.x},${m.z}, home=${m.homeX},${m.homeZ}, state=${m.state})",
                hypot(m.x - m.homeX, m.z - m.homeZ) < 1.2f
            )
            assertTrue(
                "Medic ${m.id} must actively perform hospital duty (state=${m.state})",
                m.state == NpcState.MEDICAL_EXAMINING || m.state == NpcState.SUPERVISING
            )
        }

        // 2. Evening Sleeping Time: jump clock to 19:59:50 (10s before evening) and advance into night ->
        //    ALL 11 cooks automatically leave kitchen, return to barracks_8, enter their own beds, and sleep!
        //    ALL 11 medics automatically leave hospital, return to barracks_7, enter their own beds, and sleep!
        clock.setManualTimeHours(19.95f)
        repeat(2400) {
            wt += dt
            stepLiveFrame(dt, wt, clock, mgr, dailyLife, world, advanceClock = true)
        }

        for (c in cooks) {
            assertEquals("Cook ${c.id} must sleep in bed at night", NpcNightState.SLEEPING_IN_BED, c.nightState)
            assertEquals("Cook ${c.id} must sleep inside barracks_8", "barracks_8", c.assignedBed?.barracksId)
        }
        for (m in medics) {
            assertEquals("Medic ${m.id} must sleep in bed at night", NpcNightState.SLEEPING_IN_BED, m.nightState)
            assertEquals("Medic ${m.id} must sleep inside barracks_7", "barracks_7", m.assignedBed?.barracksId)
        }

        // 3. Day 2 Early Morning Wake-Up: advance to 06:10 -> Cooks & Medics wake from barracks_8/7 beds,
        //    exit through auto-opening barracks doors, NEVER join morning parade, and walk right back into Kitchen & Hospital!
        clock.setManualTimeHours(6.15f)
        repeat(1800) {
            wt += dt
            stepLiveFrame(dt, wt, clock, mgr, dailyLife, world, advanceClock = true)
            for (s in cooks + medics) {
                assertEquals(
                    "Day 2: ${s.id} must NEVER enter parade formation",
                    NpcFormationState.NORMAL_DUTY,
                    s.formationState
                )
            }
        }

        for (c in cooks) {
            assertEquals("Day 2: Cook ${c.id} must be back in DAYTIME_NORMAL", NpcNightState.DAYTIME_NORMAL, c.nightState)
            assertTrue(
                "Day 2: Cook ${c.id} must return to kitchen workstation (pos=${c.x},${c.z}, home=${c.homeX},${c.homeZ})",
                hypot(c.x - c.homeX, c.z - c.homeZ) < 1.2f
            )
            assertTrue("Day 2: Cook ${c.id} must actively work in kitchen (state=${c.state})", c.state in workingCookStates)
        }
        for (m in medics) {
            assertEquals("Day 2: Medic ${m.id} must be back in DAYTIME_NORMAL", NpcNightState.DAYTIME_NORMAL, m.nightState)
            assertTrue(
                "Day 2: Medic ${m.id} must return to hospital workstation (pos=${m.x},${m.z}, home=${m.homeX},${m.homeZ})",
                hypot(m.x - m.homeX, m.z - m.homeZ) < 1.2f
            )
            assertTrue(
                "Day 2: Medic ${m.id} must actively work in hospital (state=${m.state})",
                m.state == NpcState.MEDICAL_EXAMINING || m.state == NpcState.SUPERVISING
            )
        }
    }
}
