package eu.kanade.tachiyomi.source

import eu.kanade.tachiyomi.data.track.EnhancedTracker
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test

class SourceDisplayNameTest {

    private abstract class Plain : Source {
        override val name = "Shelf"
        override val lang = "en"
        override val id = 7L
    }

    @Test
    fun `a source without its own text gets the same name on each start`() {
        val source = mockk<Plain> {
            every { name } returns "Shelf"
            every { lang } returns "en"
        }
        every { source.toString() } returns "${source.javaClass.name}@${Integer.toHexString(source.hashCode())}"

        source.displayName shouldBe "Shelf (EN)"
    }

    @Test
    fun `a source with its own text keeps it, as its downloads are stored under it`() {
        val source = mockk<Plain> { every { this@mockk.toString() } returns "Shelf (EN) (JS)" }

        source.displayName shouldBe "Shelf (EN) (JS)"
    }

    @Test
    fun `an own server is found by the id of its source`() {
        val source = mockk<Plain> { every { id } returns 7L }
        val tracker = mockk<EnhancedTracker> {
            every { accept(any()) } answers { callOriginal() }
            every { getAcceptedSources() } returns listOf("some.other.Name")
            every { getAcceptedSourceIds() } returns listOf(7L)
        }

        tracker.accept(source) shouldBe true
    }
}
