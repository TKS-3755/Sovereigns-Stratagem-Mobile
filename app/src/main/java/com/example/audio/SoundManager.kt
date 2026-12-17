package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import kotlin.math.PI
import kotlin.math.sin

/**
 * High-performance Sound Manager using Android's SoundPool for zero-latency audio playback.
 * Synthesizes crisp PCM waveform cues and loads them into SoundPool memory buffers for:
 * - Unit placement & moves
 * - Tactical captures
 * - Turn transitions
 * - Draft seal deployments & special abilities
 * - Check alerts & Victory celebrations
 * - Turn clock countdown & warnings
 */
object SoundManager {
    private const val TAG = "SoundManager"
    private const val SAMPLE_RATE = 22050

    private val audioScope = CoroutineScope(Dispatchers.Default)

    private var soundPool: SoundPool? = null
    private var isMuted = false
    private var isInitialized = false

    // SoundPool Sound IDs
    private var soundPlacementId: Int = 0
    private var soundCaptureId: Int = 0
    private var soundTurnTransitionId: Int = 0
    private var soundDraftId: Int = 0
    private var soundSpecialId: Int = 0
    private var soundCheckId: Int = 0
    private var soundVictoryId: Int = 0
    private var soundTickId: Int = 0
    private var soundWarningId: Int = 0

    fun init(context: Context) {
        if (isInitialized) return
        try {
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val pool = SoundPool.Builder()
                .setMaxStreams(8)
                .setAudioAttributes(audioAttributes)
                .build()

            soundPool = pool
            isInitialized = true

            audioScope.launch {
                try {
                    val cacheDir = context.cacheDir
                    soundPlacementId = loadSynthesizedSound(pool, cacheDir, "place.wav") {
                        generateTone(frequency = 480.0, durationMs = 65, volume = 0.5f, decay = true)
                    }
                    soundCaptureId = loadSynthesizedSound(pool, cacheDir, "capture.wav") {
                        generateDualTone(f1 = 260.0, f2 = 580.0, durationMs = 110, volume = 0.75f)
                    }
                    soundTurnTransitionId = loadSynthesizedSound(pool, cacheDir, "turn.wav") {
                        generateHarmonicChord(listOf(523.25, 659.25), durationMs = 120, volume = 0.45f)
                    }
                    soundDraftId = loadSynthesizedSound(pool, cacheDir, "draft.wav") {
                        generateHarmonicChord(listOf(349.23, 440.0, 698.46), durationMs = 170, volume = 0.55f)
                    }
                    soundSpecialId = loadSynthesizedSound(pool, cacheDir, "special.wav") {
                        generateSweep(startFreq = 380.0, endFreq = 920.0, durationMs = 150, volume = 0.6f)
                    }
                    soundCheckId = loadSynthesizedSound(pool, cacheDir, "check.wav") {
                        generateDualTone(f1 = 520.0, f2 = 780.0, durationMs = 190, volume = 0.75f)
                    }
                    soundVictoryId = loadSynthesizedSound(pool, cacheDir, "victory.wav") {
                        generateVictoryFanfare()
                    }
                    soundTickId = loadSynthesizedSound(pool, cacheDir, "tick.wav") {
                        generateTone(frequency = 880.0, durationMs = 30, volume = 0.25f, decay = true)
                    }
                    soundWarningId = loadSynthesizedSound(pool, cacheDir, "warning.wav") {
                        generateTone(frequency = 960.0, durationMs = 70, volume = 0.5f, decay = true)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "SoundPool sample initialization fallback to direct track", e)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize SoundPool", e)
        }
    }

    fun setMuted(muted: Boolean) {
        isMuted = muted
    }

    fun isMuted(): Boolean = isMuted

    /**
     * Audio Cue for Unit Placement or standard moves
     */
    fun playUnitPlacement() {
        if (isMuted) return
        if (soundPlacementId > 0 && playFromPool(soundPlacementId, 0.7f)) return
        audioScope.launch {
            playDirectTone(frequency = 480.0, durationMs = 65, volume = 0.5f, decay = true)
        }
    }

    fun playMove() = playUnitPlacement()

    /**
     * Audio Cue for Piece Captures
     */
    fun playCapture() {
        if (isMuted) return
        if (soundCaptureId > 0 && playFromPool(soundCaptureId, 0.9f)) return
        audioScope.launch {
            playDirectDualTone(f1 = 260.0, f2 = 580.0, durationMs = 110, volume = 0.75f)
        }
    }

    /**
     * Audio Cue for Turn Transitions
     */
    fun playTurnTransition() {
        if (isMuted) return
        if (soundTurnTransitionId > 0 && playFromPool(soundTurnTransitionId, 0.6f)) return
        audioScope.launch {
            playDirectHarmonic(listOf(523.25, 659.25), durationMs = 120, volume = 0.45f)
        }
    }

    /**
     * Audio Cue for Treasury Draft / Mercenary Deployment
     */
    fun playDraft() {
        if (isMuted) return
        if (soundDraftId > 0 && playFromPool(soundDraftId, 0.75f)) return
        audioScope.launch {
            playDirectHarmonic(listOf(349.23, 440.0, 698.46), durationMs = 170, volume = 0.55f)
        }
    }

    /**
     * Audio Cue for Hero/Mercenary Special Abilities
     */
    fun playSpecialAbility() {
        if (isMuted) return
        if (soundSpecialId > 0 && playFromPool(soundSpecialId, 0.8f)) return
        audioScope.launch {
            playDirectSweep(startFreq = 380.0, endFreq = 920.0, durationMs = 150, volume = 0.6f)
        }
    }

    /**
     * Audio Cue for Check Alert
     */
    fun playCheck() {
        if (isMuted) return
        if (soundCheckId > 0 && playFromPool(soundCheckId, 0.95f)) return
        audioScope.launch {
            playDirectDualTone(f1 = 520.0, f2 = 780.0, durationMs = 190, volume = 0.75f)
        }
    }

    /**
     * Audio Cue for Victory Fanfare
     */
    fun playVictory() {
        if (isMuted) return
        if (soundVictoryId > 0 && playFromPool(soundVictoryId, 1.0f)) return
        audioScope.launch {
            val notes = listOf(440.0, 554.37, 659.25, 880.0)
            for (note in notes) {
                playDirectTone(note, 120, 0.6f, decay = true)
                kotlinx.coroutines.delay(80)
            }
        }
    }

    /**
     * Audio Cue for Turn Clock Ticking
     */
    fun playTimerTick() {
        if (isMuted) return
        if (soundTickId > 0 && playFromPool(soundTickId, 0.4f)) return
        audioScope.launch {
            playDirectTone(frequency = 880.0, durationMs = 30, volume = 0.25f, decay = true)
        }
    }

    /**
     * Audio Cue for Low-Time Warning Siren
     */
    fun playTimerWarning() {
        if (isMuted) return
        if (soundWarningId > 0 && playFromPool(soundWarningId, 0.75f)) return
        audioScope.launch {
            playDirectTone(frequency = 960.0, durationMs = 70, volume = 0.5f, decay = true)
        }
    }

    private fun playFromPool(soundId: Int, volume: Float): Boolean {
        val pool = soundPool ?: return false
        val streamId = pool.play(soundId, volume, volume, 1, 0, 1.0f)
        return streamId != 0
    }

    private fun loadSynthesizedSound(
        pool: SoundPool,
        dir: File,
        filename: String,
        generator: () -> ShortArray
    ): Int {
        val file = File(dir, filename)
        val pcm = generator()
        writeWavFile(file, pcm, SAMPLE_RATE)
        return pool.load(file.absolutePath, 1)
    }

    // --- Waveform Synthesis ---

    private fun generateTone(frequency: Double, durationMs: Int, volume: Float, decay: Boolean): ShortArray {
        val numSamples = (durationMs * SAMPLE_RATE) / 1000
        val buffer = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val time = i.toDouble() / SAMPLE_RATE
            val envelope = if (decay) (1.0 - (i.toDouble() / numSamples)) else 1.0
            val sample = (sin(2.0 * PI * frequency * time) * Short.MAX_VALUE * volume * envelope).toInt()
            buffer[i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buffer
    }

    private fun generateDualTone(f1: Double, f2: Double, durationMs: Int, volume: Float): ShortArray {
        val numSamples = (durationMs * SAMPLE_RATE) / 1000
        val buffer = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val time = i.toDouble() / SAMPLE_RATE
            val decay = 1.0 - (i.toDouble() / numSamples)
            val s1 = sin(2.0 * PI * f1 * time)
            val s2 = sin(2.0 * PI * f2 * time)
            val sample = ((s1 + s2) * 0.5 * Short.MAX_VALUE * volume * decay).toInt()
            buffer[i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buffer
    }

    private fun generateSweep(startFreq: Double, endFreq: Double, durationMs: Int, volume: Float): ShortArray {
        val numSamples = (durationMs * SAMPLE_RATE) / 1000
        val buffer = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val progress = i.toDouble() / numSamples
            val freq = startFreq + (endFreq - startFreq) * progress
            val time = i.toDouble() / SAMPLE_RATE
            val decay = 1.0 - (progress * 0.35)
            val sample = (sin(2.0 * PI * freq * time) * Short.MAX_VALUE * volume * decay).toInt()
            buffer[i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buffer
    }

    private fun generateHarmonicChord(freqs: List<Double>, durationMs: Int, volume: Float): ShortArray {
        val numSamples = (durationMs * SAMPLE_RATE) / 1000
        val buffer = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val time = i.toDouble() / SAMPLE_RATE
            val decay = 1.0 - (i.toDouble() / numSamples)
            var sum = 0.0
            for (f in freqs) {
                sum += sin(2.0 * PI * f * time)
            }
            val sample = ((sum / freqs.size) * Short.MAX_VALUE * volume * decay).toInt()
            buffer[i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buffer
    }

    private fun generateVictoryFanfare(): ShortArray {
        val notes = listOf(440.0, 554.37, 659.25, 880.0)
        val noteDuration = 100
        val pauseDuration = 30
        val totalMs = (noteDuration + pauseDuration) * notes.size
        val totalSamples = (totalMs * SAMPLE_RATE) / 1000
        val buffer = ShortArray(totalSamples)
        var offset = 0

        for (freq in notes) {
            val tone = generateTone(freq, noteDuration, 0.6f, decay = true)
            System.arraycopy(tone, 0, buffer, offset, tone.size)
            offset += tone.size + (pauseDuration * SAMPLE_RATE) / 1000
        }
        return buffer
    }

    // --- Direct Fallback Playback ---

    private fun playDirectTone(frequency: Double, durationMs: Int, volume: Float, decay: Boolean) {
        val buffer = generateTone(frequency, durationMs, volume, decay)
        writeAndPlay(buffer)
    }

    private fun playDirectDualTone(f1: Double, f2: Double, durationMs: Int, volume: Float) {
        val buffer = generateDualTone(f1, f2, durationMs, volume)
        writeAndPlay(buffer)
    }

    private fun playDirectSweep(startFreq: Double, endFreq: Double, durationMs: Int, volume: Float) {
        val buffer = generateSweep(startFreq, endFreq, durationMs, volume)
        writeAndPlay(buffer)
    }

    private fun playDirectHarmonic(freqs: List<Double>, durationMs: Int, volume: Float) {
        val buffer = generateHarmonicChord(freqs, durationMs, volume)
        writeAndPlay(buffer)
    }

    private fun writeAndPlay(buffer: ShortArray) {
        try {
            val audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(buffer.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            audioTrack.write(buffer, 0, buffer.size)
            audioTrack.play()
        } catch (_: Exception) {}
    }

    // --- WAV File Header Writer ---

    private fun writeWavFile(file: File, pcmData: ShortArray, sampleRate: Int) {
        val totalAudioLen = pcmData.size * 2L
        val totalDataLen = totalAudioLen + 36
        val byteRate = 16 * sampleRate * 1 / 8

        val out = FileOutputStream(file)
        val header = ByteArray(44)

        // RIFF/WAVE header
        header[0] = 'R'.code.toByte()
        header[1] = 'I'.code.toByte()
        header[2] = 'F'.code.toByte()
        header[3] = 'F'.code.toByte()
        header[4] = (totalDataLen and 0xff).toByte()
        header[5] = ((totalDataLen shr 8) and 0xff).toByte()
        header[6] = ((totalDataLen shr 16) and 0xff).toByte()
        header[7] = ((totalDataLen shr 24) and 0xff).toByte()
        header[8] = 'W'.code.toByte()
        header[9] = 'A'.code.toByte()
        header[10] = 'V'.code.toByte()
        header[11] = 'E'.code.toByte()
        header[12] = 'f'.code.toByte() // 'fmt ' chunk
        header[13] = 'm'.code.toByte()
        header[14] = 't'.code.toByte()
        header[15] = ' '.code.toByte()
        header[16] = 16 // 4 bytes: size of 'fmt ' chunk
        header[17] = 0
        header[18] = 0
        header[19] = 0
        header[20] = 1 // format = 1 (PCM)
        header[21] = 0
        header[22] = 1 // channels = 1 (Mono)
        header[23] = 0
        header[24] = (sampleRate and 0xff).toByte()
        header[25] = ((sampleRate shr 8) and 0xff).toByte()
        header[26] = ((sampleRate shr 16) and 0xff).toByte()
        header[27] = ((sampleRate shr 24) and 0xff).toByte()
        header[28] = (byteRate and 0xff).toByte()
        header[29] = ((byteRate shr 8) and 0xff).toByte()
        header[30] = ((byteRate shr 16) and 0xff).toByte()
        header[31] = ((byteRate shr 24) and 0xff).toByte()
        header[32] = 2 // block align
        header[33] = 0
        header[34] = 16 // bits per sample
        header[35] = 0
        header[36] = 'd'.code.toByte()
        header[37] = 'a'.code.toByte()
        header[38] = 't'.code.toByte()
        header[39] = 'a'.code.toByte()
        header[40] = (totalAudioLen and 0xff).toByte()
        header[41] = ((totalAudioLen shr 8) and 0xff).toByte()
        header[42] = ((totalAudioLen shr 16) and 0xff).toByte()
        header[43] = ((totalAudioLen shr 24) and 0xff).toByte()

        out.write(header, 0, 44)

        // Write PCM bytes (little-endian)
        val pcmBytes = ByteArray(pcmData.size * 2)
        for (i in pcmData.indices) {
            val sample = pcmData[i].toInt()
            pcmBytes[i * 2] = (sample and 0xFF).toByte()
            pcmBytes[i * 2 + 1] = ((sample shr 8) and 0xFF).toByte()
        }
        out.write(pcmBytes)
        out.close()
    }
}
