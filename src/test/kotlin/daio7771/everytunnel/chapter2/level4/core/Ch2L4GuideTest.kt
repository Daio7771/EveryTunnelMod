package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.common.core.level.Position
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The guide arrow's targets, by what the player has done on the dock. */
class Ch2L4GuideTest {

    private val ids = Ch2L4Props.all() + "stairs_top"
    private val points = ids.mapIndexed { i, id -> id to Position(i * 10.0, 5.0, 0.0) }.toMap()
    private fun targets(c: Map<String, Int>) = Ch2L4Guide.targets(c) { points[it] }
    private fun lifted(id: String) = points.getValue(id).let { Position(it.x, it.y + Ch2L4Guide.HEIGHT, it.z) }

    @Test
    fun `at the start the arrow shows the three loose fuses`() {
        assertEquals((1..3).map { lifted(Ch2L4Props.fuse(it)) }, targets(emptyMap()))
    }

    @Test
    fun `a fuse taken leaves the others, and all three taken lead to the box's empty slots`() {
        var c = Ch2L4Tasks.with(emptyMap(), Ch2L4Tasks.FUSES_TAKEN, 1)
        assertEquals(listOf(2, 3).map { lifted(Ch2L4Props.fuse(it)) }, targets(c))
        for (n in 1..3) c = Ch2L4Tasks.with(c, Ch2L4Tasks.FUSES_TAKEN, n)
        c = Ch2L4Tasks.with(c, Ch2L4Tasks.FUSES, 2)
        assertEquals(listOf(1, 3).map { lifted(Ch2L4Props.fuseSlot(it)) }, targets(c))
    }

    @Test
    fun `with the fuses in it shows the recorder until the tape has played`() {
        var c = emptyMap<String, Int>()
        for (n in 1..3) c = Ch2L4Tasks.with(Ch2L4Tasks.with(c, Ch2L4Tasks.FUSES_TAKEN, n), Ch2L4Tasks.FUSES, n)
        assertEquals(listOf(lifted(Ch2L4Props.CASSETTE)), targets(c))
        c = Ch2L4Tasks.set(c, Ch2L4Tasks.CASSETTE, 1)
        assertTrue(lifted(Ch2L4Props.PANEL) in targets(c))
    }

    @Test
    fun `the cargo shows the leaks not sealed and the panel`() {
        var c = mapOf(Ch2L4Tasks.FUSES to Ch2L4Tasks.allBits(3), Ch2L4Tasks.CASSETTE to 1)
        c = Ch2L4Tasks.with(c, Ch2L4Tasks.LEAKS, 1)
        assertEquals(listOf(lifted(Ch2L4Props.leak(2)), lifted(Ch2L4Props.leak(3)), lifted(Ch2L4Props.PANEL)), targets(c))
    }

    @Test
    fun `with the cargo shipped the arrow shows the manager's terminal`() {
        val c = mapOf(Ch2L4Tasks.FUSES to Ch2L4Tasks.allBits(3), Ch2L4Tasks.CASSETTE to 1, Ch2L4Tasks.CARGO to 1)
        assertEquals(listOf(lifted(Ch2L4Props.TASKLIST)), targets(c))
    }

    @Test
    fun `after the list it shows the control cabin until the player is in it, then nothing during the fight, and with the bunker open the head of the stairs`() {
        var c = mapOf(
            Ch2L4Tasks.FUSES to Ch2L4Tasks.allBits(3), Ch2L4Tasks.CASSETTE to 1, Ch2L4Tasks.CARGO to 1,
            Ch2L4Tasks.TASKLIST to Ch2L4Tasks.allBits(Ch2L4Tasks.LIST_COUNT),
        )
        assertEquals(listOf(lifted(Ch2L4Props.CRANE_POST)), targets(c))
        c = c + (Ch2L4Tasks.RUN_SAFE to 1)
        assertEquals(emptyList(), targets(c))
        c = c + (Ch2L4Tasks.BUNKER_OPEN to 1)
        assertEquals(listOf(lifted("stairs_top")), targets(c))
    }

    @Test
    fun `the radio hint points at its radio alone, and survives a death's count`() {
        val id = Ch2L4Props.radio(3)
        val at = Position(1.0, -9.0, 2.0)
        val c = mapOf(Ch2L4Tasks.HOUSE_RADIO_HINT to 3, Ch2L4Tasks.BUNKER_OPEN to 1)
        assertEquals(listOf(Position(at.x, at.y + Ch2L4Guide.RADIO_HEIGHT, at.z)), Ch2L4Guide.targets(c) { if (it == id) at else null })
        val now = mapOf(Ch2L4Tasks.HOUSE_RADIO_FAILS to 2, Ch2L4Tasks.HOUSE_VALVE to 1)
        assertEquals(mapOf(Ch2L4Tasks.BUNKER_OPEN to 1, Ch2L4Tasks.HOUSE_RADIO_FAILS to 2), Ch2L4Tasks.restored(mapOf(Ch2L4Tasks.BUNKER_OPEN to 1), now))
    }

    @Test
    fun `nearest and hidden`() {
        val a = Position(0.0, 0.0, 0.0)
        val b = Position(10.0, 0.0, 0.0)
        assertEquals(b, Ch2L4Guide.nearest(listOf(a, b), Position(9.0, 0.0, 0.0)))
        assertNull(Ch2L4Guide.nearest(emptyList(), a))
        assertTrue(Ch2L4Guide.hidden(a, Position(1.0, 1.0, 1.0)))
        assertEquals(false, Ch2L4Guide.hidden(a, Position(5.0, 0.0, 0.0)))
    }
}
