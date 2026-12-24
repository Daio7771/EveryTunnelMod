package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.level3.core.ArchiveObject
import daio7771.everytunnel.chapter2.level3.core.ArchiveObjects
import daio7771.everytunnel.chapter2.level3.core.ArchiveOffice
import daio7771.everytunnel.chapter2.level3.core.ArchiveWrench
import daio7771.everytunnel.chapter2.platform.Ch2Blocks
import daio7771.everytunnel.chapter2.platform.Ch2Items
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.platform.DeathHooks
import daio7771.everytunnel.common.platform.ModBlocks
import daio7771.everytunnel.common.platform.ModItems
import daio7771.everytunnel.common.platform.ModSounds
import daio7771.everytunnel.common.platform.TickProfiler
import daio7771.everytunnel.common.systems.NoiseEvent
import daio7771.everytunnel.common.systems.NoiseSource
import daio7771.everytunnel.common.systems.NoiseSystem
import net.fabricmc.fabric.api.event.player.UseBlockCallback
import net.minecraft.block.BlockState
import net.minecraft.block.Blocks
import net.minecraft.entity.EntityType
import net.minecraft.item.Item
import net.minecraft.item.ItemStack
import net.minecraft.particle.ParticleTypes
import net.minecraft.registry.RegistryKey
import net.minecraft.registry.RegistryKeys
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.sound.SoundCategory
import net.minecraft.sound.SoundEvents
import net.minecraft.text.Text
import net.minecraft.util.ActionResult
import net.minecraft.util.Hand
import net.minecraft.util.Identifier
import net.minecraft.util.math.BlockPos
import net.minecraft.util.math.Box
import net.minecraft.util.math.Direction
import net.minecraft.util.math.Vec3d

/**
 * What the offices of The Archives hold (F2), in the world and in the player's pockets. Everything is decided by the level's counters
 * ([ArchiveObjects], inside the checkpoint's snapshot): a right click on a desk's prop raises one ([pickUp]), a throw of the Loot raises another
 * ([throwLoot]), and [sync] makes the world and the inventory agree with them, so a pickup, a throw, a drop, a death (the counters go back to the
 * checkpoint's, `Ch2L3`), a CONTINUE and F3's placements need nothing else:
 *
 * - **Props**: a prop stands on its desk (the block `archive_prop` at the anchor `prop_<office>`, in the place of the desk's middle slab, which its
 *   model carries) exactly while its office's counter is 0; once it is picked up the desk's slab is back ([DESK_TOP]). Only chunks that are
 *   loaded are touched, never forced; a prop whose chunk was not loaded is put right the next time ([CHECK_TICKS]).
 * - **Items** are locked to the player, as Level 1's key items are (`Ch2L1KeyItems`; no mixin): every [CHECK_TICKS] the ones lying on the ground
 *   in the level are deleted, and the inventory is set to exactly what the counters say is owed: the missing are given, the extra removed (also
 *   from the cursor and from slots that are not the player's own, a crafting grid, a container, which would hand them back doubled).
 * - **Loot** is thrown with a right click ([ThrownLootEntity]); where it lands it makes a noise ([lootLanded]).
 * - **Pillars and the Big Door** (F3, [Ch2L3Pillars]) are kept the same way: [sync] ends by asking it to put the placed objects on their pillars and
 *   the door as the counters say.
 *
 * - **The wrench** (F5.5, [ArchiveWrench]) is kept the same way: a Level 5 wrench block lies on the Theater's stage (the anchor `wrench`) while
 *   `wrench_taken` is 0, the item is owed while it is picked up and not broken, and a blow of it on an Archivist ([strike]) kills it, counted in
 *   `wrench_kills` and `killed_<post>`; the wrench breaks at `objects.wrenchUses` kills.
 *
 * Singleplayer's world: one level, one set of props, which follow the first player playing it. Server thread only.
 */
object Ch2L3Objects {

    /** How often (ticks) the ground, the inventory and the props are looked at. */
    private const val CHECK_TICKS = 20

    /** Blocks around the level's cleared box where a dropped object is still deleted (a drop travels a few). */
    private const val GROUND_MARGIN = 8

    /** Blocks added to `objects.pickupReach` (measured to a block's middle). */
    private const val REACH_SLACK = 0.5

    /** Almost straight: the arc is the fall, not the aim (as the pipe's). */
    private const val THROW_DIVERGENCE = 0.4f

    /** The anchor of the wrench's spot. */
    private const val WRENCH_ANCHOR = "wrench"

    /** What the desk has where its prop was (the map's `desk_top`: a bottom [Ch2Blocks.OFFICE_DESK_TOP] slab): the prop block replaces it and gives it back. */
    internal val DESK_TOP: BlockState get() = Ch2Blocks.OFFICE_DESK_TOP.defaultState

    private val data get() = Ch2L3DataLoader.data
    private val rules get() = data.level.objects

    fun register() {
        TickProfiler.endServerTick.register(::tick)
        // Before vanilla's check of a sneaking player holding something (which skips the block's own onUse and uses the held item: with the Loot in
        // hand, a throw at their feet), so a prop is picked up sneaking too. The client takes the click as used (hand swing); the server decides.
        UseBlockCallback.EVENT.register { player, world, hand, hit ->
            if (hand != Hand.MAIN_HAND) return@register ActionResult.PASS
            val state = world.getBlockState(hit.blockPos)
            // The wrench's block is the base game's loot block, which would hand the item over by itself: here the counters do it.
            val isWrench = state.isOf(ModBlocks.LOOT_WRENCH) && hit.blockPos == wrenchPos()
            if (!isWrench && !state.isOf(Ch2Blocks.ARCHIVE_PROP)) return@register ActionResult.PASS
            if (world.isClient) return@register ActionResult.SUCCESS
            val server = player as? ServerPlayerEntity ?: return@register if (isWrench) ActionResult.FAIL else ActionResult.PASS
            val level = world as? ServerWorld ?: return@register ActionResult.PASS
            if (isWrench) pickUpWrench(server, level, hit.blockPos) else pickUp(server, level, hit.blockPos)
        }
    }

    // --- the desks ----------------------------------------------------------------------------------

    /** The block where [office]'s prop stands, from the anchors; null if the data has no such anchor. */
    private fun propPos(office: ArchiveOffice): BlockPos? =
        data.anchors.point(office.anchor)?.position?.let { BlockPos.ofFloored(it.x, it.y, it.z) }

    /** The way [office]'s prop faces: back at the player who stands where the anchor looks from. */
    private fun propFacing(office: ArchiveOffice): Direction =
        data.anchors.point(office.anchor)?.let { Direction.fromRotation(it.yaw.toDouble()).opposite } ?: Direction.NORTH

    /** The office whose prop stands at [pos], or null. */
    private fun officeAt(pos: BlockPos): ArchiveOffice? = ArchiveOffice.entries.firstOrNull { propPos(it) == pos }

    /** The block where the wrench lies (the anchor `wrench`), or null if the data has no such anchor. */
    private fun wrenchPos(): BlockPos? = data.anchors.point(WRENCH_ANCHOR)?.position?.let { BlockPos.ofFloored(it.x, it.y, it.z) }

    // --- picking up ---------------------------------------------------------------------------------

    /**
     * [pos] is within [player]'s reach for a prop or a pillar: from the eye to the block's middle, with half a block over (the vanilla reach is
     * measured to the point aimed at, never to the middle).
     */
    internal fun withinReach(player: ServerPlayerEntity, pos: BlockPos): Boolean {
        val reach = rules.pickupReach + REACH_SLACK
        return player.eyePos.squaredDistanceTo(Vec3d.ofCenter(pos)) <= reach * reach
    }

    /**
     * A right click of [player] on the block at [pos]: if it is an office's prop, within reach, and the player is playing the level, the object is
     * theirs (its counter, the item, the sound, the line on the action bar) and the prop is gone. PASS when the click means nothing here.
     */
    fun pickUp(player: ServerPlayerEntity, world: ServerWorld, pos: BlockPos): ActionResult {
        if (!canAct(player) || world.registryKey.value.toString() != data.anchors.dimension) return ActionResult.PASS
        val office = officeAt(pos) ?: return ActionResult.PASS
        if (!withinReach(player, pos)) return ActionResult.PASS
        val change = ArchiveObjects.pickUp(Ch2Progress.ch2L3Counters(player), office)
        // A prop standing where the counters say it is gone (a stale block): just take it away, nothing is given twice.
        if (change == null) {
            world.setBlockState(pos, DESK_TOP)
            return ActionResult.CONSUME
        }
        Ch2Progress.setCh2L3Counter(player, change.key, change.value)
        world.setBlockState(pos, DESK_TOP)
        sync(player)
        world.playSound(
            null, pos.x + 0.5, pos.y + 0.5, pos.z + 0.5, Ch2Sounds.CH2L3_OBJECT_PICKUP, SoundCategory.PLAYERS, 1.0f,
            0.95f + world.random.nextFloat() * 0.1f,
        )
        player.sendMessage(Text.translatable("every_tunnel.ch2.l3.object.pickup", Text.translatable("item.${EveryTunnel.MOD_ID}.${office.obj.itemId}")), true)
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: {} picks up {} ({})", player.gameProfile.name, office.obj.id, office.id)
        return ActionResult.CONSUME
    }

    // --- the wrench ---------------------------------------------------------------------------------

    /**
     * A right click of [player] on the wrench's block at [pos]: within reach and playing the level, the wrench is theirs (its counter, the item,
     * the sound, the line on the action bar) and the block is gone. A click that cannot count (too far, not playing) does nothing, and the base
     * loot block never hands the item over by itself.
     */
    private fun pickUpWrench(player: ServerPlayerEntity, world: ServerWorld, pos: BlockPos): ActionResult {
        if (!canAct(player) || world.registryKey.value.toString() != data.anchors.dimension || !withinReach(player, pos)) return ActionResult.CONSUME
        val change = ArchiveWrench.pickUp(Ch2Progress.ch2L3Counters(player))
        world.setBlockState(pos, Blocks.AIR.defaultState)
        if (change == null) return ActionResult.CONSUME // a stale block: taken away, nothing given twice
        Ch2Progress.setCh2L3Counter(player, change.key, change.value)
        sync(player)
        world.playSound(
            null, pos.x + 0.5, pos.y + 0.5, pos.z + 0.5, Ch2Sounds.CH2L3_OBJECT_PICKUP, SoundCategory.PLAYERS, 1.0f,
            0.95f + world.random.nextFloat() * 0.1f,
        )
        player.sendMessage(Text.translatable("every_tunnel.ch2.l3.wrench.pickup", rules.wrenchUses), true)
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: {} picks up the wrench", player.gameProfile.name)
        return ActionResult.CONSUME
    }

    /**
     * [player]'s blow with the wrench lands on [hunter]: if the counters owe them the wrench and that Archivist is alive, it dies (its post's counter,
     * a poof of smoke), the kill is counted and, at `objects.wrenchUses`, the wrench breaks (the sync takes it away the next tick, never in the
     * middle of the swing). False when the blow kills nothing (the caller then lets vanilla refuse the damage). Placeholder look and sound until F9.
     */
    fun strike(player: ServerPlayerEntity, hunter: ArchiveHunterEntity): Boolean {
        val post = hunter.postId ?: return false
        val world = hunter.world as? ServerWorld ?: return false
        if (!canAct(player)) return false
        val changes = ArchiveWrench.kill(Ch2Progress.ch2L3Counters(player), rules.wrenchUses, post) ?: return false
        for (c in changes) Ch2Progress.setCh2L3Counter(player, c.key, c.value)
        world.spawnParticles(ParticleTypes.LARGE_SMOKE, hunter.x, hunter.y + hunter.height / 2, hunter.z, 30, 0.35, 0.6, 0.35, 0.02)
        world.playSound(null, hunter.x, hunter.y, hunter.z, ModSounds.WRENCH_HIT, SoundCategory.PLAYERS, 1.2f, 0.7f)
        hunter.discard()
        val counters = Ch2Progress.ch2L3Counters(player)
        val broken = ArchiveWrench.broken(counters, rules.wrenchUses)
        if (broken) {
            world.playSound(null, player.x, player.y, player.z, SoundEvents.ENTITY_ITEM_BREAK, SoundCategory.PLAYERS, 1.0f, 0.8f)
            player.sendMessage(Text.translatable("every_tunnel.ch2.l3.wrench.broke"), true)
        } else {
            player.sendMessage(Text.translatable("every_tunnel.ch2.l3.wrench.left", ArchiveWrench.usesLeft(counters, rules.wrenchUses)), true)
        }
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: {} kills the Archivist of {} with the wrench ({} of {} kills{})", player.gameProfile.name, post, ArchiveWrench.kills(counters, rules.wrenchUses), rules.wrenchUses, if (broken) ", it breaks" else "")
        if (broken) player.server.execute { if (canAct(player)) sync(player) }
        return true
    }

    // --- the Loot -----------------------------------------------------------------------------------

    /**
     * [player] throws one Loot: the throw is counted, a [ThrownLootEntity] leaves their hand and the item's cooldown starts. False, and nothing
     * happens, if they are not playing the level, the cooldown runs or the counters say they owe no Loot (the caller then leaves the stack alone;
     * [sync] takes a stray one away). The caller takes one off the stack.
     */
    fun throwLoot(player: ServerPlayerEntity, world: ServerWorld): Boolean {
        if (!canAct(player)) return false
        val loot = Ch2Items.ARCHIVE.getValue(ArchiveObject.LOOT)
        if (player.itemCooldownManager.isCoolingDown(loot)) return false
        val change = ArchiveObjects.throwLoot(Ch2Progress.ch2L3Counters(player)) ?: return false
        Ch2Progress.setCh2L3Counter(player, change.key, change.value)
        val thrown = ThrownLootEntity(world, player)
        thrown.setItem(ItemStack(loot))
        thrown.setVelocity(player, player.pitch, player.yaw, 0.0f, rules.lootThrowSpeed.toFloat(), THROW_DIVERGENCE)
        world.spawnEntity(thrown)
        world.playSound(
            null, player.x, player.eyeY, player.z, Ch2Sounds.CH2L3_LOOT_THROW, SoundCategory.PLAYERS, 1.0f,
            0.95f + world.random.nextFloat() * 0.1f,
        )
        if (rules.lootCooldownTicks > 0) player.itemCooldownManager.set(loot, rules.lootCooldownTicks)
        return true
    }

    /**
     * [thrown] came down at [at]: its sound, and its noise, the one a hunter can hear (F5): source INTERACT, the radius `level.json`
     * `objects.lootNoiseRadius`, made by whoever threw it.
     */
    fun lootLanded(thrown: ThrownLootEntity, at: Vec3d) {
        val world = thrown.world as? ServerWorld ?: return
        world.playSound(null, at.x, at.y, at.z, Ch2Sounds.CH2L3_LOOT_LAND, SoundCategory.BLOCKS, 1.4f, 0.95f + world.random.nextFloat() * 0.1f)
        val radius = rules.lootNoiseRadius
        // A thrower who died (the counters went back, the Loot was given again) or left the level makes no noise: it was never thrown.
        val owner = thrown.owner as? ServerPlayerEntity
        if (owner == null || !canAct(owner)) {
            EveryTunnel.LOGGER.info("Chapter 2 Level 3: a Loot lands at {} with no thrower playing: no noise", at)
            return
        }
        val thrower = owner.uuid
        NoiseSystem.emit(
            NoiseEvent(NoiseSource.INTERACT, world.registryKey.value.toString(), at.x, at.y, at.z, radius, world.server.ticks.toLong(), thrower),
        )
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: a Loot lands at {} (noise radius {})", at, radius)
    }

    // --- keeping the world and the pockets as the counters say --------------------------------------

    /**
     * Makes [player]'s inventory and the props agree with their level counters, now (the caller has checked they are playing the level, which a
     * death restart does while they are still dying). Idempotent: when everything already agrees it changes nothing.
     */
    fun sync(player: ServerPlayerEntity) {
        val counters = Ch2Progress.ch2L3Counters(player)
        syncInventory(player, ArchiveObjects.owed(counters), ArchiveWrench.owed(counters, rules.wrenchUses))
        levelWorld(player.server)?.let {
            syncProps(it, counters)
            Ch2L3Pillars.syncWorld(it, counters)
            Ch2L3RedWalls.syncWorld(it, counters)
        }
    }

    /** An item the counters decide about: an office's object or the wrench. */
    private fun isLevelItem(item: Item): Boolean = Ch2Items.archiveObjectOf(item) != null || item == ModItems.WRENCH

    private fun syncInventory(player: ServerPlayerEntity, owed: Map<ArchiveObject, Int>, wrench: Boolean) {
        if (player.isSpectator) return
        val inventory = player.inventory
        val handler = player.currentScreenHandler
        var screenChanged = false
        // Archive items in slots that are not the player's own (a crafting grid, a container) come back to the inventory when it closes: one more
        // than the counters say. They are taken out first and counted as nothing, the inventory below makes up what is owed.
        for (slot in handler.slots) {
            if (slot.inventory !== inventory && isLevelItem(slot.stack.item)) {
                slot.stack = ItemStack.EMPTY
                screenChanged = true
            }
        }
        val cursor = handler.cursorStack
        val wants = Ch2Items.ARCHIVE.map { (obj, item) -> Triple(item, owed[obj] ?: 0, obj.id) } + Triple(ModItems.WRENCH, if (wrench) 1 else 0, "wrench")
        for ((item, want, name) in wants) {
            val onCursor = if (cursor.isOf(item)) cursor.count else 0
            val held = inventory.count(item) + onCursor
            if (held > want) {
                var extra = held - want
                for (i in 0 until inventory.size()) {
                    if (extra <= 0) break
                    val stack = inventory.getStack(i)
                    if (!stack.isOf(item)) continue
                    val take = minOf(stack.count, extra)
                    inventory.removeStack(i, take)
                    extra -= take
                }
                if (extra > 0 && onCursor > 0) {
                    cursor.decrement(minOf(onCursor, extra))
                    if (cursor.isEmpty) handler.cursorStack = ItemStack.EMPTY
                    screenChanged = true
                }
                EveryTunnel.LOGGER.info("Chapter 2 Level 3: {} loses {} extra {}", player.gameProfile.name, held - want, name)
            } else if (held < want) {
                var missing = want - held
                while (missing > 0) {
                    val give = ItemStack(item, minOf(missing, item.maxCount))
                    val before = give.count
                    inventory.insertStack(give)
                    val given = before - give.count
                    if (given <= 0) { // no room now: the next check tries again
                        EveryTunnel.LOGGER.debug("Chapter 2 Level 3: {} has no room for {} yet", player.gameProfile.name, name)
                        break
                    }
                    missing -= given
                }
                if (missing < want - held) {
                    EveryTunnel.LOGGER.info("Chapter 2 Level 3: {} gets {} {}", player.gameProfile.name, want - held - missing, name)
                }
            }
        }
        if (screenChanged) handler.syncState()
    }

    private fun syncProps(world: ServerWorld, counters: Map<String, Int>) {
        wrenchPos()?.takeIf { world.isChunkLoaded(it) }?.let { pos ->
            val state = world.getBlockState(pos)
            val lying = state.isOf(ModBlocks.LOOT_WRENCH)
            // Only into empty air (never over whatever else is there); the block goes whenever the wrench has been picked up.
            if (ArchiveWrench.propPresent(counters)) {
                if (!lying && state.isAir) world.setBlockState(pos, ModBlocks.LOOT_WRENCH.defaultState)
            } else if (lying) {
                world.setBlockState(pos, Blocks.AIR.defaultState)
            }
        }
        for (office in ArchiveOffice.entries) {
            val pos = propPos(office) ?: continue
            if (!world.isChunkLoaded(pos)) continue
            val state = world.getBlockState(pos)
            val standing = state.isOf(Ch2Blocks.ARCHIVE_PROP)
            if (ArchiveObjects.propPresent(counters, office)) {
                // Only over the desk's slab: never over empty air (a cleared map) or whatever else is there.
                if (!standing && state.isOf(Ch2Blocks.OFFICE_DESK_TOP)) {
                    world.setBlockState(pos, ArchivePropBlock.stateOf(Ch2Blocks.ARCHIVE_PROP, office.obj, propFacing(office)))
                }
            } else if (standing) {
                world.setBlockState(pos, DESK_TOP)
            }
        }
    }

    // --- the clock ----------------------------------------------------------------------------------

    private fun tick(server: MinecraftServer) {
        if (server.ticks % CHECK_TICKS != 0) return
        val players = server.playerManager.playerList.filter { canAct(it) }
        if (players.isEmpty()) return
        val world = levelWorld(server) ?: return
        // Objects lying about (dropped, thrown out of the inventory) are gone; sync gives them back.
        world.getEntitiesByType(EntityType.ITEM, levelBox()) { isLevelItem(it.stack.item) }.forEach { it.discard() }
        for (player in players) sync(player)
    }

    /** The player is playing the level, standing and not being brought back from a death. */
    internal fun canAct(player: ServerPlayerEntity): Boolean =
        Ch2L3.active(player) && player.isAlive && !player.isSpectator && !DeathHooks.isDying(player)

    internal fun levelWorld(server: MinecraftServer): ServerWorld? =
        Identifier.tryParse(data.anchors.dimension)?.let { server.getWorld(RegistryKey.of(RegistryKeys.WORLD, it)) }

    /** The level's cleared box with a margin: where a loose object is still the level's. */
    private fun levelBox(): Box {
        val plan = Ch2L3Build.plan
        val (a, b) = plan.clear
        return Box(
            (plan.worldX(a.x) - GROUND_MARGIN).toDouble(), plan.worldY(a.y) - 8.0, (plan.worldZ(a.z) - GROUND_MARGIN).toDouble(),
            (plan.worldX(b.x) + GROUND_MARGIN + 1).toDouble(), plan.worldY(b.y) + 8.0, (plan.worldZ(b.z) + GROUND_MARGIN + 1).toDouble(),
        )
    }

    // --- the developer commands ([Ch2L3Commands]) ------------------------------------------------------

    /** What the counters, the pockets and the desks say, one line each. */
    fun describe(player: ServerPlayerEntity): List<String> {
        val counters = Ch2Progress.ch2L3Counters(player)
        val owed = ArchiveObjects.owed(counters)
        val held = Ch2Items.ARCHIVE.entries.mapNotNull { (obj, item) -> player.inventory.count(item).takeIf { it > 0 }?.let { "${obj.id} x$it" } }
        val world = levelWorld(player.server)
        val standing = ArchiveOffice.entries.filter { office ->
            val pos = propPos(office)
            pos != null && world != null && world.isChunkLoaded(pos) && world.getBlockState(pos).isOf(Ch2Blocks.ARCHIVE_PROP)
        }
        return listOf(
            "Counters: " + ArchiveObjects.allKeys().filter { (counters[it] ?: 0) != 0 }.joinToString { "$it=${counters[it]}" }.ifEmpty { "none" },
            "Owed: " + owed.entries.joinToString { "${it.key.id} x${it.value}" }.ifEmpty { "nothing" },
            "Held: " + held.joinToString().ifEmpty { "nothing" },
            "Props standing (loaded chunks): " + standing.joinToString { it.id }.ifEmpty { "none" },
            "Props expected: " + ArchiveOffice.entries.filter { ArchiveObjects.propPresent(counters, it) }.joinToString { it.id }.ifEmpty { "none" },
            "Wrench: " + when {
                ArchiveWrench.propPresent(counters) -> "lying on the stage"
                ArchiveWrench.owed(counters, rules.wrenchUses) -> "held, ${ArchiveWrench.usesLeft(counters, rules.wrenchUses)} of ${rules.wrenchUses} kills left"
                else -> "broken"
            } + "; dead Archivists: " + ArchiveWrench.killedPosts(counters, data.level.hunters.posts.map { it.id }).joinToString().ifEmpty { "none" },
        )
    }

    /**
     * Counts [name] (an object's id, or `all`) as picked up, as a click on its desk would, without a sound or a message: the item arrives
     * through [sync]. For the Loot, the next Loot office not yet taken. The line to show.
     */
    fun give(player: ServerPlayerEntity, name: String): String {
        if (name == "wrench") {
            val change = ArchiveWrench.pickUp(Ch2Progress.ch2L3Counters(player)) ?: return "The wrench is picked up already."
            Ch2Progress.setCh2L3Counter(player, change.key, change.value)
            sync(player)
            return "Picked up: the wrench."
        }
        val offices = if (name == "all") ArchiveOffice.entries.filter { ArchiveObjects.propPresent(Ch2Progress.ch2L3Counters(player), it) }
        else {
            val obj = ArchiveObject.byId(name) ?: return "No object called $name. Objects: all, wrench, ${ArchiveObject.entries.joinToString { it.id }}"
            val counters = Ch2Progress.ch2L3Counters(player)
            listOfNotNull(ArchiveOffice.entries.firstOrNull { it.obj == obj && ArchiveObjects.propPresent(counters, it) })
        }
        if (offices.isEmpty()) return "Nothing to give: those are all picked up already."
        for (office in offices) {
            ArchiveObjects.pickUp(Ch2Progress.ch2L3Counters(player), office)?.let { Ch2Progress.setCh2L3Counter(player, it.key, it.value) }
        }
        sync(player)
        return "Picked up: ${offices.joinToString { it.id }}."
    }

    /** Clears every counter this phase writes: nothing picked up, nothing placed, nothing thrown; the pockets and the props follow. */
    fun reset(player: ServerPlayerEntity): String {
        for (key in ArchiveObjects.allKeys() + ArchiveWrench.allKeys(data.level.hunters.posts.map { it.id })) Ch2Progress.setCh2L3Counter(player, key, 0)
        sync(player)
        return "The offices' objects are back on their desks, the wrench on the stage and the Archivists to stand again (`hunters put` stands them again)."
    }
}
