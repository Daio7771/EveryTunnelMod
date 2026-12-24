package daio7771.everytunnel.chapter2.level3.core

import daio7771.everytunnel.chapter2.level2.core.Ch2L2Creature
import daio7771.everytunnel.chapter2.level2.core.VibrationCreatureBrain.Kind
import daio7771.everytunnel.common.systems.NoiseSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ArchivePaleManTest {

    @Test
    fun `without a book he hears what Level 2's creature does`() {
        assertEquals(Kind.SOFT, ArchivePaleMan.heard(NoiseSource.SNEAK, carrying = false))
        assertEquals(Kind.NORMAL, ArchivePaleMan.heard(NoiseSource.WALK, carrying = false))
        assertEquals(Kind.NORMAL, ArchivePaleMan.heard(NoiseSource.INTERACT, carrying = false))
        for (loud in listOf(NoiseSource.SPRINT, NoiseSource.JUMP, NoiseSource.LAND)) {
            assertEquals(Kind.LOUD, ArchivePaleMan.heard(loud, carrying = false), "$loud")
        }
    }

    @Test
    fun `a book in the hands makes everything one step louder`() {
        assertEquals(Kind.NORMAL, ArchivePaleMan.heard(NoiseSource.SNEAK, carrying = true))
        assertEquals(Kind.LOUD, ArchivePaleMan.heard(NoiseSource.WALK, carrying = true))
        assertEquals(Kind.LOUD, ArchivePaleMan.heard(NoiseSource.JUMP, carrying = true))
    }

    @Test
    fun `breathing, sips and equipment are not heard`() {
        for (quiet in listOf(NoiseSource.BREATHING, NoiseSource.DRINK, NoiseSource.EQUIPMENT)) {
            assertNull(ArchivePaleMan.heard(quiet, carrying = false), "$quiet")
            assertNull(ArchivePaleMan.heard(quiet, carrying = true), "$quiet")
        }
    }

    @Test
    fun `the blow on the desk is the loudest thing`() {
        assertEquals(Kind.LOUD, ArchivePaleMan.DESK_BLOW)
    }

    @Test
    fun `his numbers are a little faster than Level 2's and stay in the library`() {
        val level2 = Ch2L2Creature.DEFAULT
        val pale = ArchivePaleMan.CONFIG
        assertEquals(ArchiveLibrary.PALE_HOME_ANCHOR, pale.home)
        assertEquals(listOf(ArchiveLibrary.ZONE), pale.floorZones)
        assertTrue(pale.chargeSpeed > level2.chargeSpeed && pale.chargeSpeedLoud > level2.chargeSpeedLoud)
        assertTrue(pale.orientSeconds < level2.orientSeconds && pale.windupSeconds < level2.windupSeconds)
        // Still escapable: the loud charge stays under a sprint (about 5.6 blocks a second) plus a margin, and the blow still has a windup.
        assertTrue(pale.chargeSpeedLoud <= 5.8)
        assertTrue(pale.windupSeconds >= 0.5)
    }
}
