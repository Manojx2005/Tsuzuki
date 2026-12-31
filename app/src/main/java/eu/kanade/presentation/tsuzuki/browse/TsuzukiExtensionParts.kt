package eu.kanade.presentation.tsuzuki.browse

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTile
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** Board "Extensions": how many updates are ready, and one tile that installs them all. */
@Composable
internal fun TsuzukiExtensionUpdatesSummary(count: Int, onUpdateAll: () -> Unit, enabled: Boolean = true) {
    val tokens = TsuzukiTheme.tokens
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(start = 12.dp, end = 12.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TsuzukiTile(Modifier.weight(1f).fillMaxHeight(), padding = 16.dp) {
            Text(
                tsuzukiMenuLabel(stringResource(MR.strings.ext_updates_pending)),
                color = tokens.mutedText,
                style = MaterialTheme.typography.labelMedium,
            )
            Text(count.toString(), color = tokens.dotOn, style = MaterialTheme.typography.displaySmall)
        }
        Surface(
            onClick = onUpdateAll,
            modifier = Modifier.weight(1f).fillMaxHeight(),
            enabled = enabled,
            shape = RoundedCornerShape(24.dp),
            color = tokens.accent,
            contentColor = tokens.onAccent,
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.Refresh, contentDescription = null)
                Text(
                    tsuzukiMenuLabel(stringResource(MR.strings.ext_update_all)),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

/**
 * Board "Extensions": Update and Trust are filled, Install is outlined. A word too long for the row, as in German or
 * with large text, becomes [icon], so the name of the extension keeps its room.
 */
@Composable
internal fun TsuzukiExtensionButton(
    icon: ImageVector,
    text: String,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val tokens = TsuzukiTheme.tokens
    val label = tsuzukiMenuLabel(text)
    val style = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val width = remember(measurer, label, style) { measurer.measure(label, style, maxLines = 1).size.width }
    val fits = with(LocalDensity.current) { width.toDp() } <= MAX_BUTTON_LABEL
    Surface(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        color = if (filled) tokens.accent else Color.Transparent,
        contentColor = if (filled) tokens.onAccent else tokens.dotOn,
        border = if (filled) null else BorderStroke(1.dp, tokens.mutedText),
    ) {
        if (fits) {
            Text(label, style = style, maxLines = 1, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
        } else {
            Icon(icon, text, Modifier.padding(horizontal = 14.dp, vertical = 8.dp).size(20.dp))
        }
    }
}

private val MAX_BUTTON_LABEL = 88.dp
