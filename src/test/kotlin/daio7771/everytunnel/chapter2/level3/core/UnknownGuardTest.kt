package daio7771.everytunnel.chapter2.level3.core

import com.google.gson.JsonParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The Unknown Guard easter egg (F5.5): its rules in `level.json`, and when it goes away. */
class UnknownGuardTest {

    private val rules = Ch2L3UnknownGuardRules.DEFAULT

    @Test
    fun `the jar's guard reads without a problem, equals the defaults and stands at an anchor of the map`() {
        val data = Ch2L3Data.parse(emptyMap(), Ch2L3Files.readAllBundled())
        assertEquals(emptyList(), data.problems)
        assertEquals(rules, data.level.unknownGuard)
        assertNotNull(data.anchors.point(rules.anchor))
        assertEquals(1.0 / 6.0, rules.chance, 1e-9)
    }

    @Test
    fun `no block reads as the defaults, and bad values are reported and replaced`() {
        val none = Ch2L3Level.parse(JsonParser.parseString("{}").asJsonObject)
        assertEquals(emptyList(), none.problems)
        assertEquals(rules, none.level.unknownGuard)
        val bad = Ch2L3Level.parse(
            JsonParser.parseString("""{"unknownGuard": {"chance": 2, "vanishDistance": "near", "oops": 1}}""").asJsonObject,
        )
        assertTrue(bad.problems.any { "chance" in it })
        assertTrue(bad.problems.any { "vanishDistance" in it })
        assertTrue(bad.problems.any { "oops" in it })
        assertEquals(rules.chance, bad.level.unknownGuard.chance)
        assertEquals(rules.vanishDistance, bad.level.unknownGuard.vanishDistance)
    }

    @Test
    fun `an anchor that is not on the map is reported by the data`() {
        val data = Ch2L3Data.parse(mapOf(Ch2L3Files.LEVEL to """{"unknownGuard": {"anchor": "guard_nowhere"}}"""), Ch2L3Files.readAllBundled())
        assertTrue(data.problems.any { "guard_nowhere" in it })
    }

    @Test
    fun `the dice come up for a roll under the chance only`() {
        assertTrue(UnknownGuardWatch.appears(0.0, rules))
        assertTrue(UnknownGuardWatch.appears(0.16, rules))
        assertFalse(UnknownGuardWatch.appears(0.17, rules))
        assertFalse(UnknownGuardWatch.appears(0.99, rules))
    }

    @Test
    fun `it goes away when a player comes close`() {
        val watch = UnknownGuardWatch()
        assertFalse(watch.tick(rules, rules.vanishDistance + 1.0, 90.0, false))
        assertTrue(watch.tick(rules, rules.vanishDistance, 90.0, false))
    }

    @Test
    fun `it goes away after a long stare, and a glance away lets the stare fade`() {
        val watch = UnknownGuardWatch()
        val ticks = UnknownGuardWatch.stareTicks(rules)
        repeat(ticks - 1) { assertFalse(watch.tick(rules, 30.0, 3.0, true)) }
        assertTrue(watch.tick(rules, 30.0, 3.0, true))

        val fading = UnknownGuardWatch()
        repeat(ticks - 1) { fading.tick(rules, 30.0, 3.0, true) }
        // Looking away (or with no clear line) for as long as it was stared at brings the stare back to nothing.
        repeat(ticks) { assertFalse(fading.tick(rules, 30.0, 60.0, true)) }
        repeat(ticks - 1) { assertFalse(fading.tick(rules, 30.0, 3.0, false)) }
        repeat(ticks - 1) { assertFalse(fading.tick(rules, 30.0, 3.0, true)) }
    }

    @Test
    fun `a gaze outside the stare cone never makes it go away`() {
        val watch = UnknownGuardWatch()
        repeat(UnknownGuardWatch.stareTicks(rules) * 3) { assertFalse(watch.tick(rules, 30.0, rules.stareDegrees + 5.0, true)) }
    }
}
