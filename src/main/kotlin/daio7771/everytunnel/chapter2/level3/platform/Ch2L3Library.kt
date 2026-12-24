package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.level3.core.ArchiveLibrary
import daio7771.everytunnel.chapter2.platform.Ch2Blocks
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.platform.ChapterRestarts
import daio7771.everytunnel.common.platform.DeathHooks
import daio7771.everytunnel.common.platform.ModBlocks
import daio7771.everytunnel.common.platform.PropBlock
import daio7771.everytunnel.common.platform.TickProfiler
import daio7771.everytunnel.common.world.WorldRules
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.player.UseBlockCallback
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.block.BlockState
import net.minecraft.entity.ItemEntity
import net.minecraft.item.Item
import net.minecraft.item.ItemStack
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.sound.SoundCategory
import net.minecraft.sound.SoundEvents
import net.minecraft.text.Text
import net.minecraft.util.ActionResult
import net.minecraft.util.Identifier
import net.minecraft.util.math.BlockPos
import net.minecraft.util.math.Direction
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The library's book puzzle (F12B-2), Chapter 2's own copy of Chapter 1 Level 3's (`BookHooks` and `CarryHooks`), simpler where the scene is:
 *
 * - **The books appear** ([begin]): five [LibraryBookBlock]s, one at each of the map's five fixed spots (`library_book_<n>`, [ArchiveLibrary]), in silence.
 *   The same places every time.
 * - **Carried**: one at a time, kept in the hand (the selected hotbar slot, the book follows a change of slot), never dropped (a dropped one comes
 *   straight back), no sprinting (here, and on the client: `common.client.ClientResources`); dying puts it back where it was picked up.
 * - **Handed in** ([deliver]) by a right click on the librarian's desk (the library counters, or a book already on it): the book lies at the next free of the
 *   five places on it (`library_return_<n>`) and the counter shows over the hotbar: "n / 5", but from the second book on the number after the slash is
 *   wrong ([ArchiveLibrary.denominator]): the Past's corruption leaking in, the books handed in staying right.
 * - **The fifth** ends the puzzle: the [onCompleted] listeners are told ([Ch2L3LibraryEnd], F12C, turns the blocks white and opens the "Final Level" door).
 *
 * - **Dying** in the library ([restart]): back at its door, the books already on the desk staying there, the carried one back at its spot, the Stone Maw at home.
 *
 * Nothing is saved: the books and what was handed in live in the world's blocks and in memory; leaving the world with the library half done starts it again
 * ([begin]). The Stone Maw ([Ch2L3PaleMan], F12B-3) hunts here, and the blow of each book on the desk draws him; the hand-over from the Past (F12B-4) comes
 * later: until then the puzzle starts with `/et ch2 l3 library start`.
 */
object Ch2L3Library {

    /** A book in someone's hands, and where (and how) it lay. */
    private class Carried(val pos: BlockPos, val state: BlockState)

    // Server thread only.
    private val carried = mutableMapOf<UUID, Carried>()
    private val completions = CopyOnWriteArrayList<(ServerWorld) -> Unit>()

    /** Players who have just arrived: the ticks of silence left before the white begins to clear. */
    private val arriving = mutableMapOf<UUID, Int>()

    private val item: Item get() = Ch2Blocks.LIBRARY_BOOK.asItem()
    private val data get() = Ch2L3DataLoader.data

    /** How far from a place on the desk a click still hands a book in (blocks). */
    private const val DESK_REACH = 8.0

    fun register() {
        ServerLifecycleEvents.SERVER_STOPPED.register {
            carried.clear()
            arriving.clear()
        }
        TickProfiler.endServerTick.register(::tick)
        // The counter itself is plain furniture: a click on it with a book hands the book in.
        UseBlockCallback.EVENT.register { player, world, _, hit ->
            if (world.isClient || player !is ServerPlayerEntity) return@register ActionResult.PASS
            if (!world.getBlockState(hit.blockPos).isOf(ModBlocks.LIBRARY_COUNTER)) return@register ActionResult.PASS
            if (deliver(player, world as ServerWorld, hit.blockPos)) ActionResult.SUCCESS else ActionResult.PASS
        }
        ServerPlayConnectionEvents.JOIN.register { handler, _, _ ->
            val player = handler.player
            if (player.uuid !in carried && isCarrying(player)) {
                removeAll(player)
                EveryTunnel.LOGGER.info("{} joined carrying a library book from an earlier game: taken away", player.name.string)
            }
            // Nothing of the library is saved: back in the game inside it, they start it afresh at its door.
            if (Ch2L3.active(player) && inside(player)) {
                val id = player.uuid
                player.server.execute { player.server.playerManager.getPlayer(id)?.let { arrive(it, fromWhite = false) } }
            }
        }
        // A carried book never lies about as a dropped item: it goes back to whoever carried it, or else [tick] puts it back where it was picked up.
        ServerEntityEvents.ENTITY_LOAD.register { entity, world ->
            val dropped = entity as? ItemEntity ?: return@register
            if (!WorldRules.active || dropped.stack.item != item) return@register
            val stack = dropped.stack.copy()
            dropped.discard()
            val carrier = (dropped.owner as? ServerPlayerEntity)?.takeIf { it.uuid in carried && !inInventory(it) }
                ?: world.players.filter { it.uuid in carried && !isCarrying(it) }.minByOrNull { it.squaredDistanceTo(dropped) }
                ?: return@register
            val inventory = carrier.inventory
            if (inventory.main[inventory.selectedSlot].isEmpty) inventory.main[inventory.selectedSlot] = stack else inventory.insertStack(stack)
            inventory.markDirty()
        }
        DeathHooks.listeners += object : DeathHooks.Listener {
            override fun died(player: ServerPlayerEntity) = Ch2L3Library.died(player)
        }
    }

    /**
     * The end of the Past hands over to the library ([Ch2L3Past]): the puzzle begins afresh (books, desk, Stone Maw, deaf for [ArchiveLibrary.PALE_GRACE_TICKS]), the
     * player stands at the door and, after [ArchiveLibrary.ARRIVAL_SILENCE_TICKS] of silence, the white they come in is [ArchiveLibrary.ARRIVAL_CLEAR_SECONDS]
     * clearing ([fromWhite]: the screen is white until then; false for a player who came back into the game inside the library). False, and nothing happens, if
     * the library is not there.
     */
    fun arrive(player: ServerPlayerEntity, fromWhite: Boolean = true): Boolean {
        val server = player.server
        if (begin(server, ArchiveLibrary.PALE_GRACE_TICKS).isEmpty()) return false
        if (!Ch2L3.moveTo(player, ArchiveLibrary.ARRIVAL_ANCHOR)) return false
        if (fromWhite) {
            DeathHooks.sendFade(player, 1f, 0f, DeathHooks.WHITE)
            arriving[player.uuid] = ArchiveLibrary.ARRIVAL_SILENCE_TICKS
        } else {
            DeathHooks.sendFade(player, 0f, 0.5f)
        }
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: {} arrives in the library", player.gameProfile.name)
        return true
    }

    /** Told, on the world's thread, when the fifth book is on the desk. */
    fun onCompleted(listener: (ServerWorld) -> Unit) {
        completions += listener
    }

    // --- the puzzle ---------------------------------------------------------------------------

    private fun anchorPos(id: String): BlockPos? = data.anchors.point(id)?.position?.let { BlockPos.ofFloored(it.x, it.y, it.z) }

    private fun spots(): List<BlockPos> = (1..ArchiveLibrary.BOOKS).mapNotNull { anchorPos(ArchiveLibrary.bookAnchor(it)) }

    private fun places(): List<BlockPos> = (1..ArchiveLibrary.BOOKS).mapNotNull { anchorPos(ArchiveLibrary.returnAnchor(it)) }

    private fun isBook(world: ServerWorld, pos: BlockPos) = world.getBlockState(pos).isOf(Ch2Blocks.LIBRARY_BOOK)

    /** How many books lie on the desk. */
    fun delivered(world: ServerWorld): Int = places().count { isBook(world, it) }

    /** The puzzle starts afresh: nobody carries anything, the desk is bare, the five books lie at their spots. Returns where they lie. */
    fun begin(server: MinecraftServer, graceTicks: Int = 0): List<BlockPos> {
        val world = Ch2L3.levelWorld(server) ?: return emptyList()
        for (player in server.playerManager.playerList) removeAll(player)
        carried.clear()
        Ch2L3LibraryEnd.reset(world)
        clear(world)
        val lying = spots()
        for ((i, pos) in lying.withIndex()) {
            world.setBlockState(pos, Ch2Blocks.LIBRARY_BOOK.defaultState.with(PropBlock.FACING, Direction.fromHorizontal(i)))
        }
        EveryTunnel.LOGGER.info("The library's books appear: {}", lying.joinToString(" ") { "(${it.x} ${it.y} ${it.z})" })
        Ch2L3PaleMan.put(server, graceTicks)
        return lying
    }

    /** No book at any spot or place. */
    fun clear(world: ServerWorld) {
        for (pos in spots() + places()) if (isBook(world, pos)) world.removeBlock(pos, false)
    }

    /** [player] right-clicked the book lying at [pos]: into the hand. */
    fun pickUp(player: ServerPlayerEntity, pos: BlockPos): Boolean {
        val state = player.serverWorld.getBlockState(pos)
        if (!state.isOf(Ch2Blocks.LIBRARY_BOOK) || state.get(LibraryBookBlock.DELIVERED)) return false
        return take(player, pos)
    }

    /** [player] right-clicked the counter (or a book on it) at [pos]: a carried book is handed in. */
    fun deliver(player: ServerPlayerEntity, world: ServerWorld, pos: BlockPos): Boolean {
        if (!WorldRules.active || !isCarrying(player)) return false
        val places = places()
        if (places.none { it.isWithinDistance(pos, DESK_REACH) }) return false
        val free = places.firstOrNull { world.getBlockState(it).isAir } ?: return true
        release(player)
        val facing = world.getBlockState(free.down()).takeIf { it.contains(PropBlock.FACING) }?.get(PropBlock.FACING) ?: Direction.NORTH
        world.setBlockState(free, Ch2Blocks.LIBRARY_BOOK.defaultState.with(PropBlock.FACING, facing).with(LibraryBookBlock.DELIVERED, true))
        world.playSound(null, free, SoundEvents.ITEM_BOOK_PUT, SoundCategory.BLOCKS, 1f, 1f)
        Ch2L3PaleMan.blow(world, free)
        val back = delivered(world)
        player.sendMessage(Text.translatable("message.every_tunnel.ch2.l3.books", back, ArchiveLibrary.denominator(back)), true)
        if (back >= ArchiveLibrary.BOOKS) {
            EveryTunnel.LOGGER.info("All the library's books are on the desk")
            for (listener in completions) listener(world)
        }
        return true
    }

    /** True if [player] stands in the library. */
    fun inside(player: ServerPlayerEntity): Boolean = data.anchors.zone(ArchiveLibrary.ZONE)?.box?.contains(player.x, player.y, player.z) == true

    /**
     * Where a death of [player] in the library brings them back, or null if they were not in it: the library's door, the Stone Maw at home. The carried
     * book went back at the death ([died]); the books on the desk stay.
     */
    fun restart(player: ServerPlayerEntity): ChapterRestarts.Restart? {
        if (!WorldRules.active || !inside(player)) return null
        val arrival = data.anchors.point(ArchiveLibrary.ARRIVAL_ANCHOR) ?: return null
        val world = Identifier.tryParse(data.anchors.dimension) ?: return null
        val p = arrival.position
        return ChapterRestarts.Restart(world, p.x, p.y, p.z, arrival.yaw, arrival.pitch, reset = { who ->
            arriving.remove(who.uuid)
            // A death after the fifth book (the white spreading, the door there) starts the library afresh; otherwise the books on the desk stay.
            if (Ch2L3LibraryEnd.running) begin(who.server) else Ch2L3PaleMan.sendHome(who.server)
            EveryTunnel.LOGGER.info("Chapter 2 Level 3: {} died in the library, back at its door ({} / {} books on the desk)", who.gameProfile.name, delivered(who.serverWorld), ArchiveLibrary.BOOKS)
        })
    }

    /** For `/et ch2 l3 library`: where the books lie and how many are on the desk. */
    fun report(server: MinecraftServer): String {
        val world = Ch2L3.levelWorld(server) ?: return "The level's world is not there."
        val lying = spots().filter { isBook(world, it) && !world.getBlockState(it).get(LibraryBookBlock.DELIVERED) }
        return "${delivered(world)} / ${ArchiveLibrary.BOOKS} on the desk; lying at " +
            lying.joinToString(" ") { "(${it.x} ${it.y} ${it.z})" }.ifEmpty { "nowhere" }
    }

    /** For `/et ch2 l3 library fill`: the puzzle begun, all but one book already on the desk (to test the last). Returns how many are on it. */
    fun fillAllButOne(server: MinecraftServer): Int {
        val world = Ch2L3.levelWorld(server) ?: return 0
        val lying = begin(server)
        val places = places()
        for ((i, place) in places.dropLast(1).withIndex()) {
            lying.getOrNull(i)?.let { world.removeBlock(it, false) }
            world.setBlockState(place, Ch2Blocks.LIBRARY_BOOK.defaultState.with(LibraryBookBlock.DELIVERED, true))
        }
        return places.size - 1
    }

    // --- carrying -----------------------------------------------------------------------------

    fun isCarrying(player: ServerPlayerEntity): Boolean = inInventory(player) || heldAbove(player).any { it.isOf(item) }

    private fun inInventory(player: ServerPlayerEntity): Boolean = player.inventory.containsAny { it.isOf(item) }

    /**
     * The stacks that are the player's but not in their inventory at this moment: the one on the mouse pointer while a screen is open, and the ones in that
     * screen's other slots (the inventory screen's crafting grid). A book picked up with the mouse leaves the inventory for as long as it is held.
     */
    private fun heldAbove(player: ServerPlayerEntity): List<ItemStack> {
        val handler = player.currentScreenHandler
        val stacks = mutableListOf(handler.cursorStack)
        for (slot in handler.slots) if (slot.inventory !== player.inventory) stacks += slot.stack
        return stacks
    }

    private fun tick(server: MinecraftServer) {
        if (arriving.isNotEmpty()) {
            val waiting = arriving.entries.iterator()
            while (waiting.hasNext()) {
                val entry = waiting.next()
                val player = server.playerManager.getPlayer(entry.key)
                if (player == null) {
                    waiting.remove()
                } else if (entry.setValue(entry.value - 1) <= 1) {
                    waiting.remove()
                    DeathHooks.sendFade(player, 0f, ArchiveLibrary.ARRIVAL_CLEAR_SECONDS, DeathHooks.WHITE)
                }
            }
        }
        for (player in server.playerManager.playerList) {
            if (!isCarrying(player)) {
                // It left the inventory some other way (a command, Creative): back to its place.
                if (player.uuid in carried && !DeathHooks.isDying(player)) putBack(server, player)
                continue
            }
            if (player.isSprinting) player.isSprinting = false
            keepInHand(player)
        }
    }

    /** The book always in the selected hotbar slot: if the slot changed, it moves to it. */
    private fun keepInHand(player: ServerPlayerEntity) {
        val inventory = player.inventory
        val selected = inventory.selectedSlot
        if (inventory.main[selected].isOf(item)) return
        val offHand = inventory.offHand
        if (offHand[0].isOf(item)) {
            val book = offHand[0]
            offHand[0] = inventory.main[selected]
            inventory.main[selected] = book
        } else {
            val at = inventory.main.indexOfFirst { it.isOf(item) }
            if (at < 0) return
            val book = inventory.main[at]
            inventory.main[at] = inventory.main[selected]
            inventory.main[selected] = book
        }
        inventory.markDirty()
    }

    /** [player] picks up the book at [pos]. True if the click was used: taken, or refused with a message (hands full, no room). */
    private fun take(player: ServerPlayerEntity, pos: BlockPos): Boolean {
        if (!WorldRules.active || player.isSpectator || DeathHooks.isDying(player)) return false
        if (isCarrying(player)) {
            player.sendMessage(Text.translatable("message.every_tunnel.ch2.l3.books_hands_full"), true)
            return true
        }
        val world = player.serverWorld
        val state = world.getBlockState(pos)
        val inventory = player.inventory
        val selected = inventory.selectedSlot
        if (!inventory.main[selected].isEmpty) {
            val free = inventory.emptySlot
            if (free < 0) {
                player.sendMessage(Text.translatable("message.every_tunnel.ch2.l3.books_no_room"), true)
                return true
            }
            inventory.main[free] = inventory.main[selected]
        }
        inventory.main[selected] = ItemStack(item)
        inventory.markDirty()
        world.removeBlock(pos, false)
        world.playSound(null, pos, SoundEvents.ITEM_BOOK_PAGE_TURN, SoundCategory.BLOCKS, 0.8f, 1.1f)
        carried[player.uuid] = Carried(pos.toImmutable(), state)
        return true
    }

    /** What [player] carried went where it belongs: out of the hands, forgotten. */
    private fun release(player: ServerPlayerEntity) {
        removeAll(player)
        carried.remove(player.uuid)
    }

    /** [player] is dying: the book they carry goes back where it was picked up. */
    fun died(player: ServerPlayerEntity) {
        if (player.uuid !in carried && !isCarrying(player)) return
        removeAll(player)
        putBack(player.server, player)
    }

    private fun removeAll(player: ServerPlayerEntity) {
        val inventory = player.inventory
        for (list in listOf(inventory.main, inventory.offHand)) {
            for (i in list.indices) if (list[i].isOf(item)) list[i] = ItemStack.EMPTY
        }
        inventory.markDirty()
        // Also what the mouse holds or the crafting grid keeps (a death with the inventory open): closing the screen would hand it back.
        val handler = player.currentScreenHandler
        var changed = false
        if (handler.cursorStack.isOf(item)) {
            handler.cursorStack = ItemStack.EMPTY
            changed = true
        }
        for (slot in handler.slots) {
            if (slot.inventory !== inventory && slot.stack.isOf(item)) {
                slot.stack = ItemStack.EMPTY
                changed = true
            }
        }
        if (changed) handler.syncState()
    }

    private fun putBack(server: MinecraftServer, player: ServerPlayerEntity) {
        val book = carried.remove(player.uuid) ?: return
        val world = Ch2L3.levelWorld(server) ?: return
        if (world.getBlockState(book.pos).isAir) world.setBlockState(book.pos, book.state)
    }
}
