package daio7771.everytunnel.chapter2.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class Ch2HackMenuTest {

    private val actions = Ch2HackMenu.sections.flatMap { it.actions }

    @Test
    fun `ids are unique and every button sends something`() {
        assertEquals(Ch2HackMenu.sections.map { it.id }.toSet().size, Ch2HackMenu.sections.size)
        assertEquals(actions.map { it.id }.toSet().size, actions.size, "an id repeats")
        for (action in actions) assertTrue(action.commands.isNotEmpty(), "${action.id} sends nothing")
    }

    @Test
    fun `commands are written like the debug commands, without a slash`() {
        for (command in actions.flatMap { it.commands }) {
            assertTrue(command.isNotBlank() && command == command.trim(), "'$command' has stray spaces")
            assertTrue(!command.startsWith("/"), "'$command' starts with a slash: the client sends it without")
            assertTrue(command.substringBefore(' ') in Ch2HackMenu.commandRoots, "'$command' is not a debug command")
        }
    }

    @Test
    fun `levels are the four of the chapter and the survival column stays open`() {
        val levels = Ch2HackMenu.sections.first { it.id == "levels" }
        assertEquals(listOf("prologue", "l1", "l2", "l3"), levels.actions.map { it.id })
        assertTrue(levels.closesScreen)
        assertTrue(!Ch2HackMenu.sections.first { it.id == "survival" }.closesScreen)
    }

    @Test
    fun `every label is in both lang files`() {
        for (file in listOf("en_us", "es_es")) {
            val text = Ch2HackMenuTest::class.java.getResourceAsStream("/assets/every_tunnel/lang/$file.json")!!.readBytes().decodeToString()
            for (key in Ch2HackMenu.langKeys()) assertTrue("\"$key\"" in text, "$file.json lacks $key")
        }
    }
}
