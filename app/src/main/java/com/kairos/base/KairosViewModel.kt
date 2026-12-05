package com.kairos.base

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kairos.base.data.model.AccountType
import com.kairos.base.data.model.ExternalAccount
import com.kairos.base.data.repository.KairosRepository
import kotlinx.coroutines.launch

/**
 * ViewModel tunggal untuk seluruh aplikasi (scaffold v0.1).
 * Semua state berasal dari [KairosRepository]; layar hanya membaca flow
 * dan memanggil fungsi di sini.
 */
class KairosViewModel(
    private val repository: KairosRepository,
) : ViewModel() {

    val members = repository.members
    val rooms = repository.rooms
    val tasks = repository.tasks
    val gaps = repository.gaps
    val allAttachments = repository.allAttachments
    val deletionSettings = repository.deletionSettings

    // ---------- Akun eksternal (spesifikasi poin 15) ----------
    val externalAccounts = repository.externalAccounts
    val activeGmail = repository.activeAccount(AccountType.GMAIL)
    val activeMuse = repository.activeAccount(AccountType.MUSE)
    val activeYouTube = repository.activeAccount(AccountType.YOUTUBE)

    val currentUser get() = repository.currentUser
    val isModerator get() = repository.isModerator

    fun messages(roomId: String) = repository.messages(roomId)
    fun memberById(id: String) = repository.memberById(id)
    fun roomById(id: String) = repository.roomById(id)
    fun roomTitle(room: com.kairos.base.data.model.ChatRoom) = repository.roomTitle(room)

    fun sendMessage(roomId: String, text: String) {
        viewModelScope.launch { repository.sendMessage(roomId, text) }
    }

    /**
     * Kirim berkas (termasuk video) sebagai pesan chat. Di mode Firebase,
     * unggah bisa gagal saat offline — berkas tetap tersimpan di cache
     * lokal dan diunggah ulang otomatis (lihat FirebaseStorageStore),
     * tapi pesan lampirannya tidak terkirim; kegagalan hanya dicatat
     * supaya aplikasi tidak crash.
     */
    fun sendAttachment(roomId: String, name: String, mimeType: String, input: java.io.InputStream) {
        viewModelScope.launch {
            try {
                repository.sendAttachment(roomId, name, mimeType, input)
            } catch (e: Exception) {
                Log.w(TAG, "Gagal kirim lampiran '$name': ${e.message}")
            }
        }
    }

    /**
     * Simpan berkas saja (mis. lampiran tugas) — kembalikan info
     * tersimpannya, atau null kalau gagal (mis. offline di mode Firebase).
     */
    suspend fun storeAttachment(
        name: String,
        mimeType: String,
        input: java.io.InputStream,
    ): com.kairos.base.data.storage.StoredFile? {
        return try {
            repository.storeAttachment(name, mimeType, input)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal simpan lampiran '$name': ${e.message}")
            null
        }
    }

    /** Ambil file lokal untuk lampiran [key] (untuk dibuka pemutar/aplikasi lain). */
    suspend fun attachmentFile(key: String): java.io.File? {
        return repository.attachmentFile(key)
    }

    fun addMember(name: String, role: String) {
        viewModelScope.launch { repository.addMember(name, role) }
    }

    fun assignTask(
        title: String,
        description: String,
        assigneeId: String,
        deadlineMillis: Long?,
        attachmentKey: String = "",
        attachmentName: String = "",
        attachmentMime: String = "",
        attachmentSize: Long = 0,
    ) {
        viewModelScope.launch {
            repository.assignTask(
                title, description, assigneeId, deadlineMillis,
                attachmentKey, attachmentName, attachmentMime, attachmentSize,
            )
        }
    }

    // ---------- Status + hapus berkas (poin 12 & 13) ----------

    fun setMessageAttachmentDone(messageId: String, done: Boolean) {
        viewModelScope.launch { repository.setMessageAttachmentDone(messageId, done) }
    }

    fun setTaskAttachmentDone(taskId: String, done: Boolean) {
        viewModelScope.launch { repository.setTaskAttachmentDone(taskId, done) }
    }

    /**
     * Hapus lampiran. Kembalikan true kalau benar-benar terhapus.
     * [requireConfirm] ditangani UI (dialog konfirmasi) sebelum memanggil ini.
     */
    fun deleteAttachment(ref: com.kairos.base.data.repository.AttachmentRef, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            onResult(repository.deleteAttachment(ref))
        }
    }

    /** Hapus lampiran satu pesan chat (penjaga: harus sudah selesai dipakai). */
    fun deleteMessageAttachment(message: com.kairos.base.data.model.ChatMessage, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            onResult(
                repository.deleteAttachment(
                    com.kairos.base.data.repository.AttachmentRef(
                        key = message.attachmentKey,
                        name = message.attachmentName,
                        mimeType = message.attachmentMime,
                        sizeBytes = message.attachmentSize,
                        source = "",
                        done = message.attachmentDone,
                        doneAtMillis = message.attachmentDoneAtMillis,
                        deleted = message.attachmentDeleted,
                        messageId = message.id,
                        timestampMillis = message.timestampMillis,
                    )
                )
            )
        }
    }

    /** Hapus lampiran satu tugas (penjaga: harus sudah selesai dipakai). */
    fun deleteTaskAttachment(task: com.kairos.base.data.model.TaskItem, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            onResult(
                repository.deleteAttachment(
                    com.kairos.base.data.repository.AttachmentRef(
                        key = task.attachmentKey,
                        name = task.attachmentName,
                        mimeType = task.attachmentMime,
                        sizeBytes = task.attachmentSize,
                        source = "",
                        done = task.attachmentDone,
                        doneAtMillis = task.attachmentDoneAtMillis,
                        deleted = task.attachmentDeleted,
                        taskId = task.id,
                    )
                )
            )
        }
    }

    fun updateDeletionSettings(settings: com.kairos.base.data.model.DeletionSettings) {
        viewModelScope.launch { repository.updateDeletionSettings(settings) }
    }

    /** Jalankan pembersihan otomatis sekarang; kembalikan jumlah yang dihapus. */
    fun runAutoCleanup(onResult: (Int) -> Unit = {}) {
        viewModelScope.launch {
            onResult(repository.runAutoCleanup())
        }
    }

    fun setTaskStatus(taskId: String, status: com.kairos.base.data.model.TaskStatus) {
        viewModelScope.launch { repository.setTaskStatus(taskId, status) }
    }

    fun addGap(title: String, detail: String, severity: com.kairos.base.data.model.GapSeverity) {
        viewModelScope.launch { repository.addGap(title, detail, severity) }
    }

    fun resolveGap(gapId: String) {
        viewModelScope.launch { repository.resolveGap(gapId) }
    }

    // ---------- Akun eksternal: multi-akun tanpa logout (poin 15) ----------

    /** Sambungkan satu akun Gmail (izin OAuth sekali, sesi tersimpan). */
    fun connectGmail(email: String, onResult: (Result<ExternalAccount>) -> Unit = {}) {
        viewModelScope.launch { onResult(repository.connectGmail(email)) }
    }

    /** Sambungkan satu channel YouTube. */
    fun connectYouTube(
        channelName: String,
        channelHandle: String,
        onResult: (Result<ExternalAccount>) -> Unit = {},
    ) {
        viewModelScope.launch { onResult(repository.connectYouTube(channelName, channelHandle)) }
    }

    /** Tautkan satu akun Muse (anggota papan) ke layar Akun. */
    fun linkMuse(memberId: String) {
        viewModelScope.launch { repository.linkMuseAccount(memberId) }
    }

    /** Putuskan SATU akun — akun lain tidak ikut keluar. */
    fun disconnectAccount(accountId: String) {
        viewModelScope.launch { repository.disconnectAccount(accountId) }
    }

    /** Ganti akun aktif untuk tipenya — satu ketuk, tanpa login ulang. */
    fun setActiveAccount(accountId: String) {
        viewModelScope.launch { repository.setActiveAccount(accountId) }
    }

    /** Perbarui token satu akun yang kedaluwarsa (diam-diam). */
    fun refreshAccount(accountId: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch { onResult(repository.refreshAccount(accountId)) }
    }

    /** Ganti foto profil satu akun (spesifikasi poin 16). */
    suspend fun setAccountPhoto(
        accountId: String,
        name: String,
        mimeType: String,
        input: java.io.InputStream,
    ): Boolean {
        return repository.setAccountPhoto(accountId, name, mimeType, input)
    }

    /** Ambil file lokal foto profil (null kalau belum ada fotonya). */
    suspend fun accountPhotoFile(key: String): java.io.File? {
        return repository.accountPhotoFile(key)
    }

    /** Buka DM dengan satu anggota (buatkan ruangnya kalau belum ada) — tombol BUKA akun Muse. */
    fun openDmFor(memberId: String, onOpen: (String) -> Unit) {
        viewModelScope.launch { onOpen(repository.dmRoomIdFor(memberId)) }
    }

    companion object {
        private const val TAG = "KairosViewModel"
    }
}
