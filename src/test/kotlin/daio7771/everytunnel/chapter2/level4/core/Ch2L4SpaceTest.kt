package daio7771.everytunnel.chapter2.level4.core

import com.google.gson.JsonParser
import daio7771.everytunnel.chapter2.core.MapPlan
import daio7771.everytunnel.chapter2.core.toLocal
import daio7771.everytunnel.common.core.cutscene.CameraPose
import daio7771.everytunnel.common.core.cutscene.Cutscene
import daio7771.everytunnel.common.core.cutscene.SceneFrame
import daio7771.everytunnel.common.core.level.Position
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The level's cinematics against the map the jar carries: the cameras stand in free air, no nearer than [Ch2L4Camera.NEAREST], and have him whole with nothing
 * between, at every tick; and wherever in the dock or the studio he is killed, he has room to fall and a camera to be seen from.
 */
class Ch2L4SpaceTest {

    private companion object {
        val plan = MapPlan.load("data/every_tunnel/ch2/l4/map.json")
        val blocks: Map<Triple<Int, Int, Int>, String> = HashMap<Triple<Int, Int, Int>, String>().also { m ->
            for (f in plan.fills) for (x in f.from.x..f.to.x) for (y in f.from.y..f.to.y) for (z in f.from.z..f.to.z) {
                m[Triple(plan.worldX(x), plan.worldY(y), plan.worldZ(z))] = f.blockAt(x, y, z)
            }
            // The doors between the docks and to the bunker are open by then.
            for (g in plan.gates) g.states["open"]?.let { open -> g.cells.forEach { c -> m[Triple(plan.worldX(c.x), plan.worldY(c.y), plan.worldZ(c.z))] = open } }
        }

        /** What neither stops a body nor hides it. */
        val THIN = listOf("air", "light", "drag_trail", "puddle", "blood_splatter", "note_paper", "wall_text", "floor_cable")
        val solid = Ch2L4Solid { x, y, z ->
            blocks[Triple(x, y, z)]?.let { b -> b.substringBefore('[').substringAfter(':') !in THIN } ?: false
        }
        val anchors = JsonParser.parseString(File("src/main/resources/data/every_tunnel/ch2/l4/anchors.json").readText()).asJsonObject
            .getAsJsonArray("anchors").map { it.asJsonObject }.associateBy { it["id"].asString }

        fun point(id: String): Position = anchors.getValue(id).getAsJsonArray("pos").let { Position(it[0].asDouble, it[1].asDouble, it[2].asDouble) }

        fun yaw(id: String): Double = anchors.getValue(id)["yaw"].asDouble

        fun at(x: Double, y: Double, z: Double) = Position(plan.worldX(0) + x, plan.worldY(0) + y, plan.worldZ(0) + z)
    }

    /** At every tick of the shots [from] (their numbers) of [scene], the camera shows [marks]. */
    private fun shows(name: String, scene: Cutscene, frame: SceneFrame, from: Set<Int>, marks: List<Position>) {
        val eyes = CameraPose(frame.x, frame.y + 1.62, frame.z, frame.yaw, 0.0)
        var seen = 0
        for (tick in 0 until scene.totalTicks) {
            if (scene.shotAt(tick.toDouble()) !in from) continue
            val p = scene.pose(tick.toDouble(), frame, eyes, Triple(eyes.x, eyes.y, eyes.z))
            val away = 5.0
            val pitch = Math.toRadians(p.pitch)
            val yaw = Math.toRadians(p.yaw)
            val aim = Position(p.x - Math.sin(yaw) * Math.cos(pitch) * away, p.y - Math.sin(pitch) * away, p.z + Math.cos(yaw) * Math.cos(pitch) * away)
            assertTrue(Ch2L4Camera.free(Position(p.x, p.y, p.z), solid), "$name, tick $tick: the camera is in a wall")
            for (m in marks) assertTrue(Ch2L4Camera.shows(Position(p.x, p.y, p.z), aim, listOf(m), solid), "$name, tick $tick: $m is not seen from $p")
            seen++
        }
        assertTrue(seen > 0, "$name: no such shot")
    }

    /** At every tick from [from] on, [scene] is the player's own eyes, in free air, with every one of [marks] in the picture, unhidden. */
    private fun sees(name: String, scene: Cutscene, frame: SceneFrame, from: Int, marks: List<Position>) {
        val eyes = Position(frame.x, frame.y + 1.62, frame.z)
        for (tick in from until scene.shotsEnd) {
            val p = scene.pose(tick.toDouble(), frame, CameraPose(eyes.x, eyes.y, eyes.z, frame.yaw, 0.0), Triple(eyes.x, eyes.y, eyes.z))
            assertEquals(eyes.x, p.x, 1e-6, "$name, tick $tick: not the player's eyes")
            assertEquals(eyes.z, p.z, 1e-6, "$name, tick $tick: not the player's eyes")
            assertTrue(Ch2L4Camera.free(eyes, solid), "$name: the player's eyes are in a wall at $eyes")
            for (m in marks) {
                assertTrue(Ch2L4Geometry.clear(eyes, m, solid), "$name, tick $tick: $m is hidden from $eyes")
                // Within 46 degrees of where they look, to the side: inside the default field of view.
                val to = Math.toDegrees(kotlin.math.atan2(m.z - eyes.z, m.x - eyes.x)) - 90.0
                val off = kotlin.math.abs(((to - p.yaw) % 360 + 540) % 360 - 180)
                assertTrue(off <= 46.0, "$name, tick $tick: $m is out of the picture ($off degrees)")
            }
        }
    }

    @Test
    fun `the meeting is seen from the player's eyes, the director in front of them all through the talk`() {
        val frame = point(Ch2L4Props.MEET_PLAYER).let { SceneFrame(it.x, it.y, it.z, yaw(Ch2L4Props.MEET_PLAYER)) }
        val stand = point(Ch2L4Props.MEET_DIRECTOR)
        val door = point(Ch2L4Props.meetPath(1))
        val terminal = point(Ch2L4Props.TASKLIST).let { Position(it.x + 0.5, it.y + 0.7, it.z + 0.5) }
        val scene = Ch2L4MeetingScript.timeline(frame.toLocal(terminal), frame.toLocal(door), frame.toLocal(stand)).cutscene
        val chest = Position(stand.x, stand.y + Ch2L4MeetingScript.AIM_HEIGHT, stand.z)
        sees("meeting", scene, frame, Ch2L4MeetingScript.ARRIVE_TICK, listOf(chest, Position(stand.x, stand.y + 1.85, stand.z)))
        assertTrue(Ch2L4Geometry.distance(Position(frame.x, frame.y, frame.z), stand) >= Ch2L4Camera.NEAREST, "he stands too near the player")
    }

    @Test
    fun `the scare is seen from the player's eyes, wherever they stood, with him whole and not on top of them`() {
        val spot = Ch2L4RematchPlaces.scareSpot(point(Ch2L4Props.SCARE_DOOR))
        assertTrue(Ch2L4Bodies.fits(spot.at, spot.yaw.toDouble(), Ch2L4Bodies.DIRECTOR_LUNGE, solid), "he lunges into the door's frame")
        val stairs = point(Ch2L4Props.STAIRS_TOP)
        var stood = 0
        for (dx in listOf(-1.9, -1.0, 0.0, 1.0, 1.9)) for (dz in listOf(0.1, 1.0, 2.0, 2.4, 3.0, 3.9)) {
            val from = Position(stairs.x + dx, stairs.y, stairs.z + dz)
            if (!Ch2L4Bodies.fits(from, 0.0, Ch2L4Bodies.Body(0.2, 0.2, 0.2, 1.8), solid)) continue
            val player = Ch2L4RematchPlaces.scarePlayer(from, spot.at)
            assertTrue(Ch2L4Bodies.fits(player, 0.0, Ch2L4Bodies.Body(0.2, 0.2, 0.2, 1.8), solid), "the player is put into something at $player")
            assertTrue(Ch2L4Geometry.distance(player, spot.at) >= Ch2L4Camera.NEAREST - 0.1, "he lunges onto the player at $player")
            val frame = SceneFrame(player.x, player.y, player.z, Ch2L4Walk.yawOf(spot.at.x - player.x, spot.at.z - player.z).toDouble())
            val scene = Ch2L4ScareScript.timeline(frame.toLocal(spot.at)).cutscene
            val head = Position(spot.at.x, spot.at.y + 1.85, spot.at.z)
            sees("scare", scene, frame, 0, listOf(head, Position(spot.at.x, spot.at.y + Ch2L4ScareScript.AIM_HEIGHT, spot.at.z)))
            stood++
        }
        assertTrue(stood >= 8, "$stood places")
    }

    @Test
    fun `the director's death never looks through the player nor drops him onto them`() {
        val stairs = point(Ch2L4Props.STAIRS_TOP)
        var hidden = 0
        var all = 0
        for (p in standing(50.55..90.5, 44.55..76.5, 0.0, 0.2, 2.0).filterIndexed { i, _ -> i % 9 == 0 }) for ((dx, dz) in listOf(2.0 to 0.0, -2.0 to 0.0, 0.0 to 2.0, 0.0 to -2.0)) {
            val feet = Position(p.x + dx, p.y, p.z + dz)
            if (!Ch2L4Bodies.fits(feet, 0.0, Ch2L4Bodies.Body(0.3, 0.3, 0.3, 1.8), solid)) continue
            val eyes = Position(feet.x, feet.y + 1.62, feet.z)
            val stage = Ch2L4Deaths.director(p, stairs, eyes, solid)
            val withPlayer = Ch2L4Deaths.withPlayer(p, eyes, solid)
            val marks = Ch2L4Bodies.marks(stage.place, Ch2L4Bodies.DIRECTOR_DEATH)
            assertTrue(Ch2L4Bodies.fits(stage.place.at, stage.place.yaw.toDouble(), Ch2L4Bodies.DIRECTOR_DEATH, withPlayer), "he falls onto the player at $feet")
            all++
            if (stage.cameras.any { c -> !Ch2L4Camera.shows(c, stage.aim, marks, withPlayer) }) hidden++
        }
        assertTrue(all > 200, "$all cases")
        assertEquals(0, hidden, "of $all cases, cameras with the player in the way")
    }

    @Test
    fun `guard 14 becomes Pale Man 14 whole before the camera, and Rowan's window is seen`() {
        val player = point("studio_enter")
        val boss = point(Ch2L4Props.BOSS_SPAWN)
        val rowan = point(Ch2L4Props.ROWAN_WINDOW)
        val frame = SceneFrame(player.x, player.y, player.z, 200.0)
        val front = Position(rowan.x, rowan.y - 0.6, rowan.z + 7.0)
        val scene = Ch2L4BossScripts.intro(frame.toLocal(rowan), frame.toLocal(boss), frame.toLocal(front), frame.toLocal(point(Ch2L4Props.CAM_BOSS))).cutscene
        val marks = Ch2L4Bodies.marks(Ch2L4Bodies.Place(boss, yaw(Ch2L4Props.BOSS_SPAWN).toFloat()), Ch2L4Bodies.Body(1.2, 0.9, 1.9, 3.9))
        shows("the entrance", scene, frame, setOf(0, 2), marks)
        // His way in, from the recess to where he stops.
        val door = point(Ch2L4Props.BOSS_GUARD)
        for (i in 0..8) {
            val p = Position(door.x + (boss.x - door.x) * i / 8, boss.y, door.z + (boss.z - door.z) * i / 8)
            assertTrue(Ch2L4Bodies.fits(p, 90.0, Ch2L4Bodies.Body(0.3, 0.3, 0.3, 1.9), solid), "guard 14 walks through something at $p")
        }
        for (tick in Ch2L4BossScripts.WALK_SHOT until Ch2L4BossScripts.WRITHE_TICK) {
            val p = scene.pose(tick.toDouble(), frame, CameraPose(0.0, 0.0, 0.0, 0.0, 0.0), Triple(0.0, 0.0, 0.0))
            assertTrue(Ch2L4Camera.free(Position(p.x, p.y, p.z), solid))
            assertTrue(Ch2L4Geometry.distance(Position(p.x, p.y, p.z), Position(rowan.x, rowan.y + 1.4, rowan.z)) >= Ch2L4Camera.NEAREST)
        }
    }

    /** Every place in the box he can stand at, half a block apart, up against walls and columns too. */
    private fun standing(xs: ClosedRange<Double>, zs: ClosedRange<Double>, y: Double, width: Double, height: Double): List<Position> = buildList {
        var x = xs.start
        while (x <= xs.endInclusive) {
            var z = zs.start
            while (z <= zs.endInclusive) {
                val p = at(x, y, z)
                if (Ch2L4Bodies.fits(p, 0.0, Ch2L4Bodies.Body(width, width, width, height), solid)) add(p)
                z += 1.0
            }
            x += 1.0
        }
    }

    private fun staged(name: String, stage: Ch2L4Deaths.Stage, body: Ch2L4Bodies.Body, from: Position) {
        assertTrue(Ch2L4Bodies.fits(stage.place.at, stage.place.yaw.toDouble(), body, solid), "$name at $from: he falls through something at ${stage.place}")
        val marks = Ch2L4Bodies.marks(stage.place, body)
        for (camera in stage.cameras) assertTrue(Ch2L4Camera.shows(camera, stage.aim, marks, solid), "$name at $from: no camera shows him")
    }

    @Test
    fun `Pale Man 14 falls clear of every wall and column of the studio, seen whole`() {
        val eyes = at(152.5, -8.4, 112.5)
        val places = standing(150.55..179.5, 100.55..123.5, -10.0, 0.3, 3.6)
        assertTrue(places.size > 400, "${places.size} places")
        for (p in places) for (yaw in listOf(0f, 77f, 180f, 270f)) staged("Pale Man 14", Ch2L4Deaths.paleMan(p, yaw, eyes, solid), Ch2L4Bodies.PALE_MAN_DEATH, p)
    }

    @Test
    fun `the director falls clear of everything on Dock 2, seen whole`() {
        val stairs = point(Ch2L4Props.STAIRS_TOP)
        val eyes = at(51.5, 1.6, 77.5)
        val places = standing(48.55..91.5, 40.55..79.5, 0.0, 0.2, 2.0) + standing(48.5..51.5, 81.5..85.5, 0.0, 0.2, 2.0)
        assertTrue(places.size > 600, "${places.size} places")
        for (p in places) staged("the director", Ch2L4Deaths.director(p, stairs, eyes, solid), Ch2L4Bodies.DIRECTOR_DEATH, p)
    }

    @Test
    fun `the crane's last blow leaves him lying clear of everything`() {
        val hook = point(Ch2L4Props.HOOK)
        for (dx in -2..2) for (dz in -2..2) for (yaw in 0 until 360 step 45) {
            val p = Position(hook.x + dx, hook.y, hook.z + dz)
            val place = Ch2L4Bodies.find(p, yaw.toFloat(), Ch2L4Bodies.DIRECTOR_DOWN, solid)
            assertTrue(place != null && Ch2L4Bodies.fits(place.at, place.yaw.toDouble(), Ch2L4Bodies.DIRECTOR_DOWN, solid))
        }
    }

    @Test
    fun `after a restart he lies where the anchors say, clear of everything`() {
        val dead = point(Ch2L4Props.REMATCH_DIRECTOR)
        assertTrue(Ch2L4Bodies.fits(dead, yaw(Ch2L4Props.REMATCH_DIRECTOR), Ch2L4Bodies.DIRECTOR_DEATH, solid))
        assertTrue(Ch2L4Bodies.fits(point(Ch2L4Props.HOOK), 90.0, Ch2L4Bodies.DIRECTOR_DOWN, solid))
    }

    @Test
    fun `with room enough he is not moved or turned`() {
        val floor = Ch2L4Solid { _, y, _ -> y < 0 }
        val place = Ch2L4Bodies.find(Position(0.5, 0.0, 0.5), 33f, Ch2L4Bodies.PALE_MAN_DEATH, floor)
        assertEquals(Ch2L4Bodies.Place(Position(0.5, 0.0, 0.5), 33f), place)
    }

    @Test
    fun `he is never moved through a wall`() {
        // A room too small on this side of the wall at x = 3, plenty on the other.
        val wall = Ch2L4Solid { x, y, z -> y < 0 || x == 3 || ((x < 0 || z < 0 || z > 2) && x < 3) }
        assertEquals(null, Ch2L4Bodies.find(Position(1.5, 0.0, 1.5), 0f, Ch2L4Bodies.PALE_MAN_DEATH, wall))
    }

    @Test
    fun `the three extinguishers are on the plan, and each place a skip stands at is free`() {
        for (n in 1..Ch2L4Props.EXTINGUISHERS) {
            val p = point(Ch2L4Props.extinguisher(n))
            val block = blocks[Triple(Math.floor(p.x).toInt(), Math.floor(p.y).toInt(), Math.floor(p.z).toInt())]
            assertEquals("every_tunnel:fire_extinguisher", block?.substringBefore('['))
        }
        for (part in Ch2L4Skip.Part.entries) {
            val p = point(part.anchor)
            assertTrue(Ch2L4Bodies.fits(p, 0.0, Ch2L4Bodies.Body(0.2, 0.2, 0.2, 1.8), solid), "${part.id}: ${part.anchor} is not free")
        }
    }
}
