package eu.kanade.tachiyomi.ui.reader.viewer.text.webview

import android.view.View
import android.webkit.WebView
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import eu.kanade.presentation.reader.settings.CodeSnippet
import eu.kanade.presentation.reader.settings.SnippetJson
import eu.kanade.presentation.reader.settings.categoryGatePasses
import eu.kanade.presentation.reader.settings.decodeCategoriesOrEmpty
import eu.kanade.presentation.reader.settings.inDisplayOrder
import eu.kanade.presentation.reader.settings.safeTitle
import eu.kanade.presentation.reader.settings.withUniqueIds
import eu.kanade.presentation.tsuzuki.reader.chapterEndDownloaded
import eu.kanade.presentation.tsuzuki.reader.webChapterEndPayload
import eu.kanade.tachiyomi.tsuzuki.reader.failedPictureCss
import eu.kanade.tachiyomi.tsuzuki.reader.failedPictureLook
import eu.kanade.tachiyomi.tsuzuki.reader.novelFeedbackColors
import eu.kanade.tachiyomi.tsuzuki.reader.novelReadingColumnCss
import eu.kanade.tachiyomi.tsuzuki.reader.novelSelectionCss
import eu.kanade.tachiyomi.tsuzuki.reader.usesNovelReadingColumn
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.model.ViewerChapters
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.viewer.text.shared.NovelProgress
import eu.kanade.tachiyomi.ui.reader.viewer.text.shared.ThemeUtils
import eu.kanade.tachiyomi.ui.reader.viewer.text.webview.NovelWebViewChapterMeta.CHAPTER_DIVIDER_CLASS
import eu.kanade.tachiyomi.ui.reader.viewer.text.webview.NovelWebViewChapterMeta.CHAPTER_ID_ATTR
import eu.kanade.tachiyomi.ui.reader.viewer.text.webview.NovelWebViewChapterMeta.CHAPTER_TAG_NAME
import eu.kanade.tachiyomi.ui.reader.viewer.text.webview.NovelWebViewChapterMeta.EVENT_PAGE_CHANGE
import eu.kanade.tachiyomi.ui.reader.viewer.text.webview.NovelWebViewChapterMeta.PAGED_BODY_CLASS
import eu.kanade.tachiyomi.ui.reader.viewer.text.webview.NovelWebViewChapterMeta.TSUNDOKU_CHAPTERS_CONTAINER_ID
import eu.kanade.tachiyomi.ui.reader.viewer.text.webview.NovelWebViewChapterMeta.TSUNDOKU_OBJECT_NAME
import eu.kanade.tachiyomi.ui.reader.viewer.text.webview.NovelWebViewChapterMeta.quoteForJson
import eu.kanade.tachiyomi.ui.reader.viewer.text.webview.NovelWebViewHosts.FONT_URL_PREFIX
import kotlinx.coroutines.launch
import logcat.LogPriority
import logcat.logcat
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR

internal class NovelWebViewStyler(
    private val activity: ReaderActivity,
    private val preferences: ReaderPreferences,
    private val webView: WebView,
    private val container: View,
    private val evaluateJs: (String) -> Unit,
) {

    private var useReadingColumn = usesNovelReadingColumn(activity.resources.configuration.smallestScreenWidthDp)

    data class CustomStylePayload(
        val css: String,
        val hideChapterTitle: Boolean,
        val backgroundColor: Int,
    )

    fun applyScrollbarSettings(target: WebView = webView) {
        target.isVerticalScrollBarEnabled =
            preferences.novelShowProgressSlider.get() && !preferences.novelHideWebViewScrollbar.get()
        target.isHorizontalScrollBarEnabled = false
        target.scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY
        target.isScrollbarFadingEnabled = true
        target.overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        target.layoutDirection = View.LAYOUT_DIRECTION_LTR
    }

    fun buildPayload(): CustomStylePayload {
        val fontSize = preferences.novelFontSize.get()
        val fontFamily = preferences.novelFontFamily.get()
        val lineHeight = preferences.novelLineHeight.get()
        val marginLeft = preferences.novelMarginLeft.get()
        val marginRight = preferences.novelMarginRight.get()
        val marginTop = preferences.novelMarginTop.get()
        val marginBottom = preferences.novelMarginBottom.get()
        val paragraphIndent = preferences.novelParagraphIndent.get()
        val paragraphSpacing = preferences.novelParagraphSpacing.get()
        val textAlign = preferences.novelTextAlign.get()
        val theme = preferences.novelTheme.get()
        val hideChapterTitle = preferences.novelHideChapterTitle.get()

        val (finalBgColor, finalTextColor) = ThemeUtils.getThemeColors(activity, preferences, theme)

        val bgColorHex = ThemeUtils.colorToHex(finalBgColor)
        val textColorHex = ThemeUtils.colorToHex(finalTextColor)

        val cssEnabled = preferences.novelCssSnippetsEnabled.get()
        val customCss = if (cssEnabled) preferences.novelCustomCss.get() else ""
        val useOriginalFonts = preferences.novelUseOriginalFonts.get()

        val cssSnippetsJson = if (cssEnabled) preferences.novelCustomCssSnippets.get() else "[]"
        val cssCategories = decodeCategoriesOrEmpty(preferences.novelCssCategories.get())
        val enabledSnippetsCss = try {
            SnippetJson.decodeFromString<List<CodeSnippet>>(cssSnippetsJson)
                .inDisplayOrder(cssCategories) { it.categoryId }
                .filter { it.enabled && categoryGatePasses(it.categoryId, cssCategories) }
                .joinToString("\n") { it.code }
        } catch (e: Exception) {
            logcat(LogPriority.ERROR) { "Failed to parse CSS snippets: ${e.message}" }
            ""
        }

        val (fontFaceDeclaration, effectiveFontFamily) = resolveFontFace(fontFamily, useOriginalFonts)

        val sourceCssPriority = preferences.novelSourceCssPriority.get()
        val styleImportance = if (sourceCssPriority) "" else " !important"
        val fontFamilyLine = if (useOriginalFonts) "" else "font-family: $effectiveFontFamily $styleImportance;"
        val readingColumnCss = if (useReadingColumn) {
            novelReadingColumnCss(marginLeft, marginRight, PAGED_BODY_CLASS, styleImportance)
        } else {
            ""
        }

        val selectionCss = novelFeedbackColors(finalTextColor)?.let(::novelSelectionCss).orEmpty()
        val textSelect = if (preferences.novelTextSelectable.get()) "text" else "none"

        val (fontInheritOverride, headingSizeRules) = fontOverrideCss(sourceCssPriority, useOriginalFonts)

        val hideChapterTitleCss = if (hideChapterTitle) {
            "$CHAPTER_TAG_NAME h1:first-of-type, $CHAPTER_TAG_NAME h2:first-of-type, " +
                "$CHAPTER_TAG_NAME h3:first-of-type, $CHAPTER_TAG_NAME h4:first-of-type, " +
                "$CHAPTER_TAG_NAME h5:first-of-type, $CHAPTER_TAG_NAME h6:first-of-type " +
                "{ display: none !important; }"
        } else {
            ""
        }

        val css = """
            $fontFaceDeclaration
            body {
                font-size: ${fontSize}px$styleImportance;
                $fontFamilyLine
                line-height: $lineHeight$styleImportance;
                margin: ${marginTop}px ${marginRight}px ${marginBottom}px ${marginLeft}px$styleImportance;
                color: $textColorHex$styleImportance;
                background-color: $bgColorHex$styleImportance;
                text-align: $textAlign$styleImportance;
                -webkit-user-select: $textSelect$styleImportance;
                user-select: $textSelect$styleImportance;
            }
            p {
                text-indent: ${paragraphIndent}em$styleImportance;
                margin-top: ${paragraphSpacing}em$styleImportance;
                margin-bottom: ${paragraphSpacing}em$styleImportance;
            }
            * {
                color: inherit$styleImportance;
                $fontInheritOverride
            }
            $headingSizeRules
            $hideChapterTitleCss
            $readingColumnCss
            $customCss
            $enabledSnippetsCss
            $selectionCss
            ${failedPictureCss(failedPictureLook(activity, preferences))}
        """.trimIndent().replace("\n", " ")

        return CustomStylePayload(
            css = css,
            hideChapterTitle = hideChapterTitle,
            backgroundColor = finalBgColor,
        )
    }

    private fun resolveFontFace(fontFamily: String, useOriginalFonts: Boolean): Pair<String, String> {
        if (useOriginalFonts) {
            fontUriString = null
            return "" to fontFamily
        }
        if (fontFamily == "literata") {
            // Tsuzuki: bundled Literata, streamed from resources by interceptFont().
            fontUriString = "android.resource://${activity.packageName}/${eu.kanade.tachiyomi.R.font.lnr_literata}"
            val url = "$FONT_URL_PREFIX?v=literata"
            val declaration =
                "@font-face { font-family: 'CustomFont'; src: url('$url') format('truetype'); font-display: swap; }"
            return declaration to "'CustomFont', serif"
        }
        if (!(fontFamily.startsWith("file://") || fontFamily.startsWith("content://"))) {
            fontUriString = null
            return "" to fontFamily
        }

        // Reference the font by URL instead of a base64 data: URI so the multi-MB bytes never enter
        // the CSS string (re-escaped + bridged + re-parsed on every style change) or the LOS/GC.
        // interceptFont() streams the bytes from disk via the WebView's shouldInterceptRequest, off
        // the main thread, and the WebView decodes and caches the face once.
        fontUriString = fontFamily
        val isOtf = fontFamily.endsWith(".otf", ignoreCase = true)
        val format = if (isOtf) "opentype" else "truetype"
        // Version by the uri so switching fonts busts the WebView's cached face for the same URL.
        val url = "$FONT_URL_PREFIX?v=${fontFamily.hashCode()}"
        val declaration =
            "@font-face { font-family: 'CustomFont'; src: url('$url') format('$format'); font-display: swap; }"
        return declaration to "'CustomFont', sans-serif"
    }

    // Written on the UI thread (style injection), read on the WebView worker thread (interceptFont);
    // @Volatile so the worker sees the latest value instead of a stale cached one.
    @Volatile private var fontUriString: String? = null

    @Volatile private var cachedFontBytes: Pair<String, ByteArray>? = null

    private var lastAppliedSnippetCode: Map<String, String> = emptyMap()
    private var lastAppliedCustomJs: String? = null

    /**
     * Serve the custom font for the sentinel URL referenced by the injected @font-face. Runs on the
     * WebView's worker thread (not the UI thread), so the disk read never stalls the UI. Fonts are
     * fetched in CORS mode, so the response must allow the cross-origin document.
     */
    fun interceptFont(url: String): android.webkit.WebResourceResponse? {
        if (!url.startsWith(FONT_URL_PREFIX)) return null
        val family = fontUriString ?: return null
        val bytes = loadFontBytes(family) ?: return null
        val mime = if (family.endsWith(".otf", ignoreCase = true)) "font/otf" else "font/ttf"
        return android.webkit.WebResourceResponse(mime, null, java.io.ByteArrayInputStream(bytes)).apply {
            responseHeaders = mapOf(
                "Access-Control-Allow-Origin" to "*",
                "Cache-Control" to "max-age=31536000",
            )
        }
    }

    private fun loadFontBytes(family: String): ByteArray? {
        cachedFontBytes?.let { if (it.first == family) return it.second }
        return try {
            val bytes = activity.contentResolver.openInputStream(family.toUri())?.use { it.readBytes() }
                ?: return null
            cachedFontBytes = family to bytes
            bytes
        } catch (e: Exception) {
            logcat(LogPriority.ERROR) { "Failed to read custom font: ${e.message}" }
            null
        }
    }

    fun updateReadingColumn(smallestWidthDp: Int) {
        val enabled = usesNovelReadingColumn(smallestWidthDp)
        if (useReadingColumn == enabled) return
        useReadingColumn = enabled
        injectStyles()
    }

    fun injectStyles() {
        val payload = buildPayload()
        webView.setBackgroundColor(payload.backgroundColor)
        container.setBackgroundColor(payload.backgroundColor)
        val js = NovelWebViewJsAssets.loadWith(
            activity,
            "inject-styles.js",
            mapOf(
                "STYLE_ID" to STYLE_ID_CUSTOM,
                "CSS" to quoteForJson(payload.css),
            ),
        )
        evaluateJs(js)
    }

    /** Goes into the document's head, ahead of the pictures whose errors it hears. */
    fun failedPicturesScript(): String = NovelWebViewJsAssets.loadWith(
        activity,
        "failed-pictures.js",
        mapOf(
            "SCHEME" to NovelWebViewImageCache.URL_SCHEME_NOVEL_IMAGE,
            "LABEL" to quoteForJson(activity.stringResource(MR.strings.tsz_reader_picture_failed)),
            "RETRY" to quoteForJson(activity.stringResource(MR.strings.tsz_reader_picture_try_again)),
            "CHAPTER_TAG_NAME" to CHAPTER_TAG_NAME,
            "CHAPTER_ID_ATTR" to CHAPTER_ID_ATTR,
        ),
    )

    fun injectScript(
        isAppend: Boolean = false,
        reapplyChangedOnly: Boolean = false,
        buildTsundokuScript: () -> String,
    ) {
        evaluateJs(buildTsundokuScript())
        val jsEnabled = preferences.novelJsSnippetsEnabled.get()

        // Appends re-run only runOnAppend snippets; one-shot code stays on the initial load so it
        // doesn't fire again on every appended chapter.
        if (!isAppend) {
            val customJs = if (jsEnabled) preferences.novelCustomJs.get() else ""
            val shouldRunCustomJs = !reapplyChangedOnly || lastAppliedCustomJs != customJs
            if (customJs.isNotBlank() && shouldRunCustomJs) evaluateJs(customJs)
            lastAppliedCustomJs = customJs
        }

        val jsSnippetsJson = if (jsEnabled) preferences.novelCustomJsSnippets.get() else "[]"
        val jsCategories = decodeCategoriesOrEmpty(preferences.novelJsCategories.get())
        val enabledSnippets = try {
            // Same id repair as the settings, so saving there doesn't make a snippet look new
            SnippetJson.decodeFromString<List<CodeSnippet>>(jsSnippetsJson)
                .withUniqueIds({ it.id }) { snippet, id -> snippet.copy(id = id) }
                .inDisplayOrder(jsCategories) { it.categoryId }
                .filter {
                    it.enabled && (!isAppend || it.runOnAppend) && categoryGatePasses(it.categoryId, jsCategories)
                }
        } catch (e: Exception) {
            logcat(LogPriority.ERROR) { "Failed to parse JS snippets: ${e.message}" }
            emptyList()
        }

        val toRun = snippetsToRun(enabledSnippets, reapplyChangedOnly, lastAppliedSnippetCode)
        if (toRun.isNotEmpty()) evaluateJs(buildSnippetRunnerJs(toRun))

        lastAppliedSnippetCode = nextAppliedSnippetCode(lastAppliedSnippetCode, enabledSnippets)
    }

    private fun buildSnippetRunnerJs(snippets: List<CodeSnippet>): String {
        val entries = snippets.mapIndexed { i, s ->
            val safeName = s.safeTitle().ifBlank { "snippet-$i" }
            "{ name: ${quoteForJson(safeName)}, code: ${quoteForJson(s.code)} }"
        }.joinToString(",\n")
        return """
            (function(){
                var __snippets = [$entries];
                var __host = document.head || document.documentElement;
                for (var __i = 0; __i < __snippets.length; __i++) {
                    var __el = document.createElement('script');
                    __el.textContent = __snippets[__i].code +
                        '\n//# sourceURL=tsundoku-snippet-' + __snippets[__i].name + '.js';
                    __host.appendChild(__el);
                    __host.removeChild(__el);
                }
            })();
        """.trimIndent()
    }

    fun injectNextChapterButton(chapters: ViewerChapters?) {
        val next = chapters?.nextChapter ?: return
        val payload = activity.webChapterEndPayload(next)
        if (payload != null) {
            val chapterId = chapters.currChapter.chapter.id.toString()
            val js = NovelWebViewJsAssets.loadWith(
                activity,
                "chapter-end-card.js",
                mapOf(
                    "BTN_CONTAINER_ID" to ID_NEXT_CHAPTER_BTN_CONTAINER,
                    "SAFE_BOTTOM_VAR" to NovelWebViewChapterMeta.CSS_VAR_SAFE_BOTTOM,
                    "CARD" to payload.put("chapterId", chapterId).toString(),
                ),
            )
            evaluateJs(js)
            activity.lifecycleScope.launch {
                if (activity.chapterEndDownloaded(next)) {
                    evaluateJs(
                        """
                        (function () {
                            var card = document.getElementById('$ID_NEXT_CHAPTER_BTN_CONTAINER');
                            if (card && card.dataset.chapterId === '$chapterId') {
                                card.querySelector('[data-downloaded]').hidden = false;
                            }
                        })();
                        """.trimIndent(),
                    )
                }
            }
            return
        }
        val js = NovelWebViewJsAssets.loadWith(
            activity,
            "next-chapter-button.js",
            mapOf(
                "BTN_CONTAINER_ID" to ID_NEXT_CHAPTER_BTN_CONTAINER,
                "SAFE_BOTTOM_VAR" to NovelWebViewChapterMeta.CSS_VAR_SAFE_BOTTOM,
            ),
        )
        evaluateJs(js)
    }

    fun injectFragmentLinks() {
        val js = NovelWebViewJsAssets.loadWith(
            activity,
            "fragment-links.js",
            mapOf(
                "TSUNDOKU_OBJECT_NAME" to TSUNDOKU_OBJECT_NAME,
                "CHAPTER_TAG_NAME" to CHAPTER_TAG_NAME,
            ),
        )
        evaluateJs(js)
        evaluateJs(
            NovelWebViewJsAssets.loadWith(
                activity,
                "novel-links.js",
                mapOf(
                    "TSUNDOKU_OBJECT_NAME" to TSUNDOKU_OBJECT_NAME,
                    "CHAPTER_TAG_NAME" to CHAPTER_TAG_NAME,
                    "CHAPTER_ID_ATTR" to CHAPTER_ID_ATTR,
                ),
            ),
        )
    }

    fun injectSpeech() {
        evaluateJs(NovelWebViewJsAssets.load(activity, "novel-speech.js"))
    }

    fun injectPagedReader() {
        val js = NovelWebViewJsAssets.loadWith(
            activity,
            "paged-reader.js",
            mapOf(
                "TSUNDOKU_OBJECT_NAME" to TSUNDOKU_OBJECT_NAME,
                "CHAPTERS_CONTAINER_ID" to TSUNDOKU_CHAPTERS_CONTAINER_ID,
                "PAGED_BODY_CLASS" to PAGED_BODY_CLASS,
                "PAGE_EVENT" to EVENT_PAGE_CHANGE,
                "PROGRESS_EVENT" to NovelWebViewChapterMeta.EVENT_PROGRESS,
                "PAGED_ENABLED" to preferences.novelPagedMode.get().toString(),
                "PAGED_DRAG_COMMIT_FRACTION" to (preferences.novelPagedDragCommitPercent.get() / 100.0).toString(),
                "PAGED_EDGE_COMMIT_FRACTION" to (preferences.novelPagedDragCommitPercent.get() / 100.0).toString(),
                "SAFE_TOP_VAR" to NovelWebViewChapterMeta.CSS_VAR_SAFE_TOP,
                "SAFE_BOTTOM_VAR" to NovelWebViewChapterMeta.CSS_VAR_SAFE_BOTTOM,
            ),
        )
        evaluateJs(js)
    }

    fun injectScrollTracking() {
        val autoLoadThreshold = preferences.novelAutoLoadNextChapterAt.get()
        val effectiveThreshold = if (autoLoadThreshold > 0) autoLoadThreshold / 100.0 else 0.95
        val js = NovelWebViewJsAssets.loadWith(
            activity,
            "scroll-tracking.js",
            mapOf(
                "TSUNDOKU_OBJECT_NAME" to TSUNDOKU_OBJECT_NAME,
                "CHAPTER_DIVIDER_CLASS" to CHAPTER_DIVIDER_CLASS,
                "CHAPTER_ID_ATTR" to CHAPTER_ID_ATTR,
                "INFINITE_SCROLL_ENABLED" to preferences.novelInfiniteScroll.get().toString(),
                "LOAD_THRESHOLD" to effectiveThreshold.toString(),
                "DONE_THRESHOLD" to NovelProgress.DONE_THRESHOLD.toString(),
                "PROGRESS_EVENT" to NovelWebViewChapterMeta.EVENT_PROGRESS,
                "PAGED_ENABLED" to preferences.novelPagedMode.get().toString(),
            ),
        )
        evaluateJs(js)
    }

    companion object {
        const val STYLE_ID_CUSTOM = "tsundoku-custom-style"
        const val ID_NEXT_CHAPTER_BTN_CONTAINER = "next-chapter-btn-container"

        internal fun fontOverrideCss(sourceCssPriority: Boolean, useOriginalFonts: Boolean): Pair<String, String> {
            if (sourceCssPriority) return "" to ""
            val ffInherit = if (useOriginalFonts) "" else " font-family: inherit !important;"
            val starOverride = "font-size: inherit !important;$ffInherit"
            val headings = "h1 { font-size: 2em !important; } " +
                "h2 { font-size: 1.5em !important; } " +
                "h3 { font-size: 1.17em !important; } " +
                "h4 { font-size: 1em !important; } " +
                "h5 { font-size: 0.83em !important; } " +
                "h6 { font-size: 0.67em !important; }"
            return starOverride to headings
        }

        internal fun snippetsToRun(
            enabledSnippets: List<CodeSnippet>,
            reapplyChangedOnly: Boolean,
            lastAppliedSnippetCode: Map<String, String>,
        ): List<CodeSnippet> = if (reapplyChangedOnly) {
            enabledSnippets.filter { lastAppliedSnippetCode[it.id] != it.code }
        } else {
            enabledSnippets
        }

        internal fun nextAppliedSnippetCode(
            lastAppliedSnippetCode: Map<String, String>,
            enabledSnippets: List<CodeSnippet>,
        ): Map<String, String> = lastAppliedSnippetCode + enabledSnippets.associate { it.id to it.code }
    }
}
