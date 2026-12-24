package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.chapter2.level1.core.Anchor
import daio7771.everytunnel.chapter2.level1.platform.Ch2L1
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2
import daio7771.everytunnel.chapter2.level3.core.Ch2L3Checkpoint
import daio7771.everytunnel.chapter2.level3.core.Ch2L3Crt
import daio7771.everytunnel.chapter2.level3.core.Ch2L3Snapshot
import daio7771.everytunnel.chapter2.level3.core.Ch2L3State
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.chapter2.platform.Ch2Return
import daio7771.everytunnel.chapter2.platform.MapBuild
import daio7771.everytunnel.chapter2.prologue.platform.PrologueSceneHooks
import daio7771.everytunnel.common.config.ConfigManager
import daio7771.everytunnel.common.platform.ChapterRequest
import daio7771.everytunnel.common.platform.ChapterRestarts
import daio7771.everytunnel.common.platform.DeathHooks
import daio7771.everytunnel.common.platform.LightMode
import daio7771.everytunnel.common.platform.TickProfiler
import daio7771.everytunnel.common.systems.ResourceSystem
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
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Chapter 2's Level 3, The Archives, as the rest of the mod sees it, as [Ch2L2] is Level 2: each player's state ([Ch2L3State]), whether
 * they are playing it ([active]: its rules apply to them, `Chapter2`), and its saved game, all in their Chapter 2 progress
 * ([Ch2Progress]). F1 built the map (geometry only: `tools/map/chapter2/ch2l3/`); the reception is where they wake.
 *
 * - **In** ([enter]): from the end of Level 2, or `/et ch2 l3 enter`. The level is built if it is not, the player is out of the chapter's
 *   other levels, their pockets are emptied (nothing is carried over from Level 2), their stamina, thirst and battery are set as
 *   `level.json` says (`start`), the lamps as it says (`lights`), and they stand at [ENTRY_ANCHOR], awake, where the first checkpoint is
 *   taken. From the lift's fall they wake there first ([Ch2L3Wake]), and the checkpoint is taken once they are awake ([wokeUp]).
 * - **On**: walking into a checkpoint's zone ahead of the last one taken takes it: the state, the counters and what they carry are the
 *   saved game ([Ch2L3Snapshot]), and the world's folder gets Chapter 2's marker, so the menu offers CONTINUE ([ChapterRequest.setSaved]).
 * - **CRT screens** ([Ch2L3Crts], F4): using one that saves ([saveAtCrt]) makes the player's state, counters and things the saved game too, and a death
 *   or CONTINUE then brings them back in front of that screen. It does not count as a checkpoint: [Ch2L3Snapshot.reached] stays the last checkpoint.
 * - **Dying** ([ChapterRestarts]): the base game's death, then the player stands at the last place saved (a checkpoint, or in front of a CRT screen), the state and the counters go back
 *   to the ones they had then, what they carry and the offices' props follow the counters ([Ch2L3Objects.sync]), and the level is started
 *   again there ([onStart]).
 * - **CONTINUE** ([continueFromMenu]; with Level 2 finished and this one not begun, Level 2's CONTINUE plays the lift's fall again): the way back to Chapter 1 is kept
 *   ([Ch2Return]), and the player is at the last checkpoint with that checkpoint's state, counters and things, full of health and
 *   resources.
 * - **Out** ([leave]): leaving the world ([Ch2Return]); the saved game stays.
 *
 * Two kinds of listener, as Level 2's: [onStateChange] and [onStart]. Server thread only.
 */
object Ch2L3 {

    /** Told after a player's state changed, from [from] to [to]. */
    fun interface StateListener {
        fun changed(player: ServerPlayerEntity, from: Ch2L3State, to: Ch2L3State)
    }

    /** Told when the level is (re)started for a player at [state]. */
    fun interface StartListener {
        fun started(player: ServerPlayerEntity, state: Ch2L3State)
    }

    /** Where a player arriving from Level 2 wakes. */
    const val ENTRY_ANCHOR = "reception_wake"

    /** How often (ticks) where the players are is looked at. */
    private const val CHECK_EVERY = 5

    /** The screen's fade back from black on arriving or continuing. */
    private const val FADE_IN_SECONDS = 1.5f

    private val listeners = CopyOnWriteArrayList<StateListener>()
    private val starts = CopyOnWriteArrayList<StartListener>()

    private val data get() = Ch2L3DataLoader.data

    fun register() {
        TickProfiler.endServerTick.register(::tick)
        ChapterRestarts.register { player -> if (active(player)) restartFor(player) else null }
        // Back into the catacombs (a command): this level no longer applies, so that a death there is Level 2's.
        Ch2L2.onStart { player, _ -> if (active(player)) leave(player) }
    }

    fun onStateChange(listener: StateListener) {
        listeners += listener
    }

    fun onStart(listener: StartListener) {
        starts += listener
    }

    fun state(player: PlayerEntity): Ch2L3State = Ch2Progress.ch2L3State(player)

    /** The player is playing the level: its rules apply to them. */
    fun active(player: PlayerEntity): Boolean = Ch2Progress.ch2L3Active(player)

    /** The checkpoint the player last took (a CRT screen's save is not one), or null. */
    fun checkpoint(player: PlayerEntity): Ch2L3Checkpoint? = data.level.checkpoint(Ch2Progress.ch2L3Snapshot(player)?.checkpoint)

    /** Puts the player in [to] and tells the listeners; [reason] only goes to the log. False, and nothing happens, if they already are. */
    fun setState(player: ServerPlayerEntity, to: Ch2L3State, reason: String): Boolean {
        val from = state(player)
        if (from == to) return false
        Ch2Progress.setCh2L3State(player, to)
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: {} goes {} -> {} ({})", player.gameProfile.name, from, to, reason)
        for (listener in listeners) {
            try {
                listener.changed(player, from, to)
            } catch (e: Exception) {
                EveryTunnel.LOGGER.error("Chapter 2 Level 3: a state listener failed on {} -> {}", from, to, e)
            }
        }
        return true
    }

    // --- in and out -------------------------------------------------------------------------------

    /**
     * Makes [player] begin the level (see the class): it is built first if it must be, and they go in when it stands; [fadeIn]: the
     * screen, black from the way in, fades back once they are there; [wake]: they come from the lift's fall and wake up first ([Ch2L3Wake]),
     * out of its black. Null if it works or has begun to, else why not.
     */
    fun enter(player: ServerPlayerEntity, fadeIn: Boolean = false, wake: Boolean = false): String? {
        if (data.anchors.point(ENTRY_ANCHOR) == null) return "anchors.json has no anchor called $ENTRY_ANCHOR."
        if (levelWorld(player.server) == null) return "The anchors' dimension ${data.anchors.dimension} is not there."
        val server = player.server
        val id = player.uuid
        return built(server) { server.playerManager.getPlayer(id)?.let { enterNow(it, fadeIn, wake) } }
    }

    private fun enterNow(player: ServerPlayerEntity, fadeIn: Boolean, wake: Boolean) {
        val world = levelWorld(player.server) ?: return
        val start = data.anchors.point(ENTRY_ANCHOR) ?: return
        val level = data.level
        if (Ch2L1.active(player)) Ch2L1.leave(player)
        if (Ch2L2.active(player)) Ch2L2.leave(player)
        Ch2Progress.clearCh2L3(player)
        Ch2Progress.setCh2L3Active(player, true)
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
        setState(player, Ch2L3State.AWAKE, "entering")
        started(player, world, lights = true)
        Ch2L3Objects.sync(player)
        // Waking from the fall, the first checkpoint waits until they are awake (wokeUp), so that leaving before plays the fall again.
        if (!wake || !Ch2L3Wake.start(player, start)) {
            save(player, level.checkpoints.first())
            if (fadeIn || wake) DeathHooks.sendFade(player, 0f, FADE_IN_SECONDS)
        }
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: {} enters at {}", player.gameProfile.name, ENTRY_ANCHOR)
    }

    /**
     * The menu's CONTINUE of Chapter 2: [player], in the world just opened, goes back to Level 3's last checkpoint (see the class). False,
     * and nothing happens, if the level has no saved game.
     */
    fun continueFromMenu(player: ServerPlayerEntity): Boolean {
        val snapshot = Ch2Progress.ch2L3Snapshot(player) ?: return false
        fromMenu(player) {
            val server = player.server
            val id = player.uuid
            if (levelWorld(server) == null) "The anchors' dimension ${data.anchors.dimension} is not there."
            else built(server) { server.playerManager.getPlayer(id)?.let { resume(it, snapshot) } }
        }
        return true
    }

    /**
     * In from the menu: the way back to Chapter 1 is kept and the screen goes black, then [go] (null if it works, else why not). If it
     * cannot, the way back is forgotten and the player stays where they are, told why.
     */
    private fun fromMenu(player: ServerPlayerEntity, go: () -> String?) {
        Ch2Return.keep(player)
        DeathHooks.sendFade(player, 1f, 0f)
        val why = go() ?: return
        EveryTunnel.LOGGER.warn("Chapter 2's CONTINUE: {}", why)
        Ch2Progress.setCh2Return(player, null)
        DeathHooks.sendFade(player, 0f, FADE_IN_SECONDS)
        player.sendMessage(Text.literal(why))
    }

    private fun resume(player: ServerPlayerEntity, snapshot: Ch2L3Snapshot) {
        val world = levelWorld(player.server) ?: return
        // A CRT screen's save stands them in front of that screen, a checkpoint's at its anchor (F4).
        val anchor = data.level.restartAnchor(snapshot.checkpoint) ?: data.level.checkpoints.first().anchor
        val point = data.anchors.point(anchor) ?: data.anchors.point(ENTRY_ANCHOR) ?: return
        Ch2Progress.setCh2L3Active(player, true)
        Ch2Progress.setCh2L3State(player, snapshot.state)
        Ch2Progress.replaceCh2L3Counters(player, snapshot.counters)
        player.closeHandledScreen()
        player.inventory.clear()
        Ch2Progress.ch2L3Inventory(player)?.let { player.inventory.readNbt(it) }
        player.health = player.maxHealth
        ResourceSystem.reset(player.uuid)
        teleport(player, world, point)
        started(player, world, lights = true)
        // What they carry is the saved game's; the counters are the truth, so the objects and the props are set right at once.
        Ch2L3Objects.sync(player)
        DeathHooks.sendFade(player, 0f, FADE_IN_SECONDS)
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: {} continues at {} ({})", player.gameProfile.name, snapshot.checkpoint, snapshot.state)
    }

    /** [player] is out of the level: the rules of the rest of the game apply to them again. Their saved game stays. */
    fun leave(player: ServerPlayerEntity) {
        Ch2Progress.setCh2L3Active(player, false)
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: {} leaves", player.gameProfile.name)
    }

    /** Level 3 and its saved game forgotten (Chapter 2 begun again from the menu). */
    fun forget(player: ServerPlayerEntity) {
        Ch2Progress.clearCh2L3(player)
        ChapterRequest.setSaved(player.server, PrologueSceneHooks.MENU_CHAPTER, false)
    }

    // --- checkpoints and deaths -------------------------------------------------------------------------

    /** Takes [checkpoint]: the saved game is the player's state, counters and things now, and the menu can continue it. */
    private fun save(player: ServerPlayerEntity, checkpoint: Ch2L3Checkpoint) {
        val seed = Ch2Progress.ch2L3Snapshot(player)?.seed ?: 0L
        // A checkpoint moves the story on: it is both where they come back to and how far they got.
        val snapshot = Ch2L3Snapshot(checkpoint.id, state(player), Ch2Progress.ch2L3Counters(player), seed, reached = checkpoint.id)
        Ch2Progress.setCh2L3Snapshot(player, snapshot, player.inventory.writeNbt(NbtList()))
        ChapterRequest.setSaved(player.server, PrologueSceneHooks.MENU_CHAPTER, true)
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: {} reaches the checkpoint {} ({})", player.gameProfile.name, checkpoint.id, snapshot.state)
    }

    /**
     * Saves the game at the CRT screen [crt] (F4): the state, counters and things as of now, and a death or CONTINUE brings the player back in
     * front of it. Unlike a checkpoint it does not move [Ch2L3Snapshot.reached] (how far the story got), so the automatic checkpoints still come in order.
     */
    fun saveAtCrt(player: ServerPlayerEntity, crt: Ch2L3Crt) {
        val old = Ch2Progress.ch2L3Snapshot(player)
        val reached = old?.reached ?: data.level.checkpoints.first().id
        val snapshot = Ch2L3Snapshot(crt.id, state(player), Ch2Progress.ch2L3Counters(player), old?.seed ?: 0L, reached = reached)
        Ch2Progress.setCh2L3Snapshot(player, snapshot, player.inventory.writeNbt(NbtList()))
        ChapterRequest.setSaved(player.server, PrologueSceneHooks.MENU_CHAPTER, true)
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: {} saves at the CRT screen {} ({})", player.gameProfile.name, crt.id, snapshot.state)
    }

    /** [player] is awake in the reception after the lift's fall ([Ch2L3Wake]): the level's first checkpoint, unless they have one. */
    fun wokeUp(player: ServerPlayerEntity) {
        if (Ch2Progress.ch2L3Snapshot(player) == null) save(player, data.level.checkpoints.first())
    }

    /** Takes the checkpoint called [id] for [player] at their state now; false if there is none. */
    fun takeCheckpoint(player: ServerPlayerEntity, id: String): Boolean {
        val checkpoint = data.level.checkpoint(id) ?: return false
        save(player, checkpoint)
        return true
    }

    /** Where a death of [player] brings them back: the last checkpoint, its state again. */
    private fun restartFor(player: ServerPlayerEntity): ChapterRestarts.Restart {
        Ch2L3Library.restart(player)?.let { return it }
        val point = data.level.restartAnchor(Ch2Progress.ch2L3Snapshot(player)?.checkpoint)?.let { data.anchors.point(it) } ?: data.anchors.point(ENTRY_ANCHOR)
        val world = Identifier.tryParse(data.anchors.dimension) ?: player.serverWorld.registryKey.value
        val reset: (ServerPlayerEntity) -> Unit = { p ->
            // The state and the counters go back to the checkpoint's: what was picked up or thrown since is undone (Level 3 rolls back, unlike
            // Levels 1 and 2), and sync puts the pockets and the props as the counters say.
            Ch2Progress.ch2L3Snapshot(p)?.let {
                Ch2Progress.setCh2L3State(p, it.state)
                Ch2Progress.replaceCh2L3Counters(p, it.counters)
            }
            Ch2L3Objects.sync(p)
            levelWorld(p.server)?.let { started(p, it, lights = false) }
            EveryTunnel.LOGGER.info("Chapter 2 Level 3: {} died, back at {} ({})", p.gameProfile.name, Ch2Progress.ch2L3Snapshot(p)?.checkpoint, state(p))
        }
        if (point == null) return ChapterRestarts.Restart(world, player.x, player.y, player.z, player.yaw, player.pitch, reset = reset)
        val p = point.position
        return ChapterRestarts.Restart(world, p.x, p.y, p.z, point.yaw, point.pitch, reset = reset)
    }

    // --- the clock ---------------------------------------------------------------------------------

    private fun tick(server: MinecraftServer) {
        if (server.ticks % CHECK_EVERY != 0) return
        for (player in server.playerManager.playerList) {
            if (!active(player) || !player.isAlive || player.isSpectator || DeathHooks.isDying(player)) continue
            if (player.serverWorld.registryKey.value.toString() != data.anchors.dimension) continue
            val inZone = { id: String -> data.anchors.zone(id)?.box?.contains(player.x, player.y, player.z) == true }
            data.level.checkpointAhead(Ch2Progress.ch2L3Snapshot(player)?.reached, inZone)?.let { save(player, it) }
        }
    }

    // --- helpers ----------------------------------------------------------------------------------

    /** The level stood up (built if it must be), then [whenDone]; null, or why it cannot. */
    private fun built(server: MinecraftServer, whenDone: () -> Unit): String? = when (Ch2L3Build.ask(server, rebuild = false, whenDone)) {
        MapBuild.Asked.BUSY -> "The Archives are being cleared: try again in a moment."
        MapBuild.Asked.FAILED -> "The Archives cannot be built: ${Ch2L3Build.lastProblem}"
        MapBuild.Asked.STARTED, MapBuild.Asked.JOINED, MapBuild.Asked.BUILT -> null
    }

    /** The level started for [player] at their state: the lamps as `level.json` says ([lights]), then the start listeners. */
    private fun started(player: ServerPlayerEntity, world: ServerWorld, lights: Boolean) {
        if (lights) {
            for ((zone, mode) in data.level.lights) Ch2L3Build.zoneLights(world, zone, LightMode.valueOf(mode.uppercase()))
        }
        val state = state(player)
        for (listener in starts) {
            try {
                listener.started(player, state)
            } catch (e: Exception) {
                EveryTunnel.LOGGER.error("Chapter 2 Level 3: a start listener failed at {}", state, e)
            }
        }
    }

    fun levelWorld(server: MinecraftServer): ServerWorld? =
        Identifier.tryParse(data.anchors.dimension)?.let { server.getWorld(RegistryKey.of(RegistryKeys.WORLD, it)) }

    /** Stands [player] at the anchor called [id] (the white area's teleports, [Ch2L3Teleports]); false, and nothing happens, if the level or the anchor is not there. */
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
