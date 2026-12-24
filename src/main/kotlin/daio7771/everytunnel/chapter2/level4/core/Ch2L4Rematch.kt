package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.common.util.JsonFields
import daio7771.everytunnel.common.core.level.Position
import kotlin.math.abs

/**
 * The director's return on Dock 2: the numbers of the fight (`level.json`, `rematch`; every one a placeholder to tune), his mind ([Ch2L4RematchBrain])
 * and the places that start it. Plain Kotlin, unit tested; the scene is `platform.Ch2L4Rematch`.
 */
data class Ch2L4RematchRules(
    /** Blocks a second while he comes at the player (weakened: slower than a walk). */
    val chaseSpeed: Double = 3.4,
    /** He raises the wrench with the player this close, and hits if they are still within [hitRange] when it comes down. */
    val attackRange: Double = 2.2,
    val hitRange: Double = 2.9,
    val windupSeconds: Double = 0.9,
    /** After a swing he stands this long. */
    val recoverSeconds: Double = 1.8,
    /** He cannot swing for this long after the fight begins. */
    val graceSeconds: Double = 2.5,
    /** A blast of the extinguisher blinds him this long. */
    val blindSeconds: Double = 2.5,
    /** Blows of the pipe to kill him; one counts only while he is blinded, from behind, and not sooner than [hitCooldownSeconds] after the last. */
    val hits: Int = 6,
    val hitCooldownSeconds: Double = 1.3,
    /** A blow counts only from within this many degrees either side of straight behind him. */
    val backAngle: Double = 65.0,
    /** The extinguisher reaches this far (blocks), within this many degrees either side of where the player looks. */
    val sprayRange: Double = 5.5,
    val sprayAngle: Double = 35.0,
    /** Blasts in one extinguisher. There are [Ch2L4Props.EXTINGUISHERS] on the dock's walls and no more come: twice as many blasts as he needs blows. */
    val charges: Int = 4,
) {
    companion object {
        val DEFAULT = Ch2L4RematchRules()

        fun parse(top: JsonFields): Ch2L4RematchRules {
            val d = DEFAULT
            if (!top.has("rematch")) return d
            val f = top.child("rematch")
            val rules = Ch2L4RematchRules(
                chaseSpeed = f.double("chase_speed", d.chaseSpeed, min = 0.5, max = 10.0),
                attackRange = f.double("attack_range", d.attackRange, min = 0.5, max = 6.0),
                hitRange = f.double("hit_range", d.hitRange, min = 0.5, max = 8.0),
                windupSeconds = f.double("windup_seconds", d.windupSeconds, min = 0.1, max = 5.0),
                recoverSeconds = f.double("recover_seconds", d.recoverSeconds, min = 0.0, max = 10.0),
                graceSeconds = f.double("grace_seconds", d.graceSeconds, min = 0.0, max = 30.0),
                blindSeconds = f.double("blind_seconds", d.blindSeconds, min = 0.5, max = 30.0),
                hits = f.double("hits", d.hits.toDouble(), min = 1.0, max = 30.0).toInt(),
                hitCooldownSeconds = f.double("hit_cooldown_seconds", d.hitCooldownSeconds, min = 0.0, max = 10.0),
                backAngle = f.double("back_angle", d.backAngle, min = 10.0, max = 180.0),
                sprayRange = f.double("spray_range", d.sprayRange, min = 1.0, max = 16.0),
                sprayAngle = f.double("spray_angle", d.sprayAngle, min = 5.0, max = 90.0),
                charges = f.double("charges", d.charges.toDouble(), min = 1.0, max = 20.0).toInt(),
            )
            f.reportUnknownKeys()
            return rules
        }
    }
}

/** What the director does in the second fight: he sees the player always (no hiding here), comes at them and swings; blinded he only stands. */
class Ch2L4RematchBrain(private val rules: Ch2L4RematchRules) {

    enum class State { GRACE, CHASE, WINDUP, RECOVER, BLINDED, FALLEN }

    /** What a tick asks of the body: [strikes] is true on the one tick a swing reaches the player. */
    data class Decision(val state: State, val moves: Boolean, val swingStarted: Boolean = false, val strikes: Boolean = false)

    enum class Blow { NOT_BLINDED, FROM_THE_FRONT, TOO_SOON, LANDED, FINISHED }

    var state = State.GRACE
        private set
    var hits = 0
        private set
    private var until = 0L
    private var lastHit = Long.MIN_VALUE / 2

    /** The fight begins (again) at tick [now]. */
    fun begin(now: Long) {
        state = State.GRACE
        hits = 0
        lastHit = Long.MIN_VALUE / 2
        until = now + ticks(rules.graceSeconds)
    }

    /** A blast reaches him: false if there is nobody left to blind. */
    fun blind(now: Long): Boolean {
        if (state == State.FALLEN) return false
        state = State.BLINDED
        until = now + ticks(rules.blindSeconds)
        return true
    }

    /** A blow of the pipe; [behind]: it comes at his back ([Ch2L4RematchPlaces.atHisBack]). */
    fun struck(now: Long, behind: Boolean): Blow {
        if (state != State.BLINDED) return Blow.NOT_BLINDED
        if (!behind) return Blow.FROM_THE_FRONT
        if (now - lastHit < ticks(rules.hitCooldownSeconds)) return Blow.TOO_SOON
        lastHit = now
        hits++
        if (hits < rules.hits) return Blow.LANDED
        state = State.FALLEN
        return Blow.FINISHED
    }

    /** One tick, with the player [distance] blocks away (flat) and [visible] to him. */
    fun tick(now: Long, distance: Double, visible: Boolean): Decision {
        when (state) {
            State.FALLEN -> return Decision(state, moves = false)
            State.GRACE -> {
                if (now < until) return Decision(state, moves = false)
                state = State.CHASE
            }
            State.BLINDED -> {
                if (now < until) return Decision(state, moves = false)
                // He wipes his eyes before he comes on again.
                state = State.RECOVER
                until = now + ticks(rules.recoverSeconds) / 2
            }
            State.RECOVER -> if (now >= until) state = State.CHASE
            State.WINDUP -> if (now >= until) {
                state = State.RECOVER
                until = now + ticks(rules.recoverSeconds)
                return Decision(state, moves = false, strikes = visible && distance <= rules.hitRange)
            }
            State.CHASE -> Unit
        }
        if (state == State.CHASE && visible && distance <= rules.attackRange) {
            state = State.WINDUP
            until = now + ticks(rules.windupSeconds)
            return Decision(state, moves = false, swingStarted = true)
        }
        return Decision(state, moves = state == State.CHASE)
    }

    companion object {
        fun ticks(seconds: Double): Long = Math.round(seconds * 20.0)
    }
}

/** Where the return happens (the level's plan coordinates moved to the world by the anchors). */
object Ch2L4RematchPlaces {

    /** The player is at the top of the stairs: within this box round the `stairs_top` anchor (which lies on the box's near edge). */
    fun atTheStairs(player: Position, stairs: Position): Boolean =
        abs(player.x - stairs.x) <= 2.0 && player.z - stairs.z >= 0.0 && player.z - stairs.z <= 4.0 && abs(player.y - stairs.y) < 1.5

    /** Where he lunges from for the scare: the middle of the office's doorway, facing west over the landing. */
    fun scareSpot(door: Position): Ch2L4Bodies.Place = Ch2L4Bodies.Place(Position(door.x - 0.5, door.y, door.z), 90f)

    /** Where the player is held for it: where they are, but not nearer to him than this, so that he does not end on top of them. */
    fun scarePlayer(player: Position, spot: Position): Position = Position(minOf(player.x, spot.x - SCARE_ROOM), player.y, player.z)

    private const val SCARE_ROOM = 3.5

    /** An attacker at [attacker] is behind him, standing at [boss] and facing [yaw], within [angle] degrees either side of straight behind. */
    fun atHisBack(boss: Position, yaw: Float, attacker: Position, angle: Double): Boolean = Ch2L4BossAim.atTheGem(boss, yaw, attacker, angle)

    /** A blast from [eyes] looking along [look] (a unit vector) reaches [target] (his middle). */
    fun sprayReaches(rules: Ch2L4RematchRules, eyes: Position, look: Position, target: Position): Boolean {
        val dx = target.x - eyes.x
        val dy = target.y - eyes.y
        val dz = target.z - eyes.z
        val distance = Math.sqrt(dx * dx + dy * dy + dz * dz)
        if (distance > rules.sprayRange) return false
        if (distance < 1.2) return true
        val cos = (dx * look.x + dy * look.y + dz * look.z) / distance
        return cos >= Math.cos(Math.toRadians(rules.sprayAngle))
    }
}
