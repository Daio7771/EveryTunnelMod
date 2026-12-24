package daio7771.everytunnel.chapter2.level4.platform

import net.minecraft.entity.player.PlayerEntity
import net.minecraft.item.Item
import net.minecraft.item.ItemStack
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.util.Hand
import net.minecraft.util.TypedActionResult
import net.minecraft.world.World

/** The studio's shotgun: one shell, one shot (`Ch2L4Boss.fire`). */
class ShotgunItem(settings: Settings) : Item(settings) {

    override fun use(world: World, user: PlayerEntity, hand: Hand): TypedActionResult<ItemStack> {
        val stack = user.getStackInHand(hand)
        if (!world.isClient && user is ServerPlayerEntity) Ch2L4Boss.fire(user, stack)
        return TypedActionResult.consume(stack)
    }
}
