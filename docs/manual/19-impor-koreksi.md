# Impor Sejarah dan Koreksi

Bab ini untuk administrator data organisasi.

## Impor sejarah

Menu **Impor sejarah** memuat sejarah organisasi dari satu file YAML ke aplikasi yang masih kosong. Jenis unit dimuat lebih dahulu, lalu perubahan organisasi menurut urutan tanggal. Setiap perubahan langsung berlaku tanpa rute persetujuan karena persetujuannya terjadi sebelum aplikasi digunakan.

![Impor sejarah](screenshots/impor-koreksi/impor.png)

Setiap perubahan di dalam file memuat judul, tanggal dan ketepatannya (hari, bulan, atau tahun), dasar, rute, dan butir-butirnya. Contoh file yang lengkap ada di `src/test/resources/organisasi/sejarah-contoh.yaml` pada kode sumber aplikasi.

Impor berhenti pada perubahan pertama yang ditolak. Pesan penolakan menyebutkan urutan, judul, dan alasannya. Perubahan sebelum itu tetap tersimpan, sehingga file yang sudah diperbaiki tidak dapat diimpor dari awal ke basis data yang sama. Coba file di instalasi uji lebih dahulu.

## Koreksi atau perubahan organisasi

| Keadaan | Cara mencatat |
|---|---|
| Data salah sejak awal, misalnya nama salah ketik | Koreksi. Nilai lama diganti pada semua tanggal |
| Data dahulu benar, lalu berubah, misalnya nama unit diganti oleh SK | [Perubahan organisasi](04-perubahan.md) dengan tanggal berlakunya. Nilai lama tetap berlaku untuk tanggal sebelumnya |
| Pegawai mendapat gelar baru | Perubahan organisasi |

Setiap koreksi wajib disertai alasan. Nilai lama, nilai baru, dan alasannya tercatat di jejak audit.

## Mengoreksi nama unit

1. Buka unit dari **Struktur organisasi** pada tanggal ketika nama yang salah itu berlaku.
2. Pilih **Koreksi nama**.
3. Isi **Nama yang benar** dan **Alasan**, lalu pilih **Koreksi nama** dan setujui pertanyaan konfirmasinya.

![Koreksi nama unit](screenshots/impor-koreksi/koreksi-unit.png)

Jika unit pernah berganti nama, koreksi hanya mengubah nama yang berlaku pada tanggal yang dibuka.

## Mengoreksi data pegawai

1. Buka pegawai dari menu **Orang**.
2. Pilih **Koreksi data**.
3. Pilih data yang dikoreksi: nama, NIP, NIDN, email, atau ponsel.
4. Isi **Nilai yang benar** dan **Alasan**, lalu pilih **Koreksi data**.

![Koreksi data pegawai](screenshots/impor-koreksi/koreksi-orang.png)

Email harus sama dengan email akun Google yang digunakan pegawai untuk masuk. Pegawai yang ditolak karena emailnya tidak cocok dapat masuk setelah email tersebut dikoreksi, lihat [pesan penolakan](01-masuk.md).

## Menghapus pegawai yang salah input

**Hapus orang** pada halaman pegawai hanya tampil jika pegawai itu belum pernah memegang jabatan, misalnya karena tercatat dua kali. Pegawai yang pernah memegang jabatan tidak dihapus; jabatannya diakhiri melalui perubahan organisasi. Penghapusan tercatat di jejak audit.
