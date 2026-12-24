package eu.kanade.presentation.tsuzuki.novel

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.tsuzuki.settings.tsuzukiCase
import eu.kanade.tachiyomi.tsuzuki.reader.VOLUME_KEY_SCROLL_RANGE
import eu.kanade.tachiyomi.tsuzuki.reader.volumeKeyScrollApplies
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.BaseSliderItem
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** Settings › Reader: how far the volume keys scroll. Not shown (or found) where [volumeKeyScrollApplies] is false. */
@Composable
internal fun volumeKeyScrollPreference(preferences: ReaderPreferences): Preference.PreferenceItem.SliderPreference {
    val amount by preferences.novelVolumeKeysScrollAmount.collectAsState()
    return Preference.PreferenceItem.SliderPreference(
        value = amount,
        valueRange = VOLUME_KEY_SCROLL_RANGE,
        title = stringResource(MR.strings.tsz_rs_volume_keys_distance),
        valueString = amountLabel(amount),
        enabled = applies(preferences),
        onValueChanged = { preferences.novelVolumeKeysScrollAmount.set(it) },
    )
}

/** The same row for the settings opened from the reader. */
@Composable
internal fun VolumeKeyScrollSlider(
    preferences: ReaderPreferences,
    modifier: Modifier = Modifier.padding(
        horizontal = SettingsItemsPaddings.Horizontal,
        vertical = SettingsItemsPaddings.Vertical,
    ),
    titleStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    pillColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    if (!applies(preferences)) return
    val amount by preferences.novelVolumeKeysScrollAmount.collectAsState()
    BaseSliderItem(
        value = amount,
        valueRange = VOLUME_KEY_SCROLL_RANGE,
        title = tsuzukiCase(stringResource(MR.strings.tsz_rs_volume_keys_distance)).orEmpty(),
        valueString = amountLabel(amount),
        onChange = { preferences.novelVolumeKeysScrollAmount.set(it) },
        modifier = modifier,
        titleStyle = titleStyle,
        pillColor = pillColor,
    )
}

@Composable
private fun applies(preferences: ReaderPreferences): Boolean {
    val volumeKeys by preferences.novelVolumeKeysScroll.collectAsState()
    val renderingMode by preferences.novelRenderingMode.collectAsState()
    val paged by preferences.novelPagedMode.collectAsState()
    return volumeKeyScrollApplies(volumeKeys, renderingMode, paged)
}

@Composable
private fun amountLabel(amount: Int): String =
    if (amount <= 0) stringResource(MR.strings.label_default) else "${amount * 10}%"
