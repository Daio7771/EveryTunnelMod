package daio7771.everytunnel.chapter2.level3.core

import daio7771.everytunnel.chapter2.core.MapPlan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The library's map (F12B-1) as the jar has it: its zone, its anchors and where they stand. */
class ArchiveLibraryTest {

    private val data = Ch2L3Data.parse(emptyMap(), Ch2L3Files.readAllBundled())
    private val plan = MapPlan.load(Ch2L3Files.PLAN)

    @Test
    fun `the jar has the library's zone and every anchor it names, inside the zone`() {
        assertEquals(emptyList(), data.problems)
        val zone = assertNotNull(data.anchors.zone(ArchiveLibrary.ZONE), "no zone ${ArchiveLibrary.ZONE}").box
        for (id in ArchiveLibrary.anchors()) {
            val p = assertNotNull(data.anchors.point(id), "no anchor $id").position
            assertTrue(zone.contains(p.x, p.y, p.z), "$id lies outside the library")
        }
    }

    @Test
    fun `the five book spots and the five places on the desk each have a cell of their own`() {
        val cells = ArchiveLibrary.anchors().drop(2).map {
            val p = data.anchors.point(it)!!.position
            Triple(Math.floor(p.x).toInt(), Math.floor(p.y).toInt(), Math.floor(p.z).toInt())
        }
        assertEquals(2 * ArchiveLibrary.BOOKS, cells.size)
        assertEquals(cells.size, cells.toSet().size, "two spots share a cell")
    }

    @Test
    fun `the library lies inside the plan's cleared box, east of the rest of the level`() {
        val (lo, hi) = plan.clear
        val zone = assertNotNull(data.anchors.zone(ArchiveLibrary.ZONE)).box
        assertTrue(zone.minX >= plan.worldX(lo.x) && zone.maxX <= plan.worldX(hi.x), "the library's x is outside the cleared box")
        assertTrue(zone.minZ >= plan.worldZ(lo.z) && zone.maxZ <= plan.worldZ(hi.z), "the library's z is outside the cleared box")
        val past = assertNotNull(data.anchors.zone(ArchivePast.ZONE)).box
        assertTrue(zone.minX > past.maxX, "the library is not east of the Past hall")
    }

    @Test
    fun `the book spots stand on a cart or the catalogue or the floor, the places on a counter, as the plan builds them`() {
        for (n in 1..ArchiveLibrary.BOOKS) {
            val p = data.anchors.point(ArchiveLibrary.bookAnchor(n))!!.position
            val y = Math.floor(p.y).toInt() - plan.origin.y
            assertTrue(y == 0 || y == 1, "book $n at plan y $y")
            if (y == 1) {
                val below = block(Math.floor(p.x).toInt(), y - 1, Math.floor(p.z).toInt())
                assertTrue(below.startsWith("every_tunnel:book_cart[") || below.startsWith("every_tunnel:card_catalog["), "book $n stands on $below")
            }
            val own = block(Math.floor(p.x).toInt(), y, Math.floor(p.z).toInt())
            assertEquals("minecraft:air", own, "book $n is inside $own")
        }
        for (n in 1..ArchiveLibrary.BOOKS) {
            val p = data.anchors.point(ArchiveLibrary.returnAnchor(n))!!.position
            assertEquals(1, Math.floor(p.y).toInt() - plan.origin.y, "place $n is over the counter")
            val below = block(Math.floor(p.x).toInt(), 0, Math.floor(p.z).toInt())
            assertTrue(below.startsWith("every_tunnel:library_counter["), "place $n is over $below")
        }
    }

    @Test
    fun `a spot out of range is refused`() {
        assertFailsWith<IllegalArgumentException> { ArchiveLibrary.bookAnchor(0) }
        assertFailsWith<IllegalArgumentException> { ArchiveLibrary.returnAnchor(ArchiveLibrary.BOOKS + 1) }
    }

    @Test
    fun `the counter's first number is honest and the others are not`() {
        assertEquals(ArchiveLibrary.BOOKS, ArchiveLibrary.DENOMINATORS.size)
        assertEquals(ArchiveLibrary.BOOKS.toString(), ArchiveLibrary.denominator(1))
        for (n in 2..ArchiveLibrary.BOOKS) {
            assertNotEquals(ArchiveLibrary.BOOKS.toString(), ArchiveLibrary.denominator(n), "the denominator after $n books")
        }
        assertEquals(ArchiveLibrary.DENOMINATORS.size, ArchiveLibrary.DENOMINATORS.toSet().size, "each book shows a different number")
    }

    @Test
    fun `the arrival gives the player a moment before and after the white clears`() {
        assertTrue(ArchiveLibrary.ARRIVAL_SILENCE_TICKS > 0)
        assertTrue(ArchiveLibrary.ARRIVAL_CLEAR_SECONDS > 0f)
        // The Pale man's deaf spell is longer than the white's clearing, so that nobody is caught while they cannot see.
        assertTrue(ArchiveLibrary.PALE_GRACE_TICKS > ArchiveLibrary.ARRIVAL_SILENCE_TICKS + ArchiveLibrary.ARRIVAL_CLEAR_SECONDS * 20)
    }

    @Test
    fun `no counter for a number of books out of range`() {
        assertFailsWith<IllegalArgumentException> { ArchiveLibrary.denominator(0) }
        assertFailsWith<IllegalArgumentException> { ArchiveLibrary.denominator(ArchiveLibrary.BOOKS + 1) }
    }

    /** The plan's block at world x and z, plan y: the last fill that holds it, or air. */
    private fun block(worldX: Int, y: Int, worldZ: Int): String {
        val x = worldX - plan.origin.x
        val z = worldZ - plan.origin.z
        val fill = plan.fills.lastOrNull { x in it.from.x..it.to.x && y in it.from.y..it.to.y && z in it.from.z..it.to.z } ?: return "minecraft:air"
        return fill.blockAt(x, y, z)
    }
}
