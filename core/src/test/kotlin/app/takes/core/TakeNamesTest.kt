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

    @Test fun longSceneNamesKeepCountingAcrossTruncatedTakes() {
        val longScene = "x".repeat(400)
        val take1 = TakeNames.next(longScene, "Take", emptyList())
        assertEquals(255, take1.length)
        assert(take1.endsWith(" – Take 1"))

        val take2 = TakeNames.next(longScene, "Take", listOf(take1))
        assertEquals(255, take2.length)
        assert(take2.endsWith(" – Take 2"))

        // Crossing from 1-digit to 2-digit take numbers trims one more char from the scene and still counts on.
        val take9 = take1.dropLast(1) + "9"
        val take10 = TakeNames.next(longScene, "Take", listOf(take1, take9))
        assertEquals(255, take10.length)
        assert(take10.endsWith(" – Take 10"))

        val take11 = TakeNames.next(longScene, "Take", listOf(take1, take9, take10))
        assertEquals(255, take11.length)
        assert(take11.endsWith(" – Take 11"))
    }
}
