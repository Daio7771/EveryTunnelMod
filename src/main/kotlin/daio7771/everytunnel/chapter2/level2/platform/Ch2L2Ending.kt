package daio7771.everytunnel.chapter2.level2.platform

import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.chapter2.core.ElevatorFall
import daio7771.everytunnel.common.core.cutscene.SceneFrame
import daio7771.everytunnel.chapter2.level2.core.Ch2L2Flood
import daio7771.everytunnel.chapter2.level2.core.Ch2L2State
import daio7771.everytunnel.chapter2.platform.Ch2Blocks
import daio7771.everytunnel.common.core.cutscene.Local
import daio7771.everytunnel.common.platform.DeathHooks
import daio7771.everytunnel.common.platform.LightMode
import net.minecraft.block.Block
import net.minecraft.particle.ParticleTypes
import net.minecraft.util.math.BlockPos
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.entity.attribute.EntityAttributeModifier
import net.minecraft.entity.attribute.EntityAttributes
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.util.Identifier
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.roundToInt

/**
 * The end of Chapter 2's Level 2, in the service lift after the reunion (phase 9; in the reunion room in 6.1, at the exit's door before):
 * [start] holds the player where they stand and plays the lift's fall ([Ch2L2Scenes.FALL], [ElevatorFall.fall]: the ascent, the stop, the
 * creaking, the fall); at its impact ([ElevatorFall.impactTick]) the screen goes black at once, and at its end ([ElevatorFall.fallTicks])
 * they are let go and [onFinished]'s listeners are told (`Chapter2` takes the player on into Level 3, The Archives, where they wake). A
 * skip of the fall ([skipFall]) goes black at once and ends it at the next tick, in the same state. If the client cannot play the scene,
 * the screen only fades to black over `ending.fade_seconds`, as before the fall. [Ch2L2Reunion] calls it when the lift's motor starts.
 *
 * While the fall plays, the cab does what [ElevatorFall] says on the same ticks: the floor indicator ([INDICATOR_ANCHOR], a
 * [LiftIndicatorBlock]) shows [ElevatorFall.indicatorAt], the cab's lamps (the lift's zone) flicker from the stop ([ElevatorFall.lightsAt]),
 * sparks fly up past the gate in the fall ([ElevatorFall.sparksAt]); [Ch2L2Reunion] has the two companions look and tremble
 * ([fallTick], [ElevatorFall.companionsAt]). The scene is told where the indicator and the two are ([ElevatorFall.FallPlaces]).
 *
 * Once the fall is over (played through or skipped) the cab is put back as built ([resetCab]).
 *
 * [start] is the one, idempotent end: the first time it also puts the player in [Ch2L2State.DONE] and saves the `ending.checkpoint`
 * with it, from which CONTINUE begins Level 3. Nothing else changes in the world. A start of the level or leaving the world clears it; a
 * death while it fades brings the player back to the lift in [Ch2L2State.DONE], and there it plays again. Server thread only.
 *
 * Level 2 no longer sends [PACKET] itself; Level 3's ending ([daio7771.everytunnel.chapter2.level3.platform.Ch2L3Lift], F8d) does, with a colour (white) after the card's
 * key: the client's card and menu (`client.Ch2L2EndingOverlay`) are shared. `level.json`'s `ending.card_seconds` and `ending.text` are Level 2's own and unused.
 */
object Ch2L2Ending {

    /** To the client: the fade's ticks, the card's ticks and the card's lang key. Not sent since Level 3 (see the class). */
    val PACKET = Identifier(EveryTunnel.MOD_ID, "ch2l2_ending")

    private val FREEZE_ID: UUID = UUID.fromString("0d6c1f3a-77e2-4c0b-9a1b-5e2f8a9d4b21")

    private val data get() = Ch2L2DataLoader.data

    /** The anchor of the lift's floor indicator: on its panel's face (the block is the cell it lies in). */
    const val INDICATOR_ANCHOR = "lift_indicator"

    /**
     * An ending playing: the ticks [left] until it is over, and until the screen goes black at once ([blackIn]; -1: none to come); with
     * the [scene] (the fall), its [total] ticks and what the cab last showed.
     */
    private class Run(var left: Int, var blackIn: Int, val scene: Boolean) {
        val total = left
        var shown = -1
        var lights: ElevatorFall.Lights? = null
    }

    /** The players whose ending is playing. */
    private val running = HashMap<UUID, Run>()

    private val finished = CopyOnWriteArrayList<(ServerPlayerEntity) -> Unit>()

    fun register() {
        Ch2L2.onStart { player, state ->
            release(player)
            if (state == Ch2L2State.DONE) start(player)
        }
        Ch2L2Perf.register("ending", ::tick)
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ -> running.remove(handler.player.uuid) }
        ServerLifecycleEvents.SERVER_STOPPED.register { running.clear() }
    }

    /** [listener] is told when a player's level is over and their screen black. */
    fun onFinished(listener: (ServerPlayerEntity) -> Unit) {
        finished += listener
    }

    fun isRunning(player: ServerPlayerEntity): Boolean = player.uuid in running

    /** The player whose fall is playing and its tick (from the gate shut), or null: for the companions ([Ch2L2Reunion]). */
    fun fallTick(server: MinecraftServer): Pair<ServerPlayerEntity, Int>? {
        for ((id, run) in running) {
            if (!run.scene) continue
            val player = server.playerManager.getPlayer(id) ?: continue
            return player to (run.total - run.left)
        }
        return null
    }

    /**
     * The ending for [player]. Unless [force] (the debug command), only from the reunion on. False, and nothing happens, if it is not
     * allowed or already running.
     */
    fun start(player: ServerPlayerEntity, force: Boolean = false): Boolean {
        val state = Ch2L2.state(player)
        val allowed = Ch2L2Flood.endingAllowed(state)
        if ((!allowed && !force) || player.uuid in running) return false
        val ending = data.level.ending
        hold(player)
        if (allowed) {
            if (state < Ch2L2State.DONE) Ch2L2.setState(player, Ch2L2State.DONE, "the reunion is over")
            Ch2L2.takeCheckpoint(player, ending.checkpoint)
        }
        val frame = SceneFrame(player.x, player.y, player.z, player.yaw.toDouble())
        if (Ch2L2Scenes.FALL.start(player, frame, places(frame).extras())) {
            running[player.uuid] = Run(ElevatorFall.fallTicks, ElevatorFall.impactTick, scene = true).also { drive(player, it, 0) }
        } else {
            running[player.uuid] = Run((ending.fadeSeconds * 20).roundToInt(), -1, scene = false)
            DeathHooks.sendFade(player, 1f, ending.fadeSeconds.toFloat())
        }
        EveryTunnel.LOGGER.info("Chapter 2 Level 2: {} reaches the end of the level", player.gameProfile.name)
        return true
    }

    /** The fall skipped ([Ch2L2Scenes.FALL]'s skip): black at once, and the end at the next tick, as if it had played through. */
    fun skipFall(player: ServerPlayerEntity) {
        val run = running[player.uuid] ?: return
        DeathHooks.sendFade(player, 1f, 0f)
        run.blackIn = -1
        run.left = 0
    }

    private fun tick(server: MinecraftServer) {
        if (running.isEmpty()) return
        val over = mutableListOf<Pair<ServerPlayerEntity, Run>>()
        for (entry in running.entries) {
            val player = server.playerManager.getPlayer(entry.key) ?: continue
            if (DeathHooks.isDying(player)) continue
            val run = entry.value
            if (run.scene && run.left > 0) drive(player, run, run.total - run.left)
            if (run.blackIn > 0 && --run.blackIn == 0) {
                // The impact: black at once, and it stays black into Level 3.
                DeathHooks.sendFade(player, 1f, 0f)
                run.blackIn = -1
            }
            if (run.left > 0) run.left-- else over += player to run
        }
        for ((player, run) in over) {
            if (run.scene) resetCab(player)
            release(player)
            for (listener in finished) {
                try {
                    listener(player)
                } catch (e: Exception) {
                    EveryTunnel.LOGGER.error("Chapter 2 Level 2: a listener of the level's end failed", e)
                }
            }
        }
    }

    /** Where the indicator and the two companions' eyes are in [frame] (the lift's anchors), or the cab's usual places if missing. */
    private fun places(frame: SceneFrame): ElevatorFall.FallPlaces {
        val usual = ElevatorFall.FallPlaces.DEFAULT
        val lead = data.level.reunion.lead
        fun at(id: String, up: Double, fallback: Local): Local =
            data.anchors.point(id)?.position?.let { ElevatorFall.local(frame, it.x, it.y + up, it.z) } ?: fallback
        return ElevatorFall.FallPlaces(at(INDICATOR_ANCHOR, 0.0, usual.indicator), at(lead.coworkerAnchor, ElevatorFall.EYE, usual.coworker), at(lead.workerBAnchor, ElevatorFall.EYE, usual.workerB))
    }

    /** The cab at the fall's [tick]: the indicator, the lamps, the sparks (see the class). */
    private fun drive(player: ServerPlayerEntity, run: Run, tick: Int) {
        val world = player.serverWorld
        val shown = ElevatorFall.indicatorAt(tick)
        if (shown != run.shown) {
            run.shown = shown
            data.anchors.point(INDICATOR_ANCHOR)?.position?.let { at ->
                val pos = BlockPos.ofFloored(at.x, at.y, at.z)
                val state = world.getBlockState(pos)
                if (state.isOf(Ch2Blocks.LIFT_INDICATOR)) world.setBlockState(pos, state.with(LiftIndicatorBlock.SHOWN, shown), Block.NOTIFY_LISTENERS)
            }
        }
        val lights = ElevatorFall.lightsAt(tick)
        if (lights != run.lights) {
            run.lights = lights
            Ch2L2Build.zoneLights(world, data.level.reunion.lead.zone, if (lights == ElevatorFall.Lights.ON) LightMode.ON else LightMode.FLICKER)
        }
        if (ElevatorFall.sparksAt(tick)) sparks(player)
    }

    /**
     * The cab as it was before the fall (the indicator on B4, the lamps steady), once the fall is over, played through or skipped: the
     * player is in Level 3 by then, but a later start of Level 2 (CONTINUE, a death, a command) finds the lift as built.
     */
    private fun resetCab(player: ServerPlayerEntity) {
        val world = player.serverWorld
        data.anchors.point(INDICATOR_ANCHOR)?.position?.let { at ->
            val pos = BlockPos.ofFloored(at.x, at.y, at.z)
            val state = world.getBlockState(pos)
            if (state.isOf(Ch2Blocks.LIFT_INDICATOR)) world.setBlockState(pos, state.with(LiftIndicatorBlock.SHOWN, ElevatorFall.label("B4")), Block.NOTIFY_LISTENERS)
        }
        Ch2L2Build.zoneLights(world, data.level.reunion.lead.zone, LightMode.ON)
    }

    /** A burst of sparks flying up just outside the gate (seen through its bars), as the cab scrapes down the shaft. */
    private fun sparks(player: ServerPlayerEntity) {
        val gate = data.anchors.point(data.level.reunion.lead.gateAnchor)?.position ?: return
        val world = player.serverWorld
        val r = world.random
        // Outside: on the far side of the gate's line from the player.
        val outX = if (Math.abs(gate.x - player.x) > Math.abs(gate.z - player.z)) Math.signum(gate.x - player.x) * SPARK_OUT else 0.0
        val outZ = if (outX == 0.0) Math.signum(gate.z - player.z) * SPARK_OUT else 0.0
        repeat(SPARKS_PER_BURST) {
            val across = (r.nextDouble() - 0.5) * 3.6
            val x = gate.x + outX + (if (outX == 0.0) across else 0.0)
            val z = gate.z + outZ + (if (outZ == 0.0) across else 0.0)
            val y = gate.y - 1.0 + r.nextDouble() * 3.5
            world.spawnParticles(player, ParticleTypes.ELECTRIC_SPARK, true, x, y, z, 0, 0.0, 1.0, 0.0, 0.5 + r.nextDouble() * 0.6)
        }
        if (r.nextInt(3) == 0) {
            world.spawnParticles(player, ParticleTypes.LAVA, true, gate.x + outX, gate.y + r.nextDouble() * 2.0, gate.z + outZ, 1, 1.2, 0.5, 1.2, 0.0)
        }
    }

    private const val SPARK_OUT = 0.4
    private const val SPARKS_PER_BURST = 4

    /** Held still where they stand (their speed taken away; they can still look). */
    private fun hold(player: ServerPlayerEntity) {
        player.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED)?.let { speed ->
            if (speed.getModifier(FREEZE_ID) == null) {
                speed.addTemporaryModifier(EntityAttributeModifier(FREEZE_ID, "Every Tunnel: the end of the level", -1.0, EntityAttributeModifier.Operation.MULTIPLY_TOTAL))
            }
        }
        player.velocity = player.velocity.multiply(0.0, 1.0, 0.0)
    }

    private fun release(player: ServerPlayerEntity) {
        running.remove(player.uuid)
        player.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED)?.removeModifier(FREEZE_ID)
    }
}
