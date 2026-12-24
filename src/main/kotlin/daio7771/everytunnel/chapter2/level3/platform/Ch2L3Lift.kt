package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.level2.platform.Ch2L2Ending
import daio7771.everytunnel.chapter2.level3.core.ArchiveLift
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.platform.CollapseHooks
import daio7771.everytunnel.common.platform.DeathHooks
import daio7771.everytunnel.common.platform.TickProfiler
import daio7771.everytunnel.common.platform.WallTextBlockEntity
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.sound.SoundCategory
import net.minecraft.util.math.BlockPos
import net.minecraft.util.math.Vec3d
import java.util.UUID
import kotlin.math.hypot

/**
 * The lift at the end of the last corridor and the end of the level (F8d, [ArchiveLift]): the door (three gates of the map across the corridor's last column, shut as built)
 * opens from the middle when a player comes within [ArchiveLift.OPEN_DISTANCE] of it, with the lift's door sound. A player who steps into the cab ([ArchiveLift.CAB_ANCHOR]) is
 * held still (put back on their spot each tick, with no Slowness: it would zoom the view) and the ending begins ([ArchiveLift.eventAt]): the door shuts from the edges, the wall of void strikes it (the camera shakes, the catch's boom), the screen fades to
 * white and, once it is whole, the player is taken to the Past hall ([ArchiveLift.HAND_OVER_ANCHOR], F12A-4) and the white clears: [Ch2L3Past] plays there. Until the library
 * (F12B/C) exists the Past ends with the card ("To be continued", [card]: [Ch2L2Ending]'s packet with a white background) before the game leaves the world for the main menu, saved. While the door shuts
 * the cab trembles and the floor indicator over its back wall counts down into floors that do not exist ([ArchiveLift.floorAt]). The door does not open
 * again while an ending runs. A restart of the level (a death, CONTINUE) puts the door back shut (with the chase's own put-back of its corridor). Sounds are placeholders until
 * F9's. Server thread only.
 */
object Ch2L3Lift {

    private enum class Door { SHUT, OPENING, OPEN }

    private var door = Door.SHUT
    private var doorTicks = 0

    /** The ticks since a player stepped into the cab, by player. */
    private val endings = HashMap<UUID, Int>()

    /** Whether the cab's hum has started for the endings now running: one hum for all of them, not one per player (it is heard by everyone near the cab). */
    private var humStarted = false

    /** Where each player is held still in the cab (their spot as the ending began): [Ch2L3Hold] puts them back there each tick, with no Slowness (which would zoom the view). */
    private val holds = HashMap<UUID, Vec3d>()

    private val data get() = Ch2L3DataLoader.data

    fun register() {
        TickProfiler.endServerTick.register(::tick)
        // Told whenever the level is (re)started for a player, a death's restart too: the door is shut again and no ending is running.
        Ch2L3.onStart { player, _ ->
            endings.remove(player.uuid)
            holds.remove(player.uuid)
            shutAtOnce(player.server)
        }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ -> endings.remove(handler.player.uuid); holds.remove(handler.player.uuid) }
        ServerLifecycleEvents.SERVER_STOPPED.register { endings.clear(); holds.clear(); humStarted = false; door = Door.SHUT; doorTicks = 0 }
    }

    private fun tick(server: MinecraftServer) {
        val world = Ch2L3Objects.levelWorld(server) ?: return
        val doorAt = data.anchors.point(ArchiveLift.DOOR_ANCHOR)?.position ?: return
        val cabAt = data.anchors.point(ArchiveLift.CAB_ANCHOR)?.position ?: return
        val players = server.playerManager.playerList.filter { Ch2L3Objects.canAct(it) && it.serverWorld === world }
        if (endings.isEmpty()) humStarted = false
        if (endings.isEmpty()) tickDoor(world, doorAt.x, doorAt.y, doorAt.z, players)
        for (player in players) {
            val id = player.uuid
            val ticks = endings[id]
            if (ticks == null) {
                if (door == Door.OPEN && ArchiveLift.inCab(player.x, player.z, cabAt.x, cabAt.z) && kotlin.math.abs(player.y - cabAt.y) < 3.0) {
                    endings[id] = 0
                    EveryTunnel.LOGGER.info("Chapter 2 Level 3: {} steps into the lift, the end of the level", player.gameProfile.name)
                }
            } else {
                endings[id] = ticks + 1
                ending(world, player, ticks + 1, doorAt.x + 1.0, doorAt.y + 1.5, doorAt.z)
            }
        }
    }

    /** The door: shut until a player is near, then its gates open one after another; open until the level restarts. */
    private fun tickDoor(world: ServerWorld, x: Double, y: Double, z: Double, players: List<ServerPlayerEntity>) {
        when (door) {
            Door.SHUT -> if (players.any { ArchiveLift.shouldOpen(hypot(it.x - x, it.z - z)) && kotlin.math.abs(it.y - y) < 4.0 }) {
                door = Door.OPENING
                doorTicks = 0
                world.playSound(null, x + 1.0, y + 1.5, z, Ch2Sounds.CH2L3_LIFT_DOOR, SoundCategory.AMBIENT, 2.0f, 1.0f)
                setGates(world, ArchiveLift.openGates(0), ArchiveLift.GATES)
            }
            Door.OPENING -> {
                doorTicks++
                setGates(world, ArchiveLift.openGates(doorTicks), ArchiveLift.GATES)
                if (doorTicks >= ArchiveLift.DOOR_TICKS) door = Door.OPEN
            }
            Door.OPEN -> {}
        }
    }

    /** One tick of [player]'s ending, [ticks] after they stepped into the cab; [x], [y], [z] is the door's middle. */
    private fun ending(world: ServerWorld, player: ServerPlayerEntity, ticks: Int, x: Double, y: Double, z: Double) {
        hold(player)
        if (!humStarted) {
            humStarted = true
            world.playSound(null, x, y, z, Ch2Sounds.CH2L3_CAB_HUM, SoundCategory.AMBIENT, 1.0f, 1.0f)
        }
        if (ticks > ArchiveLift.SHUT_AT && ticks <= ArchiveLift.SHUT_AT + ArchiveLift.DOOR_TICKS) {
            setGates(world, ArchiveLift.stillOpen(ticks - ArchiveLift.SHUT_AT - 1), ArchiveLift.GATES)
        }
        if (ticks > ArchiveLift.SHUT_AT && ticks <= ArchiveLift.BOOM_AT && ticks % ArchiveLift.FLOOR_STEP_TICKS == 0) showFloor(world, ArchiveLift.floorAt(ticks))
        when (ArchiveLift.eventAt(ticks)) {
            ArchiveLift.Event.SHUT -> {
                world.playSound(null, x, y, z, Ch2Sounds.CH2L3_LIFT_DOOR, SoundCategory.AMBIENT, 2.0f, 0.9f)
                shake(player, ArchiveLift.TREMOR_STRENGTH, ArchiveLift.BOOM_AT - ArchiveLift.SHUT_AT)
            }
            ArchiveLift.Event.BOOM -> {
                world.playSound(null, x, y, z, Ch2Sounds.CH2L3_CHASE_CAUGHT, SoundCategory.AMBIENT, 3.0f, 0.8f)
                shake(player, 1f, 60)
            }
            ArchiveLift.Event.WHITE -> DeathHooks.sendFade(player, 1f, ArchiveLift.WHITE_SECONDS, DeathHooks.WHITE)
            ArchiveLift.Event.HAND_OVER -> handOver(player)
            null -> {}
        }
    }

    /** The white is whole: the player goes to the Past hall, free to move again, and the white clears slowly. Their ending is over (the door stays open until the level restarts). */
    private fun handOver(player: ServerPlayerEntity) {
        endings.remove(player.uuid)
        holds.remove(player.uuid)
        if (!Ch2L3.moveTo(player, ArchiveLift.HAND_OVER_ANCHOR)) {
            EveryTunnel.LOGGER.error("Chapter 2 Level 3: the Past hall's anchor {} is missing, the level ends with the card", ArchiveLift.HAND_OVER_ANCHOR)
            card(player)
            return
        }
        DeathHooks.sendFade(player, 0f, ArchiveLift.ARRIVAL_FADE_SECONDS, DeathHooks.WHITE)
    }

    /**
     * The card over a white screen, then the main menu (the client's [Ch2L2Ending.PACKET] overlay): its fade (none, the screen is white), its ticks, its text and its colour.
     * The end of the level for now: [Ch2L3Past] sends it when its scene is over (and this, if the hall cannot be reached).
     */
    fun card(player: ServerPlayerEntity) {
        if (!ServerPlayNetworking.canSend(player, Ch2L2Ending.PACKET)) return
        val buf = PacketByteBufs.create()
        buf.writeVarInt(0)
        buf.writeVarInt(ArchiveLift.CARD_TICKS)
        buf.writeString(ArchiveLift.CARD_KEY)
        buf.writeInt(DeathHooks.WHITE)
        ServerPlayNetworking.send(player, Ch2L2Ending.PACKET, buf)
    }

    private fun shake(player: ServerPlayerEntity, strength: Float, ticks: Int) {
        if (!ServerPlayNetworking.canSend(player, CollapseHooks.SHAKE_PACKET_ID)) return
        val buf = PacketByteBufs.create()
        buf.writeFloat(strength)
        buf.writeVarInt(ticks)
        ServerPlayNetworking.send(player, CollapseHooks.SHAKE_PACKET_ID, buf)
    }

    /** [player] stays where they stood when the ending began, the camera free ([Ch2L3Hold]). */
    private fun hold(player: ServerPlayerEntity) {
        Ch2L3Hold.pin(player, holds.getOrPut(player.uuid) { player.pos })
    }

    /** The gates in [open] are opened and the rest of [all] shut, where their chunks are loaded. */
    private fun setGates(world: ServerWorld, open: List<String>, all: List<String>) {
        for (gate in all) if (Ch2L3Build.gateLoaded(world, gate)) Ch2L3Build.setGate(world, gate, if (gate in open) "open" else "shut")
    }

    /** The door shut at once (a restart of the level). */
    private fun shutAtOnce(server: MinecraftServer) {
        door = Door.SHUT
        doorTicks = 0
        val world = Ch2L3Objects.levelWorld(server) ?: return
        setGates(world, emptyList(), ArchiveLift.GATES)
        showFloor(world, ArchiveLift.floorAt(0))
    }

    /** The floor indicator in the cab says [text], where its chunk is loaded (the plan's `wall_text` block at the anchor [ArchiveLift.INDICATOR_ANCHOR]). */
    private fun showFloor(world: ServerWorld, text: String) {
        val at = data.anchors.point(ArchiveLift.INDICATOR_ANCHOR)?.position ?: return
        val pos = BlockPos.ofFloored(at.x, at.y, at.z)
        if (!world.isChunkLoaded(pos)) return
        (world.getBlockEntity(pos) as? WallTextBlockEntity)?.say(text, WallTextBlockEntity.Style.SCREEN)
    }
}
