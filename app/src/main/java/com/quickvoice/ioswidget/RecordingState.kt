package com.quickvoice.ioswidget

import android.content.Context

object RecordingState {
    @Volatile
    var isRecording: Boolean = false
        private set

    fun setRecording(context: Context, recording: Boolean) {
        isRecording = recording
        VoiceWidgetProvider.updateAllWidgets(context)
    }

    fun isCurrentlyRecording(): Boolean = isRecording
}
