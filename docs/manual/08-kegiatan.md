# Kegiatan dan Bukti

Modul ini mencatat kegiatan unit beserta buktinya: undangan, daftar hadir, notulen, berita acara, laporan, foto. Setiap jenis kegiatan memiliki daftar bukti wajib dan batas waktu kelengkapan. Naskah internal (undangan, surat tugas, berita acara, notulen) disusun di aplikasi dan ditandatangani di Tawqi. Tindak lanjut dicatat hingga diselesaikan pemiliknya.

## Siapa mencatat dan siapa membaca

| Peran | Wewenang |
|---|---|
| Pejabat unit | Mencatat kegiatan unitnya dan unit di bawahnya, selama menjalankan jabatan itu |
| Perekam kegiatan | Pegawai tanpa jabatan di unit itu yang diberi hak oleh administrator sistem, misalnya staf administrasi |
| Administrator data organisasi | Mencatat kegiatan unit mana pun, memasukkan kegiatan arsip, mengelola jenis kegiatan |
| Semua pegawai | Membaca daftar dan catatan kegiatan: dasar, kelengkapan, tindak lanjut |
| Unit, peserta, penanggung jawab, administrator | Membaca file bukti. Pegawai lain melihat catatan kegiatan tanpa filenya |

## Daftar kegiatan

Menu **Kegiatan** memiliki tiga tab. Daftar dapat disaring menurut unit (termasuk unit di bawahnya), jenis, rentang tanggal, dan kelengkapan. Setiap halaman memuat 25 kegiatan.

| Tab | Isi |
|---|---|
| Kegiatan saya | Kegiatan dengan nama sendiri sebagai penanggung jawab atau peserta |
| Kegiatan unit | Kegiatan unit yang boleh dicatat. Tampil hanya bagi pencatat kegiatan |
| Semua kegiatan | Kegiatan seluruh unit |

Pegawai yang tidak mencatat kegiatan untuk unit mana pun memulai dari **Kegiatan saya**.

| Status | Arti |
|---|---|
| Direncanakan | Tanggal mulai belum tiba |
| Terlaksana | Tanggal mulai sudah lewat |
| Batal | Dibatalkan dengan alasan |

| Kelengkapan | Arti |
|---|---|
| Lengkap | Setiap bukti wajib sudah ada dan final |
| Belum lengkap | Masih dalam batas waktu |
| Terlambat | Lewat tanggal selesai ditambah batas hari jenis kegiatannya |

Administrator data organisasi juga melihat jumlah kegiatan yang terlambat dilengkapi. Pilih jumlah itu untuk membuka daftarnya.

![Daftar kegiatan](screenshots/kegiatan/daftar.png)

## Mendaftarkan kegiatan

Menu **Daftarkan kegiatan** mencatat unit, jenis, judul, tanggal, tempat, moda, penanggung jawab, peserta dari pegawai, dan dasar dari luar bila ada (hibah, regulasi, undangan pihak luar, permintaan mitra, asesmen eksternal). Peserta dipilih dengan mencentang namanya. Kotak **Cari** di atas daftar menyaring nama, dan nama yang sudah dipilih tercantum di bawah daftar. Peserta dari luar institusi cukup ada di file daftar hadir.

Daftar bukti wajib disalin dari jenis kegiatan pada saat pendaftaran. Perubahan daftar jenis kegiatan sesudahnya tidak mengubah kegiatan yang sudah terdaftar.

Kegiatan yang didaftarkan sesudah tanggal mulainya wajib disertai alasan keterlambatan, dan masuk laporan kegiatan yang terlambat didaftarkan.

![Daftarkan kegiatan](screenshots/kegiatan/baru.png)

## Mengubah, mengoreksi, membatalkan

| Keadaan | Cara |
|---|---|
| Belum dimulai | **Ubah kegiatan**: semua isian dapat diubah |
| Sudah dimulai | **Koreksi kegiatan**: unit, jenis, tanggal mulai, atau tanggal selesai, dengan alasan. Nilai lama, nilai baru, pelaku, dan alasan tampil di tab **Koreksi** |
| Tidak jadi dilaksanakan | **Batalkan kegiatan** dengan alasan. Buktinya tetap tersimpan |

## Bukti

Halaman kegiatan dimulai dari bukti yang masih kurang, lalu keterangan kegiatannya. Bagian lainnya ada di tab **Bukti**, **Naskah**, **Tindak lanjut**, dan **Koreksi**. Bukti dilampirkan dengan dua cara:

| Cara | Untuk | Status |
|---|---|---|
| **Lampirkan file** | Pindaian, foto, rekaman | Foto dan rekaman langsung final. Dokumen final bila kotak pernyataan sudah dibaca dan final dicentang dan isinya dicatat |
| **Hubungkan dokumen** | Nomor register, keputusan, atau naskah masuk yang sudah ada di aplikasi ini | Mengikuti sumbernya: keputusan yang berlaku final, keputusan yang dicabut tidak berlaku lagi |

Dokumen yang dilampirkan sebagai draf ditandai final kemudian dengan **Tandai final** di tab **Bukti**. Isi yang dicatat adalah tanggal, nomor bila ada, penanda tangan, dan ringkasan, sesuai yang tertulis pada dokumen. Aplikasi tidak membaca teks file. Pencarian memakai isi yang dicatat ini. Dokumen yang masih memuat isian kosong atau belum ditandatangani dibiarkan draf.

File tidak dapat dihapus atau diganti. Versi perbaikan dilampirkan sebagai bukti baru yang **menggantikan** bukti sebelumnya, dan bukti lama tetap tampil sebagai digantikan. File yang sama untuk dua kegiatan dilampirkan pada masing-masing kegiatan.

![Halaman kegiatan](screenshots/kegiatan/detail.png)

## Naskah internal

Tab **Naskah** pada halaman kegiatan memuat tautan untuk menyusun undangan, surat tugas, berita acara, atau notulen dari template. Pilih penerbit dan klasifikasi untuk naskah bernomor, isi bagian naskah, lalu pilih satu hingga tiga jabatan penanda tangan. **Pratinjau PDF** menyusun naskah bertanda DRAF.

**Ajukan untuk ditandatangani** mengambil nomor dari register (notulen tidak bernomor) lalu mengirim naskah ke Tawqi. Penanda tangan menandatangani dalam urutan apa pun; halaman naskah menampilkan siapa yang sudah menandatangani dan kapan.

| Hasil | Akibat |
|---|---|
| Semua menandatangani | Naskah berstatus ditandatangani, nomor ditetapkan, dan naskah menjadi bukti final kegiatan |
| Satu penanda tangan menolak | Nomor dibatalkan, naskah kembali menjadi draf dengan alasan penolakan; semua tanda tangan diminta lagi bila diajukan ulang |
| Masa jabatan penanda tangan berakhir | Naskah disusun ulang untuk pemegang jabatan yang baru dengan nomor yang sama, lalu dikirim lagi ke semua penanda tangan |

Pengajuan ditolak bila jabatan penanda tangan belum memiliki kode Tawqi, atau pemegangnya di Tawqi berbeda atau belum aktivasi. Bila jabatan sedang dijalankan Plh, Plh yang menandatangani dan naskah mencantumkan "Plh." di depan nama jabatannya; Plh itu harus sudah dikirim ke Tawqi (menu **Pemeriksaan Tawqi**) dan sudah aktivasi. Naskah yang sudah ditandatangani tetapi salah dicabut dengan **Cabut naskah** dan alasan; pencabutan juga dicatat di Tawqi dan buktinya tidak dihitung lagi.

Naskah untuk pemerintah atau pihak luar (laporan ke kementerian, berita acara bersama asesor) ditandatangani basah, dipindai, lalu dilampirkan sebagai file.

![Naskah kegiatan](screenshots/kegiatan/naskah.png)

## Tindak lanjut

**Catat tindak lanjut** pada halaman kegiatan mencatat uraian, jabatan pemilik, dan tenggat. Tindak lanjut melekat pada jabatan: bila pemegang jabatan berganti, pemegang baru yang menyelesaikannya. Tindak lanjut dari temuan audit, monev, RTM, dan asesmen akreditasi hanya dibaca uraiannya oleh orang yang disebut di bab [Siklus Mutu](12-mutu.md) dan [Akreditasi](13-akreditasi.md); pegawai lain melihat pemilik, tenggat, dan statusnya.

Menu **Tindak lanjut** memuat tindak lanjut milik jabatan yang dijalankan hari ini, dalam tab **Belum selesai** dan **Selesai**. Buka tindak lanjutnya, klik **Selesaikan tindak lanjut**, pilih kegiatan, keputusan, atau dokumen yang melaksanakannya, lalu isi catatan penyelesaian. Tindak lanjut yang salah diselesaikan dibuka kembali dengan alasan. Riwayatnya tetap tampil.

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

Agen AI seperti Claude Code dapat mencatat kegiatan atas nama pegawai: agen membaca file, menunjukkan hasil bacaannya, lalu mengirim catatan dan file aslinya setelah disetujui pegawai itu. Agen menggunakan token pribadi yang dibuat di menu **Token API**:

1. Pilih **Buat token**, lalu isi nama token, misalnya nama perangkat, dan tanggal berakhir (maksimal 90 hari).
2. Simpan. Token hanya tampil satu kali; salin ke agen saat itu juga.
3. **Cabut** token yang tidak digunakan lagi atau yang mungkin bocor.

Hak token sama dengan hak pemiliknya pada hari token digunakan. Jejak audit mencatat nama pemilik dan nama token. Petunjuk untuk agen ada di `docs/api/kegiatan.md`.

![Token API](screenshots/kegiatan/token.png)

## Jenis kegiatan

Menu **Jenis kegiatan** (administrator data organisasi) memuat dua tab, **Jenis kegiatan** dan **Jenis bukti**, masing-masing dapat dicari. Halaman satu jenis kegiatan menampilkan bukti yang diminta. Susunannya diubah di halaman itu dengan tanggal mulai berlaku. Kode yang pernah digunakan tidak dihapus dan tidak digunakan ulang. Jenis yang tidak digunakan lagi ditutup dengan tanggal.

![Jenis kegiatan](screenshots/kegiatan/jenis.png)

## Perekam kegiatan

Menu **Perekam kegiatan** (administrator sistem) memberi dan mencabut hak mencatat kegiatan satu unit kepada pegawai, dengan alasan. Hak berlaku juga untuk unit di bawahnya.

![Perekam kegiatan](screenshots/kegiatan/perekam.png)
