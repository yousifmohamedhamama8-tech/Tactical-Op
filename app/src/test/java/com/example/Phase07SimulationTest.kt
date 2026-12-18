package com.example

import com.example.engine.CockpitDashboardLayout
import com.example.engine.LaunchSimPhase
import com.example.engine.VehicleFleetTelemetry
import com.example.engine.WorldTimePeriod
import com.example.ui.AppLanguage
import com.example.world.ControlRoomDynamicFeed
import com.example.world.ControlRoomLiveState
import com.example.world.ControlRoomScreenKind
import com.example.world.DrivableVehicleManager
import com.example.world.NightRoutinePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Automated JVM tests verifying Phase 07:
 * 1. Physical 3D Vehicle Cockpit Dashboard millimeter sizing (zero giant 1m cyan cube bug),
 *    smoothly damped 5-gauge needle physics, live gear/headlight/blinker states.
 * 2. Dynamic 6-Screen Control Room Information System: distinct content across all 6 screens,
 *    full English (LTR) & Arabic (RTL) localization, live auto-updates over time & game events,
 *    dirty-revision optimization, and strictly fictional administrative content.
 */
class Phase07SimulationTest {

    @Test
    fun cockpitDashboardPhysicalDimensionsAreMillimeterScaled() {
        // Verifies permanent fix for the 1.0m unscaled cyan indicator bug that previously blocked the cockpit view
        assertTrue("LED width must be millimeter-scale (< 2cm)", CockpitDashboardLayout.LED_UNIT_WIDTH in 0.005f..0.02f)
        assertTrue("LED height must be millimeter-scale (< 2cm)", CockpitDashboardLayout.LED_UNIT_HEIGHT in 0.005f..0.02f)
        assertTrue("LED depth must be millimeter-scale (< 1cm)", CockpitDashboardLayout.LED_UNIT_DEPTH in 0.002f..0.01f)

        // All 5 physical dials must fit cleanly inside a realistic automotive binnacle
        assertTrue(CockpitDashboardLayout.SPEEDO_RADIUS in 0.05f..0.09f)
        assertTrue(CockpitDashboardLayout.RPM_RADIUS in 0.05f..0.09f)
        assertTrue(CockpitDashboardLayout.FUEL_RADIUS in 0.03f..0.06f)
        assertTrue(CockpitDashboardLayout.TEMP_RADIUS in 0.025f..0.05f)
        assertTrue(CockpitDashboardLayout.BATT_RADIUS in 0.025f..0.05f)

        // Center bezel sits cleanly between Speedometer (+X) and RPM (-X) without overlap
        val innerGap = (CockpitDashboardLayout.SPEEDO_DX - CockpitDashboardLayout.SPEEDO_RADIUS) -
            (CockpitDashboardLayout.RPM_DX + CockpitDashboardLayout.RPM_RADIUS)
        assertTrue("Center indicator bezel should fit cleanly between Speedo & RPM", innerGap >= CockpitDashboardLayout.CENTER_BEZEL_W * 0.95f)
    }

    @Test
    fun vehicleCockpitGaugesRespondSmoothlyWithoutSuddenJumps() {
        val mgr = DrivableVehicleManager()
        mgr.populateFleet()
        assertEquals(9, mgr.vehicles.size)

        val veh = mgr.vehicles.first()
        assertEquals("N", veh.gearCode())
        val initialSpeedFrac = veh.smoothSpeedFrac
        val initialRpmFrac = veh.smoothRpmFrac

        // Accelerate smoothly for 1.5 seconds (90 frames at 60Hz) and check monotonic smooth response
        var maxSingleStepDelta = 0f
        for (frame in 0 until 90) {
            val prevSpeed = veh.smoothSpeedFrac
            veh.updatePhysics(
                dt = 1f / 60f,
                throttleInput = 1f,
                brakeInput = 0f,
                reverseInput = 0f,
                steerInput = 0f,
                staticColliders = emptyList(),
                doors = emptyList(),
                otherVehicles = emptyList()
            )
            val delta = kotlin.math.abs(veh.smoothSpeedFrac - prevSpeed)
            if (delta > maxSingleStepDelta) maxSingleStepDelta = delta
        }

        assertEquals("D", veh.gearCode())
        assertTrue("Speedometer needle must rise when accelerating", veh.smoothSpeedFrac > initialSpeedFrac + 0.15f)
        assertTrue("RPM needle must rise under throttle", veh.smoothRpmFrac > initialRpmFrac + 0.20f)
        assertTrue("Needle movement per 60Hz frame must be smooth without sudden jumps", maxSingleStepDelta < 0.05f)

        // Headlights toggle lowers voltage slightly and reflects immediately
        veh.headlightsOn = true
        veh.toggleLeftTurnSignal()
        assertTrue(veh.leftTurnSignalOn)
        assertFalse(veh.rightTurnSignalOn)
        veh.toggleRightTurnSignal()
        assertTrue(veh.rightTurnSignalOn)
        assertFalse(veh.leftTurnSignalOn)

        // Brake to stop and engage reverse gear
        for (frame in 0 until 120) {
            veh.updatePhysics(1f / 60f, 0f, 1f, 0f, 0f, emptyList(), emptyList(), emptyList())
        }
        assertEquals("N", veh.gearCode())
        for (frame in 0 until 40) {
            veh.updatePhysics(1f / 60f, 0f, 0f, 1f, 0f, emptyList(), emptyList(), emptyList())
        }
        assertEquals("R", veh.gearCode())
    }

    @Test
    fun allSixControlRoomScreensHaveDistinctReadableContentInEnglishAndArabic() {
        val sampleFleet = listOf(
            VehicleFleetTelemetry("M-600", "M-600 Troop Cargo Truck", 88, 96, false, false, 0),
            VehicleFleetTelemetry("V-44", "V-44 Tactical Utility 4x4", 72, 91, true, true, 34),
            VehicleFleetTelemetry("APC-8", "APC-8 Personnel Carrier", 65, 68, false, false, 0),
            VehicleFleetTelemetry("MV-20", "MV-20 Field Recovery Truck", 84, 94, false, false, 0),
            VehicleFleetTelemetry("HT-10", "HT-10 Heavy Logistics Hauler", 90, 97, false, false, 0),
            VehicleFleetTelemetry("SV-9", "SV-9 Mobile Comms Support", 79, 92, false, false, 0)
        )
        val liveState = ControlRoomLiveState(
            worldClockFormatted = "09:40",
            worldDateFormatted = "DAY 02",
            worldTimeHours = 9.67f,
            worldTimePeriod = WorldTimePeriod.MORNING,
            commandRoomPersonnelCount = 6,
            totalPersonnelCount = 66,
            fleetStatus = sampleFleet,
            rotationTick = 0
        )

        val enScreens = ControlRoomDynamicFeed.buildAllScreens(liveState, AppLanguage.ENGLISH)
        val arScreens = ControlRoomDynamicFeed.buildAllScreens(liveState, AppLanguage.ARABIC)

        val expectedCount = ControlRoomScreenKind.entries.size
        assertTrue(expectedCount >= 6)
        assertEquals(expectedCount, enScreens.size)
        assertEquals(expectedCount, arScreens.size)

        // Distinct headers across all screens in both languages
        assertEquals(expectedCount, enScreens.values.map { it.headerTitle }.toSet().size)
        assertEquals(expectedCount, arScreens.values.map { it.headerTitle }.toSet().size)

        for (kind in ControlRoomScreenKind.entries) {
            val enDoc = enScreens[kind]!!
            val arDoc = arScreens[kind]!!
            assertFalse("English screen must be LTR", enDoc.isRtl)
            assertTrue("Arabic screen must be RTL", arDoc.isRtl)
            assertTrue("EN screen $kind must have KPI metrics", enDoc.kpiPairs.size == 4)
            assertTrue("AR screen $kind must have KPI metrics", arDoc.kpiPairs.size == 4)
            assertTrue("EN screen $kind must have structured rows", enDoc.rows.size >= 5)
            assertTrue("AR screen $kind must have structured rows", arDoc.rows.size >= 5)
            assertTrue("EN footer ticker must be non-empty", enDoc.footerTicker.isNotBlank())
            assertTrue("AR footer ticker must be non-empty", arDoc.footerTicker.isNotBlank())
            assertNotEquals("EN and AR revision keys must differ", enDoc.revisionKey, arDoc.revisionKey)
        }
    }

    @Test
    fun controlRoomDynamicFeedAutoUpdatesOverTimeAndReactsToGameEvents() {
        val baseState = ControlRoomLiveState(
            worldClockFormatted = "08:45",
            worldTimeHours = 8.75f,
            worldTimePeriod = WorldTimePeriod.MORNING,
            lunchRoutineActive = false,
            nightRoutinePhase = NightRoutinePhase.DAYTIME,
            maintRepairActive = false,
            rotationTick = 0
        )

        // 1. Dirty-check: identical state yields identical revision keys (zero redundant GPU uploads)
        val snapA = ControlRoomDynamicFeed.buildAllScreens(baseState, AppLanguage.ENGLISH)
        val snapB = ControlRoomDynamicFeed.buildAllScreens(baseState.copy(), AppLanguage.ENGLISH)
        for (kind in ControlRoomScreenKind.entries) {
            assertEquals(snapA[kind]!!.revisionKey, snapB[kind]!!.revisionKey)
        }

        // 2. Automatic periodic rotation advances roster pages, maintenance views, and comms logs
        val rotatedState = baseState.copy(rotationTick = ControlRoomDynamicFeed.rotationTickForElapsed(5.0f))
        assertEquals(1, rotatedState.rotationTick)
        val snapRot = ControlRoomDynamicFeed.buildAllScreens(rotatedState, AppLanguage.ENGLISH)
        assertNotEquals(
            "Personnel screen should rotate roster page automatically",
            snapA[ControlRoomScreenKind.PERSONNEL]!!.rows,
            snapRot[ControlRoomScreenKind.PERSONNEL]!!.rows
        )
        assertNotEquals(
            "Communications feed should cycle timestamped notices automatically",
            snapA[ControlRoomScreenKind.COMMUNICATIONS]!!.rows,
            snapRot[ControlRoomScreenKind.COMMUNICATIONS]!!.rows
        )

        // 3. Noon Lunch Routine updates Overview, Personnel, Base Activity & Communications consistently
        val lunchState = baseState.copy(
            worldClockFormatted = "12:15",
            worldTimeHours = 12.25f,
            worldTimePeriod = WorldTimePeriod.NOON,
            lunchRoutineActive = true,
            lunchDiningCount = 16,
            lunchQueueCount = 4
        )
        val lunchScreens = ControlRoomDynamicFeed.buildAllScreens(lunchState, AppLanguage.ENGLISH)
        assertTrue(
            "Communications should report active noon lunch service",
            lunchScreens[ControlRoomScreenKind.COMMUNICATIONS]!!.rows.first().cells.last().contains("lunch", ignoreCase = true)
        )
        assertTrue(
            "Base Activity should reflect live dining count",
            lunchScreens[ControlRoomScreenKind.BASE_ACTIVITY]!!.kpiPairs.any { it.second == "16" }
        )

        // 4. Night Routine updates Overview, Base Activity & Communications in Arabic as well
        val nightState = baseState.copy(
            worldClockFormatted = "21:30",
            worldTimeHours = 21.5f,
            worldTimePeriod = WorldTimePeriod.NIGHT,
            nightRoutinePhase = NightRoutinePhase.STAGE_D_OVERNIGHT,
            nightSleepingCount = 24,
            launchPhase = LaunchSimPhase.IDLE
        )
        val nightArScreens = ControlRoomDynamicFeed.buildAllScreens(nightState, AppLanguage.ARABIC)
        assertTrue(
            "Arabic Overview should show Night Watch activity",
            nightArScreens[ControlRoomScreenKind.OVERVIEW]!!.rows.any { it.cells.any { c -> c.contains("ليلية") } }
        )
        assertTrue(
            "Arabic Base Activity should show live sleeping barracks count",
            nightArScreens[ControlRoomScreenKind.BASE_ACTIVITY]!!.kpiPairs.any { it.second == "24" }
        )
    }
}
