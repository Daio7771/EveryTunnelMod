package daio7771.everytunnel.chapter2.level4.platform

import net.minecraft.entity.player.PlayerEntity
import net.minecraft.item.Item
import net.minecraft.item.ItemStack
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.util.Hand
import net.minecraft.util.TypedActionResult
import net.minecraft.world.World

/** The extinguisher off the dock's wall, against the director: a right click sends a blast ([Ch2L4Rematch.spray]); its bar is the blasts left. */
class HandExtinguisherItem(settings: Settings) : Item(settings) {

    override fun use(world: World, user: PlayerEntity, hand: Hand): TypedActionResult<ItemStack> {
        val stack = user.getStackInHand(hand)
        if (user is ServerPlayerEntity) Ch2L4Rematch.spray(user, stack)
        return TypedActionResult.success(stack, false)
    }
}
