package com.quickvoice.ioswidget

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.net.Uri
import android.os.Environment
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Log
import androidx.core.app.NotificationCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class VoiceRecorderService : Service() {

    companion object {
        private const val TAG = "VoiceRecorderService"
        private const val CHANNEL_ID = "quick_voice_silent_channel"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.quickvoice.ioswidget.ACTION_START"
        const val ACTION_STOP = "com.quickvoice.ioswidget.ACTION_STOP"
        const val ACTION_TOGGLE = "com.quickvoice.ioswidget.ACTION_TOGGLE"

        fun startRecording(context: Context) {
            val intent = Intent(context, VoiceRecorderService::class.java).apply {
                action = ACTION_START
            }
            context.startForegroundService(intent)
        }

        fun stopRecording(context: Context) {
            val intent = Intent(context, VoiceRecorderService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private var mediaRecorder: MediaRecorder? = null
    private var outputUri: Uri? = null
    private var outputPfd: ParcelFileDescriptor? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> beginRecording()
            ACTION_STOP -> finishRecordingAndStop()
            ACTION_TOGGLE -> {
                if (RecordingState.isCurrentlyRecording()) {
                    finishRecordingAndStop()
                } else {
                    beginRecording()
                }
            }
            else -> {
                if (!RecordingState.isRecording) {
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun beginRecording() {
        if (mediaRecorder != null) {
            return
        }

        ensureSilentChannel()
        val notification = buildSilentNotification()
        startForeground(
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        )

        try {
            val timestamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
            val fileName = "Voice_$timestamp.m4a"

            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
                put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_RECORDINGS)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }

            val resolver = contentResolver
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Failed to create MediaStore entry")

            val pfd = resolver.openFileDescriptor(uri, "w")
                ?: throw IllegalStateException("Failed to open file descriptor")

            val recorder = MediaRecorder(this).apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(128000)
                setOutputFile(pfd.fileDescriptor)
                prepare()
                start()
            }

            outputUri = uri
            outputPfd = pfd
            mediaRecorder = recorder
            RecordingState.setRecording(this, true)
        } catch (e: Exception) {
            Log.e(TAG, "Error starting recording", e)
            cleanupRecorder(deletePending = true)
            RecordingState.setRecording(this, false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun finishRecordingAndStop() {
        cleanupRecorder(deletePending = false)
        RecordingState.setRecording(this, false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun cleanupRecorder(deletePending: Boolean) {
        try {
            mediaRecorder?.apply {
                try {
                    stop()
                } catch (_: RuntimeException) {
                    // Recording was too short or failed to start
                }
                reset()
                release()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing MediaRecorder", e)
        } finally {
            mediaRecorder = null
        }

        try {
            outputPfd?.close()
        } catch (_: Exception) {
        } finally {
            outputPfd = null
        }

        val uri = outputUri
        outputUri = null
        if (uri != null) {
            try {
                if (deletePending) {
                    contentResolver.delete(uri, null, null)
                } else {
                    val doneValues = ContentValues().apply {
                        put(MediaStore.Audio.Media.IS_PENDING, 0)
                    }
                    contentResolver.update(uri, doneValues, null, null)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error finalizing MediaStore entry", e)
            }
        }
    }

    private fun ensureSilentChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Background Recording",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Required by Android while recording"
                setSound(null, null)
                enableLights(false)
                enableVibration(false)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildSilentNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_mic)
            .setContentTitle("")
            .setContentText("")
            .setSilent(true)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    override fun onDestroy() {
        if (mediaRecorder != null) {
            cleanupRecorder(deletePending = false)
            RecordingState.setRecording(this, false)
        }
        super.onDestroy()
    }
}
