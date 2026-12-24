package daio7771.everytunnel.chapter2.level4.core

import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import daio7771.everytunnel.chapter2.level4.core.Ch2L4CreditsChalk as Chalk
import daio7771.everytunnel.chapter2.level4.core.Ch2L4CreditsScript as Script

class Ch2L4CreditsScriptTest {

    private fun resource(path: String) = assertNotNull(javaClass.getResource("/assets/every_tunnel/$path"), "$path is missing")

    private val art = Chalk.parse(resource("credits/ch2.json").readText())

    @Test
    fun `the parts follow one another and fill the length`() {
        assertEquals(Script.LENGTH, Script.DOOR_AT + Script.DOOR, 1e-9)
        assertEquals(Script.Part.INTRO, Script.moment(0.0).part)
        assertEquals(Script.Part.SCREEN, Script.moment(Script.SCREENS_AT).part)
        assertEquals(Script.SCREENS - 1, Script.moment(Script.TOOLS_AT - 0.01).index)
        assertEquals(Script.TOOLS - 1, Script.moment(Script.THANKS_AT - 0.01).index)
        assertEquals(Script.Part.THANKS, Script.moment(Script.THANKS_AT).part)
        assertEquals(Script.Part.DOOR, Script.moment(Script.LENGTH - 0.01).part)
        assertTrue(Script.KNOCK_AT + Script.BLOWS.last() < Script.BLACK_AT && Script.BLACK_AT < Script.DOOR)
        assertEquals(Script.SCREENS, Chalk.SCREENS.size)
        // Every drawing is finished while it can still be seen.
        for ((reveal, length) in listOf(Script.SCREEN_REVEAL to Script.SCREEN, Script.INTRO_REVEAL to Script.INTRO, Script.DOOR_REVEAL to Script.BLACK_AT)) {
            for (span in listOf(reveal.back, reveal.front, reveal.red, reveal.color)) assertTrue(span.from < span.to && span.to <= length - Chalk.Dust.OUT)
        }
    }

    @Test
    fun `the song is as long as the timing says, and the knocks come after it`() {
        val ogg = resource("sounds/music/ch2l4/credits_1.ogg").readBytes()
        fun find(mark: String, from: Int, step: Int): Int {
            var i = from
            while (i >= 0 && i + mark.length <= ogg.size) {
                if (mark.indices.all { ogg[i + it] == mark[it].code.toByte() }) return i
                i += step
            }
            error("no $mark in the song")
        }
        fun number(from: Int, bytes: Int): Long = (bytes - 1 downTo 0).fold(0L) { n, i -> n * 256 + (ogg[from + i].toInt() and 0xFF) }
        // The rate is in the Vorbis header at the start; the last page's position is the number of samples.
        val rate = number(find("vorbis", 0, 1) + 11, 4)
        val samples = number(find("OggS", ogg.size - 4, -1) + 6, 8)
        assertEquals(Script.SONG, samples.toDouble() / rate, 0.1)
        assertTrue(Script.DOOR_AT + Script.KNOCK_AT > Script.SONG + 1.0, "the knocks must come in silence")
        assertTrue(Script.DOOR_AT + Script.DOOR_LINE_AT < Script.SONG && Script.DOOR_LINE_AT < Script.BLACK_AT)
    }

    @Test
    fun `every drawing has its strokes on the canvas and its pictures`() {
        for (name in Chalk.SCREENS + listOf("intro", "door", "thanks")) {
            val drawing = art.drawing(name)
            assertTrue(!drawing.front.isEmpty, name)
            for (layer in listOf(drawing.back, drawing.front, drawing.red)) {
                for (stroke in layer.strokes) {
                    assertTrue(stroke.length > 0f, "$name: an empty stroke")
                    for (i in stroke.places.indices step 2) {
                        assertTrue(stroke.places[i] in -80f..art.width + 80f, "$name: x ${stroke.places[i]}")
                        assertTrue(stroke.places[i + 1] in -80f..art.height + 80f, "$name: y ${stroke.places[i + 1]}")
                    }
                }
            }
            val pictures = if (drawing.back.isEmpty) listOf("front", "mask") else listOf("back", "front", "mask")
            for (picture in pictures) {
                val image = ImageIO.read(resource("textures/gui/ch2_credits/${name}_$picture.png"))
                assertEquals(art.width * 3 to art.height * 3, image.width * 5 to image.height * 5, "${name}_$picture")
            }
        }
    }

    @Test
    fun `a layer is traced stroke by stroke, the last one as far as it has got`() {
        val layer = Chalk.Layer(listOf(Chalk.stroke(floatArrayOf(0f, 0f, 70f, 0f)), Chalk.stroke(floatArrayOf(0f, 10f, 30f, 10f))))
        assertEquals(100.0, layer.length, 1e-6)
        fun drawn(progress: Double): Double {
            var long = 0.0
            layer.trace(progress) { x0, _, x1, _, _, _ -> long += abs(x1 - x0) }
            return long
        }
        for (progress in listOf(0.0, 0.33, 0.5, 0.85, 1.0)) assertEquals(progress * 100.0, drawn(progress), 1e-4)
    }

    @Test
    fun `the dust comes off the drawing and lands on the next`() {
        val places = Chalk.Dust.places(art.drawing("director"))
        assertEquals(Chalk.Dust.COUNT, places.size)
        assertEquals(Chalk.Dust.COUNT, (0 until Chalk.Dust.COUNT).map { Chalk.Dust.target(it) }.toSet().size)
        for (i in listOf(0, 17, 699)) {
            val start = Chalk.Dust.travel(i, 0.0, 1.0, 2.0, 30.0, 40.0)
            val end = Chalk.Dust.travel(i, 1.0, 1.0, 2.0, 30.0, 40.0)
            assertEquals(1.0, start.first, 1e-6)
            assertEquals(2.0, start.second, 1e-6)
            assertEquals(30.0, end.first, 1e-6)
            assertEquals(40.0, end.second, 1e-6)
        }
    }

    @Test
    fun `the drawings and their words keep to their sides, between the bars`() {
        for (i in 0 until Script.SCREENS) {
            val box = Chalk.screenBox(i)
            for (u in listOf(0.0, 1.0)) {
                for (front in listOf(false, true)) {
                    val place = Chalk.place(box, front, u, 1, art.width, art.height)
                    assertTrue(place.left > 0 && place.left + art.width * place.scale < Chalk.VIEW_WIDTH)
                }
            }
            val words = Chalk.wordsLeft(i)
            assertTrue(words + Chalk.WORDS_WIDTH <= box.x || words >= box.x + box.width, "screen $i: words over the drawing")
        }
    }

    @Test
    fun `every text the credits ask for is in both languages`() {
        val keys = (1..Script.SCREENS).flatMap { listOf("screen.$it.name", "screen.$it.text") } +
            (1..Script.TOOLS).map { "tools.$it" } + listOf("title", "chapter", "door", "thanks")
        for (language in listOf("en_us", "es_es")) {
            val text = resource("lang/$language.json").readText()
            for (key in keys) assertTrue("\"every_tunnel.ch2.credits.$key\"" in text, "$language misses $key")
        }
    }
}
