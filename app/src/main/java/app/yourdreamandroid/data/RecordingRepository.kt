package app.yourdreamandroid.data

import android.content.Context
import androidx.room.withTransaction
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

internal class RecordingRepository(
    private val database: RecordingDatabase,
    private val processId: String = currentProcess,
) {
    private val dao = database.recordings()
    private val lifecycleLock = Mutex()
    private var activeId: String? = null

    // 현재 프로세스에서 녹음 중인 세션을 보호하면서 중단된 세션을 복구한다.
    suspend fun recover() = lifecycleLock.withLock { dao.recover(processId, activeId) }

    suspend fun start(session: RecordingSession) = lifecycleLock.withLock {
        check(activeId == null)
        database.withTransaction {
            dao.recover(processId, null)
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

    suspend fun finish(id: String, elapsed: Long, valid: Long, end: Long, completed: Boolean) = lifecycleLock.withLock {
        try {
            dao.finish(id, elapsed, valid, end, if (completed) RecordingStatus.COMPLETED else RecordingStatus.ERROR)
        } finally {
            if (activeId == id) activeId = null
        }
    }

    fun sessions() = dao.sessions().onStart { recover() }
    fun detail(id: String) = dao.detail(id).onStart { recover() }
    fun events(id: String) = dao.events(id)
    fun gaps(id: String) = dao.gaps(id)
    suspend fun delete(id: String) = dao.delete(id)

    companion object {
        private val currentProcess = UUID.randomUUID().toString()
        @Volatile private var instance: RecordingRepository? = null
        fun get(context: Context): RecordingRepository = instance ?: synchronized(this) {
            instance ?: RecordingRepository(RecordingDatabase.get(context)).also { instance = it }
        }
    }
}
