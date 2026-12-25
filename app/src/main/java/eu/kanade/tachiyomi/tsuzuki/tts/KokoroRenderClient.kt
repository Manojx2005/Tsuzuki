package eu.kanade.tachiyomi.tsuzuki.tts

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.DataOutputStream
import java.io.File
import java.io.IOException

/**
 * Asks the Kokoro worker process to make and save a chapter's audio (see [KokoroTtsService] RENDER). One chapter at
 * a time; the worker runs it beside any playback at a lower priority. Use from one coroutine; [close] when done.
 */
internal class KokoroRenderClient(context: Context) {
    private val context = context.applicationContext
    private var server: Messenger? = null
    private var connection: ServiceConnection? = null
    private var nextId = 0

    private suspend fun connect(): Messenger {
        server?.let { return it }
        // The worker was stopped: without letting go of the old connection the service is never released.
        close()
        val connected = CompletableDeferred<Messenger>()
        val conn = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, binder: IBinder) {
                server = Messenger(binder).also { connected.complete(it) }
            }

            override fun onServiceDisconnected(name: ComponentName) {
                server = null
                current?.complete(false)
            }
        }
        val intent = Intent().setClassName(context, NeuralTtsProtocol.SERVICE)
        if (!context.bindService(intent, conn, Context.BIND_AUTO_CREATE)) throw IOException("Kokoro is unavailable")
        connection = conn
        // Not a cancellation: that would also end the preparations queued behind this one.
        return withTimeoutOrNull(30_000) { connected.await() } ?: throw IOException("Kokoro did not start")
    }

    private var current: CompletableDeferred<Boolean>? = null

    /** True when every Kokoro piece of [chunks] is saved. [onProgress] gets (done, total) pieces. */
    suspend fun render(
        chunks: List<String>,
        speed: Float,
        voice: KokoroVoice,
        onProgress: (Int, Int) -> Unit,
    ): Boolean {
        if (chunks.isEmpty()) return true
        val messenger = connect()
        val id = ++nextId
        val done = CompletableDeferred<Boolean>()
        current = done
        val receiver = Messenger(
            Handler(Looper.getMainLooper()) { message ->
                if (message.arg1 == id) {
                    when (message.what) {
                        NeuralTtsProtocol.RENDER_PROGRESS ->
                            onProgress(message.arg2, message.data.getInt(NeuralTtsProtocol.TOTAL))
                        NeuralTtsProtocol.RENDER_DONE -> done.complete(message.arg2 == 0)
                    }
                }
                true
            },
        )
        val file = withContext(Dispatchers.IO) {
            File.createTempFile("tsuzuki-render-", ".tts", context.cacheDir).also { file ->
                DataOutputStream(file.outputStream().buffered()).use { output ->
                    output.writeInt(chunks.size)
                    chunks.forEach(output::writeUTF)
                }
            }
        }
        try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { input ->
                messenger.send(
                    Message.obtain(null, NeuralTtsProtocol.RENDER, id, 0).apply {
                        replyTo = receiver
                        data = Bundle().apply {
                            putParcelable(NeuralTtsProtocol.CHUNKS, input)
                            putFloat(NeuralTtsProtocol.SPEED, speed)
                            putString(NeuralTtsProtocol.PACK, voice.pack.id)
                            putInt(NeuralTtsProtocol.SPEAKER, voice.speaker)
                        }
                    },
                )
            }
            try {
                return done.await()
            } catch (error: CancellationException) {
                runCatching { messenger.send(Message.obtain(null, NeuralTtsProtocol.RENDER_CANCEL, id, 0)) }
                throw error
            }
        } finally {
            current = null
            withContext(Dispatchers.IO + NonCancellable) { file.delete() }
        }
    }

    fun close() {
        connection?.let { runCatching { context.unbindService(it) } }
        connection = null
        server = null
    }
}
