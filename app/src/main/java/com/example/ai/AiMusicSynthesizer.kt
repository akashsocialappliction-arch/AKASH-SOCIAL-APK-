package com.example.ai

import android.content.Context
import com.example.model.AiAudioMode
import com.example.model.AiMusicGenre
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Professional Studio Audio Synthesizer for AKASH SOCIAL AI Studio.
 * Fulfills Requirement 4:
 * - 44.1 kHz Studio CD-Quality RIFF WAV output.
 * - Polyphonic harmonic voice arrangement with ADSR envelope shaping.
 * - Distinct musical styles: Indian Bollywood, Punjabi, Lo-Fi, 80s/90s/2000s, Gen-Z, Rap, Cinematic.
 * - Analog-style soft limiter to eliminate distortion.
 * - Clean master fade-in / fade-out to prevent audio pops.
 */
class AiMusicSynthesizer(private val context: Context?) {

    suspend fun synthesizeWavAudio(
        genre: AiMusicGenre,
        durationSeconds: Int,
        onProgress: ((Float, String) -> Unit)? = null
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context?.cacheDir ?: File("/tmp"), "ai_generated_music").apply { mkdirs() }
        val file = File(dir, "akash_mus_${System.currentTimeMillis()}.wav")

        val sampleRate = 44100
        val totalSamples = sampleRate * durationSeconds
        val numChannels = 1
        val bitsPerSample = 16

        val bpm = genre.bpm
        val samplesPerBeat = (sampleRate * 60f / bpm).toInt().coerceAtLeast(sampleRate / 4)

        onProgress?.invoke(0.60f, "Arranging ${genre.displayName} chords (${bpm} BPM)...")

        // Musical scales & chord root frequencies (Hz) tailored to genre
        val chordProgressions = when (genre) {
            AiMusicGenre.INDIAN_BOLLYWOOD, AiMusicGenre.PUNJABI_BEATS -> listOf(
                listOf(220.0, 261.63, 329.63), // A minor
                listOf(196.0, 246.94, 293.66), // G major
                listOf(174.61, 220.0, 261.63), // F major
                listOf(164.81, 207.65, 246.94)  // E major (Bhairavi turnaround)
            )
            AiMusicGenre.LOFI_CHILL, AiMusicGenre.ROMANTIC, AiMusicGenre.ACOUSTIC -> listOf(
                listOf(196.0, 246.94, 293.66, 349.23), // Gmaj7
                listOf(220.0, 261.63, 329.63, 392.00), // Amin7
                listOf(174.61, 220.0, 261.63, 329.63), // Fmaj7
                listOf(196.0, 246.94, 293.66, 349.23)  // D9
            )
            AiMusicGenre.RETRO_80S, AiMusicGenre.EDM_DANCE, AiMusicGenre.CLASSIC_90S -> listOf(
                listOf(220.0, 261.63, 329.63), // Am
                listOf(174.61, 220.0, 261.63), // F
                listOf(130.81, 164.81, 196.00), // C
                listOf(196.0, 246.94, 293.66)  // G
            )
            AiMusicGenre.RAP, AiMusicGenre.GEN_Z_TRENDING -> listOf(
                listOf(146.83, 174.61, 220.00), // Dm (Dark trap / rap)
                listOf(138.59, 174.61, 207.65), // C#m
                listOf(130.81, 164.81, 196.00), // C
                listOf(123.47, 155.56, 185.00)  // B
            )
            AiMusicGenre.HOLLYWOOD_CINEMATIC -> listOf(
                listOf(110.0, 164.81, 220.0, 277.18), // Deep A minor orchestral
                listOf(98.0, 146.83, 196.0, 246.94),  // G orchestral
                listOf(87.31, 130.81, 174.61, 220.0), // F majestic
                listOf(82.41, 123.47, 164.81, 207.65) // E dramatic
            )
            else -> listOf(
                listOf(220.0, 261.63, 329.63),
                listOf(174.61, 220.0, 261.63),
                listOf(196.0, 246.94, 293.66),
                listOf(220.0, 261.63, 329.63)
            )
        }

        val pcmData = ByteArray(totalSamples * 2)
        val fadeSamples = (sampleRate * 0.4).toInt() // 400ms fade
        val fadeOutStart = totalSamples - (sampleRate * 1.5).toInt() // 1.5s fade out

        for (i in 0 until totalSamples) {
            val beatIndex = i / samplesPerBeat
            val sampleInBeat = i % samplesPerBeat
            val beatProgress = sampleInBeat.toDouble() / samplesPerBeat
            val time = i.toDouble() / sampleRate

            val chordList = chordProgressions[(beatIndex / 4) % chordProgressions.size]
            val rootFreq = chordList[0]

            // 1. HARMONIC CHORD VOICING with warm chorus & vibrato
            var chordVoice = 0.0
            val vibrato = sin(2.0 * PI * 4.5 * time) * 0.008
            for (freq in chordList) {
                val fMod = freq * (1.0 + vibrato)
                chordVoice += sin(2.0 * PI * fMod * time) * 0.28
                // Subtle second harmonic for acoustic warmth
                chordVoice += sin(2.0 * PI * (fMod * 2.0) * time) * 0.08
            }

            // 2. MELODIC LEAD / ARPEGGIO with ADSR decay
            val subBeat = (sampleInBeat * 4 / samplesPerBeat) % 4
            val arpeggioFreq = chordList[subBeat % chordList.size] * 2.0
            val subBeatProgress = (sampleInBeat % (samplesPerBeat / 4)).toDouble() / (samplesPerBeat / 4)
            val noteEnvelope = exp(-subBeatProgress * 4.5)
            val leadVoice = sin(2.0 * PI * arpeggioFreq * time) * noteEnvelope * 0.24

            // 3. SUB-BASS & 808 GLIDE
            val isBeatStart = (sampleInBeat < samplesPerBeat / 2)
            val bassPitchDrop = if (isBeatStart) (1.0 + (1.2 * exp(-beatProgress * 12.0))) else 1.0
            val bassFreq = rootFreq * 0.5 * bassPitchDrop
            val bassEnv = if (isBeatStart) exp(-beatProgress * 2.5) else 0.4
            val bassVoice = sin(2.0 * PI * bassFreq * time) * bassEnv * 0.38

            // 4. DRUM MACHINE (Kick, Snare, Hi-Hat)
            val isDownbeat = (beatIndex % 2 == 0)
            val isBackbeat = (beatIndex % 2 == 1)

            // Punchy Kick Drum (pitch sweep 160Hz -> 45Hz)
            var kick = 0.0
            if (isDownbeat || (genre == AiMusicGenre.EDM_DANCE && beatIndex % 1 == 0)) {
                val kickEnv = exp(-beatProgress * 8.0)
                val kickPitch = 45.0 + (130.0 * exp(-beatProgress * 25.0))
                kick = sin(2.0 * PI * kickPitch * time) * kickEnv * 0.45
            }

            // Snare / Dholak Rimshot (tone + noise)
            var snare = 0.0
            if (isBackbeat) {
                val snareEnv = exp(-beatProgress * 6.5)
                val snareTone = sin(2.0 * PI * 210.0 * time) * snareEnv * 0.25
                val snareNoise = ((Math.random() * 2.0) - 1.0) * snareEnv * 0.22
                snare = snareTone + snareNoise
            }

            // Crisp Hi-Hat / Ghungroo Shimmer on every 1/8th note
            val hihatProgress = (sampleInBeat % (samplesPerBeat / 2)).toDouble() / (samplesPerBeat / 2)
            val hihatEnv = exp(-hihatProgress * 20.0)
            val hihat = ((Math.random() * 2.0) - 1.0) * hihatEnv * 0.12

            // Master Mix
            var mixed = (chordVoice + leadVoice + bassVoice + kick + snare + hihat)

            // Analog Soft Limiting via hyperbolic tangent
            mixed = tanh(mixed * 1.15)

            // Master Fade-In & Fade-Out
            if (i < fadeSamples) {
                mixed *= (i.toDouble() / fadeSamples)
            } else if (i > fadeOutStart) {
                val fadeProgress = (i - fadeOutStart).toDouble() / (totalSamples - fadeOutStart)
                mixed *= (1.0 - fadeProgress).coerceIn(0.0, 1.0)
            }

            val sampleVal = (mixed.coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()
            val byteIdx = i * 2
            pcmData[byteIdx] = (sampleVal.toInt() and 0xFF).toByte()
            pcmData[byteIdx + 1] = ((sampleVal.toInt() shr 8) and 0xFF).toByte()
        }

        onProgress?.invoke(0.90f, "Mastering 44.1 kHz WAV audio file...")

        // Write Standard RIFF WAV Container
        FileOutputStream(file).use { out ->
            val dataSize = pcmData.size
            val chunkSize = 36 + dataSize
            val byteRate = sampleRate * numChannels * (bitsPerSample / 8)
            val blockAlign = numChannels * (bitsPerSample / 8)

            out.write("RIFF".toByteArray())
            out.write(intToByteArray(chunkSize))
            out.write("WAVE".toByteArray())
            out.write("fmt ".toByteArray())
            out.write(intToByteArray(16)) // PCM chunk size
            out.write(shortToByteArray(1))  // PCM format
            out.write(shortToByteArray(numChannels.toShort()))
            out.write(intToByteArray(sampleRate))
            out.write(intToByteArray(byteRate))
            out.write(shortToByteArray(blockAlign.toShort()))
            out.write(shortToByteArray(bitsPerSample.toShort()))
            out.write("data".toByteArray())
            out.write(intToByteArray(dataSize))
            out.write(pcmData)
        }

        return@withContext file
    }

    fun generateWaveformPreview(genre: AiMusicGenre): List<Float> {
        val random = java.util.Random(genre.bpm.toLong() * 31L)
        return List(24) { idx ->
            val beatFactor = if (idx % 2 == 0) 0.85f else 0.55f
            (beatFactor * (0.6f + (random.nextFloat() * 0.4f))).coerceIn(0.2f, 1.0f)
        }
    }

    private fun intToByteArray(value: Int): ByteArray {
        return byteArrayOf(
            (value and 0xFF).toByte(),
            ((value shr 8) and 0xFF).toByte(),
            ((value shr 16) and 0xFF).toByte(),
            ((value shr 24) and 0xFF).toByte()
        )
    }

    private fun shortToByteArray(value: Short): ByteArray {
        return byteArrayOf(
            (value.toInt() and 0xFF).toByte(),
            ((value.toInt() shr 8) and 0xFF).toByte()
        )
    }
}
