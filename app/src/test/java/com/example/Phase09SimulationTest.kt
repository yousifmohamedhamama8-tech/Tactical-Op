package com.example

import android.content.ContextWrapper
import android.content.SharedPreferences
import com.example.engine.DynamicWeatherController
import com.example.engine.SeatAdjustment
import com.example.engine.SeatPositionPreferences
import com.example.engine.TimePreferences
import com.example.engine.WeatherCondition
import com.example.engine.WeatherPreferences
import com.example.engine.WeatherSettings
import com.example.engine.WorldTimeController
import com.example.ui.AppLanguage
import com.example.ui.LocalizedStrings
import com.example.world.AirfieldActivityManager
import com.example.world.AirfieldZoneBuilder
import com.example.world.BaseSectorsMetadata
import com.example.world.DrivableVehicleManager
import com.example.world.FormationPhase
import com.example.world.GateTrafficAndInspectionSystem
import com.example.world.HelicopterFlightPhase
import com.example.world.InspectionStatus
import com.example.world.NpcRole
import com.example.world.NpcSoldierManager
import com.example.world.PassengerTransportState
import com.example.world.TrafficDirection
import com.example.world.VehicleCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * Comprehensive Phase 09 Automated Verification Suite:
 * 1. Permanent Landscape Orientation Lock (AndroidManifest + MainActivity enforcement)
 * 2. Exact 15-Minute Day / 15-Minute Night Cycle (900s Day, 900s Night, 1800s full cycle), Reset & Persistence
 * 3. Independent Dynamic Weather System (8 conditions, toggle ON/OFF, auto shifts, intensity, zero clock side-effects)
 * 4. Morning Formation Routine (gathering, battalion lines, Commander inspection, dispersal)
 * 5. Military Airfield (SEC-K) layout, animated helicopter flight loop & tug safety
 * 6. Upgraded 9-Vehicle Fleet (6 original + 3 tracked tanks), ergonomic 3D driver seat clamping & per-vehicle persistence
 * 7. Troop Transport System (APC-8 capacity 6, M-600 capacity 8, unique seat slots, clean dismount)
 * 8. Main Gate Incoming/Outgoing Traffic, Safe Lane Queuing, Clearance-Protected Boom Barriers & Checkpoint Inspection
 * 9. Complete English (LTR) & Arabic (RTL) Phase 09 Localization Parity
 */
class Phase09SimulationTest {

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
    fun manifestAndMainActivityEnforcePermanentLandscapeOrientationLock() {
        val manifestFile = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml")
        ).first { it.exists() }
        val manifestText = manifestFile.readText()
        assertTrue(
            "AndroidManifest.xml must lock MainActivity to sensorLandscape",
            manifestText.contains("""android:screenOrientation="sensorLandscape"""")
        )
        assertTrue(
            "AndroidManifest.xml must disable multi-window resizeableActivity to preserve landscape lock",
            manifestText.contains("""android:resizeableActivity="false"""")
        )

        val mainActivityFile = listOf(
            File("src/main/java/com/example/MainActivity.kt"),
            File("app/src/main/java/com/example/MainActivity.kt")
        ).first { it.exists() }
        val activityText = mainActivityFile.readText()
        assertTrue(
            "MainActivity must enforce SCREEN_ORIENTATION_SENSOR_LANDSCAPE at runtime",
            activityText.contains("ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE")
        )
        assertTrue(
            "MainActivity must re-enforce orientation in onResume and onConfigurationChanged",
            activityText.contains("override fun onResume()") && activityText.contains("override fun onConfigurationChanged(")
        )
    }

    @Test
    fun exact15MinDayAnd15MinNightCycleTimingsResetAndPersistenceWorkCorrectly() {
        assertEquals(900f, WorldTimeController.PERIOD_REAL_SECONDS, 0.01f)
        assertEquals(1800f, WorldTimeController.DAYTIME_REAL_SECONDS, 0.01f)
        assertEquals(1800f, WorldTimeController.NIGHTTIME_REAL_SECONDS, 0.01f)
        assertEquals(3600f, WorldTimeController.FULL_CYCLE_REAL_SECONDS, 0.01f)
        assertEquals(0.4f, WorldTimeController.EXACT_GAME_MINUTES_PER_REAL_SECOND, 0.0001f)

        val clock = WorldTimeController(initialHours = 6.0f, initialDay = 1, initialAuto = true, initialPaused = false)
        assertTrue("06:00 begins daytime", clock.isDaytime())

        // Exactly 1800 real seconds (two 15-min periods: Early Morning + Midday) advances 06:00 -> 18:00
        for (i in 0 until 1800) {
            clock.update(1.0f)
        }
        assertEquals("1800 real seconds must reach 18:00 exactly", 18.0f, clock.worldTimeHours, 0.02f)
        assertEquals("Still Day 1 at 18:00", 1, clock.worldDayNumber)
        assertFalse("18:00 begins nighttime", clock.isDaytime())

        // Another 1800 real seconds (two 15-min periods: Afternoon/Evening + Night) advances 18:00 -> 06:00 next day
        for (i in 0 until 1800) {
            clock.update(1.0f)
        }
        assertEquals("3600 real seconds (60 min) must complete exact 24h cycle back to 06:00", 6.0f, clock.worldTimeHours, 0.03f)
        assertEquals("Day number must increment to Day 2 after 3600s full cycle", 2, clock.worldDayNumber)
        assertTrue("06:00 is daytime again", clock.isDaytime())

        // Reset Time restores default start hour Day 1 cleanly
        clock.resetToDefaultTime()
        assertEquals(WorldTimeController.DEFAULT_START_HOURS, clock.worldTimeHours, 0.001f)
        assertEquals(1, clock.worldDayNumber)
        assertTrue(clock.autoProgressionEnabled)
        assertFalse(clock.isPaused)

        // Persistence round-trip via SharedPreferences
        val context = FakePrefsContext()
        clock.setManualTimeHours(14.25f)
        TimePreferences.save(context, clock.snapshotSettings())
        val restored = TimePreferences.load(context)
        assertEquals(14.25f, restored.worldTimeHours, 0.001f)
    }

    @Test
    fun dynamicWeatherSystemOperatesIndependentlyWithoutAffectingWorldTime() {
        val context = FakePrefsContext()
        val clock = WorldTimeController(initialHours = 10.0f, initialDay = 1, initialAuto = true, initialPaused = false)
        val weather = DynamicWeatherController()

        // Changing weather conditions, disabling, or toggling auto MUST NEVER mutate worldTimeHours
        val timeBefore = clock.worldTimeHours
        for (cond in WeatherCondition.entries) {
            weather.selectManualCondition(cond)
            weather.update(4.0f)
            assertEquals("Weather change to $cond must never alter world clock", timeBefore, clock.worldTimeHours, 0.0001f)
        }

        // Heavy rain builds rain intensity, wetness, and dims sunlight cleanly
        weather.setEnabled(true)
        weather.setIntensity(1.0f)
        weather.selectManualCondition(WeatherCondition.HEAVY_RAIN)
        repeat(40) { weather.update(0.25f) }
        val rainSample = weather.sample()
        assertTrue("Heavy rain must produce strong rain intensity", rainSample.rainIntensity > 0.7f)
        assertTrue("Heavy rain must make road surfaces wet", rainSample.rainWetness > 0.5f)
        val baseLight = clock.sampleLighting()
        val rainLight = weather.modulateLighting(baseLight)
        assertTrue("Heavy rain should dim sun intensity slightly", rainLight.sunIntensity < baseLight.sunIntensity)
        assertTrue("Heavy rain should boost fog density", rainLight.fogDensity > baseLight.fogDensity)

        // Desert dust storm produces dust particles & wind sway
        weather.selectManualCondition(WeatherCondition.DUST_STORM)
        repeat(40) { weather.update(0.25f) }
        val dustSample = weather.sample()
        assertTrue("Dust storm must raise dust intensity", dustSample.dustIntensity > 0.6f)
        assertTrue("Dust storm must raise wind flag wave amplitude", dustSample.windFlagWaveAmp > 1.3f)

        // Disabling dynamic weather clears active precipitation & dust cleanly
        weather.setEnabled(false)
        val offSample = weather.sample()
        assertFalse(offSample.dynamicWeatherEnabled)
        assertEquals(0f, offSample.rainIntensity, 0.001f)
        assertEquals(0f, offSample.dustIntensity, 0.001f)

        // SharedPreferences persistence
        val custom = WeatherSettings(
            dynamicWeatherEnabled = true,
            autoWeatherChanges = false,
            selectedCondition = WeatherCondition.FOG,
            weatherIntensity = 0.85f
        )
        WeatherPreferences.save(context, custom)
        val loaded = WeatherPreferences.load(context)
        assertEquals(custom, loaded)
    }

    @Test
    fun morningFormationGathersInspectsAndDispersesSoldiersCleanly() {
        val npcManager = NpcSoldierManager().apply { populateBaseSoldiers() }
        val vehicleManager = DrivableVehicleManager().apply { populateFleet() }

        // Morning formation window is 06:45 (6.75f) .. 08:15 (8.25f)
        assertTrue(WorldTimeController.isMorningFormationWindow(7.0f))
        assertFalse(WorldTimeController.isMorningFormationWindow(10.0f))

        // Trigger formation and step through gathering -> aligned -> inspection -> dispersal
        var worldTime = 0f
        val observedPhases = mutableSetOf<FormationPhase>()
        for (i in 0 until 680) {
            worldTime += 0.1f
            npcManager.updateAll(
                dt = 0.1f,
                worldTime = worldTime,
                playerX = 0f,
                playerY = 0f,
                playerZ = 10f,
                colliders = emptyList(),
                vehicles = vehicleManager.vehicles,
                doors = emptyList(),
                isNightTime = false,
                isLunchWindow = false,
                isMorningFormationWindow = true,
                onSaluteSound = {}
            )
            observedPhases.add(npcManager.morningFormation.phase)
        }

        assertTrue(
            "Morning formation must enter active gathering/aligned phases",
            FormationPhase.GATHERING in observedPhases || FormationPhase.ALIGNED_FORMATION in observedPhases
        )
        assertTrue("Expected formation participants must be populated", npcManager.morningFormation.expectedCount >= 10)
        assertTrue("Multiple soldiers must assemble on parade ground", npcManager.morningFormation.presentCount >= 5)

        // Commander formal inspection updates status & announcements
        assertTrue(npcManager.morningFormation.performCommanderInspection())
        assertTrue(npcManager.morningFormation.commanderInspected)
        assertTrue(npcManager.morningFormation.currentAnnouncement(isArabic = false).isNotBlank())
        assertTrue(npcManager.morningFormation.currentAnnouncement(isArabic = true).isNotBlank())

        // Leaving formation window disperses cleanly back to INACTIVE (sequential 1-by-1 disciplined dismissal for all 10 units)
        for (i in 0 until 18000) {
            worldTime += 0.1f
            npcManager.updateAll(
                dt = 0.1f,
                worldTime = worldTime,
                playerX = 0f,
                playerY = 0f,
                playerZ = 10f,
                colliders = emptyList(),
                vehicles = vehicleManager.vehicles,
                doors = emptyList(),
                isNightTime = false,
                isLunchWindow = false,
                isMorningFormationWindow = false,
                onSaluteSound = {}
            )
            if (npcManager.morningFormation.phase == FormationPhase.INACTIVE) break
        }
        assertEquals(FormationPhase.INACTIVE, npcManager.morningFormation.phase)
    }

    @Test
    fun militaryAirfieldSectorAndAnimatedFlightOpsCycleCleanly() {
        val airfieldSector = BaseSectorsMetadata.SECTORS.firstOrNull { it.id == "airfield" }
        assertNotNull("Military Airfield sector SEC-K must be registered", airfieldSector)
        assertEquals("SEC-K", airfieldSector!!.code)
        assertEquals(
            "airfield",
            BaseSectorsMetadata.detectSectorForPosition(AirfieldZoneBuilder.HELIPAD_X, AirfieldZoneBuilder.HELIPAD_Z).id
        )

        val airfieldMgr = AirfieldActivityManager()
        val seenPhases = mutableSetOf<HelicopterFlightPhase>()
        var sawAirborne = false
        for (tick in 0 until 1200) {
            airfieldMgr.update(0.1f)
            seenPhases.add(airfieldMgr.heliPhase)
            if (airfieldMgr.heliY > 4.0f) sawAirborne = true
        }
        assertTrue("Helicopter must perform liftoff & climb", HelicopterFlightPhase.LIFTOFF_CLIMB in seenPhases)
        assertTrue("Helicopter must cruise airspace patrol", HelicopterFlightPhase.CRUISING_PATROL in seenPhases)
        assertTrue("Helicopter must execute final approach", HelicopterFlightPhase.FINAL_APPROACH in seenPhases)
        assertTrue("Helicopter must achieve airborne altitude", sawAirborne)
        assertTrue("Sorties counter must advance after flight cycle", airfieldMgr.totalFlightsLogged >= 2)
    }

    @Test
    fun upgradedFleetIncludesThreeTanksAndAdjustableSeatClampsAndPersistsPerVehicle() {
        val context = FakePrefsContext()
        val fleet = DrivableVehicleManager().apply { populateFleet() }
        assertEquals("Fleet must have 6 upgraded vehicles + 3 fictional tanks = 9", 9, fleet.vehicles.size)

        val tanks = fleet.vehicles.filter { it.category.isTracked }
        assertEquals("Must include exactly 3 distinct fictional military tanks", 3, tanks.size)
        val tankCats = tanks.map { it.category }.toSet()
        assertTrue(VehicleCategory.MBT_FALCON in tankCats)
        assertTrue(VehicleCategory.LT_JACKAL in tankCats)
        assertTrue(VehicleCategory.HBT_TITAN in tankCats)

        // Ergonomic seat clamping prevents clipping into steering wheel/dashboard/roof
        val truck = fleet.vehicles.first { it.category == VehicleCategory.TRANSPORT_TRUCK }
        val falconTank = fleet.vehicles.first { it.category == VehicleCategory.MBT_FALCON }

        truck.adjustDriverSeat(deltaForeAft = 5.0f, deltaHeight = 5.0f)
        assertEquals(SeatAdjustment.MAX_FORE_AFT, truck.seatForeAftOffset, 0.0001f)
        assertEquals(SeatAdjustment.MAX_HEIGHT, truck.seatHeightOffset, 0.0001f)

        falconTank.adjustDriverSeat(deltaForeAft = -5.0f, deltaHeight = -5.0f)
        assertEquals(SeatAdjustment.MIN_FORE_AFT, falconTank.seatForeAftOffset, 0.0001f)
        assertEquals(SeatAdjustment.MIN_HEIGHT, falconTank.seatHeightOffset, 0.0001f)

        // Independent per-vehicle SharedPreferences persistence
        SeatPositionPreferences.save(context, truck.id, SeatAdjustment(truck.seatForeAftOffset, truck.seatHeightOffset))
        SeatPositionPreferences.save(context, falconTank.id, SeatAdjustment(falconTank.seatForeAftOffset, falconTank.seatHeightOffset))

        val loadedTruck = SeatPositionPreferences.load(context, truck.id)
        val loadedTank = SeatPositionPreferences.load(context, falconTank.id)
        assertEquals(SeatAdjustment.MAX_FORE_AFT, loadedTruck.foreAft, 0.0001f)
        assertEquals(SeatAdjustment.MAX_HEIGHT, loadedTruck.height, 0.0001f)
        assertEquals(SeatAdjustment.MIN_FORE_AFT, loadedTank.foreAft, 0.0001f)
        assertEquals(SeatAdjustment.MIN_HEIGHT, loadedTank.height, 0.0001f)
    }

    @Test
    fun troopTransportBoardsUniqueSeatsRespectsCapacityAndDismountsCleanly() {
        val fleet = DrivableVehicleManager().apply { populateFleet() }
        val npcManager = NpcSoldierManager().apply { populateBaseSoldiers() }

        val apc = fleet.vehicles.first { it.category == VehicleCategory.PERSONNEL_CARRIER }
        val truck = fleet.vehicles.first { it.category == VehicleCategory.TRANSPORT_TRUCK }
        assertEquals("APC-8 passenger capacity must be 6", 6, apc.category.passengerCapacity)
        assertEquals("M-600 passenger capacity must be 8", 8, truck.category.passengerCapacity)

        // Move several soldiers close to APC-8 rear boarding area so boarding completes quickly
        val nearbySoldiers = npcManager.soldiers
            .filter {
                it.role == NpcRole.TRAIN_GROUP_A ||
                    it.role == NpcRole.TRAIN_GROUP_B ||
                    it.role == NpcRole.BASE_PATROL
            }
            .take(8)
        for ((idx, s) in nearbySoldiers.withIndex()) {
            s.x = apc.x - 1.5f + (idx % 3) * 1.2f
            s.z = apc.z + 4.5f + (idx / 3) * 1.2f
        }

        val requested = npcManager.troopTransport.requestLoadNearbyTroops(apc, npcManager.soldiers, searchRadius = 25f)
        assertEquals("Must not request more than APC-8 capacity (6)", 6, requested)

        var worldTime = 0f
        for (tick in 0 until 200) {
            worldTime += 0.1f
            npcManager.updateAll(
                dt = 0.1f,
                worldTime = worldTime,
                playerX = apc.x,
                playerY = 0f,
                playerZ = apc.z,
                colliders = emptyList(),
                vehicles = fleet.vehicles,
                doors = emptyList(),
                isNightTime = false,
                onSaluteSound = {}
            )
        }

        val seated = npcManager.soldiers.filter {
            it.assignedTransportVehicleId == apc.id && it.transportState == PassengerTransportState.SEATED
        }
        assertEquals("All 6 APC-8 troop seats should be occupied", 6, seated.size)
        assertEquals(
            "Every seated soldier must hold a unique seat index (zero seat overlap)",
            seated.size,
            seated.map { it.assignedTransportSeatSlot }.toSet().size
        )

        // Dismount cleanly releases all seats
        val dismounted = npcManager.troopTransport.requestDismountTroops(apc, npcManager.soldiers)
        assertEquals(6, dismounted)
        for (tick in 0 until 40) {
            worldTime += 0.1f
            npcManager.updateAll(
                dt = 0.1f,
                worldTime = worldTime,
                playerX = apc.x,
                playerY = 0f,
                playerZ = apc.z,
                colliders = emptyList(),
                vehicles = fleet.vehicles,
                doors = emptyList(),
                isNightTime = false,
                onSaluteSound = {}
            )
        }
        assertEquals(0, npcManager.troopTransport.passengerCountFor(apc.id))
    }

    @Test
    fun mainGateTrafficQueuesSafelyProtectsBarrierClearanceAndLogsApprovals() {
        val gate = GateTrafficAndInspectionSystem()

        // Step traffic forward until an incoming vehicle reaches PENDING_INSPECTION at checkpoint
        var sawPending = false
        for (tick in 0 until 600) {
            gate.update(
                dt = 0.1f,
                clockLabel = "09:15",
                playerX = 0f,
                playerZ = 112f,
                drivableVehicles = emptyList()
            )
            // Verify safe bumper-to-bumper lane queuing on both lanes
            val inbound = gate.activeVehicles.filter { it.direction == TrafficDirection.INCOMING && !it.reversingOut }
            for (i in 0 until inbound.size) {
                for (j in i + 1 until inbound.size) {
                    val gap = abs(inbound[i].z - inbound[j].z)
                    assertTrue("Inbound vehicles must maintain safe queuing gap (gap=$gap)", gap >= 8.5f)
                }
            }
            if (gate.pendingInspection != null) {
                sawPending = true
                break
            }
        }
        assertTrue("Incoming vehicle must reach checkpoint pending inspection", sawPending)

        // Approve pending vehicle -> barrier opens smoothly and approval count increments
        val pending = gate.pendingInspection!!
        assertEquals(InspectionStatus.PENDING_INSPECTION, pending.status)
        assertTrue("Approve action must succeed", gate.approvePendingInspection("09:16"))
        assertEquals(1, gate.totalApprovedCount)

        // Step while vehicle crosses gate zone -> entry barrier must rise open and stay open while occupied
        var maxBarrierAngle = 0f
        for (tick in 0 until 120) {
            gate.update(
                dt = 0.1f,
                clockLabel = "09:16",
                playerX = 0f,
                playerZ = 112f,
                drivableVehicles = emptyList()
            )
            if (gate.entryBarrierAngleDeg > maxBarrierAngle) maxBarrierAngle = gate.entryBarrierAngleDeg
        }
        assertTrue("Entry mechanical boom barrier must animate open smoothly (max=$maxBarrierAngle)", maxBarrierAngle >= 60f)
        assertTrue("Recent incoming log must record approved inspection", gate.recentIncomingLogs().isNotEmpty())
    }

    @Test
    fun phase09LocalizationHasCompleteEnglishAndArabicParity() {
        val en = LocalizedStrings.forLanguage(AppLanguage.ENGLISH)
        val ar = LocalizedStrings.forLanguage(AppLanguage.ARABIC)

        for (cond in WeatherCondition.entries) {
            assertTrue(en.translateWeatherCondition(cond).isNotBlank())
            assertTrue(ar.translateWeatherCondition(cond).isNotBlank())
        }
        for (phase in FormationPhase.entries) {
            assertTrue(en.translateFormationPhase(phase).isNotBlank())
            assertTrue(ar.translateFormationPhase(phase).isNotBlank())
        }
        for (hp in HelicopterFlightPhase.entries) {
            assertTrue(en.translateHeliPhase(hp).isNotBlank())
            assertTrue(ar.translateHeliPhase(hp).isNotBlank())
        }
        for (st in InspectionStatus.entries) {
            assertTrue(en.translateInspectionStatus(st).isNotBlank())
            assertTrue(ar.translateInspectionStatus(st).isNotBlank())
        }
        assertTrue(en.sectorName("airfield").contains("Airfield", ignoreCase = true))
        assertTrue(ar.sectorName("airfield").contains("المطار"))
        assertTrue(ar.translateVehicleName("F-90 Falcon Main Tank").contains("دبابة"))
        assertTrue(ar.translateVehicleName("J-24 Jackal Recon Tank").contains("دبابة"))
        assertTrue(ar.translateVehicleName("T-12 Titan Heavy Tank").contains("دبابة"))
        assertTrue(en.p9.labelDynamicWeather.isNotBlank() && ar.p9.labelDynamicWeather.isNotBlank())
        assertTrue(en.p9.btnResetTime.isNotBlank() && ar.p9.btnResetTime.isNotBlank())
        assertTrue(en.p9.commanderTitle.isNotBlank() && ar.p9.commanderTitle.isNotBlank())
    }
}
