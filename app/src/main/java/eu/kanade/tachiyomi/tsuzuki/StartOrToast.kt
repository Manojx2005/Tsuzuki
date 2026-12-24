package eu.kanade.tachiyomi.tsuzuki

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.activity.result.ActivityResultLauncher
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.system.toast
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/** Opens a system screen or another app, and says so instead of crashing when the device has none for it. */
fun Context.startActivityOrToast(intent: Intent) = orToast { startActivity(intent) }

/** The same for a file picker. */
fun <I> ActivityResultLauncher<I>.launchOrToast(context: Context, input: I) = context.orToast { launch(input) }

private inline fun Context.orToast(start: () -> Unit) {
    try {
        start()
    } catch (e: ActivityNotFoundException) {
        logcat(LogPriority.WARN, e)
        toast(getString(R.string.tsz_no_app_found))
    } catch (e: SecurityException) {
        logcat(LogPriority.WARN, e)
        toast(getString(R.string.tsz_no_app_found))
    }
}
