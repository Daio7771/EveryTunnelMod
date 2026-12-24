package daio7771.everytunnel.chapter2.level4.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class Ch2L4HouseTest {

    private val rules = Ch2L4HouseRules.DEFAULT

    private fun trap() = StopGo(rules) { 0.0 }

    /** Ticks [trap] standing still until it answers [wanted]; returns the ticks it took. */
    private fun until(trap: StopGo, wanted: StopGo.Event): Int {
        for (tick in 1..2000) if (trap.tick(false) == wanted) return tick
        error("never $wanted")
    }

    @Test
    fun `the eyes warn before they open and shut again`() {
        val trap = trap()
        assertEquals(StopGo.Event.SHUT, trap.tick(false))
        until(trap, StopGo.Event.HALF)
        assertEquals(StopGo.Eyes.HALF, trap.eyes)
        assertEquals((rules.eyesWarnSeconds * 20).toInt(), until(trap, StopGo.Event.OPEN))
        assertEquals((rules.eyesOpenSeconds * 20).toInt(), until(trap, StopGo.Event.SHUT))
        assertEquals(StopGo.Eyes.SHUT, trap.eyes)
    }

    @Test
    fun `moving is free while the eyes are shut or half open`() {
        val trap = trap()
        trap.tick(false)
        while (trap.eyes != StopGo.Eyes.OPEN) assertTrue(trap.tick(true) != StopGo.Event.CAUGHT)
    }

    @Test
    fun `moving with the eyes open is caught once the grace is over`() {
        val trap = trap()
        until(trap, StopGo.Event.OPEN)
        val grace = (rules.eyesGraceSeconds * 20).toInt()
        repeat(grace) { assertEquals(StopGo.Event.NONE, trap.tick(true)) }
        assertEquals(StopGo.Event.CAUGHT, trap.tick(true))
    }

    @Test
    fun `standing still is never caught`() {
        val trap = trap()
        repeat(2000) { assertTrue(trap.tick(false) != StopGo.Event.CAUGHT) }
    }

    @Test
    fun `one radio and only the chosen one is the highest`() {
        for (winner in 0 until Ch2L4HouseRules.RADIOS) {
            val pitches = rules.radioPitches(winner) { it.reversed() }
            assertEquals(Ch2L4HouseRules.RADIOS, pitches.size)
            assertEquals(rules.radioHighPitch, pitches[winner])
            assertEquals(1, pitches.count { it > rules.radioNextPitch + 1e-9 })
            assertTrue(rules.radioHighPitch >= 2.0 * rules.radioNextPitch, "the right one is an octave above the next")
            assertEquals(Ch2L4HouseRules.RADIOS, pitches.toSet().size)
        }
    }

    @Test
    fun `the rooms are numbered in the order of the way`() {
        assertEquals(listOf(1, 2, 3, 4, 5, 6), Ch2L4Room.entries.map { it.number })
    }
}
