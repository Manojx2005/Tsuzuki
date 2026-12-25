package eu.kanade.tachiyomi.tsuzuki.tts

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicLong

/** The saved Kokoro audio, shared by the worker process and the settings screen. */
internal fun kokoroAudioCache(context: android.content.Context) =
    KokoroAudioCache(File(context.filesDir, KokoroAudioCache.DIRECTORY))

/** Mono speech, samples in -1..1. */
internal class PcmAudio(val samples: FloatArray, val sampleRate: Int) {
    val durationMs: Long get() = samples.size * 1_000L / sampleRate.coerceAtLeast(1)
}

/**
 * Kokoro audio saved on disk, one file per spoken piece, keyed by everything that changes the sound (pack, voice,
 * speed, exact text). Playback reads it instead of synthesizing, so prepared chapters play without waiting.
 * 16-bit PCM: about 2.9 MB per minute at 24 kHz. Oldest files are removed past [maxBytes].
 */
internal class KokoroAudioCache(private val dir: File, private val maxBytes: Long = DEFAULT_MAX_BYTES) {

    fun key(pack: String, speaker: Int, speed: Float, text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest("$pack|$speaker|$speed|$text".toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    /** Bytes written since the last [trim]; the first write of a process always trims. */
    private val sinceTrim = AtomicLong(maxBytes)

    private fun file(key: String) = File(dir, "$key.pcm")

    fun contains(key: String): Boolean = file(key).isFile

    fun read(key: String): PcmAudio? {
        val file = file(key)
        if (!file.isFile) return null
        return try {
            DataInputStream(file.inputStream().buffered()).use { input ->
                check(input.readInt() == MAGIC)
                val rate = input.readInt()
                val count = input.readInt()
                check(rate > 0 && count in 1..MAX_SAMPLES)
                val bytes = ByteArray(count * 2)
                input.readFully(bytes)
                val shorts = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                val samples = FloatArray(count) { shorts.get(it) / 32_767f }
                file.setLastModified(System.currentTimeMillis())
                PcmAudio(samples, rate)
            }
        } catch (_: Exception) {
            // Damaged: gone, so that it is made again. [contains] only looks for the file.
            file.delete()
            null
        }
    }

    fun write(key: String, audio: PcmAudio) {
        if (audio.samples.isEmpty() || audio.samples.size > MAX_SAMPLES) return
        dir.mkdirs()
        val target = file(key)
        // Listening and preparing can save the same line at once, so each needs its own file.
        val temp = File.createTempFile("$key-", ".tmp", dir)
        val buffer = ByteBuffer.allocate(audio.samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (sample in audio.samples) buffer.putShort((sample.coerceIn(-1f, 1f) * 32_767f).toInt().toShort())
        try {
            DataOutputStream(temp.outputStream().buffered()).use { output ->
                output.writeInt(MAGIC)
                output.writeInt(audio.sampleRate)
                output.writeInt(audio.samples.size)
                output.write(buffer.array())
            }
            temp.renameTo(target)
        } finally {
            // Still there only when saving failed, such as with no space left.
            temp.delete()
        }
        // Listening saves audio too and may be closed at any time, so the limit is kept here.
        if (sinceTrim.addAndGet(target.length()) > maxBytes / TRIM_SHARE) {
            sinceTrim.set(0)
            trim()
        }
    }

    fun sizeBytes(): Long = dir.listFiles()?.sumOf { it.length() } ?: 0L

    fun clear() {
        dir.listFiles()?.forEach { it.delete() }
    }

    /** Remove the least recently used files until the cache fits. */
    @Synchronized
    fun trim() {
        val files = dir.listFiles()?.filter { it.isFile } ?: return
        var total = files.sumOf { it.length() }
        if (total <= maxBytes) return
        for (file in files.sortedBy { it.lastModified() }) {
            if (total <= maxBytes) break
            total -= file.length()
            file.delete()
        }
    }

    companion object {
        private const val MAGIC = 0x4B4F4B31 // "KOK1"
        private const val MAX_SAMPLES = 24_000 * 120
        private const val TRIM_SHARE = 32
        const val DEFAULT_MAX_BYTES = 2L * 1024 * 1024 * 1024
        const val DIRECTORY = "tts/audio"
    }
}
