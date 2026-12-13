# Siklus Mutu

Modul ini mencatat siklus SPMI (PPEPP: penetapan, pelaksanaan, evaluasi, pengendalian, peningkatan): buku standar mutu, audit mutu internal (AMI) beserta temuan dan rencana tindak lanjutnya (RTL), monitoring dan evaluasi (monev) capaian standar, rekapitulasi survei kepuasan, rapat tinjauan manajemen (RTM), dan laporan siklus per tahun akademik. Indikator, target, dan capaian dicatat di bab [Strategi dan Indikator](11-strategi.md); modul ini membaca angka yang sama. Kegiatan AMI, monev, survei, dan RTM tercatat sebagai kegiatan di bab [Kegiatan dan Bukti](08-kegiatan.md), sehingga bukti dan tindak lanjutnya ikut aturan bab itu.

Semua pegawai membaca standar yang berlaku, rencana audit, jumlah temuan, capaian indikator, rekapitulasi survei, dan laporan siklus. Angka satu tahun terkumpul di [Ringkasan kinerja](16-ringkasan-kinerja.md).

Laporan audit, uraian temuan, RTL, penilaian monev, dan RTM hanya dibaca orang berikut:

| Pembaca | Yang dibaca |
|---|---|
| Pejabat dan perekam unit yang bersangkutan, serta pejabat unit di atasnya | Catatan unit itu dan unit di bawahnya |
| Tim auditor | Unit yang diauditnya |
| Ketua, Wakil Ketua, pembawa fungsi penjaminan mutu, administrator data organisasi | Semua unit |
| Pemilik tindak lanjut | Temuan yang menjadi dasar tindak lanjutnya |

Bagi pegawai lain, halaman tersebut tidak ditemukan. Halaman lain yang merujuk catatan itu hanya menyebut jenis dan nomornya, misalnya "Temuan 2027-AMI-TI-01", tanpa tautan. Hak baca mengikuti jabatan yang dijalankan hari ini: kepala unit yang baru membaca audit terdahulu unitnya.

Standar, rencana audit, daftar periksa, survei, penilaian monev, dan catatan RTM dikelola administrator data organisasi dan pembawa fungsi penjaminan mutu institusi (pada contoh ini Kepala LPM). Temuan dicatat auditor unit yang diaudit. RTL dicatat kepala unit yang diaudit.

## Buku standar

Buku standar adalah rencana berjenis **Standar**; menu **Standar mutu** menampilkan daftar rencana jenis itu. Halaman versinya menampilkan setiap standar beserta pernyataannya. Isian pernyataan standar:

| Isian | Keterangan |
|---|---|
| Kode | Kode standar (`A.1`) atau kode pernyataan di bawahnya (`A.1.1`); tetap antarversi |
| Kelompok | **SN Dikti** atau **Melampaui SN Dikti**, diisi pada standar |
| ABCD | _Audience_ (subjek), _behavior_ (perilaku), _condition_ (kondisi), _degree_ (ukuran) setiap pernyataan |
| Rujukan | Pasal regulasi atau butir instrumen akreditasi yang menjadi dasar pernyataan |
| Indikator | Dikutip dari daftar indikator; satu indikator dapat dikutip Renstra dan buku standar sekaligus |
| Tautan | Tujuan VMTS yang didukung pernyataan, dengan uraian kontribusinya |

Temuan draf menandai pernyataan tanpa indikator, pernyataan tanpa tautan ke VMTS, standar tanpa pernyataan, standar dalam lingkup audit yang tidak punya butir periksa, dan indikator yang belum punya capaian tahun berjalan.

![Buku standar](screenshots/mutu/standar.png)

### Penetapan dan revisi

Buku standar ditetapkan dengan SK Ketua setelah ada persetujuan yayasan. **Catat persetujuan yayasan** menautkan SK yayasan yang sudah dicatat sebagai keputusan pihak luar; tanpa itu, draf SK penetapan tidak dapat diajukan. Pada draf revisi, setiap pernyataan yang berubah diberi alasan: rujukan ke temuan, tindak lanjut, atau kegiatan yang mendorong perubahan itu. Laporan siklus menghitung pernyataan yang berubah tanpa alasan.

## Audit mutu internal

Menu **Audit mutu internal** menampilkan rencana audit per tahun akademik. Pengelola memilih **Buat rencana audit** dan mengisi kode, tahun akademik, tujuan, buku standar, dan periode yang diaudit.

![Daftar audit](screenshots/mutu/audit-daftar.png)

### Menyusun rencana

Halaman audit memiliki tab **Unit yang diaudit**, **Daftar periksa**, dan **Laporan konsolidasi**. Pengelola memilih **Tambah unit** (tanggal, standar dalam lingkup, tempat, dan cara pelaksanaan), lalu **Tetapkan auditor** untuk setiap unit. Pertanyaan audit ditambahkan di tab Daftar periksa dengan **Tambah butir periksa**. Setiap unit memerlukan satu ketua auditor dan minimal dua auditor. Aplikasi menolak auditor yang tidak independen pada tanggal audit: pemegang jabatan di unit yang diaudit atau di unit bawahannya, anggota badan di unit itu, dan setiap atasan jabatan-jabatan tersebut dalam garis lapor hingga ke puncak. Pesan penolakan menyebut nama dan alasannya.

Butir periksa menyebut pernyataan standar yang diperiksa dan jenis buktinya:

| Jenis bukti | Isian | Yang dijawab unit |
|---|---|---|
| Catatan di aplikasi ini | Jenis catatan yang dicari, misalnya kegiatan lengkap berjenis PkM | Memilih catatan yang cocok pada periode audit; aplikasi menolak catatan di luar hasil pencarian |
| File yang diunggah unit | Uraian bukti yang diminta | Mengunggah file PDF |

Jenis catatan yang tersedia: kegiatan lengkap per jenis, keputusan yang berlaku tentang suatu hal, dokumen terkendali pada revisi terkini, dan tindak lanjut audit sebelumnya yang sudah selesai.

### Pengajuan dan persetujuan

**Ajukan ke Ketua** memeriksa kelengkapan tim dan independensi. Di bagian bawah halaman audit, Ketua memilih **Setujui** atau **Kembalikan** dengan catatan. Persetujuan ditolak bila jarak ke tanggal audit pertama kurang dari batas pemberitahuan (7 hari pada instalasi contoh). Setelah disetujui, aplikasi mendaftarkan satu kegiatan AMI untuk setiap unit dan memberi tahu kepala unitnya. SK tim audit dipilih dengan **Pilih SK tim audit**.

![Halaman audit](screenshots/mutu/audit.png)

### Evaluasi diri dan penilaian

Di bagian atas halaman unit, **Perlu dikerjakan** menampilkan jumlah butir yang belum dijawab atau dinilai dan temuan yang menunggu putusan. Kepala unit yang diaudit menjawab setiap butir di tab **Daftar periksa**: terpenuhi atau tidak, catatan, dan buktinya. Sebelum laporan final, jawaban hanya dibaca kepala unit, tim auditor unit itu, dan pembawa fungsi penjaminan mutu. Saat kunjungan, auditor menandai butir yang diliput, memberi hasil (**Melampaui**, **Mencapai**, **Belum mencapai**, **Menyimpang**), dan mencatat temuan dengan **Catat temuan**.

| Kategori temuan | Isian wajib | Tindak lanjut |
|---|---|---|
| KTS mayor | Kondisi, akar penyebab, akibat, rekomendasi | RTL maksimal 30 hari; penutupan diverifikasi |
| KTS minor | Kondisi, akar penyebab, akibat, rekomendasi | RTL maksimal 90 hari; penutupan diverifikasi |
| Observasi | Kondisi, rekomendasi | RTL maksimal 180 hari; selesai saat ditutup |
| Praktik baik | Kondisi | Tanpa RTL |

Kode temuan dibentuk aplikasi: tahun, `AMI`, kode unit, dan nomor urut (`2027-AMI-TI-01`). Kepala unit memilih **Terima** atau **Sanggah** dengan alasan; sanggahan diputuskan pembawa fungsi penjaminan mutu. Ketua auditor memilih **Finalkan laporan** setelah setiap butir punya hasil dan tidak ada temuan yang masih diusulkan atau disanggah.

![Halaman unit yang diaudit](screenshots/mutu/auditi.png)

## Temuan dan RTL

Halaman temuan menampilkan kategori, kriteria, kondisi, status konfirmasi, batas tenggat, dan RTL-nya. Kepala unit memilih **Susun RTL**, lalu mengisi tindakan dan tenggatnya. Batas tenggat dihitung dari tanggal laporan final menurut kategori; pembawa fungsi penjaminan mutu dapat menetapkan batas lain untuk standar tertentu. RTL tercatat sebagai tindak lanjut kegiatan AMI unit itu, sehingga tampil di laporan kegiatan dan tindak lanjut yang lewat tenggat.

Penutupan KTS menunggu verifikasi: setelah kepala unit menutup tindak lanjut, statusnya **Menunggu verifikasi** hingga ketua auditor memilih **Verifikasi penutupan**, lalu menerima atau mengembalikannya dengan catatan. Bila ketua auditor tidak lagi memegang jabatan, verifikasi dilakukan pembawa fungsi penjaminan mutu.

![Temuan dan RTL](screenshots/mutu/temuan.png)

Menu **Temuan audit** menampilkan temuan dari laporan yang sudah final untuk unit yang boleh dibaca, dengan saringan audit, unit, kategori, dan keadaan RTL. Tab **Batas hari RTL** menampilkan batas hari per kategori. Pembawa fungsi penjaminan mutu mengubahnya dengan **Ubah batas hari** dan tanggal mulai berlakunya; temuan yang laporannya sudah final tetap mengikuti batas lama.

![Daftar temuan](screenshots/mutu/temuan-daftar.png)

Pemeriksaan harian mengirim satu pemberitahuan kepada kepala unit dan pembawa fungsi penjaminan mutu untuk setiap KTS atau observasi yang belum punya RTL 14 hari kerja setelah laporan final. Hari kerja dihitung dari hari libur di bab [Kewajiban](10-kewajiban.md); bila hari libur tahun itu belum dimasukkan, administrator mendapat pemberitahuan dan pemeriksaan RTL tahun itu ditunda.

## Monev

Menu **Monev** menampilkan capaian setiap indikator buku standar yang berlaku pada periode yang dipilih, per unit, dibandingkan dengan targetnya. Hasil **Belum mencapai** perlu tindakan. Indikator tanpa target angka dinilai pembawa fungsi penjaminan mutu: **Tandai menyimpang** dengan alasan, atau dibiarkan tanpa tanda. Angka capaian terbuka bagi semua pegawai; penilaian, analisis, dan tindak lanjutnya tampil hanya untuk unit yang boleh dibaca.

**Daftarkan laporan monev** mencatat laporan sebagai kegiatan untuk satu periode. Setiap baris yang perlu tindakan diberi analisis dan tindak lanjut dengan **Catat analisis** (tindakan, jabatan, tenggat). Laporan monev tidak dapat dilampirkan sebagai final selama ada baris yang perlu tindakan tanpa analisis.

![Monev](screenshots/mutu/monev.png)

## Survei kepuasan

Survei dijalankan di luar aplikasi. Menu **Survei kepuasan** menampilkan rekapitulasinya. **Catat survei** mencatat satu survei sebagai kegiatan: kelompok responden, periode, jumlah populasi, dan jumlah responden. Aplikasi tidak menyimpan jawaban maupun identitas responden. Tingkat respons yang di bawah minimum kelompoknya ditandai.

| Kelompok | Tingkat respons minimum |
|---|---|
| Mahasiswa | 60% |
| Dosen | 90% |
| Tenaga kependidikan | 90% |
| Alumni | 20% |
| Pengguna lulusan | 30% |
| Mitra | 50% |

Indeks kepuasan dicatat sebagai capaian indikator di bab [Strategi dan Indikator](11-strategi.md).

![Survei kepuasan](screenshots/mutu/survei.png)

## Rapat tinjauan manajemen

Menu **Rapat tinjauan manajemen** menampilkan RTM; **Daftarkan RTM** mencatat rapat baru sebagai kegiatan beserta periode yang ditinjau. Halaman RTM menampilkan putusan rapat dan masukannya, satu tab per jenis masukan:

| Masukan | Isi |
|---|---|
| Putusan RTM sebelumnya | Tindak lanjut RTM terdahulu beserta statusnya |
| Temuan audit | Temuan dari laporan yang final pada periode tinjauan, dan temuan lama yang masih terbuka |
| Monev standar | Capaian indikator buku standar yang periodenya beririsan dengan periode tinjauan, dengan hasilnya |
| Laporan capaian | Capaian semua indikator rencana yang berlaku pada periode yang sama |
| Survei kepuasan | Rekapitulasi survei pada periode tinjauan |
| Laporan kewajiban | Per kewajiban dan unit: jumlah jatuh tempo yang dipenuhi tepat waktu, terlambat, dan terlewat |
| Tindak lanjut lewat tenggat | Tindak lanjut kegiatan yang melewati tenggat |
| Perubahan sejak RTM sebelumnya | Versi rencana dan buku standar yang mulai berlaku |

Hingga tanggal rapat, masukan dibaca langsung dari data terkini. Pada tanggal rapat, pemeriksaan harian membekukan masukan dan menutup periode indikator standar yang sudah berakhir; pembawa fungsi penjaminan mutu juga dapat memilih **Bekukan masukan** lebih awal. Koreksi capaian sesudah itu tidak mengubah masukan yang dibekukan.

**Catat putusan** mencatat putusan sebagai tindak lanjut kegiatan RTM: uraian, penanggung jawab, tenggat, dan masukan yang dijawabnya, dipilih dari daftar. **Putuskan temuan** mencatat putusan atas satu temuan audit: **RTL diterima**, **Tenggat diperpanjang** dengan tanggal baru, atau **Eskalasi**. Perpanjangan oleh RTM tidak dibatasi kategori; perubahan tenggat oleh kepala unit tetap dibatasi.

![Rapat tinjauan manajemen](screenshots/mutu/rtm.png)

## Laporan siklus

Menu **Laporan siklus** menyusun catatan satu tahun akademik per tahap PPEPP:

| Tahap | Catatan |
|---|---|
| Penetapan | Buku standar yang berlaku |
| Pelaksanaan | Laporan monev |
| Evaluasi | Audit beserta jumlah temuan dan yang sudah ditutup; survei kepuasan |
| Pengendalian | RTM |
| Peningkatan | Revisi standar beserta jumlah pernyataan yang berubah tanpa alasan; benchmarking dan tindak lanjutnya |

Rentang tahun akademik diambil dari kalender akademik di bab Kewajiban. Tahap tanpa catatan disebut di bagian atas laporan.

![Laporan siklus](screenshots/mutu/siklus.png)

## Arsip siklus terdahulu

Audit sebelum aplikasi berjalan dicatat dengan pilihan **Dicatat dari dokumen arsip** saat membuat rencana. Aturan tim, batas pemberitahuan, dan batas tenggat RTL tidak diterapkan pada audit arsip. **Catat audit arsip** mencatat rencana sebagai disetujui dan mendaftarkan kegiatan AMI tiap unit. Pembawa fungsi penjaminan mutu mencatat temuan, memfinalkan laporan dengan tanggal aslinya, dan mencatat RTL sesuai tulisan di laporan. Temuan yang tidak punya catatan penutupan tetap terbuka hingga pemiliknya menutupnya.

Pengisian buku standar, audit arsip, dan RTM terdahulu dalam jumlah banyak dapat dikerjakan agen AI lewat API (`docs/api/mutu.md`) dengan token pribadi pembawa fungsi penjaminan mutu.
