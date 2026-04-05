package io.r2h.engine

import android.app.Notification
import android.app.PendingIntent
import android.content.Intent
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import io.r2h.engine.core.CallerValidatorPort
import io.r2h.engine.core.EngineServiceImpl
import io.r2h.engine.core.InferenceEventSink
import io.r2h.engine.core.ModelResolverPort
import io.r2h.engine.model.ModelRepository
import io.r2h.engine.security.CallerValidator
import io.r2h.engine.security.ValidationResult
import io.r2h.engine.telemetry.EngineLogger
import io.r2h.engine.telemetry.EngineLoggerAdapter

private const val TAG = "EngineService"
private const val NOTIFICATION_ID = 1001

class EngineService : LifecycleService() {

    private val serviceImpl: EngineServiceImpl by lazy { buildServiceImpl() }

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "EngineService created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            startForeground(NOTIFICATION_ID, buildNotification())
            Log.i(TAG, "EngineService started in foreground (startId=$startId)")
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to enter foreground mode", t)
            stopSelf()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent): IBinder {
        super.onBind(intent)
        Log.i(TAG, "Client binding to EngineService")
        return serviceImpl
    }

    override fun onUnbind(intent: Intent?): Boolean {
        Log.i(TAG, "Last client unbound from EngineService")
        return false
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        Log.w(TAG, "Task removed for UI process; engine process/service may continue")
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        Log.i(TAG, "EngineService destroyed")
        super.onDestroy()
    }

    private fun buildServiceImpl(): EngineServiceImpl {
        val callerValidator = CallerValidator(applicationContext)
        val modelRepository = ModelRepository(applicationContext)
        val logger = EngineLogger(applicationContext, lifecycleScope)
        val loggerAdapter = EngineLoggerAdapter(logger)

        val callerValidatorPort = CallerValidatorPort { uid ->
            callerValidator.validate(uid) is ValidationResult.Allowed
        }

        val modelResolverPort = ModelResolverPort { modelId ->
            modelRepository.resolveValidatedPath(modelId)
        }

        val eventSink = object : InferenceEventSink {
            override fun onQueueFull(callerUid: Int) =
                loggerAdapter.onQueueFull(callerUid)

            override fun onSecurityRejection(callerUid: Int, reason: String) =
                loggerAdapter.onSecurityRejection(callerUid, reason)

            override fun onModelLoaded(modelId: String, durationMs: Long) =
                loggerAdapter.onModelLoaded(modelId, durationMs)

            override fun onModelLoadFailed(modelId: String, reason: String) =
                loggerAdapter.onModelLoadFailed(modelId, reason)

            override fun onInferenceCompleted(
                modelId: String,
                callerUid: Int,
                promptTokenCount: Int,
                generatedTokenCount: Int,
                firstTokenMs: Long,
                totalMs: Long,
                finishReason: String,
            ) = loggerAdapter.onInferenceCompleted(
                modelId,
                callerUid,
                promptTokenCount,
                generatedTokenCount,
                firstTokenMs,
                totalMs,
                finishReason,
            )
        }

        return EngineServiceImpl(
            scope = lifecycleScope,
            callerValidator = callerValidatorPort,
            eventSink = eventSink,
            modelResolver = modelResolverPort,
            modelInfoSource = { modelRepository.listModels() },
        )
    }

    private fun buildNotification(): Notification {
        val tapIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text_idle))
            .setSmallIcon(R.drawable.ic_engine_status)
            .setContentIntent(tapIntent)
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }
}