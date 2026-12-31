package eu.kanade.presentation.tsuzuki.manga

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.theme.tsuzuki.TsuzukiStyle
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.tsuzuki.settings.tsuzukiCase
import eu.kanade.tachiyomi.tsuzuki.reader.AUTO_SCROLL_SECONDS
import eu.kanade.tachiyomi.tsuzuki.reader.changedAutoScrollSeconds
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** Slower, the time for a screen, start and faster, above the other buttons of the manga reader's menu. */
@Composable
internal fun MangaAutoScrollControls(preferences: ReaderPreferences, onStart: (seconds: Int) -> Unit) {
    val isShown by preferences.autoScroll.collectAsState()
    if (!isShown) return
    val seconds by preferences.autoScrollSeconds.collectAsState()
    val tokens = TsuzukiTheme.tokens
    val themed = tokens.style != TsuzukiStyle.NONE
    val colors = if (themed) {
        IconButtonDefaults.filledIconButtonColors(
            containerColor = tokens.tile,
            contentColor = MaterialTheme.colorScheme.onSurface,
        )
    } else {
        IconButtonDefaults.filledTonalIconButtonColors()
    }
    val surface = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
    fun change(faster: Boolean) = preferences.autoScrollSeconds.set(changedAutoScrollSeconds(seconds, faster))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (themed) Modifier else Modifier.background(surface))
            .pointerInput(Unit) {}
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledIconButton(
            onClick = { change(faster = false) },
            enabled = seconds < AUTO_SCROLL_SECONDS.last,
            colors = colors,
        ) {
            Icon(Icons.Outlined.Remove, stringResource(MR.strings.tsz_auto_scroll_slower))
        }
        Text(
            text = tsuzukiCase(autoScrollSpeedText(seconds)).orEmpty(),
            modifier = Modifier
                .weight(1f)
                .semantics { liveRegion = LiveRegionMode.Polite },
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelMedium,
        )
        FilledIconButton(
            onClick = { onStart(seconds) },
            colors = if (themed) {
                IconButtonDefaults.filledIconButtonColors(
                    containerColor = tokens.accent,
                    contentColor = tokens.onAccent,
                )
            } else {
                IconButtonDefaults.filledIconButtonColors()
            },
        ) {
            Icon(Icons.Outlined.PlayArrow, stringResource(MR.strings.tsz_auto_scroll_start))
        }
        FilledIconButton(
            onClick = { change(faster = true) },
            enabled = seconds > AUTO_SCROLL_SECONDS.first,
            colors = colors,
        ) {
            Icon(Icons.Outlined.Add, stringResource(MR.strings.tsz_auto_scroll_faster))
        }
    }
}

/** The two rows in the reader's own settings sheet. */
@Composable
internal fun MangaAutoScrollSettings(preferences: ReaderPreferences) {
    MangaReaderSettingToggle(stringResource(MR.strings.tsz_auto_scroll_controls), preferences.autoScroll)
    val isShown by preferences.autoScroll.collectAsState()
    if (!isShown) return
    val seconds by preferences.autoScrollSeconds.collectAsState()
    MangaReaderSettingSlider(
        value = seconds,
        valueRange = AUTO_SCROLL_SECONDS,
        label = stringResource(MR.strings.tsz_auto_scroll_speed),
        valueString = autoScrollSpeedText(seconds),
        onChange = preferences.autoScrollSeconds::set,
    )
}

/** The same two in Settings › Reader › Manga. */
@Composable
internal fun mangaAutoScrollPreferences(
    preferences: ReaderPreferences,
): List<Preference.PreferenceItem<out Any, out Any>> {
    val isShown by preferences.autoScroll.collectAsState()
    val seconds by preferences.autoScrollSeconds.collectAsState()
    return listOf(
        Preference.PreferenceItem.SwitchPreference(
            preference = preferences.autoScroll,
            title = stringResource(MR.strings.tsz_auto_scroll_controls),
            subtitle = stringResource(MR.strings.tsz_auto_scroll_controls_summary),
        ),
        Preference.PreferenceItem.SliderPreference(
            value = seconds,
            valueRange = AUTO_SCROLL_SECONDS,
            title = stringResource(MR.strings.tsz_auto_scroll_speed),
            valueString = autoScrollSpeedText(seconds),
            onValueChanged = { preferences.autoScrollSeconds.set(it) },
            enabled = isShown,
        ),
    )
}

@Composable
private fun autoScrollSpeedText(seconds: Int): String =
    pluralStringResource(MR.plurals.tsz_auto_scroll_seconds, seconds, seconds)
