package daio7771.everytunnel.chapter2.level2.platform

import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.chapter2.core.ElevatorFall
import daio7771.everytunnel.chapter2.level2.core.Ch2L2Event
import daio7771.everytunnel.chapter2.level2.core.GuardIntro
import daio7771.everytunnel.common.core.cutscene.Cutscene
import daio7771.everytunnel.common.core.cutscene.Local
import daio7771.everytunnel.common.core.cutscene.Look
import daio7771.everytunnel.common.core.cutscene.SceneFrame
import daio7771.everytunnel.common.core.cutscene.Shot
import daio7771.everytunnel.common.core.cutscene.Timeline
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.network.PacketByteBuf
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.util.Identifier
import net.minecraft.util.math.Vec3d
import java.util.UUID

/**
 * A cinematic of the Observant Guard (Chapter 2 Level 2, phase 5), as the server sees it: [start] holds the player where they stand for
 * the scene's length, tells the client to begin ([startId], which carries a place and some numbers for [build]; `client.Ch2L2GuardSceneView`
 * plays it with `CutsceneView`, building the same [Timeline] from them) and gives the player back at the end ([endId]), looking where [start]
 * says if it says (the entrance ends with the player looking at the Guard). A skip from the
 * client ([skipId]) ends it at once and runs [onSkip], which leaves the same world as watching it. Leaving the world drops it, after
 * [onLeave] if the scene has one (what a scene that is a win must still do, so that CONTINUE does not play the fight again); a start of
 * the level (a death, CONTINUE, `reset`) or the player dying drops it too, with no effects. Server thread, but [build] is also read by the client (a single-player game shares the data). The two scenes are in [Ch2L2GuardScenes].
 *
 * Any of Chapter 2's first-person scenes can use it: [idPrefix] names its packets, [ticks] hooks its clock and [restarts] the start of
 * the level that drops it (Level 2's by default; Level 3's wake-up after the lift's fall passes its own, `level3.platform.Ch2L3Wake`).
 */
class Ch2L2GuardScene(
    key: String,
    private val build: (DoubleArray) -> Timeline,
    private val onLeave: ((MinecraftServer, ServerPlayerEntity) -> Unit)? = null,
    idPrefix: String = "ch2l2_guard_",
    private val ticks: ((MinecraftServer) -> Unit) -> Unit = { tick -> Ch2L2Perf.register("scenes", tick) },
    private val restarts: ((ServerPlayerEntity) -> Unit) -> Unit = { drop -> Ch2L2.onStart { player, _ -> drop(player) } },
    private val onSkip: (MinecraftServer, ServerPlayerEntity) -> Unit,
) {
    val startId = Identifier(EveryTunnel.MOD_ID, "$idPrefix${key}_start")
    val endId = Identifier(EveryTunnel.MOD_ID, "$idPrefix${key}_end")
    val skipId = Identifier(EveryTunnel.MOD_ID, "$idPrefix${key}_skip")

    private class Running(
        val player: UUID, val startTick: Long, val at: Vec3d, var yaw: Float, var pitch: Float, val total: Int,
        /** The player is turned to [endYaw], [endPitch] (if given) at this tick of the scene, while the camera is not yet back in their head. */
        val endLookAt: Int, val endYaw: Float?, val endPitch: Float?,
    ) {
        var turned = false
    }

    private var current: Running? = null

    /** The scene is playing. */
    val running: Boolean get() = current != null

    @Volatile
    private var clientTimeline: Timeline? = null

    fun register() {
        ServerPlayNetworking.registerGlobalReceiver(skipId) { server, player, _, _, _ ->
            server.execute { if (current?.player == player.uuid) finish(server, skipped = true) }
        }
        ticks(::tick)
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ ->
            if (current?.player == handler.player.uuid) {
                current = null
                onLeave?.let { leave ->
                    try {
                        leave(handler.player.server, handler.player)
                    } catch (e: Exception) {
                        EveryTunnel.LOGGER.error("Chapter 2: the end of the {} cinematic on leaving failed", startId.path, e)
                    }
                }
            }
        }
        restarts(::drop)
    }

    /** The scene dropped with no effects, if it is [player]'s (the level started again, or they died): the client gives their camera and keys back. */
    private fun drop(player: ServerPlayerEntity) {
        val scene = current ?: return
        if (scene.player != player.uuid) return
        current = null
        if (ServerPlayNetworking.canSend(player, endId)) {
            val buf = PacketByteBufs.create()
            buf.writeBoolean(true)
            ServerPlayNetworking.send(player, endId, buf)
        }
    }

    /**
     * Plays the scene for [player] round [frame] with [extras] for [build]; false if it cannot (one is playing, or the client cannot receive
     * it). [endLook] (yaw, pitch in degrees): at tick [endLookAt] of the scene the player is turned that way, so that the camera, flying
     * back into their eyes at the end, comes back to what they will be looking at.
     */
    fun start(
        player: ServerPlayerEntity, frame: SceneFrame, extras: DoubleArray = DoubleArray(0), endLook: DoubleArray? = null, endLookAt: Int = 0,
    ): Boolean {
        if (current != null || !ServerPlayNetworking.canSend(player, startId)) return false
        val total = build(extras).cutscene.totalTicks
        current = Running(
            player.uuid, player.server.ticks.toLong(), player.pos, player.yaw, player.pitch, total,
            endLookAt, endLook?.get(0)?.toFloat(), endLook?.get(1)?.toFloat(),
        )
        val buf = PacketByteBufs.create()
        buf.writeDouble(frame.x)
        buf.writeDouble(frame.y)
        buf.writeDouble(frame.z)
        buf.writeDouble(frame.yaw)
        buf.writeInt(extras.size)
        extras.forEach(buf::writeDouble)
        ServerPlayNetworking.send(player, startId, buf)
        EveryTunnel.LOGGER.info("Chapter 2: the {} cinematic begins for {} ({} ticks)", startId.path, player.gameProfile.name, total)
        return true
    }

    /** The frame and the extras, as [start] wrote them. */
    fun readStart(buf: PacketByteBuf): Pair<SceneFrame, DoubleArray> {
        val frame = SceneFrame(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble())
        return frame to DoubleArray(buf.readInt()) { buf.readDouble() }
    }

    /** The client begins the scene. */
    fun clientBegin(extras: DoubleArray): Boolean {
        clientTimeline = build(extras)
        return true
    }

    /** The timeline the client plays (a bare one when none: it is never drawn then). */
    fun clientTimeline(): Timeline = clientTimeline ?: build(DoubleArray(3))

    private fun tick(server: MinecraftServer) {
        val scene = current ?: return
        val player = server.playerManager.getPlayer(scene.player)
        if (player == null) {
            current = null
            return
        }
        if (!player.isAlive) {
            drop(player)
            return
        }
        val t = server.ticks - scene.startTick
        if (t >= scene.total) {
            finish(server, skipped = false)
            return
        }
        if (!scene.turned && scene.endYaw != null && scene.endPitch != null && t >= scene.endLookAt) {
            scene.turned = true
            scene.yaw = scene.endYaw
            scene.pitch = scene.endPitch
            player.networkHandler.requestTeleport(scene.at.x, scene.at.y, scene.at.z, scene.yaw, scene.pitch)
        }
        // Held there: the client takes their keys, this keeps them there whatever it does.
        if (player.pos.squaredDistanceTo(scene.at) > 0.0025) {
            player.networkHandler.requestTeleport(scene.at.x, scene.at.y, scene.at.z, scene.yaw, scene.pitch)
        }
        player.velocity = Vec3d.ZERO
    }

    /** The scene's end, played through or skipped (a skip runs [onSkip] at once). */
    private fun finish(server: MinecraftServer, skipped: Boolean) {
        val scene = current ?: return
        current = null
        val player = server.playerManager.getPlayer(scene.player) ?: return
        if (ServerPlayNetworking.canSend(player, endId)) {
            val buf = PacketByteBufs.create()
            buf.writeBoolean(skipped)
            ServerPlayNetworking.send(player, endId, buf)
        }
        EveryTunnel.LOGGER.info("Chapter 2: the {} cinematic {}", startId.path, if (skipped) "skipped" else "ends")
        if (skipped) onSkip(server, player)
    }
}

/**
 * The Observant Guard's two cinematics: its **entrance** ([INTRO]: in first person, through the player's own eyes, it punches the wall open
 * from its nest, steps out, points at the player and beats its chest with both fists; no words, it has no voice) and its **death** ([DEATH]: it falls to the floor and comes apart). Their
 * timelines are built from the Guard's own timings (`guard.intro_seconds`, `guard.death_seconds`) so that they end as the fight's phase does.
 */
object Ch2L2GuardScenes {

    private const val FLY_OUT = GuardIntro.FLY_OUT

    val INTRO = Ch2L2GuardScene("intro", ::introTimeline) { server, _ -> Ch2L2Guard.skipIntro(server) }

    val DEATH = Ch2L2GuardScene("death", ::deathTimeline, onLeave = { server, player -> Ch2L2Guard.finish(server, player) }) { server, player -> Ch2L2Guard.finish(server, player) }

    fun register() {
        INTRO.register()
        DEATH.register()
    }

    private fun ticks(seconds: Double) = Math.round(seconds * 20.0).toInt()

    /** The entrance in first person ([GuardIntro.timeline]): [extras] are the player's eyes in the nest's frame (forward, right, up). */
    private fun introTimeline(extras: DoubleArray): Timeline = GuardIntro.timeline(ticks(Ch2L2DataLoader.data.level.guard.introSeconds), extras)

    /** The death, from a frame at the Guard's feet facing as it does (towards the player): its fall, then its coming apart, then the cloud rising. */
    private fun deathTimeline(@Suppress("UNUSED_PARAMETER") extras: DoubleArray): Timeline {
        val total = ticks(Ch2L2DataLoader.data.level.guard.deathSeconds)
        val shots = (total - 2 * 10 - Cutscene.BANDS_TICKS).coerceAtLeast(90)
        val first = (shots * 0.29).toInt()
        val second = (shots * 0.33).toInt()
        val third = shots - first - second
        return Timeline(
            Cutscene(
                listOf(
                    // The fall, from the front: the head drops, the knees go, it comes down.
                    Shot(first, Local(4.0, 1.0, 1.7), Local(3.4, 0.6, 1.5), Look.At(Local(0.0, 0.0, 1.5)), Look.At(Local(0.8, 0.0, 0.5))),
                    // Low, close, by the body on the floor as it begins to come apart.
                    Shot(second, Local(2.4, -1.4, 0.5), Local(2.0, -0.9, 0.6), Look.At(Local(1.2, 0.0, 0.3))),
                    // Rising and drawing back as it dissolves.
                    Shot(third, Local(3.0, 1.6, 2.4), Local(3.6, 2.2, 3.2), Look.At(Local(1.2, 0.0, 0.3))),
                ),
                10, 10,
            ),
            emptyList(), emptyList(),
        )
    }
}

/**
 * The reunion's cinematic (phase 6.1): the generic scene, with [Ch2L2Reunion]'s timeline; its skip is [Ch2L2Reunion.finish]. And the lift's
 * fall into Level 3 ([FALL], `chapter2.core.ElevatorFall.fall`), played by [Ch2L2Ending]; its skip is [Ch2L2Ending.skipFall]. Leaving the
 * world mid-fall needs nothing: CONTINUE stands the player in the cab again and it plays from the start.
 */
object Ch2L2Scenes {

    val REUNION = Ch2L2GuardScene("reunion", { Ch2L2Reunion.timeline() }) { server, player -> Ch2L2Reunion.finish(server, player) }

    val FALL = Ch2L2GuardScene("fall", { ElevatorFall.fall(ElevatorFall.FallPlaces.of(it)) }) { _, player -> Ch2L2Ending.skipFall(player) }

    fun register() {
        REUNION.register()
        FALL.register()
    }
}
