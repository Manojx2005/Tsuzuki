package eu.kanade.presentation.tsuzuki.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import eu.kanade.tachiyomi.source.isNovelSource
import eu.kanade.tachiyomi.tsuzuki.tts.KokoroPrepareJob
import eu.kanade.tachiyomi.tsuzuki.tts.neuralTtsDebugPreference
import eu.kanade.tachiyomi.tsuzuki.tts.neuralTtsSupported
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import tachiyomi.presentation.core.util.collectAsState as collectPreference

/** The book page's selection action: prepare the selected novel chapters, or null when Kokoro is off. */
@Composable
internal fun rememberKokoroPrepareSelected(chapters: List<Chapter>): (() -> Unit)? {
    val context = LocalContext.current
    val kokoroOn by remember { neuralTtsDebugPreference() }.collectPreference()
    val queued = stringResource(MR.strings.tsz_kokoro_prepare_queued)
    val mangaId = chapters.firstOrNull()?.mangaId
    val isNovel by produceState(false, mangaId) {
        value = mangaId != null && withContext(Dispatchers.IO) {
            Injekt.get<GetManga>().await(mangaId)
                ?.let { Injekt.get<SourceManager>().getOrStub(it.source).isNovelSource() } == true
        }
    }
    if (mangaId == null || !neuralTtsSupported() || !kokoroOn || !isNovel) return null
    return {
        KokoroPrepareJob.enqueue(context, mangaId, chapters.map { it.id })
        context.toast(queued)
    }
}

/** One chapter in the read-aloud bar's "audio ahead" bar. */
internal class PrepareSegment(val label: String, val fraction: Float, val playing: Boolean)

/** The read-aloud bar's "Prepare audio" button (null when Kokoro is off) and its segmented progress. */
internal class KokoroPrepareAction(
    val onPrepare: (() -> Unit)?,
    val progressLabel: String?,
    val segments: List<PrepareSegment>?,
)

@Composable
internal fun rememberKokoroPrepareAction(mangaId: Long?, chapterId: Long?, listening: Boolean): KokoroPrepareAction {
    val context = LocalContext.current
    val kokoroOn by remember { neuralTtsDebugPreference() }.collectPreference()
    val progress by remember(context) { KokoroPrepareJob.progress(context) }.collectAsState(null)
    val scope = rememberCoroutineScope()
    val queued = stringResource(MR.strings.tsz_kokoro_prepare_queued)
    // Read-aloud started (or moved on to a new chapter): prepare the chapters after it in the background.
    LaunchedEffect(listening, mangaId, chapterId, kokoroOn) {
        if (listening && kokoroOn && mangaId != null && chapterId != null && neuralTtsSupported()) {
            KokoroPrepareJob.autoPrepare(context, mangaId, chapterId)
        }
    }
    // Another book may be the one being prepared; its chapters say nothing here.
    val current = progress?.takeIf { it.chapters > 0 && it.mangaId == mangaId }
    val label = current?.let { stringResource(MR.strings.tsz_kokoro_prepare_progress, it.ready, it.chapters) }
    val segments = current?.let { p ->
        p.fractions.mapIndexed { i, fraction ->
            PrepareSegment(
                label = p.labels.getOrNull(i)?.let { if (it.toDoubleOrNull() != null) "CH $it" else it } ?: "${i + 1}",
                fraction = fraction,
                playing = p.chapterIds.getOrNull(i) == chapterId,
            )
        }
    }
    val onPrepare = if (neuralTtsSupported() && kokoroOn && mangaId != null && chapterId != null) {
        {
            scope.launch {
                KokoroPrepareJob.enqueueFrom(context, mangaId, chapterId)
                context.toast(queued)
            }
            Unit
        }
    } else {
        null
    }
    return KokoroPrepareAction(onPrepare, label, segments)
}
