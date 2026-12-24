package daio7771.everytunnel.chapter2.level3.core

import daio7771.everytunnel.chapter2.core.MapPlan
import daio7771.everytunnel.chapter2.prologue.core.Cell
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The garages' distortion (F7.5b) as the jar's map and `level.json` have it: the lights from the first corridor, the bookshelves from the third hall, the dartboards from the fourth. */
class ArchiveGaragesTest {

    private val data = Ch2L3Data.parse(emptyMap(), Ch2L3Files.readAllBundled())
    private val plan = MapPlan.load(Ch2L3Files.PLAN)

    /** The hall (1 to 7) whose zone holds plan cell [c], or null. */
    private fun hallOf(c: Cell): Int? {
        val x = plan.worldX(c.x) + 0.5
        val y = plan.worldY(c.y) + 0.5
        val z = plan.worldZ(c.z) + 0.5
        return (1..7).firstOrNull { data.anchors.zone("zone_garage_$it")!!.box.contains(x, y, z) }
    }

    /** How many cells of each hall are set to a block whose id starts with [prefix] (the fills are the plan's, and no later fill covers them). */
    private fun cellsByHall(prefix: String): Map<Int, Int> {
        val out = HashMap<Int, Int>()
        for (fill in plan.fills.filter { it.block.startsWith(prefix) }) {
            for (x in fill.from.x..fill.to.x) for (y in fill.from.y..fill.to.y) for (z in fill.from.z..fill.to.z) {
                val hall = hallOf(Cell(x, y, z)) ?: continue
                out[hall] = (out[hall] ?: 0) + 1
            }
        }
        return out
    }

    @Test
    fun `the lights flicker from the first corridor on (the corridors and halls 2 to 7), and the first hall's stay as they are`() {
        assertEquals(emptyList(), data.problems)
        val lights = data.level.lights
        for (k in 2..7) assertEquals("flicker", lights["zone_garage_$k"], "hall $k")
        for (k in 1..6) assertEquals("flicker", lights["zone_corridor_$k"], "corridor $k")
        assertFalse("zone_garage_1" in lights, "hall 1 is clean")
    }

    @Test
    fun `bookshelves stand in the halls from the third on, three high, and the first two have none`() {
        val shelves = cellsByHall("every_tunnel:bookshelf[")
        assertEquals(setOf(3, 4, 5, 6, 7), shelves.keys)
        // A run is three blocks high, so every hall's count is a multiple of three.
        for ((hall, count) in shelves) assertEquals(0, count % 3, "hall $hall: $count shelf blocks are not whole runs")
    }

    @Test
    fun `dartboards hang whole in the halls from the fourth on, each with its tray, and the earlier halls have none`() {
        val parts = cellsByHall("every_tunnel:dartboard[")
        val trays = cellsByHall("every_tunnel:dart_tray[")
        assertEquals(setOf(4, 5, 6, 7), parts.keys)
        assertEquals(setOf(4, 5, 6, 7), trays.keys)
        for ((hall, count) in parts) assertEquals(9 * trays.getValue(hall), count, "hall $hall: the board's parts are not nine per tray")
        // Every part of the nine is there, as many times as there are boards.
        val all = plan.fills.filter { it.block.startsWith("every_tunnel:dartboard[") }.map { it.block }
        for (col in 0..2) for (row in 0..2) {
            val n = all.count { "col=$col," in it && "row=$row]" in it }
            assertTrue(n > 0, "no board has its part col=$col row=$row")
        }
        // The trays are empty: decoration, not darts to take.
        assertTrue(plan.fills.filter { it.block.startsWith("every_tunnel:dart_tray[") }.all { "has=false" in it.block })
    }

    @Test
    fun `the later halls' events are in level_json, each with its anchor standing in its hall's zone`() {
        assertEquals(emptyList(), data.problems)
        val garages = data.level.garages
        assertEquals("zone_garage_5", garages.hunters!!.zone)
        assertEquals("zone_garage_6", garages.scientist!!.zone)
        assertEquals("zone_garage_7", garages.guard!!.zone)
        for ((zone, anchor) in listOf(garages.hunters!!.zone to garages.hunters!!.anchor, garages.scientist!!.zone to garages.scientist!!.anchor, garages.guard!!.zone to garages.guard!!.anchor)) {
            val p = data.anchors.point(anchor)!!.position
            assertTrue(data.anchors.zone(zone)!!.box.contains(p.x, p.y, p.z), "$anchor is outside $zone")
        }
    }

    @Test
    fun `the hunters appear at the far end of hall 5 and the scientist stands at the far end of hall 6, away from the way in`() {
        // Hall 5 runs east (the way in is at its west end) and hall 6 west (the way in is at its east end).
        val garages = data.level.garages
        val way5 = data.anchors.point("garage_5_in")!!
        val hunters = data.anchors.point(garages.hunters!!.anchor)!!
        assertTrue(hunters.position.x - way5.position.x > 25, "the hunters are only ${hunters.position.x - way5.position.x} blocks along hall 5")
        assertEquals(90f, hunters.yaw, "they face west, back along the hall")
        val way6 = data.anchors.point("garage_6_in")!!
        val man = data.anchors.point(garages.scientist!!.anchor)!!
        assertTrue(way6.position.x - man.position.x > 25, "the scientist is only ${way6.position.x - man.position.x} blocks along hall 6")
        assertEquals(90f, man.yaw, "he faces west, away from a player coming in from the east")
    }

    @Test
    fun `the broken Guard stands in a cell behind a three by two window in the last hall's south wall, facing it`() {
        val guard = data.anchors.point(data.level.garages.guard!!.anchor)!!
        val hole = data.anchors.point("tp_hole")!!.position
        assertEquals(180f, guard.yaw, "it faces north, into the hall")
        assertTrue(guard.position.z > hole.z + 8, "it stands south of the hole's line, behind the wall")
        val window = plan.fills.filter { it.block == "minecraft:glass" }
        assertEquals(1, window.size, "one window")
        val w = window.single()
        assertEquals(2, w.to.x - w.from.x, "three wide")
        assertEquals(1, w.to.y - w.from.y, "two high")
        assertEquals(w.from.z, w.to.z, "one block thick: a wall")
        assertTrue(guard.position.x in plan.worldX(w.from.x).toDouble()..plan.worldX(w.to.x) + 1.0, "it stands behind the window, not beside it")
        assertTrue(guard.position.z > plan.worldZ(w.from.z) + 1.0, "it stands on the far side of the glass")
        // The window is where the hole is: the hall's zone holds the cell too, so the Guard's event begins when a player is in the hall.
        val zone = data.anchors.zone("zone_garage_7")!!.box
        assertTrue(zone.contains(guard.position.x, guard.position.y, guard.position.z))
    }
}
