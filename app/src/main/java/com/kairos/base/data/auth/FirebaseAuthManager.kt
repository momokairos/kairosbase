package com.kairos.base.data.auth

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * RENCANA — autentikasi lewat Firebase Auth (email + kata sandi).
 *
 * Kenapa Firebase Auth: menerima email provider APA SAJA secara bawaan —
 * Outlook, Gmail, Yahoo, dan lainnya — tanpa perlu kode khusus per
 * provider. Kata sandi di-hash dan disimpan Firebase, dan tersedia fitur
 * reset kata sandi lewat email.
 *
 * STATUS: kelas ini masih kerangka (stub). Sengaja TIDAK berisi kredensial
 * apa pun — tidak ada API key, tidak ada google-services.json di repo ini.
 *
 * CARA MENGHUBUNGKAN (dilakukan sekali, oleh Bos / yang memegang akun Google):
 * 1. Di Firebase Console, di project yang sama, buka Authentication →
 *    Sign-in method → aktifkan "Email/Password". (Tidak perlu mengaktifkan
 *    Google sign-in — email/kata sandi adalah jalur utama. Google sign-in
 *    boleh ditambah NANTI sebagai pilihan tambahan, jangan pernah sebagai
 *    satu-satunya cara masuk.)
 * 2. Letakkan `google-services.json` di `app/` (sudah ada di .gitignore).
 * 3. Di `app/build.gradle.kts`: hapus komentar pada baris
 *    `firebase-auth-ktx` di blok Firebase.
 * 4. Ganti isi tiap metode di bawah dengan kode Firebase yang sebenarnya
 *    (pola sudah ditulis sebagai komentar).
 * 5. Di [KairosBaseApp], ganti pembuatan auth dari [LocalAuthManager]
 *    menjadi `FirebaseAuthManager()`.
 *
 * PEMETAAN IDENTITAS: `AuthAccount.id` dari Firebase adalah UID Firebase
 * Auth. Saat mode Firebase aktif, UID ini harus dipetakan ke Member.id di
 * papan pesan (mis. simpan `/members/{uid}` di Realtime Database saat
 * pertama kali daftar) supaya pesan Bos tetap tercatat sebagai Bos.
 */
class FirebaseAuthManager : AuthManager {

    private val notConnected = IllegalStateException(
        "Firebase Auth belum dihubungkan. Ikuti README bagian 'Menghubungkan Firebase' " +
            "dan ganti stub ini dengan implementasi aslinya."
    )

    override val session: StateFlow<AuthAccount?> =
        MutableStateFlow<AuthAccount?>(null).asStateFlow()

    override suspend fun signUp(email: String, password: String): Result<AuthAccount> {
        // TODO Firebase:
        //   val result = Firebase.auth.createUserWithEmailAndPassword(email, password).await()
        //   val user = result.user ?: return Result.failure(...)
        //   return Result.success(AuthAccount(user.uid, user.email ?: email))
        // Catatan: Firebase Auth menerima email provider apa saja (Outlook,
        // Gmail, Yahoo, dll.) — tidak ada pembatasan domain.
        return Result.failure(notConnected)
    }

    override suspend fun signIn(email: String, password: String): Result<AuthAccount> {
        // TODO Firebase:
        //   val result = Firebase.auth.signInWithEmailAndPassword(email, password).await()
        //   val user = result.user ?: return Result.failure(...)
        //   return Result.success(AuthAccount(user.uid, user.email ?: email))
        return Result.failure(notConnected)
    }

    override suspend fun signOut() {
        // TODO Firebase: Firebase.auth.signOut()
        throw notConnected
    }
}
