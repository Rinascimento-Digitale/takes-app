package app.takes.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TeleprompterScenesTest {
    // Each scene is named after its text in these tests, so a moved or removed scene is easy to follow.
    private fun list(vararg texts: String, current: Int = 0) = SceneList(texts.map { Scene(name = "n$it", text = it) }, current)

    @Test fun addingAppendsAnEmptyNamedSceneAndKeepsTheCurrentOne() {
        val added = SceneList(listOf(Scene("Intro", "A")), 0).add("Scene 2")
        assertEquals(SceneList(listOf(Scene("Intro", "A"), Scene("Scene 2", "")), 0), added)
    }

    @Test fun editingChangesOneSceneOnly() {
        assertEquals(
            SceneList(listOf(Scene("Intro", "A"), Scene("Kitchen", "B2")), 1),
            SceneList(listOf(Scene("Intro", "A"), Scene("Scene 2", "B")), 1).edit(1) { it.copy(name = "Kitchen", text = "B2") },
        )
    }

    @Test fun removingASceneBeforeTheCurrentOneKeepsTheSameSceneCurrent() {
        assertEquals(list("A", "C", current = 1), list("A", "B", "C", current = 2).remove(1))
        // Removing the current scene makes the next one current, or the last one at the end.
        assertEquals(list("A", "C", current = 1), list("A", "B", "C", current = 1).remove(1))
        assertEquals(list("A", "B", current = 1), list("A", "B", "C", current = 2).remove(2))
        // Removing after the current scene changes nothing about it.
        assertEquals(list("A", "B", current = 0), list("A", "B", "C", current = 0).remove(2))
    }

    @Test fun theLastSceneIsNeverRemovedOnlyEmptied() {
        assertEquals(SceneList(listOf(Scene("nOnly", "")), 0), list("Only").remove(0))
    }

    @Test fun movingASceneCarriesTheCurrentMarkWithIt() {
        assertEquals(list("B", "A", "C", current = 1), list("A", "B", "C", current = 0).move(0, 1))
        // Moving another scene across the current one shifts the mark to keep the same scene.
        assertEquals(list("B", "A", "C", current = 0), list("A", "B", "C", current = 1).move(0, 1))
        assertEquals(list("B", "A", "C", current = 2), list("A", "B", "C", current = 2).move(0, 1))
        // Out of range changes nothing.
        assertEquals(list("A", "B", current = 0), list("A", "B").move(1, 2))
    }

    @Test fun theCameraSkipsEmptyScenes() {
        val scenes = list("A", " ", "", "D", "", current = 0)
        assertEquals(3, scenes.step(+1))
        assertNull(scenes.copy(current = 3).step(+1))
        assertEquals(0, scenes.copy(current = 3).step(-1))
        assertNull(scenes.step(-1))
    }

    @Test fun theSceneShownIsTheCurrentOneOrTheNearestWithText() {
        assertEquals(1, list("A", "B", current = 1).shown())
        assertEquals(3, list("A", "", "", "D", current = 1).shown())
        assertEquals(0, list("A", "", current = 1).shown())
        // A current mark out of range falls back to the last scene.
        assertEquals(1, list("A", "B", current = 9).shown())
        assertNull(list("", " ").shown())
    }
}
