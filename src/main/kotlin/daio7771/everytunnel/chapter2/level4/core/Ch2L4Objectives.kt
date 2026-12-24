package daio7771.everytunnel.chapter2.level4.core

/**
 * The objective the panel shows in Chapter 2's Level 4 (`client.Ch2L4ObjectivePanel`, the same panel as Level 1's): what the player has to do next, from their
 * counters alone, in the same order as the guide arrow ([Ch2L4Guide]). The text is the lang key [PREFIX]`<id>`; where the step has a count ("(1/3)") it comes
 * with it. Plain Kotlin, unit tested.
 *
 * The fuses (find them, then put them in the box), the recorder, the cargo (seal the leaks, hook the load, check it at the crane's panel), the manager's task
 * list, the run to the control cabin, the fight (lure him under the hooked containers) and, with him down, the way to the bunker. In the bunker, what to do in each room
 * of Rowan's house; past the house and in the studio there is no objective yet: [of] returns null, and so does the panel.
 */
object Ch2L4Objectives {

    /** The panel's title ("OBJECTIVE"). */
    const val TITLE_KEY = "every_tunnel.ch2.l4.objective_title"

    const val PREFIX = "every_tunnel.ch2.l4.objective."

    /** One objective: the lang key of its text, and its count (`total` 0 for a step with none). */
    data class Objective(val key: String, val done: Int = 0, val total: Int = 0)

    /** The objective for a player in [state] with [counters], or null for none. */
    fun of(state: Ch2L4State, counters: Map<String, Int>): Objective? {
        if (state == Ch2L4State.STUDIO) return null
        fun step(id: String, done: Int = 0, total: Int = 0) = Objective(PREFIX + id, done, total)
        if (state == Ch2L4State.BUNKER) return house(counters, ::step)
        val fuses = Ch2L4Tasks.FUSE_COUNT
        return when {
            !Ch2L4Tasks.done(counters, Ch2L4Tasks.Task.FUSES) -> {
                val taken = Ch2L4Tasks.count(counters, Ch2L4Tasks.FUSES_TAKEN, fuses)
                if (taken < fuses) step("fuses_find", taken, fuses) else step("fuses_box", Ch2L4Tasks.count(counters, Ch2L4Tasks.FUSES, fuses), fuses)
            }
            !Ch2L4Tasks.done(counters, Ch2L4Tasks.Task.CASSETTE) -> step("tape")
            !Ch2L4Tasks.done(counters, Ch2L4Tasks.Task.CARGO) -> {
                val sealed = Ch2L4Tasks.count(counters, Ch2L4Tasks.LEAKS, Ch2L4Tasks.LEAK_COUNT)
                if (sealed < Ch2L4Tasks.LEAK_COUNT) step("leaks", sealed, Ch2L4Tasks.LEAK_COUNT) else step("cargo")
            }
            !Ch2L4Tasks.done(counters, Ch2L4Tasks.Task.TASKLIST) -> step("tasklist", Ch2L4Tasks.count(counters, Ch2L4Tasks.TASKLIST, Ch2L4Tasks.LIST_COUNT), Ch2L4Tasks.LIST_COUNT)
            (counters[Ch2L4Tasks.RUN_SAFE] ?: 0) == 0 && (counters[Ch2L4Tasks.DIRECTOR_DOWN] ?: 0) == 0 -> step("run")
            (counters[Ch2L4Tasks.DIRECTOR_DOWN] ?: 0) == 0 -> step("fight")
            (counters[Ch2L4Tasks.REMATCH] ?: 0) == Ch2L4Tasks.REMATCH_ON -> step("rematch")
            else -> step("bunker")
        }
    }

    /** Rowan's house, by the furthest room entered: what to do there. Out of the house there is no objective yet. */
    private fun house(counters: Map<String, Int>, step: (String, Int, Int) -> Objective): Objective? {
        fun has(key: String) = (counters[key] ?: 0) != 0
        return when (counters[Ch2L4Tasks.HOUSE_ROOM] ?: 0) {
            0, Ch2L4Room.HALL.number -> step("house", 0, 0)
            Ch2L4Room.KITCHEN.number -> when {
                has(Ch2L4Tasks.HOUSE_VALVE) && has(Ch2L4Tasks.HOUSE_VENT) -> step("house", 0, 0)
                has(Ch2L4Tasks.HOUSE_VALVE) -> step("vent", 0, 0)
                has(Ch2L4Tasks.HOUSE_WHEEL) -> step("valve", 0, 0)
                else -> step("wheel", 0, 0)
            }
            Ch2L4Room.DINING.number -> step("portraits", 0, 0)
            Ch2L4Room.LIVING.number -> step("boards", 0, 0)
            Ch2L4Room.BEDROOM.number -> if (has(Ch2L4Tasks.HOUSE_EXIT)) step("house_leave", 0, 0) else step("radios", 0, 0)
            else -> null
        }
    }
}
