package eu.kanade.presentation.tsuzuki.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.theme.tsuzuki.TsuzukiStyle
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.relativeTimeSpanString
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.source.rateLimitBaseUrl
import eu.kanade.tachiyomi.source.tsuzuki.withSourceHealth
import eu.kanade.tachiyomi.tsuzuki.anime.AnimeLibraryStore
import eu.kanade.tachiyomi.tsuzuki.anime.TsuzukiAnime
import eu.kanade.tachiyomi.tsuzuki.anime.ui.AnimeMigrationActivity
import eu.kanade.tachiyomi.tsuzuki.sourcehealth.SOURCE_HEALTH_DAYS
import eu.kanade.tachiyomi.tsuzuki.sourcehealth.SourceHealth
import eu.kanade.tachiyomi.tsuzuki.sourcehealth.SourceHealthError
import eu.kanade.tachiyomi.tsuzuki.sourcehealth.SourceHealthFailure
import eu.kanade.tachiyomi.tsuzuki.sourcehealth.SourceHealthStatus
import eu.kanade.tachiyomi.tsuzuki.sourcehealth.SourceHealthStore
import eu.kanade.tachiyomi.ui.browse.migration.manga.MigrateMangaScreen
import eu.kanade.tachiyomi.ui.webview.WebViewScreen
import eu.kanade.tachiyomi.util.system.LocaleHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import logcat.LogPriority
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import tachiyomi.core.common.tsuzuki.SourceHealthRequest
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.source.repository.SourceRepository
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import androidx.compose.ui.res.stringResource as androidString

internal fun BrowseCatalogue.healthKey() = SourceHealthRequest(id, anime != null)

@Composable
internal fun rememberSourceHealthRecords(): Map<SourceHealthRequest, SourceHealth> {
    if (LocalInspectionMode.current) return emptyMap()
    val store = remember { Injekt.get<SourceHealthStore>() }
    LaunchedEffect(store) {
        try {
            store.ensureLoaded()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The catalogue remains usable if the local database is temporarily unavailable.
        }
    }
    return store.records.collectAsState().value
}

@Composable
internal fun sourceHealthAction(onClick: () -> Unit): AppBar.OverflowAction? =
    if (TsuzukiTheme.tokens.style == TsuzukiStyle.NONE) {
        null
    } else {
        AppBar.OverflowAction(
            title = stringResource(MR.strings.tsz_source_health),
            icon = Icons.Outlined.MonitorHeart,
            onClick = onClick,
        )
    }

@Composable
internal fun SourceHealthDot(sourceId: Long, anime: Boolean = false) {
    val status = rememberSourceHealthRecords()[
        SourceHealthRequest(
            sourceId,
            anime,
        ),
    ]?.status(LocalDate.now().toEpochDay())
    if (status != null && status != SourceHealthStatus.UNKNOWN) HealthMark(status)
}

private data class HealthSource(val media: BrowseMedia, val catalogue: BrowseCatalogue)

@Composable
private fun rememberHealthSources(media: BrowseMedia?): List<HealthSource> {
    val anime = if (TsuzukiAnime.enabled && (media == null || media == BrowseMedia.ANIME)) {
        rememberAnimeBrowseSources().value
    } else {
        emptyList()
    }
    return (media?.let(::listOf) ?: BrowseMedia.entries).flatMap { kind ->
        rememberBrowseCatalogues(kind, anime).filterNot { it.local }.map { HealthSource(kind, it) }
    }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.catalogue.name })
}

@Composable
private fun rememberHealthCounts(): Pair<Map<Long, Long>, Map<Long, Int>> {
    val books by remember { Injekt.get<SourceRepository>().getSourcesWithFavoriteCount() }.collectAsState(emptyList())
    val anime = if (TsuzukiAnime.enabled) {
        val library by remember { Injekt.get<AnimeLibraryStore>().observeLibrary() }.collectAsState(emptyList())
        remember(library) { library.groupingBy { it.anime.source }.eachCount() }
    } else {
        emptyMap()
    }
    return remember(books, anime) { books.associate { it.first.id to it.second } to anime }
}

private val HealthFilters = listOf(SourceHealthStatus.DOWN, SourceHealthStatus.SLOW, SourceHealthStatus.WORKING)

/** Board easier-2026-12 "SourceHealth": opens on what needs attention; each count shows its own sources. */
internal data class TsuzukiSourceHealthScreen(private val media: BrowseMedia? = null) : Screen() {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val tokens = TsuzukiTheme.tokens
        val sources = rememberHealthSources(media)
        val records = rememberSourceHealthRecords()
        val (books, anime) = rememberHealthCounts()
        val today = LocalDate.now().toEpochDay()
        val measured = remember(sources, records, today) {
            sources.mapNotNull { source ->
                val status = records[source.catalogue.healthKey()]?.status(today)
                status?.takeIf { it != SourceHealthStatus.UNKNOWN }?.let { source to it }
            }
        }
        val counts = remember(measured) { measured.groupingBy { it.second }.eachCount() }
        val repeated = remember(sources) { repeatedNames(sources.map { it.catalogue.name }) }
        var chosen by rememberSaveable { mutableStateOf<SourceHealthStatus?>(null) }
        val filter = chosen ?: HealthFilters.firstOrNull { (counts[it] ?: 0) > 0 } ?: SourceHealthStatus.WORKING
        val visible = remember(measured, filter) { measured.filter { it.second == filter }.map { it.first } }
        SourcePage(stringResource(MR.strings.tsz_source_health), onBack = { navigator.pop() }) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val columns = if (maxWidth >= 720.dp) 2 else 1
                LazyVerticalGrid(
                    GridCells.Fixed(columns),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = sourceListPadding(),
                ) {
                    item("counts", span = { GridItemSpan(maxLineSpan) }) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            HealthFilters.forEach { status ->
                                val count = counts[status] ?: 0
                                SourceNumberTile(
                                    status.label(),
                                    count,
                                    unit = null,
                                    onClick = { chosen = status },
                                    modifier = Modifier.weight(1f),
                                    alert = status == SourceHealthStatus.DOWN && count > 0,
                                    chosen = status == filter,
                                    mark = { HealthMark(status, announce = false) },
                                )
                            }
                        }
                    }
                    if (measured.isNotEmpty()) {
                        item("overview", span = { GridItemSpan(maxLineSpan) }) {
                            HealthField(measured.map { it.second }, Modifier.padding(vertical = 6.dp))
                        }
                    }
                    itemsIndexed(visible, key = { _, it -> "${it.media}/${it.catalogue.id}" }) { index, entry ->
                        val source = entry.catalogue
                        val health = records[source.healthKey()] ?: SourceHealth()
                        val count = if (source.anime != null) anime[source.id] ?: 0 else books[source.id]?.toInt() ?: 0
                        val tile = if (filter == SourceHealthStatus.DOWN) tokens.problemTile else tokens.tile
                        val detail = listOfNotNull(
                            health.lastError?.takeIf { filter == SourceHealthStatus.DOWN }?.let { failureReason(it) },
                            source.lang.takeIf { source.name in repeated }
                                ?.let { LocaleHelper.getSourceDisplayName(it, context) },
                            if (count > 0) moveCount(count, source.anime != null, action = false) else null,
                        )
                        HealthSourceRow(
                            source.name,
                            detail.joinToString(" · "),
                            health,
                            today,
                            Modifier.sourceListTile(index, visible.size, columns, tile),
                        ) { navigator.push(SourceDownScreen(entry.media, source.id)) }
                    }
                    item("explanation", span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            androidString(R.string.tsz_health_explainer),
                            Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.mutedText,
                        )
                    }
                }
            }
        }
    }
}

/** One mark per source that has been used. The counts above say the same in words. */
@Composable
private fun HealthField(states: List<SourceHealthStatus>, modifier: Modifier) {
    FlowRow(
        modifier.fillMaxWidth().sourceTile().padding(horizontal = 16.dp, vertical = 14.dp).clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        states.forEach { HealthMark(it, announce = false, size = 11.dp) }
    }
}

@Composable
private fun HealthSourceRow(
    name: String,
    detail: String,
    health: SourceHealth,
    today: Long,
    modifier: Modifier,
    onOpen: () -> Unit,
) {
    val tokens = TsuzukiTheme.tokens
    Row(
        modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen)
            .heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                tsuzukiMenuLabel(name),
                style = MaterialTheme.typography.titleSmall,
                color = tokens.dotOn,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail.isNotEmpty()) {
                Text(
                    tsuzukiMenuLabel(detail),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.mutedText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        HealthHistory(health, today)
        SourceChevron()
    }
}

@Composable
private fun HealthHistory(health: SourceHealth, today: Long) {
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale) }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        health.recentDays(today).forEachIndexed { index, day ->
            val date = LocalDate.ofEpochDay(today - SOURCE_HEALTH_DAYS + 1 + index).format(formatter)
            val status = day?.status ?: SourceHealthStatus.UNKNOWN
            val label = "$date · ${status.label()}"
            Box(Modifier.semantics { contentDescription = label }) { HealthMark(status, announce = false) }
        }
    }
}

@Composable
internal fun SourceUnavailableCard(
    source: BrowseCatalogue,
    health: SourceHealth,
    canRetry: Boolean,
    onRetry: () -> Unit,
) {
    val tokens = TsuzukiTheme.tokens
    val navigator = LocalNavigator.currentOrThrow
    val personCheck = health.lastError?.kind == SourceHealthError.CLOUDFLARE
    val website = source.website()
    Column(
        Modifier.fillMaxWidth().clip(SourceTileShape).background(tokens.problemTile)
            .border(1.dp, tokens.problemBorder, SourceTileShape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val title = health.lastError?.let { failureReason(it) } ?: SourceHealthStatus.DOWN.label()
        Text(tsuzukiMenuLabel(title), style = MaterialTheme.typography.titleSmall, color = tokens.dotOn)
        if (personCheck) {
            Text(
                androidString(R.string.tsz_health_person_help),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.mutedText,
            )
        }
        if (health.lastSuccessAt > 0L) {
            Text(
                stringResource(MR.strings.tsz_source_health_success, relativeTimeSpanString(health.lastSuccessAt)),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.mutedText,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val openWebsite: (() -> Unit)? = website?.let { url ->
                { navigator.push(WebViewScreen(url, source.name, source.id.takeIf { source.anime == null })) }
            }
            val colors = ButtonDefaults.buttonColors(containerColor = tokens.accent, contentColor = tokens.onAccent)
            val retry = androidString(R.string.tsz_health_try_again)
            val open = androidString(R.string.tsz_health_open_website)
            if (personCheck && openWebsite != null) {
                Button(onClick = openWebsite, colors = colors) { Text(tsuzukiMenuLabel(open)) }
                OutlinedButton(onClick = onRetry, enabled = canRetry) { Text(tsuzukiMenuLabel(retry)) }
            } else {
                Button(onClick = onRetry, enabled = canRetry, colors = colors) { Text(tsuzukiMenuLabel(retry)) }
                if (openWebsite != null) OutlinedButton(onClick = openWebsite) { Text(tsuzukiMenuLabel(open)) }
            }
        }
    }
}

/** Asks for the first popular page; Source health records how it went. */
private suspend fun BrowseCatalogue.askAgain() {
    try {
        withIOContext {
            book?.withSourceHealth(listing = true) { book.getPopularManga(1) }
            anime?.withSourceHealth(listing = true) { anime.getPopularAnime(1) }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logcat(LogPriority.WARN, e) { "Source $id did not answer" }
    } catch (e: LinkageError) {
        // An outdated extension can miss a class this app no longer has. It must not close the app from here.
        logcat(LogPriority.WARN, e) { "Source $id does not fit this version of the app" }
    }
}

private fun BrowseCatalogue.website(): String? =
    (book?.rateLimitBaseUrl() ?: (anime as? AnimeHttpSource)?.baseUrl)?.toHttpUrlOrNull()?.toString()

internal data class SourceDownScreen(private val media: BrowseMedia, private val sourceId: Long) : Screen() {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val tokens = TsuzukiTheme.tokens
        val source = rememberHealthSources(media).firstOrNull { it.catalogue.id == sourceId }?.catalogue
        val records = rememberSourceHealthRecords()
        val (books, anime) = rememberHealthCounts()
        val pref = remember { Injekt.get<BasePreferences>().downloadedOnly }
        val downloadedOnly by pref.changes().collectAsState(pref.get())
        var retrying by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        val today = LocalDate.now().toEpochDay()
        var options by remember { mutableStateOf(false) }
        if (source == null) {
            SourcePage(stringResource(MR.strings.tsz_source_health), onBack = { navigator.pop() }) {}
            return
        }
        val health = records[source.healthKey()] ?: SourceHealth()
        val status = health.status(today)
        val isAnime = media == BrowseMedia.ANIME
        val count = if (isAnime) anime[sourceId] ?: 0 else books[sourceId]?.toInt() ?: 0
        SourcePage(
            source.name,
            onBack = { navigator.pop() },
            note = { SourceState(status) },
            actions = {
                SourceRoundButton(Icons.Outlined.MoreVert, stringResource(MR.strings.label_more), { options = true })
            },
        ) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(sourceListPadding()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (status == SourceHealthStatus.DOWN) {
                    SourceUnavailableCard(source, health, !downloadedOnly && !retrying) {
                        retrying = true
                        scope.launch {
                            source.askAgain()
                            retrying = false
                        }
                    }
                }
                Column(Modifier.sourceTile()) {
                    if (count > 0) {
                        SourceLine(
                            Icons.AutoMirrored.Outlined.MenuBook,
                            moveCount(count, isAnime, action = true),
                            onClick = {
                                if (isAnime) {
                                    context.startActivity(AnimeMigrationActivity.fromSource(context, sourceId))
                                } else {
                                    navigator.push(MigrateMangaScreen(sourceId))
                                }
                            },
                        ) { SourceChevron() }
                    }
                    SourceLine(Icons.Outlined.BarChart, stringResource(MR.strings.tsz_source_health_history)) {
                        HealthHistory(health, today)
                    }
                }
            }
        }
        if (options) SourceActions(source) { options = false }
    }
}

@Composable
private fun SourceLine(
    icon: ImageVector,
    label: String,
    onClick: (() -> Unit)? = null,
    end: @Composable () -> Unit,
) {
    val tokens = TsuzukiTheme.tokens
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = tokens.dotOn)
        Text(
            tsuzukiMenuLabel(label),
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = tokens.dotOn,
        )
        end()
    }
}

@Composable
private fun moveCount(count: Int, anime: Boolean, action: Boolean): String {
    val resource = when {
        anime && action -> R.plurals.tsz_health_move_anime
        action -> R.plurals.tsz_health_move_books
        anime -> R.plurals.tsz_health_anime_count
        else -> R.plurals.tsz_health_book_count
    }
    return pluralStringResource(resource, count, count)
}

@Composable
private fun failureReason(failure: SourceHealthFailure): String = when (failure.kind) {
    SourceHealthError.HTTP -> when (val code = failure.httpCode) {
        404 -> androidString(R.string.tsz_health_page_missing)
        null -> androidString(R.string.tsz_health_no_answer)
        else -> stringResource(MR.strings.tsz_source_health_http, code)
    }
    SourceHealthError.CLOUDFLARE -> androidString(R.string.tsz_health_person_title)
    SourceHealthError.TIMEOUT, SourceHealthError.NETWORK -> androidString(R.string.tsz_health_no_answer)
}

@Composable
internal fun SourceHealthStatus.label(): String = stringResource(
    when (this) {
        SourceHealthStatus.WORKING -> MR.strings.tsz_source_health_working
        SourceHealthStatus.SLOW -> MR.strings.tsz_source_health_slow
        SourceHealthStatus.DOWN -> MR.strings.tsz_source_health_down
        SourceHealthStatus.UNKNOWN -> MR.strings.tsz_source_health_unknown
    },
)

@Composable
internal fun SourceHealthStatus.color(): Color {
    val tokens = TsuzukiTheme.tokens
    return when (this) {
        SourceHealthStatus.WORKING -> tokens.sourceWorking
        SourceHealthStatus.SLOW -> tokens.sourceSlow
        SourceHealthStatus.DOWN -> tokens.sourceDown
        SourceHealthStatus.UNKNOWN -> tokens.mutedText
    }
}
