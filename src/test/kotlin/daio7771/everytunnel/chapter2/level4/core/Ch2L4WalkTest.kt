package daio7771.everytunnel.chapter2.level4.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** The scripted walk of the meeting scene: places by distance along the line, the way it points, Minecraft's yaw. */
class Ch2L4WalkTest {

    private val walk = Ch2L4Walk(listOf(0.0, 6.0, 6.0), listOf(0.0, 0.0, 4.0))

    private fun close(expected: Double, actual: Double) = assertEquals(expected, actual, 1.0e-9)

    @Test
    fun `the length is the sum of its legs`() = close(10.0, walk.length)

    @Test
    fun `places are found by distance, not by leg`() {
        val ends = listOf(walk.at(0.0), walk.at(1.0), walk.at(-3.0), walk.at(9.0))
        close(0.0, ends[0].first); close(0.0, ends[0].second)
        close(6.0, ends[1].first); close(4.0, ends[1].second)
        close(0.0, ends[2].first)
        close(4.0, ends[3].second)
        val corner = walk.at(0.6)
        close(6.0, corner.first); close(0.0, corner.second)
        val after = walk.at(0.8)
        close(6.0, after.first); close(2.0, after.second)
    }

    @Test
    fun `the heading follows the leg and the yaw is Minecraft's`() {
        assertEquals(Pair(6.0, 0.0), walk.heading(0.1))
        assertEquals(Pair(0.0, 4.0), walk.heading(0.9))
        close(-90.0, Ch2L4Walk.yawOf(1.0, 0.0).toDouble())
        close(0.0, Ch2L4Walk.yawOf(0.0, 1.0).toDouble())
        close(90.0, Ch2L4Walk.yawOf(-1.0, 0.0).toDouble())
        close(180.0, Math.abs(Ch2L4Walk.yawOf(0.0, -1.0).toDouble()))
    }

    @Test
    fun `a repeated point does not break it`() {
        val still = Ch2L4Walk(listOf(1.0, 1.0, 3.0), listOf(2.0, 2.0, 2.0))
        close(2.0, still.length)
        assertEquals(Pair(2.0, 0.0), still.heading(0.0))
        close(2.0, still.at(0.5).first)
    }

    @Test
    fun `a walk needs two points`() {
        assertFailsWith<IllegalArgumentException> { Ch2L4Walk(listOf(0.0), listOf(0.0)) }
    }
}
