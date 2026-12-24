package daio7771.everytunnel.chapter2.level3.core

import com.google.gson.JsonParser
import daio7771.everytunnel.chapter2.core.MapPlan
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The blocks of Level 3's plan as the jar has them (F9): every block of the mod that the plan places (the styles' blocks, the gates' states, the fills) has its
 * blockstate and its English and Spanish name. A block renamed in `layout.json` or `decor.py`, or a lang key dropped, shows here instead of as air or a raw key in game.
 */
class Ch2L3PlanBlocksTest {

    private val plan = MapPlan.load(Ch2L3Files.PLAN)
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
        for (name in listOf("lift_door", "lift_cab", "white_door", "chase_wall", "chase_floor", "office_parquet", "office_parquet_worn", "office_panel", "office_trim", "office_wallpaper", "office_wallpaper_stained", "office_ceiling", "theater_stage", "theater_carpet", "theater_curtain", "theater_screen", "theater_booth", "theater_seat", "archive_linoleum", "archive_linoleum_worn", "archive_cabinet", "archive_cabinet_scuffed", "archive_trim", "archive_shelf", "archive_shelf_boxes", "archive_ceiling", "archive_boxes", "office_shelf", "office_desk_wood", "office_desk_top", "ceiling_pipe", "big_door_leaf", "big_door_frame")) assertTrue(name in ours, "$name is not in the plan")
    }
}
