package daio7771.everytunnel.chapter2.level4.platform

import daio7771.everytunnel.chapter2.level1.core.Ch2L1Pose
import daio7771.everytunnel.chapter2.level1.core.Ch2L1Skins
import daio7771.everytunnel.chapter2.level1.platform.FactoryNpcEntity
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2GuardScene
import daio7771.everytunnel.chapter2.level4.core.Ch2L4ExitScript
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Props
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Tasks
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Walk
import daio7771.everytunnel.chapter2.platform.Ch2Entities
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.core.cutscene.Local
import daio7771.everytunnel.common.core.cutscene.SceneFrame
import daio7771.everytunnel.common.platform.DeathHooks
import daio7771.everytunnel.common.platform.TickProfiler
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.entity.Entity
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.sound.SoundCategory
import net.minecraft.sound.SoundEvent
import net.minecraft.sound.SoundEvents
import net.minecraft.util.Util
import net.minecraft.util.math.BlockPos
import net.minecraft.util.math.Position
import net.minecraft.util.math.Vec3d
import java.util.UUID

/**
 * The first part of the game's ending, on the server: once Pale Man 14 is dead ([begin]) the player is stood before dock 1's garage door,
 * the dawn is set, the police, Rowan and two patrol cars are put in the yard, and [Ch2L4ExitScript]'s scene plays while they act it out
 * (the shutter rolling up row by row, the cuffs, the walk to the car, the car driving off). It ends, watched or skipped (by holding the
 * jump key), with the player out in the yard at the checkpoint `cp_exit`. Leaving or restarting the level before that plays it again.
 */
object Ch2L4Exit {

    private const val GARAGE = "garage_door"
    private const val NIGHT = "garage_night"
    private const val CHECKPOINT = "cp_exit"

    /** Ticks under black, with everyone in place, before the scene starts. */
    private const val SETTLE = 10

    /** The hour the sun is about to come up. */
    private const val DAWN = 23_050L

    private val script = Ch2L4ExitScript

    val SCENE = Ch2L2GuardScene(
        "exit", { script.timeline() },
        idPrefix = "ch2l4_",
        ticks = { tick -> TickProfiler.endServerTick.register { server -> tick(server) } },
        restarts = { drop -> Ch2L4.onStart { player, _ -> drop(player) } },
    ) { server, player -> finish(server, player) }

    private class Run(val player: UUID) {
        /** Ticks waiting (for the boss's scene to be over, then under black); the scene's own tick once it plays. */
        var waited = 0
        var age = 0
        var playing = false
        var startedMs = 0L
        lateinit var frame: SceneFrame
        var rowan: FactoryNpcEntity? = null
        var officer: FactoryNpcEntity? = null
        var watcher: FactoryNpcEntity? = null
        var car: PoliceCarEntity? = null
        var otherCar: PoliceCarEntity? = null

        fun actors(): List<Entity> = listOfNotNull(rowan, officer, watcher, car, otherCar)
    }

    private var run: Run? = null

    fun register() {
        SCENE.register()
        TickProfiler.endServerTick.register(::tick)
        Ch2L4.onStart { player, _ -> started(player) }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ -> if (run?.player == handler.player.uuid) clear() }
        ServerLifecycleEvents.SERVER_STOPPED.register { run = null }
    }

    /** The ending begins for [player] as soon as whatever scene is on is over. */
    fun begin(player: ServerPlayerEntity) {
        clear()
        Ch2Progress.setCh2L4Counter(player, Ch2L4Tasks.ARREST, 0)
        // Saved already: leaving the game in the middle of the scene must come back to it, not to the fight.
        Ch2L4.takeCheckpoint(player, CHECKPOINT)
        run = Run(player.uuid)
    }

    private fun clear() {
        run?.actors()?.forEach { it.discard() }
        run = null
    }

    private fun seen(player: ServerPlayerEntity) = (Ch2Progress.ch2L4Counters(player)[Ch2L4Tasks.ARREST] ?: 0) != 0

    /** The level (re)started: the yard shows only if the ending has been, and if the boss is dead and it has not, it begins. */
    private fun started(player: ServerPlayerEntity) {
        clear()
        val world = Ch2L4.levelWorld(player.server) ?: return
        Ch2L4Build.setGate(world, NIGHT, if (seen(player)) "open" else "shut")
        if (!seen(player) && Ch2Progress.ch2L4Counters(player)[Ch2L4Tasks.BOSS] == Ch2L4Tasks.BOSS_WON) begin(player)
    }

    private fun tick(server: MinecraftServer) {
        val me = run ?: return
        val player = server.playerManager.getPlayer(me.player) ?: return clear()
        val world = Ch2L4.levelWorld(server) ?: return
        if (!player.isAlive) return clear()
        if (me.playing) {
            // The camera, the car and the fade run on the client's clock, which keeps real time: a slow server catches up instead of falling behind.
            val due = ((Util.getMeasuringTimeMs() - me.startedMs) / MS_PER_TICK).toInt().coerceAtMost(script.TOTAL)
            while (me.age < due) {
                me.age++
                act(world, me)
            }
            if (me.age >= script.TOTAL && !SCENE.running) finish(server, player)
            return
        }
        if (Ch2L4Boss.END_SCENE.running) return
        when (me.waited++) {
            0 -> if (!prepare(world, player, me)) finish(server, player)
            SETTLE -> {
                DeathHooks.sendFade(player, 0f, 0f)
                me.playing = true
                me.startedMs = Util.getMeasuringTimeMs()
                if (!SCENE.start(player, me.frame)) finish(server, player)
            }
        }
    }

    /** Under black: the player before the door, the hour, the yard's cast; false if the map has not the scene's place. */
    private fun prepare(world: ServerWorld, player: ServerPlayerEntity, me: Run): Boolean {
        val at = Ch2L4DataLoader.data.anchors.point(Ch2L4Props.EXIT_START) ?: return false
        DeathHooks.sendFade(player, 1f, 0f)
        if (!Ch2L4.moveTo(player, Ch2L4Props.EXIT_START)) return false
        me.frame = SceneFrame(at.position.x, at.position.y, at.position.z, at.yaw.toDouble())
        val overworld = world.server.overworld
        overworld.timeOfDay = overworld.timeOfDay / 24_000L * 24_000L + DAWN
        overworld.setWeather(24_000, 0, false, false)
        // The garage as not yet opened: entering the dock makes the world follow the counters, and the shutter must start down.
        Ch2Progress.setCh2L4Counter(player, Ch2L4Tasks.GARAGE_DOOR, 0)
        Ch2L4Build.setGate(world, GARAGE, "shut")
        Ch2L4Build.setGate(world, NIGHT, "shut")
        // The one that takes him: the client drives it (`client.Ch2L4ExitDrive`), with the camera that watches it go.
        me.car = car(world, me.frame, script.CAR, 0f)?.also { it.drives = true }
        me.otherCar = car(world, me.frame, script.OTHER_CAR, 32f)
        me.rowan = actor(world, me.frame, Ch2L1Skins.ROWAN, script.ROWAN_STANDS, me.frame.yaw.toFloat() + 90f, Ch2L1Pose.HANDS_UP)
        me.officer = actor(world, me.frame, Ch2L1Skins.POLICE_1, script.OFFICER_WAITS, yawTowards(me.frame, script.OFFICER_WAITS, script.ROWAN_STANDS), Ch2L1Pose.POINTING)
        me.watcher = actor(world, me.frame, Ch2L1Skins.POLICE_2, script.WATCHER, yawTowards(me.frame, script.WATCHER, script.ROWAN_STANDS), Ch2L1Pose.NONE)
        return true
    }

    /** What happens at this tick of the scene. */
    private fun act(world: ServerWorld, me: Run) {
        val frame = me.frame
        val car = me.car
        val east = frame.yaw.toFloat() + 90f
        Ch2L4Build.raiseGate(world, GARAGE, script.shutterRows(me.age))
        when (me.age) {
            script.SHUTTER_AT -> {
                Ch2L4Build.setGate(world, NIGHT, "open")
                sound(world, frame, Local(7.0, 0.0, 3.0), Ch2Sounds.CH2L4_EXIT_SHUTTER, 3f)
            }
            script.RADIO_AT, script.RADIO_AGAIN_AT -> sound(world, frame, script.WATCHER, Ch2Sounds.CH2L4_RADIO_STATIC, 0.7f)
            script.APPROACH_AT -> walk(me.officer, frame, script.OFFICER_BEHIND, east, Ch2L1Pose.CUFFING)
            script.TAKE_HANDS_AT -> me.rowan?.direction = standing(east, Ch2L1Pose.CUFFED)
            script.CUFF_AT -> {
                sound(world, frame, script.ROWAN_STANDS, SoundEvents.ITEM_ARMOR_EQUIP_CHAIN, 1f, 1.3f)
                sound(world, frame, script.ROWAN_STANDS, SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE, 0.6f, 1.9f)
            }
            script.ESCORT_AT -> {
                walk(me.rowan, frame, script.PASS, east, Ch2L1Pose.CUFFED, stops = false)
                walk(me.officer, frame, script.OFFICER_AT_PASS, east, Ch2L1Pose.CUFFING, stops = false)
            }
            script.PASS_AT -> {
                walk(me.rowan, frame, script.REAR_DOOR, east, Ch2L1Pose.CUFFED)
                walk(me.officer, frame, script.OFFICER_AT_REAR, east, Ch2L1Pose.CUFFING)
            }
            script.REAR_OPEN_AT -> {
                car?.rearDoor = true
                sound(world, frame, script.REAR_DOOR, SoundEvents.BLOCK_IRON_TRAPDOOR_OPEN, 0.6f, 0.7f)
            }
            script.ROWAN_IN_AT -> {
                me.rowan?.discard()
                me.rowan = null
            }
            script.REAR_SHUT_AT -> {
                car?.rearDoor = false
                sound(world, frame, script.REAR_DOOR, Ch2Sounds.CH2L4_EXIT_CAR_DOOR, 2f)
            }
            script.TO_WHEEL_AT -> walk(me.officer, frame, script.FRONT_DOOR, east, Ch2L1Pose.NONE)
            script.FRONT_OPEN_AT -> car?.frontDoor = true
            script.OFFICER_IN_AT -> {
                me.officer?.discard()
                me.officer = null
            }
            script.FRONT_SHUT_AT -> {
                car?.frontDoor = false
                sound(world, frame, script.FRONT_DOOR, Ch2Sounds.CH2L4_EXIT_CAR_DOOR, 2f, 1.08f)
            }
        }
    }

    /** The scene's end, watched or skipped: the yard empty, the way out open, the player out in it. Safe to call twice. */
    private fun finish(server: MinecraftServer, player: ServerPlayerEntity) {
        val me = run ?: return
        if (me.player != player.uuid) return
        clear()
        val world = Ch2L4.levelWorld(server) ?: return
        Ch2Progress.setCh2L4Counter(player, Ch2L4Tasks.ARREST, 1)
        Ch2Progress.setCh2L4Counter(player, Ch2L4Tasks.GARAGE_DOOR, 1)
        Ch2L4Build.setGate(world, GARAGE, "open")
        Ch2L4Build.setGate(world, NIGHT, "open")
        Ch2L4.moveTo(player, Ch2L4Props.EXIT_YARD)
        Ch2L4.takeCheckpoint(player, CHECKPOINT)
        DeathHooks.sendFade(player, 0f, 0f)
        EveryTunnel.LOGGER.info("Chapter 2 Level 4: {} is out of the complex", player.gameProfile.name)
        Ch2L4News.begin(player)
    }

    // --- the cast --------------------------------------------------------------------------------------

    private fun place(frame: SceneFrame, at: Local): Vec3d {
        val (x, y, z) = frame.at(at.forward, at.right, at.up)
        return Vec3d(x, y, z)
    }

    private fun yawTowards(frame: SceneFrame, from: Local, to: Local): Float {
        val a = place(frame, from)
        val b = place(frame, to)
        return Ch2L4Walk.yawOf(b.x - a.x, b.z - a.z)
    }

    private fun actor(world: ServerWorld, frame: SceneFrame, skin: String, at: Local, yaw: Float, pose: Ch2L1Pose): FactoryNpcEntity? =
        Ch2Entities.FACTORY_NPC.create(world)?.also {
            it.skin = skin
            it.group = GROUP
            // Read once, at their first step: a walk at a prisoner's pace.
            it.pace = PACE
            val p = place(frame, at)
            it.refreshPositionAndAngles(p.x, p.y, p.z, yaw, 0f)
            it.bodyYaw = yaw
            it.headYaw = yaw
            it.direction = standing(yaw, pose)
            world.spawnEntity(it)
        }

    private fun standing(face: Float, pose: Ch2L1Pose) = FactoryNpcEntity.Direction().also {
        it.face = face
        it.pose = pose
    }

    private fun walk(who: FactoryNpcEntity?, frame: SceneFrame, to: Local, face: Float, pose: Ch2L1Pose, stops: Boolean = true) {
        who?.direction = standing(face, pose).also {
            it.walkTo = place(frame, to)
            it.stopThere = stops
        }
    }

    private fun car(world: ServerWorld, frame: SceneFrame, at: Local, turn: Float): PoliceCarEntity? = Ch2Entities.POLICE_CAR.create(world)?.also {
        val p = place(frame, at)
        it.refreshPositionAndAngles(p.x, p.y, p.z, frame.yaw.toFloat() + turn, 0f)
        it.lights = true
        world.spawnEntity(it)
    }

    private fun sound(world: ServerWorld, frame: SceneFrame, at: Local, event: SoundEvent, volume: Float, pitch: Float = 1f) {
        val p: Position = place(frame, at)
        world.playSound(null, BlockPos.ofFloored(p), event, SoundCategory.BLOCKS, volume, pitch)
    }

    private const val GROUP = "ch2l4_exit"
    private const val PACE = 0.72
    private const val MS_PER_TICK = 50L
}
