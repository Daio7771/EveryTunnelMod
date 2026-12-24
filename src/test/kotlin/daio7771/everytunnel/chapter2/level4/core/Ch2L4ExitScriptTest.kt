package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.common.core.cutscene.HoldSkip
import daio7771.everytunnel.common.core.cutscene.SceneFrame
import daio7771.everytunnel.common.core.cutscene.CameraPose
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class Ch2L4ExitScriptTest {

    private val script = Ch2L4ExitScript
    private val frame = SceneFrame(0.0, 0.0, 0.0, 180f.toDouble())
    private val eyes = CameraPose(0.0, 1.62, 0.0, 180.0, 0.0)

    @Test
    fun `the moments follow one another and all fit in the scene`() {
        val order = listOf(
            script.SHUTTER_AT, script.WALK_AT, script.APPROACH_AT, script.TAKE_HANDS_AT, script.CUFF_AT, script.ESCORT_AT, script.PASS_AT, script.REAR_OPEN_AT,
            script.ROWAN_IN_AT, script.REAR_SHUT_AT, script.TO_WHEEL_AT, script.FRONT_OPEN_AT, script.OFFICER_IN_AT, script.FRONT_SHUT_AT,
            script.ENGINE_AT, script.DRIVE_AT, script.DRIVE_END, script.TOTAL,
        )
        assertEquals(order.sorted(), order)
        // The shutter is up before the walk out, and the screen is clear until the car is on its way out of sight.
        assertEquals(script.SHUTTER_ROWS, script.shutterRows(script.WALK_AT))
        assertEquals(0, script.shutterRows(script.SHUTTER_AT - 1))
        assertEquals(0.0, script.timeline().blackAt(script.FADE_AT.toDouble()))
        assertEquals(1.0, script.timeline().blackAt(script.DRIVE_END + 20.0))
    }

    @Test
    fun `the camera walks out without a jump and ends where the player is left`() {
        val scene = script.timeline().cutscene
        var before = scene.pose(0.0, frame, eyes, Triple(0.0, 1.62, 0.0))
        for (tick in 1..script.DRIVE_END) {
            val now = scene.pose(tick.toDouble(), frame, eyes, Triple(0.0, 1.62, 0.0))
            assertTrue(abs(now.z - before.z) < 0.2 && abs(now.x - before.x) < 0.2 && abs(now.y - before.y) < 0.05, "a jump at $tick")
            assertTrue(abs(now.yawNear(before.yaw).yaw - before.yaw) < 5.0, "a snap of the head at $tick")
            before = now
        }
        // Facing north, forward is -z.
        assertEquals(-script.STAND.forward, before.z, 1.0e-6)
        assertEquals(1.62, before.y, 1.0e-6)
    }

    @Test
    fun `the player's steps are heard while they walk and only then`() {
        val steps = (0..script.TOTAL).filter(script::footstep)
        assertEquals(11, steps.size)
        assertTrue(steps.all { it > script.WALK_AT && it <= script.APPROACH_AT + 80 })
        assertFalse(script.footstep(script.ESCORT_AT))
    }

    @Test
    fun `the car stands, drives up the road, turns left and is well gone before the screen goes black`() {
        val start = script.carAt(script.DRIVE_AT.toDouble())
        assertEquals(script.CAR, start.place)
        assertEquals(0.0, start.turn)
        var before = start
        for (tick in script.DRIVE_AT + 1..script.DRIVE_END) {
            val now = script.carAt(tick.toDouble())
            assertTrue(now.place.forward >= before.place.forward - 1.0e-9 && now.place.right <= before.place.right + 1.0e-9, "backwards at $tick")
            assertTrue(abs(now.place.forward - before.place.forward) < 0.5 && abs(now.place.right - before.place.right) < 0.5, "a jump at $tick")
            assertTrue(abs(now.turn - before.turn) < 5.0, "a snap at $tick")
            before = now
        }
        val fading = script.carAt(script.FADE_AT.toDouble())
        assertEquals(-90.0, fading.turn, 1.0e-6)
        assertTrue(fading.place.right < -20.0)
    }

    @Test
    fun `a scene is skipped by holding the key long enough, not by tapping it`() {
        val skip = HoldSkip(1000L)
        skip.press(0L)
        skip.press(500L)
        assertFalse(skip.complete(999L))
        assertTrue(skip.complete(1000L))
        skip.release()
        assertEquals(0.0, skip.progress(2000L))
    }
}
