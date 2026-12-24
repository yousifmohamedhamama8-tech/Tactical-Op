package com.example.world

import com.example.engine.AABB
import com.example.engine.HumanoidPose
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot

/**
 * Phase 06 Global Wall-Safe Navigation Graph & Collision Engine for all Base NPCs.
 *
 * Guarantees that soldiers, patrols, lunch diners, and nightly barracks personnel ALWAYS:
 * 1. Follow paved road corridors and courtyard walkways instead of cutting through building walls.
 * 2. Approach actual building entrances, trigger doors open, and wait until [InteractiveDoor.openFraction] >= 0.55f.
 * 3. Enforce static wall/building AABB colliders, closed-door colliders, and vehicle colliders on EVERY step.
 */
object BaseNavigationGraph {

    enum class NavGraphDomain {
        PEDESTRIAN,
        VEHICLE_ROAD,
        WAREHOUSE_INCOMING,
        WAREHOUSE_EXIT,
        EMERGENCY,
        NIGHT_PATROL
    }

    data class NavNode(val id: String, val x: Float, val z: Float, val vehicleAllowed: Boolean = true)

    @Volatile
    private var registeredFloorZones: List<EnterableFloorZone> = emptyList()

    fun registerFloorZones(zones: List<EnterableFloorZone>) {
        registeredFloorZones = zones.toList()
    }

    /**
     * Real ground-height sampler shared by every NPC routine so outdoor soldiers ALWAYS stand
     * squarely on ground level (`0.0f`, zero floating) while indoor/stair/platform NPCs smoothly
     * track exact [EnterableFloorZone.sampleGroundY] elevations.
     */
    fun sampleWorldGroundY(
        x: Float,
        z: Float,
        floorZones: List<EnterableFloorZone> = registeredFloorZones
    ): Float {
        var best = 0f
        for (zone in floorZones) {
            val h = zone.sampleGroundY(x, z)
            if (h > best) best = h
        }
        return best
    }

    private val nodes: List<NavNode> = listOf(
        // 0..7: Core Barracks 1..4 & Armory Courtyard (completely clear of walls)
        NavNode("barracks_armory", -86f, -15.2f, vehicleAllowed = false),         // 0
        NavNode("barracks_north_corr", -86f, -6.2f, vehicleAllowed = false),      // 1
        NavNode("barracks_door_1", -105f, -6.2f, vehicleAllowed = false),         // 2
        NavNode("barracks_door_2", -67f, -6.2f, vehicleAllowed = false),          // 3
        NavNode("barracks_courtyard", -86f, 3.0f, vehicleAllowed = false),        // 4
        NavNode("barracks_south_corr", -86f, 13.0f, vehicleAllowed = false),      // 5
        NavNode("barracks_door_3", -105f, 13.0f, vehicleAllowed = false),         // 6
        NavNode("barracks_door_4", -67f, 13.0f, vehicleAllowed = false),          // 7
        // 8..11: West Spine Road (X = -44)
        NavNode("west_spine_north", -44f, -44f),                                  // 8
        NavNode("west_spine_b_north", -44f, -6.2f),                               // 9
        NavNode("west_spine_mid", -44f, 3.0f),                                    // 10
        NavNode("west_spine_south", -44f, 48f),                                   // 11
        // 12..15: Training Sector Spine (South-West)
        NavNode("training_north", -86f, 48f),                                     // 12
        NavNode("training_center", -86f, 75.5f, vehicleAllowed = false),          // 13
        NavNode("training_east", -60.5f, 75.5f, vehicleAllowed = false),          // 14 (west of Pull-Up Rig)
        NavNode("training_west", -110f, 75.5f, vehicleAllowed = false),           // 15
        // 16..18: Central Boulevard (X = 0) — NEVER behind the Parade Platform (Z = 6.2)!
        NavNode("central_north", 0f, -44f),                                       // 16
        NavNode("parade_front_center", 0f, 41.2f, vehicleAllowed = false),        // 17
        NavNode("central_south", 0f, 48f),                                        // 18
        // 19..21: East Spine Road (X = +44)
        NavNode("east_spine_north", 44f, -44f),                                   // 19
        NavNode("east_spine_mid", 44f, 3.0f),                                     // 20
        NavNode("east_spine_south", 44f, 48f),                                    // 21
        // 22..26: Motor Pool, Medical Clinic & Expanded Canteen Approaches (South-East)
        NavNode("motor_pool_road", 60f, 24f),                                     // 22
        NavNode("motor_pool_south", 78f, 48f),                                    // 23
        NavNode("medical_approach", 64f, 56.8f),                                  // 24
        NavNode("canteen_road", 108f, 48f),                                       // 25
        NavNode("canteen_approach", 108f, 56.8f),                                 // 26
        // 27..29: North Perimeter Strategic Roads & Supply Storage Approach
        NavNode("airdef_road", -72f, -44f),                                       // 27
        NavNode("missile_road", 70f, -44f),                                       // 28
        NavNode("supply_storage_road", 34f, 54f),                                 // 29
        // 30..33: North Industrial Complex & Expanded Airfield Control Tower
        NavNode("weapons_factory_door", -22f, -68f),                              // 30
        NavNode("missile_prod_door", 12f, -57f),                                  // 31
        NavNode("missile_storage_lane", 12f, -86f),                               // 32
        NavNode("airfield_tower_road", 156f, 2f),                                 // 33
        // 34..39: West Annex, Base Mosque Courtyard & Separated Logistics Lanes
        NavNode("west_annex_portal", -140f, 48f),                                 // 34
        NavNode("mosque_walkway_south", -154f, 48f, vehicleAllowed = false),      // 35
        NavNode("mosque_courtyard", -154f, 18f, vehicleAllowed = false),          // 36
        NavNode("west_annex_aquatic", -148f, 84f, vehicleAllowed = false),        // 37
        NavNode("logistics_inbound", 132f, 58.5f),                                // 38
        NavNode("logistics_complex_in", 176f, 58.5f),                             // 39
        // 40..44: Parade Front Gateways, Soldier Rest Facility, Logistics Exit
        NavNode("parade_front_west", -36.5f, 41.2f, vehicleAllowed = false),      // 40
        NavNode("parade_front_east", 36.5f, 41.2f, vehicleAllowed = false),       // 41
        NavNode("rest_facility_north", -26f, 56.5f, vehicleAllowed = false),      // 42
        NavNode("rest_facility_plaza", -26f, 67.0f, vehicleAllowed = false),      // 43
        NavNode("logistics_outbound", 132f, 65.5f),                               // 44
        // 45..58: Complete Barracks 5..10 Doors & Unobstructed Internal Corridors
        NavNode("barracks_north_annex", -86f, -24.5f, vehicleAllowed = false),    // 45
        NavNode("barracks_door_5", -105f, -27.2f, vehicleAllowed = false),        // 46
        NavNode("barracks_door_6", -67f, -29.2f, vehicleAllowed = false),         // 47
        NavNode("west_spine_b56", -44f, -24.5f),                                  // 48
        NavNode("barracks_south_annex", -86f, 29.8f, vehicleAllowed = false),     // 49
        NavNode("barracks_door_7", -105f, 30.8f, vehicleAllowed = false),         // 50
        NavNode("barracks_door_8", -67f, 30.8f, vehicleAllowed = false),          // 51
        NavNode("west_spine_b78", -44f, 29.8f),                                   // 52
        NavNode("barracks_west_north", -122.0f, -24.5f, vehicleAllowed = false),  // 53
        NavNode("barracks_door_10", -124.2f, -19.0f, vehicleAllowed = false),     // 54
        NavNode("barracks_west_b1", -122.0f, -6.2f, vehicleAllowed = false),      // 55
        NavNode("barracks_door_9", -124.2f, 3.5f, vehicleAllowed = false),        // 56
        NavNode("barracks_west_lane", -122.0f, 13.0f, vehicleAllowed = false),    // 57
        NavNode("barracks_west_south", -122.0f, 29.8f, vehicleAllowed = false),   // 58
        // 59..64: Explicit West Perimeter Wall Portals (Mosque Z=18, Aquatic Z=84)
        NavNode("barracks_west_mosque", -122.0f, 18.0f, vehicleAllowed = false),  // 59
        NavNode("west_portal_mosque", -140f, 18.0f, vehicleAllowed = false),      // 60
        NavNode("barracks_west_ave", -122.0f, 48.0f),                             // 61
        NavNode("training_nw_corner", -132.5f, 75.5f, vehicleAllowed = false),    // 62
        NavNode("west_portal_aquatic_e", -132.5f, 84.0f, vehicleAllowed = false), // 63
        NavNode("west_portal_aquatic", -140f, 84.0f, vehicleAllowed = false),     // 64
        // 65..68: Direct Parade Ground West Pedestrian Gateways (strictly in front of platform Z >= 13.8)
        NavNode("west_spine_parade_n", -44f, 16.4f),                              // 65
        NavNode("parade_west_north", -37.5f, 16.4f, vehicleAllowed = false),      // 66
        NavNode("parade_west_mid", -37.5f, 24.9f, vehicleAllowed = false),        // 67
        NavNode("parade_west_south", -37.5f, 34.4f, vehicleAllowed = false),      // 68
        // 69..79: Dedicated 5 Training Facility Entries & 4 Support Workplace Doors
        NavNode("infantry_pushup_entry", -58.5f, 84.0f, vehicleAllowed = false),  // 69
        NavNode("commandos_gym_north", -91.0f, 48.0f, vehicleAllowed = false),    // 70
        NavNode("commandos_gym_entry", -91.0f, 56.5f, vehicleAllowed = false),    // 71
        NavNode("marksmanship_range_entry", -111.5f, 89.5f, vehicleAllowed = false), // 72
        NavNode("endurance_track_entry", -86.0f, 80.5f, vehicleAllowed = false),  // 73
        NavNode("pool_east_gate", -152.0f, 84.0f, vehicleAllowed = false),        // 74
        NavNode("maint_road_east", 86.0f, 24.0f),                                 // 75
        NavNode("maint_workshop_door", 102.0f, 22.0f, vehicleAllowed = false),    // 76
        NavNode("hospital_door", 64.0f, 62.0f, vehicleAllowed = false),           // 77
        NavNode("canteen_door", 108.0f, 61.5f, vehicleAllowed = false),           // 78
        NavNode("ballistic_gate", 70.0f, -56.0f, vehicleAllowed = false),         // 79
        // 80..92: Night Security Perimeter, Watchtower & Gate Pedestrian Corridors
        NavNode("central_gate_mid", 0f, 106f),                                    // 80
        NavNode("main_gate_post", 0f, 114f, vehicleAllowed = false),              // 81
        NavNode("south_patrol_west", -44f, 106f),                                 // 82
        NavNode("south_patrol_east", 44f, 106f),                                  // 83
        NavNode("sw_corner_approach", -134f, 106f, vehicleAllowed = false),       // 84
        NavNode("watchtower_sw", -134f, 114f, vehicleAllowed = false),            // 85
        NavNode("se_corner_approach", 134f, 106f, vehicleAllowed = false),        // 86
        NavNode("watchtower_se", 134f, 114f, vehicleAllowed = false),             // 87
        NavNode("nw_corner_approach", -134f, -44f, vehicleAllowed = false),       // 88
        NavNode("watchtower_nw", -134f, -114f, vehicleAllowed = false),           // 89
        NavNode("ne_corner_approach", 134f, -44f, vehicleAllowed = false),        // 90
        NavNode("watchtower_ne", 134f, -114f, vehicleAllowed = false),            // 91
        NavNode("west_annex_gate", -198f, 48f, vehicleAllowed = false),           // 92
        NavNode("east_logistics_gate_n", 175f, 106f, vehicleAllowed = false),     // 93
        NavNode("east_logistics_gate", 175f, 138f, vehicleAllowed = false)        // 94
    )

    private val adjacency: Array<IntArray> = Array(nodes.size) { IntArray(0) }.apply {
        val adjLists = Array(nodes.size) { mutableListOf<Int>() }
        fun link(a: Int, b: Int) {
            if (!adjLists[a].contains(b)) adjLists[a].add(b)
            if (!adjLists[b].contains(a)) adjLists[b].add(a)
        }
        // Core Barracks 1..4 orthogonal corridors (strictly clear of walls)
        link(0, 1)
        link(1, 2); link(1, 3); link(1, 4)
        link(4, 5); link(4, 10)
        link(5, 6); link(5, 7)
        link(3, 9) // Barracks 2 door -> West Spine north-barracks junction (clear at Z=-6.2)

        // Barracks 5..10 dedicated corridors & West Barracks alley (X = -118)
        link(45, 46); link(45, 47); link(47, 48); link(45, 53)
        link(46, 53)
        link(53, 54); link(54, 55); link(55, 2)
        link(55, 56); link(56, 57); link(57, 6)
        link(57, 59); link(59, 58); link(58, 50); link(58, 61)
        link(5, 49); link(49, 50); link(49, 51); link(51, 52)

        // West Spine vertical links (X = -44)
        link(8, 48); link(48, 9); link(9, 10); link(10, 65); link(65, 52); link(52, 11)

        // Parade Ground West & Front pedestrian gateways (strictly Z >= 16.4, NEVER behind platform!)
        link(65, 66); link(52, 67); link(66, 67); link(67, 68); link(68, 40)
        link(11, 40); link(40, 17); link(17, 41); link(41, 21); link(17, 18)

        // Training Sector Spine & 5 Separated Training Facility Entries
        link(11, 12); link(12, 70); link(70, 61); link(61, 34)
        link(70, 71) // Commandos Gym North Entry
        link(12, 13); link(13, 14); link(13, 15); link(13, 73) // Endurance Track Entry
        link(14, 69) // Infantry Push-Up Zone Entry (west of Pull-Up Rig posts)
        link(15, 72) // Marksmanship Firing Range Entry (open east apron)
        // Wall/fence-safe route from Training West -> Aquatic Portal (replaces fence-cutting link(15, 37)!)
        link(15, 62); link(62, 63); link(63, 64); link(64, 37); link(37, 74)

        // Cross Avenues (North Z=-44, South Z=48) — ZERO cross-link behind the parade platform!
        link(27, 8); link(8, 16); link(16, 19); link(19, 28)
        link(11, 18); link(18, 21)

        // Central Soldier Rest Facility pedestrian walkways (from South Cross Ave Z=48)
        link(11, 42); link(18, 42); link(42, 43)

        // East Spine vertical links (X = +44)
        link(19, 20); link(20, 21)

        // Motor Pool, Maintenance Workshop, Medical Clinic, Canteen & Ballistic Gate
        // Route via east_spine_south (44,48) -> motor_pool_road (60,24) -> maint_road_east (86,24),
        // strictly clear of the South-East shipping container row (X=64.8..86.8, Z=29.6..32.4)
        link(20, 22); link(21, 22); link(21, 23)
        link(22, 75); link(75, 76)
        link(21, 24); link(23, 24); link(24, 77)
        link(23, 25); link(25, 26); link(26, 78)
        link(24, 25)
        link(21, 29); link(18, 29)
        link(28, 79)

        // North Industrial & Airfield Tower road links
        link(8, 30); link(16, 30); link(16, 31); link(19, 31); link(31, 32)
        link(23, 33); link(25, 33)

        // West Annex, Base Mosque Portal (Z=18) & West Annex Gate (replaces wall-grazing link(6, 36)!)
        link(59, 60); link(60, 36)
        link(34, 35); link(35, 36); link(35, 37); link(35, 92)

        // Separated Inbound (Z=58.5) & Outbound (Z=65.5) Logistics Complex links
        link(25, 38); link(38, 39); link(25, 44)

        // Night Security Perimeter, Main Gate & 4 Corner Watchtowers
        link(18, 80); link(80, 81)
        link(11, 82); link(82, 80); link(80, 83); link(83, 21)
        link(82, 84); link(84, 85); link(63, 84)
        link(83, 86); link(86, 87); link(86, 93); link(93, 94)
        link(27, 88); link(88, 89)
        link(28, 90); link(90, 91)

        for (i in nodes.indices) {
            this[i] = adjLists[i].toIntArray()
        }
    }

    // Per-NPC non-teleport stall detection state
    private data class StallTracker(var lastX: Float, var lastZ: Float, var stuckSec: Float)
    private val stallTrackers = HashMap<String, StallTracker>()

    fun allNodeIds(): List<String> = nodes.map { it.id }

    fun allNodes(): List<NavNode> = nodes

    /** Returns every undirected graph edge as `(nodeA, nodeB)` for geometry/collision validation tests. */
    fun allEdges(): List<Pair<NavNode, NavNode>> {
        val result = ArrayList<Pair<NavNode, NavNode>>()
        for (i in nodes.indices) {
            for (j in adjacency[i]) {
                if (j > i) result.add(nodes[i] to nodes[j])
            }
        }
        return result
    }

    fun clearStallTracker(npcId: String) {
        stallTrackers.remove(npcId)
    }

    fun resetAllStallTrackers() {
        stallTrackers.clear()
    }

    /**
     * Checks whether an NPC trying to navigate to `(destX, destZ)` has stalled for more than
     * [stallThresholdSec] seconds, and if so recalculates a fresh wall-safe pedestrian route
     * WITHOUT ever teleporting the NPC.
     */
    fun recalculatePedestrianRouteIfStalled(
        npc: NpcSoldier,
        destX: Float,
        destZ: Float,
        dt: Float,
        stallThresholdSec: Float = 1.8f,
        colliders: List<AABB> = emptyList()
    ): Boolean {
        val distToDest = hypot(destX - npc.x, destZ - npc.z)
        if (distToDest < 0.75f) {
            stallTrackers.remove(npc.id)
            return false
        }
        val tracker = stallTrackers.getOrPut(npc.id) { StallTracker(npc.x, npc.z, 0f) }
        val moved = hypot(npc.x - tracker.lastX, npc.z - tracker.lastZ)
        if (moved >= 0.25f) {
            tracker.lastX = npc.x
            tracker.lastZ = npc.z
            tracker.stuckSec = 0f
            return false
        }
        tracker.stuckSec += dt
        if (tracker.stuckSec >= stallThresholdSec) {
            tracker.stuckSec = 0f
            tracker.lastX = npc.x
            tracker.lastZ = npc.z
            npc.routeQueue.clear()
            if (distToDest < 4.8f && !isSegmentBlockedBySolidObstacle(npc.x, npc.z, destX, destZ, colliders)) {
                npc.routeQueue.addLast(destX to destZ)
            } else {
                val freshRoute = computePedestrianRoute(npc.x, npc.z, destX, destZ, colliders)
                npc.routeQueue.addAll(freshRoute)
            }
            return true
        }
        return false
    }

    /**
     * Computes a clean, wall-avoiding waypoint path along the base's navigation graph
     * from `(fromX, fromZ)` to `(toX, toZ)`.
     */
    fun computeRoadRoute(fromX: Float, fromZ: Float, toX: Float, toZ: Float): List<Pair<Float, Float>> =
        runDijkstra(
            fromX = fromX,
            fromZ = fromZ,
            toX = toX,
            toZ = toZ,
            vehiclesOnly = false,
            preferPedestrian = false,
            colliders = emptyList()
        )

    /**
     * Dedicated Pedestrian Pathfinding:
     * - Covers all 10 barracks, 5 training areas, workplaces, parade gateways, mosque, rest hall, and perimeter posts.
     * - Prefers dedicated pedestrian walkways over vehicle roads and shifts shared road-corridor waypoints onto
     *   safe sidewalk shoulders (`+/- 3.8m` lateral clearance from vehicle centerlines).
     * - Never routes behind the Parade Platform (`Z <= 10.3`) or across Swimming Pool water.
     */
    fun computePedestrianRoute(
        fromX: Float,
        fromZ: Float,
        toX: Float,
        toZ: Float,
        colliders: List<AABB> = emptyList()
    ): List<Pair<Float, Float>> {
        // Expanded Military Restaurant (base_canteen: cx=108, cz=70, W=44, D=22 -> X:86..130, Z:59..81)
        // has ONE North doorway at (108, 59). Route indoor exits AND entries via clear walkways & open staff passage!
        val startInCanteen = fromX in 86.2f..129.8f && fromZ in 59.1f..80.8f
        val goalInCanteen = toX in 86.2f..129.8f && toZ in 59.1f..80.8f
        if (startInCanteen && !goalInCanteen) {
            // Exact clear horizontal walkways midway between table rows at world Z = 64.0, 67.8, 71.6
            // and north wall (59.42) / serving counter (75.45): 1.45m clearance on both sides!
            val exitWaypoints = ArrayList<Pair<Float, Float>>(8)
            if (fromZ >= 74.9f) {
                // Behind the long stainless serving counter (world X: 92.45..125.55, Z: 74.89..76.01):
                // route cleanly through the open 4.1m kitchen staff passage at world X = 90.4f!
                exitWaypoints.add(fromX.coerceIn(89.2f, 126.5f) to 77.2f)
                exitWaypoints.add(90.4f to 77.2f)
                exitWaypoints.add(90.4f to 73.5f)
                exitWaypoints.add(108.0f to 73.5f)
            } else {
                val rowWalkways = floatArrayOf(62.0f, 65.9f, 69.7f, 73.5f)
                val bestAisleZ = rowWalkways.minBy { kotlin.math.abs(it - fromZ) }
                if (kotlin.math.abs(fromX - 108.0f) > 2.2f) {
                    exitWaypoints.add(fromX to bestAisleZ)
                    exitWaypoints.add(108.0f to bestAisleZ)
                }
            }
            exitWaypoints.add(108.0f to 60.4f)
            exitWaypoints.add(108.0f to 56.8f)
            exitWaypoints.addAll(computePedestrianRoute(108.0f, 56.8f, toX, toZ, colliders))
            return exitWaypoints
        }
        if (!startInCanteen && goalInCanteen) {
            val enterWaypoints = ArrayList<Pair<Float, Float>>(10)
            enterWaypoints.addAll(computePedestrianRoute(fromX, fromZ, 108.0f, 56.8f, colliders))
            enterWaypoints.add(108.0f to 60.4f)
            if (toZ >= 74.9f) {
                // Kitchen stations behind the serving counter: enter via wide central aisle -> open passage at X = 90.4!
                enterWaypoints.add(108.0f to 73.5f)
                enterWaypoints.add(90.4f to 73.5f)
                enterWaypoints.add(90.4f to 77.2f)
                enterWaypoints.add(toX.coerceIn(89.2f, 126.5f) to 77.2f)
            } else {
                val rowWalkways = floatArrayOf(62.0f, 65.9f, 69.7f, 73.5f)
                val bestAisleZ = rowWalkways.minBy { kotlin.math.abs(it - toZ) }
                enterWaypoints.add(108.0f to bestAisleZ)
                enterWaypoints.add(toX to bestAisleZ)
            }
            enterWaypoints.add(toX to toZ)
            return enterWaypoints
        }

        // Military Hospital (medical_clinic: cx=64, cz=67, W=24, D=15 -> X:52..76, Z:59.5..74.5)
        // has its unobstructed North doorway at (64.0, 59.5). Route hospital staff cleanly through the doorway!
        val startInHospital = fromX in 52.2f..75.8f && fromZ in 59.6f..74.4f
        val goalInHospital = toX in 52.2f..75.8f && toZ in 59.6f..74.4f
        if (startInHospital && !goalInHospital) {
            val exitWaypoints = ArrayList<Pair<Float, Float>>(6)
            if (fromZ > 64.4f) {
                exitWaypoints.add(64.0f to 66.2f)
            }
            exitWaypoints.add(64.0f to 62.2f)
            exitWaypoints.add(64.0f to 57.6f)
            exitWaypoints.addAll(computePedestrianRoute(64.0f, 57.6f, toX, toZ, colliders))
            return exitWaypoints
        }
        if (!startInHospital && goalInHospital) {
            val enterWaypoints = ArrayList<Pair<Float, Float>>(6)
            enterWaypoints.addAll(computePedestrianRoute(fromX, fromZ, 64.0f, 57.6f, colliders))
            enterWaypoints.add(64.0f to 61.8f)
            if (toZ > 64.4f) {
                // Open central clinic corridor clears Reception Desk (X:58.7..62.1, Z:63.1..64.2)
                enterWaypoints.add(64.0f to 66.2f)
            }
            enterWaypoints.add(toX to toZ)
            return enterWaypoints
        }

        // Swimming Pool compound is fully enclosed by a 2.0m security fence (X:-182..-152.8, Z:74..94)
        // with ONE controlled East Gate at X=-152.8, Z=84.0 (Z:81.7..86.3). Route strictly via the deck & East Gate!
        val startInPoolCompound = fromX in -182.6f..-152.5f && fromZ in 73.4f..94.6f
        val goalInPoolCompound = toX in -182.6f..-152.5f && toZ in 73.4f..94.6f
        if (startInPoolCompound && !goalInPoolCompound) {
            val exitWaypoints = ArrayList<Pair<Float, Float>>(6)
            val pool = WorldExpansionTownsBuilder.SWIMMING_POOL
            val effectiveEdge = when {
                fromX > pool.waterMaxX + 0.2f -> 3 // East deck
                fromX < pool.waterMinX - 0.2f -> 2 // West deck
                fromZ < pool.waterMinZ - 0.2f -> 0 // North deck
                fromZ > pool.waterMaxZ + 0.2f -> 1 // South deck
                else -> {
                    // Inside water basin: match exact nearest-edge pushout used by resolveAllObstacles
                    val dTop = kotlin.math.abs(fromZ - (pool.waterMinZ - 0.6f))
                    val dBot = kotlin.math.abs(fromZ - (pool.waterMaxZ + 0.6f))
                    val dLeft = kotlin.math.abs(fromX - (pool.waterMinX - 0.6f))
                    val dRight = kotlin.math.abs(fromX - (pool.waterMaxX + 0.6f))
                    when (minOf(dTop, dBot, dLeft, dRight)) {
                        dTop -> 0
                        dBot -> 1
                        dLeft -> 2
                        else -> 3
                    }
                }
            }
            when (effectiveEdge) {
                0 -> { // North deck -> East corner -> East gate (avoids NW hut if far west)
                    if (fromX < -176.2f) {
                        exitWaypoints.add(-178.4f to 91.2f)
                        exitWaypoints.add(-154.8f to 91.2f)
                    } else {
                        exitWaypoints.add(fromX.coerceIn(-175.5f, -155.2f) to 76.6f)
                        exitWaypoints.add(-154.8f to 76.6f)
                    }
                }
                1 -> { // South deck -> East corner -> East gate
                    exitWaypoints.add(fromX.coerceIn(-175.5f, -155.2f) to 91.2f)
                    exitWaypoints.add(-154.8f to 91.2f)
                }
                2 -> { // West deck -> South-West -> South deck -> East gate (clears NW hut)
                    exitWaypoints.add(-178.4f to 91.2f)
                    exitWaypoints.add(-154.8f to 91.2f)
                }
                else -> Unit // Already on East deck
            }
            exitWaypoints.add(-154.8f to 84.0f)
            exitWaypoints.add(-151.0f to 84.0f)
            val tail = computePedestrianRoute(-151.0f, 84.0f, toX, toZ, colliders)
            exitWaypoints.addAll(tail)
            return exitWaypoints
        }
        if (!startInPoolCompound && goalInPoolCompound) {
            val approach = ArrayList(computePedestrianRoute(fromX, fromZ, -151.0f, 84.0f, colliders))
            approach.add(-154.8f to 84.0f)
            when {
                toZ < 79.0f -> approach.add(-154.8f to 76.6f)
                toZ > 89.0f -> approach.add(-154.8f to 91.4f)
            }
            approach.add(toX to toZ)
            return approach
        }

        val baseRoute = runDijkstra(
            fromX = fromX,
            fromZ = fromZ,
            toX = toX,
            toZ = toZ,
            vehiclesOnly = false,
            preferPedestrian = true,
            colliders = colliders
        )
        if (baseRoute.size <= 1) return baseRoute
        val sidewalkRoute = ArrayList<Pair<Float, Float>>(baseRoute.size)
        for (idx in baseRoute.indices) {
            val pt = baseRoute[idx]
            val isEndpoint = idx == baseRoute.lastIndex
            if (isEndpoint) {
                sidewalkRoute.add(pt)
            } else {
                val x = pt.first
                val z = pt.second
                // Shift ONLY true vehicle-avenue waypoints onto safe sidewalk shoulders; leave portals/courtyards exact
                val shifted = when {
                    kotlin.math.abs(x) < 1.5f && z in -42f..46f && z >= 12f -> (x - 4.0f) to z
                    kotlin.math.abs(x - 44f) < 1.5f -> (x - 4.0f) to z
                    kotlin.math.abs(x + 44f) < 1.5f -> (x + 3.8f) to z
                    kotlin.math.abs(z - 48f) < 1.5f && x > -135f -> x to (z - 3.6f)
                    kotlin.math.abs(z + 44f) < 1.5f && x > -130f && x < 130f -> x to (z + 3.6f)
                    else -> pt
                }
                val safePt = if (isBehindParadePlatform(shifted.first, shifted.second) ||
                    isInsideSwimmingPoolWater(shifted.first, shifted.second)
                ) pt else shifted
                sidewalkRoute.add(safePt)
            }
        }
        return sidewalkRoute
    }

    /**
     * Strict Vehicle Road Routing using ONLY `vehicleAllowed == true` nodes during Dijkstra search
     * (completely excluding pedestrian courtyards, parade plaza, mosque, rest hall, and training areas).
     */
    fun computeVehicleRoadRoute(fromX: Float, fromZ: Float, toX: Float, toZ: Float): List<Pair<Float, Float>> {
        val raw = runDijkstra(
            fromX = fromX,
            fromZ = fromZ,
            toX = toX,
            toZ = toZ,
            vehiclesOnly = true,
            preferPedestrian = false,
            colliders = emptyList()
        )
        return raw.filterIndexed { idx, pt ->
            idx == raw.lastIndex || !isPedestrianOnlyZone(pt.first, pt.second)
        }.ifEmpty { listOf(toX to toZ) }
    }

    private fun runDijkstra(
        fromX: Float,
        fromZ: Float,
        toX: Float,
        toZ: Float,
        vehiclesOnly: Boolean,
        preferPedestrian: Boolean,
        colliders: List<AABB>
    ): List<Pair<Float, Float>> {
        val directDist = hypot(toX - fromX, toZ - fromZ)
        val directThreshold = if (colliders.isEmpty()) 4.5f else 6.5f
        if (directDist < directThreshold && !isSegmentBlockedBySolidObstacle(fromX, fromZ, toX, toZ, colliders)) {
            return listOf(toX to toZ)
        }

        val startIdx = nearestNodeIndex(fromX, fromZ, vehiclesOnly, colliders)
        val endIdx = nearestNodeIndex(toX, toZ, vehiclesOnly, colliders)

        if (startIdx == endIdx) {
            val n = nodes[startIdx]
            return if (hypot(n.x - fromX, n.z - fromZ) < 2.2f) {
                listOf(toX to toZ)
            } else {
                listOf(n.x to n.z, toX to toZ)
            }
        }

        val nCount = nodes.size
        val dist = FloatArray(nCount) { Float.POSITIVE_INFINITY }
        val prev = IntArray(nCount) { -1 }
        val visited = BooleanArray(nCount)
        dist[startIdx] = 0f

        for (step in 0 until nCount) {
            var u = -1
            var bestD = Float.POSITIVE_INFINITY
            for (i in 0 until nCount) {
                if (!visited[i] && dist[i] < bestD) {
                    bestD = dist[i]
                    u = i
                }
            }
            if (u == -1 || u == endIdx) break
            visited[u] = true
            val nu = nodes[u]
            for (v in adjacency[u]) {
                if (visited[v]) continue
                val nv = nodes[v]
                if (vehiclesOnly && !nv.vehicleAllowed) continue
                val rawLen = hypot(nv.x - nu.x, nv.z - nu.z)
                val weightFactor = if (preferPedestrian && nu.vehicleAllowed && nv.vehicleAllowed) 1.12f else 1.0f
                val nd = dist[u] + rawLen * weightFactor
                if (nd < dist[v]) {
                    dist[v] = nd
                    prev[v] = u
                }
            }
        }

        // Unreachable fallback (should never happen on connected graph)
        if (prev[endIdx] == -1 && startIdx != endIdx) {
            return listOf(nodes[startIdx].x to nodes[startIdx].z, nodes[endIdx].x to nodes[endIdx].z, toX to toZ)
        }

        val pathIndices = ArrayList<Int>()
        var cur = endIdx
        while (cur != -1) {
            pathIndices.add(cur)
            cur = prev[cur]
        }
        pathIndices.reverse()

        val result = ArrayList<Pair<Float, Float>>(pathIndices.size + 1)
        for ((idxPos, nodeIdx) in pathIndices.withIndex()) {
            val node = nodes[nodeIdx]
            if (idxPos == 0 && hypot(node.x - fromX, node.z - fromZ) < 2.0f) continue
            result.add(node.x to node.z)
        }
        val last = result.lastOrNull()
        if (last == null || hypot(last.first - toX, last.second - toZ) > 0.6f) {
            result.add(toX to toZ)
        }
        return result
    }

    /**
     * Tests whether the straight 2D ground segment `(ax, az) -> (bx, bz)` passes through any solid
     * ground-level AABB collider or the recessed swimming pool basin.
     */
    fun isSegmentBlockedBySolidObstacle(
        ax: Float,
        az: Float,
        bx: Float,
        bz: Float,
        colliders: List<AABB>
    ): Boolean {
        val len = hypot(bx - ax, bz - az)
        if (len < 0.05f) return false
        val samples = (len / 1.25f).toInt().coerceIn(2, 48)
        for (i in 1 until samples) {
            val t = i.toFloat() / samples.toFloat()
            val px = ax + (bx - ax) * t
            val pz = az + (bz - az) * t
            if (isInsideSwimmingPoolWater(px, pz)) return true
            for (box in colliders) {
                if (box.maxY < 0.45f || box.minY > 1.75f) continue
                if (px in (box.minX + 0.05f)..(box.maxX - 0.05f) &&
                    pz in (box.minZ + 0.05f)..(box.maxZ - 0.05f)
                ) {
                    return true
                }
            }
        }
        return false
    }

    /**
     * Returns true when `(x, z)` lies inside a strictly pedestrian-only zone (FULL Central Parade Ground,
     * Barracks internal courtyard, Base Mosque compound, Central Soldier Rest Facility, or Training facilities/pool).
     */
    fun isPedestrianOnlyZone(x: Float, z: Float): Boolean {
        // ENTIRE Central Parade Ground & Reviewing Stand strictly vehicle-restricted!
        if (x in -38f..38f && z in 2f..44f) return true
        // Barracks internal pedestrian courtyard
        if (x in -116f..-56f && z in -18f..20f) return true
        // Base Mosque compound & Ablution Courtyard (strictly pedestrian-only!)
        if (x in -182f..-150f && z in -4f..32f) return true
        // Central Soldier Rest Facility & shaded park
        if (x in -40f..-12f && z in 58f..100f) return true
        // Training facilities & Enclosed Swimming Pool Complex
        if (x in -184f..-148f && z in 72f..96f) return true
        if (x in -130f..-47f && z in 74f..106f) return true
        return false
    }

    /** Explicit Parade Ground vehicle-exclusion predicate shared by all traffic controllers. */
    fun isInsideParadeGroundVehicleRestriction(x: Float, z: Float): Boolean =
        x in -38f..38f && z in 3.5f..43.5f

    /**
     * Exclusion zone behind the raised Central Parade Platform (Z = 6.2).
     * Formation soldiers MUST NEVER route or gather behind the reviewing stand.
     */
    fun isBehindParadePlatform(x: Float, z: Float): Boolean =
        x in -22f..22f && z in 0.5f..8.0f

    /**
     * Deep Swimming Pool water basin exclusion for non-swimming pedestrians.
     */
    fun isInsideSwimmingPoolWater(x: Float, z: Float): Boolean =
        WorldExpansionTownsBuilder.SWIMMING_POOL.contains(x, z, margin = -0.35f)

    private fun nearestNodeIndex(
        x: Float,
        z: Float,
        vehiclesOnly: Boolean = false,
        colliders: List<AABB> = emptyList()
    ): Int {
        var bestUnblockedIdx = -1
        var bestUnblockedDistSq = Float.POSITIVE_INFINITY
        var bestAnyIdx = 0
        var bestAnyDistSq = Float.POSITIVE_INFINITY
        for (i in nodes.indices) {
            if (vehiclesOnly && !nodes[i].vehicleAllowed) continue
            val dx = nodes[i].x - x
            val dz = nodes[i].z - z
            val dSq = dx * dx + dz * dz
            if (dSq < bestAnyDistSq) {
                bestAnyDistSq = dSq
                bestAnyIdx = i
            }
            if (colliders.isNotEmpty() && dSq < bestUnblockedDistSq &&
                !isSegmentBlockedBySolidObstacle(x, z, nodes[i].x, nodes[i].z, colliders)
            ) {
                bestUnblockedDistSq = dSq
                bestUnblockedIdx = i
            }
        }
        return if (bestUnblockedIdx >= 0) bestUnblockedIdx else bestAnyIdx
    }

    /**
     * Triggers the specified building's interactive door open when an NPC approaches,
     * and returns `true` ONLY once the door has swung open enough (`openFraction >= 0.55f`)
     * for the NPC to pass cleanly through without clipping the closed leaf.
     */
    fun ensureDoorOpenForPassage(
        npc: NpcSoldier,
        doorId: String,
        doors: List<InteractiveDoor>,
        triggerRadius: Float = 5.4f
    ): Boolean {
        val door = doors.firstOrNull { it.id == doorId } ?: return true
        val d = door.distanceTo(npc.x, npc.z)
        if (d < triggerRadius && !door.isOpen) {
            door.isOpen = true
        }
        return !door.blocksMovement()
    }

    /**
     * Resolves a proposed `(candX, candZ)` against static wall/building/furniture colliders,
     * closed interactive doors, outdoor vehicles, and recessed pool water.
     */
    private fun resolveAllObstacles(
        candX: Float,
        candZ: Float,
        npcFeetY: Float,
        npcHeadY: Float,
        npcCollisionRadius: Float,
        colliders: List<AABB>,
        doors: List<InteractiveDoor>,
        vehicles: List<DrivableVehicle>,
        allowPoolWater: Boolean,
        outXZ: FloatArray
    ) {
        var nx = candX
        var nz = candZ
        val scratch = FloatArray(2)
        for (pass in 0..1) {
            for (box in colliders) {
                if (box.maxY < npcFeetY + 0.32f || box.minY > npcHeadY) continue
                if (box.pushOutCircleXZ(nx, nz, npcCollisionRadius, scratch)) {
                    nx = scratch[0]
                    nz = scratch[1]
                }
            }
            for (door in doors) {
                if (door.distanceTo(nx, nz) < 3.8f && !door.isOpen) {
                    door.isOpen = true
                }
                if (!door.blocksMovement()) continue
                if (door.closedCollider.pushOutCircleXZ(nx, nz, npcCollisionRadius, scratch)) {
                    nx = scratch[0]
                    nz = scratch[1]
                }
            }
        }
        if (npcFeetY < 0.35f) {
            for (veh in vehicles) {
                if (veh.worldColliderAabb().pushOutCircleXZ(nx, nz, 0.52f, scratch)) {
                    nx = scratch[0]
                    nz = scratch[1]
                }
            }
        }
        if (!allowPoolWater && isInsideSwimmingPoolWater(nx, nz)) {
            val pool = WorldExpansionTownsBuilder.SWIMMING_POOL
            val dLeft = kotlin.math.abs(nx - (pool.waterMinX - 0.6f))
            val dRight = kotlin.math.abs(nx - (pool.waterMaxX + 0.6f))
            val dTop = kotlin.math.abs(nz - (pool.waterMinZ - 0.6f))
            val dBot = kotlin.math.abs(nz - (pool.waterMaxZ + 0.6f))
            when (minOf(dLeft, dRight, dTop, dBot)) {
                dLeft -> nx = pool.waterMinX - 0.6f
                dRight -> nx = pool.waterMaxX + 0.6f
                dTop -> nz = pool.waterMinZ - 0.6f
                else -> nz = pool.waterMaxZ + 0.6f
            }
        }
        outXZ[0] = nx
        outXZ[1] = nz
    }

    /**
     * Moves an NPC toward `(tx, tz)` with FULL collision enforcement at all times:
     * - Static walls, buildings, and interior furniture (`colliders`)
     * - Closed interactive doors (`doors` where `blocksMovement() == true`)
     * - Drivable vehicles (`vehicles`, when outdoors)
     * - Soft NPC-to-NPC separation so soldiers never overlap
     *
     * Never disables wall collisions. Includes tangent corner-slide steering so NPCs smoothly
     * navigate around doorframes, furniture corners, and teammates without getting wedged.
     */
    fun moveNpcWithFullCollision(
        npc: NpcSoldier,
        tx: Float,
        tz: Float,
        dt: Float,
        speed: Float,
        soldiers: List<NpcSoldier>,
        colliders: List<AABB>,
        doors: List<InteractiveDoor>,
        vehicles: List<DrivableVehicle> = emptyList(),
        arrivalRadius: Float = 0.36f,
        npcCollisionRadius: Float = 0.34f,
        doorwayFunnelMode: Boolean = false,
        isMarching: Boolean = false,
        floorZones: List<EnterableFloorZone> = registeredFloorZones,
        allowPoolWater: Boolean = false
    ): Boolean {
        val dx = tx - npc.x
        val dz = tz - npc.z
        val dist = hypot(dx, dz)
        if (dist < arrivalRadius) {
            npc.speedMps = 0f
            npc.isCurrentlyMoving = false
            npc.y = sampleWorldGroundY(npc.x, npc.z, floorZones)
            return true
        }

        var dirX = dx / dist
        var dirZ = dz / dist

        // Soft NPC-to-NPC separation (attenuated in doorway funnel mode so queuing soldiers stay centered)
        var sepX = 0f
        var sepZ = 0f
        val sepRadiusSq = if (doorwayFunnelMode) 0.25f else 0.64f
        val sepMaxDist = if (doorwayFunnelMode) 0.50f else 0.80f
        val sepWeight = if (doorwayFunnelMode) 0.12f else 0.50f
        for (other in soldiers) {
            if (other === npc) continue
            if (other.nightState == NpcNightState.SLEEPING_IN_BED) continue
            if (other.role == NpcRole.HOSPITAL_PATIENT_BED) continue
            if (kotlin.math.abs(other.y - npc.y) > 1.3f) continue
            val ox = npc.x - other.x
            val oz = npc.z - other.z
            val dSq = ox * ox + oz * oz
            if (dSq in 0.0001f..sepRadiusSq) {
                val d = kotlin.math.sqrt(dSq)
                val push = (sepMaxDist - d) * 0.72f
                sepX += (ox / d) * push
                sepZ += (oz / d) * push
            }
        }
        val sepLen = hypot(sepX, sepZ)
        if (sepLen > 0.55f) {
            val scale = 0.55f / sepLen
            sepX *= scale
            sepZ *= scale
        }
        dirX += sepX * sepWeight
        dirZ += sepZ * sepWeight
        val dLen = hypot(dirX, dirZ).coerceAtLeast(0.001f)
        dirX /= dLen
        dirZ /= dLen

        val step = (speed * dt).coerceAtMost(dist)
        val npcFeetY = npc.y
        val npcHeadY = npc.y + 1.75f
        val resolved = FloatArray(2)

        resolveAllObstacles(
            candX = npc.x + dirX * step,
            candZ = npc.z + dirZ * step,
            npcFeetY = npcFeetY,
            npcHeadY = npcHeadY,
            npcCollisionRadius = npcCollisionRadius,
            colliders = colliders,
            doors = doors,
            vehicles = vehicles,
            allowPoolWater = allowPoolWater,
            outXZ = resolved
        )
        var nextX = resolved[0]
        var nextZ = resolved[1]
        var movedDist = hypot(nextX - npc.x, nextZ - npc.z)

        // Tangent corner-sliding fallback: if blocked directly by a corner/wall face, test +/-60deg tangents
        // with FULL collision resolution and pick the valid direction that preserves progress cleanly.
        if (movedDist < step * 0.22f && step > 0.01f) {
            val cosA = 0.5f   // cos(60deg)
            val sinA = 0.866f // sin(60deg)
            val leftX = dirX * cosA - dirZ * sinA
            val leftZ = dirX * sinA + dirZ * cosA
            val rightX = dirX * cosA + dirZ * sinA
            val rightZ = -dirX * sinA + dirZ * cosA

            val leftOut = FloatArray(2)
            resolveAllObstacles(
                npc.x + leftX * step, npc.z + leftZ * step,
                npcFeetY, npcHeadY, npcCollisionRadius, colliders, doors, vehicles, allowPoolWater, leftOut
            )
            val rightOut = FloatArray(2)
            resolveAllObstacles(
                npc.x + rightX * step, npc.z + rightZ * step,
                npcFeetY, npcHeadY, npcCollisionRadius, colliders, doors, vehicles, allowPoolWater, rightOut
            )
            val leftMoved = hypot(leftOut[0] - npc.x, leftOut[1] - npc.z)
            val rightMoved = hypot(rightOut[0] - npc.x, rightOut[1] - npc.z)
            val leftDistToTarget = hypot(tx - leftOut[0], tz - leftOut[1])
            val rightDistToTarget = hypot(tx - rightOut[0], tz - rightOut[1])
            val pickLeft = when {
                leftMoved > rightMoved + 0.02f -> true
                rightMoved > leftMoved + 0.02f -> false
                else -> leftDistToTarget <= rightDistToTarget
            }
            if (pickLeft && leftMoved > movedDist + 0.005f) {
                nextX = leftOut[0]
                nextZ = leftOut[1]
                movedDist = leftMoved
                dirX = leftX
                dirZ = leftZ
            } else if (!pickLeft && rightMoved > movedDist + 0.005f) {
                nextX = rightOut[0]
                nextZ = rightOut[1]
                movedDist = rightMoved
                dirX = rightX
                dirZ = rightZ
            }
        }

        npc.x = nextX
        npc.z = nextZ
        val targetGroundY = sampleWorldGroundY(npc.x, npc.z, floorZones)
        npc.y += (targetGroundY - npc.y) * (1f - exp(-18f * dt))
        if (kotlin.math.abs(npc.y - targetGroundY) < 0.012f) npc.y = targetGroundY

        npc.speedMps = if (dt > 0.0001f) movedDist / dt else 0f
        npc.isCurrentlyMoving = movedDist > 0.003f

        val desiredYaw = (atan2(dirX.toDouble(), dirZ.toDouble()) * (180.0 / PI)).toFloat()
        npc.yawDeg = lerpAngleDeg(npc.yawDeg, desiredYaw, 1f - exp(-9f * dt))

        if (npc.isCurrentlyMoving) {
            npc.walkPhase += movedDist * (if (isMarching) 3.15f else 3.55f)
            if (isMarching) {
                HumanoidPose.setMarching(
                    out = npc.pose,
                    phase = npc.walkPhase,
                    speedNorm = (npc.speedMps / 1.95f).coerceIn(0.45f, 1.0f),
                    holdingWeapon = npc.hasActiveWeapon
                )
            } else {
                HumanoidPose.setLocomotion(
                    out = npc.pose,
                    phase = npc.walkPhase,
                    speedNorm = (npc.speedMps / 2.2f).coerceIn(0.42f, 1f),
                    isSprinting = false,
                    isCrouching = false,
                    holdingWeapon = npc.hasActiveWeapon
                )
            }
        } else {
            HumanoidPose.setIdle(npc.pose, npc.walkPhase * 0.25f, npc.phaseOffset, npc.hasActiveWeapon)
        }
        return false
    }

    /**
     * Advances an NPC along its `routeQueue` using full wall & door collision enforcement.
     */
    fun followRouteWithFullCollision(
        npc: NpcSoldier,
        dt: Float,
        speed: Float,
        soldiers: List<NpcSoldier>,
        colliders: List<AABB>,
        doors: List<InteractiveDoor>,
        vehicles: List<DrivableVehicle> = emptyList(),
        arrivalRadius: Float = 0.42f,
        doorwayFunnelMode: Boolean = false,
        isMarching: Boolean = false,
        floorZones: List<EnterableFloorZone> = registeredFloorZones,
        allowPoolWater: Boolean = false
    ): Boolean {
        val next = npc.routeQueue.firstOrNull() ?: return true
        val effectiveArrival = if (npc.routeQueue.size > 1) {
            if (doorwayFunnelMode) maxOf(arrivalRadius, 0.55f) else maxOf(arrivalRadius, 1.35f)
        } else {
            arrivalRadius
        }
        val arrived = moveNpcWithFullCollision(
            npc = npc,
            tx = next.first,
            tz = next.second,
            dt = dt,
            speed = speed,
            soldiers = soldiers,
            colliders = colliders,
            doors = doors,
            vehicles = vehicles,
            arrivalRadius = effectiveArrival,
            doorwayFunnelMode = doorwayFunnelMode,
            isMarching = isMarching,
            floorZones = floorZones,
            allowPoolWater = allowPoolWater
        )
        if (arrived) {
            npc.routeQueue.removeFirstOrNull()
        }
        return npc.routeQueue.isEmpty()
    }

    fun normalizeAngleDeg(angle: Float): Float {
        var a = angle % 360f
        if (a > 180f) a -= 360f
        if (a <= -180f) a += 360f
        return a
    }

    fun shortestAngleDiffDeg(from: Float, to: Float): Float =
        normalizeAngleDeg(to - from)

    fun lerpAngleDeg(from: Float, to: Float, alpha: Float): Float =
        normalizeAngleDeg(from + shortestAngleDiffDeg(from, to) * alpha.coerceIn(0f, 1f))
}
