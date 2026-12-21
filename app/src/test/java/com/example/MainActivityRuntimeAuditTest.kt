package com.example

import android.content.Context
import android.content.pm.ActivityInfo
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.example.engine.AABB
import com.example.engine.BaseSignageSystem
import com.example.engine.CockpitInstrumentAtlas
import com.example.engine.ControlRoomScreenRenderer
import com.example.engine.DynamicPropsBuilder
import com.example.engine.GraphicsQuality
import com.example.engine.ProceduralTextures
import com.example.engine.TimeOfDay
import com.example.engine.VehicleMeshesBuilder
import com.example.engine.WeatherCondition
import com.example.ui.AppLanguage
import com.example.ui.AppScreenMode
import com.example.ui.BaseSimulationViewModel
import com.example.ui.HudPanel
import com.example.world.AirfieldActivityManager
import com.example.world.AirfieldZoneBuilder
import com.example.world.BaseCoreZonesBuilder
import com.example.world.BaseExpansionAndMosqueBuilder
import com.example.world.BaseNavigationGraph
import com.example.world.BaseSpecializedZonesBuilder
import com.example.world.BuildingInteriorsBuilder
import com.example.world.ControlRoomDynamicFeed
import com.example.world.ControlRoomLiveState
import com.example.world.ControlRoomScreenKind
import com.example.world.EnterableFloorZone
import com.example.world.GateTrafficAndInspectionSystem
import com.example.world.IndustrialAndAirfieldExpansionBuilder
import com.example.world.InteractiveDoor
import com.example.world.InteractiveStation
import com.example.world.LogisticsAndVegetationBuilder
import com.example.world.NaturalSurroundingsBuilder
import com.example.world.NpcSoldierManager
import com.example.world.WorldExpansionTownsBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "land-xxhdpi")
class MainActivityRuntimeAuditTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `launch MainActivity and exercise all screens panels and bilingual modes without crashing`() {
        composeRule.waitForIdle()
        val activity = composeRule.activity
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, activity.requestedOrientation)

        val vm = ViewModelProvider(activity)[BaseSimulationViewModel::class.java]

        // 1. Intro -> Main Menu
        if (vm.uiState.value.screenMode == AppScreenMode.INTRO_CINEMATIC) {
            composeRule.runOnUiThread { vm.skipOrFinishIntro() }
            composeRule.waitForIdle()
        }
        assertEquals(AppScreenMode.MAIN_MENU, vm.uiState.value.screenMode)

        // 2. Main Menu in Arabic & English
        composeRule.runOnUiThread { vm.setLanguage(AppLanguage.ARABIC) }
        composeRule.waitForIdle()
        composeRule.runOnUiThread { vm.setLanguage(AppLanguage.ENGLISH) }
        composeRule.waitForIdle()

        // 3. Enter Gameplay
        composeRule.runOnUiThread { vm.startNewGame() }
        composeRule.waitForIdle()
        assertEquals(AppScreenMode.GAMEPLAY, vm.uiState.value.screenMode)

        // 4. Open EVERY HUD panel in both English and Arabic
        for (lang in listOf(AppLanguage.ENGLISH, AppLanguage.ARABIC)) {
            composeRule.runOnUiThread { vm.setLanguage(lang) }
            composeRule.waitForIdle()
            for (panel in HudPanel.entries) {
                composeRule.runOnUiThread {
                    if (panel == HudPanel.NONE) vm.closePanel() else vm.togglePanel(panel)
                }
                composeRule.waitForIdle()
            }
            composeRule.runOnUiThread { vm.closePanel() }
            composeRule.waitForIdle()
        }

        // 5. Exercise Settings mutations (Graphics, Time, Weather, Camera, Weapon)
        composeRule.runOnUiThread {
            vm.setGraphicsQuality(GraphicsQuality.LOW)
            vm.setGraphicsQuality(GraphicsQuality.MEDIUM)
            vm.setGraphicsQuality(GraphicsQuality.HIGH)
            for (tod in TimeOfDay.entries) {
                vm.setTimeOfDay(tod)
            }
            for (cond in WeatherCondition.entries) {
                vm.setWeatherManualCondition(cond)
            }
            vm.toggleCameraMode()
            vm.toggleCameraMode()
            vm.toggleWeapon()
            vm.toggleWeapon()
            vm.returnToMainMenu()
        }
        composeRule.waitForIdle()
        assertEquals(AppScreenMode.MAIN_MENU, vm.uiState.value.screenMode)
    }

    @Test
    fun `exercise full world geometry signage cockpit dials and control room renderers`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val colliders = ArrayList<AABB>()
        val doors = ArrayList<InteractiveDoor>()
        val floorZones = ArrayList<EnterableFloorZone>()
        val stations = ArrayList<InteractiveStation>()
        BuildingInteriorsBuilder.clearMonitorRegistry()

        // Exercise every single world builder executed inside MilitaryBaseRenderer.rebuildWorldGeometry()
        BaseCoreZonesBuilder.buildTerrainAndRoadsChunk()
        BaseCoreZonesBuilder.buildMainEntranceChunk(colliders)
        BaseCoreZonesBuilder.buildPerimeterChunk(colliders)
        BaseCoreZonesBuilder.buildHqAndParadeChunk(colliders, doors, floorZones, stations)
        BaseSpecializedZonesBuilder.buildBarracksChunk(colliders, doors, floorZones)
        BaseSpecializedZonesBuilder.buildVehicleGarageChunk(colliders, doors, floorZones, stations)
        BaseSpecializedZonesBuilder.buildAirDefenseChunk(colliders, doors, floorZones, stations)
        BaseSpecializedZonesBuilder.buildMissileUnitChunk(colliders, doors, floorZones, stations)
        BaseSpecializedZonesBuilder.buildTrainingAreaChunk(colliders, doors, floorZones)
        BaseSpecializedZonesBuilder.buildSupportFacilitiesChunk(colliders, doors, floorZones)
        AirfieldZoneBuilder.buildAirfieldChunk(colliders)
        LogisticsAndVegetationBuilder.buildSupplyStorageAndVegetationChunk(colliders, doors, floorZones)
        LogisticsAndVegetationBuilder.buildDedicatedLogisticsComplexChunk(colliders, doors, floorZones)
        BaseExpansionAndMosqueBuilder.buildExpandedPerimeterAndMosqueChunk(colliders, doors, floorZones)
        IndustrialAndAirfieldExpansionBuilder.buildIndustrialAndCommsChunk(
            colliders, doors, floorZones, BuildingInteriorsBuilder.controlRoomMonitors
        )
        IndustrialAndAirfieldExpansionBuilder.buildExpandedAirfieldChunk(
            colliders, doors, floorZones, BuildingInteriorsBuilder.controlRoomMonitors
        )
        WorldExpansionTownsBuilder.buildTrainingAquaticsAndGymChunk(colliders, floorZones)
        WorldExpansionTownsBuilder.buildAllTownChunks(colliders)
        BaseNavigationGraph.registerFloorZones(floorZones)
        NaturalSurroundingsBuilder.buildAllQuadrants()

        assertTrue("Colliders must be built", colliders.isNotEmpty())
        assertTrue("Doors must be built", doors.isNotEmpty())
        assertTrue("Floor zones must be built", floorZones.isNotEmpty())

        // Exercise all dynamic mesh/prop/texture/bitmap renderers
        DynamicPropsBuilder.buildAll()
        VehicleMeshesBuilder.buildAll()
        AirfieldActivityManager.buildMeshes()
        GateTrafficAndInspectionSystem().buildBarrierMeshes()
        ProceduralTextures().initAll()

        val cockpit = CockpitInstrumentAtlas()
        cockpit.init(context)
        assertTrue(cockpit.isInitialized())
        cockpit.release()

        val signage = BaseSignageSystem()
        assertTrue("All sign mounts must validate cleanly", BaseSignageSystem.validateAllSignMounts())
        signage.init(context, AppLanguage.ENGLISH)
        signage.updateLanguageIfNeeded(AppLanguage.ARABIC)
        signage.release()

        val screensRenderer = ControlRoomScreenRenderer()
        screensRenderer.init(context, BuildingInteriorsBuilder.controlRoomMonitors)
        screensRenderer.updateIfDirty(ControlRoomLiveState(), AppLanguage.ARABIC)
        screensRenderer.updateIfDirty(ControlRoomLiveState(), AppLanguage.ENGLISH)
        screensRenderer.release()

        for (lang in AppLanguage.entries) {
            val screens = ControlRoomDynamicFeed.buildAllScreens(ControlRoomLiveState(), lang)
            assertEquals(ControlRoomScreenKind.entries.size, screens.size)
        }

        val npcManager = NpcSoldierManager()
        npcManager.populateBaseSoldiers()
        assertEquals(160, npcManager.soldiers.size)
    }

    @Test
    fun `resilient EGL config chooser provides ordered 24-bit to 16-bit depth fallback specs`() {
        val specs = com.example.ui.ResilientEglConfigChooser.ATTRIBUTE_CANDIDATES
        assertTrue("Expected at least 6 fallback EGL specs", specs.size >= 6)

        fun depthOf(spec: IntArray): Int {
            var i = 0
            while (i + 1 < spec.size && spec[i] != 0x3038) { // EGL_NONE
                if (spec[i] == 0x3025) return spec[i + 1] // EGL_DEPTH_SIZE
                i += 2
            }
            return 0
        }

        // First candidate requests 24-bit depth, later candidates fall back to 16-bit depth and minimal ES2
        assertEquals(24, depthOf(specs.first()))
        assertTrue("Must contain a 16-bit depth fallback candidate", specs.any { depthOf(it) == 16 })
        assertEquals(0, depthOf(specs.last()))
    }
}
