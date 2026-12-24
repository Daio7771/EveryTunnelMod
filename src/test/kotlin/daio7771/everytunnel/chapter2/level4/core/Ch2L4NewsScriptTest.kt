package daio7771.everytunnel.chapter2.level4.core

import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class Ch2L4NewsScriptTest {

    private val script = Ch2L4NewsScript

    @Test
    fun `it lasts about three quarters of a minute and ends on black`() {
        val timeline = script.timeline()
        assertEquals(script.LENGTH + 20, timeline.cutscene.totalTicks)
        assertTrue(timeline.cutscene.totalTicks in 800..1000, "${timeline.cutscene.totalTicks} ticks")
        assertEquals(1.0, timeline.blackAt(0.0))
        assertEquals(0.0, timeline.blackAt(400.0))
        assertEquals(1.0, timeline.blackAt(script.LENGTH.toDouble()))
    }

    @Test
    fun `each line is said on its own page, after it has landed and before the next one comes`() {
        val timeline = script.timeline()
        assertEquals(script.PAGES, timeline.lines.size)
        for ((page, said) in timeline.lines.withIndex()) {
            assertEquals(script.voiceId(page), said.line.id)
            assertTrue(said.start >= script.PAGE_AT[page] + script.SLIDE, "line ${page + 1} starts over the slide")
            val next = if (page + 1 < script.PAGES) script.PAGE_AT[page + 1] else script.FADE_AT + 20
            assertTrue(said.end < next, "line ${page + 1} ends at ${said.end}, after $next")
        }
    }

    @Test
    fun `the subtitles follow one another and every one has its text in both languages`() {
        val subtitles = script.timeline().subtitles
        assertTrue(subtitles.zipWithNext().all { (a, b) -> a.end <= b.start && a.start < a.end })
        for (lang in listOf("en_us", "es_es")) {
            val file = File("src/main/resources/assets/every_tunnel/lang/$lang.json").readText()
            for (subtitle in subtitles) assertTrue("\"${subtitle.key}\"" in file, "${subtitle.key} missing from $lang")
        }
    }

    @Test
    fun `the camera glides and never looks off the paper`() {
        var before = script.viewAt(0.0)
        for (tick in 1..script.LENGTH) {
            val now = script.viewAt(tick.toDouble())
            assertTrue(now.x in 0.0..script.PAGE_WIDTH.toDouble() && now.y in 0.0..script.PAGE_HEIGHT.toDouble(), "off the page at $tick")
            assertTrue(abs(now.x - before.x) < 20.0 && abs(now.y - before.y) < 30.0 && abs(now.span - before.span) < 45.0, "a jump at $tick")
            before = now
        }
    }

    @Test
    fun `the pages land one by one and every picture they need is there`() {
        assertEquals(1, script.pagesAt(0.0))
        assertEquals(script.PAGES, script.pagesAt(script.LENGTH.toDouble()))
        for (page in 1 until script.PAGES) {
            assertEquals(1.0, script.slide(page, script.PAGE_AT[page].toDouble()))
            assertEquals(0.0, script.slide(page, (script.PAGE_AT[page] + script.SLIDE).toDouble()))
            assertTrue(script.pageSound(script.PAGE_AT[page]))
        }
        val pictures = File("src/main/resources/assets/every_tunnel/textures/gui/news")
        val names = listOf("table", "paper", "tunnel") + (1..script.PAGES).flatMap { listOf("page_$it", "text_${it}_en", "text_${it}_es") }
        for (name in names) assertTrue(File(pictures, "$name.png").isFile, "$name is missing")
        assertTrue(pictures.listFiles()!!.sumOf { it.length() } < 8_000_000, "the pictures weigh too much for the jar")
    }

    @Test
    fun `every frame is made of whole quads with sound numbers, and of pictures that are there`() {
        val pictures = File("src/main/resources/assets/every_tunnel/textures/gui/news")
        for (tick in 10 until script.LENGTH step 7) {
            for (layer in Ch2L4NewsStage.frame(tick + 0.5, 16.0 / 9.0, 1080, "es")) {
                assertEquals(0, layer.vertices.size % (4 * Ch2L4NewsStage.STRIDE))
                assertTrue(layer.vertices.all { it.isFinite() }, "a broken number in ${layer.texture} at $tick")
                layer.texture?.let { assertTrue(File(pictures, "$it.png").isFile, "$it is missing") }
            }
        }
    }

    @Test
    fun `the table fills the screen, however wide, all through`() {
        for (tick in 10 until script.LENGTH step 5) {
            val camera = Ch2L4NewsStage.Camera(script.viewAt(tick.toDouble()))
            // The screen's corners between the bands, on a 21 to 9 screen, looked for on the table one and a half pictures wide.
            val table = Ch2L4NewsStage.frame(tick.toDouble(), 21.0 / 9.0, 1080, "en").first { it.texture == "table" }.vertices
            val xs = table.indices.filter { it % Ch2L4NewsStage.STRIDE == 0 }
            for ((x, y) in listOf(-1.17 to -0.38, 1.17 to -0.38, -1.17 to 0.38, 1.17 to 0.38)) {
                assertTrue(xs.any { (table[it] - x) * (if (x < 0) 1 else -1) <= 0 && (table[it + 1] - y) * (if (y < 0) 1 else -1) <= 0 }, "the table ends at $tick")
            }
            assertTrue(camera.z > 100.0)
        }
    }

    @Test
    fun `a page falls onto the table from above and lies still on it, over the one before`() {
        for (page in 1 until script.PAGES) {
            val at = script.PAGE_AT[page].toDouble()
            val heights = (0..script.SLIDE).map { Ch2L4NewsStage.height(Ch2L4NewsStage.pose(page, at + it), 0.0, 0.0) }
            assertTrue(heights.first() > 700.0 && heights.last() < 40.0, "$heights")
            val lying = Ch2L4NewsStage.pose(page, at + 200.0)
            val under = Ch2L4NewsStage.pose(page - 1, at + 200.0)
            assertTrue(Ch2L4NewsStage.height(lying, 0.0, 0.0) > Ch2L4NewsStage.height(under, 0.0, 0.0))
        }
    }

    @Test
    fun `the lamp is brightest under itself and falters only at the last sentence`() {
        val under = Ch2L4NewsStage.light(60.0, 120.0, 0.0, 0.0, 0.0)
        assertEquals(1.0, under, 1e-9)
        assertTrue(Ch2L4NewsStage.light(700.0, 1000.0, 0.0, 0.0, 0.0) < under)
        assertTrue((0..700).all { Ch2L4NewsStage.flicker(it.toDouble()) == 1.0 })
        assertTrue((704..775).any { Ch2L4NewsStage.flicker(it.toDouble()) < 0.7 })
    }

    @Test
    fun `it ends on the small story's photograph`() {
        val photo = script.STORY_PHOTO
        val end = script.viewAt(script.LENGTH.toDouble())
        assertTrue(end.x in photo.x..photo.x + photo.width && end.y in photo.y..photo.y + photo.height)
        assertTrue(end.span < 260.0)
    }
}
