package com.example.engine

import com.example.world.Palette

data class DynamicPropMeshes(
    val playerTorsoAndHead: SectorRenderChunk,
    val playerLeftLeg: SectorRenderChunk,
    val playerRightLeg: SectorRenderChunk,
    val playerLeftArm: SectorRenderChunk,
    val playerRightArm: SectorRenderChunk,
    val radarDish: SectorRenderChunk,
    val ceremonialFlag: SectorRenderChunk
) {
    fun release() {
        playerTorsoAndHead.release()
        playerLeftLeg.release()
        playerRightLeg.release()
        playerLeftArm.release()
        playerRightArm.release()
        radarDish.release()
        ceremonialFlag.release()
    }
}

/**
 * Builds articulated 3D operator meshes (realistic ~1.82m human scale) and dynamic base elements
 * (rotating phased-array surveillance radar dish and waving parade flags).
 */
object DynamicPropsBuilder {

    fun buildAll(): DynamicPropMeshes {
        return DynamicPropMeshes(
            playerTorsoAndHead = buildPlayerTorsoAndHead(),
            playerLeftLeg = buildPlayerLeg(-0.14f),
            playerRightLeg = buildPlayerLeg(0.14f),
            playerLeftArm = buildPlayerArm(-0.30f),
            playerRightArm = buildPlayerArm(0.30f),
            radarDish = buildRadarDishMesh(),
            ceremonialFlag = buildFlagMesh()
        )
    }

    private fun buildPlayerTorsoAndHead(): SectorRenderChunk {
        val mb = MeshBuilder("player_torso")
        val olive = Palette.OLIVE_DRAB
        val vest = Palette.OLIVE_DARK
        val gear = Palette.KHAKI_SAND
        val skin = floatArrayOf(0.76f, 0.61f, 0.50f)

        // Pelvis / Tactical Utility Belt (Y: 0.86..1.00)
        mb.addBox(0f, 0.86f, 0f, 0.42f, 0.16f, 0.25f, MaterialType.CMU_BLOCK, vest[0], vest[1], vest[2], 0f, 1f, skipBottom = false)
        // Torso Combat Shirt (Y: 1.00..1.48)
        mb.addBox(0f, 1.00f, 0f, 0.44f, 0.48f, 0.26f, MaterialType.CMU_BLOCK, olive[0], olive[1], olive[2], 0f, 1f, skipBottom = false)
        // Plate Carrier Tactical Vest + Front Pouches
        mb.addBox(0f, 1.06f, 0f, 0.47f, 0.36f, 0.30f, MaterialType.METAL_PAINTED, gear[0], gear[1], gear[2], 0f, 1f, skipBottom = false)
        // Rear Tactical Field Pack & Radio Whip Antenna
        mb.addBox(0f, 1.05f, -0.22f, 0.34f, 0.40f, 0.16f, MaterialType.CMU_BLOCK, vest[0], vest[1], vest[2], 0f, 1f, skipBottom = false)
        mb.addCylinderY(-0.12f, 1.44f, -0.24f, 0.012f, 0.008f, 0.52f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])

        // Neck + Head + Tactical Combat Helmet + Goggles
        mb.addCylinderY(0f, 1.48f, 0f, 0.07f, 0.07f, 0.09f, 8, MaterialType.CONCRETE, skin[0], skin[1], skin[2])
        mb.addDome(0f, 1.66f, 0f, 0.125f, 0.14f, 0.135f, 6, 10, MaterialType.CONCRETE, skin[0], skin[1], skin[2], fullSphere = true)
        // Combat Helmet Shell + Visor Rim + NVG Mount
        mb.addDome(0f, 1.68f, -0.01f, 0.155f, 0.145f, 0.165f, 6, 10, MaterialType.METAL_PAINTED, vest[0], vest[1], vest[2], fullSphere = false)
        mb.addBox(0f, 1.68f, 0.13f, 0.20f, 0.06f, 0.05f, MaterialType.GLASS, 0.18f, 0.22f, 0.24f, 0f, 1f)

        return mb.buildAndUpload()
    }

    private fun buildPlayerLeg(offsetX: Float): SectorRenderChunk {
        val mb = MeshBuilder("player_leg")
        // Local origin is hip pivot at (offsetX, 0.88, 0); leg extends downward to Y = -0.88
        val pants = Palette.KHAKI_SAND
        val boot = Palette.STEEL_DARK
        // Thigh & Shin
        mb.addBox(offsetX, -0.44f, 0f, 0.17f, 0.44f, 0.19f, MaterialType.CMU_BLOCK, pants[0], pants[1], pants[2], 0f, 1f, skipBottom = false)
        mb.addBox(offsetX, -0.76f, 0f, 0.15f, 0.34f, 0.17f, MaterialType.CMU_BLOCK, pants[0], pants[1], pants[2], 0f, 1f, skipBottom = false)
        // Tactical Combat Boot
        mb.addBox(offsetX, -0.88f, 0.03f, 0.15f, 0.14f, 0.24f, MaterialType.METAL_PAINTED, boot[0], boot[1], boot[2], 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    private fun buildPlayerArm(offsetX: Float): SectorRenderChunk {
        val mb = MeshBuilder("player_arm")
        // Local origin is shoulder pivot at (offsetX, 1.40, 0); arm extends downward
        val sleeve = Palette.OLIVE_DRAB
        val glove = Palette.STEEL_DARK
        mb.addBox(offsetX, -0.28f, 0f, 0.13f, 0.30f, 0.14f, MaterialType.CMU_BLOCK, sleeve[0], sleeve[1], sleeve[2], 0f, 1f, skipBottom = false)
        mb.addBox(offsetX, -0.54f, 0.02f, 0.11f, 0.27f, 0.12f, MaterialType.CMU_BLOCK, sleeve[0], sleeve[1], sleeve[2], 0f, 1f, skipBottom = false)
        mb.addBox(offsetX, -0.63f, 0.03f, 0.09f, 0.10f, 0.10f, MaterialType.METAL_PAINTED, glove[0], glove[1], glove[2], 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    private fun buildRadarDishMesh(): SectorRenderChunk {
        val mb = MeshBuilder("rotating_radar_dish")
        // Rotary pedestal mount centered at (0,0,0)
        mb.addBox(0f, 0f, 0f, 1.8f, 1.2f, 1.8f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2f)
        // Wide curved-feel multi-panel phased-array surveillance radar face
        mb.addBox(0f, 1.15f, 0.35f, 7.6f, 2.8f, 0.42f, MaterialType.METAL_CORRUGATED, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], 0f, 2.2f)
        mb.addBox(-4.3f, 1.25f, 0.62f, 1.5f, 2.6f, 0.35f, MaterialType.METAL_CORRUGATED, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], -18f, 2f)
        mb.addBox(4.3f, 1.25f, 0.62f, 1.5f, 2.6f, 0.35f, MaterialType.METAL_CORRUGATED, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], 18f, 2f)
        // Rear steel support truss & counterweight
        mb.addBox(0f, 1.6f, -0.75f, 5.2f, 1.2f, 1.3f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f)
        // Forward feed horn boom & top obstruction beacon
        mb.addBox(0f, 2.35f, 1.8f, 0.32f, 0.32f, 2.8f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 2f)
        mb.addBox(0f, 4.05f, 0.35f, 0.32f, 0.32f, 0.32f, MaterialType.EMISSIVE_LIGHT, Palette.BEACON_RED[0], Palette.BEACON_RED[1], Palette.BEACON_RED[2], 0f, 1f)
        return mb.buildAndUpload()
    }

    private fun buildFlagMesh(): SectorRenderChunk {
        val mb = MeshBuilder("ceremonial_flag")
        // Multi-band military command banner attached at X=0 extending to +X
        mb.addBox(1.45f, -0.55f, 0f, 2.8f, 0.55f, 0.06f, MaterialType.MARKING_PAINT, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2f, skipBottom = false)
        mb.addBox(1.45f, -1.10f, 0f, 2.8f, 0.55f, 0.06f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, skipBottom = false)
        mb.addBox(1.45f, -1.65f, 0f, 2.8f, 0.55f, 0.06f, MaterialType.MARKING_PAINT, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 2f, skipBottom = false)
        return mb.buildAndUpload()
    }
}
