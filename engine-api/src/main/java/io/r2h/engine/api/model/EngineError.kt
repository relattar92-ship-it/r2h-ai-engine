package io.r2h.engine.api.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * Describes a terminal failure for a generation request.
 * Delivered via [io.r2h.engine.api.IR2hGenerateCallback.onError].
 *
 * Callers must switch on [code] to implement recovery; [message] is for
 * human-readable diagnostics and logging only. The engine guarantees [message]
 * never contains prompt text, response text, or any user-generated content.
 *
 * @param code    Machine-readable failure category. Never null.
 * @param message Human-readable description for diagnostics. Never logged to
 *                telemetry with user content. Safe to display in developer tools
 *                but do not show directly in end-user UI without sanitisation.
 */
@Parcelize
data class EngineError(
    val code: ErrorCode,
    val message: String,
) : Parcelable
