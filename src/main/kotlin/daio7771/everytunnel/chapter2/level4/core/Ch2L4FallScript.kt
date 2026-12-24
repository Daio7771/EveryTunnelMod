package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.common.core.cutscene.Cutscene
import daio7771.everytunnel.common.core.cutscene.Local
import daio7771.everytunnel.common.core.cutscene.Look
import daio7771.everytunnel.common.core.cutscene.Shot
import daio7771.everytunnel.common.core.cutscene.Subtitle
import daio7771.everytunnel.common.core.cutscene.Timeline

/**
 * The director's death (skippable, every number a placeholder): the last blow throws him back, he comes down on his knees, his mask breaks, he shouts his last line
 * pointing at the stairs, and falls on his face. Two still shots, his whole body in both: one until he falls, one of the fall from another side. Where the
 * camera stands comes from [Ch2L4Deaths]; he faces one way all through (the stairs, if there is room), so that he never turns. Unit tested.
 */
object Ch2L4FallScript {

    const val SUBTITLE = "every_tunnel.ch2.l4.director.say.last"

    /** His knees are down (`kneel`, 1.6 s), then his mask breaks. */
    const val KNEEL_TICKS = 32
    const val MASK_TICK = 38

    /** The tick his line (voice and subtitle) begins; how long the subtitle stays (the voice is 3.1 s). */
    const val LINE_TICK = 50
    const val LINE_LENGTH = 70

    /** He raises his arm to the stairs (`point`, 2.6 s), and he falls (`fall`, 1.7 s; his body lands [LAND] ticks in). */
    const val POINT_TICK = LINE_TICK + 16
    const val FALL_TICK = POINT_TICK + 56
    private const val LAND = 21
    private const val AFTER = 62

    /** The cut to the second camera: just before he falls. */
    private const val CUT = FALL_TICK - 4

    val TOTAL = FALL_TICK + AFTER + Cutscene.BANDS_TICKS

    /** His face over his feet, standing. */
    const val HEAD = 2.0

    /** The black the scene opens out of: he is put where he can fall under it. */
    private const val BLACK = 3
    private const val FADE = 5

    /** [aim] is what both still cameras look at: the middle of the room his fall takes ([Ch2L4Deaths]). All in the frame of the player. */
    fun timeline(aim: Local, first: Local, second: Local): Timeline {
        val shots = listOf(
            Shot(CUT, first, first, Look.At(aim)),
            Shot(FALL_TICK + AFTER - CUT, second, second, Look.At(aim)),
        )
        val subtitles = listOf(Subtitle(SUBTITLE, LINE_TICK, LINE_TICK + LINE_LENGTH))
        return Timeline(Cutscene(shots, 0, 0), emptyList(), subtitles, blackTicks = BLACK, fadeTicks = FADE)
    }

    /** The camera's shake, light: as the mask breaks, and as his body hits the floor. */
    fun shake(n: Double): Double = burst(n, MASK_TICK, 0.25) + burst(n, FALL_TICK + LAND, 0.3)

    internal fun burst(n: Double, at: Int, strength: Double): Double {
        val age = n - at
        return if (age < 0.0 || age > 12.0) 0.0 else strength * (1.0 - age / 12.0)
    }
}
