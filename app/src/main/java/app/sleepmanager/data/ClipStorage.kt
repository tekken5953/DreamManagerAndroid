package app.sleepmanager.data

import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

internal data class ClipSession(val id: String, val endedAtMs: Long)

internal const val CLIP_BUDGET = 100_000_000L
private val retentionMs = TimeUnit.DAYS.toMillis(30)

internal fun expiredClipSessions(sessions: List<ClipSession>, now: Long): Set<String> =
    sessions.filter { it.endedAtMs <= now - retentionMs }.mapTo(mutableSetOf()) { it.id }

internal fun clipsToEvict(
    sessions: List<ClipSession>, clips: List<RecordingClip>, usedBytes: Long,
): List<RecordingClip> {
    if (usedBytes <= CLIP_BUDGET) return emptyList()
    val ended = sessions.associate { it.id to it.endedAtMs }
    val eligible = clips.filter { it.sessionId in ended }.sortedBy { ended.getValue(it.sessionId) }
    var excess = usedBytes - CLIP_BUDGET
    val victims = mutableListOf<RecordingClip>()
    for (clip in eligible) {
        victims.add(clip)
        excess -= clip.bytes
        if (excess <= 0) break
    }
    check(excess <= 0)
    return victims
}

/** 전용 폴더의 쓰기·교체·정리를 직렬화한다. DB에 연결된 파일만 사용한다. */
internal class ClipStorage(private val database: RecordingDatabase, private val directory: File) {
    private val dao = database.recordings()
    private val lock = Mutex()

    suspend fun clean() = withContext(Dispatchers.IO) {
        lock.withLock { reconcile() }
    }

    private suspend fun reconcile(reserve: Long = 0) {
        if (!directory.exists()) check(directory.mkdirs())
        val files = checkNotNull(directory.listFiles()).filter { it.isFile }.associateBy { it.name }
        val rows = dao.allClips()
        val sessions = dao.clipSessions()
        val expired = expiredClipSessions(sessions, System.currentTimeMillis())
        val linked = HashSet<String>()
        for (row in rows) {
            if (row.sessionId in expired || files[row.fileName]?.length() != row.bytes) {
                dao.deleteClip(row.fileName)
            } else {
                linked.add(row.fileName)
            }
        }
        // 중단된 임시 파일, DB 교체 뒤 남은 파일과 이전 삭제 실패분도 정리한다.
        for ((name, file) in files) if (name !in linked) file.delete()
        val used = files.values.sumOf { it.length() }
        for (row in clipsToEvict(sessions, rows.filter { it.fileName in linked }, used + reserve)) {
            val file = files.getValue(row.fileName)
            dao.deleteClip(row.fileName)
            check(file.delete())
        }
    }

    suspend fun store(
        id: String, startMs: Long, endMs: Long, audioStartMs: Long, audioEndMs: Long,
        replacedStartMs: Long?, replacedEndMs: Long?, encode: suspend (File) -> Unit,
    ) = withContext(Dispatchers.IO) {
        lock.withLock {
            val current = dao.clips(id)
            val old = if (replacedStartMs == null) null else current.single {
                it.startMs == replacedStartMs && it.endMs == replacedEndMs
            }
            check(current.size < 50 || old != null)
            // 10초 AAC 32kbps와 컨테이너를 위한 임시 파일 여유 공간.
            val reserve = 128_000L
            if (!directory.exists() || checkNotNull(directory.listFiles()).sumOf { it.length() } + reserve > CLIP_BUDGET) {
                reconcile(reserve)
            }
            val name = UUID.randomUUID().toString()
            val temp = File(directory, "$name.tmp")
            val target = File(directory, "$name.m4a")
            try {
                encode(temp)
                check(temp.length() in 1..reserve)
                check(temp.renameTo(target))
                val row = RecordingClip(id, startMs, endMs, audioStartMs, audioEndMs, target.name,
                    target.length(), System.currentTimeMillis())
                try {
                    database.withTransaction {
                        if (old != null) check(dao.deleteClip(old.fileName) == 1)
                        dao.insertClip(row)
                    }
                } catch (failure: Exception) {
                    // 취소 시점에 이미 커밋됐을 수 있으므로 연결 여부를 먼저 확인한다.
                    if (dao.clips(id).none { it.fileName == target.name }) target.delete()
                    throw failure
                }
                old?.let { removeFile(it.fileName) }
            } finally {
                temp.delete()
            }
        }
    }

    private fun removeFile(name: String) {
        if (File(name).name == name && name.endsWith(".m4a")) File(directory, name).delete()
    }

    fun playableFile(clip: RecordingClip): File? {
        if (File(clip.fileName).name != clip.fileName || !clip.fileName.endsWith(".m4a")) return null
        return File(directory, clip.fileName).takeIf { it.isFile && it.length() == clip.bytes && clip.bytes > 0 }
    }

    suspend fun deleteClip(id: String, name: String) = withContext(Dispatchers.IO) {
        lock.withLock {
            if (dao.clips(id).any { it.fileName == name }) {
                val file = File(directory, name)
                check(File(name).name == name && name.endsWith(".m4a"))
                check(!file.exists() || file.delete())
                check(dao.deleteClip(name) == 1)
            }
        }
    }
}
