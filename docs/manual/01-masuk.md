# Masuk dan Akses saya

## Masuk

Buka alamat aplikasi, lalu pilih **Masuk dengan Google** dan pilih akun Google institusi. Akun Google pribadi (`@gmail.com`) ditolak.

![Halaman masuk](screenshots/masuk/halaman-masuk.png)

Aplikasi menerima akun Google yang memenuhi semua syarat berikut:

- email akun sudah terverifikasi oleh Google;
- akun berasal dari domain institusi;
- email tersebut tercatat sebagai email pegawai di data organisasi;
- akses akun tidak sedang diblokir.

Jika salah satu syarat tidak terpenuhi, halaman masuk menampilkan alasannya.

![Masuk ditolak](screenshots/masuk/ditolak.png)

| Pesan | Tindakan |
|---|---|
| Hanya akun Google institusi yang dapat masuk. | Masuk dengan akun Google institusi |
| Hanya pegawai institusi yang tercatat yang dapat masuk. | Minta administrator data organisasi mencatat email institusi sebagai email pegawai |
| Akun Google ini tidak cocok dengan akun yang tercatat. | Email pegawai di data organisasi berbeda dengan email akun Google, misalnya setelah email kantor diganti. Minta administrator data organisasi mengoreksi email tersebut |
| Akses akun ini diblokir. | Hubungi administrator sistem |
| Email akun Google ini belum terverifikasi. | Verifikasi email di akun Google |

Setelah masuk, aplikasi membuka [Beranda](15-beranda.md): daftar tugas pengguna dan kalender institusi.

## Sesi

Sesi berakhir setelah 30 menit tanpa aktivitas, dan maksimal 12 jam sejak masuk. Setelah sesi berakhir, halaman masuk menampilkan pesan "Sesi telah berakhir". Masuk kembali untuk melanjutkan.

Peran dan blokir berlaku pada klik berikutnya. Setelah administrator sistem mencabut suatu peran, menu peran tersebut hilang pada klik berikutnya tanpa perlu keluar dan masuk kembali.

## Akses saya

Nama pengguna di kanan atas membuka halaman **Akses saya**: peran yang dipegang dan jabatan yang dijalankan pada tanggal yang dipilih.

![Akses saya](screenshots/masuk/akses-saya.png)

Pemegang jabatan yang sedang berhalangan tidak menjalankan jabatannya; Plh yang ditunjuk menjalankannya. Pada contoh di atas, Budi Contoh menjalankan jabatan Plh. Ketua pada 12 Mei 2026 selama Ketua berhalangan.

## Halaman yang tidak berwenang

Menu disusun menurut jenis pekerjaan: **Cari**, **Pekerjaan unit**, **Mutu dan akreditasi**, **Laporan**, **Sekretariat**, **Pengaturan**, dan **Pemuatan data awal**. Pilih nama kelompok untuk menampilkan atau menyembunyikan isinya. Di layar ponsel, menu dibuka dan ditutup dengan tombol **Menu** di bagian atas halaman. Kelompok yang tidak berisi halaman untuk peran pengguna tidak ditampilkan.

Isi menu mengikuti peran hari ini. Pegawai tanpa jabatan mendapat halaman pencarian dan kalender. Pejabat, perekam kegiatan, auditor, dan pembawa fungsi mendapat tambahan sesuai tugasnya. Beberapa halaman boleh dibuka walaupun tidak ada di menu, misalnya melalui tautan dari halaman lain. Halaman yang tidak boleh dibuka menampilkan pesan "Tidak berwenang" beserta nama izin yang diperlukan.

![Tidak berwenang](screenshots/masuk/tidak-berwenang.png)

## Keluar

Pilih **Keluar** di kanan atas. Pada komputer bersama, keluar juga dari akun Google di _browser_.
