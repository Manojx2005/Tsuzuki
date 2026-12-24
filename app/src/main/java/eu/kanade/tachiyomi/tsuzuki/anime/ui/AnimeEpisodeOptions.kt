package eu.kanade.tachiyomi.tsuzuki.anime.ui

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.theme.tsuzuki.TsuzukiAdaptiveSheet
import eu.kanade.presentation.theme.tsuzuki.TsuzukiSectionLabel
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.tsuzukiClickable
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.presentation.tsuzuki.components.errorHeading
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLog
import eu.kanade.tachiyomi.tsuzuki.anime.AnimePlaybackCheckpoint
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeStreamException
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeStreamResolver
import eu.kanade.tachiyomi.tsuzuki.anime.RegisteredAnimeSource
import eu.kanade.tachiyomi.tsuzuki.anime.animeDuplicateEpisodes
import eu.kanade.tachiyomi.tsuzuki.anime.animeMarkDuplicatesSeen
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeVideoChoice
import eu.kanade.tachiyomi.tsuzuki.anime.player.ANIME_HOSTER_TIMEOUT_MS
import eu.kanade.tachiyomi.tsuzuki.anime.player.AnimeExternalChoice
import eu.kanade.tachiyomi.tsuzuki.anime.player.AnimeExternalLaunch
import eu.kanade.tachiyomi.tsuzuki.anime.player.AnimeHosterEntry
import eu.kanade.tachiyomi.tsuzuki.anime.player.AnimeHosterLoader
import eu.kanade.tachiyomi.tsuzuki.anime.player.AnimeHosterState
import eu.kanade.tachiyomi.tsuzuki.anime.player.AnimePlayerPreferences
import eu.kanade.tachiyomi.tsuzuki.anime.player.animeExternalLaunch
import eu.kanade.tachiyomi.tsuzuki.anime.player.animePlaybackOrder
import eu.kanade.tachiyomi.tsuzuki.anime.player.animeResolution
import eu.kanade.tachiyomi.tsuzuki.anime.player.parseAnimeExternalResult
import eu.kanade.tachiyomi.tsuzuki.anime.player.toIntent
import eu.kanade.tachiyomi.tsuzuki.anime.toSourceEpisode
import eu.kanade.tachiyomi.tsuzuki.anime.track.AnimeTrackProgressJob
import eu.kanade.tachiyomi.tsuzuki.error.errorCopyForUi
import eu.kanade.tachiyomi.tsuzuki.widget.refreshWatchingWidget
import eu.kanade.tachiyomi.util.system.copyToClipboard
import eu.kanade.tachiyomi.util.system.toShareIntent
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.RadioItem
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import tachiyomi.presentation.core.i18n.stringResource as mokoStringResource

// Adapted from Aniyomi (Apache-2.0):
// app/src/main/java/eu/kanade/presentation/entries/anime/EpisodeOptionsDialogScreen.kt
/**
 * One episode's options: its servers and videos, then what to do with the picked one. The video the player would
 * choose is picked to begin with. [onDownload] is null when the episode is already saved or waiting.
 */
@Composable
internal fun AnimeEpisodeOptionsSheet(
    entry: RegisteredAnimeSource,
    episode: Episode,
    onDismiss: () -> Unit,
    onPlay: (Video) -> Unit,
    onPlayExternally: (Video) -> Unit,
    onDownload: ((AnimeVideoChoice) -> Unit)?,
) {
    val tokens = TsuzukiTheme.tokens
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val quality = remember { AnimePlayerPreferences(Injekt.get<PreferenceStore>()).quality.get() }
    var loader by remember { mutableStateOf<AnimeHosterLoader?>(null) }
    var failure by remember { mutableStateOf<Throwable?>(null) }
    var finished by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf<Video?>(null) }
    var resolving by remember { mutableStateOf(false) }
    val servers by remember(loader) {
        loader?.states ?: flowOf(emptyList<AnimeHosterEntry>())
    }.collectAsState(emptyList())
    val best = remember(servers, quality) {
        animePlaybackOrder(servers.flatMap { it.videos() }, quality).firstOrNull()
    }
    val chosen = picked ?: best

    LaunchedEffect(entry, episode.id, attempt) {
        loader = null
        failure = null
        finished = false
        picked = null
        try {
            withContext(Dispatchers.IO) {
                val hosters = withTimeoutOrNull(ANIME_HOSTER_TIMEOUT_MS) {
                    AnimeStreamResolver.hosters(entry.source, entry.libVersion, episode.toSourceEpisode())
                } ?: throw AnimeStreamException("The source did not respond within 20 s")
                val loading = AnimeHosterLoader(hosters, { AnimeStreamResolver.hosterVideos(entry.source, it) })
                loader = loading
                loading.loadAll()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AnimeLog.w("Could not load the servers of episode ${episode.id}", e)
            failure = e
        }
        finished = true
    }

    // Asks the source for the picked video's address first.
    fun withAddress(video: Video, action: (Video) -> Unit) {
        if (resolving) return
        resolving = true
        scope.launch {
            try {
                val resolved = withContext(Dispatchers.IO) {
                    val address = withTimeoutOrNull(ANIME_HOSTER_TIMEOUT_MS) {
                        AnimeStreamResolver.resolve(entry.source, entry.libVersion, video)
                    } ?: throw AnimeStreamException("The source did not resolve the stream within 20 s")
                    AnimeStreamResolver.withSourceHeaders(entry.source, address)
                }
                // Some sources serve the video from this device while Tsuzuki plays it; no other app can open that.
                if (resolved.usesHttpServer()) {
                    context.toast(context.getString(R.string.tsz_anime_more_only_here))
                } else {
                    action(resolved)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AnimeLog.w("Could not resolve the picked video of episode ${episode.id}", e)
                context.toast(context.errorHeading(errorCopyForUi(e)))
            } finally {
                resolving = false
            }
        }
    }

    fun withLink(video: Video, action: (String) -> Unit) = withAddress(video) { resolved ->
        val link = resolved.videoUrl.takeIf { it.toHttpUrlOrNull() != null }
        if (link == null) context.toast(context.getString(R.string.tsz_anime_more_only_here)) else action(link)
    }

    TsuzukiAdaptiveSheet(onDismissRequest = onDismiss) { close ->
        Column(Modifier.fillMaxWidth().heightIn(max = 680.dp).padding(vertical = 16.dp)) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                Text(
                    text = tsuzukiMenuLabel(episode.name),
                    modifier = Modifier.padding(horizontal = 24.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.dotOn,
                )
                episode.summary?.takeIf(String::isNotBlank)?.let { summary ->
                    Text(
                        text = summary,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.mutedText,
                    )
                }
                val retry = { attempt++ }
                when {
                    failure != null -> AnimeServerNote(
                        text = context.errorHeading(errorCopyForUi(checkNotNull(failure))),
                        action = mokoStringResource(MR.strings.action_retry),
                        onClick = { retry() },
                    )
                    servers.isEmpty() && finished -> AnimeServerNote(
                        text = stringResource(R.string.tsz_anime_more_no_videos),
                        action = mokoStringResource(MR.strings.action_retry),
                        onClick = { retry() },
                    )
                    servers.isEmpty() -> AnimeServerNote(stringResource(R.string.tsz_anime_player_server_loading))
                    else -> servers.forEachIndexed { index, server ->
                        AnimeServerVideos(
                            server = server,
                            chosen = chosen,
                            onPick = { picked = it },
                            onLoad = {
                                scope.launch { withContext(Dispatchers.IO) { loader?.loadHoster(index) } }
                            },
                        )
                    }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = tokens.track)
            val enabled = chosen != null && !resolving
            AnimeEpisodeOption(Icons.Outlined.PlayArrow, stringResource(R.string.tsz_anime_more_play_here), enabled) {
                chosen?.let { video ->
                    close {
                        onPlay(video)
                        onDismiss()
                    }
                }
            }
            AnimeEpisodeOption(
                Icons.AutoMirrored.Outlined.OpenInNew,
                stringResource(R.string.tsz_anime_more_play_other),
                enabled,
            ) {
                chosen?.let { video ->
                    withAddress(video) { resolved ->
                        close {
                            onPlayExternally(resolved)
                            onDismiss()
                        }
                    }
                }
            }
            if (onDownload != null) {
                AnimeEpisodeOption(Icons.Outlined.Download, mokoStringResource(MR.strings.manga_download), enabled) {
                    chosen?.let { video ->
                        val server = servers.firstOrNull { server -> server.videos().any { it === video } }
                        val choice = AnimeVideoChoice(server?.hoster?.hosterName.orEmpty(), video.videoTitle)
                        close {
                            onDownload(choice)
                            onDismiss()
                        }
                    }
                }
            }
            AnimeEpisodeOption(Icons.Outlined.ContentCopy, mokoStringResource(MR.strings.action_copy_link), enabled) {
                chosen?.let { video -> withLink(video) { context.copyToClipboard(episode.name, it) } }
            }
            AnimeEpisodeOption(Icons.Outlined.Share, mokoStringResource(MR.strings.action_share), enabled) {
                chosen?.let { video ->
                    withLink(video) { context.startActivity(it.toUri().toShareIntent(context, type = "text/plain")) }
                }
            }
        }
    }
}

private fun AnimeHosterEntry.videos(): List<Video> = (state as? AnimeHosterState.Ready)?.videos.orEmpty()

@Composable
private fun AnimeServerVideos(
    server: AnimeHosterEntry,
    chosen: Video?,
    onPick: (Video) -> Unit,
    onLoad: () -> Unit,
) {
    if (!server.isPlainList) TsuzukiSectionLabel(server.hoster.hosterName)
    when (val state = server.state) {
        AnimeHosterState.Idle -> AnimeServerNote(
            text = stringResource(R.string.tsz_anime_player_server_load),
            onClick = onLoad,
        )
        AnimeHosterState.Loading -> AnimeServerNote(stringResource(R.string.tsz_anime_player_server_loading))
        is AnimeHosterState.Error -> AnimeServerNote(
            text = stringResource(R.string.tsz_anime_player_server_failed),
            onClick = onLoad,
        )
        is AnimeHosterState.Ready -> if (state.videos.isEmpty()) {
            AnimeServerNote(stringResource(R.string.tsz_anime_more_no_videos))
        } else {
            state.videos.forEachIndexed { index, video ->
                val label = video.videoTitle.ifBlank {
                    video.animeResolution?.let { stringResource(R.string.tsz_anime_player_quality_value, it) }
                        ?: "${index + 1}"
                }
                RadioItem(label = label, selected = video === chosen) { onPick(video) }
            }
        }
    }
}

@Composable
private fun AnimeServerNote(text: String, action: String? = null, onClick: (() -> Unit)? = null) {
    val tokens = TsuzukiTheme.tokens
    Row(
        Modifier.fillMaxWidth()
            .then(onClick?.let { Modifier.tsuzukiClickable(role = Role.Button, onClick = it) } ?: Modifier)
            .heightIn(min = 48.dp)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = tsuzukiMenuLabel(text),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.mutedText,
        )
        if (action != null) {
            Text(tsuzukiMenuLabel(action), style = MaterialTheme.typography.labelLarge, color = tokens.accent)
        }
    }
}

@Composable
private fun AnimeEpisodeOption(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val tokens = TsuzukiTheme.tokens
    val color = if (enabled) tokens.dotOn else tokens.mutedText
    Row(
        Modifier.fillMaxWidth()
            .tsuzukiClickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Text(tsuzukiMenuLabel(label), style = MaterialTheme.typography.bodyLarge, color = color)
    }
}

/**
 * Plays one resolved video of an episode in another app and saves the position that app reports, as the player's
 * "Play with" setting does. The app from that setting opens; without one Android asks.
 */
@Composable
internal fun rememberAnimeExternalPlayback(library: AnimeLibraryStore): (String, Episode, Video) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Kept across recreation: the other app can stay in front long enough for Android to drop this screen.
    var episodeId by rememberSaveable { mutableLongStateOf(NO_EPISODE) }
    var startSeconds by rememberSaveable { mutableLongStateOf(0L) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val id = episodeId
        episodeId = NO_EPISODE
        @Suppress("DEPRECATION")
        val played = result.data?.extras?.let { extras -> parseAnimeExternalResult { extras.get(it) } }
        if (id == NO_EPISODE || played == null || Injekt.get<BasePreferences>().incognitoMode.get()) {
            return@rememberLauncherForActivityResult
        }
        val watched = (played.position - startSeconds).coerceIn(0.0, played.duration).toLong()
        scope.launch {
            try {
                withContext(Dispatchers.IO + NonCancellable) {
                    val store = Injekt.get<PreferenceStore>()
                    val seenAt = AnimePlayerPreferences(store).get().watchedPercent / 100.0
                    val checkpoint = AnimePlaybackCheckpoint(played.position, played.duration, watched, seenAt)
                    library.saveProgress(id, checkpoint)?.let { seen ->
                        AnimeTrackProgressJob.enqueue(context, seen)
                        if (animeMarkDuplicatesSeen(store).get()) {
                            val duplicates = animeDuplicateEpisodes(library.getEpisodes(seen.animeId), seen)
                            if (duplicates.isNotEmpty()) library.setEpisodesSeen(duplicates, true)
                        }
                    }
                    refreshWatchingWidget(context)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AnimeLog.w("Could not save the position from the other player", e)
            }
        }
    }
    return { showTitle, episode, video ->
        val preferences = AnimePlayerPreferences(Injekt.get<PreferenceStore>())
        val stored = AnimeExternalChoice.from(preferences.externalPlayer.get())
        val start = if (episode.seen) 0L else episode.lastSecondSeen
        val launch = animeExternalLaunch(
            choice = if (stored is AnimeExternalChoice.App) stored else AnimeExternalChoice.Ask,
            url = video.videoUrl,
            title = "$showTitle — ${episode.name}",
            positionSeconds = start.toDouble(),
            headers = video.headers?.toMap().orEmpty(),
            subtitles = video.subtitleTracks.map { AnimeExternalLaunch.Subtitle(it.url, it.lang) },
        )
        if (launch == null) {
            context.toast(context.getString(R.string.tsz_anime_more_only_here))
        } else {
            episodeId = episode.id
            startSeconds = start
            try {
                launcher.launch(launch.toIntent(context))
            } catch (e: ActivityNotFoundException) {
                AnimeLog.w("No app opens the video", e)
                episodeId = NO_EPISODE
                context.toast(context.getString(R.string.tsz_anime_more_no_app))
            }
        }
    }
}

private const val NO_EPISODE = -1L
