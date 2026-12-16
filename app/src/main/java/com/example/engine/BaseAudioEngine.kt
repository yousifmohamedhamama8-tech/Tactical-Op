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
 * Generates subtle, grounded military-base atmosphere:
 * - Soft desert wind with slow natural gust modulation
 * - Subtle base ambient air/generator hum + training cadence ambiance near the Training Area
 * - Crisp, understated one-shot SFX: footsteps (walk/sprint/crouch), jump/land,
 *   heavy building door swing, equipment equip/stow click, and military salute snap.
 */
class BaseAudioEngine {

    private val sampleRate = 22050
    private val chunkFrames = 512

    @Volatile var isMuted: Boolean = false
    @Volatile private var isRunning: Boolean = false
    @Volatile private var isPaused: Boolean = false
    @Volatile private var trainingProximity: Float = 0f // 0..1 near Training Area
    @Volatile private var indoorsFactor: Float = 0f     // 0..1 inside enterable buildings

    private var workerThread: Thread? = null

    private data class OneShotVoice(
        val samples: FloatArray,
        var cursor: Int = 0,
        val gain: Float = 1f
    )

    private val voiceLock = Any()
    private val activeVoices = ArrayList<OneShotVoice>(16)

    // Pre-synthesized crisp one-shot PCM buffers
    private val stepWalkBuf = synthFootstep(isSprint = false, isCrouch = false)
    private val stepSprintBuf = synthFootstep(isSprint = true, isCrouch = false)
    private val stepCrouchBuf = synthFootstep(isSprint = false, isCrouch = true)
    private val jumpBuf = synthJump()
    private val landBuf = synthLand()
    private val doorOpenBuf = synthDoor(opening = true)
    private val doorCloseBuf = synthDoor(opening = false)
    private val weaponToggleBuf = synthWeaponClick()
    private val saluteSnapBuf = synthSaluteSnap()

    fun setEnvironmentState(trainingFactor: Float, isIndoors: Boolean) {
        trainingProximity = trainingFactor.coerceIn(0f, 1f)
        indoorsFactor = if (isIndoors) 1f else 0f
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

    fun pause() {
        isPaused = true
    }

    fun resume() {
        isPaused = false
    }

    fun release() {
        isRunning = false
        workerThread?.interrupt()
        workerThread = null
    }

    fun playFootstep(isSprint: Boolean, isCrouch: Boolean) {
        if (isMuted || isPaused) return
        val buf = when {
            isCrouch -> stepCrouchBuf
            isSprint -> stepSprintBuf
            else -> stepWalkBuf
        }
        enqueueVoice(buf, if (isCrouch) 0.55f else if (isSprint) 0.92f else 0.72f)
    }

    fun playJump() {
        if (isMuted || isPaused) return
        enqueueVoice(jumpBuf, 0.75f)
    }

    fun playLand() {
        if (isMuted || isPaused) return
        enqueueVoice(landBuf, 0.85f)
    }

    fun playDoorToggle(opening: Boolean) {
        if (isMuted || isPaused) return
        enqueueVoice(if (opening) doorOpenBuf else doorCloseBuf, 0.85f)
    }

    fun playWeaponToggle() {
        if (isMuted || isPaused) return
        enqueueVoice(weaponToggleBuf, 0.80f)
    }

    fun playSaluteSnap() {
        if (isMuted || isPaused) return
        enqueueVoice(saluteSnapBuf, 0.68f)
    }

    private fun enqueueVoice(samples: FloatArray, gain: Float) {
        synchronized(voiceLock) {
            if (activeVoices.size < 12) {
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

        val pcmOut = ShortArray(chunkFrames)
        val rng = Random(4219)
        var lpWind = 0f
        var lpWind2 = 0f
        var lpCadence = 0f
        var timeSec = 0.0
        val invSr = 1.0 / sampleRate
        var smoothIndoors = 0f
        var smoothTrain = 0f

        try {
            track.play()
            while (isRunning) {
                if (isPaused || isMuted) {
                    pcmOut.fill(0)
                    track.write(pcmOut, 0, pcmOut.size)
                    Thread.sleep(24)
                    continue
                }

                val targetInd = indoorsFactor
                val targetTrn = trainingProximity

                for (i in 0 until chunkFrames) {
                    timeSec += invSr
                    smoothIndoors += (targetInd - smoothIndoors) * 0.0008f
                    smoothTrain += (targetTrn - smoothTrain) * 0.0008f

                    // 1. Soft desert wind (two-pole low-pass filtered noise with slow gust LFO)
                    val white = rng.nextFloat() * 2f - 1f
                    val gust = 0.55f + 0.45f * sin(timeSec * 0.34).toFloat() * cos(timeSec * 0.13).toFloat()
                    val cutoff = 0.035f + 0.030f * gust
                    lpWind += (white - lpWind) * cutoff
                    lpWind2 += (lpWind - lpWind2) * (cutoff * 1.4f)
                    val windAmp = (0.048f + 0.032f * gust) * (1f - smoothIndoors * 0.72f)
                    var sample = lpWind2 * windAmp

                    // 2. Very subtle base ambient low utility hum (stronger softly indoors/air-conditioning)
                    val hum = sin(timeSec * 2.0 * PI * 58.0).toFloat() * 0.008f +
                        sin(timeSec * 2.0 * PI * 116.0).toFloat() * 0.004f
                    sample += hum * (0.45f + smoothIndoors * 0.85f)

                    // 3. Subtle rhythmic training-ground cadence footsteps ambience when near Training Area
                    if (smoothTrain > 0.02f) {
                        val beatPhase = (timeSec * 1.85) % 1.0
                        val env = if (beatPhase < 0.14) exp(-beatPhase * 28.0).toFloat() else 0f
                        lpCadence += (white - lpCadence) * 0.11f
                        sample += lpCadence * env * 0.055f * smoothTrain * (1f - smoothIndoors * 0.65f)
                    }

                    // 4. Mix active one-shot event SFX voices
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

                    val clamped = (sample * 0.85f).coerceIn(-0.98f, 0.98f)
                    pcmOut[i] = (clamped * 32767f).toInt().toShort()
                }
                track.write(pcmOut, 0, pcmOut.size)
            }
        } catch (_: InterruptedException) {
            // Normal shutdown
        } catch (t: Throwable) {
            Log.w(TAG, "Audio loop terminated: ${t.message}")
        } finally {
            try {
                track.stop()
                track.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun synthFootstep(isSprint: Boolean, isCrouch: Boolean): FloatArray {
        val len = (sampleRate * 0.11f).toInt()
        val out = FloatArray(len)
        val rng = Random(if (isSprint) 101 else if (isCrouch) 202 else 303)
        var lp = 0f
        val freq = if (isSprint) 128f else if (isCrouch) 92f else 110f
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * (if (isSprint) 34f else 42f))
            val thud = sin(2.0 * PI * freq * t * (1.0 - t * 2.5)).toFloat() * 0.34f
            val grit = rng.nextFloat() * 2f - 1f
            lp += (grit - lp) * (if (isSprint) 0.24f else 0.15f)
            out[i] = (thud + lp * 0.26f) * env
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
            // Metallic latch click at start + low mechanical swing resonance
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

    companion object {
        private const val TAG = "BaseAudioEngine"
    }
}
