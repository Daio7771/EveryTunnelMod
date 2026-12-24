package daio7771.everytunnel.chapter2.level4.platform

import daio7771.everytunnel.chapter2.level4.core.Ch2L4Props
import daio7771.everytunnel.common.platform.NoteHooks
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.util.math.BlockPos

/**
 * The conservation chamber (the level's Phase 7), a room to walk through before the studio: the broken capsule that kept Pale Man 14 alive (built by
 * the map tool) and, round it, loose notes of the two years, read by clicking them (`assets/every_tunnel/notes/<lang>/ch2_l4_chamber_note_<n>.txt`).
 * Nothing has to be done here. The hum and the mist are the client's (`client.Ch2L4ChamberAmbience`).
 */
object Ch2L4Chamber {

    private val data get() = Ch2L4DataLoader.data

    fun register() {
        NoteHooks.addSource { player, pos -> noteAt(player, pos) }
    }

    private fun noteAt(player: ServerPlayerEntity, pos: BlockPos): String? {
        if (player.serverWorld.registryKey.value.toString() != data.anchors.dimension || !Ch2L4.active(player)) return null
        for (n in 1..Ch2L4Props.CHAMBER_NOTES) {
            val at = data.anchors.point(Ch2L4Props.chamberNote(n))?.position ?: continue
            if (pos == BlockPos.ofFloored(at.x, at.y, at.z)) return "ch2_l4_chamber_note_$n"
        }
        return null
    }
}
