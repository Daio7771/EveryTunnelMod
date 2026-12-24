package daio7771.everytunnel.common.core.menu

/**
 * The timeline of the notice shown at every launch before the main menu (`client.screen.StartupNoticeScreen`): flashing
 * lights and jumpscares, and that the game is still in development.
 *
 * Times are in seconds. `age` runs from the first frame the player can really see the notice; `closingFor` from the
 * moment they close it, null until then. The text fades in; at [PROMPT_AT] the "press any key" line appears, and only
 * from then on can the notice be closed, so that nobody skips it by accident; closed, everything fades out and the
 * menu follows. Plain Kotlin, unit tested.
 */
object StartupNotice {

    const val FADE_IN = 1.0
    const val PROMPT_AT = 3.0
    const val PROMPT_FADE = 0.5
    const val FADE_OUT = 0.6

    /** Whether a key or a click closes the notice yet. */
    fun canClose(age: Double): Boolean = age >= PROMPT_AT

    /** Whether the notice has faded out and the menu can take its place. */
    fun done(closingFor: Double?): Boolean = closingFor != null && closingFor >= FADE_OUT

    /** How opaque the warning's title and paragraphs are, 0 to 1. */
    fun textAlpha(age: Double, closingFor: Double?): Float = (ramp(age, 0.0, FADE_IN) * remaining(closingFor)).toFloat()

    /** How opaque the "press any key" line is, 0 to 1. */
    fun promptAlpha(age: Double, closingFor: Double?): Float = (ramp(age, PROMPT_AT, PROMPT_FADE) * remaining(closingFor)).toFloat()

    private fun ramp(age: Double, from: Double, length: Double): Double = ((age - from) / length).coerceIn(0.0, 1.0)

    private fun remaining(closingFor: Double?): Double = if (closingFor == null) 1.0 else 1.0 - ramp(closingFor, 0.0, FADE_OUT)
}
