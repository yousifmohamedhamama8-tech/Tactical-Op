package com.example.world

import com.example.engine.HumanoidPose
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

enum class CommandMeetingTopic(val labelEn: String, val labelAr: String) {
    DAILY_BRIEFING("Daily Operations Briefing", "الإيجاز اليومي للعمليات"),
    UNIT_READINESS("Unit Status & Attendance", "جاهزية الوحدات والحضور"),
    MAINTENANCE_LOGISTICS("Maintenance & Logistics Review", "مراجعة الصيانة والإمداد"),
    TRAINING_FACILITIES("Training & Facilities Plan", "خطة التدريب والمرافق"),
    VISITOR_RECEPTION("Official Visit Coordination", "تنسيق الزيارات الرسمية")
}

enum class CommandMeetingState {
    IDLE,
    ASSEMBLING_LEADERS,
    IN_SESSION,
    DISPERSING
}

enum class OfficialVisitorStatus(val labelEn: String, val labelAr: String) {
    REGISTERED("Registered", "مسجل"),
    GATE_CHECK("At Main Gate", "عند البوابة الرئيسية"),
    ESCORTED_TO_HQ("Escorted to HQ", "مرافقة نحو القيادة"),
    IN_MEETING("In HQ Briefing", "في اجتماع القيادة"),
    DEPARTING("Departing Base", "مغادرة القاعدة"),
    COMPLETED("Visit Completed", "انتهت الزيارة")
}

data class OfficialVisitorRecord(
    val id: String,
    val nameEn: String,
    val nameAr: String,
    val titleEn: String,
    val titleAr: String,
    val purposeEn: String,
    val purposeAr: String,
    val arrivalTime: String,
    var departureTime: String = "--:--",
    val escortName: String = "Capt. Al-Harbi",
    var status: OfficialVisitorStatus = OfficialVisitorStatus.REGISTERED
)

data class PhotographerState(
    val id: String,
    var x: Float,
    var z: Float,
    var yawDeg: Float,
    var flashCooldownSec: Float,
    var flashIntensity: Float = 0f,
    val basePosX: Float,
    val basePosZ: Float
)

data class CommandHqStatusSnapshot(
    val meetingState: CommandMeetingState,
    val meetingTopic: CommandMeetingTopic,
    val invitedLeaderCount: Int,
    val seatedLeaderCount: Int,
    val currentSpeakerName: String,
    val currentReportEn: String,
    val currentReportAr: String,
    val activeVisitor: OfficialVisitorRecord?,
    val visitorHistory: List<OfficialVisitorRecord>,
    val activePhotographersCount: Int,
    val peakPhotographerFlash: Float,
    val latestNotificationEn: String,
    val latestNotificationAr: String
)

/**
 * Update 12 Part 2 — Interactive Command HQ Meetings, External Official Visitors & Photographers.
 * Uses the expanded Command HQ Meeting Room (cx = -8.4, cz = -23.8) inside Admin HQ.
 */
class CommandHqOperationsSystem {

    companion object {
        // Command Meeting Room table coordinates inside Admin HQ (cx = 0, cz = -24, interior Z: -32..-16)
        const val HQ_ENTRANCE_X = 0f
        const val HQ_ENTRANCE_Z = -13.2f
        const val MEETING_ROOM_CENTER_X = -8.4f
        const val MEETING_ROOM_CENTER_Z = -23.8f

        // 9 conference chairs around the Command Meeting Table (East seat reserved for the Player Commander)
        val MEETING_SEATS: List<Triple<Float, Float, Float>> = listOf(
            Triple(-10.8f, -21.9f, 180f),
            Triple(-9.3f, -21.9f, 180f),
            Triple(-7.8f, -21.9f, 180f),
            Triple(-6.3f, -21.9f, 180f),
            Triple(-10.8f, -25.7f, 0f),
            Triple(-9.3f, -25.7f, 0f),
            Triple(-7.8f, -25.7f, 0f),
            Triple(-6.3f, -25.7f, 0f),
            Triple(-12.1f, -23.8f, 90f)
        )
    }

    @Volatile var meetingState: CommandMeetingState = CommandMeetingState.IDLE; private set
    @Volatile var meetingTopic: CommandMeetingTopic = CommandMeetingTopic.DAILY_BRIEFING; private set
    @Volatile var currentSpeakerName: String = ""; private set
    @Volatile var currentReportEn: String = ""; private set
    @Volatile var currentReportAr: String = ""; private set
    @Volatile var latestNotificationEn: String = ""; private set
    @Volatile var latestNotificationAr: String = ""; private set

    private val assignedLeaders = ArrayList<String>()
    private val leaderSeatMap = HashMap<String, Int>()
    private val leaderRouteMap = HashMap<String, ArrayDeque<Pair<Float, Float>>>()
    private val leaderSeatedFlags = HashMap<String, Boolean>()
    private var reportTimerSec: Float = 0f
    private var reportIndex: Int = 0
    private var sessionElapsedSec: Float = 0f

    // Official Visitor & Escort State
    private val visitors = ArrayList<OfficialVisitorRecord>()
    @Volatile var activeVisitor: OfficialVisitorRecord? = null; private set
    @Volatile var visitorX: Float = 0f; private set
    @Volatile var visitorZ: Float = 118f; private set
    @Volatile var visitorYawDeg: Float = 180f; private set
    @Volatile var escortX: Float = 2.2f; private set
    @Volatile var escortZ: Float = 117f; private set
    @Volatile var escortYawDeg: Float = 180f; private set
    @Volatile var visitorPhaseTimerSec: Float = 0f; private set
    private val visitorRoute = ArrayDeque<Pair<Float, Float>>()
    private var visitorSerial = 1

    // 3 Official Media Photographers at non-blocking viewpoints outside Command HQ & Parade Plaza
    val photographers: List<PhotographerState> = listOf(
        PhotographerState("photo_1", -6.5f, -7.2f, 25f, 1.4f, 0f, -6.5f, -7.2f),
        PhotographerState("photo_2", 6.8f, -7.5f, -25f, 2.6f, 0f, 6.8f, -7.5f),
        PhotographerState("photo_3", -8.2f, 4.5f, 45f, 3.8f, 0f, -8.2f, 4.5f)
    )

    private val reportTemplates: List<Triple<BaseUnitId, String, String>> = listOf(
        Triple(
            BaseUnitId.INFANTRY,
            "Infantry Team: 20 soldiers + commander ready; push-up & calisthenics area active.",
            "فريق المشاة: 20 جندياً وقائدهم جاهزون؛ ساحة تمارين الضغط واللياقة نشطة."
        ),
        Triple(
            BaseUnitId.COMMANDOS,
            "Commandos Team: Strength & weightlifting sessions underway inside Dedicated Gymnasium.",
            "فريق الصاعقة: تدريبات القوة ورفع الأثقال جارية داخل الصالة الرياضية الخاصة."
        ),
        Triple(
            BaseUnitId.FROGMEN,
            "Frogmen Team: Aquatic lane drills proceeding safely inside the Dedicated Swimming Pool.",
            "فريق الضفادع البشرية: تدريبات السباحة تسير بأمان داخل المسبح العسكري الخاص."
        ),
        Triple(
            BaseUnitId.MARKSMANSHIP,
            "Marksmanship Team: Fictional target-range drills on schedule; safety protocols enforced.",
            "فريق الرماية: تدريبات الرماية الافتراضية على الأهداف منتظمة وفق إجراءات السلامة."
        ),
        Triple(
            BaseUnitId.ENDURANCE,
            "Endurance Team: Running track laps and stamina conditioning running on schedule.",
            "فريق التحمل والجري: جولات الجري حول المضمار وتدريبات التحمل تسير وفق الجدول."
        ),
        Triple(
            BaseUnitId.MAINTENANCE,
            "Maintenance Unit: Mechanical Workshop diagnostics, fleet service, and power grid monitored.",
            "وحدة الصيانة: فحص الورشة الميكانيكية وصيانة الأسطول وشبكة الكهرباء تحت المراقبة."
        ),
        Triple(
            BaseUnitId.MEDICAL,
            "Medical Unit: Military Hospital staffed; all wards and nursing station fully stocked.",
            "الوحدة الطبية: المستشفى العسكري على رأس العمل وجميع الأجنحة ومحطة التمريض مجهزة."
        ),
        Triple(
            BaseUnitId.KITCHEN,
            "Kitchen Unit: Restaurant kitchen preparing midday meals for all base formations.",
            "وحدة المطبخ: مطبخ القاعدة يجهز وجبات الغداء لجميع تشكيلات القاعدة."
        ),
        Triple(
            BaseUnitId.NIGHT_SECURITY,
            "Night Security Unit: Resting at Barracks 9 by day; ready for watchtowers & night patrols.",
            "وحدة الأمن الليلي: في راحة نهارية بالثكنة 9 وجاهزة لأبراج المراقبة والدوريات الليلية."
        ),
        Triple(
            BaseUnitId.BALLISTIC,
            "Ballistic Facility Unit: Fictional administrative monitoring and facility inspections clear.",
            "وحدة المنشأة الباليستية: المراقبة الإدارية الافتراضية وفحوصات المنشأة سليمة."
        )
    )

    fun startMeeting(topic: CommandMeetingTopic, soldiers: List<NpcSoldier>) {
        meetingTopic = topic
        meetingState = CommandMeetingState.ASSEMBLING_LEADERS
        assignedLeaders.clear()
        leaderSeatMap.clear()
        leaderRouteMap.clear()
        leaderSeatedFlags.clear()
        reportTimerSec = 0f
        reportIndex = 0
        sessionElapsedSec = 0f

        // Select up to 9 unit leaders (one per unit if available, then officers/supervisors)
        val leaders = ArrayList<NpcSoldier>()
        val usedUnits = HashSet<BaseUnitId>()
        for (s in soldiers) {
            if (s.isUnitLeader && usedUnits.add(s.unitId) && leaders.size < MEETING_SEATS.size) {
                leaders.add(s)
            }
        }
        if (leaders.size < 5) {
            for (s in soldiers) {
                if (leaders.none { it.id == s.id } &&
                    (s.role == NpcRole.OFFICER_SCHEDULE || s.role == NpcRole.FACTORY_SUPERVISOR || s.role == NpcRole.GATE_SUPERVISOR) &&
                    leaders.size < MEETING_SEATS.size
                ) {
                    leaders.add(s)
                }
            }
        }

        leaders.forEachIndexed { idx, leader ->
            assignedLeaders.add(leader.id)
            leaderSeatMap[leader.id] = idx
            leaderSeatedFlags[leader.id] = false
            val seat = MEETING_SEATS[idx]
            val q = ArrayDeque<Pair<Float, Float>>()
            val pedRoute = BaseNavigationGraph.computePedestrianRoute(leader.x, leader.z, HQ_ENTRANCE_X, HQ_ENTRANCE_Z)
            for (pt in pedRoute) q.addLast(pt)
            q.addLast(HQ_ENTRANCE_X to -17.5f)
            q.addLast(-4.5f to -20.0f)
            q.addLast(seat.first to seat.second)
            leaderRouteMap[leader.id] = q
        }

        latestNotificationEn = "Command Meeting called: ${topic.labelEn} (${leaders.size} unit leaders en route to HQ)."
        latestNotificationAr = "تم استدعاء اجتماع القيادة: ${topic.labelAr} (${leaders.size} من قادة الوحدات في الطريق للمقر)."
        currentSpeakerName = "Commander HQ"
        currentReportEn = "Unit leaders assembling in Command Meeting Room..."
        currentReportAr = "قادة الوحدات يتجمعون في قاعة اجتماعات القيادة..."
    }

    fun endMeeting(soldiers: List<NpcSoldier>) {
        if (meetingState == CommandMeetingState.IDLE) return
        meetingState = CommandMeetingState.DISPERSING
        for (leaderId in assignedLeaders) {
            val s = soldiers.find { it.id == leaderId } ?: continue
            val q = ArrayDeque<Pair<Float, Float>>()
            q.addLast(-4.5f to -20.0f)
            q.addLast(HQ_ENTRANCE_X to -13.2f)
            val returnRoute = BaseNavigationGraph.computePedestrianRoute(HQ_ENTRANCE_X, HQ_ENTRANCE_Z, s.homeX, s.homeZ)
            for (pt in returnRoute) q.addLast(pt)
            leaderRouteMap[leaderId] = q
            leaderSeatedFlags[leaderId] = false
        }
        latestNotificationEn = "Command Meeting adjourned. Unit leaders returning to duty stations."
        latestNotificationAr = "انتهى اجتماع القيادة. قادة الوحدات يعودون إلى مواقعهم."
    }

    fun registerVisitor(
        nameEn: String,
        nameAr: String,
        titleEn: String,
        titleAr: String,
        purposeEn: String,
        purposeAr: String,
        arrivalTime: String
    ): OfficialVisitorRecord {
        val record = OfficialVisitorRecord(
            id = "VIS-${visitorSerial++}",
            nameEn = nameEn,
            nameAr = nameAr,
            titleEn = titleEn,
            titleAr = titleAr,
            purposeEn = purposeEn,
            purposeAr = purposeAr,
            arrivalTime = arrivalTime,
            status = OfficialVisitorStatus.REGISTERED
        )
        visitors.add(0, record)
        if (visitors.size > 16) visitors.removeAt(visitors.lastIndex)
        latestNotificationEn = "Visitor registered: $nameEn ($titleEn) — $purposeEn"
        latestNotificationAr = "تم تسجيل زائر رسمي: $nameAr ($titleAr) — $purposeAr"
        return record
    }

    fun triggerOfficialVisit(arrivalTime: String): OfficialVisitorRecord {
        val presets = listOf(
            arrayOf("Gen. Tariq Al-Mansoor", "اللواء طارق المنصور", "Regional Inspector", "المفتش الإقليمي", "Annual Readiness Inspection", "تفتيش الجاهزية السنوي"),
            arrayOf("Eng. Khalid Al-Nasser", "المهندس خالد الناصر", "Facilities Director", "مدير المرافق الهندسية", "Industrial & Power Grid Review", "مراجعة المصانع وشبكة الكهرباء"),
            arrayOf("Dr. Sami Al-Rashid", "الدكتور سامي الراشد", "Medical Oversight Chief", "رئيس الإشراف الطبي", "Base Hospital & Clinic Evaluation", "تقييم المركز الطبي والمستشفى")
        )
        val pick = presets[(visitorSerial - 1) % presets.size]
        val rec = registerVisitor(pick[0], pick[1], pick[2], pick[3], pick[4], pick[5], arrivalTime)
        rec.status = OfficialVisitorStatus.GATE_CHECK
        activeVisitor = rec
        visitorX = 0f
        visitorZ = 118f
        visitorYawDeg = 180f
        escortX = 2.4f
        escortZ = 117.2f
        escortYawDeg = 180f
        visitorPhaseTimerSec = 0f
        visitorRoute.clear()
        val pedToHq = BaseNavigationGraph.computePedestrianRoute(0f, 110f, HQ_ENTRANCE_X, HQ_ENTRANCE_Z)
        for (pt in pedToHq) visitorRoute.addLast(pt)
        visitorRoute.addLast(0f to -18.5f)
        latestNotificationEn = "Main Gate Alert: Official visitor ${rec.nameEn} arrived! Escort & media photographers deployed."
        latestNotificationAr = "تنبيه البوابة الرئيسية: وصول الزائر الرسمي ${rec.nameAr}! تم توجيه المرافقة والمصورين."
        return rec
    }

    fun completeActiveVisit(departureTime: String) {
        val v = activeVisitor ?: return
        v.status = OfficialVisitorStatus.DEPARTING
        v.departureTime = departureTime
        visitorPhaseTimerSec = 0f
        visitorRoute.clear()
        val pedBack = BaseNavigationGraph.computePedestrianRoute(visitorX, visitorZ, 0f, 114f)
        for (pt in pedBack) visitorRoute.addLast(pt)
        latestNotificationEn = "Official visitor ${v.nameEn} departing HQ toward Main Gate."
        latestNotificationAr = "الزائر الرسمي ${v.nameAr} يغادر مقر القيادة نحو البوابة الرئيسية."
    }

    fun isLeaderInMeeting(soldierId: String): Boolean {
        return meetingState != CommandMeetingState.IDLE && assignedLeaders.contains(soldierId)
    }

    fun update(dt: Float, soldiers: List<NpcSoldier>, worldClockFormatted: String) {
        val stepDt = dt.coerceIn(0f, 0.25f)
        updateMeeting(stepDt, soldiers)
        updateOfficialVisitorAndPhotographers(stepDt, worldClockFormatted)
    }

    private fun updateMeeting(dt: Float, soldiers: List<NpcSoldier>) {
        if (meetingState == CommandMeetingState.IDLE) return
        sessionElapsedSec += dt

        if (meetingState == CommandMeetingState.ASSEMBLING_LEADERS || meetingState == CommandMeetingState.IN_SESSION) {
            var seatedCount = 0
            for (leaderId in assignedLeaders) {
                val s = soldiers.find { it.id == leaderId } ?: continue
                val seatIdx = leaderSeatMap[leaderId] ?: 0
                val seat = MEETING_SEATS[seatIdx % MEETING_SEATS.size]
                val route = leaderRouteMap[leaderId]

                if (leaderSeatedFlags[leaderId] == true) {
                    seatedCount++
                    s.x = seat.first
                    s.z = seat.second
                    s.y = 0.28f
                    s.yawDeg = seat.third
                    s.state = NpcState.SITTING
                    s.isCurrentlyMoving = false
                    s.speedMps = 0f
                    applySeatedBriefingPose(s.pose, sessionElapsedSec + seatIdx * 0.7f, isSpeaking = (seatIdx == reportIndex % assignedLeaders.size.coerceAtLeast(1)))
                } else {
                    val target = route?.firstOrNull() ?: (seat.first to seat.second)
                    val dx = target.first - s.x
                    val dz = target.second - s.z
                    val dist = hypot(dx, dz)
                    if (dist < 0.45f) {
                        if (route != null && route.isNotEmpty()) route.removeFirst()
                        if (route == null || route.isEmpty()) {
                            leaderSeatedFlags[leaderId] = true
                            seatedCount++
                        }
                    } else {
                        val speed = 2.65f
                        val step = (speed * dt).coerceAtMost(dist)
                        s.x += (dx / dist) * step
                        s.z += (dz / dist) * step
                        s.yawDeg = (atan2(dx.toDouble(), dz.toDouble()) * 180.0 / PI).toFloat()
                        s.walkPhase += step * 2.6f
                        s.state = NpcState.WALKING
                        s.isCurrentlyMoving = true
                        s.speedMps = speed
                    }
                }
            }

            if (meetingState == CommandMeetingState.ASSEMBLING_LEADERS && seatedCount >= assignedLeaders.size.coerceAtLeast(1)) {
                meetingState = CommandMeetingState.IN_SESSION
                reportTimerSec = 0f
                publishCurrentReport(soldiers)
            } else if (meetingState == CommandMeetingState.IN_SESSION) {
                reportTimerSec += dt
                if (reportTimerSec >= 5.5f) {
                    reportTimerSec = 0f
                    reportIndex = (reportIndex + 1) % reportTemplates.size
                    publishCurrentReport(soldiers)
                }
            }
        } else if (meetingState == CommandMeetingState.DISPERSING) {
            var remaining = 0
            for (leaderId in assignedLeaders) {
                val s = soldiers.find { it.id == leaderId } ?: continue
                val route = leaderRouteMap[leaderId]
                if (route == null || route.isEmpty()) continue
                remaining++
                val target = route.first()
                val dx = target.first - s.x
                val dz = target.second - s.z
                val dist = hypot(dx, dz)
                if (dist < 0.55f) {
                    route.removeFirst()
                } else {
                    val speed = 2.55f
                    val step = (speed * dt).coerceAtMost(dist)
                    s.x += (dx / dist) * step
                    s.z += (dz / dist) * step
                    s.y = 0f
                    s.yawDeg = (atan2(dx.toDouble(), dz.toDouble()) * 180.0 / PI).toFloat()
                    s.walkPhase += step * 2.5f
                    s.state = NpcState.RETURNING
                    s.isCurrentlyMoving = true
                }
            }
            if (remaining == 0) {
                meetingState = CommandMeetingState.IDLE
                assignedLeaders.clear()
                leaderSeatMap.clear()
                leaderRouteMap.clear()
                leaderSeatedFlags.clear()
            }
        }
    }

    private fun publishCurrentReport(soldiers: List<NpcSoldier>) {
        val template = reportTemplates[reportIndex % reportTemplates.size]
        val matchingLeader = assignedLeaders.firstOrNull { id ->
            soldiers.find { it.id == id }?.unitId == template.first
        }?.let { id -> soldiers.find { it.id == id }?.displayName }
        currentSpeakerName = matchingLeader ?: template.first.labelEn
        currentReportEn = template.second
        currentReportAr = template.third
    }

    private fun updateOfficialVisitorAndPhotographers(dt: Float, worldClockFormatted: String) {
        val v = activeVisitor
        if (v == null) {
            for (p in photographers) {
                p.flashIntensity = (p.flashIntensity - dt * 4f).coerceAtLeast(0f)
            }
            return
        }

        visitorPhaseTimerSec += dt
        when (v.status) {
            OfficialVisitorStatus.GATE_CHECK -> {
                if (visitorPhaseTimerSec >= 2.2f) {
                    v.status = OfficialVisitorStatus.ESCORTED_TO_HQ
                    visitorPhaseTimerSec = 0f
                }
            }
            OfficialVisitorStatus.ESCORTED_TO_HQ -> {
                val target = visitorRoute.firstOrNull()
                if (target != null) {
                    val dx = target.first - visitorX
                    val dz = target.second - visitorZ
                    val dist = hypot(dx, dz)
                    if (dist < 0.65f) {
                        visitorRoute.removeFirst()
                    } else {
                        val step = (2.7f * dt).coerceAtMost(dist)
                        visitorX += (dx / dist) * step
                        visitorZ += (dz / dist) * step
                        visitorYawDeg = (atan2(dx.toDouble(), dz.toDouble()) * 180.0 / PI).toFloat()
                        escortX = visitorX + 1.85f
                        escortZ = visitorZ + 0.65f
                        escortYawDeg = visitorYawDeg
                    }
                } else {
                    v.status = OfficialVisitorStatus.IN_MEETING
                    visitorPhaseTimerSec = 0f
                    latestNotificationEn = "Official visitor ${v.nameEn} arrived at Command HQ for briefing."
                    latestNotificationAr = "وصل الزائر الرسمي ${v.nameAr} إلى مقر القيادة لبدء الإيجاز."
                }
            }
            OfficialVisitorStatus.IN_MEETING -> {
                // Hold meeting until 35 seconds or Commander completes visit manually
                if (visitorPhaseTimerSec >= 35f) {
                    completeActiveVisit(worldClockFormatted)
                }
            }
            OfficialVisitorStatus.DEPARTING -> {
                val target = visitorRoute.firstOrNull()
                if (target != null) {
                    val dx = target.first - visitorX
                    val dz = target.second - visitorZ
                    val dist = hypot(dx, dz)
                    if (dist < 0.65f) {
                        visitorRoute.removeFirst()
                    } else {
                        val step = (2.8f * dt).coerceAtMost(dist)
                        visitorX += (dx / dist) * step
                        visitorZ += (dz / dist) * step
                        visitorYawDeg = (atan2(dx.toDouble(), dz.toDouble()) * 180.0 / PI).toFloat()
                        escortX = visitorX + 1.85f
                        escortZ = visitorZ - 0.65f
                        escortYawDeg = visitorYawDeg
                    }
                } else {
                    v.status = OfficialVisitorStatus.COMPLETED
                    v.departureTime = worldClockFormatted
                    activeVisitor = null
                    latestNotificationEn = "Official visit by ${v.nameEn} completed smoothly."
                    latestNotificationAr = "انتهت الزيارة الرسمية للضيف ${v.nameAr} بنجاح."
                }
            }
            else -> Unit
        }

        // Update 3 official media photographers (face visitor from non-blocking perimeter viewpoints + camera flash!)
        val visitorVisibleOutdoors = v.status == OfficialVisitorStatus.ESCORTED_TO_HQ ||
            v.status == OfficialVisitorStatus.IN_MEETING ||
            v.status == OfficialVisitorStatus.DEPARTING
        for ((idx, p) in photographers.withIndex()) {
            val dx = visitorX - p.x
            val dz = visitorZ - p.z
            val dist = hypot(dx, dz)
            p.yawDeg = (atan2(dx.toDouble(), dz.toDouble()) * 180.0 / PI).toFloat()
            p.flashIntensity = (p.flashIntensity - dt * 5.2f).coerceAtLeast(0f)
            if (visitorVisibleOutdoors && dist < 48f) {
                p.flashCooldownSec -= dt
                if (p.flashCooldownSec <= 0f) {
                    p.flashIntensity = 1.0f
                    p.flashCooldownSec = 2.1f + idx * 0.75f
                }
            }
        }
    }

    private fun applySeatedBriefingPose(pose: HumanoidPose, t: Float, isSpeaking: Boolean) {
        pose.bodyLayPitchDeg = 0f
        pose.pelvisOffsetY = -0.34f
        pose.torsoPitchDeg = if (isSpeaking) 8f + sin(t * 2.2f) * 2.5f else 4f
        pose.headYawDeg = sin(t * 0.8f) * 14f
        pose.leftLegPitchDeg = -78f
        pose.rightLegPitchDeg = -78f
        pose.leftArmPitchDeg = -46f
        pose.rightArmPitchDeg = if (isSpeaking) -58f + sin(t * 3.1f) * 14f else -46f
        pose.leftArmRollDeg = 10f
        pose.rightArmRollDeg = -10f
    }

    fun snapshot(): CommandHqStatusSnapshot {
        val seated = leaderSeatedFlags.values.count { it }
        val activePhotos = if (activeVisitor != null) photographers.size else 0
        val peakFlash = photographers.maxOfOrNull { it.flashIntensity } ?: 0f
        return CommandHqStatusSnapshot(
            meetingState = meetingState,
            meetingTopic = meetingTopic,
            invitedLeaderCount = assignedLeaders.size,
            seatedLeaderCount = seated,
            currentSpeakerName = currentSpeakerName,
            currentReportEn = currentReportEn,
            currentReportAr = currentReportAr,
            activeVisitor = activeVisitor,
            visitorHistory = visitors.toList(),
            activePhotographersCount = activePhotos,
            peakPhotographerFlash = peakFlash,
            latestNotificationEn = latestNotificationEn,
            latestNotificationAr = latestNotificationAr
        )
    }
}
