package com.example

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import com.example.engine.AABB
import com.example.engine.DynamicWeatherController
import com.example.engine.GameProgressPreferences
import com.example.engine.GraphicsQuality
import com.example.engine.HudActionDebouncer
import com.example.engine.HudButtonAction
import com.example.engine.HudCustomLayout
import com.example.engine.HudLayoutPreferences
import com.example.engine.IntroPlayMode
import com.example.engine.SavedGameProgress
import com.example.engine.WeatherCondition
import com.example.engine.WeatherPreferences
import com.example.engine.WeatherSettings
import com.example.ui.AppLanguage
import com.example.ui.BaseSimulationViewModel
import com.example.ui.HudPanel
import com.example.ui.IntroTimelineEvaluator
import com.example.ui.LocalizedStrings
import com.example.ui.Update12Strings
import com.example.world.BaseMaintenanceEventsSystem
import com.example.world.BaseNavigationGraph
import com.example.world.BaseUnitId
import com.example.world.BreakdownEventType
import com.example.world.CommandHqOperationsSystem
import com.example.world.CommandMeetingState
import com.example.world.CommandMeetingTopic
import com.example.world.DailyRoutinePhase
import com.example.world.DailySoldierLifeCoordinator
import com.example.world.DoorMotionType
import com.example.world.ElectricalGridStatus
import com.example.world.InteractiveDoor
import com.example.world.LogisticsTrafficManager
import com.example.world.LogisticsVehicleState
import com.example.world.MaintenanceEventFrequency
import com.example.world.MaintenanceEventStatus
import com.example.world.MorningFormationCoordinator
import com.example.world.NpcSoldierManager
import com.example.world.TrainingGroupType
import com.example.world.WorldExpansionTownsBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * IRON BASE — Major Update 12 Comprehensive Pure-JVM Verification Suite.
 *
 * Covers every Update 12 pillar deterministically without requiring an emulator, OpenGL context, or network downloads:
 * 1. Dual pedestrian & vehicle routing + pedestrian-only zone protection
 * 2. Repaired soldier summoning, formation destinations & 3-minute auto-dismissal
 * 3. Industrial roll-up factory doors (proximity auto-open, auto-close, manual lock)
 * 4. Reverse bay parking maneuver + reverse lights + zero slot conflicts
 * 5. World expansion (3 surrounding towns, regional highway corridors, swimming pool & weightlifting pad)
 * 6. 5-phase daily soldier routine & 5 midday training groups
 * 7. Command HQ meetings, official visits & media photographers
 * 8. Dynamic maintenance & electrical power outage -> backup generator -> repair -> restoration
 * 9. Physical weather (independent rain/wind scales, puddle coverage, reset & persistence)
 * 10. 7-option Pause Menu ViewModel routing, 4-tab Settings, HUD safe duplicator & debouncer
 * 11. 5-scene zero-empty-frame startup intro & IntroPlayMode (Every Launch / First Launch Only / Disabled)
 * 12. About the Game & real BuildConfig version (EN + AR, zero development phase labels)
 */
class Update12SimulationTest {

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

    private fun createInMemoryContext(): Context {
        val store = HashMap<String, SharedPreferences>()
        return object : ContextWrapper(null) {
            override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences {
                val key = name ?: "default"
                return store.getOrPut(key) { InMemorySharedPreferences() }
            }
        }
    }

    @Test
    fun `1 dual pedestrian and vehicle routing keeps vehicles out of pedestrian zones`() {
        assertTrue(BaseNavigationGraph.isPedestrianOnlyZone(0f, 12f)) // Parade Plaza
        assertTrue(BaseNavigationGraph.isPedestrianOnlyZone(-86f, 3f)) // Barracks Courtyard
        assertTrue(BaseNavigationGraph.isPedestrianOnlyZone(-104f, 92f)) // Swimming Pool / Gym Pad
        assertFalse(BaseNavigationGraph.isPedestrianOnlyZone(44f, 48f)) // Main road intersection

        val pedRoute = BaseNavigationGraph.computePedestrianRoute(-86f, 3f, 0f, -18f)
        assertTrue("Pedestrian route should be non-empty", pedRoute.isNotEmpty())
        assertEquals(0f, pedRoute.last().first, 0.01f)
        assertEquals(-18f, pedRoute.last().second, 0.01f)

        val vehRoute = BaseNavigationGraph.computeVehicleRoadRoute(44f, 48f, -44f, -44f)
        assertTrue("Vehicle route should be non-empty", vehRoute.isNotEmpty())
        for (i in 0 until vehRoute.size - 1) {
            val pt = vehRoute[i]
            assertFalse(
                "Intermediate vehicle waypoint (${pt.first}, ${pt.second}) entered pedestrian-only zone",
                BaseNavigationGraph.isPedestrianOnlyZone(pt.first, pt.second)
            )
        }
    }

    @Test
    fun `2 soldier summoning assigns parade slots and respects 3-minute away auto-dismissal`() {
        val npcMgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        val formation = MorningFormationCoordinator()
        formation.summonUnits(setOf(BaseUnitId.BASE_SECURITY, BaseUnitId.TRAINING), npcMgr.soldiers)

        assertTrue(formation.isCommanderSummonActive)
        assertTrue(formation.expectedCount > 0)

        // Simulate commander standing far away from Parade Ground for slightly over 180s
        repeat(1850) {
            formation.update(
                dt = 0.1f,
                worldTime = 11.0f,
                isMorningWindow = false,
                isNightTime = false,
                playerX = 180f,
                playerZ = 180f,
                soldiers = npcMgr.soldiers,
                colliders = emptyList(),
                doors = emptyList(),
                vehicles = emptyList()
            )
        }
        assertFalse(
            "Summon should auto-dismiss after 3 real minutes with commander absent",
            formation.isCommanderSummonActive
        )
    }

    @Test
    fun `3 industrial roll-up factory doors open on proximity, auto-close, and toggle manually`() {
        val factoryDoor = InteractiveDoor(
            id = "weapons_factory_door",
            buildingLabel = "WEAPONS FACTORY",
            centerX = -22f,
            centerY = 0.2f,
            centerZ = -72.08f,
            yawDeg = 0f,
            leftHingeX = -24.3f,
            leftHingeZ = -72.08f,
            rightHingeX = -19.7f,
            rightHingeZ = -72.08f,
            closedCollider = AABB(-24.3f, 0.2f, -72.35f, -19.7f, 4.0f, -71.75f),
            motionType = DoorMotionType.INDUSTRIAL_ROLLUP,
            doorWidth = 4.6f,
            doorHeight = 3.8f
        )

        assertEquals(DoorMotionType.INDUSTRIAL_ROLLUP, factoryDoor.motionType)
        assertTrue(factoryDoor.blocksMovement())

        // Proximity auto-open with 1.5s hold
        factoryDoor.requestPassageOpen(holdSec = 1.5f)
        repeat(10) { factoryDoor.update(0.1f) }
        assertTrue("Factory shutter should open cleanly", factoryDoor.openFraction > 0.7f)
        assertFalse("Open factory shutter must not block passage", factoryDoor.blocksMovement())

        // After hold expires, shutter closes smoothly
        repeat(30) { factoryDoor.update(0.1f) }
        assertFalse("Factory shutter should auto-close after hold expires", factoryDoor.isOpen)
        assertEquals(0f, factoryDoor.openFraction, 0.01f)

        // Manual toggle locks open until toggled again
        factoryDoor.toggleManual()
        repeat(20) { factoryDoor.update(0.1f) }
        assertTrue(factoryDoor.isOpen)
        assertTrue(factoryDoor.manuallyLockedOpen)
        assertEquals(1f, factoryDoor.openFraction, 0.01f)
    }

    @Test
    fun `4 logistics fleet performs reverse bay parking with reverse lights and zero slot conflicts`() {
        val manager = LogisticsTrafficManager()
        val testVeh = manager.vehicles.first()
        testVeh.state = LogisticsVehicleState.REVERSING_INTO_BAY
        testVeh.isReversing = true
        testVeh.reverseLightsOn = true
        testVeh.stateTimerSec = 2.5f
        testVeh.x = 70f
        testVeh.z = 56f
        testVeh.reverseTargetX = 70f
        testVeh.reverseTargetZ = 52.5f
        testVeh.reverseTargetYawDeg = 0f

        manager.update(dt = 0.05f, playerX = 0f, playerZ = 104f, playerVehicles = emptyList())
        assertTrue("Reverse lights should remain illuminated while reversing", testVeh.reverseLightsOn)
        assertTrue("Vehicle should report isReversing while backing in", testVeh.isReversing)

        // Complete the reverse maneuver
        repeat(60) {
            manager.update(dt = 0.05f, playerX = 0f, playerZ = 104f, playerVehicles = emptyList())
        }
        assertTrue("At least one reverse maneuver should be completed", testVeh.reverseManeuversCompleted >= 1)
        assertFalse("Reverse lights should turn off after docking", testVeh.reverseLightsOn)
        assertFalse("Zero parking slot conflicts allowed", manager.hasAnySlotConflict())
    }

    @Test
    fun `5 world expansion exposes 3 towns, bilingual names, aquatics pool, gym pad, and safe exterior exclusion`() {
        assertTrue(WorldExpansionTownsBuilder.TOWNS.size >= 3)

        for (town in WorldExpansionTownsBuilder.TOWNS) {
            assertEquals(town.nameEn, WorldExpansionTownsBuilder.nearestTownName(town.cx, town.cz, isArabic = false))
            assertEquals(town.nameAr, WorldExpansionTownsBuilder.nearestTownName(town.cx, town.cz, isArabic = true))
            assertTrue(
                "Town ${town.nameEn} must be protected from desert rock spawns",
                WorldExpansionTownsBuilder.isInsideTownOrRegionalCorridor(town.cx, town.cz)
            )
        }
        // Regional highway corridor & far open desert check
        assertTrue(WorldExpansionTownsBuilder.isInsideTownOrRegionalCorridor(0f, 255f))
        assertFalse(WorldExpansionTownsBuilder.isInsideTownOrRegionalCorridor(280f, -200f))

        // Swimming pool & weightlifting pad bounds
        assertTrue(
            WorldExpansionTownsBuilder.SWIMMING_POOL.contains(
                WorldExpansionTownsBuilder.SWIMMING_POOL.centerX,
                WorldExpansionTownsBuilder.SWIMMING_POOL.centerZ
            )
        )
        assertTrue(
            WorldExpansionTownsBuilder.isInsideTownOrRegionalCorridor(
                WorldExpansionTownsBuilder.WEIGHTLIFTING_PAD_X,
                WorldExpansionTownsBuilder.WEIGHTLIFTING_PAD_Z
            )
        )
        assertNull(WorldExpansionTownsBuilder.nearestTownName(0f, 0f, isArabic = false))
    }

    @Test
    fun `6 daily soldier life covers all 5 schedule phases and populates all 5 midday training groups`() {
        val dailyLife = DailySoldierLifeCoordinator()
        assertEquals(DailyRoutinePhase.MORNING_PARADE, dailyLife.phaseForHour(7.0f))
        assertEquals(DailyRoutinePhase.MIDDAY_TRAINING, dailyLife.phaseForHour(10.5f))
        assertEquals(DailyRoutinePhase.AFTERNOON_MEALS_AND_REST, dailyLife.phaseForHour(14.0f))
        assertEquals(DailyRoutinePhase.EVENING_DUTIES, dailyLife.phaseForHour(18.0f))
        assertEquals(DailyRoutinePhase.NIGHT_BARRACKS, dailyLife.phaseForHour(23.0f))

        val npcMgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        repeat(10) {
            dailyLife.update(
                dt = 0.1f,
                worldTimeHours = 10.5f,
                soldiers = npcMgr.soldiers,
                staticColliders = emptyList()
            )
        }

        assertEquals(DailyRoutinePhase.MIDDAY_TRAINING, dailyLife.currentPhase)
        assertTrue("Soldiers should be actively training during midday", dailyLife.totalSoldiersInTraining >= 5)
        val statuses = dailyLife.getTrainingGroupStatuses()
        assertEquals(5, statuses.size)
        for (group in TrainingGroupType.entries) {
            val st = statuses.first { it.group == group }
            assertTrue("Training group ${group.name} must have active participants", st.activeCount > 0)
        }
    }

    @Test
    fun `7 command HQ meetings, official visits, and media photographers operate end-to-end`() {
        val npcMgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        val hqOps = CommandHqOperationsSystem()

        // Start a Command Meeting
        hqOps.startMeeting(CommandMeetingTopic.DAILY_BRIEFING, npcMgr.soldiers)
        val startSnap = hqOps.snapshot()
        assertEquals(CommandMeetingState.ASSEMBLING_LEADERS, startSnap.meetingState)
        assertEquals(CommandMeetingTopic.DAILY_BRIEFING, startSnap.meetingTopic)
        assertTrue(startSnap.invitedLeaderCount > 0)

        // Update for 90s simulated time so distant unit leaders across the base walk to HQ and take seats
        repeat(900) {
            hqOps.update(dt = 0.1f, soldiers = npcMgr.soldiers, worldClockFormatted = "10:15")
        }
        val inSession = hqOps.snapshot()
        assertTrue(
            "Meeting should advance cleanly to IN_SESSION or have seated leaders",
            inSession.meetingState == CommandMeetingState.IN_SESSION || inSession.seatedLeaderCount > 0
        )
        assertTrue(inSession.currentReportEn.isNotBlank())
        assertTrue(inSession.currentReportAr.isNotBlank())

        // Adjourn meeting
        hqOps.endMeeting(npcMgr.soldiers)
        assertEquals(CommandMeetingState.DISPERSING, hqOps.snapshot().meetingState)

        // Official Visitor & Media Photographers: simulate gate check + walk from gate into HQ photographer range
        val visitor = hqOps.triggerOfficialVisit("11:00")
        assertNotNull(hqOps.activeVisitor)
        assertEquals(visitor.id, hqOps.activeVisitor?.id)
        var sawFlash = false
        repeat(550) {
            hqOps.update(dt = 0.1f, soldiers = npcMgr.soldiers, worldClockFormatted = "11:05")
            if (hqOps.snapshot().peakPhotographerFlash > 0.05f) sawFlash = true
        }
        assertEquals(3, hqOps.snapshot().activePhotographersCount)
        assertTrue("Media photographers should trigger camera flashes during official visit", sawFlash)

        hqOps.completeActiveVisit("11:45")
        repeat(600) {
            hqOps.update(dt = 0.1f, soldiers = npcMgr.soldiers, worldClockFormatted = "11:45")
        }
        assertNull(hqOps.activeVisitor)
        assertTrue(hqOps.snapshot().visitorHistory.any { it.id == visitor.id })
    }

    @Test
    fun `8 dynamic power outage activates backup generators, dims lighting, and restores after repair`() {
        val maint = BaseMaintenanceEventsSystem()
        maint.autoEventsEnabled = false
        maint.eventFrequency = MaintenanceEventFrequency.NORMAL

        val event = maint.triggerBreakdown(BreakdownEventType.POWER_OUTAGE, "21:30")
        assertEquals(ElectricalGridStatus.OUTAGE_DETECTED, maint.gridStatus)
        assertEquals(MaintenanceEventStatus.ACTIVE, event.status)

        // Advance 3 seconds -> backup generators must automatically kick in with dimmed emergency lighting
        repeat(30) { maint.update(dt = 0.1f, worldClockFormatted = "21:31") }
        assertEquals(ElectricalGridStatus.BACKUP_GENERATOR_ACTIVE, maint.gridStatus)
        assertTrue(maint.backupGeneratorActive)
        assertTrue(maint.emergencyLightingActive)
        assertTrue(maint.buildingLightMultiplier < 0.7f)

        // Dispatch technician & simulate until repair finishes
        assertTrue(maint.dispatchRepair(event.id))
        repeat(300) { maint.update(dt = 0.1f, worldClockFormatted = "21:45") }

        val snap = maint.snapshot()
        assertEquals(ElectricalGridStatus.NORMAL, snap.gridStatus)
        assertFalse(snap.backupGeneratorActive)
        assertFalse(snap.emergencyLightingActive)
        assertEquals(1.0f, snap.buildingLightMultiplier, 0.01f)
        assertTrue(snap.repairHistory.any { it.id == event.id && it.status == MaintenanceEventStatus.RESOLVED })
    }

    @Test
    fun `9 physical weather scales rain and wind independently, builds puddles, resets, and persists`() {
        val context = createInMemoryContext()
        val weather = DynamicWeatherController(
            WeatherSettings(
                dynamicWeatherEnabled = true,
                autoWeatherChanges = false,
                selectedCondition = WeatherCondition.HEAVY_RAIN,
                weatherIntensity = 1.0f,
                rainIntensityScale = 0.95f,
                windIntensityScale = 0.85f
            )
        )
        repeat(80) { weather.update(dtSeconds = 0.1f) }
        val wetSample = weather.sample()
        assertTrue("Heavy rain should produce strong rain intensity", wetSample.rainIntensity > 0.6f)
        assertTrue("Heavy rain should accumulate road wetness & puddles", wetSample.puddleCoverage > 0.25f)
        assertTrue("Wind scale should elevate wind strength", wetSample.windStrength > 0.35f)

        // Persist & reload via WeatherPreferences
        WeatherPreferences.save(context, weather.snapshotSettings())
        val reloaded = WeatherPreferences.load(context)
        assertEquals(0.95f, reloaded.rainIntensityScale, 0.01f)
        assertEquals(0.85f, reloaded.windIntensityScale, 0.01f)

        // Reset weather returns cleanly to default condition with zero residual rain/puddles
        weather.resetWeather()
        assertEquals(WeatherSettings().selectedCondition, weather.activeCondition)
        assertEquals(0f, weather.rainIntensity, 0.01f)
        assertEquals(0f, weather.puddleCoverage, 0.01f)
    }

    @Test
    fun `10 pause menu routing, HUD safe duplicator (no joystick), debouncer, and persistence`() {
        val context = createInMemoryContext()

        // 1. ViewModel Pause Menu & 4-tab Settings deep-link routing
        val vm = BaseSimulationViewModel()
        vm.togglePanel(HudPanel.PAUSE_MENU)
        assertEquals(HudPanel.PAUSE_MENU, vm.uiState.value.activePanel)

        vm.openSettingsTab(1) // Weather tab
        assertEquals(HudPanel.GRAPHICS, vm.uiState.value.activePanel)
        assertEquals(1, vm.uiState.value.settingsInitialTab)

        vm.togglePanel(HudPanel.ABOUT)
        assertEquals(HudPanel.ABOUT, vm.uiState.value.activePanel)

        // 2. Safe HUD Button Duplicator explicitly excludes JOYSTICK
        assertFalse("JOYSTICK must never be duplicable", HudButtonAction.JOYSTICK.isSafeToDuplicate)
        var layout = HudCustomLayout.DEFAULT.addDuplicate(HudButtonAction.JOYSTICK)
        assertTrue("Adding JOYSTICK duplicate must be ignored", layout.duplicateButtons.isEmpty())

        // Adding safe duplicates works, moves, scales, deletes, persists, and restores defaults
        layout = layout.addDuplicate(HudButtonAction.FIRE).addDuplicate(HudButtonAction.INTERACT)
        assertEquals(2, layout.duplicateButtons.size)
        val fireId = layout.duplicateButtons.first().id
        layout = layout.updateDuplicate(fireId) { it.copy(xFrac = 0.72f, yFrac = 0.44f, scale = 1.2f, alpha = 0.8f) }
        layout = layout.copy(buttonSpacingDp = 12f)

        HudLayoutPreferences.save(context, layout)
        val loaded = HudLayoutPreferences.load(context)
        assertEquals(2, loaded.duplicateButtons.size)
        assertEquals(12f, loaded.buttonSpacingDp, 0.01f)
        assertEquals(0.72f, loaded.duplicateButtons.first().xFrac, 0.01f)

        val afterDelete = loaded.removeDuplicate(fireId)
        assertEquals(1, afterDelete.duplicateButtons.size)

        val restored = afterDelete.restoreOriginal()
        assertTrue(restored.duplicateButtons.isEmpty())
        assertEquals(HudCustomLayout.DEFAULT, restored)

        // 3. Debouncer prevents accidental simultaneous double-triggers within 95ms
        val debouncer = HudActionDebouncer(minIntervalMs = 95L)
        assertTrue(debouncer.allowTrigger(HudButtonAction.FIRE, 1000L))
        assertFalse("Duplicate tap 30ms later must be debounced", debouncer.allowTrigger(HudButtonAction.FIRE, 1030L))
        assertTrue("Different action must not be blocked", debouncer.allowTrigger(HudButtonAction.JUMP, 1035L))
        assertTrue("Same action after >= 95ms must be allowed", debouncer.allowTrigger(HudButtonAction.FIRE, 1110L))
    }

    @Test
    fun `11 five-scene startup intro has zero blank first second and honors IntroPlayMode`() {
        val context = createInMemoryContext()

        // Frame 0 (t = 0.0s) MUST NOT be blank!
        val frame0 = IntroTimelineEvaluator.evaluate(0.0f)
        assertEquals(1, frame0.sceneNumber)
        assertTrue("Opening framing backdrop must be present at t=0 without hiding live 3D world", frame0.openingBackdropAlpha in 0.10f..0.40f)
        assertEquals("Animated tactical graphics must be active immediately at t=0", 1.0f, frame0.openingGraphicsAlpha, 0.01f)

        // Verify smooth progression across all 5 scenes
        assertEquals(2, IntroTimelineEvaluator.evaluate(2.2f).sceneNumber)
        assertTrue(IntroTimelineEvaluator.evaluate(2.2f).studioAlpha > 0.8f)
        assertEquals(3, IntroTimelineEvaluator.evaluate(5.0f).sceneNumber)
        assertTrue(IntroTimelineEvaluator.evaluate(5.0f).worldRevealAlpha > 0.8f)
        assertEquals(4, IntroTimelineEvaluator.evaluate(7.5f).sceneNumber)
        assertTrue(IntroTimelineEvaluator.evaluate(7.5f).titleAlpha > 0.8f)
        assertEquals(5, IntroTimelineEvaluator.evaluate(10.0f).sceneNumber)

        // IntroPlayMode behavior
        assertTrue(SavedGameProgress(introPlayMode = IntroPlayMode.EVERY_LAUNCH, hasCompletedFirstLaunchIntro = true).shouldPlayIntroOnLaunch())
        assertTrue(SavedGameProgress(introPlayMode = IntroPlayMode.FIRST_LAUNCH_ONLY, hasCompletedFirstLaunchIntro = false).shouldPlayIntroOnLaunch())
        assertFalse(SavedGameProgress(introPlayMode = IntroPlayMode.FIRST_LAUNCH_ONLY, hasCompletedFirstLaunchIntro = true).shouldPlayIntroOnLaunch())
        assertFalse(SavedGameProgress(introPlayMode = IntroPlayMode.DISABLED, hasCompletedFirstLaunchIntro = false).shouldPlayIntroOnLaunch())

        // Persistence of FIRST_LAUNCH_ONLY completion
        GameProgressPreferences.saveSettingsOnly(
            context = context,
            graphicsQuality = GraphicsQuality.HIGH,
            isAudioMuted = false,
            introPlayMode = IntroPlayMode.FIRST_LAUNCH_ONLY
        )
        GameProgressPreferences.markFirstLaunchIntroCompleted(context)
        val persisted = GameProgressPreferences.load(context)
        assertEquals(IntroPlayMode.FIRST_LAUNCH_ONLY, persisted.introPlayMode)
        assertTrue(persisted.hasCompletedFirstLaunchIntro)
        assertFalse(persisted.shouldPlayIntroOnLaunch())
    }

    @Test
    fun `12 about screen and menu display real BuildConfig version in EN and AR with zero fake phase labels`() {
        val en = Update12Strings.forLanguage(AppLanguage.ENGLISH)
        val ar = Update12Strings.forLanguage(AppLanguage.ARABIC)
        val menuEn = LocalizedStrings.forLanguage(AppLanguage.ENGLISH).menu
        val menuAr = LocalizedStrings.forLanguage(AppLanguage.ARABIC).menu

        val expectedVersion = BuildConfig.VERSION_NAME
        assertTrue(en.aboutVersionValue.contains(expectedVersion))
        assertTrue(ar.aboutVersionValue.contains(expectedVersion))
        assertTrue(menuEn.aboutVersionValue.contains(expectedVersion))
        assertTrue(menuAr.aboutVersionValue.contains(expectedVersion))

        // Must never display development phase labels as a game version
        for (verText in listOf(en.aboutVersionValue, ar.aboutVersionValue, menuEn.aboutVersionValue, menuAr.aboutVersionValue)) {
            assertFalse("Version string must not contain PHASE: $verText", verText.contains("PHASE", ignoreCase = true))
            assertFalse("Version string must not contain المرحلة: $verText", verText.contains("المرحلة"))
            assertFalse("Version string must not contain UPDATE 12: $verText", verText.contains("UPDATE 12", ignoreCase = true))
        }

        assertEquals("IRON BASE", en.aboutGameName)
        assertEquals("FALCON GAMES", en.aboutDeveloperName)
        assertEquals("FALCON GAMES", ar.aboutDeveloperName)
    }
}
