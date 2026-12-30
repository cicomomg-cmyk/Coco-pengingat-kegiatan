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

---

## Fitur belajar

### Fokus (Pomodoro)
- Tab **Fokus**: isi materi yang dipelajari, lalu ketuk **Mulai fokus**.
- Pola bawaan: fokus 25 menit → istirahat 5 menit, diulang 4 kali, lalu istirahat panjang 15 menit. Durasinya bisa diubah di **Catatan & durasi**.
- Hitung mundur tetap berjalan walaupun aplikasi ditutup, dan sisa waktunya tampil di notifikasi.
- Saat satu tahap selesai, HP berbunyi singkat (sekitar 6 detik) dan muncul layar **sesi selesai**. Tahap berikutnya baru dimulai setelah Anda menekan tombol.
- **Catatan belajar**: menit fokus hari ini, 7 hari terakhir (grafik), dan jumlah hari berturut-turut.
- Saat alarm jadwal berbunyi, tombol **Matikan & mulai fokus** langsung memulai Pomodoro dengan nama kegiatan tersebut.

### Tanya AI (cheatsheet tulisan tangan)
- Tab **Tanya AI**: ketik pertanyaan, misalnya "Rangkum materi sudut beserta rumusnya", lalu ketuk **Kirim**.
- Jawaban dibuat oleh **Groq (model openai/gpt-oss-120b, cadangan gpt-oss-20b)** lalu digambar aplikasi menjadi cheatsheet bergaya tulisan tangan.
- Cheatsheet bisa **disimpan ke galeri** (album *Pictures/Cheatsheet*) atau **dibagikan**, dan tersimpan di riwayat.
- Jawaban AI bisa saja keliru. Selalu cocokkan dengan buku pelajaran.

## Langkah 6 – Pasang server Tanya AI (sekali saja)

Kunci API Groq **tidak boleh** disimpan di dalam aplikasi, karena orang lain bisa mengambilnya dari file APK. Kunci itu disimpan di **Vercel**, dan aplikasi bertanya lewat Vercel.

**a. Buat kunci API Groq (gratis)**
1. Buka https://console.groq.com, lalu daftar atau masuk.
2. Pilih **API Keys → Create API Key**, beri nama (misalnya `pengingat`), lalu salin kuncinya (diawali `gsk_`).
3. Simpan sementara di tempat aman. **Jangan kirim kunci ini ke siapa pun atau ke chat.**

**b. Buat kode rahasia sendiri**
Buat satu kata sandi acak, minimal 16 karakter, misalnya gabungan huruf dan angka. Kode ini nanti diisi di Vercel **dan** di aplikasi.

**c. Pasang di Vercel**
1. Buka https://vercel.com dan masuk dengan **Continue with GitHub**.
2. Klik **Add New… → Project**, lalu pilih repository **Coco-pengingat-kegiatan** dan klik **Import**.
3. Di bagian **Root Directory**, klik **Edit** lalu pilih folder **`server`**.
4. Buka **Environment Variables**, lalu tambahkan:
   | Name | Value |
   |---|---|
   | `GROQ_API_KEY` | kunci Groq dari langkah a |
   | `APP_SECRET` | kode rahasia dari langkah b |
5. Klik **Deploy** dan tunggu sampai selesai.
6. Salin alamat proyeknya, misalnya `https://coco-pengingat-kegiatan.vercel.app`.

Opsional: `GROQ_MODEL` dan `GROQ_FALLBACK_MODEL` untuk mengganti model tanpa membuat APK baru. Setelah mengubah Environment Variables, buka **Deployments → Redeploy** agar perubahan berlaku.

**d. Isi di aplikasi**
1. Buka aplikasi → ikon **Pengaturan** (di tab Jadwal, kanan atas).
2. Di bagian **Tanya AI**, isi **Alamat server Vercel** dan **Kode rahasia**.
3. Ketuk **Simpan & uji koneksi**. Jika muncul *"Terhubung. Server dan kode rahasia sudah benar."*, fitur Tanya AI siap dipakai.

**Kuota gratis Groq** untuk gpt-oss-120b: 100 permintaan per hari dan 200 ribu token per hari (bisa berubah sewaktu-waktu). Satu cheatsheet memakai satu permintaan.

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
├── Data.kt              Model data dan penyimpanan di HP
├── Pomodoro.kt          Logika Pomodoro dan catatan belajar
├── FokusActivity.kt     Tab Fokus
├── FokusSelesaiActivity.kt  Layar "sesi selesai"
├── CatatanActivity.kt   Grafik 7 hari dan pengaturan durasi
├── TanyaActivity.kt     Tab Tanya AI
├── CheatsheetActivity.kt    Tampilkan, simpan, bagikan cheatsheet
├── CheatsheetRenderer.kt    Menggambar cheatsheet tulisan tangan
├── Ai.kt                Koneksi ke server Vercel, riwayat cheatsheet
└── Ui.kt                Menu tab, lingkaran hitung mundur, grafik

server/api/cheatsheet.js  Perantara Groq di Vercel
app/src/main/assets/fonts Huruf tulisan tangan Patrick Hand dan Kalam (lisensi OFL)
```

Kalau ingin membuka proyek di Android Studio, pilih **Open** pada folder proyek. Android Studio akan menyiapkan Gradle sendiri.
