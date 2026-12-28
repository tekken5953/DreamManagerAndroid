package app.sleepmanager.service

import app.sleepmanager.audio.NoiseClip
import app.sleepmanager.audio.MAX_DEFERRED_CLIPS
import app.sleepmanager.audio.encodeClip
import app.sleepmanager.data.ClipStorage
import app.sleepmanager.domain.audio.PCM_FRAME_DURATION_MS
import app.sleepmanager.domain.detection.ClipSelector
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel

internal class ClipWriter(scope: CoroutineScope, private val storage: ClipStorage, private val id: String) {
    private val queue = Channel<NoiseClip>(MAX_DEFERRED_CLIPS + 2)
    private val missed = AtomicInteger()
    private val worker = scope.launch(Dispatchers.IO) {
        val selector = ClipSelector()
        for (clip in queue) {
            selector.consider(clip.event) { old ->
                val span = clip.event.span
                try {
                    storage.store(id, span.start * PCM_FRAME_DURATION_MS, span.endExclusive * PCM_FRAME_DURATION_MS,
                        clip.audio.start * PCM_FRAME_DURATION_MS, clip.audio.endExclusive * PCM_FRAME_DURATION_MS,
                        old?.start?.times(PCM_FRAME_DURATION_MS), old?.endExclusive?.times(PCM_FRAME_DURATION_MS)) {
                        encodeClip(clip.samples, it)
                    }
                    true
                } catch (_: Exception) {
                    missed.incrementAndGet()
                    currentCoroutineContext().ensureActive()
                    false
                }
            }
        }
    }

    fun offer(clip: NoiseClip) {
        if (!queue.trySend(clip).isSuccess) missed.incrementAndGet()
    }

    fun recordMissedClip() {
        missed.incrementAndGet()
    }

    suspend fun finish(): Int {
        queue.close()
        if (withTimeoutOrNull(5_000) { worker.join() } == null) worker.cancelAndJoin()
        while (queue.tryReceive().isSuccess) missed.incrementAndGet()
        return missed.get()
    }
}
