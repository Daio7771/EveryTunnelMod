package daio7771.everytunnel.chapter2.level3.platform

import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.suggestion.SuggestionProvider
import daio7771.everytunnel.chapter2.level3.core.ArchiveLibrary
import daio7771.everytunnel.chapter2.level3.core.ArchiveObject
import daio7771.everytunnel.chapter2.level3.core.ArchivePillars
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.chapter2.platform.MapBuild
import daio7771.everytunnel.common.platform.DevWorlds
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
import net.minecraft.command.CommandSource
import net.minecraft.registry.RegistryKey
import net.minecraft.registry.RegistryKeys
import net.minecraft.server.command.CommandManager
import net.minecraft.server.command.ServerCommandSource
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.text.Text
import net.minecraft.util.Identifier

/**
 * Developer commands for Chapter 2's Level 3 (operator level 2), **only in the development environment**, like Level 2's
 * (`/et ch2 l2 ...`), under the same `/et` (Brigadier joins the two trees).
 *
 * - `/et ch2 l3 enter`: you begin the level as if you had come up from Level 2 ([Ch2L3.enter]): built if it is not, your pockets
 *   emptied, the resources of `level.json`, at `reception_wake`, its first checkpoint taken.
 * - `/et ch2 l3 state`: your state.
 * - `/et ch2 l3 checkpoint`: the last checkpoint and the state it saved.
 * - `/et ch2 l3 goto <anchor>`: builds the level if it is not, then takes you to a point of `anchors.json` (the checkpoints, the CRT screens,
 *   the hunters' posts, the red walls, the pillars, the teleports and the white rooms, which only a teleport reaches otherwise) or to the middle of a zone.
 * - `/et ch2 l3 door open|shut`: the Big Door (the Pillars room's north wall, onto the maze) opened or shut again, to test the maze. While you play
 *   the level it counts all six pillars as placed (or none), as the door follows the counters ([Ch2L3Pillars]); outside it, it moves the door itself.
 * - `/et ch2 l3 pillars`: what the six pillars and the door say ([Ch2L3Pillars.describe]); `pillars reset`: all taken back (the objects are owed again,
 *   the door shuts); `pillars place <1-6|all>`: counts that pillar as done, as if its object were picked up and placed, with no sound and no cinematic.
 * - `/et ch2 l3 hunters`: each hunter's post, state and target ([ArchiveHunters.describe]); `hunters put`: every hunter taken away and one put at each post, as when the
 *   level starts; `hunters clear`: all taken away (they come back when the level starts again); the maze's Distortion Clouds ([ArchiveClouds]) are listed, put and taken away along with them.
 * - `/et ch2 l3 guard`: whether the Unknown Guard easter egg is there ([UnknownGuards.describe]); `guard put`: put it at its anchor whatever the dice said; `guard clear`: take it away.
 * - `/et ch2 l3 chase`: where the chase's wall of void is ([Ch2L3Chase.describe]); stand in the chase's zone (`goto cp5_chase`) to start it.
 * - `/et ch2 l3 redwalls`: the maze's red walls as the counters say ([Ch2L3RedWalls.describe]); `redwalls close|open <1-3|all>`: counts that wall as closed (or open) and the
 *   world follows; `redwalls reset`: all open again.
 * - `/et ch2 l3 crt`: the CRT screens (which save, which only give a hint) and where your game is saved ([Ch2L3Crts.describe]); `crt use <id>`: uses that
 *   screen as a click would, from anywhere (saves if it saves, opens its hint).
 * - `/et ch2 l3 objects`: the offices' objects as the counters, your pockets and the desks say ([Ch2L3Objects.describe]); `objects reset`: all
 *   back on their desks, nothing in your pockets.
 * - `/et ch2 l3 give <object|all>`: counts an object as picked up (its prop goes, the item arrives); for `loot`, the next Loot desk.
 *
 * `/et reload` reads Level 3's files again too ([Ch2L3DataLoader]).
 */
object Ch2L3Commands {

    private val WALL_NAMES = SuggestionProvider<ServerCommandSource> { _, builder ->
        CommandSource.suggestMatching(Ch2L3DataLoader.data.level.redWalls.walls + "all", builder)
    }

    private val ANCHOR_NAMES = SuggestionProvider<ServerCommandSource> { _, builder ->
        CommandSource.suggestMatching(Ch2L3DataLoader.data.anchors.names(), builder)
    }

    private val OBJECT_NAMES = SuggestionProvider<ServerCommandSource> { _, builder ->
        CommandSource.suggestMatching(listOf("all", "wrench") + ArchiveObject.entries.map { it.id }, builder)
    }

    private val CRT_NAMES = SuggestionProvider<ServerCommandSource> { _, builder ->
        CommandSource.suggestMatching(Ch2L3DataLoader.data.level.crts.map { it.id }, builder)
    }

    private val PILLAR_NAMES = SuggestionProvider<ServerCommandSource> { _, builder ->
        CommandSource.suggestMatching(listOf("all") + (1..ArchivePillars.COUNT).map { it.toString() }, builder)
    }

    fun register() {
        CommandRegistrationCallback.EVENT.register { dispatcher, _, _ ->
            if (!DevWorlds.commands) return@register
            dispatcher.register(
                CommandManager.literal("et")
                    .requires { it.hasPermissionLevel(2) }
                    .then(
                        CommandManager.literal("ch2").then(
                            CommandManager.literal("l3")
                                .then(CommandManager.literal("enter").executes(::enter))
                                .then(CommandManager.literal("state").executes(::showState))
                                .then(CommandManager.literal("checkpoint").executes(::showCheckpoint))
                                .then(
                                    CommandManager.literal("goto").then(
                                        CommandManager.argument("anchor", StringArgumentType.word()).suggests(ANCHOR_NAMES).executes(::goto),
                                    ),
                                )
                                .then(
                                    CommandManager.literal("objects").executes(::showObjects)
                                        .then(CommandManager.literal("reset").executes(::resetObjects)),
                                )
                                .then(
                                    CommandManager.literal("give").then(
                                        CommandManager.argument("object", StringArgumentType.word()).suggests(OBJECT_NAMES).executes(::giveObject),
                                    ),
                                )
                                .then(
                                    CommandManager.literal("pillars").executes(::showPillars)
                                        .then(CommandManager.literal("reset").executes(::resetPillars))
                                        .then(
                                            CommandManager.literal("place").then(
                                                CommandManager.argument("pillar", StringArgumentType.word()).suggests(PILLAR_NAMES).executes(::placePillar),
                                            ),
                                        ),
                                )
                                .then(
                                    CommandManager.literal("hunters").executes(::showHunters)
                                        .then(CommandManager.literal("put").executes(::putHunters))
                                        .then(CommandManager.literal("clear").executes(::clearHunters)),
                                )
                                .then(
                                    CommandManager.literal("guard").executes(::showGuard)
                                        .then(CommandManager.literal("put").executes(::putGuard))
                                        .then(CommandManager.literal("clear").executes(::clearGuard)),
                                )
                                .then(CommandManager.literal("chase").executes(::showChase))
                                .then(
                                    CommandManager.literal("redwalls").executes(::showRedWalls)
                                        .then(CommandManager.literal("reset").executes(::resetRedWalls))
                                        .then(
                                            CommandManager.literal("close").then(
                                                CommandManager.argument("wall", StringArgumentType.word()).suggests(WALL_NAMES).executes { setRedWall(it, true) },
                                            ),
                                        )
                                        .then(
                                            CommandManager.literal("open").then(
                                                CommandManager.argument("wall", StringArgumentType.word()).suggests(WALL_NAMES).executes { setRedWall(it, false) },
                                            ),
                                        ),
                                )
                                .then(
                                    CommandManager.literal("crt").executes(::showCrts)
                                        .then(
                                            CommandManager.literal("use").then(
                                                CommandManager.argument("id", StringArgumentType.word()).suggests(CRT_NAMES).executes(::useCrt),
                                            ),
                                        ),
                                )
                                .then(
                                    CommandManager.literal("library").executes(::showLibrary)
                                        .then(CommandManager.literal("start").executes(::startLibrary))
                                        .then(CommandManager.literal("arrive").executes(::arriveLibrary))
                                        .then(CommandManager.literal("fill").executes(::fillLibrary))
                                        .then(CommandManager.literal("end").executes(::endLibrary))
                                        .then(
                                            CommandManager.literal("pale").executes(::showPale)
                                                .then(CommandManager.literal("put").executes(::putPale))
                                                .then(CommandManager.literal("clear").executes(::clearPale)),
                                        ),
                                )
                                .then(
                                    CommandManager.literal("door")
                                        .then(CommandManager.literal("open").executes { bigDoor(it, "open") })
                                        .then(CommandManager.literal("shut").executes { bigDoor(it, "shut") }),
                                ),
                        ),
                    ),
            )
        }
    }

    private fun showLibrary(context: CommandContext<ServerCommandSource>): Int {
        context.source.sendFeedback({ Text.literal(Ch2L3Library.report(context.source.server)) }, false)
        return 1
    }

    /** The library's puzzle begun afresh, and the player stood at its door. */
    private fun startLibrary(context: CommandContext<ServerCommandSource>): Int {
        val player = context.source.playerOrThrow
        val lying = Ch2L3Library.begin(context.source.server)
        if (lying.isEmpty()) {
            context.source.sendError(Text.literal("The library's books could not be put (the level's world or its anchors are not there)."))
            return 0
        }
        Ch2L3.moveTo(player, ArchiveLibrary.ARRIVAL_ANCHOR)
        context.source.sendFeedback({ Text.literal("The library starts afresh: ${lying.size} books lie about.") }, false)
        return 1
    }

    private fun showPale(context: CommandContext<ServerCommandSource>): Int {
        context.source.sendFeedback({ Text.literal(Ch2L3PaleMan.report(context.source.server)) }, false)
        return 1
    }

    private fun putPale(context: CommandContext<ServerCommandSource>): Int {
        if (!Ch2L3PaleMan.put(context.source.server)) {
            context.source.sendError(Text.literal("The Stone Maw could not be put (the level's world or his anchor are not there)."))
            return 0
        }
        context.source.sendFeedback({ Text.literal("The Stone Maw stands at his home.") }, false)
        return 1
    }

    private fun clearPale(context: CommandContext<ServerCommandSource>): Int {
        Ch2L3PaleMan.clear(context.source.server)
        context.source.sendFeedback({ Text.literal("The Stone Maw is gone.") }, false)
        return 1
    }

    /** The end of the Past's hand-over: the white, the arrival, the silence and the white clearing. */
    private fun arriveLibrary(context: CommandContext<ServerCommandSource>): Int {
        if (!Ch2L3Library.arrive(context.source.playerOrThrow)) {
            context.source.sendError(Text.literal("The library could not be entered (the level's world or its anchors are not there)."))
            return 0
        }
        return 1
    }

    /** The library's ending at once (the white from the desk, the Stone Maw still, the door after), without the books. */
    private fun endLibrary(context: CommandContext<ServerCommandSource>): Int {
        val world = Ch2L3.levelWorld(context.source.server)
        if (world == null || Ch2L3LibraryEnd.running) {
            context.source.sendError(Text.literal(if (world == null) "The level's world is not there." else "The ending is already running: use library start to begin the library again."))
            return 0
        }
        Ch2L3LibraryEnd.start(world)
        context.source.sendFeedback({ Text.literal("The white spreads from the desk.") }, false)
        return 1
    }

    private fun fillLibrary(context: CommandContext<ServerCommandSource>): Int {
        val player = context.source.playerOrThrow
        val done = Ch2L3Library.fillAllButOne(context.source.server)
        Ch2L3.moveTo(player, ArchiveLibrary.ARRIVAL_ANCHOR)
        context.source.sendFeedback({ Text.literal("$done books are on the desk; the last one lies somewhere in the library.") }, false)
        return done
    }

    private fun enter(context: CommandContext<ServerCommandSource>): Int {
        val player = context.source.playerOrThrow
        val why = Ch2L3.enter(player)
        if (why != null) {
            reply(context, why)
            return 0
        }
        reply(context, "Into the Archives (built first if they are not).")
        return 1
    }

    private fun goto(context: CommandContext<ServerCommandSource>): Int {
        val id = StringArgumentType.getString(context, "anchor")
        val anchors = Ch2L3DataLoader.data.anchors
        val point = anchors.point(id)
        val zone = anchors.zone(id)
        if (point == null && zone == null) {
            reply(context, "No anchor called $id. Anchors: ${anchors.names().joinToString(", ").ifEmpty { "none" }}")
            return 0
        }
        val source = context.source
        val player = source.playerOrThrow
        val world = Identifier.tryParse(anchors.dimension)?.let { source.server.getWorld(RegistryKey.of(RegistryKeys.WORLD, it)) }
        if (world == null) {
            reply(context, "The anchors' dimension ${anchors.dimension} does not exist in this world.")
            return 0
        }
        val asked = Ch2L3Build.ask(source.server, rebuild = false) {
            player.stopRiding()
            if (point != null) {
                player.teleport(world, point.position.x, point.position.y, point.position.z, point.yaw, point.pitch)
                reply(context, "At $id.")
            } else if (zone != null) {
                val spot = zone.standingPoint()
                player.teleport(world, spot.x, spot.y, spot.z, player.yaw, player.pitch)
                reply(context, "In the middle of zone $id.")
            }
        }
        return when (asked) {
            MapBuild.Asked.BUILT -> 1
            MapBuild.Asked.STARTED -> { reply(context, "Building the Archives (a few seconds)..."); 1 }
            MapBuild.Asked.JOINED -> { reply(context, "They are being built already."); 1 }
            MapBuild.Asked.BUSY -> { reply(context, "The area is being cleared: try again in a moment."); 0 }
            MapBuild.Asked.FAILED -> { reply(context, "The plan cannot be built: ${Ch2L3Build.lastProblem}"); 0 }
        }
    }

    private fun bigDoor(context: CommandContext<ServerCommandSource>, state: String): Int {
        val source = context.source
        // Playing the level, the door follows the counters (the next sync would undo a gate set by hand): all six placed, or none.
        (source.entity as? ServerPlayerEntity)?.takeIf { Ch2L3.active(it) }?.let { player ->
            reply(context, if (state == "open") Ch2L3Pillars.place(player, 0) else Ch2L3Pillars.reset(player))
            return 1
        }
        val world = Identifier.tryParse(Ch2L3DataLoader.data.anchors.dimension)?.let { source.server.getWorld(RegistryKey.of(RegistryKeys.WORLD, it)) }
        if (world == null) {
            reply(context, "The anchors' dimension ${Ch2L3DataLoader.data.anchors.dimension} does not exist in this world.")
            return 0
        }
        val done = Ch2L3Build.BIG_DOOR_GATES.count { Ch2L3Build.setGate(world, it, state) }
        if (done == 0) {
            reply(context, "The plan has no Big Door (is the level built? /et ch2 l3 enter).")
            return 0
        }
        reply(context, "The Big Door is $state.")
        return 1
    }

    private fun showHunters(context: CommandContext<ServerCommandSource>): Int {
        val world = Ch2L3Objects.levelWorld(context.source.server)
        if (world == null) {
            reply(context, "The level's dimension does not exist in this world.")
            return 0
        }
        ArchiveHunters.describe(world).forEach { reply(context, it) }
        return 1
    }

    private fun putHunters(context: CommandContext<ServerCommandSource>): Int {
        val world = Ch2L3Objects.levelWorld(context.source.server) ?: return notPlaying(context)
        reply(context, "${ArchiveHunters.put(world)} hunter(s) put at their posts.")
        return 1
    }

    private fun clearHunters(context: CommandContext<ServerCommandSource>): Int {
        val world = Ch2L3Objects.levelWorld(context.source.server) ?: return notPlaying(context)
        ArchiveHunters.clear(world)
        reply(context, "Hunters taken away.")
        return 1
    }

    private fun showGuard(context: CommandContext<ServerCommandSource>): Int {
        val world = Ch2L3Objects.levelWorld(context.source.server) ?: return notPlaying(context)
        UnknownGuards.describe(world).forEach { reply(context, it) }
        return 1
    }

    private fun putGuard(context: CommandContext<ServerCommandSource>): Int {
        val world = Ch2L3Objects.levelWorld(context.source.server) ?: return notPlaying(context)
        reply(context, if (UnknownGuards.put(world)) "The Unknown Guard is put at its anchor." else "Not put (no anchor, or the world refused it).")
        return 1
    }

    private fun clearGuard(context: CommandContext<ServerCommandSource>): Int {
        val world = Ch2L3Objects.levelWorld(context.source.server) ?: return notPlaying(context)
        UnknownGuards.clear(world)
        reply(context, "The Unknown Guard is taken away.")
        return 1
    }

    private fun showChase(context: CommandContext<ServerCommandSource>): Int {
        reply(context, "Chase: ${Ch2L3Chase.describe()}")
        return 1
    }

    private fun showRedWalls(context: CommandContext<ServerCommandSource>): Int {
        val player = context.source.playerOrThrow
        Ch2L3RedWalls.describe(player).forEach { reply(context, it) }
        return 1
    }

    private fun resetRedWalls(context: CommandContext<ServerCommandSource>): Int {
        val player = context.source.playerOrThrow
        if (!Ch2L3.active(player)) return notPlaying(context)
        Ch2L3RedWalls.reset(player)
        reply(context, "Every red wall is open again.")
        return 1
    }

    /** `redwalls close|open <wall>`: a wall's name, its number (1-3) or `all`. */
    private fun setRedWall(context: CommandContext<ServerCommandSource>, closed: Boolean): Int {
        val player = context.source.playerOrThrow
        if (!Ch2L3.active(player)) return notPlaying(context)
        val arg = StringArgumentType.getString(context, "wall")
        val walls = Ch2L3DataLoader.data.level.redWalls.walls
        val chosen = when {
            arg == "all" -> walls
            arg in walls -> listOf(arg)
            else -> walls.filter { it == "redwall_$arg" }
        }
        if (chosen.isEmpty()) {
            reply(context, "No such wall: $arg (${walls.joinToString()}, or all).")
            return 0
        }
        chosen.forEach { Ch2L3RedWalls.set(player, it, closed) }
        reply(context, "${chosen.joinToString()} ${if (closed) "closed" else "open"}.")
        return chosen.size
    }

    private fun showCrts(context: CommandContext<ServerCommandSource>): Int {
        val player = context.source.playerOrThrow
        Ch2L3Crts.describe(player).lines().forEach { reply(context, it) }
        return 1
    }

    private fun useCrt(context: CommandContext<ServerCommandSource>): Int {
        val player = context.source.playerOrThrow
        if (!Ch2L3.active(player)) return notPlaying(context)
        val id = StringArgumentType.getString(context, "id")
        if (!Ch2L3Crts.activate(player, id)) {
            reply(context, "No CRT screen called $id. Screens: ${Ch2L3DataLoader.data.level.crts.joinToString(", ") { it.id }.ifEmpty { "none" }}")
            return 0
        }
        reply(context, "Used $id.")
        return 1
    }

    private fun showPillars(context: CommandContext<ServerCommandSource>): Int {
        val player = context.source.playerOrThrow
        if (!Ch2L3.active(player)) return notPlaying(context)
        Ch2L3Pillars.describe(player).forEach { reply(context, it) }
        return 1
    }

    private fun resetPillars(context: CommandContext<ServerCommandSource>): Int {
        val player = context.source.playerOrThrow
        if (!Ch2L3.active(player)) return notPlaying(context)
        reply(context, Ch2L3Pillars.reset(player))
        return 1
    }

    private fun placePillar(context: CommandContext<ServerCommandSource>): Int {
        val player = context.source.playerOrThrow
        if (!Ch2L3.active(player)) return notPlaying(context)
        val name = StringArgumentType.getString(context, "pillar")
        val pillar = if (name == "all") 0 else name.toIntOrNull()?.takeIf { it in 1..ArchivePillars.COUNT }
        if (pillar == null) {
            reply(context, "No pillar called $name. Pillars: all, 1 to ${ArchivePillars.COUNT}")
            return 0
        }
        reply(context, Ch2L3Pillars.place(player, pillar))
        return 1
    }

    private fun showObjects(context: CommandContext<ServerCommandSource>): Int {
        val player = context.source.playerOrThrow
        if (!Ch2L3.active(player)) return notPlaying(context)
        Ch2L3Objects.describe(player).forEach { reply(context, it) }
        return 1
    }

    private fun resetObjects(context: CommandContext<ServerCommandSource>): Int {
        val player = context.source.playerOrThrow
        if (!Ch2L3.active(player)) return notPlaying(context)
        reply(context, Ch2L3Objects.reset(player))
        return 1
    }

    private fun giveObject(context: CommandContext<ServerCommandSource>): Int {
        val player = context.source.playerOrThrow
        if (!Ch2L3.active(player)) return notPlaying(context)
        reply(context, Ch2L3Objects.give(player, StringArgumentType.getString(context, "object")))
        return 1
    }

    private fun notPlaying(context: CommandContext<ServerCommandSource>): Int {
        reply(context, "You are not playing Level 3: /et ch2 l3 enter")
        return 0
    }

    private fun showState(context: CommandContext<ServerCommandSource>): Int {
        val player = context.source.playerOrThrow
        reply(context, "Level 3: ${Ch2L3.state(player)}${if (Ch2L3.active(player)) "" else " (not playing it: /et ch2 l3 enter)"}")
        return 1
    }

    private fun showCheckpoint(context: CommandContext<ServerCommandSource>): Int {
        val player = context.source.playerOrThrow
        val snapshot = Ch2Progress.ch2L3Snapshot(player)
        reply(context, "Level 3 checkpoint: ${snapshot?.let { "${it.checkpoint}, saved at ${it.state}" } ?: "none"}")
        return 1
    }

    private fun reply(context: CommandContext<ServerCommandSource>, message: String) {
        context.source.sendFeedback({ Text.literal(message) }, false)
    }
}
