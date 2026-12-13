# Keputusan

Modul ini menyusun SK sebagai data: kepala, menimbang, mengingat, memperhatikan, diktum, tembusan, lampiran, dan relasinya dengan SK lain. Nomor diberikan register pada saat SK ditetapkan, naskah PDF disusun aplikasi, lalu dikirim ke Tawqi untuk ditandatangani pejabat penerbit. SK yang ditandatangani menjadi dasar perubahan data organisasi yang dibawanya. Draf disusun unit atau administrator data organisasi, lalu ditelaah pejabat yang dipilih penyusunnya. Penetapan dan pencatatan hanya untuk administrator; pegawai lain hanya membaca SK yang boleh dibacanya.

## Daftar keputusan

Menu **Keputusan** menampilkan SK yang boleh dibaca pengguna, yang terbaru lebih dahulu. SK yang belum berlaku, berakhir, dicabut, atau diubah sebagian diberi tanda. Centang **Hanya yang berlaku** untuk menyembunyikan SK yang tidak berlaku hari ini.

| Tab | Isi |
|---|---|
| Institusi | SK yang diterbitkan STMIK Tazkia |
| Pihak luar | SK yang diterbitkan pihak lain, misalnya Yayasan |
| Sedang diproses | Draf, SK yang ditelaah, dan SK yang menunggu tanda tangan. Penyusun dan penelaah hanya melihat yang mereka kerjakan |
| Perlu tindakan | Hanya untuk administrator: antara lain SK yang segera berakhir dan fakta organisasi yang SK dasarnya tidak berlaku lagi |

![Daftar keputusan](screenshots/keputusan/daftar.png)

## Menyusun draf

Tombol **Susun keputusan** pada daftar keputusan tampil bagi administrator dan bagi pegawai yang menyusun SK untuk unitnya, yaitu pejabat unit itu atau unit di atasnya, dan pegawai yang diberi peran perekam unit. Pilih unit penyusun; hanya administrator yang dapat membuat draf tanpa unit. Draf dibuat dari penerbit, klasifikasi, tentang, tempat, dan tanggal mulai berlaku. Untuk SK yang berlaku sejak ditetapkan, centang **Berlaku sejak tanggal ditetapkan** dan kosongkan tanggalnya; aplikasi mengisinya dengan tanggal yang tercetak pada SK. Halaman draf terbagi menjadi empat tab. Setiap bagian diubah di halamannya sendiri, misalnya dengan **Ubah menimbang** atau **Tambah lampiran**:

| Tab | Bagian |
|---|---|
| Isi | Kepala, menimbang, mengingat, memperhatikan, diktum, tembusan, dan pratinjau naskahnya |
| Lampiran dan hubungan | Lampiran, SK yang diubah atau dicabut, dokumen terkendali, dan perubahan data organisasi |
| Pembaca | Siapa yang dapat membaca SK |
| Penelaah | Jabatan yang menelaah draf |


| Bagian | Isi |
|---|---|
| Menimbang, mengingat, memperhatikan, tembusan | Satu butir per baris. SK lain di aplikasi ini ditambahkan sebagai dasar hukum dengan **Kutip keputusan**; dasar hukum yang tidak berlaku lagi ditandai |
| Diktum | Satu diktum per baris. Label KESATU, KEDUA, dan seterusnya mengikuti urutan baris |
| Lampiran | File PDF dengan judul. Word dan Excel disimpan dahulu sebagai PDF |
| Perubahan data organisasi | Hanya diisi administrator. Draf perubahan pada rute persetujuan. Tanggal berlakunya harus sama dengan tanggal berlaku SK |
| Mengubah atau mencabut | SK yang sudah ditetapkan, seluruhnya atau satu diktum |
| Dokumen terkendali yang diberlakukan | Dokumen baru atau revisi dokumen yang ada; kodenya diberikan saat SK ditetapkan |
| Pembaca | Semua pegawai, jabatan, unit, atau orang. Penanda tangan, orang yang disebut dalam perubahan, dan administrator selalu dapat membaca |

Lampiran digabungkan di belakang SK menjadi satu file PDF, sehingga tanda tangan mencakup keduanya. Di tepi atas setiap halaman lampiran tercetak nomor dan tanggal SK. File yang dikunci kata sandi, rusak, memuat kolom isian, atau sudah bertanda tangan digital ditolak. Cetak file seperti itu ke PDF, lalu unggah hasilnya.

**Pratinjau PDF** menyusun naskah bertanda DRAF tanpa nomor, lengkap dengan lampirannya.

![Draf keputusan](screenshots/keputusan/draf.png)

## Menelaah

Pada tab **Penelaah**, penyusun memilih jabatan penelaah dan perannya dengan **Tambah penelaah**, lalu memilih **Kirim untuk ditelaah**:

| Peran | Kegunaan |
|---|---|
| Telaah | Pejabat memeriksa isi keputusan. Semua penelaah membaca bersamaan |
| Pertimbangan | Hasil rapat, misalnya rapat Senat, dicatat pejabatnya dengan rujukan notulen. Dibuka setelah semua telaah disetujui |

Selama ditelaah, isi keputusan tidak dapat diubah dan hanya dapat dibaca penyusun, penelaah, dan administrator. Penelaah mendapat pemberitahuan dan melihat tugasnya di beranda. Pengirim tidak dapat menelaah keputusannya sendiri.

![Telaah keputusan](screenshots/keputusan/telaah.png)

Naskahnya tampil di samping isi keputusan, dan tombol keputusan ada di bawah isinya.

| Tombol | Akibat |
|---|---|
| Setujui | Bila semua penelaah sudah menyetujui, keputusan berstatus **Selesai ditelaah** dan administrator dapat menetapkannya |
| Kembalikan | Keputusan kembali menjadi draf beserta catatannya. Catatan wajib diisi |
| Buka kembali | Untuk penyusun dan administrator, dengan alasan |

Setiap kali dikirim lagi, telaah dimulai dari awal dan semua penelaah memutuskan ulang. Hasil putaran sebelumnya tetap tampil di tab **Telaah dan penandatanganan**.

Administrator dapat menetapkan draf tanpa unit penyusun tanpa telaah dengan **Tetapkan tanpa telaah** dan alasannya. Draf yang disusun unit selalu ditelaah.

## Menetapkan dan menandatangani

**Tetapkan dan kirim ke Tawqi** memeriksa keputusan, mencadangkan nomor, menyusun naskah, lalu mengirimnya ke Tawqi. Penetapan ditolak bila:

| Keadaan | Yang dilakukan |
|---|---|
| Diktum atau pembaca belum diisi | Lengkapi draf |
| Telaah belum selesai | Tunggu semua penelaah |
| Perubahan yang dibawa belum disetujui semua langkah sebelum langkah penanda tangan | Tunggu persetujuan pada rute |
| Jabatan penerbit belum memiliki kode Tawqi, misalnya Ketua Senat | SK penerbit itu belum dapat ditetapkan melalui aplikasi sampai jabatannya disiapkan di Tawqi dan kodenya dicatat di sini |
| Jabatan penerbit sedang dijalankan Plh | Plh tidak menandatangani SK; tunggu pemegang jabatan hadir, atau angkat Plt |
| Ukuran naskah beserta lampirannya melebihi batas Tawqi, 20 MB | Perkecil file lampiran, misalnya pindai dengan resolusi lebih rendah |
| Pemegang jabatan di Tawqi berbeda, kosong, atau belum aktivasi | Lihat **Pemeriksaan Tawqi** dan minta administrator Tawqi memperbaikinya |

Setelah dikirim, SK berstatus **Menunggu tanda tangan**. Bila Tawqi tidak dapat dihubungi, nomor tetap dicadangkan dan halaman SK menampilkan **Kirim ulang** dan **Tarik dan batalkan nomor**.

Hasil dari Tawqi:

| Hasil | Akibat |
|---|---|
| Ditandatangani | SK berstatus **Ditetapkan**, PDF bertanda tangan tersimpan, nomor ditetapkan, perubahan yang dibawa diberlakukan, SK yang dicabut seluruhnya juga dicabut di Tawqi |
| Ditolak penanda tangan | Nomor dibatalkan, SK kembali menjadi draf dengan alasan penolakan dan harus ditelaah lagi, perubahan yang dibawa kembali menjadi draf |
| Masa jabatan penanda tangan berakhir | Naskah disusun ulang untuk pemegang jabatan yang baru dengan nomor yang sama, lalu dikirim lagi |

![Halaman keputusan](screenshots/keputusan/detail.png)

SK yang sudah ditetapkan tidak dapat diubah. Perubahan isinya dibuat dengan SK baru yang mengubah atau mencabutnya. Pembacanya hanya dapat ditambah, dengan alasan, di tab **Pembaca**.

## Keputusan pihak luar

Menu **Catat keputusan pihak luar** mencatat SK yang diterbitkan pihak lain, misalnya Yayasan, dengan nomor sebagaimana tercetak, pindaian PDF, dan pembacanya. SK itu mendapat nomor agenda naskah masuk. Perubahan data organisasi pada rute catat saja yang dipilih langsung diberlakukan.

![Catat keputusan pihak luar](screenshots/keputusan/eksternal.png)

## Arsip 2024–2026

Menu **Impor arsip keputusan** membaca file zip berisi satu YAML dan pindaian PDF setiap SK. Nomornya harus sudah ada di arsip nomor register. Bila satu pindaian tidak ada atau satu nomor tidak cocok, tidak ada yang diimpor.

Menu **Tautan arsip** mencantumkan perubahan hasil impor yang keterangan dasarnya menyebut nomor SK arsip. **Konfirmasi** menautkan perubahan itu ke SK; **Bukan ini** menyimpan penolakan agar calon itu tidak muncul lagi.

## Pemeriksaan Tawqi

Tab **Selisih** pada menu **Pemeriksaan Tawqi** membandingkan pemegang jabatan di aplikasi ini, termasuk Plh, dengan catatan Tawqi: pemegang yang berbeda, jabatan tanpa pemegang di Tawqi, pemegang yang belum aktivasi, dan kode yang tidak dikenal salah satu pihak.

Pemegang jabatan dikirim dari aplikasi ini ke Tawqi secara berkala atau dengan **Kirim ke Tawqi**. Sebelum seorang pemegang jabatan dapat dikirim, administrator melengkapi dua hal. Tab **Pemegang jabatan** menyebutkan data yang kurang beserta tautan untuk melengkapinya:

1. Dokumen pengangkatan dalam bentuk PDF. Bila perubahan jabatannya memiliki SK di aplikasi ini, SK itu yang digunakan. Bila tidak, misalnya Plh yang ditunjuk dengan surat tugas, pilih **Catat surat pengangkatan** lalu isi nomor, tanggal, dan filenya.
2. Konfirmasi email. Tawqi mensyaratkan email pejabat tercetak pada dokumen pengangkatannya. Pilih **Konfirmasi email**, periksa email itu pada dokumen yang tampil di sampingnya, lalu nyatakan bahwa email tersebut sesuai.

| Keadaan | Arti |
|---|---|
| Belum lengkap | Data yang kurang disebutkan: dokumen, konfirmasi email, NIP, atau hari terakhir masa jabatan. Masa jabatan satu hari tidak diterima Tawqi |
| Siap dikirim | Dikirim pada pengiriman berikutnya |
| Menunggu pendahulu | Pemegang sebelumnya masih tercatat di Tawqi; pengganti dikirim pada hari pendahulunya berakhir |
| Terkirim | Tercatat di Tawqi. Pejabat melakukan aktivasi di Tawqi sebelum dapat menandatangani |
| Akan diakhiri, akan dikoreksi | Masa jabatan berakhir lebih awal, atau NIP/NIDN dikoreksi; dikirim pada pengiriman berikutnya |
| Ditolak Tawqi | Alasan Tawqi ditampilkan. Perbaiki datanya, atau pilih **Kirim ulang** setelah penyebabnya diselesaikan di Tawqi |

Tab **Perubahan darurat** memuat perubahan yang dibuat administrator Tawqi di luar aplikasi ini. Aplikasi ini tidak membatalkannya. Bila seorang pemegang jabatan diakhiri di Tawqi padahal masih menjabat, pilih **Kirim ulang** untuk mengangkatnya kembali.

Jabatan yang belum memiliki kode Tawqi diberi kode melalui butir perubahan **Tetapkan kode Tawqi jabatan**. Kode yang sudah digunakan di Tawqi tidak dapat diganti.

![Pemeriksaan Tawqi](screenshots/keputusan/tawqi.png)
