package daio7771.everytunnel.chapter2.level4.core

import com.google.gson.JsonParser
import daio7771.everytunnel.chapter2.level4.core.Ch2L4DirectorBrain.Decision
import daio7771.everytunnel.chapter2.level4.core.Ch2L4DirectorBrain.Heard
import daio7771.everytunnel.chapter2.level4.core.Ch2L4DirectorBrain.Player
import daio7771.everytunnel.chapter2.level4.core.Ch2L4DirectorBrain.Senses
import daio7771.everytunnel.chapter2.level4.core.Ch2L4DirectorBrain.State
import daio7771.everytunnel.common.core.level.Position
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Director's mind and the crane's container (Phase 4), and the `director` section of `level.json`. */
class Ch2L4DirectorTest {

    private val rules = Ch2L4DirectorRules.DEFAULT
    private val here = Position(0.0, 0.0, 0.0)
    private val hook = Position(10.0, 0.0, 0.0)
    private val somebody = Player(UUID.randomUUID(), Position(30.0, 0.0, 0.0))
    private val patrol = listOf(Position(0.0, 0.0, 20.0), Position(20.0, 0.0, 20.0), Position(40.0, 0.0, 20.0))

    private fun senses(
        now: Long, at: Position = here, heard: List<Heard> = emptyList(), seen: Player? = null, inReach: Player? = null,
        inHit: Player? = inReach, pathEnded: Boolean = false,
    ) = Senses(now, at, heard, seen, inReach, inHit, pathEnded)

    private fun brain(patrolPoints: List<Position> = emptyList(), grace: Long = 0L): Ch2L4DirectorBrain =
        Ch2L4DirectorBrain().also { it.begin(0, hook, patrol = patrolPoints, graceTicks = grace) }

    private val pause = Ch2L4DirectorBrain.ticks(rules.enterPauseSeconds)

    @Test
    fun `he stands a moment, walks to the hook, looks round on arriving and then stands listening`() {
        val b = brain()
        val waiting = b.tick(senses(1), rules)
        assertEquals(State.ENTER, waiting.state)
        assertEquals(0.0, waiting.speed)
        val walking = b.tick(senses(pause + 1), rules)
        assertEquals(State.ENTER, walking.state)
        assertEquals(hook, walking.target)
        assertEquals(rules.enterSpeed, walking.speed)
        // He is still on his way (not "arrived" just because he is not yet pathing).
        assertEquals(State.ENTER, b.tick(senses(pause + 5), rules).state)
        // He reaches the hook.
        val t = pause + 60
        assertEquals(State.SEARCH, b.tick(senses(t, at = hook), rules).state)
        assertEquals(State.IDLE, b.tick(senses(t + Ch2L4DirectorBrain.ticks(rules.searchSeconds), at = hook), rules).state)
    }

    @Test
    fun `a path that ends short of the hook counts as arrived after a few ticks`() {
        val b = brain()
        // Right after his standing moment his path has not started yet: that is not arriving.
        assertEquals(State.ENTER, b.tick(senses(pause + 1, pathEnded = true), rules).state)
        assertEquals(State.SEARCH, b.tick(senses(pause + Ch2L4DirectorBrain.PATH_GRACE_TICKS + 2, pathEnded = true), rules).state)
    }

    @Test
    fun `from standing a noise sends him walking to it, not back to looking`() {
        val b = brain()
        b.tick(senses(pause + 60, at = hook), rules)
        val idleAt = pause + 60 + Ch2L4DirectorBrain.ticks(rules.searchSeconds)
        assertEquals(State.IDLE, b.tick(senses(idleAt, at = hook), rules).state)
        val go = b.tick(senses(idleAt + 1, at = hook, heard = listOf(Heard(somebody.at, 0.2))), rules)
        assertEquals(State.INVESTIGATE, go.state)
        assertEquals(somebody.at, go.target)
        assertTrue(go.speed > 0.0)
        // On his way, far from it, he is still going.
        assertEquals(State.INVESTIGATE, b.tick(senses(idleAt + 2, at = hook), rules).state)
        // Arrived: he looks round.
        assertEquals(State.SEARCH, b.tick(senses(idleAt + 80, at = somebody.at), rules).state)
    }

    @Test
    fun `a loud noise makes him hunt, a faint one only makes him go and look`() {
        val faint = brain().tick(senses(1, heard = listOf(Heard(somebody.at, 0.2))), rules)
        assertEquals(State.INVESTIGATE, faint.state)
        assertEquals(somebody.at, faint.target)
        assertFalse(faint.revving)
        val loud = brain().tick(senses(1, heard = listOf(Heard(somebody.at, 0.9))), rules)
        assertEquals(State.CHASE, loud.state)
        assertTrue(loud.revving)
        assertTrue(loud.speed > faint.speed)
    }

    @Test
    fun `running he is slower than a sprinting player`() {
        assertTrue(rules.chaseSpeed < 5.6)
    }

    @Test
    fun `while he hunts every noise moves his target, even a faint one`() {
        val b = brain()
        b.tick(senses(1, heard = listOf(Heard(somebody.at, 0.9))), rules)
        val moved = Position(5.0, 0.0, 25.0)
        val d = b.tick(senses(5, heard = listOf(Heard(moved, 0.1))), rules)
        assertEquals(State.CHASE, d.state)
        assertEquals(moved, d.target)
        // And a faint noise keeps the hunt from running out.
        assertEquals(State.CHASE, b.tick(senses(5 + Ch2L4DirectorBrain.ticks(rules.lostSeconds) - 1, heard = listOf(Heard(moved, 0.1))), rules).state)
    }

    @Test
    fun `he loses a hunted player a few seconds after the last sign and then searches`() {
        val b = brain()
        assertEquals(State.CHASE, b.tick(senses(1, seen = somebody), rules).state)
        assertEquals(State.CHASE, b.tick(senses(10), rules).state)
        assertEquals(State.SEARCH, b.tick(senses(1 + Ch2L4DirectorBrain.ticks(rules.lostSeconds)), rules).state)
    }

    @Test
    fun `in reach he raises the saw and cuts when it ends only if they are still within the blow`() {
        val b = brain(grace = 0)
        val windup = b.tick(senses(100, seen = somebody, inReach = somebody), rules)
        assertTrue(windup.windingUp)
        assertNull(windup.attack)
        assertEquals(somebody.at, windup.target)
        val end = 100 + Ch2L4DirectorBrain.ticks(rules.windupSeconds)
        assertTrue(b.tick(senses(end - 1, seen = somebody, inReach = somebody), rules).windingUp)
        assertEquals(somebody.id, b.tick(senses(end, seen = somebody, inReach = somebody), rules).attack)

        // They ran out of the blow's reach during the wind-up: no cut.
        val c = brain()
        c.tick(senses(100, seen = somebody, inReach = somebody), rules)
        val missed: Decision = c.tick(senses(end, seen = somebody, inReach = null, inHit = null), rules)
        assertNull(missed.attack)
        assertFalse(missed.windingUp)

        // Beyond the start of the cut but still within the blow: it lands (the blow reaches farther than the saw's raising).
        val d = brain()
        d.tick(senses(100, seen = somebody, inReach = somebody), rules)
        assertEquals(somebody.id, d.tick(senses(end, seen = somebody, inReach = null, inHit = somebody), rules).attack)
    }

    @Test
    fun `he cannot cut in the grace after coming in`() {
        val b = brain(grace = 200)
        assertFalse(b.tick(senses(100, seen = somebody, inReach = somebody), rules).windingUp)
        assertTrue(b.tick(senses(201, seen = somebody, inReach = somebody), rules).windingUp)
    }

    @Test
    fun `nothing in the control cabin is heard or seen or cut`() {
        val safeRules = rules.copy(safeX0 = 0.0, safeZ0 = 0.0, safeX1 = 10.0, safeZ1 = 10.0, safeY0 = 0.0)
        val inside = Player(UUID.randomUUID(), Position(5.0, 1.0, 5.0))
        val outside = Player(UUID.randomUUID(), Position(20.0, 1.0, 5.0))
        assertTrue(safeRules.isSafe(inside.at))
        assertFalse(safeRules.isSafe(outside.at))
        assertFalse(safeRules.isSafe(Position(5.0, -1.0, 5.0)))
        assertFalse(rules.isSafe(inside.at))
        val b = brain(grace = 0)
        val d = b.tick(senses(100, heard = listOf(Heard(inside.at, 1.0)), seen = inside, inReach = inside), safeRules)
        assertEquals(State.ENTER, d.state)
        assertFalse(d.windingUp)
        // The same outside is another matter.
        assertEquals(State.CHASE, brain().tick(senses(100, heard = listOf(Heard(outside.at, 1.0)), seen = outside), safeRules).state)
    }

    @Test
    fun `each hit makes him faster and keener`() {
        val fresh = Ch2L4DirectorBrain().also { it.begin(0, hook, hits = 0) }
        val scarred = Ch2L4DirectorBrain().also { it.begin(0, hook, hits = 2) }
        val a = fresh.tick(senses(1, seen = somebody), rules)
        val b = scarred.tick(senses(1, seen = somebody), rules)
        assertTrue(b.speed > a.speed)
        // A noise too faint for a fresh director to hunt by is enough for the scarred one.
        val between = rules.chaseLoudness - rules.escalateLoudness
        assertEquals(State.INVESTIGATE, Ch2L4DirectorBrain().also { it.begin(0, hook) }.tick(senses(1, heard = listOf(Heard(somebody.at, between))), rules).state)
        assertEquals(State.CHASE, scarred.tick(senses(2, heard = listOf(Heard(somebody.at, between))), rules).state)
    }

    @Test
    fun `on his rounds he walks from point to point and looks round at each`() {
        val b = brain(patrol)
        val t0 = pause + 60
        // Looks round at the hook, then goes off on his rounds: the point nearest to him.
        assertEquals(State.SEARCH, b.tick(senses(t0, at = hook), rules).state)
        val t1 = t0 + Ch2L4DirectorBrain.ticks(rules.searchSeconds)
        val first = b.tick(senses(t1, at = hook), rules)
        assertEquals(State.PATROL, first.state)
        assertEquals(patrol[0], first.target)
        // At the point he stands a few seconds, then goes to the next.
        assertEquals(State.SEARCH, b.tick(senses(t1 + 100, at = patrol[0]), rules).state)
        val t2 = t1 + 100 + Ch2L4DirectorBrain.ticks(rules.patrolPauseSeconds)
        val next = b.tick(senses(t2, at = patrol[0]), rules)
        assertEquals(State.PATROL, next.state)
        assertEquals(patrol[1], next.target)
    }

    @Test
    fun `shaken by a container he walks off to the point farthest from the hook`() {
        val b = brain(patrol)
        val stun = Ch2L4DirectorBrain.ticks(rules.stunSeconds)
        b.struck(100, stun)
        val d = b.tick(senses(100 + stun, at = hook), rules)
        assertEquals(State.PATROL, d.state)
        assertEquals(patrol[2], d.target)
        // And he cannot cut at once.
        assertFalse(b.tick(senses(100 + stun + 5, at = hook, seen = somebody, inReach = somebody), rules).windingUp)
    }

    @Test
    fun `a container stuns him, deaf and still, three bring him down for good`() {
        val b = brain()
        val stun = Ch2L4DirectorBrain.ticks(rules.stunSeconds)
        assertTrue(b.canBeStruck())
        assertEquals(1, b.struck(100, stun))
        assertFalse(b.canBeStruck())
        // Stunned he hears nothing and goes nowhere.
        val deaf = b.tick(senses(101, heard = listOf(Heard(somebody.at, 1.0)), seen = somebody, inReach = somebody), rules)
        assertEquals(State.STUNNED, deaf.state)
        assertEquals(0.0, deaf.speed)
        assertNull(deaf.attack)
        // It wears off into a look round, and he can be struck again.
        assertEquals(State.SEARCH, b.tick(senses(100 + stun), rules).state)
        assertTrue(b.canBeStruck())
        assertEquals(2, b.struck(200 + stun, stun))
        b.tick(senses(200 + 2 * stun), rules)
        assertEquals(3, b.struck(300 + 2 * stun, stun))
        assertEquals(State.DOWN, b.state)
        assertEquals(State.DOWN, b.tick(senses(400 + 3 * stun, heard = listOf(Heard(somebody.at, 1.0))), rules).state)
        assertEquals(3, b.struck(500 + 3 * stun, stun))
    }

    @Test
    fun `he can begin already down, with the hits of a saved game`() {
        val b = Ch2L4DirectorBrain()
        b.begin(0, hook, hits = Ch2L4DirectorRules.HITS_TO_FALL)
        assertEquals(State.DOWN, b.state)
        val two = Ch2L4DirectorBrain().also { it.begin(0, hook, hits = 2) }
        assertEquals(2, two.hits)
        assertEquals(3, two.struck(5, 100))
    }

    @Test
    fun `a noise is quieter far away and through walls and out of reach unheard`() {
        val near = Ch2L4DirectorBrain.loudness(5.0, 30.0, 1.2, 0, 0.6)
        val far = Ch2L4DirectorBrain.loudness(30.0, 30.0, 1.2, 0, 0.6)
        val walled = Ch2L4DirectorBrain.loudness(5.0, 30.0, 1.2, 2, 0.6)
        assertTrue(near > far && far > 0.0)
        assertTrue(walled < near)
        assertEquals(0.0, Ch2L4DirectorBrain.loudness(40.0, 30.0, 1.2, 0, 0.6))
        assertEquals(0.0, Ch2L4DirectorBrain.loudness(1.0, 0.0, 1.2, 0, 0.6))
    }

    @Test
    fun `he sees only close and in front of him`() {
        assertTrue(Ch2L4DirectorBrain.inSight(rules, 3.0, 20.0))
        assertFalse(Ch2L4DirectorBrain.inSight(rules, 6.0, 0.0))
        assertFalse(Ch2L4DirectorBrain.inSight(rules, 2.0, 150.0))
        // Yaw 0 faces +z: something straight ahead is no angle off, to the side is 90.
        assertEquals(0.0, Ch2L4DirectorBrain.angleOff(0.0, 0.0, 5.0), 1e-9)
        assertEquals(90.0, Math.abs(Ch2L4DirectorBrain.angleOff(0.0, 5.0, 0.0)), 1e-9)
        assertEquals(180.0, Math.abs(Ch2L4DirectorBrain.angleOff(0.0, 0.0, -5.0)), 1e-9)
    }

    @Test
    fun `the container falls faster as it goes, lands within a second and strikes what is on its square`() {
        assertEquals(Ch2L4Crane.RELEASE_HEIGHT.toDouble(), Ch2L4Crane.bottomAt(0))
        assertTrue(Ch2L4Crane.bottomAt(5) < Ch2L4Crane.bottomAt(4))
        assertEquals(0.0, Ch2L4Crane.bottomAt(Ch2L4Crane.landingTick()))
        assertEquals(0.0, Ch2L4Crane.bottomAt(Ch2L4Crane.landingTick() + 20))
        assertTrue(Ch2L4Crane.landingTick() in 8..30)
        assertTrue(Ch2L4Crane.lands(hook, Position(hook.x + 1.0, 0.0, hook.z - 1.5)))
        assertFalse(Ch2L4Crane.lands(hook, Position(hook.x + 6.0, 0.0, hook.z)))
        assertFalse(Ch2L4Crane.lands(hook, Position(hook.x, 8.0, hook.z)))
    }

    @Test
    fun `the jar's director section reads without a problem and a bad one is reported`() {
        assertEquals(Ch2L4DirectorRules.DEFAULT.chaseSpeed, Ch2L4Data.parse(emptyMap(), Ch2L4Files.readAllBundled()).level.director.chaseSpeed)
        val bad = Ch2L4Level.parse(JsonParser.parseString("""{"director": {"hearing": 99, "typo": 1}}""").asJsonObject)
        assertEquals(Ch2L4DirectorRules.DEFAULT.hearing, bad.level.director.hearing)
        assertTrue(bad.problems.any { "director.hearing" in it })
        assertTrue(bad.problems.any { "director.typo" in it })
        assertNotNull(Ch2L4Level.DEFAULT.director)
    }

    @Test
    fun `in the run he hunts at once and cannot cut in the grace, then cuts, and loses a player in the cabin`() {
        val b = Ch2L4DirectorBrain()
        val player = Player(UUID.randomUUID(), Position(3.0, 0.0, 0.0))
        b.hunt(0, player.at, hook, graceTicks = grace(rules.runGraceSeconds))
        val first = b.tick(senses(1, seen = player), rules)
        assertEquals(State.CHASE, first.state)
        assertEquals(rules.chaseSpeed, first.speed)
        // In the grace he follows but does not wind up a cut.
        assertFalse(b.tick(senses(10, seen = player, inReach = player), rules).windingUp)
        assertTrue(b.tick(senses(grace(rules.runGraceSeconds) + 2, seen = player, inReach = player), rules).windingUp)
        // A player inside the cabin's box is neither seen nor reached.
        val safeRules = rules.copy(safeX0 = 0.0, safeZ0 = 0.0, safeX1 = 10.0, safeZ1 = 10.0, safeY0 = 0.0)
        val inside = Player(UUID.randomUUID(), Position(5.0, 1.0, 5.0))
        val c = Ch2L4DirectorBrain()
        c.hunt(0, inside.at, hook)
        assertFalse(c.tick(senses(300, seen = inside, inReach = inside), safeRules).windingUp)
    }

    private fun grace(seconds: Double): Long = Ch2L4DirectorBrain.ticks(seconds)

    @Test
    fun `the run's grace is read from level json and checked`() {
        assertEquals(3.0, Ch2L4Data.parse(emptyMap(), Ch2L4Files.readAllBundled()).level.director.runGraceSeconds)
        val bad = Ch2L4Level.parse(JsonParser.parseString("""{"director": {"run_grace_seconds": -1}}""").asJsonObject)
        assertEquals(Ch2L4DirectorRules.DEFAULT.runGraceSeconds, bad.level.director.runGraceSeconds)
        assertTrue(bad.problems.any { "director.run_grace_seconds" in it })
    }
}
