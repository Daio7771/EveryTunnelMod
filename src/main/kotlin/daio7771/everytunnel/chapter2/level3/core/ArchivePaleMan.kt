package daio7771.everytunnel.chapter2.level3.core

import daio7771.everytunnel.chapter2.level2.core.Ch2L2Creature
import daio7771.everytunnel.chapter2.level2.core.VibrationCreatureBrain.Kind
import daio7771.everytunnel.common.systems.NoiseSource

/**
 * The Stone Maw of the library of the fourth dimension (F12B-3): the corrupted scientist, which is Level 2's vibration creature (same body, same
 * brain, [daio7771.everytunnel.chapter2.level2.core.VibrationCreatureBrain]) with its own numbers and its own ears.
 *
 * - **What it hears** ([heard]): what the player does inside the library, as in Level 2 (sneaking is soft, walking and touching normal, running,
 *   jumping and landing loud), one step louder while the player carries a book (so a book in the hand makes even sneaking audible and walking
 *   loud). Breathing, sips and equipment are not heard.
 * - **The blow on the desk** ([DESK_BLOW]): handing a book in is the loudest thing there is, it draws him to the desk whatever the player does after.
 * - **Its numbers** ([CONFIG]): Level 2's, a little faster and a little quicker to turn and to strike. All placeholders, to tune in game.
 *
 * Plain Kotlin; `platform.Ch2L3PaleMan` runs it.
 */
object ArchivePaleMan {

    /** How hard handing a book in shakes the library. */
    val DESK_BLOW = Kind.LOUD

    /** What Level 2's creature feels, by what the player did; null: not heard at all. */
    private val BASE = mapOf(
        NoiseSource.SNEAK to Kind.SOFT,
        NoiseSource.WALK to Kind.NORMAL,
        NoiseSource.INTERACT to Kind.NORMAL,
        NoiseSource.SPRINT to Kind.LOUD,
        NoiseSource.JUMP to Kind.LOUD,
        NoiseSource.LAND to Kind.LOUD,
    )

    /** How hard [source] shakes the library for the Stone Maw, with a book in the hands ([carrying]) or not; null if it is not heard. */
    fun heard(source: NoiseSource, carrying: Boolean): Kind? {
        val base = BASE[source] ?: return null
        if (!carrying) return base
        return when (base) {
            Kind.SOFT -> Kind.NORMAL
            else -> Kind.LOUD
        }
    }

    /** Its numbers. Placeholders: a little faster than Level 2's (charge 4.6 / 5.2 blocks a second, windup 0.9 s). */
    val CONFIG: Ch2L2Creature = Ch2L2Creature.DEFAULT.copy(
        home = ArchiveLibrary.PALE_HOME_ANCHOR,
        floorZones = listOf(ArchiveLibrary.ZONE),
        orientSeconds = 0.8,
        windupSeconds = 0.8,
        recoverSeconds = 1.2,
        stalkSpeed = 1.5,
        searchSpeed = 1.9,
        walkSpeed = 2.3,
        chargeSpeed = 5.0,
        chargeSpeedLoud = 5.6,
    )
}
