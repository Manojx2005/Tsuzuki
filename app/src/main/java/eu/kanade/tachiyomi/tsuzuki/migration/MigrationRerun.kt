package eu.kanade.tachiyomi.tsuzuki.migration

import tachiyomi.domain.manga.model.Manga

/**
 * Whether an earlier run of the job, stopped by Android, already replaced [current]. Doing it again would give
 * [target] the emptied "date added" of the old book.
 */
internal fun isMigrated(current: Manga, target: Manga, replace: Boolean): Boolean =
    replace && !current.favorite && target.favorite
