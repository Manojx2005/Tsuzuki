package eu.kanade.tachiyomi.tsuzuki.error

import kotlinx.coroutines.CancellationException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.io.IOException

class RecoverableFailureTest {
    @Test
    fun `ordinary failure is reported once and keeps its fallback`() {
        val failure = IOException()
        val reported = mutableListOf<Throwable>()
        val result = Result.failure<Int>(failure).onRecoverableFailure { reported.add(it) }

        assertEquals(listOf(failure), reported)
        assertNull(result.getOrNull())
        assertSame(failure, result.exceptionOrNull())
    }

    @Test
    fun `cancellation escapes without reporting or using a fallback`() {
        val cancellation = CancellationException()
        val thrown = assertThrows(CancellationException::class.java) {
            Result.failure<Int>(cancellation).onRecoverableFailure { error("Cancellation was reported") }.getOrNull()
        }

        assertSame(cancellation, thrown)
    }

    @Test
    fun `success keeps its result without reporting`() {
        assertEquals(4, Result.success(4).onRecoverableFailure { error("Success was reported") }.getOrThrow())
    }
}
