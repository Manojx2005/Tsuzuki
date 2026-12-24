package eu.kanade.tachiyomi.tsuzuki.anime.ui

import android.content.Context
import android.content.Intent
import android.widget.Toast
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.tsuzuki.anime.TsuzukiAnime
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.util.UUID

/** Keep extension URLs and headers in memory and pass the private activity a one-use token. */
internal object AnimePlayback {
    sealed interface Request {
        data class Direct(val video: Video) : Request
        data class Episode(
            val id: Long,
            val track: Boolean,
            val forceInternal: Boolean = false,
            val selectedVideo: Video? = null,
        ) : Request
    }

    private const val EXTRA_TOKEN = "anime_playback_token"
    private const val EXTRA_EPISODE = "anime_playback_episode"
    private const val EXTRA_TRACK = "anime_playback_track"
    private const val EXTRA_FORCE_INTERNAL = "anime_playback_force_internal"
    private var pending: Pair<String, Request>? = null

    fun launch(context: Context, video: Video) = launch(context, Request.Direct(video))

    fun launchEpisode(context: Context, id: Long, track: Boolean, selectedVideo: Video? = null) =
        launch(
            context,
            Request.Episode(id, track, forceInternal = selectedVideo != null, selectedVideo = selectedVideo),
        )

    private fun launch(context: Context, request: Request) {
        val launcher = Injekt.get<AnimePlayerLauncher>()
        if (!TsuzukiAnime.enabled || !launcher.launch(context, request)) {
            Toast.makeText(context, launcher.unavailableMessage, Toast.LENGTH_LONG).show()
        }
    }

    fun startActivity(context: Context, request: Request) {
        val intent = Intent(context, AnimePlayerActivity::class.java)
        if (request is Request.Episode) {
            intent.putExtra(EXTRA_EPISODE, request.id)
            intent.putExtra(EXTRA_TRACK, request.track)
            intent.putExtra(EXTRA_FORCE_INTERNAL, request.forceInternal)
        }
        val token = if (request is Request.Direct || (request as? Request.Episode)?.selectedVideo != null) {
            UUID.randomUUID().toString().also {
                pending = it to request
                intent.putExtra(EXTRA_TOKEN, it)
            }
        } else {
            null
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            if (token != null && pending?.first == token) pending = null
            throw e
        }
    }

    fun take(intent: Intent): Request? {
        pending?.takeIf { intent.getStringExtra(EXTRA_TOKEN) == it.first }?.let {
            pending = null
            return it.second
        }
        val episode = intent.getLongExtra(EXTRA_EPISODE, -1)
        if (episode < 0) return null
        return Request.Episode(
            episode,
            intent.getBooleanExtra(EXTRA_TRACK, false),
            intent.getBooleanExtra(EXTRA_FORCE_INTERNAL, false),
        )
    }
}
