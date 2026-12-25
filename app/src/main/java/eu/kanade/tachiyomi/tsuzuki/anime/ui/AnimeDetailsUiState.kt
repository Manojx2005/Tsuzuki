package eu.kanade.tachiyomi.tsuzuki.anime.ui

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import tachiyomi.domain.items.episode.model.Episode

internal class AnimeDetailsUiState(
    selection: MutableState<LongArray>,
    saving: MutableState<Boolean>,
    showFilter: MutableState<Boolean>,
    optionsFor: MutableState<Episode?>,
) {
    var selection by selection
    var saving by saving
    var showFilter by showFilter
    var optionsFor by optionsFor
}
