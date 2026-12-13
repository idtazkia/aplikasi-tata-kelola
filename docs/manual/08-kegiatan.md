# Kegiatan dan Bukti

Modul ini mencatat kegiatan unit beserta buktinya: undangan, daftar hadir, notulen, berita acara, laporan, foto. Setiap jenis kegiatan punya daftar artefak wajib dan batas waktu kelengkapan. Naskah internal (undangan, surat tugas, berita acara, notulen) disusun di aplikasi dan ditandatangani di Tawqi. Tindak lanjut dicatat sampai ditutup pemiliknya.

## Siapa mencatat dan siapa membaca

| Peran | Wewenang |
|---|---|
| Pejabat unit | Mencatat kegiatan unitnya dan unit di bawahnya, selama menjalankan jabatan itu |
| Perekam kegiatan | Pegawai tanpa jabatan di unit itu yang diberi hak oleh administrator sistem, misalnya staf administrasi |
| Administrator data organisasi | Mencatat kegiatan unit mana pun, memasukkan kegiatan arsip, mengelola jenis kegiatan |
| Semua pegawai | Membaca daftar dan catatan kegiatan: dasar, kelengkapan, tindak lanjut |
| Unit, peserta, penanggung jawab, administrator | Membaca berkas bukti. Pegawai lain melihat catatan kegiatan tanpa berkasnya |

## Daftar kegiatan

Menu **Daftar kegiatan** menampilkan kegiatan menurut unit (termasuk unit di bawahnya), jenis, rentang tanggal, dan kelengkapan. **Kegiatan saya** membatasinya pada kegiatan dengan Anda sebagai penanggung jawab atau peserta. Pegawai yang tidak mencatat kegiatan untuk unit mana pun memulai dari daftar itu; **Semua kegiatan** membuka daftar lengkap.

| Status | Arti |
|---|---|
| Direncanakan | Tanggal mulai belum tiba |
| Terlaksana | Tanggal mulai sudah lewat |
| Batal | Dibatalkan dengan alasan |

| Kelengkapan | Arti |
|---|---|
| Lengkap | Setiap artefak wajib punya bukti final yang tidak digantikan |
| Belum lengkap | Masih dalam batas waktu |
| Terlambat | Lewat tanggal selesai ditambah batas hari jenis kegiatannya |

Administrator data organisasi juga melihat semua kegiatan yang terlambat.

![Daftar kegiatan](screenshots/kegiatan/daftar.png)

## Mendaftarkan kegiatan

Menu **Daftarkan kegiatan** mencatat unit, jenis, judul, tanggal, tempat, moda, penanggung jawab, peserta dari pegawai, dan dasar dari luar bila ada (hibah, regulasi, undangan pihak luar, permintaan mitra, asesmen eksternal). Peserta dari luar institusi cukup ada di berkas daftar hadir.

Daftar artefak wajib disalin dari jenis kegiatan pada saat pendaftaran. Perubahan daftar jenis kegiatan sesudahnya tidak mengubah kegiatan yang sudah terdaftar.

Kegiatan yang didaftarkan sesudah tanggal mulainya wajib disertai alasan keterlambatan, dan masuk laporan kegiatan yang terlambat didaftarkan.

![Daftarkan kegiatan](screenshots/kegiatan/baru.png)

## Mengubah, mengoreksi, membatalkan

| Keadaan | Cara |
|---|---|
| Belum dimulai | **Ubah kegiatan**: semua isian dapat diubah |
| Sudah dimulai | **Koreksi**: unit, jenis, tanggal mulai, atau tanggal selesai, dengan alasan. Nilai lama, nilai baru, pelaku, dan alasan tampil di riwayat koreksi |
| Tidak jadi dilaksanakan | **Batalkan kegiatan** dengan alasan. Buktinya tetap tersimpan |

## Bukti

Halaman kegiatan menampilkan setiap artefak beserta keadaannya, lalu daftar bukti. Bukti dilampirkan dengan dua cara:

| Cara | Untuk | Keadaan |
|---|---|---|
| **Lampirkan berkas** | Pindaian, foto, rekaman | Foto dan rekaman langsung final. Dokumen final bila Anda centang **sudah saya baca dan final** dan mengisi isinya |
| **Lampirkan dengan rujukan** | Nomor register, SK, atau naskah masuk yang sudah ada di aplikasi ini | Mengikuti sumbernya: SK yang berlaku final, SK yang dicabut tidak berlaku lagi |

Dokumen ditandai final dengan isinya sebagaimana tertulis: tanggal, nomor bila ada, penanda tangan, dan ringkasan. Aplikasi tidak membaca teks berkas; isi inilah yang ditemukan pencarian. Dokumen yang masih memuat isian kosong atau belum ditandatangani dibiarkan draf.

Berkas tidak dapat dihapus atau diganti. Versi perbaikan dilampirkan sebagai bukti baru yang **menggantikan** bukti sebelumnya; bukti lama tetap tampil sebagai digantikan. Berkas yang sama untuk dua kegiatan dilampirkan pada masing-masing; kode hash-nya sama.

![Halaman kegiatan](screenshots/kegiatan/detail.png)

## Naskah internal

**Susun naskah** pada halaman kegiatan membuat undangan, surat tugas, berita acara, atau notulen dari templat. Pilih penerbit dan klasifikasi untuk naskah bernomor, isi bagian naskah, lalu pilih satu sampai tiga jabatan penanda tangan. **Pratinjau PDF** menyusun naskah bertanda DRAF.

**Ajukan untuk ditandatangani** mengambil nomor dari register (notulen tidak bernomor) lalu mengirim naskah ke Tawqi. Penanda tangan menandatangani dalam urutan apa pun; halaman naskah menampilkan siapa yang sudah menandatangani dan kapan.

| Hasil | Akibat |
|---|---|
| Semua menandatangani | Naskah berstatus ditandatangani, nomor ditetapkan, dan naskah menjadi bukti final kegiatan |
| Satu penanda tangan menolak | Nomor dibatalkan, naskah kembali menjadi draf dengan alasan penolakan; semua tanda tangan diminta lagi bila diajukan ulang |
| Masa jabatan penanda tangan berakhir | Naskah disusun ulang untuk pemegang jabatan yang baru dengan nomor yang sama, lalu dikirim lagi ke semua penanda tangan |

Pengajuan ditolak bila jabatan penanda tangan belum memiliki kode Tawqi, atau pemegangnya di Tawqi berbeda atau belum aktivasi. Bila jabatan sedang dijalankan Plh, Plh yang menandatangani dan naskah mencantumkan "Plh." di depan nama jabatannya; Plh itu harus sudah dikirim ke Tawqi (menu **Pemeriksaan Tawqi**) dan sudah aktivasi. Naskah yang sudah ditandatangani tetapi salah dicabut dengan **Cabut naskah** dan alasan; pencabutan juga dicatat di Tawqi dan buktinya tidak dihitung lagi.

Naskah untuk pemerintah atau pihak luar (laporan ke kementerian, berita acara bersama asesor) ditandatangani basah, dipindai, lalu dilampirkan sebagai berkas.

![Naskah kegiatan](screenshots/kegiatan/naskah.png)

## Tindak lanjut

**Catat tindak lanjut** pada halaman kegiatan mencatat uraian, jabatan pemilik, dan tenggat. Tindak lanjut melekat pada jabatan: bila pemegang jabatan berganti, pemegang baru yang menutupnya. Tindak lanjut dari temuan audit, monev, RTM, dan asesmen akreditasi hanya dibaca uraiannya oleh orang yang disebut di bab [Siklus Mutu](12-mutu.md) dan [Akreditasi](13-akreditasi.md); pegawai lain melihat pemilik, tenggat, dan statusnya.

Menu **Tindak lanjut** menampilkan tindak lanjut terbuka milik jabatan yang Anda jalankan hari ini. **Tutup** memerlukan catatan dan rujukan yang menjalankannya: `kegiatan:<id>`, `keputusan:<id>`, atau `dokumen:<id>`. Tindak lanjut yang salah ditutup dibuka kembali dengan alasan; riwayat tutup dan buka tetap tampil.

![Tindak lanjut](screenshots/kegiatan/tindak-lanjut.png)

## Pemberitahuan

Pemeriksaan harian mengirim pemberitahuan satu kali untuk setiap keadaan:

| Keadaan | Penerima |
|---|---|
| Kegiatan terlambat dilengkapi | Yang menjalankan jabatan kepala unit hari itu, termasuk Plh |
| Unit tidak memiliki kepala yang tercatat | Administrator data organisasi |
| Tindak lanjut lewat tenggat | Yang menjalankan jabatan pemiliknya |

## Laporan kegiatan

Menu **Laporan kegiatan** menampilkan, untuk satu unit dan rentang tanggal: kegiatan tanpa dasar dari luar, yang didaftarkan sesudah dimulai, yang terlambat dilengkapi, yang masih memiliki bukti draf, tindak lanjut yang lewat tenggat, serta kegiatan yang memerlukan tindak lanjut (RTM, AMI, asesmen) tetapi belum memilikinya.

![Laporan kegiatan](screenshots/kegiatan/laporan.png)

## Token API untuk agen AI

Agen AI seperti Claude Code dapat mencatat kegiatan atas nama Anda: agen membaca berkas, menunjukkan hasil bacaannya, lalu mengirim catatan dan berkas aslinya setelah Anda setujui. Agen memakai token pribadi yang dibuat di menu **Token API**:

1. Isi nama token, misalnya nama perangkat, dan tanggal berakhir (paling lama 90 hari).
2. **Buat token**. Token tampil satu kali; salin ke agen saat itu juga.
3. **Cabut** token yang tidak dipakai lagi atau yang mungkin bocor.

Token membawa hak Anda pada hari pemakaian. Jejak audit mencatat nama Anda dan nama token. Petunjuk untuk agen ada di `docs/api/kegiatan.md`.

![Token API](screenshots/kegiatan/token.png)

## Jenis kegiatan

Menu **Jenis kegiatan** (administrator data organisasi) mengelola jenis kegiatan, jenis artefak, dan susunan artefak setiap jenis kegiatan, masing-masing dengan tanggal mulai berlaku. Kode yang pernah dipakai tidak dihapus dan tidak dipakai ulang; kode yang tidak dipakai lagi ditutup dengan tanggal.

![Jenis kegiatan](screenshots/kegiatan/jenis.png)

## Perekam kegiatan

Menu **Perekam kegiatan** (administrator sistem) memberi dan mencabut hak mencatat kegiatan satu unit kepada pegawai, dengan alasan. Hak berlaku juga untuk unit di bawahnya.

![Perekam kegiatan](screenshots/kegiatan/perekam.png)
