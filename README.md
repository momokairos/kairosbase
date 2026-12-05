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

## Fitur (v0.3.0)

| Layar | Isi |
|---|---|
| **Chat** | Daftar ruang chat (grup Tim Kairos + DM per anggota). Chat per anggota dan grup. Tambah anggota tanpa batas. **Tersinkron antar perangkat lewat Firebase Realtime Database.** |
| **Chat detail** | Kirim pesan + lampiran berkas (termasuk video). Lampiran disimpan di aplikasi (Firebase Storage + cache lokal), ketuk untuk membuka (video dibuka pemutar sistem). Lampiran punya status Dipakai/Selesai + tombol hapus (hanya kalau sudah selesai). |
| **Tugas** | Daftar tugas dengan status Baru / Dikerjakan / Selesai, penanggung jawab, deadline, dan lampiran berkas. Tombol "Beri tugas" hanya untuk moderator (Bos). Tugas yang selesai otomatis menandai lampirannya sebagai selesai dipakai. **Tersinkron lewat Firebase.** |
| **Kekurangan** | Daftar kekurangan/gap kerjaan dengan tingkat (Rendah/Sedang/Tinggi), bisa ditandai beres. **Tersinkron lewat Firebase.** |
| **Akun** | Multi-akun tanpa logout (spesifikasi poin 15): semua akun Gmail, akun Muse, dan channel YouTube tersambung sekaligus, ganti akun tinggal ketuk BUKA. Lihat bawah. |
| **Pengaturan** | Pengaturan Penghapus (lihat bawah) + daftar semua berkas dengan status dan tombol hapus. Pembersihan otomatis kini juga menghapus objeknya di Firebase Storage, bukan hanya rujukan. |
| **Masuk / Daftar** | Layar pertama saat belum masuk: email + kata sandi. Menerima email provider apa saja (Outlook, Gmail, Yahoo, dll.). **Lewat Firebase Auth (v0.3.0).** |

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
│   │   └── FirebaseMessageBoard.kt # Firebase Realtime Database (v0.3.0, AKTIF)
│   ├── storage/
│   │   ├── FileStorage.kt     # Interface penyimpanan berkas
│   │   ├── LocalFileStorage.kt   # Implementasi lokal: folder attachments/
│   │   └── FirebaseStorageStore.kt # Firebase Storage (v0.3.0, AKTIF)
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
interface. Yang aktif sejak v0.3.0 adalah `FirebaseMessageBoard` —
data tersinkron lewat Firebase Realtime Database (project
`kairosbase-bff1d`), dengan cache offline (persistence) di perangkat.
`LocalMessageBoard` (`board.json`) tetap ada sebagai fallback kalau
Firebase tidak terkonfigurasi, dan dipakai sekali untuk migrasi data
lama ke Firebase saat pertama kali pindah mode.

**Penyimpanan berkas** (`FileStorage`): lampiran chat/tugas disimpan lewat
satu interface. Yang aktif sejak v0.3.0 adalah `FirebaseStorageStore` —
berkas (termasuk video) tersimpan di Firebase Storage (`/attachments/`)
DAN sebagai salinan cache di folder `attachments/` perangkat, supaya
berkas yang sudah dibuka tetap bisa dibuka saat offline. Unggah yang
gagal karena offline masuk antrean (`pending-uploads.json`) dan diunggah
ulang otomatis saat aplikasi mulai. `LocalFileStorage` tetap ada sebagai
fallback kalau Firebase tidak terkonfigurasi.

**Autentikasi** (`AuthManager`): yang aktif sejak v0.3.0 adalah
`FirebaseAuthManager` (Firebase Auth, email + kata sandi, provider apa
saja). `LocalAuthManager` (`auth.json`) tetap ada sebagai fallback.
Catatan identitas: akun Firebase di sini adalah kredensial transport
supaya aturan database/storage (`auth != null`) terpenuhi; identitas di
papan pesan tetap Member "bos" (moderator). Pemetaan UID Firebase ke
Member per agen adalah langkah berikut (lihat bawah).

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

- Hari ini yang aktif adalah `FirebaseAuthManager`: akun tersimpan di
  Firebase Auth, kata sandi di-hash dan ditangani Firebase, dan tersedia
  reset kata sandi lewat email. `LocalAuthManager` (`auth.json`, hash
  SHA-256) hanya dipakai sebagai fallback kalau Firebase tidak
  terkonfigurasi — **bukan keamanan produksi**.
- Jangan pernah mengunci pendaftaran hanya ke Gmail / Google sign-in.
  Google sign-in boleh ditambah nanti sebagai pilihan tambahan, bukan
  satu-satunya cara masuk.
- Untuk pemakaian bersama antar perangkat, Firebase Auth sudah aktif
  (v0.3.0). Yang masih menunggu: pemetaan UID Firebase ke Member.id per
  agen (saat ini satu perangkat = Member "bos").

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

## Firebase — sudah tersambung (v0.3.0)

Project: **kairosbase** (Project ID `kairosbase-bff1d`, akun Jcbun Miler).
Tidak ada kredensial apa pun di repo ini — jangan pernah commit
`google-services.json` (sudah ada di `.gitignore`; di CI dipulihkan dari
secret `GOOGLE_SERVICES_JSON_B64`, lihat `.github/workflows/android.yml`).

Yang sudah selesai di kode (v0.3.0):
- Plugin `com.google.gms.google-services` + Firebase BoM 33.2.0 +
  `firebase-database-ktx`, `firebase-storage-ktx`, `firebase-auth-ktx`
  (lihat `app/build.gradle.kts`).
- `FirebaseMessageBoard` — papan pesan penuh lewat Realtime Database,
  URL `https://kairosbase-bff1d-default-rtdb.firebaseio.com` (us-central1),
  dengan persistence (cache offline) + `keepSynced`.
- `FirebaseStorageStore` — berkas lewat Firebase Storage
  (`/attachments/{key}__{nama-asli}`) + cache lokal + antrean unggah
  offline (`pending-uploads.json`, diunggah ulang saat aplikasi mulai).
- `FirebaseAuthManager` — masuk/daftar email + kata sandi (provider apa saja).
- `KairosBaseApp` — pakai Firebase kalau `google-services.json` ada di
  build, kalau tidak jatuh ke mode lokal. Data lokal lama (board.json
  v0.2) dimigrasikan sekali ke Firebase; seed diulang setelah masuk
  (kalau aturan mengharuskan auth).
- Pembersihan otomatis kini juga menghapus objek di Storage (TODO lama
  selesai).

### Yang masih harus dilakukan di console (oleh yang memegang akun Google Bos)

1. **Realtime Database** — Build → Realtime Database → buat database,
   lokasi `us-central1` (URL-nya sudah dipakai kode:
   `https://kairosbase-bff1d-default-rtdb.firebaseio.com`). Atur Rules
   agar hanya pengguna yang masuk yang bisa baca/tulis:
   ```json
   { "rules": { ".read": "auth != null", ".write": "auth != null" } }
   ```
   Catatan: kalau database dibuat di region lain, URL-nya berubah —
   sesuaikan konstanta `FIREBASE_DATABASE_URL` di `KairosBaseApp.kt`.
2. **Storage** — aktifkan Storage (bucket
   `kairosbase-bff1d.firebasestorage.app`). Atur Rules Storage agar hanya
   pengguna yang masuk yang bisa baca/tulis:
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
3. **Authentication** — Authentication → Sign-in method → aktifkan
   **Email/Password**. (Tidak perlu mengaktifkan Google sign-in —
   email/kata sandi adalah jalur utama.)
4. **Secret CI** — isi secret repo `GOOGLE_SERVICES_JSON_B64` (base64
   dari isi `app/google-services.json`) di repo Settings → Secrets →
   Actions, supaya build GitHub Actions bisa jalan. Cara:
   `base64 -w0 app/google-services.json`, paste hasilnya sebagai secret.
5. **Daftar pertama** — setelah APK v0.3.0 terpasang, daftar lewat layar
   Masuk dengan email Bos (Outlook). Akun Firebase itu hanya kredensial
   transport; identitas di papan pesan tetap Member "bos" (moderator).
   Pemetaan UID Firebase ke Member.id per agen adalah langkah berikut.

Struktur data di Realtime Database: `/members/{id}`, `/rooms/{id}`,
`/messages/{roomId}/{messageId}`, `/tasks/{id}`, `/gaps/{id}`,
`/settings/deletion`.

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

- [ ] **Console Firebase (oleh Bos):** buat Realtime Database (us-central1)
      + Storage + aktifkan Email/Password + atur Rules (auth != null) +
      isi secret CI `GOOGLE_SERVICES_JSON_B64` — lihat "Firebase" di atas.
- [ ] Google Cloud OAuth client + persetujuan Google (Gmail API & YouTube Data API v3) — supaya Gmail/YouTube di layar Akun benar-benar jalan (lihat "Multi-akun tanpa logout").
- [ ] Pindahkan penyimpanan token ke EncryptedSharedPreferences sebelum token OAuth asli dipakai.
- [ ] Pemetaan UID Firebase Auth ke Member.id per agen (saat ini satu
      perangkat = Member "bos"; tiap agen masuk dengan akun Firebase
      sendiri adalah langkah berikut).
- [ ] Push v0.3.0 ke GitHub (repo `momokairos/kairosbase`) + verifikasi
      build APK lewat GitHub Actions (build lokal di VM ini terhalang
      sandbox: TCP JVM diblokir — lihat "Cara build").
- [ ] (Nanti) Pemutar video di dalam aplikasi (saat ini video dibuka pemutar
      sistem lewat FileProvider).
- [ ] (Nanti) Tanda pesan belum dibaca / hitung Inbox.
- [ ] (Nanti) Parser deadline yang lebih pintar (saat ini format
      `yyyy-MM-dd HH:mm`).
