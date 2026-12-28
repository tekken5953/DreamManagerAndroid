package app.sleepmanager.domain.detection

internal data class CandidateSettings(
    val entryFrames: Int = 2,
    val exitFrames: Int = 5,
    val preRollFrames: Int = 10,
    val windowFrames: Int = 30,
    val overlapFrames: Int = 10,
) {
    init {
        require(entryFrames > 0 && exitFrames > 0)
        require(preRollFrames in 0 until windowFrames)
        require(overlapFrames in 0 until windowFrames)
    }
}

internal data class FrameSpan(val start: Long, val endExclusive: Long)

internal sealed interface NoiseCandidateEvent {
    data class Window(
        val candidateStart: Long,
        val audio: FrameSpan,
        val newAudio: FrameSpan,
        val samples: ShortArray,
        val mediaPlaying: Boolean = false,
    ) : NoiseCandidateEvent

    data class Completed(val span: FrameSpan, val peakDbfs: Double) : NoiseCandidateEvent
    data class Progress(val endFrame: Long, val missingFrames: Long = 0, val routeChanged: Boolean = false) : NoiseCandidateEvent
}

/** 한 스트림의 100ms 프레임을 시간순으로 처리하며 원본 PCM은 저장하지 않는다. */
internal class NoiseCandidateExtractor(
    private val entryDbfs: Double,
    private val exitDbfs: Double,
    private val settings: CandidateSettings = CandidateSettings(),
) {
    private data class Frame(val index: Long, val dbfs: Double, val samples: ShortArray, val mediaPlaying: Boolean)

    // 진입이 확정되기 전 연속 초과 프레임과 프리롤을 함께 보존한다.
    private val historyLimit = Math.addExact(settings.preRollFrames, settings.entryFrames - 1)
    private val history = ArrayDeque<Frame>()
    private var consecutiveEntry = 0
    private var previousIndex: Long? = null
    private var sampleCount: Int? = null
    private var active: ActiveCandidate? = null

    init {
        require(entryDbfs.isFinite() && exitDbfs.isFinite() && exitDbfs < entryDbfs)
    }

    internal val bufferedFrameCount: Int
        get() = history.size + (active?.bufferedFrameCount ?: 0)

    internal val isIdle: Boolean get() = active == null && consecutiveEntry == 0

    /** 버퍼에 넘긴 샘플 배열은 호출부에서 수정하거나 재사용하지 않는다. */
    fun accept(index: Long, dbfs: Double, samples: ShortArray, mediaPlaying: Boolean = false): List<NoiseCandidateEvent> = buildList {
        require(index in 0 until Long.MAX_VALUE && dbfs.isFinite())
        require(samples.isNotEmpty() && (sampleCount == null || sampleCount == samples.size))
        previousIndex?.let {
            require(index > it)
            // 누락 프레임을 사이에 둔 소리는 하나의 후보로 연결하지 않는다.
            if (index != it + 1) addAll(finish())
        }
        previousIndex = index
        sampleCount = samples.size
        val frame = Frame(index, dbfs, samples, mediaPlaying)
        val candidate = active
        if (candidate == null) {
            considerEntry(frame, this)
        } else if (candidate.shouldFinishAfter(frame, this)) {
            addAll(finishCandidate())
        }

        if (historyLimit > 0) {
            if (history.size == historyLimit) history.removeFirst()
            history.addLast(frame)
        }
    }

    private fun considerEntry(frame: Frame, events: MutableList<NoiseCandidateEvent>) {
        consecutiveEntry = if (frame.dbfs > entryDbfs) consecutiveEntry + 1 else 0
        if (consecutiveEntry == settings.entryFrames) {
            val opened = ActiveCandidate(frame.index - settings.entryFrames + 1)
            active = opened
            history.forEach { opened.append(it, events) }
            opened.append(frame, events)
        }
    }

    /** 정상 종료나 일시 정지에 호출한다. 다음 프레임은 새 구간에서 처리한다. */
    fun finish(): List<NoiseCandidateEvent> {
        history.clear()
        return finishCandidate()
    }

    private fun finishCandidate(): List<NoiseCandidateEvent> {
        consecutiveEntry = 0
        val candidate = active ?: return emptyList()
        active = null
        return candidate.finish()
    }

    private inner class ActiveCandidate(private val start: Long) {
        private val window = ArrayDeque<Frame>()
        private val trailing = ArrayDeque<Frame>()
        private var coveredUntil = start
        private var endExclusive = start
        private var peakDbfs = Double.NEGATIVE_INFINITY

        val bufferedFrameCount: Int get() = window.size + trailing.size

        fun shouldFinishAfter(frame: Frame, events: MutableList<NoiseCandidateEvent>): Boolean {
            if (frame.dbfs < exitDbfs) {
                // 종료가 확정될 때까지 낮은 프레임을 보류하고, 짧은 공백인 경우에만 합친다.
                trailing.addLast(frame)
                return trailing.size == settings.exitFrames
            }
            while (trailing.isNotEmpty()) append(trailing.removeFirst(), events)
            append(frame, events)
            return false
        }

        fun append(frame: Frame, events: MutableList<NoiseCandidateEvent>) {
            window.addLast(frame)
            endExclusive = frame.index + 1
            if (frame.index >= start) peakDbfs = maxOf(peakDbfs, frame.dbfs)
            if (window.size == settings.windowFrames) {
                emitWindow(events)
                repeat(settings.windowFrames - settings.overlapFrames) { window.removeFirst() }
            }
        }

        fun finish(): List<NoiseCandidateEvent> = buildList {
            if (endExclusive > coveredUntil) emitWindow(this)
            add(NoiseCandidateEvent.Completed(FrameSpan(start, endExclusive), peakDbfs))
        }

        private fun emitWindow(events: MutableList<NoiseCandidateEvent>) {
            val first = window.first().index
            val count = window.first().samples.size
            val pcm = ShortArray(Math.multiplyExact(window.size, count))
            window.forEachIndexed { i, frame -> frame.samples.copyInto(pcm, i * count) }
            events.add(
                NoiseCandidateEvent.Window(
                    candidateStart = start,
                    audio = FrameSpan(first, endExclusive),
                    // 문맥을 위한 프리롤과 이전 창의 겹침은 새 구간에 포함하지 않는다.
                    newAudio = FrameSpan(maxOf(first, coveredUntil), endExclusive),
                    samples = pcm,
                    mediaPlaying = window.any { it.index >= coveredUntil && it.mediaPlaying },
                ),
            )
            coveredUntil = endExclusive
        }
    }
}
