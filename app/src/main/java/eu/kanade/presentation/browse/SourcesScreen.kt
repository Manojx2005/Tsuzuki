package eu.kanade.presentation.browse

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.browse.components.BaseSourceItem
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.presentation.tsuzuki.browse.TsuzukiSourceRow
import eu.kanade.presentation.tsuzuki.browse.TsuzukiTabletBrowse
import eu.kanade.presentation.tsuzuki.browse.mangaSourceTiles
import eu.kanade.presentation.tsuzuki.browse.tsuzukiSelectedSource
import eu.kanade.presentation.tsuzuki.settings.isTsuzukiStyle
import eu.kanade.presentation.util.isTabletUi
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.ui.browse.source.SourcesViewModel
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceViewModel.Listing
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.domain.source.model.Pin
import tachiyomi.domain.source.model.Source
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.SECONDARY_ALPHA
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.components.material.topSmallPaddingValues
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.theme.header
import tachiyomi.presentation.core.util.plus
import tachiyomi.source.local.isLocal

@Composable
fun SourcesScreen(
    state: SourcesViewModel.State,
    contentPadding: PaddingValues,
    onClickItem: (Source, Listing) -> Unit,
    onClickPin: (Source) -> Unit,
    onLongClickPin: (Source) -> Unit,
    onRemoveFromGroup: (Source, String) -> Unit,
    onLongClickItem: (Source) -> Unit,
    onClickGlobalSearch: (() -> Unit)? = null,
    mangaFooter: (@Composable () -> Unit)? = null,
) {
    val showMangaTiles = mangaFooter != null && isTsuzukiStyle()
    val items = remember(state.items, showMangaTiles) {
        if (showMangaTiles) mangaSourceTiles(state.items) else state.items
    }
    val sourceList: @Composable (Long?, (Source, Listing) -> Unit) -> Unit = { selectedId, onSelect ->
        SourcesList(
            state.copy(items = items), contentPadding, onSelect, onClickPin, onLongClickPin,
            onRemoveFromGroup, onLongClickItem, onClickGlobalSearch, selectedId,
            mangaFooter = mangaFooter.takeIf { showMangaTiles },
        )
    }
    // Two panes only when the window is wide enough for source names beside the preview (tablet landscape).
    if (isTsuzukiStyle() && isTabletUi() && LocalConfiguration.current.screenWidthDp >= 900) {
        TsuzukiTabletBrowse(
            items = items,
            contentPadding = contentPadding,
            onOpen = onClickItem,
            sourceList = sourceList,
        )
        return
    }
    sourceList(null, onClickItem)
}

@Composable
private fun SourcesList(
    state: SourcesViewModel.State,
    contentPadding: PaddingValues,
    onClickItem: (Source, Listing) -> Unit,
    onClickPin: (Source) -> Unit,
    onLongClickPin: (Source) -> Unit,
    onRemoveFromGroup: (Source, String) -> Unit,
    onLongClickItem: (Source) -> Unit,
    onClickGlobalSearch: (() -> Unit)?,
    selectedId: Long?,
    mangaFooter: (@Composable () -> Unit)?,
) {
    val tsuzuki = eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme.tokens.style !=
        eu.kanade.presentation.theme.tsuzuki.TsuzukiStyle.NONE
    when {
        state.isLoading -> LoadingScreen(Modifier.padding(contentPadding))
        state.isEmpty -> if (mangaFooter == null) {
            EmptyScreen(stringRes = MR.strings.source_empty_screen, modifier = Modifier.padding(contentPadding))
        } else {
            Column(Modifier.padding(contentPadding)) {
                mangaFooter()
                EmptyScreen(stringRes = MR.strings.source_empty_screen)
            }
        }
        else -> {
            ScrollbarLazyColumn(
                contentPadding = contentPadding + topSmallPaddingValues,
            ) {
                val pinnedRows: Map<Int, List<Source>> = if (tsuzuki) pinnedSections(state.items) else emptyMap()
                val hiddenRows = pinnedRows.values.flatten().let { pinned ->
                    state.items.indices.filter { i ->
                        val m = state.items[i]
                        m is SourceUiModel.Item && m.sectionKey.isEmpty() && pinnedRows.any { (h, list) ->
                            i > h && i <= h + list.size
                        }
                    }.toSet()
                }
                // Tsuzuki themes: "search every source" tile on top (board "Browse").
                if (tsuzuki && onClickGlobalSearch != null) {
                    item(key = "tsuzuki_global_search") {
                        eu.kanade.presentation.tsuzuki.browse.TsuzukiGlobalSearchTile(
                            sourceCount = state.items.filterIsInstance<SourceUiModel.Item>().distinctBy {
                                it.source.id
                            }.size,
                            onClick = onClickGlobalSearch,
                        )
                    }
                }
                itemsIndexed(
                    items = state.items,
                    contentType = { _, it ->
                        when (it) {
                            is SourceUiModel.Header -> "header"
                            is SourceUiModel.Item -> "item"
                        }
                    },
                    key = { _, it ->
                        when (it) {
                            is SourceUiModel.Header -> it.hashCode()
                            is SourceUiModel.Item -> "source-${it.sectionKey}-${it.source.key()}"
                        }
                    },
                ) { index, model ->
                    when (model) {
                        is SourceUiModel.Header -> if (tsuzuki) {
                            androidx.compose.foundation.layout.Column(Modifier.animateItem()) {
                                eu.kanade.presentation.theme.tsuzuki.TsuzukiSectionLabel(
                                    text = if (model.isGroup) {
                                        model.language
                                    } else {
                                        LocaleHelper.getSourceDisplayName(model.language, LocalContext.current)
                                    },
                                )
                                pinnedRows[index]?.let { pinned ->
                                    eu.kanade.presentation.tsuzuki.browse.TsuzukiPinnedSources(
                                        sources = pinned,
                                        onClick = { onClickItem(it, Listing.Popular) },
                                        onLongClick = onLongClickItem,
                                        onUnpin = onClickPin,
                                        selectedId = selectedId,
                                        showLocalMangaInfo = mangaFooter != null,
                                    )
                                }
                            }
                        } else {
                            SourceHeader(
                                modifier = Modifier.animateItem(),
                                language = model.language,
                                isGroup = model.isGroup,
                            )
                        }
                        is SourceUiModel.Item -> if (index in hiddenRows) {
                            // Shown in the pinned tile grid above.
                        } else {
                            SourceItem(
                                modifier = Modifier
                                    .animateItem()
                                    .then(
                                        if (tsuzuki) {
                                            // Rows between two headers form one tile.
                                            eu.kanade.presentation.tsuzuki.browse.tsuzukiGroupedTile(
                                                first = state.items.getOrNull(index - 1) !is SourceUiModel.Item,
                                                last = state.items.getOrNull(index + 1) !is SourceUiModel.Item,
                                            )
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .tsuzukiSelectedSource(model.source.id == selectedId),
                                source = model.source,
                                hasDefaultPreset = model.hasDefaultPreset,
                                alwaysShowLanguage = mangaFooter != null,
                                groupSection = model.sectionKey.ifEmpty { null },
                                onClickItem = onClickItem,
                                onLongClickItem = onLongClickItem,
                                onClickPin = onClickPin,
                                onLongClickPin = onLongClickPin,
                                onRemoveFromGroup = onRemoveFromGroup,
                            )
                        }
                    }
                }
                // Tsuzuki: the "add extension repos" card is only for people with no online manga source yet.
                val hasOnlineSource = state.items.any { it is SourceUiModel.Item && !it.source.isLocal() }
                if (mangaFooter != null && !hasOnlineSource) {
                    item(key = "tsuzuki_manga_repos", content = { mangaFooter() })
                }
            }
        }
    }
}

@Composable
private fun SourceHeader(
    language: String,
    modifier: Modifier = Modifier,
    isGroup: Boolean = false,
) {
    val context = LocalContext.current
    val title = if (isGroup) language else LocaleHelper.getSourceDisplayName(language, context)
    Text(
        text = tsuzukiMenuLabel(title),
        modifier = modifier
            .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
        style = if (isTsuzukiStyle()) MaterialTheme.typography.labelMedium else MaterialTheme.typography.header,
    )
}

@Composable
private fun SourceItem(
    source: Source,
    hasDefaultPreset: Boolean,
    alwaysShowLanguage: Boolean = false,
    groupSection: String?,
    onClickItem: (Source, Listing) -> Unit,
    onLongClickItem: (Source) -> Unit,
    onClickPin: (Source) -> Unit,
    onLongClickPin: (Source) -> Unit,
    onRemoveFromGroup: (Source, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isTsuzukiStyle()) {
        TsuzukiSourceRow(
            source = source,
            showHealth = true,
            showLanguage = alwaysShowLanguage || groupSection != null,
            onOpen = { onClickItem(source, Listing.Popular) },
            onOptions = { onLongClickItem(source) },
            onPreset = if (hasDefaultPreset) {
                { onClickItem(source, Listing.Search(query = null, filters = FilterList())) }
            } else {
                null
            },
            onLatest = if (source.supportsLatest) {
                { onClickItem(source, Listing.Latest) }
            } else {
                null
            },
            pin = {
                SourcePinButton(
                    source = source,
                    groupSection = groupSection,
                    onClickPin = onClickPin,
                    onLongClickPin = onLongClickPin,
                    onRemoveFromGroup = onRemoveFromGroup,
                    modifier = Modifier.size(48.dp),
                )
            },
            modifier = modifier,
        )
        return
    }
    BaseSourceItem(
        modifier = modifier,
        source = source,
        onClickItem = { onClickItem(source, Listing.Popular) },
        onLongClickItem = { onLongClickItem(source) },
        action = {
            if (hasDefaultPreset) {
                IconButton(onClick = { onClickItem(source, Listing.Search(query = null, filters = FilterList())) }) {
                    Icon(
                        imageVector = Icons.Outlined.FilterList,
                        tint = MaterialTheme.colorScheme.primary,
                        contentDescription = stringResource(MR.strings.action_filter),
                    )
                }
            }
            if (source.supportsLatest) {
                TextButton(onClick = { onClickItem(source, Listing.Latest) }) {
                    Text(
                        text = stringResource(MR.strings.latest),
                        style = LocalTextStyle.current.copy(
                            color = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }
            }
            SourcePinButton(
                source = source,
                groupSection = groupSection,
                onClickPin = onClickPin,
                onLongClickPin = onLongClickPin,
                onRemoveFromGroup = onRemoveFromGroup,
            )
        },
    )
}

@Composable
private fun SourcePinButton(
    source: Source,
    groupSection: String?,
    onClickPin: (Source) -> Unit,
    onLongClickPin: (Source) -> Unit,
    onRemoveFromGroup: (Source, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isPinned = Pin.Pinned in source.pin
    val isInGroup = source.pinnedGroups.isNotEmpty()
    val showGroupIcon = groupSection != null || (isInGroup && !isPinned)

    val icon = when {
        showGroupIcon -> Icons.AutoMirrored.Filled.Label
        isPinned -> Icons.Filled.PushPin
        else -> Icons.Outlined.PushPin
    }
    val tint = when {
        showGroupIcon -> MaterialTheme.colorScheme.secondary
        isPinned -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onBackground.copy(alpha = SECONDARY_ALPHA)
    }
    val description = when {
        groupSection != null -> MR.strings.action_remove
        showGroupIcon -> TDMR.strings.action_pin_groups
        isPinned -> MR.strings.action_unpin
        else -> MR.strings.action_pin
    }
    // In a group section: remove from that group; grouped elsewhere: open dialog; else: toggle pin.
    val onClick: () -> Unit = when {
        groupSection != null -> {
            { onRemoveFromGroup(source, groupSection) }
        }
        showGroupIcon -> {
            { onLongClickPin(source) }
        }
        else -> {
            { onClickPin(source) }
        }
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .combinedClickable(
                onClick = onClick,
                onLongClick = { onLongClickPin(source) },
                role = androidx.compose.ui.semantics.Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 24.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            tint = tint,
            contentDescription = stringResource(description),
        )
    }
}

@Composable
fun SourceOptionsDialog(
    source: Source,
    onClickPin: () -> Unit,
    onClickPinGroups: () -> Unit,
    onClickDisable: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        title = {
            Text(text = source.visualName)
        },
        text = {
            Column {
                val textId = if (Pin.Pinned in source.pin) MR.strings.action_unpin else MR.strings.action_pin
                Text(
                    text = stringResource(textId),
                    modifier = Modifier
                        .clickable(onClick = onClickPin)
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                )
                Text(
                    text = stringResource(TDMR.strings.action_pin_groups),
                    modifier = Modifier
                        .clickable(onClick = onClickPinGroups)
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                )
                if (!source.isLocal()) {
                    Text(
                        text = stringResource(MR.strings.action_disable),
                        modifier = Modifier
                            .clickable(onClick = onClickDisable)
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                    )
                }
            }
        },
        onDismissRequest = onDismiss,
        confirmButton = {},
    )
}

@Composable
fun SourcePinGroupsDialog(
    source: Source,
    pinGroups: Pair<List<String>, List<Boolean>>,
    isPinned: Boolean,
    onTogglePin: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val (initialGroups, initialSelections) = pinGroups
    val groups = retain {
        mutableStateListOf<String>().apply { addAll(initialGroups) }
    }
    val selectedIndices = retain {
        mutableStateListOf<Boolean>().apply { addAll(initialSelections) }
    }
    var pinned by rememberSaveable { mutableStateOf(isPinned) }
    var newGroupName by rememberSaveable { mutableStateOf("") }
    var createNewGroup by rememberSaveable { mutableStateOf(false) }
    var groupPendingDelete by rememberSaveable { mutableStateOf<String?>(null) }

    groupPendingDelete?.let { group ->
        AlertDialog(
            onDismissRequest = { groupPendingDelete = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteGroup(group)
                        val index = groups.indexOf(group)
                        if (index != -1) {
                            groups.removeAt(index)
                            selectedIndices.removeAt(index)
                        }
                        groupPendingDelete = null
                    },
                ) {
                    Text(text = stringResource(MR.strings.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { groupPendingDelete = null }) {
                    Text(text = stringResource(MR.strings.action_cancel))
                }
            },
            title = {
                Text(text = stringResource(TDMR.strings.delete_pin_group))
            },
            text = {
                Text(text = stringResource(TDMR.strings.delete_pin_group_confirmation, group))
            },
        )
    }

    AlertDialog(
        title = {
            Column {
                Text(text = source.visualName)
                Text(
                    text = stringResource(TDMR.strings.action_pin_groups),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            pinned = !pinned
                            onTogglePin()
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = null,
                        tint = if (pinned) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Text(
                        text = stringResource(if (pinned) MR.strings.action_unpin else MR.strings.action_pin),
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                groups.forEachIndexed { index, group ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedIndices[index] = !selectedIndices[index]
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = selectedIndices[index],
                            onCheckedChange = null,
                        )
                        Text(
                            text = group,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 12.dp),
                        )
                        IconButton(
                            onClick = { groupPendingDelete = group },
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = stringResource(MR.strings.action_delete),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { createNewGroup = !createNewGroup }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = createNewGroup,
                        onCheckedChange = null,
                    )
                    OutlinedTextField(
                        value = newGroupName,
                        onValueChange = {
                            val sanitized = it.replace("|", "")
                            newGroupName = sanitized
                            createNewGroup = sanitized.isNotBlank()
                        },
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .fillMaxWidth(),
                        placeholder = { Text(text = stringResource(TDMR.strings.action_add_pin_group)) },
                        singleLine = true,
                    )
                }
            }
        },
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val finalGroups = groups
                        .filterIndexed { index, _ -> selectedIndices[index] }
                        .toMutableSet()

                    if (createNewGroup && newGroupName.isNotBlank()) {
                        finalGroups.add(newGroupName.trim())
                    }
                    onConfirm(finalGroups)
                },
            ) {
                Text(text = stringResource(MR.strings.action_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}

sealed interface SourceUiModel {
    data class Item(
        val source: Source,
        val sectionKey: String = "",
        val hasDefaultPreset: Boolean = false,
    ) : SourceUiModel
    data class Header(
        val language: String,
        val isGroup: Boolean = false,
    ) : SourceUiModel
}

/** Header index -> the plain (non-group) rows under the "pinned" header. */
private fun pinnedSections(items: List<SourceUiModel>): Map<Int, List<Source>> {
    val out = mutableMapOf<Int, List<Source>>()
    items.forEachIndexed { i, m ->
        if (m is SourceUiModel.Header && !m.isGroup && m.language == "pinned") {
            out[i] = items.drop(i + 1)
                .takeWhile { it is SourceUiModel.Item && it.sectionKey.isEmpty() }
                .map { (it as SourceUiModel.Item).source }
        }
    }
    return out
}
