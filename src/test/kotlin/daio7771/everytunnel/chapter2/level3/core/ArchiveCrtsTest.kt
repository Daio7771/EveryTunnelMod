package daio7771.everytunnel.chapter2.level3.core

import com.google.gson.JsonParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The CRT screens' rules (F4): what a use means, which screen a clicked block is, `level.json` `crts`, and where a death brings the player back. */
class ArchiveCrtsTest {

    private val data = Ch2L3Data.parse(emptyMap(), Ch2L3Files.readAllBundled())
    private val level = data.level

    private fun parse(json: String) = Ch2L3Level.parse(JsonParser.parseString(json).asJsonObject)

    @Test
    fun `a screen that saves saves, one that does not only shows its hint`() {
        assertEquals(ArchiveCrts.Use.SAVED, ArchiveCrts.use(Ch2L3Crt("a", saves = true)))
        assertEquals(ArchiveCrts.Use.HINT_ONLY, ArchiveCrts.use(Ch2L3Crt("b", saves = false)))
        assertEquals("every_tunnel.ch2.l3.crt.crt_theater", Ch2L3Crt("crt_theater", true).textKey)
    }

    @Test
    fun `the jar lists the twelve screens, only the reception's and the theater's saving`() {
        assertEquals(emptyList(), data.problems)
        assertEquals(12, level.crts.size)
        assertEquals(listOf("crt_reception", "crt_theater"), level.crts.filter { it.saves }.map { it.id })
        assertEquals((1..9).map { "crt_maze_$it" } + "crt_maze_entry", level.crts.filter { !it.saves }.map { it.id })
        // Each is a place the player can be brought back to: its anchor exists.
        for (crt in level.crts) assertTrue(data.anchors.point(crt.id) != null, "no anchor for ${crt.id}")
        // And every screen of the map has its entry: the anchors named crt_* are exactly the listed ones.
        assertEquals(data.anchors.points.map { it.id }.filter { it.startsWith("crt_") }.sorted(), level.crts.map { it.id }.sorted())
    }

    @Test
    fun `crts of level json are read, with the default of saving, and bad entries reported`() {
        val ok = parse("""{"crts": [{"id": "a", "saves": false}, {"id": "b"}]}""")
        assertEquals(emptyList(), ok.problems)
        assertEquals(listOf(Ch2L3Crt("a", false), Ch2L3Crt("b", true)), ok.level.crts)
        val bad = parse("""{"crts": [{"id": "a"}, {"id": "a"}, 5, {"saves": true}, {"id": "c", "other": 1}]}""")
        assertTrue(bad.problems.any { "listed twice" in it })
        assertTrue(bad.problems.any { "crts[2]" in it })
        assertTrue(bad.problems.any { "crts[3]" in it })
        assertTrue(bad.problems.any { "other" in it })
        assertEquals(listOf("a", "c"), bad.level.crts.map { it.id })
        assertEquals(emptyList(), Ch2L3Level.DEFAULT.crts)
    }

    @Test
    fun `a screen's anchor must exist in the anchors`() {
        val anchors = data.anchors
        val broken = Ch2L3Data.parse(
            mapOf(Ch2L3Files.LEVEL to """{"crts": [{"id": "crt_nowhere", "saves": true}]}"""),
            Ch2L3Files.readAllBundled(),
        )
        assertTrue(anchors.points.isNotEmpty())
        assertTrue(broken.problems.any { "crt_nowhere" in it })
    }

    @Test
    fun `the clicked block is the screen whose anchor stands in front of it, and no other`() {
        val spots = level.crts.map { crt -> data.anchors.point(crt.id)!!.position.let { ArchiveCrts.Spot(crt.id, it.x, it.y, it.z) } }
        for (s in spots) {
            // The block is one step from the anchor, at head height at most: the block's middle.
            assertEquals(s.id, ArchiveCrts.nearest(spots, s.x + 1.0, s.y + 0.5, s.z), s.id)
            assertEquals(s.id, ArchiveCrts.nearest(spots, s.x, s.y + 0.5, s.z - 1.0), s.id)
        }
        // Far from every screen: none.
        assertNull(ArchiveCrts.nearest(spots, 0.0, 64.0, 0.0))
        assertNull(ArchiveCrts.nearest(emptyList(), 0.0, 0.0, 0.0))
        // The two nearest screens are not mistaken for each other.
        val twoNearest = spots.flatMap { a -> spots.filter { it.id != a.id }.map { a to it } }
            .minOf { (a, b) -> Math.sqrt((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y) + (a.z - b.z) * (a.z - b.z)) }
        assertTrue(twoNearest > 2 * ArchiveCrts.MAX_DISTANCE, "two screens are closer than the click's slack allows: $twoNearest")
    }

    @Test
    fun `a death brings the player back to a checkpoint's anchor or in front of the screen saved at, and to nothing for a stale id`() {
        assertEquals("reception_wake", level.restartAnchor("reception"))
        assertEquals("cp2_pillars", level.restartAnchor("pillars"))
        assertEquals("crt_theater", level.restartAnchor("crt_theater"))
        assertNull(level.restartAnchor("gone"))
        assertNull(level.restartAnchor(null))
    }

    @Test
    fun `saving at a screen does not let an earlier checkpoint be taken again`() {
        // Pillars reached, then saved at the reception's screen: the story has reached pillars, so walking into the reception retakes nothing.
        val snapshot = Ch2L3Snapshot("crt_reception", Ch2L3State.AWAKE, emptyMap(), reached = "pillars")
        assertNull(level.checkpointAhead(snapshot.reached) { it == "zone_reception" })
        // The story only moves ahead from where it reached: the same walk with the CRT's id (what the old code compared) would retake the reception's.
        assertEquals("reception", level.checkpointAhead(snapshot.checkpoint) { it == "zone_reception" }?.id)
        assertFalse(snapshot.reached == snapshot.checkpoint)
    }

    @Test
    fun `a snapshot that never said how far the story got reads it as its checkpoint`() {
        val old = Ch2L3Snapshot("pillars", Ch2L3State.AWAKE, mapOf("x" to 1))
        assertEquals("pillars", old.reached)
        assertEquals("crt_theater", Ch2L3Snapshot("crt_theater", Ch2L3State.AWAKE, emptyMap(), reached = "reception").checkpoint)
    }
}
