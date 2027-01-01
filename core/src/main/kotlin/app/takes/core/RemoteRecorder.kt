package app.takes.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One opt-in recorder session. Called on the main thread, including local UI changes. */
class RemoteRecorder {
    enum class Phase { Closed, Opening, Idle, Recording, Saving, Paused }
    data class State(val phase: Phase, val generation: Long, val camera: String?, val scene: String?)

    @Serializable
    data class Command(
        val revision: String,
        val action: String,
        val camera: String? = null,
        val zoom: Double? = null,
        val locked: Boolean? = null,
        val position: Double? = null,
    )

    private var observed: State? = null
    private var token = ""

    fun revision(state: State): String {
        if (state != observed) {
            observed = state
            token = newID()
        }
        return token
    }

    /** Consume the revision before dispatch. A lost reply must never cause a second start. */
    fun accept(state: State, body: ByteArray): Command {
        val cmd = try {
            Json.decodeFromString<Command>(body.decodeToString(throwOnInvalidSequence = true))
        } catch (_: IllegalArgumentException) {
            throw RemoteEditException("Invalid recorder command.", 400)
        } catch (_: java.nio.charset.CharacterCodingException) {
            throw RemoteEditException("Invalid UTF-8.", 400)
        }
        if (cmd.revision != revision(state)) throw RemoteEditException("Recorder changed. Read /recorder again.", 409)
        val valid = when (cmd.action) {
            "open" -> state.phase == Phase.Closed
            "close" -> state.phase == Phase.Idle || state.phase == Phase.Opening
            "start" -> state.phase == Phase.Idle
            "pause" -> state.phase == Phase.Recording
            "resume" -> state.phase == Phase.Paused
            "stop" -> state.phase == Phase.Recording || state.phase == Phase.Paused
            "lens", "zoom", "focus" -> state.phase in setOf(Phase.Idle, Phase.Recording, Phase.Paused)
            else -> throw RemoteEditException("Unknown recorder action.")
        }
        if (!valid) throw RemoteEditException("Cannot ${cmd.action} while ${state.phase}. Read /recorder again.", 409)
        if ((cmd.camera != null) != (cmd.action == "lens") || cmd.camera?.isBlank() == true ||
            (cmd.zoom != null) != (cmd.action == "zoom") || (cmd.zoom != null && cmd.zoom <= 0) ||
            (cmd.locked != null) != (cmd.action == "focus") ||
            (cmd.position != null && (cmd.locked != true || cmd.position !in 0.0..1.0))
        ) throw RemoteEditException("Invalid parameters for ${cmd.action}.")
        observed = null
        return cmd
    }
}
