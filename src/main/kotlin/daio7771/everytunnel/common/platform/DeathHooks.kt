package daio7771.everytunnel.common.platform

import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.core.LevelManager
import daio7771.everytunnel.common.core.PlayerLocationTracker
import daio7771.everytunnel.common.core.level.LevelDefinition
import daio7771.everytunnel.common.core.death.DeathCause
import daio7771.everytunnel.common.core.progress.Checkpoint
import daio7771.everytunnel.common.systems.ResourceSystem
import daio7771.everytunnel.common.world.LevelTriggers
import daio7771.everytunnel.common.world.WorldRules
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.server.world.ServerWorld
import net.minecraft.entity.attribute.EntityAttributeModifier
import net.minecraft.entity.attribute.EntityAttributes
import net.minecraft.entity.damage.DamageSource
import net.minecraft.network.PacketByteBuf
import net.minecraft.registry.Registries
import net.minecraft.registry.RegistryKey
import net.minecraft.registry.RegistryKeys
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.sound.SoundCategory
import net.minecraft.util.Identifier
import net.minecraft.util.math.Vec3d
import java.util.UUID
import daio7771.everytunnel.common.core.level.SpawnPoint

/**
 * Dying in a level restarts it, without vanilla's death screen.
 *
 * When a player would die while the world rules apply (Survival or Adventure in a world
 * with levels), they stay alive instead: they hear `event.death`, the screen fades to
 * black ([FADE_OUT_TICKS]), they cannot move and nothing hurts them; on the black, but in Levels 1
 * and 4, the death screen says what killed them, with a tip ([DeathCause], sent to the client's
 * `DeathScreen`), and the black stays until they press its "Try again" (or Esc: [RETRY_PACKET_ID]);
 * in the dark they are
 * taken to the start of the level they were last in (its first spawn point tagged
 * `player`) with full health and resources, and the Pale men of that level go back to
 * their spawn points and start over (the Observers too, and Level 5's Hunters and Distortions,
 * [DistortionHooks.restart]). Then the screen fades back in ([FADE_IN_TICKS]).
 * The inventory is kept: what was picked up stays picked up.
 *
 * A death in a zone tagged [BACK_TO_KEY_TAG] (Level 5's entry corridor, the Cloud's game) goes further back:
 * to Level 4 by the Master Key's table, as it was before the key was taken ([LoungeClosingHooks.takeBack]),
 * and its game is over, its Cloud gone ([CloudGameHooks.died]).
 *
 * A player of a later chapter ([ChapterRestarts]) dies the same way, and comes back where their chapter says, which then puts its level
 * back ([ChapterRestarts.Restart.reset]); the death is not counted in Chapter 1's saved game.
 *
 * A player who never entered a level dies the vanilla way.
 */
object DeathHooks {

    /** What a chapter adds to a death (Chapter 1's: the thing carried is put back, the Pale men go home...). Every call does nothing by default. */
    interface Listener {
        /** The fatal hit, before the player is frozen. */
        fun died(player: ServerPlayerEntity) {}

        /** The level and the spot a death tagged `back_to_key` comes back to instead of the level's start, or null. */
        fun backTo(): Pair<LevelDefinition, SpawnPoint>? = null

        /** The player is sent to [backTo]: the world it comes back to is put as it was. */
        fun tookBack(player: ServerPlayerEntity) {}

        /** After the player restarted in [levelId] (in its [world]): the level's creatures and puzzles go back. */
        fun restarted(player: ServerPlayerEntity, world: ServerWorld, level: LevelDefinition, levelId: String) {}
    }

    val listeners = java.util.concurrent.CopyOnWriteArrayList<Listener>()

    /** Screen fade, sent to the client: target darkness (0 to 1) and seconds to get there. */
    val FADE_PACKET_ID = Identifier(EveryTunnel.MOD_ID, "screen_fade")

    /** What killed the player ([DeathCause.id]), sent to the client when they die, for the death screen. */
    val CAUSE_PACKET_ID = Identifier(EveryTunnel.MOD_ID, "death_cause")

    /** From the client: the player pressed the death screen's "Try again". */
    val RETRY_PACKET_ID = Identifier(EveryTunnel.MOD_ID, "death_retry")

    const val FADE_OUT_TICKS = 30
    /** Taken to the level start in the middle of the darkness. */
    private const val RESTART_TICK = 50
    private const val FADE_IN_START_TICK = 60
    private const val FADE_IN_TICKS = 30

    const val BACK_TO_KEY_TAG = "back_to_key"

    private val FREEZE_ID: UUID = UUID.fromString("5c0b8e8e-2f4c-4d0a-9a51-6f2b8f3d7a10")

    /**
     * [levelId]: the Chapter 1 level, or null for a later chapter's [chapter] restart. [waits]: a death screen shows, and the black stays
     * until the player has [retried]. [backToKey]: see [BACK_TO_KEY_TAG].
     */
    private class Dying(
        val levelId: String?,
        val chapter: ChapterRestarts.Restart?,
        val waits: Boolean,
        val backToKey: Boolean,
        var ticks: Int = 0,
        var restarted: Boolean = false,
        var retried: Boolean = false,
    )

    // Server thread only.
    private val dying = HashMap<UUID, Dying>()

    /** What a level says killed a player it is about to kill ([die]), in place of the damage's own cause. */
    private val told = HashMap<UUID, String>()
    private val lastLevel = HashMap<UUID, String>()

    fun register() {
        LevelTriggers.register { change -> change.current.levelId?.let { lastLevel[change.playerId] = it } }
        ServerLivingEntityEvents.ALLOW_DEATH.register { entity, source, _ ->
            val player = entity as? ServerPlayerEntity ?: return@register true
            if (player.uuid in dying) {
                player.health = 1f
                return@register false
            }
            if (!WorldRules.appliesTo(player.isCreative, player.isSpectator)) return@register true
            val chapter = ChapterRestarts.of(player)
            val levelId = lastLevel[player.uuid]
            if (chapter == null && (levelId == null || startOf(levelId) == null)) return@register true
            startDying(player, if (chapter == null) levelId else null, chapter, source)
            false
        }
        ServerLivingEntityEvents.ALLOW_DAMAGE.register { entity, _, _ -> entity.uuid !in dying }
        TickProfiler.endServerTick.register(::tick)
        ServerPlayNetworking.registerGlobalReceiver(RETRY_PACKET_ID) { server, player, _, _, _ ->
            server.execute { dying[player.uuid]?.retried = true }
        }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ ->
            // Leaving while dying: finish now, so they come back alive at the level start.
            val player = handler.player
            dying.remove(player.uuid)?.let { state -> if (!state.restarted) restart(player, state) }
            unfreeze(player)
            lastLevel.remove(player.uuid)
        }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            dying.clear()
            lastLevel.clear()
        }
    }

    /** True from the fatal hit until the screen starts fading back in; a dying player makes no noise. */
    fun isDying(player: ServerPlayerEntity): Boolean = player.uuid in dying

    /**
     * Kills [player] with a cause of the level's own, [causeId]: the death screen shows `death.every_tunnel.<causeId>` and its `.tip`.
     * An id starting with [TRAP_PREFIX] is a trap, told as "You died" and what happened rather than "Killed by".
     */
    fun die(player: ServerPlayerEntity, causeId: String) {
        told[player.uuid] = causeId
        player.kill()
        told.remove(player.uuid)
    }

    const val TRAP_PREFIX = "trap_"

    private fun startDying(player: ServerPlayerEntity, levelId: String?, chapter: ChapterRestarts.Restart?, source: DamageSource) {
        for (listener in listeners) listener.died(player)
        player.health = 1f
        player.isSprinting = false
        val cause = if (chapter != null) causeOf(chapter.quiet, source) else causeOf(levelId!!, source)
        val causeId = told.remove(player.uuid) ?: cause?.id
        val shown = causeId != null && ServerPlayNetworking.canSend(player, CAUSE_PACKET_ID)
        val backToKey = chapter == null && BACK_TO_KEY_TAG in LevelManager.tagsOf(PlayerLocationTracker.locationOf(player.uuid).zones)
        dying[player.uuid] = Dying(levelId, chapter, waits = shown, backToKey = backToKey)
        player.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED)?.let { speed ->
            if (speed.getModifier(FREEZE_ID) == null) {
                speed.addTemporaryModifier(
                    EntityAttributeModifier(FREEZE_ID, "Every Tunnel: dying", -1.0, EntityAttributeModifier.Operation.MULTIPLY_TOTAL),
                )
            }
        }
        player.playSound(ModSounds.DEATH, SoundCategory.PLAYERS, 1f, 1f)
        sendFade(player, 1f, FADE_OUT_TICKS / 20f)
        if (shown) ServerPlayNetworking.send(player, CAUSE_PACKET_ID, PacketByteBufs.create().writeString(causeId!!))
        val where = levelId ?: "a later chapter's level"
        EveryTunnel.LOGGER.info("{} died in {}: restarting the level", player.name.string, where)
        PlaytestLog.died(player, where, source)
        if (chapter == null) ProgressService.get().addDeath(player)
        AchievementHooks.died(player, source)
    }

    private fun tick(server: MinecraftServer) {
        val iterator = dying.entries.iterator()
        while (iterator.hasNext()) {
            val (id, state) = iterator.next()
            val player = server.playerManager.getPlayer(id)
            if (player == null) {
                iterator.remove()
                continue
            }
            state.ticks++
            if (state.ticks >= RESTART_TICK && !state.restarted) {
                state.restarted = true
                restart(player, state)
            }
            val done = if (state.waits) state.restarted && state.retried else state.ticks >= FADE_IN_START_TICK
            if (done) {
                iterator.remove()
                unfreeze(player)
                sendFade(player, 0f, FADE_IN_TICKS / 20f)
            }
        }
    }

    private fun restart(player: ServerPlayerEntity, state: Dying) {
        state.chapter?.let {
            restartInChapter(player, it)
            return
        }
        val levelId = state.levelId ?: return
        val level = LevelManager.get(levelId)
        // Level 5's entry corridor goes back to before Level 4's Master Key was taken.
        val back = if (state.backToKey) listeners.firstNotNullOfOrNull { it.backTo() } else null
        // A restart point reached in this level (Level 5's Lab hall) comes before its start.
        val checkpoint = Checkpoint.parse(ProgressService.get().checkpoint(player))
        val start = back?.second ?: checkpoint?.takeIf { it.levelId == levelId }?.pointId?.let { level?.spawnPoint(it) } ?: startOf(levelId)
        val world = level?.let { worldOf(player, it) }
        val startWorld = back?.first?.let { worldOf(player, it) } ?: world
        if (start == null || world == null || startWorld == null) {
            EveryTunnel.LOGGER.warn("Cannot restart {} for {}: the level or its start is gone", levelId, player.name.string)
            return
        }
        if (back != null) {
            for (listener in listeners) listener.tookBack(player)
        }
        player.stopRiding()
        player.teleport(startWorld, start.position.x, start.position.y, start.position.z, start.yaw, start.pitch)
        restored(player)

        for (listener in listeners) listener.restarted(player, world, level, levelId)
        DistortionHooks.restart(world, levelId)
        CollapseHooks.reset(player.server, levelId)
    }

    /** A later chapter's player at the place [restart] names, as after any death; then the chapter puts its level back. */
    private fun restartInChapter(player: ServerPlayerEntity, restart: ChapterRestarts.Restart) {
        val world = player.server.getWorld(RegistryKey.of(RegistryKeys.WORLD, restart.world))
        if (world == null) {
            EveryTunnel.LOGGER.warn("Cannot restart {}: their chapter's place is in {}, which is not there", player.name.string, restart.world)
            return
        }
        player.stopRiding()
        player.teleport(world, restart.x, restart.y, restart.z, restart.yaw, restart.pitch)
        restored(player)
        restart.reset(player)
    }

    /** Standing again: still, unhurt, nothing on them, full health and resources (the flashlight off). */
    private fun restored(player: ServerPlayerEntity) {
        player.velocity = Vec3d.ZERO
        player.fallDistance = 0f
        player.extinguish()
        player.clearStatusEffects()
        player.health = player.maxHealth
        ResourceSystem.reset(player.uuid)
    }

    private fun worldOf(player: ServerPlayerEntity, level: LevelDefinition) =
        player.server.getWorld(RegistryKey.of(RegistryKeys.WORLD, Identifier(level.dimension)))

    /** What the death screen names for a death in [levelId] by [source], or null for none. */
    private fun causeOf(levelId: String, source: DamageSource): DeathCause? {
        val order = LevelManager.get(levelId)?.order ?: return null
        return causeOf(order in DeathCause.QUIET_LEVELS, source)
    }

    /** What the death screen names for a death by [source] in a level with enemies, or, [quiet], without. */
    private fun causeOf(quiet: Boolean, source: DamageSource): DeathCause? {
        val killer = (source.attacker ?: source.source)?.let { Registries.ENTITY_TYPE.getId(it.type).toString() }
        val damage = source.typeRegistryEntry.key.map { it.value.toString() }.orElse("")
        return DeathCause.of(quiet, killer, damage)
    }

    private fun unfreeze(player: ServerPlayerEntity) {
        player.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED)?.removeModifier(FREEZE_ID)
    }

    private fun startOf(levelId: String) =
        LevelManager.get(levelId)?.spawnPoints?.firstOrNull { RespawnHooks.TAG in it.tags }

    /** Black by default; [rgb] (0xRRGGBB) fades to another colour, e.g. [WHITE] (Chapter 2's white area). */
    fun sendFade(player: ServerPlayerEntity, darkness: Float, seconds: Float, rgb: Int = BLACK) {
        if (!ServerPlayNetworking.canSend(player, FADE_PACKET_ID)) return
        val buf = PacketByteBufs.create()
        buf.writeFloat(darkness)
        buf.writeFloat(seconds)
        buf.writeInt(rgb)
        ServerPlayNetworking.send(player, FADE_PACKET_ID, buf)
    }

    const val BLACK = 0x000000
    const val WHITE = 0xFFFFFF

    /** What a fade packet says: how covered the screen ends up ([darkness], 0 to 1), the [seconds] it takes and its colour ([rgb], 0xRRGGBB). */
    data class Fade(val darkness: Float, val seconds: Float, val rgb: Int)

    fun readFade(buf: PacketByteBuf): Fade = Fade(buf.readFloat(), buf.readFloat(), if (buf.isReadable) buf.readInt() else BLACK)
}
