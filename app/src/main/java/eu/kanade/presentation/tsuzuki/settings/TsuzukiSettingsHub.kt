package eu.kanade.presentation.tsuzuki.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.navigator.LocalNavigator
import eu.kanade.presentation.more.settings.LocalPreferenceHighlighted
import eu.kanade.presentation.more.settings.LocalPreferenceMinHeight
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.PreferenceItem
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.presentation.more.settings.widget.highlightBackground
import eu.kanade.presentation.theme.tsuzuki.TsuzukiSectionLabel
import eu.kanade.presentation.theme.tsuzuki.TsuzukiSegments
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.tileFill
import eu.kanade.presentation.tsuzuki.browse.tsuzukiGroupedTile
import eu.kanade.presentation.util.LocalBackPress
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.components.BaseSliderItem
import tachiyomi.presentation.core.components.StepperItem
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Duration.Companion.seconds

/** What a merged settings page is about; its tabs, and part of the route a search result opens. */
internal enum class SettingsMedia { NOVELS, MANGA, ANIME }

@Composable
internal fun SettingsMedia.label(): String = when (this) {
    SettingsMedia.NOVELS -> stringResource(TDMR.strings.label_novels)
    SettingsMedia.MANGA -> stringResource(TDMR.strings.label_manga)
    SettingsMedia.ANIME -> stringResource(MR.strings.tsz_anime_media)
}

/**
 * One tab of a merged page. [resetOwner] is the page whose options "Reset" puts back: only the ones that belong to
 * this tab, never the ones it shares with another.
 */
internal class SettingsHubPage(
    val settings: ArrangedSettings,
    val advancedHint: String,
    val resetOwner: SearchableSettings?,
)

/**
 * Reader and Downloads (board easier-2026-12 "SettingsReader", "SettingsDownloads"): one page per subject with
 * Novels / Manga / Anime at the top, the common options first and the rest under "Advanced options" in place.
 */
@Composable
internal fun TsuzukiSettingsHub(
    title: String,
    tabs: List<SettingsMedia>,
    initialTab: SettingsMedia,
    page: @Composable (SettingsMedia) -> SettingsHubPage,
) {
    val navigator = LocalNavigator.current
    val back = LocalBackPress.current?.let { { it() } }
        ?: navigator?.takeIf { it.canPop }?.let {
            {
                it.pop()
                Unit
            }
        }
    val highlight = remember { SearchableSettings.highlightKey }
    var selected by rememberSaveable { mutableStateOf(initialTab) }
    val tab = selected.takeIf { it in tabs } ?: tabs.first()

    Column(
        Modifier.fillMaxSize().then(tsuzukiSettingsBackground()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        key(tab) {
            val content = page(tab)
            TsuzukiSettingsTitle(
                title = title,
                onBack = back,
                modifier = Modifier.widthIn(max = SETTINGS_WIDTH),
                end = content.resetOwner?.let { owner -> { ResetButton(owner, "$title · ${tab.label()}") } },
            )
            if (tabs.size > 1) {
                TsuzukiSegments(
                    labels = tabs.map { it.label() },
                    selected = tabs.indexOf(tab),
                    onClick = { selected = tabs[it] },
                    modifier = Modifier.widthIn(max = SETTINGS_WIDTH).padding(horizontal = 12.dp),
                )
            }
            SettingsHubList(content, highlight.takeIf { tab == initialTab }, Modifier.weight(1f))
        }
    }
}

internal val SETTINGS_WIDTH = 640.dp

@Composable
private fun SettingsHubList(page: SettingsHubPage, highlight: String?, modifier: Modifier) {
    val state = rememberLazyListState()
    var expanded by rememberSaveable { mutableStateOf(page.settings.isAdvanced(highlight)) }
    val rows = settingsRows(page.settings, expanded)
    if (highlight != null) {
        LaunchedEffect(Unit) {
            val index = rows.indexOfTitle(highlight)
            if (index >= 0) {
                delay(0.5.seconds)
                state.animateScrollToItem(index)
            }
            SearchableSettings.highlightKey = null
        }
    }
    CompositionLocalProvider(
        LocalPreferenceMinHeight provides 48.dp,
        LocalCompactPreferences provides true,
    ) {
        LazyColumn(
            modifier = modifier.widthIn(max = SETTINGS_WIDTH).fillMaxWidth(),
            state = state,
            contentPadding = PaddingValues(
                bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp,
            ),
        ) {
            items(rows) { row ->
                when (row) {
                    is SettingsRow.Heading -> TsuzukiSectionLabel(
                        text = row.title,
                        modifier = Modifier.fillMaxWidth().highlightBackground(row.title == highlight),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 6.dp),
                    )
                    is SettingsRow.Option -> Box(tsuzukiGroupedTile(row.first, row.last)) {
                        PreferenceItem(item = row.item, highlightKey = highlight)
                    }
                    SettingsRow.AdvancedToggle -> AdvancedOptionsRow(page.advancedHint, expanded) {
                        expanded = !expanded
                    }
                }
            }
        }
    }
}

/** Opens the rarely used options in place; [hint] names a few of them. */
@Composable
private fun AdvancedOptionsRow(hint: String, expanded: Boolean, onClick: () -> Unit) {
    val t = TsuzukiTheme.tokens
    val shape = RoundedCornerShape(24.dp)
    val state = stringResource(if (expanded) MR.strings.tsz_set_open else MR.strings.tsz_set_closed)
    Row(
        Modifier
            .padding(start = 12.dp, end = 12.dp, top = 8.dp)
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(shape)
            .then(tileFill(t, shape))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { stateDescription = state }
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            val name = stringResource(MR.strings.tsz_q9_advanced_options)
            Text(
                tsuzukiCase(name) ?: name,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold),
                color = Color.White,
            )
            Text(
                tsuzukiCase(hint) ?: hint,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = t.mutedText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
            contentDescription = null,
            tint = t.accent,
        )
    }
}

/** Puts [owner]'s options back to their defaults after asking; [what] says which ones. */
@Composable
private fun ResetButton(owner: SearchableSettings, what: String) {
    var asking by remember { mutableStateOf(false) }
    val preferences = owner.getPreferences()
    val more = owner.getAdditionalResetPreferences()
    IconButton(onClick = { asking = true }) {
        Icon(
            Icons.Outlined.RestartAlt,
            contentDescription = stringResource(MR.strings.action_reset),
            tint = Color.White,
        )
    }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(what) },
            text = { Text(stringResource(MR.strings.tsz_set_reset_message)) },
            confirmButton = {
                TextButton(onClick = {
                    SearchableSettings.resetPreferencesToDefaults(preferences)
                    more.forEach { it.delete() }
                    asking = false
                }) { Text(stringResource(MR.strings.action_reset)) }
            },
            dismissButton = {
                TextButton(onClick = { asking = false }) { Text(stringResource(MR.strings.action_cancel)) }
            },
        )
    }
}

/** A slider as a row with its value; the slider, or the minus and plus buttons, open in a dialog and work live. */
@Composable
internal fun TsuzukiSliderPreferenceRow(item: Preference.PreferenceItem.SliderPreference) {
    var open by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val value = item.valueString.takeUnless { it.isNullOrEmpty() } ?: item.value.toString()
    TsuzukiValuePreferenceRow(item.title, value, icon = null) { open = true }
    if (open) {
        ValueDialog(item.title, onDismiss = { open = false }) {
            val stepper = item.stepper
            if (stepper != null) {
                StepperItem(
                    label = "",
                    value = item.value,
                    onChange = { scope.launch { item.onValueChanged(it) } },
                    valueRange = item.valueRange.first..item.valueRange.last,
                    defaultValue = stepper.default,
                    displayValue = value,
                    decimalInput = stepper.tenths,
                    inputTitle = item.title,
                )
                return@ValueDialog
            }
            BaseSliderItem(
                value = item.value,
                valueRange = item.valueRange,
                steps = item.steps,
                title = "",
                subtitle = item.subtitle,
                valueString = value,
                onChange = { scope.launch { item.onValueChanged(it) } },
            )
        }
    }
}

@Composable
internal fun ValueDialog(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            // The dialog's own rows keep their normal size, and nothing in it is a search result.
            CompositionLocalProvider(
                LocalCompactPreferences provides false,
                LocalPreferenceHighlighted provides false,
                content = content,
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(MR.strings.action_close)) }
        },
    )
}
