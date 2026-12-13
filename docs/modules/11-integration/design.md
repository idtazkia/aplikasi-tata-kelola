# Module 11: Integration — design

Status: **decided, 12 Dec 2026**, from the reviewed requirements (`requirements.md`, `review.md`). Package `integrasi`.

## 1. Applications (INT-01 to INT-05)

| Table | Holds |
|---|---|
| `aplikasi` | Code, name, responsible employee, callback address, version of the callback secret, whether it may read organization data, when it was deactivated, its account |
| `kunci_aplikasi` | Name, SHA-256 of the key, end date, when it was revoked |
| `izin_aplikasi` | Type, issuer, classification the application may send |

An application acts through its own row in `akun` (`sistem` = `app:<kode>`), so the author columns and the audit trail name it. The account has no Google subject and cannot sign in. The email of the person it acted for (`dimintaOleh`) is stored on the request and in the trail entry.

**Keys** are `ak_` and 32 random bytes, shown once, stored as SHA-256. `/api/v1/integrasi/**` has its own security chain in front of the personal-token chain: `FilterKunciAplikasi` accepts only application keys, `FilterToken` only personal tokens.

**Deactivation** is final: the keys open nothing, events are no longer sent, and requests without a number are withdrawn. Documents already with a signer go on.

**The callback secret** has to be readable by this application to sign with it, so a hash is not enough. It is not stored: it is HMAC-SHA256 of the application's id and secret version under `tatakelola.integrasi.kunci-induk`. A copy of the database alone does not reveal it. Raising the version replaces the secret; it is shown once, after registration or replacement.

## 2. A requested document (INT-20 to INT-29)

`permintaan_naskah`: the application and its reference (unique together), type, subtype, issuer, classification, shape, subject, the content as JSON, its hash, `tertutup`, who asked, the request it replaces, status, number, signer, files, and the decree for type `SK`.

### Shapes

The sender names no layout. `IsiPermintaan.bentuk()` chooses it from the type (R7); the choice is stored with the request and given in answers.

| `bentuk` | Head | Chosen for |
|---|---|---|
| `keterangan` | Title centred, number under it | `ST`; `S` with subtype `keterangan` |
| `surat` | Number, subject, addressees | Every other `S` |
| `memo` | To, from, number, date, subject | `MEMO` |
| `keputusan` | A draft in Decrees | `SK` |

### Blocks

| `tipe` | Fields |
|---|---|
| `paragraf` | `teks` |
| `rincian` | `baris`: label and value |
| `daftar` | `penomoran` (`angka`, `huruf`, `tanpa`), `butir` |
| `berlabel` | `label`, `penomoran`, `butir` |
| `tengah` | `teks`, `tebal` |
| `tabel` | `kolom` (`judul`, `lebar`, `rata`), `baris` |

Texts reach Typst as JSON strings, so nothing a sender writes is interpreted as markup. Attachments of a letter are printed on new pages after the signature, inside the signed file. Attachments of a decree are rendered to their own PDF and added to the draft, as the administrator's uploads are; on submission they are joined to the decree (DEC-18).

### Subject

| | `title` at Tawqi | `subject` at Tawqi |
|---|---|---|
| Request with `subjek` | Number and subject line; the number alone when closed | `nama`, `pengenal`, `labelPengenal` |
| Request without, decree, activity document | The same; a decree "Keputusan … tentang …" | The document's number, or its kind when it has none |

Tawqi's limits are 500 characters for the title, 255 for `nama` and `pengenal`, 100 for `labelPengenal`. A subject line here, or the title of an activity with a document to sign, is at most 400 characters (`perihal_terlalu_panjang`), checked before a number is given. `subjek` is refused for a decree.

### Preview

`POST /naskah/pratinjau` parses and checks the body as a request: content, codes, the application's permission, `menggantikan`. It renders the shape with "…" for number, name and NIP, and the issuing position's name of today. It writes nothing, not even to the audit trail, reserves no `referensi`, and calls no other system. A decree is rendered from the request, without a draft, attachments joined.

### Effective date of a decree

`keputusan.berlaku_sejak_ditetapkan` stands instead of a date while the decree is a draft. Submission sets `tanggal_berlaku` to `tanggal_ditetapkan`; a return to draft clears both. Constraints keep the two equal. Such a decree cannot carry a change set, whose date is fixed beforehand (`tanggal_berlaku_beda`). The administrator's form offers the same choice.

### Status

| Status | Meaning | Next |
|---|---|---|
| `diterima` | Accepted; not issued yet. `tertunda_karena` says why when it waits | `menunggu_tanda_tangan`, `ditarik` |
| `diperiksa` | A decree: draft in Decrees | `ditandatangani`, `ditolak`, `ditarik` |
| `menunggu_tanda_tangan` | Number given, sent to Tawqi | `ditandatangani`, `ditolak`; `ditarik` only when Tawqi never received it |
| `ditandatangani` | Signed file stored | `dicabut` |
| `ditolak`, `ditarik`, `dicabut` | Ended, with the reason | — |

### Accepting and issuing are two steps

`LayananPermintaan.terima` validates and stores the request and answers at once: it calls no other system and gives no number. `PemrosesIntegrasi` then issues what is waiting, on the schedule `tatakelola.integrasi.jadwal-proses`: signer check, number, PDF and submission round in one transaction, the call to Tawqi after it, through `LayananPengajuan` as decrees and activity documents do (third owner, `permintaan`). What cannot be issued keeps its reason and is tried again after `jeda-coba`; a failed send is sent again the same way. Nobody watches a letter being issued, so the retry is automatic here and by hand in the other two modules.

The same reference with the same content returns the stored request; with other content it is refused (`referensi_isi_beda`). The hash is taken over the parsed request, so spacing and field order do not matter.

### Decrees (R1)

`LayananPermintaan` creates the draft through the Decrees service. `AkibatKeputusan` reports back: `ditetapkan` copies number and file to the request and queues the outcome; a decree that revokes an earlier one sent by an application marks that request `dicabut`. `periksaSebelumAjukan` refuses to submit a draft whose request has ended. A signer's rejection returns the decree to draft here, and the request stays `diperiksa`: correcting it is the administrator's work, not the sender's.

## 3. Closed documents (R4)

`nomor.perihal_tertutup`. For a viewer who is neither the administrator of organization data nor the number's signer, the Register shows "Tertutup" for the subject, does not match searches on it, and refuses the file. References to the number from other modules show the number only.

## 4. Outcomes (INT-30 to INT-34, INT-44)

`peristiwa_aplikasi` is the outbox: written in the transaction that causes the event, sent by `PemrosesIntegrasi`.

| `peristiwa` | When |
|---|---|
| `naskah.ditandatangani`, `naskah.ditolak`, `naskah.dicabut` | The request reached that status. `naskah` in the body is what `GET /naskah/{id}` answers at that moment |
| `organisasi.berubah` | A change set was enacted or a fact corrected; for applications that may read organization data. Names the kinds of change and the effective date |

Delivery: `POST` with the stored body, and the headers `X-TataKelola-Delivery` (the event's id), `X-TataKelola-Timestamp` (epoch seconds) and `X-TataKelola-Signature` (`sha256=` and the hex HMAC of timestamp, a full stop, and the body). Redirects are not followed. 2xx is success. Otherwise it is sent again after each interval of `jeda-kirim`; after the last it is `gagal`, the administrators are notified, and it can be sent again from its page. Order between events is not promised; the receiver uses the status in the body and, when unsure, the endpoint.

## 5. Endpoints (INT-10 to INT-13, INT-40 to INT-43)

Base `/api/v1/integrasi`. Guide: `docs/api/integrasi.md`. Description: `GET /openapi.json`.

| Method and path | Does |
|---|---|
| `POST /naskah` | Request a document: 201, or 200 when the same request was stored before |
| `POST /naskah/pratinjau` | The same body as a draft PDF; stores nothing |
| `GET /naskah?sejak=&batas=&kursor=` | The application's requests changed since a moment, oldest first |
| `GET /naskah/{id}` | One request |
| `GET /naskah/{id}/berkas` | The signed PDF |
| `POST /naskah/{id}/tarik`, `POST /naskah/{id}/cabut` | Withdraw; revoke. Body `alasan` |
| `GET /kode` | Types, issuers, classifications, subtypes in force, and what this application may send |
| `GET /unit?tanggal=`, `GET /jabatan?tanggal=`, `GET /prodi?tanggal=` | Organization data on a date |

`verifikasi` (`kode`, `url`) in a request's answer comes from the round that was signed; `url` is stored when Tawqi accepts the document (`pengajuan_tawqi.url_verifikasi`).

An application sees only its own requests; another application's id answers 404.

## 6. Configuration

| Setting | Meaning |
|---|---|
| `tatakelola.integrasi.kunci-induk` | Key the callback secrets are derived from, at least 32 characters |
| `tatakelola.integrasi.skema-callback` | Scheme a callback address must have: `https`; tests and development use `http` |
| `tatakelola.integrasi.kunci-maks-hari` | Longest life of an application key |
| `tatakelola.integrasi.jadwal-proses` | Cron expression of issuing and sending; `-` turns it off |
| `tatakelola.integrasi.jeda-coba` | Wait before an unissued or unsent document is tried again |
| `tatakelola.integrasi.jeda-kirim` | Intervals between attempts of one event |
| `tatakelola.integrasi.batas-waktu` | Time limit of one callback |
| `tatakelola.tawqi.jenis-dokumen.surat`, `.memo` | Tawqi's document types for `S` and `MEMO`; `ST` uses `surat_tugas` |

All required, no defaults.

## 7. Pages

| Path | Who | Does |
|---|---|---|
| `/akses/aplikasi`, `/akses/aplikasi/{id}` | System administrator | Register an application, its keys, permissions, callback address and secret; deactivate it |
| `/permintaan` | Administrator of organization data | Requests and their state; events that failed to send |
| `/permintaan/{id}` | Administrator; the signer | Content, state, files, events; refuse a decree's request, send a failed event again |
