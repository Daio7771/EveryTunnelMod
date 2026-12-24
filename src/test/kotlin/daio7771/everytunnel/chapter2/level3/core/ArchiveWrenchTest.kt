package daio7771.everytunnel.chapter2.level3.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ArchiveWrenchTest {

    private val uses = 3

    @Test
    fun `the wrench lies until it is picked up, and it is owed from then on`() {
        val none = emptyMap<String, Int>()
        assertTrue(ArchiveWrench.propPresent(none))
        assertFalse(ArchiveWrench.owed(none, uses))
        val change = assertNotNull(ArchiveWrench.pickUp(none))
        val taken = mapOf(change.key to change.value)
        assertFalse(ArchiveWrench.propPresent(taken))
        assertTrue(ArchiveWrench.owed(taken, uses))
        assertEquals(uses, ArchiveWrench.usesLeft(taken, uses))
        assertNull(ArchiveWrench.pickUp(taken), "a second click does nothing")
    }

    @Test
    fun `a kill is counted with its post and the wrench breaks at its last use`() {
        var counters = mapOf(ArchiveWrench.TAKEN to 1)
        for ((n, post) in listOf("maze_1", "maze_2", "maze_3").withIndex()) {
            val changes = assertNotNull(ArchiveWrench.kill(counters, uses, post), post)
            counters = counters + changes.associate { it.key to it.value }
            assertTrue(ArchiveWrench.isKilled(counters, post))
            assertEquals(n + 1, ArchiveWrench.kills(counters, uses))
            assertEquals(n == 2, ArchiveWrench.broken(counters, uses))
        }
        assertFalse(ArchiveWrench.owed(counters, uses), "broken: no longer owed")
        assertNull(ArchiveWrench.kill(counters, uses, "maze_4"), "a broken wrench kills nothing")
    }

    @Test
    fun `no kill without the wrench, and a dead Archivist is not killed twice`() {
        assertNull(ArchiveWrench.kill(emptyMap(), uses, "maze_1"))
        val counters = mapOf(ArchiveWrench.TAKEN to 1, ArchiveWrench.killedKey("maze_1") to 1, ArchiveWrench.KILLS to 1)
        assertNull(ArchiveWrench.kill(counters, uses, "maze_1"))
        assertEquals(setOf("maze_1"), ArchiveWrench.killedPosts(counters, listOf("maze_1", "maze_2")))
    }

    @Test
    fun `odd counters are read as the nearest sane value`() {
        val odd = mapOf(ArchiveWrench.TAKEN to 5, ArchiveWrench.KILLS to 99)
        assertEquals(uses, ArchiveWrench.kills(odd, uses))
        assertTrue(ArchiveWrench.broken(odd, uses))
        assertEquals(0, ArchiveWrench.usesLeft(mapOf(ArchiveWrench.KILLS to 1), uses), "kills of a wrench never picked up give no uses")
        assertEquals(0, ArchiveWrench.kills(mapOf(ArchiveWrench.KILLS to -4), uses))
    }

    @Test
    fun `the jar reads the wrench's uses and every key is listed for the reset`() {
        val data = Ch2L3Data.parse(emptyMap(), Ch2L3Files.readAllBundled())
        assertEquals(3, data.level.objects.wrenchUses)
        assertNotNull(data.anchors.point("wrench"))
        val keys = ArchiveWrench.allKeys(data.level.hunters.posts.map { it.id })
        assertTrue(keys.containsAll(listOf("wrench_taken", "wrench_kills", "killed_maze_6")))
    }
}
