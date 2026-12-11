# Module 5: Activities and evidence — design

Status: **draft, 11 Dec 2026**, from the reviewed requirements (`requirements.md`, `review.md`). Choices the requirements left open are marked **A1** to **A7**, for the product owner's decision.

Package `id.ac.tazkia.tatakelola.kegiatan`; migration `V2026.12.11.3__kegiatan.sql` and a second one for the shared signing pipeline (section 6).

## 1. Types and artefact kinds (ACT-10 to ACT-12)

| Table | Columns |
|---|---|
| `jenis_artefak` | `kode` (primary key, `^[a-z_]+$`), `nama`, `berkas` (`dokumen`, `foto`, `rekaman`), `naskah` (null, or the Typst template it is issued from: `undangan`, `surat_tugas`, `berita_acara`, `notulen`), `jenis_naskah` and `subjenis` (Register codes when it is numbered: `S`/`undangan`, `ST`, `BA`; null for notulen), `internal_bawaan` (ACT-70 default), `berlaku` |
| `jenis_kegiatan` | `kode`, `nama`, `hari_lengkap` (ACT-11), `butuh_tindak_lanjut` (ACT-50), `berlaku` |
| `artefak_jenis_kegiatan` | `jenis_kegiatan`, `jenis_artefak`, `wajib`, `berlaku`; no overlap per pair |

Codes are primary keys, so a retired code is never reused (the Register's rule). The ACT-12 starting content is seed data of the installation repository, not a migration: an installation with other activity types starts from its own list.

**The list an activity was registered with (ACT-11)** is copied into `artefak_kegiatan (kegiatan_id, jenis_artefak, wajib)` at registration. Reading it back from `artefak_jenis_kegiatan` at the registration date would give the same answer until someone corrects a period; a copy cannot drift. The recorder may add an optional artefact to one activity; required rows are fixed.

## 2. The activity (ACT-01 to ACT-05)

`kegiatan`: `id`, `unit_id`, `jenis`, `judul`, `mulai`, `selesai` (`selesai >= mulai`), `tempat`, `moda` (`luring`, `daring`, `hibrida`), `uraian`, `penanggung_jawab` (`orang_id`), `didaftarkan_pada`, `alasan_terlambat` (required when `didaftarkan_pada::date > mulai`, check constraint), `dibatalkan_pada`, `alasan_batal`, `asal` (`dicatat`, `arsip`), and the audit columns.

**A1. Status is computed, not stored.** Only cancellation is stored. `direncanakan` and `terlaksana` follow from `mulai` and today; a stored status would need a job to flip it at midnight and could disagree with the dates. A SQL function `status_kegiatan(kegiatan, tanggal)` gives `batal`, `direncanakan`, `terlaksana`; `kelengkapan_kegiatan(kegiatan)` gives `lengkap`, `belum_lengkap`, `terlambat` (ACT-30, ACT-31).

**Corrections (ACT-05).** While `direncanakan`, the columns change freely, audited by `catat_pelaku`. Afterwards `unit_id`, `jenis`, `mulai`, `selesai` change only through `LayananKegiatan.koreksi(id, perubahan, alasan)`, which writes `koreksi_kegiatan (kegiatan_id, kolom, lama, baru, alasan)`; a trigger refuses a direct update once `mulai` has passed and no correction row is written in the same transaction. A change of `jenis` keeps the copied artefact list; it is a correction of a label, and evidence already attached must not lose its slot.

**Participants (R3).** `peserta_kegiatan (kegiatan_id, orang_id)`, internal persons only. External participants appear in the attendance list file, not as rows: they have no account and would only add personal data.

**Sources (ACT-02).** `dasar_kegiatan (kegiatan_id, jenis, ...)` with `jenis` in `eksternal`, and later `renop` (Module 8) and `kewajiban` (Module 7), which add their own nullable foreign key and widen the check. An external source has `jenis_luar` (`hibah`, `regulasi`, `undangan`, `permintaan_mitra`, `asesmen_eksternal`), `keterangan`, and optionally `agenda_id` (REG-30) or `keputusan_id`.

## 3. Who records (R2)

**A2. A recorder grant per unit.** `perekam_unit (orang_id, unit_id, diberikan_pada, diberikan_oleh, alasan_beri, dicabut_pada, dicabut_oleh, alasan_cabut)`, the same shape as `peran_orang`; granted by the system administrator. `peran_orang` is not widened: its roles are institution-wide, and a recorder grant without a unit would let a tendik of one unit write another's records.

`boleh_catat_kegiatan(unit, orang, tanggal)` is true for:

- the administrator of organization data;
- whoever exercises (`jabatan_berwenang`) a position of the unit or of an ancestor unit (`jalur_unit`) on that date;
- a person with an open `perekam_unit` grant for the unit or an ancestor.

Every write of the module checks it against the activity's unit and today.

## 4. Evidence (ACT-20 to ACT-23)

`bukti`: `id`, `kegiatan_id`, `jenis_artefak`, `sumber` (`berkas`, `nomor`, `keputusan`, `agenda`, `naskah`), one of `berkas_hash` / `nomor_id` / `keputusan_id` / `agenda_id` / `naskah_id` by a check on `sumber`, `nama_asli`, `media`, `ukuran`, `status` (`draf`, `final`, `dicabut`), `menggantikan_id` (the evidence it supersedes, unique, so a chain has no branches), and the audit columns.

- **Superseded** is computed: another row points to it with `menggantikan_id`. Only the head of each chain counts.
- **Never replaced (ACT-20).** A trigger refuses an update of `berkas_hash`, `sumber`, or the reference columns, and any delete.
- **State of a reference (ACT-22)** is not stored on the row: `status_bukti(bukti)` reads the source (decree `ditetapkan`/`dicatat` and in force; number `ditetapkan` with a file; agenda entry with a file; internal document signed) every time, so a decree revoked next year stops counting without anyone touching the evidence. ACT-53 reads the same function.
- **The same file twice (ACT-23)** is two rows with one hash; storage holds it once.

### Placeholder check (ACT-21)

`PemeriksaPlaceholder` extracts text and matches `tatakelola.kegiatan.pola-placeholder` (a list of regular expressions, required, no default; the installation lists `<TANGGAL>`, `<Narasi[^>]*>`, `\[TBD\]`, `\.{3,}`).

| File | Text from |
|---|---|
| PDF | PDFBox (`pdfbox` moves from test to compile scope) |
| DOCX | `word/document.xml` read from the zip, tags stripped; no Office library |
| Photo, recording | Not checked (ACT-21) |
| Other types | Refused at upload: `tatakelola.kegiatan.media-diizinkan` lists what is accepted |

**A3. A PDF without a text layer (a scan) may be marked final.** Wet-signed documents arrive as scans (R1); requiring OCR would block every one of them, and a scan is a photograph of a paper someone signed, not a template left unfilled. The page shows "tanpa lapisan teks, tidak diperiksa" beside it, so the reader knows the check did not run.

## 5. Completeness, deadlines, notifications (ACT-30, ACT-31, ACT-41)

`kelengkapan_kegiatan` compares the copied required artefacts with the heads of the evidence chains whose `status_bukti` is `final`. It is a SQL function so that lists, reports, and Module 9's lookups use one definition.

**A4. The head of a unit** is the position of the unit that reports (`garis_lapor`) to no position of the same unit; the person exercising it is notified. Module 1 has no "head" flag, and adding one would duplicate what the reporting lines already say. A unit with two such positions notifies both; a unit with none (only possible while being set up) notifies the administrator, and the daily job logs it as an error.

A scheduled job (`tatakelola.kegiatan.jadwal-periksa`, cron, `-` turns it off) runs daily:

- activities that became `terlambat`: one `pemberitahuan` to the head, recorded in `peringatan_kegiatan (kegiatan_id, jenis, dikirim_pada)` so it is sent once;
- follow-ups past due: one notification to the owner, same record.

`pemberitahuan` gains a nullable `rujukan` (text, `kegiatan:<id>`, `tindak_lanjut:<id>`) for the link; its `perubahan_id` stays for approval tasks.

## 6. Internal documents (ACT-70 to ACT-76)

### A5. One signing pipeline for decrees and activity documents

Module 4 built Tawqi submission for decrees with one signer: `pengajuan_tawqi` keyed on `keputusan_id`, one `kode_jabatan` and one box. Activity documents need several signers. Two copies of submission, webhook, polling, and reconciliation code would drift, so the pipeline moves to a shared package `id.ac.tazkia.tatakelola.naskah` that both modules use:

- `pengajuan_tawqi` gains `naskah_id`, with a check that exactly one of `keputusan_id`, `naskah_id` is set;
- signers move to `penanda_pengajuan (pengajuan_id, urutan, kode_jabatan, kotak_*, status, ditandatangani_pada, alasan)`; the migration copies each decree submission's signer into it and drops the columns from `pengajuan_tawqi` (a new migration; `V2026.12.11.1` is not edited);
- `KlienTawqi.ajukan` takes a list of signers and sends `SINGLE` for one, `ANY_ORDER` for more;
- the webhook dispatches on the external-reference prefix (`tatakelola:keputusan:`, `tatakelola:naskah:`) to the owning module's handler, through an interface `PemilikPengajuan` each module implements, so `naskah` does not depend on either.

### The document

`naskah_kegiatan`: `id`, `kegiatan_id`, `jenis_artefak`, `isi` (`jsonb`, the fields of its template), `penerbit` and `klas` when numbered, `tanggal`, `status` (`draf`, `menunggu_tanda_tangan`, `ditandatangani`, `dicabut`), `nomor_id`, `berkas_hash` (unsigned PDF), `berkas_tertanda_hash`. Signers: `penanda_naskah (naskah_id, urutan, jabatan_id)`.

**A6. Content is one JSON value per document, validated per kind in Java.** Each template has its own fields (undangan: kepada, acara, waktu, tempat; surat tugas: yang ditugaskan as person ids, tugas, waktu; notulen: pimpinan rapat, pembahasan, keputusan; berita acara: uraian). A table per kind would mean four schemas that change whenever a template does; the fields have no invariants the database must keep beyond being present, which `ValidasiIsiNaskah` checks per kind before render and submission. Persons in the content are ids, resolved to names as of `tanggal` when rendering (ACT-71).

**Templates.** `naskah/{undangan,surat-tugas,berita-acara,notulen}.typ` beside `keputusan.typ`, same letterhead mechanism (`tatakelola.naskah.kop`). Each signature block places `metadata` labelled `<ttd-1>`, `<ttd-2>`, … in signer order; the renderer reads all of them, and every box is sized for the QR code (ACT-72).

**Submitting** follows the decree's `ajukan`: checks for every signer (Tawqi code, someone exercising it, the acting policy, `GET /positions/{code}` activated), then the number from `LayananRegister.alokasi` when the kind is numbered, render, submission row, and the send after commit. The acting policy for activity documents: a Plt signs all; a Plh signs undangan and notulen only (routine, ORG-12d) and is refused for surat tugas and berita acara (`plh_tidak_menandatangani`).

**Outcomes.**

| Tawqi | Action |
|---|---|
| `SIGNED` | Signed PDF stored; number `ditetapkan` with it; document `ditandatangani`; an evidence row `sumber = naskah` created as final (ACT-74) |
| `REJECTED`, `SIGNER_REJECTED` | Number cancelled with the reason; document back to `draf` |
| `REJECTED`, `HOLDER_ENDED` / `TERM_ENDED` | New round, same number, re-rendered with the new holder, all signers again (ACT-75) |

**Progress (ACT-74).** The document page reads `GET /documents/{id}` when opened and shows each signer's status; nothing is stored per signature, since Tawqi sends no per-signature event and a stored copy would go stale.

**Revocation (ACT-76).** `POST /documents/{id}/revoke` with the reason; document and its evidence row `dicabut`.

## 7. Follow-ups (ACT-40 to ACT-43)

`tindak_lanjut`: `id`, `kegiatan_id`, `uraian`, `jabatan_id` (owner), `tenggat`, `status` (`terbuka`, `selesai`), `ditutup_pada`, `ditutup_oleh`, `catatan_tutup`, `ditutup_dengan` (a reference, section 9), audit columns. `riwayat_tindak_lanjut` keeps every close and reopen with who, when, why (ACT-43).

Closing needs a note and a reference; reopening needs a reason. Who may close: whoever exercises the owner position that day, or the administrator. Modules 9 and 10 extend a follow-up with a table keyed on `tindak_lanjut.id` (ACT-42).

## 8. Readers (ACT-51, R3)

`boleh_baca_bukti(kegiatan, orang, tanggal)`: true for `boleh_catat_kegiatan`, the participants, and the person in charge. Activity records are read by every person with an employee record. A file an employee may not read answers `404`, as decrees do. Module 10 adds assessors by extending the function.

## 9. References and lookups for other modules (ACT-53)

A reference is text `kegiatan:<uuid>`, `bukti:<uuid>`, `tindak_lanjut:<uuid>`, `keputusan:<uuid>`, `nomor:<uuid>`, `dokumen:<uuid>`. `KueriKegiatan` exposes:

- `status(rujukan)`: current state and a title for any of these, read through the owning module's interface;
- `cari(Kriteria)`: activities by type, unit (with or without descendants), period, completeness, and whether follow-ups are open — the lookup an audit checklist item "from the application" uses (`docs/03-modules.md`).

**A7. References are text, not foreign keys.** A checklist answer or a follow-up's closing may cite any of six kinds of record owned by four modules; six nullable foreign keys per citing table, repeated in Modules 9 and 10, would tie those modules' schemas to every other. The price: the database does not stop a reference to a record that does not exist. Records of this application are never deleted (corrections and cancellations keep the row), so a valid reference stays valid; `status` reports an unknown reference as an error.

## 10. Reports (ACT-50)

`/kegiatan/laporan` per unit and period: no source, registered late, overdue, evidence in draft, follow-ups past due, missing expected follow-ups. Each is a query over the functions above; no stored counters.

## 11. The archive (ACT-60)

A zip of one YAML file and the files it names, as the decree import: per activity the unit, type, title, dates, sources, evidence (file, artefact kind), follow-ups. Each file goes through the placeholder check; one that fails is imported as `draf` and listed in the result, not refused (the import records what exists, ACT-60). Activities with `asal = arsip` and `rekonstruksi = true` when assembled from stand-alone files. One transaction.

## Configuration

| Setting | Meaning |
|---|---|
| `tatakelola.kegiatan.pola-placeholder` | Placeholder patterns |
| `tatakelola.kegiatan.media-diizinkan` | Accepted media types |
| `tatakelola.kegiatan.jadwal-periksa` | Cron of the daily check; `-` off |
| `tatakelola.naskah.*`, `tatakelola.tawqi.*` | As Module 4; `tatakelola.tawqi.jenis-dokumen` becomes one value per kind (`keputusan`, `undangan`, …), each granted to the API key |

All required, no defaults.

## Pages

| Path | Who | Does |
|---|---|---|
| `/kegiatan` | Employees | Activities by unit, type, period, status, completeness |
| `/kegiatan/baru`, `/kegiatan/{id}/ubah` | Recorders | Register, edit while planned |
| `/kegiatan/{id}` | Employees; evidence for readers | Record, sources, artefacts with state, evidence chains, documents, follow-ups |
| `/kegiatan/{id}/koreksi`, `/kegiatan/{id}/batal` | Recorders | Correction and cancellation with a reason |
| `/kegiatan/{id}/bukti` | Recorders | Attach a file or a reference; mark final |
| `/kegiatan/{id}/naskah/baru`, `/naskah/{id}` | Recorders | Draft, preview, submit an internal document; signer progress |
| `/tindak-lanjut` | Owners, administrator | Open follow-ups of the positions one exercises; close, reopen |
| `/kegiatan/laporan` | Recorders, administrator | ACT-50 |
| `/kegiatan/jenis` | Administrator | Activity types and artefact kinds |
| `/akses/perekam` | System administrator | Recorder grants |
| `/kegiatan/impor` | Administrator | Archive import |
