package com.example.engine

import com.example.world.Palette

enum class SoldierAppearance {
    REGULAR_OLIVE,
    DESERT_PATROL,
    GUARD_HEAVY,
    LEADER_OFFICER,
    CHEF_WHITE,
    MEDICAL_DOCTOR,
    MEDICAL_NURSE,
    MEDICAL_PATIENT
}

data class HumanoidMeshSet(
    val torso: SectorRenderChunk,
    val head: SectorRenderChunk,
    val leftLeg: SectorRenderChunk,
    val rightLeg: SectorRenderChunk,
    val leftArm: SectorRenderChunk,
    val rightArm: SectorRenderChunk,
    val lowDetailStandin: SectorRenderChunk
) {
    fun release() {
        torso.release()
        head.release()
        leftLeg.release()
        rightLeg.release()
        leftArm.release()
        rightArm.release()
        lowDetailStandin.release()
    }
}

data class DynamicPropMeshes(
    val soldierRigs: Map<SoldierAppearance, HumanoidMeshSet>,
    val fictionalRifleProp: SectorRenderChunk,
    val doorLeafLeft: SectorRenderChunk,
    val doorLeafRight: SectorRenderChunk,
    val radarDish: SectorRenderChunk,
    val ceremonialFlag: SectorRenderChunk
) {
    val playerRig: HumanoidMeshSet get() = soldierRigs.getValue(SoldierAppearance.REGULAR_OLIVE)

    fun release() {
        soldierRigs.values.forEach { it.release() }
        fictionalRifleProp.release()
        doorLeafLeft.release()
        doorLeafRight.release()
        radarDish.release()
        ceremonialFlag.release()
    }
}

/**
 * Builds articulated 3D human soldier, kitchen, and medical rigs (8 distinct uniform variants + LOD stand-ins),
 * a fictional simulation rifle prop, animated swinging building door leaves,
 * rotating Air Defense radar dish, and ceremonial parade flags.
 */
object DynamicPropsBuilder {

    fun buildAll(): DynamicPropMeshes {
        val rigs = LinkedHashMap<SoldierAppearance, HumanoidMeshSet>()
        for (app in SoldierAppearance.entries) {
            rigs[app] = buildHumanoidRig(app)
        }
        return DynamicPropMeshes(
            soldierRigs = rigs,
            fictionalRifleProp = buildFictionalRifleProp(),
            doorLeafLeft = buildDoorLeaf(isLeft = true),
            doorLeafRight = buildDoorLeaf(isLeft = false),
            radarDish = buildRadarDishMesh(),
            ceremonialFlag = buildFlagMesh()
        )
    }

    private fun buildHumanoidRig(appearance: SoldierAppearance): HumanoidMeshSet {
        val shirt: FloatArray
        val vest: FloatArray
        val pants: FloatArray
        val headgear: FloatArray
        val skin: FloatArray
        val isLeader = (appearance == SoldierAppearance.LEADER_OFFICER)
        val isGuard = (appearance == SoldierAppearance.GUARD_HEAVY)
        val isChef = (appearance == SoldierAppearance.CHEF_WHITE)
        val isDoctor = (appearance == SoldierAppearance.MEDICAL_DOCTOR)
        val isNurse = (appearance == SoldierAppearance.MEDICAL_NURSE)
        val isPatient = (appearance == SoldierAppearance.MEDICAL_PATIENT)
        val isCivilianStaff = isChef || isDoctor || isNurse || isPatient

        when (appearance) {
            SoldierAppearance.REGULAR_OLIVE -> {
                shirt = Palette.OLIVE_DRAB
                vest = Palette.KHAKI_SAND
                pants = Palette.KHAKI_SAND
                headgear = Palette.OLIVE_DARK
                skin = floatArrayOf(0.76f, 0.61f, 0.50f)
            }
            SoldierAppearance.DESERT_PATROL -> {
                shirt = Palette.KHAKI_SAND
                vest = Palette.OLIVE_DRAB
                pants = floatArrayOf(0.58f, 0.53f, 0.42f)
                headgear = Palette.KHAKI_SAND
                skin = floatArrayOf(0.68f, 0.52f, 0.41f)
            }
            SoldierAppearance.GUARD_HEAVY -> {
                shirt = Palette.OLIVE_DARK
                vest = Palette.STEEL_DARK
                pants = Palette.OLIVE_DARK
                headgear = Palette.STEEL_DARK
                skin = floatArrayOf(0.72f, 0.57f, 0.46f)
            }
            SoldierAppearance.LEADER_OFFICER -> {
                shirt = floatArrayOf(0.28f, 0.35f, 0.25f)
                vest = Palette.OLIVE_DARK
                pants = floatArrayOf(0.32f, 0.37f, 0.27f)
                headgear = Palette.HAZARD_RED // Distinct crimson instructor/command beret
                skin = floatArrayOf(0.74f, 0.59f, 0.48f)
            }
            SoldierAppearance.CHEF_WHITE -> {
                shirt = floatArrayOf(0.94f, 0.95f, 0.96f) // Crisp white chef jacket
                vest = floatArrayOf(0.20f, 0.22f, 0.25f)  // Dark kitchen apron
                pants = floatArrayOf(0.18f, 0.20f, 0.23f) // Dark kitchen trousers
                headgear = floatArrayOf(0.96f, 0.97f, 0.98f) // White chef toque
                skin = floatArrayOf(0.73f, 0.58f, 0.47f)
            }
            SoldierAppearance.MEDICAL_DOCTOR -> {
                shirt = floatArrayOf(0.93f, 0.96f, 0.97f) // White doctor lab coat
                vest = floatArrayOf(0.20f, 0.50f, 0.58f)  // Teal inner scrub collar
                pants = floatArrayOf(0.22f, 0.28f, 0.34f) // Slate trousers
                headgear = floatArrayOf(0.20f, 0.16f, 0.14f) // Hair cap
                skin = floatArrayOf(0.77f, 0.62f, 0.52f)
            }
            SoldierAppearance.MEDICAL_NURSE -> {
                shirt = floatArrayOf(0.18f, 0.58f, 0.64f) // Clinical teal scrubs
                vest = floatArrayOf(0.14f, 0.48f, 0.55f)  // Scrub pocket trim
                pants = floatArrayOf(0.16f, 0.52f, 0.58f) // Matching scrub pants
                headgear = floatArrayOf(0.92f, 0.96f, 0.98f) // Clinical cap
                skin = floatArrayOf(0.71f, 0.56f, 0.46f)
            }
            SoldierAppearance.MEDICAL_PATIENT -> {
                shirt = floatArrayOf(0.66f, 0.78f, 0.86f) // Soft light-blue hospital attire
                vest = floatArrayOf(0.58f, 0.72f, 0.80f)
                pants = floatArrayOf(0.54f, 0.66f, 0.75f)
                headgear = floatArrayOf(0.24f, 0.19f, 0.15f) // Hair cap
                skin = floatArrayOf(0.74f, 0.59f, 0.49f)
            }
        }

        // 1. Torso (origin at pelvis Y = 0.90m, extends upward +0.58m)
        val torsoMb = MeshBuilder("torso_$appearance")
        if (isCivilianStaff) {
            torsoMb.addBox(0f, -0.04f, 0f, 0.40f, 0.15f, 0.24f, MaterialType.CMU_BLOCK, pants[0], pants[1], pants[2], 0f, 1f, skipBottom = false)
            torsoMb.addBox(0f, 0.10f, 0f, 0.43f, 0.48f, 0.25f, MaterialType.CMU_BLOCK, shirt[0], shirt[1], shirt[2], 0f, 1f, skipBottom = false)
            when {
                isChef -> {
                    // Kitchen waist apron front panel & double-breasted coat buttons
                    torsoMb.addBox(0f, -0.10f, 0.135f, 0.38f, 0.44f, 0.03f, MaterialType.CMU_BLOCK, vest[0], vest[1], vest[2], 0f, 1f, skipBottom = false)
                    torsoMb.addBox(0f, 0.51f, 0.132f, 0.20f, 0.05f, 0.02f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1f)
                }
                isDoctor -> {
                    // Long white coat front panels, teal inner shirt strip, stethoscope accent & red medical badge
                    torsoMb.addBox(0f, 0.18f, 0.132f, 0.13f, 0.36f, 0.02f, MaterialType.CMU_BLOCK, vest[0], vest[1], vest[2], 0f, 1f)
                    torsoMb.addBox(-0.14f, 0.44f, 0.135f, 0.04f, 0.14f, 0.03f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
                    torsoMb.addBox(0.14f, 0.44f, 0.135f, 0.04f, 0.14f, 0.03f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
                    torsoMb.addBox(0.12f, 0.38f, 0.142f, 0.08f, 0.06f, 0.02f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1f)
                }
                isNurse -> {
                    // Scrub pocket & clinical ID badge
                    torsoMb.addBox(-0.11f, 0.40f, 0.135f, 0.09f, 0.07f, 0.02f, MaterialType.CONCRETE, Palette.WHITE_MEDICAL[0], Palette.WHITE_MEDICAL[1], Palette.WHITE_MEDICAL[2], 0f, 1f)
                    torsoMb.addBox(-0.11f, 0.40f, 0.144f, 0.05f, 0.03f, 0.01f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1f)
                }
                else -> {
                    // Patient hospital gown collar trim
                    torsoMb.addBox(0f, 0.50f, 0.13f, 0.24f, 0.06f, 0.02f, MaterialType.CONCRETE, Palette.WHITE_MEDICAL[0], Palette.WHITE_MEDICAL[1], Palette.WHITE_MEDICAL[2], 0f, 1f)
                }
            }
        } else {
            torsoMb.addBox(0f, -0.04f, 0f, 0.42f, 0.16f, 0.25f, MaterialType.CMU_BLOCK, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, skipBottom = false)
            torsoMb.addBox(0f, 0.10f, 0f, 0.44f, 0.48f, 0.26f, MaterialType.CMU_BLOCK, shirt[0], shirt[1], shirt[2], 0f, 1f, skipBottom = false)
            // Tactical plate carrier vest & ammo/utility pouches
            torsoMb.addBox(0f, 0.16f, 0f, 0.47f, 0.36f, 0.30f, MaterialType.METAL_PAINTED, vest[0], vest[1], vest[2], 0f, 1f, skipBottom = false)
            // Rear field pack (regular/guard) or radio pack (leader)
            torsoMb.addBox(0f, 0.15f, -0.22f, 0.33f, 0.38f, 0.15f, MaterialType.CMU_BLOCK, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 1f, skipBottom = false)
            if (isLeader) {
                // Gold officer shoulder epaulets, command chest bar, and tall comms antenna
                torsoMb.addBox(-0.22f, 0.55f, 0f, 0.11f, 0.05f, 0.14f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
                torsoMb.addBox(0.22f, 0.55f, 0f, 0.11f, 0.05f, 0.14f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
                torsoMb.addBox(0f, 0.40f, 0.16f, 0.24f, 0.07f, 0.04f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
                torsoMb.addCylinderY(-0.12f, 0.52f, -0.24f, 0.014f, 0.008f, 0.65f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2])
            } else if (isGuard) {
                // High-visibility security chest band & radio whip
                torsoMb.addBox(0f, 0.36f, 0.16f, 0.42f, 0.06f, 0.04f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
                torsoMb.addCylinderY(-0.12f, 0.52f, -0.24f, 0.012f, 0.008f, 0.52f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
            } else {
                torsoMb.addCylinderY(-0.12f, 0.52f, -0.24f, 0.012f, 0.008f, 0.45f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
            }
        }

        // 2. Head (origin at neck base Y = 0.0, extends upward +0.34m)
        val headMb = MeshBuilder("head_$appearance")
        headMb.addCylinderY(0f, 0f, 0f, 0.07f, 0.07f, 0.09f, 8, MaterialType.CONCRETE, skin[0], skin[1], skin[2])
        headMb.addDome(0f, 0.18f, 0f, 0.125f, 0.14f, 0.135f, 6, 10, MaterialType.CONCRETE, skin[0], skin[1], skin[2], fullSphere = true)
        when {
            isLeader -> {
                // Distinct tilted command beret with gold crest badge
                headMb.addDome(0.02f, 0.24f, -0.01f, 0.16f, 0.10f, 0.16f, 5, 10, MaterialType.CMU_BLOCK, headgear[0], headgear[1], headgear[2], fullSphere = false)
                headMb.addBox(0.02f, 0.26f, 0.14f, 0.06f, 0.06f, 0.04f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
            }
            isChef -> {
                // Tall white pleated culinary chef toque hat
                headMb.addCylinderY(0f, 0.25f, 0f, 0.135f, 0.145f, 0.11f, 10, MaterialType.CONCRETE, headgear[0], headgear[1], headgear[2])
                headMb.addDome(0f, 0.36f, 0f, 0.155f, 0.11f, 0.155f, 5, 10, MaterialType.CONCRETE, headgear[0], headgear[1], headgear[2], fullSphere = false)
            }
            isNurse -> {
                // Clean surgical/clinical cap with teal accent band
                headMb.addDome(0f, 0.21f, -0.01f, 0.142f, 0.12f, 0.148f, 5, 10, MaterialType.CONCRETE, headgear[0], headgear[1], headgear[2], fullSphere = false)
                headMb.addBox(0f, 0.24f, 0.13f, 0.10f, 0.04f, 0.03f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1f)
            }
            isDoctor || isPatient -> {
                // Natural dark hair dome (no combat helmet indoors)
                headMb.addDome(0f, 0.20f, -0.015f, 0.135f, 0.125f, 0.142f, 5, 10, MaterialType.CMU_BLOCK, headgear[0], headgear[1], headgear[2], fullSphere = false)
            }
            else -> {
                // Combat helmet shell + tactical goggles
                headMb.addDome(0f, 0.20f, -0.01f, 0.155f, 0.145f, 0.165f, 6, 10, MaterialType.METAL_PAINTED, headgear[0], headgear[1], headgear[2], fullSphere = false)
                headMb.addBox(0f, 0.20f, 0.13f, 0.20f, 0.06f, 0.05f, MaterialType.GLASS, 0.18f, 0.24f, 0.28f, 0f, 1f)
            }
        }

        // 3. Legs & Arms (hip/shoulder pivoted)
        val leftLeg = buildLimbLeg(-0.13f, pants)
        val rightLeg = buildLimbLeg(0.13f, pants)
        val leftArm = buildLimbArm(-0.29f, shirt, isGuard)
        val rightArm = buildLimbArm(0.29f, shirt, isGuard)

        // 4. Low-detail 1-draw-call stand-in for distant NPCs (> 65m LOD optimization!)
        val lodMb = MeshBuilder("lod_$appearance")
        lodMb.addBox(0f, 0.0f, 0f, 0.40f, 0.88f, 0.24f, MaterialType.CMU_BLOCK, pants[0], pants[1], pants[2], 0f, 1f)
        lodMb.addBox(0f, 0.88f, 0f, 0.52f, 0.62f, 0.28f, MaterialType.CMU_BLOCK, shirt[0], shirt[1], shirt[2], 0f, 1f)
        lodMb.addBox(0f, 1.50f, 0f, 0.26f, 0.30f, 0.26f, MaterialType.CMU_BLOCK, headgear[0], headgear[1], headgear[2], 0f, 1f)

        return HumanoidMeshSet(
            torso = torsoMb.buildAndUpload(),
            head = headMb.buildAndUpload(),
            leftLeg = leftLeg,
            rightLeg = rightLeg,
            leftArm = leftArm,
            rightArm = rightArm,
            lowDetailStandin = lodMb.buildAndUpload()
        )
    }

    private fun buildLimbLeg(offsetX: Float, pants: FloatArray): SectorRenderChunk {
        val mb = MeshBuilder("leg")
        val boot = Palette.STEEL_DARK
        mb.addBox(offsetX, -0.44f, 0f, 0.17f, 0.45f, 0.19f, MaterialType.CMU_BLOCK, pants[0], pants[1], pants[2], 0f, 1f, skipBottom = false)
        mb.addBox(offsetX, -0.76f, 0f, 0.15f, 0.34f, 0.17f, MaterialType.CMU_BLOCK, pants[0], pants[1], pants[2], 0f, 1f, skipBottom = false)
        mb.addBox(offsetX, -0.88f, 0.03f, 0.15f, 0.14f, 0.24f, MaterialType.METAL_PAINTED, boot[0], boot[1], boot[2], 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    private fun buildLimbArm(offsetX: Float, sleeve: FloatArray, brassard: Boolean): SectorRenderChunk {
        val mb = MeshBuilder("arm")
        val glove = Palette.STEEL_DARK
        mb.addBox(offsetX, -0.28f, 0f, 0.13f, 0.30f, 0.14f, MaterialType.CMU_BLOCK, sleeve[0], sleeve[1], sleeve[2], 0f, 1f, skipBottom = false)
        if (brassard) {
            mb.addBox(offsetX, -0.18f, 0f, 0.145f, 0.09f, 0.155f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
        }
        mb.addBox(offsetX, -0.54f, 0.02f, 0.11f, 0.27f, 0.12f, MaterialType.CMU_BLOCK, sleeve[0], sleeve[1], sleeve[2], 0f, 1f, skipBottom = false)
        mb.addBox(offsetX, -0.63f, 0.03f, 0.09f, 0.10f, 0.10f, MaterialType.METAL_PAINTED, glove[0], glove[1], glove[2], 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    /**
     * Fictional visual simulation rifle prop (purely static decorative 3D mesh, no operational/ballistic behavior).
     * Origin at grip, pointing toward +Z.
     */
    private fun buildFictionalRifleProp(): SectorRenderChunk {
        val mb = MeshBuilder("fictional_rifle_prop")
        val gunmetal = Palette.STEEL_DARK
        val olive = Palette.OLIVE_DARK
        // Buttstock
        mb.addBox(0f, -0.04f, -0.28f, 0.055f, 0.11f, 0.24f, MaterialType.METAL_PAINTED, olive[0], olive[1], olive[2], 0f, 1f, skipBottom = false)
        // Main receiver
        mb.addBox(0f, -0.02f, 0.0f, 0.065f, 0.10f, 0.32f, MaterialType.METAL_PAINTED, gunmetal[0], gunmetal[1], gunmetal[2], 0f, 1f, skipBottom = false)
        // Tactical handguard & barrel shroud
        mb.addBox(0f, 0.00f, 0.30f, 0.055f, 0.075f, 0.30f, MaterialType.METAL_PAINTED, olive[0], olive[1], olive[2], 0f, 1f, skipBottom = false)
        mb.addCylinderHorizontal(0f, 0.038f, 0.56f, 0.018f, 0.24f, 8, 0f, MaterialType.METAL_PAINTED, gunmetal[0], gunmetal[1], gunmetal[2])
        // Curved visual magazine & pistol grip
        mb.addBox(0f, -0.16f, 0.08f, 0.045f, 0.16f, 0.07f, MaterialType.METAL_PAINTED, gunmetal[0], gunmetal[1], gunmetal[2], 0f, 1f, skipBottom = false)
        mb.addBox(0f, -0.12f, -0.09f, 0.045f, 0.11f, 0.055f, MaterialType.METAL_PAINTED, olive[0], olive[1], olive[2], 0f, 1f, skipBottom = false)
        // Top optical sight prop
        mb.addBox(0f, 0.08f, 0.02f, 0.045f, 0.06f, 0.14f, MaterialType.METAL_PAINTED, gunmetal[0], gunmetal[1], gunmetal[2], 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    /**
     * Swinging architectural glass-and-steel door leaf (hinge at X=0, width 1.32m, height 2.50m).
     */
    private fun buildDoorLeaf(isLeft: Boolean): SectorRenderChunk {
        val mb = MeshBuilder(if (isLeft) "door_leaf_l" else "door_leaf_r")
        val dir = if (isLeft) 1f else -1f
        val leafW = 1.30f
        val midX = dir * (leafW * 0.5f)
        // Outer steel frame
        mb.addBox(midX, 0f, 0f, leafW, 2.50f, 0.10f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f, skipBottom = false)
        // Glass window inset
        mb.addBox(midX, 0.35f, 0f, leafW - 0.26f, 1.85f, 0.12f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f, skipBottom = false)
        // Push bar handle (gold/brass accent near center edge)
        val handleX = dir * (leafW - 0.22f)
        mb.addBox(handleX, 1.05f, 0.09f, 0.22f, 0.08f, 0.08f, MaterialType.METAL_PAINTED, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
        mb.addBox(handleX, 1.05f, -0.09f, 0.22f, 0.08f, 0.08f, MaterialType.METAL_PAINTED, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
        return mb.buildAndUpload()
    }

    private fun buildRadarDishMesh(): SectorRenderChunk {
        val mb = MeshBuilder("rotating_radar_dish")
        mb.addBox(0f, 0f, 0f, 1.8f, 1.2f, 1.8f, MaterialType.METAL_PAINTED, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2f)
        mb.addBox(0f, 1.15f, 0.35f, 7.6f, 2.8f, 0.42f, MaterialType.METAL_CORRUGATED, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], 0f, 2.2f)
        mb.addBox(-4.3f, 1.25f, 0.62f, 1.5f, 2.6f, 0.35f, MaterialType.METAL_CORRUGATED, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], -18f, 2f)
        mb.addBox(4.3f, 1.25f, 0.62f, 1.5f, 2.6f, 0.35f, MaterialType.METAL_CORRUGATED, Palette.CONCRETE_LIGHT[0], Palette.CONCRETE_LIGHT[1], Palette.CONCRETE_LIGHT[2], 18f, 2f)
        mb.addBox(0f, 1.6f, -0.75f, 5.2f, 1.2f, 1.3f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 2f)
        mb.addBox(0f, 2.35f, 1.8f, 0.32f, 0.32f, 2.8f, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2], 0f, 2f)
        mb.addBox(0f, 4.05f, 0.35f, 0.32f, 0.32f, 0.32f, MaterialType.EMISSIVE_LIGHT, Palette.BEACON_RED[0], Palette.BEACON_RED[1], Palette.BEACON_RED[2], 0f, 1f)
        return mb.buildAndUpload()
    }

    private fun buildFlagMesh(): SectorRenderChunk {
        val mb = MeshBuilder("ceremonial_flag")
        mb.addBox(1.45f, -0.55f, 0f, 2.8f, 0.55f, 0.06f, MaterialType.MARKING_PAINT, Palette.OLIVE_DRAB[0], Palette.OLIVE_DRAB[1], Palette.OLIVE_DRAB[2], 0f, 2f, skipBottom = false)
        mb.addBox(1.45f, -1.10f, 0f, 2.8f, 0.55f, 0.06f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 2f, skipBottom = false)
        mb.addBox(1.45f, -1.65f, 0f, 2.8f, 0.55f, 0.06f, MaterialType.MARKING_PAINT, Palette.OLIVE_DARK[0], Palette.OLIVE_DARK[1], Palette.OLIVE_DARK[2], 0f, 2f, skipBottom = false)
        return mb.buildAndUpload()
    }
}
