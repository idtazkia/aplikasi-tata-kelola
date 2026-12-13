# Administrasi Sistem

Untuk pegawai yang memegang peran administrator sistem. Halaman pada kelompok menu **Pengaturan** yang dijelaskan di sini hanya terbuka untuk peran ini.

## Administrator sistem pertama

Instalasi baru belum memiliki pegawai. Pengelola server menetapkan email administrator pertama di konfigurasi `tatakelola.akses.admin-awal`, lalu:

1. Pemilik email tersebut masuk dan memegang peran administrator sistem dan administrator data organisasi.
2. Sebagai administrator data organisasi, ia mengimpor sejarah organisasi atau mencatat pegawai.
3. Sebagai administrator sistem, ia memberi peran administrator sistem kepada pegawai.

Setelah ada pegawai yang memegang peran administrator sistem, akun instalasi tidak dapat masuk lagi, kecuali email tersebut juga tercatat sebagai email pegawai. Dalam hal itu akun instalasi menjadi akun pegawai tersebut.

## Daftar akses

Menu **Akses** mencantumkan semua pegawai beserta peran dan status blokirnya. Daftar dapat disaring menurut nama atau email, peran, dan status blokir.

![Daftar akses](screenshots/admin-sistem/daftar-akses.png)

## Memberi dan mencabut peran

Pilih nama pegawai di daftar akses.

- **Memberi peran**: pilih **Beri peran**, pilih perannya, isi alasan, lalu simpan.
- **Mencabut peran**: pilih **Cabut** pada baris peran, isi alasan, lalu pilih **Cabut peran**.

![Akses pegawai](screenshots/admin-sistem/akses-orang.png)

Riwayat peran tetap tersimpan setelah peran dicabut. Perubahan berlaku pada klik berikutnya pegawai tersebut, termasuk jika ia sedang masuk.

## Peran dan izin

Menu **Peran dan izin** menampilkan izin satu peran, yang dipilih di **Peran**. **Bagian** membatasinya pada satu bagian aplikasi. Hanya dua peran yang diberikan dengan tangan, yaitu kedua administrator. Peran lain mengikuti catatan di aplikasi:

| Peran | Dimiliki oleh |
|---|---|
| Pegawai | Semua pegawai |
| Pejabat yang disebut | Yang menjalankan jabatan, dan penanggung jawab kegiatan |
| Perekam unit | Yang menjalankan jabatan, dan pegawai yang diberi hak mencatat kegiatan |
| Kepala unit, Ketua | Yang menjalankan jabatan kepala unit, kepala institusi |
| Wakil Ketua | Yang menjalankan jabatan di unit institusi dan melapor langsung kepada Ketua |
| Penjaminan mutu, Perencanaan | Pembawa fungsi itu untuk institusi |
| Auditor | Anggota tim audit mutu internal |

![Izin satu peran](screenshots/admin-sistem/peran-izin.png)

Untuk mengubahnya, pilih **Ubah izin**, ubah nilainya, lalu pilih **Simpan izin**:

- **tidak**: halaman atau tindakan ditolak.
- **boleh**: dapat dibuka melalui tautan atau alamatnya, tetapi tidak ada di menu.
- **boleh, di menu**: juga tampil di menu peran itu.

![Mengubah izin satu peran](screenshots/admin-sistem/ubah-izin.png)

Izin peran Pegawai berlaku bagi semua orang. Pada peran lain, keterangan "semua pegawai" di samping pilihan menunjukkan izin yang sudah dimiliki melalui peran Pegawai, sehingga nilai **tidak** pada peran itu tidak menghalangi orang itu membuka halamannya.

Izin hanya membuka halaman atau tindakan. Catatan mana yang boleh diubah tetap mengikuti unit dan tahapnya: kepala unit dengan izin menjawab audit hanya menjawab audit unitnya sendiri.

Izin membuka halaman ini dan halaman **Akses** tidak dapat diambil dari administrator sistem. Izin yang hanya dimiliki satu peran juga tidak dapat diambil; pilih **boleh** agar entrinya hilang dari menu. Setiap perubahan tercatat di jejak audit dan berlaku sejak halaman berikutnya dibuka.

## Memblokir akses

Aplikasi belum mencatat tanggal pegawai keluar. Selama itu, akses pegawai yang sudah keluar atau yang aksesnya dihentikan sementara dihentikan dengan blokir: pilih **Blokir akses** di halaman akses pegawai, isi alasannya, lalu simpan. Sesi pegawai yang sedang masuk berakhir pada klik berikutnya. Untuk mengizinkannya masuk kembali, pilih **Buka blokir** dan isi alasannya.

## Jejak audit

Menu **Jejak audit** menampilkan semua catatan dari yang terbaru, 25 per halaman: waktu, pelaku, peran yang digunakan pelaku, tindakan, dan uraiannya. Catatan dapat disaring menurut pelaku, tindakan, dan rentang tanggal.

![Jejak audit](screenshots/admin-sistem/jejak.png)

Yang dicatat: masuk, masuk yang ditolak, keluar, sesi yang diakhiri, pemberian dan pencabutan peran, perubahan izin peran, blokir dan pembukaan blokir, perubahan struktur yang diberlakukan, draf yang ditarik, impor sejarah, koreksi salah input, penghapusan, dan pembukaan data pribadi pegawai lain. Jejak tidak dapat diubah atau dihapus, termasuk oleh administrator sistem.
