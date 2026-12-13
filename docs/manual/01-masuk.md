# Masuk dan Akses Saya

## Masuk

Buka alamat aplikasi, lalu pilih **Masuk dengan Google** dan pilih akun Google institusi. Akun Google pribadi (`@gmail.com`) ditolak.

![Halaman masuk](screenshots/masuk/halaman-masuk.png)

Aplikasi menerima akun Google yang memenuhi semua syarat berikut:

- surel akun sudah terverifikasi oleh Google;
- akun berasal dari domain institusi;
- surel tersebut tercatat sebagai surel pegawai di data organisasi;
- akses akun tidak sedang diblokir.

Jika salah satu syarat tidak terpenuhi, halaman masuk menampilkan alasannya.

![Masuk ditolak](screenshots/masuk/ditolak.png)

| Pesan | Tindakan |
|---|---|
| Hanya akun Google institusi yang dapat masuk. | Masuk dengan akun Google institusi |
| Hanya pegawai institusi yang tercatat yang dapat masuk. | Minta administrator data organisasi mencatat surel institusi sebagai surel pegawai |
| Akun Google ini tidak cocok dengan akun yang tercatat. | Surel pegawai di data organisasi berbeda dengan surel akun Google, misalnya setelah surel kantor diganti. Minta administrator data organisasi mengoreksi surel tersebut |
| Akses akun ini diblokir. | Hubungi administrator sistem |
| Surel akun Google ini belum terverifikasi. | Verifikasi surel di akun Google |

Setelah masuk, aplikasi membuka [Beranda](15-beranda.md): daftar tugas pengguna dan kalender institusi.

## Sesi

Sesi berakhir setelah 30 menit tanpa aktivitas, dan paling lama 12 jam sejak masuk. Setelah sesi berakhir, halaman masuk menampilkan pesan "Sesi telah berakhir". Masuk kembali untuk melanjutkan.

Peran dan blokir berlaku pada klik berikutnya. Setelah administrator sistem mencabut suatu peran, menu peran tersebut hilang pada klik berikutnya tanpa perlu keluar dan masuk kembali.

## Akses Saya

Nama pengguna di kanan atas membuka halaman **Akses Saya**: peran yang dipegang dan jabatan yang dijalankan pada tanggal yang dipilih.

![Akses Saya](screenshots/masuk/akses-saya.png)

Pemegang jabatan yang sedang berhalangan tidak menjalankan jabatannya; Plh yang ditunjuk menjalankannya. Pada contoh di atas, Budi Contoh menjalankan jabatan Plh. Ketua pada 12 Mei 2026 selama Ketua berhalangan.

## Halaman yang tidak berwenang

Menu disusun menurut jenis pekerjaan: **Cari**, **Pekerjaan unit**, **Mutu dan akreditasi**, **Laporan**, **Sekretariat**, **Pengaturan**, dan **Pemuatan data awal**. Pilih nama kelompok untuk membuka atau menutupnya. Kelompok yang tidak berisi halaman untuk peran Anda tidak ditampilkan.

Isi menu mengikuti peran hari ini. Pegawai tanpa jabatan mendapat halaman pencarian dan kalender. Pejabat, perekam kegiatan, auditor, dan pembawa fungsi mendapat tambahan sesuai tugasnya. Beberapa halaman boleh dibuka walaupun tidak ada di menu, misalnya lewat tautan dari halaman lain. Halaman yang tidak boleh dibuka menampilkan pesan "Tidak berwenang" beserta nama izin yang diperlukan.

![Tidak berwenang](screenshots/masuk/tidak-berwenang.png)

## Keluar

Pilih **Keluar** di kanan atas. Pada komputer bersama, keluar juga dari akun Google di _browser_.
