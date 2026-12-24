package daio7771.everytunnel.chapter2

import daio7771.everytunnel.chapter2.platform.Ch2Achievements
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.chapter2.level1.platform.Ch2L1
import daio7771.everytunnel.chapter2.level1.core.Ch2L1State
import daio7771.everytunnel.chapter2.level1.platform.Ch2L1Act2Hooks
import daio7771.everytunnel.chapter2.level1.platform.Ch2L1Act3Hooks
import daio7771.everytunnel.chapter2.level1.platform.Ch2L1EndingHooks
import daio7771.everytunnel.chapter2.level1.platform.Ch2L1OfficeHooks
import daio7771.everytunnel.chapter2.level1.platform.Ch2L1PatrolHooks
import daio7771.everytunnel.chapter2.level1.platform.Ch2L1Build
import daio7771.everytunnel.chapter2.level1.platform.Ch2L1Commands
import daio7771.everytunnel.chapter2.level1.platform.Ch2L1DataLoader
import daio7771.everytunnel.chapter2.level1.platform.Ch2L1IntroHooks
import daio7771.everytunnel.chapter2.level1.platform.Ch2L1KeyItems
import daio7771.everytunnel.chapter2.level1.platform.Ch2L1LabTaskHooks
import daio7771.everytunnel.chapter2.level1.platform.Ch2L1Npcs
import daio7771.everytunnel.chapter2.level1.platform.Ch2L1SpeakerHooks
import daio7771.everytunnel.chapter2.level1.platform.Ch2L1TaskHooks
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2Build
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2Commands
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2Ending
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2FloodRun
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2DataLoader
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2Guard
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2GuardScenes
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2Maw
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2Pump
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2Reunion
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2Scenes
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2Spawns
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3Build
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3Commands
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3DataLoader
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3Objects
import daio7771.everytunnel.chapter2.level3.platform.ArchiveHunters
import daio7771.everytunnel.chapter2.level3.platform.UnknownGuards
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3Crts
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3Pillars
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3RedWalls
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3Chase
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3Lift
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3Exit
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3Garages
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3Teleports
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3Library
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3LibraryEnd
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3PaleMan
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3Past
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3WhiteDoors
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3Wake
import daio7771.everytunnel.chapter2.level4.platform.Ch2L4
import daio7771.everytunnel.chapter2.level4.platform.Ch2L4Build
import daio7771.everytunnel.chapter2.level4.platform.Ch2L4Commands
import daio7771.everytunnel.chapter2.level4.platform.Ch2L4Director
import daio7771.everytunnel.chapter2.level4.platform.Ch2L4Meeting
import daio7771.everytunnel.chapter2.level4.platform.Ch2L4Dock
import daio7771.everytunnel.chapter2.level4.platform.Ch2L4House
import daio7771.everytunnel.chapter2.level4.platform.Ch2L4DataLoader
import daio7771.everytunnel.chapter2.platform.Ch2Blocks
import daio7771.everytunnel.chapter2.platform.Ch2Entities
import daio7771.everytunnel.chapter2.platform.Ch2Items
import daio7771.everytunnel.chapter2.platform.Ch2Progress
import daio7771.everytunnel.chapter2.platform.Ch2Return
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.chapter2.prologue.platform.PrologueCommand
import daio7771.everytunnel.chapter2.prologue.platform.PrologueSceneHooks
import daio7771.everytunnel.common.platform.ChapterRequest
import daio7771.everytunnel.common.platform.DeathHooks
import daio7771.everytunnel.common.platform.PlayerRules
import net.minecraft.server.network.ServerPlayerEntity
import net.minecraft.text.Text
import net.minecraft.util.Identifier
import net.fabricmc.api.ModInitializer

/**
 * Chapter 2's common (server + client) entrypoint, declared in `fabric.mod.json` after the base game's ([EveryTunnel], Chapter 1),
 * which runs first and never names this chapter. Everything of Chapter 2 is under `daio7771.everytunnel.chapter2`: the prologue
 * (`prologue`), the factory (`level1`), the catacombs (`level2`), The Archives (`level3`) and what the chapter shares (`core`, `platform`: its registries and its progress). It hooks
 * into the base game only through the base game's extension points: [PlayerRules] (what its levels change of the rules),
 * [ChapterRequest] (the menu's Chapter 2, NEW GAME or CONTINUE), `ChapterRestarts` (where a death brings the player back),
 * `ProgressService.onReset` (a new game) and the cutscene view's kinds (client).
 *
 * The chapter is played from the menu: NEW GAME is the prologue, then Level 1 in one go, then down its manhole into Level 2
 * ([Ch2L1EndingHooks.onFinished], [Ch2L2.enter]) and up its service lift into Level 3 ([Ch2L2Ending.onFinished], [Ch2L3.enter]) and through the library's "Final Level" door into Level 4 ([Ch2L3LibraryEnd.onFinished], [Ch2L4.enter]);
 * CONTINUE goes back to the last checkpoint of the furthest level saved ([continueGame]).
 */
object Chapter2 : ModInitializer {

    /**
     * While playing Chapter 2's Level 1: no flashlight, no hiding, nothing hurts, silent steps, no status bars, and the player is the new
     * hire, a scientist in the factory's white coat (`textures/entity/new_hire.png`, by `tools/entity/chapter2/workers.py`), not the night guard.
     */
    private val LEVEL1_RULES = PlayerRules.Rules(
        flashlight = false, hiding = false, safe = true, noise = false, statusBars = false,
        skin = Identifier(EveryTunnel.MOD_ID, "textures/entity/new_hire.png"),
    )

    /** After Rowan's office the LAB is dark, and he has handed the flashlight over with the pass: the same, but with the flashlight. */
    private val LEVEL1_OVERTIME_RULES = LEVEL1_RULES.copy(flashlight = true)

    /**
     * While playing Level 2, the catacombs: the base game's survival (hurt, thirst, battery, the bars), the flashlight and the noise of
     * the steps as `level.json` says (`rules`), and still the new hire.
     */
    private fun level2Rules(): PlayerRules.Rules {
        val level = Ch2L2DataLoader.data.level
        return PlayerRules.Rules(flashlight = level.flashlight, noise = level.noise, skin = LEVEL1_RULES.skin)
    }

    /** While playing Level 3, The Archives: as Level 2, from its own `level.json`. */
    private fun level3Rules(): PlayerRules.Rules {
        val level = Ch2L3DataLoader.data.level
        return PlayerRules.Rules(flashlight = level.flashlight, noise = level.noise, skin = LEVEL1_RULES.skin)
    }

    /** While playing Level 4, the Loading Dock: as Level 3, from its own `level.json`. */
    private fun level4Rules(): PlayerRules.Rules {
        val level = Ch2L4DataLoader.data.level
        return PlayerRules.Rules(flashlight = level.flashlight, noise = level.noise, skin = LEVEL1_RULES.skin)
    }

    override fun onInitialize() {
        Ch2Items.register()
        Ch2Blocks.register()
        Ch2Entities.register()
        Ch2Sounds.register()
        Ch2Progress.register()
        Ch2Achievements.register()
        PlayerRules.register { player ->
            when {
                Ch2L1.active(player) -> if (Ch2L1.state(player) >= Ch2L1State.ACT3_OVERTIME) LEVEL1_OVERTIME_RULES else LEVEL1_RULES
                Ch2L4.active(player) -> level4Rules()
                Ch2L3.active(player) -> level3Rules()
                Ch2L2.active(player) -> level2Rules()
                else -> null
            }
        }
        ChapterRequest.onLoaded(PrologueSceneHooks.MENU_CHAPTER, ::startFromMenu)
        PrologueSceneHooks.onEndedFromMenu(Ch2Return::enterFromPrologue)
        Ch2L1EndingHooks.onFinished(::downTheManhole)
        Ch2L2Ending.onFinished(::intoTheArchives)
        Ch2L3LibraryEnd.onFinished(::intoTheOffices)
        Ch2L1DataLoader.register()
        Ch2L1.register()
        Ch2L1Build.register()
        Ch2L1TaskHooks.register()
        Ch2L1LabTaskHooks.register()
        Ch2L1KeyItems.register()
        Ch2Return.register()
        Ch2L1Npcs.register()
        Ch2L1SpeakerHooks.register()
        Ch2L1IntroHooks.register()
        Ch2L1Act2Hooks.register()
        Ch2L1Act3Hooks.register()
        Ch2L1PatrolHooks.register()
        Ch2L1OfficeHooks.register()
        Ch2L1EndingHooks.register()
        PrologueSceneHooks.register()
        PrologueCommand.register()
        Ch2L1Commands.register()
        // Level 2, the catacombs (phase 2: the map, the way in from Level 1, survival, checkpoints, the saved game and the commands).
        Ch2L2DataLoader.register()
        Ch2L2Build.register()
        Ch2L2.register()
        Ch2L2Spawns.register()
        Ch2L2Pump.register()
        Ch2L2Maw.register()
        Ch2L2Guard.register()
        Ch2L2GuardScenes.register()
        Ch2L2Scenes.register()
        Ch2L2Reunion.register()
        Ch2L2FloodRun.register()
        Ch2L2Ending.register()
        Ch2L2Commands.register()
        // Level 3, The Archives (a skeleton: one empty room, the way in from Level 2, checkpoints, the saved game and the commands).
        Ch2L3DataLoader.register()
        Ch2L3Build.register()
        Ch2L3.register()
        Ch2L3Objects.register()
        Ch2L3Pillars.register()
        Ch2L3Crts.register()
        Ch2L3Teleports.register()
        Ch2L3Garages.register()
        Ch2L3Chase.register()
        Ch2L3Lift.register()
        Ch2L3Exit.register()
        Ch2L3WhiteDoors.register()
        Ch2L3Past.register()
        Ch2L3Library.register()
        Ch2L3LibraryEnd.register()
        Ch2L3PaleMan.register()
        ArchiveHunters.register()
        UnknownGuards.register()
        Ch2L3RedWalls.register()
        Ch2L3Commands.register()
        Ch2L3Wake.register()
        // Level 4, the Loading Dock (phase 2: the map built on entering, checkpoints, the saved game, the zones' triggers and the commands).
        Ch2L4DataLoader.register()
        Ch2L4Build.register()
        Ch2L4.register()
        Ch2L4Dock.register()
        // Before the director: a death's restart drops the old scene before he starts the new one.
        Ch2L4Meeting.register()
        daio7771.everytunnel.chapter2.level4.platform.Ch2L4Rematch.register()
        Ch2L4Director.register()
        Ch2L4House.register()
        daio7771.everytunnel.chapter2.level4.platform.Ch2L4Survivors.register()
        daio7771.everytunnel.chapter2.level4.platform.Ch2L4Chamber.register()
        daio7771.everytunnel.chapter2.level4.platform.Ch2L4Boss.register()
        daio7771.everytunnel.chapter2.level4.platform.Ch2L4Exit.register()
        daio7771.everytunnel.chapter2.level4.platform.Ch2L4News.register()
        daio7771.everytunnel.chapter2.level4.platform.Ch2L4Origins.register()
        daio7771.everytunnel.chapter2.level4.platform.Ch2L4Credits.register()
        daio7771.everytunnel.chapter2.level4.platform.Ch2L4SoundscapeHooks.register()
        Ch2L4Commands.register()
        EveryTunnel.LOGGER.info("${EveryTunnel.MOD_NAME}: Chapter 2 loaded")
    }

    /**
     * The world opened for the menu's Chapter 2: CONTINUE goes back to the saved game ([continueGame]); NEW GAME (or a CONTINUE with
     * nothing to continue) forgets Levels 2 to 4 and plays the prologue.
     */
    private fun startFromMenu(player: ServerPlayerEntity) {
        if (ChapterRequest.continuing && continueGame(player)) return
        Ch2L4.forget(player)
        Ch2L3.forget(player)
        Ch2L2.forget(player)
        PrologueSceneHooks.startFromMenu(player)
    }

    /**
     * CONTINUE: Level 4's saved game if it has one, else Level 3's; else Level 2's saved game, which at
     * its end stands the player in the lift, where the fall into Level 3 plays again from its start (`Ch2L2Ending`). False, and nothing
     * happens, with none.
     */
    private fun continueGame(player: ServerPlayerEntity): Boolean {
        if (Ch2L4.continueFromMenu(player)) return true
        if (Ch2L3.continueFromMenu(player)) return true
        return Ch2L2.continueFromMenu(player)
    }

    /** Level 1 is over, the screen black at the foot of its manhole: on into Level 2. If it cannot be, the player stays, told why. */
    private fun downTheManhole(player: ServerPlayerEntity) {
        val why = Ch2L2.enter(player, fadeIn = true)
        if (why == null) {
            Ch2L1.leave(player)
            return
        }
        EveryTunnel.LOGGER.warn("Chapter 2: Level 2 after Level 1: {}", why)
        DeathHooks.sendFade(player, 0f, 1f)
        player.sendMessage(Text.literal(why))
    }

    /** Level 2 is over, the screen black after its lift's fall: on into Level 3, where they wake. If it cannot be, the player stays, told why. */
    private fun intoTheArchives(player: ServerPlayerEntity) {
        val why = Ch2L3.enter(player, wake = true)
        if (why == null) {
            if (Ch2L2.active(player)) Ch2L2.leave(player)
            return
        }
        EveryTunnel.LOGGER.warn("Chapter 2: Level 3 after Level 2: {}", why)
        DeathHooks.sendFade(player, 0f, 1f)
        player.sendMessage(Text.literal(why))
    }

    /**
     * Level 3 is over, the screen white after its "Final Level" door: on into Level 4, the offices out of the Tesseract. False if it cannot be (the player stays, told why, and the
     * "To be continued" card is shown by the library's ending).
     */
    private fun intoTheOffices(player: ServerPlayerEntity): Boolean {
        val why = Ch2L4.enter(player, fadeIn = true)
        if (why == null) return true
        EveryTunnel.LOGGER.warn("Chapter 2: Level 4 after Level 3: {}", why)
        player.sendMessage(Text.literal(why))
        return false
    }
}
