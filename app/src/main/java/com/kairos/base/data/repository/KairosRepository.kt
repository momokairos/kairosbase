package com.kairos.base.data.repository

import com.kairos.base.data.accounts.AccountStore
import com.kairos.base.data.accounts.GoogleOAuthStub
import com.kairos.base.data.board.MessageBoard
import com.kairos.base.data.model.AccountStatus
import com.kairos.base.data.model.AccountType
import com.kairos.base.data.model.ChatMessage
import com.kairos.base.data.model.ChatRoom
import com.kairos.base.data.model.DeletionSettings
import com.kairos.base.data.model.ExternalAccount
import com.kairos.base.data.model.GapItem
import com.kairos.base.data.model.GapSeverity
import com.kairos.base.data.model.Member
import com.kairos.base.data.model.TaskItem
import com.kairos.base.data.model.TaskStatus
import com.kairos.base.data.storage.FileStorage
import com.kairos.base.data.storage.StoredFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.io.File
import java.io.InputStream
import java.util.UUID

/** Satu lampiran berkas dari mana pun asalnya (chat / tugas), untuk layar Pengaturan. */
data class AttachmentRef(
    val key: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    /** Mis. "Chat: Tim Kairos" atau "Tugas: Perbaiki v7". */
    val source: String,
    val done: Boolean,
    val doneAtMillis: Long,
    val deleted: Boolean,
    val messageId: String? = null,
    val taskId: String? = null,
    val timestampMillis: Long = 0,
)

/**
 * Satu-satunya pintu masuk UI ke data. UI tidak pernah memanggil
 * [MessageBoard] langsung — semua lewat repository ini, supaya aturan
 * "hanya moderator yang boleh memberi tugas" terjaga di satu tempat.
 *
 * Pengguna aplikasi ini adalah Bos (moderator / kepala tim).
 */
class KairosRepository(
    private val board: MessageBoard,
    private val storage: FileStorage,
    /** Penyimpanan akun eksternal (spesifikasi poin 15). */
    private val accounts: AccountStore,
    /** Member.id pengguna saat ini. Default: Bos. */
    val currentUserId: String = "bos",
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val members: StateFlow<List<Member>> = board.members
    val rooms: StateFlow<List<ChatRoom>> = board.rooms
    val tasks: StateFlow<List<TaskItem>> = board.tasks
    val gaps: StateFlow<List<GapItem>> = board.gaps
    val deletionSettings: StateFlow<DeletionSettings> = board.deletionSettings

    /** Semua akun eksternal (Gmail / Muse / YouTube) — layar Akun. */
    val externalAccounts: StateFlow<List<ExternalAccount>> = accounts.accounts

    /** Akun aktif untuk satu tipe (null = belum ada yang aktif). */
    fun activeAccount(type: AccountType): StateFlow<ExternalAccount?> =
        accounts.activeAccount(type)

    /** Semua lampiran (chat + tugas) dalam satu daftar, untuk layar Pengaturan. */
    val allAttachments: StateFlow<List<AttachmentRef>> =
        combine(board.allMessages, board.tasks) { messages, tasks ->
            val fromChat = messages
                .filter { it.attachmentKey.isNotBlank() || it.attachmentDeleted }
                .map {
                    AttachmentRef(
                        key = it.attachmentKey,
                        name = it.attachmentName,
                        mimeType = it.attachmentMime,
                        sizeBytes = it.attachmentSize,
                        source = "Chat: ${roomTitleById(it.roomId)}",
                        done = it.attachmentDone,
                        doneAtMillis = it.attachmentDoneAtMillis,
                        deleted = it.attachmentDeleted,
                        messageId = it.id,
                        timestampMillis = it.timestampMillis,
                    )
                }
            val fromTasks = tasks
                .filter { it.attachmentKey.isNotBlank() || it.attachmentDeleted }
                .map {
                    AttachmentRef(
                        key = it.attachmentKey,
                        name = it.attachmentName,
                        mimeType = it.attachmentMime,
                        sizeBytes = it.attachmentSize,
                        source = "Tugas: ${it.title}",
                        done = it.attachmentDone,
                        doneAtMillis = it.attachmentDoneAtMillis,
                        deleted = it.attachmentDeleted,
                        taskId = it.id,
                    )
                }
            (fromChat + fromTasks).sortedByDescending { it.timestampMillis }
        }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    private fun roomTitleById(roomId: String): String {
        val room = rooms.value.firstOrNull { it.id == roomId } ?: return roomId
        return roomTitle(room)
    }

    fun messages(roomId: String): StateFlow<List<ChatMessage>> = board.messages(roomId)

    fun memberById(id: String): Member? = members.value.firstOrNull { it.id == id }

    fun roomById(id: String): ChatRoom? = rooms.value.firstOrNull { it.id == id }

    /** Nama tampilan ruang chat (grup: judulnya; DM: nama lawan bicara). */
    fun roomTitle(room: ChatRoom): String {
        if (room.isGroup) return room.title
        val other = room.memberIds.firstOrNull { it != currentUserId } ?: return room.title
        return memberById(other)?.name ?: room.title
    }

    val currentUser: Member?
        get() = memberById(currentUserId)

    val isModerator: Boolean
        get() = currentUser?.isModerator == true

    suspend fun sendMessage(roomId: String, text: String) {
        board.sendMessage(roomId, currentUserId, text)
    }

    // ---------- Berkas (disimpan DI APLIKASI, bukan Drive) ----------

    /** Simpan berkas ke [FileStorage]. Kembalikan info berkas tersimpan. */
    suspend fun storeAttachment(name: String, mimeType: String, input: InputStream): StoredFile {
        return storage.store(name, mimeType, input)
    }

    /** Kirim berkas sebagai pesan chat: simpan dulu, lalu kirim pesannya. */
    suspend fun sendAttachment(roomId: String, name: String, mimeType: String, input: InputStream) {
        val stored = storage.store(name, mimeType, input)
        board.sendMessageWithAttachment(
            roomId = roomId,
            senderId = currentUserId,
            text = "",
            attachmentKey = stored.key,
            attachmentName = stored.name,
            attachmentMime = stored.mimeType,
            attachmentSize = stored.sizeBytes,
        )
    }

    /** Ambil file lokal untuk lampiran [key]; null kalau tidak ada. */
    suspend fun attachmentFile(key: String): File? = storage.open(key)

    suspend fun addMember(name: String, role: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        board.addMember(
            Member(
                id = UUID.randomUUID().toString(),
                name = cleanName,
                role = role.trim().ifEmpty { "Anggota" },
            )
        )
    }

    /**
     * Beri tugas — HANYA moderator (Bos). Kalau bukan moderator, panggilan
     * ini tidak melakukan apa-apa (UI juga menyembunyikan tombolnya).
     */
    suspend fun assignTask(
        title: String,
        description: String,
        assigneeId: String,
        deadlineMillis: Long?,
        attachmentKey: String = "",
        attachmentName: String = "",
        attachmentMime: String = "",
        attachmentSize: Long = 0,
    ): Boolean {
        if (!isModerator) return false
        if (title.isBlank() || assigneeId.isBlank()) return false
        board.addTask(
            TaskItem(
                id = UUID.randomUUID().toString(),
                title = title.trim(),
                description = description.trim(),
                assigneeId = assigneeId,
                status = TaskStatus.BARU,
                deadlineMillis = deadlineMillis,
                attachmentKey = attachmentKey,
                attachmentName = attachmentName,
                attachmentMime = attachmentMime,
                attachmentSize = attachmentSize,
            )
        )
        return true
    }

    suspend fun setTaskStatus(taskId: String, status: TaskStatus) {
        val task = tasks.value.firstOrNull { it.id == taskId } ?: return
        board.updateTask(task.copy(status = status))
        // Tugas selesai -> lampirannya ikut ditandai selesai dipakai,
        // supaya bisa dihapus (otomatis / manual) sesuai pengaturan.
        if (status == TaskStatus.SELESAI && task.attachmentKey.isNotBlank()) {
            board.setTaskAttachmentDone(taskId, true)
        }
    }

    // ---------- Status + hapus berkas (spesifikasi poin 12 & 13) ----------

    suspend fun setMessageAttachmentDone(messageId: String, done: Boolean) {
        board.setMessageAttachmentDone(messageId, done)
    }

    suspend fun setTaskAttachmentDone(taskId: String, done: Boolean) {
        board.setTaskAttachmentDone(taskId, done)
    }

    /**
     * Hapus satu lampiran dari penyimpanan. PENJAGA: berkas yang masih
     * dipakai (done == false) TIDAK boleh dihapus — kembalikan false.
     * Berkas yang sudah dihapus sebelumnya juga tidak dihapus dua kali.
     */
    suspend fun deleteAttachment(ref: AttachmentRef): Boolean {
        if (ref.deleted || !ref.done || ref.key.isBlank()) return false
        storage.delete(ref.key)
        ref.messageId?.let { board.clearMessageAttachment(it) }
        ref.taskId?.let { board.clearTaskAttachment(it) }
        return true
    }

    suspend fun updateDeletionSettings(settings: DeletionSettings) {
        board.updateDeletionSettings(settings)
    }

    /**
     * Pembersihan otomatis: hapus lampiran yang sudah selesai dipakai dan
     * sudah melewati jangka simpan. Hanya jalan kalau autoDelete aktif.
     * Kembalikan jumlah berkas yang dihapus. Dipanggil saat aplikasi mulai
     * dan dari layar Pengaturan ("Bersihkan sekarang").
     */
    suspend fun runAutoCleanup(nowMillis: Long = System.currentTimeMillis()): Int {
        val settings = deletionSettings.value
        if (!settings.autoDelete) return 0
        val retentionMillis = settings.retentionDays * 24L * 3_600_000L
        val due = allAttachments.value.filter { ref ->
            ref.done && !ref.deleted && ref.doneAtMillis > 0 &&
                nowMillis - ref.doneAtMillis >= retentionMillis
        }
        var deleted = 0
        for (ref in due) {
            if (deleteAttachment(ref)) deleted++
        }
        return deleted
    }

    suspend fun addGap(title: String, detail: String, severity: GapSeverity) {
        if (title.isBlank()) return
        board.addGap(
            GapItem(
                id = UUID.randomUUID().toString(),
                title = title.trim(),
                detail = detail.trim(),
                severity = severity,
            )
        )
    }

    suspend fun resolveGap(gapId: String) {
        board.resolveGap(gapId)
    }

    // ---------- Akun eksternal: multi-akun tanpa logout (spesifikasi poin 15) ----------
    //
    // BEDA dengan Istana Virtual (referensi Bos): di sana hanya SATU akun
    // yang aktif — ganti akun berarti akun lain harus logout (repot).
    // Di sini SEMUA akun tetap tersambung sekaligus. "Aktif" hanya penanda
    // akun mana yang sedang dipakai untuk tipenya; ganti aktif TIDAK PERNAH
    // mengeluarkan akun lain.

    /**
     * Sambungkan satu akun Gmail. Sekali sambung (izin OAuth sekali),
     * sesi tersimpan — token kedaluwarsa diperbarui diam-diam.
     * Hari ini memakai [GoogleOAuthStub] (token PALSU) — lihat file itu
     * untuk cara menjadikannya OAuth Google yang sebenarnya.
     */
    suspend fun connectGmail(email: String): Result<ExternalAccount> {
        val cleanEmail = email.trim().lowercase()
        if (!EMAIL_REGEX.matches(cleanEmail)) {
            return Result.failure(IllegalArgumentException("Email tidak valid."))
        }
        if (externalAccounts.value.any { it.type == AccountType.GMAIL && it.label == cleanEmail }) {
            return Result.failure(IllegalStateException("Akun Gmail itu sudah tersambung."))
        }
        val tokens = GoogleOAuthStub.signIn(cleanEmail, GoogleOAuthStub.GMAIL_SCOPES)
        val now = System.currentTimeMillis()
        val account = ExternalAccount(
            id = UUID.randomUUID().toString(),
            type = AccountType.GMAIL,
            label = cleanEmail,
            status = AccountStatus.CONNECTED,
            connectedAtMillis = now,
            expiresAtMillis = now + tokens.expiresInSeconds * 1000L,
            accessToken = tokens.accessToken,
            refreshToken = tokens.refreshToken,
        )
        accounts.connect(account)
        return Result.success(account)
    }

    /**
     * Sambungkan satu channel YouTube (pilih dari daftar channel Kairos).
     * Satu channel = satu akun; sambungkan berapa pun bisa.
     */
    suspend fun connectYouTube(channelName: String, channelHandle: String): Result<ExternalAccount> {
        val name = channelName.trim()
        if (name.isEmpty()) {
            return Result.failure(IllegalArgumentException("Nama channel kosong."))
        }
        if (externalAccounts.value.any { it.type == AccountType.YOUTUBE && it.label == name }) {
            return Result.failure(IllegalStateException("Channel itu sudah tersambung."))
        }
        val tokens = GoogleOAuthStub.signIn(name, GoogleOAuthStub.YOUTUBE_SCOPES)
        val now = System.currentTimeMillis()
        val account = ExternalAccount(
            id = UUID.randomUUID().toString(),
            type = AccountType.YOUTUBE,
            label = name,
            handle = channelHandle.trim(),
            status = AccountStatus.CONNECTED,
            connectedAtMillis = now,
            expiresAtMillis = now + tokens.expiresInSeconds * 1000L,
            accessToken = tokens.accessToken,
            refreshToken = tokens.refreshToken,
        )
        accounts.connect(account)
        return Result.success(account)
    }

    /**
     * Tautkan satu akun Muse (anggota papan) ke layar Akun. Tidak pakai
     * token dan tidak pakai login — akun Muse tersambung lewat papan pesan
     * aplikasi sendiri. Anggota tetap ada di papan walau tautannya diputus.
     */
    suspend fun linkMuseAccount(memberId: String): Boolean {
        val member = memberById(memberId) ?: return false
        val existing = externalAccounts.value.firstOrNull {
            it.type == AccountType.MUSE && it.handle == memberId
        }
        if (existing != null) {
            accounts.setActive(existing.id)
            return true
        }
        accounts.connect(
            ExternalAccount(
                id = "muse-${member.id}",
                type = AccountType.MUSE,
                label = member.name,
                handle = member.id,
                status = AccountStatus.CONNECTED,
                connectedAtMillis = System.currentTimeMillis(),
            )
        )
        return true
    }

    /**
     * Putuskan SATU akun. Akun lain TIDAK ikut keluar — ini intinya poin 15.
     * Untuk Muse, yang diputus hanya tautan di layar Akun; anggota dan
     * pesannya tetap ada di papan.
     */
    suspend fun disconnectAccount(accountId: String) {
        accounts.disconnect(accountId)
    }

    /**
     * Ganti akun aktif untuk tipenya — satu ketuk, tanpa login ulang,
     * tanpa mengeluarkan akun lain.
     */
    suspend fun setActiveAccount(accountId: String) {
        accounts.setActive(accountId)
    }

    /** Perbarui token satu akun yang kedaluwarsa (diam-diam). */
    suspend fun refreshAccount(accountId: String): Boolean {
        return accounts.refreshIfExpired(accountId)
    }

    /** Perbarui semua token yang kedaluwarsa — dipanggil saat aplikasi mulai. */
    suspend fun refreshAllExpired() {
        for (account in externalAccounts.value) {
            accounts.refreshIfExpired(account.id)
        }
    }

    /**
     * Ganti foto profil satu akun (spesifikasi poin 16): simpan foto baru
     * DI APLIKASI lewat [FileStorage] — foto lama dihapus supaya tidak
     * menumpuk. Bisa dilakukan kapan saja, untuk akun Muse, Gmail,
     * maupun YouTube. Foto di mockup hanya contoh — foto asli dipilih
     * Bos dari galeri.
     */
    suspend fun setAccountPhoto(
        accountId: String,
        name: String,
        mimeType: String,
        input: InputStream,
    ): Boolean {
        val account = externalAccounts.value.firstOrNull { it.id == accountId } ?: return false
        val stored = storage.store(name, mimeType, input)
        if (account.photoKey.isNotBlank()) storage.delete(account.photoKey)
        accounts.update(account.copy(photoKey = stored.key))
        return true
    }

    /** Ambil file lokal foto profil [key]; null kalau belum ada fotonya. */
    suspend fun accountPhotoFile(key: String): File? {
        if (key.isBlank()) return null
        return storage.open(key)
    }

    /**
     * Ruang DM dengan satu anggota — dipakai tombol BUKA akun Muse.
     * Kalau belum ada ruangnya, buatkan (anggota baru dari layar Akun).
     */
    suspend fun dmRoomIdFor(memberId: String): String {
        val existing = rooms.value.firstOrNull { room ->
            !room.isGroup && room.memberIds.contains(memberId)
        }
        if (existing != null) return existing.id
        val member = memberById(memberId)
        val room = ChatRoom(
            id = UUID.randomUUID().toString(),
            title = member?.name ?: memberId,
            memberIds = listOf(currentUserId, memberId),
        )
        board.addRoom(room)
        return room.id
    }

    companion object {
        private val EMAIL_REGEX =
            Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}\$")
    }
}
