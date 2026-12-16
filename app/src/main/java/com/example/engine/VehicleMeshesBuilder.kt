package com.example.engine

import com.example.world.Palette
import com.example.world.VehicleCategory

data class VehicleMeshSet(
    val chassis: SectorRenderChunk,
    val headlightsOff: SectorRenderChunk,
    val headlightsOn: SectorRenderChunk,
    val brakeLightsOff: SectorRenderChunk,
    val brakeLightsOn: SectorRenderChunk,
    val wheel: SectorRenderChunk
) {
    fun release() {
        chassis.release()
        headlightsOff.release()
        headlightsOn.release()
        brakeLightsOff.release()
        brakeLightsOn.release()
        wheel.release()
    }
}

data class Phase3DynamicMeshes(
    val vehicles: Map<VehicleCategory, VehicleMeshSet>,
    val muzzleFlash: SectorRenderChunk,
    val sparkEffect: SectorRenderChunk,
    val smokePuff: SectorRenderChunk,
    val simRocket: SectorRenderChunk,
    val simFlame: SectorRenderChunk,
    val mechanicToolbox: SectorRenderChunk
) {
    fun release() {
        vehicles.values.forEach { it.release() }
        muzzleFlash.release()
        sparkEffect.release()
        smokePuff.release()
        simRocket.release()
        simFlame.release()
        mechanicToolbox.release()
    }
}

/**
 * Builds detailed 3D PBR meshes for all 6 drivable military vehicle categories
 * (chassis, reactive headlights & brake lights, separate animated wheels),
 * plus shared particle/FX meshes (muzzle flash, impact sparks, smoke plume,
 * fictional visual launch rocket, and mechanic carry toolbox).
 */
object VehicleMeshesBuilder {

    fun buildAll(): Phase3DynamicMeshes {
        val vehMap = LinkedHashMap<VehicleCategory, VehicleMeshSet>()
        for (cat in VehicleCategory.entries) {
            vehMap[cat] = buildVehicleMeshSet(cat)
        }
        return Phase3DynamicMeshes(
            vehicles = vehMap,
            muzzleFlash = buildMuzzleFlash(),
            sparkEffect = buildSparkEffect(),
            smokePuff = buildSmokePuff(),
            simRocket = buildSimRocketProp(),
            simFlame = buildSimFlame(),
            mechanicToolbox = buildMechanicToolbox()
        )
    }

    private fun buildVehicleMeshSet(cat: VehicleCategory): VehicleMeshSet {
        val body = MeshBuilder("veh_body_${cat.name}")
        val hlOff = MeshBuilder("veh_hl_off_${cat.name}")
        val hlOn = MeshBuilder("veh_hl_on_${cat.name}")
        val blOff = MeshBuilder("veh_bl_off_${cat.name}")
        val blOn = MeshBuilder("veh_bl_on_${cat.name}")

        val w = cat.halfWidth * 2f
        val l = cat.halfLength * 2f
        val zFront = cat.halfLength
        val zRear = -cat.halfLength

        when (cat) {
            VehicleCategory.TRANSPORT_TRUCK -> {
                val c = Palette.OLIVE_DRAB
                // Heavy steel frame & suspension axle beams
                body.addBox(0f, 0.58f, 0f, w * 0.78f, 0.36f, l * 0.94f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, skipBottom = false)
                // Front armored cab + windshield + hood
                body.addBox(0f, 0.94f, 1.85f, w * 0.92f, 1.25f, 2.25f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2.5f)
                body.addBox(0f, 1.55f, 1.55f, w * 0.88f, 1.05f, 1.55f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2f)
                body.addBox(0f, 1.68f, 2.34f, w * 0.76f, 0.68f, 0.12f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
                // Heavy steel front bumper + grille
                body.addBox(0f, 0.72f, zFront + 0.05f, w * 0.96f, 0.38f, 0.24f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
                // Canvas-ribbed rear troop cargo canopy
                body.addBox(0f, 0.96f, -1.25f, w * 0.96f, 0.65f, 4.35f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 2.5f)
                body.addBox(0f, 1.61f, -1.25f, w * 0.94f, 1.28f, 4.25f, MaterialType.CMU_BLOCK, Palette.KHAKI_SAND[0], Palette.KHAKI_SAND[1], Palette.KHAKI_SAND[2], 0f, 3f)
                body.addArchedRoof(0f, 2.86f, -1.25f, w * 0.94f, 0.36f, 4.25f, 6, MaterialType.CMU_BLOCK, Palette.KHAKI_SAND[0], Palette.KHAKI_SAND[1], Palette.KHAKI_SAND[2], 0f)
            }

            VehicleCategory.UTILITY_4X4 -> {
                val c = Palette.KHAKI_SAND
                body.addBox(0f, 0.44f, 0f, w * 0.82f, 0.34f, l * 0.92f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, skipBottom = false)
                // Lower tactical body + front hood
                body.addBox(0f, 0.78f, 0f, w * 0.96f, 0.72f, l * 0.94f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2.2f)
                // Upper cabin & angled armored glass
                body.addBox(0f, 1.48f, -0.25f, w * 0.86f, 0.74f, 2.35f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2f)
                body.addBox(0f, 1.56f, 0.95f, w * 0.74f, 0.56f, 0.12f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
                body.addBox(0f, 1.56f, -0.25f, w * 0.89f, 0.50f, 1.85f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
                // Roof comms rack + bullbar bumper
                body.addBox(0f, 2.22f, -0.35f, w * 0.72f, 0.14f, 1.75f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
                body.addBox(0f, 0.62f, zFront + 0.06f, w * 0.92f, 0.34f, 0.22f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
            }

            VehicleCategory.PERSONNEL_CARRIER -> {
                val c = Palette.OLIVE_DARK
                // Heavy armored hull with sloped upper glacis
                body.addBox(0f, 0.56f, 0f, w * 0.92f, 0.72f, l * 0.95f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2.5f, skipBottom = false)
                body.addBox(0f, 1.24f, -0.15f, w * 0.94f, 0.92f, l * 0.86f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2.5f)
                // Observation cupola + armored vision slits
                body.addCylinderY(0f, 2.16f, 0.45f, 0.68f, 0.62f, 0.48f, 10, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2])
                body.addBox(0f, 1.65f, zFront - 0.55f, w * 0.68f, 0.28f, 0.16f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
                // Side stowage boxes & rear troop ramp
                body.addBox(0f, 1.02f, zRear - 0.04f, w * 0.72f, 1.15f, 0.16f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f)
            }

            VehicleCategory.MAINTENANCE_TRUCK -> {
                val c = Palette.HANGAR_STEEL
                body.addBox(0f, 0.54f, 0f, w * 0.80f, 0.34f, l * 0.94f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, skipBottom = false)
                // Cab painted olive-steel with yellow safety bumper & roof amber beacon
                body.addBox(0f, 0.88f, 1.65f, w * 0.92f, 1.48f, 2.15f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2.2f)
                body.addBox(0f, 1.55f, 2.74f, w * 0.78f, 0.64f, 0.12f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
                body.addBox(0f, 2.38f, 1.65f, 0.72f, 0.20f, 0.26f, MaterialType.EMISSIVE_LIGHT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
                // Rear Utility Tool Lockers & Folding Recovery Crane Boom Prop
                body.addBox(0f, 0.90f, -1.25f, w * 0.96f, 0.92f, 3.85f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2.2f)
                body.addBox(0f, 1.82f, -1.45f, 0.44f, 0.44f, 3.15f, MaterialType.METAL_PAINTED, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f)
                body.addBox(0f, 0.68f, zFront + 0.05f, w * 0.96f, 0.34f, 0.24f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1.5f)
            }

            VehicleCategory.HEAVY_HAULER -> {
                val c = Palette.OLIVE_DARK
                body.addBox(0f, 0.62f, 0f, w * 0.84f, 0.42f, l * 0.96f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2.5f, skipBottom = false)
                // Wide heavy tractor cab
                body.addBox(0f, 1.04f, 2.40f, w * 0.96f, 1.68f, 2.70f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2.5f)
                body.addBox(0f, 1.78f, 3.77f, w * 0.84f, 0.76f, 0.12f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
                // Flatbed heavy logistics deck with secured military shipping container
                body.addBox(0f, 1.04f, -1.55f, w * 0.98f, 0.34f, 5.05f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2.5f)
                body.addBox(0f, 1.38f, -1.55f, w * 0.88f, 1.65f, 4.55f, MaterialType.METAL_CORRUGATED, Palette.KHAKI_SAND[0], Palette.KHAKI_SAND[1], Palette.KHAKI_SAND[2], 0f, 2.5f)
                body.addBox(0f, 0.74f, zFront + 0.05f, w * 0.96f, 0.42f, 0.26f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
            }

            VehicleCategory.SUPPORT_VAN -> {
                val c = Palette.CONCRETE_LIGHT
                body.addBox(0f, 0.48f, 0f, w * 0.84f, 0.34f, l * 0.94f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, skipBottom = false)
                // Enclosed military comms/medical support van body with olive stripe
                body.addBox(0f, 0.82f, -0.15f, w * 0.96f, 1.68f, l * 0.92f, MaterialType.METAL_PAINTED, c[0], c[1], c[2], 0f, 2.5f)
                body.addBox(0f, 1.25f, -0.15f, w * 0.98f, 0.24f, l * 0.90f, MaterialType.MARKING_PAINT, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2f)
                body.addBox(0f, 1.62f, zFront - 0.16f, w * 0.82f, 0.70f, 0.12f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
                // Roof satellite dish pod & comms mast
                body.addCylinderY(0f, 2.50f, -0.65f, 0.56f, 0.48f, 0.30f, 10, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2])
                body.addBox(0f, 0.64f, zFront + 0.04f, w * 0.94f, 0.30f, 0.20f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1.5f)
            }
        }

        // Front Headlights (Left & Right) — Off vs Illuminated Emissive
        val hlY = cat.wheelRadius * 1.45f + 0.25f
        val hlX = cat.halfWidth * 0.68f
        for (sx in floatArrayOf(-hlX, hlX)) {
            hlOff.addBox(sx, hlY, zFront + 0.08f, 0.32f, 0.18f, 0.08f, MaterialType.GLASS, 0.78f, 0.80f, 0.74f, 0f, 1f)
            hlOn.addBox(sx, hlY, zFront + 0.09f, 0.34f, 0.20f, 0.08f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.96f, 0.82f, 0f, 1f)
        }

        // Rear Brake / Tail Lights (Left & Right) — Dim Red vs Bright Emissive Red
        val blY = cat.wheelRadius * 1.45f + 0.22f
        val blX = cat.halfWidth * 0.72f
        for (sx in floatArrayOf(-blX, blX)) {
            blOff.addBox(sx, blY, zRear - 0.06f, 0.34f, 0.16f, 0.08f, MaterialType.MARKING_PAINT, 0.45f, 0.08f, 0.06f, 0f, 1f)
            blOn.addBox(sx, blY, zRear - 0.07f, 0.36f, 0.18f, 0.08f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.14f, 0.10f, 0f, 1f)
        }

        return VehicleMeshSet(
            chassis = body.buildAndUpload(),
            headlightsOff = hlOff.buildAndUpload(),
            headlightsOn = hlOn.buildAndUpload(),
            brakeLightsOff = blOff.buildAndUpload(),
            brakeLightsOn = blOn.buildAndUpload(),
            wheel = buildWheelMesh(cat.wheelRadius)
        )
    }

    /**
     * Heavy treaded military tire + steel hub rim centered at (0,0,0) with axle along local X.
     */
    private fun buildWheelMesh(radius: Float): SectorRenderChunk {
        val mb = MeshBuilder("veh_wheel")
        val tireW = (radius * 0.62f).coerceIn(0.28f, 0.42f)
        // Rubber tire (yawDeg=90 puts cylinder axis along local X so rotating around X spins the wheel!)
        mb.addCylinderHorizontal(0f, 0f, 0f, radius, tireW, 12, 90f, MaterialType.ASPHALT, 0.14f, 0.15f, 0.16f)
        // Olive/steel center hub + lug nuts bar (makes wheel spin clearly visible!)
        mb.addCylinderHorizontal(0f, 0f, 0f, radius * 0.56f, tireW + 0.04f, 10, 90f, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2])
        mb.addBox(0f, -radius * 0.38f, 0f, tireW + 0.07f, radius * 0.76f, 0.10f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    private fun buildMuzzleFlash(): SectorRenderChunk {
        val mb = MeshBuilder("fx_muzzle_flash")
        mb.addBox(0f, -0.05f, 0.08f, 0.10f, 0.10f, 0.28f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.88f, 0.45f, 0f, 1f, skipBottom = false)
        mb.addBox(0f, -0.14f, 0.04f, 0.05f, 0.28f, 0.08f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.72f, 0.25f, 0f, 1f, skipBottom = false)
        mb.addBox(0f, -0.025f, 0.04f, 0.28f, 0.05f, 0.08f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.72f, 0.25f, 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    private fun buildSparkEffect(): SectorRenderChunk {
        val mb = MeshBuilder("fx_impact_spark")
        mb.addBox(0f, -0.06f, 0f, 0.12f, 0.12f, 0.12f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.82f, 0.35f, 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    private fun buildSmokePuff(): SectorRenderChunk {
        val mb = MeshBuilder("fx_smoke_puff")
        mb.addDome(0f, 0f, 0f, 1.0f, 1.0f, 1.0f, 5, 8, MaterialType.CONCRETE, 0.82f, 0.80f, 0.76f, fullSphere = true)
        return mb.buildAndUpload()
    }

    /**
     * Fictional cinematic launch simulation rocket prop (purely visual game showcase).
     */
    private fun buildSimRocketProp(): SectorRenderChunk {
        val mb = MeshBuilder("fx_sim_rocket")
        // Main stage cylinder
        mb.addCylinderY(0f, 0f, 0f, 0.85f, 0.82f, 11.5f, 12, MaterialType.METAL_PAINTED, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2])
        // Accent command stripe band
        mb.addCylinderY(0f, 8.2f, 0f, 0.86f, 0.86f, 1.1f, 12, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2])
        // Tapered nose cone
        mb.addCylinderY(0f, 11.5f, 0f, 0.82f, 0.12f, 3.2f, 12, MaterialType.METAL_PAINTED, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2])
        // 4 Stabilizer fins
        for (a in floatArrayOf(0f, 90f)) {
            mb.addBox(0f, 0.2f, 0f, 2.9f, 2.2f, 0.16f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], a, 2f)
        }
        return mb.buildAndUpload()
    }

    private fun buildSimFlame(): SectorRenderChunk {
        val mb = MeshBuilder("fx_sim_flame")
        mb.addCylinderY(0f, -5.8f, 0f, 0.25f, 1.15f, 5.8f, 10, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.62f, 0.18f)
        mb.addCylinderY(0f, -3.4f, 0f, 0.15f, 0.72f, 3.4f, 8, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.94f, 0.65f)
        return mb.buildAndUpload()
    }

    private fun buildMechanicToolbox(): SectorRenderChunk {
        val mb = MeshBuilder("prop_mechanic_toolbox")
        mb.addBox(0f, -0.26f, 0f, 0.44f, 0.24f, 0.22f, MaterialType.METAL_PAINTED, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1f, skipBottom = false)
        mb.addBox(0f, -0.02f, 0f, 0.24f, 0.06f, 0.04f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }
}
