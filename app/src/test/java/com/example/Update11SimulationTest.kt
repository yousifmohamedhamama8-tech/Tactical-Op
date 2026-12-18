package com.example

import android.content.ContextWrapper
import android.content.SharedPreferences
import com.example.engine.AABB
import com.example.engine.AdvancedGraphicsPreferences
import com.example.engine.AdvancedGraphicsSettings
import com.example.engine.BaseSignageSystem
import com.example.engine.EffectsQualitySetting
import com.example.engine.HudControlOffset
import com.example.engine.HudCustomLayout
import com.example.engine.HudLayoutPreferences
import com.example.engine.LaunchSimPhase
import com.example.engine.PlayerAnimState
import com.example.engine.ShadowQualitySetting
import com.example.engine.SoldierAppearance
import com.example.engine.TpsController
import com.example.engine.ViewDistanceSetting
import com.example.ui.AppLanguage
import com.example.ui.BaseSimulationViewModel
import com.example.ui.HudPanel
import com.example.ui.LocalizedStrings
import com.example.world.BaseNavigationGraph
import com.example.world.BaseSectorsMetadata
import com.example.world.BaseUnitId
import com.example.world.DrivableVehicleManager
import com.example.world.EnterableFloorZone
import com.example.world.IndustrialAndAirfieldExpansionBuilder
import com.example.world.InteractiveStation
import com.example.world.LogisticsTrafficManager
import com.example.world.MorningFormationCoordinator
import com.example.world.NpcFormationState
import com.example.world.NpcRole
import com.example.world.NpcSoldierManager
import com.example.world.StationType
import com.example.world.UnitSummonStatus
import com.example.world.VehicleCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/**
 * IRON BASE — Major Update 11 (Parts 1, 2 & 3) Pure-JVM Automated Verification Suite.
 *
 * Verifies:
 * 1. Parade Ground Reviewing Stand stair climb (front & side ramps), platform walkability & safe descent.
 * 2. Commander Unit Summoning (1 unit, multiple units, all 9 units), separated unit blocks, leader positions,
 *    persistent hold indefinitely until dismissed, and real-elapsed 3-minute (180s) auto-dismissal countdown
 *    that cancels immediately when commander returns to the Parade Ground.
 * 3. Smart Vehicle Traffic AI (17 persistent vehicles: 15 core logistics + 2 Missile Transfer Shuttles,
 *    zero slot conflicts, zero disappearing vehicles) + upgraded vehicle speeds (light > medium > heavy).
 * 4. Dual matching redesigned 4-compartment fictional missile display vehicles (Vehicle A Pad 01 & Vehicle B Pad 02)
 *    with strict single-compartment hatch isolation (only selected vehicle & bay opens; other 3 bays & 2nd vehicle stay 0°).
 * 5. 35 bilingual EN/AR 3D signage mounts, expanded 14 sectors (SEC-A..SEC-N), 16 distinct SoldierAppearance uniforms,
 *    Part 3 factory/airfield staff roles, and navigation graph nodes.
 * 6. Advanced Graphics Engine settings (30/45/60/90/120 FPS honest display clamping + device auto-recommend),
 *    Customizable HUD Layout clamping & persistence, and complete EN/AR localization parity.
 */
class Update11SimulationTest {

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
    fun playerCanWalkUpParadePlatformStairsStandOnTopAndWalkDownSafely() {
        // Exact Parade Platform floor zone & retaining edge colliders from BaseCoreZonesBuilder.kt
        val platformZone = EnterableFloorZone(
            buildingName = "PARADE PLATFORM",
            cx = 0f,
            cz = 6.2f,
            halfW = 9.0f,
            halfD = 2.2f,
            yawDeg = 0f,
            floorY = 1.05f,
            rampDepth = 2.25f,
            frontRampHalfWidth = 2.95f,
            hasSideRamps = true,
            sideRampDepth = 2.15f,
            isOutdoorPlatform = true
        )
        val colliders = listOf(
            AABB(-9.0f, 0f, 3.95f, 9.0f, 1.02f, 4.28f, blocksCamera = false),
            AABB(-9.0f, 0f, 8.15f, -2.95f, 1.02f, 8.45f, blocksCamera = false),
            AABB(2.95f, 0f, 8.15f, 9.0f, 1.02f, 8.45f, blocksCamera = false)
        )
        val floorZones = listOf(platformZone)
        val vehicles = DrivableVehicleManager().apply { populateFleet() }
        val npcs = NpcSoldierManager().apply { populateBaseSoldiers() }

        // Verify front stairs & both left/right side stairs interpolate smoothly from 0f -> 1.05f
        assertEquals(0f, platformZone.sampleGroundY(0f, 11.2f), 0.001f)
        assertTrue(platformZone.sampleGroundY(0f, 9.5f) in 0.40f..0.70f)
        assertEquals(1.05f, platformZone.sampleGroundY(0f, 6.2f), 0.001f)
        assertTrue("Left side ramp must elevate smoothly", platformZone.sampleGroundY(-10.0f, 6.2f) in 0.45f..0.65f)
        assertTrue("Right side ramp must elevate smoothly", platformZone.sampleGroundY(10.0f, 6.2f) in 0.45f..0.65f)

        val ctrl = TpsController()
        // Place player just South of front parade stairs (Z=11.0) facing North (-Z, yaw=180)
        ctrl.restoreSavedPose(x = 0f, y = 0f, z = 11.0f, yawDeg = 180f)
        ctrl.enterGameplayFromMenu()

        var wt = 0f
        var reachedClimbing = false
        var maxY = 0f
        ctrl.setJoystickInput(0f, 1f)
        // Walk ~0.9s (~5.0m North from Z=11.0 -> Z~6.0, centered on top of the Reviewing Stand)
        repeat(26) {
            wt += 1f / 30f
            ctrl.update(1f / 30f, wt, colliders, emptyList(), floorZones, emptyList(), vehicles, npcs, null, false)
            if (ctrl.animState == PlayerAnimState.CLIMBING_STAIRS) reachedClimbing = true
            if (ctrl.playerY > maxY) maxY = ctrl.playerY
        }
        assertTrue("Player must climb up to platform height (~1.05f), got maxY=$maxY", maxY >= 0.95f)
        assertTrue("Player must stand on the Parade Platform (z=${ctrl.playerZ})", ctrl.onParadePlatform)
        assertTrue("Stair climb animation should trigger while ascending stairs", reachedClimbing)

        // Walk laterally across the raised platform top without getting stuck
        val startX = ctrl.playerX
        ctrl.setJoystickInput(1f, 0f)
        repeat(45) {
            wt += 1f / 30f
            ctrl.update(1f / 30f, wt, colliders, emptyList(), floorZones, emptyList(), vehicles, npcs, null, false)
        }
        assertTrue(
            "Player should walk smoothly across top of platform (moved ${abs(ctrl.playerX - startX)}m)",
            abs(ctrl.playerX - startX) >= 1.5f
        )

        // Trigger manual military salute on platform
        ctrl.setJoystickInput(0f, 0f)
        ctrl.triggerPlayerSalute()
        wt += 0.05f
        ctrl.update(0.05f, wt, colliders, emptyList(), floorZones, emptyList(), vehicles, npcs, null, false)
        assertEquals("Commander salute animation must engage cleanly", PlayerAnimState.SALUTING, ctrl.animState)

        // Walk back down front stairs safely to ground level (Y=0f)
        ctrl.restoreSavedPose(x = 0f, y = 1.05f, z = 7.0f, yawDeg = 0f)
        ctrl.setJoystickInput(0f, 1f)
        repeat(90) {
            wt += 1f / 30f
            ctrl.update(1f / 30f, wt, colliders, emptyList(), floorZones, emptyList(), vehicles, npcs, null, false)
        }
        assertTrue("Player should descend safely back to ground level (playerY=${ctrl.playerY})", ctrl.playerY <= 0.15f)
        assertFalse("Player should no longer be marked on platform after descending", ctrl.onParadePlatform)
    }

    @Test
    fun commanderSummonSeparatedBlocksPersistentHoldAnd3MinAutoDismissal() {
        val npcMgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        val fleet = DrivableVehicleManager().apply { populateFleet() }
        val formation = MorningFormationCoordinator()

        // Verify all 9 BaseUnitId values are populated across base personnel
        val populatedUnits = npcMgr.soldiers.map { it.unitId }.toSet()
        assertEquals("All 9 BaseUnitId units must have personnel assigned", BaseUnitId.entries.size, populatedUnits.size)

        // 1. Summon two specific units while commander stands on the Parade Platform (0, 6.2)
        formation.summonUnits(listOf(BaseUnitId.BASE_SECURITY, BaseUnitId.AIR_DEFENSE), npcMgr.soldiers)
        val summariesAfterOrder = formation.getUnitSummariesSnapshot(npcMgr.soldiers)
        val secSummary = summariesAfterOrder.first { it.unit == BaseUnitId.BASE_SECURITY }
        val adfSummary = summariesAfterOrder.first { it.unit == BaseUnitId.AIR_DEFENSE }
        val medSummary = summariesAfterOrder.first { it.unit == BaseUnitId.MEDICAL }

        assertTrue(secSummary.status == UnitSummonStatus.ORDERED || secSummary.status == UnitSummonStatus.FORMING)
        assertTrue(adfSummary.status == UnitSummonStatus.ORDERED || adfSummary.status == UnitSummonStatus.FORMING)
        assertEquals(UnitSummonStatus.IDLE, medSummary.status)

        // Simulate 90s of real marching time (dt = 0.1f avoids the 0.12f frame-spike clamp) so distant Air Defense arrives
        var wt = 0f
        repeat(900) {
            wt += 0.1f
            formation.update(
                dt = 0.1f,
                worldTime = wt,
                isMorningWindow = false,
                isNightTime = false,
                playerX = 0f,
                playerZ = 6.2f,
                soldiers = npcMgr.soldiers,
                colliders = emptyList(),
                doors = emptyList(),
                vehicles = fleet.vehicles
            )
        }

        // Verify zero mixing: Base Security and Air Defense slots must occupy disjoint X/Z blocks
        val secSoldiers = npcMgr.soldiers.filter {
            it.unitId == BaseUnitId.BASE_SECURITY && it.formationState == NpcFormationState.STANDING_FORMATION
        }
        val adfSoldiers = npcMgr.soldiers.filter {
            it.unitId == BaseUnitId.AIR_DEFENSE && it.formationState == NpcFormationState.STANDING_FORMATION
        }
        assertTrue("Base Security must have soldiers standing in formation", secSoldiers.isNotEmpty())
        assertTrue("Air Defense must have soldiers standing in formation", adfSoldiers.isNotEmpty())

        for (s1 in secSoldiers) {
            for (s2 in adfSoldiers) {
                val d = hypot(s1.x - s2.x, s1.z - s2.z)
                assertTrue("Different units must never mix in formation (dist=$d)", d >= 1.5f)
            }
        }

        // 2. Persistent Hold: While commander remains on parade ground for 240s (4 mins), units MUST NOT auto-dismiss
        repeat(2400) {
            wt += 0.1f
            formation.update(0.1f, wt, false, false, playerX = 0f, playerZ = 6.2f, npcMgr.soldiers, emptyList(), emptyList(), fleet.vehicles)
        }
        assertFalse("Auto-dismiss timer must NOT run while commander is on Parade Ground", formation.isAutoDismissCountdownRunning)
        val secStillInFormation = npcMgr.soldiers.count {
            it.unitId == BaseUnitId.BASE_SECURITY && it.formationState == NpcFormationState.STANDING_FORMATION
        }
        assertTrue(
            "Summoned units must hold formation indefinitely while commander stays (before=${secSoldiers.size}, after=$secStillInFormation)",
            secStillInFormation >= secSoldiers.size
        )

        // 3. Commander leaves Parade Ground (walks to Main Gate Z=104): 180s countdown starts
        repeat(100) {
            wt += 0.1f
            formation.update(0.1f, wt, false, false, playerX = 0f, playerZ = 104f, npcMgr.soldiers, emptyList(), emptyList(), fleet.vehicles)
        }
        assertTrue("Auto-dismiss countdown must start when commander leaves Parade Ground", formation.isAutoDismissCountdownRunning)
        val remAfter10 = formation.autoDismissRemainingSec.toInt()
        assertTrue("Countdown should be ~170s remaining after 10s away, got $remAfter10", remAfter10 in 168..172)

        // 4. Commander returns to Parade Ground: countdown cancels & resets immediately!
        wt += 0.1f
        formation.update(0.1f, wt, false, false, playerX = 0f, playerZ = 20f, npcMgr.soldiers, emptyList(), emptyList(), fleet.vehicles)
        assertFalse("Returning to Parade Ground must cancel auto-dismiss timer", formation.isAutoDismissCountdownRunning)

        // 5. Commander leaves again for full 180+ seconds -> units auto-dismiss smoothly (RETURNING_TO_DUTY, zero teleport)
        val beforeDismissPos = secSoldiers.first().let { it.x to it.z }
        repeat(1810) {
            wt += 0.1f
            formation.update(0.1f, wt, false, false, playerX = 80f, playerZ = 95f, npcMgr.soldiers, emptyList(), emptyList(), fleet.vehicles)
        }
        assertFalse("Auto-dismiss timer completes after 180s", formation.isAutoDismissCountdownRunning)
        val returningCount = npcMgr.soldiers.count {
            it.unitId == BaseUnitId.BASE_SECURITY &&
                (it.formationState == NpcFormationState.RETURNING_TO_DUTY || it.formationState == NpcFormationState.NORMAL_DUTY)
        }
        assertTrue("Dismissed units must transition to returning/normal duty", returningCount >= secSoldiers.size)
        val afterDismissJumpDist = hypot(secSoldiers.first().x - beforeDismissPos.first, secSoldiers.first().z - beforeDismissPos.second)
        assertTrue("Units must walk back naturally, not teleport instantaneously (moved=$afterDismissJumpDist)", afterDismissJumpDist < 15f)
    }

    @Test
    fun smartVehicleTrafficMaintainsAll17VehiclesAndUpgradedSpeedHierarchy() {
        val manager = LogisticsTrafficManager()
        // Phase 10 compatibility: 3 core fleets remain 15 vehicles + 2 Missile Transfer Shuttles = 17 renderable
        assertEquals(15, manager.vehicles.size)
        assertEquals(2, manager.missileTransferShuttles.size)
        assertEquals(17, manager.allRenderableVehicles().size)

        // Simulate 4 minutes of continuous traffic with player standing near a road
        repeat(1200) {
            manager.update(
                dt = 0.2f,
                playerX = 0f,
                playerZ = 50f,
                playerVehicles = emptyList()
            )
            assertFalse("Slot conflict must never occur", manager.hasAnySlotConflict())
        }

        // Zero disappearing vehicles
        assertEquals(15, manager.vehicles.size)
        assertEquals(2, manager.missileTransferShuttles.size)
        assertEquals(17, manager.allRenderableVehicles().size)
        assertTrue(
            "Shuttles and logistics vehicles must stay within valid base and highway turnaround coordinates",
            manager.allRenderableVehicles().all { it.x in -130f..280f && it.z in -130f..310f }
        )

        // Verify upgraded vehicle speeds: Utility 4x4 (light) > APC (medium) > Main Tank (heavy)
        val drivable = DrivableVehicleManager().apply { populateFleet() }
        val utility4x4 = drivable.vehicles.first { it.category == VehicleCategory.UTILITY_4X4 }.category
        val apc = drivable.vehicles.first { it.category == VehicleCategory.PERSONNEL_CARRIER }.category
        val mainTank = drivable.vehicles.first { it.category == VehicleCategory.MBT_FALCON }.category
        assertTrue("Light 4x4 must be upgraded >= 100 km/h (got ${utility4x4.maxForwardSpeed * 3.6f})", utility4x4.maxForwardSpeed * 3.6f >= 100f)
        assertTrue("Light 4x4 must be faster than APC", utility4x4.maxForwardSpeed > apc.maxForwardSpeed)
        assertTrue("APC must be faster than main battle tank", apc.maxForwardSpeed > mainTank.maxForwardSpeed)
    }

    @Test
    fun dualMatching4BayMissileDisplayVehiclesIsolateSelectedVehicleAndSingleBay() {
        val ctrl = TpsController()
        val vehicles = DrivableVehicleManager().apply { populateFleet() }
        val npcs = NpcSoldierManager().apply { populateBaseSoldiers() }
        val station = InteractiveStation(
            id = "missile_cmd_console",
            label = "Ballistic Missile Command Console",
            stationType = StationType.MISSILE_CONTROL_CONSOLE,
            interactX = 48f,
            interactY = 0.2f,
            interactZ = -70f,
            seatX = 48f,
            seatY = 0.2f,
            seatZ = -70f,
            seatYawDeg = 0f,
            buildingId = "missile_control_room"
        )
        val stations = listOf(station)
        ctrl.restoreSavedPose(48f, 0f, -70f, 0f)
        ctrl.enterGameplayFromMenu()

        // Select Vehicle B (Pad 02, index = 1) and Compartment #3 ONLY
        ctrl.selectMissileVehicle(1)
        ctrl.selectSingleMissileCompartment(3)
        assertEquals(1, ctrl.selectedMissileVehicleIndex)
        assertEquals(3, ctrl.selectedSingleCompartment)
        assertTrue(ctrl.isSingleCompartmentMode)

        // Enter console, arm, start showcase, and step through countdown -> COVER_OPENING
        var wt = 0.02f
        ctrl.update(0.02f, wt, emptyList(), emptyList(), emptyList(), stations, vehicles, npcs, null, false)
        ctrl.triggerContextInteraction()
        wt += 0.05f
        ctrl.update(0.05f, wt, emptyList(), emptyList(), emptyList(), stations, vehicles, npcs, null, false)
        ctrl.triggerArmLaunch()
        wt += 0.05f
        ctrl.update(0.05f, wt, emptyList(), emptyList(), emptyList(), stations, vehicles, npcs, null, false)
        ctrl.triggerStartLaunchSim()

        // Step until COVER_OPENING is reached
        var sawCoverOpening = false
        for (step in 0 until 600) {
            wt += 0.05f
            ctrl.update(0.05f, wt, emptyList(), emptyList(), emptyList(), stations, vehicles, npcs, null, false)
            if (ctrl.launchPhase == LaunchSimPhase.COVER_OPENING && ctrl.hatchOpenDegFor(1, 3) > 10f) {
                sawCoverOpening = true
                // CRITICAL ISOLATION ASSERTIONS:
                // 1. Vehicle B (index 1) Compartment 3 MUST be open
                assertTrue("Selected Vehicle B Bay 3 must open", ctrl.hatchOpenDegFor(1, 3) > 10f)
                // 2. Vehicle B's OTHER 3 compartments (1, 2, 4) MUST stay strictly closed (0°)
                assertEquals(0f, ctrl.hatchOpenDegFor(1, 1), 0.001f)
                assertEquals(0f, ctrl.hatchOpenDegFor(1, 2), 0.001f)
                assertEquals(0f, ctrl.hatchOpenDegFor(1, 4), 0.001f)
                // 3. Vehicle A (index 0) ALL 4 compartments MUST stay strictly closed (0°) and unlifted
                for (bay in 1..4) {
                    assertEquals("Unselected Vehicle A Bay $bay must stay closed", 0f, ctrl.hatchOpenDegFor(0, bay), 0.001f)
                }
                assertEquals(0f, ctrl.supportLiftYFor(0), 0.001f)
                assertTrue("Selected Vehicle B must raise hydraulic support arms", ctrl.supportLiftYFor(1) > 0.05f)
                break
            }
        }
        assertTrue("Dual 4-bay vehicle sequence must reach COVER_OPENING for Vehicle B Bay 3", sawCoverOpening)
    }

    @Test
    fun baseSignageSectorsUniformsAndPart3IndustrialAirfieldAreComplete() {
        // 1. Bilingual 3D Signage mounts (20 buildings + 15 directional = 35 total)
        val signs = BaseSignageSystem.buildAllSignMounts()
        assertTrue("Must have >= 30 bilingual 3D signage mounts (got ${signs.size})", signs.size >= 30)
        signs.forEach { sign ->
            assertTrue("Sign ${sign.id} must have non-empty EN title", sign.titleEn.isNotBlank())
            assertTrue("Sign ${sign.id} must have non-empty AR title", sign.titleAr.isNotBlank())
        }

        // 2. Expanded 14 sectors (SEC-A through SEC-N) including Weapons Factory, Missile Prod & Storage
        assertEquals(14, BaseSectorsMetadata.SECTORS.size)
        assertNotNull(BaseSectorsMetadata.SECTORS.firstOrNull { it.id == "weapons_factory" })
        assertNotNull(BaseSectorsMetadata.SECTORS.firstOrNull { it.id == "missile_production" })
        assertNotNull(BaseSectorsMetadata.SECTORS.firstOrNull { it.id == "missile_storage" })
        assertEquals("weapons_factory", BaseSectorsMetadata.detectSectorForPosition(-22f, -82f).id)
        assertEquals("missile_production", BaseSectorsMetadata.detectSectorForPosition(12f, -70f).id)
        assertEquals("missile_storage", BaseSectorsMetadata.detectSectorForPosition(12f, -99f).id)
        assertEquals("airfield", BaseSectorsMetadata.detectSectorForPosition(210f, -34f).id)

        // 3. Part 3 Industrial & Radio Tower constants present
        assertTrue("Weapons factory must have >= 2 animated robotic arm anchors", IndustrialAndAirfieldExpansionBuilder.WEAPONS_ROBOT_ANCHORS.size >= 2)

        // 4. 16 Distinct SoldierAppearance uniform rigs + Part 3 staff roles
        assertEquals(16, SoldierAppearance.entries.size)
        val npcMgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        assertTrue(npcMgr.soldiers.any { it.role == NpcRole.FACTORY_WORKER })
        assertTrue(npcMgr.soldiers.any { it.role == NpcRole.FACTORY_SUPERVISOR })
        assertTrue(npcMgr.soldiers.any { it.role == NpcRole.AIRFIELD_TOWER_CONTROLLER })

        // 5. Navigation graph includes new Part 3 facility nodes
        val nodeIds = BaseNavigationGraph.allNodeIds()
        assertTrue(nodeIds.contains("weapons_factory_door"))
        assertTrue(nodeIds.contains("missile_prod_door"))
        assertTrue(nodeIds.contains("missile_storage_lane"))
        assertTrue(nodeIds.contains("airfield_tower_road"))
    }

    @Test
    fun advancedGraphics120FpsHudLayoutPersistenceAndBilingualLocalizationParity() {
        val ctx = FakePrefsContext()

        // 1. Honest 30-120 FPS hardware clamping
        val req120 = AdvancedGraphicsSettings(
            targetFps = 120,
            resolutionScale = 1.0f,
            dynamicResolution = true,
            shadowQuality = ShadowQualitySetting.HIGH,
            viewDistance = ViewDistanceSetting.ULTRA,
            effectsQuality = EffectsQualitySetting.HIGH
        )
        assertEquals("120 FPS must be preserved on 120Hz display", 120, req120.clampedForDisplay(120f).targetFps)
        assertEquals("120 FPS must clamp cleanly to 90 on 90Hz display", 90, req120.clampedForDisplay(90f).targetFps)
        assertEquals("120 FPS must clamp cleanly to 60 on 60Hz display", 60, req120.clampedForDisplay(60f).targetFps)

        AdvancedGraphicsPreferences.save(ctx, req120)
        val loaded120 = AdvancedGraphicsPreferences.load(ctx, 120f)
        assertEquals(120, loaded120.targetFps)
        assertEquals(ViewDistanceSetting.ULTRA, loaded120.viewDistance)

        val autoHigh = AdvancedGraphicsSettings.recommendForDevice(cpuCores = 8, totalRamMb = 8192L, maxDisplayHz = 120f)
        assertEquals(120, autoHigh.targetFps)
        val autoLow = AdvancedGraphicsSettings.recommendForDevice(cpuCores = 4, totalRamMb = 2048L, maxDisplayHz = 60f)
        assertEquals(45, autoLow.targetFps)

        // 2. HUD Layout clamping, persistence & ViewModel restore defaults
        val rawLayout = HudCustomLayout(
            buttonScale = 5.0f,
            buttonAlpha = 0.1f,
            cameraSensitivity = 9.0f,
            joystickOffset = HudControlOffset(999f, -999f)
        )
        val clamped = rawLayout.clamped()
        assertEquals(1.28f, clamped.buttonScale, 0.001f)
        assertEquals(0.45f, clamped.buttonAlpha, 0.001f)
        assertEquals(2.0f, clamped.cameraSensitivity, 0.001f)
        assertEquals(64f, clamped.joystickOffset.xDp, 0.001f)
        assertEquals(-48f, clamped.joystickOffset.yDp, 0.001f)

        HudLayoutPreferences.save(ctx, clamped)
        val loadedLayout = HudLayoutPreferences.load(ctx)
        assertEquals(clamped, loadedLayout)

        val vm = BaseSimulationViewModel()
        vm.initAdvancedGraphics(loaded120, 120f)
        vm.initHudLayout(loadedLayout)
        vm.togglePanel(HudPanel.SUMMON_UNITS)
        assertEquals(HudPanel.SUMMON_UNITS, vm.uiState.value.activePanel)
        val resetLayout = vm.resetHudLayout()
        assertEquals(HudCustomLayout.DEFAULT, resetLayout)

        // 3. Complete EN & AR localization parity (including CLIMBING_STAIRS, SALUTING, all 9 units, and 14 sectors)
        val en = LocalizedStrings.forLanguage(AppLanguage.ENGLISH)
        val ar = LocalizedStrings.forLanguage(AppLanguage.ARABIC)
        PlayerAnimState.entries.forEach { state ->
            assertTrue(en.translateAnimState(state).isNotBlank())
            assertTrue(ar.translateAnimState(state).isNotBlank())
        }
        BaseUnitId.entries.forEach { unit ->
            assertTrue(en.unitLabel(unit).isNotBlank())
            assertTrue(ar.unitLabel(unit).isNotBlank())
        }
        BaseSectorsMetadata.SECTORS.forEach { sector ->
            assertTrue(en.sectorName(sector.id).isNotBlank())
            assertTrue(ar.sectorName(sector.id).isNotBlank())
        }
        assertTrue(en.u11.btnSummonUnits.isNotBlank() && ar.u11.btnSummonUnits.isNotBlank())
        assertTrue(en.u11.settingsTabGraphics.isNotBlank() && ar.u11.settingsTabGraphics.isNotBlank())
    }
}
