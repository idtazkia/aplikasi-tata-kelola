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
| Lampiran | Berkas PDF dengan judul. Word dan Excel disimpan dahulu sebagai PDF |
| Perubahan data organisasi yang dibawa | Draf perubahan pada rute persetujuan. Tanggal berlakunya harus sama dengan tanggal berlaku SK |
| Mengubah atau mencabut | SK yang sudah ditetapkan, seluruhnya atau satu diktum |
| Dokumen terkendali yang diberlakukan | Dokumen baru atau revisi dokumen yang ada; kodenya diberikan saat SK ditetapkan |
| Pembaca | Semua pegawai, jabatan, unit, atau orang. Penanda tangan, orang yang disebut dalam perubahan, dan administrator selalu dapat membaca |

Lampiran digabungkan di belakang SK menjadi satu berkas PDF, sehingga tanda tangan mencakup keduanya. Di tepi atas setiap halaman lampiran tercetak nomor dan tanggal SK. Berkas yang dikunci kata sandi, rusak, memuat kolom isian, atau sudah bertanda tangan digital ditolak. Cetak berkas seperti itu ke PDF, lalu unggah hasilnya.

**Pratinjau PDF** menyusun naskah bertanda DRAF tanpa nomor, lengkap dengan lampirannya.

![Draf keputusan](screenshots/keputusan/draf.png)

## Menetapkan dan menandatangani

**Tetapkan dan kirim ke Tawqi** memeriksa draf, mencadangkan nomor, menyusun naskah, lalu mengirimnya ke Tawqi. Penetapan ditolak bila:

| Keadaan | Yang dilakukan |
|---|---|
| Diktum atau pembaca belum diisi | Lengkapi draf |
| Perubahan yang dibawa belum disetujui semua langkah sebelum langkah penanda tangan | Tunggu persetujuan pada rute |
| Jabatan penerbit belum memiliki kode Tawqi, misalnya Ketua Senat | SK penerbit itu belum dapat ditetapkan melalui aplikasi sampai jabatannya disiapkan di Tawqi dan kodenya dicatat di sini |
| Jabatan penerbit sedang dijalankan Plh | Plh tidak menandatangani SK; tunggu pemegang jabatan hadir, atau angkat Plt |
| Ukuran naskah beserta lampirannya melebihi batas Tawqi, 20 MB | Perkecil berkas lampiran, misalnya pindai dengan resolusi lebih rendah |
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

Tabel **Selisih** pada menu **Pemeriksaan Tawqi** membandingkan pemegang jabatan di aplikasi ini, termasuk Plh, dengan catatan Tawqi: pemegang yang berbeda, jabatan tanpa pemegang di Tawqi, pemegang yang belum aktivasi, dan kode yang tidak dikenal salah satu pihak.

Pemegang jabatan dikirim dari aplikasi ini ke Tawqi secara berkala atau dengan **Kirim ke Tawqi sekarang**. Sebelum seorang pemegang jabatan dapat dikirim, administrator melengkapi dua hal pada tabel **Pemegang jabatan penanda tangan**:

1. Dokumen pengangkatan dalam bentuk PDF. Bila perubahan jabatannya memiliki SK di aplikasi ini, SK itu yang dipakai. Bila tidak, misalnya Plh yang ditunjuk dengan surat tugas, pilih **Catat surat pengangkatan** lalu isi nomor, tanggal, dan berkasnya.
2. Konfirmasi surel. Tawqi mensyaratkan surel pejabat tercetak pada dokumen pengangkatannya. Buka dokumennya, periksa, lalu pilih **Konfirmasi surel**.

| Keadaan | Arti |
|---|---|
| Belum lengkap | Data yang kurang disebutkan: dokumen, konfirmasi surel, NIP, atau hari terakhir masa jabatan. Masa jabatan satu hari tidak diterima Tawqi |
| Siap dikirim | Dikirim pada pengiriman berikutnya |
| Menunggu pendahulu | Pemegang sebelumnya masih tercatat di Tawqi; pengganti dikirim pada hari pendahulunya berakhir |
| Terkirim | Tercatat di Tawqi. Pejabat melakukan aktivasi di Tawqi sebelum dapat menandatangani |
| Akan diakhiri, akan dikoreksi | Masa jabatan berakhir lebih awal, atau NIP/NIDN dikoreksi; dikirim pada pengiriman berikutnya |
| Ditolak Tawqi | Alasan Tawqi ditampilkan. Perbaiki datanya, atau pilih **Kirim ulang** setelah penyebabnya diselesaikan di Tawqi |

Tabel **Perubahan darurat di Tawqi** memuat perubahan yang dibuat administrator Tawqi di luar aplikasi ini. Aplikasi ini tidak membatalkannya. Bila seorang pemegang jabatan diakhiri di Tawqi padahal masih menjabat, pilih **Kirim ulang** untuk mengangkatnya kembali.

Jabatan yang belum memiliki kode Tawqi diberi kode melalui butir perubahan **Tetapkan kode Tawqi jabatan**. Kode yang sudah dipakai di Tawqi tidak dapat diganti.

![Pemeriksaan Tawqi](screenshots/keputusan/tawqi.png)
