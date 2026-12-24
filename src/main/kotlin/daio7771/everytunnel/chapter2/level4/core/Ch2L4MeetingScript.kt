package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.common.core.cutscene.Cutscene
import daio7771.everytunnel.common.core.cutscene.Local
import daio7771.everytunnel.common.core.cutscene.Look
import daio7771.everytunnel.common.core.cutscene.Shot
import daio7771.everytunnel.common.core.cutscene.Subtitle
import daio7771.everytunnel.common.core.cutscene.Timeline

/**
 * The scene of the fourth task, in the manager's office (`platform.Ch2L4Meeting`): the player has ticked the last box of the manager's task list, steps and a saw
 * idling come closer from the logistics office next door, the director walks in through the door between the offices (`meet_path_*` anchors) and stops beside the desk, turns to
 * the player, talks (each of his lines its own voice; the player is mute and says nothing), and at the bang he starts to hunt: the run to the control cabin.
 * About 25 seconds, skippable. All of it through the player's own eyes: the terminal, the head turning to the door at his steps, following him to the desk and on him all
 * through the talk; no camera moves and no zoom. The words are in the lang files (`every_tunnel.ch2.l4.meeting.<n>`). Plain Kotlin, unit tested; the client builds the same timeline.
 */
object Ch2L4MeetingScript {

    /** A line of the director's: its number (its lang key and its voice `voice.ch2l4.meeting_<n>`) and for how long its subtitle stays (the voice's length). */
    data class Line(val n: Int, val seconds: Double)

    /** There is no 2: it was an answer of the player's, who is mute. */
    val LINES: List<Line> = listOf(
        Line(1, 5.8),
        Line(3, 8.2),
        Line(4, 1.4),
    )

    /** The bands come in over the player's own view this many ticks. */
    const val FLY = 10

    /** On the terminal's screen before the cut to him; between two lines; the last shot, with the bang. */
    const val SCREEN_TICKS = 30
    const val GAP_TICKS = 8
    const val BANG_TICKS = 24

    /** A standing player's eyes over their feet, and the height of the director they look at (his chest). */
    const val EYE = 1.62
    const val AIM_HEIGHT = 1.4

    /** The head turns from the screen to where his steps come from in this many ticks. */
    const val TURN_TICKS = 14

    /** The key of the subtitle of [line]. */
    fun key(line: Line) = "every_tunnel.ch2.l4.meeting.${line.n}"

    private fun ticks(seconds: Double) = Math.round(seconds * 20.0).toInt()

    /** His walk (along the `meet_path_*` anchors and on to `meet_director`) takes this long, and begins this many ticks before the cut, so that his steps are heard first. */
    const val WALK_TICKS = 100
    const val WALK_LEAD = 15

    /** The tick his walk begins at, and the one he stands at the desk. */
    const val WALK_START = FLY + SCREEN_TICKS - WALK_LEAD
    const val ARRIVE_TICK = WALK_START + WALK_TICKS

    /** He turns to face the player over this many ticks, then the talk begins. */
    const val FACE_TICKS = 10

    /** Where the talk's first line starts. */
    private const val TALK_START = ARRIVE_TICK + FACE_TICKS

    /** How far along his walk (0 to 1) he is at scene tick [tick]. */
    fun walkFraction(tick: Int): Double = ((tick - WALK_START).toDouble() / WALK_TICKS).coerceIn(0.0, 1.0)

    /** The tick each of [LINES] begins at. */
    val LINE_STARTS: List<Int> = buildList {
        var t = TALK_START
        for (line in LINES) {
            add(t)
            t += ticks(line.seconds) + GAP_TICKS
        }
    }

    /** The tick [LINES]' line [i] ends at. */
    fun lineEnd(i: Int): Int = LINE_STARTS[i] + ticks(LINES[i].seconds)

    /** The tick of the bang, and of the scene's end (the camera back, the bands gone). */
    val BANG_TICK: Int = lineEnd(LINES.lastIndex) + GAP_TICKS
    val TOTAL: Int = BANG_TICK + BANG_TICKS + Cutscene.BANDS_TICKS

    /** How hard the camera shakes at tick [n]: nothing until the bang, then a light blow that dies away. */
    fun shake(n: Double): Double = if (n < BANG_TICK) 0.0 else 0.4 * (1.0 - (n - BANG_TICK) / 16.0).coerceIn(0.0, 1.0)

    /**
     * The scene's timeline: [terminal] is the place the terminal's screen is (its centre), [door] where his walk begins and [stand] where he stops, all in the frame of the
     * player (forward, right, up from their feet). Every shot is from the player's eyes: only where they look changes.
     */
    fun timeline(terminal: Local, door: Local, stand: Local): Timeline {
        val eyes = Local(0.0, 0.0, EYE)
        fun him(at: Local) = Look.At(Local(at.forward, at.right, at.up + AIM_HEIGHT))
        val screen = Look.At(terminal)
        val shots = listOf(
            Shot(SCREEN_TICKS, eyes, eyes, screen),
            Shot(TURN_TICKS, eyes, eyes, screen, him(door)),
            Shot(ARRIVE_TICK - FLY - SCREEN_TICKS - TURN_TICKS, eyes, eyes, him(door), him(stand)),
            Shot(BANG_TICK + BANG_TICKS - ARRIVE_TICK, eyes, eyes, him(stand)),
        )
        val subtitles = LINES.mapIndexed { i, line -> Subtitle(key(line), LINE_STARTS[i], lineEnd(i)) }
        return Timeline(Cutscene(shots, FLY, 0), emptyList(), subtitles)
    }
}
