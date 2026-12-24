package daio7771.everytunnel.chapter2.level4.platform

import daio7771.everytunnel.chapter2.level4.core.Ch2L4Cargo
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Props
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Tape
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Tasks
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.platform.LightMode
import daio7771.everytunnel.common.platform.ModSounds
import daio7771.everytunnel.common.platform.NoteHooks
import daio7771.everytunnel.common.platform.TickProfiler
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.player.UseBlockCallback
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.block.BlockState
import net.minecraft.network.packet.s2c.play.StopSoundS2CPacket
import net.minecraft.block.Blocks
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.sound.SoundCategory
import net.minecraft.sound.SoundEvent
import net.minecraft.sound.SoundEvents
import net.minecraft.state.property.BooleanProperty
import net.minecraft.text.Text
import net.minecraft.util.ActionResult
import net.minecraft.util.Hand
import net.minecraft.util.Identifier
import net.minecraft.util.math.BlockPos
import java.util.UUID

/**
 * The Loading Dock's three tasks (the plan's Phase 3), done on blocks the map puts at the `prop_*` anchors ([Ch2L4Props]). Everything is
 * decided by the level's counters ([Ch2L4Tasks], inside the checkpoint's snapshot), and [syncProps] makes the world agree with them, so that a
 * death (the counters go back to the checkpoint's), a CONTINUE and the debug commands need nothing else. No item changes hands: what the player
 * carries is only counted.
 *
 * 1. **The light** (quick): three fuses lie about the dock and the warehouse ([Ch2L4Tasks.FUSES_TAKEN]); each goes into its own slot of the fuse
 *    box by the way in ([Ch2L4Tasks.FUSES]). With the third the dock's and the warehouse's lamps come on ([applyLights]); until then they are off.
 * 2. **The tape** (quick, needs the light): the recorder on the manager's desk plays the emergency call, the author's own recording of a phone call
 *    to the emergency services about a faceless man in the warehouse ([Ch2Sounds.CH2L4_CALL], 71 s), with its subtitles ([CALL_CUES]). The Observant
 *    Guard of the plan is only that voice: there is no creature. Leaving the level or dying stops it.
 * 3. **The last shipment** (long, needs the tape): the crane's panel only accepts a load of exactly the weight `level.json` (`cargo`) gives. The
 *    player hooks containers by clicking them ([Ch2L4Tasks.CONTAINERS]), seals the three leaking drums ([Ch2L4Tasks.LEAKS]) and asks the
 *    panel to check; with the exact load and the leaks sealed, [Ch2L4Tasks.CARGO] is set.
 * 4. **The manager's task list** (the terminal on his desk, [Target.TaskList]): it is [Ch2L4Meeting]'s, which opens it and starts the director's state when done.
 *
 * The industrial door between the docks is opened by a button on each side ([Ch2L4Tasks.DOCK_DOOR]; it stays open): the way to the second fuse.
 *
 * Server thread only. Messages go to the action bar as `every_tunnel.ch2.l4.dock.*`.
 */
object Ch2L4Dock {

    /** What a click can be on. */
    private sealed interface Target {
        data class Fuse(val n: Int) : Target
        data class Slot(val n: Int) : Target
        data class Container(val n: Int) : Target
        data class Leak(val n: Int) : Target
        data object DoorButton : Target
        data object Cassette : Target
        data object Panel : Target
        data object Horn : Target
        data object GarageButton : Target
        data object TaskList : Target
    }

    /** The zones the fuses switch the lamps of. */
    private val LIT_ZONES = listOf("zone_dock", "zone_warehouse")

    /** The gate over the head of the bunker's stairs: shut until the director is down (Phase 4). */
    private const val BUNKER_GATE = "bunker_door"
    private const val GARAGE_GATE = "garage_door"

    /** The text of Rowan's email (`assets/every_tunnel/notes/<lang>/ch2_l4_rowan_email.txt`). */
    private const val NOTE_ID = "ch2_l4_rowan_email"

    /** How often (ticks) the props are put right. */
    private const val SYNC_EVERY = 20

    /**
     * The emergency call of the cassette ([Ch2Sounds.CH2L4_CALL], the author's own recording, 71 s): the second of the recording each line of subtitles
     * (`dock.call.<n>`) appears at, from a first transcript to check against the audio (placeholders to tune), and the length of the recording.
     */
    private val CALL_CUES = listOf(5.0, 8.0, 11.5, 14.0, 17.0, 19.8, 22.4, 26.0, 28.0, 36.5, 39.5, 44.3, 50.2, 53.0, 57.0)
    private const val CALL_SECONDS = 71.0

    /** The action bar fades after about three seconds, so a line is shown again this often (ticks) while it is the current one. */
    private const val SUBTITLE_REFRESH = 40

    /** To the client: the recorder was started (a block position: where the recording is from); `client.Ch2L4TapeSound` plays it, with its volume by the distance ([Ch2L4Tape]). */
    val TAPE_PLAY = Identifier(EveryTunnel.MOD_ID, "ch2l4_tape_play")

    /** A player's call being played: the tick it started at and how many lines have been shown. */
    private class Playing(val start: Int, var shown: Int = 0, var lastShown: Int = 0)

    private val playing = HashMap<UUID, Playing>()

    private val data get() = Ch2L4DataLoader.data

    fun register() {
        UseBlockCallback.EVENT.register { player, world, hand, hit ->
            if (hand != Hand.MAIN_HAND) return@register ActionResult.PASS
            if (world.registryKey.value.toString() != data.anchors.dimension) return@register ActionResult.PASS
            val target = targetAt(hit.blockPos) ?: return@register ActionResult.PASS
            if (world.isClient) return@register ActionResult.SUCCESS
            val server = player as? ServerPlayerEntity ?: return@register ActionResult.PASS
            val level = world as? ServerWorld ?: return@register ActionResult.PASS
            if (!Ch2L4.active(server)) return@register ActionResult.PASS
            use(server, level, target)
            ActionResult.SUCCESS
        }
        TickProfiler.endServerTick.register(::tick)
        NoteHooks.addSource { player, pos -> noteAt(player, pos) }
        Ch2L4.onStart { player, _ -> startedFor(player) }
        Ch2L4.onZone { player, zone ->
            val world = player.serverWorld
            if (zone in LIT_ZONES) applyLights(world, player, zone)
            syncProps(player, world)
        }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ -> playing.remove(handler.player.uuid) }
        ServerLifecycleEvents.SERVER_STOPPED.register { playing.clear() }
    }

    // --- where the things are ----------------------------------------------------------------------

    private fun cell(id: String): BlockPos? = data.anchors.point(id)?.position?.let { BlockPos.ofFloored(it.x, it.y, it.z) }

    /** What the block at [pos] is for, or null. A container is any block of its box, the rest are exactly their anchor's block. */
    private fun targetAt(pos: BlockPos): Target? {
        for (n in 1..Ch2L4Tasks.FUSE_COUNT) {
            if (pos == cell(Ch2L4Props.fuse(n))) return Target.Fuse(n)
            if (pos == cell(Ch2L4Props.fuseSlot(n))) return Target.Slot(n)
        }
        for (n in 1..Ch2L4Tasks.LEAK_COUNT) if (pos == cell(Ch2L4Props.leak(n))) return Target.Leak(n)
        for (n in 1..Ch2L4Props.DOOR_BUTTONS) if (pos == cell(Ch2L4Props.doorButton(n))) return Target.DoorButton
        if (pos == cell(Ch2L4Props.CASSETTE)) return Target.Cassette
        if (pos == cell(Ch2L4Props.PANEL)) return Target.Panel
        if (pos == cell(Ch2L4Props.HORN)) return Target.Horn
        if (pos == cell(Ch2L4Props.GARAGE_BUTTON)) return Target.GarageButton
        if (pos == cell(Ch2L4Props.TASKLIST)) return Target.TaskList
        for (n in 1..Ch2L4Tasks.CONTAINER_COUNT) {
            val c = cell(Ch2L4Props.container(n)) ?: continue
            if (pos.x in c.x until c.x + Ch2L4Props.CONTAINER_LENGTH && pos.z in c.z - 1..c.z + 1 && pos.y in c.y until c.y + Ch2L4Props.CONTAINER_HEIGHT) {
                return Target.Container(n)
            }
        }
        return null
    }

    /** Rowan's email: the note paper at the anchor `prop_note` (read on click by the block itself; this names its text). */
    private fun noteAt(player: ServerPlayerEntity, pos: BlockPos): String? {
        if (player.serverWorld.registryKey.value.toString() != data.anchors.dimension || !Ch2L4.active(player)) return null
        return if (pos == cell(Ch2L4Props.NOTE)) NOTE_ID else null
    }

    // --- the clicks ---------------------------------------------------------------------------------

    private fun counters(player: ServerPlayerEntity) = Ch2Progress.ch2L4Counters(player)

    private fun say(player: ServerPlayerEntity, key: String, vararg args: Any) = player.sendMessage(Text.translatable("every_tunnel.ch2.l4.dock.$key", *args), true)

    private fun sound(world: ServerWorld, pos: BlockPos, event: SoundEvent, volume: Float = 0.9f) =
        world.playSound(null, pos, event, SoundCategory.BLOCKS, volume, 1f)

    private fun use(player: ServerPlayerEntity, world: ServerWorld, target: Target) {
        when (target) {
            is Target.Fuse -> takeFuse(player, world, target.n)
            is Target.Slot -> putFuse(player, world, target.n)
            Target.DoorButton -> openDoor(player, world)
            Target.Cassette -> playTape(player, world)
            Target.Panel -> askPanel(player, world)
            Target.Horn -> say(player, Ch2L4Director.horn(player, world))
            Target.GarageButton -> openGarage(player, world)
            Target.TaskList -> Ch2L4Meeting.openList(player)
            is Target.Container -> hook(player, world, target.n)
            is Target.Leak -> seal(player, world, target.n)
        }
    }

    private fun openDoor(player: ServerPlayerEntity, world: ServerWorld) {
        if ((counters(player)[Ch2L4Tasks.DOCK_DOOR] ?: 0) != 0) return say(player, "door_open")
        Ch2Progress.setCh2L4Counter(player, Ch2L4Tasks.DOCK_DOOR, 1)
        cell(Ch2L4Props.doorButton(1))?.let { world.playSound(null, it, Ch2Sounds.CH2L3_DOOR_OPEN, SoundCategory.BLOCKS, 1f, 1f) }
        say(player, "door_opening")
        syncProps(player, world)
    }

    private fun openGarage(player: ServerPlayerEntity, world: ServerWorld) {
        if ((counters(player)[Ch2L4Tasks.GARAGE_DOOR] ?: 0) != 0) return say(player, "garage_open")
        Ch2Progress.setCh2L4Counter(player, Ch2L4Tasks.GARAGE_DOOR, 1)
        cell(Ch2L4Props.GARAGE_BUTTON)?.let { world.playSound(null, it, Ch2Sounds.CH2L3_DOOR_OPEN, SoundCategory.BLOCKS, 1f, 1f) }
        say(player, "garage_opening")
        syncProps(player, world)
    }

    private fun takeFuse(player: ServerPlayerEntity, world: ServerWorld, n: Int) {
        val c = counters(player)
        if (Ch2L4Tasks.has(c, Ch2L4Tasks.FUSES_TAKEN, n)) return
        Ch2Progress.setCh2L4Counter(player, Ch2L4Tasks.FUSES_TAKEN, Ch2L4Tasks.with(c, Ch2L4Tasks.FUSES_TAKEN, n)[Ch2L4Tasks.FUSES_TAKEN] ?: 0)
        cell(Ch2L4Props.fuse(n))?.let { sound(world, it, SoundEvents.ENTITY_ITEM_PICKUP) }
        say(player, "fuse_taken", ampsOf(n))
        syncProps(player, world)
    }

    /** The rating of fuse [n] as the slot's label says: the fuses of the dock are 10, 15 and 20 A. */
    private fun ampsOf(n: Int): Int = when (n) { 1 -> 10; 2 -> 15; else -> 20 }

    private fun putFuse(player: ServerPlayerEntity, world: ServerWorld, n: Int) {
        val c = counters(player)
        val slot = cell(Ch2L4Props.fuseSlot(n)) ?: return
        when {
            Ch2L4Tasks.has(c, Ch2L4Tasks.FUSES, n) -> say(player, "slot_full")
            !Ch2L4Tasks.has(c, Ch2L4Tasks.FUSES_TAKEN, n) -> {
                sound(world, slot, ModSounds.FUSE_REJECT)
                say(player, "slot_needs", ampsOf(n))
            }
            else -> {
                val now = Ch2L4Tasks.with(c, Ch2L4Tasks.FUSES, n)
                Ch2Progress.setCh2L4Counter(player, Ch2L4Tasks.FUSES, now[Ch2L4Tasks.FUSES] ?: 0)
                sound(world, slot, ModSounds.FUSE_INSERT)
                if (Ch2L4Tasks.done(now, Ch2L4Tasks.Task.FUSES)) {
                    sound(world, slot, ModSounds.FUSE_POWER, 1.2f)
                    say(player, "power_on")
                    for (zone in LIT_ZONES) applyLights(world, player, zone)
                    EveryTunnel.LOGGER.info("Chapter 2 Level 4: {} puts the light back on", player.gameProfile.name)
                } else {
                    say(player, "fuse_in", Ch2L4Tasks.count(now, Ch2L4Tasks.FUSES, Ch2L4Tasks.FUSE_COUNT), Ch2L4Tasks.FUSE_COUNT)
                }
                syncProps(player, world)
            }
        }
    }

    private fun playTape(player: ServerPlayerEntity, world: ServerWorld) {
        val c = counters(player)
        val at = cell(Ch2L4Props.CASSETTE) ?: return
        when {
            !Ch2L4Tasks.available(c, Ch2L4Tasks.Task.CASSETTE) -> {
                sound(world, at, ModSounds.FUSE_REJECT)
                say(player, "no_power")
            }
            Ch2L4Tasks.done(c, Ch2L4Tasks.Task.CASSETTE) -> say(player, "tape_spent")
            else -> {
                Ch2Progress.setCh2L4Counter(player, Ch2L4Tasks.CASSETTE, 1)
                playing[player.uuid] = Playing(player.server.ticks)
                // The client plays it (its volume follows the distance and it keeps running while the player is away); the world's own sound would only reach 16 blocks.
                val buf = PacketByteBufs.create()
                buf.writeBlockPos(at)
                ServerPlayNetworking.send(player, TAPE_PLAY, buf)
                EveryTunnel.LOGGER.info("Chapter 2 Level 4: {} plays the emergency call", player.gameProfile.name)
            }
        }
    }

    private fun hook(player: ServerPlayerEntity, world: ServerWorld, n: Int) {
        val c = counters(player)
        val at = cell(Ch2L4Props.container(n)) ?: return
        when {
            !Ch2L4Tasks.available(c, Ch2L4Tasks.Task.CARGO) -> say(player, "crane_dead")
            Ch2L4Tasks.done(c, Ch2L4Tasks.Task.CARGO) -> say(player, "cargo_done")
            else -> {
                val hooked = Ch2L4Tasks.has(c, Ch2L4Tasks.CONTAINERS, n)
                val now = Ch2L4Tasks.with(c, Ch2L4Tasks.CONTAINERS, n, on = !hooked)
                Ch2Progress.setCh2L4Counter(player, Ch2L4Tasks.CONTAINERS, now[Ch2L4Tasks.CONTAINERS] ?: 0)
                sound(world, at, if (hooked) ModSounds.VALVE_RELEASE else ModSounds.VALVE_TURN)
                val cargo = data.level.cargo
                say(player, if (hooked) "unhooked" else "hooked", n, cargo.weights[n - 1], cargo.load(now), cargo.target)
            }
        }
    }

    private fun seal(player: ServerPlayerEntity, world: ServerWorld, n: Int) {
        val c = counters(player)
        val at = cell(Ch2L4Props.leak(n)) ?: return
        when {
            !Ch2L4Tasks.available(c, Ch2L4Tasks.Task.CARGO) -> say(player, "leak_later")
            Ch2L4Tasks.has(c, Ch2L4Tasks.LEAKS, n) -> say(player, "leak_sealed")
            else -> {
                val now = Ch2L4Tasks.with(c, Ch2L4Tasks.LEAKS, n)
                Ch2Progress.setCh2L4Counter(player, Ch2L4Tasks.LEAKS, now[Ch2L4Tasks.LEAKS] ?: 0)
                sound(world, at, ModSounds.VALVE_TURN)
                say(player, "leak_closed", Ch2L4Tasks.count(now, Ch2L4Tasks.LEAKS, Ch2L4Tasks.LEAK_COUNT), Ch2L4Tasks.LEAK_COUNT)
                syncProps(player, world)
            }
        }
    }

    private fun askPanel(player: ServerPlayerEntity, world: ServerWorld) {
        val c = counters(player)
        val at = cell(Ch2L4Props.PANEL) ?: return
        val cargo = data.level.cargo
        if (!Ch2L4Tasks.available(c, Ch2L4Tasks.Task.CARGO)) return say(player, "panel_dead")
        if (Ch2L4Tasks.done(c, Ch2L4Tasks.Task.CARGO)) return say(player, Ch2L4Director.drop(player, world).let { if (it == "crane_idle") "cargo_done" else it })
        val load = cargo.load(c)
        when (cargo.verdict(c)) {
            Ch2L4Cargo.Verdict.EMPTY -> say(player, "panel_empty", cargo.target, cargo.weights.joinToString(" / "))
            Ch2L4Cargo.Verdict.UNDER -> {
                sound(world, at, ModSounds.FUSE_REJECT)
                say(player, "panel_under", load, cargo.target)
            }
            Ch2L4Cargo.Verdict.OVER -> {
                sound(world, at, ModSounds.FUSE_REJECT)
                say(player, "panel_over", load, cargo.target)
            }
            Ch2L4Cargo.Verdict.EXACT -> {
                val open = Ch2L4Tasks.LEAK_COUNT - Ch2L4Tasks.count(c, Ch2L4Tasks.LEAKS, Ch2L4Tasks.LEAK_COUNT)
                if (open > 0) {
                    sound(world, at, ModSounds.FUSE_REJECT)
                    say(player, "panel_leaks", open)
                } else {
                    Ch2Progress.setCh2L4Counter(player, Ch2L4Tasks.CARGO, 1)
                    sound(world, at, ModSounds.FUSE_POWER, 1.2f)
                    say(player, "panel_done", load)
                    EveryTunnel.LOGGER.info("Chapter 2 Level 4: {} finishes the last shipment", player.gameProfile.name)
                }
            }
        }
    }

    // --- the world follows the counters ---------------------------------------------------------------

    private fun startedFor(player: ServerPlayerEntity) {
        if (playing.remove(player.uuid) != null) player.networkHandler.sendPacket(StopSoundS2CPacket(Ch2Sounds.CH2L4_CALL.id, SoundCategory.BLOCKS))
        val world = Ch2L4.levelWorld(player.server) ?: return
        for (zone in LIT_ZONES) applyLights(world, player, zone)
        syncProps(player, world)
    }

    /** The lamps of [zone] on if the fuses are in, else off (after the director's entrance made them flicker). */
    fun relight(world: ServerWorld, player: ServerPlayerEntity, zone: String) = applyLights(world, player, zone)

    /** The lamps of [zone] on if the fuses are in, else off. */
    private fun applyLights(world: ServerWorld, player: ServerPlayerEntity, zone: String) {
        val lit = Ch2L4Tasks.done(counters(player), Ch2L4Tasks.Task.FUSES)
        Ch2L4Build.zoneLights(world, zone, if (lit) LightMode.ON else LightMode.OFF)
    }

    private fun setFlag(state: BlockState, name: String, value: Boolean): BlockState {
        val property = state.block.stateManager.getProperty(name) as? BooleanProperty ?: return state
        return state.with(property, value)
    }

    /** [pos] holds [want] (the plan's own block when [want] is null, air when [gone]); nothing is touched where the chunk is not loaded. */
    private fun put(world: ServerWorld, pos: BlockPos, gone: Boolean, edit: (BlockState) -> BlockState = { it }) {
        if (!world.isChunkLoaded(pos)) return
        val now = world.getBlockState(pos)
        val want = if (gone) Blocks.AIR.defaultState else Ch2L4Build.planState(pos)?.let(edit) ?: return
        if (now != want) world.setBlockState(pos, want)
    }

    /** The loose fuses, the fuse box and the puddles as the counters say. */
    fun syncProps(player: ServerPlayerEntity, world: ServerWorld) {
        val c = counters(player)
        val powered = Ch2L4Tasks.done(c, Ch2L4Tasks.Task.FUSES)
        val doorState = if ((c[Ch2L4Tasks.DOCK_DOOR] ?: 0) != 0) "open" else "shut"
        for (gate in Ch2L4Build.DOCK_DOOR_GATES) Ch2L4Build.setGate(world, gate, doorState)
        Ch2L4Build.setGate(world, GARAGE_GATE, if ((c[Ch2L4Tasks.GARAGE_DOOR] ?: 0) != 0) "open" else "shut")
        Ch2L4Build.setGate(world, BUNKER_GATE, if ((c[Ch2L4Tasks.BUNKER_OPEN] ?: 0) != 0) "open" else "shut")
        for (n in 1..Ch2L4Tasks.FUSE_COUNT) {
            cell(Ch2L4Props.fuse(n))?.let { put(world, it, gone = Ch2L4Tasks.has(c, Ch2L4Tasks.FUSES_TAKEN, n) || Ch2L4Tasks.has(c, Ch2L4Tasks.FUSES, n)) }
            val inside = Ch2L4Tasks.has(c, Ch2L4Tasks.FUSES, n)
            cell(Ch2L4Props.fuseSlot(n))?.let { put(world, it, gone = false) { s -> setFlag(setFlag(s, "filled", inside), "lit", inside && powered) } }
        }
        for (n in 1..Ch2L4Tasks.LEAK_COUNT) {
            cell(Ch2L4Props.puddle(n))?.let { put(world, it, gone = Ch2L4Tasks.has(c, Ch2L4Tasks.LEAKS, n)) }
        }
        // The director's trail, once his body has gone.
        for (n in 1..Ch2L4Props.TRAIL_COUNT) {
            cell(Ch2L4Props.trail(n))?.let { put(world, it, gone = (c[Ch2L4Tasks.BODY_GONE] ?: 0) == 0) }
        }
    }

    // --- the clock ------------------------------------------------------------------------------------

    private fun tick(server: MinecraftServer) {
        if (playing.isNotEmpty()) playCalls(server)
        if (server.ticks % SYNC_EVERY != 0) return
        for (player in server.playerManager.playerList) {
            if (!Ch2L4.active(player) || player.serverWorld.registryKey.value.toString() != data.anchors.dimension) continue
            syncProps(player, player.serverWorld)
        }
    }

    /** The subtitles of the call: each line from its second on, shown again while it is the current one, and the closing hint when the recording ends. */
    private fun playCalls(server: MinecraftServer) {
        val done = mutableListOf<UUID>()
        for ((id, call) in playing) {
            val player = server.playerManager.getPlayer(id)
            if (player == null || !Ch2L4.active(player) || !player.isAlive) {
                done += id
                continue
            }
            val seconds = (server.ticks - call.start) / 20.0
            // Out of range the recording runs on silent: no subtitles either, and no line is marked as shown, so coming back shows the current one at once.
            val recorder = cell(Ch2L4Props.CASSETTE)
            val near = recorder == null || Ch2L4Tape.audible(Math.sqrt(player.squaredDistanceTo(recorder.x + 0.5, recorder.y + 0.5, recorder.z + 0.5)))
            val current = CALL_CUES.indexOfLast { seconds >= it } + 1
            if (near && current > 0 && (current != call.shown || server.ticks - call.lastShown >= SUBTITLE_REFRESH) && seconds < CALL_SECONDS - 4) {
                call.shown = current
                call.lastShown = server.ticks
                player.sendMessage(Text.translatable("every_tunnel.ch2.l4.dock.call.$current"), true)
            }
            if (seconds >= CALL_SECONDS) {
                say(player, "call_end")
                done += id
            }
        }
        done.forEach { playing.remove(it) }
    }
}
