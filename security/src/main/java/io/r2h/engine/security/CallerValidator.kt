package io.r2h.engine.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Binder
import android.util.Log

private const val TAG = "CallerValidator"

/**
 * Validates that an IPC caller is authorised to use the engine.
 *
 * Current implementation validates only that the calling UID is resolvable to a
 * package name and that the package holds the required binding permission.
 * Full signature verification is a TODO pending key provisioning decisions.
 *
 * This class is called from Binder threads in [io.r2h.engine.core.EngineServiceImpl].
 * All methods must be thread-safe and must complete quickly (no I/O, no blocking calls).
 *
 * @param context Application context for PackageManager access.
 */
class CallerValidator(private val context: Context) {

    /**
     * Returns [ValidationResult.Allowed] if the calling UID is authorised to submit
     * inference requests, or [ValidationResult.Denied] with a rejection reason otherwise.
     *
     * Must be called from a Binder thread — [Binder.getCallingUid] returns the correct
     * UID only while executing on the thread that received the IPC call.
     *
     * TODO(#security-001): Implement full allowlist check using UID→package→certificate
     *   comparison against the engine's own signing certificate.
     */
    fun validate(callingUid: Int): ValidationResult {
        if (callingUid == android.os.Process.myUid()) {
            // Self-calls from the engine process (e.g., from MainActivity) are always allowed.
            return ValidationResult.Allowed
        }

        val packages = resolvePackagesForUid(callingUid)
        if (packages.isEmpty()) {
            Log.w(TAG, "Rejected UID $callingUid: no packages resolved")
            return ValidationResult.Denied("UID_NOT_RESOLVABLE")
        }

        // TODO(#security-001): Compare the first package's signing certificate against
        //   the engine's own certificate to enforce signature-level binding without
        //   relying solely on the manifest permission declaration.
        Log.d(TAG, "Caller UID $callingUid resolved to packages: $packages [stub validation]")
        return ValidationResult.Allowed
    }

    private fun resolvePackagesForUid(uid: Int): List<String> {
        return try {
            context.packageManager.getPackagesForUid(uid)?.toList() ?: emptyList()
        } catch (e: Exception) {
            Log.e(TAG, "PackageManager lookup failed for UID $uid", e)
            emptyList()
        }
    }
}

/**
 * Result of a caller validation check.
 */
sealed interface ValidationResult {

    /** The caller is authorised. */
    data object Allowed : ValidationResult

    /**
     * The caller is not authorised.
     *
     * @param reason Machine-readable rejection reason. Must not contain the
     *               caller's package name or any user-identifiable information.
     */
    data class Denied(val reason: String) : ValidationResult
}
