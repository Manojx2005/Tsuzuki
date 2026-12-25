package eu.kanade.tachiyomi.tsuzuki.source

import android.content.Context
import dev.icerock.moko.resources.StringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR

/** One thing that is wrong in a source the reader makes; [missing] names what is not filled in. */
internal data class OwnSourceProblem(val text: StringResource, val missing: List<StringResource> = emptyList()) {

    fun text(context: Context): String = when {
        missing.isEmpty() -> context.stringResource(text)
        else -> context.stringResource(text, missing.joinToString(" / ") { context.stringResource(it) })
    }

    companion object {
        fun missing(vararg what: StringResource) = OwnSourceProblem(MR.strings.tsz_own_missing, what.toList())
    }
}

/** The name of a part of the source test. */
internal fun ownSourceTestStep(step: String): StringResource = when (step) {
    "popular" -> MR.strings.popular
    "latest" -> MR.strings.latest
    "search" -> MR.strings.action_search
    "sample" -> TDMR.strings.custom_source_sample_novel_url
    "chapters" -> MR.strings.chapters
    "content" -> TDMR.strings.custom_source_chapter_content
    else -> TDMR.strings.custom_source_novel_details
}

/** Why pasted source text could not be read; `null` when the message of the error has to do. */
internal fun ownSourceParseProblem(error: Throwable): StringResource? {
    val message = error.message.orEmpty()
    return when {
        message.contains("missing", ignoreCase = true) ||
            error is kotlinx.serialization.MissingFieldException -> MR.strings.tsz_own_json_field
        message.contains("Unexpected JSON token") || message.contains("Expected") -> MR.strings.tsz_own_json_bad
        else -> null
    }
}

/** The address box starts with "https://"; a whole address pasted behind it counts on its own. */
internal fun ownSourceAddress(typed: String): String = typed.replace(DOUBLE_SCHEME, "")

private val DOUBLE_SCHEME = Regex("^https?://(?=https?://)")
