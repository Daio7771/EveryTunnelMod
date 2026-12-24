package daio7771.everytunnel.chapter2.level4.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class Ch2L4SpeakersTest {

    @Test
    fun `the shares add up to one wherever the listener is`() {
        for (distances in listOf(listOf(4.0), listOf(1.0, 400.0, 900.0), List(6) { 225.0 }, listOf(10000.0, 12000.0))) {
            assertEquals(1f, Ch2L4Speakers.shares(distances).sum(), 1e-4f)
        }
    }

    @Test
    fun `a nearer speaker gets a bigger share`() {
        val (near, far) = Ch2L4Speakers.shares(listOf(4.0, 400.0))
        assertTrue(near > far)
    }

    @Test
    fun `no speakers, no shares`() {
        assertEquals(emptyList<Float>(), Ch2L4Speakers.shares(emptyList()))
    }

    @Test
    fun `the music goes down while he speaks and comes back after`() {
        var factor = 1f
        repeat(20) { factor = Ch2L4Speakers.duck(factor, speaking = true) }
        assertEquals(Ch2L4Speakers.DUCKED, factor)
        repeat(40) { factor = Ch2L4Speakers.duck(factor, speaking = false) }
        assertEquals(1f, factor)
    }
}
