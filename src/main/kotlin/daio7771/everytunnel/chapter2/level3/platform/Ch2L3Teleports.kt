package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.level3.core.ArchiveTeleports
import daio7771.everytunnel.chapter2.level3.core.Ch2L3Hop
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.platform.DeathHooks
import daio7771.everytunnel.common.platform.TickProfiler
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket
import net.minecraft.network.packet.s2c.play.TitleS2CPacket
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.text.Text
import net.minecraft.util.math.Vec3d
import java.util.UUID

/**
 * The white area's teleports (F7, F7.5, `level.json` `whiteArea`): ESCAPE to the White Room, the White Room's door to the garages, the hole down to the last
 * room, and its door on to the chase.
 *
 * Stepping on the `from` anchor of a hop ([ArchiveTeleports.hopAt]) fades the screen to white ([DeathHooks.sendFade]); when it is white ([Ch2L3WhiteArea.fadeOut]
 * seconds later) the player is stood at the hop's `to` anchor ([Ch2L3.moveTo]). Then, if the hop has a hold ([Ch2L3Hop.holdSeconds]: the fall down the hole holds
 * six seconds), the player is kept still in the white ([Ch2L3Hold]: put back on their spot each tick, no Slowness, which would zoom the view) until it is over; then the white fades away
 * ([Ch2L3WhiteArea.fadeIn]). No key, no click: it is automatic, and one way (no hop leads back). Right after the white has gone no hop starts for a short
 * cooldown. No sound yet: the white's own sounds are F9's.
 *
 * A hop with a title ([Ch2L3Hop.title], F9a: "The Tesseract" on arriving in the first garage) shows it in large letters (the vanilla title) once its white has gone
 * away, never over the white, where it would not be seen. The ESCAPE hop starts from the duct's pit, not from a step on its anchor: [Ch2L3Exit] breaks the
 * floor and the fall into the pit is what the wide radius of that hop catches.
 *
 * Nothing here hurts: the white area has no creatures. What is in flight (a jump waiting for the white, the hold, the cooldown) is kept by player and forgotten
 * when they stop playing the level, die or leave. Server thread only.
 */
object Ch2L3Teleports {

    /** A jump in flight: waiting for the screen to be white, or holding the player still once they have arrived. */
    private class Pending(val hop: Ch2L3Hop, var holding: Boolean, var ticksLeft: Int, var spot: Vec3d? = null)

    private val pending = HashMap<UUID, Pending>()
    private val cooldown = HashMap<UUID, Int>()

    /** A title waiting for the white to go away: its lang key and the ticks left. */
    private class TitleDue(val key: String, var ticksLeft: Int)

    private val titles = HashMap<UUID, TitleDue>()

    /** The vanilla title's fade in, stay and fade out (ticks), placeholders to tune in the test. */
    private const val TITLE_FADE_IN = 10
    private const val TITLE_STAY = 70
    private const val TITLE_FADE_OUT = 30

    private val data get() = Ch2L3DataLoader.data

    fun register() {
        TickProfiler.endServerTick.register(::tick)
        // Told whenever the level is (re)started for a player, a death's restart too: what was in flight is forgotten.
        Ch2L3.onStart { player, _ -> forget(player.uuid) }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ -> forget(handler.player.uuid) }
    }

    private fun forget(id: UUID) {
        pending.remove(id)
        cooldown.remove(id)
        titles.remove(id)
    }

    private fun tick(server: MinecraftServer) {
        val rules = data.level.whiteArea
        if (rules.hops.isEmpty()) return
        for (player in server.playerManager.playerList) {
            val id = player.uuid
            if (!Ch2L3Objects.canAct(player) || player.serverWorld.registryKey.value.toString() != data.anchors.dimension) {
                if (pending.containsKey(id) || cooldown.containsKey(id) || titles.containsKey(id)) forget(id)
                continue
            }
            titles[id]?.let { due ->
                if (--due.ticksLeft <= 0) {
                    titles.remove(id)
                    showTitle(player, due.key)
                }
            }
            val waiting = pending[id]
            if (waiting != null) {
                advance(player, waiting)
                continue
            }
            val left = cooldown[id]
            if (left != null) {
                if (left > 1) cooldown[id] = left - 1 else cooldown.remove(id)
                continue
            }
            val spot = { name: String -> data.anchors.point(name)?.position?.let { ArchiveTeleports.Spot(name, it.x, it.y, it.z) } }
            val hop = ArchiveTeleports.hopAt(rules, spot, player.x, player.y, player.z)
            if (hop != null) begin(player, hop)
        }
    }

    /** [player] stepped on [hop]'s anchor: the screen goes white, and the jump waits for it. */
    private fun begin(player: ServerPlayerEntity, hop: Ch2L3Hop) {
        val seconds = data.level.whiteArea.fadeOut(hop)
        pending[player.uuid] = Pending(hop, holding = false, ticksLeft = maxOf(1, ArchiveTeleports.ticks(seconds)))
        DeathHooks.sendFade(player, 1f, seconds.toFloat(), DeathHooks.WHITE)
    }

    /** One tick of a jump in flight: the wait for the white, or the hold. */
    private fun advance(player: ServerPlayerEntity, waiting: Pending) {
        if (waiting.holding) {
            if (--waiting.ticksLeft <= 0) {
                finish(player, waiting.hop)
            } else {
                freeze(player, waiting)
            }
        } else if (--waiting.ticksLeft <= 0) {
            arrive(player, waiting)
        }
    }

    /** The screen is white: [player] is stood where the hop leads, then held still if the hop holds, or let go at once. */
    private fun arrive(player: ServerPlayerEntity, waiting: Pending) {
        val hop = waiting.hop
        if (Ch2L3.moveTo(player, hop.to)) {
            EveryTunnel.LOGGER.info("Chapter 2 Level 3: {} goes {} -> {}", player.gameProfile.name, hop.from, hop.to)
        } else {
            EveryTunnel.LOGGER.warn("Chapter 2 Level 3: the teleport {} -> {} cannot take {}: no such anchor, or the level's world is not there", hop.from, hop.to, player.gameProfile.name)
        }
        val hold = ArchiveTeleports.ticks(hop.holdSeconds)
        if (hold > 0) {
            waiting.holding = true
            waiting.ticksLeft = hold
            waiting.spot = player.pos
            freeze(player, waiting)
        } else {
            finish(player, hop)
        }
    }

    /** The jump is over: the white fades away and the cooldown starts. */
    private fun finish(player: ServerPlayerEntity, hop: Ch2L3Hop) {
        val rules = data.level.whiteArea
        pending.remove(player.uuid)
        cooldown[player.uuid] = maxOf(1, ArchiveTeleports.ticks(rules.cooldownSeconds))
        DeathHooks.sendFade(player, 0f, rules.fadeIn(hop).toFloat(), DeathHooks.WHITE)
        hop.title?.let { titles[player.uuid] = TitleDue(it, ArchiveTeleports.ticks(rules.fadeIn(hop)) + 1) }
    }

    /** The large centred title [key] (the vanilla title: it fades in, stays and fades out), with no subtitle. */
    private fun showTitle(player: ServerPlayerEntity, key: String) {
        val network = player.networkHandler
        network.sendPacket(TitleFadeS2CPacket(TITLE_FADE_IN, TITLE_STAY, TITLE_FADE_OUT))
        network.sendPacket(SubtitleS2CPacket(Text.empty()))
        network.sendPacket(TitleS2CPacket(Text.translatable(key)))
    }

    /** One tick of the hold: [player] stays on the spot they arrived at, the camera free ([Ch2L3Hold]; no Slowness, which would zoom the view). */
    private fun freeze(player: ServerPlayerEntity, waiting: Pending) {
        Ch2L3Hold.pin(player, waiting.spot ?: return)
    }
}
