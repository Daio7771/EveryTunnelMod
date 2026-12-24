package daio7771.everytunnel.chapter2.level3.core

import daio7771.everytunnel.common.core.cutscene.Cutscene
import daio7771.everytunnel.common.core.cutscene.Local
import daio7771.everytunnel.common.core.cutscene.Look
import daio7771.everytunnel.common.core.cutscene.Shot
import daio7771.everytunnel.common.core.cutscene.Timeline
import kotlin.math.exp

/**
 * The Big Door's cinematic (F3), laid out in ticks: the sixth object is placed and the camera leaves the player's eyes for the door of the
 * Pillars room, a ~10 s scene that can be skipped. Plain Kotlin: the server counts the same ticks the client draws
 * (`level3.platform.Ch2L3Pillars` plays [timeline] and, on [SEAM_AT] and [LEAVES_AT], opens the door's two gates; the client shakes the camera
 * with [shake]). Unit tested.
 *
 * It is told in the frame of the door's room-side face, looking into the room: **forward** is out into the room, **right** across it, **up** from the floor.
 *
 * - **A** ([SHOT_A]): from the aisle, a slow push in on the shut door, the eyes on its middle. Nothing moves yet.
 * - **B** ([SHOT_B]): closer and lower, drifting across: the mechanism begins ([SOUND_AT]), the door shakes, the seam between the leaves opens
 *   ([SEAM_AT]) and the leaves swing away ([LEAVES_AT]).
 * - **C** ([SHOT_C]): through the open door into the hall beyond, the camera settling.
 *
 * Every time here is a constant to tune. The door is a pair of gates (a seam and two leaves), so it opens in two steps, not one frame.
 */
object BigDoorScene {

    /** The camera's flights out of the player's head and back into it. */
    const val FLY_TICKS = 10

    /** Shot lengths, in ticks. */
    const val SHOT_A = 50
    const val SHOT_B = 70
    const val SHOT_C = 40

    /** The whole scene, bands and flights included. */
    val totalTicks: Int = FLY_TICKS + SHOT_A + SHOT_B + SHOT_C + FLY_TICKS + Cutscene.BANDS_TICKS

    /** The mechanism's sound begins, the seam opens, the leaves open (ticks from the scene's start), and the shaking dies away at [CALM_AT]. */
    const val SOUND_AT = 60
    const val SEAM_AT = 90
    const val LEAVES_AT = 125
    const val CALM_AT = 170

    /** The door's middle over its floor: where the eyes rest. */
    private const val MIDDLE = 1.5

    fun timeline(): Timeline {
        val door = Local(0.0, 0.0, MIDDLE)
        val hall = Local(-6.0, 0.0, MIDDLE)
        val shots = listOf(
            Shot(SHOT_A, Local(9.0, 0.0, 1.7), Local(7.0, 0.0, 1.65), Look.At(door)),
            Shot(SHOT_B, Local(4.6, 1.0, 1.0), Local(3.0, -0.6, 1.3), Look.At(door)),
            Shot(SHOT_C, Local(2.4, 0.0, 1.6), Local(1.6, 0.0, 1.7), Look.At(door), Look.At(hall)),
        )
        return Timeline(Cutscene(shots, FLY_TICKS, FLY_TICKS), emptyList(), emptyList())
    }

    /**
     * How hard the camera shakes at tick [n] (0 to 1): nothing while the door is shut and quiet, a low tremor as the mechanism starts, a jolt as
     * the seam gives and a heavier one as the leaves go, each dying away, and nothing from [CALM_AT].
     */
    fun shake(n: Double): Double = when {
        n < SOUND_AT || n >= CALM_AT -> 0.0
        else -> {
            val tremor = 0.08 + 0.12 * ((n - SOUND_AT) / (SEAM_AT - SOUND_AT)).coerceIn(0.0, 1.0)
            val seam = if (n >= SEAM_AT) 0.45 * exp(-(n - SEAM_AT) / 12.0) else 0.0
            val leaves = if (n >= LEAVES_AT) 0.8 * exp(-(n - LEAVES_AT) / 14.0) else 0.0
            val fade = ((CALM_AT - n) / 15.0).coerceIn(0.0, 1.0)
            (tremor + seam + leaves).coerceAtMost(1.0) * fade
        }
    }
}
