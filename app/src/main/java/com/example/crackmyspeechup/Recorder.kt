package com.example.crackmyspeechup

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import kotlin.concurrent.thread
import kotlin.math.log10
import kotlin.math.sqrt

const val SAMPLE_RATE = 16_000

interface AudioSource {
    /** Returns false if the microphone cannot be used. */
    fun start(): Boolean

    /** False if Android stopped giving this app sound, for example during a phone call. */
    val capturing: Boolean

    /** How loud the last moment was, from 0 to 1. */
    val level: Float

    /** Returns everything recorded as 16 kHz mono, or an empty array if nothing is being recorded. */
    fun stop(): ShortArray
}

/**
 * How loud the first [n] samples are: 0 is a quiet room, 1 is shouting into the phone. Android asks phone makers to set
 * this microphone so that 90 dB gives an amplitude of about 2500, so the result is similar on different phones.
 */
fun loudness(samples: ShortArray, n: Int): Float {
    var sum = 0.0
    for (i in 0 until n) sum += samples[i] * samples[i].toDouble()
    val amplitude = sqrt(sum / n).coerceAtLeast(1.0)
    val decibels = 90 + 20 * log10(amplitude / 2_500)
    return ((decibels - 50) / 50).toFloat().coerceIn(0f, 1f)
}

/** Records the microphone into memory. Audio is never written to disk. */
class Recorder : AudioSource {
    private class Session(val record: AudioRecord) {
        val chunks = mutableListOf<ShortArray>()
        @Volatile var running = true
        @Volatile var level = 0f
        val reader = thread(name = "recorder") {
            val buffer = ShortArray(SAMPLE_RATE / 20)
            while (running) {
                val n = record.read(buffer, 0, buffer.size)
                if (n < 0) break // the microphone was lost: keep what was recorded
                if (n > 0) {
                    chunks += buffer.copyOf(n)
                    level = loudness(buffer, n)
                }
            }
        }
    }

    private var session: Session? = null

    override val capturing: Boolean
        get() {
            val session = session ?: return false
            val silenced = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                session.record.activeRecordingConfiguration?.isClientSilenced == true
            return session.reader.isAlive && !silenced
        }

    override val level get() = session?.level ?: 0f

    @SuppressLint("MissingPermission") // MainActivity asks before recording. Without permission, the state check fails.
    override fun start(): Boolean {
        val format = AudioFormat.ENCODING_PCM_16BIT
        val minimum = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, format)
        if (minimum <= 0) return false
        val record = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, format,
            maxOf(minimum, SAMPLE_RATE * 2), // one second, so a busy phone does not drop audio
        )
        if (record.state == AudioRecord.STATE_INITIALIZED) {
            try {
                record.startRecording()
            } catch (_: IllegalStateException) {
                // checked below
            }
            if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                session = Session(record)
                return true
            }
        }
        record.release()
        return false
    }

    override fun stop(): ShortArray {
        val ended = session ?: return ShortArray(0)
        session = null
        ended.running = false
        ended.reader.join()
        ended.record.stop()
        ended.record.release()
        val all = ShortArray(ended.chunks.sumOf { it.size })
        var position = 0
        for (chunk in ended.chunks) {
            chunk.copyInto(all, position)
            position += chunk.size
        }
        return all
    }
}
