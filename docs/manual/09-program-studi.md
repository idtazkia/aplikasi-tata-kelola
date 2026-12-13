# Program Studi

Modul ini mencatat setiap program studi dari usulan hingga penutupan: dokumen usulan, pengajuan ke kementerian beserta permintaan revisinya, izin, akreditasi, dan penutupan. Semua pegawai membaca daftar dan catatan program studi; pencatatannya oleh administrator data organisasi.

## Daftar program studi

Menu **Program studi** menampilkan program studi pada tanggal yang dipilih: jenjang dan gelar, tahap, koordinator, dan akreditasi beserta masa berlakunya. Daftar dapat disaring menurut nama, jenjang, dan tahap. Tab **Lembaga akreditasi** berisi lembaga yang dapat dipilih saat mencatat akreditasi; administrator menambahkannya dengan **Tambah lembaga**.

| Tahap | Arti |
|---|---|
| Usulan | Usulan dicatat, belum diajukan |
| Diajukan | Sudah diajukan lewat portal kementerian, hasilnya belum ada |
| Ditolak | Kementerian menolak; dapat diajukan lagi |
| Beroperasi | Izin berlaku; program studi menjadi unit dalam struktur organisasi |
| Penutupan | Keputusan penutupan berlaku; tidak menerima mahasiswa baru, mahasiswa yang ada diselesaikan atau dialihkan |
| Ditutup | Mahasiswa terakhir selesai dan unitnya dibubarkan |

![Daftar program studi](screenshots/prodi/daftar.png)

## Catatan program studi

Bagian atas halaman menampilkan tahap, koordinator, kode PDDikti, dan akreditasi yang berlaku. Bagi administrator, **Perlu dikerjakan** menampilkan langkah berikutnya menurut tahap program studi. Rinciannya dibagi dalam tab:

| Tab | Isi |
|---|---|
| Riwayat | Setiap tahap dengan tanggal mulai dan dokumen dasarnya; nama dan gelar dari waktu ke waktu |
| Pengajuan | Pengajuan ke kementerian, permintaan revisi, dan jawabannya |
| Akreditasi | Keputusan akreditasi dan lembaga yang mengakreditasi |
| Penutupan | Rencana pengalihan dan jumlah mahasiswa tersisa |

Tab hanya tampil bila catatannya ada. Riwayat tahap tidak dapat diubah; tahap hanya bertambah.

![Catatan program studi](screenshots/prodi/detail.png)

## Mencatat usulan

**Catat usulan** pada daftar program studi mencatat jenjang, nama menurut nomenklatur Permendikbudristek 16/2024, gelar, rumpun ilmu, rencana unit induk (misalnya fakultas yang akan dibentuk), penanggung jawab, tim penyusun, dan tanggal usulan dimulai. Setiap usulan mendapat satu **kegiatan usulan** (bab [Kegiatan dan Bukti](08-kegiatan.md)) dengan daftar dokumen sesuai formulir portal; dokumen usulan dilampirkan di sana. Dokumennya dibaca tim penyusun, administrator, pembawa fungsi penjaminan mutu, dan pejabat unit induk. Dokumen pribadi dosen (KTP, ijazah) tidak diunggah ke aplikasi ini.

![Catat usulan program studi](screenshots/prodi/baru.png)

## Pengajuan, revisi, dan hasil

Urutan pencatatan pada halaman program studi:

1. **Catat keputusan mengajukan**: tanggal dan dasar keputusannya (SK atau notulen, misalnya pertimbangan Senat).
2. **Catat pengajuan ke kementerian**: portal (SIAGA), nomor pengajuan di portal, dan tanggalnya. Tahap menjadi **Diajukan**.
3. **Catat permintaan revisi** di tab Pengajuan: tanggal diterima, isi permintaan, dan tenggat. Jawabannya dicatat dengan **Catat jawaban**. Dokumen perbaikan dilampirkan di kegiatan usulan sebagai bukti yang menggantikan versi sebelumnya.
4. Catat hasilnya: **usulan ditolak** dengan suratnya dari agenda surat masuk, atau **izin terbit** dengan keputusan izin dan unit program studi.

Unit program studi didirikan terlebih dahulu lewat perubahan struktur (bab [Perubahan Struktur](04-perubahan.md)), mulai tanggal berlaku izin, dengan keputusan izin sebagai dasar. Aplikasi menolak unit yang bukan program studi atau yang didirikan pada tanggal lain.

## Akreditasi

**Catat akreditasi** di tab Akreditasi mencatat lembaga, keputusannya, nomor, peringkat sesuai tulisan pada keputusan, masa berlaku, dan keputusan yang digantikan. Keputusan lembaga akreditasi dicatat terlebih dahulu sebagai keputusan pihak luar (bab [Keputusan](07-keputusan.md)). Keputusan yang menggantikan membuat keputusan lama tidak berlaku lagi sejak tanggal mulainya, walaupun masa berlaku keputusan lama belum habis.

Akreditasi institusi dicatat di menu **Akreditasi institusi** dengan cara yang sama.

![Akreditasi institusi](screenshots/prodi/institusi.png)

Pemeriksaan harian mengingatkan koordinator program studi (atau Ketua untuk akreditasi institusi) dan pembawa fungsi penjaminan mutu 18, 12, dan 6 bulan sebelum akreditasi berakhir, masing-masing satu kali. Bila beberapa batas sudah terlewati saat keputusan dicatat, hanya batas terdekat yang dikirim. Akreditasi yang berakhir tanpa keputusan baru dilaporkan kepada administrator.

## Penutupan

**Catat penutupan** pada tab Riwayat mencatat keputusan penutupan, tanggal berhenti menerima mahasiswa, rencana pengalihan mahasiswa, dan perkiraan selesai. Sesudah itu jumlah mahasiswa tersisa dicatat dari waktu ke waktu di tab Penutupan. Unit program studi baru dapat dibubarkan lewat perubahan struktur setelah jumlahnya nol. Setelah unit dibubarkan, pilih **Nyatakan ditutup**. Catatan, dokumen usulan, dan riwayat akreditasinya tetap tersimpan.

## Laporan program studi

Menu **Laporan program studi** menampilkan, untuk rentang tanggal: akreditasi yang berakhir (program studi dan institusi), permintaan revisi yang belum dijawab, usulan yang belum diajukan, dan program studi dalam penutupan.

![Laporan program studi](screenshots/prodi/laporan.png)

## Arsip lewat agen AI

Program studi yang sudah berjalan dan pengajuan terdahulu dimasukkan lewat API oleh agen AI dengan token administrator (bab [Kegiatan dan Bukti](08-kegiatan.md), Token API). Petunjuk untuk agen ada di `docs/api/prodi.md`.
