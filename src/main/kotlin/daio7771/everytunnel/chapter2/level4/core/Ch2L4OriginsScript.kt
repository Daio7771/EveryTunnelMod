package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.common.core.cutscene.Cutscene
import daio7771.everytunnel.common.core.cutscene.Local
import daio7771.everytunnel.common.core.cutscene.Look
import daio7771.everytunnel.common.core.cutscene.Shot
import daio7771.everytunnel.common.core.cutscene.Subtitle
import daio7771.everytunnel.common.core.cutscene.TimedLine
import daio7771.everytunnel.common.core.cutscene.Timeline
import daio7771.everytunnel.common.core.cutscene.VoiceLine

/**
 * The timings of the ending's part 3, Masterface's live broadcast of 1993 (a teaser for The Origins): black with a clock and a hum, a switch and
 * the light over him, the camera closing in while he does not move, his mask tilting as he claims the tunnel, black, and the title. Drawn over
 * the screen by `client.Ch2L4OriginsView` from what [Ch2L4OriginsStage] works out; its sounds are one track (`ch2_l4_sfx.py`, origins_bed)
 * timed to these ticks, and his two sentences.
 */
object Ch2L4OriginsScript {

    const val LIGHT_AT = 40
    const val PUSH_AT = 60
    const val PUSH_END = 140
    const val TILT_AT = 140
    const val TILT_END = 162
    const val BLACK_AT = 176
    const val TITLE_AT = 180
    const val FADE_AT = 276
    const val LENGTH = 288

    val VOICE_AT = listOf(70, 134)
    val VOICE_TICKS = listOf(46, 43)

    private const val EYE = 1.62

    fun subtitleKey(line: Int): String = "every_tunnel.ch2.l4.origins.${line + 1}"

    fun voiceId(line: Int): String = "ch2l4.origins_${line + 1}"

    /** True while the picture of the office shows. */
    fun isOnAir(tick: Double): Boolean = tick >= LIGHT_AT && tick < BLACK_AT

    fun timeline(): Timeline {
        // The player stands still behind the picture: one shot, from their own eyes.
        val eyes = Local(0.0, 0.0, EYE)
        val lines = VOICE_AT.indices.map {
            TimedLine(VoiceLine(voiceId(it), 1, VOICE_TICKS[it] * 50, emptyList()), VOICE_AT[it], VOICE_AT[it] + VOICE_TICKS[it])
        }
        val subtitles = VOICE_AT.indices.map { Subtitle(subtitleKey(it), VOICE_AT[it] + 2, VOICE_AT[it] + VOICE_TICKS[it]) }
        return Timeline(
            Cutscene(listOf(Shot(LENGTH, eyes, eyes, Look.At(Local(8.0, 0.0, EYE)))), 0, 0),
            lines, subtitles,
            blackTicks = 0, fadeTicks = 0,
        )
    }
}
