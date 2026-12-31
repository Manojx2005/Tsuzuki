package eu.kanade.presentation.tsuzuki.download

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class TsuzukiQueueModelTest {
    @Test
    fun `a short group is never folded`() {
        foldedRows((1..5).toList()) { false } shouldBe listOf(1, 2, 3, 4, 5)
    }

    @Test
    fun `a folded group shows the next ones in line`() {
        foldedRows((1..200).toList()) { false } shouldBe listOf(1, 2, 3, 4, 5)
    }

    @Test
    fun `running and failed rows stay in sight and in list order`() {
        foldedRows((1..200).toList()) { it == 150 || it == 80 } shouldBe listOf(1, 2, 3, 80, 150)
    }

    @Test
    fun `many failed rows don't unfold the group`() {
        foldedRows((1..200).toList()) { it > 100 } shouldBe listOf(101, 102, 103, 104, 105)
    }

    @Test
    fun `a drag orders the rows it knows and keeps new ones at the end`() {
        draggedRows(listOf(1L, 2L, 3L, 4L), listOf(3L, 1L, 2L)) { it } shouldBe listOf(3L, 1L, 2L, 4L)
        draggedRows(listOf(1L, 2L), null) { it } shouldBe listOf(1L, 2L)
    }

    @Test
    fun `a drag ignores rows that finished meanwhile`() {
        draggedRows(listOf(1L, 3L), listOf(3L, 2L, 1L)) { it } shouldBe listOf(3L, 1L)
    }
}
