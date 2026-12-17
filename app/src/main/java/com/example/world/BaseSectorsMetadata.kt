package com.example.world

import com.example.R

data class SectorZoneInfo(
    val id: String,
    val code: String,
    val nameResId: Int,
    val shortLabel: String,
    val spawnX: Float,
    val spawnZ: Float,
    val spawnYawDeg: Float,
    val minX: Float,
    val minZ: Float,
    val maxX: Float,
    val maxZ: Float,
    val colorArgb: Long
)

object BaseSectorsMetadata {
    const val BASE_HALF_W = 140f
    const val BASE_HALF_D = 120f

    // Exact world positions of dynamic animated props
    const val RADAR_TOWER_X = -104f
    const val RADAR_TOWER_Y = 11.45f
    const val RADAR_TOWER_Z = -84f

    val FLAGPOLE_POSITIONS = listOf(
        Triple(0f, 17.5f, 3.5f),
        Triple(-7.5f, 13.8f, 3.5f),
        Triple(7.5f, 13.8f, 3.5f)
    )

    val SECTORS = listOf(
        SectorZoneInfo(
            id = "main_entrance",
            code = "SEC-A",
            nameResId = R.string.zone_main_entrance,
            shortLabel = "MAIN GATE",
            spawnX = 0f,
            spawnZ = 104f,
            spawnYawDeg = 180f, // Facing North (-Z) into the base
            minX = -24f, minZ = 106f, maxX = 24f, maxZ = 124f,
            colorArgb = 0xFFD9A652
        ),
        SectorZoneInfo(
            id = "parade_ground",
            code = "SEC-E",
            nameResId = R.string.zone_parade_ground,
            shortLabel = "PARADE",
            spawnX = 0f,
            spawnZ = 44f,
            spawnYawDeg = 180f,
            minX = -38f, minZ = 6f, maxX = 38f, maxZ = 42f,
            colorArgb = 0xFF9EB09E
        ),
        SectorZoneInfo(
            id = "admin_hq",
            code = "SEC-C",
            nameResId = R.string.zone_admin_hq,
            shortLabel = "HQ ADMIN",
            spawnX = 0f,
            spawnZ = -4f,
            spawnYawDeg = 180f,
            minX = -42f, minZ = -38f, maxX = 42f, maxZ = -6f,
            colorArgb = 0xFFC79C52
        ),
        SectorZoneInfo(
            id = "barracks",
            code = "SEC-D",
            nameResId = R.string.zone_barracks,
            shortLabel = "BARRACKS",
            spawnX = -56f,
            spawnZ = 4f,
            spawnYawDeg = 90f,
            minX = -120f, minZ = -34f, maxX = -48f, maxZ = 38f,
            colorArgb = 0xFF6F9462
        ),
        SectorZoneInfo(
            id = "vehicle_garage",
            code = "SEC-F",
            nameResId = R.string.zone_vehicle_garage,
            shortLabel = "MOTOR POOL",
            spawnX = 56f,
            spawnZ = 8f,
            spawnYawDeg = -90f,
            minX = 48f, minZ = -34f, maxX = 124f, maxZ = 38f,
            colorArgb = 0xFF7B93A8
        ),
        SectorZoneInfo(
            id = "air_defense",
            code = "SEC-G",
            nameResId = R.string.zone_air_defense,
            shortLabel = "AIR DEF",
            spawnX = -68f,
            spawnZ = -56f,
            spawnYawDeg = 160f,
            minX = -126f, minZ = -112f, maxX = -42f, maxZ = -50f,
            colorArgb = 0xFF5CA8A6
        ),
        SectorZoneInfo(
            id = "missile_unit",
            code = "SEC-H",
            nameResId = R.string.zone_missile_unit,
            shortLabel = "STRAT UNIT",
            spawnX = 68f,
            spawnZ = -56f,
            spawnYawDeg = -160f,
            minX = 42f, minZ = -112f, maxX = 126f, maxZ = -50f,
            colorArgb = 0xFFD67845
        ),
        SectorZoneInfo(
            id = "training_area",
            code = "SEC-I",
            nameResId = R.string.zone_training_area,
            shortLabel = "TRAINING",
            spawnX = -52f,
            spawnZ = 78f,
            spawnYawDeg = 90f,
            minX = -124f, minZ = 54f, maxX = -44f, maxZ = 108f,
            colorArgb = 0xFFBA684B
        ),
        SectorZoneInfo(
            id = "support_facilities",
            code = "SEC-J",
            nameResId = R.string.zone_support_facilities,
            shortLabel = "SUPPORT",
            spawnX = 52f,
            spawnZ = 76f,
            spawnYawDeg = -90f,
            minX = 44f, minZ = 54f, maxX = 124f, maxZ = 108f,
            colorArgb = 0xFF8AA874
        ),
        SectorZoneInfo(
            id = "airfield",
            code = "SEC-K",
            nameResId = R.string.zone_airfield,
            shortLabel = "AIRFIELD",
            spawnX = 166f,
            spawnZ = 24f,
            spawnYawDeg = 90f,
            minX = 144f, minZ = -52f, maxX = 268f, maxZ = 66f,
            colorArgb = 0xFF4CA6D9
        ),
        SectorZoneInfo(
            id = "weapons_factory",
            code = "SEC-L",
            nameResId = R.string.zone_weapons_factory,
            shortLabel = "FACTORY",
            spawnX = -22f,
            spawnZ = -65f,
            spawnYawDeg = 180f,
            minX = -38f, minZ = -96f, maxX = -6f, maxZ = -64f,
            colorArgb = 0xFFE6A13C
        ),
        SectorZoneInfo(
            id = "missile_production",
            code = "SEC-M",
            nameResId = R.string.zone_missile_production,
            shortLabel = "MSL PROD",
            spawnX = 12f,
            spawnZ = -56f,
            spawnYawDeg = 180f,
            minX = -4f, minZ = -84f, maxX = 30f, maxZ = -56f,
            colorArgb = 0xFFE86E42
        ),
        SectorZoneInfo(
            id = "missile_storage",
            code = "SEC-N",
            nameResId = R.string.zone_missile_storage,
            shortLabel = "MSL STOR",
            spawnX = 12f,
            spawnZ = -86f,
            spawnYawDeg = 180f,
            minX = -4f, minZ = -112f, maxX = 30f, maxZ = -84f,
            colorArgb = 0xFFD95B48
        ),
        SectorZoneInfo(
            id = "perimeter",
            code = "SEC-B",
            nameResId = R.string.zone_perimeter_tower,
            shortLabel = "PERIMETER",
            spawnX = -128f,
            spawnZ = 98f,
            spawnYawDeg = 180f,
            minX = -140f, minZ = -120f, maxX = 140f, maxZ = 120f,
            colorArgb = 0xFF8C9690
        )
    )

    fun detectSectorForPosition(x: Float, z: Float): SectorZoneInfo {
        // Check specific zones first (excluding perimeter catch-all)
        for (i in 0 until SECTORS.size - 1) {
            val s = SECTORS[i]
            if (x >= s.minX && x <= s.maxX && z >= s.minZ && z <= s.maxZ) {
                return s
            }
        }
        if (kotlin.math.abs(x) > 122f || kotlin.math.abs(z) > 104f) {
            return SECTORS.last()
        }
        return SECTORS[1] // Central Base Avenue / Parade Area
    }
}
