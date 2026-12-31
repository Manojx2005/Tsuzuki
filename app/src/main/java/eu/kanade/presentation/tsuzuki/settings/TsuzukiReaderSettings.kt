package eu.kanade.presentation.tsuzuki.settings

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.SettingsNovelReaderScreen
import eu.kanade.presentation.more.settings.screen.SettingsReaderScreen
import eu.kanade.presentation.tsuzuki.novel.NovelPageColour
import eu.kanade.presentation.tsuzuki.novel.TsuzukiPageColourPicker
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** Settings › Reader: novels and manga on one page. Speech speed and pitch are under Listen only. */
internal class TsuzukiReaderSettingsScreen(private val tab: SettingsMedia = SettingsMedia.NOVELS) : Screen() {

    @Composable
    override fun Content() {
        TsuzukiSettingsHub(
            title = stringResource(MR.strings.pref_category_reader),
            tabs = readerSettingsTabs(),
            initialTab = tab,
            page = { readerSettingsPage(it) },
        )
    }
}

@Composable
internal fun readerSettingsTabs(): List<SettingsMedia> {
    val hideManga by remember { Injekt.get<BasePreferences>().hideMangaUi }.collectAsState()
    return listOfNotNull(SettingsMedia.NOVELS, SettingsMedia.MANGA.takeUnless { hideManga })
}

@Composable
internal fun readerSettingsPage(tab: SettingsMedia): SettingsHubPage =
    if (tab == SettingsMedia.MANGA) mangaReaderPage() else novelReaderPage()

@Composable
private fun novelReaderPage(): SettingsHubPage {
    val preferences = remember { Injekt.get<ReaderPreferences>() }
    val text = stringResource(TDMR.strings.pref_novel_text_group)
    val display = stringResource(MR.strings.pref_category_display)
    val content = stringResource(TDMR.strings.pref_novel_content_group)
    val navigation = stringResource(MR.strings.pref_reader_navigation)
    val turnPages = stringResource(MR.strings.tsz_set_turn_pages)
    val turnPagesNote = stringResource(MR.strings.tsz_set_turn_pages_note)
    val speech = stringResource(TDMR.strings.pref_novel_tts_section)
    val settings = arrangeSettings(
        preferences = SettingsNovelReaderScreen.getPreferences().filterNot { it.title == speech },
        sections = listOf(
            SettingsSection(
                text,
                listOf(
                    SettingsPick(stringResource(TDMR.strings.pref_font_size), text),
                    SettingsPick(stringResource(TDMR.strings.pref_font_family), text),
                    SettingsPick(stringResource(TDMR.strings.pref_novel_line_height), text),
                    SettingsPick(stringResource(MR.strings.tsz_rs_page_colour), display) { item ->
                        Preference.PreferenceItem.CustomPreference(item.title) {
                            PageColourRow(item.title, preferences)
                        }
                    },
                ),
            ),
            SettingsSection(
                stringResource(MR.strings.tsz_set_while_reading),
                listOf(
                    SettingsPick(stringResource(TDMR.strings.pref_novel_paged_mode_webview), content) {
                        it.renamed(turnPages, turnPagesNote)
                    },
                    // These two only exist while pages turn like a book.
                    SettingsPick(stringResource(TDMR.strings.pref_novel_paged_swipe), content),
                    SettingsPick(stringResource(TDMR.strings.pref_novel_paged_drag_commit), content),
                    SettingsPick(stringResource(TDMR.strings.pref_novel_volume_keys_scroll), navigation),
                    SettingsPick(stringResource(MR.strings.tsz_rs_volume_keys_distance), navigation),
                    SettingsPick(stringResource(TDMR.strings.pref_novel_tap_to_scroll), navigation),
                    SettingsPick(stringResource(TDMR.strings.pref_novel_keep_screen_on), display),
                ),
            ),
        ),
        looseTitle = stringResource(MR.strings.pref_category_reader),
    )
    return SettingsHubPage(settings, stringResource(MR.strings.tsz_set_hint_novel_reader), SettingsNovelReaderScreen)
}

@Composable
private fun mangaReaderPage(): SettingsHubPage {
    val preferences = remember { Injekt.get<ReaderPreferences>() }
    val mode by preferences.defaultReadingMode.collectAsState()
    val modes = stringResource(MR.strings.pref_category_reading_mode)
    val display = stringResource(MR.strings.pref_category_display)
    val navigation = stringResource(MR.strings.pref_reader_navigation)
    // Tap zones and borders are set apart for pages and long strips: show the ones the chosen mode uses.
    val viewer = stringResource(
        if (ReadingMode.isPagerType(mode)) MR.strings.pager_viewer else MR.strings.webtoon_viewer,
    )
    val settings = arrangeSettings(
        preferences = SettingsReaderScreen.getPreferences(),
        sections = listOf(
            SettingsSection(
                stringResource(MR.strings.tsz_rs_pages),
                listOf(
                    SettingsPick(stringResource(MR.strings.pref_viewer_type), modes),
                    SettingsPick(stringResource(MR.strings.pref_reader_theme), display),
                ),
            ),
            SettingsSection(
                viewer,
                listOf(
                    SettingsPick(stringResource(MR.strings.pref_viewer_nav), viewer),
                    SettingsPick(stringResource(MR.strings.pref_crop_borders), viewer),
                ),
            ),
            SettingsSection(
                stringResource(MR.strings.tsz_set_while_reading),
                listOf(
                    SettingsPick(stringResource(MR.strings.pref_show_page_number), display),
                    SettingsPick(stringResource(MR.strings.pref_read_with_volume_keys), navigation),
                    SettingsPick(stringResource(MR.strings.pref_read_with_volume_keys_inverted), navigation),
                    SettingsPick(stringResource(MR.strings.tsz_auto_scroll_controls), navigation),
                    SettingsPick(stringResource(MR.strings.tsz_auto_scroll_speed), navigation),
                    SettingsPick(stringResource(MR.strings.pref_fullscreen), display),
                    SettingsPick(stringResource(MR.strings.pref_keep_screen_on), display),
                ),
            ),
        ),
        looseTitle = stringResource(MR.strings.pref_category_reader),
    )
    return SettingsHubPage(settings, stringResource(MR.strings.tsz_set_hint_manga_reader), SettingsReaderScreen)
}

@Composable
private fun PageColourRow(title: String, preferences: ReaderPreferences) {
    val theme by preferences.novelTheme.collectAsState()
    val current = NovelPageColour.entries.find { it.key == theme } ?: NovelPageColour.BOOK
    var open by remember { mutableStateOf(false) }
    TsuzukiValuePreferenceRow(title, stringResource(current.label), icon = null) { open = true }
    if (open) {
        ValueDialog(title, onDismiss = { open = false }) {
            TsuzukiPageColourPicker(preferences, Modifier.verticalScroll(rememberScrollState()))
        }
    }
}
