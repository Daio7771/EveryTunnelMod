package daio7771.everytunnel.chapter2.level4.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class Ch2L4OriginsScriptTest {

    private val script = Ch2L4OriginsScript
    private val stage = Ch2L4OriginsStage
    private val pictures = File("src/main/resources/assets/every_tunnel/textures/gui/origins")

    @Test
    fun `it lasts about fifteen seconds and its moments follow one another`() {
        assertTrue(script.timeline().cutscene.totalTicks in 260..320, "${script.timeline().cutscene.totalTicks} ticks")
        val moments = listOf(script.LIGHT_AT, script.PUSH_AT, script.PUSH_END, script.TILT_END, script.BLACK_AT, script.TITLE_AT, script.FADE_AT, script.LENGTH)
        assertEquals(moments.sorted(), moments)
    }

    @Test
    fun `he speaks while he is on screen, one sentence after the other, the second as the mask tilts`() {
        val lines = script.timeline().lines
        assertEquals(2, lines.size)
        assertTrue(lines.all { script.isOnAir(it.start.toDouble()) })
        assertTrue(lines[0].end < lines[1].start, "the two sentences overlap")
        assertTrue(lines[1].start < script.TILT_END && lines[1].end > script.TILT_AT, "the second misses the tilt")
        assertTrue(lines[1].end <= script.TITLE_AT, "the second is cut by the title")
        for ((index, line) in lines.withIndex()) assertEquals(script.voiceId(index), line.line.id)
    }

    @Test
    fun `every subtitle has its text in both languages`() {
        val subtitles = script.timeline().subtitles
        assertEquals(2, subtitles.size)
        for (lang in listOf("en_us", "es_es")) {
            val file = File("src/main/resources/assets/every_tunnel/lang/$lang.json").readText()
            for (subtitle in subtitles) assertTrue("\"${subtitle.key}\"" in file, "${subtitle.key} missing from $lang")
        }
    }

    @Test
    fun `the light comes on with the switch and the mask only tilts at the end`() {
        assertEquals(0.0, stage.light(script.LIGHT_AT - 1.0))
        assertTrue(stage.light(script.LIGHT_AT + 20.0) > 0.0)
        assertEquals(0.0, stage.tilt(script.TILT_AT.toDouble()))
        assertTrue(stage.tilt(script.TILT_END.toDouble()) in 3.0..10.0, "a few degrees")
        assertEquals(0.0, stage.push(script.PUSH_AT.toDouble()))
        assertEquals(1.0, stage.push(script.PUSH_END.toDouble()))
    }

    @Test
    fun `every frame is made of whole quads with sound numbers, and of pictures that are there`() {
        for (aspect in listOf(4.0 / 3.0, 16.0 / 9.0, 21.0 / 9.0)) {
            for (tick in 0..script.LENGTH step 3) {
                for (layer in stage.frame(tick + 0.5, aspect)) {
                    assertEquals(0, layer.vertices.size % (4 * Ch2L4NewsStage.STRIDE))
                    assertTrue(layer.vertices.all { it.isFinite() }, "a broken number in ${layer.texture} at $tick")
                    val name = layer.texture ?: continue
                    val files = if (name == "title") listOf("title_en", "title_es") else listOf(name)
                    for (file in files) assertTrue(File(pictures, "$file.png").isFile, "$file is missing")
                }
            }
        }
        assertTrue(pictures.listFiles()!!.sumOf { it.length() } < 4_000_000, "the pictures weigh too much for the jar")
    }

    @Test
    fun `black before the light and between the picture and the title`() {
        assertTrue(stage.frame(10.0, 16.0 / 9.0).isEmpty())
        assertTrue(stage.frame(script.BLACK_AT + 1.0, 16.0 / 9.0).isEmpty())
        assertTrue(stage.frame(script.TITLE_AT + 1.0, 16.0 / 9.0).any { it.texture == "title" })
    }

    @Test
    fun `the office fills a 16 to 9 screen all through, however the tape wanders`() {
        for (tick in script.LIGHT_AT until script.BLACK_AT) {
            val room = stage.frame(tick.toDouble(), 16.0 / 9.0).first { it.texture == "room" }.vertices
            val xs = room.indices.step(Ch2L4NewsStage.STRIDE).map { room[it] }
            // Tears aside (a few strips, for a tick or two), the picture reaches the screen's sides.
            assertTrue(xs.count { it < -0.86f } > 0 && xs.count { it > 0.86f } > 0, "the room ends at $tick")
        }
    }
}
