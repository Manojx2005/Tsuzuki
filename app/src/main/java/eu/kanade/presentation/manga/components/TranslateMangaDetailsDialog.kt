package eu.kanade.presentation.manga.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.data.translation.MangaDetailsTranslationPreview
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Data class to hold all translation results
 */
data class TranslatedMangaDetails(
    val translatedTitle: String? = null,
    val translatedDescription: String? = null,
    val translatedGenres: List<String>? = null,
    val addToAltTitles: Boolean = true,
    val saveTagsToNotes: Boolean = false,
    val mergeGenres: Boolean = true, // Merge translated genres with existing ones (not replace)
)

@Composable
fun TranslateMangaDetailsDialog(
    manga: Manga,
    preview: MangaDetailsTranslationPreview?,
    onDismissRequest: () -> Unit,
    onConfirm: (details: TranslatedMangaDetails) -> Unit,
) {
    val translatedTitle = preview?.title
    val translatedDescription = preview?.description
    val translatedGenres = preview?.genres
    val error = preview?.error
    val isTranslating = preview == null
    var addToAltTitles by rememberSaveable(manga.id) { mutableStateOf(true) }
    var saveTagsToNotes by rememberSaveable(manga.id) { mutableStateOf(false) }
    var translateGenres by rememberSaveable(manga.id) { mutableStateOf(true) }
    var mergeGenres by rememberSaveable(manga.id) { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(TDMR.strings.translate_details_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (isTranslating) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.padding(horizontal = 8.dp))
                        Text(stringResource(TDMR.strings.translate_details_translating))
                    }
                } else if (error != null) {
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    // Original title
                    Text(
                        text = stringResource(TDMR.strings.translate_details_original_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = manga.title,
                        style = MaterialTheme.typography.bodyMedium,
                    )

                    // Translated title
                    if (translatedTitle != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(TDMR.strings.translate_details_translated_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = translatedTitle,
                            style = MaterialTheme.typography.bodyMedium,
                        )

                        // Checkbox to add to alt titles
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = addToAltTitles,
                                onCheckedChange = { addToAltTitles = it },
                            )
                            Text(
                                text = stringResource(TDMR.strings.translate_details_add_alt_titles),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }

                        // Checkbox to save tags to notes
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = saveTagsToNotes,
                                onCheckedChange = { saveTagsToNotes = it },
                            )
                            Text(
                                text = stringResource(TDMR.strings.translate_details_save_tags_notes),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }

                    // Original description
                    if (!manga.description.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(TDMR.strings.translate_details_original_desc),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = manga.description!!.take(200) + if (manga.description!!.length > 200) "..." else "",
                            style = MaterialTheme.typography.bodySmall,
                        )

                        // Translated description
                        if (translatedDescription != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(TDMR.strings.translate_details_translated_desc),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text =
                                translatedDescription.take(200) +
                                    if (translatedDescription.length > 200) "..." else "",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }

                    // Original genres
                    if (!manga.genre.isNullOrEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(TDMR.strings.translate_details_original_genres),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text =
                            manga.genre!!.take(10).joinToString(", ") + if (manga.genre!!.size > 10) "..." else "",
                            style = MaterialTheme.typography.bodySmall,
                        )

                        // Translated genres
                        if (translatedGenres != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(TDMR.strings.translate_details_translated_genres),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text =
                                translatedGenres.take(10).joinToString(", ") +
                                    if (translatedGenres.size > 10) "..." else "",
                                style = MaterialTheme.typography.bodySmall,
                            )

                            // Checkbox to save translated genres
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = translateGenres,
                                    onCheckedChange = { translateGenres = it },
                                )
                                Text(
                                    text = stringResource(TDMR.strings.translate_details_save_genres),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }

                            // Checkbox to merge genres (add to existing) or replace
                            if (translateGenres) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp, start = 24.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = mergeGenres,
                                        onCheckedChange = { mergeGenres = it },
                                    )
                                    Text(
                                        text = stringResource(TDMR.strings.translate_details_merge_genres),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        TranslatedMangaDetails(
                            translatedTitle = translatedTitle,
                            translatedDescription = translatedDescription,
                            translatedGenres = if (translateGenres) translatedGenres else null,
                            addToAltTitles = addToAltTitles,
                            saveTagsToNotes = saveTagsToNotes,
                            mergeGenres = mergeGenres,
                        ),
                    )
                },
                enabled =
                !isTranslating &&
                    (translatedTitle != null || translatedDescription != null || translatedGenres != null),
            ) {
                Text(stringResource(MR.strings.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(MR.strings.action_cancel))
            }
        },
    )
}

internal fun translationFailureMessage(fallback: String, detail: String?): String =
    detail?.takeIf { it.isNotBlank() }?.let { "$fallback: $it" } ?: fallback
