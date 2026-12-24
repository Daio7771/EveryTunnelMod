package daio7771.everytunnel.chapter2.level4.core

/**
 * The level cut into the parts a tester may want to jump over (`/et ch2 l4 skip`), in order: where each begins (the state, the checkpoint that a played game would have
 * taken last, the anchor to stand at) and what having done it leaves in the counters, so that a skipped part leaves the level exactly as a played one. Plain Kotlin, unit
 * tested; `platform.Ch2L4Skips` puts the player there.
 */
object Ch2L4Skip {

    /** Fuse box, cargo and task list as finished: every part's bit. The containers are the two that weigh the target ([Ch2L4Cargo.DEFAULT]). */
    private val ALL_FUSES = Ch2L4Tasks.allBits(Ch2L4Tasks.FUSE_COUNT)
    private const val RIGHT_CONTAINERS = 0b011

    /** A part: the state, checkpoint and anchor it begins at, and the counters it leaves [done]. */
    enum class Part(val state: Ch2L4State, val checkpoint: String, val anchor: String, val done: Map<String, Int>) {
        FUSES(Ch2L4State.DOCK, "start", "start", mapOf(Ch2L4Tasks.FUSES_TAKEN to ALL_FUSES, Ch2L4Tasks.FUSES to ALL_FUSES, Ch2L4Tasks.DOCK_DOOR to 1)),
        TAPE(Ch2L4State.DOCK, "start", Ch2L4Props.MEET_PLAYER, mapOf(Ch2L4Tasks.CASSETTE to 1)),
        CARGO(
            Ch2L4State.DOCK, "start", Ch2L4Props.CRANE_POST,
            mapOf(Ch2L4Tasks.CONTAINERS to RIGHT_CONTAINERS, Ch2L4Tasks.LEAKS to Ch2L4Tasks.allBits(Ch2L4Tasks.LEAK_COUNT), Ch2L4Tasks.CARGO to 1),
        ),
        TASKLIST(Ch2L4State.DOCK, "start", Ch2L4Props.MEET_PLAYER, mapOf(Ch2L4Tasks.TASKLIST to Ch2L4Tasks.allBits(Ch2L4Tasks.LIST_COUNT))),

        /** The meeting with the director and the run to the cabin. */
        RUN(Ch2L4State.DIRECTOR, "before_director", Ch2L4Props.MEET_PLAYER, mapOf(Ch2L4Tasks.RUN_SAFE to 1)),
        DIRECTOR(
            Ch2L4State.DIRECTOR, "cabin", Ch2L4Props.CRANE_POST,
            mapOf(Ch2L4Tasks.DIRECTOR_HITS to Ch2L4DirectorRules.HITS_TO_FALL, Ch2L4Tasks.DIRECTOR_DOWN to 1, Ch2L4Tasks.BUNKER_OPEN to 1),
        ),

        /** From the crane to the fright at the top of the stairs. */
        SCARE(
            Ch2L4State.DIRECTOR, "director_down", Ch2L4Props.CRANE_POST,
            mapOf(Ch2L4Tasks.BODY_GONE to 1, Ch2L4Tasks.REMATCH to Ch2L4Tasks.REMATCH_ON, Ch2L4Tasks.BUNKER_OPEN to 0),
        ),
        REMATCH(Ch2L4State.DIRECTOR, "rematch", Ch2L4Props.REMATCH_PLAYER, mapOf(Ch2L4Tasks.REMATCH to Ch2L4Tasks.REMATCH_WON, Ch2L4Tasks.BUNKER_OPEN to 1)),

        /** The way down to the bunker. */
        STAIRS(Ch2L4State.DIRECTOR, "director_dead", Ch2L4Props.REMATCH_PLAYER, emptyMap()),

        /** Rowan's house: the hall and the kitchen's gas. */
        GAS(
            Ch2L4State.BUNKER, "bunker_entry", "bunker_entry",
            mapOf(Ch2L4Tasks.HOUSE_WHEEL to 1, Ch2L4Tasks.HOUSE_VALVE to 1, Ch2L4Tasks.HOUSE_VENT to 1, Ch2L4Tasks.HOUSE_ROOM to Ch2L4Room.DINING.number),
        ),
        PORTRAITS(Ch2L4State.BUNKER, "bunker_entry", "skip_portraits", mapOf(Ch2L4Tasks.HOUSE_ROOM to Ch2L4Room.LIVING.number)),
        FLOOR(Ch2L4State.BUNKER, "bunker_entry", "skip_floor", mapOf(Ch2L4Tasks.HOUSE_ROOM to Ch2L4Room.BEDROOM.number)),
        RADIOS(Ch2L4State.BUNKER, "bunker_entry", "house_radio", mapOf(Ch2L4Tasks.HOUSE_EXIT to 1, Ch2L4Tasks.HOUSE_ROOM to Ch2L4Room.OUT.number)),
        SURVIVORS(Ch2L4State.BUNKER, "bunker_entry", Ch2L4Props.SURVIVORS_START, emptyMap()),
        CHAMBER(Ch2L4State.BUNKER, "bunker_entry", "chamber_enter", emptyMap()),

        /** Pale Man 14: his entrance, the fight up to his rage, and the rest of it. */
        BOSS_INTRO(Ch2L4State.STUDIO, "cp_studio", "studio_enter", mapOf(Ch2L4Tasks.BOSS_SEEN to 1)),
        BOSS_1(Ch2L4State.STUDIO, "cp_studio", "studio_enter", emptyMap()),
        BOSS_2(Ch2L4State.STUDIO, "cp_studio", "studio_enter", mapOf(Ch2L4Tasks.BOSS to Ch2L4Tasks.BOSS_WON)),
        ;

        val id: String get() = name.lowercase()

        fun next(): Part? = entries.getOrNull(ordinal + 1)
    }

    /** The name that is no part: past them all, Pale Man 14 just dead and the game's ending about to begin (the last part, done). */
    const val ENDING = "ending"

    fun parse(text: String): Part? = Part.entries.firstOrNull { it.id == text.trim().lowercase() }

    /** The counters as a game played up to the beginning of [part] has them. */
    fun countersAt(part: Part): Map<String, Int> =
        Part.entries.take(part.ordinal).fold(emptyMap()) { all, p -> p.done.entries.fold(all) { c, (k, v) -> Ch2L4Tasks.set(c, k, v) } }

    /** What the checkpoint of [part] saved in that game: the state and the counters when it was taken (a death goes back to them). */
    fun savedAt(part: Part): Pair<Ch2L4State, Map<String, Int>> {
        val taken = Part.entries.first { it.checkpoint == part.checkpoint }
        return if (taken == Part.FUSES) Ch2L4State.OFFICES to emptyMap() else taken.state to countersAt(taken)
    }

    /** The part a player is in: [inChamber] past the survivors' corridor, [enraged] Pale Man 14 half beaten. Null once he is dead. */
    fun current(state: Ch2L4State, counters: Map<String, Int>, inChamber: Boolean = false, enraged: Boolean = false): Part? {
        fun on(key: String) = (counters[key] ?: 0) != 0
        return when (state) {
            Ch2L4State.START, Ch2L4State.OFFICES, Ch2L4State.DOCK -> when (Ch2L4Tasks.Task.entries.firstOrNull { !Ch2L4Tasks.done(counters, it) }) {
                Ch2L4Tasks.Task.FUSES -> Part.FUSES
                Ch2L4Tasks.Task.CASSETTE -> Part.TAPE
                Ch2L4Tasks.Task.CARGO -> Part.CARGO
                else -> Part.TASKLIST
            }
            Ch2L4State.DIRECTOR -> when {
                !on(Ch2L4Tasks.RUN_SAFE) -> Part.RUN
                !on(Ch2L4Tasks.DIRECTOR_DOWN) -> Part.DIRECTOR
                counters[Ch2L4Tasks.REMATCH] == Ch2L4Tasks.REMATCH_WON -> Part.STAIRS
                on(Ch2L4Tasks.REMATCH) -> Part.REMATCH
                else -> Part.SCARE
            }
            Ch2L4State.BUNKER -> {
                val room = counters[Ch2L4Tasks.HOUSE_ROOM] ?: 0
                when {
                    room >= Ch2L4Room.OUT.number -> if (inChamber) Part.CHAMBER else Part.SURVIVORS
                    room >= Ch2L4Room.BEDROOM.number -> if (on(Ch2L4Tasks.HOUSE_EXIT)) Part.SURVIVORS else Part.RADIOS
                    room >= Ch2L4Room.LIVING.number -> Part.FLOOR
                    room >= Ch2L4Room.DINING.number -> Part.PORTRAITS
                    else -> Part.GAS
                }
            }
            Ch2L4State.STUDIO -> when {
                counters[Ch2L4Tasks.BOSS] == Ch2L4Tasks.BOSS_WON -> null
                !on(Ch2L4Tasks.BOSS_SEEN) -> Part.BOSS_INTRO
                enraged -> Part.BOSS_2
                else -> Part.BOSS_1
            }
        }
    }
}
