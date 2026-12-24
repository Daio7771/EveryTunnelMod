package daio7771.everytunnel.chapter2.level4.platform

import daio7771.everytunnel.chapter2.level4.core.Ch2L4Tasks
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Props
import daio7771.everytunnel.chapter2.level4.core.Ch2L4Skip
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.common.platform.DeathHooks
import net.minecraft.server.network.ServerPlayerEntity

/**
 * The testing commands that jump over a part of the level ([Ch2L4Skip]) or straight to one of its cinematics (`/et ch2 l4 skip`, `/et ch2 l4 scene`; only where
 * [Ch2L4Commands] are). Every function returns why it could not, or null, and says what it did through `tell`. Server thread only.
 */
object Ch2L4Skips {

    private const val CHAMBER_ZONE = "zone_chamber"

    val SCENES = listOf("meeting", "scare", "director_death", "boss_intro", "boss_death", "exit", "news", "origins", "credits")

    /** The part [player] is in counts as done. */
    fun skipCurrent(player: ServerPlayerEntity, tell: (String) -> Unit): String? {
        if (!Ch2L4.active(player)) return "You are not playing the level: /et ch2 l4 enter, or /et ch2 l4 skip <part>."
        val inChamber = Ch2L4DataLoader.data.anchors.zone(CHAMBER_ZONE)?.box?.contains(player.x, player.y, player.z) ?: false
        val part = Ch2L4Skip.current(Ch2L4.state(player), Ch2Progress.ch2L4Counters(player), inChamber, Ch2L4Boss.enraged(player)) ?: return "There is nothing left to skip."
        return over(player, part, tell)
    }

    /** The part called [name] counts as done, and all before it; [Ch2L4Skip.ENDING] is all of them. */
    fun skip(player: ServerPlayerEntity, name: String, tell: (String) -> Unit): String? {
        if (name.trim().lowercase() == Ch2L4Skip.ENDING) return inLevel(player) { p -> ending(p)?.let(tell) ?: tell("Skipped to the ending.") }
        val part = Ch2L4Skip.parse(name) ?: return "No part called $name. Parts: ${Ch2L4Skip.Part.entries.joinToString { it.id }}, ${Ch2L4Skip.ENDING}"
        return inLevel(player) { over(it, part, tell)?.let(tell) }
    }

    private fun over(player: ServerPlayerEntity, part: Ch2L4Skip.Part, tell: (String) -> Unit): String? {
        // Past the last part there is only his death.
        val to = part.next() ?: return scene(player, "boss_death", tell)
        return at(player, to) ?: run { tell("Skipped ${part.id}. Now: ${to.id}."); null }
    }

    /** Puts [player] where the last fight leaves them, Pale Man 14 just dead: the whole ending plays from there, as in a game. */
    private fun ending(player: ServerPlayerEntity): String? {
        if (!player.isAlive || DeathHooks.isDying(player)) return "Wait until you are back."
        val part = Ch2L4Skip.Part.BOSS_2
        Ch2L4Director.forgetSeen(player)
        if (!Ch2L4.jump(player, part, part.done)) return "The map has no anchor ${part.anchor}: build it again."
        // Again, over the snapshot the jump left: a death or a rejoin comes back to the ending, not to the fight.
        Ch2L4Exit.begin(player)
        return null
    }

    /** Puts [player] at the beginning of [part]. */
    private fun at(player: ServerPlayerEntity, part: Ch2L4Skip.Part): String? {
        if (!player.isAlive || DeathHooks.isDying(player)) return "Wait until you are back."
        Ch2L4Director.forgetSeen(player)
        Ch2L4Boss.beginWith(if (part == Ch2L4Skip.Part.BOSS_2) Ch2L4Boss.enrageShots else 0)
        return if (Ch2L4.jump(player, part)) null else "The map has no anchor ${part.anchor}: build it again."
    }

    /** The cinematic called [name], played where it belongs. */
    fun scene(player: ServerPlayerEntity, name: String, tell: (String) -> Unit): String? {
        val go: (ServerPlayerEntity) -> String? = when (name) {
            "meeting" -> { p -> at(p, Ch2L4Skip.Part.RUN) }
            // The top of the stairs: walking there is what brings him.
            "scare" -> { p -> at(p, Ch2L4Skip.Part.SCARE) ?: if (Ch2L4.moveTo(p, Ch2L4Props.STAIRS_TOP)) null else "The map has no stairs anchor." }
            "director_death" -> { p -> at(p, Ch2L4Skip.Part.REMATCH) ?: Ch2L4Rematch.debugKill(p) }
            "boss_intro" -> { p -> at(p, Ch2L4Skip.Part.BOSS_INTRO) }
            "boss_death" -> { p -> at(p, Ch2L4Skip.Part.BOSS_2) ?: run { Ch2L4Boss.beginWith(Ch2L4Boss.killShots); null } }
            "exit" -> { p ->
                Ch2Progress.setCh2L4Counter(p, Ch2L4Tasks.BOSS, Ch2L4Tasks.BOSS_WON)
                Ch2L4Exit.begin(p)
                null
            }
            "news" -> { p ->
                Ch2L4News.begin(p)
                null
            }
            "origins" -> { p ->
                Ch2L4Origins.begin(p)
                null
            }
            "credits" -> { p ->
                Ch2L4Credits.begin(p)
                null
            }
            else -> return "No scene called $name. Scenes: ${SCENES.joinToString()}"
        }
        return inLevel(player) { p -> go(p)?.let(tell) }
    }

    /** Runs [then] for [player] in the level: at once if they play it, else once they have entered it (built first if it must be). */
    private fun inLevel(player: ServerPlayerEntity, then: (ServerPlayerEntity) -> Unit): String? {
        if (Ch2L4.active(player)) {
            then(player)
            return null
        }
        return Ch2L4.enter(player, then = then)
    }
}
