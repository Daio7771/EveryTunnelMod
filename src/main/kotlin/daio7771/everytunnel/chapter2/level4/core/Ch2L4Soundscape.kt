package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.common.core.level.Ambience
import daio7771.everytunnel.common.core.level.RandomSound

/**
 * What Level 4 sounds like where the player is and at what they are doing (the plan's Phase 9), in plain Kotlin:
 *
 * - **The ambience** follows the zone: the dock's wind with steel struck far off, the offices' tubes and clock, the dead air and creaks of Rowan's house (and, fainter,
 *   of the bunker round it), the breathing of the survivors' rows and the studio's drone. The conservation chamber has its own hum (`client.Ch2L4ChamberAmbience`), so it
 *   gets silence here.
 * - **The music** only at three moments: Pale Man 14's fight (another once he is enraged), the run to the control cabin and the portraits' trap. Everywhere else, none.
 *
 * The sounds are made by `tools/sounds/chapter2/ch2_l4_audio.py`.
 */
object Ch2L4Soundscape {

    private const val MOD = "every_tunnel:"

    /** A piece of music and how loud it plays. */
    enum class Music(val id: String, val volume: Double) {
        RUN("${MOD}music.ch2l4.run", 0.75),
        BOSS("${MOD}music.ch2l4.boss", 0.75),
        BOSS_RAGE("${MOD}music.ch2l4.boss_rage", 0.85),
        PORTRAITS("${MOD}music.ch2l4.portraits", 0.6),
    }

    /** What the music depends on. */
    data class Situation(
        val zones: Set<String>,
        val running: Boolean = false,
        val bossFighting: Boolean = false,
        val bossEnraged: Boolean = false,
        val portraits: Boolean = false,
    )

    fun music(s: Situation): Music? = when {
        s.bossFighting -> if (s.bossEnraged) Music.BOSS_RAGE else Music.BOSS
        s.running -> Music.RUN
        s.portraits -> Music.PORTRAITS
        else -> null
    }

    private fun creak(min: Double, max: Double, volume: Double) = RandomSound("${MOD}event.ch2l4.house_creak", min, max, 3.0, 8.0, volume)

    private fun loop(name: String, volume: Double, vararg sounds: RandomSound) = Ambience("${MOD}ambient.ch2l4.$name", volume, sounds.toList())

    private val DOCK = loop("dock", 0.8, RandomSound("${MOD}event.ch2l4.far_metal", 7.0, 18.0, 10.0, 18.0, 0.8))
    private val OFFICES = loop("offices", 0.7)
    private val HOUSE = loop("house", 0.6, creak(5.0, 14.0, 0.9))
    private val BUNKER = loop("house", 0.45, creak(10.0, 25.0, 0.5))
    private val SURVIVORS = loop("survivors", 0.9)
    private val STUDIO = loop("studio", 0.8)

    private const val HOUSE_ZONES = "zone_house_"

    /** Zones that overlap are read in this order: the first the player is in gives the ambience. */
    private val BY_ZONE: List<Pair<(String) -> Boolean, Ambience>> = listOf(
        exactly("zone_chamber") to Ambience.NONE,
        exactly("zone_survivors") to SURVIVORS,
        exactly("zone_studio") to STUDIO,
        { zone: String -> zone.startsWith(HOUSE_ZONES) } to HOUSE,
        exactly("zone_manager") to OFFICES,
        exactly("zone_offices") to OFFICES,
        exactly("zone_bunker") to BUNKER,
        exactly("zone_dock") to DOCK,
        exactly("zone_warehouse") to DOCK,
    )

    private fun exactly(id: String): (String) -> Boolean = { it == id }

    /** The ambience of a player in [zones], or null if none of them says (between two zones the last one goes on). */
    fun ambience(zones: Set<String>): Ambience? = BY_ZONE.firstOrNull { (matches, _) -> zones.any(matches) }?.second

    /** Every ambience there is (for the tests: what they name must exist). */
    fun ambiences(): List<Ambience> = BY_ZONE.map { it.second }.distinct()
}
