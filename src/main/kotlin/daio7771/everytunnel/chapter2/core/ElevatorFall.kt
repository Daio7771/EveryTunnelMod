package daio7771.everytunnel.chapter2.core

import daio7771.everytunnel.common.core.cutscene.Cutscene
import daio7771.everytunnel.common.core.cutscene.Local
import daio7771.everytunnel.common.core.cutscene.Look
import daio7771.everytunnel.common.core.cutscene.SceneFrame
import daio7771.everytunnel.common.core.cutscene.Shot
import daio7771.everytunnel.common.core.cutscene.Subtitle
import daio7771.everytunnel.common.core.cutscene.Timeline
import daio7771.everytunnel.common.core.cutscene.TitleCue
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The fall of the service lift between Chapter 2's Level 2 and Level 3, The Archives, as two cinematics laid out in ticks, and what the
 * world does on the same ticks. Plain Kotlin: the server counts the same ticks the client draws (`level2.platform.Ch2L2Ending` plays
 * [fall] in the lift and drives the cab with [indicatorAt], [lightsAt], [sparksAt] and [companionsAt]; `level3.platform.Ch2L3Wake` plays
 * [wake] in the reception). Unit tested.
 *
 * - **[fall]**, in the lift, from where the player stands in the cab and the way they face: the gate already shut, the ascent
 *   ([ASCENT_END]: the eyes on the floor indicator, B4, B3, B2), the stop ([STOP_END]: a jolt, the lights flicker, the eyes go to the
 *   two companions, who look back and tremble), the creaking ([CREAK_END]: the eyes on the ceiling), the free fall ([FALL_END]: the eyes
 *   back on the indicator racing down past B4 into floors that do not exist, then `--`; sparks past the gate; the camera shaking harder
 *   and harder, [shake]); at [impactTick] the screen goes black at once and stays black to its end ([fallTicks]: the ringing). The cab
 *   never moves: the motion is the camera's, the lights', the indicator's and the sounds'. The player is taken to Level 3 in that black.
 *   Where the indicator and the companions are comes from the world, as [FallPlaces] in the scene's frame ([FallPlaces.extras]).
 * - **[wake]**, in the reception, from the wake anchor: a long black ([WAKE_BLACK_SECONDS], after the fall's own), then the eyes open
 *   blinking ([WAKE_BLINKS]) on the ceiling, lying on the floor; the head turns aside, the player sits up, then stands; the level's
 *   title is typed ([TITLE_KEY]); then the control is the player's ([wakeTicks]).
 *
 * Every time here is a constant to tune.
 */
object ElevatorFall {

    /** A standing person's eyes over their feet. */
    const val EYE = 1.62

    /** Lying on the floor: the eyes this high. */
    const val FLOOR_EYE = 0.3

    /** The plan's sequence, in seconds from the gate shut (the start of [fall]). */
    const val ASCENT_END = 8.0
    const val STOP_END = 11.0
    const val CREAK_END = 15.0
    const val FALL_END = 22.0
    const val IMPACT_END = 26.0

    /** Sitting on the floor: the eyes this high. */
    const val SITTING_EYE = 0.95

    /** The wake-up in the reception, in seconds (the black included). */
    const val WAKE_SECONDS = 14.0

    /** The wake opens on this much black (the fall already ended on [IMPACT_END] - [FALL_END] of it), then the eyes blink open. */
    const val WAKE_BLACK_SECONDS = 4.0

    /** The eyelids, (second, how black): half open, shut, open a little more, shut, then open for good. */
    val WAKE_BLINKS = listOf(
        4.0 to 1.0, 4.6 to 0.5, 5.2 to 0.45, 5.45 to 1.0, 5.9 to 1.0, 6.4 to 0.3, 6.9 to 0.25,
        7.05 to 1.0, 7.2 to 1.0, 7.8 to 0.08, 8.6 to 0.0,
    )

    /** The body, in seconds: lying looking up until [WAKE_TURN_AT], the head turned aside by [WAKE_TURNED_AT], sitting from
     *  [WAKE_SIT_AT] to [WAKE_SAT_AT], standing from [WAKE_STAND_AT] to [WAKE_STOOD_AT]. */
    const val WAKE_TURN_AT = 7.0
    const val WAKE_TURNED_AT = 8.0
    const val WAKE_SIT_AT = 8.4
    const val WAKE_SAT_AT = 10.0
    const val WAKE_STAND_AT = 10.4
    const val WAKE_STOOD_AT = 12.0

    /** The companions' lines in the fall, subtitled: (lang key, second the words start, second they end). Their sound is in the
     *  fall's one track (`tools/sounds/chapter2/catalog_ch2.py`, `FALL_VOICES`, at the same times); the scream and the panting
     *  after them have no subtitle. */
    val VOICES = listOf(
        Triple("subtitle.every_tunnel.ch2l3.fall_01", 8.3, 10.1),
        Triple("subtitle.every_tunnel.ch2l3.fall_02_b", 10.1, 13.3),
        Triple("subtitle.every_tunnel.ch2l3.fall_03", 13.5, 14.7),
        Triple("subtitle.every_tunnel.ch2l3.fall_04_b", 14.7, 17.8),
    )

    /** The title of Level 3, typed at the end of the wake: its lang key and its times (seconds). */
    const val TITLE_KEY = "title.every_tunnel.ch2l3"
    const val TITLE_AT = 11.0
    const val TITLE_TYPE = 1.0
    const val TITLE_HOLD = 1.4
    const val TITLE_FADE = 0.6

    /** The camera's flights out of and back into the player's head: both at the eyes here, so they move nothing. */
    const val FLY_TICKS = 10

    /** How far ahead the eyes look when they look straight ahead. */
    private const val AHEAD = 4.0

    /** The cab's ceiling over its floor (the eyes look up at it while the rope creaks). */
    const val CEILING = 4.0

    fun ticks(seconds: Double): Int = (seconds * 20.0).roundToInt()

    /** The whole fall, from the gate shut to the end of the ringing in the black. */
    val fallTicks: Int = ticks(IMPACT_END)

    /** The impact: from here the screen is black. */
    val impactTick: Int = ticks(FALL_END)

    /** The whole wake-up. */
    val wakeTicks: Int = ticks(WAKE_SECONDS)

    // --- the places ------------------------------------------------------------------------------------------------

    /** Where the floor indicator and the two companions' eyes are, from the player in the cab (the scene's frame). */
    data class FallPlaces(val indicator: Local, val coworker: Local, val workerB: Local) {

        /** As the scene's packet carries them. */
        fun extras(): DoubleArray = doubleArrayOf(
            indicator.forward, indicator.right, indicator.up,
            coworker.forward, coworker.right, coworker.up,
            workerB.forward, workerB.right, workerB.up,
        )

        companion object {
            /** The places as Level 2's cab has them, round its `lift_player` anchor: for a scene without them (an old packet, a test). */
            val DEFAULT = FallPlaces(Local(1.0, 2.35, 2.5), Local(-1.0, -1.0, EYE), Local(-1.0, 2.0, EYE))

            /** The places [extras] carries, or [DEFAULT]'s for any it lacks. */
            fun of(extras: DoubleArray): FallPlaces {
                fun at(i: Int, fallback: Local) = if (extras.size >= i + 3) Local(extras[i], extras[i + 1], extras[i + 2]) else fallback
                return FallPlaces(at(0, DEFAULT.indicator), at(3, DEFAULT.coworker), at(6, DEFAULT.workerB))
            }
        }
    }

    /** The world's point ([x], [y], [z]) in [frame]: so far ahead of the frame's someone, to their right, up from their floor. */
    fun local(frame: SceneFrame, x: Double, y: Double, z: Double): Local {
        val r = Math.toRadians(frame.yaw)
        val fx = -sin(r)
        val fz = cos(r)
        val dx = x - frame.x
        val dz = z - frame.z
        // The inverse of SceneFrame.at: forward along (fx, fz), right along (-fz, fx).
        return Local(dx * fx + dz * fz, -dx * fz + dz * fx, y - frame.y)
    }

    // --- the fall's camera -------------------------------------------------------------------------------------------

    /** Where the eyes look in the fall, as (seconds the turn or the hold lasts to, from, to): eased turns and holds, back to back. */
    private fun beats(p: FallPlaces): List<Triple<Double, Local, Local>> {
        val ahead = Local(AHEAD, 0.0, EYE)
        val ind = p.indicator
        val ceiling = Local(0.6, 0.0, CEILING)
        return listOf(
            Triple(2.0, ahead, ahead),
            Triple(3.0, ahead, ind),             // up to the indicator
            Triple(7.0, ind, ind),               // B4, B3, B2
            Triple(8.0, ind, ahead),
            Triple(8.6, ahead, ahead),           // the jolt
            Triple(9.4, ahead, p.coworker),      // a glance at the coworker...
            Triple(10.0, p.coworker, p.coworker),
            Triple(10.6, p.coworker, p.workerB), // ...and at worker B
            Triple(11.2, p.workerB, p.workerB),
            Triple(12.4, p.workerB, ceiling),    // up at the ceiling, as the rope creaks
            Triple(CREAK_END, ceiling, ceiling),
            Triple(CREAK_END + 0.5, ceiling, ind), // the snap: down to the indicator
        )
    }

    /** The fall's cinematic: first person in the cab, the eyes guided (see the class). Lasts exactly [fallTicks]. */
    fun fall(places: FallPlaces = FallPlaces.DEFAULT): Timeline {
        val eyes = Local(0.0, 0.0, EYE)
        val end = FLY_TICKS + shotsTicks(fallTicks)
        val shots = ArrayList<Shot>()
        var at = FLY_TICKS
        for ((until, from, to) in beats(places)) {
            val stop = ticks(until).coerceAtMost(end)
            if (stop > at) shots += Shot(stop - at, eyes, eyes, Look.At(from), Look.At(to))
            at = maxOf(at, stop)
        }
        // The rest, to the impact and through the black: on the indicator.
        if (end > at) shots += Shot(end - at, eyes, eyes, Look.At(places.indicator))
        return Timeline(
            Cutscene(shots, FLY_TICKS, FLY_TICKS),
            emptyList(), VOICES.map { (key, from, to) -> Subtitle(key, ticks(from), ticks(to)) },
            cutAt = impactTick,
        )
    }

    /**
     * How hard the camera shakes at the fall's tick [n] (0 to 1): the ascent's faint hum, the jolt of the stop, a shiver at each
     * strand giving way, the snap, then the fall shaking harder and harder to the impact; nothing in the black.
     */
    fun shake(n: Double): Double {
        val s = n / 20.0
        return when {
            s < 0.0 -> 0.0
            s < ASCENT_END -> 0.0   // the ascent is calm: nothing moves until the jolt
            s < STOP_END -> 0.03 + 0.7 * exp(-(s - ASCENT_END) / 0.35)
            s < CREAK_END -> 0.02 + STRANDS.sumOf { at -> if (s >= at) 0.25 * exp(-(s - at) / 0.25) else 0.0 }
            s < FALL_END -> (0.45 + 0.5 * (s - CREAK_END) / (FALL_END - CREAK_END) + 0.5 * exp(-(s - CREAK_END) / 0.3)).coerceAtMost(1.0)
            else -> 0.0
        }
    }

    /** When a strand of the rope gives way during the creaking (seconds; the creak's sound has its tocks there). */
    private val STRANDS = listOf(STOP_END + 2.1, STOP_END + 3.3)

    // --- the cab -----------------------------------------------------------------------------------------------------

    /** The floor indicator's labels, by the index the block shows ([indicatorAt]); 0 is dark. */
    val LABELS = listOf("", "B4", "B3", "B2", "B1", "B9", "B17", "B26", "B40", "B63", "--")

    /** The index of [text] in [LABELS]. */
    fun label(text: String): Int = LABELS.indexOf(text).also { require(it >= 0) { text } }

    /** The indicator at the fall's [tick]: going up B4, B3, B2 (it stops before B1), then down past B4 into floors that do not exist. */
    fun indicatorAt(tick: Int): Int {
        val s = tick / 20.0
        return label(
            when {
                s < 3.5 -> "B4"
                s < 6.0 -> "B3"
                s < CREAK_END + 0.8 -> "B2"
                s < CREAK_END + 1.5 -> "B3"
                s < CREAK_END + 2.2 -> "B4"
                s < CREAK_END + 2.8 -> "B9"
                s < CREAK_END + 3.3 -> "B17"
                s < CREAK_END + 3.8 -> "B26"
                s < CREAK_END + 4.2 -> "B40"
                s < CREAK_END + 4.6 -> "B63"
                else -> "--"
            },
        )
    }

    /** The cab's lamps: lit for the ascent, flickering from the stop on. */
    enum class Lights { ON, FLICKER }

    fun lightsAt(tick: Int): Lights = if (tick < ticks(ASCENT_END)) Lights.ON else Lights.FLICKER

    /** Sparks past the gate at the fall's [tick] (the server throws a burst on such a tick): in the fall, every few ticks. */
    fun sparksAt(tick: Int): Boolean = tick >= ticks(CREAK_END) && tick < impactTick && tick % 3 == 0

    /** What the two companions do (the server sets their pose and their eyes). */
    enum class Companions {
        /** The ascent: still, facing the gate. */
        CALM,

        /** From the jolt: they look at the player and tremble. */
        AT_PLAYER,

        /** The creaking: they look up and tremble. */
        UP,

        /** From the snap: they cower, crouched, arms over their heads, trembling. */
        DOWN,
    }

    fun companionsAt(tick: Int): Companions {
        val s = tick / 20.0
        return when {
            s < ASCENT_END -> Companions.CALM
            s < STOP_END -> Companions.AT_PLAYER
            s < CREAK_END -> Companions.UP
            else -> Companions.DOWN
        }
    }

    // --- the wake ----------------------------------------------------------------------------------------------------

    /** The wake-up's cinematic (see the class). Lasts exactly [wakeTicks]. */
    fun wake(): Timeline {
        val lying = Local(0.0, 0.0, FLOOR_EYE)
        val sitting = Local(0.25, 0.0, SITTING_EYE)
        val standing = Local(0.0, 0.0, EYE)
        val ceiling = Look.At(Local(0.4, 0.0, CEILING))
        val aside = Look.At(Local(1.2, 2.5, FLOOR_EYE + 0.1))
        val down = Look.At(Local(AHEAD, 0.0, 0.4))
        val ahead = Look.At(Local(AHEAD, 0.0, EYE))
        // Keys: (second, where the eyes are, where they look); each shot moves from one key to the next.
        val keys = listOf(
            FLY_TICKS / 20.0 to (lying to ceiling),
            WAKE_TURN_AT to (lying to ceiling),
            WAKE_TURNED_AT to (lying to aside),
            WAKE_SIT_AT to (lying to aside),
            WAKE_SAT_AT to (sitting to down),
            WAKE_STAND_AT to (sitting to down),
            WAKE_STOOD_AT to (standing to ahead),
        )
        val total = shotsTicks(wakeTicks)
        val shots = mutableListOf<Shot>()
        var used = 0
        for ((a, b) in keys.zipWithNext()) {
            val length = (ticks(b.first) - ticks(a.first)).coerceAtMost(total - used)
            if (length <= 0) break
            shots += Shot(length, a.second.first, b.second.first, a.second.second, b.second.second)
            used += length
        }
        if (total > used) shots += Shot(total - used, standing, standing, ahead)
        return Timeline(
            Cutscene(shots, FLY_TICKS, FLY_TICKS),
            emptyList(), emptyList(),
            blackTicks = ticks(WAKE_BLACK_SECONDS),
            title = TitleCue(TITLE_KEY, ticks(TITLE_AT), ticks(TITLE_TYPE), ticks(TITLE_HOLD), ticks(TITLE_FADE)),
            veil = WAKE_BLINKS.map { (s, black) -> ticks(s) to black },
        )
    }

    /** The shots' ticks of a scene of [total] ticks: what the flights and the bands leave. */
    private fun shotsTicks(total: Int): Int = (total - 2 * FLY_TICKS - Cutscene.BANDS_TICKS).coerceAtLeast(1)
}
