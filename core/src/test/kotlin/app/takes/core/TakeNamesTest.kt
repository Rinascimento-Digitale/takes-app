package app.takes.core

import org.junit.Assert.assertEquals
import org.junit.Test

class TakeNamesTest {
    @Test fun theFirstTakeOfASceneIsTakeOne() {
        assertEquals("Teleprompter 1 – Take 1", TakeNames.next("Teleprompter 1", "Take", listOf(null, "Music 5.m4a")))
    }

    @Test fun takesCountOnFromTheHighestOfTheSameScene() {
        val existing = listOf("Teleprompter 1 – Take 1", "Teleprompter 1 – Take 3", "Teleprompter 1 – Take 3", "Kitchen – Take 7")
        assertEquals("Teleprompter 1 – Take 4", TakeNames.next("Teleprompter 1", "Take", existing))
        assertEquals("Kitchen – Take 8", TakeNames.next("Kitchen", "Take", existing))
        // A scene whose name starts like another one counts on its own.
        assertEquals("Teleprompter – Take 1", TakeNames.next("Teleprompter", "Take", existing))
    }

    @Test fun theNameIsTrimmedAndKeptWithinTheSourceLimit() {
        assertEquals("Intro – Prova 1", TakeNames.next("  Intro ", "Prova", emptyList()))
        assertEquals(255, TakeNames.next("x".repeat(400), "Take", emptyList()).length)
    }
}
