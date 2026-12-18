package com.example.ui

import com.example.BuildConfig
import com.example.world.BreakdownEventType
import com.example.world.CommandMeetingTopic
import com.example.world.DailyRoutinePhase
import com.example.world.MaintenanceEventFrequency
import com.example.world.TrainingGroupType

/**
 * Update 12: Complete bilingual (English + Arabic) strings for:
 * - 7-option In-Game Pause Menu
 * - About the Game page (uses actual BuildConfig.VERSION_NAME / VERSION_CODE)
 * - HUD Customization & Safe Button Duplicator
 * - Physical Weather (Rain/Wind scales, Puddles, Cloud Shadow, Reset)
 * - Graphics Texture Quality & Performance Mode
 * - Intro Play Mode (Every Launch / First Launch Only / Disabled)
 * - Command HQ Meetings, Official Visitors, Maintenance/Power Grid, and 5-Group Daily Life
 */
data class Update12Strings(
    // Pause Menu (7 Options)
    val btnPauseHud: String,
    val cdPauseHud: String,
    val pauseTitle: String,
    val pauseSubtitle: String,
    val pauseContinue: String,
    val pauseGraphics: String,
    val pauseWeather: String,
    val pauseTime: String,
    val pauseControlsHud: String,
    val pauseAbout: String,
    val pauseExit: String,
    val pauseExitTitle: String,
    val pauseExitBody: String,
    val pauseExitToMenu: String,
    val pauseExitApp: String,
    val pauseCancel: String,

    // Settings 4-Tab Labels & New Controls
    val tabGraphics: String,
    val tabWeather: String,
    val tabTime: String,
    val tabControlsHud: String,
    val labelTextureQuality: String,
    val labelPerformanceMode: String,
    val labelRainIntensity: String,
    val labelWindIntensity: String,
    val btnResetWeather: String,
    val labelPuddleCoverage: String,
    val labelCloudShadow: String,
    val labelIntroPlayMode: String,
    val labelButtonSpacing: String,

    // HUD Duplicator & Editor
    val hudDupSectionTitle: String,
    val hudDupAddHint: String,
    val hudDupDeleteBtn: String,
    val hudDupSelectedScale: String,
    val hudDupSelectedAlpha: String,
    val hudDupCountFmt: String,
    val hudDupJoystickLocked: String,
    val hudRestoreOriginalBtn: String,

    // About the Game Page (Actual App Version — no phase numbers)
    val aboutPageTitle: String,
    val aboutGameName: String,
    val aboutGameNameAr: String,
    val aboutDeveloperLabel: String,
    val aboutDeveloperName: String,
    val aboutVersionLabel: String,
    val aboutVersionValue: String,
    val aboutBuildLabel: String,
    val aboutBuildValue: String,
    val aboutOverviewTitle: String,
    val aboutOverviewBody: String,
    val aboutCreditsTitle: String,
    val aboutCreditLines: List<String>,
    val aboutBtnBack: String,

    // Commander HQ & Ops Tab (Meetings, Visitors, Maintenance, Daily Life)
    val cmdTabHqOps: String,
    val hqMeetingTitle: String,
    val hqStartMeeting: String,
    val hqEndMeeting: String,
    val hqSeatedCount: String,
    val hqMeetingIdle: String,
    val hqVisitorTitle: String,
    val hqTriggerVisit: String,
    val hqCompleteVisit: String,
    val hqVisitsCompleted: String,
    val hqPhotographersActive: String,
    val hqVisitorIdle: String,
    val maintTitle: String,
    val maintGridOnline: String,
    val maintGridOutage: String,
    val maintBackupGenActive: String,
    val maintAutoEvents: String,
    val maintFrequency: String,
    val maintTriggerOutage: String,
    val maintTriggerBreakdown: String,
    val maintDispatchRepair: String,
    val maintRepairedCount: String,
    val maintNoActiveIssues: String,
    val dailyLifeTitle: String,
    val dailyTrainingGroupsLabel: String,
    val townBadgePrefix: String,
    val emergencyPowerBanner: String
) {
    fun translateDailyPhase(phase: DailyRoutinePhase): String = when (phase) {
        DailyRoutinePhase.MORNING_PARADE -> if (isAr) "الطابور الصباحي" else "Morning Parade"
        DailyRoutinePhase.MIDDAY_TRAINING -> if (isAr) "التدريب الميداني (٥ مجموعات)" else "Midday Training (5 Groups)"
        DailyRoutinePhase.AFTERNOON_MEALS_AND_REST -> if (isAr) "الغداء والراحة" else "Meals & Rest"
        DailyRoutinePhase.EVENING_PRAYER -> if (isAr) "صلاة العصر والمسجد" else "Mosque Prayer"
        DailyRoutinePhase.EVENING_DUTIES -> if (isAr) "المهام المسائية والرياضة" else "Evening Duties"
        DailyRoutinePhase.NIGHT_BARRACKS -> if (isAr) "روتين الثكنات الليلي" else "Night Barracks Routine"
    }

    fun translateTrainingGroup(group: TrainingGroupType): String = when (group) {
        TrainingGroupType.PUSHUPS -> if (isAr) "الضغط" else "Push-ups"
        TrainingGroupType.RUNNING -> if (isAr) "الجري" else "Running"
        TrainingGroupType.WEIGHTLIFTING -> if (isAr) "رفع الأثقال" else "Weights"
        TrainingGroupType.FICTIONAL_TARGET_RANGE -> if (isAr) "ميدان الرماية" else "Range"
        TrainingGroupType.SWIMMING_POOL -> if (isAr) "المسبح" else "Pool"
    }

    fun translateMeetingTopic(topic: CommandMeetingTopic): String =
        if (isAr) topic.labelAr else topic.labelEn

    fun translateBreakdown(type: BreakdownEventType): String =
        if (isAr) type.labelAr else type.labelEn

    fun translateMaintFreq(freq: MaintenanceEventFrequency): String = when (freq) {
        MaintenanceEventFrequency.LOW -> if (isAr) "منخفض" else "LOW"
        MaintenanceEventFrequency.NORMAL -> if (isAr) "عادي" else "NORMAL"
        MaintenanceEventFrequency.HIGH -> if (isAr) "مرتفع" else "HIGH"
    }

    private val isAr: Boolean get() = aboutDeveloperLabel == "المطوّر"

    companion object {
        val ENGLISH = Update12Strings(
            btnPauseHud = "PAUSE",
            cdPauseHud = "Open Pause Menu",
            pauseTitle = "PAUSE MENU",
            pauseSubtitle = "IRON BASE · COMMAND OPERATIONS",
            pauseContinue = "CONTINUE",
            pauseGraphics = "GRAPHICS",
            pauseWeather = "WEATHER",
            pauseTime = "TIME",
            pauseControlsHud = "CONTROLS AND HUD CUSTOMIZATION",
            pauseAbout = "ABOUT THE GAME",
            pauseExit = "EXIT",
            pauseExitTitle = "EXIT SESSION?",
            pauseExitBody = "All progress, custom HUD layout, weather, time, and graphics preferences are saved automatically.",
            pauseExitToMenu = "MAIN MENU",
            pauseExitApp = "EXIT APP",
            pauseCancel = "CANCEL",

            tabGraphics = "GRAPHICS",
            tabWeather = "WEATHER",
            tabTime = "TIME",
            tabControlsHud = "CONTROLS & HUD",
            labelTextureQuality = "TEXTURE QUALITY",
            labelPerformanceMode = "Performance Mode (Boost FPS)",
            labelRainIntensity = "Rain Intensity",
            labelWindIntensity = "Wind Intensity",
            btnResetWeather = "RESET WEATHER",
            labelPuddleCoverage = "Road Wetness",
            labelCloudShadow = "Cloud Cover",
            labelIntroPlayMode = "STARTUP INTRO MODE",
            labelButtonSpacing = "Button Spacing",

            hudDupSectionTitle = "DUPLICATE BUTTON",
            hudDupAddHint = "Tap an action to add a movable duplicate (Joystick excluded)",
            hudDupDeleteBtn = "DELETE COPY",
            hudDupSelectedScale = "Copy Size",
            hudDupSelectedAlpha = "Copy Opacity",
            hudDupCountFmt = "Copies",
            hudDupJoystickLocked = "Movement stick cannot be duplicated",
            hudRestoreOriginalBtn = "RESTORE DEFAULT",

            aboutPageTitle = "ABOUT THE GAME",
            aboutGameName = "IRON BASE",
            aboutGameNameAr = "القاعدة الحديدية",
            aboutDeveloperLabel = "DEVELOPER",
            aboutDeveloperName = "FALCON GAMES",
            aboutVersionLabel = "VERSION",
            aboutVersionValue = "v${BuildConfig.VERSION_NAME}",
            aboutBuildLabel = "BUILD",
            aboutBuildValue = "${BuildConfig.VERSION_CODE}",
            aboutOverviewTitle = "SIMULATION OVERVIEW",
            aboutOverviewBody = "IRON BASE is a fictional 3D military base command simulation built for landscape play. Direct daily soldier formations and 5-group training schedules, lead Command HQ meetings, host official visitors, oversee electrical grid and facility maintenance, drive armored vehicles across the base and 3 surrounding oasis towns, and control dynamic physical weather and a full 24-hour cycle.",
            aboutCreditsTitle = "CREDITS",
            aboutCreditLines = listOf(
                "Studio & Direction — FALCON GAMES",
                "3D Engine, Lighting & Physical Weather — FALCON GAMES Engineering",
                "World Architecture, Fleet & Daily Life AI — FALCON GAMES Simulation",
                "Tactical Interface & Bilingual EN / AR Localization — FALCON GAMES UI"
            ),
            aboutBtnBack = "BACK TO PAUSE",

            cmdTabHqOps = "HQ & OPS",
            hqMeetingTitle = "COMMAND HQ BRIEFING",
            hqStartMeeting = "START MEETING",
            hqEndMeeting = "END MEETING",
            hqSeatedCount = "Officers Seated",
            hqMeetingIdle = "No active command briefing in session.",
            hqVisitorTitle = "OFFICIAL VISITORS & MEDIA",
            hqTriggerVisit = "HOST OFFICIAL VISIT",
            hqCompleteVisit = "CONCLUDE VISIT",
            hqVisitsCompleted = "Completed Visits",
            hqPhotographersActive = "Media Photographers",
            hqVisitorIdle = "No official delegation currently on base.",
            maintTitle = "ELECTRICAL GRID & MAINTENANCE",
            maintGridOnline = "MAIN POWER ONLINE",
            maintGridOutage = "POWER OUTAGE · EMERGENCY LIGHTS",
            maintBackupGenActive = "Backup Generators Active",
            maintAutoEvents = "Automatic Maintenance Events",
            maintFrequency = "Event Frequency",
            maintTriggerOutage = "SIMULATE OUTAGE",
            maintTriggerBreakdown = "EQUIPMENT FAULT",
            maintDispatchRepair = "DISPATCH TECH",
            maintRepairedCount = "Repairs Completed",
            maintNoActiveIssues = "All base utilities and facilities operational.",
            dailyLifeTitle = "DAILY SOLDIER ROUTINE",
            dailyTrainingGroupsLabel = "Active Training Squads",
            townBadgePrefix = "TOWN",
            emergencyPowerBanner = "BACKUP POWER · EMERGENCY LIGHTING"
        )

        val ARABIC = Update12Strings(
            btnPauseHud = "إيقاف",
            cdPauseHud = "فتح قائمة الإيقاف المؤقت",
            pauseTitle = "قائمة الإيقاف المؤقت",
            pauseSubtitle = "القاعدة الحديدية · عمليات القيادة",
            pauseContinue = "استمرار",
            pauseGraphics = "الرسوميات",
            pauseWeather = "الطقس",
            pauseTime = "الوقت",
            pauseControlsHud = "التحكم وتخصيص الواجهة",
            pauseAbout = "حول اللعبة",
            pauseExit = "خروج",
            pauseExitTitle = "الخروج من الجلسة؟",
            pauseExitBody = "يتم حفظ تقدمك وتخطيط الأزرار المخصص وإعدادات الطقس والوقت والرسوميات تلقائياً.",
            pauseExitToMenu = "القائمة الرئيسية",
            pauseExitApp = "إغلاق التطبيق",
            pauseCancel = "إلغاء",

            tabGraphics = "الرسوميات",
            tabWeather = "الطقس",
            tabTime = "الوقت",
            tabControlsHud = "التحكم والواجهة",
            labelTextureQuality = "جودة الخامات",
            labelPerformanceMode = "وضع الأداء العالي",
            labelRainIntensity = "شدة المطر",
            labelWindIntensity = "شدة الرياح",
            btnResetWeather = "إعادة ضبط الطقس",
            labelPuddleCoverage = "بلل الطرق",
            labelCloudShadow = "غطاء السحب",
            labelIntroPlayMode = "وضع العرض الافتتاحي",
            labelButtonSpacing = "تباعد الأزرار",

            hudDupSectionTitle = "نسخ زر تحكم",
            hudDupAddHint = "اضغط على إجراء لإضافة نسخة متحركة (عصا الحركة مستثناة)",
            hudDupDeleteBtn = "حذف النسخة",
            hudDupSelectedScale = "حجم النسخة",
            hudDupSelectedAlpha = "شفافية النسخة",
            hudDupCountFmt = "النسخ",
            hudDupJoystickLocked = "لا يمكن نسخ عصا الحركة الرئيسية",
            hudRestoreOriginalBtn = "استعادة الافتراضي",

            aboutPageTitle = "حول اللعبة",
            aboutGameName = "IRON BASE",
            aboutGameNameAr = "القاعدة الحديدية",
            aboutDeveloperLabel = "المطوّر",
            aboutDeveloperName = "FALCON GAMES",
            aboutVersionLabel = "الإصدار",
            aboutVersionValue = "الإصدار ${BuildConfig.VERSION_NAME}",
            aboutBuildLabel = "رقم البناء",
            aboutBuildValue = "${BuildConfig.VERSION_CODE}",
            aboutOverviewTitle = "نبذة عن المحاكاة",
            aboutOverviewBody = "القاعدة الحديدية (IRON BASE) هي محاكاة خيالية ثلاثية الأبعاد لقيادة قاعدة عسكرية بالوضع الأفقي. قُد التشكيلات اليومية و٥ مجموعات تدريبية، وترأّس اجتماعات القيادة، واستقبل الزوار الرسميين والمصورين، وأشرف على شبكة الكهرباء والصيانة، وقُد المركبات العسكرية داخل القاعدة وعبر ٣ بلدات محيطة مع طقس فيزيائي ودورة ٢٤ ساعة.",
            aboutCreditsTitle = "فريق العمل والحقوق",
            aboutCreditLines = listOf(
                "الاستوديو والتطوير — FALCON GAMES",
                "المحرك ثلاثي الأبعاد والإضاءة والطقس الفيزيائي — هندسة FALCON GAMES",
                "تصميم العالم والأسطول والحياة اليومية — محاكاة FALCON GAMES",
                "واجهة القيادة والتعريب الكامل — تصميم FALCON GAMES"
            ),
            aboutBtnBack = "العودة لقائمة الإيقاف",

            cmdTabHqOps = "القيادة والصيانة",
            hqMeetingTitle = "اجتماع مقر القيادة",
            hqStartMeeting = "بدء اجتماع",
            hqEndMeeting = "إنهاء الاجتماع",
            hqSeatedCount = "القادة الحاضرون",
            hqMeetingIdle = "لا يوجد اجتماع قيادي منعقد حالياً.",
            hqVisitorTitle = "الزوار الرسميون والإعلام",
            hqTriggerVisit = "استقبال زيارة رسمية",
            hqCompleteVisit = "إنهاء الزيارة",
            hqVisitsCompleted = "الزيارات المكتملة",
            hqPhotographersActive = "المصورون الميدانيون",
            hqVisitorIdle = "لا يوجد وفد رسمي في القاعدة حالياً.",
            maintTitle = "شبكة الكهرباء والصيانة",
            maintGridOnline = "الكهرباء الرئيسية مستقرة",
            maintGridOutage = "انقطاع كهرباء · إضاءة طوارئ",
            maintBackupGenActive = "المولدات الاحتياطية تعمل",
            maintAutoEvents = "أحداث الصيانة التلقائية",
            maintFrequency = "تكرار الأعطال",
            maintTriggerOutage = "محاكاة انقطاع كهرباء",
            maintTriggerBreakdown = "عطل تجهيزات",
            maintDispatchRepair = "إرسال فني",
            maintRepairedCount = "الإصلاحات المكتملة",
            maintNoActiveIssues = "جميع مرافق القاعدة وشبكة الطاقة تعمل بكفاءة.",
            dailyLifeTitle = "الروتين اليومي للجنود",
            dailyTrainingGroupsLabel = "مجموعات التدريب النشطة",
            townBadgePrefix = "بلدة",
            emergencyPowerBanner = "طاقة احتياطية · إضاءة طوارئ"
        )

        fun forLanguage(lang: AppLanguage): Update12Strings =
            if (lang == AppLanguage.ARABIC) ARABIC else ENGLISH
    }
}
