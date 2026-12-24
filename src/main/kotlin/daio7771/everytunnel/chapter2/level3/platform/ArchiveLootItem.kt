package daio7771.everytunnel.chapter2.level3.platform

import net.minecraft.client.item.TooltipContext
import net.minecraft.entity.player.PlayerEntity
import net.minecraft.item.Item
import net.minecraft.item.ItemStack
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.text.Text
import net.minecraft.util.Formatting
import net.minecraft.util.Hand
import net.minecraft.util.TypedActionResult
import net.minecraft.world.World

/**
 * The Loot of The Archives' offices (F2), a tin to throw as a noise lure: a right click throws one ([Ch2L3Objects.throwLoot]), in a short arc
 * ([ThrownLootEntity]), and it makes its noise where it lands. It stacks to the two the offices hold. The click does nothing while the
 * item's cooldown runs (the client shows it) or when the level's counters say the player owes no Loot (a stray stack).
 */
class ArchiveLootItem(settings: Settings) : Item(settings) {

    override fun use(world: World, player: PlayerEntity, hand: Hand): TypedActionResult<ItemStack> {
        val stack = player.getStackInHand(hand)
        if (world.isClient) return TypedActionResult.success(stack, true)
        val thrower = player as? ServerPlayerEntity ?: return TypedActionResult.pass(stack)
        val level = world as? ServerWorld ?: return TypedActionResult.pass(stack)
        if (!Ch2L3Objects.throwLoot(thrower, level)) return TypedActionResult.fail(stack)
        // The counters already say one is thrown: the stack follows now (the periodic check would do it within a second). In creative vanilla
        // gives the count back after this; the counters win, so the extra one is taken away by the next check.
        stack.decrement(1)
        return TypedActionResult.success(stack, false)
    }

    override fun appendTooltip(stack: ItemStack, world: World?, tooltip: MutableList<Text>, context: TooltipContext) {
        tooltip.add(Text.translatable("item.every_tunnel.archive_loot.tooltip").formatted(Formatting.GRAY))
    }
}
