package com.kairos.base.data.accounts

import com.kairos.base.data.model.AccountType
import com.kairos.base.data.model.ExternalAccount
import kotlinx.coroutines.flow.StateFlow

/**
 * Penyimpanan akun eksternal — satu antarmuka untuk SEMUA backend
 * (spesifikasi poin 15: multi-akun tanpa logout).
 *
 * Aturan yang dijaga di sini:
 * - Akun yang tersambung TETAP tersambung sampai Bos sendiri yang
 *   memutuskannya — tidak ada logout otomatis, tidak ada logout massal.
 * - Memutuskan satu akun tidak pernah mengeluarkan akun lain.
 * - Per tipe akun (Gmail / Muse / YouTube) hanya SATU yang aktif —
 *   ganti akun aktif tinggal ketuk ([setActive]), tanpa login ulang.
 *
 * Implementasi yang tersedia:
 * - [LocalAccountStore]: akun tersimpan di file JSON lokal (`accounts.json`).
 *   Dipakai sebagai default sampai backend bersama dihubungkan.
 * - [RemoteAccountStore]: rencana penyimpanan bersama (stub).
 */
interface AccountStore {
    /** Semua akun eksternal yang pernah disambungkan. */
    val accounts: StateFlow<List<ExternalAccount>>

    /** Akun aktif untuk satu tipe (null = belum ada yang aktif). */
    fun activeAccount(type: AccountType): StateFlow<ExternalAccount?>

    /** Sambungkan akun baru (atau sambung ulang yang pernah diputus). */
    suspend fun connect(account: ExternalAccount)

    /**
     * Putuskan satu akun: hapus sesi/tokennya dari penyimpanan.
     * Akun lain TIDAK ikut keluar. Untuk Muse, anggota tetap ada di
     * papan pesan — yang diputus hanya tautan di layar Akun.
     */
    suspend fun disconnect(accountId: String)

    /**
     * Ganti akun aktif untuk tipenya — satu ketuk, tanpa login ulang,
     * tanpa mengeluarkan akun lain.
     */
    suspend fun setActive(accountId: String)

    /** Simpan perubahan satu akun (mis. status / token baru). */
    suspend fun update(account: ExternalAccount)

    /**
     * Perbarui token akun yang kedaluwarsa secara diam-diam (silent refresh).
     * Kembalikan true kalau sesi kembali berlaku. Akun Muse tidak pakai
     * token — selalu kembalikan true.
     */
    suspend fun refreshIfExpired(accountId: String): Boolean

    /** Dipakai sekali saat pertama kali aplikasi dipasang: isi data awal. */
    suspend fun seedIfEmpty(seed: List<ExternalAccount>)
}
