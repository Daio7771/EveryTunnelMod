package daio7771.everytunnel.chapter2.level4.core

import com.google.gson.JsonArray
import com.google.gson.JsonParser
import daio7771.everytunnel.chapter2.level4.core.Ch2L4CreditsScript as Script
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

/**
 * The drawings of Chapter 2's credits and how they move: strokes of chalk that are traced one after another ([Layer.trace]), shaking a
 * little as hand-drawn things do ([wobbleX]); a layer behind and one in front that slide against each other ([place]); and, between one
 * drawing and the next, the chalk coming off as dust that gathers into the new one ([Dust]). The strokes are
 * `assets/every_tunnel/credits/ch2.json`, written with the color pictures by `tools/gui/chapter2/credits_art.py` and read by [parse].
 * Screen places are those of a window of [VIEW_WIDTH] by [VIEW_HEIGHT] GUI pixels. Plain Kotlin, unit tested.
 */
object Ch2L4CreditsChalk {

    const val VIEW_WIDTH = 427.0
    const val VIEW_HEIGHT = 240.0
    const val CENTER_X = VIEW_WIDTH / 2.0

    /** The black bars above and below. */
    const val BAR = 58.0 / 3.0

    /** A stroke is cut into pieces about this long, in the drawing's units, so that it can bend as it shakes. */
    private const val STEP = 7.0

    private const val SHAKE = 1.3

    /** A stroke: its places (x0 y0 x1 y1 ...) and how far along it each of them is. */
    class Stroke(val places: FloatArray, val at: FloatArray) {
        val length: Float get() = at[at.size - 1]
    }

    class Layer(val strokes: List<Stroke>) {
        val length: Double = strokes.sumOf { it.length.toDouble() }
        val isEmpty: Boolean get() = strokes.isEmpty()

        /**
         * The pieces drawn when [progress] (0 to 1) of the whole length has been traced, in order: [piece] gets each one's ends, the number
         * of its stroke and that stroke's length.
         */
        fun trace(progress: Double, piece: (x0: Float, y0: Float, x1: Float, y1: Float, stroke: Int, length: Float) -> Unit) {
            var left = progress.coerceIn(0.0, 1.0) * length
            for ((k, stroke) in strokes.withIndex()) {
                if (left <= 0.0) return
                val p = stroke.places
                for (i in 1 until stroke.at.size) {
                    val from = stroke.at[i - 1]
                    if (from >= left) break
                    var x1 = p[i * 2]
                    var y1 = p[i * 2 + 1]
                    if (stroke.at[i] > left) {
                        val part = ((left - from) / (stroke.at[i] - from)).toFloat()
                        x1 = p[i * 2 - 2] + (x1 - p[i * 2 - 2]) * part
                        y1 = p[i * 2 - 1] + (y1 - p[i * 2 - 1]) * part
                    }
                    piece(p[i * 2 - 2], p[i * 2 - 1], x1, y1, k, stroke.length)
                }
                left -= stroke.length
            }
        }
    }

    class Drawing(val name: String, val back: Layer, val front: Layer, val red: Layer)

    data class Data(val width: Int, val height: Int, val drawings: Map<String, Drawing>) {
        fun drawing(name: String): Drawing = drawings.getValue(name)
    }

    /** The drawing of each screen, in order. */
    val SCREENS = listOf("scientist", "rowan", "catacombs", "archives", "dock", "director", "guard", "ending")

    /** A stroke through [places] (x0 y0 x1 y1 ...), cut into short pieces. */
    fun stroke(places: FloatArray): Stroke {
        val cut = ArrayList<Float>()
        val at = ArrayList<Float>()
        var walked = 0.0
        cut += places[0]
        cut += places[1]
        at += 0f
        for (i in 2 until places.size step 2) {
            val x = places[i - 2]
            val y = places[i - 1]
            val dx = places[i] - x
            val dy = places[i + 1] - y
            val long = hypot(dx.toDouble(), dy.toDouble())
            val pieces = (long / STEP).toInt().coerceAtLeast(1)
            for (n in 1..pieces) {
                val part = n.toFloat() / pieces
                cut += x + dx * part
                cut += y + dy * part
                at += (walked + long * part).toFloat()
            }
            walked += long
        }
        return Stroke(cut.toFloatArray(), at.toFloatArray())
    }

    fun parse(json: String): Data {
        val root = JsonParser.parseString(json).asJsonObject
        fun layer(strokes: JsonArray) = Layer(
            strokes.map { line -> line.asJsonArray.let { n -> stroke(FloatArray(n.size()) { n[it].asFloat }) } },
        )
        val drawings = root.getAsJsonObject("drawings").entrySet().associate { (name, value) ->
            val o = value.asJsonObject
            name to Drawing(name, layer(o.getAsJsonArray("back")), layer(o.getAsJsonArray("front")), layer(o.getAsJsonArray("red")))
        }
        val canvas = root.getAsJsonArray("canvas")
        return Data(canvas[0].asInt, canvas[1].asInt, drawings)
    }

    /* How far a place of the drawing is moved by the hand's shake; [seed] changes a few times a second. */
    fun wobbleX(x: Float, y: Float, seed: Double, amount: Double = SHAKE): Double = amount * (sin(y * 0.047 + seed) + 0.5 * sin(x * 0.11 + seed * 2.3))

    fun wobbleY(x: Float, y: Float, seed: Double, amount: Double = SHAKE): Double = amount * (sin(x * 0.053 + seed * 1.7) + 0.5 * sin(y * 0.13 + seed))

    // ---------------------------------------------------------------- where the drawings are

    /** A rectangle of the window. */
    data class Box(val x: Double, val y: Double, val width: Double, val height: Double)

    private const val WIDE = 640.0 / 3.0
    private const val HIGH = 170.0

    /** The box of a screen's drawing: to the left and to the right by turns, with the words on the other side. */
    fun screenBox(index: Int): Box = Box(if (index % 2 == 0) 14.0 else VIEW_WIDTH - 14.0 - WIDE, 35.0, WIDE, HIGH)

    /** Where the words of a screen start, and how wide they may be. */
    fun wordsLeft(index: Int): Double = if (index % 2 == 0) 236.0 else 15.0

    const val WORDS_WIDTH = 176

    val INTRO_BOX = Box(CENTER_X - 91.0, 58.0, 182.0, 145.0)
    val DOOR_BOX = Box(CENTER_X - WIDE / 2, 30.0, WIDE, HIGH)

    /** The place of a layer on the window: a point (x, y) of the drawing is at ([left] + x * [scale], [top] + y * [scale]). */
    data class Place(val left: Double, val top: Double, val scale: Double)

    /**
     * Where a layer of a drawing in [box] is when [u] (0 to 1) of its part has passed: the camera closes in and moves aside, the layer in
     * front more than the one behind and the other way, [turn] being 1 or -1. [width] and [height] are the drawing's.
     */
    fun place(box: Box, front: Boolean, u: Double, turn: Int, width: Int, height: Int): Place {
        val grow = 1.0 + (if (front) 0.07 else 0.02) * u
        val aside = (u - 0.5) * (if (front) -6.0 else 9.0) * turn
        val scale = box.width / width * grow
        return Place(box.x + box.width / 2 - width * scale / 2 + aside, box.y + box.height / 2 - height * scale / 2, scale)
    }

    // ---------------------------------------------------------------- the dust between drawings

    /** The chalk comes off a drawing in the last [OUT] seconds of its part and gathers into the next in its first [IN]. */
    object Dust {

        const val OUT = 1.4
        const val IN = 1.2
        const val COUNT = 700

        /** Places on a drawing's strokes, evenly spread, and whether each is of the layer in front. */
        fun places(drawing: Drawing): Array<Triple<Float, Float, Boolean>> {
            val layers = listOf(drawing.back to false, drawing.front to true)
            val total = layers.sumOf { it.first.length }
            val out = ArrayList<Triple<Float, Float, Boolean>>(COUNT)
            var walked = 0.0
            var next = total / COUNT / 2
            for ((layer, front) in layers) {
                for (stroke in layer.strokes) {
                    for (i in 1 until stroke.at.size) {
                        val end = walked + stroke.at[i]
                        while (next <= end && out.size < COUNT) {
                            out += Triple(stroke.places[i * 2], stroke.places[i * 2 + 1], front)
                            next += total / COUNT
                        }
                    }
                    walked += stroke.length
                }
            }
            while (out.size < COUNT) out += out.last()
            return out.toTypedArray()
        }

        /** Which place of the next drawing mote [i] goes to: not the one in the same order, so that they cross. */
        fun target(i: Int): Int = (i * 389) % COUNT

        /**
         * Where mote [i] is, [p] of the way from ([fromX], [fromY]) to ([toX], [toY]), slow at both ends and curving aside.
         */
        fun travel(i: Int, p: Double, fromX: Double, fromY: Double, toX: Double, toY: Double): Pair<Double, Double> {
            val k = Script.smooth(p)
            val curl = sin(p * Math.PI) * (hashed(i, 3) - 0.5) * 34.0
            val dx = toX - fromX
            val dy = toY - fromY
            val long = hypot(dx, dy).coerceAtLeast(1.0)
            return (fromX + dx * k - dy / long * curl) to (fromY + dy * k + dx / long * curl)
        }

        /** Where mote [i] hangs halfway between two drawings, having come off one at ([fromX], [fromY]) for the other at ([toX], [toY]). */
        fun cloud(i: Int, fromX: Double, fromY: Double, toX: Double, toY: Double): Pair<Double, Double> =
            ((fromX + toX) / 2 + (hashed(i, 1) - 0.5) * 70.0) to ((fromY + toY) / 2 + (hashed(i, 2) - 0.3) * 44.0)
    }

    /** The same number between 0 and 1 every time for [i] and [salt]. */
    fun hashed(i: Int, salt: Int): Double {
        val v = sin(i * 12.9898 + salt * 78.233) * 43758.5453
        return v - floor(v)
    }
}
