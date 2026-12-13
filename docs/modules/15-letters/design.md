# Module 15: Letters and memos — design

Status: **built 13 Dec 2026**, on the requirements as reviewed. Choices the requirements left open are marked **L1** to **L12**.

Package `id.ac.tazkia.tatakelola.surat`; migration `V2026.12.14.1__surat.sql`. No new trigger, view, or stored procedure: rules are checked in Java inside the transaction, with plain constraints behind them.

## 1. Tables (SUR-01 to SUR-07)

| Table | Columns |
|---|---|
| `surat` | `id`, `unit_id` (the drafting unit), `jenis` (`S`, `MEMO`, `ND`, `SE`), `subjenis` (exactly for `S`), `penerbit`, `klas`, `perihal`, `tempat`, `isi` (jsonb, the blocks), `alamat_luar` (external addressee as typed, only for `S`), `tembusan_luar` (one per line, only for `S`), `tertutup`, `status`, `tertunda_karena`, `coba_lagi_pada`, `alasan_kembali`, `alasan_cabut`, `tanggal`, `nomor_id`, `nomor_teks`, signer's `orang_id`, name and title, `draf_sha256`, `berkas_sha256`, `ditandatangani_pada` |
| `tujuan_surat` | `id`, `surat_id`, `peran` (`kepada`, `tembusan`), `urutan`, `jenis` (`semua_pegawai`, `jabatan`, `unit`, `orang`) and the matching id, as in `pembaca_keputusan` |
| `lampiran_surat` | `id`, `surat_id`, `urutan`, `judul`, `berkas_sha256`, `berkas_nama` |
| `penerima_surat` | `surat_id`, `orang_id`: who received it at the signature |

`pengajuan_tawqi` gains the fourth owner `surat_id`.

**L1. Blocks are shared.** The six block kinds of Module 11 move from `IsiPermintaan` to `naskah.Blok`, with their checks, and both modules print them with `permintaan.typ`. That template gets the heading (`MEMO`, `NOTA DINAS`, `SURAT EDARAN`) and the number of attachments from its caller.

**L2. The body is written as a list of blocks in plain fields**, added, moved and removed on the page (Alpine component `blok`):

| Kind on the page | What is typed | Block |
|---|---|---|
| Paragraf | Text; single line breaks stay | `paragraf` |
| Daftar | Numbering, then one item per line | `daftar` |
| Rincian | One `label: value` per line | `rincian` |
| Tabel | One row per line, the first is the header, cells separated by a tab or `\|`, so a range pasted from a spreadsheet works | `tabel` |

Column widths follow the longest text of each column and columns of numbers are right-aligned; the writer sets neither. `berlabel` and `tengah` stay for applications.

**L3. Attachments are PDF files**, joined after the letter as for decrees (DEC-18), so the signature covers them. The checks on a file and on the joined size are the same.

**L4. An addressee can also be one person**, and the same choices serve for copies (`tembusan`). Employees who get a copy read the document and are notified like the addressees.

## 2. Who writes, for whom (SUR-02, Q1)

**L5. Writing for a unit** is the right to record for it (`boleh_catat_kegiatan`): its officials, its recorders, and those of the units above. The draft names the unit. The issuers offered are those whose position belongs to the unit or to a unit above it, limited to the type's permitted issuers (`izin_penerbit`); the administrator may use every issuer. The rule is checked again at submission, since the structure can change while a draft waits.

Every colleague of the unit with that right works on the same draft; a draft is not personal.

## 3. States (SUR-10 to SUR-12)

| State | Meaning | Leaves by |
|---|---|---|
| `draf` | No number. `alasan_kembali` says why it came back, if it did | Submission, deletion |
| `diajukan` | Accepted; nobody can sign it today, with the reason in `tertunda_karena`. No number | The scheduled check, or withdrawal |
| `menunggu_tanda_tangan` | Numbered, with a round in Tawqi | Signature, rejection; withdrawal only while Tawqi has not received it |
| `ditandatangani` | The signed file is stored | Revocation |
| `dicabut` | Revoked, with the reason | |

**L6. Submission tries at once.** When the signer can sign, the writer sees the number in the answer. When not, the letter stays `diajukan` and the schedule of Module 11 (`jadwal-proses`, `jeda-coba`) tries again. Only the refusals about the signer or Tawqi wait; a refusal about the letter itself (a code no longer in force, an addressee nobody holds) is shown and the draft stays a draft.

**L7. A rejection cancels the number and returns the draft**, with the reason, unlike a requested document, which ends (INT-26): the writer is here and can correct it. The next submission gets a new number and date.

A draft is deleted. One that was submitted before keeps its row with the status `dibatalkan`, outside every list and page, because its cancelled number in the register refers to it.

**L8. Revocation** is done by whoever may write for the unit, with a reason: in Tawqi first, then here, then in the register. The register did not know revocation. `nomor` gains `dicabut_pada` and `alasan_cabut`, set for all three kinds of document that can be revoked (letters, documents of an activity, requested documents), shown on the number's page, and `status_bukti` reads it, so evidence that names a revoked number stops counting (ACT-22). The function exists already; only its branch for numbers changes.

## 4. Reading (SUR-20 to SUR-23, Q4)

**L9. Who reads the file**: whoever may write for the unit, the signer, the people in `penerima_surat`, every employee when it is addressed to all employees, and the administrator. Anyone else gets 404 on the letter and on the register's file. The register keeps showing number, type and subject to every employee; the subject of a closed document only to the administrator and the signer, since the others read it on the letter's own page.

Officials of a unit above may write for the units below them, as for activities, so they read their letters as well.

Evidence opens a file to whoever judges the activity or the accreditation item. So only a reader of a letter may attach its number as evidence or cite it; a closed letter never enters a package.

The rule is one `BatasBaca` for the references `surat` and `nomor`, so the register, the search, evidence and accreditation apply it without knowing this module. Other numbers are not affected.

**L10. Addressees are resolved at the signature**: a position to whoever exercises it, a unit to the officials and recorders of the unit and its sub-units, as of that day. Their rows stay when they leave the position. *All employees* is not resolved for reading, so an employee who joins later reads it; the notification goes to the employees of that day.

A unit's staff without a position or a recorder grant are not known to this application as belonging to the unit, so they are not reached by naming the unit. The draft's page lists the names that would receive it today, and the writer adds a missing person by name. An addressee that gives nobody is refused at submission; when it happens between submission and signature, the writer is notified.

**L11. Notifications** (SUR-20, SUR-22): to the recipients at the signature and at a revocation; to the person who submitted it at a signature and a rejection. The text of a closed document has no subject.

## 5. Pages

| Address | Content | Permission |
|---|---|---|
| `/surat` | The units' letters by state, filter by type and text | `TULIS_SURAT` |
| `/surat/baru` | Choice of unit and type, then the form; `?dari=<id>` copies an earlier one (SUR-06) | `TULIS_SURAT` |
| `/surat/{id}` | Draft: form, attachments, today's recipients, preview, submit, delete. Afterwards: file, state, recipients, withdraw, revoke, copy | `LIHAT_SURAT`, then the record |
| `/surat/masuk` | What was addressed to me, latest first | `LIHAT_SURAT` |

**L12. Permissions**: `TULIS_SURAT` for `perekam`, `kepala_unit`, `admin_organisasi`; `LIHAT_SURAT` for `pegawai`; `KELOLA_SURAT_SEMUA` (every unit, every issuer) for `admin_organisasi`. The search gains the kind *Surat dan memo*. The home page lists a draft that came back to whoever submitted it; a signature to give is listed already.

Copying takes type, issuer, classification, subject, body, addressees and copies. Attachments are not copied, as they usually belong to one letter.

## 6. Configuration

`tatakelola.tawqi.jenis-dokumen` gains `nota_dinas` and `surat_edaran`. The application does not start while a type this module sends has no Tawqi document type. The positions that sign (Q2) need a Tawqi code here and a position with the document types there; a position without one can be chosen, and the letter then waits with that reason.
