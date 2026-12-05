package com.kairos.base

import android.app.Application
import com.kairos.base.data.SeedData
import com.kairos.base.data.accounts.LocalAccountStore
import com.kairos.base.data.auth.AuthManager
import com.kairos.base.data.auth.LocalAuthManager
import com.kairos.base.data.board.BoardState
import com.kairos.base.data.board.LocalMessageBoard
import com.kairos.base.data.repository.KairosRepository
import com.kairos.base.data.storage.LocalFileStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/**
 * Composition root.
 *
 * Papan pesan default: [LocalMessageBoard] (file `board.json` di filesDir).
 * Penyimpanan berkas default: [LocalFileStorage] (folder `attachments/`).
 * Autentikasi default: [LocalAuthManager] (file `auth.json`).
 * Akun eksternal default: [LocalAccountStore] (file `accounts.json`).
 * Untuk beralih ke Firebase, ganti pembuatan [board], [storage], dan
 * [authManager] di bawah dengan `FirebaseMessageBoard(databaseUrl)`,
 * `FirebaseStorageStore()`, dan `FirebaseAuthManager()` — lihat README
 * bagian "Menghubungkan Firebase". Jangan tulis URL/kunci apa pun di sini.
 */
class KairosBaseApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var repository: KairosRepository
        private set

    lateinit var authManager: AuthManager
        private set

    override fun onCreate() {
        super.onCreate()
        val boardFile = File(filesDir, "board.json")
        val board = LocalMessageBoard(boardFile)
        val storage = LocalFileStorage(File(filesDir, "attachments"))
        val accountStore = LocalAccountStore(File(filesDir, "accounts.json"))
        repository = KairosRepository(board, storage, accountStore, currentUserId = "bos")
        authManager = LocalAuthManager(File(filesDir, "auth.json"))
        appScope.launch {
            board.seedIfEmpty(
                BoardState(
                    members = SeedData.members,
                    rooms = SeedData.rooms,
                    messages = SeedData.messages,
                    tasks = SeedData.tasks,
                    gaps = SeedData.gaps,
                )
            )
            // Akun Muse awal: semua agen di papan sudah tersambung di layar
            // Akun (tanpa login — lewat papan pesan aplikasi sendiri).
            accountStore.seedIfEmpty(SeedData.seedMuseAccounts(System.currentTimeMillis()))
            // Token yang kedaluwarsa diperbarui diam-diam (tanpa login ulang).
            repository.refreshAllExpired()
            // Pembersihan otomatis saat aplikasi mulai (hanya jalan kalau
            // autoDelete aktif di Pengaturan Penghapus).
            repository.runAutoCleanup()
        }
    }
}
