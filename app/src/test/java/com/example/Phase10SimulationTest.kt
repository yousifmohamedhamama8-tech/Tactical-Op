package com.example

import android.content.ContextWrapper
import android.content.SharedPreferences
import com.example.engine.AABB
import com.example.engine.CockpitDashboardLayout
import com.example.engine.GameProgressPreferences
import com.example.engine.GraphicsQuality
import com.example.engine.LaunchSimPhase
import com.example.engine.MainMenuCameraRig
import com.example.engine.SavedGameProgress
import com.example.engine.SeatAdjustment
import com.example.engine.SeatPositionPreferences
import com.example.engine.TpsController
import com.example.ui.AppLanguage
import com.example.ui.AppScreenMode
import com.example.ui.BaseSimulationViewModel
import com.example.ui.LocalizedStrings
import com.example.world.BaseUnitId
import com.example.world.DrivableVehicleManager
import com.example.world.GateTrafficAndInspectionSystem
import com.example.world.InteractiveStation
import com.example.world.LogisticsFleetType
import com.example.world.LogisticsTrafficManager
import com.example.world.LogisticsVehicleRole
import com.example.world.LogisticsVehicleState
import com.example.world.MorningFormationCoordinator
import com.example.world.NightRoutinePhase
import com.example.world.NightSecuritySystem
import com.example.world.NpcRole
import com.example.world.UnitBarracksRegistry
import com.example.world.NpcSoldierManager
import com.example.world.StationType
import com.example.world.TroopTransportCoordinator
import com.example.world.VehicleCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Phase 10 Comprehensive Pure-JVM Automated Verification Suite:
 * 1. Tank Driving Fix (zero spawn collider snag, forward/reverse, neutral pivot-turn, differential tracks, rolling momentum)
 * 2. Vehicle Seating Clearance, Expanded Seat Adjustment Range & Ergonomic 15° Tilted Dashboard Layout
 * 3. Supply & Food Storage + 3 Persistent Logistics Fleets (5 vehicles each = 15 total, exclusive slots, zero disappearing)
 * 4. Night Security Rotating Spotlights (8 units synchronized with day-night cycle) & Flashlight Patrols
 * 5. Expanded Base Population (90 soldiers), Dense Gap-Free Morning Formation & Doorway-Funneled Barracks Entry
 * 6. Fictional 4-Compartment Missile Display Selector (1..4) + Synchronized Stabilizer Support Jacks
 * 7. Cinematic Startup Intro Progression, Skip, Persisted ON/OFF Setting & Non-Replay on Return to Main Menu
 * 8. Full Phase 10 Bilingual (EN LTR / AR RTL) Localization Parity
 */
class Phase10SimulationTest {

    private class InMemorySharedPreferences : SharedPreferences {
        private val data = LinkedHashMap<String, Any?>()

        override fun getAll(): MutableMap<String, *> = HashMap(data)
        override fun getString(key: String?, defValue: String?): String? = (data[key] as? String) ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (data[key] as? MutableSet<String>) ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = (data[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (data[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (data[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (data[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = LinkedHashMap<String, Any?>()
            private var clearAll = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply { if (key != null) pending[key] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = apply { if (key != null) pending[key] = values }
            override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply { if (key != null) pending[key] = value }
            override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply { if (key != null) pending[key] = value }
            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply { if (key != null) pending[key] = value }
            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply { if (key != null) pending[key] = value }
            override fun remove(key: String?): SharedPreferences.Editor = apply { if (key != null) pending[key] = null }
            override fun clear(): SharedPreferences.Editor = apply { clearAll = true }
            override fun commit(): Boolean {
                apply()
                return true
            }
            override fun apply() {
                if (clearAll) data.clear()
                for ((k, v) in pending) {
                    if (v == null) data.remove(k) else data[k] = v
                }
            }
        }
    }

    private class FakePrefsContext : ContextWrapper(null) {
        private val stores = HashMap<String, InMemorySharedPreferences>()
        override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences =
            stores.getOrPut(name ?: "default") { InMemorySharedPreferences() }
    }

    @Test
    fun allThreeTanksMoveFreelyPivotTurnAndAnimateDifferentialTracksWithMomentum() {
        val fleet = DrivableVehicleManager().apply { populateFleet() }
        assertEquals("Fleet must contain all 9 drivable vehicles", 9, fleet.vehicles.size)

        // Verify zero inter-vehicle spawn overlap across all 9 vehicles
        for (i in fleet.vehicles.indices) {
            for (j in i + 1 until fleet.vehicles.size) {
                val a = fleet.vehicles[i]
                val b = fleet.vehicles[j]
                val boxA = a.worldColliderAabb()
                val boxB = b.worldColliderAabb()
                val overlaps =
                    (boxA.minX - 0.5f < boxB.maxX && boxA.maxX + 0.5f > boxB.minX) &&
                    (boxA.minZ - 0.5f < boxB.maxZ && boxA.maxZ + 0.5f > boxB.minZ)
                assertFalse(
                    "Spawned vehicles ${a.id} and ${b.id} must not overlap or clip",
                    overlaps
                )
            }
        }

        val tanks = fleet.vehicles.filter { it.category.isTracked }
        assertEquals("Must include all 3 fictional tracked tanks", 3, tanks.size)

        for (tank in tanks) {
            val startX = tank.x
            val startZ = tank.z
            val startYaw = tank.yawDeg

            // 1. Neutral-steer in-place pivot turn from 0 speed!
            repeat(25) {
                tank.updatePhysics(
                    dt = 0.05f,
                    throttleInput = 0f,
                    brakeInput = 0f,
                    reverseInput = 0f,
                    steerInput = 1f,
                    staticColliders = emptyList(),
                    doors = emptyList(),
                    otherVehicles = fleet.vehicles
                )
            }
            val yawDiff = abs(((tank.yawDeg - startYaw + 540f) % 360f) - 180f)
            assertTrue("Tank ${tank.id} must pivot-turn smoothly in place (yawDiff=$yawDiff)", yawDiff > 12f)
            assertTrue(
                "Left and right tank track travel must diverge during pivot turn",
                abs(tank.leftTrackTravelM - tank.rightTrackTravelM) > 0.3f
            )

            // 2. Smooth forward acceleration
            repeat(40) {
                tank.updatePhysics(
                    dt = 0.05f,
                    throttleInput = 1f,
                    brakeInput = 0f,
                    reverseInput = 0f,
                    steerInput = 0f,
                    staticColliders = emptyList(),
                    doors = emptyList(),
                    otherVehicles = fleet.vehicles
                )
            }
            val fwdSpeed = tank.speedMps
            val movedDist = hypot(tank.x - startX, tank.z - startZ)
            assertTrue("Tank ${tank.id} must accelerate forward smoothly (speed=$fwdSpeed)", fwdSpeed > 3.0f)
            assertTrue("Tank ${tank.id} must travel cleanly across base terrain (dist=$movedDist)", movedDist > 4.0f)

            // 3. Natural rolling momentum when releasing throttle (must NOT stop dead instantly!)
            tank.updatePhysics(0.05f, 0f, 0f, 0f, 0f, emptyList(), emptyList(), fleet.vehicles)
            assertTrue(
                "Releasing throttle must preserve smooth coasting momentum (before=$fwdSpeed, after=${tank.speedMps})",
                tank.speedMps > fwdSpeed * 0.78f
            )

            // 4. Braking then reversing smoothly
            repeat(55) {
                tank.updatePhysics(0.05f, 0f, 0f, 1f, 0f, emptyList(), emptyList(), fleet.vehicles)
            }
            assertTrue("Tank ${tank.id} must reverse smoothly (speed=${tank.speedMps})", tank.speedMps < -1.0f)
        }
    }

    @Test
    fun seatingBoundsExpandedSeatAdjustmentAndTiltedDashboardAreValid() {
        val context = FakePrefsContext()

        // 1. Ergonomic backward dashboard tilt must be moderate (10..20 deg)
        assertTrue(
            "Dashboard tilt must be moderate ergonomic angle (10..20 deg)",
            CockpitDashboardLayout.DASHBOARD_TILT_DEG in 10f..20f
        )

        // 2. Expanded driver seat adjustment range allows moving notably farther back than Phase 09
        assertTrue("Expanded seat range must allow moving back to -0.32m", SeatAdjustment.MIN_FORE_AFT <= -0.30f)
        assertTrue("Expanded seat height range must allow up/down freedom", SeatAdjustment.MAX_HEIGHT >= 0.14f)
        val clamped = SeatAdjustment(-1.0f, 1.0f).clamped()
        assertEquals(SeatAdjustment.MIN_FORE_AFT, clamped.foreAft, 0.0001f)
        assertEquals(SeatAdjustment.MAX_HEIGHT, clamped.height, 0.0001f)

        SeatPositionPreferences.save(context, "veh_tank_falcon", SeatAdjustment(-0.28f, 0.12f))
        val restored = SeatPositionPreferences.load(context, "veh_tank_falcon")
        assertEquals(-0.28f, restored.foreAft, 0.0001f)
        assertEquals(0.12f, restored.height, 0.0001f)

        // 3. Seated driver head clearance stays strictly inside cabin roof across all 9 vehicle categories
        val fleet = DrivableVehicleManager().apply { populateFleet() }
        for (veh in fleet.vehicles) {
            val (_, bodyY, _) = veh.driverBodyWorldPos()
            // Seated soldier top of helmet is bodyY + 1.38m; must stay safely beneath cabin roof or inside armor
            val headTopY = bodyY + 1.38f
            assertTrue(
                "Driver in ${veh.category.name} must stay enclosed or below cab roof (head=$headTopY, roof=${veh.category.cabRoofInnerY})",
                veh.category.driverEnclosedInArmor || headTopY <= veh.category.cabRoofInnerY + 0.08f
            )
        }

        // 4. Troop transport passenger benches stay strictly inside APC-8 & M-600 interior heights
        val transportCoord = TroopTransportCoordinator()
        for (cat in listOf(VehicleCategory.PERSONNEL_CARRIER, VehicleCategory.TRANSPORT_TRUCK)) {
            val slots = transportCoord.seatLayoutFor(cat)
            assertEquals(cat.passengerCapacity, slots.size)
            for (slot in slots) {
                assertTrue(
                    "Passenger bench in ${cat.name} must keep seated head below roof (localY=${slot.localY})",
                    slot.localY + 1.35f <= cat.cabRoofInnerY + 0.10f
                )
            }
        }
    }

    @Test
    fun threeIndependentLogisticsFleetsMaintain15PersistentVehiclesWithExclusiveSlots() {
        val manager = LogisticsTrafficManager()
        val gate = GateTrafficAndInspectionSystem()

        // Verify exact 3 fleets x 5 vehicles = 15 persistent vehicles (2 internal + 3 external each)
        assertEquals(15, manager.vehicles.size)
        for (fleetType in LogisticsFleetType.entries) {
            assertEquals(5, manager.fleetCount(fleetType))
            assertEquals(2, manager.vehicles.count { it.fleet == fleetType && it.role == LogisticsVehicleRole.INTERNAL })
            assertEquals(3, manager.vehicles.count { it.fleet == fleetType && it.role == LogisticsVehicleRole.EXTERNAL })
        }
        assertFalse("Initial slot allocation must have zero double-occupancy", manager.hasAnySlotConflict())

        val initialIds = manager.vehicles.map { it.id }.toSet()
        val observedStates = HashSet<LogisticsVehicleState>()
        var sawEntryGateBusy = false

        // Simulate 260 seconds of active multi-fleet base operations
        for (tick in 0 until 2600) {
            manager.update(
                dt = 0.1f,
                playerX = 34f,
                playerZ = 56f,
                playerVehicles = emptyList()
            )
            val entryBusy = manager.hasVehicleNearEntryGate()
            val exitBusy = manager.hasVehicleNearExitGate()
            if (entryBusy) sawEntryGateBusy = true
            gate.update(
                dt = 0.1f,
                clockLabel = "10:15",
                playerX = 34f,
                playerZ = 56f,
                drivableVehicles = emptyList(),
                logisticsEntryBusy = entryBusy,
                logisticsExitBusy = exitBusy
            )

            assertEquals("Vehicles must NEVER disappear during simulation", 15, manager.vehicles.size)
            assertFalse("Slot conflict detected at tick $tick!", manager.hasAnySlotConflict())
            for (v in manager.vehicles) {
                observedStates.add(v.state)
            }
        }

        assertEquals("Same 15 persistent vehicle IDs must remain active", initialIds, manager.vehicles.map { it.id }.toSet())
        assertTrue("External convoys must pass through Main Gate checkpoint", sawEntryGateBusy)
        assertTrue("Must observe CHECKPOINT state", LogisticsVehicleState.CHECKPOINT in observedStates)
        assertTrue("Must observe APPROACHING state", LogisticsVehicleState.APPROACHING in observedStates)
        assertTrue("Must observe LOADING_UNLOADING state", LogisticsVehicleState.LOADING_UNLOADING in observedStates)
        assertTrue("Must observe DEPARTING state", LogisticsVehicleState.DEPARTING in observedStates)
        assertTrue("Logistics fleets must complete real deliveries", manager.totalDeliveriesCompleted >= 3)
    }

    @Test
    fun nightSecuritySpotlightsSyncWithDayNightCycleAndRotateSmoothly() {
        val security = NightSecuritySystem()
        assertTrue("Must have at least 8 perimeter/HQ/Gate rotating spotlights", security.spotlights.size >= 8)

        // Daytime: strictly OFF
        security.update(0.1f, nightFactor = 0.05f)
        assertFalse("Spotlights must remain OFF during daytime", security.isNightSecurityActive)
        assertEquals(0, security.activeSpotlightCount())
        assertTrue(security.getNearestActiveSpotlights(0f, 0f).isEmpty())

        // Nighttime: automatically ON and sweeping smoothly
        security.update(0.1f, nightFactor = 0.85f)
        assertTrue("Spotlights must automatically activate at night", security.isNightSecurityActive)
        assertEquals(security.spotlights.size, security.activeSpotlightCount())
        val initialYaws = security.spotlights.map { it.currentYawDeg }

        repeat(40) { security.update(0.1f, nightFactor = 0.90f) }
        val movedCount = security.spotlights.indices.count { i ->
            abs(security.spotlights[i].currentYawDeg - initialYaws[i]) > 5f
        }
        assertEquals("All spotlights must rotate smoothly across perimeter", security.spotlights.size, movedCount)

        val nearest = security.getNearestActiveSpotlights(0f, 118f, maxCount = 2)
        assertEquals("Nearest 2 active spotlights must be supplied to shader", 2, nearest.size)
    }

    @Test
    fun expandedPersonnelDenseFormationAndBarracksDoorwayRoutingWorkCleanly() {
        val npcManager = NpcSoldierManager().apply { populateBaseSoldiers() }
        val fleet = DrivableVehicleManager().apply { populateFleet() }

        // 1. Exact Update 16 organized base population (160 characters across 10 exact units)
        assertEquals("Base personnel must be exact 160 organized characters", 160, npcManager.soldiers.size)
        assertEquals("All 10 military units must be populated", 10, npcManager.soldiers.map { it.unitId }.toSet().size)
        assertEquals("Unit 9 Night Security must have 11 personnel (10 guards + 1 commander)", 11, npcManager.soldiers.count { it.unitId == BaseUnitId.NIGHT_SECURITY })
        assertTrue(
            "Night security personnel must carry active flashlights at night",
            npcManager.soldiers.count { it.carriesFlashlightAtNight } >= 10
        )

        // 2. Dense, gap-free Morning Formation grid with zero slot overlaps
        val formation = MorningFormationCoordinator()
        formation.update(
            dt = 0.1f,
            worldTime = 1f,
            isMorningWindow = true,
            isNightTime = false,
            playerX = 0f,
            playerZ = 10f,
            soldiers = npcManager.soldiers,
            colliders = emptyList(),
            doors = emptyList(),
            vehicles = fleet.vehicles
        )
        val slots = formation.getAssignedSlotsSnapshot()
        assertEquals("Formation must assign all 138 personnel across the 8 military parade squads", 138, slots.size)
        for (i in slots.indices) {
            for (j in i + 1 until slots.size) {
                val dist = hypot(slots[i].x - slots[j].x, slots[i].z - slots[j].z)
                assertTrue("Formation slots must never overlap (dist=$dist)", dist >= 1.40f)
            }
        }
        // Verify contiguous gap-free rows inside each of the 8 military parade unit blocks (10 cols for primary, 5 cols for support)
        for (unit in UnitBarracksRegistry.eightUnitParadeOrder()) {
            val troops = slots.filter { !it.isLeaderSlot && it.unitId == unit }
            val byRowZ = troops.groupBy { Math.round(it.z * 10f) }.toSortedMap()
            val expectedPerRow = if (unit.isPrimaryTeam) 10 else 5
            assertEquals("Unit $unit must form exactly 2 neat rows", 2, byRowZ.size)
            for ((_, rowSlots) in byRowZ) {
                assertEquals("Every row in unit $unit must have $expectedPerRow contiguous soldiers", expectedPerRow, rowSlots.size)
            }
        }

        // 3. Nightly routine keeps night security patrols on active duty while off-duty soldiers reach barracks beds cleanly
        var wt = 0f
        for (tick in 0 until 2400) {
            wt += 0.1f
            npcManager.updateAll(
                dt = 0.1f,
                worldTime = wt,
                playerX = 0f,
                playerY = 0f,
                playerZ = 104f,
                colliders = emptyList(),
                vehicles = fleet.vehicles,
                doors = emptyList(),
                isNightTime = true,
                onSaluteSound = {}
            )
        }
        assertTrue(
            "Nightly routine must enter active night phase",
            npcManager.nightlyRoutine.phase != NightRoutinePhase.DAYTIME
        )
        assertTrue(
            "Night duty guards + security patrols must stay active at night",
            npcManager.nightlyRoutine.onDutyGuardCount >= 11
        )
        assertTrue(
            "Off-duty soldiers must cleanly route through barracks doorways to beds",
            npcManager.nightlyRoutine.sleepingSoldierCount >= 10
        )
    }

    @Test
    fun fourCompartmentFictionalMissileSequenceDeploysJacksAndCyclesBaysCleanly() {
        val controller = TpsController()
        val vehicles = DrivableVehicleManager().apply { populateFleet() }
        val npcs = NpcSoldierManager().apply { populateBaseSoldiers() }

        val missileStation = InteractiveStation(
            id = "missile_console_1",
            label = "Ballistic Launch Console",
            stationType = StationType.MISSILE_CONTROL_CONSOLE,
            interactX = 0f,
            interactY = 0f,
            interactZ = 104f,
            seatX = 0f,
            seatY = 0f,
            seatZ = 104f,
            seatYawDeg = 180f,
            buildingId = "missile_command"
        )
        val stations = listOf(missileStation)

        // Enter Missile Control Console via normal context interaction
        controller.triggerContextInteraction()
        controller.update(0.05f, 0.02f, emptyList(), emptyList(), emptyList(), stations, vehicles, npcs, null, false)
        assertEquals(StationType.MISSILE_CONTROL_CONSOLE, controller.activeStation?.stationType)

        // Select 3 fictional compartments (clamped to 1..4)
        controller.selectMissileCompartmentCount(99)
        assertEquals(4, controller.selectedMissileCompartmentCount)
        controller.selectMissileCompartmentCount(3)
        assertEquals(3, controller.selectedMissileCompartmentCount)

        controller.triggerArmLaunch()
        controller.update(0.05f, 0.05f, emptyList(), emptyList(), emptyList(), stations, vehicles, npcs, null, false)
        assertEquals(LaunchSimPhase.ARMED, controller.launchPhase)

        controller.triggerStartLaunchSim()
        var wt = 0.1f
        val observedBays = HashSet<Int>()
        var maxJackExtend = 0f
        var maxSupportLiftY = 0f
        var sawComplete = false

        for (step in 0 until 950) {
            wt += 0.05f
            controller.update(0.05f, wt, emptyList(), emptyList(), emptyList(), stations, vehicles, npcs, null, false)
            if (controller.launchSupportJackExtend01 > maxJackExtend) maxJackExtend = controller.launchSupportJackExtend01
            if (controller.launchSupportLiftY > maxSupportLiftY) maxSupportLiftY = controller.launchSupportLiftY
            if (controller.launchPhase == LaunchSimPhase.ASCENT) {
                observedBays.add(controller.activeMissileCompartmentIndex)
            }
            if (controller.launchPhase == LaunchSimPhase.COMPLETE) {
                sawComplete = true
                break
            }
        }

        assertEquals("Stabilizer jacks must deploy fully during sequence", 1f, maxJackExtend, 0.01f)
        assertTrue("Carrier support lift must rise smoothly during sequence", maxSupportLiftY >= 0.30f)
        assertEquals("All 3 selected fictional bays must cycle sequentially", setOf(1, 2, 3), observedBays)
        assertTrue("Sequence must return and complete cleanly", sawComplete)
        assertEquals("Jacks must retract cleanly after RETURN", 0f, controller.launchSupportJackExtend01, 0.01f)
    }

    @Test
    fun cinematicStartupIntroProgressesSkipsPersistsSettingAndNeverReplaysOnReturn() {
        val context = FakePrefsContext()

        // 1. Intro camera pose smoothly converges into Main Menu pose at progress=1.0
        val introStart = MainMenuCameraRig.evaluateIntroPose(0f, isRtl = false, staticColliders = emptyList())
        val introEnd = MainMenuCameraRig.evaluateIntroPose(1f, isRtl = false, staticColliders = emptyList())
        val menuStart = MainMenuCameraRig.evaluatePose(0f, isRtl = false, staticColliders = emptyList())
        assertTrue("Intro camera must stay safely clear above Main Gate and walls", introStart.camY >= 12.0f)
        assertEquals(menuStart.camX, introEnd.camX, 0.15f)
        assertEquals(menuStart.camY, introEnd.camY, 0.15f)
        assertEquals(menuStart.camZ, introEnd.camZ, 0.15f)

        // 2. Cold launch with intro enabled starts in INTRO_CINEMATIC, Skip enters MAIN_MENU
        val vm = BaseSimulationViewModel()
        vm.initGameProgress(SavedGameProgress(introCinematicEnabled = true))
        assertEquals(AppScreenMode.INTRO_CINEMATIC, vm.uiState.value.screenMode)
        assertTrue(vm.tpsController.isIntroCinematicActive)

        vm.skipOrFinishIntro()
        assertEquals(AppScreenMode.MAIN_MENU, vm.uiState.value.screenMode)
        assertFalse(vm.tpsController.isIntroCinematicActive)

        // 3. Continuing to gameplay and returning to Main Menu NEVER replays intro
        vm.continueGame()
        assertEquals(AppScreenMode.GAMEPLAY, vm.uiState.value.screenMode)
        vm.returnToMainMenu()
        assertEquals(AppScreenMode.MAIN_MENU, vm.uiState.value.screenMode)
        assertFalse(vm.tpsController.isIntroCinematicActive)

        // 4. Disabling intro persists via GameProgressPreferences and skips straight to MAIN_MENU on next launch
        GameProgressPreferences.saveSettingsOnly(context, GraphicsQuality.HIGH, isAudioMuted = false, introCinematicEnabled = false)
        val loaded = GameProgressPreferences.load(context)
        assertFalse("Disabled intro setting must persist", loaded.introCinematicEnabled)

        val vm2 = BaseSimulationViewModel()
        vm2.initGameProgress(loaded)
        assertEquals(AppScreenMode.MAIN_MENU, vm2.uiState.value.screenMode)
        assertFalse(vm2.tpsController.isIntroCinematicActive)
    }

    @Test
    fun phase10BilingualLocalizationHasFullParity() {
        val en = LocalizedStrings.forLanguage(AppLanguage.ENGLISH).p10
        val ar = LocalizedStrings.forLanguage(AppLanguage.ARABIC).p10

        assertTrue(en.introSkipBtn.isNotBlank() && ar.introSkipBtn.isNotBlank())
        assertTrue(en.settingIntroLabel.isNotBlank() && ar.settingIntroLabel.isNotBlank())
        assertTrue(en.missileCompartmentsLabel.isNotBlank() && ar.missileCompartmentsLabel.isNotBlank())
        assertTrue(en.cmdLogisticsTitle.isNotBlank() && ar.cmdLogisticsTitle.isNotBlank())
        assertTrue(en.cmdNightSpotlightsTitle.isNotBlank() && ar.cmdNightSpotlightsTitle.isNotBlank())
    }
}
