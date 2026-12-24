package daio7771.everytunnel.chapter2.level4.platform

import net.minecraft.entity.Entity
import net.minecraft.entity.EntityType
import net.minecraft.entity.data.DataTracker
import net.minecraft.entity.data.TrackedData
import net.minecraft.entity.data.TrackedDataHandlerRegistry
import net.minecraft.nbt.NbtCompound
import net.minecraft.world.World
import software.bernie.geckolib.animatable.GeoEntity
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache
import software.bernie.geckolib.core.animation.AnimatableManager
import software.bernie.geckolib.core.animation.AnimationController
import software.bernie.geckolib.core.animation.RawAnimation
import software.bernie.geckolib.util.GeckoLibUtil

/**
 * One of the survivors of Level 4's corridor: a figure that stands where it is put. Not a living thing to the game: no mind, no collision, nothing
 * hits it and it is never saved, so the eighty of them cost almost nothing on the server. Its head follows the player on the client alone
 * (`client.SurvivorRenderer`).
 */
class SurvivorEntity(type: EntityType<out SurvivorEntity>, world: World) : Entity(type, world), GeoEntity {

    private val animations: AnimatableInstanceCache = GeckoLibUtil.createInstanceCache(this)

    var variant: Int
        get() = dataTracker.get(VARIANT)
        set(value) = dataTracker.set(VARIANT, value)

    var sign: Boolean
        get() = dataTracker.get(SIGN)
        set(value) = dataTracker.set(SIGN, value)

    /** Its size: 1 is a whole one. */
    var size: Float
        get() = dataTracker.get(SIZE)
        set(value) = dataTracker.set(SIZE, value)

    override fun initDataTracker() {
        dataTracker.startTracking(VARIANT, 0)
        dataTracker.startTracking(SIGN, false)
        dataTracker.startTracking(SIZE, 1f)
    }

    override fun readCustomDataFromNbt(nbt: NbtCompound) = Unit

    override fun writeCustomDataToNbt(nbt: NbtCompound) = Unit

    override fun registerControllers(controllers: AnimatableManager.ControllerRegistrar) {
        controllers.add(AnimationController(this, "main", 0) { state -> state.setAndContinue(if (sign) HOLDING else IDLE) })
    }

    override fun getAnimatableInstanceCache(): AnimatableInstanceCache = animations

    private companion object {
        val VARIANT: TrackedData<Int> = DataTracker.registerData(SurvivorEntity::class.java, TrackedDataHandlerRegistry.INTEGER)
        val SIGN: TrackedData<Boolean> = DataTracker.registerData(SurvivorEntity::class.java, TrackedDataHandlerRegistry.BOOLEAN)
        val SIZE: TrackedData<Float> = DataTracker.registerData(SurvivorEntity::class.java, TrackedDataHandlerRegistry.FLOAT)
        val IDLE: RawAnimation = RawAnimation.begin().thenLoop("animation.survivor.idle")
        val HOLDING: RawAnimation = RawAnimation.begin().thenLoop("animation.survivor.sign")
    }
}
