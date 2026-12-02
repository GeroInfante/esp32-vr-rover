package ar.proyectofinal.autito.core.video

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class Aec1Test {
    private val jpeg = ByteArray(3000) { (it % 251).toByte() }

    @Test
    fun fragmentAndParseRoundTrip() {
        val parts = Aec1.fragment(0xFFFFFFFEL, jpeg)
        assertEquals(3, parts.size)
        val rebuilt = parts.flatMapIndexed { i, p ->
            val h = Aec1.parseHeader(p, 0, p.size)
            assertNotNull(h)
            assertEquals(0xFFFFFFFEL, h!!.frameId)
            assertEquals(3000, h.frameLength)
            assertEquals(i, h.partIndex)
            assertEquals(3, h.partCount)
            p.drop(Aec1.HEADER_SIZE)
        }.toByteArray()
        assertArrayEquals(jpeg, rebuilt)
        assertEquals(Aec1.HEADER_SIZE + 3000 - 2 * Aec1.FIRMWARE_PAYLOAD_SIZE, parts.last().size)
    }

    @Test
    fun invalidHeadersAreRejected() {
        val good = Aec1.fragment(1, jpeg)[0]
        assertNull(Aec1.parseHeader(good, 0, Aec1.HEADER_SIZE)) // sin datos
        assertNull(Aec1.parseHeader(good, 0, 5))
        assertNull(Aec1.parseHeader(good.copyOf().also { it[0] = 'X'.code.toByte() }, 0, good.size))
        assertNull(Aec1.parseHeader(good.copyOf().also { it[8] = 0; it[9] = 0; it[10] = 0; it[11] = 0 }, 0, good.size))
        assertNull(Aec1.parseHeader(good.copyOf().also { it[14] = 0; it[15] = 0 }, 0, good.size))
        assertNull(Aec1.parseHeader(good.copyOf().also { it[12] = 3 }, 0, good.size)) // índice >= cantidad
    }
}
