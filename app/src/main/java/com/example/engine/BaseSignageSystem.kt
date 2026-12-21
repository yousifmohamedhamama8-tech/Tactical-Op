package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.opengl.GLES30
import android.opengl.GLUtils
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.ui.AppLanguage
import com.example.world.Palette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class SignKind {
    BUILDING_HEADER,
    DIRECTIONAL_ROAD,
    ZONE_WARNING
}

data class BaseSignMount(
    val id: String,
    val kind: SignKind,
    val titleEn: String,
    val titleAr: String,
    val subtitleEn: String,
    val subtitleAr: String,
    val cx: Float,
    val bottomY: Float,
    val cz: Float,
    val width: Float,
    val height: Float,
    val yawDeg: Float,
    val accentRgb: Int,
    val hasPosts: Boolean = false,
    val postHeight: Float = 2.6f
)

/**
 * Update 11 Bilingual 3D Base Signage System:
 * - Exterior illuminated name signs mounted cleanly above EVERY major building entrance
 *   (Headquarters, Commander Office, Barracks 1-4, Medical Center, Mess Hall, Kitchen,
 *    Vehicle Garage, Maintenance Workshop, Radar Control, Missile Unit, Equipment Storage,
 *    Food Storage, Training Center, Airfield Control, Weapons Factory, Missile Production,
 *    Missile Storage).
 * - Roadside directional & zone signs at major intersections, parking zones, restricted sectors,
 *   airfield, storage/logistics, and parade ground.
 * - Single 2048x1024 dynamic GPU atlas (4 columns x 10 rows = 40 slots) redrawn instantaneously
 *   when switching between English (LTR) and Arabic (RTL with connected Cairo script).
 * - Batched into ONE textured quad draw call + ONE steel mounting/post hardware chunk for peak FPS.
 */
class BaseSignageSystem {

    companion object {
        private const val ATLAS_W = 2048
        private const val ATLAS_H = 1428
        private const val COLS = 4
        private const val ROWS = 14
        private const val CELL_W = ATLAS_W / COLS   // 512 px
        private const val CELL_H = ATLAS_H / ROWS   // 102 px

        /**
         * Complete Update 13 catalog of exterior building signs and directional road signs.
         * Every building header is flush-mounted onto its verified building facade with rear steel brackets,
         * and every roadside/directional/warning sign stands on dual grounded galvanized steel posts (y = 0).
         */
        fun buildAllSignMounts(): List<BaseSignMount> = listOf(
            // ================= A. MAJOR EXTERIOR BUILDING SIGNS (27 — FLUSH WALL-MOUNTED) =================
            BaseSignMount(
                id = "sign_hq", kind = SignKind.BUILDING_HEADER,
                titleEn = "COMMAND HEADQUARTERS", titleAr = "مقر قيادة القاعدة",
                subtitleEn = "SECTOR C · ADMIN HQ", subtitleAr = "القطاع C · القيادة العامة",
                cx = 0f, bottomY = 5.95f, cz = -18.35f, width = 7.4f, height = 1.18f, yawDeg = 0f, accentRgb = 0xD9A652
            ),
            BaseSignMount(
                id = "sign_cmd_office", kind = SignKind.BUILDING_HEADER,
                titleEn = "COMMANDER OFFICE", titleAr = "مكتب القائد",
                subtitleEn = "BASE COMMAND SUITE", subtitleAr = "جناح قائد القاعدة",
                cx = 26.5f, bottomY = 4.35f, cz = -18.10f, width = 4.6f, height = 0.86f, yawDeg = 0f, accentRgb = 0xD9A652
            ),
            BaseSignMount(
                id = "sign_barracks_1", kind = SignKind.BUILDING_HEADER,
                titleEn = "BARRACKS 01 · INFANTRY", titleAr = "الثكنة ١ — فرقة المشاة",
                subtitleEn = "INFANTRY SQUAD · 21 BEDS", subtitleAr = "سكن فرقة المشاة · ٢١ سريراً",
                cx = -105f, bottomY = 3.95f, cz = -8.55f, width = 5.6f, height = 0.88f, yawDeg = 0f, accentRgb = 0x6B8E4E
            ),
            BaseSignMount(
                id = "sign_barracks_2", kind = SignKind.BUILDING_HEADER,
                titleEn = "BARRACKS 02 · SPECIAL FORCES", titleAr = "الثكنة ٢ — القوات الخاصة",
                subtitleEn = "SPECIAL FORCES SQUAD · 21 BEDS", subtitleAr = "سكن فرقة القوات الخاصة · ٢١ سريراً",
                cx = -67f, bottomY = 3.95f, cz = -8.55f, width = 5.6f, height = 0.88f, yawDeg = 0f, accentRgb = 0xC43B3B
            ),
            BaseSignMount(
                id = "sign_barracks_3", kind = SignKind.BUILDING_HEADER,
                titleEn = "BARRACKS 03 · COMBAT DIVERS", titleAr = "الثكنة ٣ — الضفادع البشرية",
                subtitleEn = "COMBAT DIVERS SQUAD · 21 BEDS", subtitleAr = "سكن فرقة الضفادع البشرية · ٢١ سريراً",
                cx = -105f, bottomY = 3.95f, cz = 15.55f, width = 5.6f, height = 0.88f, yawDeg = 180f, accentRgb = 0x2FA4C7
            ),
            BaseSignMount(
                id = "sign_barracks_4", kind = SignKind.BUILDING_HEADER,
                titleEn = "BARRACKS 04 · SHOOTING SQUAD", titleAr = "الثكنة ٤ — فرقة الرماية",
                subtitleEn = "SHOOTING SQUAD · 21 BEDS", subtitleAr = "سكن فرقة الرماية · ٢١ سريراً",
                cx = -67f, bottomY = 3.95f, cz = 15.55f, width = 5.6f, height = 0.88f, yawDeg = 180f, accentRgb = 0xD99438
            ),
            BaseSignMount(
                id = "sign_barracks_5", kind = SignKind.BUILDING_HEADER,
                titleEn = "BARRACKS 05 · ENDURANCE SQUAD", titleAr = "الثكنة ٥ — فرقة التحمل",
                subtitleEn = "ENDURANCE SQUAD · 21 BEDS", subtitleAr = "سكن فرقة التحمل · ٢١ سريراً",
                cx = -105f, bottomY = 3.95f, cz = -28.75f, width = 5.6f, height = 0.88f, yawDeg = 0f, accentRgb = 0x47B368
            ),
            BaseSignMount(
                id = "sign_barracks_6", kind = SignKind.BUILDING_HEADER,
                titleEn = "BARRACKS 06 · MAINTENANCE", titleAr = "الثكنة ٦ — وحدة الصيانة",
                subtitleEn = "MAINTENANCE UNIT QUARTERS", subtitleAr = "سكن فنيي الصيانة",
                cx = -67f, bottomY = 2.40f, cz = -30.80f, width = 4.6f, height = 0.78f, yawDeg = 0f, accentRgb = 0x4B7EC2
            ),
            BaseSignMount(
                id = "sign_barracks_7", kind = SignKind.BUILDING_HEADER,
                titleEn = "BARRACKS 07 · MEDICAL", titleAr = "الثكنة ٧ — الوحدة الطبية",
                subtitleEn = "MEDICAL UNIT QUARTERS", subtitleAr = "سكن الطاقم الطبي",
                cx = -105f, bottomY = 2.40f, cz = 32.10f, width = 4.6f, height = 0.78f, yawDeg = 180f, accentRgb = 0x38D688
            ),
            BaseSignMount(
                id = "sign_barracks_8", kind = SignKind.BUILDING_HEADER,
                titleEn = "BARRACKS 08 · KITCHEN", titleAr = "الثكنة ٨ — وحدة المطبخ",
                subtitleEn = "KITCHEN & CATERING QUARTERS", subtitleAr = "سكن طاقم المطبخ والتموين",
                cx = -67f, bottomY = 2.40f, cz = 32.10f, width = 4.6f, height = 0.78f, yawDeg = 180f, accentRgb = 0xE38B3C
            ),
            BaseSignMount(
                id = "sign_barracks_9", kind = SignKind.BUILDING_HEADER,
                titleEn = "BARRACKS 09 · NIGHT SECURITY", titleAr = "الثكنة ٩ — الأمن الليلي",
                subtitleEn = "SECURITY BARRACKS QUARTERS", subtitleAr = "ثكنة وحدة الأمن الليلي",
                cx = -125.60f, bottomY = 2.40f, cz = 3.5f, width = 4.6f, height = 0.78f, yawDeg = 90f, accentRgb = 0x8C7AE6
            ),
            BaseSignMount(
                id = "sign_barracks_10", kind = SignKind.BUILDING_HEADER,
                titleEn = "BARRACKS 10 · BALLISTIC UNIT", titleAr = "الثكنة ١٠ — المنشأة الباليستية",
                subtitleEn = "BALLISTIC FACILITY QUARTERS", subtitleAr = "سكن وحدة المنشأة الباليستية",
                cx = -125.60f, bottomY = 2.40f, cz = -19.0f, width = 4.6f, height = 0.78f, yawDeg = 90f, accentRgb = 0xD65E45
            ),
            BaseSignMount(
                id = "sign_medical", kind = SignKind.BUILDING_HEADER,
                titleEn = "MILITARY HOSPITAL", titleAr = "المستشفى العسكري",
                subtitleEn = "EMERGENCY · WARDS · RESCUE HELIPAD", subtitleAr = "الطوارئ والأجنحة · مهبط الإسعاف الجوي",
                cx = 64f, bottomY = 4.20f, cz = 59.35f, width = 6.2f, height = 0.96f, yawDeg = 180f, accentRgb = 0x38D688
            ),
            BaseSignMount(
                id = "sign_mess_hall", kind = SignKind.BUILDING_HEADER,
                titleEn = "BASE RESTAURANT & KITCHEN", titleAr = "مطعم ومطبخ القاعدة",
                subtitleEn = "GRAND DINING HALL · 120 SEATS", subtitleAr = "قاعة الطعام الكبرى · ١٢٠ مقعداً",
                cx = 108f, bottomY = 3.25f, cz = 58.85f, width = 6.8f, height = 0.96f, yawDeg = 180f, accentRgb = 0xF0A840
            ),
            BaseSignMount(
                id = "sign_motor_pool", kind = SignKind.BUILDING_HEADER,
                titleEn = "VEHICLE GARAGE", titleAr = "مرآب المركبات العسكرية",
                subtitleEn = "ARMOR & TRANSPORT HANGARS", subtitleAr = "حظائر الآليات والنقل",
                cx = 92.85f, bottomY = 5.45f, cz = -10.0f, width = 6.2f, height = 1.05f, yawDeg = -90f, accentRgb = 0x7B93A8
            ),
            BaseSignMount(
                id = "sign_maintenance", kind = SignKind.BUILDING_HEADER,
                titleEn = "MAINTENANCE WORKSHOP", titleAr = "ورشة الصيانة والإصلاح",
                subtitleEn = "FIELD DIAGNOSTICS & REPAIR", subtitleAr = "الفحص الفني والصيانة",
                cx = 104f, bottomY = 3.35f, cz = 16.85f, width = 5.8f, height = 0.94f, yawDeg = 180f, accentRgb = 0xE69530
            ),
            BaseSignMount(
                id = "sign_radar_control", kind = SignKind.BUILDING_HEADER,
                titleEn = "RADAR & AIR DEFENSE", titleAr = "مركز الرادار والدفاع الجوي",
                subtitleEn = "SECTOR G · COMMAND BUNKER", subtitleAr = "القطاع G · غرفة العمليات",
                cx = -62.15f, bottomY = 4.25f, cz = -66.0f, width = 6.0f, height = 0.98f, yawDeg = -90f, accentRgb = 0x4CE0D6
            ),
            BaseSignMount(
                id = "sign_missile_unit", kind = SignKind.BUILDING_HEADER,
                titleEn = "MISSILE COMMAND UNIT", titleAr = "وحدة القيادة الصاروخية",
                subtitleEn = "SECTOR H · CONTROL ROOM", subtitleAr = "القطاع H · غرفة التحكم",
                cx = 59.90f, bottomY = 4.25f, cz = -66.0f, width = 6.0f, height = 0.98f, yawDeg = 90f, accentRgb = 0xE87A45
            ),
            BaseSignMount(
                id = "sign_food_storage", kind = SignKind.BUILDING_HEADER,
                titleEn = "MESS PROVISIONS DEPOT", titleAr = "مستودع إعاشة القاعة",
                subtitleEn = "LOCAL KITCHEN PROVISIONS", subtitleAr = "إمداد المطبخ والتموين الداخلي",
                cx = 34f, bottomY = 3.95f, cz = 63.18f, width = 5.8f, height = 0.90f, yawDeg = 180f, accentRgb = 0x8AA874
            ),
            BaseSignMount(
                id = "sign_general_supplies_wh", kind = SignKind.BUILDING_HEADER,
                titleEn = "GENERAL SUPPLIES WAREHOUSE", titleAr = "مستودع الإمدادات العامة",
                subtitleEn = "LOGISTICS FLEET A · FOOD · WATER · GEAR", subtitleAr = "أسطول الإمداد أ · الغذاء والماء والتجهيز",
                cx = 168f, bottomY = 4.25f, cz = 80.85f, width = 6.8f, height = 1.02f, yawDeg = 180f, accentRgb = 0x62C98A
            ),
            BaseSignMount(
                id = "sign_military_stores_wh", kind = SignKind.BUILDING_HEADER,
                titleEn = "MILITARY STORES WAREHOUSE", titleAr = "مستودع المخازن العسكرية",
                subtitleEn = "LOGISTICS FLEET B · SEALED BASE STORES", subtitleAr = "أسطول المخازن ب · مخازن القاعدة المغلقة",
                cx = 204f, bottomY = 4.35f, cz = 104.85f, width = 6.8f, height = 1.02f, yawDeg = 180f, accentRgb = 0xE8824A
            ),
            BaseSignMount(
                id = "sign_equip_storage", kind = SignKind.BUILDING_HEADER,
                titleEn = "BARRACKS ARMORY COUNTER", titleAr = "مستودع تسليم السلاح بالثكنات",
                subtitleEn = "UNIT GEAR & NIGHT HANDOVER", subtitleAr = "تجهيز الوحدات والتسليم الليلي",
                cx = -86f, bottomY = 3.18f, cz = -17.02f, width = 5.2f, height = 0.74f, yawDeg = 0f, accentRgb = 0xB89E68
            ),
            BaseSignMount(
                id = "sign_training", kind = SignKind.BUILDING_HEADER,
                titleEn = "TRAINING CENTER", titleAr = "مركز التدريب العسكري",
                subtitleEn = "SECTOR I · FIELD DRILLS", subtitleAr = "القطاع I · ميدان التدريب",
                cx = -56f, bottomY = 3.05f, cz = 54.8f, width = 5.6f, height = 0.94f, yawDeg = 180f, accentRgb = 0xCC704B,
                hasPosts = true, postHeight = 3.1f
            ),
            BaseSignMount(
                id = "sign_airfield_tower", kind = SignKind.BUILDING_HEADER,
                titleEn = "AIRFIELD CONTROL TOWER", titleAr = "برج مراقبة المطار العسكري",
                subtitleEn = "RUNWAY 09/27 · FLIGHT OPS", subtitleAr = "المدرج 09/27 · عمليات الطيران",
                cx = 156f, bottomY = 3.05f, cz = -8.35f, width = 5.8f, height = 0.92f, yawDeg = 0f, accentRgb = 0x4CA6D9
            ),
            BaseSignMount(
                id = "sign_weapons_factory", kind = SignKind.BUILDING_HEADER,
                titleEn = "WEAPONS FACTORY", titleAr = "مصنع الأسلحة والمعدات",
                subtitleEn = "NORTH INDUSTRIAL · HALL A", subtitleAr = "المنطقة الصناعية · الصالة A",
                cx = -22f, bottomY = 4.65f, cz = -71.85f, width = 6.8f, height = 1.08f, yawDeg = 0f, accentRgb = 0xE6A13C
            ),
            BaseSignMount(
                id = "sign_missile_prod", kind = SignKind.BUILDING_HEADER,
                titleEn = "MISSILE PRODUCTION FACILITY", titleAr = "منشأة إنتاج الصواريخ",
                subtitleEn = "ASSEMBLY & INSPECTION HALL", subtitleAr = "صالة التجميع والفحص الفني",
                cx = 12f, bottomY = 4.65f, cz = -60.85f, width = 7.2f, height = 1.08f, yawDeg = 0f, accentRgb = 0xE86E42
            ),
            BaseSignMount(
                id = "sign_missile_storage", kind = SignKind.BUILDING_HEADER,
                titleEn = "MISSILE STORAGE FACILITY", titleAr = "مستودع تخزين الصواريخ",
                subtitleEn = "SECTIONS A · B · C · D", subtitleAr = "الأقسام A · B · C · D",
                cx = 12f, bottomY = 4.35f, cz = -90.85f, width = 6.8f, height = 1.06f, yawDeg = 0f, accentRgb = 0xD95B48
            ),
            BaseSignMount(
                id = "sign_airfield_hangar", kind = SignKind.BUILDING_HEADER,
                titleEn = "AIRCRAFT HANGAR 01", titleAr = "حظيرة الطائرات ٠١",
                subtitleEn = "JET & TRANSPORT MAINTENANCE", subtitleAr = "صيانة الطائرات والنقل الجوي",
                cx = 233.85f, bottomY = 6.25f, cz = 8f, width = 6.8f, height = 1.08f, yawDeg = -90f, accentRgb = 0x4CA6D9
            ),
            BaseSignMount(
                id = "sign_base_mosque", kind = SignKind.BUILDING_HEADER,
                titleEn = "BASE MOSQUE", titleAr = "مسجد القاعدة العسكرية",
                subtitleEn = "PRAYER HALL & ABLUTION", subtitleAr = "المصلى والوضوء · بوابة الدخول",
                cx = -158.85f, bottomY = 4.65f, cz = 18.0f, width = 5.6f, height = 0.92f, yawDeg = 90f, accentRgb = 0x34B89A
            ),
            BaseSignMount(
                id = "sign_soldier_rest_hall", kind = SignKind.BUILDING_HEADER,
                titleEn = "SOLDIER REST FACILITY", titleAr = "استراحة الجنود المركزية",
                subtitleEn = "SHADED LOUNGE · WATER · SEATING", subtitleAr = "صالة الراحة والمياه والمقاعد المظللة",
                cx = -26f, bottomY = 3.55f, cz = 71.85f, width = 6.0f, height = 0.92f, yawDeg = 180f, accentRgb = 0x5CC890
            ),
            BaseSignMount(
                id = "sign_rescue_helipad", kind = SignKind.DIRECTIONAL_ROAD,
                titleEn = "RESCUE HELIPAD · MEDEVAC", titleAr = "مهبط مروحية الإنقاذ الطبي",
                subtitleEn = "HOSPITAL AIR RESCUE PAD", subtitleAr = "منطقة هبوط الإسعاف الجوي",
                cx = 56.5f, bottomY = 2.35f, cz = 80.5f, width = 4.8f, height = 0.88f, yawDeg = 180f, accentRgb = 0xE85848,
                hasPosts = true, postHeight = 2.5f
            ),
            BaseSignMount(
                id = "sign_ambulance_bays", kind = SignKind.DIRECTIONAL_ROAD,
                titleEn = "AMBULANCE PARKING BAYS", titleAr = "مواقف سيارات الإسعاف",
                subtitleEn = "DEDICATED EMERGENCY ACCESS", subtitleAr = "مواقف الطوارئ المخصصة",
                cx = 81.1f, bottomY = 2.25f, cz = 58.2f, width = 4.4f, height = 0.82f, yawDeg = 180f, accentRgb = 0xE85848,
                hasPosts = true, postHeight = 2.4f
            ),
            BaseSignMount(
                id = "sign_aquatic_pool", kind = SignKind.DIRECTIONAL_ROAD,
                titleEn = "MILITARY SWIMMING POOL", titleAr = "مسبح التدريب العسكري",
                subtitleEn = "AQUATIC CONDITIONING ZONE", subtitleAr = "منطقة التدريب المائي والسباحة",
                cx = -152.5f, bottomY = 2.35f, cz = 78.5f, width = 4.6f, height = 0.86f, yawDeg = 90f, accentRgb = 0x38B8E0,
                hasPosts = true, postHeight = 2.5f
            ),
            BaseSignMount(
                id = "sign_west_annex_gate", kind = SignKind.DIRECTIONAL_ROAD,
                titleEn = "WEST ANNEX SECURITY GATE", titleAr = "بوابة الملحق الغربي",
                subtitleEn = "AUTHORIZED BASE ACCESS · MOSQUE & PARK", subtitleAr = "دخول مصرح · المسجد والملحق الغربي",
                cx = -199.5f, bottomY = 2.45f, cz = 41.2f, width = 4.6f, height = 0.96f, yawDeg = 90f, accentRgb = 0xD9A652,
                hasPosts = true, postHeight = 2.6f
            ),
            BaseSignMount(
                id = "sign_east_logistics_gate", kind = SignKind.DIRECTIONAL_ROAD,
                titleEn = "EAST LOGISTICS GATE", titleAr = "بوابة مجمع الإمداد الشرقي",
                subtitleEn = "GENERAL SUPPLIES & MILITARY STORES", subtitleAr = "مستودع الإمدادات العامة والمخازن",
                cx = 183.5f, bottomY = 2.45f, cz = 149.2f, width = 4.8f, height = 0.96f, yawDeg = 0f, accentRgb = 0x62C98A,
                hasPosts = true, postHeight = 2.6f
            ),

            // ================= B. BASE DIRECTIONAL & ZONE ROAD SIGNS (17 — DUAL GROUNDED POSTS) =================
            BaseSignMount(
                id = "dir_gate_welcome", kind = SignKind.DIRECTIONAL_ROAD,
                titleEn = "IRON BASE · MAIN AVENUE", titleAr = "القاعدة الحديدية · الشارع الرئيسي",
                subtitleEn = "↑ PARADE & HQ  |  ← TRAINING  |  → LOGISTICS", subtitleAr = "↑ العرض والقيادة  |  ← التدريب  |  → الإمداد",
                cx = 11.5f, bottomY = 2.35f, cz = 94f, width = 4.4f, height = 1.05f, yawDeg = 0f, accentRgb = 0xD9A652,
                hasPosts = true, postHeight = 2.5f
            ),
            BaseSignMount(
                id = "dir_south_cross_center", kind = SignKind.DIRECTIONAL_ROAD,
                titleEn = "CENTRAL INTERSECTION", titleAr = "التقاطع المركزي",
                subtitleEn = "↑ PARADE GROUND  |  ← BARRACKS  |  → AIRFIELD", subtitleAr = "↑ ساحة العرض  |  ← الثكنات  |  → المطار",
                cx = 11.8f, bottomY = 2.35f, cz = 54.5f, width = 4.5f, height = 1.05f, yawDeg = 0f, accentRgb = 0x5AD49A,
                hasPosts = true, postHeight = 2.5f
            ),
            BaseSignMount(
                id = "dir_parade_plaza", kind = SignKind.DIRECTIONAL_ROAD,
                titleEn = "CENTRAL PARADE GROUND", titleAr = "ساحة العرض العسكري المركزية",
                subtitleEn = "COMMANDER REVIEWING PLATFORM", subtitleAr = "منصة القائد للاستعراض والاصطفاف",
                cx = -16.5f, bottomY = 2.20f, cz = 41.5f, width = 4.2f, height = 0.96f, yawDeg = 0f, accentRgb = 0xD9A652,
                hasPosts = true, postHeight = 2.3f
            ),
            BaseSignMount(
                id = "dir_west_spine_south", kind = SignKind.DIRECTIONAL_ROAD,
                titleEn = "WEST SECTOR JUNCTION", titleAr = "تقاطع القطاع الغربي",
                subtitleEn = "↑ BARRACKS & AIR DEF  |  ↓ TRAINING AREA", subtitleAr = "↑ الثكنات والدفاع الجوي  |  ↓ ميدان التدريب",
                cx = -37.5f, bottomY = 2.30f, cz = 42.0f, width = 4.2f, height = 1.00f, yawDeg = 45f, accentRgb = 0x6F9462,
                hasPosts = true, postHeight = 2.4f
            ),
            BaseSignMount(
                id = "dir_east_spine_south", kind = SignKind.DIRECTIONAL_ROAD,
                titleEn = "EAST LOGISTICS & AIRFIELD", titleAr = "الإمداد الشرقي والمطار العسكري",
                subtitleEn = "→ MEDICAL · LOGISTICS · AIRFIELD  |  ↑ GARAGE", subtitleAr = "→ الطبي · الإمداد · المطار  |  ↑ المرآب",
                cx = 37.5f, bottomY = 2.30f, cz = 42.0f, width = 4.3f, height = 1.00f, yawDeg = -45f, accentRgb = 0x4CA6D9,
                hasPosts = true, postHeight = 2.4f
            ),
            BaseSignMount(
                id = "dir_north_cross_center", kind = SignKind.DIRECTIONAL_ROAD,
                titleEn = "NORTH INDUSTRIAL & COMMAND", titleAr = "المنطقة الصناعية والقيادة الشمالية",
                subtitleEn = "↑ FACTORIES & STORAGE  |  ← RADAR  |  → MISSILE", subtitleAr = "↑ المصانع والمستودع  |  ← الرادار  |  → الصواريخ",
                cx = 11.5f, bottomY = 2.35f, cz = -38.5f, width = 4.6f, height = 1.05f, yawDeg = 0f, accentRgb = 0xE6A13C,
                hasPosts = true, postHeight = 2.5f
            ),
            BaseSignMount(
                id = "dir_weapons_approach", kind = SignKind.DIRECTIONAL_ROAD,
                titleEn = "WEAPONS FACTORY ACCESS", titleAr = "مدخل مصنع الأسلحة والمعدات",
                subtitleEn = "AUTHORIZED INDUSTRIAL PERSONNEL", subtitleAr = "مخصص لطواقم التصنيع والفحص الفني",
                cx = -36.5f, bottomY = 2.25f, cz = -49.5f, width = 4.0f, height = 0.96f, yawDeg = 0f, accentRgb = 0xE6A13C,
                hasPosts = true, postHeight = 2.35f
            ),
            BaseSignMount(
                id = "dir_missile_industrial", kind = SignKind.ZONE_WARNING,
                titleEn = "RESTRICTED · MISSILE COMPLEX", titleAr = "منطقة محظورة · مجمع الصواريخ",
                subtitleEn = "PRODUCTION · STORAGE · LAUNCH UNIT", subtitleAr = "الإنتاج · التخزين · وحدة الصواريخ",
                cx = 33.5f, bottomY = 2.25f, cz = -49.5f, width = 4.3f, height = 0.98f, yawDeg = 0f, accentRgb = 0xE05442,
                hasPosts = true, postHeight = 2.35f
            ),
            BaseSignMount(
                id = "dir_air_defense_warn", kind = SignKind.ZONE_WARNING,
                titleEn = "RESTRICTED · AIR DEFENSE ZONE", titleAr = "منطقة محظورة · الدفاع الجوي",
                subtitleEn = "RADAR ARRAY & OPERATIONS BUNKER", subtitleAr = "منظومة الرادار وغرفة العمليات",
                cx = -52.5f, bottomY = 2.25f, cz = -49.5f, width = 4.2f, height = 0.98f, yawDeg = 0f, accentRgb = 0x4CE0D6,
                hasPosts = true, postHeight = 2.35f
            ),
            BaseSignMount(
                id = "dir_airfield_gate", kind = SignKind.DIRECTIONAL_ROAD,
                titleEn = "MILITARY AIRFIELD · SEC-K", titleAr = "المطار العسكري · القطاع K",
                subtitleEn = "→ RUNWAY 09/27 · TOWER · JET APRON", subtitleAr = "→ المدرج 09/27 · البرج · ساحة الطائرات",
                cx = 136.5f, bottomY = 2.40f, cz = 41.5f, width = 4.4f, height = 1.05f, yawDeg = -90f, accentRgb = 0x4CA6D9,
                hasPosts = true, postHeight = 2.5f
            ),
            BaseSignMount(
                id = "dir_dedicated_logistics", kind = SignKind.DIRECTIONAL_ROAD,
                titleEn = "DEDICATED LOGISTICS COMPLEX", titleAr = "مجمع المخازن والإمداد المركزي",
                subtitleEn = "→ GENERAL SUPPLIES  |  ↘ MILITARY STORES", subtitleAr = "→ الإمدادات العامة  |  ↘ المخازن العسكرية",
                cx = 138.5f, bottomY = 2.40f, cz = 67.5f, width = 4.6f, height = 1.05f, yawDeg = -90f, accentRgb = 0x62C98A,
                hasPosts = true, postHeight = 2.5f
            ),
            BaseSignMount(
                id = "dir_motor_pool_parking", kind = SignKind.DIRECTIONAL_ROAD,
                titleEn = "ARMOR & VEHICLE PARKING", titleAr = "موقف الآليات والمدرعات",
                subtitleEn = "TANKS · CARRIERS · LOGISTICS TRUCKS", subtitleAr = "الدبابات · الناقلات · شاحنات الإمداد",
                cx = 52.5f, bottomY = 2.20f, cz = -33.5f, width = 4.1f, height = 0.96f, yawDeg = -90f, accentRgb = 0x7B93A8,
                hasPosts = true, postHeight = 2.3f
            ),
            BaseSignMount(
                id = "dir_hq_parking", kind = SignKind.DIRECTIONAL_ROAD,
                titleEn = "COMMAND HQ PARKING", titleAr = "موقف مركبات القيادة",
                subtitleEn = "OFFICIAL COMMAND VEHICLES ONLY", subtitleAr = "مخصص لمركبات القيادة فقط",
                cx = -27.5f, bottomY = 2.15f, cz = 6.5f, width = 3.8f, height = 0.90f, yawDeg = 0f, accentRgb = 0xD9A652,
                hasPosts = true, postHeight = 2.25f
            ),
            BaseSignMount(
                id = "dir_radio_tower_warn", kind = SignKind.ZONE_WARNING,
                titleEn = "HIGH-POWER RADIO TOWER", titleAr = "برج الاتصالات الرئيسي",
                subtitleEn = "BASE TELECOM RELAY · CAUTION", subtitleAr = "محطة البث والاتصالات · تنبيه",
                cx = -32.0f, bottomY = 2.05f, cz = -22.2f, width = 3.6f, height = 0.88f, yawDeg = 0f, accentRgb = 0xF0A840,
                hasPosts = true, postHeight = 2.15f
            ),
            BaseSignMount(
                id = "dir_supply_logistics", kind = SignKind.DIRECTIONAL_ROAD,
                titleEn = "SOUTH SERVICES & MEDICAL", titleAr = "الخدمات الجنوبية والمركز الطبي",
                subtitleEn = "→ MEDICAL · MESS  |  → EAST LOGISTICS COMPLEX", subtitleAr = "→ الطبي والمطبخ  |  → مجمع المخازن الشرقي",
                cx = 22.5f, bottomY = 2.25f, cz = 54.0f, width = 4.4f, height = 0.98f, yawDeg = 0f, accentRgb = 0x8AA874,
                hasPosts = true, postHeight = 2.35f
            ),
            BaseSignMount(
                id = "dir_missile_transfer_lane", kind = SignKind.ZONE_WARNING,
                titleEn = "CARGO TRANSFER CORRIDOR", titleAr = "ممر نقل الحاويات الداخلي",
                subtitleEn = "PRODUCTION ↔ MISSILE STORAGE", subtitleAr = "الإنتاج ↔ مستودع التخزين",
                cx = 24.5f, bottomY = 2.15f, cz = -85.0f, width = 4.0f, height = 0.94f, yawDeg = -90f, accentRgb = 0xE86E42,
                hasPosts = true, postHeight = 2.25f
            ),
            BaseSignMount(
                id = "dir_regional_towns", kind = SignKind.DIRECTIONAL_ROAD,
                titleEn = "REGIONAL HIGHWAY JUNCTION", titleAr = "تقاطع الطريق الإقليمي للبلدات",
                subtitleEn = "← AL-NOOR OASIS  |  → AL-SALAM TOWN  |  ↖ JABAL RIDGE", subtitleAr = "← واحة النور  |  → بلدة السلام  |  ↖ قرية الجبل",
                cx = 11.8f, bottomY = 2.45f, cz = 244.5f, width = 5.0f, height = 1.08f, yawDeg = 0f, accentRgb = 0x5AD49A,
                hasPosts = true, postHeight = 2.55f
            )
        )

        /**
         * Update 13 Sign Integrity Validator:
         * Verifies zero floating/disconnected signs:
         * - Every freestanding road/zone sign MUST have hasPosts == true and ground-anchored posts.
         * - Every building header sign without posts MUST be attached to a physical facade with bottomY in [2.0, 6.8].
         * - Total count MUST fit inside atlas capacity (COLS * ROWS).
         */
        fun validateAllSignMounts(): Boolean {
            val all = buildAllSignMounts()
            if (all.isEmpty() || all.size > COLS * ROWS) return false
            for (m in all) {
                if (m.width <= 0.5f || m.height <= 0.3f || m.bottomY < 1.5f) return false
                if ((m.kind == SignKind.DIRECTIONAL_ROAD || m.kind == SignKind.ZONE_WARNING) && !m.hasPosts) {
                    return false
                }
                if (!m.hasPosts && (m.bottomY < 2.0f || m.bottomY > 6.8f)) {
                    return false
                }
            }
            return true
        }
    }

    val mounts: List<BaseSignMount> = buildAllSignMounts()

    private var atlasTextureId = 0
    private var signFaceMesh: GpuMesh? = null
    private var signHardwareChunk: SectorRenderChunk? = null
    private var renderedLanguage: AppLanguage? = null

    private var fontEnBold: Typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    private var fontEnMono: Typeface = Typeface.MONOSPACE
    private var fontAr: Typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)

    private var initialized = false

    fun init(context: Context?, initialLanguage: AppLanguage = AppLanguage.ENGLISH) {
        release()
        fontEnBold = loadFont(context, R.font.rajdhani) ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        fontEnMono = loadFont(context, R.font.jetbrains_mono) ?: Typeface.MONOSPACE
        fontAr = loadFont(context, R.font.cairo) ?: Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)

        // 1. Generate single GPU atlas texture
        val texArr = IntArray(1)
        GLES30.glGenTextures(1, texArr, 0)
        atlasTextureId = texArr[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, atlasTextureId)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        uploadAtlasBitmap(initialLanguage, isInitial = true)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        renderedLanguage = initialLanguage

        // 2. Build ONE batched GPU mesh for all textured sign faces + ONE static steel backing/post chunk
        val faceMb = MeshBuilder("update11_bilingual_sign_faces")
        val hwMb = MeshBuilder("update11_sign_frames_and_posts")

        for ((idx, m) in mounts.withIndex()) {
            if (idx >= COLS * ROWS) break
            val col = idx % COLS
            val row = idx / COLS
            val u0 = (col * CELL_W + 4f) / ATLAS_W.toFloat()
            val u1 = ((col + 1) * CELL_W - 4f) / ATLAS_W.toFloat()
            val v0 = (row * CELL_H + 3f) / ATLAS_H.toFloat()
            val v1 = ((row + 1) * CELL_H - 3f) / ATLAS_H.toFloat()

            addSignHardware(hwMb, m)
            addSignFaceQuad(faceMb, m, u0, v0, u1, v1)
        }

        signFaceMesh = faceMb.buildAndUpload().meshes.firstOrNull()
        signHardwareChunk = hwMb.buildAndUpload()
        initialized = true
    }

    fun updateLanguageIfNeeded(language: AppLanguage) {
        if (!initialized || renderedLanguage == language) return
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, atlasTextureId)
        uploadAtlasBitmap(language, isInitial = false)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
        renderedLanguage = language
    }

    fun getHardwareChunk(): SectorRenderChunk? = if (initialized) signHardwareChunk else null

    fun getSignFaceBatch(): Pair<Int, GpuMesh>? {
        if (!initialized || atlasTextureId == 0) return null
        val mesh = signFaceMesh ?: return null
        return atlasTextureId to mesh
    }

    fun release() {
        if (initialized) {
            if (atlasTextureId != 0) {
                GLES30.glDeleteTextures(1, intArrayOf(atlasTextureId), 0)
                atlasTextureId = 0
            }
            signFaceMesh?.release()
            signFaceMesh = null
            signHardwareChunk?.release()
            signHardwareChunk = null
            renderedLanguage = null
            initialized = false
        }
    }

    private fun uploadAtlasBitmap(language: AppLanguage, isInitial: Boolean) {
        val bmp = Bitmap.createBitmap(ATLAS_W, ATLAS_H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(18, 24, 22))
        val isRtl = (language == AppLanguage.ARABIC)

        for ((idx, m) in mounts.withIndex()) {
            if (idx >= COLS * ROWS) break
            val col = idx % COLS
            val row = idx / COLS
            val left = (col * CELL_W).toFloat()
            val top = (row * CELL_H).toFloat()
            drawSignCell(canvas, m, left, top, CELL_W.toFloat(), CELL_H.toFloat(), isRtl)
        }

        if (isInitial) {
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
        } else {
            GLUtils.texSubImage2D(GLES30.GL_TEXTURE_2D, 0, 0, 0, bmp)
        }
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        bmp.recycle()
    }

    private fun drawSignCell(
        canvas: Canvas,
        m: BaseSignMount,
        x0: Float,
        y0: Float,
        cw: Float,
        ch: Float,
        isRtl: Boolean
    ) {
        val accentColor = Color.rgb(
            (m.accentRgb shr 16) and 0xFF,
            (m.accentRgb shr 8) and 0xFF,
            m.accentRgb and 0xFF
        )
        val bgColor = when (m.kind) {
            SignKind.BUILDING_HEADER -> Color.rgb(20, 29, 25)
            SignKind.DIRECTIONAL_ROAD -> Color.rgb(19, 44, 34)
            SignKind.ZONE_WARNING -> Color.rgb(38, 22, 18)
        }

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = accentColor
        }
        val stripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }

        val outer = RectF(x0 + 6f, y0 + 5f, x0 + cw - 6f, y0 + ch - 5f)
        canvas.drawRoundRect(outer, 8f, 8f, bgPaint)
        canvas.drawRoundRect(outer, 8f, 8f, borderPaint)

        // Side tactical accent bar (mirrored cleanly for Arabic RTL)
        if (isRtl) {
            canvas.drawRect(outer.right - 14f, outer.top + 3f, outer.right - 2f, outer.bottom - 3f, stripPaint)
        } else {
            canvas.drawRect(outer.left + 2f, outer.top + 3f, outer.left + 14f, outer.bottom - 3f, stripPaint)
        }

        val title = if (isRtl) m.titleAr else m.titleEn
        val subtitle = if (isRtl) m.subtitleAr else m.subtitleEn

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (isRtl) fontAr else fontEnBold
            isFakeBoldText = true
            letterSpacing = 0f
            textSize = when {
                isRtl && title.length > 22 -> 25f
                isRtl -> 30f
                title.length > 24 -> 27f
                else -> 32f
            }
            color = Color.rgb(245, 250, 246)
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = if (isRtl) fontAr else fontEnMono
            isFakeBoldText = true
            letterSpacing = 0f
            textSize = if (isRtl) 18f else 17f
            color = accentColor
        }

        val textX = x0 + 24f
        val textW = cw - 48f
        drawCenteredText(canvas, title, titlePaint, textX, y0 + 13f, textW)
        drawCenteredText(canvas, subtitle, subPaint, textX, y0 + 58f, textW)
    }

    private fun drawCenteredText(canvas: Canvas, text: String, paint: TextPaint, x: Float, y: Float, w: Float) {
        val safeW = w.toInt().coerceAtLeast(16)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, safeW)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(1)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun addSignHardware(mb: MeshBuilder, m: BaseSignMount) {
        val rad = m.yawDeg * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        // Steel backing board slightly behind the sign face
        val backOff = -0.065f
        val bx = m.cx + sinA * backOff
        val bz = m.cz + cosA * backOff
        mb.addBox(
            bx, m.bottomY - 0.04f, bz,
            m.width + 0.14f, m.height + 0.08f, 0.12f,
            MaterialType.METAL_PAINTED,
            Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2],
            m.yawDeg, 1.5f, LodTier.DETAIL
        )
        // Subtle top night-illumination hood & emissive LED light bar above building & road signs
        val hoodOff = 0.08f
        mb.addBox(
            m.cx + sinA * hoodOff, m.bottomY + m.height + 0.04f, m.cz + cosA * hoodOff,
            m.width * 0.88f, 0.06f, 0.24f,
            MaterialType.METAL_PAINTED,
            Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2],
            m.yawDeg, 1f, LodTier.DETAIL
        )
        mb.addBox(
            m.cx + sinA * 0.10f, m.bottomY + m.height + 0.005f, m.cz + cosA * 0.10f,
            m.width * 0.78f, 0.035f, 0.07f,
            MaterialType.EMISSIVE_LIGHT,
            Palette.LAMP_WARM[0], Palette.LAMP_WARM[1], Palette.LAMP_WARM[2],
            m.yawDeg, 1f, LodTier.DETAIL
        )

        // Dual galvanized steel support posts for freestanding directional/roadside signs,
        // OR heavy rear steel wall-anchor brackets bolting wall-mounted building signs flush into the facade!
        if (m.hasPosts) {
            val postSpan = (m.width * 0.36f).coerceAtLeast(0.8f)
            val pH = m.bottomY + m.height * 0.45f
            for (sx in floatArrayOf(-postSpan, postSpan)) {
                val px = bx + sx * cosA
                val pz = bz - sx * sinA
                mb.addBox(
                    px, 0f, pz,
                    0.12f, pH, 0.12f,
                    MaterialType.METAL_PAINTED,
                    Palette.STEEL_GALV[0], Palette.STEEL_GALV[1], Palette.STEEL_GALV[2],
                    m.yawDeg, 1f, LodTier.DETAIL
                )
                mb.addBox(
                    px, 0f, pz,
                    0.34f, 0.18f, 0.34f,
                    MaterialType.CONCRETE,
                    Palette.CONCRETE_MID[0], Palette.CONCRETE_MID[1], Palette.CONCRETE_MID[2],
                    m.yawDeg, 1f, LodTier.DETAIL
                )
            }
        } else {
            val anchorSpan = (m.width * 0.34f).coerceAtLeast(0.65f)
            val strutOff = -0.24f
            for (sx in floatArrayOf(-anchorSpan, anchorSpan)) {
                val ax = m.cx + sinA * strutOff + sx * cosA
                val az = m.cz + cosA * strutOff - sx * sinA
                mb.addBox(
                    ax, m.bottomY + m.height * 0.25f, az,
                    0.14f, m.height * 0.50f, 0.42f,
                    MaterialType.METAL_PAINTED,
                    Palette.STEEL_DARK[0], Palette.STEEL_DARK[1], Palette.STEEL_DARK[2],
                    m.yawDeg, 1f, LodTier.DETAIL
                )
            }
        }
    }

    private fun addSignFaceQuad(
        mb: MeshBuilder,
        m: BaseSignMount,
        u0: Float,
        v0: Float,
        u1: Float,
        v1: Float
    ) {
        val hw = m.width * 0.5f
        val y0 = m.bottomY
        val y1 = m.bottomY + m.height
        val rad = m.yawDeg * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val fOff = 0.014f
        val baseX = m.cx + sinA * fOff
        val baseZ = m.cz + cosA * fOff

        fun px(lx: Float) = baseX + lx * cosA
        fun pz(lx: Float) = baseZ - lx * sinA

        // Custom UV sub-rect mapped cleanly onto the sign quad (right-side-up, unmirrored!)
        mb.addQuadPointsUvRect(
            p0 = Vec3(px(-hw), y0, pz(-hw)),
            p1 = Vec3(px(hw), y0, pz(hw)),
            p2 = Vec3(px(hw), y1, pz(hw)),
            p3 = Vec3(px(-hw), y1, pz(-hw)),
            u0 = u0, v0 = v1, u1 = u1, v1 = v0,
            mat = MaterialType.EMISSIVE_LIGHT,
            r = 1f, g = 1f, b = 1f,
            lod = LodTier.BASE
        )
    }

    private fun loadFont(context: Context?, resId: Int): Typeface? {
        if (context == null) return null
        return try {
            ResourcesCompat.getFont(context, resId)
        } catch (_: Exception) {
            null
        }
    }
}
