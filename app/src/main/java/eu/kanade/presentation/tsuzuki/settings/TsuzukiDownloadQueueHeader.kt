package eu.kanade.presentation.tsuzuki.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.tsuzuki.TsuzukiPill
import eu.kanade.presentation.theme.tsuzuki.TsuzukiPillRow
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTile
import eu.kanade.presentation.theme.tsuzuki.case
import eu.kanade.tachiyomi.tsuzuki.anime.download.AnimeDownloads
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * Download queue header in the Tsuzuki themes (board 07-system "Downloads"), the same on every tab: a Queued tile with
 * everything still waiting, the Wi-Fi only switch, then the tabs as pills with their counts. [animeDownloads] is set
 * on the Anime tab, whose Wi-Fi setting is its own. Left out (not measured): storage size, download speed.
 */
@Composable
internal fun TsuzukiDownloadQueueHeader(
    labels: List<String>,
    counts: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
    queued: Int,
    animeDownloads: AnimeDownloads?,
) {
    val t = TsuzukiTheme.tokens
    val bookPreference = remember { Injekt.get<DownloadPreferences>().downloadOnlyOverWifi }
    val bookWifiOnly by bookPreference.collectAsState()
    val wifiOnly = animeDownloads?.state?.collectAsState()?.value?.wifiOnly ?: bookWifiOnly
    Column {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TsuzukiTile(padding = 14.dp) {
                Text(
                    t.case(stringResource(MR.strings.tsz_downloads_queued)),
                    style = MaterialTheme.typography.labelMedium,
                    color = t.mutedText,
                )
                Text("$queued", style = MaterialTheme.typography.displaySmall, color = t.dotOn)
            }
            TsuzukiPill(
                text = stringResource(MR.strings.tsz_download_wifi),
                selected = wifiOnly,
                onClick = {
                    if (animeDownloads != null) animeDownloads.setWifiOnly(!wifiOnly) else bookPreference.set(!wifiOnly)
                },
                role = Role.Switch,
            )
        }
        TsuzukiPillRow(
            labels = labels,
            selected = selected,
            onClick = onSelect,
            counts = counts,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
