# Keputusan

Modul ini menyusun SK sebagai data: kepala, menimbang, mengingat, memperhatikan, diktum, tembusan, lampiran, dan relasinya dengan SK lain. Nomor diberikan register pada saat SK ditetapkan, naskah PDF disusun aplikasi, lalu dikirim ke Tawqi untuk ditandatangani pejabat penerbit. SK yang ditandatangani menjadi dasar perubahan data organisasi yang dibawanya. Penyusunan, penetapan, dan pencatatan hanya untuk administrator data organisasi; pegawai hanya membaca SK yang boleh dibacanya.

## Daftar keputusan

Menu **Daftar keputusan** menampilkan SK yang berlaku hari ini dan dapat Anda baca. Centang **Termasuk yang tidak berlaku** untuk melihat juga SK yang sudah dicabut atau berakhir. Administrator juga melihat draf, SK yang menunggu tanda tangan, SK yang segera berakhir, dan fakta organisasi yang SK dasarnya tidak berlaku lagi.

![Daftar keputusan](screenshots/keputusan/daftar.png)

## Menyusun draf

Menu **Susun keputusan** membuat draf dari penerbit, klasifikasi, tentang, tempat, dan tanggal mulai berlaku. Halaman draf memuat setiap bagian SK:

| Bagian | Isi |
|---|---|
| Menimbang, mengingat, memperhatikan, tembusan | Satu butir per baris. SK lain di aplikasi ini dapat ditambahkan sebagai dasar hukum; dasar hukum yang tidak berlaku lagi ditandai |
| Diktum | Satu diktum per baris. Label KESATU, KEDUA, dan seterusnya mengikuti urutan baris |
| Lampiran | Berkas PDF dengan judul |
| Perubahan data organisasi yang dibawa | Draf perubahan pada rute persetujuan. Tanggal berlakunya harus sama dengan tanggal berlaku SK |
| Mengubah atau mencabut | SK yang sudah ditetapkan, seluruhnya atau satu diktum |
| Dokumen terkendali yang diberlakukan | Dokumen baru atau revisi dokumen yang ada; kodenya diberikan saat SK ditetapkan |
| Pembaca | Semua pegawai, jabatan, unit, atau orang. Penanda tangan, orang yang disebut dalam perubahan, dan administrator selalu dapat membaca |

**Pratinjau PDF** menyusun naskah bertanda DRAF tanpa nomor.

![Draf keputusan](screenshots/keputusan/draf.png)

## Menetapkan dan menandatangani

**Tetapkan dan kirim ke Tawqi** memeriksa draf, mencadangkan nomor, menyusun naskah, lalu mengirimnya ke Tawqi. Penetapan ditolak bila:

| Keadaan | Yang dilakukan |
|---|---|
| Diktum atau pembaca belum diisi | Lengkapi draf |
| Perubahan yang dibawa belum disetujui semua langkah sebelum langkah penanda tangan | Tunggu persetujuan pada rute |
| Jabatan penerbit tidak memiliki kode Tawqi, misalnya Ketua Senat | SK penerbit itu belum dapat ditetapkan melalui aplikasi. Kode Tawqi dicatat saat jabatan didirikan, dan belum ada butir perubahan untuk menambahkannya kemudian |
| Jabatan penerbit sedang dijalankan Plh | Plh tidak menandatangani SK; tunggu pemegang jabatan hadir, atau angkat Plt |
| Pemegang jabatan di Tawqi berbeda, kosong, atau belum aktivasi | Lihat **Pemeriksaan Tawqi** dan minta administrator Tawqi memperbaikinya |

Sesudah dikirim, SK berstatus **Menunggu tanda tangan**. Bila Tawqi tidak dapat dihubungi, nomor tetap dicadangkan dan halaman SK menampilkan **Kirim ulang** dan **Tarik dan batalkan nomor**.

Hasil dari Tawqi:

| Hasil | Akibat |
|---|---|
| Ditandatangani | SK berstatus **Ditetapkan**, PDF bertanda tangan tersimpan, nomor ditetapkan, perubahan yang dibawa diberlakukan, SK yang dicabut seluruhnya juga dicabut di Tawqi |
| Ditolak penanda tangan | Nomor dibatalkan, SK kembali menjadi draf dengan alasan penolakan, perubahan yang dibawa kembali menjadi draf |
| Masa jabatan penanda tangan berakhir | Naskah disusun ulang untuk pemegang jabatan yang baru dengan nomor yang sama, lalu dikirim lagi |

![Halaman keputusan](screenshots/keputusan/detail.png)

SK yang sudah ditetapkan tidak dapat diubah. Perubahan isinya dibuat dengan SK baru yang mengubah atau mencabutnya. Pembacanya hanya dapat ditambah, dengan alasan.

## Keputusan pihak luar

Menu **Catat keputusan pihak luar** mencatat SK yang diterbitkan pihak lain, misalnya Yayasan, dengan nomor sebagaimana tercetak, pindaian PDF, dan pembacanya. SK itu mendapat nomor agenda naskah masuk. Perubahan data organisasi pada rute catat saja yang dipilih langsung diberlakukan.

![Catat keputusan pihak luar](screenshots/keputusan/eksternal.png)

## Arsip 2024–2026

Menu **Impor arsip keputusan** membaca berkas zip berisi satu YAML dan pindaian PDF setiap SK. Nomornya harus sudah ada di arsip nomor register. Bila satu pindaian tidak ada atau satu nomor tidak cocok, tidak ada yang diimpor.

Menu **Tautan arsip** mencantumkan perubahan hasil impor yang keterangan dasarnya menyebut nomor SK arsip. **Konfirmasi** menautkan perubahan itu ke SK; **Bukan ini** menyimpan penolakan agar calon itu tidak muncul lagi.

## Pemeriksaan Tawqi

Menu **Pemeriksaan Tawqi** membandingkan pemegang jabatan di aplikasi ini dengan pemegang jabatan yang sama di Tawqi: pemegang yang berbeda, jabatan tanpa pemegang di Tawqi, pemegang yang belum aktivasi, dan kode yang tidak dikenal salah satu pihak. Perbaikannya dilakukan di Tawqi.

![Pemeriksaan Tawqi](screenshots/keputusan/tawqi.png)
