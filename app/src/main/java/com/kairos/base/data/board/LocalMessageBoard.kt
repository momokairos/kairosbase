package com.kairos.base.data.board

import com.kairos.base.data.model.ChatMessage
import com.kairos.base.data.model.ChatRoom
import com.kairos.base.data.model.DeletionSettings
import com.kairos.base.data.model.GapItem
import com.kairos.base.data.model.Member
import com.kairos.base.data.model.TaskItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

/** Seluruh isi papan — satu kesatuan yang disimpan ke file JSON. */
@Serializable
data class BoardState(
    val members: List<Member> = emptyList(),
    val rooms: List<ChatRoom> = emptyList(),
    val messages: List<ChatMessage> = emptyList(),
    val tasks: List<TaskItem> = emptyList(),
    val gaps: List<GapItem> = emptyList(),
    val deletionSettings: DeletionSettings = DeletionSettings(),
)

/**
 * Papan pesan lokal: semua data disimpan di memori dan disalin ke satu file
 * JSON ([storageFile], default `board.json` di filesDir aplikasi).
 *
 * - Jalan mandiri: tanpa server, tanpa akun, tanpa internet.
 * - Tidak ada batas jumlah anggota — tambah 30+ akun pun bisa.
 * - Dipakai sebagai fallback kalau Firebase tidak terkonfigurasi
 *   (lihat KairosBaseApp), dan sebagai sumber migrasi sekali saat
 *   pertama kali pindah ke mode Firebase.
 *
 * Untuk mode multi-perangkat (Bos di HP, agen di komputer masing-masing),
 * yang aktif adalah [FirebaseMessageBoard] (lihat README).
 */
class LocalMessageBoard(
    private val storageFile: File,
    initialState: BoardState? = null,
) : MessageBoard {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _members = MutableStateFlow(initialState?.members ?: emptyList())
    private val _rooms = MutableStateFlow(initialState?.rooms ?: emptyList())
    private val _messages = MutableStateFlow(initialState?.messages ?: emptyList())
    private val _tasks = MutableStateFlow(initialState?.tasks ?: emptyList())
    private val _gaps = MutableStateFlow(initialState?.gaps ?: emptyList())
    private val _deletionSettings = MutableStateFlow(
        initialState?.deletionSettings ?: DeletionSettings()
    )

    override val members: StateFlow<List<Member>> = _members.asStateFlow()
    override val rooms: StateFlow<List<ChatRoom>> = _rooms.asStateFlow()
    override val tasks: StateFlow<List<TaskItem>> = _tasks.asStateFlow()
    override val gaps: StateFlow<List<GapItem>> = _gaps.asStateFlow()
    override val allMessages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()
    override val deletionSettings: StateFlow<DeletionSettings> = _deletionSettings.asStateFlow()

    init {
        if (initialState == null) loadFromDisk()
    }

    override fun messages(roomId: String): StateFlow<List<ChatMessage>> {
        // Flow turunan yang ikut berubah setiap ada pesan baru di ruang ini.
        return _messages
            .map { list -> list.filter { it.roomId == roomId }.sortedBy { it.timestampMillis } }
            .stateIn(scope, SharingStarted.Eagerly, emptyList())
    }

    override suspend fun sendMessage(roomId: String, senderId: String, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        mutex.withLock {
            _messages.update { list ->
                list + ChatMessage(
                    id = UUID.randomUUID().toString(),
                    roomId = roomId,
                    senderId = senderId,
                    text = clean,
                    timestampMillis = System.currentTimeMillis(),
                )
            }
            persistLocked()
        }
    }

    override suspend fun sendMessageWithAttachment(
        roomId: String,
        senderId: String,
        text: String,
        attachmentKey: String,
        attachmentName: String,
        attachmentMime: String,
        attachmentSize: Long,
    ) {
        mutex.withLock {
            _messages.update { list ->
                list + ChatMessage(
                    id = UUID.randomUUID().toString(),
                    roomId = roomId,
                    senderId = senderId,
                    text = text.trim(),
                    timestampMillis = System.currentTimeMillis(),
                    attachmentKey = attachmentKey,
                    attachmentName = attachmentName,
                    attachmentMime = attachmentMime,
                    attachmentSize = attachmentSize,
                )
            }
            persistLocked()
        }
    }

    override suspend fun addMember(member: Member) {
        mutex.withLock {
            if (_members.value.any { it.id == member.id }) return
            _members.update { it + member }
            persistLocked()
        }
    }

    override suspend fun addRoom(room: ChatRoom) {
        mutex.withLock {
            if (_rooms.value.any { it.id == room.id }) return
            _rooms.update { it + room }
            persistLocked()
        }
    }

    override suspend fun addTask(task: TaskItem) {
        mutex.withLock {
            _tasks.update { it + task }
            persistLocked()
        }
    }

    override suspend fun updateTask(task: TaskItem) {
        mutex.withLock {
            _tasks.update { list -> list.map { if (it.id == task.id) task else it } }
            persistLocked()
        }
    }

    override suspend fun addGap(gap: GapItem) {
        mutex.withLock {
            _gaps.update { it + gap }
            persistLocked()
        }
    }

    override suspend fun setMessageAttachmentDone(messageId: String, done: Boolean) {
        mutex.withLock {
            val now = System.currentTimeMillis()
            _messages.update { list ->
                list.map {
                    if (it.id == messageId) {
                        it.copy(
                            attachmentDone = done,
                            attachmentDoneAtMillis = if (done) now else 0,
                        )
                    } else it
                }
            }
            persistLocked()
        }
    }

    override suspend fun clearMessageAttachment(messageId: String) {
        mutex.withLock {
            _messages.update { list ->
                list.map {
                    if (it.id == messageId) {
                        it.copy(attachmentKey = "", attachmentDeleted = true)
                    } else it
                }
            }
            persistLocked()
        }
    }

    override suspend fun setTaskAttachmentDone(taskId: String, done: Boolean) {
        mutex.withLock {
            val now = System.currentTimeMillis()
            _tasks.update { list ->
                list.map {
                    if (it.id == taskId) {
                        it.copy(
                            attachmentDone = done,
                            attachmentDoneAtMillis = if (done) now else 0,
                        )
                    } else it
                }
            }
            persistLocked()
        }
    }

    override suspend fun clearTaskAttachment(taskId: String) {
        mutex.withLock {
            _tasks.update { list ->
                list.map {
                    if (it.id == taskId) {
                        it.copy(attachmentKey = "", attachmentDeleted = true)
                    } else it
                }
            }
            persistLocked()
        }
    }

    override suspend fun updateDeletionSettings(settings: DeletionSettings) {
        mutex.withLock {
            _deletionSettings.value = settings
            persistLocked()
        }
    }

    override suspend fun resolveGap(gapId: String) {
        mutex.withLock {
            _gaps.update { list -> list.map { if (it.id == gapId) it.copy(isResolved = true) else it } }
            persistLocked()
        }
    }

    private fun snapshot() = BoardState(
        members = _members.value,
        rooms = _rooms.value,
        messages = _messages.value,
        tasks = _tasks.value,
        gaps = _gaps.value,
        deletionSettings = _deletionSettings.value,
    )

    private fun persistLocked() {
        try {
            storageFile.parentFile?.mkdirs()
            storageFile.writeText(json.encodeToString(snapshot()))
        } catch (_: Exception) {
            // Penyimpanan lokal gagal (mis. ruang penuh) — data tetap ada di
            // memori selama aplikasi berjalan. Jangan crash aplikasi.
        }
    }

    private fun loadFromDisk() {
        try {
            if (!storageFile.exists()) return
            val state = json.decodeFromString<BoardState>(storageFile.readText())
            _members.value = state.members
            _rooms.value = state.rooms
            _messages.value = state.messages
            _tasks.value = state.tasks
            _gaps.value = state.gaps
            _deletionSettings.value = state.deletionSettings
        } catch (_: Exception) {
            // File rusak / format lama — mulai dari kosong, jangan crash.
        }
    }

    /** Dipakai sekali saat pertama kali aplikasi dipasang: isi data awal. */
    suspend fun seedIfEmpty(seed: BoardState) {
        mutex.withLock {
            if (_members.value.isEmpty() && _rooms.value.isEmpty()) {
                _members.value = seed.members
                _rooms.value = seed.rooms
                _messages.value = seed.messages
                _tasks.value = seed.tasks
                _gaps.value = seed.gaps
                _deletionSettings.value = seed.deletionSettings
                persistLocked()
            }
        }
    }

    companion object {
        /** Baca state tersimpan (untuk seed / migrasi), tanpa membuat board. */
        fun readStoredState(file: File): BoardState? {
            return try {
                if (!file.exists()) null
                else Json { ignoreUnknownKeys = true }.decodeFromString(file.readText())
            } catch (_: Exception) {
                null
            }
        }
    }
}
