package daio7771.everytunnel.chapter2.level3.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Pillars room's rules (F3): which object goes on which pillar, what a click does, when the Big Door is open. */
class ArchivePillarsTest {

    private val order = ArchivePillars.DEFAULT_ORDER

    /** Counters with every puzzle object picked up (`obj_<office>` = 1) and the ones in [placed] placed. */
    private fun counters(vararg placed: ArchiveObject, picked: List<ArchiveObject> = ArchivePillars.DEFAULT_ORDER): Map<String, Int> {
        val out = HashMap<String, Int>()
        for (office in ArchiveOffice.entries) if (office.obj in picked) out[office.counter] = 1
        for (obj in placed) out[obj.placedCounter] = 1
        return out
    }

    @Test
    fun `the default order is the plan's, six distinct puzzle objects`() {
        assertEquals(listOf("blueprint", "hard_hat", "flask", "geiger", "guard_light", "wire_cube"), order.map { it.id })
        assertEquals(emptyList(), ArchivePillars.problems(order))
        assertEquals(ArchivePillars.COUNT, order.toSet().size)
        assertTrue(order.none { it.loot })
    }

    @Test
    fun `an order with the wrong number, a repeat or the Loot is reported`() {
        assertTrue(ArchivePillars.problems(order.take(5)).any { "expected 6" in it })
        assertTrue(ArchivePillars.problems(order.dropLast(1) + ArchiveObject.BLUEPRINT).any { "blueprint is on more than one" in it })
        assertTrue(ArchivePillars.problems(order.dropLast(1) + ArchiveObject.LOOT).any { "loot is thrown" in it })
    }

    @Test
    fun `pillars are numbered from 1 and each takes one object`() {
        assertEquals(ArchiveObject.BLUEPRINT, ArchivePillars.objectOf(order, 1))
        assertEquals(ArchiveObject.WIRE_CUBE, ArchivePillars.objectOf(order, 6))
        assertNull(ArchivePillars.objectOf(order, 0))
        assertNull(ArchivePillars.objectOf(order, 7))
        assertEquals(3, ArchivePillars.pillarOf(order, ArchiveObject.FLASK))
        assertNull(ArchivePillars.pillarOf(order, ArchiveObject.LOOT))
        assertEquals("pillar_slot_4", ArchivePillars.slotAnchor(4))
    }

    @Test
    fun `the right object on its own pillar is placed, and the change is its placed counter`() {
        val result = ArchivePillars.place(counters(), order, 2, ArchiveObject.HARD_HAT)
        assertEquals(ArchivePillars.Result.Placed(CounterChange("placed_hard_hat", 1)), result)
    }

    @Test
    fun `another pillar's object is refused whatever the counters say, the Loot too`() {
        assertEquals(ArchivePillars.Result.Wrong, ArchivePillars.place(counters(), order, 1, ArchiveObject.HARD_HAT))
        assertEquals(ArchivePillars.Result.Wrong, ArchivePillars.place(counters(picked = emptyList()), order, 1, ArchiveObject.HARD_HAT))
        assertEquals(ArchivePillars.Result.Wrong, ArchivePillars.place(counters(), order, 1, ArchiveObject.LOOT))
        assertEquals(ArchivePillars.Result.Wrong, ArchivePillars.place(counters(), order, 0, ArchiveObject.BLUEPRINT))
        assertEquals(ArchivePillars.Result.Wrong, ArchivePillars.place(counters(), order, 7, ArchiveObject.BLUEPRINT))
    }

    @Test
    fun `a pillar already done refuses its own object again, and an object never picked up is not placed`() {
        assertEquals(ArchivePillars.Result.Already, ArchivePillars.place(counters(ArchiveObject.FLASK), order, 3, ArchiveObject.FLASK))
        assertEquals(ArchivePillars.Result.NotOwed, ArchivePillars.place(counters(picked = emptyList()), order, 3, ArchiveObject.FLASK))
        // A stray placement counter with nothing picked up still counts as placed (the nearest sane reading): it is never given twice.
        assertEquals(ArchivePillars.Result.Already, ArchivePillars.place(counters(ArchiveObject.FLASK, picked = emptyList()), order, 3, ArchiveObject.FLASK))
    }

    @Test
    fun `the door opens with the sixth and only then, counting what is placed`() {
        var placed = emptyList<ArchiveObject>()
        for ((i, obj) in order.withIndex()) {
            assertFalse(ArchivePillars.doorOpen(counters(*placed.toTypedArray()), order))
            assertEquals(i, ArchivePillars.placedCount(counters(*placed.toTypedArray()), order))
            placed = placed + obj
        }
        assertTrue(ArchivePillars.doorOpen(counters(*placed.toTypedArray()), order))
        assertEquals(6, ArchivePillars.placedCount(counters(*placed.toTypedArray()), order))
        assertTrue(ArchivePillars.isPlaced(counters(ArchiveObject.GEIGER), order, 4))
        assertFalse(ArchivePillars.isPlaced(counters(ArchiveObject.GEIGER), order, 5))
    }

    @Test
    fun `a rollback to the checkpoint's counters undoes the door and owes the objects again`() {
        val all = counters(*order.toTypedArray())
        assertTrue(ArchivePillars.doorOpen(all, order))
        assertTrue(ArchiveObjects.owed(all).isEmpty())
        val checkpoint = counters(ArchiveObject.BLUEPRINT)   // what the checkpoint had saved
        assertFalse(ArchivePillars.doorOpen(checkpoint, order))
        assertEquals(setOf(ArchiveObject.HARD_HAT, ArchiveObject.FLASK, ArchiveObject.GEIGER, ArchiveObject.GUARD_LIGHT, ArchiveObject.WIRE_CUBE), ArchiveObjects.owed(checkpoint).keys)
    }

    @Test
    fun `a pillar's blocks are told apart by their place, its slot's row and column and one level down`() {
        // The slots of two pillars five blocks apart, as the map has them (the top's cell nearest the aisle).
        val slots = listOf(Triple(24, 1, 56), Triple(24, 1, 61), Triple(36, 1, 56))
        assertEquals(1, ArchivePillars.pillarAt(slots, 24, 1, 56))     // the slot itself (the prop)
        assertEquals(1, ArchivePillars.pillarAt(slots, 23, 1, 55))     // the top, far corner
        assertEquals(1, ArchivePillars.pillarAt(slots, 23, 0, 57))     // the desk below it
        assertEquals(1, ArchivePillars.pillarAt(slots, 25, 0, 55))     // the plaque on the aisle side (the pillar's first row)
        assertEquals(1, ArchivePillars.pillarAt(slots, 25, 0, 56))     // the chalk frame, beside the slot's row
        assertEquals(2, ArchivePillars.pillarAt(slots, 24, 1, 61))
        assertEquals(3, ArchivePillars.pillarAt(slots, 35, 0, 57))     // the east pillar's frame is on its west
        assertNull(ArchivePillars.pillarAt(slots, 24, -1, 56))         // the floor
        assertNull(ArchivePillars.pillarAt(slots, 24, 2, 56))          // above the top
        assertNull(ArchivePillars.pillarAt(slots, 26, 0, 56))          // the aisle
        assertNull(ArchivePillars.pillarAt(slots, 24, 1, 58))          // between two pillars
        assertNull(ArchivePillars.pillarAt(emptyList(), 24, 1, 56))
    }
}
