package eu.kanade.presentation.tsuzuki.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.navigator.LocalNavigator
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.more.settings.screen.browse.ExtensionStoresScreen
import eu.kanade.presentation.theme.tsuzuki.TsuzukiAdaptiveSheet
import eu.kanade.presentation.theme.tsuzuki.TsuzukiStyle
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTile
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.presentation.tsuzuki.home.HomeActions
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.tsuzuki.anime.TsuzukiAnime
import eu.kanade.tachiyomi.ui.browse.extension.NovelExtensionReposScreen
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import androidx.compose.ui.res.stringResource as androidString

@Composable
internal fun BrowseMedia.setupLabel(): String = when (this) {
    BrowseMedia.NOVELS -> stringResource(TDMR.strings.label_novels)
    BrowseMedia.MANGA -> stringResource(TDMR.strings.label_manga)
    BrowseMedia.ANIME -> stringResource(MR.strings.tsz_anime_media)
}

@Composable
internal fun rememberAddSourceList(): () -> Unit {
    val navigator = LocalNavigator.current
    var choosing by rememberSaveable { mutableStateOf(false) }
    if (choosing && navigator != null) {
        val hideManga by remember { Injekt.get<BasePreferences>().hideMangaUi }.collectAsState()
        val available = listOfNotNull(
            BrowseMedia.NOVELS,
            BrowseMedia.MANGA.takeUnless { hideManga },
            BrowseMedia.ANIME.takeIf { TsuzukiAnime.supported },
        )
        TsuzukiAdaptiveSheet(onDismissRequest = { choosing = false }) { close ->
            val tokens = TsuzukiTheme.tokens
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    tsuzukiMenuLabel(androidString(R.string.tsz_setup_list_kind)),
                    Modifier.semantics { heading() }.padding(bottom = 8.dp),
                    style = MaterialTheme.typography.headlineSmall,
                    color = tokens.dotOn,
                )
                available.forEach { media ->
                    val (icon, detail) = when (media) {
                        BrowseMedia.NOVELS -> Icons.AutoMirrored.Outlined.MenuBook to R.string.tsz_setup_novel_lists
                        BrowseMedia.MANGA -> Icons.AutoMirrored.Outlined.MenuBook to R.string.tsz_setup_manga_lists
                        BrowseMedia.ANIME -> Icons.Outlined.PlayCircleOutline to R.string.tsz_setup_anime_lists
                    }
                    SourceSetupAction(icon, media.setupLabel(), androidString(detail)) {
                        close {
                            choosing = false
                            val screen = when (media) {
                                BrowseMedia.NOVELS -> NovelExtensionReposScreen(startAdding = true)
                                BrowseMedia.MANGA -> ExtensionStoresScreen(startAdding = true)
                                BrowseMedia.ANIME -> {
                                    TsuzukiAnime.preference(Injekt.get()).set(true)
                                    AnimeExtensionReposScreen
                                }
                            }
                            navigator.push(screen)
                        }
                    }
                }
                Text(
                    tsuzukiMenuLabel(androidString(R.string.tsz_setup_list_trust)),
                    Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.mutedText,
                )
            }
        }
    }
    return { choosing = true }
}

@Composable
internal fun FirstRunHome(actions: HomeActions, bottomPad: Dp) {
    val preview = LocalInspectionMode.current
    val animeOn = !preview && TsuzukiAnime.enabled
    val sources = if (preview) emptyMap() else rememberSourceSetup(animeOn)
    if (sources == null) return
    val hideManga = if (preview) {
        false
    } else {
        val hidden by remember { Injekt.get<BasePreferences>().hideMangaUi }.collectAsState()
        hidden
    }
    val enabledMedia = sources.filterKeys { it != BrowseMedia.MANGA || !hideManga }
    val count = enabledMedia.values.sumOf(SourceSetup::listCount)
    val stage = sourceSetupStage(count, enabledMedia.values.any(SourceSetup::hasOnlineSources))
    val chooseMedia = enabledMedia.entries.firstOrNull { it.value.listCount > 0 }?.key ?: BrowseMedia.NOVELS
    val navigator = LocalNavigator.current
    val addList = rememberAddSourceList()
    BoxWithConstraints(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = bottomPad),
    ) {
        val headline: @Composable () -> Unit = {
            val tokens = TsuzukiTheme.tokens
            Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (stage != SourceSetupStage.READY) {
                    Text(
                        tsuzukiMenuLabel(
                            if (count > 0) {
                                pluralStringResource(R.plurals.tsz_setup_lists_added, count, count)
                            } else {
                                stringResource(MR.strings.tsz_welcome)
                            },
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.mutedText,
                    )
                }
                SourceSetupHeadline(
                    when (stage) {
                        SourceSetupStage.ADD_LIST -> stringResource(MR.strings.tsz_empty_title)
                        SourceSetupStage.CHOOSE_SOURCES -> androidString(R.string.tsz_setup_pick_title)
                        SourceSetupStage.READY -> androidString(R.string.tsz_setup_browse_title)
                    },
                    when (stage) {
                        SourceSetupStage.ADD_LIST -> androidString(R.string.tsz_setup_home_body)
                        SourceSetupStage.CHOOSE_SOURCES -> androidString(R.string.tsz_setup_pick_body)
                        SourceSetupStage.READY -> null
                    },
                )
            }
        }
        val buttons: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when (stage) {
                    SourceSetupStage.ADD_LIST -> SourceSetupAction(
                        Icons.Outlined.Add,
                        androidString(R.string.tsz_setup_add_list),
                        androidString(R.string.tsz_setup_list_address),
                        primary = true,
                        onClick = addList,
                    )
                    SourceSetupStage.CHOOSE_SOURCES -> SourceSetupAction(
                        Icons.Outlined.Download,
                        androidString(R.string.tsz_setup_choose_sources),
                        androidString(R.string.tsz_setup_from_list),
                        primary = true,
                        onClick = { navigator?.push(TsuzukiAddSourcesScreen(chooseMedia)) },
                    )
                    SourceSetupStage.READY -> SourceSetupAction(
                        Icons.Outlined.Explore,
                        stringResource(MR.strings.tsz_browse_sources),
                        primary = true,
                        onClick = actions.onBrowse,
                    )
                }
                val backup: @Composable (Modifier) -> Unit = { modifier ->
                    SourceSetupAction(
                        Icons.Outlined.Upload,
                        stringResource(MR.strings.pref_restore_backup),
                        androidString(R.string.tsz_setup_backup_formats),
                        modifier = modifier,
                        stacked = true,
                        onClick = actions.onImportBackup,
                    )
                }
                val file: @Composable (Modifier) -> Unit = { modifier ->
                    SourceSetupAction(
                        Icons.Outlined.FolderOpen,
                        androidString(R.string.tsz_setup_open_file),
                        androidString(R.string.tsz_setup_epub_device),
                        modifier = modifier,
                        stacked = true,
                        onClick = actions.onOpenEpub,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    backup(Modifier.weight(1f))
                    file(Modifier.weight(1f))
                }
            }
        }
        if (maxWidth >= 1000.dp) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 80.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) { headline() }
                Box(Modifier.weight(1f)) { buttons() }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                headline()
                buttons()
            }
        }
    }
}

@Composable
internal fun SourceSetupHeadline(title: String, body: String?) {
    val tokens = TsuzukiTheme.tokens
    Text(
        tsuzukiMenuLabel(title),
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.displayMedium.copy(fontSize = 44.sp, lineHeight = 46.sp),
        color = tokens.dotOn,
    )
    if (body != null) {
        Text(tsuzukiMenuLabel(body), style = MaterialTheme.typography.bodyMedium, color = tokens.mutedText)
    }
}

@Composable
internal fun SourceSetupAction(
    icon: ImageVector,
    title: String,
    detail: String? = null,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    stacked: Boolean = false,
    onClick: () -> Unit,
) {
    val tokens = TsuzukiTheme.tokens
    val filled = primary && tokens.style == TsuzukiStyle.COLOUR
    TsuzukiTile(
        modifier = modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick),
        padding = 0.dp,
        cornerRadius = 22.dp,
    ) {
        val content = Modifier.fillMaxWidth().heightIn(min = if (stacked) 80.dp else 48.dp)
            .then(if (filled) Modifier.background(tokens.accent) else Modifier).padding(12.dp)
        val text: @Composable () -> Unit = {
            Text(
                tsuzukiMenuLabel(title),
                style = MaterialTheme.typography.titleSmall,
                color = if (filled) tokens.onAccent else tokens.dotOn,
            )
            detail?.let {
                Text(
                    tsuzukiMenuLabel(it),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (filled) tokens.onAccent else tokens.mutedText,
                )
            }
        }
        if (stacked) {
            Column(content, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, null, tint = tokens.dotOn, modifier = Modifier.size(18.dp))
                Column { text() }
            }
        } else {
            Row(
                content,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (primary) {
                    Box(
                        Modifier.size(36.dp).clip(CircleShape)
                            .background(if (filled) tokens.onAccent else tokens.accent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(icon, null, tint = if (filled) tokens.accent else tokens.onAccent)
                    }
                } else {
                    Icon(icon, null, tint = tokens.dotOn, modifier = Modifier.size(20.dp))
                }
                Column { text() }
            }
        }
    }
}
