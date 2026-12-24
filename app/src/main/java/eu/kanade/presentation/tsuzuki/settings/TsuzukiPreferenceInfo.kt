package eu.kanade.presentation.tsuzuki.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.more.settings.widget.PrefsHorizontalPadding
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme

/** A settings note with its icon beside the text instead of on a line of its own. */
@Composable
internal fun TsuzukiPreferenceInfo(text: String) {
    val color = TsuzukiTheme.tokens.mutedText
    Row(
        modifier = Modifier.padding(horizontal = PrefsHorizontalPadding, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(20.dp), tint = color)
        Text(
            text = tsuzukiCase(text) ?: text,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = color,
        )
    }
}
