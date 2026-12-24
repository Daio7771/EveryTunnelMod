package daio7771.everytunnel.chapter2.level4.client

import daio7771.everytunnel.chapter2.level4.core.Ch2L4ExitScript
import daio7771.everytunnel.chapter2.level4.platform.PoliceCarEntity
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.common.core.cutscene.SceneFrame
import net.minecraft.client.MinecraftClient
import net.minecraft.sound.SoundCategory
import net.minecraft.sound.SoundEvent
import net.minecraft.util.math.Vec3d

/**
 * The patrol car's departure in the game's ending, driven on the client by the scene's own tick, so that it moves exactly with the camera
 * that watches it go (and with the fade that follows), however the server is doing. Its engine and its way off are heard from where it is.
 */
object Ch2L4ExitDrive {

    private val script = Ch2L4ExitScript

    fun tick(client: MinecraftClient, frame: SceneFrame, tick: Int) {
        if (tick < script.ENGINE_AT) return
        val world = client.world ?: return
        val car = world.entities.filterIsInstance<PoliceCarEntity>().firstOrNull { it.drives } ?: return
        if (tick == script.ENGINE_AT) sound(client, car, Ch2Sounds.CH2L4_EXIT_CAR_START, 2f)
        if (tick == script.DRIVE_AT) sound(client, car, Ch2Sounds.CH2L4_EXIT_CAR_LEAVE, 3f)
        if (tick < script.DRIVE_AT) return
        val from = script.carAt(tick.toDouble())
        val to = script.carAt(tick + 1.0)
        car.follow(place(frame, from), (frame.yaw + from.turn).toFloat(), place(frame, to), (frame.yaw + to.turn).toFloat())
    }

    private fun place(frame: SceneFrame, pose: Ch2L4ExitScript.CarPose): Vec3d {
        val (x, y, z) = frame.at(pose.place.forward, pose.place.right, pose.place.up)
        return Vec3d(x, y, z)
    }

    private fun sound(client: MinecraftClient, car: PoliceCarEntity, event: SoundEvent, volume: Float) {
        client.world?.playSound(car.x, car.y, car.z, event, SoundCategory.BLOCKS, volume, 1f, false)
    }
}
