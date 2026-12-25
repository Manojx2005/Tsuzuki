package eu.kanade.tachiyomi.tsuzuki.library

/** The average of [scores], or null without any: the average of nothing is NaN, which sorts above every score. */
internal fun meanScore(scores: List<Double>): Double? = scores.takeIf { it.isNotEmpty() }?.average()
