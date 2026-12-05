package com.kairos.base.data.accounts

import java.util.UUID

/**
 * Alur OAuth Google (Gmail + YouTube) — STUB.
 *
 * STATUS: semua fungsi di bawah MENGEMBALIKAN TOKEN PALSU ("stub_...").
 * Tidak ada panggilan jaringan, tidak ada client ID, tidak ada token asli
 * di mana pun di kode ini. Sengaja — supaya aplikasi bisa dibangun dan
 * diuji ujung-ke-ujung tanpa kredensial Google.
 *
 * CARA MENJADI ASLI (dilakukan sekali, oleh Bos / yang memegang akun
 * Google — lihat README bagian "Multi-akun tanpa logout"):
 * 1. Google Cloud Console → buat project → aktifkan Gmail API dan
 *    YouTube Data API v3.
 * 2. APIs & Services → Credentials → buat OAuth client ID (tipe Android,
 *    package com.kairos.base + SHA-1). Client ID BUKAN rahasia — boleh
 *    di BuildConfig; client secret TIDAK BOLEH ada di aplikasi Android.
 * 3. Ganti [signIn] dengan alur Authorization Code + PKCE (library AppAuth):
 *    buka browser sistem (Custom Tabs) ke accounts.google.com/o/oauth2/v2/auth
 *    dengan scope di bawah, tangkap redirect `com.kairos.base:/oauth2redirect`,
 *    tukar authorization code dengan token di https://oauth2.googleapis.com/token.
 * 4. Ganti [refresh] dengan grant_type=refresh_token ke endpoint yang sama.
 * 5. Simpan token asli ke EncryptedSharedPreferences (bukan accounts.json).
 * 6. Minta persetujuan Google (OAuth consent screen): scope Gmail readonly
 *    dan YouTube readonly adalah scope sensitif — Google meninjau aplikasi
 *    sebelum dipakai akun di luar penguji. Sampai disetujui, hanya akun
 *    penguji (test users) yang bisa tersambung.
 *
 * SCOPE yang dipakai (readonly — aplikasi hanya MEMBACA, tidak mengirim
 * atau mengubah apa pun di Gmail/YouTube Bos):
 */
object GoogleOAuthStub {

    /** Gmail: hanya baca pesan (untuk melihat inbox akun channel, dll.). */
    val GMAIL_SCOPES = listOf("https://www.googleapis.com/auth/gmail.readonly")

    /** YouTube: hanya baca data channel (judul, jumlah subscriber, video). */
    val YOUTUBE_SCOPES = listOf("https://www.googleapis.com/auth/youtube.readonly")

    /** Umur token akses STUB: 1 jam (3600 detik), seperti token Google asli. */
    const val STUB_TOKEN_TTL_SECONDS = 3600L

    data class OAuthTokens(
        val accessToken: String,
        val refreshToken: String,
        val expiresInSeconds: Long,
    )

    /**
     * STUB "masuk OAuth": mengembalikan token PALSU untuk [email]/[scopes].
     * Ganti dengan alur AppAuth yang sebenarnya (lihat komentar di atas).
     */
    suspend fun signIn(email: String, scopes: List<String>): OAuthTokens {
        // TODO OAuth asli: Custom Tabs + AppAuth, authorization code + PKCE.
        //   Token di bawah ini PALSU — jangan pernah dikirim ke Google.
        val scopeTag = if (scopes.any { it.contains("youtube") }) "yt" else "gmail"
        return OAuthTokens(
            accessToken = "stub_${scopeTag}_access_${UUID.randomUUID()}",
            refreshToken = "stub_${scopeTag}_refresh_${UUID.randomUUID()}",
            expiresInSeconds = STUB_TOKEN_TTL_SECONDS,
        )
    }

    /**
     * STUB "perbarui token diam-diam": mengembalikan token akses PALSU baru.
     * Ganti dengan grant_type=refresh_token ke oauth2.googleapis.com/token.
     */
    suspend fun refresh(refreshToken: String): OAuthTokens? {
        if (!refreshToken.startsWith("stub_")) return null
        // TODO OAuth asli: POST grant_type=refresh_token + client_id (PKCE,
        //   tanpa client secret) ke https://oauth2.googleapis.com/token.
        val scopeTag = if (refreshToken.contains("_yt_")) "yt" else "gmail"
        return OAuthTokens(
            accessToken = "stub_${scopeTag}_access_${UUID.randomUUID()}",
            refreshToken = refreshToken, // refresh token Google bisa dipakai berulang
            expiresInSeconds = STUB_TOKEN_TTL_SECONDS,
        )
    }
}

/**
 * Channel YouTube Kairos (spesifikasi poin 15) — daftar yang bisa
 * disambungkan dari layar Akun. Menambah channel baru tinggal tambah
 * satu baris di sini; tidak ada batas jumlah channel.
 */
object YouTubeChannels {
    data class Channel(val name: String, val handle: String)

    val KNOWN = listOf(
        Channel("Kairos Titans", "@kairostitans"),
        Channel("Rayo Nature", "@rayonature"),
        Channel("HollowSky", "@hollowsky359"),
        Channel("The Profit Engine", "@theprofitengine9"),
    )
}
