# Hasil pemeriksaan — 14 November 2026

## Pemeriksaan Admin — 30 November 2026

- Pemeriksaan langsung cloud melalui `node scripts/cloud-admin.cjs list-admins`: **0 akun Admin aktif**. Aktivasi Admin pengguna masih membutuhkan email akun yang ditunjuk.
- Tes diperluas dengan pengisian formulir destinasi melalui UI: nama, wilayah, deskripsi, daya tarik, tips, dan sumber HTTPS. Penyimpanan menghasilkan draf revisi 1; draf uji dibersihkan.
- Run terbaru `testDebugUnitTest connectedDebugAndroidTest lintDebug -PfirebaseEmulators=true`: **BUILD SUCCESSFUL**, 5 tes Android lulus, 0 gagal/skip. Unit test juga lulus; rules tidak berubah dan tidak diuji ulang pada pemeriksaan ini.
- Login manual dengan akun fixture Admin emulator berhasil; halaman Akun menampilkan Role: Admin dan panel Kelola destinasi terbuka. Screenshot: `.tools/admin-panel.png`. Tidak ada crash pada log AndroidRuntime saat pemeriksaan.
- Jendela emulator yang keluar bagian atas layar telah dipindahkan ke tengah dan diperkecil. Panel Admin dibiarkan terbuka di emulator untuk pemeriksaan pengguna; ini **lingkungan Firebase emulator**, bukan akun Admin cloud.

## Pengembangan role dan katalog — 15 November 2026

Status terbaru menggantikan keterangan satu role pada riwayat di bawah:

- **Dua role aplikasi: Traveler dan Admin**, dengan tamu sebagai akses tanpa login.
- Katalog aktif di Firestore; 6 destinasi kurasi berhasil dimigrasikan tanpa overwrite. Aturan katalog/role berhasil dideploy ke project travel-explorer-8078babaf8.
- Admin membuat/edit draf, menerbitkan, mengarsipkan, dan menghapus draf. Destinasi terbit tidak dihapus permanen agar itinerary lama tetap memiliki referensi. Revisi stale ditolak.
- Security Rules melarang semua client mengubah dokumen role, membatasi draf untuk Admin, serta tetap menolak Admin membaca itinerary pribadi milik pengguna lain.
- **20 unit test + 13 rules test + 4 Android instrumentation test lulus**, 0 gagal pada run akhir. Gradle test/lint: BUILD SUCCESSFUL.
- Tes Android Admin mencakup masuk sebagai fixture Admin emulator, melihat role/panel, membuat draf melalui repository, menerbitkan, mengarsipkan, logout, dan memastikan akses pengelolaan tanpa login ditolak. Tes lain mencakup pencarian/detail, itinerary, pergantian akun, revisi, dan penghapusan saat dialog terbuka.
- Tes cloud nyata lulus: katalog publik, pendaftaran sementara, penolakan promosi diri/ubah katalog, itinerary yang mereferensikan Borobudur, baca/hapus, logout/login. Akun dan itinerary sementara dibersihkan.
- Dua percobaan UI sebelumnya tertunda karena emulator tidak terhubung dan panel notifikasi menutupi aplikasi. Setelah emulator siap serta panel ditutup, semua tes UI lulus.
- Admin pengguna belum ditunjuk: menunggu email akun Travel Explorer dari pemilik. Utility operator `scripts/cloud-admin.cjs grant-admin EMAIL` sudah tersedia. Tidak ada akun/password Admin bawaan di cloud.
- Build cloud final setelah perubahan role: BUILD SUCCESSFUL, APK terpasang dan diluncurkan dengan ADB `Status: ok`. Log AndroidRuntime kosong dari crash. Lint tetap 0 error dan 15 peringatan. Screenshot katalog cloud disimpan lokal di `.tools/catalog-cloud.png`.

Lingkup belum mencakup perangkat fisik, pengiriman email pemulihan nyata, kolaborasi itinerary, booking/pembayaran, atau publikasi Play Store. Kelulusan tes bukan jaminan tidak akan pernah muncul error.

## Pemeriksaan ulang 15 November 2026

- Firebase cloud: PASS untuk daftar akun sementara, simpan/baca/hapus itinerary, logout, dan login ulang. Akun serta data uji sudah dibersihkan. Authentication Email/Password aktif.
- Unit test: **16 lulus** (12 validasi dan 4 agregasi status sinkronisasi).
- Firestore rules: **8 lulus**.
- Android API 36.1: **3 lulus, 0 gagal, 0 dilewati**. Gradle `testDebugUnitTest connectedDebugAndroidTest lintDebug -PfirebaseEmulators=true`: BUILD SUCCESSFUL.
- Perbaikan: pemilihan itinerary memakai ID dari daftar yang ditampilkan sehingga perubahan/penghapusan daftar tidak menyebabkan salah pilih atau indeks di luar batas; Back dari detail destinasi kembali ke itinerary; refresh tidak membuang ID itinerary sebelum data dimuat; callback listener lama diabaikan; error/cache/loading kedua koleksi digabungkan sehingga satu hasil sukses tidak menyembunyikan kegagalan koleksi lain.
- Tes Android tambahan mereproduksi penghapusan perjalanan ketika dialog pilihan terbuka dan memeriksa navigasi kembali. Tes akun diperluas dengan masuk sebagai akun kedua dan memastikan data privat akun pertama tidak muncul.
- Role aplikasi: satu role Traveler; tamu hanya membaca katalog/peta. Belum tersedia role admin atau panel pengelola katalog.
- Build akhir cloud: BUILD SUCCESSFUL, `USE_FIREBASE_EMULATORS=false`, APK terpasang, peluncuran ADB `Status: ok`, halaman Jelajah diperiksa lewat screenshot. Log AndroidRuntime tidak menunjukkan crash. Lint: 0 error, 15 peringatan (termasuk pembaruan dependensi dan saran lint).

Hasil tes tidak menjamin bebas seluruh bug. Perangkat fisik, pengiriman email reset nyata, dan proses rilis Play Store belum diuji. Catatan 14 November di bawah merupakan riwayat sebelum aktivasi Authentication.

- Gradle `testDebugUnitTest connectedDebugAndroidTest lintDebug -PfirebaseEmulators=true`: **BUILD SUCCESSFUL**.
- JUnit validasi aplikasi: 12 lulus, 0 gagal.
- Android instrumentation pada AVD API 36.1 / Android 16: 2 lulus, 0 gagal, 0 dilewati.
- Firestore security rules pada emulator resmi: 8 lulus, 0 gagal.
- APK debug emulator berhasil dipasang dan diluncurkan dengan ADB.

Alur integrasi mencakup pendaftaran akun baru, favorit, pembuatan perjalanan, logout yang mengosongkan state privat, login ulang, pembacaan data tersimpan, edit, penolakan revisi lama, penghapusan, dan logout. Pengujian UI mencakup pencarian dan detail destinasi. Rules menguji penolakan akses pengguna lain dan pengguna tanpa login, batas 10 tempat, data tidak valid, dan koleksi yang tidak diizinkan.

Perbaikan saat pemeriksaan: ID navigasi memakai resource Android, atribut tema yang tidak kompatibel minimum SDK dihapus, dan batas itinerary disesuaikan dengan anggaran evaluasi security rules.

Lingkup hasil tes di atas adalah emulator lokal. Pada 14 November 2026, login CLI berhasil, proyek cloud travel-explorer-8078babaf8 dibuat, aplikasi Android didaftarkan, google-services.json diunduh, database Firestore Standard Jakarta dibuat (freeTier=true), dan rules berhasil dikompilasi serta dideploy. Authentication masih menunggu inisialisasi pertama lewat Console (API mengembalikan CONFIGURATION_NOT_FOUND). Reset email nyata, koneksi akun cloud, signing rilis, dan perangkat fisik belum diuji. Emulator sempat mengalami System UI ANR sebelum tes; setelah dialog ditutup dan animasi dimatikan, dua tes Android berhasil selesai. Hasil ini tidak berarti seluruh kemungkinan bug telah diuji.

Laporan rinci tersedia setelah build di `app/build/reports/tests/testDebugUnitTest`, `app/build/reports/androidTests/connected`, dan `app/build/reports/lint-results-debug.html`.

Build konfigurasi cloud (tanpa flag firebaseEmulators) juga berhasil: `assembleDebug testDebugUnitTest lintDebug`, BUILD SUCCESSFUL. Instalasi ulang saat itu tertunda karena layanan package/activity pada emulator Android tidak tersedia; emulator diperintahkan reboot. Pengujian login cloud masih menunggu aktivasi Authentication.
