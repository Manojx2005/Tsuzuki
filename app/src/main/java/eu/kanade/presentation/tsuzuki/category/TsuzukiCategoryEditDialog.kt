package eu.kanade.presentation.tsuzuki.category

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.category.components.ContentTypeOption
import eu.kanade.presentation.tsuzuki.components.rememberSavedFor
import tachiyomi.domain.category.model.Category
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** The name of a category and whether it holds manga, novels or both. */
@Composable
internal fun CategoryEditDialog(
    category: Category,
    otherNames: List<String>,
    onDismissRequest: () -> Unit,
    onConfirm: (name: String, contentType: Int) -> Unit,
) {
    var name by rememberSavedFor(category.id) { category.name }
    var contentType by rememberSavedFor(category.id) { category.contentType }
    val nameTaken = name != category.name && name in otherNames
    val changed = name != category.name || contentType != category.contentType

    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            TextButton(
                enabled = name.isNotEmpty() && !nameTaken && changed,
                onClick = {
                    // Closed first: saving may open the question about books that no longer fit.
                    onDismissRequest()
                    onConfirm(name, contentType)
                },
            ) {
                Text(stringResource(MR.strings.action_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) { Text(stringResource(MR.strings.action_cancel)) }
        },
        title = { Text(stringResource(TDMR.strings.action_edit_category)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(MR.strings.name)) },
                    supportingText = {
                        Text(
                            stringResource(
                                if (nameTaken) {
                                    MR.strings.error_category_exists
                                } else {
                                    MR.strings.information_required_plain
                                },
                            ),
                        )
                    },
                    isError = nameTaken,
                    singleLine = true,
                )
                Text(
                    text = stringResource(TDMR.strings.category_content_type),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 4.dp),
                )
                listOf(
                    Category.CONTENT_TYPE_ALL to TDMR.strings.category_content_type_all,
                    Category.CONTENT_TYPE_MANGA to TDMR.strings.category_content_type_manga,
                    Category.CONTENT_TYPE_NOVEL to TDMR.strings.category_content_type_novel,
                ).forEach { (type, label) ->
                    ContentTypeOption(
                        text = stringResource(label),
                        selected = contentType == type,
                        onClick = { contentType = type },
                    )
                }
            }
        },
    )
}

/** Asks before a new type takes [misfits] books out of the category. The books stay in the library. */
@Composable
internal fun CategoryTypeChangeDialog(
    name: String,
    misfits: Int,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            TextButton(
                onClick = {
                    onDismissRequest()
                    onConfirm()
                },
            ) {
                Text(stringResource(MR.strings.action_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) { Text(stringResource(MR.strings.action_cancel)) }
        },
        title = { Text(stringResource(TDMR.strings.category_content_type_change_title)) },
        text = {
            Text(pluralStringResource(TDMR.plurals.category_content_type_change_message, misfits, misfits, name))
        },
    )
}
