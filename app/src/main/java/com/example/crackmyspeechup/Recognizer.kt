package com.example.crackmyspeechup

import android.content.Context
import android.util.Log
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.util.concurrent.Executors

/** Implemented in native/src/lib.rs. Failures are thrown as RuntimeException. */
internal object NativeAsr {
    init {
        System.loadLibrary("speech_native")
    }

    external fun load(asr: ByteArray, vad: ByteArray): Long
    external fun transcribe(handle: Long, pcm: ShortArray, lang: String): String
    external fun free(handle: Long)
}

/** Offline speech recognition. The models are loaded on first use and stay in memory until [close]. */
class Recognizer(context: Context) : Closeable {
    private val assets = context.applicationContext.assets
    private val executor = Executors.newSingleThreadExecutor()
    private val thread = executor.asCoroutineDispatcher()
    private var handle = 0L // used only on [thread]

    /** [pcm] is 16 kHz mono. Returns an empty string if there is no speech. */
    suspend fun recognize(pcm: ShortArray, lang: String): String = withContext(thread) {
        try {
            if (handle == 0L) handle = NativeAsr.load(read("en-ru-uk.tzf"), read("silero_vad.onnx"))
            NativeAsr.transcribe(handle, pcm, lang)
        } catch (e: Exception) {
            Log.e("Recognizer", "Recognition failed", e) // the screen shows only a general message
            throw e
        }
    }

    private fun read(asset: String) = assets.open(asset).use { it.readBytes() }

    override fun close() {
        executor.execute {
            if (handle != 0L) NativeAsr.free(handle)
            handle = 0L
        }
        executor.shutdown()
    }
}
