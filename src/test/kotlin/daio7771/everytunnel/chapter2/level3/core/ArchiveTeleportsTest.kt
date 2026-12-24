package daio7771.everytunnel.chapter2.level3.core

import com.google.gson.JsonParser
import daio7771.everytunnel.chapter2.core.MapPlan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The white area's rules (F7, F7.5): the teleport chain and the doors, as `level.json` `whiteArea` says and as the rules read them. */
class ArchiveTeleportsTest {

    private val data = Ch2L3Data.parse(emptyMap(), Ch2L3Files.readAllBundled())
    private val level = data.level
    private val area = level.whiteArea

    private fun parse(json: String) = Ch2L3Level.parse(JsonParser.parseString(json).asJsonObject)

    private val spots: (String) -> ArchiveTeleports.Spot? = { id -> data.anchors.point(id)?.position?.let { ArchiveTeleports.Spot(id, it.x, it.y, it.z) } }

    @Test
    fun `the jar chains the escape, the white door, the fall down the hole and the final door to the chase`() {
        assertEquals(emptyList(), data.problems)
        val expected = listOf(
            "tp_escape" to "cp4_white_room",
            "tp_white_door" to "garage_1_in",
            "tp_hole" to "final_door_in",
            "tp_final_door" to "cp5_chase",
        )
        assertEquals(expected, area.hops.map { it.from to it.to })
        // Every place of the chain is there, and no hop is listed twice.
        for (name in area.anchorNames()) assertTrue(data.anchors.point(name) != null, "no anchor $name")
        assertEquals(area.hops.size, area.hops.map { it.from }.toSet().size)
    }

    @Test
    fun `the fall down the hole holds the white for six seconds, and the other hops hold none`() {
        val fall = area.hops.single { it.from == "tp_hole" }
        assertEquals(6.0, fall.holdSeconds)
        assertEquals(0.6, area.fadeOut(fall))
        assertEquals(1.5, area.fadeIn(fall))
        // The fall from the Ventilation's breaking floor turns white at once (the player is already falling) and fades in slowly: the way into the white.
        val escape = area.hops.single { it.from == "tp_escape" }
        assertEquals(0.0, escape.holdSeconds)
        assertEquals(0.6, area.fadeOut(escape))
        assertEquals(1.8, area.fadeIn(escape))
        // The corridor's end is no hop any more: the lift's door and its ending (F8d, ArchiveLift) take the player on.
        assertTrue(area.hops.none { it.from == "chase_end" })
        for (hop in area.hops.filter { it !== fall && it !== escape }) {
            assertEquals(0.0, hop.holdSeconds, hop.from)
            assertEquals(area.fadeOutSeconds, area.fadeOut(hop), hop.from)
            assertEquals(area.fadeInSeconds, area.fadeIn(hop), hop.from)
        }
    }

    @Test
    fun `the escape starts from the duct's pit, anywhere over it, and the white door's hop carries the tesseract's title`() {
        val escape = area.hops.single { it.from == "tp_escape" }
        assertEquals(4.0, escape.radius)
        assertEquals(4.0, area.radius(escape))
        assertEquals(area.hopRadius, area.radius(area.hops.single { it.from == "tp_hole" }))
        // The anchor is in the pit under the duct, and the pit zone is seven blocks long: every column of it is within the hop's radius, down to the pit's floor.
        val pit = data.anchors.zone("zone_exit_pit")!!.box
        val at = spots("tp_escape")!!
        assertTrue(pit.contains(at.x, at.y, at.z), "tp_escape is not in the pit")
        for (x in pit.minX..pit.maxX) for (z in pit.minZ..pit.maxZ) {
            assertEquals("tp_escape", ArchiveTeleports.hopAt(area, spots, x + 0.5, at.y, z + 0.5)?.from, "a fall at $x, $z is not caught")
        }
        // Standing on the duct's floor (or on its edge, before the pit) starts nothing: the floor is a block above the pit's top, out of the hop's vertical reach.
        val floor = spots("exit_door")!!
        for (x in (pit.minX - 2)..pit.maxX) assertNull(ArchiveTeleports.hopAt(area, spots, x + 0.5, floor.y, at.z), "standing at $x starts a hop")
        val white = area.hops.single { it.from == "tp_white_door" }
        assertEquals("every_tunnel.ch2.l3.tesseract_title", white.title)
        assertEquals(listOf("tp_white_door"), area.hops.filter { it.title != null }.map { it.from })
    }

    @Test
    fun `a jump never lands on another jump, so no arrival starts a hop`() {
        for (hop in area.hops) {
            val to = spots(hop.to)!!
            assertNull(ArchiveTeleports.hopAt(area, spots, to.x, to.y, to.z), "landing at ${hop.to} starts a hop")
        }
    }

    @Test
    fun `stepping on the anchor starts its hop, from beside it too, and not from far or from another floor`() {
        val from = spots("tp_final_door")!!
        assertEquals("tp_final_door", ArchiveTeleports.hopAt(area, spots, from.x, from.y, from.z)?.from)
        assertEquals("tp_final_door", ArchiveTeleports.hopAt(area, spots, from.x + area.hopRadius - 0.05, from.y, from.z)?.from)
        assertNull(ArchiveTeleports.hopAt(area, spots, from.x + area.hopRadius + 0.3, from.y, from.z))
        assertNull(ArchiveTeleports.hopAt(area, spots, from.x, from.y + ArchiveTeleports.VERTICAL + 1.0, from.z))
        assertNull(ArchiveTeleports.hopAt(Ch2L3WhiteArea.DEFAULT, spots, from.x, from.y, from.z))
    }

    @Test
    fun `the hole is below the last garage's floor, so the player falls onto its anchor`() {
        val hole = spots("tp_hole")!!
        val last = spots("garage_7_in")!!
        assertTrue(hole.y < last.y - 1.0, "the hole's anchor is not below the last garage")
        assertTrue(data.anchors.zone("zone_garage_7")!!.box.contains(hole.x, last.y + 0.5, hole.z), "the hole is not inside the last garage")
    }

    @Test
    fun `the two doors are plan gates that are built shut, of the white door block, and open to air`() {
        assertEquals(listOf("white_door_start", "white_door_final"), area.doors)
        val plan = MapPlan.load(Ch2L3Files.PLAN)
        for (door in area.doors) {
            val gate = plan.gate(door) ?: error("the plan has no gate $door")
            assertEquals("shut", gate.built, door)
            assertEquals("every_tunnel:white_door", gate.states["shut"], door)
            assertEquals("minecraft:air", gate.states["open"], door)
            assertEquals(6, gate.cells.size, "$door: an opening 2 wide and 3 high")
        }
    }

    @Test
    fun `the seven garages zig-zag down the level, each south of the one before and entered at the end the one before left by`() {
        val zs = (1..7).map { spots("garage_${it}_in")!!.z }
        for (k in 1 until 7) assertTrue(zs[k] > zs[k - 1], "garage ${k + 1} is not south of garage $k")
        // Odd halls run east: their way in is at the west end; even ones run west: theirs is at the east end (Level 1's serpentine).
        for (k in 2..7) {
            val box = data.anchors.zone("zone_garage_$k")!!.box
            val middle = (box.minX + box.maxX + 1) / 2.0
            val x = spots("garage_${k}_in")!!.x
            if (k % 2 == 1) assertTrue(x < middle, "garage $k should be entered at its west end") else assertTrue(x > middle, "garage $k should be entered at its east end")
        }
        // A corridor joins each pair, in a zone of its own, between the two halls' rows.
        for (k in 1..6) assertTrue(data.anchors.zone("zone_corridor_$k") != null, "no zone for corridor $k")
    }

    @Test
    fun `the white room is the fourth checkpoint, taken by walking into it after the ventilation`() {
        assertEquals(listOf("reception", "pillars", "ventilation", "white_room", "chase"), level.checkpoints.map { it.id })
        val cp = level.checkpoint("white_room")!!
        assertEquals("cp4_white_room", cp.anchor)
        val p = data.anchors.point(cp.anchor)!!.position
        assertTrue(data.anchors.zone(cp.zone!!)!!.box.contains(p.x, p.y, p.z))
        assertEquals("white_room", level.checkpointAhead("ventilation") { it == "zone_white_room" }?.id)
        assertNull(level.checkpointAhead("white_room") { it == "zone_white_room" })
        assertEquals("cp4_white_room", level.restartAnchor("white_room"))
    }

    @Test
    fun `whiteArea of level json is read, with defaults, and bad entries are reported`() {
        assertEquals(Ch2L3WhiteArea.DEFAULT, Ch2L3Level.DEFAULT.whiteArea)
        val ok = parse(
            """{"whiteArea": {"hopRadius": 2.0, "hops": [{"from": "a", "to": "b"}, {"from": "c", "to": "d", "fadeOutSeconds": 0.2, "holdSeconds": 4.0, "fadeInSeconds": 2.0, "radius": 3.5, "title": "x.title"}], "doors": ["door_1", "door_2"]}}""",
        )
        assertEquals(emptyList(), ok.problems)
        assertEquals(2.0, ok.level.whiteArea.hopRadius)
        assertEquals(listOf(Ch2L3Hop("a", "b"), Ch2L3Hop("c", "d", 0.2, 4.0, 2.0, 3.5, "x.title")), ok.level.whiteArea.hops)
        assertEquals(listOf("door_1", "door_2"), ok.level.whiteArea.doors)
        assertTrue(ok.level.anchorNames().containsAll(listOf("a", "b", "c", "d")))
        val bad = parse(
            """{"whiteArea": {"hops": [{"from": "a", "to": "b"}, {"from": "a", "to": "c"}, 5, {"from": "x"}, {"from": "y", "to": "z", "holdSeconds": 99}], "doors": ["d", "d"], "hopRadius": 99, "other": 1}}""",
        )
        assertTrue(bad.problems.any { "already takes the player" in it })
        assertTrue(bad.problems.any { "hops[2]" in it })
        assertTrue(bad.problems.any { "hops[3]" in it })
        assertTrue(bad.problems.any { "holdSeconds" in it })
        assertTrue(bad.problems.any { "listed twice" in it })
        assertTrue(bad.problems.any { "hopRadius" in it })
        assertTrue(bad.problems.any { "other" in it })
        assertEquals("a", bad.level.whiteArea.hops.first().from)
        assertEquals(listOf("d"), bad.level.whiteArea.doors)
    }

    @Test
    fun `a hop naming an anchor that is not there is reported against the anchors`() {
        val broken = Ch2L3Data.parse(
            mapOf(Ch2L3Files.LEVEL to """{"whiteArea": {"hops": [{"from": "nowhere_a", "to": "nowhere_b"}]}}"""),
            Ch2L3Files.readAllBundled(),
        )
        for (name in listOf("nowhere_a", "nowhere_b")) assertTrue(broken.problems.any { name in it }, name)
    }

    @Test
    fun `the waits are whole ticks, at least one for anything above nothing`() {
        assertEquals(0, ArchiveTeleports.ticks(0.0))
        assertEquals(1, ArchiveTeleports.ticks(0.01))
        assertEquals(10, ArchiveTeleports.ticks(0.5))
        assertEquals(30, ArchiveTeleports.ticks(1.5))
        assertEquals(120, ArchiveTeleports.ticks(6.0))
    }
}
