package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.common.util.JsonFields
import kotlin.math.roundToInt

/**
 * The rules of Rowan's house (Chapter 2 Level 4, Phase 5): the traps' numbers, from `level.json`'s `house`, and the two that keep state.
 * Plain Kotlin, unit tested; `level4.platform.Ch2L4House` feeds them the player once a tick and applies what they answer.
 *
 * - [StopGo] (dining room): the portraits' eyes are shut (move), half open (the warning) and open (freeze), over and over.
 * - [radioPitches] (bedroom): four radios play at once and one is far higher than the rest ([HIGHER] times the next, at least).
 * - The kitchen's gas is a plain countdown ([gasSeconds]); the living room's floor needs no number (it gives way at a touch).
 *
 * Every number is a placeholder to tune in play.
 */
data class Ch2L4HouseRules(
    /** Seconds in the gas before choking: time to find the handwheel, close the valve and start the fan. */
    val gasSeconds: Double = 45.0,
    /** How long the portraits' eyes stay shut, at least and at most. */
    val eyesShutMin: Double = 2.5,
    val eyesShutMax: Double = 4.5,
    /** How long they are half open before they open: the warning. */
    val eyesWarnSeconds: Double = 0.8,
    val eyesOpenSeconds: Double = 2.5,
    /** How long after the eyes open a movement is still forgiven. */
    val eyesGraceSeconds: Double = 0.4,
    /** The pitch of the radio to find, and the range the other three are spread over (Minecraft's pitch: 1 is as recorded). */
    val radioHighPitch: Double = 1.8,
    val radioLowPitch: Double = 0.5,
    val radioNextPitch: Double = 0.85,
) {
    companion object {
        val DEFAULT = Ch2L4HouseRules()

        /** `house` of `level.json`; every key optional. Problems go to [f]'s list. */
        fun parse(f: JsonFields): Ch2L4HouseRules {
            if (!f.has("house")) return DEFAULT
            val h = f.child("house")
            val d = DEFAULT
            val shutMin = h.double("eyes_shut_min", d.eyesShutMin, min = 0.5, max = 60.0)
            val low = h.double("radio_low_pitch", d.radioLowPitch, min = 0.5, max = 1.5)
            val next = h.double("radio_next_pitch", d.radioNextPitch, min = 0.5, max = 2.0 / HIGHER).coerceAtLeast(low)
            val rules = Ch2L4HouseRules(
                gasSeconds = h.double("gas_seconds", d.gasSeconds, min = 5.0, max = 600.0),
                eyesShutMin = shutMin,
                eyesShutMax = h.double("eyes_shut_max", d.eyesShutMax, min = 0.5, max = 60.0).coerceAtLeast(shutMin),
                eyesWarnSeconds = h.double("eyes_warn_seconds", d.eyesWarnSeconds, min = 0.2, max = 10.0),
                eyesOpenSeconds = h.double("eyes_open_seconds", d.eyesOpenSeconds, min = 0.5, max = 30.0),
                eyesGraceSeconds = h.double("eyes_grace_seconds", d.eyesGraceSeconds, min = 0.0, max = 5.0),
                radioHighPitch = h.double("radio_high_pitch", d.radioHighPitch, min = 0.6, max = 2.0).coerceAtLeast(next * HIGHER),
                radioLowPitch = low,
                radioNextPitch = next,
            )
            h.reportUnknownKeys()
            return rules
        }

        const val RADIOS = 4

        /** The right radio's note is at least this many times as high as the next one's (1.5 is a musical fifth; the game's pitch stops at 2). */
        const val HIGHER = 1.5
    }

    /** The pitch of each of the [RADIOS] radios, radio [winner] (0-based) the highest, the others spread below it in a shuffled order. */
    fun radioPitches(winner: Int, shuffle: (List<Double>) -> List<Double>): List<Double> {
        val others = shuffle(List(RADIOS - 1) { radioLowPitch + (radioNextPitch - radioLowPitch) * it / (RADIOS - 2) })
        val at = winner.coerceIn(0, RADIOS - 1)
        return others.subList(0, at) + radioHighPitch + others.subList(at, others.size)
    }
}

/** The rooms of the house, in the order of the way; [zone] is the room's zone in `anchors.json`. */
enum class Ch2L4Room(val zone: String) {
    HALL("zone_house_hall"),
    KITCHEN("zone_house_kitchen"),
    DINING("zone_house_dining"),
    LIVING("zone_house_salon"),
    BEDROOM("zone_house_bedroom"),

    /** Out of the house, in the survivors' corridor. */
    OUT("zone_survivors"),
    ;

    /** What the counter [Ch2L4Tasks.HOUSE_ROOM] keeps for it (0: not in the house yet). */
    val number: Int get() = ordinal + 1
}

/**
 * The dining room's trap: the portraits' eyes are [Eyes.SHUT] (move), [Eyes.HALF] (the warning) and [Eyes.OPEN] (freeze), over and
 * over; moving while they are open is caught. It starts with them shut, a little longer the first time.
 */
class StopGo(private val rules: Ch2L4HouseRules, private val random: () -> Double) {
    /** The order is what the portrait block's `eyes` property counts. */
    enum class Eyes { SHUT, HALF, OPEN }

    enum class Event { NONE, SHUT, HALF, OPEN, CAUGHT }

    var eyes = Eyes.SHUT
        private set

    private var left = 0
    private var openFor = 0
    private var started = false

    private fun ticks(seconds: Double) = (seconds * 20.0).roundToInt().coerceAtLeast(1)

    private fun shut(): Int = ticks(rules.eyesShutMin + (rules.eyesShutMax - rules.eyesShutMin) * random())

    /** One tick; [moved]: the player has moved since the last one. */
    fun tick(moved: Boolean): Event {
        if (!started) {
            started = true
            left = ticks(rules.eyesShutMax)
            return Event.SHUT
        }
        if (eyes == Eyes.OPEN) {
            openFor++
            if (moved && openFor > ticks(rules.eyesGraceSeconds)) return Event.CAUGHT
        }
        if (--left > 0) return Event.NONE
        return when (eyes) {
            Eyes.SHUT -> {
                eyes = Eyes.HALF
                left = ticks(rules.eyesWarnSeconds)
                Event.HALF
            }
            Eyes.HALF -> {
                eyes = Eyes.OPEN
                left = ticks(rules.eyesOpenSeconds)
                openFor = 0
                Event.OPEN
            }
            Eyes.OPEN -> {
                eyes = Eyes.SHUT
                left = shut()
                Event.SHUT
            }
        }
    }
}
