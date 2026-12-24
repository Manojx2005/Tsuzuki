package eu.kanade.presentation.tsuzuki.settings

import androidx.compose.runtime.Composable
import cafe.adriel.voyager.core.screen.Screen
import eu.kanade.presentation.more.settings.Preference
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** The merged Reader and Downloads pages for the settings search: one entry per tab, so a result opens the right one. */
@Composable
internal fun settingsHubSearchPages(): List<Triple<String, Screen, List<Preference>>> {
    if (!isTsuzukiStyle()) return emptyList()
    val reader = stringResource(MR.strings.pref_category_reader)
    val downloads = stringResource(MR.strings.pref_category_downloads)
    val readerPages = readerSettingsTabs().map { tab ->
        Triple(
            "$reader · ${tab.label()}",
            TsuzukiReaderSettingsScreen(tab) as Screen,
            readerSettingsPage(tab).settings.all,
        )
    }
    val downloadPages = downloadSettingsTabs().map { tab -> tab to downloadSettingsPage(tab).settings.all }
    val shared = downloadPages.first().second
    return readerPages + downloadPages.map { (tab, groups) ->
        // Novels and manga share most options; the first tab already lists those.
        val own = if (tab == SettingsMedia.MANGA) groups.withoutTitlesOf(shared) else groups
        Triple("$downloads · ${tab.label()}", TsuzukiDownloadSettingsScreen(tab) as Screen, own)
    }
}

internal fun List<Preference.PreferenceGroup>.withoutTitlesOf(
    others: List<Preference.PreferenceGroup>,
): List<Preference.PreferenceGroup> {
    val known = others.flatMap { it.preferenceItems }.mapTo(mutableSetOf()) { it.title }
    return mapNotNull { group ->
        val own = group.preferenceItems.filterNot { it.title in known }
        if (own.isEmpty()) null else group.copy(preferenceItems = own)
    }
}
