package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.level3.core.ArchiveHunterBrain
import daio7771.everytunnel.chapter2.level3.core.Ch2L3HunterRules
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.core.level.Position
import daio7771.everytunnel.common.platform.ModItems
import daio7771.everytunnel.common.systems.NoiseSystem
import net.minecraft.entity.EntityType
import net.minecraft.entity.ai.goal.SwimGoal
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
import net.minecraft.util.math.BlockPos
import net.minecraft.util.math.Vec3d
import net.minecraft.world.World
import software.bernie.geckolib.animatable.GeoEntity
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache
import software.bernie.geckolib.core.animation.AnimatableManager
import software.bernie.geckolib.core.animation.AnimationController
import software.bernie.geckolib.core.animation.RawAnimation
import software.bernie.geckolib.util.GeckoLibUtil
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/**
 * A hunter of Chapter 2's Level 3 (F5), standing at one of `level.json` `hunters.posts`. It wanders near its post, hears the level's noises (what the
 * players make walking, a wrong pillar, the Loot landing: `common.systems.NoiseSystem`, muffled by the solid blocks between), sees within a cone and a
 * range, and [ArchiveHunterBrain] decides what it does (listen, walk to a noise, chase, search, hit). A player hidden in one of the maze's hiding
 * places ([Ch2L3Hiding]) is neither seen nor reached unless it stands within `hiding.findDistance`, and what is made there is not heard. A blow takes
 * `hunters.hitFraction` of the player's maximum health (two kill) and throws them back `hunters.knockback`, then it staggers (the brain), lowered directly (vanilla damage would be cut by difficulty and armor); a lethal one goes through vanilla damage so
 * that the death sequence takes it. It cannot be hurt (only `/kill`, the void and the level's wrench, F5.5, remove it), is never saved and never despawns, and it goes away by
 * itself when nobody is playing the level ([ArchiveHunters] puts them at the posts again whenever the level starts).
 *
 * It is "The Archivist", a forgotten maintenance man drawn with GeckoLib (`tools/entity/chapter2/archive_hunter.py` makes the model, the animations
 * and the texture). A blow is announced: the brain winds it up for `hunters.windupSeconds` (the wrench rises) and the player can walk out of reach in
 * that time. The server picks the animation ([Anim]) and syncs it as tracked data; the client only plays it. Server side only for its mind.
 */
class ArchiveHunterEntity(type: EntityType<out PathAwareEntity>, world: World) : PathAwareEntity(type, world), GeoEntity {

    /** What it is doing, for the animation (synced to the clients). */
    enum class Anim { IDLE, WALK, CHASE, ATTACK, STAGGER }

    private val animations: AnimatableInstanceCache = GeckoLibUtil.createInstanceCache(this)

    /** The animation to play now. */
    var anim: Anim
        get() = Anim.entries[dataTracker.get(ANIM).coerceIn(0, Anim.entries.size - 1)]
        private set(value) = dataTracker.set(ANIM, value.ordinal)

    /** Server side only. */
    val mind = ArchiveHunterBrain()

    /** The post (`hunters.posts[].id`) it was put at, for the logs and the commands. */
    var postId: String? = null

    /** Where it returns to and wanders around: its post. */
    var home: Position? = null

    /** It lies in wait at its post, still and facing [homeYaw], instead of wandering or patrolling. */
    var ambush = false
    private var homeYaw = 0f

    /** The points it patrols, in order and round again (empty: it wanders at random around its post). */
    var route: List<Position> = emptyList()
    private var routeIndex = 0

    private var pathTarget: Position? = null
    private var pathTick = 0L
    private var nextWanderAt = 0L
    private var lastScan = 0L
    private var lastX = 0.0
    private var lastZ = 0.0
    private var wasWindingUp = false
    private var attackAnimUntil = 0L

    override fun initDataTracker() {
        super.initDataTracker()
        dataTracker.startTracking(ANIM, Anim.IDLE.ordinal)
    }

    override fun initGoals() {
        goalSelector.add(0, SwimGoal(this))
    }

    override fun mobTick() {
        super.mobTick()
        val world = world as? ServerWorld ?: return
        val now = world.server.ticks.toLong()
        // Nobody plays the level: it is not needed any more.
        if (now % IDLE_CHECK_TICKS == 0L && world.players.none { it is ServerPlayerEntity && Ch2L3.active(it) }) {
            EveryTunnel.LOGGER.info("Archive hunter {} ({}) goes away: nobody is playing the level", id, postId)
            discard()
            return
        }
        val rules = Ch2L3DataLoader.data.level.hunters
        val here = Position(x, y, z)
        val home = home ?: here
        val players = world.players.filterIsInstance<ServerPlayerEntity>()
            .filter { Ch2L3.active(it) && it.isAlive && !it.isSpectator && !it.isCreative && abs(it.y - y) <= HEIGHT_BAND }

        // What it hears: each player noise since the last look, muffled by walls.
        val ears = Vec3d(x, eyeY, z)
        val hideRules = Ch2L3DataLoader.data.level.hiding
        val heard = NoiseSystem.audibleAt(
            world.registryKey.value.toString(), x, y, z, now, hearing = rules.hearing, maxAgeTicks = HEARING_WINDOW_TICKS,
        ).filter { it.tick >= lastScan && !Ch2L3Hiding.muffled(it.x, it.z) }.mapNotNull { noise ->
            val source = Vec3d(noise.x, noise.y + 1.0, noise.z)
            val loudness = ArchiveHunterBrain.loudness(source.distanceTo(ears), noise.radius, rules.hearing, wallsBetween(source, ears), rules.wallMuffle)
            if (loudness > 0.0) ArchiveHunterBrain.Heard(Position(noise.x, noise.y, noise.z), loudness) else null
        }
        lastScan = now

        // A hidden player is found only by standing next to them.
        val findable = players.filter { p -> !Ch2L3Hiding.hidden(p, now) || squaredDistanceTo(p) <= hideRules.findDistance * hideRules.findDistance }

        // What it sees: the nearest player in its cone and range with a clear line.
        val seen = findable
            .filter { p ->
                val dx = p.x - x
                val dz = p.z - z
                val distance = Math.sqrt(squaredDistanceTo(p))
                ArchiveHunterBrain.inSight(rules, distance, p.isSneaking, ArchiveHunterBrain.angleOff(headYaw.toDouble(), dx, dz)) && canSee(p)
            }
            .minByOrNull { squaredDistanceTo(it) }
            ?.let { ArchiveHunterBrain.Player(it.uuid, Position(it.x, it.y, it.z)) }
        val inReach = findable
            .filter { squaredDistanceTo(it) <= rules.attackRange * rules.attackRange && canSee(it) }
            .minByOrNull { squaredDistanceTo(it) }
            ?.let { ArchiveHunterBrain.Player(it.uuid, Position(it.x, it.y, it.z)) }

        val before = mind.state
        val decision = mind.tick(ArchiveHunterBrain.Senses(now, here, home, heard, seen, inReach, navigation.isIdle), rules)
        if (decision.state != before) {
            EveryTunnel.LOGGER.info("Archive hunter {} ({}) at ({}, {}, {}): {} -> {}", id, postId, blockX, blockY, blockZ, before, decision.state)
        }
        drive(decision, rules, home, now)
        decision.attack?.let { id -> (world.getPlayerByUuid(id) as? ServerPlayerEntity)?.let { hit(it, rules.hitFraction, rules.knockback) } }
        animate(decision, rules, now)
    }

    /** Picks the animation: the blow (from the start of the wind-up), the stagger, walking or chasing when it moves, else standing. */
    private fun animate(decision: ArchiveHunterBrain.Decision, rules: Ch2L3HunterRules, now: Long) {
        val moved = Math.hypot(x - lastX, z - lastZ)
        lastX = x
        lastZ = z
        if (decision.windingUp && !wasWindingUp) {
            attackAnimUntil = now + ArchiveHunterBrain.ticks(rules.windupSeconds + FOLLOW_THROUGH_SECONDS)
        }
        if (decision.attack != null && !wasWindingUp && !decision.windingUp) {
            // No wind-up (windupSeconds = 0): the blow is instant, but it still shows the swing.
            attackAnimUntil = now + ArchiveHunterBrain.ticks(FOLLOW_THROUGH_SECONDS)
        }
        wasWindingUp = decision.windingUp
        val walking = moved >= MOVING_PER_TICK && decision.speed > 0.0
        anim = when {
            now < attackAnimUntil -> Anim.ATTACK
            mind.staggered(now) -> Anim.STAGGER
            walking && decision.state == ArchiveHunterBrain.State.CHASE -> Anim.CHASE
            walking -> Anim.WALK
            else -> Anim.IDLE
        }
    }

    /** Moves as the decision says: stands and faces its target, walks to it, or wanders round its post. */
    private fun drive(decision: ArchiveHunterBrain.Decision, rules: Ch2L3HunterRules, home: Position, now: Long) {
        val target = decision.target
        when {
            decision.state == ArchiveHunterBrain.State.WANDER -> {
                if (pathTarget != null) {
                    navigation.stop()
                    pathTarget = null
                }
                if (ambush) {
                    // Lying in wait: it stands at its post looking along the way it was put facing (Minecraft's yaw: forward is (-sin, cos)).
                    val rad = Math.toRadians(homeYaw.toDouble())
                    lookControl.lookAt(home.x - sin(rad) * 4.0, home.y + 1.6, home.z + cos(rad) * 4.0)
                } else if (navigation.isIdle && now >= nextWanderAt) {
                    if (route.isEmpty()) wander(home, rules.wanderRadius, decision.speed) else patrol(decision.speed)
                    nextWanderAt = now + ArchiveHunterBrain.ticks(rules.wanderPauseSeconds) + random.nextInt(40)
                }
            }
            target == null -> Unit
            decision.speed <= 0.0 -> {
                navigation.stop()
                pathTarget = null
                lookControl.lookAt(target.x, target.y + 1.0, target.z)
            }
            else -> {
                val moved = pathTarget?.let { ArchiveHunterBrain.horizontal(it, target) > REPATH_DISTANCE } ?: true
                if (moved || now - pathTick >= REPATH_TICKS) {
                    navigation.startMovingTo(target.x, target.y, target.z, decision.speed)
                    pathTarget = target
                    pathTick = now
                }
            }
        }
    }

    /** Walks to the next point of its [route] (skipping one it cannot path to) and sets the one after as the next. */
    private fun patrol(speed: Double) {
        repeat(route.size) {
            val next = route[routeIndex % route.size]
            routeIndex = (routeIndex + 1) % route.size
            if (navigation.startMovingTo(next.x, next.y, next.z, speed)) return
        }
    }

    /** Walks to a random point within [radius] of [home] (a few tries: a point it cannot path to is skipped). */
    private fun wander(home: Position, radius: Double, speed: Double) {
        repeat(WANDER_TRIES) {
            val angle = random.nextDouble() * Math.PI * 2
            val distance = 2.0 + random.nextDouble() * (radius - 2.0).coerceAtLeast(0.0)
            val px = home.x + cos(angle) * distance
            val pz = home.z + sin(angle) * distance
            if (navigation.startMovingTo(px, home.y, pz, speed)) return
        }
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

    /** The blow connects: exactly [fraction] of the player's maximum health (see the class). */
    private fun hit(player: ServerPlayerEntity, fraction: Double, knockback: Double) {
        lookControl.lookAt(player)
        swingHand(net.minecraft.util.Hand.MAIN_HAND)
        val loss = (player.maxHealth * fraction).toFloat()
        val lethal = player.health - loss <= 0.0f
        if (lethal) {
            player.damage(damageSources.mobAttack(this), LETHAL_DAMAGE)
        } else {
            player.health = player.health - loss
            player.world.sendEntityStatus(player, HURT_STATUS)
            val away = Vec3d(player.x - x, 0.0, player.z - z).normalize().multiply(knockback)
            player.addVelocity(away.x, KNOCKBACK_LIFT, away.z)
            player.velocityModified = true
        }
        EveryTunnel.LOGGER.info(
            "Archive hunter {} ({}) hits {} for {} of {}: {}", id, postId, player.gameProfile.name, loss, player.maxHealth,
            if (lethal) "fatal" else "health ${player.health}",
        )
    }

    /** Back at [x], [y], [z] as if just put there (the level started again): its mind forgets everything. */
    fun putAt(x: Double, y: Double, z: Double, yaw: Float) {
        navigation.stop()
        pathTarget = null
        mind.reset()
        routeIndex = 0
        wasWindingUp = false
        attackAnimUntil = 0L
        lastX = x
        lastZ = z
        refreshPositionAndAngles(x, y, z, yaw, 0f)
        headYaw = yaw
        velocity = Vec3d.ZERO
        home = Position(x, y, z)
        homeYaw = yaw
    }

    /**
     * F5.5: a player's blow with the wrench kills it, as the level's counters allow ([Ch2L3Objects.strike]: the wrench owed, this Archivist not dead
     * already); anything else is refused ([isInvulnerableTo]).
     */
    override fun damage(source: DamageSource, amount: Float): Boolean {
        val attacker = source.attacker
        if (attacker is ServerPlayerEntity && source.source == attacker && attacker.mainHandStack.isOf(ModItems.WRENCH) && Ch2L3Objects.strike(attacker, this)) return true
        return super.damage(source, amount)
    }

    override fun isInvulnerableTo(source: DamageSource): Boolean =
        !source.isOf(DamageTypes.OUT_OF_WORLD) && !source.isOf(DamageTypes.GENERIC_KILL)

    override fun canImmediatelyDespawn(distanceSquared: Double): Boolean = false

    override fun isPersistent(): Boolean = true

    override fun registerControllers(controllers: AnimatableManager.ControllerRegistrar) {
        controllers.add(
            AnimationController(this, "main", TRANSITION_TICKS) { state ->
                state.setAndContinue(
                    when (anim) {
                        Anim.IDLE -> IDLE_ANIM
                        Anim.WALK -> WALK_ANIM
                        Anim.CHASE -> CHASE_ANIM
                        Anim.ATTACK -> ATTACK_ANIM
                        Anim.STAGGER -> STAGGER_ANIM
                    },
                )
            },
        )
    }

    override fun getAnimatableInstanceCache(): AnimatableInstanceCache = animations

    companion object {
        private val ANIM: TrackedData<Int> = DataTracker.registerData(ArchiveHunterEntity::class.java, TrackedDataHandlerRegistry.INTEGER)

        private val IDLE_ANIM = RawAnimation.begin().thenLoop("animation.archive_hunter.idle")
        private val WALK_ANIM = RawAnimation.begin().thenLoop("animation.archive_hunter.walk")
        private val CHASE_ANIM = RawAnimation.begin().thenLoop("animation.archive_hunter.chase")
        private val ATTACK_ANIM = RawAnimation.begin().thenPlay("animation.archive_hunter.attack")
        private val STAGGER_ANIM = RawAnimation.begin().thenLoop("animation.archive_hunter.stagger")

        /** Ticks the animation controller blends between two animations. */
        private const val TRANSITION_TICKS = 4

        /** Horizontal blocks per tick above which it counts as walking. */
        private const val MOVING_PER_TICK = 0.015

        /** Seconds the attack animation lasts after the blow lands (matches the animation tool). */
        private const val FOLLOW_THROUGH_SECONDS = 0.4

        private const val IDLE_CHECK_TICKS = 40L
        private const val HEIGHT_BAND = 3.0
        private const val HEARING_WINDOW_TICKS = 3L
        private const val REPATH_TICKS = 10L
        private const val REPATH_DISTANCE = 1.5
        private const val WANDER_TRIES = 6
        private const val MAX_WALLS = 4
        private const val LETHAL_DAMAGE = 10_000f
        private const val HURT_STATUS: Byte = 2
        private const val KNOCKBACK_LIFT = 0.25

        fun createAttributes(): DefaultAttributeContainer.Builder = MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 20.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, BASE_SPEED)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 48.0)
            .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 1.0)

        /** The movement speed attribute at a speed multiplier of 1 (a zombie's). */
        private const val BASE_SPEED = 0.23
    }
}
