package daio7771.everytunnel.chapter2.level4.platform

import daio7771.everytunnel.chapter2.level4.core.Ch2L4Guide
import daio7771.everytunnel.chapter2.level4.core.Ch2L4HouseRules
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Room
import daio7771.everytunnel.chapter2.level4.core.Ch2L4State
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Tasks
import daio7771.everytunnel.chapter2.level4.core.StopGo
import daio7771.everytunnel.chapter2.platform.Ch2Blocks
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.platform.DeathHooks
import daio7771.everytunnel.common.platform.ModSounds
import daio7771.everytunnel.common.platform.NoteHooks
import daio7771.everytunnel.common.platform.TickProfiler
import net.fabricmc.fabric.api.event.player.UseBlockCallback
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.block.Blocks
import net.minecraft.network.packet.s2c.play.StopSoundS2CPacket
import net.minecraft.particle.ParticleTypes
import net.minecraft.server.MinecraftServer
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.server.world.ServerWorld
import net.minecraft.sound.SoundCategory
import net.minecraft.sound.SoundEvent
import net.minecraft.sound.SoundEvents
import net.minecraft.state.property.Properties
import net.minecraft.state.property.Property
import net.minecraft.text.Text
import net.minecraft.util.ActionResult
import net.minecraft.util.Hand
import net.minecraft.util.math.BlockPos
import net.minecraft.util.math.Vec3d
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Rowan's house under the dock (Phase 5): the rooms, their four traps and the things the player uses there, over the pure rules of
 * `core.Ch2L4House`. The way is fixed (hall, kitchen, dining room, living room, bedroom).
 *
 * - **Kitchen** (gas): walking in shuts the door behind and lets the gas out. The valve has no handwheel: it is in one of the
 *   cupboards. With the wheel the valve can be shut, and then the ventilation clears the room and opens the way on.
 * - **Dining room** (portraits): move while their eyes are shut, freeze when they open; the way goes all round the table.
 * - **Living room** (floor): the whole floor is worn boards over a pit, and gives way at a touch: cross on the furniture.
 * - **Bedroom** (radios): four radios play at once, one far higher than the rest; choosing that one opens the way out, any other kills.
 *
 * A trap that catches the player is a death with its own cause ([DeathHooks.die]): the death screen says what happened and hints at
 * how to get past. What has been done is in the level's counters (saved by no checkpoint inside the house, so a death starts it
 * again); the traps' clocks are only in memory, and start again with the level. Each room is a zone of `anchors.json`; the things are
 * its anchors (`tools/map/chapter2/ch2l4/`).
 */
object Ch2L4House {

    /** One player's traps. */
    private class Run {
        var gasTicks = 0
        var wheelAt = 0
        var eyes: StopGo? = null
        var radios: List<Double>? = null
        var winner = 0
        var radioTicks = 0
        var last: Vec3d? = null
    }

    /** How often (ticks) the doors and props are put right. */
    private const val SYNC_EVERY = 5
    private const val PORTRAITS = 8
    private const val CABINETS = 5
    private const val NOTES = 3
    private const val MOVED = 0.03

    /** How long (ticks, at pitch 1) the radios' note lasts before it is played again. */
    private const val TUNE_TICKS = 32

    /** How far into a room (blocks) the player must be for it to count: past the doorway, their whole body with them. */
    private const val CLEAR = 0.7

    private val runs = HashMap<UUID, Run>()

    private val data get() = Ch2L4DataLoader.data

    fun register() {
        UseBlockCallback.EVENT.register { player, world, hand, hit ->
            if (hand != Hand.MAIN_HAND) return@register ActionResult.PASS
            if (world.registryKey.value.toString() != data.anchors.dimension) return@register ActionResult.PASS
            val action = actionAt(hit.blockPos) ?: return@register ActionResult.PASS
            if (world.isClient) return@register ActionResult.SUCCESS
            val server = player as? ServerPlayerEntity ?: return@register ActionResult.PASS
            val level = world as? ServerWorld ?: return@register ActionResult.PASS
            if (!Ch2L4.active(server) || DeathHooks.isDying(server)) return@register ActionResult.PASS
            action(server, level)
            ActionResult.SUCCESS
        }
        NoteHooks.addSource { player, pos -> noteAt(player, pos) }
        TickProfiler.endServerTick.register(::tick)
        Ch2L4.onStart { player, _ -> restart(player) }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ -> runs.remove(handler.player.uuid) }
    }

    // --- places -----------------------------------------------------------------------------------------

    private fun cell(id: String): BlockPos? = data.anchors.point(id)?.position?.let { BlockPos.ofFloored(it.x, it.y, it.z) }

    /** The player is wholly in [room] ([margin] blocks in from its sides), so that a door shutting behind them cannot catch them. */
    private fun inside(player: ServerPlayerEntity, room: Ch2L4Room, margin: Double = 0.0): Boolean {
        val box = data.anchors.zone(room.zone)?.box ?: return false
        return listOf(-margin, margin).all { dx ->
            listOf(-margin, margin).all { dz -> box.contains(player.x + dx, player.y, player.z + dz) }
        }
    }

    private fun noteAt(player: ServerPlayerEntity, pos: BlockPos): String? {
        if (player.serverWorld.registryKey.value.toString() != data.anchors.dimension || !Ch2L4.active(player)) return null
        for (n in 1..NOTES) if (pos == cell("prop_house_note_$n")) return "ch2_l4_house_note_$n"
        return null
    }

    // --- the player's hands -------------------------------------------------------------------------------

    private fun actionAt(pos: BlockPos): ((ServerPlayerEntity, ServerWorld) -> Unit)? {
        for (n in 1..CABINETS) if (pos == cell("prop_cabinet_$n")) return { player, world -> openCabinet(player, world, n) }
        for (n in 1..Ch2L4HouseRules.RADIOS) if (pos == cell("prop_radio_$n")) return { player, world -> chooseRadio(player, world, n) }
        return when {
            pos == cell("prop_valve") -> ::shutValve
            pos == cell("prop_vent") -> ::startVent
            isDoor(pos, "house_hall_door") -> { player, world ->
                sound(world, pos, SoundEvents.BLOCK_CHEST_LOCKED)
                say(player, "stuck")
            }
            isDoor(pos, "house_exit_door") -> ::tryExit
            else -> null
        }
    }

    /** [pos] is a block of the house door whose anchor [id] stands at its middle: the doors run north to south, three wide. */
    private fun isDoor(pos: BlockPos, id: String): Boolean {
        val at = cell(id) ?: return false
        return pos.x == at.x && pos.z in at.z - 1..at.z + 1 && pos.y in at.y until at.y + 4
    }

    private fun counters(player: ServerPlayerEntity) = Ch2Progress.ch2L4Counters(player)

    private fun has(player: ServerPlayerEntity, key: String) = (counters(player)[key] ?: 0) != 0

    private fun set(player: ServerPlayerEntity, key: String, value: Int = 1) = Ch2Progress.setCh2L4Counter(player, key, value)

    private fun say(player: ServerPlayerEntity, key: String) = player.sendMessage(Text.translatable("every_tunnel.ch2.l4.house.$key"), true)

    private fun sound(world: ServerWorld, pos: BlockPos, event: SoundEvent, volume: Float = 1f, pitch: Float = 1f) =
        world.playSound(null, pos, event, SoundCategory.BLOCKS, volume, pitch)

    private fun openCabinet(player: ServerPlayerEntity, world: ServerWorld, n: Int) {
        val at = cell("prop_cabinet_$n") ?: return
        val run = runs.getOrPut(player.uuid) { Run() }
        if (run.wheelAt == 0) run.wheelAt = 1 + world.random.nextInt(CABINETS)
        property(world, at, HouseCabinetBlock.OPEN, true)
        sound(world, at, SoundEvents.BLOCK_BARREL_OPEN, 0.9f, 0.9f)
        if (n == run.wheelAt && !has(player, Ch2L4Tasks.HOUSE_WHEEL) && !has(player, Ch2L4Tasks.HOUSE_VALVE)) {
            set(player, Ch2L4Tasks.HOUSE_WHEEL)
            sound(world, at, SoundEvents.ENTITY_ITEM_PICKUP)
            say(player, "wheel_found")
        } else {
            say(player, "cupboard_empty")
        }
    }

    private fun shutValve(player: ServerPlayerEntity, world: ServerWorld) {
        val at = cell("prop_valve") ?: return
        when {
            has(player, Ch2L4Tasks.HOUSE_VALVE) -> say(player, "valve_shut")
            !has(player, Ch2L4Tasks.HOUSE_WHEEL) -> {
                sound(world, at, ModSounds.FUSE_REJECT)
                say(player, "no_wheel")
            }
            else -> {
                set(player, Ch2L4Tasks.HOUSE_VALVE)
                sound(world, at, ModSounds.VALVE_TURN)
                say(player, "valve_turned")
                sync(player, world)
            }
        }
    }

    private fun startVent(player: ServerPlayerEntity, world: ServerWorld) {
        if (has(player, Ch2L4Tasks.HOUSE_VENT)) return say(player, "vent_running")
        set(player, Ch2L4Tasks.HOUSE_VENT)
        sound(world, player.blockPos, SoundEvents.BLOCK_LEVER_CLICK, 1f, 0.8f)
        // With the valve still open the fan alone does not clear the room.
        say(player, if (has(player, Ch2L4Tasks.HOUSE_VALVE)) "vent_on" else "vent_not_enough")
        sync(player, world)
    }

    private fun chooseRadio(player: ServerPlayerEntity, world: ServerWorld, n: Int) {
        if (has(player, Ch2L4Tasks.HOUSE_EXIT)) return
        val run = runs[player.uuid] ?: return say(player, "radio_off")
        if (run.radios == null) return say(player, "radio_off")
        stopRadios(player)
        run.radios = null
        if (n - 1 != run.winner) {
            set(player, Ch2L4Tasks.HOUSE_RADIO_FAILS, (counters(player)[Ch2L4Tasks.HOUSE_RADIO_FAILS] ?: 0) + 1)
            cell("prop_radio_$n")?.let { sound(world, it, Ch2Sounds.CH2L4_RADIO_STATIC, 1.6f) }
            return caught(player, "radio")
        }
        set(player, Ch2L4Tasks.HOUSE_EXIT)
        cell("house_exit_door")?.let { sound(world, it, Ch2Sounds.CH2L3_DOOR_OPEN) }
        say(player, "radio_right")
        sync(player, world)
    }

    private fun tryExit(player: ServerPlayerEntity, world: ServerWorld) {
        if (has(player, Ch2L4Tasks.HOUSE_EXIT)) return
        cell("house_exit_door")?.let { sound(world, it, SoundEvents.BLOCK_CHEST_LOCKED) }
        say(player, "exit_locked")
    }

    // --- the clock --------------------------------------------------------------------------------------------

    private fun tick(server: MinecraftServer) {
        for (player in server.playerManager.playerList) {
            if (!Ch2L4.active(player) || player.serverWorld.registryKey.value.toString() != data.anchors.dimension) continue
            if (Ch2L4.state(player) != Ch2L4State.BUNKER) continue
            if (!player.isAlive || player.isSpectator || DeathHooks.isDying(player)) continue
            val run = runs.getOrPut(player.uuid) { Run() }
            val world = player.serverWorld
            enterRooms(player)
            floor(player, world)
            if (DeathHooks.isDying(player)) continue
            when (counters(player)[Ch2L4Tasks.HOUSE_ROOM] ?: 0) {
                Ch2L4Room.KITCHEN.number -> gas(player, world, run)
                Ch2L4Room.DINING.number -> portraits(player, world, run)
                Ch2L4Room.BEDROOM.number -> radios(player, world, run)
            }
            run.last = player.pos
            if (server.ticks % SYNC_EVERY == 0) sync(player, world)
        }
    }

    /** Moves the counter on to the furthest room the player is in. */
    private fun enterRooms(player: ServerPlayerEntity) {
        val now = counters(player)[Ch2L4Tasks.HOUSE_ROOM] ?: 0
        val room = Ch2L4Room.entries.lastOrNull { it.number > now && inside(player, it, margin = CLEAR) } ?: return
        set(player, Ch2L4Tasks.HOUSE_ROOM, room.number)
        if (room == Ch2L4Room.OUT) stopRadios(player)
        EveryTunnel.LOGGER.info("Chapter 2 Level 4: {} enters the house's {}", player.gameProfile.name, room)
    }

    private fun gas(player: ServerPlayerEntity, world: ServerWorld, run: Run) {
        if (has(player, Ch2L4Tasks.HOUSE_VALVE) && has(player, Ch2L4Tasks.HOUSE_VENT)) {
            if (run.gasTicks > 0) {
                run.gasTicks = 0
                DeathHooks.sendFade(player, 0f, 1.5f, DeathHooks.WHITE)
                say(player, "gas_gone")
                sync(player, world)
            }
            return
        }
        // It starts only once the player is clear of the doorway.
        if (!inside(player, Ch2L4Room.KITCHEN, if (run.gasTicks == 0) CLEAR else 0.0)) return
        val total = (data.level.house.gasSeconds * 20).toInt()
        run.gasTicks++
        if (run.gasTicks == 1) {
            sound(world, player.blockPos, SoundEvents.BLOCK_WOODEN_DOOR_CLOSE, 1f, 0.6f)
            say(player, "gas_smell")
            sync(player, world)
        }
        val progress = run.gasTicks.toDouble() / total
        // The leak at the broken valve (until it is shut): a hiss and a jet of vapour; the screen whitening and, past halfway, coughs.
        if (!has(player, Ch2L4Tasks.HOUSE_VALVE)) {
            cell("prop_valve")?.let {
                if (run.gasTicks % 30 == 1) sound(world, it, SoundEvents.BLOCK_FIRE_EXTINGUISH, 1f, 0.55f)
                world.spawnParticles(ParticleTypes.CLOUD, it.x + 0.5, it.y + 0.5, it.z + 0.5, 2, 0.1, 0.1, 0.1, 0.05)
            }
        }
        if (run.gasTicks % 4 == 0) {
            world.spawnParticles(player, ParticleTypes.WHITE_ASH, false, player.x, player.y + 1.2, player.z, (8 + 40 * progress).toInt(), 2.5, 0.9, 2.5, 0.0)
        }
        if (run.gasTicks % 20 == 0) DeathHooks.sendFade(player, (0.55 * progress).toFloat(), 1f, DeathHooks.WHITE)
        if (progress > 0.5 && run.gasTicks % (if (progress > 0.8) 30 else 60) == 0) {
            sound(world, player.blockPos, SoundEvents.ENTITY_PLAYER_HURT_DROWN, 0.6f, 0.7f)
        }
        if (run.gasTicks >= total) caught(player, "gas")
    }

    private fun portraits(player: ServerPlayerEntity, world: ServerWorld, run: Run) {
        val cells = (1..PORTRAITS).mapNotNull { cell("prop_portrait_$it") }
        if (!inside(player, Ch2L4Room.DINING, if (run.eyes == null) CLEAR else 0.0)) {
            if (run.eyes != null) {
                run.eyes = null
                for (pos in cells) property(world, pos, HousePortraitBlock.EYES, 0)
            }
            return
        }
        val eyes = run.eyes ?: StopGo(data.level.house) { world.random.nextDouble() }.also {
            run.eyes = it
            sync(player, world)
        }
        val last = run.last
        val moved = last != null && player.pos.squaredDistanceTo(last) > MOVED * MOVED
        val event = eyes.tick(moved)
        if (event == StopGo.Event.NONE) return
        if (event == StopGo.Event.CAUGHT) return caught(player, "portraits")
        for (pos in cells) property(world, pos, HousePortraitBlock.EYES, eyes.eyes.ordinal)
        when (event) {
            StopGo.Event.HALF -> {
                sound(world, player.blockPos, SoundEvents.BLOCK_WOODEN_TRAPDOOR_OPEN, 1f, 0.5f)
                say(player, "eyes_half")
            }
            StopGo.Event.OPEN -> {
                sound(world, player.blockPos, SoundEvents.BLOCK_BELL_RESONATE, 0.8f, 0.6f)
                say(player, "eyes_open")
            }
            else -> {
                sound(world, player.blockPos, SoundEvents.BLOCK_WOODEN_TRAPDOOR_CLOSE, 0.8f, 0.7f)
                say(player, "eyes_shut")
            }
        }
    }

    /** The living room's floor: every worn board under the player's feet breaks; whoever drops below the floor is lost. */
    private fun floor(player: ServerPlayerEntity, world: ServerWorld) {
        val box = data.anchors.zone(Ch2L4Room.LIVING.zone)?.box ?: return
        if (!box.contains(player.x, box.minY + 1.5, player.z)) return
        val surface = box.minY + 1.0
        if (player.y < surface - 1.2 && player.y > surface - 8) return caught(player, "floor")
        if (player.y > surface + 0.05 || player.y < surface - 0.3) return
        var broke: BlockPos? = null
        for (dx in listOf(-0.29, 0.29)) for (dz in listOf(-0.29, 0.29)) {
            val pos = BlockPos.ofFloored(player.x + dx, surface - 0.5, player.z + dz)
            if (!world.getBlockState(pos).isOf(Ch2Blocks.CREAKY_BOARD)) continue
            world.setBlockState(pos, Blocks.AIR.defaultState)
            world.spawnParticles(ParticleTypes.SMOKE, pos.x + 0.5, pos.y + 1.0, pos.z + 0.5, 6, 0.3, 0.1, 0.3, 0.01)
            broke = pos
        }
        broke?.let { sound(world, it, Ch2Sounds.CH2L3_FLOOR_CRACK) }
    }

    private fun radios(player: ServerPlayerEntity, world: ServerWorld, run: Run) {
        if (has(player, Ch2L4Tasks.HOUSE_EXIT)) return
        if (!inside(player, Ch2L4Room.BEDROOM)) {
            if (run.radios != null) {
                run.radios = null
                stopRadios(player)
            }
            return
        }
        val pitches = run.radios ?: run {
            run.winner = world.random.nextInt(Ch2L4HouseRules.RADIOS)
            run.radioTicks = 0
            say(player, "radios_on")
            // Twice wrong: the guide arrow shows the right one.
            if ((counters(player)[Ch2L4Tasks.HOUSE_RADIO_FAILS] ?: 0) >= Ch2L4Guide.RADIO_HINT_AFTER) set(player, Ch2L4Tasks.HOUSE_RADIO_HINT, run.winner + 1)
            data.level.house.radioPitches(run.winner) { list -> list.shuffled(java.util.Random(world.random.nextLong())) }.also { run.radios = it }
        }
        // Each radio's tune is played again as it ends: a higher pitch is also a shorter tune.
        pitches.forEachIndexed { i, pitch ->
            val every = (TUNE_TICKS / pitch).roundToInt()
            if (run.radioTicks % every == 0) cell("prop_radio_${i + 1}")?.let { sound(world, it, Ch2Sounds.CH2L4_RADIO_TUNE, 0.7f, pitch.toFloat()) }
        }
        run.radioTicks++
    }

    private fun stopRadios(player: ServerPlayerEntity) {
        if (has(player, Ch2L4Tasks.HOUSE_RADIO_HINT)) set(player, Ch2L4Tasks.HOUSE_RADIO_HINT, 0)
        player.networkHandler.sendPacket(StopSoundS2CPacket(Ch2Sounds.CH2L4_RADIO_TUNE.id, SoundCategory.BLOCKS))
    }

    // --- caught --------------------------------------------------------------------------------------------------

    /** The trap [trap] has the player: a death the screen explains (`death.every_tunnel.trap_<trap>`). */
    private fun caught(player: ServerPlayerEntity, trap: String) {
        stopRadios(player)
        EveryTunnel.LOGGER.info("Chapter 2 Level 4: the house catches {} ({})", player.gameProfile.name, trap)
        // A creative player is not the mod's to kill (no death screen of its own would follow): they are told, and the trap starts again.
        if (player.isCreative) {
            runs.remove(player.uuid)
            return player.sendMessage(Text.translatable("death.every_tunnel.${DeathHooks.TRAP_PREFIX}$trap"), true)
        }
        DeathHooks.die(player, DeathHooks.TRAP_PREFIX + trap)
    }

    /** The level starts again for [player]: the traps' clocks are forgotten and the house is as built. */
    private fun restart(player: ServerPlayerEntity) {
        runs.remove(player.uuid)
        stopRadios(player)
        val world = Ch2L4.levelWorld(player.server) ?: return
        mendFloor(world)
        for (n in 1..CABINETS) cell("prop_cabinet_$n")?.let { property(world, it, HouseCabinetBlock.OPEN, false) }
        for (n in 1..PORTRAITS) cell("prop_portrait_$n")?.let { property(world, it, HousePortraitBlock.EYES, 0) }
        sync(player, world)
    }

    /** Puts back the living room's broken boards, from the plan. */
    private fun mendFloor(world: ServerWorld) {
        val box = data.anchors.zone(Ch2L4Room.LIVING.zone)?.box ?: return
        for (x in box.minX..box.maxX) for (z in box.minZ..box.maxZ) {
            val pos = BlockPos(x, box.minY, z)
            if (!world.isChunkLoaded(pos) || !world.getBlockState(pos).isAir) continue
            val want = Ch2L4Build.planState(pos) ?: continue
            if (want.isOf(Ch2Blocks.CREAKY_BOARD)) world.setBlockState(pos, want)
        }
    }

    // --- the world follows the counters ---------------------------------------------------------------------------------

    private fun <T : Comparable<T>> property(world: ServerWorld, pos: BlockPos, property: Property<T>, value: T) {
        if (!world.isChunkLoaded(pos)) return
        val state = world.getBlockState(pos)
        if (state.contains(property) && state.get(property) != value) world.setBlockState(pos, state.with(property, value))
    }

    private fun gate(world: ServerWorld, id: String, open: Boolean) {
        Ch2L4Build.setGate(world, id, if (open) "open" else "shut")
    }

    /** The house's doors, valve and fan as the counters and the traps say. */
    private fun sync(player: ServerPlayerEntity, world: ServerWorld) {
        val valve = cell("prop_valve") ?: return
        if (!world.isChunkLoaded(valve)) return
        val c = counters(player)
        fun set(key: String) = (c[key] ?: 0) != 0
        val room = c[Ch2L4Tasks.HOUSE_ROOM] ?: 0
        val run = runs[player.uuid]
        val gasStopped = set(Ch2L4Tasks.HOUSE_VALVE) && set(Ch2L4Tasks.HOUSE_VENT)
        val gasOn = room == Ch2L4Room.KITCHEN.number && !gasStopped && (run?.gasTicks ?: 0) > 0

        gate(world, "house_kitchen_in", !gasOn)
        // The door to the dining room opens with the gas gone, and shuts behind the player once the portraits have them.
        gate(world, "house_kitchen_out", gasStopped && (room < Ch2L4Room.DINING.number || (room == Ch2L4Room.DINING.number && run?.eyes == null)))
        gate(world, "house_exit", set(Ch2L4Tasks.HOUSE_EXIT))
        property(world, valve, HouseValveBlock.WHEEL, set(Ch2L4Tasks.HOUSE_VALVE))
        cell("prop_vent")?.let { property(world, it, Properties.POWERED, set(Ch2L4Tasks.HOUSE_VENT)) }
    }
}
