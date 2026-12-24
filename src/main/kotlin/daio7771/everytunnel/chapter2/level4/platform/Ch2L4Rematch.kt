package daio7771.everytunnel.chapter2.level4.platform

import daio7771.everytunnel.chapter2.core.toLocal
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Bodies
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Deaths
import daio7771.everytunnel.chapter2.level4.core.Ch2L4FallScript
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Props
import daio7771.everytunnel.chapter2.level4.core.Ch2L4RematchBrain
import daio7771.everytunnel.chapter2.level4.core.Ch2L4RematchPlaces
import daio7771.everytunnel.chapter2.level4.core.Ch2L4RematchRules
import daio7771.everytunnel.chapter2.level4.core.Ch2L4ScareScript
import daio7771.everytunnel.chapter2.level4.core.Ch2L4State
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Tasks
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Walk
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2GuardScene
import daio7771.everytunnel.chapter2.platform.Ch2Items
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.core.cutscene.Cutscene
import daio7771.everytunnel.common.core.cutscene.Local
import daio7771.everytunnel.common.core.cutscene.SceneFrame
import daio7771.everytunnel.common.core.cutscene.Timeline
import daio7771.everytunnel.common.core.level.Position
import daio7771.everytunnel.common.platform.DeathHooks
import daio7771.everytunnel.common.platform.ModSounds
import daio7771.everytunnel.common.platform.TickProfiler
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.player.AttackEntityCallback
import net.fabricmc.fabric.api.event.player.UseBlockCallback
import net.minecraft.block.Block
import net.minecraft.block.Blocks
import net.minecraft.entity.ItemEntity
import net.minecraft.item.Item
import net.minecraft.item.ItemStack
import net.minecraft.particle.BlockStateParticleEffect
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
import net.minecraft.util.ActionResult
import net.minecraft.util.hit.HitResult
import net.minecraft.util.math.BlockPos
import net.minecraft.util.math.Box
import net.minecraft.util.math.Vec3d
import net.minecraft.world.RaycastContext
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * The director's return on Dock 2 (the level's Phase 5b), after the crane has knocked him down ([Ch2L4Director]):
 *
 * 1. His body goes from under the crane while the player is not looking, leaving a trail towards the offices ([Ch2L4Tasks.BODY_GONE]).
 * 2. At the top of the stairs the lights go out and the office's side door bangs ([scare]); a moment later he is in the doorway, lunging in, in a short skippable
 *    cinematic through the player's own eyes ([Ch2L4ScareScript]). The bunker's gate shuts and the checkpoint `rematch` is taken.
 * 3. The fight ([Ch2L4RematchBrain]): he has a wrench; a hit takes half of the player's maximum health, which does not come back, so the second kills (and the
 *    fight starts again on the dock, without the scare). An extinguisher off the dock's walls blinds him; only then, and only at his back, does the pipe hurt him. Recovering, he whips round to face the player. The
 *    [Ch2L4Props.EXTINGUISHERS] of them are part of the map: there from the level's start, to be taken only now, and a spent one does not come back. With all of them spent
 *    and him still standing the fight starts again from its checkpoint ([outOfExtinguishers]), as it does after a death, with everything in its place. The pipe lies on the
 *    dock from the start too ([layPipe]). Nothing appears before the player's eyes.
 * 4. Beaten, he dies in a short skippable scene ([Ch2L4FallScript]), staged where there is room for it ([Ch2L4Deaths]): the bunker opens again and the checkpoint `director_dead` is taken.
 *
 * Server thread only. Hits are not saved: a death starts the fight whole again.
 */
object Ch2L4Rematch {

    private val data get() = Ch2L4DataLoader.data
    private val rules: Ch2L4RematchRules get() = data.level.rematch

    /** The lights that go out for the scare: this far round the player, and up to the dock's ceiling. */
    private const val DARK_REACH = 14
    private const val DARK_HEIGHT = 15

    /** How far (blocks) from his body before it can go unseen, and how far it goes even if looked towards. */
    private const val BODY_AWAY = 7.0
    private const val BODY_FAR = 24.0

    private const val EXTINGUISHER_BLOCK = "fire_extinguisher"
    private const val LAMP_BLOCK = "fluorescent_light"

    private enum class Stage { SCARE, FIGHT, DYING }

    private class Run(val player: UUID, var stage: Stage, var since: Long) {
        val brain = Ch2L4RematchBrain(Ch2L4DataLoader.data.level.rematch)
        var wounded = false
        var deathbed: Ch2L4Bodies.Place? = null
        var appeared = false
    }

    /** The lamps the scare has put out, to put back. */
    private val dark = ArrayList<BlockPos>()

    private var run: Run? = null

    /** The death's cinematic: the player is held, its end (played through or skipped) is [finish]. */
    val DEATH_SCENE = Ch2L2GuardScene(
        "director_fall", ::timeline, onSkip = { server, player -> finish(server, player) },
        idPrefix = "ch2l4_",
        ticks = { tick -> TickProfiler.endServerTick.register { server -> tick(server) } },
        restarts = { drop -> Ch2L4.onStart { player, _ -> drop(player) } },
    )

    /** The scare's cinematic; its end (played through or skipped) is [beginFight]. */
    val SCARE_SCENE = Ch2L2GuardScene(
        "director_scare", ::scareTimeline, onSkip = { server, player -> beginFight(server, player) },
        idPrefix = "ch2l4_",
        ticks = { tick -> TickProfiler.endServerTick.register { server -> tick(server) } },
        restarts = { drop -> Ch2L4.onStart { player, _ -> drop(player) } },
    )

    private fun scareTimeline(e: DoubleArray): Timeline =
        if (e.size < 3) Timeline(Cutscene(emptyList(), 1, 1), emptyList(), emptyList()) else Ch2L4ScareScript.timeline(Local(e[0], e[1], e[2]))

    private fun timeline(e: DoubleArray): Timeline {
        fun at(i: Int) = e.getOrElse(i) { 0.0 }
        if (e.size < 9) return Timeline(Cutscene(emptyList(), 1, 1), emptyList(), emptyList())
        return Ch2L4FallScript.timeline(Local(at(0), at(1), at(2)), Local(at(3), at(4), at(5)), Local(at(6), at(7), at(8)))
    }

    fun register() {
        DEATH_SCENE.register()
        SCARE_SCENE.register()
        TickProfiler.endServerTick.register(::tick)
        AttackEntityCallback.EVENT.register { player, world, _, entity, _ ->
            if (!world.isClient && player is ServerPlayerEntity && entity is DockDirectorEntity) blow(player)
            ActionResult.PASS
        }
        UseBlockCallback.EVENT.register { player, world, _, hit ->
            if (world.isClient || player !is ServerPlayerEntity || !takeExtinguisher(player, hit.blockPos)) ActionResult.PASS else ActionResult.SUCCESS
        }
        // Arriving, a death, CONTINUE: the three on their walls again, whatever the level's state.
        Ch2L4.onStart { player, _ -> Ch2L4.levelWorld(player.server)?.let { hangExtinguishers(it) } }
        ServerLifecycleEvents.SERVER_STOPPED.register {
            run = null
            dark.clear()
        }
    }

    // --- where things are ------------------------------------------------------------------------------

    private fun point(id: String) = data.anchors.point(id)

    /** The blocks of the dock's extinguishers. */
    private fun extinguishers(): List<BlockPos> =
        (1..Ch2L4Props.EXTINGUISHERS).mapNotNull { n -> point(Ch2L4Props.extinguisher(n))?.position?.let { BlockPos.ofFloored(it.x, it.y, it.z) } }

    private fun isExtinguisher(world: ServerWorld, pos: BlockPos) = Registries.BLOCK.getId(world.getBlockState(pos).block).path == EXTINGUISHER_BLOCK

    private fun counter(player: ServerPlayerEntity, key: String) = Ch2Progress.ch2L4Counters(player)[key] ?: 0

    private fun set(player: ServerPlayerEntity, key: String, value: Int) = Ch2Progress.setCh2L4Counter(player, key, value)

    private fun now(server: MinecraftServer): Long = server.ticks.toLong()

    private fun say(player: ServerPlayerEntity, key: String, vararg args: Any) =
        player.sendMessage(Text.translatable("every_tunnel.ch2.l4.rematch.$key", *args), true)

    private fun sound(world: ServerWorld, at: BlockPos, event: SoundEvent, volume: Float = 2f, pitch: Float = 1f) =
        world.playSound(null, at, event, SoundCategory.HOSTILE, volume, pitch)

    // --- the level starting --------------------------------------------------------------------------

    /** The level has started for [player] with the director already knocked down (a death, CONTINUE, arriving): [Ch2L4Director] hands over here. */
    fun startedFor(player: ServerPlayerEntity, world: ServerWorld) {
        run = null
        relight(world)
        removeWeapons(player, world)
        when {
            counter(player, Ch2L4Tasks.REMATCH) == Ch2L4Tasks.REMATCH_WON -> {
                val at = point(Ch2L4Props.REMATCH_DIRECTOR) ?: return
                val place = Ch2L4Bodies.find(at.position, at.yaw, Ch2L4Bodies.DIRECTOR_DEATH, Ch2L4Solids.of(world)) ?: Ch2L4Bodies.Place(at.position, at.yaw)
                Ch2L4Director.spawnDirector(world, place.at, place.yaw)
                Ch2L4Director.entity(player.server)?.run { arm(); lieDead() }
            }
            counter(player, Ch2L4Tasks.REMATCH) == Ch2L4Tasks.REMATCH_ON -> fight(player, world)
            counter(player, Ch2L4Tasks.BODY_GONE) == 0 -> Ch2L4Director.placeDown(player, world)
        }
    }

    /** Whatever of the return is left, gone (the scene's reset). */
    fun forget() {
        run = null
    }

    // --- the body and the scare ------------------------------------------------------------------------

    private fun waiting(player: ServerPlayerEntity) {
        val server = player.server
        val stairs = point(Ch2L4Props.STAIRS_TOP)?.position ?: return
        if (counter(player, Ch2L4Tasks.BODY_GONE) == 0) {
            val body = Ch2L4Director.entity(server)
            if (body != null) {
                val to = body.pos.subtract(player.pos)
                val distance = to.length()
                val looked = distance > 0.1 && player.rotationVector.dotProduct(to.normalize()) > 0.2
                if (distance > BODY_FAR || (distance > BODY_AWAY && !looked)) {
                    body.discard()
                    set(player, Ch2L4Tasks.BODY_GONE, 1)
                    Ch2L4.levelWorld(server)?.let { Ch2L4Dock.syncProps(player, it) }
                    EveryTunnel.LOGGER.info("Chapter 2 Level 4: the director's body is gone")
                }
            }
        }
        if (player.isAlive && Ch2L4RematchPlaces.atTheStairs(Position(player.x, player.y, player.z), stairs)) scare(player)
    }

    /** The lights go out and the side door bangs; a moment later he is there ([appear]). */
    private fun scare(player: ServerPlayerEntity) {
        val server = player.server
        val world = Ch2L4.levelWorld(server) ?: return
        val door = point(Ch2L4Props.SCARE_DOOR)?.position ?: return
        set(player, Ch2L4Tasks.BODY_GONE, 1)
        set(player, Ch2L4Tasks.REMATCH, Ch2L4Tasks.REMATCH_ON)
        set(player, Ch2L4Tasks.BUNKER_OPEN, 0)
        Ch2L4Dock.syncProps(player, world)
        Ch2L4.takeCheckpoint(player, "rematch")
        val me = Run(player.uuid, Stage.SCARE, now(server))
        run = me
        blackout(world, player.blockPos)
        sound(world, BlockPos.ofFloored(door.x, door.y + 1.0, door.z), Ch2Sounds.CH2L4_DOOR_BURST, 3f)
        EveryTunnel.LOGGER.info("Chapter 2 Level 4: the director comes back for {}", player.gameProfile.name)
    }

    /** He bursts in through the side door: from here on the camera is the scene's. */
    private fun appear(player: ServerPlayerEntity, world: ServerWorld, me: Run) {
        val server = player.server
        val door = point(Ch2L4Props.SCARE_DOOR)?.position ?: return
        me.appeared = true
        me.since = now(server)
        relight(world)
        val spot = Ch2L4RematchPlaces.scareSpot(door)
        Ch2L4Director.entity(server)?.discard()
        Ch2L4Director.spawnDirector(world, spot.at, spot.yaw)
        val boss = Ch2L4Director.entity(server)
        boss?.arm()
        boss?.drive(null, 0.0, DockDirectorEntity.Anim.LUNGE, null)
        lookAt(player, Ch2L4RematchPlaces.scarePlayer(Position(player.x, player.y, player.z), spot.at), spot.at)
        prepare(player, world)
        val at = BlockPos.ofFloored(spot.at.x, spot.at.y + 1.0, spot.at.z)
        sound(world, at, Ch2Sounds.CH2L4_SCREAMER, 3f)
        world.spawnParticles(ParticleTypes.POOF, spot.at.x + 0.5, spot.at.y + 1.2, spot.at.z, 30, 0.3, 0.9, 0.8, 0.05)
        val frame = SceneFrame(player.x, player.y, player.z, Ch2L4Walk.yawOf(spot.at.x - player.x, spot.at.z - player.z).toDouble())
        if (!SCARE_SCENE.start(player, frame, numbers(frame, spot.at))) beginFight(server, player)
    }

    /** [places] in [frame], three numbers each, as the scenes send them to the client. */
    private fun numbers(frame: SceneFrame, vararg places: Position): DoubleArray =
        places.flatMap { p -> frame.toLocal(p).let { listOf(it.forward, it.right, it.up) } }.toDoubleArray()

    private fun blackout(world: ServerWorld, centre: BlockPos) {
        relight(world)
        for (pos in BlockPos.iterate(centre.add(-DARK_REACH, -2, -DARK_REACH), centre.add(DARK_REACH, DARK_HEIGHT, DARK_REACH))) {
            val state = world.getBlockState(pos)
            if (!state.contains(Properties.LIT) || !state.get(Properties.LIT) || Registries.BLOCK.getId(state.block).path != LAMP_BLOCK) continue
            dark += pos.toImmutable()
            world.setBlockState(pos, state.with(Properties.LIT, false), Block.NOTIFY_LISTENERS)
        }
    }

    private fun relight(world: ServerWorld) {
        for (pos in dark) {
            val state = world.getBlockState(pos)
            if (state.contains(Properties.LIT)) world.setBlockState(pos, state.with(Properties.LIT, true), Block.NOTIFY_LISTENERS)
        }
        dark.clear()
    }

    /** Stands [player] at [from] looking at his face at [spot]. */
    private fun lookAt(player: ServerPlayerEntity, from: Position, spot: Position) {
        val dx = spot.x - from.x
        val dz = spot.z - from.z
        val yaw = Ch2L4Walk.yawOf(dx, dz)
        val pitch = Math.toDegrees(-atan2(spot.y + Ch2L4ScareScript.AIM_HEIGHT - (from.y + player.standingEyeHeight), hypot(dx, dz))).toFloat()
        player.networkHandler.requestTeleport(from.x, from.y, from.z, yaw, pitch)
    }

    // --- the fight ------------------------------------------------------------------------------------

    /** The fight begins on the dock (after a death, CONTINUE, or the debug command): no scare; [message] is what the player is told. */
    private fun fight(player: ServerPlayerEntity, world: ServerWorld, message: String = "start") {
        val at = point(Ch2L4Props.REMATCH_DIRECTOR) ?: return
        Ch2L4Director.entity(player.server)?.discard()
        Ch2L4Director.spawnDirector(world, at.position, at.yaw)
        Ch2L4Director.entity(player.server)?.arm()
        val me = Run(player.uuid, Stage.FIGHT, now(player.server))
        me.brain.begin(now(player.server))
        run = me
        prepare(player, world)
        say(player, message)
        EveryTunnel.LOGGER.info("Chapter 2 Level 4: {} fights the director on Dock 2", player.gameProfile.name)
    }

    /** The player whole again, the weapons in their places. Never while the player looks: behind the scare's black, a death's or a restart's. */
    private fun prepare(player: ServerPlayerEntity, world: ServerWorld) {
        player.health = player.maxHealth
        removeWeapons(player, world)
        hangExtinguishers(world)
        layPipe(world)
        loose(world, Ch2Items.DIRECTOR_PIPE).forEach { it.setToDefaultPickupDelay() }
    }

    private fun tick(server: MinecraftServer) {
        val me = run
        if (me == null) {
            if (server.ticks % 2 != 0) return
            val player = server.playerManager.playerList.firstOrNull { Ch2L4.active(it) } ?: return
            if (server.ticks % 20 == 0) pipeWaits(player)
            // A player on the death screen is not back yet: the level's restart starts the fight again.
            if (Ch2L4.state(player) != Ch2L4State.DIRECTOR || counter(player, Ch2L4Tasks.DIRECTOR_DOWN) == 0 || DeathHooks.isDying(player)) return
            when (counter(player, Ch2L4Tasks.REMATCH)) {
                0 -> waiting(player)
                Ch2L4Tasks.REMATCH_ON -> if (player.isAlive) Ch2L4.levelWorld(server)?.let { fight(player, it) }
            }
            return
        }
        val player = server.playerManager.getPlayer(me.player)
        val world = Ch2L4.levelWorld(server)
        if (player == null || world == null || !Ch2L4.active(player)) {
            run = null
            return
        }
        val t = now(server)
        when (me.stage) {
            Stage.SCARE -> scareTick(player, world, me, t)
            Stage.FIGHT -> fightTick(player, world, me, t)
            Stage.DYING -> dyingTick(player, world, me, (t - me.since).toInt())
        }
    }

    private fun scareTick(player: ServerPlayerEntity, world: ServerWorld, me: Run, t: Long) {
        val age = (t - me.since).toInt()
        if (!me.appeared) {
            if (age >= Ch2L4ScareScript.DARK_TICKS) appear(player, world, me)
            return
        }
        val boss = Ch2L4Director.entity(player.server) ?: run { run = null; return }
        if (age == Ch2L4ScareScript.LINE_TICK) sound(world, boss.blockPos, Ch2Sounds.CH2L4_REMATCH_RETURN, 2.5f)
        if (age > Ch2L4ScareScript.TOTAL) beginFight(player.server, player)
    }

    /** The scare is over: he comes at the player. Safe to call twice. */
    private fun beginFight(server: MinecraftServer, player: ServerPlayerEntity) {
        val me = run ?: return
        if (me.stage != Stage.SCARE || me.player != player.uuid || !me.appeared) return
        me.stage = Stage.FIGHT
        me.since = now(server)
        me.brain.begin(now(server))
        say(player, "start")
    }

    private fun fightTick(player: ServerPlayerEntity, world: ServerWorld, me: Run, t: Long) {
        if (!player.isAlive || DeathHooks.isDying(player)) return
        val boss = Ch2L4Director.entity(player.server) ?: run {
            val at = point(Ch2L4Props.REMATCH_DIRECTOR) ?: return
            Ch2L4Director.spawnDirector(world, at.position, at.yaw)
            Ch2L4Director.entity(player.server)?.arm()
            return
        }
        val here = Position(player.x, player.y, player.z)
        val distance = hypot(player.x - boss.x, player.z - boss.z)
        val decision = me.brain.tick(t, distance, boss.canSee(player) && Math.abs(player.y - boss.y) < 2.2)
        val anim = when (decision.state) {
            Ch2L4RematchBrain.State.BLINDED -> DockDirectorEntity.Anim.BLINDED
            Ch2L4RematchBrain.State.WINDUP -> DockDirectorEntity.Anim.SWING
            Ch2L4RematchBrain.State.CHASE -> DockDirectorEntity.Anim.WALK
            else -> DockDirectorEntity.Anim.IDLE
        }
        boss.drive(
            target = here.takeIf { decision.moves },
            speed = rules.chaseSpeed,
            pose = anim,
            look = here.takeIf { decision.state != Ch2L4RematchBrain.State.BLINDED },
            // Recovering (from the blast or from a swing) he whips round: nobody stays at his back.
            quickTurn = decision.state == Ch2L4RematchBrain.State.RECOVER,
        )
        // Blinded he does not turn at all, so that there is a back to get to.
        if (decision.state == Ch2L4RematchBrain.State.BLINDED) boss.faceTowards(boss.bodyYaw)
        if (decision.swingStarted) sound(world, boss.blockPos, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.6f, 0.6f)
        if (decision.strikes) wrench(player, world, me)
        if (run !== me) return
        // Nothing gives the lost half back during the fight.
        if (me.wounded && player.health > player.maxHealth / 2f) player.health = player.maxHealth / 2f
        if (me.wounded) player.absorptionAmount = 0f
        if (t % 10 == 0L) supply(player, world, me)
    }

    private fun wrench(player: ServerPlayerEntity, world: ServerWorld, me: Run) {
        sound(world, player.blockPos, ModSounds.WRENCH_HIT, 1.5f, 0.8f)
        if (player.isCreative || player.isSpectator) return
        if (!me.wounded) {
            me.wounded = true
            // A tiny hurt first, for the screen's jolt and the player's cry; then the half.
            player.damage(world.damageSources.generic(), 0.5f)
            player.health = player.maxHealth / 2f
            say(player, "wounded")
            return
        }
        run = null
        DeathHooks.die(player, "${DeathHooks.TRAP_PREFIX}director_wrench")
    }

    /** What the fight needs is never lost: a dropped weapon does not vanish, a pipe gone for good lies in its place again (when nobody looks), and without extinguishers it starts again. */
    private fun supply(player: ServerPlayerEntity, world: ServerWorld, me: Run) {
        val pipes = loose(world, Ch2Items.DIRECTOR_PIPE)
        val cans = loose(world, Ch2Items.HAND_EXTINGUISHER)
        (pipes + cans).forEach {
            it.setNeverDespawn()
            // One that waited for the fight can be taken by now.
            if (it.age > 60 && it.cannotPickup()) it.setToDefaultPickupDelay()
        }
        if (!has(player, Ch2Items.DIRECTOR_PIPE) && pipes.isEmpty() && unseen(player, world, point(Ch2L4Props.PIPE)?.position)) {
            layPipe(world)
            loose(world, Ch2Items.DIRECTOR_PIPE).forEach { it.setToDefaultPickupDelay() }
        }
        val left = cans.isNotEmpty() || has(player, Ch2Items.HAND_EXTINGUISHER) || extinguishers().any { isExtinguisher(world, it) }
        if (!left && me.brain.state != Ch2L4RematchBrain.State.BLINDED) outOfExtinguishers(player, world)
    }

    /** Every blast is spent and he still stands: he cannot be beaten any more, so the fight starts again from its checkpoint, out of black, and says so. */
    private fun outOfExtinguishers(player: ServerPlayerEntity, world: ServerWorld) {
        EveryTunnel.LOGGER.info("Chapter 2 Level 4: {} has no extinguisher left, the fight starts again", player.gameProfile.name)
        DeathHooks.sendFade(player, 1f, 0f)
        Ch2L4.moveTo(player, Ch2L4Props.REMATCH_PLAYER)
        fight(player, world, message = "spent")
        DeathHooks.sendFade(player, 0f, RESTART_FADE_SECONDS)
        player.sendMessage(Text.translatable("every_tunnel.ch2.l4.rematch.spent"), false)
    }

    private const val RESTART_FADE_SECONDS = 2f

    // --- the weapons ------------------------------------------------------------------------------------

    private fun has(player: ServerPlayerEntity, item: Item): Boolean =
        player.currentScreenHandler.cursorStack.isOf(item) || (0 until player.inventory.size()).any { player.inventory.getStack(it).isOf(item) }

    /** Both docks, and round them. */
    private fun area(world: ServerWorld): Box? = point(Ch2L4Props.PIPE)?.position?.let { Box(it.x, it.y, it.z, it.x, it.y, it.z).expand(56.0, 16.0, 44.0) }

    private fun loose(world: ServerWorld, item: Item): List<ItemEntity> {
        val box = area(world) ?: return emptyList()
        return world.getEntitiesByClass(ItemEntity::class.java, box) { it.stack.isOf(item) }
    }

    private fun removeWeapons(player: ServerPlayerEntity, world: ServerWorld) {
        for (slot in 0 until player.inventory.size()) {
            val stack = player.inventory.getStack(slot)
            if (stack.isOf(Ch2Items.DIRECTOR_PIPE) || stack.isOf(Ch2Items.HAND_EXTINGUISHER)) player.inventory.setStack(slot, ItemStack.EMPTY)
        }
        for (item in listOf(Ch2Items.DIRECTOR_PIPE, Ch2Items.HAND_EXTINGUISHER)) loose(world, item).forEach { it.discard() }
    }

    /** The three on their walls, as the plan has them. */
    private fun hangExtinguishers(world: ServerWorld) {
        for (pos in extinguishers()) {
            val want = Ch2L4Build.planState(pos) ?: continue
            if (world.getBlockState(pos) != want) world.setBlockState(pos, want, Block.NOTIFY_LISTENERS)
        }
    }

    /** The pipe on the dock's floor, if none lies there; it cannot be picked up until the fight says so. */
    private fun layPipe(world: ServerWorld) {
        val at = point(Ch2L4Props.PIPE)?.position ?: return
        val lying = loose(world, Ch2Items.DIRECTOR_PIPE)
        lying.drop(1).forEach { it.discard() }
        if (lying.isNotEmpty()) return
        val entity = ItemEntity(world, at.x, at.y + 0.2, at.z, ItemStack(Ch2Items.DIRECTOR_PIPE), 0.0, 0.0, 0.0)
        entity.setNeverDespawn()
        entity.setPickupDelayInfinite()
        world.spawnEntity(entity)
    }

    /** Before the fight the pipe lies there already: put when its place is loaded and the player cannot see it. */
    private fun pipeWaits(player: ServerPlayerEntity) {
        val world = Ch2L4.levelWorld(player.server) ?: return
        val at = point(Ch2L4Props.PIPE)?.position ?: return
        if (player.serverWorld !== world || counter(player, Ch2L4Tasks.REMATCH) != 0 || !world.shouldTickEntity(BlockPos.ofFloored(at.x, at.y, at.z))) return
        val lying = loose(world, Ch2Items.DIRECTOR_PIPE)
        lying.forEach { it.setPickupDelayInfinite() }
        if (lying.isEmpty() && unseen(player, world, at)) layPipe(world)
    }

    /** [player] cannot see the floor at [at]: behind them, or something is in the way. */
    private fun unseen(player: ServerPlayerEntity, world: ServerWorld, at: Position?): Boolean {
        val to = Vec3d(at?.x ?: return false, at.y + 0.4, at.z)
        val eyes = player.eyePos
        val way = to.subtract(eyes)
        if (way.length() < 3.0) return false
        if (player.rotationVector.dotProduct(way.normalize()) < 0.0) return true
        return world.raycast(RaycastContext(eyes, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player)).type != HitResult.Type.MISS
    }

    /** One of the wall's extinguishers was used: taken during the fight, else the player is told it is not needed yet. False if [pos] is not one. */
    private fun takeExtinguisher(player: ServerPlayerEntity, pos: BlockPos): Boolean {
        val world = player.serverWorld
        if (!Ch2L4.active(player) || world.registryKey.value.toString() != data.anchors.dimension || pos !in extinguishers() || !isExtinguisher(world, pos)) return false
        val me = run
        when {
            me == null || me.player != player.uuid || me.stage != Stage.FIGHT -> say(player, "extinguisher_later")
            has(player, Ch2Items.HAND_EXTINGUISHER) -> say(player, "extinguisher_one")
            player.inventory.insertStack(ItemStack(Ch2Items.HAND_EXTINGUISHER)) -> {
                world.setBlockState(pos, Blocks.AIR.defaultState, Block.NOTIFY_LISTENERS)
                sound(world, pos, SoundEvents.ITEM_ARMOR_EQUIP_IRON, 1f, 0.8f)
            }
        }
        return true
    }

    /** A blast of the held extinguisher. */
    fun spray(player: ServerPlayerEntity, stack: ItemStack) {
        val me = run
        val world = player.serverWorld
        if (player.itemCooldownManager.isCoolingDown(stack.item)) return
        player.itemCooldownManager.set(stack.item, 20)
        val eyes = player.eyePos
        val look = player.rotationVector
        sound(world, player.blockPos, Ch2Sounds.CH2L4_SPRAY, 1.5f)
        for (step in 1..5) {
            val p = eyes.add(look.multiply(step * 0.8))
            world.spawnParticles(ParticleTypes.CLOUD, p.x, p.y - 0.2, p.z, 4 + step, 0.08 * step, 0.08 * step, 0.08 * step, 0.02)
        }
        val boss = Ch2L4Director.entity(player.server)
        if (me != null && me.player == player.uuid && me.stage == Stage.FIGHT && boss != null && player.canSee(boss) &&
            Ch2L4RematchPlaces.sprayReaches(rules, Position(eyes.x, eyes.y, eyes.z), Position(look.x, look.y, look.z), Position(boss.x, boss.y + 1.3, boss.z)) &&
            me.brain.blind(now(player.server))
        ) {
            boss.drive(null, 0.0, DockDirectorEntity.Anim.BLINDED, null)
            sound(world, boss.blockPos, Ch2Sounds.CH2L4_REMATCH_BLIND, 2.5f)
            player.sendMessage(Text.translatable("every_tunnel.ch2.l4.director.say.blind"), true)
        }
        stack.damage += 1
        if (stack.damage >= rules.charges) {
            stack.decrement(1)
            say(player, "empty")
        }
    }

    /** A blow of the pipe on him. */
    private fun blow(player: ServerPlayerEntity) {
        val me = run ?: return
        if (me.player != player.uuid || me.stage != Stage.FIGHT || !player.mainHandStack.isOf(Ch2Items.DIRECTOR_PIPE)) return
        val boss = Ch2L4Director.entity(player.server) ?: return
        val world = player.serverWorld
        val behind = Ch2L4RematchPlaces.atHisBack(
            Position(boss.x, boss.y, boss.z), boss.bodyYaw, Position(player.x, player.y, player.z), rules.backAngle,
        )
        when (me.brain.struck(now(player.server), behind)) {
            Ch2L4RematchBrain.Blow.NOT_BLINDED -> {
                sound(world, boss.blockPos, Ch2Sounds.CH2L4_CHAIN_RATTLE, 0.6f, 1.6f)
                say(player, "blocked")
            }
            Ch2L4RematchBrain.Blow.FROM_THE_FRONT -> {
                sound(world, boss.blockPos, Ch2Sounds.CH2L4_CHAIN_RATTLE, 0.6f, 1.6f)
                say(player, "front")
            }
            Ch2L4RematchBrain.Blow.TOO_SOON -> Unit
            Ch2L4RematchBrain.Blow.LANDED -> {
                struckEffects(world, boss)
                say(player, "hit", me.brain.hits, rules.hits)
            }
            Ch2L4RematchBrain.Blow.FINISHED -> {
                struckEffects(world, boss)
                die(player, world, me, boss)
            }
        }
    }

    private fun struckEffects(world: ServerWorld, boss: DockDirectorEntity) {
        sound(world, boss.blockPos, ModSounds.WRENCH_HIT, 1.5f, 1.1f)
        world.spawnParticles(ParticleTypes.CRIT, boss.x, boss.y + 1.4, boss.z, 14, 0.25, 0.4, 0.25, 0.25)
    }

    // --- his death -------------------------------------------------------------------------------------

    private fun die(player: ServerPlayerEntity, world: ServerWorld, me: Run, boss: DockDirectorEntity) {
        me.stage = Stage.DYING
        me.since = now(player.server)
        removeWeapons(player, world)
        val stairs = point(Ch2L4Props.STAIRS_TOP)?.position ?: Position(boss.x, boss.y, boss.z)
        val eyes = Position(player.x, player.eyeY, player.z)
        val stage = Ch2L4Deaths.director(Position(boss.x, boss.y, boss.z), stairs, eyes, Ch2L4Solids.of(world))
        me.deathbed = stage.place
        boss.placeAt(stage.place.at, stage.place.yaw)
        boss.drive(null, 0.0, DockDirectorEntity.Anim.KNEEL, null)
        val frame = SceneFrame(player.x, player.y, player.z, Ch2L4Walk.yawOf(boss.x - player.x, boss.z - player.z).toDouble())
        if (!DEATH_SCENE.start(player, frame, numbers(frame, stage.aim, stage.cameras[0], stage.cameras[1]))) finish(player.server, player)
    }

    private fun dyingTick(player: ServerPlayerEntity, world: ServerWorld, me: Run, age: Int) {
        val boss = Ch2L4Director.entity(player.server)
        if (boss != null) when (age) {
            Ch2L4FallScript.KNEEL_TICKS -> boss.anim = DockDirectorEntity.Anim.KNEEL_IDLE
            Ch2L4FallScript.MASK_TICK -> {
                boss.shatterMask()
                sound(world, boss.blockPos, SoundEvents.BLOCK_GLASS_BREAK, 2f, 0.6f)
                sound(world, boss.blockPos, ModSounds.WRENCH_HIT, 1f, 1.6f)
                world.spawnParticles(BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.QUARTZ_BLOCK.defaultState), boss.x, boss.y + 1.4, boss.z, 24, 0.2, 0.2, 0.2, 0.08)
            }
            Ch2L4FallScript.LINE_TICK -> sound(world, boss.blockPos, Ch2Sounds.CH2L4_REMATCH_LAST, 3f)
            Ch2L4FallScript.POINT_TICK -> boss.anim = DockDirectorEntity.Anim.POINT
            Ch2L4FallScript.FALL_TICK -> boss.anim = DockDirectorEntity.Anim.FALL
        }
        if (age > Ch2L4FallScript.TOTAL) finish(player.server, player)
    }

    /** He is dead: the way down is open again and the level saves it. Safe to call twice. */
    private fun finish(server: MinecraftServer, player: ServerPlayerEntity) {
        val me = run ?: return
        if (me.stage != Stage.DYING || me.player != player.uuid) return
        run = null
        val world = Ch2L4.levelWorld(server) ?: return
        Ch2L4Director.entity(server)?.run {
            me.deathbed?.let { placeAt(it.at, it.yaw) }
            lieDead()
        }
        set(player, Ch2L4Tasks.REMATCH, Ch2L4Tasks.REMATCH_WON)
        set(player, Ch2L4Tasks.BUNKER_OPEN, 1)
        Ch2L4Dock.syncProps(player, world)
        player.health = player.maxHealth
        Ch2L4.takeCheckpoint(player, "director_dead")
        player.sendMessage(Text.translatable("every_tunnel.ch2.l4.director.bunker_open"), false)
        EveryTunnel.LOGGER.info("Chapter 2 Level 4: {} kills the director", player.gameProfile.name)
    }

    // --- debug ------------------------------------------------------------------------------------------

    /** `/et ch2 l4 scene director_death`: he dies now, if the fight is on. */
    fun debugKill(player: ServerPlayerEntity): String? {
        val me = run?.takeIf { it.player == player.uuid && it.stage == Stage.FIGHT } ?: return "The fight is not on."
        val boss = Ch2L4Director.entity(player.server) ?: return "He is not there."
        die(player, player.serverWorld, me, boss)
        return null
    }

    /** `/et ch2 l4 director rematch`: straight into the fight on Dock 2. */
    fun debugStart(player: ServerPlayerEntity): String? {
        val world = Ch2L4.levelWorld(player.server) ?: return "The level is not built."
        val at = point(Ch2L4Props.REMATCH_PLAYER) ?: return "The map has no rematch anchors: build it again."
        for ((key, value) in listOf(Ch2L4Tasks.DIRECTOR_DOWN to 1, Ch2L4Tasks.BODY_GONE to 1, Ch2L4Tasks.REMATCH to Ch2L4Tasks.REMATCH_ON, Ch2L4Tasks.BUNKER_OPEN to 0)) {
            set(player, key, value)
        }
        Ch2L4Dock.syncProps(player, world)
        player.teleport(world, at.position.x, at.position.y, at.position.z, at.yaw, 0f)
        Ch2L4.takeCheckpoint(player, "rematch")
        fight(player, world)
        return null
    }
}
