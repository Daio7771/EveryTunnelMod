package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.level3.core.Ch2L3HunterPost
import daio7771.everytunnel.chapter2.level3.core.ArchivePillars
import daio7771.everytunnel.chapter2.level3.core.ArchiveWrench
import daio7771.everytunnel.chapter2.platform.Ch2Entities
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.common.EveryTunnel
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld

/**
 * The level's hunters in the world (F5): whenever the level starts (entering, a death, CONTINUE, a command) every hunter there is is taken away and
 * one is put at each of `level.json` `hunters.posts`, standing, with nothing in its mind, as if the level were new. A hunter also goes away by itself
 * when nobody is playing the level ([ArchiveHunterEntity]). `/et ch2 l3 hunters` lists them.
 *
 * F6: the posts marked `afterBigDoor` (the maze's two) are put only while the Big Door is open by the player's counters, so a start with the door
 * shut leaves the maze empty, and [follow] puts them (or takes them away) when the door opens (or is shut again): the cinematic's end, `pillars place|reset`.
 * The maze's Distortion Clouds ([ArchiveClouds]) are put and taken away along with the `afterBigDoor` hunters. Server thread only.
 */
object ArchiveHunters {

    private val data get() = Ch2L3DataLoader.data

    fun register() {
        Ch2L3.onStart { player, _ -> Ch2L3Objects.levelWorld(player.server)?.let { put(it, doorOpen(player), killed(player)) } }
    }

    /** The posts whose Archivist the wrench has killed, by [player]'s counters (F5.5): they are not put until a death takes the counter back. */
    private fun killed(player: ServerPlayerEntity): Set<String> =
        ArchiveWrench.killedPosts(Ch2Progress.ch2L3Counters(player), data.level.hunters.posts.map { it.id })

    /** The Big Door is open by [player]'s counters. */
    private fun doorOpen(player: ServerPlayerEntity): Boolean = ArchivePillars.doorOpen(Ch2Progress.ch2L3Counters(player), data.level.pillars)

    /** The maze's hunters follow the door as [player]'s counters say: put at their posts if it is open (the ones missing), taken away if it is shut. */
    fun follow(player: ServerPlayerEntity) {
        val world = Ch2L3Objects.levelWorld(player.server) ?: return
        if (doorOpen(player)) {
            if (ArchiveClouds.all(world).isEmpty()) ArchiveClouds.put(world)
            val have = all(world).mapNotNull { it.postId }.toSet() + killed(player)
            for (post in data.level.hunters.posts) {
                if (post.afterDoor && post.id !in have) {
                    EveryTunnel.LOGGER.info("Chapter 2 Level 3: the Big Door is open, hunter at post {}: {}", post.id, if (spawn(world, post)) "put" else "NOT put (no anchor, or the world refused it)")
                }
            }
        } else {
            val late = data.level.hunters.posts.filter { it.afterDoor }.map { it.id }.toSet()
            all(world).filter { it.postId in late }.forEach { it.discard() }
            ArchiveClouds.clear(world)
        }
    }

    /** The hunters of [world]'s level, as they are now. */
    fun all(world: ServerWorld): List<ArchiveHunterEntity> =
        world.getEntitiesByType(Ch2Entities.ARCHIVE_HUNTER) { true }

    /**
     * Takes every hunter away, then puts one at each post whose anchor exists; the posts that wait for the Big Door only if [doorOpen] (the developer
     * command puts them all), and none of the [killed] posts. Returns how many were put.
     */
    fun put(world: ServerWorld, doorOpen: Boolean = true, killed: Set<String> = emptySet()): Int {
        clear(world)
        Ch2L3Hiding.reset()
        var put = 0
        for (post in data.level.hunters.posts) {
            if (post.afterDoor && !doorOpen) continue
            if (post.id in killed) continue
            if (spawn(world, post)) put++
        }
        if (doorOpen) ArchiveClouds.put(world)
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: {} hunter(s) put at their posts", put)
        return put
    }

    /** One hunter standing at [post]'s anchor; false if the anchor is missing or the world refuses it. */
    private fun spawn(world: ServerWorld, post: Ch2L3HunterPost): Boolean {
        val anchor = data.anchors.point(post.anchor) ?: return false
        val hunter = ArchiveHunterEntity(Ch2Entities.ARCHIVE_HUNTER, world)
        hunter.postId = post.id
        hunter.putAt(anchor.position.x, anchor.position.y, anchor.position.z, anchor.yaw)
        hunter.ambush = post.ambush
        // The patrol: the post, the first end, the post, the second end; an end whose anchor is missing is left out (the data reports it).
        val ends = post.patrol.mapNotNull { data.anchors.point(it)?.position }
        hunter.route = ends.flatMap { listOf(hunter.home ?: it, it) }
        return world.spawnEntity(hunter)
    }

    fun clear(world: ServerWorld) {
        all(world).forEach { it.discard() }
        ArchiveClouds.clear(world)
    }

    /** One line per hunter for the developer command. */
    fun describe(world: ServerWorld): List<String> {
        val list = all(world)
        if (list.isEmpty()) return listOf("No hunters.") + ArchiveClouds.describe(world)
        return ArchiveClouds.describe(world) + list.map { h ->
            "${h.postId ?: "?"}: ${h.mind.state} at (${h.blockX}, ${h.blockY}, ${h.blockZ}), target ${h.mind.target?.let { "(%.0f, %.0f, %.0f)".format(it.x, it.y, it.z) } ?: "-"}"
        }
    }
}
