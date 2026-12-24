package eu.kanade.tachiyomi.tsuzuki.anime.player

import android.os.SystemClock
import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.tsuzuki.TsuzukiSectionLabel
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.tachiyomi.R
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource as mokoStringResource

/** Every chapter of the video with its start time; a tap jumps there. */
@Composable
internal fun AnimeChaptersDrawer(state: AnimePlayerState, model: AnimePlayerModel, onDismiss: () -> Unit) {
    val current = state.chapters.chapterAt(state.position)
    val list = rememberLazyListState(
        initialFirstVisibleItemIndex = ((current?.let(state.chapters::indexOf) ?: 0) - 1).coerceAtLeast(0),
    )
    AnimePlayerDrawer(title = stringResource(R.string.tsz_anime_player_chapters), onDismiss = onDismiss) {
        if (state.chapters.isEmpty()) AnimePlayerEmptyOptions()
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            state = list,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
            itemsIndexed(state.chapters) { index, chapter ->
                AnimePlayerOption(
                    label = animeChapterLabel(chapter, index),
                    detail = DateUtils.formatElapsedTime(chapter.start.toLong()),
                    selected = chapter == current,
                ) {
                    model.seekTo(chapter.start)
                    onDismiss()
                }
            }
        }
    }
}

@Composable
private fun animeChapterLabel(chapter: AnimeChapter, index: Int): String = chapter.name ?: when (chapter.skip) {
    AniSkipKind.OPENING -> stringResource(R.string.tsz_anime_player_chapter_opening)
    AniSkipKind.ENDING -> stringResource(R.string.tsz_anime_player_chapter_ending)
    AniSkipKind.RECAP -> stringResource(R.string.tsz_anime_player_chapter_recap)
    null -> stringResource(R.string.tsz_anime_player_chapter_number, index + 1)
}

/** Pause after a while, or when the episode ends; the time left stands beside the title. */
@Composable
internal fun AnimeSleepTimerDrawer(state: AnimePlayerState, model: AnimePlayerModel, onDismiss: () -> Unit) {
    fun choose(timer: AnimeSleepTimer?) {
        model.setSleepTimer(timer)
        onDismiss()
    }
    AnimePlayerDrawer(
        title = stringResource(R.string.tsz_anime_player_sleep_timer),
        onDismiss = onDismiss,
        actions = {
            state.sleepSecondsLeft?.let {
                Text(
                    DateUtils.formatElapsedTime(it.toLong()),
                    color = TsuzukiTheme.tokens.mutedText,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        },
    ) {
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            AnimePlayerOption(
                stringResource(R.string.tsz_anime_player_track_off),
                selected = state.sleepTimer == null,
            ) { choose(null) }
            animeSleepMinutes.forEach { minutes ->
                AnimePlayerOption(stringResource(R.string.tsz_anime_player_minutes, minutes)) {
                    choose(animeSleepAfter(minutes, SystemClock.elapsedRealtime()))
                }
            }
            AnimePlayerOption(
                stringResource(R.string.tsz_anime_player_sleep_end),
                selected = state.sleepTimer == AnimeSleepTimer.EndOfEpisode,
            ) { choose(AnimeSleepTimer.EndOfEpisode) }
        }
    }
}

/** "Sleep timer", with what is left of a running one, for the settings menu. */
@Composable
internal fun animeSleepTimerLabel(state: AnimePlayerState): String {
    val title = stringResource(R.string.tsz_anime_player_sleep_timer)
    val left = state.sleepSecondsLeft?.let { DateUtils.formatElapsedTime(it.toLong()) }
        ?: stringResource(R.string.tsz_anime_player_sleep_end).takeIf { state.sleepTimer != null }
    return if (left == null) title else "$title · $left"
}

/** The Video sheet below the decoder: picture size, colour bands, picture adjustments and mpv's statistics. */
@Composable
internal fun AnimeVideoOptions(state: AnimePlayerState, model: AnimePlayerModel) {
    val settings = state.settings
    val filters = settings.filters
    fun setFilters(filters: AnimeVideoFilters) = model.setSettings(settings.copy(filters = filters))

    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        AnimeSheetLabel(R.string.tsz_anime_player_aspect)
        AnimeChipRow(
            AnimeVideoAspect.entries.map { it to stringResource(it.label) },
            settings.aspect,
        ) { model.setSettings(settings.copy(aspect = it)) }

        AnimeSheetLabel(R.string.tsz_anime_player_debanding)
        AnimeChipRow(
            AnimeDebanding.entries.map { it to stringResource(it.label) },
            settings.debanding,
        ) { model.setSettings(settings.copy(debanding = it)) }
        if (settings.debanding == AnimeDebanding.CPU) AnimeSheetNote(R.string.tsz_anime_player_deband_cpu_note)

        AnimeSheetLabel(R.string.tsz_anime_player_filters)
        AnimeFilterStepper(R.string.tsz_anime_player_brightness, filters.brightness) {
            setFilters(filters.copy(brightness = it))
        }
        AnimeFilterStepper(R.string.tsz_anime_player_contrast, filters.contrast) {
            setFilters(filters.copy(contrast = it))
        }
        AnimeFilterStepper(R.string.tsz_anime_player_saturation, filters.saturation) {
            setFilters(filters.copy(saturation = it))
        }
        AnimeFilterStepper(R.string.tsz_anime_player_gamma, filters.gamma) { setFilters(filters.copy(gamma = it)) }
        AnimeFilterStepper(R.string.tsz_anime_player_hue, filters.hue) { setFilters(filters.copy(hue = it)) }
        if (settings.decoder != AnimeDecoder.SOFTWARE) AnimeSheetNote(R.string.tsz_anime_player_filters_warning)
        AnimePlayerOption(
            mokoStringResource(MR.strings.action_reset),
            enabled = filters != AnimeVideoFilters(),
        ) { setFilters(AnimeVideoFilters()) }

        AnimeSheetLabel(R.string.tsz_anime_player_statistics)
        val off = stringResource(R.string.tsz_anime_player_track_off)
        AnimeChipRow(
            (0..ANIME_STATISTICS_PAGES).map { it to if (it == 0) off else it.toString() },
            state.statisticsPage,
            onPick = model::showStatistics,
        )
    }
}

@Composable
private fun AnimeFilterStepper(@StringRes label: Int, value: Int, onChange: (Int) -> Unit) {
    AnimePlayerStepper(
        label = stringResource(label),
        value = value.toString(),
        decrease = { onChange(value - AnimeVideoFilters.STEP) },
        increase = { onChange(value + AnimeVideoFilters.STEP) },
    )
}

@Composable
private fun AnimeSheetLabel(@StringRes title: Int) {
    TsuzukiSectionLabel(
        stringResource(title),
        contentPadding = PaddingValues(top = 14.dp, bottom = 6.dp),
    )
}

@Composable
private fun AnimeSheetNote(@StringRes text: Int) {
    Text(
        tsuzukiMenuLabel(stringResource(text)),
        modifier = Modifier.padding(vertical = 6.dp),
        color = TsuzukiTheme.tokens.mutedText,
        style = MaterialTheme.typography.bodySmall,
    )
}

/** A few short choices side by side, with the chips of the subtitle look. */
@Composable
internal fun <T> AnimeChipRow(entries: List<Pair<T, String>>, selected: T, onPick: (T) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        entries.forEach { (value, label) ->
            AnimeLookChip(label, selected = value == selected, modifier = Modifier.weight(1f)) { onPick(value) }
        }
    }
}

internal val AnimeDecoder.label: Int
    @StringRes get() = when (this) {
        AnimeDecoder.AUTO -> R.string.tsz_anime_player_decoder_auto
        AnimeDecoder.HW -> R.string.tsz_anime_player_decoder_hw
        AnimeDecoder.HW_PLUS -> R.string.tsz_anime_player_decoder_hw_plus
        AnimeDecoder.SOFTWARE -> R.string.tsz_anime_player_decoder_software
    }

internal val AnimeVideoAspect.label: Int
    @StringRes get() = when (this) {
        AnimeVideoAspect.FIT -> R.string.tsz_anime_player_aspect_fit
        AnimeVideoAspect.CROP -> R.string.tsz_anime_player_aspect_crop
        AnimeVideoAspect.STRETCH -> R.string.tsz_anime_player_aspect_stretch
    }

internal val AnimeDebanding.label: Int
    @StringRes get() = when (this) {
        AnimeDebanding.NONE -> R.string.tsz_anime_player_sub_none
        AnimeDebanding.CPU -> R.string.tsz_anime_player_deband_cpu
        AnimeDebanding.GPU -> R.string.tsz_anime_player_deband_gpu
    }

internal val AnimeAudioChannels.label: Int
    @StringRes get() = when (this) {
        AnimeAudioChannels.AUTO_SAFE -> R.string.tsz_anime_player_channels_auto_safe
        AnimeAudioChannels.AUTO -> R.string.tsz_anime_player_channels_auto
        AnimeAudioChannels.MONO -> R.string.tsz_anime_player_channels_mono
        AnimeAudioChannels.STEREO -> R.string.tsz_anime_player_channels_stereo
        AnimeAudioChannels.REVERSE_STEREO -> R.string.tsz_anime_player_channels_reverse_stereo
    }
