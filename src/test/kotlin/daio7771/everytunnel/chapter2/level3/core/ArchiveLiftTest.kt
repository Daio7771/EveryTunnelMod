package daio7771.everytunnel.chapter2.level3.core

import daio7771.everytunnel.chapter2.core.MapPlan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The lift at the end of the last corridor (F8d): its door's gates and anchors as the jar's map has them, how they open and shut, and the ending's timeline. */
class ArchiveLiftTest {

    private val data = Ch2L3Data.parse(emptyMap(), Ch2L3Files.readAllBundled())
    private val plan = MapPlan.load(Ch2L3Files.PLAN)

    @Test
    fun `the map has the door's three gates, shut as built, across the corridor's last column`() {
        for (id in ArchiveLift.GATES) {
            val gate = assertNotNull(plan.gate(id), "the plan has no gate $id")
            assertEquals("shut", gate.built, "$id is not shut as built")
            assertTrue(gate.states.containsKey("open") && gate.states.containsKey("shut"), "$id lacks a state")
        }
        val cells = ArchiveLift.GATES.flatMap { assertNotNull(plan.gate(it)).cells }
        assertEquals(25, cells.size, "the door is five cells wide and five high")
        assertEquals(1, cells.map { it.x }.distinct().size, "the door is in one column")
        assertEquals(25, cells.distinct().size, "no cell is in two gates")
    }

    @Test
    fun `the door's and the cab's anchors are there, the cab past the door`() {
        val door = assertNotNull(data.anchors.point(ArchiveLift.DOOR_ANCHOR)).position
        val cab = assertNotNull(data.anchors.point(ArchiveLift.CAB_ANCHOR)).position
        val chaseEnd = assertNotNull(data.anchors.point(assertNotNull(data.level.chase).endAnchor)).position
        assertTrue(chaseEnd.x < door.x + 1.0 && door.x < cab.x, "the order is the corridor's end, the door, the cab")
        assertTrue(cab.x - door.x > ArchiveLift.CAB_RADIUS, "the cab's middle is too close to the door")
        assertTrue(ArchiveLift.shouldOpen(cab.x - door.x), "the door is shut for someone standing in the cab")
    }

    @Test
    fun `the door opens from the middle and shuts from the edges, one gate after another`() {
        assertEquals(emptyList(), ArchiveLift.openGates(-1))
        assertEquals(listOf("lift_door_mid"), ArchiveLift.openGates(0))
        assertEquals(listOf("lift_door_mid", "lift_door_mid2"), ArchiveLift.openGates(ArchiveLift.STEP_TICKS))
        assertEquals(ArchiveLift.GATES, ArchiveLift.openGates(ArchiveLift.DOOR_TICKS))
        assertEquals(ArchiveLift.GATES, ArchiveLift.stillOpen(-1))
        assertEquals(listOf("lift_door_mid", "lift_door_mid2"), ArchiveLift.stillOpen(0))
        assertEquals(emptyList(), ArchiveLift.stillOpen(ArchiveLift.DOOR_TICKS))
    }

    @Test
    fun `a player is near the door within its distance and in the cab within the radius`() {
        assertTrue(ArchiveLift.shouldOpen(ArchiveLift.OPEN_DISTANCE))
        assertFalse(ArchiveLift.shouldOpen(ArchiveLift.OPEN_DISTANCE + 0.1))
        assertTrue(ArchiveLift.inCab(252.5, 68.5, 252.5, 68.5))
        assertTrue(ArchiveLift.inCab(250.6, 68.5, 252.5, 68.5))
        assertFalse(ArchiveLift.inCab(248.5, 68.5, 252.5, 68.5), "standing before the door is not being in the cab")
    }

    @Test
    fun `the ending runs in order, the door shut before the blow, the blow before the white, the hand-over once the white is whole`() {
        val order = (0..ArchiveLift.HAND_OVER_AT + 5).mapNotNull { t -> ArchiveLift.eventAt(t)?.let { t to it } }
        assertEquals(listOf(ArchiveLift.Event.SHUT, ArchiveLift.Event.BOOM, ArchiveLift.Event.WHITE, ArchiveLift.Event.HAND_OVER), order.map { it.second })
        assertTrue(ArchiveLift.SHUT_AT + ArchiveLift.DOOR_TICKS < ArchiveLift.BOOM_AT, "the blow comes before the door is shut")
        assertTrue(ArchiveLift.HAND_OVER_AT >= ArchiveLift.WHITE_AT + (ArchiveLift.WHITE_SECONDS * 20).toInt(), "the hand-over comes before the white is whole")
    }

    @Test
    fun `the hand-over takes the player to the Past hall's arrival, which is there`() {
        assertEquals(ArchivePast.ARRIVAL_ANCHOR, ArchiveLift.HAND_OVER_ANCHOR)
        assertNotNull(data.anchors.point(ArchiveLift.HAND_OVER_ANCHOR))
        assertTrue(ArchiveLift.ARRIVAL_FADE_SECONDS > 0f)
    }

    // ---- the cab's floor indicator and tremor (the ideas round)

    @Test
    fun `the floor indicator says the cab's floor until the door is shut, counts down through zero while the wall comes and says ?? from the blow`() {
        assertEquals("3", ArchiveLift.floorAt(0))
        assertEquals("3", ArchiveLift.floorAt(ArchiveLift.SHUT_AT))
        assertEquals("3", ArchiveLift.floorAt(ArchiveLift.SHUT_AT + 1))
        assertEquals("2", ArchiveLift.floorAt(ArchiveLift.SHUT_AT + ArchiveLift.FLOOR_STEP_TICKS))
        val floors = (ArchiveLift.SHUT_AT + 1 until ArchiveLift.BOOM_AT).map { ArchiveLift.floorAt(it).toInt() }
        assertTrue(floors.zipWithNext().all { (a, b) -> b <= a }, "the floors do not count down: $floors")
        assertTrue(floors.last() < 0, "the count never goes under the ground floor: ${floors.last()}")
        assertEquals("??", ArchiveLift.floorAt(ArchiveLift.BOOM_AT))
        assertEquals("??", ArchiveLift.floorAt(ArchiveLift.HAND_OVER_AT))
        assertTrue(ArchiveLift.TREMOR_STRENGTH in 0.05f..0.9f, "the tremor must be gentler than the blow's full shake")
    }

    @Test
    fun `the floor indicator is a wall text block of the plan at its anchor, on the cab's back wall`() {
        val at = assertNotNull(data.anchors.point(ArchiveLift.INDICATOR_ANCHOR)).position
        val cab = assertNotNull(data.anchors.point(ArchiveLift.CAB_ANCHOR)).position
        assertTrue(at.x > cab.x && kotlin.math.abs(at.z - cab.z) <= 1.0, "the indicator is not at the cab's back")
        val x = Math.floor(at.x).toInt() - plan.origin.x
        val y = Math.floor(at.y).toInt() - plan.origin.y
        val z = Math.floor(at.z).toInt() - plan.origin.z
        val block = plan.fills.last { x in it.from.x..it.to.x && y in it.from.y..it.to.y && z in it.from.z..it.to.z }.block
        assertTrue(block.startsWith("every_tunnel:wall_text["), "the plan has $block where the indicator should be")
    }
}
