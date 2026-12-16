package com.example.engine

enum class MaterialType(
    val roughness: Float,
    val metallic: Float,
    val bumpStrength: Float,
    val emissiveFactor: Float,
    val nightWindowGlow: Float,
    val castsShadow: Boolean
) {
    CONCRETE(
        roughness = 0.84f,
        metallic = 0.02f,
        bumpStrength = 0.36f,
        emissiveFactor = 0.0f,
        nightWindowGlow = 0.0f,
        castsShadow = true
    ),
    CONCRETE_PAVED(
        roughness = 0.88f,
        metallic = 0.01f,
        bumpStrength = 0.24f,
        emissiveFactor = 0.0f,
        nightWindowGlow = 0.0f,
        castsShadow = false
    ),
    ASPHALT(
        roughness = 0.80f,
        metallic = 0.02f,
        bumpStrength = 0.42f,
        emissiveFactor = 0.0f,
        nightWindowGlow = 0.0f,
        castsShadow = false
    ),
    CMU_BLOCK(
        roughness = 0.86f,
        metallic = 0.02f,
        bumpStrength = 0.48f,
        emissiveFactor = 0.0f,
        nightWindowGlow = 0.0f,
        castsShadow = true
    ),
    METAL_CORRUGATED(
        roughness = 0.45f,
        metallic = 0.68f,
        bumpStrength = 0.56f,
        emissiveFactor = 0.0f,
        nightWindowGlow = 0.0f,
        castsShadow = true
    ),
    METAL_PAINTED(
        roughness = 0.40f,
        metallic = 0.52f,
        bumpStrength = 0.22f,
        emissiveFactor = 0.0f,
        nightWindowGlow = 0.0f,
        castsShadow = true
    ),
    GLASS(
        roughness = 0.09f,
        metallic = 0.14f,
        bumpStrength = 0.08f,
        emissiveFactor = 0.0f,
        nightWindowGlow = 0.65f,
        castsShadow = false
    ),
    TERRAIN_GROUND(
        roughness = 0.94f,
        metallic = 0.0f,
        bumpStrength = 0.38f,
        emissiveFactor = 0.0f,
        nightWindowGlow = 0.0f,
        castsShadow = false
    ),
    MARKING_PAINT(
        roughness = 0.72f,
        metallic = 0.02f,
        bumpStrength = 0.15f,
        emissiveFactor = 0.0f,
        nightWindowGlow = 0.0f,
        castsShadow = false
    ),
    EMISSIVE_LIGHT(
        roughness = 0.18f,
        metallic = 0.10f,
        bumpStrength = 0.0f,
        emissiveFactor = 1.65f,
        nightWindowGlow = 1.0f,
        castsShadow = false
    ),
    FOLIAGE(
        roughness = 0.88f,
        metallic = 0.0f,
        bumpStrength = 0.34f,
        emissiveFactor = 0.0f,
        nightWindowGlow = 0.0f,
        castsShadow = true
    ),
    WOOD_TRAINING(
        roughness = 0.80f,
        metallic = 0.0f,
        bumpStrength = 0.44f,
        emissiveFactor = 0.0f,
        nightWindowGlow = 0.0f,
        castsShadow = true
    )
}

enum class GraphicsQuality(
    val label: String,
    val shadowMapSize: Int,
    val shadowsEnabled: Boolean,
    val pcfShadows: Boolean,
    val detailLodDistance: Float,
    val maxDrawDistance: Float,
    val renderScale: Float
) {
    LOW(
        label = "Performance",
        shadowMapSize = 512,
        shadowsEnabled = false,
        pcfShadows = false,
        detailLodDistance = 95f,
        maxDrawDistance = 260f,
        renderScale = 0.78f
    ),
    MEDIUM(
        label = "Balanced",
        shadowMapSize = 1024,
        shadowsEnabled = true,
        pcfShadows = false,
        detailLodDistance = 155f,
        maxDrawDistance = 360f,
        renderScale = 0.90f
    ),
    HIGH(
        label = "Ultra Sim",
        shadowMapSize = 2048,
        shadowsEnabled = true,
        pcfShadows = true,
        detailLodDistance = 240f,
        maxDrawDistance = 480f,
        renderScale = 1.0f
    )
}

enum class TimeOfDay(
    val label: String,
    val defaultHours: Float,
    val sunDir: Vec3,
    val sunColor: Vec3,
    val sunIntensity: Float,
    val skyZenith: Vec3,
    val skyHorizon: Vec3,
    val groundAmbient: Vec3,
    val fogColor: Vec3,
    val fogDensity: Float,
    val nightFactor: Float
) {
    MORNING(
        label = "07:30 Morning",
        defaultHours = 7.5f,
        sunDir = Vec3(0.62f, 0.48f, 0.62f).normalized(),
        sunColor = Vec3(1.0f, 0.93f, 0.82f),
        sunIntensity = 3.1f,
        skyZenith = Vec3(0.22f, 0.45f, 0.76f),
        skyHorizon = Vec3(0.76f, 0.83f, 0.88f),
        groundAmbient = Vec3(0.32f, 0.30f, 0.27f),
        fogColor = Vec3(0.74f, 0.80f, 0.85f),
        fogDensity = 0.0020f,
        nightFactor = 0.12f
    ),
    MIDDAY(
        label = "12:00 Noon",
        defaultHours = 12.0f,
        sunDir = Vec3(0.38f, 0.82f, 0.42f).normalized(),
        sunColor = Vec3(1.0f, 0.98f, 0.93f),
        sunIntensity = 3.6f,
        skyZenith = Vec3(0.16f, 0.42f, 0.78f),
        skyHorizon = Vec3(0.68f, 0.80f, 0.91f),
        groundAmbient = Vec3(0.36f, 0.35f, 0.32f),
        fogColor = Vec3(0.68f, 0.78f, 0.88f),
        fogDensity = 0.0017f,
        nightFactor = 0.0f
    ),
    GOLDEN_HOUR(
        label = "17:45 Sunset",
        defaultHours = 17.75f,
        sunDir = Vec3(-0.74f, 0.29f, 0.60f).normalized(),
        sunColor = Vec3(1.0f, 0.71f, 0.42f),
        sunIntensity = 3.0f,
        skyZenith = Vec3(0.18f, 0.31f, 0.56f),
        skyHorizon = Vec3(0.89f, 0.64f, 0.44f),
        groundAmbient = Vec3(0.32f, 0.24f, 0.19f),
        fogColor = Vec3(0.82f, 0.62f, 0.46f),
        fogDensity = 0.0024f,
        nightFactor = 0.55f
    ),
    DUSK_OPS(
        label = "21:00 Night",
        defaultHours = 21.0f,
        sunDir = Vec3(-0.68f, 0.24f, -0.70f).normalized(),
        sunColor = Vec3(0.38f, 0.48f, 0.76f),
        sunIntensity = 0.65f,
        skyZenith = Vec3(0.02f, 0.04f, 0.10f),
        skyHorizon = Vec3(0.09f, 0.13f, 0.22f),
        groundAmbient = Vec3(0.06f, 0.08f, 0.11f),
        fogColor = Vec3(0.08f, 0.11f, 0.18f),
        fogDensity = 0.0028f,
        nightFactor = 1.0f
    );

    val isNightRoutineActive: Boolean
        get() = nightFactor >= 0.85f
}
