package com.retune432.app.service

import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.retune432.app.R
import com.retune432.app.Retune432App
import com.retune432.app.util.AudioConverter
import com.retune432.app.util.ConversionResult
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ConversionState(
    val isRunning: Boolean = false,
    val totalFiles: Int = 0,
    val completedFiles: Int = 0,
    val currentFile: String = "",
    val results: List<ConversionResult> = emptyList()
) {
    val progress: Float
        get() = if (totalFiles > 0) completedFiles.toFloat() / totalFiles else 0f

    val successCount: Int get() = results.count { it.status == ConversionResult.Status.SUCCESS }
    val skippedCount: Int get() = results.count { it.status == ConversionResult.Status.SKIPPED }
    val failedCount: Int get() = results.count { it.status == ConversionResult.Status.FAILED }
}

class ConversionService : Service() {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    companion object {
        private const val NOTIFICATION_ID = 1
        private const val ACTION_START = "com.retune432.app.START_CONVERSION"
        private const val ACTION_CANCEL = "com.retune432.app.CANCEL_CONVERSION"
        private const val EXTRA_URIS = "uris"

        private val _state = MutableStateFlow(ConversionState())
        val state: StateFlow<ConversionState> = _state.asStateFlow()

        fun start(context: Context, uris: List<Uri>) {
            val intent = Intent(context, ConversionService::class.java).apply {
                action = ACTION_START
                putParcelableArrayListExtra(EXTRA_URIS, ArrayList(uris))
            }
            context.startForegroundService(intent)
        }

        fun cancel(context: Context) {
            val intent = Intent(context, ConversionService::class.java).apply {
                action = ACTION_CANCEL
            }
            context.startService(intent)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val uris = intent.getParcelableArrayListExtra<Uri>(EXTRA_URIS) ?: emptyList()
                if (uris.isNotEmpty()) {
                    startForeground(NOTIFICATION_ID, buildNotification("Starting..."))
                    startConversion(uris)
                }
            }
            ACTION_CANCEL -> {
                scope.coroutineContext.cancelChildren()
                _state.value = _state.value.copy(isRunning = false)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun startConversion(uris: List<Uri>) {
        _state.value = ConversionState(
            isRunning = true,
            totalFiles = uris.size,
            results = emptyList()
        )

        scope.launch {
            val results = mutableListOf<ConversionResult>()

            for ((index, uri) in uris.withIndex()) {
                if (!isActive) break

                val fileName = AudioConverter.getFileName(this@ConversionService, uri) ?: "file ${index + 1}"
                _state.value = _state.value.copy(
                    currentFile = fileName,
                    completedFiles = index
                )
                updateNotification("Converting ${index + 1}/${uris.size}: $fileName")

                val result = AudioConverter.convert(this@ConversionService, uri)
                results.add(result)
                _state.value = _state.value.copy(
                    completedFiles = index + 1,
                    results = results.toList()
                )
            }

            _state.value = _state.value.copy(
                isRunning = false,
                currentFile = ""
            )
            updateNotification("Done — ${results.count { it.status == ConversionResult.Status.SUCCESS }} converted")
            stopForeground(STOP_FOREGROUND_DETACH)
            stopSelf()
        }
    }

    private fun buildNotification(text: String): Notification {
        return NotificationCompat.Builder(this, Retune432App.CHANNEL_ID)
            .setContentTitle("Retune432")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_music_note)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun updateNotification(text: String) {
        val notification = buildNotification(text)
        val manager = getSystemService(android.app.NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, notification)
    }
}
