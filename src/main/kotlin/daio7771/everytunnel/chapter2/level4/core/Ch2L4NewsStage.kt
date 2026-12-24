package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.chapter2.level4.core.Ch2L4NewsScript.PAGE_HEIGHT
import daio7771.everytunnel.chapter2.level4.core.Ch2L4NewsScript.PAGE_WIDTH
import daio7771.everytunnel.chapter2.level4.core.Ch2L4NewsScript.TABLE_HEIGHT
import daio7771.everytunnel.chapter2.level4.core.Ch2L4NewsScript.TABLE_WIDTH
import daio7771.everytunnel.common.core.cutscene.Cutscene
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The table of the ending's newspapers in three dimensions: [frame] gives, for a moment of [Ch2L4NewsScript], everything to draw as flat
 * coloured and textured quads already seen by the camera, back to front, which `client.Ch2L4NewsView` only hands to the graphics card.
 *
 * Space is in page units: x right and y down the page from its upper left corner, z up off the table. A page is a sheet with a shape (its
 * corners curl, its fold stands up a little, it bends as it falls), lit by the lamp over it and shadowing what lies under it. What is out of
 * the lens's focus is drawn a second time from a smaller, softer level of the same picture. Pure and unit tested.
 */
object Ch2L4NewsStage {

    enum class Blend { ALPHA, MULTIPLY, ADD }

    /**
     * Quads of one picture ([texture] in the scene's folder of `textures/gui/`, null: plain colour): [vertices] holds [STRIDE] numbers for each corner (x and
     * y in screen heights from the screen's middle, u, v, red, green, blue, alpha), four corners to a quad. [softness]: the picture is
     * read no sharper than this mipmap level. [exposure] multiplies its colours, and may pass 1.
     */
    class Layer(val texture: String?, val blend: Blend, val vertices: FloatArray, val softness: Float = 0f, val exposure: Float = 1f) {
        /** The same quads showing another picture. */
        fun renamed(texture: String): Layer = Layer(texture, blend, vertices, softness, exposure)
    }

    const val STRIDE = 8

    /** The lens: the distance from which something one unit high fills the screen's height (30 degrees). The table's picture was taken with it. */
    const val LENS = 1.8660254

    /** Where the lamp hangs (`news_scenes.py`, TABLE_LAMP). */
    private const val LAMP_X = 60.0
    private const val LAMP_Y = 120.0
    private const val LAMP_Z = 1400.0

    // --- the camera -------------------------------------------------------------------------------

    /** A view's camera: its place, its axes, and how far off the point it looks at is. */
    class Camera(view: Ch2L4NewsScript.View) {
        val distance = view.span * LENS
        private val sp = sin(Math.toRadians(view.pitch))
        private val cp = cos(Math.toRadians(view.pitch))
        private val st = sin(Math.toRadians(view.turn))
        private val ct = cos(Math.toRadians(view.turn))
        val x = view.x + distance * sp * st
        val y = view.y + distance * sp * ct
        val z = distance * cp

        /** How far in front of the lens a point is. */
        fun depth(px: Double, py: Double, pz: Double): Double = -((px - x) * sp * st + (py - y) * sp * ct + (pz - z) * cp)

        /** Where a point falls on the screen, in screen heights right of and below its middle. */
        fun across(px: Double, py: Double, depth: Double): Double = ((px - x) * ct - (py - y) * st) / depth * LENS

        fun down(px: Double, py: Double, pz: Double, depth: Double): Double =
            ((px - x) * st * cp + (py - y) * ct * cp - (pz - z) * sp) / depth * LENS
    }

    // --- a page's shape ---------------------------------------------------------------------------

    /** How a page lies: where its middle is, its turn, and what [height] needs. */
    class Pose(val index: Int, val x: Double, val y: Double, turn: Double, val slide: Double, val ring: Double) {
        val c = cos(Math.toRadians(turn))
        val s = sin(Math.toRadians(turn))
    }

    /** From how high, how far right and how far up the table a page comes, and how much it is turned (degrees) and bent when it starts. */
    private const val DROP = 900.0
    private const val FROM_X = 1650.0
    private const val FROM_Y = -240.0
    private const val FROM_TURN = 17.0
    private const val BEND = 150.0

    private val lyingAt = listOf(0.0 to 0.0, 14.0 to 10.0, -8.0 to -6.0)

    /** How much each page's corners stand up: upper left, upper right, lower left, lower right. */
    private val corners = listOf(
        doubleArrayOf(16.0, 8.0, 12.0, 34.0), doubleArrayOf(10.0, 26.0, 30.0, 14.0), doubleArrayOf(24.0, 10.0, 16.0, 30.0),
    )

    fun pose(index: Int, tick: Double): Pose {
        val slide = Ch2L4NewsScript.slide(index, tick)
        val since = tick - Ch2L4NewsScript.PAGE_AT[index] - Ch2L4NewsScript.SLIDE * 0.8
        // The sheet shivers a moment once it is down.
        val ring = if (index == 0 || since < 0) 0.0 else exp(-since / 7.0) * sin(since * 0.75)
        val (x, y) = lyingAt[index]
        return Pose(
            index, PAGE_WIDTH / 2.0 + x + slide * FROM_X, PAGE_HEIGHT / 2.0 + y + slide * FROM_Y,
            Ch2L4NewsScript.tilt(index) + slide.pow(0.8) * FROM_TURN, slide, ring,
        )
    }

    private fun bump(dx: Double, dy: Double, reach: Double): Double = exp(-(dx * dx + dy * dy) / (reach * reach))

    /** How high over the table the page is at a point of it (units from its middle). */
    fun height(pose: Pose, lx: Double, ly: Double): Double {
        val u = lx / PAGE_WIDTH
        val v = ly / PAGE_HEIGHT
        val curl = corners[pose.index]
        val w = PAGE_WIDTH / 2.0
        val h = PAGE_HEIGHT / 2.0
        var z = 2.0 + pose.index * 3.0
        z += curl[0] * bump(lx + w, ly + h, 190.0) + curl[1] * bump(lx - w, ly + h, 190.0)
        z += curl[2] * bump(lx + w, ly - h, 190.0) + curl[3] * bump(lx - w, ly - h, 210.0)
        z += 7.0 * exp(-abs(ly) / 70.0)
        z += pose.ring * 9.0 * (4.0 * u * u + sin(v * 5.0 + 1.0) * 0.6 + 0.6)
        if (pose.slide > 0.0) {
            val s = pose.slide
            z += DROP * s + BEND * s.pow(0.6) * (4.0 * u * u - 0.35 + 0.5 * sin(v * 4.0 + s * 5.0)) - 260.0 * s * u
        }
        return max(0.5, z)
    }

    // --- light ------------------------------------------------------------------------------------

    /** How bright the lamp makes a surface at a point, whose slopes are [sx] and [sy]: 1 flat right under it. */
    fun light(x: Double, y: Double, z: Double, sx: Double, sy: Double): Double {
        val lx = LAMP_X - x
        val ly = LAMP_Y - y
        val lz = max(120.0, LAMP_Z - z)
        val far = sqrt(lx * lx + ly * ly + lz * lz)
        val n = sqrt(sx * sx + sy * sy + 1.0)
        val facing = max(0.0, (-sx * lx - sy * ly + lz) / (far * n))
        return facing * (LAMP_Z / far).pow(2)
    }

    /** The lamp is an old one: at the last sentence it falters. */
    fun flicker(tick: Double): Double {
        var dim = 0.0
        for ((at, long, deep) in FALTERS) {
            val p = (tick - at) / long
            if (p in 0.0..1.0) dim = max(dim, deep * sin(p * PI).pow(0.5))
        }
        return 1.0 - dim
    }

    private val FALTERS = listOf(Triple(716.0, 2.5, 0.45), Triple(720.5, 4.5, 0.75), Triple(757.0, 3.0, 0.55))

    // --- the picture ------------------------------------------------------------------------------

    /** Everything on the screen at [tick], back to front, for a screen [aspect] times as wide as high and [pixels] high, in [language] ("en", "es"). */
    fun frame(tick: Double, aspect: Double, pixels: Int, language: String): List<Layer> {
        val view = Ch2L4NewsScript.viewAt(tick)
        val camera = Camera(view)
        val near = 1.0 - Cutscene.ease((view.span - NEAR_SPAN) / (FAR_SPAN - NEAR_SPAN))
        val flicker = flicker(tick)
        // Close up, the lens opens for a part of the page the lamp hardly reaches.
        val exposure = (flicker * (1.0 + 0.10 * near) * light(view.x, view.y, 0.0, 0.0, 0.0).pow(-LIGHT_CURVE * 0.5 * near)).toFloat()
        val out = ArrayList<Layer>()
        out += table(camera, (near * TABLE_SOFT).toFloat(), (flicker * (1.0 - 0.12 * near)).toFloat())
        for (i in 0 until Ch2L4NewsScript.pagesAt(tick)) {
            val pose = pose(i, tick)
            out += shadow(camera, pose, 0.44, 46.0)
            out += shadow(camera, pose, 0.50, 9.0)
            page(out, camera, pose, max(near, min(1.0, pose.slide * 3.0)), exposure, view.span / pixels, language)
        }
        out += glow(camera, flicker)
        out += dust(camera, tick, flicker)
        out += vignette(aspect)
        return out
    }

    /** Wider than FAR_SPAN everything is in focus; closer than NEAR_SPAN the focus is at its shallowest. */
    private const val FAR_SPAN = 1300.0
    private const val NEAR_SPAN = 760.0
    private const val TABLE_SOFT = 2.4
    private const val PAGE_SOFT = 2.1f

    /** Out of focus begins this far (a share of the distance) before or behind the point looked at, and is complete this much further. */
    private const val SHARP = 0.055
    private const val BLURS = 0.13

    /** Collects quads. */
    private class Quads(quads: Int) {
        val data = FloatArray(quads * 4 * STRIDE)
        var at = 0

        fun corner(x: Double, y: Double, u: Double, v: Double, r: Double, g: Double, b: Double, a: Double) {
            data[at++] = x.toFloat()
            data[at++] = y.toFloat()
            data[at++] = u.toFloat()
            data[at++] = v.toFloat()
            data[at++] = r.toFloat().coerceIn(0f, 1f)
            data[at++] = g.toFloat().coerceIn(0f, 1f)
            data[at++] = b.toFloat().coerceIn(0f, 1f)
            data[at++] = a.toFloat().coerceIn(0f, 1f)
        }

        fun done(): FloatArray = if (at == data.size) data else data.copyOf(at)
    }

    /** The wood and what stands on it, one picture laid flat (it goes on past its edges, dark). */
    private fun table(camera: Camera, softness: Float, exposure: Float): Layer {
        val quads = Quads(TABLE_CELLS * TABLE_CELLS)
        fun corner(i: Int, j: Int) {
            val u = -0.25 + 1.5 * i / TABLE_CELLS
            val v = -0.25 + 1.5 * j / TABLE_CELLS
            val x = PAGE_WIDTH / 2.0 + (u - 0.5) * TABLE_WIDTH
            val y = PAGE_HEIGHT / 2.0 + (v - 0.5) * TABLE_HEIGHT
            val d = max(1.0, camera.depth(x, y, 0.0))
            quads.corner(camera.across(x, y, d), camera.down(x, y, 0.0, d), u, v, 1.0, 1.0, 1.0, 1.0)
        }
        for (j in 0 until TABLE_CELLS) for (i in 0 until TABLE_CELLS) {
            corner(i, j); corner(i, j + 1); corner(i + 1, j + 1); corner(i + 1, j)
        }
        return Layer("table", Blend.ALPHA, quads.done(), softness, exposure)
    }

    private const val TABLE_CELLS = 24

    /** A page: its paper and pictures, its words, both again where they are out of focus, and the grain of the paper over all. */
    private fun page(out: MutableList<Layer>, camera: Camera, pose: Pose, focus: Double, exposure: Float, unitsToAPixel: Double, language: String) {
        val feather = min(8.0, 1.3 * unitsToAPixel)
        val xs = knots(PAGE_WIDTH, COLUMNS, feather)
        val ys = knots(PAGE_HEIGHT, ROWS, feather)
        val across = xs.size
        // Each knot's place on the screen, light and blur, worked out once for all the passes.
        val points = Array(across * ys.size) { k ->
            val lx = xs[k % across]
            val ly = ys[k / across]
            val z = height(pose, lx, ly)
            val x = pose.x + lx * pose.c - ly * pose.s
            val y = pose.y + lx * pose.s + ly * pose.c
            // Its slopes along the page, turned as the page is.
            val dx = (height(pose, lx + 2.0, ly) - height(pose, lx - 2.0, ly)) / 4.0
            val dy = (height(pose, lx, ly + 2.0) - height(pose, lx, ly - 2.0)) / 4.0
            val lit = light(x, y, z, dx * pose.c - dy * pose.s, dx * pose.s + dy * pose.c)
            val bright = lit.coerceIn(0.0, 1.0).pow(LIGHT_CURVE)
            val d = max(1.0, camera.depth(x, y, z))
            val off = abs(d - camera.distance) / camera.distance
            val blur = Cutscene.ease((off - SHARP) / BLURS) * focus
            val edge = k % across == 0 || k % across == across - 1 || k / across == 0 || k / across == ys.size - 1
            doubleArrayOf(
                camera.across(x, y, d), camera.down(x, y, z, d), lx / PAGE_WIDTH + 0.5, ly / PAGE_HEIGHT + 0.5,
                bright * 0.99 + 0.01, bright * 0.935 + 0.015, bright * 0.82 + 0.025, if (edge) 0.0 else 1.0, blur,
            )
        }
        fun pass(texture: String, blend: Blend, softness: Float, alpha: (DoubleArray) -> Double, white: Boolean = false, tile: Double = 1.0) {
            val quads = Quads((across - 1) * (ys.size - 1))
            fun corner(p: DoubleArray) = quads.corner(
                p[0], p[1], if (white) p[2] * PAGE_WIDTH / tile else p[2], if (white) p[3] * PAGE_HEIGHT / tile else p[3],
                if (white) 1.0 else p[4], if (white) 1.0 else p[5], if (white) 1.0 else p[6], alpha(p),
            )
            for (j in 0 until ys.size - 1) for (i in 0 until across - 1) {
                val a = points[j * across + i]
                val b = points[(j + 1) * across + i]
                val c = points[(j + 1) * across + i + 1]
                val d = points[j * across + i + 1]
                if (alpha(a) + alpha(b) + alpha(c) + alpha(d) <= 0.0) continue
                corner(a); corner(b); corner(c); corner(d)
            }
            if (quads.at > 0) out += Layer(texture, blend, quads.done(), softness, if (white) 1f else exposure)
        }
        val n = pose.index + 1
        val words = "text_${n}_$language"
        pass("page_$n", Blend.ALPHA, 0f, { it[7] })
        if (n == Ch2L4NewsScript.PAGES) out += story(camera, pose, exposure)
        pass(words, Blend.ALPHA, 0f, { it[7] })
        pass("page_$n", Blend.ALPHA, PAGE_SOFT, { it[7] * it[8] })
        pass(words, Blend.ALPHA, PAGE_SOFT, { it[7] * it[8] })
        pass("paper", Blend.MULTIPLY, 0f, { 1.0 }, white = true, tile = GRAIN)
    }

    private const val COLUMNS = 16
    private const val ROWS = 24

    /** The paper's grain repeats every so many units. */
    private const val GRAIN = 256.0

    /** The pictures are for the eye, not in the light's own scale: light falls off on them as it would look. */
    private const val LIGHT_CURVE = 0.62

    /** The small story's photograph on the last page, finer than the page's own picture: the camera ends on it. */
    private fun story(camera: Camera, pose: Pose, exposure: Float): Layer {
        val cells = 8
        val quads = Quads(cells * cells)
        val photo = Ch2L4NewsScript.STORY_PHOTO
        fun corner(i: Int, j: Int) {
            val u = i.toDouble() / cells
            val v = j.toDouble() / cells
            val lx = photo.x + photo.width * u - PAGE_WIDTH / 2.0
            val ly = photo.y + photo.height * v - PAGE_HEIGHT / 2.0
            val z = height(pose, lx, ly)
            val x = pose.x + lx * pose.c - ly * pose.s
            val y = pose.y + lx * pose.s + ly * pose.c
            val dx = (height(pose, lx + 2.0, ly) - height(pose, lx - 2.0, ly)) / 4.0
            val dy = (height(pose, lx, ly + 2.0) - height(pose, lx, ly - 2.0)) / 4.0
            val bright = light(x, y, z, dx * pose.c - dy * pose.s, dx * pose.s + dy * pose.c).coerceIn(0.0, 1.0).pow(LIGHT_CURVE)
            val d = max(1.0, camera.depth(x, y, z))
            quads.corner(camera.across(x, y, d), camera.down(x, y, z, d), u, v, bright * 0.99 + 0.01, bright * 0.935 + 0.015, bright * 0.82 + 0.025, 1.0)
        }
        for (j in 0 until cells) for (i in 0 until cells) {
            corner(i, j); corner(i, j + 1); corner(i + 1, j + 1); corner(i + 1, j)
        }
        return Layer("tunnel", Blend.ALPHA, quads.done(), 0f, exposure)
    }

    /** Where a side is cut: evenly, and once more a feather's width inside each end, so that the edge fades within a pixel instead of stepping. */
    private fun knots(length: Int, cells: Int, feather: Double): DoubleArray {
        val half = length / 2.0
        return DoubleArray(cells + 3) { k ->
            when (k) {
                0 -> -half
                1 -> -half + feather
                cells + 1 -> half - feather
                cells + 2 -> half
                else -> -half + length.toDouble() * (k - 1) / cells
            }
        }
    }

    /**
     * What a page keeps the lamp from, on whatever is under it: thrown away from the lamp, further and softer the higher the sheet is over
     * the table, so that it closes in on the page as it lands. [spread]: how soft it is even when the page lies flat.
     */
    private fun shadow(camera: Camera, pose: Pose, dark: Double, spread: Double): Layer {
        val steps = SHADOW_STEPS
        val n = steps.size
        val quads = Quads((2 * n - 1) * (2 * n - 1))
        fun side(k: Int, half: Double, soft: Double): Double = if (k < n) -half + steps[k] * soft else half - steps[2 * n - 1 - k] * soft
        fun shade(k: Int): Double = Cutscene.ease((steps[if (k < n) k else 2 * n - 1 - k] + 1.0) / 2.0)
        fun corner(i: Int, j: Int) {
            val w = PAGE_WIDTH / 2.0
            val h = PAGE_HEIGHT / 2.0
            val z = height(pose, if (i < n) -w else w, if (j < n) -h else h)
            val soft = spread + z * 0.32
            val lx = side(i, w, soft)
            val ly = side(j, h, soft)
            val x = pose.x + lx * pose.c - ly * pose.s
            val y = pose.y + lx * pose.s + ly * pose.c
            val throwing = min(0.9, z / (LAMP_Z - min(z, 1000.0))) + 0.004
            val px = x + (x - LAMP_X) * throwing
            val py = y + (y - LAMP_Y) * throwing
            val d = max(1.0, camera.depth(px, py, 0.0))
            val a = dark * shade(i) * shade(j) * (1.0 - 0.75 * min(1.0, z / DROP))
            quads.corner(camera.across(px, py, d), camera.down(px, py, 0.0, d), 0.0, 0.0, 0.03, 0.015, 0.01, a)
        }
        for (j in 0 until 2 * n - 1) for (i in 0 until 2 * n - 1) {
            corner(i, j); corner(i, j + 1); corner(i + 1, j + 1); corner(i + 1, j)
        }
        return Layer(null, Blend.ALPHA, quads.done())
    }

    private val SHADOW_STEPS = doubleArrayOf(-1.0, -0.66, -0.33, 0.0, 0.33, 0.66, 1.0)

    /** The lamp's light in the air, from the upper left. */
    private fun glow(camera: Camera, flicker: Double): Layer {
        val quads = Quads(GLOW_CELLS * 4)
        val d = max(1.0, camera.depth(LAMP_X - 260.0, LAMP_Y - 330.0, 300.0))
        val x = camera.across(LAMP_X - 260.0, LAMP_Y - 330.0, d).coerceIn(-1.1, 0.2)
        val y = camera.down(LAMP_X - 260.0, LAMP_Y - 330.0, 300.0, d).coerceIn(-0.75, 0.0)
        disc(quads, x, y, 1.15, GLOW_CELLS, 4, 1.0, 0.70, 0.36, 0.13 * flicker)
        return Layer(null, Blend.ADD, quads.done())
    }

    private const val GLOW_CELLS = 32

    /** A round light, brightest in its middle and nothing at its rim, in [levels] rings of quads. */
    private fun disc(quads: Quads, x: Double, y: Double, radius: Double, sides: Int, levels: Int, r: Double, g: Double, b: Double, strength: Double) {
        fun at(level: Int, k: Int) {
            val q = level.toDouble() / levels
            val angle = 2.0 * PI * k / sides
            quads.corner(x + cos(angle) * radius * q, y + sin(angle) * radius * q, 0.0, 0.0, r, g, b, strength * (1.0 - q) * (1.0 - q))
        }
        for (level in 0 until levels) for (k in 0 until sides) {
            at(level, k); at(level + 1, k); at(level + 1, k + 1); at(level, k + 1)
        }
    }

    /** Dust turning slowly in the light: the nearer the lens, the bigger and the fainter. */
    private fun dust(camera: Camera, tick: Double, flicker: Double): Layer {
        val quads = Quads(MOTES * MOTE_SIDES * 2)
        for (i in 0 until MOTES) {
            val z = 120.0 + 1250.0 * chance(i, 3)
            val x = -700.0 + wrap(chance(i, 1) + tick * (0.00025 + 0.0005 * chance(i, 4))) * 2100.0 + 30.0 * sin(tick * 0.02 + i)
            val y = -500.0 + wrap(chance(i, 2) - tick * (0.0001 + 0.0005 * chance(i, 5))) * 2000.0 + 24.0 * sin(tick * 0.027 + i * 2.1)
            val d = camera.depth(x, y, z)
            if (d < camera.distance * 0.22) continue
            // Only where the lamp's cone reaches.
            val aside = sqrt((x - LAMP_X) * (x - LAMP_X) + (y - LAMP_Y) * (y - LAMP_Y)) / (260.0 + (LAMP_Z - z) * 0.85)
            val off = abs(d - camera.distance) / camera.distance
            val size = (1.3 + 1.5 * chance(i, 6)) / d * LENS + 0.0035 * min(1.4, off * 2.2)
            val twinkle = 0.65 + 0.35 * sin(tick * (0.05 + 0.07 * chance(i, 7)) + i * 1.7)
            val a = 0.62 * twinkle * (1.0 - Cutscene.ease((aside - 0.6) / 0.5)) / (1.0 + 5.0 * off) * flicker
            if (a < 0.02) continue
            disc(quads, camera.across(x, y, d), camera.down(x, y, z, d), size, MOTE_SIDES, 2, 1.0, 0.86, 0.62, a)
        }
        return Layer(null, Blend.ADD, quads.done())
    }

    private const val MOTES = 70
    private const val MOTE_SIDES = 8

    private fun wrap(v: Double): Double = v - floor(v)

    /** The same number in 0..1 every time for the same two. */
    private fun chance(i: Int, k: Int): Double = wrap(sin(i * 12.9898 + k * 78.233) * 43758.5453)

    /** The corners of the picture, darker. */
    private fun vignette(aspect: Double): Layer {
        val across = 14
        val down = 10
        val quads = Quads(across * down)
        fun corner(i: Int, j: Int) {
            val x = (i.toDouble() / across - 0.5) * aspect
            val y = j.toDouble() / down - 0.5
            val r = sqrt((x / aspect * 2.0).pow(2) * 0.62 + (y * 2.0).pow(2) * 0.42)
            quads.corner(x, y, 0.0, 0.0, 0.0, 0.0, 0.0, 0.62 * Cutscene.ease((r - 0.42) / 0.68))
        }
        for (j in 0 until down) for (i in 0 until across) {
            corner(i, j); corner(i, j + 1); corner(i + 1, j + 1); corner(i + 1, j)
        }
        return Layer(null, Blend.ALPHA, quads.done())
    }
}
