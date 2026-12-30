package eu.kanade.presentation.tsuzuki.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import eu.kanade.tachiyomi.util.system.toast
import tachiyomi.i18n.MR

/**
 * Runs what saves a picture. Android 9 and older only let an app write to the shared folders after it asked, so there
 * the question comes first and the picture is saved once it is answered with yes.
 *
 * Keep this outside the dialog with the button: a dialog that closes on the tap would take the question's answer along.
 */
@Composable
internal fun rememberPictureStorageGate(): (save: () -> Unit) -> Unit {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val save = pending
        pending = null
        if (granted) save?.invoke() else context.toast(MR.strings.missing_storage_permission)
    }
    return { save ->
        val allowed = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
        if (allowed) {
            save()
        } else {
            pending = save
            ask.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }
}
