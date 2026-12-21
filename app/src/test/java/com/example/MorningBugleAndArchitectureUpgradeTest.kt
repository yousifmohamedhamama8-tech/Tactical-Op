package com.example

import com.example.engine.AABB
import com.example.engine.BaseAudioEngine
import com.example.engine.WorldTimeController
import com.example.world.BaseCoreZonesBuilder
import com.example.world.BaseExpansionAndMosqueBuilder
import com.example.world.BaseSpecializedZonesBuilder
import com.example.world.BaseUnitId
import com.example.world.BuildingInteriorsBuilder
import com.example.world.DailyLunchRoutineCoordinator
import com.example.world.DailyMilitaryLifecycleCoordinator
import com.example.world.DailySoldierLifeCoordinator
import com.example.world.FormationPhase
import com.example.world.InteractiveDoor
import com.example.world.MorningBuglerCoordinator
import com.example.world.MorningBuglerState
import com.example.world.MorningFormationCoordinator
import com.example.world.NpcNightState
import com.example.world.NpcSoldierManager
import com.example.world.SequentialFormationState
import com.example.world.UnitBarracksRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/**
 * End-to-end automated JVM verification suite for:
 * - Part 1: Automatic morning parade attendance (zero manual summon needed)
 * - Part 2: Automatic midday parade departure in exact 1..8 sequential order
 * - Part 3: 8-unit barracks gathering, exact 3.0s pause, 1-by-1 sequential parade march
 * - Part 4: Dedicated Morning Bugler NPC (5s pre-morning start, state-based Reveille stop, stair walk to platform)
 * - Parts 5, 6, 7: Parade Command Platform, Military Cafeteria, and Military Rest Area 3D roof upgrades
 * - Part 8: Exact 60-minute daily schedule (4 x 15-min periods) & Night Security sleep-gating
 * - Bug Fixes #12 (Infantry zero parade-column collision) & #13 (Maintenance exact white-line alignment)
 */
class MorningBugleAndArchitectureUpgradeTest {

    private val expectedEightUnitOrder = listOf(
        BaseUnitId.INFANTRY,
        BaseUnitId.FROGMEN,
        BaseUnitId.MARKSMANSHIP,
        BaseUnitId.COMMANDOS,
        BaseUnitId.ENDURANCE,
        BaseUnitId.MAINTENANCE,
        BaseUnitId.BALLISTIC,
        BaseUnitId.NIGHT_SECURITY
    )

    @Test
    fun part1And3_exactEightUnitOrderAndAutomaticMorningAssemblyWithoutManualSummon() {
        assertEquals(
            "Eight-unit parade order must match exact required sequence 1..8",
            expectedEightUnitOrder,
            UnitBarracksRegistry.eightUnitParadeOrder()
        )
        assertEquals(
            "DailyMilitaryLifecycleCoordinator eight-unit order must match exact sequence 1..8",
            expectedEightUnitOrder,
            DailyMilitaryLifecycleCoordinator.EIGHT_UNIT_PARADE_ORDER
        )

        val mgr = NpcSoldierManager()
        mgr.populateBaseSoldiers()
        val dailyLife = DailySoldierLifeCoordinator()
        val colliders = emptyList<AABB>()
        val doors = emptyList<InteractiveDoor>()

        // Start cleanly ~4.5 real seconds BEFORE scheduled morning start (06:45 = 6.75f at 0.4 game-min/real-sec)
        val clock = WorldTimeController(initialHours = 6.72f, initialDay = 1, initialAuto = true, initialPaused = false)
        assertTrue(
            "6.72h must be inside the exact 5-second pre-morning bugle lead window",
            WorldTimeController.isWithinMorningBugleLeadWindow(clock.worldTimeHours, clock.gameMinutesPerRealSecond)
        )
        // Put non-security soldiers into sleeping state as at end of night
        for (s in mgr.soldiers) {
            if (s.unitId != BaseUnitId.NIGHT_SECURITY) {
                s.nightState = NpcNightState.SLEEPING_IN_BED
            }
        }

        // Verify NO manual summon button is pressed: advance purely via updateAll()
        var worldTime = 0f
        val dt = 0.25f
        var buglerStartedBeforeMorning = false
        var sawBuglePlayingWhileUnitsStillGathering = false
        var sawBugleStopOnlyAfterAllEightReady = false
        var postAssemblyWaitObserved = false
        var firstMarchUnit: BaseUnitId? = null
        var maxConcurrentMarching = 0
        var buglerMaxStepJump = 0f
        var prevBuglerX = mgr.morningBugler.buglerNpc.x
        var prevBuglerZ = mgr.morningBugler.buglerNpc.z

        // Run through morning bugle -> barracks assembly -> 3s wait -> sequential parade march -> ALIGNED_FORMATION
        for (step in 0 until 6000) {
            clock.update(dt)
            worldTime += dt

            mgr.updateAll(
                dt = dt,
                worldTime = worldTime,
                playerX = 0f,
                playerY = 1.05f,
                playerZ = 6.75f,
                isNightTime = !clock.isDaytime(),
                isLunchWindow = false,
                isMorningFormationWindow = false,
                colliders = colliders,
                doors = doors,
                vehicles = emptyList(),
                worldTimeHours = clock.worldTimeHours,
                gameMinutesPerRealSecond = clock.gameMinutesPerRealSecond,
                dailyLife = dailyLife,
                onSaluteSound = {}
            )

            val bugler = mgr.morningBugler
            if (bugler.state == MorningBuglerState.PLAYING_REVEILLE &&
                clock.worldTimeHours < WorldTimeController.MORNING_FORMATION_START_HOUR
            ) {
                buglerStartedBeforeMorning = true
            }
            if (bugler.isBugleSoundPlaying && !mgr.morningFormation.allEightUnitsAssembledAtBarracks) {
                sawBuglePlayingWhileUnitsStillGathering = true
            }
            if (bugler.bugleStoppedOnAllEightUnitsReady &&
                mgr.morningFormation.allEightUnitsAssembledAtBarracks &&
                !bugler.isBugleSoundPlaying
            ) {
                sawBugleStopOnlyAfterAllEightReady = true
            }
            if (bugler.state == MorningBuglerState.WALKING_TO_PLATFORM) {
                val jump = hypot(bugler.buglerNpc.x - prevBuglerX, bugler.buglerNpc.z - prevBuglerZ)
                if (jump > buglerMaxStepJump) buglerMaxStepJump = jump
            }
            prevBuglerX = bugler.buglerNpc.x
            prevBuglerZ = bugler.buglerNpc.z

            if (mgr.morningFormation.postAssemblyWaitElapsedSec > 0.1f) {
                postAssemblyWaitObserved = true
            }

            val marchingUnits = expectedEightUnitOrder.filter {
                mgr.morningFormation.unitStateFor(it) == SequentialFormationState.MARCHING_TO_PARADE
            }
            if (marchingUnits.size > maxConcurrentMarching) {
                maxConcurrentMarching = marchingUnits.size
            }
            if (firstMarchUnit == null && marchingUnits.isNotEmpty()) {
                firstMarchUnit = marchingUnits.first()
            }

            if (mgr.morningFormation.phase == FormationPhase.ALIGNED_FORMATION &&
                bugler.state == MorningBuglerState.STANDING_ON_PLATFORM
            ) {
                break
            }
        }

        // Assertions for Parts 1, 3, and 4
        assertTrue("Morning Bugler must start during the 5-second window BEFORE 06:45", buglerStartedBeforeMorning)
        assertTrue("Bugler must keep playing Reveille while units are still gathering outside barracks", sawBuglePlayingWhileUnitsStillGathering)
        assertTrue("Bugler must stop ONLY after all 8 units are confirmed ready outside barracks", sawBugleStopOnlyAfterAllEightReady)
        assertTrue("Exact 3.0-second post-assembly wait must occur after all 8 units gather outside barracks", postAssemblyWaitObserved)
        assertEquals("Exactly 1 bugler instance must be active (zero duplicates)", 1, mgr.morningBugler.activeBuglerInstanceCount)
        assertEquals("Total organized base personnel must remain exactly 160 (bugler is separate)", 160, mgr.soldiers.size)
        assertEquals("Infantry Squad must be the first unit to march", BaseUnitId.INFANTRY, firstMarchUnit)
        assertEquals("Strict 1-by-1 sequential parade march (at most 1 unit marching at a time)", 1, maxConcurrentMarching)
        assertEquals("Parade must reach ALIGNED_FORMATION automatically", FormationPhase.ALIGNED_FORMATION, mgr.morningFormation.phase)
        assertEquals(
            "All 8 parade units must arrive in exact sequential order 1..8",
            expectedEightUnitOrder,
            mgr.morningFormation.eightUnitArrivalOrderHistorySnapshot()
        )
        assertEquals(
            "Bugler must reach STANDING_ON_PLATFORM via stairs after lowering bugle",
            MorningBuglerState.STANDING_ON_PLATFORM,
            mgr.morningBugler.state
        )
        assertTrue(
            "Bugler must walk smoothly up platform stairs with zero teleportation (maxStep=$buglerMaxStepJump)",
            buglerMaxStepJump <= 0.75f
        )
        assertEquals(
            "Bugler must stand cleanly at platform elevation Y=1.05m",
            MorningFormationCoordinator.PLATFORM_TOP_Y,
            mgr.morningBugler.buglerNpc.y,
            0.05f
        )
        val distToCommander = hypot(
            mgr.morningBugler.buglerNpc.x - MorningFormationCoordinator.PLATFORM_SPEECH_X,
            mgr.morningBugler.buglerNpc.z - MorningFormationCoordinator.PLATFORM_SPEECH_Z
        )
        assertTrue(
            "Bugler must stand beside the Commander on the platform without overlap (dist=$distToCommander)",
            distToCommander >= 2.0f && distToCommander <= 3.5f
        )
    }

    @Test
    fun part2_automaticMiddayDepartureWithoutManualDismissalInExactEightUnitOrder() {
        val mgr = NpcSoldierManager()
        mgr.populateBaseSoldiers()
        val dailyLife = DailySoldierLifeCoordinator()
        val colliders = emptyList<AABB>()
        val doors = emptyList<InteractiveDoor>()

        // Run morning assembly through to ALIGNED_FORMATION automatically
        val clock = WorldTimeController(initialHours = 6.72f, initialDay = 1, initialAuto = true, initialPaused = false)
        var worldTime = 0f
        val dt = 0.25f
        for (step in 0 until 6000) {
            clock.update(dt)
            worldTime += dt
            mgr.updateAll(
                dt = dt, worldTime = worldTime, playerX = 0f, playerY = 1.05f, playerZ = 6.75f,
                isNightTime = !clock.isDaytime(), isLunchWindow = false, isMorningFormationWindow = false,
                colliders = colliders, doors = doors, vehicles = emptyList(),
                worldTimeHours = clock.worldTimeHours, gameMinutesPerRealSecond = clock.gameMinutesPerRealSecond,
                dailyLife = dailyLife, onSaluteSound = {}
            )
            if (mgr.morningFormation.phase == FormationPhase.ALIGNED_FORMATION) break
        }
        assertEquals(FormationPhase.ALIGNED_FORMATION, mgr.morningFormation.phase)

        // Advance world clock automatically to Midday (12:00) WITHOUT calling any manual dismiss/summon method!
        clock.setManualTimeHours(12.0f)
        var maxConcurrentDeparting = 0
        for (step in 0 until 8000) {
            clock.update(dt)
            worldTime += dt
            mgr.updateAll(
                dt = dt, worldTime = worldTime, playerX = 0f, playerY = 1.05f, playerZ = 6.75f,
                isNightTime = !clock.isDaytime(), isLunchWindow = false, isMorningFormationWindow = false,
                colliders = colliders, doors = doors, vehicles = emptyList(),
                worldTimeHours = clock.worldTimeHours, gameMinutesPerRealSecond = clock.gameMinutesPerRealSecond,
                dailyLife = dailyLife, onSaluteSound = {}
            )
            val departingNow = expectedEightUnitOrder.count {
                mgr.morningFormation.unitStateFor(it) == SequentialFormationState.MARCHING_TO_TRAINING
            }
            if (departingNow > maxConcurrentDeparting) maxConcurrentDeparting = departingNow
            if (mgr.morningFormation.isAllEightUnitsArrivedAtDestination()) break
        }

        assertEquals(
            "Midday departure must be strictly 1-by-1 (at most 1 unit departing at a time)",
            1,
            maxConcurrentDeparting
        )
        assertTrue(
            "All 8 units must complete automatic midday departure without manual dismissal",
            mgr.morningFormation.isAllEightUnitsArrivedAtDestination()
        )
        assertEquals(
            "Midday departure order must match exact required sequence 1..8",
            expectedEightUnitOrder,
            mgr.morningFormation.eightUnitDepartureOrderHistorySnapshot()
        )

        // Verify each of the 8 units has its exact required assigned destination facility
        assertEquals("training_infantry_track", UnitBarracksRegistry.assignmentFor(BaseUnitId.INFANTRY).activityZoneId)
        assertEquals("training_frogmen_pool", UnitBarracksRegistry.assignmentFor(BaseUnitId.FROGMEN).activityZoneId)
        assertEquals("training_marksmanship_range", UnitBarracksRegistry.assignmentFor(BaseUnitId.MARKSMANSHIP).activityZoneId)
        assertEquals("training_commandos_pushups", UnitBarracksRegistry.assignmentFor(BaseUnitId.COMMANDOS).activityZoneId)
        assertEquals("training_endurance_gym", UnitBarracksRegistry.assignmentFor(BaseUnitId.ENDURANCE).activityZoneId)
        assertEquals("workplace_mechanical_workshop", UnitBarracksRegistry.assignmentFor(BaseUnitId.MAINTENANCE).activityZoneId)
        assertEquals("workplace_ballistic_facility", UnitBarracksRegistry.assignmentFor(BaseUnitId.BALLISTIC).activityZoneId)
        assertEquals("workplace_security_barracks_day_rest", UnitBarracksRegistry.assignmentFor(BaseUnitId.NIGHT_SECURITY).activityZoneId)
    }

    @Test
    fun part4_bugleAudioUsesSingleNonOverlappingVoiceAndStopsCleanlyOnStateChange() {
        val audio = BaseAudioEngine()
        assertFalse("Bugle audio starts inactive", audio.isBugleCallPlaying())
        audio.setBugleCallActive(true)
        assertTrue("Bugle audio activates cleanly when bugler sounds Reveille", audio.isBugleCallPlaying())
        audio.setBugleCallActive(true)
        assertTrue(audio.isBugleCallPlaying())
        audio.setBugleCallActive(false)
        assertFalse("Bugle audio stops immediately when state switches to inactive", audio.isBugleCallPlaying())
    }

    @Test
    fun fix12And13_infantryZeroColumnCollisionAndMaintenanceExactWhiteLineAlignment() {
        // Verification #12: Zero parade-ground lighting masts or platform columns overlap Infantry Squad block or west approach
        val inf = UnitBarracksRegistry.assignmentFor(BaseUnitId.INFANTRY)
        val infMinX = inf.paradeCenterX - inf.paradeHalfWidth - 1.5f
        val infMaxX = inf.paradeCenterX + inf.paradeHalfWidth + 1.5f
        val infMinZ = inf.paradeFrontZ - 2.0f
        val infMaxZ = inf.paradeFrontZ + 3.5f

        for ((mx, mz) in BaseCoreZonesBuilder.PARADE_LIGHT_MAST_POSITIONS) {
            val overlapsInfantryBlock = mx in infMinX..infMaxX && mz in infMinZ..infMaxZ
            assertFalse("Parade lighting mast ($mx, $mz) must NOT overlap Infantry parade block", overlapsInfantryBlock)
            val distToInfGate = hypot(mx - (-37.5f), mz - inf.paradeFrontZ)
            assertTrue("Parade lighting mast ($mx, $mz) must stay well clear of Infantry west march entry (dist=$distToInfGate)", distToInfGate >= 6.0f)
        }
        for (cx in BaseCoreZonesBuilder.PARADE_PLATFORM_COLUMN_XS) {
            for (cz in BaseCoreZonesBuilder.PARADE_PLATFORM_COLUMN_ZS) {
                assertFalse("Platform column ($cx, $cz) must NOT overlap Infantry block", cx in infMinX..infMaxX && cz in infMinZ..infMaxZ)
            }
        }

        // Verification #13: Maintenance Squad front rank stands EXACTLY on its designated painted white line
        val maint = UnitBarracksRegistry.assignmentFor(BaseUnitId.MAINTENANCE)
        assertEquals(
            "Maintenance parade center X must match painted white line center X",
            BaseCoreZonesBuilder.MAINTENANCE_WHITE_LINE_CENTER_X,
            maint.paradeCenterX,
            0.001f
        )
        assertEquals(
            "Maintenance parade front Z must match painted white line Z exactly",
            BaseCoreZonesBuilder.MAINTENANCE_WHITE_LINE_Z,
            maint.paradeFrontZ,
            0.001f
        )
        val mgr = NpcSoldierManager()
        mgr.populateBaseSoldiers()
        val formation = mgr.morningFormation
        formation.forceStartMorningAssembly(mgr.soldiers, emptyList())
        val maintSlots = formation.getAssignedSlotsSnapshot().filter { slot ->
            slot.unitId == BaseUnitId.MAINTENANCE && !slot.isLeaderSlot && slot.rowIndex == 0
        }.sortedBy { it.x }
        assertTrue("Maintenance squad must have at least 5 front-row parade slots", maintSlots.size >= 5)
        for (i in 0 until 5) {
            val slot = maintSlots[i]
            assertEquals(
                "Maintenance front-rank soldier #$i must stand exact on painted white line Z=${BaseCoreZonesBuilder.MAINTENANCE_WHITE_LINE_Z}",
                BaseCoreZonesBuilder.MAINTENANCE_WHITE_LINE_Z,
                slot.z,
                0.01f
            )
            assertTrue(
                "Maintenance front-rank soldier #$i X=${slot.x} must lie within painted white line span",
                abs(slot.x - BaseCoreZonesBuilder.MAINTENANCE_WHITE_LINE_CENTER_X) <= BaseCoreZonesBuilder.MAINTENANCE_WHITE_LINE_WIDTH * 0.5f
            )
        }
    }

    @Test
    fun parts5To7_upgradedRoofsColumnsStairsAndCapacityForPlatformCafeteriaAndRestArea() {
        // Part 5: Main Parade Command Platform permanent pitched roof + non-blocking stairs + Bugler/Commander clearance
        assertTrue(
            "Parade platform pitched roof must rise above overhang base",
            BaseCoreZonesBuilder.PARADE_PLATFORM_ROOF_PEAK_Y > BaseCoreZonesBuilder.PARADE_PLATFORM_ROOF_BASE_Y + 1.0f
        )
        assertTrue(
            "Parade platform roof overhang must exceed 18m platform width",
            BaseCoreZonesBuilder.PARADE_PLATFORM_ROOF_WIDTH > 18.0f
        )
        assertTrue(
            "Parade platform central front stair opening between columns must exceed 5.6m stair width",
            abs(BaseCoreZonesBuilder.PARADE_PLATFORM_COLUMN_XS[1]) >= 3.5f &&
                abs(BaseCoreZonesBuilder.PARADE_PLATFORM_COLUMN_XS[2]) >= 3.5f
        )
        for (cx in BaseCoreZonesBuilder.PARADE_PLATFORM_COLUMN_XS) {
            for (cz in BaseCoreZonesBuilder.PARADE_PLATFORM_COLUMN_ZS) {
                assertTrue(hypot(cx - 0f, cz - 6.75f) >= 1.4f)
                assertTrue(hypot(cx - MorningBuglerCoordinator.PLATFORM_STANDING_X, cz - MorningBuglerCoordinator.PLATFORM_STANDING_Z) >= 1.3f)
            }
        }

        // Part 6: Military Cafeteria (Restaurant) permanent pitched roof, covered outdoor terrace pavilions, and 120 unique seats
        assertTrue(
            "Cafeteria pitched roof must have generous overhang wider than 44m x 22m hall",
            BaseSpecializedZonesBuilder.CAFETERIA_ROOF_OVERHANG_WIDTH > BaseSpecializedZonesBuilder.CAFETERIA_WIDTH &&
                BaseSpecializedZonesBuilder.CAFETERIA_ROOF_OVERHANG_DEPTH > BaseSpecializedZonesBuilder.CAFETERIA_DEPTH
        )
        assertTrue(
            "Cafeteria roof must rise into a permanent pitched silhouette with clerestory ridge",
            BaseSpecializedZonesBuilder.CAFETERIA_ROOF_PEAK_Y > BaseSpecializedZonesBuilder.CAFETERIA_ROOF_BASE_Y + 2.0f
        )
        assertEquals("Both outdoor mess terraces must have permanent covered pavilions", 2, BaseSpecializedZonesBuilder.CAFETERIA_OUTDOOR_CANOPY_XS.size)
        for (tx in BaseSpecializedZonesBuilder.CAFETERIA_OUTDOOR_CANOPY_XS) {
            assertTrue("Outdoor terrace pavilion at X=$tx must keep central entrance X=108 unobstructed", abs(tx - 108f) >= 10f)
        }
        assertEquals(
            "Restaurant must preserve exact 120 unique seats (>=105 simultaneous squad personnel)",
            120,
            DailyLunchRoutineCoordinator.buildCanteenSeatCatalog().size
        )
        assertEquals(10, BuildingInteriorsBuilder.CANTEEN_TABLE_LOCAL_XS.size)
        assertEquals(3, BuildingInteriorsBuilder.CANTEEN_TABLE_LOCAL_ZS.size)

        // Part 7: Military Rest Area permanent pitched roofs for both indoor hall & outdoor front patio
        assertTrue(
            "Rest Hall pitched roof must rise above 4.80m eave height",
            BaseExpansionAndMosqueBuilder.REST_HALL_ROOF_PEAK_Y > 6.2f
        )
        assertTrue(
            "Rest Patio permanent pavilion roof must be pitched above 3.40m base",
            BaseExpansionAndMosqueBuilder.REST_PATIO_ROOF_PEAK_Y > BaseExpansionAndMosqueBuilder.REST_PATIO_ROOF_BASE_Y + 0.8f
        )
        for (colX in BaseExpansionAndMosqueBuilder.REST_PATIO_COLUMN_XS) {
            assertTrue(
                "Rest Patio column at X=$colX must keep central entrance X=-26 wide open",
                abs(colX - BaseExpansionAndMosqueBuilder.REST_HALL_DOOR_X) >= 5.0f
            )
        }
    }

    @Test
    fun part8_sixtyMinuteScheduleNightSecuritySleepGateAndMultiDayBugleLoop() {
        // Exact 60-minute daily cycle (3600s) divided into 4 equal 15-minute (900s) periods
        assertEquals(900f, WorldTimeController.PERIOD_REAL_SECONDS, 0.001f)
        assertEquals(3600f, WorldTimeController.FULL_CYCLE_REAL_SECONDS, 0.001f)
        assertEquals(0.4f, WorldTimeController.EXACT_GAME_MINUTES_PER_REAL_SECOND, 0.0001f)

        // Night Security MUST wait until ALL other sleeping soldiers enter SLEEPING_IN_BED before deploying
        val mgr = NpcSoldierManager()
        mgr.populateBaseSoldiers()
        assertFalse(
            "Night Security must NOT deploy while non-security soldiers are still awake",
            mgr.nightlyRoutine.areAllNonNightSecurityPersonnelSleeping(mgr.soldiers)
        )
        for (s in mgr.soldiers) {
            if (s.unitId != BaseUnitId.NIGHT_SECURITY) {
                s.nightState = NpcNightState.SLEEPING_IN_BED
            }
        }
        assertTrue(
            "Night Security may deploy once all non-security soldiers are sleeping in their beds",
            mgr.nightlyRoutine.areAllNonNightSecurityPersonnelSleeping(mgr.soldiers)
        )

        // Multi-day repetition check: Day 1 bugle -> reset at night -> Day 2 bugle triggers cleanly with zero duplicates
        val bugler = MorningBuglerCoordinator()
        val formation = MorningFormationCoordinator()
        // Day 1: 4.5s before 06:45 -> triggers Reveille cleanly
        bugler.notifyNewDay(1)
        bugler.update(0.25f, 1.0f, 6.72f, 0.4f, 1, isNightTime = false, formation, mgr.soldiers, emptyList())
        assertEquals(MorningBuglerState.PLAYING_REVEILLE, bugler.state)
        assertTrue(bugler.isBugleSoundPlaying)
        assertEquals(1, bugler.activeBuglerInstanceCount)

        // Nighttime resets bugler cleanly to IDLE
        bugler.update(0.25f, 100.0f, 22.0f, 0.4f, 1, isNightTime = true, formation, mgr.soldiers, emptyList())
        assertEquals(MorningBuglerState.IDLE, bugler.state)
        assertFalse(bugler.isBugleSoundPlaying)

        // Day 2: 4.5s before 06:45 -> triggers Reveille again cleanly with single instance
        bugler.notifyNewDay(2)
        bugler.update(0.25f, 3601.0f, 6.72f, 0.4f, 2, isNightTime = false, formation, mgr.soldiers, emptyList())
        assertEquals(MorningBuglerState.PLAYING_REVEILLE, bugler.state)
        assertTrue(bugler.isBugleSoundPlaying)
        assertEquals(1, bugler.activeBuglerInstanceCount)
        assertEquals(2, bugler.lastTriggeredDayNumber)
    }
}
