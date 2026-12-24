package daio7771.everytunnel.chapter2.level4.platform

import net.minecraft.entity.EntityType
import net.minecraft.entity.attribute.DefaultAttributeContainer
import net.minecraft.entity.attribute.EntityAttributes
import net.minecraft.entity.damage.DamageSource
import net.minecraft.entity.data.DataTracker
import net.minecraft.entity.data.TrackedData
import net.minecraft.entity.data.TrackedDataHandlerRegistry
import net.minecraft.entity.mob.MobEntity
import net.minecraft.entity.mob.PathAwareEntity
import net.minecraft.registry.tag.DamageTypeTags
import net.minecraft.world.World
import software.bernie.geckolib.animatable.GeoEntity
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache
import software.bernie.geckolib.core.animation.AnimatableManager
import software.bernie.geckolib.core.animation.AnimationController
import software.bernie.geckolib.core.animation.RawAnimation
import software.bernie.geckolib.util.GeckoLibUtil
import kotlin.math.sqrt

/**
 * Pale Man 14 (the level's last fight): the big one, the gem in his back. He has no mind of his own: `Ch2L4Boss` moves him as its brain says.
 * Nothing but the level and `/kill` removes him; he is never saved.
 */
class PaleMan14Entity(type: EntityType<out PathAwareEntity>, world: World) : PathAwareEntity(type, world), GeoEntity {

    /** What he looks like doing (`animation.pale_man_14.*`). */
    enum class Anim { IDLE, WALK, ROAR, CHARGE, SWIPE, STUNNED, GROW, DEATH, DEAD }

    private val animations: AnimatableInstanceCache = GeckoLibUtil.createInstanceCache(this)

    var anim: Anim
        get() = Anim.entries.getOrElse(dataTracker.get(ANIM)) { Anim.IDLE }
        set(value) = dataTracker.set(ANIM, value.ordinal)

    init {
        setStepHeight(1.0f)
    }

    override fun initDataTracker() {
        super.initDataTracker()
        dataTracker.startTracking(ANIM, Anim.IDLE.ordinal)
    }

    override fun initGoals() = Unit

    /** Faces his whole body towards [degrees]. */
    fun turn(degrees: Float) {
        yaw = degrees
        bodyYaw = degrees
        headYaw = degrees
    }

    /** Stands him at a place at once, facing [degrees]: nothing left of how he moved or turned. */
    fun placeAt(x: Double, y: Double, z: Double, degrees: Float) {
        stand()
        velocity = net.minecraft.util.math.Vec3d.ZERO
        refreshPositionAndAngles(x, y, z, degrees, 0f)
        turn(degrees)
        prevYaw = degrees
        prevBodyYaw = degrees
        prevHeadYaw = degrees
    }

    /** Walks towards a place at [blocksPerSecond]; call it every few ticks. */
    fun walkTo(x: Double, y: Double, z: Double, blocksPerSecond: Double) {
        navigation.startMovingTo(x, y, z, sqrt(blocksPerSecond / GROUND_FACTOR) / BASE_SPEED)
    }

    fun stand() {
        navigation.stop()
        forwardSpeed = 0f
        sidewaysSpeed = 0f
        velocity = velocity.multiply(0.0, 1.0, 0.0)
    }

    override fun damage(source: DamageSource, amount: Float): Boolean =
        source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.damage(source, amount)

    override fun isPushable(): Boolean = false

    override fun canImmediatelyDespawn(distanceSquared: Double): Boolean = false

    override fun cannotDespawn(): Boolean = true

    override fun registerControllers(controllers: AnimatableManager.ControllerRegistrar) {
        controllers.add(AnimationController(this, "main", TRANSITION_TICKS) { state ->
            // Not eased into: he appears in these, and must not be seen at his full size, standing, for the ticks of a transition.
            state.controller.transitionLength(if (anim == Anim.GROW || anim == Anim.DEAD) 0 else TRANSITION_TICKS)
            state.setAndContinue(
                when (anim) {
                    Anim.IDLE -> IDLE
                    Anim.WALK -> WALK
                    Anim.ROAR -> ROAR
                    Anim.CHARGE -> CHARGE
                    Anim.SWIPE -> SWIPE
                    Anim.STUNNED -> STUNNED
                    Anim.GROW -> GROW
                    Anim.DEATH -> DEATH
                    Anim.DEAD -> DEAD
                },
            )
        })
    }

    override fun getAnimatableInstanceCache(): AnimatableInstanceCache = animations

    companion object {
        private val ANIM: TrackedData<Int> = DataTracker.registerData(PaleMan14Entity::class.java, TrackedDataHandlerRegistry.INTEGER)

        private const val TRANSITION_TICKS = 4
        private const val BASE_SPEED = 0.3
        /** Blocks a second per (attribute * multiplier)^2 on plain ground (as the director's). */
        private const val GROUND_FACTOR = 44.0

        private val IDLE: RawAnimation = RawAnimation.begin().thenLoop("animation.pale_man_14.idle")
        private val WALK: RawAnimation = RawAnimation.begin().thenLoop("animation.pale_man_14.walk")
        private val ROAR: RawAnimation = RawAnimation.begin().thenPlayAndHold("animation.pale_man_14.roar")
        private val CHARGE: RawAnimation = RawAnimation.begin().thenLoop("animation.pale_man_14.charge")
        private val SWIPE: RawAnimation = RawAnimation.begin().thenPlayAndHold("animation.pale_man_14.swipe")
        private val STUNNED: RawAnimation = RawAnimation.begin().thenLoop("animation.pale_man_14.stunned")
        private val DEATH: RawAnimation = RawAnimation.begin().thenPlayAndHold("animation.pale_man_14.death")

        private val GROW: RawAnimation = RawAnimation.begin().thenPlayAndHold("animation.pale_man_14.grow")
        private val DEAD: RawAnimation = RawAnimation.begin().thenPlayAndHold("animation.pale_man_14.dead")

        fun createAttributes(): DefaultAttributeContainer.Builder = MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, 200.0)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, BASE_SPEED)
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 64.0)
            .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 1.0)
    }
}
