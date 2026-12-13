# Aplikasi Lain dan Permintaan Naskah

Aplikasi kampus lain, misalnya aplikasi akademik, dapat meminta aplikasi ini menerbitkan naskah. Aplikasi itu mengirim isinya; kop, tata letak, nomor, tanggal, dan tanda tangan diberikan di sini. Aplikasi lain juga dapat membaca data unit, jabatan, dan program studi, serta bahan wawancara dosen dan mahasiswa. Petunjuk teknis untuk pengembangnya ada di `docs/api/integrasi.md`.

## Istilah

| Istilah | Arti |
|---|---|
| Permintaan naskah | Naskah yang diminta aplikasi lain untuk diterbitkan di sini |
| Callback | Alamat di aplikasi pengirim yang menerima pemberitahuan hasil |
| Pemberitahuan | Kabar yang dikirim ke callback: naskah ditandatangani, ditolak, atau dicabut, data organisasi berubah, atau bahan wawancara terbit, diganti, atau ditarik |
| Tertutup | Perihal dan file naskah hanya terbaca oleh administrator data organisasi dan penanda tangannya |

## Mendaftarkan aplikasi

Pekerjaan administrator sistem, melalui menu **Aplikasi lain**.

1. Pilih **Daftarkan aplikasi**, lalu isi nama, kode, penanggung jawab, dan alamat callback. Kode tidak dapat diubah. Centang pilihan membaca unit, jabatan, dan program studi bila aplikasi itu memerlukannya. Centang pilihan membaca bahan wawancara hanya setelah pengembangnya menyatakan aplikasi itu siap menampilkannya.
2. Simpan, lalu salin **rahasia callback** yang tampil. Nilainya hanya tampil sekali.
3. Pada tab **Izin naskah**, pilih **Beri izin** untuk setiap gabungan jenis naskah, penerbit, dan klasifikasi yang boleh diminta. Permintaan di luar izin ditolak.
4. Pada tab **Kunci**, pilih **Buat kunci** dengan tanggal berakhir, lalu salin. Kunci juga hanya tampil sekali.
5. Serahkan kunci dan rahasia callback kepada penanggung jawab aplikasi melalui saluran yang aman, tidak melalui email atau grup percakapan.

![Halaman satu aplikasi](screenshots/integrasi/aplikasi.png)

Untuk mengganti kunci tanpa menghentikan layanan, buat kunci baru, pasang di aplikasi pengirim, lalu cabut kunci lama. Kedua kunci berlaku selama masa peralihan. **Ganti rahasia callback** langsung berlaku untuk pemberitahuan berikutnya, sehingga aplikasi penerima harus segera memasang rahasia yang baru.

**Nonaktifkan** menghentikan semua kunci aplikasi dan menarik permintaan yang belum bernomor. Naskah yang sudah dikirim ke penanda tangan tetap berjalan. Tindakan ini tidak dapat dibatalkan.

## Memantau permintaan

Menu **Permintaan naskah** untuk administrator data organisasi. Angka di sebelah menu adalah jumlah yang perlu ditindaklanjuti.

![Daftar permintaan naskah](screenshots/integrasi/permintaan.png)

Surat, surat tugas, dan memo langsung diberi nomor dan dikirim ke penanda tangan di Tawqi, tanpa pemeriksaan di sini. Permintaan masuk ke tab **Perlu tindakan** bila belum dapat diterbitkan atau belum dapat dikirim ke penanda tangan yang baru, dan kolom terakhir menyebut penyebabnya:

| Penyebab | Tindakan |
|---|---|
| Tidak ada yang menjalankan jabatan | Catat pemegang jabatan atau pelaksana hariannya di bab [Perubahan Struktur](04-perubahan.md) |
| Pemegang jabatan belum aktif di Tawqi, atau namanya berbeda | Lihat pemeriksaan Tawqi di bab [Keputusan](07-keputusan.md) |
| Masa jabatan penanda tangan berakhir sebelum ia menandatangani | Catat penggantinya di bab [Perubahan Struktur](04-perubahan.md) dan pastikan ia aktif di Tawqi. Naskah lalu dikirim kepadanya dengan nomor yang sama |
| Tawqi tidak dapat dihubungi | Tunggu. Pengiriman dicoba lagi secara otomatis |

Setelah penyebabnya teratasi, naskah terbit dengan sendirinya. Aplikasi pengirim melihat penyebab yang sama.

Bila penanda tangan menolak, nomornya dibatalkan dan permintaan berakhir. Perbaikannya dikirim aplikasi asal sebagai permintaan baru.

## Memeriksa draf keputusan

Keputusan yang dikirim aplikasi lain, misalnya tentang kalender akademik, masuk sebagai draf. Administrator data organisasi menerima pemberitahuan.

![Permintaan berupa draf keputusan](screenshots/integrasi/draf-keputusan.png)

1. Buka halaman draf keputusan dari permintaan itu dan periksa isinya beserta lampirannya.
2. Tentukan pembacanya. Bila keputusan ini mengubah atau mencabut keputusan lain, catat hubungannya.
3. Ajukan dari halaman draf, seperti keputusan lainnya.

Bila isinya harus diperbaiki di aplikasi asal, pilih **Tolak permintaan** dan isi alasannya. Aplikasi pengirim diberi tahu, dan draf itu tidak dapat diajukan lagi. Bila penanda tangan yang menolak, keputusan kembali menjadi draf dan diperbaiki di sini.

## Pemberitahuan yang gagal dikirim

Hasil setiap naskah diberitahukan ke aplikasi pengirim. Bila aplikasi itu tidak menjawab, pengiriman diulang dengan jeda yang makin panjang. Setelah percobaan terakhir gagal, pemberitahuan itu tampil di tab **Pemberitahuan gagal** beserta penyebabnya. Hubungi penanggung jawab aplikasi, lalu pilih **Kirim ulang** setelah aplikasinya pulih.
