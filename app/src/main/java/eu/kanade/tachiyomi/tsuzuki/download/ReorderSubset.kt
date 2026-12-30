package eu.kanade.tachiyomi.tsuzuki.download

/** Puts [requested] into the places those entries have in [current]; all others stay where they are. */
internal fun <T> reorderSubset(current: List<T>, requested: List<Long>, id: (T) -> Long): List<T> {
    val byId = current.associateBy(id)
    val order = requested.distinct().mapNotNull(byId::get)
    val moving = order.mapTo(HashSet(), id)
    val next = order.iterator()
    return current.map { if (id(it) in moving) next.next() else it }
}
