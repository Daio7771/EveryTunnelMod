package daio7771.everytunnel.chapter2.level4.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The objective panel's text for each step of Level 4, in the order of the tasks. */
class Ch2L4ObjectivesTest {

    private fun key(id: String) = Ch2L4Objectives.PREFIX + id
    private val fuses = Ch2L4Tasks.allBits(Ch2L4Tasks.FUSE_COUNT)

    @Test
    fun `the fuses first, found with their count and then put in the box`() {
        assertEquals(Ch2L4Objectives.Objective(key("fuses_find"), 0, 3), Ch2L4Objectives.of(Ch2L4State.OFFICES, emptyMap()))
        val two = mapOf(Ch2L4Tasks.FUSES_TAKEN to 0b011)
        assertEquals(Ch2L4Objectives.Objective(key("fuses_find"), 2, 3), Ch2L4Objectives.of(Ch2L4State.DOCK, two))
        val all = mapOf(Ch2L4Tasks.FUSES_TAKEN to fuses, Ch2L4Tasks.FUSES to 0b001)
        assertEquals(Ch2L4Objectives.Objective(key("fuses_box"), 1, 3), Ch2L4Objectives.of(Ch2L4State.DOCK, all))
    }

    @Test
    fun `then the tape, the leaks and the cargo, and the manager's list with its boxes`() {
        var c = mapOf(Ch2L4Tasks.FUSES to fuses)
        assertEquals(Ch2L4Objectives.Objective(key("tape")), Ch2L4Objectives.of(Ch2L4State.DOCK, c))
        c = c + (Ch2L4Tasks.CASSETTE to 1)
        assertEquals(Ch2L4Objectives.Objective(key("leaks"), 0, 3), Ch2L4Objectives.of(Ch2L4State.DOCK, c))
        c = c + (Ch2L4Tasks.LEAKS to Ch2L4Tasks.allBits(3))
        assertEquals(Ch2L4Objectives.Objective(key("cargo")), Ch2L4Objectives.of(Ch2L4State.DOCK, c))
        c = c + (Ch2L4Tasks.CARGO to 1) + (Ch2L4Tasks.TASKLIST to 0b0101)
        assertEquals(Ch2L4Objectives.Objective(key("tasklist"), 2, 4), Ch2L4Objectives.of(Ch2L4State.DOCK, c))
    }

    @Test
    fun `the run, the fight and the bunker, and none once in the bunker's own states`() {
        var c = mapOf(
            Ch2L4Tasks.FUSES to fuses, Ch2L4Tasks.CASSETTE to 1, Ch2L4Tasks.CARGO to 1,
            Ch2L4Tasks.TASKLIST to Ch2L4Tasks.allBits(Ch2L4Tasks.LIST_COUNT),
        )
        assertEquals(Ch2L4Objectives.Objective(key("run")), Ch2L4Objectives.of(Ch2L4State.DIRECTOR, c))
        c = c + (Ch2L4Tasks.RUN_SAFE to 1)
        assertEquals(Ch2L4Objectives.Objective(key("fight")), Ch2L4Objectives.of(Ch2L4State.DIRECTOR, c))
        c = c + (Ch2L4Tasks.DIRECTOR_DOWN to 1)
        assertEquals(Ch2L4Objectives.Objective(key("bunker")), Ch2L4Objectives.of(Ch2L4State.DIRECTOR, c))
        assertEquals(Ch2L4Objectives.Objective(key("house")), Ch2L4Objectives.of(Ch2L4State.BUNKER, c))
        assertNull(Ch2L4Objectives.of(Ch2L4State.STUDIO, c))
    }
}
