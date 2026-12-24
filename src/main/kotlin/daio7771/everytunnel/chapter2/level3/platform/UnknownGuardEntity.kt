package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.level3.core.UnknownGuardWatch
import daio7771.everytunnel.common.EveryTunnel
import net.minecraft.entity.EntityType
import net.minecraft.entity.attribute.DefaultAttributeContainer
import net.minecraft.entity.attribute.EntityAttributes
import net.minecraft.entity.damage.DamageSource
import net.minecraft.entity.damage.DamageTypes
import net.minecraft.entity.mob.MobEntity
import net.minecraft.entity.mob.PathAwareEntity
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.util.math.Vec3d
import net.minecraft.world.World
import software.bernie.geckolib.animatable.GeoEntity
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache
import software.bernie.geckolib.core.animation.AnimatableManager
import software.bernie.geckolib.core.animation.AnimationController
import software.bernie.geckolib.core.animation.RawAnimation
import software.bernie.geckolib.util.GeckoLibUtil
import kotlin.math.acos
import kotlin.math.atan2

/**
 * The Unknown Guard, an easter egg of Chapter 2's Level 3 (F5.5): all black, with white dead eyes and a grin, it stands far down a corridor of the maze
 * and only watches, turning to follow the nearest player. It is harmless: it never moves, cannot be hurt (only `/kill` and the void remove it) and goes
 * away without a trace when a player comes within `unknownGuard.vanishDistance` of it or has stared at it for `unknownGuard.stareSeconds`
 * ([UnknownGuardWatch] decides). Never saved, never despawns; [UnknownGuards] rolls the dice (1 game in 6) and puts it at its anchor when the level
 * starts, and it goes away by itself when nobody plays the level. Drawn by GeckoLib from `tools/entity/chapter2/unknown_guard.py`'s model.
 */
class UnknownGuardEntity(type: EntityType<out PathAwareEntity>, world: World) : PathAwareEntity(type, world), GeoEntity {

    private val animations: AnimatableInstanceCache = GeckoLibUtil.createInstanceCache(this)

    /** Server side only. */
    private val watch = UnknownGuardWatch()

    override fun initGoals() {
        // No goals: it stands where it was put.
    }

    override fun mobTick() {
        super.mobTick()
        val world = world as? ServerWorld ?: return
        val players = world.players.filterIsInstance<ServerPlayerEntity>().filter { Ch2L3.active(it) }
        if (players.isEmpty()) {
            if (world.server.ticks % IDLE_CHECK_TICKS == 0) {
                EveryTunnel.LOGGER.info("Unknown Guard {} goes away: nobody is playing the level", id)
                discard()
            }
            return
        }
        val near = players.filter { it.isAlive && !it.isSpectator }.minByOrNull { squaredDistanceTo(it) } ?: return

        // It turns to face them, body and head.
        val facing = (atan2(near.z - z, near.x - x) * RAD_TO_DEG).toFloat() - 90f
        yaw = facing
        bodyYaw = facing
        headYaw = facing

        // How far they are, how far off its eyes their gaze is and whether they see it.
        val toGuard = Vec3d(x, eyeY, z).subtract(near.eyePos)
        val distance = toGuard.length()
        val look = near.getRotationVec(1.0f)
        val cos = if (distance > 0.0) (look.dotProduct(toGuard) / distance).coerceIn(-1.0, 1.0) else 1.0
        val angleOff = acos(cos) * RAD_TO_DEG
        val rules = Ch2L3DataLoader.data.level.unknownGuard
        if (watch.tick(rules, distance, angleOff, near.canSee(this))) {
            EveryTunnel.LOGGER.info("Unknown Guard {} vanishes ({} at {} blocks)", id, near.gameProfile.name, "%.1f".format(distance))
            UnknownGuards.seen(near)
            discard()
        }
    }

    /** Never pushed about. */
    override fun isPushable(): Boolean = false

    override fun isInvulnerableTo(source: DamageSource): Boolean =
        !source.isOf(DamageTypes.OUT_OF_WORLD) && !source.isOf(DamageTypes.GENERIC_KILL)

    override fun canImmediatelyDespawn(distanceSquared: Double): Boolean = false

    override fun isPersistent(): Boolean = true

    override fun registerControllers(controllers: AnimatableManager.ControllerRegistrar) {
        controllers.add(AnimationController(this, "main", 0) { state -> state.setAndContinue(IDLE_ANIM) })
    }

    override fun getAnimatableInstanceCache(): AnimatableInstanceCache = animations

    companion object {
        private val IDLE_ANIM = RawAnimation.begin().thenLoop("animation.unknown_guard.idle")

        private const val IDLE_CHECK_TICKS = 40
        private const val RAD_TO_DEG = 180.0 / Math.PI

        fun createAttributes(): DefaultAttributeContainer.Builder = MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 20.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.0)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 48.0)
            .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 1.0)
    }
}
