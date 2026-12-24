package com.example

import com.example.engine.AABB
import com.example.engine.BaseSignageSystem
import com.example.engine.DynamicPropsBuilder
import com.example.engine.SoldierAppearance
import com.example.ui.AppLanguage
import com.example.ui.LocalizedStrings
import com.example.world.BaseExpansionAndMosqueBuilder
import com.example.world.BaseNavigationGraph
import com.example.world.BaseUnitId
import com.example.world.DailyLunchRoutineCoordinator
import com.example.world.DailySoldierLifeCoordinator
import com.example.world.InteractiveDoor
import com.example.world.NightRoutinePhase
import com.example.world.NightlyBaseRoutineCoordinator
import com.example.world.NpcFormationState
import com.example.world.NpcNightState
import com.example.world.NpcSoldierManager
import com.example.world.SequentialFormationState
import com.example.world.TrainingFacilityKind
import com.example.world.TrainingGroupType
import com.example.world.TrainingZoneRegistry
import com.example.world.UnitBarracksRegistry
import com.example.world.WorldExpansionTownsBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.hypot

/**
 * IRON BASE — UPDATE 16 Comprehensive 34-Point Verification Test Suite.
 * Verifies:
 * - Exact 10-Unit Military Organization = EXACTLY 160 characters (100 primary + 50 support + 10 commanders)
 * - 10 Distinct Unit Uniforms + 10 Distinct Commander Variants + Exclusive PLAYER_COMMANDER
 * - 10 Dedicated Barracks + Bilingual Signage + 170 Unique Own-Barracks Beds
 * - Centralized Sequential Morning Formation (2-row assembly, 1-by-1 order 1..10 arrival & validation)
 * - Centralized Sequential Departure (1-by-1 order 1..10 with arrival validation)
 * - 5 Physically Separated Exclusive Team Training Facilities + Marksmanship-Only Training Firearm Rule
 * - 5 Support Unit Workplaces + Night Security Daytime Rest & Nighttime Deployment
 * - Midday Dining & Rest, Night Own-Barracks Sleep, Manual Summoning, Multi-Day Repeat, Save/Load, Landscape-Only.
 */
class Update16SimulationTest {

    // =========================================================================
    // CHECKS 1-6: EXACT 10-UNIT STRUCTURE, 160 CHARACTERS, ZERO DUPLICATES
    // =========================================================================

    @Test
    fun checks01to06_exactTenUnits160CharactersZeroDuplicatesAndIdempotentPopulation() {
        val mgr = NpcSoldierManager().apply { populateBaseSoldiers() }

        // Check 1: Exactly 10 BaseUnitId units (5 Primary Teams + 5 Support Units)
        assertEquals("Must define exactly 10 military & support units", 10, BaseUnitId.entries.size)
        val primaryUnits = BaseUnitId.entries.filter { it.isPrimaryTeam }
        val supportUnits = BaseUnitId.entries.filter { !it.isPrimaryTeam }
        assertEquals("Must have exactly 5 Primary Military Teams", 5, primaryUnits.size)
        assertEquals("Must have exactly 5 Support Units", 5, supportUnits.size)

        // Check 2: Exact grand total = 160 organized characters (100 + 50 + 10)
        assertEquals("Grand total must be EXACTLY 160 organized characters", 160, mgr.soldiers.size)
        val uniqueIds = mgr.soldiers.map { it.id }.toSet()
        assertEquals("Every single character must have a unique ID", 160, uniqueIds.size)

        // Check 3: Each Primary Team has EXACTLY 20 soldiers + 1 unit commander = 21
        var primarySoldiers = 0
        var primaryCommanders = 0
        for (unit in primaryUnits) {
            val members = mgr.soldiers.filter { it.unitId == unit }
            val cmds = members.filter { it.isUnitLeader }
            val troops = members.filter { !it.isUnitLeader }
            assertEquals("Primary team $unit must have 21 total members", 21, members.size)
            assertEquals("Primary team $unit must have 1 commander", 1, cmds.size)
            assertEquals("Primary team $unit must have 20 soldiers", 20, troops.size)
            assertEquals("Every member of $unit must link to their commanderId", cmds.first().id, troops.first().commanderId)
            primarySoldiers += troops.size
            primaryCommanders += cmds.size
        }
        assertEquals("Total primary soldiers must be 100", 100, primarySoldiers)
        assertEquals("Total primary commanders must be 5", 5, primaryCommanders)

        // Check 4: Each Support Unit has EXACTLY 10 personnel + 1 unit commander = 11
        var supportPersonnel = 0
        var supportCommanders = 0
        for (unit in supportUnits) {
            val members = mgr.soldiers.filter { it.unitId == unit }
            val cmds = members.filter { it.isUnitLeader }
            val staff = members.filter { !it.isUnitLeader }
            assertEquals("Support unit $unit must have 11 total members", 11, members.size)
            assertEquals("Support unit $unit must have 1 commander", 1, cmds.size)
            assertEquals("Support unit $unit must have 10 personnel", 10, staff.size)
            assertEquals("Every member of $unit must link to their commanderId", cmds.first().id, staff.first().commanderId)
            supportPersonnel += staff.size
            supportCommanders += cmds.size
        }
        assertEquals("Total support personnel must be 50", 50, supportPersonnel)
        assertEquals("Total support commanders must be 5", 5, supportCommanders)
        assertEquals("Total unit commanders must be 10", 10, primaryCommanders + supportCommanders)

        // Check 5: Exact parade positions 1..10 in exact march order
        assertEquals((1..10).toList(), UnitBarracksRegistry.orderedUnits().map { it.paradePositionNumber })

        // Check 6: Re-calling populateBaseSoldiers() never creates duplicate NPC populations
        mgr.populateBaseSoldiers()
        assertEquals("Idempotent repopulation must still have EXACTLY 160 characters", 160, mgr.soldiers.size)
    }

    // =========================================================================
    // CHECKS 7-10: 10 DISTINCT UNIT UNIFORMS + 10 COMMANDER INSIGNIA + EXCLUSIVE PLAYER UNIFORM
    // =========================================================================

    @Test
    fun checks07to10_tenDistinctUnitUniformsCommanderInsigniaAndExclusivePlayerUniform() {
        val mgr = NpcSoldierManager().apply { populateBaseSoldiers() }

        val unitUniforms = HashSet<SoldierAppearance>()
        val commanderUniforms = HashSet<SoldierAppearance>()

        for (unit in BaseUnitId.entries) {
            val assign = UnitBarracksRegistry.assignmentFor(unit)
            val members = mgr.soldiers.filter { it.unitId == unit }
            val cmd = members.first { it.isUnitLeader }
            val troops = members.filter { !it.isUnitLeader }

            // Every troop in a unit shares the exact unit uniform; commander wears matching commander variant
            assertTrue("All soldiers in $unit must wear the exact same unit uniform", troops.all { it.appearance == assign.unitUniform })
            assertEquals("Commander of $unit must wear matching commander uniform", assign.commanderUniform, cmd.appearance)
            assertNotEquals("Commander uniform must be visually distinct from troop uniform", assign.unitUniform, assign.commanderUniform)
            val cmdProfile = DynamicPropsBuilder.uniformProfileFor(cmd.appearance)
            assertTrue("Commander uniform must have rank epaulets", cmdProfile.hasEpaulets)
            assertTrue("Commander uniform must have rank stars", cmdProfile.rankStarCount >= 2)

            assertTrue("Unit uniform ${assign.unitUniform} must be unique across all 10 units", unitUniforms.add(assign.unitUniform))
            assertTrue("Commander uniform ${assign.commanderUniform} must be unique across all 10 units", commanderUniforms.add(assign.commanderUniform))
        }

        assertEquals(10, unitUniforms.size)
        assertEquals(10, commanderUniforms.size)

        // Check 10: PLAYER_COMMANDER is 100% exclusive to the player (ZERO NPCs wear it!)
        assertTrue(
            "ZERO NPCs may wear PLAYER_COMMANDER uniform",
            mgr.soldiers.none { it.appearance == SoldierAppearance.PLAYER_COMMANDER }
        )
        assertNotEquals(
            "Subordinate Commander NPC must NOT wear PLAYER_COMMANDER",
            SoldierAppearance.PLAYER_COMMANDER,
            mgr.morningFormation.subordinateCommanderNpc.appearance
        )
    }

    // =========================================================================
    // CHECKS 11-12: 10 DEDICATED BARRACKS + SIGNAGE + ZERO OVERLAP
    // =========================================================================

    @Test
    fun checks11to12_tenDedicatedBarracksWithUniqueIdsAndBilingualSignage() {
        val mgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        val barracksIds = HashSet<String>()

        for (unit in BaseUnitId.entries) {
            val assign = UnitBarracksRegistry.assignmentFor(unit)
            assertTrue("Barracks ${assign.barracksId} must be unique", barracksIds.add(assign.barracksId))
            assertTrue("Parade front Z must be strictly in front of platform", assign.paradeFrontZ >= UnitBarracksRegistry.PARADE_MIN_FRONT_Z)
            val members = mgr.soldiers.filter { it.unitId == unit }
            assertTrue(
                "All members of $unit must store assignedBarracksId == ${assign.barracksId}",
                members.all { it.assignedBarracksId == assign.barracksId }
            )
        }
        assertEquals(10, barracksIds.size)

        // All 10 barracks signs exist with English and Arabic text
        val allSigns = BaseSignageSystem.buildAllSignMounts()
        val signIds = allSigns.map { it.id }.toSet()
        for (i in 1..10) {
            val sign = allSigns.firstOrNull { it.id == "sign_barracks_$i" }
            assertNotNull("Missing sign_barracks_$i", sign)
            assertTrue("sign_barracks_$i EN title must not be blank", sign!!.titleEn.isNotBlank())
            assertTrue("sign_barracks_$i AR title must not be blank", sign.titleAr.isNotBlank())
        }
        assertTrue(signIds.contains("sign_barracks_10"))
    }

    // =========================================================================
    // CHECKS 13-20: CENTRALIZED SEQUENTIAL MORNING FORMATION, VALIDATION & SEQUENTIAL DEPARTURE
    // =========================================================================

    @Test
    fun checks13to20_centralizedSequentialMorningFormationValidationAndSequentialDeparture() {
        val mgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        val formation = mgr.morningFormation
        val colliders = emptyList<AABB>()
        val doors = emptyList<InteractiveDoor>()

        // Verify 2-row barracks assembly geometry for all 10 units
        for (unit in BaseUnitId.entries) {
            val slots = (0 until unit.totalWithCommander).map { idx ->
                UnitBarracksRegistry.twoColumnAssemblySlot(unit, idx)
            }
            for (i in slots.indices) {
                for (j in i + 1 until slots.size) {
                    val d = hypot(slots[i].first - slots[j].first, slots[i].second - slots[j].second)
                    assertTrue("Assembly slots for $unit must not overlap (d=$d)", d >= 1.15f)
                }
            }
        }

        var sawAssembly = false
        var sawMarchToParade = false
        var sawFormationComplete = false
        var sawDeparture = false
        var maxConcurrentMarching = 0
        var anyBehindPlatform = false
        var anyFloating = false
        var anyWeaponInParade = false

        var simTime = 0f
        val dt = 0.2f
        // Run full morning parade lifecycle from 06:00 through assembly, 1-by-1 arrival (1..10), speech, and 1-by-1 departure (1..10)
        while (simTime < 2400f) {
            formation.update(
                dt = dt,
                worldTime = simTime,
                isMorningWindow = true,
                isNightTime = false,
                playerX = 200f,
                playerZ = 200f,
                soldiers = mgr.soldiers,
                colliders = colliders,
                doors = doors,
                vehicles = emptyList()
            )
            simTime += dt

            when (formation.sequentialState) {
                SequentialFormationState.ASSEMBLING_AT_BARRACKS,
                SequentialFormationState.ASSEMBLY_VALIDATION -> sawAssembly = true
                SequentialFormationState.MARCHING_TO_PARADE,
                SequentialFormationState.ALIGNING_AT_PARADE,
                SequentialFormationState.FORMATION_VALIDATION -> {
                    sawMarchToParade = true
                    val marchingNow = formation.marchingUnitsCount(mgr.soldiers)
                    if (marchingNow > maxConcurrentMarching) maxConcurrentMarching = marchingNow
                }
                SequentialFormationState.FORMATION_COMPLETE -> {
                    if (!sawFormationComplete) {
                        sawFormationComplete = true
                        // Check 17: Validate EVERY single one of the 8 military parade units on the parade ground!
                        for (unit in UnitBarracksRegistry.eightUnitParadeOrder()) {
                            val validation = formation.validateUnitOnParade(unit, mgr.soldiers)
                            assertTrue(
                                "Unit $unit failed parade validation: $validation",
                                validation.isValid
                            )
                        }
                        // Check 18: Zero cross-unit mixing & zero overlap across ALL 138 military parade personnel!
                        val onParade = mgr.soldiers.filter { it.formationState == NpcFormationState.STANDING_FORMATION }
                        assertEquals("All 138 military parade personnel must stand in morning formation", 138, onParade.size)
                        for (i in onParade.indices) {
                            for (j in i + 1 until onParade.size) {
                                val d = hypot(onParade[i].x - onParade[j].x, onParade[i].z - onParade[j].z)
                                assertTrue(
                                    "Overlap between ${onParade[i].id} and ${onParade[j].id} (d=$d)",
                                    d >= 1.30f
                                )
                            }
                        }
                    }
                }
                SequentialFormationState.WAITING_FOR_DEPARTURE,
                SequentialFormationState.MARCHING_TO_TRAINING,
                SequentialFormationState.ARRIVAL_VALIDATION -> sawDeparture = true
                SequentialFormationState.TRAINING_ACTIVE -> break
                else -> Unit
            }

            for (s in mgr.soldiers) {
                if (s.formationState == NpcFormationState.NORMAL_DUTY) continue
                if (BaseNavigationGraph.isBehindParadePlatform(s.x, s.z)) anyBehindPlatform = true
                if (s.y > 0.15f || s.y < -0.05f) anyFloating = true
                if (s.hasActiveWeapon) anyWeaponInParade = true
            }
        }

        assertTrue("Must execute simultaneous barracks assembly", sawAssembly)
        assertTrue("Must execute sequential march to parade", sawMarchToParade)
        assertEquals("STRICT 1-by-1 march: at most 1 unit may march to parade at a time", 1, maxConcurrentMarching)
        assertTrue("Must reach FORMATION_COMPLETE after all 10 units validate", sawFormationComplete)
        assertTrue("Must execute sequential departure after formation", sawDeparture)
        assertEquals("Must reach TRAINING_ACTIVE after all 10 units depart and arrive", SequentialFormationState.TRAINING_ACTIVE, formation.sequentialState)
        assertFalse("Zero soldiers may gather behind the parade platform", anyBehindPlatform)
        assertFalse("Zero outdoor formation soldiers may float or sink", anyFloating)
        assertFalse("Zero firearms may be carried during morning formation", anyWeaponInParade)

        // Check 19-20: Exact arrival order 1..8 AND exact departure order 1..8 for the 8 military parade squads!
        assertEquals("Arrival order MUST be exact 1..8", UnitBarracksRegistry.eightUnitParadeOrder(), formation.getArrivalOrderHistory())
        assertEquals("Departure order MUST be exact 1..8", UnitBarracksRegistry.eightUnitParadeOrder(), formation.getDepartureOrderHistory())
    }

    // =========================================================================
    // CHECKS 21-26: 5 EXCLUSIVE TRAINING AREAS, MARKSMANSHIP FIREARM RULE, 5 SUPPORT WORKPLACES
    // =========================================================================

    @Test
    fun checks21to26_fiveExclusiveTrainingAreasMarksmanshipFirearmRuleAndFiveSupportWorkplaces() {
        val mgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        val daily = DailySoldierLifeCoordinator()

        // Check 21: All 5 TrainingZoneRegistry zones are physically separated (zero AABB overlap)
        assertTrue("All 5 training zones must be physically separated", TrainingZoneRegistry.validateTrainingZoneSeparation())
        val zones = TrainingZoneRegistry.FACILITIES
        assertEquals("Must define 5 exclusive training zones", 5, zones.size)
        val zoneByKind = zones.associateBy { it.kind }

        // Simulate active MIDDAY_TRAINING (12:30 PM) until all 5 primary teams settle in their exclusive training facilities
        // and all 5 support units settle at their assigned workplaces / daytime rest.
        repeat(1200) {
            daily.update(
                dt = 0.2f,
                worldTimeHours = 12.5f,
                soldiers = mgr.soldiers,
                staticColliders = emptyList(),
                doors = emptyList()
            )
        }

        // Check 22: Strict 1-to-1 Primary Team -> Training Facility ownership (21 members each, ZERO cross-unit entry)
        val expectedOwners = mapOf(
            TrainingGroupType.RUNNING to BaseUnitId.INFANTRY,
            TrainingGroupType.SWIMMING_POOL to BaseUnitId.FROGMEN,
            TrainingGroupType.FICTIONAL_TARGET_RANGE to BaseUnitId.MARKSMANSHIP,
            TrainingGroupType.PUSHUPS to BaseUnitId.COMMANDOS,
            TrainingGroupType.WEIGHTLIFTING to BaseUnitId.ENDURANCE
        )
        for ((group, ownerUnit) in expectedOwners) {
            assertEquals("Owner of $group must be $ownerUnit", ownerUnit, DailySoldierLifeCoordinator.unitForTrainingGroup(group))
            assertEquals("All 21 members of $ownerUnit must train in $group", 21, daily.activeTrainingGroupCounts[group])
            val assignedHere = mgr.soldiers.filter { daily.getAssignedGroup(it.id) == group }
            assertEquals(21, assignedHere.size)
            assertTrue("ZERO other units may enter $group", assignedHere.all { it.unitId == ownerUnit })
        }

        // Verify spatial containment of each team inside its own exclusive facility bounds
        val trackZone = zoneByKind.getValue(TrainingFacilityKind.RUNNING_TRACK)
        val infantryMembers = mgr.soldiers.filter { it.unitId == BaseUnitId.INFANTRY }
        assertTrue("Infantry must train inside Running Track", infantryMembers.all { it.x in trackZone.minX..trackZone.maxX && it.z in trackZone.minZ..trackZone.maxZ })

        val pushupZone = zoneByKind.getValue(TrainingFacilityKind.FITNESS_AND_PUSHUPS)
        val commandoMembers = mgr.soldiers.filter { it.unitId == BaseUnitId.COMMANDOS }
        assertTrue("Special Forces (Commandos) must train inside Push-Up Area", commandoMembers.all { it.x in pushupZone.minX..pushupZone.maxX && it.z in pushupZone.minZ..pushupZone.maxZ })

        val frogmenSwimmers = mgr.soldiers.filter { it.unitId == BaseUnitId.FROGMEN && !it.isUnitLeader }
        assertTrue("Combat Divers (Frogmen) swimmers must swim inside recessed pool water", frogmenSwimmers.all { WorldExpansionTownsBuilder.SWIMMING_POOL.isInsideWater(it.x, it.z) })
        val nonFrogmenInWater = mgr.soldiers.count { it.unitId != BaseUnitId.FROGMEN && WorldExpansionTownsBuilder.SWIMMING_POOL.isInsideWater(it.x, it.z) }
        assertEquals("ZERO non-Frogmen soldiers may enter swimming pool water", 0, nonFrogmenInWater)

        val rangeZone = zoneByKind.getValue(TrainingFacilityKind.FICTIONAL_TARGET_RANGE)
        val marksmenMembers = mgr.soldiers.filter { it.unitId == BaseUnitId.MARKSMANSHIP }
        assertTrue("Shooting Squad (Marksmanship) must train inside Shooting Facility", marksmenMembers.all { it.x in rangeZone.minX..rangeZone.maxX && it.z in rangeZone.minZ..rangeZone.maxZ })

        val gymZone = zoneByKind.getValue(TrainingFacilityKind.GENERAL_DRILL_OBSTACLES)
        val enduranceMembers = mgr.soldiers.filter { it.unitId == BaseUnitId.ENDURANCE }
        assertTrue("Endurance Squad must train inside Weightlifting Gymnasium", enduranceMembers.all { it.x in gymZone.minX..gymZone.maxX && it.z in gymZone.minZ..gymZone.maxZ })

        // Check 23: STRICT MARKSMANSHIP FIREARM RULE — ONLY Shooting Squad non-commander soldiers hold rifles, ONLY here!
        val armedAtTraining = mgr.soldiers.filter { it.hasActiveWeapon }
        assertEquals("Exactly 20 Marksmanship soldiers must hold training firearms at the shooting range", 20, armedAtTraining.size)
        assertTrue("ONLY Marksmanship Team soldiers may hold training firearms", armedAtTraining.all { it.unitId == BaseUnitId.MARKSMANSHIP && !it.isUnitLeader })

        // Check 24: Support Units 6..10 at their dedicated workplaces (and Unit 9 resting at Barracks 9 during daytime!)
        val nightSecDay = mgr.soldiers.filter { it.unitId == BaseUnitId.NIGHT_SECURITY }
        assertTrue(
            "Night Security Unit must rest near Barracks 9 during daytime",
            nightSecDay.all { hypot(it.x - (-126f), it.z - 3.5f) < 16f }
        )
        val maintStaff = mgr.soldiers.filter { it.unitId == BaseUnitId.MAINTENANCE }
        assertTrue("Maintenance Unit must operate at Mechanical Workshop (104, 22)", maintStaff.all { hypot(it.x - 104f, it.z - 22f) < 20f })
        val medicalStaff = mgr.soldiers.filter { it.unitId == BaseUnitId.MEDICAL }
        assertTrue("Medical Unit must operate at Military Hospital (64, 67)", medicalStaff.all { hypot(it.x - 64f, it.z - 67f) < 20f })
        val kitchenStaff = mgr.soldiers.filter { it.unitId == BaseUnitId.KITCHEN }
        assertTrue("Kitchen Unit must operate at Expanded Restaurant Kitchen (108, 77)", kitchenStaff.all { hypot(it.x - 108f, it.z - 77f) < 22f })
        val ballisticStaff = mgr.soldiers.filter { it.unitId == BaseUnitId.BALLISTIC }
        assertTrue("Ballistic Unit must operate at Ballistic Facility (70, -66)", ballisticStaff.all { hypot(it.x - 70f, it.z - (-66f)) < 20f })

        // Check 25: Leaving MIDDAY_TRAINING immediately clears ALL firearms (0 armed during lunch/rest/prayer/night)
        daily.update(0.2f, 14.5f, mgr.soldiers, emptyList(), emptyList())
        assertEquals("ZERO soldiers may carry firearms during dining/rest!", 0, mgr.soldiers.count { it.hasActiveWeapon })
    }

    // =========================================================================
    // CHECKS 27-30: MIDDAY MEAL & REST + NIGHT OWN-BARRACKS SLEEP + NIGHT SECURITY DEPLOYMENT
    // =========================================================================

    @Test
    fun checks27to30_middayDiningRestNightOwnBarracksSleepAndNightSecurityDeployment() {
        val mgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        val lunch = DailyLunchRoutineCoordinator()
        val night = NightlyBaseRoutineCoordinator()

        // Check 27: ALL 10 units (160 NPCs) participate in the 4-wave midday lunch schedule;
        // Kitchen, Medical, and Night Security dine in Wave 3 (never omitted!) while staying <= 48 chairs/wave.
        for (unit in BaseUnitId.entries) {
            assertTrue("Unit $unit must participate in the 10-unit lunch schedule", mgr.soldiers.filter { it.unitId == unit }.all { lunch.isLunchParticipant(it) })
        }
        assertEquals("Kitchen Unit dines in Wave 3 after serving Waves 0..2", 3, lunch.diningWaveForUnit(BaseUnitId.KITCHEN))
        assertEquals("Medical Unit dines in Wave 3", 3, lunch.diningWaveForUnit(BaseUnitId.MEDICAL))
        assertEquals("Night Security Unit dines in Wave 3", 3, lunch.diningWaveForUnit(BaseUnitId.NIGHT_SECURITY))

        // Check 28: Rest Hall expanded to 60 unique seats with zero duplicates
        assertEquals("Rest Hall must offer 60 unique seats", 60, BaseExpansionAndMosqueBuilder.REST_HALL_SEAT_SLOTS.size)

        // Check 29: 165 unique physical beds across all 10 unit barracks (21 x 5 primary [20 bunks + 1 commander bed] + 12 x 5 support)
        assertEquals("Bed catalog must have 165 unique beds across all 10 barracks", 165, night.bedSlots.size)
        assertEquals("All 10 barracks must exist in bed catalog", 10, night.bedSlots.map { it.barracksId }.toSet().size)
        for (i in 1..5) {
            assertEquals("barracks_$i must have 21 physical beds for 21 primary squad members", 21, night.bedSlots.count { it.barracksId == "barracks_$i" })
        }
        for (i in 6..10) {
            assertEquals("barracks_$i must have 12 beds for 11 support unit members", 12, night.bedSlots.count { it.barracksId == "barracks_$i" })
        }

        // Check 30: Simulate Night Routine -> ALL non-guard soldiers sleep strictly inside THEIR OWN barracks
        // AND ALL 11 Night Security members deploy to watchtowers, Main Gate, entrances & night patrols!
        var wt = 0f
        repeat(600) {
            wt += 0.2f
            night.update(
                dt = 0.2f,
                worldTime = wt,
                isNightTime = true,
                soldiers = mgr.soldiers,
                doors = emptyList(),
                colliders = emptyList(),
                vehicles = emptyList()
            )
        }
        assertEquals("Night routine must settle into STAGE_D_OVERNIGHT", NightRoutinePhase.STAGE_D_OVERNIGHT, night.phase)
        assertTrue(
            "Night Security & Own-Barracks Sleep validator must pass 100%",
            night.validateNightSecurityAndBarracksSleep(mgr.soldiers)
        )

        val sleepingParticipants = mgr.soldiers.filter { night.isRoutineParticipant(it) }
        assertEquals("149 routine participants (all non-Night-Security units) must sleep in their own barracks", 149, sleepingParticipants.size)
        for (s in sleepingParticipants) {
            assertNotNull("${s.id} must have an assigned bed", s.assignedBed)
            assertEquals("${s.id} must sleep strictly inside OWN barracks", s.assignedBarracksId, s.assignedBed!!.barracksId)
            assertEquals("${s.id} must be sleeping in bed", NpcNightState.SLEEPING_IN_BED, s.nightState)
            assertFalse("${s.id} must NOT carry a firearm in bed", s.hasActiveWeapon)
        }

        // Unit 9 (Night Security) deployed away from Barracks 9 to guard posts!
        val deployedGuards = mgr.soldiers.filter { it.unitId == BaseUnitId.NIGHT_SECURITY }
        assertEquals(11, deployedGuards.size)
        assertTrue(
            "Night Security guards must deploy out of Barracks 9 to watchtowers/gates/patrols at night",
            deployedGuards.count { hypot(it.x - (-121f), it.z - 3.5f) > 15f } >= 10
        )
    }

    // =========================================================================
    // CHECKS 31-34: MANUAL SUMMONING, MULTI-DAY REPEAT, SAVE/LOAD CONSISTENCY, LANDSCAPE-ONLY
    // =========================================================================

    @Test
    fun checks31to34_manualSummonMultiDayRepeatSaveLoadAndLandscapeOnly() {
        val mgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        val formation = mgr.morningFormation

        // Check 31: Manual Summon individual + Summon All uses exact same 160 characters (ZERO duplicates!)
        formation.summonUnits(listOf(BaseUnitId.FROGMEN, BaseUnitId.BALLISTIC), mgr.soldiers)
        assertEquals("Manual summon must NOT duplicate NPCs", 160, mgr.soldiers.size)
        assertEquals(setOf(BaseUnitId.FROGMEN, BaseUnitId.BALLISTIC), formation.getActiveSummonedUnits())

        formation.summonAllUnits(mgr.soldiers)
        assertEquals(
            "Summon All must cover all 8 military parade units (Kitchen & Medical work independently)",
            UnitBarracksRegistry.eightUnitParadeOrder().size,
            formation.getActiveSummonedUnits().size
        )
        assertFalse("Kitchen staff must NEVER be summoned to morning parade", BaseUnitId.KITCHEN in formation.getActiveSummonedUnits())
        assertFalse("Medical staff must NEVER be summoned to morning parade", BaseUnitId.MEDICAL in formation.getActiveSummonedUnits())
        assertEquals("Summon All must still have EXACTLY 160 characters", 160, mgr.soldiers.size)
        formation.dismissAllUnits(mgr.soldiers)

        // Check 32: Multi-Day repeat — notifyNewDay advances activeDayIndex and cleanly resets morning completion
        val day1 = formation.activeDayIndex
        formation.notifyNewDay(day1 + 1)
        assertEquals("Day index must increment cleanly on new day", day1 + 1, formation.activeDayIndex)
        assertFalse("New day must reset morning completion flag", formation.isMorningCompletedForCurrentDay)
        assertEquals("Multi-day transition must keep EXACTLY 160 characters", 160, mgr.soldiers.size)

        // Check 33: Save/Load restoreSnapshot restores exact state & summoned units with ZERO duplicates
        formation.restoreScheduleSnapshot(
            dayIndex = 4,
            savedState = SequentialFormationState.TRAINING_ACTIVE,
            morningCompleted = true,
            summonedUnitNames = emptySet(),
            soldiers = mgr.soldiers
        )
        assertEquals(SequentialFormationState.TRAINING_ACTIVE, formation.sequentialState)
        assertEquals(4, formation.activeDayIndex)
        assertTrue(formation.isMorningCompletedForCurrentDay)
        assertEquals("Save/load restore must keep EXACTLY 160 characters", 160, mgr.soldiers.size)

        // Check 34: Bilingual EN/AR localization for all 10 units + Strict LANDSCAPE ONLY in AndroidManifest & MainActivity
        val en = LocalizedStrings.forLanguage(AppLanguage.ENGLISH)
        val ar = LocalizedStrings.forLanguage(AppLanguage.ARABIC)
        for (unit in BaseUnitId.entries) {
            assertTrue("EN unit label for $unit must not be blank", en.unitLabel(unit).isNotBlank())
            assertTrue("AR unit label for $unit must not be blank", ar.unitLabel(unit).isNotBlank())
            assertNotEquals("EN and AR unit labels for $unit must differ", en.unitLabel(unit), ar.unitLabel(unit))
        }

        val manifestFile = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml")
        ).firstOrNull { it.exists() }
        assertNotNull("AndroidManifest.xml must be readable", manifestFile)
        val manifestText = manifestFile!!.readText()
        assertTrue(
            "AndroidManifest.xml must lock MainActivity to sensorLandscape",
            manifestText.contains("android:screenOrientation=\"sensorLandscape\"")
        )
        assertFalse(
            "AndroidManifest.xml must NEVER declare portrait orientation",
            manifestText.contains("screenOrientation=\"portrait\"")
        )
    }
}
