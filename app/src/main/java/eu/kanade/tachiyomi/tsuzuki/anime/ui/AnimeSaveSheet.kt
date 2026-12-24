package eu.kanade.tachiyomi.tsuzuki.anime.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.tsuzuki.TsuzukiModalBottomSheet
import eu.kanade.presentation.theme.tsuzuki.TsuzukiPill
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.tsuzukiClickable
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloadStatus
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeSaveOption
import eu.kanade.tachiyomi.tsuzuki.anime.download.animeEpisodesToSave
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import androidx.compose.ui.res.stringResource as androidStringResource

/**
 * The Save tile's sheet, laid out like the book download sheet: next episodes, unwatched, bookmarked or all, or
 * [onChoose] to tick them in the list. [ordered] is in number order.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AnimeSaveSheet(
    ordered: List<Episode>,
    statuses: Map<Long, AnimeDownloadStatus>,
    onDismiss: () -> Unit,
    onChoose: () -> Unit,
    onSave: (List<Episode>) -> Unit,
) {
    val tokens = TsuzukiTheme.tokens
    var option by rememberSaveable { mutableStateOf(AnimeSaveOption.NEXT_5) }
    val episodes = remember(ordered, statuses, option) { animeEpisodesToSave(option, ordered, statuses) }
    TsuzukiModalBottomSheet(onDismissRequest = onDismiss) { close ->
        Column(Modifier.fillMaxWidth().heightIn(max = 740.dp)) {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Text(
                    tsuzukiMenuLabel(androidStringResource(R.string.tsz_anime_more_save_title)),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineLarge,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AnimeSaveOption.entries.forEach { value ->
                        TsuzukiPill(
                            text = value.label(),
                            selected = option == value,
                            modifier = Modifier.semantics { this.selected = option == value },
                            role = Role.RadioButton,
                            onClick = { option = value },
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth()
                        .tsuzukiClickable(role = Role.Button) {
                            close {
                                onChoose()
                                onDismiss()
                            }
                        }
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        tsuzukiMenuLabel(androidStringResource(R.string.tsz_anime_more_choose)),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge,
                        color = tokens.dotOn.copy(alpha = 0.72f),
                    )
                    Icon(
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = tokens.dotOn.copy(alpha = 0.72f),
                    )
                }
            }
            Button(
                onClick = {
                    close {
                        onSave(episodes)
                        onDismiss()
                    }
                },
                enabled = episodes.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp).heightIn(min = 56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent, contentColor = tokens.onAccent),
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null, Modifier.padding(end = 8.dp))
                Text(
                    tsuzukiMenuLabel(
                        pluralStringResource(R.plurals.tsz_anime_more_save_count, episodes.size, episodes.size),
                    ),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun AnimeSaveOption.label(): String = when (this) {
    AnimeSaveOption.NEXT_1,
    AnimeSaveOption.NEXT_5,
    AnimeSaveOption.NEXT_10,
    AnimeSaveOption.NEXT_25,
    -> checkNotNull(amount).let { pluralStringResource(R.plurals.tsz_anime_more_save_next, it, it) }
    AnimeSaveOption.UNWATCHED -> androidStringResource(R.string.tsz_anime_unwatched)
    AnimeSaveOption.BOOKMARKED -> stringResource(MR.strings.download_bookmarked)
    AnimeSaveOption.ALL -> stringResource(MR.strings.tsz_download_all)
}
