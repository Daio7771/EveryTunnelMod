package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.chapter2.level4.core.Ch2L4Soundscape.Music
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Soundscape.Situation
import daio7771.everytunnel.common.core.level.Ambience
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Ch2L4SoundscapeTest {

    private fun resource(path: String): String = assertNotNull(javaClass.getResource(path), path).readText()

    @Test
    fun `everything it names is a sound the mod declares`() {
        val declared = resource("/assets/every_tunnel/sounds.json")
        val ambient = Ch2L4Soundscape.ambiences().flatMap { a -> listOfNotNull(a.loop) + a.randomSounds.map { it.sound } }
        for (id in ambient + Music.entries.map { it.id }) {
            assertTrue("\"${id.removePrefix("every_tunnel:")}\"" in declared, "$id is not in sounds.json")
        }
    }

    @Test
    fun `every zone of the level has an ambience`() {
        val zones = Regex("\"(zone_[a-z_]+)\"").findAll(resource("/data/every_tunnel/ch2/l4/anchors.json")).map { it.groupValues[1] }.toSet()
        assertTrue(zones.size >= 10, "zones read: $zones")
        for (zone in zones) assertNotNull(Ch2L4Soundscape.ambience(setOf(zone)), zone)
    }

    @Test
    fun `the house wins over the bunker round it, and the chamber is left to its own hum`() {
        assertEquals("every_tunnel:ambient.ch2l4.house", Ch2L4Soundscape.ambience(setOf("zone_bunker", "zone_house_hall"))?.loop)
        assertEquals(Ambience.NONE, Ch2L4Soundscape.ambience(setOf("zone_bunker", "zone_chamber")))
        assertNull(Ch2L4Soundscape.ambience(emptySet()))
    }

    @Test
    fun `music only for the boss, the run and the portraits`() {
        val quiet = Situation(setOf("zone_dock"))
        assertNull(Ch2L4Soundscape.music(quiet))
        assertEquals(Music.RUN, Ch2L4Soundscape.music(quiet.copy(running = true)))
        assertEquals(Music.PORTRAITS, Ch2L4Soundscape.music(quiet.copy(portraits = true)))
        assertEquals(Music.BOSS, Ch2L4Soundscape.music(quiet.copy(bossFighting = true)))
        assertEquals(Music.BOSS_RAGE, Ch2L4Soundscape.music(quiet.copy(bossFighting = true, bossEnraged = true)))
    }
}
