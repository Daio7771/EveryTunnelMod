package daio7771.everytunnel.chapter2.level3.core

import daio7771.everytunnel.chapter2.core.MapPlan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The library's ending (F12C): the white's order and times, the door's moment, how it opens and where it is crossed, and the map's plug and door as the jar has them. */
class ArchiveLibraryEndTest {

    private val plan = MapPlan.load(Ch2L3Files.PLAN)

    @Test
    fun `the white goes from the desk outwards, the nearer the sooner, within a little chance`() {
        val near = ArchiveLibraryEnd.threshold(2.0, 30.0, 1, 1, 1)
        val far = ArchiveLibraryEnd.threshold(28.0, 30.0, 1, 1, 1)
        assertTrue(near < far, "the near block ($near) should go before the far one ($far)")
        assertTrue(near in 0.0..1.0 && far in 0.0..1.0)
        // The chance never lets a block in the middle go before one at the desk.
        for (x in 0 until 40) for (z in 0 until 40) {
            assertTrue(ArchiveLibraryEnd.threshold(0.0, 30.0, x, 0, z) <= ArchiveLibraryEnd.SPREAD + 1e-9)
            assertTrue(ArchiveLibraryEnd.threshold(30.0, 30.0, x, 0, z) >= 1.0 - ArchiveLibraryEnd.SPREAD - 1e-9)
        }
        // The same block always has the same time.
        assertEquals(ArchiveLibraryEnd.threshold(9.0, 30.0, 3, 4, 5), ArchiveLibraryEnd.threshold(9.0, 30.0, 3, 4, 5))
    }

    @Test
    fun `a block past the farthest goes with the last and with no reach everything goes last`() {
        assertEquals(ArchiveLibraryEnd.threshold(30.0, 30.0, 4, 5, 6), ArchiveLibraryEnd.threshold(99.0, 30.0, 4, 5, 6))
        assertEquals(ArchiveLibraryEnd.threshold(30.0, 30.0, 4, 5, 6), ArchiveLibraryEnd.threshold(5.0, 0.0, 4, 5, 6))
    }

    @Test
    fun `the white's share grows to one at its end and the door comes after it`() {
        assertEquals(0.0, ArchiveLibraryEnd.share(0))
        assertEquals(0.5, ArchiveLibraryEnd.share(ArchiveLibraryEnd.WHITE_TICKS / 2))
        assertEquals(1.0, ArchiveLibraryEnd.share(ArchiveLibraryEnd.WHITE_TICKS * 3))
        assertFalse(ArchiveLibraryEnd.spread(ArchiveLibraryEnd.WHITE_TICKS - 1))
        assertTrue(ArchiveLibraryEnd.spread(ArchiveLibraryEnd.WHITE_TICKS))
        assertFalse(ArchiveLibraryEnd.doorThere(ArchiveLibraryEnd.WHITE_TICKS))
        assertTrue(ArchiveLibraryEnd.doorThere(ArchiveLibraryEnd.WHITE_TICKS + ArchiveLibraryEnd.DOOR_DELAY_TICKS))
    }

    @Test
    fun `a player is in the doorway only inside the leaf's width and past its face`() {
        // A leaf of blocks 10..12, its face at z 5.0 on the hall's side: the doorway is what lies north of the face (smaller z).
        assertTrue(ArchiveLibraryEnd.entersDoorway(11.5, 4.9, 10, 12, 5.0))
        assertTrue(ArchiveLibraryEnd.entersDoorway(10.0, 2.0, 10, 12, 5.0))
        assertFalse(ArchiveLibraryEnd.entersDoorway(11.5, 5.0, 10, 12, 5.0), "still in front of the face")
        assertFalse(ArchiveLibraryEnd.entersDoorway(11.5, 7.0, 10, 12, 5.0), "in the hall")
        assertFalse(ArchiveLibraryEnd.entersDoorway(9.5, 4.0, 10, 12, 5.0), "beside the leaf")
        assertFalse(ArchiveLibraryEnd.entersDoorway(13.5, 4.0, 10, 12, 5.0), "beside the leaf")
    }

    @Test
    fun `the door slides open column by column from the west, after a short wait`() {
        assertEquals(listOf(0, 1, 2), (0 until ArchiveLibraryEnd.DOOR_COLUMNS).map { ArchiveLibraryEnd.ring(it) })
        assertEquals(0, ArchiveLibraryEnd.ringsOpen(0))
        assertEquals(0, ArchiveLibraryEnd.ringsOpen(ArchiveLibraryEnd.OPEN_DELAY_TICKS - 1), "it waits first")
        assertEquals(1, ArchiveLibraryEnd.ringsOpen(ArchiveLibraryEnd.OPEN_DELAY_TICKS))
        assertEquals(2, ArchiveLibraryEnd.ringsOpen(ArchiveLibraryEnd.OPEN_DELAY_TICKS + ArchiveLibraryEnd.RING_TICKS))
        assertEquals(3, ArchiveLibraryEnd.ringsOpen(10_000), "never more than the three columns")
        val since = ArchiveLibraryEnd.OPEN_DELAY_TICKS
        assertTrue(ArchiveLibraryEnd.columnOpen(0, since), "the west column goes first")
        assertFalse(ArchiveLibraryEnd.columnOpen(1, since) || ArchiveLibraryEnd.columnOpen(2, since))
        assertFalse(ArchiveLibraryEnd.slideDone(since))
        assertTrue(ArchiveLibraryEnd.slideDone(ArchiveLibraryEnd.OPEN_DELAY_TICKS + 2 * ArchiveLibraryEnd.RING_TICKS))
    }

    @Test
    fun `a player near the door opens it and one far from it does not`() {
        assertTrue(ArchiveLibraryEnd.near(5.0, 5.0, 5.0, 5.0 + ArchiveLibraryEnd.DOOR_OPEN_DISTANCE))
        assertFalse(ArchiveLibraryEnd.near(5.0, 5.0, 5.0, 6.0 + ArchiveLibraryEnd.DOOR_OPEN_DISTANCE))
    }

    @Test
    fun `the white is as long as its sound and the drone's name is the one the game plays`() {
        assertEquals(15 * 20, ArchiveLibraryEnd.WHITE_TICKS)
        assertEquals("event.ch2l3.library_white", ArchiveLibraryEnd.SOUND_EVENT)
        assertTrue(ArchiveLibraryEnd.MAX_PER_TICK > 0)
    }

    @Test
    fun `the plan has the plug of the library's north wall, wall when shut and air when open`() {
        val gates = ArchiveLibraryEnd.PLUG_GATES.map { assertNotNull(plan.gate(it), "no gate $it") }
        for (gate in gates) {
            assertEquals("shut", gate.built)
            assertEquals("minecraft:air", gate.states["open"])
            assertTrue(gate.states.getValue("shut").startsWith("every_tunnel:office_"), "the shut plug is wall: ${gate.states["shut"]}")
        }
        val cells = gates.flatMap { it.cells }
        assertEquals(24, cells.size, "6 wide and 4 high")
        assertEquals(1, cells.map { it.z }.toSet().size, "one wall")
        assertEquals(setOf(0, 1, 2, 3), cells.map { it.y }.toSet())
        assertEquals(6, cells.map { it.x }.toSet().size)
    }

    @Test
    fun `the plan has the door's leaf, three columns of four in one row, built shut and air when open`() {
        val gates = (0 until ArchiveLibraryEnd.DOOR_COLUMNS).flatMap { column ->
            ArchiveLibraryEnd.DOOR_MATERIALS.map { assertNotNull(plan.gate(ArchiveLibraryEnd.columnGate(column, it)), "no gate for column $column") }
        }
        for (gate in gates) {
            assertEquals("shut", gate.built, gate.id)
            assertEquals("minecraft:air", gate.states["open"], gate.id)
            assertEquals(setOf("shut", "open"), gate.states.keys, "a plain door: no eyes, no lit state")
        }
        val cells = gates.flatMap { it.cells }
        assertEquals(ArchiveLibraryEnd.DOOR_COLUMNS * 4, cells.size, "3 wide and 4 high")
        assertEquals(cells.size, cells.map { Triple(it.x, it.y, it.z) }.toSet().size, "no cell twice")
        assertEquals(1, cells.map { it.z }.toSet().size, "one row")
        assertEquals(ArchiveLibraryEnd.DOOR_COLUMNS, cells.map { it.x }.toSet().size)
        assertEquals((0..3).toSet(), cells.map { it.y }.toSet())
        assertEquals(null, plan.gate("final_door_eyes"), "the ender eyes are gone")
    }
}
