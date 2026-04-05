package io.r2h.engine.telemetry

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG            = "EngineLogger"
private const val LOG_FILE_NAME  = "engine_telemetry.jsonl"
private const val MAX_FILE_BYTES = 5 * 1024 * 1024L // 5 MB rolling cap

/**
 * Fire-and-forget telemetry sink. Appends [TelemetryEvent] objects as newline-delimited
 * JSON (JSONL) to a private file in the app's internal storage.
 *
 * Design constraints:
 *  - No data ever leaves the device. This class must never open a network connection.
 *  - Writes are dispatched on [Dispatchers.IO] so callers are never blocked.
 *  - The log file is rotated (truncated) when it exceeds [MAX_FILE_BYTES].
 *    A production implementation should use a ring-buffer strategy; truncation
 *    is a safe stub that prevents unbounded disk growth.
 *  - No prompt or response content is ever written. See [TelemetryEvent] KDoc.
 *
 * @param context Application context used to resolve [Context.getFilesDir].
 * @param scope   Coroutine scope for IO dispatch. Typically the service's lifecycleScope.
 */
class EngineLogger(
    context: Context,
    private val scope: CoroutineScope,
) {
    private val logFile = File(context.filesDir, LOG_FILE_NAME)
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)

    /** Enqueues [event] for asynchronous write. Returns immediately. */
    fun log(event: TelemetryEvent) {
        scope.launch(Dispatchers.IO) { writeEvent(event) }
    }

    private fun writeEvent(event: TelemetryEvent) {
        try {
            rotateIfNeeded()
            val line = serialise(event)
            logFile.appendText(line + "\n", Charsets.UTF_8)
        } catch (e: Exception) {
            // Telemetry failures must never propagate to callers.
            Log.e(TAG, "Failed to write telemetry event: ${event::class.simpleName}", e)
        }
    }

    private fun rotateIfNeeded() {
        if (logFile.exists() && logFile.length() > MAX_FILE_BYTES) {
            // TODO(#telemetry-001): Replace truncation with a proper ring-buffer rotation.
            logFile.delete()
            Log.i(TAG, "Telemetry log rotated (exceeded $MAX_FILE_BYTES bytes)")
        }
    }

    private fun serialise(event: TelemetryEvent): String {
        val obj = JSONObject()
        obj.put("ts", dateFormat.format(Date()))
        obj.put("type", event::class.simpleName)
        when (event) {
            is TelemetryEvent.ModelLoaded -> {
                obj.put("modelId", event.modelId)
                obj.put("durationMs", event.durationMs)
            }
            is TelemetryEvent.ModelLoadFailed -> {
                obj.put("modelId", event.modelId)
                obj.put("reason", event.reason)
            }
            is TelemetryEvent.InferenceCompleted -> {
                obj.put("modelId", event.modelId)
                obj.put("callerUid", event.callerUid)
                obj.put("promptTokens", event.promptTokenCount)
                obj.put("genTokens", event.generatedTokenCount)
                obj.put("firstTokenMs", event.firstTokenMs)
                obj.put("totalMs", event.totalMs)
                obj.put("finishReason", event.finishReason)
            }
            is TelemetryEvent.SecurityRejection -> {
                obj.put("callerUid", event.callerUid)
                obj.put("reason", event.reason)
            }
            is TelemetryEvent.QueueFull -> {
                obj.put("callerUid", event.callerUid)
            }
        }
        return obj.toString()
    }
}
