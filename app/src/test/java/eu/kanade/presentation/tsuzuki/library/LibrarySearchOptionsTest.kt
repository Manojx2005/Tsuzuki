package eu.kanade.presentation.tsuzuki.library

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.library.service.LibraryPreferences

class LibrarySearchOptionsTest {
    @Test
    fun `books offer every option`() {
        librarySearchOptions(anime = false) shouldBe LibrarySearchOption.entries
    }

    @Test
    fun `anime offers only the options its search follows`() {
        librarySearchOptions(anime = true) shouldBe
            listOf(LibrarySearchOption.AlternativeTitles, LibrarySearchOption.Url, LibrarySearchOption.Regex)
    }

    @Test
    fun `each option keeps the setting it had in the filter sheet`() {
        val preferences = LibraryPreferences(InMemoryPreferenceStore())
        LibrarySearchOption.entries.map { it.preference(preferences).key() } shouldBe listOf(
            "pref_search_chapter_names",
            "pref_search_chapter_content",
            "pref_search_alternative_titles",
            "pref_search_by_url",
            "pref_use_regex_search",
        )
    }
}
