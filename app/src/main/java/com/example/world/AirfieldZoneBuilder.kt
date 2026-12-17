package com.example.world

import com.example.engine.AABB
import com.example.engine.LodTier
import com.example.engine.MaterialType
import com.example.engine.MeshBuilder
import com.example.engine.SectorRenderChunk
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Phase 09 New Military Airfield Zone (SEC-K).
 * Placed cleanly adjacent to the East Perimeter (X: 146..226, Z: -10..+64),
 * connected seamlessly to the base road network via the East Service Access Portal (Z = 48),
 * preserving 100% of existing locked buildings, roads, and compound zones.
 *
 * Includes:
 * - Main tarmac apron, taxiway connector, and painted ground markings
 * - Illuminated Helipad 01 with crisp "H" marking & 8 perimeter landing lights
 * - 2 Aircraft Parking Aprons with yellow guide lines & parked static utility transport aircraft on Pad 02
 * - Open-front Aircraft Maintenance Shelter with tool racks & overhead lighting
 * - Flight Ops Control Booth & Personnel Waiting Pavilion with signage
 * - Perimeter safety barriers, floodlight masts, and ground crew work areas
 */
object AirfieldZoneBuilder {
    const val AIRFIELD_MIN_X = 146f
    const val AIRFIELD_MAX_X = 226f
    const val AIRFIELD_MIN_Z = -10f
    const val AIRFIELD_MAX_Z = 64f

    const val HELIPAD_X = 192f
    const val HELIPAD_Z = 18f
    const val PARKING_PAD_1_X = 172f
    const val PARKING_PAD_1_Z = 46f
    const val PARKING_PAD_2_X = 204f
    const val PARKING_PAD_2_Z = 46f

    fun buildAirfieldChunk(colliders: MutableList<AABB>): SectorRenderChunk {
        val mb = MeshBuilder("area_k_military_airfield")

        // 1. Compacted Airfield Gravel Pad & Heavy Tarmac Apron (Y = 0.03f..0.055f)
        mb.addGroundQuad(186f, 0.025f, 27f, 84f, 78f, MaterialType.TERRAIN_GROUND, Palette.GRAVEL_PAD[0], Palette.GRAVEL_PAD[1], Palette.GRAVEL_PAD[2], 0f, 10f)
        mb.addGroundQuad(188f, 0.05f, 27f, 72f, 66f, MaterialType.ASPHALT, Palette.ASPHALT_ROAD[0], Palette.ASPHALT_ROAD[1], Palette.ASPHALT_ROAD[2], 0f, 8f)
        // Seamless connector taxiway from East Perimeter Patrol Road (X=131) through East Gate (X=140) into Airfield Apron (X=154)
        mb.addGroundQuad(143f, 0.052f, 48f, 24f, 11.5f, MaterialType.ASPHALT, Palette.ASPHALT_ROAD[0], Palette.ASPHALT_ROAD[1], Palette.ASPHALT_ROAD[2], 0f, 5f)
        mb.addGroundQuad(143f, 0.075f, 48f, 22f, 0.20f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 3f, LodTier.DETAIL)

        // 2. Primary Illuminated Helicopter Landing Pad (Helipad 01 at X=192, Z=18)
        mb.addGroundQuad(HELIPAD_X, 0.062f, HELIPAD_Z, 24f, 24f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 4f)
        // Yellow octagonal/circular border markings + bold white/yellow "H"
        val ringSegs = 16
        val ringR = 9.4f
        for (i in 0 until ringSegs) {
            val a = (i.toFloat() / ringSegs) * (2.0 * PI)
            val rx = HELIPAD_X + cos(a).toFloat() * ringR
            val rz = HELIPAD_Z + sin(a).toFloat() * ringR
            val deg = (a * 180.0 / PI).toFloat()
            mb.addGroundQuad(rx, 0.082f, rz, 0.55f, 3.4f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], -deg, 1f, LodTier.DETAIL)
        }
        // Crisp "H" emblem at Helipad center
        mb.addGroundQuad(HELIPAD_X - 2.6f, 0.086f, HELIPAD_Z, 1.05f, 7.6f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)
        mb.addGroundQuad(HELIPAD_X + 2.6f, 0.086f, HELIPAD_Z, 1.05f, 7.6f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)
        mb.addGroundQuad(HELIPAD_X, 0.086f, HELIPAD_Z, 5.2f, 1.05f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)

        // 8 Glowing Perimeter Helipad Beacon Lights (flush landing fixtures)
        for (i in 0 until 8) {
            val a = (i.toFloat() / 8f) * (2.0 * PI)
            val lx = HELIPAD_X + cos(a).toFloat() * 10.6f
            val lz = HELIPAD_Z + sin(a).toFloat() * 10.6f
            mb.addBox(lx, 0.06f, lz, 0.42f, 0.16f, 0.42f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(lx, 0.22f, lz, 0.24f, 0.14f, 0.24f, MaterialType.EMISSIVE_LIGHT, 0.20f, 0.94f, 0.82f, 0f, 1f, LodTier.DETAIL)
        }

        // 3. Aircraft Parking Positions (Pad 01 & Pad 02) with Yellow Taxi & Safety Lines
        for (px in floatArrayOf(PARKING_PAD_1_X, PARKING_PAD_2_X)) {
            mb.addGroundQuad(px, 0.062f, PARKING_PAD_1_Z, 24f, 18f, MaterialType.CONCRETE_PAVED, Palette.PAVEMENT_SLAB[0], Palette.PAVEMENT_SLAB[1], Palette.PAVEMENT_SLAB[2], 0f, 4f)
            // Parking bay guide rectangle + nosewheel T-line
            mb.addGroundQuad(px, 0.082f, PARKING_PAD_1_Z - 8.4f, 22f, 0.24f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)
            mb.addGroundQuad(px, 0.082f, PARKING_PAD_1_Z + 8.4f, 22f, 0.24f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)
            mb.addGroundQuad(px, 0.082f, PARKING_PAD_1_Z, 0.24f, 14f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, LodTier.DETAIL)
            mb.addGroundQuad(px, 0.082f, PARKING_PAD_1_Z - 3.6f, 4.4f, 0.30f, MaterialType.MARKING_PAINT, Palette.MARKING_WHITE[0], Palette.MARKING_WHITE[1], Palette.MARKING_WHITE[2], 0f, 2f, LodTier.DETAIL)
        }

        // Parked Fictional Utility Transport Aircraft on Parking Pad 02 (high-wing twin-turboprop silhouette, purely visual)
        addParkedUtilityAircraft(mb, colliders, PARKING_PAD_2_X, PARKING_PAD_2_Z)

        // 4. Open-Front Aircraft Maintenance Shelter & Tool Area (North-West Airfield: X=164, Z=2)
        val hangX = 164f
        val hangZ = 2f
        mb.addGroundQuad(hangX, 0.065f, hangZ, 18f, 15f, MaterialType.CONCRETE_PAVED, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], 0f, 4f)
        // Rear steel wall + side columns + corrugated arched maintenance roof
        mb.addBox(hangX, 0.06f, hangZ - 6.8f, 17.6f, 5.8f, 0.45f, MaterialType.METAL_CORRUGATED, Palette.HANGAR_STEEL[0], Palette.HANGAR_STEEL[1], Palette.HANGAR_STEEL[2], 0f, 3f)
        mb.addBox(hangX - 8.6f, 0.06f, hangZ, 0.45f, 5.8f, 13.8f, MaterialType.METAL_CORRUGATED, Palette.HANGAR_STEEL[0], Palette.HANGAR_STEEL[1], Palette.HANGAR_STEEL[2], 0f, 3f)
        mb.addBox(hangX + 8.6f, 0.06f, hangZ, 0.45f, 5.8f, 13.8f, MaterialType.METAL_CORRUGATED, Palette.HANGAR_STEEL[0], Palette.HANGAR_STEEL[1], Palette.HANGAR_STEEL[2], 0f, 3f)
        mb.addBox(hangX, 5.86f, hangZ, 18.4f, 0.48f, 14.8f, MaterialType.METAL_CORRUGATED, Palette.HANGAR_ROOF[0], Palette.HANGAR_ROOF[1], Palette.HANGAR_ROOF[2], 0f, 4f)
        // Overhead bay floodlights + tool benches inside shelter
        for (lx in floatArrayOf(hangX - 4.5f, hangX, hangX + 4.5f)) {
            mb.addBox(lx, 5.65f, hangZ, 1.4f, 0.14f, 0.55f, MaterialType.EMISSIVE_LIGHT, Palette.LAMP_COOL[0], Palette.LAMP_COOL[1], Palette.LAMP_COOL[2], 0f, 1f, LodTier.DETAIL)
        }
        mb.addBox(hangX - 4.2f, 0.06f, hangZ - 5.2f, 3.6f, 0.96f, 0.95f, MaterialType.METAL_PAINTED, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1.5f, LodTier.DETAIL)
        mb.addBox(hangX + 3.6f, 0.06f, hangZ - 5.2f, 3.2f, 1.10f, 0.95f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 1.5f, LodTier.DETAIL)
        colliders.add(AABB(hangX - 9.0f, 0f, hangZ - 7.2f, hangX + 9.0f, 6.4f, hangZ - 6.3f))
        colliders.add(AABB(hangX - 9.0f, 0f, hangZ - 7.0f, hangX - 8.2f, 6.4f, hangZ + 7.0f))
        colliders.add(AABB(hangX + 8.2f, 0f, hangZ - 7.0f, hangX + 9.0f, 6.4f, hangZ + 7.0f))

        // 5. Flight Operations Control Booth & Personnel Waiting Shelter (X=157, Z=26)
        val opsX = 157f
        val opsZ = 26f
        mb.addBox(opsX, 0f, opsZ, 6.2f, 0.25f, 12.6f, MaterialType.CONCRETE, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], 0f, 3f)
        // Flight Ops Control Cabin (north half of platform)
        mb.addBox(opsX, 0.25f, opsZ - 3.0f, 4.8f, 1.25f, 5.2f, MaterialType.CONCRETE, Palette.CONCRETE_SAND[0], Palette.CONCRETE_SAND[1], Palette.CONCRETE_SAND[2], 0f, 2.5f)
        mb.addBox(opsX, 1.50f, opsZ - 3.0f, 4.65f, 1.55f, 5.05f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
        mb.addBox(opsX, 3.05f, opsZ - 3.0f, 5.4f, 0.36f, 5.8f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 2.5f)
        mb.addBox(opsX, 3.41f, opsZ - 3.0f, 0.28f, 1.85f, 0.28f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, LodTier.DETAIL)
        mb.addBox(opsX, 5.26f, opsZ - 3.0f, 0.32f, 0.32f, 0.32f, MaterialType.EMISSIVE_LIGHT, Palette.BEACON_RED[0], Palette.BEACON_RED[1], Palette.BEACON_RED[2], 0f, 1f, LodTier.DETAIL)
        colliders.add(AABB(opsX - 2.6f, 0f, opsZ - 5.8f, opsX + 2.6f, 3.8f, opsZ - 0.2f))

        // Open-Air Personnel Waiting Canopy & Benches (south half of platform)
        mb.addBox(opsX, 2.85f, opsZ + 3.2f, 4.6f, 0.22f, 5.4f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2f)
        for (px in floatArrayOf(opsX - 2.0f, opsX + 2.0f)) {
            for (pz in floatArrayOf(opsZ + 0.9f, opsZ + 5.5f)) {
                mb.addBox(px, 0.25f, pz, 0.18f, 2.6f, 0.18f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, LodTier.DETAIL)
            }
        }
        // Waiting benches
        mb.addBox(opsX - 0.8f, 0.25f, opsZ + 3.2f, 0.65f, 0.52f, 3.8f, MaterialType.METAL_PAINTED, 0.48f, 0.34f, 0.22f, 0f, 1.5f, LodTier.DETAIL)
        mb.addBox(opsX + 0.8f, 0.25f, opsZ + 3.2f, 0.65f, 0.52f, 3.8f, MaterialType.METAL_PAINTED, 0.48f, 0.34f, 0.22f, 0f, 1.5f, LodTier.DETAIL)

        // Windsock Mast beside Helipad
        mb.addCylinderY(207f, 0f, 6f, 0.12f, 0.08f, 6.2f, 8, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2])
        mb.addCylinderHorizontal(207.8f, 5.9f, 6f, 0.28f, 1.6f, 8, 90f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2])

        // 6. Airfield Perimeter Floodlight Masts, Safety Barriers & Entrance Signage
        for (lz in floatArrayOf(-4f, 26f, 56f)) {
            ArchitecturalModules.addStreetlight(mb, 222.5f, lz, -90f, height = 9.2f)
        }
        for (lx in floatArrayOf(154f, 186f, 214f)) {
            ArchitecturalModules.addStreetlight(mb, lx, -6.5f, 0f, height = 9.0f)
            ArchitecturalModules.addStreetlight(mb, lx, 60.5f, 180f, height = 9.0f)
        }
        // Jersey safety barriers along Airfield outer East/North/South edges
        for (i in 0..8) {
            val bx = 152f + i * 8.4f
            ArchitecturalModules.addJerseyBarrier(mb, colliders, bx, -8.5f, 0f, 4.2f, striped = (i % 2 == 0))
            ArchitecturalModules.addJerseyBarrier(mb, colliders, bx, 62.5f, 0f, 4.2f, striped = (i % 2 == 0))
        }
        for (j in 0..7) {
            val bz = -2f + j * 8.6f
            ArchitecturalModules.addJerseyBarrier(mb, colliders, 224.5f, bz, 90f, 4.2f, striped = (j % 2 == 0))
        }
        // Airfield Entrance Portal Sign at East Access Connector (X = 148, Z = 41.5 & 54.5)
        ArchitecturalModules.addRoadSign(mb, 148.5f, 41.5f, -90f, Palette.OLIVE_DRAB)
        ArchitecturalModules.addRoadSign(mb, 148.5f, 54.5f, -90f, Palette.MARKING_YELLOW)

        // Parked Fuel / Ground Power Carts near Maintenance Bay
        mb.addBox(176.5f, 0.30f, 4.0f, 1.5f, 1.05f, 2.6f, MaterialType.METAL_PAINTED, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1.5f, LodTier.DETAIL)
        mb.addCylinderHorizontal(176.5f, 1.48f, 4.0f, 0.44f, 2.1f, 10, 0f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2])
        colliders.add(AABB(175.4f, 0f, 2.5f, 177.6f, 2.0f, 5.5f))

        return mb.buildAndUpload()
    }

    /**
     * Static parked fictional twin-turboprop military transport aircraft on Apron Pad 02 (purely visual).
     */
    private fun addParkedUtilityAircraft(mb: MeshBuilder, colliders: MutableList<AABB>, cx: Float, cz: Float) {
        val fuselage = Palette.CONCRETE_MID
        val dark = Palette.STEEL_DARK
        val olive = Palette.OLIVE_DARK
        // Main fuselage tube (oriented along Z, nose pointing North -Z toward helipad)
        mb.addCylinderHorizontal(cx, 2.15f, cz, 1.25f, 11.4f, 12, 0f, MaterialType.METAL_PAINTED, fuselage[0], fuselage[1], fuselage[2])
        // Nose cone + cockpit windshield band
        mb.addBox(cx, 1.55f, cz - 6.2f, 1.65f, 1.25f, 1.6f, MaterialType.METAL_PAINTED, olive[0], olive[1], olive[2], 0f, 2f)
        mb.addBox(cx, 2.25f, cz - 5.55f, 1.52f, 0.62f, 0.95f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
        // High main wing spanning X (±8.2m)
        mb.addBox(cx, 3.22f, cz - 0.6f, 16.4f, 0.28f, 2.35f, MaterialType.METAL_PAINTED, fuselage[0] * 0.95f, fuselage[1] * 0.95f, fuselage[2] * 0.95f, 0f, 3f)
        // Twin engine nacelles & propeller spinners on wings
        for (sx in floatArrayOf(-3.8f, 3.8f)) {
            mb.addCylinderHorizontal(cx + sx, 3.05f, cz - 1.3f, 0.44f, 2.4f, 10, 0f, MaterialType.METAL_PAINTED, olive[0], olive[1], olive[2])
            mb.addBox(cx + sx, 2.98f, cz - 2.65f, 2.1f, 0.14f, 0.08f, MaterialType.METAL_PAINTED, dark[0], dark[1], dark[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(cx + sx, 2.02f, cz - 2.65f, 0.14f, 2.1f, 0.08f, MaterialType.METAL_PAINTED, dark[0], dark[1], dark[2], 0f, 1f, LodTier.DETAIL)
        }
        // Vertical tail fin & horizontal tailplane
        mb.addBox(cx, 2.85f, cz + 5.1f, 0.30f, 3.1f, 2.2f, MaterialType.METAL_PAINTED, olive[0], olive[1], olive[2], 0f, 2f)
        mb.addBox(cx, 5.55f, cz + 5.2f, 5.4f, 0.20f, 1.25f, MaterialType.METAL_PAINTED, fuselage[0], fuselage[1], fuselage[2], 0f, 2f)
        // Landing gear struts & tires
        for (gx in floatArrayOf(-1.6f, 1.6f)) {
            mb.addBox(cx + gx, 0.30f, cz - 0.4f, 0.22f, 1.35f, 0.22f, MaterialType.METAL_PAINTED, dark[0], dark[1], dark[2], 0f, 1f, LodTier.DETAIL)
            mb.addCylinderHorizontal(cx + gx, 0.42f, cz - 0.4f, 0.40f, 0.28f, 10, 90f, MaterialType.ASPHALT, 0.14f, 0.14f, 0.15f)
        }
        mb.addBox(cx, 0.26f, cz - 4.8f, 0.20f, 1.25f, 0.20f, MaterialType.METAL_PAINTED, dark[0], dark[1], dark[2], 0f, 1f, LodTier.DETAIL)
        mb.addCylinderHorizontal(cx, 0.34f, cz - 4.8f, 0.32f, 0.22f, 10, 90f, MaterialType.ASPHALT, 0.14f, 0.14f, 0.15f)
        // Wingtip navigation lights
        mb.addBox(cx - 8.2f, 3.30f, cz - 0.6f, 0.22f, 0.16f, 0.22f, MaterialType.EMISSIVE_LIGHT, Palette.BEACON_RED[0], Palette.BEACON_RED[1], Palette.BEACON_RED[2], 0f, 1f, LodTier.DETAIL)
        mb.addBox(cx + 8.2f, 3.30f, cz - 0.6f, 0.22f, 0.16f, 0.22f, MaterialType.EMISSIVE_LIGHT, 0.20f, 0.94f, 0.42f, 0f, 1f, LodTier.DETAIL)

        colliders.add(AABB(cx - 7.8f, 0f, cz - 6.6f, cx + 7.8f, 4.2f, cz + 6.4f))
    }
}
