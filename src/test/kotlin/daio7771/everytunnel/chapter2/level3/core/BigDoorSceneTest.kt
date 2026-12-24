package daio7771.everytunnel.chapter2.level3.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Big Door's cinematic (F3): about ten seconds, its beats inside it and in order, the shaking where the door moves. */
class BigDoorSceneTest {

    @Test
    fun `the timeline lasts what the server counts, about ten seconds`() {
        val timeline = BigDoorScene.timeline()
        assertEquals(BigDoorScene.totalTicks, timeline.cutscene.totalTicks)
        assertTrue(BigDoorScene.totalTicks in 180..240, "${BigDoorScene.totalTicks} ticks is not about 10 s")
    }

    @Test
    fun `the beats come in order, inside the shots, and the shaking is over before the camera comes back`() {
        val shotsEnd = BigDoorScene.timeline().cutscene.shotsEnd
        assertTrue(BigDoorScene.SOUND_AT < BigDoorScene.SEAM_AT && BigDoorScene.SEAM_AT < BigDoorScene.LEAVES_AT && BigDoorScene.LEAVES_AT < BigDoorScene.CALM_AT)
        assertTrue(BigDoorScene.SOUND_AT > BigDoorScene.FLY_TICKS)
        assertTrue(BigDoorScene.CALM_AT <= shotsEnd)
        assertTrue(BigDoorScene.LEAVES_AT + 20 < shotsEnd, "the open door is seen for a while")
    }

    @Test
    fun `the camera shakes only while the door moves, harder as the leaves go than before the seam`() {
        assertEquals(0.0, BigDoorScene.shake(0.0))
        assertEquals(0.0, BigDoorScene.shake(BigDoorScene.SOUND_AT - 1.0))
        assertEquals(0.0, BigDoorScene.shake(BigDoorScene.CALM_AT.toDouble()))
        assertEquals(0.0, BigDoorScene.shake(BigDoorScene.totalTicks.toDouble()))
        assertTrue(BigDoorScene.shake(BigDoorScene.SOUND_AT.toDouble()) > 0.0)
        assertTrue(BigDoorScene.shake(BigDoorScene.LEAVES_AT.toDouble()) > BigDoorScene.shake(BigDoorScene.SEAM_AT - 1.0))
        for (n in 0..BigDoorScene.totalTicks) assertTrue(BigDoorScene.shake(n.toDouble()) in 0.0..1.0)
    }
}
