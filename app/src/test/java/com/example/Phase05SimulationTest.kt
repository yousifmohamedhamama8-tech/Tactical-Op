package com.example

import com.example.engine.LaunchSimPhase
import com.example.engine.TimeOfDay
import com.example.engine.TpsController
import com.example.engine.VehicleCameraMode
import com.example.ui.AppLanguage
import com.example.ui.LocalizedStrings
import com.example.world.DrivableVehicleManager
import com.example.world.InteractiveDoor
import com.example.world.NightRoutinePhase
import com.example.world.NpcNightState
import com.example.world.NpcSoldierManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

/**
 * Pure JVM unit tests verifying all critical Phase 05 simulation mechanics:
 * 1. Pad 01 White-Arrow large cylinder visual ascent & strictly rear-trailing smoke physics (zero circular wrapping)
 * 2. Automatic 4-stage Nightly Military Base Routine (Assembly -> Weapon Handover -> Unique Barracks Beds -> Overnight Guard Duty -> Morning Wake-Up)
 * 3. Vehicle Cockpit Camera switching (TPS default <-> Cockpit), Night Headlights, Turn Signals & Dashboard Telemetry
 * 4. Complete English & Arabic Phase 05 localization parity
 */
class Phase05SimulationTest {

    @Test
    fun missileSmokeTrailSpawnsStrictlyBehindTailWithDownwardExhaustVelocity() {
        val controller = TpsController()
        val vehicleManager = DrivableVehicleManager().apply { populateFleet() }
        val npcManager = NpcSoldierManager().apply { populateBaseSoldiers() }
        val missileStation = com.example.world.InteractiveStation(
            id = "missile_console_1",
            label = "MISSILE COMMAND CONSOLE",
            stationType = com.example.world.StationType.MISSILE_CONTROL_CONSOLE,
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

        // Interact to sit at the Missile Command Console, then arm & launch
        controller.update(0.05f, 0.05f, emptyList(), emptyList(), emptyList(), stations, vehicleManager, npcManager, null)
        controller.triggerContextInteraction()
        controller.update(0.05f, 0.10f, emptyList(), emptyList(), emptyList(), stations, vehicleManager, npcManager, null)
        assertNotNull("Player should enter Missile Command Console", controller.activeStation)

        controller.triggerArmLaunch()
        controller.update(0.05f, 0.15f, emptyList(), emptyList(), emptyList(), stations, vehicleManager, npcManager, null)
        assertEquals(LaunchSimPhase.ARMED, controller.launchPhase)

        controller.triggerStartLaunchSim()
        var worldTime = 0.15f
        val dt = 0.05f
        var sawAscent = false
        var verifiedSmokeCount = 0

        // Step through countdown (5s), camera approach (1.75s), cylinder elev (2.55s), cover open (1.35s), missile emerge (2.15s), pause (1.15s), and ascent
        for (step in 0 until 540) {
            worldTime += dt
            controller.update(dt, worldTime, emptyList(), emptyList(), emptyList(), stations, vehicleManager, npcManager, null)
            if (controller.launchPhase == LaunchSimPhase.ASCENT && controller.launchRocketY > 1.5f) {
                sawAscent = true
                val nozzleY = controller.currentMissileNozzleWorldY()
                for (p in controller.visualEffects) {
                    if (p.isAlive && p.isSmoke) {
                        verifiedSmokeCount++
                        // Smoke must remain strictly behind (below) the ascending missile tail nozzle
                        assertTrue(
                            "Smoke puff y=${p.y} must stay behind ascending missile nozzleY=$nozzleY",
                            p.y < nozzleY
                        )
                        // Exhaust velocity must point downward behind the tail (negative vy)
                        assertTrue(
                            "Smoke exhaust velocity vy=${p.vy} must trail downward (< 0)",
                            p.vy < 0f
                        )
                        // Smoke must not orbit in a wide circle around the missile body
                        val radialDist = hypot(p.x - TpsController.LAUNCH_HINGE_X, p.z - TpsController.LAUNCH_HINGE_Z)
                        assertTrue(
                            "Smoke puff radialDist=$radialDist should stay tight behind exhaust nozzle",
                            radialDist < 4.5f
                        )
                    }
                }
            }
        }

        assertTrue("Launch sequence should reach ASCENT phase", sawAscent)
        assertTrue("Should emit multiple rear-trailing smoke puffs during ascent", verifiedSmokeCount >= 15)
    }

    @Test
    fun nightlyBaseRoutineCompletesAllFourStagesWithUniqueBedsAndNoDuplicateWeaponHandovers() {
        val npcManager = NpcSoldierManager().apply { populateBaseSoldiers() }
        val vehicleManager = DrivableVehicleManager().apply { populateFleet() }
        // Provide the 4 barracks interactive doors matching BaseSpecializedZonesBuilder
        val dummyAabb = com.example.engine.AABB(0f, 0f, 0f, 0f, 0f, 0f)
        val barracksDoors = listOf(
            InteractiveDoor("barracks_1", "BARRACKS 01", -105f, 0.35f, -9.25f, 0f, -106.2f, -9.25f, -103.8f, -9.25f, dummyAabb),
            InteractiveDoor("barracks_2", "BARRACKS 02", -67f, 0.35f, -9.25f, 0f, -68.2f, -9.25f, -65.8f, -9.25f, dummyAabb),
            InteractiveDoor("barracks_3", "BARRACKS 03", -105f, 0.35f, 16.25f, 180f, -106.2f, 16.25f, -103.8f, 16.25f, dummyAabb),
            InteractiveDoor("barracks_4", "BARRACKS 04", -67f, 0.35f, 16.25f, 180f, -68.2f, 16.25f, -65.8f, 16.25f, dummyAabb)
        )

        assertTrue("DUSK_OPS must trigger nightly routine", TimeOfDay.DUSK_OPS.isNightRoutineActive)
        assertFalse("MORNING must remain daytime", TimeOfDay.MORNING.isNightRoutineActive)

        var worldTime = 0f
        val dt = 0.25f
        val observedPhases = mutableSetOf<NightRoutinePhase>()

        // Simulate 220 seconds of nighttime so all 4 stages (Assembly -> Handover -> Barracks -> Overnight) complete cleanly via roads & doors
        for (tick in 0 until 880) {
            worldTime += dt
            barracksDoors.forEach { it.update(dt) }
            npcManager.updateAll(
                dt = dt,
                worldTime = worldTime,
                playerX = -86f,
                playerY = 0f,
                playerZ = -20f,
                colliders = emptyList(),
                vehicles = vehicleManager.vehicles,
                doors = barracksDoors,
                isNightTime = true,
                onSaluteSound = {}
            )
            observedPhases.add(npcManager.nightlyRoutine.phase)
        }

        assertTrue("Should enter Stage A Assembly", NightRoutinePhase.STAGE_A_ASSEMBLY in observedPhases)
        assertTrue("Should enter Stage B Weapon Handover", NightRoutinePhase.STAGE_B_WEAPON_HANDOVER in observedPhases)
        assertTrue("Should enter Stage C Return to Barracks", NightRoutinePhase.STAGE_C_TO_BARRACKS in observedPhases)
        assertEquals("Should settle into Stage D Overnight Rest", NightRoutinePhase.STAGE_D_OVERNIGHT, npcManager.nightlyRoutine.phase)

        // Verify zero firearms are carried inside barracks beds (Update 16: only Marksmanship holds training rifles, and ONLY at the range)
        assertEquals(
            "Stored weapon count must match exact count of handed-over soldiers (zero duplicates)",
            npcManager.soldiers.count { it.hasHandedOverWeapon },
            npcManager.nightlyRoutine.storedWeaponCount
        )
        for (s in npcManager.soldiers) {
            if (s.nightState == NpcNightState.SLEEPING_IN_BED || s.nightState == NpcNightState.SITTING_ON_BED) {
                assertFalse("Soldier ${s.id} must NEVER carry a firearm inside barracks bed", s.hasActiveWeapon)
            }
        }

        // Verify unique 1-to-1 bed ownership (no two soldiers share the same bed!)
        val assignedBedIds = npcManager.soldiers.mapNotNull { it.assignedBed?.bedId }
        assertTrue("Soldiers must be assigned barracks beds", assignedBedIds.isNotEmpty())
        assertEquals(
            "Every barracks soldier must own a unique individual bed (no shared beds)",
            assignedBedIds.size,
            assignedBedIds.toSet().size
        )

        // Verify sleeping/resting soldiers and active Unit 9 Night Security guards coexist
        assertTrue("Multiple soldiers should be sleeping in barracks", npcManager.nightlyRoutine.sleepingSoldierCount >= 10)
        assertTrue("Unit 9 Night Security (11 personnel) must remain on duty at night", npcManager.nightlyRoutine.onDutyGuardCount >= 11)

        // Now switch back to daytime and verify clean Morning Wake-Up -> DAYTIME restoration
        var sawWakeUp = false
        for (tick in 0 until 800) {
            worldTime += dt
            barracksDoors.forEach { it.update(dt) }
            npcManager.updateAll(
                dt = dt,
                worldTime = worldTime,
                playerX = -86f,
                playerY = 0f,
                playerZ = -20f,
                colliders = emptyList(),
                vehicles = vehicleManager.vehicles,
                doors = barracksDoors,
                isNightTime = false,
                onSaluteSound = {}
            )
            if (npcManager.nightlyRoutine.phase == NightRoutinePhase.WAKE_TO_DAYTIME) sawWakeUp = true
        }

        assertTrue("Should transition through WAKE_TO_DAYTIME", sawWakeUp)
        assertEquals("Should finish morning wake-up cleanly back in DAYTIME", NightRoutinePhase.DAYTIME, npcManager.nightlyRoutine.phase)
        assertEquals("All stored weapons should be reclaimed on wake-up", 0, npcManager.nightlyRoutine.storedWeaponCount)
        assertTrue("All soldiers should be back in DAYTIME_NORMAL", npcManager.soldiers.all { it.nightState == NpcNightState.DAYTIME_NORMAL })
    }

    @Test
    fun vehicleCockpitCameraNightHeadlightsTurnSignalsAndTelemetryWorkCorrectly() {
        val controller = TpsController()
        val vehicleManager = DrivableVehicleManager().apply { populateFleet() }
        val npcManager = NpcSoldierManager().apply { populateBaseSoldiers() }
        val patrolVehicle = vehicleManager.vehicles.first()

        // Position player right next to the vehicle and enter during night time
        val sec = com.example.world.BaseSectorsMetadata.SECTORS.first().copy(
            spawnX = patrolVehicle.x + 1.5f,
            spawnZ = patrolVehicle.z,
            spawnYawDeg = 0f
        )
        controller.teleportToSector(sec)
        controller.update(0.05f, 0.05f, emptyList(), emptyList(), emptyList(), emptyList(), vehicleManager, npcManager, null, isNightTime = true)
        controller.triggerContextInteraction()
        controller.update(0.05f, 0.10f, emptyList(), emptyList(), emptyList(), emptyList(), vehicleManager, npcManager, null, isNightTime = true)

        assertNotNull("Player should enter nearby vehicle", controller.activeVehicle)
        // Third-person chase camera MUST remain the default camera!
        assertEquals(VehicleCameraMode.TPS_CHASE, controller.vehicleCameraMode)
        // Night entry should automatically illuminate headlights
        assertTrue("Headlights should auto-enable at night", patrolVehicle.headlightsOn)

        // Switch to 3D Cockpit Interior camera & back
        controller.triggerToggleVehicleCameraMode()
        controller.update(0.05f, 0.15f, emptyList(), emptyList(), emptyList(), emptyList(), vehicleManager, npcManager, null, isNightTime = true)
        assertEquals(VehicleCameraMode.COCKPIT_INTERIOR, controller.vehicleCameraMode)

        // Verify mutually exclusive left/right turn signals
        controller.triggerToggleLeftTurnSignal()
        controller.update(0.05f, 0.20f, emptyList(), emptyList(), emptyList(), emptyList(), vehicleManager, npcManager, null, isNightTime = true)
        assertTrue(patrolVehicle.leftTurnSignalOn)
        assertFalse(patrolVehicle.rightTurnSignalOn)

        controller.triggerToggleRightTurnSignal()
        controller.update(0.05f, 0.25f, emptyList(), emptyList(), emptyList(), emptyList(), vehicleManager, npcManager, null, isNightTime = true)
        assertFalse(patrolVehicle.leftTurnSignalOn)
        assertTrue(patrolVehicle.rightTurnSignalOn)

        // Verify dual headlight world positions & downward-angled beam direction
        val hl = patrolVehicle.headlightWorldPosAndDir()
        assertEquals(9, hl.size)
        assertTrue("Headlight beam must angle slightly downward onto road (dirY < 0)", hl[7] < 0f)
        assertTrue("Left and right headlights must be separated horizontally", hypot(hl[3] - hl[0], hl[5] - hl[2]) > 0.6f)

        // Accelerate and confirm speed + RPM telemetry respond
        controller.setVehicleThrottle(1f)
        for (i in 0 until 20) {
            controller.update(0.05f, 0.30f + i * 0.05f, emptyList(), emptyList(), emptyList(), emptyList(), vehicleManager, npcManager, null, isNightTime = true)
        }
        assertTrue("Speed should increase under throttle", patrolVehicle.speedKmh() > 5)
        assertTrue("RPM should rise above idle", patrolVehicle.rpmNorm > 0.15f)

        // Apply brake and confirm braking indicator activates
        controller.setVehicleThrottle(0f)
        controller.setVehicleBrake(1f)
        controller.update(0.05f, 1.35f, emptyList(), emptyList(), emptyList(), emptyList(), vehicleManager, npcManager, null, isNightTime = true)
        assertTrue("Braking flag should activate brake lights", patrolVehicle.isBraking)
    }

    @Test
    fun phase05LocalizationHasCompleteEnglishAndArabicTranslations() {
        val en = LocalizedStrings.forLanguage(AppLanguage.ENGLISH)
        val ar = LocalizedStrings.forLanguage(AppLanguage.ARABIC)

        for (phase in NightRoutinePhase.entries) {
            assertTrue(en.translateNightPhase(phase).isNotBlank())
            assertTrue(ar.translateNightPhase(phase).isNotBlank())
        }
        assertTrue(en.camCockpit.isNotBlank() && ar.camCockpit.isNotBlank())
        assertTrue(en.tabOverviewAlerts.isNotBlank() && ar.tabOverviewAlerts.isNotBlank())
        assertTrue(en.tabFleetMaint.isNotBlank() && ar.tabFleetMaint.isNotBlank())
        assertTrue(en.tabScheduleBrief.isNotBlank() && ar.tabScheduleBrief.isNotBlank())
    }
}
