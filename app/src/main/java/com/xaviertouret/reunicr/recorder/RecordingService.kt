package com.xaviertouret.reunicr.recorder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.xaviertouret.reunicr.AppState
import com.xaviertouret.reunicr.MainActivity
import com.xaviertouret.reunicr.R
import com.xaviertouret.reunicr.data.Reunion
import com.xaviertouret.reunicr.data.RecordingState
import com.xaviertouret.reunicr.data.TranscriptSegment
import java.io.File

class RecordingService : Service() {

    private lateinit var handler: Handler
    private var recorder: MediaRecorder? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var audioFile: File? = null
    private var mediaPlayer: MediaPlayer? = null
    private var reunionId: String? = null
    private var startEpochMs: Long = 0
    private var shouldListen = false
    private var modeFichier = false
    private var dureeAudioMs: Long = 0

    private val restartRunnable = Runnable {
        if (shouldListen) startListening()
    }

    private val ticker = object : Runnable {
        override fun run() {
            AppState.recordingState = AppState.recordingState.copy(
                elapsedMs = System.currentTimeMillis() - startEpochMs
            )
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        AppState.init(applicationContext)
        handler = Handler(Looper.getMainLooper())
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startRecording(intent.getStringExtra(EXTRA_REUNION_ID))
            ACTION_TRANSCRIBE_FILE -> startFileTranscription(
                intent.getStringExtra(EXTRA_REUNION_ID),
                intent.getStringExtra(EXTRA_AUDIO_PATH)
            )
            ACTION_STOP -> stopRecording()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        releaseResources()
        super.onDestroy()
    }

    private fun startRecording(id: String?) {
        if (AppState.recordingState.active) return
        val reunion = id?.let { AppState.reunion(it) } ?: return
        modeFichier = false
        reunionId = reunion.id
        startEpochMs = System.currentTimeMillis()
        startForeground(NOTIFICATION_ID, buildNotification(reunion.title))
        AppState.recordingState = RecordingState(
            active = true,
            reunionId = reunion.id,
            currentSpeakerId = reunion.speakers.firstOrNull()?.id
        )
        startAudio(reunion)
        startTranscription()
        handler.post(ticker)
    }

    private fun startAudio(reunion: Reunion) {
        val file = File(AppState.storage.recordingsDir, "${reunion.id}.m4a")
        audioFile = file
        val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
        mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        mediaRecorder.setAudioEncodingBitRate(64000)
        mediaRecorder.setAudioSamplingRate(44100)
        mediaRecorder.setOutputFile(file.absolutePath)
        mediaRecorder.prepare()
        mediaRecorder.start()
        recorder = mediaRecorder
        reunion.audioFilePath = file.absolutePath
        AppState.upsertReunion(reunion)
    }

    private fun startFileTranscription(id: String?, audioPath: String?) {
        if (AppState.recordingState.active) return
        val reunion = id?.let { AppState.reunion(it) } ?: return
        if (audioPath.isNullOrBlank() || !File(audioPath).exists()) {
            AppState.recordingState = AppState.recordingState.copy(
                error = "Fichier audio introuvable."
            )
            return
        }
        modeFichier = true
        reunionId = reunion.id
        startEpochMs = System.currentTimeMillis()
        startForeground(NOTIFICATION_ID, buildNotification(reunion.title))
        AppState.recordingState = RecordingState(active = true, reunionId = reunion.id)
        startAudioPlayback(audioPath)
        if (!AppState.recordingState.active) return
        startTranscription()
        handler.post(ticker)
    }

    private fun startAudioPlayback(audioPath: String) {
        val player = MediaPlayer()
        try {
            player.setDataSource(audioPath)
            player.setOnCompletionListener { stopRecording() }
            player.prepare()
            dureeAudioMs = player.duration.toLong()
            player.start()
            mediaPlayer = player
        } catch (e: Exception) {
            player.release()
            val message = "Lecture audio impossible : ${e.message}"
            stopRecording()
            AppState.recordingState = AppState.recordingState.copy(error = message)
        }
    }

    private fun startTranscription() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            AppState.recordingState = AppState.recordingState.copy(
                error = "Reconnaissance vocale non disponible sur cet appareil."
            )
            return
        }
        shouldListen = true
        val recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit

            override fun onPartialResults(partialResults: Bundle) {
                val text = partialResults
                    .getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                AppState.recordingState = AppState.recordingState.copy(partialText = text)
            }

            override fun onResults(results: Bundle) {
                val text = results
                    .getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                if (!text.isNullOrBlank()) addSegment(text)
                AppState.recordingState = AppState.recordingState.copy(partialText = "")
                scheduleRestart(300)
            }

            override fun onError(error: Int) {
                val message: String? = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_CLIENT -> null
                    SpeechRecognizer.ERROR_AUDIO -> "Erreur audio du moteur de reconnaissance."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permission microphone refusée."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Reconnaissance réseau indisponible : la transcription locale n'est pas supportée par ce moteur."
                    SpeechRecognizer.ERROR_SERVER, SpeechRecognizer.ERROR_SERVER_DISCONNECTED,
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_TOO_MANY_REQUESTS ->
                        "Service de reconnaissance indisponible hors ligne."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> null
                    else -> "Erreur de reconnaissance (code $error)."
                }
                if (message != null) {
                    AppState.recordingState = AppState.recordingState.copy(
                        error = message,
                        partialText = ""
                    )
                }
                scheduleRestart(if (error == SpeechRecognizer.ERROR_NO_MATCH) 300 else 1500)
            }
        })
        startListening()
    }

    private fun startListening() {
        if (!shouldListen) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            AppState.recordingState = AppState.recordingState.copy(
                error = "Impossible de démarrer la transcription : ${e.message}"
            )
        }
    }

    private fun scheduleRestart(delayMs: Long) {
        handler.removeCallbacks(restartRunnable)
        handler.postDelayed(restartRunnable, delayMs)
    }

    private fun addSegment(text: String) {
        val reunion = reunionId?.let { AppState.reunion(it) } ?: return
        reunion.segments.add(
            TranscriptSegment(
                speakerId = AppState.recordingState.currentSpeakerId,
                text = text,
                timestampMs = System.currentTimeMillis() - startEpochMs
            )
        )
        AppState.upsertReunion(reunion)
    }

    private fun stopRecording() {
        releaseResources()
        val id = reunionId
        reunionId = null
        if (id != null) {
            val reunion = AppState.reunion(id)
            if (reunion != null) {
                reunion.durationMs = if (modeFichier) {
                    dureeAudioMs
                } else {
                    System.currentTimeMillis() - startEpochMs
                }
                if (!modeFichier) {
                    val file = audioFile
                    if (file != null && file.exists() && file.length() > 0L) {
                        reunion.audioFilePath = file.absolutePath
                    } else {
                        file?.delete()
                        reunion.audioFilePath = null
                    }
                }
                AppState.upsertReunion(reunion)
            }
        }
        audioFile = null
        modeFichier = false
        dureeAudioMs = 0
        AppState.recordingState = RecordingState()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun releaseResources() {
        shouldListen = false
        if (::handler.isInitialized) {
            handler.removeCallbacksAndMessages(null)
        }
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }

    private fun buildNotification(title: String): Notification {
        val channelId = "enregistrement"
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(channelId, "Enregistrement en cours", NotificationManager.IMPORTANCE_LOW)
        channel.setShowBadge(false)
        manager.createNotificationChannel(channel)
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, RecordingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_mic)
            .setContentTitle("Enregistrement en cours")
            .setContentText(title.ifBlank { "Réunion" })
            .setContentIntent(openIntent)
            .addAction(R.drawable.ic_mic, "Arrêter", stopIntent)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val ACTION_START = "action_start"
        private const val ACTION_STOP = "action_stop"
        private const val ACTION_TRANSCRIBE_FILE = "action_transcribe_file"
        private const val EXTRA_REUNION_ID = "reunion_id"
        private const val EXTRA_AUDIO_PATH = "audio_path"
        private const val NOTIFICATION_ID = 1001

        fun start(context: Context, reunionId: String) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, RecordingService::class.java)
                    .setAction(ACTION_START)
                    .putExtra(EXTRA_REUNION_ID, reunionId)
            )
        }

        fun transcrireFichier(context: Context, reunionId: String, audioPath: String) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, RecordingService::class.java)
                    .setAction(ACTION_TRANSCRIBE_FILE)
                    .putExtra(EXTRA_REUNION_ID, reunionId)
                    .putExtra(EXTRA_AUDIO_PATH, audioPath)
            )
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, RecordingService::class.java).setAction(ACTION_STOP)
            )
        }
    }
}
