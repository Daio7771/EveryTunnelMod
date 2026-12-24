package daio7771.everytunnel.chapter2.level4.client

import daio7771.everytunnel.chapter2.level4.core.Ch2L4CreditsChalk as Chalk
import daio7771.everytunnel.chapter2.level4.core.Ch2L4CreditsScript as Script
import daio7771.everytunnel.chapter2.level4.platform.Ch2L4Credits
import daio7771.everytunnel.chapter2.platform.Ch2Sounds
import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.common.client.cutscene.CutsceneScreen
import daio7771.everytunnel.common.client.cutscene.CutsceneView
import daio7771.everytunnel.common.client.cutscene.SceneCurtain
import daio7771.everytunnel.common.client.effects.WorldHush
import daio7771.everytunnel.common.core.cutscene.HoldSkip
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.Screen
import net.minecraft.client.sound.MovingSoundInstance
import net.minecraft.client.sound.PositionedSoundInstance
import net.minecraft.client.sound.SoundInstance
import net.minecraft.sound.SoundCategory
import net.minecraft.text.Text
import net.minecraft.util.Identifier
import net.minecraft.util.Util
import org.lwjgl.glfw.GLFW
import kotlin.math.exp
import kotlin.math.sin

/**
 * Chapter 2's credits (the game's ending, part 4), on black, in the manner of chapter 1's: line drawings in chalk that draw themselves,
 * with their words beside them. The opening; eight screens, the drawing to one side and then to the other, its title typed out and its
 * lines one by one; what the game was made with; the thanks; and the sealed door, on which someone knocks three times. Between one drawing
 * and the next the chalk comes off as dust that gathers into the new one, and each drawing's two layers slide as the camera moves. Timed
 * by [Script] on the wall clock; the drawings are `credits/ch2.json` ([Chalk]), drawn by [Ch2L4CreditsPen]. Holding the jump key skips. At
 * the end, or skipped, out to black, back to the main menu (which saves the world) and the thank-you window over it
 * ([Ch2L4ThanksScreen]). Its texts are `every_tunnel.ch2.credits.*`.
 *
 * The server says when ([Ch2L4Credits]), right after Masterface's broadcast.
 */
class Ch2L4CreditsScreen private constructor(private val art: Chalk.Data) : Screen(Text.translatable("every_tunnel.ch2.credits.title")) {

    private val openedAt = Util.getMeasuringTimeMs()
    private val hold = HoldSkip()
    private var noticeUntil = 0L
    private var leavingAt = 0L
    private var knocked = false
    private var song: CreditsSong? = null

    /* The places on each drawing where its dust comes from and goes to, worked out once. */
    private val dust = HashMap<String, Array<Triple<Float, Float, Boolean>>>()

    private fun now(): Double = (Util.getMeasuringTimeMs() - openedAt) / 1000.0

    override fun init() {
        val window = client?.window ?: return
        GLFW.glfwSetInputMode(window.handle, GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_HIDDEN)
    }

    /**
     * The song stops with the screen and the world is heard again, however the screen goes (leaving from here, or the server closing). The
     * pointer back: nothing else brings it back on the way to the menu, where the thank-you window needs it.
     */
    override fun removed() {
        song?.let { client?.soundManager?.stop(it) }
        client?.let { WorldHush.set(it, false) }
        val window = client?.window ?: return
        GLFW.glfwSetInputMode(window.handle, GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL)
    }

    override fun shouldPause(): Boolean = false

    override fun shouldCloseOnEsc(): Boolean = false

    override fun keyPressed(keyCode: Int, scanCode: Int, modifiers: Int): Boolean {
        val client = client ?: return true
        noticeUntil = Util.getMeasuringTimeMs() + NOTICE_MS
        if (client.options.jumpKey.matchesKey(keyCode, scanCode)) hold.press(Util.getMeasuringTimeMs())
        return true
    }

    override fun keyReleased(keyCode: Int, scanCode: Int, modifiers: Int): Boolean {
        val client = client ?: return true
        if (client.options.jumpKey.matchesKey(keyCode, scanCode)) hold.release()
        return true
    }

    override fun tick() {
        val time = Util.getMeasuringTimeMs()
        if (leavingAt != 0L) {
            if (time - leavingAt >= FADE_OUT_MS) leave()
            return
        }
        val client = client ?: return
        // The song begins with the credits.
        if (song == null) song = CreditsSong(client).also { client.soundManager.play(it) }
        if (!knocked && now() >= Script.DOOR_AT + Script.KNOCK_AT) {
            knocked = true
            // The master category: the world's sounds are hushed under the credits.
            client.soundManager.play(PositionedSoundInstance.master(Ch2Sounds.CH2L4_DOOR_KNOCK, 1f, 1f))
        }
        if (hold.complete(time) || now() >= Script.LENGTH) {
            leavingAt = time
            song?.fadeOut()
        }
    }

    private fun leave() {
        val client = client ?: return
        WorldHush.set(client, false)
        song?.let { client.soundManager.stop(it) }
        CutsceneView.leaveForMenu(client)
        client.setScreen(Ch2L4ThanksScreen(client.currentScreen, art))
    }

    override fun render(context: DrawContext, mouseX: Int, mouseY: Int, delta: Float) {
        val t = now()
        val moment = Script.moment(t.coerceAtMost(Script.LENGTH - 0.001))
        val s = moment.s
        // The hand's shake changes a few times a second, as in drawn cartoons.
        val boil = (t * 6).toInt() % 3

        // Laid out for one window and fitted into this one, centered.
        val k = minOf(width / Chalk.VIEW_WIDTH, height / Chalk.VIEW_HEIGHT).toFloat()
        val left = (width - Chalk.VIEW_WIDTH.toFloat() * k) / 2f
        val top = (height - Chalk.VIEW_HEIGHT.toFloat() * k) / 2f
        context.fill(0, 0, width, height, BLACK)

        val matrices = context.matrices
        matrices.push()
        matrices.translate(left, top, 0f)
        matrices.scale(k, k, 1f)
        picture(context, moment, boil)
        dust(context, moment)
        motes(context, t)
        matrices.pop()

        // The bars of a film.
        val bar = (top + Chalk.BAR.toFloat() * k).toInt()
        context.fill(0, 0, width, bar, BLACK)
        context.fill(0, height - bar, width, height, BLACK)

        matrices.push()
        matrices.translate(left, top, 0f)
        matrices.scale(k, k, 1f)
        when (moment.part) {
            Script.Part.INTRO -> {
                val out = 1.0 - Script.smooth((s - (moment.length - Script.WORDS_OUT)) / 0.6)
                big(context, key("title"), 26.0, 3.4, out * Script.smooth((s - 1.2) / 1.5), 1.0 + 1.6 * s / moment.length)
                big(context, key("chapter"), 207.0, 1.5, out * Script.smooth((s - 3.5) / 1.2), 1.0 + s / moment.length)
            }
            Script.Part.SCREEN -> screenWords(context, moment)
            Script.Part.TOOLS -> block(context, moment, "tools.${moment.index + 1}", 1.8)
            Script.Part.THANKS -> block(context, moment, "thanks", 2.6)
            Script.Part.DOOR -> words(context, key("door"), Chalk.CENTER_X, 205.0, 1.0, Script.fade(s, Script.DOOR_LINE_AT, Script.BLACK_AT))
        }
        matrices.pop()

        val time = Util.getMeasuringTimeMs()
        val out = if (leavingAt == 0L) 0.0 else (time - leavingAt).toDouble() / FADE_OUT_MS
        val dark = if (moment.part == Script.Part.DOOR && s >= Script.BLACK_AT) 1.0 else 0.0
        val black = maxOf(1.0 - t / OPENING, out, dark).coerceIn(0.0, 1.0)
        if (black > 0.0) context.fill(0, 0, width, height, (black * 255).toInt() shl 24)
        val progress = hold.progress(time)
        val key = client?.options?.jumpKey
        if (key != null && (progress > 0.0 || time < noticeUntil)) {
            CutsceneScreen.drawHoldNotice(context, textRenderer, width, height, key.boundKeyLocalizedText, progress)
        }
    }

    // ---------------------------------------------------------------- the drawings

    /** The drawing of this moment, if it has one, as far as it has got; it goes as its dust comes off. */
    private fun picture(context: DrawContext, moment: Script.Moment, boil: Int) {
        val s = moment.s
        val leaving = 1.0 - Script.smooth((s - (moment.length - Chalk.Dust.OUT)) / 0.5)
        fun light(box: Chalk.Box, alpha: Double) =
            Ch2L4CreditsPen.light(context, box.x + box.width / 2, box.y + box.height / 2, box.width * 0.75, box.height * 0.75, alpha)
        when (moment.part) {
            Script.Part.INTRO -> {
                light(Chalk.INTRO_BOX, Script.smooth(s / 2.0) * leaving)
                Ch2L4CreditsPen.drawing(context, art, art.drawing("intro"), Chalk.INTRO_BOX, Script.INTRO_REVEAL, s, moment.length, boil, leaving)
            }
            Script.Part.SCREEN -> {
                val box = Chalk.screenBox(moment.index)
                light(box, Script.smooth(s / 2.0) * leaving)
                Ch2L4CreditsPen.drawing(context, art, art.drawing(Chalk.SCREENS[moment.index]), box, Script.SCREEN_REVEAL, s, moment.length, boil, leaving, turn(moment.index))
            }
            Script.Part.DOOR -> {
                // Each knock shakes the door and flashes its red strokes.
                var shake = 0.0
                var flash = 0.0
                for (blow in Script.BLOWS) {
                    val since = s - Script.KNOCK_AT - blow
                    if (since < 0) continue
                    shake += 3.0 * sin(since * 60.0) * exp(-since * 9.0)
                    flash = maxOf(flash, 1.0 - since / 1.2)
                }
                val box = Chalk.DOOR_BOX.copy(x = Chalk.DOOR_BOX.x + shake)
                light(box, Script.smooth(s / 2.0))
                Ch2L4CreditsPen.drawing(context, art, art.drawing("door"), box, Script.DOOR_REVEAL, s, moment.length, boil, 1.0, red = flash)
            }
            Script.Part.TOOLS, Script.Part.THANKS -> Unit
        }
    }

    private fun turn(screen: Int): Int = if (screen % 2 == 0) 1 else -1

    /** Which drawing is number [n] of the ones that follow one another (the opening, the screens, the door), with its box and turn. */
    private fun link(n: Int): Triple<String, Chalk.Box, Int> = when (n) {
        0 -> Triple("intro", Chalk.INTRO_BOX, 1)
        Script.SCREENS + 1 -> Triple("door", Chalk.DOOR_BOX, 1)
        else -> Triple(Chalk.SCREENS[n - 1], Chalk.screenBox(n - 1), turn(n - 1))
    }

    /** The place on the window of mote [i]'s spot on drawing [n], with the camera [u] through that drawing's part. */
    private fun spot(n: Int, i: Int, u: Double): Pair<Double, Double> {
        val (name, box, turn) = link(n)
        val (x, y, front) = dust.getOrPut(name) { Chalk.Dust.places(art.drawing(name)) }[i]
        val place = Chalk.place(box, front, u, turn, art.width, art.height)
        return (place.left + x * place.scale) to (place.top + y * place.scale)
    }

    /**
     * The chalk coming off the drawing that is ending, or gathering into the one that is beginning. Where one follows straight on another,
     * the motes are in the same places at the change; where not (before the tools, and before the door), they die away and come back.
     */
    private fun dust(context: DrawContext, moment: Script.Moment) {
        val s = moment.s
        val n = when (moment.part) {
            Script.Part.INTRO -> 0
            Script.Part.SCREEN -> moment.index + 1
            Script.Part.DOOR -> Script.SCREENS + 1
            else -> return
        }
        val last = Script.SCREENS + 1
        if (s < Chalk.Dust.IN && n > 0) {
            val p = s / Chalk.Dust.IN
            val straight = n != last
            val landing = 1.0 - Script.smooth((p - 0.75) / 0.25)
            val rising = if (straight) 1.0 else Script.smooth(p / 0.3)
            Ch2L4CreditsPen.motes(context, Chalk.Dust.COUNT, half = 0.55f, mote = { i ->
                val (fx, fy) = spot(n - 1, i, 1.0)
                val (tx, ty) = spot(n, Chalk.Dust.target(i), 0.0)
                val (cx, cy) = Chalk.Dust.cloud(i, fx, fy, tx, ty)
                val (x, y) = Chalk.Dust.travel(i, p, cx, cy, tx, ty)
                Triple(x, y, landing * rising * (0.55 + 0.45 * Chalk.hashed(i, 4)))
            })
        } else if (s > moment.length - Chalk.Dust.OUT && n < last) {
            val p = (s - (moment.length - Chalk.Dust.OUT)) / Chalk.Dust.OUT
            val straight = n != Script.SCREENS
            val dying = if (straight) 1.0 else 1.0 - p * p
            val risen = Script.smooth(p / 0.15)
            Ch2L4CreditsPen.motes(context, Chalk.Dust.COUNT, half = 0.55f, mote = { i ->
                val (fx, fy) = spot(n, i, 1.0)
                val (tx, ty) = spot(n + 1, Chalk.Dust.target(i), 0.0)
                val (cx, cy) = Chalk.Dust.cloud(i, fx, fy, tx, ty)
                val (x, y) = Chalk.Dust.travel(i, p, fx, fy, cx, cy)
                Triple(x, y, dying * risen * (0.55 + 0.45 * Chalk.hashed(i, 4)))
            })
        }
    }

    /** A few motes always rising in the dark. */
    private fun motes(context: DrawContext, t: Double) {
        Ch2L4CreditsPen.motes(context, MOTES, { i ->
            val x = (Chalk.hashed(i, 1) + 0.01 * sin(t * 0.7 + i)) * Chalk.VIEW_WIDTH
            val y = (Chalk.hashed(i, 2) - t * (0.006 + 0.014 * Chalk.hashed(i, 3))).mod(1.0) * Chalk.VIEW_HEIGHT
            Triple(x, y, 0.12 + 0.2 * Chalk.hashed(i, 4))
        }, 0.3f)
    }

    // ---------------------------------------------------------------- the words

    /** A screen's title typed out on the side away from its drawing, a red rule under it, and its lines one by one. */
    private fun screenWords(context: DrawContext, moment: Script.Moment) {
        val s = moment.s
        val n = moment.index + 1
        val x = Chalk.wordsLeft(moment.index)
        val out = 1.0 - Script.smooth((s - (moment.length - Script.WORDS_OUT)) / 0.6)
        val name = key("screen.$n.name")
        val scale = minOf(2.0, Chalk.WORDS_WIDTH.toDouble() / textRenderer.getWidth(name).coerceAtLeast(1))
        words(context, name.take(((s - Script.TITLE_AT) / Script.TYPE_EVERY).toInt().coerceAtLeast(0)), x, 50.0, scale, out, centre = false)
        val rule = (172 * Script.smooth((s - Script.RULE_AT) / 0.9)).toInt()
        val ink = (out * 255).toInt()
        if (ink >= 8 && rule > 0) context.fill(x.toInt(), 71, x.toInt() + rule, 72, (ink shl 24) or RED_RGB)
        var y = 82.0
        for ((i, paragraph) in key("screen.$n.text").split("\n").withIndex()) {
            val alpha = Script.smooth((s - Script.LINES_AT[i.coerceAtMost(Script.LINES_AT.size - 1)]) / 0.7)
            for (line in wrap(paragraph, Chalk.WORDS_WIDTH)) {
                words(context, line, x + 8 * (1.0 - alpha), y, 1.0, alpha * out, centre = false)
                y += 11.0
            }
            y += 5.0
        }
    }

    /** A block of centred lines over the empty stage, the first of them large. */
    private fun block(context: DrawContext, moment: Script.Moment, name: String, heading: Double) {
        val alpha = Script.fade(moment.s, 0.2, moment.length)
        val lines = wrap(key(name), 330)
        var y = 112.0 - (lines.size * 13 + 10) / 2.0
        for ((i, line) in lines.withIndex()) {
            words(context, line, Chalk.CENTER_X, y, if (i == 0) heading else 1.1, alpha)
            y += if (i == 0) heading * 9 + 8 else 13.0
        }
    }

    // ---------------------------------------------------------------- lettering

    /** Great words across the middle with their top at [y], standing out like the game's logo: the same behind them, darker, step by step. */
    private fun big(context: DrawContext, text: String, y: Double, scale: Double, alpha: Double, spacing: Double) {
        val wide = textRenderer.getWidth(text) + spacing * (text.length - 1)
        val size = minOf(scale, BIG_WIDTH / wide)
        for ((step, colour) in EXTRUDE) {
            val shift = step * size * 0.28
            words(context, text, Chalk.CENTER_X + shift, y + shift, size, alpha, spacing = spacing, rgb = colour)
        }
        words(context, text, Chalk.CENTER_X, y, size, alpha, spacing = spacing)
    }

    /** A line of words, chalk white unless [rgb] says otherwise, with its top at [y], starting at [x] or centred on it, one at a time when [spacing] sets them apart. */
    private fun words(context: DrawContext, text: String, x: Double, y: Double, scale: Double, alpha: Double, spacing: Double = 0.0, centre: Boolean = true, rgb: Int = CHALK_RGB) {
        // Below this the game draws the text at full strength.
        val ink = (alpha * 255).toInt()
        if (ink < 8 || text.isEmpty()) return
        val colour = (ink.coerceAtMost(255) shl 24) or rgb
        val wide = textRenderer.getWidth(text) + spacing * (text.length - 1)
        val matrices = context.matrices
        matrices.push()
        matrices.translate((if (centre) x - wide * scale / 2 else x).toFloat(), y.toFloat(), 0f)
        matrices.scale(scale.toFloat(), scale.toFloat(), 1f)
        if (spacing == 0.0) {
            context.drawText(textRenderer, text, 0, 0, colour, false)
        } else {
            var at = 0.0
            for (letter in text) {
                matrices.push()
                matrices.translate(at.toFloat(), 0f, 0f)
                context.drawText(textRenderer, letter.toString(), 0, 0, colour, false)
                matrices.pop()
                at += textRenderer.getWidth(letter.toString()) + spacing
            }
        }
        matrices.pop()
    }

    private fun key(name: String): String = Text.translatable("every_tunnel.ch2.credits.$name").string

    /** [text] broken at its line breaks, and at its spaces into lines no wider than [room]. */
    private fun wrap(text: String, room: Int): List<String> {
        val lines = mutableListOf<String>()
        for (part in text.split("\n")) {
            var line = ""
            for (word in part.split(' ')) {
                val joined = if (line.isEmpty()) word else "$line $word"
                if (line.isEmpty() || textRenderer.getWidth(joined) <= room) {
                    line = joined
                } else {
                    lines += line
                    line = word
                }
            }
            lines += line
        }
        return lines
    }

    /**
     * The credits' song, in the head. It plays in the master category, which the hush over the world leaves alone, at the volume the player
     * gave the music; [fadeOut] takes it away on the way out.
     */
    private class CreditsSong(private val client: MinecraftClient) :
        MovingSoundInstance(Ch2Sounds.CH2L4_CREDITS_SONG, SoundCategory.MASTER, SoundInstance.createRandom()) {

        private var fadingTicks = -1

        init {
            relative = true
            attenuationType = SoundInstance.AttenuationType.NONE
            volume = musicVolume()
        }

        fun fadeOut() {
            if (fadingTicks < 0) fadingTicks = 0
        }

        private fun musicVolume(): Float = client.options.getSoundVolume(SoundCategory.MUSIC)

        override fun tick() {
            if (fadingTicks >= 0) fadingTicks++
            val left = if (fadingTicks < 0) 1f else (1f - fadingTicks / FADE_OUT_TICKS).coerceAtLeast(0f)
            // Never quite nothing: the game stops a sound that plays at zero.
            volume = (musicVolume() * left).coerceAtLeast(0.0001f)
        }
    }

    companion object {
        private const val BIG_WIDTH = 401.0
        private const val MOTES = 90

        /** The steps behind the great words, the farthest first: how far and how dark. */
        private val EXTRUDE = listOf(4 to 0x303034, 3 to 0x3E3E42, 2 to 0x4E4E50, 1 to 0x606060)

        private const val OPENING = 0.6
        private const val FADE_OUT_MS = 1200L
        private const val FADE_OUT_TICKS = 22f
        private const val NOTICE_MS = 3000L

        private const val BLACK = 0xFF000000.toInt()
        /** Without its alpha, which is added where it is used. */
        private const val CHALK_RGB = 0xE8E9E2
        private const val RED_RGB = 0xD63E30

        private val DRAWINGS = Identifier(EveryTunnel.MOD_ID, "credits/ch2.json")

        fun register() {
            ClientPlayNetworking.registerGlobalReceiver(Ch2L4Credits.PACKET) { client, _, _, _ -> client.execute { open(client) } }
        }

        private fun open(client: MinecraftClient) {
            // The broadcast before may still be winding down here: it is over, and its black curtain is this screen's now.
            CutsceneView.stop(client, false, leaving = true)
            SceneCurtain.taken()
            val json = client.resourceManager.getResourceOrThrow(DRAWINGS).inputStream.bufferedReader().use { it.readText() }
            client.setScreen(Ch2L4CreditsScreen(Chalk.parse(json)))
            // After the screen: one already up gives the hush back as it goes.
            WorldHush.set(client, true)
        }
    }
}
