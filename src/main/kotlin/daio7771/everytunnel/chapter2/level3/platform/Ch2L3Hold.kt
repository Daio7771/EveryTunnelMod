package daio7771.everytunnel.chapter2.level3.platform

import net.minecraft.network.packet.s2c.play.PositionFlag
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.util.math.Vec3d

/**
 * Keeps a player standing where they are, for the lift's ending and the white area's holds (F7, F13): [pin] puts them back on their spot whenever they have
 * drifted off it, and the camera stays free (the teleport is relative in both rotations, so the view is not touched).
 *
 * It replaces the old Slowness VII hold: Minecraft narrows the field of view with the movement speed, so a player held by Slowness saw the picture zoom in
 * the moment they stepped into the lift (the first playtest's report). Nothing here changes an attribute or an effect, so the field of view never moves.
 * Server thread only.
 */
object Ch2L3Hold {

    /** How far (squared, in blocks) a player may drift from their spot before they are put back: the same few centimetres the other scenes of the mod allow. */
    private const val TOLERANCE_SQUARED = 0.0025

    /** Both rotations relative, with a delta of 0 each: the camera is left as the player has it. */
    private val KEEP_VIEW = setOf(PositionFlag.X_ROT, PositionFlag.Y_ROT)

    /** One tick of the hold: [player] is put back on [at] if they are off it, and their motion is cleared. */
    fun pin(player: ServerPlayerEntity, at: Vec3d) {
        if (player.pos.squaredDistanceTo(at) > TOLERANCE_SQUARED) {
            player.networkHandler.requestTeleport(at.x, at.y, at.z, 0f, 0f, KEEP_VIEW)
        }
        player.velocity = Vec3d.ZERO
    }
}
