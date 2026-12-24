package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.common.core.cutscene.Local
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The office meeting's cinematic: its timing and subtitles agree. */
class Ch2L4MeetingScriptTest {

    private val timeline = Ch2L4MeetingScript.timeline(Local(1.0, 0.0, 1.0), Local(4.0, -12.0, 0.0), Local(2.0, -5.0, 0.0))

    @Test
    fun `the scene lasts exactly as long as the script says`() {
        assertEquals(Ch2L4MeetingScript.TOTAL, timeline.cutscene.totalTicks)
    }

    @Test
    fun `every line has its subtitle, in order, inside the scene, and the director is at the desk before the first one`() {
        val subs = timeline.subtitles
        assertEquals(Ch2L4MeetingScript.LINES.size, subs.size)
        assertEquals(subs.sortedBy { it.start }, subs)
        for (s in subs) assertTrue(s.start in 0 until s.end && s.end <= Ch2L4MeetingScript.BANG_TICK)
        assertTrue(Ch2L4MeetingScript.ARRIVE_TICK + Ch2L4MeetingScript.FACE_TICKS <= subs.first().start)
        assertEquals(Ch2L4MeetingScript.key(Ch2L4MeetingScript.LINES.first()), subs.first().key)
    }

    @Test
    fun `his subtitles last as long as his voices and the shake starts at the bang`() {
        // The lengths of `voice/ch2l4/meeting_<n>.ogg`, in seconds.
        for ((n, seconds) in mapOf(1 to 5.76, 3 to 8.16, 4 to 1.12)) {
            val line = Ch2L4MeetingScript.LINES.single { it.n == n }
            assertTrue(line.seconds >= seconds && line.seconds < seconds + 0.5)
        }
        assertEquals(0.0, Ch2L4MeetingScript.shake(Ch2L4MeetingScript.BANG_TICK - 1.0))
        assertTrue(Ch2L4MeetingScript.shake(Ch2L4MeetingScript.BANG_TICK.toDouble()) > 0.0)
        assertEquals(0.0, Ch2L4MeetingScript.shake(Ch2L4MeetingScript.TOTAL.toDouble()))
    }

    @Test
    fun `every shot is from the player's own eyes`() {
        val eyes = Local(0.0, 0.0, Ch2L4MeetingScript.EYE)
        for (shot in timeline.cutscene.shots) {
            assertEquals(eyes, shot.from)
            assertEquals(eyes, shot.to)
        }
        assertEquals(0, timeline.cutscene.flyOutTicks)
    }

    @Test
    fun `his walk starts before the player turns to the door and is over before he speaks`() {
        assertTrue(Ch2L4MeetingScript.WALK_START < Ch2L4MeetingScript.FLY + Ch2L4MeetingScript.SCREEN_TICKS)
        assertEquals(0.0, Ch2L4MeetingScript.walkFraction(Ch2L4MeetingScript.WALK_START))
        assertEquals(1.0, Ch2L4MeetingScript.walkFraction(Ch2L4MeetingScript.ARRIVE_TICK))
        assertTrue(Ch2L4MeetingScript.ARRIVE_TICK < Ch2L4MeetingScript.LINE_STARTS.first())
    }
}
