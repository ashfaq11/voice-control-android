package com.voicecontrol.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/** Listens all the time (foreground service) and hands each phrase to the parser. */
class VoiceListenerService : Service() {

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var running = false
    private lateinit var actions: PhoneActions

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(
            NOTIF_ID, buildNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
        )
        actions = PhoneActions(applicationContext)
        if (!running) {
            running = true
            VoiceState.setListening(true)
            startListening()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        main.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        recognizer = null
        VoiceState.setListening(false)
        super.onDestroy()
    }

    private fun startListening() {
        if (!running) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            VoiceState.setResult("No speech recognizer on this phone")
            stopSelf()
            return
        }
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).also {
            it.setRecognitionListener(listener)
            it.startListening(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3),
            )
        }
    }

    private fun restart(delayMs: Long = 300) {
        main.postDelayed({ startListening() }, delayMs)
    }

    private val listener = object : RecognitionListener {
        override fun onResults(results: Bundle) {
            val phrases = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) ?: emptyList()
            handle(phrases)
            restart()
        }

        override fun onError(error: Int) {
            // Silence and "no match" are normal while idle; busy needs a longer pause.
            restart(if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1500 else 300)
        }

        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onPartialResults(partialResults: Bundle?) = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun handle(phrases: List<String>) {
        if (phrases.isEmpty()) return
        VoiceState.setHeard(phrases.first())
        // The recognizer returns alternatives; take the first one that is a command.
        val cmd = phrases.firstNotNullOfOrNull { CommandParser.parse(it) }
        if (cmd == null) {
            VoiceState.setResult("Not a command")
            return
        }
        VoiceState.setResult(execute(cmd))
    }

    private fun execute(cmd: Command): String = try {
        when (cmd) {
            Command.VolumeUp -> { actions.volume(true); "Volume up" }
            Command.VolumeDown -> { actions.volume(false); "Volume down" }
            Command.Mute -> { actions.mute(true); "Muted" }
            Command.Unmute -> { actions.mute(false); "Unmuted" }
            is Command.Flashlight ->
                if (actions.flashlight(cmd.on)) (if (cmd.on) "Flashlight on" else "Flashlight off") else "No flashlight"
            is Command.Dial -> { actions.dial(cmd.number); "Dialer opened" }
            Command.OpenWifiPanel -> { actions.openWifiPanel(); "Wi-Fi panel" }
            Command.OpenBluetoothSettings -> { actions.openBluetoothSettings(); "Bluetooth settings" }
            else -> PhoneControlService.instance?.run(cmd)
                ?: "Turn on the accessibility service first"
        }
    } catch (e: Exception) {
        "Failed: ${e.message}"
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Voice control", NotificationManager.IMPORTANCE_LOW),
        )
        val stop = android.app.PendingIntent.getService(
            this, 0,
            Intent(this, VoiceListenerService::class.java).setAction(ACTION_STOP),
            android.app.PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL)
            .setContentTitle("Voice Control is listening")
            .setContentText("Say a command, e.g. \"go home\"")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .addAction(Notification.Action.Builder(null, "Stop", stop).build())
            .setOngoing(true)
            .build()
    }

    companion object {
        const val ACTION_STOP = "com.voicecontrol.app.STOP"
        private const val CHANNEL = "voice"
        private const val NOTIF_ID = 1
    }
}
