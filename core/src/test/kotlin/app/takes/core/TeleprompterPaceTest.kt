package app.takes.core

import org.junit.Assert.assertEquals
import org.junit.Test

class TeleprompterPaceTest {
    @Test fun wordsAreRunsOfNonBlankCharacters() {
        val text = "  Hello,  world!\nNew line\tok "
        val words = TeleprompterPace.wordSpans(text).map { text.substring(it) }
        assertEquals(listOf("Hello,", "world!", "New", "line", "ok"), words)
        assertEquals(emptyList<IntRange>(), TeleprompterPace.wordSpans(" \n\t "))
    }

    @Test fun theCurrentWordAdvancesAtAFixedRate() {
        // 2.5 words per second: word 0 for the first 0.4 s, word 1 until 0.8 s.
        assertEquals(0, TeleprompterPace.wordIndexAt(0.0, 2.5, 10))
        assertEquals(0, TeleprompterPace.wordIndexAt(0.39, 2.5, 10))
        assertEquals(1, TeleprompterPace.wordIndexAt(0.4, 2.5, 10))
        assertEquals(5, TeleprompterPace.wordIndexAt(2.0, 2.5, 10))
        // It stops on the last word and never goes negative.
        assertEquals(9, TeleprompterPace.wordIndexAt(60.0, 2.5, 10))
        assertEquals(0, TeleprompterPace.wordIndexAt(-1.0, 2.5, 10))
        // No words, no current word.
        assertEquals(-1, TeleprompterPace.wordIndexAt(3.0, 2.5, 0))
    }

    @Test fun aWordStartsAtTheTimeThatResumesOnIt() {
        assertEquals(2.0, TeleprompterPace.secondsAtWord(5, 2.5), 1e-9)
        assertEquals(5, TeleprompterPace.wordIndexAt(TeleprompterPace.secondsAtWord(5, 2.5), 2.5, 10))
    }

    @Test fun theRateStaysInItsRangeOnTenthSteps() {
        assertEquals(2.5f, TeleprompterPace.DEFAULT_WORDS_PER_SECOND, 0f)
        assertEquals(1.0f, TeleprompterPace.clampRate(0.2f), 0f)
        assertEquals(5.0f, TeleprompterPace.clampRate(9f), 0f)
        assertEquals(2.3f, TeleprompterPace.clampRate(2.26f), 1e-6f)
    }
}
