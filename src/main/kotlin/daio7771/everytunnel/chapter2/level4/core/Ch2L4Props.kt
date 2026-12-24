package daio7771.everytunnel.chapter2.level4.core

/**
 * The things the dock's tasks are done on, by the anchors of kind `prop` that `tools/map/chapter2/ch2l4/layout.json` (`task_props`) puts at
 * the block of each one: the loose fuses and the fuse box, the recorder on the manager's desk, the crane's panel, the containers' hooks
 * and the leaking drums with their puddles. The ids are listed here once, for the platform object and for the test that every one is in
 * `anchors.json`. Plain Kotlin.
 */
object Ch2L4Props {
    fun fuse(n: Int) = "prop_fuse_$n"
    fun fuseSlot(n: Int) = "prop_fuse_box_$n"
    fun container(n: Int) = "prop_container_$n"
    fun leak(n: Int) = "prop_leak_$n"
    fun puddle(n: Int) = "prop_puddle_$n"
    /** The house's bedroom radios, 1-4. */
    fun radio(n: Int) = "prop_radio_$n"
    fun doorButton(n: Int) = "prop_door_button_$n"

    /** The two buttons of the industrial door, one on each side of it. */
    const val DOOR_BUTTONS = 2
    const val CASSETTE = "prop_cassette"
    const val PANEL = "prop_crane_panel"

    /** Rowan's email on the manager's desk, next to the recorder (a note to read on click), and the garage shutter's button in the control cabin. */
    const val NOTE = "prop_note"
    const val GARAGE_BUTTON = "prop_garage_button"

    /** The crane's horn button, next to the panel: it draws the director to the hook. */
    const val HORN = "prop_crane_horn"

    /** The anchor under the crane's hook (where the container lands) and the one at the door the director comes through. */
    const val HOOK = "crane_hook"
    const val DIRECTOR_DOOR = "director_door"
    const val CRANE_POST = "crane_post"

    /** The director's return: the stairs' top, the office's door he bursts through, where the player and he stand when the fight starts again, the weapons. */
    const val STAIRS_TOP = "stairs_top"
    const val SCARE_DOOR = "scare_door"
    const val REMATCH_PLAYER = "rematch_player"
    const val REMATCH_DIRECTOR = "rematch_director"
    /** The dock's fire extinguishers, on its walls from the start: anchors at the block of each one. */
    const val EXTINGUISHERS = 3
    fun extinguisher(n: Int) = "prop_extinguisher_$n"
    const val PIPE = "rematch_pipe"

    /** The survivors' corridor: its two ends (on the middle line) and its side nooks, in the order the player passes them. */
    const val SURVIVORS_START = "survivors_start"
    const val SURVIVORS_END = "survivors_end"
    fun survivorNook(n: Int) = "survivors_nook_$n"

    /** The conservation chamber: the middle of the broken capsule, on top of its base, and its loose notes in the order the player passes them. */
    const val CAPSULE = "capsule"
    const val CHAMBER_NOTES = 4
    fun chamberNote(n: Int) = "prop_chamber_note_$n"

    /** The studio: its door's middle, where Pale Man 14 appears (and where guard 14 walks in from), Rowan's window and the floor's shell spots. */
    const val STUDIO_DOOR = "studio_door"
    /** The game's ending: where its scene begins, and where it leaves the player. */
    const val EXIT_START = "exit_start"
    const val EXIT_YARD = "exit_yard"
    const val BOSS_SPAWN = "boss_spawn"
    const val ROWAN_WINDOW = "rowan_window"
    const val BOSS_GUARD = "boss_guard"

    /** The still camera of guard 14's entrance, which always happens in the same place (the director's meeting and scare are seen through the player's eyes). */
    const val CAM_BOSS = "cam_boss"
    fun studioShell(n: Int) = "studio_shell_$n"

    /** The marks he leaves from the crane towards the offices. */
    const val TRAIL_COUNT = 10
    fun trail(n: Int) = "prop_trail_$n"

    /** The manager's terminal with his task list (the fourth task), on his desk; and the places of the director's scene in his office: where the player stands, where the director ends up (he walks in from the logistics office next door). */
    const val TASKLIST = "prop_tasklist"
    const val MEET_PLAYER = "meet_player"
    const val MEET_DIRECTOR = "meet_director"

    /** The points the director walks through to reach [MEET_DIRECTOR]: from the logistics office next door, through the door between the offices (anchors `meet_path_1` to `meet_path_N`). */
    const val MEET_PATH_COUNT = 3
    fun meetPath(n: Int) = "meet_path_$n"

    /** The points the director walks his rounds through (anchors `dir_patrol_1` to `dir_patrol_N`, in the docks' open aisles). */
    const val PATROL_COUNT = 6
    fun patrol(n: Int) = "dir_patrol_$n"

    /**
     * A container is hooked by clicking any block of it: the cell of its anchor and the blocks [CONTAINER_LENGTH] along +x, one either
     * side in z and [CONTAINER_HEIGHT] up (the containers of the layout are about 8 x 3 x 3 blocks, their west faces at the anchor's x).
     */
    const val CONTAINER_LENGTH = 8
    const val CONTAINER_HEIGHT = 3

    /** Every anchor the tasks need. */
    fun all(): List<String> = buildList {
        for (n in 1..Ch2L4Tasks.FUSE_COUNT) { add(fuse(n)); add(fuseSlot(n)) }
        for (n in 1..Ch2L4Tasks.CONTAINER_COUNT) add(container(n))
        for (n in 1..Ch2L4Tasks.LEAK_COUNT) { add(leak(n)); add(puddle(n)) }
        for (n in 1..DOOR_BUTTONS) add(doorButton(n))
        add(CASSETTE)
        add(PANEL)
        add(NOTE)
        add(GARAGE_BUTTON)
        add(HORN)
        add(HOOK)
        add(DIRECTOR_DOOR)
        add(CRANE_POST)
        add(TASKLIST)
        add(MEET_PLAYER)
        add(MEET_DIRECTOR)
        for (id in listOf(CAM_BOSS, BOSS_GUARD)) add(id)
        for (n in 1..EXTINGUISHERS) add(extinguisher(n))
        for (n in 1..MEET_PATH_COUNT) add(meetPath(n))
        for (n in 1..PATROL_COUNT) add(patrol(n))
    }
}
