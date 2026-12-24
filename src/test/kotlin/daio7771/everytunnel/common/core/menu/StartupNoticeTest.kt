package daio7771.everytunnel.common.core.menu

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StartupNoticeTest {

    @Test
    fun `it cannot be closed before the prompt is there`() {
        assertFalse(StartupNotice.canClose(0.0))
        assertFalse(StartupNotice.canClose(StartupNotice.PROMPT_AT - 0.01))
        assertEquals(0f, StartupNotice.promptAlpha(StartupNotice.PROMPT_AT - 0.01, null))
        assertTrue(StartupNotice.canClose(StartupNotice.PROMPT_AT))
    }

    @Test
    fun `the text fades in before the prompt and both fade out when closed`() {
        assertEquals(0f, StartupNotice.textAlpha(0.0, null))
        assertEquals(1f, StartupNotice.textAlpha(StartupNotice.FADE_IN, null))
        assertTrue(StartupNotice.FADE_IN < StartupNotice.PROMPT_AT)
        val later = StartupNotice.PROMPT_AT + StartupNotice.PROMPT_FADE
        assertEquals(1f, StartupNotice.promptAlpha(later, null))
        assertEquals(0.5f, StartupNotice.textAlpha(later, StartupNotice.FADE_OUT / 2), 0.001f)
        assertEquals(0f, StartupNotice.textAlpha(later, StartupNotice.FADE_OUT))
        assertEquals(0f, StartupNotice.promptAlpha(later, StartupNotice.FADE_OUT))
    }

    @Test
    fun `it gives way to the menu only once it has faded out`() {
        assertFalse(StartupNotice.done(null))
        assertFalse(StartupNotice.done(StartupNotice.FADE_OUT - 0.01))
        assertTrue(StartupNotice.done(StartupNotice.FADE_OUT))
    }
}
