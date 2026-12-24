package daio7771.everytunnel.chapter2.level3.core

import com.google.gson.JsonParser
import daio7771.everytunnel.chapter2.core.MapPlan
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The maze's red walls and checkpoint 3 (F6): the rules in `level.json`, the counters, and when a wall counts as crossed. */
class ArchiveRedWallsTest {

    private val rules = Ch2L3RedWallRules.DEFAULT
    private val data = Ch2L3Data.parse(emptyMap(), Ch2L3Files.readAllBundled())

    private fun read(json: String) =
        Ch2L3Level.parse(JsonParser.parseString("""{"checkpoints": [{"id": "a", "anchor": "x"}]${if (json.isEmpty()) "" else ", $json"}}""").asJsonObject)

    // --- the data ---

    @Test
    fun `the jar's red walls read without a problem, each with an anchor and a plan gate of its name, open as built`() {
        assertEquals(emptyList(), data.problems)
        assertEquals(listOf("redwall_1", "redwall_2", "redwall_3"), data.level.redWalls.walls)
        assertEquals(Ch2L3RedWallRules.DEFAULT, data.level.redWalls)
        val plan = MapPlan.load(Ch2L3Files.PLAN)
        for (wall in data.level.redWalls.walls) {
            assertNotNull(data.anchors.point(wall), wall)
            val gate = plan.gate(wall) ?: error("the plan has no gate $wall")
            assertEquals("open", gate.built, wall)
            assertEquals("minecraft:air", gate.states["open"], wall)
            assertEquals("minecraft:iron_bars", gate.states["shut"], wall)  // shut: iron bars (it was red glass panes)
            assertEquals(12, gate.cells.size, "$wall: an opening 1 x 3 wide and 4 high")
        }
    }

    @Test
    fun `each wall's anchor yaw is a way through the opening, and the player a few blocks beyond it has crossed, a few before it has not`() {
        for (wall in data.level.redWalls.walls) {
            val a = data.anchors.point(wall)!!
            assertTrue(a.yaw in listOf(0f, 90f, 180f, 270f), "$wall: yaw ${a.yaw}")
            val yaw = Math.toRadians(a.yaw.toDouble())
            val fx = -sin(yaw)
            val fz = cos(yaw)
            assertTrue(ArchiveRedWalls.crossed(rules, a.position.x, a.position.z, a.yaw, a.position.x + 4 * fx, a.position.z + 4 * fz), wall)
            assertFalse(ArchiveRedWalls.crossed(rules, a.position.x, a.position.z, a.yaw, a.position.x - 4 * fx, a.position.z - 4 * fz), wall)
        }
    }

    @Test
    fun `checkpoint 3 is the ventilation, taken in its zone, standing where its anchor says`() {
        val third = data.level.checkpoints[2]
        assertEquals("ventilation", third.id)
        assertEquals("cp3_ventilation", third.anchor)
        val p = data.anchors.point(third.anchor)!!.position
        assertTrue(data.anchors.zone(third.zone!!)!!.box.contains(p.x, p.y, p.z))
        assertEquals("ventilation", data.level.checkpointAhead("pillars") { it == "zone_ventilation" }?.id)
        assertEquals("cp3_ventilation", data.level.restartAnchor("ventilation"))
    }

    @Test
    fun `bad red wall rules are reported and the usable ones kept`() {
        val ok = read(""""redWalls": {"walls": ["a", "b"], "closeDistance": 3, "reach": 8, "sideReach": 2}""")
        assertEquals(emptyList(), ok.problems)
        assertEquals(Ch2L3RedWallRules(listOf("a", "b"), 3.0, 8.0, 2.0), ok.level.redWalls)

        val twice = read(""""redWalls": {"walls": ["a", "a"]}""")
        assertTrue(twice.problems.any { "listed twice" in it })
        assertEquals(rules.walls, twice.level.redWalls.walls)

        val notNames = read(""""redWalls": {"walls": ["a", 7]}""")
        assertTrue(notNames.problems.any { "redWalls.walls" in it })
        assertEquals(rules.walls, notNames.level.redWalls.walls)

        val order = read(""""redWalls": {"closeDistance": 5, "reach": 4}""")
        assertTrue(order.problems.any { "reach must be more than closeDistance" in it })

        val typo = read(""""redWalls": {"closeDistanse": 1}""")
        assertTrue(typo.problems.any { "closeDistanse" in it })

        val none = read("")
        assertEquals(emptyList(), none.problems)
        assertEquals(rules, none.level.redWalls)
    }

    @Test
    fun `a hunter post waits for the Big Door only when the file says so`() {
        val r = read(""""hunters": {"posts": [{"id": "a", "anchor": "x"}, {"id": "b", "anchor": "y", "afterBigDoor": true}]}""")
        assertEquals(emptyList(), r.problems)
        assertEquals(listOf(false, true), r.level.hunters.posts.map { it.afterDoor })
    }

    // --- the counters ---

    @Test
    fun `a wall is closed by its counter alone, and the closed ones are counted`() {
        assertEquals("redwall_2_closed", ArchiveRedWalls.counter("redwall_2"))
        assertFalse(ArchiveRedWalls.isClosed(emptyMap(), "redwall_1"))
        val counters = mapOf("redwall_1_closed" to 1, "redwall_3_closed" to 0, "redwall_2_closed" to 1)
        assertTrue(ArchiveRedWalls.isClosed(counters, "redwall_1"))
        assertFalse(ArchiveRedWalls.isClosed(counters, "redwall_3"))
        assertEquals(2, ArchiveRedWalls.closedCount(counters, rules))
        assertEquals(0, ArchiveRedWalls.closedCount(emptyMap(), rules))
    }

    // --- crossing ---

    @Test
    fun `crossing counts in the direction of the way, whichever way that faces`() {
        // Yaw 270 faces east (+x), 90 west (-x), 0 south (+z), 180 north (-z).
        assertTrue(ArchiveRedWalls.crossed(rules, 10.5, 20.5, 270f, 14.5, 20.5))
        assertFalse(ArchiveRedWalls.crossed(rules, 10.5, 20.5, 270f, 6.5, 20.5))
        assertTrue(ArchiveRedWalls.crossed(rules, 10.5, 20.5, 90f, 6.5, 20.5))
        assertFalse(ArchiveRedWalls.crossed(rules, 10.5, 20.5, 90f, 14.5, 20.5))
        assertTrue(ArchiveRedWalls.crossed(rules, 10.5, 20.5, 0f, 10.5, 24.5))
        assertFalse(ArchiveRedWalls.crossed(rules, 10.5, 20.5, 0f, 10.5, 16.5))
        assertTrue(ArchiveRedWalls.crossed(rules, 10.5, 20.5, 180f, 10.5, 16.5))
        assertFalse(ArchiveRedWalls.crossed(rules, 10.5, 20.5, 180f, 10.5, 24.5))
    }

    @Test
    fun `the bars wait until the player is clear of the opening, and nothing far off or to the side counts`() {
        // Still in the opening or right by it: not yet (closeDistance 2.5 from its middle).
        assertFalse(ArchiveRedWalls.crossed(rules, 10.5, 20.5, 270f, 10.5, 20.5))
        assertFalse(ArchiveRedWalls.crossed(rules, 10.5, 20.5, 270f, 12.9, 20.5))
        assertTrue(ArchiveRedWalls.crossed(rules, 10.5, 20.5, 270f, 13.1, 20.5))
        // Too far beyond (another stretch of the maze), or off to the side (a neighbouring corridor).
        assertTrue(ArchiveRedWalls.crossed(rules, 10.5, 20.5, 270f, 17.5, 20.5))
        assertFalse(ArchiveRedWalls.crossed(rules, 10.5, 20.5, 270f, 17.6, 20.5))
        assertTrue(ArchiveRedWalls.crossed(rules, 10.5, 20.5, 270f, 14.5, 22.9))
        assertFalse(ArchiveRedWalls.crossed(rules, 10.5, 20.5, 270f, 14.5, 23.1))
    }
}
