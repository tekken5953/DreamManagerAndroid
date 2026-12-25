package app.yourdreamandroid.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import app.yourdreamandroid.data.RecordingRepository
import app.yourdreamandroid.data.RecordingSession
import app.yourdreamandroid.data.RecordingEvent
import app.yourdreamandroid.data.RecordingGap
import java.util.UUID
import androidx.core.content.ContextCompat
import app.yourdreamandroid.MainActivity
import app.yourdreamandroid.R
import app.yourdreamandroid.audio.PcmCapture
import app.yourdreamandroid.audio.PcmFrame
import app.yourdreamandroid.audio.classifiedNoise
import app.yourdreamandroid.domain.calibration.Calibration
import app.yourdreamandroid.domain.session.SessionController
import app.yourdreamandroid.domain.session.SessionEvent
import app.yourdreamandroid.domain.session.SessionState
import app.yourdreamandroid.domain.session.RecordingMonitor
import java.io.FileDescriptor
import java.io.PrintWriter
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class RecordingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var capture: Job? = null
    private var processing: Job? = null
    private val frameCount = AtomicLong()
    private val missingFrames = AtomicLong()
    private val inferences = AtomicLong()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            START -> if (processing == null && state.value == SessionState.Recording) {
                try {
                    val notification = notification()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        startForeground(ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
                    } else {
                        startForeground(ID, notification)
                    }
                    val calibration = requireNotNull(Calibration.from(
                        intent.getDoubleExtra(P90, Double.NaN), intent.getStringExtra(ROUTE).orEmpty(),
                    ))
                    record(calibration)
                } catch (_: Exception) {
                    finishSession(false)
                }
            }
            STOP -> if (controller.dispatch(SessionEvent.Stop)) capture?.cancel() else if (processing == null) stopSelf()
            else -> if (processing == null) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun record(calibration: Calibration) {
        frameCount.set(0)
        missingFrames.set(0)
        inferences.set(0)
        val frames = Channel<PcmFrame>(32, BufferOverflow.DROP_OLDEST)
        val repository = RecordingRepository.get(applicationContext)
        val id = UUID.randomUUID().toString()
        val startedAt = System.currentTimeMillis()
        val startedElapsed = SystemClock.elapsedRealtime()
        val captureFailed = AtomicBoolean()
        processing = scope.launch {
            var created = false
            var completed = false
            try {
                repository.start(RecordingSession(id, "", startedAt,
                    p90Dbfs = calibration.p90Dbfs, inputRoute = calibration.inputRoute))
                created = true
                if (state.value == SessionState.Recording) {
                    capture = scope.launch(Dispatchers.IO) {
                        try {
                            val audioManager = getSystemService(AudioManager::class.java)
                            PcmCapture().frames().collect { frame ->
                                check(frame.inputRoute == calibration.inputRoute)
                                val mode = audioManager.mode
                                check(mode != AudioManager.MODE_IN_CALL && mode != AudioManager.MODE_IN_COMMUNICATION) {
                                    "통화로 마이크 입력이 중단되었습니다."
                                }
                                mutableMonitor.value = mutableMonitor.value.append(
                                    SystemClock.elapsedRealtime() - startedElapsed, frame.dbfs,
                                )
                                frames.send(frame)
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            captureFailed.set(true)
                        } finally {
                            frames.close()
                        }
                    }
                    capture?.invokeOnCompletion { frames.close() }
                } else {
                    frames.close()
                }
                var expectedIndex = 0L
                frames.consumeAsFlow().onEach { frame ->
                    val index = requireNotNull(frame.index)
                    val gap = if (index > expectedIndex) RecordingGap(id, expectedIndex * 100, index * 100) else null
                    missingFrames.addAndGet(index - expectedIndex)
                    expectedIndex = index + 1
                    val count = frameCount.incrementAndGet()
                    if (gap != null || count % 100 == 0L) {
                        repository.checkpoint(id, SystemClock.elapsedRealtime() - startedElapsed, count * 100, gap)
                    }
                }.classifiedNoise(applicationContext, calibration) { inferences.incrementAndGet() }
                    .collect { result ->
                        repository.save(RecordingEvent(id, result.span.start * 100, result.span.endExclusive * 100,
                            result.type.name, result.peakDbfs, result.modelVersion, result.snoringScore),
                            SystemClock.elapsedRealtime() - startedElapsed, frameCount.get() * 100)
                    }
                completed = state.value == SessionState.Stopping && !captureFailed.get()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                completed = false
            } finally {
                withContext(NonCancellable) {
                    capture?.cancelAndJoin()
                    capture = null
                    try {
                        if (created) repository.finish(id, SystemClock.elapsedRealtime() - startedElapsed,
                            frameCount.get() * 100, System.currentTimeMillis(), completed)
                        if (created && completed) completedId.value = id
                    } catch (_: Exception) {
                        completed = false
                        try {
                            repository.recover()
                        } catch (_: Exception) {
                            // 저장소가 복구되면 다음 기록 조회에서 다시 정리한다.
                        }
                    } finally {
                        processing = null
                        finishSession(completed)
                    }
                }
            }
        }
    }

    private fun finishSession(completed: Boolean) {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        controller.dispatch(if (completed) SessionEvent.Complete else SessionEvent.Fail)
        mutableMonitor.value = RecordingMonitor()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun notification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.session_notification_channel), NotificationManager.IMPORTANCE_LOW)
        )
        val immutable = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP), immutable)
        val stop = PendingIntent.getService(this, 2, Intent(this, RecordingService::class.java).setAction(STOP), immutable)
        val builder = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_microphone)
            .setContentTitle(getString(R.string.session_recording))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(Notification.Action.Builder(null, getString(R.string.session_stop), stop).build())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }
        return builder.build()
    }

    override fun dump(fd: FileDescriptor, writer: PrintWriter, args: Array<out String>) {
        writer.println("frames=${frameCount.get()} missing=${missingFrames.get()} inferences=${inferences.get()}")
    }

    companion object {
        private const val CHANNEL = "recording"
        private const val ID = 12
        private const val START = "app.yourdreamandroid.START"
        private const val STOP = "app.yourdreamandroid.STOP"
        private const val P90 = "p90"
        private const val ROUTE = "route"
        private val controller = SessionController()
        val state = controller.state
        private val completedId = MutableStateFlow<String?>(null)
        val completedSessionId = completedId.asStateFlow()
        private val mutableMonitor = MutableStateFlow(RecordingMonitor())
        val monitor = mutableMonitor.asStateFlow()

        fun start(context: Context, calibration: Calibration) {
            if (!controller.dispatch(SessionEvent.Start)) return
            completedId.value = null
            mutableMonitor.value = RecordingMonitor()
            try {
                ContextCompat.startForegroundService(context, Intent(context, RecordingService::class.java)
                    .setAction(START).putExtra(P90, calibration.p90Dbfs).putExtra(ROUTE, calibration.inputRoute))
            } catch (_: RuntimeException) {
                controller.dispatch(SessionEvent.Fail)
            }
        }

        fun stop(context: Context) {
            if (state.value == SessionState.Recording) {
                context.startService(Intent(context, RecordingService::class.java).setAction(STOP))
            }
        }
    }
}
