package eu.kanade.tachiyomi.data.backup

import android.content.Context
import android.net.Uri
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupExtensionStore
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BackupSource
import eu.kanade.tachiyomi.data.backup.models.BackupSourcePreferences
import eu.kanade.tachiyomi.data.backup.models.isBackupSourceName
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.tsuzuki.anime.TsuzukiAnime
import eu.kanade.tachiyomi.tsuzuki.anime.backup.AnimeBackupEntry
import eu.kanade.tachiyomi.tsuzuki.anime.backup.AnimeBackupFormat
import eu.kanade.tachiyomi.tsuzuki.anime.backup.AnimeBackupSummary
import eu.kanade.tachiyomi.tsuzuki.anime.extension.AnimeExtensionLoader
import eu.kanade.tachiyomi.tsuzuki.anime.extension.AnimeLoadResult
import eu.kanade.tachiyomi.tsuzuki.backup.isBackupField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.protobuf.ProtoBuf
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.MR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.IOException

class BackupFileValidator(
    private val context: Context,

    private val sourceManager: SourceManager = Injekt.get(),
    private val trackerManager: TrackerManager = Injekt.get(),
    private val parser: ProtoBuf = Injekt.get(),
) {

    /**
     * Checks for critical backup file data.
     *
     * @param skipDamaged count a book or anime that can't be read instead of refusing the file, as a restore skips it.
     * @return File contents and missing sources or trackers from the same streaming pass.
     */
    suspend fun validate(uri: Uri, skipDamaged: Boolean = false): Results {
        val backupSources = mutableListOf<BackupSource>()
        val trackerIds = mutableSetOf<Long>()
        var books = 0
        var shelves = 0
        var historyEntries = 0L
        val anime = AnimeBackupSummary()
        val animeTrackers = mutableMapOf<AnimeBackupFormat, MutableSet<Long>>()
        val animeCounts = mutableMapOf<AnimeBackupFormat, AnimeContents>()
        val reader = BackupProtoReader(context)
        var recognised = false
        var damaged = 0

        fun <T : Any> entryOrNull(decode: () -> T): T? = try {
            decode()
        } catch (e: Exception) {
            if (!skipDamaged) throw e
            damaged++
            null
        }

        reader.read(uri) { fieldNumber, data ->
            // A book has to be readable first: any other file can have a field with this number.
            if (fieldNumber != 1 && isBackupField(fieldNumber)) recognised = true
            when (fieldNumber) {
                1 -> {
                    val manga = entryOrNull {
                        parser.decodeFromByteArray(BackupManga.serializer(), BackupProtoMigration.migrateManga(data))
                    } ?: return@read
                    recognised = true
                    manga.tracking.forEach { trackerIds.add(it.syncId.toLong()) }
                    books++
                    historyEntries += manga.history.size
                }
                2 -> {
                    parser.decodeFromByteArray(BackupCategory.serializer(), data)
                    shelves++
                }
                101 -> {
                    val source = parser.decodeFromByteArray(BackupSource.serializer(), data)
                    backupSources.add(source)
                }
                104 -> parser.decodeFromByteArray(BackupPreference.serializer(), data)
                105 -> parser.decodeFromByteArray(BackupSourcePreferences.serializer(), data)
                106 -> parser.decodeFromByteArray(BackupExtensionStore.serializer(), data)
                else -> if (TsuzukiAnime.inBackups) {
                    anime.record(fieldNumber, data, parser)
                    AnimeBackupFormat.entries.firstOrNull { it.entries == fieldNumber }?.let { format ->
                        recognised = true
                        val entry = entryOrNull {
                            parser.decodeFromByteArray(AnimeBackupEntry.serializer(), data)
                        } ?: return@let
                        entry.tracks.mapTo(animeTrackers.getOrPut(format, ::mutableSetOf)) { it.service }
                        val counts = animeCounts[format] ?: AnimeContents()
                        animeCounts[format] = counts.copy(
                            entries = counts.entries + 1,
                            historyEntries = counts.historyEntries + entry.history.size,
                        )
                    }
                    AnimeBackupFormat.entries.firstOrNull { it.categories == fieldNumber }?.let { format ->
                        recognised = true
                        val counts = animeCounts[format] ?: AnimeContents()
                        animeCounts[format] = counts.copy(shelves = counts.shelves + 1)
                    }
                }
            }
        }
        if (!recognised) throw IOException(context.stringResource(MR.strings.invalid_backup_file_unknown))

        val sources = backupSources.associate { it.sourceId to it.name }
        val missingBookSources = sources
            .filter { sourceManager.get(it.key) == null }
            .map { (id, name) ->
                if (name.isBackupSourceName()) name else sourceManager.getOrStub(id).toString()
            }
        val missingAnimeSources = if (anime.sourceNames.isEmpty()) {
            emptyList()
        } else {
            val installedIds = withContext(Dispatchers.IO) {
                AnimeExtensionLoader.loadExtensions(context).filterIsInstance<AnimeLoadResult.Success>()
                    .flatMap { it.extension.sources }.mapTo(hashSetOf()) { it.id }
            }
            anime.sourceNames.filter { it.id !in installedIds }.map { it.name.ifBlank { it.id.toString() } }
        }

        trackerIds +=
            animeTrackers[anime.format].orEmpty().filter {
                it == trackerManager.myAnimeList.id ||
                    it == trackerManager.aniList.id
            }
        val missingTrackers = trackerIds
            .mapNotNull { trackerManager.get(it) }
            .filter { !it.isLoggedIn }
            .map { it.name }
            .sorted()

        val missingSources = (missingBookSources + missingAnimeSources).distinct().sorted()
        // AP-20: the anime the restore will actually use (the format AnimeBackupSummary picked).
        val animeContents = animeCounts[anime.format] ?: AnimeContents()
        val fromAniyomi = anime.format != null && anime.format != AnimeBackupFormat.TSUZUKI // AY8 preview badge
        return Results(
            missingSources,
            missingTrackers,
            Contents(books, shelves, historyEntries, animeContents, fromAniyomi, damaged),
        )
    }

    data class Results(
        val missingSources: List<String>,
        val missingTrackers: List<String>,
        val contents: Contents,
    )

    data class Contents(
        val books: Int,
        val shelves: Int,
        val historyEntries: Long,
        val anime: AnimeContents = AnimeContents(),
        val fromAniyomi: Boolean = false,
        val damaged: Int = 0,
    )

    data class AnimeContents(val entries: Int = 0, val shelves: Int = 0, val historyEntries: Long = 0)
}
