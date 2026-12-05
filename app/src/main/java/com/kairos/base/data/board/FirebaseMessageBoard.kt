package com.kairos.base.data.board

import com.kairos.base.data.model.ChatMessage
import com.kairos.base.data.model.ChatRoom
import com.kairos.base.data.model.DeletionSettings
import com.kairos.base.data.model.GapItem
import com.kairos.base.data.model.Member
import com.kairos.base.data.model.TaskItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * RENCANA — papan pesan bersama lewat Firebase Realtime Database.
 *
 * Kenapa Firebase: papan ini TERLEPAS dari GitHub. Semua agen (Maren, Arka,
 * Mica, dst.) dan HP Bos membaca/menulis ke SATU database yang sama.
 * Tidak ada kartu persetujuan GitHub di jalur ini — sekali akses dipasang,
 * agen bisa baca dan balas tanpa minta izin tiap pesan.
 *
 * STATUS: kelas ini masih kerangka (stub). Sengaja TIDAK berisi kredensial
 * apa pun — tidak ada API key, tidak ada URL database, tidak ada
 * google-services.json di repo ini.
 *
 * CARA MENGHUBUNGKAN (dilakukan sekali, oleh Bos / yang memegang akun Google):
 * 1. Di Firebase Console (console.firebase.google.com), buat project baru,
 *    mis. "kairosbase". Tidak perlu kartu kredit untuk Realtime Database
 *    pemakaian awal.
 * 2. Di project itu, buat Realtime Database (lokasi: asia-southeast1 agar
 *    dekat), mode "locked mode". Atur Rules agar hanya pengguna yang
 *    masuk (auth) yang bisa baca/tulis, contoh:
 *        { "rules": { ".read": "auth != null", ".write": "auth != null" } }
 * 3. Daftarkan aplikasi Android dengan package `com.kairos.base`,
 *    unduh `google-services.json` dari Console, letakkan di `app/`
 *    (file ini SUDAH ada di .gitignore — jangan pernah di-commit).
 * 4. Di `app/build.gradle.kts`: hapus komentar pada dua baris Firebase
 *    (firebase-bom + firebase-database-ktx), dan tambahkan plugin
 *    `com.google.gms.google-services` di root `build.gradle.kts`.
 * 5. Ganti isi tiap metode di bawah dengan kode Firebase yang sebenarnya.
 *    Polanya sudah ditulis sebagai komentar di tiap metode — tinggal
 *    hapus komentarnya setelah dependensi aktif.
 * 6. Di [KairosBaseApp], ganti pembuatan board dari [LocalMessageBoard]
 *    menjadi `FirebaseMessageBoard(databaseUrl)`.
 *
 * STRUKTUR DATA yang diusulkan di Realtime Database:
 *    /members/{memberId}            -> Member
 *    /rooms/{roomId}                -> ChatRoom
 *    /messages/{roomId}/{messageId} -> ChatMessage
 *    /tasks/{taskId}                -> TaskItem
 *    /gaps/{gapId}                  -> GapItem
 */
class FirebaseMessageBoard(
    /** URL database, mis. "https://kairosbase-default-rtdb.asia-southeast1.firebasedatabase.app".
     *  JANGAN tulis URL asli di kode — isi dari BuildConfig / local.properties. */
    private val databaseUrl: String,
) : MessageBoard {

    private val notConnected = IllegalStateException(
        "Firebase belum dihubungkan. Ikuti README bagian 'Menghubungkan Firebase' " +
            "dan ganti stub ini dengan implementasi aslinya."
    )

    override val members: StateFlow<List<Member>> =
        MutableStateFlow<List<Member>>(emptyList()).asStateFlow()
    override val rooms: StateFlow<List<ChatRoom>> =
        MutableStateFlow<List<ChatRoom>>(emptyList()).asStateFlow()
    override val tasks: StateFlow<List<TaskItem>> =
        MutableStateFlow<List<TaskItem>>(emptyList()).asStateFlow()
    override val gaps: StateFlow<List<GapItem>> =
        MutableStateFlow<List<GapItem>>(emptyList()).asStateFlow()
    override val allMessages: StateFlow<List<ChatMessage>> =
        MutableStateFlow<List<ChatMessage>>(emptyList()).asStateFlow()
    override val deletionSettings: StateFlow<DeletionSettings> =
        MutableStateFlow(DeletionSettings()).asStateFlow()

    override fun messages(roomId: String): StateFlow<List<ChatMessage>> {
        // TODO Firebase: query /messages/{roomId} orderByChild("timestampMillis"),
        //   pasang ValueEventListener, petakan snapshot ke List<ChatMessage>.
        return MutableStateFlow<List<ChatMessage>>(emptyList()).asStateFlow()
    }

    override suspend fun sendMessage(roomId: String, senderId: String, text: String) {
        // TODO Firebase:
        //   val ref = FirebaseDatabase.getInstance(databaseUrl)
        //       .getReference("messages").child(roomId).push()
        //   ref.setValue(ChatMessage(ref.key!!, roomId, senderId, text.trim(),
        //       System.currentTimeMillis()))
        throw notConnected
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
        // TODO Firebase: seperti sendMessage, tapi ChatMessage diisi juga
        //   attachmentKey/attachmentName/attachmentMime/attachmentSize.
        //   Berkasnya sendiri disimpan dulu lewat FirebaseStorageStore.
        throw notConnected
    }

    override suspend fun addMember(member: Member) {
        // TODO Firebase: getReference("members").child(member.id).setValue(member)
        throw notConnected
    }

    override suspend fun addRoom(room: ChatRoom) {
        // TODO Firebase: getReference("rooms").child(room.id).setValue(room)
        throw notConnected
    }

    override suspend fun addTask(task: TaskItem) {
        // TODO Firebase: getReference("tasks").child(task.id).setValue(task)
        throw notConnected
    }

    override suspend fun updateTask(task: TaskItem) {
        // TODO Firebase: getReference("tasks").child(task.id).setValue(task)
        throw notConnected
    }

    override suspend fun addGap(gap: GapItem) {
        // TODO Firebase: getReference("gaps").child(gap.id).setValue(gap)
        throw notConnected
    }

    override suspend fun setMessageAttachmentDone(messageId: String, done: Boolean) {
        // TODO Firebase: cari pesan berdasarkan id (butuh indeks /messages/{roomId}),
        //   lalu update child "attachmentDone" dan "attachmentDoneAtMillis".
        throw notConnected
    }

    override suspend fun clearMessageAttachment(messageId: String) {
        // TODO Firebase: update child "attachmentKey" = "" dan "attachmentDeleted" = true.
        throw notConnected
    }

    override suspend fun setTaskAttachmentDone(taskId: String, done: Boolean) {
        // TODO Firebase: getReference("tasks").child(taskId)
        //   .updateChildren(mapOf("attachmentDone" to done,
        //       "attachmentDoneAtMillis" to System.currentTimeMillis()))
        throw notConnected
    }

    override suspend fun clearTaskAttachment(taskId: String) {
        // TODO Firebase: getReference("tasks").child(taskId)
        //   .updateChildren(mapOf("attachmentKey" to "", "attachmentDeleted" to true))
        throw notConnected
    }

    override suspend fun updateDeletionSettings(settings: DeletionSettings) {
        // TODO Firebase: getReference("settings/deletion").setValue(settings)
        throw notConnected
    }

    override suspend fun resolveGap(gapId: String) {
        // TODO Firebase: getReference("gaps").child(gapId)
        //   .child("isResolved").setValue(true)
        throw notConnected
    }
}
