package com.fullfocus.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.fullfocus.app.MainActivity
import com.fullfocus.app.R
import com.fullfocus.app.data.FullFocusRepository
import com.fullfocus.app.domain.FocusPolicyEngine
import com.fullfocus.app.domain.SoundSynthesisEngine
import com.fullfocus.app.model.AudioPlaybackState
import com.fullfocus.app.model.SoundMixConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Foreground Media Playback service providing hours of seamless multi-layer focus audio
 * (free mixing of Binaural/Isochronic waves, Brown Noise, Pink Noise, Rain, and Drone)
 * plus a minimalist synthesized Zen Pomodoro chime.
 */
class FocusAudioService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var audioJob: Job? = null
    private var timerJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val synthesisEngine = SoundSynthesisEngine(sampleRate = SAMPLE_RATE)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val mixJson = intent.getStringExtra(EXTRA_MIX_JSON)
                val mix = mixJson?.let { runCatching { json.decodeFromString<SoundMixConfig>(it) }.getOrNull() }
                    ?: _playbackState.value.mix
                val presetId = intent.getStringExtra(EXTRA_PRESET_ID) ?: _playbackState.value.activePresetId
                val presetName = intent.getStringExtra(EXTRA_PRESET_NAME) ?: _playbackState.value.activePresetName
                val durationMinutes = intent.getIntExtra(EXTRA_DURATION_MINUTES, _playbackState.value.durationMinutes)
                val volume = intent.getFloatExtra(EXTRA_VOLUME, _playbackState.value.masterVolume)
                startPlayback(mix, presetId, presetName, durationMinutes, volume)
            }
            ACTION_UPDATE_PARAMS -> {
                val mixJson = intent.getStringExtra(EXTRA_MIX_JSON)
                val mix = mixJson?.let { runCatching { json.decodeFromString<SoundMixConfig>(it) }.getOrNull() }
                    ?: _playbackState.value.mix
                val presetId = intent.getStringExtra(EXTRA_PRESET_ID) ?: _playbackState.value.activePresetId
                val presetName = intent.getStringExtra(EXTRA_PRESET_NAME) ?: _playbackState.value.activePresetName
                val volume = intent.getFloatExtra(EXTRA_VOLUME, _playbackState.value.masterVolume)
                val durationMinutes = intent.getIntExtra(EXTRA_DURATION_MINUTES, _playbackState.value.durationMinutes)

                val durationChanged = durationMinutes != _playbackState.value.durationMinutes
                val newRemaining = if (durationChanged) {
                    if (durationMinutes <= 0) 0L else durationMinutes * 60L
                } else {
                    _playbackState.value.remainingSeconds
                }

                _playbackState.value = _playbackState.value.copy(
                    mix = mix,
                    activePresetId = presetId,
                    activePresetName = presetName,
                    masterVolume = volume.coerceIn(0f, 1f),
                    durationMinutes = durationMinutes,
                    remainingSeconds = newRemaining
                )
                if (_playbackState.value.isPlaying) {
                    updateNotification()
                }
            }
            ACTION_STOP -> {
                stopPlaybackAndSelf()
            }
        }
        return START_STICKY
    }

    private fun startPlayback(
        mix: SoundMixConfig,
        presetId: String,
        presetName: String,
        durationMinutes: Int,
        volume: Float
    ) {
        val repo = FullFocusRepository.getInstance(applicationContext)
        repo.saveAudioState(
            mix = mix,
            presetId = presetId,
            durationMinutes = durationMinutes,
            volume = volume
        )

        val remainingSec = if (durationMinutes <= 0) 0L else durationMinutes * 60L
        _playbackState.value = AudioPlaybackState(
            isPlaying = true,
            activePresetId = presetId,
            activePresetName = presetName,
            mix = mix,
            durationMinutes = durationMinutes,
            remainingSeconds = remainingSec,
            masterVolume = volume.coerceIn(0f, 1f)
        )

        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            }
        )
        acquireWakeLock()

        if (audioJob?.isActive != true) {
            synthesisEngine.reset()
            audioJob = serviceScope.launch(Dispatchers.IO) {
                runAudioLoop()
            }
        }

        startCountdownTimer()
    }

    private fun runAudioLoop() {
        val minBufBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(FRAMES_PER_CHUNK * 4)

        val audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setBufferSizeInBytes(minBufBytes * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        val pcmBuffer = ShortArray(FRAMES_PER_CHUNK * 2)

        try {
            audioTrack.play()
            while (serviceScope.isActive && _playbackState.value.isPlaying) {
                val current = _playbackState.value
                synthesisEngine.fillStereoPcm16(
                    buffer = pcmBuffer,
                    mix = current.mix,
                    masterVolume = current.masterVolume
                )
                val written = audioTrack.write(pcmBuffer, 0, pcmBuffer.size, AudioTrack.WRITE_BLOCKING)
                if (written < 0) break
            }
        } catch (_: Throwable) {
            // Gracefully stop on audio output interruption
        } finally {
            runCatching {
                audioTrack.pause()
                audioTrack.flush()
                audioTrack.stop()
                audioTrack.release()
            }
        }
    }

    private fun startCountdownTimer() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (isActive && _playbackState.value.isPlaying) {
                delay(1_000L)
                val state = _playbackState.value
                if (state.durationMinutes > 0) {
                    val next = (state.remainingSeconds - 1L).coerceAtLeast(0L)
                    _playbackState.value = state.copy(remainingSeconds = next)
                    if (next == 0L) {
                        stopPlaybackAndSelf()
                        break
                    }
                    if (next % 30L == 0L) {
                        updateNotification()
                    }
                }
            }
        }
    }

    private fun stopPlaybackAndSelf() {
        _playbackState.value = _playbackState.value.copy(isPlaying = false, remainingSeconds = 0L)
        timerJob?.cancel()
        audioJob?.cancel()
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FullFocus::FocusAudioWakeLock").apply {
            setReferenceCounted(false)
            acquire(10 * 60 * 60 * 1000L)
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Ondas de Foco",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Reprodução contínua de faixas de áudio e ondas binaurais para foco"
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val state = _playbackState.value
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FocusAudioService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val timeText = if (state.durationMinutes <= 0) {
            "Mixagem contínua (∞)"
        } else {
            "Restam ${FocusPolicyEngine.formatDurationMs(state.remainingSeconds * 1000L)}"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_focus_notification)
            .setContentTitle(state.activePresetName)
            .setContentText(timeText)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .addAction(0, "Parar", stopIntent)
            .build()
    }

    private fun updateNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIFICATION_ID, buildNotification())
    }

    override fun onDestroy() {
        _playbackState.value = _playbackState.value.copy(isPlaying = false)
        timerJob?.cancel()
        audioJob?.cancel()
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val SAMPLE_RATE = 44100
        private const val FRAMES_PER_CHUNK = 2048
        private const val CHANNEL_ID = "fullfocus_audio_channel"
        private const val NOTIFICATION_ID = 4001

        const val ACTION_START = "com.fullfocus.app.action.AUDIO_START"
        const val ACTION_STOP = "com.fullfocus.app.action.AUDIO_STOP"
        const val ACTION_UPDATE_PARAMS = "com.fullfocus.app.action.AUDIO_UPDATE"

        const val EXTRA_MIX_JSON = "extra_mix_json"
        const val EXTRA_PRESET_ID = "extra_preset_id"
        const val EXTRA_PRESET_NAME = "extra_preset_name"
        const val EXTRA_DURATION_MINUTES = "extra_duration_minutes"
        const val EXTRA_VOLUME = "extra_volume"

        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        private val chimeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private val _playbackState = MutableStateFlow(AudioPlaybackState())
        val playbackState: StateFlow<AudioPlaybackState> = _playbackState.asStateFlow()

        fun start(
            context: Context,
            mix: SoundMixConfig,
            presetId: String,
            presetName: String,
            durationMinutes: Int,
            volume: Float
        ) {
            val intent = Intent(context, FocusAudioService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MIX_JSON, json.encodeToString(mix))
                putExtra(EXTRA_PRESET_ID, presetId)
                putExtra(EXTRA_PRESET_NAME, presetName)
                putExtra(EXTRA_DURATION_MINUTES, durationMinutes)
                putExtra(EXTRA_VOLUME, volume)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun updateParams(
            context: Context,
            mix: SoundMixConfig,
            presetId: String,
            presetName: String,
            durationMinutes: Int,
            volume: Float
        ) {
            val prev = _playbackState.value
            val nextRemaining = if (durationMinutes != prev.durationMinutes) {
                if (durationMinutes <= 0) 0L else durationMinutes * 60L
            } else {
                prev.remainingSeconds
            }
            _playbackState.value = prev.copy(
                mix = mix,
                activePresetId = presetId,
                activePresetName = presetName,
                durationMinutes = durationMinutes,
                remainingSeconds = nextRemaining,
                masterVolume = volume.coerceIn(0f, 1f)
            )
            if (prev.isPlaying) {
                val intent = Intent(context, FocusAudioService::class.java).apply {
                    action = ACTION_UPDATE_PARAMS
                    putExtra(EXTRA_MIX_JSON, json.encodeToString(mix))
                    putExtra(EXTRA_PRESET_ID, presetId)
                    putExtra(EXTRA_PRESET_NAME, presetName)
                    putExtra(EXTRA_DURATION_MINUTES, durationMinutes)
                    putExtra(EXTRA_VOLUME, volume)
                }
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            _playbackState.value = _playbackState.value.copy(isPlaying = false, remainingSeconds = 0L)
            val intent = Intent(context, FocusAudioService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }

        /**
         * Plays a gentle, synthesized Zen singing-bowl bell when a Pomodoro or Focus session ends.
         */
        fun playZenChime(volume: Float = 0.6f) {
            chimeScope.launch {
                val pcm = SoundSynthesisEngine.generateZenBellPcm16(
                    sampleRate = SAMPLE_RATE,
                    durationSeconds = 2.4,
                    volume = volume
                )
                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(pcm.size * 2)

                val track = runCatching {
                    AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(SAMPLE_RATE)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(minBuf)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build()
                }.getOrNull() ?: return@launch

                try {
                    track.write(pcm, 0, pcm.size)
                    track.play()
                    delay(2_500L)
                } finally {
                    runCatching {
                        track.stop()
                        track.release()
                    }
                }
            }
        }
    }
}
