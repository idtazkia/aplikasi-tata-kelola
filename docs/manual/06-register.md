# Register Naskah

Register memberi nomor naskah dinas STMIK Tazkia menurut format `{URUT}/{JENIS}-{PENERBIT}/{KLAS}/STMIK-TZK/{TAHUN}`, misalnya `001/SK-KET/AK/STMIK-TZK/2027`. Satu urutan nomor berlaku untuk setiap pasangan jenis naskah dan penerbit per tahun; klasifikasi tidak memisahkan urutan. Semua pegawai dapat mencari nomor dan dokumen terkendali. Pengalokasian, pencatatan, dan pengelolaan kode hanya untuk administrator data organisasi.

## Mencari nomor

Menu **Cari nomor** menerima potongan nomor atau perihal, dengan saringan jenis, penerbit, klasifikasi, status, dan rentang tanggal. Hasil pencarian menampilkan penandatangan beserta jabatan yang dijalankannya pada tanggal naskah. Nomor tahun 2024–2026 yang dibaca dari naskah bertanda tangan tampil di tabel **Arsip nomor 2024–2026**, apa adanya, termasuk nomor yang dipakai lebih dari satu naskah.

![Hasil pencarian](screenshots/register/cari.png)

Bagi administrator, halaman ini juga mencantumkan **Nomor menunggu berkas**: nomor yang dicadangkan lebih dari 14 hari tanpa berkas bertanda tangan. Jumlahnya tampil di samping menu **Cari nomor**.

## Mengalokasikan nomor

Nomor diberikan pada hari naskah ditandatangani. Isi jenis naskah, penerbit, klasifikasi, tanggal penandatanganan, dan perihal. Subjenis hanya diisi untuk surat dinas (undangan, keterangan, pengantar, permohonan, pemberitahuan, ralat). Untuk ralat, isi **Merujuk nomor** dengan nomor naskah yang diralat.

**Pratinjau** menampilkan nomor yang akan diberikan dan penandatangannya tanpa memakai nomor. Bila pemegang jabatan penerbit sedang tidak hadir, penandatangan yang tampil adalah Plh-nya. **Alokasikan** memberikan nomor dengan status **Dicadangkan**.

![Pratinjau nomor](screenshots/register/alokasi.png)

Pengalokasian ditolak bila:

| Keadaan | Yang dilakukan |
|---|---|
| Tanggal lebih awal dari nomor terakhir register yang sama | Gunakan nomor sisipan dari halaman nomor sebelumnya |
| Tanggal belum tiba | Alokasikan pada hari penandatanganan |
| Penerbit tidak berwenang atas jenis naskah itu, misalnya SK oleh Wakil Ketua | Pilih penerbit yang berwenang |
| Tidak ada yang menjalankan jabatan penerbit pada tanggal itu | Catat pengangkatan atau Plh di modul struktur lebih dahulu |
| Register dikelola SILINCAH | Catat nomornya dari menu **Catat nomor SILINCAH** |

## Halaman nomor

Halaman nomor menampilkan status, penandatangan, asal nomor, rujukan, dan koreksi. Selama nomor berstatus **Dicadangkan**, administrator dapat:

| Bagian | Akibat |
|---|---|
| Lampirkan berkas bertanda tangan | Berkas PDF tersimpan dan nomor berstatus **Ditetapkan**. Berkas tidak dapat diganti |
| Batalkan nomor | Nomor berstatus **Batal** dengan alasan. Nomor itu tidak diberikan lagi |
| Koreksi klasifikasi | Hanya segmen klasifikasi yang berubah; koreksi tercatat beserta alasannya |
| Nomor sisipan | Memberikan nomor berhuruf, misalnya `001A`, untuk naskah yang harus bertanggal di antara nomor ini dan nomor sesudahnya. Alasan wajib diisi |

![Halaman nomor](screenshots/register/nomor.png)

Nomor tidak dapat dihapus, dan perihal, tanggal, serta penandatangannya tidak dapat diubah.

## Nomor dari SILINCAH

Selama masa peralihan, register memo dinomori SILINCAH. Menu **Catat nomor SILINCAH** mencatat nomor yang sudah diterbitkan agar register institusi lengkap. Menu **Pemeriksaan** mencantumkan celah nomor dan tanggal yang mundur pada register yang dicatat atau diimpor.

## Naskah masuk

Menu **Naskah masuk** mencatat naskah dari pihak luar dengan nomor agenda `M-{TAHUN}-{URUT}`. Nomor naskah dari pengirim tetap dicatat apa adanya.

![Naskah masuk](screenshots/register/masuk.png)

## Dokumen terkendali

SOP, formulir, standar, pedoman, kebijakan, manual, dan instruksi kerja memiliki kode `{JENIS}-{KLAS}-{NN} rev {RR}`, misalnya `SOP-PM-01 rev 00`. Setiap dokumen dan revisinya diberlakukan dengan nomor SK yang tidak batal. Semua pegawai dapat membuka daftar ini; pencatatan dan revisi hanya untuk administrator.

![Dokumen terkendali](screenshots/register/dokumen.png)

## Kode register

Menu **Kode register** memuat jenis naskah, klasifikasi, subjenis surat, jenis dokumen terkendali, penerbit beserta jabatannya, izin penerbit, dan pengelola setiap register. Kode yang sudah dipakai tidak dihapus dan tidak diberikan ke arti lain; kode yang tidak dipakai lagi ditutup dengan tanggal akhir. Pengelola baru untuk suatu register menutup pengelola sebelumnya sehari sebelum tanggal mulai.

![Kode register](screenshots/register/kode.png)

## Impor

Menu **Impor register** membaca berkas YAML berisi daftar kode, arsip nomor 2024–2026, register format lama Desember 2026, dan nomor yang diberikan secara manual sebelum aplikasi berjalan. Seluruh isi berkas diimpor dalam satu transaksi; satu kesalahan, misalnya celah nomor, membatalkan semuanya.
