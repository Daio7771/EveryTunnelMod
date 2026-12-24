package daio7771.everytunnel.chapter2.core

import daio7771.everytunnel.common.core.cutscene.CameraPose
import daio7771.everytunnel.common.core.cutscene.Local
import daio7771.everytunnel.common.core.cutscene.SceneFrame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ElevatorFallTest {

    private val frame = SceneFrame(10.0, 64.0, -3.0, 90.0)
    private val eyes = CameraPose(10.0, 64.0 + ElevatorFall.EYE, -3.0, 90.0, 0.0)
    private val head = Triple(10.0, 64.0 + ElevatorFall.EYE, -3.0)

    @Test
    fun `the fall lasts the plan's 26 seconds and goes black at the impact, 22 seconds in`() {
        val fall = ElevatorFall.fall()
        assertEquals(520, ElevatorFall.fallTicks)
        assertEquals(ElevatorFall.fallTicks, fall.cutscene.totalTicks)
        assertEquals(440, ElevatorFall.impactTick)
        assertEquals(0.0, fall.blackAt(0.0))
        assertEquals(0.0, fall.blackAt(ElevatorFall.impactTick - 1.0))
        assertEquals(1.0, fall.blackAt(ElevatorFall.impactTick.toDouble()))
        assertEquals(1.0, fall.blackAt(ElevatorFall.fallTicks - 1.0))
    }

    @Test
    fun `the plan's beats come in order inside the fall`() {
        val beats = listOf(ElevatorFall.ASCENT_END, ElevatorFall.STOP_END, ElevatorFall.CREAK_END, ElevatorFall.FALL_END, ElevatorFall.IMPACT_END)
        assertEquals(beats.sorted(), beats)
        assertTrue(ElevatorFall.ticks(ElevatorFall.CREAK_END) < ElevatorFall.impactTick)
    }

    @Test
    fun `in the fall the camera stays in the player's head`() {
        val fall = ElevatorFall.fall().cutscene
        for (tick in listOf(0.0, 5.0, 100.0, 300.0, 439.0)) {
            val pose = fall.pose(tick, frame, eyes, head)
            assertEquals(eyes.x, pose.x, 1e-9)
            assertEquals(eyes.y, pose.y, 1e-9)
            assertEquals(eyes.z, pose.z, 1e-9)
        }
    }

    @Test
    fun `the wake opens on a long black, blinks open lying down and rises to the eyes`() {
        val wake = ElevatorFall.wake()
        assertEquals(280, ElevatorFall.wakeTicks)
        assertEquals(ElevatorFall.wakeTicks, wake.cutscene.totalTicks)
        assertEquals(1.0, wake.blackAt(0.0))
        assertEquals(1.0, wake.blackAt(ElevatorFall.ticks(ElevatorFall.WAKE_BLACK_SECONDS) - 1.0))
        assertTrue(wake.blackAt(ElevatorFall.ticks(4.6).toDouble()) < 0.6)
        assertEquals(1.0, wake.blackAt(ElevatorFall.ticks(5.45).toDouble()), 1e-9)
        assertEquals(0.0, wake.blackAt(ElevatorFall.ticks(9.0).toDouble()))
        assertEquals(0.0, wake.blackAt(ElevatorFall.wakeTicks - 1.0))
        val low = wake.cutscene.pose(ElevatorFall.FLY_TICKS.toDouble(), frame, eyes, head)
        assertEquals(64.0 + ElevatorFall.FLOOR_EYE, low.y, 1e-9)
        assertTrue(low.pitch < -60.0)
        val sat = wake.cutscene.pose(ElevatorFall.ticks(ElevatorFall.WAKE_SAT_AT).toDouble(), frame, eyes, head)
        assertEquals(64.0 + ElevatorFall.SITTING_EYE, sat.y, 1e-9)
        val up = wake.cutscene.pose(wake.cutscene.shotsEnd.toDouble(), frame, eyes, head)
        assertEquals(64.0 + ElevatorFall.EYE, up.y, 1e-9)
    }

    @Test
    fun `the title is typed after the rise and gone by the end of the wake`() {
        val wake = ElevatorFall.wake()
        val title = wake.title!!
        assertEquals(ElevatorFall.TITLE_KEY, title.key)
        assertTrue(title.start >= ElevatorFall.ticks(ElevatorFall.WAKE_STAND_AT))
        assertTrue(title.end <= ElevatorFall.wakeTicks)
    }

    @Test
    fun `local is the inverse of the frame's places`() {
        for (yaw in listOf(0.0, 90.0, 180.0, -37.0)) {
            val f = SceneFrame(3.0, 10.0, -7.0, yaw)
            val (x, y, z) = f.at(1.5, -2.0, 0.7)
            val back = ElevatorFall.local(f, x, y, z)
            assertEquals(1.5, back.forward, 1e-9)
            assertEquals(-2.0, back.right, 1e-9)
            assertEquals(0.7, back.up, 1e-9)
        }
    }

    @Test
    fun `the places go through the packet and back, and a short packet falls back on the cab's own`() {
        val places = ElevatorFall.FallPlaces(Local(1.0, 2.0, 3.0), Local(4.0, 5.0, 6.0), Local(7.0, 8.0, 9.0))
        assertEquals(places, ElevatorFall.FallPlaces.of(places.extras()))
        assertEquals(ElevatorFall.FallPlaces.DEFAULT, ElevatorFall.FallPlaces.of(DoubleArray(0)))
    }

    @Test
    fun `the fall's shots fill exactly its time whatever the places`() {
        val far = ElevatorFall.FallPlaces(Local(10.0, -4.0, 3.0), Local(-2.0, -2.0, 1.6), Local(-2.0, 2.0, 1.6))
        assertEquals(ElevatorFall.fallTicks, ElevatorFall.fall(far).cutscene.totalTicks)
    }

    @Test
    fun `during the ascent the eyes are on the indicator, and at the creak on the ceiling`() {
        val fall = ElevatorFall.fall().cutscene
        val up = ElevatorFall.FallPlaces.DEFAULT.indicator
        val (ix, iy, iz) = frame.at(up.forward, up.right, up.up)
        val want = CameraPose.looking(eyes.x, eyes.y, eyes.z, ix, iy, iz)
        val pose = fall.pose(ElevatorFall.ticks(5.0).toDouble(), frame, eyes, head)
        assertEquals(want.pitch, pose.pitch, 1e-6)
        val ceiling = fall.pose(ElevatorFall.ticks(14.0).toDouble(), frame, eyes, head)
        assertTrue(ceiling.pitch < -60.0, "looking up: ${ceiling.pitch}")
    }

    @Test
    fun `the indicator goes up to B2, never shows B1, and falls past B4 to the dashes`() {
        val shown = (0 until ElevatorFall.impactTick).map { ElevatorFall.LABELS[ElevatorFall.indicatorAt(it)] }.fold(listOf<String>()) { acc, l ->
            if (acc.lastOrNull() == l) acc else acc + l
        }
        assertEquals(listOf("B4", "B3", "B2", "B3", "B4", "B9", "B17", "B26", "B40", "B63", "--"), shown)
        assertFalse("B1" in shown)
    }

    @Test
    fun `the shake jolts at the stop, peaks at the snap and stops in the black`() {
        val at = { s: Double -> ElevatorFall.shake(s * 20.0) }
        for (t in 0 until ElevatorFall.ticks(ElevatorFall.ASCENT_END)) assertEquals(0.0, ElevatorFall.shake(t.toDouble()))
        assertTrue(at(ElevatorFall.ASCENT_END) > 0.5)
        assertTrue(at(ElevatorFall.CREAK_END) >= 0.9)
        assertTrue(at(ElevatorFall.FALL_END - 0.1) > at(ElevatorFall.CREAK_END + 2.0))
        assertEquals(0.0, at(ElevatorFall.FALL_END))
        for (t in 0 until ElevatorFall.fallTicks) assertTrue(ElevatorFall.shake(t.toDouble()) in 0.0..1.0)
    }

    @Test
    fun `in the cab the lights flicker from the stop, sparks fly only in the fall, the two are calm then afraid`() {
        assertEquals(ElevatorFall.Lights.ON, ElevatorFall.lightsAt(0))
        assertEquals(ElevatorFall.Lights.FLICKER, ElevatorFall.lightsAt(ElevatorFall.ticks(ElevatorFall.ASCENT_END)))
        assertFalse((0 until ElevatorFall.ticks(ElevatorFall.CREAK_END)).any(ElevatorFall::sparksAt))
        assertTrue((ElevatorFall.ticks(ElevatorFall.CREAK_END) until ElevatorFall.impactTick).any(ElevatorFall::sparksAt))
        assertFalse((ElevatorFall.impactTick until ElevatorFall.fallTicks).any(ElevatorFall::sparksAt))
        assertEquals(ElevatorFall.Companions.CALM, ElevatorFall.companionsAt(0))
        assertEquals(ElevatorFall.Companions.AT_PLAYER, ElevatorFall.companionsAt(ElevatorFall.ticks(9.0)))
        assertEquals(ElevatorFall.Companions.UP, ElevatorFall.companionsAt(ElevatorFall.ticks(12.0)))
        assertEquals(ElevatorFall.Companions.DOWN, ElevatorFall.companionsAt(ElevatorFall.ticks(16.0)))
    }

    @Test
    fun `the companions' lines are subtitled in order, one at a time, before the impact`() {
        val subs = ElevatorFall.fall(ElevatorFall.FallPlaces.DEFAULT).subtitles
        assertEquals(ElevatorFall.VOICES.size, subs.size)
        subs.zipWithNext().forEach { (a, b) -> assertTrue(a.end <= b.start) }
        subs.forEach { assertTrue(it.start < it.end && it.end <= ElevatorFall.impactTick) }
    }
}
