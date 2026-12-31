package eu.kanade.presentation.tsuzuki.browse

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.GetApp
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import eu.kanade.presentation.browse.ExtensionTrustDialog
import eu.kanade.presentation.browse.components.BaseBrowseItem
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.TabContent
import eu.kanade.presentation.theme.tsuzuki.TsuzukiSectionLabel
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeSourceManager
import eu.kanade.tachiyomi.tsuzuki.anime.extension.AnimeExtension
import eu.kanade.tachiyomi.tsuzuki.anime.extension.AnimeExtensionCatalogue
import eu.kanade.tachiyomi.tsuzuki.anime.extension.AnimeExtensionInstaller
import eu.kanade.tachiyomi.tsuzuki.anime.extension.AnimeExtensionRepo
import eu.kanade.tachiyomi.tsuzuki.anime.extension.AnimeExtensionRepos
import eu.kanade.tachiyomi.tsuzuki.anime.extension.AnimeLoadResult
import eu.kanade.tachiyomi.tsuzuki.anime.extension.AnimeStoreAction
import eu.kanade.tachiyomi.tsuzuki.anime.extension.AnimeStoreRow
import eu.kanade.tachiyomi.tsuzuki.anime.extension.animeStoreRows
import eu.kanade.tachiyomi.tsuzuki.anime.ui.AnimeSourcePreferencesActivity
import eu.kanade.tachiyomi.tsuzuki.anime.ui.hasAnimeSourceSettings
import eu.kanade.tachiyomi.util.system.LocaleHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.secondaryItemAlpha
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import androidx.compose.ui.res.stringResource as androidStringResource

/**
 * Anime extensions (board "Extensions", 04-browse; redesign owner 2026-11-22): updates-ready and Update all tiles,
 * language pills, then Updates / Installed / Available as grouped tiles with each extension's own icon. Names drop
 * the "Aniyomi: " prefix every repo puts on them. [query] comes from the Browse search field.
 */
@Composable
internal fun animeExtensionsTab(repos: List<AnimeExtensionRepo>, query: String?): TabContent {
    val navigator = LocalNavigator.currentOrThrow
    var reload by remember { mutableIntStateOf(0) }
    // Loaded here rather than on the page, so the Extensions segment can show the number of updates as for books.
    val context = LocalContext.current.applicationContext
    val installer = remember(context) { AnimeExtensionInstaller(context) }
    val store = remember(installer) { AnimeExtensionRepos(Injekt.get(), installer) }
    val owner = LocalLifecycleOwner.current
    val catalogue by produceState<AnimeExtensionCatalogue?>(null, store, repos, reload) {
        value = null
        value = store.catalogue(repos)
    }
    val installed by produceState(emptyMap(), installer, owner, reload) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            AnimeSourceManager.extensionChanges.collect {
                value = installer.installed()
            }
        }
    }
    val rows by produceState(emptyList<AnimeStoreRow>(), catalogue, installed) {
        value = withContext(Dispatchers.IO) {
            animeStoreRows(catalogue?.entries.orEmpty(), installed, installer::isPrivate)
        }
    }
    return TabContent(
        titleRes = MR.strings.label_extensions,
        badgeNumber = rows.count { it.action == AnimeStoreAction.UPDATE }.takeIf { it > 0 },
        searchEnabled = true,
        actions = listOf(
            AppBar.Action(
                title = stringResource(MR.strings.extensionStores),
                icon = Icons.Outlined.Layers,
                onClick = { navigator.push(AnimeExtensionReposScreen) },
            ),
            AppBar.Action(
                title = stringResource(MR.strings.action_webview_refresh),
                icon = Icons.Outlined.Refresh,
                onClick = { reload++ },
            ),
        ),
    ) { padding, _ ->
        val scope = rememberCoroutineScope()
        val tokens = TsuzukiTheme.tokens
        var language by rememberSaveable { mutableStateOf<String?>(null) }
        var busy by remember { mutableStateOf<String?>(null) }
        var operationFailed by remember { mutableStateOf(false) }
        var trust by remember { mutableStateOf<AnimeExtension.Untrusted?>(null) }
        var remove by remember { mutableStateOf<AnimeStoreRow?>(null) }
        var details by remember { mutableStateOf<AnimeStoreRow?>(null) }
        // AY2: the loaded sources with settings of their own, by extension package.
        val configurable by produceState(emptyMap<String, List<AnimeSource>>(), installed) {
            value = try {
                Injekt.get<AnimeSourceManager>().ensureLoaded()
                    .filter { hasAnimeSourceSettings(it.source) }
                    .groupBy({ it.extensionPackage }, { it.source })
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyMap()
            }
        }
        var pickSettings by remember { mutableStateOf<List<AnimeSource>?>(null) }
        val activityContext = LocalContext.current
        val openSettings = { sources: List<AnimeSource> ->
            if (sources.size == 1) {
                activityContext.startActivity(AnimeSourcePreferencesActivity.intent(activityContext, sources[0].id))
            } else {
                pickSettings = sources
            }
        }
        val languages = remember(rows) { animeExtensionLanguages(rows) }
        if (language != null && language !in languages) language = null
        val shown = remember(rows, language, query) { filterAnimeStoreRows(rows, language, query) }
        // As for books, a language pill narrows the list but not the updates.
        val updates = remember(rows, query) {
            filterAnimeStoreRows(rows, null, query).filter { it.action == AnimeStoreAction.UPDATE }
        }
        val installedRows = shown.filter {
            it.action == AnimeStoreAction.INSTALLED || it.action == AnimeStoreAction.TRUST ||
                it.action == AnimeStoreAction.BROKEN
        }
        val available = shown.filter { it.action == AnimeStoreAction.INSTALL }

        fun mutate(pkg: String, operation: suspend () -> Unit) {
            if (busy != null) return
            busy = pkg
            operationFailed = false
            scope.launch {
                try {
                    operation()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    operationFailed = true
                } finally {
                    busy = null
                }
            }
        }

        fun install(row: AnimeStoreRow) {
            val listed = row.listed ?: return
            mutate(row.pkgName) {
                val result = installer.install(listed.index, listed.entry)
                check(result != AnimeLoadResult.Error)
                if (result is AnimeLoadResult.Untrusted) trust = result.extension
            }
        }

        val onAction: (AnimeStoreRow) -> Unit = { row ->
            when (row.action) {
                AnimeStoreAction.INSTALL, AnimeStoreAction.UPDATE -> install(row)
                AnimeStoreAction.TRUST -> trust = row.extension as? AnimeExtension.Untrusted
                AnimeStoreAction.INSTALLED, AnimeStoreAction.BROKEN -> Unit
            }
        }
        val labelUpdate = stringResource(MR.strings.ext_update)
        val labelInstalled = stringResource(MR.strings.ext_installed)
        val labelAvailable = androidStringResource(R.string.tsz_anime_extensions_available)

        if (rows.isEmpty() && catalogue == null) {
            LoadingScreen(Modifier.padding(padding))
            return@TabContent
        }
        if (shown.isEmpty() && updates.isEmpty() && catalogue?.failed == false && !operationFailed) {
            EmptyScreen(
                stringRes = if (query.isNullOrEmpty()) MR.strings.empty_screen else MR.strings.no_results_found,
                modifier = Modifier.padding(padding),
                actions = listOf(
                    EmptyScreenAction(
                        stringRes = MR.strings.extensionStores,
                        icon = Icons.Outlined.Settings,
                        onClick = { navigator.push(AnimeExtensionReposScreen) },
                    ),
                ),
            )
            return@TabContent
        }
        LazyColumn(
            contentPadding = PaddingValues(
                top = 4.dp,
                bottom = padding.calculateBottomPadding() + 16.dp,
            ),
        ) {
            if (updates.isNotEmpty()) {
                item(key = "updates-summary") {
                    TsuzukiExtensionUpdatesSummary(
                        count = updates.size,
                        enabled = busy == null,
                        onUpdateAll = {
                            mutate(updates.first().pkgName) {
                                updates.forEach { row ->
                                    val listed = row.listed ?: return@forEach
                                    check(installer.install(listed.index, listed.entry) != AnimeLoadResult.Error)
                                }
                            }
                        },
                    )
                }
            }
            if (languages.size > 1) {
                item(key = "languages") {
                    TsuzukiExtensionLanguagePills(
                        languages = languages,
                        selected = language,
                        onSelect = { language = it },
                        labelFor = { LocaleHelper.getSourceDisplayName(it, activityContext) },
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
            }
            if (catalogue == null) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = tokens.accent)
                    }
                }
            }
            if (catalogue?.failed == true || operationFailed) {
                item(key = "error") {
                    val error = if (operationFailed) MR.strings.unknown_error else MR.strings.extension_api_error
                    Text(
                        tsuzukiMenuLabel(stringResource(error)),
                        color = tokens.mutedText,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
            listOf(
                Triple("update", labelUpdate, updates),
                Triple("installed", labelInstalled, installedRows),
                Triple("available", "$labelAvailable · ${available.size}", available),
            ).forEach { (key, label, group) ->
                if (group.isEmpty()) return@forEach
                item(key = "label-$key") { TsuzukiSectionLabel(label) }
                itemsIndexed(group, key = { _, row -> "$key-${row.pkgName}" }) { index, row ->
                    AnimeStoreExtensionRow(
                        row = row,
                        modifier = tsuzukiGroupedTile(first = index == 0, last = index == group.lastIndex),
                        busy = busy == row.pkgName,
                        enabled = busy == null,
                        onAction = { onAction(row) },
                        onRemove = { remove = row },
                        onSettings = configurable[row.pkgName]?.let { sources -> { openSettings(sources) } },
                        onClick = { details = row }.takeIf { row.extension != null },
                    )
                }
            }
        }
        details?.let { row ->
            AnimeExtensionDetailsSheet(
                row = row,
                configurable = configurable[row.pkgName].orEmpty(),
                enabled = busy == null,
                onDismiss = { details = null },
                onAction = {
                    details = null
                    onAction(row)
                },
                onRemove = {
                    details = null
                    remove = row
                },
                onSourceSettings = { source ->
                    details = null
                    activityContext.startActivity(AnimeSourcePreferencesActivity.intent(activityContext, source.id))
                },
            )
        }
        pickSettings?.let { sources ->
            AlertDialog(
                title = { Text(stringResource(MR.strings.source_settings)) },
                text = {
                    Column {
                        sources.forEach { source ->
                            TextButton(onClick = {
                                pickSettings = null
                                activityContext.startActivity(
                                    AnimeSourcePreferencesActivity.intent(activityContext, source.id),
                                )
                            }) { Text(tsuzukiMenuLabel("${source.name} · ${source.lang}")) }
                        }
                    }
                },
                onDismissRequest = { pickSettings = null },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { pickSettings = null }) { Text(stringResource(MR.strings.action_cancel)) }
                },
            )
        }
        trust?.let { extension ->
            ExtensionTrustDialog(
                details = "${extension.name} · ${extension.versionName}\n${extension.signatureHash}",
                // Private installs can be removed here; a shared (system-installed) one is uninstalled in Android.
                dismissLabel = stringResource(
                    if (installer.isPrivate(extension.pkgName)) MR.strings.ext_uninstall else MR.strings.action_cancel,
                ),
                onClickConfirm = {
                    trust = null
                    mutate(extension.pkgName) { check(installer.trust(extension) != AnimeLoadResult.Error) }
                },
                onClickDismiss = {
                    trust = null
                    if (installer.isPrivate(extension.pkgName)) {
                        mutate(extension.pkgName) { installer.remove(extension.pkgName) }
                    }
                },
                onDismissRequest = { trust = null },
            )
        }
        remove?.let { row ->
            AlertDialog(
                title = { Text(stringResource(MR.strings.ext_confirm_remove)) },
                text = { Text(row.name) },
                onDismissRequest = { remove = null },
                confirmButton = {
                    TextButton(onClick = {
                        remove = null
                        mutate(row.pkgName) { installer.remove(row.pkgName) }
                    }) { Text(stringResource(MR.strings.ext_uninstall)) }
                },
                dismissButton = {
                    TextButton(onClick = { remove = null }) { Text(stringResource(MR.strings.action_cancel)) }
                },
            )
        }
    }
}

/** Repos name every anime extension "Aniyomi: Name"; the prefix says nothing here. */
internal fun cleanAnimeExtensionName(name: String): String {
    val trimmed = name.trim()
    val prefix = listOf("Aniyomi:", "Tachiyomi:").firstOrNull { trimmed.startsWith(it, ignoreCase = true) }
    return prefix?.let { trimmed.substring(it.length).trim() }?.takeIf(String::isNotEmpty) ?: trimmed
}

private fun AnimeStoreRow.language(): String = extension?.lang ?: listed?.entry?.lang.orEmpty()

/** Languages in the list, "all"/"multi" first, then by code. */
internal fun animeExtensionLanguages(rows: List<AnimeStoreRow>): List<String> = rows.map { it.language() }
    .filter(String::isNotBlank)
    .distinct()
    .sortedWith(compareBy<String>({ it != "all" && it != "multi" }, { it }))

/** The rows for one language (null: all) whose name or package name contains [query], sorted by clean name. */
internal fun filterAnimeStoreRows(rows: List<AnimeStoreRow>, language: String?, query: String?): List<AnimeStoreRow> {
    val needle = query?.trim().orEmpty()
    return rows.filter { row ->
        val matchesLanguage = language == null || row.language() == language
        val matchesQuery = needle.isEmpty() ||
            cleanAnimeExtensionName(row.name).contains(needle, ignoreCase = true) ||
            // Only the package's last segment: every one contains "animeextension".
            row.pkgName.substringAfterLast('.').contains(needle, ignoreCase = true)
        matchesLanguage && matchesQuery
    }.sortedBy { cleanAnimeExtensionName(it.name).lowercase() }
}

/** The extension's own icon: the installed APK's, else the repo's `icon/<pkg>.png`; its initial underneath. */
@Composable
private fun AnimeExtensionIcon(row: AnimeStoreRow, modifier: Modifier = Modifier) {
    val tokens = TsuzukiTheme.tokens
    val name = cleanAnimeExtensionName(row.name)
    val drawable = (row.extension as? AnimeExtension.Installed)?.icon
    val bitmap = remember(drawable) {
        drawable?.let { runCatching { it.toBitmap(96, 96).asImageBitmap() }.getOrNull() }
    }
    val url = remember(row.listed) {
        row.listed?.let { it.index.resolve("icon/${it.entry.packageName}.png")?.toString() }
    }
    Surface(
        modifier = modifier.size(40.dp),
        shape = RoundedCornerShape(12.dp),
        color = tokens.track,
        contentColor = tokens.dotOn,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(name.take(1).uppercase(), style = MaterialTheme.typography.titleSmall)
            if (bitmap != null) {
                Image(bitmap, contentDescription = null, modifier = Modifier.matchParentSize())
            } else if (url != null) {
                AsyncImage(model = url, contentDescription = null, modifier = Modifier.matchParentSize())
            }
        }
    }
}

@Composable
private fun AnimeStoreExtensionRow(
    row: AnimeStoreRow,
    busy: Boolean,
    enabled: Boolean,
    onAction: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    onSettings: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val tokens = TsuzukiTheme.tokens
    val context = LocalContext.current
    // The row of the book extensions.
    BaseBrowseItem(
        modifier = modifier,
        onClickItem = { if (enabled) (onClick ?: onAction)() },
        onLongClickItem = { if (enabled && row.removable) onRemove() },
        icon = { AnimeExtensionIcon(row) },
        action = {
            if (busy) {
                CircularProgressIndicator(Modifier.size(28.dp), color = tokens.accent, strokeWidth = 3.dp)
                return@BaseBrowseItem
            }
            val label = when (row.action) {
                AnimeStoreAction.INSTALL -> MR.strings.ext_install
                AnimeStoreAction.UPDATE -> MR.strings.ext_update
                AnimeStoreAction.TRUST -> MR.strings.ext_trust
                AnimeStoreAction.INSTALLED, AnimeStoreAction.BROKEN -> null
            }
            if (onSettings != null) {
                IconButton(onClick = onSettings, enabled = enabled) {
                    Icon(Icons.Outlined.Settings, stringResource(MR.strings.source_settings))
                }
            }
            if (label != null) {
                TsuzukiExtensionButton(
                    icon = if (row.action ==
                        AnimeStoreAction.TRUST
                    ) {
                        Icons.Outlined.VerifiedUser
                    } else {
                        Icons.Outlined.GetApp
                    },
                    text = stringResource(label),
                    filled = row.action != AnimeStoreAction.INSTALL,
                    onClick = onAction,
                    enabled = enabled,
                )
            }
            // A row with an action pill keeps its name readable: uninstall is in that action's dialog instead.
            if (row.removable && label == null) {
                IconButton(onClick = onRemove, enabled = enabled) {
                    Icon(Icons.Outlined.Delete, stringResource(MR.strings.ext_uninstall))
                }
            }
        },
    ) {
        Column(Modifier.weight(1f).padding(start = 16.dp, end = 8.dp)) {
            Text(
                tsuzukiMenuLabel(cleanAnimeExtensionName(row.name)),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val version = if (row.action == AnimeStoreAction.UPDATE) {
                "${row.version} → ${row.listed?.entry?.versionName.orEmpty()}"
            } else {
                row.version
            }
            val language = row.language().takeIf(String::isNotBlank)
                ?.let { LocaleHelper.getSourceDisplayName(it, context) }
                .orEmpty()
            val broken = if (row.action == AnimeStoreAction.BROKEN) stringResource(MR.strings.unknown_error) else ""
            val meta = listOf(language, version, broken).filter(String::isNotBlank).joinToString(" · ")
            if (meta.isNotEmpty()) {
                Text(
                    meta,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.secondaryItemAlpha(),
                )
            }
        }
    }
}
