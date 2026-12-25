package eu.kanade.presentation.tsuzuki.components

import android.os.Trace
import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.saveable.rememberSaveable
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** Android closes the app with a dialog open; the dialog is gone afterwards, but what it saved is not. */
class RememberSavedForTest {
    @BeforeEach
    fun setUp() {
        mockkStatic(Trace::class)
        every { Trace.beginSection(any()) } returns Unit
        every { Trace.endSection() } returns Unit
        every { Trace.isEnabled() } returns false
    }

    @AfterEach
    fun tearDown() = unmockkAll()

    @Test
    fun `text typed for one rule does not show up in the next one`() {
        val saved = typeAndClose("rule one", savedFor)

        reopen("rule two", saved, savedFor) shouldBe "rule two"
    }

    @Test
    fun `text typed for a rule is still there when the same rule is opened again`() {
        val saved = typeAndClose("rule one", savedFor)

        reopen("rule one", saved, savedFor) shouldBe "typed"
    }

    @Test
    fun `rememberSaveable alone gives the next rule the old text, also with the rule as input`() {
        val saved = typeAndClose("rule one", saveable)

        reopen("rule two", saved, saveable) shouldBe "typed"
    }

    // One lambda for both openings: the place in the code is part of what a value is saved under.
    private val savedFor: @Composable (String) -> MutableState<String> = { rule -> rememberSavedFor(rule) { rule } }
    private val saveable: @Composable (String) -> MutableState<String> =
        { rule -> rememberSaveable(rule) { mutableStateOf(rule) } }

    private fun typeAndClose(
        rule: String,
        field: @Composable (String) -> MutableState<String>,
    ): Map<String, List<Any?>> {
        val registry = SaveableStateRegistry(null) { true }
        return compose(rule, registry, field) {
            it.value = "typed"
            registry.performSave()
        }
    }

    private fun reopen(
        rule: String,
        saved: Map<String, List<Any?>>,
        field: @Composable (String) -> MutableState<String>,
    ): String = compose(rule, SaveableStateRegistry(saved) { true }, field) { it.value }

    private fun <T> compose(
        rule: String,
        registry: SaveableStateRegistry,
        field: @Composable (String) -> MutableState<String>,
        read: (MutableState<String>) -> T,
    ): T {
        val recomposer = Recomposer(Dispatchers.Unconfined + BroadcastFrameClock())
        val composition = Composition(NoNodes, recomposer)
        lateinit var state: MutableState<String>
        try {
            composition.setContent {
                CompositionLocalProvider(LocalSaveableStateRegistry provides registry) { state = field(rule) }
            }
            return read(state)
        } finally {
            composition.dispose()
            recomposer.cancel()
        }
    }

    private object NoNodes : AbstractApplier<Unit>(Unit) {
        override fun insertTopDown(index: Int, instance: Unit) = Unit
        override fun insertBottomUp(index: Int, instance: Unit) = Unit
        override fun remove(index: Int, count: Int) = Unit
        override fun move(from: Int, to: Int, count: Int) = Unit
        override fun onClear() = Unit
    }
}
