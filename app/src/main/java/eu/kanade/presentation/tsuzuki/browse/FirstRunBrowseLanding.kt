package eu.kanade.presentation.tsuzuki.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.presentation.more.settings.screen.browse.ExtensionStoresScreen
import eu.kanade.presentation.theme.tsuzuki.TsuzukiSegments
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.tsuzukiBackground
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.tsuzuki.anime.local.LocalAnimeSource
import eu.kanade.tachiyomi.ui.browse.extension.NovelExtensionReposScreen
import eu.kanade.tachiyomi.ui.browse.source.browse.BrowseSourceScreen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchScreen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.NovelGlobalSearchScreen
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.source.local.LocalNovelSource
import tachiyomi.source.local.LocalSource
import androidx.compose.ui.res.stringResource as androidString

@Composable
internal fun FirstRunBrowseLanding(
    media: BrowseMedia,
    allMedia: List<BrowseMedia>,
    stage: SourceSetupStage,
    showLocalAnime: Boolean,
    onMedia: (BrowseMedia) -> Unit,
) {
    val navigator = LocalNavigator.currentOrThrow
    val context = LocalContext.current
    val tokens = TsuzukiTheme.tokens
    val addList = rememberAddSourceList()
    var query by rememberSaveable(media) { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().tsuzukiBackground(tokens).statusBarsPadding().padding(horizontal = 12.dp)) {
        if (query != null) {
            SearchToolbar(query, { query = it })
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TsuzukiSegments(
                    allMedia.map {
                        it.setupLabel()
                    },
                    allMedia.indexOf(media),
                    { onMedia(allMedia[it]) },
                    Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        if (stage == SourceSetupStage.CHOOSE_SOURCES) {
                            query = ""
                        } else {
                            navigator.push(
                                if (media ==
                                    BrowseMedia.NOVELS
                                ) {
                                    NovelGlobalSearchScreen()
                                } else {
                                    GlobalSearchScreen()
                                },
                            )
                        }
                    },
                ) {
                    Icon(Icons.Outlined.Search, stringResource(MR.strings.action_search))
                }
                IconButton(
                    onClick = {
                        navigator.push(
                            when (media) {
                                BrowseMedia.NOVELS -> NovelExtensionReposScreen()
                                BrowseMedia.MANGA -> ExtensionStoresScreen()
                                BrowseMedia.ANIME -> AnimeExtensionReposScreen
                            },
                        )
                    },
                ) {
                    Icon(Icons.Outlined.Settings, stringResource(MR.strings.extensionStores))
                }
            }
        }
        if (stage == SourceSetupStage.CHOOSE_SOURCES) {
            Text(
                tsuzukiMenuLabel(androidString(R.string.tsz_setup_pick_sources)),
                modifier = Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.headlineSmall,
                color = tokens.dotOn,
            )
            AddSourceCatalogue(media, query.orEmpty())
        } else {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SourceSetupHeadline(
                    androidString(
                        if (media ==
                            BrowseMedia.ANIME
                        ) {
                            R.string.tsz_setup_watch_title
                        } else {
                            R.string.tsz_setup_browse_title
                        },
                    ),
                    androidString(R.string.tsz_setup_browse_body),
                )
                SourceSetupAction(
                    Icons.Outlined.Add,
                    androidString(R.string.tsz_setup_add_list),
                    androidString(R.string.tsz_setup_list_address),
                    primary = true,
                    onClick = addList,
                )
                if (media != BrowseMedia.ANIME || showLocalAnime) {
                    SourceSetupAction(Icons.Outlined.FolderOpen, androidString(R.string.tsz_setup_on_device)) {
                        when (media) {
                            BrowseMedia.NOVELS -> navigator.push(BrowseSourceScreen(LocalNovelSource.ID, null))
                            BrowseMedia.MANGA -> navigator.push(BrowseSourceScreen(LocalSource.ID, null))
                            BrowseMedia.ANIME -> openAnimeCatalogue(context, LocalAnimeSource.LOCAL_ANIME_SOURCE_ID)
                        }
                    }
                }
            }
        }
    }
}
