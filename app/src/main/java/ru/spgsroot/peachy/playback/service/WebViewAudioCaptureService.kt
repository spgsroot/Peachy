package ru.spgsroot.peachy.playback.service

import android.Manifest
import android.annotation.SuppressLint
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
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.annotation.RequiresPermission
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.spgsroot.peachy.MainActivity
import ru.spgsroot.peachy.R
import ru.spgsroot.peachy.domain.dsp.AudioAnalyzer
import ru.spgsroot.peachy.domain.dsp.HapticInputRouter
import ru.spgsroot.peachy.domain.dsp.HapticSource
import javax.inject.Inject

@AndroidEntryPoint
class WebViewAudioCaptureService : Service() {

    @Inject
    lateinit var audioAnalyzer: AudioAnalyzer

    @Inject
    lateinit var hapticInputRouter: HapticInputRouter

    @Inject
    @ApplicationContext
    lateinit var appContext: Context

    // Service lifecycle, projection callbacks and completion all run on main. Only the
    // recorder crosses threads; each worker has its own lease, even during rapid restarts.
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var captureJob: Job? = null
    private var activeLease: CaptureLease? = null
    private var activeMediaProjection: MediaProjection? = null
    private var mediaProjectionCallback: MediaProjection.Callback? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CAPTURE) {
            try {
                ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), foregroundServiceType())
                startCapture(intent, startId)
            } catch (failure: SecurityException) {
                // The user can revoke capture consent between the activity result and service start.
                Log.w(TAG, "Audio capture permission no longer available", failure)
                finishCapture(startId)
            }
        } else {
            finishCapture(startId)
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopCapture()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startCapture(intent: Intent, startId: Int) {
        stopCapture()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            Log.w(TAG, "AudioPlaybackCapture requires Android 10+")
            finishCapture(startId)
            return
        }

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        val data = intent.mediaProjectionData()
        if (resultCode == 0 || data == null || !hapticInputRouter.acquire(HapticSource.WEBVIEW)) {
            finishCapture(startId)
            return
        }

        val manager = appContext.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = manager.getMediaProjection(resultCode, data)
        if (projection == null) {
            Log.w(TAG, "MediaProjectionManager returned null projection")
            finishCapture(startId)
            return
        }

        val lease = CaptureLease()
        val callback = object : MediaProjection.Callback() {
            override fun onStop() {
                // unregisterCallback cannot retract an onStop already queued on the looper.
                if (activeLease === lease) finishCapture(startId)
            }
        }
        activeLease = lease
        activeMediaProjection = projection
        mediaProjectionCallback = callback
        projection.registerCallback(callback, Handler(Looper.getMainLooper()))
        captureJob = serviceScope.launch {
            try {
                withContext(Dispatchers.IO) { runCaptureLoop(projection, lease) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: RuntimeException) {
                Log.e(TAG, "Unable to record playback audio", failure)
            } finally {
                if (activeLease === lease) finishCapture(startId)
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    @SuppressLint("MissingPermission")
    private suspend fun runCaptureLoop(mediaProjection: MediaProjection, lease: CaptureLease) {
        val record = buildAudioRecord(mediaProjection)
        try {
            check(record.state == AudioRecord.STATE_INITIALIZED) { "AudioRecord is not initialized" }
            val samples = ShortArray(bufferSizeBytes() / BYTES_PER_SAMPLE)
            if (!currentCoroutineContext().isActive) return
            record.startRecording()
            check(record.recordingState == AudioRecord.RECORDSTATE_RECORDING) { "AudioRecord did not start" }
            if (!lease.attach { runCatching { record.stop() } }) return
            while (currentCoroutineContext().isActive) {
                val read = record.read(samples, 0, samples.size)
                if (read < 0) {
                    if (currentCoroutineContext().isActive) Log.e(TAG, "AudioRecord read failed: $read")
                    break
                }
                if (read > 0) {
                    val amplitude = audioAnalyzer.analyze(samples, sampleCount = read)
                    lease.emitIfOpen { hapticInputRouter.emit(HapticSource.WEBVIEW, amplitude) }
                }
            }
        } finally {
            lease.close()
            record.release()
        }
    }

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun buildAudioRecord(mediaProjection: MediaProjection): AudioRecord {
        val playbackCaptureConfig = AudioPlaybackCaptureConfiguration.Builder(mediaProjection)
            // Do not restrict capture to appContext.applicationInfo.uid here.
            // Android WebView audio is commonly produced by a sandboxed WebView renderer process
            // with an isolated UID (for example com.huawei.webview:sandboxed_process0), so
            // addMatchingUid(app uid) filters out the very audio we need for WebView haptics.
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .build()

        val audioFormat = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .build()

        return AudioRecord.Builder()
            .setAudioPlaybackCaptureConfig(playbackCaptureConfig)
            .setAudioFormat(audioFormat)
            .setBufferSizeInBytes(bufferSizeBytes())
            .build()
    }

    private fun finishCapture(startId: Int) {
        stopCapture()
        if (stopSelfResult(startId)) stopForeground(Service.STOP_FOREGROUND_REMOVE)
    }

    private fun stopCapture() {
        val lease = activeLease
        activeLease = null
        captureJob?.cancel()
        captureJob = null
        lease?.close()
        val projection = activeMediaProjection
        val callback = mediaProjectionCallback
        activeMediaProjection = null
        mediaProjectionCallback = null
        if (projection != null && callback != null) {
            runCatching { projection.unregisterCallback(callback) }
        }
        runCatching { projection?.stop() }
        hapticInputRouter.release(HapticSource.WEBVIEW)
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "WebView audio capture",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Captures WebView playback audio for haptic analysis"
        }
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, WebViewAudioCaptureService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("WebView audio capture")
            .setContentText("Analyzing WebView playback for haptics")
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .addAction(R.drawable.ic_launcher_foreground, "Stop", stopIntent)
            .build()
    }

    private fun foregroundServiceType(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
    } else {
        0
    }

    private fun bufferSizeBytes(): Int {
        val minBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        return if (minBuffer > 0) minBuffer.coerceAtLeast(DEFAULT_BUFFER_SIZE_BYTES) else DEFAULT_BUFFER_SIZE_BYTES
    }

    private fun Intent.mediaProjectionData(): Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
    } else {
        @Suppress("DEPRECATION")
        getParcelableExtra(EXTRA_RESULT_DATA)
    }

    companion object {
        private const val CHANNEL_ID = "webview_audio_capture_channel"
        private const val TAG = "WebViewCaptureService"
        private const val NOTIFICATION_ID = 2
        private const val SAMPLE_RATE = 44_100
        private const val BYTES_PER_SAMPLE = 2
        private const val DEFAULT_BUFFER_SIZE_BYTES = 4096
        private const val ACTION_CAPTURE = "ru.spgsroot.peachy.playback.service.action.WEBVIEW_CAPTURE"
        private const val ACTION_STOP = "ru.spgsroot.peachy.playback.service.action.WEBVIEW_CAPTURE_STOP"
        private const val EXTRA_RESULT_CODE = "ru.spgsroot.peachy.playback.service.extra.RESULT_CODE"
        private const val EXTRA_RESULT_DATA = "ru.spgsroot.peachy.playback.service.extra.RESULT_DATA"

        fun captureIntent(context: Context, resultCode: Int, data: Intent): Intent =
            Intent(context, WebViewAudioCaptureService::class.java).apply {
                action = ACTION_CAPTURE
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }

        fun stopIntent(context: Context): Intent =
            Intent(context, WebViewAudioCaptureService::class.java).apply {
                action = ACTION_STOP
            }
    }
}
