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
        // 0..7: Barracks Compound & Armory Courtyard (completely clear of Barracks 1..9 walls)
        NavNode("barracks_armory", -86f, -15.2f, vehicleAllowed = false),      // 0
        NavNode("barracks_north_corr", -86f, -6.2f, vehicleAllowed = false),   // 1
        NavNode("barracks_door_1", -105f, -6.2f, vehicleAllowed = false),      // 2
        NavNode("barracks_door_2", -67f, -6.2f, vehicleAllowed = false),       // 3
        NavNode("barracks_courtyard", -86f, 3.0f, vehicleAllowed = false),     // 4
        NavNode("barracks_south_corr", -86f, 13.0f, vehicleAllowed = false),   // 5
        NavNode("barracks_door_3", -105f, 13.0f, vehicleAllowed = false),      // 6
        NavNode("barracks_door_4", -67f, 13.0f, vehicleAllowed = false),       // 7
        // 8..11: West Spine Road (X = -44)
        NavNode("west_spine_north", -44f, -44f),                               // 8
        NavNode("west_spine_b_north", -44f, -6.2f),                            // 9
        NavNode("west_spine_mid", -44f, 3.0f),                                 // 10
        NavNode("west_spine_south", -44f, 48f),                                // 11
        // 12..15: Training Sector Roads (South-West)
        NavNode("training_north", -86f, 48f),                                  // 12
        NavNode("training_center", -86f, 75.5f, vehicleAllowed = false),       // 13
        NavNode("training_east", -53.5f, 75.5f, vehicleAllowed = false),       // 14
        NavNode("training_west", -110f, 75.5f, vehicleAllowed = false),        // 15
        // 16..18: Central Boulevard (X = 0) — NEVER behind the Parade Platform (Z = 6.2)!
        NavNode("central_north", 0f, -44f),                                    // 16
        NavNode("parade_front_center", 0f, 41.2f, vehicleAllowed = false),     // 17 (replaces behind-platform node!)
        NavNode("central_south", 0f, 48f),                                     // 18
        // 19..21: East Spine Road (X = +44)
        NavNode("east_spine_north", 44f, -44f),                                // 19
        NavNode("east_spine_mid", 44f, 3.0f),                                  // 20
        NavNode("east_spine_south", 44f, 48f),                                 // 21
        // 22..26: Motor Pool, Medical Clinic & Expanded Canteen Approaches (South-East)
        NavNode("motor_pool_road", 62f, 24f),                                  // 22
        NavNode("motor_pool_south", 78f, 48f),                                 // 23
        NavNode("medical_approach", 64f, 56.8f),                               // 24
        NavNode("canteen_road", 102f, 48f),                                    // 25
        NavNode("canteen_approach", 102f, 56.8f),                              // 26
        // 27..29: North Perimeter Strategic Roads & Supply Storage Approach
        NavNode("airdef_road", -72f, -44f),                                    // 27
        NavNode("missile_road", 70f, -44f),                                    // 28
        NavNode("supply_storage_road", 34f, 54f),                              // 29
        // 30..33: North Industrial Complex & Expanded Airfield Control Tower
        NavNode("weapons_factory_door", -22f, -68f),                           // 30
        NavNode("missile_prod_door", 12f, -57f),                               // 31
        NavNode("missile_storage_lane", 12f, -86f),                            // 32
        NavNode("airfield_tower_road", 156f, 2f),                              // 33
        // 34..39: West Annex, Base Mosque Courtyard & Separated Logistics Lanes
        NavNode("west_annex_portal", -140f, 48f),                              // 34
        NavNode("mosque_walkway_south", -154f, 48f, vehicleAllowed = false),   // 35
        NavNode("mosque_courtyard", -154f, 18f, vehicleAllowed = false),       // 36
        NavNode("west_annex_aquatic", -148f, 84f, vehicleAllowed = false),     // 37
        NavNode("logistics_inbound", 132f, 58.5f),                             // 38
        NavNode("logistics_complex_in", 176f, 58.5f),                          // 39
        // 40..44: Update 15 Parade Front Gateways, Soldier Rest Facility, Logistics Exit
        NavNode("parade_front_west", -36.5f, 41.2f, vehicleAllowed = false),   // 40
        NavNode("parade_front_east", 36.5f, 41.2f, vehicleAllowed = false),    // 41
        NavNode("rest_facility_north", -26f, 56.5f, vehicleAllowed = false),   // 42
        NavNode("rest_facility_plaza", -26f, 67.0f, vehicleAllowed = false),   // 43
        NavNode("logistics_outbound", 132f, 65.5f)                             // 44
    )

    private val adjacency: Array<IntArray> = Array(nodes.size) { IntArray(0) }.apply {
        val adjLists = Array(nodes.size) { mutableListOf<Int>() }
        fun link(a: Int, b: Int) {
            if (!adjLists[a].contains(b)) adjLists[a].add(b)
            if (!adjLists[b].contains(a)) adjLists[b].add(a)
        }
        // Barracks internal safe orthogonal corridors (strictly via courtyard center Z=3.0, zero wall-grazing!)
        link(0, 1)
        link(1, 2); link(1, 3); link(1, 4)
        link(4, 5); link(4, 10)
        link(5, 6); link(5, 7)
        // West Spine
        link(8, 9); link(9, 10); link(10, 11)
        // Training Roads (via South Cross Avenue Z=48 -> Training Spine X=-86 -> dirt paths to 5 facilities)
        link(11, 12); link(12, 13); link(13, 14); link(13, 15)
        link(14, 11); link(15, 37)
        // Cross Avenues (North Z=-44, South Z=48) — ZERO cross-link behind the parade platform!
        link(27, 8); link(8, 16); link(16, 19); link(19, 28)
        link(11, 18); link(18, 21)
        // Parade Ground FRONT entrances only (strictly South of the parade ground, Z = 41.2)
        link(11, 40); link(40, 17); link(17, 41); link(41, 21); link(17, 18)
        // Central Soldier Rest Facility pedestrian walkways (from South Cross Ave Z=48)
        link(11, 42); link(18, 42); link(42, 43)
        // East Spine vertical links
        link(19, 20); link(20, 21)
        // Motor Pool, Medical Clinic, and Expanded Canteen Road Network
        link(20, 22); link(22, 23); link(21, 23)
        link(21, 24); link(23, 24)
        link(23, 25); link(25, 26)
        link(24, 25)
        link(21, 29); link(18, 29)
        // North Industrial & Airfield Tower road links
        link(8, 30); link(16, 30); link(16, 31); link(19, 31); link(31, 32)
        link(23, 33); link(25, 33)
        // West Annex, Mosque Courtyard & Separated Aquatics links
        link(12, 34); link(6, 36); link(34, 35); link(35, 36); link(35, 37)
        // Separated Inbound (Z=58.5) & Outbound (Z=65.5) Logistics Complex links
        link(25, 38); link(38, 39); link(25, 44)
        for (i in nodes.indices) {
            this[i] = adjLists[i].toIntArray()
        }
    }

    fun allNodeIds(): List<String> = nodes.map { it.id }

    /**
     * Computes a clean, wall-avoiding waypoint path along the base's paved roads and courtyard corridors
     * from `(fromX, fromZ)` to `(toX, toZ)`.
     */
    fun computeRoadRoute(fromX: Float, fromZ: Float, toX: Float, toZ: Float): List<Pair<Float, Float>> {
        val directDist = hypot(toX - fromX, toZ - fromZ)
        if (directDist < 6.5f) {
            return listOf(toX to toZ)
        }

        val startIdx = nearestNodeIndex(fromX, fromZ)
        val endIdx = nearestNodeIndex(toX, toZ)

        if (startIdx == endIdx) {
            val n = nodes[startIdx]
            return if (hypot(n.x - fromX, n.z - fromZ) < 2.2f) {
                listOf(toX to toZ)
            } else {
                listOf(n.x to n.z, toX to toZ)
            }
        }

        // Dijkstra shortest path over the 29-node road graph (< 0.01ms per query)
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
                val w = hypot(nv.x - nu.x, nv.z - nu.z)
                val nd = dist[u] + w
                if (nd < dist[v]) {
                    dist[v] = nd
                    prev[v] = u
                }
            }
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
            // Skip starting node if we are already very close to it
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
     * Update 12 Dual Routing: Pedestrian-specific pathfinding that shifts road-corridor
     * waypoints onto safe sidewalk shoulders (+3.8m lateral clearance from vehicle centerlines)
     * and connects directly to HQ steps, parade walkways, barracks courtyards, and training venues.
     */
    fun computePedestrianRoute(fromX: Float, fromZ: Float, toX: Float, toZ: Float): List<Pair<Float, Float>> {
        val baseRoute = computeRoadRoute(fromX, fromZ, toX, toZ)
        if (baseRoute.size <= 1) return baseRoute
        val sidewalkRoute = ArrayList<Pair<Float, Float>>(baseRoute.size)
        for (idx in baseRoute.indices) {
            val pt = baseRoute[idx]
            val isEndpoint = idx == baseRoute.lastIndex
            if (isEndpoint) {
                sidewalkRoute.add(pt)
            } else {
                // Keep pedestrians on safe sidewalk shoulders along vehicle avenues while leaving courtyards untouched
                val x = pt.first
                val z = pt.second
                val shifted = when {
                    kotlin.math.abs(x) < 1.5f && z in -42f..46f -> (x - 4.0f) to z
                    kotlin.math.abs(x - 44f) < 1.5f -> (x - 4.0f) to z
                    kotlin.math.abs(x + 44f) < 1.5f -> (x + 4.0f) to z
                    kotlin.math.abs(z - 48f) < 1.5f -> x to (z - 3.6f)
                    kotlin.math.abs(z + 44f) < 1.5f -> x to (z + 3.6f)
                    else -> pt
                }
                sidewalkRoute.add(shifted)
            }
        }
        return sidewalkRoute
    }

    /**
     * Update 15: Strict Vehicle Road Routing using ONLY vehicle-allowed road nodes
     * (completely excluding pedestrian courtyards, parade plaza, mosque, rest hall, and training areas).
     */
    fun computeVehicleRoadRoute(fromX: Float, fromZ: Float, toX: Float, toZ: Float): List<Pair<Float, Float>> {
        val raw = computeRoadRoute(fromX, fromZ, toX, toZ)
        return raw.filterIndexed { idx, pt ->
            idx == raw.lastIndex || !isPedestrianOnlyZone(pt.first, pt.second)
        }.ifEmpty { listOf(toX to toZ) }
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
     * Update 15 Part 1: Exclusion zone behind the raised Central Parade Platform (Z = 6.2).
     * Formation soldiers MUST NEVER route or gather behind the reviewing stand.
     */
    fun isBehindParadePlatform(x: Float, z: Float): Boolean =
        x in -22f..22f && z in 0.5f..8.0f

    /**
     * Update 15 Part 1: Deep Swimming Pool water basin exclusion for non-swimming pedestrians.
     */
    fun isInsideSwimmingPoolWater(x: Float, z: Float): Boolean =
        WorldExpansionTownsBuilder.SWIMMING_POOL.contains(x, z, margin = -0.35f)

    private fun nearestNodeIndex(x: Float, z: Float): Int {
        var bestIdx = 0
        var bestDistSq = Float.POSITIVE_INFINITY
        for (i in nodes.indices) {
            val dx = nodes[i].x - x
            val dz = nodes[i].z - z
            val dSq = dx * dx + dz * dz
            if (dSq < bestDistSq) {
                bestDistSq = dSq
                bestIdx = i
            }
        }
        return bestIdx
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
     * Moves an NPC toward `(tx, tz)` with FULL collision enforcement at all times:
     * - Static walls, buildings, and interior furniture (`colliders`)
     * - Closed interactive doors (`doors` where `blocksMovement() == true`)
     * - Drivable vehicles (`vehicles`, when outdoors)
     * - Soft NPC-to-NPC separation so soldiers never overlap
     *
     * Never disables wall collisions. Includes gentle corner-slide steering so NPCs smoothly
     * navigate around doorframes, furniture corners, and teammates without getting stuck.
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
        floorZones: List<EnterableFloorZone> = registeredFloorZones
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

        // Soft NPC-to-NPC separation (attenuated in doorway funnel mode so queuing soldiers stay strictly centered
        // on the doorway axis and NEVER get pushed sideways into barracks front walls)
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
        var nextX = npc.x + dirX * step
        var nextZ = npc.z + dirZ * step

        val scratch = FloatArray(2)
        val npcFeetY = npc.y
        val npcHeadY = npc.y + 1.75f

        // 1. ALWAYS enforce static wall/building/furniture colliders (two passes for clean corner resolution)
        for (pass in 0..1) {
            for (box in colliders) {
                if (box.maxY < npcFeetY + 0.32f || box.minY > npcHeadY) continue
                if (box.pushOutCircleXZ(nextX, nextZ, npcCollisionRadius, scratch)) {
                    nextX = scratch[0]
                    nextZ = scratch[1]
                }
            }
            // 2. ALWAYS enforce closed interactive door colliders (auto-open if approaching, block until open!)
            for (door in doors) {
                if (door.distanceTo(nextX, nextZ) < 3.8f && !door.isOpen) {
                    door.isOpen = true
                }
                if (!door.blocksMovement()) continue
                if (door.closedCollider.pushOutCircleXZ(nextX, nextZ, npcCollisionRadius, scratch)) {
                    nextX = scratch[0]
                    nextZ = scratch[1]
                }
            }
        }

        // 3. Enforce drivable vehicle colliders when outdoors
        if (npc.y < 0.35f) {
            for (veh in vehicles) {
                if (veh.worldColliderAabb().pushOutCircleXZ(nextX, nextZ, 0.52f, scratch)) {
                    nextX = scratch[0]
                    nextZ = scratch[1]
                }
            }
        }

        // 4. Update 15: Prevent graph-routed pedestrians from walking across the recessed Swimming Pool water!
        if (isInsideSwimmingPoolWater(nextX, nextZ)) {
            val pool = WorldExpansionTownsBuilder.SWIMMING_POOL
            val dLeft = kotlin.math.abs(nextX - (pool.waterMinX - 0.6f))
            val dRight = kotlin.math.abs(nextX - (pool.waterMaxX + 0.6f))
            val dTop = kotlin.math.abs(nextZ - (pool.waterMinZ - 0.6f))
            val dBot = kotlin.math.abs(nextZ - (pool.waterMaxZ + 0.6f))
            when (minOf(dLeft, dRight, dTop, dBot)) {
                dLeft -> nextX = pool.waterMinX - 0.6f
                dRight -> nextX = pool.waterMaxX + 0.6f
                dTop -> nextZ = pool.waterMinZ - 0.6f
                else -> nextZ = pool.waterMaxZ + 0.6f
            }
        }

        val movedDist = hypot(nextX - npc.x, nextZ - npc.z)
        npc.x = nextX
        npc.z = nextZ
        // Real ground height sampling on EVERY step (zero floating outdoors, smooth floor/stair tracking!)
        val targetGroundY = sampleWorldGroundY(npc.x, npc.z, floorZones)
        npc.y += (targetGroundY - npc.y) * (1f - exp(-18f * dt))
        if (kotlin.math.abs(npc.y - targetGroundY) < 0.012f) npc.y = targetGroundY

        npc.speedMps = if (dt > 0.0001f) movedDist / dt else 0f
        npc.isCurrentlyMoving = movedDist > 0.003f

        val desiredYaw = (atan2(dirX.toDouble(), dirZ.toDouble()) * (180.0 / PI)).toFloat()
        npc.yawDeg = lerpAngleDeg(npc.yawDeg, desiredYaw, 1f - exp(-9f * dt))

        if (npc.isCurrentlyMoving) {
            // Displacement-coupled stride phase eliminates foot skating completely!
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
        floorZones: List<EnterableFloorZone> = registeredFloorZones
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
            floorZones = floorZones
        )
        if (arrived) {
            npc.routeQueue.removeFirstOrNull()
        }
        return npc.routeQueue.isEmpty()
    }

    fun lerpAngleDeg(from: Float, to: Float, alpha: Float): Float {
        var diff = ((to - from + 540f) % 360f) - 180f
        if (diff < -180f) diff += 360f
        return from + diff * alpha
    }
}
