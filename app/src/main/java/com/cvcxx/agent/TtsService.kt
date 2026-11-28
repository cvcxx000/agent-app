package com.cvcxx.agent

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.Locale
import java.util.UUID

class TtsService : Service(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending = ""
    private var pendingSpeed = 1.0f

    override fun onCreate() {
        super.onCreate()
        createChannel()
        tts = TextToSpeech(this, this)
    }

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        if (ready) {
            val lang = tts?.setLanguage(Locale.CHINA)
            if (lang == TextToSpeech.LANG_MISSING_DATA || lang == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale.US)
            }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            })
            if (pending.isNotBlank()) speakNow(pending)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            tts?.stop()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        val text = intent?.getStringExtra(EXTRA_TEXT).orEmpty().trim()
        val speed = intent?.getFloatExtra(EXTRA_SPEED, 1.0f) ?: 1.0f
        startForeground(NOTIF_ID, notification("准备朗读…"))
        if (text.isNotBlank()) {
            pending = text
            pendingSpeed = speed
            if (ready) speakNow(text) else updateNotification("正在初始化语音…")
        }
        return START_NOT_STICKY
    }

    private fun speakNow(text: String) {
        updateNotification(text.take(60))
        tts?.setSpeechRate(pendingSpeed.coerceIn(0.5f, 2.0f))
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        pending = ""
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL, "语音朗读", NotificationManager.IMPORTANCE_LOW)
            channel.description = "后台朗读文字"
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun notification(text: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, TtsService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_tts)
            .setContentTitle("正在朗读")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(0, "停止", stop)
            .build()
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, notification(text))
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "com.cvcxx.agent.STOP_TTS"
        private const val EXTRA_TEXT = "text"
        private const val EXTRA_SPEED = "speed"
        private const val CHANNEL = "agent_tts"
        private const val NOTIF_ID = 1001

        fun speak(context: Context, text: String, speed: Float) {
            val intent = Intent(context, TtsService::class.java)
                .putExtra(EXTRA_TEXT, text)
                .putExtra(EXTRA_SPEED, speed)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.startService(Intent(context, TtsService::class.java).setAction(ACTION_STOP))
        }
    }
}
