package daio7771.everytunnel.chapter2.level4.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** How far the cassette's recording carries. */
class Ch2L4TapeTest {

    @Test
    fun `it is full within the radius, fades over the last blocks and is silent from the radius on`() {
        assertEquals(1.0, Ch2L4Tape.gain(0.0))
        assertEquals(1.0, Ch2L4Tape.gain(Ch2L4Tape.RADIUS - Ch2L4Tape.FADE))
        val half = Ch2L4Tape.gain(Ch2L4Tape.RADIUS - Ch2L4Tape.FADE / 2)
        assertEquals(0.5, half, 1e-9)
        assertEquals(0.0, Ch2L4Tape.gain(Ch2L4Tape.RADIUS))
        assertEquals(0.0, Ch2L4Tape.gain(50.0))
    }

    @Test
    fun `the subtitles show only within the radius`() {
        assertTrue(Ch2L4Tape.audible(9.9))
        assertFalse(Ch2L4Tape.audible(10.0))
        assertFalse(Ch2L4Tape.audible(30.0))
    }
}
