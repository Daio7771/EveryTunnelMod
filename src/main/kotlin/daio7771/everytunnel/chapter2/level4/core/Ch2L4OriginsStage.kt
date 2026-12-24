package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.chapter2.level4.core.Ch2L4NewsStage.Blend
import daio7771.everytunnel.chapter2.level4.core.Ch2L4NewsStage.Layer
import daio7771.everytunnel.chapter2.level4.core.Ch2L4OriginsScript.FADE_AT
import daio7771.everytunnel.chapter2.level4.core.Ch2L4OriginsScript.LENGTH
import daio7771.everytunnel.chapter2.level4.core.Ch2L4OriginsScript.LIGHT_AT
import daio7771.everytunnel.chapter2.level4.core.Ch2L4OriginsScript.PUSH_AT
import daio7771.everytunnel.chapter2.level4.core.Ch2L4OriginsScript.PUSH_END
import daio7771.everytunnel.chapter2.level4.core.Ch2L4OriginsScript.TILT_AT
import daio7771.everytunnel.chapter2.level4.core.Ch2L4OriginsScript.TILT_END
import daio7771.everytunnel.chapter2.level4.core.Ch2L4OriginsScript.TITLE_AT
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/**
 * A frame of Masterface's broadcast as flat quads, in screen heights from the screen's centre (x right, y down): the poster's layers
 * (`origins_art.py`) pushed in at different rates, the head tilting about the neck, and over them what a television of 1993 did to a picture:
 * lines that wander and tear, a ghost of the image, lifted blacks, scanlines, noise and a rolling bar. The dust in the lamp's light is squares.
 */
object Ch2L4OriginsStage {

    /** The pictures' shape; on a wider screen they are cropped at top and bottom, on a taller one at the sides. */
    private const val CANVAS = 16.0 / 9.0

    /** Horizontal strips of each layer: each can be shifted on its own. */
    private const val ROWS = 120

    /** Where the push closes in on, and the neck the head tilts about (shares of the picture). */
    private const val FOCUS_V = 0.36
    private const val NECK_V = 0.352
    private const val TILT_DEGREES = 7.0

    /** The title's and the station's captions' pictures, width to height. */
    const val TITLE_SHAPE = 1200.0 / 360.0
    const val LIVE_SHAPE = 640.0 / 96.0
    const val DATE_SHAPE = 1280.0 / 96.0

    /** How high the captions stand on the screen (screen heights). */
    private const val CAPTION = 0.052

    /** The render is dark: this much brighter. */
    private const val GAIN = 1.12

    private fun smooth(x: Double): Double = x.coerceIn(0.0, 1.0).let { it * it * (3 - 2 * it) }

    /** A number in 0..1 that is always the same for the same two whole numbers. */
    fun chance(a: Int, b: Int): Double {
        var n = a * 374761393 + b * 668265263
        n = (n xor (n ushr 13)) * 1274126177
        return ((n xor (n ushr 16)) and 0xFFFFFF) / 16777215.0
    }

    fun push(tick: Double): Double = smooth((tick - PUSH_AT) / (PUSH_END - PUSH_AT))

    fun tilt(tick: Double): Double = TILT_DEGREES * smooth((tick - TILT_AT) / (TILT_END - TILT_AT))

    /** The bulb over him: it catches as the switch is thrown, and now and then falters. */
    fun light(tick: Double): Double {
        val on = tick - LIGHT_AT
        if (on < 0) return 0.0
        if (on < 8) return listOf(1.15, 1.0, 0.15, 0.1, 0.8, 0.35, 0.95, 1.0)[on.toInt()]
        val step = floor(tick / 2).toInt()
        val falter = if (chance(step / 6, 11) > 0.86 && chance(step, 12) > 0.45) 0.22 else 0.0
        return 1.0 - falter + 0.025 * sin(tick * 2.3)
    }

    /** How far the line of the picture at [y] is shifted: the tape's wander, and a tear that comes now and then. */
    fun jitter(y: Double, tick: Double): Double {
        val step = floor(tick / 2).toInt()
        var shift = 0.0006 * sin(y * 90 + tick * 1.7) + 0.0009 * (chance(floor(y * ROWS).toInt(), step) - 0.5)
        if (chance(step / 3, 5) > 0.82) {
            val at = chance(step / 3, 6) - 0.5
            val d = abs(y - at)
            if (d < 0.025) shift += 0.022 * (1 - d / 0.025) * (chance(step / 3, 7) - 0.5) * 2
        }
        if (y > 0.455) shift -= 0.012 * (y - 0.455) / 0.045 + 0.006 * chance(floor(y * 400).toInt(), step)
        return shift
    }

    private class Quads {
        private var data = FloatArray(1024)
        private var at = 0

        fun corner(x: Double, y: Double, u: Double, v: Double, r: Double, g: Double, b: Double, a: Double) {
            if (at + Ch2L4NewsStage.STRIDE > data.size) data = data.copyOf(data.size * 2)
            for (value in doubleArrayOf(x, y, u, v, r, g, b, a)) data[at++] = value.toFloat()
        }

        /** An upright rectangle, counter to the clock from its upper left, showing [u0]..[u1] x [v0]..[v1]. */
        fun rect(x0: Double, y0: Double, x1: Double, y1: Double, rgba: DoubleArray, u0: Double = 0.0, v0: Double = 0.0, u1: Double = 1.0, v1: Double = 1.0) {
            val (r, g, b, a) = rgba
            corner(x0, y0, u0, v0, r, g, b, a)
            corner(x0, y1, u0, v1, r, g, b, a)
            corner(x1, y1, u1, v1, r, g, b, a)
            corner(x1, y0, u1, v0, r, g, b, a)
        }

        fun done(): FloatArray = data.copyOf(at)
    }

    /** One of the poster's layers, grown by [grow] of its size about the focus, its head turned [degrees] about the neck, in strips. */
    private fun picture(name: String, tick: Double, width: Double, grow: Double, degrees: Double, exposure: Double, rgba: DoubleArray, aside: Double): Layer {
        val quads = Quads()
        val height = width / CANVAS
        val focus = (FOCUS_V - 0.5) * height
        val neck = (NECK_V - 0.5) * height
        val scale = 1.0 + grow * push(tick)
        val c = cos(degrees * PI / 180)
        val s = sin(degrees * PI / 180)
        val (r, g, b, a) = rgba
        fun corner(u: Double, v: Double) {
            var x = (u - 0.5) * width
            var y = (v - 0.5) * height
            if (degrees != 0.0) {
                val dy = y - neck
                val turned = x * c - dy * s
                y = neck + x * s + dy * c
                x = turned
            }
            x *= scale
            y = focus + (y - focus) * scale
            quads.corner(x + jitter(y, tick) + aside, y, u, v, r, g, b, a)
        }
        for (row in 0 until ROWS) {
            val top = row / ROWS.toDouble()
            val bottom = (row + 1) / ROWS.toDouble()
            corner(0.0, top)
            corner(0.0, bottom)
            corner(1.0, bottom)
            corner(1.0, top)
        }
        return Layer(name, Blend.ALPHA, quads.done(), 0f, (exposure * GAIN).toFloat())
    }

    private fun office(out: MutableList<Layer>, tick: Double, width: Double, exposure: Double, rgba: DoubleArray, aside: Double) {
        out += picture("room", tick, width, 0.13, 0.0, exposure, rgba, aside)
        out += picture("body", tick, width, 0.17, 0.0, exposure, rgba, aside)
        out += picture("head", tick, width, 0.17, tilt(tick), exposure, rgba, aside)
        out += picture("table", tick, width, 0.22, 0.0, exposure, rgba, aside)
    }

    /** Squares of dust adrift in the cone of light over him. */
    private fun dust(tick: Double, light: Double): Layer {
        val quads = Quads()
        for (i in 0 until 70) {
            val y = -0.46 + ((chance(i, 1) + tick * (0.0006 + 0.001 * chance(i, 2))) % 1.0) * 0.8
            val spread = 0.07 + (y + 0.5) * 0.42
            val x = (chance(i, 3) - 0.5) * 2 * spread + 0.012 * sin(tick * 0.04 + i)
            val size = 0.0022 + 0.0028 * chance(i, 4)
            val glow = light * (0.22 + 0.3 * chance(i, 5)) * (0.6 + 0.4 * sin(tick * 0.11 + i * 2.0))
            quads.rect(x, y, x + size, y + size, doubleArrayOf(1.0, 0.92, 0.75, max(0.0, glow)))
        }
        return Layer(null, Blend.ADD, quads.done(), 0f, 1f)
    }

    /** The station's captions: that it is live (its red square blinking) at the upper left, the date and the hour at the lower. */
    private fun captions(out: MutableList<Layer>, tick: Double, aspect: Double) {
        val left = -aspect / 2 + 0.05
        val white = doubleArrayOf(1.0, 1.0, 1.0, 1.0)
        val shift = jitter(-0.41, tick)
        if (tick % 20 < 14) {
            val dot = Quads()
            dot.rect(left + shift, -0.431, left + shift + 0.034, -0.397, doubleArrayOf(0.84, 0.16, 0.12, 1.0))
            out += Layer(null, Blend.ALPHA, dot.done(), 0f, 1f)
        }
        val live = Quads()
        live.rect(left + 0.048 + shift, -0.44, left + 0.048 + shift + CAPTION * LIVE_SHAPE, -0.44 + CAPTION, white)
        out += Layer("live", Blend.ALPHA, live.done(), 0f, 1f)
        val date = Quads()
        date.rect(left, 0.352, left + CAPTION * DATE_SHAPE, 0.352 + CAPTION, white)
        out += Layer("date", Blend.ALPHA, date.done(), 0f, 1f)
    }

    /** What the set adds to any picture: noise, scanlines and the bar that rolls down it. */
    private fun television(out: MutableList<Layer>, tick: Double, aspect: Double, strength: Double) {
        val step = tick.toInt()
        val noise = Quads()
        val u = chance(step, 21)
        val v = chance(step, 22)
        noise.rect(-aspect / 2, -0.5, aspect / 2, 0.5, doubleArrayOf(1.0, 1.0, 1.0, 0.11 * strength), u, v, u + aspect * 2.1, v + 2.1)
        out += Layer("noise", Blend.ALPHA, noise.done(), 0f, 1f)
        val lines = Quads()
        lines.rect(-aspect / 2, -0.5, aspect / 2, 0.5, doubleArrayOf(1.0, 1.0, 1.0, 0.75 * strength), 0.0, 0.0, 1.0, 270.0)
        out += Layer("scan", Blend.ALPHA, lines.done(), 0f, 1f)
        val bar = Quads()
        val at = -0.62 + (tick * 0.009) % 1.24
        bar.rect(-aspect / 2, at, aspect / 2, at + 0.11, doubleArrayOf(0.8, 0.85, 1.0, 0.028 * strength))
        out += Layer(null, Blend.ADD, bar.done(), 0f, 1f)
    }

    fun frame(tick: Double, aspect: Double): List<Layer> {
        val out = mutableListOf<Layer>()
        val width = max(aspect, CANVAS)
        if (Ch2L4OriginsScript.isOnAir(tick)) {
            val light = light(tick)
            office(out, tick, width, light, doubleArrayOf(1.0, 1.0, 1.0, 1.0), 0.0)
            // The ghost a signal left to the right of itself, and the colour that lagged behind on the left.
            office(out, tick, width, light, doubleArrayOf(1.0, 0.5, 0.45, 0.18), 0.01)
            office(out, tick, width, light, doubleArrayOf(0.4, 0.8, 1.0, 0.13), -0.006)
            val lift = Quads()
            lift.rect(-aspect / 2, -0.5, aspect / 2, 0.5, doubleArrayOf(0.035, 0.04, 0.055, light.coerceAtMost(1.0)))
            out += Layer(null, Blend.ADD, lift.done(), 0f, 1f)
            out += dust(tick, light.coerceAtMost(1.0))
            captions(out, tick, aspect)
            television(out, tick, aspect, 1.0)
        } else if (tick >= TITLE_AT && tick < LENGTH) {
            val alpha = (1.0 - (tick - FADE_AT) / (LENGTH - FADE_AT)).coerceIn(0.0, 1.0)
            val wide = 1.1
            val title = Quads()
            val shift = jitter(-0.05, tick)
            title.rect(-wide / 2 + shift, -0.05 - wide / TITLE_SHAPE / 2, wide / 2 + shift, -0.05 + wide / TITLE_SHAPE / 2, doubleArrayOf(1.0, 1.0, 1.0, alpha))
            out += Layer("title", Blend.ALPHA, title.done(), 0f, 1f)
            television(out, tick, aspect, 0.55 * alpha)
        }
        return out
    }
}
