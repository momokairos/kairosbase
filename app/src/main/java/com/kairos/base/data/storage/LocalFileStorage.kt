package com.kairos.base.data.storage

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.util.UUID

/**
 * Penyimpanan berkas lokal: semua berkas disimpan di folder `attachments/`
 * di dalam penyimpanan internal aplikasi.
 *
 * - Jalan mandiri: tanpa server, tanpa akun, tanpa internet.
 * - Berkas HANYA ada di perangkat ini — belum dibagikan ke anggota lain.
 *   Untuk berbagi antar perangkat, yang aktif adalah [FirebaseStorageStore]
 *   (lihat README bagian "Menghubungkan Firebase"); kelas ini juga
 *   dipakai sebagai cache lokal oleh FirebaseStorageStore.
 * - Nama file di disk: `<uuid>__<nama-asli-yang-dibersihkan>` supaya tidak
 *   bentrok dan tidak ada karakter jalur yang berbahaya.
 */
class LocalFileStorage(
    private val attachmentsDir: File,
) : FileStorage {

    override suspend fun store(name: String, mimeType: String, input: InputStream): StoredFile {
        return withContext(Dispatchers.IO) {
            attachmentsDir.mkdirs()
            val key = UUID.randomUUID().toString()
            val safeName = name.replace(Regex("[^A-Za-z0-9._-]+"), "_").take(80)
            val file = File(attachmentsDir, "${key}__$safeName")
            input.use { src ->
                file.outputStream().use { dst -> src.copyTo(dst) }
            }
            StoredFile(
                key = key,
                name = name,
                mimeType = mimeType.ifEmpty { "application/octet-stream" },
                sizeBytes = file.length(),
            )
        }
    }

    override suspend fun open(key: String): File? {
        return withContext(Dispatchers.IO) {
            attachmentsDir.listFiles()
                ?.firstOrNull { it.name.startsWith("${key}__") }
                ?.takeIf { it.exists() }
        }
    }

    override suspend fun delete(key: String): Boolean {
        return withContext(Dispatchers.IO) {
            open(key)?.delete() ?: true
        }
    }
}
