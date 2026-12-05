package com.kairos.base.data.accounts

import com.kairos.base.data.model.AccountType
import com.kairos.base.data.model.ExternalAccount
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * RENCANA — penyimpanan akun bersama (mis. di Firebase Realtime Database
 * / Firestore) supaya akun yang tersambung di HP Bos juga terlihat di
 * perangkat lain.
 *
 * STATUS: kelas ini masih kerangka (stub), mengikuti pola yang sama dengan
 * FirebaseMessageBoard / FirebaseStorageStore. Sengaja TIDAK berisi
 * kredensial apa pun — tidak ada API key, tidak ada URL, tidak ada token.
 *
 * CARA MENGHUBUNGKAN (setelah Firebase aktif — lihat README):
 * 1. Simpan akun di `/accounts/{type}/{accountId}` (Realtime Database)
 *    atau koleksi `accounts` (Firestore). JANGAN simpan token akses di
 *    database bersama — token tetap di perangkat masing-masing
 *    (EncryptedSharedPreferences); yang disinkronkan hanya label, status,
 *    dan akun aktif.
 * 2. Ganti isi tiap metode di bawah dengan kode Firebase yang sebenarnya.
 * 3. Di [com.kairos.base.KairosBaseApp], ganti pembuatan store dari
 *    [LocalAccountStore] menjadi `RemoteAccountStore(databaseUrl)`.
 *
 * Sampai saat itu, [LocalAccountStore] adalah yang aktif: akun tersimpan
 * di `accounts.json` di perangkat ini saja.
 */
class RemoteAccountStore(
    /** URL database. JANGAN tulis URL asli di kode — isi dari BuildConfig /
     *  local.properties. */
    private val databaseUrl: String,
) : AccountStore {

    private val notConnected = IllegalStateException(
        "Firebase belum dihubungkan. Ikuti README bagian 'Menghubungkan Firebase' " +
            "dan ganti stub ini dengan implementasi aslinya."
    )

    override val accounts: StateFlow<List<ExternalAccount>> =
        MutableStateFlow<List<ExternalAccount>>(emptyList()).asStateFlow()

    override fun activeAccount(type: AccountType): StateFlow<ExternalAccount?> {
        // TODO Firebase: query /accounts/{type} whereChild("isActive") == true.
        return MutableStateFlow<ExternalAccount?>(null).asStateFlow()
    }

    override suspend fun connect(account: ExternalAccount) {
        // TODO Firebase: getReference("accounts").child(account.type.name)
        //   .child(account.id).setValue(account tanpa token).
        throw notConnected
    }

    override suspend fun disconnect(accountId: String) {
        // TODO Firebase: hapus node akun itu; akun lain tidak disentuh.
        throw notConnected
    }

    override suspend fun setActive(accountId: String) {
        // TODO Firebase: baca akun itu, set isActive=true untuknya dan
        //   isActive=false untuk akun lain dengan tipe yang sama (transaksi).
        throw notConnected
    }

    override suspend fun update(account: ExternalAccount) {
        // TODO Firebase: setValue(account tanpa token) pada node akun itu.
        throw notConnected
    }

    override suspend fun refreshIfExpired(accountId: String): Boolean {
        // TODO Firebase: token tidak disimpan bersama — refresh tetap jalan
        //   di perangkat lewat GoogleOAuthStub.refresh(), lalu update
        //   status akun di database bersama.
        throw notConnected
    }

    override suspend fun seedIfEmpty(seed: List<ExternalAccount>) {
        // TODO Firebase: tulis seed hanya kalau node /accounts masih kosong.
        throw notConnected
    }
}
