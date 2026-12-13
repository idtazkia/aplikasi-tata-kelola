# Strategi dan Indikator

Modul ini mencatat rantai perencanaan institusi: visi, misi, tujuan, dan sasaran (VMTS), Rencana Induk Pengembangan (RIP), Rencana Strategis (Renstra), dan Rencana Operasional (Renop) tiap tahun sampai ke kegiatan yang melaksanakannya. Setiap pernyataan rencana ditautkan ke pernyataan di atasnya beserta uraian kontribusinya, sehingga aplikasi dapat menelusuri rantai ke atas dan ke bawah, menemukan mata rantai yang putus, dan menghitung capaian indikator terhadap targetnya. Tugas berulang dari dokumen mutu dicatat di bab [Kewajiban](10-kewajiban.md), bukan di sini.

Semua pegawai membaca rencana yang berlaku, jejaknya, dan daftar indikator. Rencana institusi dikelola administrator data organisasi dan pembawa fungsi perencanaan institusi. VMTS program studi dan Renop unit dikelola kepala unitnya. Laporan capaian dan temuan rencana dibaca pengelola rencana dan pembawa fungsi penjaminan mutu.

## Jenis rencana dan pernyataannya

| Rencana | Pernyataan | Diturunkan dari |
|---|---|---|
| VMTS institusi | Visi, misi, tujuan | Visi → misi → tujuan dalam satu VMTS |
| VMTS program studi | Visi, misi, tujuan | VMTS institusi |
| RIP | Fase | Tujuan VMTS |
| Renstra | Sasaran, program | Sasaran dari fase RIP atau tujuan VMTS; program dari sasaran |
| Renop institusi | Butir | Program Renstra |
| Renop unit | Butir | Butir Renop unit induknya pada tahun yang sama, atau program Renstra |

Butir Renop menyebut jabatan penanggung jawab dan rentang tanggal pelaksanaannya, yang harus berada di dalam tahun Renop. Aplikasi menolak tautan yang melompati tingkat, misalnya program langsung ke tujuan, atau tautan ke VMTS program studi lain.

## Daftar rencana

Menu **Rencana** menampilkan semua rencana dengan versi yang berlaku hari ini dan drafnya. Pengelola membuat rencana baru di halaman yang sama: jenis, unit, kode, judul, rentang tahun (kecuali VMTS), dan keterangan apakah rencana dicatat dari arsip.

![Daftar rencana](screenshots/strategi/daftar.png)

## Menyusun draf

Halaman versi menampilkan pernyataan, tautan, indikator, target, dan temuan draf. Setiap pernyataan diberi kode yang tetap antarversi (misalnya `S1`, `P2.1`, `B-TI3`). **Tautkan** mengisi rencana atas, kode pernyataan atasnya, dan uraian kontribusi: bagaimana pernyataan ini membantu mencapai pernyataan di atasnya. Kontribusi wajib diisi dan tidak boleh disalin dari tautan lain.

**Buka revisi** di halaman rencana menyalin versi yang berlaku menjadi draf baru, lengkap dengan pernyataan, tautan, indikator, dan targetnya. Versi yang berlaku tetap berlaku sampai draf ditetapkan. **Batalkan draf** menutup draf tanpa menghapus isinya.

![Draf rencana](screenshots/strategi/versi.png)

### Tautan yang perlu dikonfirmasi ulang

Tautan mencatat versi pernyataan atas yang dikonfirmasi pengelola. Bila teks pernyataan atas berubah di versi baru yang ditetapkan, tautan di bawahnya ditandai **Turunan perlu dikonfirmasi ulang**. Pengelola rencana bawah membaca teks baru, lalu memilih **Konfirmasi ulang** atau memperbaiki pernyataannya. Tautan ke pernyataan yang teksnya tidak berubah tetap sah.

## Indikator dan target

Menu **Indikator** menampilkan indikator yang berlaku hari ini. Pengelola rencana institusi menambah indikator di halaman yang sama:

| Isian | Keterangan |
|---|---|
| Kode | Huruf besar, angka, dan tanda hubung; tetap antarversi |
| Satuan dan arah | Arah naik (makin besar makin baik) atau turun; indikator peringkat memakai skala, misalnya peringkat akreditasi |
| Metode | **Dilaporkan** oleh penanggung jawab dengan bukti; **Dihitung aplikasi** dari data modul lain; **Dari aplikasi lain** (PDDikti, SISTER, SILINCAH, HRIS) dengan rujukan datanya |
| Periode | Tahun, tahun akademik, atau semester |
| Penanggung jawab | Jabatan atau fungsi yang melaporkan capaian |
| Agregasi | Cara menggabungkan capaian unit menjadi capaian institusi: jumlah, rata-rata, rata-rata tertimbang dengan indikator bobot, minimum, atau tidak diagregasi |

Indikator tanpa metode hanya boleh dicatat dari arsip, dan menjadi temuan yang menghalangi penetapan rencana yang mengutipnya. **Ubah mulai tanggal** menyimpan definisi baru; capaian periode sebelumnya tetap dibaca dengan definisi lama.

![Daftar indikator](screenshots/strategi/indikator.png)

Di halaman draf, **Kutip** menautkan indikator ke sasaran atau program sebagai IKU atau IKT, dan **Tetapkan** mencatat target per unit dan periode. Target baru untuk unit dan periode yang sama menggantikan yang lama.

## Capaian

Halaman indikator menampilkan definisi, riwayat versinya, target dari semua rencana, dan capaian per unit dan periode.

- Capaian indikator **Dilaporkan** dicatat penanggung jawab, kepala unit, atau administrator, dengan minimal satu bukti (kegiatan, keputusan, atau naskah). Capaian awal (_baseline_) ditandai sebagai nilai awal.
- Capaian indikator **Dari aplikasi lain** dilampiri ekspor dari aplikasi sumbernya.
- Capaian indikator **Dihitung aplikasi** dihitung saat dibaca, misalnya jumlah kegiatan PkM yang lengkap atau peringkat akreditasi program studi. Rujukan data yang dihitung ditampilkan bersama nilainya.

Capaian yang salah diperbaiki dengan **Koreksi** beserta alasannya; capaian lama tetap tercatat. Sesudah periode berakhir, **Tutup periode** membekukan capaian yang dihitung aplikasi, sehingga bukti yang terlambat final tidak mengubah angka yang sudah dilaporkan.

Capaian institusi digabung dari capaian unit menurut agregasi indikatornya. Rata-rata tertimbang dibulatkan ke satu angka desimal.

![Halaman indikator](screenshots/strategi/indikator-detail.png)

## Temuan

Aplikasi memeriksa setiap draf dan setiap versi yang berlaku. Temuan yang menghalangi membuat penetapan ditolak; temuan lain dilaporkan sebagai bahan tindak lanjut.

| Temuan | Arti | Menghalangi penetapan |
|---|---|---|
| Tanpa induk | Pernyataan tidak ditautkan ke pernyataan di atasnya | Ya |
| Turunan perlu dikonfirmasi ulang | Teks pernyataan atas berubah sesudah tautan dikonfirmasi | Ya |
| Di luar periode | Butir dilaksanakan di luar tahun Renop | Ya |
| Target bentrok | Rencana lain menetapkan target berbeda untuk indikator, unit, dan periode yang sama | Ya |
| Target tidak tercapai dari unit di bawahnya | Target unit di bawah, bila semua tercapai, tidak menghasilkan target unit induk | Ya |
| Target berlawanan arah | Target suatu periode lebih rendah dari periode sebelumnya untuk indikator berarah naik, atau sebaliknya | Ya |
| Indikator tidak ada, Indikator tanpa metode | Indikator yang dikutip tidak berlaku atau belum punya cara pengukuran | Ya |
| Belum diturunkan, Program tanpa butir | Pernyataan belum punya pernyataan di bawahnya | Tidak |
| Belum ada capaian, Di bawah target | Capaian periode yang sudah berakhir kosong atau tidak mencapai target | Tidak |
| Butir tanpa kegiatan | Butir yang tanggal pelaksanaannya sudah lewat belum punya kegiatan | Tidak |

### Dugaan

Kontradiksi dan duplikasi tidak dapat dipastikan aplikasi. **Periksa kemiripan** di halaman draf membandingkan teks indikator, pernyataan, dan uraian kontribusi, lalu mencatat pasangan yang mirip sebagai dugaan. Pengelola rencana, pembawa fungsi penjaminan mutu, dan agen AI dengan token mereka juga dapat mengajukan dugaan kontradiksi, duplikasi, atau ketidaksesuaian dengan alasannya.

Dugaan yang terbuka menghalangi penetapan. Pengelola rencana atau pembawa fungsi penjaminan mutu memutuskan **Terima** (dugaan benar, rencana diperbaiki) atau **Tolak** (bukan masalah) beserta catatannya. Dugaan yang ditolak dibuka kembali bila teks yang dibandingkan berubah. Dugaan yang diterima tetap diterima dan ditandai teksnya sudah berubah.

Menu **Temuan rantai rencana** menampilkan semua dugaan dan temuan setiap rencana.

![Temuan rantai rencana](screenshots/strategi/temuan.png)

## Penetapan

| Rencana | Cara penetapan | Berlaku sejak |
|---|---|---|
| VMTS, RIP, Renstra, Renop institusi | Draf rencana dilampirkan pada draf keputusan (bab [Keputusan](07-keputusan.md)); pemeriksaan temuan dijalankan saat keputusan diajukan ke Tawqi | Tanggal berlaku keputusan, saat keputusan ditandatangani |
| Renop unit | **Ajukan** oleh kepala unit; **Setujui** atau **Kembalikan** dengan catatan oleh kepala unit induk | Tanggal persetujuan |
| Rencana dari arsip | **Catat dari arsip** dengan keputusan arsip atau keputusan pihak luar; temuan tidak menghalangi | Tanggal berlaku keputusan itu |

Renop yang diajukan muncul di daftar tugas kepala unit induk, yang juga menerima pemberitahuan. Renop yang dikembalikan muncul di daftar tugas kepala unitnya.

Bila unit induk tidak memiliki kepala, pengajuan Renop unit ditolak dan administrator diberi tahu satu kali.

Versi yang digantikan tetap dapat dibaca beserta masa berlakunya.

## Visi dan misi

Menu **Visi dan misi** menampilkan VMTS institusi atau program studi yang berlaku pada tanggal yang dipilih. Halaman rencana mencatat dokumen lain yang mengutip pernyataan VMTS, misalnya dokumen kurikulum. Bila pernyataan yang dikutip berubah, versi baru menampilkan daftar dokumen yang perlu diterbitkan ulang.

![Visi dan misi](screenshots/strategi/vmts.png)

## Jejak dan kegiatan

Halaman pernyataan menampilkan rantai ke atas sampai visi dan rantai ke bawah sampai butir Renop, dengan indikator, target, capaian, dan kegiatan di setiap simpul.

![Jejak pernyataan](screenshots/strategi/pernyataan.png)

Kegiatan yang melaksanakan butir Renop mencatat butir itu sebagai dasarnya di formulir kegiatan (bab [Kegiatan dan Bukti](08-kegiatan.md)). Butir harus berasal dari Renop yang berlaku pada tanggal mulai kegiatan, dan kegiatan harus dimulai di dalam tahun Renop tersebut.

## Laporan capaian

Menu **Laporan capaian** menampilkan setiap target pada periode yang dipilih dari rencana yang berlaku pada tanggal yang dipilih, dengan capaian, status tercapai, dan metode pengukurannya. Target yang belum memiliki capaian tetap ditampilkan.

![Laporan capaian](screenshots/strategi/capaian.png)

## Lewat agen AI

Rencana yang sudah ditetapkan sebelum aplikasi berjalan dimasukkan lewat API oleh agen AI dengan token pengelola rencana, lalu dicatat dari arsip dengan keputusan yang menetapkannya. Agen juga membaca seluruh rantai, temuan, dan capaian untuk analisis, dan mengajukan dugaan. Petunjuk untuk agen ada di `docs/api/strategi.md`.
