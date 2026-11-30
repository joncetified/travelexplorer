# Referensi Travel Explorer

Ditinjau pada 14 November 2026. Referensi fitur, bukan penyalinan merek atau UI:

- [Wanderlog trip planner](https://wanderlog.com/plan-a-trip): menyimpan tempat dan menyusun itinerary.
- [Wanderlog travel maps](https://wanderlog.com/travel-maps): hubungan daftar tempat dengan lokasi peta.
- [Tripadvisor Trips](https://www.tripadvisor.com/Trips): koleksi tempat untuk rencana perjalanan.

Informasi destinasi bersumber dari [Indonesia Travel](https://www.indonesia.travel/) dan UNESCO: [Borobudur](https://whc.unesco.org/en/list/592/), [Komodo](https://whc.unesco.org/en/list/609/), [Prambanan](https://whc.unesco.org/en/list/642/). URL masing-masing lokasi tercantum pada katalog dan tombol sumber di aplikasi. Akses/jadwal/harga wajib diperiksa kembali dengan pengelola.

Dokumentasi implementasi: [Firebase Android](https://firebase.google.com/docs/android/setup), [Authentication Android](https://firebase.google.com/docs/auth/android/start), [lokasi Firestore](https://firebase.google.com/docs/firestore/locations), [pengujian security rules](https://firebase.google.com/docs/rules/unit-tests).

## Peninjauan 15 November 2026

Wanderlog dan Tripadvisor mendukung perjalanan yang berpusat pada tempat tersimpan dan itinerary, dengan fitur lanjutan seperti kolaborasi. Referensi ini tidak membuktikan jumlah role internal produk tersebut. Keputusan memakai Traveler dan Admin pada proyek ini didasarkan pada kebutuhan pengelolaan katalog: traveler merencanakan perjalanan, admin memeriksa sumber lalu menerbitkan informasi. Tidak ditambahkan role agen/hotel/keuangan karena belum ada proses reservasi dan pembayaran.

[Firebase Rules and Authentication](https://firebase.google.com/docs/rules/rules-and-auth) menjadi rujukan otorisasi server. Implementasi memakai dokumen role yang hanya bisa ditulis operator tepercaya dan diperiksa Security Rules; bukan flag yang dapat dipilih saat registrasi. [Lookup akun operator](https://cloud.google.com/identity-platform/docs/reference/rest/v1/projects.accounts/lookup) digunakan utility penunjukan Admin.
