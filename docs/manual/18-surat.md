# Surat dan Memo

Surat, memo, nota dinas, dan surat edaran disusun di aplikasi ini, diberi nomor otomatis, lalu ditandatangani pejabat di Tawqi. Surat tugas, undangan, berita acara, dan notulen sebuah kegiatan disusun dari halaman kegiatannya (lihat [Kegiatan](08-kegiatan.md)).

## Memilih jenis

| Jenis | Penerima | Penanda tangan |
|---|---|---|
| Surat | Pihak luar, pegawai, atau keduanya; surat keterangan tidak memiliki tujuan | Pejabat unit penyusun atau unit di atasnya |
| Memo | Pegawai | Pejabat unit penyusun atau unit di atasnya |
| Nota dinas | Pegawai | Pejabat unit penyusun atau unit di atasnya |
| Surat edaran | Pegawai | Hanya pejabat yang berwenang menerbitkan edaran |

Naskah disusun oleh perekam dan pejabat unit. Administrator data organisasi dapat menyusun naskah untuk semua unit.

## Menyusun naskah

1. Buka menu **Surat dan memo**, lalu klik **Susun surat atau memo**. Pilih unit penyusun dan jenisnya.
2. Pilih penanda tangan dan klasifikasi, lalu isi perihal dan tempat penerbitan.
3. Pilih pegawai yang dituju dan yang menerima tembusan. Untuk surat ke luar institusi, tulis nama, lembaga, dan alamatnya.
4. Susun isinya per bagian, lalu klik **Simpan draf**.

![Menyusun memo](screenshots/surat/formulir.png)

Isi naskah terdiri atas beberapa bagian yang dapat ditambah, dihapus, dan dipindahkan.

| Bagian | Cara menulis |
|---|---|
| Paragraf | Teks biasa |
| Daftar | Satu butir per baris, dengan nomor, huruf, atau tanpa nomor |
| Rincian | Satu baris per rincian dengan bentuk `label: nilai`, misalnya `Hari: Senin` |
| Tabel | Baris pertama berisi judul kolom. Sel dipisahkan tanda `\|`, atau ditempel langsung dari lembar kerja |

Pilih **Tertutup** bila perihalnya tidak boleh terbaca semua pegawai. Di register, perihal naskah tertutup hanya terbaca oleh penanda tangan dan administrator data organisasi. Penerima membacanya di halaman surat.

Setelah draf tersimpan, lampiran PDF dapat ditambahkan. Lampiran digabungkan di belakang naskah dan ikut ditandatangani. Periksa hasilnya dengan **Pratinjau PDF**.

Untuk naskah yang mirip dengan naskah terdahulu, buka naskah lama dan pilih **Susun naskah baru dari naskah ini**. Lampirannya tidak ikut disalin.

## Memeriksa penerima

Halaman draf memuat daftar **Penerima hari ini**. Daftar itu dihitung ulang saat naskah ditandatangani.

| Tujuan | Yang menerima |
|---|---|
| Seluruh pegawai | Semua pegawai, termasuk yang tercatat setelah naskah ditandatangani |
| Jabatan | Orang yang menjalankan jabatan itu saat naskah ditandatangani, termasuk Plt. dan Plh. |
| Unit | Pejabat dan perekam unit itu beserta unit di bawahnya |
| Orang | Orang itu |

Aplikasi tidak mencatat pegawai yang bekerja di sebuah unit tanpa jabatan dan tanpa tugas sebagai perekam. Tambahkan namanya satu per satu bila perlu menerima naskah. Naskah tidak dapat diajukan bila salah satu tujuannya tidak memiliki penerima.

![Draf dengan daftar penerimanya](screenshots/surat/draf.png)

## Mengajukan untuk ditandatangani

Klik **Ajukan untuk ditandatangani**. Nomor langsung diberikan dan naskah dikirim ke penanda tangan di Tawqi.

| Status | Arti | Yang dapat dilakukan |
|---|---|---|
| Draf | Belum diajukan, atau dikembalikan beserta alasannya | Mengubah, mengajukan, menghapus |
| Menunggu penanda tangan | Penanda tangan belum siap, misalnya belum aktif di Tawqi; naskah belum bernomor | Menunggu, karena pengiriman dicoba lagi otomatis; atau menarik naskah |
| Menunggu tanda tangan | Sudah bernomor dan berada di Tawqi | Menunggu tanda tangan atau penolakan |
| Ditandatangani | Sudah diterima semua penerima | Mencabut dengan alasan |
| Dicabut | Tidak berlaku lagi | Menyusun naskah baru |

Bila penanda tangan menolak, nomornya dibatalkan. Naskah kembali menjadi draf, dan alasan penolakannya tampil di halaman naskah serta di Beranda orang yang mengajukannya. Pengajuan berikutnya mendapat nomor baru.

## Membaca surat masuk

Penerima mendapat pemberitahuan saat naskah ditandatangani. Semua naskah untuk seorang pegawai ada di menu **Surat masuk**.

![Surat masuk](screenshots/surat/masuk.png)

Berkas naskah hanya dapat dibuka oleh penerima, penanda tangan, penyusun di unitnya dan unit di atasnya, serta administrator data organisasi. Pegawai lain hanya melihat nomor, jenis, dan perihalnya di register. Orang yang menerima naskah karena jabatannya tetap dapat membukanya setelah tidak lagi menjabat. Penggantinya tidak otomatis mendapat akses.

## Mencabut naskah

Naskah yang sudah ditandatangani tidak dapat diubah. Bila isinya keliru, tulis **Alasan pencabutan** lalu klik **Cabut naskah**. Naskah dicabut di Tawqi, penerimanya diberi tahu, dan nomornya bertanda dicabut di register. Nomor itu tidak digunakan lagi. Kegiatan yang mencantumkan nomor tersebut sebagai bukti harus mencari bukti pengganti.

![Memo yang sudah ditandatangani](screenshots/surat/ditandatangani.png)
