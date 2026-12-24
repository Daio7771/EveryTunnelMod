package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.common.core.cutscene.Cutscene
import daio7771.everytunnel.common.core.cutscene.Local
import daio7771.everytunnel.common.core.cutscene.Look
import daio7771.everytunnel.common.core.cutscene.Shot
import daio7771.everytunnel.common.core.cutscene.Subtitle
import daio7771.everytunnel.common.core.cutscene.Timeline

/**
 * Pale Man 14's two cinematics (skippable, every number a placeholder). **The entrance**: guard 14 walks in from the far end of the studio while Rowan speaks from the window;
 * during Rowan's second line he writhes, and with its last word he grows into Pale Man 14, who roars. **The end**: his death, whole and from one still camera (the shot
 * throws him forward, the gem on his back cracks and bursts, his knees go, he falls), then up to Rowan for the last lines, and black. Lines 3 to 6 are said during the fight
 * (`platform.Ch2L4Boss`). No camera comes nearer than [Ch2L4Camera.NEAREST]. Places are given in the player's frame. Unit tested.
 */
object Ch2L4BossScripts {

    /** The lang key of Rowan's line [n] (1 to 9); its voice is `voice.ch2l4.rowan_<n>`. */
    fun line(n: Int) = "every_tunnel.ch2.l4.boss.rowan_$n"

    /** How long each of the nine voices lasts (ticks), from the files. */
    val LINE_TICKS = listOf(106, 119, 81, 111, 87, 101, 106, 125, 169)

    private const val GAP = 8

    /** The black both open out of: who is in them is put in place under it. */
    private const val BLACK = 3
    private const val FADE = 6

    // --- the entrance ----------------------------------------------------------------------------------

    /** The guard walks in and stops; the camera then goes to Rowan, and comes back for the second line. */
    const val WALK_SHOT = 64
    const val LINE_1_TICK = 20
    val LINE_2_TICK = LINE_1_TICK + LINE_TICKS[0] + GAP
    private val BACK_TICK = LINE_2_TICK - 4

    /** He clutches himself, folds over, and is Pale Man 14's size [GROW_TICKS] after [GROW_TICK] (`grow`, 2.8 s). */
    val WRITHE_TICK = BACK_TICK
    val FOLD_TICK = LINE_2_TICK + 55
    val GROW_TICK = LINE_2_TICK + LINE_TICKS[1] + 4
    const val GROW_TICKS = 56
    val ROAR_TICK = GROW_TICK + GROW_TICKS + 2
    private const val ROAR_SHOT = 46
    val INTRO_TOTAL = ROAR_TICK + ROAR_SHOT + Cutscene.BANDS_TICKS

    // --- the end --------------------------------------------------------------------------------------

    /** The moments of `death` (5 s), in ticks: the gem cracks, bursts, his knees land, his body lands. */
    const val CRACK_TICK = 24
    const val SHATTER_TICK = 40
    const val KNEES_TICK = 59
    const val LAND_TICK = 84
    private const val DEATH_TICKS = 100

    const val LINE_7_TICK = DEATH_TICKS + 4
    val LINE_8_TICK = LINE_7_TICK + LINE_TICKS[6] + GAP
    val LINE_9_TICK = LINE_8_TICK + LINE_TICKS[7] + GAP

    /** The screen goes to black over the last of it. */
    private const val BLACK_TICKS = 24
    private val END_SHOTS = LINE_9_TICK + LINE_TICKS[8] + BLACK_TICKS
    val END_TOTAL = END_SHOTS + Cutscene.BANDS_TICKS

    /** How high over the floor the camera looks at him: the middle of him standing. */
    const val AIM_HEIGHT = 1.7

    private fun subtitle(n: Int, at: Int) = Subtitle(line(n), at, at + LINE_TICKS[n - 1])

    private fun Local.up(height: Double) = Local(forward, right, up + height)

    private fun between(a: Local, b: Local, t: Double) =
        Local(a.forward + (b.forward - a.forward) * t, a.right + (b.right - a.right) * t, a.up + (b.up - a.up) * t)

    /** [rowan] is Rowan's feet, [boss] where he stops, [front] the point out in the studio that looks straight at Rowan's window, [camera] the one that has him whole. */
    fun intro(rowan: Local, boss: Local, front: Local, camera: Local): Timeline {
        val window = rowan.up(1.4)
        val him = Look.At(boss.up(AIM_HEIGHT))
        val shots = listOf(
            Shot(WALK_SHOT, camera, camera, him),
            Shot(BACK_TICK - WALK_SHOT, front, between(front, window, 0.15), Look.At(window)),
            Shot(ROAR_TICK + ROAR_SHOT - BACK_TICK, camera, camera, him),
        )
        return Timeline(Cutscene(shots, 0, 0), emptyList(), listOf(subtitle(1, LINE_1_TICK), subtitle(2, LINE_2_TICK)), blackTicks = BLACK, fadeTicks = FADE)
    }

    /** [aim] is what the death's [camera] looks at (the middle of the room his fall takes). */
    fun end(rowan: Local, aim: Local, front: Local, camera: Local): Timeline {
        val window = rowan.up(1.4)
        val shots = listOf(
            Shot(LINE_8_TICK - 4, camera, camera, Look.At(aim)),
            Shot(END_SHOTS - LINE_8_TICK + 4, front, between(front, window, 0.2), Look.At(window)),
        )
        val subtitles = listOf(subtitle(7, LINE_7_TICK), subtitle(8, LINE_8_TICK), subtitle(9, LINE_9_TICK))
        return Timeline(Cutscene(shots, 0, 0), emptyList(), subtitles, blackTicks = BLACK, fadeTicks = FADE, veil = listOf(END_SHOTS - BLACK_TICKS to 0.0, END_SHOTS to 1.0))
    }

    /** The camera's shake: the roar; and his gem bursting and his body landing. */
    fun introShake(n: Double): Double = Ch2L4FallScript.burst(n, ROAR_TICK + 6, 0.5)

    fun endShake(n: Double): Double = Ch2L4FallScript.burst(n, SHATTER_TICK, 0.35) + Ch2L4FallScript.burst(n, LAND_TICK, 0.5)
}
