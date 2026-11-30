# Travel Explorer

Aplikasi Android native **Kotlin + Firebase Authentication + Cloud Firestore**. Proyek terpisah dari Sistem Klinik. Minimum Android 8 (API 26).

## Fitur

- Jelajah katalog destinasi Firestore, pencarian dan filter kategori; enam destinasi awal sudah dimigrasikan.
- Detail destinasi, tips, tautan sumber resmi, dan lokasi melalui aplikasi/browser peta.
- Daftar, masuk, keluar, reset kata sandi menggunakan Firebase Authentication.
- Favorit pribadi dan itinerary tersimpan di Firestore per UID.
- Tanggal perjalanan, maksimal 10 tempat, catatan per tempat, urutan per hari, edit, hapus, dan bagikan itinerary.
- Pemeriksaan konflik revisi agar perubahan lama tidak menimpa perubahan terbaru.
- Panel Admin: buat/edit draf destinasi, validasi sumber HTTPS, terbitkan, arsipkan, dan hapus draf.

Katalog aktif dibaca dari Firestore dan dikelola Admin tanpa build ulang. Enam panduan awal diimpor sekali dari sumber resmi; impor ulang tidak menimpa perubahan pengelola. Katalog dalam kode hanya menjadi panduan bila aplikasi dibangun tanpa konfigurasi Firebase dan fixture pengujian. Gambar adalah ilustrasi lanskap yang diberi label. Tidak ada klaim harga, rating, tiket, atau ketersediaan langsung. Ini aplikasi eksplorasi dan perencanaan, bukan agen pemesanan.

## Status Firebase cloud

Proyek cloud **travel-explorer-8078babaf8** sudah dibuat, aplikasi Android terdaftar, konfigurasi SDK terpasang, dan Firestore Standard di Jakarta tersedia dengan rules pemilik akun sudah diterapkan. [Buka Firebase Console](https://console.firebase.google.com/project/travel-explorer-8078babaf8/overview).

**Authentication Email/Password sudah aktif.** Pada 15 November 2026, tes cloud berhasil mendaftarkan akun sementara, menyimpan/membaca/menghapus itinerary, logout, dan login ulang. Akun sementara dibersihkan setelah tes. Tidak ada akun bawaan.

## Role dan akses

Ada **dua role akun: Traveler dan Admin**. Pendaftaran biasa selalu menghasilkan Traveler. Tamu bisa mencari/membaca destinasi terbit dan membuka peta, tetapi tidak menyimpan data pribadi.

Traveler hanya mengelola favorit/itinerary miliknya. Admin mempunyai panel pengelola katalog di **Akun → Kelola destinasi**, dengan draf, publikasi, arsip, sumber informasi, dan revisi. Admin tidak diberi akses ke itinerary pribadi pengguna lain. Destinasi terbit tidak bisa dihapus permanen atau dikembalikan ke draf; arsip tetap dapat dibaca oleh itinerary lama dan tidak muncul di daftar Jelajah.

Role ditetapkan lewat dokumen `roles/{uid}` oleh operator tepercaya. Security Rules menolak semua perubahan role dari aplikasi, termasuk oleh Admin. Akun pertama tidak otomatis menjadi Admin. Untuk menunjuk akun yang sudah terdaftar, pemilik project menjalankan:

```powershell
node scripts/cloud-admin.cjs grant-admin EMAIL_AKUN
# Untuk mencabut akses:
node scripts/cloud-admin.cjs revoke-admin EMAIL_AKUN
```

Utility menggunakan login Firebase CLI lokal. Jika lokasi instalasi CLI berbeda, set `FIREBASE_TOOLS_DIR` ke direktori paket firebase-tools. Kredensial operator tidak disertakan di APK. Akun Admin milik pengguna belum ditunjuk sebelum pengguna menentukan emailnya; fixture Admin hanya ada pada emulator.

Jalankan di terminal PowerShell interaktif dari folder ini:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/setup-firebase.ps1
```

Login melalui browser Google. Script membuat project baru, mendaftarkan aplikasi Android, mengambil konfigurasi, membuat Firestore Jakarta, dan menerapkan rules. ID disimpan agar proses dapat dilanjutkan. Tidak mengaktifkan billing. Setelah itu aktifkan **Authentication > Sign-in method > Email/Password** melalui tautan yang dicetak. Jangan membagikan password Google, kode OAuth, atau token.

Script provisioning adalah bantuan untuk setup ulang, bukan sesuatu yang perlu dijalankan untuk proyek yang sudah disiapkan ini. Pada proyek baru, API Firestore dan Identity Toolkit juga harus diaktifkan jika Google mengembalikan SERVICE_DISABLED. Jika Google menolak kuota project atau izin, pesan kegagalan ditampilkan dan proses berhenti.

## Build dan jalankan

Memerlukan JDK 17 atau lebih baru, Android SDK 36, dan `local.properties` dengan `sdk.dir` lokal. VS Code dapat digunakan sebagai editor; build Android tetap menggunakan SDK/Gradle.

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.joncetified.travelexplorer/.MainActivity
```

`app/google-services.json` harus berasal dari project sendiri dan package `com.joncetified.travelexplorer`. Tanpa konfigurasi, aplikasi menampilkan pemberitahuan dan hanya katalog yang bisa dibuka; login tidak berpura-pura berhasil. APK release memerlukan konfigurasi Firebase dan signing sendiri.

## Pengujian lokal

Terminal pertama (Java dan Node.js harus tersedia):

```powershell
npm exec --yes --package=firebase-tools@15.36.0 -- firebase emulators:start --project demo-travel-explorer --only auth,firestore
```

Terminal kedua, dengan emulator Android berjalan:

```powershell
npm ci
npm run test:rules
node firebase-tests/prepare-emulator.cjs
.\gradlew.bat testDebugUnitTest connectedDebugAndroidTest lintDebug -PfirebaseEmulators=true
```

Jalankan tes rules **sebelum**, bukan bersamaan dengan tes Android: tes rules membersihkan database emulator. Mode emulator Android menghubungi komputer melalui `10.0.2.2`. Akun emulator tidak masuk ke cloud; APK mode ini tidak untuk dibagikan ke pengguna. Emulator Auth/Firestore mendengarkan seluruh interface agar Android bisa mengaksesnya; gunakan jaringan pengembangan tepercaya dan hentikan setelah pengujian.

## Struktur dan batasan

- `app/src/main/java/com/joncetified/travelexplorer`: UI, model, validasi, ViewModel, repository Firebase.
- `firestore.rules`: akses pemilik, validasi bentuk data, timestamp server, dan revisi.
- `firebase-tests`: uji aturan termasuk penolakan akses akun lain.
- `app/src/test` dan `app/src/androidTest`: logika dan integrasi Android/Firebase.

Validasi kalender sebenarnya, panjang perjalanan 61 hari, dan duplikasi tempat/hari ada di aplikasi. Rules memvalidasi format/rentang tanggal, tipe, batas panjang, kepemilikan, role, dan keberadaan destinasi; rules belum memvalidasi seluruh semantik kalender/duplikasi dari klien yang dimodifikasi. Peta membutuhkan aplikasi/browser eksternal. Sinkronisasi/perubahan itinerary membutuhkan koneksi; cache hanya di memori. Penyelesaian produksi masih membutuhkan pengujian perangkat nyata dan signing rilis. Kolaborasi itinerary, ulasan publik, reservasi, pembayaran, serta unggah foto belum diimplementasikan.

Lihat [SOURCES.md](SOURCES.md) untuk referensi produk dan destinasi.
