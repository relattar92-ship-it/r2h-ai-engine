package io.r2h.engine

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.IBinder
import android.os.RemoteException
import android.provider.OpenableColumns
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import io.r2h.engine.api.IR2hEngineService
import io.r2h.engine.api.IR2hGenerateCallback
import io.r2h.engine.api.model.EngineError
import io.r2h.engine.api.model.GenerateRequest
import io.r2h.engine.api.model.GenerateResponse
import io.r2h.engine.api.model.ModelInfo
import io.r2h.engine.model.ModelRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DecimalFormat
import java.util.UUID

private const val TAG = "MainActivity"
private const val MODELS_DIR = "models"

class MainActivity : AppCompatActivity() {

    private var engineService: IR2hEngineService? = null
    private var isBound = false
    private var selectedModelId: String? = null
    private var isGenerating = false

    private lateinit var statusText: TextView
    private lateinit var resultText: TextView
    private lateinit var promptInput: EditText
    private lateinit var browseButton: Button
    private lateinit var loadButton: Button
    private lateinit var generateButton: Button

    private val modelPicker =
        registerForActivityResult(OpenDocument()) { uri: Uri? ->
            if (uri == null) {
                toast("No file selected")
                return@registerForActivityResult
            }

            lifecycleScope.launch {
                importModelFromUri(uri)
            }
        }

    private val serviceConnection = object : android.content.ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            Log.i(TAG, "Connected to EngineService")
            engineService = IR2hEngineService.Stub.asInterface(binder)
            isBound = true
            refreshEngineUi()
        }

        override fun onServiceDisconnected(name: ComponentName) {
            Log.w(TAG, "EngineService disconnected unexpectedly")
            engineService = null
            isBound = false
            renderDisconnected()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.tv_engine_status)
        resultText = findViewById(R.id.tv_generation_result)
        promptInput = findViewById(R.id.et_prompt)
        browseButton = findViewById(R.id.btn_browse_model)
        loadButton = findViewById(R.id.btn_load_model)
        generateButton = findViewById(R.id.btn_generate)

        renderBooting()

        browseButton.setOnClickListener { openModelPicker() }
        loadButton.setOnClickListener { warmupSelectedModel() }
        generateButton.setOnClickListener { generateNow() }

        startEngineService()
    }

    override fun onStart() {
        super.onStart()
        bindToEngineService()
    }

    override fun onResume() {
        super.onResume()
        refreshEngineUi()
    }

    override fun onStop() {
        if (isBound) {
            try {
                unbindService(serviceConnection)
            } catch (t: Throwable) {
                Log.e(TAG, "unbindService failed", t)
            }
            isBound = false
        }
        engineService = null
        super.onStop()
    }

    private fun startEngineService() {
        val intent = Intent(this, EngineService::class.java)
        try {
            startForegroundService(intent)
            Log.i(TAG, "Requested EngineService start")
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to start EngineService", t)
            statusText.text = buildString {
                appendLine("Engine start failed")
                append(t.javaClass.simpleName)
                t.message?.let {
                    append(": ")
                    append(it)
                }
            }
        }
    }

    private fun stopEngineService() {
        try {
            stopService(Intent(this, EngineService::class.java))
            Log.i(TAG, "Requested EngineService stop")
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to stop EngineService", t)
        }
    }

    private fun restartEngineServiceAndRebind() {
        if (isBound) {
            try {
                unbindService(serviceConnection)
            } catch (t: Throwable) {
                Log.e(TAG, "unbindService during restart failed", t)
            }
            isBound = false
            engineService = null
        }

        stopEngineService()
        startEngineService()

        lifecycleScope.launch {
            delay(500)
            bindToEngineService()
        }
    }

    private fun bindToEngineService() {
        val intent = Intent(this, EngineService::class.java)
        val ok = bindService(intent, serviceConnection, BIND_AUTO_CREATE)
        if (!ok) {
            Log.e(TAG, "bindService failed")
            renderDisconnected()
        }
    }

    private fun openModelPicker() {
        modelPicker.launch(arrayOf("*/*"))
    }

    private suspend fun importModelFromUri(uri: Uri) {
        browseButton.isEnabled = false

        val result = withContext(Dispatchers.IO) {
            try {
                val pickedName = queryDisplayName(uri) ?: "imported_model.gguf"
                val safeName = sanitizeFileName(pickedName)

                if (!safeName.endsWith(".gguf", ignoreCase = true)) {
                    return@withContext ImportResult.Error("Selected file is not a .gguf model")
                }

                val modelsDir = File(filesDir, MODELS_DIR).also { it.mkdirs() }
                val targetFile = File(modelsDir, safeName)
                val totalSize = queryFileSize(uri)

                contentResolver.openInputStream(uri)?.use { input ->
                    targetFile.outputStream().use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var copiedBytes = 0L
                        var lastUiUpdate = 0L

                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break

                            output.write(buffer, 0, read)
                            copiedBytes += read

                            val now = System.currentTimeMillis()
                            if (now - lastUiUpdate > 150) {
                                lastUiUpdate = now
                                val progressText = buildCopyProgressText(
                                    fileName = safeName,
                                    copiedBytes = copiedBytes,
                                    totalBytes = totalSize,
                                )
                                runOnUiThread {
                                    statusText.text = progressText
                                }
                            }
                        }

                        output.flush()
                    }
                } ?: return@withContext ImportResult.Error("Unable to open selected file")

                val repository = ModelRepository(applicationContext)

                val registered = repository.register(
                    fileName = targetFile.name,
                    displayName = targetFile.nameWithoutExtension,
                    quantization = "UNKNOWN",
                ) ?: return@withContext ImportResult.Error("Model copied but register() failed")

                repository.syncWithDisk()
                val localModels = repository.listModels()

                ImportResult.Success(
                    importedFilePath = targetFile.absolutePath,
                    importedFileName = targetFile.name,
                    registeredCount = localModels.size,
                    localModelIds = localModels.map { it.modelId },
                    selectedModelId = registered.modelId,
                )
            } catch (t: Throwable) {
                Log.e(TAG, "Model import failed", t)
                ImportResult.Error(t.message ?: t.javaClass.simpleName)
            }
        }

        browseButton.isEnabled = true

        when (result) {
            is ImportResult.Success -> {
                selectedModelId = result.selectedModelId
                toast("Model imported")
                statusText.text = buildString {
                    appendLine("Import complete")
                    appendLine("File: ${result.importedFileName}")
                    appendLine("Path: ${result.importedFilePath}")
                    appendLine("Registered models: ${result.registeredCount}")
                    appendLine("Local IDs: ${result.localModelIds.joinToString()}")
                    appendLine("Selected Model: ${result.selectedModelId}")
                    appendLine()
                    append("Restarting engine service...")
                }

                restartEngineServiceAndRebind()

                lifecycleScope.launch {
                    delay(1200)
                    refreshEngineUi()
                }
            }

            is ImportResult.Error -> {
                statusText.text = buildString {
                    appendLine("Model import failed")
                    append(result.message)
                }
                toast(result.message)
            }
        }
    }

    private fun warmupSelectedModel() {
        val service = engineService ?: run {
            toast("Engine service not connected")
            return
        }

        val modelId = selectedModelId ?: run {
            toast("No selected model")
            return
        }

        loadButton.isEnabled = false
        statusText.text = buildString {
            appendLine("Loading model...")
            append("Model ID: ")
            append(modelId)
        }

        lifecycleScope.launch {
            try {
                service.warmup(modelId)
                delay(1200)
                refreshEngineUi()
            } catch (e: RemoteException) {
                Log.e(TAG, "warmup failed", e)
                toast("Warmup failed: ${e.message ?: "RemoteException"}")
            } finally {
                loadButton.isEnabled = true
            }
        }
    }

    private fun generateNow() {
        if (isGenerating) return

        val service = engineService ?: run {
            toast("Engine service not connected")
            return
        }

        val modelId = selectedModelId ?: run {
            toast("No selected model")
            return
        }

        val prompt = promptInput.text?.toString()?.trim().orEmpty()
        if (prompt.isBlank()) {
            toast("Enter a prompt")
            return
        }

        isGenerating = true
        generateButton.isEnabled = false
        resultText.text = "Generating..."

        // Use streaming=true so tokens are delivered live via onToken as they are
        // generated. The UI appends each token immediately; onComplete adds the
        // diagnostic footer. Non-streaming (streaming=false) would accumulate
        // everything in the engine and only deliver on onComplete, which means the
        // user sees nothing until generation finishes.
        val request = GenerateRequest(
            requestId = UUID.randomUUID().toString(),
            modelId = modelId,
            prompt = prompt,
            streaming = true,
            sessionConfig = null,
        )

        val callback = object : IR2hGenerateCallback.Stub() {
            override fun onToken(requestId: String, token: String) {
                runOnUiThread {
                    if (resultText.text.toString() == "Generating...") {
                        // Replace the placeholder on the very first token.
                        resultText.text = token
                    } else {
                        resultText.append(token)
                    }
                }
            }

            override fun onComplete(requestId: String, response: GenerateResponse) {
                runOnUiThread {
                    isGenerating = false
                    generateButton.isEnabled = true

                    // Streaming: outputText is empty; the text is already in resultText
                    // from the onToken callbacks. Append a diagnostic footer.
                    val currentText = resultText.text.toString()
                    val bodyText = if (currentText == "Generating..." || currentText.isBlank()) {
                        // No tokens were delivered — fall back to outputText field
                        // (populated when non-streaming was used or for empty responses).
                        response.outputText.ifBlank {
                            "[Engine returned 0 tokens. Check logcat for r2h_native errors.]"
                        }
                    } else {
                        currentText
                    }

                    resultText.text = buildString {
                        append(bodyText)
                        appendLine()
                        appendLine()
                        append("── ")
                        append(response.finishReason.name)
                        append(" | prompt=")
                        append(response.promptTokenCount)
                        append("t | gen=")
                        append(response.generatedTokenCount)
                        append("t")
                    }

                    Log.i(TAG, "onComplete: finish=${response.finishReason} " +
                               "promptTokens=${response.promptTokenCount} " +
                               "genTokens=${response.generatedTokenCount}")
                    refreshEngineUi()
                }
            }

            override fun onError(requestId: String, error: EngineError) {
                runOnUiThread {
                    isGenerating = false
                    generateButton.isEnabled = true
                    resultText.text = buildString {
                        appendLine("Generation failed")
                        appendLine("Error: ${error.code.name}")
                        append("Detail: ${error.message}")
                    }
                    Log.e(TAG, "onError: code=${error.code} msg=${error.message}")
                    refreshEngineUi()
                }
            }
        }

        try {
            service.generate(request, callback)
        } catch (e: RemoteException) {
            isGenerating = false
            generateButton.isEnabled = true
            resultText.text = "Generate call failed: ${e.message ?: "RemoteException"}"
            Log.e(TAG, "generate failed", e)
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        val projection = arrayOf(OpenableColumns.DISPLAY_NAME)
        contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIndex != -1 && cursor.moveToFirst()) {
                return cursor.getString(nameIndex)
            }
        }
        return null
    }

    private fun queryFileSize(uri: Uri): Long? {
        val projection = arrayOf(OpenableColumns.SIZE)
        contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (sizeIndex != -1 && cursor.moveToFirst() && !cursor.isNull(sizeIndex)) {
                return cursor.getLong(sizeIndex)
            }
        }
        return null
    }

    private fun sanitizeFileName(name: String): String {
        return name.replace(Regex("""[^\w.\-]"""), "_")
    }

    private fun refreshEngineUi() {
        val service = engineService
        if (service == null) {
            renderDisconnected()
            return
        }

        lifecycleScope.launch {
            try {
                val repository = ModelRepository(applicationContext)

                val apiVersion = service.apiVersion
                val status = service.engineStatus
                val serviceModels = service.listInstalledModels()
                val localModels = withContext(Dispatchers.IO) { repository.listModels() }

                if (selectedModelId == null) {
                    selectedModelId = status.loadedModelId ?: localModels.firstOrNull()?.modelId
                }

                val filesDirPath = filesDir.absolutePath
                val modelsDirPath = File(filesDir, MODELS_DIR).absolutePath

                statusText.text = buildStatusText(
                    apiVersion = apiVersion,
                    stateName = status.state.name,
                    loadedModelId = status.loadedModelId,
                    selectedModelId = selectedModelId,
                    serviceModels = serviceModels,
                    localModels = localModels,
                    filesDirPath = filesDirPath,
                    modelsDirPath = modelsDirPath,
                )
            } catch (e: RemoteException) {
                Log.e(TAG, "RemoteException reading engine data", e)
                statusText.text = buildString {
                    appendLine(getString(R.string.status_error))
                    append("RemoteException: ")
                    append(e.message ?: "unknown")
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Unexpected error refreshing engine UI", t)
                statusText.text = buildString {
                    appendLine(getString(R.string.status_error))
                    append(t.javaClass.simpleName)
                    t.message?.let {
                        append(": ")
                        append(it)
                    }
                }
            }
        }
    }

    private fun buildCopyProgressText(
        fileName: String,
        copiedBytes: Long,
        totalBytes: Long?,
    ): String {
        val copied = formatSize(copiedBytes)
        val total = totalBytes?.let { formatSize(it) } ?: "unknown"
        val percent = if (totalBytes != null && totalBytes > 0L) {
            DecimalFormat("0.0").format((copiedBytes.toDouble() / totalBytes.toDouble()) * 100.0) + "%"
        } else {
            "--"
        }

        return buildString {
            appendLine("Importing model...")
            appendLine("File: $fileName")
            appendLine("Progress: $percent")
            appendLine("Copied: $copied / $total")
            appendLine()
            appendLine("Destination:")
            append(File(filesDir, MODELS_DIR).absolutePath)
        }
    }

    private fun buildStatusText(
        apiVersion: Int,
        stateName: String,
        loadedModelId: String?,
        selectedModelId: String?,
        serviceModels: List<ModelInfo>,
        localModels: List<ModelInfo>,
        filesDirPath: String,
        modelsDirPath: String,
    ): String {
        return buildString {
            appendLine("R2H AI Engine")
            appendLine()
            appendLine("Connection: CONNECTED")
            appendLine("API Version: $apiVersion")
            appendLine("Engine State: $stateName")
            appendLine("Loaded Model: ${loadedModelId ?: getString(R.string.status_no_model)}")
            appendLine("Selected Model: ${selectedModelId ?: getString(R.string.status_no_model)}")
            appendLine("Service Models: ${serviceModels.size}")
            appendLine("Local Repository Models: ${localModels.size}")
            appendLine()
            appendLine("filesDir:")
            appendLine(filesDirPath)
            appendLine()
            appendLine("modelsDir:")
            appendLine(modelsDirPath)

            appendLine()
            appendLine("Local Repository:")
            if (localModels.isEmpty()) {
                appendLine("No models registered")
            } else {
                localModels.forEachIndexed { index, model ->
                    append(index + 1)
                    append(". ")
                    append(model.displayName)
                    append(" [")
                    append(model.modelId)
                    append("]")
                    append(" | loaded=")
                    append(model.isLoaded)
                    append(" | quant=")
                    append(model.quantization)
                    append(" | size=")
                    append(formatSize(model.sizeBytes))
                    appendLine()
                }
            }

            appendLine()
            appendLine("Service View:")
            if (serviceModels.isEmpty()) {
                appendLine("No models exposed by service")
            } else {
                serviceModels.forEachIndexed { index, model ->
                    append(index + 1)
                    append(". ")
                    append(model.displayName)
                    append(" [")
                    append(model.modelId)
                    append("]")
                    append(" | loaded=")
                    append(model.isLoaded)
                    append(" | quant=")
                    append(model.quantization)
                    append(" | size=")
                    append(formatSize(model.sizeBytes))
                    appendLine()
                }
            }
        }.trimEnd()
    }

    private fun renderBooting() {
        statusText.text = "Starting engine service..."
    }

    private fun renderDisconnected() {
        statusText.text = getString(R.string.status_disconnected)
    }

    private fun formatSize(sizeBytes: Long): String {
        val kb = 1024L
        val mb = kb * 1024L
        val gb = mb * 1024L

        return when {
            sizeBytes >= gb -> String.format("%.2f GB", sizeBytes.toDouble() / gb.toDouble())
            sizeBytes >= mb -> String.format("%.2f MB", sizeBytes.toDouble() / mb.toDouble())
            sizeBytes >= kb -> String.format("%.2f KB", sizeBytes.toDouble() / kb.toDouble())
            else -> "$sizeBytes B"
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}

private sealed class ImportResult {
    data class Success(
        val importedFilePath: String,
        val importedFileName: String,
        val registeredCount: Int,
        val localModelIds: List<String>,
        val selectedModelId: String,
    ) : ImportResult()

    data class Error(
        val message: String,
    ) : ImportResult()
}