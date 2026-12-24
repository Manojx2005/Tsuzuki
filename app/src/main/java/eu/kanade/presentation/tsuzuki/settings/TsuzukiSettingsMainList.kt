package eu.kanade.presentation.tsuzuki.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ChromeReaderMode
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.GetApp
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.more.settings.screen.SettingsAdvancedScreen
import eu.kanade.presentation.more.settings.screen.SettingsAppearanceScreen
import eu.kanade.presentation.more.settings.screen.SettingsBrowseScreen
import eu.kanade.presentation.more.settings.screen.SettingsDataScreen
import eu.kanade.presentation.more.settings.screen.SettingsLibraryScreen
import eu.kanade.presentation.more.settings.screen.SettingsSearchScreen
import eu.kanade.presentation.more.settings.screen.SettingsSecurityScreen
import eu.kanade.presentation.more.settings.screen.SettingsTrackingScreen
import eu.kanade.presentation.more.settings.screen.SettingsTranslationScreen
import eu.kanade.presentation.more.settings.screen.about.AboutScreen
import eu.kanade.presentation.theme.tsuzuki.ColourTokens
import eu.kanade.presentation.theme.tsuzuki.DotTokens
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.tsuzuki.browse.tsuzukiGroupedTile
import eu.kanade.presentation.util.LocalBackPress
import eu.kanade.tachiyomi.tsuzuki.anime.TsuzukiAnime
import eu.kanade.tachiyomi.tsuzuki.anime.player.AnimePlayerSettingsScreen
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

internal class SettingsEntry(val title: StringResource, val icon: ImageVector, val screen: Screen)

/** The settings pages in three groups: reading and watching, the library, the app itself. */
internal fun settingsEntries(anime: Boolean, animeSupported: Boolean): List<List<SettingsEntry>> = listOf(
    listOfNotNull(
        SettingsEntry(
            MR.strings.pref_category_reader,
            Icons.AutoMirrored.Outlined.ChromeReaderMode,
            TsuzukiReaderSettingsScreen(),
        ),
        SettingsEntry(MR.strings.tsz_reader_listen, Icons.Outlined.Headphones, TtsSettingsScreen),
        SettingsEntry(MR.strings.tsz_anime_player_settings, Icons.Outlined.PlayCircle, AnimePlayerSettingsScreen)
            .takeIf { anime },
        SettingsEntry(TDMR.strings.pref_category_translation, Icons.Outlined.Translate, SettingsTranslationScreen),
    ),
    listOf(
        SettingsEntry(
            MR.strings.pref_category_library,
            Icons.Outlined.CollectionsBookmark,
            SettingsLibraryScreen,
        ),
        SettingsEntry(MR.strings.pref_category_downloads, Icons.Outlined.GetApp, TsuzukiDownloadSettingsScreen()),
        SettingsEntry(MR.strings.pref_category_tracking, Icons.Outlined.Sync, SettingsTrackingScreen),
        SettingsEntry(MR.strings.browse, Icons.Outlined.Explore, SettingsBrowseScreen),
    ),
    listOfNotNull(
        SettingsEntry(MR.strings.pref_category_appearance, Icons.Outlined.Palette, SettingsAppearanceScreen),
        SettingsEntry(MR.strings.tsz_anime_media, Icons.Outlined.LiveTv, SettingsAnimeScreen)
            .takeIf { animeSupported },
        SettingsEntry(MR.strings.label_data_storage, Icons.Outlined.Storage, SettingsDataScreen),
        SettingsEntry(MR.strings.pref_category_security, Icons.Outlined.Lock, SettingsSecurityScreen),
        SettingsEntry(MR.strings.pref_category_advanced, Icons.Outlined.Code, SettingsAdvancedScreen),
        SettingsEntry(MR.strings.pref_category_about, Icons.Outlined.Info, AboutScreen),
    ),
)

/** What a tablet shows beside the list at first: the first page in it. */
internal fun settingsStartScreen(): Screen = TsuzukiReaderSettingsScreen()

/** One entry per lazy item; null is the space between two groups. */
internal fun settingsListItems(groups: List<List<SettingsEntry>>): List<SettingsEntry?> =
    groups.flatMapIndexed { index, group -> if (index == 0) group else listOf(null) + group }

/**
 * The Settings list (board easier-2026-12 "Settings"): names only, in three groups, search as a button. The theme is
 * chosen in Appearance, whose row shows both. On tablets it is the left pane, with the open page outlined.
 */
@Composable
internal fun TsuzukiSettingsMainList(twoPane: Boolean) {
    val navigator = LocalNavigator.currentOrThrow
    val back = LocalBackPress.currentOrThrow
    val open: (Screen) -> Unit = { if (twoPane) navigator.replaceAll(it) else navigator.push(it) }
    // The anime gate is snapshot state, so the player's row appears as soon as anime is switched on.
    val groups = settingsEntries(anime = TsuzukiAnime.enabled, animeSupported = TsuzukiAnime.supported)
    val rows = settingsListItems(groups)
    val firsts = groups.map { it.first().title }
    val lasts = groups.map { it.last().title }
    val shown = if (twoPane) navigator.items.first()::class else null
    val state = rememberLazyListState()
    if (twoPane) {
        LaunchedEffect(Unit) {
            val index = rows.indexOfFirst { it != null && it.screen::class == shown }
            if (index > 0) state.scrollToItem(index)
        }
    }
    Column(
        Modifier.fillMaxSize().then(if (twoPane) Modifier else tsuzukiSettingsBackground()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TsuzukiSettingsTitle(
            title = stringResource(MR.strings.label_settings),
            onBack = if (twoPane) null else ({ back() }),
            modifier = Modifier.widthIn(max = SETTINGS_WIDTH),
            // On tablets the rail has the search button.
            end = if (twoPane) null else ({ SearchButton { open(SettingsSearchScreen()) } }),
        )
        LazyColumn(
            modifier = Modifier.weight(1f).widthIn(max = SETTINGS_WIDTH).fillMaxWidth(),
            state = state,
            contentPadding = PaddingValues(
                bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 16.dp,
            ),
        ) {
            items(rows) { entry ->
                if (entry == null) {
                    Spacer(Modifier.height(8.dp))
                    return@items
                }
                val anime = if (entry.screen == SettingsAnimeScreen) animeBetaPreference() else null
                val checked = anime?.preference?.collectAsState()?.value
                TsuzukiSettingsSectionRow(
                    title = anime?.title ?: stringResource(entry.title),
                    icon = entry.icon,
                    twoPane = twoPane,
                    selected = twoPane && entry.screen::class == shown,
                    onClick = {
                        if (anime != null && checked != null) anime.preference.set(!checked) else open(entry.screen)
                    },
                    modifier = if (twoPane) {
                        Modifier
                    } else {
                        tsuzukiGroupedTile(first = entry.title in firsts, last = entry.title in lasts)
                    },
                    checked = checked,
                    value = if (entry.screen == SettingsAppearanceScreen && !twoPane) {
                        { ThemeSwatches() }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
private fun SearchButton(onClick: () -> Unit) {
    val t = TsuzukiTheme.tokens
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(t.tile)
            .then(t.tileBorder?.let { Modifier.border(1.dp, it, CircleShape) } ?: Modifier)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Outlined.Search,
            contentDescription = stringResource(MR.strings.tsz_search_settings),
            tint = Color.White,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Both themes as small pictures, the current one outlined. Only a picture: the row opens Appearance. */
@Composable
private fun ThemeSwatches() {
    val appTheme by remember { Injekt.get<UiPreferences>().appTheme }.collectAsState()
    val name = stringResource(
        if (appTheme == AppTheme.DOT) MR.strings.theme_lnr_dot else MR.strings.theme_lnr_colour,
    )
    Row(
        Modifier.semantics { contentDescription = name },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Swatch(ColourTokens.background, Color.White.copy(alpha = 0.3f), ColourTokens.accent, appTheme != AppTheme.DOT)
        Swatch(DotTokens.background, DotTokens.dotOn, DotTokens.accent, appTheme == AppTheme.DOT)
    }
}

@Composable
private fun Swatch(background: Color, bar: Color, dot: Color, current: Boolean) {
    val t = TsuzukiTheme.tokens
    val shape = RoundedCornerShape(9.dp)
    Row(
        Modifier
            .size(width = 38.dp, height = 26.dp)
            .clip(shape)
            .background(background)
            .border(2.dp, if (current) t.accent else t.track, shape),
        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(14.dp).height(6.dp).clip(CircleShape).background(bar))
        Box(Modifier.size(6.dp).clip(CircleShape).background(dot))
    }
}
