package eu.kanade.tachiyomi.ui.reader.viewer.webtoon

import android.view.View
import android.widget.LinearLayout
import eu.kanade.tachiyomi.ui.reader.model.ChapterTransition
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter

class WebtoonTransitionHolderTest {

    @Test
    fun `the end of the book does not keep the error of the chapter before`() {
        val status = mockk<LinearLayout>(relaxed = true)
        val holder = mockk<WebtoonTransitionHolder>(relaxed = true)
        val end = ChapterTransition.Next(ReaderChapter(Chapter.create()), null)
        val type = WebtoonTransitionHolder::class.java
        type.getDeclaredField("pagesContainer").apply { isAccessible = true }.set(holder, status)
        every { holder["observeStatus"](isNull<ReaderChapter>(), end) } answers { callOriginal() }

        type.getDeclaredMethod("observeStatus", ReaderChapter::class.java, ChapterTransition::class.java)
            .apply { isAccessible = true }
            .invoke(holder, null, end)

        verify { status.removeAllViews() }
        verify { status.visibility = View.GONE }
    }
}
