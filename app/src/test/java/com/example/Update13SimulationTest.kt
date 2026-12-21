package com.example

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import com.example.engine.AABB
import com.example.engine.BaseSignageSystem
import com.example.engine.DynamicWeatherController
import com.example.engine.GameProgressPreferences
import com.example.engine.GraphicsQuality
import com.example.engine.HudButtonAction
import com.example.engine.HudButtonConfig
import com.example.engine.HudCustomLayout
import com.example.engine.HudLayoutPreferences
import com.example.engine.IntroPlayMode
import com.example.engine.MainMenuCameraRig
import com.example.engine.MeshBuilder
import com.example.engine.WeatherCondition
import com.example.engine.WorldTimeController
import com.example.ui.BaseSimulationViewModel
import com.example.ui.HudPanel
import com.example.ui.IntroSceneStage
import com.example.ui.IntroTimelineEvaluator
import com.example.world.BaseCoreZonesBuilder
import com.example.world.BaseUnitId
import com.example.world.BuildingInteriorType
import com.example.world.BuildingInteriorsBuilder
import com.example.world.CommandHqOperationsSystem
import com.example.world.CommandMeetingState
import com.example.world.CommandMeetingTopic
import com.example.world.ControlRoomMonitorMount
import com.example.world.EnterableFloorZone
import com.example.world.FormationPhase
import com.example.world.FormationPositionValidator
import com.example.world.InteractiveDoor
import com.example.world.InteractiveStation
import com.example.world.LogisticsAndVegetationBuilder
import com.example.world.LogisticsFleetType
import com.example.world.LogisticsTrafficManager
import com.example.world.LogisticsVehicleState
import com.example.world.LogisticsWarehouseId
import com.example.world.MorningFormationCoordinator
import com.example.world.MorningFormationStage
import com.example.world.NightSecuritySystem
import com.example.world.NpcRole
import com.example.world.NpcSoldierManager
import com.example.world.StationType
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
 * IRON BASE — Update 13 Comprehensive Pure-JVM Verification Suite (Categories A–J).
 *
 * Covers every Update 13 Part 1, Part 2, and Part 3 system deterministically without requiring
 * an Android emulator, OpenGL context, or external network access.
 */
class Update13SimulationTest {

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

            override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { if (key != null) pending[key] = values }
            override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
            override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
            override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
            override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
            override fun remove(key: String?) = apply { if (key != null) pending[key] = null }
            override fun clear() = apply { clearAll = true }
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
        override fun getApplicationContext(): Context = this
    }

    // =========================================================================
    // CATEGORY A — SIMPLIFIED GAMEPLAY HUD & 6-OPTION SETTINGS MENU
    // =========================================================================

    @Test
    fun categoryA_settingsMenuNavigationAndHudEditorAccessWorkCleanly() {
        val vm = BaseSimulationViewModel()
        assertEquals(HudPanel.NONE, vm.uiState.value.activePanel)

        // Opening Settings opens the unified 6-option menu overlay
        vm.togglePanel(HudPanel.PAUSE_MENU)
        assertEquals(HudPanel.PAUSE_MENU, vm.uiState.value.activePanel)

        // Direct routing to Graphics, Weather, Time, Controls/HUD, About, and Continue
        vm.openSettingsTab(0) // Graphics
        assertEquals(HudPanel.GRAPHICS, vm.uiState.value.activePanel)
        assertEquals(0, vm.uiState.value.settingsInitialTab)

        vm.openSettingsTab(1) // Weather
        assertEquals(HudPanel.GRAPHICS, vm.uiState.value.activePanel)
        assertEquals(1, vm.uiState.value.settingsInitialTab)

        vm.openSettingsTab(2) // Time
        assertEquals(HudPanel.GRAPHICS, vm.uiState.value.activePanel)
        assertEquals(2, vm.uiState.value.settingsInitialTab)

        vm.openSettingsTab(3) // Controls & HUD Customization
        assertEquals(HudPanel.GRAPHICS, vm.uiState.value.activePanel)
        assertEquals(3, vm.uiState.value.settingsInitialTab)

        vm.togglePanel(HudPanel.ABOUT)
        assertEquals(HudPanel.ABOUT, vm.uiState.value.activePanel)

        vm.togglePanel(HudPanel.HUD_CUSTOMIZER)
        assertEquals(HudPanel.HUD_CUSTOMIZER, vm.uiState.value.activePanel)

        vm.closePanel()
        assertEquals(HudPanel.NONE, vm.uiState.value.activePanel)
    }

    // =========================================================================
    // CATEGORY B — NIGHT SECURITY SEARCHLIGHTS POLARITY & ROTATION
    // =========================================================================

    @Test
    fun categoryB_nightSearchlightsStrictlyOffInDaytimeAndActiveRotatingAtNight() {
        val security = NightSecuritySystem()
        assertTrue("Expected at least 6 perimeter searchlights", security.spotlights.size >= 6)

        // Strictly OFF across every daytime hour (06:30 .. 17:30)
        val daytimeHours = floatArrayOf(6.5f, 8.0f, 10.5f, 12.0f, 14.5f, 16.0f, 17.5f)
        for (h in daytimeHours) {
            security.update(0.1f, nightFactor = 0.0f, worldTimeHours = h)
            assertFalse("Searchlights MUST be OFF at daytime hour $h", security.isNightSecurityActive)
            assertEquals("Spotlight intensity must be 0 during daytime ($h)", 0f, security.spotlightIntensity, 0.0001f)
            assertEquals(0, security.activeSpotlightCount())
            assertTrue(security.getNearestActiveSpotlights(0f, 0f).isEmpty())
        }

        // Smooth dusk ramp around 18:30
        security.update(0.1f, nightFactor = 0.65f, worldTimeHours = 18.5f)
        assertTrue("Searchlights should activate smoothly at dusk", security.isNightSecurityActive)
        assertTrue("Dusk intensity should be between 0 and 1", security.spotlightIntensity in 0.05f..0.99f)

        // Full power at nighttime (22:00 and 02:00) + continuous physical rotation
        security.update(0.1f, nightFactor = 1.0f, worldTimeHours = 22.0f)
        assertTrue(security.isNightSecurityActive)
        assertEquals(1.0f, security.spotlightIntensity, 0.001f)
        assertEquals(security.spotlights.size, security.activeSpotlightCount())
        assertEquals(2, security.getNearestActiveSpotlights(0f, 20f, 2).size)

        val initialYaws = security.spotlights.map { it.currentYawDeg }
        repeat(40) {
            security.update(0.1f, nightFactor = 1.0f, worldTimeHours = 2.0f)
        }
        val rotatedCount = security.spotlights.indices.count { i ->
            abs(security.spotlights[i].currentYawDeg - initialYaws[i]) > 2.0f
        }
        assertEquals("Every searchlight turret must physically rotate at night", security.spotlights.size, rotatedCount)

        // Returns cleanly to OFF after sunrise
        security.update(0.1f, nightFactor = 0.0f, worldTimeHours = 7.0f)
        assertFalse(security.isNightSecurityActive)
        assertEquals(0f, security.spotlightIntensity, 0.0001f)
    }

    // =========================================================================
    // CATEGORY C — BARRACKS-TO-PARADE FORMATIONS, VALIDATOR & UNIFORMS
    // =========================================================================

    @Test
    fun categoryC_allNineUnitsHaveDedicatedBarracksAndStrictlyFrontOfPlatformParadeSlots() {
        // Every single BaseUnitId has a dedicated, distinct barracks building
        val barracksIds = HashSet<String>()
        for (unit in BaseUnitId.entries) {
            val assign = UnitBarracksRegistry.ASSIGNMENTS[unit]
            assertNotNull("Missing barracks assignment for $unit", assign)
            assertTrue("Duplicate barracks ID ${assign!!.barracksId}", barracksIds.add(assign.barracksId))
            assertTrue(
                "Unit $unit paradeFrontZ (${assign.paradeFrontZ}) must be strictly in front of platform (>= ${UnitBarracksRegistry.PARADE_MIN_FRONT_Z})",
                assign.paradeFrontZ >= UnitBarracksRegistry.PARADE_MIN_FRONT_Z
            )
        }
        assertEquals(BaseUnitId.entries.size, barracksIds.size)

        // Validator strictly rejects positions behind the parade platform, on roads, or colliding
        val colliders = listOf(AABB(-2f, 0f, 16f, 2f, 4f, 19f))
        assertFalse(
            "Behind-platform Z=5.0 must be rejected",
            FormationPositionValidator.isSlotValid(0f, 5.0f, BaseUnitId.INFANTRY, emptyList(), colliders)
        )
        assertFalse(
            "On-platform stairs Z=10.5 must be rejected",
            FormationPositionValidator.isSlotValid(0f, 10.5f, BaseUnitId.INFANTRY, emptyList(), colliders)
        )
        assertFalse(
            "Inside collider (0, 17.5) must be rejected",
            FormationPositionValidator.isSlotValid(0f, 17.5f, BaseUnitId.INFANTRY, emptyList(), colliders)
        )
        assertTrue(
            "Open front parade ground (-25.0, 18.0) inside INFANTRY block must be accepted",
            FormationPositionValidator.isSlotValid(-25.0f, 18.0f, BaseUnitId.INFANTRY, emptyList(), colliders)
        )

        // Full 5-stage automatic morning formation + commander summon verification
        val npcManager = NpcSoldierManager().apply { populateBaseSoldiers() }
        val formation = MorningFormationCoordinator()
        formation.summonUnits(BaseUnitId.entries, npcManager.soldiers)
        assertTrue(formation.isCommanderSummonActive)
        assertTrue(formation.phase == FormationPhase.GATHERING || formation.phase == FormationPhase.PREPARATION)

        var worldTime = 0f
        repeat(1000) {
            worldTime += 0.05f
            formation.update(
                dt = 0.05f,
                worldTime = worldTime,
                isMorningWindow = true,
                isNightTime = false,
                playerX = 0f,
                playerZ = 3.5f,
                soldiers = npcManager.soldiers,
                colliders = colliders,
                doors = emptyList(),
                vehicles = emptyList()
            )
        }

        // Verify all participating soldiers in formation remain strictly in front of the Reviewing Stand (never behind platform!)
        val activeStanding = npcManager.soldiers.filter {
            it.role != NpcRole.HOSPITAL_PATIENT_BED && it.role != NpcRole.HOSPITAL_PATIENT_WAITING
        }
        assertTrue(activeStanding.isNotEmpty())
        assertTrue(formation.presentCount > 0)
        for (soldier in activeStanding) {
            if (soldier.formationState == com.example.world.NpcFormationState.STANDING_FORMATION) {
                assertTrue(
                    "Standing soldier ${soldier.id} at Z=${soldier.z} must be strictly in front of Reviewing Stand (>= ${UnitBarracksRegistry.PARADE_MIN_FRONT_Z - 0.5f})",
                    soldier.z >= UnitBarracksRegistry.PARADE_MIN_FRONT_Z - 0.5f
                )
            }
            // Verify every regular unit troop wears their unit's exact consistent uniform (specialists wear their role uniform)
            val expectedUniform = UnitBarracksRegistry.ASSIGNMENTS[soldier.unitId]?.unitUniform
            assertNotNull(expectedUniform)
            val isSpecialist = soldier.isUnitLeader ||
                soldier.role == NpcRole.FACTORY_WORKER ||
                soldier.appearance == com.example.engine.SoldierAppearance.CHEF_WHITE ||
                soldier.appearance == com.example.engine.SoldierAppearance.MEDICAL_DOCTOR ||
                soldier.appearance == com.example.engine.SoldierAppearance.MEDICAL_NURSE
            if (!isSpecialist) {
                assertEquals("Regular soldier ${soldier.id} must wear unit ${soldier.unitId} uniform", expectedUniform, soldier.appearance)
            }
        }

        // Verify automatic 3-minute dismissal countdown activates when commander leaves parade ground
        repeat(20) {
            worldTime += 0.1f
            formation.update(
                dt = 0.1f,
                worldTime = worldTime,
                isMorningWindow = false,
                isNightTime = false,
                playerX = 95f,
                playerZ = 95f,
                soldiers = npcManager.soldiers,
                colliders = colliders,
                doors = emptyList(),
                vehicles = emptyList()
            )
        }
        assertTrue(formation.isAutoDismissCountdownRunning)
        assertTrue(formation.autoDismissRemainingSec < MorningFormationCoordinator.AUTO_DISMISS_TIMEOUT_SEC)
    }

    // =========================================================================
    // CATEGORY D — ZERO FLOATING / DISCONNECTED SIGNS
    // =========================================================================

    @Test
    fun categoryD_allBaseSignsAreMountedFlushOrGroundAnchoredWithZeroFloating() {
        assertTrue(
            "BaseSignageSystem.validateAllSignMounts() must pass with zero floating/disconnected signs",
            BaseSignageSystem.validateAllSignMounts()
        )
        val allSigns = BaseSignageSystem.buildAllSignMounts()
        val ids = allSigns.map { it.id }.toSet()
        // Verify all 9 barracks signs + new dedicated logistics warehouse signs exist
        for (i in 1..9) {
            assertTrue("Missing sign for barracks_$i", ids.contains("sign_barracks_$i"))
        }
        assertTrue("Missing General Supplies Warehouse sign", ids.contains("sign_general_supplies_wh"))
        assertTrue("Missing Military Stores Warehouse sign", ids.contains("sign_military_stores_wh"))
        assertTrue("Missing Dedicated Logistics directional sign", ids.contains("dir_dedicated_logistics"))
        assertTrue("Missing Regional Towns directional sign", ids.contains("dir_regional_towns"))

        for (sign in allSigns) {
            assertTrue("Sign ${sign.id} must have positive dimensions", sign.width > 0.5f && sign.height > 0.3f)
            assertTrue("Sign ${sign.id} bottomY must be realistic (1.2..11.0m)", sign.bottomY in 1.2f..11.0f)
        }
    }

    // =========================================================================
    // CATEGORY E — SURROUNDING TOWNS & REGIONAL ROAD CLEARANCE
    // =========================================================================

    @Test
    fun categoryE_threeSurroundingTownsAndLogisticsCorridorAreProperlyCleared() {
        assertTrue(WorldExpansionTownsBuilder.TOWNS.size >= 3)
        for (town in WorldExpansionTownsBuilder.TOWNS) {
            assertTrue(
                "Town ${town.nameEn} center must be inside town corridor clearance",
                WorldExpansionTownsBuilder.isInsideTownOrRegionalCorridor(town.cx, town.cz)
            )
        }
        // Dedicated Logistics Storage Complex & East Regional Logistics Spur are cleared of desert hills/rocks
        assertTrue(
            WorldExpansionTownsBuilder.isInsideTownOrRegionalCorridor(
                LogisticsAndVegetationBuilder.GENERAL_SUPPLIES_CX,
                LogisticsAndVegetationBuilder.GENERAL_SUPPLIES_CZ
            )
        )
        assertTrue(
            WorldExpansionTownsBuilder.isInsideTownOrRegionalCorridor(
                LogisticsAndVegetationBuilder.MILITARY_STORES_CX,
                LogisticsAndVegetationBuilder.MILITARY_STORES_CZ
            )
        )
        assertTrue(WorldExpansionTownsBuilder.isInsideTownOrRegionalCorridor(175f, 200f))
    }

    // =========================================================================
    // CATEGORY F — DEDICATED LOGISTICS COMPLEX & 2 INDEPENDENT FLEETS
    // =========================================================================

    @Test
    fun categoryF_dedicatedLogisticsWarehousesAndTwoIndependentFleetsWithReverseDocking() {
        val colliders = ArrayList<AABB>()
        val doors = ArrayList<InteractiveDoor>()
        val floors = ArrayList<EnterableFloorZone>()
        val mb = MeshBuilder("test_logistics_complex")
        LogisticsAndVegetationBuilder.populateDedicatedLogisticsComplex(mb, colliders, doors, floors)

        assertTrue("Logistics complex must generate building & perimeter colliders", colliders.size >= 10)
        assertTrue("Logistics complex must generate warehouse loading bay doors", doors.size >= 4)
        assertTrue("Logistics complex must generate warehouse interior floor zones", floors.size >= 2)

        // Confirm both warehouses are far outside Hospital (-94, -40), Canteen (90, -40), and Barracks (-120..-55, -20..20)
        assertTrue(LogisticsAndVegetationBuilder.GENERAL_SUPPLIES_CX > 150f)
        assertTrue(LogisticsAndVegetationBuilder.MILITARY_STORES_CX > 190f)
        val warehouseSeparation = hypot(
            LogisticsAndVegetationBuilder.MILITARY_STORES_CX - LogisticsAndVegetationBuilder.GENERAL_SUPPLIES_CX,
            LogisticsAndVegetationBuilder.MILITARY_STORES_CZ - LogisticsAndVegetationBuilder.GENERAL_SUPPLIES_CZ
        )
        assertTrue("Two warehouses must be clearly separated buildings (>= 30m apart)", warehouseSeparation >= 30f)

        // Fleet separation validation
        val traffic = LogisticsTrafficManager()
        assertTrue(
            "Fleet-to-warehouse strict separation must validate cleanly",
            traffic.validateFleetWarehouseSeparation()
        )
        assertEquals(LogisticsWarehouseId.GENERAL_SUPPLIES, LogisticsFleetType.SUPPLY_FOOD.assignedWarehouse())
        assertEquals(LogisticsWarehouseId.MILITARY_STORES, LogisticsFleetType.EQUIPMENT_SUPPLY.assignedWarehouse())

        // Every General Supplies bay is at Warehouse A; every Military Stores bay is at Warehouse B
        val slots = traffic.allSlotsSnapshot()
        val foodSlots = slots.filter { it.fleet == LogisticsFleetType.SUPPLY_FOOD }
        val storesSlots = slots.filter { it.fleet == LogisticsFleetType.EQUIPMENT_SUPPLY }
        assertTrue(foodSlots.isNotEmpty() && foodSlots.all { it.warehouseId == LogisticsWarehouseId.GENERAL_SUPPLIES })
        assertTrue(storesSlots.isNotEmpty() && storesSlots.all { it.warehouseId == LogisticsWarehouseId.MILITARY_STORES })

        // Simulate traffic long enough for multiple vehicles to drive-past and reverse-dock into bays smoothly
        var sawReverseState = false
        repeat(2400) {
            traffic.update(
                dt = 0.05f,
                playerX = 0f,
                playerZ = 30f,
                playerVehicles = emptyList()
            )
            if (traffic.vehicles.any { it.state == LogisticsVehicleState.REVERSING_INTO_BAY && it.reverseLightsOn }) {
                sawReverseState = true
            }
        }
        assertTrue("Logistics trucks must perform realistic reverse-into-bay docking with reverse lights ON", sawReverseState)
        assertEquals("Zero vehicles may disappear during operation", 15, traffic.vehicles.size)
        assertTrue(
            "All vehicle coordinates must remain finite and valid",
            traffic.vehicles.all { it.x.isFinite() && it.z.isFinite() && it.yawDeg.isFinite() }
        )
    }

    // =========================================================================
    // CATEGORY G — COMMAND HQ INTERIOR & INTERACTIVE COMMANDER CHAIR
    // =========================================================================

    @Test
    fun categoryG_commandHqRegistersInteractiveCommanderChairAndMeetingLifecycle() {
        val colliders = ArrayList<AABB>()
        val doors = ArrayList<InteractiveDoor>()
        val floors = ArrayList<EnterableFloorZone>()
        val stations = ArrayList<InteractiveStation>()
        val mb = MeshBuilder("test_hq_interior")

        BuildingInteriorsBuilder.buildInteriorInsideBuilding(
            mb = mb,
            colliders = colliders,
            doors = doors,
            floorZones = floors,
            stations = stations,
            buildingId = "hq_main",
            buildingLabel = "COMMAND HEADQUARTERS",
            type = BuildingInteriorType.ADMIN_HQ,
            cx = 0f,
            cz = -26f,
            width = 36f,
            depth = 15.2f,
            floorHeight = 4.6f,
            plinthH = 0.25f,
            yawDeg = 0f
        )
        val commanderChair = stations.firstOrNull { it.id == "hq_commander_chair" }
        assertNotNull("HQ Meeting Room must register interactive hq_commander_chair station", commanderChair)
        assertEquals(StationType.COMMAND_MEETING, commanderChair!!.stationType)
        assertTrue("HQ interior must register Radar Display & Command Ops live monitors", BuildingInteriorsBuilder.controlRoomMonitors.any { it.roomId == "hq_main" })
        assertEquals(9, CommandHqOperationsSystem.MEETING_SEATS.size)

        val npcManager = NpcSoldierManager().apply { populateBaseSoldiers() }
        val hqOps = CommandHqOperationsSystem()
        assertEquals(CommandMeetingState.IDLE, hqOps.meetingState)

        hqOps.startMeeting(CommandMeetingTopic.MAINTENANCE_LOGISTICS, npcManager.soldiers)
        assertEquals(CommandMeetingState.ASSEMBLING_LEADERS, hqOps.meetingState)

        repeat(1400) {
            hqOps.update(0.1f, npcManager.soldiers, "09:30")
        }
        val snap = hqOps.snapshot()
        assertEquals(CommandMeetingState.IN_SESSION, snap.meetingState)
        assertTrue("Unit leaders must sit around the HQ conference table", snap.seatedLeaderCount > 0)
        assertTrue("English report must be populated", snap.currentReportEn.isNotBlank())
        assertTrue("Arabic report must be populated", snap.currentReportAr.isNotBlank())

        hqOps.endMeeting(npcManager.soldiers)
        assertEquals(CommandMeetingState.DISPERSING, hqOps.meetingState)
    }

    // =========================================================================
    // CATEGORY H — FULL PER-BUTTON HUD CUSTOMIZATION & PERSISTENCE
    // =========================================================================

    @Test
    fun categoryH_perButtonHudCustomizationMovesResizesPersistsAndRestoresCleanly() {
        val ctx = FakePrefsContext()
        assertEquals(15, HudButtonConfig.EDITABLE_ACTIONS.size)

        // Customize individual buttons (move + resize + transparency) with out-of-bounds clamping check
        var layout = HudCustomLayout.DEFAULT
        layout = layout.updateButtonConfig(HudButtonAction.JUMP) {
            it.copy(xFrac = 1.50f, yFrac = -0.25f, scale = 1.32f, alpha = 0.62f)
        }
        layout = layout.updateButtonConfig(HudButtonAction.FIRE) {
            it.copy(xFrac = 0.82f, yFrac = 0.48f, scale = 0.80f, alpha = 0.78f)
        }

        val jumpCfg = layout.configFor(HudButtonAction.JUMP)
        assertEquals(HudButtonConfig.MAX_X_FRAC, jumpCfg.xFrac, 0.0001f)
        assertEquals(HudButtonConfig.MIN_Y_FRAC, jumpCfg.yFrac, 0.0001f)
        assertEquals(1.32f, jumpCfg.scale, 0.0001f)
        assertEquals(0.62f, jumpCfg.alpha, 0.0001f)
        // Visual size & touch hitbox stay synced 1-to-1 with >= 48.dp accessibility floor
        assertEquals(52f * 1.32f, jumpCfg.effectiveHitboxDp(52f), 0.01f)
        assertTrue(layout.configFor(HudButtonAction.FIRE).effectiveHitboxDp(52f) >= 48f)

        // Persist across restart & verify graphics settings save does NOT wipe HUD layout
        HudLayoutPreferences.save(ctx, layout)
        GameProgressPreferences.saveSettingsOnly(ctx, GraphicsQuality.LOW, isAudioMuted = true, introPlayMode = IntroPlayMode.FIRST_LAUNCH_ONLY)

        val reloaded = HudLayoutPreferences.load(ctx)
        assertEquals(jumpCfg.xFrac, reloaded.configFor(HudButtonAction.JUMP).xFrac, 0.001f)
        assertEquals(jumpCfg.scale, reloaded.configFor(HudButtonAction.JUMP).scale, 0.001f)
        assertEquals(jumpCfg.alpha, reloaded.configFor(HudButtonAction.JUMP).alpha, 0.001f)
        assertEquals(0.82f, reloaded.configFor(HudButtonAction.FIRE).xFrac, 0.001f)

        // Restore single selected button without disturbing other customized buttons
        val afterSingleReset = reloaded.resetButtonConfig(HudButtonAction.JUMP)
        assertEquals(HudButtonConfig.defaultFor(HudButtonAction.JUMP).xFrac, afterSingleReset.configFor(HudButtonAction.JUMP).xFrac, 0.001f)
        assertEquals(0.82f, afterSingleReset.configFor(HudButtonAction.FIRE).xFrac, 0.001f)

        // Reset All restores clean defaults
        val resetAll = afterSingleReset.restoreOriginal()
        assertFalse(resetAll.hasCustomPerButtonOverrides())
    }

    // =========================================================================
    // CATEGORY I — EXACT 30-MINUTE REAL-TIME DAY/NIGHT CYCLE
    // =========================================================================

    @Test
    fun categoryI_dayNightCycleIsExactly30RealMinutesAndWeatherIndependent() {
        assertEquals(3600f, WorldTimeController.FULL_CYCLE_REAL_SECONDS, 0.001f)
        assertEquals(900f, WorldTimeController.PERIOD_REAL_SECONDS, 0.001f)

        val clock = WorldTimeController(initialHours = 6.0f, initialAuto = true, initialPaused = false)
        val weather = DynamicWeatherController()
        weather.selectManualCondition(WeatherCondition.HEAVY_RAIN)
        weather.update(1.0f)

        // Advance 1800 real seconds (30 minutes = 2 periods) -> must equal exactly 12.0 in-game hours (06:00 -> 18:00)
        repeat(1800) {
            clock.update(1.0f)
            weather.update(1.0f)
        }
        assertEquals("30 real minutes must advance exactly 12 in-game hours", 18.0f, clock.worldTimeHours, 0.03f)

        // Advance another 1800 real seconds (30 minutes = 2 periods) -> returns cleanly to 06:00
        repeat(1800) {
            clock.update(1.0f)
        }
        assertEquals("Full 60 real minutes must complete exact 24h cycle", 6.0f, clock.worldTimeHours, 0.04f)
    }

    // =========================================================================
    // CATEGORY J — STRICT NON-OVERLAPPING 5-SCENE INTRO & CONTINUOUS CAMERA
    // =========================================================================

    @Test
    fun categoryJ_introTimelineHasZeroOverlapAndContinuousSingleCameraToMainMenu() {
        // Frame 0: Immediate animated opening (zero blank/black wait), studio & title strictly hidden
        val f0 = IntroTimelineEvaluator.evaluate(0.0f)
        assertEquals(IntroSceneStage.SCENE_1_OPENING, f0.stage)
        assertEquals(1, f0.sceneNumber)
        assertEquals(1.0f, f0.openingGraphicsAlpha, 0.001f)
        assertEquals(0.0f, f0.studioAlpha, 0.0001f)
        assertEquals(0.0f, f0.titleAlpha, 0.0001f)

        // Sample entire 10.5s timeline every 0.05s: NEVER allow FALCON GAMES and IRON BASE to overlap
        var t = 0.0f
        while (t <= MainMenuCameraRig.INTRO_DURATION_SEC + 0.001f) {
            val f = IntroTimelineEvaluator.evaluate(t)
            assertFalse(
                "Studio and Title MUST NEVER overlap at t=$t (studio=${f.studioAlpha}, title=${f.titleAlpha})",
                f.studioAlpha > 0.001f && f.titleAlpha > 0.001f
            )
            when (f.stage) {
                IntroSceneStage.SCENE_1_OPENING -> {
                    assertEquals(0f, f.studioAlpha, 0.0001f)
                    assertEquals(0f, f.titleAlpha, 0.0001f)
                }
                IntroSceneStage.SCENE_2_STUDIO -> {
                    assertEquals(0f, f.titleAlpha, 0.0001f)
                }
                IntroSceneStage.SCENE_3_WORLD_REVEAL -> {
                    assertEquals(0f, f.studioAlpha, 0.0001f)
                    assertEquals(0f, f.titleAlpha, 0.0001f)
                }
                IntroSceneStage.SCENE_4_TITLE -> {
                    assertEquals(0f, f.studioAlpha, 0.0001f)
                }
                IntroSceneStage.SCENE_5_MAIN_MENU -> {
                    assertEquals(0f, f.studioAlpha, 0.0001f)
                    assertEquals(0f, f.titleAlpha, 0.0001f)
                    assertEquals(1f, f.worldRevealAlpha, 0.001f)
                }
            }
            t += 0.05f
        }

        // Verify continuous C0 camera motion across entire intro & exact handoff to MainMenuCameraRig.evaluatePose(0f)
        var prev = MainMenuCameraRig.evaluateIntroPose(0f)
        for (step in 1..200) {
            val p = step / 200f
            val cur = MainMenuCameraRig.evaluateIntroPose(p)
            val camDelta = hypot(cur.camX - prev.camX, cur.camZ - prev.camZ)
            val tgtDelta = hypot(cur.targetX - prev.targetX, cur.targetZ - prev.targetZ)
            assertTrue("Camera position discontinuity at p=$p: delta=$camDelta", camDelta < 2.5f)
            assertTrue("Camera target discontinuity at p=$p: delta=$tgtDelta", tgtDelta < 2.5f)
            prev = cur
        }
        val menuStart = MainMenuCameraRig.evaluatePose(0f)
        assertEquals(menuStart.camX, prev.camX, 0.01f)
        assertEquals(menuStart.camY, prev.camY, 0.01f)
        assertEquals(menuStart.camZ, prev.camZ, 0.01f)
        assertEquals(menuStart.targetX, prev.targetX, 0.01f)
        assertEquals(menuStart.targetZ, prev.targetZ, 0.01f)
    }
}
