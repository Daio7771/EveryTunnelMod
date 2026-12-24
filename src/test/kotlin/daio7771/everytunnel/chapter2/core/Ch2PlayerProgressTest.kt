package daio7771.everytunnel.chapter2.core

import daio7771.everytunnel.chapter2.level1.core.Ch2L1State
import daio7771.everytunnel.chapter2.level2.core.Ch2L2Snapshot
import daio7771.everytunnel.chapter2.level2.core.Ch2L2State
import daio7771.everytunnel.chapter2.level3.core.Ch2L3Snapshot
import daio7771.everytunnel.chapter2.level3.core.Ch2L3State
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Ch2PlayerProgressTest {

    @Test
    fun `a player begins Chapter 2's Level 1 at the clock and a new game takes them back there`() {
        val progress = Ch2PlayerProgress()
        assertEquals(Ch2L1State.ACT1_CLOCKIN, progress.l1State)
        progress.l1State = Ch2L1State.ACT3_EXPLORE
        assertTrue("ACT3_EXPLORE" in progress.describe())
        progress.clear()
        assertEquals(Ch2L1State.ACT1_CLOCKIN, progress.l1State)
    }

    @Test
    fun `playing Chapter 2's Level 1 is a flag that a new game clears`() {
        val progress = Ch2PlayerProgress()
        assertFalse(progress.l1Active)
        progress.l1Active = true
        assertTrue("active" in progress.describe())
        progress.clear()
        assertFalse(progress.l1Active)
    }

    @Test
    fun `counters keep only what is not zero and clear by prefix`() {
        val progress = Ch2PlayerProgress()
        progress.setL1Counter("heard_a1", 1)
        progress.setL1Counter("heard_a2", 1)
        progress.setL1Counter("tubes", 5)
        progress.setL1Counter("broom", 0)
        assertEquals(mapOf("heard_a1" to 1, "heard_a2" to 1, "tubes" to 5), progress.l1CounterMap)
        progress.clearL1Counters("heard_")
        assertEquals(mapOf("tubes" to 5), progress.l1CounterMap)
        progress.clear()
        assertEquals(0, progress.l1Counter("tubes"))
    }

    @Test
    fun `Level 2 keeps its state, counters and saved game apart, and forgetting it leaves Level 1`() {
        val progress = Ch2PlayerProgress()
        assertEquals(Ch2L2State.ARRIVED, progress.l2State)
        progress.l1State = Ch2L1State.DONE
        progress.l2Active = true
        progress.l2State = Ch2L2State.GUARD_FIGHT
        progress.setL2Counter("stuns", 2)
        progress.l2Snapshot = Ch2L2Snapshot("vestibule", Ch2L2State.CATACOMBS, mapOf("read_order" to 1))
        assertTrue("GUARD_FIGHT" in progress.describe() && "vestibule" in progress.describe())
        progress.replaceL2Counters(progress.l2Snapshot!!.counters)
        assertEquals(mapOf("read_order" to 1), progress.l2CounterMap)
        progress.clearL2()
        assertEquals(Ch2L2State.ARRIVED, progress.l2State)
        assertFalse(progress.l2Active)
        assertNull(progress.l2Snapshot)
        assertEquals(Ch2L1State.DONE, progress.l1State)
        progress.l2Snapshot = Ch2L2Snapshot("entry", Ch2L2State.ARRIVED, emptyMap())
        progress.clear()
        assertNull(progress.l2Snapshot)
    }

    @Test
    fun `Level 3 keeps its state, counters and saved game apart, and forgetting it leaves Level 2`() {
        val progress = Ch2PlayerProgress()
        assertEquals(Ch2L3State.START, progress.l3State)
        progress.l2Snapshot = Ch2L2Snapshot("chapter_end", Ch2L2State.DONE, emptyMap())
        progress.l3Active = true
        progress.l3State = Ch2L3State.AWAKE
        progress.setL3Counter("discs", 3)
        progress.setL3Counter("none", 0)
        progress.l3Snapshot = Ch2L3Snapshot("lounge", Ch2L3State.AWAKE, mapOf("discs" to 1), seed = 42)
        assertEquals("lounge", progress.l3Snapshot!!.reached)
        assertTrue("AWAKE" in progress.describe() && "lounge" in progress.describe())
        assertEquals(mapOf("discs" to 3), progress.l3CounterMap)
        progress.replaceL3Counters(progress.l3Snapshot!!.counters)
        assertEquals(mapOf("discs" to 1), progress.l3CounterMap)
        progress.clearL3()
        assertEquals(Ch2L3State.START, progress.l3State)
        assertFalse(progress.l3Active)
        assertEquals(0, progress.l3Counter("discs"))
        assertNull(progress.l3Snapshot)
        assertEquals("chapter_end", progress.l2Snapshot?.checkpoint)
        progress.l3Snapshot = Ch2L3Snapshot("lounge", Ch2L3State.AWAKE, emptyMap())
        progress.clear()
        assertNull(progress.l3Snapshot)
        assertNull(progress.l2Snapshot)
    }
}
