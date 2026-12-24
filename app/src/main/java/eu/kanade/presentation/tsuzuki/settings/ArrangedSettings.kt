package eu.kanade.presentation.tsuzuki.settings

import eu.kanade.presentation.more.settings.Preference

internal typealias SettingsItem = Preference.PreferenceItem<out Any, out Any>

/**
 * One common option of a merged settings page: the [title] and [group] its own page gives it (null when it stands
 * alone there), and how it is [shown] here. The group is part of the match because "Tap zones" and "Crop borders"
 * exist once for pages and once for long strips.
 */
internal data class SettingsPick(
    val title: String,
    val group: String? = null,
    val shown: (SettingsItem) -> SettingsItem = { it },
)

internal data class SettingsSection(val title: String, val picks: List<SettingsPick>)

internal data class ArrangedSettings(
    val common: List<Preference.PreferenceGroup>,
    val advanced: List<Preference.PreferenceGroup>,
) {
    val all: List<Preference.PreferenceGroup> get() = common + advanced
}

/**
 * Puts the picked options first, in the order of [sections], and everything else under "Advanced options" in the
 * groups it came in. Nothing is ever dropped: an option nobody picked, such as a new one from upstream, is advanced.
 * Options without a group of their own go under [looseTitle].
 */
internal fun arrangeSettings(
    preferences: List<Preference>,
    sections: List<SettingsSection>,
    looseTitle: String,
): ArrangedSettings {
    class Entry(val group: String?, val item: SettingsItem, var taken: Boolean = false)

    val entries = preferences.flatMap { preference ->
        when (preference) {
            is Preference.PreferenceGroup -> if (preference.enabled) {
                preference.preferenceItems.map { Entry(preference.title, it) }
            } else {
                emptyList()
            }
            is Preference.PreferenceItem<*, *> -> {
                @Suppress("UNCHECKED_CAST")
                listOf(Entry(null, preference as SettingsItem))
            }
        }
    }
    val common = sections.mapNotNull { section ->
        val items = section.picks.mapNotNull { pick ->
            val match = entries.firstOrNull { !it.taken && it.group == pick.group && it.item.title == pick.title }
            match?.taken = true
            match?.let { pick.shown(it.item) }
        }
        if (items.isEmpty()) null else Preference.PreferenceGroup(section.title, preferenceItems = items)
    }
    val advanced = entries.filterNot { it.taken }
        .groupBy { it.group ?: looseTitle }
        .map { (title, rest) -> Preference.PreferenceGroup(title, preferenceItems = rest.map { it.item }) }
    return ArrangedSettings(common, advanced)
}

/** The same option under a plainer name; [note] is its second line, none by default. */
@Suppress("UNCHECKED_CAST")
internal fun SettingsItem.renamed(title: String = this.title, note: String? = null): SettingsItem = when (this) {
    is Preference.PreferenceItem.SwitchPreference -> copy(title = title, subtitle = note)
    is Preference.PreferenceItem.SliderPreference -> copy(title = title, subtitle = note)
    is Preference.PreferenceItem.ListPreference<*> -> copy(title = title) as SettingsItem
    is Preference.PreferenceItem.TextPreference -> copy(title = title)
    else -> this
}

/** What the page draws, one entry per lazy item, so a search result can scroll to its row. */
internal sealed interface SettingsRow {
    data class Heading(val title: String) : SettingsRow
    data class Option(val item: SettingsItem, val first: Boolean, val last: Boolean) : SettingsRow
    data object AdvancedToggle : SettingsRow
}

internal fun settingsRows(settings: ArrangedSettings, expanded: Boolean): List<SettingsRow> = buildList {
    fun addGroup(group: Preference.PreferenceGroup) {
        val shown = group.preferenceItems.filter { it.enabled }
        if (shown.isEmpty()) return
        add(SettingsRow.Heading(group.title))
        shown.forEachIndexed { index, item ->
            add(SettingsRow.Option(item, first = index == 0, last = index == shown.lastIndex))
        }
    }
    settings.common.forEach(::addGroup)
    if (settings.advanced.any { group -> group.preferenceItems.any { it.enabled } }) {
        add(SettingsRow.AdvancedToggle)
        if (expanded) settings.advanced.forEach(::addGroup)
    }
}

internal fun List<SettingsRow>.indexOfTitle(title: String): Int = indexOfFirst {
    when (it) {
        is SettingsRow.Heading -> it.title == title
        is SettingsRow.Option -> it.item.title == title
        SettingsRow.AdvancedToggle -> false
    }
}

/** A search result may be inside the closed part; then the page opens with it unfolded. */
internal fun ArrangedSettings.isAdvanced(title: String?): Boolean = title != null &&
    settingsRows(ArrangedSettings(common, emptyList()), expanded = false).indexOfTitle(title) < 0 &&
    advanced.any { group -> group.title == title || group.preferenceItems.any { it.title == title } }
