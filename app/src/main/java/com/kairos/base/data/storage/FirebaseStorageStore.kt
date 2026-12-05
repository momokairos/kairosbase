package com.kairos.base.data.storage

import android.net.Uri
import android.util.Log
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.util.UUID

/**
 * Penyimpanan berkas bersama lewat Firebase Storage (v0.3.0 — AKTIF).
 *
 * Berkas (termasuk video) tersimpan DI APLIKASI dan bisa dibuka semua
 * anggota dari perangkat masing-masing — tanpa Google Drive, tanpa link
 * yang harus di-share satu per satu.
 *
 * STRUKTUR di bucket: `/attachments/{key}__{nama-asli}` — satu objek per
 * berkas. Metadata (nama, mime, ukuran) disimpan di pesan/tugas yang
 * merujuknya (lihat ChatMessage / TaskItem) — tidak perlu tabel terpisah.
 *
 * OFFLINE: setiap berkas yang diunggah juga disimpan sebagai salinan cache
 * di perangkat (folder yang sama dengan [LocalFileStorage], jadi berkas
 * yang sudah dibuka tetap bisa dibuka saat offline). Kalau unggah gagal
 * karena tidak ada koneksi, berkas TIDAK hilang: namanya dicatat di
 * `pending-uploads.json` dan diunggah ulang otomatis saat aplikasi mulai
 * ([retryPendingUploads]) atau saat berkas itu dibuka lagi. [LocalFileStorage]
 * tetap ada sebagai fallback kalau Firebase tidak terkonfigurasi.
 *
 * BATAS PAKET GRATIS (perlu dicatat ke Bos): paket gratis Firebase
 * (Spark) memberi penyimpanan Storage terbatas — sekitar 5 GB total dan
 * kuota unduh harian. Video besar dan banyak (satu klip 10 detik bisa
 * puluhan MB) akan cepat menghabiskan jatah itu — kalau sudah besar,
 * perlu paket berbayar (Blaze, bayar sesuai pemakaian). Lihat README.
 */
class FirebaseStorageStore(
    private val cacheDir: File,
) : FileStorage {

    private val storage = FirebaseStorage.getInstance()
    private val attachmentsRef = storage.reference.child("attachments")

    private val json = Json { ignoreUnknownKeys = true }
    private val pendingMutex = Mutex()
    private val pendingFile = File(cacheDir, "pending-uploads.json")
    private var pending: MutableSet<String> = loadPending()

    override suspend fun store(name: String, mimeType: String, input: InputStream): StoredFile {
        val key = UUID.randomUUID().toString()
        val safeName = name.replace(Regex("[^A-Za-z0-9._-]+"), "_").take(80)
        val objectName = "${key}__$safeName"
        // 1) Salin dulu ke cache lokal (streaming, tanpa memuat video ke RAM).
        val cacheFile = File(cacheDir, objectName)
        withContext(Dispatchers.IO) {
            cacheDir.mkdirs()
            input.use { src ->
                cacheFile.outputStream().use { dst -> src.copyTo(dst) }
            }
        }
        // 2) Unggah dari cache. Kalau gagal (mis. offline), catat sebagai
        //    tertunda — berkas tetap ada di cache dan pesan tetap bisa dibuat.
        try {
            attachmentsRef.child(objectName).putFile(Uri.fromFile(cacheFile)).await()
        } catch (e: Exception) {
            pendingMutex.withLock {
                pending += objectName
                savePendingLocked()
            }
            Log.w(TAG, "Unggah '$name' tertunda (offline?): ${e.message}")
        }
        return StoredFile(
            key = key,
            name = name,
            mimeType = mimeType.ifEmpty { "application/octet-stream" },
            sizeBytes = cacheFile.length(),
        )
    }

    override suspend fun open(key: String): File? {
        // 1) Cache lokal dulu — berkas yang sudah pernah dibuka/diunggah
        //    tetap bisa dibuka saat offline.
        val cached = cacheFileFor(key)
        if (cached != null) {
            if (pending.contains(cached.name)) retryUpload(cached.name)
            return cached
        }
        // 2) Belum ada di cache — unduh dari Storage, lalu simpan ke cache.
        return try {
            val ref = attachmentsRef.listAll().await().items
                .firstOrNull { it.name.startsWith("${key}__") } ?: return null
            val target = withContext(Dispatchers.IO) {
                cacheDir.mkdirs()
                File(cacheDir, ref.name)
            }
            ref.getFile(target).await()
            target.takeIf { it.exists() }
        } catch (e: Exception) {
            Log.w(TAG, "Gagal mengunduh lampiran $key: ${e.message}")
            null
        }
    }

    override suspend fun delete(key: String): Boolean {
        return try {
            val items = attachmentsRef.listAll().await().items
                .filter { it.name.startsWith("${key}__") }
            for (item in items) {
                try {
                    item.delete().await()
                } catch (e: Exception) {
                    Log.w(TAG, "Gagal hapus remote ${item.name}: ${e.message}")
                }
            }
            withContext(Dispatchers.IO) { cacheFileFor(key)?.delete() }
            pendingMutex.withLock {
                pending.removeAll { it.startsWith("${key}__") }
                savePendingLocked()
            }
            true
        } catch (e: Exception) {
            // Mis. offline — hapus cache lokal saja; objek remote jadi yatim
            // dan perlu dibersihkan manual dari console kalau perlu.
            Log.w(TAG, "Gagal hapus remote $key (offline?): ${e.message}")
            withContext(Dispatchers.IO) { cacheFileFor(key)?.delete() } ?: true
        }
    }

    /**
     * Unggah ulang semua berkas yang sempat tertunda. Dipanggil saat
     * aplikasi mulai (lihat KairosBaseApp). Kembalikan jumlah yang berhasil.
     */
    suspend fun retryPendingUploads(): Int {
        val todo = pendingMutex.withLock { pending.toList() }
        var done = 0
        for (objectName in todo) {
            val file = File(cacheDir, objectName)
            if (!file.exists()) {
                pendingMutex.withLock {
                    pending -= objectName
                    savePendingLocked()
                }
                continue
            }
            if (retryUpload(objectName)) done++
        }
        return done
    }

    /** Coba unggah satu objek dari cache; true kalau sudah ada di Storage. */
    private suspend fun retryUpload(objectName: String): Boolean {
        val file = File(cacheDir, objectName)
        if (!file.exists()) return false
        return try {
            attachmentsRef.child(objectName).putFile(Uri.fromFile(file)).await()
            pendingMutex.withLock {
                pending -= objectName
                savePendingLocked()
            }
            true
        } catch (e: Exception) {
            Log.w(TAG, "Unggah ulang $objectName gagal: ${e.message}")
            false
        }
    }

    private suspend fun cacheFileFor(key: String): File? {
        return withContext(Dispatchers.IO) {
            cacheDir.listFiles()
                ?.firstOrNull { it.name.startsWith("${key}__") }
                ?.takeIf { it.exists() }
        }
    }

    private fun loadPending(): MutableSet<String> {
        return try {
            if (!pendingFile.exists()) mutableSetOf()
            else json.decodeFromString<Set<String>>(pendingFile.readText()).toMutableSet()
        } catch (_: Exception) {
            mutableSetOf()
        }
    }

    private fun savePendingLocked() {
        try {
            cacheDir.mkdirs()
            pendingFile.writeText(json.encodeToString(pending))
        } catch (_: Exception) {
            // Gagal mencatat antrean — unggahan tertunda tidak terlacak,
            // tapi berkasnya sendiri tetap ada di cache.
        }
    }

    companion object {
        private const val TAG = "FirebaseStorageStore"
    }
}
