package io.r2h.engine.model

import android.content.Context
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Unit tests for [ModelManifest].
 *
 * Uses a [TemporaryFolder] rule to provide a real file system and MockK to stub
 * [Context.filesDir]. No Android runtime is required.
 */
class ModelManifestTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private lateinit var manifest: ModelManifest

    @Before
    fun setUp() {
        val ctx = mockk<Context>()
        every { ctx.filesDir } returns tmpFolder.root
        manifest = ModelManifest(ctx)
    }

    private fun record(id: String = "model-1") = LocalModelRecord(
        modelId      = id,
        displayName  = "Test Model",
        absolutePath = "/data/user/0/io.r2h.engine/files/models/$id.gguf",
        sizeBytes    = 1_234_567L,
        sha256       = "aabbcc001122",
        quantization = "Q4_K_M",
    )

    @Test
    fun `readAll returns empty list when manifest does not exist`() {
        assertTrue(manifest.readAll().isEmpty())
    }

    @Test
    fun `writeAll then readAll round-trips a single record`() {
        val r = record()
        manifest.writeAll(listOf(r))
        assertEquals(listOf(r), manifest.readAll())
    }

    @Test
    fun `writeAll then readAll round-trips multiple records`() {
        val records = listOf(record("a"), record("b"), record("c"))
        manifest.writeAll(records)
        assertEquals(records, manifest.readAll())
    }

    @Test
    fun `writeAll replaces previous records`() {
        manifest.writeAll(listOf(record("old")))
        manifest.writeAll(listOf(record("new-1"), record("new-2")))
        val result = manifest.readAll()
        assertEquals(2, result.size)
        assertEquals("new-1", result[0].modelId)
        assertEquals("new-2", result[1].modelId)
    }

    @Test
    fun `writeAll with empty list clears all records`() {
        manifest.writeAll(listOf(record()))
        manifest.writeAll(emptyList())
        assertTrue(manifest.readAll().isEmpty())
    }

    @Test
    fun `readAll returns empty list on corrupted json`() {
        File(tmpFolder.root, "model_manifest.json").writeText("NOT_VALID_JSON")
        assertTrue(manifest.readAll().isEmpty())
    }

    @Test
    fun `tmp file is cleaned up after successful write`() {
        manifest.writeAll(listOf(record()))
        val tmp = File(tmpFolder.root, "model_manifest.json.tmp")
        assertTrue("Temp file should not remain after successful write", !tmp.exists())
    }
}
