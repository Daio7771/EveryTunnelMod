package daio7771.everytunnel.chapter2.level3.core

import com.google.gson.JsonParser
import daio7771.everytunnel.chapter2.level3.core.ArchiveHunterBrain.Heard
import daio7771.everytunnel.chapter2.level3.core.ArchiveHunterBrain.Player
import daio7771.everytunnel.chapter2.level3.core.ArchiveHunterBrain.Senses
import daio7771.everytunnel.chapter2.level3.core.ArchiveHunterBrain.State
import daio7771.everytunnel.common.core.level.Position
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Archives hunters (F5): their rules in `level.json`, what their brain decides, and how hearing and sight are worked out. */
class ArchiveHuntersTest {

    private val rules = Ch2L3HunterRules.DEFAULT

    /** The same rules with no wind-up: the blow lands the moment a player is in reach (what the older tests below are about). */
    private val instant = rules.copy(windupSeconds = 0.0)
    private val home = Position(0.0, 64.0, 0.0)
    private val player = Player(UUID.fromString("00000000-0000-0000-0000-000000000001"), Position(10.0, 64.0, 0.0))

    private fun senses(now: Long, at: Position = home, heard: List<Heard> = emptyList(), seen: Player? = null, reach: Player? = null, idle: Boolean = false) =
        Senses(now, at, home, heard, seen, reach, idle)

    private fun brain() = ArchiveHunterBrain()

    // --- level.json ---

    @Test
    fun `the jar's hunters read without a problem, only the maze's six posts, each on its anchor lying in ambush, all waiting for the Big Door`() {
        val data = Ch2L3Data.parse(emptyMap(), Ch2L3Files.readAllBundled())
        assertEquals(emptyList(), data.problems)
        val posts = data.level.hunters.posts
        assertEquals(listOf("maze_1", "maze_2", "maze_3", "maze_4", "maze_5", "maze_6"), posts.map { it.id })
        for (post in posts) assertNotNull(data.anchors.point(post.anchor), post.anchor)
        for (post in posts) {
            assertTrue(post.ambush, post.id)
            for (end in post.patrol) assertNotNull(data.anchors.point(end), end)
        }
        assertEquals(List(6) { true }, posts.map { it.afterDoor })
        assertEquals(Ch2L3HunterRules.DEFAULT.copy(posts = posts), data.level.hunters)
    }

    @Test
    fun `hunters with no block read as the defaults, and bad values are reported and replaced`() {
        val none = Ch2L3Level.parse(JsonParser.parseString("{}").asJsonObject)
        assertEquals(emptyList(), none.problems)
        assertEquals(Ch2L3HunterRules.DEFAULT, none.level.hunters)
        val bad = Ch2L3Level.parse(
            JsonParser.parseString(
                """{"hunters": {"posts": [{"id": "a", "anchor": "x"}, {"id": "a", "anchor": "y"}, 7, {"anchor": "z"}], "sightRange": 500, "hitFraction": "half", "oops": 1}}""",
            ).asJsonObject,
        )
        assertTrue(bad.problems.any { "listed twice" in it })
        assertTrue(bad.problems.any { "hunters.posts[2]" in it })
        assertTrue(bad.problems.any { "hunters.posts[3]" in it })
        assertTrue(bad.problems.any { "sightRange" in it })
        assertTrue(bad.problems.any { "hitFraction" in it })
        assertTrue(bad.problems.any { "oops" in it })
        assertEquals(listOf("a"), bad.level.hunters.posts.map { it.id })
        assertEquals(Ch2L3HunterRules.DEFAULT.sightRange, bad.level.hunters.sightRange)
        assertEquals(Ch2L3HunterRules.DEFAULT.hitFraction, bad.level.hunters.hitFraction)
    }

    @Test
    fun `a hunter post whose anchor is missing is reported by the data`() {
        val data = Ch2L3Data.parse(
            mapOf(Ch2L3Files.LEVEL to """{"hunters": {"posts": [{"id": "ghost", "anchor": "hunter_nowhere"}]}}"""),
            Ch2L3Files.readAllBundled(),
        )
        assertTrue(data.problems.any { "hunter_nowhere" in it })
    }

    @Test
    fun `a patrol is read from the post, and a patrol anchor that is missing is reported by the data`() {
        val data = Ch2L3Data.parse(
            mapOf(Ch2L3Files.LEVEL to """{"hunters": {"posts": [{"id": "p", "anchor": "hunter_maze_1", "patrol": ["hunter_maze_2", "patrol_nowhere"]}]}}"""),
            Ch2L3Files.readAllBundled(),
        )
        assertEquals(listOf("hunter_maze_2", "patrol_nowhere"), data.level.hunters.posts.single().patrol)
        assertFalse(data.level.hunters.posts.single().ambush)
        assertTrue(data.problems.any { "patrol_nowhere" in it })
    }

    @Test
    fun `the hunters never outrun a walking player, with a middling sight`() {
        assertTrue(rules.chaseSpeed <= 1.0)
        assertTrue(rules.chaseSpeed > rules.investigateSpeed)
        assertTrue(rules.investigateSpeed > rules.wanderSpeed)
        assertTrue(rules.sightRange <= 10.0)
        assertTrue(rules.fovDegrees <= 120.0)
        assertTrue(rules.sightRangeSneaking < rules.sightRange)
        assertTrue(rules.recoverSeconds > rules.lostSeconds)
    }

    @Test
    fun `two blows kill, by the share of maximum health`() {
        assertEquals(0.5, rules.hitFraction)
        assertEquals(1.0, rules.hitFraction * 2)
    }

    // --- the brain ---

    @Test
    fun `it wanders until it hears or sees something`() {
        val b = brain()
        val d = b.tick(senses(1), rules)
        assertEquals(State.WANDER, d.state)
        assertNull(d.target)
        assertEquals(rules.wanderSpeed, d.speed)
    }

    @Test
    fun `a quiet noise makes it listen, still, then walk to it, then search, return and wander again`() {
        val b = brain()
        val noise = Heard(Position(6.0, 64.0, 0.0), 0.3)
        var d = b.tick(senses(10, heard = listOf(noise)), rules)
        assertEquals(State.LISTEN, d.state)
        assertEquals(0.0, d.speed)
        assertEquals(noise.position, d.target)
        d = b.tick(senses(10 + ArchiveHunterBrain.ticks(rules.listenSeconds)), rules)
        assertEquals(State.INVESTIGATE, d.state)
        assertEquals(rules.investigateSpeed, d.speed)
        // Arrived at the noise: it searches there, still.
        val t = 40L
        d = b.tick(senses(t, at = noise.position), rules)
        assertEquals(State.SEARCH, d.state)
        assertEquals(0.0, d.speed)
        // The search ends: it goes back to its post, and wanders there.
        d = b.tick(senses(t + ArchiveHunterBrain.ticks(rules.searchSeconds), at = noise.position), rules)
        assertEquals(State.RETURN, d.state)
        assertEquals(home, d.target)
        d = b.tick(senses(t + 200, at = home), rules)
        assertEquals(State.WANDER, d.state)
        assertNull(d.target)
    }

    @Test
    fun `a loud noise sends it straight to it`() {
        val b = brain()
        val d = b.tick(senses(5, heard = listOf(Heard(Position(8.0, 64.0, 3.0), 0.9))), rules)
        assertEquals(State.INVESTIGATE, d.state)
        assertEquals(Position(8.0, 64.0, 3.0), d.target)
        // A newer noise moves the point.
        val d2 = b.tick(senses(6, heard = listOf(Heard(Position(2.0, 64.0, 9.0), 0.2))), rules)
        assertEquals(Position(2.0, 64.0, 9.0), d2.target)
    }

    @Test
    fun `seeing a player is a chase, with the shriek once, and a chase that loses them ends in a search`() {
        val b = brain()
        var d = b.tick(senses(1, seen = player), rules)
        assertEquals(State.CHASE, d.state)
        assertEquals(player.position, d.target)
        assertEquals(rules.chaseSpeed, d.speed)
        assertEquals(player.id, d.alerted)
        // Still seen: no second shriek, the target follows them.
        val moved = player.copy(position = Position(12.0, 64.0, 2.0))
        d = b.tick(senses(2, seen = moved), rules)
        assertNull(d.alerted)
        assertEquals(moved.position, d.target)
        // Out of sight: it runs to the last place, until it has known nothing new for lostSeconds.
        d = b.tick(senses(3), rules)
        assertEquals(State.CHASE, d.state)
        assertEquals(moved.position, d.target)
        d = b.tick(senses(2 + ArchiveHunterBrain.ticks(rules.lostSeconds)), rules)
        assertEquals(State.SEARCH, d.state)
    }

    @Test
    fun `a chase that reaches the last place, or cannot get there, searches at once`() {
        val b = brain()
        b.tick(senses(1, seen = player), rules)
        assertEquals(State.SEARCH, b.tick(senses(2, at = player.position), rules).state)
        val b2 = brain()
        b2.tick(senses(1, seen = player), rules)
        // Path ended far from the target: trusted only after it has had a moment to start.
        assertEquals(State.CHASE, b2.tick(senses(3, idle = true), rules).state)
        assertEquals(State.SEARCH, b2.tick(senses(1 + ArchiveHunterBrain.SETTLE_TICKS, idle = true), rules).state)
    }

    @Test
    fun `seeing a player beats a noise, whatever it was doing`() {
        val b = brain()
        b.tick(senses(1, heard = listOf(Heard(Position(5.0, 64.0, 5.0), 0.2))), rules)
        val d = b.tick(senses(2, seen = player, heard = listOf(Heard(Position(-9.0, 64.0, 0.0), 1.0))), rules)
        assertEquals(State.CHASE, d.state)
        assertEquals(player.position, d.target)
    }

    @Test
    fun `a player within reach is hit, at most once an interval, and it makes the hunter chase`() {
        val rules = instant
        val b = brain()
        val near = Player(player.id, Position(1.0, 64.0, 0.0))
        var d = b.tick(senses(100, reach = near), rules)
        assertEquals(near.id, d.attack)
        assertEquals(State.CHASE, d.state)
        d = b.tick(senses(101, reach = near, seen = near), rules)
        assertNull(d.attack)
        d = b.tick(senses(100 + ArchiveHunterBrain.ticks(rules.hitIntervalSeconds) - 1, reach = near, seen = near), rules)
        assertNull(d.attack)
        // Still staggered after the interval: no second blow until it has recovered.
        d = b.tick(senses(100 + ArchiveHunterBrain.ticks(rules.hitIntervalSeconds), reach = near, seen = near), rules)
        assertNull(d.attack)
        d = b.tick(senses(100 + ArchiveHunterBrain.ticks(rules.recoverSeconds), reach = near, seen = near), rules)
        assertEquals(near.id, d.attack)
    }

    @Test
    fun `after a blow it stands staggered, cannot move or hit, then goes on`() {
        val rules = instant
        val b = brain()
        val near = Player(player.id, Position(1.0, 64.0, 0.0))
        assertEquals(near.id, b.tick(senses(100, reach = near, seen = near), rules).attack)
        assertTrue(b.staggered(101))
        // Staggered: it faces them (the target is kept) but does not move, and still sees them.
        val d = b.tick(senses(110, seen = near), rules)
        assertEquals(State.CHASE, d.state)
        assertEquals(0.0, d.speed)
        assertEquals(near.position, d.target)
        // Recovered: it chases again while it sees them.
        val after = 100 + ArchiveHunterBrain.ticks(rules.recoverSeconds)
        assertFalse(b.staggered(after))
        assertEquals(rules.chaseSpeed, b.tick(senses(after, seen = near), rules).speed)
        // Out of sight for long enough: it has lost them.
        val lost = b.tick(senses(after + ArchiveHunterBrain.ticks(rules.lostSeconds) + 1), rules)
        assertEquals(State.SEARCH, lost.state)
    }

    @Test
    fun `a hit throws the player back a little and the number is read from the file`() {
        val read = Ch2L3Level.parse(JsonParser.parseString("""{"hunters": {"knockback": 2.0, "recoverSeconds": 4.0}}""").asJsonObject)
        assertEquals(emptyList(), read.problems)
        assertEquals(2.0, read.level.hunters.knockback)
        assertEquals(4.0, read.level.hunters.recoverSeconds)
        assertTrue(rules.knockback > 0.0)
    }

    @Test
    fun `the blow is announced, it stands still with the weapon raised and the blow lands when the wind-up ends`() {
        val b = brain()
        val near = Player(player.id, Position(1.0, 64.0, 0.0))
        val windup = ArchiveHunterBrain.ticks(rules.windupSeconds)
        assertTrue(rules.windupSeconds > 0.0)
        var d = b.tick(senses(100, reach = near, seen = near), rules)
        assertNull(d.attack)
        assertTrue(d.windingUp)
        assertEquals(0.0, d.speed)
        assertEquals(State.CHASE, d.state)
        assertEquals(near.position, d.target)
        // Halfway: still raised, nothing yet.
        d = b.tick(senses(100 + windup / 2, reach = near, seen = near), rules)
        assertNull(d.attack)
        assertTrue(d.windingUp)
        // At the end: the blow lands and it staggers.
        d = b.tick(senses(100 + windup, reach = near, seen = near), rules)
        assertEquals(near.id, d.attack)
        assertFalse(d.windingUp)
        assertEquals(0.0, d.speed)
        assertTrue(b.staggered(101 + windup))
        assertFalse(b.windingUp())
    }

    @Test
    fun `walking out of reach during the wind-up dodges the blow, and it staggers all the same`() {
        val b = brain()
        val near = Player(player.id, Position(1.0, 64.0, 0.0))
        val windup = ArchiveHunterBrain.ticks(rules.windupSeconds)
        assertTrue(b.tick(senses(100, reach = near, seen = near), rules).windingUp)
        // They stepped back: nobody in reach when the wind-up ends.
        val d = b.tick(senses(100 + windup, seen = player), rules)
        assertNull(d.attack)
        assertFalse(d.windingUp)
        assertTrue(b.staggered(101 + windup))
        // No second wind-up until it has recovered.
        val early = b.tick(senses(100 + windup + 5, reach = near, seen = near), rules)
        assertFalse(early.windingUp)
        val after = 100 + windup + ArchiveHunterBrain.ticks(rules.recoverSeconds)
        assertTrue(b.tick(senses(after, reach = near, seen = near), rules).windingUp)
    }

    @Test
    fun `the wind-up is read from the file`() {
        val read = Ch2L3Level.parse(JsonParser.parseString("""{"hunters": {"windupSeconds": 0.8}}""").asJsonObject)
        assertEquals(emptyList(), read.problems)
        assertEquals(0.8, read.level.hunters.windupSeconds)
    }

    @Test
    fun `reset forgets everything`() {
        val b = brain()
        b.tick(senses(1, seen = player, reach = player), rules)
        b.reset()
        assertEquals(State.WANDER, b.state)
        assertNull(b.target)
        // After a reset the first blow is allowed at once.
        assertNotNull(b.tick(senses(2, reach = player), instant).attack)
        // And a wind-up in progress is forgotten.
        val c = brain()
        assertTrue(c.tick(senses(1, reach = player), rules).windingUp)
        c.reset()
        assertFalse(c.windingUp())
    }

    // --- hearing and sight ---

    @Test
    fun `a noise is loudest at its source and gone at its edge, and walls shrink its reach`() {
        assertEquals(1.0, ArchiveHunterBrain.loudness(0.0, 10.0, 1.0, 0, 0.6))
        assertEquals(0.5, ArchiveHunterBrain.loudness(5.0, 10.0, 1.0, 0, 0.6), 1e-9)
        assertEquals(0.0, ArchiveHunterBrain.loudness(10.0, 10.0, 1.0, 0, 0.6))
        assertEquals(0.0, ArchiveHunterBrain.loudness(7.0, 10.0, 1.0, 1, 0.6))
        assertTrue(ArchiveHunterBrain.loudness(5.0, 10.0, 1.0, 1, 0.6) < ArchiveHunterBrain.loudness(5.0, 10.0, 1.0, 0, 0.6))
        assertTrue(ArchiveHunterBrain.loudness(12.0, 10.0, 2.0, 0, 0.6) > 0.0)
    }

    @Test
    fun `it sees within its cone and range, less far when the player sneaks`() {
        // Facing +z (yaw 0): a player straight ahead is 0 degrees off, one to its side 90, one behind 180.
        assertEquals(0.0, ArchiveHunterBrain.angleOff(0.0, 0.0, 5.0), 1e-9)
        assertEquals(90.0, ArchiveHunterBrain.angleOff(0.0, -5.0, 0.0), 1e-9)
        assertEquals(180.0, ArchiveHunterBrain.angleOff(0.0, 0.0, -5.0), 1e-9)
        // Yaw 90 looks to -x.
        assertEquals(0.0, ArchiveHunterBrain.angleOff(90.0, -5.0, 0.0), 1e-9)
        assertTrue(ArchiveHunterBrain.inSight(rules, 4.0, false, 20.0))
        assertFalse(ArchiveHunterBrain.inSight(rules, 4.0, false, 60.0))
        assertFalse(ArchiveHunterBrain.inSight(rules, 10.0, false, 0.0))
        assertTrue(ArchiveHunterBrain.inSight(rules, 2.0, true, 0.0))
        assertFalse(ArchiveHunterBrain.inSight(rules, 5.0, true, 0.0))
    }

    @Test
    fun `the jar's two clouds are anchors of the map, and a missing list reads as the defaults`() {
        val data = Ch2L3Data.parse(emptyMap(), Ch2L3Files.readAllBundled())
        assertEquals(emptyList(), data.problems)
        assertEquals(Ch2L3Level.DEFAULT_CLOUDS, data.level.clouds)
        for (cloud in data.level.clouds) assertNotNull(data.anchors.point(cloud), cloud)
        assertEquals(Ch2L3Level.DEFAULT_CLOUDS, Ch2L3Level.parse(JsonParser.parseString("{}").asJsonObject).level.clouds)
        val custom = Ch2L3Level.parse(JsonParser.parseString("""{"clouds": ["a"]}""").asJsonObject)
        assertEquals(listOf("a"), custom.level.clouds)
        val missing = Ch2L3Data.parse(mapOf(Ch2L3Files.LEVEL to """{"clouds": ["cloud_nowhere"]}"""), Ch2L3Files.readAllBundled())
        assertTrue(missing.problems.any { "cloud_nowhere" in it })
    }
}
