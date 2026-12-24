package eu.kanade.presentation.tsuzuki.reader

import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.lifecycleScope
import eu.kanade.tachiyomi.tsuzuki.reader.NovelChapterLinks
import eu.kanade.tachiyomi.tsuzuki.reader.NovelLanding
import eu.kanade.tachiyomi.tsuzuki.reader.NovelPlace
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.viewer.text.textview.NovelViewer
import eu.kanade.tachiyomi.ui.reader.viewer.text.webview.NovelWebViewViewer
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/** What following a link needs from a novel viewer. */
internal interface NovelLinkHost {
    val isListening: Boolean

    /** The chapter whose text is on screen or being loaded. */
    val shownChapterId: Long?
    fun flushProgress()
    suspend fun place(): NovelPlace?
    suspend fun hasAnchor(chapterId: Long, name: String): Boolean

    /** Goes to a place in a chapter that is on screen. */
    fun land(chapterId: Long, landing: NovelLanding)
}

/** Links from one chapter to another in the novel reader, and Back to where the first of them was followed from. */
internal class TsuzukiNovelLinks(
    private val activity: ReaderActivity,
    private val beforeLeaving: () -> Unit,
) {
    private val viewModel get() = activity.viewModel
    private val lookUp get() = viewModel.novelLookUp

    private val back = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = goBack()
    }

    /** Before the reader's Compose content is set: panels that open later then get Back first. */
    fun register() {
        activity.onBackPressedDispatcher.addCallback(activity, back)
        lookUp.origin.onEach { back.isEnabled = it != null }.launchIn(activity.lifecycleScope)
    }

    /** The toolbar arrow leaves the reader (or closes a panel) whatever was being looked up. */
    fun skippingLookUp(goUp: () -> Unit) {
        back.isEnabled = false
        goUp()
        back.isEnabled = lookUp.isActive
    }

    /** Follows [href], written in chapter [fromId]. False when it leads nowhere in this book. */
    suspend fun follow(href: String, fromId: Long?): Boolean {
        val viewer = viewModel.state.value.viewer
        val host = host() ?: return false
        if (fromId == null) return false
        if (viewModel.state.value.isLoadingAdjacentChapter) return true

        val name = NovelChapterLinks.anchorOf(href)
        val isHere = name != null && host.hasAnchor(fromId, name)
        val target = viewModel.findLinkedNovelChapter(href, fromId, isHere) ?: return false
        val targetId = target.chapter.chapter.id ?: return false
        val landing = NovelLanding(anchor = target.anchor)
        if (targetId == fromId) {
            if (!isHere) return false
            // While listening the voice keeps leading, so there is nothing to come back from.
            if (!host.isListening) remember(host)
            host.land(fromId, landing)
            return true
        }

        val isFirst = remember(host)
        // Another chapter may have been asked for meanwhile.
        if (viewModel.state.value.isLoadingAdjacentChapter || viewModel.state.value.viewer !== viewer) {
            if (isFirst) lookUp.end()
            return true
        }
        beforeLeaving()
        if (!viewModel.openNovelChapterAt(targetId, landing) && isFirst) lookUp.end()
        return true
    }

    private suspend fun remember(host: NovelLinkHost): Boolean {
        val place = host.place() ?: return false
        // Saved now: from here on nothing is, until the reader reads on or comes back.
        if (!lookUp.isActive) host.flushProgress()
        return lookUp.follow(place)
    }

    private fun goBack() {
        val origin = lookUp.origin.value ?: return
        val state = viewModel.state.value
        if (state.isLoadingAdjacentChapter) return
        val landing = NovelLanding(place = origin)
        val host = host()
        if (!showsError() && host?.shownChapterId == origin.chapterId) {
            host.land(origin.chapterId, landing)
            lookUp.end()
            return
        }
        activity.lifecycleScope.launch {
            beforeLeaving()
            // The viewer ends the look-up once it shows the chapter. After an error the next Back leaves the reader.
            val opened = viewModel.openNovelChapterAt(origin.chapterId, landing)
            if (!opened || showsError()) back.isEnabled = false
        }
    }

    private fun showsError() =
        viewModel.state.value.viewerChapters?.currChapter?.state is ReaderChapter.State.Error

    private fun host(): NovelLinkHost? = when (val viewer = viewModel.state.value.viewer) {
        is NovelViewer -> viewer.linkHost
        is NovelWebViewViewer -> viewer.linkHost
        else -> null
    }
}
