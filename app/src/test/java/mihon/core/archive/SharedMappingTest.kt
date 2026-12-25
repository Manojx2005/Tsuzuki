package mihon.core.archive

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.io.IOException

class SharedMappingTest {
    private var freed = 0
    private val mapping = SharedMapping { freed++ }

    @Test
    fun `closing while a page is read waits for the reader`() {
        mapping.acquire()
        mapping.acquire()

        mapping.close()
        mapping.release()
        assertEquals(0, freed)

        mapping.release()
        assertEquals(1, freed)
    }

    @Test
    fun `closing twice frees once`() {
        mapping.acquire()
        mapping.release()

        mapping.close()
        mapping.close()

        assertEquals(1, freed)
    }

    @Test
    fun `nothing can be opened after closing`() {
        mapping.close()

        assertThrows(IOException::class.java) { mapping.acquire() }
        assertEquals(1, freed)
    }
}
