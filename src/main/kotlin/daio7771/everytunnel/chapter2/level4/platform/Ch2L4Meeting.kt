package daio7771.everytunnel.chapter2.level4.platform

import daio7771.everytunnel.chapter2.core.toLocal
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2GuardScene
import daio7771.everytunnel.chapter2.level4.core.Ch2L4MeetingScript
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Props
import daio7771.everytunnel.chapter2.level4.core.Ch2L4State
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Tasks
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Walk
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.core.cutscene.Cutscene
import daio7771.everytunnel.common.core.cutscene.SceneFrame
import daio7771.everytunnel.common.core.cutscene.Timeline
import daio7771.everytunnel.common.core.level.Position
import daio7771.everytunnel.common.platform.ModSounds
import daio7771.everytunnel.common.platform.TickProfiler
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.sound.SoundCategory
import net.minecraft.text.Text
import net.minecraft.util.Identifier
import net.minecraft.util.math.BlockPos
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * The fourth task of Chapter 2's Level 4 and the scene it ends in. The manager's terminal ([Ch2L4Props.TASKLIST], on his desk) shows his task list, a screen of
 * [Ch2L4Tasks.LIST_COUNT] boxes the player ticks by clicking ([openList] sends the ticked ones to `client.Ch2L4TaskListScreen`, which sends a tick back; the server keeps
 * them as the counter [Ch2L4Tasks.TASKLIST]). It is the level's fourth task and opens once the cargo is shipped. The last box done, the director's state begins
 * ([Ch2L4State.DIRECTOR]) and [Ch2L4Director] plays [Ch2L4MeetingScript]: [SCENE] here is the skippable first-person cinematic, with the player held at the anchor
 * [Ch2L4Props.MEET_PLAYER] and the director walking in from the logistics office next door ([walkPath]) to stand at [Ch2L4Props.MEET_DIRECTOR] beside the desk. Server thread only.
 */
object Ch2L4Meeting {

    /** To the client: the boxes ticked (an int of bits). From the client: the box ticked (an int, 1 to [Ch2L4Tasks.LIST_COUNT]). */
    val LIST_OPEN = Identifier(EveryTunnel.MOD_ID, "ch2l4_list_open")
    val LIST_TICK = Identifier(EveryTunnel.MOD_ID, "ch2l4_list_tick")

    /** A player further than this from the terminal (blocks) cannot tick its boxes. */
    private const val REACH = 6.0

    private val data get() = Ch2L4DataLoader.data

    /** What the scene is built from, or null when the level's anchors are missing. */
    private class Places(val frame: SceneFrame, val terminal: Position, val door: Position, val stand: Position)

    private fun places(): Places? {
        val anchors = data.anchors
        val me = anchors.point(Ch2L4Props.MEET_PLAYER) ?: return null
        val terminal = anchors.point(Ch2L4Props.TASKLIST) ?: return null
        val stand = directorAt() ?: return null
        val door = walkPath()?.first() ?: return null
        val frame = SceneFrame(me.position.x, me.position.y, me.position.z, me.yaw.toDouble())
        return Places(frame, Position(terminal.position.x + 0.5, terminal.position.y + 0.7, terminal.position.z + 0.5), door, stand)
    }

    /** The scene's timeline, from the level's anchors alone (the client builds the same one). */
    private fun timeline(@Suppress("UNUSED_PARAMETER") extras: DoubleArray): Timeline {
        val p = places() ?: return Timeline(Cutscene(emptyList(), 1, 1), emptyList(), emptyList())
        return Ch2L4MeetingScript.timeline(p.frame.toLocal(p.terminal), p.frame.toLocal(p.door), p.frame.toLocal(p.stand))
    }

    /**
     * The cinematic: the player is held, its end (played through or skipped) is [Ch2L4Director]'s run. Registered before [Ch2L4Director], so that a death's restart drops the old scene
     * before the director starts the new one.
     */
    val SCENE = Ch2L2GuardScene(
        "meeting", ::timeline, onSkip = { server, player -> Ch2L4Director.runBegins(server, player) },
        idPrefix = "ch2l4_",
        ticks = { tick -> TickProfiler.endServerTick.register { server -> tick(server) } },
        restarts = { drop -> Ch2L4.onStart { player, _ -> drop(player) } },
    )

    fun register() {
        SCENE.register()
        ServerPlayNetworking.registerGlobalReceiver(LIST_TICK) { server, player, _, buf, _ ->
            val n = buf.readInt()
            server.execute { tickBox(player, n) }
        }
    }

    /**
     * Holds [player] at the anchor, looking where the scene starts, and plays the scene for them. False if it cannot play (no anchors, the client cannot receive it):
     * then the run begins at once.
     */
    fun play(player: ServerPlayerEntity): Boolean {
        val p = places() ?: return false
        player.networkHandler.requestTeleport(p.frame.x, p.frame.y, p.frame.z, p.frame.yaw.toFloat(), 0f)
        // Left looking at him when the scene ends, where the scene's last shot looks.
        val dx = p.stand.x - p.frame.x
        val dz = p.stand.z - p.frame.z
        val pitch = -Math.toDegrees(atan2(p.stand.y + Ch2L4MeetingScript.AIM_HEIGHT - (p.frame.y + Ch2L4MeetingScript.EYE), hypot(dx, dz)))
        return SCENE.start(player, p.frame, endLook = doubleArrayOf(Ch2L4Walk.yawOf(dx, dz).toDouble(), pitch), endLookAt = Ch2L4MeetingScript.BANG_TICK)
    }

    /** The places the director walks through for the scene: from the logistics office through the door between the offices to where he stands (the last); null if an anchor is missing. */
    fun walkPath(): List<Position>? {
        val anchors = data.anchors
        val way = (1..Ch2L4Props.MEET_PATH_COUNT).map { anchors.point(Ch2L4Props.meetPath(it))?.position ?: return null }
        return way + (anchors.point(Ch2L4Props.MEET_DIRECTOR)?.position ?: return null)
    }

    /** Where the director stands for the scene (the end of his walk) and which way he faces there: the anchor. */
    fun directorAt(): Position? = data.anchors.point(Ch2L4Props.MEET_DIRECTOR)?.position

    fun directorYaw(): Float = data.anchors.point(Ch2L4Props.MEET_DIRECTOR)?.yaw ?: 180f

    // --- the task list -------------------------------------------------------------------------------

    private fun terminal(): BlockPos? = data.anchors.point(Ch2L4Props.TASKLIST)?.position?.let { BlockPos.ofFloored(it.x, it.y, it.z) }

    private fun counters(player: ServerPlayerEntity) = Ch2Progress.ch2L4Counters(player)

    private fun say(player: ServerPlayerEntity, key: String) = player.sendMessage(Text.translatable("every_tunnel.ch2.l4.dock.$key"), true)

    /** The terminal was used: its list opens (or says why not). */
    fun openList(player: ServerPlayerEntity) {
        val c = counters(player)
        when {
            !Ch2L4Tasks.available(c, Ch2L4Tasks.Task.TASKLIST) -> say(player, "list_locked")
            Ch2L4Tasks.done(c, Ch2L4Tasks.Task.TASKLIST) -> say(player, "list_done")
            else -> sendList(player, c[Ch2L4Tasks.TASKLIST] ?: 0)
        }
    }

    private fun sendList(player: ServerPlayerEntity, bits: Int) {
        if (!ServerPlayNetworking.canSend(player, LIST_OPEN)) return
        val buf = PacketByteBufs.create()
        buf.writeInt(bits)
        ServerPlayNetworking.send(player, LIST_OPEN, buf)
    }

    /** A box [n] ticked on the client: the server checks the player can, keeps it, and answers with the boxes now; the last starts the director. */
    private fun tickBox(player: ServerPlayerEntity, n: Int) {
        val at = terminal() ?: return
        if (!Ch2L4.active(player) || n !in 1..Ch2L4Tasks.LIST_COUNT) return
        if (player.squaredDistanceTo(at.x + 0.5, at.y + 0.5, at.z + 0.5) > REACH * REACH) return
        val c = counters(player)
        if (!Ch2L4Tasks.available(c, Ch2L4Tasks.Task.TASKLIST) || Ch2L4Tasks.done(c, Ch2L4Tasks.Task.TASKLIST)) return
        val now = Ch2L4Tasks.with(c, Ch2L4Tasks.TASKLIST, n)
        val bits = now[Ch2L4Tasks.TASKLIST] ?: 0
        Ch2Progress.setCh2L4Counter(player, Ch2L4Tasks.TASKLIST, bits)
        player.serverWorld.playSound(null, at, ModSounds.TERMINAL_KEY, SoundCategory.BLOCKS, 0.8f, 1f)
        sendList(player, bits)
        if (Ch2L4Tasks.done(now, Ch2L4Tasks.Task.TASKLIST)) {
            player.serverWorld.playSound(null, at, ModSounds.FUSE_POWER, SoundCategory.BLOCKS, 1f, 0.8f)
            EveryTunnel.LOGGER.info("Chapter 2 Level 4: {} finishes the manager's task list", player.gameProfile.name)
            Ch2L4.advanceTo(player, Ch2L4State.DIRECTOR, "the manager's task list is done")
        }
    }
}
