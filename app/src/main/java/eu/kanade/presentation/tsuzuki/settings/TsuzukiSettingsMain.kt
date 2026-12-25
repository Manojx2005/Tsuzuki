package eu.kanade.presentation.tsuzuki.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.theme.tsuzuki.OneLineAutoSize
import eu.kanade.presentation.theme.tsuzuki.TsuzukiNavItem
import eu.kanade.presentation.theme.tsuzuki.TsuzukiRail
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.WholeWordAutoSize
import eu.kanade.presentation.theme.tsuzuki.case
import eu.kanade.presentation.theme.tsuzuki.oneWordMinSize
import eu.kanade.presentation.theme.tsuzuki.tileFill
import eu.kanade.presentation.theme.tsuzuki.tsuzukiBackground
import eu.kanade.presentation.theme.tsuzuki.tsuzukiPress
import eu.kanade.tachiyomi.ui.home.HomeScreen
import tachiyomi.core.common.util.lang.launchUI
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The title of a settings page (board easier-2026-12 "Settings"): one 48 dp row with a round back button, the name in
 * the display face as large as the row allows, and at most one action. Beside the tablet rail there is no back button.
 */
@Composable
fun TsuzukiSettingsTitle(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    note: (@Composable () -> Unit)? = null,
    end: (@Composable () -> Unit)? = null,
) {
    val t = TsuzukiTheme.tokens
    Row(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (onBack != null) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .then(tileFill(t, CircleShape))
                    .clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(MR.strings.tsz_a11y_back),
                    tint = Color.White,
                )
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Text(
                t.case(title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.displaySmall.copy(lineHeight = 40.sp),
                color = Color.White,
                maxLines = 1,
                softWrap = false,
                autoSize = OneLineAutoSize(min = 18.sp, max = 36.sp),
                overflow = TextOverflow.Ellipsis,
            )
            note?.invoke()
        }
        end?.invoke()
    }
}

/**
 * One settings page in the list: its icon and name, then a switch, a [value] or a chevron. On tablets ([twoPane]) the
 * open page is outlined in the accent.
 */
@Composable
fun TsuzukiSettingsSectionRow(
    title: String,
    icon: ImageVector,
    twoPane: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    checked: Boolean? = null,
    value: (@Composable () -> Unit)? = null,
) {
    val t = TsuzukiTheme.tokens
    val press = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(18.dp)
    val interaction = if (checked == null) {
        Modifier.clickable(interactionSource = press, indication = ripple(), role = Role.Button, onClick = onClick)
    } else {
        Modifier.toggleable(checked, interactionSource = press, indication = ripple(), role = Role.Switch) { onClick() }
    }
    Row(
        Modifier
            .tsuzukiPress(press)
            .then(modifier)
            .then(
                if (twoPane) {
                    Modifier
                        .padding(horizontal = 12.dp)
                        .clip(shape)
                        .then(
                            if (selected) Modifier.background(t.tile).border(1.5.dp, t.accent, shape) else Modifier,
                        )
                } else {
                    Modifier
                },
            )
            .then(interaction)
            .semantics { this.selected = selected }
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        Text(
            t.case(title),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold),
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            autoSize = WholeWordAutoSize(min = oneWordMinSize(14.sp), max = 14.sp),
        )
        value?.invoke()
        if (checked != null) {
            Switch(checked = checked, onCheckedChange = null)
        } else if (!twoPane) {
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = t.mutedText,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Tablet settings (board "TabletSettings"): the app rail stays on the left with More selected, then the section list
 * and the open section. Picking a rail destination leaves Settings for that tab. The list is narrower than the stock
 * half-and-half split so the section on the right gets the room, as on the board.
 */
@Composable
fun TsuzukiSettingsTwoPane(
    onLeave: () -> Unit,
    onSearch: () -> Unit,
    startContent: @Composable BoxScope.() -> Unit,
    endContent: @Composable BoxScope.() -> Unit,
) {
    val t = TsuzukiTheme.tokens

    // Home isn't composed while Settings is on top, so leave first; the event waits for Home to listen again.
    fun open(tab: HomeScreen.Tab) {
        onLeave()
        launchUI { HomeScreen.openTab(tab) }
    }
    val homeLabel = stringResource(MR.strings.tsz_home)
    val libraryLabel = stringResource(MR.strings.label_library)
    val updatesLabel = stringResource(MR.strings.label_recent_updates)
    val browseLabel = stringResource(MR.strings.browse)
    val moreLabel = stringResource(MR.strings.label_more)
    val items = listOf(
        TsuzukiNavItem("home", homeLabel, homeLabel.uppercase(), Icons.Outlined.GridView, false) {
            open(HomeScreen.Tab.Home)
        },
        TsuzukiNavItem(
            "library",
            libraryLabel,
            libraryLabel.uppercase(),
            Icons.AutoMirrored.Outlined.MenuBook,
            false,
        ) { open(HomeScreen.Tab.Library()) },
        TsuzukiNavItem(
            "updates",
            updatesLabel,
            updatesLabel.uppercase(),
            Icons.Outlined.NotificationsNone,
            false,
        ) { open(HomeScreen.Tab.Updates) },
        TsuzukiNavItem("browse", browseLabel, browseLabel.uppercase(), Icons.Outlined.Explore, false) {
            open(HomeScreen.Tab.Browse())
        },
        TsuzukiNavItem("more", moreLabel, moreLabel.uppercase(), Icons.Outlined.MoreHoriz, true) {
            onLeave()
        },
    )
    Row(Modifier.fillMaxSize().tsuzukiBackground(t)) {
        TsuzukiRail(items = items, onSearch = onSearch, onSettings = {})
        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
            val listWidth = (maxWidth * 0.42f).coerceIn(280.dp, 360.dp)
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.width(listWidth).fillMaxHeight(), content = startContent)
                Box(Modifier.weight(1f).fillMaxHeight(), content = endContent)
            }
        }
    }
}
