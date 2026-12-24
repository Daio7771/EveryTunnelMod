package daio7771.everytunnel.chapter2.level4.core

import com.google.gson.JsonParser
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The parts the skip command jumps over agree with the level's own rules. */
class Ch2L4SkipTest {

    private val level = Ch2L4Level.parse(JsonParser.parseString(File("src/main/resources/data/every_tunnel/ch2/l4/level.json").readText()).asJsonObject).level

    private fun currentAt(part: Ch2L4Skip.Part) =
        Ch2L4Skip.current(part.state, Ch2L4Skip.countersAt(part), inChamber = part == Ch2L4Skip.Part.CHAMBER, enraged = part == Ch2L4Skip.Part.BOSS_2)

    @Test
    fun `at the beginning of every part that part is the one being played`() {
        for (part in Ch2L4Skip.Part.entries) assertEquals(part, currentAt(part))
    }

    @Test
    fun `skipping what one is on again and again goes through the whole level to its end`() {
        var part: Ch2L4Skip.Part? = Ch2L4Skip.current(Ch2L4State.OFFICES, emptyMap())
        val seen = ArrayList<Ch2L4Skip.Part>()
        while (part != null) {
            seen += part
            part = part.next()?.let(::currentAt)
        }
        assertEquals(Ch2L4Skip.Part.entries.toList(), seen)
        val end = Ch2L4Skip.countersAt(Ch2L4Skip.Part.BOSS_2) + Ch2L4Skip.Part.BOSS_2.done
        assertNull(Ch2L4Skip.current(Ch2L4State.STUDIO, end))
    }

    @Test
    fun `every checkpoint is the level's own, and a death goes back to no more than was done`() {
        for (part in Ch2L4Skip.Part.entries) {
            val checkpoint = level.checkpoint(part.checkpoint)
            assertTrue(checkpoint != null, "${part.id}: no checkpoint ${part.checkpoint}")
            val (state, counters) = Ch2L4Skip.savedAt(part)
            assertTrue(state >= checkpoint.state && state <= part.state, "${part.id}: saved at $state")
            assertTrue(counters.keys.all { it in Ch2L4Tasks.KEYS } && counters.size <= Ch2L4Skip.countersAt(part).size)
        }
        assertEquals(Ch2L4State.OFFICES to emptyMap(), Ch2L4Skip.savedAt(Ch2L4Skip.Part.TASKLIST))
        assertEquals(Ch2L4Skip.countersAt(Ch2L4Skip.Part.GAS), Ch2L4Skip.savedAt(Ch2L4Skip.Part.RADIOS).second)
    }

    @Test
    fun `the tasks skipped are done by the tasks' own rules`() {
        val counters = Ch2L4Skip.countersAt(Ch2L4Skip.Part.RUN)
        assertTrue(Ch2L4Tasks.allDone(counters))
        val weight = level.cargo.weights.withIndex().filter { (i, _) -> Ch2L4Tasks.has(counters, Ch2L4Tasks.CONTAINERS, i + 1) }.sumOf { it.value }
        assertEquals(level.cargo.target, weight)
        assertEquals(1, Ch2L4Skip.countersAt(Ch2L4Skip.Part.STAIRS)[Ch2L4Tasks.BUNKER_OPEN])
        assertNull(Ch2L4Skip.countersAt(Ch2L4Skip.Part.REMATCH)[Ch2L4Tasks.BUNKER_OPEN])
    }

    @Test
    fun `the skip to the ending is past every part, with none of the ending seen`() {
        assertNull(Ch2L4Skip.parse(Ch2L4Skip.ENDING))
        val counters = Ch2L4Skip.countersAt(Ch2L4Skip.Part.BOSS_2) + Ch2L4Skip.Part.BOSS_2.done
        assertEquals(Ch2L4Tasks.BOSS_WON, counters[Ch2L4Tasks.BOSS])
        for (seen in listOf(Ch2L4Tasks.ARREST, Ch2L4Tasks.NEWS, Ch2L4Tasks.ORIGINS)) assertNull(counters[seen], seen)
    }

    @Test
    fun `parts are found by their name`() {
        for (part in Ch2L4Skip.Part.entries) assertEquals(part, Ch2L4Skip.parse(part.id))
        assertNull(Ch2L4Skip.parse("nothing"))
    }
}
