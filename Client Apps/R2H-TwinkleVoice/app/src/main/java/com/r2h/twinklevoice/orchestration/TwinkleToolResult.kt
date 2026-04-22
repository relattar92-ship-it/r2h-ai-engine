package com.r2h.twinklevoice.orchestration

/**
 * Typed result returned by [TwinkleToolExecutor] after a tool invocation.
 *
 * Each variant corresponds to one registered tool. Callers pattern-match
 * to extract the domain value without string parsing.
 */
sealed interface TwinkleToolResult {

    /** [transcribe_audio] — STT completed successfully. */
    data class AudioTranscription(
        val text: String,
        val durationMs: Long,
        val languageHint: String = "ar",
    ) : TwinkleToolResult

    /**
     * [generate_video] — video generation job was queued.
     * [jobId] can be polled for progress. [estimatedMs] is wall-clock ETA.
     */
    data class VideoGeneration(
        val jobId: String,
        val estimatedMs: Long,
        val songType: String = "standard",
        val scene: String = "stars",
    ) : TwinkleToolResult

    /** [create_character] — a new avatar was created and persisted. */
    data class CharacterCreated(
        val characterId: String,
        val avatarEmoji: String,
        val displayName: String,
    ) : TwinkleToolResult

    /** [suggest_scenario] — the model generated scenario options. */
    data class ScenarioSuggestion(
        val primaryScenario: String,
        val alternativeScenarios: List<String> = emptyList(),
        val suggestedScene: String = "stars",
    ) : TwinkleToolResult

    /** [create_narration] — narration text was generated from the request. */
    data class NarrationCreated(
        val narrationText: String,
        val wordCount: Int,
        val audioReady: Boolean = false,
    ) : TwinkleToolResult

    /** [reveal_project] — a completed project was surfaced in the library. */
    data class ProjectRevealed(
        val projectId: String,
        val thumbnailEmoji: String,
    ) : TwinkleToolResult

    /**
     * Any tool failed to execute cleanly.
     * [isRetryable] indicates whether the UI should offer a retry action.
     */
    data class Failure(
        val toolName: String,
        val reason: String,
        val isRetryable: Boolean = true,
    ) : TwinkleToolResult
}
