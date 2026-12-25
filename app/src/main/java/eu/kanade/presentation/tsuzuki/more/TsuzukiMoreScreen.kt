package eu.kanade.presentation.tsuzuki.more

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.GetApp
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.navigator.LocalNavigator
import eu.kanade.presentation.theme.tsuzuki.OneLineAutoSize
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.WholeWordAutoSize
import eu.kanade.presentation.theme.tsuzuki.case
import eu.kanade.presentation.theme.tsuzuki.oneWordMinSize
import eu.kanade.presentation.theme.tsuzuki.tsuzukiBackground
import eu.kanade.presentation.theme.tsuzuki.tsuzukiPress
import eu.kanade.tachiyomi.tsuzuki.anime.TsuzukiAnime
import eu.kanade.tachiyomi.ui.more.DownloadQueueState
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * More in the Tsuzuki themes (board easier-2026-12 "Main"): two switches, then every destination as a low tile, so
 * the whole page fits a phone without scrolling. [MoreLayout] decides the order and the columns.
 */
@Composable
fun TsuzukiMoreScreen(
    downloadQueueStateProvider: () -> DownloadQueueState,
    downloadedOnly: Boolean,
    onDownloadedOnlyChange: (Boolean) -> Unit,
    incognitoMode: Boolean,
    onIncognitoModeChange: (Boolean) -> Unit,
    onClickHistory: () -> Unit,
    onClickDownloadQueue: () -> Unit,
    onClickCategories: () -> Unit,
    onClickStats: () -> Unit,
    onClickDataAndStorage: () -> Unit,
    onClickSettings: () -> Unit,
    onClickAbout: () -> Unit,
    onClickHelp: () -> Unit,
) {
    val t = TsuzukiTheme.tokens
    val queue = downloadQueueStateProvider()
    val pending = when (queue) {
        is DownloadQueueState.Downloading -> queue.pending
        is DownloadQueueState.Paused -> queue.pending
        DownloadQueueState.Stopped -> 0
    }
    val queueState = when (queue) {
        DownloadQueueState.Stopped -> null
        is DownloadQueueState.Paused -> stringResource(MR.strings.paused)
        is DownloadQueueState.Downloading -> pluralStringResource(MR.plurals.download_queue_summary, pending, pending)
    }
    val navigator = LocalNavigator.current
    val openAnime: () -> Unit = { navigator?.push(SettingsScreen(SettingsScreen.Destination.Anime)) }
    val labels = MoreTile.entries.associateWith { it.label() }

    BoxWithConstraints(Modifier.fillMaxSize().tsuzukiBackground(t).statusBarsPadding()) {
        val layout = moreLayout(
            contentWidth = maxWidth.value.toInt() - 2 * PAGE_MARGIN,
            screenHeight = LocalConfiguration.current.screenHeightDp,
            fontScale = LocalDensity.current.fontScale,
        )
        val labelSize = when {
            maxWidth < 340.dp -> 12.sp
            maxWidth < 600.dp || layout.flat -> 13.sp
            else -> 15.sp
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = PAGE_MARGIN.dp, end = PAGE_MARGIN.dp, top = 12.dp, bottom = 24.dp),
        ) {
            val titleSize = if (layout.flat) 30.sp else 40.sp
            Text(
                text = t.case(stringResource(MR.strings.label_more)),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = titleSize,
                    lineHeight = titleSize * 1.05f,
                ),
                color = Color.White,
                modifier = Modifier.padding(start = 4.dp, bottom = 10.dp).semantics { heading() },
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                moreRows(layout, showAnime = TsuzukiAnime.supported && !TsuzukiAnime.enabled).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { tile ->
                            val switch = when (tile) {
                                MoreTile.DOWNLOADED_ONLY -> MoreSwitch(downloadedOnly, onDownloadedOnlyChange)
                                MoreTile.INCOGNITO -> MoreSwitch(incognitoMode, onIncognitoModeChange)
                                else -> null
                            }
                            val isQueue = tile == MoreTile.DOWNLOAD_QUEUE
                            MoreTileButton(
                                icon = tile.icon,
                                label = labels.getValue(tile),
                                labelSize = labelSize,
                                flat = layout.isFlat(tile),
                                switch = switch,
                                number = if (isQueue) moreQueueNumber(pending) else null,
                                state = if (isQueue) queueState else null,
                                chevron = tile == MoreTile.ANIME,
                                onClick = when (tile) {
                                    MoreTile.SETTINGS -> onClickSettings
                                    MoreTile.HISTORY -> onClickHistory
                                    MoreTile.DOWNLOAD_QUEUE -> onClickDownloadQueue
                                    MoreTile.STATISTICS -> onClickStats
                                    MoreTile.CATEGORIES -> onClickCategories
                                    MoreTile.DATA_AND_STORAGE -> onClickDataAndStorage
                                    MoreTile.HELP -> onClickHelp
                                    MoreTile.ABOUT -> onClickAbout
                                    MoreTile.ANIME -> openAnime
                                    MoreTile.DOWNLOADED_ONLY, MoreTile.INCOGNITO -> noClick
                                },
                                modifier = Modifier.weight(layout.span(tile).toFloat()),
                            )
                        }
                        val missing = layout.columns - row.sumOf(layout::span)
                        if (missing > 0) Spacer(Modifier.weight(missing.toFloat()))
                    }
                }
            }
        }
    }
}

private const val PAGE_MARGIN = 12

/** The two switches are toggled, not clicked. */
private val noClick: () -> Unit = {}

private class MoreSwitch(val checked: Boolean, val onChange: (Boolean) -> Unit)

private val MoreTile.icon: ImageVector
    get() = when (this) {
        MoreTile.DOWNLOADED_ONLY -> Icons.Outlined.CloudDownload
        MoreTile.INCOGNITO -> Icons.Outlined.VisibilityOff
        MoreTile.SETTINGS -> Icons.Outlined.Settings
        MoreTile.HISTORY -> Icons.Outlined.History
        MoreTile.DOWNLOAD_QUEUE -> Icons.Outlined.GetApp
        MoreTile.STATISTICS -> Icons.Outlined.QueryStats
        MoreTile.CATEGORIES -> Icons.AutoMirrored.Outlined.Label
        MoreTile.DATA_AND_STORAGE -> Icons.Outlined.Storage
        MoreTile.HELP -> Icons.AutoMirrored.Outlined.HelpOutline
        MoreTile.ABOUT -> Icons.Outlined.Info
        MoreTile.ANIME -> Icons.Outlined.PlayCircle
    }

@Composable
private fun MoreTile.label(): String = stringResource(
    when (this) {
        MoreTile.DOWNLOADED_ONLY -> MR.strings.label_downloaded_only
        MoreTile.INCOGNITO -> MR.strings.pref_incognito_mode
        MoreTile.SETTINGS -> MR.strings.label_settings
        MoreTile.HISTORY -> MR.strings.label_recent_manga
        MoreTile.DOWNLOAD_QUEUE -> MR.strings.label_download_queue
        MoreTile.STATISTICS -> MR.strings.label_stats
        MoreTile.CATEGORIES -> MR.strings.categories
        MoreTile.DATA_AND_STORAGE -> MR.strings.label_data_storage
        MoreTile.HELP -> MR.strings.label_help
        MoreTile.ABOUT -> MR.strings.pref_category_about
        MoreTile.ANIME -> MR.strings.tsz_anime_media
    },
)

/** One tile: icon and number (or switch) above the name, or all in one line when [flat]. */
@Composable
private fun MoreTileButton(
    icon: ImageVector,
    label: String,
    labelSize: TextUnit,
    flat: Boolean,
    switch: MoreSwitch?,
    number: String?,
    state: String?,
    chevron: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val t = TsuzukiTheme.tokens
    val on = switch?.checked == true
    val ink = if (on) t.onAccent else Color.White
    val press = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(22.dp)
    val interaction = if (switch != null) {
        Modifier.toggleable(
            value = switch.checked,
            interactionSource = press,
            indication = ripple(),
            role = Role.Switch,
            onValueChange = switch.onChange,
        )
    } else {
        Modifier.clickable(interactionSource = press, indication = ripple(), role = Role.Button, onClick = onClick)
    }
    val base = modifier
        .tsuzukiPress(press)
        .heightIn(min = if (flat) 56.dp else 68.dp)
        .clip(shape)
        .background(if (on) t.accent else t.tile)
        .then(t.tileBorder?.takeUnless { on }?.let { Modifier.border(1.dp, it, shape) } ?: Modifier)
        .then(interaction)
        // The number has no words next to it, so TalkBack hears "Paused" or "3 remaining" here.
        .then(state?.let { Modifier.semantics { stateDescription = it } } ?: Modifier)
        .padding(horizontal = 14.dp, vertical = if (flat) 6.dp else 9.dp)

    val name = @Composable { textModifier: Modifier ->
        Text(
            t.case(label),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = labelSize,
                lineHeight = 1.2.em,
                fontWeight = FontWeight.ExtraBold,
            ),
            color = ink,
            // Beside the icon there is room for two lines but little width (board PhoneSidewaysMain).
            maxLines = if (flat) 2 else 1,
            softWrap = flat,
            // Long one-word labels (e.g. ダウンロードキュー) shrink before they are cut off.
            autoSize = if (flat) {
                WholeWordAutoSize(min = oneWordMinSize(labelSize), max = labelSize)
            } else {
                OneLineAutoSize(min = oneWordMinSize(labelSize), max = labelSize)
            },
            overflow = TextOverflow.Ellipsis,
            modifier = textModifier,
        )
    }
    val end = @Composable {
        when {
            switch != null -> TileSwitch(on)
            number != null -> Text(
                number,
                style = if (t.isDot) {
                    MaterialTheme.typography.displaySmall.copy(fontSize = 26.sp, lineHeight = 26.sp)
                } else {
                    MaterialTheme.typography.titleLarge.copy(
                        fontSize = 26.sp,
                        lineHeight = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                },
                color = t.accent,
                maxLines = 1,
                modifier = Modifier.clearAndSetSemantics {},
            )
            chevron -> Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = t.mutedText,
                modifier = Modifier.size(20.dp),
            )
        }
    }
    if (flat) {
        Row(
            base,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
            name(Modifier.weight(1f))
            end()
        }
    } else {
        Column(base, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
                end()
            }
            name(Modifier)
        }
    }
}

/** Small switch: knob right when on. The tile itself is the control. */
@Composable
private fun TileSwitch(checked: Boolean) {
    Box(
        Modifier
            .size(width = 42.dp, height = 24.dp)
            .clip(CircleShape)
            .background(if (checked) Color.Black.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.18f))
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(Modifier.size(18.dp).clip(CircleShape).background(Color.White))
    }
}
