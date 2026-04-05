package io.r2h.engine.model

import android.content.Context
import android.util.Log
import io.r2h.engine.api.model.ModelInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG        = "ModelRepository"
private const val MODELS_DIR = "models"

/**
 * Central access point for all model file operations.
 *
 * Responsibilities:
 *  - Scanning the models directory for `.gguf` files and syncing the manifest.
 *  - Converting internal [LocalModelRecord] objects to the public [ModelInfo] DTO.
 *  - Validating model files via SHA-256 before they are passed to engine-native.
 *  - Registering and removing model records.
 *
 * This class is the **only** place that constructs absolute model file paths.
 * engine-core receives paths from here; it must never build them independently.
 *
 * All suspend functions run on [Dispatchers.IO] internally and are safe to call
 * from any coroutine context.
 */
class ModelRepository(context: Context) {

    private val modelsDir = File(context.filesDir, MODELS_DIR).also { it.mkdirs() }
    private val manifest  = ModelManifest(context)
    private val validator = ModelValidator()

    // ─── Read ─────────────────────────────────────────────────────────────────

    /**
     * Returns all registered models as public [ModelInfo] DTOs.
     * [ModelInfo.isLoaded] is always false here; the caller (engine-core) is
     * responsible for annotating which model is currently in the native context.
     */
    suspend fun listModels(): List<ModelInfo> = withContext(Dispatchers.IO) {
        manifest.readAll().map { it.toModelInfo(isLoaded = false) }
    }

    /**
     * Resolves a [modelId] to its absolute file path after validating integrity.
     *
     * @return the validated path, or null if the model is not found or fails validation.
     */
    suspend fun resolveValidatedPath(modelId: String): String? = withContext(Dispatchers.IO) {
        val record = manifest.readAll().firstOrNull { it.modelId == modelId }
        if (record == null) {
            Log.w(TAG, "resolveValidatedPath: modelId=$modelId not found in manifest")
            return@withContext null
        }
        when (val result = validator.validate(record)) {
            is ModelValidationResult.Valid -> record.absolutePath
            is ModelValidationResult.FileMissing -> {
                Log.e(TAG, "Model file missing for $modelId: ${result.path}")
                null
            }
            is ModelValidationResult.DigestMismatch -> {
                Log.e(TAG, "Digest mismatch for $modelId — rejecting load. " +
                    "expected=${result.expected} actual=${result.actual}")
                null
            }
            is ModelValidationResult.IoError -> {
                Log.e(TAG, "I/O error validating $modelId", result.cause)
                null
            }
        }
    }

    // ─── Write ────────────────────────────────────────────────────────────────

    /**
     * Registers a GGUF file that already exists in [modelsDir].
     *
     * The file must reside in the app's private models directory. Registration
     * computes the SHA-256 digest if [sha256] is not provided (slower but convenient
     * for manual imports). Rejects files outside [modelsDir] to prevent path traversal.
     *
     * @param fileName    File name inside the models directory, e.g. "llama3.gguf".
     * @param displayName Human-readable name shown in UI.
     * @param quantization Quantization tag string, e.g. "Q4_K_M".
     * @param sha256      Known SHA-256 hex digest. If null, computed from the file.
     * @return The registered [LocalModelRecord], or null if the file is not found or
     *         is outside the models directory.
     */
    suspend fun register(
        fileName: String,
        displayName: String,
        quantization: String,
        sha256: String? = null,
    ): LocalModelRecord? = withContext(Dispatchers.IO) {
        val file = File(modelsDir, fileName).canonicalFile
        if (!file.startsWith(modelsDir.canonicalFile)) {
            Log.e(TAG, "register: path traversal attempt blocked for $fileName")
            return@withContext null
        }
        if (!file.exists()) {
            Log.e(TAG, "register: file not found: ${file.absolutePath}")
            return@withContext null
        }
        val digest = sha256 ?: computeSha256(file) ?: return@withContext null
        val modelId = file.nameWithoutExtension
            .lowercase()
            .replace(Regex("[^a-z0-9]"), "-")

        val record = LocalModelRecord(
            modelId      = modelId,
            displayName  = displayName,
            absolutePath = file.absolutePath,
            sizeBytes    = file.length(),
            sha256       = digest,
            quantization = quantization,
        )
        val records = manifest.readAll().toMutableList()
        records.removeAll { it.modelId == modelId }
        records.add(record)
        manifest.writeAll(records)
        Log.i(TAG, "Registered model: $modelId at ${file.absolutePath}")
        record
    }

    /**
     * Removes a model record from the manifest. Does NOT delete the file.
     * Returns true if a record with [modelId] was found and removed.
     */
    suspend fun unregister(modelId: String): Boolean = withContext(Dispatchers.IO) {
        val records = manifest.readAll().toMutableList()
        val removed = records.removeAll { it.modelId == modelId }
        if (removed) manifest.writeAll(records)
        removed
    }

    /**
     * Scans [modelsDir] for `.gguf` files and registers any that are not already
     * in the manifest. Useful after a manual file drop into the models directory.
     * Existing manifest entries are preserved; duplicates are skipped.
     */
    suspend fun syncWithDisk(): List<LocalModelRecord> = withContext(Dispatchers.IO) {
        val existing = manifest.readAll().associateBy { it.modelId }
        val discovered = mutableListOf<LocalModelRecord>()
        val ggufFiles = modelsDir.listFiles { f -> f.extension.equals("gguf", ignoreCase = true) }
            ?: emptyArray()

        for (file in ggufFiles) {
            val candidateId = file.nameWithoutExtension.lowercase().replace(Regex("[^a-z0-9]"), "-")
            if (existing.containsKey(candidateId)) continue

            val digest = computeSha256(file) ?: continue
            val record = LocalModelRecord(
                modelId      = candidateId,
                displayName  = file.nameWithoutExtension,
                absolutePath = file.absolutePath,
                sizeBytes    = file.length(),
                sha256       = digest,
                quantization = "UNKNOWN",
            )
            discovered.add(record)
            Log.i(TAG, "Discovered new model on disk: $candidateId")
        }

        if (discovered.isNotEmpty()) {
            manifest.writeAll(existing.values.toList() + discovered)
        }
        discovered
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    private fun computeSha256(file: File): String? {
        return try {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(256 * 1024)
            file.inputStream().use { stream ->
                var n: Int
                while (stream.read(buffer).also { n = it } != -1) digest.update(buffer, 0, n)
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to compute SHA-256 for ${file.name}", e)
            null
        }
    }

    private fun LocalModelRecord.toModelInfo(isLoaded: Boolean) = ModelInfo(
        modelId      = modelId,
        displayName  = displayName,
        sizeBytes    = sizeBytes,
        quantization = quantization,
        isLoaded     = isLoaded,
    )
}
