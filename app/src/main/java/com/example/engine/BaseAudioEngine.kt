package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight procedural real-time audio synthesizer using Android AudioTrack (MODE_STREAM).
 * Zero external asset files or runtime permissions required.
 *
 * Phase 02 + Phase 03 Living Base Audio System:
 * - Soft desert wind with slow natural gust modulation & indoor attenuation
 * - Base ambient utility hum + training cadence near Training Area
 * - Positional Workshop / Maintenance ambient tool bursts near Motor Pool
 * - Control Room electronic / radar sonar pulse ambience inside Radar & Missile Ops Rooms
 * - Real-time responsive Vehicle Engine idle & RPM synthesis while driving
 * - Crisp one-shot SFX: footsteps, jump/land, building doors, weapon equip/fire/reload,
 *   vehicle entry/exit, military salute snap, console beeps, countdown beeps,
 *   fictional visual launch rumble, and mechanic wrench tool sounds.
 */
class BaseAudioEngine {

    private val sampleRate = 22050
    private val chunkFrames = 512

    @Volatile var isMuted: Boolean = false
    @Volatile private var isRunning: Boolean = false
    @Volatile private var isPaused: Boolean = false

    // Continuous positional & gameplay ambience controls
    @Volatile private var trainingProximity: Float = 0f
    @Volatile private var workshopProximity: Float = 0f
    @Volatile private var controlRoomFactor: Float = 0f
    @Volatile private var indoorsFactor: Float = 0f
    // Phase 06 Living Base Atmosphere controls
    @Volatile private var nightAtmosphereFactor: Float = 0f
    @Volatile private var kitchenProximity: Float = 0f
    @Volatile private var diningProximity: Float = 0f
    @Volatile private var hospitalProximity: Float = 0f
    @Volatile private var cockpitCabinFactor: Float = 0f
    // Phase 09 Dynamic Weather & Airfield Helicopter audio factors
    @Volatile private var weatherRainFactor: Float = 0f
    @Volatile private var weatherWindFactor: Float = 0.16f
    @Volatile private var weatherDustFactor: Float = 0f
    @Volatile private var helicopterRotorFactor: Float = 0f
    // Phase 10 Logistics & Night Security Atmosphere factors
    @Volatile private var logisticsLoadingFactor: Float = 0f
    @Volatile private var nightSecurityFactor: Float = 0f

    // Continuous vehicle engine state
    @Volatile private var vehicleEngineActive: Boolean = false
    @Volatile private var vehicleSpeedNorm: Float = 0f
    @Volatile private var vehicleThrottle: Float = 0f

    // Dedicated Morning Military Bugle (traditional Reveille) single non-overlapping looping voice
    @Volatile private var bugleCallActive: Boolean = false
    private var bugleCursor: Int = 0
    private var bugleEnvelopeGain: Float = 0f

    private var workerThread: Thread? = null

    private data class OneShotVoice(
        val samples: FloatArray,
        var cursor: Int = 0,
        val gain: Float = 1f
    )

    private val voiceLock = Any()
    private val activeVoices = ArrayList<OneShotVoice>(20)

    // Pre-synthesized crisp one-shot PCM buffers (Phase 02 + Phase 03 + Phase 06 indoor/outdoor footsteps)
    private val stepWalkBuf = synthFootstep(isSprint = false, isCrouch = false, isIndoors = false)
    private val stepSprintBuf = synthFootstep(isSprint = true, isCrouch = false, isIndoors = false)
    private val stepCrouchBuf = synthFootstep(isSprint = false, isCrouch = true, isIndoors = false)
    private val stepWalkIndoorBuf = synthFootstep(isSprint = false, isCrouch = false, isIndoors = true)
    private val stepSprintIndoorBuf = synthFootstep(isSprint = true, isCrouch = false, isIndoors = true)
    private val stepCrouchIndoorBuf = synthFootstep(isSprint = false, isCrouch = true, isIndoors = true)
    private val jumpBuf = synthJump()
    private val landBuf = synthLand()
    private val doorOpenBuf = synthDoor(opening = true)
    private val doorCloseBuf = synthDoor(opening = false)
    private val weaponToggleBuf = synthWeaponClick()
    private val saluteSnapBuf = synthSaluteSnap()
    // Phase 03 SFX buffers
    private val weaponShotBuf = synthWeaponShot()
    private val weaponReloadBuf = synthWeaponReload()
    private val vehicleDoorBuf = synthVehicleEnterExit()
    private val consoleBeepBuf = synthConsoleBeep(940.0, 0.085f)
    private val countdownTickBuf = synthConsoleBeep(760.0, 0.12f)
    private val countdownFinalBuf = synthConsoleBeep(1180.0, 0.30f)
    private val launchRumbleBuf = synthLaunchRumble()
    private val maintenanceToolBuf = synthMaintenanceTool()
    // Phase 04 Command Room & Cinematic Visual Showcase SFX
    private val cinematicServoBuf = synthCinematicServoHum()
    private val notificationChimeBuf = synthNotificationChime()
    // Phase 10 Air-Brake & Cinematic Intro SFX buffers
    private val brakeHissBuf = synthBrakeHiss()
    private val startupSwellBuf = synthStartupCinematicSwell()
    // Traditional Military Reveille Bugle Call looping phrase buffer
    private val reveilleBugleBuf = synthTraditionalReveilleBugle()

    fun setEnvironmentState(
        trainingFactor: Float,
        isIndoors: Boolean,
        workshopFactor: Float = 0f,
        controlRoomAmbience: Float = 0f
    ) {
        trainingProximity = trainingFactor.coerceIn(0f, 1f)
        indoorsFactor = if (isIndoors) 1f else 0f
        workshopProximity = workshopFactor.coerceIn(0f, 1f)
        controlRoomFactor = controlRoomAmbience.coerceIn(0f, 1f)
    }

    fun setPhase06Atmosphere(
        nightFactor: Float,
        kitchenFactor: Float,
        diningFactor: Float,
        hospitalFactor: Float,
        cockpitFactor: Float
    ) {
        nightAtmosphereFactor = nightFactor.coerceIn(0f, 1f)
        kitchenProximity = kitchenFactor.coerceIn(0f, 1f)
        diningProximity = diningFactor.coerceIn(0f, 1f)
        hospitalProximity = hospitalFactor.coerceIn(0f, 1f)
        cockpitCabinFactor = cockpitFactor.coerceIn(0f, 1f)
    }

    fun setVehicleEngineState(active: Boolean, speedNorm: Float, throttle: Float) {
        vehicleEngineActive = active
        vehicleSpeedNorm = speedNorm.coerceIn(0f, 1f)
        vehicleThrottle = throttle.coerceIn(0f, 1f)
    }

    fun setPhase09WeatherAndAirfield(
        rainFactor: Float,
        windFactor: Float,
        dustFactor: Float,
        heliFactor: Float
    ) {
        weatherRainFactor = rainFactor.coerceIn(0f, 1f)
        weatherWindFactor = windFactor.coerceIn(0f, 1f)
        weatherDustFactor = dustFactor.coerceIn(0f, 1f)
        helicopterRotorFactor = heliFactor.coerceIn(0f, 1f)
    }

    fun setPhase10Atmosphere(logisticsLoading: Float, nightSecurity: Float) {
        logisticsLoadingFactor = logisticsLoading.coerceIn(0f, 1f)
        nightSecurityFactor = nightSecurity.coerceIn(0f, 1f)
    }

    fun start() {
        if (isRunning) return
        isRunning = true
        isPaused = false
        workerThread = Thread(::audioLoop, "BaseAudioEngine").apply {
            priority = Thread.NORM_PRIORITY
            isDaemon = true
            start()
        }
    }

    fun pause() { isPaused = true }
    fun resume() { isPaused = false }

    fun release() {
        isRunning = false
        workerThread?.interrupt()
        workerThread = null
    }

    fun playFootstep(isSprint: Boolean, isCrouch: Boolean, isIndoors: Boolean = false) {
        if (isMuted || isPaused) return
        val buf = if (isIndoors) {
            when {
                isCrouch -> stepCrouchIndoorBuf
                isSprint -> stepSprintIndoorBuf
                else -> stepWalkIndoorBuf
            }
        } else {
            when {
                isCrouch -> stepCrouchBuf
                isSprint -> stepSprintBuf
                else -> stepWalkBuf
            }
        }
        enqueueVoice(buf, if (isCrouch) 0.55f else if (isSprint) 0.92f else 0.72f)
    }

    fun playJump() { if (!isMuted && !isPaused) enqueueVoice(jumpBuf, 0.75f) }
    fun playLand() { if (!isMuted && !isPaused) enqueueVoice(landBuf, 0.85f) }
    fun playDoorToggle(opening: Boolean) { if (!isMuted && !isPaused) enqueueVoice(if (opening) doorOpenBuf else doorCloseBuf, 0.85f) }
    fun playWeaponToggle() { if (!isMuted && !isPaused) enqueueVoice(weaponToggleBuf, 0.80f) }
    fun playSaluteSnap() { if (!isMuted && !isPaused) enqueueVoice(saluteSnapBuf, 0.68f) }

    // Phase 03 SFX triggers
    fun playWeaponShot() { if (!isMuted && !isPaused) enqueueVoice(weaponShotBuf, 0.88f) }
    fun playWeaponReload() { if (!isMuted && !isPaused) enqueueVoice(weaponReloadBuf, 0.82f) }
    fun playVehicleEnterExit() { if (!isMuted && !isPaused) enqueueVoice(vehicleDoorBuf, 0.86f) }
    fun playConsoleBeep() { if (!isMuted && !isPaused) enqueueVoice(consoleBeepBuf, 0.55f) }
    fun playCountdownBeep(isFinal: Boolean) {
        if (!isMuted && !isPaused) enqueueVoice(if (isFinal) countdownFinalBuf else countdownTickBuf, 0.70f)
    }
    fun playLaunchRumble() { if (!isMuted && !isPaused) enqueueVoice(launchRumbleBuf, 0.92f) }
    fun playMaintenanceTool() { if (!isMuted && !isPaused) enqueueVoice(maintenanceToolBuf, 0.72f) }

    // Phase 04 Command Room & Cinematic Audio Cues
    fun playCinematicServoHum() { if (!isMuted && !isPaused) enqueueVoice(cinematicServoBuf, 0.78f) }
    fun playNotificationChime() { if (!isMuted && !isPaused) enqueueVoice(notificationChimeBuf, 0.52f) }

    // Phase 10 Vehicle Air-Brake Hiss & Startup Intro Swell
    fun playVehicleBrakeHiss() { if (!isMuted && !isPaused) enqueueVoice(brakeHissBuf, 0.62f) }
    fun playStartupCinematicSwell() { if (!isMuted && !isPaused) enqueueVoice(startupSwellBuf, 0.68f) }

    /**
     * Controls the dedicated Morning Military Bugle (Reveille) voice.
     * Guaranteed single non-overlapping voice that starts cleanly on transition to true
     * and fades/stops cleanly as soon as the MorningBuglerCoordinator confirms all 8 units are ready.
     */
    fun setBugleCallActive(active: Boolean) {
        if (active && !bugleCallActive) {
            bugleCursor = 0
        }
        bugleCallActive = active
    }

    fun isBugleCallPlaying(): Boolean = bugleCallActive && !isMuted && !isPaused

    private fun enqueueVoice(samples: FloatArray, gain: Float) {
        synchronized(voiceLock) {
            if (activeVoices.size < 16) {
                activeVoices.add(OneShotVoice(samples, 0, gain))
            }
        }
    }

    private fun audioLoop() {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(chunkFrames * 4)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (t: Throwable) {
            Log.w(TAG, "AudioTrack unavailable on device: ${t.message}")
            isRunning = false
            return
        }

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            Log.w(TAG, "AudioTrack created in uninitialized state (${track.state}); disabling procedural audio")
            try {
                track.release()
            } catch (_: Throwable) {
            }
            isRunning = false
            workerThread = null
            return
        }

        val pcmOut = ShortArray(chunkFrames)
        val rng = Random(4219)
        var lpWind = 0f
        var lpWind2 = 0f
        var lpCadence = 0f
        var lpWork = 0f
        var lpKitchen = 0f
        var lpDining = 0f
        var timeSec = 0.0
        var enginePhase = 0.0
        val invSr = 1.0 / sampleRate
        var smoothIndoors = 0f
        var smoothTrain = 0f
        var smoothWork = 0f
        var smoothCtrlRoom = 0f
        var smoothNight = 0f
        var smoothKitchen = 0f
        var smoothDining = 0f
        var smoothHospital = 0f
        var smoothCockpit = 0f
        var smoothEngGain = 0f
        var smoothEngRpm = 0f
        var smoothRain = 0f
        var smoothWindBoost = 0.16f
        var smoothDust = 0f
        var smoothHeli = 0f
        var lpRain = 0f
        var lpHeli = 0f

        try {
            track.play()
            while (isRunning) {
                if (isPaused || isMuted) {
                    pcmOut.fill(0)
                    val written = track.write(pcmOut, 0, pcmOut.size)
                    if (written < 0) {
                        Log.w(TAG, "AudioTrack write error while paused ($written); stopping audio loop")
                        break
                    }
                    Thread.sleep(24)
                    continue
                }

                val targetInd = indoorsFactor
                val targetTrn = trainingProximity
                val targetWrk = workshopProximity
                val targetCtrl = controlRoomFactor
                val targetNight = nightAtmosphereFactor
                val targetKit = kitchenProximity
                val targetDin = diningProximity
                val targetHosp = hospitalProximity
                val targetCockpit = cockpitCabinFactor
                val targetEngGain = if (vehicleEngineActive) 1f else 0f
                val targetEngRpm = (vehicleSpeedNorm * 0.72f + vehicleThrottle * 0.45f).coerceIn(0f, 1f)
                val targetRain = weatherRainFactor
                val targetWind = weatherWindFactor
                val targetDust = weatherDustFactor
                val targetHeli = helicopterRotorFactor

                for (i in 0 until chunkFrames) {
                    timeSec += invSr
                    smoothIndoors += (targetInd - smoothIndoors) * 0.0008f
                    smoothTrain += (targetTrn - smoothTrain) * 0.0008f
                    smoothWork += (targetWrk - smoothWork) * 0.0008f
                    smoothCtrlRoom += (targetCtrl - smoothCtrlRoom) * 0.0010f
                    smoothNight += (targetNight - smoothNight) * 0.0006f
                    smoothKitchen += (targetKit - smoothKitchen) * 0.0010f
                    smoothDining += (targetDin - smoothDining) * 0.0010f
                    smoothHospital += (targetHosp - smoothHospital) * 0.0010f
                    smoothCockpit += (targetCockpit - smoothCockpit) * 0.0015f
                    smoothEngGain += (targetEngGain - smoothEngGain) * 0.0018f
                    smoothEngRpm += (targetEngRpm - smoothEngRpm) * 0.0014f
                    smoothRain += (targetRain - smoothRain) * 0.0009f
                    smoothWindBoost += (targetWind - smoothWindBoost) * 0.0008f
                    smoothDust += (targetDust - smoothDust) * 0.0008f
                    smoothHeli += (targetHeli - smoothHeli) * 0.0012f

                    // 1. Desert wind modulated dynamically by Weather System (muffled indoors & inside vehicle cockpit)
                    val white = rng.nextFloat() * 2f - 1f
                    val gust = 0.55f + 0.45f * sin(timeSec * (0.34 + smoothWindBoost * 0.45)).toFloat() * cos(timeSec * 0.13).toFloat()
                    val cutoff = 0.032f + 0.030f * gust + smoothWindBoost * 0.045f + smoothDust * 0.035f
                    lpWind += (white - lpWind) * cutoff
                    lpWind2 += (lpWind - lpWind2) * (cutoff * 1.4f)
                    val outdoorMask = (1f - smoothIndoors * 0.76f) * (1f - smoothCockpit * 0.65f)
                    val windAmp = (0.042f + 0.032f * gust + smoothWindBoost * 0.068f + smoothDust * 0.042f) * outdoorMask
                    var sample = lpWind2 * windAmp

                    // 1A. Phase 09 Rain Patter Ambience (soft roof patter indoors/cockpit, crisp rainfall outdoors)
                    if (smoothRain > 0.02f) {
                        lpRain += (white - lpRain) * (0.28f - smoothIndoors * 0.15f)
                        val rainHiss = (white * 0.35f + lpRain * 0.65f)
                        val rainMask = 0.25f + 0.75f * outdoorMask
                        sample += rainHiss * smoothRain * 0.075f * rainMask
                    }

                    // 1C. Phase 09 Airfield Helicopter Rotor Thump (positional near airfield during flight)
                    if (smoothHeli > 0.02f) {
                        val bladePulse = 0.5f + 0.5f * sin(timeSec * 2.0 * PI * 11.5).toFloat()
                        lpHeli += (white - lpHeli) * 0.06f
                        val rotorSub = sin(timeSec * 2.0 * PI * 48.0).toFloat() * 0.035f * bladePulse
                        sample += (lpHeli * 0.08f * bladePulse + rotorSub) * smoothHeli * (0.4f + 0.6f * outdoorMask)
                    }

                    // 1B. Phase 06 Subtle Nighttime Desert Crickets (outdoors at night only)
                    if (smoothNight > 0.35f && outdoorMask > 0.25f) {
                        val nightBlend = ((smoothNight - 0.35f) / 0.65f).coerceIn(0f, 1f) * outdoorMask
                        val chirpCycle = timeSec % 2.4
                        val chirpGate = if (chirpCycle < 0.42) sin(chirpCycle * PI / 0.42).toFloat() else 0f
                        val pulseMod = 0.5f + 0.5f * sin(timeSec * 2.0 * PI * 18.0).toFloat()
                        val cricket = sin(timeSec * 2.0 * PI * 3650.0).toFloat() * chirpGate * pulseMod * 0.009f
                        sample += cricket * nightBlend
                    }

                    // 2. Subtle base utility / indoor HVAC hum
                    val hum = sin(timeSec * 2.0 * PI * 58.0).toFloat() * 0.008f +
                        sin(timeSec * 2.0 * PI * 116.0).toFloat() * 0.004f
                    sample += hum * (0.45f + smoothIndoors * 0.85f)

                    // 3. Subtle rhythmic training-ground cadence footsteps near Training Area
                    if (smoothTrain > 0.02f) {
                        val beatPhase = (timeSec * 1.85) % 1.0
                        val env = if (beatPhase < 0.14) exp(-beatPhase * 28.0).toFloat() else 0f
                        lpCadence += (white - lpCadence) * 0.11f
                        sample += lpCadence * env * 0.055f * smoothTrain * (1f - smoothIndoors * 0.65f)
                    }

                    // 4. Positional Motor Pool workshop tool bursts
                    if (smoothWork > 0.02f) {
                        val toolCycle = timeSec % 3.4
                        val toolEnv = if (toolCycle < 0.28) {
                            sin(toolCycle / 0.28 * PI).toFloat() * (0.5f + 0.5f * sin(toolCycle * 85.0).toFloat())
                        } else 0f
                        lpWork += (white - lpWork) * 0.22f
                        sample += lpWork * toolEnv * 0.045f * smoothWork
                    }

                    // 5. Control Room electronic equipment, quiet server hum & occasional non-repetitive computer chirps
                    if (smoothCtrlRoom > 0.02f) {
                        val fanHum = sin(timeSec * 2.0 * PI * 185.0).toFloat() * 0.010f +
                            sin(timeSec * 2.0 * PI * 92.5).toFloat() * 0.007f
                        val pingPhase = timeSec % 3.7
                        val pingEnv = if (pingPhase < 0.14) exp(-pingPhase * 24.0).toFloat() else 0f
                        val pingTone = sin(timeSec * 2.0 * PI * 1240.0).toFloat() * pingEnv * 0.014f
                        val chirpPhase = (timeSec + 1.35) % 6.3
                        val chirpEnv = if (chirpPhase < 0.09) exp(-chirpPhase * 32.0).toFloat() else 0f
                        val chirpTone = sin(timeSec * 2.0 * PI * 1680.0).toFloat() * chirpEnv * 0.011f
                        sample += (fanHum + pingTone + chirpTone) * smoothCtrlRoom
                    }

                    // 5B. Phase 06 Working Military Kitchen (soft sizzling pan & gentle utensil clinks)
                    if (smoothKitchen > 0.02f) {
                        lpKitchen += (white - lpKitchen) * 0.34f
                        val sizzle = (white - lpKitchen) * 0.026f * (0.75f + 0.25f * sin(timeSec * 3.1).toFloat())
                        val clinkPhase = (timeSec + 0.7) % 4.6
                        val clinkEnv = if (clinkPhase < 0.06) exp(-clinkPhase * 55.0).toFloat() else 0f
                        val clink = sin(timeSec * 2.0 * PI * 2480.0).toFloat() * clinkEnv * 0.015f
                        sample += (sizzle + clink) * smoothKitchen
                    }

                    // 5C. Phase 06 Dining Hall soft ambient meal murmur
                    if (smoothDining > 0.02f) {
                        lpDining += (white - lpDining) * 0.065f
                        val murmurMod = 0.6f + 0.4f * sin(timeSec * 2.3).toFloat() * cos(timeSec * 1.1).toFloat()
                        sample += lpDining * 0.032f * murmurMod * smoothDining
                    }

                    // 5D. Phase 06 Quiet Military Hospital clinical ambience & gentle vitals monitor pulse
                    if (smoothHospital > 0.02f) {
                        val pulseCycle = timeSec % 1.25
                        val pulseEnv = if (pulseCycle < 0.065) exp(-pulseCycle * 45.0).toFloat() else 0f
                        val ecgPip = sin(timeSec * 2.0 * PI * 960.0).toFloat() * pulseEnv * 0.0085f
                        sample += ecgPip * smoothHospital
                    }

                    // 6. Responsive Military Vehicle Diesel Engine Rumble & RPM Loop (warmer cabin acoustics in cockpit)
                    if (smoothEngGain > 0.01f) {
                        val baseFreq = 38.0 + smoothEngRpm * 62.0
                        enginePhase += 2.0 * PI * baseFreq * invSr
                        if (enginePhase > 2.0 * PI * 100.0) enginePhase -= 2.0 * PI * 100.0
                        val cabinFilter = 1f - smoothCockpit * 0.42f
                        val piston1 = sin(enginePhase).toFloat() * (0.085f + smoothCockpit * 0.018f)
                        val piston2 = sin(enginePhase * 2.0).toFloat() * 0.050f * cabinFilter
                        val piston3 = sin(enginePhase * 3.0).toFloat() * 0.024f * cabinFilter
                        val chug = 0.85f + 0.15f * sin(enginePhase * 0.5).toFloat()
                        sample += (piston1 + piston2 + piston3) * chug * smoothEngGain * (0.72f + smoothEngRpm * 0.45f)
                    }

                    // 6B. Phase 10 Logistics Loading Dock & Night Security Patrol Ambience
                    if (logisticsLoadingFactor > 0.05f) {
                        val beepCycle = timeSec % 1.45
                        val beepEnv = if (beepCycle < 0.16) sin(beepCycle / 0.16 * PI).toFloat() else 0f
                        val forkliftBeep = sin(timeSec * 2.0 * PI * 1120.0).toFloat() * beepEnv * 0.012f
                        sample += forkliftBeep * logisticsLoadingFactor * outdoorMask
                    }
                    if (nightSecurityFactor > 0.05f) {
                        val radioCycle = (timeSec + 3.1) % 9.5
                        val squelch = if (radioCycle < 0.14) (white * 0.011f * sin(radioCycle / 0.14 * PI).toFloat()) else 0f
                        sample += squelch * nightSecurityFactor * (0.4f + 0.6f * outdoorMask)
                    }

                    // 6C. Dedicated Morning Military Bugle (traditional Reveille) — single non-overlapping looping voice
                    val targetBugleGain = if (bugleCallActive) (0.72f - indoorsFactor * 0.24f) else 0f
                    bugleEnvelopeGain += (targetBugleGain - bugleEnvelopeGain) * 0.0045f
                    if (bugleEnvelopeGain > 0.002f && reveilleBugleBuf.isNotEmpty()) {
                        sample += reveilleBugleBuf[bugleCursor] * bugleEnvelopeGain
                        bugleCursor++
                        if (bugleCursor >= reveilleBugleBuf.size) {
                            bugleCursor = 0
                        }
                    } else if (!bugleCallActive) {
                        bugleCursor = 0
                    }

                    // 7. Mix active one-shot event SFX voices
                    synchronized(voiceLock) {
                        var vIdx = activeVoices.size - 1
                        while (vIdx >= 0) {
                            val v = activeVoices[vIdx]
                            if (v.cursor < v.samples.size) {
                                sample += v.samples[v.cursor++] * v.gain
                            } else {
                                activeVoices.removeAt(vIdx)
                            }
                            vIdx--
                        }
                    }

                    val clamped = (sample * 0.86f).coerceIn(-0.98f, 0.98f)
                    pcmOut[i] = (clamped * 32767f).toInt().toShort()
                }
                val written = track.write(pcmOut, 0, pcmOut.size)
                if (written < 0) {
                    Log.w(TAG, "AudioTrack write error ($written); stopping audio loop")
                    break
                }
            }
        } catch (_: InterruptedException) {
            // Normal shutdown
        } catch (t: Throwable) {
            Log.w(TAG, "Audio loop terminated: ${t.message}")
        } finally {
            isRunning = false
            workerThread = null
            try {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
            } catch (_: Throwable) {
            }
            try {
                track.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun synthFootstep(isSprint: Boolean, isCrouch: Boolean, isIndoors: Boolean): FloatArray {
        val len = (sampleRate * 0.11f).toInt()
        val out = FloatArray(len)
        val rng = Random((if (isSprint) 101 else if (isCrouch) 202 else 303) + if (isIndoors) 500 else 0)
        var lp = 0f
        val freq = if (isIndoors) {
            if (isSprint) 225f else if (isCrouch) 165f else 195f
        } else {
            if (isSprint) 128f else if (isCrouch) 92f else 110f
        }
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * (if (isIndoors) 52f else if (isSprint) 34f else 42f))
            val thud = sin(2.0 * PI * freq * t * (1.0 - t * 2.2)).toFloat() * (if (isIndoors) 0.30f else 0.34f)
            val grit = rng.nextFloat() * 2f - 1f
            lp += (grit - lp) * (if (isIndoors) 0.34f else if (isSprint) 0.24f else 0.15f)
            val tileSnap = if (isIndoors) sin(2.0 * PI * 680.0 * t).toFloat() * exp(-t * 95f) * 0.16f else 0f
            out[i] = (thud + lp * (if (isIndoors) 0.14f else 0.26f) + tileSnap) * env
        }
        return out
    }

    private fun synthJump(): FloatArray {
        val len = (sampleRate * 0.14f).toInt()
        val out = FloatArray(len)
        val rng = Random(404)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = sin((i.toFloat() / len) * PI).toFloat() * exp(-t * 14f)
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.18f
            val rise = sin(2.0 * PI * (120.0 + t * 420.0) * t).toFloat() * 0.14f
            out[i] = (lp * 0.22f + rise) * env
        }
        return out
    }

    private fun synthLand(): FloatArray {
        val len = (sampleRate * 0.16f).toInt()
        val out = FloatArray(len)
        val rng = Random(505)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 24f)
            val thump = sin(2.0 * PI * 76.0 * t).toFloat() * 0.44f
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.16f
            out[i] = (thump + lp * 0.24f) * env
        }
        return out
    }

    private fun synthDoor(opening: Boolean): FloatArray {
        val len = (sampleRate * 0.32f).toInt()
        val out = FloatArray(len)
        val rng = Random(if (opening) 606 else 707)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 8.5f)
            val click = if (t < 0.025f) sin(2.0 * PI * 980.0 * t).toFloat() * exp(-t * 120f) * 0.30f else 0f
            val freq = if (opening) 115.0 + t * 90.0 else 155.0 - t * 110.0
            val body = sin(2.0 * PI * freq * t).toFloat() * 0.14f * env
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.08f
            out[i] = click + body + lp * 0.14f * env
        }
        return out
    }

    private fun synthWeaponClick(): FloatArray {
        val len = (sampleRate * 0.15f).toInt()
        val out = FloatArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val click1 = sin(2.0 * PI * 1150.0 * t).toFloat() * exp(-t * 95f) * 0.25f
            val click2 = if (t > 0.055f) {
                val t2 = t - 0.055f
                sin(2.0 * PI * 780.0 * t2).toFloat() * exp(-t2 * 85f) * 0.22f
            } else 0f
            out[i] = click1 + click2
        }
        return out
    }

    private fun synthWeaponShot(): FloatArray {
        val len = (sampleRate * 0.22f).toInt()
        val out = FloatArray(len)
        val rng = Random(909)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val crack = (rng.nextFloat() * 2f - 1f) * exp(-t * 48f) * 0.62f
            val punch = sin(2.0 * PI * (185.0 * exp(-t * 16.0) + 52.0) * t).toFloat() * exp(-t * 22f) * 0.45f
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.14f
            val echo = lp * exp(-t * 11f) * 0.26f
            out[i] = (crack + punch + echo).coerceIn(-0.95f, 0.95f)
        }
        return out
    }

    private fun synthWeaponReload(): FloatArray {
        val len = (sampleRate * 0.48f).toInt()
        val out = FloatArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            // Mag release click, insert thud, bolt snap
            val c1 = sin(2.0 * PI * 860.0 * t).toFloat() * exp(-t * 80f) * 0.24f
            val c2 = if (t > 0.18f) {
                val t2 = t - 0.18f
                sin(2.0 * PI * 320.0 * t2).toFloat() * exp(-t2 * 55f) * 0.30f
            } else 0f
            val c3 = if (t > 0.34f) {
                val t3 = t - 0.34f
                sin(2.0 * PI * 1340.0 * t3).toFloat() * exp(-t3 * 75f) * 0.28f
            } else 0f
            out[i] = c1 + c2 + c3
        }
        return out
    }

    private fun synthVehicleEnterExit(): FloatArray {
        val len = (sampleRate * 0.24f).toInt()
        val out = FloatArray(len)
        val rng = Random(1111)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val thud = sin(2.0 * PI * 68.0 * t).toFloat() * exp(-t * 22f) * 0.52f
            val latch = sin(2.0 * PI * 640.0 * t).toFloat() * exp(-t * 68f) * 0.22f
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.12f
            out[i] = thud + latch + lp * exp(-t * 18f) * 0.18f
        }
        return out
    }

    private fun synthConsoleBeep(freqHz: Double, durationSec: Float): FloatArray {
        val len = (sampleRate * durationSec).toInt()
        val out = FloatArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = sin((i.toFloat() / len) * PI).toFloat()
            out[i] = (sin(2.0 * PI * freqHz * t).toFloat() * 0.26f +
                sin(2.0 * PI * freqHz * 2.0 * t).toFloat() * 0.06f) * env
        }
        return out
    }

    private fun synthLaunchRumble(): FloatArray {
        val len = (sampleRate * 3.4f).toInt()
        val out = FloatArray(len)
        val rng = Random(1212)
        var lp1 = 0f
        var lp2 = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val attack = (t / 0.35f).coerceIn(0f, 1f)
            val decay = if (t > 2.2f) exp(-(t - 2.2f) * 1.8f) else 1f
            val n = rng.nextFloat() * 2f - 1f
            lp1 += (n - lp1) * 0.065f
            lp2 += (lp1 - lp2) * 0.085f
            val sub = sin(2.0 * PI * (46.0 + t * 8.0) * t).toFloat() * 0.22f
            out[i] = ((lp2 * 1.45f + sub) * attack * decay * 0.58f).coerceIn(-0.92f, 0.92f)
        }
        return out
    }

    private fun synthMaintenanceTool(): FloatArray {
        val len = (sampleRate * 0.34f).toInt()
        val out = FloatArray(len)
        val rng = Random(1313)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            // Rapid pneumatic ratchet clicks (4 metallic pulses)
            val pulsePhase = (t * 14f) % 1f
            val env = if (pulsePhase < 0.35f) exp(-pulsePhase * 18f) else 0f
            val ring = sin(2.0 * PI * 1480.0 * t).toFloat() * 0.22f +
                sin(2.0 * PI * 520.0 * t).toFloat() * 0.14f
            val grit = (rng.nextFloat() * 2f - 1f) * 0.16f
            out[i] = (ring + grit) * env * exp(-t * 2.5f)
        }
        return out
    }

    private fun synthSaluteSnap(): FloatArray {
        val len = (sampleRate * 0.12f).toInt()
        val out = FloatArray(len)
        val rng = Random(808)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 36f)
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.22f
            val crisp = sin(2.0 * PI * 420.0 * t).toFloat() * 0.14f
            out[i] = (lp * 0.20f + crisp) * env
        }
        return out
    }

    private fun synthCinematicServoHum(): FloatArray {
        val len = (sampleRate * 1.85f).toInt()
        val out = FloatArray(len)
        val rng = Random(1414)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = sin((i.toFloat() / len) * PI).toFloat()
            val motor = sin(2.0 * PI * (72.0 + t * 26.0) * t).toFloat() * 0.24f +
                sin(2.0 * PI * (144.0 + t * 52.0) * t).toFloat() * 0.12f
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.08f
            out[i] = (motor + lp * 0.16f) * env * 0.72f
        }
        return out
    }

    private fun synthNotificationChime(): FloatArray {
        val len = (sampleRate * 0.26f).toInt()
        val out = FloatArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val tone1 = if (t < 0.12f) {
                sin(2.0 * PI * 880.0 * t).toFloat() * exp(-t * 24f) * 0.24f
            } else 0f
            val tone2 = if (t >= 0.09f) {
                val t2 = t - 0.09f
                sin(2.0 * PI * 1320.0 * t2).toFloat() * exp(-t2 * 20f) * 0.24f
            } else 0f
            out[i] = tone1 + tone2
        }
        return out
    }

    private fun synthBrakeHiss(): FloatArray {
        val len = (sampleRate * 0.36f).toInt()
        val out = FloatArray(len)
        val rng = Random(1515)
        var lp = 0f
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = (t / 0.025f).coerceIn(0f, 1f) * exp(-t * 8.5f)
            val n = rng.nextFloat() * 2f - 1f
            lp += (n - lp) * 0.42f
            val highPass = n - lp * 0.55f
            out[i] = (highPass * 0.36f * env).coerceIn(-0.8f, 0.8f)
        }
        return out
    }

    private fun synthStartupCinematicSwell(): FloatArray {
        val len = (sampleRate * 4.2f).toInt()
        val out = FloatArray(len)
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = sin((i.toFloat() / len) * PI).toFloat()
            val sub = sin(2.0 * PI * 55.0 * t).toFloat() * 0.22f
            val fifth = sin(2.0 * PI * 82.41 * t).toFloat() * 0.16f
            val oct = sin(2.0 * PI * 110.0 * t).toFloat() * 0.12f
            val shimmer = sin(2.0 * PI * 220.0 * t).toFloat() * 0.05f * (0.5f + 0.5f * sin(t * 1.4).toFloat())
            out[i] = ((sub + fifth + oct + shimmer) * env * 0.72f).coerceIn(-0.85f, 0.85f)
        }
        return out
    }

    /**
     * Synthesizes a recognizable traditional military Reveille brass bugle phrase
     * using harmonic brass overtones (G4=392Hz, C5=523.25Hz, E5=659.25Hz, G5=783.99Hz)
     * with crisp tongued note attacks and subtle parade-ground vibrato.
     */
    private fun synthTraditionalReveilleBugle(): FloatArray {
        val g4 = 392.00
        val c5 = 523.25
        val e5 = 659.25
        val g5 = 783.99
        // Classic Reveille opening motif + call cadence (~5.0s clean phrase before breath rest)
        val notes = arrayOf(
            g4 to 0.14f,
            c5 to 0.24f, e5 to 0.14f, c5 to 0.14f, g4 to 0.24f,
            e5 to 0.24f, c5 to 0.14f, e5 to 0.14f, c5 to 0.14f, g4 to 0.24f,
            e5 to 0.22f, g5 to 0.42f, e5 to 0.18f, c5 to 0.34f,
            0.0 to 0.18f,
            g4 to 0.14f, c5 to 0.24f, e5 to 0.14f, g5 to 0.28f, e5 to 0.16f,
            c5 to 0.20f, e5 to 0.16f, g5 to 0.32f, e5 to 0.18f, c5 to 0.56f,
            0.0 to 0.42f
        )
        var totalSamples = 0
        for ((_, dur) in notes) {
            totalSamples += (sampleRate * dur).toInt().coerceAtLeast(1)
        }
        val out = FloatArray(totalSamples)
        var offset = 0
        for ((freq, dur) in notes) {
            val nSamples = (sampleRate * dur).toInt().coerceAtLeast(1)
            if (freq > 1.0) {
                for (i in 0 until nSamples) {
                    val t = i.toFloat() / sampleRate
                    val attack = (t / 0.018f).coerceIn(0f, 1f)
                    val release = ((dur - t) / 0.032f).coerceIn(0f, 1f)
                    val env = attack * release
                    val vib = 1.0 + 0.0045 * sin(2.0 * PI * 5.2 * t)
                    val f = freq * vib
                    val h1 = sin(2.0 * PI * f * t).toFloat() * 0.42f
                    val h2 = sin(2.0 * PI * f * 2.0 * t).toFloat() * 0.28f
                    val h3 = sin(2.0 * PI * f * 3.0 * t).toFloat() * 0.17f
                    val h4 = sin(2.0 * PI * f * 4.0 * t).toFloat() * 0.08f
                    val h5 = sin(2.0 * PI * f * 5.0 * t).toFloat() * 0.04f
                    val brass = (h1 + h2 + h3 + h4 + h5) * env * 0.52f
                    out[offset + i] = brass.coerceIn(-0.85f, 0.85f)
                }
            }
            offset += nSamples
        }
        return out
    }

    companion object {
        private const val TAG = "BaseAudioEngine"
    }
}
