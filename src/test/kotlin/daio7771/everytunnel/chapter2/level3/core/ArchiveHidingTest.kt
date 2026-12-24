package daio7771.everytunnel.chapter2.level3.core

import com.google.gson.JsonParser
import daio7771.everytunnel.common.core.level.Position
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The maze's hiding places (F5 revision): their rules in `level.json`, and when a player counts as hidden. */
class ArchiveHidingTest {

    private val rules = Ch2L3HidingRules.DEFAULT
    private val spot = Position(10.5, 0.0, 20.5)
    private val spots = listOf(spot)
    private val id = UUID.fromString("00000000-0000-0000-0000-000000000002")

    private fun hiddenAt(still: ArchiveHiding.Stillness, now: Long, at: Position) = ArchiveHiding.hidden(rules, spots, still, id, now, at)

    @Test
    fun `the jar's hiding places read without a problem and each is an anchor of the map`() {
        val data = Ch2L3Data.parse(emptyMap(), Ch2L3Files.readAllBundled())
        assertEquals(emptyList(), data.problems)
        assertEquals(rules, data.level.hiding)
        assertEquals(10, data.level.hiding.spots.size)
        for (spot in data.level.hiding.spots) assertNotNull(data.anchors.point(spot), spot)
    }

    @Test
    fun `no block reads as the defaults, and bad values are reported and replaced`() {
        val none = Ch2L3Level.parse(JsonParser.parseString("{}").asJsonObject)
        assertEquals(emptyList(), none.problems)
        assertEquals(rules, none.level.hiding)
        val bad = Ch2L3Level.parse(
            JsonParser.parseString("""{"hiding": {"spots": ["a", "a"], "radius": 50, "stillSeconds": "long", "oops": 1}}""").asJsonObject,
        )
        assertTrue(bad.problems.any { "listed twice" in it })
        assertTrue(bad.problems.any { "radius" in it })
        assertTrue(bad.problems.any { "stillSeconds" in it })
        assertTrue(bad.problems.any { "oops" in it })
        assertEquals(rules.spots, bad.level.hiding.spots)
        assertEquals(rules.radius, bad.level.hiding.radius)
    }

    @Test
    fun `a spot that is not an anchor of the map is reported by the data`() {
        val data = Ch2L3Data.parse(mapOf(Ch2L3Files.LEVEL to """{"hiding": {"spots": ["hide_nowhere"]}}"""), Ch2L3Files.readAllBundled())
        assertTrue(data.problems.any { "hide_nowhere" in it })
    }

    @Test
    fun `inside means within the radius of its middle and on its floor`() {
        assertTrue(ArchiveHiding.inside(rules, spot, 10.5, 0.0, 20.5))
        assertTrue(ArchiveHiding.inside(rules, spot, 10.5 + rules.radius - 0.01, 0.0, 20.5))
        assertFalse(ArchiveHiding.inside(rules, spot, 10.5 + rules.radius + 0.1, 0.0, 20.5))
        assertFalse(ArchiveHiding.inside(rules, spot, 10.5, 3.0, 20.5))
        assertFalse(ArchiveHiding.insideAny(rules, emptyList(), 10.5, 0.0, 20.5))
    }

    @Test
    fun `a player is hidden once they have stood still inside, not before and not while moving`() {
        val still = ArchiveHiding.Stillness()
        val at = Position(10.5, 0.0, 20.5)
        val need = ArchiveHunterBrain.ticks(rules.stillSeconds)
        assertFalse(hiddenAt(still, 100, at))
        assertFalse(hiddenAt(still, 100 + need - 1, at))
        assertTrue(hiddenAt(still, 100 + need, at))
        // Asking again in the same tick changes nothing.
        assertTrue(hiddenAt(still, 100 + need, at))
        // A step inside the place starts counting again.
        val step = Position(10.5 + ArchiveHiding.MOVE_TOLERANCE + 0.05, 0.0, 20.5)
        assertFalse(hiddenAt(still, 101 + need, step))
        assertTrue(hiddenAt(still, 101 + 2 * need, step))
    }

    @Test
    fun `standing still outside a hiding place is not hiding, and a small shuffle inside does not break it`() {
        val still = ArchiveHiding.Stillness()
        val out = Position(14.0, 0.0, 20.5)
        hiddenAt(still, 0, out)
        assertFalse(hiddenAt(still, 1000, out))
        val s2 = ArchiveHiding.Stillness()
        val at = Position(10.5, 0.0, 20.5)
        hiddenAt(s2, 0, at)
        assertTrue(hiddenAt(s2, 100, Position(10.5 + ArchiveHiding.MOVE_TOLERANCE / 2, 0.0, 20.5)))
    }

    @Test
    fun `forgetting a player starts them again`() {
        val still = ArchiveHiding.Stillness()
        val at = Position(10.5, 0.0, 20.5)
        hiddenAt(still, 0, at)
        assertTrue(hiddenAt(still, 100, at))
        still.forget(id)
        assertFalse(hiddenAt(still, 101, at))
    }

    @Test
    fun `what is made in or at a hiding place is not heard, further away it is`() {
        assertTrue(ArchiveHiding.muffled(rules, spots, 10.5, 20.5))
        assertTrue(ArchiveHiding.muffled(rules, spots, 10.5 + rules.quietRadius, 20.5))
        assertFalse(ArchiveHiding.muffled(rules, spots, 10.5 + rules.quietRadius + 0.5, 20.5))
        assertFalse(ArchiveHiding.muffled(rules, emptyList(), 10.5, 20.5))
    }

    @Test
    fun `a hunter next to the hiding place finds the player, from further it does not`() {
        // The find distance is what the entity compares; it is longer than the radius of the place and shorter than the sight.
        assertTrue(rules.findDistance > rules.radius)
        assertTrue(rules.findDistance < Ch2L3HunterRules.DEFAULT.sightRange)
        assertTrue(rules.findDistance < Ch2L3HunterRules.DEFAULT.attackRange)
    }
}
