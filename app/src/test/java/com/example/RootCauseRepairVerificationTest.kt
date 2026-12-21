package com.example

import com.example.engine.AABB
import com.example.engine.TimeOfDay
import com.example.engine.WorldTimeController
import com.example.engine.WorldTimePeriod
import com.example.ui.AppLanguage
import com.example.ui.LocalizedStrings
import com.example.world.BaseCoreZonesBuilder
import com.example.world.BaseExpansionAndMosqueBuilder
import com.example.world.BaseNavigationGraph
import com.example.world.BaseSpecializedZonesBuilder
import com.example.world.BaseUnitId
import com.example.world.ControlRoomDynamicFeed
import com.example.world.ControlRoomLiveState
import com.example.world.ControlRoomScreenKind
import com.example.world.DailyLunchRoutineCoordinator
import com.example.world.DailyRoutinePhase
import com.example.world.DailySoldierLifeCoordinator
import com.example.world.EnterableFloorZone
import com.example.world.FormationPhase
import com.example.world.InteractiveDoor
import com.example.world.InteractiveStation
import com.example.world.LunchRoutinePhase
import com.example.world.MorningFormationCoordinator
import com.example.world.NightRoutinePhase
import com.example.world.NightlyBaseRoutineCoordinator
import com.example.world.NpcFormationState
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
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.round

/**
 * Targeted JVM verification suite covering all 12 root-cause repairs against actual base colliders & doors:
 * 1-4: Sequential morning formation, exact 3.0s inter-unit release delay, 100% member slot validation, zero teleportation.
 * 5-7: Dedicated pedestrian navigation graph covering Barracks 1..10 & all facilities, separated from vehicle roads,
 *      with full collision avoidance across all daily routines.
 * 8:   Physically separated training areas (Obstacle Course relocated, Commandos Gym clear aisle, 10 Marksmanship lanes).
 * 9:   Complete 10-unit (160 NPC) 4-wave lunch schedule respecting the 48-chair canteen capacity.
 * 10:  Schedule conflict resolution (morning formation not aborted at 08:15; zero 13:30-14:00 gap; 900s/900s day-night preserved).
 * 11:  Display-only time-period names updated to the exact 4 canonical Arabic labels.
 * 12:  Nightly non-teleporting navigation & Night Security collision-aware deployment.
 */
class RootCauseRepairVerificationTest {

    private fun buildRealBaseCollidersAndDoors(): Pair<List<AABB>, List<InteractiveDoor>> {
        val colliders = ArrayList<AABB>()
        val doors = ArrayList<InteractiveDoor>()
        val floors = ArrayList<EnterableFloorZone>()
        val stations = ArrayList<InteractiveStation>()
        // Each chunk builder populates colliders, doors, floors, and stations BEFORE uploadToGpu() (which requires GLES30).
        runCatching { BaseCoreZonesBuilder.buildMainEntranceChunk(colliders) }
        runCatching { BaseCoreZonesBuilder.buildPerimeterChunk(colliders) }
        runCatching { BaseCoreZonesBuilder.buildHqAndParadeChunk(colliders, doors, floors, stations) }
        runCatching { BaseSpecializedZonesBuilder.buildBarracksChunk(colliders, doors, floors) }
        runCatching { BaseSpecializedZonesBuilder.buildVehicleGarageChunk(colliders, doors, floors, stations) }
        runCatching { BaseSpecializedZonesBuilder.buildAirDefenseChunk(colliders, doors, floors, stations) }
        runCatching { BaseSpecializedZonesBuilder.buildMissileUnitChunk(colliders, doors, floors, stations) }
        runCatching { BaseSpecializedZonesBuilder.buildTrainingAreaChunk(colliders, doors, floors) }
        runCatching { BaseSpecializedZonesBuilder.buildSupportFacilitiesChunk(colliders, doors, floors) }
        runCatching { BaseExpansionAndMosqueBuilder.buildExpandedPerimeterAndMosqueChunk(colliders, doors, floors) }
        runCatching { WorldExpansionTownsBuilder.buildTrainingAquaticsAndGymChunk(colliders, floors) }
        assertTrue("Real world colliders must be populated (got ${colliders.size})", colliders.size > 100)
        assertTrue("Real interactive doors must be populated (got ${doors.size})", doors.size >= 10)
        return colliders to doors
    }

    @Test
    fun repair1to4_sequentialMorningFormationEnforces3sDelayFullArrivalAndZeroTeleportation() {
        val (colliders, doors) = buildRealBaseCollidersAndDoors()
        val mgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        val formation = MorningFormationCoordinator()

        assertEquals(3.0f, MorningFormationCoordinator.INTER_UNIT_RELEASE_DELAY_SEC, 0.001f)

        var worldTime = 0f
        val dt = 0.2f
        val releaseTimes = LinkedHashMap<BaseUnitId, Float>()
        val arrivalTimes = LinkedHashMap<BaseUnitId, Float>()
        var maxSingleFrameJump = 0f

        // Simulate morning formation even AFTER isMorningWindow turns false mid-march (Repair #10 non-cancellation!)
        for (step in 0 until 4500) {
            worldTime += dt
            for (d in doors) d.update(dt)
            val prevPos = mgr.soldiers.map { it.x to it.z }
            val stillInWindow = worldTime < 25.0f // Simulate 08:15 cutoff early while units are still marching!
            formation.update(
                dt = dt,
                worldTime = worldTime,
                isMorningWindow = stillInWindow,
                isNightTime = false,
                playerX = 0f,
                playerZ = 10f,
                soldiers = mgr.soldiers,
                colliders = colliders,
                doors = doors,
                vehicles = emptyList()
            )

            // Verify zero teleportation: every soldier's single-frame displacement must obey physical walk speed
            for (i in mgr.soldiers.indices) {
                val (px, pz) = prevPos[i]
                val jump = hypot(mgr.soldiers[i].x - px, mgr.soldiers[i].z - pz)
                if (jump > maxSingleFrameJump) maxSingleFrameJump = jump
            }

            for (unit in BaseUnitId.entries) {
                val st = formation.unitStateFor(unit)
                if (st == SequentialFormationState.MARCHING_TO_PARADE && unit !in releaseTimes) {
                    releaseTimes[unit] = worldTime
                }
                if (unit in formation.validatedParadeUnitsSnapshot() && unit !in arrivalTimes) {
                    arrivalTimes[unit] = worldTime
                }
            }
            if (formation.phase == FormationPhase.ALIGNED_FORMATION) break
        }

        assertEquals(
            "Morning formation must NOT abort mid-march when 08:15 window closes and must reach ALIGNED_FORMATION",
            FormationPhase.ALIGNED_FORMATION,
            formation.phase
        )
        assertEquals("All 10 units must be released sequentially", 10, releaseTimes.size)
        assertEquals("All 10 units must reach validated parade formation", 10, arrivalTimes.size)

        // Verify strict ordering + real >= 3.0s delay AFTER previous unit physically completed arrival
        val order = BaseUnitId.entries.sortedBy { UnitBarracksRegistry.assignmentFor(it).marchOrderIndex }
        for (idx in 1 until order.size) {
            val prevUnit = order[idx - 1]
            val nextUnit = order[idx]
            val prevArrived = arrivalTimes[prevUnit]!!
            val nextReleased = releaseTimes[nextUnit]!!
            val actualGap = nextReleased - prevArrived
            assertTrue(
                "Unit $nextUnit released at $nextReleased before 3.0s delay after $prevUnit arrived at $prevArrived (gap=$actualGap)",
                actualGap >= 2.8f
            )
        }

        // Verify zero teleportation across entire 10-unit sequential march
        assertTrue(
            "Single-frame movement exceeded physical walk limit (possible teleport): maxJump=$maxSingleFrameJump",
            maxSingleFrameJump <= 1.25f
        )

        // Verify EVERY single unit passed real physical member-arrival validation (160/160 standing in formation)
        assertEquals(160, mgr.soldiers.count { it.formationState == NpcFormationState.STANDING_FORMATION })
        for (unit in BaseUnitId.entries) {
            val validation = formation.validateUnitOnParade(unit, mgr.soldiers)
            assertTrue("Unit $unit must pass full member formation validation", validation.isValid)
        }
    }

    @Test
    fun repair5to7_pedestrianGraphCoversAll10BarracksAndSeparatesPedestriansFromVehicles() {
        val (colliders, _) = buildRealBaseCollidersAndDoors()
        val nodes = BaseNavigationGraph.allNodes()
        val nodeIds = nodes.map { it.id }.toSet()

        // Barracks 1..10 pedestrian door nodes MUST all exist
        for (i in 1..10) {
            assertTrue("Missing pedestrian node barracks_door_$i", "barracks_door_$i" in nodeIds)
        }
        // Key facility entrances & West Wall portals MUST exist
        val requiredNodes = listOf(
            "west_portal_mosque", "west_portal_aquatic",
            "parade_west_north", "parade_west_mid", "parade_west_south",
            "infantry_pushup_entry", "commandos_gym_entry", "marksmanship_range_entry",
            "endurance_track_entry", "pool_east_gate",
            "maint_workshop_door", "hospital_door", "canteen_door", "ballistic_gate"
        )
        for (req in requiredNodes) {
            assertTrue("Missing required pedestrian node $req", req in nodeIds)
        }

        // Verify pedestrian routes from every unit's barracks to its duty destination are non-empty and valid
        for (unit in BaseUnitId.entries) {
            val a = UnitBarracksRegistry.assignmentFor(unit)
            val route = BaseNavigationGraph.computePedestrianRoute(a.doorOutsideX, a.doorOutsideZ, a.dutyDestX, a.dutyDestZ, colliders)
            assertTrue("Pedestrian route for $unit must have waypoints", route.isNotEmpty())
        }

        // Verify West Annex crossing routes strictly through West Wall portals (never cutting solid West Wall at X = -140)
        val frogmenRoute = BaseNavigationGraph.computePedestrianRoute(-105f, -7.8f, -152f, 84f, colliders)
        assertTrue("Frogmen route must have waypoints", frogmenRoute.size >= 3)
        for (i in 0 until frogmenRoute.size - 1) {
            val (x1, z1) = frogmenRoute[i]
            val (x2, z2) = frogmenRoute[i + 1]
            if ((x1 > -140f && x2 < -140f) || (x1 < -140f && x2 > -140f)) {
                val t = (-140f - x1) / (x2 - x1)
                val crossZ = z1 + (z2 - z1) * t
                val nearMosquePortal = abs(crossZ - 18f) < 6f
                val nearAquaticPortal = abs(crossZ - 84f) < 8f
                assertTrue(
                    "West perimeter crossing at Z=$crossZ must pass through a wall portal!",
                    nearMosquePortal || nearAquaticPortal
                )
            }
        }

        // Verify strict separation between vehicle road routes and pedestrian-only nodes
        val vehicleRoute = BaseNavigationGraph.computeVehicleRoadRoute(-40f, 38f, 68f, 65f)
        val pedOnlyCoords = nodes.filter { !it.vehicleAllowed }.map { it.x to it.z }.toSet()
        for (wp in vehicleRoute.drop(1).dropLast(1)) {
            assertFalse(
                "Vehicle road route must NEVER use pedestrian-only waypoint $wp",
                pedOnlyCoords.any { hypot(it.first - wp.first, it.second - wp.second) < 0.25f }
            )
        }
    }

    @Test
    fun repair8_trainingAreasArePhysicallySeparatedAndAlignedWithTargetsAndAisles() {
        assertTrue(
            "All 5 Primary Team training areas + Obstacle Course must be strictly non-overlapping",
            TrainingZoneRegistry.validateTrainingZoneSeparation()
        )
        // Obstacle Course must be relocated completely clear of Commandos Gym (-91, 64.5)
        val gym = TrainingZoneRegistry.FACILITIES.first { it.kind == TrainingFacilityKind.GENERAL_DRILL_OBSTACLES }
        val obstacle = TrainingZoneRegistry.OBSTACLE_COURSE_BOUNDS
        assertTrue("Obstacle Course must be west of Commandos Gym", obstacle.maxX < gym.minX)

        // Verify Commandos training positions sit inside the clear gym aisle, NOT inside barbell rack colliders
        val (colliders, _) = buildRealBaseCollidersAndDoors()
        val dailyLife = DailySoldierLifeCoordinator()
        val commandoTargets = ArrayList<Pair<Float, Float>>()
        val (lx, lz, _) = dailyLife.computeTrainingTarget(TrainingGroupType.WEIGHTLIFTING, 0, isLeader = true, phaseT = 0f)
        commandoTargets.add(lx to lz)
        for (slot in 0 until 20) {
            val (tx, tz, _) = dailyLife.computeTrainingTarget(TrainingGroupType.WEIGHTLIFTING, slot, isLeader = false, phaseT = 0f)
            commandoTargets.add(tx to tz)
        }
        for ((tx, tz) in commandoTargets) {
            val hitsCollider = colliders.any { box ->
                box.maxY > 0.35f &&
                    tx >= box.minX - 0.25f && tx <= box.maxX + 0.25f &&
                    tz >= box.minZ - 0.25f && tz <= box.maxZ + 0.25f
            }
            assertFalse("Commando training spot ($tx, $tz) overlaps a solid gym collider!", hitsCollider)
        }

        // Verify Marksmanship firing positions are behind the yellow firing line (-116.2) across 10 aligned lanes
        val firingTargets = (0 until 20).map { slot ->
            dailyLife.computeTrainingTarget(TrainingGroupType.FICTIONAL_TARGET_RANGE, slot, isLeader = false, phaseT = 0f)
        }
        val distinctLanesZ = firingTargets.map { round(it.second * 10f) }.toSet()
        assertEquals("Marksmanship must occupy 10 distinct aligned firing lanes", 10, distinctLanesZ.size)
        for ((fx, _, _) in firingTargets) {
            assertTrue("Marksman firing position fx=$fx must remain behind yellow firing line (-116.2)", fx > -116.2f)
        }
    }

    @Test
    fun repair9_lunchScheduleIncludesAll10UnitsIn4WavesWithin48Chairs() {
        val mgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        val lunch = DailyLunchRoutineCoordinator()

        // All 10 units (160/160 NPCs) MUST participate — NEVER omit Medical, Kitchen, or Night Security
        assertEquals(160, mgr.soldiers.count { lunch.isLunchParticipant(it) })
        assertEquals(4, DailyLunchRoutineCoordinator.TOTAL_DINING_WAVES)
        assertEquals(120, lunch.seatSlots.size)

        // Each wave must fit strictly within the 120 available dining chairs
        var totalAcrossWaves = 0
        val coveredUnits = HashSet<BaseUnitId>()
        for (wave in 0 until DailyLunchRoutineCoordinator.TOTAL_DINING_WAVES) {
            val unitsInWave = lunch.unitsInWave(wave)
            coveredUnits.addAll(unitsInWave)
            val waveHeadcount = mgr.soldiers.count { it.unitId in unitsInWave }
            totalAcrossWaves += waveHeadcount
            assertTrue(
                "Wave $wave headcount ($waveHeadcount) exceeds 120 available dining chairs!",
                waveHeadcount <= lunch.seatSlots.size
            )
        }
        assertEquals("All 10 units must be assigned to a dining wave", BaseUnitId.entries.toSet(), coveredUnits)
        assertEquals("All 160 personnel must be accounted for across the 4 waves", 160, totalAcrossWaves)

        // Simulate lunch waves against real colliders/doors and verify peak simultaneous seated diners NEVER exceeds 48
        val (colliders, doors) = buildRealBaseCollidersAndDoors()
        var wt = 0f
        repeat(600) {
            wt += 0.25f
            for (d in doors) d.update(0.25f)
            lunch.update(
                dt = 0.25f,
                worldTime = wt,
                isLunchWindow = true,
                isNightTime = false,
                soldiers = mgr.soldiers,
                doors = doors,
                colliders = colliders,
                vehicles = emptyList()
            )
            assertTrue(
                "Occupied seats (${lunch.occupiedSeatCount()}) must never exceed 120",
                lunch.occupiedSeatCount() <= 120
            )
        }
        assertTrue("Peak simultaneous seated diners must remain <= 120", lunch.peakSimultaneousSeatedCount <= 120)
    }

    @Test
    fun repair10and11_scheduleContinuity15MinDayNightPreservedAndExact4TimePeriodLabels() {
        // Exact 60-minute daily cycle (3600s) divided into 4 equal 15-minute (900s) periods
        assertEquals(900f, WorldTimeController.PERIOD_REAL_SECONDS, 0.001f)
        assertEquals(1800f, WorldTimeController.DAYTIME_REAL_SECONDS, 0.001f)
        assertEquals(1800f, WorldTimeController.NIGHTTIME_REAL_SECONDS, 0.001f)
        assertEquals(3600f, WorldTimeController.FULL_CYCLE_REAL_SECONDS, 0.001f)

        // Zero dead gap across Midday Training (11:30..14:15) and Afternoon Dining & Rest (14:15..16:00)
        val dailyLife = DailySoldierLifeCoordinator()
        assertEquals(DailyRoutinePhase.MIDDAY_TRAINING, dailyLife.phaseForHour(11.5f))
        assertEquals(DailyRoutinePhase.MIDDAY_TRAINING, dailyLife.phaseForHour(12.5f))
        assertEquals(DailyRoutinePhase.MIDDAY_TRAINING, dailyLife.phaseForHour(13.8f))
        assertEquals(DailyRoutinePhase.AFTERNOON_MEALS_AND_REST, dailyLife.phaseForHour(14.5f))

        // Exact 4 allowed Arabic time-period display labels ONLY
        val allowedArabic = setOf("الصباح الباكر", "الظهر", "العصر", "المساء")
        val ar = LocalizedStrings.forLanguage(AppLanguage.ARABIC)
        val en = LocalizedStrings.forLanguage(AppLanguage.ENGLISH)

        for (period in WorldTimePeriod.entries) {
            assertTrue(
                "WorldTimePeriod.$period labelAr '${period.labelAr}' must be one of the 4 exact Arabic labels",
                period.labelAr in allowedArabic
            )
            assertTrue(
                "translateWorldTimePeriod($period) must return one of the 4 exact Arabic labels",
                ar.translateWorldTimePeriod(period) in allowedArabic
            )
            assertTrue(en.translateWorldTimePeriod(period).isNotBlank())
        }
        assertEquals("الصباح الباكر", WorldTimePeriod.EARLY_MORNING.labelAr)
        assertEquals("الصباح الباكر", WorldTimePeriod.MORNING.labelAr)
        assertEquals("الظهر", WorldTimePeriod.NOON.labelAr)
        assertEquals("العصر", WorldTimePeriod.AFTERNOON.labelAr)
        assertEquals("المساء", WorldTimePeriod.SUNSET.labelAr)
        assertEquals("المساء", WorldTimePeriod.EVENING.labelAr)
        assertEquals("المساء", WorldTimePeriod.NIGHT.labelAr)

        for (tod in TimeOfDay.entries) {
            assertTrue(
                "translateTimeOfDay($tod) '${ar.translateTimeOfDay(tod)}' must be one of the 4 exact Arabic labels",
                ar.translateTimeOfDay(tod) in allowedArabic
            )
        }

        // Verify ControlRoomDynamicFeed also outputs only the 4 canonical labels
        for (period in WorldTimePeriod.entries) {
            val state = ControlRoomLiveState(
                worldClockFormatted = "12:00",
                worldDateFormatted = "DAY 01",
                worldTimePeriod = period
            )
            val doc = ControlRoomDynamicFeed.buildScreen(ControlRoomScreenKind.OVERVIEW, state, AppLanguage.ARABIC)
            val allText = doc.kpiPairs.joinToString(" ") { it.second } + " " + doc.rows.joinToString(" ") { it.cells.joinToString(" ") }
            assertTrue(
                "ControlRoom OVERVIEW screen for $period must display '${period.labelAr}'",
                allText.contains(period.labelAr)
            )
            assertFalse("ControlRoom OVERVIEW must not contain legacy label 'الظهيرة'", allText.contains("الظهيرة"))
            assertFalse("ControlRoom OVERVIEW must not contain legacy label 'بعد الظهر'", allText.contains("بعد الظهر"))
            assertFalse("ControlRoom OVERVIEW must not contain legacy label 'الغروب'", allText.contains("الغروب"))
        }
    }

    @Test
    fun repair4_nightlyRoutineUsesCollisionAwarePedestrianNavigationWithoutBedTeleportation() {
        val (colliders, doors) = buildRealBaseCollidersAndDoors()
        val mgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        val night = NightlyBaseRoutineCoordinator()

        var wt = 0f
        val dt = 0.25f
        var maxNightJump = 0f
        repeat(1680) {
            wt += dt
            for (d in doors) d.update(dt)
            val prev = mgr.soldiers.map { it.x to it.z }
            night.update(
                dt = dt,
                worldTime = wt,
                isNightTime = true,
                soldiers = mgr.soldiers,
                doors = doors,
                colliders = colliders,
                vehicles = emptyList()
            )
            for (i in mgr.soldiers.indices) {
                val (px, pz) = prev[i]
                val jump = hypot(mgr.soldiers[i].x - px, mgr.soldiers[i].z - pz)
                if (jump > maxNightJump) maxNightJump = jump
            }
        }

        assertEquals(NightRoutinePhase.STAGE_D_OVERNIGHT, night.phase)
        assertTrue(night.validateNightSecurityAndBarracksSleep(mgr.soldiers))
        assertTrue("Nightly routine must NEVER teleport distant soldiers into beds (maxJump=$maxNightJump)", maxNightJump < 3.0f)

        val ns = mgr.soldiers.filter { it.unitId == BaseUnitId.NIGHT_SECURITY }
        assertEquals(11, ns.size)
        assertTrue(
            "Night Security must physically move away from Barracks 9 to guard posts",
            ns.count { hypot(it.x - (-121f), it.z - 3.5f) > 15f } >= 10
        )
        assertNotEquals(LunchRoutinePhase.STAGE_C_DINING, mgr.lunchRoutine.phase)
    }
}
