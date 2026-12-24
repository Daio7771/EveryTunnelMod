package daio7771.everytunnel.chapter2.level4.core

/**
 * The timing of Chapter 2's credits (the game's ending, part 4), in seconds since they and their song began: the opening, [SCREENS] screens
 * each with a drawing and its words, the [TOOLS] blocks of what it was made with, the thanks, and the sealed door. The song ([SONG] long)
 * ends while the door is on the screen; then, in silence, the three knocks. The screens share what the rest of [LENGTH] leaves. When each
 * drawing is traced and colored is its [Reveal]; how it looks is [Ch2L4CreditsChalk]'s. Plain Kotlin, unit tested.
 */
object Ch2L4CreditsScript {

    /** The song's length (`music.ch2l4.credits`). */
    const val SONG = 258.04

    const val LENGTH = 266.0
    const val INTRO = 10.0
    const val SCREENS = 8
    const val TOOLS = 4
    const val TOOL = 4.5
    const val THANKS = 7.0
    const val DOOR = 21.0
    const val SCREEN = (LENGTH - INTRO - TOOLS * TOOL - THANKS - DOOR) / SCREENS

    const val SCREENS_AT = INTRO
    const val TOOLS_AT = SCREENS_AT + SCREENS * SCREEN
    const val THANKS_AT = TOOLS_AT + TOOLS * TOOL
    const val DOOR_AT = THANKS_AT + THANKS

    /* The door, in seconds into its part: the knocking (the sound has its own three blows, at these moments of it), then black. */
    const val KNOCK_AT = 14.5
    val BLOWS = doubleArrayOf(0.0, 0.44, 0.92)
    const val BLACK_AT = 18.5

    enum class Part { INTRO, SCREEN, TOOLS, THANKS, DOOR }

    /** Where the credits are: which [part], which of it, [s] seconds into that one, which lasts [length]. */
    data class Moment(val part: Part, val index: Int, val s: Double, val length: Double)

    fun moment(t: Double): Moment {
        fun among(part: Part, from: Double, length: Double): Moment {
            val index = ((t - from) / length).toInt()
            return Moment(part, index, t - from - index * length, length)
        }
        return when {
            t < SCREENS_AT -> Moment(Part.INTRO, 0, t, INTRO)
            t < TOOLS_AT -> among(Part.SCREEN, SCREENS_AT, SCREEN)
            t < THANKS_AT -> among(Part.TOOLS, TOOLS_AT, TOOL)
            t < DOOR_AT -> Moment(Part.THANKS, 0, t - THANKS_AT, THANKS)
            else -> Moment(Part.DOOR, 0, t - DOOR_AT, DOOR)
        }
    }

    /** A span of seconds; [at] is how far through it [s] is, 0 to 1. */
    data class Span(val from: Double, val to: Double) {
        fun at(s: Double): Double = ((s - from) / (to - from)).coerceIn(0.0, 1.0)
    }

    /** When, in seconds into its part, a drawing's lines behind, lines in front and red strokes are traced and its color comes. */
    data class Reveal(val back: Span, val front: Span, val red: Span, val color: Span)

    val SCREEN_REVEAL = Reveal(Span(0.9, 5.0), Span(1.8, 9.5), Span(8.5, 10.0), Span(9.5, 12.5))
    val INTRO_REVEAL = Reveal(Span(0.4, 4.0), Span(1.5, 5.5), Span(5.0, 5.5), Span(5.0, 7.0))
    val DOOR_REVEAL = Reveal(Span(1.0, 5.0), Span(2.0, 10.0), Span(0.0, 0.1), Span(9.0, 12.5))
    val THANKS_REVEAL = Reveal(Span(0.0, 0.1), Span(0.2, 2.4), Span(0.0, 0.1), Span(2.2, 3.4))

    /* A screen's words, in seconds into it: the title typed from TITLE_AT, its rule, then a line at each of LINES_AT; out before it ends. */
    const val TITLE_AT = 1.2
    const val TYPE_EVERY = 0.07
    const val RULE_AT = 2.2
    val LINES_AT = doubleArrayOf(3.5, 8.0, 12.5)
    const val WORDS_OUT = 1.6

    /** When, in seconds into the door's part, its line appears: as the song is ending. */
    const val DOOR_LINE_AT = 11.0

    /** 0 to 1, slow at both ends. */
    fun smooth(p: Double): Double = p.coerceIn(0.0, 1.0).let { it * it * (3.0 - 2.0 * it) }

    /** How much of something shown from [from] to [to] is there at [s], fading at both ends. */
    fun fade(s: Double, from: Double, to: Double, fadeIn: Double = 0.6, fadeOut: Double = 0.6): Double =
        smooth((s - from) / fadeIn) * (1.0 - smooth((s - (to - fadeOut)) / fadeOut))
}
