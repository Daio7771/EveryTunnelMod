package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.common.core.cutscene.Local
import daio7771.everytunnel.common.core.level.Position
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class Ch2L4RematchTest {

    private val rules = Ch2L4RematchRules.DEFAULT

    private fun brain() = Ch2L4RematchBrain(rules).also { it.begin(0) }

    private val grace = Ch2L4RematchBrain.ticks(rules.graceSeconds)

    @Test
    fun `he waits out the grace, then comes on and swings when close`() {
        val b = brain()
        assertFalse(b.tick(0, 1.0, true).moves)
        assertTrue(b.tick(grace, 10.0, true).moves)
        val swing = b.tick(grace + 1, 1.5, true)
        assertTrue(swing.swingStarted)
        val windup = Ch2L4RematchBrain.ticks(rules.windupSeconds)
        assertFalse(b.tick(grace + 2, 1.5, true).strikes)
        assertTrue(b.tick(grace + 1 + windup, 1.5, true).strikes)
        assertEquals(Ch2L4RematchBrain.State.RECOVER, b.state)
    }

    @Test
    fun `stepping away from a swing avoids it`() {
        val b = brain()
        b.tick(grace, 1.5, true)
        assertFalse(b.tick(grace + Ch2L4RematchBrain.ticks(rules.windupSeconds), rules.hitRange + 0.5, true).strikes)
    }

    @Test
    fun `the pipe only hurts him blinded, and six blows kill him`() {
        val b = brain()
        assertEquals(Ch2L4RematchBrain.Blow.NOT_BLINDED, b.struck(grace, behind = true))
        val cooldown = Ch2L4RematchBrain.ticks(rules.hitCooldownSeconds)
        var t = grace
        for (n in 1 until rules.hits) {
            assertTrue(b.blind(t))
            assertEquals(Ch2L4RematchBrain.Blow.LANDED, b.struck(t, behind = true))
            assertEquals(Ch2L4RematchBrain.Blow.TOO_SOON, b.struck(t + 1, behind = true))
            t += cooldown
        }
        b.blind(t)
        assertEquals(Ch2L4RematchBrain.Blow.FINISHED, b.struck(t, behind = true))
        assertFalse(b.blind(t + 1))
        assertFalse(b.tick(t + 1, 1.0, true).moves)
    }

    @Test
    fun `blinded, only a blow at his back counts`() {
        val b = brain()
        assertTrue(b.blind(grace))
        assertEquals(Ch2L4RematchBrain.Blow.FROM_THE_FRONT, b.struck(grace, behind = false))
        assertEquals(0, b.hits)
        assertEquals(Ch2L4RematchBrain.Blow.LANDED, b.struck(grace, behind = true))
        // Facing south (yaw 0): behind him is north.
        val him = Position(0.0, 0.0, 0.0)
        assertTrue(Ch2L4RematchPlaces.atHisBack(him, 0f, Position(0.0, 0.0, -2.0), rules.backAngle))
        assertTrue(Ch2L4RematchPlaces.atHisBack(him, 0f, Position(1.5, 0.0, -1.0), rules.backAngle))
        assertFalse(Ch2L4RematchPlaces.atHisBack(him, 0f, Position(2.0, 0.0, 0.0), rules.backAngle))
        assertFalse(Ch2L4RematchPlaces.atHisBack(him, 0f, Position(0.0, 0.0, 2.0), rules.backAngle))
    }

    @Test
    fun `the three extinguishers hold twice the blasts his six blows need`() {
        assertTrue(Ch2L4Props.EXTINGUISHERS * rules.charges >= 2 * rules.hits)
    }

    @Test
    fun `a blast stops his swing and wears off`() {
        val b = brain()
        b.tick(grace, 1.5, true)
        b.blind(grace + 1)
        assertFalse(b.tick(grace + Ch2L4RematchBrain.ticks(rules.windupSeconds), 1.5, true).strikes)
        val over = grace + 1 + Ch2L4RematchBrain.ticks(rules.blindSeconds)
        b.tick(over, 8.0, true)
        assertEquals(Ch2L4RematchBrain.State.RECOVER, b.state)
        assertTrue(b.tick(over + Ch2L4RematchBrain.ticks(rules.recoverSeconds), 8.0, true).moves)
    }

    @Test
    fun `the blast reaches him only ahead and near`() {
        val eyes = Position(0.0, 1.6, 0.0)
        val south = Position(0.0, 0.0, 1.0)
        assertTrue(Ch2L4RematchPlaces.sprayReaches(rules, eyes, south, Position(0.5, 1.3, 4.0)))
        assertFalse(Ch2L4RematchPlaces.sprayReaches(rules, eyes, south, Position(0.0, 1.3, -4.0)))
        assertFalse(Ch2L4RematchPlaces.sprayReaches(rules, eyes, south, Position(0.0, 1.3, 9.0)))
    }

    @Test
    fun `the scare starts at the top of the stairs, beside the player`() {
        val stairs = Position(50.0, 0.0, 82.5)
        assertFalse(Ch2L4RematchPlaces.atTheStairs(Position(50.0, 0.0, 81.0), stairs))
        assertTrue(Ch2L4RematchPlaces.atTheStairs(Position(49.0, 0.0, 83.0), stairs))
        assertFalse(Ch2L4RematchPlaces.atTheStairs(Position(50.0, -8.0, 84.0), stairs))
        val spot = Ch2L4RematchPlaces.scareSpot(Position(53.5, 0.0, 84.5)).at
        assertEquals(53.0, spot.x)
        assertEquals(49.5, Ch2L4RematchPlaces.scarePlayer(Position(51.9, 0.0, 84.0), spot).x)
        assertEquals(49.0, Ch2L4RematchPlaces.scarePlayer(Position(49.0, 0.0, 84.0), spot).x)
    }

    @Test
    fun `the scare has its line inside it`() {
        val timeline = Ch2L4ScareScript.timeline(Local(3.5, 0.0, 0.0))
        assertEquals(Ch2L4ScareScript.TOTAL, timeline.cutscene.totalTicks)
        assertTrue(timeline.subtitles.all { it.end < Ch2L4ScareScript.TOTAL })
    }

    @Test
    fun `the death scene has its line inside it`() {
        val timeline = Ch2L4FallScript.timeline(Local(2.5, 0.0, 1.0), Local(-3.0, 4.0, 1.7), Local(3.0, 5.0, 1.7))
        assertEquals(Ch2L4FallScript.TOTAL, timeline.cutscene.totalTicks)
        assertTrue(timeline.subtitles.all { it.end < Ch2L4FallScript.FALL_TICK + 40 })
    }
}
