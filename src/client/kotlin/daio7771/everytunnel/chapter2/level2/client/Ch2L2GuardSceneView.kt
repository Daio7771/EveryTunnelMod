package daio7771.everytunnel.chapter2.level2.client

import daio7771.everytunnel.chapter2.core.ElevatorFall
import daio7771.everytunnel.chapter2.level2.core.GuardIntro
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2GuardScene
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2GuardScenes
import daio7771.everytunnel.chapter2.level2.platform.Ch2L2Scenes
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.common.client.cutscene.CutsceneView
import daio7771.everytunnel.common.core.cutscene.SceneFrame
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.sound.PositionedSoundInstance
import net.minecraft.client.sound.SoundInstance
import net.minecraft.sound.SoundCategory
import net.minecraft.sound.SoundEvent
import net.minecraft.sound.SoundEvents

/**
 * One of the Observant Guard's cinematics on the client ([Ch2L2GuardScenes]): the scene ([kind], its timeline built by the server's scene
 * from the Guard's timings) that [CutsceneView] plays when the server says it begins, round the place it sends. No speaker, no voice:
 * the Guard has none. The entrance shakes and flashes with [GuardIntro]. A scene with a [track] (the lift's fall) plays it flat when it
 * begins and cuts it if skipped; when the scene simply ends the track plays on (the fall's ringing runs into the wake).
 */
class Ch2L2GuardSceneView(
    private val scene: Ch2L2GuardScene,
    private val shakeAt: (Double) -> Double = { 0.0 },
    private val flashAt: (Double) -> Double = { 0.0 },
    drawsPlayer: Boolean = false,
    private val track: SoundEvent? = null,
    /** It gives the view back out of black even when not skipped. */
    private val black: Boolean = false,
    /** It is skipped by holding the key, not by pressing it twice. */
    private val holds: Boolean = false,
    /** A sound of its own at this tick, flat (the walker's own footfalls). */
    private val stepAt: (Int) -> Boolean = { false },
    /** What the scene moves on the client itself, tick by tick, round its place. */
    private val drive: (MinecraftClient, SceneFrame, Int) -> Unit = { _, _, _ -> },
    /** A picture over the whole screen (width, height, the scene's tick): a scene that is drawn, not filmed. */
    private val draw: (DrawContext, Int, Int, Double) -> Unit = { _, _, _, _ -> },
    /** When it is over, watched or skipped: what it held (its pictures) can go. */
    private val over: () -> Unit = {},
    /** Shown between the cinema's black bands. */
    private val framed: Boolean = true,
    /** Another scene follows it: the screen stays black until that one begins. */
    private val leadsOn: Boolean = false,
    /** The world is silent while it plays. */
    private val hushesWorld: Boolean = false,
) {

    private var place: SceneFrame? = null

    private var playing: SoundInstance? = null

    val kind = object : CutsceneView.Kind({ scene.clientTimeline() }, scene.skipId, null, "voice.", drawsPlayer) {
        override val endsOnBlack: Boolean = black

        override val holdToSkip: Boolean = holds

        override val framed: Boolean = this@Ch2L2GuardSceneView.framed

        override val leadsOn: Boolean = this@Ch2L2GuardSceneView.leadsOn

        override val hushesWorld: Boolean = this@Ch2L2GuardSceneView.hushesWorld

        override fun ticked(client: MinecraftClient, tick: Int) {
            if (stepAt(tick)) client.soundManager.play(PositionedSoundInstance.master(SoundEvents.BLOCK_STONE_STEP, 0.9f, 0.35f))
            place?.let { drive(client, it, tick) }
        }

        override fun draw(context: DrawContext, width: Int, height: Int, t: Double) =
            this@Ch2L2GuardSceneView.draw.invoke(context, width, height, t)

        override fun shake(n: Double): Double = shakeAt(n)

        override fun flash(t: Double): Double = flashAt(t)

        override fun stopped(client: MinecraftClient) {
            // A track does not run on into what follows: neither under the next scene nor out of a silent one.
            if (this@Ch2L2GuardSceneView.leadsOn || this@Ch2L2GuardSceneView.hushesWorld) {
                playing?.let { client.soundManager.stop(it) }
                playing = null
            }
            over()
        }

        override fun started(client: MinecraftClient, at: SceneFrame) {
            place = at
            val sound = track ?: return
            playing?.let { client.soundManager.stop(it) }
            playing = PositionedSoundInstance(
                // In a silent scene the track is its own sound, which the hush leaves alone (`WorldHush`).
                sound.id, if (this@Ch2L2GuardSceneView.hushesWorld) SoundCategory.MASTER else SoundCategory.AMBIENT, 1.0f, 1.0f, SoundInstance.createRandom(),
                false, 0, SoundInstance.AttenuationType.NONE, 0.0, 0.0, 0.0, true,
            ).also { client.soundManager.play(it) }
        }
    }

    fun register() {
        ClientPlayNetworking.registerGlobalReceiver(scene.startId) { client, _, buf, _ ->
            val (frame, extras) = scene.readStart(buf)
            client.execute { if (scene.clientBegin(extras)) CutsceneView.start(client, kind, frame) }
        }
        ClientPlayNetworking.registerGlobalReceiver(scene.endId) { client, _, buf, _ ->
            val skipped = buf.readBoolean()
            client.execute {
                if (skipped) {
                    playing?.let { client.soundManager.stop(it) }
                    playing = null
                }
                CutsceneView.stop(client, skipped)
            }
        }
    }

    companion object {
        fun registerAll() {
            Ch2L2GuardSceneView(Ch2L2GuardScenes.INTRO, GuardIntro::shake, GuardIntro::flash).register()
            Ch2L2GuardSceneView(Ch2L2GuardScenes.DEATH).register()
            Ch2L2ReunionView.register()
            // The lift's fall into Level 3: its shake and its one track.
            Ch2L2GuardSceneView(Ch2L2Scenes.FALL, shakeAt = ElevatorFall::shake, track = Ch2Sounds.CH2L3_FALL).register()
        }
    }
}
