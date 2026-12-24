package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.platform.DistortionCloudEntity
import daio7771.everytunnel.common.platform.DistortionHooks
import daio7771.everytunnel.common.platform.ModEntities
import net.minecraft.server.world.ServerWorld

/**
 * The maze's Distortion Clouds (F5.5, `level.json` `clouds`): one lies across the middle of each long straight corridor of the way, at the anchor named,
 * while the Big Door is open ([ArchiveHunters] puts and takes them away with the hunters). They are the base game's ([DistortionCloudEntity]): lethal to
 * look at for `cloud.graceSeconds`, they go when nobody has looked their way for `cloud.leaveSeconds`, so one turns away, waits out of sight (a
 * side opening, or back round a corner) and passes, or goes round by another way. They belong to [LEVEL_ID] so that [DistortionHooks.discard] takes them away
 * and the base game's schedules never touch them. Server thread only.
 */
object ArchiveClouds {

    /** The id they carry as `levelId`, a chapter's own (like Level 2's hunters). */
    const val LEVEL_ID = "chapter2_level3"

    private val data get() = Ch2L3DataLoader.data

    /** The maze's clouds as they are now. */
    fun all(world: ServerWorld): List<DistortionCloudEntity> =
        world.getEntitiesByType(ModEntities.DISTORTION_CLOUD) { it.levelId == LEVEL_ID }

    /** Takes the clouds there were away and puts one at each anchor named; returns how many were put. */
    fun put(world: ServerWorld): Int {
        clear(world)
        var put = 0
        for (id in data.level.clouds) {
            val anchor = data.anchors.point(id) ?: continue
            val cloud = ModEntities.DISTORTION_CLOUD.create(world) ?: continue
            cloud.refreshPositionAndAngles(anchor.position.x, anchor.position.y, anchor.position.z, anchor.yaw, 0f)
            cloud.levelId = LEVEL_ID
            cloud.holdUntilSeen = true  // it waits in the maze for the player: it goes only after having been looked at and then left alone
            if (world.spawnEntity(cloud)) put++
        }
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: {} Distortion Cloud(s) put in the maze", put)
        return put
    }

    fun clear(world: ServerWorld) {
        DistortionHooks.discard(world, LEVEL_ID)
    }

    /** One line per cloud for the developer command. */
    fun describe(world: ServerWorld): List<String> =
        all(world).map { "Distortion Cloud at (${it.blockX}, ${it.blockY}, ${it.blockZ})" }
}
