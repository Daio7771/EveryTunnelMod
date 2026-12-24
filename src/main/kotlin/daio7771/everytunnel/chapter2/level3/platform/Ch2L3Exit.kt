package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.level3.core.ArchiveExit
import daio7771.everytunnel.chapter2.level3.core.Ch2L3ExitRules
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.core.level.BlockBox
import daio7771.everytunnel.common.platform.TickProfiler
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.minecraft.block.Blocks
import net.minecraft.particle.BlockStateParticleEffect
import net.minecraft.particle.ParticleTypes
import net.minecraft.server.MinecraftServer
import net.minecraft.server.world.ServerWorld
import net.minecraft.sound.SoundCategory
import net.minecraft.sound.SoundEvent
import kotlin.math.abs
import kotlin.math.hypot

/**
 * The Ventilation's way out (F9a, `level.json` `exit`): the duct ends in a metal EXIT door that never opens; the floor of its last seven blocks is a plan gate
 * (`exit_floor`) over a white pit. When a player nears the door ([ArchiveExit]) the floor cracks (dust, a crack sound), then falls away ([Ch2L3Build.setGate] "open":
 * the floor blocks become air) with a rumble, and whoever is over it drops into the pit, where the hop `tp_escape` ([Ch2L3Teleports], a wide radius) turns the screen
 * white and takes them to the White Room. Once nobody is near the door for a few seconds the floor is whole again, which is also how a floor left open by a world
 * that was closed mid-fall is mended (checked once a while, and only where its chunks are loaded). The level's (re)start puts it right at once. A crack that has begun
 * always ends in the fall, whoever walks away. As the floor cracks the white climbs the duct's walls: patches of their foot (the plan's gates `exit_peel_<n>`,
 * [ArchiveExit.peeled]) turn white one after another, the nearest to the door first, and are stone again with the floor. The sounds and the dust are placeholders until F9's.
 * Server thread only.
 */
object Ch2L3Exit {

    /** A player this far above or below the door's floor still counts as being at the door (blocks). */
    private const val HEIGHT_REACH = 3.0

    /** Ticks between two checks that a floor nobody is near is whole. */
    private const val MEND_TICKS = 40

    private var state = ArchiveExit.State()
    private var ticks = 0

    private val data get() = Ch2L3DataLoader.data

    fun register() {
        TickProfiler.endServerTick.register(::tick)
        // Told whenever the level is (re)started for a player, a death's restart too: the floor is whole and the clock starts over.
        Ch2L3.onStart { player, _ -> reset(player.server) }
        ServerLifecycleEvents.SERVER_STOPPED.register { state = ArchiveExit.State() }
    }

    private fun reset(server: MinecraftServer) {
        state = ArchiveExit.State()
        val rules = data.level.exit ?: return
        Ch2L3Objects.levelWorld(server)?.let { mend(it, rules) }
    }

    private fun tick(server: MinecraftServer) {
        val rules = data.level.exit ?: return
        val door = data.anchors.point(rules.doorAnchor)?.position ?: return
        val pit = data.anchors.zone(rules.pitZone)?.box ?: return
        val world = Ch2L3Objects.levelWorld(server) ?: return
        val players = server.playerManager.playerList.filter { Ch2L3Objects.canAct(it) && it.serverWorld === world }
        val nearest = players.filter { abs(it.y - door.y) <= HEIGHT_REACH }.minOfOrNull { hypot(it.x - door.x, it.z - door.z) }
        val inPit = players.any { pit.contains(it.x, it.y, it.z) }
        val step = ArchiveExit.step(rules, state, nearest, inPit)
        state = step.state
        when (step.event) {
            ArchiveExit.Event.CRACK -> {
                EveryTunnel.LOGGER.info("Chapter 2 Level 3: the Ventilation's floor begins to crack")
                play(world, pit, Ch2Sounds.CH2L3_FLOOR_CRACK)
            }
            ArchiveExit.Event.COLLAPSE -> {
                collapse(world, rules, pit)
                peel(world, ArchiveExit.PEEL_PATCHES)
            }
            ArchiveExit.Event.RESEAL -> mend(world, rules)
            ArchiveExit.Event.NONE -> Unit
        }
        if (state.phase == ArchiveExit.Phase.CRACKING) {
            val progress = ArchiveExit.crackProgress(rules, state)
            crumble(world, pit, progress)
            peel(world, ArchiveExit.peeled(progress))
        } else if (state.phase == ArchiveExit.Phase.SHUT && ++ticks % MEND_TICKS == 0) {
            mend(world, rules)
        }
    }

    /** The floor falls away: air, a rumble and a burst of dust and rubble. */
    private fun collapse(world: ServerWorld, rules: Ch2L3ExitRules, pit: BlockBox) {
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: the Ventilation's floor falls away")
        if (!Ch2L3Build.setGate(world, rules.floorGate, "open")) {
            EveryTunnel.LOGGER.warn("Chapter 2 Level 3: the plan has no gate {}: the Ventilation's floor cannot fall", rules.floorGate)
        }
        play(world, pit, Ch2Sounds.CH2L3_FLOOR_COLLAPSE)
        val (x, y, z) = centre(pit)
        world.spawnParticles(BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.POLISHED_ANDESITE.defaultState), x, y, z, 90, halfWidth(pit, true), 0.1, halfWidth(pit, false), 0.15)
        world.spawnParticles(ParticleTypes.POOF, x, y + 0.2, z, 40, halfWidth(pit, true), 0.1, halfWidth(pit, false), 0.05)
    }

    /** The floor is whole again, where its chunks are loaded (so that nothing is loaded for it). */
    private fun mend(world: ServerWorld, rules: Ch2L3ExitRules) {
        if (Ch2L3Build.gateLoaded(world, rules.floorGate)) Ch2L3Build.setGate(world, rules.floorGate, "shut")
        peel(world, 0)
    }

    /** The first [count] patches of the duct's walls are white and the rest the wall's own stone, where their chunks are loaded. */
    private fun peel(world: ServerWorld, count: Int) {
        for (n in 1..ArchiveExit.PEEL_PATCHES) {
            val gate = ArchiveExit.peelGate(n)
            if (Ch2L3Build.gateLoaded(world, gate)) Ch2L3Build.setGate(world, gate, if (n <= count) "open" else "shut")
        }
    }

    /** Dust and chips rise off the floor, more as the fall nears. */
    private fun crumble(world: ServerWorld, pit: BlockBox, progress: Double) {
        val (x, y, z) = centre(pit)
        val count = 2 + (progress * 8).toInt()
        world.spawnParticles(BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.POLISHED_ANDESITE.defaultState), x, y + 0.1, z, count, halfWidth(pit, true), 0.05, halfWidth(pit, false), 0.02)
    }

    private fun play(world: ServerWorld, pit: BlockBox, sound: SoundEvent) {
        val (x, y, z) = centre(pit)
        world.playSound(null, x, y, z, sound, SoundCategory.BLOCKS, 1f, 1f)
    }

    /** The middle of the floor over the pit (its surface), in world coordinates. */
    private fun centre(pit: BlockBox): Triple<Double, Double, Double> =
        Triple((pit.minX + pit.maxX + 1) / 2.0, pit.maxY + 1.0, (pit.minZ + pit.maxZ + 1) / 2.0)

    /** Half the floor's length along x ([alongX]) or z. */
    private fun halfWidth(pit: BlockBox, alongX: Boolean): Double = if (alongX) (pit.maxX + 1 - pit.minX) / 2.0 else (pit.maxZ + 1 - pit.minZ) / 2.0
}
