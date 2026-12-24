package daio7771.everytunnel.chapter2.level4.platform

import net.minecraft.entity.Entity
import net.minecraft.entity.EntityType
import net.minecraft.entity.data.DataTracker
import net.minecraft.entity.data.TrackedData
import net.minecraft.entity.data.TrackedDataHandlerRegistry
import net.minecraft.nbt.NbtCompound
import net.minecraft.util.math.Vec3d
import net.minecraft.world.World
import software.bernie.geckolib.animatable.GeoEntity
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache
import software.bernie.geckolib.core.animation.AnimatableManager
import software.bernie.geckolib.util.GeckoLibUtil
import kotlin.math.hypot

/**
 * A patrol car of the game's ending (`Ch2L4Exit`): scenery the scene drives by putting it where it must be each tick. Never saved, no
 * collision. The server says whether its lights flash and which of the driver's side doors stand open; the client eases the doors,
 * turns the wheels by the distance driven and glides between the server's places.
 */
class PoliceCarEntity(type: EntityType<PoliceCarEntity>, world: World) : Entity(type, world), GeoEntity {

    private val animations: AnimatableInstanceCache = GeckoLibUtil.createInstanceCache(this)

    var lights: Boolean
        get() = dataTracker.get(LIGHTS)
        set(value) = dataTracker.set(LIGHTS, value)

    var frontDoor: Boolean
        get() = dataTracker.get(FRONT_DOOR)
        set(value) = dataTracker.set(FRONT_DOOR, value)

    var rearDoor: Boolean
        get() = dataTracker.get(REAR_DOOR)
        set(value) = dataTracker.set(REAR_DOOR, value)

    /** This is the one the scene drives away. */
    var drives: Boolean
        get() = dataTracker.get(DRIVES)
        set(value) = dataTracker.set(DRIVES, value)

    // --- what the client draws ----------------------------------------------------------------------

    private var frontOpen = 0f
    private var prevFrontOpen = 0f
    private var rearOpen = 0f
    private var prevRearOpen = 0f
    private var spin = 0f
    private var prevSpin = 0f

    private var glideX = 0.0
    private var glideY = 0.0
    private var glideZ = 0.0
    private var glideSteps = 0

    /** The client's scene places it: what the server says of its place no longer counts. */
    private var scripted = false
    private var rolledX = Double.NaN
    private var rolledZ = Double.NaN

    /** How far open the driver's side doors are (0 shut, 1 open) at this frame. */
    fun frontOpen(tickDelta: Float): Float = prevFrontOpen + (frontOpen - prevFrontOpen) * tickDelta

    fun rearOpen(tickDelta: Float): Float = prevRearOpen + (rearOpen - prevRearOpen) * tickDelta

    /** How far the wheels have turned (radians) at this frame. */
    fun wheelSpin(tickDelta: Float): Float = prevSpin + (spin - prevSpin) * tickDelta

    /** On the client: between this tick and the next it goes from [from] (at [fromYaw]) to [to] (at [toYaw]), as the camera does. */
    fun follow(from: Vec3d, fromYaw: Float, to: Vec3d, toYaw: Float) {
        scripted = true
        glideSteps = 0
        setPosition(to.x, to.y, to.z)
        setRotation(toYaw, 0f)
        lastRenderX = from.x
        lastRenderY = from.y
        lastRenderZ = from.z
        prevX = from.x
        prevY = from.y
        prevZ = from.z
        prevYaw = fromYaw
    }

    override fun tick() {
        super.tick()
        if (!world.isClient) return
        if (glideSteps > 0) {
            setPosition(x + (glideX - x) / glideSteps, y + (glideY - y) / glideSteps, z + (glideZ - z) / glideSteps)
            glideSteps--
        }
        prevSpin = spin
        if (!rolledX.isNaN()) spin += (hypot(x - rolledX, z - rolledZ) / WHEEL_RADIUS).toFloat()
        rolledX = x
        rolledZ = z
        prevFrontOpen = frontOpen
        frontOpen = eased(frontOpen, frontDoor)
        prevRearOpen = rearOpen
        rearOpen = eased(rearOpen, rearDoor)
    }

    private fun eased(now: Float, open: Boolean): Float = if (open) (now + DOOR_STEP).coerceAtMost(1f) else (now - DOOR_STEP * 1.5f).coerceAtLeast(0f)

    override fun updateTrackedPositionAndAngles(x: Double, y: Double, z: Double, yaw: Float, pitch: Float, interpolationSteps: Int, interpolate: Boolean) {
        if (scripted) return
        glideX = x
        glideY = y
        glideZ = z
        glideSteps = interpolationSteps.coerceAtLeast(1)
        setRotation(yaw, pitch)
    }

    override fun initDataTracker() {
        dataTracker.startTracking(LIGHTS, false)
        dataTracker.startTracking(FRONT_DOOR, false)
        dataTracker.startTracking(REAR_DOOR, false)
        dataTracker.startTracking(DRIVES, false)
    }

    override fun readCustomDataFromNbt(nbt: NbtCompound) = Unit

    override fun writeCustomDataToNbt(nbt: NbtCompound) = Unit

    override fun registerControllers(controllers: AnimatableManager.ControllerRegistrar) = Unit

    override fun getAnimatableInstanceCache(): AnimatableInstanceCache = animations

    private companion object {
        /** The wheels' radius (blocks), and how much of its swing a door does in a tick. */
        const val WHEEL_RADIUS = 5.5 / 16.0
        const val DOOR_STEP = 0.1f
        val LIGHTS: TrackedData<Boolean> = DataTracker.registerData(PoliceCarEntity::class.java, TrackedDataHandlerRegistry.BOOLEAN)
        val FRONT_DOOR: TrackedData<Boolean> = DataTracker.registerData(PoliceCarEntity::class.java, TrackedDataHandlerRegistry.BOOLEAN)
        val REAR_DOOR: TrackedData<Boolean> = DataTracker.registerData(PoliceCarEntity::class.java, TrackedDataHandlerRegistry.BOOLEAN)
        val DRIVES: TrackedData<Boolean> = DataTracker.registerData(PoliceCarEntity::class.java, TrackedDataHandlerRegistry.BOOLEAN)
    }
}
