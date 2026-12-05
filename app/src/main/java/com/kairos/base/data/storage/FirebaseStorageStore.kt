package com.kairos.base.data.storage

import java.io.File
import java.io.InputStream

/**
 * RENCANA — penyimpanan berkas bersama lewat Firebase Storage.
 *
 * Kenapa Firebase Storage: berkas (termasuk video) tersimpan DI APLIKASI,
 * bisa dibuka semua anggota dari perangkat masing-masing — tanpa Google
 * Drive, tanpa link yang harus di-share satu per satu.
 *
 * STATUS: kelas ini masih kerangka (stub). Sengaja TIDAK berisi kredensial
 * apa pun — tidak ada API key, tidak ada bucket, tidak ada
 * google-services.json di repo ini.
 *
 * CARA MENGHUBUNGKAN (dilakukan sekali, oleh Bos / yang memegang akun Google):
 * 1. Di Firebase Console, di project yang sama dengan Realtime Database,
 *    aktifkan Storage. Pilih lokasi bucket yang sama (asia-southeast1).
 * 2. Atur Rules Storage agar hanya pengguna yang masuk (auth) yang bisa
 *    baca/tulis, contoh:
 *        rules_version = '2';
 *        service firebase.storage {
 *          match /b/{bucket}/o {
 *            match /{allPaths=**} {
 *              allow read, write: if request.auth != null;
 *            }
 *          }
 *        }
 * 3. Letakkan `google-services.json` di `app/` (sudah ada di .gitignore).
 * 4. Di `app/build.gradle.kts`: hapus komentar pada baris Firebase
 *    (firebase-bom + firebase-storage-ktx).
 * 5. Ganti isi tiap metode di bawah dengan kode Firebase yang sebenarnya.
 *    Polanya sudah ditulis sebagai komentar di tiap metode.
 * 6. Di [KairosBaseApp], ganti pembuatan storage dari [LocalFileStorage]
 *    menjadi `FirebaseStorageStore()`.
 *
 * STRUKTUR yang diusulkan di bucket:
 *    /attachments/{key}__{nama-asli}   (satu objek per berkas)
 * Metadata (nama, mime, ukuran) disimpan di pesan/tugas yang merujuknya
 * (lihat ChatMessage / TaskItem) — tidak perlu tabel metadata terpisah.
 *
 * BATAS PAKET GRATIS (perlu dicatat ke Bos): paket gratis Firebase
 * (Spark) memberi penyimpanan Storage terbatas — sekitar 5 GB total dan
 * kuota unduh harian. Video besar dan banyak (satu klip 10 detik bisa
 * puluhan MB) akan cepat menghabiskan jatah itu — kalau sudah besar,
 * perlu paket berbayar (Blaze, bayar sesuai pemakaian). Lihat README.
 */
class FirebaseStorageStore : FileStorage {

    private val notConnected = IllegalStateException(
        "Firebase Storage belum dihubungkan. Ikuti README bagian " +
            "'Menghubungkan Firebase' dan ganti stub ini dengan implementasi aslinya."
    )

    override suspend fun store(name: String, mimeType: String, input: InputStream): StoredFile {
        // TODO Firebase:
        //   val key = UUID.randomUUID().toString()
        //   val ref = Firebase.storage.reference.child("attachments/${key}__$name")
        //   ref.putStream(input).await()
        //   val meta = ref.metadata.await()
        //   return StoredFile(key, name, mimeType, meta.sizeBytes)
        throw notConnected
    }

    override suspend fun open(key: String): File? {
        // TODO Firebase: unduh ke file lokal sementara, lalu kembalikan File itu:
        //   val tmp = File.createTempFile("kairos-", null, cacheDir)
        //   Firebase.storage.reference.child("attachments")
        //       .listAll().await().items.firstOrNull { it.name.startsWith("${key}__") }
        //       ?.getFile(tmp)?.await()
        //   return tmp
        // Catatan: untuk video besar, lebih baik streaming pakai URL unduh
        // (ref.downloadUrl) dan pemutar Media3, bukan unduh penuh dulu.
        throw notConnected
    }

    override suspend fun delete(key: String): Boolean {
        // TODO Firebase: cari objek dengan prefix "${key}__" lalu ref.delete().await()
        throw notConnected
    }
}
