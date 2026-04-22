package com.r2h.twinklevoice

import android.app.Application
import android.util.Log

private const val TAG = "TwinkleVoiceApp"

/**
 * Application class for R2H-TwinkleVoice.
 *
 * Minimal on purpose: the engine session and tool executor are created lazily
 * inside [com.r2h.twinklevoice.orchestration.TwinkleOrchestrationViewModel]
 * when the ViewModel is first instantiated. There is no app-level singleton
 * for the engine connection — each ViewModel owns its session lifecycle.
 *
 * This class exists to:
 *  1. Be declared in AndroidManifest so Android knows the correct Application class.
 *  2. Provide a central place for future global initialisation (crash reporting,
 *     analytics opt-out, etc.) without coupling screens to the Application directly.
 */
class TwinkleVoiceApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "TwinkleVoice starting — process ${android.os.Process.myPid()}")
    }
}
