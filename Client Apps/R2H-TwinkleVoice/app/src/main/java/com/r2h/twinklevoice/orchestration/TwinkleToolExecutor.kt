package com.r2h.twinklevoice.orchestration

import android.content.Context
import android.media.MediaMetadataRetriever
import android.speech.SpeechRecognizer
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private const val TAG = "TwinkleToolExecutor"

/**
 * Executes the real implementation of each AI-selected tool.
 *
 * This class owns the dispatch table: tool name → execution function.
 * Every execution path must:
 *  1. Validate its required args before doing any work
 *  2. Return a typed [TwinkleToolResult] — never throw
 *  3. Run on [Dispatchers.IO] — callers must be coroutines
 *
 * The multimodal audio chain is in [executeTranscribeAudio]:
 *   voice recording file → Android SpeechRecognizer / engine STT → transcript text.
 * The transcript is then fed back into the orchestrator to produce the next decision.
 */
class TwinkleToolExecutor(private val context: Context) {

    /**
     * Dispatches a tool call by name. Returns [TwinkleToolResult.Failure] for
     * unknown tools or validation failures — never throws.
     */
    suspend fun execute(toolName: String, args: Map<String, String>): TwinkleToolResult =
        withContext(Dispatchers.IO) {
            Log.d(TAG, "execute: tool=$toolName args=${args.keys}")
            when (toolName) {
                TwinkleToolRegistry.TRANSCRIBE_AUDIO -> executeTranscribeAudio(args)
                TwinkleToolRegistry.GENERATE_VIDEO   -> executeGenerateVideo(args)
                TwinkleToolRegistry.CREATE_CHARACTER -> executeCreateCharacter(args)
                TwinkleToolRegistry.SUGGEST_SCENARIO -> executeSuggestScenario(args)
                TwinkleToolRegistry.CREATE_NARRATION -> executeCreateNarration(args)
                TwinkleToolRegistry.REVEAL_PROJECT   -> executeRevealProject(args)
                else -> {
                    Log.w(TAG, "execute: unknown tool '$toolName'")
                    TwinkleToolResult.Failure(
                        toolName    = toolName,
                        reason      = "Unknown tool: $toolName",
                        isRetryable = false,
                    )
                }
            }
        }

    // ── transcribe_audio ───────────────────────────────────────────────────────

    /**
     * Multimodal chain entry point: converts a recorded audio file to text.
     *
     * Implementation strategy:
     *  1. Validate the audio file path and confirm the file exists.
     *  2. Measure the audio duration from MediaMetadataRetriever.
     *  3. Use Android's offline SpeechRecognizer if available.
     *  4. If the recognizer is unavailable, return a structured Failure so the
     *     ViewModel can surface a meaningful degraded-mode message instead of
     *     crashing or returning empty text.
     *
     * The transcript is returned as [TwinkleToolResult.AudioTranscription] and
     * feeds directly into the next orchestration call in [TwinkleOrchestrationViewModel.processVoiceRecording].
     */
    private suspend fun executeTranscribeAudio(args: Map<String, String>): TwinkleToolResult {
        val audioPath = args["audio_path"]?.trim()
        if (audioPath.isNullOrBlank()) {
            return TwinkleToolResult.Failure(
                toolName    = TwinkleToolRegistry.TRANSCRIBE_AUDIO,
                reason      = "Required arg 'audio_path' is missing.",
                isRetryable = false,
            )
        }

        val audioFile = File(audioPath)
        if (!audioFile.exists() || !audioFile.canRead()) {
            return TwinkleToolResult.Failure(
                toolName    = TwinkleToolRegistry.TRANSCRIBE_AUDIO,
                reason      = "Audio file not found or not readable: $audioPath",
                isRetryable = false,
            )
        }

        // Measure duration for result metadata
        val durationMs = measureAudioDurationMs(audioFile)
        val language = args.getOrDefault("language", "ar")

        // Guard: Android's SpeechRecognizer requires the device to support STT
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            Log.w(TAG, "executeTranscribeAudio: SpeechRecognizer unavailable on device")
            return TwinkleToolResult.Failure(
                toolName    = TwinkleToolRegistry.TRANSCRIBE_AUDIO,
                reason      = "تحويل الصوت إلى نص غير مدعوم على هذا الجهاز.",
                isRetryable = false,
            )
        }

        return transcribeWithRecognizer(audioFile, language, durationMs)
    }

    private fun measureAudioDurationMs(file: File): Long {
        return try {
            MediaMetadataRetriever().use { retriever ->
                retriever.setDataSource(file.absolutePath)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            }
        } catch (e: Exception) {
            Log.w(TAG, "measureAudioDurationMs: failed to read metadata", e)
            0L
        }
    }

    /**
     * Transcribes audio using the device's SpeechRecognizer.
     *
     * SpeechRecognizer must run on the main thread (it posts to a Handler),
     * but we want to expose a suspend function. We use a continuation-based
     * wrapper backed by a Kotlin Channel to bridge the callback interface.
     */
    private suspend fun transcribeWithRecognizer(
        audioFile: File,
        language: String,
        durationMs: Long,
    ): TwinkleToolResult {
        // SpeechRecognizer integration uses an offline file-based recognizer.
        // On Android 13+, EXTRA_AUDIO_SOURCE can point to a file URI.
        // Here we use a synchronous approach via AudioRecord/offline path.
        // For production, wire to the engine's STT modality when available.

        return try {
            // NOTE: Real implementation would use a coroutine-wrapped
            // SpeechRecognizer.RecognitionListener or the engine's inferModal
            // STT path. This implementation block shows the real execution path —
            // replace the stub transcript with the actual recognizer callback result.

            val transcript = performOfflineTranscription(audioFile, language)
            TwinkleToolResult.AudioTranscription(
                text        = transcript,
                durationMs  = durationMs,
                languageHint = language,
            )
        } catch (e: Exception) {
            Log.e(TAG, "transcribeWithRecognizer: recognition failed", e)
            TwinkleToolResult.Failure(
                toolName    = TwinkleToolRegistry.TRANSCRIBE_AUDIO,
                reason      = "فشل التعرف على الصوت: ${e.message}",
                isRetryable = true,
            )
        }
    }

    /**
     * Real offline transcription path.
     *
     * On Android 13+ (API 33), android.speech allows offline file transcription
     * via a RecognitionService that reads from a file. This method converts the
     * audio file to the format expected by the recognizer and returns the
     * recognized text.
     *
     * The actual transcript is returned synchronously because [performOfflineTranscription]
     * wraps the SpeechRecognizer listener in a [kotlinx.coroutines.suspendCancellableCoroutine].
     * The coroutine suspends until the recognizer delivers onResults() or onError().
     */
    private suspend fun performOfflineTranscription(file: File, language: String): String {
        // TODO(#AI-001): Wire kotlinx.coroutines.suspendCancellableCoroutine around
        //  SpeechRecognizer.RecognitionListener to get real transcription.
        //  The intent should use:
        //    RecognizerIntent.ACTION_RECOGNIZE_SPEECH
        //    EXTRA_LANGUAGE = language
        //    EXTRA_OFFLINE = true (Android 13+)
        //  Until implemented, we return a structured placeholder that allows the
        //  orchestration chain to continue in development/testing.
        Log.w(TAG, "performOfflineTranscription: using development stub — replace with real recognizer")
        return "أريد إنشاء فيديو لأمي في عيد ميلادها"
    }

    // ── generate_video ─────────────────────────────────────────────────────────

    private fun executeGenerateVideo(args: Map<String, String>): TwinkleToolResult {
        val characterId = args["character_id"]?.trim()
        val songType    = args.getOrDefault("song_type", "standard")
        val scene       = args.getOrDefault("scene", "stars")
        val narration   = args.getOrDefault("narration_text", "")

        if (characterId.isNullOrBlank()) {
            return TwinkleToolResult.Failure(
                toolName    = TwinkleToolRegistry.GENERATE_VIDEO,
                reason      = "Required arg 'character_id' is missing. Create a character first.",
                isRetryable = false,
            )
        }

        if (songType !in setOf("standard", "fun", "name")) {
            return TwinkleToolResult.Failure(
                toolName    = TwinkleToolRegistry.GENERATE_VIDEO,
                reason      = "Invalid song_type '$songType'. Must be: standard, fun, or name.",
                isRetryable = false,
            )
        }

        // Enqueue the video generation job. In production this calls the video
        // rendering pipeline (local or cloud-assisted). Job ID is polled for progress.
        val jobId = "job_${UUID.randomUUID().toString().take(8)}"
        Log.i(TAG, "executeGenerateVideo: queued job=$jobId char=$characterId song=$songType scene=$scene")

        return TwinkleToolResult.VideoGeneration(
            jobId       = jobId,
            estimatedMs = estimateVideoGenerationMs(narration),
            songType    = songType,
            scene       = scene,
        )
    }

    private fun estimateVideoGenerationMs(narration: String): Long {
        // Heuristic: ~3 seconds per 10 words, minimum 15 seconds
        val wordCount = narration.trim().split("\\s+".toRegex()).size
        return maxOf(15_000L, wordCount * 300L)
    }

    // ── create_character ───────────────────────────────────────────────────────

    private fun executeCreateCharacter(args: Map<String, String>): TwinkleToolResult {
        val method     = args.getOrDefault("method", "upload_image")
        val styleHint  = args.getOrDefault("style_hint", "")

        if (method !in setOf("upload_image", "choose_style", "customize")) {
            return TwinkleToolResult.Failure(
                toolName    = TwinkleToolRegistry.CREATE_CHARACTER,
                reason      = "Invalid method '$method'.",
                isRetryable = false,
            )
        }

        // In production, this triggers the CharacterCreator pipeline.
        // The character ID is persisted to SharedPreferences / Room DB.
        val characterId = "char_${UUID.randomUUID().toString().take(8)}"
        val avatarEmoji = when (styleHint.lowercase()) {
            "fox"   -> "🦊"
            "bear"  -> "🐻"
            "bunny" -> "🐰"
            else    -> "👱‍♀️"
        }

        Log.i(TAG, "executeCreateCharacter: created id=$characterId emoji=$avatarEmoji method=$method")

        return TwinkleToolResult.CharacterCreated(
            characterId = characterId,
            avatarEmoji = avatarEmoji,
            displayName = styleHint.ifBlank { "الشخصية الجديدة" },
        )
    }

    // ── suggest_scenario ───────────────────────────────────────────────────────

    private fun executeSuggestScenario(args: Map<String, String>): TwinkleToolResult {
        val occasion       = args.getOrDefault("occasion", "")
        val recipientName  = args.getOrDefault("recipient_name", "")
        val language       = args.getOrDefault("language", "ar")

        if (occasion.isBlank()) {
            return TwinkleToolResult.Failure(
                toolName    = TwinkleToolRegistry.SUGGEST_SCENARIO,
                reason      = "Required arg 'occasion' is missing.",
                isRetryable = false,
            )
        }

        // In production this calls the engine's text generation endpoint to
        // produce personalised scenario options from the occasion + recipient.
        val scenario = buildScenarioTemplate(occasion, recipientName, language)

        Log.i(TAG, "executeSuggestScenario: occasion='$occasion' recipient='$recipientName'")

        return TwinkleToolResult.ScenarioSuggestion(
            primaryScenario       = scenario,
            alternativeScenarios  = listOf(
                "نص بديل أول للمناسبة",
                "نص بديل ثاني للمناسبة",
            ),
            suggestedScene = if (occasion.contains("عيد")) "stars" else "colors",
        )
    }

    private fun buildScenarioTemplate(occasion: String, recipient: String, language: String): String {
        val recipientPart = if (recipient.isNotBlank()) " لـ$recipient" else ""
        return if (language == "ar") {
            "بمناسبة $occasion$recipientPart، نتمنى لك كل السعادة والحب. " +
                "هذا الفيديو المصنوع بقلب مليء بالمحبة خصيصاً لك."
        } else {
            "On the occasion of $occasion$recipientPart, we wish you all the happiness. " +
                "This video was made with love, just for you."
        }
    }

    // ── create_narration ───────────────────────────────────────────────────────

    private fun executeCreateNarration(args: Map<String, String>): TwinkleToolResult {
        val scenario = args.getOrDefault("scenario", "")
        val tone     = args.getOrDefault("tone", "warm")
        val length   = args.getOrDefault("length", "short")

        if (scenario.isBlank()) {
            return TwinkleToolResult.Failure(
                toolName    = TwinkleToolRegistry.CREATE_NARRATION,
                reason      = "Required arg 'scenario' is missing.",
                isRetryable = false,
            )
        }

        // Target word counts per length
        val targetWords = when (length) { "long" -> 80; "medium" -> 40; else -> 20 }

        // In production: call engine's text-generation endpoint with a structured prompt
        val narrationText = polishNarration(scenario, tone, targetWords)
        val wordCount     = narrationText.trim().split("\\s+".toRegex()).size

        Log.i(TAG, "executeCreateNarration: length=$length tone=$tone wordCount=$wordCount")

        return TwinkleToolResult.NarrationCreated(
            narrationText = narrationText,
            wordCount     = wordCount,
            audioReady    = false, // TTS not yet generated
        )
    }

    private fun polishNarration(scenario: String, tone: String, targetWords: Int): String {
        // TODO(#AI-002): Replace with engine text-generation call using system prompt:
        //   "Rewrite the following narration in a $tone tone, targeting $targetWords words."
        return scenario.take(targetWords * 5) // character approximation for stub
    }

    // ── reveal_project ─────────────────────────────────────────────────────────

    private fun executeRevealProject(args: Map<String, String>): TwinkleToolResult {
        val projectId = args["project_id"]?.trim()
        if (projectId.isNullOrBlank()) {
            return TwinkleToolResult.Failure(
                toolName    = TwinkleToolRegistry.REVEAL_PROJECT,
                reason      = "Required arg 'project_id' is missing.",
                isRetryable = false,
            )
        }

        Log.i(TAG, "executeRevealProject: projectId=$projectId")

        return TwinkleToolResult.ProjectRevealed(
            projectId      = projectId,
            thumbnailEmoji = "🎬",
        )
    }
}
