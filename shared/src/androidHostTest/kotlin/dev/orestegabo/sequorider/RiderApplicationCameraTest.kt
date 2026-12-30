package dev.orestegabo.sequorider

import dev.orestegabo.sequorider.platform.RiderApplicationCameraResult
import dev.orestegabo.sequorider.platform.RiderApplicationDocumentLimit
import dev.orestegabo.sequorider.platform.compactRiderCameraJpeg
import dev.orestegabo.sequorider.platform.riderCameraDocument
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class RiderApplicationCameraTest {
    @Test
    fun reducesCompressionSizeWithoutRenderingTheSameFrameAgain() {
        val rendered = mutableListOf<Int>()
        val released = mutableListOf<Int>()
        val attempts = mutableListOf<Pair<Int, Int>>()
        val jpeg = compactRiderCameraJpeg(
            sourceEdge = 3000,
            render = { edge -> edge.also(rendered::add) },
            encode = { edge, quality ->
                attempts.add(edge to quality)
                if (edge > 1800) RiderApplicationDocumentLimit + 1 else RiderApplicationDocumentLimit
            },
            byteCount = Int::toLong,
            release = { released.add(it) },
        )
        assertEquals(listOf(2000, 1800), rendered)
        assertEquals(rendered, released)
        assertEquals(listOf(2000 to 92, 2000 to 88, 2000 to 84, 2000 to 80, 1800 to 92), attempts)
        assertEquals(RiderApplicationDocumentLimit, jpeg)
    }

    @Test
    fun boundsTheOriginalSizeAndRejectsOversizeOrNonJpegOutput() {
        val rendered = mutableListOf<Int>()
        assertNull(compactRiderCameraJpeg(
            sourceEdge = 1000,
            render = { edge -> edge.also(rendered::add) },
            encode = { _, _ -> RiderApplicationDocumentLimit + 1 },
            byteCount = Int::toLong,
        ))
        assertEquals(listOf(1000), rendered)
        assertEquals(RiderApplicationCameraResult.Failed, riderCameraDocument(byteArrayOf(0x25, 0x50, 0x44, 0x46, 0x2d)))
        assertEquals(RiderApplicationCameraResult.TooLarge, riderCameraDocument(ByteArray(RiderApplicationDocumentLimit + 1)))
        val jpegBoundaryBytes = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte(), 0xff.toByte(), 0xd9.toByte())
        val captured = assertIs<RiderApplicationCameraResult.Captured>(riderCameraDocument(jpegBoundaryBytes))
        assertEquals("image/jpeg", captured.document.contentType)
        assertEquals("document.jpg", captured.document.name)
    }
}
