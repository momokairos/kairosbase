package com.kairos.base.data.board

import android.util.Log
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.kairos.base.data.model.ChatMessage
import com.kairos.base.data.model.ChatRoom
import com.kairos.base.data.model.DeletionSettings
import com.kairos.base.data.model.GapItem
import com.kairos.base.data.model.Member
import com.kairos.base.data.model.TaskItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement

/**
 * Papan pesan bersama lewat Firebase Realtime Database (v0.3.0 — AKTIF).
 *
 * Kenapa Firebase: papan ini TERLEPAS dari GitHub. Semua agen (Maren, Arka,
 * Mica, dst.) dan HP Bos membaca/menulis ke SATU database yang sama.
 * Tidak ada kartu persetujuan GitHub di jalur ini — sekali akses dipasang,
 * agen bisa baca dan balas tanpa minta izin tiap pesan.
 *
 * STRUKTUR DATA di Realtime Database:
 *    /members/{memberId}            -> Member
 *    /rooms/{roomId}                -> ChatRoom
 *    /messages/{roomId}/{messageId} -> ChatMessage
 *    /tasks/{taskId}                -> TaskItem
 *    /gaps/{gapId}                  -> GapItem
 *    /settings/deletion             -> DeletionSettings
 *
 * CARA BACA: Firebase SDK tidak bisa membaca data class Kotlin langsung
 * (butuh konstruktor tanpa argumen) — jadi snapshot dibaca sebagai Map,
 * lalu diubah ke model lewat kotlinx.serialization. Cara tulis sebaliknya
 * aman: SDK menulis data class lewat getter-nya.
 *
 * OFFLINE: `setPersistenceEnabled(true)` — data di-cache di perangkat dan
 * tulis yang dilakukan saat offline masuk antrean lalu tersinkron otomatis
 * begitu ada koneksi. Karena itu tulis di sini TIDAK menunggu jawaban
 * server (fire-and-forget): menunggu bisa menggantung selamanya saat
 * offline. [LocalMessageBoard] tetap ada sebagai fallback kalau Firebase
 * tidak terkonfigurasi (mis. google-services.json tidak ada).
 *
 * URL database TIDAK ditulis di sini — diisi dari [KairosBaseApp]
 * (konstanta FIREBASE_DATABASE_URL). Tidak ada kredensial apa pun di file ini.
 */
class FirebaseMessageBoard(
    databaseUrl: String,
) : MessageBoard {

    private val json = Json { ignoreUnknownKeys = true }

    private val database: FirebaseDatabase = FirebaseDatabase.getInstance(databaseUrl).apply {
        // Harus dipanggil SEBELUM referensi apa pun dipakai; kalau sudah
        // pernah dipakai, panggilan ini melempar — tangkap saja.
        try {
            setPersistenceEnabled(true)
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Persistence sudah diatur sebelumnya: ${e.message}")
        }
    }

    private val membersRef = database.getReference("members").apply { keepSynced(true) }
    private val roomsRef = database.getReference("rooms").apply { keepSynced(true) }
    private val messagesRef = database.getReference("messages").apply { keepSynced(true) }
    private val tasksRef = database.getReference("tasks").apply { keepSynced(true) }
    private val gapsRef = database.getReference("gaps").apply { keepSynced(true) }
    private val settingsRef = database.getReference("settings/deletion")

    private val _members = MutableStateFlow<List<Member>>(emptyList())
    private val _rooms = MutableStateFlow<List<ChatRoom>>(emptyList())
    private val _tasks = MutableStateFlow<List<TaskItem>>(emptyList())
    private val _gaps = MutableStateFlow<List<GapItem>>(emptyList())
    private val _allMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    private val _deletionSettings = MutableStateFlow(DeletionSettings())

    override val members: StateFlow<List<Member>> = _members.asStateFlow()
    override val rooms: StateFlow<List<ChatRoom>> = _rooms.asStateFlow()
    override val tasks: StateFlow<List<TaskItem>> = _tasks.asStateFlow()
    override val gaps: StateFlow<List<GapItem>> = _gaps.asStateFlow()
    override val allMessages: StateFlow<List<ChatMessage>> = _allMessages.asStateFlow()
    override val deletionSettings: StateFlow<DeletionSettings> = _deletionSettings.asStateFlow()

    /** Indeks messageId -> roomId (dibangun dari listener /messages). */
    @Volatile
    private var messageRoomIndex: Map<String, String> = emptyMap()

    /** Flow pesan per ruang, dibuat saat pertama kali diminta. */
    private val roomFlows = mutableMapOf<String, MutableStateFlow<List<ChatMessage>>>()

    init {
        attachList(membersRef, _members) { decodeChild<Member>(it) }
        attachList(roomsRef, _rooms) { decodeChild<ChatRoom>(it) }
        attachList(tasksRef, _tasks) { decodeChild<TaskItem>(it) }
        attachList(gapsRef, _gaps) { decodeChild<GapItem>(it) }
        settingsRef.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val value = snapshot.value ?: return
                try {
                    _deletionSettings.value = json.decodeFromJsonElement(value.toJsonElement())
                } catch (e: Exception) {
                    Log.w(TAG, "Abaikan settings/deletion yang rusak: ${e.message}")
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Listener settings/deletion dibatalkan: ${error.message}")
            }
        })
        messagesRef.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val index = mutableMapOf<String, String>()
                val all = snapshot.children.flatMap { roomSnap ->
                    val roomId = roomSnap.key ?: return@flatMap emptyList()
                    roomSnap.children.mapNotNull { msgSnap ->
                        val msg = try {
                            decodeChild<ChatMessage>(msgSnap)
                        } catch (e: Exception) {
                            Log.w(TAG, "Lewati pesan rusak di $roomId: ${e.message}")
                            null
                        }
                        if (msg != null) index[msg.id] = roomId
                        msg
                    }
                }.sortedBy { it.timestampMillis }
                messageRoomIndex = index
                _allMessages.value = all
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Listener messages dibatalkan: ${error.message}")
            }
        })
    }

    override fun messages(roomId: String): StateFlow<List<ChatMessage>> {
        return synchronized(roomFlows) {
            roomFlows.getOrPut(roomId) {
                val flow = MutableStateFlow<List<ChatMessage>>(emptyList())
                val ref = messagesRef.child(roomId).apply { keepSynced(true) }
                ref.addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        flow.value = snapshot.children.mapNotNull { child ->
                            try {
                                decodeChild<ChatMessage>(child)
                            } catch (e: Exception) {
                                Log.w(TAG, "Lewati pesan rusak di $roomId: ${e.message}")
                                null
                            }
                        }.sortedBy { it.timestampMillis }
                    }

                    override fun onCancelled(error: DatabaseError) {
                        Log.w(TAG, "Listener messages/$roomId dibatalkan: ${error.message}")
                    }
                })
                flow
            }
        }
    }

    override suspend fun sendMessage(roomId: String, senderId: String, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val ref = messagesRef.child(roomId).push()
        val key = ref.key ?: return
        write(ref, ChatMessage(key, roomId, senderId, clean, System.currentTimeMillis()))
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
        val ref = messagesRef.child(roomId).push()
        val key = ref.key ?: return
        write(
            ref,
            ChatMessage(
                id = key,
                roomId = roomId,
                senderId = senderId,
                text = text.trim(),
                timestampMillis = System.currentTimeMillis(),
                attachmentKey = attachmentKey,
                attachmentName = attachmentName,
                attachmentMime = attachmentMime,
                attachmentSize = attachmentSize,
            )
        )
    }

    override suspend fun addMember(member: Member) {
        write(membersRef.child(member.id), member)
    }

    override suspend fun addRoom(room: ChatRoom) {
        write(roomsRef.child(room.id), room)
    }

    override suspend fun addTask(task: TaskItem) {
        write(tasksRef.child(task.id), task)
    }

    override suspend fun updateTask(task: TaskItem) {
        write(tasksRef.child(task.id), task)
    }

    override suspend fun addGap(gap: GapItem) {
        write(gapsRef.child(gap.id), gap)
    }

    override suspend fun setMessageAttachmentDone(messageId: String, done: Boolean) {
        val roomId = messageRoomIndex[messageId] ?: return
        update(
            messagesRef.child(roomId).child(messageId),
            mapOf(
                "attachmentDone" to done,
                "attachmentDoneAtMillis" to if (done) System.currentTimeMillis() else 0L,
            )
        )
    }

    override suspend fun clearMessageAttachment(messageId: String) {
        val roomId = messageRoomIndex[messageId] ?: return
        update(
            messagesRef.child(roomId).child(messageId),
            mapOf("attachmentKey" to "", "attachmentDeleted" to true)
        )
    }

    override suspend fun setTaskAttachmentDone(taskId: String, done: Boolean) {
        update(
            tasksRef.child(taskId),
            mapOf(
                "attachmentDone" to done,
                "attachmentDoneAtMillis" to if (done) System.currentTimeMillis() else 0L,
            )
        )
    }

    override suspend fun clearTaskAttachment(taskId: String) {
        update(
            tasksRef.child(taskId),
            mapOf("attachmentKey" to "", "attachmentDeleted" to true)
        )
    }

    override suspend fun updateDeletionSettings(settings: DeletionSettings) {
        write(settingsRef, settings)
    }

    override suspend fun resolveGap(gapId: String) {
        write(gapsRef.child(gapId).child("isResolved"), true)
    }

    /**
     * Isi data awal kalau database masih kosong. Dipanggil sekali saat
     * aplikasi mulai (dan sekali lagi setelah masuk, kalau aturan database
     * mengharuskan auth — tulis sebelum masuk akan ditolak).
     * Kalau database sudah berisi anggota, tidak melakukan apa-apa.
     */
    suspend fun seedIfEmpty(seed: BoardState) {
        try {
            val snapshot = membersRef.get().await()
            if (snapshot.exists() && snapshot.hasChildren()) return
            seed.members.forEach { write(membersRef.child(it.id), it) }
            seed.rooms.forEach { write(roomsRef.child(it.id), it) }
            seed.messages.forEach { write(messagesRef.child(it.roomId).child(it.id), it) }
            seed.tasks.forEach { write(tasksRef.child(it.id), it) }
            seed.gaps.forEach { write(gapsRef.child(it.id), it) }
            write(settingsRef, seed.deletionSettings)
        } catch (e: Exception) {
            // Mis. belum masuk (aturan auth != null) atau belum ada koneksi —
            // seed dicoba lagi setelah masuk (lihat KairosBaseApp).
            Log.w(TAG, "Seed Firebase ditunda: ${e.message}")
        }
    }

    // ---------- Bantuan internal ----------

    /** Tulis satu nilai; gagal (mis. belum masuk) hanya dicatat, tidak crash. */
    private fun write(ref: DatabaseReference, value: Any?) {
        ref.setValue(value).addOnFailureListener { e ->
            Log.w(TAG, "Gagal tulis ${ref.key}: ${e.message}")
        }
    }

    /** Update sebagian field; gagal hanya dicatat, tidak crash. */
    private fun update(ref: DatabaseReference, values: Map<String, Any>) {
        ref.updateChildren(values).addOnFailureListener { e ->
            Log.w(TAG, "Gagal update ${ref.key}: ${e.message}")
        }
    }

    /** Pasang listener daftar pada satu node dan salurkan isinya ke [flow]. */
    private fun <T> attachList(
        ref: DatabaseReference,
        flow: MutableStateFlow<List<T>>,
        decode: (DataSnapshot) -> T?,
    ) {
        ref.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                flow.value = snapshot.children.mapNotNull { child ->
                    try {
                        decode(child)
                    } catch (e: Exception) {
                        Log.w(TAG, "Lewati data rusak di ${ref.key}: ${e.message}")
                        null
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Listener ${ref.key} dibatalkan: ${error.message}")
            }
        })
    }

    /** Ubah satu anak snapshot menjadi model (lewat Map -> JSON -> model). */
    private inline fun <reified T> decodeChild(child: DataSnapshot): T? {
        val value = child.value ?: return null
        return json.decodeFromJsonElement(value.toJsonElement())
    }

    /** Ubah nilai mentah snapshot (Map/List/primitif) menjadi JsonElement. */
    private fun Any?.toJsonElement(): JsonElement = when (this) {
        null -> JsonNull
        is Map<*, *> -> JsonObject(
            entries.associate { (k, v) -> k.toString() to v.toJsonElement() }
        )
        is List<*> -> JsonArray(map { it.toJsonElement() })
        is String -> JsonPrimitive(this)
        is Boolean -> JsonPrimitive(this)
        is Number -> JsonPrimitive(this)
        else -> JsonPrimitive(toString())
    }

    companion object {
        private const val TAG = "FirebaseMessageBoard"
    }
}
