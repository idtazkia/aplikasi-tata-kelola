# Perubahan Struktur

Untuk pegawai yang memegang peran administrator data organisasi. Struktur organisasi hanya berubah melalui perubahan: satu perubahan mencatat satu SK atau dokumen dasar, dengan satu atau beberapa butir. Menu **Perubahan organisasi** di kelompok **Sekretariat** mencantumkan semua perubahan beserta statusnya. Daftar dapat disaring menurut judul, status, dan dasar.

![Daftar perubahan](screenshots/perubahan/daftar.png)

## Membuat draf

Pilih **Buat perubahan**, lalu isi:

| Isian | Keterangan |
|---|---|
| Judul | Judul SK atau ringkasan perubahan |
| Tanggal berlaku | Tanggal perubahan mulai berlaku menurut SK, boleh di masa lalu atau di masa depan |
| Ketepatan tanggal | Hari, bulan, atau tahun, sesuai ketepatan tanggal yang diketahui dari dokumen |
| Dasar | SK, bukti lain, atau tidak terdokumentasi |
| Keterangan dasar | Nomor dan perihal SK, atau uraian bukti lain |
| Rute | Persetujuan untuk perubahan institusi; catat saja untuk perubahan yayasan |

![Formulir Buat perubahan](screenshots/perubahan/baru.png)

## Menambah butir

Di halaman draf, pilih **Tambah butir**, pilih jenis butirnya, isi formulirnya, lalu pilih **Tambah butir**. Tab **Butir** mencantumkan semua butir. Butir yang salah dihapus dengan tombol **Hapus** di sampingnya.

Tab **Pratinjau** memeriksa semua butir terhadap aturan struktur dan menampilkan unit yang berbeda antara sehari sebelum dan pada tanggal berlaku. Jika ada aturan yang dilanggar, pratinjau menjelaskan pelanggarannya dengan nama unit, jabatan, atau orang yang bersangkutan.

![Pratinjau draf](screenshots/perubahan/draf.png)

## Mengajukan perubahan

Pada rute persetujuan, tab **Persetujuan** menampilkan rutenya: jabatan yang mengusulkan, Senat bila butirnya memerlukan pertimbangan Senat, dan jabatan yang memutuskan. Rute ini ditetapkan menurut Statuta, per jenis butir. Pilih **Ajukan** untuk mengirim perubahan ke langkah pertama.

Sesudah diajukan, butir tidak dapat diubah. Pemegang jabatan pada setiap langkah menerima pemberitahuan sesuai urutan rute. Perubahan berlaku sesudah langkah terakhir disetujui; strukturnya berubah mulai tanggal berlaku.

| Kejadian | Akibat |
|---|---|
| Langkah dikembalikan | Perubahan kembali menjadi draf dengan catatan pengembali. Perbaiki butirnya, lalu ajukan lagi; persetujuan dimulai dari langkah pertama |
| Langkah ditolak | Perubahan selesai dengan status ditolak |
| Pengaju memilih **Tarik pengajuan** | Perubahan selesai dengan status ditarik |

Pengaju tidak dapat menyetujui langkah perubahan yang ia ajukan sendiri, termasuk jika ia memegang jabatan pada rute tersebut.

![Perubahan yang sedang dalam persetujuan](screenshots/perubahan/diajukan.png)

## Mencatat putusan atas nama pemegang jabatan

Pemegang jabatan yayasan, misalnya Ketua Yayasan, tidak masuk ke aplikasi. Bila langkah berikutnya untuk jabatan seperti itu, semua administrator data organisasi menerima pemberitahuan dan menemukan langkah tersebut di **Tugas persetujuan**. Administrator mencatat putusan yang sudah ditandatangani: pilih **Setujui**, **Kembalikan**, atau **Tolak**, lalu isi **Rujukan dokumen putusan** dengan nomor surat atau SK yayasan. Jejak audit mencatat administrator sebagai pencatat atas nama pemegang jabatan tersebut.

![Mencatat putusan atas nama Ketua Yayasan](screenshots/perubahan/atas-nama.png)

## Rute catat saja

Perubahan yayasan (unit yayasan, jabatannya, pemegangnya, dan orang yang dicatat untuknya) sudah diputuskan yayasan sendiri. Perubahan seperti ini menggunakan rute **Catat saja** dan diberlakukan langsung dengan **Berlakukan** pada tab **Pratinjau**. Rute catat saja menolak butir di luar yayasan.

## Badan dan fungsi

Badan dan fungsi juga dicatat melalui perubahan, dengan SK pembentukan atau penugasannya sebagai dasar:

| Butir | Isian |
|---|---|
| **Bentuk badan** | Jenis (senat, SPI, dewan penyantun, tim), kode, nama, unit lingkupnya, apakah wajib memiliki ketua dan sekretaris, jumlah anggota minimal, serta jabatan yang tidak boleh menjadi ketua atau sekretaris |
| **Tetapkan anggota badan** | Badan, peran, dan salah satu: jabatan (anggota karena jabatan) atau orang (anggota secara pribadi) |
| **Akhiri anggota badan** | Badan dan jabatan atau orang yang keanggotaannya berakhir |
| **Bubarkan badan** | Badan; keanggotaan dan fungsi yang dibawanya ikut berakhir |
| **Tugaskan fungsi** | Fungsi, cakupan (unit dan unit di bawahnya), dan salah satu pembawa: unit, jabatan, atau badan |
| **Akhiri penugasan fungsi** | Fungsi dan cakupannya |

Pratinjau menolak perubahan yang membuat badan tanpa ketua atau sekretaris yang diwajibkan, menempatkan jabatan terlarang sebagai ketua atau sekretaris, atau membuat anggota kurang dari jumlah minimal.

## Mengubah rute persetujuan

Rute persetujuan juga diubah melalui perubahan, dengan butir **Tetapkan rute persetujuan**: jenis butir yang diatur, jabatan sasaran bila rute hanya berlaku untuk jabatan tertentu (misalnya pengangkatan Wakil Ketua), jabatan pengusul, jabatan Senat bila perlu pertimbangan Senat, dan jabatan pemutus. Rute untuk jabatan sasaran tertentu mendahului rute umum jenis butir yang sama.
