package daio7771.everytunnel.chapter2.platform

import daio7771.everytunnel.common.EveryTunnel
import net.minecraft.registry.Registries
import net.minecraft.registry.Registry
import net.minecraft.sound.SoundEvent
import net.minecraft.util.Identifier

/**
 * Chapter 2's sound events that its code plays by name, registered by [daio7771.everytunnel.chapter2.Chapter2]. Their sounds are
 * in `sounds.json` like every other (`tools/sounds/common/export.py`); voice lines are played by id and need no event here.
 */
object Ch2Sounds {

    private val all = mutableListOf<SoundEvent>()

    /** Chapter 2 Level 1: the loudspeakers' chime, the broom's swish and a lab instrument's pip. */
    val CH2L1_DING = event("event.ch2l1.ding", range = 48f)
    val CH2L1_SWEEP = event("block.ch2l1.sweep")
    val CH2L1_BLIP = event("block.ch2l1.blip")

    /** Chapter 2 Level 1, Act 3: the office's keypad (a key, a wrong code, Rowan's code). */
    val CH2L1_KEYPAD_KEY = event("block.ch2l1.keypad_key")
    val CH2L1_KEYPAD_ERROR = event("block.ch2l1.keypad_error")
    val CH2L1_KEYPAD_ACCEPT = event("block.ch2l1.keypad_accept")

    /** Chapter 2 Level 1, Act 3's patrols: a guard notices something, runs at the player, catches them. */
    val CH2L1_GUARD_SUSPECT = event("event.ch2l1.guard_suspect")
    val CH2L1_GUARD_ALERT = event("event.ch2l1.guard_alert")
    val CH2L1_GUARD_CAUGHT = event("event.ch2l1.guard_caught")

    /** Chapter 2 Level 1, the office's cinematic: the low hum under Rowan's colder lines (a loop, played by the client's scene). */
    val CH2L1_OFFICE_HUM = event("ambient.ch2l1.office_hum")

    /**
     * Chapter 2 Level 1, locked in after the overtime: the sealed door's bolt shot home from outside (heard from the basement), the
     * emergency manhole's lid prised up and let fall, and the climb down its rungs.
     */
    val CH2L1_LOCK_SHUT = event("block.ch2l1.lock_shut", range = 48f)
    val CH2L1_MANHOLE_SCRAPE = event("block.ch2l1.manhole_scrape")
    val CH2L1_MANHOLE_OPEN = event("block.ch2l1.manhole_open", range = 32f)
    val CH2L1_LADDER = event("block.ch2l1.ladder")

    /** Chapter 2 Level 2's pump room: the vibration creature's steps, the click of its teeth and its blow, the pump running, the pipe landing. */
    val CH2L2_CREATURE_STEP = event("event.ch2l2.creature_step", range = 40f)
    val CH2L2_CREATURE_CLICK = event("event.ch2l2.creature_click", range = 40f)
    val CH2L2_CREATURE_WINDUP = event("event.ch2l2.creature_windup", range = 40f)
    val CH2L2_CREATURE_STRIKE = event("event.ch2l2.creature_strike", range = 48f)
    val CH2L2_PUMP_RUN = event("event.ch2l2.pump_run", range = 64f)
    val CH2L2_PIPE_FALL = event("event.ch2l2.pipe_fall", range = 56f)

    /** Chapter 2 Level 2's Observant Guard (phase 5): its wall, its steps, blow and death, and the four traps' breakers and plates. */
    val CH2L2_WALL_CRACK = event("event.ch2l2.wall_crack", range = 40f)
    val CH2L2_WALL_BURST = event("event.ch2l2.wall_burst", range = 64f)
    val CH2L2_GUARD_STEP = event("event.ch2l2.guard_step", range = 36f)
    val CH2L2_GUARD_WINDUP = event("event.ch2l2.guard_windup", range = 32f)
    val CH2L2_GUARD_HIT = event("event.ch2l2.guard_hit", range = 40f)
    val CH2L2_GUARD_STUN = event("event.ch2l2.guard_stun", range = 40f)
    val CH2L2_GUARD_DEATH = event("event.ch2l2.guard_death", range = 48f)
    val CH2L2_TRAP_CLACK = event("block.ch2l2.trap_clack", range = 32f)
    val CH2L2_TRAP_CHARGE = event("block.ch2l2.trap_charge", range = 36f)
    val CH2L2_TRAP_ARMED = event("block.ch2l2.trap_armed", range = 32f)
    val CH2L2_TRAP_ZAP = event("event.ch2l2.trap_zap", range = 56f)
    val CH2L2_TRAP_FIZZLE = event("event.ch2l2.trap_fizzle", range = 40f)
    val CH2L2_GUARD_CHEST = event("event.ch2l2.guard_chest", range = 40f)
    val CH2L2_GRATE = event("block.ch2l2.grate", range = 56f)

    /** Chapter 2 Level 2's flood (phase 6): the gate slamming, the pipes groaning and bursting, the jet and the rumble (loops), and the exit's door. */
    val CH2L2_FLOOD_GATE_SLAM = event("event.ch2l2.flood_gate_slam", range = 64f)
    val CH2L2_FLOOD_CREAK = event("event.ch2l2.flood_creak", range = 56f)
    val CH2L2_FLOOD_BURST = event("event.ch2l2.flood_burst", range = 72f)
    val CH2L2_FLOOD_JET = event("ambient.ch2l2.flood_jet", range = 40f)
    val CH2L2_FLOOD_RUMBLE = event("ambient.ch2l2.flood_rumble")
    val CH2L2_FLOOD_RUMBLE_MUFFLED = event("ambient.ch2l2.flood_rumble_muffled")
    val CH2L2_EXIT_DOOR = event("event.ch2l2.exit_door", range = 48f)

    /** Chapter 2 Level 2, Stone Maw's last stand (phase 6.1): the pieces of pipe, the throw and what it does, the ram, the stun, the burst and the collapse. */
    val CH2L2_MAW_PIPE_FALL = event("event.ch2l2.maw_pipe_fall", range = 40f)
    val CH2L2_MAW_THROW = event("event.ch2l2.maw_throw", range = 24f)
    val CH2L2_MAW_HIT = event("event.ch2l2.maw_hit", range = 56f)
    val CH2L2_MAW_PIPE_BREAK = event("event.ch2l2.maw_pipe_break", range = 56f)
    val CH2L2_MAW_WALL_RAM = event("event.ch2l2.maw_wall_ram", range = 72f)
    val CH2L2_MAW_STUNNED = event("ambient.ch2l2.maw_stunned", range = 40f)
    val CH2L2_MAW_BURST = event("event.ch2l2.maw_burst", range = 72f)
    val CH2L2_MAW_COLLAPSE = event("event.ch2l2.maw_collapse", range = 80f)
    val CH2L2_MAW_PILLAR_RAM = event("event.ch2l2.maw_pillar_ram", range = 72f)
    val CH2L2_MAW_PILLAR_CRACK = event("event.ch2l2.maw_pillar_crack", range = 64f)
    val CH2L2_MAW_PILLAR_BREAK = event("event.ch2l2.maw_pillar_break", range = 80f)
    val CH2L2_MAW_DEBRIS_WARN = event("event.ch2l2.maw_debris_warn", range = 32f)
    val CH2L2_MAW_ESCAPE_RUMBLE = event("event.ch2l2.maw_escape_rumble", range = 80f)
    val CH2L2_LIFT_GATE = event("event.ch2l2.lift_gate", range = 48f)
    val CH2L2_LIFT_MOTOR = event("event.ch2l2.lift_motor", range = 48f)
    /** The lift's fall into Level 3, the cinematic's one track (played flat on the client by its view, `ElevatorFall`'s times). */
    val CH2L3_FALL = event("event.ch2l3.fall")

    /** Chapter 2 Level 3's offices (F2): picking an object up from a desk, the Loot thrown and the Loot landing (its noise). */
    val CH2L3_OBJECT_PICKUP = event("event.ch2l3.object_pickup", range = 16f)
    val CH2L3_LOOT_THROW = event("event.ch2l3.loot_throw", range = 24f)
    val CH2L3_LOOT_LAND = event("event.ch2l3.loot_land", range = 40f)

    /** Chapter 2 Level 3's Pillars room (F3): an object set on its pillar, one refused (a dull knock, the noise it makes is the level's) and the Big Door's mechanism. */
    val CH2L3_PILLAR_PLACE = event("event.ch2l3.pillar_place", range = 20f)
    val CH2L3_PILLAR_REJECT = event("event.ch2l3.pillar_reject", range = 32f)
    val CH2L3_DOOR_OPEN = event("event.ch2l3.door_open", range = 64f)

    /** The last corridor's chase (F8c): the wall's rumble, played at its face, and the boom of it reaching a player. */
    val CH2L3_CHASE_RUMBLE = event("event.ch2l3.chase_rumble", range = 48f)
    val CH2L3_CHASE_CAUGHT = event("event.ch2l3.chase_caught", range = 24f)

    /** The chase's own heartbeat and winded breathing (F9, in the player's head, `Ch2L3ChaseFeel`), and the white area's door leaf opening on a click. */
    val CH2L3_CHASE_HEARTBEAT = event("event.ch2l3.chase_heartbeat")
    val CH2L3_CHASE_BREATH = event("event.ch2l3.chase_breath")
    val CH2L3_WHITE_DOOR = event("event.ch2l3.white_door", range = 32f)

    /** The library's white (F12C): a drone that rises over 15 s as the white spreads from the desk and stops short when it is complete. */
    val CH2L3_LIBRARY_WHITE = event("event.ch2l3.library_white", range = 64f)

    /** The lift cab's air as the ending starts (F9): hum, ventilation and the cable's creaks, once. */
    val CH2L3_CAB_HUM = event("ambient.ch2l3.cab_hum", range = 24f)

    /** The lift's door at the end of the last corridor (F8d): opening as a player nears, shutting once they are in. */
    val CH2L3_LIFT_DOOR = event("event.ch2l3.lift_door", range = 32f)

    /** Chapter 2 Level 3's CRT screens (F4): a screen switching on as it is used. */
    val CH2L3_CRT_ON = event("event.ch2l3.crt_on", range = 16f)

    /** The Ventilation's floor cracking (F9a), then falling away: placeholder cuts, they wait for the sounds' review. */
    val CH2L3_FLOOR_CRACK = event("event.ch2l3.floor_crack", range = 32f)
    val CH2L3_FLOOR_COLLAPSE = event("event.ch2l3.floor_collapse", range = 48f)

    /** Chapter 2 Level 4's emergency call, on the cassette of the manager's desk (the author's own recording, 71 s). */
    val CH2L4_CALL = event("event.ch2l4.call", range = 16f)

    /** Chapter 2 Level 4's Director (Phase 4): his chainsaw idling, revving and starting, the crane's chain and its container landing, and his wordless grunt (the fight's swings). */
    val CH2L4_SAW_IDLE = event("event.ch2l4.saw_idle", range = 40f)
    val CH2L4_SAW_REV = event("event.ch2l4.saw_rev", range = 56f)
    val CH2L4_SAW_START = event("event.ch2l4.saw_start", range = 64f)
    val CH2L4_CHAIN_RATTLE = event("event.ch2l4.chain_rattle", range = 48f)
    val CH2L4_CONTAINER_HIT = event("event.ch2l4.container_hit", range = 64f)
    val CH2L4_EXIT_BIRDS = event("event.ch2l4.exit_birds")
    val CH2L4_EXIT_SHUTTER = event("event.ch2l4.exit_shutter", range = 48f)
    val CH2L4_EXIT_CAR_DOOR = event("event.ch2l4.exit_car_door", range = 32f)
    val CH2L4_EXIT_CAR_START = event("event.ch2l4.exit_car_start", range = 48f)
    val CH2L4_EXIT_CAR_LEAVE = event("event.ch2l4.exit_car_leave", range = 64f)
    // The newspapers: a paper put down, and the quiet room they are read in.
    val CH2L4_NEWS_PAGE = event("event.ch2l4.news_page")
    val CH2L4_NEWS_ROOM = event("event.ch2l4.news_room")

    // Masterface's broadcast: one track, timed to the scene.
    val CH2L4_ORIGINS_BED = event("event.ch2l4.origins_bed")
    val CH2L4_CHAMBER_HUM = event("ambient.ch2l4.chamber_hum")
    val CH2L4_BOSS_ROAR = event("event.ch2l4.boss_roar")
    val CH2L4_BOSS_STOMP = event("event.ch2l4.boss_stomp")
    val CH2L4_BOSS_CRASH = event("event.ch2l4.boss_crash")
    val CH2L4_BOSS_GEM = event("event.ch2l4.boss_gem")
    val CH2L4_SHOTGUN = event("event.ch2l4.shotgun")
    /** Rowan's nine lines at the studio, in order. */
    val CH2L4_ROWAN = (1..9).map { event("voice.ch2l4.rowan_$it") }
    /** The director's lines with a voice of their own: the meeting's (by the line's number) and the crane fight's, by the end of their lang key. */
    val CH2L4_MEETING = listOf(1, 3, 4).associateWith { event("voice.ch2l4.meeting_$it", range = 32f) }
    val CH2L4_DIRECTOR_LINES = listOf("enter", "struck_1", "struck_2", "fall").associateWith { event("event.ch2l4.director_$it", range = 48f) }
    val CH2L4_SCREAMER = event("event.ch2l4.screamer", range = 32f)
    val CH2L4_SPRAY = event("event.ch2l4.spray", range = 20f)
    val CH2L4_REMATCH_RETURN = event("event.ch2l4.rematch_return", range = 32f)
    val CH2L4_REMATCH_BLIND = event("event.ch2l4.rematch_blind", range = 32f)
    val CH2L4_REMATCH_LAST = event("event.ch2l4.rematch_last", range = 32f)
    val CH2L4_DOOR_KNOCK = event("event.ch2l4.door_knock", range = 48f)
    val CH2L4_DOOR_BURST = event("event.ch2l4.door_burst", range = 64f)
    val CH2L4_RADIO_TUNE = event("event.ch2l4.radio_tune", range = 24f)
    val CH2L4_RADIO_STATIC = event("event.ch2l4.radio_static", range = 24f)
    /** The song of the chapter's credits, the game's ending (in the player's head). */
    val CH2L4_CREDITS_SONG = event("music.ch2l4.credits")

    private fun event(path: String, range: Float? = null): SoundEvent {
        val id = Identifier(EveryTunnel.MOD_ID, path)
        return (if (range == null) SoundEvent.of(id) else SoundEvent.of(id, range)).also { all += it }
    }

    fun register() {
        for (sound in all) Registry.register(Registries.SOUND_EVENT, sound.id, sound)
    }
}
