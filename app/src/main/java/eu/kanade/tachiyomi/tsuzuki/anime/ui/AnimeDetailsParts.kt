package eu.kanade.tachiyomi.tsuzuki.anime.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.state.ToggleableState
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.tsuzuki.anime.displayName
import eu.kanade.presentation.tsuzuki.category.TsuzukiPickerDialog
import eu.kanade.presentation.tsuzuki.category.TsuzukiPickerRow
import eu.kanade.presentation.tsuzuki.settings.tsuzukiDialogColor
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import kotlinx.coroutines.flow.map
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import tachiyomi.domain.category.anime.model.AnimeCategory
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** The book details' remove question (RemoveMangaDialog). */
@Composable
internal fun AnimeRemoveDialog(title: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tsuzukiDialogColor() ?: AlertDialogDefaults.containerColor,
        title = { Text(stringResource(MR.strings.are_you_sure)) },
        text = { Text(stringResource(MR.strings.remove_manga, title)) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                onConfirm()
            }) { Text(stringResource(MR.strings.action_remove)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(MR.strings.action_cancel)) }
        },
    )
}

@Composable
internal fun AnimeShelfPicker(
    shelves: List<AnimeCategory>,
    initial: Set<Long>,
    onDismiss: () -> Unit,
    onSave: (Set<Long>) -> Unit,
) {
    var selectedIds by rememberSaveable(initial) { mutableStateOf(initial.toLongArray()) }
    val selection = selectedIds.toSet()
    TsuzukiPickerDialog(
        title = stringResource(MR.strings.action_move_category),
        onDismissRequest = onDismiss,
        onConfirm = { onSave(selection) },
    ) {
        shelves.forEach { shelf ->
            val selected = shelf.id in selection
            TsuzukiPickerRow(shelf.displayName(), ToggleableState(selected)) {
                selectedIds = when {
                    shelf.isSystem -> setOf(0L)
                    selected -> (selection - shelf.id).ifEmpty { setOf(0L) }
                    else -> (selection - 0L) + shelf.id
                }.toLongArray()
            }
        }
    }
}

@Composable
internal fun AnimeCover(
    source: AnimeSource?,
    anime: SAnime,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentDescription: String = "",
    coverUrl: String? = anime.thumbnail_url,
) {
    MangaCover.Book(
        rememberAnimeImage(source, coverUrl),
        modifier = modifier,
        contentDescription = contentDescription,
        onClick = onClick,
        generatedTitle = anime.title,
    )
}

@Composable
internal fun rememberAnimeImage(source: AnimeSource?, url: String?): ImageRequest {
    val context = LocalContext.current
    return remember(context, source, url) {
        val httpSource = source as? AnimeHttpSource
        val urlHost = url?.toHttpUrlOrNull()?.host
        ImageRequest.Builder(context).data(url).apply {
            if (httpSource != null && urlHost != null && urlHost == httpSource.baseUrl.toHttpUrlOrNull()?.host) {
                val headers = NetworkHeaders.Builder().apply {
                    httpSource.headers.forEach { (name, value) -> add(name, value) }
                }.build()
                httpHeaders(headers)
            }
        }.build()
    }
}

/** Days until the earliest episode the source dates in the future (0 = within a day), or null when none is. */
internal fun nextAiringDays(episodes: List<Episode>, now: Long): Int? =
    episodes.asSequence().map { it.dateUpload }.filter { it > now }.minOrNull()
        ?.let { ((it - now) / java.util.concurrent.TimeUnit.DAYS.toMillis(1)).toInt() }
