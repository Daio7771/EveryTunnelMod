package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.common.core.cutscene.Cutscene
import daio7771.everytunnel.common.core.cutscene.Local
import daio7771.everytunnel.common.core.cutscene.Look
import daio7771.everytunnel.common.core.cutscene.Shot
import daio7771.everytunnel.common.core.cutscene.Subtitle
import daio7771.everytunnel.common.core.cutscene.Timeline

/**
 * The director's scare at the top of the stairs (skippable, every number a placeholder): the lights go out, and when they come back he is in the office's doorway, whole,
 * lunging in with the wrench up and shouting. Seen through the player's own eyes, a few blocks from him (`Ch2L4RematchPlaces.scarePlayer`): no other camera and no zoom;
 * the shock is the dark, the sound and his jump. Unit tested.
 */
object Ch2L4ScareScript {

    const val SUBTITLE = "every_tunnel.ch2.l4.director.say.return"

    /** The lights are out this long before he is there. */
    const val DARK_TICKS = 12

    /** His line (voice and subtitle), from the cinematic's start, once the screamer (1.1 s) is over, so that it is not lost under it; the voice is 2.5 s. */
    const val LINE_TICK = 22
    const val LINE_LENGTH = 52
    private const val SHOT_TICKS = 80

    val TOTAL = SHOT_TICKS + Cutscene.BANDS_TICKS

    /** Where the player looks, over his feet: his chest. The player is left looking there when the scene ends. */
    const val AIM_HEIGHT = 1.4

    /** [boss] is his feet, in the frame of the player. */
    fun timeline(boss: Local): Timeline {
        val eyes = Local(0.0, 0.0, Ch2L4MeetingScript.EYE)
        val him = Look.At(Local(boss.forward, boss.right, boss.up + AIM_HEIGHT))
        val shots = listOf(Shot(SHOT_TICKS, eyes, eyes, him))
        return Timeline(Cutscene(shots, 0, 0), emptyList(), listOf(Subtitle(SUBTITLE, LINE_TICK, LINE_TICK + LINE_LENGTH)), blackTicks = 2, fadeTicks = 2)
    }

    /** The view's shake: as his foot comes down, dying away. */
    fun shake(n: Double): Double = if (n < 0.0 || n > 22.0) 0.0 else 0.55 * (1.0 - n / 22.0)
}
