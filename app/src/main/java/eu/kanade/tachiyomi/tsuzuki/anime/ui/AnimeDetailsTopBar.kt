package eu.kanade.tachiyomi.tsuzuki.anime.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.tsuzuki.startActivityOrToast
import eu.kanade.tachiyomi.util.system.toShareIntent
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.active
import androidx.compose.ui.res.stringResource as androidStringResource

/** The top bar of an anime. An action that is null isn't offered for it. */
@Composable
internal fun AnimeDetailsTopBar(
    onBack: () -> Unit,
    filtering: Boolean,
    canFilter: Boolean,
    onFilter: () -> Unit,
    onRefresh: () -> Unit,
    onEditShelves: (() -> Unit)?,
    onMigrate: (() -> Unit)?,
    onRelated: (() -> Unit)?,
    onEdit: (() -> Unit)?,
    shareUrl: String?,
    onNotes: (() -> Unit)?,
    selectedCount: Int,
    onCancelSelection: () -> Unit,
    onSelectAll: () -> Unit,
    onSelectInverse: () -> Unit,
) {
    val context = LocalContext.current
    AppBar(
        title = null,
        navigateUp = onBack,
        actions = {
            // P2.6: the book details' menu order, names and icons.
            AppBarActions(
                listOfNotNull(
                    AppBar.Action(
                        title = stringResource(MR.strings.action_filter),
                        icon = Icons.Outlined.FilterList,
                        iconTint = if (filtering) {
                            MaterialTheme.colorScheme.active
                        } else {
                            LocalContentColor.current
                        },
                        onClick = onFilter,
                        enabled = canFilter,
                    ),
                    AppBar.OverflowAction(
                        title = stringResource(MR.strings.action_webview_refresh),
                        onClick = onRefresh,
                        icon = TsuzukiMenuIcons.refresh,
                    ),
                    onEditShelves?.let {
                        AppBar.OverflowAction(
                            title = stringResource(MR.strings.action_edit_categories),
                            onClick = it,
                            icon = TsuzukiMenuIcons.categories,
                        )
                    },
                    onMigrate?.let {
                        AppBar.OverflowAction(
                            title = stringResource(MR.strings.action_migrate),
                            onClick = it,
                            icon = TsuzukiMenuIcons.migrate,
                        )
                    },
                    onRelated?.let {
                        AppBar.OverflowAction(
                            title = androidStringResource(R.string.tsz_anime_more_related),
                            onClick = it,
                            icon = TsuzukiMenuIcons.similar,
                        )
                    },
                    onEdit?.let {
                        // AP7-EDIT: the edits survive source refreshes.
                        AppBar.OverflowAction(
                            title = stringResource(MR.strings.action_edit),
                            onClick = it,
                            icon = TsuzukiMenuIcons.edit,
                        )
                    },
                    shareUrl?.let { url ->
                        AppBar.OverflowAction(
                            title = stringResource(MR.strings.action_share),
                            onClick = {
                                context.startActivityOrToast(
                                    url.toUri().toShareIntent(context, type = "text/plain"),
                                )
                            },
                            icon = TsuzukiMenuIcons.share,
                        )
                    },
                    onNotes?.let {
                        AppBar.OverflowAction(
                            title = stringResource(MR.strings.action_notes),
                            onClick = it,
                            icon = TsuzukiMenuIcons.notes,
                        )
                    },
                ),
            )
        },
        actionModeCounter = selectedCount,
        onCancelActionMode = onCancelSelection,
        actionModeActions = {
            // AP6: as in the book chapter list, the top bar only selects; the actions are in the bottom bar.
            AppBarActions(
                listOf(
                    AppBar.Action(
                        title = stringResource(MR.strings.action_select_all),
                        icon = Icons.Outlined.SelectAll,
                        onClick = onSelectAll,
                    ),
                    AppBar.Action(
                        title = stringResource(MR.strings.action_select_inverse),
                        icon = Icons.Outlined.FlipToBack,
                        onClick = onSelectInverse,
                    ),
                ),
            )
        },
    )
}
