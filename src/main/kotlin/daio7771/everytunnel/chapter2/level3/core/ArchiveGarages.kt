package daio7771.everytunnel.chapter2.level3.core

import daio7771.everytunnel.common.util.JsonFields
import kotlin.math.hypot

/**
 * Garage 5's hunters (F7.5c, `level.json` `garages.hunters`): the first time a player walks into [zone] three small black hunters appear at the anchor
 * [anchor] (the far end of the hall) and run at them; when they reach them they do them no harm and ignore them, wandering as if they were not there.
 */
data class Ch2L3GarageHunters(val zone: String, val anchor: String)

/**
 * Garage 6's scientist (F7.5d, `level.json` `garages.scientist`): when a player walks into [zone] he is there at [anchor] (the far end of the hall), his back
 * to them. When one comes within [triggerDistance] blocks of him every lamp of the zone goes out for [blackoutSeconds], and when they come on again he is gone.
 */
data class Ch2L3GarageScientist(val zone: String, val anchor: String, val triggerDistance: Double, val blackoutSeconds: Double)

/**
 * Garage 7's window (F7.5d, `level.json` `garages.guard`): when a player walks into [zone] the broken Observant Guard stands at [anchor], in the cell behind the
 * window, and stays there, still, staring into the hall. It does nothing else.
 */
data class Ch2L3GarageGuard(val zone: String, val anchor: String)

/**
 * What happens in the later garages (F7.5c, F7.5d, `level.json` `garages`): each block is optional (a missing one means that event does not happen). Every number
 * is a placeholder to tune in the test. Plain Kotlin, parsed by [parse]; the anchors and zones are checked against `anchors.json` by [Ch2L3Data].
 */
data class Ch2L3GarageRules(
    val hunters: Ch2L3GarageHunters? = null,
    val scientist: Ch2L3GarageScientist? = null,
    val guard: Ch2L3GarageGuard? = null,
) {
    /** No event at all. */
    val isEmpty: Boolean get() = hunters == null && scientist == null && guard == null

    fun anchorNames(): List<String> = listOfNotNull(hunters?.anchor, scientist?.anchor, guard?.anchor)

    fun zoneNames(): List<String> = listOfNotNull(hunters?.zone, scientist?.zone, guard?.zone)

    companion object {
        /** Nothing happens: what the level does without the block. */
        val DEFAULT = Ch2L3GarageRules()

        /** Reads `garages` of the level's top-level fields [top] (problems go to its list); a missing block is [DEFAULT]. A bad event is reported and left out. */
        fun parse(top: JsonFields): Ch2L3GarageRules {
            if (!top.has("garages")) return DEFAULT
            val f = top.child("garages")
            val hunters = if (f.has("hunters")) {
                val h = f.child("hunters")
                val zone = h.requiredString("zone")
                val anchor = h.requiredString("anchor")
                h.reportUnknownKeys()
                if (zone == null || anchor == null) null else Ch2L3GarageHunters(zone, anchor)
            } else {
                null
            }
            val scientist = if (f.has("scientist")) {
                val s = f.child("scientist")
                val zone = s.requiredString("zone")
                val anchor = s.requiredString("anchor")
                val distance = s.double("triggerDistance", 15.0, min = 2.0, max = 64.0)
                val blackout = s.double("blackoutSeconds", 2.0, min = 0.2, max = 20.0)
                s.reportUnknownKeys()
                if (zone == null || anchor == null) null else Ch2L3GarageScientist(zone, anchor, distance, blackout)
            } else {
                null
            }
            val guard = if (f.has("guard")) {
                val g = f.child("guard")
                val zone = g.requiredString("zone")
                val anchor = g.requiredString("anchor")
                g.reportUnknownKeys()
                if (zone == null || anchor == null) null else Ch2L3GarageGuard(zone, anchor)
            } else {
                null
            }
            f.reportUnknownKeys()
            return Ch2L3GarageRules(hunters, scientist, guard)
        }
    }
}

/**
 * The later garages' rules as plain code (F7.5c, F7.5d): when the scientist's lamps go out. The world (the entities, the lamps)
 * is `platform.Ch2L3Garages`.
 */
object ArchiveGarages {

    /** The distance on the floor plane between ([ax], [az]) and ([bx], [bz]). */
    fun distance(ax: Double, az: Double, bx: Double, bz: Double): Double = hypot(ax - bx, az - bz)

    /** Whether a player [distance] blocks from the scientist is near enough to put the lamps out. */
    fun scientistTriggered(rules: Ch2L3GarageScientist, distance: Double): Boolean = distance <= rules.triggerDistance

    /** The ticks the lamps stay out. */
    fun blackoutTicks(rules: Ch2L3GarageScientist): Int = ArchiveTeleports.ticks(rules.blackoutSeconds)
}
