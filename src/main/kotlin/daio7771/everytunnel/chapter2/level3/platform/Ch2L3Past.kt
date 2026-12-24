package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.level3.core.ArchivePast
import daio7771.everytunnel.chapter2.platform.Ch2Blocks
import daio7771.everytunnel.chapter2.platform.Ch2Entities
import daio7771.everytunnel.chapter2.prologue.core.RoomPlan
import daio7771.everytunnel.chapter2.prologue.platform.ScientistEntity
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.platform.CollapseHooks
import daio7771.everytunnel.common.platform.DeathHooks
import daio7771.everytunnel.common.platform.TickProfiler
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.block.Block
import net.minecraft.block.BlockState
import net.minecraft.block.Blocks
import net.minecraft.network.packet.s2c.play.StopSoundS2CPacket
import net.minecraft.registry.Registries
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.sound.SoundCategory
import net.minecraft.sound.SoundEvent
import net.minecraft.util.Identifier
import net.minecraft.util.math.BlockPos
import net.minecraft.util.math.Vec3d
import java.util.UUID

/**
 * The Past (F12A-2, F12A-3): while a player of Chapter 2 Level 3 stands in the hall (`zone_past`) or the lab (`zone_past_lab`) the scene of [ArchivePast] plays
 * behind the cut in the lab's wall. The scientist ([ScientistEntity], spawned at the anchor `past_scientist`) works at his bench and says the prologue's two quiet
 * lines; he notices the player, turns to them and speaks to them; then the corruption: the lamps flicker (swapping `lab_ceiling_light` and `white_concrete`, as
 * `PrologueSceneHooks` does), the white (`every_tunnel:white_void`) eats the lab and the hall block by block from the lab's far end towards the player, the camera
 * shakes and the screen flashes, and the cut to white (`DeathHooks.sendFade`). Every line is played from the scientist (`voice.<id>`, a wide hearing range so it
 * carries across the hall) and its subtitles are drawn by the client ([PACKET], `client.Ch2L3PastSubtitles`).
 *
 * The scene is counted from the tick a player first stands in either zone. It ends when the cut has been held ([ArchivePast.Timeline.endAt]) or when no player
 * stands there any more (they went elsewhere, died, the level restarted, they left the game, the server stopped): the scientist is discarded, every block the white
 * took is put back and every lamp lit, the screen is let go of, and the next visit begins afresh. A scene that ran to its end is not played again until the player
 * has been away from both zones (otherwise it would loop at once). Nothing is saved: the scientist is never saved and the blocks are put right on ending.
 * One scene at a time (singleplayer). What comes after the white is the library ([Ch2L3Library.arrive], F12B-4): a scene that ran to its end hands the player over to it
 * (and only if the library is not there does it close the level with the card, [Ch2L3Lift.card], "To be continued"). The player arrives from the lift's white ([Ch2L3Lift], F12A-4). Server thread only.
 */
object Ch2L3Past {

    /** A voice line's start, for the client's subtitles: the line's id ([String]); empty: nothing shows any more. */
    val PACKET = Identifier(EveryTunnel.MOD_ID, "ch2l3_past_line")

    /** A block the white will take: where and when (the corruption's share, 0 to 1). */
    private class Pending(val pos: BlockPos, val threshold: Double)

    /** The scene running: whose it is, when it began, the scientist, the lamps (and which are lit now) and what the white has done. */
    private class Scene(
        val player: UUID,
        val startTick: Int,
        val scientist: UUID?,
        val stands: Vec3d,
        val yaw: Float,
        val lamps: List<BlockPos>,
        val lit: BooleanArray,
        val timeline: ArchivePast.Timeline,
    ) {
        var nextVoice = 0
        var nextFlash = 0
        var nextShake = 0

        /** The blocks the white will take, in order, once the corruption has begun; how many it has taken. */
        var queue: List<Pending>? = null
        var taken = 0

        /** The blocks the white took (by [BlockPos.asLong]), to put back. */
        val original = LinkedHashMap<Long, BlockState>()

        /** Has the screen been touched by a flash (and so must be let go of)? */
        var screenWhite = false
    }

    /** Blocks are placed without shape updates but with light and listeners, as `PrologueSceneHooks` does. */
    private const val FLAGS = Block.NOTIFY_LISTENERS or Block.FORCE_STATE

    /** Ticks between two looks for a player to start the scene for. */
    private const val CHECK_EVERY = 5

    /** The voice's volume: above 1 it only widens the range (16 blocks per unit), so the lab's voice reaches the hall at a steady level. */
    private const val VOICE_VOLUME = 4f

    /** Where the voice comes from, over the scientist's feet. */
    private const val MOUTH = 1.6

    private val LAMP = Identifier(EveryTunnel.MOD_ID, "lab_ceiling_light")

    private var scene: Scene? = null

    /** The player whose scene ran to its end and has not been away from the zones since. */
    private var finishedFor: UUID? = null

    private val data get() = Ch2L3DataLoader.data

    fun register() {
        TickProfiler.endServerTick.register(::tick)
        // The level is (re)started for a player (a death's restart too): the scene begins afresh when they are back.
        Ch2L3.onStart { player, _ ->
            if (finishedFor == player.uuid) finishedFor = null
            if (scene?.player == player.uuid) end(player.server, completed = false)
        }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, server -> if (scene?.player == handler.player.uuid) end(server, completed = false) }
        // The world is still there when the server is stopping: put the blocks right before it saves.
        ServerLifecycleEvents.SERVER_STOPPING.register { server -> end(server, completed = false) }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            scene = null
            finishedFor = null
        }
    }

    private fun tick(server: MinecraftServer) {
        val running = scene
        if (running == null) {
            if (server.ticks % CHECK_EVERY == 0) findPlayer(server)
            return
        }
        val player = server.playerManager.getPlayer(running.player)
        val world = Ch2L3Objects.levelWorld(server)
        if (player == null || world == null || !watching(player, world)) {
            end(server, completed = false)
            return
        }
        val t = server.ticks - running.startTick
        cue(world, player, running, t)
        if (t >= running.timeline.endAt) end(server, completed = true)
    }

    /** Is [player] playing the level and in the hall or the lab, in the level's world? */
    private fun watching(player: ServerPlayerEntity, world: ServerWorld): Boolean {
        if (!Ch2L3Objects.canAct(player) || player.serverWorld != world) return false
        return listOf(ArchivePast.ZONE, ArchivePast.LAB_ZONE).any { data.anchors.zone(it)?.box?.contains(player.x, player.y, player.z) == true }
    }

    /** Starts the scene for the first player who is in the hall or the lab (and whose last scene is not just over). */
    private fun findPlayer(server: MinecraftServer) {
        if (server.playerManager.playerList.isEmpty()) return
        val world = Ch2L3Objects.levelWorld(server) ?: return
        val done = finishedFor
        if (done != null) {
            // Their scene ran to its end: it is played again only once they have been away from the zones.
            val who = server.playerManager.getPlayer(done)
            if (who == null || !watching(who, world)) finishedFor = null
            return
        }
        val player = server.playerManager.playerList.firstOrNull { watching(it, world) } ?: return
        start(player, world)
    }

    private fun start(player: ServerPlayerEntity, world: ServerWorld) {
        val anchor = data.anchors.point(ArchivePast.SCIENTIST_ANCHOR) ?: return
        val plan = try {
            RoomPlan.load()
        } catch (e: RuntimeException) {
            EveryTunnel.LOGGER.error("Chapter 2 Level 3: the Past's room plan could not be read", e)
            return
        }
        val timeline = try {
            ArchivePast.TIMELINE
        } catch (e: RuntimeException) {
            EveryTunnel.LOGGER.error("Chapter 2 Level 3: the Past's voice lines could not be read", e)
            return
        }
        val stands = Vec3d(anchor.position.x, anchor.position.y, anchor.position.z)
        val scientist = Ch2Entities.SCIENTIST.create(world)?.also {
            it.refreshPositionAndAngles(stands.x, stands.y, stands.z, anchor.yaw, 0f)
            world.spawnEntity(it)
        }
        val lamps = ArchivePast.lamps(plan, stands.x, stands.y, stands.z).map { BlockPos(it.x, it.y, it.z) }
        scene = Scene(player.uuid, player.server.ticks, scientist?.uuid, stands, anchor.yaw, lamps, BooleanArray(lamps.size) { true }, timeline)
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: the Past begins at {}", stands)
    }

    /** The scene's cues [t] ticks in: the lamps, the voices, how he faces, the corruption (white, shake, flashes) and the cut. */
    private fun cue(world: ServerWorld, player: ServerPlayerEntity, scene: Scene, t: Int) {
        val timeline = scene.timeline
        for ((i, pos) in scene.lamps.withIndex()) {
            val on = ArchivePast.lampOn(timeline, t, i)
            if (on == scene.lit[i]) continue
            if (!world.isChunkLoaded(pos)) continue
            scene.lit[i] = on
            world.setBlockState(pos, lampState(on), FLAGS)
        }
        while (scene.nextVoice < timeline.voices.size && timeline.voices[scene.nextVoice].tick <= t) {
            speak(world, player, scene, timeline.voices[scene.nextVoice].id)
            scene.nextVoice++
        }
        face(world, player, scene, t)
        corrupt(world, player, scene, t)
        while (scene.nextShake < timeline.shakes.size && timeline.shakes[scene.nextShake].tick <= t) {
            val shake = timeline.shakes[scene.nextShake++]
            shake(player, shake.strength, shake.ticks)
        }
        while (scene.nextFlash < timeline.flashes.size && timeline.flashes[scene.nextFlash].tick <= t) {
            val flash = timeline.flashes[scene.nextFlash++]
            scene.screenWhite = true
            DeathHooks.sendFade(player, flash.darkness, flash.seconds, DeathHooks.WHITE)
        }
    }

    /** The line [id], said by the scientist (heard from where he stands) with its subtitles on the player's screen. */
    private fun speak(world: ServerWorld, player: ServerPlayerEntity, scene: Scene, id: String) {
        val sound = SoundEvent.of(Identifier(EveryTunnel.MOD_ID, "voice.$id"))
        world.playSound(null, scene.stands.x, scene.stands.y + MOUTH, scene.stands.z, sound, SoundCategory.VOICE, VOICE_VOLUME, 1f)
        sendLine(player, id)
    }

    private fun sendLine(player: ServerPlayerEntity, id: String) {
        if (!ServerPlayNetworking.canSend(player, PACKET)) return
        val buf = PacketByteBufs.create()
        buf.writeString(id)
        ServerPlayNetworking.send(player, PACKET, buf)
    }

    /** From the moment he notices the player he turns to them and keeps looking at them, until the cut. */
    private fun face(world: ServerWorld, player: ServerPlayerEntity, scene: Scene, t: Int) {
        val timeline = scene.timeline
        if (t < timeline.noticeAt || t >= timeline.whiteAt) return
        val scientist = scene.scientist?.let { world.getEntity(it) } as? ScientistEntity ?: return
        val at = ArchivePast.yawToward(scene.stands.x, scene.stands.z, player.x, player.z)
        val share = (t - timeline.noticeAt).toFloat() / ArchivePast.TURN_TICKS
        scientist.refreshPositionAndAngles(scene.stands.x, scene.stands.y, scene.stands.z, ArchivePast.turn(scene.yaw, at, share), 0f)
    }

    /** The white eats the lab and the hall from the corruption's beginning; at the cut everything left goes at once. */
    private fun corrupt(world: ServerWorld, player: ServerPlayerEntity, scene: Scene, t: Int) {
        val timeline = scene.timeline
        if (t < timeline.corruptionAt) return
        val queue = scene.queue ?: queue(world, scene).also { scene.queue = it }
        val share = timeline.share(t)
        val white = Ch2Blocks.WHITE_VOID.defaultState
        while (scene.taken < queue.size && (t >= timeline.whiteAt || queue[scene.taken].threshold <= share)) {
            val pending = queue[scene.taken++]
            scene.original.putIfAbsent(pending.pos.asLong(), world.getBlockState(pending.pos))
            world.setBlockState(pending.pos, white, FLAGS)
        }
    }

    /**
     * Every block of the lab and the hall the white will take, in the order it takes them: not air, not a lamp (they flicker), not a block with an inventory or
     * the like (those are left alone, and so are put back as they were).
     */
    private fun queue(world: ServerWorld, scene: Scene): List<Pending> {
        val lab = data.anchors.zone(ArchivePast.LAB_ZONE)?.box ?: return emptyList()
        val hall = data.anchors.zone(ArchivePast.ZONE)?.box ?: return emptyList()
        val minZ = minOf(lab.minZ, hall.minZ)
        val maxZ = maxOf(lab.maxZ, hall.maxZ)
        val lamps = scene.lamps.map { it.asLong() }.toHashSet()
        val out = ArrayList<Pending>()
        val cursor = BlockPos.Mutable()
        for (box in listOf(lab, hall)) {
            for (x in box.minX..box.maxX) for (y in box.minY..box.maxY) for (z in box.minZ..box.maxZ) {
                cursor.set(x, y, z)
                if (cursor.asLong() in lamps || world.getBlockState(cursor).isAir || world.getBlockEntity(cursor) != null) continue
                out += Pending(cursor.toImmutable(), ArchivePast.whitenThreshold(ArchivePast.depth(z, minZ, maxZ), x, y, z))
            }
        }
        out.sortBy { it.threshold }
        return out
    }

    private fun shake(player: ServerPlayerEntity, strength: Float, ticks: Int) {
        if (!ServerPlayNetworking.canSend(player, CollapseHooks.SHAKE_PACKET_ID)) return
        val buf = PacketByteBufs.create()
        buf.writeFloat(strength)
        buf.writeVarInt(ticks)
        ServerPlayNetworking.send(player, CollapseHooks.SHAKE_PACKET_ID, buf)
    }

    /**
     * The scene is over: the scientist gone, every block the white took put back and every lamp lit again, the subtitles cleared and the screen let go of
     * (if the scene [completed] the card follows over the white; if the player left it the white clears at once and their voice is cut off).
     */
    private fun end(server: MinecraftServer, completed: Boolean) {
        val finished = scene ?: return
        scene = null
        val player = server.playerManager.getPlayer(finished.player)
        if (completed) finishedFor = finished.player
        val world = Ch2L3Objects.levelWorld(server)
        if (world != null) {
            finished.scientist?.let { world.getEntity(it)?.discard() }
            for ((key, state) in finished.original) world.setBlockState(BlockPos.fromLong(key), state, FLAGS)
            for ((i, pos) in finished.lamps.withIndex()) {
                if (finished.lit[i] || !world.isChunkLoaded(pos)) continue
                world.setBlockState(pos, lampState(true), FLAGS)
            }
        }
        if (player != null) {
            sendLine(player, "")
            // The scene ran to its end: the screen stays white and the player is handed over to the library ([Ch2L3Library.arrive]; the card closes the level if it is not there). Cut short: the white is let go of.
            if (completed && !Ch2L3Library.arrive(player)) Ch2L3Lift.card(player)
            else if (finished.screenWhite) DeathHooks.sendFade(player, 0f, 0.5f, DeathHooks.WHITE)
            if (!completed) player.networkHandler.sendPacket(StopSoundS2CPacket(null, SoundCategory.VOICE))
        }
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: the Past ends ({})", if (completed) "played to its end" else "cut short")
    }

    private fun lampState(on: Boolean) = (if (on) Registries.BLOCK.get(LAMP) else Blocks.WHITE_CONCRETE).defaultState
}
