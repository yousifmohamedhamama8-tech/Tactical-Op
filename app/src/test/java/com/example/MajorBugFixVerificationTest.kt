package com.example

import com.example.engine.AABB
import com.example.engine.HumanoidPose
import com.example.engine.MeshBuilder
import com.example.engine.TpsController
import com.example.engine.WorldTimeController
import com.example.world.ArchitecturalModules
import com.example.world.BaseCoreZonesBuilder
import com.example.world.BaseExpansionAndMosqueBuilder
import com.example.world.BaseSpecializedZonesBuilder
import com.example.world.BaseUnitId
import com.example.world.DailyLunchRoutineCoordinator
import com.example.world.DailyMilitaryLifecycleCoordinator
import com.example.world.DailyMilitaryLifecycleState
import com.example.world.DailySoldierLifeCoordinator
import com.example.world.DrivableVehicleManager
import com.example.world.EnterableFloorZone
import com.example.world.InteractiveDoor
import com.example.world.InteractiveStation
import com.example.world.LogisticsAndVegetationBuilder
import com.example.world.MorningFormationCoordinator
import com.example.world.NightRoutinePhase
import com.example.world.NpcFormationState
import com.example.world.NpcNightState
import com.example.world.NpcSoldierManager
import com.example.world.NpcState
import com.example.world.SequentialFormationState
import com.example.world.UnitBarracksRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

/**
 * Comprehensive Automated Verification Suite covering ALL 21 checks of the
 * IRON BASE — MAJOR BUG FIX UPDATE (Parts 1–12) against REAL world colliders,
 * interactive doors, walkable floor zones, TpsController, and 3D MeshBuilder geometry.
 */
class MajorBugFixVerificationTest {

    private data class FullRealWorld(
        val colliders: List<AABB>,
        val doors: List<InteractiveDoor>,
        val floorZones: List<EnterableFloorZone>,
        val stations: List<InteractiveStation>
    )

    private fun buildCompleteRealWorld(): FullRealWorld {
        val colliders = ArrayList<AABB>()
        val doors = ArrayList<InteractiveDoor>()
        val floorZones = ArrayList<EnterableFloorZone>()
        val stations = ArrayList<InteractiveStation>()
        runCatching { BaseCoreZonesBuilder.buildMainEntranceChunk(colliders) }
        runCatching { BaseCoreZonesBuilder.buildPerimeterChunk(colliders, floorZones) }
        runCatching { BaseCoreZonesBuilder.buildHqAndParadeChunk(colliders, doors, floorZones, stations) }
        runCatching { BaseSpecializedZonesBuilder.buildBarracksChunk(colliders, doors, floorZones) }
        runCatching { BaseSpecializedZonesBuilder.buildVehicleGarageChunk(colliders, doors, floorZones, stations) }
        runCatching { BaseSpecializedZonesBuilder.buildAirDefenseChunk(colliders, doors, floorZones, stations) }
        runCatching { BaseSpecializedZonesBuilder.buildMissileUnitChunk(colliders, doors, floorZones, stations) }
        runCatching { BaseSpecializedZonesBuilder.buildTrainingAreaChunk(colliders, doors, floorZones) }
        runCatching { BaseSpecializedZonesBuilder.buildSupportFacilitiesChunk(colliders, doors, floorZones) }
        runCatching { LogisticsAndVegetationBuilder.buildSupplyStorageAndVegetationChunk(colliders, doors, floorZones) }
        runCatching { LogisticsAndVegetationBuilder.buildDedicatedLogisticsComplexChunk(colliders, doors, floorZones) }
        runCatching { BaseExpansionAndMosqueBuilder.buildExpandedPerimeterAndMosqueChunk(colliders, doors, floorZones) }
        return FullRealWorld(colliders, doors, floorZones, stations)
    }

    private fun sampleMaxFloorY(floorZones: List<EnterableFloorZone>, px: Float, pz: Float, currentY: Float = 0f): Float {
        var best = 0f
        val maxReachable = currentY + 1.15f
        for (z in floorZones) {
            val y = z.sampleGroundY(px, pz)
            if (y > best && y <= maxReachable) best = y
        }
        return best
    }

    private fun pointBlockedAtFootLevel(x: Float, z: Float, colliders: List<AABB>, radius: Float = 0.42f): AABB? {
        for (box in colliders) {
            if (box.minY > 1.75f || box.maxY < 0.1f) continue
            if (x + radius > box.minX && x - radius < box.maxX && z + radius > box.minZ && z - radius < box.maxZ) {
                return box
            }
        }
        return null
    }

    // =========================================================================
    // PART 1 & PART 3: BLOCKED PARADE EXIT FIXED, SEPARATE ENTRANCE/EXIT CORRIDORS,
    //                  AND EXACT 8-UNIT FORMATION + MAINTENANCE WHITE LINE
    // =========================================================================

    @Test
    fun parts1And3_paradeExitCorridorsCompletelyClearAndMaintenanceAlignedOnWhiteLine() {
        val world = buildCompleteRealWorld()

        // 1. Verify the previously blocking SW shelter at (-34, 37.5) is completely gone!
        val swExitWaypoints = listOf(
            -29.0f to 37.5f,
            -30.5f to 37.5f,
            -34.0f to 37.5f,
            -30.5f to 39.8f,
            -34.0f to 40.6f,
            -37.5f to 41.2f,
            -26.0f to 40.6f,
            // SE Exit Corridor
            30.5f to 39.8f,
            34.0f to 40.6f,
            37.5f to 41.2f,
            26.0f to 40.6f,
            // Inter-row exit aisles
            -14.5f to 39.8f,
            0.0f to 39.8f,
            14.5f to 39.8f,
            -14.5f to 30.2f,
            0.0f to 30.2f,
            14.5f to 30.2f,
            -14.5f to 21.0f,
            0.0f to 21.0f,
            14.5f to 21.0f
        )
        for ((wx, wz) in swExitWaypoints) {
            val blocker = pointBlockedAtFootLevel(wx, wz, world.colliders)
            assertEquals("Parade exit corridor point ($wx, $wz) must have ZERO obstacles (blocked by $blocker)", null, blocker)
        }

        // 2. Verify relocated shelter still exists cleanly out of the way at (-51.5, 43.0)
        assertNotNull(
            "Relocated troop waiting shelter should still exist at (-51.5, 43.0)",
            pointBlockedAtFootLevel(-51.5f, 43.0f, world.colliders)
        )

        // 3. Verify all 8 military parade units (138 personnel) get clean, non-overlapping slots
        //    with Maintenance squarely aligned on its white line (-14.5, 34.4), Ballistic at (0.0, 34.4),
        //    and Night Security at (+14.5, 34.4)
        val mgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        assertEquals("Base population must remain exact 160 personnel", 160, mgr.soldiers.size)

        val formation = MorningFormationCoordinator()
        formation.forceStartMorningAssembly(mgr.soldiers, world.colliders)
        val slots = formation.getAssignedSlotsSnapshot()
        assertEquals("Automatic morning parade must assign exact 8 military squads (138 personnel)", 138, slots.size)

        val maintSlots = slots.filter { it.unitId == BaseUnitId.MAINTENANCE }
        val ballisticSlots = slots.filter { it.unitId == BaseUnitId.BALLISTIC }
        val nightSecSlots = slots.filter { it.unitId == BaseUnitId.NIGHT_SECURITY }
        assertEquals(11, maintSlots.size)
        assertEquals(11, ballisticSlots.size)
        assertEquals(11, nightSecSlots.size)

        val maintLeader = maintSlots.first { it.isLeaderSlot }
        val maintTroops = maintSlots.filter { !it.isLeaderSlot }
        val maintAvgX = maintTroops.map { it.x }.average().toFloat()
        val maintFrontRowZ = maintTroops.minOf { it.z }
        assertEquals(BaseCoreZonesBuilder.MAINTENANCE_WHITE_LINE_CENTER_X, maintLeader.x, 0.05f)
        assertEquals(BaseCoreZonesBuilder.MAINTENANCE_WHITE_LINE_CENTER_X, maintAvgX, 0.05f)
        assertEquals("Maintenance front row must stand squarely on white line Z=34.4", 34.4f, maintFrontRowZ, 0.05f)
        assertEquals("Maintenance commander stands 1.9m ahead of white line Z=34.4", 32.5f, maintLeader.z, 0.05f)
        assertEquals(0.0f, ballisticSlots.first { it.isLeaderSlot }.x, 0.05f)
        assertEquals(14.5f, nightSecSlots.first { it.isLeaderSlot }.x, 0.05f)

        // Verify EVERY parade slot is obstacle-free against ALL real world colliders
        for (slot in slots) {
            val blocker = pointBlockedAtFootLevel(slot.x, slot.z, world.colliders, radius = 0.35f)
            assertEquals("Parade slot ${slot.unitId} (${slot.x}, ${slot.z}) blocked by $blocker", null, blocker)
        }
    }

    // =========================================================================
    // PARTS 2, 3, 4: AUTOMATIC MORNING PARADE, AUTOMATIC MIDDAY DISMISSAL (NO BUTTON!),
    //                EXACT 1..8 SEQUENTIAL DEPARTURE THROUGH REAL COLLIDERS WITH ZERO STUCK
    // =========================================================================

    @Test
    fun parts2To4_automaticMiddayDismissalAndSequentialDeparture1To8WithRealCollidersZeroStuck() {
        val world = buildCompleteRealWorld()
        val mgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        val dailyLife = DailySoldierLifeCoordinator()
        val lifecycle = mgr.dailyLifecycle

        val dt = 0.25f
        var worldTime = 0f

        // Phase A: Start morning automatically at 07:12 (NO manual summon button!)
        for (step in 0 until 4500) {
            worldTime += dt
            mgr.updateAll(
                dt = dt,
                worldTime = worldTime,
                playerX = 0f,
                playerY = 1.05f,
                playerZ = 6.75f,
                isNightTime = false,
                isLunchWindow = false,
                isMorningFormationWindow = true,
                colliders = world.colliders,
                doors = world.doors,
                vehicles = emptyList(),
                worldTimeHours = 7.20f,
                gameMinutesPerRealSecond = WorldTimeController.EXACT_GAME_MINUTES_PER_REAL_SECOND,
                dailyLife = dailyLife,
                onSaluteSound = {}
            )
            for (d in world.doors) d.update(dt)
            if (lifecycle.state == DailyMilitaryLifecycleState.WaitingForMidday) break
        }
        val unreadyByUnit = UnitBarracksRegistry.eightUnitParadeOrder().associateWith { u ->
            mgr.soldiers.filter { it.unitId == u && it.formationState != NpcFormationState.STANDING_FORMATION }
                .take(3).map { "${it.id}(${it.formationState},x=%.1f,z=%.1f,q=${it.routeQueue.size})".format(it.x, it.z) }
        }.filterValues { it.isNotEmpty() }
        assertEquals(
            "All 8 military squads (138 personnel) must complete automatic morning parade and reach WaitingForMidday (phase=${mgr.morningFormation.phase}, seq=${mgr.morningFormation.sequentialState}, unready=$unreadyByUnit)",
            DailyMilitaryLifecycleState.WaitingForMidday,
            lifecycle.state
        )
        assertEquals(138, mgr.soldiers.count { it.formationState == NpcFormationState.STANDING_FORMATION })

        // Phase B: Advance world time naturally to Midday (11:33) WITHOUT calling manual dismissal!
        // Track exact departure order of all 8 squads 1..8 and verify ZERO stuck soldiers against ALL real colliders!
        val departureReleaseOrder = ArrayList<BaseUnitId>()
        val departureArrivedOrder = ArrayList<BaseUnitId>()
        var sawAutoMovingToTraining = false
        for (step in 0 until 6000) {
            worldTime += dt
            mgr.updateAll(
                dt = dt,
                worldTime = worldTime,
                playerX = 0f,
                playerY = 1.05f,
                playerZ = 6.75f,
                isNightTime = false,
                isLunchWindow = false,
                isMorningFormationWindow = false,
                colliders = world.colliders,
                doors = world.doors,
                vehicles = emptyList(),
                worldTimeHours = 11.55f,
                gameMinutesPerRealSecond = WorldTimeController.EXACT_GAME_MINUTES_PER_REAL_SECOND,
                dailyLife = dailyLife,
                onSaluteSound = {}
            )
            for (d in world.doors) d.update(dt)
            if (lifecycle.state == DailyMilitaryLifecycleState.MovingToTraining) {
                sawAutoMovingToTraining = true
            }
            for (unit in UnitBarracksRegistry.eightUnitParadeOrder()) {
                val uState = mgr.morningFormation.unitStateFor(unit)
                if (uState == SequentialFormationState.MARCHING_TO_TRAINING && unit !in departureReleaseOrder) {
                    departureReleaseOrder.add(unit)
                }
                if (uState == SequentialFormationState.TRAINING_ACTIVE && unit !in departureArrivedOrder) {
                    departureArrivedOrder.add(unit)
                }
            }
            if (lifecycle.state == DailyMilitaryLifecycleState.TrainingActive &&
                mgr.morningFormation.isAllEightUnitsArrivedAtDestination()
            ) break
        }

        assertTrue("Midday dismissal must trigger automatically without manual button", sawAutoMovingToTraining)
        assertEquals(
            "Exact sequential midday departure order 1..8 must be enforced",
            UnitBarracksRegistry.eightUnitParadeOrder(),
            departureReleaseOrder
        )
        assertEquals(
            "All 8 squads must finish exiting parade ground with zero stuck soldiers (arrived=$departureArrivedOrder, state=${lifecycle.state})",
            DailyMilitaryLifecycleState.TrainingActive,
            lifecycle.state
        )
        val stuckOnParade = mgr.soldiers.filter {
            it.unitId in UnitBarracksRegistry.eightUnitParadeOrder() &&
                it.formationState != NpcFormationState.NORMAL_DUTY
        }
        assertTrue("Zero military personnel may remain stuck on parade ground (stuck=${stuckOnParade.map { it.id }})", stuckOnParade.isEmpty())
    }

    // =========================================================================
    // PART 2: MANUAL TIME-CHANGE RECONCILIATION (SETTINGS TIME JUMP)
    // =========================================================================

    @Test
    fun part2_manualSettingsTimeJumpReconcilesCleanlyFromMorningToMiddayAndBackWithoutDuplicates() {
        val world = buildCompleteRealWorld()
        val mgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        val dailyLife = DailySoldierLifeCoordinator()
        val lifecycle = mgr.dailyLifecycle

        var worldTime = 0f
        val dt = 0.25f

        // 1. Start morning assembly at 07:03 (squads still gathering/marching on parade!)
        repeat(40) {
            worldTime += dt
            mgr.updateAll(
                dt = dt, worldTime = worldTime,
                playerX = 0f, playerY = 1.05f, playerZ = 6.75f,
                isNightTime = false, isLunchWindow = false, isMorningFormationWindow = true,
                colliders = world.colliders, doors = world.doors, vehicles = emptyList(),
                worldTimeHours = 7.05f,
                gameMinutesPerRealSecond = WorldTimeController.EXACT_GAME_MINUTES_PER_REAL_SECOND,
                dailyLife = dailyLife, onSaluteSound = {}
            )
        }
        assertTrue(
            "Should be inside an active morning parade state before manual jump (state=${lifecycle.state})",
            lifecycle.isCoordinatedMorningActive()
        )

        // 2. Player manually jumps time in Settings directly to 12:40 (Midday) — NO manual dismissal click!
        worldTime += dt
        mgr.updateAll(
            dt = dt, worldTime = worldTime,
            playerX = 0f, playerY = 1.05f, playerZ = 6.75f,
            isNightTime = false, isLunchWindow = false, isMorningFormationWindow = false,
            colliders = world.colliders, doors = world.doors, vehicles = emptyList(),
            worldTimeHours = 12.67f,
            gameMinutesPerRealSecond = WorldTimeController.EXACT_GAME_MINUTES_PER_REAL_SECOND,
            dailyLife = dailyLife, onSaluteSound = {}
        )
        assertEquals(
            "Manual time jump to 12:40 must immediately trigger automatic midday dismissal -> MovingToTraining",
            DailyMilitaryLifecycleState.MovingToTraining,
            lifecycle.state
        )
        assertEquals("Population must remain exact 160 (zero duplicates)", 160, mgr.soldiers.size)

        // 3. Advance simulation to verify all 8 squads depart cleanly after manual jump
        for (step in 0 until 5000) {
            worldTime += dt
            mgr.updateAll(
                dt = dt, worldTime = worldTime,
                playerX = 0f, playerY = 1.05f, playerZ = 6.75f,
                isNightTime = false, isLunchWindow = false, isMorningFormationWindow = false,
                colliders = world.colliders, doors = world.doors, vehicles = emptyList(),
                worldTimeHours = 12.75f,
                gameMinutesPerRealSecond = WorldTimeController.EXACT_GAME_MINUTES_PER_REAL_SECOND,
                dailyLife = dailyLife, onSaluteSound = {}
            )
            if (lifecycle.state == DailyMilitaryLifecycleState.TrainingActive) break
        }
        assertEquals(DailyMilitaryLifecycleState.TrainingActive, lifecycle.state)

        // 4. Player manually jumps backward in Settings to 06:51 (Morning) -> cleanly reconciles to morning assembly
        repeat(6) {
            worldTime += dt
            mgr.updateAll(
                dt = dt, worldTime = worldTime,
                playerX = 0f, playerY = 1.05f, playerZ = 6.75f,
                isNightTime = false, isLunchWindow = false, isMorningFormationWindow = true,
                colliders = world.colliders, doors = world.doors, vehicles = emptyList(),
                worldTimeHours = 6.85f,
                gameMinutesPerRealSecond = WorldTimeController.EXACT_GAME_MINUTES_PER_REAL_SECOND,
                dailyLife = dailyLife, onSaluteSound = {}
            )
        }
        assertTrue(
            "Manual jump back to 06:51 must reconcile back into coordinated morning assembly (state=${lifecycle.state})",
            lifecycle.isCoordinatedMorningActive()
        )
        assertEquals("Population must remain exact 160 after backward time jump", 160, mgr.soldiers.size)
    }

    // =========================================================================
    // PARTS 5, 6, 7: KITCHEN STAFF (11) & HOSPITAL STAFF (11) FULL DAY-TO-NIGHT ROUTINES
    //                (LEAVE BARRACKS -> AUTO-OPEN DOORS -> WORK INSIDE -> RETURN TO OWN BEDS)
    // =========================================================================

    @Test
    fun parts5To7_kitchenAndHospitalStaffLeaveBarracksWorkInsideFacilitiesAndReturnToOwnBedsAtEvening() {
        val world = buildCompleteRealWorld()
        val mgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        val dailyLife = DailySoldierLifeCoordinator()

        val kitchenStaff = mgr.soldiers.filter { it.unitId == BaseUnitId.KITCHEN }
        val hospitalStaff = mgr.soldiers.filter { it.unitId == BaseUnitId.MEDICAL }
        assertEquals(11, kitchenStaff.size)
        assertEquals(11, hospitalStaff.size)

        // Start Kitchen & Hospital staff cleanly outside their North-facing barracks doors (barracks_8 & barracks_7, wall at Z=33.5 -> walkway North at Z <= 31.3)
        val b8 = UnitBarracksRegistry.assignmentFor(BaseUnitId.KITCHEN)
        val b7 = UnitBarracksRegistry.assignmentFor(BaseUnitId.MEDICAL)
        for ((i, s) in kitchenStaff.withIndex()) {
            s.x = b8.doorOutsideX + (i % 3 - 1) * 0.8f
            s.z = b8.doorOutsideZ - (i / 3) * 0.6f
            s.y = 0f
            s.routeQueue.clear()
        }
        for ((i, s) in hospitalStaff.withIndex()) {
            s.x = b7.doorOutsideX + (i % 3 - 1) * 0.8f
            s.z = b7.doorOutsideZ - (i / 3) * 0.6f
            s.y = 0f
            s.routeQueue.clear()
        }

        // Confirm restaurant & hospital doors start CLOSED so auto-opening is genuinely tested!
        val canteenDoor = world.doors.first { it.id == "base_canteen" }
        val hospitalDoor = world.doors.first { it.id == "medical_clinic" }
        canteenDoor.isOpen = false
        hospitalDoor.isOpen = false

        var worldTime = 0f
        val dt = 0.25f

        // 1. Run daytime workday (08:30): Kitchen & Hospital staff walk from barracks -> auto-open doors -> work inside!
        for (step in 0 until 1400) {
            worldTime += dt
            mgr.updateAll(
                dt = dt, worldTime = worldTime,
                playerX = 0f, playerY = 1.05f, playerZ = 6.75f,
                isNightTime = false, isLunchWindow = false, isMorningFormationWindow = false,
                colliders = world.colliders, doors = world.doors, vehicles = emptyList(),
                worldTimeHours = 8.50f,
                gameMinutesPerRealSecond = WorldTimeController.EXACT_GAME_MINUTES_PER_REAL_SECOND,
                dailyLife = dailyLife, onSaluteSound = {}
            )
            dailyLife.update(
                dt = dt,
                worldTimeHours = 8.50f,
                soldiers = mgr.soldiers,
                staticColliders = world.colliders,
                doors = world.doors,
                vehicles = emptyList()
            )
            for (d in world.doors) d.update(dt)
        }

        assertTrue("Restaurant door (base_canteen) must auto-open for Kitchen staff", canteenDoor.isOpen)
        assertTrue("Hospital door (medical_clinic) must auto-open for Hospital staff", hospitalDoor.isOpen)

        val validKitchenStates = setOf(
            NpcState.COOKING_STOVE, NpcState.FOOD_PREP, NpcState.SERVING_COUNTER,
            NpcState.CLEANING_KITCHEN, NpcState.SUPERVISING, NpcState.WALKING
        )
        for (s in kitchenStaff) {
            val insideRestaurant = s.x in 86.2f..129.8f && s.z in 59.2f..80.8f
            assertTrue(
                "Kitchen staff ${s.id} must be inside Restaurant/Kitchen working (pos=${s.x}, ${s.z}, state=${s.state})",
                insideRestaurant
            )
            assertTrue(
                "Kitchen staff ${s.id} must perform active cooking/prep/serving/cleaning work (state=${s.state})",
                s.state in validKitchenStates
            )
        }

        val validMedicalStates = setOf(
            NpcState.MEDICAL_EXAMINING, NpcState.MEDICAL_ROUNDS, NpcState.MEDICAL_RECEPTION,
            NpcState.SUPERVISING, NpcState.WALKING
        )
        for (s in hospitalStaff) {
            val insideHospital = s.x in 52.2f..75.8f && s.z in 59.6f..74.4f
            assertTrue(
                "Hospital staff ${s.id} must be inside Military Hospital working (pos=${s.x}, ${s.z}, state=${s.state})",
                insideHospital
            )
            assertTrue(
                "Hospital staff ${s.id} must perform active medical/supervision work (state=${s.state})",
                s.state in validMedicalStates
            )
        }

        // 2. Evening Return (10s before evening = 17.96h -> Evening 18:15h):
        //    ALL 11 Kitchen staff return to barracks_8 beds AND ALL 11 Hospital staff return to barracks_7 beds!
        var sawNightSecHoldBeforeSleep = false
        for (step in 0 until 2400) {
            worldTime += dt
            val hour = if (step < 40) 17.96f else 18.25f
            mgr.updateAll(
                dt = dt, worldTime = worldTime,
                playerX = 0f, playerY = 1.05f, playerZ = 6.75f,
                isNightTime = hour >= 18.0f,
                isLunchWindow = false, isMorningFormationWindow = false,
                colliders = world.colliders, doors = world.doors, vehicles = emptyList(),
                worldTimeHours = hour,
                gameMinutesPerRealSecond = WorldTimeController.EXACT_GAME_MINUTES_PER_REAL_SECOND,
                dailyLife = dailyLife, onSaluteSound = {}
            )
            dailyLife.update(
                dt = dt,
                worldTimeHours = hour,
                soldiers = mgr.soldiers,
                staticColliders = world.colliders,
                doors = world.doors,
                vehicles = emptyList()
            )
            for (d in world.doors) d.update(dt)
            if (mgr.nightlyRoutine.phase != NightRoutinePhase.STAGE_D_OVERNIGHT &&
                mgr.nightlyRoutine.phase != NightRoutinePhase.DAYTIME
            ) {
                sawNightSecHoldBeforeSleep = true
            }
            if (mgr.nightlyRoutine.phase == NightRoutinePhase.STAGE_D_OVERNIGHT &&
                kitchenStaff.all { it.nightState == NpcNightState.SLEEPING_IN_BED } &&
                hospitalStaff.all { it.nightState == NpcNightState.SLEEPING_IN_BED }
            ) {
                break
            }
        }
        assertTrue("Evening return must progress through barracks return stages before overnight", sawNightSecHoldBeforeSleep)

        for (s in kitchenStaff) {
            assertEquals("Kitchen staff ${s.id} must sleep in bed at evening", NpcNightState.SLEEPING_IN_BED, s.nightState)
            assertEquals("Kitchen staff ${s.id} must occupy bed inside barracks_8", "barracks_8", s.assignedBed?.barracksId)
        }
        for (s in hospitalStaff) {
            assertEquals("Hospital staff ${s.id} must sleep in bed at evening", NpcNightState.SLEEPING_IN_BED, s.nightState)
            assertEquals("Hospital staff ${s.id} must occupy bed inside barracks_7", "barracks_7", s.assignedBed?.barracksId)
        }
    }

    // =========================================================================
    // PARTS 8, 9, 10: SOLID COMPLETED ROOFS (COMMAND PLATFORM, REST AREA, WATCHTOWER)
    //                 & REDESIGNED ACCESSIBLE WATCHTOWER WITH CLIMBABLE STAIRS + HMG + GUARD
    // =========================================================================

    @Test
    fun parts8To10_watchtowerClimbableByRealPlayerTpsControllerWithSolidRoofsHmgAndGuard() {
        val world = buildCompleteRealWorld()

        // 1. Verify ALL 8 perimeter watchtowers are registered with valid outward HMG + Guard + walkable floor zones
        assertEquals(8, ArchitecturalModules.PERIMETER_WATCHTOWERS.size)
        val wtSouth = ArchitecturalModules.PERIMETER_WATCHTOWERS.first { it.id == "wt_south_mid" }
        assertEquals(-46f, wtSouth.cx, 0.01f)
        assertEquals(116f, wtSouth.cz, 0.01f)
        assertEquals(0f, wtSouth.yawDeg, 0.01f)

        // 2. Verify actual 3D MeshBuilder geometry of the Watchtower contains downward-facing (-Y) solid vertices
        //    for BOTH the elevated guard deck underside (Y ~ 4.86) AND the overhanging weatherproof roof soffit (Y ~ 7.91..7.95)!
        val wtMb = MeshBuilder("verify_watchtower")
        val wtColliders = ArrayList<AABB>()
        val wtFloors = ArrayList<EnterableFloorZone>()
        ArchitecturalModules.addWatchtower(wtMb, wtColliders, wtSouth.cx, wtSouth.cz, wtSouth.yawDeg, wtFloors)

        val roofDownwardVerts = wtMb.countDownwardFacingVertices(
            minX = wtSouth.cx - 3.5f, maxX = wtSouth.cx + 3.5f,
            minY = ArchitecturalModules.WATCHTOWER_ROOF_BASE_Y - 0.15f, maxY = ArchitecturalModules.WATCHTOWER_ROOF_BASE_Y + 0.90f,
            minZ = wtSouth.cz - 3.5f, maxZ = wtSouth.cz + 3.5f
        )
        assertTrue("Watchtower roof must emit solid downward-facing underside geometry (found $roofDownwardVerts verts)", roofDownwardVerts >= 16)

        val deckDownwardVerts = wtMb.countDownwardFacingVertices(
            minX = wtSouth.cx - 3.0f, maxX = wtSouth.cx + 3.0f,
            minY = ArchitecturalModules.WATCHTOWER_DECK_Y - 0.50f, maxY = ArchitecturalModules.WATCHTOWER_DECK_Y,
            minZ = wtSouth.cz - 3.0f, maxZ = wtSouth.cz + 3.0f
        )
        assertTrue("Watchtower elevated platform deck must have solid underside (found $deckDownwardVerts verts)", deckDownwardVerts >= 4)

        // 3. Verify Watchtower floor zones smoothly lift player from Y = 0.0 -> 2.60 -> 5.20m along the U-turn staircase!
        val (botX, botZ) = wtSouth.stairBottomWorldPos
        val (midEastX, midEastZ) = wtSouth.midLandingEastWorldPos
        val (midWestX, midWestZ) = wtSouth.midLandingWestWorldPos
        val (topEntryX, topEntryZ) = wtSouth.stairTopEntryWorldPos
        val (deckX, deckZ) = wtSouth.deckCenterWorldPos
        val (guardX, guardZ) = wtSouth.guardWorldPos

        assertEquals("Ground before Flight 1 must be ~0m", 0f, sampleMaxFloorY(world.floorZones, botX, botZ, currentY = 0f), 0.12f)
        assertEquals("Mid-landing East must be at 2.60m", 2.60f, sampleMaxFloorY(world.floorZones, midEastX, midEastZ, currentY = 2.4f), 0.05f)
        assertEquals("Mid-landing West must be at 2.60m", 2.60f, sampleMaxFloorY(world.floorZones, midWestX, midWestZ, currentY = 2.6f), 0.05f)
        assertEquals("Top stair entry must reach 5.20m", 5.20f, sampleMaxFloorY(world.floorZones, topEntryX, topEntryZ, currentY = 5.0f), 0.05f)
        assertEquals("Guard platform center must be at 5.20m", 5.20f, sampleMaxFloorY(world.floorZones, deckX, deckZ, currentY = 5.2f), 0.05f)
        assertEquals("Guard HMG post must be on deck at 5.20m", 5.20f, sampleMaxFloorY(world.floorZones, guardX, guardZ, currentY = 5.2f), 0.05f)

        // 4. Simulate ACTUAL player walking via TpsController from Ground -> Flight 1 -> Mid-Landing -> Flight 2 -> Guard Deck!
        val tps = TpsController()
        val vehicleMgr = DrivableVehicleManager()
        val npcMgr = NpcSoldierManager().apply { populateBaseSoldiers() }
        tps.enterGameplayFromMenu()
        tps.restoreSavedPose(botX, 0f, botZ, 0f)
        var t = 0f
        tps.update(
            dt = 0.05f, worldTime = t,
            staticColliders = world.colliders, doors = world.doors, floorZones = world.floorZones,
            stations = world.stations, vehicleManager = vehicleMgr, npcManager = npcMgr, audioEngine = null
        )

        fun walkPlayerTo(tx: Float, tz: Float, maxSteps: Int = 260) {
            for (i in 0 until maxSteps) {
                val dx = tx - tps.playerX
                val dz = tz - tps.playerZ
                val dist = hypot(dx, dz)
                if (dist < 0.25f) break
                // With cameraYawDeg = 0f: fwd = (0, +1), right = (-1, 0) -> joyX = -dx/dist, joyY = dz/dist
                tps.setJoystickInput(-dx / dist, dz / dist)
                t += 0.05f
                tps.update(
                    dt = 0.05f, worldTime = t,
                    staticColliders = world.colliders, doors = world.doors, floorZones = world.floorZones,
                    stations = world.stations, vehicleManager = vehicleMgr, npcManager = npcMgr, audioEngine = null
                )
            }
            tps.setJoystickInput(0f, 0f)
        }

        walkPlayerTo(midEastX, midEastZ)
        assertEquals(
            "Player must climb Flight 1 to Mid-Landing East at Y=2.60m (actual x=${tps.playerX}, y=${tps.playerY}, z=${tps.playerZ})",
            2.60f, tps.playerY, 0.18f
        )
        walkPlayerTo(midWestX, midWestZ)
        assertEquals("Player must cross Mid-Landing to West side at Y=2.60m", 2.60f, tps.playerY, 0.18f)
        walkPlayerTo(topEntryX, topEntryZ)
        assertEquals("Player must climb Flight 2 through open stair entry onto Guard Deck Y=5.20m", 5.20f, tps.playerY, 0.18f)
        walkPlayerTo(deckX, deckZ)
        assertEquals("Player must reach Watchtower Guard Platform center at Y=5.20m", 5.20f, tps.playerY, 0.18f)
        assertFalse("Watchtower deck must NOT falsely trigger Parade Command Platform flag", tps.onParadePlatform)

        // 5. Verify Watchtower HMG guard pose animation runs cleanly with realistic two-handed grip angles
        val guardPose = HumanoidPose()
        HumanoidPose.setMountedMachineGunGuard(guardPose, time = 3.5f, phaseOffset = 0.5f)
        assertTrue("Guard arms must raise forward onto HMG spade grips", guardPose.leftArmPitchDeg < -60f && guardPose.rightArmPitchDeg < -60f)

        // 6. Verify Command Platform (Part 8) & Rest Area (Part 10) stairs/entrances remain completely unobstructed!
        val paradeStairsApproach = listOf(0f to 11.2f, -11.5f to 6.75f, 11.5f to 6.75f)
        for ((sx, sz) in paradeStairsApproach) {
            assertEquals("Parade Command Platform stair approach ($sx, $sz) must be clear", null, pointBlockedAtFootLevel(sx, sz, world.colliders))
        }
        val restEntrances = listOf(-26.0f to 63.0f, -26.0f to 67.5f, -26.0f to 70.8f)
        for ((rx, rz) in restEntrances) {
            assertEquals("Rest Area Patio entry ($rx, $rz) must remain unobstructed", null, pointBlockedAtFootLevel(rx, rz, world.colliders))
        }

        // 7. Verify 60-minute daily schedule constants (Part 5)
        assertEquals(0.4f, WorldTimeController.EXACT_GAME_MINUTES_PER_REAL_SECOND, 0.0001f)
        assertEquals(5.0f, WorldTimeController.MORNING_BUGLE_LEAD_SECONDS, 0.0001f)
        assertEquals(180f, DailyLunchRoutineCoordinator.SYNCHRONIZED_DINING_DURATION_SEC, 0.0001f)
        assertEquals(10.0f, WorldTimeController.EVENING_RETURN_LEAD_SECONDS, 0.0001f)
    }
}
