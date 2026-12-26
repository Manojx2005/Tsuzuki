CREATE TABLE anime_categories(
    _id INTEGER NOT NULL PRIMARY KEY,
    name TEXT NOT NULL,
    sort INTEGER NOT NULL,
    flags INTEGER NOT NULL
)
-- next
CREATE TABLE anime_history(
    _id INTEGER NOT NULL PRIMARY KEY,
    episode_id INTEGER NOT NULL UNIQUE,
    last_seen INTEGER,
    time_watched INTEGER NOT NULL DEFAULT 0,
    FOREIGN KEY(episode_id) REFERENCES episodes (_id)
    ON DELETE CASCADE
)
-- next
CREATE TABLE anime_sources(
    _id INTEGER NOT NULL PRIMARY KEY,
    lang TEXT NOT NULL,
    name TEXT NOT NULL
)
-- next
CREATE TABLE anime_sync(
    _id INTEGER NOT NULL PRIMARY KEY,
    anime_id INTEGER NOT NULL,
    sync_id INTEGER NOT NULL,
    remote_id INTEGER NOT NULL,
    library_id INTEGER,
    title TEXT NOT NULL,
    last_episode_seen REAL NOT NULL,
    total_episodes INTEGER NOT NULL,
    status INTEGER NOT NULL,
    score REAL NOT NULL,
    remote_url TEXT NOT NULL,
    start_date INTEGER NOT NULL,
    finish_date INTEGER NOT NULL,
    private INTEGER DEFAULT 0 NOT NULL,
    mal_id INTEGER,
    UNIQUE (anime_id, sync_id) ON CONFLICT REPLACE,
    FOREIGN KEY(anime_id) REFERENCES animes (_id)
    ON DELETE CASCADE
)
-- next
CREATE TABLE anime_watch_days (
    episode_id INTEGER NOT NULL REFERENCES episodes (_id) ON DELETE CASCADE,
    epoch_day INTEGER NOT NULL,
    seconds INTEGER NOT NULL CHECK(seconds > 0),
    PRIMARY KEY (episode_id, epoch_day)
)
-- next
CREATE TABLE animes(
    _id INTEGER NOT NULL PRIMARY KEY,
    source INTEGER NOT NULL,
    url TEXT NOT NULL,
    artist TEXT,
    author TEXT,
    description TEXT,
    genre TEXT,
    title TEXT NOT NULL,
    alternative_titles TEXT,
    status INTEGER NOT NULL,
    thumbnail_url TEXT,
    background_url TEXT,
    favorite INTEGER NOT NULL,
    last_update INTEGER,
    next_update INTEGER,
    initialized INTEGER NOT NULL,
    viewer INTEGER NOT NULL,
    episode_flags INTEGER NOT NULL,
    cover_last_modified INTEGER NOT NULL,
    background_last_modified INTEGER NOT NULL DEFAULT 0,
    date_added INTEGER NOT NULL,
    update_strategy INTEGER NOT NULL DEFAULT 0,
    calculate_interval INTEGER DEFAULT 0 NOT NULL,
    last_modified_at INTEGER NOT NULL DEFAULT 0,
    favorite_modified_at INTEGER,
    version INTEGER NOT NULL DEFAULT 0,
    is_syncing INTEGER NOT NULL DEFAULT 0,
    notes TEXT NOT NULL DEFAULT "",
    fetch_type INTEGER NOT NULL DEFAULT 1,
    parent_id INTEGER,
    season_flags INTEGER NOT NULL DEFAULT 0,
    season_number REAL NOT NULL DEFAULT -1,
    season_source_order INTEGER NOT NULL DEFAULT 0,
    -- Aggregate columns maintained by episode and history triggers.
    total_count INTEGER NOT NULL DEFAULT 0,
    seen_count INTEGER NOT NULL DEFAULT 0,
    latest_upload INTEGER NOT NULL DEFAULT 0,
    episode_fetched_at INTEGER NOT NULL DEFAULT 0,
    last_seen INTEGER NOT NULL DEFAULT 0,
    bookmark_count INTEGER NOT NULL DEFAULT 0,
    memo BLOB NOT NULL DEFAULT '{}'
)
-- next
CREATE TABLE animes_categories(
    _id INTEGER NOT NULL PRIMARY KEY,
    anime_id INTEGER NOT NULL,
    category_id INTEGER NOT NULL,
    FOREIGN KEY(category_id) REFERENCES anime_categories (_id)
    ON DELETE CASCADE,
    FOREIGN KEY(anime_id) REFERENCES animes (_id)
    ON DELETE CASCADE
)
-- next
CREATE TABLE categories(
    _id INTEGER NOT NULL PRIMARY KEY,
    name TEXT NOT NULL,
    sort INTEGER NOT NULL,
    flags INTEGER NOT NULL,
    content_type INTEGER NOT NULL DEFAULT 0
)
-- next
CREATE TABLE chapters(
    _id INTEGER NOT NULL PRIMARY KEY,
    manga_id INTEGER NOT NULL,
    url TEXT NOT NULL,
    name TEXT NOT NULL,
    scanlator TEXT,
    read INTEGER NOT NULL,
    bookmark INTEGER NOT NULL,
    last_page_read INTEGER NOT NULL,
    chapter_number REAL NOT NULL,
    source_order INTEGER NOT NULL,
    date_fetch INTEGER NOT NULL,
    date_upload INTEGER NOT NULL,
    last_modified_at INTEGER NOT NULL DEFAULT 0,
    version INTEGER NOT NULL DEFAULT 0,
    is_syncing INTEGER NOT NULL DEFAULT 0,
    memo BLOB NOT NULL DEFAULT '{}',
    FOREIGN KEY(manga_id) REFERENCES mangas (_id)
    ON DELETE CASCADE
)
-- next
CREATE TABLE episodes(
    _id INTEGER NOT NULL PRIMARY KEY,
    anime_id INTEGER NOT NULL,
    url TEXT NOT NULL,
    name TEXT NOT NULL,
    scanlator TEXT,
    seen INTEGER NOT NULL,
    bookmark INTEGER NOT NULL,
    fillermark INTEGER NOT NULL DEFAULT 0,
    last_second_seen INTEGER NOT NULL,
    total_seconds INTEGER NOT NULL,
    episode_number REAL NOT NULL,
    source_order INTEGER NOT NULL,
    date_fetch INTEGER NOT NULL,
    date_upload INTEGER NOT NULL,
    summary TEXT,
    preview_url TEXT,
    last_modified_at INTEGER NOT NULL DEFAULT 0,
    version INTEGER NOT NULL DEFAULT 0,
    is_syncing INTEGER NOT NULL DEFAULT 0,
    memo BLOB NOT NULL DEFAULT '{}',
    FOREIGN KEY(anime_id) REFERENCES animes (_id)
    ON DELETE CASCADE
)
-- next
CREATE TABLE excluded_scanlators(
    manga_id INTEGER NOT NULL,
    scanlator TEXT NOT NULL,
    FOREIGN KEY(manga_id) REFERENCES mangas (_id)
    ON DELETE CASCADE
)
-- next
CREATE TABLE extension_store(
    index_url TEXT NOT NULL PRIMARY KEY,
    name TEXT NOT NULL,
    badge_label TEXT NOT NULL,
    signing_key TEXT NOT NULL,
    contact_website TEXT NOT NULL,
    contact_discord TEXT,
    is_legacy INTEGER NOT NULL,
    is_novel INTEGER NOT NULL DEFAULT 0,
    extension_list_url TEXT,
    media TEXT NOT NULL DEFAULT 'manga' CHECK (media IN ('novel', 'manga', 'anime'))
)
-- next
CREATE TABLE history(
    _id INTEGER NOT NULL PRIMARY KEY,
    chapter_id INTEGER NOT NULL UNIQUE,
    last_read INTEGER,
    time_read INTEGER NOT NULL,
    FOREIGN KEY(chapter_id) REFERENCES chapters (_id)
    ON DELETE CASCADE
)
-- next
CREATE TABLE manga_sync(
    _id INTEGER NOT NULL PRIMARY KEY,
    manga_id INTEGER NOT NULL,
    sync_id INTEGER NOT NULL,
    remote_id INTEGER NOT NULL,
    library_id INTEGER,
    title TEXT NOT NULL,
    last_chapter_read REAL NOT NULL,
    total_chapters INTEGER NOT NULL,
    status INTEGER NOT NULL,
    score REAL NOT NULL,
    remote_url TEXT NOT NULL,
    start_date INTEGER NOT NULL,
    finish_date INTEGER NOT NULL,
    private INTEGER DEFAULT 0 NOT NULL,
    UNIQUE (manga_id, sync_id) ON CONFLICT REPLACE,
    FOREIGN KEY(manga_id) REFERENCES mangas (_id)
    ON DELETE CASCADE
)
-- next
CREATE TABLE mangas(
    _id INTEGER NOT NULL PRIMARY KEY,
    source INTEGER NOT NULL,
    url TEXT NOT NULL,
    artist TEXT,
    author TEXT,
    description TEXT,
    genre TEXT,
    title TEXT NOT NULL,
    alternative_titles TEXT,
    status INTEGER NOT NULL,
    thumbnail_url TEXT,
    favorite INTEGER NOT NULL,
    last_update INTEGER,
    next_update INTEGER,
    initialized INTEGER NOT NULL,
    viewer INTEGER NOT NULL,
    chapter_flags INTEGER NOT NULL,
    cover_last_modified INTEGER NOT NULL,
    date_added INTEGER NOT NULL,
    update_strategy INTEGER NOT NULL DEFAULT 0,
    calculate_interval INTEGER DEFAULT 0 NOT NULL,
    last_modified_at INTEGER NOT NULL DEFAULT 0,
    favorite_modified_at INTEGER,
    version INTEGER NOT NULL DEFAULT 0,
    is_syncing INTEGER NOT NULL DEFAULT 0,
    notes TEXT NOT NULL DEFAULT "",
    is_novel INTEGER NOT NULL DEFAULT 0,
    -- Aggregate columns (maintained by triggers on chapters/history/mangas_categories)
    total_count INTEGER NOT NULL DEFAULT 0,
    read_count INTEGER NOT NULL DEFAULT 0,
    latest_upload INTEGER NOT NULL DEFAULT 0,
    chapter_fetched_at INTEGER NOT NULL DEFAULT 0,
    last_read INTEGER NOT NULL DEFAULT 0,
    bookmark_count INTEGER NOT NULL DEFAULT 0,
    memo BLOB NOT NULL DEFAULT '{}'
)
-- next
CREATE TABLE mangas_categories(
    _id INTEGER NOT NULL PRIMARY KEY,
    manga_id INTEGER NOT NULL,
    category_id INTEGER NOT NULL,
    FOREIGN KEY(category_id) REFERENCES categories (_id)
    ON DELETE CASCADE,
    FOREIGN KEY(manga_id) REFERENCES mangas (_id)
    ON DELETE CASCADE
)
-- next
CREATE TABLE sources(
    _id INTEGER NOT NULL PRIMARY KEY,
    lang TEXT NOT NULL,
    name TEXT NOT NULL,
    is_novel INTEGER NOT NULL DEFAULT 0,
    is_js INTEGER NOT NULL DEFAULT 0
)
-- next
CREATE TABLE source_health (
    source_id INTEGER NOT NULL,
    is_anime INTEGER NOT NULL CHECK(is_anime IN (0, 1)),
    record TEXT NOT NULL,
    PRIMARY KEY(source_id, is_anime)
)
-- next
CREATE INDEX anime_history_episode_id_index ON anime_history(episode_id)
-- next
CREATE INDEX idx_anime_history_last_seen ON anime_history(last_seen)
-- next
CREATE INDEX idx_anime_sync_anime_id ON anime_sync(anime_id)
-- next
CREATE INDEX anime_watch_days_epoch_day_index ON anime_watch_days(epoch_day)
-- next
CREATE INDEX animelib_favorite_index ON animes(favorite) WHERE favorite = 1
-- next
CREATE INDEX animes_url_index ON animes(url)
-- next
CREATE INDEX animes_source_index ON animes(source)
-- next
CREATE UNIQUE INDEX animes_source_url_index ON animes(source, url)
-- next
CREATE INDEX animes_categories_manga_category_index ON animes_categories(anime_id, category_id)
-- next
CREATE INDEX idx_animes_categories_category_id ON animes_categories(category_id)
-- next
CREATE INDEX chapters_library_aggregate_index ON chapters(manga_id, read, bookmark, date_upload, date_fetch)
-- next
CREATE INDEX chapters_manga_scanlator_index ON chapters(manga_id, scanlator)
-- next
CREATE INDEX chapters_read_progress_index ON chapters(manga_id, read, last_page_read) WHERE read = 1 OR last_page_read != 0
-- next
CREATE INDEX chapters_url_index ON chapters(url)
-- next
CREATE INDEX episodes_anime_id_index ON episodes(anime_id)
-- next
CREATE INDEX episodes_unseen_by_anime_index ON episodes(anime_id, seen) WHERE seen = 0
-- next
CREATE INDEX episodes_library_aggregate_index ON episodes(anime_id, seen, bookmark, date_upload, date_fetch)
-- next
CREATE INDEX episodes_updates_idx ON episodes(date_fetch DESC, anime_id, date_upload)
-- next
CREATE INDEX episodes_url_index ON episodes(url)
-- next
CREATE INDEX excluded_scanlators_manga_id_index ON excluded_scanlators(manga_id)
-- next
CREATE INDEX excluded_scanlators_manga_scanlator_index ON excluded_scanlators(manga_id, scanlator)
-- next
CREATE INDEX idx_excluded_scanlators_scanlator ON excluded_scanlators(scanlator)
-- next
CREATE INDEX history_history_chapter_id_index ON history(chapter_id)
-- next
CREATE INDEX history_chapter_last_read_index ON history(chapter_id, last_read)
-- next
CREATE INDEX idx_history_last_read ON history(last_read)
-- next
CREATE INDEX idx_manga_sync_manga_id ON manga_sync(manga_id)
-- next
CREATE INDEX library_favorite_index ON mangas(favorite) WHERE favorite = 1
-- next
CREATE INDEX mangas_url_index ON mangas(url)
-- next
CREATE INDEX mangas_is_novel_index ON mangas(is_novel)
-- next
CREATE INDEX idx_mangas_source ON mangas(source)
-- next
CREATE INDEX idx_mangas_source_url ON mangas(source, url)
-- next
CREATE INDEX mangas_categories_manga_category_index ON mangas_categories(manga_id, category_id)
-- next
CREATE INDEX idx_mangas_categories_manga_id ON mangas_categories(manga_id)
-- next
CREATE INDEX idx_mangas_categories_category_id ON mangas_categories(category_id)
-- next
CREATE INDEX chapters_updates_read_idx ON chapters(read, date_fetch DESC, manga_id, date_upload)
-- next
CREATE INDEX chapters_updates_all_idx ON chapters(date_fetch DESC, manga_id, date_upload)
-- next
CREATE TRIGGER system_anime_category_delete_trigger
BEFORE DELETE ON anime_categories
WHEN old._id = 0
BEGIN
    SELECT RAISE(ABORT, 'System anime category cannot be deleted');
END
-- next
CREATE TRIGGER anime_agg_history_upsert
AFTER INSERT ON anime_history
BEGIN
    UPDATE animes SET last_seen = max(last_seen, ifnull(CAST(new.last_seen AS INTEGER), 0))
    WHERE _id = (SELECT anime_id FROM episodes WHERE _id = new.episode_id);
END
-- next
CREATE TRIGGER anime_agg_history_update
AFTER UPDATE OF last_seen ON anime_history
BEGIN
    UPDATE animes SET last_seen = max(last_seen, ifnull(CAST(new.last_seen AS INTEGER), 0))
    WHERE _id = (SELECT anime_id FROM episodes WHERE _id = new.episode_id);
END
-- next
CREATE TRIGGER update_last_favorited_at_animes
AFTER UPDATE OF favorite ON animes
BEGIN
  UPDATE animes
  SET favorite_modified_at = strftime('%s', 'now')
  WHERE _id = new._id;
END
-- next
CREATE TRIGGER update_last_modified_at_animes
AFTER UPDATE ON animes
FOR EACH ROW
BEGIN
  UPDATE animes
  SET last_modified_at = strftime('%s', 'now')
  WHERE _id = new._id;
END
-- next
CREATE TRIGGER update_anime_version AFTER UPDATE ON animes
BEGIN
    UPDATE animes SET version = version + 1
    WHERE _id = new._id AND new.is_syncing = 0 AND (
        new.url != old.url OR
        new.description IS NOT old.description OR
        new.favorite != old.favorite
    );
END
-- next
CREATE TRIGGER insert_anime_category_update_version AFTER INSERT ON animes_categories
BEGIN
    UPDATE animes
    SET version = version + 1
    WHERE _id = new.anime_id AND (SELECT is_syncing FROM animes WHERE _id = new.anime_id) = 0;
END
-- next
CREATE TRIGGER system_category_delete_trigger BEFORE DELETE
ON categories
BEGIN SELECT CASE
    WHEN old._id <= 0 THEN
        RAISE(ABORT, "System category can't be deleted")
    END;
END
-- next
CREATE TRIGGER update_last_modified_at_chapters
AFTER UPDATE ON chapters
FOR EACH ROW
BEGIN
  UPDATE chapters
  SET last_modified_at = strftime('%s', 'now')
  WHERE _id = new._id;
END
-- next
CREATE TRIGGER update_chapter_and_manga_version AFTER UPDATE ON chapters
WHEN new.is_syncing = 0 AND (
    new.read != old.read OR
    new.bookmark != old.bookmark OR
    new.last_page_read != old.last_page_read
)
BEGIN
    -- Update the chapter version
    UPDATE chapters SET version = version + 1
    WHERE _id = new._id;

    -- Update the manga version
    UPDATE mangas SET version = version + 1
    WHERE _id = new.manga_id AND (SELECT is_syncing FROM mangas WHERE _id = new.manga_id) = 0;
END
-- next
CREATE TRIGGER update_last_modified_at_episodes
AFTER UPDATE ON episodes
FOR EACH ROW
BEGIN
  UPDATE episodes
  SET last_modified_at = strftime('%s', 'now')
  WHERE _id = new._id;
END
-- next
CREATE TRIGGER update_episode_and_anime_version AFTER UPDATE ON episodes
WHEN new.is_syncing = 0 AND (
    new.seen != old.seen OR
    new.bookmark != old.bookmark OR
    new.last_second_seen != old.last_second_seen
)
BEGIN
    -- Update the episode version
    UPDATE episodes SET version = version + 1
    WHERE _id = new._id;

    -- Update the anime version
    UPDATE animes SET version = version + 1
    WHERE _id = new.anime_id AND (SELECT is_syncing FROM animes WHERE _id = new.anime_id) = 0;
END
-- next
CREATE TRIGGER anime_agg_episode_insert
AFTER INSERT ON episodes
BEGIN
    UPDATE animes SET
        total_count = total_count + 1,
        seen_count = seen_count + new.seen,
        bookmark_count = bookmark_count + new.bookmark,
        latest_upload = max(latest_upload, new.date_upload),
        episode_fetched_at = max(episode_fetched_at, new.date_fetch)
    WHERE _id = new.anime_id;
END
-- next
CREATE TRIGGER anime_agg_episode_update
AFTER UPDATE OF seen, bookmark, date_upload, date_fetch ON episodes
WHEN new.seen != old.seen OR new.bookmark != old.bookmark
    OR new.date_upload != old.date_upload OR new.date_fetch != old.date_fetch
BEGIN
    UPDATE animes SET
        seen_count = seen_count + new.seen - old.seen,
        bookmark_count = bookmark_count + new.bookmark - old.bookmark,
        latest_upload = coalesce((SELECT max(date_upload) FROM episodes WHERE anime_id = new.anime_id), 0),
        episode_fetched_at = coalesce((SELECT max(date_fetch) FROM episodes WHERE anime_id = new.anime_id), 0)
    WHERE _id = new.anime_id;
END
-- next
CREATE TRIGGER anime_agg_episode_delete
AFTER DELETE ON episodes
BEGIN
    UPDATE animes SET
        total_count = total_count - 1,
        seen_count = seen_count - old.seen,
        bookmark_count = bookmark_count - old.bookmark,
        latest_upload = coalesce((SELECT max(date_upload) FROM episodes WHERE anime_id = old.anime_id), 0),
        episode_fetched_at = coalesce((SELECT max(date_fetch) FROM episodes WHERE anime_id = old.anime_id), 0),
        last_seen = coalesce((
            SELECT max(anime_history.last_seen)
            FROM anime_history JOIN episodes ON episodes._id = anime_history.episode_id
            WHERE episodes.anime_id = old.anime_id
        ), 0)
    WHERE _id = old.anime_id;
END
-- next
CREATE TRIGGER manga_agg_history_upsert
AFTER INSERT ON history
BEGIN
    UPDATE mangas SET
        last_read = max(last_read, ifnull(CAST(new.last_read AS INTEGER), 0))
    WHERE _id = (SELECT manga_id FROM chapters WHERE _id = new.chapter_id)
    AND favorite = 1;
END
-- next
CREATE TRIGGER manga_agg_history_update
AFTER UPDATE OF last_read ON history
BEGIN
    UPDATE mangas SET
        last_read = max(last_read, ifnull(CAST(new.last_read AS INTEGER), 0))
    WHERE _id = (SELECT manga_id FROM chapters WHERE _id = new.chapter_id)
    AND favorite = 1;
END
-- next
CREATE TRIGGER update_last_favorited_at_mangas
AFTER UPDATE OF favorite ON mangas
BEGIN
  UPDATE mangas
  SET favorite_modified_at = strftime('%s', 'now')
  WHERE _id = new._id;
END
-- next
CREATE TRIGGER update_last_modified_at_mangas
AFTER UPDATE ON mangas
FOR EACH ROW
BEGIN
  UPDATE mangas
  SET last_modified_at = strftime('%s', 'now')
  WHERE _id = new._id;
END
-- next
CREATE TRIGGER update_manga_version AFTER UPDATE ON mangas
BEGIN
    UPDATE mangas SET version = version + 1
    WHERE _id = new._id AND new.is_syncing = 0 AND (
        new.url != old.url OR
        new.description != old.description OR
        new.favorite != old.favorite
    );
END
-- next
CREATE TRIGGER insert_manga_category_update_version AFTER INSERT ON mangas_categories
BEGIN
    UPDATE mangas
    SET version = version + 1
    WHERE _id = new.manga_id AND (SELECT is_syncing FROM mangas WHERE _id = new.manga_id) = 0;
END
-- next
CREATE TRIGGER manga_agg_chapter_insert
AFTER INSERT ON chapters
WHEN (SELECT favorite FROM mangas WHERE _id = new.manga_id) = 1
AND NOT EXISTS (
    SELECT 1 FROM excluded_scanlators
    WHERE manga_id = new.manga_id AND scanlator = coalesce(new.scanlator, '')
)
BEGIN
    UPDATE mangas SET
        total_count = total_count + 1,
        read_count = read_count + new.read,
        bookmark_count = bookmark_count + new.bookmark,
        latest_upload = max(latest_upload, new.date_upload),
        chapter_fetched_at = max(chapter_fetched_at, new.date_fetch)
    WHERE _id = new.manga_id;
END
-- next
CREATE TRIGGER manga_agg_chapter_update
AFTER UPDATE OF read, bookmark ON chapters
WHEN (SELECT favorite FROM mangas WHERE _id = new.manga_id) = 1
AND NOT EXISTS (
    SELECT 1 FROM excluded_scanlators
    WHERE manga_id = new.manga_id AND scanlator = coalesce(new.scanlator, '')
)
BEGIN
    UPDATE mangas SET
        read_count = read_count + (new.read - old.read),
        bookmark_count = bookmark_count + (new.bookmark - old.bookmark)
    WHERE _id = new.manga_id;
END
-- next
CREATE TRIGGER manga_agg_chapter_delete
AFTER DELETE ON chapters
WHEN (SELECT favorite FROM mangas WHERE _id = old.manga_id) = 1
AND (SELECT is_syncing FROM mangas WHERE _id = old.manga_id) = 0
BEGIN
    UPDATE mangas SET
        total_count = coalesce((
            SELECT count(*) FROM chapters
            LEFT JOIN excluded_scanlators ON chapters.manga_id = excluded_scanlators.manga_id
                AND coalesce(chapters.scanlator, '') = excluded_scanlators.scanlator
            WHERE chapters.manga_id = old.manga_id AND excluded_scanlators.scanlator IS NULL
        ), 0),
        read_count = coalesce((
            SELECT sum(read) FROM chapters
            LEFT JOIN excluded_scanlators ON chapters.manga_id = excluded_scanlators.manga_id
                AND coalesce(chapters.scanlator, '') = excluded_scanlators.scanlator
            WHERE chapters.manga_id = old.manga_id AND excluded_scanlators.scanlator IS NULL
        ), 0),
        bookmark_count = coalesce((
            SELECT sum(bookmark) FROM chapters
            LEFT JOIN excluded_scanlators ON chapters.manga_id = excluded_scanlators.manga_id
                AND coalesce(chapters.scanlator, '') = excluded_scanlators.scanlator
            WHERE chapters.manga_id = old.manga_id AND excluded_scanlators.scanlator IS NULL
        ), 0),
        latest_upload = coalesce((
            SELECT max(date_upload) FROM chapters
            LEFT JOIN excluded_scanlators ON chapters.manga_id = excluded_scanlators.manga_id
                AND coalesce(chapters.scanlator, '') = excluded_scanlators.scanlator
            WHERE chapters.manga_id = old.manga_id AND excluded_scanlators.scanlator IS NULL
        ), 0),
        chapter_fetched_at = coalesce((
            SELECT max(date_fetch) FROM chapters
            LEFT JOIN excluded_scanlators ON chapters.manga_id = excluded_scanlators.manga_id
                AND coalesce(chapters.scanlator, '') = excluded_scanlators.scanlator
            WHERE chapters.manga_id = old.manga_id AND excluded_scanlators.scanlator IS NULL
        ), 0)
    WHERE _id = old.manga_id;
END
-- next
INSERT INTO anime_categories(_id, name, sort, flags) VALUES (0, '', -1, 0)
-- next
INSERT OR IGNORE INTO categories(_id, name, sort, flags, content_type) VALUES (0, "", -1, 0, 0)
-- next
INSERT INTO sources(_id, lang, name, is_novel, is_js) VALUES (501, 'en', 'Novel source', 1, 1), (502, 'ja', 'Manga source', 0, 0)
-- next
INSERT INTO mangas(_id, source, url, author, genre, title, status, thumbnail_url, favorite, initialized, viewer, chapter_flags, cover_last_modified, date_added, notes, is_novel) VALUES (1, 501, '/novel', 'Writer', 'Fantasy, Action', 'A saved novel', 1, 'https://example.org/1.jpg', 1, 1, 0, 513, 7, 1700000000000, 'My note', 1), (2, 502, '/manga', 'Artist', 'Drama', '保存した漫画', 2, NULL, 1, 1, 3, 0, 0, 1700000001000, '', 0), (3, 502, '/seen', NULL, NULL, 'Only looked at', 0, NULL, 0, 1, 0, 0, 0, 0, '', 0)
-- next
INSERT INTO chapters(_id, manga_id, url, name, scanlator, read, bookmark, last_page_read, chapter_number, source_order, date_fetch, date_upload) VALUES (11, 1, '/novel/1', 'Chapter 1', 'Group A', 1, 0, 0, 1, 1, 1700000002000, 1690000000000), (12, 1, '/novel/2', 'Chapter 2', 'Group A', 0, 1, 42, 2.5, 0, 1700000003000, 1690000100000), (13, 2, '/manga/1', '第1話', NULL, 0, 0, 5, 1, 0, 1700000004000, 1690000200000)
-- next
INSERT INTO history(_id, chapter_id, last_read, time_read) VALUES (21, 11, 1700000005000, 60000), (22, 12, 1700000006000, 1500)
-- next
INSERT INTO categories(_id, name, sort, flags, content_type) VALUES (5, 'Novels to read', 0, 0, 1), (6, 'Manga', 1, 64, 2)
-- next
INSERT INTO mangas_categories(_id, manga_id, category_id) VALUES (31, 1, 5), (32, 2, 6)
-- next
INSERT INTO manga_sync(_id, manga_id, sync_id, remote_id, library_id, title, last_chapter_read, total_chapters, status, score, remote_url, start_date, finish_date, private) VALUES (41, 1, 2, 9001, 77, 'A saved novel', 2.5, 100, 1, 85, 'https://anilist.co/manga/9001', 1690000000000, 0, 1), (42, 2, 4, 9002, NULL, 'Manga', 1, 0, 1, 7, 'https://shikimori.one/mangas/9002', 0, 0, 0)
-- next
INSERT INTO excluded_scanlators(manga_id, scanlator) VALUES (1, 'Group B'), (2, '')
-- next
INSERT INTO extension_store(index_url, name, badge_label, signing_key, contact_website, is_legacy, is_novel, media) VALUES ('https://example.org/manga.json', 'Manga list', 'M', 'key', '', 0, 0, 'manga'), ('https://example.org/novel.json', 'Novel list', 'N', '', '', 1, 1, 'novel'), ('https://example.org/anime.json', 'Anime list', 'A', '', '', 1, 0, 'anime')
-- next
INSERT INTO anime_sources(_id, lang, name) VALUES (601, 'en', 'Anime source')
-- next
INSERT INTO animes(_id, source, url, title, status, thumbnail_url, favorite, initialized, viewer, episode_flags, cover_last_modified, date_added, notes) VALUES (1, 601, '/show', 'A saved show', 1, 'https://example.org/show.jpg', 1, 1, 0, 17, 0, 1700000007000, 'Watch with friends')
-- next
INSERT INTO episodes(_id, anime_id, url, name, scanlator, seen, bookmark, last_second_seen, total_seconds, episode_number, source_order, date_fetch, date_upload) VALUES (71, 1, '/show/1', 'Episode 1', 'Sub', 1, 0, 0, 1440, 1, 1, 1700000008000, 1690000300000), (72, 1, '/show/2', 'Episode 2', 'Sub', 0, 1, 600, 1440, 2, 0, 1700000009000, 1690000400000)
-- next
INSERT INTO anime_history(_id, episode_id, last_seen, time_watched) VALUES (81, 71, 1700000010000, 1440), (82, 72, 1700000011000, 600)
-- next
INSERT INTO anime_categories(_id, name, sort, flags) VALUES (9, 'Watching', 0, 0)
-- next
INSERT INTO animes_categories(_id, anime_id, category_id) VALUES (91, 1, 9)
-- next
INSERT INTO anime_sync(_id, anime_id, sync_id, remote_id, library_id, title, last_episode_seen, total_episodes, status, score, remote_url, start_date, finish_date, private, mal_id) VALUES (95, 1, 2, 31, 88, 'A saved show', 1, 12, 1, 9, 'https://anilist.co/anime/31', 1690000000000, 0, 0, 30)
-- next
INSERT INTO anime_watch_days(episode_id, epoch_day, seconds) VALUES (71, 19675, 1440)
-- next
INSERT INTO source_health(source_id, is_anime, record) VALUES (501, 0, '{}'), (601, 1, '{}')
