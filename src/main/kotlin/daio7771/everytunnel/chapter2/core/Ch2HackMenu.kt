package daio7771.everytunnel.chapter2.core

/**
 * What the test menu offers (Chapter 2 only; the screen is `chapter2.client.Ch2HackMenuScreen`, and it exists in test jars only: `DevWorlds.commands`).
 * Plain Kotlin: a list of [Section]s, each a column of buttons; a button is an [Action], one or more of the debug commands the game already has,
 * sent as the player's own (so they still ask for operator level 2, like typed ones). Nothing here changes the game: a new button is a new line.
 *
 * Their labels are lang keys ([sectionKey], [actionKey]).
 */
object Ch2HackMenu {

    /** A button: [commands] are sent in order, without the leading `/`. */
    class Action(val id: String, val commands: List<String>) {
        constructor(id: String, command: String) : this(id, listOf(command))
    }

    /** A column of buttons; [closesScreen]: the menu closes after a click, so the result (a new place, a scene) is seen at once. */
    class Section(val id: String, val closesScreen: Boolean, val actions: List<Action>)

    private const val KEY_PREFIX = "every_tunnel.ch2.hack"

    fun sectionKey(section: Section): String = "$KEY_PREFIX.section.${section.id}"

    fun actionKey(action: Action): String = "$KEY_PREFIX.action.${action.id}"

    /** The words that start every command the menu sends (what the debug commands are called). */
    val commandRoots: Set<String> = setOf("everytunnel", "et", "give")

    /** The most one value of `resources set` can be: the command cuts it to the real maximum. */
    private const val FULL = 100000

    val sections: List<Section> = listOf(
        Section(
            "levels", closesScreen = true,
            actions = listOf(
                Action("prologue", "everytunnel prologue"),
                Action("l1", "et ch2 l1 enter"),
                Action("l2", "et ch2 l2 enter"),
                Action("l3", "et ch2 l3 enter"),
            ),
        ),
        Section(
            "skip", closesScreen = true,
            actions = listOf(
                Action("l1_skip", "et ch2 l1 skip"),
                Action("l2_skip", "et ch2 l2 skip"),
                Action("l3_cp1", "et ch2 l3 goto reception_wake"),
                Action("l3_cp2", "et ch2 l3 goto cp2_pillars"),
                Action("l3_cp3", "et ch2 l3 goto cp3_ventilation"),
                Action("l3_cp4", "et ch2 l3 goto cp4_white_room"),
                Action("l3_garages", "et ch2 l3 goto garage_1_in"),
                Action("l3_door", "et ch2 l3 door open"),
            ),
        ),
        Section(
            "l3_end", closesScreen = true,
            actions = listOf(
                Action("l3_chase", "et ch2 l3 goto cp5_chase"),
                Action("l3_exit", "et ch2 l3 goto exit_door"),
                Action("l3_past", "et ch2 l3 goto past_arrival"),
                Action("l3_lib_arrive", "et ch2 l3 library arrive"),
                Action("l3_lib_start", "et ch2 l3 library start"),
                Action("l3_lib_fill", "et ch2 l3 library fill"),
                Action("l3_lib_end", "et ch2 l3 library end"),
                Action("l3_final_door", "et ch2 l3 goto library_gate_door"),
            ),
        ),
        Section(
            "survival", closesScreen = false,
            actions = listOf(
                Action("batteries", "give @s every_tunnel:battery 4"),
                Action("water", "give @s every_tunnel:water_bottle 4"),
                Action(
                    "food",
                    listOf("give @s every_tunnel:food_plate 2", "give @s every_tunnel:food_popcorn 2", "give @s every_tunnel:food_snack 2"),
                ),
                Action(
                    "refill",
                    listOf(
                        "everytunnel resources set stamina $FULL",
                        "everytunnel resources set thirst $FULL",
                        "everytunnel resources set battery $FULL",
                    ),
                ),
            ),
        ),
    )

    /** Every lang key the menu uses, with the title, the note under it and the key's name in Controls. */
    fun langKeys(): List<String> =
        listOf("key.every_tunnel.hack_menu", "$KEY_PREFIX.title", "$KEY_PREFIX.note") +
            sections.flatMap { section -> listOf(sectionKey(section)) + section.actions.map(::actionKey) }
}
