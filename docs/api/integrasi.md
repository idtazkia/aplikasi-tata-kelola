# API for other applications

How a campus application (an academic system, HRIS, admissions) has documents issued by this application and reads organization data. Field-level description: `GET /api/v1/integrasi/openapi.json` (source `src/main/resources/api/integrasi-openapi.json`). The API for AI agents acting as a person is a different one: `docs/api/kegiatan.md`.

To try it on your own machine with invented data: `docs/api/uji-lokal.md`.

## Access

The system administrator registers the application and hands over two secrets, each shown once:

| Secret | Used for |
|---|---|
| Key, `ak_…` | Every request: `Authorization: Bearer ak_…`. It has an end date; two can be valid at once, so it is replaced without interruption |
| Callback secret, `cb_…` | Checking that a callback came from here |

Base path `/api/v1/integrasi`. Within `v1`, fields and endpoints are only added: ignore response fields you do not know.

Dates are `YYYY-MM-DD`; moments are ISO 8601 with an offset. In a query string write moments with `Z`, or encode `+` as `%2B`. Errors are `{"aturan", "pesan"}`:

| Status | Meaning |
|---|---|
| 400 | The body or a parameter does not parse; `pesan` names the field. An unknown field is an error |
| 401 | Key missing, unknown, revoked or expired |
| 404 | No such request, or it belongs to another application |
| 422 | Refused by the rule in `aturan`. Repeating the same request gives the same answer |
| 5xx, or no answer | Unknown outcome: send the same request again, with the same `referensi` |

## Requesting a document

```http
POST /api/v1/integrasi/naskah
```

```json
{
  "referensi": "SKT-2027-0001",
  "jenis": "S",
  "subjenis": "keterangan",
  "penerbit": "WK1",
  "klas": "AK",
  "judul": "Surat Keterangan Aktif Kuliah",
  "perihal": "Keterangan aktif kuliah Putri Contoh",
  "tempat": "Kota Contoh",
  "blok": [
    {"tipe": "paragraf", "teks": "Yang bertanda tangan di bawah ini menerangkan bahwa:"},
    {"tipe": "rincian", "baris": [{"label": "Nama", "nilai": "Putri Contoh"}]},
    {"tipe": "paragraf", "teks": "adalah mahasiswa aktif."}
  ],
  "tembusan": [],
  "lampiran": [],
  "dimintaOleh": "petugas@contoh.invalid",
  "tertutup": true
}
```

The answer is `201` with the request's `id` and status `diterima`. Number, date, signer and signature come later; store the `id`. Do not send a letterhead, number, date, or signer's name.

| Field | Rule |
|---|---|
| `referensi` | Your own identifier of this document, at most 100 characters. The same reference with the same content answers `200` with the first request; with other content it is refused (`referensi_isi_beda`) |
| `jenis`, `penerbit`, `klas`, `subjenis` | Codes from `GET /kode`. `izin` in that answer lists the combinations your application may send. `subjenis` only for `S`, where it is required |
| `judul` | The title over a statement: required for `ST` and for `S` with `subjenis` `keterangan`, refused for the rest |
| `kepada` | The addressees: required for `MEMO` and for every other `S`, refused for the rest |
| `blok` | The text, at least one block; absent for `SK` |
| `tembusan`, `lampiran` | Required; an empty list when there are none. An attachment has `judul` and `blok` |
| `dimintaOleh` | Email of the person who asked; kept in the audit trail |
| `tertutup` | `true` when the subject names a student or is otherwise not for every employee |
| `perihal` | What the document is about, at most 400 characters |
| `subjek` | Optional, not for `SK`: the person the document is about, `{"nama", "pengenal", "labelPengenal"}`, such as a student's name, number and `NIM`. `pengenal` and `labelPengenal` come together or not at all. Anyone who scans the code on the document sees it, also when the document is `tertutup`. Without it the document's number is shown |
| `menggantikan` | Optional: `id` of your earlier request this one replaces, which was rejected, withdrawn or revoked |

There is no field for a template or layout: this application chooses it from `jenis` and `subjenis`, and answers with its choice in `bentuk`. A field the layout does not use is refused, so a mistake does not go unnoticed.

### Blocks

| `tipe` | Fields | Prints |
|---|---|---|
| `paragraf` | `teks` | A paragraph; `\n` starts a new line |
| `rincian` | `baris: [{label, nilai}]` | Particulars, aligned at the colon |
| `daftar` | `penomoran`: `angka`, `huruf`, `tanpa`; `butir: []` | Points |
| `berlabel` | `label`, `penomoran`, `butir` | A label with points beside it, as in the basis of an assignment |
| `tengah` | `teks`, `tebal` | A centred line |
| `tabel` | `kolom: [{judul, lebar, rata}]`, `baris: [[]]` | A bordered table. `lebar` is a share from 1 to 100; `rata` is `kiri`, `tengah` or `kanan`; every row has as many cells as there are columns. A cell may be empty (`""`), not `null` |

Text is printed as written; there is no markup.

### Preview

`POST /naskah/pratinjau` takes the same body as a request and answers the PDF (`application/pdf`), marked DRAF, with "…" for number, signer's name and NIP. The same errors apply. Nothing is stored and `referensi` is not used up. It works when nobody holds the issuing position and when Tawqi is down.

### Decrees

`jenis: "SK"`, `perihal` is what the decree is about, and instead of `blok`:

```json
"keputusan": {
  "menimbang": ["bahwa …"],
  "mengingat": ["Statuta …"],
  "memperhatikan": [],
  "diktum": ["Menetapkan …"],
  "tanggalBerlaku": "2027-08-01"
}
```

A decree that takes effect on the date it is set has `"berlakuSejakDitetapkan": true` instead of `tanggalBerlaku`; exactly one of the two. That date is the one printed on the decree ("pada tanggal …"), the day it is sent for signature here, not the day of the signature. It comes back as `tanggal`.

Every attachment page gets a line with the decree's number and date.

A decree arrives as a draft. The administrator here completes and submits it, or refuses it with a reason. `tertutup` must be `false`: a decree's readers are set on the decree.

## Status

| `status` | Meaning |
|---|---|
| `diterima` | Not issued yet. `tertundaKarena` says what it waits for, such as a position nobody holds; nothing to do on your side |
| `diperiksa` | A decree being checked or signed here |
| `menunggu_tanda_tangan` | Numbered and sent to the signer. When the signer's term ends first, `tertundaKarena` says what the document waits for until it goes to the next holder with the same number; until then `penandatangan` is still the former holder. Nothing to do on your side |
| `ditandatangani` | Signed; fetch the PDF from `/naskah/{id}/berkas` |
| `ditolak` | Rejected, `alasan` says why. Send a corrected document as a new request with `menggantikan` |
| `ditarik` | Withdrawn |
| `dicabut` | Signed and later revoked |

`verifikasi` holds Tawqi's document code (`kode`) and public address (`url`) from the signature on, and stays after revocation; before that it is `null`.

`POST /naskah/{id}/tarik` withdraws a document the signer has not received; after that it is refused (`naskah_menunggu_tidak_ditarik`). `POST /naskah/{id}/cabut` revokes a signed document; a decree is revoked by another decree. Both take `{"alasan": "…"}`.

## Callbacks

Each outcome is posted to the registered address:

```json
{"id": "…", "peristiwa": "naskah.ditandatangani", "waktu": "…", "naskah": { … as GET /naskah/{id} … }}
```

Events: `naskah.ditandatangani`, `naskah.ditolak`, `naskah.dicabut`, and, for applications that may read organization data, `organisasi.berubah` with `berlaku` (date from which it holds) and `jenis` (kinds of change). Withdrawing is your own action and sends no event. Applications that may read interview material also receive `bahan-wawancara.terbit`, `.diganti` and `.ditarik`, described below.

On receipt:

1. Take the raw body, before parsing. Compute HMAC-SHA256 with the callback secret over `X-TataKelola-Timestamp`, a full stop, and the raw body. Compare its hex form with `X-TataKelola-Signature` after `sha256=`, in constant time. Refuse when it differs, or when the timestamp is more than five minutes away.
2. Skip an event whose `id` (also `X-TataKelola-Delivery`) was handled before.
3. Answer 2xx at once, and do slow work afterwards. Anything else, a redirect included, counts as a failure and is sent again at growing intervals.

Events may arrive out of order. Use the status in `naskah`, and when in doubt read `GET /naskah/{id}`.

### Catching up

After an outage, read what changed:

```http
GET /api/v1/integrasi/naskah?sejak=2027-01-11T00:00:00Z&batas=100
```

Follow `berikut` as `kursor`, with the same `sejak`, until it is null. Start `sejak` a few minutes before the last moment you have read: a change being written during your last call may carry an earlier time.

## Organization data

With permission to read it: `GET /unit`, `GET /jabatan` and `GET /prodi`, each with a required `tanggal`. `jabatan` lists who exercises each position on that date (`definitif`, `plt`, `plh`) with name, title and institutional email. Keep the `id` of a unit or position, not its code: codes and names change.

## Interview material

With permission to read it, an application gets the material quality assurance publishes for lecturers and students before an audit or accreditation visit. Material for staff is not offered and answers 404.

```http
GET /api/v1/integrasi/bahan-wawancara?tanggal=2027-01-25
GET /api/v1/integrasi/bahan-wawancara/{id}
```

The list holds everything published whose last day is on or after `tanggal`, including what starts later, without the text. **Delete whatever you hold that is not in the list.** The second address gives one material with its text:

```json
{
  "id": "…", "versi": 2, "status": "terbit", "kelompok": "mahasiswa", "prodiId": "…", "kodePddikti": "00000",
  "judul": "Bahan wawancara mahasiswa", "kegiatan": "Asesmen lapangan", "mulai": "2027-01-25", "selesai": "2027-02-05",
  "diterbitkanPada": "2027-01-24T09:00:00+07:00",
  "bagian": [{"judul": "Sarana", "blok": [
    {"tipe": "fakta", "label": "Ruang kuliah", "nilai": "12", "satuan": "ruang", "perTanggal": "2027-01-10",
     "sumber": {"judul": "Memo data rujukan", "nomor": "…", "tautan": null}}]}]
}
```

- `mulai` and `selesai` are dates in Asia/Jakarta, both included. Nothing is sent when the period ends; stop showing the material after `selesai`.
- `kelompok` is `dosen` or `mahasiswa`, for one study program. Who belongs to it is yours to decide. One program and group may have several materials at once.
- Blocks are `paragraf`, `daftar`, `tabel` (at most four columns) and `fakta`. `nilai` is text in Indonesian notation; print it as it is. `satuan`, `perTanggal`, `sumber`, and in it `nomor` and `tautan`, may be null.
- Show the date and source with each fact. `tautan` is an address on the accreditation site that needs no account.

The event carries no text: `{"id": "…", "peristiwa": "bahan-wawancara.diganti", "waktu": "…", "bahan": {"id": "…", "versi": 2, "status": "terbit", "kodePddikti": "00000", "kelompok": "mahasiswa"}}`. The outer `id` is the event's, the one in `bahan` the material's. Read the material by that id.

Events may arrive out of order:

- A replacement keeps `id` and raises `versi`. Ignore a lower `versi` than the one you hold.
- A withdrawal carries the `versi` of the last publication. At an equal `versi`, `status: ditarik` always applies, and withdrawn material never returns.
- Withdrawn material answers 200 with `status: ditarik` and `bagian: null`. 404 `bahan_tidak_ada` means the id is unknown or not offered.
