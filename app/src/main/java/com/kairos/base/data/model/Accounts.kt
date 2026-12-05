package com.kairos.base.data.model

import kotlinx.serialization.Serializable

/**
 * Jenis akun eksternal yang tersambung ke KairosBase (spesifikasi poin 15).
 * Hanya tiga jenis ini — Facebook dan Instagram TIDAK dibutuhkan (Bos).
 */
enum class AccountType {
    GMAIL, MUSE, YOUTUBE
}

enum class AccountStatus {
    /** Tersambung dan token masih berlaku (atau tidak pakai token). */
    CONNECTED,
    /** Token kedaluwarsa — perlu diperbarui (otomatis di belakang layar). */
    EXPIRED,
    /** Sengaja diputuskan oleh Bos (bisa disambungkan lagi). */
    DISCONNECTED,
}

/**
 * Satu akun eksternal yang tersambung ke aplikasi.
 *
 * Prinsip (spesifikasi poin 15): sambungkan SEKALI di awal, sesi tersimpan
 * di aplikasi, ganti akun tinggal ketuk — TIDAK ADA logout. Memutuskan
 * satu akun tidak pernah mengeluarkan akun lain.
 *
 * - Gmail: satu baris per alamat Gmail. Token OAuth tersimpan di sini
 *   (hari ini masih STUB — lihat OAuthStub; JANGAN PERNAH berisi token
 *   asli sampai alur OAuth Google yang sebenarnya dihubungkan).
 * - Muse: satu baris per agen (Maren, Arka, Wei Chan, Leila, Mini Chan,
 *   Mica, Momo, Lee). Tidak pakai token — akun Muse tersambung lewat
 *   papan pesan aplikasi sendiri ([handle] = Member.id di papan).
 * - YouTube: satu baris per channel (Kairos Titans, Rayo Nature,
 *   HollowSky, The Profit Engine). Token OAuth tersimpan di sini
 *   (hari ini masih STUB).
 */
@Serializable
data class ExternalAccount(
    val id: String,
    val type: AccountType,
    /** Label tampilan: alamat Gmail / nama channel / nama agen. */
    val label: String,
    /** Identitas kedua: handle channel YouTube, atau Member.id untuk Muse. */
    val handle: String = "",
    val status: AccountStatus = AccountStatus.CONNECTED,
    val connectedAtMillis: Long = 0,
    /** Kapan token kedaluwarsa (epoch millis); 0 = tidak kedaluwarsa / tidak pakai token. */
    val expiresAtMillis: Long = 0,
    /** Token akses OAuth — STUB hari ini, bukan token asli. */
    val accessToken: String = "",
    /** Token refresh OAuth — STUB hari ini, bukan token asli. */
    val refreshToken: String = "",
    /** true = akun aktif untuk tipenya (yang dipakai layar terkait). */
    val isActive: Boolean = false,
    /**
     * Kunci foto profil di FileStorage (spesifikasi poin 16); kosong =
     * pakai avatar bawaan (ikon + warna). Foto tersimpan DI APLIKASI.
     */
    val photoKey: String = "",
)
