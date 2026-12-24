package eu.kanade.tachiyomi.tsuzuki.anime.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeEpisodeDisplay
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.LabeledCheckbox
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import androidx.compose.ui.res.stringResource as androidStringResource

/**
 * The episode sort, filters and display a show starts with (books: SetMangaDefaultChapterFlags). It is written to
 * shows that are not in the library yet, so library shows keep their own choice until the person says otherwise.
 */
internal class AnimeEpisodeDefaults(
    private val library: AnimeLibraryStore,
    preferences: PreferenceStore = Injekt.get(),
) {
    private val flags = preferences.getLong("tsuzuki_anime_default_episode_display", 0L)

    var display: AnimeEpisodeDisplay
        get() = AnimeEpisodeDisplay.fromFlags(flags.get())
        set(value) = flags.set(value.toFlags(0L))

    /** Gives [anime] the default; the stored row afterwards. Excluded release groups are kept. */
    suspend fun applyTo(anime: Anime): Anime = withContext(Dispatchers.IO) {
        val default = display
        if (!anime.needsEpisodeDisplay(default)) return@withContext anime
        library.setEpisodeDisplay(anime.id, default)
        library.getAnime(anime.id) ?: anime
    }

    suspend fun applyToLibrary() = withContext(Dispatchers.IO + NonCancellable) {
        val default = display
        library.getLibrary().filter { it.needsEpisodeDisplay(default) }
            .forEach { library.setEpisodeDisplay(it.id, default) }
    }
}

internal fun Anime.needsEpisodeDisplay(default: AnimeEpisodeDisplay): Boolean =
    AnimeEpisodeDisplay.fromFlags(episodeFlags) != default

/** The book chapter dialog's "Set as default" question. */
@Composable
internal fun AnimeEpisodeDefaultsDialog(onDismiss: () -> Unit, onConfirm: (applyToLibrary: Boolean) -> Unit) {
    var applyToLibrary by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tsuzukiMenuLabel(androidStringResource(R.string.tsz_anime_more_episode_settings))) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(MR.strings.confirm_set_chapter_settings))
                LabeledCheckbox(
                    label = stringResource(MR.strings.also_set_chapter_settings_for_library),
                    checked = applyToLibrary,
                    onCheckedChange = { applyToLibrary = it },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    onConfirm(applyToLibrary)
                },
            ) { Text(stringResource(MR.strings.action_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(MR.strings.action_cancel)) }
        },
    )
}
