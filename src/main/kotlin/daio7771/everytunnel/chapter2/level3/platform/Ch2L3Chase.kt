package daio7771.everytunnel.chapter2.level3.platform

import daio7771.everytunnel.chapter2.level3.core.ArchiveChase
import daio7771.everytunnel.chapter2.level3.core.Ch2L3Data
import daio7771.everytunnel.chapter2.level3.core.Ch2L3ChaseFall
import daio7771.everytunnel.chapter2.level3.core.Ch2L3ChaseRules
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.core.level.BlockBox
import daio7771.everytunnel.common.platform.DeathHooks
import daio7771.everytunnel.common.platform.TickProfiler
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.block.Block
import net.minecraft.block.Blocks
import net.minecraft.entity.EntityType
import net.minecraft.entity.FallingBlockEntity
import net.minecraft.particle.ParticleTypes
import net.minecraft.registry.Registries
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.sound.SoundCategory
import net.minecraft.util.Identifier
import net.minecraft.util.math.BlockPos
import net.minecraft.util.math.Box
import java.util.UUID
import kotlin.math.abs

/**
 * The chase (F8, `level.json` `chase`): the level's last corridor. When a player is in the chase's zone (they arrive at checkpoint 5, `cp5_chase`) the wall of void
 * starts [ArchiveChase] rules' delay later at its head start behind them and comes along the corridor towards the way out, turning every block it passes (floor, walls,
 * ceiling, the obstacles) into black ([VOID], a placeholder look until F9). A player it reaches dies ([KILL_DAMAGE]) and the death's restart (checkpoint 5) puts the corridor
 * back ([restore], from the plan) and the chase starts again. Not a creature: the world does it, and no hunter or cloud is part of it. One chase at a time: it is the
 * server's, forgotten when the server stops. It ends (the corridor stays black) when nobody is in the zone any more, which is when the way out's jump ([Ch2L3Teleports]) takes
 * them to the end room. The wall speeds up along the way (`speed` to `topSpeed` over `rampSeconds`) and the `falls` bring boxes down from the ceiling across some lanes as a
 * player nears them (F8c). The sound is a placeholder (a door's, low) until F9's. A dark fog (smoke particles) goes ahead of the face. Every other tick each player in the
 * corridor is told ([PACKET]) their lead over the face and whether a SPACE prompt is due, for the client's tremor, heartbeat, breathing and prompt (`Ch2L3ChaseFeel`);
 * they are told when it is over too. The corridor's chunks are held loaded ([setForced]) from the moment the chase begins until it ends, and for the moment a restart puts the corridor
 * back, so that the wall and the put-back never skip a block (F8c-3). The rumble (a real recording's, loud near its face) and the catch's boom are the chase's sounds. Server thread only.
 */
object Ch2L3Chase {

    private enum class Phase { IDLE, WAITING, RUNNING }

    /** What the swallowed blocks become: black, as a placeholder for the void's look (F9). */
    private val VOID = Blocks.BLACK_CONCRETE.defaultState

    /** A hit no one survives (as Level 2's falling debris at the end). */
    private const val KILL_DAMAGE = Float.MAX_VALUE

    /** The chase's state for one player ([Ch2L3Chase]): `active` (boolean), the lead over the wall's face in blocks (float), whether to show the SPACE prompt (boolean). */
    val PACKET = Identifier(EveryTunnel.MOD_ID, "ch2l3_chase")

    /** Ticks between the packets, and how far ahead of the face the fog goes (blocks). */
    private const val TELL_TICKS = 2
    private const val FOG_AHEAD = 2.5

    /** Ticks between the rumbles (each 2.8 s long, so every one overlaps the next's start). */
    private const val RUMBLE_TICKS = 40

    /** How many blocks above the floor row a fall's boxes start (they land a moment later, where a player should not be standing). */
    private const val FALL_HEIGHT = 3

    /** What falls: the plan's own box, so a fallen one looks like the ones already lying in the corridor. */
    private val FALL_BLOCK get() = Registries.BLOCK.get(Identifier("every_tunnel:cardboard_box")).defaultState

    /** The corridor as the chase sees it: from the start to the end anchor, and the blocks it may swallow. */
    private class Geometry(
        val rules: Ch2L3ChaseRules, val sx: Double, val sz: Double, val dx: Double, val dz: Double, val zone: BlockBox, val region: BlockBox,
        /** How far along the corridor each jump's anchor (`chase_jump_N`) is. */
        val jumps: List<Double>,
    )

    private var phase = Phase.IDLE
    private var ticks = 0
    private var swallowedTo = 0.0

    /** Whether the corridor's chunks are held loaded for the chase. */
    private var forced = false

    /** The indices of the `falls` already let go in this run of the chase. */
    private val fallsDone = HashSet<Int>()

    /** The players last told the chase is on, to be told when it is over for them. */
    private val told = HashSet<UUID>()

    private val data get() = Ch2L3DataLoader.data

    fun register() {
        TickProfiler.endServerTick.register(::tick)
        // Told whenever the level is (re)started for a player, a death's restart too: the chase is over and the corridor is as built.
        Ch2L3.onStart { player, _ -> reset(player.server) }
        // The forced chunks are saved with the world: let them go before it is.
        ServerLifecycleEvents.SERVER_STOPPING.register { server ->
            val geo = geometry()
            val world = Ch2L3Objects.levelWorld(server)
            if (geo != null && world != null) setForced(world, geo, false)
        }
        ServerLifecycleEvents.SERVER_STOPPED.register { phase = Phase.IDLE; ticks = 0; fallsDone.clear(); told.clear(); forced = false }
    }

    /** The corridor's geometry, built once per loaded level data (F9: it was rebuilt every tick, filtering every anchor, even with nobody in the level). */
    private var geometryFor: Ch2L3Data? = null
    private var geometryCache: Geometry? = null

    private fun geometry(): Geometry? {
        val loaded = data
        if (loaded !== geometryFor) {
            geometryCache = buildGeometry(loaded)
            geometryFor = loaded
        }
        return geometryCache
    }

    /** The chase's geometry from `level.json` and the anchors, or null if the level has no chase, or its anchors are missing or the same place. */
    private fun buildGeometry(data: Ch2L3Data): Geometry? {
        val rules = data.level.chase ?: return null
        val start = data.anchors.point(rules.startAnchor)?.position ?: return null
        val end = data.anchors.point(rules.endAnchor)?.position ?: return null
        val zone = data.anchors.zone(rules.zone)?.box ?: return null
        val (dx, dz) = ArchiveChase.direction(start.x, start.z, end.x, end.z) ?: return null
        // The zone is the corridor's air; its shell (the walls, the floor, the ceiling) is one block further across the corridor and above and below.
        val ex = if (abs(dx) < 0.5) 1 else 0
        val ez = if (abs(dz) < 0.5) 1 else 0
        val region = BlockBox(zone.minX - ex, zone.minY - 1, zone.minZ - ez, zone.maxX + ex, zone.maxY + 1, zone.maxZ + ez)
        val jumps = data.anchors.points.filter { it.id.startsWith("chase_jump_") }
            .map { ArchiveChase.along(start.x, start.z, dx, dz, it.position.x, it.position.z) }
        return Geometry(rules, start.x, start.z, dx, dz, zone, region, jumps)
    }

    /** The chase is over and the corridor is as built (where its chunks are loaded). */
    private fun reset(server: MinecraftServer) {
        phase = Phase.IDLE
        ticks = 0
        fallsDone.clear()
        val geo = geometry() ?: return
        Ch2L3Objects.levelWorld(server)?.let { world ->
            // Every chunk of the corridor is loaded for the moment it takes to put it back, even the far end of a long one nobody is near.
            setForced(world, geo, true)
            restore(world, geo)
            setForced(world, geo, false)
        }
        release(server, emptySet())
    }

    // --- the clock -------------------------------------------------------------------------------

    private fun tick(server: MinecraftServer) {
        val geo = geometry() ?: return
        val world = Ch2L3Objects.levelWorld(server) ?: return
        val players = server.playerManager.playerList.filter {
            Ch2L3Objects.canAct(it) && it.serverWorld === world && geo.region.contains(it.x, it.y, it.z)
        }
        when (phase) {
            Phase.IDLE -> if (players.any { geo.zone.contains(it.x, it.y, it.z) }) begin(world, geo)
            Phase.WAITING -> if (players.isEmpty()) { phase = Phase.IDLE; setForced(world, geo, false) } else if (--ticks <= 0) run(geo)
            Phase.RUNNING -> if (players.isEmpty()) end(world, geo) else advance(world, geo, players)
        }
        if (told.isNotEmpty()) release(server, if (phase == Phase.RUNNING) players.mapTo(HashSet()) { it.uuid } else emptySet())
    }

    /** Somebody is at the start: the corridor is made whole, and the wall waits its delay. */
    private fun begin(world: ServerWorld, geo: Geometry) {
        setForced(world, geo, true)
        restore(world, geo)
        fallsDone.clear()
        phase = Phase.WAITING
        ticks = ArchiveChase.delayTicks(geo.rules)
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: the chase begins (the wall starts in {} ticks)", ticks)
    }

    private fun run(geo: Geometry) {
        phase = Phase.RUNNING
        ticks = 0
        swallowedTo = ArchiveChase.front(geo.rules, 0)
    }

    private fun end(world: ServerWorld, geo: Geometry) {
        setForced(world, geo, false)
        phase = Phase.IDLE
        ticks = 0
        fallsDone.clear()
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: the chase is over (nobody is in the corridor)")
    }

    private fun advance(world: ServerWorld, geo: Geometry, players: List<ServerPlayerEntity>) {
        ticks++
        val rules = geo.rules
        val front = ArchiveChase.front(rules, ticks)
        if (front - swallowedTo >= 1.0) {
            swallow(world, geo, swallowedTo, front)
            swallowedTo = front
        }
        face(world, geo, front)
        for (player in players) {
            if (!player.isAlive || player.isSpectator || DeathHooks.isDying(player)) continue
            val along = ArchiveChase.along(geo.sx, geo.sz, geo.dx, geo.dz, player.x, player.z)
            if (ticks % TELL_TICKS == 0) tell(player, true, ArchiveChase.lead(front, along), ArchiveChase.jumpPrompt(along, geo.jumps))
            for (i in ArchiveChase.fallsDue(rules, along, fallsDone)) {
                fallsDone += i
                dropFall(world, geo, rules.falls[i])
            }
            if (ArchiveChase.caught(rules, front, along)) {
                EveryTunnel.LOGGER.info("Chapter 2 Level 3: the void catches {}", player.gameProfile.name)
                world.playSound(null, player.x, player.y, player.z, Ch2Sounds.CH2L3_CHASE_CAUGHT, SoundCategory.AMBIENT, 2.0f, 1.0f)
                player.damage(world.damageSources.fallingBlock(null), KILL_DAMAGE)
            }
        }
    }

    // --- what the player feels (the client's effects, `Ch2L3ChaseFeel`) -----------------------------

    /** Tells [player] the chase's state: [active], their [lead] over the wall's face and whether the SPACE [jump] prompt is due. Nothing if their game lacks the receiver. */
    private fun tell(player: ServerPlayerEntity, active: Boolean, lead: Double = 0.0, jump: Boolean = false) {
        if (active) told += player.uuid else told -= player.uuid
        if (!ServerPlayNetworking.canSend(player, PACKET)) return
        val buf = PacketByteBufs.create()
        buf.writeBoolean(active)
        buf.writeFloat(lead.toFloat())
        buf.writeBoolean(jump)
        ServerPlayNetworking.send(player, PACKET, buf)
    }

    /** Tells everyone told that the chase is on, except those still [live] in it, that it is over for them. */
    private fun release(server: MinecraftServer, live: Set<UUID>) {
        for (id in told.filter { it !in live }) {
            val player = server.playerManager.getPlayer(id)
            if (player != null) tell(player, false) else told -= id
        }
    }

    // --- the world -------------------------------------------------------------------------------

    /** The particles and the (placeholder) rumble at the wall's face, and a dark fog (smoke across the corridor) going [FOG_AHEAD] blocks ahead of it. */
    private fun face(world: ServerWorld, geo: Geometry, front: Double) {
        val cx = geo.sx + geo.dx * front
        val cz = geo.sz + geo.dz * front
        val cy = geo.zone.minY + 2.0
        val spreadX = if (abs(geo.dx) > 0.5) 0.3 else (geo.zone.maxX - geo.zone.minX + 1) / 2.0
        val spreadZ = if (abs(geo.dz) > 0.5) 0.3 else (geo.zone.maxZ - geo.zone.minZ + 1) / 2.0
        if (ticks % 2 == 0) {
            world.spawnParticles(ParticleTypes.SQUID_INK, cx, cy, cz, 8, spreadX, 1.8, spreadZ, 0.02)
            world.spawnParticles(ParticleTypes.LARGE_SMOKE, cx + geo.dx * FOG_AHEAD, cy, cz + geo.dz * FOG_AHEAD, 6, spreadX, 1.4, spreadZ, 0.005)
        }
        if (ticks % RUMBLE_TICKS == 1) world.playSound(null, cx, cy, cz, Ch2Sounds.CH2L3_CHASE_RUMBLE, SoundCategory.AMBIENT, 3.0f, 1.0f)
    }

    /**
     * A fall: a box over each of its lanes, [FALL_HEIGHT] blocks above the floor, let go to come down across the corridor. Each lands as a block (the plan's box: something to
     * jump or go round, put back with the rest of the corridor by [restore]); it hurts nobody on the way. Lanes that are not inside the zone are left out.
     */
    private fun dropFall(world: ServerWorld, geo: Geometry, fall: Ch2L3ChaseFall) {
        val alongX = abs(geo.dx) > 0.5
        val y = geo.zone.minY + FALL_HEIGHT
        val cell = Math.floor(if (alongX) geo.sx + geo.dx * fall.along else geo.sz + geo.dz * fall.along).toInt()
        var dropped = 0
        for (lane in fall.lanes) {
            val pos = if (alongX) BlockPos(cell, y, geo.zone.minZ + lane) else BlockPos(geo.zone.minX + lane, y, cell)
            if (!geo.zone.contains(pos.x + 0.5, pos.y + 0.5, pos.z + 0.5) || !world.isChunkLoaded(pos) || !world.getBlockState(pos).isAir) continue
            val state = FALL_BLOCK
            world.setBlockState(pos, state, Block.NOTIFY_LISTENERS)
            val piece = FallingBlockEntity.spawnFromBlock(world, pos, state)
            piece.dropItem = false
            piece.setHurtEntities(0f, 0)
            dropped++
        }
        EveryTunnel.LOGGER.info("Chapter 2 Level 3: a fall of {} boxes at {} blocks along the corridor", dropped, fall.along)
    }

    /** Turns every block of the region whose centre is passed by a wall going from [last] to [front] into [VOID]. */
    private fun swallow(world: ServerWorld, geo: Geometry, last: Double, front: Double) {
        val r = geo.region
        for (y in r.minY..r.maxY) for (z in r.minZ..r.maxZ) for (x in r.minX..r.maxX) {
            val along = ArchiveChase.along(geo.sx, geo.sz, geo.dx, geo.dz, x + 0.5, z + 0.5)
            if (!ArchiveChase.newlySwallowed(along, last, front)) continue
            val pos = BlockPos(x, y, z)
            if (world.isChunkLoaded(pos) && world.getBlockState(pos) != VOID) world.setBlockState(pos, VOID, Block.NOTIFY_LISTENERS)
        }
    }

    /**
     * Holds the chunks the corridor's region covers loaded ([on]) or lets them go. Loading is at once (the chunks are read or generated now), so what is done to the corridor
     * next never meets an unloaded one. Idempotent, and letting go is always done in full (a crash may have left chunks forced and saved).
     */
    private fun setForced(world: ServerWorld, geo: Geometry, on: Boolean) {
        val r = geo.region
        for (cx in (r.minX shr 4)..(r.maxX shr 4)) for (cz in (r.minZ shr 4)..(r.maxZ shr 4)) {
            world.setChunkForced(cx, cz, on)
            if (on) world.getChunk(cx, cz)
        }
        forced = on
    }

    /** Every block of the region as the plan has it (air where it has none), where its chunk is loaded. Idempotent. */
    private fun restore(world: ServerWorld, geo: Geometry) {
        val r = geo.region
        // Boxes still coming down from a fall are gone too, so nothing lands in the put-back corridor.
        for (e in world.getEntitiesByType(EntityType.FALLING_BLOCK, Box(r.minX.toDouble(), r.minY.toDouble(), r.minZ.toDouble(), r.maxX + 1.0, r.maxY + 1.0, r.maxZ + 1.0)) { true }) e.discard()
        var changed = 0
        for (y in r.minY..r.maxY) for (z in r.minZ..r.maxZ) for (x in r.minX..r.maxX) {
            val pos = BlockPos(x, y, z)
            if (!world.isChunkLoaded(pos)) continue
            val want = Ch2L3Build.planState(pos) ?: Blocks.AIR.defaultState
            if (world.getBlockState(pos) != want) {
                world.setBlockState(pos, want, Block.NOTIFY_LISTENERS)
                changed++
            }
        }
        if (changed > 0) EveryTunnel.LOGGER.info("Chapter 2 Level 3: the chase's corridor is put back ({} blocks)", changed)
    }

    // --- the developer commands ([Ch2L3Commands]) ------------------------------------------------

    /** One line: where the chase is. */
    fun describe(): String {
        val geo = geometry() ?: return "no chase in the level"
        return when (phase) {
            Phase.IDLE -> "idle (the wall starts when a player is in ${geo.rules.zone})"
            Phase.WAITING -> "waiting: the wall starts in $ticks ticks"
            Phase.RUNNING -> "running: the wall's face is %.1f blocks along the corridor, %d ticks in".format(ArchiveChase.front(geo.rules, ticks), ticks)
        }
    }
}
