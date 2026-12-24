package daio7771.everytunnel.chapter2.level4.core

import com.google.gson.JsonParser
import daio7771.everytunnel.chapter2.core.MapPlan
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The blocks of Level 4's plan as the jar has them (F1): the plan `tools/map/chapter2/ch2l4/generate.py --install` writes loads, and every block of the mod
 * that it places has its blockstate and its English and Spanish name; every sign text it holds has both languages. A block renamed in `layout.json` or a lang
 * key dropped shows here instead of as air or a raw key in game.
 */
class Ch2L4PlanBlocksTest {

    private val plan = MapPlan.load("data/every_tunnel/ch2/l4/map.json")
    private val assets = File("src/main/resources/assets/every_tunnel")

    private fun names(language: String): Set<String> =
        JsonParser.parseString(File(assets, "lang/$language.json").readText()).asJsonObject.keySet()

    @Test
    fun `every block of the mod that the plan places has a blockstate and a name in both languages`() {
        val english = names("en_us")
        val spanish = names("es_es")
        val ours = plan.allBlocks().filter { it.startsWith("every_tunnel:") }.map { it.removePrefix("every_tunnel:").substringBefore('[') }.toSortedSet()
        assertTrue(ours.isNotEmpty(), "the plan places none of the mod's blocks")
        for (name in ours) {
            assertTrue(File(assets, "blockstates/$name.json").isFile, "$name: no blockstate (run tools/blocks/common/generate.py)")
            assertTrue("block.every_tunnel.$name" in english, "$name: no English name (tools/lang/src)")
            assertTrue("block.every_tunnel.$name" in spanish, "$name: no Spanish name (tools/lang/src)")
        }
        for (name in listOf("dock_floor", "dock_wall", "dock_wall_upper", "dock_ceiling", "container_red", "dock_shelf", "office97_carpet", "office97_wall", "office97_trim", "office97_ceiling")) {
            assertTrue(name in ours, "$name is not in the plan")
        }
    }

    @Test
    fun `every sign text of the plan has an English and a Spanish line`() {
        val english = names("en_us")
        val spanish = names("es_es")
        assertTrue(plan.texts.isNotEmpty(), "the plan holds no sign")
        for (t in plan.texts) {
            assertTrue(t.text in english, "${t.text}: no English text")
            assertTrue(t.text in spanish, "${t.text}: no Spanish text")
        }
    }
}
