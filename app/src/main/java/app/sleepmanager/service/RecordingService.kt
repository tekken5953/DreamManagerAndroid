package app.sleepmanager.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import app.sleepmanager.data.RecordingRepository
import app.sleepmanager.data.RecordingSession
import app.sleepmanager.data.RecordingEvent
import app.sleepmanager.data.RecordingGap
import java.util.UUID
import androidx.core.content.ContextCompat
import app.sleepmanager.MainActivity
import app.sleepmanager.R
import app.sleepmanager.audio.PcmCapture
import app.sleepmanager.audio.PcmFrame
import app.sleepmanager.audio.classifiedNoise
import app.sleepmanager.domain.audio.PCM_FRAME_DURATION_MS
import app.sleepmanager.domain.audio.PCM_FRAMES_PER_SECOND
import app.sleepmanager.domain.calibration.Calibration
import app.sleepmanager.domain.detection.UnclassifiedNoisePolicy
import app.sleepmanager.domain.session.PlaybackStatus
import app.sleepmanager.domain.session.SessionController
import app.sleepmanager.domain.session.SessionEvent
import app.sleepmanager.domain.session.SessionState
import app.sleepmanager.domain.session.RecordingMonitor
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

private const val CAPTURE_QUEUE_CAPACITY = 32
private const val CHECKPOINT_FRAMES = PCM_FRAMES_PER_SECOND * 10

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
                    val playback = intent.getStringExtra(PLAYBACK)
                    record(calibration, PlaybackStatus.entries.find { it.name == playback } ?: PlaybackStatus.UNAVAILABLE,
                        intent.getBooleanExtra(CLIPS, false))
                } catch (_: Exception) {
                    finishSession(false)
                }
            }
            STOP -> if (controller.dispatch(SessionEvent.Stop)) capture?.cancel() else if (processing == null) stopSelf()
            else -> if (processing == null) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun record(calibration: Calibration, playback: PlaybackStatus, clipsEnabled: Boolean) {
        frameCount.set(0)
        missingFrames.set(0)
        inferences.set(0)
        // 추론 지연으로 큐가 가득 차면 오래된 프레임을 제거하고 인덱스 차이로 누락 구간을 기록한다.
        val frames = Channel<PcmFrame>(CAPTURE_QUEUE_CAPACITY, BufferOverflow.DROP_OLDEST)
        val repository = RecordingRepository.get(applicationContext)
        val id = UUID.randomUUID().toString()
        val startedAt = System.currentTimeMillis()
        val startedElapsed = SystemClock.elapsedRealtime()
        val captureFailed = AtomicBoolean()
        processing = scope.launch(start = CoroutineStart.LAZY) {
            var created = false
            var completed = false
            var writer: ClipWriter? = null
            try {
                repository.cleanClips()
                repository.start(RecordingSession(id, "", startedAt,
                    p90Dbfs = calibration.p90Dbfs, inputRoute = calibration.inputRoute,
                    speechAnalysisEnabled = true, playbackAtStart = playback, clipsEnabled = clipsEnabled))
                created = true
                if (clipsEnabled) writer = ClipWriter(this, requireNotNull(repository.clipStorage), id)
                if (state.value == SessionState.Recording) {
                    capture = scope.launch(Dispatchers.IO) {
                        captureFrames(calibration, frames, startedElapsed, captureFailed)
                    }
                    capture?.invokeOnCompletion { frames.close() }
                } else {
                    frames.close()
                }
                withContext(Dispatchers.Default) {
                    processFrames(calibration, frames, repository, id, startedElapsed, writer)
                }
                completed = state.value == SessionState.Stopping && !captureFailed.get()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                completed = false
            } finally {
                finalizeRecording(repository, id, startedElapsed, created, completed, writer)
            }
        }
        // 즉시 완료되는 작업도 processing이 할당된 뒤 종료 처리되도록 한다.
        processing?.start()
    }

    private suspend fun captureFrames(
        calibration: Calibration,
        frames: Channel<PcmFrame>,
        startedElapsed: Long,
        captureFailed: AtomicBoolean,
    ) {
        try {
            val audioManager = getSystemService(AudioManager::class.java)
            var mediaPlaying = false
            PcmCapture().frames().collect { frame ->
                check(frame.inputRoute == calibration.inputRoute)
                val mode = audioManager.mode
                check(mode != AudioManager.MODE_IN_CALL && mode != AudioManager.MODE_IN_COMMUNICATION) {
                    "통화로 마이크 입력이 중단되었습니다."
                }
                if (requireNotNull(frame.index) % PCM_FRAMES_PER_SECOND == 0L) {
                    mediaPlaying = try {
                        audioManager.isMusicActive
                    } catch (_: RuntimeException) {
                        false
                    }
                }
                mutableMonitor.value = mutableMonitor.value.append(elapsedSince(startedElapsed), frame.dbfs)
                frames.send(frame.copy(mediaPlaying = mediaPlaying))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            captureFailed.set(true)
        } finally {
            frames.close()
        }
    }

    private suspend fun processFrames(
        calibration: Calibration,
        frames: Channel<PcmFrame>,
        repository: RecordingRepository,
        id: String,
        startedElapsed: Long,
        writer: ClipWriter?,
    ) {
        var expectedIndex = 0L
        frames.consumeAsFlow().onEach { frame ->
            val index = requireNotNull(frame.index)
            val gap = if (index > expectedIndex) RecordingGap(id, expectedIndex * PCM_FRAME_DURATION_MS, index * PCM_FRAME_DURATION_MS) else null
            missingFrames.addAndGet(index - expectedIndex)
            expectedIndex = index + 1
            val count = frameCount.incrementAndGet()
            if (gap != null || count % CHECKPOINT_FRAMES == 0L) {
                repository.checkpoint(id, elapsedSince(startedElapsed), count * PCM_FRAME_DURATION_MS, gap)
            }
        }.classifiedNoise(applicationContext, calibration, writer?.let { it::offer },
            unclassifiedPolicy = UnclassifiedNoisePolicy(calibration.p90Dbfs), excludeLongSpeech = true,
            onClipMissed = { writer?.recordMissedClip() }) { inferences.incrementAndGet() }
            .collect { result ->
                repository.save(
                    RecordingEvent(id, result.span.start * PCM_FRAME_DURATION_MS, result.span.endExclusive * PCM_FRAME_DURATION_MS,
                        result.type.name, result.peakDbfs, result.modelVersion, result.classificationScore),
                    elapsedSince(startedElapsed), validRecordingMs(),
                )
            }
    }

    private suspend fun finalizeRecording(
        repository: RecordingRepository,
        id: String,
        startedElapsed: Long,
        created: Boolean,
        completed: Boolean,
        writer: ClipWriter?,
    ) = withContext(NonCancellable) {
        // 코루틴이 취소되더라도 마이크 해제와 세션 저장을 완료한다.
        capture?.cancelAndJoin()
        capture = null
        var finished = completed
        try {
            val elapsed = elapsedSince(startedElapsed)
            val endedAt = System.currentTimeMillis()
            val missed = writer?.finish() ?: 0
            if (created) repository.finish(id, elapsed, validRecordingMs(), endedAt, finished, missed)
            if (created && finished) completedId.value = id
        } catch (_: Exception) {
            finished = false
            try {
                repository.recover()
            } catch (_: Exception) {
                // 저장소가 복구되면 다음 기록 조회에서 다시 정리한다.
            }
        } finally {
            processing = null
            finishSession(finished)
        }
    }

    private fun elapsedSince(startedElapsed: Long) = SystemClock.elapsedRealtime() - startedElapsed

    private fun validRecordingMs() = frameCount.get() * PCM_FRAME_DURATION_MS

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
        val stop = PendingIntent.getActivity(this, 2, Intent(this, MainActivity::class.java)
            .setAction(NOTIFICATION_STOP).putExtra(STOP_TOKEN, stopToken)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_CANCEL_CURRENT)
        val collapsed = RemoteViews(packageName, R.layout.notification_recording).apply {
            setOnClickPendingIntent(R.id.notification_stop, stop)
        }
        val expanded = RemoteViews(packageName, R.layout.notification_recording).apply {
            setViewVisibility(R.id.notification_stop, View.GONE)
        }
        val builder = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_microphone)
            .setContentTitle(getString(R.string.session_recording))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setStyle(Notification.DecoratedCustomViewStyle())
            .setCustomContentView(collapsed)
            .setCustomBigContentView(expanded)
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
        private const val START = "app.sleepmanager.START"
        private const val STOP = "app.sleepmanager.STOP"
        private const val NOTIFICATION_STOP = "app.sleepmanager.NOTIFICATION_STOP"
        private const val STOP_TOKEN = "stop_token"
        private var stopToken: String? = null
        private const val P90 = "p90"
        private const val ROUTE = "route"
        private const val PLAYBACK = "playback"
        private const val CLIPS = "clips"
        private val controller = SessionController()
        val state = controller.state
        private val completedId = MutableStateFlow<String?>(null)
        val completedSessionId = completedId.asStateFlow()
        private val mutableMonitor = MutableStateFlow(RecordingMonitor())
        val monitor = mutableMonitor.asStateFlow()

        fun start(context: Context, calibration: Calibration, playback: PlaybackStatus = PlaybackStatus.UNAVAILABLE,
            clipsEnabled: Boolean = false) {
            if (!controller.dispatch(SessionEvent.Start)) return
            stopToken = UUID.randomUUID().toString()
            completedId.value = null
            mutableMonitor.value = RecordingMonitor()
            try {
                ContextCompat.startForegroundService(context, Intent(context, RecordingService::class.java)
                    .setAction(START).putExtra(P90, calibration.p90Dbfs).putExtra(ROUTE, calibration.inputRoute)
                    .putExtra(PLAYBACK, playback.name).putExtra(CLIPS, clipsEnabled))
            } catch (_: RuntimeException) {
                controller.dispatch(SessionEvent.Fail)
            }
        }

        fun stopFromNotification(context: Context, intent: Intent): Boolean {
            if (intent.action != NOTIFICATION_STOP || stopToken == null ||
                intent.getStringExtra(STOP_TOKEN) != stopToken) return false
            stopToken = null
            stop(context)
            return true
        }

        fun dismissResult(id: String) {
            if (completedId.value == id && controller.dispatch(SessionEvent.DismissResult)) {
                completedId.value = null
                stopToken = null
            }
        }

        fun stop(context: Context) {
            if (state.value == SessionState.Recording) {
                val intent = Intent(context, RecordingService::class.java).setAction(STOP)
                try {
                    context.startService(intent)
                } catch (_: RuntimeException) {
                    // 중지 명령 전달에 실패하면 서비스 종료 경로에서 자원을 해제한다.
                    try {
                        context.stopService(intent)
                    } catch (_: RuntimeException) {
                        // 서비스 상태를 임의로 변경하지 않고 다시 중지할 수 있게 한다.
                    }
                }
            }
        }
    }
}
