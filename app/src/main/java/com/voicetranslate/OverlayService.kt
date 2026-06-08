package com.voicetranslate

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var overlayView: View
    private lateinit var subtitleText: TextView

    private var speechHelper: SpeechHelper? = null
    private var translatorHelper: TranslatorHelper? = null
    private var ttsHelper: TtsHelper? = null

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var translateJob: Job? = null
    private var clearJob: Job? = null
    private var lastSpoken = ""

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val sourceLang = intent?.getStringExtra(EXTRA_SOURCE_LANG) ?: "en"
        val targetLang = intent?.getStringExtra(EXTRA_TARGET_LANG) ?: "ja"

        showForegroundNotification()
        setupOverlay()
        beginTranslationSession(sourceLang, targetLang)

        return START_NOT_STICKY
    }

    private fun showForegroundNotification() {
        val channelId = "voice_translate"
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(channelId) == null) {
            manager.createNotificationChannel(
                NotificationChannel(channelId, "Voice Translate", NotificationManager.IMPORTANCE_LOW)
            )
        }

        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, OverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Voice Translate Active")
            .setContentText("Listening and translating…")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_media_pause, "Stop", stopIntent)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun setupOverlay() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        overlayView = LayoutInflater.from(this).inflate(R.layout.overlay_subtitle, null)
        subtitleText = overlayView.findViewById(R.id.subtitle_text)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = 120
        }

        windowManager.addView(overlayView, params)
        overlayView.visibility = View.INVISIBLE
    }

    private fun beginTranslationSession(sourceLang: String, targetLang: String) {
        translatorHelper = TranslatorHelper(sourceLang, targetLang)
        ttsHelper = TtsHelper(this, targetLang)

        serviceScope.launch {
            if (!SpeechRecognizer.isRecognitionAvailable(this@OverlayService)) {
                showSubtitle("Speech recognition not available on this device")
                return@launch
            }

            try {
                showSubtitle("Downloading translation model…")
                translatorHelper!!.downloadModelIfNeeded()
                showSubtitle("Ready — start speaking")

                speechHelper = SpeechHelper(
                    context = this@OverlayService,
                    languageCode = sourceLang,
                    onPartial = { text -> translateDebounced(text, speak = false) },
                    onFinal = { text -> translateDebounced(text, speak = true) }
                )
                speechHelper!!.start()

            } catch (e: Exception) {
                showSubtitle("Error: ${e.message}")
            }
        }
    }

    // Debounce: 300 ms for partials, immediate for final results
    private fun translateDebounced(text: String, speak: Boolean) {
        translateJob?.cancel()
        translateJob = serviceScope.launch {
            if (!speak) delay(300)
            try {
                val translated = translatorHelper?.translate(text) ?: return@launch
                showSubtitle(translated)

                if (speak && translated != lastSpoken) {
                    lastSpoken = translated
                    ttsHelper?.speak(translated)
                }

                clearJob?.cancel()
                clearJob = serviceScope.launch {
                    delay(4000)
                    showSubtitle("")
                }
            } catch (_: CancellationException) {
                // Job was cancelled by a newer result — normal
            } catch (_: Exception) {}
        }
    }

    private fun showSubtitle(text: String) {
        subtitleText.text = text
        overlayView.visibility = if (text.isEmpty()) View.INVISIBLE else View.VISIBLE
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        speechHelper?.stop()
        ttsHelper?.shutdown()
        translatorHelper?.close()
        if (::overlayView.isInitialized) {
            try { windowManager.removeView(overlayView) } catch (_: Exception) {}
        }
    }

    companion object {
        const val EXTRA_SOURCE_LANG = "source_lang"
        const val EXTRA_TARGET_LANG = "target_lang"
        const val ACTION_STOP = "ACTION_STOP"
        private const val NOTIF_ID = 1
    }
}
