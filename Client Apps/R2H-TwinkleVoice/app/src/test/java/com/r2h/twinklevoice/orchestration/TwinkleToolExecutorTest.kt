package com.r2h.twinklevoice.orchestration

import android.content.Context
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 * Unit tests for [TwinkleToolExecutor] covering:
 *  - Argument validation for all six tools
 *  - Error results for missing or invalid required args
 *  - Successful result types for valid args (where no Android-only API is hit)
 *
 * Tests that require real Android system APIs (SpeechRecognizer, MediaMetadataRetriever)
 * stop before those call sites via argument-validation short-circuits, keeping the
 * test suite runnable on the JVM without Robolectric.
 */
class TwinkleToolExecutorTest {

    private lateinit var context: Context
    private lateinit var executor: TwinkleToolExecutor

    @Before
    fun setUp() {
        context  = mockk(relaxed = true)
        executor = TwinkleToolExecutor(context)
    }

    // ── transcribe_audio ───────────────────────────────────────────────────────

    @Test
    fun `transcribe_audio with missing audio_path returns Failure not retryable`() = runTest {
        val result = executor.execute(TwinkleToolRegistry.TRANSCRIBE_AUDIO, emptyMap())
        assertIsFailure(result) { failure ->
            assertFalse(failure.isRetryable)
            assertTrue(failure.reason.contains("audio_path"))
        }
    }

    @Test
    fun `transcribe_audio with blank audio_path returns Failure`() = runTest {
        val result = executor.execute(TwinkleToolRegistry.TRANSCRIBE_AUDIO, mapOf("audio_path" to "  "))
        assertIsFailure(result) { failure ->
            assertFalse(failure.isRetryable)
        }
    }

    @Test
    fun `transcribe_audio with non-existent file returns Failure not retryable`() = runTest {
        val result = executor.execute(
            TwinkleToolRegistry.TRANSCRIBE_AUDIO,
            mapOf("audio_path" to "/no/such/file/voice.m4a"),
        )
        assertIsFailure(result) { failure ->
            assertFalse(failure.isRetryable)
            assertTrue(failure.reason.contains("not found") || failure.reason.contains("readable"))
        }
    }

    // ── generate_video ─────────────────────────────────────────────────────────

    @Test
    fun `generate_video with missing character_id returns Failure not retryable`() = runTest {
        val result = executor.execute(
            TwinkleToolRegistry.GENERATE_VIDEO,
            mapOf("song_type" to "standard", "scene" to "stars"),
        )
        assertIsFailure(result) { failure ->
            assertFalse(failure.isRetryable)
            assertTrue(failure.reason.contains("character_id"))
        }
    }

    @Test
    fun `generate_video with invalid song_type returns Failure`() = runTest {
        val result = executor.execute(
            TwinkleToolRegistry.GENERATE_VIDEO,
            mapOf("character_id" to "c1", "song_type" to "unknown_type", "scene" to "stars"),
        )
        assertIsFailure(result) { failure ->
            assertFalse(failure.isRetryable)
            assertTrue(failure.reason.contains("song_type"))
        }
    }

    @Test
    fun `generate_video with valid args returns VideoGeneration`() = runTest {
        val result = executor.execute(
            TwinkleToolRegistry.GENERATE_VIDEO,
            mapOf("character_id" to "c1", "song_type" to "standard", "scene" to "stars"),
        )
        assertTrue(
            "Expected VideoGeneration but got ${result::class.simpleName}",
            result is TwinkleToolResult.VideoGeneration,
        )
        val video = result as TwinkleToolResult.VideoGeneration
        assertTrue(video.jobId.startsWith("job_"))
        assertTrue(video.estimatedMs >= 15_000L)
        assertEquals("standard", video.songType)
        assertEquals("stars", video.scene)
    }

    @Test
    fun `generate_video with fun song_type returns correct type in result`() = runTest {
        val result = executor.execute(
            TwinkleToolRegistry.GENERATE_VIDEO,
            mapOf("character_id" to "c2", "song_type" to "fun", "scene" to "colors"),
        )
        val video = result as TwinkleToolResult.VideoGeneration
        assertEquals("fun", video.songType)
        assertEquals("colors", video.scene)
    }

    // ── create_character ───────────────────────────────────────────────────────

    @Test
    fun `create_character with invalid method returns Failure`() = runTest {
        val result = executor.execute(
            TwinkleToolRegistry.CREATE_CHARACTER,
            mapOf("method" to "invalid_method"),
        )
        assertIsFailure(result) { failure ->
            assertFalse(failure.isRetryable)
            assertTrue(failure.reason.contains("method") || failure.reason.contains("invalid"))
        }
    }

    @Test
    fun `create_character with upload_image method returns CharacterCreated`() = runTest {
        val result = executor.execute(
            TwinkleToolRegistry.CREATE_CHARACTER,
            mapOf("method" to "upload_image", "style_hint" to "fox"),
        )
        assertTrue(result is TwinkleToolResult.CharacterCreated)
        val char = result as TwinkleToolResult.CharacterCreated
        assertTrue(char.characterId.startsWith("char_"))
        assertEquals("🦊", char.avatarEmoji)
    }

    @Test
    fun `create_character with bear style returns bear emoji`() = runTest {
        val result = executor.execute(
            TwinkleToolRegistry.CREATE_CHARACTER,
            mapOf("method" to "choose_style", "style_hint" to "bear"),
        )
        val char = result as TwinkleToolResult.CharacterCreated
        assertEquals("🐻", char.avatarEmoji)
    }

    @Test
    fun `create_character with bunny style returns bunny emoji`() = runTest {
        val result = executor.execute(
            TwinkleToolRegistry.CREATE_CHARACTER,
            mapOf("method" to "customize", "style_hint" to "bunny"),
        )
        val char = result as TwinkleToolResult.CharacterCreated
        assertEquals("🐰", char.avatarEmoji)
    }

    @Test
    fun `create_character with unknown style returns default emoji`() = runTest {
        val result = executor.execute(
            TwinkleToolRegistry.CREATE_CHARACTER,
            mapOf("method" to "upload_image", "style_hint" to "dragon"),
        )
        val char = result as TwinkleToolResult.CharacterCreated
        assertEquals("👱‍♀️", char.avatarEmoji)
    }

    @Test
    fun `create_character with blank style uses default display name`() = runTest {
        val result = executor.execute(
            TwinkleToolRegistry.CREATE_CHARACTER,
            mapOf("method" to "upload_image"),
        )
        val char = result as TwinkleToolResult.CharacterCreated
        assertEquals("الشخصية الجديدة", char.displayName)
    }

    // ── suggest_scenario ───────────────────────────────────────────────────────

    @Test
    fun `suggest_scenario with missing occasion returns Failure`() = runTest {
        val result = executor.execute(
            TwinkleToolRegistry.SUGGEST_SCENARIO,
            mapOf("recipient_name" to "أمي"),
        )
        assertIsFailure(result) { failure ->
            assertFalse(failure.isRetryable)
            assertTrue(failure.reason.contains("occasion"))
        }
    }

    @Test
    fun `suggest_scenario with blank occasion returns Failure`() = runTest {
        val result = executor.execute(
            TwinkleToolRegistry.SUGGEST_SCENARIO,
            mapOf("occasion" to "  "),
        )
        assertIsFailure(result)
    }

    @Test
    fun `suggest_scenario with valid occasion returns ScenarioSuggestion`() = runTest {
        val result = executor.execute(
            TwinkleToolRegistry.SUGGEST_SCENARIO,
            mapOf("occasion" to "عيد ميلاد", "recipient_name" to "أمي"),
        )
        assertTrue(result is TwinkleToolResult.ScenarioSuggestion)
        val scenario = result as TwinkleToolResult.ScenarioSuggestion
        assertTrue(scenario.primaryScenario.isNotBlank())
        assertEquals(2, scenario.alternativeScenarios.size)
    }

    @Test
    fun `suggest_scenario with birthday occasion suggests stars scene`() = runTest {
        val result = executor.execute(
            TwinkleToolRegistry.SUGGEST_SCENARIO,
            mapOf("occasion" to "عيد ميلاد"),
        )
        val scenario = result as TwinkleToolResult.ScenarioSuggestion
        assertEquals("stars", scenario.suggestedScene)
    }

    @Test
    fun `suggest_scenario with non-birthday occasion suggests colors scene`() = runTest {
        val result = executor.execute(
            TwinkleToolRegistry.SUGGEST_SCENARIO,
            mapOf("occasion" to "تخرج"),
        )
        val scenario = result as TwinkleToolResult.ScenarioSuggestion
        assertEquals("colors", scenario.suggestedScene)
    }

    // ── create_narration ───────────────────────────────────────────────────────

    @Test
    fun `create_narration with missing scenario returns Failure`() = runTest {
        val result = executor.execute(
            TwinkleToolRegistry.CREATE_NARRATION,
            mapOf("tone" to "warm"),
        )
        assertIsFailure(result) { failure ->
            assertFalse(failure.isRetryable)
            assertTrue(failure.reason.contains("scenario"))
        }
    }

    @Test
    fun `create_narration with blank scenario returns Failure`() = runTest {
        val result = executor.execute(
            TwinkleToolRegistry.CREATE_NARRATION,
            mapOf("scenario" to ""),
        )
        assertIsFailure(result)
    }

    @Test
    fun `create_narration with valid scenario returns NarrationCreated`() = runTest {
        val result = executor.execute(
            TwinkleToolRegistry.CREATE_NARRATION,
            mapOf("scenario" to "أريد فيديو لأمي في عيد ميلادها", "tone" to "warm"),
        )
        assertTrue(result is TwinkleToolResult.NarrationCreated)
        val narration = result as TwinkleToolResult.NarrationCreated
        assertTrue(narration.narrationText.isNotBlank())
        assertFalse(narration.audioReady) // TTS not yet generated
    }

    // ── reveal_project ─────────────────────────────────────────────────────────

    @Test
    fun `reveal_project with missing project_id returns Failure`() = runTest {
        val result = executor.execute(TwinkleToolRegistry.REVEAL_PROJECT, emptyMap())
        assertIsFailure(result) { failure ->
            assertFalse(failure.isRetryable)
            assertTrue(failure.reason.contains("project_id"))
        }
    }

    @Test
    fun `reveal_project with blank project_id returns Failure`() = runTest {
        val result = executor.execute(
            TwinkleToolRegistry.REVEAL_PROJECT,
            mapOf("project_id" to "  "),
        )
        assertIsFailure(result)
    }

    @Test
    fun `reveal_project with valid id returns ProjectRevealed`() = runTest {
        val result = executor.execute(
            TwinkleToolRegistry.REVEAL_PROJECT,
            mapOf("project_id" to "proj_abc123"),
        )
        assertTrue(result is TwinkleToolResult.ProjectRevealed)
        val revealed = result as TwinkleToolResult.ProjectRevealed
        assertEquals("proj_abc123", revealed.projectId)
        assertEquals("🎬", revealed.thumbnailEmoji)
    }

    // ── unknown tool ───────────────────────────────────────────────────────────

    @Test
    fun `unknown tool name returns Failure not retryable`() = runTest {
        val result = executor.execute("totally_unknown_tool", emptyMap())
        assertIsFailure(result) { failure ->
            assertFalse(failure.isRetryable)
            assertTrue(failure.reason.contains("totally_unknown_tool"))
        }
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    private fun assertIsFailure(
        result: TwinkleToolResult,
        block: (TwinkleToolResult.Failure) -> Unit = {},
    ) {
        assertTrue(
            "Expected Failure but got ${result::class.simpleName}",
            result is TwinkleToolResult.Failure,
        )
        block(result as TwinkleToolResult.Failure)
    }
}
