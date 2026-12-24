package daio7771.everytunnel.chapter2.level4.platform

import com.mojang.brigadier.arguments.IntegerArgumentType
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.suggestion.SuggestionProvider
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Skip
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Tasks
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.chapter2.platform.MapBuild
import daio7771.everytunnel.common.platform.DevWorlds
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
import net.minecraft.command.CommandSource
import net.minecraft.registry.RegistryKey
import net.minecraft.registry.RegistryKeys
import net.minecraft.server.command.CommandManager
import net.minecraft.server.command.ServerCommandSource
import net.minecraft.text.Text
import net.minecraft.util.Identifier

/**
 * Developer commands for Chapter 2's Level 4 (operator level 2), **only in the development environment and in test jars**
 * ([DevWorlds.commands]), like Level 3's (`/et ch2 l3 ...`), under the same `/et` (Brigadier joins the trees).
 *
 * - `/et ch2 l4 build`: builds the level in the world if it is not built (`build rebuild`: clears and builds it again), where its plan says
 *   (origin 1024, 64, 1792 of the anchors' dimension). Nothing else happens: you stay where you are.
 * - `/et ch2 l4 tp <anchor>`: builds the level if it is not, then takes you to a point of `anchors.json` (the checkpoints, the tasks'
 *   markers, the bunker's rooms...) or to the middle of a zone. It does not begin the level: no state, no checkpoint.
 * - `/et ch2 l4 enter`: you begin the level as if you had come out of the Tesseract ([Ch2L4.enter]): built if it is not, your pockets
 *   emptied, the resources of `level.json`, at `start`, its first checkpoint taken.
 * - `/et ch2 l4 state`: your state. `/et ch2 l4 checkpoint`: the last checkpoint and the state it saved; `checkpoint take <id>`: takes it
 *   as if you had walked into its zone.
 * - `/et ch2 l4 tasks`: the dock's tasks and doors as the counters say ([Ch2L4Tasks.describe]); `tasks set <counter> <value>`: sets a
 *   counter by hand; `tasks reset`: all back to zero.
 * - `/et ch2 l4 director spawn|reset|down|drop`: the director's entrance again (state and counters as they are); him gone and his hits forgotten; him knocked
 *   down at once (the bunker opens); the crane's container dropped now (needs the state `director`: finish the shipment), ignoring its cooldown.
 * - `/et ch2 l4 skip`: the part of the level you are in ([Ch2L4Skip.Part]: a task, a fight or a phase of it, a trap of the house, a corridor) counts as done and you stand at
 *   the beginning of the next, with the state, counters, checkpoint and objective of a game played up to there; `skip <part>`: the same for that part, whatever you are on
 *   (it enters the level if you are not in it). Skipping `boss_2` plays Pale Man 14's death and the end.
 * - `/et ch2 l4 scene meeting|scare|director_death|boss_intro|boss_death`: puts you where that cinematic plays and plays it.
 * - `/et ch2 l4 door open|shut`: the dock's industrial door ([Ch2L4Build.DOCK_DOOR_GATES]) opened or shut, to test both docks.
 *
 * `/et reload` reads Level 4's files again too ([Ch2L4DataLoader]).
 */
object Ch2L4Commands {

    private val ANCHOR_NAMES = SuggestionProvider<ServerCommandSource> { _, builder ->
        CommandSource.suggestMatching(Ch2L4DataLoader.data.anchors.names(), builder)
    }

    private val CHECKPOINT_NAMES = SuggestionProvider<ServerCommandSource> { _, builder ->
        CommandSource.suggestMatching(Ch2L4DataLoader.data.level.checkpoints.map { it.id }, builder)
    }

    private val COUNTER_NAMES = SuggestionProvider<ServerCommandSource> { _, builder ->
        CommandSource.suggestMatching(Ch2L4Tasks.KEYS, builder)
    }

    private val PART_NAMES = SuggestionProvider<ServerCommandSource> { _, builder ->
        CommandSource.suggestMatching(Ch2L4Skip.Part.entries.map { it.id } + Ch2L4Skip.ENDING, builder)
    }

    private val SCENE_NAMES = SuggestionProvider<ServerCommandSource> { _, builder ->
        CommandSource.suggestMatching(Ch2L4Skips.SCENES, builder)
    }

    private fun tell(context: CommandContext<ServerCommandSource>): (String) -> Unit = { reply(context, it) }

    fun register() {
        CommandRegistrationCallback.EVENT.register { dispatcher, _, _ ->
            if (!DevWorlds.commands) return@register
            dispatcher.register(
                CommandManager.literal("et")
                    .requires { it.hasPermissionLevel(2) }
                    .then(
                        CommandManager.literal("ch2").then(
                            CommandManager.literal("l4")
                                .then(CommandManager.literal("enter").executes(::enter))
                                .then(
                                    CommandManager.literal("build").executes { build(it, rebuild = false) }
                                        .then(CommandManager.literal("rebuild").executes { build(it, rebuild = true) }),
                                )
                                .then(
                                    CommandManager.literal("tp").then(
                                        CommandManager.argument("anchor", StringArgumentType.word()).suggests(ANCHOR_NAMES).executes(::teleport),
                                    ),
                                )
                                .then(CommandManager.literal("state").executes(::showState))
                                .then(
                                    CommandManager.literal("checkpoint").executes(::showCheckpoint)
                                        .then(
                                            CommandManager.literal("take").then(
                                                CommandManager.argument("id", StringArgumentType.word()).suggests(CHECKPOINT_NAMES).executes(::takeCheckpoint),
                                            ),
                                        ),
                                )
                                .then(
                                    CommandManager.literal("tasks").executes(::showTasks)
                                        .then(CommandManager.literal("reset").executes(::resetTasks))
                                        .then(
                                            CommandManager.literal("set").then(
                                                CommandManager.argument("counter", StringArgumentType.word()).suggests(COUNTER_NAMES).then(
                                                    CommandManager.argument("value", IntegerArgumentType.integer(0, 1 shl 20)).executes(::setTask),
                                                ),
                                            ),
                                        ),
                                )
                                .then(
                                    CommandManager.literal("door")
                                        .then(CommandManager.literal("open").executes { dockDoor(it, "open") })
                                        .then(CommandManager.literal("shut").executes { dockDoor(it, "shut") }),
                                )
                                .then(
                                    CommandManager.literal("skip").executes { director(it) { p -> Ch2L4Skips.skipCurrent(p, tell(it)) } }
                                        .then(
                                            CommandManager.argument("part", StringArgumentType.word()).suggests(PART_NAMES).executes {
                                                val name = StringArgumentType.getString(it, "part")
                                                director(it) { p -> Ch2L4Skips.skip(p, name, tell(it)) }
                                            },
                                        ),
                                )
                                .then(
                                    CommandManager.literal("scene").then(
                                        CommandManager.argument("name", StringArgumentType.word()).suggests(SCENE_NAMES).executes {
                                            val name = StringArgumentType.getString(it, "name")
                                            director(it) { p -> Ch2L4Skips.scene(p, name, tell(it)) }
                                        },
                                    ),
                                )
                                .then(CommandManager.literal("boss").executes { director(it) { p -> Ch2L4Boss.debugStart(p) } })
                                .then(
                                    CommandManager.literal("director")
                                        .then(CommandManager.literal("spawn").executes { director(it) { p -> Ch2L4Director.debugStart(p) } })
                                        .then(CommandManager.literal("reset").executes { director(it) { p -> Ch2L4Director.debugReset(p); null } })
                                        .then(CommandManager.literal("down").executes { director(it) { p -> Ch2L4Director.debugDown(p) } })
                                        .then(CommandManager.literal("rematch").executes { director(it) { p -> Ch2L4Rematch.debugStart(p) } })
                                        .then(
                                            CommandManager.literal("drop").executes {
                                                director(it) { p -> Ch2L4Director.drop(p, p.serverWorld, ignoreCooldown = true).takeIf { r -> r != "crane_dropping" } }
                                            },
                                        ),
                                ),
                        ),
                    ),
            )
        }
    }

    private fun enter(context: CommandContext<ServerCommandSource>): Int {
        val player = context.source.playerOrThrow
        val why = Ch2L4.enter(player)
        if (why != null) {
            reply(context, why)
            return 0
        }
        reply(context, "Into the Loading Dock's offices (built first if they are not).")
        return 1
    }

    private fun build(context: CommandContext<ServerCommandSource>, rebuild: Boolean): Int {
        val source = context.source
        val done = {
            if (rebuild) Ch2L4.rebuilt(source.server)
            reply(context, "The Loading Dock stands, at its origin 1024, 64, 1792.")
        }
        return when (Ch2L4Build.ask(source.server, rebuild, done)) {
            MapBuild.Asked.BUILT -> { reply(context, "The Loading Dock is built already (build rebuild: again)."); 1 }
            MapBuild.Asked.STARTED -> { reply(context, "Building the Loading Dock (a few seconds)..."); 1 }
            MapBuild.Asked.JOINED -> { reply(context, "It is being built already."); 1 }
            MapBuild.Asked.BUSY -> { reply(context, "The area is being cleared: try again in a moment."); 0 }
            MapBuild.Asked.FAILED -> { reply(context, "The plan cannot be built: ${Ch2L4Build.lastProblem}"); 0 }
        }
    }

    private fun teleport(context: CommandContext<ServerCommandSource>): Int {
        val id = StringArgumentType.getString(context, "anchor")
        val anchors = Ch2L4DataLoader.data.anchors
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
        val asked = Ch2L4Build.ask(source.server, rebuild = false) {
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
            MapBuild.Asked.STARTED -> { reply(context, "Building the Loading Dock (a few seconds)..."); 1 }
            MapBuild.Asked.JOINED -> { reply(context, "It is being built already."); 1 }
            MapBuild.Asked.BUSY -> { reply(context, "The area is being cleared: try again in a moment."); 0 }
            MapBuild.Asked.FAILED -> { reply(context, "The plan cannot be built: ${Ch2L4Build.lastProblem}"); 0 }
        }
    }

    private fun showState(context: CommandContext<ServerCommandSource>): Int {
        val player = context.source.playerOrThrow
        reply(context, "Level 4: ${Ch2L4.state(player)}${if (Ch2L4.active(player)) "" else " (not playing it: /et ch2 l4 enter)"}")
        return 1
    }

    private fun showCheckpoint(context: CommandContext<ServerCommandSource>): Int {
        val player = context.source.playerOrThrow
        val snapshot = Ch2Progress.ch2L4Snapshot(player)
        reply(context, "Level 4 checkpoint: ${snapshot?.let { "${it.checkpoint}, saved at ${it.state}" } ?: "none"}")
        return 1
    }

    private fun takeCheckpoint(context: CommandContext<ServerCommandSource>): Int {
        val player = context.source.playerOrThrow
        val id = StringArgumentType.getString(context, "id")
        if (!Ch2L4.takeCheckpoint(player, id)) {
            reply(context, "No checkpoint called $id. Checkpoints: ${Ch2L4DataLoader.data.level.checkpoints.joinToString { it.id }}")
            return 0
        }
        reply(context, "Checkpoint $id taken (state ${Ch2L4.state(player)}).")
        return 1
    }

    private fun showTasks(context: CommandContext<ServerCommandSource>): Int {
        val player = context.source.playerOrThrow
        reply(context, Ch2L4Tasks.describe(Ch2Progress.ch2L4Counters(player)))
        return 1
    }

    private fun resetTasks(context: CommandContext<ServerCommandSource>): Int {
        val player = context.source.playerOrThrow
        Ch2Progress.replaceCh2L4Counters(player, emptyMap())
        reply(context, "The dock's counters are all zero.")
        return 1
    }

    private fun setTask(context: CommandContext<ServerCommandSource>): Int {
        val player = context.source.playerOrThrow
        val key = StringArgumentType.getString(context, "counter")
        if (key !in Ch2L4Tasks.KEYS) {
            reply(context, "No counter called $key. Counters: ${Ch2L4Tasks.KEYS.joinToString()}")
            return 0
        }
        val counters = Ch2L4Tasks.set(Ch2Progress.ch2L4Counters(player), key, IntegerArgumentType.getInteger(context, "value"))
        Ch2Progress.replaceCh2L4Counters(player, counters)
        reply(context, Ch2L4Tasks.describe(counters))
        return 1
    }

    /** Runs [action] for the player who typed the command; it returns why it could not, or null. */
    private fun director(context: CommandContext<ServerCommandSource>, action: (net.minecraft.server.network.ServerPlayerEntity) -> String?): Int {
        val player = context.source.player
        if (player == null) {
            reply(context, "Only a player can do this.")
            return 0
        }
        val why = action(player)
        reply(context, why ?: "Done.")
        return if (why == null) 1 else 0
    }

    private fun dockDoor(context: CommandContext<ServerCommandSource>, state: String): Int {
        val source = context.source
        val anchors = Ch2L4DataLoader.data.anchors
        val world = Identifier.tryParse(anchors.dimension)?.let { source.server.getWorld(RegistryKey.of(RegistryKeys.WORLD, it)) }
        if (world == null) {
            reply(context, "The anchors' dimension ${anchors.dimension} does not exist in this world.")
            return 0
        }
        val done = Ch2L4Build.DOCK_DOOR_GATES.count { Ch2L4Build.setGate(world, it, state) }
        if (done == 0) {
            reply(context, "The plan has no dock door (is the level built? /et ch2 l4 build).")
            return 0
        }
        reply(context, "The dock's door is $state.")
        return 1
    }

    private fun reply(context: CommandContext<ServerCommandSource>, message: String) {
        context.source.sendFeedback({ Text.literal(message) }, false)
    }
}
