package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.common.core.cutscene.Cutscene
import daio7771.everytunnel.common.core.cutscene.Local
import daio7771.everytunnel.common.core.cutscene.Look
import daio7771.everytunnel.common.core.cutscene.Shot
import daio7771.everytunnel.common.core.cutscene.Subtitle
import daio7771.everytunnel.common.core.cutscene.TimedLine
import daio7771.everytunnel.common.core.cutscene.Timeline
import daio7771.everytunnel.common.core.cutscene.VoiceLine
import kotlin.math.pow
import kotlin.math.sin

/**
 * The game's ending, part 2: the newspapers. Three front pages of The Daily News land one on the other on a table under a lamp, the camera
 * moves over each while a narrator sums it up, and it ends on black, on the photograph of the smallest story. The client draws it over the
 * screen (`client.Ch2L4NewsView`) from what [Ch2L4NewsStage] works out; the pictures are `tools/gui/chapter2/news_art.py`'s. Here are its
 * times, in ticks of the scene, and its camera, a [View] of the page in page units. Both sides play [timeline]. Unit tested.
 */
object Ch2L4NewsScript {

    /** A page, in page units; the pictures' layout is in `news_art.py`. */
    const val PAGE_WIDTH = 720
    const val PAGE_HEIGHT = 1020

    /** The table's picture, in page units, centred on the page's middle. */
    const val TABLE_WIDTH = 3400
    const val TABLE_HEIGHT = 1960

    /** A part of the page. */
    class Area(val x: Double, val y: Double, val width: Double, val height: Double)

    /** The photograph of page 3's small story (`news_art.py`, BOX), which has a finer picture of its own. */
    val STORY_PHOTO = Area(436.0, 804.0, 244.0, 124.0)

    const val PAGES = 3

    /** A page comes onto the table in this long. */
    const val SLIDE = 22

    /** When each page starts to slide in (the first is on the table from the start). */
    val PAGE_AT = listOf(0, 292, 512)

    /** When the narrator begins each page's line, and how long the line is (the voice file's length). */
    val VOICE_AT = listOf(50, 332, 612)
    private val VOICE_TICKS = listOf(197, 135, 151)

    /** The black closes over the last page, and the length of the scene's one shot (the bands go out after it). */
    const val FADE_AT = 790
    private const val BLACK_AT = 830
    const val LENGTH = 842

    /** Nothing shows at [tick]: the scene has not opened out of its black yet, or has closed into it. */
    fun isBlack(tick: Double): Boolean = tick < OPEN_BLACK || tick >= BLACK_AT

    private const val OPEN_BLACK = 10
    private const val OPEN_FADE = 24

    /**
     * What the camera sees: the page point at the screen's middle, how many page units the screen's height spans there, how far the camera
     * leans back from straight over it ([pitch], degrees: the page's top goes away) and how far it has gone round it ([turn], degrees).
     */
    data class View(val x: Double, val y: Double, val span: Double, val pitch: Double, val turn: Double)

    /** The whole page between the bands (the table's picture is taken from here); page 3's small story. */
    val FULL = View(360.0, 510.0, 1400.0, 20.0, 0.0)
    val CORNER = View(558.0, 853.0, 455.0, 15.0, 0.8)

    private val keys: List<Pair<Int, View>> = listOf(
        // Page 1: down to the headline, along it; the photograph, closing in on the welder; the columns; and back.
        0 to FULL.copy(span = 1440.0, turn = -1.6), 26 to FULL.copy(turn = -1.2),
        76 to View(350.0, 262.0, 690.0, 25.0, -2.4), 122 to View(372.0, 276.0, 650.0, 24.0, -1.0),
        168 to View(372.0, 545.0, 640.0, 23.0, 1.2), 214 to View(376.0, 604.0, 470.0, 21.0, 2.2),
        256 to View(348.0, 850.0, 640.0, 27.0, 0.6), 296 to FULL.copy(turn = 0.0),
        // Page 2: the headline, then slowly in on the man at the window.
        316 to FULL, 358 to View(368.0, 262.0, 690.0, 25.0, 2.2), 398 to View(352.0, 278.0, 655.0, 24.0, 1.0),
        440 to View(368.0, 540.0, 620.0, 22.0, -0.8), 486 to View(392.0, 552.0, 460.0, 19.0, -2.0),
        520 to FULL.copy(turn = -0.6),
        // Page 3: what anyone reads, and then the small story in its corner, and its dark.
        536 to FULL.copy(turn = 0.0), 566 to View(360.0, 300.0, 760.0, 25.0, 1.4), 580 to View(362.0, 330.0, 750.0, 24.0, 1.4),
        624 to CORNER, 696 to CORNER.copy(y = 856.0, span = 425.0, turn = 0.0),
        770 to View(556.0, 866.0, 250.0, 11.0, -0.8), LENGTH to View(556.0, 864.0, 196.0, 9.0, -1.4),
    )

    private val times = keys.map { it.first.toDouble() }
    private val curves = listOf<(View) -> Double>({ it.x }, { it.y }, { it.span }, { it.pitch }, { it.turn })
        .map { part -> keys.map { part(it.second) } }
        .map { it to slopes(it) }

    /** The speed at each key with which the way through all of them is smooth and never passes beyond one (Fritsch and Carlson's curve). */
    private fun slopes(values: List<Double>): List<Double> {
        val steps = values.indices.drop(1).map { (values[it] - values[it - 1]) / (times[it] - times[it - 1]) }
        return values.indices.map { i ->
            if (i == 0 || i == values.lastIndex || steps[i - 1] * steps[i] <= 0.0) 0.0 else 2.0 / (1.0 / steps[i - 1] + 1.0 / steps[i])
        }
    }

    /** The camera at [tick] (fractional): it glides from key to key without stopping at them, and is never quite still. */
    fun viewAt(tick: Double): View {
        val t = tick.coerceIn(times.first(), times.last())
        val i = times.indexOfLast { it <= t }.coerceAtMost(times.size - 2)
        val long = times[i + 1] - times[i]
        val p = (t - times[i]) / long
        val (x, y, span, pitch, turn) = curves.map { (v, m) ->
            val q = 1.0 - p
            v[i] * (1.0 + 2.0 * p) * q * q + v[i + 1] * (3.0 - 2.0 * p) * p * p + long * (m[i] * p * q * q - m[i + 1] * p * p * q)
        }
        val sway = span * SWAY
        return View(
            x + sway * sin(tick * 0.043), y + sway * 0.8 * sin(tick * 0.031 + 1.0), span, pitch + 0.25 * sin(tick * 0.027), turn + 0.2 * sin(tick * 0.037 + 2.0),
        )
    }

    /** A hand's sway, as a share of what the screen spans. */
    private const val SWAY = 0.0035

    /** The pages on the table at [tick]: 1 to [PAGES]. */
    fun pagesAt(tick: Double): Int = PAGE_AT.count { tick >= it }

    /** How far page [index] still has to come at [tick]: 1 just off the screen, 0 in its place; fast at first, settling at the end. */
    fun slide(index: Int, tick: Double): Double =
        if (index == 0) 0.0 else (1.0 - ((tick - PAGE_AT[index]) / SLIDE).coerceIn(0.0, 1.0)).pow(2.2)

    /** How each page lies (degrees): never two the same, so that the ones under show at the edges. */
    fun tilt(index: Int): Double = TILTS[index]

    private val TILTS = listOf(-1.6, 2.2, -0.6)

    /** A paper is put down at [tick]. */
    fun pageSound(tick: Int): Boolean = tick == 1 || tick in PAGE_AT.drop(1)

    /** The narrator's sentences: (page, lang key, start, end), ticks from the page's line's start. */
    private class Said(val page: Int, val key: String, val from: Int, val to: Int)

    private val said = listOf(
        Said(0, "1a", 0, 100), Said(0, "1b", 100, VOICE_TICKS[0] + 12),
        Said(1, "2a", 0, 91), Said(1, "2b", 91, VOICE_TICKS[1] + 12),
        Said(2, "3a", 0, 92), Said(2, "3b", 92, VOICE_TICKS[2] + 12),
    )

    fun subtitleKey(part: String): String = "every_tunnel.ch2.l4.news.$part"

    val SUBTITLE_PARTS: List<String> = said.map { it.key }

    fun voiceId(page: Int): String = "ch2l4.news_${page + 1}"

    fun timeline(): Timeline {
        // The player stands still behind the picture: one shot, from their own eyes.
        val eyes = Local(0.0, 0.0, EYE)
        val lines = (0 until PAGES).map { page ->
            val start = VOICE_AT[page]
            TimedLine(VoiceLine(voiceId(page), 1, VOICE_TICKS[page] * 50, emptyList()), start, start + VOICE_TICKS[page])
        }
        val subtitles = said.map { Subtitle(subtitleKey(it.key), VOICE_AT[it.page] + it.from, VOICE_AT[it.page] + it.to) }
        return Timeline(
            Cutscene(listOf(Shot(LENGTH, eyes, eyes, Look.At(Local(8.0, 0.0, EYE)))), 0, 0),
            lines, subtitles,
            blackTicks = OPEN_BLACK, fadeTicks = OPEN_FADE,
            veil = listOf(FADE_AT to 0.0, BLACK_AT to 1.0),
        )
    }

    private const val EYE = 1.62
}
