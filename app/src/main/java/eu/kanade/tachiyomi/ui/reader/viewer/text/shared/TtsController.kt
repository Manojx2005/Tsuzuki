package eu.kanade.tachiyomi.ui.reader.viewer.text.shared

import android.content.Context
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import eu.kanade.tachiyomi.tsuzuki.reader.PICTURE_CHAR
import eu.kanade.tachiyomi.tsuzuki.tts.ChunkPlan
import eu.kanade.tachiyomi.tsuzuki.tts.ListeningSession
import eu.kanade.tachiyomi.tsuzuki.tts.NeuralPlayer
import eu.kanade.tachiyomi.tsuzuki.tts.NeuralSession
import eu.kanade.tachiyomi.tsuzuki.tts.NeuralTtsClient
import eu.kanade.tachiyomi.tsuzuki.tts.TTS_LANGUAGE_SAMPLE_LENGTH
import eu.kanade.tachiyomi.tsuzuki.tts.TtsChunker
import eu.kanade.tachiyomi.tsuzuki.tts.TtsSleepTimer
import eu.kanade.tachiyomi.tsuzuki.tts.detectTtsLanguage
import eu.kanade.tachiyomi.tsuzuki.tts.kokoroText
import eu.kanade.tachiyomi.tsuzuki.tts.pictureWord
import eu.kanade.tachiyomi.tsuzuki.tts.spokenText
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import logcat.LogPriority
import logcat.logcat
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

class TtsController internal constructor(
    private val context: Context,
    private val preferences: ReaderPreferences,
    private val scope: CoroutineScope,
    private val listening: ListeningSession,
    private val callbacks: Callbacks,
    private val elapsedMs: () -> Long = SystemClock::elapsedRealtime,
    /** Whether the Kokoro voice is switched on and usable on this device. */
    private val neuralGate: () -> Boolean = {
        eu.kanade.tachiyomi.tsuzuki.tts.neuralTtsSupported() &&
            eu.kanade.tachiyomi.tsuzuki.tts.neuralTtsDebugPreference().get()
    },
    private val newNeuralPlayer: () -> NeuralPlayer? = { NeuralTtsClient.createIfEnabled(context, scope) },
) : TextToSpeech.OnInitListener {

    interface Callbacks {
        fun onInitialized(pendingRequest: StartRequest?)
        fun getCurrentPage(): ReaderPage?
        fun onPlaybackStarted()
        fun onHighlightChunk(chunkIndex: Int, chunk: String, startOffset: Int, paragraphIndex: Int)
        fun onClearHighlights()

        /** Reading aloud got to this chunk, whether or not it is highlighted. */
        fun onChunkStarted(chunkIndex: Int) = Unit
        fun onLastChunkDone()

        /** Listening is over, not only this chapter: stopped, run out, or nothing follows. */
        fun onSessionEnded() = Unit
        fun runOnUiThread(action: () -> Unit)
        fun sourceLanguage(): String? = null

        /** Offsets in the text of [chapterId] of the pictures that did not load; they are never read out. */
        fun failedPictures(chapterId: Long?): Set<Int> = emptySet()
    }

    enum class StartRequest { NORMAL, VIEWPORT }

    private var tts: TextToSpeech? = null
    private var playbackListener: UtteranceProgressListener? = null

    /**
     * Neural playback with per-chunk phone fallback: an uncovered chunk is spoken by the phone voice under the same
     * queue and utterance ids (so highlights and listening stats keep working), then neural playback resumes.
     */
    private val neural = NeuralSession(
        newPlayer = newNeuralPlayer,
        speakPhone = ::speakPhone,
        onStart = { queue, index -> playbackListener?.onStart("tts_utterance_${queue}_$index") },
        onChunkDone = { queue, index -> playbackListener?.onDone("tts_utterance_${queue}_$index") },
    )

    private var chunkPlan: ChunkPlan? = null
    private var chunkSourceText: String? = null

    private fun kokoroRequested(): Boolean = neuralGate()

    @Volatile private var playbackQueue: Long? = null
    var ttsInitialized = false
        private set

    var isTtsAutoPlay = false
    var ttsPaused = false

    var ttsChunks: List<String> = emptyList()
        private set
    var ttsChunkParagraphIndexes: List<Int> = emptyList()
        private set
    var ttsChunkStartOffsets: List<Int> = emptyList()
        private set
    internal var listenParagraphs: List<String> = emptyList()
        private set

    @Volatile
    internal var sleepTimer: TtsSleepTimer = TtsSleepTimer.Off
        private set
    private var sleepJob: Job? = null
    private var languageJob: Job? = null
    private var languageSample = ""
    private var automaticLanguage: Locale? = null

    @Volatile private var sleepDeadlineMs: Long? = null

    var ttsPlaybackChapterIndex: Int = 0
        private set
    var ttsPlaybackChapterId: Long? = null
        private set

    @Volatile var ttsCurrentChunkIndex = 0

    @Volatile var ttsResumeChunkIndex: Int = 0
    var ttsViewportParagraphIndex: Int = 0

    /** The first visible character, counted from the start of [ttsViewportParagraphIndex]. */
    var ttsViewportOffset: Int = 0
    var hasViewportStartOverride: Boolean = false
    var pendingStartRequest: StartRequest? = null

    fun ensureInitialized() {
        if (tts == null) {
            try {
                tts = TextToSpeech(context, this)
                logcat(LogPriority.DEBUG) { "TTS: Initialization started" }
            } catch (e: Exception) {
                logcat(LogPriority.ERROR) { "TTS: Failed to create instance: ${e.message}" }
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsInitialized = true
            applySettings()
            setupListener()
            val pending = pendingStartRequest
            pendingStartRequest = null
            callbacks.runOnUiThread {
                callbacks.onInitialized(pending)
            }
        } else {
            ttsInitialized = false
            logcat(LogPriority.ERROR) { "TTS initialization failed with status: $status" }
        }
    }

    private fun setupListener() {
        val listener = object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                val (queue, chunkIndex) = currentChunk(utteranceId) ?: return
                listening.startChunk(queue, chunkIndex)
                ttsCurrentChunkIndex = chunkIndex
                if (ttsChunks.getOrNull(chunkIndex) == PICTURE_CHAR.toString()) {
                    callbacks.runOnUiThread { if (playbackQueue == queue) skipFailedPicture(chunkIndex, utteranceId) }
                }
                callbacks.runOnUiThread { if (playbackQueue == queue) callbacks.onChunkStarted(chunkIndex) }
                if (preferences.novelTtsEnableHighlight.get()) {
                    val chunk = ttsChunks.getOrNull(chunkIndex) ?: return
                    val startOffset = ttsChunkStartOffsets.getOrElse(chunkIndex) { 0 }
                    val paragraphIndex = ttsChunkParagraphIndexes.getOrElse(chunkIndex) { chunkIndex }
                    callbacks.runOnUiThread {
                        if (playbackQueue == queue) {
                            callbacks.onHighlightChunk(chunkIndex, chunk, startOffset, paragraphIndex)
                        }
                    }
                }
            }

            override fun onDone(utteranceId: String?) {
                val (queue, finishedIndex) = currentChunk(utteranceId) ?: return
                val isLastChunk = finishedIndex == ttsChunks.lastIndex
                if (!listening.endChunk(queue, finishedIndex, completedChapter = isLastChunk)) return
                // The phone voice just spoke a chunk the neural voice could not: carry on neurally after it.
                callbacks.runOnUiThread {
                    if (playbackQueue == queue) neural.phoneChunkDone(queue, finishedIndex)
                }
                if (isLastChunk && sleepTimer == TtsSleepTimer.ChapterEnd) {
                    val chapterId = ttsPlaybackChapterId
                    callbacks.runOnUiThread {
                        scope.launch {
                            delay(LAST_CHUNK_DONE_DELAY_MS)
                            if (playbackQueue == queue && sleepTimer == TtsSleepTimer.ChapterEnd && !isSpeaking() &&
                                ttsPlaybackChapterId == chapterId && finishedIndex == ttsChunks.lastIndex
                            ) {
                                stop()
                            }
                        }
                    }
                } else if (isLastChunk && isTtsAutoPlay && preferences.novelTtsAutoNextChapter.get()) {
                    callbacks.runOnUiThread {
                        scope.launch {
                            delay(LAST_CHUNK_DONE_DELAY_MS)
                            if (playbackQueue == queue && !isSpeaking() && languageJob?.isActive != true) {
                                if (sleepTimer == TtsSleepTimer.ChapterEnd) stop() else callbacks.onLastChunkDone()
                            }
                        }
                    }
                } else if (isLastChunk) {
                    callbacks.runOnUiThread {
                        if (playbackQueue == queue) {
                            // Nothing follows this chapter: end the queue so a later pause() has nothing to replay.
                            closePlaybackQueue()
                            // Over, not playing on: the notification goes and scrolling saves progress again.
                            isTtsAutoPlay = false
                            callbacks.onClearHighlights()
                            callbacks.onSessionEnded()
                        }
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                val failed = currentChunk(utteranceId)
                endInterruptedChunk(utteranceId)
                logcat(LogPriority.ERROR) { "TTS error on utterance: $utteranceId" }
                val (queue, index) = failed ?: return
                callbacks.runOnUiThread {
                    if (playbackQueue != queue) return@runOnUiThread
                    // onDone never comes for this chunk. Go on after it; at the end stop instead of turning the page,
                    // as a voice that fails every time would run through the whole book.
                    if (index == ttsChunks.lastIndex) stop() else neural.phoneChunkDone(queue, index)
                }
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                endInterruptedChunk(utteranceId)
            }
        }
        playbackListener = listener
        tts?.setOnUtteranceProgressListener(listener)
    }

    private fun currentChunk(utteranceId: String?): Pair<Long, Int>? {
        val queue = playbackQueue ?: return null
        val prefix = "tts_utterance_${queue}_"
        if (utteranceId?.startsWith(prefix) != true) return null
        val index = utteranceId.substring(prefix.length).toIntOrNull() ?: return null
        return queue to index
    }

    private fun endInterruptedChunk(utteranceId: String?) {
        val (queue, index) = currentChunk(utteranceId) ?: return
        listening.endChunk(queue, index, completedChapter = false)
        listening.flush()
    }

    private fun closePlaybackQueue() {
        val queue = playbackQueue ?: return
        playbackQueue = null
        listening.endQueue(queue)
    }

    /**
     * Shift the cached playback chapter index when chapters are removed from the front of the
     * loaded queue (TTS chapter trimming). [ttsPlaybackChapterId] is unaffected, so id-based
     * lookups stay correct regardless. Floors at 0.
     */
    fun shiftPlaybackChapterIndex(removedFromFront: Int) {
        ttsPlaybackChapterIndex = (ttsPlaybackChapterIndex - removedFromFront).coerceAtLeast(0)
    }

    fun speak(text: String, chapterIndex: Int = 0, chapterId: Long? = null) {
        if (!ttsInitialized || tts == null) {
            logcat(LogPriority.WARN) { "TTS not initialized, cannot speak" }
            return
        }
        val sample = text.take(TTS_LANGUAGE_SAMPLE_LENGTH)
        if (chapterId != ttsPlaybackChapterId || sample != languageSample) automaticLanguage = null
        languageSample = sample
        closePlaybackQueue()
        ttsPlaybackChapterIndex = chapterIndex
        ttsPlaybackChapterId = chapterId
        ttsPaused = false

        neural.beginChapter()
        chunkSourceText = text
        val plan = planChunks(text, kokoroRequested())
        val (startPlan, startIndex) = if (hasViewportStartOverride) {
            TtsChunker.startingAt(plan, TtsChunker.sentenceStart(text, viewportOffsetIn(text)))
        } else {
            plan to 0
        }
        applyChunkPlan(startPlan)

        ttsCurrentChunkIndex = 0
        hasViewportStartOverride = false
        if (ttsChunks.isEmpty()) {
            chapterWithoutWords(chapterId)
            return
        }

        speakChunksFrom(startIndex.coerceIn(0, (ttsChunks.size - 1).coerceAtLeast(0)))
    }

    private fun viewportOffsetIn(text: String): Int {
        val (start, end) = TtsTextUtils.newlineParagraphBounds(text).getOrNull(ttsViewportParagraphIndex) ?: return 0
        return (start + ttsViewportOffset).coerceIn(start, end - 1)
    }

    private fun planChunks(text: String, forNeural: Boolean): ChunkPlan =
        TtsChunker.plan(text, forNeural, phoneMaxLength(), callbacks.failedPictures(ttsPlaybackChapterId))

    /** Nothing to say, such as only a picture that did not load: go on as after a last chunk. */
    private fun chapterWithoutWords(chapterId: Long?) {
        if (!isTtsAutoPlay || !preferences.novelTtsAutoNextChapter.get() || sleepTimer == TtsSleepTimer.ChapterEnd) {
            stop()
            return
        }
        scope.launch {
            delay(LAST_CHUNK_DONE_DELAY_MS)
            if (isTtsAutoPlay && ttsChunks.isEmpty() && ttsPlaybackChapterId == chapterId) callbacks.onLastChunkDone()
        }
    }

    /** The picture at chunk [index] may have failed to load only after the chapter was cut into chunks. */
    private fun skipFailedPicture(index: Int, utteranceId: String?) {
        val text = chunkSourceText ?: return
        val offset = ttsChunkStartOffsets.getOrNull(index) ?: return
        if (offset !in callbacks.failedPictures(ttsPlaybackChapterId)) return
        if (index == ttsChunks.lastIndex) {
            // Done first: stopping the voice reports the chunk as interrupted, and the chapter would never end.
            playbackListener?.onDone(utteranceId)
            neural.stop()
            tts?.stop()
            return
        }
        val plan = planChunks(text, chunkPlan?.forNeural == true)
        val next = plan.startOffsets.indexOfFirst { it > offset }
        if (next >= 0) applyChunkPlan(plan)
        startFromChunk(if (next >= 0) next else index + 1)
    }

    private fun phoneMaxLength(): Int = runCatching { TextToSpeech.getMaxSpeechInputLength() }.getOrDefault(0)

    private fun applyChunkPlan(plan: ChunkPlan) {
        chunkPlan = plan
        ttsChunks = plan.chunks
        listenParagraphs = plan.paragraphs.map { paragraph ->
            spokenText(paragraph) { context.stringResource(MR.strings.tsz_tts_picture) }
        }
        ttsChunkParagraphIndexes = plan.paragraphIndexes
        ttsChunkStartOffsets = plan.startOffsets
    }

    /**
     * The voice switch can change while a chapter is loaded (Settings sheet, then Resume). Chunks cut for one engine
     * must never reach the other: 4000-character chunks are not valid input for the neural worker, and 180-character
     * chunks make the phone voice stutter. Re-cut from the source text and carry the position over by character offset.
     */
    private fun rechunkForEngine(index: Int): Int {
        val source = chunkSourceText ?: return index
        val current = chunkPlan ?: return index
        val wantNeural = kokoroRequested()
        if (current.forNeural == wantNeural) return index
        val next = planChunks(source, wantNeural)
        applyChunkPlan(next)
        val mapped = TtsChunker.remapIndex(current, index, next)
        ttsCurrentChunkIndex = mapped
        ttsResumeChunkIndex = mapped
        return mapped
    }

    fun speakChunksFrom(requestedIndex: Int) {
        if (ttsChunks.isEmpty() || requestedIndex >= ttsChunks.size) return
        val engine = tts ?: return
        val startIndex = rechunkForEngine(requestedIndex)
        languageJob?.cancel()
        neural.stop()
        closePlaybackQueue()
        if (applySettings(engine)) {
            enqueueChunks(engine, startIndex)
            return
        }

        engine.stop()
        ttsResumeChunkIndex = startIndex
        val sourceLanguage = callbacks.sourceLanguage()
        languageJob = scope.launch {
            val language = detectTtsLanguage(context, languageSample, sourceLanguage)
            // Detection suspends; a stop/pause/new speak() cancels this job, so never enqueue stale chunks.
            ensureActive()
            automaticLanguage = language
            applySettings(engine)
            logcat(LogPriority.INFO) {
                "TTS: Chapter language ${language.toLanguageTag()}, voice ${engine.voice?.locale?.toLanguageTag()}"
            }
            enqueueChunks(engine, startIndex)
        }
    }

    private fun enqueueChunks(engine: TextToSpeech, startIndex: Int) {
        closePlaybackQueue()
        val queue = nextQueue.incrementAndGet()
        listening.beginQueue(queue, ttsPlaybackChapterId)
        playbackQueue = queue
        callbacks.onPlaybackStarted()
        val requested = kokoroRequested()
        if (!requested) neural.close()
        val english = (automaticLanguage ?: engine.voice?.locale)?.language == "en"
        val compatible = english && preferences.novelTtsPitch.get() == 1f && preferences.novelTtsSpeed.get() in 0.5f..2f
        if (requested && compatible &&
            neural.start(queue, kokoroText(ttsChunks), startIndex, preferences.novelTtsSpeed.get())
        ) {
            engine.stop()
            return
        }
        speakPhone(queue, startIndex, ttsChunks.lastIndex)
    }

    /** Speak chunks [from]..[through] with the phone voice; the first flushes whatever the engine still holds. */
    private fun speakPhone(queue: Long, from: Int, through: Int) {
        val engine = tts ?: return
        if (playbackQueue != queue) return
        for (index in from..through) {
            val chunk = ttsChunks.getOrNull(index) ?: break
            val mode = if (index == from) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val spoken = spokenText(chunk) {
                context.pictureWord(engine.voice?.locale ?: automaticLanguage ?: Locale.getDefault())
            }
            engine.speak(spoken, mode, null, "tts_utterance_${queue}_$index")
        }
    }

    fun pause() {
        if (languageJob?.isActive == true) {
            languageJob?.cancel()
            ttsPaused = true
            return
        }
        // The engine can be silent between chunks while a completion/auto-next callback is still pending.
        if (ttsInitialized && (isSpeaking() || playbackQueue != null)) {
            ttsPaused = true
            ttsResumeChunkIndex = ttsCurrentChunkIndex
            closePlaybackQueue()
            neural.stop()
            tts?.stop()
        }
    }

    fun resume() {
        if (ttsPaused && ttsChunks.isNotEmpty()) {
            ttsPaused = false
            speakChunksFrom(ttsResumeChunkIndex)
        }
    }

    internal fun remainingSleepSeconds(nowMs: Long = elapsedMs()): Long? =
        sleepDeadlineMs?.let { ((it - nowMs).coerceAtLeast(0) + 999) / 1_000 }

    internal fun setSleepTimer(option: TtsSleepTimer) {
        sleepJob?.cancel()
        sleepJob = null
        sleepTimer = option
        sleepDeadlineMs = option.minutes?.let { elapsedMs() + it * 60_000L }
        option.minutes?.let { minutes ->
            sleepJob = scope.launch {
                delay(minutes * 60_000L)
                sleepJob = null
                stop()
            }
        }
    }

    /**
     * [preserveListeningRun]: only this chapter's playback ends, and the next one follows once it has loaded. The
     * session goes on until then, with its sleep timer and a pause made while waiting.
     */
    fun stop(preserveListeningRun: Boolean = false) {
        languageJob?.cancel()
        closePlaybackQueue()
        if (!preserveListeningRun) {
            listening.endRun()
            setSleepTimer(TtsSleepTimer.Off)
            isTtsAutoPlay = false
            ttsPaused = false
        }
        pendingStartRequest = null
        ttsChunks = emptyList()
        listenParagraphs = emptyList()
        ttsChunkParagraphIndexes = emptyList()
        ttsChunkStartOffsets = emptyList()
        ttsCurrentChunkIndex = 0
        ttsResumeChunkIndex = 0
        hasViewportStartOverride = false
        chunkPlan = null
        chunkSourceText = null
        neural.stop()
        if (ttsInitialized) tts?.stop()
        ttsPlaybackChapterIndex = 0
        ttsPlaybackChapterId = null
        callbacks.runOnUiThread {
            callbacks.onClearHighlights()
            if (!preserveListeningRun) callbacks.onSessionEnded()
        }
    }

    fun stepParagraph(delta: Int, onEmpty: () -> Unit) {
        if (delta == 0) return
        if (ttsChunks.isEmpty()) {
            onEmpty()
            return
        }

        val target = TtsTextUtils.computeTtsStepTargetChunk(
            delta,
            ttsPaused,
            ttsResumeChunkIndex,
            ttsCurrentChunkIndex,
            ttsChunks,
            ttsChunkParagraphIndexes,
        )
        startFromChunk(target)
    }

    /**
     * Jumps directly to the first chunk of [paragraphIndex] (a media-notification seek, or any
     * future direct paragraph-jump caller) - as opposed to [stepParagraph]'s relative +/-1 move.
     * No-ops if nothing is loaded; clamps past the end to the last chunk.
     */
    fun seekToParagraph(paragraphIndex: Int) {
        if (ttsChunks.isEmpty()) return
        val target = ttsChunkParagraphIndexes.indexOfFirst { it >= paragraphIndex }
            .takeIf { it >= 0 } ?: (ttsChunks.size - 1)
        startFromChunk(target)
    }

    private fun startFromChunk(target: Int) {
        ttsResumeChunkIndex = target
        ttsCurrentChunkIndex = target
        ttsPaused = false
        closePlaybackQueue()
        neural.stop()
        tts?.stop()
        speakChunksFrom(target)
    }

    fun isSpeaking(): Boolean = ttsInitialized && (neural.isPlaying || tts?.isSpeaking == true)
    fun isPaused(): Boolean = ttsPaused
    fun isStarting(): Boolean =
        languageJob?.isActive == true || pendingStartRequest != null || (!ttsInitialized && tts != null) ||
            (ttsChunks.isEmpty() && isTtsAutoPlay)

    /**
     * Current (paragraphIndex, paragraphCount) - distinct from chunk index/count: a paragraph too
     * long for a single TTS utterance splits into multiple chunks (see [speak]), so paragraph
     * count is always <= chunk count. Used by the media notification for a "paragraph N of M"
     * display and as the seek-bar's position/duration basis.
     */
    fun getParagraphProgress(): Pair<Int, Int> {
        if (ttsChunks.isEmpty()) return 0 to 0
        val current = (if (ttsPaused) ttsResumeChunkIndex else ttsCurrentChunkIndex)
            .coerceIn(0, ttsChunks.size - 1)
        val paragraphIndex = ttsChunkParagraphIndexes.getOrElse(current) { current }
        val paragraphCount = (ttsChunkParagraphIndexes.maxOrNull() ?: current) + 1
        return paragraphIndex to paragraphCount
    }

    fun applySettings() {
        tts?.let(::applySettings)
    }

    private fun applySettings(engine: TextToSpeech): Boolean {
        val voicePref = preferences.novelTtsVoice.get()
        val explicitVoice = if (voicePref.isBlank()) {
            false
        } else {
            val selected = engine.voices?.find { it.name == voicePref }
            if (selected != null) {
                engine.setVoice(selected) == TextToSpeech.SUCCESS
            } else {
                val legacyLocale = Locale.forLanguageTag(voicePref)
                legacyLocale.language.isNotEmpty() && engine.setLanguage(legacyLocale) >= TextToSpeech.LANG_AVAILABLE
            }
        }
        if (!explicitVoice) {
            automaticLanguage?.let { locale ->
                val result = engine.setLanguage(locale)
                if (result < TextToSpeech.LANG_AVAILABLE) {
                    // The engine lacks this language: use the device language, as before this detection existed.
                    logcat(LogPriority.WARN) { "TTS: Language ${locale.toLanguageTag()} is unavailable ($result)" }
                    engine.setLanguage(Locale.getDefault())
                }
            }
        }
        engine.setSpeechRate(preferences.novelTtsSpeed.get())
        engine.setPitch(preferences.novelTtsPitch.get())
        return explicitVoice || automaticLanguage != null
    }

    fun getAvailableVoices(): List<Pair<String, String>> =
        tts?.voices?.map { voice ->
            Pair(voice.name, "${voice.locale.displayLanguage} (${voice.name})")
        }?.sortedBy { it.second } ?: emptyList()

    internal fun getCurrentVoiceLabel(appLocale: Locale, offlineLabel: String, onlineLabel: String): String {
        if (neural.isPlaying) return "Kokoro · test voice 0"
        val voice = tts?.voice ?: return preferences.novelTtsVoice.get()
        val connectionLabel = if (voice.isNetworkConnectionRequired) onlineLabel else offlineLabel
        return eu.kanade.tachiyomi.tsuzuki.tts.ttsVoiceLabel(voice.name, voice.locale, appLocale, connectionLabel)
    }

    fun destroy() {
        neural.close()
        languageJob?.cancel()
        closePlaybackQueue()
        listening.endRun()
        setSleepTimer(TtsSleepTimer.Off)
        tts?.stop()
        callbacks.runOnUiThread { callbacks.onClearHighlights() }
        tts?.shutdown()
        tts = null
        ttsInitialized = false
    }

    companion object {
        private const val LAST_CHUNK_DONE_DELAY_MS = 500L
        private val nextQueue = AtomicLong()
    }
}
