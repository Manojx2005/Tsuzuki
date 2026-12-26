package eu.kanade.tachiyomi.tsuzuki.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.driver.jdbc.JdbcCursor
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import tachiyomi.data.Database

/**
 * Upgrades filled databases exactly as the releases shipped them. The files in `database/` are frozen: never regenerate
 * or edit one to make a migration pass. When a release changes the schema, add a file for it and a line to [RELEASES].
 */
class ReleasedDatabaseUpgradeTest {
    @ParameterizedTest
    @MethodSource("releases")
    fun `everything a person saved in a release survives`(release: String) = upgrade(release) { driver, before ->
        KEPT.forEach { query -> assertEquals(before.getValue(query), driver.rows(query), query) }
        assertEquals(listOf(listOf("ok")), driver.rows("PRAGMA integrity_check"))
        assertTrue(driver.rows("PRAGMA foreign_key_check").isEmpty())
    }

    @ParameterizedTest
    @MethodSource("releases")
    fun `an upgraded database has the layout of a new install`(release: String) = upgrade(release) { driver, _ ->
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { fresh ->
            Database.Schema.create(fresh).await()
            assertEquals(fresh.layout(), driver.layout())
        }
    }

    private fun upgrade(
        release: String,
        check: suspend (JdbcSqliteDriver, Map<String, List<List<String?>>>) -> Unit,
    ) = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            val script = checkNotNull(javaClass.getResource("/database/$release.sql")).readText()
            script.replace("\r\n", "\n").split("\n-- next\n").forEach { driver.execute(null, it, 0).await() }
            val before = KEPT.associateWith { driver.rows(it) }
            before.forEach { (query, rows) -> assertTrue(rows.isNotEmpty(), query) }
            Database.Schema.migrate(driver, RELEASES.getValue(release), Database.Schema.version).await()
            check(driver, before)
        }
    }

    /** Columns by name, because an added column comes last after an upgrade; then every index, trigger and view. */
    private suspend fun JdbcSqliteDriver.layout(): Set<List<String?>> {
        val tables = rows("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'").flatten()
        val columns = tables.flatMap { table ->
            rows("SELECT '$table', name, type, \"notnull\", dflt_value, pk FROM pragma_table_info('$table')")
        }
        val others = rows("SELECT type, name, tbl_name, sql FROM sqlite_master WHERE type != 'table'").map { row ->
            row.map { it?.replace(Regex("\\s+"), " ")?.trim() }
        }
        return (columns + others).toSet()
    }

    private suspend fun JdbcSqliteDriver.rows(query: String): List<List<String?>> = executeQuery(
        identifier = null,
        sql = query,
        mapper = { cursor ->
            val columns = (cursor as JdbcCursor).resultSet.metaData.columnCount
            QueryResult.Value(
                buildList { while (cursor.next().value) add(List(columns) { cursor.getString(it) }) },
            )
        },
        parameters = 0,
    ).await()

    companion object {
        /** `Database.Schema.version` of each release that changed the schema: its last migration plus one. */
        private val RELEASES = mapOf("0.2.6" to 40L, "0.2.7" to 42L)

        @JvmStatic
        fun releases() = RELEASES.keys

        /** What would be missed. A migration that changes one of these on purpose has to say so here. */
        private val KEPT = listOf(
            """
            SELECT _id, source, url, author, genre, title, status, thumbnail_url, favorite, viewer, chapter_flags,
                date_added, notes, is_novel, total_count, read_count, bookmark_count, last_read FROM mangas ORDER BY _id
            """,
            """
            SELECT _id, manga_id, url, name, scanlator, read, bookmark, last_page_read, chapter_number, source_order,
                date_fetch, date_upload FROM chapters ORDER BY _id
            """,
            "SELECT chapter_id, last_read, time_read FROM history ORDER BY chapter_id",
            "SELECT _id, name, sort, flags, content_type FROM categories ORDER BY _id",
            "SELECT manga_id, category_id FROM mangas_categories ORDER BY manga_id, category_id",
            """
            SELECT manga_id, sync_id, remote_id, library_id, last_chapter_read, total_chapters, status, score,
                remote_url, start_date, finish_date, private FROM manga_sync ORDER BY manga_id, sync_id
            """,
            "SELECT manga_id, scanlator FROM excluded_scanlators ORDER BY manga_id, scanlator",
            "SELECT index_url, name, signing_key, is_legacy, media FROM extension_store ORDER BY index_url",
            "SELECT _id, lang, name, is_novel, is_js FROM sources ORDER BY _id",
            """
            SELECT _id, source, url, title, status, thumbnail_url, favorite, episode_flags, date_added, notes,
                total_count, seen_count, bookmark_count, last_seen FROM animes ORDER BY _id
            """,
            """
            SELECT _id, anime_id, url, name, scanlator, seen, bookmark, last_second_seen, total_seconds,
                episode_number, source_order, date_fetch, date_upload FROM episodes ORDER BY _id
            """,
            "SELECT episode_id, last_seen, time_watched FROM anime_history ORDER BY episode_id",
            "SELECT _id, name, sort, flags FROM anime_categories ORDER BY _id",
            "SELECT anime_id, category_id FROM animes_categories ORDER BY anime_id, category_id",
            """
            SELECT anime_id, sync_id, remote_id, library_id, last_episode_seen, total_episodes, status, score,
                remote_url, start_date, finish_date, private, mal_id FROM anime_sync ORDER BY anime_id, sync_id
            """,
            "SELECT episode_id, epoch_day, seconds FROM anime_watch_days ORDER BY episode_id, epoch_day",
            "SELECT _id, lang, name FROM anime_sources ORDER BY _id",
        ).map(String::trimIndent)
    }
}
