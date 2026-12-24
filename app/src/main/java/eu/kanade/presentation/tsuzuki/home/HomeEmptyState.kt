package eu.kanade.presentation.tsuzuki.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.case
import eu.kanade.presentation.theme.tsuzuki.tsuzukiPress
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun EmptyHome(actions: HomeActions, compact: Boolean, bottomPad: Dp) {
    val t = TsuzukiTheme.tokens
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(
                start = if (compact) 12.dp else 28.dp,
                end = if (compact) 12.dp else 28.dp,
                top = 24.dp,
                bottom = bottomPad,
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(t.case(stringResource(MR.strings.tsz_welcome)), style = labelStyle(t), color = muted(t))
            Text(
                t.case(stringResource(MR.strings.tsz_empty_title)),
                style = displayStyle(if (compact) 52.sp else 64.sp),
                color = Color.White,
            )
            Text(
                t.case(stringResource(MR.strings.tsz_empty_body)),
                style = bodyStyle(14.sp, FontWeight.Medium).copy(lineHeight = 21.sp),
                color = muted(t),
            )
        }
        Spacer(Modifier.height(12.dp))
        // Primary action: accent tile.
        val browsePress = androidx.compose.runtime.remember {
            androidx.compose.foundation.interaction.MutableInteractionSource()
        }
        Row(
            Modifier
                .tsuzukiPress(browsePress)
                .fillMaxWidth()
                .height(120.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(t.accent)
                .clickable(
                    interactionSource = browsePress,
                    indication = androidx.compose.material3.ripple(),
                    role = Role.Button,
                    onClick = actions.onBrowse,
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                Modifier.size(64.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Explore,
                    contentDescription = null,
                    tint = t.onAccent,
                    modifier = Modifier.size(28.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    t.case(stringResource(MR.strings.tsz_browse_sources)),
                    style = bodyStyle(18.sp, FontWeight.ExtraBold),
                    color = t.onAccent,
                )
                Text(
                    t.case(stringResource(MR.strings.tsz_browse_sources_sub)),
                    style = bodyStyle(13.sp, FontWeight.SemiBold),
                    color = t.onAccent.copy(alpha = 0.8f),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionTile(
                Icons.Outlined.FileUpload,
                stringResource(MR.strings.tsz_import_backup),
                stringResource(MR.strings.tsz_import_backup_sub),
                Modifier.weight(1f),
                actions.onImportBackup,
            )
            ActionTile(
                Icons.Outlined.FolderOpen,
                stringResource(MR.strings.tsz_open_epub),
                stringResource(MR.strings.tsz_open_epub_sub),
                Modifier.weight(1f),
                actions.onOpenEpub,
            )
        }
    }
}
