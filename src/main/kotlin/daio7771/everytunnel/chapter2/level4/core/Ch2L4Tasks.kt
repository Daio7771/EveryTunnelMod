package daio7771.everytunnel.chapter2.level4.core

/**
 * What the player has done on the Loading Dock, kept as the level's counters (`Ch2Progress.ch2L4Counters`; a counter that is 0 is not kept):
 * the three tasks of the plan's Phase 3 and the two doors they open. Plain Kotlin; every function takes the counters as a map and
 * returns the new one, so that the rules are unit tested.
 *
 * - [FUSES_TAKEN]: the fuses picked up from where they lie (bits; fuse n is bit n-1); [FUSES]: the ones put in the fuse box, as bits. The task is
 *   done with all three in ([FUSE_COUNT]), and then the dock's lamps are on.
 * - [CASSETTE]: 1 once the cassette on the manager's desk has played (the emergency call; the Observant Guard appears).
 * - [CONTAINERS], [LEAKS]: the long task's parts as bits (the containers hooked to the crane, the chemical leaks sealed); [CARGO] is 1 once it is
 *   done (the last shipment: the containers hooked weigh exactly the target of [Ch2L4Cargo], and the leaks are sealed).
 * - [TASKLIST]: the manager's task list on his terminal, as bits (the four boxes ticked); the fourth task is done with all of them ([LIST_COUNT]),
 *   and then the director comes (the scene of `level4.platform.Ch2L4Meeting`). [RUN_SAFE]: 1 once the player has run to the control cabin, away from him.
 * - [DOCK_DOOR]: 1 once the industrial door between the two docks has been opened (by its buttons; it stays open).
 * - [GARAGE_DOOR]: 1 once the rolling shutter of dock 1's north wall has been raised (by the button in the control cabin; it stays up).
 * - [DIRECTOR_HITS]: how many containers have struck the director (0 to [Ch2L4DirectorRules.HITS_TO_FALL]).
 * - [DIRECTOR_DOWN]: 1 once the crane has knocked the director down (Phase 4); [BUNKER_OPEN]: 1 once he has opened the bunker's access.
 */
object Ch2L4Tasks {
    const val DOCK_DOOR = "dock_door"
    const val GARAGE_DOOR = "garage_door"
    const val FUSES_TAKEN = "fuses_taken"
    const val FUSES = "fuses"
    const val CASSETTE = "cassette"
    const val CONTAINERS = "containers"
    const val LEAKS = "leaks"
    const val CARGO = "cargo"
    const val TASKLIST = "tasklist"
    const val RUN_SAFE = "run_safe"
    const val DIRECTOR_DOWN = "director_down"
    const val BUNKER_OPEN = "bunker_open"
    const val DIRECTOR_HITS = "director_hits"

    /** His body has gone from under the crane, leaving a trail. */
    const val BODY_GONE = "body_gone"

    /** The director's return: 0 not yet, [REMATCH_ON] fighting him on Dock 2, [REMATCH_WON] he is dead. */
    const val REMATCH = "rematch"
    const val REMATCH_ON = 1
    const val REMATCH_WON = 2

    /** Pale Man 14: [BOSS_WON] once he is dead; [BOSS_SEEN] once his entrance has played (a death does not show it again). */
    const val BOSS = "boss"
    const val BOSS_WON = 2
    const val BOSS_SEEN = "boss_seen"

    /** The first part of the game's ending (the police outside) has been. */
    const val ARREST = "arrest"
    /** The newspapers that follow it have been watched or skipped. */
    const val NEWS = "news"

    /** Masterface's broadcast that follows them has been watched or skipped. */
    const val ORIGINS = "origins"

    /** The credits have begun: the game is over. */
    const val CREDITS = "credits"

    /** Rowan's house (Phase 5; none is saved by a checkpoint of the way in, so a death there starts the house again). The furthest room entered ([Ch2L4Room.number]); */
    const val HOUSE_ROOM = "house_room"
    /** 1 once the valve's handwheel is found in one of the kitchen's cupboards, */
    const val HOUSE_WHEEL = "house_wheel"
    /** 1 once the kitchen's gas valve is shut, */
    const val HOUSE_VALVE = "house_valve"
    /** 1 once its ventilation is on, */
    const val HOUSE_VENT = "house_vent"
    /** 1 once the house's way out is open (the right radio chosen). */
    const val HOUSE_EXIT = "house_exit"
    /** How many times the wrong radio has been chosen, */
    const val HOUSE_RADIO_FAILS = "house_radio_fails"
    /** and, while the radios play after [Ch2L4Guide.RADIO_HINT_AFTER] of those, the number (1-4) of the one the guide arrow shows; 0 none. */
    const val HOUSE_RADIO_HINT = "house_radio_hint"

    const val FUSE_COUNT = 3
    const val CONTAINER_COUNT = 3
    const val LEAK_COUNT = 3

    /** The boxes of the manager's task list. */
    const val LIST_COUNT = 4

    /** Every counter the level keeps, in the order the debug command lists them. */
    val KEYS: List<String> = listOf(DOCK_DOOR, GARAGE_DOOR, FUSES_TAKEN, FUSES, CASSETTE, CONTAINERS, LEAKS, CARGO, TASKLIST, RUN_SAFE, DIRECTOR_HITS, DIRECTOR_DOWN, BUNKER_OPEN, BODY_GONE, REMATCH,
        HOUSE_ROOM, HOUSE_WHEEL, HOUSE_VALVE, HOUSE_VENT, HOUSE_EXIT, HOUSE_RADIO_FAILS, HOUSE_RADIO_HINT, BOSS, BOSS_SEEN)

    /** The counters a death does not undo (everything else goes back to the checkpoint's). */
    private val KEPT_ON_DEATH = setOf(HOUSE_RADIO_FAILS, BOSS_SEEN)

    /** The counters after going back to a checkpoint's [saved] ones from [now]. */
    fun restored(saved: Map<String, Int>, now: Map<String, Int>): Map<String, Int> = saved + now.filterKeys { it in KEPT_ON_DEATH }

    /** The four tasks, in order: the fuses, the cassette, the cargo (the crane) and the manager's task list (then the director comes). */
    enum class Task(val id: String) { FUSES("fuses"), CASSETTE("cassette"), CARGO("cargo"), TASKLIST("tasklist") }

    /** The bits of the first [count] parts: 3 parts are 0b111. */
    fun allBits(count: Int): Int = (1 shl count) - 1

    /** Part [n] (1-based) of the bit counter [key] is set. */
    fun has(counters: Map<String, Int>, key: String, n: Int): Boolean = n in 1..30 && (counters[key] ?: 0) and (1 shl (n - 1)) != 0

    /** [counters] with part [n] (1-based) of the bit counter [key] set (or cleared); the same map if [n] is out of range. */
    fun with(counters: Map<String, Int>, key: String, n: Int, on: Boolean = true): Map<String, Int> {
        if (n !in 1..30) return counters
        val bit = 1 shl (n - 1)
        val old = counters[key] ?: 0
        return set(counters, key, if (on) old or bit else old and bit.inv())
    }

    /** [counters] with [key] set to [value] (0 removes it, as the progress keeps no zeros). */
    fun set(counters: Map<String, Int>, key: String, value: Int): Map<String, Int> =
        if (value == 0) counters - key else counters + (key to value)

    /** How many of the [count] parts of the bit counter [key] are set. */
    fun count(counters: Map<String, Int>, key: String, count: Int): Int =
        Integer.bitCount((counters[key] ?: 0) and allBits(count))

    /** The order of the tasks: the cassette's recorder has power only once the fuses are in, the crane's panel only after the tape, the manager's terminal after the cargo. */
    fun available(counters: Map<String, Int>, task: Task): Boolean = when (task) {
        Task.FUSES -> true
        Task.CASSETTE -> done(counters, Task.FUSES)
        Task.CARGO -> done(counters, Task.CASSETTE)
        Task.TASKLIST -> done(counters, Task.CARGO)
    }

    fun done(counters: Map<String, Int>, task: Task): Boolean = when (task) {
        Task.FUSES -> count(counters, FUSES, FUSE_COUNT) == FUSE_COUNT
        Task.CASSETTE -> (counters[CASSETTE] ?: 0) != 0
        Task.CARGO -> (counters[CARGO] ?: 0) != 0
        Task.TASKLIST -> count(counters, TASKLIST, LIST_COUNT) == LIST_COUNT
    }

    /** How many of the tasks are done. */
    fun tasksDone(counters: Map<String, Int>): Int = Task.entries.count { done(counters, it) }

    /** All the tasks are done: the director has come. */
    fun allDone(counters: Map<String, Int>): Boolean = tasksDone(counters) == Task.entries.size

    /** One line for the debug command. */
    fun describe(counters: Map<String, Int>): String =
        "tasks ${tasksDone(counters)}/${Task.entries.size} (" +
            Task.entries.joinToString { "${it.id} ${if (done(counters, it)) "done" else "owed"}" } + "); " +
            "counters ${KEYS.joinToString { "$it=${counters[it] ?: 0}" }}"
}
