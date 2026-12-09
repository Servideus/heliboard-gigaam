// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.gigaam

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import android.util.Log
import com.servideus.gigaamime.audio.AudioCapture
import com.servideus.gigaamime.nativebridge.GigaamNativeBridge
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Dictation with the on-device GigaAM model, taken from the GigaAM keyboard (gigaam-android-ime).
 * The mic key toggles it: the first press records, the second stops and transcribes. Pieces that
 * end in a pause are transcribed while recording, so after stop only the rest is left.
 */
class GigaamDictation(private val context: Context, private val listener: Listener) {
    interface Listener {
        fun onDictationState(state: State)
        fun onDictationText(text: String)
        /** Something blocks dictation; [problem] says what. */
        fun onDictationProblem(problem: Problem, detail: String? = null)
    }

    enum class State { IDLE, RECORDING, TRANSCRIBING }
    /** END_FAILED: the text recognized before the end was typed, the end of the recording was not. */
    enum class Problem { NO_PERMISSION, NO_MODEL, NATIVE_UNAVAILABLE, CAPTURE_FAILED, TRANSCRIBE_FAILED, END_FAILED, EMPTY_AUDIO }

    /** Recognized text; [error] is set when (the end of) the recording could not be transcribed. */
    internal data class Transcript(val text: String, val error: String? = null)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val nativeCallMutex = Mutex()
    // Not in filesDir: Android backup would try to save the 227 MB model. Lazy: the keyboard may
    // start before the first unlock, when this credential-protected folder is not readable yet.
    private val modelsRootDir by lazy { File(context.noBackupFilesDir, "models") }

    private var audioCapture: AudioCapture? = null
    private var livePieces: LivePieces? = null
    private var unloadJob: Job? = null
    var state = State.IDLE
        private set(value) {
            field = value
            listener.onDictationState(value)
        }

    fun toggle() {
        when (state) {
            State.IDLE -> start()
            State.RECORDING -> stopAndTranscribe()
            State.TRANSCRIBING -> Unit
        }
    }

    /** The keyboard hides: the microphone goes off, what was said is still transcribed. */
    fun stopIfRecording() {
        if (state == State.RECORDING) stopAndTranscribe()
    }

    /** Loads the model ahead of the first piece; cheap when it is already loaded. */
    private fun warmup() {
        if (!GigaamNativeBridge.isAvailable() || !isModelPresent()) return
        scope.launch {
            val result = runCatching { runNativeCall { GigaamNativeBridge.warmup(modelsRootDir.path, MODEL_ID) } }
            if (result.getOrNull()?.startsWith("ok") != true) Log.w(TAG, "warmup: $result")
        }
    }

    fun release() {
        livePieces?.job?.cancel()
        audioCapture?.stop()
        audioCapture = null
        scope.cancel()
        // The mic key's look outlives this keyboard instance: a cancelled transcription must not leave it faded.
        state = State.IDLE
        if (GigaamNativeBridge.isAvailable()) {
            Thread { runCatching { GigaamNativeBridge.unload() } }.apply { isDaemon = true; start() }
        }
    }

    private fun start() {
        when {
            context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED ->
                return listener.onDictationProblem(Problem.NO_PERMISSION)
            !GigaamNativeBridge.isAvailable() ->
                return listener.onDictationProblem(Problem.NATIVE_UNAVAILABLE, GigaamNativeBridge.loadErrorSummary())
            !isModelPresent() -> return listener.onDictationProblem(Problem.NO_MODEL, File(modelsRootDir, MODEL_ID).path)
        }
        val capture = AudioCapture()
        runCatching { capture.start() }.onFailure {
            return listener.onDictationProblem(Problem.CAPTURE_FAILED, it.message)
        }
        audioCapture = capture
        unloadJob?.cancel()
        warmup() // loads the model while the user speaks; queued before the first piece
        livePieces = LivePieces().also { pieces ->
            pieces.job = scope.launch { transcribeWhileRecording(capture, pieces) }
        }
        state = State.RECORDING
    }

    private fun stopAndTranscribe() {
        val capture = audioCapture ?: return
        val pieces = livePieces
        audioCapture = null
        livePieces = null
        state = State.TRANSCRIBING
        val stopAt = SystemClock.elapsedRealtime()
        scope.launch {
            val (text, error) = try {
                transcribe(capture, pieces)
            } catch (e: CancellationException) {
                throw e // the keyboard is closing: release() has reset the state, no message
            } catch (e: Throwable) {
                Transcript("", e.message ?: e.javaClass.simpleName)
            }
            state = State.IDLE
            if (text.isNotBlank()) listener.onDictationText(text)
            when {
                error != null -> listener.onDictationProblem(
                    if (text.isBlank()) Problem.TRANSCRIBE_FAILED else Problem.END_FAILED, error,
                )
                text.isBlank() -> listener.onDictationProblem(Problem.EMPTY_AUDIO)
            }
            Log.i(TAG, "TranscribeTiming: postStopMs=${SystemClock.elapsedRealtime() - stopAt}")
            scheduleUnload()
        }
    }

    /**
     * The loaded model takes about 0.5 GB in the keyboard process. It is freed after a pause in
     * dictation; the next recording loads it again while the user speaks.
     */
    private fun scheduleUnload() {
        unloadJob?.cancel()
        unloadJob = scope.launch {
            delay(UNLOAD_AFTER_IDLE_MS)
            runCatching { runNativeCall { GigaamNativeBridge.unload() } }
            Log.i(TAG, "Model unloaded after ${UNLOAD_AFTER_IDLE_MS / 1000} s without dictation")
        }
    }

    private fun isModelPresent() = MODEL_FILES.all { File(modelsRootDir, "$MODEL_ID/$it").isFile }

    /**
     * While [capture] is the active recording, transcribes each piece as soon as its end is
     * settled. Stops at the first failure; the audio after the last recognized piece is then
     * transcribed after stop.
     */
    private suspend fun transcribeWhileRecording(capture: AudioCapture, pieces: LivePieces) {
        while (audioCapture === capture) {
            delay(LIVE_CHECK_INTERVAL_MS)
            // Stop cancels this loop to skip the wait above; a piece already running still finishes
            // and is recorded below, so its audio is not transcribed twice.
            val result = runCatching {
                withContext(NonCancellable) {
                    runNativeCall {
                        val pending = capture.copySamples(pieces.samples)
                        val end = GigaamNativeBridge.findSettledPiece(pending, capture.sampleRate)
                        if (end == 0) null else end to transcribeNative(pending.copyOf(end), capture.sampleRate)
                    }
                }
            }
            val (end, text) = result.getOrElse { return } ?: continue
            if (text.startsWith(GigaamNativeBridge.TRANSCRIBE_ERROR_PREFIX)) return
            if (text.isNotBlank()) pieces.texts += text
            pieces.samples += end
        }
    }

    /** Pieces recognized while recording stay; only the audio after them is transcribed now. */
    private suspend fun transcribe(capture: AudioCapture, pieces: LivePieces?): Transcript {
        val pcm16 = withContext(Dispatchers.IO) { capture.stop() }
        pieces?.job?.cancelAndJoin()
        if (pcm16.isEmpty()) return Transcript("")
        val rest = pcm16.copyOfRange(pieces?.samples ?: 0, pcm16.size)
        val restText = if (rest.isEmpty()) "" else runNativeCall { transcribeNative(rest, capture.sampleRate) }
        return combine(pieces?.texts.orEmpty(), restText)
    }

    /** Blocking; call only inside [runNativeCall]. */
    private fun transcribeNative(pcm16: ShortArray, sampleRate: Int): String =
        GigaamNativeBridge.transcribe(modelsRootDir.path, MODEL_ID, pcm16, sampleRate)

    /** Runs a blocking native call off the main thread, one at a time. */
    private suspend fun <T> runNativeCall(block: () -> T): T = withContext(Dispatchers.Default) {
        nativeCallMutex.withLock { block() }
    }

    private class LivePieces {
        val texts = mutableListOf<String>()
        var samples = 0
        var job: Job? = null
    }

    companion object {
        /** Texts of the pieces recognized while recording, then the rest; a failed rest keeps the pieces. */
        internal fun combine(doneTexts: List<String>, restText: String): Transcript =
            if (restText.startsWith(GigaamNativeBridge.TRANSCRIBE_ERROR_PREFIX)) {
                Transcript(joinPieces(doneTexts), restText.removePrefix(GigaamNativeBridge.TRANSCRIBE_ERROR_PREFIX).trim())
            } else {
                Transcript(joinPieces(doneTexts + restText))
            }

        /**
         * Joins texts of consecutive pieces by the rule of `join_pieces` in gigaam.rs: after a piece
         * that ends without . ! ? or …, the next piece's capital (not an acronym's) becomes lowercase.
         */
        private fun joinPieces(texts: List<String>): String =
            texts.map { it.trim() }.filter { it.isNotEmpty() }.fold("") { joined, piece ->
                val continuesSentence = joined.isNotEmpty() && joined.last() !in ".!?…"
                when {
                    joined.isEmpty() -> piece
                    continuesSentence && piece[0].isUpperCase() && piece.getOrNull(1)?.isUpperCase() != true ->
                        "$joined ${piece[0].lowercaseChar()}${piece.substring(1)}"
                    else -> "$joined $piece"
                }
            }

        private const val TAG = "GigaamDictation"
        private const val LIVE_CHECK_INTERVAL_MS = 1_000L
        private const val UNLOAD_AFTER_IDLE_MS = 60_000L
        /** Folder name under files/models; the native core resolves the same path from it. */
        const val MODEL_ID = "gigaam-v3-e2e-rnnt-int8"
        private val MODEL_FILES = listOf(
            "v3_e2e_rnnt_encoder.int8.onnx",
            "v3_e2e_rnnt_decoder.int8.onnx",
            "v3_e2e_rnnt_joint.int8.onnx",
            "v3_e2e_rnnt_vocab.txt",
            "v3_e2e_rnnt.yaml",
        )
    }
}
