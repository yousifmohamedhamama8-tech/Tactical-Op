package com.example

import com.example.engine.AABB
import com.example.engine.BaseSignageSystem
import com.example.engine.DynamicPropsBuilder
import com.example.engine.HumanoidPose
import com.example.engine.MeshBuilder
import com.example.engine.PlayerAnimState
import com.example.engine.SoldierAppearance
import com.example.engine.TpsController
import com.example.ui.AppLanguage
import com.example.ui.LocalizedStrings
import com.example.ui.Update12Strings
import com.example.world.BaseExpansionAndMosqueBuilder
import com.example.world.BaseUnitId
import com.example.world.BuildingInteriorType
import com.example.world.BuildingInteriorsBuilder
import com.example.world.ControlRoomDynamicFeed
import com.example.world.ControlRoomLiveState
import com.example.world.ControlRoomScreenKind
import com.example.world.DailyLunchRoutineCoordinator
import com.example.world.DailyRoutinePhase
import com.example.world.DailySoldierLifeCoordinator
import com.example.world.DrivableVehicleManager
import com.example.world.EnterableFloorZone
import com.example.world.FormationPhase
import com.example.world.InteractiveDoor
import com.example.world.InteractiveStation
import com.example.world.LogisticsTrafficManager
import com.example.world.LogisticsVehicleState
import com.example.world.MorningFormationCoordinator
import com.example.world.MorningFormationStage
import com.example.world.NightSecuritySystem
import com.example.world.NightlyBaseRoutineCoordinator
import com.example.world.NpcFormationState
import com.example.world.NpcRole
import com.example.world.NpcSoldierManager
import com.example.world.NpcState
import com.example.world.OutsideCityDistrictKind
import com.example.world.UnitBarracksRegistry
import com.example.world.WorldExpansionTownsBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/**
 * IRON BASE — UPDATE 14 Comprehensive Pure-JVM Verification Suite (Parts 1, 2, and 3).
 *
 * Verifies:
 *  1. Expanded continuous military base perimeter & detailed enterable Base Mosque
 *  2. Full 2-day repeating daily routine schedule (9 units, sequential formation, shared 3-min hold, mosque prayer)
 *  3. All vehicle categories, zero parade ground vehicles, fleet separation & continuous Ackermann reverse parking
 *  4. Physically mounted searchlights (10 total, fixed HQ roof mounts), 14 fixed entrance guards & night-only patrol shift
 *  5. Command HQ animated fictional Radar Display & Meeting Room
 *  6. Al-Manara outside city (5 districts), 5 connected towns & expanded explorable world bounds
 *  7. Distinct Military Base Commander outfit & advanced zero-slide humanoid animations
 */
class Update14SimulationTest {

    // =========================================================================
    // SUITE 1 — EXPANDED MILITARY BASE PERIMETER & DETAILED ENTERABLE MOSQUE
    // =========================================================================

    @Test
    fun suite1_expandedPerimeterContinuityAndDetailedBaseMosqueCompound() {
        assertTrue(
            "Expanded perimeter wall segments must connect cleanly with zero unintended gaps",
            BaseExpansionAndMosqueBuilder.validateExpandedPerimeterContinuity()
        )
        assertEquals(9, BaseExpansionAndMosqueBuilder.EXPANDED_PERIMETER_SEGMENTS.size)
        assertEquals(4, BaseExpansionAndMosqueBuilder.EXPANDED_WATCHTOWERS.size)

        // Verify inside/outside perimeter classification
        assertTrue(BaseExpansionAndMosqueBuilder.isInsideExpandedBasePerimeter(-168f, 18f))   // Base Mosque in West Annex
        assertTrue(BaseExpansionAndMosqueBuilder.isInsideExpandedBasePerimeter(220f, -20f))   // East Airfield
        assertTrue(BaseExpansionAndMosqueBuilder.isInsideExpandedBasePerimeter(205f, 85f))    // Dedicated Logistics Complex
        assertFalse(BaseExpansionAndMosqueBuilder.isInsideExpandedBasePerimeter(-310f, 150f)) // Outside Al-Manara City

        // Build pure-JVM geometry, colliders, interactive mosque door & interior floor zone
        val mb = MeshBuilder("test_update14_perimeter_mosque")
        val colliders = ArrayList<AABB>()
        val doors = ArrayList<InteractiveDoor>()
        val floors = ArrayList<EnterableFloorZone>()
        BaseExpansionAndMosqueBuilder.populateExpandedPerimeterAndMosque(mb, colliders, doors, floors)

        assertTrue("Expanded perimeter + mosque must emit structural colliders", colliders.size >= 16)
        val mosqueDoor = doors.firstOrNull { it.id == "door_base_mosque" }
        assertNotNull("Base Mosque must register interactive door_base_mosque", mosqueDoor)
        assertEquals(BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_X, mosqueDoor!!.centerX, 2.0f)
        assertEquals(BaseExpansionAndMosqueBuilder.MOSQUE_DOOR_Z, mosqueDoor.centerZ, 2.0f)
        assertTrue("Base Mosque must register an enterable prayer hall floor zone", floors.any { it.buildingName.contains("MOSQUE", ignoreCase = true) })

        // Verify all 24 prayer slots lie strictly inside the prayer hall with safe spacing & Qibla facing (-90 deg)
        val slots = BaseExpansionAndMosqueBuilder.MOSQUE_PRAYER_SLOTS
        assertEquals(24, slots.size)
        for (i in slots.indices) {
            val (sx, sz, syaw) = slots[i]
            assertTrue("Prayer slot $i X=$sx must lie inside mosque prayer hall", sx in -176.5f..-160.0f)
            assertTrue("Prayer slot $i Z=$sz must lie inside mosque prayer hall", sz in 10.5f..25.5f)
            assertEquals(-90f, syaw, 0.01f)
            for (j in i + 1 until slots.size) {
                val dist = hypot(sx - slots[j].first, sz - slots[j].second)
                assertTrue("Prayer slots $i and $j must not overlap (dist=$dist)", dist >= 2.0f)
            }
        }

        // Verify zero floating signs across the entire expanded base including Base Mosque signage
        assertTrue(BaseSignageSystem.validateAllSignMounts())
        val signIds = BaseSignageSystem.buildAllSignMounts().map { it.id }.toSet()
        assertTrue("Missing sign_base_mosque", signIds.contains("sign_base_mosque"))
    }

    // =========================================================================
    // SUITE 2 — FULL 2-DAY REPEATING ROUTINES, SEQUENTIAL FORMATION & PRAYER
    // =========================================================================

    @Test
    fun suite2_twoFullInGameDaysRepeatDailySchedulesSequentialFormationAndMosquePrayer() {
        assertEquals(
            "All 9 base units must have authoritative daily schedules",
            BaseUnitId.entries.size,
            DailySoldierLifeCoordinator.UNIT_SCHEDULES.size
        )

        val npcManager = NpcSoldierManager().apply { populateBaseSoldiers() }
        val formation = MorningFormationCoordinator()
        val dailyLife = DailySoldierLifeCoordinator()
        val lunch = DailyLunchRoutineCoordinator()
        val nightRoutine = NightlyBaseRoutineCoordinator()

        val doors = ArrayList<InteractiveDoor>()
        BaseExpansionAndMosqueBuilder.populateExpandedPerimeterAndMosque(
            MeshBuilder("test_mosque_doors"), ArrayList(), doors, ArrayList()
        )
        val mosqueDoor = doors.first { it.id == "door_base_mosque" }

        var worldTime = 0f
        var sawSharedHold = false
        var sawSharedHoldCountdownContinueWhileCommanderAway = false
        var sawPrayingSoldier = false
        var sawMosqueDoorOpenedForPrayer = false
        var sawEveningDutyPhase = false
        var sawMiddayTrainingPhase = false

        // Simulate 2 complete in-game days (Day 1 & Day 2) cleanly stepping through all daily schedule blocks!
        for (day in 1..2) {
            // 1. Morning Formation window (06:00 .. 08:30): sequential departure -> shared 3-min hold -> auto-dismiss
            var morningTicks = 0
            var prevHoldRemaining = Float.MAX_VALUE
            while (morningTicks < 2400) {
                worldTime += 0.12f
                val hour = 6.2f + (morningTicks / 2400f) * 1.9f
                // Commander stands near platform early, then walks far away to prove shared 3-min hold continues!
                val cmdX = if (morningTicks < 450) 0f else 95f
                val cmdZ = if (morningTicks < 450) 3.5f else 95f

                formation.update(
                    dt = 0.12f,
                    worldTime = worldTime,
                    isMorningWindow = (hour in 6.0f..8.25f),
                    isNightTime = false,
                    playerX = cmdX,
                    playerZ = cmdZ,
                    soldiers = npcManager.soldiers,
                    colliders = emptyList(),
                    doors = doors,
                    vehicles = emptyList()
                )
                dailyLife.update(
                    dt = 0.12f,
                    worldTimeHours = hour,
                    soldiers = npcManager.soldiers,
                    staticColliders = emptyList(),
                    doors = doors
                )
                if (formation.sharedHoldCountdownActive) {
                    sawSharedHold = true
                    if (cmdX > 80f && formation.sharedHoldRemainingSec < prevHoldRemaining) {
                        sawSharedHoldCountdownContinueWhileCommanderAway = true
                    }
                    prevHoldRemaining = formation.sharedHoldRemainingSec
                }
                // Verify every standing soldier in parade formation is strictly in front of platform (Z >= 13.3)
                for (s in npcManager.soldiers) {
                    if (s.formationState == NpcFormationState.STANDING_FORMATION) {
                        assertTrue(
                            "Day $day: standing formation soldier ${s.id} at Z=${s.z} must stay strictly in front of platform",
                            s.z >= UnitBarracksRegistry.PARADE_MIN_FRONT_Z - 0.5f
                        )
                        assertFalse("Fixed entrance guard ${s.id} must NEVER be pulled into parade formation", s.isFixedEntranceGuard)
                    }
                }
                morningTicks++
                if (formation.completedFormationCyclesCount >= day && formation.phase == FormationPhase.INACTIVE) {
                    break
                }
            }
            assertTrue("Day $day must complete a full morning formation cycle", formation.completedFormationCyclesCount >= day)

            // 2. Midday Training (10:30)
            repeat(60) {
                worldTime += 0.1f
                dailyLife.update(0.1f, 10.5f, npcManager.soldiers, emptyList(), doors)
            }
            if (dailyLife.currentPhase == DailyRoutinePhase.MIDDAY_TRAINING) sawMiddayTrainingPhase = true

            // 3. Lunch & Afternoon Rest (13:00 .. 15:00)
            repeat(80) {
                worldTime += 0.1f
                lunch.update(0.1f, worldTime, isLunchWindow = true, isNightTime = false, soldiers = npcManager.soldiers, doors = doors, colliders = emptyList(), vehicles = emptyList())
                dailyLife.update(0.1f, 14.8f, npcManager.soldiers, emptyList(), doors)
            }
            // Clear lunch state before prayer window
            repeat(60) {
                worldTime += 0.1f
                lunch.update(0.1f, worldTime, isLunchWindow = false, isNightTime = false, soldiers = npcManager.soldiers, doors = doors, colliders = emptyList(), vehicles = emptyList())
            }

            // 4. Evening Base Mosque Prayer Window (16:15 .. 17:45)
            repeat(700) {
                worldTime += 0.12f
                dailyLife.update(0.12f, 16.6f, npcManager.soldiers, emptyList(), doors)
                mosqueDoor.update(0.12f)
                if (mosqueDoor.isOpen) sawMosqueDoorOpenedForPrayer = true
                for (s in npcManager.soldiers) {
                    if (s.state == NpcState.PRAYING) {
                        sawPrayingSoldier = true
                        assertFalse("Fixed guard ${s.id} must NOT leave post for prayer", s.isFixedEntranceGuard)
                        assertNotEquals("Doctor must NOT leave hospital for prayer", NpcRole.HOSPITAL_DOCTOR, s.role)
                        assertNotEquals("Gate inspector must NOT leave gate for prayer", NpcRole.GATE_INSPECTOR, s.role)
                    }
                }
            }

            // 5. Evening Duties (19:00) + Night Routine (22:30) -> triggers clean rollover for next day
            repeat(40) {
                worldTime += 0.1f
                dailyLife.update(0.1f, 19.0f, npcManager.soldiers, emptyList(), doors)
            }
            if (dailyLife.currentPhase == DailyRoutinePhase.EVENING_DUTIES) sawEveningDutyPhase = true

            repeat(40) {
                worldTime += 0.1f
                nightRoutine.update(0.1f, worldTime, isNightTime = true, soldiers = npcManager.soldiers, doors = doors, colliders = emptyList(), vehicles = emptyList())
                formation.update(0.1f, worldTime, isMorningWindow = false, isNightTime = true, playerX = 0f, playerZ = 50f, soldiers = npcManager.soldiers, colliders = emptyList(), doors = doors, vehicles = emptyList())
                dailyLife.update(0.1f, 22.5f, npcManager.soldiers, emptyList(), doors)
            }
            // Wake back to dawn for Day 2 rollover
            repeat(40) {
                worldTime += 0.1f
                nightRoutine.update(0.1f, worldTime, isNightTime = false, soldiers = npcManager.soldiers, doors = doors, colliders = emptyList(), vehicles = emptyList())
            }
        }

        assertTrue("Formation must enter single shared 3-minute hold", sawSharedHold)
        assertTrue("Shared 3-minute hold must keep counting down even when commander leaves parade ground", sawSharedHoldCountdownContinueWhileCommanderAway)
        assertTrue("Day 1 + Day 2 must complete at least 2 repeating morning formation cycles", formation.completedFormationCyclesCount >= 2)
        assertTrue("DailySoldierLifeCoordinator must track completed day rollover", dailyLife.completedDaysCount >= 1)
        assertTrue("Midday training phase must execute cleanly", sawMiddayTrainingPhase)
        assertTrue("Evening duty phase must execute cleanly", sawEveningDutyPhase)
        assertTrue("Off-duty soldiers must walk to Base Mosque and perform respectful prayer", sawPrayingSoldier)
        assertTrue("Base Mosque door must auto-open for praying soldiers", sawMosqueDoorOpenedForPrayer)

        // Verify bilingual translation exists for EVENING_PRAYER
        assertTrue(Update12Strings.forLanguage(AppLanguage.ENGLISH).translateDailyPhase(DailyRoutinePhase.EVENING_PRAYER).isNotBlank())
        assertTrue(Update12Strings.forLanguage(AppLanguage.ARABIC).translateDailyPhase(DailyRoutinePhase.EVENING_PRAYER).isNotBlank())
    }

    // =========================================================================
    // SUITE 3 — PARADE GROUND VEHICLE RESTRICTION & ACKERMANN REVERSE PARKING
    // =========================================================================

    @Test
    fun suite3_zeroVehiclesInParadeGroundAndContinuousAckermannReverseParking() {
        val traffic = LogisticsTrafficManager()

        assertTrue("Initial fleet & slot configuration must have zero parade ground vehicles", traffic.validateNoVehiclesInParadeGround())
        assertTrue("General Supplies and Military Stores fleets must stay strictly separated", traffic.validateFleetWarehouseSeparation())

        var sawReversing = false
        var maxObservedReverseYawRate = 0f

        // Simulate 1800 ticks (90 seconds) across all 15 logistics, stores, and soldier transport vehicles
        repeat(1800) {
            traffic.update(dt = 0.05f, playerX = 0f, playerZ = 104f, playerVehicles = emptyList())
            assertTrue(
                "Zero vehicles may EVER enter the Central Parade Ground (X: -38..+38, Z: 3.5..43.5)",
                traffic.validateNoVehiclesInParadeGround()
            )
            for (v in traffic.vehicles) {
                assertTrue("Vehicle ${v.id} coords must remain finite", v.x.isFinite() && v.z.isFinite() && v.yawDeg.isFinite())
                if (v.state == LogisticsVehicleState.REVERSING_INTO_BAY) {
                    sawReversing = true
                    assertTrue("Reverse lights must illuminate while reversing", v.reverseLightsOn)
                }
                if (v.maxObservedReverseYawRateDegSec > maxObservedReverseYawRate) {
                    maxObservedReverseYawRate = v.maxObservedReverseYawRateDegSec
                }
            }
        }

        assertEquals("All 15 fleet vehicles must remain persistent (zero vanishing)", 15, traffic.vehicles.size)
        assertTrue("At least one fleet truck must perform realistic reverse-into-bay parking", sawReversing)
        assertTrue(
            "Ackermann reverse yaw rate must stay smooth and realistic (<= 45 deg/s, zero instant 180 snaps); observed=$maxObservedReverseYawRate",
            maxObservedReverseYawRate <= 45.0f
        )
        assertFalse("Zero slot conflicts permitted", traffic.hasAnySlotConflict())
    }

    // =========================================================================
    // SUITE 4 — FIXED SEARCHLIGHT MOUNTS, 14 FIXED GUARDS & NIGHT-ONLY PATROLS
    // =========================================================================

    @Test
    fun suite4_physicallyMountedSearchlightsFixedEntranceGuardsAndNightOnlyPatrols() {
        val security = NightSecuritySystem()
        assertEquals("Expanded base must have 10 physically mounted searchlights", 10, security.spotlights.size)
        assertTrue("Every searchlight must be physically anchored atop a real structure", security.validateAllSearchlightMounts())

        // Verify HQ roof searchlights sit on actual Command HQ roof (Z = -20.5, NOT floating at Z = -6.5!)
        val hqSpots = security.spotlights.filter { it.id.startsWith("spot_hq_") }
        assertEquals(2, hqSpots.size)
        for (spot in hqSpots) {
            assertEquals(-20.5f, spot.mountZ, 0.25f)
            assertEquals(NightSecuritySystem.COMMAND_HQ_ROOF_TOP_Y, spot.structureTopY, 0.05f)
            assertTrue("Turret head sits strictly on top of pedestal above HQ roof", spot.mountY > spot.structureTopY)
        }

        // Verify strict day/night polarity
        security.update(0.1f, nightFactor = 0.0f, worldTimeHours = 12.0f)
        assertFalse(security.isNightSecurityActive)
        assertEquals(0f, security.spotlightIntensity, 0.0001f)

        security.update(0.1f, nightFactor = 0.55f, worldTimeHours = 18.4f)
        assertTrue("Searchlights must smoothly ramp on at dusk", security.isNightSecurityActive)
        assertTrue(security.spotlightIntensity in 0.05f..0.98f)

        security.update(0.1f, nightFactor = 1.0f, worldTimeHours = 22.5f)
        assertTrue(security.isNightSecurityActive)
        assertEquals(10, security.activeSpotlightCount())

        // Verify 14 permanent fixed entrance guards (2 on opposite sides of 7 major entrances)
        val npcManager = NpcSoldierManager().apply { populateBaseSoldiers() }
        val fixedGuards = npcManager.fixedEntranceGuards()
        assertEquals("Must have exactly 14 permanent fixed entrance guards (2 per 7 entrances)", 14, fixedGuards.size)
        val guardStartPositions = fixedGuards.associate { it.id to (it.x to it.z) }

        val nightPatrols = npcManager.nightPatrolSoldiers()
        assertTrue("Base must have dedicated night security patrol soldiers", nightPatrols.isNotEmpty())
        val patrolStartPositions = nightPatrols.associate { it.id to (it.x to it.z) }

        // Daytime simulation: fixed guards stay planted AND night patrols stay stationary at staging posts
        repeat(100) { i ->
            npcManager.updateAll(
                dt = 0.1f,
                worldTime = i * 0.1f,
                playerX = 0f,
                playerY = 0f,
                playerZ = 104f,
                colliders = emptyList(),
                vehicles = emptyList(),
                doors = emptyList(),
                isNightTime = false,
                onSaluteSound = {}
            )
        }
        for (g in fixedGuards) {
            val (gx0, gz0) = guardStartPositions.getValue(g.id)
            val drift = hypot(g.x - gx0, g.z - gz0)
            assertTrue("Fixed entrance guard ${g.id} must remain stationary at entrance (drift=$drift)", drift < 0.15f)
        }
        for (p in nightPatrols) {
            val (px0, pz0) = patrolStartPositions.getValue(p.id)
            val dayMove = hypot(p.x - px0, p.z - pz0)
            assertTrue("Night patrol soldier ${p.id} must NOT roam during daytime (moved=$dayMove)", dayMove < 0.15f)
        }

        // Nighttime simulation: night patrols actively walk perimeter routes while fixed guards remain planted!
        repeat(140) { i ->
            npcManager.updateAll(
                dt = 0.1f,
                worldTime = 20f + i * 0.1f,
                playerX = 0f,
                playerY = 0f,
                playerZ = 104f,
                colliders = emptyList(),
                vehicles = emptyList(),
                doors = emptyList(),
                isNightTime = true,
                onSaluteSound = {}
            )
        }
        for (g in fixedGuards) {
            val (gx0, gz0) = guardStartPositions.getValue(g.id)
            val drift = hypot(g.x - gx0, g.z - gz0)
            assertTrue("Fixed entrance guard ${g.id} must stay at post at night too (drift=$drift)", drift < 0.15f)
        }
        val movedNightPatrols = nightPatrols.count { p ->
            val (px0, pz0) = patrolStartPositions.getValue(p.id)
            hypot(p.x - px0, p.z - pz0) > 1.5f
        }
        assertTrue("Night security patrols must actively patrol at night ($movedNightPatrols moved)", movedNightPatrols >= 1)
    }

    // =========================================================================
    // SUITE 5 — COMMAND HQ FICTIONAL RADAR DISPLAY & MEETING ROOM
    // =========================================================================

    @Test
    fun suite5_commandHqMountsAnimatedFictionalRadarDisplayInBothLanguages() {
        val stations = ArrayList<InteractiveStation>()
        BuildingInteriorsBuilder.buildInteriorInsideBuilding(
            mb = MeshBuilder("test_u14_hq"),
            colliders = ArrayList(),
            doors = ArrayList(),
            floorZones = ArrayList(),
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

        assertTrue(
            "Command HQ Zone 1 must mount the fictional RADAR_TRACKING wall display",
            BuildingInteriorsBuilder.controlRoomMonitors.any {
                it.roomId == "hq_main" && it.screenKind == ControlRoomScreenKind.RADAR_TRACKING
            }
        )
        assertTrue("HQ Meeting Room must preserve interactive Commander Chair", stations.any { it.id == "hq_commander_chair" })

        val state0 = ControlRoomLiveState(worldClockFormatted = "10:15", rotationTick = 0)
        val state1 = ControlRoomLiveState(worldClockFormatted = "10:15", rotationTick = 1)
        val radarEn0 = ControlRoomDynamicFeed.buildScreen(ControlRoomScreenKind.RADAR_TRACKING, state0, AppLanguage.ENGLISH)
        val radarEn1 = ControlRoomDynamicFeed.buildScreen(ControlRoomScreenKind.RADAR_TRACKING, state1, AppLanguage.ENGLISH)
        val radarAr0 = ControlRoomDynamicFeed.buildScreen(ControlRoomScreenKind.RADAR_TRACKING, state0, AppLanguage.ARABIC)

        assertFalse(radarEn0.isRtl)
        assertTrue(radarAr0.isRtl)
        assertNotEquals("Radar sweep tick must advance revision key & azimuth", radarEn0.revisionKey, radarEn1.revisionKey)
        assertNotEquals("English and Arabic radar screens must differ", radarEn0.headerTitle, radarAr0.headerTitle)
    }

    // =========================================================================
    // SUITE 6 — AL-MANARA OUTSIDE CITY (5 DISTRICTS), 5 TOWNS & WORLD BOUNDS
    // =========================================================================

    @Test
    fun suite6_alManaraOutsideCityFiveDistrictsFiveTownsAndExpandedWorldBounds() {
        assertTrue(
            "Outside Al-Manara City districts must pass clearance & overlap validation",
            WorldExpansionTownsBuilder.validateOutsideCityClearance()
        )
        assertEquals(5, WorldExpansionTownsBuilder.CITY_DISTRICTS.size)
        assertEquals(
            OutsideCityDistrictKind.entries.toSet(),
            WorldExpansionTownsBuilder.CITY_DISTRICTS.map { it.kind }.toSet()
        )
        assertEquals("Outside regional network must connect 5 towns", 5, WorldExpansionTownsBuilder.TOWNS.size)

        // Expanded explorable world bounds match Update 14 expansion
        assertTrue(WorldExpansionTownsBuilder.WORLD_MIN_X <= -560f)
        assertTrue(WorldExpansionTownsBuilder.WORLD_MAX_X >= 580f)
        assertTrue(WorldExpansionTownsBuilder.WORLD_MIN_Z <= -480f)
        assertTrue(WorldExpansionTownsBuilder.WORLD_MAX_Z >= 620f)

        // Every town and city district returns a non-empty bilingual name & is cleared of desert rock spawns
        for (town in WorldExpansionTownsBuilder.TOWNS) {
            assertEquals(town.nameEn, WorldExpansionTownsBuilder.nearestTownName(town.cx, town.cz, isArabic = false))
            assertEquals(town.nameAr, WorldExpansionTownsBuilder.nearestTownName(town.cx, town.cz, isArabic = true))
            assertTrue(WorldExpansionTownsBuilder.isInsideTownOrRegionalCorridor(town.cx, town.cz))
        }
        for (district in WorldExpansionTownsBuilder.CITY_DISTRICTS) {
            assertTrue(district.nameEn.isNotBlank() && district.nameAr.isNotBlank())
            val dcx = (district.minX + district.maxX) * 0.5f
            val dcz = (district.minZ + district.maxZ) * 0.5f
            assertTrue(WorldExpansionTownsBuilder.isInsideTownOrRegionalCorridor(dcx, dcz))
        }
    }

    // =========================================================================
    // SUITE 7 — MILITARY BASE COMMANDER OUTFIT & ADVANCED HUMANOID ANIMATIONS
    // =========================================================================

    @Test
    fun suite7_distinctMilitaryCommanderUniformAndAdvancedZeroSlideAnimations() {
        val cmdProfile = DynamicPropsBuilder.uniformProfileFor(SoldierAppearance.PLAYER_COMMANDER)
        assertEquals(DynamicPropsBuilder.HEADGEAR_COMMANDER_PEAKED_CAP, cmdProfile.headgearStyle)
        assertEquals(4, cmdProfile.rankStarCount)
        assertTrue("Commander must wear gold epaulets", cmdProfile.hasEpaulets)
        assertTrue("Commander must wear chest medal ribbons", cmdProfile.hasMedalRibbons)
        assertTrue("Commander must wear diagonal Sam Browne belt", cmdProfile.hasSamBrowneBelt)
        assertTrue("Commander must wear gold trouser stripes", cmdProfile.hasTrouserStripe)

        // Verify Commander headgear & insignia profile is strictly unique compared to every NPC appearance
        for (other in SoldierAppearance.entries) {
            if (other == SoldierAppearance.PLAYER_COMMANDER) continue
            val p = DynamicPropsBuilder.uniformProfileFor(other)
            assertNotEquals("No NPC appearance may share Commander Peaked Cap style", cmdProfile.headgearStyle, p.headgearStyle)
            assertTrue("No NPC appearance may match 4-star Commander rank", p.rankStarCount < cmdProfile.rankStarCount)
        }

        // Verify all new Update 14 HumanoidPose animations produce finite valid joint rotations
        val pose = HumanoidPose()
        val checks = listOf<() -> Unit>(
            { HumanoidPose.setPrayer(pose, 2.0f) },
            { HumanoidPose.setPrayer(pose, 9.0f) },
            { HumanoidPose.setPrayer(pose, 15.0f) },
            { HumanoidPose.setPrayer(pose, 20.0f) },
            { HumanoidPose.setAttention(pose, 1.2f, 0.4f, holdingWeapon = false) },
            { HumanoidPose.setBackwardWalk(pose, 2.4f, 0.55f, holdingWeapon = false) },
            { HumanoidPose.setCommanderInspect(pose, 3.1f) },
            { HumanoidPose.setGuardObserve(pose, 4.5f, 0.8f, holdingWeapon = true) },
            { HumanoidPose.setRestBench(pose, 6.2f, 0.5f) }
        )
        for (applyPose in checks) {
            applyPose()
            assertTrue(
                "All pose angles must remain finite",
                pose.pelvisOffsetY.isFinite() &&
                    pose.torsoPitchDeg.isFinite() &&
                    pose.headYawDeg.isFinite() &&
                    pose.leftLegPitchDeg.isFinite() &&
                    pose.rightLegPitchDeg.isFinite() &&
                    pose.leftArmPitchDeg.isFinite() &&
                    pose.rightArmPitchDeg.isFinite()
            )
        }

        // Verify TpsController backward walk, commander inspection & zero-slide against solid wall
        val ctrl = TpsController()
        val vehMgr = DrivableVehicleManager()
        val npcMgr = NpcSoldierManager()

        // 1. Commander inspection animation
        ctrl.triggerCommanderInspect()
        repeat(6) { i ->
            ctrl.update(0.05f, i * 0.05f, emptyList(), emptyList(), emptyList(), emptyList(), vehMgr, npcMgr, null)
        }
        assertEquals(PlayerAnimState.COMMANDER_INSPECT, ctrl.animState)

        // 2. Smooth backward stepping animation (gentle back stick)
        ctrl.setJoystickInput(0f, -0.45f)
        repeat(15) { i ->
            ctrl.update(0.05f, 1.0f + i * 0.05f, emptyList(), emptyList(), emptyList(), emptyList(), vehMgr, npcMgr, null)
        }
        assertEquals(PlayerAnimState.WALK_BACKWARD, ctrl.animState)

        // 3. Zero foot sliding when blocked by a solid wall
        val wall = AABB(ctrl.playerX - 3f, 0f, ctrl.playerZ - 1.2f, ctrl.playerX + 3f, 4f, ctrl.playerZ - 0.52f)
        ctrl.setJoystickInput(0f, 1.0f) // Push forward into wall along -Z (yaw=180)
        // Settle against wall first
        repeat(10) { i ->
            ctrl.update(0.05f, 3.0f + i * 0.05f, listOf(wall), emptyList(), emptyList(), emptyList(), vehMgr, npcMgr, null)
        }
        val phaseAtWall = ctrl.walkCyclePhase
        repeat(10) { i ->
            ctrl.update(0.05f, 4.0f + i * 0.05f, listOf(wall), emptyList(), emptyList(), emptyList(), vehMgr, npcMgr, null)
        }
        assertTrue(
            "Stride phase must NOT keep skating when blocked against a solid wall (delta=${abs(ctrl.walkCyclePhase - phaseAtWall)})",
            abs(ctrl.walkCyclePhase - phaseAtWall) < 0.05f
        )

        // 4. Verify English & Arabic translations cover new animation states cleanly
        val en = LocalizedStrings.forLanguage(AppLanguage.ENGLISH)
        val ar = LocalizedStrings.forLanguage(AppLanguage.ARABIC)
        assertTrue(en.translateAnimState(PlayerAnimState.WALK_BACKWARD).isNotBlank())
        assertTrue(ar.translateAnimState(PlayerAnimState.WALK_BACKWARD).isNotBlank())
        assertTrue(en.translateAnimState(PlayerAnimState.COMMANDER_INSPECT).isNotBlank())
        assertTrue(ar.translateAnimState(PlayerAnimState.COMMANDER_INSPECT).isNotBlank())
    }
}
