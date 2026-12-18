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
    MEDICAL_PATIENT,
    // Update 11: Enhanced Commander Player Rig + Distinct Unit Uniforms for every base unit
    PLAYER_COMMANDER,
    AIR_DEFENSE_UNIT,
    MISSILE_UNIT,
    LOGISTICS_CREW,
    MAINTENANCE_TECH,
    AIRFIELD_CREW,
    ADMIN_OFFICER,
    FACTORY_STAFF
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
    val playerRig: HumanoidMeshSet get() = soldierRigs.getValue(SoldierAppearance.PLAYER_COMMANDER)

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
 * Builds articulated 3D human soldier, commander, industrial, kitchen, and medical rigs
 * (16 distinct uniform variants + LOD stand-ins), a fictional simulation rifle prop,
 * animated swinging building door leaves, rotating Air Defense radar dish, and ceremonial parade flags.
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
        var patchColor: FloatArray? = null
        var hasEpaulets = false
        var hasHighVisBand = false
        var headgearStyle = 0 // 0=combat helmet, 1=beret, 2=cap/peaked, 3=hard hat/headset, 4=chef, 5=nurse, 6=hair

        val isCommander = (appearance == SoldierAppearance.PLAYER_COMMANDER)
        val isLeader = (appearance == SoldierAppearance.LEADER_OFFICER)
        val isGuard = (appearance == SoldierAppearance.GUARD_HEAVY)
        val isChef = (appearance == SoldierAppearance.CHEF_WHITE)
        val isDoctor = (appearance == SoldierAppearance.MEDICAL_DOCTOR)
        val isNurse = (appearance == SoldierAppearance.MEDICAL_NURSE)
        val isPatient = (appearance == SoldierAppearance.MEDICAL_PATIENT)
        val isCivilianStaff = isChef || isDoctor || isNurse || isPatient

        when (appearance) {
            SoldierAppearance.PLAYER_COMMANDER -> {
                shirt = floatArrayOf(0.26f, 0.34f, 0.24f)      // Deep tactical command olive
                vest = floatArrayOf(0.20f, 0.24f, 0.19f)       // Layered command plate carrier
                pants = floatArrayOf(0.32f, 0.36f, 0.28f)      // Tailored tactical trousers
                headgear = floatArrayOf(0.18f, 0.23f, 0.17f)   // Sculpted commander tactical helmet
                skin = floatArrayOf(0.75f, 0.60f, 0.49f)
                patchColor = Palette.MARKING_YELLOW            // Gold commander shoulder insignia
                hasEpaulets = true
                headgearStyle = 0
            }
            SoldierAppearance.REGULAR_OLIVE -> {
                shirt = Palette.OLIVE_DRAB
                vest = Palette.KHAKI_SAND
                pants = Palette.KHAKI_SAND
                headgear = Palette.OLIVE_DARK
                skin = floatArrayOf(0.76f, 0.61f, 0.50f)
                patchColor = Palette.OLIVE_DARK
            }
            SoldierAppearance.DESERT_PATROL -> {
                shirt = Palette.KHAKI_SAND
                vest = Palette.OLIVE_DRAB
                pants = floatArrayOf(0.58f, 0.53f, 0.42f)
                headgear = Palette.KHAKI_SAND
                skin = floatArrayOf(0.68f, 0.52f, 0.41f)
                patchColor = Palette.OLIVE_DRAB
            }
            SoldierAppearance.GUARD_HEAVY -> {
                shirt = Palette.OLIVE_DARK
                vest = Palette.STEEL_DARK
                pants = Palette.OLIVE_DARK
                headgear = Palette.STEEL_DARK
                skin = floatArrayOf(0.72f, 0.57f, 0.46f)
                patchColor = Palette.MARKING_YELLOW
                hasHighVisBand = true
            }
            SoldierAppearance.LEADER_OFFICER -> {
                shirt = floatArrayOf(0.28f, 0.35f, 0.25f)
                vest = Palette.OLIVE_DARK
                pants = floatArrayOf(0.32f, 0.37f, 0.27f)
                headgear = Palette.HAZARD_RED // Distinct crimson instructor/command beret
                skin = floatArrayOf(0.74f, 0.59f, 0.48f)
                patchColor = Palette.MARKING_YELLOW
                hasEpaulets = true
                headgearStyle = 1
            }
            SoldierAppearance.AIR_DEFENSE_UNIT -> {
                shirt = floatArrayOf(0.24f, 0.37f, 0.42f)      // Slate-teal air defense jacket
                vest = floatArrayOf(0.18f, 0.24f, 0.28f)       // Dark tactical radar rig
                pants = floatArrayOf(0.22f, 0.30f, 0.35f)      // Matching slate trousers
                headgear = floatArrayOf(0.16f, 0.32f, 0.38f)   // Air-defense slate helmet/beret
                skin = floatArrayOf(0.74f, 0.59f, 0.48f)
                patchColor = floatArrayOf(0.24f, 0.78f, 0.86f) // Cyan radar insignia patch
                headgearStyle = 0
            }
            SoldierAppearance.MISSILE_UNIT -> {
                shirt = floatArrayOf(0.25f, 0.27f, 0.26f)      // Strategic charcoal-olive tunic
                vest = floatArrayOf(0.19f, 0.20f, 0.21f)       // Heavy strategic vest
                pants = floatArrayOf(0.23f, 0.25f, 0.24f)
                headgear = floatArrayOf(0.46f, 0.16f, 0.14f)   // Deep burgundy strategic beret
                skin = floatArrayOf(0.73f, 0.58f, 0.47f)
                patchColor = Palette.HAZARD_RED                // Crimson strategic shoulder flash
                headgearStyle = 1
            }
            SoldierAppearance.LOGISTICS_CREW -> {
                shirt = floatArrayOf(0.68f, 0.60f, 0.44f)      // Desert tan logistics uniform
                vest = floatArrayOf(0.78f, 0.56f, 0.16f)       // Amber logistics utility vest
                pants = floatArrayOf(0.46f, 0.41f, 0.32f)
                headgear = floatArrayOf(0.54f, 0.48f, 0.35f)   // Tan logistics cap
                skin = floatArrayOf(0.71f, 0.56f, 0.45f)
                patchColor = Palette.MARKING_YELLOW
                hasHighVisBand = true
                headgearStyle = 2
            }
            SoldierAppearance.MAINTENANCE_TECH -> {
                shirt = floatArrayOf(0.22f, 0.29f, 0.38f)      // Industrial navy-slate coveralls
                vest = floatArrayOf(0.32f, 0.34f, 0.36f)       // Tool harness vest
                pants = floatArrayOf(0.20f, 0.26f, 0.34f)
                headgear = Palette.MARKING_YELLOW              // Yellow industrial safety hard-hat
                skin = floatArrayOf(0.70f, 0.55f, 0.45f)
                patchColor = Palette.MARKING_YELLOW
                headgearStyle = 3
            }
            SoldierAppearance.AIRFIELD_CREW -> {
                shirt = floatArrayOf(0.18f, 0.25f, 0.38f)      // Flight-line navy uniform
                vest = floatArrayOf(0.90f, 0.54f, 0.14f)       // High-vis orange-amber flight vest
                pants = floatArrayOf(0.17f, 0.21f, 0.30f)
                headgear = floatArrayOf(0.88f, 0.88f, 0.86f)   // White flight-deck headset helmet
                skin = floatArrayOf(0.75f, 0.60f, 0.49f)
                patchColor = floatArrayOf(0.26f, 0.68f, 0.94f) // Sky-blue aviation patch
                hasHighVisBand = true
                headgearStyle = 3
            }
            SoldierAppearance.ADMIN_OFFICER -> {
                shirt = floatArrayOf(0.36f, 0.42f, 0.31f)      // Dress olive HQ command tunic
                vest = floatArrayOf(0.30f, 0.35f, 0.26f)       // Fitted command jacket trim
                pants = floatArrayOf(0.26f, 0.30f, 0.24f)
                headgear = floatArrayOf(0.22f, 0.27f, 0.20f)   // Officer peaked garrison cap
                skin = floatArrayOf(0.76f, 0.61f, 0.50f)
                patchColor = Palette.MARKING_YELLOW
                hasEpaulets = true
                headgearStyle = 2
            }
            SoldierAppearance.FACTORY_STAFF -> {
                shirt = floatArrayOf(0.28f, 0.32f, 0.36f)      // Charcoal-blue factory workwear
                vest = floatArrayOf(0.22f, 0.24f, 0.27f)       // Industrial safety apron/vest
                pants = floatArrayOf(0.22f, 0.24f, 0.28f)
                headgear = floatArrayOf(0.86f, 0.48f, 0.14f)   // Orange industrial safety helmet
                skin = floatArrayOf(0.72f, 0.57f, 0.46f)
                patchColor = floatArrayOf(0.92f, 0.60f, 0.18f)
                hasHighVisBand = true
                headgearStyle = 3
            }
            SoldierAppearance.CHEF_WHITE -> {
                shirt = floatArrayOf(0.94f, 0.95f, 0.96f)
                vest = floatArrayOf(0.20f, 0.22f, 0.25f)
                pants = floatArrayOf(0.18f, 0.20f, 0.23f)
                headgear = floatArrayOf(0.96f, 0.97f, 0.98f)
                skin = floatArrayOf(0.73f, 0.58f, 0.47f)
                headgearStyle = 4
            }
            SoldierAppearance.MEDICAL_DOCTOR -> {
                shirt = floatArrayOf(0.93f, 0.96f, 0.97f)
                vest = floatArrayOf(0.20f, 0.50f, 0.58f)
                pants = floatArrayOf(0.22f, 0.28f, 0.34f)
                headgear = floatArrayOf(0.20f, 0.16f, 0.14f)
                skin = floatArrayOf(0.77f, 0.62f, 0.52f)
                headgearStyle = 6
            }
            SoldierAppearance.MEDICAL_NURSE -> {
                shirt = floatArrayOf(0.18f, 0.58f, 0.64f)
                vest = floatArrayOf(0.14f, 0.48f, 0.55f)
                pants = floatArrayOf(0.16f, 0.52f, 0.58f)
                headgear = floatArrayOf(0.92f, 0.96f, 0.98f)
                skin = floatArrayOf(0.71f, 0.56f, 0.46f)
                headgearStyle = 5
            }
            SoldierAppearance.MEDICAL_PATIENT -> {
                shirt = floatArrayOf(0.66f, 0.78f, 0.86f)
                vest = floatArrayOf(0.58f, 0.72f, 0.80f)
                pants = floatArrayOf(0.54f, 0.66f, 0.75f)
                headgear = floatArrayOf(0.24f, 0.19f, 0.15f)
                skin = floatArrayOf(0.74f, 0.59f, 0.49f)
                headgearStyle = 6
            }
        }

        // 1. Torso (origin at pelvis Y = 0.90m, extends upward +0.58m with improved realistic proportions)
        val torsoMb = MeshBuilder("torso_$appearance")
        if (isCivilianStaff) {
            torsoMb.addBox(0f, -0.04f, 0f, 0.40f, 0.15f, 0.24f, MaterialType.CMU_BLOCK, pants[0], pants[1], pants[2], 0f, 1f, skipBottom = false)
            torsoMb.addBox(0f, 0.10f, 0f, 0.43f, 0.48f, 0.25f, MaterialType.CMU_BLOCK, shirt[0], shirt[1], shirt[2], 0f, 1f, skipBottom = false)
            when {
                isChef -> {
                    torsoMb.addBox(0f, -0.10f, 0.135f, 0.38f, 0.44f, 0.03f, MaterialType.CMU_BLOCK, vest[0], vest[1], vest[2], 0f, 1f, skipBottom = false)
                    torsoMb.addBox(0f, 0.51f, 0.132f, 0.20f, 0.05f, 0.02f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1f)
                }
                isDoctor -> {
                    torsoMb.addBox(0f, 0.18f, 0.132f, 0.13f, 0.36f, 0.02f, MaterialType.CMU_BLOCK, vest[0], vest[1], vest[2], 0f, 1f)
                    torsoMb.addBox(-0.14f, 0.44f, 0.135f, 0.04f, 0.14f, 0.03f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
                    torsoMb.addBox(0.14f, 0.44f, 0.135f, 0.04f, 0.14f, 0.03f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
                    torsoMb.addBox(0.12f, 0.38f, 0.142f, 0.08f, 0.06f, 0.02f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1f)
                }
                isNurse -> {
                    torsoMb.addBox(-0.11f, 0.40f, 0.135f, 0.09f, 0.07f, 0.02f, MaterialType.CONCRETE, Palette.WHITE_MEDICAL[0], Palette.WHITE_MEDICAL[1], Palette.WHITE_MEDICAL[2], 0f, 1f)
                    torsoMb.addBox(-0.11f, 0.40f, 0.144f, 0.05f, 0.03f, 0.01f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1f)
                }
                else -> {
                    torsoMb.addBox(0f, 0.50f, 0.13f, 0.24f, 0.06f, 0.02f, MaterialType.CONCRETE, Palette.WHITE_MEDICAL[0], Palette.WHITE_MEDICAL[1], Palette.WHITE_MEDICAL[2], 0f, 1f)
                }
            }
        } else {
            // Pelvis + tapered waist + sculpted military duty belt with buckle & side pouches
            torsoMb.addBox(0f, -0.05f, 0f, 0.40f, 0.15f, 0.24f, MaterialType.CMU_BLOCK, pants[0], pants[1], pants[2], 0f, 1f, skipBottom = false)
            torsoMb.addBox(0f, 0.06f, 0f, 0.43f, 0.07f, 0.27f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, skipBottom = false)
            torsoMb.addBox(0f, 0.07f, 0.145f, 0.09f, 0.05f, 0.02f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
            // Upper torso jacket + tailored collar
            torsoMb.addBox(0f, 0.11f, 0f, 0.44f, 0.47f, 0.26f, MaterialType.CMU_BLOCK, shirt[0], shirt[1], shirt[2], 0f, 1f, skipBottom = false)
            torsoMb.addCylinderY(0f, 0.56f, 0f, 0.11f, 0.10f, 0.05f, 8, MaterialType.CMU_BLOCK, shirt[0] * 0.85f, shirt[1] * 0.85f, shirt[2] * 0.85f)
            // Unit tactical vest / utility harness
            torsoMb.addBox(0f, 0.17f, 0f, 0.46f, 0.35f, 0.295f, MaterialType.METAL_PAINTED, vest[0], vest[1], vest[2], 0f, 1f, skipBottom = false)

            // Enhanced commander & unit front chest rig pouches
            if (isCommander || isLeader || isGuard || appearance == SoldierAppearance.AIR_DEFENSE_UNIT || appearance == SoldierAppearance.MISSILE_UNIT) {
                for (px in floatArrayOf(-0.12f, 0f, 0.12f)) {
                    torsoMb.addBox(px, 0.20f, 0.155f, 0.095f, 0.13f, 0.045f, MaterialType.CMU_BLOCK, vest[0] * 0.82f, vest[1] * 0.82f, vest[2] * 0.82f, 0f, 1f, skipBottom = false)
                }
            }
            // Rear field/comms pack (slimmer for admin officers)
            if (appearance != SoldierAppearance.ADMIN_OFFICER) {
                torsoMb.addBox(0f, 0.17f, -0.205f, 0.31f, 0.35f, 0.135f, MaterialType.CMU_BLOCK, vest[0] * 0.85f, vest[1] * 0.85f, vest[2] * 0.85f, 0f, 1f, skipBottom = false)
            }
            if (hasEpaulets) {
                // Gold officer/commander shoulder epaulets, chest command insignia & comms whip
                torsoMb.addBox(-0.22f, 0.55f, 0f, 0.11f, 0.045f, 0.13f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
                torsoMb.addBox(0.22f, 0.55f, 0f, 0.11f, 0.045f, 0.13f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
                torsoMb.addBox(0f, 0.41f, 0.156f, 0.22f, 0.06f, 0.03f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
                if (isCommander || isLeader) {
                    torsoMb.addCylinderY(-0.12f, 0.52f, -0.22f, 0.013f, 0.007f, 0.60f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2])
                }
            }
            if (hasHighVisBand) {
                val bandC = if (appearance == SoldierAppearance.AIRFIELD_CREW || appearance == SoldierAppearance.LOGISTICS_CREW) {
                    Palette.MARKING_WHITE
                } else {
                    Palette.MARKING_YELLOW
                }
                torsoMb.addBox(0f, 0.36f, 0.156f, 0.42f, 0.055f, 0.03f, MaterialType.MARKING_PAINT, bandC[0], bandC[1], bandC[2], 0f, 1f)
                torsoMb.addBox(0f, 0.36f, -0.156f, 0.42f, 0.055f, 0.03f, MaterialType.MARKING_PAINT, bandC[0], bandC[1], bandC[2], 0f, 1f)
            } else if (patchColor != null && !hasEpaulets) {
                // Distinct unit chest badge so every unit is recognizable from the front in formation
                torsoMb.addBox(0.11f, 0.41f, 0.156f, 0.11f, 0.06f, 0.025f, MaterialType.MARKING_PAINT, patchColor[0], patchColor[1], patchColor[2], 0f, 1f)
                torsoMb.addCylinderY(-0.12f, 0.52f, -0.22f, 0.011f, 0.007f, 0.44f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2])
            }
        }

        // 2. Head & Detailed 3D Facial Features (origin at neck base Y = 0.0, extends upward +0.34m, facing +Z)
        val headMb = MeshBuilder("head_$appearance")
        val skinShadow = floatArrayOf(skin[0] * 0.86f, skin[1] * 0.84f, skin[2] * 0.82f)
        val browHair = floatArrayOf(0.14f, 0.11f, 0.09f)
        val lipColor = floatArrayOf(skin[0] * 0.78f, skin[1] * 0.56f, skin[2] * 0.52f)
        val eyeWhite = floatArrayOf(0.94f, 0.94f, 0.92f)
        val irisDark = floatArrayOf(0.10f, 0.08f, 0.07f)

        // Sculpted neck + collar transition + cranium + contoured jawline/chin
        headMb.addCylinderY(0f, 0f, 0f, 0.068f, 0.062f, 0.095f, 8, MaterialType.CONCRETE, skinShadow[0], skinShadow[1], skinShadow[2])
        headMb.addDome(0f, 0.182f, 0f, 0.120f, 0.136f, 0.128f, 6, 10, MaterialType.CONCRETE, skin[0], skin[1], skin[2], fullSphere = true)
        // Contoured lower jaw / chin structure
        headMb.addBox(0f, 0.072f, 0.036f, 0.145f, 0.068f, 0.132f, MaterialType.CONCRETE, skin[0], skin[1], skin[2], 0f, 1f)
        headMb.addBox(0f, 0.058f, 0.078f, 0.082f, 0.040f, 0.068f, MaterialType.CONCRETE, skinShadow[0], skinShadow[1], skinShadow[2], 0f, 1f)
        // Left & Right sculpted ears
        headMb.addBox(-0.124f, 0.160f, -0.008f, 0.022f, 0.056f, 0.038f, MaterialType.CONCRETE, skinShadow[0], skinShadow[1], skinShadow[2], 0f, 1f)
        headMb.addBox(0.124f, 0.160f, -0.008f, 0.022f, 0.056f, 0.038f, MaterialType.CONCRETE, skinShadow[0], skinShadow[1], skinShadow[2], 0f, 1f)
        // Sculpted nose bridge & tip
        headMb.addBox(0f, 0.148f, 0.128f, 0.024f, 0.044f, 0.028f, MaterialType.CONCRETE, skin[0], skin[1], skin[2], 0f, 1f)
        headMb.addBox(0f, 0.136f, 0.138f, 0.030f, 0.020f, 0.020f, MaterialType.CONCRETE, skinShadow[0], skinShadow[1], skinShadow[2], 0f, 1f)
        // Left & Right Eyes (white sclera + dark iris/pupil) + expressive eyebrows
        for (ex in floatArrayOf(-0.044f, 0.044f)) {
            headMb.addBox(ex, 0.180f, 0.118f, 0.034f, 0.017f, 0.012f, MaterialType.CONCRETE, eyeWhite[0], eyeWhite[1], eyeWhite[2], 0f, 1f)
            headMb.addBox(ex, 0.180f, 0.124f, 0.016f, 0.015f, 0.008f, MaterialType.METAL_PAINTED, irisDark[0], irisDark[1], irisDark[2], 0f, 1f)
            headMb.addBox(ex, 0.200f, 0.120f, 0.042f, 0.011f, 0.014f, MaterialType.CMU_BLOCK, browHair[0], browHair[1], browHair[2], 0f, 1f)
        }
        // Defined mouth / lips (neutral calm military expression)
        headMb.addBox(0f, 0.104f, 0.118f, 0.054f, 0.014f, 0.014f, MaterialType.CMU_BLOCK, lipColor[0], lipColor[1], lipColor[2], 0f, 1f)
        // Subtle jawline/sideburn hair trim on sides & back of neck
        headMb.addBox(-0.114f, 0.185f, -0.025f, 0.018f, 0.055f, 0.065f, MaterialType.CMU_BLOCK, browHair[0], browHair[1], browHair[2], 0f, 1f)
        headMb.addBox(0.114f, 0.185f, -0.025f, 0.018f, 0.055f, 0.065f, MaterialType.CMU_BLOCK, browHair[0], browHair[1], browHair[2], 0f, 1f)

        when (headgearStyle) {
            1 -> {
                // Distinct tilted beret with gold/silver unit crest badge
                headMb.addDome(0.02f, 0.242f, -0.01f, 0.156f, 0.098f, 0.156f, 5, 10, MaterialType.CMU_BLOCK, headgear[0], headgear[1], headgear[2], fullSphere = false)
                headMb.addBox(0.02f, 0.262f, 0.136f, 0.058f, 0.056f, 0.036f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
            }
            2 -> {
                // Officer peaked garrison cap / logistics patrol cap with visor brim (seated cleanly above brows)
                headMb.addCylinderY(0f, 0.232f, -0.01f, 0.138f, 0.152f, 0.084f, 10, MaterialType.CMU_BLOCK, headgear[0], headgear[1], headgear[2])
                headMb.addBox(0f, 0.224f, 0.138f, 0.195f, 0.024f, 0.105f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
                headMb.addBox(0f, 0.272f, 0.134f, 0.054f, 0.044f, 0.028f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
            }
            3 -> {
                // Industrial hard-hat / Airfield flight-deck headset helmet
                headMb.addDome(0f, 0.220f, -0.01f, 0.150f, 0.128f, 0.158f, 6, 10, MaterialType.METAL_PAINTED, headgear[0], headgear[1], headgear[2], fullSphere = false)
                headMb.addBox(0f, 0.222f, 0.138f, 0.20f, 0.026f, 0.075f, MaterialType.METAL_PAINTED, headgear[0], headgear[1], headgear[2], 0f, 1f)
                // Side ear-defender comms cups for flight/maintenance crew
                headMb.addBox(-0.145f, 0.162f, 0f, 0.042f, 0.085f, 0.080f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
                headMb.addBox(0.145f, 0.162f, 0f, 0.042f, 0.085f, 0.080f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
            }
            4 -> {
                // Tall white pleated culinary chef toque hat
                headMb.addCylinderY(0f, 0.25f, 0f, 0.135f, 0.145f, 0.11f, 10, MaterialType.CONCRETE, headgear[0], headgear[1], headgear[2])
                headMb.addDome(0f, 0.36f, 0f, 0.155f, 0.11f, 0.155f, 5, 10, MaterialType.CONCRETE, headgear[0], headgear[1], headgear[2], fullSphere = false)
            }
            5 -> {
                // Clean surgical/clinical cap with red emblem
                headMb.addDome(0f, 0.218f, -0.01f, 0.140f, 0.118f, 0.145f, 5, 10, MaterialType.CONCRETE, headgear[0], headgear[1], headgear[2], fullSphere = false)
                headMb.addBox(0f, 0.246f, 0.128f, 0.095f, 0.038f, 0.028f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1f)
            }
            6 -> {
                // Natural sculpted dark hair dome above forehead
                headMb.addDome(0f, 0.214f, -0.015f, 0.132f, 0.118f, 0.138f, 5, 10, MaterialType.CMU_BLOCK, headgear[0], headgear[1], headgear[2], fullSphere = false)
            }
            else -> {
                // Combat tactical helmet shell seated above forehead (goggles parked on helmet brow so eyes remain visible!)
                headMb.addDome(0f, 0.218f, -0.01f, 0.150f, 0.138f, 0.158f, 6, 10, MaterialType.METAL_PAINTED, headgear[0], headgear[1], headgear[2], fullSphere = false)
                headMb.addBox(0f, 0.248f, 0.134f, 0.185f, 0.048f, 0.042f, MaterialType.GLASS, 0.18f, 0.24f, 0.28f, 0f, 1f)
                if (isCommander) {
                    // Commander gold front helmet insignia bar + tactical headset ear-cups
                    headMb.addBox(0f, 0.295f, 0.134f, 0.07f, 0.032f, 0.024f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
                    headMb.addBox(-0.142f, 0.162f, 0f, 0.038f, 0.078f, 0.072f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
                    headMb.addBox(0.142f, 0.162f, 0f, 0.038f, 0.078f, 0.072f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
                }
            }
        }

        // 3. Legs & Arms (hip/shoulder pivoted, with realistic tactical knee pads & unit shoulder patches!)
        val hasKneePads = !isCivilianStaff && appearance != SoldierAppearance.ADMIN_OFFICER
        val leftLeg = buildLimbLeg(-0.128f, pants, hasKneePads)
        val rightLeg = buildLimbLeg(0.128f, pants, hasKneePads)
        val leftArm = buildLimbArm(-0.285f, shirt, patchColor)
        val rightArm = buildLimbArm(0.285f, shirt, patchColor)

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

    private fun buildLimbLeg(offsetX: Float, pants: FloatArray, hasKneePads: Boolean): SectorRenderChunk {
        val mb = MeshBuilder("leg")
        val boot = Palette.STEEL_DARK
        // Upper thigh
        mb.addBox(offsetX, -0.44f, 0f, 0.165f, 0.45f, 0.185f, MaterialType.CMU_BLOCK, pants[0], pants[1], pants[2], 0f, 1f, skipBottom = false)
        // Tactical molded knee pad
        if (hasKneePads) {
            mb.addBox(offsetX, -0.47f, 0.095f, 0.115f, 0.12f, 0.035f, MaterialType.METAL_PAINTED, boot[0], boot[1], boot[2], 0f, 1f)
        }
        // Lower shin & combat boot
        mb.addBox(offsetX, -0.76f, 0f, 0.145f, 0.34f, 0.165f, MaterialType.CMU_BLOCK, pants[0], pants[1], pants[2], 0f, 1f, skipBottom = false)
        mb.addBox(offsetX, -0.88f, 0.03f, 0.15f, 0.15f, 0.245f, MaterialType.METAL_PAINTED, boot[0], boot[1], boot[2], 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    private fun buildLimbArm(offsetX: Float, sleeve: FloatArray, patchColor: FloatArray?): SectorRenderChunk {
        val mb = MeshBuilder("arm")
        val glove = Palette.STEEL_DARK
        mb.addBox(offsetX, -0.28f, 0f, 0.125f, 0.30f, 0.135f, MaterialType.CMU_BLOCK, sleeve[0], sleeve[1], sleeve[2], 0f, 1f, skipBottom = false)
        if (patchColor != null) {
            // Crisp unit shoulder insignia patch / brassard visible from side & front
            mb.addBox(offsetX, -0.17f, 0f, 0.142f, 0.085f, 0.150f, MaterialType.MARKING_PAINT, patchColor[0], patchColor[1], patchColor[2], 0f, 1f)
        }
        mb.addBox(offsetX, -0.54f, 0.02f, 0.108f, 0.27f, 0.118f, MaterialType.CMU_BLOCK, sleeve[0], sleeve[1], sleeve[2], 0f, 1f, skipBottom = false)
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
