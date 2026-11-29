package eu.kanade.tachiyomi.tsuzuki.tts

import android.app.ActivityManager
import android.app.Service
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.ParcelFileDescriptor
import android.os.RemoteException
import android.os.SystemClock
import androidx.core.os.BundleCompat
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import java.io.DataInputStream
import java.io.File
import eu.kanade.tachiyomi.tsuzuki.tts.NeuralTtsProtocol as Protocol

class KokoroTtsService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /**
     * Kokoro engines that synthesize side by side (two on devices with the memory for it). On the Tab S11 one
     * engine makes speech at about real time (rtf ≈ 0.9) and more threads per engine do not help, so a second
     * engine is what lets playback get ahead. The listener's next sentence always gets the next free engine.
     */
    private val pool by lazy { PriorityPool(engineCount()) }
    private val engines by lazy { arrayOfNulls<OfflineTts>(pool.size) }
    private val vocabularyLock = Mutex()
    /** Each verified pack's lexicon words. */
    private val packWords = mutableMapOf<String, Set<String>>()

    /** Learned [KokoroLexiconExtras] words (names, word forms), shared by both packs. */
    private var extraWords: Set<String>? = null

    /** Pack words plus learned words, per pack; cleared when words are learned. */
    private val allWords = mutableMapOf<String, Set<String>>()
    private val extraLexicon by lazy { File(filesDir, "tts/kokoro-extra-lexicon.txt") }
    private var packLexicon: Map<String, String>? = null

    /** Bumped when the extra lexicon grows; an engine built with an older one is rebuilt before its next sentence. */
    @Volatile private var lexiconVersion = 0
    private val engineVersions by lazy { IntArray(pool.size) }
    private val enginePacks by lazy { arrayOfNulls<KokoroVoicePack>(pool.size) }
    private val audioCache by lazy { KokoroAudioCache(File(filesDir, KokoroAudioCache.DIRECTORY)) }

    private var playback: Job? = null
    private var client: Messenger? = null
    private var request = 0
    private val renders = mutableMapOf<Int, Job>()

    /** Listening syntheses waiting for or holding an engine; preparation only starts a sentence when this is 0. */
    private val listening = java.util.concurrent.atomic.AtomicInteger()

    /** When the latest playback request started: preparation keeps clear while its read-ahead fills. */
    @Volatile private var playbackStartedAt = 0L

    /** The pack the current playback uses; preparing another pack would swap engines (seconds each) mid-chapter. */
    @Volatile private var playbackPack: KokoroVoicePack? = null

    /**
     * Audio being prepared for the next request's first piece while the phone voice speaks a chunk Kokoro can't
     * say (keyed by voice, speed and text). Kept for the matching continuation, cancelled on STOP, unbind or another
     * text (KOKORO-TRANSFER-F). Main thread only.
     */
    private val prefetch = NeuralPrefetchSlot<PcmAudio?>()
    private val incoming = Messenger(
        Handler(Looper.getMainLooper()) { message ->
            when (message.what) {
                Protocol.PLAY -> start(message)
                Protocol.STOP -> if (message.replyTo == client && message.arg1 == request) {
                    stop(cancelPrefetch = true)
                }
                Protocol.RENDER -> render(message)
                Protocol.RENDER_CANCEL -> renders.remove(message.arg1)?.cancel()
            }
            true
        },
    )

    override fun onBind(intent: Intent): IBinder = incoming.binder

    override fun onUnbind(intent: Intent): Boolean {
        stop(cancelPrefetch = true)
        renders.values.forEach { it.cancel() }
        renders.clear()
        return false
    }

    override fun onDestroy() {
        stop(cancelPrefetch = true)
        scope.cancel()
        CoroutineScope(Dispatchers.Default).launch {
            repeat(pool.size) {
                pool.use(PriorityPool.LISTENING) { slot ->
                    engines[slot]?.release()
                    engines[slot] = null
                }
            }
        }
        super.onDestroy()
    }

    private fun engineCount(): Int {
        val memory = ActivityManager.MemoryInfo()
        getSystemService(ActivityManager::class.java)?.getMemoryInfo(memory)
        return if (memory.totalMem >= 6L * 1024 * 1024 * 1024) 2 else 1
    }

    private class Voice(val pack: KokoroVoicePack, val speaker: Int, val speed: Float)

    private fun voice(data: Bundle): Voice {
        val pack = KokoroVoicePack.of(data.getString(Protocol.PACK))
        val speakers = KOKORO_VOICES.filter { it.pack == pack }.map { it.speaker }
        val speaker = data.getInt(Protocol.SPEAKER, 0).takeIf { it in speakers } ?: speakers.first()
        return Voice(pack, speaker, data.getFloat(Protocol.SPEED, 1f))
    }

    private suspend fun readChunks(input: ParcelFileDescriptor): List<String> =
        ParcelFileDescriptor.AutoCloseInputStream(input).use { stream ->
            withContext(Dispatchers.IO) {
                val data = DataInputStream(stream.buffered())
                val count = data.readInt()
                require(count in 1..50_000)
                List(count) { data.readUTF().also { require(it.length in 1..Protocol.CHUNK_LENGTH) } }
            }
        }

    private fun start(message: Message) {
        val receiver = message.replyTo ?: return
        val id = message.arg1
        val first = message.arg2
        val voice = voice(message.data)
        val input = BundleCompat.getParcelable(message.data, Protocol.CHUNKS, ParcelFileDescriptor::class.java)
        if (input == null || first < 0) {
            notify(receiver, Protocol.FAILED, id, first.coerceAtLeast(0))
            return
        }
        // A new request may be the continuation the prefetch was made for; synthesizeOrPrefetched decides.
        stop(cancelPrefetch = false)
        request = id
        client = receiver
        val requestedAt = SystemClock.elapsedRealtime()
        playbackStartedAt = requestedAt
        playbackPack = voice.pack
        var firstAudioLogged = false
        var lastAudioEnd = 0L
        playback = scope.launch {
            try {
                val chunks = readChunks(input)
                learn(chunks, voice.pack)
                playNeuralChunks(
                    chunks = chunks,
                    firstIndex = first,
                    synthesize = { synthesizeOrPrefetched(it, voice) },
                    covered = { isCovered(it, voice.pack) },
                    isReady = { withContext(Dispatchers.IO) { audioCache.contains(cacheKey(it, voice)) } },
                    parallelism = pool.size,
                    play = { audio ->
                        // Silence between two pieces of one request: waiting for synthesis, not the audio itself.
                        if (lastAudioEnd > 0L) {
                            val silenceMs = SystemClock.elapsedRealtime() - lastAudioEnd
                            logcat(LogPriority.INFO) { "KokoroTiming silenceMs=$silenceMs" }
                        }
                        playAudio(audio)
                        lastAudioEnd = SystemClock.elapsedRealtime()
                    },
                    onStart = {
                        if (!firstAudioLogged) {
                            firstAudioLogged = true
                            logcat(LogPriority.INFO) {
                                "KokoroTiming firstAudio chunk=$it afterRequestMs=${SystemClock.elapsedRealtime() - requestedAt}"
                            }
                        }
                        notify(receiver, Protocol.CHUNK_STARTED, id, it)
                    },
                    onDone = { notify(receiver, Protocol.CHAPTER_DONE, id, 0) },
                    onChunkDone = { notify(receiver, Protocol.CHUNK_DONE, id, it) },
                    onUncovered = {
                        logcat(LogPriority.INFO) { "Kokoro: chunk $it is not covered; the phone voice speaks it" }
                        notify(receiver, Protocol.UNCOVERED, id, it)
                        prepareAfterUncovered(chunks, it - first, voice)
                    },
                    onFailure = { index, error ->
                        logcat(LogPriority.WARN, error) { "Kokoro playback failed at chunk $index" }
                        notify(receiver, Protocol.FAILED, id, index)
                    },
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: LinkageError) {
                logcat(LogPriority.WARN, error) { "Kokoro runtime is unavailable" }
                notify(receiver, Protocol.FAILED, id, first)
            } catch (error: Exception) {
                logcat(LogPriority.WARN, error) { "Could not read the chapter for Kokoro" }
                notify(receiver, Protocol.FAILED, id, first)
            }
        }
    }

    /**
     * Make and save the audio for a whole chapter (the chunks the reader would send), so it later plays from disk.
     * Runs beside playback at a lower priority. Replies RENDER_PROGRESS (pieces done, total in data) and RENDER_DONE
     * (arg2 0 = finished, 1 = failed).
     */
    private fun render(message: Message) {
        val receiver = message.replyTo ?: return
        val id = message.arg1
        val voice = voice(message.data)
        val input = BundleCompat.getParcelable(message.data, Protocol.CHUNKS, ParcelFileDescriptor::class.java)
        if (input == null) {
            send(receiver, Protocol.RENDER_DONE, id, 1)
            return
        }
        renders.remove(id)?.cancel()
        renders[id] = scope.launch {
            val ok = try {
                val chunks = readChunks(input)
                learn(chunks, voice.pack)
                val words = words(voice.pack)
                val pieces = chunks.filter { isKokoroTextCovered(it) { words } }.flatMap { neuralPieces(it) }
                val total = pieces.size
                var done = 0
                val started = SystemClock.elapsedRealtime()
                for (piece in pieces) {
                    val key = cacheKey(piece, voice)
                    if (!withContext(Dispatchers.IO) { audioCache.contains(key) }) {
                        // A sentence cannot be interrupted once started, so it waits until playback is ahead.
                        while (
                            listening.get() > 0 ||
                            playback?.isActive == true && (
                                playbackPack != voice.pack ||
                                    SystemClock.elapsedRealtime() - playbackStartedAt < PLAYBACK_WARM_UP_MS
                                )
                        ) {
                            delay(100)
                        }
                        synthesize(piece, voice, PriorityPool.PREPARING)
                    }
                    done++
                    if (done == total || done % 4 == 0) {
                        send(receiver, Protocol.RENDER_PROGRESS, id, done, Bundle().apply { putInt(Protocol.TOTAL, total) })
                    }
                }
                logcat(LogPriority.INFO) {
                    "KokoroTiming render pieces=$total ms=${SystemClock.elapsedRealtime() - started}"
                }
                withContext(Dispatchers.IO) { audioCache.trim() }
                true
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                logcat(LogPriority.WARN, error) { "Kokoro could not prepare chapter audio" }
                false
            } finally {
                renders.remove(id)
            }
            send(receiver, Protocol.RENDER_DONE, id, if (ok) 0 else 1)
        }
    }

    private fun stop(cancelPrefetch: Boolean) {
        playback?.cancel()
        playback = null
        if (cancelPrefetch) {
            prefetch.cancel()
            client = null
        }
    }

    private fun notify(receiver: Messenger, event: Int, id: Int, index: Int) {
        if (!send(receiver, event, id, index)) stop(cancelPrefetch = true)
    }

    private fun send(receiver: Messenger, event: Int, id: Int, arg: Int, data: Bundle? = null): Boolean = try {
        receiver.send(Message.obtain(null, event, id, arg).also { if (data != null) it.data = data })
        true
    } catch (error: RemoteException) {
        logcat(LogPriority.WARN, error) { "Neural TTS client disconnected" }
        false
    }

    /** [pack]'s words (verified once) plus learned extras. A heading can go to the phone voice before any model loads. */
    private suspend fun words(pack: KokoroVoicePack): Set<String> = vocabularyLock.withLock {
        allWords[pack.id] ?: run {
            val base = packWords[pack.id] ?: KokoroPack(this, pack).verify().also { packWords[pack.id] = it }
            val extras = extraWords ?: withContext(Dispatchers.IO) {
                if (extraLexicon.isFile) {
                    extraLexicon.readLines().mapNotNull { it.substringBefore(' ').ifBlank { null } }.toSet()
                } else {
                    emptySet()
                }
            }.also { extraWords = it }
            (base + extras).also { allWords[pack.id] = it }
        }
    }

    /**
     * Give Kokoro a pronunciation for every word in [texts] it does not know yet (see [KokoroLexiconExtras]), so
     * those sentences stay in the Kokoro voice. New words rebuild the engines once (about 2 s), so this runs before
     * a chapter plays or while it is prepared, not mid-chapter.
     */
    private suspend fun learn(texts: List<String>, pack: KokoroVoicePack) = withContext(Dispatchers.IO) {
        val known = words(pack)
        val unknown = texts.asSequence().flatMap { kokoroUnknownWords(it, known) }.distinct().take(2_000).toList()
        if (unknown.isEmpty()) return@withContext
        // Both packs carry the same reviewed lexicon.
        val lexicon = packLexicon ?: File(KokoroPack(this@KokoroTtsService, pack).directory, "lexicon-us-en.txt")
            .useLines { lines ->
                lines.mapNotNull { line ->
                    val space = line.indexOf(' ')
                    if (space > 0) line.substring(0, space) to line.substring(space + 1) else null
                }.toMap()
            }.also { packLexicon = it }
        val entries = unknown.mapNotNull { word -> KokoroLexiconExtras.entry(word) { lexicon[it] } }
        if (entries.isEmpty()) return@withContext
        val added = vocabularyLock.withLock {
            // Playback and preparation can learn the same chapter at once: write each word once.
            val learned = extraWords.orEmpty()
            val fresh = entries.filter { it.substringBefore(' ') !in learned }.distinctBy { it.substringBefore(' ') }
            if (fresh.isNotEmpty()) {
                extraLexicon.parentFile?.mkdirs()
                extraLexicon.appendText(fresh.joinToString(separator = NEWLINE, postfix = NEWLINE))
                extraWords = learned + fresh.map { it.substringBefore(' ') }
                allWords.clear()
                lexiconVersion++
            }
            fresh
        }
        if (added.isEmpty()) return@withContext
        logcat(LogPriority.INFO) { "Kokoro: learned ${added.size} words, e.g. ${added.take(3)}" }
    }

    private suspend fun isCovered(text: String, pack: KokoroVoicePack): Boolean = withContext(Dispatchers.Default) {
        isKokoroTextCovered(text) { words(pack) }.also { covered ->
            if (!covered) {
                val missing = allWords[pack.id]?.let { kokoroMissingWords(text, it).distinct().take(6) }
                logcat(LogPriority.INFO) { "Kokoro: phone voice for a line; missing words $missing" }
            }
        }
    }

    private fun cacheKey(text: String, voice: Voice) = audioCache.key(voice.pack.id, voice.speaker, voice.speed, text)

    /** Saved audio when there is some; otherwise synthesize on the next free engine and save the result. */
    private suspend fun synthesize(text: String, voice: Voice, priority: Int = PriorityPool.LISTENING): PcmAudio {
        val key = cacheKey(text, voice)
        withContext(Dispatchers.IO) { audioCache.read(key) }?.let { return it }
        val words = words(voice.pack)
        check(isKokoroTextCovered(text) { words }) { "Phone voice required for uncovered text" }
        val audio = withContext(Dispatchers.Default) {
            val synthesis = currentCoroutineContext()
            val live = priority == PriorityPool.LISTENING
            if (live) listening.incrementAndGet()
            try { pool.use(priority) { slot ->
                val version = lexiconVersion
                if (engines[slot] != null && (engineVersions[slot] != version || enginePacks[slot] != voice.pack)) {
                    engines[slot]?.release()
                    engines[slot] = null
                }
                val engine = engines[slot] ?: createKokoro(slot, voice.pack).also {
                    engines[slot] = it
                    engineVersions[slot] = version
                    enginePacks[slot] = voice.pack
                }
                val started = SystemClock.elapsedRealtime()
                val result = engine.generateWithCallback(
                    text = kokoroSpokenText(text, words),
                    sid = voice.speaker,
                    speed = voice.speed,
                    callback = KokoroProgressCallback { synthesis.isActive },
                )
                synthesis.ensureActive()
                check(result.sampleRate > 0 && result.samples.isNotEmpty()) { "Kokoro returned no audio" }
                val audio = PcmAudio(result.samples, result.sampleRate)
                val synthMs = SystemClock.elapsedRealtime() - started
                logcat(LogPriority.INFO) {
                    "KokoroTiming synth engine=$slot priority=$priority chars=${text.length} speed=${voice.speed} " +
                        "synthMs=$synthMs audioMs=${audio.durationMs} " +
                        "rtf=${"%.2f".format(synthMs.toDouble() / audio.durationMs.coerceAtLeast(1))}"
                }
                audio
            } } finally {
                if (live) listening.decrementAndGet()
            }
        }
        withContext(Dispatchers.IO) {
            try {
                audioCache.write(key, audio)
            } catch (error: Exception) {
                logcat(LogPriority.WARN, error) { "Could not save Kokoro audio" }
            }
        }
        return audio
    }

    private suspend fun synthesizeOrPrefetched(text: String, voice: Voice): PcmAudio {
        val pending = prefetch.take(prefetchKey(text, voice))
        if (pending != null) {
            val audio = try {
                pending.await()
            } catch (error: CancellationException) {
                currentCoroutineContext().ensureActive()
                null
            } catch (error: Exception) {
                logcat(LogPriority.WARN, error) { "Kokoro prefetch failed; synthesizing again" }
                null
            }
            if (audio != null) {
                logcat(LogPriority.INFO) { "KokoroTiming prefetch hit chars=${text.length}" }
                return audio
            }
        }
        return synthesize(text, voice)
    }

    private fun prepareAfterUncovered(chunks: List<String>, uncoveredOffset: Int, voice: Voice) {
        val (chunk, text) = nextNeuralPrefetch(chunks, uncoveredOffset) ?: return
        val whole = splitFirstSentence(chunk)?.first ?: chunk
        // A prepared chapter already has this sentence on disk; the next request reads it directly.
        if (audioCache.contains(cacheKey(whole, voice))) return
        prefetch.prepare(
            prefetchKey(text, voice),
            scope.async { if (isCovered(chunk, voice.pack)) synthesize(text, voice) else null },
        )
    }

    private fun prefetchKey(text: String, voice: Voice) = "${voice.pack.id}|${voice.speaker}|${voice.speed}|$text"

    private suspend fun createKokoro(slot: Int, kind: KokoroVoicePack): OfflineTts {
        val loadStarted = SystemClock.elapsedRealtime()
        words(kind)
        val pack = KokoroPack(this, kind).directory
        require(!File(pack, "espeak-ng-data").exists()) { "Only the lexicon-only pack is supported" }
        fun packFile(name: String): String {
            val file = File(pack, name)
            require(file.isFile && file.length() > 0L && file.canonicalFile.parentFile == pack.canonicalFile) {
                "Missing or invalid Kokoro file: $name"
            }
            return file.absolutePath
        }

        val loaded = OfflineTts(
            config = OfflineTtsConfig(
                model = OfflineTtsModelConfig(
                    kokoro = OfflineTtsKokoroModelConfig(
                        model = packFile("model.int8.onnx"),
                        voices = packFile("voices.bin"),
                        tokens = packFile("tokens.txt"),
                        lexicon = packFile("lexicon-us-en.txt") +
                            if (extraLexicon.isFile && extraLexicon.length() > 0L) ",${extraLexicon.absolutePath}" else "",
                    ),
                    numThreads = 2,
                ),
            ),
        )
        logcat(LogPriority.INFO) {
            "KokoroTiming load engine=$slot ms=${SystemClock.elapsedRealtime() - loadStarted} " +
                "processUptimeMs=${SystemClock.elapsedRealtime() - android.os.Process.getStartElapsedRealtime()}"
        }
        return loaded
    }
}

private const val NEWLINE = "\n"

/** Preparation waits this long after playback starts, so the listener's read-ahead fills first. */
private const val PLAYBACK_WARM_UP_MS = 20_000L

private suspend fun playAudio(audio: PcmAudio) = withContext(Dispatchers.IO) {
    val samples = audio.samples
    val track = AudioTrack.Builder()
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        .setAudioFormat(
            AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                .setSampleRate(audio.sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build(),
        )
        .setTransferMode(AudioTrack.MODE_STATIC)
        .setBufferSizeInBytes(samples.size * Float.SIZE_BYTES)
        .build()
    try {
        check(track.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING) == samples.size)
        track.play()
        val finished = withTimeoutOrNull(audio.durationMs + 5_000L) {
            while (track.playbackHeadPosition < samples.size) delay(25)
            true
        }
        check(finished == true) { "Kokoro audio output stalled" }
    } finally {
        track.release()
    }
}

/**
 * The sherpa-onnx JNI calls `invoke([F)Ljava/lang/Integer;` on the callback object. A Kotlin lambda compiles to a
 * synthetic class with only the erased `invoke(Object)`, so the native lookup fails and ART aborts the process
 * (seen on the Tab S11, 2026-11-15). A named class keeps the typed method. Return 1 to continue, 0 to stop.
 */
private class KokoroProgressCallback(private val active: () -> Boolean) : (FloatArray) -> Int {
    override fun invoke(samples: FloatArray): Int = if (active()) 1 else 0
}
