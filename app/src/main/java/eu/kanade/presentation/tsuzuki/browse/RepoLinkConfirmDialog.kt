package eu.kanade.presentation.tsuzuki.browse

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** Any web page can open an "add repository" link, so nothing is added until the user has seen the address and agreed. */
@Composable
internal fun RepoLinkConfirmDialog(url: String?, onAdd: (String) -> Unit) {
    var pending by rememberSaveable(url) { mutableStateOf(url) }
    val repoUrl = pending ?: return
    AlertDialog(
        onDismissRequest = { pending = null },
        title = { Text(tsuzukiMenuLabel(stringResource(MR.strings.action_add_repo))) },
        text = { Text(repoUrl) },
        confirmButton = {
            TextButton(
                onClick = {
                    pending = null
                    onAdd(repoUrl)
                },
            ) { Text(stringResource(MR.strings.action_add_repo)) }
        },
        dismissButton = {
            TextButton(onClick = { pending = null }) { Text(stringResource(MR.strings.action_cancel)) }
        },
    )
}
