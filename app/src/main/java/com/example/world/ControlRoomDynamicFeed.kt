package com.example.world

import com.example.engine.LaunchSimPhase
import com.example.engine.VehicleFleetTelemetry
import com.example.engine.WorldTimePeriod
import com.example.ui.AppLanguage
import kotlin.math.floor

/**
 * 6 Distinct Fictional Administrative & Operational Control Room Information Screens.
 * Rendered dynamically onto BOTH the actual physical 3D monitors inside the Control Rooms
 * and synchronized with the interactive console displays.
 * Strictly fictional and administrative (no real weapon targeting, guidance, or trajectories).
 */
enum class ControlRoomScreenKind {
    OVERVIEW,
    PERSONNEL,
    EQUIPMENT,
    MAINTENANCE,
    BASE_ACTIVITY,
    COMMUNICATIONS,
    RADAR_TRACKING
}

enum class ScreenStatusTone {
    OK,
    INFO,
    WARN,
    ACTIVE
}

data class ControlRoomMonitorMount(
    val screenKind: ControlRoomScreenKind,
    val cx: Float,
    val bottomY: Float,
    val cz: Float,
    val width: Float,
    val height: Float,
    val yawDeg: Float,
    val roomId: String
)

data class ControlRoomLiveState(
    val worldClockFormatted: String = "08:30",
    val worldDateFormatted: String = "DAY 01",
    val worldTimeHours: Float = 8.5f,
    val worldTimePeriod: WorldTimePeriod = WorldTimePeriod.MORNING,
    val commandRoomPersonnelCount: Int = 6,
    val totalPersonnelCount: Int = 66,
    val kitchenStaffCount: Int = 5,
    val hospitalStaffCount: Int = 4,
    val hospitalPatientCount: Int = 5,
    val lunchRoutineActive: Boolean = false,
    val lunchDiningCount: Int = 0,
    val lunchQueueCount: Int = 0,
    val nightRoutinePhase: NightRoutinePhase = NightRoutinePhase.DAYTIME,
    val nightSleepingCount: Int = 0,
    val nightGuardCount: Int = 10,
    val maintRepairActive: Boolean = false,
    val maintConditionPercent: Int = 88,
    val fleetStatus: List<VehicleFleetTelemetry> = emptyList(),
    val launchPhase: LaunchSimPhase = LaunchSimPhase.IDLE,
    val rotationTick: Int = 0,
    // Phase 09 Live Base Extensions
    val weatherLabelEn: String = "Partly Cloudy",
    val weatherLabelAr: String = "غائم جزئياً",
    val formationActive: Boolean = false,
    val formationPresentCount: Int = 0,
    val airfieldAirborne: Boolean = false,
    val gateApprovedCount: Int = 0,
    val gatePendingCount: Int = 0
)

data class ScreenRow(
    val cells: List<String>,
    val tone: ScreenStatusTone = ScreenStatusTone.INFO
)

data class ScreenDocument(
    val kind: ControlRoomScreenKind,
    val isRtl: Boolean,
    val headerTitle: String,
    val headerBadge: String,
    val timestamp: String,
    val accentRgb: Int,
    val kpiPairs: List<Pair<String, String>>,
    val columnHeaders: List<String>,
    val rows: List<ScreenRow>,
    val footerTicker: String,
    val revisionKey: String
)

/**
 * Pure-Kotlin Dynamic Control Room Information Generator.
 * Produces structured, consistent, bilingual (English LTR & Arabic RTL) operational records
 * for all 6 Control Room monitors, reacting automatically to live game time, personnel routines,
 * fleet telemetry, maintenance tasks, and periodic rotation ticks.
 */
object ControlRoomDynamicFeed {

    const val ROTATION_INTERVAL_SECONDS = 4.5f

    fun rotationTickForElapsed(elapsedSeconds: Float): Int =
        floor((elapsedSeconds.coerceAtLeast(0f) / ROTATION_INTERVAL_SECONDS).toDouble()).toInt()

    fun buildAllScreens(
        state: ControlRoomLiveState,
        language: AppLanguage
    ): Map<ControlRoomScreenKind, ScreenDocument> {
        val result = LinkedHashMap<ControlRoomScreenKind, ScreenDocument>(6)
        for (kind in ControlRoomScreenKind.entries) {
            result[kind] = buildScreen(kind, state, language)
        }
        return result
    }

    fun buildScreen(
        kind: ControlRoomScreenKind,
        state: ControlRoomLiveState,
        language: AppLanguage
    ): ScreenDocument {
        val isAr = language == AppLanguage.ARABIC
        return when (kind) {
            ControlRoomScreenKind.OVERVIEW -> buildOverviewScreen(state, isAr)
            ControlRoomScreenKind.PERSONNEL -> buildPersonnelScreen(state, isAr)
            ControlRoomScreenKind.EQUIPMENT -> buildEquipmentScreen(state, isAr)
            ControlRoomScreenKind.MAINTENANCE -> buildMaintenanceScreen(state, isAr)
            ControlRoomScreenKind.BASE_ACTIVITY -> buildBaseActivityScreen(state, isAr)
            ControlRoomScreenKind.COMMUNICATIONS -> buildCommunicationsScreen(state, isAr)
            ControlRoomScreenKind.RADAR_TRACKING -> buildRadarTrackingScreen(state, isAr)
        }
    }

    private fun periodLabel(period: WorldTimePeriod, isAr: Boolean): String = when (period) {
        WorldTimePeriod.EARLY_MORNING -> if (isAr) "الفجر" else "EARLY MORNING"
        WorldTimePeriod.MORNING -> if (isAr) "الصباح" else "MORNING"
        WorldTimePeriod.NOON -> if (isAr) "الظهيرة" else "NOON"
        WorldTimePeriod.AFTERNOON -> if (isAr) "العصر" else "AFTERNOON"
        WorldTimePeriod.SUNSET -> if (isAr) "الغروب" else "SUNSET"
        WorldTimePeriod.EVENING -> if (isAr) "المساء" else "EVENING"
        WorldTimePeriod.NIGHT -> if (isAr) "الليل" else "NIGHT"
    }

    /**
     * Update 14 Part 2 §6: Fictional Radar-Style Command HQ Wall Display (animated circular sweep,
     * fictional perimeter/airfield/convoy monitoring — strictly non-operational simulation visuals).
     */
    private fun buildRadarTrackingScreen(s: ControlRoomLiveState, isAr: Boolean): ScreenDocument {
        val sweepDeg = ((s.rotationTick * 37) % 360)
        val isNight = s.nightRoutinePhase != NightRoutinePhase.DAYTIME
        val kpis = if (isAr) {
            listOf(
                "نطاق المسح" to "360°",
                "زاوية الرادار" to "${sweepDeg}°",
                "حالة المطار" to if (s.airfieldAirborne) "مروحية محلقة" else "مهبط جاهز",
                "الحماية" to if (isNight) "مناوبة ليلية" else "نهار مستقر"
            )
        } else {
            listOf(
                "SCAN ARC" to "360°",
                "BEAM AZIMUTH" to "${sweepDeg}°",
                "AIRFIELD" to if (s.airfieldAirborne) "HELI AIRBORNE" else "PAD READY",
                "PERIMETER" to if (isNight) "NIGHT WATCH" else "DAY CLEAR"
            )
        }
        val rows = if (isAr) {
            listOf(
                ScreenRow(listOf("قطاع الشمال", "برج القيادة + المقر", "آمن"), ScreenStatusTone.OK),
                ScreenRow(listOf("الملحق الغربي", "المسجد + البوابة الغربية", "مستقر"), ScreenStatusTone.ACTIVE),
                ScreenRow(listOf("القطاع الشرقي", "المطار + المستودعات", if (s.airfieldAirborne) "نشط" else "جاهز"), ScreenStatusTone.INFO),
                ScreenRow(listOf("قوافل الإمداد", "مركبات لوجستية متحركة", "قيد الرصد"), ScreenStatusTone.OK),
                ScreenRow(listOf("مدينة المنارة", "الطرق الإقليمية الخمسة", "حركة طبيعية"), ScreenStatusTone.OK)
            )
        } else {
            listOf(
                ScreenRow(listOf("NORTH SECTOR", "Command HQ & Towers", "CLEAR"), ScreenStatusTone.OK),
                ScreenRow(listOf("WEST ANNEX", "Base Mosque & West Gate", "SECURED"), ScreenStatusTone.ACTIVE),
                ScreenRow(listOf("EAST SECTOR", "Airfield & Logistics Hub", if (s.airfieldAirborne) "AIRBORNE" else "NOMINAL"), ScreenStatusTone.INFO),
                ScreenRow(listOf("CONVOY NET", "Active Supply & Stores", "TRACKING"), ScreenStatusTone.OK),
                ScreenRow(listOf("AL-MANARA", "5 Regional Town Corridors", "NORMAL"), ScreenStatusTone.OK)
            )
        }
        val footer = if (isAr) {
            "${s.worldClockFormatted} — رادار المراقبة الافتراضي نشط · المسح الدوري ${sweepDeg}° · جميع القطاعات مؤمنة"
        } else {
            "${s.worldClockFormatted} — FICTIONAL BASE RADAR DISPLAY ACTIVE · SWEEP ${sweepDeg}° · ALL SECTORS NOMINAL"
        }
        val rev = "RAD|$isAr|${s.worldClockFormatted}|$sweepDeg|$isNight|${s.airfieldAirborne}|${s.gateApprovedCount}"
        return ScreenDocument(
            kind = ControlRoomScreenKind.RADAR_TRACKING,
            isRtl = isAr,
            headerTitle = if (isAr) "رادار المراقبة — مقر القيادة" else "COMMAND HQ RADAR DISPLAY",
            headerBadge = if (isAr) "مسح حي" else "SCANNING",
            timestamp = "${s.worldClockFormatted} · ${periodLabel(s.worldTimePeriod, isAr)}",
            accentRgb = 0x3CE896,
            kpiPairs = kpis,
            columnHeaders = if (isAr) listOf("القطاع", "التغطية", "الحالة") else listOf("SECTOR", "COVERAGE", "STATUS"),
            rows = rows,
            footerTicker = footer,
            revisionKey = rev
        )
    }

    private fun buildOverviewScreen(s: ControlRoomLiveState, isAr: Boolean): ScreenDocument {
        val isNight = s.nightRoutinePhase != NightRoutinePhase.DAYTIME
        val activityText = when {
            isNight -> if (isAr) "مناوبة ليلية" else "NIGHT WATCH"
            s.lunchRoutineActive -> if (isAr) "مناوبة الغداء" else "LUNCH ROTATION"
            s.launchPhase != LaunchSimPhase.IDLE -> if (isAr) "عرض مرئي نشط" else "VISUAL SIM ACTIVE"
            else -> if (isAr) "مراقبة قياسية" else "STANDARD MONITORING"
        }
        val activeUnitsReady = if (isNight) "5 / 7" else "7 / 7"
        val scheduleNoteIdx = s.rotationTick % 3
        val footer = when (scheduleNoteIdx) {
            0 -> if (isAr) "${s.worldClockFormatted} — غرفة التحكم تعمل بكفاءة كاملة · جميع الأنظمة مستقرة"
            else "${s.worldClockFormatted} — CONTROL ROOM ACTIVE · ALL BASE SYSTEMS NOMINAL"
            1 -> if (isAr) "${s.worldClockFormatted} — القوة الحالية داخل الغرفة: ${s.commandRoomPersonnelCount} أفراد · المناوبة مستمرة"
            else "${s.worldClockFormatted} — DUTY PERSONNEL PRESENT: ${s.commandRoomPersonnelCount} OFFICERS · WATCH CONTINUOUS"
            else -> if (isAr) "${s.worldClockFormatted} — فترة اليوم: ${periodLabel(s.worldTimePeriod, true)} · المراقبة الإدارية مفعلة"
            else "${s.worldClockFormatted} — PERIOD: ${periodLabel(s.worldTimePeriod, false)} · BASE ADMIN MONITOR ONLINE"
        }

        val kpis = if (isAr) {
            listOf(
                "حالة الغرفة" to "نشط",
                "الأفراد داخل الغرفة" to "${s.commandRoomPersonnelCount}",
                "الوقت الحالي" to s.worldClockFormatted,
                "البيئة الداخلية" to "طبيعي 21°م"
            )
        } else {
            listOf(
                "ROOM STATUS" to "ACTIVE",
                "PERSONNEL PRESENT" to "${s.commandRoomPersonnelCount}",
                "BASE TIME" to s.worldClockFormatted,
                "ENVIRONMENT" to "NORMAL 21°C"
            )
        }

        val rows = if (isAr) {
            listOf(
                ScreenRow(listOf("اسم المنشأة", "غرفة تحكم وحدة الصواريخ الباليستية", "مؤمن"), ScreenStatusTone.ACTIVE),
                ScreenRow(listOf("نشاط الغرفة", activityText, "مستقر"), ScreenStatusTone.OK),
                ScreenRow(listOf("الطقس والمطار", "${s.weatherLabelAr} · ${if (s.airfieldAirborne) "مروحية محلقة" else "مهبط جاهز"}", "نشط"), ScreenStatusTone.INFO),
                ScreenRow(listOf("البوابة والطابور", "موافقة: ${s.gateApprovedCount} · طابور: ${if (s.formationActive) "${s.formationPresentCount} جندي" else "غير نشط"}", periodLabel(s.worldTimePeriod, true)), ScreenStatusTone.OK),
                ScreenRow(listOf("حالة الصيانة العامة", "${s.maintConditionPercent}% جاهزية الورشة", if (s.maintRepairActive) "قيد الصيانة" else "طبيعي"), if (s.maintRepairActive) ScreenStatusTone.WARN else ScreenStatusTone.OK)
            )
        } else {
            listOf(
                ScreenRow(listOf("FACILITY", "Ballistic Unit Control Room", "SECURED"), ScreenStatusTone.ACTIVE),
                ScreenRow(listOf("ROOM ACTIVITY", activityText, "STABLE"), ScreenStatusTone.OK),
                ScreenRow(listOf("WEATHER & AIRFIELD", "${s.weatherLabelEn} · ${if (s.airfieldAirborne) "Heli Airborne" else "Helipad Ready"}", "ACTIVE"), ScreenStatusTone.INFO),
                ScreenRow(listOf("GATE & FORMATION", "Cleared: ${s.gateApprovedCount} · Roll Call: ${if (s.formationActive) "${s.formationPresentCount}" else "Standby"}", periodLabel(s.worldTimePeriod, false)), ScreenStatusTone.OK),
                ScreenRow(listOf("MAINTENANCE BAY", "${s.maintConditionPercent}% Fleet Readiness", if (s.maintRepairActive) "SERVICING" else "NOMINAL"), if (s.maintRepairActive) ScreenStatusTone.WARN else ScreenStatusTone.OK)
            )
        }

        val rev = "OV|$isAr|${s.worldClockFormatted}|${s.worldTimePeriod}|${s.commandRoomPersonnelCount}|$isNight|${s.lunchRoutineActive}|${s.maintConditionPercent}|${s.maintRepairActive}|${s.weatherLabelEn}|${s.airfieldAirborne}|${s.gateApprovedCount}|${s.formationActive}|$scheduleNoteIdx"
        return ScreenDocument(
            kind = ControlRoomScreenKind.OVERVIEW,
            isRtl = isAr,
            headerTitle = if (isAr) "نظرة عامة — غرفة التحكم" else "CONTROL ROOM OVERVIEW",
            headerBadge = if (isAr) "نشط" else "ACTIVE",
            timestamp = "${s.worldClockFormatted} · ${periodLabel(s.worldTimePeriod, isAr)}",
            accentRgb = 0x2FD4C8,
            kpiPairs = kpis,
            columnHeaders = if (isAr) listOf("البند", "التفاصيل المباشرة", "الحالة") else listOf("METRIC", "LIVE DETAIL", "STATUS"),
            rows = rows,
            footerTicker = footer,
            revisionKey = rev
        )
    }

    private fun buildPersonnelScreen(s: ControlRoomLiveState, isAr: Boolean): ScreenDocument {
        val isNight = s.nightRoutinePhase != NightRoutinePhase.DAYTIME
        val isLunch = s.lunchRoutineActive
        val page = s.rotationTick % 2

        val trainingDuty = when {
            isNight -> if (isAr) "راحة الثكنات" else "Barracks Rest"
            isLunch -> if (isAr) "تناول الغداء" else "Lunch Mess"
            else -> if (isAr) "تدريب ميداني" else "Field Drills"
        }
        val trainingLoc = when {
            isNight -> if (isAr) "الثكنات" else "Barracks"
            isLunch -> if (isAr) "قاعة الطعام" else "Dining Hall"
            else -> if (isAr) "ساحة التدريب" else "Training Area"
        }
        val trainingTone = if (isNight || isLunch) ScreenStatusTone.INFO else ScreenStatusTone.OK

        val rows = if (page == 0) {
            if (isAr) {
                listOf(
                    ScreenRow(listOf("العقيد ميرسر", "قيادة التحكم", "إشراف مناوبة", "غرفة التحكم"), ScreenStatusTone.ACTIVE),
                    ScreenRow(listOf("النقيب تشين", "الدفاع الجوي", "مراقبة رادار", "غرفة الرادار"), ScreenStatusTone.OK),
                    ScreenRow(listOf("الرقيب فانس", "أمن البوابة", "حراسة محيطية", "البوابة الرئيسية"), ScreenStatusTone.OK),
                    ScreenRow(listOf("الرقيب رييس", "كتيبة التدريب", trainingDuty, trainingLoc), trainingTone),
                    ScreenRow(listOf("الرقيب كوالسكي", "صيانة المركبات", if (isNight) "مناوبة ليلية" else "فحص الأسطول", "الورشة"), ScreenStatusTone.WARN)
                )
            } else {
                listOf(
                    ScreenRow(listOf("Col. Mercer", "Command Unit", "Watch Lead", "Control Room"), ScreenStatusTone.ACTIVE),
                    ScreenRow(listOf("Capt. Chen", "Air Defense", "Radar Ops", "Radar Room"), ScreenStatusTone.OK),
                    ScreenRow(listOf("Sgt. Vance", "Gate Security", "Perimeter Guard", "Main Gate"), ScreenStatusTone.OK),
                    ScreenRow(listOf("Sgt. Reyes", "Training Unit", trainingDuty, trainingLoc), trainingTone),
                    ScreenRow(listOf("Sgt. Kowalski", "Motor Pool", if (isNight) "Night Standby" else "Fleet Service", "Workshop"), ScreenStatusTone.WARN)
                )
            }
        } else {
            if (isAr) {
                listOf(
                    ScreenRow(listOf("الملازم فاسكيز", "تحليل البيانات", "مراجعة السجلات", "غرفة التحكم"), ScreenStatusTone.OK),
                    ScreenRow(listOf("د. المنصور", "المستشفى العسكري", "رعاية طبية", "المستشفى"), ScreenStatusTone.ACTIVE),
                    ScreenRow(listOf("الشيف طارق", "التموين والمطبخ", if (isLunch) "تقديم الغداء" else "تحضير الوجبات", "المطبخ"), ScreenStatusTone.OK),
                    ScreenRow(listOf("العريف سالم", "دورية المحيط", "دورية نشطة", "الطريق المحيطي"), ScreenStatusTone.OK),
                    ScreenRow(listOf("فريق الصيانة (6)", "الورشة الفنية", if (s.maintRepairActive) "إصلاح جاري" else "فحص دوري", "مرآب الصيانة"), if (s.maintRepairActive) ScreenStatusTone.WARN else ScreenStatusTone.OK)
                )
            } else {
                listOf(
                    ScreenRow(listOf("Lt. Vasquez", "Ops Analysis", "Log Review", "Control Room"), ScreenStatusTone.OK),
                    ScreenRow(listOf("Dr. Al-Mansoor", "Base Hospital", "Medical Care", "Hospital"), ScreenStatusTone.ACTIVE),
                    ScreenRow(listOf("Chef Tariq", "Mess Kitchen", if (isLunch) "Serving Lunch" else "Meal Prep", "Dining Hall"), ScreenStatusTone.OK),
                    ScreenRow(listOf("Cpl. Salem", "Perimeter Unit", "Active Patrol", "Perimeter Rd"), ScreenStatusTone.OK),
                    ScreenRow(listOf("Tech Crew (6)", "Workshop Bay", if (s.maintRepairActive) "Active Repair" else "Inspection", "Motor Pool"), if (s.maintRepairActive) ScreenStatusTone.WARN else ScreenStatusTone.OK)
                )
            }
        }

        val kpis = if (isAr) {
            listOf(
                "إجمالي القوة" to "${s.totalPersonnelCount}",
                "في الخدمة" to "${(s.totalPersonnelCount - s.nightSleepingCount).coerceAtLeast(10)}",
                "في الراحة" to "${s.nightSleepingCount}",
                "صفحة السجل" to "${page + 1} / 2"
            )
        } else {
            listOf(
                "TOTAL STAFF" to "${s.totalPersonnelCount}",
                "ON DUTY" to "${(s.totalPersonnelCount - s.nightSleepingCount).coerceAtLeast(10)}",
                "RESTING" to "${s.nightSleepingCount}",
                "ROSTER PAGE" to "${page + 1} / 2"
            )
        }

        val footer = if (isAr) {
            "التحديث التلقائي للسجل · الحراس المناوبون: ${s.nightGuardCount} · طاقم المستشفى: ${s.hospitalStaffCount}"
        } else {
            "AUTO-ROTATING ROSTER · GUARDS ON POST: ${s.nightGuardCount} · MEDICAL STAFF: ${s.hospitalStaffCount}"
        }

        val rev = "PR|$isAr|$page|${s.totalPersonnelCount}|${s.nightSleepingCount}|$isNight|$isLunch|${s.maintRepairActive}"
        return ScreenDocument(
            kind = ControlRoomScreenKind.PERSONNEL,
            isRtl = isAr,
            headerTitle = if (isAr) "سجلات الأفراد والوحدات" else "PERSONNEL RECORDS",
            headerBadge = if (isAr) "السجل ${page + 1}/2" else "ROSTER ${page + 1}/2",
            timestamp = s.worldClockFormatted,
            accentRgb = 0xE6B34C,
            kpiPairs = kpis,
            columnHeaders = if (isAr) listOf("الاسم", "الوحدة", "المهمة الحالية", "الموقع") else listOf("NAME", "UNIT", "CURRENT DUTY", "LOCATION"),
            rows = rows,
            footerTicker = footer,
            revisionKey = rev
        )
    }

    private fun buildEquipmentScreen(s: ControlRoomLiveState, isAr: Boolean): ScreenDocument {
        val diagTick = s.rotationTick % 3
        val hvacCond = 88
        val powerCond = 97 + (if (diagTick == 1) 1 else 0)
        val rows = if (isAr) {
            listOf(
                ScreenRow(listOf("منظومة الرادار الرئيسية", "98%", "متصل", "محدثة", "12 أبريل"), ScreenStatusTone.OK),
                ScreenRow(listOf("خوادم القياس والتحكم", "97%", "متصل", "محدثة", "13 أبريل"), ScreenStatusTone.OK),
                ScreenRow(listOf("تبريد وتكييف الغرفة", "$hvacCond%", "متصل", "فحص مجدول", "08 أبريل"), ScreenStatusTone.WARN),
                ScreenRow(listOf("هيدروليك المنصة الفنية", "99%", if (s.launchPhase == LaunchSimPhase.IDLE) "استعداد" else "نشط", "محدثة", "14 أبريل"), ScreenStatusTone.ACTIVE),
                ScreenRow(listOf("محطة الطاقة الاحتياطية", "$powerCond%", "متصل", "محدثة", "11 أبريل"), ScreenStatusTone.OK),
                ScreenRow(listOf("مرحل الاتصالات الداخلية", "96%", "متصل", "محدثة", "13 أبريل"), ScreenStatusTone.OK)
            )
        } else {
            listOf(
                ScreenRow(listOf("Primary Radar Array", "98%", "ONLINE", "CURRENT", "12 APR"), ScreenStatusTone.OK),
                ScreenRow(listOf("Telemetry Server Rack", "97%", "ONLINE", "CURRENT", "13 APR"), ScreenStatusTone.OK),
                ScreenRow(listOf("HVAC Cooling Unit", "$hvacCond%", "ONLINE", "SCHEDULED", "08 APR"), ScreenStatusTone.WARN),
                ScreenRow(listOf("Pad Hydraulic Frame", "99%", if (s.launchPhase == LaunchSimPhase.IDLE) "STANDBY" else "ACTIVE", "CURRENT", "14 APR"), ScreenStatusTone.ACTIVE),
                ScreenRow(listOf("Power Substation", "$powerCond%", "ONLINE", "CURRENT", "11 APR"), ScreenStatusTone.OK),
                ScreenRow(listOf("Internal Comms Relay", "96%", "ONLINE", "CURRENT", "13 APR"), ScreenStatusTone.OK)
            )
        }

        val kpis = if (isAr) {
            listOf(
                "المعدات النشطة" to "6 / 6",
                "متوسط الجاهزية" to "96%",
                "تنبيهات الصيانة" to "1 مجدول",
                "آخر فحص" to "اليوم"
            )
        } else {
            listOf(
                "ACTIVE UNITS" to "6 / 6",
                "AVG CONDITION" to "96%",
                "ALERTS" to "1 DUE",
                "INSPECTION" to "TODAY"
            )
        }

        val footer = when (diagTick) {
            0 -> if (isAr) "فحص المعدات التلقائي: جميع الوحدات الأساسية ضمن الحدود الطبيعية"
            else "AUTO DIAGNOSTICS: ALL PRIMARY CONTROL ROOM EQUIPMENT WITHIN SPECS"
            1 -> if (isAr) "ملاحظة فنية: وحدة التبريد HVAC مجدولة للصيانة الوقائية الروتينية"
            else "TECH NOTICE: HVAC COOLING UNIT SCHEDULED FOR PREVENTIVE FILTER CHECK"
            else -> if (isAr) "استقرار الطاقة والاتصالات: 98% · بدون أعطال حرجة"
            else "POWER & COMMS STABILITY: 98% · ZERO CRITICAL FAULTS"
        }

        val rev = "EQ|$isAr|$diagTick|${s.launchPhase}|${s.worldClockFormatted}"
        return ScreenDocument(
            kind = ControlRoomScreenKind.EQUIPMENT,
            isRtl = isAr,
            headerTitle = if (isAr) "حالة المعدات والأنظمة" else "EQUIPMENT STATUS",
            headerBadge = if (isAr) "تشغيلي" else "OPERATIONAL",
            timestamp = s.worldClockFormatted,
            accentRgb = 0x52D681,
            kpiPairs = kpis,
            columnHeaders = if (isAr) listOf("المعدة", "الحالة%", "التوفر", "الصيانة", "آخر فحص") else listOf("EQUIPMENT", "COND", "AVAIL", "MAINT", "INSPECT"),
            rows = rows,
            footerTicker = footer,
            revisionKey = rev
        )
    }

    private fun buildMaintenanceScreen(s: ControlRoomLiveState, isAr: Boolean): ScreenDocument {
        val fleet = s.fleetStatus
        val avgCond = if (fleet.isNotEmpty()) fleet.sumOf { it.conditionPercent } / fleet.size else s.maintConditionPercent
        val serviceNeeded = fleet.count { it.conditionPercent < 75 || it.fuelPercent < 30 }
        val page = s.rotationTick % 2

        val rows = if (fleet.isNotEmpty() && page == 0) {
            fleet.take(6).map { v ->
                val statusStr = when {
                    v.isOccupied -> if (isAr) "قيد التشغيل" else "ACTIVE"
                    v.conditionPercent < 75 -> if (isAr) "تحتاج صيانة" else "SERVICE DUE"
                    v.fuelPercent < 30 -> if (isAr) "تزود وقود" else "LOW FUEL"
                    else -> if (isAr) "جاهزة" else "READY"
                }
                val tone = when {
                    v.conditionPercent < 75 || v.fuelPercent < 30 -> ScreenStatusTone.WARN
                    v.isOccupied -> ScreenStatusTone.ACTIVE
                    else -> ScreenStatusTone.OK
                }
                ScreenRow(
                    cells = listOf(v.shortCode, "${v.conditionPercent}%", "${v.fuelPercent}%", statusStr),
                    tone = tone
                )
            }
        } else {
            if (isAr) {
                listOf(
                    ScreenRow(listOf("WO-104 فحص فرامل M-600", "مكتمل", "الرقيب كوالسكي", "المرآب 01"), ScreenStatusTone.OK),
                    ScreenRow(listOf("WO-105 تبديل زيت V-44", if (s.maintRepairActive) "قيد التنفيذ" else "مجدول", "الفني راشد", "المرآب 01"), ScreenStatusTone.WARN),
                    ScreenRow(listOf("WO-106 فحص مولد الطوارئ", "مكتمل", "فريق الطاقة", "القطاع ب"), ScreenStatusTone.OK),
                    ScreenRow(listOf("WO-107 معايرة مستشعر رادار", "مكتمل", "طاقم الرادار", "الدفاع الجوي"), ScreenStatusTone.OK),
                    ScreenRow(listOf("WO-108 فحص إطارات APC-8", "قيد المراجعة", "الرقيب كوالسكي", "ساحة النقل"), ScreenStatusTone.INFO)
                )
            } else {
                listOf(
                    ScreenRow(listOf("WO-104 M-600 Brake Check", "COMPLETE", "Sgt. Kowalski", "Bay 01"), ScreenStatusTone.OK),
                    ScreenRow(listOf("WO-105 V-44 Oil Service", if (s.maintRepairActive) "IN PROGRESS" else "PENDING", "Tech. Rashid", "Bay 01"), ScreenStatusTone.WARN),
                    ScreenRow(listOf("WO-106 Backup Generator", "COMPLETE", "Power Crew", "Sector B"), ScreenStatusTone.OK),
                    ScreenRow(listOf("WO-107 Radar Calibration", "COMPLETE", "Radar Techs", "Air Def"), ScreenStatusTone.OK),
                    ScreenRow(listOf("WO-108 APC-8 Tire Check", "QUEUED", "Sgt. Kowalski", "Motor Pool"), ScreenStatusTone.INFO)
                )
            }
        }

        val kpis = if (isAr) {
            listOf(
                "جاهزية الأسطول" to "$avgCond%",
                "مركبات للصيانة" to "$serviceNeeded",
                "الورشة الفنية" to if (s.maintRepairActive) "تعمل" else "جاهزة",
                "العرض" to if (page == 0) "الأسطول" else "المهام"
            )
        } else {
            listOf(
                "FLEET HEALTH" to "$avgCond%",
                "SERVICE DUE" to "$serviceNeeded",
                "WORKSHOP" to if (s.maintRepairActive) "ACTIVE" else "READY",
                "VIEW" to if (page == 0) "FLEET" else "TASKS"
            )
        }

        val colHeaders = if (page == 0) {
            if (isAr) listOf("المركبة", "الحالة%", "الوقود%", "الوضع") else listOf("VEHICLE", "COND", "FUEL", "STATUS")
        } else {
            if (isAr) listOf("أمر العمل", "الإنجاز", "المسؤول", "الموقع") else listOf("WORK ORDER", "STATE", "ASSIGNED", "BAY")
        }

        val footer = if (isAr) {
            "مشرف الصيانة: الرقيب كوالسكي · جاهزية الورشة: ${s.maintConditionPercent}%"
        } else {
            "MAINTENANCE LEAD: SGT. KOWALSKI · WORKSHOP BAY READINESS: ${s.maintConditionPercent}%"
        }

        val fleetSig = fleet.joinToString(",") { "${it.shortCode}:${it.conditionPercent}:${it.fuelPercent}:${it.isOccupied}" }
        val rev = "MT|$isAr|$page|$fleetSig|${s.maintRepairActive}|${s.maintConditionPercent}"
        return ScreenDocument(
            kind = ControlRoomScreenKind.MAINTENANCE,
            isRtl = isAr,
            headerTitle = if (isAr) "تقارير الصيانة والأسطول" else "MAINTENANCE REPORTS",
            headerBadge = if (isAr) (if (page == 0) "الأسطول" else "أوامر العمل") else (if (page == 0) "FLEET" else "TASKS"),
            timestamp = s.worldClockFormatted,
            accentRgb = 0xF08B33,
            kpiPairs = kpis,
            columnHeaders = colHeaders,
            rows = rows,
            footerTicker = footer,
            revisionKey = rev
        )
    }

    private fun buildBaseActivityScreen(s: ControlRoomLiveState, isAr: Boolean): ScreenDocument {
        val isNight = s.nightRoutinePhase != NightRoutinePhase.DAYTIME
        val isLunch = s.lunchRoutineActive
        val trainingAct = when {
            isNight -> if (isAr) "متوقف (ليل)" else "PAUSED (NIGHT)"
            isLunch -> if (isAr) "استراحة الغداء" else "LUNCH BREAK"
            else -> if (isAr) "تدريبات نشطة" else "ACTIVE DRILLS"
        }
        val canteenAct = when {
            isLunch -> if (isAr) "خدمة الغداء (${s.lunchDiningCount})" else "SERVING (${s.lunchDiningCount})"
            isNight -> if (isAr) "إغلاق مسائي" else "CLOSED / CLEAN"
            else -> if (isAr) "تحضير الوجبات" else "PREP ACTIVE"
        }
        val barracksAct = when {
            isNight -> if (isAr) "نوم وراحة (${s.nightSleepingCount})" else "RESTING (${s.nightSleepingCount})"
            else -> if (isAr) "تفتيش ونظافة" else "STANDBY"
        }

        val rows = if (isAr) {
            listOf(
                ScreenRow(listOf("البوابة الرئيسية", "${s.nightGuardCount} حراس", if (s.gatePendingCount > 0) "فحص مركبة جاري" else "مرور منظم (${s.gateApprovedCount})"), if (s.gatePendingCount > 0) ScreenStatusTone.WARN else ScreenStatusTone.OK),
                ScreenRow(listOf("ساحة العرض والتدريب", if (s.formationActive) "${s.formationPresentCount} طابور" else if (isNight || isLunch) "0" else "26", if (s.formationActive) "الطابور الصباحي" else trainingAct), if (s.formationActive) ScreenStatusTone.ACTIVE else if (isNight || isLunch) ScreenStatusTone.INFO else ScreenStatusTone.OK),
                ScreenRow(listOf("المطار العسكري SEC-K", "6 فنيين", if (s.airfieldAirborne) "رحلة مروحية نشطة" else "صيانة على المهبط"), if (s.airfieldAirborne) ScreenStatusTone.ACTIVE else ScreenStatusTone.OK),
                ScreenRow(listOf("قاعة الطعام والثكنات", "${s.lunchDiningCount} طعام / ${s.nightSleepingCount} ثكنات", if (isLunch) canteenAct else barracksAct), if (isLunch || isNight) ScreenStatusTone.ACTIVE else ScreenStatusTone.INFO),
                ScreenRow(listOf("المستشفى العسكري", "${s.hospitalStaffCount} طاقم / ${s.hospitalPatientCount} مرضى", "رعاية 24 ساعة"), ScreenStatusTone.OK),
                ScreenRow(listOf("مرآب الصيانة والمدرعات", "${s.fleetStatus.size} مركبات", if (s.maintRepairActive) "إصلاح نشط" else "جاهزية الأسطول"), if (s.maintRepairActive) ScreenStatusTone.WARN else ScreenStatusTone.OK)
            )
        } else {
            listOf(
                ScreenRow(listOf("Main Checkpoint Gate", "${s.nightGuardCount} Guards", if (s.gatePendingCount > 0) "INSPECTION PENDING" else "FLOW ACTIVE (${s.gateApprovedCount})"), if (s.gatePendingCount > 0) ScreenStatusTone.WARN else ScreenStatusTone.OK),
                ScreenRow(listOf("Parade & Training", if (s.formationActive) "${s.formationPresentCount} Formed" else if (isNight || isLunch) "0" else "26", if (s.formationActive) "MORNING FORMATION" else trainingAct), if (s.formationActive) ScreenStatusTone.ACTIVE else if (isNight || isLunch) ScreenStatusTone.INFO else ScreenStatusTone.OK),
                ScreenRow(listOf("Military Airfield SEC-K", "6 Crew", if (s.airfieldAirborne) "HELI OPS AIRBORNE" else "HELIPAD SERVICING"), if (s.airfieldAirborne) ScreenStatusTone.ACTIVE else ScreenStatusTone.OK),
                ScreenRow(listOf("Dining & Barracks", "${s.lunchDiningCount} Mess / ${s.nightSleepingCount} Rest", if (isLunch) canteenAct else barracksAct), if (isLunch || isNight) ScreenStatusTone.ACTIVE else ScreenStatusTone.INFO),
                ScreenRow(listOf("Military Hospital", "${s.hospitalStaffCount} Staff / ${s.hospitalPatientCount} Pts", "24H CARE"), ScreenStatusTone.OK),
                ScreenRow(listOf("Motor Pool & Armor", "${s.fleetStatus.size} Units", if (s.maintRepairActive) "REPAIR ACTIVE" else "FLEET READY"), if (s.maintRepairActive) ScreenStatusTone.WARN else ScreenStatusTone.OK)
            )
        }

        val kpis = if (isAr) {
            listOf(
                "الفترة" to periodLabel(s.worldTimePeriod, true),
                "في المطعم" to "${s.lunchDiningCount}",
                "في الثكنات" to "${s.nightSleepingCount}",
                "المستشفى" to "${s.hospitalPatientCount} مرضى"
            )
        } else {
            listOf(
                "PERIOD" to periodLabel(s.worldTimePeriod, false),
                "DINING" to "${s.lunchDiningCount}",
                "BARRACKS" to "${s.nightSleepingCount}",
                "HOSPITAL" to "${s.hospitalPatientCount} PTS"
            )
        }

        val footer = if (isAr) {
            "متابعة مباشرة لأنشطة القاعدة · قاعة الطعام بالانتظار: ${s.lunchQueueCount} · جميع القطاعات مؤمنة"
        } else {
            "LIVE BASE SECTORS MONITOR · MESS QUEUE: ${s.lunchQueueCount} · ALL COMPOUNDS SECURED"
        }

        val rev = "BA|$isAr|${s.worldTimePeriod}|$isNight|$isLunch|${s.lunchDiningCount}|${s.lunchQueueCount}|${s.nightSleepingCount}|${s.maintRepairActive}"
        return ScreenDocument(
            kind = ControlRoomScreenKind.BASE_ACTIVITY,
            isRtl = isAr,
            headerTitle = if (isAr) "نشاط القاعدة والقطاعات" else "BASE ACTIVITY MONITOR",
            headerBadge = periodLabel(s.worldTimePeriod, isAr),
            timestamp = s.worldClockFormatted,
            accentRgb = 0x4EA3FF,
            kpiPairs = kpis,
            columnHeaders = if (isAr) listOf("المبنى / القطاع", "التواجد", "النشاط الحالي") else listOf("SECTOR / BUILDING", "PRESENCE", "CURRENT ACTIVITY"),
            rows = rows,
            footerTicker = footer,
            revisionKey = rev
        )
    }

    private fun buildCommunicationsScreen(s: ControlRoomLiveState, isAr: Boolean): ScreenDocument {
        val isNight = s.nightRoutinePhase != NightRoutinePhase.DAYTIME
        val isLunch = s.lunchRoutineActive
        val scrollOffset = s.rotationTick % 4

        val allMsgs = if (isAr) {
            val dynamicTop = when {
                isNight -> ScreenRow(listOf(s.worldClockFormatted, "إدارة القاعدة", "تفعيل روتين المبيت الليلي في الثكنات · الحراسة مستمرة"), ScreenStatusTone.ACTIVE)
                isLunch -> ScreenRow(listOf(s.worldClockFormatted, "التموين", "خدمة غداء الظهيرة نشطة في قاعة الطعام (${s.lunchDiningCount} جندي)"), ScreenStatusTone.ACTIVE)
                else -> ScreenRow(listOf(s.worldClockFormatted, "غرفة التحكم", "حالة غرفة التحكم: نشط · جميع القنوات الإدارية متصلة"), ScreenStatusTone.OK)
            }
            listOf(
                dynamicTop,
                ScreenRow(listOf("08:00", "القيادة العامة", "اكتمال طابور التفتيش الصباحي وتوزيع المهام اليومية"), ScreenStatusTone.INFO),
                ScreenRow(listOf("09:30", "الورشة الفنية", if (s.maintRepairActive) "صيانة المركبات جارية في المرآب 01" else "اكتمل الفحص الدوري للأسطول بنسبة ${s.maintConditionPercent}%"), ScreenStatusTone.WARN),
                ScreenRow(listOf("10:15", "المستشفى العسكري", "الطاقم الطبي في المناوبة · ${s.hospitalPatientCount} حالات تحت الملاحظة"), ScreenStatusTone.OK),
                ScreenRow(listOf("11:45", "إشعار روتيني", "تذكير بجدول استراحة الغداء للوحدات غير المناوبة"), ScreenStatusTone.INFO),
                ScreenRow(listOf("14:20", "أمن البوابة", "تقرير المحيط: جميع نقاط التفتيش هادئة ومؤمنة"), ScreenStatusTone.OK),
                ScreenRow(listOf("16:40", "الدفاع الجوي", "اكتمال المعايرة الدورية لأجهزة الرادار بنجاح"), ScreenStatusTone.OK),
                ScreenRow(listOf("19:30", "الشؤون الإدارية", "تحديث سجل المناوبة المسائية وإضاءة الممرات تلقائياً"), ScreenStatusTone.INFO)
            )
        } else {
            val dynamicTop = when {
                isNight -> ScreenRow(listOf(s.worldClockFormatted, "BASE ADMIN", "Night barracks rest protocol active · Perimeter guards on post"), ScreenStatusTone.ACTIVE)
                isLunch -> ScreenRow(listOf(s.worldClockFormatted, "MESS HALL", "Noon lunch service active in Dining Hall (${s.lunchDiningCount} dining)"), ScreenStatusTone.ACTIVE)
                else -> ScreenRow(listOf(s.worldClockFormatted, "CONTROL ROOM", "Control Room Status: ACTIVE · Internal admin channels nominal"), ScreenStatusTone.OK)
            }
            listOf(
                dynamicTop,
                ScreenRow(listOf("08:00", "BASE HQ", "Morning roll-call complete · Daily sector duties assigned"), ScreenStatusTone.INFO),
                ScreenRow(listOf("09:30", "MOTOR POOL", if (s.maintRepairActive) "Vehicle repair operation underway in Bay 01" else "Routine fleet inspection logged at ${s.maintConditionPercent}% readiness"), ScreenStatusTone.WARN),
                ScreenRow(listOf("10:15", "HOSPITAL", "Medical staff on shift · ${s.hospitalPatientCount} patients under routine care"), ScreenStatusTone.OK),
                ScreenRow(listOf("11:45", "BASE NOTICE", "Scheduled noon lunch rotation notice for off-post personnel"), ScreenStatusTone.INFO),
                ScreenRow(listOf("14:20", "GATE SECURITY", "Perimeter report: All checkpoints clear and verified"), ScreenStatusTone.OK),
                ScreenRow(listOf("16:40", "AIR DEFENSE", "Routine radar calibration check completed with zero faults"), ScreenStatusTone.OK),
                ScreenRow(listOf("19:30", "ADMIN OPS", "Evening shift roster published · Night perimeter lights armed"), ScreenStatusTone.INFO)
            )
        }

        // Always keep live top event pinned at row 0, and smoothly cycle the remaining 4 visible log lines
        val visibleRows = ArrayList<ScreenRow>(5)
        visibleRows.add(allMsgs[0])
        val tail = allMsgs.drop(1)
        for (i in 0 until 4) {
            visibleRows.add(tail[(scrollOffset + i) % tail.size])
        }

        val kpis = if (isAr) {
            listOf(
                "القناة" to "CH-01 داخلي",
                "التشفير" to "مؤمن",
                "الرسائل" to "${allMsgs.size}",
                "التحديث" to "تلقائي"
            )
        } else {
            listOf(
                "CHANNEL" to "CH-01 INT",
                "LINK" to "SECURED",
                "NOTICES" to "${allMsgs.size}",
                "FEED" to "LIVE AUTO"
            )
        }

        val footer = if (isAr) {
            "بث الاتصالات الداخلية · تحديث تلقائي للرسائل والتقارير الإدارية"
        } else {
            "INTERNAL BASE COMMS FEED · AUTOMATIC ADMIN & UNIT LOG UPDATES"
        }

        val rev = "CM|$isAr|${s.worldClockFormatted}|$isNight|$isLunch|${s.lunchDiningCount}|${s.maintRepairActive}|$scrollOffset"
        return ScreenDocument(
            kind = ControlRoomScreenKind.COMMUNICATIONS,
            isRtl = isAr,
            headerTitle = if (isAr) "الاتصالات والإشعارات الداخلية" else "INTERNAL COMMUNICATIONS",
            headerBadge = if (isAr) "بث مباشر" else "LIVE FEED",
            timestamp = s.worldClockFormatted,
            accentRgb = 0x38D9A9,
            kpiPairs = kpis,
            columnHeaders = if (isAr) listOf("الوقت", "الجهة", "نص الإشعار / التقرير") else listOf("TIME", "SOURCE", "MESSAGE / NOTICE"),
            rows = visibleRows,
            footerTicker = footer,
            revisionKey = rev
        )
    }
}
