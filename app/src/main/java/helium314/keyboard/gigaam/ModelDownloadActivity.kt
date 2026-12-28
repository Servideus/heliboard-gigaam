// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.gigaam

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.text.format.Formatter
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import com.servideus.gigaamime.data.CorruptModelFileException
import com.servideus.gigaamime.data.DownloadState
import com.servideus.gigaamime.data.GigaamModel
import com.servideus.gigaamime.data.ModelRepository
import com.servideus.gigaamime.data.NotEnoughSpaceException
import helium314.keyboard.latin.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Downloads or deletes the GigaAM model. Opens from the mic key when the model is missing, and from
 * the settings. The download runs in the system DownloadManager, so it goes on after this screen
 * closes; reopening shows progress.
 */
class ModelDownloadActivity : Activity() {
    private val model = GigaamModel.INT8
    private val scope = MainScope()
    private lateinit var repository: ModelRepository
    private lateinit var status: TextView
    private lateinit var progress: ProgressBar
    private lateinit var button: Button
    private lateinit var secondButton: Button
    private var pollJob: Job? = null
    private var busy = false
    private var message: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setTitle(R.string.gigaam_download_title)
        repository = ModelRepository(this)
        val pad = (16 * resources.displayMetrics.density).toInt()
        status = TextView(this).apply { textSize = 16f }
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 1000 }
        button = Button(this)
        secondButton = Button(this)
        // Scrolls, so the buttons stay reachable with a large system font.
        setContentView(ScrollView(this).apply { addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(pad, pad, pad, pad)
            addView(status)
            addView(progress, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = pad })
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                addView(button)
                addView(secondButton, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginStart = pad / 2 })
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = pad })
        }) })
    }

    override fun onResume() {
        super.onResume()
        pollJob = scope.launch {
            while (isActive) {
                render()
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    override fun onPause() {
        pollJob?.cancel()
        super.onPause()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun render() {
        if (busy) return
        val size = Formatter.formatShortFileSize(this, model.totalBytes)
        val download: Pair<Int, () -> Unit> = R.string.gigaam_download to { start() }
        if (repository.isModelDownloaded(model)) {
            show(getString(R.string.gigaam_model_ready), null, R.string.gigaam_done to { finish() },
                R.string.gigaam_delete to { confirmDelete(size) })
            return
        }
        when (val state = repository.downloadState(model)) {
            DownloadState.None -> show(message ?: getString(R.string.gigaam_model_needed, size), null, download)
            is DownloadState.Running -> {
                val cancel: Pair<Int, () -> Unit> = R.string.gigaam_cancel to {
                    repository.cancelDownload()
                    message = null
                    render()
                }
                val permille = (1000 * state.downloadedBytes / state.totalBytes).toInt()
                if (state.waitingForNetwork) {
                    show(getString(R.string.gigaam_download_waiting), permille, cancel)
                } else {
                    val text = getString(
                        R.string.gigaam_download_progress,
                        (100 * state.downloadedBytes / state.totalBytes).toInt(),
                        Formatter.formatShortFileSize(this, state.downloadedBytes), size,
                    )
                    show(text, permille, cancel)
                }
            }
            is DownloadState.Failed -> show(getString(R.string.gigaam_download_failed, state.reason), null, download)
            DownloadState.Complete -> finalizeDownload()
        }
    }

    /** Shows [text], the progress bar when [permille] is set, and one or two buttons (label to action). */
    private fun show(text: String, permille: Int?, first: Pair<Int, () -> Unit>, second: Pair<Int, () -> Unit>? = null) {
        status.text = text
        progress.visibility = if (permille == null) android.view.View.GONE else android.view.View.VISIBLE
        if (permille != null) progress.progress = permille
        for ((view, action) in listOf(button to first, secondButton to second)) {
            view.visibility = if (action == null) android.view.View.GONE else android.view.View.VISIBLE
            if (action == null) continue
            view.setText(action.first)
            view.isEnabled = true
            view.setOnClickListener { action.second() }
        }
    }

    private fun start() = runBusy(getString(R.string.gigaam_download_starting)) {
        message = null
        runCatching { repository.startDownload(model) }.onFailure { error ->
            message = if (error is NotEnoughSpaceException) {
                getString(R.string.gigaam_no_space, Formatter.formatShortFileSize(this, error.requiredBytes))
            } else {
                getString(R.string.gigaam_download_error, error.message ?: error.javaClass.simpleName)
            }
        }
    }

    private fun confirmDelete(size: String) {
        AlertDialog.Builder(this)
            .setMessage(getString(R.string.gigaam_delete_confirm, size))
            .setPositiveButton(R.string.gigaam_delete) { _, _ ->
                runBusy(getString(R.string.gigaam_deleting)) { repository.deleteModel(model) }
            }
            .setNegativeButton(R.string.gigaam_cancel, null)
            .show()
    }

    private fun finalizeDownload() = runBusy(getString(R.string.gigaam_download_checking)) {
        runCatching {
            repository.finalizeDownload(model)
            // An update from GigaAM v3 leaves its 226 MB behind; free them once the new model is in.
            if (repository.isModelDownloaded(model)) repository.deleteRetiredModels()
        }.onFailure { error ->
            message = if (error is CorruptModelFileException) getString(R.string.gigaam_file_corrupt)
            else getString(R.string.gigaam_download_error, error.message ?: error.javaClass.simpleName)
        }
    }

    /** Shows [text], disables the button while [block] runs, then redraws. */
    private fun runBusy(text: String, block: suspend () -> Unit) {
        busy = true
        status.text = text
        button.isEnabled = false
        secondButton.isEnabled = false
        scope.launch {
            try { block() } finally { busy = false; render() }
        }
    }

    private companion object {
        const val POLL_INTERVAL_MS = 1000L
    }
}
