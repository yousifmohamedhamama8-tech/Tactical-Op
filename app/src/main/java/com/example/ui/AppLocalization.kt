package com.example.ui

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.LayoutDirection
import com.example.engine.GraphicsQuality
import com.example.engine.InteractionPrompt
import com.example.engine.InteractionType
import com.example.engine.LaunchSimPhase
import com.example.engine.PlayerAnimState
import com.example.engine.TimeOfDay
import com.example.world.NightRoutinePhase

enum class AppLanguage(
    val code: String,
    val nativeLabel: String,
    val layoutDirection: LayoutDirection
) {
    ENGLISH("en", "English", LayoutDirection.Ltr),
    ARABIC("ar", "العربية", LayoutDirection.Rtl);

    val isRtl: Boolean get() = this == ARABIC

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

object LanguagePreferences {
    private const val PREFS_NAME = "base_command_prefs"
    private const val KEY_LANGUAGE = "app_language"

    fun load(context: Context): AppLanguage {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return AppLanguage.fromCode(prefs.getString(KEY_LANGUAGE, AppLanguage.ENGLISH.code))
    }

    fun save(context: Context, language: AppLanguage) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LANGUAGE, language.code).apply()
    }
}

data class LocalizedStrings(
    val language: AppLanguage,
    // Top HUD & Navigation
    val baseDesignation: String,
    val fpsUnit: String,
    val interiorPrefix: String,
    val headingPrefix: String,
    val positionPrefix: String,
    val eastAbbr: String,
    val northAbbr: String,
    val cardinals: List<String>, // N, NE, E, SE, S, SW, W, NW
    val btnSectors: String,
    val btnSettings: String,
    val camTps: String,
    val camAerial: String,
    val aerialModeLabel: String,
    val hintControls: String,
    val minimapNorth: String,
    val minimapLabel: String,
    // Panels
    val panelSectorsTitle: String,
    val sectorJumpSubtitle: String,
    val panelSettingsTitle: String,
    val labelLanguage: String,
    val labelQualityPreset: String,
    val labelTimeOfDay: String,
    val labelRenderStats: String,
    // Render Stats labels
    val statFps: String,
    val statPersonnel: String,
    val statVehicles: String,
    val statBuildings: String,
    val statAnimState: String,
    val statDrawCalls: String,
    val statTriangles: String,
    val statCulled: String,
    val statShadowMap: String,
    val statLodRange: String,
    val shadowOff: String,
    val shadowHard: String,
    // Right-hand Action Cluster & Weapon
    val btnEquip: String,
    val btnStow: String,
    val btnSit: String,
    val btnStand: String,
    val btnCrouch: String,
    val btnRun: String,
    val btnWalk: String,
    val btnJump: String,
    val btnFire: String,
    val btnAim: String,
    val btnReloadShort: String,
    val ammoPrefix: String,
    val reloadingStatus: String,
    // Vehicle Driving HUD
    val defaultVehicleName: String,
    val drivingModeHint: String,
    val speedUnitKmh: String,
    val steerLeft: String,
    val steerRight: String,
    val lightsOn: String,
    val lightsOff: String,
    val exitVehicle: String,
    val pedalRevLabel: String,
    val pedalBrakeLabel: String,
    val pedalStopShort: String,
    val pedalAccelLabel: String,
    val pedalGasShort: String,
    // Radar Control Console
    val radarConsoleTitle: String,
    val radarConsoleSubtitle: String,
    val radarModes: List<String>,
    val statusActive: String,
    val statusStandby: String,
    val radarDishTelemetry: String,
    val leaveRadarConsole: String,
    // Ballistic Missile Command Room Multi-Screen Displays
    val missileConsoleTitle: String,
    val missileConsoleSubtitle: String,
    val tabMainStatus: String,
    val tabBaseMap: String,
    val tabUnitStatus: String,
    val tabCommsBrief: String,
    val mainStatusHeader: String,
    val roomActivityLabel: String,
    val roomActivityValue: String,
    val equipConditionLabel: String,
    val simStatusLabel: String,
    val weatherEnvHeader: String,
    val envTempLabel: String,
    val envWindLabel: String,
    val envVisLabel: String,
    val envClearValue: String,
    val envPowerGridLabel: String,
    val envNominalValue: String,
    val equipPanelPower: String,
    val equipPanelCooling: String,
    val equipPanelTelemetry: String,
    val equipPanelComms: String,
    val baseMapTitle: String,
    val baseMapLegend: String,
    val unitStatusTitle: String,
    val unitGateSecurity: String,
    val unitPerimeterPatrol: String,
    val unitAirDefense: String,
    val unitMotorPool: String,
    val unitStrategicCmd: String,
    val unitReadyTag: String,
    val unitActiveTag: String,
    val unitServicingTag: String,
    val maintNoticeHeader: String,
    val maintNotice1: String,
    val maintNotice2: String,
    val commsHeader: String,
    val commsChannel1: String,
    val commsChannel2: String,
    val commsChannel3: String,
    val commsEncryptedTag: String,
    val commsSyncedTag: String,
    val missionBriefHeader: String,
    val missionBriefBody: String,
    // Cinematic Launch Visual Sequence
    val launchStepIdle: String,
    val launchStepArmed: String,
    val launchStepCountdown: String,
    val launchStepComplete: String,
    val launchHintNote: String,
    val btnArmSim: String,
    val btnInitiateVisual: String,
    val btnAbort: String,
    val btnCancelCountdown: String,
    val btnLeaveConsole: String,
    val cinematicBannerApproach: String,
    val cinematicBannerPresent: String,
    val cinematicBannerSeparate: String,
    val cinematicBannerAscent: String,
    val cinematicBannerReturn: String,
    val altitudePrefix: String,
    val metersUnit: String,
    val elevationPrefix: String,
    // Maintenance Overlay
    val maintBayFallback: String,
    val maintBaySubtitle: String,
    val maintOverall: String,
    val maintChassis: String,
    val maintDrivetrain: String,
    val maintElectronics: String,
    val maintServicingInProgress: String,
    val maintUnitReady: String,
    val maintRepairing: String,
    val maintStartBtn: String,
    val maintLeaveBtn: String,
    // Content Descriptions
    val cdClose: String,
    val cdHudToggle: String,
    val cdSectors: String,
    val cdSettings: String,
    val cdCameraToggle: String,
    val cdAudioToggle: String,
    val cdResetView: String,
    val cdInteract: String,
    val cdJump: String,
    val cdCrouch: String,
    val cdSit: String,
    val cdWeaponToggle: String,
    val cdSprint: String,
    val cdFire: String,
    val cdAim: String,
    val cdReload: String,
    val cdSteerLeft: String,
    val cdSteerRight: String,
    val cdVehicleLights: String,
    val cdExitVehicle: String,
    // Phase 05: Cockpit View, Turn Signals & Reactive Dashboard
    val camCockpit: String,
    val camVehicleTps: String,
    val cockpitModeHint: String,
    val signalLeftShort: String,
    val signalRightShort: String,
    val dashRpm: String,
    val dashFuel: String,
    val dashTemp: String,
    val dashBatt: String,
    val dashCond: String,
    val dashBrakeTag: String,
    val dashLowFuelTag: String,
    val dashServiceTag: String,
    val cdSwitchVehicleCam: String,
    val cdLeftTurnSignal: String,
    val cdRightTurnSignal: String,
    // Phase 05: Nightly Military Base Routine HUD
    val nightPhaseAssembly: String,
    val nightPhaseHandover: String,
    val nightPhaseToBarracks: String,
    val nightPhaseOvernight: String,
    val nightPhaseWakeup: String,
    val nightStoredLabel: String,
    val nightSleepingLabel: String,
    val nightGuardsLabel: String,
    val nightRoutineHeader: String,
    // Phase 05: Upgraded 6-Tab Command Room Displays
    val tabOverviewAlerts: String,
    val tabMapWeather: String,
    val tabUnitsPersonnel: String,
    val tabFleetMaint: String,
    val tabCommsDiag: String,
    val tabScheduleBrief: String,
    val alertsHeader: String,
    val alertNightActive: String,
    val alertPadReady: String,
    val alertPerimeterClear: String,
    val alertPowerStable: String,
    val personnelHeader: String,
    val personnelOnDutyLabel: String,
    val personnelTrainingLabel: String,
    val personnelBarracksLabel: String,
    val personnelArmoryLabel: String,
    val fleetStatusHeader: String,
    val fleetColVehicle: String,
    val fleetColFuel: String,
    val fleetColCond: String,
    val fleetColStatus: String,
    val fleetStateDriven: String,
    val fleetStateParked: String,
    val fleetLightsTag: String,
    val maintReportsHeader: String,
    val maintNotice3: String,
    val diagnosticsHeader: String,
    val diagHydraulics: String,
    val diagOptics: String,
    val diagTelemetryBus: String,
    val diagRadarSync: String,
    val scheduleHeader: String,
    val schedSlot1: String,
    val schedSlot2: String,
    val schedSlot3: String,
    val schedSlot4: String,
    val schedSlot5: String
) {
    fun sectorName(sectorId: String): String = when (language) {
        AppLanguage.ENGLISH -> when (sectorId) {
            "main_entrance" -> "Main Entrance Checkpoint"
            "parade_ground" -> "Central Parade Ground"
            "admin_hq" -> "Main Administration HQ"
            "barracks" -> "Soldiers' Barracks"
            "vehicle_garage" -> "Vehicle Garage & Motor Pool"
            "air_defense" -> "Air Defense Unit Zone"
            "missile_unit" -> "Ballistic Missile Unit Zone"
            "training_area" -> "Military Training Area"
            "support_facilities" -> "Medical, Canteen & Support"
            "perimeter" -> "Perimeter Security Road"
            else -> "Base Operations Zone"
        }
        AppLanguage.ARABIC -> when (sectorId) {
            "main_entrance" -> "بوابة المدخل الرئيسي ونقطة التفتيش"
            "parade_ground" -> "ساحة العرض العسكري المركزية"
            "admin_hq" -> "مجمع الإدارة والقيادة الرئيسي"
            "barracks" -> "ثكنات وسكن الجنود"
            "vehicle_garage" -> "مرآب المركبات وورشة الصيانة"
            "air_defense" -> "قطاع وحدة الدفاع الجوي"
            "missile_unit" -> "قطاع وحدة الصواريخ الباليستية"
            "training_area" -> "منطقة التدريب العسكري"
            "support_facilities" -> "المرافق الطبية والمطعم والدعم"
            "perimeter" -> "طريق الدوريات والمحيط الأمني"
            else -> "منطقة عمليات القاعدة"
        }
    }

    fun sectorShortName(sectorId: String): String = when (language) {
        AppLanguage.ENGLISH -> when (sectorId) {
            "main_entrance" -> "GATE"
            "parade_ground" -> "PARADE"
            "admin_hq" -> "HQ"
            "barracks" -> "BARRACKS"
            "vehicle_garage" -> "MOTOR POOL"
            "air_defense" -> "AIR DEF"
            "missile_unit" -> "STRAT CMD"
            "training_area" -> "TRAINING"
            "support_facilities" -> "SUPPORT"
            else -> "PERIMETER"
        }
        AppLanguage.ARABIC -> when (sectorId) {
            "main_entrance" -> "البوابة"
            "parade_ground" -> "العرض"
            "admin_hq" -> "القيادة"
            "barracks" -> "الثكنات"
            "vehicle_garage" -> "المرآب"
            "air_defense" -> "الدفاع الجوي"
            "missile_unit" -> "الصواريخ"
            "training_area" -> "التدريب"
            "support_facilities" -> "الدعم"
            else -> "المحيط"
        }
    }

    fun translateQuality(q: GraphicsQuality): String = when (language) {
        AppLanguage.ENGLISH -> q.label
        AppLanguage.ARABIC -> when (q) {
            GraphicsQuality.LOW -> "أداء"
            GraphicsQuality.MEDIUM -> "متوازن"
            GraphicsQuality.HIGH -> "فائق"
        }
    }

    fun translateTimeOfDay(tod: TimeOfDay): String = when (language) {
        AppLanguage.ENGLISH -> tod.label
        AppLanguage.ARABIC -> when (tod) {
            TimeOfDay.MORNING -> "الصباح"
            TimeOfDay.MIDDAY -> "الظهيرة"
            TimeOfDay.GOLDEN_HOUR -> "الغروب الذهبي"
            TimeOfDay.DUSK_OPS -> "عمليات الليل"
        }
    }

    fun translateNightPhase(phase: NightRoutinePhase): String = when (phase) {
        NightRoutinePhase.DAYTIME -> if (language == AppLanguage.ARABIC) "الخدمة النهارية" else "DAYTIME OPERATIONS"
        NightRoutinePhase.STAGE_A_ASSEMBLY -> nightPhaseAssembly
        NightRoutinePhase.STAGE_B_WEAPON_HANDOVER -> nightPhaseHandover
        NightRoutinePhase.STAGE_C_TO_BARRACKS -> nightPhaseToBarracks
        NightRoutinePhase.STAGE_D_OVERNIGHT -> nightPhaseOvernight
        NightRoutinePhase.WAKE_TO_DAYTIME -> nightPhaseWakeup
    }

    fun translateAnimState(state: PlayerAnimState): String = when (language) {
        AppLanguage.ENGLISH -> state.displayLabel
        AppLanguage.ARABIC -> when (state) {
            PlayerAnimState.IDLE -> "ثابت"
            PlayerAnimState.TURN_IN_PLACE -> "استدارة"
            PlayerAnimState.WALK -> "مشي"
            PlayerAnimState.RUN -> "جري"
            PlayerAnimState.SPRINT -> "ركض سريع"
            PlayerAnimState.JUMP -> "قفز"
            PlayerAnimState.LANDING -> "هبوط"
            PlayerAnimState.CROUCH_IDLE -> "انحناء"
            PlayerAnimState.CROUCH_WALK -> "مشي منحني"
            PlayerAnimState.SIT -> "جلوس"
            PlayerAnimState.STAND_UP -> "نهوض"
            PlayerAnimState.AIMING -> "تصويب"
            PlayerAnimState.RELOADING -> "إعادة تلقيم"
            PlayerAnimState.INTERACT_DOOR -> "تفاعل"
            PlayerAnimState.VEHICLE_TRANSITION -> "صعود المركبة"
            PlayerAnimState.DRIVING -> "قيادة"
            PlayerAnimState.OPERATING_CONSOLE -> "تشغيل اللوحة"
            PlayerAnimState.MAINTENANCE_INSPECT -> "فحص وصيانة"
        }
    }

    fun translateLaunchPhase(phase: LaunchSimPhase): String = when (language) {
        AppLanguage.ENGLISH -> phase.label
        AppLanguage.ARABIC -> when (phase) {
            LaunchSimPhase.IDLE -> "استعداد"
            LaunchSimPhase.ARMED -> "جاهز للعرض"
            LaunchSimPhase.COUNTDOWN -> "العد التنازلي"
            LaunchSimPhase.CAMERA_APPROACH -> "توجيه الكاميرا"
            LaunchSimPhase.VEHICLE_PRESENT -> "تهيئة العربة"
            LaunchSimPhase.SEPARATE_PAUSE -> "انفصال استعراضي"
            LaunchSimPhase.ASCENT -> "صعود مرئي"
            LaunchSimPhase.RETURN -> "عودة الكاميرا"
            LaunchSimPhase.COMPLETE -> "اكتمل العرض"
        }
    }

    fun translateBuildingName(raw: String): String {
        if (language == AppLanguage.ENGLISH) return raw
        return when {
            raw.contains("ADMIN", true) || raw.contains("HQ", true) -> "مبنى القيادة والإدارة"
            raw.contains("BARRACKS 01", true) -> "ثكنة الجنود ٠١"
            raw.contains("BARRACKS 02", true) -> "ثكنة الجنود ٠٢"
            raw.contains("BARRACKS 03", true) -> "ثكنة الجنود ٠٣"
            raw.contains("BARRACKS 04", true) -> "ثكنة الجنود ٠٤"
            raw.contains("BARRACKS", true) -> "ثكنة الجنود"
            raw.contains("RADAR", true) -> "غرفة عمليات الرادار"
            raw.contains("MISSILE", true) -> "غرفة قيادة الصواريخ"
            raw.contains("WORKSHOP", true) || raw.contains("MAINT", true) -> "ورشة الصيانة الميدانية"
            raw.contains("TRAINING", true) -> "قاعة التدريب العسكري"
            raw.contains("MEDICAL", true) -> "العيادة الطبية العسكرية"
            raw.contains("CANTEEN", true) -> "مطعم القاعدة"
            else -> raw
        }
    }

    fun translateVehicleName(raw: String?): String {
        if (raw == null) return defaultVehicleName
        if (language == AppLanguage.ENGLISH) return raw
        return when {
            raw.contains("M-600", true) -> "شاحنة نقل الجنود M-600"
            raw.contains("V-44", true) -> "مركبة دورية تكتيكية V-44"
            raw.contains("APC-8", true) -> "ناقلة جند مدرعة APC-8"
            raw.contains("MV-20", true) -> "شاحنة الصيانة والإنقاذ MV-20"
            raw.contains("HT-10", true) -> "ناقلة الإمداد الثقيلة HT-10"
            raw.contains("SV-9", true) -> "مركبة الاتصالات والدعم SV-9"
            else -> raw
        }
    }

    fun translateStationLabel(raw: String?): String {
        if (raw == null) return missileConsoleTitle
        if (language == AppLanguage.ENGLISH) return raw
        return when {
            raw.contains("RADAR", true) -> "لوحة تحكم الرادار والمراقبة"
            raw.contains("COMMAND CONSOLE", true) || raw.contains("LAUNCH", true) -> "لوحة قيادة الصواريخ"
            raw.contains("BAY 01", true) -> "منصة الصيانة ٠١ · M-600"
            raw.contains("BAY 02", true) -> "منصة الصيانة ٠٢ · دورية 4x4"
            raw.contains("WORKSHOP", true) || raw.contains("DIAG", true) -> "محطة فحص الورشة الفنية"
            else -> raw
        }
    }

    fun translateInteractionPrompt(prompt: InteractionPrompt): String {
        if (language == AppLanguage.ENGLISH) return prompt.label
        val targetPart = prompt.label.substringAfter("· ", prompt.label)
        return when (prompt.type) {
            InteractionType.DOOR -> {
                val verb = if (prompt.isDoorOpen) "إغلاق" else "فتح"
                "$verb · ${translateBuildingName(targetPart)}"
            }
            InteractionType.VEHICLE_ENTER -> "قيادة · ${translateVehicleName(targetPart)}"
            InteractionType.RADAR_CONSOLE -> "تشغيل · ${translateStationLabel(targetPart)}"
            InteractionType.MISSILE_CONSOLE -> "تشغيل · ${translateStationLabel(targetPart)}"
            InteractionType.MAINTENANCE_BAY -> "فحص وصيانة · ${translateStationLabel(targetPart)}"
            InteractionType.NPC_GREET -> "تحية عسكرية · ${translateNpcName(targetPart)}"
        }
    }

    fun translateNpcName(raw: String): String {
        if (language == AppLanguage.ENGLISH) return raw
        return when {
            raw.contains("Vance", true) -> "الرقيب أول فانس"
            raw.contains("Mercer", true) && raw.contains("Col", true) -> "العقيد ميرسر"
            raw.contains("Mercer", true) -> "الجندي ميرسر"
            raw.contains("Dalton", true) -> "العريف دالتون"
            raw.contains("Nolan", true) -> "العريف نولان"
            raw.contains("Brooks", true) -> "الجندي بروكس"
            raw.contains("Reyes", true) -> "المدرب رييس"
            raw.contains("Kovacs", true) -> "الرقيب كوفاكس"
            raw.contains("Hale", true) -> "الرقيب هيل"
            raw.contains("Chen", true) -> "النقيب تشن"
            raw.contains("Okafor", true) -> "الملازم أوكافور"
            raw.contains("Sterling", true) -> "الرائد ستيرلينغ"
            raw.contains("Harper", true) -> "الملازم هاربر"
            raw.contains("Kowalski", true) -> "الرقيب كوالسكي"
            raw.contains("Hassan", true) -> "الفني حسان"
            raw.contains("Patel", true) -> "الرقيب باتيل"
            raw.contains("Alvarez", true) -> "الفني ألفاريز"
            raw.contains("Farah", true) -> "المحلل فرح"
            raw.contains("Kareem", true) -> "المنسق كريم"
            else -> "أحد أفراد القاعدة"
        }
    }

    fun translateSaluteBanner(raw: String): String {
        if (language == AppLanguage.ENGLISH) return raw
        return when {
            raw.contains("Checkpoint secure", true) -> "قائد البوابة: نقطة التفتيش آمنة تماماً، أهلاً بك سيدي!"
            raw.contains("Clear to proceed", true) -> "حارس البوابة: الطريق سالك للمرور، سيدي."
            raw.contains("Main gate all clear", true) -> "حارس المدخل: البوابة الرئيسية آمنة بالكامل، سيدي."
            raw.contains("Perimeter nominal", true) -> "حارس التفتيش: المحيط الأمني مستقر، سيدي."
            raw.contains("Reporting all clear", true) -> "حارس التفتيش: جميع القطاعات آمنة، سيدي."
            raw.contains("physical conditioning", true) -> "مدرب اللياقة: تدريبات المجموعة الأولى قيد التنفيذ، سيدي!"
            raw.contains("drill formation", true) -> "قائد التشكيل: الفصيل جاهز للاستعراض والتفتيش، سيدي!"
            raw.contains("Range lanes safe", true) -> "مشرف الميدان: مسارات التدريب آمنة وتحت الإشراف، سيدي!"
            raw.contains("Parade square", true) -> "دورية الساحة: ساحة العرض المركزية آمنة تماماً، سيدي."
            raw.contains("Command HQ lobby", true) -> "حارس القيادة: بهو مبنى القيادة مفتوح، سيدي."
            raw.contains("Good day", true) -> "جندي الثكنات: طاب يومك يا سيدي!"
            raw.contains("Barracks sector quiet", true) -> "دورية الثكنات: قطاع السكن هادئ ومستقر، سيدي."
            raw.contains("Fleet maintenance", true) -> "مسؤول المرآب: صيانة الأسطول تسير وفق الجدول، سيدي."
            raw.contains("Maintenance bay ready", true) -> "فني الورشة: منصة الصيانة جاهزة للعمل، سيدي."
            raw.contains("Air defense radar", true) -> "وحدة الدفاع الجوي: منظومة الرادار تعمل بكفاءة، سيدي."
            raw.contains("Sector G systems", true) -> "فني القطاع: جميع أنظمة الدفاع الجوي في الحالة الخضراء."
            raw.contains("Strategic zone perimeter", true) -> "وحدة الصواريخ: محيط القطاع الاستراتيجي مؤمّن بالكامل، سيدي."
            raw.contains("High-bay hangars", true) -> "حارس الحظائر: حظائر المركبات الثقيلة مؤمّنة، سيدي."
            raw.contains("Medical clinic", true) -> "الطاقم الطبي: العيادة الطبية في حالة استعداد دائم، سيدي."
            raw.contains("Mess hall open", true) -> "مشرف المطعم: قاعة الطعام مفتوحة للأفراد، سيدي."
            raw.contains("Radar array tracking", true) -> "النقيب تشن: مصفوفة الرادار ترصد جميع القطاعات بوضوح، سيدي."
            raw.contains("Server racks", true) -> "الفني ألفاريز: الخوادم وروابط البيانات تعمل بشكل طبيعي، سيدي."
            raw.contains("Command console ready", true) -> "العقيد ميرسر: لوحة القيادة جاهزة لتشغيل العرض المرئي، سيدي."
            raw.contains("control-room consoles", true) -> "الملازم أوكافور: جميع شاشات غرفة القيادة تعمل بحالة ممتازة، سيدي."
            raw.contains("Wall displays", true) -> "المحلل فرح: شاشات المراقبة الرئيسية والجانبية محدثة بالكامل، سيدي."
            raw.contains("Coordinating telemetry", true) -> "المنسق كريم: تم تنسيق تقارير المحطات مع قائد الغرفة، سيدي."
            raw.contains("Bay 01", true) -> "رئيس الميكانيكيين: صيانة شاحنة النقل في المنصة ٠١ مستمرة."
            raw.contains("Bay 02", true) -> "فني الصيانة: فحص مركبة الدورية في المنصة ٠٢ قيد التنفيذ."
            raw.contains("diagnostic toolkit", true) -> "فني القطع: جاري تسليم حقيبة الفحص إلى المنصة ٠١، سيدي."
            raw.contains("Drivable fleet", true) -> "مفتش الأسطول: المركبات العسكرية جاهزة للقيادة، سيدي."
            raw.contains("daily schedule", true) -> "ضابط المناوبة: جميع قطاعات القاعدة تعمل وفق الجدول اليومي، سيدي."
            raw.contains("Supply and barracks", true) -> "ضابط الإمداد: اكتملت جولات التموين والثكنات، سيدي."
            raw.contains("Good afternoon", true) -> "العريف فلين: تحية طيبة يا سيدي!"
            raw.contains("next shift", true) -> "الجندي كيم: جاهز للمناوبة القادمة، سيدي!"
            raw.contains("Transferring field kit", true) -> "عداء الإمداد: نقل المعدات الميدانية إلى المرآب، سيدي."
            raw.contains("relay pack", true) -> "فني الاتصالات: توصيل وحدة الاتصال إلى غرفة الرادار، سيدي."
            else -> "تحية عسكرية: جميع الأنظمة في حالة استعداد، سيدي."
        }
    }

    companion object {
        val ENGLISH = LocalizedStrings(
            language = AppLanguage.ENGLISH,
            baseDesignation = "BASE COMMAND 3D",
            fpsUnit = "FPS",
            interiorPrefix = "INTERIOR",
            headingPrefix = "HDG",
            positionPrefix = "POS",
            eastAbbr = "E",
            northAbbr = "N",
            cardinals = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW"),
            btnSectors = "SECTORS",
            btnSettings = "SETTINGS",
            camTps = "TPS",
            camAerial = "AERIAL",
            aerialModeLabel = "AERIAL RECON",
            hintControls = "LEFT STICK: MOVE  •  RIGHT DRAG: LOOK  •  TAP PILL TO INTERACT",
            minimapNorth = "N",
            minimapLabel = "MAP",
            panelSectorsTitle = "BASE SECTORS",
            sectorJumpSubtitle = "JUMP TPS",
            panelSettingsTitle = "SETTINGS & GRAPHICS",
            labelLanguage = "LANGUAGE / اللغة",
            labelQualityPreset = "QUALITY PRESET",
            labelTimeOfDay = "LIGHTING & TIME",
            labelRenderStats = "SIMULATION TELEMETRY",
            statFps = "Frame Rate",
            statPersonnel = "Personnel (Vis / Active)",
            statVehicles = "Drivable Vehicles",
            statBuildings = "Enterable Buildings",
            statAnimState = "Player Anim State",
            statDrawCalls = "Draw Calls",
            statTriangles = "Visible Triangles",
            statCulled = "Culled Sectors",
            statShadowMap = "Shadow Map",
            statLodRange = "LOD Detail Range",
            shadowOff = "Off",
            shadowHard = "Hard",
            btnEquip = "EQUIP",
            btnStow = "STOW",
            btnSit = "SIT",
            btnStand = "STAND",
            btnCrouch = "CROUCH",
            btnRun = "RUN",
            btnWalk = "WALK",
            btnJump = "JUMP",
            btnFire = "FIRE",
            btnAim = "AIM",
            btnReloadShort = "RLD",
            ammoPrefix = "AMMO",
            reloadingStatus = "RELOADING...",
            defaultVehicleName = "MILITARY VEHICLE",
            drivingModeHint = "DRIVING MODE  •  DRAG SCREEN TO ORBIT CAMERA",
            speedUnitKmh = "KM/H",
            steerLeft = "LEFT",
            steerRight = "RIGHT",
            lightsOn = "LIGHTS ON",
            lightsOff = "LIGHTS",
            exitVehicle = "EXIT VEHICLE",
            pedalRevLabel = "REV",
            pedalBrakeLabel = "BRAKE",
            pedalStopShort = "STOP",
            pedalAccelLabel = "ACCEL",
            pedalGasShort = "GAS",
            radarConsoleTitle = "RADAR CONTROL CONSOLE",
            radarConsoleSubtitle = "FICTIONAL BASE MONITORING CONSOLE",
            radarModes = listOf("AIRSPACE SWEEP", "PERIMETER GRID", "WEATHER BAND"),
            statusActive = "ACTIVE",
            statusStandby = "STANDBY",
            radarDishTelemetry = "SECTOR G DISH: ROTATING 20°/S  •  4 SIM TRACKS NOMINAL",
            leaveRadarConsole = "LEAVE RADAR CONSOLE",
            missileConsoleTitle = "BALLISTIC MISSILE COMMAND CENTER",
            missileConsoleSubtitle = "FICTIONAL BASE COMMAND & VISUAL DISPLAY SYSTEM · PAD 01",
            tabMainStatus = "MAIN STATUS",
            tabBaseMap = "BASE MAP",
            tabUnitStatus = "UNIT STATUS",
            tabCommsBrief = "COMMS & BRIEF",
            mainStatusHeader = "COMMAND ROOM OPERATIONAL OVERVIEW",
            roomActivityLabel = "ROOM ACTIVITY",
            roomActivityValue = "7 PERSONNEL ON DUTY",
            equipConditionLabel = "EQUIPMENT HEALTH",
            simStatusLabel = "SIM STATUS",
            weatherEnvHeader = "BASE ENVIRONMENTAL CONDITIONS",
            envTempLabel = "AMBIENT TEMP",
            envWindLabel = "DESERT WIND",
            envVisLabel = "VISIBILITY",
            envClearValue = "CLEAR 14 KM",
            envPowerGridLabel = "POWER GRID",
            envNominalValue = "NOMINAL 99%",
            equipPanelPower = "AUX POWER BUS",
            equipPanelCooling = "CONSOLE COOLING",
            equipPanelTelemetry = "DISPLAY ARRAY",
            equipPanelComms = "BASE RELAY LINK",
            baseMapTitle = "LIVE BASE SECTOR OVERVIEW (FICTIONAL)",
            baseMapLegend = "GREEN: NOMINAL  •  AMBER: ACTIVE PATROL  •  ORANGE: PAD 01 SHOWCASE",
            unitStatusTitle = "GARRISON UNIT AVAILABILITY & MAINTENANCE",
            unitGateSecurity = "Main Gate Security Unit",
            unitPerimeterPatrol = "Perimeter & Watchtower Patrols",
            unitAirDefense = "Sector G Radar & Air Defense",
            unitMotorPool = "Motor Pool & Maintenance Bays",
            unitStrategicCmd = "Sector H Command & Display Pad",
            unitReadyTag = "READY 100%",
            unitActiveTag = "ON PATROL",
            unitServicingTag = "SERVICING",
            maintNoticeHeader = "SCHEDULED MAINTENANCE NOTIFICATIONS",
            maintNotice1 = "• Motor Pool Bay 01: Routine oil & chassis check active",
            maintNotice2 = "• Sector H Display Carrier: Hydraulic lift test passed",
            commsHeader = "COMMAND COMMUNICATIONS & SIGNAL MONITOR",
            commsChannel1 = "CH-01  BASE COMMAND NET",
            commsChannel2 = "CH-02  GATE & PERIMETER",
            commsChannel3 = "CH-03  MOTOR POOL & RADAR",
            commsEncryptedTag = "LINK OK",
            commsSyncedTag = "SYNCED",
            missionBriefHeader = "FICTIONAL SIMULATION BRIEFING",
            missionBriefBody = "Welcome to Sector H Command Room. Monitor base status panels, review garrison readiness, or run the stylized cinematic Pad 01 carrier elevation & visual missile ascent sequence.",
            launchStepIdle = "Step 1: Arm fictional cinematic demonstration.",
            launchStepArmed = "Step 2: Confirm to begin 5s countdown & carrier showcase.",
            launchStepCountdown = "Staging external carrier camera — sequence starting...",
            launchStepComplete = "Cinematic visual demonstration completed cleanly.",
            launchHintNote = "Stylized visual showcase: carrier elevates, missile separates & ascends, then camera returns.",
            btnArmSim = "ARM DEMO",
            btnInitiateVisual = "START VISUAL SHOWCASE",
            btnAbort = "ABORT",
            btnCancelCountdown = "CANCEL COUNTDOWN",
            btnLeaveConsole = "LEAVE CONSOLE",
            cinematicBannerApproach = "CINEMATIC VIEW · PAD 01 CARRIER",
            cinematicBannerPresent = "CARRIER ELEVATION · VISUAL PRESENTATION",
            cinematicBannerSeparate = "SEPARATION HOLD · VISUAL SEQUENCE",
            cinematicBannerAscent = "PROPULSION ASCENT · VISUAL DEMO",
            cinematicBannerReturn = "RETURNING TO COMMAND CENTER",
            altitudePrefix = "ALT",
            metersUnit = "M",
            elevationPrefix = "ELEV",
            maintBayFallback = "MAINTENANCE BAY",
            maintBaySubtitle = "MOTOR POOL FIELD DIAGNOSTICS & SERVICING",
            maintOverall = "OVERALL READINESS",
            maintChassis = "CHASSIS & SUSPENSION",
            maintDrivetrain = "DRIVETRAIN & FLUIDS",
            maintElectronics = "ELECTRONICS & LIGHTS",
            maintServicingInProgress = "SERVICING IN PROGRESS...",
            maintUnitReady = "UNIT 100% READY",
            maintRepairing = "REPAIRING...",
            maintStartBtn = "START MAINTENANCE",
            maintLeaveBtn = "LEAVE BAY",
            cdClose = "Close panel",
            cdHudToggle = "Toggle HUD",
            cdSectors = "Open sectors panel",
            cdSettings = "Open settings panel",
            cdCameraToggle = "Toggle camera mode",
            cdAudioToggle = "Toggle audio mute",
            cdResetView = "Reset camera",
            cdInteract = "Interact",
            cdJump = "Jump",
            cdCrouch = "Toggle crouch",
            cdSit = "Toggle sit",
            cdWeaponToggle = "Equip or stow weapon",
            cdSprint = "Toggle sprint",
            cdFire = "Fire weapon",
            cdAim = "Toggle aim",
            cdReload = "Reload weapon",
            cdSteerLeft = "Steer left",
            cdSteerRight = "Steer right",
            cdVehicleLights = "Toggle headlights",
            cdExitVehicle = "Exit vehicle",
            camCockpit = "COCKPIT",
            camVehicleTps = "3RD PERSON",
            cockpitModeHint = "COCKPIT VIEW  •  DRAG TO GLANCE LEFT / RIGHT",
            signalLeftShort = "L",
            signalRightShort = "R",
            dashRpm = "RPM",
            dashFuel = "FUEL",
            dashTemp = "TEMP",
            dashBatt = "BATT",
            dashCond = "COND",
            dashBrakeTag = "BRK",
            dashLowFuelTag = "LOW FUEL",
            dashServiceTag = "SERVICE",
            cdSwitchVehicleCam = "Switch between cockpit and third-person camera",
            cdLeftTurnSignal = "Toggle left turn signal",
            cdRightTurnSignal = "Toggle right turn signal",
            nightPhaseAssembly = "NIGHT ROUTINE · EVENING ASSEMBLY",
            nightPhaseHandover = "NIGHT ROUTINE · WEAPON HANDOVER",
            nightPhaseToBarracks = "NIGHT ROUTINE · RETURN TO BARRACKS",
            nightPhaseOvernight = "NIGHT WATCH · BARRACKS REST",
            nightPhaseWakeup = "MORNING REVEILLE · RETURNING TO POSTS",
            nightStoredLabel = "STORED",
            nightSleepingLabel = "RESTING",
            nightGuardsLabel = "ON WATCH",
            nightRoutineHeader = "BASE SCHEDULE STATUS",
            tabOverviewAlerts = "OVERVIEW",
            tabMapWeather = "MAP & ENV",
            tabUnitsPersonnel = "UNITS",
            tabFleetMaint = "FLEET",
            tabCommsDiag = "COMMS",
            tabScheduleBrief = "SCHEDULE",
            alertsHeader = "GENERAL SIMULATION ALERTS",
            alertNightActive = "• Night Routine Active: Guards on watch, troops at armory/barracks",
            alertPadReady = "• Pad 01 Main Cylindrical Carrier: Visual sequence ready",
            alertPerimeterClear = "• Perimeter Watchtowers & Main Gate: All clear",
            alertPowerStable = "• Base Auxiliary Generators & Floodlights: Nominal",
            personnelHeader = "PERSONNEL & BARRACKS STATUS",
            personnelOnDutyLabel = "SECURITY & COMMAND WATCH",
            personnelTrainingLabel = "FIELD & DRILL GROUPS",
            personnelBarracksLabel = "BARRACKS BEDS OCCUPIED",
            personnelArmoryLabel = "WEAPONS STORED IN ARMORY",
            fleetStatusHeader = "LIVE MOTOR POOL FLEET TELEMETRY",
            fleetColVehicle = "VEHICLE",
            fleetColFuel = "FUEL",
            fleetColCond = "COND",
            fleetColStatus = "STATE",
            fleetStateDriven = "ACTIVE",
            fleetStateParked = "PARKED",
            fleetLightsTag = "LIGHTS",
            maintReportsHeader = "MAINTENANCE & INSPECTION REPORTS",
            maintNotice3 = "• Barracks Armory Counter: Nightly check-in racks verified",
            diagnosticsHeader = "COMMAND SYSTEM DIAGNOSTICS",
            diagHydraulics = "CARRIER HYDRAULIC LIFT",
            diagOptics = "EXTERIOR CAMERA TRACKING",
            diagTelemetryBus = "FICTIONAL TELEMETRY BUS",
            diagRadarSync = "SECTOR G RADAR LINK",
            scheduleHeader = "DAILY BASE TRAINING SCHEDULE",
            schedSlot1 = "06:30  Reveille & Morning Roll Call (Parade Ground)",
            schedSlot2 = "08:00  Physical Conditioning & Drill Formations",
            schedSlot3 = "11:00  Motor Pool Inspection & Radar Sweep Drill",
            schedSlot4 = "15:00  Tactical Range Safety & Sector H Briefing",
            schedSlot5 = "20:15  Evening Assembly, Armory Handover & Barracks Rest"
        )

        val ARABIC = LocalizedStrings(
            language = AppLanguage.ARABIC,
            baseDesignation = "قيادة القاعدة ثلاثية الأبعاد",
            fpsUnit = "إطار/ث",
            interiorPrefix = "داخل المبنى",
            headingPrefix = "الاتجاه",
            positionPrefix = "الموقع",
            eastAbbr = "شرق",
            northAbbr = "شمال",
            cardinals = listOf("ش", "ش.شر", "شر", "ج.شر", "ج", "ج.غ", "غ", "ش.غ"),
            btnSectors = "القطاعات",
            btnSettings = "الإعدادات",
            camTps = "شخص ثالث",
            camAerial = "استطلاع جوي",
            aerialModeLabel = "استطلاع جوي",
            hintControls = "العصا اليسرى: الحركة  •  السحب يميناً: الكاميرا  •  اضغط للتفاعل",
            minimapNorth = "ش",
            minimapLabel = "الخريطة",
            panelSectorsTitle = "قطاعات القاعدة",
            sectorJumpSubtitle = "انتقال سريع",
            panelSettingsTitle = "الإعدادات والرسومات",
            labelLanguage = "اللغة / LANGUAGE",
            labelQualityPreset = "جودة الرسومات",
            labelTimeOfDay = "الإضاءة والوقت",
            labelRenderStats = "إحصائيات المحاكاة",
            statFps = "معدل الإطارات",
            statPersonnel = "الأفراد (مرئي / نشط)",
            statVehicles = "المركبات القابلة للقيادة",
            statBuildings = "المباني القابلة للدخول",
            statAnimState = "حالة حركة اللاعب",
            statDrawCalls = "عمليات الرسم",
            statTriangles = "المثلثات المرئية",
            statCulled = "القطاعات المخفية",
            statShadowMap = "خريطة الظلال",
            statLodRange = "مدى التفاصيل",
            shadowOff = "متوقف",
            shadowHard = "حاد",
            btnEquip = "تجهيز",
            btnStow = "حفظ",
            btnSit = "جلوس",
            btnStand = "وقوف",
            btnCrouch = "انحناء",
            btnRun = "ركض",
            btnWalk = "مشي",
            btnJump = "قفز",
            btnFire = "إطلاق",
            btnAim = "تصويب",
            btnReloadShort = "تلقيم",
            ammoPrefix = "الذخيرة",
            reloadingStatus = "إعادة تلقيم...",
            defaultVehicleName = "مركبة عسكرية",
            drivingModeHint = "وضع القيادة  •  اسحب الشاشة لتدوير الكاميرا",
            speedUnitKmh = "كم/س",
            steerLeft = "يسار",
            steerRight = "يمين",
            lightsOn = "الأنوار تعمل",
            lightsOff = "الأنوار",
            exitVehicle = "مغادرة المركبة",
            pedalRevLabel = "رجوع",
            pedalBrakeLabel = "فرامل",
            pedalStopShort = "توقف",
            pedalAccelLabel = "تسارع",
            pedalGasShort = "انطلاق",
            radarConsoleTitle = "لوحة تحكم الرادار والمراقبة",
            radarConsoleSubtitle = "منظومة مراقبة القاعدة الافتراضية",
            radarModes = listOf("مسح المجال الجوي", "شبكة المحيط الأمني", "نطاق الطقس"),
            statusActive = "نشط",
            statusStandby = "استعداد",
            radarDishTelemetry = "هوائي القطاع G: دوران ٢٠°/ث  •  ٤ مسارات محاكاة مستقرة",
            leaveRadarConsole = "مغادرة لوحة الرادار",
            missileConsoleTitle = "مركز قيادة الصواريخ الباليستية",
            missileConsoleSubtitle = "منظومة العرض والقيادة الافتراضية · المنصة ٠١",
            tabMainStatus = "الحالة الرئيسية",
            tabBaseMap = "خريطة القاعدة",
            tabUnitStatus = "حالة الوحدات",
            tabCommsBrief = "الاتصالات والإيجاز",
            mainStatusHeader = "نظرة عامة على عمليات غرفة القيادة",
            roomActivityLabel = "نشاط الغرفة",
            roomActivityValue = "٧ أفراد في الخدمة",
            equipConditionLabel = "جاهزية المعدات",
            simStatusLabel = "حالة العرض",
            weatherEnvHeader = "الظروف البيئية للقاعدة",
            envTempLabel = "درجة الحرارة",
            envWindLabel = "الرياح الصحراوية",
            envVisLabel = "مدى الرؤية",
            envClearValue = "صافية ١٤ كم",
            envPowerGridLabel = "شبكة الطاقة",
            envNominalValue = "مستقرة ٩٩٪",
            equipPanelPower = "وحدة الطاقة الاحتياطية",
            equipPanelCooling = "تبريد الأجهزة",
            equipPanelTelemetry = "مصفوفة الشاشات",
            equipPanelComms = "رابط اتصال القاعدة",
            baseMapTitle = "خريطة قطاعات القاعدة الحية (افتراضية)",
            baseMapLegend = "أخضر: مستقر  •  كهرماني: دورية نشطة  •  برتقالي: عرض المنصة ٠١",
            unitStatusTitle = "جاهزية وحدات الحامية وتنبيهات الصيانة",
            unitGateSecurity = "وحدة أمن البوابة الرئيسية",
            unitPerimeterPatrol = "دوريات المحيط وأبراج المراقبة",
            unitAirDefense = "رادار ودفاع القطاع G",
            unitMotorPool = "مرآب المركبات ومنصات الصيانة",
            unitStrategicCmd = "قيادة القطاع H ومنصة العرض",
            unitReadyTag = "جاهز ١٠٠٪",
            unitActiveTag = "في دورية",
            unitServicingTag = "قيد الصيانة",
            maintNoticeHeader = "إشعارات الصيانة المجدولة",
            maintNotice1 = "• منصة الصيانة ٠١: فحص دوري للمحرك والهيكل قيد التنفيذ",
            maintNotice2 = "• عربة العرض بالقطاع H: اجتياز فحص الرفع الهيدروليكي بنجاح",
            commsHeader = "مراقبة الاتصالات ومؤشر الإشارة",
            commsChannel1 = "قناة ٠١  شبكة قيادة القاعدة",
            commsChannel2 = "قناة ٠٢  البوابة والمحيط الأمني",
            commsChannel3 = "قناة ٠٣  المرآب وغرفة الرادار",
            commsEncryptedTag = "متصل",
            commsSyncedTag = "متزامن",
            missionBriefHeader = "إيجاز المحاكاة الافتراضية",
            missionBriefBody = "مرحباً بك في غرفة قيادة القطاع H. يمكنك متابعة شاشات حالة القاعدة وجاهزية الوحدات، أو تشغيل العرض السينمائي المرئي لرفع العربة وصعود النموذج الافتراضي من المنصة ٠١.",
            launchStepIdle = "الخطوة ١: تفعيل وضع العرض السينمائي الافتراضي.",
            launchStepArmed = "الخطوة ٢: تأكيد بدء العد التنازلي (٥ ثوانٍ) وعرض العربة.",
            launchStepCountdown = "تجهيز الكاميرا الخارجية للعربة — سيبدأ العرض حالاً...",
            launchStepComplete = "اكتمل العرض السينمائي المرئي بنجاح.",
            launchHintNote = "عرض بصري افتراضي: ترفع العربة المنصة، ينفصل النموذج ويصعد للأعلى ثم تعود الكاميرا.",
            btnArmSim = "تفعيل العرض",
            btnInitiateVisual = "بدء العرض السينمائي",
            btnAbort = "إلغاء",
            btnCancelCountdown = "إيقاف العد التنازلي",
            btnLeaveConsole = "مغادرة اللوحة",
            cinematicBannerApproach = "عرض سينمائي · عربة المنصة ٠١",
            cinematicBannerPresent = "رفع منصة العرض · تجهيز مرئي",
            cinematicBannerSeparate = "انفصال استعراضي · وقفة تمهيدية",
            cinematicBannerAscent = "صعود مرئي · عرض الدفع الافتراضي",
            cinematicBannerReturn = "العودة إلى مركز القيادة",
            altitudePrefix = "الارتفاع",
            metersUnit = "م",
            elevationPrefix = "زاوية الرفع",
            maintBayFallback = "منصة الصيانة",
            maintBaySubtitle = "الفحص الميداني وصيانة مركبات القاعدة",
            maintOverall = "الجاهزية العامة",
            maintChassis = "الهيكل ونظام التعليق",
            maintDrivetrain = "ناقل الحركة والسوائل",
            maintElectronics = "الإلكترونيات والأنوار",
            maintServicingInProgress = "جاري تنفيذ الصيانة...",
            maintUnitReady = "الوحدة جاهزة ١٠٠٪",
            maintRepairing = "جاري الإصلاح...",
            maintStartBtn = "بدء الصيانة",
            maintLeaveBtn = "مغادرة المنصة",
            cdClose = "إغلاق اللوحة",
            cdHudToggle = "إظهار أو إخفاء الواجهة",
            cdSectors = "فتح قائمة القطاعات",
            cdSettings = "فتح الإعدادات",
            cdCameraToggle = "تبديل وضع الكاميرا",
            cdAudioToggle = "كتم أو تشغيل الصوت",
            cdResetView = "إعادة ضبط الكاميرا",
            cdInteract = "تفاعل",
            cdJump = "قفز",
            cdCrouch = "انحناء",
            cdSit = "جلوس",
            cdWeaponToggle = "تجهيز أو حفظ السلاح",
            cdSprint = "تبديل الركض",
            cdFire = "إطلاق",
            cdAim = "تصويب",
            cdReload = "إعادة تلقيم",
            cdSteerLeft = "توجيه لليسار",
            cdSteerRight = "توجيه لليمين",
            cdVehicleLights = "تشغيل أو إطفاء الأنوار",
            cdExitVehicle = "مغادرة المركبة",
            camCockpit = "قمرة القيادة",
            camVehicleTps = "منظور خارجي",
            cockpitModeHint = "منظور قمرة القيادة  •  اسحب للنظر يميناً ويساراً",
            signalLeftShort = "يسار",
            signalRightShort = "يمين",
            dashRpm = "دورات",
            dashFuel = "وقود",
            dashTemp = "حرارة",
            dashBatt = "بطارية",
            dashCond = "الحالة",
            dashBrakeTag = "فرامل",
            dashLowFuelTag = "وقود منخفض",
            dashServiceTag = "صيانة",
            cdSwitchVehicleCam = "التبديل بين قمرة القيادة والمنظور الخارجي",
            cdLeftTurnSignal = "تشغيل أو إطفاء إشارة الانعطاف اليسرى",
            cdRightTurnSignal = "تشغيل أو إطفاء إشارة الانعطاف اليمنى",
            nightPhaseAssembly = "الروتين الليلي · الاصطفاف المسائي",
            nightPhaseHandover = "الروتين الليلي · تسليم الأسلحة للمستودع",
            nightPhaseToBarracks = "الروتين الليلي · العودة إلى الثكنات",
            nightPhaseOvernight = "المناوبة الليلية · راحة الجنود بالثكنات",
            nightPhaseWakeup = "إيقاظ الصباح · العودة إلى المواقع",
            nightStoredLabel = "مخزّن",
            nightSleepingLabel = "في الراحة",
            nightGuardsLabel = "في الحراسة",
            nightRoutineHeader = "حالة جدول القاعدة",
            tabOverviewAlerts = "نظرة عامة",
            tabMapWeather = "الخريطة والطقس",
            tabUnitsPersonnel = "الوحدات والأفراد",
            tabFleetMaint = "الأسطول والصيانة",
            tabCommsDiag = "الاتصالات والفحص",
            tabScheduleBrief = "الجدول والإيجاز",
            alertsHeader = "التنبيهات العامة للمحاكاة",
            alertNightActive = "• الروتين الليلي نشط: الحراس في مواقعهم والجنود بالثكنات",
            alertPadReady = "• عربة المنصة ٠١ الأسطوانية الرئيسية: جاهزة للعرض المرئي",
            alertPerimeterClear = "• أبراج المراقبة والبوابة الرئيسية: الوضع آمن تماماً",
            alertPowerStable = "• المولدات الاحتياطية وكشافات القاعدة: تعمل باستقرار",
            personnelHeader = "حالة الأفراد وسكن الثكنات",
            personnelOnDutyLabel = "مناوبة الأمن والقيادة",
            personnelTrainingLabel = "مجموعات التدريب الميداني",
            personnelBarracksLabel = "أسرّة الثكنات المشغولة",
            personnelArmoryLabel = "الأسلحة المحفوظة بالمستودع",
            fleetStatusHeader = "حالة أسطول المركبات الحية",
            fleetColVehicle = "المركبة",
            fleetColFuel = "الوقود",
            fleetColCond = "الحالة",
            fleetColStatus = "الوضع",
            fleetStateDriven = "قيد القيادة",
            fleetStateParked = "متوقفة",
            fleetLightsTag = "أنوار",
            maintReportsHeader = "تقارير الصيانة والفحص الدوري",
            maintNotice3 = "• مستودع أسلحة الثكنات: تم التحقق من حوامل التخزين الليلي",
            diagnosticsHeader = "فحص وتشخيص أنظمة القيادة",
            diagHydraulics = "الرفع الهيدروليكي للعربة",
            diagOptics = "تتبع الكاميرات الخارجية",
            diagTelemetryBus = "ناقل البيانات الافتراضي",
            diagRadarSync = "رابط رادار القطاع G",
            scheduleHeader = "جدول التدريب والعمليات اليومي",
            schedSlot1 = "٠٦:٣٠  الاستيقاظ والاصطفاف الصباحي (ساحة العرض)",
            schedSlot2 = "٠٨:٠٠  اللياقة البدنية وتشكيلات التدريب",
            schedSlot3 = "١١:٠٠  فحص مرآب المركبات وتدريب مسح الرادار",
            schedSlot4 = "١٥:٠٠  سلامة ميدان الرماية وإيجاز القطاع H",
            schedSlot5 = "٢٠:١٥  الاصطفاف المسائي، تسليم الأسلحة والراحة بالثكنات"
        )

        fun forLanguage(lang: AppLanguage): LocalizedStrings =
            if (lang == AppLanguage.ARABIC) ARABIC else ENGLISH
    }
}

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.ENGLISH }
val LocalAppStrings = staticCompositionLocalOf { LocalizedStrings.ENGLISH }
