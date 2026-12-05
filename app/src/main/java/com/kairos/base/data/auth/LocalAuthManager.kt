package com.kairos.base.data.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import java.util.UUID

@Serializable
private data class StoredAccount(
    val id: String,
    val email: String,
    val passwordHash: String,
)

@Serializable
private data class AuthState(
    val accounts: List<StoredAccount> = emptyList(),
    val currentId: String? = null,
)

/**
 * Autentikasi lokal: email + kata sandi tersimpan di perangkat
 * (file `auth.json` di filesDir aplikasi).
 *
 * - Menerima email provider APA SAJA (Outlook, Gmail, Yahoo, dll.) —
 *   yang diperiksa hanya bentuk emailnya, bukan domainnya.
 * - Kata sandi minimal 6 karakter, disimpan sebagai hash SHA-256.
 * - Sesi tersimpan: aplikasi tetap masuk sampai Bos keluar.
 *
 * BATAS (jujur): ini BUKAN keamanan produksi. Hash SHA-256 tanpa salt
 * per-akun dan file tersimpan di perangkat hanya cukup untuk pemakaian
 * pertama / demo. Dipakai sebagai fallback kalau Firebase tidak
 * terkonfigurasi; kalau Firebase aktif, yang dipakai adalah
 * [FirebaseAuthManager] (Firebase Auth menangani hash, salt, dan reset
 * kata sandi dengan benar). Jangan pernah memakai auth lokal ini untuk
 * data sensitif.
 */
class LocalAuthManager(
    private val storageFile: File,
) : AuthManager {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val mutex = Mutex()

    private var state: AuthState = loadFromDisk()
    private val _session = MutableStateFlow(
        state.accounts.firstOrNull { it.id == state.currentId }
            ?.let { AuthAccount(it.id, it.email) }
    )
    override val session: StateFlow<AuthAccount?> = _session.asStateFlow()

    override suspend fun signUp(email: String, password: String): Result<AuthAccount> {
        val cleanEmail = email.trim().lowercase()
        val error = validationError(cleanEmail, password)
        if (error.isNotEmpty()) {
            return Result.failure(IllegalArgumentException(error))
        }
        return mutex.withLock {
            if (state.accounts.any { it.email == cleanEmail }) {
                return Result.failure(IllegalStateException("Email sudah terdaftar. Coba masuk."))
            }
            val account = StoredAccount(
                id = UUID.randomUUID().toString(),
                email = cleanEmail,
                passwordHash = hash(password),
            )
            state = state.copy(
                accounts = state.accounts + account,
                currentId = account.id,
            )
            persistLocked()
            val auth = AuthAccount(account.id, account.email)
            _session.value = auth
            Result.success(auth)
        }
    }

    override suspend fun signIn(email: String, password: String): Result<AuthAccount> {
        val cleanEmail = email.trim().lowercase()
        val account = state.accounts.firstOrNull { it.email == cleanEmail }
            ?: return Result.failure(IllegalStateException("Email belum terdaftar. Daftar dulu."))
        if (account.passwordHash != hash(password)) {
            return Result.failure(IllegalStateException("Kata sandi salah."))
        }
        mutex.withLock {
            state = state.copy(currentId = account.id)
            persistLocked()
        }
        val auth = AuthAccount(account.id, account.email)
        _session.value = auth
        return Result.success(auth)
    }

    override suspend fun signOut() {
        mutex.withLock {
            state = state.copy(currentId = null)
            persistLocked()
        }
        _session.value = null
    }

    private fun validationError(email: String, password: String): String {
        if (!isValidEmail(email)) {
            return "Email tidak valid. Bisa pakai email apa saja: Outlook, Gmail, Yahoo, dll."
        }
        if (password.length < 6) {
            return "Kata sandi minimal 6 karakter."
        }
        return ""
    }

    /**
     * Bentuk email saja yang diperiksa — domain TIDAK dibatasi.
     * Outlook, Gmail, Yahoo, dan provider lain semuanya diterima.
     */
    fun isValidEmail(email: String): Boolean {
        return Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$").matches(email)
    }

    private fun hash(password: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(password.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    private fun persistLocked() {
        try {
            storageFile.parentFile?.mkdirs()
            storageFile.writeText(json.encodeToString(state))
        } catch (_: Exception) {
            // Gagal simpan — sesi tetap ada di memori selama aplikasi berjalan.
        }
    }

    private fun loadFromDisk(): AuthState {
        return try {
            if (!storageFile.exists()) AuthState()
            else json.decodeFromString(storageFile.readText())
        } catch (_: Exception) {
            AuthState()
        }
    }
}
