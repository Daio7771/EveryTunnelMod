package daio7771.everytunnel.chapter2.level3.core

import com.google.gson.JsonParser
import daio7771.everytunnel.chapter2.core.MapPlan
import daio7771.everytunnel.chapter2.level3.core.ArchiveExit.Event
import daio7771.everytunnel.chapter2.level3.core.ArchiveExit.Phase
import daio7771.everytunnel.chapter2.level3.core.ArchiveExit.State
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Ventilation's EXIT door and breaking floor (F9a): `level.json`'s `exit` block, the three-phase clock, and the jar's gate, pit and door. */
class ArchiveExitTest {

    private val data = Ch2L3Data.parse(emptyMap(), Ch2L3Files.readAllBundled())
    private val plan = MapPlan.load(Ch2L3Files.PLAN)

    private fun parse(json: String) = Ch2L3Level.parse(JsonParser.parseString(json).asJsonObject)

    private val rules = Ch2L3ExitRules("door", "floor", "pit", triggerDistance = 6.0, crackSeconds = 1.0, holdDistance = 10.0, resealSeconds = 2.0)

    /** Runs the clock for [ticks] ticks with the same inputs; returns the final state and the events that were not NONE, in order. */
    private fun run(from: State, ticks: Int, nearest: Double?, inPit: Boolean = false): Pair<State, List<Event>> {
        var state = from
        val events = mutableListOf<Event>()
        repeat(ticks) {
            val step = ArchiveExit.step(rules, state, nearest, inPit)
            state = step.state
            if (step.event != Event.NONE) events += step.event
        }
        return state to events
    }

    // ---- level.json

    @Test
    fun `without the block there is no exit`() {
        val result = parse("{}")
        assertNull(result.level.exit)
        assertEquals(emptyList(), result.problems.filter { "exit" in it })
    }

    @Test
    fun `the block reads its names and falls back to the defaults`() {
        val result = parse("""{"exit": {"doorAnchor": "a", "floorGate": "g", "pitZone": "z"}}""")
        assertEquals(emptyList(), result.problems.filter { "exit" in it })
        assertEquals(Ch2L3ExitRules("a", "g", "z", 6.0, 1.4, 10.0, 4.0), result.level.exit)
        assertEquals(listOf("a"), assertNotNull(result.level.exit).anchorNames())
        assertEquals(listOf("z"), assertNotNull(result.level.exit).zoneNames())
        assertTrue("a" in result.level.anchorNames() && "z" in result.level.zoneNames())
        val custom = parse(
            """{"exit": {"doorAnchor": "a", "floorGate": "g", "pitZone": "z", "triggerDistance": 4.0, "crackSeconds": 2.0, "holdDistance": 8.0, "resealSeconds": 3.0}}""",
        )
        assertEquals(emptyList(), custom.problems.filter { "exit" in it })
        assertEquals(Ch2L3ExitRules("a", "g", "z", 4.0, 2.0, 8.0, 3.0), custom.level.exit)
    }

    @Test
    fun `a block that lacks its door, gate or pit is dropped with a problem, and a typo is reported`() {
        for (missing in listOf("doorAnchor", "floorGate", "pitZone")) {
            val fields = mapOf("doorAnchor" to "a", "floorGate" to "g", "pitZone" to "z") - missing
            val body = fields.entries.joinToString(", ") { "\"${it.key}\": \"${it.value}\"" }
            val result = parse("""{"exit": {$body}}""")
            assertNull(result.level.exit, missing)
            assertTrue(result.problems.any { "exit.$missing" in it }, "$missing: ${result.problems}")
        }
        val typo = parse("""{"exit": {"doorAnchor": "a", "floorGate": "g", "pitZone": "z", "crackSecs": 2.0}}""")
        assertTrue(typo.problems.any { "exit.crackSecs" in it }, typo.problems.toString())
        assertEquals(Ch2L3ExitRules("a", "g", "z", 6.0, 1.4, 10.0, 4.0), typo.level.exit)
    }

    @Test
    fun `numbers out of range are reported, and a hold distance under the trigger distance is a problem`() {
        val far = parse("""{"exit": {"doorAnchor": "a", "floorGate": "g", "pitZone": "z", "triggerDistance": 99.0, "resealSeconds": 0.0}}""")
        assertTrue(far.problems.any { "exit.triggerDistance" in it }, far.problems.toString())
        assertTrue(far.problems.any { "exit.resealSeconds" in it }, far.problems.toString())
        val inverted = parse("""{"exit": {"doorAnchor": "a", "floorGate": "g", "pitZone": "z", "triggerDistance": 8.0, "holdDistance": 5.0}}""")
        assertTrue(inverted.problems.any { "holdDistance" in it && "triggerDistance" in it }, inverted.problems.toString())
    }

    // ---- the clock

    @Test
    fun `the tick counts follow the seconds`() {
        assertEquals(20, ArchiveExit.crackTicks(rules))
        assertEquals(40, ArchiveExit.resealTicks(rules))
        // A reseal wait that rounds to nothing is still a tick, so the floor never flickers back in the same tick it fell.
        assertEquals(1, ArchiveExit.resealTicks(rules.copy(resealSeconds = 0.01)))
    }

    @Test
    fun `nobody near leaves the floor whole, and someone at the trigger distance starts the crack`() {
        assertEquals(State() to emptyList<Event>(), run(State(), 200, nearest = null))
        assertEquals(State() to emptyList<Event>(), run(State(), 200, nearest = 6.01))
        val step = ArchiveExit.step(rules, State(), 6.0, inPit = false)
        assertEquals(Event.CRACK, step.event)
        assertEquals(State(Phase.CRACKING, 20), step.state)
    }

    @Test
    fun `a crack that has begun always ends in the collapse, even if the player walks away`() {
        val begun = ArchiveExit.step(rules, State(), 1.0, false).state
        val (state, events) = run(begun, 30, nearest = null)
        assertEquals(Phase.OPEN, state.phase)
        assertEquals(listOf(Event.COLLAPSE), events)
        // It falls on the crack's last tick: crackTicks ticks after the one that began it.
        var s = begun
        var ticks = 0
        while (s.phase == Phase.CRACKING) {
            s = ArchiveExit.step(rules, s, null, false).state
            ticks++
        }
        assertEquals(ArchiveExit.crackTicks(rules), ticks)
    }

    @Test
    fun `a crack of no seconds collapses on the next tick`() {
        val instant = rules.copy(crackSeconds = 0.0)
        val step = ArchiveExit.step(instant, State(), 1.0, false)
        assertEquals(Event.CRACK, step.event)
        assertEquals(Event.COLLAPSE, ArchiveExit.step(instant, step.state, 1.0, false).event)
    }

    @Test
    fun `the open floor stays open while someone is near or in the pit, and is whole again once nobody has been for the reseal time`() {
        val open = State(Phase.OPEN, 0)
        // Near the door (inside the hold distance), or down in the pit, the wait never advances.
        assertEquals(open to emptyList<Event>(), run(open, 400, nearest = 9.9))
        assertEquals(open to emptyList<Event>(), run(open, 400, nearest = null, inPit = true))
        // A player just outside the hold distance does not hold it open.
        val (shut, events) = run(open, 40, nearest = 10.5)
        assertEquals(State(Phase.SHUT, 0), shut)
        assertEquals(listOf(Event.RESEAL), events)
    }

    @Test
    fun `someone coming back resets the reseal wait`() {
        val open = State(Phase.OPEN, 0)
        val (waiting, _) = run(open, 39, nearest = null)
        assertEquals(State(Phase.OPEN, 39), waiting)
        // One tick of company and the whole wait starts again.
        val (again, events) = run(waiting, 1, nearest = 3.0)
        assertEquals(State(Phase.OPEN, 0) to emptyList<Event>(), again to events)
        assertEquals(State(Phase.SHUT, 0), run(again, 40, nearest = null).first)
    }

    @Test
    fun `the whole round trip is crack, collapse, reseal, and it can crack again`() {
        var state = State()
        val seen = mutableListOf<Event>()
        fun tick(nearest: Double?) {
            val step = ArchiveExit.step(rules, state, nearest, false)
            state = step.state
            if (step.event != Event.NONE) seen += step.event
        }
        repeat(2) {
            repeat(5) { tick(3.0) } // a player walks up to the door
            repeat(100) { tick(null) } // and is gone (or fell away): the crack ends, the floor waits, the floor shuts
        }
        assertEquals(listOf(Event.CRACK, Event.COLLAPSE, Event.RESEAL, Event.CRACK, Event.COLLAPSE, Event.RESEAL), seen)
        assertEquals(State(), state)
    }

    @Test
    fun `the crack's progress climbs from nothing to one`() {
        assertEquals(0.0, ArchiveExit.crackProgress(rules, State(Phase.SHUT, 0)))
        assertEquals(1.0, ArchiveExit.crackProgress(rules, State(Phase.OPEN, 5)))
        var state = ArchiveExit.step(rules, State(), 1.0, false).state
        var last = ArchiveExit.crackProgress(rules, state)
        assertTrue(last in 0.0..0.1, "starts at $last")
        while (state.phase == Phase.CRACKING) {
            state = ArchiveExit.step(rules, state, 1.0, false).state
            if (state.phase != Phase.CRACKING) break
            val now = ArchiveExit.crackProgress(rules, state)
            assertTrue(now > last, "progress went from $last to $now")
            assertTrue(now <= 1.0)
            last = now
        }
        assertTrue(last > 0.9, "ends at $last")
    }

    // ---- the jar

    @Test
    fun `the jar's door, gate and pit are all there, and the pit lies under the duct's last stretch`() {
        assertEquals(emptyList(), data.problems)
        val exit = assertNotNull(data.level.exit)
        assertEquals("exit_door", exit.doorAnchor)
        assertEquals("exit_floor", exit.floorGate)
        assertEquals("zone_exit_pit", exit.pitZone)
        val door = assertNotNull(data.anchors.point(exit.doorAnchor)).position
        val pit = assertNotNull(data.anchors.zone(exit.pitZone)).box
        val gate = assertNotNull(plan.gate(exit.floorGate), "no gate ${exit.floorGate} in the plan")
        // 7 x 3 cells, shut with a floor and open with air, built shut.
        assertEquals(21, gate.cells.size)
        assertEquals("minecraft:polished_andesite", gate.states["shut"])
        assertEquals("minecraft:air", gate.states["open"])
        assertEquals("shut", gate.built)
        // The floor is the pit's lid: its cells span the pit's columns, and the door anchor stands on it, at its east end, a block above it.
        val xs = gate.cells.map { plan.worldX(it.x) }
        val zs = gate.cells.map { plan.worldZ(it.z) }
        assertEquals(pit.minX..pit.maxX, xs.min()..xs.max())
        assertEquals(pit.minZ..pit.maxZ, zs.min()..zs.max())
        val lid = gate.cells.map { plan.worldY(it.y) }.toSet()
        assertEquals(1, lid.size)
        assertEquals(lid.single() + 1.0, door.y, 1e-6, "the door's anchor is not standing on the floor")
        assertTrue(door.x in pit.minX.toDouble()..(pit.maxX + 1.0) && door.z in pit.minZ.toDouble()..(pit.maxZ + 1.0), "the door's anchor is not over the floor")
        assertTrue(exit.holdDistance > exit.triggerDistance)
    }

    @Test
    fun `the escape hop's anchor lies in the pit, so the fall is caught`() {
        val exit = assertNotNull(data.level.exit)
        val pit = assertNotNull(data.anchors.zone(exit.pitZone)).box
        val escape = assertNotNull(data.anchors.point("tp_escape")).position
        assertTrue(pit.contains(escape.x, escape.y, escape.z), "tp_escape is not inside the pit zone")
    }

    // ---- the white climbing the walls (the ideas round)

    @Test
    fun `the white climbs the walls patch by patch as the crack goes on, none at the start and all at the fall`() {
        assertEquals(0, ArchiveExit.peeled(0.0))
        assertEquals(ArchiveExit.PEEL_PATCHES / 2, ArchiveExit.peeled(0.5))
        assertEquals(ArchiveExit.PEEL_PATCHES, ArchiveExit.peeled(1.0))
        assertEquals(0, ArchiveExit.peeled(-1.0))
        assertEquals(ArchiveExit.PEEL_PATCHES, ArchiveExit.peeled(3.0))
        // A crack seen tick by tick: it starts with none white, never goes back, and ends with them all.
        var state = ArchiveExit.step(rules, State(), 1.0, false).state
        var last = ArchiveExit.peeled(ArchiveExit.crackProgress(rules, state))
        assertEquals(0, last)
        while (state.phase == Phase.CRACKING) {
            val now = ArchiveExit.peeled(ArchiveExit.crackProgress(rules, state))
            assertTrue(now >= last, "the patches turn back to stone mid-crack")
            last = now
            state = ArchiveExit.step(rules, state, 1.0, false).state
        }
        assertEquals(ArchiveExit.PEEL_PATCHES, last)
    }

    @Test
    fun `the plan has the duct's patches of wall, stone as built and white when open, on its side walls, none shared, the first nearest the door`() {
        val seen = HashSet<Triple<Int, Int, Int>>()
        val nearest = ArrayList<Int>()
        for (n in 1..ArchiveExit.PEEL_PATCHES) {
            val gate = assertNotNull(plan.gate(ArchiveExit.peelGate(n)), "no gate ${ArchiveExit.peelGate(n)} in the plan")
            assertEquals("shut", gate.built)
            assertEquals("minecraft:smooth_stone", gate.states["shut"])
            assertEquals("every_tunnel:white_void", gate.states["open"])
            assertTrue(gate.cells.isNotEmpty(), "patch $n has no cells")
            for (c in gate.cells) {
                assertTrue(c.z == 2 || c.z == 6, "a cell of patch $n is not on a side wall of the duct: $c")
                assertTrue(c.y in 0..1, "a cell of patch $n is not at the walls' foot: $c")
                assertTrue(seen.add(Triple(c.x, c.y, c.z)), "two patches share the cell $c")
            }
            nearest += gate.cells.maxOf { it.x }
        }
        assertEquals(nearest.sortedDescending(), nearest, "the patches are not in order from the door back: $nearest")
    }
}
