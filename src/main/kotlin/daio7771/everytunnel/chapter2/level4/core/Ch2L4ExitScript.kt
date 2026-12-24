package daio7771.everytunnel.chapter2.level4.core

import daio7771.everytunnel.common.core.cutscene.Cutscene
import daio7771.everytunnel.common.core.cutscene.Local
import daio7771.everytunnel.common.core.cutscene.Look
import daio7771.everytunnel.common.core.cutscene.Shot
import daio7771.everytunnel.common.core.cutscene.Timeline
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * The first part of the game's ending, in first person: the garage's shutter rolls up on a dawn, the player walks out into the police yard,
 * and watches Rowan arrested: hands up, cuffed, walked past them with his head down (he never looks at them, and nobody speaks) to a
 * patrol car that drives him away. Places are given from the player's starting spot, facing the door ([Local]: forward, right, up);
 * times are ticks of the scene. The server moves the actors by these (`platform.Ch2L4Exit`); both sides play [timeline]. Unit tested.
 */
object Ch2L4ExitScript {

    private const val EYE = 1.62

    // --- when ----------------------------------------------------------------------------------------

    /** The camera comes out of the player's eyes and goes back into them, both under black. */
    private const val FLY = 10

    /** The shutter starts up, a row every [SHUTTER_ROW] ticks from the floor. */
    const val SHUTTER_AT = 30
    const val SHUTTER_ROW = 10
    const val SHUTTER_ROWS = 7

    const val WALK_AT = 110
    private const val WALK_TICKS = 180
    private const val WALK_END = WALK_AT + WALK_TICKS

    const val RADIO_AT = 160
    const val RADIO_AGAIN_AT = 345

    /** The officer walks up behind Rowan, takes his wrists and cuffs him. */
    const val APPROACH_AT = 215
    const val TAKE_HANDS_AT = 300
    const val CUFF_AT = 325

    /** The walk to the car: past the player first ([PASS_AT] is when he is level with them and turns for the car). */
    const val ESCORT_AT = 370
    const val PASS_AT = 420
    const val REAR_OPEN_AT = 458
    const val ROWAN_IN_AT = 492
    const val REAR_SHUT_AT = 498

    /** The officer goes round to the wheel. */
    const val TO_WHEEL_AT = 508
    const val FRONT_OPEN_AT = 526
    const val OFFICER_IN_AT = 552
    const val FRONT_SHUT_AT = 558

    /** The car starts, pulls away, turns at the junction and is lost to the west; the screen goes black as it goes. */
    const val ENGINE_AT = 570
    const val DRIVE_AT = 592
    private const val DRIVE_TICKS = 178
    const val DRIVE_END = DRIVE_AT + DRIVE_TICKS

    const val FADE_AT = 745
    private const val BLACK_AT = 785

    // --- where ---------------------------------------------------------------------------------------

    /** Where the walk ends, and where the player is left when the scene is over. */
    val STAND = Local(17.0, -0.5, 0.0)

    /** The patrol car that takes him: its middle. It faces the gate (the way the player faces), its driver's side towards them. */
    val CAR = Local(22.0, 2.5, 0.0)

    /** The other one, across the yard, and the officer who stands by it. */
    val OTHER_CAR = Local(23.5, -7.5, 0.0)
    val WATCHER = Local(22.0, -5.6, 0.0)

    /** Where Rowan stands with his hands up, and where the officer comes from and to, behind him. */
    val ROWAN_STANDS = Local(21.0, -1.7, 0.0)
    val OFFICER_WAITS = Local(20.0, -4.3, 0.0)
    val OFFICER_BEHIND = Local(20.8, -2.5, 0.0)

    /** Right in front of the player, where he passes without looking; the officer a step behind. */
    val PASS = Local(19.2, -0.5, 0.0)
    val OFFICER_AT_PASS = Local(19.9, -1.3, 0.0)

    /** The car's rear door. */
    val REAR_DOOR = Local(21.5, 1.0, 0.0)
    val OFFICER_AT_REAR = Local(20.5, 0.4, 0.0)

    /** The driver's door. */
    val FRONT_DOOR = Local(22.3, 0.9, 0.0)

    // --- the car's way ----------------------------------------------------------------------------------

    /** The car's place and how far it has turned from the way the player faces (degrees, left negative). */
    data class CarPose(val place: Local, val turn: Double)

    /** Straight on up to here, then a quarter turn to the left of this radius, then west until it is out of sight. */
    private const val BEND_AT = 46.0
    private const val BEND = 6.0
    private const val GONE_AT = -34.0

    /** Blocks a tick at full speed, and the ticks it takes to get to it. */
    private const val TOP_SPEED = 0.42
    private const val PICKUP = 50.0

    private val straight = BEND_AT - CAR.forward
    private val arc = BEND * PI / 2.0
    private val road = straight + arc + (CAR.right - BEND - GONE_AT)

    /** The car at [tick] (fractional): standing, then pulling away along the road. */
    fun carAt(tick: Double): CarPose {
        val t = (tick - DRIVE_AT).coerceAtLeast(0.0)
        val gone = min(road, if (t < PICKUP) TOP_SPEED * t * t / (2.0 * PICKUP) else TOP_SPEED * (t - PICKUP / 2.0))
        if (gone <= straight) return CarPose(CAR.copy(forward = CAR.forward + gone), 0.0)
        if (gone <= straight + arc) {
            val a = (gone - straight) / BEND
            return CarPose(Local(BEND_AT + BEND * sin(a), CAR.right - BEND + BEND * cos(a), 0.0), -Math.toDegrees(a))
        }
        return CarPose(Local(BEND_AT + BEND, CAR.right - BEND - (gone - straight - arc), 0.0), -90.0)
    }

    /** Rows of the shutter already up at [tick]. */
    fun shutterRows(tick: Int): Int = if (tick < SHUTTER_AT) 0 else ((tick - SHUTTER_AT) / SHUTTER_ROW + 1).coerceAtMost(SHUTTER_ROWS)

    // --- the camera ----------------------------------------------------------------------------------

    private fun aim(forward: Double, right: Double, up: Double) = Look.At(Local(forward, right, up))

    private val door = aim(8.0, 0.0, 1.7)
    private val rowan = aim(ROWAN_STANDS.forward, ROWAN_STANDS.right, 1.3)
    private val pass = aim(PASS.forward, PASS.right, 1.35)
    private val rear = aim(REAR_DOOR.forward, REAR_DOOR.right, 1.1)
    private val car = aim(CAR.forward, CAR.right, 1.0)
    /** The eyes stay on the car all the way. */
    private val following = Look.Moving { t -> carAt(DRIVE_AT + t * DRIVE_TICKS).place.copy(up = 1.0) }
    private val gone = Look.At(carAt(DRIVE_END.toDouble()).place.copy(up = 1.0))

    private val start = Local(0.0, 0.0, EYE)
    private val stop = STAND.copy(up = EYE)

    /** The shots' ends in scene ticks, after the fly-in; each shot starts where the one before ends, so none cuts. */
    private val shots: List<Shot> = listOf(
        Shot(WALK_AT - FLY, start, start, door),
        Shot(WALK_TICKS, start, stop, door, rowan, bob = 0.06),
        Shot(ESCORT_AT - WALK_END, stop, stop, rowan),
        Shot(PASS_AT - ESCORT_AT, stop, stop, rowan, pass),
        Shot(ROWAN_IN_AT - PASS_AT, stop, stop, pass, rear),
        Shot(DRIVE_AT - ROWAN_IN_AT, stop, stop, rear, car),
        Shot(DRIVE_END - DRIVE_AT, stop, stop, following),
        Shot(BLACK_AT + 10 - DRIVE_END, stop, stop, gone),
    )

    fun timeline(): Timeline = Timeline(
        Cutscene(shots, FLY, FLY),
        emptyList(), emptyList(),
        blackTicks = 12, fadeTicks = 40,
        veil = listOf(FADE_AT to 0.0, BLACK_AT to 1.0),
    )

    /** A footfall of the player's walk at [tick]. */
    fun footstep(tick: Int): Boolean {
        val walk = shots[1]
        fun at(t: Int) = walk.stride(((t - WALK_AT).toDouble() / WALK_TICKS).coerceIn(0.0, 1.0)).toInt()
        return tick > WALK_AT && tick <= WALK_END && at(tick) != at(tick - 1)
    }

    /** The whole scene's length. */
    val TOTAL: Int = timeline().cutscene.totalTicks
}
