package app.takes.core

import app.takes.core.RemoteRecorder.Phase
import org.junit.Assert.*
import org.junit.Test

class RemoteRecorderTest {
    private val session = RemoteRecorder()
    private fun state(phase: Phase) = RemoteRecorder.State(phase, 1, "front", "Intro")
    private fun command(revision: String, action: String, more: String = "") =
        """{"revision":"$revision","action":"$action"$more}""".toByteArray()

    @Test fun onlyExplicitTransitionsArePossible() {
        val valid = mapOf(
            Phase.Closed to listOf("open"),
            Phase.Opening to listOf("close"),
            Phase.Idle to listOf("close", "start"),
            Phase.Recording to listOf("pause", "stop"),
            Phase.Saving to emptyList(),
            Phase.Paused to listOf("resume", "stop"),
        )
        for ((phase, actions) in valid) {
            val state = state(phase)
            for (action in valid.values.flatten().distinct()) {
                val body = command(session.revision(state), action)
                if (action in actions) assertEquals(action, session.accept(state, body).action)
                else assertEquals(409, assertThrows(RemoteEditException::class.java) { session.accept(state, body) }.status)
            }
        }
    }

    @Test fun lostReplyAndManualTransitionsInvalidateOldStarts() {
        val idle = state(Phase.Idle)
        val start = command(session.revision(idle), "start")
        session.accept(idle, start)
        assertThrows(RemoteEditException::class.java) { session.accept(idle, start) }
        for (next in listOf(idle.copy(generation = 4), idle.copy(camera = "back"), idle.copy(scene = "Outro"))) {
            val stale = command(session.revision(idle), "start")
            assertEquals(409, assertThrows(RemoteEditException::class.java) { session.accept(next, stale) }.status)
        }
    }

    @Test fun strictCommandsAndCameraParameters() {
        val state = state(Phase.Idle)
        val token = session.revision(state)
        for (bad in listOf(
            command(token, "zoom"), command(token, "zoom", ""","zoom":-1"""),
            command(token, "lens", ""","camera":"" """), command(token, "start", ""","locked":false"""),
            command(token, "focus", ""","locked":false,"position":0.2"""),
            command(token, "focus", ""","locked":true,"position":2"""),
            command(token, "start", ""","skipApproval":true"""), byteArrayOf(-1),
        )) assertThrows(RemoteEditException::class.java) { session.accept(state, bad) }
        assertEquals(0.5, session.accept(state, command(token, "focus", ""","locked":true,"position":0.5""")).position)
    }
}
