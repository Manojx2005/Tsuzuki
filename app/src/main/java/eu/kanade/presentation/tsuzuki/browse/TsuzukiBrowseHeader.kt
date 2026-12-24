package eu.kanade.presentation.tsuzuki.browse

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.theme.tsuzuki.TsuzukiPill
import eu.kanade.presentation.theme.tsuzuki.TsuzukiSegments
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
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
    val labels = mediaOptions.map { it.second }
    val style = MaterialTheme.typography.labelLarge
    val isDot = TsuzukiTheme.tokens.isDot
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints {
        val fit = remember(labels, style, isDot, density, maxWidth) {
            fitMediaPills(maxWidth, labels.size) { scale ->
                val measured = style.copy(fontSize = style.fontSize * scale, fontWeight = FontWeight.ExtraBold)
                val width = labels.sumOf {
                    measurer.measure(if (isDot) it.uppercase() else it, measured, softWrap = false, maxLines = 1)
                        .size.width
                }
                with(density) { width.toDp() }
            }
        }
        Row(
            // Only text enlarged far in Android's settings still needs to scroll.
            Modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(fit.gap),
        ) {
            for ((media, label) in mediaOptions) {
                val isSelected = active.media == media
                TsuzukiPill(
                    text = label,
                    selected = isSelected,
                    modifier = Modifier.semantics { selected = isSelected },
                    onClick = { if (!isSelected) onSelectMedia(media) },
                    role = Role.Tab,
                    horizontalPadding = fit.padding,
                    labelStyle = style.copy(fontSize = style.fontSize * fit.textScale),
                )
            }
        }
    }
}

/** How the media pills are drawn so that all of them fit beside the buttons. */
internal data class MediaPillFit(val padding: Dp, val gap: Dp, val textScale: Float = 1f)

private val RoomyPills = MediaPillFit(padding = 14.dp, gap = 6.dp)
private val TightPills = MediaPillFit(padding = 9.dp, gap = 4.dp)

/**
 * Fits [count] pills into [available]: first less space in and between them, only as much as needed, then smaller
 * text. [textWidth] is the width of all labels together at a text scale. The height never changes.
 */
internal fun fitMediaPills(available: Dp, count: Int, textWidth: (scale: Float) -> Dp): MediaPillFit {
    // One dp a pill for the rounding of its parts to whole pixels.
    fun MediaPillFit.room() = available - (padding * 2 + 1.dp) * count - gap * (count - 1)
    val text = textWidth(1f)
    val roomy = RoomyPills.room()
    if (text <= roomy) return RoomyPills
    val tight = TightPills.room()
    if (text <= tight) {
        val squeeze = (text - roomy) / (tight - roomy)
        return MediaPillFit(
            padding = lerp(RoomyPills.padding, TightPills.padding, squeeze),
            gap = lerp(RoomyPills.gap, TightPills.gap, squeeze),
        )
    }
    val scales = listOf(0.95f, 0.9f, 0.85f, 0.8f)
    return TightPills.copy(textScale = scales.firstOrNull { textWidth(it) <= tight } ?: scales.last())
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
