package daio7771.everytunnel.chapter2.level3.core

import com.google.gson.JsonParser
import daio7771.everytunnel.chapter2.core.MapPlan
import daio7771.everytunnel.common.config.StaminaConfig
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The chase at the end of The Archives (F8): `level.json`'s `chase` block, the wall's arithmetic (and its ramp), the falls, the corridor's obstacles as the jar's map has them and a run of it. */
class ArchiveChaseTest {

    /** What a jump cost the stamina when this chase was tuned (jumping is free now; the run model keeps the old cost as a margin). */
    private val jumpCost = 8.0

    private val data = Ch2L3Data.parse(emptyMap(), Ch2L3Files.readAllBundled())
    private val plan = MapPlan.load(Ch2L3Files.PLAN)

    private fun parse(json: String) = Ch2L3Level.parse(JsonParser.parseString(json).asJsonObject)

    private val rules = Ch2L3ChaseRules("z", "a", "b", speed = 4.0, headStart = 9.0, startDelaySeconds = 2.0, killMargin = 0.5)

    // ---- level.json

    @Test
    fun `without the block there is no chase`() {
        val result = parse("{}")
        assertNull(result.level.chase)
        assertEquals(emptyList(), result.problems.filter { "chase" in it })
    }

    @Test
    fun `numbers not named take their defaults, and the level names the zone and the anchors for the data check`() {
        val result = parse("""{"chase": {"zone": "z", "startAnchor": "a", "endAnchor": "b"}}""")
        assertEquals(emptyList(), result.problems.filter { "chase" in it })
        val parsed = assertNotNull(result.level.chase)
        assertEquals(rules, parsed)
        assertEquals(listOf("a", "b"), parsed.anchorNames())
        assertEquals(listOf("z"), parsed.zoneNames())
        assertTrue(result.level.anchorNames().containsAll(listOf("a", "b")))
        assertTrue("z" in result.level.zoneNames())
    }

    @Test
    fun `the numbers are read as written`() {
        val read = parse(
            """{"chase": {"zone": "z", "startAnchor": "a", "endAnchor": "b", "speed": 5.0, "headStart": 12.0, "startDelaySeconds": 0.0, "killMargin": 1.0}}""",
        ).level.chase
        assertEquals(Ch2L3ChaseRules("z", "a", "b", 5.0, 12.0, 0.0, 1.0), read)
    }

    @Test
    fun `a number out of range is reported and takes its default`() {
        val result = parse("""{"chase": {"zone": "z", "startAnchor": "a", "endAnchor": "b", "speed": 99.0, "headStart": -1.0}}""")
        assertEquals(rules, result.level.chase)
        assertTrue(result.problems.any { "chase.speed" in it }, result.problems.toString())
        assertTrue(result.problems.any { "chase.headStart" in it }, result.problems.toString())
    }

    @Test
    fun `a block without its zone or anchors is reported and left out`() {
        val noEnd = parse("""{"chase": {"zone": "z", "startAnchor": "a"}}""")
        assertNull(noEnd.level.chase)
        assertTrue(noEnd.problems.any { "chase.endAnchor" in it }, noEnd.problems.toString())
        val noZone = parse("""{"chase": {"startAnchor": "a", "endAnchor": "b"}}""")
        assertNull(noZone.level.chase)
        assertTrue(noZone.problems.any { "chase.zone" in it }, noZone.problems.toString())
    }

    @Test
    fun `a misspelled key is reported`() {
        val result = parse("""{"chase": {"zone": "z", "startAnchor": "a", "endAnchor": "b", "spead": 5.0}}""")
        assertTrue(result.problems.any { "chase.spead" in it }, result.problems.toString())
        assertEquals(rules, result.level.chase)
    }

    // ---- the wall

    @Test
    fun `the direction runs from the start to the end, and nothing runs between the same place`() {
        val (dx, dz) = assertNotNull(ArchiveChase.direction(0.0, 0.0, 30.0, 40.0))
        assertEquals(0.6, dx, 1e-9)
        assertEquals(0.8, dz, 1e-9)
        assertNull(ArchiveChase.direction(5.0, 5.0, 5.0, 5.0))
    }

    @Test
    fun `along measures the distance from the start in the direction, negative behind it`() {
        assertEquals(0.0, ArchiveChase.along(10.0, 20.0, 1.0, 0.0, 10.0, 25.0), 1e-9)
        assertEquals(7.0, ArchiveChase.along(10.0, 20.0, 1.0, 0.0, 17.0, 20.0), 1e-9)
        assertEquals(-3.0, ArchiveChase.along(10.0, 20.0, 1.0, 0.0, 7.0, 20.0), 1e-9)
        assertEquals(5.0, ArchiveChase.along(0.0, 0.0, 0.0, 1.0, 3.0, 5.0), 1e-9)
    }

    @Test
    fun `the wall waits its delay, then starts its head start behind and moves at its speed`() {
        assertEquals(40, ArchiveChase.delayTicks(rules))
        assertEquals(0, ArchiveChase.delayTicks(rules.copy(startDelaySeconds = 0.0)))
        assertEquals(-9.0, ArchiveChase.front(rules, 0), 1e-9)
        assertEquals(-5.0, ArchiveChase.front(rules, 20), 1e-9)
        assertEquals(0.0, ArchiveChase.front(rules, 45), 1e-9)
        assertEquals(31.0, ArchiveChase.front(rules, 200), 1e-9)
    }

    @Test
    fun `the wall catches whoever is behind its face, and a margin ahead of it`() {
        assertTrue(ArchiveChase.caught(rules, 10.0, 3.0))
        assertTrue(ArchiveChase.caught(rules, 10.0, 10.0))
        assertTrue(ArchiveChase.caught(rules, 10.0, 10.5), "inside the kill margin")
        assertFalse(ArchiveChase.caught(rules, 10.0, 10.6))
        assertFalse(ArchiveChase.caught(rules, 10.0, 30.0))
        // A player standing at the checkpoint is safe while the wall is still its head start behind.
        assertFalse(ArchiveChase.caught(rules, ArchiveChase.front(rules, 0), 0.0))
    }

    @Test
    fun `a cell is swallowed once, as the face passes its centre`() {
        assertFalse(ArchiveChase.newlySwallowed(5.0, 5.0, 8.0), "the cell the last step ended on was already swallowed")
        assertTrue(ArchiveChase.newlySwallowed(5.5, 5.0, 8.0))
        assertTrue(ArchiveChase.newlySwallowed(8.0, 5.0, 8.0))
        assertFalse(ArchiveChase.newlySwallowed(8.1, 5.0, 8.0))
        // Walking the face along in steps swallows each centre exactly once.
        var last = -9.0
        var count = 0
        for (step in 1..40) {
            val front = -9.0 + step * 0.7
            for (cell in -9..20) if (ArchiveChase.newlySwallowed(cell + 0.5, last, front)) count++
            last = front
        }
        assertEquals((-9..20).count { it + 0.5 <= last }, count)
    }

    // ---- the jar

    private val chase get() = assertNotNull(data.level.chase)
    private val start get() = assertNotNull(data.anchors.point(chase.startAnchor)).position
    private val end get() = assertNotNull(data.anchors.point(chase.endAnchor)).position
    private val zone get() = assertNotNull(data.anchors.zone(chase.zone)).box

    @Test
    fun `the jar has the chase, its checkpoint and the hop to the end, and every name it uses exists`() {
        assertEquals(emptyList(), data.problems)
        assertEquals("zone_chase", chase.zone)
        assertEquals("cp5_chase", chase.startAnchor)
        assertEquals("chase_end", chase.endAnchor)
        val checkpoint = data.level.checkpoints.last()
        assertEquals(Ch2L3Checkpoint("chase", "cp5_chase", "zone_chase"), checkpoint)
        assertTrue(data.level.whiteArea.hops.none { it.from == "chase_end" }, "the corridor's end is the lift's, not a hop")
    }

    @Test
    fun `the wall is fair, slower than a sprint and behind the player at the start`() {
        // A sprint is about 5.6 blocks a second: faster than that nobody could outrun the wall.
        assertTrue(chase.speed < 5.6 && chase.topSpeed < 5.6, "the wall (${chase.speed} to ${chase.topSpeed}) is faster than a sprint")
        assertTrue(chase.topSpeed >= chase.speed, "the wall slows down")
        assertTrue(chase.headStart > 0.0)
        // Someone who stands still at the checkpoint is caught within a minute.
        assertTrue(ArchiveChase.caught(chase, ArchiveChase.front(chase, 20 * 60), 0.0))
    }

    @Test
    fun `the corridor runs east from the checkpoint to the end, inside its zone, a long run`() {
        val (dx, dz) = assertNotNull(ArchiveChase.direction(start.x, start.z, end.x, end.z))
        assertEquals(1.0, dx, 1e-6)
        assertEquals(0.0, dz, 1e-6)
        assertTrue(zone.contains(start.x, start.y, start.z), "the checkpoint is not in the chase's zone")
        assertTrue(zone.contains(end.x, end.y, end.z), "the end is not in the chase's zone")
        val length = ArchiveChase.along(start.x, start.z, dx, dz, end.x, end.z)
        assertTrue(length in 120.0..180.0, "the corridor is $length blocks long")
        // The wall's head start puts its face behind the zone's west end, so it comes in from outside.
        assertTrue(start.x - chase.headStart < zone.minX, "the wall starts inside the zone")
        // The checkpoint is near the zone's west end, so the player has the whole corridor ahead.
        assertTrue(abs(start.x - zone.minX) < 6.0)
    }

    /** The world cells (x, y, z) of the corridor the jar's plan fills with a box or a shelf, restricted to the chase's zone. */
    private fun obstacles(): Set<Triple<Int, Int, Int>> {
        val z = zone
        val out = HashSet<Triple<Int, Int, Int>>()
        for (fill in plan.fills.filter { it.block == "every_tunnel:cardboard_box" || it.block.startsWith("every_tunnel:bookshelf[") }) {
            val x0 = maxOf(plan.worldX(fill.from.x), z.minX)
            val x1 = minOf(plan.worldX(fill.to.x), z.maxX)
            val y0 = maxOf(plan.worldY(fill.from.y), z.minY)
            val y1 = minOf(plan.worldY(fill.to.y), z.maxY)
            val z0 = maxOf(plan.worldZ(fill.from.z), z.minZ)
            val z1 = minOf(plan.worldZ(fill.to.z), z.maxZ)
            for (x in x0..x1) for (y in y0..y1) for (zz in z0..z1) out += Triple(x, y, zz)
        }
        return out
    }

    @Test
    fun `fallen boxes and shelves lie in the corridor, and nothing blocks it higher than a jump`() {
        val cells = obstacles()
        assertTrue(cells.isNotEmpty(), "the corridor has no obstacles")
        val z = zone
        val standing = plan.worldY(0)
        assertTrue(standing in z.minY..z.maxY, "the zone does not hold the standing row")
        for (x in z.minX..z.maxX) {
            // At head-over-a-shelf height (the second row) at least one cell of every column is free, so a jump always has somewhere to land across it.
            val free = (z.minZ..z.maxZ).any { zz -> Triple(x, standing + 1, zz) !in cells }
            assertTrue(free, "column x=$x is shut at two blocks high: nobody could pass it")
        }
        assertTrue(cells.none { it.second > standing + 1 }, "an obstacle is more than two blocks high")
    }

    @Test
    fun `each jump prompt stands a few blocks before a low obstacle that shuts the whole width`() {
        val cells = obstacles()
        val z = zone
        val standing = plan.worldY(0)
        val prompts = (1..99).takeWhile { data.anchors.point("chase_jump_$it") != null }
        assertTrue(prompts.size >= 6, "only ${prompts.size} jump prompts")
        for (n in prompts) {
            val anchor = assertNotNull(data.anchors.point("chase_jump_$n"), "chase_jump_$n").position
            assertTrue(z.contains(anchor.x, anchor.y, anchor.z), "chase_jump_$n is outside the chase's zone")
            // The first obstacle ahead in the anchor's row.
            val ahead = (anchor.x.toInt() + 1..z.maxX).first { x -> Triple(x, standing, anchor.z.toInt()) in cells }
            val gap = ahead - anchor.x
            assertTrue(gap in 1.0..5.0, "chase_jump_$n: the obstacle is $gap blocks ahead")
            // That column is shut on the floor row across the whole width, and open one block above it: it is a jump, not a wall.
            for (zz in z.minZ..z.maxZ) assertTrue(Triple(ahead, standing, zz) in cells, "chase_jump_$n: gap at z=$zz in the shut row")
            for (zz in z.minZ..z.maxZ) assertFalse(Triple(ahead, standing + 1, zz) in cells, "chase_jump_$n: the obstacle is two high at z=$zz")
        }
    }

    @Test
    fun `there are also stacks two high to go round, each leaving a way past`() {
        val cells = obstacles()
        val z = zone
        val standing = plan.worldY(0)
        val stacked = (z.minX..z.maxX).filter { x -> (z.minZ..z.maxZ).any { zz -> Triple(x, standing + 1, zz) in cells } }
        assertTrue(stacked.isNotEmpty(), "no two-high stacks to go round")
        for (x in stacked) {
            val open = (z.minZ..z.maxZ).count { zz -> Triple(x, standing, zz) !in cells }
            assertTrue(open >= 1, "x=$x: the stack shuts the corridor")
        }
    }

    // ---- the ramp and the falls (F8c)

    private val ramped = Ch2L3ChaseRules("z", "a", "b", speed = 4.0, headStart = 9.0, startDelaySeconds = 2.0, killMargin = 0.5, topSpeed = 5.0, rampSeconds = 20.0)

    @Test
    fun `without a ramp the wall keeps its speed, with one it speeds up evenly to the top and stays there`() {
        assertEquals(4.0, ArchiveChase.speedAt(rules, 100.0), 1e-9)
        assertEquals(4.0, ArchiveChase.speedAt(ramped, 0.0), 1e-9)
        assertEquals(4.5, ArchiveChase.speedAt(ramped, 10.0), 1e-9)
        assertEquals(5.0, ArchiveChase.speedAt(ramped, 20.0), 1e-9)
        assertEquals(5.0, ArchiveChase.speedAt(ramped, 60.0), 1e-9)
    }

    @Test
    fun `the wall's face covers the blocks its speed covers, ramp included`() {
        assertEquals(-9.0, ArchiveChase.front(ramped, 0), 1e-9)
        // The speed rises 0.05 blocks a second every second: after 10 s the wall has gone 4 * 10 + 0.025 * 10 * 10 = 42.5 blocks.
        assertEquals(-9.0 + 42.5, ArchiveChase.front(ramped, 200), 1e-9)
        // After 20 s: 80 + 10 = 90 blocks; after 30 s: 90 + 50 = 140 blocks.
        assertEquals(-9.0 + 90.0, ArchiveChase.front(ramped, 400), 1e-9)
        assertEquals(-9.0 + 140.0, ArchiveChase.front(ramped, 600), 1e-9)
        // A ramp from a speed to the same speed is no ramp.
        assertEquals(ArchiveChase.front(rules, 300), ArchiveChase.front(rules.copy(rampSeconds = 20.0), 300), 1e-9)
    }

    @Test
    fun `falls are read, and a bad one is reported and left out`() {
        val result = parse(
            """{"chase": {"zone": "z", "startAnchor": "a", "endAnchor": "b", "topSpeed": 5.0, "rampSeconds": 20.0, "fallLead": 6.0,
                "falls": [{"along": 40.0, "lanes": [2, 0, 1, 1]}, {"along": 50.0, "lanes": []}, {"lanes": [1]}, 7]}}""",
        )
        val read = assertNotNull(result.level.chase)
        assertEquals(listOf(Ch2L3ChaseFall(40.0, listOf(0, 1, 2))), read.falls)
        assertEquals(5.0, read.topSpeed, 1e-9)
        assertEquals(20.0, read.rampSeconds, 1e-9)
        assertEquals(6.0, read.fallLead, 1e-9)
        assertEquals(3, result.problems.count { "chase.falls[" in it }, result.problems.toString())
    }

    @Test
    fun `a fall is due once the player is within the lead of it, and only once`() {
        val withFalls = ramped.copy(fallLead = 6.0, falls = listOf(Ch2L3ChaseFall(40.0, listOf(0)), Ch2L3ChaseFall(80.0, listOf(1))))
        assertEquals(emptyList(), ArchiveChase.fallsDue(withFalls, 10.0, emptySet()))
        assertEquals(emptyList(), ArchiveChase.fallsDue(withFalls, 33.9, emptySet()))
        assertEquals(listOf(0), ArchiveChase.fallsDue(withFalls, 34.0, emptySet()))
        assertEquals(emptyList(), ArchiveChase.fallsDue(withFalls, 60.0, setOf(0)))
        assertEquals(listOf(0, 1), ArchiveChase.fallsDue(withFalls, 100.0, emptySet()))
    }

    @Test
    fun `the jar's falls land in the corridor, leave at least two lanes open and keep clear of the obstacles`() {
        val cells = obstacles()
        val z = zone
        val width = z.maxZ - z.minZ + 1
        assertTrue(chase.falls.size >= 3, "only ${chase.falls.size} falls")
        assertTrue(chase.fallLead in 1.0..12.0)
        val length = ArchiveChase.along(start.x, start.z, 1.0, 0.0, end.x, end.z)
        for (fall in chase.falls) {
            assertTrue(fall.along > chase.fallLead && fall.along < length, "a fall at ${fall.along} is outside the corridor")
            assertTrue(fall.lanes.all { it in 0 until width }, "a lane of $fall is outside the corridor's $width cells")
            assertTrue(width - fall.lanes.size >= 2, "a fall at ${fall.along} leaves fewer than two lanes open")
            val x = kotlin.math.floor(start.x + fall.along).toInt()
            assertTrue(cells.none { kotlin.math.abs(it.first - x) <= 2 }, "a fall at x=$x is too close to an obstacle")
        }
    }

    // ---- a run of the corridor (F8c): the stamina rule, the jumps, the wall's ramp

    /**
     * Runs the corridor against the wall: the player sprints whenever they can (stamina left, not exhausted), walks when they cannot, pays the jump's stamina and a moment at each
     * jump prompt, and may stand still for [pauseSeconds] from [pauseAt] on. Returns the least lead over the wall (blocks) along the way, or null if the wall caught them. An
     * approximation of the real rules (the stamina numbers are the game's defaults), good for telling a fair corridor from an unfair one.
     */
    private fun run(pauseAt: Double = -1.0, pauseSeconds: Double = 0.0): Double? {
        // The numbers the corridor was tuned for (the game's stamina was lengthened after: the run is easier in game than here, see the chase's tuning).
        val st = StaminaConfig(max = 100.0, sprintDrainPerSecond = 12.0, regenPerSecond = 15.0, regenDelaySeconds = 1.5, exhaustedRecoverPercent = 30.0)
        val length = ArchiveChase.along(start.x, start.z, 1.0, 0.0, end.x, end.z)
        val jumps = (1..99).takeWhile { data.anchors.point("chase_jump_$it") != null }.map { assertNotNull(data.anchors.point("chase_jump_$it")).position.x - start.x + 2.5 }
        val delayTicks = ArchiveChase.delayTicks(chase)
        var along = 0.0
        var stamina = st.max
        var exhausted = false
        var lastUse = -100.0
        var paused = 0.0
        var tick = 0
        var least = Double.MAX_VALUE
        val done = HashSet<Int>()
        while (tick < 20 * 600) {
            val seconds = tick / 20.0
            val front = if (tick < delayTicks) -chase.headStart else ArchiveChase.front(chase, tick - delayTicks)
            if (along >= length) return least
            if (ArchiveChase.caught(chase, front, along)) return null
            least = minOf(least, along - front)
            tick++
            if (pauseAt >= 0.0 && along >= pauseAt && paused < pauseSeconds) {
                paused += 0.05
                if (seconds - lastUse >= st.regenDelaySeconds) stamina = minOf(st.max, stamina + st.regenPerSecond / 20.0)
                if (exhausted && stamina >= st.max * st.exhaustedRecoverPercent / 100.0) exhausted = false
                continue
            }
            val jump = jumps.indices.firstOrNull { it !in done && kotlin.math.abs(along - jumps[it]) < 0.3 }
            if (jump != null) {
                done += jump
                stamina -= jumpCost
                lastUse = seconds
                tick += 3 // a moment lost at each jump
                continue
            }
            if (stamina > 0.0 && !exhausted) {
                along += 5.6 / 20.0
                stamina -= st.sprintDrainPerSecond / 20.0
                lastUse = seconds
                if (stamina <= 0.0) { stamina = 0.0; exhausted = true }
            } else {
                along += 4.3 / 20.0
                if (seconds - lastUse >= st.regenDelaySeconds) stamina = minOf(st.max, stamina + st.regenPerSecond / 20.0)
                if (exhausted && stamina >= st.max * st.exhaustedRecoverPercent / 100.0) exhausted = false
            }
        }
        return null
    }

    @Test
    fun `someone who runs straight through the corridor makes it with a good lead`() {
        val least = assertNotNull(run(), "the wall catches a runner who never stops")
        assertTrue(least >= 6.0, "the runner's least lead is only $least blocks")
    }

    @Test
    fun `someone who loses three seconds on the way still makes it, six seconds is too many, and standing at the start is death`() {
        val three = assertNotNull(run(pauseAt = 60.0, pauseSeconds = 3.0), "three seconds lost is already death")
        assertTrue(three >= 2.0, "after three seconds lost the lead is only $three blocks")
        assertNull(run(pauseAt = 60.0, pauseSeconds = 6.0), "six seconds lost halfway should be death")
        assertNull(run(pauseAt = 0.0, pauseSeconds = 30.0), "standing at the start should be death")
    }

    // ---- what the player feels (F8c-2)

    @Test
    fun `the tremor is none with a lead of six blocks or more, grows as the wall closes in and tops out at one block`() {
        assertEquals(0.0, ArchiveChase.shake(6.0))
        assertEquals(0.0, ArchiveChase.shake(20.0))
        assertEquals(ArchiveChase.SHAKE_MAX, ArchiveChase.shake(1.0))
        assertEquals(ArchiveChase.SHAKE_MAX, ArchiveChase.shake(-3.0))
        var last = -1.0
        for (lead in 60 downTo 0) {
            val now = ArchiveChase.shake(lead / 10.0)
            assertTrue(now >= last, "the tremor drops at a lead of ${lead / 10.0}")
            last = now
        }
    }

    @Test
    fun `the heartbeat quickens and gets louder as the wall closes in`() {
        assertEquals(ArchiveChase.BPM_FAR, ArchiveChase.heartbeatBpm(30.0))
        assertEquals(ArchiveChase.BPM_NEAR, ArchiveChase.heartbeatBpm(0.0))
        assertTrue(ArchiveChase.heartbeatBpm(6.0) in ArchiveChase.BPM_FAR..ArchiveChase.BPM_NEAR)
        assertTrue(ArchiveChase.heartbeatBpm(4.0) > ArchiveChase.heartbeatBpm(8.0))
        assertEquals(ArchiveChase.HEART_QUIET, ArchiveChase.heartbeatVolume(30.0))
        assertEquals(ArchiveChase.HEART_LOUD, ArchiveChase.heartbeatVolume(0.5))
        assertTrue(ArchiveChase.heartbeatVolume(4.0) > ArchiveChase.heartbeatVolume(8.0))
    }

    @Test
    fun `a player is winded under half their stamina, and a lead is the player's distance minus the wall's`() {
        assertTrue(ArchiveChase.winded(40f, 100f))
        assertFalse(ArchiveChase.winded(50f, 100f))
        assertFalse(ArchiveChase.winded(0f, 0f))
        assertEquals(7.5, ArchiveChase.lead(42.5, 50.0))
        assertEquals(-1.0, ArchiveChase.lead(10.0, 9.0))
    }

    @Test
    fun `the SPACE prompt shows around each jump of the corridor and nowhere else`() {
        val chase = assertNotNull(data.level.chase)
        val start = assertNotNull(data.anchors.point(chase.startAnchor)).position
        val end = assertNotNull(data.anchors.point(chase.endAnchor)).position
        val (dx, dz) = assertNotNull(ArchiveChase.direction(start.x, start.z, end.x, end.z))
        val jumps = data.anchors.points.filter { it.id.startsWith("chase_jump_") }
            .map { ArchiveChase.along(start.x, start.z, dx, dz, it.position.x, it.position.z) }.sorted()
        assertTrue(jumps.size >= 6, "the corridor has ${jumps.size} jumps")
        for (a in jumps) {
            assertTrue(ArchiveChase.jumpPrompt(a, jumps), "no prompt at the anchor $a")
            assertTrue(ArchiveChase.jumpPrompt(a - ArchiveChase.PROMPT_BEFORE, jumps))
            assertFalse(ArchiveChase.jumpPrompt(a - ArchiveChase.PROMPT_BEFORE - 0.5, jumps), "the prompt is too early at $a")
            assertFalse(ArchiveChase.jumpPrompt(a + ArchiveChase.PROMPT_AFTER + 0.5, jumps), "the prompt stays too long at $a")
        }
        assertFalse(ArchiveChase.jumpPrompt(0.0, jumps), "a prompt at the start")
        assertFalse(ArchiveChase.jumpPrompt(5.0, emptyList()))
    }
}
