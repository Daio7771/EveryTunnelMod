package daio7771.everytunnel.chapter2.level4.platform

import daio7771.everytunnel.chapter2.level4.core.Ch2L4DirectorBrain
import daio7771.everytunnel.chapter2.level4.core.Ch2L4DirectorRules
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Walk
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.common.core.level.Position
import daio7771.everytunnel.common.systems.NoiseSystem
import net.minecraft.block.BlockState
import net.minecraft.entity.EntityType
import net.minecraft.entity.ai.goal.SwimGoal
import net.minecraft.entity.ai.pathing.PathNodeType
import net.minecraft.entity.attribute.DefaultAttributeContainer
import net.minecraft.entity.attribute.EntityAttributes
import net.minecraft.entity.damage.DamageSource
import net.minecraft.entity.damage.DamageTypes
import net.minecraft.entity.data.DataTracker
import net.minecraft.entity.data.TrackedData
import net.minecraft.entity.data.TrackedDataHandlerRegistry
import net.minecraft.entity.mob.MobEntity
import net.minecraft.entity.mob.PathAwareEntity
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.sound.SoundCategory
import net.minecraft.util.math.BlockPos
import net.minecraft.util.math.MathHelper
import net.minecraft.util.math.Vec3d
import net.minecraft.world.World
import software.bernie.geckolib.animatable.GeoEntity
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache
import software.bernie.geckolib.core.animation.AnimatableManager
import software.bernie.geckolib.core.animation.AnimationController
import software.bernie.geckolib.core.animation.RawAnimation
import software.bernie.geckolib.util.GeckoLibUtil
import kotlin.math.ceil
import kotlin.math.sqrt

/**
 * The Director of Chapter 2's Level 4 (Phase 4): Chapter 1's director in his white mask (`tools/entity/chapter2/dock_director.py`), standing, with a chainsaw.
 * He is **blind**: [Ch2L4DirectorBrain] decides what he does from the noises he hears (the level's `common.systems.NoiseSystem`, muffled by the solid blocks
 * between) and from the player he sees within a few blocks, and this class senses, walks, turns, animates and cuts. One cut kills ([LETHAL_DAMAGE]; the
 * level's death sequence takes it). He cannot be hurt (only `/kill`, the void and the level remove him), is never saved and never despawns.
 * The scene ([Ch2L4Director]) decides when he is there, strikes him with the crane's container ([struck]) and puts him lying at the end.
 * The server picks the animation ([anim]) and the cracks of his mask ([cracks]) and syncs them as tracked data; the client only draws them.
 */
class DockDirectorEntity(type: EntityType<out PathAwareEntity>, world: World) : PathAwareEntity(type, world), GeoEntity {

    /** What he looks like doing (`animation.dock_director.*`). */
    enum class Anim { IDLE, WALK, CHASE, ATTACK, STUNNED, DOWN, LYING, BLINDED, KNEEL, KNEEL_IDLE, POINT, FALL, DEAD, SWING, TALK, LUNGE }

    /** What his saw is doing; the client loops the matching recording where he is (`client.Ch2L4SawSound`). [STRAIN]: raised or cutting. */
    enum class Engine { OFF, IDLE, REV, STRAIN }

    private val animations: AnimatableInstanceCache = GeckoLibUtil.createInstanceCache(this)

    private val brain = Ch2L4DirectorBrain()
    private var rules = Ch2L4DirectorRules.DEFAULT
    private var started = false
    private var goal: Position? = null

    private var stepClock = 0.0
    private var lastX = 0.0
    private var lastZ = 0.0
    private var pathSpeed = 0.0
    private var pathTarget: Position? = null
    private var lastScan = 0L

    /** A scripted walk (the meeting scene): the line, the tick it is at of [walkTicks], and the yaw he turns to at its end over [turnTicks]. */
    private var walk: Ch2L4Walk? = null
    private var walkTick = 0
    private var walkTicks = 1
    private var walkLevel = 0.0
    private var endYaw = 0f
    private var turnTicks = 1
    private var turning: Float? = null

    var anim: Anim
        get() = Anim.entries.getOrElse(dataTracker.get(ANIM)) { Anim.IDLE }
        set(value) {
            if (value != anim) animSince = age
            dataTracker.set(ANIM, value.ordinal)
        }

    private var animSince = 0

    /** His mask breaks as far as it goes (his death's cinematic). */
    fun shatterMask() {
        cracks = MAX_CRACKS
    }

    /** How many containers have struck him (0 to 3): the cracks of his mask. */
    var cracks: Int
        get() = dataTracker.get(CRACKS)
        private set(value) = dataTracker.set(CRACKS, value)

    val state: Ch2L4DirectorBrain.State get() = brain.state

    init {
        setPathfindingPenalty(PathNodeType.WATER, -1.0f)
        setPathfindingPenalty(PathNodeType.WATER_BORDER, -1.0f)
        setStepHeight(1.0f)
    }

    override fun initDataTracker() {
        super.initDataTracker()
        dataTracker.startTracking(ANIM, Anim.IDLE.ordinal)
        dataTracker.startTracking(CRACKS, 0)
        dataTracker.startTracking(WRENCH, false)
        dataTracker.startTracking(ENGINE, Engine.OFF.ordinal)
    }

    override fun initGoals() {
        goalSelector.add(0, SwimGoal(this))
    }

    // --- told by the scene ---------------------------------------------------------------------------

    /**
     * Begins the fight: he stands [Ch2L4DirectorRules.enterPauseSeconds] listening, walks to [to] (the crane's hook), looks round and then goes his rounds through
     * [patrol], with [hits] containers already on him (3: he is lying). He cannot cut for [Ch2L4DirectorRules.graceSeconds]. Server only.
     */
    fun begin(newRules: Ch2L4DirectorRules, to: Position, hits: Int, patrol: List<Position> = emptyList()) {
        rules = newRules
        goal = to
        walk = null
        turning = null
        started = true
        brain.begin(serverNow(), to, hits, patrol, Ch2L4DirectorBrain.ticks(newRules.graceSeconds + newRules.enterPauseSeconds))
        cracks = brain.hits
        lastScan = serverNow()
        if (brain.state == Ch2L4DirectorBrain.State.DOWN) lieDown()
    }

    /**
     * Walks him along [path] (the places, the first where he is now) in [ticks] ticks, at an even pace and facing the way he goes, then turns him to face [yaw] over [turnTicks]
     * ticks. Scripted for the meeting's cinematic: no pathfinding, no senses, he cannot cut; [hunt] or [begin] ends it. Server only.
     */
    fun walkIn(path: List<Position>, ticks: Int, yaw: Float, turnTicks: Int) {
        walk = Ch2L4Walk(path.map { it.x }, path.map { it.z })
        walkLevel = path.first().y
        walkTick = 0
        walkTicks = ticks.coerceAtLeast(1)
        endYaw = yaw
        this.turnTicks = turnTicks.coerceAtLeast(1)
        turning = null
        anim = Anim.WALK
    }

    /** Stands him at [at] facing [yaw], ending any scripted walk. Server only. */
    fun placeAt(at: Position, yaw: Float) {
        walk = null
        turning = null
        stand()
        freeze()
        refreshPositionAndAngles(at.x, at.y, at.z, yaw, 0f)
        faceTowards(yaw)
        anim = Anim.IDLE
    }

    /** Turns his body, head and the last drawn angles to [yaw] at once (a freshly placed model must not show its default angles for a tick). */
    fun faceTowards(yaw: Float) {
        this.yaw = yaw
        bodyYaw = yaw
        headYaw = yaw
        prevYaw = yaw
        prevBodyYaw = yaw
        prevHeadYaw = yaw
    }

    /** One tick of the scripted walk or of the turn that ends it. */
    private fun scripted() {
        val line = walk
        if (line != null) {
            walkTick++
            val fraction = walkTick.toDouble() / walkTicks
            val (px, pz) = line.at(fraction)
            val (dx, dz) = line.heading(fraction)
            val heading = Ch2L4Walk.yawOf(dx, dz)
            refreshPositionAndAngles(px, walkLevel, pz, heading, 0f)
            bodyYaw = heading
            headYaw = heading
            footsteps()
            if (walkTick >= walkTicks) {
                walk = null
                anim = Anim.IDLE
                turning = endYaw
            }
            return
        }
        val goalYaw = turning ?: return
        val step = 90f / turnTicks
        val next = MathHelper.stepUnwrappedAngleTowards(bodyYaw, goalYaw, step)
        yaw = next
        bodyYaw = next
        headYaw = next
        if (Math.abs(MathHelper.wrapDegrees(goalYaw - next)) < 0.5f) turning = null
    }

    /**
     * Begins the run: he hunts the player at [at] at once (the saw revving), cannot cut for [Ch2L4DirectorRules.runGraceSeconds], and afterwards goes his rounds as in [begin]
     * ([hook]: the crane's hook). Server only.
     */
    fun hunt(newRules: Ch2L4DirectorRules, at: Position, hook: Position, patrol: List<Position> = emptyList()) {
        rules = newRules
        goal = hook
        walk = null
        turning = null
        started = true
        brain.hunt(serverNow(), at, hook, 0, patrol, Ch2L4DirectorBrain.ticks(newRules.runGraceSeconds))
        cracks = brain.hits
        lastScan = serverNow()
    }

    /** True if a container landing now would count. */
    fun canBeStruck(): Boolean = started && brain.canBeStruck()

    /** A container has landed on him: stunned, or (the third) down for good. Returns how many it has been. */
    fun struck(): Int {
        val hits = brain.struck(serverNow(), Ch2L4DirectorBrain.ticks(rules.stunSeconds))
        cracks = hits
        stand()
        freeze()
        return hits
    }

    // --- his return (Ch2L4Rematch drives him) ------------------------------------------------------------

    /** What his saw is doing. */
    var engine: Engine
        get() = Engine.entries[dataTracker.get(ENGINE).coerceIn(0, Engine.entries.size - 1)]
        private set(value) = dataTracker.set(ENGINE, value.ordinal)

    /** He has a wrench now instead of the saw. */
    val wrench: Boolean get() = dataTracker.get(WRENCH)

    /** The second fight: the wrench, the mask broken, no mind of his own. Server only. */
    fun arm() {
        dataTracker.set(WRENCH, true)
        cracks = Ch2L4DirectorRules.HITS_TO_FALL
        started = false
        walk = null
        turning = null
    }

    /** One tick of the second fight: walks to [target] (null: stands, facing [look] if given) showing [pose]. Server only. */
    fun drive(target: Position?, speed: Double, pose: Anim, look: Position?, quickTurn: Boolean = false) {
        anim = pose
        if (target != null && speed > 0.0) {
            steerTo(target, speed)
        } else {
            stand()
            freeze()
            look?.let { face(it, if (quickTurn) QUICK_TURN else TURN_PER_TICK) }
        }
        footsteps()
    }

    /** Lies dead where he is, with no fall. Server only. */
    fun lieDead() {
        stand()
        freeze()
        anim = Anim.DEAD
    }

    /** Lies as the crane left him, with no fall (a restart after it). Server only. */
    fun lieStill() {
        lieDown()
        anim = Anim.LYING
    }

    /** A fall that is over becomes its still end: whoever comes back to see him later does not see him fall again. */
    private fun settle() {
        if (age - animSince < FALLEN_TICKS) return
        if (anim == Anim.DOWN) anim = Anim.LYING
        if (anim == Anim.FALL) anim = Anim.DEAD
    }

    private fun lieDown() {
        stand()
        freeze()
        anim = Anim.DOWN
    }

    private fun serverNow(): Long = (world as? ServerWorld)?.server?.ticks?.toLong() ?: 0L

    // --- his mind ---------------------------------------------------------------------------------------

    override fun mobTick() {
        super.mobTick()
        val world = world as? ServerWorld ?: return
        settle()
        if (!started) {
            engine = Engine.OFF
            scripted()
            return
        }
        val now = world.server.ticks.toLong()
        val players = world.players.filter { Ch2L4.active(it) && it.isAlive && !it.isSpectator && squaredDistanceTo(it) < SCAN_RANGE * SCAN_RANGE }

        val ears = Vec3d(x, eyeY, z)
        val heard = NoiseSystem.audibleAt(world.registryKey.value.toString(), x, y, z, now, hearing = rules.hearing, maxAgeTicks = HEARING_WINDOW_TICKS)
            .filter { it.tick >= lastScan }
            .mapNotNull { noise ->
                val source = Vec3d(noise.x, noise.y + 1.0, noise.z)
                val loudness = Ch2L4DirectorBrain.loudness(source.distanceTo(ears), noise.radius, rules.hearing, wallsBetween(source, ears), rules.wallMuffle)
                if (loudness > 0.0) Ch2L4DirectorBrain.Heard(Position(noise.x, noise.y, noise.z), loudness) else null
            }
        lastScan = now

        val seen = players
            .filter { p ->
                val distance = sqrt(squaredDistanceTo(p))
                Ch2L4DirectorBrain.inSight(rules, distance, Ch2L4DirectorBrain.angleOff(headYaw.toDouble(), p.x - x, p.z - z)) && canSee(p)
            }
            .minByOrNull { squaredDistanceTo(it) }
        val reach = players
            .filter { p -> Math.abs(p.y - y) < 2.2 && Ch2L4DirectorBrain.horizontal(Position(x, y, z), Position(p.x, p.y, p.z)) <= rules.hitRange && canSee(p) }
            .minByOrNull { squaredDistanceTo(it) }
        val inReach = reach?.takeIf { Ch2L4DirectorBrain.horizontal(Position(x, y, z), Position(it.x, it.y, it.z)) <= rules.attackRange }

        val here = Position(x, y, z)
        val decision = brain.tick(
            Ch2L4DirectorBrain.Senses(
                now = now, here = here, heard = heard,
                seen = seen?.let { Ch2L4DirectorBrain.Player(it.uuid, Position(it.x, it.y, it.z)) },
                inReach = inReach?.let { Ch2L4DirectorBrain.Player(it.uuid, Position(it.x, it.y, it.z)) },
                inHit = reach?.let { Ch2L4DirectorBrain.Player(it.uuid, Position(it.x, it.y, it.z)) },
                pathEnded = navigation.isIdle,
            ),
            rules,
        )
        act(decision, players, world)
        footsteps()
        engine(decision)
    }

    private fun act(decision: Ch2L4DirectorBrain.Decision, players: List<ServerPlayerEntity>, world: ServerWorld) {
        anim = when {
            decision.windingUp || decision.attack != null -> Anim.ATTACK
            else -> when (decision.state) {
                Ch2L4DirectorBrain.State.ENTER, Ch2L4DirectorBrain.State.INVESTIGATE, Ch2L4DirectorBrain.State.PATROL -> Anim.WALK
                Ch2L4DirectorBrain.State.CHASE -> Anim.CHASE
                Ch2L4DirectorBrain.State.STUNNED -> Anim.STUNNED
                Ch2L4DirectorBrain.State.DOWN -> if (anim == Anim.LYING) Anim.LYING else Anim.DOWN
                Ch2L4DirectorBrain.State.SEARCH, Ch2L4DirectorBrain.State.IDLE -> Anim.IDLE
            }
        }
        val target = decision.target
        when {
            decision.state == Ch2L4DirectorBrain.State.DOWN || decision.state == Ch2L4DirectorBrain.State.STUNNED -> {
                stand()
                freeze()
            }
            decision.windingUp -> {
                stand()
                freeze()
                target?.let { face(it) }
            }
            target != null && decision.speed > 0.0 -> steerTo(target, decision.speed)
            else -> {
                stand()
                // Standing and listening (a search, a pause on his rounds): his head sweeps left and right, so he finds who is a few blocks to the side.
                if (decision.state == Ch2L4DirectorBrain.State.SEARCH || decision.state == Ch2L4DirectorBrain.State.IDLE) sweep()
            }
        }
        val victim = decision.attack?.let { id -> players.firstOrNull { it.uuid == id } } ?: return
        victim.damage(damageSources.mobAttack(this), LETHAL_DAMAGE)
    }

    /**
     * The saw is his radar's twin: it idles while he listens and screams while he hunts, so the player always hears where he is. It strains (higher) while
     * he raises it and cuts: the player hears the cut coming and can run out of its reach.
     */
    private fun engine(decision: Ch2L4DirectorBrain.Decision) {
        engine = when {
            decision.state == Ch2L4DirectorBrain.State.DOWN || decision.state == Ch2L4DirectorBrain.State.STUNNED -> Engine.OFF
            decision.windingUp || decision.attack != null -> Engine.STRAIN
            decision.revving -> Engine.REV
            else -> Engine.IDLE
        }
    }

    // --- moving ---------------------------------------------------------------------------------------------

    private fun steerTo(target: Position, blocksPerSecond: Double) {
        if (target != pathTarget || blocksPerSecond != pathSpeed) {
            pathTarget = target
            pathSpeed = blocksPerSecond
            repath()
        } else if (age % REPATH_TICKS == 0 || navigation.isIdle) {
            repath()
        }
    }

    private fun repath() {
        val target = pathTarget ?: return
        navigation.startMovingTo(target.x, target.y, target.z, multiplier(pathSpeed))
    }

    fun stand() {
        if (!navigation.isIdle) navigation.stop()
        pathTarget = null
    }

    /** Rigid where he is: no momentum left. */
    fun freeze() {
        setVelocity(0.0, velocity.y, 0.0)
        velocityModified = true
    }

    /** Looks to one side and the other, up to [SWEEP_DEGREES] either way from where his body faces, slowly. */
    private fun sweep() {
        val angle = Math.toRadians(bodyYaw + SWEEP_DEGREES * Math.sin(age * SWEEP_SPEED))
        lookControl.lookAt(x - Math.sin(angle) * 5.0, eyeY, z + Math.cos(angle) * 5.0)
    }

    private fun face(target: Position, perTick: Float = TURN_PER_TICK) {
        lookControl.lookAt(target.x, target.y + 1.6, target.z)
        val wanted = (MathHelper.atan2(target.z - z, target.x - x) * MathHelper.DEGREES_PER_RADIAN).toFloat() - 90f
        val turned = MathHelper.stepUnwrappedAngleTowards(bodyYaw, wanted, perTick)
        bodyYaw = turned
        yaw = turned
    }

    private fun multiplier(blocksPerSecond: Double): Double = sqrt(blocksPerSecond / GROUND_FACTOR) / BASE_SPEED

    private fun footsteps() {
        val moved = Math.hypot(x - lastX, z - lastZ)
        lastX = x
        lastZ = z
        if (!isOnGround || moved < MOVING_PER_TICK || (anim != Anim.WALK && anim != Anim.CHASE)) {
            stepClock = 0.0
            return
        }
        val interval = if (anim == Anim.CHASE) CHASE_STEP_TICKS else WALK_STEP_TICKS
        if (stepClock == 0.0) stepClock = interval / 2.0
        stepClock += 1.0
        if (stepClock < interval) return
        stepClock -= interval
        world.playSound(null, x, y, z, Ch2Sounds.CH2L2_GUARD_STEP, SoundCategory.HOSTILE, 1.0f, 0.8f + random.nextFloat() * 0.12f)
    }

    /** How many solid blocks lie between [from] and [to] (counted along the line, at most [MAX_WALLS]), as the muffling of a noise. */
    private fun wallsBetween(from: Vec3d, to: Vec3d): Int {
        val steps = ceil(from.distanceTo(to) * 2.0).toInt().coerceAtLeast(1)
        val seen = HashSet<BlockPos>()
        for (i in 1 until steps) {
            val t = i.toDouble() / steps
            val pos = BlockPos.ofFloored(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t, from.z + (to.z - from.z) * t)
            if (world.getBlockState(pos).isSolidBlock(world, pos)) {
                seen += pos
                if (seen.size >= MAX_WALLS) break
            }
        }
        return seen.size
    }

    override fun playStepSound(pos: BlockPos, state: BlockState) = Unit

    override fun registerControllers(controllers: AnimatableManager.ControllerRegistrar) {
        controllers.add(
            AnimationController(this, "main", TRANSITION_TICKS) { state ->
                // Not eased into: he appears in these, and must not be seen standing for the ticks of a transition.
                state.controller.transitionLength(if (anim == Anim.LUNGE || anim == Anim.LYING || anim == Anim.DEAD) 0 else TRANSITION_TICKS)
                state.setAndContinue(
                    when (anim) {
                        Anim.IDLE -> IDLE
                        Anim.WALK -> WALK
                        Anim.CHASE -> CHASE
                        Anim.ATTACK -> ATTACK
                        Anim.STUNNED -> STUNNED
                        Anim.DOWN -> DOWN
                        Anim.BLINDED -> BLINDED
                        Anim.KNEEL -> KNEEL
                        Anim.POINT -> POINT
                        Anim.SWING -> SWING
                        Anim.LYING -> LYING
                        Anim.KNEEL_IDLE -> KNEEL_IDLE
                        Anim.FALL -> FALL
                        Anim.DEAD -> DEAD
                        Anim.TALK -> TALK
                        Anim.LUNGE -> LUNGE
                    },
                )
            },
        )
    }

    override fun getAnimatableInstanceCache(): AnimatableInstanceCache = animations

    override fun isInvulnerableTo(source: DamageSource): Boolean =
        !source.isOf(DamageTypes.OUT_OF_WORLD) && !source.isOf(DamageTypes.GENERIC_KILL)

    override fun canImmediatelyDespawn(distanceSquared: Double): Boolean = false

    override fun isPersistent(): Boolean = true

    override fun isPushable(): Boolean = false

    companion object {
        private const val MAX_CRACKS = 3

        /** Longer than either of his falls (`down`, `fall`), in ticks. */
        private const val FALLEN_TICKS = 42
        private val ANIM: TrackedData<Int> = DataTracker.registerData(DockDirectorEntity::class.java, TrackedDataHandlerRegistry.INTEGER)
        private val CRACKS: TrackedData<Int> = DataTracker.registerData(DockDirectorEntity::class.java, TrackedDataHandlerRegistry.INTEGER)
        private val WRENCH: TrackedData<Boolean> = DataTracker.registerData(DockDirectorEntity::class.java, TrackedDataHandlerRegistry.BOOLEAN)
        private val ENGINE: TrackedData<Int> = DataTracker.registerData(DockDirectorEntity::class.java, TrackedDataHandlerRegistry.INTEGER)

        /** A cut kills whatever the difficulty or the armor. */
        private const val LETHAL_DAMAGE = 1000f

        private const val BASE_SPEED = 0.3
        /** Blocks a second per (attribute * multiplier)^2 on plain ground (see [ObservantGuardEntity][daio7771.everytunnel.chapter2.level2.platform.ObservantGuardEntity]). */
        private const val GROUND_FACTOR = 44.0
        private const val REPATH_TICKS = 5
        private const val TURN_PER_TICK = 14f
        private const val QUICK_TURN = 45f
        private const val TRANSITION_TICKS = 3
        private const val MOVING_PER_TICK = 0.02
        private const val SCAN_RANGE = 64.0
        private const val HEARING_WINDOW_TICKS = 10L
        private const val MAX_WALLS = 6
        private const val SWEEP_DEGREES = 60.0
        private const val SWEEP_SPEED = 0.09

        /** Half a stride of his walk and chase, in ticks. */
        private const val WALK_STEP_TICKS = 14.0
        private const val CHASE_STEP_TICKS = 9.0

        val IDLE: RawAnimation = RawAnimation.begin().thenLoop("animation.dock_director.idle")
        val WALK: RawAnimation = RawAnimation.begin().thenLoop("animation.dock_director.walk")
        val CHASE: RawAnimation = RawAnimation.begin().thenLoop("animation.dock_director.chase")
        val ATTACK: RawAnimation = RawAnimation.begin().thenPlayAndHold("animation.dock_director.attack")
        val STUNNED: RawAnimation = RawAnimation.begin().thenLoop("animation.dock_director.stunned")
        val DOWN: RawAnimation = RawAnimation.begin().thenPlayAndHold("animation.dock_director.down")
        val BLINDED: RawAnimation = RawAnimation.begin().thenLoop("animation.dock_director.blinded")
        val KNEEL: RawAnimation = RawAnimation.begin().thenPlayAndHold("animation.dock_director.kneel")
        val POINT: RawAnimation = RawAnimation.begin().thenPlayAndHold("animation.dock_director.point")
        val SWING: RawAnimation = RawAnimation.begin().thenPlayAndHold("animation.dock_director.swing")

        val LYING: RawAnimation = RawAnimation.begin().thenPlayAndHold("animation.dock_director.lying")
        val KNEEL_IDLE: RawAnimation = RawAnimation.begin().thenLoop("animation.dock_director.kneel_idle")
        val FALL: RawAnimation = RawAnimation.begin().thenPlayAndHold("animation.dock_director.fall")
        val DEAD: RawAnimation = RawAnimation.begin().thenPlayAndHold("animation.dock_director.dead")
        val TALK: RawAnimation = RawAnimation.begin().thenLoop("animation.dock_director.talk")
        val LUNGE: RawAnimation = RawAnimation.begin().thenPlayAndHold("animation.dock_director.lunge")

        fun createAttributes(): DefaultAttributeContainer.Builder = MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 100.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, BASE_SPEED)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 64.0)
            .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 1.0)
    }
}
