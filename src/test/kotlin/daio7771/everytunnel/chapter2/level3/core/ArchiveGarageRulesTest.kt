package daio7771.everytunnel.chapter2.level3.core

import com.google.gson.JsonParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What happens in the later garages (F7.5c, F7.5d): `level.json`'s `garages` block as plain code, and the rules' small decisions. */
class ArchiveGarageRulesTest {

    private fun parse(json: String) = Ch2L3Level.parse(JsonParser.parseString(json).asJsonObject)

    private val full = """
        {"garages": {
            "hunters": {"zone": "za", "anchor": "aa"},
            "scientist": {"zone": "zb", "anchor": "ab", "triggerDistance": 9.0, "blackoutSeconds": 3.0},
            "guard": {"zone": "zc", "anchor": "ac"}
        }}
    """

    @Test
    fun `without the block no event happens`() {
        val result = parse("{}")
        assertTrue(result.level.garages.isEmpty)
        assertEquals(emptyList(), result.problems.filter { "garages" in it })
    }

    @Test
    fun `a full block is read with the zones, anchors and numbers it names, and the level names them for the data check`() {
        val result = parse(full)
        assertEquals(emptyList(), result.problems.filter { "garages" in it })
        val g = result.level.garages
        assertEquals(Ch2L3GarageHunters("za", "aa"), g.hunters)
        assertEquals(Ch2L3GarageScientist("zb", "ab", 9.0, 3.0), g.scientist)
        assertEquals(Ch2L3GarageGuard("zc", "ac"), g.guard)
        assertFalse(g.isEmpty)
        assertEquals(listOf("aa", "ab", "ac"), g.anchorNames())
        assertEquals(listOf("za", "zb", "zc"), g.zoneNames())
        assertTrue(result.level.anchorNames().containsAll(listOf("aa", "ab", "ac")))
        assertTrue(result.level.zoneNames().containsAll(listOf("za", "zb", "zc")))
    }

    @Test
    fun `numbers not named take their defaults`() {
        val g = parse("""{"garages": {"scientist": {"zone": "zb", "anchor": "ab"}, "guard": {"zone": "zc", "anchor": "ac"}}}""").level.garages
        assertNull(g.hunters)
        assertEquals(Ch2L3GarageScientist("zb", "ab", 15.0, 2.0), g.scientist)
        assertEquals(Ch2L3GarageGuard("zc", "ac"), g.guard)
    }

    @Test
    fun `an event without its zone or anchor is reported and left out, the others stay`() {
        val result = parse("""{"garages": {"hunters": {"zone": "za"}, "guard": {"zone": "zc", "anchor": "ac"}}}""")
        assertNull(result.level.garages.hunters)
        assertEquals(Ch2L3GarageGuard("zc", "ac"), result.level.garages.guard)
        assertTrue(result.problems.any { "garages.hunters.anchor" in it }, result.problems.toString())
    }

    @Test
    fun `a number out of range is reported and its default used, and a typo is reported`() {
        val result = parse("""{"garages": {"scientist": {"zone": "zb", "anchor": "ab", "triggerDistance": 1000.0, "radius": 3}}}""")
        assertEquals(15.0, result.level.garages.scientist!!.triggerDistance)
        assertTrue(result.problems.any { "garages.scientist.triggerDistance" in it }, result.problems.toString())
        assertTrue(result.problems.any { "garages.scientist.radius" in it }, result.problems.toString())
    }

    @Test
    fun `the lamps go out for a player within the scientist's distance and not beyond it`() {
        val rules = Ch2L3GarageScientist("zb", "ab", 15.0, 2.0)
        assertTrue(ArchiveGarages.scientistTriggered(rules, 15.0))
        assertFalse(ArchiveGarages.scientistTriggered(rules, 15.1))
        assertEquals(40, ArchiveGarages.blackoutTicks(rules))
        assertEquals(60, ArchiveGarages.blackoutTicks(rules.copy(blackoutSeconds = 3.0)))
    }
}
