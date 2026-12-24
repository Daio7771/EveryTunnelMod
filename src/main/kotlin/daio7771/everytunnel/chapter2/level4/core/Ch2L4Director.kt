package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.common.core.level.Position
import daio7771.everytunnel.common.util.JsonFields
import java.util.UUID
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * How the director of Chapter 2's Level 4 behaves at the Loading Dock (`level.json` `director`). He is blind but for three or four blocks: his radar is **noise**
 * (the player's steps, the crane's horn, a container landing). Every number is a placeholder to tune in the test. Speeds are in blocks a second (a player walks at about 4.3
 * and sprints at about 5.6); times in seconds.
 *
 * - He hears what the level's noises carry to him: a noise reaches `radius * hearing`, walls between him and it take [wallMuffle] of that off each ([Ch2L4DirectorBrain.loudness]);
 *   loud enough ([chaseLoudness]) and he is hunting (the chainsaw revs), else he goes to see ([investigateSpeed]). Every hit he takes makes him hear a little better
 *   ([escalateLoudness]) and run a little faster ([escalateSpeed]).
 * - He sees a player only within [sightRange] and in front of him ([fovDegrees]).
 * - Neither sense reaches the control cabin's box ([isSafe]): whoever is inside is safe, and a noise made inside is not heard.
 * - In [attackRange] he raises the saw for [windupSeconds] (never in the [graceSeconds] after he comes in or wakes from a stun) and, if the player is still within [hitRange]
 *   when it ends, cuts them: one cut kills. The player can run out of reach during the wind-up.
 * - A container landing on him ([Ch2L4Crane]) stuns him for [stunSeconds] (he cannot move or hear); the [HITS_TO_FALL]th knocks him down for good.
 * - The run ([runGraceSeconds]): after the manager's scene he hunts the player from the office to the cabin, and cannot cut for [runGraceSeconds] (enough to get round the desk).
 * - Between noises he patrols the dock's patrol points ([patrolPauseSeconds] at each); coming in he stands [enterPauseSeconds] at the door, listening.
 */
data class Ch2L4DirectorRules(
    val hearing: Double,
    val wallMuffle: Double,
    val chaseLoudness: Double,
    val sightRange: Double,
    val fovDegrees: Double,
    val attackRange: Double,
    val hitRange: Double,
    val windupSeconds: Double,
    val enterSpeed: Double,
    val investigateSpeed: Double,
    val chaseSpeed: Double,
    val lostSeconds: Double,
    val searchSeconds: Double,
    val stunSeconds: Double,
    val hornRadius: Double,
    val hornCooldownSeconds: Double,
    val dropWarningSeconds: Double,
    val dropCooldownSeconds: Double,
    val entranceSeconds: Double,
    val enterPauseSeconds: Double = 2.0,
    val graceSeconds: Double = 3.0,
    val patrolPauseSeconds: Double = 3.0,
    val escalateSpeed: Double = 0.3,
    val escalateLoudness: Double = 0.1,
    val runGraceSeconds: Double = 2.5,
    /** The control cabin's box (world coordinates, x and z from-to, and the floor's y): nothing in it is sensed. Empty (x1 <= x0) for none. */
    val safeX0: Double = 0.0,
    val safeZ0: Double = 0.0,
    val safeX1: Double = 0.0,
    val safeZ1: Double = 0.0,
    val safeY0: Double = 0.0,
) {
    /** [at] is inside the safe box (the control cabin). */
    fun isSafe(at: Position): Boolean =
        safeX1 > safeX0 && safeZ1 > safeZ0 && at.x in safeX0..safeX1 && at.z in safeZ0..safeZ1 && at.y >= safeY0

    companion object {
        /** How many containers bring him down. */
        const val HITS_TO_FALL = 3

        val DEFAULT = Ch2L4DirectorRules(
            hearing = 1.6, wallMuffle = 0.6, chaseLoudness = 0.5, sightRange = 3.5, fovDegrees = 140.0,
            attackRange = 2.6, hitRange = 3.2, windupSeconds = 0.8,
            enterSpeed = 2.4, investigateSpeed = 3.4, chaseSpeed = 4.6,
            lostSeconds = 4.0, searchSeconds = 5.0, stunSeconds = 4.0,
            hornRadius = 70.0, hornCooldownSeconds = 8.0, dropWarningSeconds = 2.0, dropCooldownSeconds = 10.0, entranceSeconds = 5.0,
        )

        /** Reads `director` of the file's top object [top] (absent: the defaults); a bad value is reported and replaced by its default. */
        fun parse(top: JsonFields): Ch2L4DirectorRules {
            val d = DEFAULT
            if (!top.has("director")) return d
            val f = top.child("director")
            val rules = Ch2L4DirectorRules(
                hearing = f.double("hearing", d.hearing, min = 0.1, max = 5.0),
                wallMuffle = f.double("wall_muffle", d.wallMuffle, min = 0.0, max = 1.0),
                chaseLoudness = f.double("chase_loudness", d.chaseLoudness, min = 0.0, max = 1.0),
                sightRange = f.double("sight_range", d.sightRange, min = 0.0, max = 30.0),
                fovDegrees = f.double("fov_degrees", d.fovDegrees, min = 10.0, max = 360.0),
                attackRange = f.double("attack_range", d.attackRange, min = 0.5, max = 6.0),
                hitRange = f.double("hit_range", d.hitRange, min = 0.5, max = 8.0),
                windupSeconds = f.double("windup_seconds", d.windupSeconds, min = 0.0, max = 5.0),
                enterSpeed = f.double("enter_speed", d.enterSpeed, min = 0.5, max = 10.0),
                investigateSpeed = f.double("investigate_speed", d.investigateSpeed, min = 0.5, max = 10.0),
                chaseSpeed = f.double("chase_speed", d.chaseSpeed, min = 0.5, max = 10.0),
                lostSeconds = f.double("lost_seconds", d.lostSeconds, min = 0.0, max = 60.0),
                searchSeconds = f.double("search_seconds", d.searchSeconds, min = 0.0, max = 60.0),
                stunSeconds = f.double("stun_seconds", d.stunSeconds, min = 1.0, max = 60.0),
                hornRadius = f.double("horn_radius", d.hornRadius, min = 5.0, max = 200.0),
                hornCooldownSeconds = f.double("horn_cooldown_seconds", d.hornCooldownSeconds, min = 0.0, max = 120.0),
                dropWarningSeconds = f.double("drop_warning_seconds", d.dropWarningSeconds, min = 0.5, max = 10.0),
                dropCooldownSeconds = f.double("drop_cooldown_seconds", d.dropCooldownSeconds, min = 0.0, max = 120.0),
                entranceSeconds = f.double("entrance_seconds", d.entranceSeconds, min = 1.0, max = 30.0),
                enterPauseSeconds = f.double("enter_pause_seconds", d.enterPauseSeconds, min = 0.0, max = 30.0),
                graceSeconds = f.double("grace_seconds", d.graceSeconds, min = 0.0, max = 30.0),
                patrolPauseSeconds = f.double("patrol_pause_seconds", d.patrolPauseSeconds, min = 0.0, max = 60.0),
                escalateSpeed = f.double("escalate_speed", d.escalateSpeed, min = 0.0, max = 3.0),
                escalateLoudness = f.double("escalate_loudness", d.escalateLoudness, min = 0.0, max = 0.3),
                runGraceSeconds = f.double("run_grace_seconds", d.runGraceSeconds, min = 0.0, max = 30.0),
                safeX0 = f.double("safe_x0", d.safeX0, min = -3.0e7, max = 3.0e7),
                safeZ0 = f.double("safe_z0", d.safeZ0, min = -3.0e7, max = 3.0e7),
                safeX1 = f.double("safe_x1", d.safeX1, min = -3.0e7, max = 3.0e7),
                safeZ1 = f.double("safe_z1", d.safeZ1, min = -3.0e7, max = 3.0e7),
                safeY0 = f.double("safe_y0", d.safeY0, min = -2048.0, max = 2048.0),
            )
            f.reportUnknownKeys()
            return rules
        }
    }
}

/**
 * The director's mind (plain Kotlin, unit tested): every tick it is given what he senses ([Senses]) and answers what he does ([Decision]); the entity only walks, turns and
 * animates as told. States: [State.ENTER] (coming in through the door to the crane's hook), [State.IDLE] (standing, listening: only without patrol points),
 * [State.PATROL] (walking the dock from point to point), [State.INVESTIGATE] (going to a noise), [State.CHASE] (hunting: the saw revs), [State.SEARCH] (arrived where he was
 * going: looking round), [State.STUNNED] (a container has landed on him) and [State.DOWN] (for good).
 */
class Ch2L4DirectorBrain {

    enum class State { ENTER, IDLE, PATROL, INVESTIGATE, CHASE, SEARCH, STUNNED, DOWN }

    /** A noise he can hear: where, and how loud it is to him from 0 (at the edge of its reach) to 1 (on top of it). */
    data class Heard(val at: Position, val loudness: Double)

    /** A player who can be seen or reached. */
    data class Player(val id: UUID, val at: Position)

    /**
     * What he senses this tick. [seen]: in his short sight; [inReach]: within the saw's reach ([Ch2L4DirectorRules.attackRange]) with a clear line, which starts a cut;
     * [inHit]: within the blow's reach ([Ch2L4DirectorRules.hitRange]), which decides whether it lands; [pathEnded]: his navigation has no path to walk (the brain
     * decides he has arrived by distance, and by this only when the path ended and some ticks have passed).
     */
    data class Senses(
        val now: Long, val here: Position, val heard: List<Heard>, val seen: Player?, val inReach: Player?, val inHit: Player?, val pathEnded: Boolean,
    )

    /**
     * What he does: his [state], where he goes ([target]) at [speed] blocks a second (0: stands), whether the saw is [revving], whether he is [windingUp] a cut, and
     * the player he [attack]s this tick (killed).
     */
    data class Decision(val state: State, val target: Position?, val speed: Double, val revving: Boolean, val windingUp: Boolean, val attack: UUID?)

    var state: State = State.IDLE
        private set

    /** How many containers have struck him; the rest of the fight keeps this in the player's counters, this is the mind's own copy. */
    var hits = 0
        private set

    private var target: Position? = null
    private var stateSince = 0L
    private var stunUntil = 0L
    private var lastSensed = 0L
    private var windupUntil = -1L
    private var windupTarget: UUID? = null
    private var windupAt: Position? = null
    private var graceUntil = 0L
    private var searchFor = 0L
    private var hook: Position? = null
    private var patrol: List<Position> = emptyList()
    private var patrolIdx = 0
    private var patrolNext = -1

    /**
     * Starts the entrance: he stands a moment, then walks to [to] (the crane's hook) and looks round, then goes on his [patrol] points. [graceTicks]: for that long
     * after the start he cannot cut.
     */
    fun begin(now: Long, to: Position, hits: Int = 0, patrol: List<Position> = emptyList(), graceTicks: Long = 0L) {
        this.hits = hits.coerceIn(0, Ch2L4DirectorRules.HITS_TO_FALL)
        this.patrol = patrol
        patrolIdx = 0
        patrolNext = -1
        hook = to
        windupUntil = -1L
        windupTarget = null
        graceUntil = now + graceTicks
        if (this.hits >= Ch2L4DirectorRules.HITS_TO_FALL) {
            enter(State.DOWN, now, null)
        } else {
            enter(State.ENTER, now, to)
        }
    }

    /**
     * Starts the run: he hunts [at] at once (the chase's speed, the saw revving), without the entrance's pause, and cannot cut for [graceTicks]. After he loses the
     * player (the cabin's box hides them) he goes on his [patrol] as in the rest of the fight; [hook] is the crane's hook, as in [begin].
     */
    fun hunt(now: Long, at: Position, hook: Position, hits: Int = 0, patrol: List<Position> = emptyList(), graceTicks: Long = 0L) {
        this.hits = hits.coerceIn(0, Ch2L4DirectorRules.HITS_TO_FALL - 1)
        this.patrol = patrol
        patrolIdx = 0
        patrolNext = -1
        this.hook = hook
        windupUntil = -1L
        windupTarget = null
        graceUntil = now + graceTicks
        lastSensed = now
        enter(State.CHASE, now, at)
    }

    private fun enter(next: State, now: Long, at: Position?) {
        state = next
        stateSince = now
        target = at
        if (next != State.CHASE) windupUntil = -1L
        if (next == State.CHASE || next == State.INVESTIGATE) patrolNext = -1
    }

    /** He can take a hit from a container now (not stunned, not down). */
    fun canBeStruck(): Boolean = state != State.STUNNED && state != State.DOWN

    /**
     * A container has landed on him: stunned for [stunTicks]; the last of [Ch2L4DirectorRules.HITS_TO_FALL] knocks him down instead. Returns the hits so far.
     */
    fun struck(now: Long, stunTicks: Long): Int {
        if (!canBeStruck()) return hits
        hits++
        if (hits >= Ch2L4DirectorRules.HITS_TO_FALL) {
            enter(State.DOWN, now, null)
        } else {
            stunUntil = now + stunTicks
            enter(State.STUNNED, now, null)
        }
        return hits
    }

    fun staggered(now: Long): Boolean = state == State.STUNNED && now < stunUntil

    /** He has reached his [target]: near it, or, when his path ended and a few ticks have passed (it may be unreachable), as good as. */
    private fun arrived(s: Senses, since: Long = stateSince): Boolean {
        val t = target ?: return true
        return horizontal(s.here, t) <= ARRIVE_DISTANCE || (s.pathEnded && s.now - since >= PATH_GRACE_TICKS)
    }

    private fun look(now: Long, ticks: Long, here: Position?): Decision {
        searchFor = ticks
        enter(State.SEARCH, now, here)
        return Decision(State.SEARCH, null, 0.0, false, false, null)
    }

    /** Goes to patrol point [index]. */
    private fun patrolTo(now: Long, index: Int, rules: Ch2L4DirectorRules): Decision {
        patrolIdx = index
        enter(State.PATROL, now, patrol[index])
        return Decision(State.PATROL, patrol[index], rules.enterSpeed, false, false, null)
    }

    /** After a stun: he walks off to the patrol point farthest from the hook (a new horn is needed to bring him back); without patrol points he looks round. */
    private fun flee(now: Long, here: Position, rules: Ch2L4DirectorRules) {
        val from = hook
        if (patrol.isEmpty() || from == null) {
            look(now, ticks(rules.searchSeconds), here)
            return
        }
        patrolTo(now, patrol.indices.maxByOrNull { horizontal(patrol[it], from) } ?: 0, rules)
    }

    fun tick(s: Senses, rules: Ch2L4DirectorRules): Decision {
        val now = s.now
        when (state) {
            State.DOWN -> return Decision(State.DOWN, null, 0.0, false, false, null)
            State.STUNNED -> {
                if (now < stunUntil) return Decision(State.STUNNED, null, 0.0, false, false, null)
                // Shaken, he walks away from the hook; he cannot cut for a while.
                lastSensed = now
                graceUntil = now + ticks(rules.graceSeconds)
                flee(now, s.here, rules)
            }
            else -> Unit
        }

        // The cabin's box is safe: what is in it is neither heard nor seen nor cut.
        val heard = s.heard.filter { !rules.isSafe(it.at) }
        val seen = s.seen?.takeIf { !rules.isSafe(it.at) }
        val inReach = s.inReach?.takeIf { !rules.isSafe(it.at) }
        val inHit = s.inHit?.takeIf { !rules.isSafe(it.at) }
        val chaseLoudness = (rules.chaseLoudness - rules.escalateLoudness * hits).coerceAtLeast(MIN_CHASE_LOUDNESS)
        val chaseSpeed = rules.chaseSpeed + rules.escalateSpeed * hits

        // Something to sense: the loudest noise, or a player in his short sight. Every noise keeps a hunt on its source.
        val loud = heard.maxByOrNull { it.loudness }
        val sensed: Position? = when {
            seen != null -> seen.at
            loud != null && loud.loudness >= chaseLoudness -> loud.at
            else -> null
        }
        if (sensed != null) {
            lastSensed = now
            if (state != State.CHASE) enter(State.CHASE, now, sensed) else target = sensed
        } else if (loud != null) {
            lastSensed = now
            if (state == State.CHASE) target = loud.at
            else if (state != State.INVESTIGATE || target != loud.at) enter(State.INVESTIGATE, now, loud.at)
        }

        // The cut: raise the saw in reach (not coming in, not in the grace), and strike when the wind-up ends if they are still within hit range.
        if (now >= graceUntil && state != State.ENTER && inReach != null && windupUntil < 0) {
            windupUntil = now + ticks(rules.windupSeconds)
            windupTarget = inReach.id
            windupAt = inReach.at
            if (state != State.CHASE) enter(State.CHASE, now, inReach.at)
        }
        if (windupUntil >= 0) {
            if (inReach != null && inReach.id == windupTarget) windupAt = inReach.at
            if (now < windupUntil) return Decision(State.CHASE, windupAt, 0.0, true, true, null)
            val victim = windupTarget
            windupUntil = -1L
            windupTarget = null
            if (victim != null && inHit != null && inHit.id == victim) return Decision(State.CHASE, inHit.at, 0.0, true, false, victim)
        }

        // Where he goes from here.
        return when (state) {
            State.ENTER -> when {
                now - stateSince < ticks(rules.enterPauseSeconds) -> Decision(State.ENTER, null, 0.0, false, false, null)
                arrived(s, stateSince + ticks(rules.enterPauseSeconds)) || now >= stateSince + ticks(rules.entranceSeconds * 6) -> look(now, ticks(rules.searchSeconds), s.here)
                else -> Decision(State.ENTER, target, rules.enterSpeed, false, false, null)
            }
            State.CHASE -> {
                if (now - lastSensed >= ticks(rules.lostSeconds) && (arrived(s) || sensed == null)) {
                    look(now, ticks(rules.searchSeconds), s.here)
                } else {
                    Decision(State.CHASE, target, chaseSpeed, true, false, null)
                }
            }
            State.INVESTIGATE -> {
                if (arrived(s)) look(now, ticks(rules.searchSeconds), s.here)
                else Decision(State.INVESTIGATE, target, rules.investigateSpeed, false, false, null)
            }
            State.PATROL -> {
                if (arrived(s)) {
                    patrolNext = (patrolIdx + 1) % patrol.size
                    look(now, ticks(rules.patrolPauseSeconds), s.here)
                } else {
                    Decision(State.PATROL, target, rules.enterSpeed, false, false, null)
                }
            }
            State.SEARCH -> {
                if (now - stateSince < searchFor) {
                    Decision(State.SEARCH, null, 0.0, false, false, null)
                } else if (patrol.isEmpty()) {
                    enter(State.IDLE, now, null)
                    Decision(State.IDLE, null, 0.0, false, false, null)
                } else {
                    // Back to his rounds: the point after the one he stood at, or the nearest if a noise took him away.
                    val next = if (patrolNext >= 0) patrolNext else patrol.indices.minByOrNull { horizontal(patrol[it], s.here) } ?: 0
                    patrolNext = -1
                    patrolTo(now, next, rules)
                }
            }
            else -> Decision(State.IDLE, null, 0.0, false, false, null)
        }
    }

    companion object {
        /** He has arrived within this many blocks of his target; or after [PATH_GRACE_TICKS] in a state with his path ended. */
        const val ARRIVE_DISTANCE = 1.5
        const val PATH_GRACE_TICKS = 10L

        /** The escalation never makes him hunt on less than this loudness. */
        const val MIN_CHASE_LOUDNESS = 0.2

        fun ticks(seconds: Double): Long = (seconds * 20.0).toLong()

        /**
         * How loud a noise of [noiseRadius] blocks is from [distance] to a listener with [hearing] (a multiplier of the radius), with [walls] solid blocks between: 0 (out of reach) to 1.
         * Each wall takes [muffle] of the reach off (reach * muffle^walls).
         */
        fun loudness(distance: Double, noiseRadius: Double, hearing: Double, walls: Int, muffle: Double): Double {
            val reach = noiseRadius * hearing * muffle.pow(walls)
            if (reach <= 0.0 || distance >= reach) return 0.0
            return 1.0 - distance / reach
        }

        /** He sees a player at [distance] blocks, [angleOffDegrees] off the way he faces. */
        fun inSight(rules: Ch2L4DirectorRules, distance: Double, angleOffDegrees: Double): Boolean =
            distance <= rules.sightRange && abs(angleOffDegrees) <= rules.fovDegrees / 2.0

        /** The angle between the way he faces ([yawDegrees], Minecraft's: 0 faces +z) and the direction to (dx, dz), in -180..180. */
        fun angleOff(yawDegrees: Double, dx: Double, dz: Double): Double {
            val toward = Math.toDegrees(atan2(-dx, dz))
            var off = (toward - yawDegrees) % 360.0
            if (off > 180.0) off -= 360.0
            if (off < -180.0) off += 360.0
            return off
        }

        fun horizontal(a: Position, b: Position): Double = hypot(a.x - b.x, a.z - b.z)
    }
}

/**
 * The crane's container (plain Kotlin): where it lands and how it falls. It hangs from the hook ([Ch2L4Props.HOOK]); the player drops it from the panel, after a short warning
 * (the chain paying out); it falls [GRAVITY] blocks a tick squared and lands on a square of [HALF_SIDE] round the hook's middle: whoever stands on it is struck.
 */
object Ch2L4Crane {

    /** Half the side of the container's footprint, as a number of blocks round the middle block (5 x 5). */
    const val HALF_SIDE = 2

    /** The height the container is let go at, above the floor (blocks, the bottom of its lowest block). */
    const val RELEASE_HEIGHT = 9

    /** Its height in blocks (a 5 x 2 x 5 pile of the container's blocks). */
    const val HEIGHT = 2

    /** Blocks a tick squared. */
    const val GRAVITY = 0.05

    /** Where the bottom of the container is [ticksFalling] ticks after it is let go, in blocks above the floor (never below it). */
    fun bottomAt(ticksFalling: Int): Double = (RELEASE_HEIGHT - GRAVITY * ticksFalling * ticksFalling).coerceAtLeast(0.0)

    /** The tick (after letting go) it lands on. */
    fun landingTick(): Int = ceil(sqrt(RELEASE_HEIGHT / GRAVITY)).toInt()

    /**
     * [at] is struck by the container landing round [hook]: within the footprint (plus [margin] blocks: he is wide, and the container too) horizontally, and not
     * more than [heightBand] blocks above or below the hook's floor.
     */
    fun lands(hook: Position, at: Position, margin: Double = 0.6, heightBand: Double = 2.5): Boolean =
        abs(at.x - hook.x) <= HALF_SIDE + 0.5 + margin && abs(at.z - hook.z) <= HALF_SIDE + 0.5 + margin && abs(at.y - hook.y) <= heightBand
}
