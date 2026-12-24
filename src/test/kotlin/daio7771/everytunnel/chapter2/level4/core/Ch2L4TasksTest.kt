package daio7771.everytunnel.chapter2.level4.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The dock's tasks and doors as counters. */
class Ch2L4TasksTest {

    @Test
    fun `parts of a bit counter are set, cleared and counted`() {
        var c = emptyMap<String, Int>()
        c = Ch2L4Tasks.with(c, Ch2L4Tasks.FUSES, 1)
        c = Ch2L4Tasks.with(c, Ch2L4Tasks.FUSES, 3)
        assertEquals(5, c[Ch2L4Tasks.FUSES])
        assertTrue(Ch2L4Tasks.has(c, Ch2L4Tasks.FUSES, 1))
        assertFalse(Ch2L4Tasks.has(c, Ch2L4Tasks.FUSES, 2))
        assertEquals(2, Ch2L4Tasks.count(c, Ch2L4Tasks.FUSES, Ch2L4Tasks.FUSE_COUNT))
        c = Ch2L4Tasks.with(c, Ch2L4Tasks.FUSES, 1, on = false)
        c = Ch2L4Tasks.with(c, Ch2L4Tasks.FUSES, 3, on = false)
        // A counter that is 0 is not kept, as the progress keeps none.
        assertEquals(emptyMap(), c)
    }

    @Test
    fun `a part out of range changes nothing`() {
        val c = mapOf(Ch2L4Tasks.LEAKS to 1)
        assertEquals(c, Ch2L4Tasks.with(c, Ch2L4Tasks.LEAKS, 0))
        assertEquals(c, Ch2L4Tasks.with(c, Ch2L4Tasks.LEAKS, 31))
        assertFalse(Ch2L4Tasks.has(c, Ch2L4Tasks.LEAKS, 0))
    }

    @Test
    fun `the fuse task is done with all three fuses, the others by their flag`() {
        var c = emptyMap<String, Int>()
        assertEquals(0, Ch2L4Tasks.tasksDone(c))
        for (n in 1..Ch2L4Tasks.FUSE_COUNT) c = Ch2L4Tasks.with(c, Ch2L4Tasks.FUSES, n)
        assertTrue(Ch2L4Tasks.done(c, Ch2L4Tasks.Task.FUSES))
        assertEquals(1, Ch2L4Tasks.tasksDone(c))
        assertFalse(Ch2L4Tasks.allDone(c))
        c = Ch2L4Tasks.set(c, Ch2L4Tasks.CASSETTE, 1)
        c = Ch2L4Tasks.set(c, Ch2L4Tasks.CARGO, 1)
        assertFalse(Ch2L4Tasks.allDone(c))
        c = Ch2L4Tasks.set(c, Ch2L4Tasks.TASKLIST, Ch2L4Tasks.allBits(Ch2L4Tasks.LIST_COUNT))
        assertTrue(Ch2L4Tasks.allDone(c))
        assertEquals(4, Ch2L4Tasks.tasksDone(c))
    }

    @Test
    fun `two fuses of three are not the task`() {
        val c = Ch2L4Tasks.with(Ch2L4Tasks.with(emptyMap(), Ch2L4Tasks.FUSES, 1), Ch2L4Tasks.FUSES, 2)
        assertFalse(Ch2L4Tasks.done(c, Ch2L4Tasks.Task.FUSES))
    }

    @Test
    fun `set removes a zero and the description names every counter`() {
        val c = Ch2L4Tasks.set(mapOf(Ch2L4Tasks.CARGO to 1), Ch2L4Tasks.CARGO, 0)
        assertEquals(emptyMap(), c)
        val text = Ch2L4Tasks.describe(mapOf(Ch2L4Tasks.CASSETTE to 1))
        for (key in Ch2L4Tasks.KEYS) assertTrue("$key=" in text, key)
        assertTrue("tasks 1/4" in text)
    }

    @Test
    fun `every task id is its counter's name`() {
        for (task in Ch2L4Tasks.Task.entries) assertTrue(task.id in Ch2L4Tasks.KEYS)
    }

    @Test
    fun `the tasks come in order`() {
        var c = emptyMap<String, Int>()
        assertTrue(Ch2L4Tasks.available(c, Ch2L4Tasks.Task.FUSES))
        assertFalse(Ch2L4Tasks.available(c, Ch2L4Tasks.Task.CASSETTE))
        assertFalse(Ch2L4Tasks.available(c, Ch2L4Tasks.Task.CARGO))
        for (n in 1..3) c = Ch2L4Tasks.with(c, Ch2L4Tasks.FUSES, n)
        assertTrue(Ch2L4Tasks.available(c, Ch2L4Tasks.Task.CASSETTE))
        assertFalse(Ch2L4Tasks.available(c, Ch2L4Tasks.Task.CARGO))
        c = Ch2L4Tasks.set(c, Ch2L4Tasks.CASSETTE, 1)
        assertTrue(Ch2L4Tasks.available(c, Ch2L4Tasks.Task.CARGO))
    }

    @Test
    fun `the manager's list opens after the cargo and is done with its four boxes`() {
        var c = mapOf(Ch2L4Tasks.FUSES to Ch2L4Tasks.allBits(3), Ch2L4Tasks.CASSETTE to 1)
        assertFalse(Ch2L4Tasks.available(c, Ch2L4Tasks.Task.TASKLIST))
        c = Ch2L4Tasks.set(c, Ch2L4Tasks.CARGO, 1)
        assertTrue(Ch2L4Tasks.available(c, Ch2L4Tasks.Task.TASKLIST))
        for (n in 1 until Ch2L4Tasks.LIST_COUNT) c = Ch2L4Tasks.with(c, Ch2L4Tasks.TASKLIST, n)
        assertFalse(Ch2L4Tasks.done(c, Ch2L4Tasks.Task.TASKLIST))
        c = Ch2L4Tasks.with(c, Ch2L4Tasks.TASKLIST, Ch2L4Tasks.LIST_COUNT)
        assertTrue(Ch2L4Tasks.done(c, Ch2L4Tasks.Task.TASKLIST))
    }
}
