package daio7771.everytunnel.chapter2.level3.core

import daio7771.everytunnel.common.core.level.Position
import daio7771.everytunnel.common.util.JsonFields
import java.util.UUID
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * A place a hunter stands at when the level starts (F5): [anchor] is the anchor it is put at; [id] names the hunter in the logs. With [afterDoor] (F6,
 * `afterBigDoor`) the hunter is not there until the Big Door is open: it appears when the door opens, or when the level starts with the door already open.
 * With a [patrol] (F5.5, `patrol`: anchor names) it walks the route post, first, post, second, and so on, instead of wandering at random around its post.
 * With [ambush] (F5.5, `ambush`) it lies in wait: it stands still at its post, facing the way the anchor's yaw says, until it hears or sees someone.
 */
data class Ch2L3HunterPost(
    val id: String,
    val anchor: String,
    val afterDoor: Boolean = false,
    val patrol: List<String> = emptyList(),
    val ambush: Boolean = false,
)

/**
 * How the Archives' hunters behave (F5, `level.json` `hunters`). Every number is a placeholder to tune in the test. They wander near their
 * post, hear what the players make (the level's noises: steps, a wrong pillar, the Loot landing) and see within a cone; seeing a player is
 * a chase. Speeds are multipliers of the entity's movement speed (1.0 is about a player's walk). A blow takes [hitFraction] of the
 * player's maximum health (two kill) and throws them back [knockback]; the hunter then stands staggered for [recoverSeconds] (it cannot move or hit),
 * which is the player's time to get away. The blow is announced: first it stands still and raises its weapon for [windupSeconds] (the Archivist's attack
 * animation, `tools/entity/chapter2/archive_hunter.py`, WINDUP), and it lands only if the player is still within reach when that ends, so walking away
 * the moment it lifts the wrench dodges it. The revision after the first test made them slow and dull: short sight, a narrow cone, slower than a
 * walking player, quick to lose them (the maze's hiding places, [Ch2L3HidingRules], are the other way out).
 */
data class Ch2L3HunterRules(
    val posts: List<Ch2L3HunterPost>,
    val wanderRadius: Double,
    val wanderPauseSeconds: Double,
    val hearing: Double,
    val wallMuffle: Double,
    val sightRange: Double,
    val sightRangeSneaking: Double,
    val fovDegrees: Double,
    val alertLoudness: Double,
    val listenSeconds: Double,
    val investigateSeconds: Double,
    val searchSeconds: Double,
    val lostSeconds: Double,
    val attackRange: Double,
    val hitIntervalSeconds: Double,
    val hitFraction: Double,
    val wanderSpeed: Double,
    val investigateSpeed: Double,
    val chaseSpeed: Double,
    val recoverSeconds: Double,
    val knockback: Double,
    val windupSeconds: Double,
) {
    companion object {
        /** The maze's four, each lying in ambush just past a corner of the way; they are not there until the Big Door is open. */
        val DEFAULT_POSTS = listOf(
            Ch2L3HunterPost("maze_1", "hunter_maze_1", afterDoor = true, ambush = true),
            Ch2L3HunterPost("maze_2", "hunter_maze_2", afterDoor = true, ambush = true),
            Ch2L3HunterPost("maze_3", "hunter_maze_3", afterDoor = true, ambush = true),
            Ch2L3HunterPost("maze_4", "hunter_maze_4", afterDoor = true, ambush = true),
            Ch2L3HunterPost("maze_5", "hunter_maze_5", afterDoor = true, ambush = true),
            Ch2L3HunterPost("maze_6", "hunter_maze_6", afterDoor = true, ambush = true),
        )

        val DEFAULT = Ch2L3HunterRules(
            posts = DEFAULT_POSTS, wanderRadius = 8.0, wanderPauseSeconds = 2.5, hearing = 1.15, wallMuffle = 0.5,
            sightRange = 9.0, sightRangeSneaking = 4.5, fovDegrees = 100.0, alertLoudness = 0.6,
            listenSeconds = 1.5, investigateSeconds = 10.0, searchSeconds = 5.0, lostSeconds = 2.0,
            attackRange = 1.7, hitIntervalSeconds = 1.0, hitFraction = 0.5,
            wanderSpeed = 0.35, investigateSpeed = 0.65, chaseSpeed = 0.95,
            recoverSeconds = 2.5, knockback = 1.0, windupSeconds = 0.3,
        )

        /** Reads `hunters` of the file's top object [top] (absent: the defaults); problems go to its list, and a bad value is replaced by its default. */
        fun parse(top: JsonFields): Ch2L3HunterRules {
            val d = DEFAULT
            val problems = top.problems
            if (!top.has("hunters")) return d
            val f = top.child("hunters")
            var posts = d.posts
            if (f.has("posts")) {
                val read = ArrayList<Ch2L3HunterPost>()
                (f.array("posts")?.toList() ?: emptyList()).forEachIndexed { i, e ->
                    if (!e.isJsonObject) {
                        problems += "hunters.posts[$i]: expected an object"
                        return@forEachIndexed
                    }
                    val p = JsonFields(e.asJsonObject, "hunters.posts[$i]", problems)
                    val id = p.requiredString("id")
                    val anchor = p.requiredString("anchor")
                    val afterDoor = p.boolean("afterBigDoor", false)
                    val patrol = p.stringList("patrol")
                    val ambush = p.boolean("ambush", false)
                    p.reportUnknownKeys()
                    if (id == null || anchor == null) return@forEachIndexed
                    if (read.any { it.id == id }) problems += "hunters.posts[$i]: \"$id\" is listed twice" else read += Ch2L3HunterPost(id, anchor, afterDoor, patrol, ambush)
                }
                posts = read
            }
            val rules = Ch2L3HunterRules(
                posts = posts,
                wanderRadius = f.double("wanderRadius", d.wanderRadius, min = 1.0, max = 40.0),
                wanderPauseSeconds = f.double("wanderPauseSeconds", d.wanderPauseSeconds, min = 0.0, max = 30.0),
                hearing = f.double("hearing", d.hearing, min = 0.1, max = 4.0),
                wallMuffle = f.double("wallMuffle", d.wallMuffle, min = 0.05, max = 1.0),
                sightRange = f.double("sightRange", d.sightRange, min = 1.0, max = 48.0),
                sightRangeSneaking = f.double("sightRangeSneaking", d.sightRangeSneaking, min = 1.0, max = 48.0),
                fovDegrees = f.double("fovDegrees", d.fovDegrees, min = 10.0, max = 360.0),
                alertLoudness = f.double("alertLoudness", d.alertLoudness, min = 0.0, max = 1.0),
                listenSeconds = f.double("listenSeconds", d.listenSeconds, min = 0.0, max = 20.0),
                investigateSeconds = f.double("investigateSeconds", d.investigateSeconds, min = 1.0, max = 120.0),
                searchSeconds = f.double("searchSeconds", d.searchSeconds, min = 0.0, max = 60.0),
                lostSeconds = f.double("lostSeconds", d.lostSeconds, min = 0.0, max = 60.0),
                attackRange = f.double("attackRange", d.attackRange, min = 0.5, max = 4.0),
                hitIntervalSeconds = f.double("hitIntervalSeconds", d.hitIntervalSeconds, min = 0.2, max = 10.0),
                hitFraction = f.double("hitFraction", d.hitFraction, min = 0.05, max = 1.0),
                wanderSpeed = f.double("wanderSpeed", d.wanderSpeed, min = 0.1, max = 2.0),
                investigateSpeed = f.double("investigateSpeed", d.investigateSpeed, min = 0.1, max = 2.0),
                chaseSpeed = f.double("chaseSpeed", d.chaseSpeed, min = 0.1, max = 2.0),
                recoverSeconds = f.double("recoverSeconds", d.recoverSeconds, min = 0.0, max = 20.0),
                knockback = f.double("knockback", d.knockback, min = 0.0, max = 3.0),
                windupSeconds = f.double("windupSeconds", d.windupSeconds, min = 0.0, max = 3.0),
            )
            f.reportUnknownKeys()
            return rules
        }
    }
}

/**
 * What an Archives hunter decides, tick by tick (F5). Plain Kotlin; `platform.ArchiveHunterEntity` works out what it hears and sees and acts on the
 * [Decision]. Seeing a player beats everything (a chase); otherwise it follows its ears:
 *
 * - [State.WANDER]: near its post (the caller walks it to random points of [Ch2L3HunterRules.wanderRadius]). A noise: [State.LISTEN] (it stops and turns to
 *   it), or at once [State.INVESTIGATE] if the noise is at least [Ch2L3HunterRules.alertLoudness] loud.
 * - [State.LISTEN]: still for `listenSeconds`, then [State.INVESTIGATE]. A new noise moves the point.
 * - [State.INVESTIGATE]: walks to the latest noise; there (or stuck, or after `investigateSeconds`): [State.SEARCH].
 * - [State.CHASE]: runs to the player it sees, or to where it last saw one; a loud noise moves the point. At the point, stuck, or after `lostSeconds`
 *   of knowing nothing new: [State.SEARCH].
 * - [State.SEARCH]: stands still for `searchSeconds` (any noise: as in WANDER), then [State.RETURN]: walks back to its post and wanders again.
 *
 * A player within [Ch2L3HunterRules.attackRange] gets a blow, whatever it is doing, at most every `hitIntervalSeconds`; that makes it chase. The blow is
 * announced: for `windupSeconds` it stands still facing the player with its weapon raised ([windingUp]), and the blow lands at the end only if the player is
 * still within reach (a miss still costs it the stagger). After the blow it is staggered for `recoverSeconds`: it stands still facing the player (speed 0)
 * and cannot hit, then goes on as before (it chases if it still sees them, otherwise it has lost them).
 */
class ArchiveHunterBrain {

    enum class State { WANDER, LISTEN, INVESTIGATE, CHASE, SEARCH, RETURN }

    /** A noise as it is heard from where the hunter stands (loudness 1 at the source, 0 at the edge of what it hears). */
    data class Heard(val position: Position, val loudness: Double)

    data class Player(val id: UUID, val position: Position)

    /**
     * What it senses this tick. [seen]: a player it sees; [inReach]: a player close enough to hit; [navigationIdle]: its path has ended (arrived, or
     * none), trusted after it has been moving a moment.
     */
    data class Senses(
        val now: Long,
        val position: Position,
        val home: Position,
        val heard: List<Heard> = emptyList(),
        val seen: Player? = null,
        val inReach: Player? = null,
        val navigationIdle: Boolean = false,
    )

    /**
     * What to do: go to [target] at [speed] (a multiplier; 0: stand and face it), or wander when [state] is WANDER (no target). [attack]: the player
     * it hits this tick; [alerted]: the player whose sight just started a chase (the stinger).
     */
    data class Decision(
        val state: State,
        val target: Position?,
        val speed: Double,
        val attack: UUID? = null,
        val alerted: UUID? = null,
        /** It has its weapon raised for a blow that has not landed yet (standing still facing [target]). */
        val windingUp: Boolean = false,
    )

    var state = State.WANDER
        private set
    var target: Position? = null
        private set

    private var since = 0L
    private var lastKnown = 0L
    private var lastHit = Long.MIN_VALUE / 2
    private var staggeredUntil = Long.MIN_VALUE / 2
    private var windUpUntil = Long.MIN_VALUE / 2
    private var windTarget: UUID? = null

    /** It is staggered by its own last blow at [now]. */
    fun staggered(now: Long): Boolean = now < staggeredUntil

    /** It has raised its weapon and the blow has not landed yet. */
    fun windingUp(): Boolean = windTarget != null

    fun reset() {
        state = State.WANDER
        target = null
        since = 0L
        lastKnown = 0L
        lastHit = Long.MIN_VALUE / 2
        staggeredUntil = Long.MIN_VALUE / 2
        windUpUntil = Long.MIN_VALUE / 2
        windTarget = null
    }

    fun tick(s: Senses, rules: Ch2L3HunterRules): Decision {
        var alerted: UUID? = null
        val loudest = s.heard.maxByOrNull { it.loudness }
        val seen = s.seen
        if (seen != null) {
            if (state != State.CHASE) alerted = seen.id
            target = seen.position
            lastKnown = s.now
            enter(State.CHASE, s)
        } else {
            when (state) {
                State.WANDER, State.RETURN, State.SEARCH -> if (loudest != null) hear(loudest, rules, s)
                State.LISTEN -> {
                    if (loudest != null) {
                        target = loudest.position
                        if (loudest.loudness >= rules.alertLoudness) enter(State.INVESTIGATE, s)
                    }
                    if (state == State.LISTEN && s.now - since >= ticks(rules.listenSeconds)) enter(State.INVESTIGATE, s)
                }
                State.INVESTIGATE -> {
                    if (loudest != null) target = loudest.position
                    val t = target
                    if (t == null || arrived(s, t) || stuck(s) || s.now - since >= ticks(rules.investigateSeconds)) enter(State.SEARCH, s)
                }
                State.CHASE -> {
                    if (loudest != null && loudest.loudness >= rules.alertLoudness) {
                        target = loudest.position
                        lastKnown = s.now
                    }
                    val t = target
                    if (t == null || arrived(s, t) || stuck(s) || s.now - lastKnown >= ticks(rules.lostSeconds)) enter(State.SEARCH, s)
                }
            }
        }
        if (state == State.SEARCH && s.now - since >= ticks(rules.searchSeconds)) enter(State.RETURN, s)
        if (state == State.RETURN && (arrived(s, s.home) || stuck(s))) enter(State.WANDER, s)

        var attack: UUID? = null
        val reach = s.inReach
        val swinging = windTarget
        if (swinging != null) {
            // The weapon is up: it keeps facing them; when the wind-up ends the blow lands if they are still within reach (a miss staggers it all the same).
            if (reach != null && reach.id == swinging) target = reach.position
            if (s.now >= windUpUntil) {
                windTarget = null
                staggeredUntil = s.now + ticks(rules.recoverSeconds)
                if (reach != null && reach.id == swinging) attack = swinging
            }
        } else if (reach != null && s.now - lastHit >= ticks(rules.hitIntervalSeconds) && !staggered(s.now)) {
            lastHit = s.now
            if (state != State.CHASE) {
                target = reach.position
                lastKnown = s.now
                enter(State.CHASE, s)
            }
            if (rules.windupSeconds > 0.0) {
                windTarget = reach.id
                windUpUntil = s.now + ticks(rules.windupSeconds)
            } else {
                attack = reach.id
                staggeredUntil = s.now + ticks(rules.recoverSeconds)
            }
        }
        val speed = if (staggered(s.now) || windTarget != null) 0.0 else when (state) {
            State.WANDER, State.RETURN -> rules.wanderSpeed
            State.INVESTIGATE -> rules.investigateSpeed
            State.CHASE -> rules.chaseSpeed
            State.LISTEN, State.SEARCH -> 0.0
        }
        val goal = when (state) {
            State.WANDER -> null
            State.RETURN -> s.home
            else -> target
        }
        return Decision(state, goal, speed, attack, alerted, windTarget != null)
    }

    private fun hear(noise: Heard, rules: Ch2L3HunterRules, s: Senses) {
        target = noise.position
        enter(if (noise.loudness >= rules.alertLoudness) State.INVESTIGATE else State.LISTEN, s)
    }

    private fun enter(next: State, s: Senses) {
        if (next == state) return
        state = next
        since = s.now
        if (next == State.WANDER) target = null
    }

    private fun arrived(s: Senses, point: Position): Boolean = horizontal(s.position, point) <= ARRIVE_DISTANCE && abs(s.position.y - point.y) <= ARRIVE_HEIGHT

    /** The path has ended without arriving, after it had a moment to start. */
    private fun stuck(s: Senses): Boolean = s.navigationIdle && s.now - since >= SETTLE_TICKS

    companion object {
        const val ARRIVE_DISTANCE = 1.5
        const val ARRIVE_HEIGHT = 2.5
        const val SETTLE_TICKS = 10L

        fun ticks(seconds: Double): Long = Math.round(seconds * 20.0)

        fun horizontal(a: Position, b: Position): Double = hypot(a.x - b.x, a.z - b.z)

        /**
         * How loud a noise is to a hunter [distance] away: 1 at the source, 0 at the edge of its [radius] (stretched by [hearing], shrunk by
         * [wallMuffle] for each of [walls] solid blocks between). 0: not heard.
         */
        fun loudness(distance: Double, radius: Double, hearing: Double, walls: Int, wallMuffle: Double): Double {
            var reach = radius * hearing
            repeat(walls) { reach *= wallMuffle }
            if (reach <= 0.0 || distance >= reach) return 0.0
            return 1.0 - distance / reach
        }

        /** How far (degrees, 0 to 180) a thing at ([dx], [dz]) from the hunter is from the way it faces ([yawDegrees], Minecraft's: 0 looks to +z). */
        fun angleOff(yawDegrees: Double, dx: Double, dz: Double): Double {
            val to = Math.toDegrees(atan2(-dx, dz))
            var diff = (to - yawDegrees) % 360.0
            if (diff > 180.0) diff -= 360.0
            if (diff < -180.0) diff += 360.0
            return abs(diff)
        }

        /** Whether a player [distance] away, [angle] degrees off the way the hunter faces, is in its sight (the walls between are the caller's to check). */
        fun inSight(rules: Ch2L3HunterRules, distance: Double, sneaking: Boolean, angle: Double): Boolean =
            distance <= (if (sneaking) rules.sightRangeSneaking else rules.sightRange) && angle <= rules.fovDegrees / 2.0
    }
}
