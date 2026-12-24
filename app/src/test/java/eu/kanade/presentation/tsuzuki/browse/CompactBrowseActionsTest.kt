package eu.kanade.presentation.tsuzuki.browse

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import eu.kanade.presentation.components.AppBar
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CompactBrowseActionsTest {

    private fun icon(title: String) = AppBar.Action(title = title, icon = Icons.Outlined.Search, onClick = {})
    private fun entry(title: String) = AppBar.OverflowAction(title = title, onClick = {})
    private fun List<AppBar.AppBarAction>.names() = map {
        when (it) {
            is AppBar.Action -> it.title
            is AppBar.OverflowAction -> "menu ${it.title}"
        }
    }

    @Test
    fun `every action stays reachable beside the pills`() {
        val actions = listOf(icon("search all"), icon("filter"), entry("health"))
        assertEquals(listOf("search all", "menu filter", "menu health"), foldActions(actions, 1).names())
        assertEquals(listOf("menu search all", "menu filter", "menu health"), foldActions(actions, 0).names())
    }

    @Test
    fun `a lone button does not become a menu`() {
        assertEquals(listOf("help"), foldActions(listOf(icon("help")), 0).names())
        assertEquals(listOf("a", "b"), foldActions(listOf(icon("a"), icon("b")), 1).names())
    }
}
