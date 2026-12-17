package com.example.world

import com.example.engine.LodTier
import com.example.engine.MaterialType
import com.example.engine.MeshBuilder
import com.example.engine.SectorRenderChunk
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class HelicopterFlightPhase(val labelEn: String, val labelAr: String) {
    LANDED_SERVICING("On Pad · Ground Service", "على المهبط · خدمة أرضية"),
    ROTOR_SPINUP("Pre-Flight Spin-Up", "تشغيل المراوح للإقلاع"),
    LIFTOFF_CLIMB("Departing Airfield", "إقلاع ومغادرة المطار"),
    CRUISING_PATROL("Airspace Patrol Orbit", "دورية جوية في المحيط"),
    FINAL_APPROACH("Inbound Final Approach", "اقتراب نهائي للهبوط"),
    TOUCHDOWN_SPINDOWN("Touchdown · Spin-Down", "هبوط وإيقاف تدريجي")
}

data class AirfieldMeshes(
    val helicopterBody: SectorRenderChunk,
    val mainRotor: SectorRenderChunk,
    val tailRotor: SectorRenderChunk,
    val serviceTug: SectorRenderChunk
) {
    fun release() {
        helicopterBody.release()
        mainRotor.release()
        tailRotor.release()
        serviceTug.release()
    }
}

/**
 * Manages live animated Military Airfield operations:
 * - Fictional Utility Helicopter performing continuous cinematic arrivals, touchdowns,
 *   ground crew servicing, rotor spin-up, liftoffs, and aerial patrol loops.
 * - Moving ground service tug patrolling between Maintenance Shelter, Parking Apron, and Helipad
 *   (yielding safely whenever the helicopter is descending or lifting off).
 */
class AirfieldActivityManager {

    @Volatile var heliPhase: HelicopterFlightPhase = HelicopterFlightPhase.LANDED_SERVICING; private set
    @Volatile var heliX: Float = AirfieldZoneBuilder.HELIPAD_X; private set
    @Volatile var heliY: Float = 0.08f; private set
    @Volatile var heliZ: Float = AirfieldZoneBuilder.HELIPAD_Z; private set
    @Volatile var heliYawDeg: Float = -90f; private set
    @Volatile var heliPitchDeg: Float = 0f; private set
    @Volatile var heliRollDeg: Float = 0f; private set
    @Volatile var mainRotorAngleDeg: Float = 0f; private set
    @Volatile var tailRotorAngleDeg: Float = 0f; private set
    @Volatile var rotorRpmNorm: Float = 0.08f; private set
    @Volatile var totalFlightsLogged: Int = 1; private set

    // Moving Ground Service Tug along safe apron loop
    @Volatile var tugX: Float = 172f; private set
    @Volatile var tugZ: Float = 16f; private set
    @Volatile var tugYawDeg: Float = 90f; private set
    @Volatile var tugMoving: Boolean = false; private set

    private var phaseTimerSec: Float = 0f
    private var tugWaypointIdx: Int = 0
    private var tugWaitTimer: Float = 2.0f

    private val tugWaypoints = listOf(
        172f to 14f,
        180f to 16f, // Service stop adjacent to helipad edge
        178f to 34f,
        168f to 36f, // Waiting shelter & Pad 01 stop
        166f to 14f  // Return to maintenance bay
    )

    fun update(dt: Float) {
        if (dt <= 0f) return
        phaseTimerSec += dt

        when (heliPhase) {
            HelicopterFlightPhase.LANDED_SERVICING -> {
                heliX = AirfieldZoneBuilder.HELIPAD_X
                heliY = 0.08f
                heliZ = AirfieldZoneBuilder.HELIPAD_Z
                heliYawDeg = -90f
                heliPitchDeg = 0f
                heliRollDeg = 0f
                rotorRpmNorm = (rotorRpmNorm - dt * 0.25f).coerceAtLeast(0.0f)
                if (phaseTimerSec >= 18f) {
                    heliPhase = HelicopterFlightPhase.ROTOR_SPINUP
                    phaseTimerSec = 0f
                }
            }

            HelicopterFlightPhase.ROTOR_SPINUP -> {
                heliX = AirfieldZoneBuilder.HELIPAD_X
                heliY = 0.08f
                heliZ = AirfieldZoneBuilder.HELIPAD_Z
                heliYawDeg = -90f
                heliPitchDeg = 0f
                heliRollDeg = 0f
                val t = (phaseTimerSec / 6.5f).coerceIn(0f, 1f)
                rotorRpmNorm = t * t
                if (t >= 1f) {
                    heliPhase = HelicopterFlightPhase.LIFTOFF_CLIMB
                    phaseTimerSec = 0f
                }
            }

            HelicopterFlightPhase.LIFTOFF_CLIMB -> {
                val t = (phaseTimerSec / 11.0f).coerceIn(0f, 1f)
                val smooth = t * t * (3f - 2f * t)
                rotorRpmNorm = 1f
                heliY = 0.08f + smooth * 38f
                heliX = AirfieldZoneBuilder.HELIPAD_X + (t * t) * 78f
                heliZ = AirfieldZoneBuilder.HELIPAD_Z - smooth * 42f
                heliYawDeg = -90f + smooth * 145f
                heliPitchDeg = sin(t * PI).toFloat() * 11f
                heliRollDeg = sin(t * PI).toFloat() * -8f
                if (t >= 1f) {
                    heliPhase = HelicopterFlightPhase.CRUISING_PATROL
                    phaseTimerSec = 0f
                }
            }

            HelicopterFlightPhase.CRUISING_PATROL -> {
                val dur = 18.0f
                val t = (phaseTimerSec / dur).coerceIn(0f, 1f)
                rotorRpmNorm = 1f
                // Wide scenic aerial orbit East & North-East of the base
                val angle = -0.55f + t * (PI.toFloat() * 1.45f)
                val cx = AirfieldZoneBuilder.HELIPAD_X + 42f
                val cz = AirfieldZoneBuilder.HELIPAD_Z - 18f
                val rx = 74f
                val rz = 66f
                val nextX = cx + cos(angle) * rx
                val nextZ = cz + sin(angle) * rz
                val dx = nextX - heliX
                val dz = nextZ - heliZ
                if (hypot(dx, dz) > 0.05f) {
                    heliYawDeg = (atan2(dx.toDouble(), dz.toDouble()) * 180.0 / PI).toFloat()
                }
                heliX = nextX
                heliZ = nextZ
                heliY = 38f + sin(t * PI * 2.0).toFloat() * 3.5f
                heliPitchDeg = 8f
                heliRollDeg = 14f
                if (t >= 1f) {
                    heliPhase = HelicopterFlightPhase.FINAL_APPROACH
                    phaseTimerSec = 0f
                }
            }

            HelicopterFlightPhase.FINAL_APPROACH -> {
                val dur = 12.0f
                val t = (phaseTimerSec / dur).coerceIn(0f, 1f)
                val smooth = t * t * (3f - 2f * t)
                rotorRpmNorm = 1f
                val startX = AirfieldZoneBuilder.HELIPAD_X + 68f
                val startZ = AirfieldZoneBuilder.HELIPAD_Z + 44f
                heliX = startX + (AirfieldZoneBuilder.HELIPAD_X - startX) * smooth
                heliZ = startZ + (AirfieldZoneBuilder.HELIPAD_Z - startZ) * smooth
                heliY = 38f * (1f - smooth) + 0.08f
                heliYawDeg = -145f + 55f * smooth
                heliPitchDeg = -7f * sin(t * PI).toFloat()
                heliRollDeg = 5f * sin(t * PI).toFloat()
                if (t >= 1f) {
                    heliPhase = HelicopterFlightPhase.TOUCHDOWN_SPINDOWN
                    phaseTimerSec = 0f
                    totalFlightsLogged++
                }
            }

            HelicopterFlightPhase.TOUCHDOWN_SPINDOWN -> {
                heliX = AirfieldZoneBuilder.HELIPAD_X
                heliY = 0.08f
                heliZ = AirfieldZoneBuilder.HELIPAD_Z
                heliYawDeg = -90f
                heliPitchDeg = 0f
                heliRollDeg = 0f
                val t = (phaseTimerSec / 6.0f).coerceIn(0f, 1f)
                rotorRpmNorm = (1f - t).coerceAtLeast(0f)
                if (t >= 1f) {
                    heliPhase = HelicopterFlightPhase.LANDED_SERVICING
                    phaseTimerSec = 0f
                }
            }
        }

        // Spin main & tail rotors smoothly proportional to RPM
        mainRotorAngleDeg = (mainRotorAngleDeg + dt * rotorRpmNorm * 1080f) % 360f
        tailRotorAngleDeg = (tailRotorAngleDeg + dt * rotorRpmNorm * 1850f) % 360f

        // Update Ground Service Tug (pauses safely if helicopter is spinning up/landing near pad)
        val padUnsafe = (heliPhase == HelicopterFlightPhase.ROTOR_SPINUP ||
            heliPhase == HelicopterFlightPhase.LIFTOFF_CLIMB ||
            heliPhase == HelicopterFlightPhase.FINAL_APPROACH)
        if (tugWaitTimer > 0f) {
            tugWaitTimer -= dt
            tugMoving = false
        } else {
            val target = tugWaypoints[tugWaypointIdx]
            if (padUnsafe && tugWaypointIdx == 1) {
                tugMoving = false
            } else {
                val dx = target.first - tugX
                val dz = target.second - tugZ
                val dist = hypot(dx, dz)
                if (dist < 0.45f) {
                    tugWaypointIdx = (tugWaypointIdx + 1) % tugWaypoints.size
                    tugWaitTimer = 4.2f
                    tugMoving = false
                } else {
                    val speed = 2.8f
                    val step = (speed * dt).coerceAtMost(dist)
                    tugX += (dx / dist) * step
                    tugZ += (dz / dist) * step
                    tugYawDeg = (atan2(dx.toDouble(), dz.toDouble()) * 180.0 / PI).toFloat()
                    tugMoving = true
                }
            }
        }
    }

    fun isHelicopterAirborne(): Boolean =
        heliPhase == HelicopterFlightPhase.LIFTOFF_CLIMB ||
            heliPhase == HelicopterFlightPhase.CRUISING_PATROL ||
            heliPhase == HelicopterFlightPhase.FINAL_APPROACH

    fun rotorAudioFactorForListener(listenerX: Float, listenerZ: Float): Float {
        if (rotorRpmNorm <= 0.05f) return 0f
        val d = hypot(listenerX - heliX, listenerZ - heliZ)
        val prox = (1f - d / 120f).coerceIn(0f, 1f)
        return prox * rotorRpmNorm
    }

    companion object {
        fun buildMeshes(): AirfieldMeshes {
            return AirfieldMeshes(
                helicopterBody = buildHelicopterBodyMesh(),
                mainRotor = buildMainRotorMesh(),
                tailRotor = buildTailRotorMesh(),
                serviceTug = buildServiceTugMesh()
            )
        }

        private fun buildHelicopterBodyMesh(): SectorRenderChunk {
            val mb = MeshBuilder("airfield_heli_body")
            val olive = Palette.OLIVE_DARK
            val trim = Palette.OLIVE_DRAB
            val dark = Palette.STEEL_DARK
            // Landing skids + crossbars (y = 0.0..0.75)
            for (sx in floatArrayOf(-1.25f, 1.25f)) {
                mb.addCylinderHorizontal(sx, 0.14f, 0.35f, 0.10f, 5.4f, 8, 0f, MaterialType.METAL_PAINTED, dark[0], dark[1], dark[2])
                mb.addBox(sx * 0.85f, 0.16f, 1.45f, 0.14f, 0.72f, 0.14f, MaterialType.METAL_PAINTED, dark[0], dark[1], dark[2], 0f, 1f)
                mb.addBox(sx * 0.85f, 0.16f, -0.95f, 0.14f, 0.72f, 0.14f, MaterialType.METAL_PAINTED, dark[0], dark[1], dark[2], 0f, 1f)
            }
            // Main cabin fuselage (facing +Z)
            mb.addBox(0f, 0.84f, 0.25f, 2.35f, 1.72f, 5.2f, MaterialType.METAL_PAINTED, olive[0], olive[1], olive[2], 0f, 2.5f)
            // Angled nose & cockpit wraparound glass
            mb.addBox(0f, 0.92f, 3.25f, 2.05f, 1.15f, 1.45f, MaterialType.METAL_PAINTED, trim[0], trim[1], trim[2], 0f, 2f)
            mb.addBox(0f, 1.58f, 2.95f, 2.08f, 0.82f, 1.15f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
            // Side cabin windows & sliding troop door seam
            mb.addBox(0f, 1.56f, 0.10f, 2.42f, 0.62f, 2.55f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
            // Upper twin turbine cowling & rotor mast hub
            mb.addBox(0f, 2.56f, 0.15f, 1.45f, 0.62f, 2.95f, MaterialType.METAL_PAINTED, trim[0], trim[1], trim[2], 0f, 2f)
            mb.addCylinderY(0f, 3.16f, 0.35f, 0.20f, 0.18f, 0.68f, 10, MaterialType.METAL_PAINTED, dark[0], dark[1], dark[2])
            // Tail boom + rear vertical stabilizer + tail horizontal fin
            mb.addBox(0f, 1.78f, -4.65f, 0.62f, 0.68f, 5.15f, MaterialType.METAL_PAINTED, olive[0], olive[1], olive[2], 0f, 2f)
            mb.addBox(0f, 1.85f, -7.25f, 0.24f, 1.85f, 1.05f, MaterialType.METAL_PAINTED, trim[0], trim[1], trim[2], 0f, 1.5f)
            mb.addBox(0f, 1.98f, -5.85f, 2.35f, 0.16f, 0.56f, MaterialType.METAL_PAINTED, trim[0], trim[1], trim[2], 0f, 1.5f)
            // Anti-collision beacons & landing spotlight
            mb.addBox(0f, 3.72f, -7.25f, 0.22f, 0.22f, 0.22f, MaterialType.EMISSIVE_LIGHT, Palette.BEACON_RED[0], Palette.BEACON_RED[1], Palette.BEACON_RED[2], 0f, 1f, LodTier.DETAIL)
            mb.addBox(0f, 0.88f, 3.96f, 0.42f, 0.20f, 0.10f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.96f, 0.84f, 0f, 1f, LodTier.DETAIL)
            return mb.buildAndUpload()
        }

        private fun buildMainRotorMesh(): SectorRenderChunk {
            val mb = MeshBuilder("airfield_heli_main_rotor")
            val dark = Palette.STEEL_DARK
            mb.addCylinderY(0f, -0.06f, 0f, 0.34f, 0.26f, 0.22f, 10, MaterialType.METAL_PAINTED, dark[0], dark[1], dark[2])
            // 4 Balanced composite rotor blades (10.8m diameter) with yellow safety tips
            mb.addBox(0f, 0.02f, 0f, 10.8f, 0.05f, 0.36f, MaterialType.METAL_PAINTED, 0.16f, 0.17f, 0.16f, 0f, 2f, skipBottom = false)
            mb.addBox(0f, 0.02f, 0f, 0.36f, 0.05f, 10.8f, MaterialType.METAL_PAINTED, 0.16f, 0.17f, 0.16f, 0f, 2f, skipBottom = false)
            for (tip in floatArrayOf(-5.25f, 5.25f)) {
                mb.addBox(tip, 0.03f, 0f, 0.35f, 0.06f, 0.38f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f, skipBottom = false)
                mb.addBox(0f, 0.03f, tip, 0.38f, 0.06f, 0.35f, MaterialType.MARKING_PAINT, Palette.MARKING_YELLOW[0], Palette.MARKING_YELLOW[1], Palette.MARKING_YELLOW[2], 0f, 1f, skipBottom = false)
            }
            return mb.buildAndUpload()
        }

        private fun buildTailRotorMesh(): SectorRenderChunk {
            val mb = MeshBuilder("airfield_heli_tail_rotor")
            mb.addBox(0f, -0.78f, -0.08f, 0.08f, 1.56f, 0.16f, MaterialType.METAL_PAINTED, 0.16f, 0.17f, 0.16f, 0f, 1f, skipBottom = false)
            mb.addBox(0f, -0.08f, -0.78f, 0.08f, 0.16f, 1.56f, MaterialType.METAL_PAINTED, 0.16f, 0.17f, 0.16f, 0f, 1f, skipBottom = false)
            return mb.buildAndUpload()
        }

        private fun buildServiceTugMesh(): SectorRenderChunk {
            val mb = MeshBuilder("airfield_service_tug")
            val y = Palette.MARKING_YELLOW
            val d = Palette.STEEL_DARK
            // Compact yellow airfield pushback / baggage service tug
            mb.addBox(0f, 0.30f, 0f, 1.65f, 0.68f, 3.15f, MaterialType.METAL_PAINTED, y[0], y[1], y[2], 0f, 2f, skipBottom = false)
            mb.addBox(0f, 0.98f, 0.35f, 1.48f, 0.85f, 1.35f, MaterialType.GLASS, Palette.GLASS_TINT[0], Palette.GLASS_TINT[1], Palette.GLASS_TINT[2], 0f, 1.5f)
            mb.addBox(0f, 1.83f, 0.35f, 1.58f, 0.14f, 1.48f, MaterialType.METAL_PAINTED, d[0], d[1], d[2], 0f, 1.5f)
            mb.addBox(0f, 1.98f, 0.35f, 0.24f, 0.20f, 0.24f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.72f, 0.10f, 0f, 1f)
            // 4 compact tug tires
            for (wx in floatArrayOf(-0.82f, 0.82f)) {
                for (wz in floatArrayOf(-1.05f, 1.05f)) {
                    mb.addCylinderHorizontal(wx, 0.32f, wz, 0.32f, 0.24f, 10, 90f, MaterialType.ASPHALT, 0.14f, 0.14f, 0.15f)
                }
            }
            // Front headlights
            mb.addBox(-0.52f, 0.62f, 1.59f, 0.24f, 0.16f, 0.06f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.96f, 0.82f, 0f, 1f)
            mb.addBox(0.52f, 0.62f, 1.59f, 0.24f, 0.16f, 0.06f, MaterialType.EMISSIVE_LIGHT, 1.0f, 0.96f, 0.82f, 0f, 1f)
            return mb.buildAndUpload()
        }
    }
}
