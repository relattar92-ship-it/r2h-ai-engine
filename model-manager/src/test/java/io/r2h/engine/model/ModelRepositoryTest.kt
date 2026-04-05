package io.r2h.engine.model

import android.content.Context
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest

/**
 * Unit tests for [ModelRepository].
 *
 * Uses a [TemporaryFolder] rule so that real file I/O can be exercised without an
 * Android device. [Context.filesDir] is mocked to point at the temp directory.
 */
class ModelRepositoryTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private lateinit var repo: ModelRepository
    private lateinit var modelsDir: File

    @Before
    fun setUp() {
        val ctx = mockk<Context>()
        every { ctx.filesDir } returns tmpFolder.root
        repo = ModelRepository(ctx)
        modelsDir = File(tmpFolder.root, "models").also { it.mkdirs() }
    }

    // ─── register ─────────────────────────────────────────────────────────────

    @Test
    fun `register returns null when file does not exist`() = runTest {
        val result = repo.register("missing.gguf", "Missing", "Q4_K_M")
        assertNull(result)
    }

    @Test
    fun `register stores record and computes sha256`() = runTest {
        val file = createGgufFile("mymodel.gguf", content = "fake model content")
        val record = repo.register("mymodel.gguf", "My Model", "Q4_K_M")
        assertNotNull(record)
        assertEquals("mymodel", record!!.modelId)
        assertEquals("My Model", record.displayName)
        assertEquals(file.length(), record.sizeBytes)
        assertEquals(sha256Of(file), record.sha256)
    }

    @Test
    fun `register with explicit sha256 uses provided digest without recomputing`() = runTest {
        createGgufFile("explicit.gguf", content = "data")
        val knownHash = "abc123def456"
        val record = repo.register("explicit.gguf", "Explicit", "Q8_0", sha256 = knownHash)
        assertNotNull(record)
        assertEquals(knownHash, record!!.sha256)
    }

    @Test
    fun `register normalises model id from file name`() = runTest {
        createGgufFile("Llama-3.2-3B-Q4_K_M.gguf", content = "x")
        val record = repo.register("Llama-3.2-3B-Q4_K_M.gguf", "Llama", "Q4_K_M")
        assertNotNull(record)
        // Non-alphanumeric chars become '-'
        assertEquals("llama-3-2-3b-q4-k-m", record!!.modelId)
    }

    @Test
    fun `register blocks path traversal`() = runTest {
        // Create the file outside the models directory.
        val outside = File(tmpFolder.root, "outside.gguf").also { it.writeText("bad") }
        val result = repo.register("../outside.gguf", "Bad", "Q4_K_M")
        assertNull(result)
    }

    @Test
    fun `register twice with same modelId replaces old entry`() = runTest {
        createGgufFile("model.gguf", content = "v1")
        val first = repo.register("model.gguf", "V1", "Q4_K_M", sha256 = "hash1")
        assertNotNull(first)

        // Overwrite with different sha and displayName.
        val second = repo.register("model.gguf", "V2", "Q8_0", sha256 = "hash2")
        assertNotNull(second)

        val models = repo.listModels()
        assertEquals(1, models.size)
        assertEquals("V2", models[0].displayName)
    }

    // ─── unregister ───────────────────────────────────────────────────────────

    @Test
    fun `unregister removes existing record`() = runTest {
        createGgufFile("model.gguf", content = "x")
        repo.register("model.gguf", "Model", "Q4_K_M")
        val removed = repo.unregister("model")
        assertTrue(removed)
        assertTrue(repo.listModels().isEmpty())
    }

    @Test
    fun `unregister returns false for unknown modelId`() = runTest {
        val removed = repo.unregister("does-not-exist")
        assertTrue(!removed)
    }

    // ─── resolveValidatedPath ─────────────────────────────────────────────────

    @Test
    fun `resolveValidatedPath returns path for valid model`() = runTest {
        val file = createGgufFile("valid.gguf", content = "hello")
        val sha256 = sha256Of(file)
        repo.register("valid.gguf", "Valid", "Q4_K_M", sha256 = sha256)
        val path = repo.resolveValidatedPath("valid")
        assertEquals(file.absolutePath, path)
    }

    @Test
    fun `resolveValidatedPath returns null for unknown modelId`() = runTest {
        assertNull(repo.resolveValidatedPath("unknown"))
    }

    @Test
    fun `resolveValidatedPath returns null when file has been deleted`() = runTest {
        val file = createGgufFile("deleted.gguf", content = "data")
        repo.register("deleted.gguf", "Deleted", "Q4_K_M")
        file.delete()
        assertNull(repo.resolveValidatedPath("deleted"))
    }

    @Test
    fun `resolveValidatedPath returns null when sha256 does not match`() = runTest {
        createGgufFile("tampered.gguf", content = "original content")
        // Register with a wrong known hash.
        repo.register("tampered.gguf", "Tampered", "Q4_K_M", sha256 = "wronghash000")
        assertNull(repo.resolveValidatedPath("tampered"))
    }

    // ─── syncWithDisk ─────────────────────────────────────────────────────────

    @Test
    fun `syncWithDisk registers gguf files not in manifest`() = runTest {
        createGgufFile("new-model.gguf", content = "model data")
        val discovered = repo.syncWithDisk()
        assertEquals(1, discovered.size)
        assertEquals("new-model", discovered[0].modelId)
        assertEquals(1, repo.listModels().size)
    }

    @Test
    fun `syncWithDisk skips files already in manifest`() = runTest {
        val file = createGgufFile("existing.gguf", content = "data")
        repo.register("existing.gguf", "Existing", "Q4_K_M")
        val discovered = repo.syncWithDisk()
        assertTrue(discovered.isEmpty())
        assertEquals(1, repo.listModels().size)
    }

    @Test
    fun `syncWithDisk ignores non-gguf files`() = runTest {
        File(modelsDir, "readme.txt").writeText("not a model")
        val discovered = repo.syncWithDisk()
        assertTrue(discovered.isEmpty())
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    private fun createGgufFile(name: String, content: String): File {
        return File(modelsDir, name).also { it.writeText(content) }
    }

    private fun sha256Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(8192)
        file.inputStream().use { stream ->
            var n: Int
            while (stream.read(buffer).also { n = it } != -1) digest.update(buffer, 0, n)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
