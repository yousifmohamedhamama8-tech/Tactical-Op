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
    FACTORY_STAFF,
    // Update 16: 10 Distinct Organized Military & Support Unit Uniforms + 10 Matching Unit Commander Variants
    UNIT_INFANTRY,
    UNIT_INFANTRY_CMD,
    UNIT_COMMANDOS,
    UNIT_COMMANDOS_CMD,
    UNIT_FROGMEN,
    UNIT_FROGMEN_CMD,
    UNIT_MARKSMANSHIP,
    UNIT_MARKSMANSHIP_CMD,
    UNIT_ENDURANCE,
    UNIT_ENDURANCE_CMD,
    UNIT_MAINTENANCE,
    UNIT_MAINTENANCE_CMD,
    UNIT_MEDICAL,
    UNIT_MEDICAL_CMD,
    UNIT_KITCHEN,
    UNIT_KITCHEN_CMD,
    UNIT_NIGHT_SECURITY,
    UNIT_NIGHT_SECURITY_CMD,
    UNIT_BALLISTIC,
    UNIT_BALLISTIC_CMD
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
    val brassBugleProp: SectorRenderChunk,
    val doorLeafLeft: SectorRenderChunk,
    val doorLeafRight: SectorRenderChunk,
    val radarDish: SectorRenderChunk,
    val ceremonialFlag: SectorRenderChunk
) {
    val playerRig: HumanoidMeshSet get() = soldierRigs.getValue(SoldierAppearance.PLAYER_COMMANDER)

    fun release() {
        soldierRigs.values.forEach { it.release() }
        fictionalRifleProp.release()
        brassBugleProp.release()
        doorLeafLeft.release()
        doorLeafRight.release()
        radarDish.release()
        ceremonialFlag.release()
    }
}

/**
 * Pure-JVM inspectable visual specification for every humanoid uniform appearance.
 * Ensures the Base Commander outfit is unmistakably distinct from every regular soldier, guard, and unit leader.
 */
data class HumanoidUniformProfile(
    val appearance: SoldierAppearance,
    val shirtRgb: FloatArray,
    val vestRgb: FloatArray,
    val pantsRgb: FloatArray,
    val headgearRgb: FloatArray,
    val skinRgb: FloatArray,
    val patchColorRgb: FloatArray?,
    val hasEpaulets: Boolean,
    val hasHighVisBand: Boolean,
    val headgearStyle: Int,
    val hasMedalRibbons: Boolean = false,
    val hasSamBrowneBelt: Boolean = false,
    val hasTrouserStripe: Boolean = false,
    val rankStarCount: Int = 0
)

/**
 * Builds articulated 3D human soldier, commander, industrial, kitchen, and medical rigs
 * (16 distinct uniform variants + LOD stand-ins), a fictional simulation rifle prop,
 * animated swinging building door leaves, rotating Air Defense radar dish, and ceremonial parade flags.
 */
object DynamicPropsBuilder {

    const val HEADGEAR_COMBAT_HELMET = 0
    const val HEADGEAR_BERET = 1
    const val HEADGEAR_GARRISON_CAP = 2
    const val HEADGEAR_SAFETY_HELMET = 3
    const val HEADGEAR_CHEF_TOQUE = 4
    const val HEADGEAR_MEDICAL_CAP = 5
    const val HEADGEAR_HAIR = 6
    const val HEADGEAR_COMMANDER_PEAKED_CAP = 7

    fun uniformProfileFor(appearance: SoldierAppearance): HumanoidUniformProfile {
        return when (appearance) {
            SoldierAppearance.PLAYER_COMMANDER -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.16f, 0.25f, 0.19f),      // Deep emerald-olive tailored command tunic
                vestRgb = floatArrayOf(0.11f, 0.17f, 0.13f),       // Tailored dark-olive ceremonial command lapels
                pantsRgb = floatArrayOf(0.13f, 0.19f, 0.15f),      // Dress-field dark command trousers
                headgearRgb = floatArrayOf(0.14f, 0.22f, 0.16f),   // Peaked Commander Officer Cap crown
                skinRgb = floatArrayOf(0.75f, 0.60f, 0.49f),
                patchColorRgb = Palette.MARKING_YELLOW,            // Gold command sleeve crest
                hasEpaulets = true,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_COMMANDER_PEAKED_CAP,
                hasMedalRibbons = true,
                hasSamBrowneBelt = true,
                hasTrouserStripe = true,
                rankStarCount = 4
            )
            SoldierAppearance.REGULAR_OLIVE -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = Palette.OLIVE_DRAB,
                vestRgb = Palette.KHAKI_SAND,
                pantsRgb = Palette.KHAKI_SAND,
                headgearRgb = Palette.OLIVE_DARK,
                skinRgb = floatArrayOf(0.76f, 0.61f, 0.50f),
                patchColorRgb = Palette.OLIVE_DARK,
                hasEpaulets = false,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_COMBAT_HELMET
            )
            SoldierAppearance.DESERT_PATROL -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = Palette.KHAKI_SAND,
                vestRgb = Palette.OLIVE_DRAB,
                pantsRgb = floatArrayOf(0.58f, 0.53f, 0.42f),
                headgearRgb = Palette.KHAKI_SAND,
                skinRgb = floatArrayOf(0.68f, 0.52f, 0.41f),
                patchColorRgb = Palette.OLIVE_DRAB,
                hasEpaulets = false,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_COMBAT_HELMET
            )
            SoldierAppearance.GUARD_HEAVY -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = Palette.OLIVE_DARK,
                vestRgb = Palette.STEEL_DARK,
                pantsRgb = Palette.OLIVE_DARK,
                headgearRgb = Palette.STEEL_DARK,
                skinRgb = floatArrayOf(0.72f, 0.57f, 0.46f),
                patchColorRgb = Palette.MARKING_YELLOW,
                hasEpaulets = false,
                hasHighVisBand = true,
                headgearStyle = HEADGEAR_COMBAT_HELMET
            )
            SoldierAppearance.LEADER_OFFICER -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.28f, 0.35f, 0.25f),
                vestRgb = Palette.OLIVE_DARK,
                pantsRgb = floatArrayOf(0.32f, 0.37f, 0.27f),
                headgearRgb = Palette.HAZARD_RED,
                skinRgb = floatArrayOf(0.74f, 0.59f, 0.48f),
                patchColorRgb = Palette.MARKING_YELLOW,
                hasEpaulets = true,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_BERET,
                rankStarCount = 2
            )
            SoldierAppearance.AIR_DEFENSE_UNIT -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.24f, 0.37f, 0.42f),
                vestRgb = floatArrayOf(0.18f, 0.24f, 0.28f),
                pantsRgb = floatArrayOf(0.22f, 0.30f, 0.35f),
                headgearRgb = floatArrayOf(0.16f, 0.32f, 0.38f),
                skinRgb = floatArrayOf(0.74f, 0.59f, 0.48f),
                patchColorRgb = floatArrayOf(0.24f, 0.78f, 0.86f),
                hasEpaulets = false,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_COMBAT_HELMET
            )
            SoldierAppearance.MISSILE_UNIT -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.25f, 0.27f, 0.26f),
                vestRgb = floatArrayOf(0.19f, 0.20f, 0.21f),
                pantsRgb = floatArrayOf(0.23f, 0.25f, 0.24f),
                headgearRgb = floatArrayOf(0.46f, 0.16f, 0.14f),
                skinRgb = floatArrayOf(0.73f, 0.58f, 0.47f),
                patchColorRgb = Palette.HAZARD_RED,
                hasEpaulets = false,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_BERET
            )
            SoldierAppearance.LOGISTICS_CREW -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.68f, 0.60f, 0.44f),
                vestRgb = floatArrayOf(0.78f, 0.56f, 0.16f),
                pantsRgb = floatArrayOf(0.46f, 0.41f, 0.32f),
                headgearRgb = floatArrayOf(0.54f, 0.48f, 0.35f),
                skinRgb = floatArrayOf(0.71f, 0.56f, 0.45f),
                patchColorRgb = Palette.MARKING_YELLOW,
                hasEpaulets = false,
                hasHighVisBand = true,
                headgearStyle = HEADGEAR_GARRISON_CAP
            )
            SoldierAppearance.MAINTENANCE_TECH -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.22f, 0.29f, 0.38f),
                vestRgb = floatArrayOf(0.32f, 0.34f, 0.36f),
                pantsRgb = floatArrayOf(0.20f, 0.26f, 0.34f),
                headgearRgb = Palette.MARKING_YELLOW,
                skinRgb = floatArrayOf(0.70f, 0.55f, 0.45f),
                patchColorRgb = Palette.MARKING_YELLOW,
                hasEpaulets = false,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_SAFETY_HELMET
            )
            SoldierAppearance.AIRFIELD_CREW -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.18f, 0.25f, 0.38f),
                vestRgb = floatArrayOf(0.90f, 0.54f, 0.14f),
                pantsRgb = floatArrayOf(0.17f, 0.21f, 0.30f),
                headgearRgb = floatArrayOf(0.88f, 0.88f, 0.86f),
                skinRgb = floatArrayOf(0.75f, 0.60f, 0.49f),
                patchColorRgb = floatArrayOf(0.26f, 0.68f, 0.94f),
                hasEpaulets = false,
                hasHighVisBand = true,
                headgearStyle = HEADGEAR_SAFETY_HELMET
            )
            SoldierAppearance.ADMIN_OFFICER -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.36f, 0.42f, 0.31f),
                vestRgb = floatArrayOf(0.30f, 0.35f, 0.26f),
                pantsRgb = floatArrayOf(0.26f, 0.30f, 0.24f),
                headgearRgb = floatArrayOf(0.22f, 0.27f, 0.20f),
                skinRgb = floatArrayOf(0.76f, 0.61f, 0.50f),
                patchColorRgb = Palette.MARKING_YELLOW,
                hasEpaulets = true,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_GARRISON_CAP,
                rankStarCount = 1
            )
            SoldierAppearance.FACTORY_STAFF -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.28f, 0.32f, 0.36f),
                vestRgb = floatArrayOf(0.22f, 0.24f, 0.27f),
                pantsRgb = floatArrayOf(0.22f, 0.24f, 0.28f),
                headgearRgb = floatArrayOf(0.86f, 0.48f, 0.14f),
                skinRgb = floatArrayOf(0.72f, 0.57f, 0.46f),
                patchColorRgb = floatArrayOf(0.92f, 0.60f, 0.18f),
                hasEpaulets = false,
                hasHighVisBand = true,
                headgearStyle = HEADGEAR_SAFETY_HELMET
            )
            SoldierAppearance.CHEF_WHITE -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.94f, 0.95f, 0.96f),
                vestRgb = floatArrayOf(0.20f, 0.22f, 0.25f),
                pantsRgb = floatArrayOf(0.18f, 0.20f, 0.23f),
                headgearRgb = floatArrayOf(0.96f, 0.97f, 0.98f),
                skinRgb = floatArrayOf(0.73f, 0.58f, 0.47f),
                patchColorRgb = null,
                hasEpaulets = false,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_CHEF_TOQUE
            )
            SoldierAppearance.MEDICAL_DOCTOR -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.93f, 0.96f, 0.97f),
                vestRgb = floatArrayOf(0.20f, 0.50f, 0.58f),
                pantsRgb = floatArrayOf(0.22f, 0.28f, 0.34f),
                headgearRgb = floatArrayOf(0.20f, 0.16f, 0.14f),
                skinRgb = floatArrayOf(0.77f, 0.62f, 0.52f),
                patchColorRgb = null,
                hasEpaulets = false,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_HAIR
            )
            SoldierAppearance.MEDICAL_NURSE -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.18f, 0.58f, 0.64f),
                vestRgb = floatArrayOf(0.14f, 0.48f, 0.55f),
                pantsRgb = floatArrayOf(0.16f, 0.52f, 0.58f),
                headgearRgb = floatArrayOf(0.92f, 0.96f, 0.98f),
                skinRgb = floatArrayOf(0.71f, 0.56f, 0.46f),
                patchColorRgb = null,
                hasEpaulets = false,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_MEDICAL_CAP
            )
            SoldierAppearance.MEDICAL_PATIENT -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.66f, 0.78f, 0.86f),
                vestRgb = floatArrayOf(0.58f, 0.72f, 0.80f),
                pantsRgb = floatArrayOf(0.54f, 0.66f, 0.75f),
                headgearRgb = floatArrayOf(0.24f, 0.19f, 0.15f),
                skinRgb = floatArrayOf(0.74f, 0.59f, 0.49f),
                patchColorRgb = null,
                hasEpaulets = false,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_HAIR
            )
            // === UPDATE 16: 10 DISTINCT UNIT UNIFORMS + 10 MATCHING UNIT COMMANDERS ===
            SoldierAppearance.UNIT_INFANTRY -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.29f, 0.36f, 0.24f),
                vestRgb = floatArrayOf(0.20f, 0.25f, 0.17f),
                pantsRgb = floatArrayOf(0.27f, 0.33f, 0.22f),
                headgearRgb = floatArrayOf(0.22f, 0.28f, 0.18f),
                skinRgb = floatArrayOf(0.75f, 0.60f, 0.49f),
                patchColorRgb = floatArrayOf(0.86f, 0.72f, 0.22f),
                hasEpaulets = false,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_COMBAT_HELMET
            )
            SoldierAppearance.UNIT_INFANTRY_CMD -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.29f, 0.36f, 0.24f),
                vestRgb = floatArrayOf(0.20f, 0.25f, 0.17f),
                pantsRgb = floatArrayOf(0.27f, 0.33f, 0.22f),
                headgearRgb = floatArrayOf(0.24f, 0.34f, 0.20f),
                skinRgb = floatArrayOf(0.75f, 0.60f, 0.49f),
                patchColorRgb = floatArrayOf(0.86f, 0.72f, 0.22f),
                hasEpaulets = true,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_BERET,
                rankStarCount = 2
            )
            SoldierAppearance.UNIT_COMMANDOS -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.14f, 0.15f, 0.17f),
                vestRgb = floatArrayOf(0.10f, 0.11f, 0.13f),
                pantsRgb = floatArrayOf(0.13f, 0.14f, 0.16f),
                headgearRgb = floatArrayOf(0.62f, 0.12f, 0.14f),
                skinRgb = floatArrayOf(0.73f, 0.58f, 0.47f),
                patchColorRgb = floatArrayOf(0.86f, 0.22f, 0.20f),
                hasEpaulets = false,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_BERET
            )
            SoldierAppearance.UNIT_COMMANDOS_CMD -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.14f, 0.15f, 0.17f),
                vestRgb = floatArrayOf(0.10f, 0.11f, 0.13f),
                pantsRgb = floatArrayOf(0.13f, 0.14f, 0.16f),
                headgearRgb = floatArrayOf(0.68f, 0.14f, 0.16f),
                skinRgb = floatArrayOf(0.73f, 0.58f, 0.47f),
                patchColorRgb = floatArrayOf(0.86f, 0.22f, 0.20f),
                hasEpaulets = true,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_BERET,
                rankStarCount = 2
            )
            SoldierAppearance.UNIT_FROGMEN -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.10f, 0.24f, 0.42f),
                vestRgb = floatArrayOf(0.08f, 0.36f, 0.44f),
                pantsRgb = floatArrayOf(0.09f, 0.20f, 0.36f),
                headgearRgb = floatArrayOf(0.08f, 0.28f, 0.48f),
                skinRgb = floatArrayOf(0.72f, 0.57f, 0.46f),
                patchColorRgb = floatArrayOf(0.20f, 0.84f, 0.92f),
                hasEpaulets = false,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_GARRISON_CAP
            )
            SoldierAppearance.UNIT_FROGMEN_CMD -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.10f, 0.24f, 0.42f),
                vestRgb = floatArrayOf(0.08f, 0.36f, 0.44f),
                pantsRgb = floatArrayOf(0.09f, 0.20f, 0.36f),
                headgearRgb = floatArrayOf(0.08f, 0.32f, 0.54f),
                skinRgb = floatArrayOf(0.72f, 0.57f, 0.46f),
                patchColorRgb = floatArrayOf(0.20f, 0.84f, 0.92f),
                hasEpaulets = true,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_BERET,
                rankStarCount = 2
            )
            SoldierAppearance.UNIT_MARKSMANSHIP -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.66f, 0.58f, 0.42f),
                vestRgb = floatArrayOf(0.48f, 0.39f, 0.26f),
                pantsRgb = floatArrayOf(0.60f, 0.52f, 0.38f),
                headgearRgb = floatArrayOf(0.58f, 0.50f, 0.36f),
                skinRgb = floatArrayOf(0.70f, 0.55f, 0.44f),
                patchColorRgb = floatArrayOf(0.90f, 0.56f, 0.16f),
                hasEpaulets = false,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_COMBAT_HELMET
            )
            SoldierAppearance.UNIT_MARKSMANSHIP_CMD -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.66f, 0.58f, 0.42f),
                vestRgb = floatArrayOf(0.48f, 0.39f, 0.26f),
                pantsRgb = floatArrayOf(0.60f, 0.52f, 0.38f),
                headgearRgb = floatArrayOf(0.54f, 0.44f, 0.30f),
                skinRgb = floatArrayOf(0.70f, 0.55f, 0.44f),
                patchColorRgb = floatArrayOf(0.90f, 0.56f, 0.16f),
                hasEpaulets = true,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_GARRISON_CAP,
                rankStarCount = 2
            )
            SoldierAppearance.UNIT_ENDURANCE -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.24f, 0.50f, 0.34f),
                vestRgb = floatArrayOf(0.18f, 0.38f, 0.26f),
                pantsRgb = floatArrayOf(0.20f, 0.24f, 0.24f),
                headgearRgb = floatArrayOf(0.18f, 0.42f, 0.28f),
                skinRgb = floatArrayOf(0.74f, 0.59f, 0.48f),
                patchColorRgb = floatArrayOf(0.36f, 0.86f, 0.46f),
                hasEpaulets = false,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_GARRISON_CAP
            )
            SoldierAppearance.UNIT_ENDURANCE_CMD -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.24f, 0.50f, 0.34f),
                vestRgb = floatArrayOf(0.18f, 0.38f, 0.26f),
                pantsRgb = floatArrayOf(0.20f, 0.24f, 0.24f),
                headgearRgb = floatArrayOf(0.18f, 0.46f, 0.30f),
                skinRgb = floatArrayOf(0.74f, 0.59f, 0.48f),
                patchColorRgb = floatArrayOf(0.36f, 0.86f, 0.46f),
                hasEpaulets = true,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_BERET,
                rankStarCount = 2
            )
            SoldierAppearance.UNIT_MAINTENANCE -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.20f, 0.34f, 0.56f),
                vestRgb = floatArrayOf(0.32f, 0.35f, 0.38f),
                pantsRgb = floatArrayOf(0.18f, 0.30f, 0.50f),
                headgearRgb = floatArrayOf(0.92f, 0.76f, 0.14f),
                skinRgb = floatArrayOf(0.71f, 0.56f, 0.45f),
                patchColorRgb = floatArrayOf(0.95f, 0.78f, 0.16f),
                hasEpaulets = false,
                hasHighVisBand = true,
                headgearStyle = HEADGEAR_SAFETY_HELMET
            )
            SoldierAppearance.UNIT_MAINTENANCE_CMD -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.20f, 0.34f, 0.56f),
                vestRgb = floatArrayOf(0.32f, 0.35f, 0.38f),
                pantsRgb = floatArrayOf(0.18f, 0.30f, 0.50f),
                headgearRgb = floatArrayOf(0.92f, 0.93f, 0.95f),
                skinRgb = floatArrayOf(0.71f, 0.56f, 0.45f),
                patchColorRgb = floatArrayOf(0.95f, 0.78f, 0.16f),
                hasEpaulets = true,
                hasHighVisBand = true,
                headgearStyle = HEADGEAR_SAFETY_HELMET,
                rankStarCount = 2
            )
            SoldierAppearance.UNIT_MEDICAL -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.92f, 0.96f, 0.97f),
                vestRgb = floatArrayOf(0.16f, 0.56f, 0.62f),
                pantsRgb = floatArrayOf(0.16f, 0.50f, 0.56f),
                headgearRgb = floatArrayOf(0.95f, 0.97f, 0.99f),
                skinRgb = floatArrayOf(0.76f, 0.61f, 0.50f),
                patchColorRgb = floatArrayOf(0.86f, 0.16f, 0.18f),
                hasEpaulets = false,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_MEDICAL_CAP
            )
            SoldierAppearance.UNIT_MEDICAL_CMD -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.92f, 0.96f, 0.97f),
                vestRgb = floatArrayOf(0.16f, 0.56f, 0.62f),
                pantsRgb = floatArrayOf(0.16f, 0.50f, 0.56f),
                headgearRgb = floatArrayOf(0.92f, 0.95f, 0.98f),
                skinRgb = floatArrayOf(0.76f, 0.61f, 0.50f),
                patchColorRgb = floatArrayOf(0.86f, 0.16f, 0.18f),
                hasEpaulets = true,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_GARRISON_CAP,
                rankStarCount = 2
            )
            SoldierAppearance.UNIT_KITCHEN -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.96f, 0.95f, 0.92f),
                vestRgb = floatArrayOf(0.22f, 0.24f, 0.28f),
                pantsRgb = floatArrayOf(0.18f, 0.19f, 0.22f),
                headgearRgb = floatArrayOf(0.98f, 0.98f, 0.99f),
                skinRgb = floatArrayOf(0.73f, 0.58f, 0.47f),
                patchColorRgb = floatArrayOf(0.88f, 0.42f, 0.16f),
                hasEpaulets = false,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_CHEF_TOQUE
            )
            SoldierAppearance.UNIT_KITCHEN_CMD -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.96f, 0.95f, 0.92f),
                vestRgb = floatArrayOf(0.22f, 0.24f, 0.28f),
                pantsRgb = floatArrayOf(0.18f, 0.19f, 0.22f),
                headgearRgb = floatArrayOf(0.98f, 0.96f, 0.88f),
                skinRgb = floatArrayOf(0.73f, 0.58f, 0.47f),
                patchColorRgb = floatArrayOf(0.88f, 0.42f, 0.16f),
                hasEpaulets = true,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_CHEF_TOQUE,
                rankStarCount = 2
            )
            SoldierAppearance.UNIT_NIGHT_SECURITY -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.16f, 0.18f, 0.24f),
                vestRgb = floatArrayOf(0.22f, 0.24f, 0.29f),
                pantsRgb = floatArrayOf(0.15f, 0.17f, 0.22f),
                headgearRgb = floatArrayOf(0.18f, 0.20f, 0.26f),
                skinRgb = floatArrayOf(0.72f, 0.57f, 0.46f),
                patchColorRgb = floatArrayOf(0.94f, 0.80f, 0.26f),
                hasEpaulets = false,
                hasHighVisBand = true,
                headgearStyle = HEADGEAR_COMBAT_HELMET
            )
            SoldierAppearance.UNIT_NIGHT_SECURITY_CMD -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.16f, 0.18f, 0.24f),
                vestRgb = floatArrayOf(0.22f, 0.24f, 0.29f),
                pantsRgb = floatArrayOf(0.15f, 0.17f, 0.22f),
                headgearRgb = floatArrayOf(0.14f, 0.18f, 0.30f),
                skinRgb = floatArrayOf(0.72f, 0.57f, 0.46f),
                patchColorRgb = floatArrayOf(0.94f, 0.80f, 0.26f),
                hasEpaulets = true,
                hasHighVisBand = true,
                headgearStyle = HEADGEAR_BERET,
                rankStarCount = 2
            )
            SoldierAppearance.UNIT_BALLISTIC -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.34f, 0.36f, 0.40f),
                vestRgb = floatArrayOf(0.34f, 0.16f, 0.18f),
                pantsRgb = floatArrayOf(0.30f, 0.32f, 0.36f),
                headgearRgb = floatArrayOf(0.48f, 0.16f, 0.18f),
                skinRgb = floatArrayOf(0.74f, 0.59f, 0.48f),
                patchColorRgb = floatArrayOf(0.90f, 0.34f, 0.18f),
                hasEpaulets = false,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_BERET
            )
            SoldierAppearance.UNIT_BALLISTIC_CMD -> HumanoidUniformProfile(
                appearance = appearance,
                shirtRgb = floatArrayOf(0.34f, 0.36f, 0.40f),
                vestRgb = floatArrayOf(0.34f, 0.16f, 0.18f),
                pantsRgb = floatArrayOf(0.30f, 0.32f, 0.36f),
                headgearRgb = floatArrayOf(0.38f, 0.14f, 0.16f),
                skinRgb = floatArrayOf(0.74f, 0.59f, 0.48f),
                patchColorRgb = floatArrayOf(0.90f, 0.34f, 0.18f),
                hasEpaulets = true,
                hasHighVisBand = false,
                headgearStyle = HEADGEAR_GARRISON_CAP,
                rankStarCount = 2
            )
        }
    }

    fun buildAll(): DynamicPropMeshes {
        val rigs = LinkedHashMap<SoldierAppearance, HumanoidMeshSet>()
        for (app in SoldierAppearance.entries) {
            rigs[app] = buildHumanoidRig(app)
        }
        return DynamicPropMeshes(
            soldierRigs = rigs,
            fictionalRifleProp = buildFictionalRifleProp(),
            brassBugleProp = buildBrassBugleProp(),
            doorLeafLeft = buildDoorLeaf(isLeft = true),
            doorLeafRight = buildDoorLeaf(isLeft = false),
            radarDish = buildRadarDishMesh(),
            ceremonialFlag = buildFlagMesh()
        )
    }

    private fun buildHumanoidRig(appearance: SoldierAppearance): HumanoidMeshSet {
        val profile = uniformProfileFor(appearance)
        val shirt = profile.shirtRgb
        val vest = profile.vestRgb
        val pants = profile.pantsRgb
        val headgear = profile.headgearRgb
        val skin = profile.skinRgb
        val patchColor = profile.patchColorRgb
        val hasEpaulets = profile.hasEpaulets
        val hasHighVisBand = profile.hasHighVisBand
        val headgearStyle = profile.headgearStyle

        val isCommander = (appearance == SoldierAppearance.PLAYER_COMMANDER)
        val isLeader = (appearance == SoldierAppearance.LEADER_OFFICER) || profile.hasEpaulets
        val isGuard = (appearance == SoldierAppearance.GUARD_HEAVY || appearance == SoldierAppearance.UNIT_NIGHT_SECURITY || appearance == SoldierAppearance.UNIT_NIGHT_SECURITY_CMD)
        val isChef = (appearance == SoldierAppearance.CHEF_WHITE || appearance == SoldierAppearance.UNIT_KITCHEN || appearance == SoldierAppearance.UNIT_KITCHEN_CMD)
        val isDoctor = (appearance == SoldierAppearance.MEDICAL_DOCTOR || appearance == SoldierAppearance.UNIT_MEDICAL_CMD)
        val isNurse = (appearance == SoldierAppearance.MEDICAL_NURSE || appearance == SoldierAppearance.UNIT_MEDICAL)
        val isPatient = (appearance == SoldierAppearance.MEDICAL_PATIENT)
        val isCivilianStaff = isChef || isDoctor || isNurse || isPatient

        // 1. Torso (origin at pelvis Y = 0.90m, extends upward +0.58m with upgraded realistic proportions)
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
            if (hasEpaulets) {
                torsoMb.addBox(-0.21f, 0.55f, 0f, 0.11f, 0.042f, 0.12f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
                torsoMb.addBox(0.21f, 0.55f, 0f, 0.11f, 0.042f, 0.12f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
                torsoMb.addBox(0f, 0.44f, 0.145f, 0.18f, 0.045f, 0.024f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
            }
        } else if (isCommander) {
            // Update 14 Part 3 §5: Unmistakable Military Base Commander Outfit
            // Tailored dress-field emerald-olive tunic skirt, burnished leather Sam Browne belt,
            // 4-star gold braided shoulder epaulets, gold collar tabs, chest medal ribbon bar,
            // gold commander nameplate, brass front buttons, and side tactical radio holster.
            val leather = floatArrayOf(0.24f, 0.14f, 0.08f)
            val gold = Palette.MARKING_YELLOW
            val creamShirt = floatArrayOf(0.86f, 0.84f, 0.76f)
            val tieDark = floatArrayOf(0.10f, 0.14f, 0.10f)

            // Tailored lower tunic skirt over hips + crisp waist contour
            torsoMb.addBox(0f, -0.08f, 0f, 0.42f, 0.19f, 0.25f, MaterialType.CMU_BLOCK, shirt[0], shirt[1], shirt[2], 0f, 1f, skipBottom = false)
            // Tailored upper command jacket (broader athletic shoulders, clean silhouette from behind)
            torsoMb.addBox(0f, 0.11f, 0f, 0.46f, 0.47f, 0.265f, MaterialType.CMU_BLOCK, shirt[0], shirt[1], shirt[2], 0f, 1f, skipBottom = false)
            // Crisp collared undershirt V-neck & dress tie visible at front collar
            torsoMb.addBox(0f, 0.46f, 0.132f, 0.13f, 0.12f, 0.016f, MaterialType.CONCRETE, creamShirt[0], creamShirt[1], creamShirt[2], 0f, 1f)
            torsoMb.addBox(0f, 0.41f, 0.138f, 0.042f, 0.16f, 0.014f, MaterialType.METAL_PAINTED, tieDark[0], tieDark[1], tieDark[2], 0f, 1f)
            // Structured dark-olive lapels & collar stand with gold rank collar tabs
            torsoMb.addBox(-0.10f, 0.48f, 0.134f, 0.085f, 0.10f, 0.022f, MaterialType.METAL_PAINTED, vest[0], vest[1], vest[2], 0f, 1f)
            torsoMb.addBox(0.10f, 0.48f, 0.134f, 0.085f, 0.10f, 0.022f, MaterialType.METAL_PAINTED, vest[0], vest[1], vest[2], 0f, 1f)
            torsoMb.addBox(-0.10f, 0.525f, 0.146f, 0.052f, 0.026f, 0.012f, MaterialType.MARKING_PAINT, gold[0], gold[1], gold[2], 0f, 1f)
            torsoMb.addBox(0.10f, 0.525f, 0.146f, 0.052f, 0.026f, 0.012f, MaterialType.MARKING_PAINT, gold[0], gold[1], gold[2], 0f, 1f)
            torsoMb.addCylinderY(0f, 0.56f, 0f, 0.112f, 0.104f, 0.055f, 8, MaterialType.CMU_BLOCK, vest[0], vest[1], vest[2])

            // 4 Brass front tunic buttons + tailored chest & hip pockets with gold flaps
            for (by in floatArrayOf(0.18f, 0.25f, 0.32f, 0.39f)) {
                torsoMb.addBox(0f, by, 0.138f, 0.022f, 0.022f, 0.014f, MaterialType.MARKING_PAINT, gold[0], gold[1], gold[2], 0f, 1f)
            }
            for (px in floatArrayOf(-0.125f, 0.125f)) {
                torsoMb.addBox(px, 0.26f, 0.138f, 0.105f, 0.10f, 0.020f, MaterialType.CMU_BLOCK, shirt[0] * 0.90f, shirt[1] * 0.90f, shirt[2] * 0.90f, 0f, 1f)
                torsoMb.addBox(px, 0.35f, 0.144f, 0.108f, 0.022f, 0.014f, MaterialType.MARKING_PAINT, gold[0], gold[1], gold[2], 0f, 1f)
            }

            // Left Chest Multi-Color Medal Ribbon Rack (3 stacked rows) + Right Chest Gold Commander Nameplate
            torsoMb.addBox(0.125f, 0.425f, 0.142f, 0.115f, 0.022f, 0.014f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1f)
            torsoMb.addBox(0.125f, 0.400f, 0.142f, 0.115f, 0.022f, 0.014f, MaterialType.MARKING_PAINT, 0.18f, 0.46f, 0.84f, 0f, 1f)
            torsoMb.addBox(0.125f, 0.376f, 0.142f, 0.115f, 0.022f, 0.014f, MaterialType.MARKING_PAINT, gold[0], gold[1], gold[2], 0f, 1f)
            torsoMb.addBox(-0.125f, 0.398f, 0.142f, 0.110f, 0.032f, 0.014f, MaterialType.MARKING_PAINT, gold[0], gold[1], gold[2], 0f, 1f)

            // Burnished Leather Sam Browne Waist Belt + Gleaming Brass Buckle + Diagonal Cross-Strap + Belt Radio
            torsoMb.addBox(0f, 0.07f, 0f, 0.475f, 0.072f, 0.285f, MaterialType.METAL_PAINTED, leather[0], leather[1], leather[2], 0f, 1f, skipBottom = false)
            torsoMb.addBox(0f, 0.075f, 0.150f, 0.095f, 0.058f, 0.024f, MaterialType.MARKING_PAINT, gold[0], gold[1], gold[2], 0f, 1f)
            // Diagonal Sam Browne cross-strap (front & back stepped segments)
            for (s in 0..4) {
                val frac = s / 4f
                val sx = -0.17f + frac * 0.34f
                val sy = 0.11f + frac * 0.43f
                torsoMb.addBox(sx, sy, 0.142f, 0.068f, 0.055f, 0.018f, MaterialType.METAL_PAINTED, leather[0], leather[1], leather[2], 0f, 1f)
                torsoMb.addBox(-sx, sy, -0.142f, 0.068f, 0.055f, 0.018f, MaterialType.METAL_PAINTED, leather[0], leather[1], leather[2], 0f, 1f)
            }
            // Compact hip command radio holster + short whip antenna (no bulky infantry backpack!)
            torsoMb.addBox(-0.245f, 0.03f, -0.02f, 0.065f, 0.13f, 0.095f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f, skipBottom = false)
            torsoMb.addCylinderY(-0.255f, 0.15f, -0.05f, 0.008f, 0.005f, 0.32f, 6, MaterialType.METAL_PAINTED, Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2])

            // High-Visibility 4-Star Gold Braided Commander Shoulder Epaulets (distinct from rear & front!)
            for (side in floatArrayOf(-1f, 1f)) {
                val ex = side * 0.215f
                torsoMb.addBox(ex, 0.562f, 0f, 0.135f, 0.034f, 0.145f, MaterialType.METAL_PAINTED, vest[0], vest[1], vest[2], 0f, 1f)
                torsoMb.addBox(ex, 0.586f, 0f, 0.128f, 0.018f, 0.135f, MaterialType.MARKING_PAINT, gold[0], gold[1], gold[2], 0f, 1f)
                // 4 Command Star Pips along each shoulder board
                for (p in 0 until 4) {
                    val px = side * (0.168f + p * 0.028f)
                    torsoMb.addBox(px, 0.602f, 0f, 0.018f, 0.014f, 0.024f, MaterialType.CONCRETE, 1f, 0.96f, 0.72f, 0f, 1f)
                }
            }
            // Tailored rear gold-trimmed command sash seam for instant 3rd-person back-camera recognition
            torsoMb.addBox(0f, 0.52f, -0.140f, 0.34f, 0.024f, 0.014f, MaterialType.MARKING_PAINT, gold[0], gold[1], gold[2], 0f, 1f)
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

            // Enhanced unit front chest rig pouches
            if (isLeader || isGuard || appearance == SoldierAppearance.AIR_DEFENSE_UNIT || appearance == SoldierAppearance.MISSILE_UNIT) {
                for (px in floatArrayOf(-0.12f, 0f, 0.12f)) {
                    torsoMb.addBox(px, 0.20f, 0.155f, 0.095f, 0.13f, 0.045f, MaterialType.CMU_BLOCK, vest[0] * 0.82f, vest[1] * 0.82f, vest[2] * 0.82f, 0f, 1f, skipBottom = false)
                }
            }
            // Rear field/comms pack (slimmer for admin officers)
            if (appearance != SoldierAppearance.ADMIN_OFFICER) {
                torsoMb.addBox(0f, 0.17f, -0.205f, 0.31f, 0.35f, 0.135f, MaterialType.CMU_BLOCK, vest[0] * 0.85f, vest[1] * 0.85f, vest[2] * 0.85f, 0f, 1f, skipBottom = false)
            }
            if (hasEpaulets) {
                // Officer shoulder epaulets, chest command insignia & comms whip
                torsoMb.addBox(-0.22f, 0.55f, 0f, 0.11f, 0.045f, 0.13f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
                torsoMb.addBox(0.22f, 0.55f, 0f, 0.11f, 0.045f, 0.13f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
                torsoMb.addBox(0f, 0.41f, 0.156f, 0.22f, 0.06f, 0.03f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
                if (isLeader) {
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
            HEADGEAR_COMMANDER_PEAKED_CAP -> {
                // Update 14 Part 3 §5: Authoritative Peaked Commander Officer Cap
                // Dark band seated above brows, flared olive crown with gold piping,
                // glossy black visor brim, gold braided chinstrap cord, and central gold eagle/star crest.
                val bandDark = floatArrayOf(0.08f, 0.11f, 0.09f)
                val glossyBlack = floatArrayOf(0.05f, 0.06f, 0.07f)
                val gold = Palette.MARKING_YELLOW
                // Neat short cropped hair visible cleanly under back/sides of officer cap
                headMb.addDome(0f, 0.205f, -0.022f, 0.128f, 0.085f, 0.130f, 4, 8, MaterialType.CMU_BLOCK, browHair[0], browHair[1], browHair[2], fullSphere = false)
                // Cap lower dark velvet band
                headMb.addCylinderY(0f, 0.228f, -0.008f, 0.136f, 0.138f, 0.044f, 12, MaterialType.METAL_PAINTED, bandDark[0], bandDark[1], bandDark[2])
                // Flared wide officer crown + subtle top bevel
                headMb.addCylinderY(0f, 0.270f, -0.005f, 0.138f, 0.172f, 0.068f, 12, MaterialType.CMU_BLOCK, headgear[0], headgear[1], headgear[2])
                headMb.addDome(0f, 0.336f, -0.005f, 0.172f, 0.032f, 0.178f, 4, 12, MaterialType.CMU_BLOCK, headgear[0] * 1.08f, headgear[1] * 1.08f, headgear[2] * 1.08f, fullSphere = false)
                // Gold crown braid ring around top flare
                headMb.addCylinderY(0f, 0.330f, -0.005f, 0.174f, 0.174f, 0.012f, 12, MaterialType.MARKING_PAINT, gold[0], gold[1], gold[2])
                // Glossy black contoured visor brim with subtle gold oakleaf trim
                headMb.addBox(0f, 0.225f, 0.155f, 0.210f, 0.020f, 0.118f, MaterialType.METAL_PAINTED, glossyBlack[0], glossyBlack[1], glossyBlack[2], 0f, 1f)
                headMb.addBox(0f, 0.236f, 0.175f, 0.155f, 0.008f, 0.055f, MaterialType.MARKING_PAINT, gold[0], gold[1], gold[2], 0f, 1f)
                // Gold braided chinstrap cord across front of band
                headMb.addBox(0f, 0.244f, 0.134f, 0.205f, 0.016f, 0.018f, MaterialType.MARKING_PAINT, gold[0], gold[1], gold[2], 0f, 1f)
                // Central Gold Eagle/Star Commander Crest Emblem
                headMb.addBox(0f, 0.286f, 0.150f, 0.072f, 0.056f, 0.024f, MaterialType.MARKING_PAINT, gold[0], gold[1], gold[2], 0f, 1f)
                headMb.addBox(0f, 0.288f, 0.160f, 0.030f, 0.030f, 0.012f, MaterialType.CONCRETE, 1f, 0.96f, 0.72f, 0f, 1f)
                // Subtle discreet tactical comms earpiece on right ear
                headMb.addBox(-0.134f, 0.162f, 0.004f, 0.018f, 0.044f, 0.030f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
            }
            HEADGEAR_BERET -> {
                // Distinct tilted beret with gold/silver unit crest badge
                headMb.addDome(0.02f, 0.242f, -0.01f, 0.156f, 0.098f, 0.156f, 5, 10, MaterialType.CMU_BLOCK, headgear[0], headgear[1], headgear[2], fullSphere = false)
                headMb.addBox(0.02f, 0.262f, 0.136f, 0.058f, 0.056f, 0.036f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
            }
            HEADGEAR_GARRISON_CAP -> {
                // Officer peaked garrison cap / logistics patrol cap with visor brim (seated cleanly above brows)
                headMb.addCylinderY(0f, 0.232f, -0.01f, 0.138f, 0.152f, 0.084f, 10, MaterialType.CMU_BLOCK, headgear[0], headgear[1], headgear[2])
                headMb.addBox(0f, 0.224f, 0.138f, 0.195f, 0.024f, 0.105f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
                headMb.addBox(0f, 0.272f, 0.134f, 0.054f, 0.044f, 0.028f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
            }
            HEADGEAR_SAFETY_HELMET -> {
                // Industrial hard-hat / Airfield flight-deck headset helmet
                headMb.addDome(0f, 0.220f, -0.01f, 0.150f, 0.128f, 0.158f, 6, 10, MaterialType.METAL_PAINTED, headgear[0], headgear[1], headgear[2], fullSphere = false)
                headMb.addBox(0f, 0.222f, 0.138f, 0.20f, 0.026f, 0.075f, MaterialType.METAL_PAINTED, headgear[0], headgear[1], headgear[2], 0f, 1f)
                // Side ear-defender comms cups for flight/maintenance crew
                headMb.addBox(-0.145f, 0.162f, 0f, 0.042f, 0.085f, 0.080f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
                headMb.addBox(0.145f, 0.162f, 0f, 0.042f, 0.085f, 0.080f, MaterialType.METAL_PAINTED, Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2], 0f, 1f)
            }
            HEADGEAR_CHEF_TOQUE -> {
                // Tall white pleated culinary chef toque hat
                headMb.addCylinderY(0f, 0.25f, 0f, 0.135f, 0.145f, 0.11f, 10, MaterialType.CONCRETE, headgear[0], headgear[1], headgear[2])
                headMb.addDome(0f, 0.36f, 0f, 0.155f, 0.11f, 0.155f, 5, 10, MaterialType.CONCRETE, headgear[0], headgear[1], headgear[2], fullSphere = false)
            }
            HEADGEAR_MEDICAL_CAP -> {
                // Clean surgical/clinical cap with red emblem
                headMb.addDome(0f, 0.218f, -0.01f, 0.140f, 0.118f, 0.145f, 5, 10, MaterialType.CONCRETE, headgear[0], headgear[1], headgear[2], fullSphere = false)
                headMb.addBox(0f, 0.246f, 0.128f, 0.095f, 0.038f, 0.028f, MaterialType.MARKING_PAINT, Palette.HAZARD_RED[0], Palette.HAZARD_RED[1], Palette.HAZARD_RED[2], 0f, 1f)
            }
            HEADGEAR_HAIR -> {
                // Natural sculpted dark hair dome above forehead
                headMb.addDome(0f, 0.214f, -0.015f, 0.132f, 0.118f, 0.138f, 5, 10, MaterialType.CMU_BLOCK, headgear[0], headgear[1], headgear[2], fullSphere = false)
            }
            else -> {
                // Combat tactical helmet shell seated above forehead (goggles parked on helmet brow so eyes remain visible!)
                headMb.addDome(0f, 0.218f, -0.01f, 0.150f, 0.138f, 0.158f, 6, 10, MaterialType.METAL_PAINTED, headgear[0], headgear[1], headgear[2], fullSphere = false)
                headMb.addBox(0f, 0.248f, 0.134f, 0.185f, 0.048f, 0.042f, MaterialType.GLASS, 0.18f, 0.24f, 0.28f, 0f, 1f)
            }
        }

        // 3. Legs & Arms (hip/shoulder pivoted, upgraded proportions grounded cleanly at Y = -0.90m!)
        val hasKneePads = !isCivilianStaff && !isCommander && appearance != SoldierAppearance.ADMIN_OFFICER
        val leftLeg = buildLimbLeg(-0.128f, pants, hasKneePads, hasGoldStripe = profile.hasTrouserStripe, isLeft = true)
        val rightLeg = buildLimbLeg(0.128f, pants, hasKneePads, hasGoldStripe = profile.hasTrouserStripe, isLeft = false)
        val leftArm = buildLimbArm(-0.290f, shirt, patchColor, hasGoldCuff = isCommander, skinRgb = skin)
        val rightArm = buildLimbArm(0.290f, shirt, patchColor, hasGoldCuff = isCommander, skinRgb = skin)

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

    private fun buildLimbLeg(
        offsetX: Float,
        pants: FloatArray,
        hasKneePads: Boolean,
        hasGoldStripe: Boolean = false,
        isLeft: Boolean = true
    ): SectorRenderChunk {
        val mb = MeshBuilder("leg")
        val boot = if (hasGoldStripe) floatArrayOf(0.08f, 0.09f, 0.10f) else Palette.STEEL_DARK
        val sole = floatArrayOf(0.05f, 0.05f, 0.06f)
        // Upper thigh (tapered athletic silhouette)
        mb.addBox(offsetX, -0.44f, 0f, 0.164f, 0.445f, 0.182f, MaterialType.CMU_BLOCK, pants[0], pants[1], pants[2], 0f, 1f, skipBottom = false)
        // Tactical molded knee pad
        if (hasKneePads) {
            mb.addBox(offsetX, -0.47f, 0.095f, 0.112f, 0.118f, 0.034f, MaterialType.METAL_PAINTED, boot[0], boot[1], boot[2], 0f, 1f)
        }
        // Lower shin
        mb.addBox(offsetX, -0.755f, 0f, 0.142f, 0.335f, 0.160f, MaterialType.CMU_BLOCK, pants[0], pants[1], pants[2], 0f, 1f, skipBottom = false)
        // Commander crisp gold outer-seam trouser stripe
        if (hasGoldStripe) {
            val stripeX = offsetX + (if (isLeft) -0.084f else 0.084f)
            mb.addBox(stripeX, -0.74f, 0f, 0.014f, 0.72f, 0.028f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
        }
        // Defined boot ankle cuff, polished boot upper, and grounded tread sole (bottom sits cleanly at Y = -0.90m)
        mb.addBox(offsetX, -0.82f, 0.008f, 0.148f, 0.085f, 0.172f, MaterialType.METAL_PAINTED, boot[0], boot[1], boot[2], 0f, 1f, skipBottom = false)
        mb.addBox(offsetX, -0.875f, 0.036f, 0.148f, 0.085f, 0.248f, MaterialType.METAL_PAINTED, boot[0], boot[1], boot[2], 0f, 1f, skipBottom = false)
        mb.addBox(offsetX, -0.900f, 0.038f, 0.154f, 0.030f, 0.256f, MaterialType.METAL_PAINTED, sole[0], sole[1], sole[2], 0f, 1f, skipBottom = false)
        return mb.buildAndUpload()
    }

    private fun buildLimbArm(
        offsetX: Float,
        sleeve: FloatArray,
        patchColor: FloatArray?,
        hasGoldCuff: Boolean = false,
        skinRgb: FloatArray = floatArrayOf(0.75f, 0.60f, 0.49f)
    ): SectorRenderChunk {
        val mb = MeshBuilder("arm")
        val handColor = if (hasGoldCuff) skinRgb else Palette.STEEL_DARK
        // Upper arm + sculpted shoulder cap
        mb.addBox(offsetX, -0.285f, 0f, 0.124f, 0.295f, 0.132f, MaterialType.CMU_BLOCK, sleeve[0], sleeve[1], sleeve[2], 0f, 1f, skipBottom = false)
        if (patchColor != null) {
            // Crisp unit / command shoulder insignia patch visible from side & front
            mb.addBox(offsetX, -0.175f, 0f, 0.140f, 0.082f, 0.148f, MaterialType.MARKING_PAINT, patchColor[0], patchColor[1], patchColor[2], 0f, 1f)
        }
        // Tapered forearm + wrist cuff
        mb.addBox(offsetX, -0.535f, 0.018f, 0.106f, 0.265f, 0.114f, MaterialType.CMU_BLOCK, sleeve[0], sleeve[1], sleeve[2], 0f, 1f, skipBottom = false)
        if (hasGoldCuff) {
            mb.addBox(offsetX, -0.538f, 0.018f, 0.114f, 0.032f, 0.122f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f)
        }
        // Articulated hand/glove
        mb.addBox(offsetX, -0.630f, 0.028f, 0.086f, 0.102f, 0.096f, MaterialType.METAL_PAINTED, handColor[0], handColor[1], handColor[2], 0f, 1f, skipBottom = false)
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
     * Traditional military polished brass bugle prop for the Morning Reveille Bugler.
     * Origin at mouthpiece (0, 0, 0), bell projecting forward along +Z (~0.42m total length).
     */
    private fun buildBrassBugleProp(): SectorRenderChunk {
        val mb = MeshBuilder("brass_bugle_prop")
        val brassBright = floatArrayOf(0.92f, 0.76f, 0.28f)
        val brassDeep = floatArrayOf(0.76f, 0.58f, 0.18f)
        val cordCrimson = floatArrayOf(0.74f, 0.14f, 0.14f)
        // Mouthpiece cup & leadpipe
        mb.addCylinderHorizontal(0f, 0f, 0.02f, 0.014f, 0.04f, 8, 0f, MaterialType.METAL_PAINTED, brassDeep[0], brassDeep[1], brassDeep[2])
        mb.addCylinderHorizontal(0f, 0f, 0.14f, 0.011f, 0.22f, 8, 0f, MaterialType.METAL_PAINTED, brassBright[0], brassBright[1], brassBright[2])
        // Lower coiled tuning loop (classic military bugle silhouette)
        mb.addCylinderHorizontal(0f, -0.055f, 0.16f, 0.012f, 0.20f, 8, 0f, MaterialType.METAL_PAINTED, brassDeep[0], brassDeep[1], brassDeep[2])
        mb.addBox(0f, -0.028f, 0.065f, 0.024f, 0.062f, 0.026f, MaterialType.METAL_PAINTED, brassDeep[0], brassDeep[1], brassDeep[2], 0f, 1f, skipBottom = false)
        mb.addBox(0f, -0.028f, 0.255f, 0.024f, 0.062f, 0.026f, MaterialType.METAL_PAINTED, brassDeep[0], brassDeep[1], brassDeep[2], 0f, 1f, skipBottom = false)
        // Expanding bell cone & flared rim
        mb.addCylinderHorizontal(0f, 0f, 0.29f, 0.024f, 0.10f, 10, 0f, MaterialType.METAL_PAINTED, brassBright[0], brassBright[1], brassBright[2])
        mb.addCylinderHorizontal(0f, 0f, 0.36f, 0.042f, 0.07f, 10, 0f, MaterialType.METAL_PAINTED, brassBright[0], brassBright[1], brassBright[2])
        mb.addCylinderHorizontal(0f, 0f, 0.405f, 0.062f, 0.036f, 12, 0f, MaterialType.METAL_PAINTED, brassBright[0], brassBright[1], brassBright[2])
        // Ceremonial crimson bugle cord & hanging tassels beneath the loop
        mb.addBox(0f, -0.078f, 0.16f, 0.020f, 0.020f, 0.15f, MaterialType.MARKING_PAINT, cordCrimson[0], cordCrimson[1], cordCrimson[2], 0f, 1f, skipBottom = false)
        mb.addBox(0f, -0.125f, 0.12f, 0.022f, 0.065f, 0.022f, MaterialType.MARKING_PAINT, cordCrimson[0], cordCrimson[1], cordCrimson[2], 0f, 1f, skipBottom = false)
        mb.addBox(0f, -0.125f, 0.20f, 0.022f, 0.065f, 0.022f, MaterialType.MARKING_PAINT, cordCrimson[0], cordCrimson[1], cordCrimson[2], 0f, 1f, skipBottom = false)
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
