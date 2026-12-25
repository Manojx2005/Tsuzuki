package eu.kanade.presentation.tsuzuki.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTile
import eu.kanade.presentation.theme.tsuzuki.case
import eu.kanade.tachiyomi.data.backup.BackupFileValidator
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import java.text.NumberFormat

@Composable
internal fun TsuzukiRestorePreview(contents: BackupFileValidator.Contents) {
    val tokens = TsuzukiTheme.tokens
    val format = NumberFormat.getIntegerInstance(LocalConfiguration.current.locales[0])
    val heading = stringResource(MR.strings.tsz_backup_contents)
    val counts = listOf(
        contents.books.toLong() to stringResource(MR.strings.tsz_backup_books),
        contents.shelves.toLong() to stringResource(MR.strings.tsz_backup_shelves),
        contents.historyEntries to stringResource(MR.strings.tsz_backup_history_entries),
    )
    // AP-20: anime stored in the backup, also for an anime-only backup.
    val anime = contents.anime
    val animeCounts = if (anime.entries == 0 && anime.shelves == 0 && anime.historyEntries == 0L) {
        emptyList()
    } else {
        listOf(
            anime.entries.toLong() to stringResource(MR.strings.tsz_anime_media),
            anime.shelves.toLong() to stringResource(MR.strings.tsz_anime_shelves),
            anime.historyEntries to stringResource(MR.strings.tsz_backup_history_entries),
        )
    }
    TsuzukiTile(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), padding = 16.dp) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(
                text = tokens.case(heading),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = tokens.dotOn,
                modifier = Modifier.weight(1f),
            )
            // AY8 (board remaining-2026-11/AniyomiRestore): the file was made by Aniyomi.
            if (contents.fromAniyomi) {
                Text(
                    text = "ANIYOMI",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = tokens.accent,
                    modifier = Modifier
                        .border(1.dp, tokens.accent, androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        listOf(counts, animeCounts).filter { it.isNotEmpty() }.forEach { row ->
            CountRow(row, format)
        }
        if (contents.damaged > 0) {
            Text(
                text = stringResource(MR.strings.tsz_backup_damaged, format.format(contents.damaged)),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.accent,
            )
        }
    }
}

@Composable
private fun CountRow(counts: List<Pair<Long, String>>, format: NumberFormat) {
    val tokens = TsuzukiTheme.tokens
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        counts.forEach { (count, label) ->
            Column(modifier = Modifier.weight(1f)) {
                Text(format.format(count), style = MaterialTheme.typography.titleLarge, color = tokens.dotOn)
                Text(
                    text = tokens.case(label),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.mutedText,
                )
            }
        }
    }
}
