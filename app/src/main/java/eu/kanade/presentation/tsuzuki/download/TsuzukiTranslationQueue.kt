package eu.kanade.presentation.tsuzuki.download

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons
import eu.kanade.presentation.theme.tsuzuki.TsuzukiProgressBar
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTile
import eu.kanade.presentation.theme.tsuzuki.case
import eu.kanade.tachiyomi.data.translation.TranslationService
import tachiyomi.domain.translation.model.TranslationProgress
import tachiyomi.domain.translation.model.TranslationTask
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** The Translations tab, with the same rows as the downloads. [status] says what the running translation is doing. */
@Composable
internal fun TsuzukiTranslationQueue(
    tasks: List<TranslationTask>,
    progress: TranslationProgress,
    status: String?,
    currentChapterId: Long?,
    contentPadding: PaddingValues,
    service: TranslationService,
) {
    val groups = tasks.groupBy(TranslationTask::mangaId).map { (mangaId, series) ->
        QueueGroup(
            key = mangaId.toString(),
            title = series.first().mangaTitle.ifBlank { "#$mangaId" },
            source = null,
            rows = series.map { task ->
                val running = progress.isRunning && task.chapterId == currentChapterId
                val languages = "${task.sourceLanguage} → ${task.targetLanguage}"
                QueueRow(
                    id = task.chapterId,
                    title = task.chapterName.ifBlank { "#${task.chapterId}" },
                    state = {
                        val error = task.errorMessage?.takeIf(String::isNotBlank)
                        QueueRowState(
                            progress = if (running) progress.currentChapterProgress else 0f,
                            label = when {
                                error != null -> error
                                running -> "$languages · ${(progress.currentChapterProgress * 100).toInt()}%"
                                else -> languages
                            },
                            failed = error != null,
                            details = error,
                        )
                    },
                    onRemove = { service.dequeue(task.chapterId) },
                    important = running || task.errorMessage != null,
                )
            },
            actions = listOf(
                QueueAction(stringResource(MR.strings.action_move_to_top_all_for_series)) {
                    service.moveMangaToFront(mangaId)
                },
                QueueAction(stringResource(MR.strings.cancel_all_for_series), TsuzukiMenuIcons.cancel, danger = true) {
                    service.dequeueAllForManga(mangaId)
                },
            ),
        )
    }
    TsuzukiQueueList(
        groups = groups,
        contentPadding = contentPadding,
        header = status?.let { text ->
            {
                TsuzukiTile(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), padding = 14.dp) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            TsuzukiTheme.tokens.case(text),
                            color = TsuzukiTheme.tokens.dotOn,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TsuzukiProgressBar(progress = progress.overallProgress, dots = 14, thickness = 4.dp)
                    }
                }
            }
        },
    )
}
