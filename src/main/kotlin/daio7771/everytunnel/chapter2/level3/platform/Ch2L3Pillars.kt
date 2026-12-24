package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.level3.core.ArchiveObject
import daio7771.everytunnel.chapter2.level3.core.ArchiveObjects
import daio7771.everytunnel.chapter2.level3.core.ArchivePillars
import daio7771.everytunnel.chapter2.level3.core.BigDoorScene
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2GuardScene
import daio7771.everytunnel.chapter2.platform.Ch2Blocks
import daio7771.everytunnel.chapter2.platform.Ch2Items
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.core.cutscene.SceneFrame
import daio7771.everytunnel.common.platform.TickProfiler
import daio7771.everytunnel.common.systems.NoiseEvent
import daio7771.everytunnel.common.systems.NoiseSource
import daio7771.everytunnel.common.systems.NoiseSystem
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.player.UseBlockCallback
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.sound.SoundCategory
import net.minecraft.text.Text
import net.minecraft.util.ActionResult
import net.minecraft.util.Hand
import net.minecraft.util.math.BlockPos
import net.minecraft.util.math.Direction
import net.minecraft.util.math.Vec3d
import java.util.UUID

/**
 * The Pillars room's puzzle (F3), in the world: six pillars, each of which takes one of the puzzle objects ([ArchivePillars]: the order is
 * `level.json` `pillars`), and the Big Door that the six open. As the offices' objects are ([Ch2L3Objects]) it is all derived from the level's counters
 * (`placed_<object>`), so a placement, a death (the counters go back to the checkpoint's), a CONTINUE and the developer commands need nothing else:
 *
 * - **Placing**: a right click on a pillar (any of its blocks: the desk, its top, its plaque, its chalk frame, found by where they are, from the
 *   anchors `pillar_slot_<n>`, never by block state) holding a puzzle object, with the main hand, sneaking or not. The right one is counted
 *   ([ArchivePillars.place]), the item goes (the sync takes it) and it stands on the pillar. A wrong one is refused: it stays in the hand, a dull
 *   knock, a line, and a noise a hunter can hear ([noise]; F5). Anything else a click holds, the Loot included, is left alone.
 * - **Props**: [syncWorld] (the end of [Ch2L3Objects.sync]) puts an `archive_prop` on the slot of each pillar that has its object, in the place of the
 *   top's slab (only over that slab, only in loaded chunks), and takes it off a pillar that has not.
 * - **The Big Door** ([syncWorld] too) is open exactly while the six are placed, a seam between two leaves, built shut. The sixth placement plays the
 *   cinematic ([OPENING], [BigDoorScene]) and the door is held back to open in the scene's own beats ([stage]); everything else (entering, CONTINUE,
 *   a death that undoes it) sets the door at once. Skipping the cinematic opens it at once.
 *
 * Singleplayer's world: one set of pillars and one door, which follow the player playing the level. Server thread only.
 */
object Ch2L3Pillars {

    /** How far the door has been let open while its cinematic plays: shut, only the seam, all of it (no cinematic: [OPEN]). */
    private const val SHUT = 0
    private const val SEAM = 1
    private const val OPEN = 2

    private var stage = OPEN

    /** The players watching the door open, and the ticks since it began. */
    private val opening = HashMap<UUID, Int>()

    /** When each player's last refusal was heard (server ticks): a refusal repeated sooner is silent, so that holding the click makes no flood of noise. */
    private val lastReject = HashMap<UUID, Long>()

    private val data get() = Ch2L3DataLoader.data
    private val rules get() = data.level.objects
    private val order get() = data.level.pillars

    /** The door's cinematic: the generic first-person scene with [BigDoorScene]'s timeline; its skip lets the door open at once. */
    val OPENING = Ch2L2GuardScene(
        "bigdoor", { BigDoorScene.timeline() }, onSkip = { server, player -> finishOpening(server, player) },
        idPrefix = "ch2l3_",
        ticks = { tick -> TickProfiler.endServerTick.register { server -> tick(server) } },
        restarts = { drop -> Ch2L3.onStart { player, _ -> drop(player) } },
    )

    fun register() {
        OPENING.register()
        TickProfiler.endServerTick.register(::tick)
        // The level started again (a death, CONTINUE, a command): no cinematic is playing, the door is as the counters say.
        Ch2L3.onStart { player, _ ->
            opening.remove(player.uuid)
            lastReject.remove(player.uuid)
            stage = OPEN
        }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ ->
            opening.remove(handler.player.uuid)
            lastReject.remove(handler.player.uuid)
            stage = OPEN
        }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            opening.clear()
            lastReject.clear()
            stage = OPEN
        }
        // Before vanilla's use of a held item on a block (and its check of a sneaking player), as the desks' props are picked up.
        UseBlockCallback.EVENT.register { player, world, hand, hit ->
            if (hand != Hand.MAIN_HAND) return@register ActionResult.PASS
            val held = Ch2Items.archiveObjectOf(player.mainHandStack.item)
            if (held == null || held.loot) return@register ActionResult.PASS
            if (world.isClient) {
                // Only in the level's own dimension (the client shares the data in a single-player game): anywhere else the click is vanilla's.
                val here = world.registryKey.value.toString() == data.anchors.dimension && pillarOf(hit.blockPos) != null
                return@register if (here) ActionResult.SUCCESS else ActionResult.PASS
            }
            val server = player as? ServerPlayerEntity ?: return@register ActionResult.PASS
            val level = world as? ServerWorld ?: return@register ActionResult.PASS
            use(server, level, hit.blockPos, held)
        }
    }

    // --- the pillars ---------------------------------------------------------------------------------

    /** The block of pillar [pillar]'s slot, from the anchors; null if the data has no such anchor. */
    private fun slotPos(pillar: Int): BlockPos? =
        data.anchors.point(ArchivePillars.slotAnchor(pillar))?.position?.let { BlockPos.ofFloored(it.x, it.y, it.z) }

    /** The way pillar [pillar]'s object faces: at the aisle, back at the player who stands where its anchor looks from. */
    private fun slotFacing(pillar: Int): Direction =
        data.anchors.point(ArchivePillars.slotAnchor(pillar))?.let { Direction.fromRotation(it.yaw.toDouble()).opposite } ?: Direction.NORTH

    /** The pillar (1 to six) that the block at [pos] belongs to, or null (also when the data has no slots). */
    private fun pillarOf(pos: BlockPos): Int? {
        val slots = (1..ArchivePillars.COUNT).map { n -> slotPos(n)?.let { Triple(it.x, it.y, it.z) } ?: return null }
        return ArchivePillars.pillarAt(slots, pos.x, pos.y, pos.z)
    }

    // --- placing ------------------------------------------------------------------------------------

    /**
     * A right click of [player] at the block [pos] holding [held] (a puzzle object): on a pillar of the room, within reach, while they play the
     * level, the object is placed or refused. PASS when the click means nothing here (not a pillar, a pillar already done, an object not owed).
     */
    private fun use(player: ServerPlayerEntity, world: ServerWorld, pos: BlockPos, held: ArchiveObject): ActionResult {
        if (!Ch2L3Objects.canAct(player) || world.registryKey.value.toString() != data.anchors.dimension) return ActionResult.PASS
        val pillar = pillarOf(pos) ?: return ActionResult.PASS
        if (!Ch2L3Objects.withinReach(player, pos)) return ActionResult.PASS
        return when (val result = ArchivePillars.place(Ch2Progress.ch2L3Counters(player), order, pillar, held)) {
            is ArchivePillars.Result.Placed -> {
                place(player, world, pillar, held, result)
                ActionResult.CONSUME
            }
            ArchivePillars.Result.Wrong -> {
                // Refused every time, but the knock and its noise are not repeated within a refusal's cooldown (the Loot's throw cooldown).
                val now = world.server.ticks.toLong()
                val last = lastReject[player.uuid]
                if (last == null || now - last >= rules.lootCooldownTicks) {
                    lastReject[player.uuid] = now
                    reject(player, world, pillar, held)
                }
                ActionResult.CONSUME
            }
            ArchivePillars.Result.Already, ArchivePillars.Result.NotOwed -> ActionResult.PASS
        }
    }

    private fun place(player: ServerPlayerEntity, world: ServerWorld, pillar: Int, obj: ArchiveObject, placed: ArchivePillars.Result.Placed) {
        Ch2Progress.setCh2L3Counter(player, placed.change.key, placed.change.value)
        val counters = Ch2Progress.ch2L3Counters(player)
        // The sixth: the cinematic holds the door shut, so that [Ch2L3Objects.sync] below does not open it before the scene's beats.
        val sixth = ArchivePillars.doorOpen(counters, order)
        val scene = sixth && beginOpening(player)
        Ch2L3Objects.sync(player)
        val at = slotPos(pillar)?.let { Vec3d.ofCenter(it) } ?: player.pos
        world.playSound(null, at.x, at.y, at.z, Ch2Sounds.CH2L3_PILLAR_PLACE, SoundCategory.BLOCKS, 1.0f, 0.95f + world.random.nextFloat() * 0.1f)
        player.sendMessage(
            Text.translatable(
                "every_tunnel.ch2.l3.pillar.placed", Text.translatable("item.${EveryTunnel.MOD_ID}.${obj.itemId}"),
                ArchivePillars.placedCount(counters, order), ArchivePillars.COUNT,
            ),
            true,
        )
        val door = when {
            !sixth -> ""
            scene -> ": the Big Door opens (cinematic)"
            else -> ": the Big Door opens"
        }
        EveryTunnel.LOGGER.info(
            "Chapter 2 Level 3: {} places {} on pillar {} ({}/{}){}", player.gameProfile.name, obj.id, pillar,
            ArchivePillars.placedCount(counters, order), ArchivePillars.COUNT, door,
        )
    }

    private fun reject(player: ServerPlayerEntity, world: ServerWorld, pillar: Int, obj: ArchiveObject) {
        val at = slotPos(pillar)?.let { Vec3d.ofCenter(it) } ?: player.pos
        world.playSound(null, at.x, at.y, at.z, Ch2Sounds.CH2L3_PILLAR_REJECT, SoundCategory.BLOCKS, 1.0f, 0.95f + world.random.nextFloat() * 0.1f)
        player.sendMessage(Text.translatable("every_tunnel.ch2.l3.pillar.wrong"), true)
        noise(world, at, player.uuid)
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: {} puts {} on the wrong pillar ({}): noise {}", player.gameProfile.name, obj.id, pillar, rules.wrongPlaceNoiseRadius)
    }

    /** The noise of an object on the wrong pillar, the one a hunter can hear (F5): source INTERACT, the radius `level.json` `objects.wrongPlaceNoiseRadius`. */
    private fun noise(world: ServerWorld, at: Vec3d, thrower: UUID) {
        NoiseSystem.emit(
            NoiseEvent(NoiseSource.INTERACT, world.registryKey.value.toString(), at.x, at.y, at.z, rules.wrongPlaceNoiseRadius, world.server.ticks.toLong(), thrower),
        )
    }

    // --- keeping the world as the counters say -------------------------------------------------------

    /**
     * Makes the pillars' props and the Big Door agree with [counters], now. Idempotent, and it only touches chunks that are loaded (what was not
     * is put right the next time, [Ch2L3Objects.sync] runs every second).
     */
    fun syncWorld(world: ServerWorld, counters: Map<String, Int>) {
        syncProps(world, counters)
        syncDoor(world, counters)
    }

    private fun syncProps(world: ServerWorld, counters: Map<String, Int>) {
        for (pillar in 1..ArchivePillars.COUNT) {
            val pos = slotPos(pillar) ?: continue
            val obj = ArchivePillars.objectOf(order, pillar) ?: continue
            if (!world.isChunkLoaded(pos)) continue
            val state = world.getBlockState(pos)
            val standing = state.isOf(Ch2Blocks.ARCHIVE_PROP)
            if (ArchiveObjects.placed(counters, obj)) {
                // Only over the top's slab, or to correct a prop of another object: never over empty air or whatever else is there.
                val want = ArchivePropBlock.stateOf(Ch2Blocks.ARCHIVE_PROP, obj, slotFacing(pillar))
                if (standing && state != want || !standing && state.isOf(Ch2Blocks.OFFICE_DESK_TOP)) world.setBlockState(pos, want)
            } else if (standing) {
                world.setBlockState(pos, Ch2L3Objects.DESK_TOP)
            }
        }
    }

    private fun syncDoor(world: ServerWorld, counters: Map<String, Int>) {
        val open = ArchivePillars.doorOpen(counters, order)
        setGate(world, Ch2L3Build.BIG_DOOR_SEAM, if (open && stage >= SEAM) "open" else "shut")
        setGate(world, Ch2L3Build.BIG_DOOR_LEAVES, if (open && stage >= OPEN) "open" else "shut")
    }

    private fun setGate(world: ServerWorld, gate: String, state: String) {
        if (Ch2L3Build.gateLoaded(world, gate)) Ch2L3Build.setGate(world, gate, state)
    }

    // --- the Big Door's cinematic --------------------------------------------------------------------

    /** The door's room-side face, looking into the room (the hall is to the north of it, the room to the south), from the plan's gate; null without one. */
    private fun doorFrame(): SceneFrame? {
        val plan = Ch2L3Build.plan
        val cells = plan.gate(Ch2L3Build.BIG_DOOR_LEAVES)?.cells?.takeIf { it.isNotEmpty() } ?: return null
        val x0 = cells.minOf { plan.worldX(it.x) }
        val x1 = cells.maxOf { plan.worldX(it.x) }
        return SceneFrame((x0 + x1 + 1) / 2.0, plan.worldY(cells.minOf { it.y }).toDouble(), (cells.maxOf { plan.worldZ(it.z) } + 1).toDouble(), 0.0)
    }

    /** Plays the cinematic for [player], the door held shut meanwhile; false (the door then opens at once) if it cannot be played. */
    private fun beginOpening(player: ServerPlayerEntity): Boolean {
        val frame = doorFrame() ?: return false
        stage = SHUT
        if (!OPENING.start(player, frame)) {
            stage = OPEN
            return false
        }
        opening[player.uuid] = 0
        return true
    }

    private fun tick(server: MinecraftServer) {
        if (opening.isEmpty()) return
        val done = mutableListOf<UUID>()
        val dead = mutableListOf<UUID>()
        for (entry in opening.entries) {
            val t = entry.value
            val player = server.playerManager.getPlayer(entry.key)
            if (player != null && !player.isAlive) {
                // Dead mid-scene (the scene drops itself): no beat opens the door for a dead player; the restart's rollback shuts it as the counters then say.
                dead += entry.key
                continue
            }
            if (player == null || t >= BigDoorScene.totalTicks) {
                done += entry.key
                continue
            }
            entry.setValue(t + 1)
            when (t) {
                BigDoorScene.SOUND_AT -> doorSound(server)
                BigDoorScene.SEAM_AT -> raise(server, player, SEAM)
                BigDoorScene.LEAVES_AT -> raise(server, player, OPEN)
            }
        }
        dead.forEach { id ->
            opening.remove(id)
            stage = OPEN
        }
        done.forEach { id ->
            opening.remove(id)
            server.playerManager.getPlayer(id)?.let { finishOpening(server, it) } ?: run { stage = OPEN }
        }
    }

    /** The mechanism's sound, from the door. */
    private fun doorSound(server: MinecraftServer) {
        val world = Ch2L3Objects.levelWorld(server) ?: return
        val frame = doorFrame() ?: return
        world.playSound(null, frame.x, frame.y + 1.5, frame.z - 0.5, Ch2Sounds.CH2L3_DOOR_OPEN, SoundCategory.BLOCKS, 3.0f, 1.0f)
    }

    /** The door is let open as far as [to]. */
    private fun raise(server: MinecraftServer, player: ServerPlayerEntity, to: Int) {
        stage = to
        Ch2L3Objects.levelWorld(server)?.let { syncDoor(it, Ch2Progress.ch2L3Counters(player)) }
    }

    /** The cinematic is over, played through or skipped: the door is as open as the counters say. Idempotent. */
    private fun finishOpening(server: MinecraftServer, player: ServerPlayerEntity) {
        // Skipped before the mechanism began to sound: it sounds now, so that the door never opens in silence.
        val t = opening.remove(player.uuid)
        if (t != null && t < BigDoorScene.SOUND_AT) doorSound(server)
        raise(server, player, OPEN)
        ArchiveHunters.follow(player)
    }

    // --- the developer commands ([Ch2L3Commands]) ------------------------------------------------------

    /** What the pillars and the door say, one line each. */
    fun describe(player: ServerPlayerEntity): List<String> {
        val counters = Ch2Progress.ch2L3Counters(player)
        val lines = (1..ArchivePillars.COUNT).map { n ->
            val obj = ArchivePillars.objectOf(order, n)
            "Pillar $n: ${obj?.id ?: "?"} ${if (ArchivePillars.isPlaced(counters, order, n)) "placed" else "empty"}"
        }
        val open = ArchivePillars.doorOpen(counters, order)
        val summary = "Placed: ${ArchivePillars.placedCount(counters, order)}/${ArchivePillars.COUNT}; the Big Door is ${if (open) "open" else "shut"} by the counters" +
            (if (stage != OPEN) " (its cinematic is holding it)" else "")
        return lines + summary
    }

    /**
     * Counts pillar [pillar] (1 to six, or 0 for all of them) as done, as if its object had been picked up and placed, without a sound or a
     * message and with no cinematic: the props and the door follow through [Ch2L3Objects.sync]. The line to show.
     */
    fun place(player: ServerPlayerEntity, pillar: Int): String {
        val pillars = if (pillar == 0) (1..ArchivePillars.COUNT).toList() else listOf(pillar)
        for (n in pillars) {
            val obj = ArchivePillars.objectOf(order, n) ?: return "No pillar $n: the room has ${ArchivePillars.COUNT}."
            ArchiveObjects.pickUpObject(Ch2Progress.ch2L3Counters(player), obj)?.let { Ch2Progress.setCh2L3Counter(player, it.key, it.value) }
            Ch2Progress.setCh2L3Counter(player, obj.placedCounter, 1)
        }
        Ch2L3Objects.sync(player)
        ArchiveHunters.follow(player)
        return if (pillar == 0) "All six placed." else "Pillar $pillar placed."
    }

    /** Takes back every placement: the six objects are owed again to whoever picked them up, the pillars are empty and the door shut. */
    fun reset(player: ServerPlayerEntity): String {
        for (n in 1..ArchivePillars.COUNT) ArchivePillars.objectOf(order, n)?.let { Ch2Progress.setCh2L3Counter(player, it.placedCounter, 0) }
        opening.remove(player.uuid)
        stage = OPEN
        Ch2L3Objects.sync(player)
        ArchiveHunters.follow(player)
        return "The pillars are empty and the Big Door is shut."
    }
}
