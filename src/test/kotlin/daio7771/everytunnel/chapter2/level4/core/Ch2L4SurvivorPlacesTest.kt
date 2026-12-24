package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.common.core.level.Position
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.math.hypot

class Ch2L4SurvivorPlacesTest {

    private val nooks = listOf(100.0 to 108.5, 104.0 to 118.5, 112.0 to 108.5, 116.0 to 118.5, 122.0 to 108.5)
        .map { (x, z) -> Ch2L4SurvivorPlaces.Nook(Position(x, -10.0, z), if (z < 113.5) 0f else 180f) }

    private val spots = Ch2L4SurvivorPlaces.all(nooks, Position(95.5, -10.0, 113.5), Position(126.5, -10.0, 113.5))

    @Test
    fun `eighty of them, thirty-five small, one with the sign in the middle of the last nook`() {
        assertEquals(80, spots.size)
        val small = spots.filter { it.scale < 1f }
        assertEquals(35, small.size)
        assertTrue(small.all { it.scale in Ch2L4SurvivorPlaces.SMALL_MIN..Ch2L4SurvivorPlaces.SMALL_MAX && !it.sign })
        val holder = spots.single { it.sign }
        assertTrue(abs(holder.at.x - 122.0) < 0.1 && holder.at.z < 110.0)
        assertTrue(spots.all { it.variant in 0 until Ch2L4SurvivorPlaces.VARIANTS })
    }

    @Test
    fun `nobody stands inside another or blocks the corridor's middle`() {
        for (i in spots.indices) {
            for (j in i + 1 until spots.size) {
                assertTrue(hypot(spots[i].at.x - spots[j].at.x, spots[i].at.z - spots[j].at.z) > 0.65, "$i and $j: ${spots[i].at} ${spots[j].at}")
            }
        }
        assertTrue(spots.none { abs(it.at.z - 113.5) < 2.0 })
    }

    @Test
    fun `ten against each wall, none in a nook's mouth, and the same every time`() {
        val north = spots.filter { it.at.z in 110.0..111.0 }
        val south = spots.filter { it.at.z in 116.0..117.0 }
        assertEquals(10, north.size)
        assertEquals(10, south.size)
        assertTrue(north.none { s -> listOf(100.0, 112.0, 122.0).any { abs(s.at.x - it) < 2.4 } })
        assertEquals(spots, Ch2L4SurvivorPlaces.all(nooks, Position(95.5, -10.0, 113.5), Position(126.5, -10.0, 113.5)))
    }
}
