# Pengingat Monev

Aplikasi Android yang mengingatkan kamu mengisi laporan harian **Monev MagangHub** sebelum **23.59 WIB**,
dengan alarm yang sulit dilewatkan dan karakter pendamping bernama **Mei Lin**.

> **Tidak resmi.** Proyek ini bukan buatan dan tidak berafiliasi dengan Kemnaker atau MagangHub.
> Aplikasi hanya *membaca* status isian; mengisi laporan tetap kamu lakukan sendiri.
> Dipakai apa adanya, tanpa jaminan. Kamu tetap bertanggung jawab atas absensimu.

## Kenapa ada

Lupa mengisi laporan harian Monev itu mudah terjadi dan bisa merugikan. Aplikasi ini dibuat supaya kelupaan seperti itu tidak terulang, untuk siapa pun yang magang lewat MagangHub.

## Fitur

- Pengingat berlapis: notifikasi lembut, lalu alarm layar penuh menjelang batas, plus alarm cadangan.
- Mengecek otomatis apakah laporan hari ini sudah terisi, lalu diam sendiri kalau sudah.
- Tombol langsung ke Monev di dalam aplikasi (WebView), dengan kartu cadangan kalau halaman gagal terbuka.
- Riwayat terisi, hari libur, dan widget layar utama.
- Semua data tinggal di HP. Lihat [PRIVASI.md](PRIVASI.md).

Butuh Android 8.0 (API 26) ke atas.

## Pasang

Unduh APK dari halaman [Releases](../../releases), lalu cocokkan SHA-256-nya dengan yang tertulis di rilis.
Izinkan pemasangan dari sumber ini, lalu buka aplikasinya dan ikuti langkah awal (izin notifikasi, alarm, dan hemat baterai).

## Bangun sendiri

Perlu JDK 17+ dan Android SDK (compileSdk 36).

```
./gradlew assembleDebug
./gradlew test            # uji unit logika inti (JUnit)
```

APK rilis: salin `keystore.properties.example` jadi `keystore.properties`, isi, lalu `./gradlew assembleRelease`.
Kunci tanda tangan tidak ada di repo dan tidak akan pernah ada. APK buatan sendiri akan memakai tanda tangan berbeda
dari APK di Releases, jadi tidak bisa saling menimpa.

## Struktur

- `app/src/main/java/id/pengingat/monev/core/`: logika murni (jadwal, hari kerja, deteksi status), bisa diuji tanpa Android
- `app/src/main/java/id/pengingat/monev/`: Activity, alarm, notifikasi, widget
- `app/src/main/res/raw/hook.js`: skrip pengamat respons Monev di WebView
- `app/src/test/java/CoreTest.java`: uji unit logika inti

## Tentang proyek

Aplikasi ini dibuat dengan bantuan AI (Claude). Pemilik proyek sedang belajar pemrograman dan tidak punya
alasan teknis khusus memilih Java: kode awalnya dihasilkan dalam Java, lalu dilanjutkan dan dipelajari.
Rencananya, setelah belajar Java selesai, bagian-bagiannya dipindah bertahap ke Kotlin.
Saran dan perbaikan sangat diterima lewat Issues atau Pull Request.

## Lisensi

Kode dan gambar: [MIT](LICENSE).
Font Plus Jakarta Sans: SIL Open Font License 1.1 ([OFL.txt](OFL.txt)).

---

## English (short)

**Pengingat Monev** is an Android app (Android 8.0+) that reminds interns to fill in the daily **Monev MagangHub**
report before 23:59 WIB, with layered notifications, a full-screen alarm and a mascot named Mei Lin.

- Unofficial: not affiliated with Kemnaker or MagangHub. No warranty.
- It only *reads* whether today's report is filled; you still submit it yourself.
- All data stays on your phone; no servers, ads or analytics ([PRIVASI.md](PRIVASI.md)).
- Built with AI assistance (Claude), in Java for now; gradual Kotlin migration planned.
- Build: `./gradlew assembleDebug`. Release APKs on the Releases page include a SHA-256 checksum.
- Code and artwork are MIT licensed. The bundled Plus Jakarta Sans font is under the SIL OFL 1.1 ([OFL.txt](OFL.txt)).
