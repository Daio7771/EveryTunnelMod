package daio7771.everytunnel.chapter2.level3.core

import com.google.gson.JsonParser
import daio7771.everytunnel.chapter2.prologue.core.RoomPlan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The Past (F12A): the jar's anchors and zones, the lamps found from the scientist's anchor, and the scene's timeline (the voices in order and never over one
 * another, the pause before he notices, the corruption's lamps, white, flashes and shakes, the facing).
 */
class ArchivePastTest {

    private val data = Ch2L3Data.parse(emptyMap(), Ch2L3Files.readAllBundled())
    private val plan = RoomPlan.load()
    private val lines = ArchivePast.loadLines()
    private val timeline = ArchivePast.timeline(lines)

    private fun ticks(id: String) = (lines.first { it.id == id }.ms + 49) / 50

    @Test
    fun `the jar has the past's anchors and zones`() {
        for (name in listOf(ArchivePast.ARRIVAL_ANCHOR, ArchivePast.SCIENTIST_ANCHOR)) assertNotNull(data.anchors.point(name), name)
        for (name in listOf(ArchivePast.ZONE, ArchivePast.LAB_ZONE)) assertNotNull(data.anchors.zone(name), name)
    }

    @Test
    fun `the scientist stands inside the lab and the arrival inside the hall`() {
        val scientist = data.anchors.point(ArchivePast.SCIENTIST_ANCHOR)!!.position
        val arrival = data.anchors.point(ArchivePast.ARRIVAL_ANCHOR)!!.position
        assertTrue(data.anchors.zone(ArchivePast.LAB_ZONE)!!.box.contains(scientist.x, scientist.y, scientist.z))
        assertTrue(data.anchors.zone(ArchivePast.ZONE)!!.box.contains(arrival.x, arrival.y, arrival.z))
    }

    @Test
    fun `the lamps are the room's lights moved to the lab`() {
        val at = data.anchors.point(ArchivePast.SCIENTIST_ANCHOR)!!.position
        val lamps = ArchivePast.lamps(plan, at.x, at.y, at.z)
        assertEquals(plan.lights.size, lamps.size)
        val corner = lamps.first().let { it.x - plan.lights.first().x }
        assertEquals((at.x - plan.scientist.x).toInt(), corner)
        // Every lamp is in the lab's zone, along its ceiling.
        val lab = data.anchors.zone(ArchivePast.LAB_ZONE)!!.box
        for (lamp in lamps) assertTrue(lab.contains(lamp.x + 0.5, lamp.y - 0.5, lamp.z + 0.5), "$lamp is not in the lab")
    }

    @Test
    fun `every line of the scene has its cues, and their texts exist in both languages`() {
        assertEquals(ArchivePast.CALM_LINES + ArchivePast.PAST_LINES, lines.map { it.id })
        for (locale in listOf("en_us", "es_es")) {
            val texts = ArchivePast::class.java.classLoader.getResourceAsStream("assets/every_tunnel/lang/$locale.json")!!
                .use { JsonParser.parseString(it.reader().readText()).asJsonObject }
            for (line in lines) {
                assertTrue(line.cues.isNotEmpty(), line.id)
                assertEquals(0, line.cues.first().atMs, "${line.id}: the first cue begins with the voice")
                for (cue in line.cues) assertTrue(texts.has(cue.key), "$locale has no ${cue.key}")
            }
        }
    }

    @Test
    fun `the voices come in order and never over one another`() {
        assertEquals(lines.map { it.id }, timeline.voices.map { it.id })
        for ((a, b) in timeline.voices.zipWithNext()) {
            assertTrue(a.tick + ticks(a.id) <= b.tick, "${a.id} runs into ${b.id}")
        }
        assertTrue(timeline.voices.first().tick >= ArchivePast.START)
        val last = timeline.voices.last()
        assertTrue(last.tick + ticks(last.id) <= timeline.whiteAt, "the last line outlasts the cut")
    }

    @Test
    fun `he notices the player after a pause following the second quiet line, and turns before the first new one`() {
        val second = timeline.voices.first { it.id == "prologue_02" }
        assertEquals(second.tick + ticks("prologue_02") + ArchivePast.NOTICE_PAUSE, timeline.noticeAt)
        assertEquals(timeline.noticeAt + ArchivePast.TURN_TICKS, timeline.voices.first { it.id == "past_01" }.tick)
    }

    @Test
    fun `the corruption holds past_03 and past_04 and ends in the cut`() {
        val third = timeline.voices.first { it.id == "past_03" }.tick
        val fourth = timeline.voices.first { it.id == "past_04" }.tick
        assertTrue(third >= timeline.corruptionAt && fourth > third)
        assertEquals(ArchivePast.CORRUPTION_TICKS, timeline.whiteAt - timeline.corruptionAt)
        assertEquals(timeline.whiteAt + ArchivePast.WHITE_HOLD, timeline.endAt)
        assertEquals(0.0, timeline.share(timeline.corruptionAt))
        assertEquals(1.0, timeline.share(timeline.whiteAt))
    }

    @Test
    fun `the lamps are lit until the corruption, flicker in it and are out at the cut`() {
        for (i in plan.lights.indices) {
            assertTrue(ArchivePast.lampOn(timeline, 0, i))
            assertTrue(ArchivePast.lampOn(timeline, timeline.corruptionAt - 1, i))
            assertTrue(!ArchivePast.lampOn(timeline, timeline.whiteAt, i))
        }
        var on = 0
        var off = 0
        for (t in timeline.corruptionAt until timeline.whiteAt) for (i in plan.lights.indices) if (ArchivePast.lampOn(timeline, t, i)) on++ else off++
        assertTrue(on > 0 && off > 0, "the lamps neither flicker on nor off: $on on, $off off")
        // And they go out more and more often.
        fun offIn(range: IntRange) = range.sumOf { t -> plan.lights.indices.count { !ArchivePast.lampOn(timeline, t, it) } }
        val half = (timeline.corruptionAt + timeline.whiteAt) / 2
        assertTrue(offIn(half until timeline.whiteAt) > offIn(timeline.corruptionAt until half))
    }

    @Test
    fun `the white goes from the lab's far end to the hall's, with a little chance in it`() {
        for (depth in listOf(0.0, 0.25, 0.5, 0.75, 1.0)) {
            for (x in 0 until 5) for (y in 0 until 3) for (z in 0 until 5) {
                val threshold = ArchivePast.whitenThreshold(depth, x, y, z)
                assertTrue(threshold in depth * (1 - ArchivePast.SPREAD)..depth * (1 - ArchivePast.SPREAD) + ArchivePast.SPREAD, "depth $depth gave $threshold")
                assertTrue(threshold in 0.0..1.0)
            }
        }
        assertEquals(0.0, ArchivePast.depth(10, 10, 30))
        assertEquals(1.0, ArchivePast.depth(30, 10, 30))
        assertEquals(0.5, ArchivePast.depth(20, 10, 30))
    }

    @Test
    fun `the flashes and the shakes stay in the corruption, and the last fade reaches full white at the cut`() {
        assertEquals(timeline.flashes.sortedBy { it.tick }, timeline.flashes)
        assertEquals(timeline.shakes.sortedBy { it.tick }, timeline.shakes)
        for (flash in timeline.flashes) assertTrue(flash.tick in timeline.corruptionAt until timeline.whiteAt, "flash at ${flash.tick}")
        for (shake in timeline.shakes) assertTrue(shake.tick >= timeline.corruptionAt && shake.tick + shake.ticks <= timeline.whiteAt, "shake at ${shake.tick}")
        val last = timeline.flashes.last()
        assertEquals(1f, last.darkness)
        assertEquals(timeline.whiteAt, last.tick + (last.seconds * 20).toInt())
        // Every pulse before it lets go again before the next.
        val pulses = timeline.flashes.dropLast(1)
        for ((up, down) in pulses.chunked(2).map { it[0] to it[1] }) {
            assertTrue(up.darkness in 0.1f..0.9f && down.darkness == 0f && down.tick > up.tick)
        }
    }

    @Test
    fun `he faces the player and turns the short way round`() {
        assertEquals(0f, ArchivePast.yawToward(0.0, 0.0, 0.0, 5.0), 0.001f)
        assertEquals(-90f, ArchivePast.yawToward(0.0, 0.0, 5.0, 0.0), 0.001f)
        assertEquals(90f, ArchivePast.yawToward(0.0, 0.0, -5.0, 0.0), 0.001f)
        assertEquals(180f, Math.abs(ArchivePast.yawToward(0.0, 0.0, 0.0, -5.0)), 0.001f)
        assertEquals(90f, ArchivePast.turn(0f, 90f, 1f), 0.001f)
        assertEquals(45f, ArchivePast.turn(0f, 90f, 0.5f), 0.001f)
        // From 170 to -170 the short way is through 180, not back through 0.
        assertEquals(180f, ArchivePast.turn(170f, -170f, 0.5f), 0.001f)
        assertEquals(10f, ArchivePast.turn(0f, 10f, 5f), 0.001f)
    }
}
