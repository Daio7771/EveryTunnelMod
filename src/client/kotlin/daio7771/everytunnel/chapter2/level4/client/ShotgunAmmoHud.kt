package daio7771.everytunnel.chapter2.level4.client

import daio7771.everytunnel.chapter2.platform.Ch2Items
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback
import net.minecraft.client.MinecraftClient
import net.minecraft.item.ItemStack

/**
 * The studio's shotgun counter: beside the hotbar while the shotgun is in the hand, the shell and "1/1" when it can fire, "0/1" in red when it has
 * nothing to fire (the player carries one shell at most, `platform.ShotgunItem`).
 */
object ShotgunAmmoHud {

    private const val BESIDE_HOTBAR = 98
    private const val FULL = 0xFFF2E7C9.toInt()
    private const val EMPTY = 0xFFE0453A.toInt()

    fun register() {
        HudRenderCallback.EVENT.register { context, _ ->
            val client = MinecraftClient.getInstance()
            val player = client.player ?: return@register
            if (client.options.hudHidden || !player.mainHandStack.isOf(Ch2Items.SHOTGUN)) return@register
            val inventory = player.inventory
            val loaded = (0 until inventory.size()).any { inventory.getStack(it).isOf(Ch2Items.SHOTGUN_SHELL) }
            val x = context.scaledWindowWidth / 2 + BESIDE_HOTBAR
            val y = context.scaledWindowHeight - 19
            context.drawItem(ItemStack(Ch2Items.SHOTGUN_SHELL), x, y)
            context.drawTextWithShadow(client.textRenderer, if (loaded) "1/1" else "0/1", x + 18, y + 5, if (loaded) FULL else EMPTY)
        }
    }
}
