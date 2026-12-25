package eu.kanade.tachiyomi.data.backup.restore

import android.content.Context
import android.net.Uri
import eu.kanade.tachiyomi.data.backup.BackupNotifier
import eu.kanade.tachiyomi.data.backup.BackupProtoMigration
import eu.kanade.tachiyomi.data.backup.BackupProtoReader
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupExtensionStore
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BackupSource
import eu.kanade.tachiyomi.data.backup.models.BackupSourcePreferences
import eu.kanade.tachiyomi.data.backup.models.isBackupSourceName
import eu.kanade.tachiyomi.data.backup.restore.restorers.CategoriesRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.ExtensionStoreRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.MangaRestorer
import eu.kanade.tachiyomi.data.backup.restore.restorers.PreferenceRestorer
import eu.kanade.tachiyomi.data.download.DownloadCache
import eu.kanade.tachiyomi.tsuzuki.anime.TsuzukiAnime
import eu.kanade.tachiyomi.tsuzuki.anime.backup.AnimeBackupFormat
import eu.kanade.tachiyomi.tsuzuki.anime.backup.AnimeBackupStore
import eu.kanade.tachiyomi.tsuzuki.anime.backup.AnimeBackupSummary
import eu.kanade.tachiyomi.tsuzuki.anime.backup.withLocalAnimeShelves
import eu.kanade.tachiyomi.util.system.createFileInCacheDir
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.serialization.protobuf.ProtoBuf
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.Database
import tachiyomi.domain.manga.interactor.GetLibraryManga
import tachiyomi.domain.source.repository.StubSourceRepository
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.MR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch

@OptIn(ExperimentalAtomicApi::class)
class BackupRestorer(
    private val context: Context,
    private val notifier: BackupNotifier,
    private val isSync: Boolean,

    private val database: Database = Injekt.get(),
    private val categoriesRestorer: CategoriesRestorer = CategoriesRestorer(),
    private val preferenceRestorer: PreferenceRestorer = PreferenceRestorer(context),
    private val extensionStoreRestorer: ExtensionStoreRestorer = ExtensionStoreRestorer(),
    private val mangaRestorer: MangaRestorer = MangaRestorer(),
    private val parser: ProtoBuf = Injekt.get(),
    private val getLibraryManga: GetLibraryManga = Injekt.get(),
    private val sourceManager: SourceManager = Injekt.get(),
    private val stubSourceRepository: StubSourceRepository = Injekt.get(),
) {

    companion object {
        private const val NOTIFY_INTERVAL = 25
    }

    private var restoreAmount = 0
    private val restoreProgress = AtomicInt(0)
    private val errors = Collections.synchronizedList(mutableListOf<Pair<Date, String>>())
    private val restoredMangaIds = mutableListOf<Long>()

    /**
     * Mapping of source ID to source name from backup data
     */
    private var sourceMapping: Map<Long, String> = emptyMap()

    suspend fun restore(uri: Uri, options: RestoreOptions) {
        val startTime = System.currentTimeMillis()

        restoreFromFile(uri, options)

        if (options.libraryEntries && restoredMangaIds.isNotEmpty()) {
            try {
                getLibraryManga.refreshForcedScoped(restoredMangaIds.distinct())
            } catch (_: Exception) {
            }
        } else if (options.libraryEntries || options.categories) {
            try {
                getLibraryManga.refreshForced()
            } catch (_: Exception) {
            }
        }

        // Invalidate download cache to ensure UI reflects any restored downloads
        if (options.libraryEntries) {
            try {
                Injekt.get<DownloadCache>().invalidateCache()
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Failed to invalidate download cache after restore" }
            }
        }

        val time = System.currentTimeMillis() - startTime

        val logFile = writeErrorLog()

        notifier.showRestoreComplete(
            time,
            errors.size,
            logFile.parent,
            logFile.name,
            isSync,
        )
    }

    private suspend fun restoreFromFile(uri: Uri, options: RestoreOptions) {
        val summary = readBackupSummary(uri)

        // Store source mapping for error messages
        sourceMapping = summary.backupSources.associate { it.sourceId to it.name }

        if (options.libraryEntries) {
            restoreAmount += summary.mangaCount
            if (options.includeAnime) restoreAmount += summary.anime.count
        }
        if (options.categories) {
            restoreAmount += 1
        }
        if (options.appSettings) {
            restoreAmount += 1
        }
        if (options.extensionStores) {
            restoreAmount += summary.backupExtensionStores.size
        }
        if (options.sourceSettings) {
            restoreAmount += 1
        }

        coroutineScope {
            // Categories MUST be restored before preferences because preference restoration
            // maps backup category IDs → current DB category IDs by name.  Running both
            // concurrently causes restoreAppPreferences to see an empty categories table.
            val categoriesJob = if (options.categories) {
                restoreCategories(summary.backupCategories)
            } else {
                null
            }
            categoriesJob?.join()

            if (options.appSettings) {
                val preferences = if (TsuzukiAnime.inBackups) {
                    val create = options.categories && options.includeAnime
                    val shelfIds = AnimeBackupStore(database).restoreCategories(summary.anime.shelves, create)
                    summary.backupPreferences.withLocalAnimeShelves(shelfIds, Injekt.get())
                } else {
                    summary.backupPreferences
                }
                restoreAppPreferences(preferences, summary.backupCategories.takeIf { options.categories })
            }
            if (options.sourceSettings) {
                restoreSourcePreferences(summary.backupSourcePreferences)
            }
            if (options.libraryEntries) {
                // The database has one writer, so books and shows at once would only wait for each other.
                restoreMangaStream(uri, if (options.categories) summary.backupCategories else emptyList(), options)
                    .join()
            }
            if (TsuzukiAnime.inBackups && options.includeAnime && summary.anime.format != null) {
                restoreAnimeStream(uri, summary.anime, options)
            }
            if (options.extensionStores) {
                restoreExtensionStores(summary.backupExtensionStores)
            }

            // TODO: optionally trigger online library + tracker update
        }
    }

    private suspend fun readBackupSummary(uri: Uri): BackupSummary {
        val backupCategories = mutableListOf<BackupCategory>()
        val backupSources = mutableListOf<BackupSource>()
        val backupPreferences = mutableListOf<BackupPreference>()
        val backupSourcePreferences = mutableListOf<BackupSourcePreferences>()
        val extensionStoreFields = mutableListOf<ByteArray>()
        val legacyStoreFields = mutableListOf<ByteArray>()
        val anime = AnimeBackupSummary()
        var mangaCount = 0

        val reader = BackupProtoReader(context)
        reader.read(uri) { fieldNumber, data ->
            when (fieldNumber) {
                1 -> mangaCount++
                2 -> backupCategories.add(parser.decodeFromByteArray(BackupCategory.serializer(), data))
                101 -> backupSources.add(parser.decodeFromByteArray(BackupSource.serializer(), data))
                104 -> backupPreferences.add(parser.decodeFromByteArray(BackupPreference.serializer(), data))
                105 -> backupSourcePreferences.add(
                    parser.decodeFromByteArray(BackupSourcePreferences.serializer(), data),
                )
                106 -> extensionStoreFields.add(data)
                108 -> if (TsuzukiAnime.inBackups) legacyStoreFields.add(data)
                else -> if (TsuzukiAnime.inBackups) anime.record(fieldNumber, data, parser)
            }
        }
        val stores = if (anime.format == AnimeBackupFormat.LEGACY_ANIYOMI) legacyStoreFields else extensionStoreFields

        return BackupSummary(
            mangaCount = mangaCount,
            backupCategories = backupCategories,
            backupSources = backupSources,
            backupPreferences = backupPreferences,
            backupSourcePreferences = backupSourcePreferences,
            backupExtensionStores = stores.map { bytes ->
                val migrated = BackupProtoMigration.migrateExtensionStore(bytes)
                parser.decodeFromByteArray(BackupExtensionStore.serializer(), migrated)
            },
            anime = anime,
        )
    }

    private fun CoroutineScope.restoreAnimeStream(
        uri: Uri,
        summary: AnimeBackupSummary,
        options: RestoreOptions,
    ) = launch {
        val reader = BackupProtoReader(context)
        AnimeBackupStore(database).restore(
            summary = summary,
            parser = parser,
            includeEntries = options.libraryEntries,
            includeCategories = options.categories,
            read = { callback -> reader.read(uri, callback) },
            onEntry = { title, error ->
                val label = title ?: context.stringResource(MR.strings.tsz_anime_media)
                if (error != null) errors.add(Date() to "$label: ${error.message}")
                val progress = restoreProgress.incrementAndFetch()
                if (progress % NOTIFY_INTERVAL == 0 || progress == restoreAmount) {
                    notifier.showRestoreProgress(label, progress, restoreAmount, isSync)
                }
            },
        )
    }

    private fun CoroutineScope.restoreMangaStream(
        uri: Uri,
        backupCategories: List<BackupCategory>,
        options: RestoreOptions,
    ) = launch {
        val reader = BackupProtoReader(context)
        val checkedSources = mutableSetOf<Long>()
        reader.read(uri) { fieldNumber, data ->
            if (fieldNumber != 1) return@read
            ensureActive()

            val backupManga = try {
                parser.decodeFromByteArray(BackupManga.serializer(), BackupProtoMigration.migrateManga(data))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errors.add(Date() to context.stringResource(MR.strings.tsz_restore_damaged, "${e.message}"))
                null
            }
            if (backupManga != null && (if (backupManga.isNovel) options.includeNovels else options.includeManga)) {
                try {
                    restoredMangaIds.add(mangaRestorer.restore(backupManga, backupCategories))
                    if (backupManga.source !in checkedSources) {
                        restoreSourceName(backupManga)
                        checkedSources.add(backupManga.source)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val sourceName = sourceMapping[backupManga.source] ?: backupManga.source.toString()
                    errors.add(Date() to "${backupManga.title} [$sourceName]: ${e.message}")
                }
            }

            val progress = restoreProgress.incrementAndFetch()
            if (progress % NOTIFY_INTERVAL == 0 || progress == restoreAmount) {
                notifier.showRestoreProgress(backupManga?.title.orEmpty(), progress, restoreAmount, isSync)
            }
        }
    }

    private suspend fun restoreSourceName(manga: BackupManga) {
        val name = sourceMapping[manga.source]?.takeIf { it.isBackupSourceName() } ?: return
        if (sourceManager.get(manga.source) != null || stubSourceRepository.getStubSource(manga.source) != null) return

        stubSourceRepository.upsertStubSource(manga.source, lang = "", name = name, isNovel = manga.isNovel)
    }

    private data class BackupSummary(
        val mangaCount: Int,
        val backupCategories: List<BackupCategory>,
        val backupSources: List<BackupSource>,
        val backupPreferences: List<BackupPreference>,
        val backupSourcePreferences: List<BackupSourcePreferences>,
        val backupExtensionStores: List<BackupExtensionStore>,
        val anime: AnimeBackupSummary,
    )

    private fun CoroutineScope.restoreCategories(backupCategories: List<BackupCategory>) = launch {
        ensureActive()
        categoriesRestorer(backupCategories)

        val progress = restoreProgress.incrementAndFetch()
        notifier.showRestoreProgress(
            context.stringResource(MR.strings.categories),
            progress,
            restoreAmount,
            isSync,
        )
    }

    private fun CoroutineScope.restoreAppPreferences(
        preferences: List<BackupPreference>,
        categories: List<BackupCategory>?,
    ) = launch {
        ensureActive()
        preferenceRestorer.restoreApp(
            preferences,
            categories,
        )

        val progress = restoreProgress.incrementAndFetch()
        notifier.showRestoreProgress(
            context.stringResource(MR.strings.app_settings),
            progress,
            restoreAmount,
            isSync,
        )
    }

    private fun CoroutineScope.restoreSourcePreferences(preferences: List<BackupSourcePreferences>) = launch {
        ensureActive()
        preferenceRestorer.restoreSource(preferences)

        val progress = restoreProgress.incrementAndFetch()
        notifier.showRestoreProgress(
            context.stringResource(MR.strings.source_settings),
            progress,
            restoreAmount,
            isSync,
        )
    }

    private fun CoroutineScope.restoreExtensionStores(
        backupExtensionStores: List<BackupExtensionStore>,
    ) = launch {
        backupExtensionStores
            .chunked(100)
            .forEach { chunk ->
                database.transaction {
                    chunk.forEach {
                        ensureActive()

                        try {
                            extensionStoreRestorer(it)
                        } catch (e: Exception) {
                            errors.add(
                                Date() to
                                    context.stringResource(MR.strings.tsz_restore_repo_failed, it.name, "${e.message}"),
                            )
                        }

                        restoreProgress.incrementAndFetch()
                    }
                }
                notifier.showRestoreProgress(
                    context.stringResource(MR.strings.extensionStores),
                    restoreProgress.load(),
                    restoreAmount,
                    isSync,
                )
            }
    }

    private fun writeErrorLog(): File {
        try {
            if (errors.isNotEmpty()) {
                val file = context.createFileInCacheDir("tsundoku_restore_error.txt")
                val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault())

                file.bufferedWriter().use { out ->
                    errors.forEach { (date, message) ->
                        out.write("[${sdf.format(date)}] $message\n")
                    }
                }
                return file
            }
        } catch (_: Exception) {
            // Empty
        }
        return File("")
    }
}
