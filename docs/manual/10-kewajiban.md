# Kewajiban

Modul ini mencatat tugas berulang yang diwajibkan dokumen mutu dan peraturan, misalnya audit mutu internal tiap tahun, survei kepuasan tiap semester, atau pemeliharaan AC tiap tiga bulan. Aplikasi menghitung jatuh tempo setiap tugas, mendaftarkan kegiatannya sebelum jatuh tempo, mengingatkan pemiliknya, dan melaporkan tugas yang terlewat. Pemenuhan dinilai dari kelengkapan kegiatan (bab [Kegiatan dan Bukti](08-kegiatan.md)). Sasaran berupa angka, misalnya persentase kelulusan tepat waktu, tidak dicatat di modul ini.

Semua pegawai membaca daftar kewajiban dan jatuh temponya. Kewajiban dikelola administrator data organisasi dan pembawa fungsi penjaminan mutu institusi.

## Daftar kewajiban

Menu **Kewajiban** menampilkan kewajiban yang berlaku pada tanggal yang dipilih: judul, pemilik, unit yang dikenai, jadwal, dan sumber (dokumen, butir, dan revisinya). Daftar dapat disaring menurut judul, sumber, dan unit.

![Daftar kewajiban](screenshots/kewajiban/daftar.png)

## Menambah kewajiban

Tombol **Tambah kewajiban** pada daftar itu membuka formulir berikut. Isian jadwal dan pemilik menyesuaikan pilihan.

| Isian | Keterangan |
|---|---|
| Kode | Huruf kecil, angka, dan garis bawah. Kode tidak dapat diubah |
| Judul dan sumber | Sumber menyebut dokumen, butir, dan revisinya |
| Dipenuhi dengan kegiatan | Jenis kegiatan yang memenuhi kewajiban. Kewajiban terpenuhi saat bukti wajib kegiatannya lengkap |
| Pemilik | Jabatan, fungsi (misalnya penjaminan mutu), atau kepala setiap unit yang dikenai |
| Berlaku untuk | Satu unit, atau setiap unit dari satu jenis (misalnya setiap program studi) |
| Jadwal | Lihat tabel berikut |
| Hari sebelum jatuh tempo | Kapan kegiatan didaftarkan dan kapan pemilik diingatkan; keduanya wajib diisi |
| Tempat dan moda | Tempat dan moda kegiatan yang didaftarkan |
| Buat jatuh tempo sejak | Jatuh tempo sebelum tanggal ini tidak dibuat. Siklus yang lebih lama dimasukkan dari arsip |
| Berlaku sejak | Tanggal kewajiban mulai berlaku menurut sumbernya |

| Jadwal | Contoh |
|---|---|
| Tanggal tetap setiap tahun, semester, kuartal, atau bulan | Audit mutu internal setiap 30 Juni |
| Kalender akademik: sekian hari sebelum atau sesudah satu tanggal kalender akademik | Pengumpulan RPS 7 hari sebelum perkuliahan dimulai |
| Pemenuhan terakhir: setiap sekian bulan sesudahnya | Pemeliharaan AC tiga bulan sesudah pemeliharaan terakhir |
| Pemenuhan kewajiban lain: sekian hari kalender atau hari kerja sesudahnya | Rapat tinjauan manajemen 30 hari sesudah audit mutu internal selesai |

Tanggal pada jadwal kalender harus ada di setiap periode. Jadwal tahunan boleh memakai tanggal hingga akhir bulannya, kecuali 29 Februari; jadwal semesteran, kuartalan, dan bulanan paling besar tanggal 28. Aplikasi tidak menggeser tanggal ke akhir bulan yang lebih pendek. Aplikasi menolak kewajiban yang saling menunggu.

![Tambah kewajiban](screenshots/kewajiban/baru.png)

## Mengubah dan menutup kewajiban

Halaman kewajiban menampilkan ketentuannya yang terakhir, lalu jatuh temponya dan versinya dalam dua tab. **Ubah kewajiban** menyimpan versi baru yang berlaku sejak tanggal pilihan, dan versi lama tetap tercatat. Jatuh tempo yang belum tiba dan kegiatannya belum dimulai (belum ada bukti atau naskah) mengikuti versi baru; yang sudah lewat atau sudah dimulai tetap.

**Tutup kewajiban** menghentikan kewajiban sejak tanggal tertentu dengan alasannya, misalnya karena standar mutu tidak lagi memuatnya. Jatuh tempo sesudah tanggal itu yang kegiatannya belum dimulai ikut ditutup. Jatuh tempo sebelumnya tetap tercatat dan tetap masuk laporan.

![Halaman kewajiban](screenshots/kewajiban/detail.png)

## Kalender akademik dan hari libur

Jadwal menurut kalender akademik membutuhkan kalender akademik yang sudah ditandatangani. Kalender disusun pembawa fungsi penyusunan kalender akademik (Kepala Bagian Akademik) sebagai naskah internal pada kegiatan kewajiban **Penyusunan kalender akademik**: tahun akademik serta tanggal mulai semester, mulai perkuliahan, UTS, UAS, dan akhir semester untuk semester ganjil dan genap. Kalender berlaku sejak ditandatangani di Tawqi. Kalender yang direvisi ditandatangani sebagai naskah baru; kalender lama tetap dapat dibaca dengan naskahnya.

Bila kalender tahun akademik berikutnya belum ditandatangani menjelang akhir semester genap, administrator dan penyusun kalender diberi tahu satu kali. Jatuh tempo untuk semester yang belum ada kalendernya tidak dibuat.

Tenggat dalam hari kerja melewati akhir pekan dan hari libur. Menu **Kalender dan hari libur** memuat keduanya dalam dua tab, dan setiap tab dapat disaring menurut tahun. Di tab **Hari libur**, administrator data organisasi menetapkan hari libur satu tahun sekaligus dengan **Tetapkan hari libur**: tahun, dasar penetapannya, lalu satu baris per hari berbentuk `TTTT-BB-HH keterangan`. Bila hari libur suatu tahun belum ditetapkan, tenggat yang melewati tahun itu tidak dihitung dan administrator diberi tahu.

![Kalender akademik dan hari libur](screenshots/kewajiban/libur.png)

## Jatuh tempo

Pemeriksaan harian membuat jatuh tempo setiap kewajiban untuk setiap unit yang dikenai, sekian hari sebelum tanggalnya. Bersamaan dengan itu aplikasi mendaftarkan kegiatan yang direncanakan: diselenggarakan unit tersebut, pada tanggal jatuh tempo, dengan pemilik sebagai penanggung jawab (kepala unit lebih dahulu) dan pemilik lain sebagai peserta. Penanggung jawab mencatat kegiatan itu walaupun bukan pejabat unit penyelenggaranya.

Bila suatu unit tidak memiliki pemilik pada hari itu, misalnya program studi baru tanpa koordinator, jatuh tempo tidak dibuat dan administrator diberi tahu satu kali. Jatuh tempo dibuat pada pemeriksaan berikutnya sesudah pejabatnya dicatat.

| Status | Arti |
|---|---|
| Menunggu | Belum ada kegiatan |
| Berjalan | Kegiatan ada, belum lengkap, jatuh tempo belum lewat |
| Terpenuhi | Kegiatan lengkap paling lambat pada tanggal jatuh tempo |
| Terpenuhi terlambat | Kegiatan lengkap sesudah jatuh tempo |
| Terlewat | Jatuh tempo lewat dan kegiatan belum lengkap |
| Ditutup | Jatuh tempo tidak berlaku lagi, dengan alasannya |

Kegiatan lengkap pada tanggal bukti wajibnya yang terakhir menjadi final. Bukti final yang digantikan draf membuat kegiatan tidak lengkap lagi.

Menu **Jatuh tempo** menampilkan jatuh tempo pada rentang tanggal, dapat disaring menurut kewajiban, unit, dan status. Status **Belum selesai** mencakup jatuh tempo yang menunggu dan yang kegiatannya sedang berjalan.

![Jatuh tempo kewajiban](screenshots/kewajiban/kalender.png)

Halaman satu jatuh tempo menampilkan pemiliknya hari ini dan kegiatan pemenuhnya. Kegiatan yang sudah terdaftar, misalnya didaftarkan sebelum aplikasi membuat jatuh tempo, ditautkan di sini dengan **Tautkan kegiatan**. Daftar pilihannya memuat tanggal dan judul kegiatan yang jenis dan unitnya sama dengan jatuh tempo. Pengelola kewajiban dapat menutup satu jatuh tempo dengan alasannya, misalnya semester dibatalkan.

![Satu jatuh tempo](screenshots/kewajiban/jatuh-tempo.png)

## Pengingat dan pemberitahuan

Pemeriksaan harian mengirim pemberitahuan, masing-masing satu kali per jatuh tempo:

1. Sekian hari sebelum jatuh tempo, kepada pemilik.
2. Pada hari jatuh tempo, bila kegiatan belum lengkap, kepada pemilik.
3. Sehari sesudah jatuh tempo, bila kegiatan belum lengkap, kepada pemilik, kepala unit yang dikenai, dan pembawa fungsi penjaminan mutu. Orang yang memegang lebih dari satu kedudukan itu menerima satu pemberitahuan.

## Kewajiban saya

Menu **Kewajiban saya** membuka daftar tugas di [beranda](15-beranda.md) yang dibatasi pada kewajiban: jatuh tempo yang belum selesai dan menjadi tugas sendiri hari ini lewat jabatan, fungsi, atau kepemimpinan unit. Jatuh tempo yang sudah selesai ada di tautan **Semua jatuh tempo** di bawahnya.

![Kewajiban saya](screenshots/kewajiban/saya.png)

## Laporan kewajiban

Menu **Laporan kewajiban** menghitung jatuh tempo pada rentang tanggal per kewajiban dan unit: tepat waktu, terlambat, terlewat, ditutup, dan belum selesai. Setiap angka membuka daftar jatuh tempo yang dihitungnya. Laporan ini menjadi bukti bahwa siklus mutu berjalan setiap periode.

![Laporan kewajiban](screenshots/kewajiban/laporan.png)

## Arsip lewat agen AI

Siklus sebelum aplikasi berjalan (audit, rapat tinjauan manajemen, survei, kalender akademik yang sudah ditandatangani) dimasukkan lewat API oleh agen AI dengan token administrator (bab [Kegiatan dan Bukti](08-kegiatan.md), Token API). Kegiatannya dicatat lebih dahulu sebagai kegiatan arsip beserta buktinya, lalu jatuh temponya. Petunjuk untuk agen ada di `docs/api/kewajiban.md`.
