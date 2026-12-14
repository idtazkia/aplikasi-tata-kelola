# Register Naskah

Register memberi nomor naskah dinas STMIK Tazkia menurut format `{URUT}/{JENIS}-{PENERBIT}/{KLAS}/STMIK-TZK/{TAHUN}`, misalnya `001/SK-KET/AK/STMIK-TZK/2027`. Satu urutan nomor berlaku untuk setiap pasangan jenis naskah dan penerbit per tahun; klasifikasi tidak memisahkan urutan. Semua pegawai dapat mencari nomor dan dokumen terkendali. Pengalokasian, pencatatan, dan pengelolaan kode hanya untuk administrator data organisasi.

## Mencari nomor

Menu **Nomor naskah** menampilkan nomor terbaru lebih dahulu, 25 nomor per halaman. Daftarnya dapat disaring dengan potongan nomor atau perihal, jenis, penerbit, klasifikasi, status, dan rentang tanggal.

| Tab | Isi |
|---|---|
| Nomor aplikasi | Nomor yang diberikan di aplikasi ini, beserta penanda tangan dan jabatan yang dijalankannya pada tanggal naskah |
| Arsip | Nomor yang dibaca dari naskah bertanda tangan sebelum register ini digunakan. Nomornya ditulis apa adanya, termasuk nomor yang sama pada lebih dari satu naskah |
| Menunggu file | Hanya untuk administrator: nomor yang dicadangkan lebih dari 14 hari tanpa file bertanda tangan. Jumlahnya juga tampil di samping menu **Nomor naskah** |

Naskah yang diminta aplikasi lain, misalnya surat keterangan mahasiswa, dapat bersifat tertutup. Nomor, jenis, dan tanggalnya tetap tampil, tetapi perihalnya tertulis **Tertutup** dan filenya tidak dapat dibuka, kecuali oleh administrator data organisasi dan penanda tangannya.

![Hasil pencarian](screenshots/register/cari.png)

## Mengalokasikan nomor

Tombol **Alokasikan nomor** ada di halaman **Nomor naskah**. Nomor diberikan pada hari naskah ditandatangani. Isi jenis naskah, penerbit, klasifikasi, tanggal penandatanganan, dan perihal. Subjenis hanya diisi untuk surat dinas (undangan, keterangan, pengantar, permohonan, pemberitahuan, ralat). Untuk ralat, isi **Nomor yang diralat** dengan nomor naskah semula.

**Pratinjau** menampilkan nomor yang akan diberikan dan penanda tangannya tanpa menggunakan nomor. Bila pemegang jabatan penerbit sedang tidak hadir, penanda tangan yang tampil adalah Plh-nya. **Alokasikan** memberikan nomor dengan status **Dicadangkan**.

![Pratinjau nomor](screenshots/register/alokasi.png)

Pengalokasian ditolak bila:

| Keadaan | Yang dilakukan |
|---|---|
| Tanggal lebih awal dari nomor terakhir register yang sama | Gunakan nomor sisipan dari halaman nomor sebelumnya |
| Tanggal belum tiba | Alokasikan pada hari penandatanganan |
| Penerbit tidak berwenang atas jenis naskah itu, misalnya SK oleh Wakil Ketua | Pilih penerbit yang berwenang |
| Tidak ada yang menjalankan jabatan penerbit pada tanggal itu | Catat pengangkatan atau Plh di modul struktur lebih dahulu |

## Halaman nomor

Halaman nomor menampilkan status, penanda tangan, asal nomor, ralat, dan koreksi. File PDF yang sudah dilampirkan tampil di sampingnya. Tombol untuk administrator tampil sesuai status nomor; setiap tombol membuka formulirnya sendiri.

| Tombol | Akibat |
|---|---|
| Lampirkan file | File PDF yang sudah ditandatangani tersimpan dan nomor berstatus **Ditetapkan**. File tidak dapat diganti. File yang melebihi batas ukuran ditolak dengan halaman **File terlalu besar** yang menyebutkan batasnya |
| Batalkan nomor | Hanya untuk nomor berstatus **Dicadangkan**. Nomor berstatus **Batal** dengan alasan. Nomor itu tidak diberikan lagi |
| Koreksi klasifikasi | Hanya segmen klasifikasi yang berubah; koreksi tercatat beserta alasannya |
| Beri nomor sisipan | Memberikan nomor berhuruf, misalnya `001A`, untuk naskah yang harus bertanggal di antara nomor ini dan nomor berikutnya. Alasan wajib diisi |

![Halaman nomor](screenshots/register/nomor.png)

Nomor tidak dapat dihapus, dan perihal, tanggal, serta penanda tangannya tidak dapat diubah.

## Surat masuk

Menu **Surat masuk** di kelompok **Sekretariat** mencatat surat dan naskah lain dari pihak luar dengan nomor agenda `M-{TAHUN}-{URUT}`. Nomor dari pengirim tetap dicatat apa adanya. Tombol **Catat surat masuk** membuka formulir pencatatan. Daftarnya dapat disaring menurut pengirim, nomor, perihal, dan tahun diterima.

Surat dan memo dari dalam institusi tidak dicatat di sini. Penerimanya membaca surat itu di menu [Surat untuk saya](18-surat.md).

![Surat masuk](screenshots/register/masuk.png)

## Dokumen terkendali

SOP, formulir, standar, pedoman, kebijakan, manual, dan instruksi kerja memiliki kode `{JENIS}-{KLAS}-{NN} rev {RR}`, misalnya `SOP-PM-01 rev 00`. Setiap dokumen dan revisinya diberlakukan dengan SK yang nomornya tercatat di register dan tidak batal; SK itu dipilih dari daftar. Semua pegawai dapat membuka daftar ini; **Catat dokumen baru** dan **Catat revisi** hanya untuk administrator.

![Dokumen terkendali](screenshots/register/dokumen.png)

## Kode register

Menu **Kode register** memuat jenis naskah, klasifikasi, subjenis surat, jenis dokumen terkendali, penerbit beserta jabatannya, dan izin penerbit, masing-masing di tabnya sendiri. Kode yang sudah digunakan tidak dihapus dan tidak diberi arti lain. Kode yang tidak digunakan lagi diakhiri dengan **Akhiri** dan hari terakhir berlakunya.

![Kode register](screenshots/register/kode.png)

## Impor

Menu **Impor register** membaca file YAML berisi daftar kode, arsip nomor 2024–2026, register format lama Desember 2026, dan nomor yang diberikan secara manual sebelum aplikasi digunakan. Setiap register yang diimpor harus berurutan tanpa celah dan tanpa tanggal mundur. Seluruh isi file diimpor dalam satu transaksi; satu kesalahan, misalnya celah nomor, membatalkan semuanya.
