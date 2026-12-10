# Panduan Aplikasi Tata Kelola

Aplikasi Tata Kelola mencatat struktur organisasi institusi beserta dasarnya: unit, jabatan, pemegang jabatan, dan SK yang menetapkannya, lengkap dengan riwayat sejak institusi berdiri. Setiap pegawai dapat melihat struktur pada tanggal mana pun. Perubahan struktur dicatat oleh administrator data organisasi, dan setiap perubahan data tercatat di jejak audit.

| Bab | Isi | Pembaca |
|---|---|---|
| [Masuk dan Akses Saya](01-masuk.md) | Masuk dengan akun Google institusi, pesan penolakan, halaman Akses Saya, keluar | Semua pegawai |
| [Struktur Organisasi](02-struktur.md) | Struktur pada suatu tanggal, halaman unit dan orang, fakta tanpa SK | Semua pegawai |
| [Administrasi Sistem](03-admin-sistem.md) | Memberi dan mencabut peran, memblokir akses, jejak audit | Administrator sistem |

Bab untuk administrator data organisasi (menyusun perubahan dari SK, impor sejarah, koreksi salah input) ditulis setelah alur persetujuan perubahan selesai dibangun.

## Peran

| Peran | Wewenang |
|---|---|
| Pegawai | Melihat struktur, unit, orang, dan fakta tanpa SK. Melihat data pribadinya sendiri |
| Administrator data organisasi | Mencatat perubahan struktur, mengimpor sejarah, mengoreksi salah input, mengelola jenis unit. Melihat data pribadi semua pegawai |
| Administrator sistem | Memberi dan mencabut peran, memblokir akses, membaca jejak audit |

Seorang pegawai dapat memegang kedua peran administrator sekaligus. Menu di sisi kiri dikelompokkan per bagian aplikasi; kelompok **Data organisasi** dan **Sistem** hanya tampil untuk pemegang peran administrator yang bersangkutan.

## Tentang panduan ini

Tangkapan layar diambil otomatis dari instalasi contoh dengan sejarah organisasi rekaan (`src/test/resources/organisasi/sejarah-contoh.yaml`). Nama orang, gelar, dan surel di dalamnya fiktif. Situs panduan diterbitkan ulang setiap kali panduan atau tampilan aplikasi berubah.
