package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.level2.core.VibrationCreatureBrain
import daio7771.everytunnel.chapter2.level2.platform.VibrationCreatureEntity
import daio7771.everytunnel.chapter2.level3.core.ArchiveLibrary
import daio7771.everytunnel.chapter2.level3.core.ArchivePaleMan
import daio7771.everytunnel.chapter2.platform.Ch2Entities
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.core.level.Position
import daio7771.everytunnel.common.systems.NoiseSystem
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.sound.SoundCategory
import net.minecraft.util.math.BlockPos

/**
 * The Stone Maw of the library of the fourth dimension (F12B-3): the corrupted scientist, Level 2's vibration creature (`VibrationCreatureEntity`, the
 * same body and the same brain) driven from here with [ArchivePaleMan]'s ears and numbers.
 *
 * - **Put** ([put]) at `library_pale_home` when the library's puzzle begins ([Ch2L3Library.begin]); one at a time, never saved (the entity type is not).
 * - **Hears** what a player does inside `zone_library` ([vibrations]): [ArchivePaleMan.heard], one step louder while they carry a book; and the blow
 *   of handing a book in ([blow]), which draws him to the desk. Nothing masks a noise here.
 * - **Acts** as Level 2's does: orient, charge, blow, recover, search, go home. Its blow kills: a player it reaches dies at once and comes back at
 *   the library's door ([Ch2L3Library.restart]), keeping the books already on the desk; he goes home ([home]).
 * - **Freezes** ([freeze]) when the fifth book is on the desk: he stands still, striking at nobody, until the white takes him ([Ch2L3LibraryEnd]).
 * - Its sounds are Level 2's creature's (steps, the click of its teeth, the fists rising, the thud). Nothing new yet.
 */
object Ch2L3PaleMan {

    /** Far above any maximum health: the blow goes through vanilla damage so that armor and difficulty cannot save the player. */
    private const val LETHAL_DAMAGE = 10_000f

    private val data get() = Ch2L3DataLoader.data

    // Server thread only.
    private var lastScan = 0L
    private var graceUntil = 0L
    private var frozen = false
    private val blows = ArrayList<VibrationCreatureBrain.Vibration>()

    fun register() {
        ServerLifecycleEvents.SERVER_STOPPED.register {
            lastScan = 0L
            graceUntil = 0L
            frozen = false
            blows.clear()
        }
    }

    private fun home(): BlockPos? = data.anchors.point(ArchiveLibrary.PALE_HOME_ANCHOR)?.position?.let { BlockPos.ofFloored(it.x, it.y, it.z) }

    /** The library's Pale men in [world] (there is one at most). */
    private fun paleMen(world: ServerWorld): List<VibrationCreatureEntity> =
        world.iterateEntities().filterIsInstance<VibrationCreatureEntity>().filter { it.driver != null }.toList()

    /** The Stone Maw of the level's world, or null. */
    fun find(server: MinecraftServer): VibrationCreatureEntity? = Ch2L3.levelWorld(server)?.let { paleMen(it).firstOrNull() }

    /**
     * Puts him at his home, at rest (the old one, if any, goes); for [graceTicks] he hears nothing, so that the player who has just arrived can look round.
     * False if the level's world or his anchor is not there.
     */
    fun put(server: MinecraftServer, graceTicks: Int = 0): Boolean {
        val world = Ch2L3.levelWorld(server) ?: return false
        val anchor = data.anchors.point(ArchiveLibrary.PALE_HOME_ANCHOR) ?: return false
        clear(server)
        val man = Ch2Entities.VIBRATION_CREATURE.create(world) ?: return false
        man.refreshPositionAndAngles(anchor.position.x, anchor.position.y, anchor.position.z, anchor.yaw, 0f)
        man.headYaw = anchor.yaw
        man.bodyYaw = anchor.yaw
        man.driver = ::drive
        frozen = false
        blows.clear()
        lastScan = world.server.ticks.toLong()
        graceUntil = lastScan + graceTicks
        if (!world.spawnEntity(man)) return false
        EveryTunnel.LOGGER.info("The library's Stone Maw stands at ({}, {}, {})", anchor.position.x, anchor.position.y, anchor.position.z)
        return true
    }

    /** He is gone. */
    fun clear(server: MinecraftServer) {
        val world = Ch2L3.levelWorld(server) ?: return
        for (man in paleMen(world)) man.discard()
        blows.clear()
    }

    /** He goes back to his home, at rest, as if just put (a player died, or came back). */
    fun sendHome(server: MinecraftServer) {
        val anchor = data.anchors.point(ArchiveLibrary.PALE_HOME_ANCHOR) ?: return
        find(server)?.returnHome(anchor.position.x, anchor.position.y, anchor.position.z, anchor.yaw)
        blows.clear()
        graceUntil = 0L
        frozen = false
    }

    /** He stands still and strikes at nobody until the next [put] or [sendHome] (the library's ending: the white takes him, [Ch2L3LibraryEnd]). */
    fun freeze() {
        frozen = true
        blows.clear()
    }

    /** A book was put on the desk at [at]: the loudest thing there is. He feels it the next tick. */
    fun blow(world: ServerWorld, at: BlockPos) {
        if (paleMen(world).isEmpty()) return
        blows += VibrationCreatureBrain.Vibration(
            Position(at.x + 0.5, at.y.toDouble(), at.z + 0.5), world.server.ticks.toLong(), VibrationCreatureBrain.Source.PLAYER, ArchivePaleMan.DESK_BLOW,
        )
    }

    /** What he is doing, for `/et ch2 l3 library pale`. */
    fun report(server: MinecraftServer): String {
        val man = find(server) ?: return "The Stone Maw is not there."
        return "The Stone Maw is ${man.mind.state} at (${man.blockX} ${man.blockY} ${man.blockZ}), target ${man.mind.target}."
    }

    // --- his tick ----------------------------------------------------------------------------------

    private fun drive(man: VibrationCreatureEntity, world: ServerWorld) {
        if (frozen) {
            man.fightPose(VibrationCreatureBrain.State.REST)
            man.fightStand(null)
            return
        }
        val now = world.server.ticks.toLong()
        val home = data.anchors.point(ArchiveLibrary.PALE_HOME_ANCHOR)?.position ?: Position(man.x, man.y, man.z)
        val before = man.mind.state
        val decision = man.mind.tick(
            VibrationCreatureBrain.Senses(
                now, Position(man.x, man.y, man.z), home, vibrations(world, now), nearestPlayer(world, man),
                if (man.fightNavBlocked) VibrationCreatureBrain.Nav.BLOCKED else VibrationCreatureBrain.Nav.MOVING,
            ),
            ArchivePaleMan.CONFIG,
        )
        if (decision.state != before) {
            EveryTunnel.LOGGER.info(
                "Library Stone Maw {} at ({}, {}, {}): {} -> {}, target {}", man.id, man.blockX, man.blockY, man.blockZ, before, decision.state, decision.target,
            )
        }
        man.fightPose(decision.state)
        val target = decision.target
        if (target == null || decision.speed <= 0.0) man.fightStand(target) else man.fightSteer(target, decision.speed)
        if (decision.oriented) man.fightSound(Ch2Sounds.CH2L2_CREATURE_CLICK, 1.0f)
        if (decision.windup) man.fightSound(Ch2Sounds.CH2L2_CREATURE_WINDUP, 1.2f)
        if (decision.struck) {
            world.playSoundFromEntity(null, man, Ch2Sounds.CH2L2_CREATURE_STRIKE, SoundCategory.HOSTILE, 1.2f, 1.0f)
            decision.hit?.let { id ->
                (world.getPlayerByUuid(id) as? ServerPlayerEntity)?.let { player ->
                    EveryTunnel.LOGGER.info("Library Stone Maw {} kills {}", man.id, player.gameProfile.name)
                    player.damage(man.damageSources.mobAttack(man), LETHAL_DAMAGE)
                }
            }
        }
    }

    /** What the players did in the library since the last tick, as the vibrations he feels, and the desk's blows. */
    private fun vibrations(world: ServerWorld, now: Long): List<VibrationCreatureBrain.Vibration> {
        val dimension = world.registryKey.value.toString()
        val floor = data.anchors.zone(ArchiveLibrary.ZONE)?.box
        val out = ArrayList<VibrationCreatureBrain.Vibration>()
        if (floor != null) {
            for (noise in NoiseSystem.recent()) {
                if (noise.tick <= lastScan) break
                val who = noise.playerId ?: continue
                if (noise.dimension != dimension || !floor.contains(noise.x, noise.y, noise.z)) continue
                val player = world.getPlayerByUuid(who) as? ServerPlayerEntity ?: continue
                val kind = ArchivePaleMan.heard(noise.source, Ch2L3Library.isCarrying(player)) ?: continue
                out += VibrationCreatureBrain.Vibration(Position(noise.x, noise.y, noise.z), noise.tick, VibrationCreatureBrain.Source.PLAYER, kind, playerId = who)
            }
        }
        lastScan = now - 1
        out += blows
        blows.clear()
        // Just arrived: what is made now is not heard (and not heard later either: it is used up).
        if (now < graceUntil) out.clear()
        return out
    }

    /** The nearest player in the library, alive and about his height. */
    private fun nearestPlayer(world: ServerWorld, man: VibrationCreatureEntity): VibrationCreatureBrain.NearbyPlayer? {
        val floor = data.anchors.zone(ArchiveLibrary.ZONE)?.box ?: return null
        val player = world.players
            .filter { it.isAlive && !it.isSpectator && floor.contains(it.x, it.y, it.z) && it.y - man.y in -2.0..4.0 }
            .minByOrNull { Math.hypot(it.x - man.x, it.z - man.z) } ?: return null
        return VibrationCreatureBrain.NearbyPlayer(player.uuid, Math.hypot(player.x - man.x, player.z - man.z))
    }
}
