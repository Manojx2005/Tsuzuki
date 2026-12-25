package mihon.core.archive

import java.io.Closeable
import java.io.IOException

/**
 * Memory that several readers share. It is given back once, when it is closed and the last reader is done, as reading
 * it after that would end the app.
 */
class SharedMapping(private val free: () -> Unit) : Closeable {
    private var readers = 0
    private var closed = false

    @Synchronized
    fun acquire() {
        if (closed) throw IOException("The archive is closed")
        readers++
    }

    @Synchronized
    fun release() {
        readers--
        if (closed && readers == 0) free()
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        if (readers == 0) free()
    }
}
