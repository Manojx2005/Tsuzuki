package eu.kanade.tachiyomi.ui.tsuzuki.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import cafe.adriel.voyager.navigator.tab.TabNavigator
import eu.kanade.presentation.theme.tsuzuki.TsuzukiMotion
import eu.kanade.presentation.theme.tsuzuki.tsuzukiScreenFade
import eu.kanade.presentation.tsuzuki.anime.AnimeLibraryTab
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.tsuzuki.anime.TsuzukiAnime
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.history.HistoryTab
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.library.NovelsTab
import eu.kanade.tachiyomi.ui.more.MoreTab
import eu.kanade.tachiyomi.ui.tsuzuki.home.TsuzukiHomeTab
import eu.kanade.tachiyomi.ui.updates.UpdatesTab

/** The phone bar and tablet rail share destinations; History remains a retained, hidden tab. */
object TsuzukiNavigation {
    val tabs: List<Tab> = listOf(TsuzukiHomeTab, NovelsTab, UpdatesTab, BrowseTab, MoreTab)

    fun selected(tab: cafe.adriel.voyager.navigator.tab.Tab): cafe.adriel.voyager.navigator.tab.Tab = when (tab) {
        LibraryTab, AnimeLibraryTab -> NovelsTab
        HistoryTab -> MoreTab
        else -> tab
    }

    fun restore(key: String?, joined: Boolean = false): Tab {
        val retained = if (isAnimeLibraryKey(key)) {
            AnimeLibraryTab
        } else {
            (tabs + LibraryTab + HistoryTab).firstOrNull { it.key == key } ?: TsuzukiHomeTab
        }
        return if (joined && retained == LibraryTab) NovelsTab else retained
    }

    fun library(key: String?, joined: Boolean): Tab = when {
        isAnimeLibraryKey(key) -> AnimeLibraryTab
        !joined && key == LibraryTab.key -> LibraryTab
        else -> NovelsTab
    }

    /** Route external shortcuts too, without turning History into a different destination. */
    fun destination(request: HomeScreen.Tab, library: Tab = NovelsTab): Tab = when (request) {
        HomeScreen.Tab.Home -> TsuzukiHomeTab
        is HomeScreen.Tab.Library -> library
        HomeScreen.Tab.Updates -> UpdatesTab
        HomeScreen.Tab.History -> HistoryTab
        is HomeScreen.Tab.Browse -> BrowseTab
        is HomeScreen.Tab.More -> MoreTab
    }
}

@Composable
internal fun keepAnimeLibraryTabAvailable(tabNavigator: TabNavigator) {
    val animeEnabled = TsuzukiAnime.enabled
    LaunchedEffect(animeEnabled, tabNavigator.current) {
        if (!animeEnabled && tabNavigator.current == AnimeLibraryTab) {
            tabNavigator.current = NovelsTab
        }
    }
}

internal fun isAnimeLibraryKey(key: String?, animeEnabled: Boolean = TsuzukiAnime.enabled): Boolean =
    animeEnabled && key == AnimeLibraryTab.key

/**
 * How the library tabs lie on each other (N31). The order never changes: Compose keeps the place a tab was given when
 * it appeared, so a tab that comes back during its own fade would otherwise jump behind the other one.
 */
internal fun libraryLayer(tab: cafe.adriel.voyager.navigator.tab.Tab): Float = when (tab) {
    NovelsTab -> 3f
    LibraryTab -> 2f
    AnimeLibraryTab -> 1f
    else -> 0f
}

/** From one library to another: only the page inside changes, the header stays (owner 2026-11-28). */
internal fun isLibraryMediaSwitch(
    from: cafe.adriel.voyager.navigator.tab.Tab,
    to: cafe.adriel.voyager.navigator.tab.Tab,
): Boolean = from != to && libraryLayer(from) > 0f && libraryLayer(to) > 0f

/**
 * Tabs crossfade. Between libraries only the upper one fades, over the other one at full strength: two half transparent
 * pages would dim the header they share, this way it stands still while title and covers change.
 */
internal fun AnimatedContentTransitionScope<cafe.adriel.voyager.navigator.tab.Tab>.tsuzukiTabTransition():
    ContentTransform {
    val layer = libraryLayer(targetState)
    val fade = tween<Float>(TsuzukiMotion.SCREEN_MS, easing = LinearEasing)
    val (enter, exit) = when {
        !isLibraryMediaSwitch(initialState, targetState) -> {
            val tabs = tsuzukiScreenFade(TsuzukiMotion.TAB_MS)
            tabs.targetContentEnter to tabs.initialContentExit
        }
        layer > libraryLayer(initialState) -> fadeIn(fade) to ExitTransition.KeepUntilTransitionsFinished
        else -> EnterTransition.None to fadeOut(fade)
    }
    return ContentTransform(enter, exit, targetContentZIndex = layer)
}

/**
 * SM9 (2026-11-28): the Tsuzuki bar draws its own icons and needs only the title, but `Tab.options` inflates each
 * tab's animated-vector icon (2–3.5 ms per tab, Perfetto), and the bar is rebuilt on every Back. Titles come straight
 * from the same strings the tabs use.
 */
/** The word in the phone's bottom bar: shorter than [title] in languages where that one would be cut off. */
@Composable
internal fun tsuzukiTabShortTitle(tab: cafe.adriel.voyager.navigator.tab.Tab, title: String): String = when (tab) {
    is NovelsTab -> tachiyomi.presentation.core.i18n.stringResource(tachiyomi.i18n.MR.strings.tsz_nav_library)
    is UpdatesTab -> tachiyomi.presentation.core.i18n.stringResource(tachiyomi.i18n.MR.strings.tsz_nav_updates)
    else -> title
}

@Composable
internal fun tsuzukiTabTitle(tab: cafe.adriel.voyager.navigator.tab.Tab): String = when (tab) {
    is TsuzukiHomeTab -> tachiyomi.presentation.core.i18n.stringResource(tachiyomi.i18n.MR.strings.tsz_home)
    is UpdatesTab -> tachiyomi.presentation.core.i18n.stringResource(tachiyomi.i18n.MR.strings.label_recent_updates)
    is BrowseTab -> tachiyomi.presentation.core.i18n.stringResource(tachiyomi.i18n.MR.strings.browse)
    is MoreTab -> tachiyomi.presentation.core.i18n.stringResource(tachiyomi.i18n.MR.strings.label_more)
    else -> tab.options.title
}
