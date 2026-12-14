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
| Gelombang | Sekelompok pengajuan yang disiapkan bersama dengan instrumen dan periode yang sama |
| Pengajuan | Akreditasi satu program studi atau institusi pada sebuah gelombang |
| Zona | Penanda dokumen dalam paket: publik atau terbatas |

## Instrumen

Menu **Instrumen** menampilkan instrumen yang sudah dimuat. **Muat instrumen** menerima file YAML. Seluruh file diperiksa terlebih dahulu; bila ada kesalahan, pesannya menyebut semua kesalahan dan tidak ada yang disimpan. Instrumen yang sudah dimuat tidak dapat diubah. Perbaikan dimuat sebagai versi baru.

![Halaman instrumen](screenshots/akreditasi/instrumen.png)

Halaman instrumen memiliki tab **Indikator** dan **Butir bukti**, masing-masing dengan saringan kriteria. Setiap indikator dinilai dengan salah satu cara berikut:

| Penilaian | Skor |
|---|---|
| Rentang angka | Dihitung aplikasi dari capaian indikator kinerja di bab [Strategi dan Indikator](11-strategi.md) |
| Terpenuhi atau tidak | Dipilih penjaminan mutu: skor tertinggi atau 1 |
| Rubrik | Diisi penjaminan mutu, dari 1 hingga skor tertinggi |

**Petakan** menghubungkan butir dengan pernyataan standar atau rencana yang menjawabnya, dipilih dari daftar. Saringan **Belum dipetakan** menampilkan butir yang belum dijawab pernyataan mana pun.

## Gelombang dan pengajuan

Menu **Pengajuan akreditasi** menampilkan setiap pengajuan dengan jumlah butir per keadaan. Setiap angka membuka daftar butir dengan keadaan itu. Tab **Gelombang** menampilkan gelombang dengan instrumen dan periodenya.

![Daftar pengajuan](screenshots/akreditasi/daftar.png)

Untuk membuka gelombang:

1. Pilih **Buka gelombang**, pilih instrumennya, lalu **Lanjut**.
2. Isi kode gelombang dan periode yang ditinjau. Pencarian bukti membaca catatan dalam periode itu.
3. Isi periode angka untuk setiap indikator yang skornya dihitung dari rentang angka, misalnya `2027` atau `2026/2027` sesuai jenis periode indikatornya.
4. Di halaman gelombang, pilih **Tambah pengajuan** untuk setiap program studi.

Bukti butir institusi diisi sekali di tab **Butir institusi** dan berlaku untuk semua pengajuan di dalamnya.

![Halaman gelombang](screenshots/akreditasi/gelombang.png)

## Mengisi dan menilai bukti

Buka butir dari tabel di halaman pengajuan atau gelombang. Ada dua cara mengutip bukti:

- Pilih **Kutip** pada tabel **Catatan yang cocok**. Tabel ini hanya ada pada butir yang instrumennya menetapkan pencarian.
- Pilih **Kutip bukti**, pilih jenis catatannya (keputusan, kegiatan, dokumen terkendali, atau angka indikator), lalu pilih catatannya dari daftar. Untuk jenis lain, salin alamat halaman catatan dari browser.

Dokumen dari luar aplikasi diunggah terlebih dahulu sebagai bukti sebuah kegiatan, lalu kegiatannya dikutip. Catatan hanya dapat dikutip oleh orang yang berhak membaca filenya, karena kutipan membuka file itu bagi penilai butir.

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

Penjaminan mutu memilih **Terima bukti** atau **Kembalikan bukti** di bagian bawah halaman butir. Bukti baru dapat diterima setelah semua catatannya final. Bila file, keadaan, atau susunan bukti berubah sesudah diterima, butir kembali menunggu penilaian. Keberlakuan keputusan dilihat pada akhir periode yang ditinjau bila periode itu sudah lewat, sehingga SK yang berakhir sesudahnya tetap sah sebagai bukti.

## Halaman pengajuan

Halaman pengajuan memiliki tab kesiapan bukti, perkiraan skor, tahap, temuan asesor, dan paket. Tab kesiapan bukti dapat disaring menurut kriteria dan keadaan. **Perlu dikerjakan** di bagian atas menampilkan pekerjaan menurut peran pembacanya: butir yang perlu bukti atau dikembalikan bagi kepala program studi; bukti yang perlu dinilai, indikator tanpa skor, dokumen tanpa zona, dan temuan tanpa tindak lanjut bagi penjaminan mutu.

![Halaman pengajuan](screenshots/akreditasi/pengajuan.png)

### Perkiraan skor

Perkiraan skor dihitung penjaminan mutu; skor resmi ditetapkan lembaga akreditasi. Angka yang belum ada atau berada di luar semua rentang tidak diberi skor. Total dan perkiraan peringkat hanya tampil bila instrumen menyatakan bobot setiap indikator dan semua indikator memiliki skor. Bila tidak, halaman menyebut apa yang kurang; aplikasi tidak mengandaikan bobot. Indikator yang semua butirnya berlingkup institusi dinilai sekali untuk seluruh gelombang.

### Tahap, temuan, dan keputusan

**Catat tahap** mengisi tanggal pendaftaran, penyerahan dokumen, asesmen kecukupan, dan asesmen lapangan. Tanggalnya harus berurutan. Kegiatan tahap dipilih dari daftar kegiatan.

Temuan dicatat per kriteria sesudah tahap asesmennya dicatat. **Catat tindak lanjut** pada temuan menetapkan tindakan, jabatan penanggung jawab, dan tenggat; tahap asesmennya harus memiliki kegiatan, karena tindak lanjut tercatat pada kegiatan itu.

**Catat keputusan** memilih keputusan akreditasi yang sudah dicatat pada program studi atau institusi. Sesudah itu bukti dan skor pengajuan tidak dapat diubah. Butir institusi tertutup setelah semua pengajuan pada gelombang itu diputuskan. Tahap dan temuan tetap dapat dilengkapi.

## Paket

Paket berisi file bukti dari butir yang diterima beserta indeksnya, untuk dimuat ke situs akreditasi. Asesor membaca situs itu dan tidak memiliki akun di aplikasi ini.

Sebelum paket dibuat, setiap dokumen yang diterima harus memiliki zona:

| Zona | Syarat |
|---|---|
| Publik | Ada pernyataan bahwa dokumen tidak memuat ijazah, KTP, atau data pribadi lain (UU 27/2022) |
| Terbatas | Alasannya diisi |

**Buat paket** ditolak selama ada dokumen tanpa zona, dan pesannya menyebut dokumen itu. Alamat file di dalam paket tetap sama walaupun judul catatannya berubah atau filenya diganti dengan versi baru. Butir yang belum diterima tercantum di indeks tanpa file.

Halaman paket menampilkan isi per kriteria dan perubahannya dari paket sebelumnya: file yang ditambah, dihapus, atau berubah. Unduhan hanya tersedia bagi administrator data organisasi dan penjaminan mutu, karena paket memuat dokumen terbatas.

![Halaman paket](screenshots/akreditasi/paket.png)

## Pengisian melalui API

Instrumen, gelombang, kutipan bukti, dan riwayat pengajuan dalam jumlah banyak dapat diisi agen AI melalui API (`docs/api/akreditasi.md`) dengan token pribadi. Penerimaan bukti, skor, dan zona hanya dilakukan orang di halaman aplikasi.
