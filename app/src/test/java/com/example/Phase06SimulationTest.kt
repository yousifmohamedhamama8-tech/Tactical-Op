package com.example

import com.example.engine.AABB
import com.example.engine.LaunchSimPhase
import com.example.engine.TimeControlSettings
import com.example.engine.TimeOfDay
import com.example.engine.TpsController
import com.example.engine.WorldTimeController
import com.example.engine.WorldTimePeriod
import com.example.ui.AppLanguage
import com.example.ui.LocalizedStrings
import com.example.world.BaseNavigationGraph
import com.example.world.DrivableVehicleManager
import com.example.world.InteractiveDoor
import com.example.world.InteractiveStation
import com.example.world.LunchRoutinePhase
import com.example.world.NightRoutinePhase
import com.example.world.NpcLunchState
import com.example.world.NpcRole
import com.example.world.NpcSoldierManager
import com.example.world.StationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

/**
 * Pure JVM unit tests verifying all critical Phase 06 simulation systems:
 * 1. Continuous 24-hour Day-Night Cycle (auto advance, wrap/day increment, pause/resume, manual hour, lighting bounds)
 * 2. Stationary Cylinder + Hinged Cover Opening + Separate Fictional Missile Emergence & Ascent
 * 3. Global Wall-Safe NPC Navigation & Closed-Door Enforcement (zero wall/door clipping)
 * 4. Automatic Daily Noon Lunch Routine (road navigation, serving line, 32 unique 1-to-1 chairs, return to post)
 * 5. Expanded Working Military Kitchen (6 staff) & Military Hospital (5 staff + 4 patients) living crews
 * 6. Complete English & Arabic Phase 06 localization parity
 */
class Phase06SimulationTest {

    @Test
    fun continuousWorldTimeControllerAdvancesWrapsPausesAndSamplesLightingSmoothly() {
        val clock = WorldTimeController(initialHours = 7.5f, initialDay = 1, initialAuto = true, initialPaused = false)
        assertEquals(WorldTimePeriod.MORNING, clock.currentPeriod())
        assertEquals("07:30", clock.formattedClock24())
        assertFalse(WorldTimeController.isLunchWindow(clock.worldTimeHours))
        assertFalse(WorldTimeController.isNightRoutineWindow(clock.worldTimeHours))

        // Auto progression advances smoothly
        val before = clock.worldTimeHours
        clock.update(10f)
        assertTrue("Auto mode must advance world time", clock.worldTimeHours > before)

        // Pause freezes time progression
        clock.isPaused = true
        val pausedAt = clock.worldTimeHours
        clock.update(15f)
        assertEquals("Paused clock must not advance", pausedAt, clock.worldTimeHours, 0.0001f)

        // Resume & wrap past 24:00 increments day counter cleanly (0.8 game min/sec -> 20s = +16 game min)
        clock.isPaused = false
        clock.setManualTimeHours(23.8f)
        assertTrue(WorldTimeController.isNightRoutineWindow(clock.worldTimeHours))
        clock.update(20f) // +16 in-game minutes -> past midnight
        assertEquals("Midnight wrap must increment worldDayNumber", 2, clock.worldDayNumber)
        assertTrue("Wrapped hour must stay in [0, 24)", clock.worldTimeHours in 0f..1.5f)

        // Noon Lunch Routine window triggers cleanly around 11:45 - 13:30
        clock.selectPreset(TimeOfDay.MIDDAY)
        assertTrue("Midday preset must fall inside Noon Lunch Routine window", WorldTimeController.isLunchWindow(clock.worldTimeHours))
        assertEquals(WorldTimePeriod.NOON, clock.currentPeriod())

        // Verify continuous lighting sample bounds across every hour 0..23
        for (h in 0..23) {
            val sample = WorldTimeController.evaluateLighting(h.toFloat())
            assertTrue("Sun dir must be normalized at hour $h", hypot(sample.sunDir[0].toDouble(), sample.sunDir[2].toDouble()) <= 1.05)
            assertTrue("Sun dir Y must stay above horizon (no inverted shadows) at hour $h", sample.sunDir[1] > 0.1f)
            assertTrue("nightFactor must remain in [0,1] at hour $h", sample.nightFactor in 0f..1f)
            assertTrue("sunIntensity must stay positive at hour $h", sample.sunIntensity > 0f)
        }

        // Settings round-trip
        val saved = TimeControlSettings(autoProgressionEnabled = false, isPaused = true, worldTimeHours = 17.75f, worldDayNumber = 4)
        clock.applySettings(saved)
        assertEquals(saved, clock.snapshotSettings())
    }

    @Test
    fun cinematicLaunchKeepsCylinderStationaryOpensCoverAndLaunchesSeparateMissile() {
        val controller = TpsController()
        val vehicleManager = DrivableVehicleManager().apply { populateFleet() }
        val npcManager = NpcSoldierManager().apply { populateBaseSoldiers() }
        val missileStation = InteractiveStation(
            id = "missile_console_1",
            label = "MISSILE COMMAND CONSOLE",
            stationType = StationType.MISSILE_CONTROL_CONSOLE,
            interactX = controller.playerX,
            interactY = 0f,
            interactZ = controller.playerZ,
            seatX = controller.playerX,
            seatY = 0f,
            seatZ = controller.playerZ,
            seatYawDeg = 0f,
            buildingId = "missile_cmd"
        )
        val stations = listOf(missileStation)

        controller.update(0.05f, 0.05f, emptyList(), emptyList(), emptyList(), stations, vehicleManager, npcManager, null)
        controller.triggerContextInteraction()
        controller.update(0.05f, 0.10f, emptyList(), emptyList(), emptyList(), stations, vehicleManager, npcManager, null)
        assertNotNull(controller.activeStation)

        controller.triggerArmLaunch()
        controller.update(0.05f, 0.15f, emptyList(), emptyList(), emptyList(), stations, vehicleManager, npcManager, null)
        controller.triggerStartLaunchSim()

        val observedPhases = mutableSetOf<LaunchSimPhase>()
        var maxCoverDeg = 0f
        var maxEmergenceY = 0f
        var maxRocketY = 0f
        var worldTime = 0.15f
        val dt = 0.05f

        for (step in 0 until 620) {
            worldTime += dt
            controller.update(dt, worldTime, emptyList(), emptyList(), emptyList(), stations, vehicleManager, npcManager, null)
            observedPhases.add(controller.launchPhase)

            if (controller.launchCoverOpenDeg > maxCoverDeg) maxCoverDeg = controller.launchCoverOpenDeg
            if (controller.launchMissileEmergenceY > maxEmergenceY) maxEmergenceY = controller.launchMissileEmergenceY
            if (controller.launchRocketY > maxRocketY) maxRocketY = controller.launchRocketY

            // Once cylinder is vertical (COVER_OPENING / MISSILE_EMERGING / SEPARATE_PAUSE / ASCENT),
            // cylinder elevation MUST stay locked at 90° on the vehicle — never flying off!
            if (controller.launchPhase == LaunchSimPhase.COVER_OPENING ||
                controller.launchPhase == LaunchSimPhase.MISSILE_EMERGING ||
                controller.launchPhase == LaunchSimPhase.SEPARATE_PAUSE ||
                controller.launchPhase == LaunchSimPhase.ASCENT
            ) {
                assertEquals(
                    "Cylinder must remain stationary at 90° attached to Pad 01 vehicle during ${controller.launchPhase}",
                    90f,
                    controller.launchCradleElevDeg,
                    0.05f
                )
            }
            if (controller.launchPhase == LaunchSimPhase.ASCENT) {
                assertTrue("Cover must remain open during ascent", controller.launchCoverOpenDeg >= 100f)
                assertTrue("Separate missile must be visible during ascent", controller.isMissileVisibleInCanister)
            }
        }

        assertTrue("Must transition through VEHICLE_PRESENT", LaunchSimPhase.VEHICLE_PRESENT in observedPhases)
        assertTrue("Must transition through COVER_OPENING", LaunchSimPhase.COVER_OPENING in observedPhases)
        assertTrue("Must transition through MISSILE_EMERGING", LaunchSimPhase.MISSILE_EMERGING in observedPhases)
        assertTrue("Must transition through SEPARATE_PAUSE", LaunchSimPhase.SEPARATE_PAUSE in observedPhases)
        assertTrue("Must transition through ASCENT", LaunchSimPhase.ASCENT in observedPhases)
        assertTrue("Hinged cylinder cover must open >= 105° (was $maxCoverDeg)", maxCoverDeg >= 105f)
        assertTrue("Separate missile must emerge out of cylinder tube (was $maxEmergenceY)", maxEmergenceY >= 12.5f)
        assertTrue("Separate missile must ascend skyward (was $maxRocketY)", maxRocketY >= 40f)
    }

    @Test
    fun globalNavigationGraphRoutesAlongRoadsAndClosedDoorBlocksPassageUntilOpen() {
        // Road route from Training Area (-86, 74) to Canteen Entrance (102, 56.8)
        val route = BaseNavigationGraph.computeRoadRoute(-86f, 74f, 102f, 56.8f)
        assertTrue("Route across base must produce multiple road waypoints", route.size >= 4)
        for ((x, z) in route) {
            assertFalse("Waypoint X must be finite", x.isNaN())
            assertFalse("Waypoint Z must be finite", z.isNaN())
        }

        // Solid wall collider blocks NPC walking straight into it
        val npcManager = NpcSoldierManager().apply { populateBaseSoldiers() }
        val walker = npcManager.soldiers.first()
        walker.x = 0f
        walker.y = 0f
        walker.z = 0f
        val solidWall = AABB(-2f, 0f, 1.0f, 2f, 3.5f, 2.0f)

        for (i in 0 until 40) {
            BaseNavigationGraph.moveNpcWithFullCollision(
                npc = walker,
                tx = 0f,
                tz = 5f,
                dt = 0.05f,
                speed = 2.0f,
                soldiers = emptyList(),
                colliders = listOf(solidWall),
                doors = emptyList(),
                vehicles = emptyList()
            )
        }
        assertTrue("Solid wall must prevent NPC from clipping through Z=1.0 (walker.z=${walker.z})", walker.z < 1.05f)

        // Closed InteractiveDoor triggers open and blocks until openFraction >= 0.55f
        val doorCollider = AABB(-1f, 0f, 1.0f, 1f, 2.4f, 1.3f)
        val closedDoor = InteractiveDoor("test_door", "CANTEEN", 0f, 0f, 1.15f, 0f, -1f, 1.15f, 1f, 1.15f, doorCollider)
        walker.x = 0f; walker.z = 0.2f
        assertFalse(closedDoor.isOpen)
        val canPassClosed = BaseNavigationGraph.ensureDoorOpenForPassage(walker, "test_door", listOf(closedDoor))
        assertFalse("Closed door must not allow passage before swing opens", canPassClosed)
        assertTrue("Approaching NPC must trigger closed door to open", closedDoor.isOpen)

        // Simulate door opening animation
        closedDoor.update(0.5f)
        assertTrue("Opened door must allow NPC passage cleanly", BaseNavigationGraph.ensureDoorOpenForPassage(walker, "test_door", listOf(closedDoor)))
    }

    @Test
    fun dailyNoonLunchRoutineAssignsUniqueSeatsAndReturnsSoldiersCleanly() {
        val npcManager = NpcSoldierManager().apply { populateBaseSoldiers() }
        val vehicleManager = DrivableVehicleManager().apply { populateFleet() }
        val canteenDoorAabb = AABB(100.8f, 0f, 59.7f, 103.2f, 2.5f, 60.3f)
        val canteenDoor = InteractiveDoor(
            id = "base_canteen",
            buildingLabel = "BASE CANTEEN",
            centerX = 102f,
            centerY = 0.35f,
            centerZ = 60.0f,
            yawDeg = 180f,
            leftHingeX = 100.8f,
            leftHingeZ = 60.0f,
            rightHingeX = 103.2f,
            rightHingeZ = 60.0f,
            closedCollider = canteenDoorAabb
        )
        val doors = listOf(canteenDoor)

        assertTrue("Canteen must provide at least 32 unique individual dining seats (expanded to 48 in Update 15)", npcManager.lunchRoutine.seatSlots.size >= 32)

        var worldTime = 0f
        val dt = 0.25f
        val observedPhases = mutableSetOf<LunchRoutinePhase>()
        var peakDiningCount = 0

        // Simulate noon lunch window (220 seconds of simulated activity so squads walk along roads, queue, and dine)
        for (tick in 0 until 880) {
            worldTime += dt
            canteenDoor.update(dt)
            npcManager.updateAll(
                dt = dt,
                worldTime = worldTime,
                playerX = 102f,
                playerY = 0.57f,
                playerZ = 65f,
                colliders = emptyList(),
                vehicles = vehicleManager.vehicles,
                doors = doors,
                isNightTime = false,
                isLunchWindow = true,
                onSaluteSound = {}
            )
            observedPhases.add(npcManager.lunchRoutine.phase)
            if (npcManager.lunchRoutine.diningSoldierCount > peakDiningCount) {
                peakDiningCount = npcManager.lunchRoutine.diningSoldierCount
            }
        }

        assertTrue("Lunch routine must enter active canteen movement", LunchRoutinePhase.STAGE_A_TO_CANTEEN in observedPhases || LunchRoutinePhase.STAGE_C_DINING in observedPhases)
        assertTrue("Multiple soldiers must reach their assigned dining seats (peak=$peakDiningCount)", peakDiningCount >= 10)

        // Verify strict 1-to-1 seat ownership (no two soldiers share a chair!)
        val claimedSeats = npcManager.soldiers.mapNotNull { it.assignedCanteenSeat?.seatId }
        assertTrue("Lunch participants must hold assigned seats", claimedSeats.isNotEmpty())
        assertEquals(
            "Every dining soldier must own a unique chair (zero seat sharing)",
            claimedSeats.size,
            claimedSeats.toSet().size
        )

        // End lunch window and verify soldiers return cleanly to NORMAL_DUTY
        for (tick in 0 until 800) {
            worldTime += dt
            canteenDoor.update(dt)
            npcManager.updateAll(
                dt = dt,
                worldTime = worldTime,
                playerX = 102f,
                playerY = 0.57f,
                playerZ = 65f,
                colliders = emptyList(),
                vehicles = vehicleManager.vehicles,
                doors = doors,
                isNightTime = false,
                isLunchWindow = false,
                onSaluteSound = {}
            )
        }
        val notDone = npcManager.soldiers
            .filter { it.lunchState != NpcLunchState.NORMAL_DUTY }
            .map { "${it.id}:${it.lunchState}@(${it.x.toInt()},${it.z.toInt()})->(${it.homeX.toInt()},${it.homeZ.toInt()})" }
        assertEquals("Lunch routine must return to INACTIVE after lunch ends (remaining=$notDone)", LunchRoutinePhase.INACTIVE, npcManager.lunchRoutine.phase)
        assertTrue(
            "All soldiers must return to NORMAL_DUTY after lunch (remaining=$notDone)",
            npcManager.soldiers.all { it.lunchState == NpcLunchState.NORMAL_DUTY }
        )
    }

    @Test
    fun expandedKitchenAndHospitalStaffArePopulatedAndStayAtFacilityPosts() {
        val npcManager = NpcSoldierManager().apply { populateBaseSoldiers() }
        val kitchenStaff = npcManager.soldiers.filter {
            it.role == NpcRole.KITCHEN_HEAD_CHEF ||
                it.role == NpcRole.KITCHEN_ASSISTANT_CHEF ||
                it.role == NpcRole.KITCHEN_PREP_STAFF ||
                it.role == NpcRole.KITCHEN_SERVING_STAFF ||
                it.role == NpcRole.KITCHEN_CLEANING_STAFF
        }
        val hospitalStaff = npcManager.soldiers.filter {
            it.role == NpcRole.HOSPITAL_DOCTOR ||
                it.role == NpcRole.HOSPITAL_NURSE ||
                it.role == NpcRole.HOSPITAL_RECEPTIONIST
        }
        val hospitalPatients = npcManager.soldiers.filter {
            it.role == NpcRole.HOSPITAL_PATIENT_BED ||
                it.role == NpcRole.HOSPITAL_PATIENT_WAITING
        }

        assertEquals("Expanded Military Kitchen must have 6 dedicated staff NPCs", 6, kitchenStaff.size)
        assertEquals("Expanded Military Hospital must have 5 dedicated staff NPCs (2 doctors, 2 nurses, 1 reception)", 5, hospitalStaff.size)
        assertEquals("Expanded Military Hospital must have 4 fictional patients (2 bed, 2 waiting)", 4, hospitalPatients.size)
        assertTrue("Total living base population must include Phase 01-05 (66) + Kitchen (6) + Hospital (9) = 81", npcManager.soldiers.size >= 81)

        // Verify Kitchen & Hospital personnel stay on duty during Lunch & Night routines (excluded from barracks/lunch)
        for (staff in kitchenStaff + hospitalStaff + hospitalPatients) {
            assertFalse("Kitchen/Hospital NPC ${staff.id} must not leave facility for lunch routine", npcManager.lunchRoutine.isLunchParticipant(staff))
            assertFalse("Kitchen/Hospital NPC ${staff.id} must not leave facility for barracks bed routine", npcManager.nightlyRoutine.isRoutineParticipant(staff))
        }
    }

    @Test
    fun phase06LocalizationHasCompleteEnglishAndArabicParity() {
        val en = LocalizedStrings.forLanguage(AppLanguage.ENGLISH)
        val ar = LocalizedStrings.forLanguage(AppLanguage.ARABIC)

        for (period in WorldTimePeriod.entries) {
            assertTrue(en.translateWorldTimePeriod(period).isNotBlank())
            assertTrue(ar.translateWorldTimePeriod(period).isNotBlank())
        }
        for (phase in LaunchSimPhase.entries) {
            assertTrue(en.translateLaunchPhase(phase).isNotBlank())
            assertTrue(ar.translateLaunchPhase(phase).isNotBlank())
        }
        assertTrue(en.labelTimeProgression.isNotBlank() && ar.labelTimeProgression.isNotBlank())
        assertTrue(en.lunchBannerTitle.isNotBlank() && ar.lunchBannerTitle.isNotBlank())
        assertTrue(en.tabRoomOverview.isNotBlank() && ar.tabRoomOverview.isNotBlank())
        assertTrue(en.tabEquipmentStatus.isNotBlank() && ar.tabEquipmentStatus.isNotBlank())
        assertTrue(en.tabPersonnelInfo.isNotBlank() && ar.tabPersonnelInfo.isNotBlank())
        assertTrue(en.tabMaintenanceReports.isNotBlank() && ar.tabMaintenanceReports.isNotBlank())
        assertTrue(en.tabBaseOverview.isNotBlank() && ar.tabBaseOverview.isNotBlank())
        assertTrue(en.tabCommsAlerts.isNotBlank() && ar.tabCommsAlerts.isNotBlank())
        assertTrue(en.commsFeedHeader.isNotBlank() && ar.commsFeedHeader.isNotBlank())
    }
}
