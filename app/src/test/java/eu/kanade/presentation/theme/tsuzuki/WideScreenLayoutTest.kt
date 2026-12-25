package eu.kanade.presentation.theme.tsuzuki

import eu.kanade.presentation.tsuzuki.more.MoreTile
import eu.kanade.presentation.tsuzuki.more.moreLayout
import eu.kanade.presentation.tsuzuki.more.moreRows
import eu.kanade.presentation.tsuzuki.reader.ReaderFold
import eu.kanade.presentation.tsuzuki.reader.foldedReaderPane
import eu.kanade.presentation.tsuzuki.reader.readerPanelWidthDp
import eu.kanade.presentation.tsuzuki.reader.shouldDockReaderPanel
import eu.kanade.tachiyomi.tsuzuki.reader.NOVEL_READING_WIDTH_DP
import eu.kanade.tachiyomi.tsuzuki.reader.novelColumnInsets
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class WideScreenLayoutTest {
    private data class Viewport(
        val width: Int,
        val height: Int,
        val tablet: Boolean,
        val moreColumns: Int,
        val dock: Boolean,
    )

    private val viewports = listOf(
        Viewport(600, 900, false, 2, false),
        Viewport(753, 1205, true, 2, false),
        Viewport(840, 900, true, 2, false),
        Viewport(1280, 900, true, 4, true),
        Viewport(830, 380, false, 4, false),
        Viewport(600, 380, false, 2, false),
    )

    @Test
    fun `More retains its destinations as the window width and height change`() {
        for (viewport in viewports) {
            val contentWidth = viewport.width - 24 - if (viewport.tablet) 96 else 0
            val layout = moreLayout(contentWidth, viewport.height, fontScale = 1f)
            layout.columns shouldBe viewport.moreColumns
            layout.flat shouldBe (viewport.height < 480)
            val rows = moreRows(layout, showAnime = true)
            rows.flatten() shouldBe MoreTile.entries.toList()
            rows.last() shouldBe listOf(MoreTile.ANIME)
            rows.all { row -> row.sumOf(layout::span) <= layout.columns } shouldBe true
        }
    }

    @Test
    fun `the reader docks only at wide tablet sizes and bounds the remaining text column`() {
        for (viewport in viewports) {
            val dock = shouldDockReaderPanel(viewport.tablet, viewport.width)
            dock shouldBe viewport.dock
            val pane = viewport.width - if (dock) readerPanelWidthDp(viewport.width) else 0
            val insets = novelColumnInsets(pane, 16, 16, NOVEL_READING_WIDTH_DP)
            (pane - 32 - insets.left - insets.right) shouldBe minOf(pane - 32, NOVEL_READING_WIDTH_DP)
        }
    }

    @Test
    fun `a horizontal fold leaves space for the reader and the listening panel on opposite sides`() {
        val height = 380
        val fold = ReaderFold(top = 170, bottom = 184)
        val pane = requireNotNull(foldedReaderPane(fold, height))
        (height - pane.readerBottomInset) shouldBe fold.top
        pane.panelHeight shouldBe height - fold.bottom
        foldedReaderPane(fold, windowHeight = 184) shouldBe null
    }
}
