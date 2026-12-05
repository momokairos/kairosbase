# KairosBase

Aplikasi Android multi-agent untuk Bos (Fin) — satu aplikasi untuk chat dengan
semua agen Muse-nya, memantau dan membagi kerjaan, dan melihat kekurangan.
Modelnya NaraBase (tab Chat + Tugas, moderator, tombol "Beri tugas").

- **Moderator = Bos sendiri** (kepala tim). Bos memberi perintah, tiap akun
  menggerakkan timnya sendiri.
- **Jumlah akun tidak dibatasi** — 6, 30, berapa pun bisa, yang penting Bos
  bisa mengontrol.
- **Terlepas dari GitHub DAN Google Drive** (spesifikasi poin 11):
  pesan/tugas lewat papan pesan aplikasi sendiri, berkas (termasuk video)
  disimpan DI APLIKASI — tidak ada kartu izin GitHub, tidak ada link Drive.

## Fitur (v0.2)

| Layar | Isi |
|---|---|
| **Chat** | Daftar ruang chat (grup Tim Kairos + DM per anggota). Chat per anggota dan grup. Tambah anggota tanpa batas. |
| **Chat detail** | Kirim pesan + lampiran berkas (termasuk video). Lampiran disimpan di aplikasi, ketuk untuk membuka (video dibuka pemutar sistem). Lampiran punya status Dipakai/Selesai + tombol hapus (hanya kalau sudah selesai). |
| **Tugas** | Daftar tugas dengan status Baru / Dikerjakan / Selesai, penanggung jawab, deadline, dan lampiran berkas. Tombol "Beri tugas" hanya untuk moderator (Bos). Tugas yang selesai otomatis menandai lampirannya sebagai selesai dipakai. |
| **Kekurangan** | Daftar kekurangan/gap kerjaan dengan tingkat (Rendah/Sedang/Tinggi), bisa ditandai beres. |
| **Akun** | Multi-akun tanpa logout (spesifikasi poin 15): semua akun Gmail, akun Muse, dan channel YouTube tersambung sekaligus, ganti akun tinggal ketuk BUKA. Lihat bawah. |
| **Pengaturan** | Pengaturan Penghapus (lihat bawah) + daftar semua berkas dengan status dan tombol hapus. |
| **Masuk / Daftar** | Layar pertama saat belum masuk: email + kata sandi. Menerima email provider apa saja (Outlook, Gmail, Yahoo, dll.). |

Anggota awal: Bos (moderator), Maren, Arka, Wei Chan, Mini Chan, Leila, Mica,
Momo, Lee.

## Arsitektur

```
app/src/main/java/com/kairos/base/
├── MainActivity.kt            # Scaffold + navigasi bawah (Chat / Tugas / Kekurangan / Akun)
├── KairosBaseApp.kt           # Composition root (buat board + storage + repository + akun)
├── KairosViewModel.kt         # Satu ViewModel untuk seluruh layar
├── data/
│   ├── model/Models.kt        # Member, ChatMessage, ChatRoom, TaskItem, GapItem
│   ├── model/Accounts.kt      # ExternalAccount, AccountType, AccountStatus
│   ├── accounts/
│   │   ├── AccountStore.kt    # Interface penyimpanan akun (satu antarmuka, semua backend)
│   │   ├── LocalAccountStore.kt  # Implementasi lokal: accounts.json
│   │   ├── OAuthStub.kt       # Alur OAuth Google STUB (token palsu) + daftar channel YouTube
│   │   └── RemoteAccountStore.kt # RENCANA penyimpanan akun bersama (stub)
│   ├── board/
│   │   ├── MessageBoard.kt    # Interface papan pesan (satu antarmuka, semua backend)
│   │   ├── LocalMessageBoard.kt  # Implementasi lokal: in-memory + board.json
│   │   └── FirebaseMessageBoard.kt # RENCANA Firebase Realtime Database (stub)
│   ├── storage/
│   │   ├── FileStorage.kt     # Interface penyimpanan berkas
│   │   ├── LocalFileStorage.kt   # Implementasi lokal: folder attachments/
│   │   └── FirebaseStorageStore.kt # RENCANA Firebase Storage (stub)
│   ├── repository/KairosRepository.kt  # Aturan moderator + akses data + akun eksternal
│   └── SeedData.kt            # Data awal (anggota, tugas, kekurangan, channel YouTube)
└── ui/
    ├── theme/Theme.kt
    ├── navigation/Nav.kt
    ├── members/MemberListScreen.kt
    ├── chat/ChatScreen.kt
    ├── tasks/TasksScreen.kt
    ├── gaps/GapsScreen.kt
    ├── accounts/AccountsScreen.kt  # Layar Akun (poin 15, desain kartu ala Istana Virtual)
    └── util/OpenFile.kt       # Buka lampiran lewat FileProvider
```

**Papan pesan** (`MessageBoard`): semua pesan/tugas/gap mengalir lewat satu
interface. Hari ini yang aktif adalah `LocalMessageBoard` — data tersimpan
di `board.json` di penyimpanan internal aplikasi, jalan tanpa server.

**Penyimpanan berkas** (`FileStorage`): lampiran chat/tugas disimpan lewat
satu interface. Hari ini yang aktif adalah `LocalFileStorage` — berkas ada
di folder `attachments/` di penyimpanan internal aplikasi. **Berkas lokal
hanya ada di perangkat itu** — belum dibagikan ke anggota lain. Untuk
berbagi antar perangkat, sambungkan Firebase (di bawah).

## Manajemen penyimpanan (spesifikasi poin 12 & 13)

Supaya penyimpanan tidak penuh, setiap lampiran punya status:

- **Dipakai** — berkas masih dipakai (tugas belum selesai / belum ditandai
  selesai). **Tidak bisa dihapus.** Tombol hapus tidak muncul; yang ada
  tombol "Tandai selesai".
- **Selesai** — berkas sudah selesai dipakai (ditandai manual, atau otomatis
  saat tugasnya ditandai Selesai). Boleh dihapus.
- **Dihapus** — berkas sudah dihapus dari penyimpanan; pesannya/tugasnya
  menyimpan catatan nama berkasnya saja.

Layar **Pengaturan** (tab bawah "Pengaturan") berisi:

- **Hapus otomatis setelah selesai** (switch): kalau aktif, berkas yang
  sudah selesai akan dihapus otomatis setelah melewati jangka simpan.
  Pembersihan jalan saat aplikasi mulai dan lewat tombol "Bersihkan sekarang".
- **Jangka simpan**: 7 / 14 / 30 / 90 hari (dihitung sejak berkas ditandai selesai).
- **Minta konfirmasi sebelum menghapus** (switch, default aktif): setiap
  hapus manual menampilkan dialog konfirmasi dulu.
- **Daftar semua berkas**: nama, asal (chat/tugas), ukuran, status, dan
  tombol hapus — plus total pemakaian penyimpanan ("Total tersimpan: X").

## Multi-akun tanpa logout (spesifikasi poin 15, v0.2)

Satu layar **Akun** (tab bawah "Akun") untuk semua akun eksternal — hanya
tiga jenis, sesuai perintah Bos. **Facebook dan Instagram TIDAK dibutuhkan**
dan tidak ada di aplikasi ini.

| Jenis | Isi | Cara sambung |
|---|---|---|
| **Gmail** | Banyak akun Gmail sekaligus (akun channel, akun pribadi, dll.) | Izin OAuth sekali per akun; sesi tersimpan, token diperbarui diam-diam |
| **Akun Muse** | Maren, Arka, Wei Chan, Leila, Mini Chan, Mica, Momo, Lee (dan lainnya) | Lewat papan pesan aplikasi sendiri — tanpa login, tanpa token |
| **YouTube** | Kairos Titans, Rayo Nature, HollowSky, The Profit Engine | Izin OAuth sekali per channel; sesi tersimpan, token diperbarui diam-diam |

Desain layar mengikuti referensi Bos (aplikasi "Istana Virtual"): kartu
per akun (avatar, nama, peran, status **Login**, tombol **BUKA**), banner
"Sedang aktif sekarang", dan kolom "Cari akun...".

**BEDA PENTING dengan Istana Virtual:** di sana hanya SATU akun yang aktif
— ganti akun berarti akun lain harus logout (repot). Di KairosBase SEMUA
akun tetap tersambung sekaligus. "Aktif" hanya penanda akun mana yang
sedang dipakai untuk tipenya. Ganti akun = ketuk BUKA, tanpa login ulang,
tanpa mengeluarkan akun lain. Memutuskan satu akun (ikon tempat sampah)
tidak pernah mengeluarkan akun lain.

Tombol BUKA per jenis:
- **Muse:** jadikan aktif + buka chat DM dengan agen itu (ruang DM dibuatkan kalau belum ada).
- **Gmail / YouTube:** jadikan aktif — yang dipakai layar terkait.

### Gmail & YouTube masih mode percobaan (OAuth stub) — yang harus Bos siapkan

Hari ini `GoogleOAuthStub` mengembalikan **token PALSU** — aplikasi bisa
dibangun dan diuji ujung-ke-ujung, tapi Gmail/YouTube belum benar-benar
membaca data apa pun. Supaya jalan sungguhan, Bos (pemegang akun Google)
perlu sekali saja:

1. **Google Cloud Console** (console.cloud.google.com) → buat project baru,
   mis. `kairosbase` → aktifkan **Gmail API** dan **YouTube Data API v3**.
2. **APIs & Services → Credentials → buat OAuth client ID** (tipe Android,
   package `com.kairos.base` + SHA-1). Client ID bukan rahasia.
   **JANGAN PERNAH** menaruh client secret di aplikasi Android — alur
   memakai Authorization Code + PKCE (tanpa client secret).
3. **OAuth consent screen** → isi nama aplikasi, tambahkan scope
   `gmail.readonly` dan `youtube.readonly` (hanya baca — aplikasi tidak
   mengirim/mengubah apa pun). Scope ini sensitif: Google meninjau aplikasi
   sebelum dipakai akun di luar penguji. Sampai disetujui, hanya akun
   penguji (test users) yang bisa tersambung.
4. Di kode: ganti `GoogleOAuthStub.signIn()` / `refresh()` dengan alur
   AppAuth yang sebenarnya (Custom Tabs → authorization code → tukar token
   di `https://oauth2.googleapis.com/token` — polanya sudah ditulis
   sebagai TODO di `OAuthStub.kt`).
5. Pindahkan penyimpanan token dari `accounts.json` ke
   **EncryptedSharedPreferences** (AndroidX Security) / Android Keystore
   sebelum token asli disimpan (TODO di `LocalAccountStore.kt`).

Akun Muse tidak butuh langkah di atas — sudah jalan penuh lewat papan
pesan aplikasi sendiri.

Foto profil tiap akun bisa diganti kapan saja (spesifikasi poin 16):
ketuk foto di kartu akun → pilih foto baru dari galeri → foto tersimpan
di aplikasi (folder `attachments/`, kunci di `photoKey`). Foto lama
otomatis dihapus supaya tidak menumpuk. Foto-foto di mockup hanya contoh.

## Masuk / daftar (spesifikasi poin 14)

Pendaftaran memakai **email + kata sandi** dan menerima email provider
**apa saja** — Outlook, Gmail, Yahoo, dan lainnya. Yang diperiksa hanya
bentuk emailnya, bukan domainnya. Bos daftar pakai email Outlook.

- Hari ini yang aktif adalah `LocalAuthManager`: akun tersimpan di perangkat
  (`auth.json`), kata sandi di-hash SHA-256, sesi tersimpan sampai keluar.
  Ini cukup untuk pemakaian pertama / demo — **bukan keamanan produksi**.
- Jangan pernah mengunci pendaftaran hanya ke Gmail / Google sign-in.
  Google sign-in boleh ditambah nanti sebagai pilihan tambahan, bukan
  satu-satunya cara masuk.
- Untuk pemakaian bersama antar perangkat, sambungkan Firebase Auth
  (lihat bawah) — Firebase Auth menerima email provider apa saja secara
  bawaan, dan menangani hash, salt, dan reset kata sandi dengan benar.

## Cara build

Butuh: JDK 17, Android SDK (platform 34, build-tools 34.0.0).

```bash
# Sekali saja (di mesin build / CI):
export ANDROID_HOME=/opt/android-sdk   # sesuaikan dengan lokasi SDK
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Build otomatis: setiap push ke `main` menjalankan workflow
`.github/workflows/android.yml` (GitHub Actions) dan mengunggah APK debug
sebagai artifact. Workflow ini tidak butuh secret apa pun.

**Status build di VM ini (5 Des 2026):** JDK 17 dan Android SDK
(platform-34 + build-tools 34.0.0) SUDAH terpasang di VM ini
(`ANDROID_HOME=/opt/android-sdk`), dan Gradle wrapper lengkap
(`gradlew`, `gradlew.bat`, `gradle-wrapper.jar` 8.7). **Namun build
`./gradlew assembleDebug` BELUM bisa dijalankan di VM ini**: sandbox VM
memblokir koneksi TCP langsung dari proses JVM — Gradle daemon butuh TCP
localhost untuk berkomunikasi dengan client-nya, dan koneksi itu
ditolak sandbox ("Other TCP connections is turned off... switch
`other_tcp` from Deny to Ask"). Ini BUKAN kesalahan kode: program Java
kecil yang membuka socket ke 127.0.0.1 pun ditolak dengan pesan yang
sama, sementara koneksi yang sama dari Python berhasil. Verifikasi build
dilakukan dengan salah satu cara ini:
- Jalankan `./gradlew assembleDebug` di mesin lain yang punya Android SDK
  (mis. laptop Bos / Android Studio), atau
- Push ke GitHub begitu akun pulih — workflow `.github/workflows/android.yml`
  akan build APK otomatis, atau
- Aktifkan izin `other_tcp` di pengaturan Muse, lalu jalankan ulang
  `./gradlew assembleDebug` di VM ini.

Jika build gagal karena dependensi belum terunduh, pastikan mesin punya akses
internet ke `google()` dan `mavenCentral()`. Gradle butuh proxy bila mesin
di belakang proxy: isi `systemProp.http(s).proxyHost/Port/User/Password` di
`~/.gradle/gradle.properties` (bukan di repo).

**Catatan GitHub:** push ke GitHub DITAHAN sementara — akun GitHub
`putriikaory-byte` sedang ditangguhkan (banding ticket 5098729, belum ada
keputusan). Repo ini disiapkan lokal + workflow file; push dilakukan
begitu akun pulih atau repo baru dibuat.

## Menghubungkan Firebase

Dilakukan sekali, oleh yang memegang akun Google Bos. Tidak ada kredensial
apa pun di repo ini — jangan pernah commit `google-services.json`
(sudah ada di `.gitignore`).

### 1. Realtime Database (papan pesan bersama)

1. Firebase Console → buat project baru, mis. `kairosbase`.
2. Build → Realtime Database → buat database, lokasi `asia-southeast1`,
   mode "locked mode". Atur Rules agar hanya pengguna yang masuk yang bisa
   baca/tulis:
   ```json
   { "rules": { ".read": "auth != null", ".write": "auth != null" } }
   ```
3. Daftarkan aplikasi Android dengan package `com.kairos.base`, unduh
   `google-services.json`, letakkan di `app/`.
4. Di `app/build.gradle.kts`: hapus komentar pada baris Firebase
   (`firebase-bom` + `firebase-database-ktx`); tambahkan plugin
   `com.google.gms.google-services` di root `build.gradle.kts`.
5. Di `FirebaseMessageBoard.kt`: hapus komentar pada kode di tiap metode.
6. Di `KairosBaseApp.kt`: ganti pembuatan board menjadi
   `FirebaseMessageBoard(databaseUrl)` — URL diisi dari BuildConfig /
   `local.properties`, jangan tulis langsung di kode.

Struktur data yang diusulkan: `/members/{id}`, `/rooms/{id}`,
`/messages/{roomId}/{messageId}`, `/tasks/{id}`, `/gaps/{id}`.

### 3. Firebase Auth (masuk / daftar bersama)

1. Di project Firebase yang sama, buka Authentication → Sign-in method →
   aktifkan **Email/Password**. (Tidak perlu mengaktifkan Google sign-in —
   email/kata sandi adalah jalur utama.)
2. `google-services.json` sudah di `app/` dari langkah 1.
3. Di `app/build.gradle.kts`: hapus komentar pada `firebase-auth-ktx`.
4. Di `FirebaseAuthManager.kt`: hapus komentar pada kode di tiap metode.
5. Di `KairosBaseApp.kt`: ganti pembuatan auth menjadi
   `FirebaseAuthManager()`.
6. Pemetaan identitas: UID Firebase Auth harus dipetakan ke Member.id di
   papan pesan (mis. simpan `/members/{uid}` di Realtime Database saat
   pertama kali daftar) supaya pesan Bos tetap tercatat sebagai Bos.

### 2. Firebase Storage (berkas bersama, termasuk video)

1. Di project Firebase yang sama, aktifkan Storage (lokasi bucket sama).
2. Atur Rules Storage agar hanya pengguna yang masuk yang bisa baca/tulis:
   ```
   rules_version = '2';
   service firebase.storage {
     match /b/{bucket}/o {
       match /{allPaths=**} {
         allow read, write: if request.auth != null;
       }
     }
   }
   ```
3. Di `app/build.gradle.kts`: hapus komentar pada `firebase-storage-ktx`.
4. Di `FirebaseStorageStore.kt`: hapus komentar pada kode di tiap metode.
5. Di `KairosBaseApp.kt`: ganti pembuatan storage menjadi
   `FirebaseStorageStore()`.

Struktur yang diusulkan: `/attachments/{key}__{nama-asli}` — metadata
(nama, mime, ukuran) sudah tersimpan di pesan/tugas yang merujuknya.

### Batas paket gratis Firebase — penting

Paket gratis (Spark) punya batas: penyimpanan Storage sekitar **5 GB**
total dan ada kuota unduh harian. Satu klip video 10 detik bisa puluhan MB
— video besar dan banyak akan cepat menghabiskan jatah gratis. Kalau
pemakaian sudah besar, perlu paket berbayar **Blaze** (bayar sesuai
pemakaian: per GB tersimpan + per GB diunduh). Pantau pemakaian di Firebase
Console → Usage. Alternatif kalau mau hemat: simpan video besar tetap di
penyimpanan lokal per-perangkat dan hanya metadata + video kecil yang
disinkronkan — tapi itu mengubah spesifikasi, tanyakan dulu ke Bos.

## Yang masih menunggu

- [ ] Google Cloud OAuth client + persetujuan Google (Gmail API & YouTube Data API v3) — supaya Gmail/YouTube di layar Akun benar-benar jalan (lihat "Multi-akun tanpa logout").
- [ ] Pindahkan penyimpanan token ke EncryptedSharedPreferences sebelum token OAuth asli dipakai.
- [ ] Firebase Realtime Database + Storage dihubungkan (butuh akun Google Bos).
- [ ] Firebase Auth dihubungkan (butuh akun Google Bos; aktifkan Email/Password).
- [ ] Push ke GitHub (menunggu akun `putriikaory-byte` pulih; akun baru `momokairos` sudah dibuat 5 Des 2026).
- [ ] Verifikasi build `./gradlew assembleDebug` di mesin yang punya Android SDK
      (di VM ini terhalang sandbox: TCP JVM diblokir — lihat "Cara build").
- [ ] (Nanti) Pemutar video di dalam aplikasi (saat ini video dibuka pemutar
      sistem lewat FileProvider).
- [ ] (Nanti) Tanda pesan belum dibaca / hitung Inbox.
- [ ] (Nanti) Parser deadline yang lebih pintar (saat ini format
      `yyyy-MM-dd HH:mm`).
- [ ] (Nanti) Saat Firebase aktif, pembersihan otomatis juga harus menghapus
      objek di Storage, bukan hanya rujukannya (lihat `runAutoCleanup`).
