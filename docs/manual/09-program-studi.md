# Program Studi

Modul ini mencatat setiap program studi dari usulan sampai penutupan: dosir usulan, pengajuan ke kementerian beserta permintaan revisinya, izin, akreditasi, dan penutupan. Semua pegawai membaca daftar dan catatan program studi; pencatatannya oleh administrator data organisasi.

## Daftar program studi

Menu **Daftar program studi** menampilkan program studi pada tanggal yang dipilih: jenjang dan gelar, tahap, koordinator, akreditasi yang berlaku, dan tanggal berakhirnya.

| Tahap | Arti |
|---|---|
| Usulan | Usulan dicatat, belum diajukan |
| Diajukan | Sudah diajukan lewat portal kementerian, belum ada hasil |
| Ditolak | Kementerian menolak; dapat diajukan lagi |
| Beroperasi | Izin berlaku; program studi menjadi unit dalam struktur organisasi |
| Penutupan | Keputusan penutupan berlaku; tidak menerima mahasiswa baru, mahasiswa yang ada diselesaikan atau dialihkan |
| Ditutup | Mahasiswa terakhir selesai dan unitnya dibubarkan |

![Daftar program studi](screenshots/prodi/daftar.png)

## Catatan program studi

Halaman program studi menampilkan **Riwayat tahap**: setiap tahap dengan tanggal mulainya dan dokumen dasarnya (pengajuan, surat penolakan, atau keputusan). Riwayat ini tidak dapat diubah; tahap hanya bertambah. Di bawahnya tercantum nama dan gelar dari waktu ke waktu, pengajuan dan permintaan revisi, riwayat akreditasi, dan penutupan.

![Catatan program studi](screenshots/prodi/detail.png)

## Mencatat usulan

Menu **Catat usulan** mencatat jenjang, nama menurut nomenklatur Permendikbudristek 16/2024, gelar, rumpun ilmu, rencana unit induk (misalnya fakultas yang akan dibentuk), penanggung jawab, tim penyusun, dan tanggal usulan dimulai. Usulan mendapat **kegiatan dosir** (bab [Kegiatan dan Bukti](08-kegiatan.md)) dengan daftar dokumen sesuai formulir portal; dokumen usulan dilampirkan di sana. Dosir dibaca tim penyusun, administrator, pembawa fungsi penjaminan mutu, dan pejabat unit induk. Dokumen pribadi dosen (KTP, ijazah) tidak diunggah ke aplikasi ini.

![Catat usulan program studi](screenshots/prodi/baru.png)

## Pengajuan, revisi, dan hasil

Pada halaman program studi, bagian **Catat**:

1. **Keputusan mengajukan**: tanggal dan dasar keputusannya (SK atau notulen, misalnya pertimbangan Senat).
2. **Pengajuan**: portal (SIAGA), id di portal, dan tanggal pengajuan. Tahap menjadi **Diajukan**.
3. **Permintaan revisi**: tanggal diterima, isi permintaan, dan tenggat; lalu jawabannya. Dokumen perbaikan dilampirkan di kegiatan dosir sebagai bukti yang menggantikan versi sebelumnya.
4. **Hasil**: penolakan dicatat dengan suratnya dari agenda naskah masuk; izin dicatat dengan keputusan izin dan unit program studi.

Unit program studi didirikan lebih dahulu lewat perubahan struktur (bab [Perubahan Struktur](04-perubahan.md)), mulai tanggal berlaku izin, dengan keputusan izin sebagai dasar. Aplikasi menolak unit yang bukan program studi atau yang didirikan pada tanggal lain.

## Akreditasi

Keputusan akreditasi dicatat berurutan: lembaga, nomor, peringkat sebagaimana tertulis, masa berlaku, keputusannya (dicatat sebagai keputusan pihak luar), dan keputusan yang digantikannya. Keputusan yang menggantikan membuat keputusan lama tidak berlaku lagi sejak tanggal mulainya, walaupun masa berlaku keputusan lama belum habis.

Akreditasi institusi dicatat di menu **Akreditasi institusi** dengan cara yang sama.

![Akreditasi institusi](screenshots/prodi/institusi.png)

Pemeriksaan harian mengingatkan koordinator program studi (atau Ketua untuk akreditasi institusi) dan pembawa fungsi penjaminan mutu 18, 12, dan 6 bulan sebelum akreditasi berakhir, masing-masing satu kali. Bila beberapa batas sudah terlewati saat keputusan dicatat, hanya batas terdekat yang dikirim. Akreditasi yang berakhir tanpa keputusan baru dilaporkan kepada administrator.

## Penutupan

Penutupan dicatat dengan keputusan penutupan, tanggal berhenti menerima mahasiswa, rencana pengalihan mahasiswa, dan perkiraan selesai. Jumlah mahasiswa yang tersisa dicatat dari waktu ke waktu. Unit program studi baru dapat dibubarkan lewat perubahan struktur setelah jumlahnya nol; sesudah itu tahap dicatat **Ditutup**. Catatan, dosir, dan riwayat akreditasinya tetap tersimpan.

## Laporan program studi

Menu **Laporan program studi** menampilkan, untuk rentang tanggal: akreditasi yang berakhir (program studi dan institusi), permintaan revisi yang belum dijawab, usulan yang belum diputuskan, dan program studi dalam penutupan.

![Laporan program studi](screenshots/prodi/laporan.png)

## Arsip lewat agen AI

Program studi yang sudah berjalan dan pengajuan terdahulu dimasukkan lewat API oleh agen AI dengan token administrator (bab [Kegiatan dan Bukti](08-kegiatan.md), Token API). Petunjuk untuk agen ada di `docs/api/prodi.md`.
