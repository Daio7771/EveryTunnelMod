package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.level3.core.ArchiveObject
import daio7771.everytunnel.chapter2.platform.Ch2Entities
import daio7771.everytunnel.chapter2.platform.Ch2Items
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityType
import net.minecraft.entity.LivingEntity
import net.minecraft.entity.projectile.thrown.ThrownItemEntity
import net.minecraft.item.Item
import net.minecraft.util.hit.HitResult
import net.minecraft.world.World

/**
 * A Loot in flight (F2, [ArchiveLootItem]): vanilla's thrown item (it flies and falls) with the arc `level.json` `objects.lootGravity` sets. It
 * only ever ends on a block (it passes through creatures and players), where it makes its noise ([Ch2L3Objects.lootLanded]) and is gone;
 * one that has flown for [MAX_AGE] ticks (never landed: out of the world's reach) is gone without a noise. Never saved.
 */
class ThrownLootEntity : ThrownItemEntity {

    constructor(type: EntityType<ThrownLootEntity>, world: World) : super(type, world)

    constructor(world: World, owner: LivingEntity) : super(Ch2Entities.THROWN_LOOT, owner, world)

    override fun getDefaultItem(): Item = Ch2Items.ARCHIVE.getValue(ArchiveObject.LOOT)

    override fun getGravity(): Float = Ch2L3DataLoader.data.level.objects.lootGravity.toFloat()

    override fun canHit(entity: Entity): Boolean = false

    override fun tick() {
        super.tick()
        if (!world.isClient && !isRemoved && age > MAX_AGE) discard()
    }

    override fun onCollision(hitResult: HitResult) {
        if (world.isClient) return
        Ch2L3Objects.lootLanded(this, hitResult.pos)
        discard()
    }

    private companion object {
        /** Ten seconds in the air is more than any throw lasts. */
        const val MAX_AGE = 200
    }
}
