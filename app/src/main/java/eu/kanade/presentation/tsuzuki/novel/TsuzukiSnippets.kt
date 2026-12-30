package eu.kanade.presentation.tsuzuki.novel

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.reader.settings.CodeSnippet
import eu.kanade.presentation.reader.settings.SnippetEditDialog
import eu.kanade.presentation.reader.settings.SnippetJson
import eu.kanade.presentation.reader.settings.decodeCategoriesOrNull
import eu.kanade.presentation.reader.settings.decodeSnippetsOrNull
import eu.kanade.presentation.reader.settings.safeTitle
import eu.kanade.presentation.reader.settings.withoutCategory
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import tachiyomi.core.common.preference.Preference
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** The CSS and JS snippets of the web view reader, each list with its own switch and categories. */
@Composable
internal fun TsuzukiSnippets(preferences: ReaderPreferences) {
    SnippetList(
        title = TDMR.strings.pref_novel_css_snippets,
        addTitle = TDMR.strings.novel_add_css_snippet,
        editTitle = TDMR.strings.novel_edit_css_snippet,
        script = false,
        enabledPref = preferences.novelCssSnippetsEnabled,
        snippetsPref = preferences.novelCustomCssSnippets,
        categoriesPref = preferences.novelCssCategories,
    )
    SnippetList(
        title = TDMR.strings.pref_novel_js_snippets,
        addTitle = TDMR.strings.novel_add_js_snippet,
        editTitle = TDMR.strings.novel_edit_js_snippet,
        script = true,
        enabledPref = preferences.novelJsSnippetsEnabled,
        snippetsPref = preferences.novelCustomJsSnippets,
        categoriesPref = preferences.novelJsCategories,
    )
}

private val snippetSpec = GroupedItemSpec<CodeSnippet>(
    id = { it.id },
    title = { it.title },
    enabled = { it.enabled },
    categoryId = { it.categoryId },
    withEnabled = { snippet, enabled -> snippet.copy(enabled = enabled) },
    withoutCategory = { snippets, id -> snippets.withoutCategory(id) },
)

@Composable
private fun SnippetList(
    title: StringResource,
    addTitle: StringResource,
    editTitle: StringResource,
    script: Boolean,
    enabledPref: Preference<Boolean>,
    snippetsPref: Preference<String>,
    categoriesPref: Preference<String>,
) {
    val json by snippetsPref.collectAsState()
    val categoriesJson by categoriesPref.collectAsState()
    val snippets = remember(json) { decodeSnippetsOrNull(json) }
    val categories = remember(categoriesJson) { decodeCategoriesOrNull(categoriesJson) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var addingTo by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by retain { mutableStateOf<CodeSnippet?>(null) }

    fun save(updated: List<CodeSnippet>) = snippetsPref.set(SnippetJson.encodeToString(updated))

    TsuzukiGroupedRules(
        title = stringResource(title),
        enabledPref = enabledPref,
        categoriesPref = categoriesPref,
        items = snippets,
        spec = snippetSpec,
        emptyText = stringResource(TDMR.strings.novel_no_snippets),
        addText = stringResource(TDMR.strings.novel_add_snippet),
        deleteText = stringResource(TDMR.strings.novel_delete_snippet_confirm),
        onSave = ::save,
        onAdd = {
            addingTo = it
            adding = true
        },
        onEdit = { editing = it },
    ) { snippet, alpha ->
        Text(
            text = snippet.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }

    if (snippets == null || categories == null || (!adding && editing == null)) return
    val current = editing
    fun close() {
        adding = false
        editing = null
    }
    SnippetEditDialog(
        title = stringResource(if (current != null) editTitle else addTitle),
        initialSnippet = current,
        focusCodeFieldByDefault = current != null,
        showRunOnAppend = script,
        existingSafeTitles = snippets.filterNot { it.id == current?.id }.mapTo(mutableSetOf()) { it.safeTitle() },
        onDismiss = ::close,
        onConfirm = { snippet ->
            val known = current != null && snippets.any { it.id == current.id }
            save(if (known) snippets.map { if (it.id == current.id) snippet else it } else snippets + snippet)
            close()
        },
        categories = categories,
        newCategoryId = addingTo,
    )
}
