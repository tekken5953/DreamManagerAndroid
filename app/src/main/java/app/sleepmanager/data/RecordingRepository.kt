package app.sleepmanager.data

import android.content.Context
import java.io.File
import kotlinx.coroutines.CancellationException
import androidx.room.withTransaction
import app.sleepmanager.domain.session.StatisticsPeriod
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

internal class RecordingRepository(
    private val database: RecordingDatabase,
    private val processId: String = currentProcess,
    val clipStorage: ClipStorage? = null,
) {
    private val dao = database.recordings()
    private val lifecycleLock = Mutex()
    private var activeId: String? = null

    // 현재 프로세스에서 녹음 중인 세션을 보호하면서 중단된 세션을 복구한다.
    suspend fun recover() {
        lifecycleLock.withLock {
            database.withTransaction {
                dao.recover(processId, activeId)
                dao.numberCompletedClips()
            }
        }
        cleanClips()
    }

    suspend fun cleanClips() {
        try {
            clipStorage?.clean()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // 파일 정리 실패는 다음 조회에서 재시도하고 세션 조회는 계속한다.
        }
    }

    suspend fun start(session: RecordingSession) = lifecycleLock.withLock {
        check(activeId == null)
        database.withTransaction {
            dao.recover(processId, null)
            dao.numberCompletedClips()
            check(dao.insertSession(session.copy(processId = processId)) != -1L)
        }
        activeId = session.id
    }

    suspend fun checkpoint(id: String, elapsed: Long, valid: Long, gap: RecordingGap? = null) = database.withTransaction {
        gap?.let { dao.insertGap(it) }
        dao.checkpoint(id, elapsed, valid)
    }

    suspend fun save(event: RecordingEvent, elapsed: Long, valid: Long) = database.withTransaction {
        dao.insertEvent(event)
        dao.checkpoint(event.sessionId, elapsed, valid)
    }

    suspend fun finish(id: String, elapsed: Long, valid: Long, end: Long, completed: Boolean, missed: Int = 0) {
        lifecycleLock.withLock {
            try {
                database.withTransaction {
                    if (missed > 0) dao.setMissedClips(id, missed)
                    dao.finish(id, elapsed, valid, end, if (completed) RecordingStatus.COMPLETED else RecordingStatus.ERROR)
                    dao.numberCompletedClips()
                }
            } finally {
                if (activeId == id) activeId = null
            }
        }
        cleanClips()
    }

    fun sessions() = dao.sessions().onStart { recover() }
    fun statisticsRecords(
        period: StatisticsPeriod,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
    ) = period.range.epochRange(zone).let { current ->
        val previous = period.comparisonRange(today).epochRange(zone)
        dao.statisticsRecords(current.startMs, current.endMs, previous.startMs, previous.endMs)
            .onStart { recover() }
            .map { it.toStatisticsRecords() }
    }
    fun detail(id: String) = dao.detail(id).onStart { recover() }
    fun events(id: String) = dao.events(id)
    fun gaps(id: String) = dao.gaps(id)
    suspend fun delete(id: String): Int {
        val deleted = dao.delete(id)
        if (deleted > 0) cleanClips()
        return deleted
    }

    companion object {
        private val currentProcess = UUID.randomUUID().toString()
        @Volatile private var instance: RecordingRepository? = null
        fun get(context: Context): RecordingRepository = instance ?: synchronized(this) {
            instance ?: run {
                val database = RecordingDatabase.get(context)
                val storage = ClipStorage(database, File(context.applicationContext.noBackupFilesDir, "clips"))
                RecordingRepository(database, clipStorage = storage).also { instance = it }
            }
        }
    }
}
