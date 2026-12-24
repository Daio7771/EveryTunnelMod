package daio7771.everytunnel.chapter2

import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.chapter2.client.Ch2HackMenuScreen
import daio7771.everytunnel.chapter2.level1.client.Ch2L1IntroView
import daio7771.everytunnel.chapter2.level2.client.Ch2L2EndingOverlay
import daio7771.everytunnel.chapter2.level2.client.Ch2L2GuardSceneView
import daio7771.everytunnel.chapter2.level3.core.BigDoorScene
import daio7771.everytunnel.chapter2.level3.client.ArchiveHunterRenderer
import daio7771.everytunnel.chapter2.level3.client.UnknownGuardRenderer
import daio7771.everytunnel.chapter2.level4.client.Ch2L4ObjectivePanel
import daio7771.everytunnel.chapter2.level4.client.Ch2L4TapeSound
import daio7771.everytunnel.chapter2.level4.client.Ch2L4TaskArrow
import daio7771.everytunnel.chapter2.level4.client.Ch2L4TaskListScreen
import daio7771.everytunnel.chapter2.level4.core.Ch2L4MeetingScript
import daio7771.everytunnel.chapter2.level4.platform.Ch2L4Meeting
import daio7771.everytunnel.chapter2.level4.client.DockDirectorRenderer
import daio7771.everytunnel.chapter2.level4.client.PaleMan14Renderer
import daio7771.everytunnel.chapter2.level4.client.PoliceCarRenderer
import daio7771.everytunnel.chapter2.level4.client.SurvivorRenderer
import daio7771.everytunnel.chapter2.level3.client.Ch2L3ChaseFeel
import daio7771.everytunnel.chapter2.level3.client.Ch2L3PastSubtitles
import daio7771.everytunnel.chapter2.level3.client.Ch2L3CrtScreen
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3Pillars
import daio7771.everytunnel.chapter2.level3.platform.Ch2L3Wake
import daio7771.everytunnel.chapter2.level1.client.Ch2L1MeetingView
import daio7771.everytunnel.chapter2.level1.client.Ch2L1Subtitles
import daio7771.everytunnel.chapter2.level1.client.FactoryNpcRenderer
import daio7771.everytunnel.chapter2.level1.client.HoldBar
import daio7771.everytunnel.chapter2.level1.client.CaughtOverlay
import daio7771.everytunnel.chapter2.level1.client.Ch2L1CentrifugeRenderer
import daio7771.everytunnel.chapter2.level1.client.GaugeLogScreen
import daio7771.everytunnel.chapter2.level1.client.Ch2L1OfficeView
import daio7771.everytunnel.chapter2.level1.client.KeypadScreen
import daio7771.everytunnel.chapter2.level1.client.NonameOsFilesScreen
import daio7771.everytunnel.chapter2.level1.client.NonameOsScreen
import daio7771.everytunnel.chapter2.level1.client.ObjectivePanel
import daio7771.everytunnel.chapter2.level1.client.TaskArrow
import daio7771.everytunnel.chapter2.level2.client.ObservantGuardRenderer
import daio7771.everytunnel.chapter2.level2.client.VibrationCreatureRenderer
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2Maw
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.chapter2.platform.Ch2Blocks
import daio7771.everytunnel.chapter2.platform.Ch2Entities
import daio7771.everytunnel.chapter2.prologue.client.PrologueView
import daio7771.everytunnel.chapter2.prologue.client.ScientistRenderer
import daio7771.everytunnel.common.client.render.SecurityCameraRenderer
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry
import net.minecraft.client.render.RenderLayer
import net.minecraft.client.render.entity.FlyingItemEntityRenderer
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories

/**
 * Chapter 2's client entrypoint, declared in `fabric.mod.json` after the base game's (`common.client.EveryTunnelClient`): its scenes for the
 * cutscene view ([PrologueView], [Ch2L1IntroView], [Ch2L1MeetingView]), its Level 1's HUD (subtitles, objective panel, hold bar), the guide arrow and
 * NonameOS, its people's and cameras' renderers and its blocks' render layers, and the test menu ([Ch2HackMenuScreen], test jars only).
 */
object Chapter2Client : ClientModInitializer {

    override fun onInitializeClient() {
        PrologueView.register()
        Ch2L1IntroView.register()
        Ch2L2GuardSceneView.registerAll()
        // Level 3's wake-up after the lift's fall: the same first-person scene view.
        Ch2L2GuardSceneView(Ch2L3Wake.WAKE).register()
        // The Big Door's cinematic in the Pillars room (F3): the camera shakes as the mechanism moves.
        Ch2L2GuardSceneView(Ch2L3Pillars.OPENING, shakeAt = BigDoorScene::shake).register()
        // The CRT screens' hints (F4): the screen the server opens when one is used.
        Ch2L3CrtScreen.register()
        // The chase's feel (F8c-2): the tremor, the heartbeat, the breathing and the SPACE prompt the server's chase packet drives.
        Ch2L3ChaseFeel.register()
        // The Past's scene (F12A-3): the scientist's lines' subtitles, which the server's line packet drives.
        Ch2L3PastSubtitles.register()
        Ch2L2EndingOverlay.register()
        // The test menu (F8): its key exists in test jars only.
        Ch2HackMenuScreen.register()
        registerMawClient()
        Ch2L1MeetingView.register()
        Ch2L1Subtitles.register()
        ObjectivePanel.register()
        HoldBar.register()
        TaskArrow.register()
        Ch2L4TaskArrow.register()
        Ch2L4ObjectivePanel.register()
        Ch2L4TapeSound.register()
        Ch2L4TaskListScreen.register()
        // Level 4's meeting with the director (the manager's task list done): the first-person scene view, with the shake of the "pum!".
        Ch2L2GuardSceneView(Ch2L4Meeting.SCENE, shakeAt = Ch2L4MeetingScript::shake).register()
        Ch2L2GuardSceneView(
            daio7771.everytunnel.chapter2.level4.platform.Ch2L4Rematch.DEATH_SCENE, shakeAt = daio7771.everytunnel.chapter2.level4.core.Ch2L4FallScript::shake,
            // A floating camera: the player is in the shot.
            drawsPlayer = true,
        ).register()
        Ch2L2GuardSceneView(
            daio7771.everytunnel.chapter2.level4.platform.Ch2L4Rematch.SCARE_SCENE, shakeAt = daio7771.everytunnel.chapter2.level4.core.Ch2L4ScareScript::shake,
        ).register()
        Ch2L2GuardSceneView(daio7771.everytunnel.chapter2.level4.platform.Ch2L4Boss.INTRO_SCENE, shakeAt = daio7771.everytunnel.chapter2.level4.core.Ch2L4BossScripts::introShake).register()
        Ch2L2GuardSceneView(daio7771.everytunnel.chapter2.level4.platform.Ch2L4Boss.END_SCENE, shakeAt = daio7771.everytunnel.chapter2.level4.core.Ch2L4BossScripts::endShake, black = true, leadsOn = true).register()
        // The game's ending, part 1: the police outside (held to skip).
        Ch2L2GuardSceneView(
            daio7771.everytunnel.chapter2.level4.platform.Ch2L4Exit.SCENE,
            track = Ch2Sounds.CH2L4_EXIT_BIRDS, black = true, holds = true, leadsOn = true, stepAt = daio7771.everytunnel.chapter2.level4.core.Ch2L4ExitScript::footstep,
            drive = daio7771.everytunnel.chapter2.level4.client.Ch2L4ExitDrive::tick,
        ).register()
        // Part 2: the newspapers, drawn over the screen (held to skip).
        Ch2L2GuardSceneView(
            daio7771.everytunnel.chapter2.level4.platform.Ch2L4News.SCENE,
            track = Ch2Sounds.CH2L4_NEWS_ROOM, black = true, holds = true, leadsOn = true, hushesWorld = true,
            drive = daio7771.everytunnel.chapter2.level4.client.Ch2L4NewsView::sounds,
            draw = daio7771.everytunnel.chapter2.level4.client.Ch2L4NewsView::draw,
            over = daio7771.everytunnel.chapter2.level4.client.Ch2L4NewsView::release,
        ).register()
        // Part 3: Masterface's broadcast, drawn over the screen (held to skip).
        Ch2L2GuardSceneView(
            daio7771.everytunnel.chapter2.level4.platform.Ch2L4Origins.SCENE,
            track = Ch2Sounds.CH2L4_ORIGINS_BED, black = true, holds = true, framed = false, leadsOn = true, hushesWorld = true,
            draw = daio7771.everytunnel.chapter2.level4.client.Ch2L4OriginsView::draw,
            over = daio7771.everytunnel.chapter2.level4.client.Ch2L4OriginsView::release,
        ).register()
        // Part 4: the credits, then the main menu and the thank-you window.
        daio7771.everytunnel.chapter2.level4.client.Ch2L4CreditsScreen.register()
        NonameOsScreen.register()
        NonameOsFilesScreen.register()
        KeypadScreen.register()
        GaugeLogScreen.register()
        CaughtOverlay.register()
        Ch2L1OfficeView.register()
        EntityRendererRegistry.register(Ch2Entities.FACTORY_NPC, ::FactoryNpcRenderer)
        EntityRendererRegistry.register(Ch2Entities.SCIENTIST, ::ScientistRenderer)
        EntityRendererRegistry.register(Ch2Entities.VIBRATION_CREATURE, ::VibrationCreatureRenderer)
        EntityRendererRegistry.register(Ch2Entities.OBSERVANT_GUARD, ::ObservantGuardRenderer)
        EntityRendererRegistry.register(Ch2Entities.DOCK_DIRECTOR, ::DockDirectorRenderer)
        EntityRendererRegistry.register(Ch2Entities.SURVIVOR, ::SurvivorRenderer)
        EntityRendererRegistry.register(Ch2Entities.POLICE_CAR, ::PoliceCarRenderer)
        daio7771.everytunnel.chapter2.level4.client.Ch2L4ChamberAmbience.register()
        daio7771.everytunnel.chapter2.level4.client.Ch2L4Music.register()
        daio7771.everytunnel.chapter2.level4.client.Ch2L4RowanSpeakers.register()
        daio7771.everytunnel.chapter2.level4.client.Ch2L4SawSound.register()
        EntityRendererRegistry.register(Ch2Entities.PALE_MAN_14, ::PaleMan14Renderer)
        EntityRendererRegistry.register(Ch2Entities.ARCHIVE_HUNTER, ::ArchiveHunterRenderer)
        EntityRendererRegistry.register(Ch2Entities.UNKNOWN_GUARD, ::UnknownGuardRenderer)
        EntityRendererRegistry.register(Ch2Entities.THROWN_PIPE, ::FlyingItemEntityRenderer)
        EntityRendererRegistry.register(Ch2Entities.THROWN_LOOT, ::FlyingItemEntityRenderer)
        BlockEntityRendererFactories.register(Ch2Blocks.CENTRIFUGE_ENTITY, ::Ch2L1CentrifugeRenderer)
        BlockEntityRendererFactories.register(Ch2Blocks.FACTORY_CAMERA_ENTITY) { SecurityCameraRenderer(it, Ch2Blocks.FACTORY_CAMERA, sweeping = true) }
        BlockRenderLayerMap.INSTANCE.putBlock(Ch2Blocks.DIRT_SPOT, RenderLayer.getCutout())
        BlockRenderLayerMap.INSTANCE.putBlock(Ch2Blocks.PUMP_BEACON, RenderLayer.getCutout())
        BlockRenderLayerMap.INSTANCE.putBlock(Ch2Blocks.FACTORY_GLASS, RenderLayer.getTranslucent())
        BlockRenderLayerMap.INSTANCE.putBlock(Ch2Blocks.BLOOD_SPLATTER, RenderLayer.getCutout())
        daio7771.everytunnel.chapter2.level4.client.ShotgunAmmoHud.register()
        EveryTunnel.LOGGER.info("${EveryTunnel.MOD_NAME}: Chapter 2 loaded (client)")
    }

    /** Stone Maw's arena (phase 6.1): the server says when the jump is blocked there ([Ch2L2Maw.JUMP_PACKET]); the base game's jump rule reads it. */
    private fun registerMawClient() {
        ClientPlayNetworking.registerGlobalReceiver(Ch2L2Maw.JUMP_PACKET) { client, _, buf, _ ->
            val blocked = buf.readBoolean()
            client.execute { Ch2L2Maw.clientJumpBlocked = blocked }
        }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> Ch2L2Maw.clientJumpBlocked = false }
    }
}
