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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

/** Board "Extensions": Update and Trust are filled, Install is outlined. */
@Composable
internal fun TsuzukiExtensionButton(
    text: String,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val tokens = TsuzukiTheme.tokens
    Surface(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        color = if (filled) tokens.accent else Color.Transparent,
        contentColor = if (filled) tokens.onAccent else tokens.dotOn,
        border = if (filled) null else BorderStroke(1.dp, tokens.mutedText),
    ) {
        Text(
            tsuzukiMenuLabel(text),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}
