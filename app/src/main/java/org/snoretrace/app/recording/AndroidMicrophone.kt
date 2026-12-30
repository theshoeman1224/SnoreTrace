package org.snoretrace.app.recording

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import org.snoretrace.app.domain.EndReason
import org.snoretrace.app.domain.Microphone
import org.snoretrace.app.domain.SAMPLE_RATE_HZ

class AndroidMicrophone(private val context: Context, private val limitMs: Long) : Microphone {
    private val power = context.getSystemService(PowerManager::class.java)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val lock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SnoreTrace:Recording")
    private lateinit var input: AudioRecord
    private val created = SystemClock.elapsedRealtime()

    override fun start() {
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            throw SecurityException()
        }
        check(RecordingService.notificationsEnabled(notifications))
        val channel = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minimum = AudioRecord.getMinBufferSize(SAMPLE_RATE_HZ, channel, encoding)
        check(minimum > 0)
        // Allow two seconds of native buffering for scheduling and checkpoint writes.
        input = AudioRecord(
            MediaRecorder.AudioSource.MIC, SAMPLE_RATE_HZ, channel, encoding,
            maxOf(minimum, SAMPLE_RATE_HZ * 2 * 2)
        )
        check(input.state == AudioRecord.STATE_INITIALIZED)
        lock.acquire(limitMs + 30_000)
        input.startRecording()
        check(input.recordingState == AudioRecord.RECORDSTATE_RECORDING)
    }

    override fun problem(): EndReason? {
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return EndReason.Permission
        }
        if (!RecordingService.notificationsEnabled(notifications) ||
            (SystemClock.elapsedRealtime() - created >= 3000 &&
                notifications.activeNotifications.none { it.id == RecordingService.NOTIFICATION_ID })
        ) return EndReason.Notification
        if (audio.isMicrophoneMute || input.recordingState != AudioRecord.RECORDSTATE_RECORDING ||
            (Build.VERSION.SDK_INT >= 29 && input.activeRecordingConfiguration?.isClientSilenced == true)
        ) return EndReason.Microphone
        return null
    }

    override fun read(samples: ShortArray) =
        input.read(samples, 0, samples.size, AudioRecord.READ_NON_BLOCKING)

    override fun close() {
        try {
            if (::input.isInitialized) {
                try {
                    if (input.recordingState == AudioRecord.RECORDSTATE_RECORDING) input.stop()
                } finally {
                    input.release()
                }
            }
        } finally {
            if (lock.isHeld) lock.release()
        }
    }
}
