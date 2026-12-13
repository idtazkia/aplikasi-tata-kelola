# Beranda

Beranda terbuka setelah pengguna masuk. Halaman ini berisi daftar tugas pengguna dan kalender institusi. Nama aplikasi **Tata Kelola** di kiri atas dan menu **Beranda** membuka halaman yang sama.

![Beranda dengan kalender bulanan](screenshots/beranda/bulan.png)

## Tugas saya

Daftar ini mengumpulkan pekerjaan pengguna dari semua bagian aplikasi. Judul tugas membuka halaman tempat tugas dikerjakan. Tugas hilang dari daftar setelah dikerjakan, tanpa perlu ditandai selesai.

Tugas diurutkan dari yang paling mendesak:

| Urutan | Warna tepi | Isi |
|---|---|---|
| 1 | Merah | Terlambat, dimulai dari yang paling lama |
| 2 | Kuning | Jatuh tempo hari ini |
| 3 | Biru | Tanpa tanggal, tetapi ada orang lain yang menunggu, misalnya persetujuan dan tanda tangan |
| 4 | Abu-abu | Jatuh tempo dalam 30 hari ke depan, dimulai dari yang paling dekat |

Jumlah hari pada urutan keempat diatur saat aplikasi dipasang. Akreditasi yang akan berakhir muncul lebih awal, yaitu sejak pengingat pertamanya.

Daftar dapat dibatasi menurut jenisnya, misalnya **Persetujuan**, **Kewajiban**, atau **Tindak lanjut**. Angka di belakang nama jenis adalah jumlah tugasnya, dan jenis tanpa tugas tidak ditampilkan. Saat dibatasi, tugas yang jatuh tempo lebih lama lagi, hingga satu tahun ke depan, muncul di bawah **Sesudah itu, hingga satu tahun**. Pilih **Semua** untuk kembali ke daftar lengkap. Menu **Tugas persetujuan** dan **Kewajiban saya** membuka daftar yang sama dengan jenis yang sudah dipilih.

| Penerima | Tugas yang muncul |
|---|---|
| Pejabat pada rute persetujuan | Perubahan struktur yang menunggu putusannya |
| Penanda tangan | Naskah yang menunggu tanda tangan di Tawqi |
| Penanggung jawab kegiatan | Bukti kegiatan yang belum lengkap |
| Pemegang jabatan | Tindak lanjut milik jabatannya |
| Kepala unit induk | Renop unit di bawahnya yang menunggu persetujuan |
| Kepala unit | Renop unitnya yang dikembalikan dengan catatan |
| Penanggung jawab indikator | Capaian yang belum dilaporkan setelah periodenya berakhir. Indikator yang dihitung aplikasi tidak muncul |
| Pemilik kewajiban | Jatuh tempo yang belum terpenuhi |
| Kepala unit yang diaudit, auditor, Ketua, dan pembawa fungsi penjaminan mutu | Langkah audit mutu internal yang menjadi bagiannya |
| Kepala program studi dan pembawa fungsi penjaminan mutu | Bukti akreditasi yang perlu diperbaiki atau dinilai, akreditasi yang akan berakhir |
| Administrator data organisasi | Keputusan yang ditolak atau belum terkirim ke Tawqi, keputusan yang akan berakhir, nomor tanpa file, permintaan dari aplikasi lain |

Naskah dengan beberapa penanda tangan tetap tampil hingga semua penanda tangan selesai, termasuk bagi yang sudah menandatanganinya.

## Pencarian

Isian di bagian atas setiap halaman mencari orang, keputusan, nomor naskah, dan kegiatan sekaligus. Ketik minimal dua huruf, lalu pilih **Telusuri**. Orang dicari menurut nama, keputusan menurut perihal, nomor, atau penerbit, nomor naskah menurut nomor atau perihal, dan kegiatan menurut judul.

![Hasil pencarian](screenshots/beranda/cari.png)

Hasilnya hanya memuat catatan yang dapat dibuka pengguna. Keputusan yang tidak boleh dibacanya dan perihal nomor yang tertutup tidak muncul. Setiap jenis catatan memiliki tab dengan jumlah hasilnya. Satu jenis menampilkan maksimal 200 hasil; tambahkan kata untuk mempersempitnya.

## Kalender

Kalender menampilkan tanggal seluruh institusi dan isinya sama bagi semua pegawai: kewajiban, kegiatan, kalender akademik, tahap dan masa berlaku akreditasi, serta hari libur. Tombol **‹** dan **›** berpindah bulan, dan **Bulan ini** kembali ke bulan berjalan. Judul pada kalender membuka catatannya.

Pilihan unit menampilkan tanggal milik unit tersebut beserta tanggal yang berlaku untuk seluruh institusi. Pilihan jenis membatasi kalender pada satu jenis; hari libur tetap tampil.

Kewajiban yang sama di beberapa unit pada hari yang sama digabung menjadi satu baris, misalnya "2 unit". Warnanya mengikuti unit yang paling perlu perhatian, dan barisnya membuka daftar semua unit tersebut.

## Rencana satu tahun

Tombol **Satu tahun** menampilkan dua belas bulan sekaligus. Nama bulan membuka kalender bulan tersebut.

![Kalender satu tahun](screenshots/beranda/tahun.png)

Baris bergaris putus-putus adalah kewajiban yang direncanakan. Tanggalnya dihitung dari jadwal kewajiban, dan catatannya baru dibuat menjelang jatuh tempo. Rencana dapat bergeser bila tanggalnya bergantung pada kegiatan lain, misalnya rapat tinjauan manajemen yang dijadwalkan 30 hari setelah audit selesai.

Dua keadaan membuat rencana belum tampil:

- kalender akademik tahun tersebut belum dicatat, untuk kewajiban yang mengikuti tanggal akademik;
- hari libur tahun tersebut belum dicatat, untuk kewajiban yang dihitung dalam hari kerja.

## Menambah tanggal

Kalender tidak diisi langsung. Tugas yang berulang dicatat sebagai [kewajiban](10-kewajiban.md), acara yang berlangsung sekali dicatat sebagai [kegiatan](08-kegiatan.md), dan tanggal semester berasal dari kalender akademik.
