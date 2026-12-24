package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.common.core.level.Position
import daio7771.everytunnel.common.util.JsonFields
import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.random.Random

/**
 * Pale Man 14, the level's last fight (Phase 8): its numbers (`level.json`, `boss`; every one a placeholder to tune), his mind ([Ch2L4BossBrain]), the
 * shells lying round the studio ([Ch2L4Shells]) and the gem on his back ([Ch2L4BossAim]). Plain Kotlin, unit tested; the scene is `platform.Ch2L4Boss`.
 */
data class Ch2L4BossRules(
    /** Blocks a second while he walks at the player. */
    val walkSpeed: Double = 3.0,
    /** Blocks a second of his charge, and how much faster everything goes once [enraged][enrageAt]. */
    val chargeSpeed: Double = 10.0,
    val enrageFactor: Double = 1.3,
    /** Shots in the gem to kill him, and the shot that enrages him. */
    val hits: Int = 8,
    val enrageAt: Int = 4,
    /** Between charges, the warning before one, and the longest one runs. */
    val chargeCooldownSeconds: Double = 4.0,
    val windupSeconds: Double = 1.2,
    val chargeSeconds: Double = 2.5,
    /** Stunned after charging into a pillar; dazed this long after any other end of a charge. */
    val stunSeconds: Double = 4.0,
    val recoverSeconds: Double = 1.0,
    /** His swipe with the player this close, and the warning before it lands. */
    val swipeRange: Double = 2.4,
    val swipeSeconds: Double = 0.7,
    val swipeRecoverSeconds: Double = 1.6,
    /** He cannot attack for this long after the fight begins. */
    val graceSeconds: Double = 3.0,
    /** The gem is in reach of a shot from within this many degrees either side of straight behind him. */
    val gemAngle: Double = 65.0,
    val shotRange: Double = 24.0,
    /** Seconds to load the next shot. */
    val reloadSeconds: Double = 1.2,
    /** Shells lying at once, and how long after one is taken the next one shows. */
    val shellsShown: Int = 3,
    val shellSeconds: Double = 6.0,
) {
    companion object {
        /** Places a shell can lie at (the anchors `studio_shell_<n>`). */
        const val SHELL_SPOTS = 8

        val DEFAULT = Ch2L4BossRules()

        fun parse(top: JsonFields): Ch2L4BossRules {
            val d = DEFAULT
            if (!top.has("boss")) return d
            val f = top.child("boss")
            val rules = Ch2L4BossRules(
                walkSpeed = f.double("walk_speed", d.walkSpeed, min = 0.5, max = 10.0),
                chargeSpeed = f.double("charge_speed", d.chargeSpeed, min = 2.0, max = 20.0),
                enrageFactor = f.double("enrage_factor", d.enrageFactor, min = 1.0, max = 3.0),
                hits = f.double("hits", d.hits.toDouble(), min = 1.0, max = 30.0).toInt(),
                enrageAt = f.double("enrage_at", d.enrageAt.toDouble(), min = 1.0, max = 30.0).toInt(),
                chargeCooldownSeconds = f.double("charge_cooldown_seconds", d.chargeCooldownSeconds, min = 0.5, max = 30.0),
                windupSeconds = f.double("windup_seconds", d.windupSeconds, min = 0.2, max = 5.0),
                chargeSeconds = f.double("charge_seconds", d.chargeSeconds, min = 0.5, max = 10.0),
                stunSeconds = f.double("stun_seconds", d.stunSeconds, min = 0.5, max = 30.0),
                recoverSeconds = f.double("recover_seconds", d.recoverSeconds, min = 0.0, max = 10.0),
                swipeRange = f.double("swipe_range", d.swipeRange, min = 1.0, max = 6.0),
                swipeSeconds = f.double("swipe_seconds", d.swipeSeconds, min = 0.1, max = 5.0),
                swipeRecoverSeconds = f.double("swipe_recover_seconds", d.swipeRecoverSeconds, min = 0.0, max = 10.0),
                graceSeconds = f.double("grace_seconds", d.graceSeconds, min = 0.0, max = 30.0),
                gemAngle = f.double("gem_angle", d.gemAngle, min = 10.0, max = 180.0),
                shotRange = f.double("shot_range", d.shotRange, min = 4.0, max = 64.0),
                reloadSeconds = f.double("reload_seconds", d.reloadSeconds, min = 0.0, max = 10.0),
                shellsShown = f.double("shells_shown", d.shellsShown.toDouble(), min = 1.0, max = SHELL_SPOTS.toDouble()).toInt(),
                shellSeconds = f.double("shell_seconds", d.shellSeconds, min = 0.0, max = 60.0),
            )
            f.reportUnknownKeys()
            return rules
        }

        fun ticks(seconds: Double): Long = (seconds * 20.0).roundToLong()
    }
}

/**
 * What Pale Man 14 does, told each tick how far the player is: he walks at them; every few seconds he stops, roars and charges in a straight line;
 * close by he swipes. A charge that ends in a pillar stuns him, his back to whoever dodged it. Times in ticks.
 */
class Ch2L4BossBrain(private val rules: Ch2L4BossRules) {

    enum class State { WALK, WINDUP, CHARGE, STUNNED, RECOVER, SWIPE, DEAD }

    /** What a shot that met him did. */
    enum class Shot { DEFLECTED, LANDED, ENRAGED, KILLED, TOO_LATE }

    /** [chargeStarted]: the charge's direction is taken now; [strikes]: the swipe lands now (the scene checks the reach). */
    data class Decision(val state: State, val chargeStarted: Boolean = false, val strikes: Boolean = false, val windupStarted: Boolean = false)

    var state = State.WALK
        private set
    var hits = 0
        private set
    val enraged: Boolean get() = hits >= rules.enrageAt

    private var until = 0L
    private var chargeReady = 0L
    private var graceEnds = 0L
    private var charged = false

    /** The fight begins, with [already] shots in the gem (only the skip command's). */
    fun begin(now: Long, already: Int = 0) {
        state = State.WALK
        hits = already
        graceEnds = now + Ch2L4BossRules.ticks(rules.graceSeconds)
        chargeReady = graceEnds
    }

    private fun time(seconds: Double): Long = Ch2L4BossRules.ticks(if (enraged) seconds / rules.enrageFactor else seconds)

    private fun rest(now: Long, state: State, seconds: Double) {
        this.state = state
        until = now + Ch2L4BossRules.ticks(seconds)
    }

    fun tick(now: Long, distance: Double, inSight: Boolean): Decision {
        when (state) {
            State.DEAD -> Unit
            State.WALK -> {
                if (now < graceEnds) return Decision(state)
                if (distance <= rules.swipeRange && inSight) {
                    state = State.SWIPE
                    until = now + time(rules.swipeSeconds)
                } else if (now >= chargeReady && inSight) {
                    state = State.WINDUP
                    until = now + time(rules.windupSeconds)
                    return Decision(state, windupStarted = true)
                }
            }
            State.WINDUP -> if (now >= until) {
                state = State.CHARGE
                until = now + Ch2L4BossRules.ticks(rules.chargeSeconds)
                charged = false
                return Decision(state, chargeStarted = true)
            }
            State.CHARGE -> if (now >= until) endCharge(now, pillar = false)
            State.SWIPE -> if (now >= until) {
                rest(now, State.RECOVER, rules.swipeRecoverSeconds)
                return Decision(state, strikes = true)
            }
            State.STUNNED, State.RECOVER -> if (now >= until) state = State.WALK
        }
        return Decision(state)
    }

    /** True once for each charge that reaches the player: the scene's hit. */
    fun runsInto(): Boolean {
        if (state != State.CHARGE || charged) return false
        charged = true
        return true
    }

    /** The charge is over: into a [pillar] (stunned) or not. */
    fun endCharge(now: Long, pillar: Boolean) {
        if (state != State.CHARGE) return
        chargeReady = now + time(rules.chargeCooldownSeconds) + Ch2L4BossRules.ticks(if (pillar) rules.stunSeconds else rules.recoverSeconds)
        if (pillar) rest(now, State.STUNNED, rules.stunSeconds) else rest(now, State.RECOVER, rules.recoverSeconds)
    }

    /** A shot has met him; [inGem]: from behind, so it is the gem. */
    fun shot(inGem: Boolean): Shot {
        if (state == State.DEAD) return Shot.TOO_LATE
        if (!inGem) return Shot.DEFLECTED
        hits++
        if (hits >= rules.hits) {
            state = State.DEAD
            return Shot.KILLED
        }
        return if (hits == rules.enrageAt) Shot.ENRAGED else Shot.LANDED
    }
}

/**
 * The shells on the studio's floor: [Ch2L4BossRules.shellsShown] lie at once, on different spots; taking one sends for another, which shows
 * [Ch2L4BossRules.shellSeconds] later somewhere else. So there is always one lying or on its way.
 */
class Ch2L4Shells(private val rules: Ch2L4BossRules, private val random: Random = Random.Default) {

    private val lying = LinkedHashSet<Int>()
    private val coming = ArrayList<Long>()

    val shown: Set<Int> get() = lying
    val pending: Int get() = coming.size

    fun begin() {
        lying.clear()
        coming.clear()
        (0 until Ch2L4BossRules.SHELL_SPOTS).shuffled(random).take(rules.shellsShown).forEach { lying += it }
    }

    fun take(spot: Int, now: Long) {
        if (lying.remove(spot)) coming += now + Ch2L4BossRules.ticks(rules.shellSeconds)
    }

    /** The spots a shell has just appeared on. */
    fun tick(now: Long): List<Int> {
        val due = coming.count { it <= now }
        if (due == 0) return emptyList()
        coming.removeAll { it <= now }
        val new = (0 until Ch2L4BossRules.SHELL_SPOTS).filter { it !in lying }.shuffled(random).take(due)
        lying += new
        return new
    }
}

/** Where a shot comes from, against where he faces. */
object Ch2L4BossAim {

    /** True when [shooter] stands within [angle] degrees either side of straight behind a body at [boss] facing [yaw] (Minecraft's). */
    fun atTheGem(boss: Position, yaw: Float, shooter: Position, angle: Double): Boolean {
        val dx = shooter.x - boss.x
        val dz = shooter.z - boss.z
        val length = hypot(dx, dz)
        if (length < 1.0e-6) return false
        val radians = Math.toRadians(yaw.toDouble())
        // His back: the opposite of (-sin yaw, cos yaw).
        val back = (dx * sin(radians) - dz * cos(radians)) / length
        return Math.toDegrees(acos(back.coerceIn(-1.0, 1.0))) <= angle
    }
}
