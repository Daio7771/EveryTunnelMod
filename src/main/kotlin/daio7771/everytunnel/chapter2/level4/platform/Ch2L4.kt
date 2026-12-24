package daio7771.everytunnel.chapter2.level4.platform

import daio7771.everytunnel.chapter2.level1.core.Anchor
import daio7771.everytunnel.chapter2.level1.platform.Ch2L1
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Checkpoint
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Skip
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Snapshot
import daio7771.everytunnel.chapter2.level4.core.Ch2L4State
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Tasks
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.chapter2.platform.Ch2Return
import daio7771.everytunnel.chapter2.platform.MapBuild
import daio7771.everytunnel.chapter2.prologue.platform.PrologueSceneHooks
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.config.ConfigManager
import daio7771.everytunnel.common.platform.ChapterRequest
import daio7771.everytunnel.common.platform.ChapterRestarts
import daio7771.everytunnel.common.platform.DeathHooks
import daio7771.everytunnel.common.platform.LightMode
import daio7771.everytunnel.common.platform.TickProfiler
import daio7771.everytunnel.common.systems.ResourceSystem
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.entity.player.PlayerEntity
import net.minecraft.nbt.NbtList
import net.minecraft.registry.RegistryKey
import net.minecraft.registry.RegistryKeys
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.text.Text
import net.minecraft.util.Identifier
import net.minecraft.util.math.Vec3d
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Chapter 2's Level 4, the Loading Dock and the bunker under it, as the rest of the mod sees it, as [Ch2L3] is Level 3: each player's
 * state ([Ch2L4State]), whether they are playing it ([active]: its rules apply to them, `Chapter2`), the dock's tasks and doors (their
 * counters: `Ch2L4Tasks`) and its saved game ([Ch2L4Snapshot]), all in their Chapter 2 progress ([Ch2Progress]). Phase 1 built the map
 * (`tools/map/chapter2/ch2l4/`); this is its base: the way in, the checkpoints, the saved game and the zones' triggers.
 *
 * - **In** ([enter]): from the Final Level door of Level 3 (the hand-over comes at the end of this phase), or `/et ch2 l4 enter`. The
 *   level is built if it is not, the player is out of the chapter's other levels, their pockets are emptied, their stamina, thirst and
 *   battery are set as `level.json` says (`start`), the lamps as it says (`lights`), and they stand at [ENTRY_ANCHOR] in the corridor of
 *   offices, where the first checkpoint is taken.
 * - **On**: walking into a checkpoint's zone ahead of the last one taken takes it (`level.json`, `checkpoints`: the start, the bunker's
 *   entrance and the studio's door): the state (moved on to the checkpoint's), the counters and what they carry are the saved game, and
 *   the world's folder gets Chapter 2's marker, so the menu offers CONTINUE ([ChapterRequest.setSaved]). Walking into a zone also tells
 *   the zone listeners ([onZone]), the base of every trigger of the later phases; entering the dock moves the state to [Ch2L4State.DOCK].
 * - **Dying** ([ChapterRestarts]): the base game's death, then the player stands at the last checkpoint, the state and the counters go
 *   back to the ones they had then (what was done since is undone, as in Level 3), and the level is started again there ([onStart]).
 * - **CONTINUE** ([continueFromMenu]): the way back to Chapter 1 is kept ([Ch2Return]), and the player is at the last checkpoint with
 *   that checkpoint's state, counters and things, full of health and resources.
 * - **Out** ([leave]): leaving the world ([Ch2Return]); the saved game stays.
 *
 * Three kinds of listener: [onStateChange], [onStart] and [onZone]. Server thread only.
 */
object Ch2L4 {

    /** Told after a player's state changed, from [from] to [to]. */
    fun interface StateListener {
        fun changed(player: ServerPlayerEntity, from: Ch2L4State, to: Ch2L4State)
    }

    /** Told when the level is (re)started for a player at [state]. */
    fun interface StartListener {
        fun started(player: ServerPlayerEntity, state: Ch2L4State)
    }

    /** Told when a player walks into the zone [zone] of `anchors.json` (every zone they were not in a moment ago). */
    fun interface ZoneListener {
        fun entered(player: ServerPlayerEntity, zone: String)
    }

    /** Where a player coming from Level 3 stands: the corridor of offices, out of the Tesseract. */
    const val ENTRY_ANCHOR = "start"

    /** The zone of the dock: entering it moves the state to [Ch2L4State.DOCK]. */
    const val DOCK_ZONE = "zone_dock"

    /** How often (ticks) where the players are is looked at. */
    private const val CHECK_EVERY = 5

    /** The screen's fade back from black on arriving or continuing. */
    private const val FADE_IN_SECONDS = 1.5f

    private val listeners = CopyOnWriteArrayList<StateListener>()
    private val starts = CopyOnWriteArrayList<StartListener>()
    private val zoneListeners = CopyOnWriteArrayList<ZoneListener>()

    /** The zones each playing player was in at the last look, to tell the ones they have walked into. */
    private val inZones = HashMap<UUID, Set<String>>()

    private val data get() = Ch2L4DataLoader.data

    fun register() {
        TickProfiler.endServerTick.register(::tick)
        ChapterRestarts.register { player -> if (active(player)) restartFor(player) else null }
        // Back into an earlier level (a command): this level no longer applies, so that a death there is that level's.
        Ch2L3.onStart { player, _ -> if (active(player)) leave(player) }
        Ch2L2.onStart { player, _ -> if (active(player)) leave(player) }
        onStart { player, _ -> inZones.remove(player.uuid) }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ -> inZones.remove(handler.player.uuid) }
        ServerLifecycleEvents.SERVER_STOPPED.register { inZones.clear() }
    }

    fun onStateChange(listener: StateListener) {
        listeners += listener
    }

    fun onStart(listener: StartListener) {
        starts += listener
    }

    fun onZone(listener: ZoneListener) {
        zoneListeners += listener
    }

    fun state(player: PlayerEntity): Ch2L4State = Ch2Progress.ch2L4State(player)

    /** The player is playing the level: its rules apply to them. */
    fun active(player: PlayerEntity): Boolean = Ch2Progress.ch2L4Active(player)

    /** The checkpoint the player last took, or null. */
    fun checkpoint(player: PlayerEntity): Ch2L4Checkpoint? = data.level.checkpoint(Ch2Progress.ch2L4Snapshot(player)?.checkpoint)

    /** Puts the player in [to] and tells the listeners; [reason] only goes to the log. False, and nothing happens, if they already are. */
    fun setState(player: ServerPlayerEntity, to: Ch2L4State, reason: String): Boolean {
        val from = state(player)
        if (from == to) return false
        Ch2Progress.setCh2L4State(player, to)
        EveryTunnel.LOGGER.info("Chapter 2 Level 4: {} goes {} -> {} ({})", player.gameProfile.name, from, to, reason)
        for (listener in listeners) {
            try {
                listener.changed(player, from, to)
            } catch (e: Exception) {
                EveryTunnel.LOGGER.error("Chapter 2 Level 4: a state listener failed on {} -> {}", from, to, e)
            }
        }
        return true
    }

    /** Moves the player on to [to] unless they are further already; true if it moved. */
    fun advanceTo(player: ServerPlayerEntity, to: Ch2L4State, reason: String): Boolean =
        state(player) < to && setState(player, to, reason)

    // --- in and out -------------------------------------------------------------------------------

    /**
     * Makes [player] begin the level (see the class): it is built first if it must be, and they go in when it stands; [fadeIn]: the
     * screen, black from the way in, fades back once they are there; [then]: told once they are in. Null if it works or has begun to, else why not.
     */
    fun enter(player: ServerPlayerEntity, fadeIn: Boolean = false, then: (ServerPlayerEntity) -> Unit = {}): String? {
        if (data.anchors.point(ENTRY_ANCHOR) == null) return "anchors.json has no anchor called $ENTRY_ANCHOR."
        if (levelWorld(player.server) == null) return "The anchors' dimension ${data.anchors.dimension} is not there."
        val server = player.server
        val id = player.uuid
        return built(server) { server.playerManager.getPlayer(id)?.let { enterNow(it, fadeIn); then(it) } }
    }

    private fun enterNow(player: ServerPlayerEntity, fadeIn: Boolean) {
        val world = levelWorld(player.server) ?: return
        val start = data.anchors.point(ENTRY_ANCHOR) ?: return
        val level = data.level
        if (Ch2L1.active(player)) Ch2L1.leave(player)
        if (Ch2L2.active(player)) Ch2L2.leave(player)
        if (Ch2L3.active(player)) Ch2L3.leave(player)
        Ch2Progress.clearCh2L4(player)
        Ch2Progress.setCh2L4Active(player, true)
        player.closeHandledScreen()
        player.inventory.clear()
        val config = ConfigManager.gameplay
        val resources = ResourceSystem.stateOf(player.uuid, config)
        ResourceSystem.set(
            player.uuid,
            resources.copy(
                stamina = level.startStamina * config.stamina.max,
                thirst = level.startThirst * config.thirst.max,
                battery = level.startBattery * config.flashlight.batteryMaxSeconds,
                exhausted = false,
            ),
        )
        teleport(player, world, start)
        setState(player, Ch2L4State.OFFICES, "entering")
        started(player, world, lights = true)
        save(player, level.checkpoints.first())
        if (fadeIn) DeathHooks.sendFade(player, 0f, FADE_IN_SECONDS)
        EveryTunnel.LOGGER.info("Chapter 2 Level 4: {} enters at {}", player.gameProfile.name, ENTRY_ANCHOR)
    }

    /**
     * The menu's CONTINUE of Chapter 2: [player], in the world just opened, goes back to Level 4's last checkpoint (see the class). False,
     * and nothing happens, if the level has no saved game.
     */
    fun continueFromMenu(player: ServerPlayerEntity): Boolean {
        val snapshot = Ch2Progress.ch2L4Snapshot(player) ?: return false
        Ch2Return.keep(player)
        DeathHooks.sendFade(player, 1f, 0f)
        val server = player.server
        val id = player.uuid
        val why = if (levelWorld(server) == null) "The anchors' dimension ${data.anchors.dimension} is not there."
        else built(server) { server.playerManager.getPlayer(id)?.let { resume(it, snapshot) } }
        if (why != null) {
            EveryTunnel.LOGGER.warn("Chapter 2's CONTINUE: {}", why)
            Ch2Progress.setCh2Return(player, null)
            DeathHooks.sendFade(player, 0f, FADE_IN_SECONDS)
            player.sendMessage(Text.literal(why))
        }
        return true
    }

    private fun resume(player: ServerPlayerEntity, snapshot: Ch2L4Snapshot) {
        val world = levelWorld(player.server) ?: return
        val anchor = data.level.checkpoint(snapshot.checkpoint)?.anchor ?: data.level.checkpoints.first().anchor
        val point = data.anchors.point(anchor) ?: data.anchors.point(ENTRY_ANCHOR) ?: return
        Ch2Progress.setCh2L4Active(player, true)
        Ch2Progress.setCh2L4State(player, snapshot.state)
        Ch2Progress.replaceCh2L4Counters(player, Ch2L4Tasks.restored(snapshot.counters, Ch2Progress.ch2L4Counters(player)))
        player.closeHandledScreen()
        player.inventory.clear()
        Ch2Progress.ch2L4Inventory(player)?.let { player.inventory.readNbt(it) }
        player.health = player.maxHealth
        ResourceSystem.reset(player.uuid)
        teleport(player, world, point)
        started(player, world, lights = true)
        DeathHooks.sendFade(player, 0f, FADE_IN_SECONDS)
        EveryTunnel.LOGGER.info("Chapter 2 Level 4: {} continues at {} ({})", player.gameProfile.name, snapshot.checkpoint, snapshot.state)
    }

    /** [player] is out of the level: the rules of the rest of the game apply to them again. Their saved game stays. */
    fun leave(player: ServerPlayerEntity) {
        Ch2Progress.setCh2L4Active(player, false)
        inZones.remove(player.uuid)
        EveryTunnel.LOGGER.info("Chapter 2 Level 4: {} leaves", player.gameProfile.name)
    }

    /** Level 4 and its saved game forgotten (Chapter 2 begun again from the menu). */
    fun forget(player: ServerPlayerEntity) {
        Ch2Progress.clearCh2L4(player)
        ChapterRequest.setSaved(player.server, PrologueSceneHooks.MENU_CHAPTER, false)
    }

    // --- checkpoints and deaths -------------------------------------------------------------------------

    /** Takes [checkpoint]: the state moves on to its own, and the saved game is the player's state, counters and things now. */
    private fun save(player: ServerPlayerEntity, checkpoint: Ch2L4Checkpoint) {
        advanceTo(player, checkpoint.state, "checkpoint ${checkpoint.id}")
        val snapshot = Ch2L4Snapshot(checkpoint.id, state(player), Ch2Progress.ch2L4Counters(player), reached = checkpoint.id)
        Ch2Progress.setCh2L4Snapshot(player, snapshot, player.inventory.writeNbt(NbtList()))
        ChapterRequest.setSaved(player.server, PrologueSceneHooks.MENU_CHAPTER, true)
        EveryTunnel.LOGGER.info("Chapter 2 Level 4: {} reaches the checkpoint {} ({})", player.gameProfile.name, checkpoint.id, snapshot.state)
    }

    /** Takes the checkpoint called [id] for [player] at their state now; false if there is none. */
    fun takeCheckpoint(player: ServerPlayerEntity, id: String): Boolean {
        val checkpoint = data.level.checkpoint(id) ?: return false
        save(player, checkpoint)
        return true
    }

    /** Where a death of [player] brings them back: the last checkpoint, its state and counters again. */
    private fun restartFor(player: ServerPlayerEntity): ChapterRestarts.Restart {
        val point = data.level.checkpoint(Ch2Progress.ch2L4Snapshot(player)?.checkpoint)?.anchor?.let { data.anchors.point(it) } ?: data.anchors.point(ENTRY_ANCHOR)
        val world = Identifier.tryParse(data.anchors.dimension) ?: player.serverWorld.registryKey.value
        val reset: (ServerPlayerEntity) -> Unit = { p ->
            // What was done since the checkpoint is undone: the state and the counters go back to the saved ones.
            Ch2Progress.ch2L4Snapshot(p)?.let {
                Ch2Progress.setCh2L4State(p, it.state)
                Ch2Progress.replaceCh2L4Counters(p, Ch2L4Tasks.restored(it.counters, Ch2Progress.ch2L4Counters(p)))
            }
            levelWorld(p.server)?.let { started(p, it, lights = false) }
            EveryTunnel.LOGGER.info("Chapter 2 Level 4: {} died, back at {} ({})", p.gameProfile.name, Ch2Progress.ch2L4Snapshot(p)?.checkpoint, state(p))
        }
        if (point == null) return ChapterRestarts.Restart(world, player.x, player.y, player.z, player.yaw, player.pitch, reset = reset)
        val p = point.position
        return ChapterRestarts.Restart(world, p.x, p.y, p.z, point.yaw, point.pitch, reset = reset)
    }

    /**
     * Stands [player], who is playing the level, at the beginning of [part] as if they had played up to there ([Ch2L4Skip]): the checkpoint of that game taken, then the state and
     * the counters (and [extra] ones over them), and the level started again for them as after a death. For the skip command. False if the part's anchor is not on the map.
     */
    fun jump(player: ServerPlayerEntity, part: Ch2L4Skip.Part, extra: Map<String, Int> = emptyMap()): Boolean {
        val point = data.anchors.point(part.anchor) ?: return false
        val world = levelWorld(player.server) ?: return false
        player.closeHandledScreen()
        val (savedState, savedCounters) = Ch2L4Skip.savedAt(part)
        val snapshot = Ch2L4Snapshot(part.checkpoint, savedState, savedCounters, reached = part.checkpoint)
        Ch2Progress.setCh2L4State(player, part.state)
        Ch2Progress.replaceCh2L4Counters(player, Ch2L4Skip.countersAt(part) + extra)
        player.health = player.maxHealth
        ResourceSystem.reset(player.uuid)
        teleport(player, world, point)
        // Whatever was on the screen (the gas, a scene's black) goes with what it was part of.
        DeathHooks.sendFade(player, 0f, 0f, DeathHooks.WHITE)
        started(player, world, lights = true)
        Ch2Progress.setCh2L4Snapshot(player, snapshot, player.inventory.writeNbt(NbtList()))
        ChapterRequest.setSaved(player.server, PrologueSceneHooks.MENU_CHAPTER, true)
        EveryTunnel.LOGGER.info("Chapter 2 Level 4: {} is put at the beginning of {}", player.gameProfile.name, part)
        return true
    }

    // --- the clock ---------------------------------------------------------------------------------

    private fun tick(server: MinecraftServer) {
        if (server.ticks % CHECK_EVERY != 0) return
        for (player in server.playerManager.playerList) {
            if (!active(player) || !player.isAlive || player.isSpectator || DeathHooks.isDying(player)) continue
            if (player.serverWorld.registryKey.value.toString() != data.anchors.dimension) continue
            val now = data.anchors.zones.filter { it.box.contains(player.x, player.y, player.z) }.map { it.id }.toSet()
            val before = inZones.put(player.uuid, now) ?: emptySet()
            for (zone in now - before) enteredZone(player, zone)
            val inZone = { id: String -> id in now }
            data.level.checkpointAhead(Ch2Progress.ch2L4Snapshot(player)?.reached, inZone)?.let { save(player, it) }
        }
    }

    private fun enteredZone(player: ServerPlayerEntity, zone: String) {
        if (zone == DOCK_ZONE) advanceTo(player, Ch2L4State.DOCK, "entered $zone")
        for (listener in zoneListeners) {
            try {
                listener.entered(player, zone)
            } catch (e: Exception) {
                EveryTunnel.LOGGER.error("Chapter 2 Level 4: a zone listener failed at {}", zone, e)
            }
        }
    }

    // --- helpers ----------------------------------------------------------------------------------

    /** The level stood up (built if it must be), then [whenDone]; null, or why it cannot. */
    private fun built(server: MinecraftServer, whenDone: () -> Unit): String? = when (Ch2L4Build.ask(server, rebuild = false, whenDone)) {
        MapBuild.Asked.BUSY -> "The Loading Dock is being cleared: try again in a moment."
        MapBuild.Asked.FAILED -> "The Loading Dock cannot be built: ${Ch2L4Build.lastProblem}"
        MapBuild.Asked.STARTED, MapBuild.Asked.JOINED, MapBuild.Asked.BUILT -> null
    }

    /**
     * The map has just been put back as planned (`build rebuild`): the world follows the progress of whoever is playing again, so what the
     * fuses had off is off and what was taken or opened stays so.
     */
    fun rebuilt(server: MinecraftServer) {
        val world = levelWorld(server) ?: return
        for (player in server.playerManager.playerList) if (active(player)) started(player, world, lights = true)
    }

    /** The level started for [player] at their state: the lamps as `level.json` says ([lights]), then the start listeners. */
    private fun started(player: ServerPlayerEntity, world: ServerWorld, lights: Boolean) {
        if (lights) {
            for ((zone, mode) in data.level.lights) Ch2L4Build.zoneLights(world, zone, LightMode.valueOf(mode.uppercase()))
        }
        val state = state(player)
        for (listener in starts) {
            try {
                listener.started(player, state)
            } catch (e: Exception) {
                EveryTunnel.LOGGER.error("Chapter 2 Level 4: a start listener failed at {}", state, e)
            }
        }
    }

    fun levelWorld(server: MinecraftServer): ServerWorld? =
        Identifier.tryParse(data.anchors.dimension)?.let { server.getWorld(RegistryKey.of(RegistryKeys.WORLD, it)) }

    /** Stands [player] at the anchor called [id]; false, and nothing happens, if the level or the anchor is not there. */
    fun moveTo(player: ServerPlayerEntity, id: String): Boolean {
        val point = data.anchors.point(id) ?: return false
        val world = levelWorld(player.server) ?: return false
        teleport(player, world, point)
        return true
    }

    private fun teleport(player: ServerPlayerEntity, world: ServerWorld, point: Anchor) {
        player.stopRiding()
        player.teleport(world, point.position.x, point.position.y, point.position.z, point.yaw, point.pitch)
        player.velocity = Vec3d.ZERO
        player.fallDistance = 0f
    }
}
