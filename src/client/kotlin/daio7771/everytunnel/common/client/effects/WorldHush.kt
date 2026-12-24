package daio7771.everytunnel.common.client.effects

import net.minecraft.client.MinecraftClient
import net.minecraft.sound.SoundCategory

/**
 * The world falls silent for a scene that is not part of it (a picture over the screen): every sound but a scene's own (MASTER) and the voices
 * is turned all the way down, without stopping it, so the world's loops come back where they were. `SoundSystemMixin` asks [volume] for each.
 */
object WorldHush {

    /** Not zero: the game would stop a sound that plays at zero, and skip one that starts at it. */
    private const val QUIET = 0.0001f

    private var hushed = false

    fun set(client: MinecraftClient, silent: Boolean) {
        if (hushed == silent) return
        hushed = silent
        // For any category but MASTER this works out the volume of everything playing again.
        client.soundManager.updateSoundVolume(SoundCategory.AMBIENT, client.options.getSoundVolume(SoundCategory.AMBIENT))
    }

    /** What the volume of a sound of [category] is multiplied by. */
    @JvmStatic
    fun volume(category: SoundCategory?): Float =
        if (!hushed || category == SoundCategory.MASTER || category == SoundCategory.VOICE) 1f else QUIET
}
