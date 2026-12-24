package eu.kanade.presentation.tsuzuki.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.theme.tsuzuki.TsuzukiStyle
import eu.kanade.presentation.theme.tsuzuki.TsuzukiTheme
import eu.kanade.presentation.theme.tsuzuki.tsuzukiBackground
import eu.kanade.presentation.theme.tsuzuki.tsuzukiMenuLabel
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.relativeTimeSpanString
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.source.rateLimitBaseUrl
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import tachiyomi.core.common.tsuzuki.SourceHealthRequest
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
internal fun SourceHealthDot(sourceId: Long) {
    val status = rememberSourceHealthRecords()[SourceHealthRequest(sourceId)]?.status(LocalDate.now().toEpochDay())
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

internal data class TsuzukiSourceHealthScreen(private val media: BrowseMedia? = null) : Screen() {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val tokens = TsuzukiTheme.tokens
        val sources = rememberHealthSources(media)
        val records = rememberSourceHealthRecords()
        val (books, anime) = rememberHealthCounts()
        val today = LocalDate.now().toEpochDay()
        val statuses = remember(sources, records, today) {
            sources.associateWith { records[it.catalogue.healthKey()]?.status(today) ?: SourceHealthStatus.UNKNOWN }
        }
        val counts = remember(statuses) { statuses.values.groupingBy { it }.eachCount() }
        var filter by rememberSaveable { mutableStateOf<SourceHealthStatus?>(null) }
        val visible = remember(statuses, filter) {
            statuses.filterValues { filter == null || it == filter }.keys.toList()
        }
        Column(Modifier.fillMaxSize().tsuzukiBackground(tokens).statusBarsPadding().padding(horizontal = 12.dp)) {
            BrowsePageHeader(stringResource(MR.strings.tsz_source_health), onBack = { navigator.pop() })
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item("status-counts") {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(SourceHealthStatus.DOWN, SourceHealthStatus.SLOW, SourceHealthStatus.WORKING).forEach {
                            HealthCountTile(it, counts[it] ?: 0, filter == it, Modifier.weight(1f)) {
                                filter = it.takeUnless { filter == it }
                            }
                        }
                    }
                }
                if (sources.isNotEmpty()) {
                    item("overview") {
                        FlowRow(
                            Modifier.fillMaxWidth().then(tsuzukiGroupedTile(true, true)).padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            sources.forEach {
                                val status = statuses.getValue(it)
                                val label = "${it.catalogue.name} · ${status.label()}"
                                Box(Modifier.semantics { contentDescription = label }) {
                                    HealthMark(status, announce = false)
                                }
                            }
                        }
                    }
                }
                items(visible, key = { "${it.media}/${it.catalogue.id}" }) { entry ->
                    val source = entry.catalogue
                    val health = records[source.healthKey()] ?: SourceHealth()
                    val count = if (source.anime != null) anime[source.id] ?: 0 else books[source.id]?.toInt() ?: 0
                    HealthSourceRow(source.name, health, today, count, source.anime != null) {
                        navigator.push(SourceDownScreen(entry.media, source.id))
                    }
                }
                item("explanation") {
                    Text(
                        androidString(R.string.tsz_health_explainer),
                        Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.mutedText,
                    )
                }
            }
        }
    }
}

@Composable
private fun HealthCountTile(
    status: SourceHealthStatus,
    count: Int,
    active: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val tokens = TsuzukiTheme.tokens
    val shape = RoundedCornerShape(20.dp)
    val outline = if (active) Modifier.border(1.dp, tokens.dotOn, shape) else Modifier
    Column(
        modifier.clip(shape).background(tokens.tile).then(outline)
            .semantics { selected = active }.clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 68.dp).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HealthMark(status, announce = false)
            Text(
                tsuzukiMenuLabel(status.label()),
                style = MaterialTheme.typography.labelSmall,
                color = tokens.mutedText,
            )
        }
        Text(count.toString(), style = MaterialTheme.typography.headlineMedium, color = status.color())
    }
}

@Composable
private fun HealthSourceRow(
    name: String,
    health: SourceHealth,
    today: Long,
    count: Int,
    anime: Boolean,
    onOpen: () -> Unit,
) {
    val tokens = TsuzukiTheme.tokens
    val status = health.status(today)
    val detail = health.lastError?.takeIf { status == SourceHealthStatus.DOWN }?.let { failureReason(it) }
        ?: status.label()
    FlowRow(
        Modifier.fillMaxWidth().then(tsuzukiGroupedTile(true, true)).heightIn(min = 50.dp)
            .clickable(role = Role.Button, onClick = onOpen).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Column(Modifier.padding(end = 6.dp)) {
            Text(tsuzukiMenuLabel(name), style = MaterialTheme.typography.titleSmall, color = tokens.dotOn)
            val counts = if (count > 0) moveCount(count, anime, action = false) else null
            Text(
                listOfNotNull(detail, counts).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.mutedText,
            )
        }
        HealthHistory(health, today)
    }
}

@Composable
private fun HealthHistory(health: SourceHealth, today: Long) {
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale) }
    Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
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
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(tokens.sourceDown.copy(alpha = 0.12f)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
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
        val model = viewModel<BrowsePreviewViewModel>()
        val cache by model.cache.entries.collectAsState()
        val scope = rememberCoroutineScope()
        val today = LocalDate.now().toEpochDay()
        if (source == null) {
            BrowsePageHeader(stringResource(MR.strings.tsz_source_health), onBack = { navigator.pop() })
            return
        }
        val health = records[source.healthKey()] ?: SourceHealth()
        val down = health.status(today) == SourceHealthStatus.DOWN
        val key = PreviewKey(media, sourceId, false)
        val count = if (media == BrowseMedia.ANIME) anime[sourceId] ?: 0 else books[sourceId]?.toInt() ?: 0
        Column(Modifier.fillMaxSize().tsuzukiBackground(tokens).statusBarsPadding().padding(horizontal = 12.dp)) {
            BrowsePageHeader(source.name, onBack = { navigator.pop() })
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (down) {
                    item("outage") {
                        SourceUnavailableCard(source, health, !downloadedOnly && cache[key]?.loading != true) {
                            scope.launch { model.load(key, source, next = false, retry = true) }
                        }
                    }
                }
                if (count > 0) {
                    item("move") {
                        BrowseDirectoryRow(
                            moveCount(count, media == BrowseMedia.ANIME, action = true),
                            onClick = {
                                if (media == BrowseMedia.ANIME) {
                                    context.startActivity(AnimeMigrationActivity.fromSource(context, sourceId))
                                } else {
                                    navigator.push(MigrateMangaScreen(sourceId))
                                }
                            },
                        )
                    }
                }
                item("history") {
                    Row(
                        Modifier.fillMaxWidth().then(tsuzukiGroupedTile(true, true)).padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            tsuzukiMenuLabel(stringResource(MR.strings.tsz_source_health_history)),
                            color = tokens.dotOn,
                        )
                        HealthHistory(health, today)
                    }
                }
            }
        }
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
private fun SourceHealthStatus.color(): Color {
    val tokens = TsuzukiTheme.tokens
    return when (this) {
        SourceHealthStatus.WORKING -> tokens.sourceWorking
        SourceHealthStatus.SLOW -> tokens.sourceSlow
        SourceHealthStatus.DOWN -> tokens.sourceDown
        SourceHealthStatus.UNKNOWN -> tokens.mutedText
    }
}

@Composable
internal fun HealthMark(status: SourceHealthStatus, announce: Boolean = true) {
    val label = status.label()
    Text(
        when (status) {
            SourceHealthStatus.DOWN -> "×"
            SourceHealthStatus.SLOW -> "◐"
            SourceHealthStatus.WORKING -> "●"
            SourceHealthStatus.UNKNOWN -> "–"
        },
        Modifier.padding(horizontal = 2.dp).then(
            if (announce) Modifier.semantics { contentDescription = label } else Modifier,
        ),
        style = MaterialTheme.typography.labelMedium,
        color = status.color(),
    )
}
