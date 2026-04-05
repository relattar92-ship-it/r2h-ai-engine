package io.r2h.engine.core

/**
 * Port interface for caller authorisation. Implemented by the `:security` module
 * and injected into [EngineServiceImpl] by the `:app` module at service start.
 *
 * Keeps `:engine-core` decoupled from `:security` while allowing the security
 * policy to be swapped or mocked in tests without touching engine-core.
 */
fun interface CallerValidatorPort {
    /**
     * Returns `true` if the caller identified by [callerUid] is authorised to
     * submit requests to the engine. Called on a Binder thread; must not block.
     */
    fun isAuthorized(callerUid: Int): Boolean
}
