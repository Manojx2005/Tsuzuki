package eu.kanade.presentation.tsuzuki.browse

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.theme.tsuzuki.TsuzukiPill
import eu.kanade.presentation.theme.tsuzuki.TsuzukiSegments
import eu.kanade.tachiyomi.tsuzuki.anime.TsuzukiAnime
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

internal enum class BrowseMedia { NOVELS, MANGA, ANIME }

internal enum class BrowseSection { SOURCES, EXTENSIONS, MIGRATION }

internal enum class BrowsePage(val media: BrowseMedia, val section: BrowseSection) {
    NOVEL_SOURCES(BrowseMedia.NOVELS, BrowseSection.SOURCES),
    MANGA_SOURCES(BrowseMedia.MANGA, BrowseSection.SOURCES),
    NOVEL_EXTENSIONS(BrowseMedia.NOVELS, BrowseSection.EXTENSIONS),
    MANGA_EXTENSIONS(BrowseMedia.MANGA, BrowseSection.EXTENSIONS),
    NOVEL_MIGRATION(BrowseMedia.NOVELS, BrowseSection.MIGRATION),
    MANGA_MIGRATION(BrowseMedia.MANGA, BrowseSection.MIGRATION),
    ANIME_SOURCES(BrowseMedia.ANIME, BrowseSection.SOURCES),
    ANIME_EXTENSIONS(BrowseMedia.ANIME, BrowseSection.EXTENSIONS),
    ANIME_MIGRATION(BrowseMedia.ANIME, BrowseSection.MIGRATION),
}

internal fun browsePages(
    hideManga: Boolean,
    animeEnabled: Boolean = TsuzukiAnime.enabled,
    hasAnimeRepos: Boolean = false,
    hasAnimeLibrary: Boolean = false,
): List<BrowsePage> =
    BrowsePage.entries.filter {
        when (it.media) {
            BrowseMedia.NOVELS -> true
            BrowseMedia.MANGA -> !hideManga
            BrowseMedia.ANIME -> animeEnabled && animeBrowseSectionAvailable(it.section, hasAnimeRepos, hasAnimeLibrary)
        }
    }

private fun animeBrowseSectionAvailable(
    section: BrowseSection,
    hasRepos: Boolean,
    hasLibrary: Boolean,
) = when (section) {
    BrowseSection.SOURCES -> true
    // AP-18: reachable before any repository is added (private installs, and a way to add one).
    BrowseSection.EXTENSIONS -> true
    BrowseSection.MIGRATION -> hasLibrary
}

internal fun List<BrowsePage>.pageIndex(media: BrowseMedia, section: BrowseSection): Int =
    indexOfFirst { it.media == media && it.section == section }

/** The pages the pager shows for one media: its Sources, Extensions and Migrate, in that order. */
internal fun browsePagesFor(all: List<BrowsePage>, media: BrowseMedia): List<BrowsePage> =
    BrowseSection.entries.mapNotNull { section -> all.firstOrNull { it.media == media && it.section == section } }

/** The header's segments: Sources, Extensions and Migrate, always all three. */
internal val browseHeaderSections: List<BrowseSection> = BrowseSection.entries

/**
 * Novels, Manga and Anime, in the title bar where "Browse" stood (owner 2026-12-24: less space at the top).
 * Swiping never crosses media.
 */
@Composable
internal fun TsuzukiBrowseMediaPills(
    hasManga: Boolean,
    active: BrowsePage,
    onSelectMedia: (BrowseMedia) -> Unit,
    hasAnime: Boolean = false,
    hasAnimeLibrary: Boolean = false,
) {
    val mediaOptions = buildList {
        add(BrowseMedia.NOVELS to stringResource(MR.strings.tsz_storage_novels))
        if (hasManga) add(BrowseMedia.MANGA to stringResource(MR.strings.tsz_storage_manga))
        if (hasAnime && (active.section != BrowseSection.MIGRATION || hasAnimeLibrary)) {
            add(BrowseMedia.ANIME to stringResource(MR.strings.tsz_anime_media))
        }
    }
    Row(
        Modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for ((media, label) in mediaOptions) {
            val isSelected = active.media == media
            TsuzukiPill(
                text = label,
                selected = isSelected,
                modifier = Modifier.semantics { selected = isSelected },
                onClick = { if (!isSelected) onSelectMedia(media) },
                role = Role.Tab,
            )
        }
    }
}

/** Sources / Extensions / Migrate within the chosen media. */
@Composable
internal fun TsuzukiBrowseSections(
    active: BrowsePage,
    extensionBadge: Int?,
    onSelectSection: (BrowseSection) -> Unit,
    hasAnimeRepos: Boolean = false,
    hasAnimeLibrary: Boolean = false,
) {
    val sections = if (active.media == BrowseMedia.ANIME) {
        browseHeaderSections.filter { animeBrowseSectionAvailable(it, hasAnimeRepos, hasAnimeLibrary) }
    } else {
        browseHeaderSections
    }
    val extensions = stringResource(MR.strings.label_extensions)
    val extensionLabel = extensionBadge?.takeIf { it > 0 }?.let { "$extensions · $it" } ?: extensions
    val sourcesLabel = stringResource(MR.strings.label_sources)
    val migrationLabel = stringResource(MR.strings.label_migration)
    TsuzukiSegments(
        labels = sections.map {
            when (it) {
                BrowseSection.SOURCES -> sourcesLabel
                BrowseSection.EXTENSIONS -> extensionLabel
                BrowseSection.MIGRATION -> migrationLabel
            }
        },
        selected = sections.indexOf(active.section),
        onClick = { segment -> onSelectSection(sections[segment]) },
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
    )
}

/** Beside the pills a phone has room for two buttons, so the rest of [actions] move into the menu. */
@Composable
internal fun compactBrowseActions(
    actions: List<AppBar.AppBarAction>,
    searchEnabled: Boolean,
): List<AppBar.AppBarAction> =
    if (LocalConfiguration.current.screenWidthDp >= 600) actions else foldActions(actions, if (searchEnabled) 0 else 1)

internal fun foldActions(actions: List<AppBar.AppBarAction>, icons: Int): List<AppBar.AppBarAction> {
    val buttons = actions.filterIsInstance<AppBar.Action>()
    // A menu holding a single entry saves nothing.
    if (actions.size <= icons + 1 && buttons.size == actions.size) return actions
    val folded = buttons.drop(icons).map {
        AppBar.OverflowAction(title = it.title, onClick = it.onClick, icon = it.icon)
    }
    return buttons.take(icons) + folded + actions.filterIsInstance<AppBar.OverflowAction>()
}
