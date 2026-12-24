package daio7771.everytunnel.chapter2.level4.core

/**
 * The maths of Rowan's voice coming out of the studio's wall speakers (`client.Ch2L4RowanSpeakers`) and of the music making room for it.
 * Every speaker plays the same line at once; their volumes are shares of one total, more for the nearer ones, so the line is as loud anywhere
 * in the studio (a cinematic's camera too) and still comes from the walls.
 */
object Ch2L4Speakers {

    /** Softens the shares (blocks²): a speaker six blocks away weighs half as much as one right at the listener. */
    private const val SOFT_SQ = 36.0

    /** The music's volume, as a factor of its own, while he speaks (✎), and how much it moves a tick down and back up. */
    const val DUCKED = 0.35f
    private const val DOWN_STEP = 0.13f
    private const val UP_STEP = 0.033f

    /** Each speaker's share of the line's volume, from its squared distance to the listener; together they add up to 1. */
    fun shares(distancesSq: List<Double>): List<Float> {
        val weights = distancesSq.map { 1.0 / (SOFT_SQ + it) }
        val total = weights.sum()
        return weights.map { (it / total).toFloat() }
    }

    /** The music's factor a tick after [current]: down to [DUCKED] while he speaks (in a quarter of a second), back to 1 after (in a second). */
    fun duck(current: Float, speaking: Boolean): Float =
        if (speaking) (current - DOWN_STEP).coerceAtLeast(DUCKED) else (current + UP_STEP).coerceAtMost(1f)
}
