package com.kairos.base

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp
import com.kairos.base.data.SeedData
import com.kairos.base.data.accounts.LocalAccountStore
import com.kairos.base.data.auth.AuthManager
import com.kairos.base.data.auth.FirebaseAuthManager
import com.kairos.base.data.auth.LocalAuthManager
import com.kairos.base.data.board.BoardState
import com.kairos.base.data.board.FirebaseMessageBoard
import com.kairos.base.data.board.LocalMessageBoard
import com.kairos.base.data.board.MessageBoard
import com.kairos.base.data.repository.KairosRepository
import com.kairos.base.data.storage.FileStorage
import com.kairos.base.data.storage.FirebaseStorageStore
import com.kairos.base.data.storage.LocalFileStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

/**
 * Composition root (v0.3.0).
 *
 * MODE FIREBASE (dipakai kalau google-services.json ada di build):
 * - Papan pesan: [FirebaseMessageBoard] (Realtime Database — tersinkron
 *   antar perangkat, dengan cache offline).
 * - Berkas: [FirebaseStorageStore] (Firebase Storage + cache lokal).
 * - Auth: [FirebaseAuthManager] (email + kata sandi, provider apa saja).
 *
 * MODE LOKAL (fallback kalau Firebase tidak terkonfigurasi, mis. build
 * tanpa google-services.json):
 * - Papan: [LocalMessageBoard] (file `board.json` di filesDir).
 * - Berkas: [LocalFileStorage] (folder `attachments/`).
 * - Auth: [LocalAuthManager] (file `auth.json`).
 * Mode lokal jalan penuh tanpa server — data hanya ada di perangkat itu.
 *
 * MIGRASI: saat pertama kali jalan dalam mode Firebase, data lokal lama
 * (board.json dari v0.2, kalau ada) dinaikkan ke Firebase supaya tidak
 * hilang. Kalau board.json kosong, dipakai data awal [SeedData].
 *
 * IDENTITAS: repository tetap memakai currentUserId = "bos". Akun Firebase
 * Auth di sini hanya kredensial transport supaya aturan database/storage
 * (auth != null) terpenuhi — lihat [FirebaseAuthManager] untuk pemetaan
 * identitas multi-anggota (langkah berikut).
 */
class KairosBaseApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var repository: KairosRepository
        private set

    lateinit var authManager: AuthManager
        private set

    /** true kalau papan + berkas jalan lewat Firebase (tersinkron antar perangkat). */
    var firebaseMode: Boolean = false
        private set

    override fun onCreate() {
        super.onCreate()
        val useFirebase = isFirebaseConfigured()
        firebaseMode = useFirebase
        val boardFile = File(filesDir, "board.json")
        val attachmentsDir = File(filesDir, "attachments")
        val board: MessageBoard
        val storage: FileStorage
        if (useFirebase) {
            Log.i(TAG, "Mode Firebase aktif — papan & berkas tersinkron.")
            board = FirebaseMessageBoard(FIREBASE_DATABASE_URL)
            storage = FirebaseStorageStore(attachmentsDir)
            authManager = FirebaseAuthManager()
        } else {
            Log.i(TAG, "Firebase tidak terkonfigurasi — mode lokal (offline, per-perangkat).")
            board = LocalMessageBoard(boardFile)
            storage = LocalFileStorage(attachmentsDir)
            authManager = LocalAuthManager(File(filesDir, "auth.json"))
        }
        val accountStore = LocalAccountStore(File(filesDir, "accounts.json"))
        repository = KairosRepository(board, storage, accountStore, currentUserId = "bos")
        appScope.launch {
            seedBoard(board, boardFile)
            // Akun Muse awal: semua agen di papan sudah tersambung di layar
            // Akun (tanpa login — lewat papan pesan aplikasi sendiri).
            accountStore.seedIfEmpty(SeedData.seedMuseAccounts(System.currentTimeMillis()))
            // Token yang kedaluwarsa diperbarui diam-diam (tanpa login ulang).
            repository.refreshAllExpired()
            // Unggah ulang berkas yang sempat tertunda saat offline (mode Firebase).
            if (storage is FirebaseStorageStore) {
                val retried = storage.retryPendingUploads()
                if (retried > 0) {
                    Log.i(TAG, "$retried berkas tertunda berhasil diunggah ke Firebase Storage.")
                }
            }
            // Pembersihan otomatis saat aplikasi mulai (hanya jalan kalau
            // autoDelete aktif di Pengaturan Penghapus). Di mode Firebase,
            // ini juga menghapus objeknya di Storage, bukan hanya rujukan.
            repository.runAutoCleanup()
            // Seed ulang setelah masuk: aturan database yang mengharuskan
            // auth (auth != null) menolak tulis sebelum masuk. Begitu sesi
            // Firebase pertama terbentuk, coba seed sekali lagi (no-op
            // kalau database sudah terisi).
            if (useFirebase) {
                authManager.session.first { it != null }
                seedBoard(board, boardFile)
            }
        }
    }

    /**
     * Isi papan kalau masih kosong. Kalau ada data lokal lama (board.json
     * dari v0.2), data itu yang dinaikkan — supaya tidak hilang saat
     * pindah ke mode Firebase. Kalau tidak ada, pakai data awal.
     */
    private suspend fun seedBoard(board: MessageBoard, boardFile: File) {
        val localState = LocalMessageBoard.readStoredState(boardFile)
        val seed = if (localState != null &&
            (localState.members.isNotEmpty() || localState.rooms.isNotEmpty())
        ) {
            localState
        } else {
            BoardState(
                members = SeedData.members,
                rooms = SeedData.rooms,
                messages = SeedData.messages,
                tasks = SeedData.tasks,
                gaps = SeedData.gaps,
            )
        }
        when (board) {
            is FirebaseMessageBoard -> board.seedIfEmpty(seed)
            is LocalMessageBoard -> board.seedIfEmpty(seed)
        }
    }

    /**
     * Firebase terkonfigurasi kalau FirebaseApp berhasil diinisialisasi —
     * itu terjadi otomatis dari google-services.json saat aplikasi mulai.
     * Kalau file itu tidak ada di build (mis. build tanpa secret),
     * daftarnya kosong dan aplikasi jatuh ke mode lokal.
     */
    private fun isFirebaseConfigured(): Boolean {
        return try {
            FirebaseApp.getApps(this).isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private const val TAG = "KairosBaseApp"

        /** URL Realtime Database project kairosbase-bff1d (us-central1). */
        const val FIREBASE_DATABASE_URL =
            "https://kairosbase-bff1d-default-rtdb.firebaseio.com"
    }
}
