# Administrasi Sistem

Untuk pegawai yang memegang peran administrator sistem. Menu **Akses** dan **Jejak Audit** hanya tampil untuk peran ini.

## Administrator sistem pertama

Instalasi baru belum memiliki pegawai. Pengelola server menetapkan surel administrator pertama di konfigurasi `tatakelola.akses.admin-awal`, lalu:

1. Pemilik surel tersebut masuk dan memegang peran administrator sistem dan administrator data organisasi.
2. Sebagai administrator data organisasi, ia mengimpor sejarah organisasi atau mencatat pegawai.
3. Sebagai administrator sistem, ia memberi peran administrator sistem kepada pegawai.

Setelah ada pegawai yang memegang peran administrator sistem, akun instalasi tidak dapat masuk lagi, kecuali surel tersebut juga tercatat sebagai surel pegawai. Dalam hal itu akun instalasi menjadi akun pegawai tersebut.

## Daftar akses

Menu **Akses** mencantumkan semua pegawai beserta peran dan status blokirnya.

![Daftar akses](screenshots/admin-sistem/daftar-akses.png)

## Memberi dan mencabut peran

Pilih nama pegawai di daftar akses.

- **Memberi peran**: pilih peran, isi alasan, lalu pilih **Beri peran**.
- **Mencabut peran**: isi alasan pencabutan pada baris peran, lalu pilih **Cabut**.

![Akses pegawai](screenshots/admin-sistem/akses-orang.png)

Riwayat peran tetap tersimpan setelah peran dicabut. Perubahan berlaku pada klik berikutnya pegawai tersebut, termasuk jika ia sedang masuk.

## Memblokir akses

Aplikasi belum mencatat tanggal pegawai keluar. Selama itu, akses pegawai yang sudah keluar atau yang aksesnya dihentikan sementara ditutup dengan blokir: isi **Alasan pemblokiran** di halaman akses pegawai, lalu pilih **Blokir**. Sesi pegawai yang sedang masuk berakhir pada klik berikutnya. Untuk membuka kembali, isi **Alasan membuka blokir**, lalu pilih **Buka blokir**.

## Jejak audit

Menu **Jejak Audit** menampilkan 200 entri terbaru: waktu, pelaku, peran yang digunakan pelaku, tindakan, dan uraiannya. Pilih jenis tindakan di **Tindakan** untuk menyaring.

![Jejak audit](screenshots/admin-sistem/jejak.png)

Yang dicatat: masuk, masuk yang ditolak, keluar, sesi yang diakhiri, pemberian dan pencabutan peran, blokir dan pembukaan blokir, perubahan struktur yang diberlakukan, draf yang ditarik, impor sejarah, koreksi salah input, penghapusan, dan pembukaan data pribadi pegawai lain. Jejak tidak dapat diubah atau dihapus, termasuk oleh administrator sistem.
