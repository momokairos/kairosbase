package com.kairos.base.data.auth

import kotlinx.coroutines.flow.StateFlow

/** Akun yang sedang masuk. [id] dipakai sebagai identitas di papan pesan. */
data class AuthAccount(
    val id: String,
    val email: String,
)

/**
 * Autentikasi aplikasi — SATU antarmuka untuk semua backend.
 *
 * Aturan Bos (spesifikasi poin 14): pendaftaran/login menerima email
 * provider APA SAJA — Outlook, Gmail, Yahoo, dan lainnya. Jangan pernah
 * mengunci pendaftaran hanya ke Gmail / Google sign-in.
 *
 * Implementasi yang tersedia:
 * - [LocalAuthManager]: email + kata sandi di perangkat (lihat file itu
 *   untuk batasannya). Dipakai sebagai fallback kalau Firebase tidak
 *   terkonfigurasi.
 * - [FirebaseAuthManager]: Firebase Auth email/kata sandi (v0.3.0,
 *   AKTIF) — Firebase Auth memang menerima email provider apa saja
 *   secara bawaan.
 */
interface AuthManager {
    /** Akun yang sedang masuk; null = belum masuk. */
    val session: StateFlow<AuthAccount?>

    /** Daftar akun baru dengan email + kata sandi. Gagal kalau email sudah dipakai. */
    suspend fun signUp(email: String, password: String): Result<AuthAccount>

    /** Masuk dengan email + kata sandi. */
    suspend fun signIn(email: String, password: String): Result<AuthAccount>

    /** Keluar. */
    suspend fun signOut()
}
