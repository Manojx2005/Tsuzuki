package eu.kanade.presentation.tsuzuki.settings

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.tachiyomi.tsuzuki.launchOrToast
import eu.kanade.tachiyomi.tsuzuki.tts.KOKORO_VOICES
import eu.kanade.tachiyomi.tsuzuki.tts.KokoroAccent
import eu.kanade.tachiyomi.tsuzuki.tts.KokoroPack
import eu.kanade.tachiyomi.tsuzuki.tts.KokoroPackImporter
import eu.kanade.tachiyomi.tsuzuki.tts.KokoroPrepareJob
import eu.kanade.tachiyomi.tsuzuki.tts.KokoroVoicePack
import eu.kanade.tachiyomi.tsuzuki.tts.currentKokoroVoice
import eu.kanade.tachiyomi.tsuzuki.tts.kokoroAudioCache
import eu.kanade.tachiyomi.tsuzuki.tts.kokoroChaptersAheadPreference
import eu.kanade.tachiyomi.tsuzuki.tts.kokoroPrepareDownloadsPreference
import eu.kanade.tachiyomi.tsuzuki.tts.kokoroPrepareWhileListeningPreference
import eu.kanade.tachiyomi.tsuzuki.tts.kokoroVoicePreference
import eu.kanade.tachiyomi.tsuzuki.tts.neuralTtsDebugPreference
import eu.kanade.tachiyomi.tsuzuki.tts.neuralTtsSupported
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import tachiyomi.core.common.preference.Preference as CorePreference

/**
 * Kokoro natural voice (arm64 only): the switch, and import/remove of the voice pack zip. Import and remove need an
 * Activity (document picker), so they are offered only when [interactive]; settings search lists just the switch.
 */
@Composable
internal fun kokoroTestPreferences(interactive: Boolean): List<Preference> {
    if (!neuralTtsSupported()) return emptyList()
    val context = LocalContext.current
    val switch = remember { neuralTtsDebugPreference() }
    val switchOn by switch.collectAsState()
    var revision by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf<KokoroVoicePack?>(null) }
    val standardInstalled by produceState(false, interactive, revision) {
        if (interactive) value = KokoroPack(context).isInstalled()
    }
    val moreInstalled by produceState(false, interactive, revision) {
        if (interactive) value = KokoroPack(context, KokoroVoicePack.MORE).isInstalled()
    }
    val installed = standardInstalled || moreInstalled
    val scope = rememberCoroutineScope()
    val installedMessage = stringResource(MR.strings.tsz_kokoro_test_imported)
    val removedMessage = stringResource(MR.strings.tsz_kokoro_test_removed)
    val failedMessage = stringResource(MR.strings.tsz_kokoro_test_import_failed)
    val downloadingPack = downloading
    if (downloadingPack != null && interactive) {
        val packUrl = remember(downloadingPack) {
            if (downloadingPack == KokoroVoicePack.STANDARD) kokoroPackUrlPreference().get() else downloadingPack.url
        }
        KokoroDownloadDialog(
            url = packUrl,
            pack = downloadingPack,
            onDismiss = { downloading = null },
            onInstalled = {
                downloading = null
                revision++
                context.toast(installedMessage)
            },
        )
    }
    val picker = if (interactive) {
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            busy = true
            scope.launch {
                val message = try {
                    // A slow document provider must not block the UI thread.
                    withContext(Dispatchers.IO) {
                        val stream = context.contentResolver.openInputStream(uri) ?: error("Could not open the file")
                        stream.use { KokoroPackImporter(KokoroPack(context)).import(it) }
                    }
                    installedMessage
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    "$failedMessage ${error.message ?: error.javaClass.simpleName}"
                } finally {
                    busy = false
                    revision++
                }
                context.toast(message)
            }
        }
    } else {
        null
    }
    val items = mutableListOf<Preference.PreferenceItem<out Any, out Any>>(
        Preference.PreferenceItem.SwitchPreference(
            preference = switch,
            title = stringResource(MR.strings.tsz_kokoro_test_title),
            subtitle = stringResource(
                if (installed) MR.strings.tsz_kokoro_test_ready else MR.strings.tsz_kokoro_test_missing,
            ),
            // The switch can always be turned off, even when the pack is missing or was removed.
            enabled = installed || switchOn,
        ),
    )
    if (picker != null) {
        items += Preference.PreferenceItem.TextPreference(
            title = stringResource(MR.strings.tsz_kokoro_download),
            subtitle = stringResource(MR.strings.tsz_kokoro_download_summary),
            enabled = !busy,
            onClick = { downloading = KokoroVoicePack.STANDARD },
        )
        items += Preference.PreferenceItem.TextPreference(
            title = stringResource(MR.strings.tsz_kokoro_test_import),
            subtitle = stringResource(
                if (busy) MR.strings.tsz_kokoro_test_importing else MR.strings.tsz_kokoro_test_import_summary,
            ),
            enabled = !busy,
            onClick = { picker.launchOrToast(context, arrayOf("application/zip", "application/octet-stream")) },
        )
        if (installed) {
            val accents = mapOf(
                KokoroAccent.US_FEMALE to stringResource(MR.strings.tsz_kokoro_accent_us_female),
                KokoroAccent.US_MALE to stringResource(MR.strings.tsz_kokoro_accent_us_male),
                KokoroAccent.UK_FEMALE to stringResource(MR.strings.tsz_kokoro_accent_uk_female),
                KokoroAccent.UK_MALE to stringResource(MR.strings.tsz_kokoro_accent_uk_male),
            )
            val voicePreference = remember {
                kokoroVoicePreference().also { if (it.get().isEmpty()) it.set(currentKokoroVoice().key) }
            }
            val available = KOKORO_VOICES.filter {
                (it.pack == KokoroVoicePack.STANDARD && standardInstalled) ||
                    (it.pack == KokoroVoicePack.MORE && moreInstalled)
            }
            items += Preference.PreferenceItem.ListPreference(
                preference = voicePreference,
                entries = available.associate { it.key to "${it.name} · ${accents.getValue(it.accent)}" },
                title = stringResource(MR.strings.tsz_kokoro_voice),
                // Three voices fit as pills; the larger pack's 27 voices open as a list.
                tsuzukiPills = available.size <= 3,
                onValueChanged = {
                    // Audio being prepared in the old voice would only slow the new one down.
                    KokoroPrepareJob.cancel(context)
                    true
                },
            )
            if (moreInstalled) {
                items += Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.tsz_kokoro_more_voices_remove),
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            if (currentKokoroVoice().pack == KokoroVoicePack.MORE) voicePreference.set("")
                            KokoroPack(context, KokoroVoicePack.MORE).remove()
                            revision++
                            context.toast(removedMessage)
                        }
                    },
                )
            } else {
                items += Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.tsz_kokoro_more_voices),
                    subtitle = stringResource(MR.strings.tsz_kokoro_more_voices_summary),
                    enabled = !busy,
                    onClick = { downloading = KokoroVoicePack.MORE },
                )
            }
            items += Preference.PreferenceItem.SwitchPreference(
                preference = remember { kokoroPrepareWhileListeningPreference() },
                title = stringResource(MR.strings.tsz_kokoro_prepare_listening),
                subtitle = stringResource(MR.strings.tsz_kokoro_prepare_listening_summary),
            )
            items += Preference.PreferenceItem.ListPreference(
                preference = remember { kokoroChaptersAheadPreference() },
                entries = mapOf(1 to "1", 3 to "3", 5 to "5"),
                title = stringResource(MR.strings.tsz_kokoro_chapters_ahead),
                tsuzukiPills = true,
            )
            items += Preference.PreferenceItem.SwitchPreference(
                preference = remember { kokoroPrepareDownloadsPreference() },
                title = stringResource(MR.strings.tsz_kokoro_prepare_downloads),
                subtitle = stringResource(MR.strings.tsz_kokoro_prepare_downloads_summary),
            )
            val savedBytes by produceState(0L, revision) {
                value = withContext(Dispatchers.IO) { kokoroAudioCache(context).sizeBytes() }
            }
            val deletedMessage = stringResource(MR.strings.tsz_kokoro_saved_audio_deleted)
            items += Preference.PreferenceItem.TextPreference(
                title = stringResource(MR.strings.tsz_kokoro_saved_audio),
                subtitle = stringResource(
                    MR.strings.tsz_kokoro_saved_audio_summary,
                    Formatter.formatShortFileSize(context, savedBytes),
                ),
                enabled = !busy && savedBytes > 0L,
                onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) { kokoroAudioCache(context).clear() }
                        revision++
                        context.toast(deletedMessage)
                    }
                },
            )
            items += Preference.PreferenceItem.TextPreference(
                title = stringResource(MR.strings.tsz_kokoro_test_remove),
                enabled = !busy,
                onClick = {
                    scope.launch {
                        switch.set(false)
                        KokoroPack(context).remove()
                        revision++
                        context.toast(removedMessage)
                    }
                },
            )
        }
    }
    return listOf(
        Preference.PreferenceGroup(
            title = stringResource(MR.strings.tsz_kokoro_test_title),
            preferenceItems = items,
        ),
    )
}

/**
 * Where the voice pack downloads from: the `voices-v1` release asset.
 * A tester can point it at a local server: `adb reverse` + editing this preference with `run-as`.
 */
internal fun kokoroPackUrlPreference() = Injekt.get<PreferenceStore>().getString(
    CorePreference.appStateKey("tsz_kokoro_pack_url"),
    "https://github.com/Manojx2005/Tsuzuki/releases/download/voices-v1/kokoro-cmu-v1.zip",
)
