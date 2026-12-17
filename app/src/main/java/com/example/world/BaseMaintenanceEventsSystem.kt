package com.example.world

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

enum class BreakdownEventType(
    val labelEn: String,
    val labelAr: String,
    val locationEn: String,
    val locationAr: String,
    val repairX: Float,
    val repairZ: Float,
    val repairDurationSec: Float
) {
    POWER_OUTAGE(
        "Main Power Outage", "انقطاع الكهرباء الرئيسي",
        "Power Substation (SEC-J)", "محطة الكهرباء الفرعية",
        86f, 94f, 14f
    ),
    LIGHTING_FAILURE(
        "Perimeter Lighting Failure", "عطل إنارة المحيط",
        "South Lighting Relay", "لوحة إنارة القطاع الجنوبي",
        24f, 54f, 10f
    ),
    WATER_INTERRUPTION(
        "Water Pressure Interruption", "انقطاع ضخ المياه",
        "Barracks Pump Station", "محطة ضخ مياه الثكنات",
        -52f, 22f, 12f
    ),
    VEHICLE_MALFUNCTION(
        "Fleet Vehicle Malfunction", "عطل فني في مركبة",
        "Motor Pool Bay 02", "ورشة المركبات رقم 02",
        72f, 16f, 13f
    ),
    AC_FAILURE(
        "HVAC / Air Conditioning Fault", "عطل نظام التكييف",
        "Admin HQ Utility Roof Unit", "وحدة التكييف بمقر القيادة",
        18f, -24f, 10f
    ),
    EQUIPMENT_MALFUNCTION(
        "Radar Console Calibration Fault", "عطل معايرة شاشة الرادار",
        "Air Defense Control Room", "غرفة تحكم الدفاع الجوي",
        -76f, -72f, 11f
    ),
    FACTORY_BREAKDOWN(
        "Factory Conveyor Breakdown", "توقف خط الإنتاج بالمصنع",
        "Weapons Factory Hall", "صالة مصنع الأسلحة",
        -22f, -76f, 13f
    ),
    COMMS_OUTAGE(
        "Internal Comms Relay Outage", "انقطاع مرحل الاتصالات",
        "HQ Communications Mast", "برج اتصالات القيادة",
        -26f, -28f, 11f
    )
}

enum class MaintenanceEventStatus(val labelEn: String, val labelAr: String) {
    ACTIVE("Fault Detected", "تم رصد العطل"),
    TECH_DISPATCHED("Technician En Route", "الفني في الطريق"),
    REPAIRING("Repair In Progress", "جاري الإصلاح"),
    RESOLVED("Restored", "تم الإصلاح")
}

enum class ElectricalGridStatus(val labelEn: String, val labelAr: String) {
    NORMAL("Main Grid Online", "الشبكة الرئيسية تعمل"),
    OUTAGE_DETECTED("Power Outage — Switching...", "انقطاع كهرباء — جاري التحويل..."),
    BACKUP_GENERATOR_ACTIVE("Backup Generators Active", "المولدات الاحتياطية تعمل")
}

enum class MaintenanceEventFrequency(val intervalSec: Float, val labelEn: String, val labelAr: String) {
    LOW(240f, "Low", "منخفض"),
    NORMAL(140f, "Normal", "متوسط"),
    HIGH(75f, "High", "مرتفع")
}

data class MaintenanceEventRecord(
    val id: String,
    val type: BreakdownEventType,
    var status: MaintenanceEventStatus,
    var progress: Float = 0f,
    var techX: Float = 72f,
    var techZ: Float = 18f,
    var techYawDeg: Float = 0f,
    val startedAtClock: String,
    var resolvedAtClock: String = "--:--"
)

data class MaintenanceSystemSnapshot(
    val gridStatus: ElectricalGridStatus,
    val backupGeneratorActive: Boolean,
    val emergencyLightingActive: Boolean,
    val buildingLightMultiplier: Float,
    val autoEventsEnabled: Boolean,
    val eventFrequency: MaintenanceEventFrequency,
    val activeEvents: List<MaintenanceEventRecord>,
    val repairHistory: List<MaintenanceEventRecord>,
    val latestAlertEn: String,
    val latestAlertAr: String
)

/**
 * Update 12 Part 2 — Dynamic Fictional Breakdowns, Backup Generators, Emergency Lighting & Repair Crews.
 * Pure Kotlin state machine synchronized with the 3D renderer and Commander Management panel.
 */
class BaseMaintenanceEventsSystem {

    @Volatile var autoEventsEnabled: Boolean = true
    @Volatile var eventFrequency: MaintenanceEventFrequency = MaintenanceEventFrequency.NORMAL
    @Volatile var gridStatus: ElectricalGridStatus = ElectricalGridStatus.NORMAL; private set
    @Volatile var backupGeneratorActive: Boolean = false; private set
    @Volatile var emergencyLightingActive: Boolean = false; private set
    @Volatile var buildingLightMultiplier: Float = 1.0f; private set
    @Volatile var latestAlertEn: String = ""; private set
    @Volatile var latestAlertAr: String = ""; private set

    private val activeList = ArrayList<MaintenanceEventRecord>()
    private val historyList = ArrayList<MaintenanceEventRecord>()
    private var serial = 1
    private var autoCooldownSec = 95f
    private var powerOutageSwitchTimerSec = 0f
    private var nextAutoTypeIndex = 0

    fun triggerBreakdown(type: BreakdownEventType, worldClockFormatted: String): MaintenanceEventRecord {
        // Avoid duplicating an identical active breakdown
        val existing = activeList.find { it.type == type }
        if (existing != null) return existing

        val rec = MaintenanceEventRecord(
            id = "MNT-${serial++}",
            type = type,
            status = MaintenanceEventStatus.ACTIVE,
            progress = 0f,
            techX = 72f,
            techZ = 18f,
            startedAtClock = worldClockFormatted
        )
        activeList.add(rec)

        if (type == BreakdownEventType.POWER_OUTAGE) {
            gridStatus = ElectricalGridStatus.OUTAGE_DETECTED
            backupGeneratorActive = false
            emergencyLightingActive = false
            buildingLightMultiplier = 0.14f
            powerOutageSwitchTimerSec = 0f
            latestAlertEn = "ALERT: Main power outage across base! Starting backup generators..."
            latestAlertAr = "تنبيه: انقطاع التيار الكهربائي الرئيسي في القاعدة! جاري تشغيل المولدات الاحتياطية..."
        } else {
            if (type == BreakdownEventType.LIGHTING_FAILURE) {
                buildingLightMultiplier = buildingLightMultiplier.coerceAtMost(0.55f)
            }
            latestAlertEn = "Maintenance Alert: ${type.labelEn} at ${type.locationEn}."
            latestAlertAr = "تنبيه صيانة: ${type.labelAr} في ${type.locationAr}."
        }
        return rec
    }

    fun dispatchRepair(eventId: String): Boolean {
        val rec = activeList.find { it.id == eventId } ?: return false
        if (rec.status == MaintenanceEventStatus.ACTIVE) {
            rec.status = MaintenanceEventStatus.TECH_DISPATCHED
            latestAlertEn = "Maintenance technician dispatched to ${rec.type.locationEn}."
            latestAlertAr = "تم إرسال فني الصيانة إلى ${rec.type.locationAr}."
            return true
        }
        return false
    }

    fun update(dt: Float, worldClockFormatted: String) {
        val stepDt = dt.coerceIn(0f, 0.25f)

        // Optional automatic fictional breakdown generation
        if (autoEventsEnabled && activeList.size < 2) {
            autoCooldownSec -= stepDt
            if (autoCooldownSec <= 0f) {
                val allTypes = BreakdownEventType.entries
                val nextType = allTypes[nextAutoTypeIndex % allTypes.size]
                nextAutoTypeIndex++
                triggerBreakdown(nextType, worldClockFormatted)
                autoCooldownSec = eventFrequency.intervalSec
            }
        }

        // Power outage backup generator transition (2.4s after outage -> backup generators + emergency lighting)
        val hasPowerOutage = activeList.any { it.type == BreakdownEventType.POWER_OUTAGE }
        if (hasPowerOutage && gridStatus == ElectricalGridStatus.OUTAGE_DETECTED) {
            powerOutageSwitchTimerSec += stepDt
            if (powerOutageSwitchTimerSec >= 2.4f) {
                gridStatus = ElectricalGridStatus.BACKUP_GENERATOR_ACTIVE
                backupGeneratorActive = true
                emergencyLightingActive = true
                buildingLightMultiplier = 0.34f
                latestAlertEn = "Backup generators online! Emergency amber lighting active while repair crew deploys."
                latestAlertAr = "تم تشغيل المولدات الاحتياطية! إضاءة الطوارئ تعمل أثناء توجه فريق الصيانة."
            }
        }

        // Advance active maintenance events & technician movement/repairs
        val completed = ArrayList<MaintenanceEventRecord>()
        for (rec in activeList) {
            when (rec.status) {
                MaintenanceEventStatus.ACTIVE -> {
                    // Auto-dispatch technician after 3.5s if commander hasn't clicked manually yet
                    rec.progress += stepDt * 0.01f
                    if (rec.progress >= 0.035f) {
                        rec.progress = 0f
                        rec.status = MaintenanceEventStatus.TECH_DISPATCHED
                    }
                }
                MaintenanceEventStatus.TECH_DISPATCHED -> {
                    val dx = rec.type.repairX - rec.techX
                    val dz = rec.type.repairZ - rec.techZ
                    val dist = hypot(dx, dz)
                    if (dist < 1.2f) {
                        rec.techX = rec.type.repairX
                        rec.techZ = rec.type.repairZ
                        rec.status = MaintenanceEventStatus.REPAIRING
                        rec.progress = 0f
                    } else {
                        val speed = 6.2f // Maintenance technician utility buggy / fast crew response
                        val step = (speed * stepDt).coerceAtMost(dist)
                        rec.techX += (dx / dist) * step
                        rec.techZ += (dz / dist) * step
                        rec.techYawDeg = (atan2(dx.toDouble(), dz.toDouble()) * 180.0 / PI).toFloat()
                    }
                }
                MaintenanceEventStatus.REPAIRING -> {
                    rec.progress = (rec.progress + stepDt / rec.type.repairDurationSec).coerceIn(0f, 1f)
                    if (rec.progress >= 1f) {
                        rec.status = MaintenanceEventStatus.RESOLVED
                        rec.resolvedAtClock = worldClockFormatted
                        completed.add(rec)
                    }
                }
                MaintenanceEventStatus.RESOLVED -> completed.add(rec)
            }
        }

        for (done in completed) {
            activeList.remove(done)
            historyList.add(0, done)
            if (historyList.size > 20) historyList.removeAt(historyList.lastIndex)
            if (done.type == BreakdownEventType.POWER_OUTAGE) {
                gridStatus = ElectricalGridStatus.NORMAL
                backupGeneratorActive = false
                emergencyLightingActive = false
                buildingLightMultiplier = 1.0f
                latestAlertEn = "Main electrical grid restored! Backup generators standing down."
                latestAlertAr = "تم استعادة الشبكة الكهربائية الرئيسية وإيقاف المولدات الاحتياطية."
            } else {
                if (done.type == BreakdownEventType.LIGHTING_FAILURE && !activeList.any { it.type == BreakdownEventType.POWER_OUTAGE }) {
                    buildingLightMultiplier = 1.0f
                }
                latestAlertEn = "Repaired: ${done.type.labelEn} restored to normal operation."
                latestAlertAr = "تم الإصلاح: عاد نظام ${done.type.labelAr} للعمل الطبيعي."
            }
        }
    }

    fun snapshot(): MaintenanceSystemSnapshot = MaintenanceSystemSnapshot(
        gridStatus = gridStatus,
        backupGeneratorActive = backupGeneratorActive,
        emergencyLightingActive = emergencyLightingActive,
        buildingLightMultiplier = buildingLightMultiplier,
        autoEventsEnabled = autoEventsEnabled,
        eventFrequency = eventFrequency,
        activeEvents = activeList.map { it.copy() },
        repairHistory = historyList.take(10),
        latestAlertEn = latestAlertEn,
        latestAlertAr = latestAlertAr
    )
}
