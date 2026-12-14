# Struktur Organisasi

Semua pegawai yang sudah masuk dapat membuka halaman-halaman di bab ini.

## Struktur pada suatu tanggal

Menu **Struktur organisasi** membuka tab **Bagan**: jabatan beserta pemegangnya, disusun menurut garis lapor. Jabatan tanpa atasan dan tanpa bawahan tercantum di **Tanpa garis lapor**. Tab **Unit dan jabatan** memuat isi yang sama menurut susunan unit. Keduanya menampilkan keadaan pada tanggal yang dipilih. Isi tanggal di **Per tanggal**, lalu pilih **Tampilkan**. Tanggal yang lampau menampilkan struktur sebagaimana tercatat pada tanggal itu, termasuk nama unit dan jabatan yang berlaku saat itu.

![Bagan organisasi](screenshots/struktur/struktur.png)

![Unit dan jabatan](screenshots/struktur/unit-jabatan.png)

Pada tab **Unit dan jabatan**, setiap unit menampilkan kode dan jenisnya, dan di bawahnya jabatan unit tersebut, atasan jabatan ("melapor kepada"), dan pemegangnya. Pemegang yang sedang berhalangan ditandai **berhalangan**; Plh yang menggantikannya tercantum di jabatan yang sama.

Bagian **Peringatan** muncul jika pada tanggal itu ada Plh yang menjabat lebih lama dari batas yang ditetapkan, atau pemegang jabatan yang menjalani periode melebihi jumlah periode maksimum jabatannya. Tab **Jabatan kosong** mencantumkan jabatan tanpa pemegang.

## Badan dan fungsi

Tab **Badan** menampilkan kelompok beranggota: Senat, Satuan Pengawas Internal, Dewan Penyantun, serta tim, panitia, atau gugus tugas yang dibentuk dengan SK untuk masa tertentu. Setiap anggota tercantum dengan perannya (ketua, sekretaris, anggota) dan cara duduknya:

| Cara duduk | Arti |
|---|---|
| Karena jabatan | Siapa pun yang menjalankan jabatan itu pada tanggal yang dipilih, misalnya Wakil Ketua I sebagai anggota Senat. Bila pemegang jabatan berganti, anggota badan ikut berganti |
| Secara pribadi | Orang yang ditunjuk namanya, misalnya wakil dosen di Senat atau anggota dari luar institusi di Dewan Penyantun |

Tab **Fungsi** menampilkan tanggung jawab yang harus dijalankan institusi, misalnya penjaminan mutu. Tabel fungsi menunjukkan siapa yang membawanya untuk setiap cakupan: unit (pejabat unit itu), jabatan, atau badan. Cakupan yang lebih dekat berlaku terlebih dahulu: penjaminan mutu untuk satu program studi dapat dibawa koordinatornya, sementara program studi lain tetap dibawa unit penjaminan mutu institusi. Aplikasi menggunakan fungsi ini untuk menentukan siapa yang membaca dokumen usulan program studi dan siapa yang diingatkan sebelum akreditasi berakhir.

## Unit

Nama unit membuka halaman unit: riwayat nama dan induk unit sejak dibentuk, masing-masing dengan dasar penetapannya.

![Halaman unit](screenshots/struktur/unit.png)

## Orang

Nama pemegang jabatan, atau menu **Orang**, yang dapat disaring menurut nama, email, dan jenis, membuka halaman orang: jenis (pegawai atau eksternal), email, dan riwayat jabatan beserta dasarnya.

![Halaman orang](screenshots/struktur/orang.png)

Nomor telepon, NIP, dan NIDN hanya tampil untuk pegawai yang bersangkutan dan untuk administrator data organisasi. Setiap kali administrator data organisasi membuka data pribadi pegawai lain, aplikasi mencatatnya di jejak audit.

## Fakta tanpa SK

Menu **Fakta tanpa SK** mencantumkan unit, jabatan, dan pengangkatan yang berlaku pada tanggal yang dipilih dengan dasar selain SK, misalnya surat tugas, berita acara, atau bukti lain. Daftar dapat disaring menurut jenis faktanya. Daftar ini menjadi bahan penerbitan SK yang belum ada.

![Fakta tanpa SK](screenshots/struktur/fakta-tanpa-sk.png)
