package com.r2h.twinklevoice.orchestration

import io.r2h.engine.api.model.ToolDefinition

/**
 * Builds and owns the [ToolDefinition] catalog for R2H-TwinkleVoice.
 *
 * Each tool definition is a contract between this client and the AI model:
 * the model reads [ToolDefinition.description] and selects from this list
 * when deciding what action to take. Writing clear, imperative descriptions
 * directly improves orchestration accuracy.
 *
 * Tool names are the machine-readable keys used throughout this app's
 * orchestration layer. Any change here must be mirrored in [TwinkleToolExecutor].
 */
object TwinkleToolRegistry {

    const val TRANSCRIBE_AUDIO  = "transcribe_audio"
    const val GENERATE_VIDEO    = "generate_video"
    const val CREATE_CHARACTER  = "create_character"
    const val SUGGEST_SCENARIO  = "suggest_scenario"
    const val CREATE_NARRATION  = "create_narration"
    const val REVEAL_PROJECT    = "reveal_project"

    /**
     * Returns all built-in tool definitions for a standard TwinkleVoice session.
     * The list is ordered by priority — the AI model sees this ordering in its
     * prompt, which nudges it toward higher-priority tools first.
     */
    fun allTools(): List<ToolDefinition> = listOf(
        ToolDefinition(
            name        = TRANSCRIBE_AUDIO,
            description = "Transcribe a voice recording file to text. " +
                "Use when the user has just finished recording audio " +
                "and the transcript is needed before any other action.",
            parameterSchema = """{"type":"object","properties":{"audio_path":{"type":"string","description":"Absolute path of the WAV/M4A/MP3 file to transcribe"},"language":{"type":"string","description":"BCP-47 language code, e.g. ar, en","default":"ar"}},"required":["audio_path"]}""",
            category    = "audio",
        ),
        ToolDefinition(
            name        = GENERATE_VIDEO,
            description = "Start a video-generation job that combines the selected character, " +
                "song type, and scene into a personalised animated video. " +
                "Use after the user has confirmed their character, script, and scene.",
            parameterSchema = """{"type":"object","properties":{"character_id":{"type":"string"},"song_type":{"type":"string","enum":["standard","fun","name"]},"scene":{"type":"string","enum":["stars","colors"]},"narration_text":{"type":"string"}},"required":["character_id","song_type","scene"]}""",
            category    = "video",
        ),
        ToolDefinition(
            name        = CREATE_CHARACTER,
            description = "Create or update the user's avatar character. " +
                "Use when the user wants to set up or change their on-screen character " +
                "before generating a video.",
            parameterSchema = """{"type":"object","properties":{"method":{"type":"string","enum":["upload_image","choose_style","customize"]},"style_hint":{"type":"string"}}}""",
            category    = "character",
        ),
        ToolDefinition(
            name        = SUGGEST_SCENARIO,
            description = "Generate a personalised scenario or script suggestion based on " +
                "the user's stated occasion or request. " +
                "Use when the user describes what they want but has not yet written narration.",
            parameterSchema = """{"type":"object","properties":{"occasion":{"type":"string","description":"The event or theme the user described"},"recipient_name":{"type":"string","description":"Who the video is for, if known"},"language":{"type":"string","default":"ar"}}}""",
            category    = "content",
        ),
        ToolDefinition(
            name        = CREATE_NARRATION,
            description = "Convert a scenario description or free-form user request into " +
                "a polished narration script for the video. " +
                "Use after a scenario is confirmed and before video generation.",
            parameterSchema = """{"type":"object","properties":{"scenario":{"type":"string"},"tone":{"type":"string","enum":["warm","playful","formal"],"default":"warm"},"length":{"type":"string","enum":["short","medium","long"],"default":"short"}}}""",
            category    = "content",
        ),
        ToolDefinition(
            name        = REVEAL_PROJECT,
            description = "Surface a completed video project in the user's library. " +
                "Use when a video generation job finishes and the result should be " +
                "presented prominently.",
            parameterSchema = """{"type":"object","properties":{"project_id":{"type":"string"}}}""",
            category    = "library",
        ),
    )

    /** Returns a subset of tools appropriate for a voice-only session. */
    fun voiceSessionTools(): List<ToolDefinition> =
        allTools().filter { it.name in setOf(TRANSCRIBE_AUDIO, SUGGEST_SCENARIO, CREATE_NARRATION) }

    /** Returns a subset of tools appropriate for the studio configuration session. */
    fun studioSessionTools(): List<ToolDefinition> =
        allTools().filter { it.name in setOf(GENERATE_VIDEO, CREATE_CHARACTER, SUGGEST_SCENARIO, CREATE_NARRATION) }
}
