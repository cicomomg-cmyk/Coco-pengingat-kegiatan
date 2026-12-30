# Pengingat Kegiatan (Android)

Aplikasi Android untuk mengingatkan kegiatan. Isi nama kegiatan, tanggal, jam, dan pilihan ulangi. Saat jamnya tiba, lagu pilihan Anda berbunyi dan layar alarm muncul, **walaupun aplikasinya ditutup atau HP terkunci**.

Jadwal disimpan di HP saja, tanpa login dan tanpa internet. File APK dibuat otomatis oleh **GitHub Actions**, jadi Anda tidak perlu memasang Android Studio.

## Fitur

- Beranda dengan jam besar, alarm berikutnya beserta hitung mundurnya, dan daftar jadwal
- Tambah, ubah (ketuk kegiatan), hapus (tekan lama), dan nyalakan atau matikan alarm lewat sakelar
- Ulangi: sekali, setiap hari, atau setiap minggu
- Lagu alarm dari file MP3 di HP, atau nada alarm bawaan HP
- Layar alarm di atas layar kunci dengan tombol **Matikan** dan **Tunda 5 menit**
- Alarm terpasang ulang otomatis setelah HP menyala ulang
- Halaman pengecekan izin, lengkap dengan tombol **Atur** untuk izin yang belum aktif

---

## Langkah 1 – Buat repository di GitHub

1. Masuk ke https://github.com lalu klik **New** (repository baru).
2. Beri nama, misalnya `pengingat-kegiatan`.
3. Pilih **Private**. Folder `keystore/` berisi kunci tanda tangan aplikasi, jadi sebaiknya tidak dibuka untuk umum.
4. Klik **Create repository**.

## Langkah 2 – Unggah kode

**Cara termudah (lewat browser):**

1. Di halaman repository, klik **uploading an existing file** (atau **Add file → Upload files**).
2. Ekstrak file zip proyek ini, buka foldernya, lalu seret **semua isinya** (folder `app`, `keystore`, dan file-file lainnya) ke halaman GitHub.
3. Klik **Commit changes**.

> **Penting:** folder `.github` sering tersembunyi di komputer sehingga tidak ikut terunggah. Buat file ini secara manual:
> **Add file → Create new file**, ketik nama `.github/workflows/build-apk.yml`, lalu tempelkan isi file `build-apk.yml` yang ada di folder utama proyek (salinan yang sengaja tidak disembunyikan). Klik **Commit changes**.

**Cara lain (jika memakai Git di komputer):**

```bash
git init
git add .
git commit -m "Aplikasi Pengingat Kegiatan"
git branch -M main
git remote add origin https://github.com/NAMA-ANDA/pengingat-kegiatan.git
git push -u origin main
```

## Langkah 3 – Tunggu APK dibuat

1. Buka tab **Actions** di repository. Proses **Buat APK** akan berjalan sendiri (sekitar 3–6 menit).
2. Kalau muncul tanda centang hijau, buka halaman utama repository lalu klik **Releases** di sisi kanan.
3. Unduh file **Pengingat-Kegiatan.apk**.

Setiap kali kode diubah dan diunggah ke cabang `main`, APK baru dibuat otomatis. Untuk menjalankannya secara manual: **Actions → Buat APK → Run workflow**.

## Langkah 4 – Pasang di HP Android

1. Buka GitHub di browser HP, masuk ke akun Anda, lalu unduh APK dari halaman **Releases**. Bisa juga dengan mengirim file APK dari komputer ke HP.
2. Buka file APK. Kalau HP meminta izin **"Instal aplikasi tidak dikenal"**, izinkan untuk browser atau aplikasi file yang Anda pakai.
3. Ketuk **Pasang**. Kalau muncul peringatan Play Protect, pilih **Tetap instal**, karena aplikasi ini tidak berasal dari Play Store.

Versi baru bisa langsung dipasang menimpa versi lama, dan jadwal Anda tidak hilang.

## Langkah 5 – Atur izin (sekali saja)

Buka aplikasi lalu ketuk ikon **Pengaturan** di kanan atas. Pastikan keempat izin berikut berstatus **Aktif**. Kalau ada yang belum, ketuk **Atur**.

| Izin | Gunanya |
|---|---|
| Notifikasi | Menampilkan pemberitahuan alarm |
| Alarm & pengingat | Alarm berbunyi tepat waktu |
| Tampil di layar kunci | Layar alarm muncul saat HP terkunci (Android 14 ke atas) |
| Baterai tanpa batasan | Alarm tidak dihentikan penghemat baterai |

**HP Xiaomi, Redmi, POCO, Oppo, Vivo, dan Realme:** buka **Setelan → Aplikasi → Pengingat**, lalu aktifkan **Mulai otomatis (Autostart)** dan setel baterai ke **Tanpa batasan**. Merek-merek ini sering mematikan alarm aplikasi lain.

Uji coba pertama: buat kegiatan 2 menit dari sekarang, tutup aplikasinya, kunci HP, lalu tunggu sampai alarm berbunyi.

---

## Catatan

- **Volume:** lagu diputar memakai volume **alarm** HP, bukan volume media. Kalau volume alarm sedang nol, aplikasi menaikkannya otomatis.
- **Lama berbunyi:** kalau tidak dimatikan, alarm berhenti sendiri setelah 10 menit.
- **Lagu MP3:** pilih lewat Pengaturan → **Pilih lagu**. Jangan hapus atau pindahkan file lagunya. Kalau file tidak ditemukan, nada alarm bawaan HP yang dipakai.
- **Jadwal terlewat:** kalau HP mati saat jam kegiatan, jadwal sekali akan ditandai **Terlewat**, dan jadwal berulang pindah ke jadwal berikutnya.
- **Data:** jadwal tersimpan di HP. Kalau aplikasi dihapus, jadwal ikut hilang.
- Aplikasi ini hanya untuk **Android 8.0 ke atas**, tidak bisa dipasang di iPhone.

## Susunan kode

```
app/src/main/java/id/pengingat/kegiatan/
├── MainActivity.kt      Beranda: jam, alarm berikutnya, daftar jadwal
├── EditActivity.kt      Tambah / ubah / hapus kegiatan
├── SettingsActivity.kt  Pilih lagu, coba bunyi, cek izin
├── AlarmActivity.kt     Layar penuh saat alarm berbunyi
├── AlarmService.kt      Memutar lagu + getar (berjalan walau aplikasi ditutup)
├── Scheduler.kt         Mendaftarkan alarm ke sistem Android (AlarmManager)
├── Receivers.kt         Penerima alarm, tombol notifikasi, dan HP menyala ulang
├── Notifs.kt            Notifikasi alarm
├── Perms.kt             Daftar izin dan cara membukanya
├── TimeUtil.kt          Format waktu bahasa Indonesia, hitung jadwal berulang
└── Data.kt              Model data dan penyimpanan di HP
```

Kalau ingin membuka proyek di Android Studio, pilih **Open** pada folder proyek. Android Studio akan menyiapkan Gradle sendiri.
