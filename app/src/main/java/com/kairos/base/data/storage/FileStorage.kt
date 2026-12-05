package com.kairos.base.data.storage

import java.io.File
import java.io.InputStream

/** Satu berkas yang sudah tersimpan. [key] dipakai untuk mengambilnya lagi. */
data class StoredFile(
    val key: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
)

/**
 * Penyimpanan berkas aplikasi — SATU antarmuka untuk semua backend.
 *
 * Aturan Bos (spesifikasi poin 11): berkas apa pun — termasuk video —
 * disimpan DI APLIKASI, bukan di Google Drive. Tidak ada link Drive.
 *
 * Implementasi yang tersedia:
 * - [LocalFileStorage]: berkas disimpan di penyimpanan internal perangkat
 *   (folder `attachments/` di filesDir). Jalan mandiri tanpa server.
 *   Dipakai sebagai fallback kalau Firebase tidak terkonfigurasi, dan
 *   sebagai cache lokal untuk [FirebaseStorageStore].
 * - [FirebaseStorageStore]: penyimpanan bersama lewat Firebase Storage
 *   (v0.3.0, AKTIF — lihat file itu + README bagian "Menghubungkan
 *   Firebase").
 */
interface FileStorage {

    /** Simpan isi [input] sebagai berkas bernama [name]. Kembalikan kuncinya. */
    suspend fun store(name: String, mimeType: String, input: InputStream): StoredFile

    /** Ambil file lokal untuk [key]; null kalau tidak ada. */
    suspend fun open(key: String): File?

    /** Hapus berkas [key]; true kalau berhasil / sudah tidak ada. */
    suspend fun delete(key: String): Boolean

    companion object {
        /** Tampilan ukuran yang enak dibaca, mis. "154 MB", "820 KB". */
        fun displaySize(bytes: Long): String {
            if (bytes < 1024) return "$bytes B"
            val kb = bytes / 1024.0
            if (kb < 1024) return "%.0f KB".format(kb)
            val mb = kb / 1024.0
            if (mb < 1024) return "%.1f MB".format(mb)
            return "%.2f GB".format(mb / 1024.0)
        }
    }
}
