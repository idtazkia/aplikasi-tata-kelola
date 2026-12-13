# Akreditasi

Modul ini mengelola persiapan dan pelaksanaan akreditasi: instrumen lembaga akreditasi, bukti untuk setiap butirnya, kesiapan dan perkiraan skor, tahap asesmen beserta temuannya, dan paket dokumen untuk situs akreditasi. Keputusan lembaga akreditasi dicatat di bab [Program Studi](09-program-studi.md). Dokumennya sendiri berada di bab [Keputusan](07-keputusan.md), [Kegiatan dan Bukti](08-kegiatan.md), dan register dokumen terkendali; di sini dokumen itu dikutip, tidak diunggah ulang.

Semua pegawai membaca instrumen, gelombang, tahap, dan keputusan setiap pengajuan. Bagian lain halaman pengajuan dibatasi:

| Bagian | Pembaca |
|---|---|
| Isi paket, termasuk judul dokumennya | Kepala program studi yang diajukan, pembawa fungsi penjaminan mutu, administrator data organisasi |
| Kesiapan bukti, perkiraan skor, temuan asesor | Pembaca di atas, Ketua, Wakil Ketua, dan pemilik bukti yang dikutip pada pengajuan itu |

Pemilik bukti adalah penanggung jawab kegiatan yang dikutip, pejabat dan perekam unitnya, serta pemegang jabatan yang memiliki tindak lanjut yang dikutip.

Instrumen, gelombang, penilaian bukti, skor, temuan, dan paket dikelola administrator data organisasi dan pembawa fungsi penjaminan mutu institusi (pada contoh ini Kepala LPM). Kepala program studi mengisi bukti butir program studi pada pengajuan prodinya.

## Istilah

| Istilah | Arti |
|---|---|
| Instrumen | Daftar kriteria, indikator, dan butir bukti satu versi instrumen lembaga akreditasi |
| Butir | Satu bukti yang diminta instrumen, berlingkup institusi atau program studi |
| Gelombang | Sekelompok pengajuan yang disiapkan bersama dengan instrumen dan periode tinjauan yang sama |
| Pengajuan | Akreditasi satu program studi atau institusi pada sebuah gelombang |
| Zona | Penanda dokumen dalam paket: publik atau terbatas |

## Instrumen

Menu **Instrumen** menampilkan instrumen yang sudah dimuat. **Muat instrumen** menerima berkas YAML. Seluruh berkas diperiksa lebih dahulu; bila ada kesalahan, pesannya menyebut semua kesalahan dan tidak ada yang disimpan. Instrumen yang sudah dimuat tidak dapat diubah. Perbaikan dimuat sebagai versi baru.

![Halaman instrumen](screenshots/akreditasi/instrumen.png)

Setiap indikator dinilai dengan salah satu cara berikut:

| Penilaian | Skor |
|---|---|
| Pita angka | Dihitung aplikasi dari capaian indikator kinerja di bab [Strategi dan Indikator](11-strategi.md) |
| Terpenuhi atau tidak | Dipilih penjaminan mutu: skor tertinggi atau 1 |
| Rubrik | Diisi penjaminan mutu, dari 1 sampai skor tertinggi |

**Petakan** menautkan butir ke pernyataan standar atau rencana yang menjawabnya. Nomor butir yang belum dijawab pernyataan mana pun tercantum di atas tabel.

## Gelombang dan pengajuan

Menu **Pengajuan akreditasi** menampilkan setiap gelombang dengan jumlah butir per keadaan.

![Daftar pengajuan](screenshots/akreditasi/daftar.png)

Untuk membuka gelombang:

1. Pilih **Buka gelombang**, pilih instrumennya, lalu **Lanjut**.
2. Isi kode gelombang dan periode tinjauan. Pencarian bukti membaca catatan dalam periode itu.
3. Isi periode angka untuk setiap indikator berpita, misalnya `2027` atau `2026/2027` sesuai jenis periode indikatornya.
4. Di halaman gelombang, tambahkan pengajuan untuk setiap program studi.

Bukti butir institusi diisi sekali di gelombang dan berlaku untuk semua pengajuan di dalamnya.

![Halaman gelombang](screenshots/akreditasi/gelombang.png)

## Mengisi dan menilai bukti

Buka butir dari tabel di halaman pengajuan atau gelombang. Ada dua cara mengutip bukti:

- Pilih **Kutip** pada catatan yang ditemukan aplikasi. Daftar ini hanya ada pada butir yang instrumennya menetapkan pencarian.
- Salin alamat halaman keputusan, kegiatan, atau catatan lain dari peramban ke isian **Alamat halaman catatan, atau rujukannya**, lalu **Kutip**. Angka indikator ditulis `indikator:KODE:PERIODE`.

Dokumen dari luar aplikasi diunggah dahulu sebagai bukti sebuah kegiatan, lalu kegiatannya dikutip. Catatan hanya dapat dikutip oleh orang yang berhak membaca berkasnya, karena kutipan membuka berkas itu bagi penilai butir.

![Halaman butir](screenshots/akreditasi/isian.png)

Keadaan butir dihitung aplikasi dan tidak dapat diubah langsung:

| Keadaan | Arti |
|---|---|
| Belum ada bukti | Belum ada catatan yang dikutip |
| Bukti belum final | Ada catatan yang belum final, misalnya kegiatan yang buktinya belum lengkap atau keputusan yang tidak berlaku |
| Menunggu penilaian | Semua catatan final dan belum dinilai, atau buktinya berubah sesudah dinilai |
| Diterima | Penjaminan mutu menerima bukti |
| Dikembalikan | Penjaminan mutu mengembalikan bukti dengan catatan |
| Absen struktural | Bukti belum mungkin ada, dengan alasannya, misalnya karena siklusnya belum berjalan |

**Terima bukti** ditolak selama ada catatan yang belum final. Bila berkas, keadaan, atau susunan bukti berubah sesudah diterima, butir kembali menunggu penilaian. Keputusan dibaca pada akhir periode tinjauan bila periode itu sudah lewat, sehingga SK yang berakhir sesudahnya tetap sah sebagai bukti.

## Halaman pengajuan

Halaman pengajuan memuat kesiapan bukti per kriteria, perkiraan skor, tahap, temuan asesmen, dan paket.

![Halaman pengajuan](screenshots/akreditasi/pengajuan.png)

### Perkiraan skor

Perkiraan skor adalah hitungan penjaminan mutu, bukan penilaian lembaga akreditasi. Angka yang belum ada atau berada di luar semua pita tidak diberi skor. Total dan perkiraan peringkat hanya tampil bila instrumen menyatakan bobot setiap indikator dan semua indikator memiliki skor. Bila tidak, halaman menyebut apa yang kurang; aplikasi tidak mengandaikan bobot. Indikator yang semua butirnya berlingkup institusi dinilai sekali untuk seluruh gelombang.

### Tahap, temuan, dan keputusan

**Catat tahap** mengisi tanggal pendaftaran, penyerahan dokumen, asesmen kecukupan, dan asesmen lapangan. Tanggalnya harus berurutan. Kegiatan tahap diisi dengan alamat halaman kegiatannya.

Temuan dicatat per kriteria sesudah tahap asesmennya dicatat. **Catat tindak lanjut** pada temuan menetapkan tindakan, jabatan penanggung jawab, dan tenggat; tahap asesmennya harus memiliki kegiatan, karena tindak lanjut tercatat pada kegiatan itu.

**Catat keputusan** memilih keputusan akreditasi yang sudah dicatat pada program studi atau institusi. Sesudah itu bukti dan skor pengajuan tidak dapat diubah. Butir institusi tertutup setelah semua pengajuan pada gelombang itu diputuskan. Tahap dan temuan tetap dapat dilengkapi.

## Paket

Paket berisi bukti dari butir yang diterima, sebagai berkas beserta indeksnya, untuk dimuat ke situs akreditasi. Asesor membaca situs itu dan tidak memiliki akun di aplikasi ini.

Sebelum paket dibuat, setiap dokumen yang diterima harus memiliki zona:

| Zona | Syarat |
|---|---|
| Publik | Menyatakan bahwa dokumen tidak memuat ijazah, KTP, atau data pribadi lain (UU 27/2022) |
| Terbatas | Menulis alasannya |

**Buat paket** ditolak selama ada dokumen tanpa zona, dan pesannya menyebut dokumen itu. Alamat berkas di dalam paket dibentuk dari jenis dan id catatannya, sehingga tetap sama walaupun judul berubah atau berkasnya diganti dengan versi baru. Butir yang belum diterima tercantum di indeks tanpa berkas.

Halaman paket menampilkan isi dan perubahannya dari paket sebelumnya: berkas yang ditambah, dihapus, atau berubah. Unduhan hanya tersedia bagi administrator data organisasi dan penjaminan mutu, karena paket memuat dokumen terbatas.

![Halaman paket](screenshots/akreditasi/paket.png)

## Pengisian melalui API

Instrumen, gelombang, kutipan bukti, dan riwayat pengajuan dalam jumlah banyak dapat diisi agen AI melalui API (`docs/api/akreditasi.md`) dengan token pribadi. Penerimaan bukti, skor, dan zona hanya dilakukan orang di halaman aplikasi.
