package daio7771.everytunnel.chapter2.level4.core

import com.google.gson.JsonParser
import daio7771.everytunnel.chapter2.core.MapPlan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Level 4's states, `level.json`, anchors and map plan as the jar has them. */
class Ch2L4LevelTest {

    private val data = Ch2L4Data.parse(emptyMap(), Ch2L4Files.readAllBundled())
    private val level = data.level

    @Test
    fun `the states run in order and are read by name`() {
        assertEquals(Ch2L4State.OFFICES, Ch2L4State.START.next())
        assertNull(Ch2L4State.STUDIO.next())
        assertTrue(Ch2L4State.DOCK < Ch2L4State.BUNKER)
        assertEquals(Ch2L4State.BUNKER, Ch2L4State.parse(" bunker "))
        assertNull(Ch2L4State.parse("nowhere"))
    }

    @Test
    fun `the jar's files read without a problem`() {
        assertEquals(emptyList(), data.problems)
        assertTrue(level.flashlight && level.noise)
        assertTrue(data.anchors.points.isNotEmpty() && data.anchors.zones.isNotEmpty())
    }

    @Test
    fun `the checkpoints are the start, the five of the director, the bunker's entrance, the studio's door and the ending's yard, in the order of the route`() {
        assertEquals(listOf("start", "before_director", "cabin", "director_down", "rematch", "director_dead", "bunker_entry", "cp_studio", "cp_exit"), level.checkpoints.map { it.id })
        assertEquals(
            listOf(Ch2L4State.OFFICES, Ch2L4State.DIRECTOR, Ch2L4State.DIRECTOR, Ch2L4State.DIRECTOR, Ch2L4State.DIRECTOR, Ch2L4State.DIRECTOR, Ch2L4State.BUNKER, Ch2L4State.STUDIO, Ch2L4State.STUDIO),
            level.checkpoints.map { it.state },
        )
        // The director's are taken by the fight, never by walking.
        assertNull(level.checkpoint("before_director")!!.zone)
        assertNull(level.checkpoint("cabin")!!.zone)
        // A death before the run returns to the office (the meeting), one in the fight to the cabin.
        assertEquals(Ch2L4Props.MEET_PLAYER, level.checkpoint("before_director")!!.anchor)
        assertEquals(Ch2L4Props.CRANE_POST, level.checkpoint("cabin")!!.anchor)
        assertNull(level.checkpoint("director_down")!!.zone)
        // The states of the checkpoints never go back, so taking one never moves the player backwards.
        assertEquals(level.checkpoints.map { it.state }, level.checkpoints.map { it.state }.sorted())
    }

    @Test
    fun `the first checkpoint's anchor stands inside its zone, and the others name real anchors and zones`() {
        val first = level.checkpoints.first()
        val p = data.anchors.point(first.anchor)!!.position
        assertTrue(data.anchors.zone(first.zone!!)!!.box.contains(p.x, p.y, p.z))
        for (c in level.checkpoints) {
            assertNotNull(data.anchors.point(c.anchor), "anchor of ${c.id}")
            c.zone?.let { assertNotNull(data.anchors.zone(it), "zone of ${c.id}") }
        }
        assertNotNull(data.anchors.point(Ch2L4Level.DEFAULT.checkpoints.first().anchor))
    }

    @Test
    fun `a checkpoint is taken only ahead of the last one, by walking into its zone`() {
        val two = Ch2L4Level.parse(
            JsonParser.parseString(
                """{"checkpoints": [{"id": "a", "anchor": "x", "zone": "za"}, {"id": "b", "anchor": "y", "zone": "zb", "state": "bunker"}, {"id": "c", "anchor": "z"}]}""",
            ).asJsonObject,
        )
        assertEquals(emptyList(), two.problems)
        assertEquals("a", two.level.checkpointAhead(null) { it == "za" }?.id)
        assertEquals("b", two.level.checkpointAhead("a") { true }?.id)
        assertEquals(Ch2L4State.BUNKER, two.level.checkpoint("b")?.state)
        assertNull(two.level.checkpointAhead("b") { true })
    }

    @Test
    fun `a bad state or an unknown key is reported`() {
        val bad = Ch2L4Level.parse(
            JsonParser.parseString("""{"checkpoints": [{"id": "a", "anchor": "x", "state": "sky"}], "typo": 1}""").asJsonObject,
        )
        assertTrue(bad.problems.any { "sky" in it })
        assertTrue(bad.problems.any { "typo" in it })
        // The checkpoint with the bad state is left out, and the default's is used so that the level still has one.
        assertEquals(Ch2L4Level.DEFAULT.checkpoints, bad.level.checkpoints)
    }

    @Test
    fun `a broken override is reported and the jar's copy used`() {
        val read = Ch2L4Data.parse(mapOf(Ch2L4Files.LEVEL to "not json"), Ch2L4Files.readAllBundled())
        assertEquals("start", read.level.checkpoints.first().id)
        assertTrue(read.problems.any { it.startsWith("level.json (override)") })
    }

    @Test
    fun `a level naming a place the anchors lack is reported`() {
        val levelJson = """{"checkpoints": [{"id": "a", "anchor": "nowhere", "zone": "zone_nowhere"}]}"""
        val read = Ch2L4Data.parse(mapOf(Ch2L4Files.LEVEL to levelJson), Ch2L4Files.readAllBundled())
        assertTrue(read.problems.any { "nowhere" in it && "anchors.json" in it })
        assertTrue(read.problems.any { "zone_nowhere" in it })
    }

    @Test
    fun `the map plan reads, with the dock's door as two gates that open and shut`() {
        val plan = MapPlan.load(Ch2L4Files.PLAN)
        assertEquals(listOf(1024, 64, 1792), listOf(plan.origin.x, plan.origin.y, plan.origin.z))
        for (id in listOf("dock_door_a", "dock_door_b")) {
            val gate = assertNotNull(plan.gate(id), id)
            assertTrue("shut" in gate.states && "open" in gate.states, id)
            assertTrue(gate.cells.isNotEmpty(), id)
        }
    }

    @Test
    fun `every anchor the dock's tasks stand on is in the anchors, and the cargo can be made exactly`() {
        for (id in Ch2L4Props.all()) assertNotNull(data.anchors.point(id), id)
        assertTrue(level.cargo.solvable())
        assertEquals(Ch2L4Tasks.CONTAINER_COUNT, level.cargo.weights.size)
    }

    @Test
    fun `the panel judges the load of the hooked containers`() {
        val cargo = Ch2L4Cargo(listOf(4, 7, 9), 11)
        var c = emptyMap<String, Int>()
        assertEquals(Ch2L4Cargo.Verdict.EMPTY, cargo.verdict(c))
        c = Ch2L4Tasks.with(c, Ch2L4Tasks.CONTAINERS, 1)
        assertEquals(Ch2L4Cargo.Verdict.UNDER, cargo.verdict(c))
        c = Ch2L4Tasks.with(c, Ch2L4Tasks.CONTAINERS, 2)
        assertEquals(11, cargo.load(c))
        assertEquals(Ch2L4Cargo.Verdict.EXACT, cargo.verdict(c))
        c = Ch2L4Tasks.with(c, Ch2L4Tasks.CONTAINERS, 3)
        assertEquals(Ch2L4Cargo.Verdict.OVER, cargo.verdict(c))
        assertTrue(!Ch2L4Cargo(listOf(4, 7, 9), 5).solvable())
    }

    @Test
    fun `a cargo section that cannot be made is reported and the defaults kept`() {
        val bad = JsonParser.parseString("""{"cargo": {"weights": [4, 7, 9], "target": 5}}""").asJsonObject
        val result = Ch2L4Level.parse(bad)
        assertTrue(result.problems.any { "cargo" in it })
        assertEquals(Ch2L4Cargo.DEFAULT, result.level.cargo)
        val good = Ch2L4Level.parse(JsonParser.parseString("""{"cargo": {"weights": [3, 5, 8], "target": 8}}""").asJsonObject)
        assertEquals(Ch2L4Cargo(listOf(3, 5, 8), 8), good.level.cargo)
    }
}
