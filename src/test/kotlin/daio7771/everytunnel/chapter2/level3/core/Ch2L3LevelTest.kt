package daio7771.everytunnel.chapter2.level3.core

import com.google.gson.JsonParser
import daio7771.everytunnel.chapter2.core.MapPlan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Level 3's states, `level.json`, anchors and map plan as the jar has them. */
class Ch2L3LevelTest {

    private val data = Ch2L3Data.parse(emptyMap(), Ch2L3Files.readAllBundled())
    private val level = data.level

    @Test
    fun `the states run in order and are read by name`() {
        assertEquals(Ch2L3State.AWAKE, Ch2L3State.START.next())
        assertNull(Ch2L3State.AWAKE.next())
        assertEquals(Ch2L3State.AWAKE, Ch2L3State.parse(" awake "))
        assertNull(Ch2L3State.parse("asleep"))
    }

    @Test
    fun `the jar's files read without a problem, and the first checkpoint is the reception's, standing in its zone`() {
        assertEquals(emptyList(), data.problems)
        assertTrue(level.flashlight && level.noise)
        val first = level.checkpoints.first()
        assertEquals("reception", first.id)
        assertEquals("reception_wake", first.anchor)
        val p = data.anchors.point(first.anchor)!!.position
        assertTrue(data.anchors.zone(first.zone!!)!!.box.contains(p.x, p.y, p.z))
        for (mode in level.lights.values) assertTrue(mode in Ch2L3Level.LIGHT_MODES)
    }

    @Test
    fun `a checkpoint is taken only ahead of the last one, by walking into its zone`() {
        val two = Ch2L3Level.parse(
            JsonParser.parseString(
                """{"checkpoints": [{"id": "a", "anchor": "x", "zone": "za"}, {"id": "b", "anchor": "y", "zone": "zb"}, {"id": "c", "anchor": "z"}]}""",
            ).asJsonObject,
        )
        assertEquals(emptyList(), two.problems)
        assertEquals("a", two.level.checkpointAhead(null) { it == "za" }?.id)
        assertEquals("b", two.level.checkpointAhead("a") { true }?.id)
        assertNull(two.level.checkpointAhead("b") { true })
    }

    @Test
    fun `a broken override is reported and the jar's copy used`() {
        val read = Ch2L3Data.parse(mapOf(Ch2L3Files.LEVEL to "not json"), Ch2L3Files.readAllBundled())
        assertEquals("reception", read.level.checkpoints.first().id)
        assertTrue(read.problems.any { it.startsWith("level.json (override)") })
    }

    @Test
    fun `the map plan reads, with the fill light its lamp switch turns`() {
        val plan = MapPlan.load(Ch2L3Files.PLAN)
        assertEquals(listOf(1024, 64, 1536), listOf(plan.origin.x, plan.origin.y, plan.origin.z))
        assertTrue(plan.dim.isNotEmpty())
        assertTrue(plan.dim.all { cell -> plan.fills.last { cell.x in it.from.x..it.to.x && cell.y in it.from.y..it.to.y && cell.z in it.from.z..it.to.z }.block.startsWith("minecraft:light[") })
    }

    @Test
    fun `the objects block of the jar holds the defaults, and the rules sit inside their limits`() {
        assertEquals(Ch2L3ObjectRules.DEFAULT, level.objects)
        val o = level.objects
        assertTrue(o.pickupReach in 1.0..6.0)
        assertTrue(o.lootNoiseRadius in 1.0..64.0)
        assertTrue(o.lootCooldownTicks in 0..200)
        assertTrue(o.lootThrowSpeed in 0.1..3.0)
        assertTrue(o.lootGravity in 0.0..0.2)
    }

    @Test
    fun `a missing objects block uses the defaults, a bad number is reported and replaced`() {
        val none = Ch2L3Level.parse(JsonParser.parseString("""{"checkpoints": [{"id": "a", "anchor": "x"}]}""").asJsonObject)
        assertEquals(emptyList(), none.problems)
        assertEquals(Ch2L3ObjectRules.DEFAULT, none.level.objects)

        val bad = Ch2L3Level.parse(
            JsonParser.parseString(
                """{"checkpoints": [{"id": "a", "anchor": "x"}], "objects": {"pickupReach": 99, "lootCooldownTicks": 40, "lootTypo": 1}}""",
            ).asJsonObject,
        )
        assertEquals(Ch2L3ObjectRules.DEFAULT.pickupReach, bad.level.objects.pickupReach)
        assertEquals(40, bad.level.objects.lootCooldownTicks)
        assertTrue(bad.problems.any { "pickupReach" in it })
        assertTrue(bad.problems.any { "lootTypo" in it })
    }

    @Test
    fun `every office has its own prop anchor, inside the level's cleared box`() {
        val plan = MapPlan.load(Ch2L3Files.PLAN)
        val (lo, hi) = plan.clear
        val xs = plan.worldX(lo.x)..plan.worldX(hi.x)
        val ys = plan.worldY(lo.y)..plan.worldY(hi.y)
        val zs = plan.worldZ(lo.z)..plan.worldZ(hi.z)
        val seen = HashSet<Triple<Int, Int, Int>>()
        for (office in ArchiveOffice.entries) {
            val p = data.anchors.point(office.anchor)?.position ?: error("no anchor ${office.anchor}")
            val x = Math.floor(p.x).toInt()
            val y = Math.floor(p.y).toInt()
            val z = Math.floor(p.z).toInt()
            assertTrue(x in xs && y in ys && z in zs, "${office.anchor} lies outside the level's box")
            assertTrue(seen.add(Triple(x, y, z)), "${office.anchor} shares its block with another prop")
        }
    }

    @Test
    fun `each prop anchor marks the plan's archive_prop block, facing the way in, on the desk's top`() {
        val plan = MapPlan.load(Ch2L3Files.PLAN)
        for (office in ArchiveOffice.entries) {
            val p = data.anchors.point(office.anchor)!!
            val x = Math.floor(p.position.x).toInt() - plan.origin.x
            val y = Math.floor(p.position.y).toInt() - plan.origin.y
            val z = Math.floor(p.position.z).toInt() - plan.origin.z
            assertEquals(1, y, "${office.anchor} stands on the desk's top (plan y 1)")
            val block = plan.fills.last { x in it.from.x..it.to.x && y in it.from.y..it.to.y && z in it.from.z..it.to.z }.block
            // The prop looks back at whoever stands where the anchor looks from: Minecraft's yaw 90 faces west, 270 east, so the block faces the other way.
            val facing = when (((p.yaw % 360) + 360) % 360) {
                90f -> "east"
                270f -> "west"
                else -> error("${office.anchor}: yaw ${p.yaw} is not east or west")
            }
            assertEquals("every_tunnel:archive_prop[facing=$facing,object=${office.obj.id}]", block, office.anchor)
        }
    }

    @Test
    fun `the jar's pillars are the plan's six, and the wrong-placement noise is inside its limits`() {
        assertEquals(ArchivePillars.DEFAULT_ORDER, level.pillars)
        assertTrue(level.objects.wrongPlaceNoiseRadius in 1.0..64.0)
    }

    @Test
    fun `a bad pillars list is reported and the plan's order kept, a good one is read`() {
        fun read(json: String) = Ch2L3Level.parse(JsonParser.parseString("""{"checkpoints": [{"id": "a", "anchor": "x"}], $json}""").asJsonObject)
        val swapped = read(""""pillars": ["hard_hat", "blueprint", "flask", "geiger", "guard_light", "wire_cube"]""")
        assertEquals(emptyList(), swapped.problems)
        assertEquals(ArchiveObject.HARD_HAT, swapped.level.pillars.first())

        for (bad in listOf(
            """"pillars": ["blueprint"]""",
            """"pillars": ["blueprint", "blueprint", "flask", "geiger", "guard_light", "wire_cube"]""",
            """"pillars": ["loot", "hard_hat", "flask", "geiger", "guard_light", "wire_cube"]""",
            """"pillars": ["nothing", "hard_hat", "flask", "geiger", "guard_light", "wire_cube"]""",
            """"pillars": [1, 2, 3, 4, 5, 6]""",
        )) {
            val result = read(bad)
            assertTrue(result.problems.any { "pillars" in it }, bad)
            assertEquals(ArchivePillars.DEFAULT_ORDER, result.level.pillars, bad)
        }
    }

    @Test
    fun `the pillars checkpoint is the second, taken in the Pillars room's zone, standing where the anchor says`() {
        val second = level.checkpoints[1]
        assertEquals("pillars", second.id)
        assertEquals("cp2_pillars", second.anchor)
        val p = data.anchors.point(second.anchor)!!.position
        assertTrue(data.anchors.zone(second.zone!!)!!.box.contains(p.x, p.y, p.z))
        // Walking into the room from the reception takes it; the reception's was taken already.
        assertEquals("pillars", level.checkpointAhead("reception") { it == "zone_pillars" }?.id)
        assertEquals("ventilation", level.checkpointAhead("pillars") { it == "zone_ventilation" }?.id)
        // The ventilation's is followed by the White Room's (F7) and the chase's (F8), the last one.
        assertEquals("white_room", level.checkpointAhead("ventilation") { it == "zone_white_room" }?.id)
        assertEquals("chase", level.checkpointAhead("white_room") { true }?.id)
        assertNull(level.checkpointAhead("chase") { true })
    }

    @Test
    fun `each pillar has a slot anchor on the top's slab in the Pillars room, and a chalk frame with its object's drawing facing the aisle`() {
        val plan = MapPlan.load(Ch2L3Files.PLAN)
        val zone = data.anchors.zone("zone_pillars")!!.box
        val slots = ArrayList<Triple<Int, Int, Int>>()
        for (n in 1..ArchivePillars.COUNT) {
            val p = data.anchors.point(ArchivePillars.slotAnchor(n)) ?: error("no slot anchor for pillar $n")
            assertTrue(zone.contains(p.position.x, p.position.y, p.position.z), "slot $n is outside the Pillars room")
            val cell = Triple(Math.floor(p.position.x).toInt(), Math.floor(p.position.y).toInt(), Math.floor(p.position.z).toInt())
            assertTrue(slots.add(cell), "slot $n shares its block with another")
            fun blockAt(x: Int, y: Int, z: Int) =
                plan.fills.last { x - plan.origin.x in it.from.x..it.to.x && y - plan.origin.y in it.from.y..it.to.y && z - plan.origin.z in it.from.z..it.to.z }.block
            assertEquals("every_tunnel:office_desk_top[type=bottom]", blockAt(cell.first, cell.second, cell.third), "slot $n stands on the top's slab")
            // The frame: one block beside the slot's column on the aisle side, at the floor, showing the object this pillar takes, facing the aisle.
            val aisle = if (p.yaw == 90f) 1 else -1
            val facing = if (aisle == 1) "east" else "west"
            val object_ = level.pillars[n - 1].id
            assertEquals("every_tunnel:chalk_frame[facing=$facing,object=$object_]", blockAt(cell.first + aisle, cell.second - 1, cell.third), "pillar $n's chalk frame")
        }
        // Told apart by place, the six slots are six pillars.
        assertEquals((1..6).toList(), slots.map { ArchivePillars.pillarAt(slots, it.first, it.second, it.third) })
    }

    @Test
    fun `the Big Door is built shut as two gates, a seam and two leaves, on the room's north wall`() {
        val plan = MapPlan.load(Ch2L3Files.PLAN)
        val leaves = plan.gate("big_door")!!
        val seam = plan.gate("big_door_seam")!!
        assertEquals("shut", leaves.built)
        assertEquals("shut", seam.built)
        assertEquals(setOf(29, 31), leaves.cells.map { it.x }.toSet())
        assertEquals(setOf(30), seam.cells.map { it.x }.toSet())
        assertEquals(setOf(51), (leaves.cells + seam.cells).map { it.z }.toSet())
        assertEquals("minecraft:air", leaves.states["open"])
        assertEquals("minecraft:air", seam.states["open"])
    }
}
