package eu.kanade.tachiyomi.tsuzuki.tts

import android.content.Context
import android.text.Html
import android.text.SpannableStringBuilder
import eu.kanade.domain.chapter.model.toSChapter
import eu.kanade.tachiyomi.data.download.ChapterContentReader
import eu.kanade.tachiyomi.data.download.DownloadProvider
import eu.kanade.tachiyomi.data.translation.TranslationService
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.displayName
import eu.kanade.tachiyomi.source.isNovelSource
import eu.kanade.tachiyomi.tsuzuki.reader.removeBlankLines
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.viewer.text.shared.ContentConfig
import eu.kanade.tachiyomi.ui.reader.viewer.text.shared.ContentPipeline
import eu.kanade.tachiyomi.ui.reader.viewer.text.shared.RenderTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.source.model.StubSource
import tachiyomi.domain.translation.model.TranslationLocator
import tachiyomi.domain.translation.service.TranslationPreferences
import tachiyomi.source.local.LocalNovelSource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

private const val FETCH_TIMEOUT_MS = 60_000L

/**
 * The text the novel reader speaks for [chapter], made without opening the reader: the downloaded file, a local
 * file, or one request to the source; then the reader's own content pipeline and the text view's HTML-to-text steps.
 * Prepared audio is saved per sentence, so only the sentences have to match what the reader speaks. With machine
 * translation on (the reader's smart auto-translate start), the chapter is translated the way the reader does it.
 */
internal suspend fun chapterSpeechText(context: Context, manga: Manga, chapter: Chapter, source: Source): String? {
    val raw = chapterContent(context, manga, chapter, source) ?: return null
    val preferences = Injekt.get<ReaderPreferences>()
    val config = ContentConfig.from(preferences, RenderTarget.TEXT_VIEW, chapter.url, chapter.name)
    val processed = ContentPipeline(preferences).process(raw, config, readerTranslator(manga, chapter, source))
    return withContext(Dispatchers.Default) {
        if (processed.isPlainText) {
            processed.text
        } else {
            val html = speechHtml(processed.text)
            val spanned = SpannableStringBuilder(Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY, null, null))
            val text = if (preferences.novelParagraphSpacing.get() <= 0f) spanned else spanned.removeBlankLines()
            text.toString()
        }
    }
}

/** NovelTextRenderer's paragraph wrapping and clean-up, without the image handling. */
private fun speechHtml(html: String): String {
    var content = html.replace(Regex("<p>(?: |&#160;|&nbsp;)+"), "<p>")
    if (!content.contains("<p>", ignoreCase = true)) {
        content = "<p>" + content.replace("\n\n", "</p><p>").replace("\r\n\r\n", "</p><p>") + "</p>"
    }
    return try {
        val doc = org.jsoup.Jsoup.parse(content)
        doc.select("style, script").remove()
        doc.body().html()
    } catch (_: Exception) {
        content
    }
}

private suspend fun chapterContent(context: Context, manga: Manga, chapter: Chapter, source: Source): String? {
    ChapterContentReader(context, Injekt.get<DownloadProvider>()).readDownloadedContent(manga, chapter, source)
        ?.let { return it }
    val sChapter = chapter.toSChapter()
    if (source is LocalNovelSource) {
        return withContext(Dispatchers.IO) {
            source.getPageList(sChapter).firstOrNull()?.let { source.fetchPageText(it) }
        }
    }
    if (source is StubSource || !source.isNovelSource()) return null
    return withTimeoutOrNull(FETCH_TIMEOUT_MS) {
        withContext(Dispatchers.IO) {
            val page = source.getPageList(sChapter).firstOrNull() ?: return@withContext null
            page.text ?: source.fetchPageText(page)
        }
    }
}

/** ReaderViewModel.translateContent for a chapter outside the reader; null when the reader would not translate. */
private fun readerTranslator(manga: Manga, chapter: Chapter, source: Source): (suspend (String) -> String)? {
    val translation = Injekt.get<TranslationPreferences>()
    if (!translation.translationEnabled().get() || !translation.smartAutoTranslate().get()) return null
    if (Injekt.get<ReaderPreferences>().novelShowRawHtml.get()) return null
    val service = Injekt.get<TranslationService>()
    return { content ->
        try {
            val detected = service.detectLanguage(content, manga.id)
            if (detected != null && detected.equals(translation.targetLanguage().get(), ignoreCase = true)) {
                content
            } else {
                service.translateChapterContent(
                    content = content,
                    locator = TranslationLocator(
                        sourceName = source.displayName,
                        novelTitle = manga.title,
                        chapterName = chapter.name,
                        chapterUrl = chapter.url,
                    ),
                )
            }
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (_: Exception) {
            // The reader also speaks the original when translation fails.
            content
        }
    }
}
