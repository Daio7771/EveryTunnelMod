package daio7771.everytunnel.chapter2.level3.core

import daio7771.everytunnel.common.util.JsonFields

/**
 * The way from the Ventilation to the white area (F9a, `level.json` `exit`): the duct ends in a metal EXIT door that never opens. When a player gets within
 * [triggerDistance] blocks of it ([doorAnchor]) the floor of the duct's last stretch ([floorGate], a plan gate over the white pit [pitZone]) cracks for
 * [crackSeconds] and then falls away; whoever is over it drops into the white and the hop `tp_escape` ([Ch2L3WhiteArea.hops]) takes them to the White Room.
 * Once nobody is within [holdDistance] of the door (or in the pit) for [resealSeconds] the floor is whole again. Every number is a placeholder to tune in the test.
 */
data class Ch2L3ExitRules(
    val doorAnchor: String,
    val floorGate: String,
    val pitZone: String,
    val triggerDistance: Double,
    val crackSeconds: Double,
    val holdDistance: Double,
    val resealSeconds: Double,
) {
    fun anchorNames(): List<String> = listOf(doorAnchor)

    fun zoneNames(): List<String> = listOf(pitZone)

    companion object {
        /** Reads `exit` of the level's top-level fields [top] (problems go to its list); null if the block is missing or lacks its anchor, gate or zone. */
        fun parse(top: JsonFields): Ch2L3ExitRules? {
            if (!top.has("exit")) return null
            val f = top.child("exit")
            val door = f.requiredString("doorAnchor")
            val gate = f.requiredString("floorGate")
            val pit = f.requiredString("pitZone")
            val trigger = f.double("triggerDistance", 6.0, min = 1.0, max = 30.0)
            val crack = f.double("crackSeconds", 1.4, min = 0.0, max = 10.0)
            val hold = f.double("holdDistance", 10.0, min = 1.0, max = 60.0)
            val reseal = f.double("resealSeconds", 4.0, min = 0.5, max = 60.0)
            f.reportUnknownKeys()
            if (hold < trigger) top.problems += "exit: holdDistance ($hold) is less than triggerDistance ($trigger): the floor would shut under a player it is cracking for"
            return if (door == null || gate == null || pit == null) null else Ch2L3ExitRules(door, gate, pit, trigger, crack, hold, resealSeconds = reseal)
        }
    }
}

/**
 * The breaking floor as plain code (F9a): a three-phase clock fed once a tick with who is near. The world (the blocks, the sounds, the particles) is
 * `platform.Ch2L3Exit`; the fall's hop is `platform.Ch2L3Teleports`.
 */
object ArchiveExit {

    enum class Phase { SHUT, CRACKING, OPEN }

    /** What the clock does this tick: nothing, [CRACK] begins, [COLLAPSE] makes the floor air, [RESEAL] makes it whole again. */
    enum class Event { NONE, CRACK, COLLAPSE, RESEAL }

    /** The phase and the ticks left in it (cracking: until the collapse; open: ticks nobody has been around, until the reseal). */
    data class State(val phase: Phase = Phase.SHUT, val ticks: Int = 0)

    data class Step(val state: State, val event: Event)

    /** The ticks the floor cracks before it falls. */
    fun crackTicks(rules: Ch2L3ExitRules): Int = ArchiveTeleports.ticks(rules.crackSeconds)

    /** The ticks nobody must be around for the open floor to be made whole. */
    fun resealTicks(rules: Ch2L3ExitRules): Int = maxOf(1, ArchiveTeleports.ticks(rules.resealSeconds))

    /**
     * One tick. [nearest] is the distance from the door of the nearest player who is playing the level at the duct's height (null if there is none), [inPit] whether
     * one is in the pit. A crack that has begun always ends in the collapse, whoever walks away: the pit is the way on, never a trap.
     */
    fun step(rules: Ch2L3ExitRules, state: State, nearest: Double?, inPit: Boolean): Step = when (state.phase) {
        Phase.SHUT ->
            if (nearest != null && nearest <= rules.triggerDistance) Step(State(Phase.CRACKING, crackTicks(rules)), Event.CRACK) else Step(state, Event.NONE)
        Phase.CRACKING ->
            if (state.ticks > 1) Step(State(Phase.CRACKING, state.ticks - 1), Event.NONE) else Step(State(Phase.OPEN, 0), Event.COLLAPSE)
        Phase.OPEN -> {
            val occupied = inPit || (nearest != null && nearest <= rules.holdDistance)
            val idle = if (occupied) 0 else state.ticks + 1
            if (idle >= resealTicks(rules)) Step(State(Phase.SHUT, 0), Event.RESEAL) else Step(State(Phase.OPEN, idle), Event.NONE)
        }
    }

    /** The patches of the duct's walls that turn white as the floor cracks: the plan's gates `exit_peel_1` to `exit_peel_<PEEL_PATCHES>`, the one nearest the door first. */
    const val PEEL_PATCHES = 6

    fun peelGate(n: Int): String = "exit_peel_$n"

    /** How many patches are white [progress] of the way through the crack (0 to 1): none as it begins, all as the floor falls. */
    fun peeled(progress: Double): Int = (progress * PEEL_PATCHES).toInt().coerceIn(0, PEEL_PATCHES)

    /** How far through the crack it is, 0 as it begins to 1 as it falls (for the sounds and the particles). */
    fun crackProgress(rules: Ch2L3ExitRules, state: State): Double {
        if (state.phase != Phase.CRACKING) return if (state.phase == Phase.OPEN) 1.0 else 0.0
        val total = maxOf(1, crackTicks(rules))
        return 1.0 - (state.ticks - 1).coerceAtLeast(0).toDouble() / total
    }
}
