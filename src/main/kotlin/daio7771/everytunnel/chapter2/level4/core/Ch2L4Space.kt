package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.common.core.level.Position
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** Which cells of the world have something in them: a body cannot lie there and a camera cannot see through. The platform reads the world, the tests the map's plan. */
fun interface Ch2L4Solid {
    fun at(x: Int, y: Int, z: Int): Boolean
}

/** A way across the floor and up, for [Ch2L4Bodies] and [Ch2L4Camera]. Minecraft's yaw: 0 is south (+z), 90 west (-x). */
internal object Ch2L4Geometry {
    fun forwardX(yaw: Double) = -sin(Math.toRadians(yaw))
    fun forwardZ(yaw: Double) = cos(Math.toRadians(yaw))

    fun cell(v: Double): Int = floor(v).toInt()

    fun distance(a: Position, b: Position) = sqrt((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y) + (a.z - b.z) * (a.z - b.z))

    /** Nothing solid in any cell the straight line from [a] to [b] goes through (every cell, whatever the slant). */
    fun clear(a: Position, b: Position, solid: Ch2L4Solid): Boolean {
        val from = doubleArrayOf(a.x, a.y, a.z)
        val way = doubleArrayOf(b.x - a.x, b.y - a.y, b.z - a.z)
        val at = IntArray(3) { cell(from[it]) }
        val end = intArrayOf(cell(b.x), cell(b.y), cell(b.z))
        val step = IntArray(3) { if (way[it] > 0) 1 else -1 }
        val next = DoubleArray(3) {
            if (way[it] == 0.0) Double.POSITIVE_INFINITY else ((if (way[it] > 0) at[it] + 1 else at[it]) - from[it]) / way[it]
        }
        val every = DoubleArray(3) { if (way[it] == 0.0) Double.POSITIVE_INFINITY else abs(1.0 / way[it]) }
        var left = (0..2).sumOf { abs(end[it] - at[it]) }
        while (true) {
            if (solid.at(at[0], at[1], at[2])) return false
            if (left-- <= 0) return true
            val axis = if (next[0] <= next[1] && next[0] <= next[2]) 0 else if (next[1] <= next[2]) 1 else 2
            at[axis] += step[axis]
            next[axis] += every[axis]
        }
    }
}

/**
 * Where a big body can fall without going through anything: [find] takes where he stands and the way he faces and gives the nearest place and the nearest way from
 * which the whole of his fall is over free floor (turning him first, and moving him a little if turning is not enough). Pure geometry over [Ch2L4Solid]; unit tested
 * all over the dock and the studio.
 */
object Ch2L4Bodies {

    /** The room a fall takes, in blocks from his feet: [ahead] of him, [behind], to each [side], and [up] from the floor. */
    data class Body(val ahead: Double, val behind: Double, val side: Double, val up: Double)

    /** Where he stands and faces to fall. */
    data class Place(val at: Position, val yaw: Float)

    // Measured by `tools/entity/chapter2/{dock_director,pale_man_14}.py`, which check that the animations keep inside them.
    val PALE_MAN_DEATH = Body(ahead = 2.7, behind = 1.5, side = 2.8, up = 3.9)
    val DIRECTOR_DOWN = Body(ahead = 1.1, behind = 1.95, side = 1.05, up = 2.2)
    val DIRECTOR_DEATH = Body(ahead = 1.8, behind = 1.05, side = 0.85, up = 2.2)
    val DIRECTOR_LUNGE = Body(ahead = 1.25, behind = 0.6, side = 0.85, up = 2.2)

    /** Kept free round the body, and how finely the floor under it is looked at. */
    private const val MARGIN = 0.1
    private const val GRAIN = 0.4

    private const val TURN = 15

    /** How far he may be moved (blocks), and what a block of it costs against a degree of turning. */
    private const val REACH = 7.0
    private const val STEP = 0.5
    private const val AROUND = 16

    /** [body] at [at] facing [yaw] touches nothing solid and has floor under all of it. */
    fun fits(at: Position, yaw: Double, body: Body, solid: Ch2L4Solid): Boolean {
        val fx = Ch2L4Geometry.forwardX(yaw)
        val fz = Ch2L4Geometry.forwardZ(yaw)
        val long = grid(-body.behind - MARGIN, body.ahead + MARGIN)
        val wide = grid(-body.side - MARGIN, body.side + MARGIN)
        val bottom = Ch2L4Geometry.cell(at.y + 0.01)
        val top = Ch2L4Geometry.cell(at.y + body.up)
        for (f in long) for (s in wide) {
            val x = Ch2L4Geometry.cell(at.x + fx * f - fz * s)
            val z = Ch2L4Geometry.cell(at.z + fz * f + fx * s)
            if (!solid.at(x, bottom - 1, z)) return false
            for (y in bottom..top) if (solid.at(x, y, z)) return false
        }
        return true
    }

    private fun grid(from: Double, to: Double): List<Double> {
        val n = ceil((to - from) / GRAIN).toInt()
        return (0..n).map { from + (to - from) * it / n }
    }

    /**
     * The places where [body] fits, the nearest to [at] and [yaw] first ([perBlock]: the degrees of turning a block of moving is worth), all of them to be reached from [at]
     * in a straight line, then, for the narrow aisles among the shelves, the ones to be walked to round them ([walkable]). Lazy: only those asked for are looked at.
     */
    fun places(at: Position, yaw: Float, body: Body, solid: Ch2L4Solid, perBlock: Double = 60.0): Sequence<Place> {
        class Try(val place: Place, val cost: Double)
        val tries = ArrayList<Try>()
        fun add(spot: Position, away: Double) {
            for (d in 0..180 step TURN) for (sign in if (d == 0 || d == 180) intArrayOf(1) else intArrayOf(1, -1)) {
                tries += Try(Place(spot, yaw + d * sign), away * perBlock + d)
            }
        }
        add(at, 0.0)
        var away = STEP
        while (away <= REACH) {
            for (i in 0 until AROUND) {
                val a = 2 * Math.PI * i / AROUND
                add(Position(at.x + cos(a) * away, at.y, at.z + sin(a) * away), away)
            }
            away += STEP
        }
        tries.sortBy { it.cost }
        val near = tries.asSequence().map { it.place }.filter { p ->
            fits(p.at, p.yaw.toDouble(), body, solid) && Ch2L4Geometry.clear(Position(at.x, at.y + 1.2, at.z), Position(p.at.x, at.y + 1.2, p.at.z), solid)
        }
        val round = sequence {
            for (spot in walkable(at, solid)) for (d in 0 until 360 step TURN) {
                val p = Place(spot, yaw + d)
                if (fits(p.at, p.yaw.toDouble(), body, solid)) yield(p)
            }
        }
        return near + round
    }

    /** The middles of the cells that can be walked to from [at] on its own floor, the nearest first, up to [STEPS] steps away. */
    private fun walkable(at: Position, solid: Ch2L4Solid): List<Position> {
        val y = Ch2L4Geometry.cell(at.y + 0.01)
        fun open(c: Pair<Int, Int>) = solid.at(c.first, y - 1, c.second) && !solid.at(c.first, y, c.second) && !solid.at(c.first, y + 1, c.second)
        val steps = LinkedHashMap<Pair<Int, Int>, Int>()
        steps[Ch2L4Geometry.cell(at.x) to Ch2L4Geometry.cell(at.z)] = 0
        val queue = ArrayDeque(steps.keys)
        while (queue.isNotEmpty()) {
            val c = queue.removeFirst()
            val n = steps.getValue(c) + 1
            if (n > STEPS) break
            for (next in listOf(c.first + 1 to c.second, c.first - 1 to c.second, c.first to c.second + 1, c.first to c.second - 1)) {
                if (next in steps || !open(next)) continue
                steps[next] = n
                queue += next
            }
        }
        return steps.keys.map { Position(it.first + 0.5, at.y, it.second + 0.5) }
    }

    private const val STEPS = 24

    /** The nearest of [places], or null if there is none about. */
    fun find(at: Position, yaw: Float, body: Body, solid: Ch2L4Solid): Place? = places(at, yaw, body, solid).firstOrNull()

    /** The points that show the whole of [body] at [place]: his feet, middle and head standing, and the ends and sides of the floor he takes. */
    fun marks(place: Place, body: Body): List<Position> {
        val fx = Ch2L4Geometry.forwardX(place.yaw.toDouble())
        val fz = Ch2L4Geometry.forwardZ(place.yaw.toDouble())
        val at = place.at
        fun p(f: Double, s: Double, up: Double) = Position(at.x + fx * f - fz * s, at.y + up, at.z + fz * f + fx * s)
        return listOf(
            p(0.0, 0.0, 0.15), p(0.0, 0.0, body.up * 0.5), p(0.0, 0.0, body.up),
            p(body.ahead, 0.0, 0.3), p(-body.behind, 0.0, 0.3), p(0.0, body.side, body.up * 0.4), p(0.0, -body.side, body.up * 0.4),
        )
    }
}

/**
 * The camera of the level's cinematics: never nearer than [NEAREST] to whom it shows, his whole body in the picture, nothing solid between, and itself in free air.
 * [find] looks for such a place round someone who may be anywhere (the two deaths); guard 14's entrance has its own in the map (`cam_boss`), which `Ch2L4SpaceTest`
 * holds to the same rules ([shows]). The director's meeting and scare use no camera: the player's own eyes.
 */
object Ch2L4Camera {

    /** The nearest it comes to any part of him (blocks). */
    const val NEAREST = 3.5

    /** Half of what the picture takes in (degrees), up and down and to the sides, a little less than the default field of view. */
    private const val HALF_HEIGHT = 32.0
    private const val HALF_WIDTH = 46.0

    /** Free air round the camera (blocks): the near plane never cuts a wall. */
    private const val ROOM = 0.3

    private val DISTANCES = listOf(5.5, 6.0, 5.0, 6.5, 7.0, 7.5, 4.5, 8.0, 9.0, 10.0)
    private val HEIGHTS = listOf(1.7, 1.2, 2.4, 3.0)
    private const val TURN = 15

    /** Nothing solid within [ROOM] of [at]. */
    fun free(at: Position, solid: Ch2L4Solid): Boolean {
        for (dx in doubleArrayOf(-ROOM, ROOM)) for (dy in doubleArrayOf(-ROOM, ROOM)) for (dz in doubleArrayOf(-ROOM, ROOM)) {
            if (solid.at(Ch2L4Geometry.cell(at.x + dx), Ch2L4Geometry.cell(at.y + dy), Ch2L4Geometry.cell(at.z + dz))) return false
        }
        return true
    }

    /** From [at], aimed at [aim], every one of [marks] is far enough, in the picture and seen. */
    fun shows(at: Position, aim: Position, marks: List<Position>, solid: Ch2L4Solid): Boolean =
        free(at, solid) && Ch2L4Geometry.clear(at, aim, solid) &&
            marks.all { Ch2L4Geometry.distance(at, it) >= NEAREST && inPicture(at, aim, it) && Ch2L4Geometry.clear(at, it, solid) }

    private fun inPicture(at: Position, aim: Position, mark: Position): Boolean {
        val dx = aim.x - at.x
        val dz = aim.z - at.z
        val flat = hypot(dx, dz)
        val pitch = kotlin.math.atan2(aim.y - at.y, flat)
        val mx = mark.x - at.x
        val my = mark.y - at.y
        val mz = mark.z - at.z
        val ahead = (mx * dx + mz * dz) / flat
        val across = (mx * dz - mz * dx) / flat
        // Into the camera's own axes: turned back by its pitch.
        val depth = ahead * cos(pitch) + my * sin(pitch)
        val height = my * cos(pitch) - ahead * sin(pitch)
        return depth > 0.1 && Math.toDegrees(kotlin.math.atan2(abs(height), depth)) <= HALF_HEIGHT && Math.toDegrees(kotlin.math.atan2(abs(across), depth)) <= HALF_WIDTH
    }

    /** What the camera looks at to have all of [marks] in the picture: the middle of them. */
    fun aim(marks: List<Position>): Position = Position(
        (marks.minOf { it.x } + marks.maxOf { it.x }) / 2, (marks.minOf { it.y } + marks.maxOf { it.y }) / 2, (marks.minOf { it.z } + marks.maxOf { it.z }) / 2,
    )

    /** A place that [shows] [marks], as near as there is to the side [bearing] of them (a yaw: the way from them to the camera); null if there is none. */
    fun find(marks: List<Position>, floor: Double, bearing: Double, solid: Ch2L4Solid): Position? {
        val aim = aim(marks)
        for (d in 0..180 step TURN) for (sign in if (d == 0 || d == 180) intArrayOf(1) else intArrayOf(1, -1)) {
            val yaw = bearing + d * sign
            for (distance in DISTANCES) for (height in HEIGHTS) {
                val at = Position(aim.x + Ch2L4Geometry.forwardX(yaw) * distance, floor + height, aim.z + Ch2L4Geometry.forwardZ(yaw) * distance)
                if (shows(at, aim, marks, solid)) return at
            }
        }
        return null
    }

}

/**
 * How the two deaths are staged wherever they happen: where he falls (nothing in the way of all of it) and still cameras that have him whole. What cannot be found (it always
 * can on this map, `Ch2L4SpaceTest`) falls back to where he is and to the player's own eyes.
 */
object Ch2L4Deaths {

    class Stage(val place: Ch2L4Bodies.Place, val aim: Position, val cameras: List<Position>)

    /** The director, from [at]: towards the stairs if there is room that way; one camera ahead of him to a side, one more to the side for his fall. */
    fun director(at: Position, stairs: Position, eyes: Position, solid: Ch2L4Solid): Stage =
        stage(at, Ch2L4Walk.yawOf(stairs.x - at.x, stairs.z - at.z), Ch2L4Bodies.DIRECTOR_DEATH, eyes, withPlayer(at, eyes, solid), 35.0, -80.0)

    /** The player's box: half its width, and its height and eyes' height over their feet. */
    private const val PLAYER_HALF = 0.3
    private const val PLAYER_HEIGHT = 1.8
    private const val PLAYER_EYES = 1.62

    /**
     * [solid] with the cells the player ([eyes]) stands in: the director's death is filmed from outside with the player in the shot, so he does not fall onto them and no
     * camera looks through them. His own cell is left open, or nowhere could be reached from it.
     */
    fun withPlayer(at: Position, eyes: Position, solid: Ch2L4Solid): Ch2L4Solid {
        val xs = Ch2L4Geometry.cell(eyes.x - PLAYER_HALF)..Ch2L4Geometry.cell(eyes.x + PLAYER_HALF)
        val zs = Ch2L4Geometry.cell(eyes.z - PLAYER_HALF)..Ch2L4Geometry.cell(eyes.z + PLAYER_HALF)
        val feet = eyes.y - PLAYER_EYES
        val ys = Ch2L4Geometry.cell(feet + 0.01)..Ch2L4Geometry.cell(feet + PLAYER_HEIGHT)
        val own = Ch2L4Geometry.cell(at.x) to Ch2L4Geometry.cell(at.z)
        return Ch2L4Solid { x, y, z -> solid.at(x, y, z) || (x in xs && y in ys && z in zs && (x to z) != own) }
    }

    /** Pale Man 14, from [at] facing [yaw]: one camera, behind his shoulder, where the gem breaking on his back is seen. */
    fun paleMan(at: Position, yaw: Float, eyes: Position, solid: Ch2L4Solid): Stage = stage(at, yaw, Ch2L4Bodies.PALE_MAN_DEATH, eyes, solid, 118.0)

    private fun stage(at: Position, yaw: Float, body: Ch2L4Bodies.Body, eyes: Position, solid: Ch2L4Solid, vararg bearings: Double): Stage {
        fun of(place: Ch2L4Bodies.Place, fallback: Position?): Stage? {
            val marks = Ch2L4Bodies.marks(place, body)
            val cameras = bearings.map { Ch2L4Camera.find(marks, place.at.y, place.yaw + it, solid) ?: fallback ?: return null }
            return Stage(place, Ch2L4Camera.aim(marks), cameras)
        }
        val places = Ch2L4Bodies.places(at, yaw, body, solid)
        return places.take(TRIES).firstNotNullOfOrNull { of(it, null) } ?: of(places.firstOrNull() ?: Ch2L4Bodies.Place(at, yaw), eyes)!!
    }

    /** How many places are looked at for one that a camera can see whole. */
    private const val TRIES = 60
}
