# Panduan Aplikasi Tata Kelola

Aplikasi Tata Kelola mencatat struktur organisasi institusi beserta dasarnya: unit, jabatan, pemegang jabatan, dan SK yang menetapkannya, lengkap dengan riwayat sejak institusi berdiri. Setiap pegawai dapat melihat struktur pada tanggal mana pun. Perubahan struktur dicatat oleh administrator data organisasi, dan setiap perubahan data tercatat di jejak audit.

| Bab | Isi | Pembaca |
|---|---|---|
| [Masuk dan Akses saya](01-masuk.md) | Masuk dengan akun Google institusi, pesan penolakan, halaman Akses saya, keluar | Semua pegawai |
| [Beranda](15-beranda.md) | Daftar tugas menurut urutan mendesak, pencarian, kalender institusi per bulan dan per tahun | Semua pegawai |
| [Ringkasan Kinerja](16-ringkasan-kinerja.md) | Angka satu tahun: indikator, audit, survei, akreditasi, kewajiban | Semua pegawai |
| [Struktur Organisasi](02-struktur.md) | Bagan organisasi dan struktur pada suatu tanggal, halaman unit dan orang, fakta tanpa SK | Semua pegawai |
| [Administrasi Sistem](03-admin-sistem.md) | Memberi dan mencabut peran, izin setiap peran, memblokir akses, jejak audit | Administrator sistem |
| [Perubahan Struktur](04-perubahan.md) | Menyusun perubahan dari SK, mengajukan, mencatat putusan yayasan, rute persetujuan | Administrator data organisasi |
| [Impor Sejarah dan Koreksi](19-impor-koreksi.md) | Memuat sejarah organisasi ke aplikasi kosong, mengoreksi nama unit dan data pegawai yang salah sejak awal | Administrator data organisasi |
| [Perlu Dibereskan](20-perlu-dibereskan.md) | Nomor ganda, SK yang belum ada, jabatan kosong, data pegawai yang belum lengkap; menugaskan dan menutup masalah | Administrator data organisasi; pegawai yang ditugasi |
| [Persetujuan Perubahan](05-persetujuan.md) | Tugas persetujuan, menyetujui, mengembalikan, menolak, pemberitahuan | Pejabat pada rute persetujuan |
| [Register Naskah](06-register.md) | Mencari nomor, mengalokasikan, melampirkan berkas, membatalkan, surat masuk, dokumen terkendali, kode register | Semua pegawai (mencari); administrator data organisasi |
| [Keputusan](07-keputusan.md) | Daftar SK, menyusun draf, menetapkan dan tanda tangan Tawqi, SK pihak luar, arsip 2024–2026, pemeriksaan Tawqi | Semua pegawai (membaca); administrator data organisasi |
| [Kegiatan dan Bukti](08-kegiatan.md) | Mendaftarkan kegiatan, bukti dan kelengkapan, naskah internal bertanda tangan Tawqi, tindak lanjut, laporan, token API untuk agen AI | Semua pegawai (membaca); pejabat unit dan perekam kegiatan |
| [Program Studi](09-program-studi.md) | Usulan dan dosirnya, pengajuan dan revisi, izin, akreditasi program studi dan institusi, penutupan, laporan | Semua pegawai (membaca); administrator data organisasi |
| [Kewajiban](10-kewajiban.md) | Tugas berulang dari dokumen mutu, jadwal dan kalender akademik, hari libur, jatuh tempo dan kegiatannya, pengingat, laporan | Semua pegawai (membaca); pemilik kewajiban; administrator data organisasi dan pembawa fungsi penjaminan mutu |
| [Strategi dan Indikator](11-strategi.md) | VMTS, RIP, Renstra, dan Renop beserta tautannya, indikator dan target, capaian, temuan dan dugaan, penetapan, jejak sampai kegiatan, laporan capaian | Semua pegawai (membaca); pengelola rencana institusi dan unit; pembawa fungsi penjaminan mutu |
| [Siklus Mutu](12-mutu.md) | Buku standar, audit mutu internal, temuan dan RTL, monev, survei kepuasan, RTM, laporan siklus, arsip siklus terdahulu | Semua pegawai (membaca, kecuali rincian audit dan RTM); pembawa fungsi penjaminan mutu; auditor; kepala unit yang diaudit |
| [Akreditasi](13-akreditasi.md) | Instrumen lembaga akreditasi, gelombang dan pengajuan, bukti per butir dan penilaiannya, perkiraan skor, tahap dan temuan asesmen, paket untuk situs akreditasi | Semua pegawai (membaca tahap dan keputusan); pembawa fungsi penjaminan mutu; kepala program studi |
| [Data Rujukan dan Bahan Wawancara](17-data-rujukan.md) | Data unit dengan tanggal dan sumbernya, permintaan data, memo, bahan yang dibaca sebelum audit atau asesmen, pengganti dan penarikan | Semua pegawai (membaca); kepala unit dan perekam kegiatan; penjaminan mutu |
| [Surat dan Memo](18-surat.md) | Menyusun surat, memo, nota dinas, dan surat edaran; penerima, nomor, tanda tangan, pencabutan; surat untuk saya | Semua pegawai (membaca surat untuknya); kepala unit dan perekam kegiatan |
| [Aplikasi Lain dan Permintaan Naskah](14-integrasi.md) | Mendaftarkan aplikasi kampus lain, kunci, izin, dan rahasia callback; naskah yang diminta aplikasi lain; draf keputusan kiriman; peristiwa yang gagal dikirim | Administrator sistem; administrator data organisasi; penanda tangan |

## Peran

| Peran | Wewenang |
|---|---|
| Pegawai | Melihat struktur, unit, orang, dan fakta tanpa SK. Mencari nomor naskah dan dokumen terkendali. Membaca SK yang pembacanya mencakup dirinya. Membaca catatan kegiatan. Membuat token API pribadi. Melihat data pribadinya sendiri |
| Pejabat unit | Mencatat kegiatan unitnya dan unit di bawahnya. Menutup tindak lanjut milik jabatannya. Mengisi data rujukan; kepala unit menerbitkannya |
| Pemilik kewajiban | Menerima pengingat jatuh tempo dan menjadi penanggung jawab kegiatan yang didaftarkan aplikasi; mencatat kegiatan itu. Wewenang ini mengikuti jabatan atau fungsi, tanpa pemberian peran |
| Pembawa fungsi penjaminan mutu institusi | Menambah, mengubah, dan menutup kewajiban; menutup jatuh tempo. Mengelola buku standar, rencana audit, daftar periksa, batas tenggat temuan, penilaian monev, survei, dan RTM; memutus sanggahan. Memuat instrumen akreditasi, membuka gelombang, menilai bukti, dan membuat paket. Meminta data rujukan dan menyusun bahan wawancara |
| Kepala program studi | Mengutip bukti butir program studi pada pengajuan akreditasi prodinya |
| Auditor | Menilai butir periksa, mencatat temuan, dan (ketua auditor) memfinalkan laporan dan memverifikasi penutupan KTS unit yang diauditnya |
| Perekam kegiatan | Mencatat kegiatan unit yang haknya diberikan administrator sistem |
| Pejabat pada rute persetujuan | Mengusulkan, mempertimbangkan, atau memutuskan perubahan sesuai jabatan yang dijalankan hari ini. Bila perubahan dibawa SK, putusan pejabat penerbit adalah tanda tangannya di Tawqi. Wewenang ini mengikuti pemegang jabatan, tanpa pemberian peran |
| Administrator data organisasi | Mencatat perubahan struktur, mengimpor sejarah, mengoreksi salah input, mengelola jenis unit. Mengalokasikan nomor naskah, mengelola kode register. Menyusun, menetapkan, dan mencatat SK. Mencatat kegiatan unit mana pun dan mengelola jenis kegiatan. Mencatat program studi, pengajuan, izin, akreditasi, dan penutupan. Mengelola kewajiban, hari libur, dan arsip kalender akademik serta siklus terdahulu. Memeriksa naskah dan draf keputusan yang dikirim aplikasi lain. Melihat data pribadi semua pegawai |
| Administrator sistem | Memberi dan mencabut peran dan hak perekam kegiatan, memblokir akses, membaca jejak audit. Mendaftarkan aplikasi lain beserta kunci dan izinnya |

Seorang pegawai dapat memegang kedua peran administrator sekaligus. Menu di sisi kiri dikelompokkan menurut jenis pekerjaan; isinya mengikuti peran, lihat [Masuk](01-masuk.md).

## Tentang panduan ini

Tangkapan layar diambil otomatis dari instalasi contoh dengan sejarah organisasi rekaan (`src/test/resources/organisasi/sejarah-contoh.yaml`). Nama orang, gelar, dan email di dalamnya fiktif. Warna dan logonya bawaan aplikasi; tampilan di institusi mengikuti tema yang dipasang di sana. Situs panduan diterbitkan ulang setiap kali panduan atau tampilan aplikasi berubah.
