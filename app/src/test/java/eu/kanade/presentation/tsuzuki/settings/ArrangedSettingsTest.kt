package eu.kanade.presentation.tsuzuki.settings

import eu.kanade.presentation.more.settings.Preference
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore

class ArrangedSettingsTest {

    private fun text(title: String, enabled: Boolean = true) =
        Preference.PreferenceItem.TextPreference(title = title, enabled = enabled)

    private fun group(title: String, vararg items: String) =
        Preference.PreferenceGroup(title, preferenceItems = items.map { text(it) })

    private val reader = listOf(
        text("Reading mode"),
        group("Paged", "Tap zones", "Crop borders", "Zoom start"),
        group("Long strip", "Tap zones", "Crop borders", "Side padding"),
    )

    private fun titles(settings: ArrangedSettings) = settings.all.flatMap { it.preferenceItems }.map { it.title }

    @Test
    fun `no option is lost and none is shown twice`() {
        val arranged = arrangeSettings(
            reader,
            listOf(
                SettingsSection("Pages", listOf(SettingsPick("Reading mode"), SettingsPick("Tap zones", "Long strip"))),
            ),
            looseTitle = "Reader",
        )
        titles(arranged) shouldContainExactlyInAnyOrder listOf(
            "Reading mode",
            "Tap zones",
            "Crop borders",
            "Zoom start",
            "Tap zones",
            "Crop borders",
            "Side padding",
        )
    }

    @Test
    fun `a pick takes the option of its own group`() {
        val arranged = arrangeSettings(
            reader,
            listOf(SettingsSection("Long strip", listOf(SettingsPick("Tap zones", "Long strip")))),
            looseTitle = "Reader",
        )
        arranged.advanced.map { it.title } shouldContainExactly listOf("Reader", "Paged", "Long strip")
        arranged.advanced[1].preferenceItems.map { it.title } shouldContainExactly
            listOf("Tap zones", "Crop borders", "Zoom start")
        arranged.advanced[2].preferenceItems.map { it.title } shouldContainExactly
            listOf("Crop borders", "Side padding")
    }

    @Test
    fun `picks that do not exist leave no empty section`() {
        val arranged = arrangeSettings(
            reader,
            listOf(SettingsSection("Gone", listOf(SettingsPick("Nothing"), SettingsPick("Tap zones")))),
            looseTitle = "Reader",
        )
        arranged.common shouldBe emptyList()
        titles(arranged).size shouldBe 7
    }

    @Test
    fun `a renamed option is found by the name it shows`() {
        val arranged = arrangeSettings(
            listOf(text("After reading automatically delete")),
            listOf(
                SettingsSection(
                    "Novels and manga",
                    listOf(SettingsPick("After reading automatically delete") { it.renamed("Delete after reading") }),
                ),
            ),
            looseTitle = "Downloads",
        )
        settingsRows(arranged, expanded = false).indexOfTitle("Delete after reading") shouldBe 1
    }

    @Test
    fun `shortening an anime switch keeps its setting and search target`() {
        val preference = InMemoryPreferenceStore().getBoolean("anime-delete", false)
        val original = Preference.PreferenceItem.SwitchPreference(
            preference = preference,
            title = "Delete anime episodes after watching",
        )

        val renamed = original.renamed("Delete after watching") as Preference.PreferenceItem.SwitchPreference
        val settings = ArrangedSettings(
            common = listOf(Preference.PreferenceGroup("Anime", preferenceItems = listOf(renamed))),
            advanced = emptyList(),
        )

        renamed.preference shouldBe preference
        settingsRows(settings, expanded = false).indexOfTitle("Delete after watching") shouldBe 1
    }

    @Test
    fun `hidden options round the last shown row and leave no gap`() {
        val rows = settingsRows(
            ArrangedSettings(
                common = listOf(
                    Preference.PreferenceGroup("Text", preferenceItems = listOf(text("A"), text("B", enabled = false))),
                    Preference.PreferenceGroup("Hidden", preferenceItems = listOf(text("C", enabled = false))),
                ),
                advanced = emptyList(),
            ),
            expanded = false,
        )
        rows shouldContainExactly listOf(
            SettingsRow.Heading("Text"),
            SettingsRow.Option(text("A"), first = true, last = true),
        )
    }

    @Test
    fun `advanced options are closed until opened and a search result inside opens them`() {
        val arranged = ArrangedSettings(listOf(group("Text", "Font")), listOf(group("Margins", "Left", "Font")))
        settingsRows(arranged, expanded = false).last() shouldBe SettingsRow.AdvancedToggle
        settingsRows(arranged, expanded = true).indexOfTitle("Left") shouldBe 4
        arranged.isAdvanced("Left") shouldBe true
        arranged.isAdvanced("Margins") shouldBe true
        arranged.isAdvanced("Font") shouldBe false
        arranged.isAdvanced(null) shouldBe false
    }
}
