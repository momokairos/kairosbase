package com.kairos.base.data.accounts

import com.kairos.base.data.model.AccountStatus
import com.kairos.base.data.model.AccountType
import com.kairos.base.data.model.ExternalAccount
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
private data class AccountStoreState(
    val accounts: List<ExternalAccount> = emptyList(),
)

/**
 * Penyimpanan akun lokal: semua akun tersimpan di memori dan disalin ke
 * satu file JSON ([storageFile], default `accounts.json` di filesDir
 * aplikasi) — pola yang sama dengan `board.json` dan `auth.json`.
 *
 * - Jalan mandiri: tanpa server, tanpa internet.
 * - Tidak ada batas jumlah akun — sambungkan berapa Gmail / channel pun bisa.
 * - Sesi bertahan sampai Bos sendiri yang memutusnya.
 *
 * CATATAN KEAMANAN (jujur): file ini tersimpan sebagai JSON biasa di
 * penyimpanan internal aplikasi — cukup untuk token STUB hari ini, tapi
 * SEBELUM token OAuth asli disimpan di sini, pindahkan penyimpanan token
 * ke EncryptedSharedPreferences (AndroidX Security) / Android Keystore.
 * Token yang kedaluwarsa diperbarui diam-diam lewat [refreshIfExpired]
 * memakai [GoogleOAuthStub]; tidak pernah meminta Bos login ulang.
 */
class LocalAccountStore(
    private val storageFile: File,
) : AccountStore {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _accounts = MutableStateFlow(loadFromDisk().accounts)
    override val accounts: StateFlow<List<ExternalAccount>> = _accounts.asStateFlow()

    override fun activeAccount(type: AccountType): StateFlow<ExternalAccount?> {
        return _accounts
            .map { list -> list.firstOrNull { it.type == type && it.isActive } }
            .stateIn(scope, SharingStarted.Eagerly, null)
    }

    override suspend fun connect(account: ExternalAccount) {
        mutex.withLock {
            val existing = _accounts.value.firstOrNull { it.id == account.id }
            if (existing != null) {
                // Sambung ulang: akun lama hidup lagi dengan sesi baru.
                _accounts.update { list ->
                    list.map {
                        if (it.id == account.id) {
                            account.copy(isActive = it.isActive || noActiveOfType(account.type))
                        } else it
                    }
                }
            } else {
                _accounts.update { list ->
                    list + account.copy(
                        isActive = account.isActive || noActiveOfType(account.type),
                    )
                }
            }
            persistLocked()
        }
    }

    override suspend fun disconnect(accountId: String) {
        mutex.withLock {
            val target = _accounts.value.firstOrNull { it.id == accountId } ?: return
            // Putuskan HANYA akun ini: token dihapus, akun lain tidak disentuh.
            // Kalau yang diputus adalah akun aktif, akun lain yang masih
            // tersambung (kalau ada) jadi aktif — tidak pernah kosong paksa.
            val rest = _accounts.value.filter { it.id != accountId }
            val wasActive = target.isActive
            val replacementActive = if (wasActive) {
                rest.firstOrNull { it.type == target.type && it.status == AccountStatus.CONNECTED }
            } else null
            _accounts.value = rest.map {
                if (it.id == replacementActive?.id) it.copy(isActive = true) else it
            }
            persistLocked()
        }
    }

    override suspend fun setActive(accountId: String) {
        mutex.withLock {
            val target = _accounts.value.firstOrNull { it.id == accountId } ?: return
            if (target.status != AccountStatus.CONNECTED) return
            _accounts.update { list ->
                list.map {
                    when {
                        it.id == accountId -> it.copy(isActive = true)
                        it.type == target.type -> it.copy(isActive = false)
                        else -> it
                    }
                }
            }
            persistLocked()
        }
    }

    override suspend fun update(account: ExternalAccount) {
        mutex.withLock {
            _accounts.update { list ->
                list.map { if (it.id == account.id) account else it }
            }
            persistLocked()
        }
    }

    override suspend fun refreshIfExpired(accountId: String): Boolean {
        val account = _accounts.value.firstOrNull { it.id == accountId } ?: return false
        // Akun Muse tidak pakai token — selalu dianggap berlaku.
        if (account.type == AccountType.MUSE) return true
        val now = System.currentTimeMillis()
        val expired = account.status == AccountStatus.EXPIRED ||
            (account.expiresAtMillis > 0 && now >= account.expiresAtMillis)
        if (!expired) return true
        // Token STUB tidak bisa diperbarui ke token asli — tandai kedaluwarsa
        // supaya UI menawari sambung ulang. Begitu OAuth asli dihubungkan,
        // ganti blok ini dengan GoogleOAuthStub.refresh() yang sebenarnya.
        if (!account.refreshToken.startsWith("stub_")) return false
        val refreshed = GoogleOAuthStub.refresh(account.refreshToken)
        if (refreshed == null) {
            update(account.copy(status = AccountStatus.EXPIRED))
            return false
        }
        update(
            account.copy(
                accessToken = refreshed.accessToken,
                refreshToken = refreshed.refreshToken,
                expiresAtMillis = now + refreshed.expiresInSeconds * 1000L,
                status = AccountStatus.CONNECTED,
            )
        )
        return true
    }

    override suspend fun seedIfEmpty(seed: List<ExternalAccount>) {
        mutex.withLock {
            if (_accounts.value.isEmpty()) {
                _accounts.value = seed
                persistLocked()
            }
        }
    }

    private fun noActiveOfType(type: AccountType): Boolean {
        return _accounts.value.none { it.type == type && it.isActive }
    }

    private fun persistLocked() {
        try {
            storageFile.parentFile?.mkdirs()
            storageFile.writeText(
                json.encodeToString(AccountStoreState(accounts = _accounts.value))
            )
        } catch (_: Exception) {
            // Gagal simpan — data tetap ada di memori selama aplikasi berjalan.
        }
    }

    private fun loadFromDisk(): AccountStoreState {
        return try {
            if (!storageFile.exists()) AccountStoreState()
            else json.decodeFromString(storageFile.readText())
        } catch (_: Exception) {
            AccountStoreState()
        }
    }
}
