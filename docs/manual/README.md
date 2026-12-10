# Panduan Aplikasi Tata Kelola

Aplikasi Tata Kelola mencatat struktur organisasi institusi beserta dasarnya: unit, jabatan, pemegang jabatan, dan SK yang menetapkannya, lengkap dengan riwayat sejak institusi berdiri. Setiap pegawai dapat melihat struktur pada tanggal mana pun. Perubahan struktur dicatat oleh administrator data organisasi, dan setiap perubahan data tercatat di jejak audit.

| Bab | Isi | Pembaca |
|---|---|---|
| [Masuk dan Akses Saya](01-masuk.md) | Masuk dengan akun Google institusi, pesan penolakan, halaman Akses Saya, keluar | Semua pegawai |
| [Struktur Organisasi](02-struktur.md) | Struktur pada suatu tanggal, halaman unit dan orang, fakta tanpa SK | Semua pegawai |
| [Administrasi Sistem](03-admin-sistem.md) | Memberi dan mencabut peran, memblokir akses, jejak audit | Administrator sistem |
| [Perubahan Struktur](04-perubahan.md) | Menyusun perubahan dari SK, mengajukan, mencatat putusan yayasan, rute persetujuan | Administrator data organisasi |
| [Persetujuan Perubahan](05-persetujuan.md) | Tugas persetujuan, menyetujui, mengembalikan, menolak, pemberitahuan | Pejabat pada rute persetujuan |
| [Register Naskah](06-register.md) | Mencari nomor, mengalokasikan, melampirkan berkas, membatalkan, nomor SILINCAH, naskah masuk, dokumen terkendali, kode register | Semua pegawai (mencari); administrator data organisasi |
| [Keputusan](07-keputusan.md) | Daftar SK, menyusun draf, menetapkan dan tanda tangan Tawqi, SK pihak luar, arsip 2024–2026, pemeriksaan Tawqi | Semua pegawai (membaca); administrator data organisasi |

Bab impor sejarah dan koreksi salah input untuk administrator data organisasi belum ditulis.

## Peran

| Peran | Wewenang |
|---|---|
| Pegawai | Melihat struktur, unit, orang, dan fakta tanpa SK. Mencari nomor naskah dan dokumen terkendali. Membaca SK yang pembacanya mencakup dirinya. Melihat data pribadinya sendiri |
| Pejabat pada rute persetujuan | Mengusulkan, mempertimbangkan, atau memutuskan perubahan sesuai jabatan yang dijalankan hari ini. Bila perubahan dibawa SK, putusan pejabat penerbit adalah tanda tangannya di Tawqi. Wewenang ini mengikuti pemegang jabatan, tanpa pemberian peran |
| Administrator data organisasi | Mencatat perubahan struktur, mengimpor sejarah, mengoreksi salah input, mengelola jenis unit. Mengalokasikan dan mencatat nomor naskah, mengelola kode register. Menyusun, menetapkan, dan mencatat SK. Melihat data pribadi semua pegawai |
| Administrator sistem | Memberi dan mencabut peran, memblokir akses, membaca jejak audit |

Seorang pegawai dapat memegang kedua peran administrator sekaligus. Menu di sisi kiri dikelompokkan per bagian aplikasi; kelompok **Data organisasi** dan **Sistem** hanya tampil untuk pemegang peran administrator yang bersangkutan.

## Tentang panduan ini

Tangkapan layar diambil otomatis dari instalasi contoh dengan sejarah organisasi rekaan (`src/test/resources/organisasi/sejarah-contoh.yaml`). Nama orang, gelar, dan surel di dalamnya fiktif. Situs panduan diterbitkan ulang setiap kali panduan atau tampilan aplikasi berubah.
