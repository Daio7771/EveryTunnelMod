package daio7771.everytunnel.chapter2.level4.platform

import daio7771.everytunnel.chapter2.level4.core.Ch2L4Bodies
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Crane
import daio7771.everytunnel.chapter2.level4.core.Ch2L4DirectorBrain
import daio7771.everytunnel.chapter2.level4.core.Ch2L4DirectorRules
import daio7771.everytunnel.chapter2.level4.core.Ch2L4MeetingScript
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Props
import daio7771.everytunnel.chapter2.level4.core.Ch2L4State
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Tasks
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Walk
import daio7771.everytunnel.chapter2.platform.Ch2Entities
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.core.level.Position
import daio7771.everytunnel.common.platform.LightMode
import daio7771.everytunnel.common.platform.TickProfiler
import daio7771.everytunnel.common.systems.NoiseEvent
import daio7771.everytunnel.common.systems.NoiseSource
import daio7771.everytunnel.common.systems.NoiseSystem
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.block.Block
import net.minecraft.block.Blocks
import net.minecraft.registry.Registries
import net.minecraft.particle.ParticleTypes
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.sound.SoundCategory
import net.minecraft.text.Text
import net.minecraft.util.Identifier
import net.minecraft.util.math.BlockPos
import java.util.UUID
import kotlin.math.abs
import kotlin.math.floor

/**
 * The Director's fight on the Loading Dock (the plan's Phase 4), the scene around [DockDirectorEntity] (who senses, walks and cuts by himself):
 *
 * 0. **The run** ([Ch2L4State.DIRECTOR], set by the last box of the manager's task list, [Ch2L4Meeting]): the level takes the checkpoint `before_director` (the tasks done, at the
 *    manager's desk), the skippable scene of the office plays ([Ch2L4MeetingScript]: he comes in and stops beside the desk, they talk, the bang; after a death, no scene) and he hunts the
 *    player to the control cabin ([runBegins]);
 *    in the cabin's box the player is safe ([reachedCabin]: the counter [Ch2L4Tasks.RUN_SAFE] and the checkpoint `cabin`).
 * 1. **The fight** (the player in the cabin): he has lost them and goes his rounds on the dock, as below. A restart at the cabin (`cabin` checkpoint, [Ch2L4Tasks.RUN_SAFE] set) plays
 *    the entrance instead: the lamps of the dock flicker, his chainsaw starts off-screen ([Ch2Sounds.CH2L4_SAW_START]) and, a few seconds later, he comes in through the
 *    big door's far side ([Ch2L4Props.DIRECTOR_DOOR]) and walks to the crane's hook ([Ch2L4Props.HOOK]). A simple entrance: the skippable cinematic is Phase 9.
 * 2. **The lure**: he is blind and hunts by noise. The crane's horn button ([horn]) makes a loud noise at the hook: he goes there and looks round.
 *    The crane's panel ([drop]), once the shipment is done, lets the container go: the chain rattles for [Ch2L4DirectorRules.dropWarningSeconds], then it falls
 *    ([Ch2L4Crane]) onto the square round the hook. If he is on it ([DockDirectorEntity.canBeStruck]) his mask cracks and he is stunned; the third knocks
 *    him down for good ([Ch2L4Tasks.DIRECTOR_DOWN]), which opens the bunker's access ([Ch2L4Tasks.BUNKER_OPEN]; [Ch2L4Dock.syncProps] opens the gate). Whoever stands
 *    under the container when it lands is crushed. The panel can be asked again after [Ch2L4DirectorRules.dropCooldownSeconds], without limit: the fight cannot lock.
 *    He is not dead: [Ch2L4Rematch] takes over from there.
 * 3. **Dying** brings the player back to the checkpoint (`before_director`: the entrance again, or `director_down`: he lies there, nothing more to fight).
 *
 * The container is real blocks moved down every tick over the hook's square ([Ch2L4Crane.RELEASE_HEIGHT]); [sweep] removes any left behind (a stop in mid-fall,
 * a restart). Hits are the level's counter [Ch2L4Tasks.DIRECTOR_HITS], so a death and a CONTINUE put them back. Server thread only.
 */
object Ch2L4Director {

    private val data get() = Ch2L4DataLoader.data
    private val rules: Ch2L4DirectorRules get() = data.level.director

    /** The block the container is made of while it falls. */
    private val CONTAINER_BLOCK: Block get() = Registries.BLOCK.get(Identifier(EveryTunnel.MOD_ID, "container_rust"))

    /** Ticks the landed container stays before the crane lifts it away again. */
    private const val LANDED_HOLD = 40

    /** The entrance's beats, in seconds after its start: the lamps flicker and the saw starts at 0, three knocks on the door, the door bursts, his line. */
    private const val ENTRANCE_KNOCK_SECONDS = 1.2
    private const val ENTRANCE_BURST_SECONDS = 3.4
    private const val ENTRANCE_LINE_SECONDS = 3.8

    /** Once the player has seen the entrance, the next ones (after a death) are this long and plain: the saw and he. */
    private const val SHORT_ENTRANCE_SECONDS = 1.5

    /** How often (ticks) the watchdog looks for him. */
    private const val WATCH_EVERY = 20

    private class Later(val at: Long, val run: () -> Unit)

    private enum class Phase { WARNING, FALLING, LANDED }

    private class Drop(val player: UUID, val start: Long, var phase: Phase = Phase.WARNING, var phaseStart: Long = start)

    private val later = ArrayList<Later>()
    private var drop: Drop? = null
    private var director: UUID? = null
    private var fighter: UUID? = null
    private var lastHorn = Long.MIN_VALUE / 2
    private var lastDrop = Long.MIN_VALUE / 2

    /** The players who have seen the full entrance this session: after a death they get the short one. */
    private val seenEntrance = HashSet<UUID>()

    /** The players who have seen the office's scene this session: after a death the run begins at once. */
    private val seenMeeting = HashSet<UUID>()

    /** The players who are running to the cabin, and the tick each began. */
    private val runs = HashMap<UUID, Long>()

    /** How often (ticks) a running player is looked for in the cabin. */
    private const val RUN_CHECK_EVERY = 4

    fun register() {
        Ch2L4.onStart { player, state -> startedFor(player, state) }
        Ch2L4.onStateChange { player, _, to -> if (to == Ch2L4State.DIRECTOR) begin(player) }
        TickProfiler.endServerTick.register(::tick)
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ -> if (fighter == handler.player.uuid) reset(handler.player.server) }
        ServerLifecycleEvents.SERVER_STOPPING.register { server -> Ch2L4.levelWorld(server)?.let { sweep(it) } }
        ServerLifecycleEvents.SERVER_STOPPED.register { clear(); seenEntrance.clear(); seenMeeting.clear() }
    }

    // --- where the things are ----------------------------------------------------------------------

    private fun cell(id: String): BlockPos? = data.anchors.point(id)?.position?.let { BlockPos.ofFloored(it.x, it.y, it.z) }

    private fun counters(player: ServerPlayerEntity) = Ch2Progress.ch2L4Counters(player)

    private fun counter(player: ServerPlayerEntity, key: String) = counters(player)[key] ?: 0

    private fun now(player: ServerPlayerEntity): Long = player.server.ticks.toLong()

    /** The fight is on for [player]: the shipment is ready, he is not down yet. */
    private fun fighting(player: ServerPlayerEntity): Boolean =
        Ch2L4.active(player) && Ch2L4.state(player) == Ch2L4State.DIRECTOR && counter(player, Ch2L4Tasks.DIRECTOR_DOWN) == 0

    // --- the entrance --------------------------------------------------------------------------------

    /** The manager's task list is done: the checkpoint, then the scene of the office and the run. */
    private fun begin(player: ServerPlayerEntity) {
        val world = player.serverWorld
        // The door between the docks stays open from now on: he comes through it and the player may need to cross it.
        Ch2Progress.setCh2L4Counter(player, Ch2L4Tasks.DOCK_DOOR, 1)
        Ch2L4Dock.syncProps(player, world)
        Ch2L4.takeCheckpoint(player, "before_director")
        startedFor(player, Ch2L4State.DIRECTOR)
    }

    /** The level has started for [player] at [state] (arriving, a death, CONTINUE): the director as the counters say. */
    private fun startedFor(player: ServerPlayerEntity, state: Ch2L4State) {
        val server = player.server
        reset(server)
        val world = Ch2L4.levelWorld(server) ?: return
        sweep(world)
        if (!Ch2L4.active(player)) return
        when {
            state == Ch2L4State.DIRECTOR && counter(player, Ch2L4Tasks.DIRECTOR_DOWN) == 0 ->
                if (counter(player, Ch2L4Tasks.RUN_SAFE) == 0) meeting(player, world) else entrance(player, world)
            counter(player, Ch2L4Tasks.DIRECTOR_DOWN) != 0 -> Ch2L4Rematch.startedFor(player, world)
        }
    }

    // --- the office and the run -------------------------------------------------------------------------

    /** The player is at the manager's desk with the list done (or back there after a death): the scene the first time, then the run. */
    private fun meeting(player: ServerPlayerEntity, world: ServerWorld) {
        fighter = player.uuid
        val uuid = player.uuid
        val start = now(player)
        val first = seenMeeting.add(uuid)
        if (!first || !Ch2L4Meeting.play(player)) {
            // After a death (or if the scene cannot play): he is beside the desk and the run begins at once.
            spawnInOffice(world)
            runBegins(player.server, player)
            return
        }
        // He waits out of sight in the logistics office, then walks in through the door between the offices and up to the desk, facing the player at the end.
        val path = Ch2L4Meeting.walkPath()
        if (path != null) spawnDirector(world, path.first(), Ch2L4Walk.yawOf(path[1].x - path[0].x, path[1].z - path[0].z))
        schedule(start + Ch2L4MeetingScript.WALK_START) { server ->
            val w = Ch2L4.levelWorld(server) ?: return@schedule
            val way = Ch2L4Meeting.walkPath() ?: return@schedule
            val boss = entity(server) ?: return@schedule
            boss.walkIn(way, Ch2L4MeetingScript.WALK_TICKS, Ch2L4Meeting.directorYaw(), Ch2L4MeetingScript.FACE_TICKS)
            w.playSound(null, BlockPos.ofFloored(way.first().x, way.first().y + 1.0, way.first().z), Ch2Sounds.CH2L4_SAW_START, SoundCategory.HOSTILE, 3f, 1f)
        }
        // Each of his lines in his own voice, talking with his hands while it lasts.
        for ((i, line) in Ch2L4MeetingScript.LINES.withIndex()) {
            val voice = Ch2Sounds.CH2L4_MEETING[line.n] ?: continue
            schedule(start + Ch2L4MeetingScript.LINE_STARTS[i]) { server ->
                val boss = entity(server) ?: return@schedule
                boss.anim = DockDirectorEntity.Anim.TALK
                Ch2L4.levelWorld(server)?.playSound(null, boss.x, boss.y + 1.6, boss.z, voice, SoundCategory.VOICE, 2f, 1f)
            }
            schedule(start + Ch2L4MeetingScript.lineEnd(i)) { server -> entity(server)?.anim = DockDirectorEntity.Anim.IDLE }
        }
        schedule(start + Ch2L4MeetingScript.BANG_TICK) { server ->
            val at = Ch2L4Meeting.directorAt() ?: return@schedule
            Ch2L4.levelWorld(server)?.playSound(null, BlockPos.ofFloored(at.x, at.y + 1.0, at.z), Ch2Sounds.CH2L4_DOOR_BURST, SoundCategory.HOSTILE, 3f, 1f)
        }
        // The scene's own end (the skip is the scene's, which calls [runBegins] itself).
        schedule(start + Ch2L4MeetingScript.TOTAL + 1) { server -> server.playerManager.getPlayer(uuid)?.let { runBegins(server, it) } }
        EveryTunnel.LOGGER.info("Chapter 2 Level 4: the director meets {} in the manager's office", player.gameProfile.name)
    }

    /** He stands beside the manager's desk, facing the player (if he is not there already). */
    private fun spawnInOffice(world: ServerWorld) {
        val at = Ch2L4Meeting.directorAt() ?: return
        spawnDirector(world, at, Ch2L4Meeting.directorYaw())
    }

    /** He stands at [at] facing [yaw] (body and head both), if he is not in the world already. */
    fun spawnDirector(world: ServerWorld, at: Position, yaw: Float) {
        if (entity(world.server) != null) return
        val entity = Ch2Entities.DOCK_DIRECTOR.create(world) ?: return
        entity.refreshPositionAndAngles(at.x, at.y, at.z, yaw, 0f)
        entity.faceTowards(yaw)
        world.spawnEntity(entity)
        director = entity.uuid
    }

    /**
     * The scene is over (watched or skipped), or there is none: he hunts the player from where he stands and the run begins. It is the player's to get to the cabin, faster than
     * he runs; once in the cabin ([reachedCabin]) he cannot sense them. Safe to call twice.
     */
    fun runBegins(server: MinecraftServer, player: ServerPlayerEntity) {
        val uuid = player.uuid
        if (uuid in runs || !Ch2L4.active(player) || counter(player, Ch2L4Tasks.RUN_SAFE) != 0 || !fighting(player)) return
        val world = Ch2L4.levelWorld(server) ?: return
        later.clear()
        spawnInOffice(world)
        val boss = entity(server) ?: return
        // A skipped scene ends with him where the watched one would: at the desk, facing the player.
        Ch2L4Meeting.directorAt()?.let { boss.placeAt(it, Ch2L4Meeting.directorYaw()) }
        val hook = cell(Ch2L4Props.HOOK) ?: return
        val patrol = (1..Ch2L4Props.PATROL_COUNT).mapNotNull { cell(Ch2L4Props.patrol(it)) }.map { Position(it.x + 0.5, it.y.toDouble(), it.z + 0.5) }
        boss.hunt(rules, Position(player.x, player.y, player.z), Position(hook.x + 0.5, hook.y.toDouble(), hook.z + 0.5), patrol)
        runs[uuid] = now(player)
        player.sendMessage(Text.translatable("every_tunnel.ch2.l4.director.run"), true)
        EveryTunnel.LOGGER.info("Chapter 2 Level 4: {} runs to the control cabin", player.gameProfile.name)
    }

    /** [player] is running to the cabin. */
    fun running(player: ServerPlayerEntity): Boolean = player.uuid in runs

    /** Every few ticks: whoever is running and has got into the cabin's box is safe. */
    private fun checkRuns(server: MinecraftServer) {
        for (id in runs.keys.toList()) {
            val player = server.playerManager.getPlayer(id)
            if (player == null || !player.isAlive || !Ch2L4.active(player)) {
                runs.remove(id)
                continue
            }
            if (rules.isSafe(Position(player.x, player.y, player.z))) reachedCabin(player)
        }
    }

    /** In the cabin: the run is over, the level saves it (`cabin`) and the fight can begin from the panel. */
    private fun reachedCabin(player: ServerPlayerEntity) {
        runs.remove(player.uuid)
        Ch2Progress.setCh2L4Counter(player, Ch2L4Tasks.RUN_SAFE, 1)
        Ch2L4.takeCheckpoint(player, "cabin")
        player.sendMessage(Text.translatable("every_tunnel.ch2.l4.director.cabin"), true)
        EveryTunnel.LOGGER.info("Chapter 2 Level 4: {} reaches the control cabin", player.gameProfile.name)
    }

    private fun entrance(player: ServerPlayerEntity, world: ServerWorld) {
        fighter = player.uuid
        val start = now(player)
        val r = rules
        for (zone in DOCK_ZONES) Ch2L4Build.zoneLights(world, zone, LightMode.FLICKER)
        val door = cell(Ch2L4Props.DIRECTOR_DOOR)
        val uuid = player.uuid
        val full = seenEntrance.add(uuid)
        door?.let { world.playSound(null, it, Ch2Sounds.CH2L4_SAW_START, SoundCategory.HOSTILE, 3f, 1f) }
        if (full) {
            // Three knocks, the door bursting, then his line; he walks in as the lamps come back.
            door?.let { at ->
                schedule(start + (ENTRANCE_KNOCK_SECONDS * 20).toLong()) { server ->
                    Ch2L4.levelWorld(server)?.playSound(null, at, Ch2Sounds.CH2L4_DOOR_KNOCK, SoundCategory.HOSTILE, 3f, 1f)
                }
                schedule(start + (ENTRANCE_BURST_SECONDS * 20).toLong()) { server ->
                    val w = Ch2L4.levelWorld(server) ?: return@schedule
                    w.playSound(null, at, Ch2Sounds.CH2L4_DOOR_BURST, SoundCategory.HOSTILE, 3f, 1f)
                    w.spawnParticles(ParticleTypes.POOF, at.x - 4.5, at.y + 1.5, at.z + 0.5, 40, 0.4, 1.2, 1.5, 0.05)
                    w.spawnParticles(ParticleTypes.CRIT, at.x - 4.5, at.y + 1.5, at.z + 0.5, 25, 0.3, 1.0, 1.2, 0.3)
                }
            }
            schedule(start + (ENTRANCE_LINE_SECONDS * 20).toLong()) { server -> server.playerManager.getPlayer(uuid)?.let { subtitle(it, "enter") } }
        }
        val entranceTicks = (if (full) r.entranceSeconds else minOf(r.entranceSeconds, SHORT_ENTRANCE_SECONDS)) * 20
        schedule(start + entranceTicks.toLong()) { server ->
            val p = server.playerManager.getPlayer(uuid)
            val w = Ch2L4.levelWorld(server)
            if (p != null && w != null && fighting(p)) {
                for (zone in DOCK_ZONES) Ch2L4Dock.relight(w, p, zone)
                spawn(p, w, hits = counter(p, Ch2L4Tasks.DIRECTOR_HITS))
            }
        }
        EveryTunnel.LOGGER.info("Chapter 2 Level 4: the director comes for {}", player.gameProfile.name)
    }

    /** Puts him in at the door and sets him walking to the hook. */
    private fun spawn(player: ServerPlayerEntity, world: ServerWorld, hits: Int) {
        val door = data.anchors.point(Ch2L4Props.DIRECTOR_DOOR) ?: return
        val hook = cell(Ch2L4Props.HOOK) ?: return
        val entity = Ch2Entities.DOCK_DIRECTOR.create(world) ?: return
        entity.refreshPositionAndAngles(door.position.x, door.position.y, door.position.z, door.yaw, 0f)
        world.spawnEntity(entity)
        director = entity.uuid
        val patrol = (1..Ch2L4Props.PATROL_COUNT).mapNotNull { cell(Ch2L4Props.patrol(it)) }.map { Position(it.x + 0.5, it.y.toDouble(), it.z + 0.5) }
        entity.begin(rules, Position(hook.x + 0.5, hook.y.toDouble(), hook.z + 0.5), hits, patrol)
    }

    /** He lies at the hook, down for good (a restart after he fell). */
    fun placeDown(player: ServerPlayerEntity, world: ServerWorld) {
        val hook = cell(Ch2L4Props.HOOK) ?: return
        val entity = Ch2Entities.DOCK_DIRECTOR.create(world) ?: return
        val centre = Position(hook.x + 0.5, hook.y.toDouble(), hook.z + 0.5)
        val place = fallPlace(world, centre, 90f)
        entity.refreshPositionAndAngles(place.at.x, place.at.y, place.at.z, place.yaw, 0f)
        entity.faceTowards(place.yaw)
        world.spawnEntity(entity)
        director = entity.uuid
        entity.begin(rules, centre, Ch2L4DirectorRules.HITS_TO_FALL)
        entity.lieStill()
    }

    /** Where and which way he can fall on his back from [at] without going through anything; the container over him does not count, it is lifted off him. */
    private fun fallPlace(world: ServerWorld, at: Position, yaw: Float): Ch2L4Bodies.Place =
        Ch2L4Bodies.find(at, yaw, Ch2L4Bodies.DIRECTOR_DOWN, Ch2L4Solids.of(world, CONTAINER_BLOCK)) ?: Ch2L4Bodies.Place(at, yaw)

    fun entity(server: MinecraftServer): DockDirectorEntity? {
        val id = director ?: return null
        val world = Ch2L4.levelWorld(server) ?: return null
        return (world.getEntity(id) as? DockDirectorEntity)?.takeIf { it.isAlive }
    }

    /** What is left of the scene: him, the later things, the container. */
    private fun reset(server: MinecraftServer) {
        entity(server)?.discard()
        clear()
        Ch2L4.levelWorld(server)?.let { sweep(it) }
    }

    private fun clear() {
        director = null
        fighter = null
        Ch2L4Rematch.forget()
        drop = null
        later.clear()
        runs.clear()
    }

    private fun schedule(at: Long, run: (MinecraftServer) -> Unit) {
        later += Later(at) { serverRef?.let(run) }
    }

    private var serverRef: MinecraftServer? = null

    // --- the crane ---------------------------------------------------------------------------------

    /** The horn button: a loud noise at the hook; whoever is listening goes to look. Returns the line to say. */
    fun horn(player: ServerPlayerEntity, world: ServerWorld): String {
        val hook = cell(Ch2L4Props.HOOK) ?: return "crane_idle"
        if (!fighting(player)) return "crane_idle"
        val t = now(player)
        if (t - lastHorn < Ch2L4DirectorBrain.ticks(rules.hornCooldownSeconds)) return "horn_wait"
        lastHorn = t
        world.playSound(null, hook, Ch2Sounds.CH2L4_CHAIN_RATTLE, SoundCategory.BLOCKS, 3f, 0.7f)
        NoiseSystem.emit(NoiseEvent(NoiseSource.INTERACT, world.registryKey.value.toString(), hook.x + 0.5, hook.y.toDouble(), hook.z + 0.5, rules.hornRadius, t, player.uuid))
        return "horn_sounded"
    }

    /** The panel, once the shipment is done: lets the container go. Returns the line to say. */
    fun drop(player: ServerPlayerEntity, world: ServerWorld, ignoreCooldown: Boolean = false): String {
        val hook = cell(Ch2L4Props.HOOK) ?: return "crane_idle"
        if (counter(player, Ch2L4Tasks.DIRECTOR_DOWN) != 0) return "crane_spent"
        if (!fighting(player)) return "crane_idle"
        if (drop != null) return "crane_busy"
        val t = now(player)
        if (!ignoreCooldown && t - lastDrop < Ch2L4DirectorBrain.ticks(rules.dropCooldownSeconds)) return "crane_wait"
        lastDrop = t
        drop = Drop(player.uuid, t)
        world.playSound(null, hook, Ch2Sounds.CH2L4_CHAIN_RATTLE, SoundCategory.BLOCKS, 3f, 1f)
        hang(world, hook, Ch2L4Crane.RELEASE_HEIGHT.toDouble())
        return "crane_dropping"
    }

    private fun footprint(hook: BlockPos): List<BlockPos> {
        val h = Ch2L4Crane.HALF_SIDE
        return buildList { for (dx in -h..h) for (dz in -h..h) add(BlockPos(hook.x + dx, hook.y, hook.z + dz)) }
    }

    /** The container's blocks with the bottom of its lowest layer [bottom] blocks above the hook's floor (a whole number of layers; the chain's end). */
    private fun hang(world: ServerWorld, hook: BlockPos, bottom: Double) {
        sweep(world)
        val level = floor(bottom).toInt()
        val block = CONTAINER_BLOCK.defaultState
        for (base in footprint(hook)) for (dy in 0 until Ch2L4Crane.HEIGHT) {
            val pos = base.up(level + dy)
            if (world.isChunkLoaded(pos) && world.getBlockState(pos).isAir && !occupied(world, pos)) world.setBlockState(pos, block)
        }
    }

    /** A player stands in the cell: the container is not put there (it would hold them inside it). */
    private fun occupied(world: ServerWorld, pos: BlockPos): Boolean =
        world.players.any { p -> val b = p.blockPos; b.x == pos.x && b.z == pos.z && (b.y == pos.y || b.y + 1 == pos.y) }

    /** Takes every block of the container away (back to the plan's, or air). */
    private fun sweep(world: ServerWorld) {
        val hook = cell(Ch2L4Props.HOOK) ?: return
        val block = CONTAINER_BLOCK
        for (base in footprint(hook)) for (dy in 0..Ch2L4Crane.RELEASE_HEIGHT + Ch2L4Crane.HEIGHT) {
            val pos = base.up(dy)
            if (!world.isChunkLoaded(pos)) continue
            if (world.getBlockState(pos).isOf(block)) world.setBlockState(pos, Ch2L4Build.planState(pos) ?: Blocks.AIR.defaultState)
        }
    }

    // --- the clock -----------------------------------------------------------------------------------

    private fun tick(server: MinecraftServer) {
        serverRef = server
        val t = server.ticks.toLong()
        if (later.isNotEmpty()) {
            val due = later.filter { it.at <= t }
            if (due.isNotEmpty()) {
                later.removeAll(due.toSet())
                due.forEach { it.run() }
            }
        }
        drop?.let { step(server, it, t) }
        if (runs.isNotEmpty() && t % RUN_CHECK_EVERY == 0L) checkRuns(server)
        if (t % WATCH_EVERY == 0L) watch(server)
    }

    /** One tick of the container: the chain's warning, the fall, the landing, the lift away. */
    private fun step(server: MinecraftServer, d: Drop, t: Long) {
        val world = Ch2L4.levelWorld(server) ?: run { drop = null; return }
        val hook = cell(Ch2L4Props.HOOK) ?: run { drop = null; return }
        when (d.phase) {
            Phase.WARNING -> if (t - d.start >= Ch2L4DirectorBrain.ticks(rules.dropWarningSeconds)) {
                d.phase = Phase.FALLING
                d.phaseStart = t
            }
            Phase.FALLING -> {
                val falling = (t - d.phaseStart).toInt()
                val bottom = Ch2L4Crane.bottomAt(falling)
                hang(world, hook, bottom)
                if (falling >= Ch2L4Crane.landingTick()) {
                    d.phase = Phase.LANDED
                    d.phaseStart = t
                    landed(server, world, hook, d)
                }
            }
            Phase.LANDED -> if (t - d.phaseStart >= LANDED_HOLD) {
                sweep(world)
                world.spawnParticles(ParticleTypes.POOF, hook.x + 0.5, hook.y + 1.0, hook.z + 0.5, 30, 2.0, 0.8, 2.0, 0.02)
                drop = null
            }
        }
    }

    private fun landed(server: MinecraftServer, world: ServerWorld, hook: BlockPos, d: Drop) {
        val centre = Position(hook.x + 0.5, hook.y.toDouble(), hook.z + 0.5)
        world.playSound(null, hook, Ch2Sounds.CH2L4_CONTAINER_HIT, SoundCategory.BLOCKS, 4f, 1f)
        world.spawnParticles(ParticleTypes.EXPLOSION, centre.x, centre.y + 1.0, centre.z, 6, 1.8, 0.4, 1.8, 0.0)
        NoiseSystem.emit(NoiseEvent(NoiseSource.LAND, world.registryKey.value.toString(), centre.x, centre.y, centre.z, 40.0, server.ticks.toLong(), d.player))
        // Whoever stands under it is crushed.
        for (p in world.players) {
            if (!p.isAlive || p.isSpectator || p.isCreative) continue
            if (Ch2L4Crane.lands(centre, Position(p.x, p.y, p.z), margin = 0.2)) p.damage(world.damageSources.fallingBlock(null), 1000f)
        }
        val player = server.playerManager.getPlayer(d.player) ?: return
        val boss = entity(server) ?: return
        if (!boss.canBeStruck() || !Ch2L4Crane.lands(centre, Position(boss.x, boss.y, boss.z))) return
        val hits = boss.struck()
        if (hits >= Ch2L4DirectorRules.HITS_TO_FALL) {
            // Under the container, out of sight: where all of him has room to lie.
            val place = fallPlace(world, Position(boss.x, boss.y, boss.z), boss.bodyYaw)
            boss.placeAt(place.at, place.yaw)
            boss.anim = DockDirectorEntity.Anim.DOWN
        }
        Ch2Progress.setCh2L4Counter(player, Ch2L4Tasks.DIRECTOR_HITS, hits)
        subtitle(player, if (hits >= Ch2L4DirectorRules.HITS_TO_FALL) "fall" else "struck_$hits")
        if (hits >= Ch2L4DirectorRules.HITS_TO_FALL) knockedDown(player, world)
    }

    /** The third container: he is down for good, the bunker is open, and the level saves it. */
    private fun knockedDown(player: ServerPlayerEntity, world: ServerWorld) {
        Ch2Progress.setCh2L4Counter(player, Ch2L4Tasks.DIRECTOR_DOWN, 1)
        Ch2Progress.setCh2L4Counter(player, Ch2L4Tasks.BUNKER_OPEN, 1)
        Ch2L4Dock.syncProps(player, world)
        Ch2L4.takeCheckpoint(player, "director_down")
        player.sendMessage(Text.translatable("every_tunnel.ch2.l4.director.bunker_open"), false)
        EveryTunnel.LOGGER.info("Chapter 2 Level 4: {} brings the director down", player.gameProfile.name)
    }

    /** Every [WATCH_EVERY] ticks: he is where he should be (put back at the door if he is gone), and gone when nobody plays the level. */
    private fun watch(server: MinecraftServer) {
        val id = fighter
        val player = id?.let { server.playerManager.getPlayer(it) }
        if (id != null && (player == null || !Ch2L4.active(player))) {
            reset(server)
            return
        }
        if (player == null || !fighting(player) || later.isNotEmpty() || runs.isNotEmpty()) return
        if (entity(server) == null) {
            val world = Ch2L4.levelWorld(server) ?: return
            spawn(player, world, counter(player, Ch2L4Tasks.DIRECTOR_HITS))
        }
    }

    // --- words ----------------------------------------------------------------------------------------

    /** A line of the director's, in his voice, with its subtitle on the action bar for as long as it lasts (the bar fades after three seconds: it is sent again). */
    private fun subtitle(player: ServerPlayerEntity, key: String) {
        val text = Text.translatable("every_tunnel.ch2.l4.director.say.$key")
        player.sendMessage(text, true)
        val uuid = player.uuid
        if (key == "fall") schedule(now(player) + SUBTITLE_AGAIN) { server -> server.playerManager.getPlayer(uuid)?.sendMessage(text, true) }
        val at = entity(player.server)?.blockPos ?: cell(Ch2L4Props.DIRECTOR_DOOR) ?: return
        val voice = Ch2Sounds.CH2L4_DIRECTOR_LINES[key] ?: return
        player.serverWorld.playSound(null, at.up(), voice, SoundCategory.HOSTILE, 3f, 1f)
    }

    private const val SUBTITLE_AGAIN = 30

    // --- debug --------------------------------------------------------------------------------------

    /** The scenes of [player] forgotten, so that the next start shows them (the skip command). */
    fun forgetSeen(player: ServerPlayerEntity) {
        seenMeeting.remove(player.uuid)
        seenEntrance.remove(player.uuid)
    }

    /** `/et ch2 l4 director spawn`: the entrance again, as if the shipment had just been done (state and counters as they are). */
    fun debugStart(player: ServerPlayerEntity): String? {
        val world = Ch2L4.levelWorld(player.server) ?: return "The level is not built."
        reset(player.server)
        seenEntrance.remove(player.uuid)
        entrance(player, world)
        return null
    }

    /** `/et ch2 l4 director reset`: he is gone, the hits and his fall forgotten. */
    fun debugReset(player: ServerPlayerEntity) {
        reset(player.server)
        for (key in listOf(Ch2L4Tasks.DIRECTOR_HITS, Ch2L4Tasks.DIRECTOR_DOWN, Ch2L4Tasks.BUNKER_OPEN, Ch2L4Tasks.BODY_GONE, Ch2L4Tasks.REMATCH)) Ch2Progress.setCh2L4Counter(player, key, 0)
        Ch2L4.levelWorld(player.server)?.let { Ch2L4Dock.syncProps(player, it) }
    }

    /** `/et ch2 l4 director down`: he is knocked down at once. */
    fun debugDown(player: ServerPlayerEntity): String? {
        val world = Ch2L4.levelWorld(player.server) ?: return "The level is not built."
        Ch2Progress.setCh2L4Counter(player, Ch2L4Tasks.DIRECTOR_HITS, Ch2L4DirectorRules.HITS_TO_FALL)
        entity(player.server)?.discard()
        placeDown(player, world)
        knockedDown(player, world)
        return null
    }

    private val DOCK_ZONES = listOf("zone_dock", "zone_warehouse")
}
