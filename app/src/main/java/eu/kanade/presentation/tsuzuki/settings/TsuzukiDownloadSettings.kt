package eu.kanade.presentation.tsuzuki.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.SettingsDownloadScreen
import eu.kanade.presentation.more.settings.screen.SettingsNovelDownloadScreen
import eu.kanade.presentation.tsuzuki.anime.animeDeleteBookmarkedPreference
import eu.kanade.presentation.tsuzuki.anime.animeDeleteExcludedShelvesPreference
import eu.kanade.presentation.tsuzuki.anime.animeDownloadNewShelvesPreference
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.tsuzuki.anime.TsuzukiAnime
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import androidx.compose.ui.res.stringResource as androidStringResource

/** Settings › Downloads: novels, manga and anime on one page. */
internal class TsuzukiDownloadSettingsScreen(private val tab: SettingsMedia = SettingsMedia.NOVELS) : Screen() {

    @Composable
    override fun Content() {
        TsuzukiSettingsHub(
            title = stringResource(MR.strings.pref_category_downloads),
            tabs = downloadSettingsTabs(),
            initialTab = tab,
            page = { downloadSettingsPage(it) },
        )
    }
}

@Composable
internal fun downloadSettingsTabs(): List<SettingsMedia> {
    val hideManga by remember { Injekt.get<BasePreferences>().hideMangaUi }.collectAsState()
    return listOfNotNull(
        SettingsMedia.NOVELS,
        SettingsMedia.MANGA.takeUnless { hideManga },
        SettingsMedia.ANIME.takeIf { TsuzukiAnime.enabled },
    )
}

@Composable
internal fun downloadSettingsPage(tab: SettingsMedia): SettingsHubPage = when (tab) {
    SettingsMedia.NOVELS -> novelDownloadPage()
    SettingsMedia.MANGA -> mangaDownloadPage()
    SettingsMedia.ANIME -> animeDownloadPage()
}

/** The options novels and manga share; the page says so, because a change here counts for both. */
@Composable
private fun sharedSection(alone: Boolean): SettingsSection {
    val new = stringResource(MR.strings.pref_category_auto_download)
    val delete = stringResource(MR.strings.tsz_set_delete_after_reading)
    val ahead = stringResource(MR.strings.tsz_set_download_while_reading)
    return SettingsSection(
        stringResource(if (alone) MR.strings.pref_category_downloads else MR.strings.tsz_set_novels_and_manga),
        listOf(
            SettingsPick(stringResource(MR.strings.connected_to_wifi)),
            SettingsPick(stringResource(MR.strings.pref_download_new), new),
            // Only while new chapters are downloaded.
            SettingsPick(stringResource(MR.strings.pref_download_new_unread_chapters_only), new),
            SettingsPick(stringResource(MR.strings.categories), new),
            SettingsPick(
                stringResource(MR.strings.pref_remove_after_read),
                stringResource(MR.strings.pref_category_delete_chapters),
            ) { it.renamed(delete) },
            SettingsPick(
                stringResource(MR.strings.auto_download_while_reading),
                stringResource(MR.strings.download_ahead),
            ) { it.renamed(ahead) },
        ),
    )
}

@Composable
private fun novelDownloadPage(): SettingsHubPage {
    val pictures = stringResource(MR.strings.tsz_set_save_pictures)
    val books = stringResource(MR.strings.tsz_set_books_at_once)
    val mangaOnly = setOf(
        stringResource(MR.strings.save_chapter_as_cbz),
        stringResource(MR.strings.split_tall_images),
        stringResource(MR.strings.pref_download_concurrent_sources),
        stringResource(MR.strings.pref_download_concurrent_pages),
    )
    val settings = arrangeSettings(
        preferences = SettingsDownloadScreen.getPreferences().filterNot { it.title in mangaOnly } +
            SettingsNovelDownloadScreen.getPreferences(),
        sections = listOf(
            sharedSection(alone = SettingsMedia.MANGA !in downloadSettingsTabs()),
            SettingsSection(
                stringResource(TDMR.strings.label_novels),
                listOf(
                    SettingsPick(
                        stringResource(TDMR.strings.pref_novel_download_images),
                        stringResource(TDMR.strings.pref_category_novel_images),
                    ) { it.renamed(pictures) },
                    SettingsPick(
                        stringResource(TDMR.strings.pref_novel_parallel_downloads),
                        stringResource(MR.strings.pref_category_downloads),
                    ) { it.renamed(books) },
                ),
            ),
        ),
        looseTitle = stringResource(MR.strings.pref_category_downloads),
    )
    return SettingsHubPage(
        settings,
        stringResource(MR.strings.tsz_set_hint_novel_downloads),
        SettingsNovelDownloadScreen,
    )
}

@Composable
private fun mangaDownloadPage(): SettingsHubPage {
    val settings = arrangeSettings(
        preferences = SettingsDownloadScreen.getPreferences(),
        sections = listOf(
            sharedSection(alone = false),
            SettingsSection(
                stringResource(TDMR.strings.label_manga),
                listOf(
                    SettingsPick(stringResource(MR.strings.save_chapter_as_cbz)),
                    SettingsPick(stringResource(MR.strings.split_tall_images)) { it.renamed() },
                ),
            ),
        ),
        looseTitle = stringResource(MR.strings.pref_category_downloads),
    )
    // Most of these options count for novels too, so there is no reset here that would only touch manga.
    return SettingsHubPage(settings, stringResource(MR.strings.tsz_set_hint_manga_downloads), resetOwner = null)
}

/** Anime has its own rules and its own Wi-Fi switch; there are few enough to show them all. */
@Composable
private fun animeDownloadPage(): SettingsHubPage {
    val title = stringResource(MR.strings.tsz_anime_media)
    val items = listOfNotNull(
        animeDownloadWifiPreference(androidStringResource(R.string.tsz_set_anime_wifi)),
        animeDownloadNewPreference()?.renamed(androidStringResource(R.string.tsz_set_anime_new)),
        animeDownloadNewShelvesPreference(),
        animeDownloadAheadPreference()?.renamed(androidStringResource(R.string.tsz_set_anime_ahead)),
        animeDeleteAfterWatchedPreference()?.renamed(androidStringResource(R.string.tsz_set_anime_delete)),
        animeDeleteBookmarkedPreference()?.renamed(androidStringResource(R.string.tsz_set_anime_delete_bookmarked)),
        animeDeleteExcludedShelvesPreference(),
    )
    return SettingsHubPage(
        ArrangedSettings(listOf(Preference.PreferenceGroup(title, preferenceItems = items)), emptyList()),
        advancedHint = "",
        resetOwner = null,
    )
}
