package eu.kanade.presentation.tsuzuki.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.theme.tsuzuki.OneLineAutoSize
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.case
import eu.kanade.presentation.theme.tsuzuki.tsuzukiBackground
import eu.kanade.presentation.theme.tsuzuki.tsuzukiScreenFade
import eu.kanade.presentation.tsuzuki.anime.PrewarmAnimeWatch
import eu.kanade.presentation.tsuzuki.anime.TsuzukiAnimeWatch
import eu.kanade.tachiyomi.tsuzuki.anime.TsuzukiAnime
import eu.kanade.tachiyomi.ui.tsuzuki.home.HomeBook
import eu.kanade.tachiyomi.ui.tsuzuki.home.HomeState
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** Everything Home can do; the tab wires these to navigation. */
data class HomeActions(
    val onResume: (HomeBook) -> Unit,
    val onOpenBook: (HomeBook) -> Unit,
    val onAllBooks: () -> Unit,
    val onUpdates: () -> Unit,
    val onHistory: () -> Unit,
    val onSearch: () -> Unit,
    val onBrowse: () -> Unit,
    val onImportBackup: () -> Unit,
    val onOpenEpub: () -> Unit,
    val onOpenChapter: (HomeBook, Long) -> Unit,
)

/**
 * Bento Home (design boards: Main, TabletPortraitLibrary, TabletLibrary, LibraryEmpty).
 *
 * One layout, two skins: everything reads [TsuzukiTheme.tokens].
 * Tiles without real data yet (streak, listen, source health) are left out on purpose.
 */
@Composable
fun TsuzukiHomeScreen(
    state: HomeState,
    actions: HomeActions,
    /** True when a bottom nav bar floats over the content (phones). */
    bottomBarOverlay: Boolean,
) {
    val t = TsuzukiTheme.tokens
    val animeEnabled = TsuzukiAnime.enabled
    var watching by rememberSaveable { mutableStateOf(false) }
    var showAnimeOptIn by rememberSaveable { mutableStateOf(false) }
    if (showAnimeOptIn) {
        val animePreference = remember { TsuzukiAnime.preference(Injekt.get()) }
        AnimeOptInSheet(
            supported = TsuzukiAnime.supported,
            onEnable = {
                animePreference.set(true)
                watching = true
                showAnimeOptIn = false
            },
            onDismiss = { showAnimeOptIn = false },
        )
    }
    Column(
        Modifier
            .fillMaxSize()
            .tsuzukiBackground(t),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().statusBarsPadding()) {
            val side = if (maxWidth < 600.dp) 16.dp else 28.dp
            // Phones: the switch, the date and search share one row (owner 2026-12-24: less space at the top).
            val phoneBooks = maxWidth < 600.dp && !showAnimeWatch(watching, animeEnabled) && !state.loading &&
                !state.isEmpty
            Row(
                Modifier.fillMaxWidth().padding(start = side, end = side, top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MediaSwitch(
                    watching = showAnimeWatch(watching, animeEnabled),
                    onChange = { watch ->
                        when (homeMediaSelection(watch, animeEnabled)) {
                            HomeMediaSelection.READ -> watching = false
                            HomeMediaSelection.WATCH -> watching = true
                            HomeMediaSelection.ENABLE_ANIME -> showAnimeOptIn = true
                        }
                    },
                )
                if (phoneBooks) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                        // Large text leaves no room for them beside the switch.
                        val lines = if (LocalDensity.current.fontScale >= 1.5f) {
                            emptyList()
                        } else {
                            listOf(today(), booksCount(state.libraryCount))
                        }
                        lines.forEach {
                            Text(
                                t.case(it),
                                style = labelStyle(t),
                                color = muted(t),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                autoSize = OneLineAutoSize(min = 8.sp, max = labelStyle(t).fontSize),
                            )
                        }
                    }
                    IconCircle(onClick = actions.onSearch) {
                        Icon(
                            Icons.Outlined.Search,
                            contentDescription = stringResource(MR.strings.tsz_search),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .consumeWindowInsets(WindowInsets.statusBars),
        ) {
            val bottomPad = if (bottomBarOverlay) 110.dp else 24.dp
            val width = maxWidth
            // Each side keeps its scroll position while the other one is shown.
            val sides = rememberSaveableStateHolder()
            PrewarmAnimeWatch()
            AnimatedContent(
                targetState = showAnimeWatch(watching, animeEnabled),
                modifier = Modifier.fillMaxSize(),
                transitionSpec = { tsuzukiScreenFade() using null },
                label = "homeMedia",
            ) { watch ->
                sides.SaveableStateProvider(if (watch) "watch" else "read") {
                    when {
                        watch -> TsuzukiAnimeWatch(bottomPad, actions.onBrowse)
                        state.loading -> Unit
                        state.isEmpty -> EmptyHome(actions, compact = width < 600.dp, bottomPad = bottomPad)
                        width < 600.dp -> PhoneHome(state, actions, bottomPad)
                        width < 1000.dp -> TabletPortraitHome(state, actions)
                        else -> TabletLandscapeHome(state, actions)
                    }
                }
            }
        }
    }
}

internal fun showAnimeWatch(watching: Boolean, animeEnabled: Boolean = TsuzukiAnime.enabled): Boolean =
    watching && animeEnabled

internal enum class HomeMediaSelection {
    READ,
    WATCH,
    ENABLE_ANIME,
}

internal fun homeMediaSelection(watch: Boolean, animeEnabled: Boolean): HomeMediaSelection = when {
    !watch -> HomeMediaSelection.READ
    animeEnabled -> HomeMediaSelection.WATCH
    else -> HomeMediaSelection.ENABLE_ANIME
}

@Composable
private fun MediaSwitch(watching: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val t = TsuzukiTheme.tokens
    Row(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .then(
                if (t.isDot) {
                    Modifier.border(1.dp, Color(0xFF2A2A2A), RoundedCornerShape(22.dp))
                } else {
                    Modifier.background(Color.Black.copy(alpha = 0.25f))
                },
            )
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        listOf(
            false to stringResource(MR.strings.tsz_read),
            true to stringResource(MR.strings.tsz_watch),
        ).forEach { (isWatch, label) ->
            val selected = watching == isWatch
            Box(
                modifier = Modifier.heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .then(if (selected) Modifier.background(Color.White) else Modifier)
                    .selectable(selected = selected, role = Role.Tab) { onChange(isWatch) }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = t.case(label),
                    style = bodyStyle(13.sp, FontWeight.ExtraBold),
                    color = when {
                        selected && t.isDot -> Color.Black
                        selected -> t.background.orIfUnspecified(Color.Black)
                        else -> muted(t)
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
