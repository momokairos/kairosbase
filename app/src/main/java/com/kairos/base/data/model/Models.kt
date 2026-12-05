package com.kairos.base.data.model

import kotlinx.serialization.Serializable

/** Satu anggota tim agen. [isModerator] = Bos (kepala tim). */
@Serializable
data class Member(
    val id: String,
    val name: String,
    val role: String,
    val isModerator: Boolean = false,
    /** Warna avatar (ARGB, mis. 0xFF7C4DFF). */
    val colorHex: Long = 0xFF7C4DFF,
)

/** Satu pesan di sebuah ruang chat. Berkas lampiran (kalau ada) disimpan
 *  DI APLIKASI lewat [FileStorage] — bukan link Drive. */
@Serializable
data class ChatMessage(
    val id: String,
    val roomId: String,
    val senderId: String,
    val text: String,
    val timestampMillis: Long,
    /** Kunci berkas di FileStorage; kosong = pesan tanpa lampiran. */
    val attachmentKey: String = "",
    val attachmentName: String = "",
    val attachmentMime: String = "",
    val attachmentSize: Long = 0,
    /** true = berkas sudah selesai dipakai (boleh dihapus). */
    val attachmentDone: Boolean = false,
    /** Kapan ditandai selesai (epoch millis); 0 = belum ditandai. */
    val attachmentDoneAtMillis: Long = 0,
    /** true = berkas sudah dihapus dari penyimpanan (tombstone). */
    val attachmentDeleted: Boolean = false,
)

/** Ruang chat: DM dengan satu anggota, atau grup tim. */
@Serializable
data class ChatRoom(
    val id: String,
    val title: String,
    val memberIds: List<String>,
    val isGroup: Boolean = false,
)

enum class TaskStatus {
    BARU, DIKERJAKAN, SELESAI
}

/** Satu tugas kerja yang disebar Bos ke anggota.
 *  Berkas pendukung (kalau ada) disimpan DI APLIKASI lewat [FileStorage],
 *  bukan link Google Drive — aplikasi ini terlepas dari Drive (spesifikasi
 *  poin 11). */
@Serializable
data class TaskItem(
    val id: String,
    val title: String,
    val description: String = "",
    /** Member.id penanggung jawab. */
    val assigneeId: String,
    val status: TaskStatus = TaskStatus.BARU,
    /** Deadline dalam epoch millis; null = tanpa deadline. */
    val deadlineMillis: Long? = null,
    /** Kunci berkas di FileStorage; kosong = tugas tanpa lampiran. */
    val attachmentKey: String = "",
    val attachmentName: String = "",
    val attachmentMime: String = "",
    val attachmentSize: Long = 0,
    /** true = berkas sudah selesai dipakai (boleh dihapus). */
    val attachmentDone: Boolean = false,
    /** Kapan ditandai selesai (epoch millis); 0 = belum ditandai. */
    val attachmentDoneAtMillis: Long = 0,
    /** true = berkas sudah dihapus dari penyimpanan (tombstone). */
    val attachmentDeleted: Boolean = false,
)

/** Satu kekurangan / gap kerjaan yang perlu diperbaiki. */
@Serializable
data class GapItem(
    val id: String,
    val title: String,
    val detail: String = "",
    val severity: GapSeverity = GapSeverity.SEDANG,
    val isResolved: Boolean = false,
)

enum class GapSeverity {
    RENDAH, SEDANG, TINGGI
}

/**
 * Pengaturan penghapus (spesifikasi poin 13).
 * Disimpan di papan supaya ikut tersimpan (board.json) dan nanti tersinkron.
 */
@Serializable
data class DeletionSettings(
    /** true = hapus otomatis setelah klip selesai dipakai. */
    val autoDelete: Boolean = false,
    /** Jangka simpan berkas yang sudah selesai, dalam hari (7 / 14 / 30 / 90). */
    val retentionDays: Int = 7,
    /** true = selalu minta konfirmasi sebelum menghapus berkas. */
    val confirmBeforeDelete: Boolean = true,
) {
    companion object {
        val RETENTION_OPTIONS = listOf(7, 14, 30, 90)
    }
}
