package app.takes

import android.Manifest
import android.content.pm.PackageManager
import androidx.lifecycle.Lifecycle
import app.takes.core.Project
import app.takes.core.RemoteEditException
import app.takes.core.RemoteRecorder
import app.takes.core.RemoteRecorder.Phase
import org.json.JSONArray
import org.json.JSONObject

/** Created only after explicit approval. The foreground recorder owns the camera and microphone. */
internal class RemoteCamera(
    private val activity: MainActivity,
    private val capture: CaptureController,
    private val inRecorder: () -> Boolean,
    private val showRecorder: (Boolean) -> Unit,
) {
    val showing get() = inRecorder()
    private val session = RemoteRecorder()
    private val previousTake = capture.takeSourceIDs

    private fun state(shareScenes: Boolean): RemoteRecorder.State {
        val phase = when {
            !inRecorder() -> Phase.Closed
            capture.phase == CaptureController.Phase.Saving -> Phase.Saving
            capture.phase == CaptureController.Phase.Recording -> Phase.Recording
            capture.phase == CaptureController.Phase.Paused -> Phase.Paused
            !capture.ready -> Phase.Opening
            else -> Phase.Idle
        }
        val scene = if (shareScenes) teleprompterSceneForTake(activity) else null
        return RemoteRecorder.State(phase, capture.recorderGeneration, capture.cameraID.takeIf { inRecorder() }, scene)
    }

    fun handle(project: Project, shareScenes: Boolean, body: ByteArray?, canLeaveEditor: Boolean): RemoteReply {
        if (!activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            throw RemoteEditException("Bring Takes to the foreground.", 409)
        }
        if (body != null) {
            val command = session.accept(state(shareScenes), body)
            if (command.action in listOf("open", "start", "resume") && !activity.hasWindowFocus()) {
                throw RemoteEditException("Dismiss the dialog or return to Takes before recording.", 409)
            }
            if (command.action == "open" && !canLeaveEditor) {
                throw RemoteEditException("Finish the current editor operation first.", 409)
            }
            apply(command)
        }
        return RemoteReply.json(element = status(project, state(shareScenes)))
    }

    private fun apply(cmd: RemoteRecorder.Command) {
        if (cmd.action in listOf("lens", "zoom", "focus") && (!capture.ready || capture.dualActive)) {
            throw RemoteEditException("A single active camera is required.", 409)
        }
        when (cmd.action) {
            "open" -> {
                if (activity.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                    throw RemoteEditException("Grant camera permission on the phone first.", 409)
                }
                showRecorder(true)
            }
            "close" -> showRecorder(false)
            "start", "resume" -> {
                if (!capture.ready) throw RemoteEditException("Wait for the camera to be ready.", 409)
                capture.record()
                if (capture.phase != CaptureController.Phase.Recording) {
                    throw RemoteEditException("Recording did not start. Check the phone.", 409)
                }
            }
            "pause" -> capture.pause()
            "stop" -> capture.finishTake()
            "lens" -> {
                val lens = capture.cameras.firstOrNull { it.id == cmd.camera }
                    ?: throw RemoteEditException("Unknown camera ID.")
                capture.switchCamera(lens.id)
            }
            "zoom" -> {
                val ratio = requireNotNull(cmd.zoom)
                if (!capture.canPinch || ratio !in capture.zoomRange) throw RemoteEditException("Unsupported zoom.")
                capture.zoomTo(ratio, seconds = 0.0)
            }
            "focus" -> {
                val focus = capture.focus
                if (!focus.lockSupported || (cmd.position != null && !focus.adjustable)) {
                    throw RemoteEditException("Unsupported focus setting.")
                }
                focus.setLocked(requireNotNull(cmd.locked), cmd.position, persist = false)
            }
        }
    }

    private fun status(project: Project, state: RemoteRecorder.State): JSONObject {
        val active = inRecorder() && capture.ready
        val single = active && !capture.dualActive
        val latest = capture.takeSourceIDs.takeUnless { it == previousTake }.orEmpty()
        val byId = project.sources.associateBy { it.id }
        val saved = latest.mapNotNull(byId::get)
        val duration = saved.sumOf { it.duration }
        val elapsed = when (state.phase) {
            Phase.Recording -> duration + capture.segmentSeconds()
            Phase.Saving -> duration + capture.savingSeconds
            Phase.Paused -> duration
            else -> 0.0
        }
        return JSONObject().apply {
            put("revision", session.revision(state))
            put("state", state.phase.name.lowercase())
            put("ready", active)
            put("scene", state.scene)
            put("elapsed", elapsed)
            if (active) {
                put("camera", capture.cameraID)
                put("microphone", capture.microphone)
                put("audioEnabled", activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
            }
            if (single) {
                put("cameras", JSONArray().apply {
                    capture.cameras.forEach { put(JSONObject().put("id", it.id).put("label", it.label).put("front", it.front)) }
                })
                put("zoom", capture.zoom)
                if (capture.canPinch) put("zoomRange", JSONArray(listOf(capture.zoomRange.start, capture.zoomRange.endInclusive)))
                put("focusLockSupported", capture.focus.lockSupported)
                put("manualFocusSupported", capture.focus.adjustable)
                put("locked", capture.focus.locked)
                if (capture.focus.adjustable) put("position", capture.focus.lens)
            }
            if (latest.isNotEmpty()) put("take", JSONObject().apply {
                put("name", saved.firstOrNull()?.originalName ?: JSONObject.NULL)
                put("sourceIDs", JSONArray(saved.map { it.id }))
                put("duration", duration)
                put("complete", saved.size == latest.size && capture.phase == CaptureController.Phase.Idle)
            })
        }
    }
}
