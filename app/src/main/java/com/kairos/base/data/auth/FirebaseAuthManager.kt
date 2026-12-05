package com.kairos.base.data.auth

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

/**
 * Autentikasi lewat Firebase Auth (email + kata sandi) — v0.3.0, AKTIF.
 *
 * Kenapa Firebase Auth: menerima email provider APA SAJA secara bawaan —
 * Outlook, Gmail, Yahoo, dan lainnya — tanpa perlu kode khusus per
 * provider. Kata sandi di-hash dan disimpan Firebase, dan tersedia fitur
 * reset kata sandi lewat email. Tidak perlu mengaktifkan Google sign-in —
 * email/kata sandi adalah jalur utama (dan satu-satunya).
 *
 * PEMETAAN IDENTITAS (penting): `AuthAccount.id` dari Firebase adalah UID
 * Firebase Auth — BUKAN Member.id di papan pesan. Untuk v0.3.0, satu
 * perangkat = satu akun Firebase = Member "bos" (moderator): repository
 * tetap memakai currentUserId = "bos", dan akun Firebase di sini hanya
 * menjadi kredensial transport supaya aturan database/storage
 * (`auth != null`) terpenuhi. Kalau nanti tiap agen masuk dengan akun
 * Firebase sendiri, UID masing-masing harus dipetakan ke Member.id
 * (mis. simpan `/members/{uid}` di Realtime Database saat pertama kali
 * daftar) — itu langkah berikut, bukan v0.3.0.
 *
 * [LocalAuthManager] tetap ada sebagai fallback kalau Firebase tidak
 * terkonfigurasi (mis. google-services.json tidak ada).
 */
class FirebaseAuthManager : AuthManager {

    private val auth = FirebaseAuth.getInstance()

    private val _session = MutableStateFlow(
        auth.currentUser?.let { AuthAccount(it.uid, it.email ?: "") }
    )
    override val session: StateFlow<AuthAccount?> = _session.asStateFlow()

    private val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        _session.value = user?.let { AuthAccount(it.uid, it.email ?: "") }
    }

    init {
        auth.addAuthStateListener(listener)
    }

    override suspend fun signUp(email: String, password: String): Result<AuthAccount> {
        return try {
            val result = auth.createUserWithEmailAndPassword(
                email.trim().lowercase(), password
            ).await()
            val user = result.user
                ?: return Result.failure(
                    IllegalStateException("Pendaftaran gagal — pengguna tidak terbentuk.")
                )
            Result.success(AuthAccount(user.uid, user.email ?: email))
        } catch (e: Exception) {
            // Mis. Email/Password belum diaktifkan di console, email sudah
            // dipakai, atau kata sandi kurang dari 6 karakter.
            Result.failure(e)
        }
    }

    override suspend fun signIn(email: String, password: String): Result<AuthAccount> {
        return try {
            val result = auth.signInWithEmailAndPassword(
                email.trim().lowercase(), password
            ).await()
            val user = result.user
                ?: return Result.failure(
                    IllegalStateException("Masuk gagal — pengguna tidak ditemukan.")
                )
            Result.success(AuthAccount(user.uid, user.email ?: email))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun signOut() {
        auth.signOut()
    }
}
