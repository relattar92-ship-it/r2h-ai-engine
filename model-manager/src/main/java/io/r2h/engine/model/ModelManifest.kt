package io.r2h.engine.model

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

private const val TAG           = "ModelManifest"
private const val MANIFEST_FILE = "model_manifest.json"

/**
 * Persists the list of registered [LocalModelRecord] objects to a JSON file in
 * the app's private internal storage.
 *
 * All methods are blocking and must be called on [kotlinx.coroutines.Dispatchers.IO].
 *
 * File format (JSONL-style JSON array, human-readable):
 * ```json
 * [
 *   {
 *     "modelId": "llama-3-2-3b-q4km",
 *     "displayName": "Llama 3.2 3B Q4_K_M",
 *     "absolutePath": "/data/user/0/io.r2h.engine/files/models/llama-3-2-3b-q4km.gguf",
 *     "sizeBytes": 2147483648,
 *     "sha256": "aabbcc...",
 *     "quantization": "Q4_K_M"
 *   }
 * ]
 * ```
 */
class ModelManifest(context: Context) {

    private val manifestFile = File(context.filesDir, MANIFEST_FILE)

    /** Reads all registered records. Returns an empty list if the manifest does not exist. */
    fun readAll(): List<LocalModelRecord> {
        if (!manifestFile.exists()) return emptyList()
        return try {
            val json = manifestFile.readText(Charsets.UTF_8)
            parseRecords(JSONArray(json))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse model manifest; treating as empty", e)
            emptyList()
        }
    }

    /**
     * Atomically replaces all stored records with [records].
     *
     * Writes to a `.tmp` file first, then renames it to the target to prevent
     * corruption if the process is killed mid-write.
     */
    fun writeAll(records: List<LocalModelRecord>) {
        val tmp = File(manifestFile.parent, "$MANIFEST_FILE.tmp")
        try {
            tmp.writeText(serialise(records), Charsets.UTF_8)
            if (!tmp.renameTo(manifestFile)) {
                // renameTo can fail across file systems on some devices — fall back to copy.
                manifestFile.writeText(tmp.readText(Charsets.UTF_8), Charsets.UTF_8)
                tmp.delete()
            }
        } catch (e: IOException) {
            Log.e(TAG, "Failed to write model manifest", e)
            tmp.delete()
        }
    }

    // ─── Serialisation ────────────────────────────────────────────────────────

    private fun serialise(records: List<LocalModelRecord>): String {
        val array = JSONArray()
        for (r in records) {
            array.put(JSONObject().apply {
                put("modelId",      r.modelId)
                put("displayName",  r.displayName)
                put("absolutePath", r.absolutePath)
                put("sizeBytes",    r.sizeBytes)
                put("sha256",       r.sha256)
                put("quantization", r.quantization)
            })
        }
        return array.toString(2)
    }

    private fun parseRecords(array: JSONArray): List<LocalModelRecord> {
        val records = mutableListOf<LocalModelRecord>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            records.add(
                LocalModelRecord(
                    modelId      = obj.getString("modelId"),
                    displayName  = obj.getString("displayName"),
                    absolutePath = obj.getString("absolutePath"),
                    sizeBytes    = obj.getLong("sizeBytes"),
                    sha256       = obj.getString("sha256"),
                    quantization = obj.getString("quantization"),
                )
            )
        }
        return records
    }
}
