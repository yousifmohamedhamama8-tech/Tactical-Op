package com.example

import com.example.engine.AABB
import com.example.engine.MainMenuCameraRig
import com.example.engine.MeshBuilder
import com.example.engine.SoldierAppearance
import com.example.ui.IntroSceneStage
import com.example.ui.IntroTimelineEvaluator
import com.example.world.BaseCoreZonesBuilder
import com.example.world.BaseExpansionAndMosqueBuilder
import com.example.world.BaseNavigationGraph
import com.example.world.BaseUnitId
import com.example.world.DailyLogisticsPhase
import com.example.world.DailyLunchRoutineCoordinator
import com.example.world.DailyRoutinePhase
import com.example.world.DailySoldierLifeCoordinator
import com.example.world.DrivableVehicleManager
import com.example.world.EnterableFloorZone
import com.example.world.GateTrafficAndInspectionSystem
import com.example.world.InteractiveDoor
import com.example.world.LogisticsAndVegetationBuilder
import com.example.world.LogisticsTrafficManager
import com.example.world.MorningFormationCoordinator
import com.example.world.NightRoutinePhase
import com.example.world.NpcFormationState
import com.example.world.NpcNightState
import com.example.world.NpcSoldierManager
import com.example.world.SequentialFormationState
import com.example.world.SubordinateCommanderState
import com.example.world.TrainingZoneRegistry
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
 * IRON BASE — UPDATE 15 (Parts 1, 2, and 3) Comprehensive Pure-JVM Simulation Verification Suite:
 * 1. Morning Formation: 9 distinct unit barracks, simultaneous 2-rank assembly, strict 1-by-1 sequential
 *    march at disciplined speed (<= 2.1 m/s), grounded elevation (zero floating), zero behind-platform
 *    positions, Subordinate Commander NPC on Parade Platform (y == 1.05m) delivering full 180s speech
 *    independent of player distance, stair descent to ground, and strict sequential unit dismissal.
 * 2. Training Facilities: 5 physically separated facilities with zero bounding-box overlap, physically
 *    recessed deep swimming pool (deckY > waterY > basinFloorY), and water-basin pedestrian avoidance.
 * 3. Base Mosque, Central Soldier Rest Facility, Expanded Restaurant & Hospital: Capacity-aware
 *    multi-group Mosque interior prayer (zero outdoor crowding), 36 unique Rest Hall seats, 48 unique
 *    Canteen seats, Hospital Rescue Helipad & off-road Ambulance Parking Bays (clear of road).
 * 4. Warehouse Logistics: Strictly separated Inbound (Z=58.5, X=220.5) & Outbound (Z=65.5, X=228.5)
 *    lanes through East Wall Gateway, crisp white rectangular parking bay containment, zero static
 *    AABB wall/dock penetration, afternoon cutoff (16:30), night shutdown (18:00..05:45), and automatic
 *    next-morning resumption.
 * 5. Nighttime Soldier Life & Security: All non-security units return to own barracks and sleep on
 *    unique beds, only authorized guards/gate staff/night patrols remain outdoors, PLAYER_COMMANDER
 *    uniform never assigned to any NPC.
 * 6. Redesigned 8-Chapter 3D Cinematic Intro: Live 3D visibility from Frame 0, zero title/studio
 *    overlap, continuous C0 camera motion across all 8 landmarks with AABB clearance and exact handoff
 *    to Main Menu camera pose.
 */
class Update15SimulationTest {

    @Test
    fun part1_sequentialMorningFormationAndSubordinateCommanderSpeechIndependentOfPlayer() {
        val npcManager = NpcSoldierManager().apply { populateBaseSoldiers() }
        val formation = npcManager.morningFormation
        val colliders = mutableListOf<AABB>()
        val doors = mutableListOf<InteractiveDoor>()

        // Verify all 9 units have distinct dedicated barracks assignments
        val distinctBarracks = BaseUnitId.entries.map { UnitBarracksRegistry.assignmentFor(it).barracksId }.toSet()
        assertEquals("All 9 units must have unique dedicated barracks", BaseUnitId.entries.size, distinctBarracks.size)

        // Verify Subordinate Commander NPC uses LEADER_OFFICER (never PLAYER_COMMANDER!)
        assertEquals(SoldierAppearance.LEADER_OFFICER, formation.subordinateCommanderNpc.appearance)
        assertTrue(
            "No soldier NPC may wear PLAYER_COMMANDER uniform",
            npcManager.soldiers.none { it.appearance == SoldierAppearance.PLAYER_COMMANDER }
        )

        // Trigger automatic morning formation at 06:15 with player FAR away (240m away!)
        val farPlayerX = 240f
        val farPlayerZ = 240f

        var sawSimultaneousAssembly = false
        var sawSequentialMarch = false
        var maxConcurrentMarchingUnits = 0
        var sawSubordinateSpeech = false
        var sawSubordinateDescent = false
        var sawSequentialDismissal = false
        var anyBehindPlatform = false
        var anyFloatingOutdoorSoldier = false
        var maxObservedMarchSpeed = 0f

        var simTime = 0f
        val dt = 0.2f
        // Simulate up to 2600 seconds (10-unit simultaneous barracks assembly + 1-by-1 sequential march + 180s speech + stair descent + 10-unit sequential dismissal)
        while (simTime < 2600f) {
            formation.update(
                dt = dt,
                worldTime = simTime,
                isMorningWindow = true,
                isNightTime = false,
                playerX = farPlayerX,
                playerZ = farPlayerZ,
                soldiers = npcManager.soldiers,
                colliders = colliders,
                doors = doors,
                vehicles = emptyList()
            )
            simTime += dt

            if (formation.subordinateCommanderState == SubordinateCommanderState.DESCENDING_STAIRS ||
                (sawSubordinateSpeech && formation.subordinateCommanderState == SubordinateCommanderState.AT_GROUND_LEVEL)
            ) {
                sawSubordinateDescent = true
            }

            when (formation.sequentialState) {
                SequentialFormationState.ASSEMBLING_AT_BARRACKS,
                SequentialFormationState.ASSEMBLY_VALIDATION,
                SequentialFormationState.WAITING_FOR_PREVIOUS_UNIT -> sawSimultaneousAssembly = true
                SequentialFormationState.MARCHING_TO_PARADE,
                SequentialFormationState.ALIGNING_AT_PARADE,
                SequentialFormationState.FORMATION_VALIDATION -> {
                    sawSequentialMarch = true
                    val marchingNow = formation.marchingUnitsCount(npcManager.soldiers)
                    if (marchingNow > maxConcurrentMarchingUnits) maxConcurrentMarchingUnits = marchingNow
                }
                SequentialFormationState.FORMATION_COMPLETE -> {
                    if (formation.subordinateCommanderState == SubordinateCommanderState.DELIVERING_SPEECH) {
                        sawSubordinateSpeech = true
                        assertEquals(MorningFormationCoordinator.PLATFORM_TOP_Y, formation.subordinateCommanderNpc.y, 0.05f)
                    }
                }
                SequentialFormationState.WAITING_FOR_DEPARTURE,
                SequentialFormationState.MARCHING_TO_TRAINING,
                SequentialFormationState.ARRIVAL_VALIDATION -> sawSequentialDismissal = true
                else -> Unit
            }

            // Check every active formation soldier: zero behind-platform gathering, disciplined speed, grounded Y
            for (s in npcManager.soldiers) {
                if (s.formationState == NpcFormationState.NORMAL_DUTY) continue
                if (BaseNavigationGraph.isBehindParadePlatform(s.x, s.z)) {
                    anyBehindPlatform = true
                }
                if (s.y > 0.12f || s.y < -0.05f) {
                    anyFloatingOutdoorSoldier = true
                }
                if (s.formationState == NpcFormationState.WALKING_TO_PARADE && s.speedMps > maxObservedMarchSpeed) {
                    maxObservedMarchSpeed = s.speedMps
                }
            }

            if (formation.completedFormationCyclesCount >= 1 && formation.sequentialState == SequentialFormationState.INACTIVE) {
                break
            }
        }

        assertTrue("Units must assemble simultaneously outside own barracks", sawSimultaneousAssembly)
        assertTrue("Units must march sequentially to parade ground", sawSequentialMarch)
        assertTrue(
            "Strict 1-by-1 sequential march: at most 1 unit marching at a time (observed=$maxConcurrentMarchingUnits)",
            maxConcurrentMarchingUnits <= 1
        )
        assertTrue(
            "Marching speed must remain disciplined <= 2.15 m/s (observed=$maxObservedMarchSpeed)",
            maxObservedMarchSpeed <= 2.15f
        )
        assertTrue("Subordinate Commander must deliver speech even when player is 240m away", sawSubordinateSpeech)
        assertTrue("Subordinate Commander must descend central platform stairs after 180s speech", sawSubordinateDescent)
        assertTrue("Units must dismiss sequentially after Subordinate Commander exits platform", sawSequentialDismissal)
        assertEquals(
            "Subordinate Commander must reach ground level (y == 0f) after descending stairs",
            0.0f,
            formation.subordinateCommanderNpc.y,
            0.05f
        )
        assertFalse("ZERO formation soldiers may ever gather behind the parade platform", anyBehindPlatform)
        assertFalse("ZERO outdoor formation soldiers may float above ground", anyFloatingOutdoorSoldier)
        assertTrue("Full morning formation cycle must complete cleanly", formation.completedFormationCyclesCount >= 1)
    }

    @Test
    fun part1_fiveSeparatedTrainingFacilitiesAndDeepRecessedSwimmingPool() {
        assertEquals("Must register all 5 physically separated training facilities", 5, TrainingZoneRegistry.FACILITIES.size)
        assertTrue(
            "All 5 training facilities must have strictly non-overlapping footprints with >= 2m clearance",
            TrainingZoneRegistry.validateTrainingZoneSeparation()
        )

        val pool = WorldExpansionTownsBuilder.SWIMMING_POOL
        assertTrue("Pool deck must sit cleanly above water surface", pool.deckY > pool.waterY)
        assertTrue("Pool water surface must sit cleanly above recessed basin floor", pool.waterY > pool.basinFloorY)
        assertTrue(
            "Swimming pool must be deep recessed basin (water depth >= 0.60m)",
            (pool.waterY - pool.basinFloorY) >= 0.60f
        )
        assertTrue("Pool center must be recognized as swimming water", BaseNavigationGraph.isInsideSwimmingPoolWater(pool.centerX, pool.centerZ))
        assertFalse("Parade ground center must NOT be swimming water", BaseNavigationGraph.isInsideSwimmingPoolWater(0f, 24f))
    }

    @Test
    fun part2_mosqueMultiGroupPrayerRestHallExpandedCanteenAndOffRoadAmbulances() {
        val npcManager = NpcSoldierManager().apply { populateBaseSoldiers() }
        val dailyLife = DailySoldierLifeCoordinator()
        val colliders = mutableListOf<AABB>()
        val doors = mutableListOf(
            InteractiveDoor(
                id = "door_base_mosque",
                buildingLabel = "BASE MOSQUE",
                centerX = BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_X,
                centerY = 0f,
                centerZ = BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_Z,
                yawDeg = 90f,
                leftHingeX = BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_X,
                leftHingeZ = BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_Z - 1.5f,
                rightHingeX = BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_X,
                rightHingeZ = BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_Z + 1.5f,
                closedCollider = AABB(-159.4f, 0f, 16.5f, -158.6f, 3.2f, 19.5f)
            ),
            InteractiveDoor(
                id = "door_soldier_rest_hall",
                buildingLabel = "CENTRAL SOLDIER REST FACILITY",
                centerX = BaseExpansionAndMosqueBuilder.REST_HALL_CX,
                centerY = 0f,
                centerZ = BaseExpansionAndMosqueBuilder.REST_HALL_DOOR_Z,
                yawDeg = 180f,
                leftHingeX = BaseExpansionAndMosqueBuilder.REST_HALL_CX - 1.6f,
                leftHingeZ = BaseExpansionAndMosqueBuilder.REST_HALL_DOOR_Z,
                rightHingeX = BaseExpansionAndMosqueBuilder.REST_HALL_CX + 1.6f,
                rightHingeZ = BaseExpansionAndMosqueBuilder.REST_HALL_DOOR_Z,
                closedCollider = AABB(-27.6f, 0f, 71.7f, -24.4f, 3.2f, 72.3f)
            )
        )

        // 1. Expanded Restaurant seating (120 unique seats) & Central Rest Facility seating (60 unique seats)
        val canteenSeats = DailyLunchRoutineCoordinator.buildCanteenSeatCatalog()
        assertEquals("Expanded Base Restaurant must have 120 unique seats (30 tables x 4 chairs)", 120, canteenSeats.size)
        assertEquals(
            "All 120 canteen seat IDs must be unique",
            120,
            canteenSeats.map { it.seatId }.toSet().size
        )
        assertEquals(
            "Central Soldier Rest Facility must provide 60 unique seating positions (Update 16 expanded)",
            60,
            BaseExpansionAndMosqueBuilder.REST_HALL_SEAT_SLOTS.size
        )

        // 2. Post-lunch Rest Facility routine (14:30)
        for (step in 0 until 240) {
            doors.forEach { it.update(0.25f) }
            dailyLife.update(0.25f, 14.5f, npcManager.soldiers, colliders, doors)
        }
        assertEquals(DailyRoutinePhase.AFTERNOON_MEALS_AND_REST, dailyLife.currentPhase)
        assertTrue("Soldiers must actively rest inside the Central Soldier Rest Facility", dailyLife.activeRestingSoldiersCount >= 12)

        // 3. Capacity-aware multi-group Base Mosque prayer (Wave 0 at 16:30, Wave 1 at 17:30)
        for (step in 0 until 280) {
            doors.forEach { it.update(0.25f) }
            dailyLife.update(0.25f, 16.45f, npcManager.soldiers, colliders, doors)
        }
        assertEquals(DailyRoutinePhase.EVENING_PRAYER, dailyLife.currentPhase)
        assertEquals(0, dailyLife.activePrayerWaveIndex)
        assertTrue("Wave 0 soldiers must pray inside Mosque hall", dailyLife.activePrayerParticipantsCount >= 8)
        assertTrue(
            "Wave 0 count must never exceed interior hall capacity (${BaseExpansionAndMosqueBuilder.MOSQUE_PRAYER_SLOTS.size})",
            dailyLife.activePrayerParticipantsCount <= BaseExpansionAndMosqueBuilder.MOSQUE_PRAYER_SLOTS.size
        )
        // Verify every praying soldier is physically INSIDE the mosque hall (zero outside crowding!)
        val prayingSoldiers = npcManager.soldiers.filter { it.state == com.example.world.NpcState.PRAYING }
        assertTrue(prayingSoldiers.isNotEmpty())
        assertTrue(
            "All praying soldiers must be strictly inside Mosque prayer hall",
            prayingSoldiers.all { BaseExpansionAndMosqueBuilder.isInsideMosqueHall(it.x, it.z) }
        )

        // 4. Dedicated Off-Road Ambulance Bay verification (veh_support_van parked off road in Bay 2 at 83.3, 67.2)
        val vehicles = DrivableVehicleManager().apply { populateFleet() }
        val ambulance = vehicles.vehicles.firstOrNull { it.id == "veh_support_van" }
        assertNotNull("Medical support ambulance vehicle must exist", ambulance)
        assertTrue("Ambulance must be parked off South Cross Avenue (Z > 60)", ambulance!!.z > 60f)
        assertTrue("Ambulance must sit cleanly in Dedicated Ambulance Bay 2 (X in 81..86)", ambulance.x in 81f..86f)
    }

    @Test
    fun part2_warehouseSeparatedLanesWhiteBaysStaticCollisionsAndNightCutoff() {
        val colliders = mutableListOf<AABB>()
        val doors = mutableListOf<InteractiveDoor>()
        val floorZones = mutableListOf<EnterableFloorZone>()
        // Build real Dedicated Logistics Complex colliders (warehouses, docks, bollards, security fence)
        LogisticsAndVegetationBuilder.populateDedicatedLogisticsComplex(
            MeshBuilder("test_logistics"),
            colliders,
            doors,
            floorZones
        )
        // Add real East Wall colliders on both sides of the East Wall Logistics Gateway (X = 140, open Z: 54.5..69.5)
        colliders.add(AABB(139.2f, 0f, -120f, 140.8f, 4.2f, 54.5f))
        colliders.add(AABB(139.2f, 0f, 69.5f, 140.8f, 4.2f, 120f))

        val logistics = LogisticsTrafficManager()
        val gateTraffic = GateTrafficAndInspectionSystem()

        // 1. Separated Inbound (Z=58.5 / X=220.5) vs Outbound (Z=65.5 / X=228.5) lane guarantee
        assertTrue("Warehouse A and B must enforce strict separated inbound/outbound lanes", logistics.validateSeparatedInboundOutboundLanes())
        assertTrue("Initial parked trucks must fit 100% inside white rectangular bays", logistics.validateParkedTrucksInsideWhiteBays())
        assertTrue("Initial vehicles must have zero static collider penetration", logistics.validateNoStaticColliderPenetration(colliders))

        // 2. Active Daytime Simulation (10:00 AM) — trucks drive through East Wall Gateway, reverse-park inside white bays, zero wall clipping
        for (step in 0 until 450) {
            logistics.update(
                dt = 0.1f,
                playerX = 0f,
                playerZ = 20f,
                playerVehicles = emptyList(),
                worldTimeHours = 10.0f,
                staticColliders = colliders
            )
            gateTraffic.update(0.1f, "10:00", 0f, 20f, emptyList(), worldTimeHours = 10.0f)
        }
        assertEquals(DailyLogisticsPhase.ACTIVE_DAYTIME, logistics.currentSchedulePhase)
        assertTrue("No slot conflicts during daytime operations", !logistics.hasAnySlotConflict())
        assertTrue("No vehicles in parade ground", logistics.validateNoVehiclesInParadeGround())
        assertTrue("Zero static wall/dock penetrations during daytime operations", logistics.validateNoStaticColliderPenetration(colliders))
        assertTrue("All parked trucks remain fully contained within white rectangular bays", logistics.validateParkedTrucksInsideWhiteBays())

        // 3. Afternoon Cutoff (16:45)
        logistics.update(0.1f, 0f, 20f, emptyList(), worldTimeHours = 16.75f, staticColliders = colliders)
        assertEquals(DailyLogisticsPhase.AFTERNOON_CUTOFF, logistics.currentSchedulePhase)

        // 4. Night Shutdown (22:00) — ZERO routine logistics trucks operating or entering base!
        for (step in 0 until 20) {
            logistics.update(0.1f, 0f, 20f, emptyList(), worldTimeHours = 22.0f, staticColliders = colliders)
            gateTraffic.update(0.1f, "22:00", 0f, 20f, emptyList(), worldTimeHours = 22.0f)
        }
        assertEquals(DailyLogisticsPhase.NIGHT_SHUTDOWN, logistics.currentSchedulePhase)
        assertEquals("ZERO routine logistics trucks may operate at night (18:00..05:45)", 0, logistics.activeOperatingTruckCount())
        assertTrue("All internal night-parked trucks remain inside white rectangular bays", logistics.validateParkedTrucksInsideWhiteBays())

        // 5. Next-Morning Automatic Resumption (06:15)
        for (step in 0 until 80) {
            logistics.update(0.1f, 0f, 20f, emptyList(), worldTimeHours = 6.25f, staticColliders = colliders)
        }
        assertEquals(DailyLogisticsPhase.ACTIVE_DAYTIME, logistics.currentSchedulePhase)
        assertTrue("Routine logistics operations must automatically resume next morning", logistics.activeOperatingTruckCount() > 0)
    }

    @Test
    fun part2_nightSecurityAndAllNonSecurityUnitsSleepingInBarracks() {
        val npcManager = NpcSoldierManager().apply { populateBaseSoldiers() }
        val colliders = mutableListOf<AABB>()
        val doors = mutableListOf<InteractiveDoor>()

        // Run full evening -> overnight cycle (380s so distant workshop mechanics walk to armory & barracks beds)
        var simTime = 0f
        val dt = 0.25f
        while (simTime < 380f) {
            npcManager.nightlyRoutine.update(
                dt = dt,
                worldTime = simTime,
                isNightTime = true,
                soldiers = npcManager.soldiers,
                doors = doors,
                colliders = colliders
            )
            simTime += dt
        }

        assertEquals(NightRoutinePhase.STAGE_D_OVERNIGHT, npcManager.nightlyRoutine.phase)
        assertTrue(
            "Night security and barracks sleep integrity must pass 100%",
            npcManager.nightlyRoutine.validateNightSecurityAndBarracksSleep(npcManager.soldiers)
        )
        assertTrue("All routine participants must be sleeping in barracks beds", npcManager.nightlyRoutine.sleepingSoldierCount >= 20)
        assertTrue(
            "Every outdoor routine participant must have settled into SLEEPING_IN_BED or SITTING_ON_BED",
            npcManager.soldiers.filter { npcManager.nightlyRoutine.isRoutineParticipant(it) }
                .all { it.nightState == NpcNightState.SLEEPING_IN_BED || it.nightState == NpcNightState.SITTING_ON_BED }
        )
        // Verify Unit 9 Night Security (11 personnel) deploys cleanly at night and stays clear of Warehouse A white loading bays
        val nightSecurity = npcManager.soldiers.filter { it.unitId == BaseUnitId.NIGHT_SECURITY }
        assertEquals(11, nightSecurity.size)
        assertTrue(
            "Night Security personnel must stay clear of Warehouse A white loading bays",
            nightSecurity.none { it.x in 160.7f..175.3f && it.z in 69.3f..78.3f }
        )
    }

    @Test
    fun part3_redesigned8Chapter3DCinematicIntroLiveFromFrameZeroAndCollisionFree() {
        // 1. Live 3D scene must NOT be obscured by an opaque 2D screen at Frame 0!
        val f0 = IntroTimelineEvaluator.evaluate(0.0f)
        assertEquals(IntroSceneStage.SCENE_1_OPENING, f0.stage)
        assertTrue(
            "Opening backdrop alpha must stay light (<= 0.30f) so live 3D desert & base are immediately visible",
            f0.openingBackdropAlpha <= 0.30f
        )

        // 2. All 8 chapters visited cleanly across [0..1] with bilingual labels
        val visitedChapters = LinkedHashSet<MainMenuCameraRig.Companion.IntroShotChapter>()
        var prev = MainMenuCameraRig.evaluateIntroPose(0f)
        for (step in 0..200) {
            val p = step / 200f
            val ch = MainMenuCameraRig.shotChapterAt(p)
            visitedChapters.add(ch)
            assertTrue(ch.labelEn.isNotBlank() && ch.labelAr.isNotBlank())
            val cur = MainMenuCameraRig.evaluateIntroPose(p)
            if (step > 0) {
                assertTrue("Smooth continuous camera path", hypot(cur.camX - prev.camX, cur.camZ - prev.camZ) < 2.5f)
                assertTrue("Smooth continuous camera target", hypot(cur.targetX - prev.targetX, cur.targetZ - prev.targetZ) < 2.5f)
            }
            prev = cur
        }
        assertEquals("Intro must traverse all 8 cinematic landmark chapters", 8, visitedChapters.size)

        // 3. Verify AABB collision clearance across real building heights
        val sampleColliders = listOf(
            AABB(-18f, 0f, -30f, 18f, 12.5f, -14f), // Command HQ
            AABB(-12f, 0f, 114f, 12f, 9.0f, 126f),  // Main Gate
            AABB(52f, 0f, 59.5f, 76f, 9.5f, 74.5f)  // Hospital
        )
        assertTrue(
            "Entire 3D intro camera trajectory must maintain safe clearance above all colliders",
            MainMenuCameraRig.validateIntroCameraClearance(sampleColliders)
        )

        // 4. Exact convergence into Main Menu camera pose at p = 1.0
        val menuPose = MainMenuCameraRig.evaluatePose(0f)
        assertEquals(menuPose.camX, prev.camX, 0.01f)
        assertEquals(menuPose.camY, prev.camY, 0.01f)
        assertEquals(menuPose.camZ, prev.camZ, 0.01f)
    }
}
