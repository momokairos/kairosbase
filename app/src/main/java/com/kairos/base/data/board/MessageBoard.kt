package com.kairos.base.data.board

import com.kairos.base.data.model.ChatMessage
import com.kairos.base.data.model.ChatRoom
import com.kairos.base.data.model.DeletionSettings
import com.kairos.base.data.model.GapItem
import com.kairos.base.data.model.Member
import com.kairos.base.data.model.TaskItem
import kotlinx.coroutines.flow.StateFlow

/**
 * Papan pesan bersama — satu antarmuka untuk SEMUA sumber data.
 *
 * Bos menulis pesan/tugas di aplikasi -> masuk ke papan -> agen yang dituju
 * membaca dan membalas di papan yang sama -> Bos melihat balasannya.
 *
 * Implementasi yang tersedia:
 * - [LocalMessageBoard]: papan lokal (in-memory + file JSON di penyimpanan
 *   aplikasi). Jalan mandiri tanpa server, tanpa akun, tanpa izin apa pun.
 *   Dipakai sebagai fallback kalau Firebase tidak terkonfigurasi.
 * - [FirebaseMessageBoard]: papan bersama lewat Firebase Realtime
 *   Database (v0.3.0, AKTIF — lihat file itu + README bagian
 *   "Menghubungkan Firebase"). Implementasi ini TERLEPAS dari GitHub —
 *   tidak ada kartu persetujuan GitHub di jalur ini.
 */
interface MessageBoard {
    val members: StateFlow<List<Member>>
    val rooms: StateFlow<List<ChatRoom>>
    val tasks: StateFlow<List<TaskItem>>
    val gaps: StateFlow<List<GapItem>>

    /** Semua pesan dari semua ruang (dipakai layar Pengaturan Penghapus). */
    val allMessages: StateFlow<List<ChatMessage>>

    /** Pengaturan penghapus (spesifikasi poin 13). */
    val deletionSettings: StateFlow<DeletionSettings>

    /** Pesan-pesan di satu ruang chat, diurutkan dari yang terlama. */
    fun messages(roomId: String): StateFlow<List<ChatMessage>>

    suspend fun sendMessage(roomId: String, senderId: String, text: String)

    /** Kirim pesan beserta berkas lampiran yang sudah disimpan di [FileStorage]. */
    suspend fun sendMessageWithAttachment(
        roomId: String,
        senderId: String,
        text: String,
        attachmentKey: String,
        attachmentName: String,
        attachmentMime: String,
        attachmentSize: Long,
    )

    /** Tandai lampiran satu pesan sebagai selesai dipakai (boleh dihapus). */
    suspend fun setMessageAttachmentDone(messageId: String, done: Boolean)

    /** Hapus rujukan lampiran dari satu pesan (tombstone; berkas dihapus terpisah). */
    suspend fun clearMessageAttachment(messageId: String)

    /** Tandai lampiran satu tugas sebagai selesai dipakai (boleh dihapus). */
    suspend fun setTaskAttachmentDone(taskId: String, done: Boolean)

    /** Hapus rujukan lampiran dari satu tugas (tombstone). */
    suspend fun clearTaskAttachment(taskId: String)

    suspend fun updateDeletionSettings(settings: DeletionSettings)

    suspend fun addMember(member: Member)
    suspend fun addRoom(room: ChatRoom)
    suspend fun addTask(task: TaskItem)
    suspend fun updateTask(task: TaskItem)
    suspend fun addGap(gap: GapItem)
    suspend fun resolveGap(gapId: String)
}
