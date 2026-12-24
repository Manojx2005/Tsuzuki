package eu.kanade.presentation.tsuzuki.browse

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import eu.kanade.domain.source.interactor.GetEnabledNovelSources
import eu.kanade.domain.source.interactor.GetEnabledSources
import eu.kanade.presentation.browse.SourceOptionsDialog
import eu.kanade.presentation.browse.SourcePinGroupsDialog
import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.tsuzuki.anime.RegisteredAnimeSource
import eu.kanade.tachiyomi.tsuzuki.anime.local.LocalAnimeSource
import eu.kanade.tachiyomi.ui.browse.source.SourcesViewModel
import tachiyomi.domain.source.model.Pin
import tachiyomi.domain.source.model.Source
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.source.local.isLocal
import tachiyomi.source.local.isLocalNovel
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** A book or anime source, as Source health lists it. */
internal data class BrowseCatalogue(
    val id: Long,
    val name: String,
    val pinned: Boolean,
    val local: Boolean,
    val book: CatalogueSource? = null,
    val anime: AnimeCatalogueSource? = null,
    val model: Source? = null,
) {
    val lang: String get() = model?.lang ?: anime?.lang.orEmpty()
}

internal fun uniqueBrowseSources(sources: List<Source>): List<Source> {
    val pinned = sources.filter { Pin.Actual in it.pin }.associateBy { it.id }
    return sources.distinctBy { it.id }.map { pinned[it.id] ?: it }
}

@Composable
internal fun rememberBrowseCatalogues(
    media: BrowseMedia,
    animeSources: List<RegisteredAnimeSource>,
): List<BrowseCatalogue> {
    val manager = remember { Injekt.get<SourceManager>() }
    val bookFlow = remember(media) {
        when (media) {
            BrowseMedia.NOVELS -> Injekt.get<GetEnabledNovelSources>().subscribe()
            BrowseMedia.MANGA -> Injekt.get<GetEnabledSources>().subscribe()
            BrowseMedia.ANIME -> kotlinx.coroutines.flow.flowOf(emptyList())
        }
    }
    val books by bookFlow.collectAsState(emptyList())
    val (_, animePins) = rememberAnimeSourcePins()
    return remember(books, animeSources, animePins, media) {
        if (media == BrowseMedia.ANIME) {
            animeSources.mapNotNull {
                val source = it.source as? AnimeCatalogueSource ?: return@mapNotNull null
                BrowseCatalogue(
                    source.id,
                    source.name,
                    source.id.toString() in animePins,
                    local = source.id == LocalAnimeSource.LOCAL_ANIME_SOURCE_ID,
                    anime = source,
                )
            }
        } else {
            uniqueBrowseSources(books).mapNotNull {
                val source = manager.get(it.id) as? CatalogueSource ?: return@mapNotNull null
                BrowseCatalogue(
                    it.id,
                    it.name,
                    Pin.Actual in it.pin,
                    it.isLocal() || it.isLocalNovel(),
                    book = source,
                    model = it,
                )
            }
        }
    }
}

@Composable
internal fun SourceActions(source: BrowseCatalogue, onDismiss: () -> Unit) {
    val sourceModel = source.model
    if (sourceModel == null) {
        val (prefs, pins) = rememberAnimeSourcePins()
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(source.name) },
            confirmButton = {
                TextButton(onClick = {
                    val id = source.id.toString()
                    prefs.set(if (source.pinned) pins - id else pins + id)
                    onDismiss()
                }) { Text(stringResource(if (source.pinned) MR.strings.action_unpin else MR.strings.action_pin)) }
            },
        )
        return
    }
    val viewModel = viewModel<SourcesViewModel>()
    var groups by remember(source.id) { mutableStateOf(false) }
    if (groups) {
        SourcePinGroupsDialog(
            source = sourceModel,
            pinGroups = remember(sourceModel) { viewModel.getSourcePinGroups(sourceModel) },
            isPinned = source.pinned,
            onTogglePin = { viewModel.togglePin(sourceModel) },
            onConfirm = {
                viewModel.setSourcePinGroups(sourceModel, it)
                onDismiss()
            },
            onDeleteGroup = viewModel::deleteSourcePinGroup,
            onDismiss = onDismiss,
        )
    } else {
        SourceOptionsDialog(
            source = sourceModel,
            onClickPin = {
                viewModel.togglePin(sourceModel)
                onDismiss()
            },
            onClickPinGroups = { groups = true },
            onClickDisable = {
                viewModel.toggleSource(sourceModel)
                onDismiss()
            },
            onDismiss = onDismiss,
        )
    }
}
