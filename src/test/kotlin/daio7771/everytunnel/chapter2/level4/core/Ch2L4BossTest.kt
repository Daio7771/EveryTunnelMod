package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.common.core.cutscene.Local
import daio7771.everytunnel.common.core.level.Position
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

class Ch2L4BossTest {

    private val rules = Ch2L4BossRules.DEFAULT
    private val grace = Ch2L4BossRules.ticks(rules.graceSeconds)

    private fun charging(): Pair<Ch2L4BossBrain, Long> {
        val brain = Ch2L4BossBrain(rules).apply { begin(0) }
        var t = grace
        while (brain.state != Ch2L4BossBrain.State.CHARGE) brain.tick(t++, 10.0, true)
        return brain to t
    }

    @Test
    fun `a charge into a pillar stuns him, any other does not`() {
        val (stunned, t) = charging()
        stunned.endCharge(t, pillar = true)
        assertEquals(Ch2L4BossBrain.State.STUNNED, stunned.state)
        stunned.tick(t + Ch2L4BossRules.ticks(rules.stunSeconds), 10.0, true)
        assertEquals(Ch2L4BossBrain.State.WALK, stunned.state)

        val (dazed, u) = charging()
        dazed.endCharge(u, pillar = false)
        assertEquals(Ch2L4BossBrain.State.RECOVER, dazed.state)
    }

    @Test
    fun `a charge hits once, and nothing attacks during the grace`() {
        val (brain, _) = charging()
        assertTrue(brain.runsInto())
        assertFalse(brain.runsInto())
        val fresh = Ch2L4BossBrain(rules).apply { begin(0) }
        assertEquals(Ch2L4BossBrain.State.WALK, fresh.tick(grace - 1, 1.0, true).state)
        assertEquals(Ch2L4BossBrain.State.SWIPE, fresh.tick(grace, 1.0, true).state)
    }

    @Test
    fun `only the gem counts, the fourth shot enrages and the eighth kills`() {
        val brain = Ch2L4BossBrain(rules).apply { begin(0) }
        assertEquals(Ch2L4BossBrain.Shot.DEFLECTED, brain.shot(inGem = false))
        val outcomes = (1..rules.hits).map { brain.shot(inGem = true) }
        assertEquals(Ch2L4BossBrain.Shot.ENRAGED, outcomes[rules.enrageAt - 1])
        assertEquals(Ch2L4BossBrain.Shot.KILLED, outcomes.last())
        assertEquals(Ch2L4BossBrain.Shot.TOO_LATE, brain.shot(inGem = true))
    }

    @Test
    fun `there is always a shell lying or on its way`() {
        val shells = Ch2L4Shells(rules, Random(1)).apply { begin() }
        var t = 0L
        repeat(200) {
            assertEquals(rules.shellsShown, shells.shown.size + shells.pending)
            shells.shown.firstOrNull()?.let { spot -> shells.take(spot, t) }
            t += 40
            shells.tick(t)
        }
    }

    @Test
    fun `the gem is behind him`() {
        val at = Position(0.0, 0.0, 0.0)
        // Facing south (yaw 0): behind is north (negative z).
        assertTrue(Ch2L4BossAim.atTheGem(at, 0f, Position(0.0, 0.0, -5.0), rules.gemAngle))
        assertFalse(Ch2L4BossAim.atTheGem(at, 0f, Position(0.0, 0.0, 5.0), rules.gemAngle))
        assertFalse(Ch2L4BossAim.atTheGem(at, 0f, Position(5.0, 0.0, 0.0), rules.gemAngle))
        // Facing west (yaw 90): behind is east.
        assertTrue(Ch2L4BossAim.atTheGem(at, 90f, Position(5.0, 0.0, 0.0), rules.gemAngle))
    }

    @Test
    fun `the cinematics last as long as their scripts, their lines in order inside them`() {
        val p = Local(1.0, 0.0, 0.0)
        val q = Local(7.0, 1.0, 1.5)
        for ((timeline, total) in listOf(Ch2L4BossScripts.intro(p, p, q, q) to Ch2L4BossScripts.INTRO_TOTAL, Ch2L4BossScripts.end(p, p, q, q) to Ch2L4BossScripts.END_TOTAL)) {
            assertEquals(total, timeline.cutscene.totalTicks)
            timeline.subtitles.zipWithNext().forEach { (a, b) -> assertTrue(a.end <= b.start) }
            assertTrue(timeline.subtitles.last().end <= total)
        }
        assertEquals(1.0, Ch2L4BossScripts.end(p, p, q, q).blackAt(Ch2L4BossScripts.END_TOTAL.toDouble()))
        // The gem has burst and he lies still before Rowan speaks; guard 14 is gone only after Rowan's second line.
        assertTrue(Ch2L4BossScripts.LAND_TICK < Ch2L4BossScripts.LINE_7_TICK)
        assertTrue(Ch2L4BossScripts.GROW_TICK >= Ch2L4BossScripts.LINE_2_TICK + Ch2L4BossScripts.LINE_TICKS[1])
    }

    @Test
    fun `the skip command's second phase begins enraged`() {
        val brain = Ch2L4BossBrain(rules).apply { begin(0, already = rules.enrageAt) }
        assertTrue(brain.enraged)
        repeat(rules.hits - rules.enrageAt - 1) { assertEquals(Ch2L4BossBrain.Shot.LANDED, brain.shot(inGem = true)) }
        assertEquals(Ch2L4BossBrain.Shot.KILLED, brain.shot(inGem = true))
    }
}
