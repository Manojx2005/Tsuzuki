package eu.kanade.presentation.reader.appbars

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.automirrored.outlined.NavigateBefore
import androidx.compose.material.icons.automirrored.outlined.NavigateNext
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VerticalAlignTop
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.theme.tsuzuki.TsuzukiStyle
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.tsuzuki.novel.TsuzukiTtsMiniPlayer
import eu.kanade.presentation.tsuzuki.reader.NovelChromeAction
import eu.kanade.presentation.tsuzuki.reader.TsuzukiNovelActions
import eu.kanade.presentation.tsuzuki.reader.TsuzukiNovelNavigation
import eu.kanade.tachiyomi.ui.reader.setting.ReaderOrientation
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.components.material.Slider
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

private val readerBarsSlideAnimationSpec = tween<IntOffset>(200)
private val readerBarsFadeAnimationSpec = tween<Float>(150)
private const val PROGRESS_SLIDER_MODE_HORIZONTAL = "horizontal"
private const val PROGRESS_SLIDER_MODE_VERTICAL_LEFT = "vertical_left"
private const val PROGRESS_SLIDER_MODE_VERTICAL_RIGHT = "vertical_right"
private const val VERTICAL_PROGRESS_SIZE_HALF = "half"
private val VERTICAL_PROGRESS_CONTAINER_WIDTH = 6.dp
private val VERTICAL_PROGRESS_EDGE_INSET = 3.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NovelReaderAppBars(
    visible: Boolean,

    // Top bar
    novelTitle: String?,
    chapterTitle: String?,
    navigateUp: () -> Unit,
    onClickTopAppBar: () -> Unit,
    bookmarked: Boolean,
    onToggleBookmarked: () -> Unit,
    onOpenInWebView: (() -> Unit)?,
    onOpenInBrowser: (() -> Unit)?,
    onShare: (() -> Unit)?,
    onReloadLocal: () -> Unit,
    onReloadSource: () -> Unit,
    onEditBottomBar: () -> Unit,
    estimates: @Composable () -> Unit = {},

    // Progress slider
    showProgressSlider: Boolean,
    progressSliderMode: String,
    verticalProgressSliderSize: String,
    currentProgress: Int, // 0-100 percentage
    onProgressChange: (Int) -> Unit,
    // Paged mode (webview only): current/total page, shown instead of the percentage when
    // pagedPageCount > 0. Dragging the slider still works in percentage terms (setProgressPercent
    // re-derives the target page from the percent).
    pagedPageIndex: Int = 0,
    pagedPageCount: Int = 0,

    // Bottom bar - navigation
    onNextChapter: () -> Unit,
    enabledNext: Boolean,
    onPreviousChapter: () -> Unit,
    enabledPrevious: Boolean,

    onNextNovelChapter: () -> Unit = onNextChapter,
    onPreviousNovelChapter: () -> Unit = onPreviousChapter,
    hasNextNovelChapter: Boolean = enabledNext,
    hasPreviousNovelChapter: Boolean = enabledPrevious,

    // Bottom bar - actions
    orientation: ReaderOrientation,
    onClickOrientation: () -> Unit,
    onClickSettings: () -> Unit,
    onScrollToTop: () -> Unit,
    isAutoScrolling: Boolean,
    onToggleAutoScroll: () -> Unit,
    // Auto-scroll has no paged-mode equivalent - hide the bottom-bar button rather than leave a
    // control that does nothing while paged mode is on.
    hideAutoScroll: Boolean = false,
    isTranslating: Boolean,
    onToggleTranslation: () -> Unit,
    onLongPressTranslation: () -> Unit,
    onRetranslate: (() -> Unit)? = null,
    isTtsActive: Boolean,
    isTtsPaused: Boolean,
    ttsControlsVisible: Boolean,
    onToggleTtsControls: () -> Unit,
    onToggleTts: () -> Unit,
    onLongPressTts: () -> Unit,
    onTtsStartFromViewport: () -> Unit = {},
    onTtsPreviousParagraph: () -> Unit = {},
    onTtsNextParagraph: () -> Unit = {},

    isEditing: Boolean = false,
    onToggleEdit: () -> Unit = {},
    isWebView: Boolean = true,
    onQuotes: () -> Unit,

    // Toolbar customization
    bottomBarItems: List<BottomBarItemState>,

    // Extra bottom offset for the floating TTS overlay so it clears the status bar
    ttsOverlayBottomPadding: Dp = 0.dp,
    showTtsMiniOverlay: Boolean = true,
    ttsMiniContent: (@Composable (Modifier, () -> Unit, () -> Unit) -> Unit)? = null,
    panelEndInset: Dp = 0.dp,
    panelBottomInset: Dp = 0.dp,

    // Measured bar heights in px (0 while hidden), so the page can inset fixed elements clear of the
    // transient reader menu bars.
    onTopBarHeight: (Int) -> Unit = {},
    onBottomBarHeight: (Int) -> Unit = {},
    // Tsuzuki: opens the contents drawer.
    onOpenContents: (() -> Unit)? = null,
    // Find in chapter (WebView renderer only; null hides the action).
    onFind: (() -> Unit)? = null,
) {
    // Tsuzuki themes: solid bars (never see-through, no red tint in Dot).
    val tsuzukiBars = eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme.tokens.style !=
        eu.kanade.presentation.theme.tsuzuki.TsuzukiStyle.NONE
    val backgroundColor = if (tsuzukiBars) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme
            .surfaceColorAtElevation(3.dp)
            .copy(alpha = if (isSystemInDarkTheme()) 0.9f else 0.95f)
    }

    var bottomBarPx by remember { mutableIntStateOf(0) }
    var listenOverlayPx by remember { mutableIntStateOf(0) }
    LaunchedEffect(visible, ttsControlsVisible, showTtsMiniOverlay, bottomBarPx, listenOverlayPx, tsuzukiBars) {
        val overlay = if (tsuzukiBars && ttsControlsVisible && showTtsMiniOverlay) listenOverlayPx else 0
        onBottomBarHeight((if (visible) bottomBarPx else 0) + overlay)
    }

    // onSizeChanged doesn't fire a final 0 when AnimatedVisibility removes the bars, so clear the
    // reported top height here when the menu hides. The floating Listen dock is measured separately.
    LaunchedEffect(visible) {
        if (!visible) {
            onTopBarHeight(0)
        }
    }

    Box(modifier = Modifier.fillMaxHeight().padding(end = panelEndInset, bottom = panelBottomInset)) {
        Column(modifier = Modifier.fillMaxHeight()) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(initialOffsetY = { -it }, animationSpec = readerBarsSlideAnimationSpec) +
                    fadeIn(animationSpec = readerBarsFadeAnimationSpec),
                exit = slideOutVertically(targetOffsetY = { -it }, animationSpec = readerBarsSlideAnimationSpec) +
                    fadeOut(animationSpec = readerBarsFadeAnimationSpec),
            ) {
                NovelReaderTopBar(
                    modifier = Modifier
                        .onSizeChanged { onTopBarHeight(it.height) }
                        .background(backgroundColor)
                        .clickable(onClick = onClickTopAppBar),
                    novelTitle = novelTitle,
                    chapterTitle = chapterTitle,
                    estimates = estimates,
                    navigateUp = navigateUp,
                    bookmarked = bookmarked,
                    onToggleBookmarked = onToggleBookmarked,
                    onOpenInWebView = onOpenInWebView,
                    onOpenInBrowser = onOpenInBrowser,
                    onShare = onShare,
                    onReloadLocal = onReloadLocal,
                    onReloadSource = onReloadSource,
                    onEditBottomBar = onEditBottomBar,
                    onRetranslate = onRetranslate,
                    onOpenContents = onOpenContents,
                    onFind = onFind,
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (visible && showProgressSlider &&
                    (
                        progressSliderMode == PROGRESS_SLIDER_MODE_VERTICAL_LEFT ||
                            progressSliderMode == PROGRESS_SLIDER_MODE_VERTICAL_RIGHT
                        )
                ) {
                    val alignment = if (progressSliderMode == PROGRESS_SLIDER_MODE_VERTICAL_LEFT) {
                        Alignment.CenterStart
                    } else {
                        Alignment.CenterEnd
                    }
                    val heightFraction = if (verticalProgressSliderSize == VERTICAL_PROGRESS_SIZE_HALF) {
                        0.5f
                    } else {
                        1f
                    }
                    NovelVerticalProgressSlider(
                        modifier = Modifier
                            .align(alignment)
                            .padding(horizontal = VERTICAL_PROGRESS_EDGE_INSET, vertical = MaterialTheme.padding.small)
                            .fillMaxHeight(heightFraction),
                        currentProgress = currentProgress,
                        onProgressChange = onProgressChange,
                        backgroundColor = backgroundColor,
                    )
                }

                if (ttsControlsVisible && showTtsMiniOverlay) {
                    NovelTtsControlsOverlay(
                        isTtsActive = isTtsActive,
                        isTtsPaused = isTtsPaused,
                        onPauseResume = onToggleTts,
                        onPrevParagraph = onTtsPreviousParagraph,
                        onNextParagraph = onTtsNextParagraph,
                        onStartFromViewport = onTtsStartFromViewport,
                        themedContent = ttsMiniContent,
                        onClose = onToggleTtsControls,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .onSizeChanged { listenOverlayPx = it.height }
                            .padding(bottom = MaterialTheme.padding.small + ttsOverlayBottomPadding),
                    )
                }
            }

            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(initialOffsetY = { it }, animationSpec = readerBarsSlideAnimationSpec) +
                    fadeIn(animationSpec = readerBarsFadeAnimationSpec),
                exit = slideOutVertically(targetOffsetY = { it }, animationSpec = readerBarsSlideAnimationSpec) +
                    fadeOut(animationSpec = readerBarsFadeAnimationSpec),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { bottomBarPx = it.height }
                        .background(backgroundColor)
                        .windowInsetsPadding(WindowInsets.navigationBars),
                ) {
                    if (tsuzukiBars) {
                        TsuzukiNovelNavigation(
                            enabledPrevious = hasPreviousNovelChapter,
                            onPrevious = onPreviousNovelChapter,
                            enabledNext = hasNextNovelChapter,
                            onNext = onNextNovelChapter,
                        ) {
                            if (showProgressSlider && progressSliderMode == PROGRESS_SLIDER_MODE_HORIZONTAL) {
                                NovelProgressSlider(
                                    modifier = Modifier.fillMaxWidth(),
                                    currentProgress = currentProgress,
                                    onProgressChange = onProgressChange,
                                    backgroundColor = backgroundColor,
                                    pagedPageIndex = pagedPageIndex,
                                    pagedPageCount = pagedPageCount,
                                    compact = true,
                                )
                            }
                        }
                    } else if (showProgressSlider && progressSliderMode == PROGRESS_SLIDER_MODE_HORIZONTAL) {
                        NovelProgressSlider(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = MaterialTheme.padding.medium),
                            currentProgress = currentProgress,
                            onProgressChange = onProgressChange,
                            backgroundColor = backgroundColor,
                            pagedPageIndex = pagedPageIndex,
                            pagedPageCount = pagedPageCount,
                        )
                    }

                    NovelReaderBottomBar(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = MaterialTheme.padding.small),
                        items = bottomBarItems,
                        onNextChapter = onNextChapter,
                        enabledNext = enabledNext,
                        onPreviousChapter = onPreviousChapter,
                        enabledPrevious = enabledPrevious,
                        orientation = orientation,
                        onClickOrientation = onClickOrientation,
                        onClickSettings = onClickSettings,
                        onScrollToTop = onScrollToTop,
                        isAutoScrolling = isAutoScrolling,
                        onToggleAutoScroll = onToggleAutoScroll,
                        hideAutoScroll = hideAutoScroll,
                        isTranslating = isTranslating,
                        onToggleTranslation = onToggleTranslation,
                        onLongPressTranslation = onLongPressTranslation,
                        isTtsActive = isTtsActive,
                        ttsControlsVisible = ttsControlsVisible,
                        onToggleTtsControls = onToggleTtsControls,
                        onLongPressTts = onLongPressTts,
                        isEditing = isEditing,
                        isWebView = isWebView,
                        onToggleEdit = onToggleEdit,
                        onQuotes = onQuotes,
                        onTtsStartFromViewport = onTtsStartFromViewport,
                        onTtsPreviousParagraph = onTtsPreviousParagraph,
                        onTtsNextParagraph = onTtsNextParagraph,
                    )
                }
            }
        }
    }
}

@Composable
private fun NovelReaderTopBar(
    novelTitle: String?,
    chapterTitle: String?,
    navigateUp: () -> Unit,
    bookmarked: Boolean,
    onToggleBookmarked: () -> Unit,
    onOpenInWebView: (() -> Unit)?,
    onOpenInBrowser: (() -> Unit)?,
    onShare: (() -> Unit)?,
    onReloadLocal: () -> Unit,
    onReloadSource: () -> Unit,
    onEditBottomBar: () -> Unit,
    onRetranslate: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onOpenContents: (() -> Unit)? = null,
    onFind: (() -> Unit)? = null,
    estimates: @Composable () -> Unit = {},
) {
    AppBar(
        modifier = modifier,
        backgroundColor = Color.Transparent,
        titleContent = {
            eu.kanade.presentation.tsuzuki.reader.TsuzukiReaderTitle(
                novelTitle,
                chapterTitle,
                novel = true,
                estimates = estimates,
            )
        },
        navigateUp = navigateUp,
        actions = {
            AppBarActions(
                actions = buildList {
                    onOpenContents?.let {
                        add(
                            AppBar.Action(
                                stringResource(MR.strings.tsz_reader_contents),
                                Icons.AutoMirrored.Outlined.List,
                                onClick = it,
                            ),
                        )
                    }
                    add(
                        AppBar.Action(
                            title = stringResource(
                                if (bookmarked) {
                                    MR.strings.action_remove_bookmark
                                } else {
                                    MR.strings.action_bookmark
                                },
                            ),
                            icon = if (bookmarked) {
                                Icons.Outlined.Bookmark
                            } else {
                                Icons.Outlined.BookmarkBorder
                            },
                            onClick = onToggleBookmarked,
                        ),
                    )
                    onFind?.let {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.tsz_find_action),
                                onClick = it,
                                icon = eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons.searchChapters,
                            ),
                        )
                    }
                    add(
                        AppBar.OverflowAction(
                            title = stringResource(TDMR.strings.action_reload_local),
                            onClick = onReloadLocal,
                            icon = eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons.reload,
                        ),
                    )
                    add(
                        AppBar.OverflowAction(
                            title = stringResource(TDMR.strings.action_reload_source),
                            onClick = onReloadSource,
                            icon = eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons.refresh,
                        ),
                    )
                    add(
                        AppBar.OverflowAction(
                            title = stringResource(TDMR.strings.action_edit_appbar),
                            onClick = onEditBottomBar,
                            icon = eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons.edit,
                        ),
                    )
                    onOpenInWebView?.let {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_open_in_web_view),
                                onClick = it,
                                icon = eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons.webView,
                            ),
                        )
                    }
                    onOpenInBrowser?.let {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_open_in_browser),
                                onClick = it,
                                icon = eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons.browser,
                            ),
                        )
                    }
                    onShare?.let {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(MR.strings.action_share),
                                onClick = it,
                                icon = eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons.share,
                            ),
                        )
                    }
                    onRetranslate?.let {
                        add(
                            AppBar.OverflowAction(
                                title = stringResource(TDMR.strings.action_retranslate),
                                onClick = it,
                                icon = eu.kanade.presentation.theme.tsuzuki.TsuzukiMenuIcons.translate,
                            ),
                        )
                    }
                },
            )
        },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NovelReaderBottomBar(
    items: List<BottomBarItemState>,
    onNextChapter: () -> Unit,
    enabledNext: Boolean,
    onPreviousChapter: () -> Unit,
    enabledPrevious: Boolean,
    orientation: ReaderOrientation,
    onClickOrientation: () -> Unit,
    onClickSettings: () -> Unit,
    onScrollToTop: () -> Unit,
    isAutoScrolling: Boolean,
    onToggleAutoScroll: () -> Unit,
    hideAutoScroll: Boolean,
    isTranslating: Boolean,
    onToggleTranslation: () -> Unit,
    onLongPressTranslation: () -> Unit,
    isTtsActive: Boolean,
    ttsControlsVisible: Boolean,
    onToggleTtsControls: () -> Unit,
    onLongPressTts: () -> Unit,
    isEditing: Boolean,
    isWebView: Boolean,
    onToggleEdit: () -> Unit,
    onQuotes: () -> Unit,
    onTtsStartFromViewport: () -> Unit,
    onTtsPreviousParagraph: () -> Unit,
    onTtsNextParagraph: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val enabledItems = remember(items, isWebView, hideAutoScroll) {
        items.filter {
            it.enabled && (isWebView || it.item != BottomBarItem.EDIT) &&
                (!hideAutoScroll || it.item != BottomBarItem.AUTO_SCROLL)
        }
    }

    if (TsuzukiTheme.tokens.style != TsuzukiStyle.NONE) {
        val actions = enabledItems.mapNotNull { (item) ->
            val (icon, label) = bottomBarItemInfo(item, orientation, isAutoScrolling, isTtsActive, false)
            when (item) {
                BottomBarItem.PREV_CHAPTER, BottomBarItem.NEXT_CHAPTER -> null
                BottomBarItem.SCROLL_TO_TOP -> NovelChromeAction(
                    icon,
                    label,
                    onScrollToTop,
                    shortLabel = stringResource(MR.strings.tsz_q8_reader_top),
                )
                BottomBarItem.TRANSLATE -> NovelChromeAction(
                    icon,
                    label,
                    onToggleTranslation,
                    onLongPressTranslation,
                    isTranslating,
                )
                BottomBarItem.AUTO_SCROLL -> NovelChromeAction(
                    if (isAutoScrolling) Icons.Outlined.Stop else icon,
                    if (isAutoScrolling) stringResource(TDMR.strings.action_stop_auto_scroll) else label,
                    onToggleAutoScroll,
                    active = isAutoScrolling,
                    shortLabel = stringResource(
                        if (isAutoScrolling) MR.strings.tsz_q8_reader_stop else MR.strings.tsz_q8_reader_scroll,
                    ),
                )
                BottomBarItem.TTS -> NovelChromeAction(
                    Icons.Outlined.VolumeUp,
                    stringResource(MR.strings.tsz_reader_listen),
                    onToggleTtsControls,
                    onLongPressTts,
                    ttsControlsVisible,
                )
                BottomBarItem.TTS_PREV_PARAGRAPH -> NovelChromeAction(
                    icon,
                    label,
                    onTtsPreviousParagraph,
                    shortLabel = stringResource(MR.strings.tsz_q8_reader_back),
                )
                BottomBarItem.TTS_NEXT_PARAGRAPH -> NovelChromeAction(
                    icon,
                    label,
                    onTtsNextParagraph,
                    shortLabel = stringResource(MR.strings.tsz_q8_reader_next),
                )
                BottomBarItem.TTS_VIEWPORT -> NovelChromeAction(
                    icon,
                    stringResource(MR.strings.tsz_reader_listen_here),
                    onTtsStartFromViewport,
                    shortLabel = stringResource(MR.strings.tsz_q8_reader_here),
                )
                BottomBarItem.ORIENTATION -> NovelChromeAction(
                    icon,
                    label,
                    onClickOrientation,
                    shortLabel = stringResource(MR.strings.tsz_q8_reader_rotate),
                )
                BottomBarItem.SETTINGS -> NovelChromeAction(icon, label, onClickSettings)
                BottomBarItem.QUOTES -> NovelChromeAction(icon, label, onQuotes)
                BottomBarItem.EDIT -> NovelChromeAction(icon, label, onToggleEdit, active = isEditing)
            }
        }
        TsuzukiNovelActions(actions, modifier)
        return
    }

    Box(modifier = modifier) {
        val iconSize = 24.dp
        val buttonSize = 48.dp
        val paddingSize = 4.dp

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            enabledItems.forEach { itemState ->
                when (itemState.item) {
                    BottomBarItem.PREV_CHAPTER -> IconButton(
                        onClick = onPreviousChapter,
                        enabled = enabledPrevious,
                        modifier = Modifier.size(buttonSize),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.NavigateBefore,
                            contentDescription = stringResource(MR.strings.action_previous_chapter),
                            modifier = Modifier.size(iconSize),
                        )
                    }

                    BottomBarItem.NEXT_CHAPTER -> IconButton(
                        onClick = onNextChapter,
                        enabled = enabledNext,
                        modifier = Modifier.size(buttonSize),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.NavigateNext,
                            contentDescription = stringResource(MR.strings.action_next_chapter),
                            modifier = Modifier.size(iconSize),
                        )
                    }

                    // Scroll to top
                    BottomBarItem.SCROLL_TO_TOP -> IconButton(
                        onClick = onScrollToTop,
                        modifier = Modifier.size(buttonSize),
                    ) {
                        Icon(
                            Icons.Outlined.VerticalAlignTop,
                            contentDescription = stringResource(TDMR.strings.action_scroll_to_top),
                            modifier = Modifier.size(iconSize),
                        )
                    }

                    // Translation toggle - tap for quick translate, long-press for language picker
                    BottomBarItem.TRANSLATE -> androidx.compose.material3.Surface(
                        modifier = Modifier
                            .size(buttonSize)
                            .padding(paddingSize),
                        shape = MaterialTheme.shapes.small,
                        color = if (isTranslating) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                    ) {
                        Box(
                            modifier = Modifier.combinedClickable(
                                onClick = onToggleTranslation,
                                onLongClick = onLongPressTranslation,
                            ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Translate,
                                contentDescription = stringResource(TDMR.strings.action_translate),
                                tint = if (isTranslating) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(iconSize),
                            )
                        }
                    }

                    // Auto-scroll toggle
                    BottomBarItem.AUTO_SCROLL -> IconButton(
                        onClick = onToggleAutoScroll,
                        modifier = Modifier.size(buttonSize),
                    ) {
                        Icon(
                            imageVector = if (isAutoScrolling) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                            contentDescription = stringResource(
                                if (isAutoScrolling) {
                                    TDMR.strings.action_stop_auto_scroll
                                } else {
                                    TDMR.strings.action_start_auto_scroll
                                },
                            ),
                            modifier = Modifier.size(iconSize),
                        )
                    }

                    // TTS toggle - tap to show/hide controls overlay, long press to stop
                    BottomBarItem.TTS -> androidx.compose.material3.Surface(
                        modifier = Modifier
                            .size(buttonSize)
                            .padding(paddingSize),
                        shape = MaterialTheme.shapes.small,
                        color = if (ttsControlsVisible) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            Color.Transparent
                        },
                    ) {
                        Box(
                            modifier = Modifier.combinedClickable(
                                onClick = onToggleTtsControls,
                                onLongClick = onLongPressTts,
                            ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (ttsControlsVisible) {
                                    Icons.Outlined.VolumeUp
                                } else {
                                    Icons.Outlined.RecordVoiceOver
                                },
                                contentDescription = stringResource(TDMR.strings.pref_novel_tts),
                                tint = if (ttsControlsVisible) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(iconSize),
                            )
                        }
                    }

                    // Legacy items kept in enum for serialization compat — no longer rendered
                    BottomBarItem.TTS_PREV_PARAGRAPH,
                    BottomBarItem.TTS_NEXT_PARAGRAPH,
                    BottomBarItem.TTS_VIEWPORT,
                    -> Unit

                    // Orientation
                    BottomBarItem.ORIENTATION -> IconButton(
                        onClick = onClickOrientation,
                        modifier = Modifier.size(buttonSize),
                    ) {
                        Icon(
                            orientation.icon,
                            contentDescription = stringResource(MR.strings.rotation_type),
                            modifier = Modifier.size(iconSize),
                        )
                    }

                    // Settings
                    BottomBarItem.SETTINGS -> IconButton(
                        onClick = onClickSettings,
                        modifier = Modifier.size(buttonSize),
                    ) {
                        Icon(
                            Icons.Outlined.Settings,
                            contentDescription = stringResource(MR.strings.action_settings),
                            modifier = Modifier.size(iconSize),
                        )
                    }

                    // Quotes
                    BottomBarItem.QUOTES -> IconButton(
                        onClick = onQuotes,
                        modifier = Modifier.size(buttonSize),
                    ) {
                        Icon(
                            Icons.Outlined.FormatQuote,
                            contentDescription = stringResource(TDMR.strings.action_quotes),
                            modifier = Modifier.size(iconSize),
                        )
                    }

                    // Edit
                    BottomBarItem.EDIT -> androidx.compose.material3.Surface(
                        modifier = Modifier
                            .size(buttonSize)
                            .padding(paddingSize),
                        shape = MaterialTheme.shapes.small,
                        color = if (isEditing) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        border = if (isEditing) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                    ) {
                        IconButton(onClick = onToggleEdit) {
                            Icon(
                                Icons.Outlined.Edit,
                                contentDescription = stringResource(MR.strings.action_edit),
                                tint = if (isEditing) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(iconSize),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NovelTtsControlsOverlay(
    isTtsActive: Boolean,
    isTtsPaused: Boolean,
    onPauseResume: () -> Unit,
    onPrevParagraph: () -> Unit,
    onNextParagraph: () -> Unit,
    onStartFromViewport: () -> Unit,
    modifier: Modifier = Modifier,
    themedContent: (@Composable (Modifier, () -> Unit, () -> Unit) -> Unit)? = null,
    onClose: () -> Unit = {},
) {
    if (themedContent != null && TsuzukiTheme.tokens.style != TsuzukiStyle.NONE) {
        themedContent(modifier, onClose, onPauseResume)
        return
    }
    if (TsuzukiTheme.tokens.style != TsuzukiStyle.NONE) {
        TsuzukiTtsMiniPlayer(
            isTtsActive = isTtsActive,
            isTtsPaused = isTtsPaused,
            onPauseResume = onPauseResume,
            onPrevParagraph = onPrevParagraph,
            onNextParagraph = onNextParagraph,
            onStartFromViewport = onStartFromViewport,
            modifier = modifier,
        )
        return
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onStartFromViewport) {
            Icon(
                Icons.Outlined.Visibility,
                contentDescription = stringResource(MR.strings.tsz_tts_read_from_here),
                modifier = Modifier.size(22.dp),
            )
        }
        IconButton(onClick = onPrevParagraph) {
            Icon(
                Icons.Outlined.FastRewind,
                contentDescription = stringResource(TDMR.strings.tts_prev_paragraph),
                modifier = Modifier.size(22.dp),
            )
        }
        IconButton(onClick = onPauseResume) {
            Icon(
                imageVector = if (isTtsActive && !isTtsPaused) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                contentDescription = stringResource(TDMR.strings.pref_novel_tts),
                modifier = Modifier.size(22.dp),
            )
        }
        IconButton(onClick = onNextParagraph) {
            Icon(
                Icons.Outlined.FastForward,
                contentDescription = stringResource(TDMR.strings.tts_next_paragraph),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

// Resolves display icon + label per item — keeps the when() out of the sheet
@Composable
internal fun bottomBarItemInfo(
    item: BottomBarItem,
    orientation: ReaderOrientation,
    isAutoScrolling: Boolean,
    isTtsActive: Boolean,
    isTtsPaused: Boolean,
): Pair<ImageVector, String> = when (item) {
    BottomBarItem.PREV_CHAPTER ->
        Icons.AutoMirrored.Outlined.NavigateBefore to
            stringResource(MR.strings.action_previous_chapter)
    BottomBarItem.NEXT_CHAPTER ->
        Icons.AutoMirrored.Outlined.NavigateNext to
            stringResource(MR.strings.action_next_chapter)
    BottomBarItem.SCROLL_TO_TOP -> Icons.Outlined.VerticalAlignTop to stringResource(TDMR.strings.action_scroll_to_top)
    BottomBarItem.TRANSLATE -> Icons.Outlined.Translate to stringResource(TDMR.strings.action_translate)
    BottomBarItem.AUTO_SCROLL -> Icons.Outlined.PlayArrow to stringResource(TDMR.strings.action_start_auto_scroll)
    BottomBarItem.TTS -> Icons.Outlined.RecordVoiceOver to stringResource(TDMR.strings.pref_novel_tts)
    BottomBarItem.TTS_VIEWPORT ->
        Icons.Outlined.Visibility to
            stringResource(MR.strings.tsz_reader_listen_here)
    BottomBarItem.TTS_PREV_PARAGRAPH -> Icons.Outlined.FastRewind to stringResource(TDMR.strings.tts_prev_paragraph)
    BottomBarItem.TTS_NEXT_PARAGRAPH -> Icons.Outlined.FastForward to stringResource(TDMR.strings.tts_next_paragraph)
    BottomBarItem.QUOTES -> Icons.Outlined.FormatQuote to stringResource(TDMR.strings.action_quotes)
    BottomBarItem.ORIENTATION -> orientation.icon to stringResource(MR.strings.rotation_type)
    BottomBarItem.SETTINGS -> Icons.Outlined.Settings to stringResource(MR.strings.action_settings)
    BottomBarItem.EDIT -> Icons.Outlined.Edit to stringResource(MR.strings.action_edit)
}

@Composable
private fun NovelProgressSlider(
    currentProgress: Int,
    onProgressChange: (Int) -> Unit,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
    pagedPageIndex: Int = 0,
    pagedPageCount: Int = 0,
    compact: Boolean = false,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val sliderDragged by interactionSource.collectIsDraggedAsState()
    val isPaged = pagedPageCount > 0
    val pageLabel = "${(pagedPageIndex + 1).coerceAtMost(pagedPageCount)}/$pagedPageCount"
    val maxPageLabel = "$pagedPageCount/$pagedPageCount"

    LaunchedEffect(currentProgress) {
        if (sliderDragged) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    if (compact) {
        eu.kanade.presentation.tsuzuki.reader.TsuzukiNovelProgress(
            modifier = modifier,
            currentProgress = currentProgress,
            pageLabel = pageLabel.takeIf { isPaged },
            onProgressChange = onProgressChange,
            interactionSource = interactionSource,
        )
        return
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(backgroundColor)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Current progress percentage, or "page N/M" while paged mode is active
        Box(contentAlignment = Alignment.CenterEnd) {
            Text(text = if (isPaged) pageLabel else "$currentProgress%")
            // Taking up full length so the slider doesn't shift
            Text(
                text = if (isPaged) maxPageLabel else "100%",
                color = Color.Transparent,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }

        Slider(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            value = currentProgress,
            valueRange = 0..100,
            onValueChange = { newProgress ->
                if (newProgress != currentProgress) {
                    onProgressChange(newProgress)
                }
            },
            interactionSource = interactionSource,
            track = { eu.kanade.presentation.tsuzuki.reader.TsuzukiReaderSliderTrack(it) },
            thumb = { eu.kanade.presentation.tsuzuki.reader.TsuzukiReaderSliderThumb(interactionSource) },
        )

        Text(text = if (isPaged) maxPageLabel else "100%")
    }
}

@Composable
private fun NovelVerticalProgressSlider(
    currentProgress: Int,
    onProgressChange: (Int) -> Unit,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var measuredTrackHeightPx by remember { mutableStateOf(0) }

    fun progressFromOffset(y: Float, totalHeight: Float): Int {
        if (totalHeight <= 0f) return currentProgress
        val clamped = y.coerceIn(0f, totalHeight)
        return ((clamped / totalHeight) * 100f).toInt().coerceIn(0, 100)
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(backgroundColor)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .width(VERTICAL_PROGRESS_CONTAINER_WIDTH)
                .onSizeChanged { size ->
                    measuredTrackHeightPx = size.height
                },
            contentAlignment = Alignment.Center,
        ) {
            val trackHeightPx = measuredTrackHeightPx.toFloat().coerceAtLeast(1f)
            val progressFraction = (currentProgress / 100f).coerceIn(0f, 1f)

            // Vertical track
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)),
            )

            // Filled progress from top down
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(progressFraction)
                    .width(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.primary),
            )

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(VERTICAL_PROGRESS_CONTAINER_WIDTH)
                    .pointerInput(measuredTrackHeightPx) {
                        detectTapGestures { offset ->
                            val newProgress = progressFromOffset(offset.y, trackHeightPx)
                            if (newProgress != currentProgress) {
                                onProgressChange(newProgress)
                            }
                        }
                    }
                    .pointerInput(measuredTrackHeightPx) {
                        var lastSentProgress = currentProgress
                        detectVerticalDragGestures(
                            onDragStart = { offset ->
                                val newProgress = progressFromOffset(offset.y, trackHeightPx)
                                if (newProgress != lastSentProgress) {
                                    onProgressChange(newProgress)
                                    lastSentProgress = newProgress
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            },
                            onVerticalDrag = { change, _ ->
                                val newProgress = progressFromOffset(change.position.y, trackHeightPx)
                                if (newProgress != lastSentProgress) {
                                    onProgressChange(newProgress)
                                    lastSentProgress = newProgress
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            },
                        )
                    },
            )
        }
    }
}
