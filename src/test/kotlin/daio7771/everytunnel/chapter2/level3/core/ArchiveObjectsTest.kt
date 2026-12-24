package daio7771.everytunnel.chapter2.level3.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ArchiveObjectsTest {

    /** Applies the change a pickup or a throw decided, as `Ch2L3Objects` writes it (a counter of 0 is not kept). */
    private fun Map<String, Int>.with(change: CounterChange?): Map<String, Int> {
        assertNotNull(change)
        return (this + (change.key to change.value)).filterValues { it != 0 }
    }

    @Test
    fun `nothing is owed at the start and every prop stands`() {
        val none = emptyMap<String, Int>()
        assertTrue(ArchiveObjects.owed(none).isEmpty())
        for (office in ArchiveOffice.entries) assertTrue(ArchiveObjects.propPresent(none, office), office.id)
    }

    @Test
    fun `picking up a puzzle object owes it once and takes its prop away`() {
        for (office in ArchiveOffice.entries.filter { !it.obj.loot }) {
            val counters = emptyMap<String, Int>().with(ArchiveObjects.pickUp(emptyMap(), office))
            assertEquals(mapOf(office.obj to 1), ArchiveObjects.owed(counters), office.id)
            assertTrue(!ArchiveObjects.propPresent(counters, office), office.id)
            // the other props are untouched
            for (other in ArchiveOffice.entries.filter { it != office }) assertTrue(ArchiveObjects.propPresent(counters, other), other.id)
        }
    }

    @Test
    fun `a second pickup of the same office does nothing`() {
        val counters = mapOf(ArchiveOffice.FLASK.counter to 1)
        assertNull(ArchiveObjects.pickUp(counters, ArchiveOffice.FLASK))
        assertEquals(mapOf(ArchiveObject.FLASK to 1), ArchiveObjects.owed(counters))
    }

    @Test
    fun `the two Loot offices give one Loot each and no more`() {
        var counters = emptyMap<String, Int>().with(ArchiveObjects.pickUp(emptyMap(), ArchiveOffice.LOOT_A))
        assertEquals(mapOf(ArchiveObject.LOOT to 1), ArchiveObjects.owed(counters))
        counters = counters.with(ArchiveObjects.pickUp(counters, ArchiveOffice.LOOT_B))
        assertEquals(mapOf(ArchiveObject.LOOT to 2), ArchiveObjects.owed(counters))
        assertEquals(ArchiveObjects.MAX_LOOT, ArchiveObjects.lootPicked(counters))
        // both props are gone and neither can be taken again
        assertNull(ArchiveObjects.pickUp(counters, ArchiveOffice.LOOT_A))
        assertNull(ArchiveObjects.pickUp(counters, ArchiveOffice.LOOT_B))
    }

    @Test
    fun `throwing uses one Loot at a time and never below none`() {
        var counters = mapOf(ArchiveOffice.LOOT_A.counter to 1, ArchiveOffice.LOOT_B.counter to 1)
        counters = counters.with(ArchiveObjects.throwLoot(counters))
        assertEquals(mapOf(ArchiveObject.LOOT to 1), ArchiveObjects.owed(counters))
        counters = counters.with(ArchiveObjects.throwLoot(counters))
        assertTrue(ArchiveObjects.owed(counters).isEmpty())
        assertNull(ArchiveObjects.throwLoot(counters))
        assertEquals(2, counters[ArchiveObjects.LOOT_THROWN])
    }

    @Test
    fun `a throw with no Loot picked up is refused`() {
        assertNull(ArchiveObjects.throwLoot(emptyMap()))
        // a stray thrown counter without a pickup (a damaged save) is read as nothing thrown
        val stray = mapOf(ArchiveObjects.LOOT_THROWN to 2)
        assertEquals(0, ArchiveObjects.lootThrown(stray))
        assertNull(ArchiveObjects.throwLoot(stray))
    }

    @Test
    fun `Loot thrown is never more than picked up`() {
        val counters = mapOf(ArchiveOffice.LOOT_A.counter to 1, ArchiveObjects.LOOT_THROWN to 7)
        assertEquals(1, ArchiveObjects.lootThrown(counters))
        assertTrue(ArchiveObjects.owed(counters).isEmpty())
        val negative = mapOf(ArchiveOffice.LOOT_A.counter to 1, ArchiveObjects.LOOT_THROWN to -3)
        assertEquals(0, ArchiveObjects.lootThrown(negative))
        assertEquals(mapOf(ArchiveObject.LOOT to 1), ArchiveObjects.owed(negative))
    }

    @Test
    fun `a placed puzzle object is no longer owed`() {
        val picked = mapOf(ArchiveOffice.GEIGER.counter to 1)
        assertEquals(mapOf(ArchiveObject.GEIGER to 1), ArchiveObjects.owed(picked))
        val placed = picked + (ArchiveObject.GEIGER.placedCounter to 1)
        assertTrue(ArchiveObjects.owed(placed).isEmpty())
        // the prop stays gone: it was picked up
        assertTrue(!ArchiveObjects.propPresent(placed, ArchiveOffice.GEIGER))
    }

    @Test
    fun `a placement of something never picked up owes nothing`() {
        val odd = mapOf(ArchiveObject.HARD_HAT.placedCounter to 1)
        assertTrue(ArchiveObjects.owed(odd).isEmpty())
        assertTrue(ArchiveObjects.propPresent(odd, ArchiveOffice.HARD_HAT))
    }

    @Test
    fun `any positive counter reads as picked up and one object is owed once`() {
        val odd = mapOf(ArchiveOffice.BLUEPRINT.counter to 5, ArchiveOffice.FLASK.counter to -2)
        assertEquals(mapOf(ArchiveObject.BLUEPRINT to 1), ArchiveObjects.owed(odd))
        assertTrue(ArchiveObjects.propPresent(odd, ArchiveOffice.FLASK))
    }

    @Test
    fun `unknown keys are ignored`() {
        val counters = mapOf("obj_nothing" to 1, "placed_nothing" to 1, "something_else" to 4, ArchiveOffice.FLASK.counter to 1)
        assertEquals(mapOf(ArchiveObject.FLASK to 1), ArchiveObjects.owed(counters))
    }

    @Test
    fun `a checkpoint's counters give back exactly what was held then`() {
        // Pick up the hard hat and one Loot, take the checkpoint, then pick up the flask and throw the Loot: dying goes back to the snapshot.
        var counters = emptyMap<String, Int>()
        counters = counters.with(ArchiveObjects.pickUp(counters, ArchiveOffice.HARD_HAT))
        counters = counters.with(ArchiveObjects.pickUp(counters, ArchiveOffice.LOOT_A))
        val snapshot = counters
        counters = counters.with(ArchiveObjects.pickUp(counters, ArchiveOffice.FLASK))
        counters = counters.with(ArchiveObjects.throwLoot(counters))
        assertEquals(mapOf(ArchiveObject.HARD_HAT to 1, ArchiveObject.FLASK to 1), ArchiveObjects.owed(counters))
        assertEquals(mapOf(ArchiveObject.HARD_HAT to 1, ArchiveObject.LOOT to 1), ArchiveObjects.owed(snapshot))
        assertTrue(ArchiveObjects.propPresent(snapshot, ArchiveOffice.FLASK))
        assertTrue(!ArchiveObjects.propPresent(snapshot, ArchiveOffice.HARD_HAT))
    }

    @Test
    fun `the catalogue lines up with the offices and the items`() {
        assertEquals(8, ArchiveOffice.entries.size)
        assertEquals(7, ArchiveObject.entries.size)
        assertEquals(2, ArchiveOffice.entries.count { it.obj.loot })
        // every object has an office, and the ids are unique
        for (obj in ArchiveObject.entries) assertTrue(ArchiveOffice.entries.any { it.obj == obj }, obj.id)
        assertEquals(ArchiveOffice.entries.size, ArchiveOffice.entries.map { it.id }.toSet().size)
        assertEquals(ArchiveObject.entries.size, ArchiveObject.entries.map { it.itemId }.toSet().size)
        assertEquals("archive_hard_hat", ArchiveObject.HARD_HAT.itemId)
        assertEquals("obj_loot_b", ArchiveOffice.LOOT_B.counter)
        assertEquals("prop_wire_cube", ArchiveOffice.WIRE_CUBE.anchor)
        assertEquals(ArchiveObject.GUARD_LIGHT, ArchiveObject.byId("guard_light"))
        assertNull(ArchiveObject.byId("nope"))
        assertEquals(ArchiveOffice.LOOT_A, ArchiveOffice.byId("loot_a"))
    }

    @Test
    fun `every counter this phase writes is listed once`() {
        val keys = ArchiveObjects.allKeys()
        assertEquals(keys.size, keys.toSet().size)
        assertTrue(ArchiveObjects.LOOT_THROWN in keys)
        assertTrue("obj_loot_a" in keys && "placed_blueprint" in keys)
        assertTrue("placed_loot" !in keys)
    }
}
