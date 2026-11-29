package eu.kanade.presentation.tsuzuki.reader

import androidx.compose.runtime.Composable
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

/** The read-aloud bar's "Prepare audio" button: null when Kokoro is off; the label while a preparation runs. */
internal class KokoroPrepareAction(val onPrepare: (() -> Unit)?, val progressLabel: String?)

@Composable
internal fun rememberKokoroPrepareAction(mangaId: Long?, chapterId: Long?): KokoroPrepareAction {
    val context = LocalContext.current
    val kokoroOn by remember { neuralTtsDebugPreference() }.collectPreference()
    val progress by remember(context) { KokoroPrepareJob.progress(context) }.collectAsState(null)
    val scope = rememberCoroutineScope()
    val queued = stringResource(MR.strings.tsz_kokoro_prepare_queued)
    val label = progress?.let {
        stringResource(
            MR.strings.tsz_kokoro_prepare_progress,
            it.chapter.coerceAtLeast(1),
            it.chapters.coerceAtLeast(1),
        )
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
    return KokoroPrepareAction(onPrepare, label)
}
