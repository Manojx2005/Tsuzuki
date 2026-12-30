package eu.kanade.presentation.tsuzuki.novel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.presentation.reader.settings.SnippetCategory
import eu.kanade.presentation.reader.settings.SnippetJson
import eu.kanade.presentation.reader.settings.decodeCategoriesOrNull
import eu.kanade.presentation.reader.settings.hasName
import eu.kanade.presentation.reader.settings.moveCategory
import eu.kanade.presentation.reader.settings.moveWithinGroup
import eu.kanade.presentation.reader.settings.removeCategory
import eu.kanade.presentation.reader.settings.renameCategory
import eu.kanade.presentation.reader.settings.toggleCategoryEnabled
import eu.kanade.presentation.theme.tsuzuki.TsuzukiPill
import eu.kanade.presentation.theme.tsuzuki.TsuzukiSectionLabel
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTile
import eu.kanade.presentation.theme.tsuzuki.tsuzukiClickable
import eu.kanade.presentation.tsuzuki.components.rememberSavedFor
import eu.kanade.presentation.tsuzuki.settings.tsuzukiCase
import eu.kanade.presentation.tsuzuki.settings.tsuzukiDialogColor
import tachiyomi.core.common.preference.Preference
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** How [TsuzukiGroupedRules] reads and changes one kind of item: a replace rule or a CSS / JS snippet. */
internal class GroupedItemSpec<T>(
    val id: (T) -> String,
    val title: (T) -> String,
    val enabled: (T) -> Boolean,
    val categoryId: (T) -> String?,
    val withEnabled: (T, Boolean) -> T,
    val withoutCategory: (List<T>, String) -> List<T>,
)

/**
 * A list of replace rules or snippets with its own switch, sorted into categories. A category's switch turns its
 * items off without touching their own switches. [items] is null when the saved list can't be read; it is then
 * shown as such and never written, so nothing is lost.
 */
@Composable
internal fun <T> TsuzukiGroupedRules(
    title: String,
    enabledPref: Preference<Boolean>,
    categoriesPref: Preference<String>,
    items: List<T>?,
    spec: GroupedItemSpec<T>,
    emptyText: String,
    addText: String,
    deleteText: String,
    onSave: (List<T>) -> Unit,
    onAdd: (categoryId: String?) -> Unit,
    onEdit: (T) -> Unit,
    itemContent: @Composable (item: T, alpha: Float) -> Unit,
) {
    val sectionOn by enabledPref.collectAsState()
    val categoriesJson by categoriesPref.collectAsState()
    val categories = remember(categoriesJson) { decodeCategoriesOrNull(categoriesJson) }
    var closed by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var naming by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingItem by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingCategory by rememberSaveable { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TsuzukiSectionLabel(
                text = title,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 4.dp, end = 8.dp),
            )
            if (items != null && categories != null) {
                OverflowMenu { close ->
                    MenuItem(stringResource(MR.strings.action_add_category)) {
                        close()
                        naming = NEW_CATEGORY
                    }
                    if (items.size > 1) {
                        MenuItem(stringResource(TDMR.strings.novel_snippets_enabled_first)) {
                            close()
                            onSave(items.sortedByDescending(spec.enabled))
                        }
                    }
                }
            }
            RuleSwitch(sectionOn, title) { enabledPref.set(it) }
        }

        if (items == null || categories == null) {
            Text(
                text = stringResource(TDMR.strings.novel_snippets_load_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            return@Column
        }

        val known = categories.mapTo(HashSet()) { it.id }
        val groupOf = { item: T -> spec.categoryId(item)?.takeIf(known::contains) }
        val groups = items.groupBy(groupOf)

        @Composable
        fun Tiles(group: List<T>, on: Boolean) {
            group.forEachIndexed { index, item ->
                val id = spec.id(item)
                ItemTile(
                    title = spec.title(item),
                    checked = spec.enabled(item),
                    first = index == 0,
                    last = index == group.lastIndex,
                    onToggle = {
                        onSave(items.map { if (spec.id(it) == id) spec.withEnabled(it, !spec.enabled(it)) else it })
                    },
                    onMove = { delta -> onSave(items.moveWithinGroup(id, delta, spec.id, groupOf)) },
                    onEdit = { onEdit(item) },
                    onDelete = { deletingItem = id },
                ) {
                    itemContent(item, if (on && spec.enabled(item)) 1f else 0.5f)
                }
            }
        }

        categories.forEachIndexed { index, category ->
            val group = groups[category.id].orEmpty()
            val open = category.id !in closed
            CategoryHeader(
                category = category,
                enabledCount = if (category.manuallyEnabled) group.count(spec.enabled) else 0,
                totalCount = group.size,
                open = open,
                first = index == 0,
                last = index == categories.lastIndex,
                onOpen = { closed = if (open) closed + category.id else closed - category.id },
                onToggle = { categoriesPref.save(toggleCategoryEnabled(categories, category.id)) },
                onAdd = {
                    closed = closed - category.id
                    onAdd(category.id)
                },
                onRename = { naming = category.id },
                onMove = { delta -> categoriesPref.save(categories.moveCategory(category.id, delta)) },
                onDelete = { deletingCategory = category.id },
            )
            if (open) {
                Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tiles(group, sectionOn && category.manuallyEnabled)
                }
            }
        }
        Tiles(groups[null].orEmpty(), sectionOn)
        if (items.isEmpty()) {
            Text(
                text = emptyText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        AddButton(addText) { onAdd(null) }
    }

    if (items == null || categories == null) return

    naming?.let { id ->
        val category = categories.firstOrNull { it.id == id }
        CategoryNameDialog(
            category = category,
            categories = categories,
            onDismiss = { naming = null },
            onConfirm = { name ->
                categoriesPref.save(
                    if (category == null) {
                        categories + SnippetCategory(name = name)
                    } else {
                        renameCategory(categories, category.id, name)
                    },
                )
                naming = null
            },
        )
    }
    deletingItem?.let { id ->
        ConfirmDelete(
            text = deleteText,
            onDismiss = { deletingItem = null },
            onConfirm = {
                onSave(items.filterNot { spec.id(it) == id })
                deletingItem = null
            },
        )
    }
    deletingCategory?.let { id ->
        ConfirmDelete(
            text = stringResource(TDMR.strings.novel_delete_category_confirm),
            onDismiss = { deletingCategory = null },
            onConfirm = {
                onSave(spec.withoutCategory(items, id))
                categoriesPref.save(removeCategory(categories, id))
                deletingCategory = null
            },
        )
    }
}

/** The category of a rule or snippet, chosen in its dialog. Nothing is shown while there are no categories. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RuleCategoryChoice(
    categories: List<SnippetCategory>,
    selected: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (categories.isEmpty()) return
    val current = selected?.takeIf { id -> categories.any { it.id == id } }
    Column(modifier) {
        TsuzukiSectionLabel(
            text = stringResource(TDMR.strings.novel_category_picker_label),
            contentPadding = PaddingValues(top = 6.dp, bottom = 6.dp),
        )
        FlowRow(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TsuzukiPill(
                text = stringResource(TDMR.strings.novel_category_none),
                selected = current == null,
                onClick = { onSelect(null) },
                role = Role.RadioButton,
            )
            categories.forEach { category ->
                TsuzukiPill(
                    text = category.name,
                    selected = current == category.id,
                    onClick = { onSelect(category.id) },
                    role = Role.RadioButton,
                )
            }
        }
    }
}

private const val NEW_CATEGORY = ""

private fun Preference<String>.save(categories: List<SnippetCategory>) = set(SnippetJson.encodeToString(categories))

@Composable
private fun RuleSwitch(checked: Boolean, label: String, onChange: (Boolean) -> Unit) {
    val tokens = TsuzukiTheme.tokens
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        modifier = Modifier.semantics { contentDescription = label },
        colors = SwitchDefaults.colors(checkedTrackColor = tokens.accent, checkedThumbColor = tokens.onAccent),
    )
}

@Composable
private fun OverflowMenu(content: @Composable (close: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                Icons.Outlined.MoreVert,
                contentDescription = stringResource(MR.strings.action_menu_overflow_description),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) { content { open = false } }
    }
}

@Composable
private fun MenuItem(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(text) }, onClick = onClick, enabled = enabled)
}

@Composable
private fun CategoryHeader(
    category: SnippetCategory,
    enabledCount: Int,
    totalCount: Int,
    open: Boolean,
    first: Boolean,
    last: Boolean,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onAdd: () -> Unit,
    onRename: () -> Unit,
    onMove: (Int) -> Unit,
    onDelete: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .tsuzukiClickable(
                    role = Role.Button,
                    onClickLabel = stringResource(
                        if (open) MR.strings.manga_info_collapse else MR.strings.manga_info_expand,
                    ),
                    onClick = onOpen,
                )
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (open) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier.padding(end = 8.dp).size(20.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = tsuzukiCase(
                        stringResource(TDMR.strings.novel_category_counts, enabledCount, totalCount),
                    ).orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                )
            }
        }
        OverflowMenu { close ->
            MenuItem(stringResource(TDMR.strings.novel_category_add_item)) {
                close()
                onAdd()
            }
            MenuItem(stringResource(MR.strings.action_rename_category)) {
                close()
                onRename()
            }
            MenuItem(stringResource(TDMR.strings.novel_snippet_move_up), enabled = !first) {
                close()
                onMove(-1)
            }
            MenuItem(stringResource(TDMR.strings.novel_snippet_move_down), enabled = !last) {
                close()
                onMove(1)
            }
            MenuItem(stringResource(MR.strings.action_delete)) {
                close()
                onDelete()
            }
        }
        RuleSwitch(category.manuallyEnabled, category.name) { onToggle() }
    }
}

@Composable
private fun ItemTile(
    title: String,
    checked: Boolean,
    first: Boolean,
    last: Boolean,
    onToggle: () -> Unit,
    onMove: (Int) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    content: @Composable () -> Unit,
) {
    TsuzukiTile(
        modifier = Modifier.fillMaxWidth().tsuzukiClickable(role = Role.Button, onClick = onEdit),
        padding = 14.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { content() }
            OverflowMenu { close ->
                MenuItem(stringResource(TDMR.strings.novel_snippet_move_up), enabled = !first) {
                    close()
                    onMove(-1)
                }
                MenuItem(stringResource(TDMR.strings.novel_snippet_move_down), enabled = !last) {
                    close()
                    onMove(1)
                }
                MenuItem(stringResource(MR.strings.action_delete)) {
                    close()
                    onDelete()
                }
            }
            RuleSwitch(checked, title) { onToggle() }
        }
    }
}

@Composable
private fun AddButton(text: String, onClick: () -> Unit) {
    val tokens = TsuzukiTheme.tokens
    Row(
        Modifier
            .fillMaxWidth()
            .tsuzukiClickable(role = Role.Button, onClick = onClick)
            .height(56.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(tokens.accent),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Outlined.Add, contentDescription = null, tint = tokens.onAccent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.size(8.dp))
        Text(
            text = tsuzukiCase(text).orEmpty(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = tokens.onAccent,
        )
    }
}

@Composable
private fun CategoryNameDialog(
    category: SnippetCategory?,
    categories: List<SnippetCategory>,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by rememberSavedFor(category?.id) { category?.name.orEmpty() }
    val trimmed = name.trim()
    val taken = categories.hasName(trimmed, exceptId = category?.id)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tsuzukiDialogColor() ?: MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(TsuzukiTheme.tokens.tileRadius),
        title = {
            Text(
                tsuzukiCase(
                    stringResource(
                        if (category == null) MR.strings.action_add_category else MR.strings.action_rename_category,
                    ),
                ).orEmpty(),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(tsuzukiCase(stringResource(MR.strings.name)).orEmpty()) },
                singleLine = true,
                isError = taken,
                supportingText = if (taken) {
                    { Text(stringResource(MR.strings.error_category_exists)) }
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(enabled = trimmed.isNotEmpty() && !taken, onClick = { onConfirm(trimmed) }) {
                Text(tsuzukiCase(stringResource(MR.strings.action_save)).orEmpty(), fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tsuzukiCase(stringResource(MR.strings.action_cancel)).orEmpty()) }
        },
    )
}

@Composable
private fun ConfirmDelete(text: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tsuzukiDialogColor() ?: MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(TsuzukiTheme.tokens.tileRadius),
        title = { Text(tsuzukiCase(stringResource(MR.strings.action_delete)).orEmpty()) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(tsuzukiCase(stringResource(MR.strings.action_delete)).orEmpty(), fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tsuzukiCase(stringResource(MR.strings.action_cancel)).orEmpty()) }
        },
    )
}
