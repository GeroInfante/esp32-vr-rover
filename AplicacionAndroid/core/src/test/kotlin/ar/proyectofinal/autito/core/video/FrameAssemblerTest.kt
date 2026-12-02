package ar.proyectofinal.autito.core.video

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FrameAssemblerTest {
    private fun jpeg(size: Int, seed: Int = 0) = ByteArray(size) { ((it + seed) % 253).toByte() }

    private fun FrameAssembler.feed(parts: List<ByteArray>, now: Long = 0): ByteArray? {
        var result: ByteArray? = null
        for (p in parts) accept(p, 0, p.size, now)?.let { result = it }
        return result
    }

    @Test
    fun deliversInOrder() {
        val a = FrameAssembler()
        val img = jpeg(5000)
        assertArrayEquals(img, a.feed(Aec1.fragment(1, img)))
        assertEquals(1, a.stats.framesCompleted)
    }

    @Test
    fun deliversReordered() {
        val a = FrameAssembler()
        val img = jpeg(5000)
        assertArrayEquals(img, a.feed(Aec1.fragment(1, img).reversed()))
    }

    @Test
    fun missingPartIsNotDelivered() {
        val a = FrameAssembler(frameTimeoutMs = 1000)
        val parts = Aec1.fragment(1, jpeg(5000))
        assertNull(a.feed(parts.drop(1)))
        a.expire(5000)
        assertEquals(0, a.stats.framesCompleted)
        assertEquals(1, a.stats.framesDropped)
    }

    @Test
    fun duplicateIsCountedAndIgnored() {
        val a = FrameAssembler()
        val parts = Aec1.fragment(1, jpeg(3000))
        a.accept(parts[0], 0, parts[0].size, 0)
        a.accept(parts[0], 0, parts[0].size, 0)
        assertEquals(1, a.stats.packetsDuplicate)
        a.accept(parts[1], 0, parts[1].size, 0)
        assertArrayEquals(jpeg(3000), a.accept(parts[2], 0, parts[2].size, 0))
    }

    @Test
    fun staleFrameIsNotDelivered() {
        val a = FrameAssembler()
        a.feed(Aec1.fragment(10, jpeg(2000)), 0)
        assertNull(a.feed(Aec1.fragment(9, jpeg(2000, 1)), 10))
        assertEquals(1, a.stats.framesStale)
        assertEquals(1, a.stats.framesCompleted)
    }

    @Test
    fun cameraRebootRestartsNumbering() {
        val a = FrameAssembler()
        a.feed(Aec1.fragment(500, jpeg(2000)), 0)
        assertArrayEquals(jpeg(2000, 7), a.feed(Aec1.fragment(1, jpeg(2000, 7)), 100))
        assertEquals(2, a.stats.framesCompleted)
    }

    @Test
    fun malformedInputNeverThrows() {
        val a = FrameAssembler()
        assertNull(a.accept(ByteArray(3), 0, 3, 0))
        assertNull(a.accept(ByteArray(40), 5, 100, 0))
        assertEquals(2, a.stats.packetsInvalid)
    }
}
