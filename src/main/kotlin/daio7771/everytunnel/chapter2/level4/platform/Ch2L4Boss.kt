package daio7771.everytunnel.chapter2.level4.platform

import daio7771.everytunnel.chapter2.core.toLocal
import daio7771.everytunnel.chapter2.level1.core.Ch2L1Pose
import daio7771.everytunnel.chapter2.level1.core.Ch2L1Skins
import daio7771.everytunnel.chapter2.level1.platform.FactoryNpcEntity
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2GuardScene
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Bodies
import daio7771.everytunnel.chapter2.level4.core.Ch2L4BossAim
import daio7771.everytunnel.chapter2.level4.core.Ch2L4BossBrain
import daio7771.everytunnel.chapter2.level4.core.Ch2L4BossRules
import daio7771.everytunnel.chapter2.level4.core.Ch2L4BossScripts
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Deaths
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Props
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Shells
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Tasks
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Walk
import daio7771.everytunnel.chapter2.platform.Ch2Blocks
import daio7771.everytunnel.chapter2.platform.Ch2Entities
import daio7771.everytunnel.chapter2.platform.Ch2Items
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.core.cutscene.Local
import daio7771.everytunnel.common.core.cutscene.SceneFrame
import daio7771.everytunnel.common.core.cutscene.Timeline
import daio7771.everytunnel.common.core.cutscene.Cutscene
import daio7771.everytunnel.common.core.level.Position
import daio7771.everytunnel.common.platform.DeathHooks
import daio7771.everytunnel.common.platform.ModSounds
import daio7771.everytunnel.common.platform.TickProfiler
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.block.Block
import net.minecraft.block.Blocks
import net.minecraft.entity.ItemEntity
import net.minecraft.entity.MovementType
import net.minecraft.item.Item
import net.minecraft.item.ItemStack
import net.minecraft.particle.BlockStateParticleEffect
import net.minecraft.particle.DustParticleEffect
import net.minecraft.particle.ParticleTypes
import net.minecraft.registry.Registries
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.sound.SoundCategory
import net.minecraft.sound.SoundEvent
import net.minecraft.sound.SoundEvents
import net.minecraft.state.property.Properties
import net.minecraft.text.Text
import net.minecraft.util.Identifier
import net.minecraft.util.math.BlockPos
import net.minecraft.util.math.Box
import net.minecraft.util.math.Vec3d
import net.minecraft.world.RaycastContext
import org.joml.Vector3f
import java.util.UUID
import kotlin.math.floor
import kotlin.math.hypot

/**
 * Pale Man 14 in the studio (the level's Phase 8):
 *
 * 1. The player walks in: the door shuts behind them, Rowan looks down from the booth and speaks through the studio's wall speakers, and guard 14 walks in, folds over and grows into Pale Man 14 (a
 *    skippable cinematic, [Ch2L4BossScripts], only the first time: after a death he is there already).
 * 2. The fight ([Ch2L4BossBrain]): a shotgun and one shell at a time off the floor ([Ch2L4Shells]); only a shot in the gem on his back counts
 *    ([Ch2L4BossAim]). A charge dodged into a pillar stuns him. Enraged half way, he is faster and the lights stutter. A hit takes half of the
 *    player's maximum health, which does not come back, so the second kills; the fight then starts again whole from the studio's door.
 * 3. Dead: his death, staged where there is room for all of it ([Ch2L4Deaths]), then Rowan's last lines, and black. The ending of the game hooks in at [finish] (not written yet).
 *
 * Server thread only. Hits are not saved.
 */
object Ch2L4Boss {

    private val data get() = Ch2L4DataLoader.data
    private val rules: Ch2L4BossRules get() = data.level.boss

    /** The studio from its door's middle: this far in, this far either side, this high (blocks, as the map's room). */
    private const val DEPTH = 31.0
    private const val HALF_WIDTH = 12.0
    private const val HEIGHT = 10

    /** How far inside the player is when the door shuts. */
    private const val SHUT_AT = 2.5

    private const val DOOR_HEIGHT = 4
    private const val DOOR_BLOCK = "hazard_steel"
    private const val PILLAR_BLOCK = "padded_panel"

    private const val PICK_UP = 1.4
    private const val WINDOW_VIEW = 7.0
    private const val CHARGE_HIT = 1.7

    private enum class Stage { INTRO, FIGHT, END }

    private class Run(val player: UUID, var stage: Stage) {
        val brain = Ch2L4BossBrain(Ch2L4DataLoader.data.level.boss)
        val shells = Ch2L4Shells(Ch2L4DataLoader.data.level.boss)
        val items = HashMap<Int, ItemEntity>()
        var boss: PaleMan14Entity? = null
        var rowan: FactoryNpcEntity? = null
        var speakers: List<Vec3d> = emptyList()
        var guard: FactoryNpcEntity? = null
        var deathbed: Ch2L4Bodies.Place? = null
        var wounded = false
        var charge = Vec3d.ZERO
        var line = 0
        var lineUntil = 0L
        var lamps: List<BlockPos> = emptyList()
        var age = 0
    }

    private var run: Run? = null

    /** Shots in the gem the next fight begins with (the skip command's): all of them, he dies at once. */
    private var already = 0

    /** To the client: Rowan's line (1 to 9; 0: quiet) and the wall speakers it comes out of (their count, then x, y, z each). */
    val ROWAN_PACKET = Identifier(EveryTunnel.MOD_ID, "ch2l4_rowan")

    private const val STUDIO_ZONE = "zone_studio"

    // A skip also cuts what Rowan was saying.
    val INTRO_SCENE = scene("boss_intro", Ch2L4BossScripts::intro) { server, player ->
        quiet(player)
        startFight(server, player)
    }
    val END_SCENE = scene("boss_end", Ch2L4BossScripts::end) { server, player ->
        quiet(player)
        finish(server, player)
    }

    private fun scene(key: String, script: (Local, Local, Local, Local) -> Timeline, onSkip: (MinecraftServer, ServerPlayerEntity) -> Unit) = Ch2L2GuardScene(
        key, { e ->
            if (e.size < 12) Timeline(Cutscene(emptyList(), 1, 1), emptyList(), emptyList())
            else script(Local(e[0], e[1], e[2]), Local(e[3], e[4], e[5]), Local(e[6], e[7], e[8]), Local(e[9], e[10], e[11]))
        },
        onSkip = onSkip,
        idPrefix = "ch2l4_",
        ticks = { tick -> TickProfiler.endServerTick.register { server -> tick(server) } },
        restarts = { drop -> Ch2L4.onStart { player, _ -> drop(player) } },
    )

    fun register() {
        INTRO_SCENE.register()
        END_SCENE.register()
        TickProfiler.endServerTick.register(::tick)
        // A death, CONTINUE or arriving: whatever was going on in the studio is put away, so it starts whole.
        Ch2L4.onStart { player, _ -> reset(player) }
        ServerLifecycleEvents.SERVER_STOPPED.register { run = null }
    }

    // --- where things are ------------------------------------------------------------------------------

    private fun point(id: String) = data.anchors.point(id)

    private fun door(): BlockPos? = point(Ch2L4Props.STUDIO_DOOR)?.position?.let { BlockPos.ofFloored(it.x, it.y, it.z) }

    private fun arena(door: BlockPos) = Box(
        door.x.toDouble(), door.y - 1.0, door.z - HALF_WIDTH, door.x + DEPTH + 1, door.y + HEIGHT + 1.0, door.z + HALF_WIDTH + 1,
    )

    private fun counter(player: ServerPlayerEntity, key: String) = Ch2Progress.ch2L4Counters(player)[key] ?: 0

    private fun set(player: ServerPlayerEntity, key: String, value: Int) = Ch2Progress.setCh2L4Counter(player, key, value)

    private fun say(player: ServerPlayerEntity, key: String, vararg args: Any) {
        if (run?.let { player.server.ticks < it.lineUntil } == true) return
        player.sendMessage(Text.translatable("every_tunnel.ch2.l4.boss.$key", *args), true)
    }

    private fun sound(world: ServerWorld, at: BlockPos, event: SoundEvent, volume: Float = 2f, pitch: Float = 1f) =
        world.playSound(null, at, event, SoundCategory.HOSTILE, volume, pitch)

    // --- the start and the end of it --------------------------------------------------------------------

    /** Everything of the fight gone: the boss, Rowan, the shells, the gun, the shut door, the flicker. */
    private fun reset(player: ServerPlayerEntity) {
        quiet(player)
        val world = Ch2L4.levelWorld(player.server) ?: return
        run?.let { lamps(world, it, on = true) }
        run = null
        disarm(player)
        val door = door() ?: return
        shut(world, door, shut = false)
        val box = arena(door).expand(6.0, 6.0, 12.0)
        world.getEntitiesByClass(PaleMan14Entity::class.java, box) { true }.forEach { it.discard() }
        world.getEntitiesByClass(FactoryNpcEntity::class.java, box) { it.group == GROUP }.forEach { it.discard() }
        world.getEntitiesByClass(ItemEntity::class.java, box) { it.stack.isOf(Ch2Items.SHOTGUN_SHELL) || it.stack.isOf(Ch2Items.SHOTGUN) }.forEach { it.discard() }
    }

    private const val GROUP = "ch2l4_boss"

    private fun disarm(player: ServerPlayerEntity) {
        for (slot in 0 until player.inventory.size()) {
            val stack = player.inventory.getStack(slot)
            if (stack.isOf(Ch2Items.SHOTGUN) || stack.isOf(Ch2Items.SHOTGUN_SHELL)) player.inventory.setStack(slot, ItemStack.EMPTY)
        }
    }

    private fun shut(world: ServerWorld, door: BlockPos, shut: Boolean) {
        val block: Block = Registries.BLOCK.get(Identifier(EveryTunnel.MOD_ID, DOOR_BLOCK))
        for (dz in -1..1) {
            for (dy in 0 until DOOR_HEIGHT) {
                val pos = door.add(0, dy, dz)
                if (shut) {
                    world.setBlockState(pos, block.defaultState, Block.NOTIFY_LISTENERS)
                } else if (world.getBlockState(pos).isOf(block)) {
                    world.setBlockState(pos, Blocks.AIR.defaultState, Block.NOTIFY_LISTENERS)
                }
            }
        }
    }

    private fun tick(server: MinecraftServer) {
        val me = run
        if (me == null) {
            if (server.ticks % 4 != 0) return
            val player = server.playerManager.playerList.firstOrNull { Ch2L4.active(it) } ?: return
            val door = door() ?: return
            if (!player.isAlive || DeathHooks.isDying(player) || counter(player, Ch2L4Tasks.BOSS) == Ch2L4Tasks.BOSS_WON) return
            if (player.world.registryKey.value.toString() != data.anchors.dimension) return
            if (player.x >= door.x + SHUT_AT && arena(door).contains(player.pos)) enter(player)
            return
        }
        val player = server.playerManager.getPlayer(me.player)
        val world = Ch2L4.levelWorld(server)
        if (player == null || world == null || !Ch2L4.active(player)) {
            run = null
            return
        }
        me.age++
        when (me.stage) {
            Stage.INTRO -> {
                transform(world, me)
                if (me.age == Ch2L4BossScripts.LINE_1_TICK) voice(player, 1)
                if (me.age == Ch2L4BossScripts.LINE_2_TICK) voice(player, 2)
                if (me.age == Ch2L4BossScripts.ROAR_TICK) me.boss?.let {
                    it.anim = PaleMan14Entity.Anim.ROAR
                    sound(world, it.blockPos, Ch2Sounds.CH2L4_BOSS_ROAR, 4f)
                }
                if (me.age > Ch2L4BossScripts.INTRO_TOTAL) startFight(server, player)
            }
            Stage.FIGHT -> fightTick(player, world, me)
            Stage.END -> {
                dying(world, me)
                if (me.age == Ch2L4BossScripts.LINE_7_TICK) voice(player, 7)
                if (me.age == Ch2L4BossScripts.LINE_8_TICK) voice(player, 8)
                if (me.age == Ch2L4BossScripts.LINE_9_TICK) voice(player, 9)
                if (me.age > Ch2L4BossScripts.END_TOTAL) finish(server, player)
            }
        }
    }

    /** Rowan's voice, out of the studio's wall speakers (`client.Ch2L4RowanSpeakers`); with none there, from where the player stands. */
    private fun voice(player: ServerPlayerEntity, line: Int) {
        val speakers = run?.speakers.orEmpty()
        if (speakers.isEmpty() || !speak(player, line, speakers)) player.playSound(Ch2Sounds.CH2L4_ROWAN[line - 1], SoundCategory.VOICE, 1f, 1f)
    }

    /** Whatever Rowan is saying stops. */
    private fun quiet(player: ServerPlayerEntity) {
        speak(player, 0, emptyList())
    }

    private fun speak(player: ServerPlayerEntity, line: Int, speakers: List<Vec3d>): Boolean {
        if (!ServerPlayNetworking.canSend(player, ROWAN_PACKET)) return false
        val buf = PacketByteBufs.create()
        buf.writeVarInt(line)
        buf.writeVarInt(speakers.size)
        for (speaker in speakers) {
            buf.writeDouble(speaker.x)
            buf.writeDouble(speaker.y)
            buf.writeDouble(speaker.z)
        }
        ServerPlayNetworking.send(player, ROWAN_PACKET, buf)
        return true
    }

    /** The middles of the wall speakers there are in the studio. */
    private fun speakers(world: ServerWorld): List<Vec3d> {
        val box = Ch2L4DataLoader.data.anchors.zone(STUDIO_ZONE)?.box ?: return emptyList()
        return BlockPos.iterate(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ).asSequence()
            .filter { world.getBlockState(it).isOf(Ch2Blocks.WALL_SPEAKER) }
            .map { Vec3d.ofCenter(it) }
            .toList()
    }

    /** One of Rowan's lines during the fight, heard and shown over the hotbar; while it lasts no other message covers it. */
    private fun taunt(player: ServerPlayerEntity, me: Run, line: Int) {
        val t = player.server.ticks.toLong()
        me.line = line
        me.lineUntil = t + Ch2L4BossScripts.LINE_TICKS[line - 1]
        voice(player, line)
        player.sendMessage(Text.translatable(Ch2L4BossScripts.line(line)), true)
    }

    private fun enter(player: ServerPlayerEntity) {
        val world = Ch2L4.levelWorld(player.server) ?: return
        val door = door() ?: return
        val at = point(Ch2L4Props.BOSS_SPAWN) ?: return
        val window = point(Ch2L4Props.ROWAN_WINDOW) ?: return
        reset(player)
        // The way back after a death is outside the door, whether or not the zone's checkpoint was taken.
        Ch2L4.takeCheckpoint(player, "cp_studio")
        shut(world, door, shut = true)
        sound(world, door, SoundEvents.BLOCK_IRON_DOOR_CLOSE, 3f, 0.6f)

        val me = Run(player.uuid, Stage.INTRO)
        me.rowan = Ch2Entities.FACTORY_NPC.create(world)?.apply {
            skin = Ch2L1Skins.ROWAN
            group = GROUP
            refreshPositionAndAngles(window.position.x, window.position.y, window.position.z, 0f, 0f)
            world.spawnEntity(this)
        }
        me.speakers = speakers(world)
        run = me
        if (counter(player, Ch2L4Tasks.BOSS_SEEN) != 0) {
            startFight(player.server, player)
            return
        }
        // Guard 14 walks in from the studio's far end; [transform] does the rest.
        val from = point(Ch2L4Props.BOSS_GUARD) ?: at
        me.guard = Ch2Entities.FACTORY_NPC.create(world)?.apply {
            skin = Ch2L1Skins.GUARD_14
            group = GROUP
            refreshPositionAndAngles(from.position.x, from.position.y, from.position.z, at.yaw, 0f)
            bodyYaw = at.yaw
            headYaw = at.yaw
            world.spawnEntity(this)
            direction = FactoryNpcEntity.Direction().apply { walkTo = Vec3d(at.position.x, at.position.y, at.position.z) }
        }
        val frame = SceneFrame(player.x, player.y, player.z, Ch2L4Walk.yawOf(window.position.x - player.x, window.position.z - player.z).toDouble())
        set(player, Ch2L4Tasks.BOSS_SEEN, 1)
        val camera = point(Ch2L4Props.CAM_BOSS)?.position
        if (camera == null || !INTRO_SCENE.start(player, frame, numbers(frame, window.position, at.position, front(window.position), camera))) startFight(player.server, player)
    }

    /** Where the camera looks at the window from: straight out of it, so that no column stands between. */
    private fun front(rowan: Position) = Position(rowan.x, rowan.y - 0.6, rowan.z + WINDOW_VIEW)

    private fun numbers(frame: SceneFrame, vararg places: Position): DoubleArray =
        places.flatMap { p -> frame.toLocal(p).let { listOf(it.forward, it.right, it.up) } }.toDoubleArray()

    /** The entrance's guard: he stops, shakes, folds over, and in a burst of purple he is Pale Man 14, growing. */
    private fun transform(world: ServerWorld, me: Run) {
        val at = point(Ch2L4Props.BOSS_SPAWN) ?: return
        val x = at.position.x
        val y = at.position.y
        val z = at.position.z
        when (me.age) {
            Ch2L4BossScripts.WRITHE_TICK -> me.guard?.direction = FactoryNpcEntity.Direction().apply {
                stopThere = true
                face = at.yaw
                pose = Ch2L1Pose.TREMBLING
            }
            Ch2L4BossScripts.FOLD_TICK -> {
                me.guard?.direction = FactoryNpcEntity.Direction().apply {
                    stopThere = true
                    face = at.yaw
                    pose = Ch2L1Pose.COWERING
                }
                sound(world, BlockPos.ofFloored(x, y + 1.0, z), Ch2Sounds.CH2L4_BOSS_GEM, 2f, 0.6f)
            }
            Ch2L4BossScripts.GROW_TICK -> {
                world.spawnParticles(PURPLE, x, y + 0.9, z, 160, 0.45, 0.6, 0.45, 0.05)
                world.spawnParticles(ParticleTypes.LARGE_SMOKE, x, y + 0.7, z, 40, 0.35, 0.5, 0.35, 0.02)
                me.guard?.discard()
                me.guard = null
                me.boss = spawnBoss(world, at.position, at.yaw)?.apply { anim = PaleMan14Entity.Anim.GROW }
                sound(world, BlockPos.ofFloored(x, y + 1.0, z), Ch2Sounds.CH2L4_BOSS_GEM, 4f, 0.5f)
                sound(world, BlockPos.ofFloored(x, y + 1.0, z), Ch2Sounds.CH2L4_BOSS_ROAR, 3f, 1.4f)
            }
        }
        // The purple gathers round him as he writhes, and comes off him in heaves as he grows.
        if (me.age in Ch2L4BossScripts.FOLD_TICK until Ch2L4BossScripts.GROW_TICK && me.age % 3 == 0) world.spawnParticles(PURPLE, x, y + 1.0, z, 8, 0.4, 0.6, 0.4, 0.02)
        val grown = me.age - Ch2L4BossScripts.GROW_TICK
        if (grown in 1..Ch2L4BossScripts.GROW_TICKS) {
            if (grown % 4 == 0) world.spawnParticles(PURPLE, x, y + 1.6, z, 14, 0.7, 1.0, 0.7, 0.03)
            if (grown in HEAVES) sound(world, BlockPos.ofFloored(x, y + 1.0, z), Ch2Sounds.CH2L4_BOSS_STOMP, 3f, 0.7f)
        }
    }

    /** The ticks of `grow` he heaves up at. */
    private val HEAVES = setOf(9, 23, 39)

    private val PURPLE = DustParticleEffect(Vector3f(0.7f, 0.35f, 1.0f), 1.8f)

    private fun spawnBoss(world: ServerWorld, at: Position, yaw: Float): PaleMan14Entity? = Ch2Entities.PALE_MAN_14.create(world)?.apply {
        refreshPositionAndAngles(at.x, at.y, at.z, yaw, 0f)
        turn(yaw)
        setPersistent()
        world.spawnEntity(this)
    }

    /** The cinematic is over (or was skipped, or seen): the gun in hand and he comes. Safe to call twice. */
    private fun startFight(server: MinecraftServer, player: ServerPlayerEntity) {
        val me = run ?: return
        if (me.stage != Stage.INTRO || me.player != player.uuid) return
        val world = Ch2L4.levelWorld(server) ?: return
        me.stage = Stage.FIGHT
        me.age = 0
        me.guard?.discard()
        me.guard = null
        val boss = me.boss?.takeUnless { it.isRemoved } ?: point(Ch2L4Props.BOSS_SPAWN)?.let { spawnBoss(world, it.position, it.yaw) }
        me.boss = boss
        boss?.anim = PaleMan14Entity.Anim.IDLE
        val shots = already
        already = 0
        if (shots >= rules.hits && boss != null) {
            die(player, world, me, boss)
            return
        }
        me.brain.begin(server.ticks.toLong(), shots)
        if (me.brain.enraged) me.lamps = findLamps(world)
        me.shells.begin()
        me.shells.shown.forEach { drop(world, me, it) }
        player.health = player.maxHealth
        disarm(player)
        player.inventory.insertStack(ItemStack(Ch2Items.SHOTGUN))
        (0 until 9).firstOrNull { player.inventory.getStack(it).isOf(Ch2Items.SHOTGUN) }?.let { slot ->
            player.inventory.selectedSlot = slot
            player.networkHandler.sendPacket(net.minecraft.network.packet.s2c.play.UpdateSelectedSlotS2CPacket(slot))
        }
        say(player, "start")
        EveryTunnel.LOGGER.info("Chapter 2 Level 4: {} fights Pale Man 14", player.gameProfile.name)
    }

    // --- the fight ------------------------------------------------------------------------------------

    private fun fightTick(player: ServerPlayerEntity, world: ServerWorld, me: Run) {
        if (!player.isAlive || DeathHooks.isDying(player)) return
        val t = player.server.ticks.toLong()
        val boss = me.boss?.takeUnless { it.isRemoved } ?: point(Ch2L4Props.BOSS_SPAWN)?.let { spawnBoss(world, it.position, it.yaw) }?.also { me.boss = it } ?: return
        val dx = player.x - boss.x
        val dz = player.z - boss.z
        val distance = hypot(dx, dz)
        val toPlayer = Ch2L4Walk.yawOf(dx, dz)
        val before = me.brain.state
        val decision = me.brain.tick(t, distance, boss.canSee(player))
        when (decision.state) {
            Ch2L4BossBrain.State.WALK -> {
                boss.anim = PaleMan14Entity.Anim.WALK
                val speed = if (me.brain.enraged) rules.walkSpeed * rules.enrageFactor else rules.walkSpeed
                if (t % 5 == 0L) boss.walkTo(player.x, player.y, player.z, speed)
                if (t % 14 == 0L) sound(world, boss.blockPos, Ch2Sounds.CH2L4_BOSS_STOMP, 1.5f)
            }
            Ch2L4BossBrain.State.WINDUP -> {
                boss.stand()
                boss.turn(toPlayer)
                boss.anim = PaleMan14Entity.Anim.ROAR
                if (decision.windupStarted) sound(world, boss.blockPos, Ch2Sounds.CH2L4_BOSS_ROAR, 3f)
            }
            Ch2L4BossBrain.State.CHARGE -> {
                if (decision.chargeStarted) {
                    boss.stand()
                    boss.turn(toPlayer)
                    val length = distance.coerceAtLeast(0.1)
                    me.charge = Vec3d(dx / length, 0.0, dz / length)
                }
                charge(player, world, me, boss, t)
            }
            Ch2L4BossBrain.State.SWIPE -> {
                boss.stand()
                boss.turn(toPlayer)
                boss.anim = PaleMan14Entity.Anim.SWIPE
            }
            Ch2L4BossBrain.State.STUNNED -> {
                boss.stand()
                boss.anim = PaleMan14Entity.Anim.STUNNED
                if (t % 4 == 0L) world.spawnParticles(ParticleTypes.CRIT, boss.x, boss.y + boss.height + 0.2, boss.z, 4, 0.4, 0.1, 0.4, 0.05)
            }
            Ch2L4BossBrain.State.RECOVER -> {
                boss.stand()
                boss.anim = if (before == Ch2L4BossBrain.State.SWIPE) PaleMan14Entity.Anim.SWIPE else PaleMan14Entity.Anim.IDLE
            }
            Ch2L4BossBrain.State.DEAD -> Unit
        }
        if (decision.strikes && distance <= rules.swipeRange + 0.6 && Math.abs(player.y - boss.y) < boss.height) hit(player, world, me)
        if (run !== me) return
        // Nothing gives the lost half back during the fight.
        if (me.wounded && player.health > player.maxHealth / 2f) player.health = player.maxHealth / 2f
        if (me.wounded) player.absorptionAmount = 0f
        shells(player, world, me, t)
        // The action bar fades before a long line ends.
        if (t < me.lineUntil && t % 30 == 0L) player.sendMessage(Text.translatable(Ch2L4BossScripts.line(me.line)), true)
        if (t % 20 == 0L) tidy(player, world, me)
        if (me.brain.enraged && t % 3 == 0L) lamps(world, me, on = world.random.nextInt(3) != 0)
    }

    private fun charge(player: ServerPlayerEntity, world: ServerWorld, me: Run, boss: PaleMan14Entity, t: Long) {
        boss.anim = PaleMan14Entity.Anim.CHARGE
        val speed = (if (me.brain.enraged) rules.chargeSpeed * rules.enrageFactor else rules.chargeSpeed) / 20.0
        val from = boss.pos
        boss.move(MovementType.SELF, Vec3d(me.charge.x * speed, -0.08, me.charge.z * speed))
        if (t % 4 == 0L) sound(world, boss.blockPos, Ch2Sounds.CH2L4_BOSS_STOMP, 2f, 1.3f)
        if (hypot(player.x - boss.x, player.z - boss.z) < CHARGE_HIT && Math.abs(player.y - boss.y) < boss.height && me.brain.runsInto()) {
            me.brain.endCharge(t, pillar = false)
            hit(player, world, me)
            return
        }
        // Held back: something is in the way.
        if (hypot(boss.x - from.x, boss.z - from.z) < speed * 0.6) {
            val pillar = pillarAhead(world, boss, me.charge)
            me.brain.endCharge(t, pillar)
            sound(world, boss.blockPos, Ch2Sounds.CH2L4_BOSS_CRASH, if (pillar) 4f else 2f)
            world.spawnParticles(ParticleTypes.POOF, boss.x + me.charge.x, boss.y + 1.5, boss.z + me.charge.z, 24, 0.5, 0.8, 0.5, 0.05)
            if (pillar) say(player, "stunned")
        }
    }

    private fun pillarAhead(world: ServerWorld, boss: PaleMan14Entity, way: Vec3d): Boolean {
        val reach = boss.width / 2.0 + 0.4
        for (side in listOf(0.0, -0.6, 0.6)) {
            val x = boss.x + way.x * reach - way.z * side
            val z = boss.z + way.z * reach + way.x * side
            val pos = BlockPos(floor(x).toInt(), floor(boss.y + 1.0).toInt(), floor(z).toInt())
            if (Registries.BLOCK.getId(world.getBlockState(pos).block).path == PILLAR_BLOCK) return true
        }
        return false
    }

    private fun hit(player: ServerPlayerEntity, world: ServerWorld, me: Run) {
        sound(world, player.blockPos, ModSounds.WRENCH_HIT, 2f, 0.55f)
        if (player.isCreative || player.isSpectator) return
        if (!me.wounded) {
            me.wounded = true
            player.damage(world.damageSources.generic(), 0.5f)
            player.health = player.maxHealth / 2f
            me.boss?.let { player.takeKnockback(1.4, it.x - player.x, it.z - player.z); player.velocityModified = true }
            say(player, "wounded")
            taunt(player, me, 3)
            return
        }
        run = null
        lamps(world, me, on = true)
        DeathHooks.die(player, "${DeathHooks.TRAP_PREFIX}pale_man_14")
    }

    // --- the shells and the shotgun ----------------------------------------------------------------------

    private fun has(player: ServerPlayerEntity, item: Item): Boolean = (0 until player.inventory.size()).any { player.inventory.getStack(it).isOf(item) }

    private fun drop(world: ServerWorld, me: Run, spot: Int) {
        val at = point(Ch2L4Props.studioShell(spot + 1))?.position ?: return
        val entity = ItemEntity(world, at.x, at.y + 0.2, at.z, ItemStack(Ch2Items.SHOTGUN_SHELL), 0.0, 0.0, 0.0)
        entity.setPickupDelayInfinite()
        entity.setNeverDespawn()
        if (world.spawnEntity(entity)) me.items[spot] = entity
    }

    private fun shells(player: ServerPlayerEntity, world: ServerWorld, me: Run, t: Long) {
        me.shells.tick(t).forEach { drop(world, me, it) }
        for (spot in me.shells.shown.toList()) {
            val item = me.items[spot]?.takeUnless { it.isRemoved }
            if (item == null) {
                drop(world, me, spot)
                continue
            }
            if (t % 10 == 0L) world.spawnParticles(ParticleTypes.END_ROD, item.x, item.y + 0.6, item.z, 2, 0.05, 0.2, 0.05, 0.01)
            if (player.squaredDistanceTo(item) < PICK_UP * PICK_UP && !has(player, Ch2Items.SHOTGUN_SHELL) &&
                player.inventory.insertStack(ItemStack(Ch2Items.SHOTGUN_SHELL))
            ) {
                item.discard()
                me.items.remove(spot)
                me.shells.take(spot, t)
                sound(world, player.blockPos, SoundEvents.ITEM_ARMOR_EQUIP_IRON, 1f, 1.4f)
            }
        }
    }

    /** A dropped gun comes back to the hand, and no shell lies but the floor's own (a dropped one, or one saved from before). */
    private fun tidy(player: ServerPlayerEntity, world: ServerWorld, me: Run) {
        val door = door() ?: return
        val box = arena(door).expand(6.0, 6.0, 6.0)
        val ours = me.items.values.map { it.uuid }.toSet()
        world.getEntitiesByClass(ItemEntity::class.java, box) { it.stack.isOf(Ch2Items.SHOTGUN) || (it.stack.isOf(Ch2Items.SHOTGUN_SHELL) && it.uuid !in ours) }
            .forEach { it.discard() }
        if (!has(player, Ch2Items.SHOTGUN) && !player.currentScreenHandler.cursorStack.isOf(Ch2Items.SHOTGUN)) {
            player.inventory.insertStack(ItemStack(Ch2Items.SHOTGUN))
        }
    }

    /** The trigger of the held shotgun. */
    fun fire(player: ServerPlayerEntity, stack: ItemStack) {
        if (player.itemCooldownManager.isCoolingDown(stack.item)) return
        player.itemCooldownManager.set(stack.item, Ch2L4BossRules.ticks(rules.reloadSeconds).toInt().coerceAtLeast(1))
        val world = player.serverWorld
        val shell = (0 until player.inventory.size()).firstOrNull { player.inventory.getStack(it).isOf(Ch2Items.SHOTGUN_SHELL) }
        if (shell == null) {
            sound(world, player.blockPos, SoundEvents.BLOCK_DISPENSER_FAIL, 1f, 0.8f)
            say(player, "empty")
            return
        }
        player.inventory.getStack(shell).decrement(1)
        val eyes = player.eyePos
        val look = player.rotationVector
        sound(world, player.blockPos, Ch2Sounds.CH2L4_SHOTGUN, 3f)
        val muzzle = eyes.add(look.multiply(1.2)).add(0.0, -0.25, 0.0)
        world.spawnParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 12, 0.1, 0.1, 0.1, 0.03)
        world.spawnParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 6, 0.05, 0.05, 0.05, 0.02)
        val me = run ?: return
        val boss = me.boss ?: return
        if (me.player != player.uuid || me.stage != Stage.FIGHT) return
        var end = eyes.add(look.multiply(rules.shotRange))
        val wall = world.raycast(RaycastContext(eyes, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player))
        if (wall.type != net.minecraft.util.hit.HitResult.Type.MISS) end = wall.pos
        val struck = boss.boundingBox.expand(0.25).raycast(eyes, end).orElse(null) ?: return
        val inGem = Ch2L4BossAim.atTheGem(Position(boss.x, boss.y, boss.z), boss.bodyYaw, Position(player.x, player.y, player.z), rules.gemAngle)
        when (me.brain.shot(inGem)) {
            Ch2L4BossBrain.Shot.DEFLECTED -> {
                sound(world, boss.blockPos, Ch2Sounds.CH2L4_CHAIN_RATTLE, 1.5f, 0.7f)
                world.spawnParticles(ParticleTypes.SMOKE, struck.x, struck.y, struck.z, 8, 0.1, 0.1, 0.1, 0.02)
                say(player, "deflected")
            }
            Ch2L4BossBrain.Shot.LANDED -> {
                gemEffects(world, boss, struck)
                say(player, "hit", me.brain.hits, rules.hits)
                if (player.server.ticks >= me.lineUntil) {
                    if (me.brain.hits == 2) taunt(player, me, 5)
                    if (me.brain.hits == rules.hits - 2) taunt(player, me, 6)
                }
            }
            Ch2L4BossBrain.Shot.ENRAGED -> {
                gemEffects(world, boss, struck)
                sound(world, boss.blockPos, Ch2Sounds.CH2L4_BOSS_ROAR, 4f, 0.8f)
                me.lamps = findLamps(world)
                taunt(player, me, 4)
            }
            Ch2L4BossBrain.Shot.KILLED -> {
                gemEffects(world, boss, struck)
                die(player, world, me, boss)
            }
            Ch2L4BossBrain.Shot.TOO_LATE -> Unit
        }
    }

    private fun gemEffects(world: ServerWorld, boss: PaleMan14Entity, at: Vec3d) {
        sound(world, boss.blockPos, Ch2Sounds.CH2L4_BOSS_GEM, 3f)
        world.spawnParticles(PURPLE, at.x, at.y, at.z, 30, 0.35, 0.35, 0.35, 0.1)
    }

    // --- the lights -------------------------------------------------------------------------------------

    private fun findLamps(world: ServerWorld): List<BlockPos> {
        val door = door() ?: return emptyList()
        val found = ArrayList<BlockPos>()
        for (pos in BlockPos.iterate(door.add(0, 0, -HALF_WIDTH.toInt()), door.add(DEPTH.toInt(), HEIGHT, HALF_WIDTH.toInt()))) {
            val state = world.getBlockState(pos)
            if (state.contains(Properties.LIT) && Registries.BLOCK.getId(state.block).path == "fluorescent_light") found += pos.toImmutable()
        }
        return found
    }

    private fun lamps(world: ServerWorld, me: Run, on: Boolean) {
        for (pos in me.lamps) {
            val state = world.getBlockState(pos)
            if (state.contains(Properties.LIT) && state.get(Properties.LIT) != on) world.setBlockState(pos, state.with(Properties.LIT, on), Block.NOTIFY_LISTENERS)
        }
    }

    // --- his death -------------------------------------------------------------------------------------

    private fun die(player: ServerPlayerEntity, world: ServerWorld, me: Run, boss: PaleMan14Entity) {
        me.stage = Stage.END
        me.age = 0
        lamps(world, me, on = true)
        disarm(player)
        me.items.values.forEach { it.discard() }
        val eyes = Position(player.x, player.eyeY, player.z)
        val stage = Ch2L4Deaths.paleMan(Position(boss.x, boss.y, boss.z), boss.bodyYaw, eyes, Ch2L4Solids.of(world))
        me.deathbed = stage.place
        boss.placeAt(stage.place.at.x, stage.place.at.y, stage.place.at.z, stage.place.yaw)
        boss.anim = PaleMan14Entity.Anim.DEATH
        sound(world, boss.blockPos, Ch2Sounds.CH2L4_BOSS_ROAR, 4f, 0.55f)
        val rowan = point(Ch2L4Props.ROWAN_WINDOW)?.position ?: Position(boss.x, boss.y, boss.z)
        val frame = SceneFrame(player.x, player.y, player.z, Ch2L4Walk.yawOf(boss.x - player.x, boss.z - player.z).toDouble())
        if (!END_SCENE.start(player, frame, numbers(frame, rowan, stage.aim, front(rowan), stage.cameras.first()))) finish(player.server, player)
    }

    /** The sounds and sparks of his death, at the moments of its animation. */
    private fun dying(world: ServerWorld, me: Run) {
        val boss = me.boss ?: return
        val back = Math.toRadians(boss.bodyYaw.toDouble())
        val gem = Vec3d(boss.x + Math.sin(back) * GEM_BACK, boss.y + GEM_UP, boss.z - Math.cos(back) * GEM_BACK)
        when (me.age) {
            Ch2L4BossScripts.CRACK_TICK, Ch2L4BossScripts.CRACK_TICK + 8 -> {
                sound(world, boss.blockPos, SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, 3f, 0.6f)
                world.spawnParticles(PURPLE, gem.x, gem.y, gem.z, 16, 0.2, 0.2, 0.2, 0.05)
            }
            Ch2L4BossScripts.SHATTER_TICK -> {
                sound(world, boss.blockPos, Ch2Sounds.CH2L4_BOSS_GEM, 4f, 0.8f)
                sound(world, boss.blockPos, SoundEvents.BLOCK_GLASS_BREAK, 3f, 0.6f)
                world.spawnParticles(PURPLE, gem.x, gem.y, gem.z, 90, 0.35, 0.35, 0.35, 0.3)
                world.spawnParticles(BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.AMETHYST_BLOCK.defaultState), gem.x, gem.y, gem.z, 60, 0.25, 0.25, 0.25, 0.2)
            }
            Ch2L4BossScripts.KNEES_TICK -> sound(world, boss.blockPos, Ch2Sounds.CH2L4_BOSS_STOMP, 3f, 0.8f)
            Ch2L4BossScripts.LAND_TICK -> {
                sound(world, boss.blockPos, Ch2Sounds.CH2L4_BOSS_CRASH, 3f, 0.7f)
                world.spawnParticles(ParticleTypes.POOF, boss.x, boss.y + 0.2, boss.z, 40, 1.6, 0.1, 1.6, 0.03)
            }
            Ch2L4BossScripts.LINE_7_TICK -> boss.anim = PaleMan14Entity.Anim.DEAD
        }
    }

    /** Where the gem is, from his feet: up, and behind him. */
    private const val GEM_UP = 3.0
    private const val GEM_BACK = 0.7

    /** He is dead and Rowan has spoken: the game's ending begins. Safe to call twice. */
    private fun finish(server: MinecraftServer, player: ServerPlayerEntity) {
        val me = run ?: return
        if (me.stage != Stage.END || me.player != player.uuid) return
        run = null
        val world = Ch2L4.levelWorld(server) ?: return
        me.rowan?.discard()
        me.boss?.takeUnless { it.isRemoved }?.let { boss ->
            me.deathbed?.let { boss.placeAt(it.at.x, it.at.y, it.at.z, it.yaw) }
            boss.anim = PaleMan14Entity.Anim.DEAD
        }
        door()?.let { shut(world, it, shut = false) }
        set(player, Ch2L4Tasks.BOSS, Ch2L4Tasks.BOSS_WON)
        player.health = player.maxHealth
        EveryTunnel.LOGGER.info("Chapter 2 Level 4: {} kills Pale Man 14", player.gameProfile.name)
        Ch2L4Exit.begin(player)
    }

    /** [player]'s fight with him is on (past his cinematic, and he not yet dead). */
    fun fighting(player: ServerPlayerEntity): Boolean = run?.let { it.player == player.uuid && it.stage == Stage.FIGHT } ?: false

    /** He is past the half of the fight (the skip command's two phases of it). */
    fun enraged(player: ServerPlayerEntity): Boolean = run?.let { it.player == player.uuid && it.stage == Stage.FIGHT && it.brain.enraged } ?: false

    /** The next fight begins with [shots] in the gem (as many as kill him: with his death). For the skip command; 0 forgets it. */
    fun beginWith(shots: Int) {
        already = shots
    }

    /** Where his rage begins, and what kills him, in shots. */
    val enrageShots: Int get() = rules.enrageAt
    val killShots: Int get() = rules.hits

    // --- debug ------------------------------------------------------------------------------------------

    /** `/et ch2 l4 boss`: to the studio's door, the fight forgotten, so that walking in starts it (with the cinematic). */
    fun debugStart(player: ServerPlayerEntity): String? {
        val world = Ch2L4.levelWorld(player.server) ?: return "The level is not built."
        val at = point("cp_studio") ?: return "The map has no studio anchors: build it again."
        if (door() == null) return "The map has no studio door anchor: build it again."
        reset(player)
        set(player, Ch2L4Tasks.BOSS, 0)
        set(player, Ch2L4Tasks.BOSS_SEEN, 0)
        player.teleport(world, at.position.x, at.position.y, at.position.z, at.yaw, 0f)
        Ch2L4.takeCheckpoint(player, "cp_studio")
        return null
    }
}
